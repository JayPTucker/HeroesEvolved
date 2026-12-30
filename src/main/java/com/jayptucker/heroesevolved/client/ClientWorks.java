package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.assembly.BitKind;
import com.jayptucker.heroesevolved.assembly.MachineKind;
import com.jayptucker.heroesevolved.network.WorkPayload;
import com.jayptucker.heroesevolved.render.PoseBracket;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

/**
 * Every piece and machine this client has been told of ({@link WorkPayload}): where it is, which way it's turned, and how far on its
 * moving part is, smoothed between one word of it and the next. {@code client/effects/setpiece/AssemblyArt} draws them.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class ClientWorks {
    /** How long one that's gone is still drawn (coming apart), and how long one lasts that nothing more is heard of. */
    public static final int GOING = 12;
    private static final int LOST = 140;

    public static final class Shown {
        public final int id;
        public int flags, owner, size, rider;
        /** One of the five by itself, or a machine and perhaps the piece that has it do its job twice. */
        public BitKind bit, third;
        /** What it was by itself, before the second went in. */
        public BitKind from;
        public MachineKind machine;
        public boolean broken;
        /** Where it is, now and a tick ago; what it was last told is further on. */
        private Vec3 at, was, told, aim, aimed;
        private float yaw, yawWas, yawTold, turn, turnWas, turnTold;
        private long born, went, until, heard, goneAt = -1;
        /** How far a wheel of it has gone, in blocks, for the spokes. */
        private float rolled, rolledWas;
        /** Up to four who've stood on or by it are the server's business; this is when it was last told of a third piece going in. */
        private long doubled = -1000, named = -1000;
        Shown(int id) { this.id = id; }
        public boolean flag(int f) { return (flags & f) != 0; }
        public boolean ghost() { return flag(WorkPayload.GHOST); }
        public int turned() { return flags >> WorkPayload.TURNED & 7; }
        public boolean gone() { return goneAt >= 0; }
        public float gone(float partial) { return goneAt < 0 ? -1 : now() - goneAt + partial; }
        public float age(float partial) { return now() - born + partial; }
        public float doubled(float partial) { return now() - doubled + partial; }
        /** Ticks since it went off, or a very long time. */
        public float went(float partial) { return now() - went + partial; }
        public float left(float partial) { return until - now() - partial; }
        public Vec3 at(float partial) {
            // At somebody's shoulder it goes where they go; and whoever's on it is where they are, so it is too.
            if (rider >= 0 && !gone() && Minecraft.getInstance().level != null && Minecraft.getInstance().level.getEntity(rider) instanceof LivingEntity r && !flag(WorkPayload.SHOULDER)) {
                Vec3 feet = r.getPosition(partial);
                return new Vec3(feet.x, Math.min(feet.y, Mth.lerp(partial, was.y, at.y) + 1.5), feet.z);
            }
            Vec3 p = was.lerp(at, partial);
            // A lift on its way is under the feet of whoever's on it, not where it was when we were last told.
            if (turned() == 1 && !gone() && Math.abs(at.y - was.y) > .02 && Minecraft.getInstance().level != null) for (Entity on : Minecraft.getInstance().level.players()) {
                Vec3 feet = on.getPosition(partial);
                if (Math.abs(feet.x - p.x) < 1 && Math.abs(feet.z - p.z) < 1 && feet.y > p.y && feet.y < p.y + 1.8) return new Vec3(p.x, feet.y - .04, p.z);
            }
            return p;
        }
        public float yaw(float partial) { return Mth.rotLerp(partial, yawWas, yaw); }
        public float turn(float partial) { return Mth.lerp(partial, turnWas, turn); }
        public float rolled(float partial) { return Mth.lerp(partial, rolledWas, rolled); }
        public Vec3 aim() { return aim; }
        public Vec3 facing(float partial) { return Vec3.directionFromRotation(0, yaw(partial)); }
        private void step() {
            was = at; yawWas = yaw; turnWas = turn; rolledWas = rolled;
            at = at.distanceToSqr(told) > 25 ? told : at.lerp(told, .5);
            yaw = Mth.rotLerp(.5F, yaw, yawTold);
            turn = Math.abs(turnTold - turn) > 3 ? turnTold : Mth.lerp(.6F, turn, turnTold);
            Vec3 way = at.subtract(was);
            double on = way.horizontalDistance();
            rolled += (float) (way.multiply(1, 0, 1).dot(Vec3.directionFromRotation(0, yaw)) < 0 ? -on : Math.max(on, Math.abs(way.y)));
        }
    }
    private static final Map<Integer, Shown> WORKS = new HashMap<>();
    private ClientWorks() {}
    private static long now() { var level = Minecraft.getInstance().level; return level == null ? 0 : level.getGameTime(); }

    public static void accept(WorkPayload p) {
        Shown s = WORKS.get(p.id());
        if ((p.flags() & WorkPayload.GONE) != 0) {
            if (s == null || s.gone()) return;
            s.broken = (p.flags() & WorkPayload.BROKEN) != 0;
            // The thin lines go at once: what they were of is there now.
            if (s.ghost()) WORKS.remove(p.id()); else s.goneAt = now();
            return;
        }
        long now = now();
        boolean fresh = s == null || s.gone();
        if (fresh) {
            WORKS.put(p.id(), s = new Shown(p.id()));
            s.at = s.was = p.at(); s.yaw = s.yawWas = p.yaw(); s.turn = s.turnWas = p.turn();
        }
        int bits = BitKind.values().length;
        BitKind third = p.third() < 0 ? null : BitKind.values()[Math.min(bits - 1, p.third())];
        if (!fresh && third != null && s.third == null) s.doubled = now;
        MachineKind machine = p.what() < bits ? null : MachineKind.values()[Math.min(MachineKind.values().length - 1, p.what() - bits)];
        // Two that have just locked are somewhere else, and it's turned another way: that isn't a thing it slid to.
        if (machine != s.machine) s.named = -1000;
        if (machine != s.machine || s.ghost() && s.told.distanceToSqr(p.at()) > 9) { s.at = s.was = p.at(); s.yaw = s.yawWas = p.yaw(); s.turn = s.turnWas = p.turn(); }
        if (machine != null && s.machine == null && !fresh) s.from = s.bit;
        s.flags = p.flags(); s.owner = p.owner(); s.size = p.size(); s.rider = p.rider(); s.third = third; s.machine = machine;
        s.bit = machine != null ? null : BitKind.values()[Math.clamp(p.what(), 0, bits - 1)];
        s.told = p.at(); s.yawTold = p.yaw(); s.turnTold = p.turn(); s.aim = p.aim();
        // The thin lines, and their name: it's what they'd be building if they let go now.
        if (s.ghost() && machine != null && now >= s.named + 20) {
            s.named = now;
            Minecraft.getInstance().gui.setOverlayMessage(net.minecraft.network.chat.Component.translatable(third != null ? "assembly.heroesevolved.twice" : "assembly.heroesevolved.locked", machine.title(), machine.does()), false);
        }
        s.born = now - p.age(); s.went = now - p.went(); s.until = now + p.left(); s.heard = now;
    }

    /** Whoever's on a Cart is up on its deck. A player's own gesture does that for them ({@code MATTER_CART}); a cow hasn't one. */
    private static boolean carted(Entity e) {
        if (WORKS.isEmpty() || e instanceof net.minecraft.world.entity.player.Player) return false;
        for (Shown s : WORKS.values()) if (s.rider == e.getId() && s.machine == MachineKind.CART && !s.gone()) return true;
        return false;
    }
    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.LOWEST)
    public static void raise(net.neoforged.neoforge.client.event.RenderLivingEvent.Pre<?, ?> event) {
        if (event.isCanceled() || !carted(event.getEntity())) return;
        PoseBracket.open(event.getPoseStack(), event.getEntity(), PoseBracket.Kind.LIVING);
        event.getPoseStack().translate(0, com.jayptucker.heroesevolved.assembly.AssemblyMotion.DECK, 0);
    }
    @SubscribeEvent
    public static void lower(net.neoforged.neoforge.client.event.RenderLivingEvent.Post<?, ?> event) { if (carted(event.getEntity())) PoseBracket.close(event.getPoseStack(), event.getEntity(), PoseBracket.Kind.LIVING); }

    public static Collection<Shown> all() { return WORKS.values(); }
    /** Whatever somebody's riding, or null. */
    public static Shown under(Entity rider) { for (Shown s : WORKS.values()) if (s.rider == rider.getId() && !s.gone() && !s.flag(WorkPayload.SHOULDER)) return s; return null; }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (Minecraft.getInstance().isPaused() || WORKS.isEmpty()) return;
        long now = now();
        WORKS.values().removeIf(s -> s.gone() ? now - s.goneAt > GOING : now - s.heard > (s.ghost() ? 6 : LOST));
        WORKS.values().forEach(Shown::step);
    }
    @SubscribeEvent public static void unload(LevelEvent.Unload event) { if (event.getLevel().isClientSide()) WORKS.clear(); }
}

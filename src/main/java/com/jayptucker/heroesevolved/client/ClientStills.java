package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.cryo.Still;
import com.jayptucker.heroesevolved.network.StillPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

/**
 * Every still in view, as this client was last told ({@link StillPayload}): where it is, the way it will go, and how long it has been
 * standing, or going. Whatever is in one doesn't tick here either, so a leg in the air stays in the air. {@code StillArt} draws each
 * frame from this alone.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class ClientStills {
    /** How long one that has gone is still drawn: the pieces, and the motion on its way. */
    public static final int GOING = 24, MELTING = 16;

    public static final class Ice {
        public final int id;
        public final Still.Kind kind;
        public final Still.Act act;
        public int owner, held, age, left;
        /** 0 while it stands; 1 once it broke; 2 once it melted. {@link #gone} counts from then. */
        public int end, gone;
        public float pace, width, height;
        Vec3 at, was, to, way, wayWas;
        /** The floor under it. */
        public double floor;
        long heard;
        private Ice(StillPayload p) {
            id = p.id(); kind = Still.Kind.values()[Math.min(p.kind() & 7, Still.Kind.values().length - 1)]; act = Still.Act.values()[Math.min(p.kind() >> 3 & 7, Still.Act.values().length - 1)];
            at = was = to = place(p); way = wayWas = p.way();
        }
        public Vec3 at(float partial) { return was.lerp(at, partial); }
        public Vec3 way(float partial) { Vec3 v = wayWas.lerp(way, partial); return v.lengthSqr() < 1e-6 ? way : v.normalize(); }
        /** Ticks since it was caught, and since it went. */
        public float age(float partial) { return age + partial; }
        public float gone(float partial) { return gone + partial; }
        /** Whether any motion is left in it. */
        public boolean clear() { return act == Still.Act.NONE; }
    }
    private static final Map<Integer, Ice> ALL = new HashMap<>();

    private ClientStills() {}

    public static void receive(StillPayload p) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        Ice s = ALL.get(p.id());
        if (s == null) {
            if (p.left() == 0) return;
            ALL.put(p.id(), s = new Ice(p));
        }
        boolean turned = s.way.distanceToSqr(p.way()) > 1e-4;
        s.owner = p.owner(); s.held = p.held(); s.pace = p.pace(); s.width = p.width(); s.height = p.height(); s.to = place(p); s.way = p.way();
        s.left = p.left(); s.heard = level.getGameTime();
        if (turned || s.age == 0) s.floor = floor(level, p.at());
        if (p.left() <= 0 && s.end == 0) { s.end = p.left() < 0 ? 1 : 2; s.gone = 0; }
    }
    /** A shot is drawn at its own height, so the ice goes round it and not on top of it. */
    private static Vec3 place(StillPayload p) { return (p.kind() & 7) == Still.Kind.SHOT.ordinal() ? p.at().add(0, -p.height() * .42, 0) : p.at(); }
    private static double floor(ClientLevel level, Vec3 at) {
        BlockPos on = BlockPos.containing(at.x, at.y + .2, at.z);
        for (int i = 0; i < 8; i++, on = on.below()) {
            var shape = level.getBlockState(on).getCollisionShape(level, on);
            if (!shape.isEmpty()) return on.getY() + shape.max(net.minecraft.core.Direction.Axis.Y);
            if (!level.getFluidState(on).isEmpty()) return on.getY() + .9;
        }
        return at.y;
    }

    public static Collection<Ice> all() { return ALL.values(); }
    public static boolean any() { return !ALL.isEmpty(); }
    /** The one an entity is in, or null. */
    public static Ice holding(int entity) {
        if (!ALL.isEmpty()) for (Ice s : ALL.values()) if (s.held == entity && s.end == 0) return s;
        return null;
    }
    /** How many they have with something in them. */
    public static int kept(int owner) { int n = 0; for (Ice s : ALL.values()) if (s.owner == owner && s.end == 0 && s.kind != Still.Kind.SPEED && s.kind != Still.Kind.FALL) n++; return n; }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.isPaused() || ALL.isEmpty()) return;
        for (Ice s : ALL.values()) {
            s.age++; s.left--;
            if (s.end != 0) { s.gone++; continue; }
            s.was = s.at; s.wayWas = s.wayWas.lerp(s.way, .45);
            s.at = s.at.distanceToSqr(s.to) > 64 ? s.to : s.at.lerp(s.to, .5);
            if (mc.level != null && s.at.distanceToSqr(s.was) > 1e-4) s.floor = floor(mc.level, s.at);
        }
        // The server says again every two seconds that one is still there.
        if (mc.level != null) ALL.values().removeIf(s -> s.end == 1 && s.gone > GOING || s.end == 2 && s.gone > MELTING || mc.level.getGameTime() - s.heard > 200);
    }
    /** What is in the ice stands exactly as it was, wherever the ice goes. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void hold(EntityTickEvent.Pre event) {
        Entity e = event.getEntity();
        if (ALL.isEmpty() || !e.level().isClientSide) return;
        Ice s = holding(e.getId());
        if (s == null) return;
        e.setOldPosAndRot();
        e.setDeltaMovement(Vec3.ZERO);
        e.setPos(s.at);
        if (e instanceof LivingEntity t) {
            float yaw = (float) (Mth.atan2(s.way.z, s.way.x) * Mth.RAD_TO_DEG) - 90;
            t.yBodyRotO = t.yBodyRot; t.yHeadRotO = t.yHeadRot;
            t.yBodyRot = Mth.rotLerp(.45F, t.yBodyRot, yaw); t.yHeadRot = Mth.rotLerp(.45F, t.yHeadRot, yaw); t.setYRot(t.yBodyRot);
        }
        event.setCanceled(true);
    }
    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) { if (event.getLevel().isClientSide()) ALL.clear(); }
}

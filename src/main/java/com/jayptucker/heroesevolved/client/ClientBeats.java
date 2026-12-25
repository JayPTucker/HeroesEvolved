package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.client.effects.BreachViewClient;
import com.jayptucker.heroesevolved.config.ClientVisualSettings;
import com.jayptucker.heroesevolved.network.BeatPayload;
import com.jayptucker.heroesevolved.network.BeatSeenPayload;
import com.jayptucker.heroesevolved.network.BreachViewPayload;
import com.jayptucker.heroesevolved.network.ClientPowerState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Every beat this client may see ({@code vibe/Beats}). The ring is drawn from the tempo the server sent, so it lands on the
 * same tick for everybody, and each blow says which tick was on the screen when the key went down ({@link #blow}): what is
 * judged is what the player saw. Their own footsteps keep a beat too ({@link #stride}): sprint, and a jump as that ring lands
 * opens a door ahead.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class ClientBeats {
    /** Ticks from one landing of the ring round running feet to the next, and either side of it that a jump still counts. */
    public static final int STRIDE = 16;
    private static final double STRIDE_WINDOW = 3;
    /** How far off a door can be reached through with an empty hand. */
    private static final double REACH = 2.5;

    public static final class Beat {
        public final int entity;
        private double base, period, shift;
        private long joined;
        public int count, need, owner;
        public float window;
        /** The tick it is open until, and the tick it is lost. */
        private long openUntil, until;
        /** When it was first felt here, when a blow last counted, and when it last opened. */
        public long found, struck = -1000, opened = -1000;
        Beat(int entity) { this.entity = entity; }

        /** Ticks from the nearest landing of the ring, negative before it: the same sum the server does. */
        public double off(double t) {
            double x = (t - base - shift * Math.max(0, 1 - (t - joined) / 20.0)) / period;
            return (x - Math.rint(x)) * period;
        }
        /** How far through the wait for the next landing, 0 just after one and 1 as it lands. */
        public float phase(double t) { double off = off(t); return (float) Mth.clamp((off < 0 ? off + period : off) / period, 0, 1); }
        public boolean open(double t) { return t < openUntil; }
        /** Ticks it will stay open. */
        public double left(double t) { return openUntil - t; }
        /** A blow thrown now would count. */
        public boolean now(double t) { return Math.abs(off(t)) <= window * (ClientVisualSettings.BEAT_WIDER.get() ? 1.5 : 1); }
        public double period() { return period; }
    }

    private static final Map<Integer, Beat> BEATS = new HashMap<>();
    /** The ring round their own feet: when it last landed, or less than nothing when they aren't running. */
    private static double strideAt = -1;
    private static boolean jumping;
    private static int strides;

    private ClientBeats() {}

    /** This frame's place in time. Kept in double: a world months old would round it otherwise. */
    public static double clock(float partial) { var level = Minecraft.getInstance().level; return level == null ? 0 : level.getGameTime() + (double) partial; }

    public static void receive(BeatPayload p) {
        var level = Minecraft.getInstance().level;
        if (level == null || p.ticks() <= 0) { BEATS.remove(p.entity()); return; }
        long now = level.getGameTime();
        Beat b = BEATS.get(p.entity());
        if (b == null) { b = new Beat(p.entity()); b.found = now; b.count = p.count(); BEATS.put(p.entity(), b); }
        if (p.count() > b.count) b.struck = now;
        if (p.open() > 0 && now >= b.openUntil) b.opened = now;
        b.base = p.base(); b.period = Math.max(1, p.period()); b.shift = p.shift(); b.joined = p.joined();
        b.count = p.count(); b.need = Math.max(1, p.need()); b.owner = p.owner(); b.window = p.window();
        b.openUntil = p.open() > 0 ? now + p.open() : -1;
        b.until = now + p.ticks();
    }

    public static boolean any() { return !BEATS.isEmpty() || strideAt >= 0; }
    public static Collection<Beat> all() { return BEATS.values(); }
    public static @Nullable Beat of(int entity) { return BEATS.get(entity); }

    /** Sent just before anything that could be a blow: the tick the screen was showing. Nothing to say if no beat is known. */
    public static void blow() {
        if (BEATS.isEmpty()) return;
        PacketDistributor.sendToServer(new BeatSeenPayload(BeatSeenPayload.BLOW, clock(partial()), ClientVisualSettings.BEAT_WIDER.get()));
    }
    private static float partial() { return Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false); }

    private static int level() {
        return ClientPowerState.getSnapshot().abilities().stream().filter(a -> a.unlocked() && a.abilityId().equals(ModAbilities.VIBE_ID)).mapToInt(a -> a.level()).findFirst().orElse(0);
    }

    // ---- Their own feet

    /** 0 just after the ring round their feet landed, 1 as it lands; less than nothing while they aren't running. */
    public static float stride(float partial) { return strideAt < 0 ? -1 : (float) ((clock(partial) - strideAt) / STRIDE % 1); }
    /** How many in a row they have caught. */
    public static int strides() { return strides; }

    private static void feet(Minecraft mc, LocalPlayer p) {
        boolean running = level() > 0 && ClientVisualSettings.STRIDE.get() && p.isSprinting() && !p.isPassenger() && !p.getAbilities().flying && !p.isInWater() && !p.isFallFlying()
                && !com.jayptucker.heroesevolved.client.effects.VibeVisionClient.active();
        var held = ClientReserves.get(p.getId(), "vibe");
        if (held != null && held.spent()) running = false;
        double now = clock(partial());
        if (!running) { strideAt = -1; strides = 0; jumping = mc.options.keyJump.isDown(); return; }
        if (strideAt < 0) strideAt = now;
        boolean down = mc.options.keyJump.isDown();
        if (down && !jumping && mc.screen == null && now - strideAt > STRIDE * .5) {
            double x = (now - strideAt) / STRIDE, off = Math.abs(x - Math.rint(x)) * STRIDE;
            boolean caught = off <= STRIDE_WINDOW * (ClientVisualSettings.BEAT_WIDER.get() ? 1.5 : 1);
            PacketDistributor.sendToServer(new BeatSeenPayload(caught ? BeatSeenPayload.STRIDE : BeatSeenPayload.STUMBLE, now, false));
            strides = caught ? strides + 1 : 0;
            strideAt = now;
        }
        jumping = down;
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) { BEATS.clear(); strideAt = -1; return; }
        if (mc.isPaused()) return;
        long now = mc.level.getGameTime();
        BEATS.values().removeIf(b -> now > b.until + 5 || mc.level.getEntity(b.entity) instanceof net.minecraft.world.entity.LivingEntity t && !t.isAlive());
        feet(mc, mc.player);
        if (!ClientVisualSettings.BEAT_TICK.get()) return;
        for (Beat b : BEATS.values()) if (b.owner == mc.player.getId() && !b.open(now) && b.off(now) >= 0 && b.off(now) < 1 && mc.level.getEntity(b.entity) != null) {
            mc.player.playSound(SoundEvents.NOTE_BLOCK_HAT.value(), .35F, .9F + .2F * b.count);
            break;
        }
    }

    /** An empty hand put to a door close by reaches through it for whatever is on the other side. */
    @SubscribeEvent
    public static void use(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.isAttack()) { blow(); return; }
        if (!event.isUseItem() || event.getHand() != InteractionHand.MAIN_HAND || mc.player == null || level() <= 0 || !mc.player.getMainHandItem().isEmpty()) return;
        Vec3 eye = mc.player.getEyePosition(), look = mc.player.getLookAngle();
        // Something this side of the door is nearer to hand.
        double near = mc.hitResult == null || mc.hitResult.getType() == HitResult.Type.MISS ? REACH : Math.min(REACH, mc.hitResult.getLocation().distanceTo(eye));
        for (BreachViewPayload door : doors()) {
            double toward = look.dot(door.normal());
            if (Math.abs(toward) < 1e-3) continue;
            double far = door.center().subtract(eye).dot(door.normal()) / toward;
            if (far < 0 || far > near) continue;
            if (!com.jayptucker.heroesevolved.vibe.VibeGeometry.inside(eye.add(look.scale(far)).subtract(door.center()), door.normal(), door.width(), door.height())) continue;
            PacketDistributor.sendToServer(new BeatSeenPayload(BeatSeenPayload.REACH, 0, false));
            event.setCanceled(true); event.setSwingHand(false);
            return;
        }
    }
    private static List<BreachViewPayload> doors() { return BreachViewClient.doors(); }

    @SubscribeEvent public static void unload(LevelEvent.Unload event) { if (event.getLevel().isClientSide()) { BEATS.clear(); strideAt = -1; } }
}

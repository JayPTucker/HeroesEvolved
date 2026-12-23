package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.gifted.GiftedMob;
import com.jayptucker.heroesevolved.network.GiftedMobPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.HashMap;
import java.util.Map;

/**
 * The client's picture of every gifted mob it can see (fed by {@link GiftedMobPayload}): its power's colour, rarity,
 * state flags and the move it is winding up, with the game time each started, so the art and the illager's body
 * ({@code GiftedMotion}) can time themselves without a packet per frame. A cast that ends is remembered as a release
 * ({@code releasedAt}, {@code releasedPose}): the body snaps through the strike and holds it.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class ClientGifted {
    /** One gifted mob's state, and when its cast, its release, its unbinding and its phase began (client game time). */
    public record State(int entity, int power, int rarity, int flags, int pose, int windup, float area, int ward, int phase,
                        long castAt, long unboundAt, long seenAt, long releasedAt, int releasedPose, long phaseAt) {
        public boolean evil() { return (flags & GiftedMob.EVIL) != 0; }
        public boolean casting() { return (flags & GiftedMob.CASTING) != 0; }
        public boolean unbound() { return (flags & GiftedMob.UNBOUND) != 0; }
        public boolean spent() { return (flags & GiftedMob.SPENT) != 0; }
        public boolean boss() { return (flags & GiftedMob.BOSS) != 0; }
        /** It stands behind something ({@code gifted/Guards}); {@link #wardLeft} is how much of it is left. */
        public boolean guarded() { return (flags & GiftedMob.GUARDED) != 0; }
        public boolean fallen() { return (flags & GiftedMob.FALLEN) != 0; }
        public boolean staggered() { return (flags & GiftedMob.STAGGERED) != 0; }
        public boolean dampened() { return (flags & GiftedMob.DAMPENED) != 0; }
        public boolean warded() { return (flags & GiftedMob.WARDED) != 0; }
        public boolean breaking() { return (flags & GiftedMob.BREAKING) != 0; }
        /** A renegade with Regeneration worn down: a blade can take its head ({@code gifted/Beheading}). */
        public boolean open() { return (flags & GiftedMob.OPEN) != 0; }
        /** What is left of its ward, 0 to 1. */
        public float wardLeft() { return Math.clamp(ward / 100F, 0, 1); }
        /** How far through its windup it is, 0 to 1. */
        public float castProgress(long now, float partial) {
            return windup <= 0 ? 0 : Math.clamp((float) ClientMobTime.elapsed(entity, castAt, partial) / windup, 0, 1);
        }
        /** Ticks since its last cast was released, or a large number. */
        public float sinceRelease(float partial) {
            return releasedAt < 0 ? 1000 : (float) ClientMobTime.elapsed(entity, releasedAt, partial);
        }
        /** Ticks into the windup. */
        public float castAge(float partial) { return castAt < 0 ? 0 : (float) ClientMobTime.elapsed(entity, castAt, partial); }
    }

    private static final Map<Integer, State> STATES = new HashMap<>();
    private static ClientLevel world;

    private ClientGifted() {}

    public static void accept(GiftedMobPayload p) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        if (p.flags() < 0) { STATES.remove(p.entity()); return; }
        long now = (long) ClientMobTime.clock(p.entity(), level.getGameTime());
        State old = STATES.get(p.entity());
        boolean casting = (p.flags() & GiftedMob.CASTING) != 0, unbound = (p.flags() & GiftedMob.UNBOUND) != 0;
        long castAt = casting ? (old != null && old.casting() && old.pose() == p.pose() ? old.castAt : now) : -1;
        long unboundAt = unbound ? (old != null && old.unbound() ? old.unboundAt : now) : -1;
        // A windup that ends unbroken is a release: the body snaps through and holds the strike.
        boolean released = old != null && old.casting() && !casting && (p.flags() & GiftedMob.STAGGERED) == 0;
        long releasedAt = released ? now : old != null ? old.releasedAt : -1;
        int releasedPose = released ? old.pose() : old != null ? old.releasedPose : 0;
        long phaseAt = old != null && old.phase == p.phase() ? old.phaseAt : now;
        STATES.put(p.entity(), new State(p.entity(), p.power(), p.rarity(), p.flags(), p.pose(), p.windup(), p.area(), p.ward(), p.phase(),
                castAt, unboundAt, old != null ? old.seenAt : now, releasedAt, releasedPose, phaseAt));
    }

    public static State get(Entity entity) { return entity == null ? null : STATES.get(entity.getId()); }

    public static Map<Integer, State> all() { return STATES; }

    public static boolean any() { return !STATES.isEmpty(); }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level != world) { STATES.clear(); world = level; }
        if (level == null || level.getGameTime() % 40 != 0) return;
        STATES.keySet().removeIf(id -> level.getEntity(id) == null);
    }
}

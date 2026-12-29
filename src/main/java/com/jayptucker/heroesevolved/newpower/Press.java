package com.jayptucker.heroesevolved.newpower;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * "One key, many moves": how a core move was pressed. {@link #of} reads the body at the press (just dodged, sneaking, in
 * the air, sprinting, or none of them). Holding isn't known at the press, so a move starts its plan at once (the aurora
 * reaches out, the lens forms) and asks {@link #held} when the plan is done, {@link #HOLD} ticks in: still held, it
 * becomes its held version; let go, its tap. Nothing waits on the player.
 */
public enum Press {
    TAP, AIR, SPRINT, SNEAK, DODGE;

    /** Ticks a key is down before it counts as held; every move's plan is at least this long. */
    public static final int HOLD = 7;
    /** Ticks after a dodge that a press still counts as "right after a dodge", and after a blow it evaded. */
    public static final int AFTER_DODGE = 14, AFTER_EVADE = 40;

    private record Dodged(ServerPlayer player, long until, UUID foe) {}
    private static final Map<UUID, Dodged> DODGES = new HashMap<>();
    private static final Map<UUID, Set<String>> DOWN = new HashMap<>();

    private static long now(ServerPlayer p) { return p.getServer().overworld().getGameTime(); }

    public static Press of(ServerPlayer p) {
        Press as = AS.get(p.getUUID());
        if (as != null) return as;
        if (dodged(p)) return DODGE;
        if (p.isShiftKeyDown() || Soaring.descending(p)) return SNEAK;
        if (airborne(p)) return AIR;
        return p.isSprinting() ? SPRINT : TAP;
    }

    /** While {@code doing} runs, whatever's asked was pressed {@code how}: a mimic does a move the way they saw it done (mimicry/Copies). */
    public static <T> T as(ServerPlayer p, Press how, java.util.function.Supplier<T> doing) {
        Press before = AS.put(p.getUUID(), how);
        try { return doing.get(); } finally { if (before == null) AS.remove(p.getUUID()); else AS.put(p.getUUID(), before); }
    }
    private static final Map<UUID, Press> AS = new HashMap<>();

    /** Off the ground by more than a step, and not in water, on a ladder or riding. */
    public static boolean airborne(ServerPlayer p) {
        return !p.onGround() && !p.isInWaterOrBubble() && !p.onClimbable() && !p.isPassenger()
                && p.level().noCollision(p, p.getBoundingBox().move(0, -.6, 0));
    }

    /** A fighting style's dodge just happened ({@code foe}: whose blow it evaded, or null). */
    public static void dodge(ServerPlayer p, LivingEntity foe) {
        DODGES.put(p.getUUID(), new Dodged(p, now(p) + (foe == null ? AFTER_DODGE : AFTER_EVADE), foe == null ? null : foe.getUUID()));
    }

    public static boolean dodged(ServerPlayer p) {
        Dodged d = DODGES.get(p.getUUID());
        return d != null && d.player == p && now(p) <= d.until;
    }

    /** Whoever's blow the last dodge evaded, if they still stand; the press that uses it spends it ({@link #spend}). */
    public static LivingEntity evaded(ServerPlayer p) {
        Dodged d = DODGES.get(p.getUUID());
        return d != null && d.foe != null && p.serverLevel().getEntity(d.foe) instanceof LivingEntity foe && foe.isAlive() ? foe : null;
    }

    /** One dodge earns one move. */
    public static void spend(ServerPlayer p) { DODGES.remove(p.getUUID()); }

    public static void down(ServerPlayer p, String move) { DOWN.computeIfAbsent(p.getUUID(), id -> new HashSet<>()).add(move); }

    /** True if the key was down. */
    public static boolean up(ServerPlayer p, String move) {
        Set<String> down = DOWN.get(p.getUUID());
        return down != null && down.remove(move);
    }

    public static boolean held(ServerPlayer p, String move) {
        Set<String> down = DOWN.get(p.getUUID());
        return down != null && down.contains(move);
    }

    public static void forget(ServerPlayer p) { DODGES.remove(p.getUUID()); DOWN.remove(p.getUUID()); }

    public static void clear() { DODGES.clear(); DOWN.clear(); }
}

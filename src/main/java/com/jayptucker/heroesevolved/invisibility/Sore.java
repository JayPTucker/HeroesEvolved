package com.jayptucker.heroesevolved.invisibility;

import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.styles.Piece;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/** What a small one does: round a fist, so it can't be swung; round a head, so nobody hears it; and a hand that's hit something it couldn't see. */
public final class Sore {
    private static final Map<UUID, Long> FISTS = new HashMap<>(), HANDS = new HashMap<>(), HUSHED = new java.util.concurrent.ConcurrentHashMap<>(), AGAIN = new HashMap<>();
    private static final java.util.Set<net.minecraft.world.entity.Mob> MUTED = new java.util.HashSet<>();
    private static volatile long time;
    private Sore() {}
    private static long now(LivingEntity t) { return t.level().getServer().overworld().getGameTime(); }

    /** A bubble of any sort holds a player two seconds, and nothing holds a boss for more than one. */
    public static int ticks(LivingEntity t, int most) { return Casts.boss(t) ? Math.min(most, ForceGeometry.BOSS_TICKS) : t instanceof Player ? Math.min(most, ForceGeometry.PLAYER_TICKS) : most; }
    /** Whether they can be put in one: not again within eight seconds, if they're a player. */
    public static boolean takes(LivingEntity t) { return !(t instanceof Player) || AGAIN.getOrDefault(t.getUUID(), -1000L) <= now(t); }
    static void took(LivingEntity t, int ticks) { if (t instanceof Player) AGAIN.put(t.getUUID(), now(t) + ticks + ForceGeometry.AGAIN); }

    /** Their next blow's only half of one. */
    static void fist(ServerPlayer p, LivingEntity t, int ticks) {
        HANDS.put(t.getUUID(), now(t) + ticks);
        ForceMoves.show(p, Piece.FORCE_SMACK, t.position().add(0, t.getBbHeight() * .6, 0).lerp(p.position().add(0, 1.2, 0), .35), t.position().add(0, t.getBbHeight() * .6, 0), .7, null);
        ForceMoves.sound(p, t.position(), SoundEvents.SHIELD_BLOCK, .8F, 1.5F);
    }
    static void hold(ServerPlayer p, LivingEntity t) {
        int ticks = ticks(t, ForceGeometry.BUBBLE_TICKS);
        FISTS.put(t.getUUID(), now(t) + ticks); took(t, ticks);
        ForceMoves.show(p, Piece.FORCE_MITT, t.position(), t.position(), ticks / 20.0, t, 0);
        ForceMoves.sound(p, t.position(), SoundEvents.AMETHYST_BLOCK_CHIME, 1, 1.5F);
    }
    /** They can't swing, and there's nothing round the fist to see. */
    static void noSwing(LivingEntity t, int ticks) { FISTS.put(t.getUUID(), now(t) + ticks); }
    static void hush(ServerPlayer p, LivingEntity t, int most) {
        int ticks = ticks(t, most);
        HUSHED.put(t.getUUID(), now(t) + ticks); time = now(t); took(t, ticks);
        if (t instanceof net.minecraft.world.entity.Mob m && !m.isSilent()) { com.jayptucker.heroesevolved.newpower.Lent.VOICE.take(m); MUTED.add(m); }
        ForceMoves.show(p, Piece.FORCE_MITT, t.position(), t.position(), ticks / 20.0, t, 1);
    }
    public static boolean held(LivingEntity t) { return FISTS.getOrDefault(t.getUUID(), -1L) > now(t); }
    public static boolean hushed(LivingEntity t) { return !HUSHED.isEmpty() && HUSHED.getOrDefault(t.getUUID(), -1L) > now(t); }

    /** Whether a person's own voice gets out (asked on voice chat's thread). */
    public static boolean muffled(UUID id) { Long until = HUSHED.get(id); return until != null && until > time; }
    /** Whether {@code called} is only after {@code t} because somebody who can't be heard is. */
    static boolean unheard(net.minecraft.world.entity.Mob called, LivingEntity t) {
        if (HUSHED.isEmpty() || hushed(called) || called.getLastHurtByMob() == t || called.hasLineOfSight(t)) return false;
        return !called.level().getEntitiesOfClass(LivingEntity.class, called.getBoundingBox().inflate(24), h -> hushed(h) && h.getLastHurtByMob() == t).isEmpty();
    }

    /** Asked before a blow of theirs is anything. True if there isn't one. */
    static boolean stops(LivingIncomingDamageEvent event) {
        if (!(event.getSource().getDirectEntity() instanceof LivingEntity by) || by == event.getEntity() || by.level().isClientSide) return false;
        if (held(by)) { event.setCanceled(true); return true; }
        Long sore = HANDS.remove(by.getUUID());
        if (sore != null && sore > now(by)) event.setAmount(event.getAmount() * .5F);
        return false;
    }
    static void tick(long now) {
        time = now;
        if (!MUTED.isEmpty()) MUTED.removeIf(m -> { if (hushed(m) && !m.isRemoved()) return false; com.jayptucker.heroesevolved.newpower.Lent.VOICE.back(m); return true; });
        if (time % 40 != 0) return;
        for (Map<UUID, Long> m : java.util.List.of(FISTS, HANDS, HUSHED, AGAIN)) m.values().removeIf(t -> t < time);
    }
    static void clear() { FISTS.clear(); HANDS.clear(); HUSHED.clear(); AGAIN.clear(); for (var m : MUTED) com.jayptucker.heroesevolved.newpower.Lent.VOICE.back(m); MUTED.clear(); }
}

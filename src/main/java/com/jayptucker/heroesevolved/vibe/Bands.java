package com.jayptucker.heroesevolved.vibe;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.network.ScreenTintPayload;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The bands of humming light round a viber's forearms. Unlike every other power's reserve they start empty and are earned:
 * each blow in time ({@link Beats#strike}) puts one on, and {@link #LAST} ticks without one they slip off again one by one.
 * What is worn makes everything bigger: rings throw further, doors open sooner. The glow is Feedback's: every band on and one
 * more in time, and it is ready. Let go, everything within {@link #REACH} keeps the viber's own beat, and afterwards they are
 * Out of Tune: no beat, no doors and no hearing, until it passes or a friend lands a blow beside them.
 */
public final class Bands extends Reserve {
    public static final Bands BANDS = new Bands();
    /** Ticks without a blow in time before the first band slips, and between one and the next. */
    static final int LAST = 120, SLIPS = 12;
    /** Out of Tune: at least this long, and a second more for each second they stayed past the safe eight. */
    static final int SILENCE = 40, LONGEST = 360;
    /** How far Feedback reaches. */
    public static final double REACH = 16;
    private final Map<UUID, Long> matched = new HashMap<>();
    private final Map<UUID, Beats.Tempo> own = new HashMap<>();

    private Bands() { super(ModAbilities.VIBE_ID); }

    /** Three at Level 1, five at 10, seven at 20. */
    public static int most(int level) { return level >= 20 ? 7 : level >= 10 ? 5 : 3; }

    @Override public double capacity(ServerPlayer p) { return most(VibeMoves.level(p)); }

    /** They begin bare: a band is always one that was struck for. */
    @Override public Pool pool(ServerPlayer p) {
        boolean fresh = pools().stream().noneMatch(x -> x.player == p);
        Pool pool = super.pool(p);
        if (fresh) pool.amount = 0;
        return pool;
    }

    @Override protected double income(ServerPlayer p, Pool pool) {
        if (pool.amount <= 0) return 0;
        long quiet = now(p) - matched.getOrDefault(p.getUUID(), -1000L) - LAST;
        if (quiet < 0 || quiet % SLIPS != 0) return 0;
        pool.glow = 0;
        return -1;
    }
    @Override protected int spentTicks(ServerPlayer p, int held) { return SILENCE + Math.max(0, held - SAFE_TICKS); }
    @Override protected int flags(ServerPlayer p) { return VibeMoves.flags(p); }

    public int worn(ServerPlayer p) { return surging(p) ? (int) capacity(p) : (int) Math.round(of(p)); }
    /** 0 with none on, 1 with them all: how much of everything they add. */
    public double share(ServerPlayer p) { return surging(p) ? 1 : of(p) / Math.max(1, capacity(p)); }

    /** A blow in time: one more band, or with them all on, Feedback. */
    void matched(ServerPlayer p) {
        if (surging(p) || spent(p)) return;
        matched.put(p.getUUID(), now(p));
        Pool pool = pool(p);
        if (pool.amount < capacity(p) - 1e-6) give(p, 1, false);
        else if (pool.glow < 1) {
            pool.glow = 1;
            VibeMoves.say(p, "vibe.heroesevolved.feedback_ready");
            VibeMoves.sound(p, p.position(), ModSounds.VIBE_ECHO.get(), .8F, 1.7F);
        }
        sync(p, false);
    }

    // ---- Feedback

    Beats.Tempo tempo(ServerPlayer p) { return own.computeIfAbsent(p.getUUID(), id -> new Beats.Tempo(p.level().getGameTime(), 20)); }
    boolean keeps(Beats.Tempo tempo) { return own.containsValue(tempo); }

    @Override protected void surgeStarted(ServerPlayer p, Pool pool) {
        pool.amount = capacity(p);
        own.put(p.getUUID(), new Beats.Tempo(p.level().getGameTime(), 20));
        VibeMoves.pose(p, ArmPose.VIBE_FEEDBACK, 26);
        VibeMoves.show(p, Piece.VIBE_FEEDBACK, p.position(), p.position().add(0, 1, 0), REACH, p);
        VibeMoves.sound(p, p.position(), ModSounds.VIBE_COLLAPSE.get(), 1.2F, 1.5F);
        VibeMoves.sound(p, p.position(), ModSounds.VIBE_PULSE.get(), 1.2F, .6F);
        VibeMoves.say(p, "vibe.heroesevolved.feedback");
    }

    @Override protected void surged(ServerPlayer p, Pool pool, int over) {
        if (over >= LONGEST - SAFE_TICKS) { endSurge(p); return; }
        if (over == 1) VibeMoves.say(p, "vibe.heroesevolved.feedback_over");
        int age = (int) (now(p) - pool.surgeAt);
        matched.put(p.getUUID(), now(p));
        if (age % 10 == 0) for (LivingEntity t : com.jayptucker.heroesevolved.combat.StyleHits.foes(p, p.position(), REACH)) {
            Beats.Beat b = Beats.feel(p, t);
            if (b != null && !Beats.boss(t)) Beats.join(b, tempo(p));
        }
        // Loose things on the ground dance.
        if (age % 10 == 5) for (ItemEntity item : p.serverLevel().getEntitiesOfClass(ItemEntity.class, new AABB(p.position(), p.position()).inflate(REACH), ItemEntity::onGround)) {
            item.setDeltaMovement(item.getDeltaMovement().add((p.getRandom().nextDouble() - .5) * .06, .16, (p.getRandom().nextDouble() - .5) * .06));
            item.hasImpulse = true;
        }
        if (age % 20 == 0 && age > 0) {
            VibeMoves.show(p, Piece.VIBE_FEEDBACK_BEAT, p.position(), p.position().add(0, 1, 0), REACH, p);
            VibeMoves.sound(p, p.position(), ModSounds.VIBE_PULSE.get(), .9F, .55F + Math.min(.6F, age / 400F));
        }
    }

    @Override protected void surgeEnded(ServerPlayer p, Pool pool, int held) {
        own.remove(p.getUUID());
        pool.amount = 0;
        VibeBreaches.close(p);
        for (LivingEntity t : Beats.known(p)) Beats.closed(t);
        if (!p.isAlive()) return;
        VibeMoves.pose(p, ArmPose.VIBE_DEAF, 20);
        VibeMoves.say(p, "vibe.heroesevolved.out_of_tune");
        VibeMoves.show(p, Piece.VIBE_SILENCE, p.position(), p.position().add(0, 1, 0), spentTicks(p, held), p);
        ScreenTintPayload.send(p, 0x660A1830, Math.min(100, spentTicks(p, held)), ScreenTintPayload.Style.VIGNETTE);
    }

    /** A friend landed a blow beside them: there is the beat again. */
    void mend(ServerPlayer p) {
        if (!spent(p)) return;
        pool(p).spentUntil = -1000;
        sync(p, true);
        VibeMoves.show(p, Piece.VIBE_SHAKE, p.position().add(0, 1, 0), p.position().add(1, 1, 0), 2, p);
        VibeMoves.sound(p, p.position(), ModSounds.VIBE_ECHO.get(), .9F, 1.3F);
        VibeMoves.say(p, "vibe.heroesevolved.back_in_tune");
    }

    /** The console's hand: so many on, as if they had just been earned. */
    void set(ServerPlayer p, double bands) { matched.put(p.getUUID(), now(p)); pool(p).amount = Math.clamp(bands, 0, capacity(p)); sync(p, true); }
    void ready(ServerPlayer p, boolean on) { if (on) set(p, 99); pool(p).glow = on ? 1 : 0; sync(p, true); }
    void silence(ServerPlayer p, int ticks) { Pool pool = pool(p); if (pool.surging) endSurge(p); pool.amount = 0; pool.glow = 0; pool.spentUntil = now(p) + ticks; sync(p, true); }

    /** Whoever is Out of Tune within hearing of a friend's blow. */
    static void friendStruck(ServerPlayer friend, Vec3 at) {
        for (Pool pool : BANDS.pools()) if (pool.player != friend && BANDS.spent(pool.player) && pool.player.level() == friend.level()
                && pool.player.position().distanceToSqr(at) < 36 && com.jayptucker.heroesevolved.team.Allies.allied(pool.player, friend)) BANDS.mend(pool.player);
    }

    @Override public void forget(ServerPlayer p) { super.forget(p); matched.remove(p.getUUID()); own.remove(p.getUUID()); }
    @Override public void clear() { super.clear(); matched.clear(); own.clear(); }
    static List<Pool> all() { return BANDS.pools(); }
}

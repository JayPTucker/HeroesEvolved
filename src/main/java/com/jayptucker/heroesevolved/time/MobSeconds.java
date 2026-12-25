package com.jayptucker.heroesevolved.time;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.cutscene.CutsceneGuard;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.speed.SpeedService;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * The same rule in anyone else's hands: Sylar, Peter and whoever else is gifted with Space-Time but isn't a player. Their touch takes your
 * next second too ({@link Seconds} says whose can be taken), a mark lights behind their shoulders, and a move that stops you for longer
 * spends what they have. Holding somebody still is the fight's own to do ({@code gifted/GiftedMob}, {@code story/sylar}); this says for how
 * long, and shows it.
 */
public final class MobSeconds {
    /** What a touch of theirs costs you: less than a second of anyone's is all they are quick enough to get out of a player. */
    public static final int TOUCH = 14;
    /** The most they ever carry. */
    public static final int MOST = 6;
    private static final Map<LivingEntity, Integer> MARKS = new WeakHashMap<>();

    private MobSeconds() {}

    /** Whether {@code t}'s time can be stopped by them at all: not somebody whose own power it is, nor faster than it. */
    public static boolean could(LivingEntity t) {
        return t.isAlive() && Seconds.lives(t) && !holds(t) && !SpeedService.outrunsTime(t)
                && !(t instanceof ServerPlayer p && CutsceneGuard.watching(p));
    }

    private static boolean holds(LivingEntity t) {
        return t instanceof ServerPlayer p ? SpaceTimeService.wields(p) : ModAbilities.TIME_MANIPULATION_ID.equals(GiftedMobs.powerOf(t));
    }

    /**
     * {@code by} touches {@code t}: how many ticks to hold them for, 0 if there is no second to be had (the same one has to live a while
     * before it can be robbed again, whoever does it).
     */
    public static int take(LivingEntity by, LivingEntity t, int ticks) {
        if (ticks <= 0 || !could(t) || Seconds.wait(t) > 0) return 0;
        Seconds.robbed(t, ticks);
        show(by, t, ticks);
        return ticks;
    }

    /** {@code t} is stopped for {@code ticks} by {@code by}, and the second goes to them: what it looks like, however it was done. */
    public static void show(LivingEntity by, LivingEntity t, int ticks) {
        if (!(by.level() instanceof ServerLevel level)) return;
        int now = MARKS.merge(by, 1, (a, b) -> Math.min(MOST, a + b));
        TimeGeometry.stopped(level, t, ticks, ticks);
        TimeGeometry.show(level, Piece.SECOND_TAKEN, t.getBoundingBox().getCenter(), by.position().add(0, by.getBbHeight() * .78, 0), now, by);
        TimeGeometry.show(level, Piece.TIME_DIAL, by.position(), by.getEyePosition(), now, by);
        level.playSound(null, t.getX(), t.getY(), t.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, .9F, .7F + .05F * now);
    }

    /** Everything they had, gone on something big. */
    public static int spend(LivingEntity by) {
        Integer had = MARKS.remove(by);
        if (had == null) return 0;
        if (by.level() instanceof ServerLevel level) TimeGeometry.show(level, Piece.TIME_DIAL, by.position(), by.getEyePosition(), 0, by);
        return had;
    }

    public static int count(LivingEntity by) { return MARKS.getOrDefault(by, 0); }
}

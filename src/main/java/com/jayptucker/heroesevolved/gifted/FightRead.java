package com.jayptucker.heroesevolved.gifted;

import net.minecraft.core.BlockPos;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.FlyingMob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * What a fight asks of whoever holds a power, read the same way by everyone who does: Peter ({@code PeterPick}), and every
 * gifted mob that isn't a renegade (whose moves come in a rotation to learn, {@link RenegadeFight}). An area blow answers
 * foes who stand together, a reaching one a foe in the air, and a move that helps nobody now is left alone.
 */
public final class FightRead {
    /** The foe: how far off it is, whether it has company, whether it is in the air. */
    public record Moment(double distance, boolean crowd, boolean flier) {}

    /** Foes this near the one it fights are one crowd; two are enough for a mob, whose foes are players. */
    static final double CROWD = 6;
    static final int CROWD_SIZE = 2;
    /** A foe this far over the ground under it is in the air. */
    static final double AIRBORNE = 2.5;
    /** Below this share of its health a healing move is worth its time. */
    static final float HURT = .75F;

    private FightRead() {}

    /** A blow that lands on a spot or all round, not on one body ({@link GiftGeometry}). */
    public static boolean area(MobMoves.Move move) {
        return GiftGeometry.around(move.id()) > 0 || GiftGeometry.marked(move.id()) > 0 || GiftGeometry.laned(move.id()) != null;
    }
    /** A blow aimed from afar: it needs sight and reaches 14 blocks or more. */
    public static boolean reaching(MobMoves.Move move) { return move.needsSight() && move.maxRange() >= 14 && GiftGeometry.around(move.id()) == 0; }

    /** Whether {@code e} is in the air: a flying mob, or {@link #AIRBORNE} over the ground under it. */
    public static boolean flier(LivingEntity e) {
        if (e instanceof FlyingMob || e instanceof net.minecraft.world.entity.boss.wither.WitherBoss) return true;
        if (e.onGround() || e.isPassenger() || e.isInWater()) return false;
        BlockPos.MutableBlockPos at = e.blockPosition().mutable();
        for (int i = 0; i <= Math.ceil(AIRBORNE); i++) {
            if (!e.level().getBlockState(at).getCollisionShape(e.level(), at).isEmpty()) return false;
            at.move(0, -1, 0);
        }
        return true;
    }

    /** How well {@code move} answers {@code m}: 4 for each thing it is made for, less for the one it did last. */
    public static int answers(MobMoves.Move move, Moment m, @Nullable String last) {
        return (move.signature() ? 3 : 2) + (m.crowd && area(move) ? 4 : 0) + (m.flier && reaching(move) ? 4 : 0) - (move.id().equals(last) ? 1 : 0);
    }

    static Moment moment(GiftedMob g, LivingEntity target) {
        int crowd = 0;
        for (LivingEntity e : MobMoves.foes(g, target.position(), CROWD)) if (e != target) crowd++;
        return new Moment(g.mob.distanceTo(target), crowd + 1 >= CROWD_SIZE, flier(target));
    }

    /** Whether {@code move} would do {@code g} any good now: it doesn't mend what isn't hurt, or arm itself twice. */
    static boolean useful(GiftedMob g, MobMoves.Move move) {
        return switch (move.id()) {
            case "blood_mend" -> hurt(g.mob) || MobMoves.allies(g, g.mob.position(), 6).stream().anyMatch(FightRead::hurt);
            case "matter_shield" -> !g.mob.hasEffect(MobEffects.ABSORPTION);
            case "supercharge_side" -> !MobMoves.side(g, 10).isEmpty();
            case "apex_form" -> g.grownUntil <= g.now();
            default -> true;
        };
    }
    private static boolean hurt(LivingEntity e) { return e.getHealth() < e.getMaxHealth() * HURT; }

    /** The one of {@code options} that suits the moment best, or null if none would do any good. */
    static @Nullable MobMoves.Move pick(GiftedMob g, List<MobMoves.Move> options, LivingEntity target) {
        Moment m = moment(g, target);
        MobMoves.Move best = null;
        double most = Double.NEGATIVE_INFINITY;
        for (MobMoves.Move move : options) {
            if (!useful(g, move)) continue;
            // (One it can do from where it stands is worth a little more than one it must walk for.)
            boolean here = m.distance >= move.minRange() && m.distance <= move.maxRange();
            double score = answers(move, m, g.lastMove) + (here ? 1 : 0) + g.mob.getRandom().nextDouble();
            if (score > most) { best = move; most = score; }
        }
        return best;
    }

    /** The way from {@code g} to {@code e}, level. */
    static Vec3 toward(GiftedMob g, LivingEntity e) { return MobMoves.flat(e.position().subtract(g.mob.position())); }
}

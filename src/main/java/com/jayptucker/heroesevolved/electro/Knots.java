package com.jayptucker.heroesevolved.electro;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.ProjectileRanges;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.electro.ElectroMoves.Move;
import com.jayptucker.heroesevolved.grid.GridDisruption;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Shots;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static com.jayptucker.heroesevolved.config.HeroesEvolvedConfig.COMMON;
import static com.jayptucker.heroesevolved.electro.ElectroGeometry.*;

/**
 * Ball Lightning: a knot of current that goes along at its own pace and joins whoever it passes to the line, one after
 * another. It never bursts on a foe. Fed in the palm, it bursts into as many lines as it was given rungs; hung in the air,
 * it is a post the line bends round.
 */
public final class Knots {
    private static final double SPEED = .55, PASSES = 3;
    /** How long one hangs, and the rest of a held palm's timing. */
    static final int HANGS = 200, FEEDS = 8, FED_FOR = 100;

    private Knots() {}

    static boolean press(ServerPlayer p, Press how) {
        switch (how) {
            case TAP -> {
                ElectroMoves.pose(p, ArmPose.ELECTRO_CUP, 16);
                Vec3 palm = ElectroMoves.hand(p);
                ElectroMoves.show(p, Piece.ELECTRO_DRAW, palm, palm, 3.1, p);
                ElectroMoves.sound(p, p.position(), SoundEvents.BREEZE_SHOOT, .8F, 1.8F);
                Casts.start(new Palm(p));
            }
            case AIR -> {
                // Dropped: it splits as it lands, and rolls out over the ground in a ring.
                ElectroMoves.pose(p, ArmPose.ELECTRO_GROUND, 12);
                Vec3 at = ground(p, p.position());
                for (int i = 0; i < 6; i++) {
                    double a = Math.toRadians(p.getYRot() + i * 60);
                    Casts.start(new Knot(p, Way.ROLL, at.add(0, .5, 0), new Vec3(-Math.sin(a), 0, Math.cos(a)).scale(.42), .32, 16));
                }
                ElectroMoves.show(p, Piece.ELECTRO_ARC, ElectroMoves.hand(p), at, 1, null);
                ElectroMoves.show(p, Piece.ELECTRO_PULSE, at, at, 2.5, null);
                ElectroMoves.sound(p, at, ModSounds.ELECTRO_BOLT.get(), .7F, 1.15F);
            }
            case SPRINT -> {
                ElectroMoves.pose(p, ArmPose.ELECTRO_CAST, 10);
                Casts.start(new Knot(p, Way.AHEAD, ElectroMoves.hand(p), p.getLookAngle().scale(SPEED), .47, 60));
                ElectroMoves.sound(p, p.position(), SoundEvents.BREEZE_SHOOT, .7F, 1.9F);
            }
            case SNEAK -> hang(p, p.getEyePosition().add(p.getLookAngle().scale(1.6)), HANGS);
            case DODGE -> hang(p, p.position().add(0, 1.1, 0).subtract(p.getDeltaMovement().multiply(1, 0, 1).scale(2)), 60);
        }
        return true;
    }

    /** Leaves one standing: it joins the line itself, and joins on whoever walks by. */
    private static void hang(ServerPlayer p, Vec3 at, int ticks) {
        at = StyleHits.reach(p, p.getEyePosition(), at.subtract(p.getEyePosition()).normalize(), at.distanceTo(p.getEyePosition()));
        ElectroMoves.pose(p, ArmPose.ELECTRO_CUP, 12);
        Knot knot = Casts.start(new Knot(p, Way.HANG, at, Vec3.ZERO, .5, ticks));
        int paid = Rungs.RUNGS.lay(p, 1);
        if (paid > 0 || Rungs.RUNGS.surging(p)) Circuit.linkKnot(p, knot, paid);
        ElectroMoves.sound(p, at, ModSounds.ELECTRO_ZAP.get(), .6F, .9F);
    }

    static Vec3 ground(ServerPlayer p, Vec3 at) {
        BlockHitResult hit = p.serverLevel().clip(new ClipContext(at.add(0, .5, 0), at.add(0, -12, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        return hit.getLocation();
    }

    /** In the slinging hand. A tap leaves on {@link ElectroGeometry#SLING}; held, it is fed a rung every {@link #FEEDS} ticks. */
    static final class Palm extends ElectroMoves.Busy {
        private int fed, paid;
        private boolean feeding, gone;
        Palm(ServerPlayer p) { super(p); }

        @Override protected boolean tick() {
            boolean held = Press.held(p, Move.BALL.key);
            if (!feeding) {
                if (age < SLING) return true;
                if (!held) { sling(p); return false; }
                if (age < Press.HOLD) return true;
                feeding = true;
                ElectroMoves.flag(p, ElectroMoves.FEEDING, true);
                ElectroMoves.pose(p, ArmPose.ELECTRO_FEED, FED_FOR + 10);
            }
            if ((age - Press.HOLD) % FEEDS == 0 && (Rungs.RUNGS.surging(p) ? fed < 7 : Rungs.RUNGS.home(p) > 0)) {
                paid += Rungs.RUNGS.lay(p, 1); fed++;
                ElectroMoves.sound(p, p.position(), ModSounds.ELECTRO_ZAP.get(), .5F, .8F + .1F * fed);
                ElectroMoves.show(p, Piece.ELECTRO_PRIME, ElectroMoves.hand(p), ElectroMoves.hand(p), .3 + .07 * fed, p);
            }
            if (held && age < Press.HOLD + FED_FOR) return true;
            burst();
            return false;
        }

        /** Let go: as many lines at once as it was given rungs, each to a foe in front. */
        private void burst() {
            Vec3 at = ElectroMoves.hand(p), aim = p.getLookAngle();
            back();
            List<LivingEntity> foes = StyleHits.foes(p, at, 11).stream().filter(t -> Casts.centre(t).subtract(at).normalize().dot(aim) > .1 && ElectroService.visible(p, p.getEyePosition(), Casts.centre(t)))
                    .sorted(Comparator.comparingDouble(t -> t.distanceToSqr(p) + (Circuit.on(p, t) ? 200 : 0))).limit(Math.max(1, fed)).toList();
            int left = Math.max(1, fed);
            for (LivingEntity t : foes) {
                ElectroMoves.show(p, Piece.ELECTRO_ARC, at, Casts.centre(t), 1.4, null);
                ElectroService.shock(p, t, ElectroMoves.damage(p, BOLT));
                Circuit.link(p, t, 1, false); left--;
            }
            // More rungs than foes: what is over winds round the nearest.
            if (left > 0 && !foes.isEmpty()) Circuit.link(p, foes.getFirst(), left, false);
            ElectroMoves.show(p, Piece.ELECTRO_PULSE, at, at, 2 + fed * .5, null);
            ElectroMoves.sound(p, at, ModSounds.ELECTRO_BOLT.get(), .9F, 1.05F);
            ElectroMoves.pose(p, ArmPose.ELECTRO_RELEASE, 12);
            ElectroService.flashLight(level, at, 4);
        }

        /** What it was given is theirs again, to lay as lines, or to keep if they were stopped. */
        private void back() { if (!gone) Rungs.RUNGS.home(p, paid); gone = true; }

        @Override protected void end() { back(); ElectroMoves.flag(p, ElectroMoves.FEEDING, false); }
    }

    private static void sling(ServerPlayer p) {
        Vec3 from = ElectroMoves.hand(p), aim = p.getLookAngle().normalize();
        if (ElectroMoves.has(p, "marbles")) {
            Set<LivingEntity> taken = new HashSet<>();
            for (int i = -1; i <= 1; i++) {
                Knot k = Casts.start(new Knot(p, Way.MARBLE, from, aim.yRot((float) (i * .32)).scale(SPEED * 1.1), .3, 60));
                k.prey = StyleHits.foes(p, p.position().add(aim.scale(9)), 12).stream().filter(t -> taken.stream().noneMatch(o -> o == t) && !Circuit.on(p, t))
                        .min(Comparator.comparingDouble(t -> t.distanceToSqr(p))).orElse(null);
                if (k.prey != null) taken.add(k.prey);
            }
        } else if (ElectroMoves.has(p, "beach_ball")) Casts.start(new Knot(p, Way.BALL, from.add(aim.multiply(1, 0, 1).normalize().scale(.8)), StyleHits.level(p).scale(.42), 1, 90));
        else Casts.start(new Knot(p, Way.DRIFT, from, aim.scale(SPEED), .47, (int) (ProjectileRanges.BALL_LIGHTNING / SPEED)));
        ElectroMoves.sound(p, from, ModSounds.ELECTRO_ZAP.get(), .5F, .95F);
    }

    enum Way { DRIFT, AHEAD, HANG, ROLL, MARBLE, BALL }

    /** One loose in the world. It goes on when its owner is silenced: it has already left. */
    public static final class Knot extends ElectroMoves.Current {
        final Way way;
        private final double size;
        private final int life;
        Vec3 at, velocity;
        LivingEntity prey;
        private double travelled;
        private int joined, homeAt;
        private final Set<Integer> met = new HashSet<>();

        Knot(ServerPlayer p, Way way, Vec3 at, Vec3 velocity, double size, int life) { super(p); this.way = way; this.at = at; this.velocity = velocity; this.size = size; this.life = life; }
        @Override protected boolean loose() { return true; }
        public Vec3 at() { return at; }
        public int joined() { return joined; }

        @Override protected boolean tick() {
            if (homeAt > 0) {
                if (age < homeAt) return true;
                ElectroMoves.sound(p, p.position(), ModSounds.ELECTRO_ARC.get(), .5F, 1.3F);
                return false;
            }
            if (age > life) return done();
            if (!move()) return done();
            if (age % 2 == 1) ElectroMoves.show(p, Piece.ELECTRO_ORB, at, at.add(velocity.lengthSqr() < 1e-4 ? new Vec3(0, .01, 0) : velocity), size, null);
            if (age % 3 == 0) join();
            if (way == Way.BALL) for (Projectile shot : Shots.near(p, at, 1.6)) {
                ElectroMoves.show(p, Piece.ELECTRO_PULSE, shot.position(), shot.position(), .5, null);
                shot.discard();
            }
            if (age % 10 == 0) ElectroMoves.sound(p, at, ModSounds.ELECTRO_ZAP.get(), .3F, way == Way.BALL ? .7F : 1.1F);
            return way != Way.MARBLE || joined == 0;
        }

        /** Whoever it passes joins the line, each once. */
        private void join() {
            double near = way == Way.ROLL ? 1.6 : way == Way.BALL ? 2.3 : way == Way.MARBLE ? 1.7 : PASSES;
            for (LivingEntity t : StyleHits.foes(p, at, near)) {
                if (met.contains(t.getId()) || !ElectroService.visible(p, at, Casts.centre(t))) continue;
                met.add(t.getId()); joined++;
                ElectroMoves.show(p, Piece.ELECTRO_ARC, at, Casts.centre(t), 1, null);
                ElectroService.shock(p, t, ElectroMoves.damage(p, KNOT * (way == Way.BALL ? 1.5 : 1)));
                Circuit.link(p, t, 1, false);
                if (way == Way.BALL) StyleHits.shove(t, velocity.normalize().scale(.6).add(0, .3, 0));
                ElectroService.flashLight(level, at, 2);
                if (way == Way.MARBLE) return;
            }
        }

        private boolean move() {
            switch (way) {
                case HANG -> { return true; }
                case AHEAD -> {
                    // It runs ahead of its owner at their pace, always just out of reach.
                    Vec3 to = p.getEyePosition().add(StyleHits.level(p).scale(Math.min(9, 2 + age * .4))).subtract(0, .5, 0);
                    velocity = to.subtract(at).scale(.35);
                    if (velocity.length() > 1.4) velocity = velocity.normalize().scale(1.4);
                }
                case ROLL, BALL -> {
                    // Over the ground, up a step and down a drop.
                    Vec3 floor = ground(p, at.add(velocity).add(0, 1, 0));
                    double want = floor.y + (way == Way.BALL ? 1.05 : .45);
                    velocity = new Vec3(velocity.x, Math.clamp(want - at.y, -.7, .6), velocity.z);
                }
                case MARBLE -> {
                    if (prey == null || !prey.isAlive()) prey = StyleHits.foes(p, at, 10).stream().filter(t -> !Circuit.on(p, t)).min(Comparator.comparingDouble(t -> t.position().distanceToSqr(at))).orElse(null);
                    if (prey != null) velocity = velocity.scale(.7).add(Casts.centre(prey).subtract(at).normalize().scale(SPEED * .5));
                }
                default -> {
                    // It curves gently toward the nearest foe ahead that isn't on the line.
                    Vec3 heading = velocity.normalize();
                    LivingEntity near = StyleHits.foes(p, at, 7).stream().filter(t -> !met.contains(t.getId()) && Casts.centre(t).subtract(at).normalize().dot(heading) > .3)
                            .min(Comparator.comparingDouble(t -> t.position().distanceToSqr(at))).orElse(null);
                    if (near != null) velocity = heading.scale(.85).add(Casts.centre(near).subtract(at).normalize().scale(.15)).normalize().scale(SPEED);
                }
            }
            Vec3 next = at.add(velocity);
            if (!level.hasChunkAt(BlockPos.containing(next)) || !level.getWorldBorder().isWithinBounds(BlockPos.containing(next))) return false;
            BlockHitResult wall = level.clip(new ClipContext(at, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
            if (wall.getType() != HitResult.Type.MISS) {
                at = wall.getLocation().subtract(velocity.normalize().scale(.05));
                if (way == Way.ROLL || way == Way.BALL || way == Way.AHEAD) { velocity = Vec3.ZERO; return way == Way.AHEAD; }
                return false;
            }
            travelled += velocity.length();
            at = next;
            return travelled < ProjectileRanges.BALL_LIGHTNING;
        }

        /** Spent. One that met nobody turns and flies back to the hand; the rest pop, and lash into any machine beside them. */
        private boolean done() {
            if (joined == 0 && way == Way.DRIFT && at.distanceToSqr(p.position()) < 70 * 70
                    && level.clip(new ClipContext(at, at.add(velocity), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() == HitResult.Type.MISS) {
                homeAt = age + ORB_HOME;
                ElectroMoves.show(p, Piece.ELECTRO_RETURN, at, chest(p.position()), .47, p);
                return true;
            }
            double wide = way == Way.BALL ? 3 : 1.8;
            for (BlockPos machine : GridDisruption.chargeArea(p, level, BlockPos.containing(at), 2, COMMON.gridLightningCharge.get(), 3)) ElectroMoves.show(p, Piece.ELECTRO_ARC, at, Vec3.atCenterOf(machine), 1, null);
            Conduction.intoBlock(p, level, BlockPos.containing(at), at, ElectroMoves.damage(p, KNOT));
            ElectroMoves.show(p, Piece.ELECTRO_PULSE, at, at, wide, null);
            level.playSound(null, at.x, at.y, at.z, ModSounds.ELECTRO_ZAP.get(), SoundSource.PLAYERS, .7F, .8F);
            return false;
        }
    }
}

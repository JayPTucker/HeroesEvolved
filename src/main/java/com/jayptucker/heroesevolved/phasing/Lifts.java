package com.jayptucker.heroesevolved.phasing;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Rock Strike, six ways: a stone comes up out of the ground, and there is a hole the shape of it. */
final class Lifts {
    private Lifts() {}

    static boolean press(ServerPlayer p, Press how) {
        return switch (how) {
            case AIR -> kick(p);
            case SPRINT -> scoop(p);
            case SNEAK -> from(p);
            case DODGE -> between(p);
            default -> lift(p);
        };
    }

    /** The block of earth two ahead of them, or nearer, or right under them. */
    private static BlockPos ahead(ServerPlayer p) {
        Vec3 fwd = GeoMoves.forward(p);
        for (double d : new double[] {GeoGeometry.AHEAD, 1.3, 2.9}) {
            BlockPos top = Pits.top(p.serverLevel(), BlockPos.containing(p.position().add(fwd.scale(d))).below(), 2, GeoMoves.has(p, GeoNodes.METAL));
            if (top != null && !top.equals(p.blockPosition().below()) && !Pits.taken(p.serverLevel(), top)) return top;
        }
        return null;
    }
    /** A floor that isn't earth gives a pebble, and keeps its shape. */
    private static boolean pebble(ServerPlayer p) {
        Rocks.Rock r = new Rocks.Rock(p, Slab.one(p.serverLevel(), Blocks.COBBLESTONE.defaultBlockState(), EarthGeometry.hover(p, 1).add(0, .4, 0), .4F, 1), Rocks.Kind.PEBBLE, null);
        GeoMoves.pose(p, ArmPose.EARTH_STRIKE, 10);
        Rocks.punch(r, GeoGeometry.STONE_SPEED);
        return true;
    }

    // ---- Tap and hold

    /** Up out of the ground and into the fist; held, it goes on growing, and so does what it leaves. */
    static final class Lift extends GeoMoves.Busy {
        private final BlockPos first;
        private Pits.Pit pit;
        private Slab slab;
        private boolean grew, thrown;
        private final boolean stacked;
        private int discs;
        Lift(ServerPlayer p, BlockPos first) {
            super(p);
            this.first = first;
            stacked = GeoMoves.has(p, GeoNodes.STACKED);
            slab = Slab.of(level, List.of(first), 1);
            pit = Pits.open(p, List.of(first), 1, GeoGeometry.TEAR);
            GeoMoves.pose(p, ArmPose.EARTH_LIFT, 18);
            GeoMoves.show(p, Piece.EARTH_LIFT, Vec3.atBottomCenterOf(first.above()), EarthGeometry.hover(p, 1), 1, p, slab.block);
            GeoMoves.sound(p, slab.at, SoundEvents.ROOTED_DIRT_BREAK, 1, .5F);
        }
        private Vec3 hover() { return EarthGeometry.hover(p, 1).add(GeoMoves.forward(p).scale(grew ? .7 : .1)).add(0, grew ? .7 : .35, 0); }
        @Override protected boolean tick() {
            Vec3 rest = Vec3.atBottomCenterOf(first.above()).subtract(0, slab.half, 0);
            double k = GeoGeometry.climb(age, GeoGeometry.LIFTED);
            slab.place(rest.lerp(hover(), k), p.getYRot(), (float) (k * (grew ? 8 : 20)));
            if (discs > 0) return stack();
            if (age < Press.HOLD) return true;
            if (!grew) {
                if (!held(GeoMoves.Move.ROCK)) { if (stacked) { split(); return true; } punch(); return false; }
                grow();
                return true;
            }
            if (age == GeoGeometry.GROWN) GeoMoves.sound(p, slab.at, SoundEvents.DEEPSLATE_PLACE, 1, .5F);
            if (age % 10 == 0) GeoMoves.pose(p, ArmPose.EARTH_HEAVE, 14);
            if (age >= GeoGeometry.GROWN && !held(GeoMoves.Move.ROCK) || age >= GeoGeometry.GROWN + GeoGeometry.HANGS) { punch(); return false; }
            return true;
        }
        /** Three more blocks round the first, and two deep: a boulder, and a boulder's hole. */
        private void grow() {
            grew = true;
            Vec3 fwd = GeoMoves.forward(p);
            BlockPos on = BlockPos.containing(Vec3.atCenterOf(first).add(fwd.scale(1))), side = BlockPos.containing(Vec3.atCenterOf(first).add(StyleHits.right(fwd)));
            int dx = Integer.signum(on.getX() - first.getX() + side.getX() - first.getX()), dz = Integer.signum(on.getZ() - first.getZ() + side.getZ() - first.getZ());
            if (dx == 0) dx = 1;
            if (dz == 0) dz = 1;
            List<BlockPos> cells = new ArrayList<>(List.of(first));
            for (BlockPos c : List.of(first.offset(dx, 0, 0), first.offset(0, 0, dz), first.offset(dx, 0, dz))) {
                BlockPos top = Pits.top(level, c, 1, GeoMoves.has(p, GeoNodes.METAL));
                if (top != null && !Pits.taken(level, top)) cells.add(top);
            }
            slab.discard();
            if (pit != null) Pits.away(pit);
            slab = Slab.of(level, cells, 2);
            pit = Pits.open(p, cells, 2, 1);
            GeoMoves.pose(p, ArmPose.EARTH_HEAVE, 14);
            GeoMoves.sound(p, slab.at, SoundEvents.WARDEN_DIG, .8F, .8F);
            CameraShakePayload.sendAround(level, slab.at, 8, .12F, 8);
        }
        private void punch() {
            thrown = true;
            GeoMoves.pose(p, ArmPose.EARTH_STRIKE, 10);
            Rocks.punch(new Rocks.Rock(p, slab, grew ? Rocks.Kind.BOULDER : Rocks.Kind.STONE, pit), grew ? GeoGeometry.BOULDER_SPEED : GeoGeometry.STONE_SPEED);
        }

        // Stacked Stones: three thin ones, and the hole goes down as they go.
        private void split() { discs = 3; age = 0; slab.discard(); slab = Slab.one(level, EarthGeometry.construct(slab.block), hover(), .8F, .3F); disc(); }
        private int next = -1, waits;
        private boolean stack() {
            slab.place(hover(), p.getYRot() + age * 9, 0);
            return ++waits < 60;
        }
        private void disc() {
            Slab one = Slab.one(level, slab.block, hover(), .8F, .3F);
            Rocks.punch(new Rocks.Rock(p, one, Rocks.Kind.DISC, pit), GeoGeometry.STONE_SPEED);
            GeoMoves.pose(p, discs % 2 == 0 ? ArmPose.EARTH_CLAW : ArmPose.EARTH_STRIKE, 8);
            if (pit != null && ++next > 0) Pits.deepen(pit, next + 1);
            waits = 0;
            if (--discs == 0) stop();
        }
        @Override protected void end() { if (!thrown) slab.discard(); }
    }
    private static boolean lift(ServerPlayer p) {
        BlockPos at = ahead(p);
        if (at == null) return pebble(p);
        Casts.start(new Lift(p, at));
        return true;
    }
    /** Stacked Stones: each press throws the next. */
    static boolean next(ServerPlayer p) {
        Lift l = Casts.running(p, Lift.class);
        if (l == null || l.discs == 0) return false;
        l.disc();
        return true;
    }
    /** One that has come back to the hand: thrown again as soon as it is there. */
    static void catches(ServerPlayer p, Rocks.Rock r) {
        r.slab.discard();
        GeoMoves.pose(p, ArmPose.EARTH_GAUNTLET, 12);
        GeoMoves.after(p, 6, () -> Rocks.punch(new Rocks.Rock(p, Slab.one(p.serverLevel(), r.slab.block, EarthGeometry.hover(p, 1).add(0, .4, 0), 1, 1), Rocks.Kind.STONE, null), GeoGeometry.STONE_SPEED));
    }

    // ---- In the air

    /** It comes up after them, meets the foot, and goes back down harder. */
    private static boolean kick(ServerPlayer p) {
        BlockPos under = GeoMoves.under(p, 12);
        if (under == null) return pebble(p);
        Slab slab = Slab.of(p.serverLevel(), List.of(under), 1);
        Pits.Pit pit = Pits.open(p, List.of(under), 1, GeoGeometry.TEAR);
        Vec3 from = slab.at;
        GeoMoves.pose(p, ArmPose.EARTH_HEAVE, 9);
        GeoMoves.sound(p, from, SoundEvents.ROOTED_DIRT_BREAK, 1, .5F);
        Casts.start(new GeoMoves.Busy(p) {
            boolean kicked;
            @Override protected boolean tick() {
                if (age < Press.HOLD) {
                    StyleMotion.push(p, p.getDeltaMovement().multiply(.6, 0, .6).add(0, .04, 0));
                    slab.place(from.lerp(p.position().subtract(0, .7, 0), GeoGeometry.climb(age, Press.HOLD - 1)), p.getYRot(), age * 30);
                    return true;
                }
                kicked = true;
                StyleMotion.cushion(p, 60);
                GeoMoves.pose(p, ArmPose.EARTH_STOMP, 10);
                Rocks.Rock r = new Rocks.Rock(p, slab, Rocks.Kind.STONE, pit);
                r.damage *= 1.25;
                Rocks.punch(r, GeoGeometry.STONE_SPEED);
                StyleMotion.push(p, p.getDeltaMovement().multiply(1, 0, 1).add(0, .35, 0));
                return false;
            }
            @Override protected void end() { if (!kicked) slab.discard(); }
        });
        return true;
    }

    // ---- On the run

    /** Scooped without breaking stride, and a trench left behind for whoever is following. */
    private static boolean scoop(ServerPlayer p) {
        BlockPos at = ahead(p);
        if (at == null) return pebble(p);
        Slab slab = Slab.of(p.serverLevel(), List.of(at), 1);
        Vec3 fwd = GeoMoves.forward(p), start = p.position();
        GeoMoves.pose(p, ArmPose.EARTH_CLAW, 10);
        GeoMoves.sound(p, slab.at, SoundEvents.GRAVEL_BREAK, 1, .5F);
        // Behind them, as they get clear of it.
        List<BlockPos> trench = new ArrayList<>();
        for (int i = 0; i < 3; i++) trench.add(BlockPos.containing(start.add(fwd.scale(1.2 - i))).below());
        Pits.Pit pit = Pits.open(p, trench, 1, GeoGeometry.LIFTED);
        Vec3 from = slab.at;
        Casts.start(new GeoMoves.Heave(p) {
            boolean thrown;
            @Override protected boolean tick() {
                slab.place(from.lerp(EarthGeometry.hover(p, 1).add(0, .2, 0), GeoGeometry.climb(age, 3)), p.getYRot(), age * 40);
                if (age < 3) return true;
                thrown = true;
                Rocks.punch(new Rocks.Rock(p, slab, Rocks.Kind.STONE, pit), GeoGeometry.STONE_SPEED);
                return false;
            }
            @Override protected void end() { if (!thrown) slab.discard(); }
        });
        return true;
    }

    // ---- From under them

    /** Out from beneath their feet, straight up past their face; and by the time it comes down, they are in the hole. */
    private static boolean from(ServerPlayer p) {
        LivingEntity foe = GeoMoves.aimed(p, GeoGeometry.UNDER);
        BlockPos at = foe == null ? null : Pits.top(p.serverLevel(), foe.blockPosition().below(), 2, GeoMoves.has(p, GeoNodes.METAL));
        if (at == null) return GeoMoves.refuse(p, "density.heroesevolved.no_earth_there");
        Pits.Pit pit = Pits.open(p, List.of(at), 1, GeoGeometry.WARN);
        if (pit == null) return GeoMoves.refuse(p, "density.heroesevolved.no_earth_there");
        GeoMoves.pose(p, ArmPose.EARTH_RAISE, 16);
        Vec3 over = Vec3.atBottomCenterOf(at.above());
        Casts.start(new GeoMoves.Heave(p) {
            Slab slab;
            @Override protected boolean tick() {
                if (age < GeoGeometry.WARN - 1) return true;
                if (slab == null) { slab = Slab.of(level, List.of(at), 1); GeoMoves.sound(p, over, SoundEvents.DEEPSLATE_BREAK, 1, .7F); }
                int t = age - GeoGeometry.WARN + 1;
                double y = .62 * t - .045 * t * t;
                Vec3 side = GeoMoves.forward(p).scale(-.9 * Math.min(1, t / 3.0) * Math.max(0, 1 - t / 13.0));
                slab.place(over.add(side).add(0, y, 0), p.getYRot(), t * 18);
                if (t == 1) for (LivingEntity up : StyleHits.foes(p, over, 1)) if (!Casts.boss(up)) StyleHits.hurt(p, up, GeoMoves.damage(p, GeoGeometry.STONE * .3));
                if (y > .9 || t < 6) return true;
                // Down on the head it came out from under.
                for (LivingEntity t2 : StyleHits.foes(p, over.add(0, .5, 0), 1.2)) StyleHits.hurt(p, t2, GeoMoves.damage(p, GeoGeometry.STONE * .7));
                GeoMoves.show(p, Piece.EARTH_SHATTER, slab.at, slab.at.add(0, 1, 0), .6, null, slab.block);
                GeoMoves.sound(p, over, SoundEvents.STONE_BREAK, 1, .6F);
                return false;
            }
            @Override protected void end() { if (slab != null) slab.discard(); }
        });
        return true;
    }

    // ---- Between you

    /** A stone standing between them and whoever just missed: the next blow lands on that, and then so does the stone. */
    static final class Between extends GeoMoves.Heave {
        final Slab slab; final Pits.Pit pit; final Vec3 from; boolean done; int broke = -1;
        Between(ServerPlayer p, Slab slab, Pits.Pit pit) { super(p); this.slab = slab; this.pit = pit; from = slab.at; }
        @Override protected boolean tick() {
            Vec3 stand = p.position().add(GeoMoves.forward(p).scale(1.1)).add(0, 1.15, 0);
            slab.place(from.lerp(stand, GeoGeometry.climb(age, 3)), p.getYRot(), 0);
            if (broke < 0 && age < 40) return true;
            if (broke >= 0 && age < broke + 3) return true;
            done = true;
            GeoMoves.pose(p, ArmPose.EARTH_SHOVE, 10);
            Rocks.punch(new Rocks.Rock(p, slab, Rocks.Kind.STONE, pit), GeoGeometry.STONE_SPEED);
            return false;
        }
        @Override protected void end() { if (!done) slab.discard(); }
    }
    private static boolean between(ServerPlayer p) {
        BlockPos at = ahead(p);
        LivingEntity foe = GeoMoves.attacker(p, 10);
        if (at == null || foe == null) return lift(p);
        Slab slab = Slab.of(p.serverLevel(), List.of(at), 1);
        Pits.Pit pit = Pits.open(p, List.of(at), 1, GeoGeometry.TEAR);
        GeoMoves.pose(p, ArmPose.EARTH_WALL, 14);
        GeoMoves.sound(p, slab.at, SoundEvents.DEEPSLATE_PLACE, 1, .6F);
        Casts.start(new Between(p, slab, pit));
        return true;
    }
    /** Whether a stone was in the way of it. */
    static boolean blocks(ServerPlayer p, DamageSource source) {
        Between b = Casts.running(p, Between.class);
        if (b == null || b.broke >= 0 || source.getEntity() == null) return false;
        Vec3 way = source.getEntity().position().subtract(p.position()).multiply(1, 0, 1);
        if (way.lengthSqr() > 1e-4 && way.normalize().dot(GeoMoves.forward(p)) < 0) return false;
        b.broke = b.age;
        GeoMoves.sound(p, b.slab.at, SoundEvents.SHIELD_BLOCK, 1, .5F);
        GeoMoves.dust(p.serverLevel(), b.slab.block, b.slab.at, 10, .4);
        return true;
    }
}

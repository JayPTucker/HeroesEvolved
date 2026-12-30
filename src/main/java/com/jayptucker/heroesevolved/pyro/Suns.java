package com.jayptucker.heroesevolved.pyro;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.effects.WorldMutationPolicy;
import com.jayptucker.heroesevolved.flight.FlightService;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.pyro.PyroMoves.Move;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Sunfall: a sun over somebody's head. Fed, it drinks every fire near and grows; starved, it hangs there black and takes the air. */
final class Suns {
    private Suns() {}

    static boolean press(ServerPlayer p, Press how) {
        switch (how) {
            case TAP -> {
                PyroMoves.pose(p, ArmPose.FIRE_SUN, PyroGeometry.SUN_CHARGE + 4);
                PyroMoves.sound(p, p.position(), SoundEvents.BLAZE_AMBIENT, 1.4F, .5F);
                Casts.start(new Charge(p, target(p, 24)));
            }
            case AIR -> {
                PyroMoves.pose(p, ArmPose.FIRE_DIVE, 40);
                PyroMoves.sound(p, p.position(), SoundEvents.BLAZE_SHOOT, 1.4F, .5F);
                Casts.start(new Ridden(p));
            }
            case SPRINT -> {
                PyroMoves.pose(p, ArmPose.FIRE_RELEASE, 14);
                PyroMoves.sound(p, p.position(), SoundEvents.BLAZE_SHOOT, 1.4F, .55F);
                Casts.start(new Rolling(p));
            }
            case SNEAK -> {
                PyroMoves.pose(p, ArmPose.PYRO_HOLD, PyroGeometry.BLACK_HANGS + 6);
                PyroMoves.sound(p, p.position(), SoundEvents.FIRE_EXTINGUISH, 1.3F, .45F);
                Casts.start(new Black(p, target(p, 24)));
            }
            case DODGE -> {
                LivingEntity foe = PyroMoves.attacker(p, 24);
                PyroMoves.pose(p, ArmPose.FIRE_RELEASE, 14);
                drop(p, foe != null ? foe.position() : target(p, 16), PyroGeometry.SUN, 11, PyroGeometry.SUN_FLIGHT - 2);
            }
        }
        return true;
    }

    private static Vec3 target(ServerPlayer p, double reach) {
        LivingEntity t = Targeting.livingEntityInSight(p, reach, o -> PyroService.hostile(p, o) && PyroService.exposed(p, p.getEyePosition(), Casts.centre(o)));
        if (t == null) return Storms.aimed(p, reach);
        Vec3 ground = FlightService.ground(p.serverLevel(), t.position().add(0, .5, 0), 0, 8);
        return ground == null ? t.position() : ground;
    }

    /** It falls from six blocks up, and lands {@code flight} ticks from now. Two Suns: brought down on a black one it takes that with it. */
    static void drop(ServerPlayer p, Vec3 at, double radius, double damage, int flight) {
        Black black = Casts.running(p, Black.class);
        boolean both = black != null && black.at.distanceToSqr(at) < 100 && PyroMoves.has(p, "two_suns");
        Vec3 where = both ? black.at : at;
        double r = both ? radius * 1.5 : radius, blow = both ? damage * 1.5 : damage;
        PyroMoves.show(p, Piece.PYRO_SUN_DROP, where.add(0, 6, 0), where, PyroMoves.hue(p, r), null);
        PyroMoves.sound(p, where.add(0, 6, 0), SoundEvents.BLAZE_SHOOT, 1.8F, .52F);
        PyroMoves.after(p, flight, () -> { if (both) black.stop(); land(p, where, r, blow); });
    }

    static void land(ServerPlayer p, Vec3 at, double radius, double damage) {
        var level = p.serverLevel();
        if (!level.hasChunkAt(BlockPos.containing(at))) return;
        for (LivingEntity t : StyleHits.foes(p, at.add(0, .5, 0), radius)) {
            if (!PyroService.visibleFrom(level, at, t)) continue;
            double far = Math.min(1, t.position().distanceTo(at) / radius);
            PyroService.burn(p, t, PyroMoves.damage(p, damage * (1 - .5 * far)), 6);
            StyleHits.away(t, at, p.getLookAngle(), .8, .32);
        }
        Storms.scorch(p, at, radius * .5, 10); Storms.scorch(p, at, radius * .85, 16);
        Mines.touched(p, at, radius); Snuffed.touched(p, at, radius);
        PyroMoves.show(p, Piece.PYRO_BURST, at, at, PyroMoves.hue(p, radius), null);
        CameraShakePayload.sendAround(level, at, radius * 4, .65F, 16);
        PyroMoves.sound(p, at, SoundEvents.GENERIC_EXPLODE.value(), 2.2F, .7F);
    }

    /** A tap drops a small one at once. Held, it drinks every fire within sixteen blocks and grows with each. */
    static final class Charge extends PyroMoves.Busy {
        private final Vec3 at; private int drunk;
        Charge(ServerPlayer p, Vec3 at) { super(p); this.at = at; }
        @Override protected boolean tick() {
            boolean held = Press.held(p, Move.SUN.key);
            if (age >= Press.HOLD && age % 5 == 0) {
                Vec3 heart = at.add(0, 6, 0);
                for (LivingEntity t : StyleHits.foes(p, at, PyroGeometry.DRINKS)) if (t.isOnFire() && drunk < 24) {
                    t.clearFire(); drunk += 2;
                    PyroMoves.show(p, Piece.PYRO_SHEPHERD, Casts.centre(t), heart, PyroMoves.hue(p, .7), null);
                }
                int took = 0;
                for (BlockPos pos : BlockPos.withinManhattan(BlockPos.containing(at), 8, 3, 8)) {
                    if (took >= 3 || drunk >= 24) break;
                    if (!level.hasChunkAt(pos) || !level.getBlockState(pos).is(BlockTags.FIRE) || !WorldMutationPolicy.canEdit(p, level, pos)) continue;
                    PyroMoves.show(p, Piece.PYRO_SHEPHERD, Vec3.atCenterOf(pos), heart, PyroMoves.hue(p, .5), null);
                    level.removeBlock(pos.immutable(), false); drunk++; took++;
                }
            }
            double grown = grown();
            if (age % 4 == 1) PyroMoves.show(p, Piece.PYRO_SUN_CHARGE, at.add(0, 6, 0), at, PyroMoves.hue(p, Math.max(.25, grown)), null);
            if (held && age < PyroGeometry.SUN_CHARGE) return true;
            PyroMoves.pose(p, ArmPose.FIRE_RELEASE, 16);
            drop(p, at, Mth.lerp(grown, PyroGeometry.SUN, PyroGeometry.SUN_GROWN), Mth.lerp(grown, 9, 17), PyroGeometry.SUN_FLIGHT);
            return false;
        }
        private double grown() {
            if (age < Press.HOLD) return 0;
            return Math.min(1, (age - Press.HOLD) / (double) (PyroGeometry.SUN_CHARGE - Press.HOLD) * .7 + drunk / 24.0 * .5);
        }
    }

    /** They come down on top of it. */
    static final class Ridden extends PyroMoves.Held {
        Ridden(ServerPlayer p) { super(p); PyroFlightService.stop(p, false); }
        @Override protected boolean tick() {
            Vec3 way = p.getLookAngle().multiply(.45, 0, .45).add(0, -1, 0).normalize().scale(Math.min(1.9, .5 + age * .16));
            StyleHits.shove(p, Vec3.ZERO);
            com.jayptucker.heroesevolved.combat.StyleMotion.push(p, way);
            p.resetFallDistance();
            Vec3 under = p.position().add(0, -.7, 0);
            if (age % 2 == 1) PyroMoves.show(p, Piece.PYRO_FORGE, under, under, PyroMoves.hue(p, 2.2), null);
            if (!p.onGround() && !p.isInWaterOrBubble()) return age < 60;
            land(p, p.position(), PyroGeometry.SUN + 1, 11);
            com.jayptucker.heroesevolved.combat.StyleMotion.push(p, new Vec3(0, .5, 0));
            com.jayptucker.heroesevolved.combat.StyleMotion.cushion(p, 80);
            return false;
        }
        @Override protected void end() { PyroMoves.unpose(p); }
    }

    /** It rolls along the ground in front of them. */
    static final class Rolling extends PyroMoves.Fire {
        private Vec3 at; private final Vec3 way; private final Set<UUID> hit = new HashSet<>();
        Rolling(ServerPlayer p) { super(p); way = StyleHits.level(p); at = p.position().add(way.scale(1.8)); }
        @Override protected boolean loose() { return true; }
        @Override protected boolean tick() {
            Vec3 next = at.add(way.scale(.62)), chest = at.add(0, 1.2, 0);
            Vec3 ground = FlightService.ground(level, next.add(0, 1.5, 0), 0, 8);
            if (ground == null || age > 34 || !StyleHits.exposed(p, chest, chest.add(way.scale(1.6)))) { land(p, at, PyroGeometry.SUN - 1, 7); return false; }
            next = new Vec3(next.x, ground.y, next.z);
            PyroMoves.show(p, Piece.PYRO_ROLL, at, next, PyroMoves.hue(p, 1.1), null, age);
            at = next;
            for (LivingEntity t : StyleHits.foes(p, at.add(0, 1, 0), 1.9)) if (hit.add(t.getUUID())) { PyroService.burn(p, t, PyroMoves.damage(p, 5), 6); StyleHits.shove(t, way.scale(.5).add(0, .35, 0)); }
            if (age % 5 == 0) { PyroMoves.sound(p, at, SoundEvents.BLAZE_BURN, 1, .7F); PyroService.ignite(p, level, BlockPos.containing(at), PyroService.isBlue(p)); }
            return true;
        }
    }

    /** The black sun: it hangs there without air, and whoever is under it chokes, until they let go. */
    static final class Black extends PyroMoves.Fire {
        final Vec3 at; private int let = -1;
        Black(ServerPlayer p, Vec3 at) { super(p); this.at = at; PyroMoves.flag(p, PyroMoves.BLACK_SUN, true); }
        @Override protected boolean tick() {
            boolean holding = let < 0 && p.isShiftKeyDown() && Press.held(p, Move.SUN.key) && age < PyroGeometry.BLACK_HANGS;
            if (let < 0 && !holding && age > 6) { let = age; if (!PyroMoves.has(p, "two_suns")) { fall(); return false; } PyroMoves.unpose(p); }
            // Two Suns: let go, it waits for the other one.
            if (let >= 0 && age - let > PyroGeometry.BLACK_STAYS) { fall(); return false; }
            Vec3 heart = at.add(0, 5, 0);
            if (age % 5 == 1) PyroMoves.show(p, Piece.PYRO_BLACK_SUN, heart, at, PyroGeometry.BLACK_SUN, null, age);
            if (age % 20 == 1) PyroMoves.sound(p, heart, SoundEvents.WARDEN_AMBIENT, .5F, .5F);
            if (age % 5 == 0) for (LivingEntity t : StyleHits.foes(p, at.add(0, 1, 0), PyroGeometry.BLACK_SUN)) {
                if (!PyroService.visibleFrom(level, at.add(0, 1, 0), t)) continue;
                Embers.Ember dark = Embers.dark(t);
                if (dark != null) { if (dark.owner == p && dark.age > dark.blue()) dark.age = dark.blue(); }
                else if (t.isOnFire()) Embers.starve(p, t);
                if (age % 10 == 0) PyroService.strike(p, t, PyroMoves.damage(p, .8), 0);
                t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 12, 1, false, false));
                if (PyroMoves.has(p, "heavy_air")) {
                    Vec3 in = at.subtract(t.position()).multiply(1, 0, 1);
                    if (in.lengthSqr() > 1) Casts.move(t, in.normalize().scale(.3).add(0, Math.min(0, t.getDeltaMovement().y), 0));
                }
            }
            return true;
        }
        /** The air comes back all at once: it comes down as a burst, and everything dark under it opens. */
        private void fall() {
            double radius = PyroGeometry.SUN + 1;
            PyroMoves.pose(p, ArmPose.FIRE_RELEASE, 16);
            PyroMoves.show(p, Piece.PYRO_SUN_DROP, at.add(0, 5, 0), at, radius + PyroGeometry.BLUE_SCALE, null, PyroGeometry.DARK);
            PyroMoves.after(p, PyroGeometry.SUN_FLIGHT, () -> land(p, at, radius, 7 + Math.min(5, age / 18.0)));
        }
        @Override protected void end() { PyroMoves.flag(p, PyroMoves.BLACK_SUN, false); PyroMoves.unpose(p); }
    }
}

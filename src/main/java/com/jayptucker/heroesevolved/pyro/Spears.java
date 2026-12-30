package com.jayptucker.heroesevolved.pyro;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.ProjectileRanges;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.pyro.PyroMoves.Move;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Cinder Spear. Fire thrown from the hand that lands when it gets there ({@link PyroGeometry#BOLT_SPEED}). Sneaking, the hand
 * goes the other way: it snatches the fire off one foe, and the next spear is that fire thrown back.
 */
final class Spears {
    private static final double BOLT = 4;
    /** Pull the Pin: a spear still stuck in somebody. */
    private record Pin(ServerPlayer owner, LivingEntity in, long until) {}
    private static final Map<UUID, Pin> PINS = new HashMap<>();
    /** The seconds of fire each has in hand. */
    private static final Map<UUID, Integer> SNATCHED = new HashMap<>();

    private Spears() {}

    static boolean press(ServerPlayer p, Press how) {
        switch (how) {
            case TAP -> {
                PyroMoves.pose(p, ArmPose.FIRE_FORGE, PyroGeometry.FORGE + 2);
                Casts.start(new Draw(p));
            }
            case AIR -> { return down(p); }
            case SPRINT -> loose(p, BOLT * 1.15, 1, 1.15, false);
            case SNEAK -> { return snatch(p); }
            case DODGE -> pointBlank(p);
        }
        return true;
    }

    /** The one they'd take the fire off: burning, and nearest their aim. */
    static LivingEntity burning(ServerPlayer p) {
        Vec3 eye = p.getEyePosition(), aim = p.getLookAngle();
        return StyleHits.foes(p, eye, PyroGeometry.SNATCH).stream().filter(t -> t.isOnFire() && Embers.dark(t) == null && StyleHits.exposed(p, eye, Casts.centre(t))
                        && Casts.centre(t).subtract(eye).normalize().dot(aim) > .8)
                .max(Comparator.comparingDouble(t -> Casts.centre(t).subtract(eye).normalize().dot(aim))).orElse(null);
    }

    /** Fire gathered between the hands. A tap lets it go; held it grows as long as they are, and goes through three. */
    static final class Draw extends PyroMoves.Busy {
        Draw(ServerPlayer p) { super(p); }
        @Override protected boolean tick() {
            boolean held = Press.held(p, Move.SPEAR.key);
            if (age % 4 == 1) PyroMoves.show(p, Piece.PYRO_FORGE, PyroMoves.hand(p), PyroMoves.hand(p), PyroMoves.hue(p, .15 + .85 * age / PyroGeometry.FORGE), p);
            if (held && age < PyroGeometry.FORGE) return true;
            double grown = age < Press.HOLD ? 0 : Mth.clamp((age - Press.HOLD) / (double) (PyroGeometry.FORGE - Press.HOLD), 0, 1);
            Spears.loose(p, BOLT * (1 + grown), age < Press.HOLD ? 1 : 3, 1 + .9 * grown, false);
            return false;
        }
    }

    /** Lets it go along the aim: whoever is on the way is hit as it reaches them, up to {@code most} of them. */
    static void loose(ServerPlayer p, double damage, int most, double size, boolean sparks) {
        Integer snatched = SNATCHED.remove(p.getUUID());
        if (snatched != null) { PyroMoves.flag(p, PyroMoves.SNATCHED, false); damage *= 1.5; size *= 1.35; }
        Vec3 eye = p.getEyePosition(), aim = p.getLookAngle().normalize(), hand = PyroMoves.hand(p);
        double range = most > 1 ? ProjectileRanges.FIRE_SPEAR : ProjectileRanges.FIREBALL;
        BlockHitResult wall = p.serverLevel().clip(new ClipContext(eye, eye.add(aim.scale(range)), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, p));
        double reach = eye.distanceTo(wall.getLocation());
        List<LivingEntity> hit = new ArrayList<>();
        if (most == 1) {
            LivingEntity t = Targeting.livingEntityInRange(p, range, ClipContext.Fluid.ANY, o -> PyroService.hostile(p, o) && PyroService.exposed(p, eye, Casts.centre(o)));
            if (t != null) hit.add(t);
        } else {
            double width = .45 * size;
            for (LivingEntity t : StyleHits.foes(p, eye, reach + 1)) {
                Vec3 d = Casts.centre(t).subtract(eye);
                double along = d.dot(aim), wide = width + t.getBbWidth() * .5;
                if (along > 0 && along < reach && d.subtract(aim.scale(along)).lengthSqr() < wide * wide && PyroService.exposed(p, eye, Casts.centre(t))) hit.add(t);
            }
            hit.sort(Comparator.comparingDouble(t -> t.distanceToSqr(eye)));
            if (hit.size() > most) hit = new ArrayList<>(hit.subList(0, most));
        }
        boolean through = most > 1 && hit.size() < most;
        Vec3 end = hit.isEmpty() || through ? wall.getLocation() : Casts.centre(hit.getLast());
        PyroMoves.show(p, Piece.PYRO_SPEAR, hand, end, PyroMoves.hue(p, size), null);
        PyroMoves.pose(p, ArmPose.FIRE_RELEASE, 12);
        PyroMoves.sound(p, p.position(), SoundEvents.BLAZE_SHOOT, 1, most > 1 ? .7F : 1.1F);
        double blow = damage;
        int seconds = snatched == null ? 5 : Math.max(5, snatched);
        for (LivingEntity t : hit) PyroMoves.after(p, flight(eye, Casts.centre(t)), () -> {
            if (!t.isAlive() || t.level() != p.level()) return;
            boolean dark = Embers.dark(p, t);
            PyroService.burn(p, t, PyroMoves.damage(p, blow), seconds);
            StyleHits.shove(t, aim.scale(.3).add(0, .1, 0));
            if (dark || sparks) return;
            if (PyroMoves.has(p, "pull_the_pin")) {
                PINS.put(p.getUUID(), new Pin(p, t, p.serverLevel().getGameTime() + 120));
                PyroMoves.show(p, Piece.PYRO_PIN, Casts.centre(t).subtract(aim), Casts.centre(t), 1, t);
            }
            if (PyroMoves.has(p, "sparks_fly")) sparks(p, t);
        });
        if (hit.isEmpty() || through) PyroMoves.after(p, flight(eye, end), () -> land(p, wall));
        PyroService.lightAlong(p, eye, end);
    }
    static int flight(Vec3 from, Vec3 to) { return Mth.clamp((int) Math.ceil(from.distanceTo(to) / PyroGeometry.BOLT_SPEED), 1, 6); }

    /** Sparks Fly: three, and each finds somebody who isn't alight. */
    private static void sparks(ServerPlayer p, LivingEntity from) {
        Vec3 at = Casts.centre(from);
        StyleHits.foes(p, at, 9).stream().filter(o -> o != from && !o.isOnFire() && Embers.dark(o) == null && PyroService.exposed(p, at, Casts.centre(o)))
                .sorted(Comparator.comparingDouble(o -> o.distanceToSqr(from))).limit(3).forEach(o -> {
                    PyroMoves.show(p, Piece.PYRO_SPARK, at, Casts.centre(o), PyroMoves.hue(p, 1), null);
                    PyroMoves.after(p, 6, () -> { if (o.isAlive()) PyroService.burn(p, o, PyroMoves.damage(p, 1), 4); });
                });
    }

    private static void land(ServerPlayer p, BlockHitResult wall) {
        if (wall.getType() != HitResult.Type.BLOCK) return;
        var level = p.serverLevel();
        BlockPos pos = wall.getBlockPos();
        if (!level.hasChunkAt(pos)) return;
        if (PyroService.quenching(level, pos)) { PyroService.steam(p, level, wall.getLocation()); return; }
        if (Snuffed.open(p, pos)) return;
        PyroService.ignite(p, level, pos.relative(wall.getDirection()), PyroService.isBlue(p));
    }

    /** Straight down: a ring of fire where it lands. */
    private static boolean down(ServerPlayer p) {
        Vec3 from = p.position().add(0, .8, 0);
        BlockHitResult floor = p.serverLevel().clip(new ClipContext(from, from.add(0, -48, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, p));
        Vec3 at = floor.getLocation();
        PyroMoves.show(p, Piece.PYRO_SPEAR, from, at, PyroMoves.hue(p, 1.5), null);
        PyroMoves.pose(p, ArmPose.FIRE_RELEASE, 12);
        PyroMoves.sound(p, p.position(), SoundEvents.BLAZE_SHOOT, 1, .85F);
        // Thrown down hard enough to hang a moment in the air above it.
        Casts.launch(p, new Vec3(p.getDeltaMovement().x, Math.max(.28, p.getDeltaMovement().y), p.getDeltaMovement().z));
        PyroMoves.after(p, flight(from, at) + 1, () -> {
            PyroMoves.show(p, Piece.PYRO_SWEEP_KICK, at, at, PyroMoves.hue(p, 3), null);
            PyroMoves.sound(p, at, SoundEvents.FIRECHARGE_USE, 1, .8F);
            for (LivingEntity t : StyleHits.foes(p, at.add(0, .5, 0), 3.2)) if (PyroService.exposed(p, at.add(0, .6, 0), Casts.centre(t))) PyroService.burn(p, t, PyroMoves.damage(p, 3), 5);
            Storms.scorch(p, at, 2.4, 10);
        });
        return true;
    }

    /** The hand goes out empty and comes back full. */
    private static boolean snatch(ServerPlayer p) {
        if (PyroMoves.flagged(p, PyroMoves.SNATCHED)) { loose(p, BOLT, 1, 1, false); return true; }
        LivingEntity t = burning(p);
        BlockPos torch = t == null ? Snuffed.aimed(p) : null;
        if (t == null && torch == null) return false;
        PyroMoves.pose(p, ArmPose.PYRO_SNATCH, 14);
        PyroMoves.later(p, 3, () -> {
            int seconds = 5;
            if (t != null) {
                seconds = Math.max(5, t.getRemainingFireTicks() / 20 + 2);
                if (!t.isAlive() || !Embers.starve(p, t)) return;
            } else Snuffed.starve(p, List.of(torch));
            SNATCHED.put(p.getUUID(), seconds);
            PyroMoves.flag(p, PyroMoves.SNATCHED, true);
            PyroMoves.sound(p, p.position(), SoundEvents.FIRECHARGE_USE, .7F, 1.5F);
        });
        return true;
    }

    /** Alight and dark in one blow, close enough to smell it. */
    private static void pointBlank(ServerPlayer p) {
        LivingEntity foe = PyroMoves.attacker(p, 6);
        PyroMoves.pose(p, ArmPose.FIRE_CROSS, 10);
        Vec3 hand = PyroMoves.hand(p);
        PyroMoves.show(p, Piece.PYRO_JAB, hand, foe == null ? hand.add(p.getLookAngle().scale(3)) : Casts.centre(foe), PyroMoves.hue(p, 1 + PyroGeometry.BLAZING), p);
        PyroMoves.sound(p, p.position(), SoundEvents.FIRECHARGE_USE, 1, .8F);
        if (foe == null) return;
        PyroMoves.after(p, 2, () -> {
            boolean dark = Embers.dark(p, foe);
            PyroService.burn(p, foe, PyroMoves.damage(p, BOLT * 1.4), 6);
            if (!dark && !Breaths.BREATHS.surging(p)) PyroMoves.after(p, 3, () -> Embers.starve(p, foe));
        });
    }

    /** Pull the Pin: the spear comes home, and their air with it. */
    static boolean callBack(ServerPlayer p) {
        Pin pin = PINS.remove(p.getUUID());
        if (pin == null || !pin.in.isAlive() || pin.in.level() != p.level() || p.serverLevel().getGameTime() > pin.until || pin.in.distanceToSqr(p) > 64 * 64 || !pin.in.isOnFire()) return false;
        Vec3 from = Casts.centre(pin.in);
        PyroMoves.pose(p, ArmPose.PYRO_SNATCH, 14);
        PyroMoves.show(p, Piece.PYRO_SPEAR, from, PyroMoves.hand(p), PyroMoves.hue(p, .8), null);
        PyroMoves.sound(p, from, SoundEvents.TRIDENT_RETURN, 1, .8F);
        Embers.starve(p, pin.in);
        return true;
    }

    static void forget(ServerPlayer p) { PINS.remove(p.getUUID()); SNATCHED.remove(p.getUUID()); }
    static void clear() { PINS.clear(); SNATCHED.clear(); }
}

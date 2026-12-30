package com.jayptucker.heroesevolved.pyro;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.energy.OverexertionService;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.progression.MasteryService;
import com.jayptucker.heroesevolved.pyro.PyroMoves.Move;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Dragon's Breath, the move the whole power is: out, a puff that lights nothing and opens whatever is dark, or a cone of fire for
 * as long as there is breath; and sneaking, in: every flame in front of them comes to their mouth, and whoever wore it is dark.
 */
final class Dragon {
    private Dragon() {}

    static boolean press(ServerPlayer p, Press how) {
        switch (how) {
            case TAP -> { PyroMoves.pose(p, ArmPose.PYRO_PUFF, 14); Casts.start(new Breath(p)); }
            case AIR -> back(p);
            case SPRINT -> { PyroMoves.pose(p, ArmPose.FIRE_BREATH, 34); Casts.start(new Ahead(p)); }
            case SNEAK -> { PyroMoves.pose(p, ArmPose.PYRO_INHALE, PyroGeometry.INHALE_LONGEST + 10); Casts.start(new Inhale(p)); }
            case DODGE -> round(p);
        }
        return true;
    }

    private static boolean inCone(ServerPlayer p, Vec3 mouth, Vec3 aim, LivingEntity t, double reach, double slope) {
        Vec3 d = Casts.centre(t).subtract(mouth);
        double along = d.dot(aim), wide = along * slope + .4 + t.getBbWidth() * .5;
        return along > -.2 && along < reach + .3 && d.subtract(aim.scale(along)).lengthSqr() < wide * wide && PyroService.exposed(p, mouth, Casts.centre(t));
    }

    /** One short puff: air, and nothing else. It lights nothing. It sets off whatever is dark. */
    static void puff(ServerPlayer p) {
        Vec3 mouth = PyroGeometry.breathOrigin(p, 1), aim = p.getLookAngle();
        boolean longDraught = PyroMoves.has(p, "long_draught");
        double reach = StyleHits.reach(p, mouth, aim, longDraught ? PyroGeometry.LONG_PUFF : PyroGeometry.PUFF).distanceTo(mouth);
        PyroMoves.show(p, Piece.PYRO_PUFF, mouth, mouth.add(aim.scale(reach)), longDraught ? 1.4 : 1, p);
        PyroMoves.sound(p, mouth, SoundEvents.PLAYER_BREATH, 1, 1.1F);
        PyroMoves.sound(p, mouth, SoundEvents.BREEZE_SHOOT, .35F, 1.5F);
        List<LivingEntity> dark = new ArrayList<>();
        for (LivingEntity t : StyleHits.foes(p, mouth, reach + 1)) if (inCone(p, mouth, aim, t, reach, longDraught ? .12 : .38)) {
            if (Embers.dark(t) != null) dark.add(t); else Casts.move(t, t.getDeltaMovement().add(aim.x * .25, .05, aim.z * .25));
        }
        int arrives = Math.max(2, (int) (reach / 8));
        PyroMoves.after(p, arrives, () -> {
            List<LivingEntity> mine = dark.stream().filter(t -> Embers.dark(p, t)).toList();
            Embers.open(p, mine);
            for (LivingEntity t : dark) if (!mine.contains(t)) Embers.open(p, t);
            Snuffed.openCone(p, mouth, aim, reach);
        });
        PyroNodes.spill(p);
        Soot.puffed(p, mouth, aim, reach);
    }

    /** A tap is the puff; held past it, the cone, that grows from six blocks to ten. */
    static final class Breath extends PyroMoves.Busy {
        private int breathing;
        Breath(ServerPlayer p) { super(p); }
        @Override protected boolean tick() {
            boolean held = Press.held(p, Move.BREATH.key);
            if (breathing == 0) {
                if (!held) { puff(p); return false; }
                if (age < Press.HOLD) return true;
                PyroMoves.pose(p, ArmPose.FIRE_BREATH, PyroGeometry.BREATH_LONGEST);
                PyroMoves.sound(p, p.position(), SoundEvents.FIRECHARGE_USE, 1, .8F);
            }
            if (!held || ++breathing > PyroGeometry.BREATH_LONGEST || p.isInWaterOrBubble()) return false;
            if (breathing % 5 == 1) {
                if (!OverexertionService.drain(p, 3)) return false;
                if (!OverexertionService.straining(p)) MasteryService.awardEnergySpent(p, 3);
                cone(p, Mth.lerp(Math.min(1, breathing / 40.0), PyroGeometry.CONE, PyroGeometry.CONE_LONGEST), breathing);
            }
            return true;
        }
        @Override protected void end() { if (breathing > 0) PyroMoves.unpose(p); }
    }

    static void cone(ServerPlayer p, double reach, int n) {
        Vec3 mouth = PyroGeometry.breathOrigin(p, 1), aim = p.getLookAngle();
        BlockHitResult hit = p.serverLevel().clip(new ClipContext(mouth, mouth.add(aim.scale(reach)), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, p));
        double length = mouth.distanceTo(hit.getLocation());
        PyroMoves.show(p, Piece.PYRO_BREATH, mouth, mouth.add(aim.scale(length)), PyroMoves.hue(p, 1), p);
        int most = 0;
        for (LivingEntity t : StyleHits.foes(p, mouth, length + 1)) {
            if (!inCone(p, mouth, aim, t, length, PyroGeometry.BREATH_SLOPE) || ++most > 12) continue;
            PyroService.burn(p, t, PyroMoves.damage(p, 1.4), 4);
            StyleHits.shove(t, aim.scale(.18).add(0, .05, 0));
        }
        if (hit.getType() == HitResult.Type.BLOCK && n % 10 == 1) {
            BlockPos pos = hit.getBlockPos();
            if (PyroService.quenching(p.serverLevel(), pos)) PyroService.steam(p, p.serverLevel(), hit.getLocation());
            else if (!Snuffed.open(p, pos)) PyroService.ignite(p, p.serverLevel(), pos.relative(hit.getDirection()), PyroService.isBlue(p));
        }
        PyroService.lightAlong(p, mouth, mouth.add(aim.scale(length)));
        if (n % 10 == 1) PyroMoves.sound(p, mouth, SoundEvents.BLAZE_BURN, .8F, .9F);
    }

    /** Off the ground one great breath out throws them back and up. */
    private static void back(ServerPlayer p) {
        PyroMoves.pose(p, ArmPose.PYRO_PUFF, 16);
        cone(p, PyroGeometry.CONE_LONGEST - 2, 1);
        Vec3 aim = p.getLookAngle();
        Casts.launch(p, aim.scale(-.95).add(0, .42, 0));
        PyroMoves.sound(p, p.position(), SoundEvents.BLAZE_SHOOT, 1.1F, .6F);
    }

    /** They run on ahead of it, and leave a wall of it behind them. */
    static final class Ahead extends PyroMoves.Fire {
        private Vec3 was;
        Ahead(ServerPlayer p) { super(p); was = p.position(); }
        @Override protected boolean tick() {
            if (age % 5 == 1) cone(p, 5, age);
            if (p.position().distanceToSqr(was) > 1.4 * 1.4) { Walls.raise(p, was, p.position(), 80); was = p.position(); }
            return age < 32 && (p.isSprinting() || age < 8) && !p.isInWaterOrBubble();
        }
        @Override protected void end() { PyroMoves.unpose(p); }
    }

    /** Fire standing where they ran: a length of it, that burns whoever touches it. */
    static final class Walls extends PyroMoves.Fire {
        private final Vec3 from, to; private final int stands;
        private final Map<UUID, Integer> touched = new HashMap<>();
        Walls(ServerPlayer p, Vec3 from, Vec3 to, int stands) { super(p); this.from = from; this.to = to; this.stands = stands; }
        @Override protected boolean loose() { return true; }
        static void raise(ServerPlayer p, Vec3 from, Vec3 to, int stands) {
            Casts.start(new Walls(p, from, to, stands));
            PyroMoves.show(p, Piece.PYRO_WALL, from, to, PyroMoves.hue(p, 1), null, stands);
            if (p.onGround()) PyroService.ignite(p, p.serverLevel(), BlockPos.containing(from), PyroService.isBlue(p));
        }
        @Override protected boolean tick() {
            if (age % 4 == 0) for (LivingEntity t : StyleHits.foes(p, from.lerp(to, .5).add(0, .8, 0), from.distanceTo(to) * .5 + .7))
                if (age - touched.getOrDefault(t.getUUID(), -100) > 20) { touched.put(t.getUUID(), age); PyroService.burn(p, t, PyroMoves.damage(p, 1.5), 4); }
            return age < stands;
        }
    }

    /** The long breath in. Every flame in front of them goes dark, and whoever wore it is pulled a step closer. */
    static final class Inhale extends PyroMoves.Held {
        private final int needs;
        Inhale(ServerPlayer p) {
            super(p); needs = PyroGeometry.INHALE_TICKS;
            PyroMoves.flag(p, PyroMoves.INHALING, true);
            PyroMoves.sound(p, p.position(), SoundEvents.PLAYER_BREATH, 1.2F, .5F);
        }
        @Override protected boolean tick() {
            p.setDeltaMovement(p.getDeltaMovement().multiply(.6, 1, .6));
            boolean round = PyroMoves.has(p, "full_lungs");
            Vec3 mouth = PyroGeometry.breathOrigin(p, 1), aim = p.getLookAngle();
            double grown = Math.min(1, age / (double) needs), reach = (round ? PyroGeometry.INHALE_ROUND : PyroGeometry.INHALE) * (.35 + .65 * grown);
            if (age % 5 == 1) PyroMoves.show(p, Piece.PYRO_INHALE, mouth, mouth.add(aim.scale(reach)), round ? 2 : 1, p);
            if (age % 3 == 0) {
                for (LivingEntity t : StyleHits.foes(p, mouth, reach + 1)) {
                    if (!round && !inCone(p, mouth, aim, t, reach, .6) || round && !PyroService.exposed(p, mouth, Casts.centre(t))) continue;
                    if (t.isOnFire() && Embers.starve(p, t)) Casts.move(t, p.position().subtract(t.position()).multiply(1, 0, 1).normalize().scale(.42).add(0, .08, 0));
                }
                for (LivingEntity friend : Casts.friends(p, p.position(), reach, true)) if (friend.isOnFire()) friend.clearFire();
                Snuffed.breathe(p, mouth, aim, reach, round);
            }
            if (age == PyroGeometry.INHALE_LONGEST) Soot.firebreak(p);
            return age < needs || age < PyroGeometry.INHALE_LONGEST && Press.held(p, Move.BREATH.key) && p.isShiftKeyDown();
        }
        @Override protected void end() {
            PyroMoves.flag(p, PyroMoves.INHALING, false);
            PyroMoves.pose(p, ArmPose.PYRO_HOLD, 10);
        }
    }

    /** Round them in a ring, off the turn. */
    private static void round(ServerPlayer p) {
        PyroMoves.pose(p, ArmPose.FIRE_SWEEP, 16);
        Vec3 at = p.position();
        PyroMoves.show(p, Piece.PYRO_SWEEP_KICK, at, at, PyroMoves.hue(p, 4), p);
        PyroMoves.sound(p, at, SoundEvents.BLAZE_SHOOT, 1.1F, .7F);
        for (LivingEntity t : StyleHits.foes(p, at.add(0, .8, 0), 4.3)) if (PyroService.exposed(p, p.getEyePosition(), Casts.centre(t)))
            PyroMoves.after(p, 1 + (int) t.distanceTo(p), () -> { if (t.isAlive()) { PyroService.burn(p, t, PyroMoves.damage(p, 3), 5); StyleHits.away(t, at, p.getLookAngle(), .45, .15); } });
    }

    /** For the shut-in fire of a room: whether {@code at} has a roof and walls round it. */
    static boolean indoors(ServerPlayer p, BlockPos at) {
        int shut = 0;
        Vec3 from = Vec3.atCenterOf(at);
        for (Direction d : Direction.values()) if (p.serverLevel().clip(new ClipContext(from, from.add(Vec3.atLowerCornerOf(d.getNormal()).scale(14)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() == HitResult.Type.BLOCK) shut++;
        return shut >= 5;
    }
}

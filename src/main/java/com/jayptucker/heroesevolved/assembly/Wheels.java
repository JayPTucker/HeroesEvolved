package com.jayptucker.heroesevolved.assembly;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.energy.OverexertionService;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Wheel, by itself: bowled at somebody, one under each foot, over somebody's toes, or got on and gone off on. That last is how an
 * assembler gets about: as fast as a horse, up steps, for as long as they like, on hardly anything.
 */
final class Wheels {
    static final ResourceLocation QUICK = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "assembly_wheels"), UP = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "assembly_wheels_step");
    /** On Wheels goes 2.4 times as fast as a walk (sprinting too, that's a horse), and up a whole block. */
    static final double FASTER = 1.4;
    /** One lasts five seconds under each foot, and coming down rolling is good for two. */
    static final int SKATES = 100, LANDS = 40;
    static final double BOWLED = .95, BOWLS = 26, DRAINS = .6;
    private Wheels() {}

    /** On wheels, or off them. */
    static void quick(LivingEntity e, boolean on) {
        set(e.getAttribute(Attributes.MOVEMENT_SPEED), QUICK, FASTER, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL, on);
        set(e.getAttribute(Attributes.STEP_HEIGHT), UP, .55, AttributeModifier.Operation.ADD_VALUE, on);
    }
    private static void set(net.minecraft.world.entity.ai.attributes.AttributeInstance a, ResourceLocation id, double amount, AttributeModifier.Operation how, boolean on) {
        if (a == null || a.hasModifier(id) == on) return;
        if (on) a.addTransientModifier(new AttributeModifier(id, amount, how)); else a.removeModifier(id);
    }
    /** Up the Wall: whoever's on something with a wheel goes up what they run into. */
    static void climb(ServerPlayer owner, LivingEntity r) {
        if (!AssemblySkills.has(owner, AssemblySkills.UP_THE_WALL)) return;
        Vec3 way = r instanceof ServerPlayer p ? AssemblyMoves.forward(p) : r.getLookAngle().multiply(1, 0, 1).normalize();
        BlockPos at = BlockPos.containing(r.position().add(way.scale(.75)).add(0, .6, 0));
        if (r.level().getBlockState(at).getCollisionShape(r.level(), at).isEmpty() && r.level().getBlockState(at.above()).getCollisionShape(r.level(), at.above()).isEmpty()) return;
        if (r.getDeltaMovement().y < .3) StyleMotion.push(r, new Vec3(way.x * .12, .42, way.z * .12));
        r.resetFallDistance();
    }

    static boolean riding(ServerPlayer p) { return Casts.running(p, Ride.class) != null || Works.of(p).stream().anyMatch(w -> w.rider == p); }

    // ---- Get on
    static final class Ride extends AssemblyMoves.Out {
        final boolean lasts; final int until; int still; final List<Entity> towed = new ArrayList<>();
        /** Held, and it's till they get off; or only for a bit, coming down on one, or one under each foot. */
        Ride(ServerPlayer p, int until) { super(p); this.until = until; lasts = until <= 0; }
        @Override protected void open() { quick(p, true); }
        @Override protected boolean tick() {
            if (lasts ? p.isShiftKeyDown() && age > 6 || p.isPassenger() || p.isInWater() : age >= until) return false;
            if (age % 6 == 1) AssemblyMoves.rides(p, lasts ? ArmPose.MATTER_RIDE : ArmPose.MATTER_SKATES);
            if (age % 6 == 1) AssemblyMoves.show(p, Piece.MATTER_WHEELS, p.position(), p.position().add(AssemblyMoves.forward(p)), lasts ? 2 : 1, p);
            climb(p, p);
            Vec3 was = p.position().subtract(p.xo, 0, p.zo);
            if (lasts && age % 10 == 0 && !OverexertionService.drain(p, DRAINS * .5)) return false;
            if (lasts) Rolls.tow(p, p, p.position(), AssemblyMoves.forward(p), towed);
            // Over whoever's toes are in the way.
            if (StyleMotion.dashing(p) || speed() > .24) for (LivingEntity t : StyleHits.foes(p, p.position(), 1.15)) if (hits.add(t.getUUID())) {
                Casts.hurt(p, t, AssemblyGeometry.wheel(AssemblyMoves.tier(p)) * (lasts ? 1 : .7F));
                Casts.move(t, AssemblyMoves.forward(p).scale(.7).add(0, .25, 0));
            }
            AssemblyHidden.balances(p, this);
            return true;
        }
        final java.util.Set<java.util.UUID> hits = new java.util.HashSet<>();
        Vec3 last;
        private double speed() { Vec3 now = p.position(); double d = last == null ? 0 : now.subtract(last).horizontalDistance(); last = now; if (d < .02) still++; else still = 0; return d; }
        @Override protected void end() { if (Works.of(p).stream().noneMatch(w -> w.rider == p)) quick(p, false); }
    }
    static boolean ride(ServerPlayer p) {
        if (p.isPassenger()) return false;
        AssemblyMoves.sound(p, p.position(), SoundEvents.COPPER_STEP, 1, 1.2F);
        AssemblyMoves.go(new Ride(p, 0));
        return true;
    }
    /** One under each foot. */
    static boolean skates(ServerPlayer p) {
        Casts.stop(p, Ride.class);
        AssemblyMoves.go(new Ride(p, SKATES));
        StyleMotion.dash(p, AssemblyMoves.forward(p).scale(.75), 0, 4, 10, false, false);
        AssemblyMoves.sound(p, p.position(), SoundEvents.COPPER_STEP, 1, 1.7F);
        return true;
    }
    /** They come down on it, and they're away. */
    static boolean lands(ServerPlayer p) { AssemblyMoves.pose(p, ArmPose.MATTER_ROLLS_IN, 30); AssemblyMoves.go(new Lands(p)); StyleMotion.cushion(p, 100); Throws.cushion(p, 100); return true; }
    private static final class Lands extends AssemblyMoves.Out {
        Lands(ServerPlayer p) { super(p); }
        @Override protected boolean tick() {
            Throws.cushion(p, 10); StyleMotion.cushion(p, 10);
            if (age % 6 == 1) AssemblyMoves.show(p, Piece.MATTER_WHEELS, p.position(), p.position().add(AssemblyMoves.forward(p)), 1, p);
            if (!p.onGround() && age < 90) return true;
            for (LivingEntity t : StyleHits.foes(p, p.position(), 1.8)) { Casts.hurt(p, t, AssemblyGeometry.wheel(AssemblyMoves.tier(p))); StyleHits.away(t, p.position(), AssemblyMoves.forward(p), .7, .3); }
            StyleMotion.dash(p, AssemblyMoves.forward(p).scale(1.05), 0, 6, 12, false, false);
            AssemblyMoves.sound(p, p.position(), SoundEvents.COPPER_HIT, 1, 1.2F);
            Casts.stop(p, Ride.class);
            AssemblyMoves.go(new Ride(p, LANDS));
            return false;
        }
    }

    // ---- Off it goes
    /** Bowled the way they're looking: the first it hits goes over, and if it fetches up against something of theirs, it locks. */
    static boolean bowl(ServerPlayer p) {
        AssemblyMoves.pose(p, ArmPose.MATTER_BOWL, 12);
        AssemblyMoves.sound(p, p.position(), SoundEvents.COPPER_STEP, 1, .9F);
        AssemblyMoves.go(new Bowled(p, p.position().add(AssemblyMoves.forward(p).scale(.9)).add(0, .1, 0), AssemblyMoves.forward(p), false));
        return true;
    }
    /** Over their toes, and on. */
    static boolean toes(ServerPlayer p) {
        LivingEntity foe = AssemblyMoves.attacker(p, 6);
        if (foe == null) return bowl(p);
        Vec3 way = foe.position().subtract(p.position()).multiply(1, 0, 1).normalize();
        AssemblyMoves.pose(p, ArmPose.MATTER_TOES, 12);
        Captives.hold(p, foe, Captives.How.ROOTED, 20);
        AssemblyMoves.go(new Bowled(p, foe.position().subtract(way.scale(.6)).add(0, .05, 0), way, true));
        return true;
    }
    static final class Bowled extends AssemblyMoves.Out {
        final Work w; final Vec3 way; final boolean toes; double gone;
        Bowled(ServerPlayer p, Vec3 at, Vec3 way, boolean toes) {
            super(p);
            this.way = way; this.toes = toes;
            w = new Work(p, BitKind.WHEEL, at, 0, Matter.PIECE);
            w.face(way); w.way = way; w.rolling = true; w.until = w.now() + AssemblyGeometry.LONE;
            Matter.take(p, Matter.PIECE);
            Works.add(w);
            Matter.sync(p, false);
        }
        @Override protected boolean tick() {
            if (w.gone) return false;
            // Against something it would go with: clack.
            Work with = Works.of(p).stream().filter(o -> o != w && o.level == w.level && o.takes(BitKind.WHEEL) && o.touches(w.at)).findFirst().orElse(null);
            if (with != null && age > 1) { Works.join(w, with); return false; }
            Vec3 was = w.at;
            boolean ok = Rolls.go(w, way, BOWLED);
            gone += w.at.subtract(was).horizontalDistance();
            w.aim = way; w.tell = true;
            if (Rolls.over(w, way, AssemblyGeometry.wheel(AssemblyMoves.tier(p)), .9) > 0) { AssemblyMoves.sound(p, w.at, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1, .9F); if (!toes) ok = false; }
            if (ok && gone < BOWLS && age < 60) return true;
            // It falls over where it stops, and it's a wheel, to be put to something.
            w.rolling = false; w.tell = true; w.born = w.now();
            return false;
        }
    }
}

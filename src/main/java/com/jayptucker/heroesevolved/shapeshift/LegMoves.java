package com.jayptucker.heroesevolved.shapeshift;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.shapeshift.PartKind.Slot;
import com.jayptucker.heroesevolved.shapeshift.ShapeMoves.Keep;
import com.jayptucker.heroesevolved.shapeshift.ShapeMoves.Out;
import com.jayptucker.heroesevolved.styles.Piece;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Legs: a leap, a gallop, no sound at all. */
final class LegMoves {
    private LegMoves() {}

    static boolean press(ServerPlayer p, Press how) {
        switch (how) {
            case AIR -> { if (ShapeshiftSkills.feathered(p)) Casts.start(new Wings(p)); else cat(p); }
            case SPRINT -> { if (Casts.running(p, Gallop.class) != null) return ShapeMoves.refuse(p, "galloping"); ShapeMoves.grow(p, PartKind.HOOVES); Casts.start(new Gallop(p)); }
            case SNEAK -> paws(p);
            case DODGE -> kick(p);
            default -> { return leap(p); }
        }
        return true;
    }

    /** Eight blocks, over whatever's in the way. */
    private static boolean leap(ServerPlayer p) {
        Parts.Worn had = Parts.PARTS.worn(p, Slot.LEGS);
        boolean kept = had != null && had.kept && !Parts.PARTS.surging(p);
        Parts.Worn w = kept ? had : ShapeMoves.grow(p, Slot.LEGS, StyleHits.aimed(p, 9, 1.5));
        if (w == null) return false;
        Vec3 way = ShapeMoves.forward(p);
        Casts.launch(p, way.scale(PartGeometry.LEAP).add(0, PartGeometry.LEAP_UP, 0));
        ShapeMoves.pose(p, ArmPose.SHIFT_LEAP, 16);
        ShapeMoves.sound(p, p.position(), w.kind == PartKind.HOOVES ? SoundEvents.HORSE_JUMP : w.kind == PartKind.CLIMBERS ? SoundEvents.SPIDER_STEP : SoundEvents.GOAT_LONG_JUMP, 1, 1);
        ShapeMoves.show(p, Piece.SHIFT_KICKOFF, p.position(), p.position().add(way), 1, null, w.kind.ordinal());
        Casts.start(new Leap(p, w));
        Casts.start(new Keep(p, Slot.LEGS, kept));
        return true;
    }
    /** Until they're down, however far that is: and with Eight of Them, whoever they come down on stays there. */
    static final class Leap extends Out {
        final Parts.Worn w;
        Leap(ServerPlayer p, Parts.Worn w) { super(p); this.w = w; }
        @Override protected boolean tick() {
            p.resetFallDistance();
            if (p.isInWater() || p.onClimbable() || age > 100) return false;
            if (age < 4 || !p.onGround()) return true;
            boolean pins = ShapeMoves.has(p, ShapeshiftSkills.EIGHT);
            for (LivingEntity t : ShapeMoves.foes(p, p.position().add(0, .5, 0), PartGeometry.PINS)) {
                ShapeMoves.blow(p, t, w, ShapeMoves.power(p) * (pins ? .8 : .45), ShapeMoves.away(p.position(), t.position(), ShapeMoves.forward(p)).scale(pins ? .1 : 1));
                if (pins && t.isAlive()) { ShapeMoves.hold(p, t, PartGeometry.PINNED); ShapeMoves.show(p, Piece.SHIFT_PIN, t.position(), t.position().add(0, t.getBbHeight(), 0), t.getBbWidth(), t); }
            }
            ShapeMoves.pose(p, ArmPose.SHIFT_LAND, 12);
            ShapeMoves.sound(p, p.position(), SoundEvents.GOAT_STEP, 1, .8F);
            return false;
        }
    }

    // ---- In the air
    /** A cat's. They'll land on their feet, and it won't hurt. */
    static void cat(ServerPlayer p) {
        ShapeMoves.grow(p, PartKind.SPRINGS);
        ShapeMoves.pose(p, ArmPose.SHIFT_CAT, 18);
        StyleMotion.push(p, ShapeMoves.forward(p).scale(.45).add(0, Math.max(.22, p.getDeltaMovement().y * .2), 0));
        ShapeMoves.sound(p, p.position(), SoundEvents.CAT_AMBIENT, .7F, 1.3F);
        Casts.start(new Cat(p));
    }
    static final class Cat extends Out {
        Cat(ServerPlayer p) { super(p); }
        @Override protected boolean tick() {
            p.resetFallDistance();
            if (age > 6 && p.fallDistance > 0 && age % 8 == 0) ShapeMoves.pose(p, ArmPose.SHIFT_CAT, 12);
            if (p.isInWater() || age > 400) return false;
            if (age < 3 || !p.onGround()) return true;
            ShapeMoves.pose(p, ArmPose.SHIFT_LAND, 10);
            return false;
        }
    }

    /** Birds of a Feather. Three flaps, and it's down from there; but it's a long way down, and it goes wherever they look ({@code client/PartLayer}). */
    static final class Wings extends Out {
        int flaps, flapped = -100;
        Wings(ServerPlayer p) { super(p); Casts.all(Wings.class).forEach(o -> { if (o.p == p) o.stop(); }); flap(); }
        boolean flap() {
            if (flaps >= PartGeometry.FLAPS || age - flapped < 6) return false;
            flaps++; flapped = age;
            Parts.PARTS.wings(p, PartGeometry.GLIDE);
            ShapeMoves.pose(p, ArmPose.SHIFT_FLAP, 20);
            StyleMotion.push(p, ShapeMoves.forward(p).scale(PartGeometry.GLIDES).add(0, PartGeometry.FLAP_UP, 0));
            ShapeMoves.sound(p, p.position(), SoundEvents.ENDER_DRAGON_FLAP, .6F, 1.5F);
            return true;
        }
        @Override protected boolean tick() {
            p.resetFallDistance();
            if (age - flapped > 0 && (age - flapped) % 14 == 0) ShapeMoves.pose(p, ArmPose.SHIFT_FLAP, 20);
            return !p.isInWater() && !p.isPassenger() && age - flapped < PartGeometry.GLIDE && (age < 3 || !p.onGround());
        }
        @Override protected void end() { Parts.PARTS.wings(p, 0); if (p.onGround()) ShapeMoves.pose(p, ArmPose.SHIFT_LAND, 10); }
    }
    /** The key again, up there: another flap, and it's free. */
    static boolean flap(ServerPlayer p) { Wings w = Casts.running(p, Wings.class); return w != null && !p.onGround() && w.flap(); }

    // ---- Sprinting
    /** On all four, for four seconds; or, with somebody on, for as long as they stay on. Nobody stands in the way. */
    static final class Gallop extends Out {
        final Set<LivingEntity> hit = new HashSet<>(); final boolean carries = ShapeMoves.has(p, ShapeshiftSkills.GIDDY_UP);
        Gallop(ServerPlayer p) { super(p); Parts.PARTS.four(p, PartGeometry.GALLOP); ShapeMoves.pose(p, ArmPose.SHIFT_GALLOP, 12); ShapeMoves.sound(p, p.position(), SoundEvents.HORSE_GALLOP, 1, .9F); if (carries) up(); }
        private void up() {
            ServerPlayer f = ShapeMoves.friends(p, 3).stream().filter(x -> !x.isPassenger() && !x.isShiftKeyDown()).findFirst().orElse(null);
            if (f != null && !p.isVehicle()) f.startRiding(p, true);
        }
        @Override protected boolean tick() {
            boolean ridden = carries && p.isVehicle();
            if (ridden) Parts.PARTS.body(p).four = com.jayptucker.heroesevolved.newpower.Reserve.now(p) + 10;
            if (!ridden && age > PartGeometry.GALLOP || p.isInWater()) return false;
            if (age % 8 == 0) { ShapeMoves.pose(p, ArmPose.SHIFT_GALLOP, 12); if (p.onGround()) ShapeMoves.sound(p, p.position(), SoundEvents.HORSE_GALLOP, .8F, .9F); }
            Parts.Worn w = Parts.PARTS.worn(p, Slot.LEGS);
            if (w == null) w = Parts.PARTS.grow(p, Slot.LEGS, Bestiary.of(p, PartKind.HOOVES), 20);
            else if (!w.kept) w.until = Math.max(w.until, com.jayptucker.heroesevolved.newpower.Reserve.now(p) + 12);
            if (w != null && p.getKnownMovement().horizontalDistance() > .2) for (LivingEntity t : ShapeMoves.foes(p, ShapeMoves.middle(p).add(ShapeMoves.forward(p).scale(.8)), PartGeometry.TRAMPLES)) if (hit.add(t)) {
                Vec3 way = ShapeMoves.forward(p), side = StyleHits.right(way);
                double which = t.position().subtract(p.position()).dot(side) >= 0 ? 1 : -1;
                ShapeMoves.blow(p, t, w, ShapeMoves.power(p) * .5, way.scale(.5).add(side.scale(which)).normalize());
            }
            return true;
        }
        @Override protected void end() { Parts.PARTS.four(p, 0); if (carries) p.ejectPassengers(); }
    }

    // ---- Sneaking
    /** Paws: nothing hears them, and plates and tripwires don't feel them. */
    static void paws(ServerPlayer p) {
        ShapeMoves.grow(p, PartKind.SPRINGS);
        Parts.PARTS.quiet(p, PartGeometry.PAWS);
        Casts.start(new Paws(p));
        ShapeMoves.pose(p, ArmPose.SHIFT_FIT, 14);
        ShapeMoves.say(p, "shapeshift.heroesevolved.paws");
    }
    static final class Paws extends Out {
        Paws(ServerPlayer p) { super(p); Casts.all(Paws.class).forEach(o -> { if (o.p == p) o.stop(); }); }
        @Override protected boolean tick() {
            if (age % 10 == 0) Parts.PARTS.grow(p, Slot.LEGS, legs(), 24);
            return Parts.PARTS.quiet(p);
        }
        private ShapeshiftForm legs() { Parts.Worn w = Parts.PARTS.worn(p, Slot.LEGS); return w != null ? w.form : Bestiary.of(p, PartKind.SPRINGS); }
    }

    // ---- After a dodge
    /** Both hooves, backwards. */
    static void kick(ServerPlayer p) {
        LivingEntity t = ShapeMoves.attacker(p, PartGeometry.KICK + 1.5);
        Parts.Worn w = ShapeMoves.grow(p, PartKind.HOOVES);
        ShapeMoves.pose(p, ArmPose.SHIFT_KICK, 14);
        ShapeMoves.sound(p, p.position(), SoundEvents.HORSE_ANGRY, .9F, 1);
        if (w == null) return;
        ShapeMoves.after(p, 2, () -> {
            Vec3 at = t != null ? t.position() : p.position().subtract(ShapeMoves.forward(p).scale(1.5));
            for (LivingEntity x : ShapeMoves.foes(p, at.add(0, .8, 0), 1.8)) {
                Vec3 way = ShapeMoves.away(p.position(), x.position(), ShapeMoves.forward(p).scale(-1));
                ShapeMoves.blow(p, x, w, ShapeMoves.power(p) * 1.4, way);
                if (x.isAlive() && !Casts.boss(x)) Casts.hurl(p, x, way.scale(1.55).add(0, .42, 0), 3);
            }
            CameraShakePayload.sendAround(p.serverLevel(), at, 10, .3F, 6);
        });
    }
    static void forget(ServerPlayer p) { Parts.PARTS.quiet(p, 0); }
}

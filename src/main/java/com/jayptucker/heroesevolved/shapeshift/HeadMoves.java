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
import java.util.Comparator;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/** Head: bite, butt, shriek; and what it can smell, and who it can talk to. */
final class HeadMoves {
    private HeadMoves() {}

    static boolean canUse(ServerPlayer p, Press how) {
        return how != Press.DODGE || ShapeMoves.foes(p, p.position(), ShapeshiftTricks.NIGHTMARE_RANGE).stream().anyMatch(t -> !ShapeshiftTricks.unafraid(t)) || ShapeMoves.refuse(p, "nightmare_none");
    }
    static boolean press(ServerPlayer p, Press how) {
        switch (how) {
            case AIR -> { if (ShapeMoves.grow(p, PartKind.HORNS) == null) return false; Casts.start(new Dive(p)); }
            case SPRINT -> { if (ShapeMoves.grow(p, PartKind.HORNS) == null) return false; Casts.start(new Ram(p)); }
            case SNEAK -> { return voice(p); }
            case DODGE -> { return ShapeshiftTricks.nightmare(p, PartGeometry.FRIGHT); }
            default -> { return bite(p); }
        }
        return true;
    }

    // ---- Bite, butt, shriek
    private static boolean bite(ServerPlayer p) {
        Parts.Worn had = Parts.PARTS.worn(p, Slot.HEAD);
        boolean kept = had != null && had.kept && !Parts.PARTS.surging(p);
        Parts.Worn w = kept ? had : ShapeMoves.grow(p, Slot.HEAD, StyleHits.aimed(p, 6, 1));
        if (w == null) return false;
        ShapeMoves.pose(p, w.kind == PartKind.HORNS ? ArmPose.SHIFT_BUTT : w.kind == PartKind.EARS ? ArmPose.SHIFT_SHRIEK : ArmPose.SHIFT_BITE, 14);
        if (w.kind != PartKind.EARS && StyleHits.aimed(p, PartGeometry.BITE + 1.5, .9) != null) StyleMotion.push(p, ShapeMoves.forward(p).scale(.42).add(0, Math.min(0, p.getDeltaMovement().y), 0));
        ShapeMoves.after(p, PartGeometry.HITS, () -> land(p, w));
        Casts.start(new Keep(p, Slot.HEAD, kept));
        return true;
    }
    private static void land(ServerPlayer p, Parts.Worn w) {
        Vec3 eye = p.getEyePosition(), aim = p.getLookAngle();
        if (w.kind == PartKind.EARS) {
            ShapeMoves.show(p, Piece.SHIFT_SHRIEK, eye, eye.add(aim.scale(PartGeometry.SHRIEK)), 1, p);
            ShapeMoves.sound(p, eye, SoundEvents.BAT_HURT, 1.4F, .6F);
            ShapeMoves.sound(p, eye, SoundEvents.WARDEN_SONIC_BOOM, .35F, 1.8F);
            for (LivingEntity t : ShapeMoves.foes(p, p.position().add(0, 1, 0), PartGeometry.SHRIEK)) {
                Vec3 to = ShapeMoves.middle(t).subtract(eye);
                if (to.normalize().dot(aim) > .55 && StyleHits.exposed(p, eye, ShapeMoves.middle(t))) ShapeMoves.blow(p, t, w, ShapeMoves.power(p) * .55, ShapeMoves.away(p.position(), t.position(), aim));
            }
            return;
        }
        ShapeMoves.sound(p, eye, w.kind == PartKind.HORNS ? SoundEvents.GOAT_PREPARE_RAM : SoundEvents.WOLF_GROWL, .9F, 1.1F);
        LivingEntity t = ShapeMoves.ahead(p, PartGeometry.BITE, .8);
        if (t == null) return;
        double power = ShapeMoves.power(p) * (w.kind == PartKind.JAWS ? 1.05 : .95);
        ShapeMoves.blow(p, t, w, power, ShapeMoves.away(p.position(), t.position(), ShapeMoves.forward(p)));
        // Two Heads: the other one's already got somebody else.
        if (ShapeMoves.has(p, ShapeshiftSkills.TWO_HEADS)) ShapeMoves.foes(p, ShapeMoves.middle(p), 5).stream().filter(x -> x != t && StyleHits.exposed(p, eye, ShapeMoves.middle(x))).min(Comparator.comparingDouble(x -> x.distanceToSqr(p))).ifPresent(x -> {
            ShapeMoves.show(p, Piece.SHIFT_REACH, eye, ShapeMoves.middle(x), 9, p, w.kind.ordinal() | 128);
            ShapeMoves.blow(p, x, w, power * .8, ShapeMoves.away(p.position(), x.position(), ShapeMoves.forward(p)));
        });
    }

    // ---- In the air
    /** Straight down, horns first. */
    static final class Dive extends Out {
        double top = p.getY();
        Dive(ServerPlayer p) { super(p); StyleMotion.push(p, ShapeMoves.forward(p).scale(.25).add(0, -1, 0)); ShapeMoves.pose(p, ArmPose.SHIFT_DIVE, 14); ShapeMoves.sound(p, p.position(), SoundEvents.GOAT_SCREAMING_PREPARE_RAM, 1, .9F); }
        @Override protected boolean tick() {
            top = Math.max(top, p.getY());
            Parts.Worn w = Parts.PARTS.worn(p, Slot.HEAD);
            if (w != null && !w.kept) w.until = Math.max(w.until, com.jayptucker.heroesevolved.newpower.Reserve.now(p) + 10);
            if (p.isInWater()) return false;
            if (!p.onGround() && age < 200) { if (age % 8 == 0) ShapeMoves.pose(p, ArmPose.SHIFT_DIVE, 14); return true; }
            double fell = top - p.getY(), r = PartGeometry.dive(fell);
            for (LivingEntity t : ShapeMoves.foes(p, p.position().add(0, .5, 0), r)) if (w != null) ShapeMoves.blow(p, t, w, Math.min(17, ShapeMoves.power(p) * .8 + fell * .5), ShapeMoves.away(p.position(), t.position(), ShapeMoves.forward(p)).scale(.6));
            ShapeMoves.show(p, Piece.SHIFT_THUD, p.position(), p.position(), r, null);
            ShapeMoves.pose(p, ArmPose.SHIFT_LAND, 14);
            ShapeMoves.sound(p, p.position(), SoundEvents.MACE_SMASH_GROUND_HEAVY, 1, 1);
            CameraShakePayload.sendAround(level, p.position(), 20, (float) Math.min(1.1, .4 + fell / 40), 10);
            p.resetFallDistance();
            return false;
        }
    }

    // ---- Sprinting
    /** The further they ran, the further whoever it is goes. */
    static final class Ram extends ShapeMoves.Hands {
        final Vec3 way = ShapeMoves.forward(p); double ran; Vec3 last = p.position(); int stuck;
        Ram(ServerPlayer p) { super(p); ShapeMoves.pose(p, ArmPose.SHIFT_RAM, 12); ShapeMoves.sound(p, p.position(), SoundEvents.GOAT_PREPARE_RAM, 1.1F, 1); }
        @Override protected boolean tick() {
            if (age % 8 == 0) ShapeMoves.pose(p, ArmPose.SHIFT_RAM, 12);
            StyleMotion.push(p, way.scale(Math.min(PartGeometry.RAM_SPEED, .6 + age * .06)).add(0, p.onGround() ? -.08 : Math.min(0, p.getDeltaMovement().y), 0));
            double step = p.position().subtract(last).horizontalDistance();
            last = p.position();
            ran += step;
            stuck = age > 3 && step < .1 ? stuck + 1 : 0;
            Parts.Worn w = Parts.PARTS.worn(p, Slot.HEAD);
            if (w == null) return false;
            List<LivingEntity> hit = ShapeMoves.foes(p, ShapeMoves.middle(p).add(way.scale(.9)), PartGeometry.RAM_WIDE);
            if (!hit.isEmpty()) {
                double k = Math.min(1, ran / PartGeometry.RAM);
                for (LivingEntity t : hit) {
                    ShapeMoves.blow(p, t, w, ShapeMoves.power(p) * (.8 + .8 * k), way.scale(.7 + .3 * k));
                    if (t.isAlive() && !Casts.boss(t)) Casts.hurl(p, t, way.scale(.9 + 1.1 * k).add(0, .34 + .14 * k, 0), 2 + 3 * k);
                }
                StyleMotion.push(p, way.scale(-.25).add(0, .15, 0));
                ShapeMoves.pose(p, ArmPose.SHIFT_BUTT, 10);
                CameraShakePayload.sendAround(level, p.position(), 14, (float) (.25 + .4 * k), 8);
                return false;
            }
            if (ran < PartGeometry.RAM && stuck < 3) return true;
            StyleMotion.push(p, way.scale(.2).add(0, p.getDeltaMovement().y, 0));
            return false;
        }
    }

    // ---- Sneaking
    /** Its voice. If they're after them, off they go; if they're not, over they come. */
    static boolean voice(ServerPlayer p) {
        Parts.Worn w = Parts.PARTS.kept(p, Slot.HEAD) ? Parts.PARTS.worn(p, Slot.HEAD) : ShapeMoves.grow(p, Slot.HEAD, Bestiary.chosen(p, Slot.HEAD));
        if (w == null) return false;
        boolean loud = ShapeMoves.has(p, ShapeshiftSkills.LOUD_MOUTH);
        LivingEntity like = ShapeshiftForms.example(p.serverLevel(), w.form.type());
        String kin = ShapeshiftForms.kin(like);
        ShapeMoves.pose(p, ArmPose.SHIFT_CALL, 18);
        if (like instanceof Mob mob) { mob.setPos(p.getEyePosition()); mob.playAmbientSound(); }
        ShapeMoves.show(p, Piece.SHIFT_SHRIEK, p.getEyePosition(), p.getEyePosition().add(0, 1, 0), 2.4, p);
        List<Mob> heard = p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(PartGeometry.VOICE), m -> m.isAlive() && !Casts.boss(m) && !(m instanceof ShapeDecoy) && (loud || kin.equals(ShapeshiftForms.kin(m))));
        boolean after = heard.stream().anyMatch(m -> kin.equals(ShapeshiftForms.kin(m)) && ShapeshiftService.targets(m, p));
        int n = 0;
        for (Mob m : heard) {
            boolean own = kin.equals(ShapeshiftForms.kin(m));
            if (own && after) ShapeshiftTricks.frighten(m, p.position(), ShapeshiftTricks.FRIGHT_TICKS);
            else if (own) Followers.call(p, m, PartGeometry.FOLLOWS);
            else { ShapeshiftTricks.hush(m, PartGeometry.LOUD); Followers.call(p, m, PartGeometry.LOUD); }
            n++;
        }
        ShapeMoves.say(p, n == 0 ? "shapeshift.heroesevolved.voice_none" : after ? "shapeshift.heroesevolved.voice_off" : "shapeshift.heroesevolved.voice_come", n);
        return true;
    }
}

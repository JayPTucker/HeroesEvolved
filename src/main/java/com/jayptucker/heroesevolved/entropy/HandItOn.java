package com.jayptucker.heroesevolved.entropy;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.energy.OverexertionService;
import com.jayptucker.heroesevolved.entropy.EntropyService.Look;
import com.jayptucker.heroesevolved.entropy.EntropyService.Move;
import com.jayptucker.heroesevolved.entropy.Places.How;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.styles.StyleOps;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.entropy.EntropyGeometry.*;
import static com.jayptucker.heroesevolved.entropy.EntropyService.*;

/** Hand It On: what is on you, or on one of them, given to somebody else. */
final class HandItOn {
    private HandItOn() {}

    static boolean press(ServerPlayer p, Press how) {
        return switch (how) {
            case TAP -> scrape(p);
            case AIR -> scatter(p);
            case SPRINT -> { if (!Grey.GREY.has(p, 1)) { say(p, "entropy.heroesevolved.clean"); yield false; } pose(p, ArmPose.ENT_SHOULDER, SHOULDER + 6); Casts.start(new Shoulder(p)); yield true; }
            case SNEAK -> takeBack(p);
            case DODGE -> trip(p);
        };
    }

    /** A handful of rust scraped off the arm and thrown, 16 blocks; or the piece you pulled off somebody. Still held with a foe in reach, you walk it. */
    private static boolean scrape(ServerPlayer p) {
        Spoils.Spoil piece = Spoils.held(p);
        if (piece == null && !Grey.GREY.has(p, 1)) { say(p, "entropy.heroesevolved.clean"); return false; }
        pose(p, piece == null ? ArmPose.ENT_SCRAPE : ArmPose.ENT_THROW, 16);
        if (piece == null) { show(p, Piece.ENT_SCRAPE, hand(p, false), hand(p, true), 1, p); sound(p, p.position(), SoundEvents.GRINDSTONE_USE, .35F, .7F); }
        Look near = look(p, REACH);
        Casts.start(new Scrape(p, near == null ? null : near.body()));
        return true;
    }

    static final class Scrape extends Casts.Cast {
        private final LivingEntity near;
        Scrape(ServerPlayer p, LivingEntity near) { super(p, NewPowers.ENTROPY); this.near = near; }
        @Override protected boolean tick() {
            if (age < SCRAPE) return true;
            // The question waits for the hand to be full: still down with somebody in front of you, you take hold of them.
            if (near != null && near.isAlive() && Press.held(p, Move.PASS.key) && near.distanceTo(p) < REACH + 1.5 && Places.ages(p, near) && !Casts.boss(near)) { Casts.start(new Walk(p, near)); return false; }
            Spoils.Spoil piece = Spoils.spend(p);
            if (piece == null && !pay(p, 2)) return false;
            Vec3 from = hand(p, true), aim = p.getLookAngle();
            Casts.start(new Thrown(p, from, StyleHits.reach(p, p.getEyePosition(), aim, THROW).subtract(from).normalize().scale(THROW_SPEED).add(0, .06, 0), piece));
            sound(p, from, SoundEvents.SNOWBALL_THROW, 1, .6F);
            return false;
        }
    }

    /** Rust in the air: it falls a little, and is a print wherever it lands. */
    static final class Thrown extends Casts.Cast {
        private Vec3 at, v; private final Spoils.Spoil piece;
        Thrown(ServerPlayer p, Vec3 at, Vec3 v, Spoils.Spoil piece) {
            super(p, NewPowers.ENTROPY); this.at = at; this.v = v; this.piece = piece;
            show(p, Piece.ENT_THROWN, at, at.add(v), piece == null ? 1 : 2, p, piece == null ? 0 : piece.stuff().ordinal() + 1);
        }
        @Override protected boolean loose() { return true; }
        @Override protected boolean tick() {
            Vec3 to = at.add(v);
            var wall = level.clip(new ClipContext(at, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
            if (wall.getType() != HitResult.Type.MISS) to = wall.getLocation();
            LivingEntity foe = null; double least = 99; Vec3 on = to;
            for (LivingEntity t : StyleHits.foes(p, at.lerp(to, .5), at.distanceTo(to) + 1)) {
                Vec3 hit = t.getBoundingBox().inflate(.25).clip(at, to).orElse(t.getBoundingBox().inflate(.25).contains(at) ? at : null);
                if (hit != null && hit.distanceTo(at) < least) { least = hit.distanceTo(at); foe = t; on = hit; }
            }
            if (foe != null) { land(foe, on); return false; }
            if (wall.getType() != HitResult.Type.MISS) {
                show(p, Piece.ENT_SPLASH, to, to.add(Vec3.atLowerCornerOf(wall.getDirection().getNormal())), 1, null);
                if (piece == null) Handprint.ground(p, wall);
                return false;
            }
            at = to; v = v.add(0, -.035, 0);
            return age < 26;
        }
        private void land(LivingEntity t, Vec3 on) {
            show(p, Piece.ENT_SPLASH, on, on.subtract(v), 1, t);
            sound(p, on, SoundEvents.SAND_HIT, 1.2F, .7F);
            if (piece != null) { StyleHits.hurt(p, t, (float) damage(p, 6)); sound(p, on, SoundEvents.ITEM_BREAK, 1, .7F); Casts.move(t, v.normalize().scale(.4).add(0, .15, 0)); }
            if (!Places.ages(p, t)) return;
            Place place = EntropyService.on(t, at, v.normalize()).place();
            Places.print(p, t, place, How.TOUCH);
            if (has(p, "runs_in_the_family")) family(p, t);
            if (has(p, "all_yours")) all(p, t);
        }
    }

    /** Runs in the Family: it comes up on every foe of the same kind close by. Players are never "a kind". */
    static void family(ServerPlayer p, LivingEntity t) {
        if (t instanceof Player || Casts.boss(t)) return;
        int n = 0;
        for (LivingEntity kin : StyleHits.foes(p, t.position(), FAMILY)) {
            if (kin == t || kin.getType() != t.getType() || n++ >= 5) continue;
            show(p, Piece.ENT_LEAP, Casts.centre(t), Casts.centre(kin), 1, kin);
            after(p, 6, () -> Places.print(p, kin, Place.CHEST, How.QUIET));
        }
    }
    /** All Yours: every other edge of theirs goes to the one it hit. */
    static void all(ServerPlayer p, LivingEntity t) {
        for (Places.Body b : Places.by(p)) {
            if (b.body == t || b.body.distanceToSqr(t) > 24 * 24) continue;
            Vec3 from = Casts.centre(b.body);
            int had = Places.lift(b.body);
            show(p, Piece.ENT_LEAP, from, Casts.centre(t), 1.5, t);
            after(p, 6, () -> { int left = had; for (Place at : Place.ALL) if (left > 0 && !Places.old(t, at)) { Places.ripen(p, t, at); left--; } Places.linger(t, 60); });
        }
    }

    /** Holding on to one and walking it into its friends. */
    static final class Walk extends Casts.Cast {
        private final LivingEntity foe;
        Walk(ServerPlayer p, LivingEntity foe) {
            super(p, NewPowers.ENTROPY); this.foe = foe;
            flag(p, WALKING, true);
            if (!Places.any(foe) && pay(p, 1)) Handprint.print(p, foe, Place.HOLDS, Casts.centre(foe), How.TOUCH);
        }
        @Override protected boolean tick() {
            if (!foe.isAlive() || foe.level() != level || foe.distanceTo(p) > 5) return false;
            if (age % 10 == 1) { pose(p, ArmPose.ENT_WALK, 14); Captives.hold(p, foe, Captives.How.HELD, 12); }
            Vec3 way = StyleHits.level(p), to = p.position().add(way.scale(1.15 + foe.getBbWidth() * .5)).subtract(foe.position());
            StyleMotion.push(foe, new Vec3(Math.clamp(to.x * .5, -.6, .6), Math.max(foe.getDeltaMovement().y, to.y > .4 ? .34 : -.3), Math.clamp(to.z * .5, -.6, .6)));
            foe.setYRot(p.getYRot()); foe.setYHeadRot(p.getYRot()); foe.yBodyRot = p.getYRot();
            Places.keep(foe);
            // Whoever it is walked into takes it at once.
            for (LivingEntity t : StyleHits.foes(p, Casts.centre(foe), 1.8)) if (t != foe && !Places.any(t) && Places.any(foe) && t.getBoundingBox().inflate(.4).intersects(foe.getBoundingBox())) {
                Handprint.print(p, t, Place.CHEST, Casts.centre(t), How.QUIET);
                Casts.move(t, way.scale(.35).add(0, .15, 0));
                sound(p, Casts.centre(t), SoundEvents.PLAYER_ATTACK_KNOCKBACK, .9F, .7F);
            }
            return Press.held(p, Move.PASS.key) && age < WALK_MOST && OverexertionService.drain(p, .35);
        }
        @Override protected void end() {
            flag(p, WALKING, false);
            Captives.free(foe, p);
            if (foe.isAlive() && foe.distanceTo(p) < 5) { Captives.free(foe); pose(p, ArmPose.ENT_PALMS, 12); Casts.hurl(p, foe, StyleHits.level(p).scale(.9).add(0, .3, 0), damage(p, 3)); Casts.start(new Line(p, foe, 3)); }
        }
    }

    /** A body thrown at others: whoever it meets takes its edge, and is thrown on in their turn. */
    static final class Line extends Casts.Cast {
        private LivingEntity body; private int left; private final Set<UUID> done = new HashSet<>(); private Vec3 way;
        Line(ServerPlayer p, LivingEntity body, int left) { super(p, NewPowers.ENTROPY); this.body = body; this.left = left; way = StyleHits.level(p); done.add(body.getUUID()); }
        @Override protected boolean loose() { return true; }
        @Override protected boolean tick() {
            for (LivingEntity t : StyleHits.foes(p, Casts.centre(body), 2.2)) if (!done.contains(t.getUUID()) && t.getBoundingBox().inflate(.5).intersects(body.getBoundingBox())) {
                done.add(t.getUUID());
                Places.print(p, t, Place.CHEST, How.QUIET);
                show(p, Piece.ENT_KNOCK, Casts.centre(body), Casts.centre(t), 1, t);
                sound(p, Casts.centre(t), SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1, .7F);
                Casts.hurl(p, t, way.scale(.8).add(0, .28, 0), damage(p, 2));
                body = t; age = 0;
                return --left > 0;
            }
            return age < 16;
        }
    }

    /** A shoulder into one, and that one into the next. */
    static final class Shoulder extends Casts.Cast {
        Shoulder(ServerPlayer p) { super(p, NewPowers.ENTROPY); StyleMotion.dash(p, StyleHits.level(p).scale(.7), 0, SHOULDER, SHOULDER + 2, false, false); sound(p, p.position(), SoundEvents.PLAYER_ATTACK_WEAK, 1, .6F); }
        @Override protected boolean tick() {
            Vec3 way = StyleHits.level(p);
            for (LivingEntity t : StyleHits.foes(p, p.position().add(way.scale(.9)).add(0, 1, 0), 1.6)) {
                if (!pay(p, 1)) return false;
                StyleMotion.push(p, way.scale(.1));
                Handprint.print(p, t, Place.CHEST, Casts.centre(t).subtract(way.scale(t.getBbWidth() * .5)), How.TOUCH);
                StyleHits.hurt(p, t, (float) damage(p, 2.5));
                Casts.hurl(p, t, way.scale(1).add(0, .3, 0), damage(p, 3));
                Casts.start(new Line(p, t, 4));
                show(p, Piece.ENT_KNOCK, Casts.centre(t).subtract(way.scale(.4)), Casts.centre(t).add(way), 1.3, t);
                shake(p, t.position(), 7, .25F, 6);
                sound(p, t.position(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.2F, .5F);
                return false;
            }
            return age < SHOULDER;
        }
    }

    /** Scattered on everyone underneath. */
    private static boolean scatter(ServerPlayer p) {
        if (!Grey.GREY.has(p, 2)) { say(p, "entropy.heroesevolved.clean"); return false; }
        Vec3 ground = StyleOps.ground(p.serverLevel(), p.position()), at = new Vec3(p.getX(), Math.min(ground.y, p.getY()), p.getZ());
        double wide = Math.min(5, 3 + (p.getY() - at.y) * .25);
        pose(p, ArmPose.ENT_SCATTER, 16);
        Grey.GREY.spend(p, 2);
        show(p, Piece.ENT_RAIN, p.position().add(0, .8, 0), at, wide, null);
        sound(p, p.position(), SoundEvents.SAND_BREAK, 1.2F, .8F);
        int falls = 6 + (int) Math.min(10, (p.getY() - at.y) * 1.2);
        after(p, falls, () -> {
            for (LivingEntity t : StyleHits.foes(p, at.add(0, .8, 0), wide + .5)) if (Places.ages(p, t)) { Places.print(p, t, Place.HEAD, How.TOUCH); show(p, Piece.ENT_SPLASH, t.position().add(0, t.getBbHeight(), 0), t.position().add(0, t.getBbHeight() + 1, 0), .8, t); }
            sound(p, at, SoundEvents.SAND_FALL, 1, .8F);
        });
        return true;
    }

    /** Rot, poison and stiffness drawn out of a friend, or the edge out of a foe: it comes back up the arms as streaks. */
    private static boolean takeBack(ServerPlayer p) {
        if (HiddenHands.rustOut(p)) return true;
        LivingEntity t = com.jayptucker.heroesevolved.ability.Targeting.livingEntityInSight(p, 6, e -> e != p && (com.jayptucker.heroesevolved.team.Allies.allied(p, e) || Places.any(e)));
        if (t == null) t = p;
        LivingEntity from = t;
        boolean friend = from == p || com.jayptucker.heroesevolved.team.Allies.allied(p, from);
        int bad = 0;
        if (friend) { for (var e : from.getActiveEffects()) if (e.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) bad++; if (from.isOnFire() || from.getTicksFrozen() > 0) bad++; }
        if (friend && bad == 0 && from.getHealth() >= from.getMaxHealth()) { say(p, "entropy.heroesevolved.nothing_to_take"); return false; }
        int streaks = Math.min(3, Math.max(1, bad));
        pose(p, ArmPose.ENT_TAKE, 22);
        show(p, Piece.ENT_DRAW, Casts.centre(from), p.position().add(0, 1.2, 0), Math.max(1, from.getBbHeight() * .6), p, from.getId());
        sound(p, Casts.centre(from), SoundEvents.HONEYCOMB_WAX_ON, .8F, .6F);
        later(p, TAKE, () -> {
            if (!from.isAlive()) return;
            if (friend) {
                StyleOps.cleanse(from);
                from.setTicksFrozen(0);
                StyleOps.heal(from, (float) (3 * com.jayptucker.heroesevolved.newpower.NewPowers.grown(EntropyService.level(p))));
                Grey.GREY.give(p, streaks, false);
            } else { int n = Places.lift(from); Grey.GREY.give(p, Math.min(3, n), false); }
            sound(p, p.position(), SoundEvents.SAND_PLACE, .8F, .7F);
        });
        return true;
    }

    /** The attacker tripped into the foe behind it, print and all. */
    private static boolean trip(ServerPlayer p) {
        LivingEntity foe = Press.evaded(p);
        if (foe == null || foe.distanceTo(p) > 5) { Look at = look(p, REACH + .5); foe = at == null ? null : at.body(); }
        if (foe == null || !Grey.GREY.has(p, 1)) return scrape(p);
        LivingEntity t = foe, behind = null; double least = 7 * 7;
        for (LivingEntity o : StyleHits.foes(p, t.position(), 7)) if (o != t && o.distanceToSqr(t) < least) { least = o.distanceToSqr(t); behind = o; }
        Vec3 way = behind != null ? behind.position().subtract(t.position()).multiply(1, 0, 1).normalize() : t.position().subtract(p.position()).multiply(1, 0, 1).normalize();
        pose(p, ArmPose.ENT_TRIP, 16);
        Vec3 dir = way;
        later(p, 4, () -> {
            if (!t.isAlive() || !pay(p, 1)) return;
            Handprint.print(p, t, Place.LEGS, t.position().add(0, .5, 0), How.TOUCH);
            StyleHits.hurt(p, t, (float) damage(p, 2));
            Casts.hurl(p, t, dir.scale(.95).add(0, .25, 0), damage(p, 3));
            Line line = new Line(p, t, 2); line.way = dir; Casts.start(line);
            sound(p, t.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 1, .6F);
        });
        return true;
    }

}

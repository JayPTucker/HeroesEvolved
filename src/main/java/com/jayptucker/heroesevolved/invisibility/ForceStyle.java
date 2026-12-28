package com.jayptucker.heroesevolved.invisibility;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.ComboStyle;
import com.jayptucker.heroesevolved.combat.FightingStyles.Dodge;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Force Palm: they're hitting you with something you can't see. A palm that stops short of you, and there's a pane on it; the
 * back of the other hand, right across, and three more go with it; both palms, and it's as wide as a door. Crouching, it's a pane
 * along the ground at the height of a shin. None of them shows until it hits. The dodge is the Shield Slide: off sideways, and the
 * pane stays where you were; back (from level 2) it's under your feet, and up you go. The counter is Sore Hand: their fist meets
 * something, and their next blow's half as hard. While nobody's found any of you, the first one lands half as hard again
 * ({@link InvisibilityService#damage}), and that's them told.
 */
public final class ForceStyle extends ComboStyle {
    public static final ForceStyle STYLE = new ForceStyle();
    public static final double JAB_REACH = 5, FAN_REACH = 4.5, FAN_HALF_ANGLE = 65, DOOR_REACH = 6.5, DOOR_WIDE = 2.4, SHIN_REACH = 5, SHIN_WIDE = 1.6, SHIN_ROUND = 2.7;
    /** How long a hand's sore, and how long they're flat on their face. */
    public static final int SORE = 100, FLAT = 16;

    private ForceStyle() { super(ModAbilities.INVISIBILITY_ID, "force.heroesevolved.too_tired"); }

    @Override
    protected void throwMove(ServerPlayer p, Fighter f, Move move, int level, boolean loaded) {
        switch (move) {
            case LEAD -> jab(p, level, loaded);
            case REAR -> { if (loaded) jab(p, level, true); else fan(p, level); }
            case FINISHER -> door(p, level);
            case LOW -> shin(p, level);
        }
    }

    /** One palm. After a slide it's got what they hit behind it. */
    private void jab(ServerPlayer p, int level, boolean loaded) {
        Vec3 aim = p.getLookAngle().normalize();
        LivingEntity t = StyleHits.aimed(p, JAB_REACH, .55);
        pose(p, ArmPose.FORCE_CROSS, 9);
        StyleHits.sound(p, SoundEvents.PLAYER_ATTACK_WEAK, .5F, .7F);
        if (t == null) return;
        smack(p, t, aim, loaded ? .9 : .5);
        StyleHits.hurt(p, t, (.75F + .12F * level) * (loaded ? 1.8F : 1));
        StyleHits.shove(t, aim.scale(loaded ? .9 : .45).add(0, .1, 0));
    }

    /** The back of the hand, right across: up to three of them, and one after another. */
    private void fan(ServerPlayer p, int level) {
        Vec3 forward = StyleHits.level(p), side = new Vec3(-forward.z, 0, forward.x), chest = StyleHits.chest(p);
        pose(p, ArmPose.FORCE_FAN, 12);
        StyleHits.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, .6F, .7F);
        int struck = 0;
        for (LivingEntity t : StyleHits.foes(p, chest, FAN_REACH + 1)) {
            if (!ahead(p, t, forward, FAN_REACH, FAN_HALF_ANGLE) || !StyleHits.exposed(p, chest, t.getBoundingBox().getCenter())) continue;
            smack(p, t, side, .6);
            StyleHits.hurt(p, t, .7F + .11F * level);
            StyleHits.shove(t, side.scale(.5).add(forward.scale(.3)).add(0, .1, 0));
            if (++struck >= 3) break;
        }
    }

    /** Both palms, and it's as wide as a door. */
    private void door(ServerPlayer p, int level) {
        Vec3 forward = StyleHits.level(p), side = new Vec3(-forward.z, 0, forward.x), chest = StyleHits.chest(p);
        pose(p, ArmPose.FORCE_DOOR, 14);
        StyleHits.sound(p, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), .7F, .6F);
        int struck = 0;
        for (LivingEntity t : StyleHits.foes(p, chest, DOOR_REACH + 1)) {
            Vec3 d = t.position().subtract(p.position());
            double on = d.dot(forward);
            if (on < -.3 || on > DOOR_REACH + t.getBbWidth() * .5 || Math.abs(d.dot(side)) > DOOR_WIDE + t.getBbWidth() * .5
                    || !StyleHits.exposed(p, chest, t.getBoundingBox().getCenter())) continue;
            if (struck == 0) ForceMoves.show(p, Piece.FORCE_SMACK, p.position().add(forward.scale(Math.max(1, on - .5))).add(0, 1.3, 0), p.position().add(forward.scale(on + 1)).add(0, 1.3, 0), 2.2, null);
            StyleHits.hurt(p, t, 1.3F + .2F * level);
            StyleHits.shove(t, forward.scale(1.4).add(0, .3, 0));
            if (++struck >= 8) break;
        }
        if (struck > 0) CameraShakePayload.sendAround(p.serverLevel(), chest, 10, .15F, 4);
    }

    /** Along the ground, at the height of a shin, and round behind them as it goes: over they all go. */
    private void shin(ServerPlayer p, int level) {
        Vec3 forward = StyleHits.level(p), side = new Vec3(-forward.z, 0, forward.x), feet = p.position();
        pose(p, ArmPose.FORCE_SHIN, 13);
        StyleHits.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, .5F, .5F);
        for (LivingEntity t : StyleHits.foes(p, feet, SHIN_REACH + 1)) {
            Vec3 d = t.position().subtract(feet);
            double on = d.dot(forward);
            boolean ahead = on >= 0 && on <= SHIN_REACH && Math.abs(d.dot(side)) <= SHIN_WIDE + t.getBbWidth() * .5;
            if (!ahead && d.horizontalDistance() > SHIN_ROUND || Math.abs(d.y) > 1.2) continue;
            Vec3 way = ahead || d.horizontalDistanceSqr() < .01 ? forward : d.multiply(1, 0, 1).normalize(), at = t.position().subtract(way.scale(t.getBbWidth() * .6)).add(0, .3, 0);
            ForceMoves.show(p, Piece.FORCE_SMACK, at, at.add(way), .5, null);
            StyleHits.hurt(p, t, .9F + .15F * level);
            StyleHits.shove(t, way.scale(-.3).add(0, .22, 0));
            Panes.flat(t, com.jayptucker.heroesevolved.newpower.Casts.boss(t) ? FLAT / 2 : FLAT);
        }
    }

    private static boolean ahead(ServerPlayer p, LivingEntity t, Vec3 forward, double reach, double half) {
        Vec3 d = t.position().subtract(p.position()).multiply(1, 0, 1);
        double far = d.length();
        return far <= reach + t.getBbWidth() * .5 && (far < .8 || d.scale(1 / far).dot(forward) >= Math.cos(Math.toRadians(half)));
    }
    /** What they walked into, for as long as it takes to see it. */
    private static void smack(ServerPlayer p, LivingEntity t, Vec3 way, double size) {
        Vec3 mid = t.getBoundingBox().getCenter().add(0, t.getBbHeight() * .2, 0), at = mid.subtract(way.scale(t.getBbWidth() * .6));
        ForceMoves.show(p, Piece.FORCE_SMACK, at, at.add(way), size, null);
        StyleHits.sound(p, SoundEvents.AMETHYST_BLOCK_HIT, .9F, 1.3F);
    }

    @Override
    protected void dodgeMove(ServerPlayer p, Fighter f, Dodge dodge, Vec3 direction, boolean special, int level) {
        Vec3 from = p.position();
        if (special) {
            // Under their own feet, and up and over.
            StyleMotion.dash(p, direction.scale(.55), 1.0, 1, 12, true, false);
            ForceMoves.show(p, Piece.FORCE_SMACK, from.add(0, .06, 0), from.add(0, 1, 0), 1.2, null);
            pose(p, ArmPose.FORCE_FLIP, 13);
            StyleHits.sound(p, SoundEvents.SLIME_JUMP, .8F, 1.4F);
            return;
        }
        StyleMotion.dash(p, direction.scale(1.1), .1, 4, 6, false, false);
        // It stays where they were, and nobody knows.
        Vec3 way = StyleHits.level(p);
        Panes.theirs(p, Pane.Kind.SLIDE).forEach(q -> Panes.end(q, com.jayptucker.heroesevolved.network.PanePayload.GONE));
        Panes.put(new Pane(p, Pane.Kind.SLIDE, from.add(way.scale(.6)).add(0, 1.15, 0), way, 1.6, 2.2, ForceMoves.most(p) * .5F, ForceGeometry.SLIDE_TICKS));
        pose(p, ArmPose.FORCE_SIDESTEP, 10);
        StyleHits.sound(p, SoundEvents.AMETHYST_BLOCK_STEP, .6F, 1.4F);
    }

    /** It wasn't you they hit. It's hurt them, and now it shows. */
    @Override
    protected void onCounter(ServerPlayer p, Fighter f, DamageSource source) {
        if (source.getDirectEntity() instanceof LivingEntity by) Sore.fist(p, by, SORE);
        pose(p, ArmPose.FORCE_SORE, 12);
        say(p, "force.heroesevolved.pressure");
    }
}

package com.jayptucker.heroesevolved.aurora;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.ComboStyle;
import com.jayptucker.heroesevolved.combat.FightingStyles.Dodge;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Soaring;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Lodestone: fists and kicks with Lodes for knuckles, and the field doing what jets do for a firebender. The lead hand
 * draws a foe onto the rear one, the finishing kick throws them off, the low one sweeps the field round the feet. The
 * dodge is a slide along the ground's own field, and the counter a point-blank Repulse with your Lodes coming home
 * through whoever swung.
 */
public final class LodestoneStyle extends ComboStyle {
    public static final LodestoneStyle STYLE = new LodestoneStyle();
    public static final double JAB = 3.6, KICK = 4;

    private LodestoneStyle() { super(NewPowers.AURORA, "aurora.heroesevolved.too_tired"); }

    @Override protected boolean canFight(ServerPlayer p) { return super.canFight(p) && Casts.running(p, LodeVolley.Grind.class) == null; }

    @Override
    protected void throwMove(ServerPlayer p, Fighter f, Move move, int level, boolean loaded) {
        switch (move) {
            case LEAD -> jab(p, f, level, false, loaded);
            case REAR -> jab(p, f, level, true, loaded);
            case FINISHER -> kick(p, level);
            case LOW -> sweep(p, level);
        }
    }

    /** Attract: the lead hand reaches a little past the fist and draws the foe onto the next strike. */
    private void jab(ServerPlayer p, Fighter f, int level, boolean rear, boolean loaded) {
        LivingEntity foe = loaded && f.marked() != null ? f.marked() : StyleHits.aimed(p, JAB, .8);
        Vec3 aim = StyleHits.level(p);
        pose(p, rear ? ArmPose.AURORA_CROSS : ArmPose.AURORA_JAB, 9);
        Vec3 end = foe != null ? Casts.centre(foe) : p.getEyePosition().add(p.getLookAngle().scale(2.4));
        AuroraService.show(p, Piece.AURORA_FIST, StyleHits.hand(p, 1, rear), end, loaded ? 1.7 : 1, p, rear ? 1 : 0);
        StyleHits.sound(p, SoundEvents.PLAYER_ATTACK_STRONG, .7F, rear ? 1 : 1.3F);
        if (foe == null || foe.distanceToSqr(p) > (loaded ? 49 : 25)) return;
        StyleHits.hurt(p, foe, (.7F + .1F * level) * (loaded ? 2 : 1));
        if (loaded) { Casts.hurl(p, foe, aim.scale(1.3).add(0, .35, 0), 2); Pull.strip(p, foe); }
        else Casts.move(foe, rear ? aim.scale(.18).add(0, .06, 0) : p.position().add(aim.scale(1.5)).subtract(foe.position()).scale(.22).add(0, .05, 0));
        AuroraService.impact(p, end, aim, loaded ? 1.2 : .6);
        StyleHits.sound(p, end, SoundEvents.CHAIN_HIT, .7F, 1.4F);
    }

    /** Repel: a turning kick that throws them; harder into iron ({@link Casts#hurl} makes the wall the blow). */
    private void kick(ServerPlayer p, int level) {
        LivingEntity foe = StyleHits.aimed(p, KICK, 1);
        Vec3 aim = StyleHits.level(p);
        pose(p, ArmPose.AURORA_KICK, 14);
        Vec3 end = foe != null ? Casts.centre(foe) : p.position().add(aim.scale(2)).add(0, 1, 0);
        AuroraService.show(p, Piece.AURORA_KICK, p.position().add(0, .9, 0), end, 1, p);
        StyleHits.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, .9F, .8F);
        if (foe == null) return;
        StyleHits.hurt(p, foe, 1.1F + .2F * level);
        Casts.hurl(p, foe, aim.scale(.85 + .4 * Iron.grip(foe)).add(0, .34, 0), 1.5 + .2 * level);
        AuroraService.impact(p, end, aim, 1);
        StyleHits.sound(p, end, SoundEvents.SHIELD_BLOCK, .9F, .6F);
    }

    /** Low: a sweep that takes the feet from everyone round. */
    private void sweep(ServerPlayer p, int level) {
        pose(p, ArmPose.AURORA_SWEEP, 13);
        AuroraService.show(p, Piece.AURORA_REPULSE, p.position().add(0, .05, 0), p.position().add(0, 1, 0), 3.6, null, 2);
        for (LivingEntity foe : StyleHits.foes(p, p.position().add(0, .6, 0), 3.8)) {
            StyleHits.hurt(p, foe, .8F + .15F * level);
            Vec3 out = foe.position().subtract(p.position()).multiply(1, 0, 1).normalize();
            Casts.move(foe, StyleHits.right(out).scale(.35).add(0, .3, 0));
        }
        StyleHits.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, .9F, .6F);
    }

    @Override
    protected void dodgeMove(ServerPlayer p, Fighter f, Dodge dodge, Vec3 direction, boolean special, int level) {
        Press.dodge(p, null);
        Vec3 from = p.position();
        if (special) {
            // Off the ground's field, up and back, and down again soft.
            StyleMotion.dash(p, direction.scale(.75), .5, 1, 11, true, false);
            pose(p, ArmPose.AURORA_BACKFLIP, 13);
            AuroraService.show(p, Piece.AURORA_LEAP, from, from.add(0, 1, 0), 1.1, null);
        } else {
            StyleMotion.dash(p, direction.scale(dodge == Dodge.FORWARD ? 1.3 : 1.2), .02, 5, 7, false, Soaring.ride(p) != null);
            pose(p, dodge == Dodge.LEFT ? ArmPose.AURORA_SLIDE_LEFT : dodge == Dodge.RIGHT ? ArmPose.AURORA_SLIDE_RIGHT : ArmPose.AURORA_SLIDE, 12);
            AuroraService.show(p, Piece.AURORA_TRAIL, from.add(direction.scale(4)), from, 1, null);
        }
        StyleHits.sound(p, SoundEvents.TRIDENT_RIPTIDE_1.value(), .35F, 1.9F);
    }

    /** The counter: the field lets go at arm's length, and the Lodes come home through them. */
    @Override
    protected void onCounter(ServerPlayer p, Fighter f, DamageSource source) {
        LivingEntity foe = f.marked();
        Press.dodge(p, foe);
        pose(p, ArmPose.AURORA_RING, 12);
        Vec3 at = p.position().add(0, .1, 0);
        AuroraService.show(p, Piece.AURORA_REPULSE, at, at.add(0, 1, 0), 3.4, null, 0);
        if (foe != null && foe.distanceToSqr(p) < 36) {
            StyleHits.hurt(p, foe, 1);
            Vec3 out = foe.position().subtract(p.position()).multiply(1, 0, 1).normalize();
            Casts.hurl(p, foe, out.scale(1).add(0, .3, 0), 2);
            Lodes.LODES.pulled(p, Casts.centre(foe), 2);
        }
        StyleHits.sound(p, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), .8F, .8F);
        say(p, "aurora.heroesevolved.counter");
    }

    /** Pull after a dodge drops a foe onto your next strike, which lands as the counter does. */
    void load(ServerPlayer p, LivingEntity foe) {
        Fighter f = fighter(p);
        f.loadedUntil = now(p) + LOADED_TICKS;
        f.mark = foe.getUUID();
    }
}

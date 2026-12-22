package com.jayptucker.heroesevolved.overgrowth;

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
 * Willow: it bends, and comes back. The feet stay where they were put and everything above them whips. Two strikes with a
 * green cane out of the sleeve and a root heaved out of the ground under the third; the dodge goes over like a branch,
 * flat to the ground, and springs upright, with a burr growing where the hand brushed the earth; and the counter comes
 * out of the bend that is still in the back.
 */
public final class WillowStyle extends ComboStyle {
    public static final WillowStyle STYLE = new WillowStyle();
    /** A cane is longer than an arm. */
    public static final double CANE = 4.4, HEAVE = 4.6;

    private WillowStyle() { super(NewPowers.OVERGROWTH, "overgrowth.heroesevolved.too_tired"); }

    @Override protected boolean canFight(ServerPlayer p) { return super.canFight(p) && !Wild.wooden(p); }

    @Override
    protected void throwMove(ServerPlayer p, Fighter f, Move move, int level, boolean loaded) {
        switch (move) {
            case LEAD -> whip(p, f, level, false, loaded);
            case REAR -> whip(p, f, level, true, loaded);
            case FINISHER -> heave(p, level);
            case LOW -> brush(p, level);
        }
    }

    /** A cane out of the sleeve, backhand; then back again the other way, lower. Everyone it goes through is cut. */
    private void whip(ServerPlayer p, Fighter f, int level, boolean back, boolean loaded) {
        LivingEntity foe = loaded && f.marked() != null ? f.marked() : StyleHits.aimed(p, CANE, 1);
        Vec3 aim = StyleHits.level(p), right = StyleHits.right(aim);
        pose(p, loaded ? ArmPose.OG_SNAP_BACK : back ? ArmPose.OG_WHIP_BACK : ArmPose.OG_WHIP, loaded ? 14 : 10);
        Vec3 end = foe != null ? Casts.centre(foe) : p.getEyePosition().add(p.getLookAngle().scale(3)).add(0, -.3, 0);
        OvergrowthService.show(p, Piece.OG_CANE, StyleHits.hand(p, 1, true), end, loaded ? 1.5 : 1, p, (back ? 1 : 0) | (loaded ? 2 : 0));
        StyleHits.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, .7F, back ? 1.2F : 1.5F);
        for (LivingEntity t : StyleHits.foes(p, p.position().add(0, 1, 0).add(aim.scale(2)), loaded ? 3.4 : 2.7)) {
            Vec3 to = t.position().subtract(p.position()).multiply(1, 0, 1);
            if (t != foe && (to.lengthSqr() < 1e-4 || to.normalize().dot(aim) < .45)) continue;
            StyleHits.hurt(p, t, (.75F + .1F * level) * (t == foe ? 1 : .6F) * (loaded ? 2 : 1));
            if (loaded) Casts.hurl(p, t, aim.scale(1.25).add(0, .38, 0), 2);
            else Casts.move(t, right.scale(back ? -.16 : .16).add(aim.scale(-.05)).add(0, .06, 0));
            OvergrowthService.answer(p, t, p.getEyePosition(), loaded ? 1.2 : .55);
        }
    }

    /** Both hands sweep down and up, and a root heaves out of the ground under them: they leave their feet, with a burr on. */
    private void heave(ServerPlayer p, int level) {
        LivingEntity foe = StyleHits.aimed(p, HEAVE, 1.1);
        Vec3 aim = StyleHits.level(p);
        pose(p, ArmPose.OG_HEAVE, 15);
        Vec3 at = OvergrowthService.ground(p, foe != null ? foe.position().add(0, .3, 0) : p.position().add(aim.scale(2.4)).add(0, .3, 0));
        OvergrowthService.show(p, Piece.OG_HEAVE, at, at.add(aim), 1, null, 0);
        StyleHits.sound(p, at, SoundEvents.ROOTED_DIRT_BREAK, 1.2F, .7F);
        OvergrowthService.later(p, 3, () -> {
            for (LivingEntity t : StyleHits.foes(p, at.add(0, .8, 0), 1.7)) {
                StyleHits.hurt(p, t, 1.2F + .2F * level);
                Casts.hurl(p, t, aim.scale(.45).add(0, .72, 0), 1.5 + .2 * level);
                OvergrowthService.answer(p, t, at, 1);
                if (Burr.on(p, t) == null) { Burr burr = new Burr(p, t, Burr.somewhere(p, t)); burr.counts = false; Garden.plant(burr); }
            }
        });
    }

    /** Low: a crouching turn, the cane along the grass, and everyone round loses their feet. */
    private void brush(ServerPlayer p, int level) {
        pose(p, ArmPose.OG_SWEEP, 13);
        Vec3 at = p.position().add(0, .15, 0);
        OvergrowthService.show(p, Piece.OG_CANE, at, at.add(StyleHits.level(p)), 3.6, p, 4);
        for (LivingEntity t : StyleHits.foes(p, p.position().add(0, .6, 0), 3.8)) {
            StyleHits.hurt(p, t, .8F + .15F * level);
            Casts.move(t, StyleHits.right(t.position().subtract(p.position()).multiply(1, 0, 1).normalize()).scale(.32).add(0, .32, 0));
        }
        StyleHits.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, .9F, .7F);
        StyleHits.sound(p, SoundEvents.GRASS_BREAK, 1, .8F);
    }

    /** Sway: over like a branch, flat, and upright again further on. The hand brushed the ground: a burr is growing there now. */
    @Override
    protected void dodgeMove(ServerPlayer p, Fighter f, Dodge dodge, Vec3 direction, boolean special, int level) {
        Press.dodge(p, null);
        Vec3 from = OvergrowthService.ground(p, p.position().add(0, .3, 0));
        if (special) {
            // Bent right back, and thrown up out of it.
            StyleMotion.dash(p, direction.scale(.72), .52, 1, 11, true, false);
            pose(p, ArmPose.OG_BACKBEND, 14);
        } else {
            StyleMotion.dash(p, direction.scale(dodge == Dodge.FORWARD ? 1.25 : 1.15), .02, 5, 8, false, Soaring.ride(p) != null);
            pose(p, switch (dodge) { case LEFT -> ArmPose.OG_SWAY_LEFT; case RIGHT -> ArmPose.OG_SWAY_RIGHT; default -> ArmPose.OG_SWAY; }, 13);
        }
        OvergrowthService.show(p, Piece.OG_SPROUT, from, from.add(0, 1, 0), .8, null);
        if (Math.abs(from.y - p.getY()) < 1.5) {
            Burr burr = new Burr(p, from, new Vec3(0, 1, 0));
            burr.counts = false;
            // One at a time where a dodge has been: the last one's burr goes.
            for (Plant g : Garden.of(p)) if (g instanceof Burr b && b.brushed && b.on == null) b.wither(0);
            burr.brushed = true;
            Garden.plant(burr);
        }
        StyleHits.sound(p, SoundEvents.AZALEA_LEAVES_HIT, .9F, 1.3F);
    }

    @Override
    protected void onCounter(ServerPlayer p, Fighter f, DamageSource source) {
        Press.dodge(p, f.marked());
        OvergrowthService.show(p, Piece.OG_SPROUT, p.position(), p.position().add(0, 1, 0), 1.2, null);
        StyleHits.sound(p, SoundEvents.TRIDENT_RIPTIDE_1.value(), .4F, 1.9F);
        say(p, "overgrowth.heroesevolved.counter");
    }
}

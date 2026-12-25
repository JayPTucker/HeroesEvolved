package com.jayptucker.heroesevolved.mirage;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.ComboStyle;
import com.jayptucker.heroesevolved.combat.FightingStyles.Dodge;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.speed.SpeedService;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/**
 * Misdirection: every blow comes with something that isn't there. A left that is false and a right that isn't; a point over
 * their shoulder, and they look, and you hit them; then both hands down together round nothing at all, as if they held a
 * great hammer, and for that one blow they do. The dodge is Just Out of Reach: there were three more blocks of ground
 * between you than they thought. The counter is Just in Reach: there weren't.
 */
public final class MisdirectionStyle extends ComboStyle {
    public static final MisdirectionStyle STYLE = new MisdirectionStyle();
    public static final double REACH = 3.4;

    private MisdirectionStyle() { super(NewPowers.MIRAGE, "mirage.heroesevolved.too_tired"); }

    /** Only Light: there are no hands to fight with. */
    @Override protected boolean canFight(ServerPlayer p) { return super.canFight(p) && !Shimmers.SHIMMERS.spent(p) && !MirageService.flagged(p, MirageService.PAINTED); }

    @Override
    protected void throwMove(ServerPlayer p, Fighter f, Move move, int level, boolean loaded) {
        pose(p, switch (move) { case LEAD -> ArmPose.MIRAGE_JAB; case REAR -> ArmPose.MIRAGE_LOOK; case FINISHER -> ArmPose.MIRAGE_HAMMER; case LOW -> ArmPose.MIRAGE_LOW; }, move == Move.FINISHER ? 17 : move == Move.REAR ? 12 : 10);
        LivingEntity foe = StyleHits.aimed(p, REACH + 1, .9);
        Vec3 look = StyleHits.level(p), right = StyleHits.right(look);
        double strength = (loaded ? 2 : 1) * (Shimmers.SHIMMERS.surging(p) ? 1.35 : 1);
        MirageService.show(p, Piece.MIR_FEINT, StyleHits.hand(p, 1, move != Move.LEAD), foe == null ? p.getEyePosition().add(look.scale(2.4)) : Casts.centre(foe), 1, foe == null ? p : foe, move.ordinal());
        StyleHits.sound(p, SoundEvents.PLAYER_ATTACK_WEAK, .6F, move == Move.LEAD ? 1.4F : 1);
        switch (move) {
            // The left was never there; the right comes from the other side of them.
            case LEAD -> { if (foe != null) hit(p, foe, (.75 + .12 * level) * strength, foe.position().add(right.scale(2)).add(look.scale(.4))); }
            // They look where you point, and the blow comes from where they aren't looking.
            case REAR -> { if (foe != null) { glance(p, foe); hit(p, foe, (.8 + .13 * level) * strength, behind(foe)); Casts.move(foe, look.scale(.08)); } }
            case FINISHER -> {
                Vec3 at = foe != null ? foe.position() : MirageService.ground(p.level(), p.position().add(look.scale(2.4)), 1, 3, p.getY());
                MirageService.show(p, Piece.MIR_HAMMER, p.position().add(0, 2.4, 0), at, 1, p);
                MirageService.later(p, 6, () -> {
                    for (LivingEntity t : StyleHits.foes(p, at, 1.9)) { hit(p, t, (1.4 + .22 * level) * strength, t.position().add(0, 3, 0)); Casts.move(t, t.position().subtract(p.position()).multiply(1, 0, 1).normalize().scale(.3).add(0, .24, 0)); }
                    StyleHits.sound(p, at, SoundEvents.MACE_SMASH_GROUND, .9F, .9F);
                    MirageService.shake(p, at, 9, .25F, 5);
                });
            }
            // Out from under them: a foot where there was only a pool of sky.
            case LOW -> { for (LivingEntity t : StyleHits.foes(p, p.position().add(look.scale(1.4)), 2.6)) { hit(p, t, (.9 + .15 * level) * strength, behind(t)); Casts.move(t, look.scale(.12).add(0, .36, 0)); } }
        }
    }
    /** From behind them: round a shield, and half their armour. */
    private static Vec3 behind(LivingEntity t) { return t.position().subtract(Vec3.directionFromRotation(0, t.getYHeadRot()).scale(2)); }
    /** Their eyes go where you point. Nothing is ever done to a player's. */
    private static void glance(ServerPlayer p, LivingEntity t) {
        if (!(t instanceof Mob mob) || Casts.boss(t)) return;
        Vec3 over = t.getEyePosition().add(t.getEyePosition().subtract(p.getEyePosition()).multiply(1, 0, 1).normalize().scale(4)).add(StyleHits.right(StyleHits.level(p)).scale(3));
        mob.getLookControl().setLookAt(over.x, over.y, over.z, 60, 60);
    }

    /** Dealt whole: a style's strike isn't grown by Level the way a move is. Half of it finds its way round armour, since they weren't guarding there. */
    private static void hit(ServerPlayer p, LivingEntity t, double damage, Vec3 from) {
        if (!Casts.foe(p, t)) return;
        double through = Math.min(.35, t.getArmorValue() * .012);
        MirageNodes.strike(p, t, damage * (1 + through), from);
        MirageService.show(p, Piece.MIR_LANDS, Casts.centre(t), Casts.centre(t).add(t.position().subtract(from).multiply(1, 0, 1)), .55, t);
    }

    /** The ground between you slides open: three more blocks of it than they thought. */
    @Override
    protected void dodgeMove(ServerPlayer p, Fighter f, Dodge dodge, Vec3 direction, boolean special, int level) {
        Vec3 from = p.position(), to = SpeedService.swept(p, direction.normalize().scale(special ? 4.6 : 3.6), at -> true, true);
        pose(p, ArmPose.MIRAGE_DODGE, 12);
        MirageService.show(p, Piece.MIR_OPENS, from, to, 1, p);
        StyleHits.blink(p, to);
        StyleHits.sound(p, SoundEvents.BREEZE_SLIDE, .7F, 1.5F);
        Press.dodge(p, null);
    }

    /** The ground shuts again, and your fist arrives with it. */
    @Override
    protected void onCounter(ServerPlayer p, Fighter f, DamageSource source) {
        LivingEntity foe = f.marked();
        Press.dodge(p, foe);
        pose(p, ArmPose.MIRAGE_COUNTER, 13);
        if (foe != null && foe.distanceTo(p) < 12) {
            Vec3 from = p.position(), way = foe.position().subtract(from).multiply(1, 0, 1);
            double gap = way.length() - 1.5 - foe.getBbWidth() * .5;
            Vec3 to = gap > .3 ? SpeedService.swept(p, way.normalize().scale(gap), at -> true, true) : from;
            MirageService.show(p, Piece.MIR_SHUTS, from, foe.position(), 1, p);
            if (gap > .3) StyleHits.blink(p, to);
            hit(p, foe, .95 + .05 * MirageService.level(p), p.position());
            Casts.move(foe, way.normalize().scale(.35).add(0, .2, 0));
            Captives.hold(p, foe, Captives.How.ROOTED, 12);
        }
        say(p, "mirage.heroesevolved.counter");
    }
}

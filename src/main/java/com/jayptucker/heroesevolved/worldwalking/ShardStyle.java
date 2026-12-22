package com.jayptucker.heroesevolved.worldwalking;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.ComboStyle;
import com.jayptucker.heroesevolved.combat.FightingStyles.Dodge;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.speed.SpeedService;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Shard style: a swordsman's footwork with the shards as the sword. Up from the hip, down from the shoulder, then across,
 * and the third leaves a seam; low, a sweep that takes the feet. The dodge is stepping aside: the body comes apart, the
 * blow goes between the pieces, and the ones left behind cut whoever threw it on their way back.
 */
public final class ShardStyle extends ComboStyle {
    public static final ShardStyle STYLE = new ShardStyle();
    public static final double REACH = 3.4;

    private ShardStyle() { super(NewPowers.WORLDWALKING, "worldwalking.heroesevolved.too_tired"); }

    @Override protected boolean canFight(ServerPlayer p) { return super.canFight(p) && !Shards.SHARDS.spent(p) && !Walk.walking(p) && !WholeSword.busy(p); }

    /** The sword holds the shards: nobody comes apart with it in their hands. */
    @Override public boolean dodge(ServerPlayer p, Dodge dodge) { return !WholeSword.drawn(p) && super.dodge(p, dodge); }

    @Override
    protected void throwMove(ServerPlayer p, Fighter f, Move move, int level, boolean loaded) {
        boolean whole = WholeSword.drawn(p);
        // The whole sword: the same cuts, half as far again and a third as hard again.
        // Without it the blade is only the shards that are home: fewer of them reach less far and cut less deep.
        double edge = whole ? 1 : Shards.SHARDS.edge(p), reach = REACH * (whole ? 1.45 : edge);
        WorldwalkingService.draw(p);
        OldLand.use(p);
        int cut = switch (move) { case LEAD -> 0; case REAR -> 1; default -> 2; };
        if (move == Move.LOW) { low(p, level); return; }
        double damage = (move == Move.FINISHER ? 1.3 + .2 * level : .75 + .12 * level) * (loaded ? 2 : 1) * (whole ? 1.35 : edge);
        pose(p, DrawingCut.cut(cut), move == Move.FINISHER ? 14 : 10);
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        WorldwalkingService.show(p, Piece.WW_CUT, eye, eye.add(look), reach, p, cut);
        for (LivingEntity t : StyleHits.foes(p, eye.add(look.scale(reach * .5)), reach * .7)) {
            Vec3 to = Casts.centre(t).subtract(eye);
            if (to.length() > 1.3 && to.normalize().dot(look) < .45 || !StyleHits.exposed(p, eye, Casts.centre(t))) continue;
            // Dealt whole: a style's strike isn't grown by Level the way a move is.
            StyleHits.hurt(p, t, (float) (damage * Heartbeat.edge(p)));
            WorldwalkingService.answer(p, Casts.centre(t).subtract(look.scale(t.getBbWidth() * .5)), look.scale(-1), .55);
            if (move == Move.FINISHER || loaded) Casts.move(t, StyleHits.level(p).scale(.5).add(0, .18, 0));
        }
        WorldwalkingNodes.split(p, eye.add(look.scale(1.5)), 2.4);
        StyleHits.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, .7F, 1.3F + .15F * cut);
        if (move == Move.FINISHER && whole) Casts.start(WorldwalkingService.later(p, 3, () ->
                Seams.whole(p, DrawingCut.before(p, 2.1), WorldwalkingGeometry.slant(p.getLookAngle(), WorldwalkingService.slanted(p, WorldwalkingService.SLANTS[2])), 2.8, WorldwalkingGeometry.WIDEST, WorldwalkingGeometry.SEAM_TICKS)));
        else if (move == Move.FINISHER) Casts.start(WorldwalkingService.later(p, 3, () ->
                DrawingCut.leave(p, DrawingCut.before(p, WorldwalkingGeometry.CUT_STANDS), WorldwalkingGeometry.slant(p.getLookAngle(), WorldwalkingService.slanted(p, WorldwalkingService.SLANTS[2])), WorldwalkingGeometry.CUT_LENGTH)));
    }

    /** Low: a sweep under their guard that takes their feet. */
    private void low(ServerPlayer p, int level) {
        pose(p, ArmPose.WW_CUT_LOW, 14);
        Vec3 aim = StyleHits.level(p), at = p.position().add(0, .5, 0);
        WorldwalkingService.show(p, Piece.WW_CUT, at, at.add(aim), REACH, p, 2);
        for (LivingEntity t : StyleHits.foes(p, at.add(aim.scale(1.3)), 2.5)) {
            StyleHits.hurt(p, t, .9F + .15F * level);
            Casts.move(t, aim.scale(.25).add(0, .42, 0));
            WorldwalkingService.answer(p, t.position().add(0, .4, 0), aim.scale(-1), .5);
        }
        StyleHits.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, .8F, 1.1F);
    }

    @Override
    protected void dodgeMove(ServerPlayer p, Fighter f, Dodge dodge, Vec3 direction, boolean special, int level) {
        Vec3 from = p.position(), to = SpeedService.swept(p, direction.normalize().scale(special ? 5.5 : 4.5), at -> true, true);
        pose(p, ArmPose.WW_STEP, 11);
        WorldwalkingService.flag(p, WorldwalkingService.PIECES, true);
        Casts.start(WorldwalkingService.later(p, 5, () -> WorldwalkingService.flag(p, WorldwalkingService.PIECES, false)));
        WorldwalkingService.show(p, Piece.WW_SCATTER, from, to, 1, p, 5);
        StyleHits.blink(p, to);
        StyleMotion.push(p, direction.normalize().scale(.2).add(0, p.onGround() ? 0 : .1, 0));
        WorldwalkingNodes.slip(p);
        WorldwalkingNodes.splinters(p, from, to);
        StyleHits.sound(p, SoundEvents.GLASS_BREAK, .5F, 1.8F);
        StyleHits.sound(p, SoundEvents.AMETHYST_CLUSTER_PLACE, .8F, 1.5F);
        Press.dodge(p, null);
    }

    /** The blow went between the pieces: they cut whoever threw it. */
    @Override
    protected void onCounter(ServerPlayer p, Fighter f, DamageSource source) {
        LivingEntity foe = f.marked();
        Press.dodge(p, foe);
        WorldwalkingService.draw(p);
        pose(p, ArmPose.WW_COUNTER, 12);
        if (foe != null) StepAside.pieces(p, foe, .9);
        say(p, "worldwalking.heroesevolved.counter");
    }
}

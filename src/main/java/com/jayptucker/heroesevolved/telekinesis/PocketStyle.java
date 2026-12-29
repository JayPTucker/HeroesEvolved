package com.jayptucker.heroesevolved.telekinesis;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.ComboStyle;
import com.jayptucker.heroesevolved.combat.FightingStyles.Dodge;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.telekinesis.KineticGeometry.*;

/**
 * Hands in Pockets: they keep their own hands put away the whole time. A slap, from the left. Another, from the right, before it has
 * finished turning round. One finger, cocked against a thumb, and it's on its back. Low, one goes along the ground and has its feet away.
 * The dodge is Scruff of the Neck: their own far hand picks them up by the collar and puts them down a step to the side. A blow it beats
 * is Arm's Length: a palm on its forehead, and it swings, and it swings, and it can't reach. Then the flick.
 *
 * <p>If both hands are full, whatever's in one of them does the slapping.</p>
 */
public final class PocketStyle extends ComboStyle {
    public static final PocketStyle STYLE = new PocketStyle();
    static final double FLICK_REACH = 4.5, FEET = 5.5, STEP = 1.5, BACK = 2.1;

    private PocketStyle() { super(ModAbilities.TELEKINESIS_ID, "telekinesis.heroesevolved.too_tired"); }

    @Override protected void throwMove(ServerPlayer p, Fighter f, Move move, int level, boolean loaded) {
        switch (move) {
            case LEAD -> slap(p, level, 1);
            case REAR -> slap(p, level, -1);
            case FINISHER -> flick(p, level, StyleHits.aimed(p, FLICK_REACH, .8));
            case LOW -> feet(p, level);
        }
    }
    private static boolean near(ServerPlayer p, LivingEntity t, double reach) { return t != null && t.isAlive() && t.level() == p.level() && t.distanceToSqr(p) < reach * reach; }
    /** A free one, or else one with something in it, going there. Whatever it's got adds a little. */
    private static float hand(ServerPlayer p, Vec3 to, int ticks) {
        FarHand h = FarHands.free(p);
        if (h != null) { h.busy(FarHand.Doing.AWAY, null, null, ticks); return 0; }
        for (FarHand o : FarHands.holding(p)) if (o.body == null && o.now() >= o.freeAt) { o.does(FarHand.Doing.GOES, to, null, 4); return Math.min(2, Uses.hits(o.stack) * .2F); }
        return 0;
    }

    /** From the left (1) or the right (-1). It goes round with it. */
    private void slap(ServerPlayer p, int level, int from) {
        LivingEntity t = StyleHits.aimed(p, SLAP_REACH, .7);
        Vec3 way = StyleHits.level(p), across = StyleHits.right(way).scale(from), at = t == null ? p.getEyePosition().add(way.scale(2.2)) : t.getEyePosition();
        float more = hand(p, at, 8);
        pose(p, from > 0 ? ArmPose.FAR_SLAP : ArmPose.FAR_SLAP_TWO, 10);
        KineticMoves.show(p, Piece.KINETIC_SLAP, at, at.add(across), .8, t);
        StyleHits.sound(p, SoundEvents.PLAYER_ATTACK_WEAK, .5F, 1.5F);
        KineticMoves.after(p, SLAP_HIT, () -> {
            if (!near(p, t, SLAP_REACH + 2)) return;
            StyleHits.hurt(p, t, .7F + .12F * level + more);
            StyleHits.shove(t, across.scale(.3).add(0, .06, 0));
            if (t.isAlive() && !(t instanceof ServerPlayer) && !Casts.boss(t)) { t.setYRot(t.getYRot() + 70 * from); t.setYHeadRot(t.getYRot()); }
            StyleHits.sound(p, t.position(), SoundEvents.PLAYER_ATTACK_SWEEP, .7F, 1.7F);
            StyleHits.sound(p, t.position(), SoundEvents.FROG_STEP, 1, 1.4F);
        });
    }
    /** On the forehead. */
    private void flick(ServerPlayer p, int level, LivingEntity t) {
        Vec3 way = StyleHits.level(p), at = t == null ? p.getEyePosition().add(way.scale(2.2)) : t.getEyePosition();
        float more = hand(p, at, 10);
        pose(p, ArmPose.FAR_FLICK, 14);
        KineticMoves.show(p, Piece.KINETIC_FOREHEAD, at, at.subtract(way), 1, t);
        KineticMoves.after(p, FLICK_COCK, () -> {
            if (!near(p, t, FLICK_REACH + 2)) return;
            StyleHits.hurt(p, t, 1.3F + .2F * level + more);
            if (t.isAlive()) { StyleHits.shove(t, way.scale(.85).add(0, .28, 0)); Captives.hold(p, t, Captives.How.ROOTED, Casts.boss(t) ? 4 : 16); }
            Flung.impact(p.serverLevel(), at, way.reverse(), .9);
            StyleHits.sound(p, t.position(), SoundEvents.PLAYER_ATTACK_CRIT, 1, 1.3F);
        });
    }
    /** Along the ground, and there go its feet. */
    private void feet(ServerPlayer p, int level) {
        Vec3 way = StyleHits.level(p), from = p.position();
        hand(p, from.add(way.scale(3)).add(0, .2, 0), 10);
        pose(p, ArmPose.FAR_FEET, 14);
        KineticMoves.show(p, Piece.KINETIC_FEET, from, from.add(way.scale(FEET)), 1, null);
        StyleHits.sound(p, SoundEvents.BREEZE_SLIDE, .6F, 1.5F);
        KineticMoves.after(p, FEET_HIT, () -> {
            int n = 0;
            for (LivingEntity t : StyleHits.foes(p, from.add(way.scale(FEET * .5)).add(0, .4, 0), FEET * .5 + .8)) {
                Vec3 to = t.position().subtract(from);
                if (to.dot(way) < 0 || Math.abs(to.dot(StyleHits.right(way))) > 1.2 + t.getBbWidth() * .5 || Math.abs(to.y) > 1.5 || n++ >= 3) continue;
                StyleHits.hurt(p, t, 1.1F + .2F * level);
                if (t.isAlive()) { StyleHits.shove(t, way.scale(-.25).add(0, .34, 0)); Captives.hold(p, t, Captives.How.ROOTED, Casts.boss(t) ? 4 : 18); }
                StyleHits.sound(p, t.position(), SoundEvents.PLAYER_SMALL_FALL, 1, .8F);
            }
        });
    }

    /** By the collar, and a step to the side. */
    @Override protected void dodgeMove(ServerPlayer p, Fighter f, Dodge dodge, Vec3 direction, boolean special, int level) {
        double far = dodge == Dodge.BACK ? special ? BACK * 1.4 : BACK : STEP;
        StyleMotion.skid(p, direction.scale(far / StyleMotion.skidReach(SCRUFF_TICKS)), SCRUFF_TICKS);
        KineticMoves.show(p, Piece.KINETIC_SCRUFF, p.position(), p.position().add(direction), 1, p);
        pose(p, ArmPose.FAR_SCRUFF, 14);
        StyleHits.sound(p, SoundEvents.ARMOR_EQUIP_LEATHER.value(), .9F, 1.2F);
    }
    /** It can't reach. */
    @Override protected void onCounter(ServerPlayer p, Fighter f, DamageSource source) {
        f.loadedUntil = -1000; f.mark = null;
        if (!(source.getEntity() instanceof LivingEntity t) || t == p || t.distanceToSqr(p) > 6 * 6) return;
        int held = Casts.boss(t) ? ARMS_LENGTH / 2 : ARMS_LENGTH;
        f.readyAt = now(p) + held + 6;
        pose(p, ArmPose.FAR_ARMS_LENGTH, held);
        Captives.hold(p, t, Captives.How.ROOTED, held);
        KineticMoves.show(p, Piece.KINETIC_ARMS_LENGTH, t.getEyePosition(), p.getEyePosition(), held / 20.0, t);
        StyleHits.sound(p, t.position(), SoundEvents.WOOL_HIT, 1, .8F);
        int level = Math.max(1, com.jayptucker.heroesevolved.progression.PlayerProgressionService.getLevel(p));
        for (int i = 6; i < held; i += 7) KineticMoves.after(p, i, () -> StyleHits.sound(p, t.position(), SoundEvents.PLAYER_ATTACK_NODAMAGE, .7F, 1.2F));
        KineticMoves.after(p, held - FLICK_COCK, () -> { if (near(p, t, 7)) flick(p, level, t); });
    }
}

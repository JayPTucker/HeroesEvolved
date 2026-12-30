package com.jayptucker.heroesevolved.telepathy;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.ComboStyle;
import com.jayptucker.heroesevolved.combat.FightingStyles.Dodge;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/**
 * Two Fingers: there isn't a punch in it. Every blow's a small one in exactly the right place, and each one tells them something. The
 * tap, on the forehead, and it's been read. The palm, flat on the chest, and it has lost its place. The wrist: its own hand, turned
 * round, and it hits itself. Low, a word in its ear, and it looks behind it. The dodge is Already Moved, a few inches; a blow it beats is
 * What Was I Doing, and they're holding what it was thinking.
 */
public final class TelepathyStyle extends ComboStyle {
    public static final TelepathyStyle STYLE = new TelepathyStyle();
    public static final double REACH = 3.4, EAR = 4;
    /** How long it has lost its place for, how long it's looking behind it, how long it has stopped halfway. */
    public static final int LOST = 14, LOOKS = 24, STOPPED = 20;
    /** A lean: hardly anything, and it's enough. */
    public static final double LEANS = .55, BACK = .95;
    public static final int LEAN_TICKS = 5;

    private TelepathyStyle() { super(ModAbilities.TELEPATHY_ID, "telepathy.heroesevolved.too_tired"); }

    @Override protected void throwMove(ServerPlayer p, Fighter f, Move move, int level, boolean loaded) {
        switch (move) {
            case LEAD -> tap(p, level, loaded);
            case REAR -> palm(p, level, loaded);
            case FINISHER -> wrist(p, level, loaded);
            case LOW -> word(p, level);
        }
    }
    private static void blow(ServerPlayer p, LivingEntity t, float damage, boolean loaded) { StyleHits.hurt(p, t, damage * (loaded ? 2 : 1)); }

    /** Two fingers on the forehead, and they've read it. */
    private void tap(ServerPlayer p, int level, boolean loaded) {
        LivingEntity t = StyleHits.aimed(p, REACH, .6);
        pose(p, ArmPose.MIND_TAP, 10);
        StyleHits.sound(p, SoundEvents.PLAYER_ATTACK_NODAMAGE, .5F, 1.6F);
        if (t == null) return;
        blow(p, t, .8F + .13F * level, loaded);
        if (TelepathySkills.mind(t)) Looks.seen(p, t, Reads.READ);
        TelepathyMoves.show(p, Piece.MIND_TAP, StyleHits.chest(p).add(0, .3, 0), t.getEyePosition(), 1, t);
        StyleHits.sound(p, t.getEyePosition(), SoundEvents.AMETHYST_BLOCK_HIT, 1, 1.5F);
    }
    /** Flat on the chest: what was it doing? */
    private void palm(ServerPlayer p, int level, boolean loaded) {
        LivingEntity t = StyleHits.aimed(p, REACH, .7);
        pose(p, ArmPose.MIND_PALM, 11);
        StyleHits.sound(p, SoundEvents.PLAYER_ATTACK_NODAMAGE, .5F, 1.1F);
        if (t == null) return;
        blow(p, t, .8F + .13F * level, loaded);
        StyleHits.shove(t, StyleHits.level(p).scale(.3).add(0, .08, 0));
        if (t.isAlive() && TelepathySkills.mind(t)) TelepathySkills.unsettle(p, t, Casts.boss(t) ? LOST / 3 : LOST);
        TelepathyMoves.show(p, Piece.MIND_PALM, StyleHits.chest(p), TelepathyMoves.middle(t).add(0, t.getBbHeight() * .15, 0), t.getBbWidth(), t);
        StyleHits.sound(p, t.position(), SoundEvents.PLAYER_ATTACK_WEAK, .9F, 1.2F);
    }
    /** Its own hand, turned round: as hard as it hits. */
    private void wrist(ServerPlayer p, int level, boolean loaded) {
        LivingEntity t = StyleHits.aimed(p, REACH, .8);
        pose(p, ArmPose.MIND_WRIST, 14);
        StyleHits.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, .6F, 1.4F);
        if (t == null) return;
        var attack = t.getAttribute(Attributes.ATTACK_DAMAGE);
        double own = attack == null ? 1 : Math.clamp(attack.getValue(), 1, 8);
        t.swing(InteractionHand.MAIN_HAND, true);
        blow(p, t, (float) (.85F + .2F * level + own * .3), loaded);
        StyleHits.shove(t, StyleHits.level(p).scale(.35).add(0, .22, 0));
        TelepathyMoves.show(p, Piece.MIND_WRIST, StyleHits.chest(p), TelepathyMoves.middle(t).add(0, t.getBbHeight() * .2, 0), t.getBbWidth(), t);
        StyleHits.sound(p, t.position(), SoundEvents.PLAYER_ATTACK_CRIT, .9F, 1.1F);
    }
    /** A word in its ear, and it looks behind it. There's nobody there. */
    private void word(ServerPlayer p, int level) {
        pose(p, ArmPose.MIND_WORD, 13);
        StyleHits.sound(p, SoundEvents.VEX_AMBIENT, .4F, .7F);
        int n = 0;
        for (LivingEntity t : StyleHits.foes(p, p.position().add(StyleHits.level(p).scale(1.6)).add(0, .9, 0), EAR)) {
            blow(p, t, .85F + .2F * level, false);
            if (t.isAlive() && TelepathySkills.mind(t)) { behind(p, t); TelepathyMoves.show(p, Piece.MIND_WORD, StyleHits.chest(p).add(0, .3, 0), t.getEyePosition(), t.getBbWidth(), t); }
            if (++n >= 3) break;
        }
    }
    private static void behind(ServerPlayer p, LivingEntity t) {
        TelepathySkills.unsettle(p, t, Casts.boss(t) ? LOOKS / 3 : LOOKS);
        if (!(t instanceof Mob m) || Casts.boss(t)) return;
        Vec3 away = t.position().subtract(p.position());
        float yaw = (float) (Math.toDegrees(Math.atan2(away.z, away.x)) - 90);
        m.setYRot(yaw); m.setYHeadRot(yaw); m.setYBodyRot(yaw);
    }

    /** Already Moved: a few inches, before it was swung. */
    @Override protected void dodgeMove(ServerPlayer p, Fighter f, Dodge dodge, Vec3 direction, boolean special, int level) {
        boolean back = dodge == Dodge.BACK;
        StyleMotion.skid(p, direction.scale(back ? special ? BACK * 1.3 : BACK : LEANS), LEAN_TICKS);
        pose(p, back ? ArmPose.MIND_LEAN_BACK : dodge == Dodge.LEFT ? ArmPose.MIND_LEAN_LEFT : ArmPose.MIND_LEAN_RIGHT, 13);
        TelepathyMoves.show(p, Piece.MIND_LEAN, p.position().add(0, 1.4, 0), p.position().add(0, 1.4, 0).add(StyleHits.level(p)), 1, p);
        StyleHits.sound(p, SoundEvents.AMETHYST_BLOCK_CHIME, .5F, 1.8F);
    }
    /** What Was I Doing: it stops, halfway through, and they've got what it was thinking. */
    @Override protected void onCounter(ServerPlayer p, Fighter f, DamageSource source) {
        pose(p, ArmPose.MIND_WHAT, 13);
        say(p, "telepathy.heroesevolved.what_was_i_doing");
        if (!(source.getEntity() instanceof LivingEntity t) || !TelepathySkills.mind(t)) return;
        TelepathySkills.unsettle(p, t, Casts.boss(t) ? STOPPED / 3 : STOPPED);
        if (!Thoughts.full(p)) Thoughts.add(p, new Thought(t instanceof ServerPlayer ? ThoughtKind.HANDS : ThoughtKind.GET_THEM, t), true);
        TelepathyMoves.show(p, Piece.MIND_COUNTER, Minds.head(t), p.getEyePosition(), 1 + ThoughtKind.GET_THEM.ordinal(), t);
        StyleHits.sound(p, t.getEyePosition(), SoundEvents.AMETHYST_CLUSTER_PLACE, 1, 1.6F);
    }
}

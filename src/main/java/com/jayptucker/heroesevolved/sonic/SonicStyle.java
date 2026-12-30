package com.jayptucker.heroesevolved.sonic;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.ComboStyle;
import com.jayptucker.heroesevolved.combat.FightingStyles.Dodge;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.sonic.Note.Kind;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Call and Answer: a clap, a stamp, and a shout. The first two are both hands by their ear and a foot in the ground, and each sends a
 * small ring out of it; the shout is from the chest, and it's the one that hurts (whoever's in a ring when it gets to them is in a
 * crossing). Crouching it's a slap: a flat hand on the ground, and a ring at the height of their ankles. The dodge is Off the Beat:
 * half a step, late, and there's a hum where they were. The counter is Answer Back: they made a noise when they swung, and it's sung
 * straight back at them.
 */
public final class SonicStyle extends ComboStyle {
    public static final SonicStyle STYLE = new SonicStyle();
    public static final double CLAP = 3.6, STOMP = 3.4, SHOUT = 6.5, SHOUT_HALF_ANGLE = 32, SLAP = 3.6, RING = 5;
    /** How long there's a hum where they were, and how near something has to be to believe it. */
    public static final int HUMS = 24;
    public static final double BELIEVES = 5;

    private SonicStyle() { super(ModAbilities.SONIC_RESONANCE_ID, "sonic.heroesevolved.too_tired"); }

    @Override
    protected void throwMove(ServerPlayer p, Fighter f, Move move, int level, boolean loaded) {
        switch (move) {
            case LEAD -> clap(p, level, loaded);
            case REAR -> { if (loaded) clap(p, level, true); else stomp(p, level); }
            case FINISHER -> shout(p, level);
            case LOW -> slap(p, level);
        }
        SonicHidden.noise(p);
    }
    /** Something small of theirs: one ring, and it's gone in no time. */
    private static void ring(ServerPlayer p, Vec3 at) {
        Note n = Note.once(p, Kind.ECHO, at);
        n.reach = RING; n.loud = .4F;
        Notes.put(n);
    }

    /** Both hands, by their ear. */
    private void clap(ServerPlayer p, int level, boolean loaded) {
        Vec3 way = StyleHits.level(p), at = StyleHits.chest(p).add(way.scale(1.1)).add(0, .3, 0);
        LivingEntity t = StyleHits.aimed(p, CLAP, .7);
        pose(p, ArmPose.SONIC_CLAP, 10);
        SonicGeometry.show(p.serverLevel(), Piece.NOTE_CLAP, t == null ? at : t.getEyePosition().subtract(way.scale(t.getBbWidth() * .5)), at.add(way), loaded ? 1.4 : 1, null);
        StyleHits.sound(p, SoundEvents.NOTE_BLOCK_SNARE.value(), 1, loaded ? .9F : 1.3F);
        ring(p, p.position().add(way.scale(.8)).add(0, 1, 0));
        if (t == null) return;
        StyleHits.hurt(p, t, (.75F + .12F * level) * (loaded ? 1.8F : 1));
        StyleHits.shove(t, way.scale(loaded ? .8 : .3).add(0, .1, 0));
        if (loaded) SonicDaze.expose(t, SonicDaze.exposure(3));
    }

    /** A step in, and the ground hums with it. */
    private void stomp(ServerPlayer p, int level) {
        Vec3 way = StyleHits.level(p), at = p.position().add(way.scale(1.2));
        pose(p, ArmPose.SONIC_STOMP, 11);
        if (p.onGround()) StyleMotion.push(p, way.scale(.28).add(0, p.getDeltaMovement().y, 0));
        SonicGeometry.show(p.serverLevel(), Piece.NOTE_CLAP, at.add(0, .1, 0), at.add(0, 1, 0), 1.3, null);
        StyleHits.sound(p, SoundEvents.NOTE_BLOCK_BASEDRUM.value(), 1.2F, .8F);
        ring(p, at.add(0, .4, 0));
        int struck = 0;
        for (LivingEntity t : StyleHits.foes(p, at, STOMP)) {
            Vec3 to = t.position().subtract(p.position()).multiply(1, 0, 1);
            if (to.length() > STOMP + t.getBbWidth() / 2 || to.length() > .8 && to.normalize().dot(way) < .2 || Math.abs(t.getY() - p.getY()) > 1.5) continue;
            StyleHits.hurt(p, t, .75F + .12F * level);
            StyleHits.shove(t, new Vec3(0, .28, 0));
            if (++struck >= 4) break;
        }
    }

    /** From the chest. */
    private void shout(ServerPlayer p, int level) {
        Vec3 eye = p.getEyePosition(), aim = p.getLookAngle().normalize();
        pose(p, ArmPose.SONIC_SHOUT, 14);
        SonicGeometry.show(p.serverLevel(), Piece.SONIC_CRY, SonicGeometry.mouth(p, 1), eye.add(aim.scale(SHOUT)), .8, p);
        SonicService.voice(p, false);
        SonicService.kickDust(p.serverLevel(), eye, aim, SHOUT, 2);
        int struck = 0;
        for (LivingEntity t : StyleHits.foes(p, eye, SHOUT + 1)) {
            Vec3 to = t.getBoundingBox().getCenter().subtract(eye);
            if (to.length() > SHOUT + t.getBbWidth() / 2 || to.length() > 1 && to.normalize().dot(aim) < Math.cos(Math.toRadians(SHOUT_HALF_ANGLE)) || !StyleHits.exposed(p, eye, t.getBoundingBox().getCenter())) continue;
            if (Notes.canCross(p, t) && Notes.inRing(p, t)) Notes.cross(p, t, 2);
            else { StyleHits.hurt(p, t, 1.3F + .2F * level); SonicDaze.expose(t, SonicDaze.exposure(1)); }
            StyleHits.shove(t, aim.multiply(1, 0, 1).normalize().scale(1.1).add(0, .28, 0));
            if (++struck >= 6) break;
        }
        if (struck > 0) CameraShakePayload.sendAround(p.serverLevel(), eye, 10, .14F, 4);
    }

    /** A flat hand on the ground: whoever's round them hasn't got their feet under them. */
    private void slap(ServerPlayer p, int level) {
        Vec3 at = p.position();
        pose(p, ArmPose.SONIC_SLAP, 13);
        SonicGeometry.show(p.serverLevel(), Piece.NOTE_CLAP, at.add(StyleHits.level(p).scale(.7)).add(0, .06, 0), at.add(0, 1, 0), 1.6, null);
        StyleHits.sound(p, SoundEvents.NOTE_BLOCK_BASEDRUM.value(), 1.2F, .5F);
        ring(p, at.add(0, .3, 0));
        for (LivingEntity t : StyleHits.foes(p, at, SLAP + 1)) {
            Vec3 to = t.position().subtract(at);
            if (to.horizontalDistance() > SLAP + t.getBbWidth() / 2 || Math.abs(to.y) > 1.2) continue;
            StyleHits.hurt(p, t, .9F + .15F * level);
            StyleHits.shove(t, to.multiply(1, 0, 1).normalize().scale(.2).add(0, .3, 0));
            t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, Casts.boss(t) ? 10 : 24, 3, false, false));
        }
    }

    @Override
    protected void dodgeMove(ServerPlayer p, Fighter f, Dodge dodge, Vec3 direction, boolean special, int level) {
        Vec3 from = p.position();
        if (special) {
            // One short note at the ground in front of them, and back they go.
            StyleMotion.dash(p, direction.scale(1.25), .32, 3, 8, false, false);
            Vec3 way = StyleHits.level(p);
            SonicGeometry.show(p.serverLevel(), Piece.SONIC_VAULT, from, from.add(way.scale(1.5)), .7, p);
            pose(p, ArmPose.SONIC_BACK, 13);
            SonicService.voice(p, true);
            ring(p, from.add(way).add(0, .5, 0));
            return;
        }
        StyleMotion.dash(p, direction.scale(.95), .06, 3, 6, false, false);
        Note n = new Note(p, Kind.GHOST, from.add(0, 1, 0), HUMS);
        n.reach = 3; n.period = 8;
        Notes.put(n);
        pose(p, dodge == Dodge.RIGHT ? ArmPose.SONIC_LATE_RIGHT : ArmPose.SONIC_LATE, 10);
        StyleHits.sound(p, SoundEvents.NOTE_BLOCK_BASS.value(), .7F, 1.1F);
    }

    /** They made a noise when they swung. */
    @Override
    protected void onCounter(ServerPlayer p, Fighter f, DamageSource source) {
        if (source.getEntity() instanceof LivingEntity by && by != p && by.distanceToSqr(p) < 16 * 16 && SonicService.canHit(p, by)) {
            SonicGeometry.show(p.serverLevel(), Piece.SONIC_COUNTER_ANSWER, SonicGeometry.mouth(p, 1), by.getEyePosition(), .8, p);
            SonicService.graze(p, by, .8F + .1F * SonicMoves.tier(p));
            SonicDaze.expose(by, SonicDaze.exposure(2));
            StyleHits.sound(p, by.position(), SoundEvents.NOTE_BLOCK_BIT.value(), 1, 1.4F);
        }
        pose(p, ArmPose.SONIC_ANSWER, 12);
        say(p, "sonic.heroesevolved.answer_back");
    }
}

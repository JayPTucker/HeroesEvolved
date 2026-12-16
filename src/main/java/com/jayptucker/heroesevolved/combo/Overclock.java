package com.jayptucker.heroesevolved.combo;

import com.jayptucker.heroesevolved.ability.PowerDamage;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.PowerCombos;
import com.jayptucker.heroesevolved.combat.PowerCombos.Run;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Overclock (Power Amplification and Superspeed; pitched as Overdrive, which is Amplification's own action, and not
 * Redline, a retired Superspeed move): the amplifier pours red lightning into the speedster and pushes them past their
 * limit. The speedster vanishes and hits the foe from every side, two blows a tick, each one the speedster themselves for
 * an instant, red lightning in the path between them; then a last, harder blow, and they are back where they stood.
 *
 * <p>The speedster's body stays where it stood (the server never moves it), hidden while the copies strike at
 * {@link #strike}: drawn by {@code BodyCopies}; the path and its impacts by {@code SpeedArt}; the charge and the lightning
 * in the path by {@code AmpArt}.</p>
 */
public final class Overclock implements PowerCombos.Combo {
    public static final Overclock COMBO = new Overclock();

    /**
     * The amplifier charges the speedster until VANISH; the speedster strikes twice a tick from then, STRIKES blows, the
     * last at LAND, and is back by BACK.
     */
    public static final int VANISH = 12, LAND = VANISH + 26, STRIKES = (LAND - VANISH) * 2, BACK = LAND + 3, TICKS = LAND + 16;

    /** How long each blow's copy of the speedster shows: about three at once, so the foe still shows among them. */
    public static final float SHOWN = 1.5F;

    private Overclock() {}

    /** The tick blow {@code i} lands. */
    public static float time(int i) { return VANISH + i * .5F; }

    /**
     * Where the speedster stands for blow {@code i}: round a foe {@code width} across and {@code height} tall at
     * {@code feet}, each blow a golden angle round from the last so they come from every side, some leaping in high; the
     * last, harder blow from close in, on the ground.
     */
    public static Vec3 strike(Vec3 feet, float width, float height, int i) {
        boolean last = i >= STRIKES - 1;
        double a = i * 2.39996323, r = width * .5 + (last ? .5 : .75);
        double up = (!last && i % 3 == 0 ? .6 : 0) * Math.min(1, height / 2);
        return feet.add(Math.cos(a) * r, up, Math.sin(a) * r);
    }

    /** How the speedster faces for blow {@code i}: toward the foe (degrees, Minecraft's yaw). */
    public static float yaw(Vec3 feet, Vec3 at) {
        Vec3 d = feet.subtract(at);
        return (float) Math.toDegrees(Math.atan2(-d.x, d.z));
    }

    /** How charged the speedster is at {@code t}: 0 to 1 by VANISH. */
    public static float charge(float t) { return Mth.clamp(t / VANISH, 0, 1); }

    @Override public String id() { return "overclock"; }
    @Override public ResourceLocation first() { return ModAbilities.AMPLIFICATION_ID; }
    @Override public ResourceLocation second() { return ModAbilities.SUPERSPEED_ID; }
    @Override public int ticks() { return TICKS; }
    @Override public int landAt() { return LAND; }

    @Override public void start(Run run) {
        ServerPlayer amp = run.first, speed = run.second;
        ArmPosePayload.show(amp, ArmPose.AMP_THROW, VANISH + 2);
        ArmPosePayload.show(speed, ArmPose.SPEED_GUARD, VANISH);
        int foe = run.target.getId();
        float h = run.height();
        PowerCombos.show(run.level(), Piece.COMBO_CLOCK_CHARGE, run.anchor, speed.position(), h, amp, foe);
        PowerCombos.show(run.level(), Piece.COMBO_CLOCK_RUN, run.anchor, speed.position(), h, speed, foe);
        PowerCombos.sound(run.level(), speed.position(), SoundEvents.BEACON_POWER_SELECT, .7F, 1.5F);
    }

    @Override public void tick(Run run) {
        int age = run.age();
        if (age < VANISH && age % 3 == 0)
            PowerCombos.sound(run.level(), run.second.position(), com.jayptucker.heroesevolved.sounds.ModSounds.ELECTRO_ZAP.get(), .6F, .8F + age * .05F);
        if (age == VANISH) {
            ArmPosePayload.show(run.second, ArmPose.SPEED_FLURRY, LAND - VANISH + 2);
            PowerCombos.sound(run.level(), run.second.position(), SoundEvents.FIREWORK_ROCKET_BLAST, 1F, 1.6F);
        }
        // The blows: two a tick, each a flinch (the whole blow lands at the end, so the foe's hurt immunity eats none).
        if (age >= VANISH && age < LAND) {
            if (age % 2 == 0) PowerCombos.flinch(run.target);
            PowerCombos.sound(run.level(), run.foe(), SoundEvents.PLAYER_ATTACK_WEAK, .7F, 1.2F + (age % 4) * .15F);
            if (age % 3 == 0) PowerCombos.sound(run.level(), run.foe(), SoundEvents.PLAYER_ATTACK_SWEEP, .5F, 1.8F);
        }
        if (age == LAND - 2) PowerCombos.shudder(run.target);
        if (age == BACK) ArmPosePayload.show(run.second, ArmPose.SPEED_SKID_STOP, 10);
    }

    @Override public void land(Run run) {
        ServerPlayer amp = run.first, speed = run.second;
        // The blows are the speedster's; the lightning they carried the amplifier's.
        PowerCombos.strike(run, speed, damage -> {
            StyleHits.hurt(speed, run.target, damage * .7F);
            run.target.invulnerableTime = 0; // two hits on one tick: both land whole
            StyleHits.hurt(run.target, PowerDamage.of(amp), damage * .3F);
        });
        PowerCombos.sound(run.level(), run.foe(), SoundEvents.PLAYER_ATTACK_CRIT, 1.4F, .8F);
        PowerCombos.sound(run.level(), run.foe(), SoundEvents.LIGHTNING_BOLT_IMPACT, .8F, 1.3F);
        CameraShakePayload.sendAround(run.level(), run.foe(), 20, .3F, 8);
    }
}

package com.jayptucker.heroesevolved.combo;

import com.jayptucker.heroesevolved.ability.PowerDamage;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.PowerCombos;
import com.jayptucker.heroesevolved.combat.PowerCombos.Run;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.radiation.RadiationService;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Bottled Sun (Superspeed and Induced Radioactivity; the user's idea, 2026-12-10): the radioactive player runs in and
 * stands beside the foe, and starts to go critical, the heat climbing through them from a reactor's blue to white. The
 * speedster runs a ring round the two of them, faster and faster, until the wind stands up into a funnel. When the
 * radioactive player goes off, the funnel holds the blast: it fills with fire, lit from inside, and the blast vents
 * straight up out of its top. The foe and anything else inside the funnel take it; nothing outside does.
 *
 * <p>The speedster's half is Firewhirl's wind ({@link Firewhirl}'s ring, runner and beats, shared with it); the radioactive
 * player's run in, the heat on their body and the contained blast are {@code RadiationArt}'s, from the beats here.</p>
 */
public final class BottledSun implements PowerCombos.Combo {
    public static final BottledSun COMBO = new BottledSun();

    /**
     * The radioactive player is beside the foe at IN and heats from then; they go critical at CRITICAL and off at LAND,
     * when the speedster's run ends (Firewhirl's LAND). The column vents for VENT ticks.
     */
    public static final int IN = 6, CRITICAL = Firewhirl.LAND - 8, LAND = Firewhirl.LAND, VENT = 14, TICKS = LAND + 24;

    /** How high the blast vents above the funnel's top. */
    public static final float COLUMN = 8;

    private BottledSun() {}

    /** Which side the radioactive player stands on: the side they came from. */
    public static Vec3 side(Vec3 feet, Vec3 start) {
        Vec3 s = start.subtract(feet).multiply(1, 0, 1);
        return s.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : s.normalize();
    }

    /** Where the radioactive player stands beside a foe {@code width} across: inside the speedster's ring. */
    public static Vec3 beside(Vec3 feet, Vec3 start, float width) { return feet.add(side(feet, start).scale(width * .5 + .55)); }

    /** Where the radioactive player is at {@code t}: running in, then standing beside the foe. */
    public static Vec3 rad(Vec3 feet, Vec3 start, float width, float t) {
        Vec3 spot = beside(feet, start, width);
        if (t >= IN) return spot;
        float u = Mth.clamp(t / IN, 0, 1), e = u * u * (3 - 2 * u);
        return start.lerp(spot, e).add(0, Math.sin(u * Math.PI) * .25, 0);
    }

    /** How hot the radioactive player is at {@code t}: 0 as they arrive, 1 at the blast. */
    public static float heat(float t) {
        float u = Mth.clamp((t - IN) / (float) (LAND - IN), 0, 1);
        return u * u;
    }

    @Override public String id() { return "bottled_sun"; }
    @Override public ResourceLocation first() { return ModAbilities.SUPERSPEED_ID; }
    @Override public ResourceLocation second() { return ModAbilities.RADIATION_ID; }
    @Override public int ticks() { return TICKS; }
    @Override public int landAt() { return LAND; }
    @Override public double rise() { return Firewhirl.HEIGHT + COLUMN; }

    /** The foot of the funnel: under the foe, or on the ground under a boss. */
    private static Vec3 foot(Run run) { return run.held ? run.anchor : run.ground; }

    @Override public void start(Run run) {
        ServerPlayer speed = run.first, rad = run.second;
        Vec3 start = rad.position();
        run.state = start;
        ArmPosePayload.show(speed, ArmPose.SPEED_GUARD, Firewhirl.RUN + 1);
        ArmPosePayload.show(rad, ArmPose.RAD_DIVE, IN + 1);
        PowerCombos.hover(rad, true);
        int foe = run.target.getId();
        // Both carry the funnel's foot; the wind the speedster's start (Firewhirl's runner), the core the radioactive
        // player's, so it finds where they stand.
        PowerCombos.show(run.level(), Piece.COMBO_SUN_WIND, foot(run), speed.position(), run.height(), speed, foe);
        PowerCombos.show(run.level(), Piece.COMBO_SUN_CORE, foot(run), start, run.height(), rad, foe);
        PowerCombos.sound(run.level(), start, SoundEvents.BEACON_POWER_SELECT, .7F, .7F);
    }

    @Override public void tick(Run run) {
        int age = run.age();
        Vec3 start = (Vec3) run.state, feet = foot(run);
        float w = run.width();
        if (age <= IN) PowerCombos.glide(run.second, rad(feet, start, w, age), rad(feet, start, w, Math.min(IN, age + 1)));
        if (age == IN) {
            PowerCombos.still(run.second);
            PowerCombos.hover(run.second, false);
            PowerCombos.face(run.second, run.foe());
            ArmPosePayload.show(run.second, ArmPose.RAD_CUP, CRITICAL - IN);
        }
        // The speedster's run, as Firewhirl's.
        if (age == Firewhirl.RUN) {
            ArmPosePayload.show(run.first, ArmPose.SPEED_SPLIT, LAND - Firewhirl.RUN + 2);
            PowerCombos.sound(run.level(), run.first.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 1F, 1.4F);
        }
        if (age == Firewhirl.WIND) PowerCombos.sound(run.level(), feet, SoundEvents.ELYTRA_FLYING, 1F, 1.3F);
        if (age > Firewhirl.WIND && age < LAND && age % 6 == 0)
            PowerCombos.sound(run.level(), feet, SoundEvents.PLAYER_ATTACK_SWEEP, .6F, 1.2F + (age - Firewhirl.WIND) * .02F);
        // The heat climbing in the radioactive player.
        if (age > IN && age < CRITICAL && age % 5 == 0)
            PowerCombos.sound(run.level(), run.second.position(), SoundEvents.BEACON_AMBIENT, 1F, .6F + heat(age));
        if (age == CRITICAL) {
            ArmPosePayload.show(run.second, ArmPose.RAD_FLARE, LAND - CRITICAL + 10);
            PowerCombos.shudder(run.target);
            PowerCombos.sound(run.level(), run.second.position(), SoundEvents.BEACON_DEACTIVATE, 1.4F, .5F);
            PowerCombos.sound(run.level(), run.second.position(), SoundEvents.WARDEN_SONIC_CHARGE, 1.2F, 1.2F);
        }
        if (age == LAND + 1) ArmPosePayload.show(run.first, ArmPose.SPEED_SKID_STOP, 10);
    }

    @Override public void land(Run run) {
        ServerPlayer speed = run.first, rad = run.second;
        // The blast is the radioactive player's; the wind that held it on the foe the speedster's. Every foe inside the
        // funnel takes it, and the sickness; nothing outside the wall does.
        PowerCombos.strike(run, rad, damage -> {
            run.target.hurt(PowerDamage.of(rad), damage * .6F);
            run.target.invulnerableTime = 0; // two hits on one tick: both land whole
            StyleHits.hurt(speed, run.target, damage * .4F);
            RadiationService.irradiate(run.target, rad, 2, 200);
        });
        double ring = Firewhirl.ring(run.width());
        for (LivingEntity other : PowerCombos.others(run, rad, ring, PowerCombos.SPLASH_COUNT)) {
            other.invulnerableTime = 0;
            other.hurt(PowerDamage.of(rad), run.damage * PowerCombos.SPLASH);
            RadiationService.irradiate(other, rad, 1, 120);
        }
        Vec3 top = foot(run).add(0, Firewhirl.HEIGHT, 0);
        PowerCombos.sound(run.level(), foot(run), SoundEvents.GENERIC_EXPLODE.value(), 2F, .6F);
        PowerCombos.sound(run.level(), top, SoundEvents.WARDEN_SONIC_BOOM, 1F, .5F);
        PowerCombos.sound(run.level(), top, SoundEvents.BLAZE_SHOOT, 1.2F, .5F);
        CameraShakePayload.sendAround(run.level(), run.foe(), 32, .45F, 12);
    }

    @Override public void end(Run run, boolean broken) {
        PowerCombos.hover(run.second, false);
        run.second.resetFallDistance();
    }
}

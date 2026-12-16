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
import net.minecraft.world.phys.Vec3;

/**
 * Containment (Invisibility and Induced Radioactivity): the force-field maker closes a sphere round the foe, three rings
 * swinging up round it and the shell filling in between them. The radioactive player pours their heat into it from cupped
 * hands; inside, the light climbs from a reactor's blue through orange to white, the shell straining and cracking, until it
 * goes critical. The field-maker opens it only at the crown, and the blast goes straight up in a column: the foe inside
 * takes all of it and nobody round it takes any.
 *
 * <p>The sphere is drawn by {@code ForceArt}, the heat, the core and the column by {@code RadiationArt}, from the shape and
 * beats here: the sphere sits round {@link #centre} with {@link #radius}, and its crown opens {@link #OPEN} wide at LAND.</p>
 */
public final class Containment implements PowerCombos.Combo {
    public static final Containment COMBO = new Containment();

    /**
     * The rings swing up round the foe from 0 and the sphere is closed at CLOSED; the heat pours in from POUR, the core goes
     * critical at CRITICAL, and at LAND the crown opens and the column goes up, COLUMN blocks above the sphere.
     */
    public static final int CLOSED = 12, POUR = CLOSED + 2, CRITICAL = POUR + 18, LAND = CRITICAL + 5, TICKS = LAND + 24;

    /** How high the column of the blast rises above the top of the sphere. */
    public static final float COLUMN = 12;

    /** The crown's opening at the blow (radians from the top). */
    public static final float OPEN = .75F;

    private Containment() {}

    /** The sphere's middle, round a foe {@code height} tall standing at {@code feet}. */
    public static Vec3 centre(Vec3 feet, float height) { return feet.add(0, height * .5, 0); }

    /** The sphere's radius round a foe {@code height} tall: wide enough for a body {@code MAX_WIDTH} across, too. */
    public static float radius(float height) { return Math.max(1.3F, height * .62F + .25F); }

    /** How hot the core is at {@code t}: 0 as the heat starts to pour in, 1 when it goes critical. */
    public static float heat(float t) {
        if (t <= POUR) return 0;
        float u = Math.min(1, (t - POUR) / (float) (CRITICAL - POUR));
        return u * u * (3 - 2 * u);
    }

    @Override public String id() { return "containment"; }
    @Override public ResourceLocation first() { return ModAbilities.INVISIBILITY_ID; }
    @Override public ResourceLocation second() { return ModAbilities.RADIATION_ID; }
    @Override public int ticks() { return TICKS; }
    @Override public int landAt() { return LAND; }
    @Override public double rise() { return 6; }

    @Override public void start(Run run) {
        ServerPlayer field = run.first, rad = run.second;
        ArmPosePayload.show(field, ArmPose.FORCE_BUBBLE, CLOSED + 2);
        PowerCombos.show(run, Piece.COMBO_CONTAIN_SPHERE, Piece.COMBO_CONTAIN_CORE, run.height());
        PowerCombos.sound(run.level(), run.anchor, SoundEvents.BEACON_POWER_SELECT, .7F, 1.6F);
    }

    @Override public void tick(Run run) {
        int age = run.age();
        Vec3 at = centre(run.anchor, run.height());
        if (age < CLOSED && age % 3 == 0) PowerCombos.sound(run.level(), at, SoundEvents.AMETHYST_BLOCK_RESONATE, .6F, 1.2F + age * .05F);
        if (age == CLOSED) {
            PowerCombos.sound(run.level(), at, SoundEvents.BEACON_ACTIVATE, .7F, 1.5F);
            // The field-maker holds the sphere shut; the radioactive player cups their hands and pours the heat in.
            ArmPosePayload.show(run.first, ArmPose.FORCE_CRUSH, LAND - CLOSED + 2);
            ArmPosePayload.show(run.second, ArmPose.RAD_CUP, CRITICAL - CLOSED);
        }
        if (age >= POUR && age < CRITICAL && (age - POUR) % 4 == 0) {
            float k = heat(age);
            PowerCombos.sound(run.level(), at, SoundEvents.BEACON_AMBIENT, 1.2F, .6F + k);
            PowerCombos.sound(run.level(), at, SoundEvents.AMETHYST_BLOCK_HIT, .5F + .5F * k, .6F + .8F * k);
        }
        if (age == (POUR + CRITICAL) / 2) PowerCombos.shudder(run.target);
        if (age == CRITICAL) {
            ArmPosePayload.show(run.second, ArmPose.RAD_FLARE, LAND - CRITICAL + 10);
            PowerCombos.sound(run.level(), at, SoundEvents.BEACON_DEACTIVATE, 1.4F, .5F);
            PowerCombos.sound(run.level(), at, SoundEvents.WARDEN_SONIC_CHARGE, 1.2F, 1.4F);
        }
    }

    @Override public void land(Run run) {
        ServerPlayer field = run.first, rad = run.second;
        // The blast (the radioactive player's) and the sphere slamming it into the foe (the field-maker's): every foe takes
        // the slam. The sickness stays. Nothing round it is hurt: the sphere sends it all up.
        PowerCombos.strike(run, rad, damage -> {
            run.target.hurt(PowerDamage.of(rad), damage * .6F);
            run.target.invulnerableTime = 0; // two hits on one tick: both land whole
            StyleHits.hurt(field, run.target, damage * .4F);
            RadiationService.irradiate(run.target, rad, 2, 200);
        });
        Vec3 top = centre(run.anchor, run.height()).add(0, radius(run.height()), 0);
        PowerCombos.sound(run.level(), top, SoundEvents.GENERIC_EXPLODE.value(), 2F, .7F);
        PowerCombos.sound(run.level(), top, SoundEvents.WARDEN_SONIC_BOOM, 1F, .6F);
        PowerCombos.sound(run.level(), run.anchor, SoundEvents.GLASS_BREAK, 1.2F, .7F);
        CameraShakePayload.sendAround(run.level(), run.foe(), 32, .35F, 10);
    }
}

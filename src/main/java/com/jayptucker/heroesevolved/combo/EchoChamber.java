package com.jayptucker.heroesevolved.combo;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.PowerCombos;
import com.jayptucker.heroesevolved.combat.PowerCombos.Run;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.sonic.SonicService;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Echo Chamber (Invisibility and Sonic Resonance): the force-field maker raises a dome over the foe, pane by pane from
 * the hand, and leaves one doorway open toward the sonic. The sonic's cry goes in through it; the last pane follows it
 * and shuts the door, and the cry runs round and round the inside of the walls, faster and louder every lap, the dome
 * flexing and cracking, until it bursts outward in shards and sound.
 *
 * <p>The dome is drawn by {@code ForceArt}, the cry and its laps by {@code SonicArt}, from the shape and beats here: the
 * dome stands on {@link Run#ground}, {@link #across} wide and {@link #high} tall; pane {@code i} ({@link #pane}) leaves
 * the hand at {@link #leaves} and snaps in {@link #FLY} ticks later; the cry is {@link #laps} laps round at {@code t}.
 * Both pieces carry the sonic's feet as their target, so the door faces the same way in both.</p>
 */
public final class EchoChamber implements PowerCombos.Combo {
    public static final EchoChamber COMBO = new EchoChamber();

    /**
     * PANES panes leave the hand one a tick from FIRST, each snapping in FLY ticks later, and the dome is whole but for
     * its door at SEALED. The cry leaves the mouth at CRY and is inside by ENTER; the door pane leaves with it and shuts
     * at SHUT. LAPS laps follow, each shorter than the last (LAP), and the dome bursts at LAND.
     */
    public static final int PANES = 10, FIRST = 1, FLY = 4, SEALED = FIRST + PANES - 1 + FLY + 1, CRY = SEALED + 2,
            ENTER = CRY + 2, SHUT = CRY + FLY, LAPS = 4;
    private static final int[] LAP = {5, 4, 3, 2};
    public static final int LAND = ENTER + 5 + 4 + 3 + 2, TICKS = LAND + 20;

    /** The doorway: this far round each side of the line to the sonic (radians), up to this fraction of the height. */
    public static final float DOOR_HALF = .38F, DOOR_TOP = .6F;

    /** The pane that shuts the door (one past the dome's own). */
    public static final int DOOR = PANES;

    private EchoChamber() {}

    /** The dome's height over the ground, for a foe {@code tall} from it ({@link Run#tall()}). */
    public static float high(float tall) { return tall + .6F; }

    /** The dome's radius across, for a foe {@code tall}: never less than 1.9, so a body {@code MAX_WIDTH} wide fits. */
    public static float across(float tall) { return Math.max(1.9F, high(tall) * .6F); }

    /** The angle round the dome (radians, from +x toward +z, as {@code Canvas.shell} counts) that faces the sonic. */
    public static float door(Vec3 ground, Vec3 sonic) {
        return (float) Mth.atan2(sonic.z - ground.z, sonic.x - ground.x);
    }

    /** The tick pane {@code i} leaves the hand; the door pane leaves with the cry. */
    public static int leaves(int i) { return i == DOOR ? CRY : FIRST + i; }

    /** The tick pane {@code i} snaps into place. */
    public static int lands(int i) { return leaves(i) + FLY; }

    /**
     * Which pane covers the point of the dome at {@code theta} (absolute, as the shell counts) and {@code phi} (from the
     * crown, {@code PI/2} at the ground), with the door at {@code door}: six round the foot (from the back of the dome to
     * the door's side, so it closes toward the sonic), three round the shoulder, the crown, and {@link #DOOR} in the
     * doorway.
     */
    public static int pane(float theta, float phi, float door) {
        float rel = Mth.wrapDegrees((theta - door) * Mth.RAD_TO_DEG) * Mth.DEG_TO_RAD, down = phi / Mth.HALF_PI;
        if (down > 1 - DOOR_TOP && Math.abs(rel) < DOOR_HALF) return DOOR;
        if (down < .16F) return PANES - 1;
        float[] centres = down < .55F ? SHOULDER : FOOT;
        int best = 0;
        float near = 99;
        for (int k = 0; k < centres.length; k++) {
            float d = Math.abs(Mth.wrapDegrees((rel - centres[k]) * Mth.RAD_TO_DEG));
            if (d < near) { near = d; best = k; }
        }
        return down < .55F ? 6 + best : best;
    }

    /** Where pane {@code i}'s middle sits: its angle round from the door and its {@code phi}. */
    public static float[] middle(int i) {
        if (i == DOOR) return new float[] {0, Mth.HALF_PI * (1 - DOOR_TOP * .5F)};
        if (i == PANES - 1) return new float[] {0, 0};
        if (i >= 6) return new float[] {SHOULDER[i - 6], Mth.HALF_PI * .36F};
        return new float[] {FOOT[i], Mth.HALF_PI * .78F};
    }

    /** The point on the dome at {@code theta} (absolute) and {@code phi}, standing on {@code ground}. */
    public static Vec3 on(Vec3 ground, float tall, float theta, float phi) {
        float r = across(tall), h = high(tall);
        return ground.add(Mth.sin(phi) * Mth.cos(theta) * r, Mth.cos(phi) * h, Mth.sin(phi) * Mth.sin(theta) * r);
    }

    /** From the back round to the door, alternating sides; then the shoulder, back first. */
    private static final float[] FOOT = {Mth.PI, Mth.PI * 2 / 3, -Mth.PI * 2 / 3, Mth.PI / 3, -Mth.PI / 3, 0};
    private static final float[] SHOULDER = {Mth.PI, Mth.PI / 3, -Mth.PI / 3};

    /** The tick lap {@code i} begins (lap {@link #LAPS} is the burst). */
    public static int lapAt(int i) {
        int at = ENTER;
        for (int k = 0; k < Math.min(i, LAPS); k++) at += LAP[k];
        return at;
    }

    /** How many laps the cry has run at {@code t}: 0 as it comes in at the door, {@link #LAPS} on the burst. */
    public static float laps(float t) {
        if (t <= ENTER) return 0;
        for (int i = 0; i < LAPS; i++) if (t < lapAt(i + 1)) return i + (t - lapAt(i)) / LAP[i];
        return LAPS;
    }

    @Override public String id() { return "echo_chamber"; }
    @Override public ResourceLocation first() { return ModAbilities.INVISIBILITY_ID; }
    @Override public ResourceLocation second() { return ModAbilities.SONIC_RESONANCE_ID; }
    @Override public int ticks() { return TICKS; }
    @Override public int landAt() { return LAND; }

    @Override public void start(Run run) {
        ServerPlayer field = run.first, sonic = run.second;
        ArmPosePayload.show(field, ArmPose.FORCE_BUILD, SEALED);
        ArmPosePayload.show(sonic, ArmPose.SONIC_HUM, CRY - 2);
        int foe = run.target.getId();
        Vec3 door = sonic.position();
        PowerCombos.show(run.level(), Piece.COMBO_ECHO_DOME, run.ground, door, run.tall(), field, foe);
        PowerCombos.show(run.level(), Piece.COMBO_ECHO_CRY, run.ground, door, run.tall(), sonic, foe);
        PowerCombos.sound(run.level(), run.anchor, SoundEvents.BEACON_POWER_SELECT, .6F, 1.8F);
    }

    @Override public void tick(Run run) {
        int age = run.age();
        Vec3 at = run.anchor;
        for (int i = 0; i <= DOOR; i++)
            if (age == lands(i)) PowerCombos.sound(run.level(), at, SoundEvents.AMETHYST_BLOCK_HIT, .7F, 1.1F + i * .06F);
        if (age == SEALED) {
            PowerCombos.sound(run.level(), at, SoundEvents.BEACON_ACTIVATE, .6F, 1.7F);
            PowerCombos.sound(run.level(), at, SoundEvents.AMETHYST_BLOCK_RESONATE, 1F, 1.4F);
        }
        if (age == CRY - 2) ArmPosePayload.show(run.second, ArmPose.SONIC_CRY, 14);
        if (age == CRY) {
            PowerCombos.sound(run.level(), run.second.position(), ModSounds.SONIC_CRY.get(), 1.2F, 1.3F);
            ArmPosePayload.show(run.first, ArmPose.FORCE_PUSH, FLY + 2);
        }
        if (age == SHUT) {
            // The door shut behind the cry: the field-maker holds the dome closed while it rings.
            ArmPosePayload.show(run.first, ArmPose.FORCE_CRUSH, LAND - SHUT + 2);
            PowerCombos.sound(run.level(), at, SoundEvents.AMETHYST_BLOCK_CHIME, 1.2F, .8F);
        }
        for (int i = 0; i < LAPS; i++) if (age == lapAt(i)) {
            // Every lap a step louder and higher, as the sound piles up on itself.
            PowerCombos.sound(run.level(), at, SoundEvents.AMETHYST_BLOCK_RESONATE, .8F + i * .25F, .7F + i * .22F);
            PowerCombos.sound(run.level(), at, SoundEvents.NOTE_BLOCK_CHIME.value(), .6F + i * .2F, .8F + i * .3F);
            if (i == 2) PowerCombos.shudder(run.target);
        }
    }

    @Override public void land(Run run) {
        ServerPlayer field = run.first, sonic = run.second;
        // The sound that broke it (the sonic's) and the dome's shards (the field-maker's): every foe takes the shards.
        PowerCombos.strike(run, sonic, damage -> {
            SonicService.hit(sonic, run.target, damage * .6F);
            run.target.invulnerableTime = 0; // two hits on one tick: both land whole
            StyleHits.hurt(field, run.target, damage * .4F);
        });
        PowerCombos.splash(run, sonic, (other, damage) -> SonicService.hit(sonic, other, damage));
        PowerCombos.sound(run.level(), run.foe(), SoundEvents.GLASS_BREAK, 1.6F, 1F);
        PowerCombos.sound(run.level(), run.foe(), SoundEvents.AMETHYST_CLUSTER_BREAK, 1.4F, .9F);
        PowerCombos.sound(run.level(), run.foe(), ModSounds.SONIC_BURST.get(), 1.2F, .9F);
        PowerCombos.sound(run.level(), run.foe(), SoundEvents.WIND_CHARGE_BURST.value(), 1.2F, .8F);
        CameraShakePayload.sendAround(run.level(), run.foe(), 24, .3F, 8);
    }
}

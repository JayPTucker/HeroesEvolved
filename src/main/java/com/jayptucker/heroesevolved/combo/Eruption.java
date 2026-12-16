package com.jayptucker.heroesevolved.combo;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.PowerCombos;
import com.jayptucker.heroesevolved.combat.PowerCombos.Run;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.pyro.PyroService;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Eruption (Geokinesis and Pyrokinesis): a cone of the ground's own stone heaves up round the foe, ring by ring, and
 * closes over it; the pyrokinetic drives fire into its foot until its seams glow like a kiln and it shakes; then it blows
 * its top, the upper rings flying off in burning chunks, and a column of flame throws the foe up out of it.
 *
 * <p>The cone is drawn, never placed: its blocks are {@link #block}, read by both halves of the drawing (the stone and
 * the fire in its seams). A boss is never thrown; its cone is made to fit it.</p>
 */
public final class Eruption implements PowerCombos.Combo {
    public static final Eruption COMBO = new Eruption();

    /**
     * The cone heaves up from RAISE, ring by ring, closed by CLOSED; fire goes into its foot at FEED and it glows hotter
     * until HOT, shaking; it blows at LAND.
     */
    public static final int RAISE = 3, RING_EVERY = 2, CLOSED = 13, FEED = 16, HOT = 26, LAND = 31, TICKS = LAND + 22;
    /** Rings of stone in the cone; the top {@code RINGS - KEPT} blow off, the rest crumble back into the ground. */
    public static final int RINGS = 4, KEPT = 2;
    /** How hard the column of flame throws a held foe up (blocks a tick). */
    static final double LAUNCH = .95;
    /** The fire's share of the blow; the rest is the stone's. A foe fire can't hurt takes all of it as stone. */
    static final float FIRE_SHARE = .5F;

    private Eruption() {}

    /** The cone's foot radius round a foe this wide. */
    public static double foot(float width) { return Math.max(1.5, width * .5 + 1.05); }

    /** The radius of ring {@code k} (0 the foot). */
    public static double radius(int k, float width) {
        double top = Math.max(.5, width * .5 + .2);
        return foot(width) + (top - foot(width)) * k / (RINGS - 1);
    }

    /** How tall each ring is, for a foe this tall: the cone stands a little over its head. */
    public static double ringHeight(float height) { return (height + .9) / RINGS; }

    /** How many blocks ring {@code k} is made of. */
    public static int count(int k, float width) { return Math.max(5, (int) Math.round(Math.PI * 2 * radius(k, width) / .72)); }

    /** The tick ring {@code k} starts to heave up; it is up three ticks later. */
    public static int risesAt(int k) { return RAISE + k * RING_EVERY; }

    /** How far below its place ring {@code k} still is at {@code t} (the ground hides it until it comes up). */
    public static double sunk(int k, float height, float t) {
        float u = Mth.clamp((t - risesAt(k)) / 3F, 0, 1);
        double full = ringHeight(height) * (k + 1) + .3;
        return full * (1 - u) * (1 - u);
    }

    /** The middle of block {@code j} of ring {@code k} in its place round a foe whose feet are at {@code feet}. */
    public static Vec3 block(Vec3 feet, float width, float height, int k, int j) {
        double r = radius(k, width), a = (j + (k % 2) * .5) * Math.PI * 2 / count(k, width);
        return feet.add(Math.cos(a) * r, ringHeight(height) * (k + .5), Math.sin(a) * r);
    }

    /** How hot the cone is at {@code t}: nothing until the fire goes in, then up to 1 by HOT. */
    public static float heat(float t) {
        float u = Mth.clamp((t - FEED) / (float) (HOT - FEED), 0, 1);
        return t >= LAND ? 1 : u * u * (3 - 2 * u);
    }

    @Override public String id() { return "eruption"; }
    @Override public ResourceLocation first() { return ModAbilities.PHASING_ID; }
    @Override public ResourceLocation second() { return ModAbilities.PYROKINESIS_ID; }
    @Override public int ticks() { return TICKS; }
    @Override public int landAt() { return LAND; }
    @Override public double rise() { return 6; }

    @Override public void start(Run run) {
        ServerPlayer geo = run.first, pyro = run.second;
        ArmPosePayload.show(geo, ArmPose.EARTH_RAISE, CLOSED);
        ArmPosePayload.show(pyro, ArmPose.FIRE_FORGE, FEED);
        // The cone stands on the ground, under a foe hovering a little way up too, and is tall enough to take it in.
        int foe = run.target.getId();
        PowerCombos.show(run.level(), Piece.COMBO_ERUPT_CONE, run.ground, run.second.position(), run.tall(), run.first, foe);
        PowerCombos.show(run.level(), Piece.COMBO_ERUPT_FIRE, run.ground, run.first.position(), run.tall(), run.second, foe);
        PowerCombos.sound(run.level(), run.anchor, SoundEvents.ROOTED_DIRT_BREAK, 1.2F, .6F);
    }

    @Override public void tick(Run run) {
        int age = run.age();
        for (int k = 0; k < RINGS; k++)
            if (age == risesAt(k)) PowerCombos.sound(run.level(), run.anchor, SoundEvents.BASALT_BREAK, 1.1F, .6F + k * .1F);
        if (age == CLOSED) PowerCombos.sound(run.level(), run.anchor, SoundEvents.STONE_PLACE, 1.2F, .5F);
        if (age == FEED) {
            ArmPosePayload.show(run.second, ArmPose.FIRE_RELEASE, LAND - FEED - 4);
            PowerCombos.sound(run.level(), run.second.position(), SoundEvents.BLAZE_SHOOT, 1F, .8F);
            PowerCombos.sound(run.level(), run.anchor, SoundEvents.FIRECHARGE_USE, 1F, .6F);
        }
        if (age > FEED && age < LAND && age % 3 == 0)
            PowerCombos.sound(run.level(), run.anchor, SoundEvents.LAVA_POP, 1F, .6F + (age - FEED) * .04F);
        if (age == HOT - 4) PowerCombos.sound(run.level(), run.anchor, SoundEvents.LAVA_AMBIENT, 1.4F, .7F);
        if (age == LAND - 5) ArmPosePayload.show(run.first, ArmPose.EARTH_HEAVE, 12);
        if (age == LAND - 3) ArmPosePayload.show(run.second, ArmPose.FIRE_RISE, 14);
        if (age > HOT - 6 && age < LAND && age % 2 == 0) CameraShakePayload.sendAround(run.level(), run.anchor, 12, .06F, 2);
    }

    @Override public void land(Run run) {
        ServerPlayer geo = run.first, pyro = run.second;
        float fire = PyroService.fireborn(run.target) ? 0 : FIRE_SHARE;
        // The stone is the geokinetic's, the blast of flame the pyrokinetic's.
        PowerCombos.strike(run, geo, damage -> {
            StyleHits.hurt(geo, run.target, damage * (1 - fire));
            run.target.invulnerableTime = 0; // two hits on one tick: both land whole
            if (fire > 0) PyroService.burn(pyro, run.target, damage * fire, 4);
        });
        if (run.held && run.target.isAlive()) {
            // Thrown up out of the cone on the flame.
            run.target.setDeltaMovement(run.target.getDeltaMovement().multiply(.2, 0, .2).add(0, LAUNCH, 0));
            run.target.hurtMarked = true;
        }
        PowerCombos.splash(run, geo, (other, damage) -> {
            StyleHits.hurt(geo, other, damage);
            if (other.isAlive() && !other.fireImmune()) other.igniteForSeconds(2);
        });
        PowerCombos.sound(run.level(), run.anchor, SoundEvents.GENERIC_EXPLODE.value(), 1.4F, .8F);
        PowerCombos.sound(run.level(), run.anchor, SoundEvents.BLAZE_SHOOT, 1.2F, .5F);
        PowerCombos.sound(run.level(), run.anchor, SoundEvents.DRIPSTONE_BLOCK_BREAK, 1.2F, .6F);
        CameraShakePayload.sendAround(run.level(), run.anchor, 22, .35F, 10);
    }
}

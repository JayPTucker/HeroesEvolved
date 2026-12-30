package com.jayptucker.heroesevolved.combo;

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
 * Drop Hammer (Matter Assembly and Geokinesis): the engineer throws up a drop hammer over the foe, its plan first, then two
 * posts, a beam and a great ram flying from the hand and snapping in; the geokinetic stamps, the shock runs through the
 * ground and up the posts, the ram shakes loose and drives the foe into the ground; the frame shatters and its Matter
 * flies home.
 *
 * <p>The frame is drawn, never placed: {@link #post}, {@link #top} and {@link #ram} say where it stands, for both halves of
 * the drawing.</p>
 */
public final class DropHammer implements PowerCombos.Combo {
    public static final DropHammer COMBO = new DropHammer();

    /**
     * The plan shows at PLAN; part {@code i} snaps in at {@link #part}; the sheen runs from SHEEN; the stamp lands at DROP
     * and the ram reaches the foe at LAND, rests on it until SHATTER, when the frame flies apart; the Matter is home by HOME.
     */
    public static final int PLAN = 2, PARTS = 5, SHEEN = 20, DROP = 25, LAND = 29, SHATTER = LAND + 3, HOME = LAND + 8,
            TICKS = HOME + 16;
    /** How far apart the posts stand from the foe's sides, and how high over its head the ram hangs. */
    public static final double APART = 1.1, CLEAR = 2.2;

    private DropHammer() {}

    /** When part {@code i} snaps in: the two posts, the beam, the ram, the ram's cap. */
    public static int part(int i) { return 7 + i * 3; }

    /**
     * The way across the frame: half way between the engineer's line to the foe and square to it, so the engineer, the
     * combo camera (square to the pair) and anyone watching from the side all see it three-quarters on, never edge on.
     */
    public static Vec3 across(Vec3 feet, Vec3 engineer) {
        Vec3 d = feet.subtract(engineer).multiply(1, 0, 1);
        d = d.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : d.normalize();
        return new Vec3(-d.z + d.x, 0, d.x + d.z).normalize();
    }

    /** The ram's half width for a foe this wide. */
    public static double ramHalf(float width) { return Math.max(.6, width * .5 + .2); }

    /** The foot of post {@code side} (-1 or 1). */
    public static Vec3 post(Vec3 feet, Vec3 engineer, float width, int side) {
        return feet.add(across(feet, engineer).scale(side * (ramHalf(width) + APART)));
    }

    /** How high the beam's middle stands over the foe's feet. */
    public static double top(float height) { return height + CLEAR + 1.3; }

    /** The ram's middle at {@code t}: hung under the beam, then falling, the last stretch fast, onto the foe's head. */
    public static Vec3 ram(Vec3 feet, float height, float t) {
        double hung = top(height) - .25 - .6, hit = height + .55;
        if (t <= DROP) return feet.add(0, hung, 0);
        float u = Mth.clamp((t - DROP) / (float) (LAND - DROP), 0, 1);
        return feet.add(0, Mth.lerp(u * u, hung, hit), 0);
    }

    @Override public String id() { return "drop_hammer"; }
    @Override public ResourceLocation first() { return ModAbilities.MATTER_ASSEMBLY_ID; }
    @Override public ResourceLocation second() { return ModAbilities.PHASING_ID; }
    @Override public int ticks() { return TICKS; }
    @Override public int landAt() { return LAND; }
    @Override public double rise() { return 6; }

    @Override public void start(Run run) {
        ServerPlayer engineer = run.first, earth = run.second;
        ArmPosePayload.show(engineer, ArmPose.MATTER_FORM, 8);
        int foe = run.target.getId();
        // Both halves are told where the engineer stood: the frame is square to that line. It stands on the ground, under
        // a foe hovering a little way up too, tall enough for the ram to clear it.
        PowerCombos.show(run.level(), Piece.COMBO_HAMMER_FRAME, run.ground, engineer.position(), run.tall(), engineer, foe);
        PowerCombos.show(run.level(), Piece.COMBO_HAMMER_SHOCK, run.ground, engineer.position(), run.tall(), earth, foe);
        PowerCombos.sound(run.level(), engineer.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 1F, 1.2F);
    }

    @Override public void tick(Run run) {
        int age = run.age();
        if (age == 8) ArmPosePayload.show(run.first, ArmPose.MATTER_RAISE, SHEEN - 8);
        for (int i = 0; i < PARTS; i++)
            if (age == part(i)) {
                PowerCombos.sound(run.level(), run.anchor.add(0, 2, 0), SoundEvents.AMETHYST_BLOCK_PLACE, 1.2F, .7F + i * .1F);
                PowerCombos.sound(run.level(), run.anchor.add(0, 2, 0), SoundEvents.CHAIN_PLACE, .8F, .6F);
            }
        if (age == SHEEN) PowerCombos.sound(run.level(), run.anchor, SoundEvents.AMETHYST_BLOCK_CHIME, 1.2F, 1F);
        if (age == DROP - 3) ArmPosePayload.show(run.second, ArmPose.QUAKE_ROOT, 12);
        if (age == DROP) {
            PowerCombos.sound(run.level(), run.second.position(), SoundEvents.GENERIC_EXPLODE.value(), .7F, .6F);
            PowerCombos.sound(run.level(), run.anchor.add(0, 3, 0), SoundEvents.CHAIN_BREAK, 1.3F, .6F);
            CameraShakePayload.sendAround(run.level(), run.anchor, 16, .2F, 6);
        }
        if (age == HOME - 4) ArmPosePayload.show(run.first, ArmPose.MATTER_CALL, 10);
        if (age == HOME) PowerCombos.sound(run.level(), run.first.position(), SoundEvents.AMETHYST_BLOCK_CHIME, 1F, 1.4F);
    }

    @Override public void land(Run run) {
        ServerPlayer engineer = run.first, earth = run.second;
        // The ram is the engineer's, the shock that drove it the geokinetic's.
        PowerCombos.strike(run, engineer, damage -> {
            StyleHits.hurt(engineer, run.target, damage * .55F);
            run.target.invulnerableTime = 0; // two hits on one tick: both land whole
            StyleHits.hurt(earth, run.target, damage * .45F);
        });
        PowerCombos.splash(run, earth, (other, damage) -> StyleHits.hurt(earth, other, damage));
        PowerCombos.sound(run.level(), run.anchor, SoundEvents.ANVIL_LAND, 1.2F, .5F);
        PowerCombos.sound(run.level(), run.anchor, SoundEvents.AMETHYST_CLUSTER_BREAK, 1.4F, .6F);
        PowerCombos.sound(run.level(), run.anchor, SoundEvents.GENERIC_EXPLODE.value(), .8F, .8F);
        CameraShakePayload.sendAround(run.level(), run.anchor, 22, .35F, 9);
    }
}

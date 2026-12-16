package com.jayptucker.heroesevolved.combo;

import com.jayptucker.heroesevolved.ability.PowerDamage;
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
import net.minecraft.world.phys.Vec3;

/**
 * War Horn (Power Amplification and Sonic Resonance; pitched as Feedback, too near the amplifier's own Ultimate, Feedback
 * Loop): the amplifier throws rings of red lightning out in a line in front of the sonic, each wider than the last, a horn
 * flaring toward the foe, and arcs jump between them. The sonic cries down it; at every ring the cry flares, wider and
 * louder, and it comes out of the last as a wall of sound that hits the foe.
 *
 * <p>The rings are drawn by {@code AmpArt}, the cry by {@code SonicArt}, from the shape and beats here: the horn runs from
 * {@link #from} (the sonic's mouth) toward {@link #to} (the foe's chest), ring {@code i} at {@link #ring} with
 * {@link #radius}; it leaves the hand at {@link #leaves} and the cry passes it at {@link #passes}.</p>
 */
public final class WarHorn implements PowerCombos.Combo {
    public static final WarHorn COMBO = new WarHorn();

    /**
     * RINGS rings leave the hand one every EVERY ticks from FIRST, each landing FLY ticks later, all in by BUILT. The cry
     * leaves the mouth at CRY and passes a ring every STEP ticks; it hits the foe as a wall at LAND.
     */
    public static final int RINGS = 5, FIRST = 1, EVERY = 2, FLY = 4, BUILT = FIRST + (RINGS - 1) * EVERY + FLY + 1,
            CRY = BUILT + 4, STEP = 2, LAND = CRY + 1 + (RINGS - 1) * STEP + 3, TICKS = LAND + 18;

    private WarHorn() {}

    /** The horn's narrow end: the sonic's mouth, for a sonic standing at {@code sonic}. */
    public static Vec3 from(Vec3 sonic) { return sonic.add(0, 1.45, 0); }

    /** Where the horn points: the foe's chest, for a foe {@code height} tall at {@code feet}. */
    public static Vec3 to(Vec3 feet, float height) { return feet.add(0, Math.min(height * .55, 2.4), 0); }

    /** Ring {@code i}'s middle: spread along the line from the mouth, stopping well short of the foe. */
    public static Vec3 ring(Vec3 from, Vec3 to, int i) {
        Vec3 line = to.subtract(from);
        double length = line.length(), reach = Math.max(1.6, Math.min(length - 1.4, 4.2));
        double along = .7 + (reach - .7) * i / (RINGS - 1);
        return from.add(line.scale(along / Math.max(1e-3, length)));
    }

    /** Ring {@code i}'s radius: the horn flares toward the foe. */
    public static float radius(int i) { return .3F + .2F * i; }

    /** The tick ring {@code i} leaves the amplifier's hand. */
    public static int leaves(int i) { return FIRST + i * EVERY; }

    /** The tick ring {@code i} snaps into place. */
    public static int lands(int i) { return leaves(i) + FLY; }

    /** The tick the cry passes ring {@code i}. */
    public static int passes(int i) { return CRY + 1 + i * STEP; }

    @Override public String id() { return "war_horn"; }
    @Override public ResourceLocation first() { return ModAbilities.AMPLIFICATION_ID; }
    @Override public ResourceLocation second() { return ModAbilities.SONIC_RESONANCE_ID; }
    @Override public int ticks() { return TICKS; }
    @Override public int landAt() { return LAND; }

    @Override public void start(Run run) {
        ServerPlayer amp = run.first, sonic = run.second;
        ArmPosePayload.show(amp, ArmPose.AMP_THROW, BUILT);
        ArmPosePayload.show(sonic, ArmPose.SONIC_HUM, CRY - 2);
        int foe = run.target.getId();
        // Both halves carry the sonic's feet, so both draw the horn on the same line.
        PowerCombos.show(run.level(), Piece.COMBO_HORN_RINGS, run.anchor, sonic.position(), run.height(), amp, foe);
        PowerCombos.show(run.level(), Piece.COMBO_HORN_CRY, run.anchor, sonic.position(), run.height(), sonic, foe);
        PowerCombos.sound(run.level(), amp.position(), SoundEvents.BEACON_POWER_SELECT, .6F, 1.4F);
    }

    @Override public void tick(Run run) {
        int age = run.age();
        Vec3 mouth = from(run.second.position());
        for (int i = 0; i < RINGS; i++) {
            Vec3 at = ring(mouth, to(run.anchor, run.height()), i);
            if (age == lands(i)) PowerCombos.sound(run.level(), at, ModSounds.ELECTRO_ZAP.get(), .5F, 1.2F + i * .1F);
            // Each ring the cry passes, a step louder and higher.
            if (age == passes(i)) {
                PowerCombos.sound(run.level(), at, SoundEvents.AMETHYST_BLOCK_RESONATE, .7F + i * .2F, .7F + i * .2F);
                PowerCombos.sound(run.level(), at, ModSounds.SONIC_BURST.get(), .3F + i * .15F, 1.4F - i * .1F);
            }
        }
        if (age == BUILT) ArmPosePayload.show(run.first, ArmPose.AMP_PALM, LAND - BUILT + 4);
        if (age == CRY - 2) ArmPosePayload.show(run.second, ArmPose.SONIC_CRY, 14);
        if (age == CRY) PowerCombos.sound(run.level(), mouth, ModSounds.SONIC_CRY.get(), 1.2F, 1.1F);
    }

    @Override public void land(Run run) {
        ServerPlayer amp = run.first, sonic = run.second;
        // The wall of sound (the sonic's) and the lightning it carried out of the rings (the amplifier's).
        PowerCombos.strike(run, sonic, damage -> {
            SonicService.hit(sonic, run.target, damage * .65F);
            run.target.invulnerableTime = 0; // two hits on one tick: both land whole
            StyleHits.hurt(run.target, PowerDamage.of(amp), damage * .35F);
        });
        PowerCombos.splash(run, sonic, (other, damage) -> SonicService.hit(sonic, other, damage));
        PowerCombos.sound(run.level(), run.foe(), ModSounds.SONIC_SCREAM.get(), 1.4F, .8F);
        PowerCombos.sound(run.level(), run.foe(), SoundEvents.WARDEN_SONIC_BOOM, .9F, 1.2F);
        PowerCombos.sound(run.level(), run.foe(), SoundEvents.LIGHTNING_BOLT_IMPACT, .8F, 1.4F);
        CameraShakePayload.sendAround(run.level(), run.foe(), 24, .3F, 8);
    }
}

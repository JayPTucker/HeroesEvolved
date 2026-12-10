package com.jayptucker.heroesevolved.combo;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.PowerCombos;
import com.jayptucker.heroesevolved.combat.PowerCombos.Run;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.cryo.CryoService;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.vibe.RiftFall;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Snowslide (Vibe and Cryokinesis; id {@code avalanche}, its first name, kept so cooldowns and balance match): Vibe throws both arms at the sky and tears a breach open high over the foe, onto a
 * snowfield somewhere else; the cryokinetic sends frost up into it and freezes the far slope loose, then snaps both
 * palms down, and the slope comes down through the breach: snow and blocks of ice pour onto the foe and bury it, and the
 * breach slams shut.
 *
 * <p>The breach is drawn by {@code VibeArt}, the frost, the torrent and the burial by {@code CryoArt}, on these beats;
 * {@link #breach}, {@link #fallen} and {@link #MOUTH} place them for both.</p>
 */
public final class Snowslide implements PowerCombos.Combo {
    public static final Snowslide COMBO = new Snowslide();

    /**
     * The breach is open by OPEN; frost climbs into it from FROST and the far slope is loose by LOOSE; the snow pours from
     * POUR (when Vibe's arms are dragged down: Rift Fall's gesture, started {@link RiftFall#WARNING} ticks before) and
     * buries the foe at LAND; the breach shuts at SHUT.
     */
    public static final int OPEN = 10, FROST = 10, LOOSE = 20, POUR = 23, LAND = 30, SHUT = 38, TICKS = 58;
    /** How high over the foe's feet the breach opens, and its half-width. */
    public static final double SKY = 7.5;
    public static final float MOUTH = 2.1F;
    /** How long a buried foe is slowed, and how much. */
    public static final int BURIED = 60, BURIED_LEVEL = 3;

    private Snowslide() {}

    /** The breach's middle, over a foe at {@code feet}. */
    public static Vec3 breach(Vec3 feet) { return feet.add(0, SKY, 0); }

    /** How far down from the breach the front of the snow has come at {@code t}: 0 before it pours, 1 on the foe at LAND. */
    public static float fallen(float t) {
        float k = Math.clamp((t - POUR) / (LAND - POUR), 0, 1);
        return k * k;
    }

    @Override public String id() { return "avalanche"; }
    @Override public ResourceLocation first() { return ModAbilities.VIBE_ID; }
    @Override public ResourceLocation second() { return ModAbilities.CRYOKINESIS_ID; }
    @Override public int ticks() { return TICKS; }
    @Override public int landAt() { return LAND; }
    /** The breach overhead, and the snow under it. */
    @Override public double rise() { return SKY + 1; }

    @Override public void start(Run run) {
        ServerPlayer cryo = run.second;
        ArmPosePayload.show(cryo, ArmPose.CRYO_SCULPT, POUR - 2);
        float height = run.height();
        PowerCombos.show(run, Piece.COMBO_AVALANCHE_BREACH, Piece.COMBO_AVALANCHE_SNOW, height);
        PowerCombos.sound(run.level(), breach(run.anchor), ModSounds.VIBE_BREACH.get(), 1.4F, .8F);
    }

    @Override public void tick(Run run) {
        int age = run.age();
        Vec3 sky = breach(run.anchor);
        // Rift Fall's gesture: arms up tearing the sky, dragged down RiftFall.WARNING ticks in, as the snow pours.
        if (age == POUR - RiftFall.WARNING) ArmPosePayload.show(run.first, ArmPose.VIBE_RIFT, RiftFall.WARNING + 10);
        if (age == FROST) PowerCombos.sound(run.level(), sky, SoundEvents.POWDER_SNOW_STEP, 1.4F, .6F);
        if (age > FROST && age < LOOSE && age % 3 == 0) PowerCombos.sound(run.level(), sky, SoundEvents.GLASS_STEP, 1F, .6F + age * .03F);
        if (age == LOOSE) PowerCombos.sound(run.level(), sky, SoundEvents.GLASS_HIT, 1.6F, .5F);
        if (age == POUR - 2) ArmPosePayload.show(run.second, ArmPose.CRYO_SNAP, 14);
        if (age >= POUR && age < LAND && age % 2 == 0) {
            PowerCombos.sound(run.level(), sky.lerp(run.anchor, fallen(age)), SoundEvents.POWDER_SNOW_FALL, 1.8F, .5F + age % 4 * .05F);
            if (age % 4 == 0) PowerCombos.sound(run.level(), run.anchor, SoundEvents.SNOW_BREAK, 1.6F, .5F);
        }
        if (age == SHUT) PowerCombos.sound(run.level(), sky, ModSounds.VIBE_SHUT.get(), 1.4F, .8F);
    }

    @Override public void land(Run run) {
        ServerPlayer vibe = run.first, cryo = run.second;
        // The weight of the snow (the breach's) and the cold in it (the cryokinetic's).
        PowerCombos.strike(run, cryo, damage -> {
            StyleHits.hurt(vibe, run.target, damage * .55F);
            run.target.invulnerableTime = 0; // two hits on one tick: both land whole
            CryoService.shatterHit(cryo, run.target, damage * .45F);
        });
        bury(run.target, cryo);
        PowerCombos.splash(run, vibe, (other, damage) -> {
            StyleHits.hurt(vibe, other, damage);
            bury(other, cryo);
        });
        PowerCombos.sound(run.level(), run.foe(), SoundEvents.SNOW_BREAK, 2F, .4F);
        PowerCombos.sound(run.level(), run.foe(), SoundEvents.GENERIC_EXPLODE.value(), .7F, .6F);
        CameraShakePayload.sendAround(run.level(), run.foe(), 32, .38F, 12);
    }

    /** Snow up to the chest: slowed while it digs out, and cold. */
    private static void bury(LivingEntity body, ServerPlayer cryo) {
        if (!body.isAlive()) return;
        body.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, BURIED, BURIED_LEVEL), cryo);
        CryoService.chill(body, 40, cryo);
    }
}

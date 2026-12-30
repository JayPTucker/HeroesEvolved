package com.jayptucker.heroesevolved.mimicry;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * What everyone sees of an empath at work (drawn by the client's {@code MimicArt}). A power's colour index rides in the
 * piece's scale: its whole part is the index, an attunement's progress is the fraction, and a touch adds 32.
 */
public final class MimicVisuals {
    static final int TOUCH = 32;
    /** Added to an imprint's scale for the quiet take: a soft gold glow instead of the colour bloom. */
    static final float SUBTLE = .5F;
    /** From this Power Level a deliberate keep (a touch, a pick, a recall) blooms in the power's colour. */
    static final int FULL_LEVEL = 10;

    private MimicVisuals() {}

    static Vec3 chest(LivingEntity entity) { return entity.position().add(0, entity.getBbHeight() * .62, 0); }

    /** Gold threads drawing tight between the mimic and someone with a power, as attunement builds. */
    static void attuning(ServerPlayer mimic, LivingEntity source, ResourceLocation power, float progress) {
        float scale = MimicColors.index(power.getPath()) + Math.clamp(progress, 0, .95F);
        SetPiecePayload.send(mimic.serverLevel(), Piece.MIMIC_ATTUNE, chest(source), chest(mimic), scale, mimic);
        mimic.serverLevel().playSound(null, mimic.blockPosition(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS,
                .25F + .35F * progress, 1.3F + .4F * progress);
    }

    /**
     * The moment a set is taken. Usually quiet: a soft gold glow on the mimic and a soft chime, since being near
     * someone takes their set again and again. From {@link #FULL_LEVEL} a deliberate keep (a touch, a pick, a recall)
     * still sends a pulse down the thread and blooms in the power's colour.
     */
    static void imprint(ServerPlayer mimic, LivingEntity source, ResourceLocation power, boolean touched) {
        boolean full = touched && com.jayptucker.heroesevolved.progression.PlayerProgressionService.getPowerLevel(mimic) >= FULL_LEVEL;
        float scale = MimicColors.index(power.getPath()) + (touched ? TOUCH : 0) + (full ? 0 : SUBTLE);
        SetPiecePayload.send(mimic.serverLevel(), Piece.MIMIC_IMPRINT, chest(source), chest(mimic), scale, mimic);
        if (touched) ArmPosePayload.show(mimic, ArmPose.MIMIC_TOUCH, 12);
        mimic.serverLevel().playSound(null, mimic.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS,
                full ? IMPRINT_DING_FULL : IMPRINT_DING, .7F);
        mimic.serverLevel().playSound(null, mimic.blockPosition(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS,
                full ? .4F : .2F, 1.6F);
    }

    /** The take's chime (vanilla's amethyst resonance; it was played at 1). */
    static final float IMPRINT_DING = .2F, IMPRINT_DING_FULL = .45F;

    /** Switching sets: the old colour drawn in to the chest, the new one opening out from it. */
    public static void shift(ServerPlayer mimic, ResourceLocation power) {
        SetPiecePayload.send(mimic.serverLevel(), Piece.MIMIC_SHIFT, chest(mimic), chest(mimic),
                MimicColors.index(power.getPath()), mimic);
        ArmPosePayload.show(mimic, ArmPose.MIMIC_SHIFT, 12);
        mimic.serverLevel().playSound(null, mimic.blockPosition(), SoundEvents.AMETHYST_CLUSTER_STEP, SoundSource.PLAYERS, 1, 1.4F);
        mimic.serverLevel().playSound(null, mimic.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, .5F, 1.8F);
    }

    /** What was in {@code from} coming out of them and into the mimic, by the yard: one of several, all of it gold. */
    public static void drains(ServerPlayer mimic, LivingEntity from, int order) {
        SetPiecePayload.sendSeeded(mimic.serverLevel(), Piece.MIMIC_ABSORB, chest(from), chest(mimic), order, mimic, 0, -1);
    }
}

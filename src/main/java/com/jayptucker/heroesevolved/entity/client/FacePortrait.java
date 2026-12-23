package com.jayptucker.heroesevolved.entity.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.LivingEntity;

/**
 * A renderer that draws its own speaker's face for the dialogue box's portrait ({@code gui/screen/DialogueScreen}). The
 * box frames a person: a bust a little above half their height, or the head of a {@code HeadedModel}. A creature built
 * any other way shows it something else (the Wither, ten blocks tall, showed the star in its ribs), so its renderer
 * implements this and says where its face is.
 */
public interface FacePortrait<T extends LivingEntity> {
    /**
     * Draws {@code speaker}'s face into a frame one unit square with the origin at its middle: y down, looking out along
     * -z, as models are built. Whatever goes past the frame is cut off. The box has already turned it toward the line
     * and lit it.
     *
     * @param age ticks the box has been open, with the frame's part of a tick: for breathing and swaying
     */
    void renderFace(T speaker, float age, PoseStack poses, MultiBufferSource buffers);
}

package com.jayptucker.heroesevolved.client;

import com.mojang.blaze3d.vertex.PoseStack;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Every player model (through {@code mixin/PlayerModelMixin}): how the body it is drawing right now is bent, or null for
 * an upright one. Layers that hang from the model's root instead of a part (capes, elytra) read it to follow the torso.
 */
public interface LeaningModel {
    /** The torso's turn about {@code hips}, and how far everything above the legs has moved, in model pixels. */
    record Lean(Quaternionf torso, Vector3f hips, Vector3f moved) {
        /** Moves a layer drawn at the model's root with the torso. */
        public void apply(PoseStack stack) {
            stack.translate((hips.x + moved.x) / 16, (hips.y + moved.y) / 16, (hips.z + moved.z) / 16);
            stack.mulPose(torso);
            stack.translate(-hips.x / 16, -hips.y / 16, -hips.z / 16);
        }
    }

    Lean heroes$lean();

    void heroes$lean(Lean lean);

    /** Whether its arms are the slim ones. */
    boolean heroes$slim();

    /** Whether this model has ever been bent: from then on, it is put back before every pose. */
    boolean heroes$bent();
}

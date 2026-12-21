package com.jayptucker.heroesevolved.entity.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.core.Direction;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;

/**
 * A leg that bends at the knee: the skin's own leg cut at its middle into a thigh and a shin, each 6 pixels long, the
 * shin hinged at the knee's centre. The thigh is the top half of the texture with its cut face left open; the shin
 * takes its four sides from the lower rows and its sole from the leg's sole, and is a hair narrower so the thigh's
 * sides win where the two overlap in the bend. A vanilla player model has no knees, so a kneel on straight legs read as
 * a lunge (the Last Day's Peter, December 2026) or as a leg held straight out (Sylar's last words, December 21, 2026).
 * Drawn in place of the straight leg ({@code StoryActorRenderer}, {@code SylarRenderer}): hide the leg and its trousers,
 * draw the model, then {@link #render} with the leg's own angles.
 */
public final class KneeLeg {
    /** The right and left legs' boxes on a 64 by 64 player skin, with their trouser layers. */
    public static KneeLeg right() { return new KneeLeg(0, 16, 0, 32); }
    public static KneeLeg left() { return new KneeLeg(16, 48, 0, 48); }

    private final ModelPart thigh, shin, pantsThigh, pantsShin;

    /** The leg's box at ({@code u}, {@code v}) on the 64 by 64 skin, its trouser layer at ({@code pu}, {@code pv}). */
    public KneeLeg(int u, int v, int pu, int pv) {
        shin = shin(u, v, 0);
        thigh = thigh(u, v, 0, shin);
        pantsShin = shin(pu, pv, .25F);
        pantsThigh = thigh(pu, pv, .25F, pantsShin);
    }

    private static ModelPart thigh(int u, int v, float grow, ModelPart shin) {
        var cube = new ModelPart.Cube(u, v, -2, 0, -2, 4, 6, 4, grow, grow, grow, false, 64, 64,
                EnumSet.complementOf(EnumSet.of(Direction.UP)));
        return new ModelPart(List.of(cube), Map.of("shin", shin));
    }

    private static ModelPart shin(int u, int v, float grow) {
        float side = grow - .01F;
        var sides = new ModelPart.Cube(u, v + 6, -2, 0, -2, 4, 6, 4, side, grow, side, false, 64, 64,
                EnumSet.of(Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST));
        var sole = new ModelPart.Cube(u, v, -2, 6, -2, 4, 0, 4, side, grow, side, false, 64, 64, EnumSet.of(Direction.UP));
        ModelPart part = new ModelPart(List.of(sides, sole), Map.of());
        part.setPos(0, 6, 0);
        return part;
    }

    /** The leg as {@code leg} and {@code pants} stand, its shin folded {@code fold} radians back at the knee. */
    public void render(ModelPart leg, ModelPart pants, float fold, PoseStack pose, VertexConsumer buffer, int light, int overlay, int color) {
        thigh.copyFrom(leg);
        shin.xRot = fold;
        thigh.render(pose, buffer, light, overlay, color);
        pantsThigh.copyFrom(pants);
        pantsShin.xRot = fold;
        pantsThigh.render(pose, buffer, light, overlay, color);
    }
}

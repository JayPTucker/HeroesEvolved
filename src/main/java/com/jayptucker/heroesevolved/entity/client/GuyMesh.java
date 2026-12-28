package com.jayptucker.heroesevolved.entity.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.guynorman.GuyBlade;
import com.jayptucker.heroesevolved.guynorman.GuyPose;
import com.jayptucker.heroesevolved.guynorman.GuyRig;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3d;

import java.util.HashMap;
import java.util.Map;

/**
 * The shape of Guynorman as the arm has him (tools/generate-guynorman.py writes it), and how it is put on the bones {@link GuyRig} works out.
 * Three sheets: his body, in the light of the place; over it what of it is lit from inside, which no shadow falls on; and all of him in grey, for
 * whatever of him is one colour for a while: a blade that is lit, a fist in stopped time.
 */
public final class GuyMesh {
    private static final ResourceLocation SHAPE = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "models/guynorman_changed.json"),
            BODY = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "textures/entity/guynorman_changed.png"),
            LIGHT = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "textures/entity/guynorman_changed_light.png"),
            STILL = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "textures/entity/guynorman_changed_still.png");
    /** Stopped time, on him. */
    private static final float[] VIOLET = {.72F, .5F, 1};
    private static final int FULL = 0xF000F0;
    private final Map<String, float[]> parts = new HashMap<>();
    private static GuyMesh loaded;

    private GuyMesh() {}

    static GuyMesh load(ResourceManager from) {
        GuyMesh mesh = new GuyMesh();
        mesh.parts.putAll(BoneMesh.load(from, SHAPE));
        return loaded = mesh;
    }
    /** The one the renderer loaded last, for what draws a piece of him by itself (his blades in the ground). */
    public static GuyMesh get() { return loaded == null ? new GuyMesh() : loaded; }

    /**
     * All of him.
     *
     * @param poses at his feet, turned with him: his left +x, up +y, ahead of him +z, a block long each
     * @param gone  the blades that are broken off
     * @param shut  his eyes are
     */
    void draw(PoseStack poses, MultiBufferSource buffers, GuyPose pose, int gone, boolean shut, int light, int overlay) {
        Map<GuyRig.Bone, GuyRig.Placed> bones = GuyRig.bones(pose);
        VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(BODY));
        for (Map.Entry<GuyRig.Bone, GuyRig.Placed> bone : bones.entrySet()) BoneMesh.put(poses.last(), out, part(bone.getKey(), gone), bone.getValue(), 1, 1, 1, 1, light, overlay);
        if (shut) BoneMesh.put(poses.last(), out, parts.get("lids"), bones.get(GuyRig.Bone.HEAD), 1, 1, 1, 1, light, overlay);
        double glow = Math.clamp(pose.glow(), 0, 1);
        float lit = (float) (glow * (.35 + .65 * glow) + (1 - glow) * .12);
        VertexConsumer over = buffers.getBuffer(RenderType.entityTranslucentEmissive(LIGHT));
        for (Map.Entry<GuyRig.Bone, GuyRig.Placed> bone : bones.entrySet())
            if (bone.getKey().blade() == null) BoneMesh.put(poses.last(), over, part(bone.getKey(), gone), bone.getValue(), lit, lit, lit, 1, FULL, OverlayTexture.NO_OVERLAY);
        // What of him is all one colour: a blade that is lit, or the whole of him held in time.
        VertexConsumer one = buffers.getBuffer(RenderType.entityTranslucentEmissive(STILL));
        float still = (float) Math.clamp(pose.still(), 0, .9);
        for (Map.Entry<GuyRig.Bone, GuyRig.Placed> bone : bones.entrySet()) {
            GuyBlade blade = bone.getKey().blade();
            float on = blade == null || blade.in(gone) ? 0 : (float) Math.clamp(pose.lit(blade), 0, .92);
            if (on > .01F) BoneMesh.put(poses.last(), one, parts.get(bone.getKey().mesh), bone.getValue(), blade.red(), blade.green(), blade.blue(), on, FULL, OverlayTexture.NO_OVERLAY);
            else if (still > .01F) BoneMesh.put(poses.last(), one, part(bone.getKey(), gone), bone.getValue(), VIOLET[0], VIOLET[1], VIOLET[2], still, FULL, OverlayTexture.NO_OVERLAY);
        }
    }
    private float[] part(GuyRig.Bone bone, int gone) {
        GuyBlade blade = bone.blade();
        return parts.get(blade != null && blade.in(gone) ? bone.mesh + "Stump" : bone.mesh);
    }

    /** One of his blades by itself: its foot at {@code foot} (where {@code poses} are blocks), up its length along {@code up}, lit from 0 to 1. */
    public void blade(PoseStack poses, MultiBufferSource buffers, GuyBlade blade, Vec3 foot, Vec3 up, double lit, double spin, double size, int light) {
        Vec3 y = up.normalize(), u = (Math.abs(y.y) > .95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).cross(y).normalize(), v = u.cross(y);
        Vec3 x = u.scale(Math.cos(spin)).add(v.scale(Math.sin(spin))), z = x.cross(y);
        GuyRig.Placed at = new GuyRig.Placed(new Matrix3d(x.x, x.y, x.z, y.x, y.y, y.z, z.x, z.y, z.z).scale(size), foot.scale(16));
        float[] part = parts.get(GuyRig.Bone.of(blade).mesh);
        BoneMesh.put(poses.last(), buffers.getBuffer(RenderType.entityCutoutNoCull(BODY)), part, at, 1, 1, 1, 1, light, OverlayTexture.NO_OVERLAY);
        float on = (float) Math.clamp(lit, 0, .92);
        if (on > .01F) BoneMesh.put(poses.last(), buffers.getBuffer(RenderType.entityTranslucentEmissive(STILL)), part, at, blade.red(), blade.green(), blade.blue(), on, FULL, OverlayTexture.NO_OVERLAY);
    }

    private static final GuyRig.Bone[] FIST = {GuyRig.Bone.HAND, GuyRig.Bone.THUMB, GuyRig.Bone.FINGER_0, GuyRig.Bone.FINGER_1, GuyRig.Bone.FINGER_2, GuyRig.Bone.TIP_0, GuyRig.Bone.TIP_1, GuyRig.Bone.TIP_2};
    /** His fist by itself, in stopped time: closed, at {@code at} (where {@code poses} are blocks, turned with him), as big as his arm is. */
    public void fist(PoseStack poses, MultiBufferSource buffers, Vec3 at, double size, float alpha) {
        Map<GuyRig.Bone, GuyRig.Placed> bones = GuyRig.bones(GuyPose.rest().size(size).curl(1));
        Vec3 hand = bones.get(GuyRig.Bone.HAND).at(), to = at.scale(16);
        VertexConsumer out = buffers.getBuffer(RenderType.entityTranslucentEmissive(STILL));
        for (GuyRig.Bone bone : FIST) {
            GuyRig.Placed was = bones.get(bone);
            BoneMesh.put(poses.last(), out, parts.get(bone.mesh), new GuyRig.Placed(was.turn(), was.at().subtract(hand).add(to)), .69F, .447F, 1, alpha, FULL, OverlayTexture.NO_OVERLAY);
        }
    }
}

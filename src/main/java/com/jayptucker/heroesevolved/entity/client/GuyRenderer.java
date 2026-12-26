package com.jayptucker.heroesevolved.entity.client;

import com.jayptucker.heroesevolved.client.effects.intro.MomentFilm;
import com.jayptucker.heroesevolved.client.reborn.BedsideArt;
import com.jayptucker.heroesevolved.client.reborn.NightFilm;
import com.jayptucker.heroesevolved.guynorman.GuyAct;
import com.jayptucker.heroesevolved.guynorman.GuyEntity;
import com.jayptucker.heroesevolved.guynorman.GuyLook;
import com.jayptucker.heroesevolved.guynorman.GuyPose;
import com.jayptucker.heroesevolved.guynorman.GuyThing;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/**
 * Guynorman as the arm has him. How he stands is {@code GuyMotion}'s, which the server reads as well, so his fist is where the blow is. What
 * a screen adds is only the way out of one thing and into the next: a new move takes him from wherever he was drawn last.
 */
public final class GuyRenderer extends EntityRenderer<GuyEntity> {
    private static final ResourceLocation BODY = ResourceLocation.fromNamespaceAndPath("heroesevolved", "textures/entity/guynorman_changed.png");
    private static final double INTO = 5;
    private final GuyMesh mesh;

    public GuyRenderer(EntityRendererProvider.Context context) {
        super(context);
        mesh = GuyMesh.load(context.getResourceManager());
        shadowRadius = 1.7F;
        shadowStrength = .8F;
    }

    /** What a screen remembers of him: how he was last drawn, and how he stood when he began what he is doing now. */
    public static final class Seen {
        private int count = -1;
        private double from;
        private GuyPose last, was;
    }

    /** How he stands in the frame being drawn, his feet at {@code at}: for his own art too. */
    public static GuyPose pose(GuyEntity him, float partial, Vec3 at) {
        GuyPose now = him.pose(partial, at);
        Seen seen = him.seen instanceof Seen s ? s : new Seen();
        him.seen = seen;
        double clock = him.tickCount + (double) partial;
        if (seen.count != him.count()) {
            seen.was = seen.count < 0 ? null : seen.last;
            seen.from = clock;
            seen.count = him.count();
        }
        double k = Math.clamp((clock - seen.from) / INTO, 0, 1);
        if (seen.was != null && k < 1) now = GuyPose.mix(seen.was, now, k * k * (3 - 2 * k));
        return seen.last = now;
    }

    /** Whether he is out of the picture: a film has one of its own ({@code GuyFight.aside}), or doesn't want him. (No living entity's renderer draws him, so nobody else asks.) */
    public static boolean unseen(GuyEntity him) { return him.isInvisible() || MomentFilm.hides(him); }

    @Override public void render(GuyEntity him, float yaw, float partial, PoseStack poses, MultiBufferSource buffers, int light) {
        if (unseen(him)) return;
        Vec3 at = him.getPosition(partial);
        poses.pushPose();
        poses.mulPose(Axis.YP.rotationDegrees(-him.facing(partial)));
        mesh.draw(poses, buffers, pose(him, partial, at), him.gone(), him.asleep(partial), light, OverlayTexture.pack(0, him.hurtTime > 0));
        poses.popPose();
        if (him.played == null && him.act() == GuyAct.SLEEPS) BedsideArt.draw(him, at, partial, poses, buffers, light);
        // His own fist where he struck, and his blades in the ground.
        double now = him.level().getGameTime() + (double) partial;
        for (GuyThing thing : him.things()) {
            for (GuyLook.Fist fist : GuyLook.fists(him, thing, now)) {
                poses.pushPose();
                Vec3 to = fist.at().subtract(at);
                poses.translate(to.x, to.y, to.z);
                poses.mulPose(Axis.YP.rotationDegrees(-thing.yaw()));
                mesh.fist(poses, buffers, Vec3.ZERO, fist.size(), fist.alpha());
                poses.popPose();
            }
            for (GuyLook.Stands blade : GuyLook.blades(him, thing, now)) {
                int lit = LevelRenderer.getLightColor(him.level(), BlockPos.containing(blade.foot().add(0, 1, 0)));
                mesh.blade(poses, buffers, blade.kind(), blade.foot().subtract(at), blade.up(), blade.lit(), blade.spin(), blade.size(), lit);
            }
        }
        super.render(him, yaw, partial, poses, buffers, light);
    }
    /** There is light in him: on the darkest night he can be seen coming. */
    @Override protected int getBlockLightLevel(GuyEntity him, BlockPos at) { return NightFilm.unlit(him) ? 0 : Math.max(9, super.getBlockLightLevel(him, at)); }
    @Override public ResourceLocation getTextureLocation(GuyEntity him) { return BODY; }
}

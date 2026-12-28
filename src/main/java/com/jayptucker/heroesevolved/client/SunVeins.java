package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.compat.iris.IrisLink;
import com.jayptucker.heroesevolved.sunborn.SunbornService;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * Daylight, worn: a Sunborn's veins, lit from the wrists up by how much sun is stored in them. They lie on the skin
 * itself, in each limb's own space, so they bend with the arm in third person and in your own hands. What the Level adds
 * is how far they reach (the elbows, the shoulders, the neck, the temples); Zenith and Sunflight lay a thin gold light
 * over the whole body, and burnt out they are ash.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class SunVeins extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final ResourceLocation WHITE = ResourceLocation.withDefaultNamespace("textures/misc/white.png");
    private static final int LIT = 0xF000F0;
    /** How far up the body light can climb at each growth (u: 0 the wrist, .25 the elbow, .5 the shoulder, .75 the neck, 1 the temple). */
    private static final float[] REACH = {.25F, .5F, .75F, 1};
    /** How far off the skin they lie, in pixels: just outside a sleeve or a jacket (.25) and a hat (.5); outside armour. */
    private static final float SKIN = .31F, HAT = .56F, ARMOUR = 1.12F;

    /** A point on a limb in its own pixels, the way out from it, and how far up the body it is. */
    private record Point(float x, float y, float z, float nx, float nz, float u) {}
    private enum Where { ARM, BODY, HEAD }
    private record Vein(Where where, Point[] points) {}

    /** Written for the right side as {front, up, out, u}, half widths of 2 (arm and body depth) and 4 (the head); the left is the mirror. */
    private static final List<Vein> VEINS = List.of(
            arm(new float[][] {{.4F, -10.6F, 2}, {-.5F, -8, 2}, {.6F, -5, 2}, {-.4F, -2, 2}, {.5F, .6F, 2}, {0, 2, 2}}),
            arm(new float[][] {{2, -10.2F, .5F}, {2, -7.5F, -.6F}, {2, -4.5F, .4F}, {2, -1.5F, -.5F}, {2, 1.4F, .2F}}),
            arm(new float[][] {{.6F, -5, 2}, {1.5F, -3.7F, 2}, {2, -2.9F, 1.4F}, {2, -2.2F, .6F}}),
            arm(new float[][] {{-2, -10, .2F}, {-2, -6, -.5F}, {-2, -2, .4F}, {-2, 1.5F, 0}}),
            // The palm's side, which your own view shows most.
            arm(new float[][] {{-.6F, -9.6F, -2}, {.5F, -7, -2}, {-.4F, -4.4F, -2}, {.3F, -1.8F, -2}}),
            body(new float[][] {{2, 23.4F, 4, .5F}, {2, 23.1F, 2.8F, .58F}, {2, 23.5F, 1.5F, .66F}, {2, 23.9F, .6F, .73F}}),
            body(new float[][] {{2, 23, 3.5F, .55F}, {2, 21.4F, 2.6F, .63F}, {2, 19.4F, 3, .72F}}),
            head(new float[][] {{4, 24.3F, 1, .75F}, {4, 25.4F, 2.4F, .83F}, {4, 26.6F, 3.3F, .9F}, {4, 28.6F, 3.7F, .96F}, {4, 30, 3.2F, 1}}),
            head(new float[][] {{1.5F, 24.3F, 4, .76F}, {.5F, 26.5F, 4, .87F}, {1.4F, 28.6F, 4, .97F}}));

    private static Vein arm(float[][] p) {
        Point[] out = new Point[p.length];
        for (int i = 0; i < p.length; i++) out[i] = point(p[i][0], -p[i][1], p[i][2], 2, .5F * (p[i][1] + 10.6F) / 12.6F);
        return new Vein(Where.ARM, smooth(out));
    }
    private static Vein body(float[][] p) { return trunk(Where.BODY, p, 2); }
    private static Vein head(float[][] p) { return trunk(Where.HEAD, p, 4); }
    private static Vein trunk(Where where, float[][] p, float half) {
        Point[] out = new Point[p.length];
        for (int i = 0; i < p.length; i++) out[i] = point(p[i][0], 24 - p[i][1], p[i][2], half, p[i][3]);
        return new Vein(where, smooth(out));
    }
    /** {@code front} is toward the face (the model's -z); a point on an edge faces out both ways. */
    private static Point point(float front, float y, float out, float half, float u) {
        float nz = Math.abs(front) >= half - .01F ? -Math.signum(front) : 0, nx = Math.abs(out) >= half - .01F && (nz == 0 || half != 2 || out < half + .01F && out > half - .01F) ? Math.signum(out) : 0;
        // On the chest the outward measure runs to 4: only the front face is used there.
        if (nz != 0 && half == 2 && Math.abs(out) > 2.01F) nx = 0;
        float length = Math.max(1, Mth.sqrt(nx * nx + nz * nz));
        return new Point(out, y, -front, nx / length, nz / length, u);
    }
    /** Four steps between each two points, so the light's front moves smoothly. */
    private static Point[] smooth(Point[] p) {
        List<Point> out = new ArrayList<>();
        for (int i = 0; i + 1 < p.length; i++) for (int s = 0; s < 4; s++) {
            float k = s / 4F;
            Point a = p[i], b = p[i + 1];
            out.add(new Point(Mth.lerp(k, a.x, b.x), Mth.lerp(k, a.y, b.y), Mth.lerp(k, a.z, b.z), Mth.lerp(k, a.nx, b.nx), Mth.lerp(k, a.nz, b.nz), Mth.lerp(k, a.u, b.u)));
        }
        out.add(p[p.length - 1]);
        return out.toArray(new Point[0]);
    }

    private final boolean slim;

    private SunVeins(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent, boolean slim) { super(parent); this.slim = slim; }

    @SubscribeEvent
    public static void layers(EntityRenderersEvent.AddLayers event) {
        for (PlayerSkin.Model skin : event.getSkins())
            if (event.getSkin(skin) instanceof PlayerRenderer renderer) renderer.addLayer(new SunVeins(renderer, skin == PlayerSkin.Model.SLIM));
    }

    /** Whether anything is drawn on this player's own hands, so vanilla's empty arm is drawn through us. */
    static boolean shows(AbstractClientPlayer player) {
        ClientReserves.Held held = ClientReserves.get(player.getId(), "sunborn");
        return held != null && (held.shown > .5F || held.spent());
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing, float limbSwingAmount,
                       float partial, float age, float headYaw, float headPitch) {
        ClientReserves.Held held = ClientReserves.get(player.getId(), "sunborn");
        if (held == null || player.isInvisible() || IrisLink.shadowPass()) return;
        PlayerModel<AbstractClientPlayer> model = getParentModel();
        float gold = shell(held, partial);
        boolean chest = !player.getItemBySlot(EquipmentSlot.CHEST).isEmpty(), helm = !player.getItemBySlot(EquipmentSlot.HEAD).isEmpty();
        if (gold > .01F) ElectroChargeField.shell(player, model, slim, pose, buffers.getBuffer(RenderType.eyes(WHITE)), tint(held, partial, gold));
        for (int side = 0; side < 2; side++) {
            float out = side == 0 ? -1 : 1;
            for (Vein vein : VEINS) {
                ModelPart part = switch (vein.where) { case ARM -> side == 0 ? model.rightArm : model.leftArm; case BODY -> model.body; case HEAD -> model.head; };
                if (!part.visible) continue;
                float off = vein.where == Where.HEAD ? helm ? ARMOUR : HAT : chest ? ARMOUR : SKIN;
                vein(pose, buffers, part, vein, out, slim, off, held, partial, 1);
            }
        }
    }

    /** One of your own hands, its pose already set on {@code arm} and {@code pose} where it was drawn. */
    public static void firstPersonArm(PoseStack pose, MultiBufferSource buffers, AbstractClientPlayer player, HumanoidArm side, ModelPart arm, float partial) {
        ClientReserves.Held held = ClientReserves.get(player.getId(), "sunborn");
        if (held == null || IrisLink.shadowPass()) return;
        boolean slim = player.getSkin().model() == PlayerSkin.Model.SLIM;
        for (Vein vein : VEINS) if (vein.where == Where.ARM) vein(pose, buffers, arm, vein, side == HumanoidArm.RIGHT ? -1 : 1, slim, SKIN, held, partial, .8F);
    }

    /** How bright the thin gold light over the whole body is: full in Zenith, less in flight, a little while casting. */
    private static float shell(ClientReserves.Held held, float partial) {
        if (held.spent()) return 0;
        float t = time(partial), breath = .92F + .08F * Mth.sin(t * .17F);
        return Math.max(held.surging() ? .42F * (.85F + .15F * Mth.sin(t * .9F)) : 0, Math.max(.24F * breath * held.eased(SunbornService.FLYING, partial), .15F * held.lit(partial)));
    }
    private static int tint(ClientReserves.Held held, float partial, float k) {
        float burn = held.burn(partial) * (.6F + .4F * Mth.sin(time(partial) * 1.3F));
        return 0xFF000000 | part(k) << 16 | part(k * Mth.lerp(burn, .8F, .5F)) << 8 | part(k * Mth.lerp(burn, .42F, .4F));
    }
    private static int part(float v) { return Math.clamp(Math.round(v * 255), 0, 255); }

    private static float time(float partial) {
        var level = Minecraft.getInstance().level;
        return level == null ? 0 : level.getGameTime() % 24000 + partial;
    }

    private static void vein(PoseStack pose, MultiBufferSource buffers, ModelPart part, Vein vein, float side, boolean slim, float off,
                             ClientReserves.Held held, float partial, float bright) {
        boolean ash = held.spent();
        int g = Math.clamp((int) held.growth, 0, 3);
        float t = time(partial), fill = ash ? REACH[g] : REACH[g] * (held.surging() ? 1 : held.share());
        if (fill <= .004F || vein.points[0].u > fill) return;
        // Beads run up while it fills, and back down toward the hands while a move spends it.
        float flow = held.lit(partial) > .5F && !held.surging() ? -1 : 1, glow = bright * (.8F + .5F * held.lit(partial));
        pose.pushPose();
        part.translateAndRotate(pose);
        PoseStack.Pose at = pose.last();
        int n = vein.points.length;
        Vector3f[] p = new Vector3f[n], across = new Vector3f[n];
        float[] lit = new float[n];
        for (int i = 0; i < n; i++) {
            p[i] = place(vein, vein.points[i], side, slim, off);
            lit[i] = Math.clamp((fill - vein.points[i].u) / .035F, 0, 1);
        }
        for (int i = 0; i < n; i++) {
            Vector3f along = new Vector3f(p[Math.min(n - 1, i + 1)]).sub(p[Math.max(0, i - 1)]);
            across[i] = along.cross(new Vector3f(vein.points[i].nx * side, 0, vein.points[i].nz)).normalize();
        }
        strip(buffers.getBuffer(RenderType.entityTranslucentEmissive(WHITE)), at, p, across, lit, .46F, 0, ash ? 41 : 255, ash ? 41 : 190, ash ? 46 : 70, ash ? .85F : .72F * bright, true);
        if (!ash) {
            VertexConsumer light = buffers.getBuffer(com.jayptucker.heroesevolved.client.effects.EffectShaders.lightning());
            strip(light, at, p, across, lit, .85F, .02F, 255, 176, 66, .42F * glow, false);
            float[] beads = new float[n];
            for (int i = 0; i < n; i++) beads[i] = lit[i] * (.7F + .3F * Mth.sin(vein.points[i].u * 60 - t * .45F * flow));
            strip(light, at, p, across, beads, .3F, .04F, 255, 240, 200, glow, false);
        }
        pose.popPose();
    }

    private static Vector3f place(Vein vein, Point p, float side, boolean slim, float off) {
        float x = p.x;
        if (vein.where == Where.ARM) {
            // An arm's box runs 3 out and 1 in from its pivot; a slim one 2 and 1.
            float half = slim ? 1.5F : 2, centre = slim ? .5F : 1;
            x = centre + p.x * half / 2;
        }
        return new Vector3f((x + p.nx * off) * side / 16, p.y / 16, (p.z + p.nz * off) / 16);
    }

    /** A flat ribbon on the skin, both ways round (these types cull). */
    private static void strip(VertexConsumer out, PoseStack.Pose at, Vector3f[] p, Vector3f[] across, float[] alpha, float width, float lift, int r, int g, int b, float a, boolean entity) {
        float half = width / 32;
        for (int i = 0; i + 1 < p.length; i++) {
            if (alpha[i] <= .004F && alpha[i + 1] <= .004F) continue;
            int from = Math.clamp(Math.round(255 * a * alpha[i]), 0, 255), to = Math.clamp(Math.round(255 * a * alpha[i + 1]), 0, 255);
            for (int way = 0; way < 2; way++) {
                float s = way == 0 ? half : -half;
                corner(out, at, p[i], across[i], s, lift, r, g, b, from, entity); corner(out, at, p[i], across[i], -s, lift, r, g, b, from, entity);
                corner(out, at, p[i + 1], across[i + 1], -s, lift, r, g, b, to, entity); corner(out, at, p[i + 1], across[i + 1], s, lift, r, g, b, to, entity);
            }
        }
    }
    private static void corner(VertexConsumer out, PoseStack.Pose at, Vector3f p, Vector3f across, float s, float lift, int r, int g, int b, int a, boolean entity) {
        // Lifted a hair along the way out, layer over layer, so they never fight for the same depth.
        float k = 1 + lift * .06F;
        out.addVertex(at, p.x * k + across.x * s, p.y + across.y * s, p.z * k + across.z * s).setColor(r, g, b, a);
        if (entity) out.setUv(.5F, .5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LIT).setNormal(at, 0, 1, 0);
    }
}

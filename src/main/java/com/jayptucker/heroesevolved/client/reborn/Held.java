package com.jayptucker.heroesevolved.client.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

/**
 * What a film holds up before its lens, or puts down in front of it: paper, boxes, and the arms that have them, which are the game's own (the user, December 26,
 * 2026: "just make them default minecraft ones and dont ever make them stretch"). Drawn with the world's own people ({@code MomentFilm.Reel#stage}), and lit as
 * the film says ({@link Shade}).
 */
final class Held {
    private Held() {}

    /** A flat thing in the world: its middle, to its right, up it, and out of it toward whoever looks. */
    record Flat(Vec3 at, Vec3 right, Vec3 up, Vec3 out) {
        /** One that goes {@code up}, and looks {@code out} as nearly as that lets it. */
        static Flat of(Vec3 at, Vec3 up, Vec3 out) {
            Vec3 u = up.normalize(), r = u.cross(out).normalize();
            return new Flat(at, r, u, r.cross(u));
        }
        Vec3 on(double x, double y, double z) { return at.add(right.scale(x)).add(up.scale(y)).add(out.scale(z)); }
        Flat moved(double x, double y, double z) { return new Flat(on(x, y, z), right, up, out); }
        Flat turned(float roll, float yaw, float pitch) {
            Vec3 r = right, u = up, o = out;
            Vec3 a = r.scale(Mth.cos(roll)).add(u.scale(Mth.sin(roll))), b = u.scale(Mth.cos(roll)).subtract(r.scale(Mth.sin(roll)));
            Vec3 c = a.scale(Mth.cos(yaw)).add(o.scale(Mth.sin(yaw))), d = o.scale(Mth.cos(yaw)).subtract(a.scale(Mth.sin(yaw)));
            return new Flat(at, c, b.scale(Mth.cos(pitch)).add(d.scale(Mth.sin(pitch))), d.scale(Mth.cos(pitch)).subtract(b.scale(Mth.sin(pitch))));
        }
        Flat to(Flat b, float k) { return new Flat(at.lerp(b.at, k), right.lerp(b.right, k).normalize(), up.lerp(b.up, k).normalize(), out.lerp(b.out, k).normalize()); }
    }

    /** Before {@code lens} (where it is, and what it looks at): so far to the right in the picture, so far up it, and so far off. */
    static Flat view(Vec3[] lens, double x, double y, double deep) {
        Vec3 way = lens[1].subtract(lens[0]).normalize(), right = way.cross(new Vec3(0, 1, 0)).normalize(), up = right.cross(way);
        return new Flat(lens[0].add(way.scale(deep)).add(right.scale(x)).add(up.scale(y)), right, up, way.scale(-1));
    }

    /** What colour a side is that is {@code c}, at {@code at}, and looks {@code out}. */
    interface Shade { int of(Vec3 at, Vec3 out, int c); }
    /** Each side of a box has its own shade, as the game's own boxes have. */
    static final Shade PLAIN = (at, n, c) -> times(c, (float) (.78 + .22 * n.y - .06 * Math.abs(n.x)));
    /** What gives its own light. */
    static final Shade BRIGHT = (at, n, c) -> c;

    static int times(int c, float k) { return times(c, k, k, k); }
    static int times(int c, float r, float g, float b) {
        return c & 0xFF000000 | Mth.clamp((int) ((c >> 16 & 255) * r), 0, 255) << 16 | Mth.clamp((int) ((c >> 8 & 255) * g), 0, 255) << 8 | Mth.clamp((int) ((c & 255) * b), 0, 255);
    }
    static int mix(int a, int b, float k) {
        int out = 0;
        for (int i = 0; i < 32; i += 8) out |= Mth.clamp(Math.round(Mth.lerp(k, a >>> i & 255, b >>> i & 255)), 0, 255) << i;
        return out;
    }

    private static @Nullable ResourceLocation plain;
    /** Nothing but paper: what everything here that has no picture on it is made of. */
    static ResourceLocation plain() {
        if (plain == null) {
            NativeImage bare = new NativeImage(16, 16, false);
            for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) { int c = 232 + (x * 7 + y * 13 + x * y * 5) % 23; bare.setPixelRGBA(x, y, 0xFF000000 | c << 16 | c << 8 | c); }
            plain = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "drawn_page/plain");
            Minecraft.getInstance().getTextureManager().register(plain, new DynamicTexture(bare));
        }
        return plain;
    }

    /** What draws them: where the lens is, how bright it is there ({@code light}, the game's own way of it), and how each side is shaded. */
    record Pen(Vec3 cam, PoseStack.Pose pose, MultiBufferSource buffers, int light, Shade shade) {
        Pen with(Shade other) { return new Pen(cam, pose, buffers, light, other); }

        void vertex(VertexConsumer to, Vec3 at, int c, float u, float v) {
            // (Lit the same whichever way it is turned: it is in somebody's hand, and what counts is what is on it.)
            to.addVertex(pose, (float) (at.x - cam.x), (float) (at.y - cam.y), (float) (at.z - cam.z)).setColor(c).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
        }
        /** Four corners, all of one colour, which is already what it is to be. */
        void side(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int colour) {
            VertexConsumer out = buffers.getBuffer((colour >>> 24) < 255 ? RenderType.entityTranslucent(plain()) : RenderType.entityCutoutNoCull(plain()));
            vertex(out, a, colour, 0, 0);
            vertex(out, b, colour, .25F, 0);
            vertex(out, c, colour, .25F, .5F);
            vertex(out, d, colour, 0, .5F);
        }
        /** The same, shaded for the way it looks: away from {@code heart}. */
        void side(Vec3 a, Vec3 b, Vec3 c, Vec3 d, Vec3 heart, int colour) {
            Vec3 n = b.subtract(a).cross(d.subtract(a)).normalize(), middle = a.add(c).scale(.5);
            if (n.dot(middle.subtract(heart)) < 0) n = n.scale(-1);
            side(a, b, c, d, shade.of(middle, n, colour));
        }
        /** A box along the way from {@code from} to {@code to}, {@code wide}, and {@code deep} the way {@code over} goes. */
        void box(Vec3 from, Vec3 to, Vec3 over, float wide, float deep, int c) { taper(from, to, over, wide, deep, wide, deep, c); }
        /** One that is another size at its end. */
        void taper(Vec3 from, Vec3 to, Vec3 over, float wide, float deep, float wideTo, float deepTo, int c) {
            Vec3 way = to.subtract(from), side = way.cross(over).normalize(), up = side.cross(way).normalize(), heart = from.add(to).scale(.5);
            Vec3[] at = new Vec3[8];
            for (int i = 0; i < 8; i++) at[i] = (i < 4 ? from : to).add(side.scale(((i & 1) == 0 ? -.5 : .5) * (i < 4 ? wide : wideTo))).add(up.scale(((i & 2) == 0 ? -.5 : .5) * (i < 4 ? deep : deepTo)));
            int[][] faces = {{0, 1, 5, 4}, {2, 6, 7, 3}, {0, 4, 6, 2}, {1, 3, 7, 5}, {0, 2, 3, 1}, {4, 5, 7, 6}};
            for (int[] f : faces) side(at[f[0]], at[f[1]], at[f[2]], at[f[3]], heart, c);
        }
        /** Paper: its front, its back, and how far its foot swings out, as it does when it is held by one side. */
        void paper(Flat on, ResourceLocation front, float wide, float high, float bend, int tint, int back) {
            int rows = 8;
            for (int side = 0; side < 2; side++) {
                VertexConsumer to = buffers.getBuffer(RenderType.entityCutout(side == 0 ? front : plain()));
                for (int i = 0; i < rows; i++) {
                    float a = i / (float) rows, b = (i + 1) / (float) rows, za = bend * a * a - side * .0008F, zb = bend * b * b - side * .0008F;
                    Vec3 lt = on.on(-wide / 2, high * (.5 - a), za), rt = on.on(wide / 2, high * (.5 - a), za), lb = on.on(-wide / 2, high * (.5 - b), zb), rb = on.on(wide / 2, high * (.5 - b), zb);
                    if (side == 0) { vertex(to, lt, tint, 0, a); vertex(to, lb, tint, 0, b); vertex(to, rb, tint, 1, b); vertex(to, rt, tint, 1, a); }
                    else { vertex(to, rt, back, 0, a); vertex(to, rb, back, 0, b); vertex(to, lb, back, 1, b); vertex(to, lt, back, 1, a); }
                }
            }
        }
        /**
         * Somebody's arm, as the game has it: four pixels by four by twelve ({@code of}), its hand's end at {@code to}, and straight on from there the way of
         * {@code from}, never as far as there. {@code out}: what the outside of it looks to, as nearly as that lets it. {@code big}: it is this much of the size of
         * what it holds (1: a pixel is {@link #PIXEL}).
         */
        void arm(Arm of, boolean right, Vec3 to, Vec3 from, Vec3 out, float big) {
            Vec3 down = to.subtract(from).normalize(), outer = out.subtract(down.scale(out.dot(down)));
            if (outer.lengthSqr() < 1e-6) outer = down.cross(new Vec3(0, 0, 1));
            Vec3 r = outer.normalize().scale(right ? 1 : -1), front = r.cross(down);
            double px = PIXEL * big;
            for (int layer = 0; layer < 2; layer++) {
                int[][] side = of.sides[right ? 0 : 1][layer];
                // (What stands off it stands a quarter of a pixel off it, as on anybody.)
                double grow = layer * .25, w = (of.wide / 2.0 + grow) * px, d = (2 + grow) * px, end = grow * px, whole = (12 + 2 * grow) * px;
                Vec3 heart = to.subtract(down.scale(6 * px)), foot = to.add(down.scale(end)), top = foot.subtract(down.scale(whole));
                sheet(side[0], of.wide, 12, top.add(r.scale(w)).add(front.scale(d)), r.scale(-2 * w), down.scale(whole), front);
                sheet(side[1], of.wide, 12, top.subtract(r.scale(w)).subtract(front.scale(d)), r.scale(2 * w), down.scale(whole), front.scale(-1));
                sheet(side[2], 4, 12, top.add(r.scale(w)).subtract(front.scale(d)), front.scale(2 * d), down.scale(whole), r);
                sheet(side[3], 4, 12, top.subtract(r.scale(w)).add(front.scale(d)), front.scale(-2 * d), down.scale(whole), r.scale(-1));
                sheet(side[4], of.wide, 4, foot.add(r.scale(w)).subtract(front.scale(d)), r.scale(-2 * w), front.scale(2 * d), down);
                sheet(side[5], of.wide, 4, top.add(r.scale(w)).subtract(front.scale(d)), r.scale(-2 * w), front.scale(2 * d), down.scale(-1));
            }
        }
        /** One side of it, pixel by pixel, each in the light where it is: {@code across} and {@code along} are all of its width and its height. */
        private void sheet(int[] colours, int wide, int high, Vec3 corner, Vec3 across, Vec3 along, Vec3 out) {
            VertexConsumer to = buffers.getBuffer(RenderType.entityCutoutNoCull(plain()));
            Vec3 dx = across.scale(1.0 / wide), dy = along.scale(1.0 / high);
            for (int y = 0; y < high; y++) for (int x = 0; x < wide; x++) {
                int c = colours[y * wide + x];
                if (c >>> 24 < 128) continue;
                Vec3 a = corner.add(dx.scale(x)).add(dy.scale(y)), b = a.add(dx), e = b.add(dy), d = a.add(dy);
                int lit = shade.of(a.add(e).scale(.5), out, c | 0xFF000000);
                // (All of it from one grain of the paper: it has a picture of its own.)
                vertex(to, a, lit, .03F, .03F); vertex(to, b, lit, .03F, .03F); vertex(to, e, lit, .03F, .03F); vertex(to, d, lit, .03F, .03F);
            }
        }
    }

    /** How big a pixel of an arm is before the lens. */
    static final double PIXEL = .034;

    /** The arms of whoever has {@code skin}: right and left, what is on them and what stands off that, and the six sides of each (front, back, right, left, hand, shoulder). */
    static final class Arm {
        final int wide;
        final int[][][][] sides = new int[2][2][6][];

        private Arm(NativeImage skin, boolean slim) {
            wide = slim ? 3 : 4;
            int[][][] at = {{{40, 16}, {40, 32}}, {{32, 48}, {48, 48}}};
            for (int arm = 0; arm < 2; arm++) for (int layer = 0; layer < 2; layer++) {
                int x = at[arm][layer][0], y = at[arm][layer][1];
                sides[arm][layer] = new int[][] {cut(skin, x + 4, y + 4, wide, 12), cut(skin, x + 8 + wide, y + 4, wide, 12), cut(skin, x, y + 4, 4, 12), cut(skin, x + 4 + wide, y + 4, 4, 12),
                        cut(skin, x + 4 + wide, y, wide, 4), cut(skin, x + 4, y, wide, 4)};
            }
        }
        private static int[] cut(NativeImage from, int x, int y, int w, int h) {
            int[] out = new int[w * h];
            // (The game keeps its pictures blue first.)
            for (int j = 0; j < h; j++) for (int i = 0; i < w; i++) { int c = from.getPixelRGBA(x + i, y + j); out[j * w + i] = c & 0xFF00FF00 | (c & 255) << 16 | c >> 16 & 255; }
            return out;
        }
    }
    private static final Map<String, Arm> ARMS = new HashMap<>();
    /** The arms of the one whose skin is {@code textures/entity/<name>.png}. */
    static Arm arms(String name, boolean slim) {
        return ARMS.computeIfAbsent(name, n -> {
            try (var in = Minecraft.getInstance().getResourceManager().open(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "textures/entity/" + n + ".png")); NativeImage skin = NativeImage.read(in)) {
                return new Arm(skin, slim);
            } catch (IOException gone) {
                HeroesEvolved.LOGGER.warn("No skin for the arms of {}", n, gone);
                NativeImage bare = new NativeImage(64, 64, false);
                bare.fillRect(0, 0, 64, 64, 0xFF8CAED9);
                try (bare) { return new Arm(bare, slim); }
            }
        });
    }
}

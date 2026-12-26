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

/**
 * What a film holds up before its lens, or puts down in front of it: paper, boxes, and the hands that have them. Drawn with the world's own people
 * ({@code MomentFilm.Reel#stage}), and lit as the film says ({@link Shade}).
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
         * A hand and the arm it is on: the middle of its palm is at {@code on}, its fingers go up that, and its back looks out of it.
         * {@code curl}: how far each finger is bent at each of its joints, from the first to the little one, and then how far the thumb is in.
         */
        void hand(Flat on, boolean right, float[] curl, Vec3 elbow, int skin, int sleeve) {
            float s = right ? 1 : -1;
            box(on.on(0, -.046, 0), on.on(0, .04, 0), on.out(), .088F, .036F, skin);
            for (int i = 0; i < 4; i++) {
                float a = curl[i], x = s * (-.0335F + i * .0223F), l1 = i == 3 ? .028F : .036F, l2 = i == 3 ? .024F : .032F;
                Vec3 root = on.on(x, .038, .004), knuckle = root.add(bent(on, a).scale(l1)), tip = knuckle.add(bent(on, a * 2.1F).scale(l2));
                Vec3 over = on.right().cross(bent(on, a));
                int c = i % 2 == 0 ? skin : times(skin, .955F);
                box(root, knuckle.add(bent(on, a).scale(.006)), over, .0205F, .025F, c);
                box(knuckle, tip, on.right().cross(bent(on, a * 2.1F)), .0195F, .022F, c);
            }
            float in = curl[4];
            Vec3 root = on.on(-s * .036, -.02, -.004), joint = root.add(on.right().scale(-s * .034 * Mth.cos(in))).add(on.up().scale(.026)).add(on.out().scale(-.036 * Mth.sin(in)));
            Vec3 tip = joint.add(on.right().scale(-s * .008 * Mth.cos(in * 1.5F))).add(on.up().scale(.03)).add(on.out().scale(-.018 * Mth.sin(in)));
            box(root, joint, on.out(), .03F, .029F, skin);
            box(joint, tip, on.out(), .025F, .025F, times(skin, .97F));
            Vec3 wrist = on.on(0, -.04, 0), arm = elbow.subtract(wrist).normalize();
            box(wrist, wrist.add(arm.scale(.06)), on.out(), .066F, .046F, skin);
            box(wrist.add(arm.scale(.045)), wrist.add(arm.scale(.075)), on.out(), .098F, .082F, times(sleeve, .8F));
            taper(wrist.add(arm.scale(.07)), elbow, on.out(), .09F, .074F, .115F, .1F, sleeve);
        }
        private static Vec3 bent(Flat on, float a) { return on.up().scale(Mth.cos(a)).add(on.out().scale(-Mth.sin(a))); }
    }

    static float[] curls(float all, float thumb) { return new float[] {all, all, all, all, thumb}; }
    static float[] curls(float[] a, float[] b, float k) { float[] out = new float[5]; for (int i = 0; i < 5; i++) out[i] = Mth.lerp(k, a[i], b[i]); return out; }
}

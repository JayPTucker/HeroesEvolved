package com.jayptucker.heroesevolved.client.conjure;

import com.jayptucker.heroesevolved.conjure.ConjureGeometry;
import com.jayptucker.heroesevolved.conjure.Element;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.neoforged.neoforge.client.ClientHooks;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import com.jayptucker.heroesevolved.client.effects.EffectShaders;

/**
 * A coat on a held tool. On a flat item every coat is pixel art made from the item's own sprite ({@link CoatSprites}),
 * extruded over it like a thicker item ({@link #pixelCoat}). A coat on a 3D or custom-rendered item (a gun, a trident)
 * is drawn as a shell: the tool is drawn a second time a little larger than itself (every face pushed out
 * along its own normal) in its element's colour: glassy ice, a stone casting, a glow of flame or a flicker of current.
 * Then the element's own shapes are set along the tool's outline (the small edge faces of its model): ice spikes standing
 * off the edge, flame tongues licking upward, current jumping from point to point, chips of stone with a jade seam.
 *
 * <p>The shell closes over {@link ConjureGeometry#COAT} ticks from the moment it was laid, with a flash as it lands, so
 * the drawing agrees with {@code ConjureArt}'s arc from the free hand. Item models drawn with their own textures (a
 * trident, a shield) get only the shapes: only block-atlas item models can be redrawn as a shell.</p>
 */
public final class ImbueCoatRenderer {
    private ImbueCoatRenderer() {}

    private static boolean drawing;
    private static final VertexConsumer NONE = new VertexConsumer() {
        @Override public VertexConsumer addVertex(float x, float y, float z) { return this; }
        @Override public VertexConsumer setColor(int r, int g, int b, int a) { return this; }
        @Override public VertexConsumer setUv(float u, float v) { return this; }
        @Override public VertexConsumer setUv1(int u, int v) { return this; }
        @Override public VertexConsumer setUv2(int u, int v) { return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { return this; }
    };

    private static Set<RenderType> itemTypes;

    /** The render types plain item models draw with: these can be redrawn as a shell on the same atlas. */
    private static Set<RenderType> itemTypes() {
        if (itemTypes == null) itemTypes = Set.of(Sheets.translucentItemSheet(), Sheets.cutoutBlockSheet(), Sheets.solidBlockSheet(),
                Sheets.translucentCullBlockSheet(), RenderType.solid(), RenderType.cutout(), RenderType.cutoutMipped(), RenderType.translucent(),
                RenderType.entityTranslucent(TextureAtlas.LOCATION_BLOCKS), RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS));
        return itemTypes;
    }

    public static void draw(LivingEntity entity, ItemStack stack, ItemDisplayContext context, boolean leftHand,
                            PoseStack pose, MultiBufferSource buffers, int light) {
        if (drawing || stack.isEmpty() || entity == null) return;
        ClientConjure.State state = ClientConjure.state(entity.getId());
        if (state == null || state.coat() == null) return;
        if (leftHand != (entity.getMainArm() == HumanoidArm.LEFT) || !ItemStack.isSameItem(stack, entity.getMainHandItem())) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        float partial = mc.getTimer().getGameTimeDeltaPartialTick(true);
        float time = mc.level.getGameTime() % 24000 + partial, since = mc.level.getGameTime() - state.coatSince() + partial;
        float closed = Mth.clamp(since / ConjureGeometry.COAT, 0, 1), k = closed * closed * (3 - 2 * closed);
        float flash = since < ConjureGeometry.COAT ? 0 : Math.max(0, 1 - (since - ConjureGeometry.COAT) / 6F);
        if (k <= 0) return;
        Element e = state.coat();
        if (pixelCoat(e, entity, stack, context, leftHand, pose, buffers, light, closed, flash, time)) return;
        Shell shell = new Shell(e, k, flash, time, entity.getId());
        drawing = true;
        try {
            mc.getItemRenderer().renderStatic(entity, stack, context, leftHand, pose, shell.wrap(buffers), entity.level(),
                    e == Element.FLAME || e == Element.CHARGE ? 0xF000F0 : light, OverlayTexture.NO_OVERLAY, entity.getId() + context.ordinal());
            shell.shapes(buffers, light);
        } finally {
            drawing = false;
        }
    }

    // ------------------------------------------------------------------
    // Pixel coats: the item's own sprite turned to its element by CoatSprites, extruded over it
    // ------------------------------------------------------------------

    /** Half a small shape's thickness (a crystal, a tongue, an arc), in the item's units (the item itself is 1/16 thick). */
    private static final float SMALL_HALF = .55F / 16;
    /** How far behind the forming front a pixel still glows, as a fraction of the blade. */
    private static final float FRONT = .16F;

    /**
     * Draws a pixel coat for a flat item (a generated item model): false for anything else (a 3D or custom-rendered
     * item), which gets the shell instead. {@code closed} runs 0 to 1 as the palm runs from the guard to the tip, and
     * the ice forms behind it.
     */
    private static boolean pixelCoat(Element element, LivingEntity entity, ItemStack stack, ItemDisplayContext context, boolean leftHand, PoseStack pose,
                                     MultiBufferSource buffers, int light, float closed, float flash, float time) {
        Minecraft mc = Minecraft.getInstance();
        BakedModel model = mc.getItemRenderer().getModel(stack, entity.level(), entity, entity.getId() + context.ordinal());
        if (model.isCustomRenderer()) return false;
        TextureAtlasSprite sprite = flatSprite(model);
        if (sprite == null) return false;
        CoatSprites.Coat coat = CoatSprites.of(element, sprite);
        if (coat == null) return false;
        pose.pushPose();
        ClientHooks.handleCameraTransforms(pose, model, context, leftHand);
        pose.translate(-.5F, -.5F, -.5F);
        extrude(coat, pose.last(), buffers, coat.fullbright() ? 0xF000F0 : light, closed * (1 + FRONT) - FRONT * .5F, flash, time + entity.getId() * 13);
        pose.popPose();
        return true;
    }

    /** The sprite of a flat item: the one on its front face, if that face covers the whole item square. */
    private static TextureAtlasSprite flatSprite(BakedModel model) {
        for (BakedQuad quad : model.getQuads(null, null, RandomSource.create(42L))) {
            if (quad.getDirection() != Direction.SOUTH) continue;
            int[] v = quad.getVertices();
            int stride = v.length / 4;
            float minX = Float.MAX_VALUE, maxX = -Float.MAX_VALUE, minY = Float.MAX_VALUE, maxY = -Float.MAX_VALUE;
            for (int c = 0; c < 4; c++) {
                float x = Float.intBitsToFloat(v[c * stride]), y = Float.intBitsToFloat(v[c * stride + 1]);
                minX = Math.min(minX, x); maxX = Math.max(maxX, x); minY = Math.min(minY, y); maxY = Math.max(maxY, y);
            }
            if (maxX - minX > .9F && maxY - minY > .9F) return quad.getSprite();
        }
        return null;
    }

    /**
     * Every coat pixel as a little block, like vanilla's item extrusion but thicker than the item so it covers it:
     * front and back faces, and sides where the coat ends. Pixels past the forming front ({@code reveal}, along the
     * blade) aren't there yet; those just behind it glow, the whole coat flashes as it closes, and the coat's own light
     * is added on top (a bolt, a seam, white-hot fire). Frost's sheen runs from the guard to the tip every few seconds;
     * Stone's jade breathes. Animated coats show the frame for the time.
     */
    private static void extrude(CoatSprites.Coat coat, PoseStack.Pose pose, MultiBufferSource buffers, int light, float reveal, float flash, float time) {
        // The coat first, then the glow: an immediate buffer source ends one render type's batch when another is asked
        // for, so the two can't be written in turn ("Not building!").
        VertexConsumer body = buffers.getBuffer(RenderType.entityTranslucent(coat.texture()));
        List<float[]> shining = new ArrayList<>();
        int n = coat.size(), m = coat.margin(), frame = Math.floorMod((int) (time / coat.ticksPerFrame()), coat.frames());
        float unit = 1F / coat.spriteSize(), texelU = 1F / n, texelV = 1F / (n * coat.frames());
        float cycle = time % 90, sheen = coat.sheen() && cycle < 26 ? cycle / 26F * 1.4F - .2F : 9;
        float pulse = coat.pulse() ? .7F + .3F * Mth.sin(time * .12F) : 1;
        int[][] sides = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int y = 0; y < n; y++)
            for (int x = 0; x < n; x++) {
                int i = coat.index(frame, x, y);
                if (coat.argb()[i] == 0 || coat.along()[y * n + x] > reveal) continue;
                float h = coat.thin()[i] ? SMALL_HALF : coat.half();
                float x0 = (x - m) * unit, x1 = x0 + unit, y0 = 1 - (y - m + 1) * unit, y1 = y0 + unit, zf = .5F + h, zb = .5F - h;
                float u0 = x * texelU, u1 = u0 + texelU, v0 = (frame * n + y) * texelV, v1 = v0 + texelV;
                VertexConsumer ice = body;
                quad(ice, pose, light, 0, 0, 1, x0, y0, zf, x1, y0, zf, x1, y1, zf, x0, y1, zf, u0, v1, u1, v1, u1, v0, u0, v0);
                quad(ice, pose, light, 0, 0, -1, x0, y0, zb, x0, y1, zb, x1, y1, zb, x1, y0, zb, u0, v1, u0, v0, u1, v0, u1, v1);
                for (int[] s : sides) {
                    int nx = x + s[0], ny = y - s[1];
                    boolean neighbour = coat.at(frame, nx, ny) && coat.along()[ny * n + nx] <= reveal;
                    if (neighbour && (coat.thin()[i] || !coat.thin()[coat.index(frame, nx, ny)])) continue;
                    float uc = u0 + texelU * .5F, vc = v0 + texelV * .5F, e = Math.min(texelU, texelV) * .25F;
                    if (s[0] != 0) {
                        float sx = s[0] > 0 ? x1 : x0;
                        quad(ice, pose, light, s[0], 0, 0, sx, y0, zb, sx, y1, zb, sx, y1, zf, sx, y0, zf, uc - e, v1, uc - e, v0, uc + e, v0, uc + e, v1);
                    } else {
                        float sy = s[1] > 0 ? y1 : y0;
                        quad(ice, pose, light, 0, s[1], 0, x0, sy, zb, x1, sy, zb, x1, sy, zf, x0, sy, zf, u0, vc - e, u1, vc - e, u1, vc + e, u0, vc + e);
                    }
                }
                float a = coat.along()[y * n + x];
                float shine = Math.max(Math.max(1 - (reveal - a) / FRONT, 0) * .8F, flash * .5F);
                shine = Math.max(shine, Math.max(0, 1 - Math.abs(a - sheen) / .09F) * .38F);
                shine = Math.max(shine, coat.glow()[i] * pulse);
                if (shine > .02F) shining.add(new float[] {shine, x0, y0, x1, y1, zf + .002F, zb - .002F});
            }
        if (shining.isEmpty()) return;
        VertexConsumer glow = buffers.getBuffer(EffectShaders.lightning());
        float[] c = coat.glowRgb();
        for (float[] g : shining) {
            glowQuad(glow, pose, c, g[0], g[1], g[2], g[5], g[3], g[4], false);
            glowQuad(glow, pose, c, g[0], g[1], g[2], g[6], g[3], g[4], true);
        }
    }

    private static void quad(VertexConsumer out, PoseStack.Pose pose, int light, float nx, float ny, float nz,
                             float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz, float dx, float dy, float dz,
                             float au, float av, float bu, float bv, float cu, float cv, float du, float dv) {
        out.addVertex(pose, ax, ay, az).setColor(-1).setUv(au, av).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        out.addVertex(pose, bx, by, bz).setColor(-1).setUv(bu, bv).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        out.addVertex(pose, cx, cy, cz).setColor(-1).setUv(cu, cv).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        out.addVertex(pose, dx, dy, dz).setColor(-1).setUv(du, dv).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
    }

    /**
     * One pixel's glow on the front or the back face. The back one is wound the other way: the lightning render type
     * culls, and a back quad wound like the front is culled from behind, where it is the only one that shows.
     */
    private static void glowQuad(VertexConsumer out, PoseStack.Pose pose, float[] c, float alpha, float x0, float y0, float z, float x1, float y1,
                                 boolean back) {
        float a = Math.min(1, alpha);
        out.addVertex(pose, x0, y0, z).setColor(c[0], c[1], c[2], a);
        if (back) {
            out.addVertex(pose, x0, y1, z).setColor(c[0], c[1], c[2], a);
            out.addVertex(pose, x1, y1, z).setColor(c[0], c[1], c[2], a);
            out.addVertex(pose, x1, y0, z).setColor(c[0], c[1], c[2], a);
        } else {
            out.addVertex(pose, x1, y0, z).setColor(c[0], c[1], c[2], a);
            out.addVertex(pose, x1, y1, z).setColor(c[0], c[1], c[2], a);
            out.addVertex(pose, x0, y1, z).setColor(c[0], c[1], c[2], a);
        }
    }

    /** One coat being drawn: the shell's colour and thickness this frame, and the outline it found. */
    private static final class Shell {
        final Element element;
        final ConjurePalette palette;
        final float k, flash, time;
        final int seed;
        /** Small faces (the tool's outline): centre and outward normal, in the pose's space. */
        final List<float[]> edge = new ArrayList<>();
        final List<float[]> any = new ArrayList<>();

        Shell(Element element, float k, float flash, float time, int seed) {
            this.element = element; this.palette = ConjurePalette.of(element); this.k = k; this.flash = flash; this.time = time; this.seed = seed;
        }

        float inflate() {
            return k * switch (element) {
                case FROST -> .024F;
                case FLAME -> .03F + .008F * Mth.sin(time * 1.7F);
                case CHARGE -> .016F;
                case STONE -> .02F;
                case LODE -> 0F;
            };
        }

        float[] color() {
            float[] base = switch (element) {
                case FROST -> new float[] {.78F, .93F, 1, .55F};
                case FLAME -> new float[] {1, .58F, .22F, .42F + .1F * Mth.sin(time * 2.3F)};
                case CHARGE -> new float[] {.62F, .8F, 1, (Mth.sin(time * 5.1F) + Mth.sin(time * 3.3F + 1)) > .3F ? .45F : .18F};
                case STONE -> new float[] {.64F, .62F, .58F, .96F};
                case LODE -> new float[] {.55F, .62F, .7F, 0};
            };
            float f = flash;
            return new float[] {Mth.lerp(f, base[0], 1), Mth.lerp(f, base[1], 1), Mth.lerp(f, base[2], 1), Math.min(1, base[3] * k + .4F * f)};
        }

        MultiBufferSource wrap(MultiBufferSource buffers) {
            RenderType shellType = switch (element) {
                case FLAME, CHARGE -> RenderType.entityTranslucentEmissive(TextureAtlas.LOCATION_BLOCKS);
                default -> RenderType.entityTranslucent(TextureAtlas.LOCATION_BLOCKS);
            };
            float[] c = color();
            float inflate = inflate();
            return type -> itemTypes().contains(type) ? new Pushed(buffers.getBuffer(shellType), c, inflate, this) : NONE;
        }

        void quad(float[][] v, float[] n) {
            float cx = 0, cy = 0, cz = 0;
            for (float[] p : v) { cx += p[0] / 4; cy += p[1] / 4; cz += p[2] / 4; }
            Vector3f a = new Vector3f(v[1][0] - v[0][0], v[1][1] - v[0][1], v[1][2] - v[0][2]);
            Vector3f b = new Vector3f(v[3][0] - v[0][0], v[3][1] - v[0][1], v[3][2] - v[0][2]);
            float area = a.cross(b).length();
            float[] entry = {cx, cy, cz, n[0], n[1], n[2], area};
            if (any.size() < 4096) any.add(entry);
        }

        /** The tool's size in its own pixels (a flat item's face spans its sixteen), in the pose's units. */
        float pixel() {
            float biggest = 0;
            for (float[] q : any) biggest = Math.max(biggest, q[6]);
            return (float) Math.sqrt(biggest) / 16;
        }

        /** The outline: faces much smaller than the biggest (a flat item's pixel edges); every face for a solid model. */
        List<float[]> rim() {
            float biggest = 0;
            for (float[] q : any) biggest = Math.max(biggest, q[6]);
            for (float[] q : any) if (q[6] < biggest * .04F) edge.add(q);
            return edge.isEmpty() ? any : edge;
        }

        /** {@code count} points spread evenly along the outline. */
        static List<float[]> spread(List<float[]> from, int count) {
            List<float[]> picked = new ArrayList<>();
            if (from.isEmpty()) return picked;
            for (int i = 0; i < count; i++) picked.add(from.get((int) ((i + .5F) * from.size() / count) % from.size()));
            return picked;
        }

        /**
         * The element along the whole outline (a crust a little off every edge, so the tool's silhouette reads in its
         * colour at any distance), and the element's own shapes standing off it at a few points.
         */
        void shapes(MultiBufferSource buffers, int light) {
            boolean minimal = Minecraft.getInstance().options.particles().get() == net.minecraft.client.ParticleStatus.MINIMAL;
            float px = pixel();
            List<float[]> rim = rim();
            if (rim.isEmpty() || px <= 0) return;
            List<float[]> crust = spread(rim, Math.min(rim.size(), minimal ? 48 : 140)), points = spread(rim, minimal ? 5 : 11);
            switch (element) {
                case FROST -> {
                    VertexConsumer out = buffers.getBuffer(EffectShaders.debugQuads());
                    for (int i = 0; i < crust.size(); i++) {
                        float[] q = crust.get(i);
                        cube(out, at(q, .35F * px), k * px * (.42F + .2F * hash(i + 40)), hash(i) * 6, palette.bright(), palette.body(), .82F);
                    }
                    frost(out, points, px);
                }
                case FLAME -> {
                    VertexConsumer out = buffers.getBuffer(EffectShaders.lightning());
                    for (int i = 0; i < crust.size(); i++) {
                        float[] q = crust.get(i);
                        float flicker = .6F + .4F * Mth.sin(time * (1.1F + hash(i)) + i);
                        cube(out, at(q, .4F * px), k * px * (.5F + .25F * flicker), hash(i) * 6, palette.bright(), palette.deep(), .55F * flicker);
                    }
                    flame(out, points, px);
                }
                case CHARGE -> {
                    VertexConsumer out = buffers.getBuffer(EffectShaders.lightning());
                    int frame = (int) (time / 2);
                    for (int i = 0; i < crust.size(); i++) {
                        if (hash(i * 7 + frame) < .15F) continue;
                        float[] q = crust.get(i);
                        cube(out, at(q, .45F * px), k * px * (.4F + .2F * hash(i * 3 + frame)), hash(i) * 6, palette.core(), palette.bright(), .9F);
                    }
                    charge(out, points, px);
                }
                case STONE -> {
                    VertexConsumer out = buffers.getBuffer(EffectShaders.debugQuads());
                    for (int i = 0; i < crust.size(); i++) {
                        float[] q = crust.get(i);
                        // Rough stone along the edge, a fleck of jade every few chunks.
                        boolean jade = i % 7 == 3;
                        cube(out, at(q, .65F * px), k * px * (.7F + .35F * hash(i + 40)), hash(i) * 6,
                                jade ? palette.core() : palette.body(), jade ? palette.bright() : palette.deep(), 1);
                    }
                    stone(out, buffers, points, px);
                }
            }
        }

        private static Vector3f at(float[] q, float out) { return new Vector3f(q[0], q[1], q[2]).add(normal(q).mul(out)); }

        /** Ice spikes standing off the edge along its normal, faceted light and dark. */
        void frost(VertexConsumer out, List<float[]> points, float px) {
            for (int i = 0; i < points.size(); i++) {
                float[] q = points.get(i);
                float len = k * px * (2.2F + 2.6F * hash(i)), r = px * (.6F + .3F * hash(i + 7));
                Vector3f base = at(q, .2F * px), n = normal(q);
                Vector3f tip = new Vector3f(n).mul(len).add(base);
                pyramid(out, base, tip, n, r, palette.core(), palette.body(), .9F * k, i);
            }
        }

        /** Flame tongues rising from the edge, each its own flicker, gold at the root and red at the tip. */
        void flame(VertexConsumer out, List<float[]> points, float px) {
            Vector3f up = new Vector3f(0, 1, 0);
            for (int i = 0; i < points.size(); i++) {
                float[] q = points.get(i);
                float h = k * px * (3.2F + 3F * hash(i) + 1.4F * Mth.sin(time * (1.3F + hash(i + 3)) + i * 2.1F)), w = 1.1F * px * k;
                Vector3f base = at(q, .5F * px);
                Vector3f top = new Vector3f(up).mul(h).add(base).add(normal(q).mul(h * .3F));
                for (int side = 0; side < 2; side++) {
                    Vector3f across = side == 0 ? new Vector3f(w, 0, 0) : new Vector3f(0, 0, w);
                    tongue(out, base, top, across, palette.bright(), palette.deep(), .85F);
                    tongue(out, base, new Vector3f(top).sub(base).mul(.55F).add(base), new Vector3f(across).mul(.5F), palette.core(), palette.body(), .95F);
                }
            }
        }

        /** Current jumping along the outline from point to point, re-drawn every two ticks. */
        void charge(VertexConsumer out, List<float[]> points, float px) {
            int frame = (int) (time / 2);
            float jitter = 3.2F * px;
            for (int i = 0; i + 1 < points.size(); i++) {
                if (hash(i * 31 + frame) < .3F) continue;
                float[] a = points.get(i), b = points.get(i + 1);
                Vector3f from = at(a, .6F * px), to = at(b, .6F * px);
                Vector3f prev = from;
                for (int s = 1; s <= 5; s++) {
                    Vector3f next = new Vector3f(from).lerp(to, s / 5F);
                    if (s < 5) next.add((hash(frame * 7 + i * 5 + s) - .5F) * jitter, (hash(frame * 11 + i * 3 + s) - .5F) * jitter, (hash(frame * 13 + i + s) - .5F) * jitter);
                    ribbon(out, prev, next, normal(a), .75F * px * k, palette.bright(), .9F);
                    ribbon(out, prev, next, normal(a), .3F * px * k, palette.core(), 1);
                    prev = next;
                }
            }
        }

        /** Chunks of stone on the edge, and a thin jade seam glowing between them. */
        void stone(VertexConsumer out, MultiBufferSource buffers, List<float[]> points, float px) {
            for (int i = 0; i < points.size(); i++) {
                float[] q = points.get(i);
                float s = k * px * (1.3F + .8F * hash(i));
                cube(out, at(q, s * .7F), s, hash(i + 2) * 6, palette.body(), palette.deep(), 1);
            }
            VertexConsumer glow = buffers.getBuffer(EffectShaders.lightning());
            for (int i = 0; i + 1 < points.size(); i += 2) {
                float[] a = points.get(i), b = points.get(i + 1);
                ribbon(glow, at(a, 1.4F * px), at(b, 1.4F * px), normal(a), .55F * px * k, palette.bright(), .7F + .2F * Mth.sin(time * .2F + i));
            }
        }

        private float hash(int i) { return com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.hash(seed, i); }

        private static Vector3f normal(float[] q) {
            Vector3f n = new Vector3f(q[3], q[4], q[5]);
            return n.lengthSquared() < 1e-6F ? new Vector3f(0, 1, 0) : n.normalize();
        }

        private static void v(VertexConsumer out, Vector3f p, float[] c, float a) {
            out.addVertex(p.x, p.y, p.z).setColor(c[0], c[1], c[2], Math.clamp(a, 0, 1));
        }

        private static void pyramid(VertexConsumer out, Vector3f base, Vector3f tip, Vector3f n, float r, float[] light, float[] dark, float a, int twist) {
            Vector3f u = new Vector3f(n).cross(Math.abs(n.y) < .9F ? new Vector3f(0, 1, 0) : new Vector3f(1, 0, 0)).normalize(), w = new Vector3f(n).cross(u).normalize();
            Vector3f[] ring = new Vector3f[4];
            for (int j = 0; j < 4; j++) {
                float ang = (j + twist * .3F) * Mth.HALF_PI;
                ring[j] = new Vector3f(base).add(new Vector3f(u).mul(Mth.cos(ang) * r)).add(new Vector3f(w).mul(Mth.sin(ang) * r));
            }
            for (int j = 0; j < 4; j++) {
                float[] c = j % 2 == 0 ? light : dark;
                v(out, ring[j], c, a); v(out, ring[(j + 1) % 4], c, a); v(out, tip, light, a); v(out, tip, light, a);
            }
        }

        private static void tongue(VertexConsumer out, Vector3f base, Vector3f top, Vector3f across, float[] root, float[] tip, float a) {
            v(out, new Vector3f(base).sub(across), root, a); v(out, new Vector3f(base).add(across), root, a);
            v(out, top, tip, 0); v(out, top, tip, 0);
        }

        private static void ribbon(VertexConsumer out, Vector3f a, Vector3f b, Vector3f n, float width, float[] c, float alpha) {
            Vector3f side = new Vector3f(b).sub(a).cross(n);
            if (side.lengthSquared() < 1e-9F) return;
            side.normalize().mul(width);
            v(out, new Vector3f(a).sub(side), c, alpha); v(out, new Vector3f(a).add(side), c, alpha);
            v(out, new Vector3f(b).add(side), c, alpha); v(out, new Vector3f(b).sub(side), c, alpha);
        }

        private static void cube(VertexConsumer out, Vector3f at, float s, float turn, float[] light, float[] dark, float alpha) {
            float cs = Mth.cos(turn) * s, sn = Mth.sin(turn) * s;
            Vector3f[] p = new Vector3f[8];
            for (int j = 0; j < 8; j++) {
                float x = (j & 1) == 0 ? -1 : 1, y = (j & 2) == 0 ? -1 : 1, z = (j & 4) == 0 ? -1 : 1;
                p[j] = new Vector3f(at.x + x * cs - z * sn, at.y + y * s, at.z + x * sn + z * cs);
            }
            int[][] faces = {{0, 1, 3, 2}, {4, 6, 7, 5}, {0, 4, 5, 1}, {2, 3, 7, 6}, {0, 2, 6, 4}, {1, 5, 7, 3}};
            for (int f = 0; f < faces.length; f++) {
                float[] c = f == 3 ? light : f == 2 ? dark : com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.mix(light, dark, .35F);
                for (int idx : faces[f]) v(out, p[idx], c, alpha);
            }
        }
    }

    /** Passes an item's vertices on pushed out along their normals and tinted, and notes each face for the outline. */
    private static final class Pushed implements VertexConsumer {
        final VertexConsumer inner;
        final float[] color;
        final float inflate;
        final Shell shell;
        final float[][] quad = new float[4][];
        int corner;

        Pushed(VertexConsumer inner, float[] color, float inflate, Shell shell) {
            this.inner = inner; this.color = color; this.inflate = inflate; this.shell = shell;
        }

        @Override
        public void addVertex(float x, float y, float z, int argb, float u, float v, int overlay, int light, float nx, float ny, float nz) {
            float px = x + nx * inflate, py = y + ny * inflate, pz = z + nz * inflate;
            int a = (int) (((argb >>> 24) & 255) * color[3]), r = (int) (((argb >> 16) & 255) * color[0]),
                    g = (int) (((argb >> 8) & 255) * color[1]), b = (int) ((argb & 255) * color[2]);
            inner.addVertex(px, py, pz, a << 24 | r << 16 | g << 8 | b, u, v, overlay, light, nx, ny, nz);
            quad[corner++] = new float[] {x, y, z};
            if (corner == 4) { shell.quad(quad, new float[] {nx, ny, nz}); corner = 0; }
        }

        @Override public VertexConsumer addVertex(float x, float y, float z) { inner.addVertex(x, y, z); return this; }
        @Override public VertexConsumer setColor(int r, int g, int b, int a) {
            inner.setColor((int) (r * color[0]), (int) (g * color[1]), (int) (b * color[2]), (int) (a * color[3])); return this;
        }
        @Override public VertexConsumer setUv(float u, float v) { inner.setUv(u, v); return this; }
        @Override public VertexConsumer setUv1(int u, int v) { inner.setUv1(u, v); return this; }
        @Override public VertexConsumer setUv2(int u, int v) { inner.setUv2(u, v); return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { inner.setNormal(x, y, z); return this; }
    }
}

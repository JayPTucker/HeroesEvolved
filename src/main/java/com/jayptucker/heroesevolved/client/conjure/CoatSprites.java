package com.jayptucker.heroesevolved.client.conjure;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.effects.setpiece.Canvas;
import com.jayptucker.heroesevolved.conjure.Element;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Coats drawn as pixel art from the held item's own sprite, the way the user's reference swords (December 2026) turn the
 * blade itself into the element, on any flat tool or weapon, vanilla or modded. The head or blade becomes the element and
 * keeps the item's own shading; the handle stays bare in the grip.
 *
 * <ul>
 *   <li><b>Frost Edge:</b> ice swollen a pixel past the edge, a pale rim, deep-blue streaks along the blade, pixel
 *   crystals off the edges (most over the guard) and frost creeping down the handle.</li>
 *   <li><b>Flame Edge:</b> fire, yellow-hot at the core, orange, red at the rim, its heat running towards the tip, short
 *   tongues flickering off the edges; the handle smoulders at the guard. Four frames.</li>
 *   <li><b>Charged Edge:</b> dark charged steel with an electric-blue outline (never pale: pale blue reads as ice), a
 *   white bolt zigzagging from guard to tip and short arcs off the edge, struck afresh every frame. Six frames.</li>
 *   <li><b>Stone Edge:</b> a casting of Bedrock Mail's warm cut stone, dark joins between its pieces, lumps of rock on
 *   the edges and one glowing jade seam up the blade, the earthbender's colour.</li>
 * </ul>
 *
 * <p>Which pixels are handle is answered by the stick's own colours (vanilla tools and most modded ones use the stick
 * for their handle); a stick-coloured pixel between the blade and empty space is the blade's outline, and an item all of
 * one wood falls back to "the half towards the tip". The blade's direction runs from the handle's middle to the head's,
 * and every coat pixel carries how far along it lies ({@link Coat#along}), so the coat forms from the guard to the tip as
 * the palm runs along it.</p>
 *
 * <p>One coat per sprite and element, cached and uploaded as its own small texture (its frames stacked downwards);
 * {@code ImbueCoatRenderer} extrudes it.</p>
 */
public final class CoatSprites {
    private CoatSprites() {}

    // Each element's ramp, darkest to brightest, from its power's palette (ConjurePalette).
    /** Rime Mail's ice ({@code tools/generate-conjured-armor-textures.py}) turned towards cyan: bluer read grey on a tool. */
    private static final int[] ICE = {0x153E6E, 0x1B6FA8, 0x2FA4D4, 0x6FD6EA, 0xB8F2F7, 0xEEFFFF};
    private static final int[] FIRE = {0x4A0B06, 0x9E1F0E, 0xD9401A, 0xF47A1C, 0xFFB22E, 0xFFE58A};
    private static final int[] ION = {0x080B1E, 0x141D4D, 0x2A3D9A, 0x3F6BF0, 0x7FC4FF, 0xF0F8FF};
    private static final int[] ROCK = {0x2A2420, 0x4A403A, 0x6E625A, 0x938679, 0xB9AB9B, 0xDDD2C2};
    private static final int[] JADE = {0x12321C, 0x1F5A31, 0x2F8A4A, 0x4FC46E, 0x9BF0B0, 0xE4FFE9};

    /**
     * A coat's pixels: {@code size} square, the sprite's own pixels starting {@code margin} in, so shapes can grow past
     * its edge, in {@code frames} frames shown {@code ticksPerFrame} ticks each. Per frame and pixel ({@code frame * size
     * * size + i}): {@code argb}, 0 where there is no coat; {@code thin}, the small shapes (crystals, tongues, arcs),
     * extruded thinner than the coat; {@code glow}, light added on top in {@code glowRgb}. Per pixel: {@code along}, 0 at
     * the guard and 1 at the tip. {@code half} is half the coat's thickness in the item's units (the item is 1/16).
     */
    public record Coat(ResourceLocation texture, int size, int margin, int spriteSize, int frames, int ticksPerFrame,
                       int[] argb, boolean[] thin, float[] glow, float[] along, float[] glowRgb, boolean fullbright,
                       boolean sheen, boolean pulse, float half) {
        public int index(int frame, int x, int y) { return frame * size * size + y * size + x; }
        public boolean at(int frame, int x, int y) { return x >= 0 && y >= 0 && x < size && y < size && argb[index(frame, x, y)] != 0; }
    }

    private static final Map<Element, Map<ResourceLocation, Coat>> MADE = new EnumMap<>(Element.class);
    private static final Map<Element, Map<ResourceLocation, SpriteContents>> MADE_FROM = new EnumMap<>(Element.class);
    private static int[] stick;

    /** The coat of an element for a flat item's sprite, or null if it has nothing to coat. */
    public static Coat of(Element element, TextureAtlasSprite sprite) {
        SpriteContents contents = sprite.contents();
        ResourceLocation name = contents.name();
        Map<ResourceLocation, Coat> made = MADE.computeIfAbsent(element, e -> new HashMap<>());
        Map<ResourceLocation, SpriteContents> from = MADE_FROM.computeIfAbsent(element, e -> new HashMap<>());
        if (from.get(name) != contents) {
            // New, or its sprite was reloaded (a resource pack): build it again from the new pixels.
            Coat old = made.remove(name);
            if (old != null) Minecraft.getInstance().getTextureManager().release(old.texture());
            Coat coat;
            try {
                Shape shape = shape(contents);
                coat = shape == null ? null : switch (element) {
                    case FROST -> frost(shape, contents);
                    case FLAME -> flame(shape, contents);
                    case CHARGE -> charge(shape, contents);
                    case STONE -> stone(shape, contents);
                    case LODE -> null; // it coats no tool
                };
            } catch (RuntimeException e) {
                return null; // an image we can't read (closed by a reload in flight): try again next frame
            }
            if (coat != null) made.put(name, coat);
            from.put(name, contents); // remembered even when there is nothing to coat, so it isn't tried every frame
        }
        return made.get(name);
    }

    // ------------------------------------------------------------------
    // The item's shape: shared by every element
    // ------------------------------------------------------------------

    /**
     * The sprite on a canvas with room round it: its colours, which pixels are handle and which blade, the direction from
     * handle to tip and the blade's extent along it.
     */
    private record Shape(int n, int margin, int scale, int w, int[] src, boolean[] opaque, boolean[] handle, boolean[] blade,
                         float dx, float dy, float lo, float span) {
        float proj(int i) { return (i % n) * dx + (i / n) * dy; }
        float along(int i) { return Math.clamp((proj(i) - lo) / span, 0, 1); }
        /** Across the blade, in the sprite's own pixels. */
        int across(int i) { return Math.round(((i % n) * -dy + (i / n) * dx) / scale); }
        int cells() { return n * n; }
    }

    private static Shape shape(SpriteContents contents) {
        NativeImage image = contents.getOriginalImage();
        int w = contents.width(), h = contents.height();
        if (w != h || w < 8 || w > 64) return null;
        int scale = Math.max(1, w / 16), margin = 4 * scale, n = w + 2 * margin;

        // The sprite's first frame, in canvas coordinates.
        int[] src = new int[n * n];
        boolean[] opaque = new boolean[n * n], handle = new boolean[n * n], blade = new boolean[n * n];
        int[] stickColours = stick();
        int opaqueCount = 0, bladeCount = 0;
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) {
                int abgr = image.getPixelRGBA(x, y), a = abgr >>> 24;
                if (a < 16) continue;
                int i = (y + margin) * n + x + margin;
                src[i] = a << 24 | (abgr & 0xFF) << 16 | (abgr >> 8 & 0xFF) << 8 | (abgr >> 16 & 0xFF);
                opaque[i] = true;
                opaqueCount++;
                handle[i] = isStick(src[i], stickColours);
                if (!handle[i]) { blade[i] = true; bladeCount++; }
            }
        if (opaqueCount == 0) return null;
        // The handle is the largest run of stick colours joined side to side. Others are the blade's own colours: a
        // wooden sword's ridge (stick-coloured pixels touching only at their corners, down the middle of the blade, which
        // the coat left bare) or a highlight in a pick's head.
        boolean[] kept = largestRun(handle, n);
        for (int i = 0; i < n * n; i++) if (handle[i] && !kept[i]) { handle[i] = false; blade[i] = true; bladeCount++; }
        // A stick-coloured pixel between the blade and empty space is the blade's own outline (a wooden sword's dark
        // edge), not the handle. One pass only, so the real handle isn't eaten from the guard down.
        List<Integer> outline = new ArrayList<>();
        for (int i = 0; i < n * n; i++)
            if (handle[i] && nextTo(blade, i, n) && nextTo(opaque, i, n, false)) outline.add(i);
        for (int i : outline) { handle[i] = false; blade[i] = true; bladeCount++; }

        // The blade's direction: from the handle's middle to the head's (up and to the right, vanilla's way, if either
        // is missing).
        float[] hc = centroid(handle, n), bc = centroid(blade, n);
        float dx = .7071F, dy = -.7071F;
        if (hc != null && bc != null && Math.hypot(bc[0] - hc[0], bc[1] - hc[1]) > 1.5F * scale) {
            float len = (float) Math.hypot(bc[0] - hc[0], bc[1] - hc[1]);
            dx = (bc[0] - hc[0]) / len; dy = (bc[1] - hc[1]) / len;
        }
        if (bladeCount < Math.max(6, opaqueCount / 5)) {
            // All of one wood (a wooden sword): the half towards the tip is the blade.
            float lo = Float.MAX_VALUE, hi = -Float.MAX_VALUE;
            for (int i = 0; i < n * n; i++) if (opaque[i]) { float p = proj(i, n, dx, dy); lo = Math.min(lo, p); hi = Math.max(hi, p); }
            bladeCount = 0;
            for (int i = 0; i < n * n; i++) {
                blade[i] = opaque[i] && (proj(i, n, dx, dy) - lo) / Math.max(1, hi - lo) > .45F;
                handle[i] = opaque[i] && !blade[i];
                if (blade[i]) bladeCount++;
            }
            if (bladeCount == 0) return null;
        }
        float lo = Float.MAX_VALUE, hi = -Float.MAX_VALUE;
        for (int i = 0; i < n * n; i++) if (blade[i]) { float p = proj(i, n, dx, dy); lo = Math.min(lo, p); hi = Math.max(hi, p); }
        return new Shape(n, margin, scale, w, src, opaque, handle, blade, dx, dy, lo, Math.max(1, hi - lo));
    }

    /** The largest group of set pixels joined side to side (not at corners). */
    private static boolean[] largestRun(boolean[] mask, int n) {
        boolean[] seen = new boolean[mask.length], best = new boolean[mask.length];
        int bestSize = 0;
        for (int start = 0; start < mask.length; start++) {
            if (!mask[start] || seen[start]) continue;
            List<Integer> run = new ArrayList<>();
            ArrayDeque<Integer> queue = new ArrayDeque<>();
            queue.add(start); seen[start] = true;
            while (!queue.isEmpty()) {
                int i = queue.poll();
                run.add(i);
                for (int j : neighbours(i, n)) if (mask[j] && !seen[j]) { seen[j] = true; queue.add(j); }
            }
            if (run.size() > bestSize) {
                bestSize = run.size();
                best = new boolean[mask.length];
                for (int i : run) best[i] = true;
            }
        }
        return best;
    }

    /** The blade swollen one pixel into the empty space round it: the coat's body. */
    private static boolean[] swell(Shape s) {
        boolean[] body = s.blade().clone();
        for (int i = 0; i < s.cells(); i++) if (!s.opaque()[i] && nextTo(s.blade(), i, s.n())) body[i] = true;
        return body;
    }

    private static boolean[] or(boolean[] a, boolean[] b) {
        boolean[] c = new boolean[a.length];
        for (int i = 0; i < a.length; i++) c[i] = a[i] || b[i];
        return c;
    }

    /** The coat's pixels being painted, frame by frame. */
    private static final class Paint {
        final Shape s;
        final int frames, cells;
        final int[] argb;
        final boolean[] thin;
        final float[] glow, along;

        Paint(Shape s, int frames) {
            this.s = s; this.frames = frames; this.cells = s.cells();
            argb = new int[frames * cells]; thin = new boolean[frames * cells]; glow = new float[frames * cells]; along = new float[cells];
        }

        void set(int frame, int i, int colour, boolean small, float light, float at) {
            argb[frame * cells + i] = colour; thin[frame * cells + i] = small; glow[frame * cells + i] = light; along[i] = at;
        }

        boolean has(int frame, int i) { return argb[frame * cells + i] != 0; }

        Coat upload(String kind, SpriteContents contents, int ticksPerFrame, float[] glowRgb, boolean fullbright, boolean sheen, boolean pulse, float half) {
            int n = s.n();
            NativeImage out = new NativeImage(n, n * frames, true);
            for (int f = 0; f < frames; f++)
                for (int i = 0; i < cells; i++) {
                    int c = argb[f * cells + i];
                    out.setPixelRGBA(i % n, f * n + i / n, (c >>> 24) << 24 | (c & 0xFF) << 16 | (c >> 8 & 0xFF) << 8 | (c >> 16 & 0xFF));
                }
            ResourceLocation texture = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID,
                    "dynamic/" + kind + "_coat/" + contents.name().getNamespace() + "/" + contents.name().getPath().toLowerCase(Locale.ROOT));
            Minecraft.getInstance().getTextureManager().register(texture, new DynamicTexture(out));
            return new Coat(texture, n, s.margin(), s.w(), frames, ticksPerFrame, argb, thin, glow, along, glowRgb, fullbright, sheen, pulse, half);
        }
    }

    // ------------------------------------------------------------------
    // Frost Edge
    // ------------------------------------------------------------------

    private static Coat frost(Shape s, SpriteContents contents) {
        int n = s.n(), scale = s.scale();
        Paint p = new Paint(s, 1);
        boolean[] ice = swell(s);
        int[] fromBlade = distance(s.blade(), n, 4 * scale);
        boolean[] frosted = new boolean[n * n];
        for (int i = 0; i < n * n; i++) if (s.handle()[i] && fromBlade[i] <= 2 * scale) frosted[i] = true;
        boolean[] solid = or(or(ice, frosted), s.opaque());
        int[] depth = inside(ice, solid, n);

        for (int i = 0; i < n * n; i++) {
            if (!ice[i] && !frosted[i]) continue;
            int x = i % n, y = i / n;
            if (frosted[i]) {
                // Rime over the handle's top: pale, and thinner the further down it creeps.
                float k = fromBlade[i] / (2F * scale + 1);
                p.set(0, i, ramp(ICE, 4.1F - k * .8F + noise(i), 215 - (int) (k * 60)), false, 0, s.along(i));
                continue;
            }
            float l = s.opaque()[i] ? luminance(s.src()[i]) : .7F, t;
            if (depth[i] == 0) {
                // The rim: lit where it faces up or left, shadowed where it faces down or right.
                t = 4.2F + (facing(solid, x, y, n, 0, -1) || facing(solid, x, y, n, -1, 0) ? .5F : 0)
                        - (facing(solid, x, y, n, 0, 1) || facing(solid, x, y, n, 1, 0) ? .7F : 0);
            } else if (depth[i] == 1) {
                t = 2.4F + 1.4F * l;
            } else {
                t = 1.7F + 1.1F * l;
            }
            // Streaks running along the blade, like grain in deep ice: some dark, a few bright.
            int across = s.across(i);
            float run = s.proj(i) / scale + Canvas.hash(31, across) * 9 + 70;
            if (depth[i] > 0 && Canvas.hash(7, across) < .4F && run % 7 < 4.5F) t -= .8F;
            if (depth[i] > 0 && Canvas.hash(11, across) > .78F && run % 5 < 3) t += .9F;
            p.set(0, i, ramp(ICE, t + noise(i), depth[i] == 0 ? 250 : 240), false, 0, s.along(i));
        }

        // Crystals: one pixel wide, jutting straight out from the edge (pixel art's way), more and longer over the guard.
        // None near the tip, which stays a clean point.
        for (int i : edge(ice, solid, n)) {
            float a = s.along(i);
            boolean guard = a < .22F;
            if (a > .82F || Canvas.hash(53, i) > (guard ? .62F : .3F)) continue;
            int[] d = outward(solid, i, n);
            if (d == null) continue;
            int length = (1 + (int) (Canvas.hash(61, i) * (guard ? 4 : 3))) * scale;
            int cx = i % n, cy = i / n;
            for (int step = 1; step <= length; step++) {
                cx += d[0]; cy += d[1];
                if (cx < 0 || cy < 0 || cx >= n || cy >= n || solid[cy * n + cx]) break;
                int j = cy * n + cx;
                p.set(0, j, ramp(ICE, 3.7F + 1.3F * step / length, 235), true, 0, a);
                solid[j] = true;
            }
        }
        return p.upload("frost", contents, 1, new float[] {.85F, .97F, 1}, false, true, false, .8F / 16);
    }

    // ------------------------------------------------------------------
    // Flame Edge
    // ------------------------------------------------------------------

    private static Coat flame(Shape s, SpriteContents contents) {
        int n = s.n(), scale = s.scale(), frames = 4;
        Paint p = new Paint(s, frames);
        boolean[] body = swell(s);
        int[] fromBlade = distance(s.blade(), n, 4 * scale);
        boolean[] solid = or(body, s.opaque());
        int[] depth = inside(body, solid, n);
        List<Integer> edge = edge(body, solid, n);

        for (int f = 0; f < frames; f++) {
            for (int i = 0; i < n * n; i++) {
                if (s.handle()[i] && fromBlade[i] <= scale) {
                    // The handle smoulders where it meets the blade: embers in the wood, pulsing frame to frame.
                    p.set(f, i, ramp(FIRE, 1.1F + Canvas.hash(f * 977 + 5, i) * .9F, 255), false, .15F, 0);
                    continue;
                }
                if (!body[i]) continue;
                float l = s.opaque()[i] ? luminance(s.src()[i]) : .5F;
                float t = depth[i] == 0 ? 1.9F : depth[i] == 1 ? 3.0F + .4F * l : 3.8F + .6F * l;
                // Heat running up the blade: bright bands that move towards the tip a little each frame.
                float run = s.proj(i) / scale - f * 1.5F + Canvas.hash(37, s.across(i)) * 6 + 60;
                if (run % 6 < 2) t += .6F;
                t += (Canvas.hash(f * 977 + 1, i) - .5F) * .45F;
                p.set(f, i, ramp(FIRE, t, depth[i] == 0 ? 235 : 250), false, depth[i] >= 2 ? .55F : depth[i] == 1 ? .3F : .1F, s.along(i));
            }
            // Tongues: short licks straight off the edge, each its own height every frame, red at the tip. (Longer ones,
            // and embers apart from the blade, read as sticks and loose cubes up close.)
            boolean[] taken = solid.clone();
            for (int i : edge) {
                if (Canvas.hash(71, i) > .45F) continue;
                int[] d = outward(solid, i, n);
                if (d == null) continue;
                float base = 1 + Canvas.hash(73, i) * 1.4F;
                float flicker = .5F + .5F * (float) Math.sin(Canvas.hash(79, i) * 6.283F + f * 1.5708F);
                int length = Math.round(base * (.4F + .6F * flicker)) * scale;
                int cx = i % n, cy = i / n;
                for (int step = 1; step <= length; step++) {
                    cx += d[0]; cy += d[1];
                    if (cx < 0 || cy < 0 || cx >= n || cy >= n || taken[cy * n + cx]) break;
                    float tip = step / (float) length;
                    p.set(f, cy * n + cx, ramp(FIRE, 3.3F - 1.6F * tip, 232 - (int) (40 * tip)), true, .3F, s.along(i));
                    taken[cy * n + cx] = true;
                }
            }
        }
        return p.upload("flame", contents, 3, new float[] {1, .62F, .25F}, true, false, false, .75F / 16);
    }

    // ------------------------------------------------------------------
    // Charged Edge
    // ------------------------------------------------------------------

    private static Coat charge(Shape s, SpriteContents contents) {
        int n = s.n(), scale = s.scale(), frames = 6;
        Paint p = new Paint(s, frames);
        boolean[] body = swell(s);
        boolean[] solid = or(body, s.opaque());
        int[] depth = inside(body, solid, n);
        List<Integer> edge = edge(body, solid, n);

        for (int f = 0; f < frames; f++) {
            for (int i = 0; i < n * n; i++) {
                if (!body[i]) continue;
                float l = s.opaque()[i] ? luminance(s.src()[i]) : .4F;
                if (depth[i] == 0) {
                    // The outline: current running round the blade's edge, flickering.
                    boolean lit = Canvas.hash(f * 31 + 7, i) > .25F;
                    p.set(f, i, ramp(ION, lit ? 3.3F : 2.6F, 245), false, lit ? .5F : .15F, s.along(i));
                } else {
                    // Dark charged steel that keeps the item's shading.
                    p.set(f, i, ramp(ION, .6F + 1.4F * l + noise(i), 255), false, 0, s.along(i));
                }
            }
            // The bolt, struck afresh each frame from the guard to the tip, with a cyan halo round it.
            List<Integer> bolt = path(s, body, depth, f * 101 + 3, 2);
            for (int i : bolt) p.set(f, i, ramp(ION, 5, 255), false, 1, s.along(i));
            for (int i : bolt)
                for (int j : neighbours(i, n))
                    if (body[j] && !bolt.contains(j) && depth[j] > 0) p.set(f, j, ramp(ION, 3.4F, 255), false, .5F, s.along(j));
            // Two arcs jumping off the edge: out, a kink sideways, out again (4-connected, so no loose pixels), short enough
            // to read as a spark, not a stick.
            boolean[] taken = solid.clone();
            for (int k = 0; k < 2 && !edge.isEmpty(); k++) {
                int i = edge.get((int) (Canvas.hash(f * 7 + k, 9) * edge.size()));
                int[] d = outward(solid, i, n);
                if (d == null) continue;
                int side = Canvas.hash(f * 7 + k, 11) < .5F ? -1 : 1;
                int[][] steps = {d, {d[1] * side, d[0] * side}, d};
                int cx = i % n, cy = i / n;
                for (int[] step : steps)
                    for (int r = 0; r < scale; r++) {
                        cx += step[0]; cy += step[1];
                        if (cx < 0 || cy < 0 || cx >= n || cy >= n || taken[cy * n + cx]) { cx = -99; break; }
                        p.set(f, cy * n + cx, ramp(ION, 4.4F, 245), true, .9F, s.along(i));
                        taken[cy * n + cx] = true;
                    }
            }
        }
        return p.upload("charge", contents, 2, new float[] {.45F, .7F, 1}, false, false, false, .7F / 16);
    }

    // ------------------------------------------------------------------
    // Stone Edge
    // ------------------------------------------------------------------

    private static Coat stone(Shape s, SpriteContents contents) {
        int n = s.n(), scale = s.scale();
        Paint p = new Paint(s, 1);
        boolean[] body = swell(s);
        // Lumps of rock on the edges: a block of two by two pixels set against the coat, never near the tip.
        boolean[] solid0 = or(body, s.opaque());
        for (int i : edge(body, solid0, n)) {
            if (s.along(i) > .85F || Canvas.hash(83, i) > .2F) continue;
            int[] d = outward(solid0, i, n);
            if (d == null) continue;
            // Out from the edge (a) and along it (b), the other axis to d.
            int sideX = Math.abs(d[1]), sideY = Math.abs(d[0]);
            for (int a = 1; a <= 2 * scale; a++)
                for (int b = 0; b < 2 * scale; b++) {
                    int cx = i % n + d[0] * a + sideX * b, cy = i / n + d[1] * a + sideY * b;
                    if (cx < 0 || cy < 0 || cx >= n || cy >= n || s.opaque()[cy * n + cx]) continue;
                    body[cy * n + cx] = true;
                }
        }
        int[] fromBlade = distance(s.blade(), n, 4 * scale);
        boolean[] collar = new boolean[n * n];
        for (int i = 0; i < n * n; i++) if (s.handle()[i] && fromBlade[i] <= scale) collar[i] = true;
        boolean[] solid = or(or(body, collar), s.opaque());
        int[] depth = inside(body, solid, n);

        for (int i = 0; i < n * n; i++) {
            if (collar[i]) { p.set(0, i, ramp(ROCK, 1.4F + noise(i), 255), false, 0, 0); continue; }
            if (!body[i]) continue;
            int x = i % n, y = i / n;
            float l = s.opaque()[i] ? luminance(s.src()[i]) : .5F;
            // Cut pieces lying along the blade, each its own shade, with a dark join where one meets the next.
            int cell = cell(s, i);
            float t = 2.9F + Canvas.hash(89, cell) * .7F + l * .5F;
            boolean join = false;
            for (int j : neighbours(i, n)) if (body[j] && cell(s, j) != cell && (j > i)) join = true;
            if (join) t -= 1.3F;
            if (depth[i] == 0) {
                t += (facing(solid, x, y, n, 0, -1) || facing(solid, x, y, n, -1, 0) ? .9F : 0)
                        - (facing(solid, x, y, n, 0, 1) || facing(solid, x, y, n, 1, 0) ? 1 : 0);
            }
            p.set(0, i, ramp(ROCK, t + noise(i) * .8F, 255), false, 0, s.along(i));
        }
        // The jade seam: one meandering line up the blade, glowing faintly.
        for (int i : path(s, body, depth, 7, 3)) if (!collar[i]) p.set(0, i, ramp(JADE, 3.0F + Canvas.hash(97, i) * 1.0F, 255), false, .55F, s.along(i));
        return p.upload("stone", contents, 1, new float[] {.3F, .95F, .45F}, false, false, true, .95F / 16);
    }

    /** Which cut piece of a Stone Edge a pixel belongs to: pieces three pixels long along the blade, staggered across. */
    private static int cell(Shape s, int i) {
        int along = (int) Math.floor(s.proj(i) / (3F * s.scale()));
        int across = (int) Math.floor((s.across(i) + Canvas.hash(43, along) * 2) / 2F);
        return along * 131 + across;
    }

    // ------------------------------------------------------------------
    // Shared shapes
    // ------------------------------------------------------------------

    /**
     * A 4-connected line from the guard to the tip inside {@code body}, wandering across the blade: a bolt or a seam. It
     * changes its course every {@code steady} steps along the blade.
     */
    private static List<Integer> path(Shape s, boolean[] body, int[] depth, int seed, int steady) {
        int n = s.n(), scale = s.scale();
        Map<Integer, List<Integer>> byStep = new HashMap<>();
        int first = Integer.MAX_VALUE, last = Integer.MIN_VALUE;
        for (int i = 0; i < n * n; i++) {
            if (!body[i] || !s.blade()[i]) continue;
            int k = (int) Math.floor(s.proj(i) / scale);
            byStep.computeIfAbsent(k, key -> new ArrayList<>()).add(i);
            first = Math.min(first, k); last = Math.max(last, k);
        }
        List<Integer> line = new ArrayList<>();
        int prev = -1, drift = 0;
        for (int k = first; k <= last; k++) {
            List<Integer> at = byStep.get(k);
            if (at == null) continue;
            List<Integer> inner = new ArrayList<>();
            for (int i : at) if (depth[i] > 0) inner.add(i);
            if (inner.isEmpty()) inner = at;
            if ((k - first) % steady == 0) drift = Canvas.hash(seed, k) < .33F ? -1 : Canvas.hash(seed, k) < .66F ? 0 : 1;
            int target = prev < 0 ? (int) Math.round(inner.stream().mapToInt(s::across).average().orElse(0)) : s.across(prev) + drift;
            int pick = inner.get(0);
            for (int i : inner) if (Math.abs(s.across(i) - target) < Math.abs(s.across(pick) - target)) pick = i;
            if (prev >= 0) {
                // Join to the last pixel without a diagonal step: across first, then up or down.
                int x = prev % n, y = prev / n, tx = pick % n, ty = pick / n;
                while (x != tx) { x += Integer.signum(tx - x); if (x != tx || y != ty) line.add(y * n + x); }
                while (y != ty) { y += Integer.signum(ty - y); if (y != ty) line.add(y * n + x); }
            }
            line.add(pick);
            prev = pick;
        }
        line.removeIf(i -> !body[i]);
        return line;
    }

    /** Pixels of {@code mask} with an empty 4-neighbour (outside {@code solid}). */
    private static List<Integer> edge(boolean[] mask, boolean[] solid, int n) {
        List<Integer> edge = new ArrayList<>();
        for (int i = 0; i < n * n; i++) if (mask[i] && nextTo(solid, i, n, false)) edge.add(i);
        return edge;
    }

    /**
     * The way straight out of the coat from an edge pixel, along one axis only: a diagonal run of single pixels meets at
     * the corners and reads as loose cubes up close.
     */
    private static int[] outward(boolean[] solid, int i, int n) {
        int x = i % n, y = i / n, ox = 0, oy = 0;
        int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int[] d : dirs) if (!at(solid, x + d[0], y + d[1], n)) { ox += d[0]; oy += d[1]; }
        if (ox == 0 && oy == 0) return null;
        if (Math.abs(ox) > Math.abs(oy) || (Math.abs(ox) == Math.abs(oy) && Canvas.hash(59, i) < .5F)) return new int[] {Integer.signum(ox), 0};
        return new int[] {0, Integer.signum(oy)};
    }

    private static int[] neighbours(int i, int n) {
        int x = i % n, y = i / n;
        List<Integer> out = new ArrayList<>(4);
        if (x + 1 < n) out.add(i + 1);
        if (x > 0) out.add(i - 1);
        if (y + 1 < n) out.add(i + n);
        if (y > 0) out.add(i - n);
        return out.stream().mapToInt(Integer::intValue).toArray();
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    /** The stick's colours, which most tools' handles are painted in. */
    private static int[] stick() {
        if (stick != null) return stick;
        List<Integer> colours = new ArrayList<>();
        try {
            TextureAtlasSprite sprite = Minecraft.getInstance().getModelManager().getAtlas(TextureAtlas.LOCATION_BLOCKS)
                    .getSprite(ResourceLocation.withDefaultNamespace("item/stick"));
            NativeImage image = sprite.contents().getOriginalImage();
            for (int y = 0; y < sprite.contents().height(); y++)
                for (int x = 0; x < sprite.contents().width(); x++) {
                    int abgr = image.getPixelRGBA(x, y);
                    if (abgr >>> 24 < 16) continue;
                    int rgb = (abgr & 0xFF) << 16 | (abgr >> 8 & 0xFF) << 8 | (abgr >> 16 & 0xFF);
                    if (!colours.contains(rgb)) colours.add(rgb);
                }
        } catch (RuntimeException ignored) {
            // No stick to compare with: every pixel counts as blade, and the all-wood fallback finds a handle.
        }
        stick = colours.stream().mapToInt(Integer::intValue).toArray();
        return stick;
    }

    private static boolean isStick(int argb, int[] stick) {
        for (int s : stick) {
            int d = Math.abs((argb >> 16 & 0xFF) - (s >> 16 & 0xFF)) + Math.abs((argb >> 8 & 0xFF) - (s >> 8 & 0xFF)) + Math.abs((argb & 0xFF) - (s & 0xFF));
            if (d <= 18) return true;
        }
        return false;
    }

    private static float[] centroid(boolean[] mask, int n) {
        float sx = 0, sy = 0;
        int count = 0;
        for (int i = 0; i < mask.length; i++) if (mask[i]) { sx += i % n; sy += i / n; count++; }
        return count == 0 ? null : new float[] {sx / count, sy / count};
    }

    private static float proj(int i, int n, float dx, float dy) { return (i % n) * dx + (i / n) * dy; }

    private static boolean at(boolean[] mask, int x, int y, int n) { return x >= 0 && y >= 0 && x < n && y < n && mask[y * n + x]; }

    private static boolean nextTo(boolean[] mask, int i, int n) {
        int x = i % n, y = i / n;
        return at(mask, x + 1, y, n) || at(mask, x - 1, y, n) || at(mask, x, y + 1, n) || at(mask, x, y - 1, n);
    }

    /** Whether a pixel has an empty 4-neighbour ({@code value} false), or a filled one (true). */
    private static boolean nextTo(boolean[] mask, int i, int n, boolean value) {
        int x = i % n, y = i / n;
        return at(mask, x + 1, y, n) == value || at(mask, x - 1, y, n) == value || at(mask, x, y + 1, n) == value || at(mask, x, y - 1, n) == value;
    }

    private static boolean facing(boolean[] solid, int x, int y, int n, int ox, int oy) { return !at(solid, x + ox, y + oy, n); }

    /** Steps from each pixel to the nearest pixel of {@code from} (4-neighbour), capped at {@code cap}. */
    private static int[] distance(boolean[] from, int n, int cap) {
        int[] d = new int[n * n];
        Arrays.fill(d, cap + 1);
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        for (int i = 0; i < n * n; i++) if (from[i]) { d[i] = 0; queue.add(i); }
        spread(d, queue, n, cap, null);
        return d;
    }

    /** Steps from each pixel of {@code mask} to the nearest empty pixel (outside {@code solid}). */
    private static int[] inside(boolean[] mask, boolean[] solid, int n) {
        int[] d = new int[n * n];
        Arrays.fill(d, Integer.MAX_VALUE);
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        for (int i = 0; i < n * n; i++)
            if (mask[i] && nextTo(solid, i, n, false)) { d[i] = 0; queue.add(i); }
        spread(d, queue, n, 8, mask);
        return d;
    }

    private static void spread(int[] d, ArrayDeque<Integer> queue, int n, int cap, boolean[] within) {
        while (!queue.isEmpty()) {
            int i = queue.poll();
            if (d[i] >= cap) continue;
            for (int j : neighbours(i, n)) {
                if (within != null && !within[j]) continue;
                if (d[j] > d[i] + 1) { d[j] = d[i] + 1; queue.add(j); }
            }
        }
    }

    private static float luminance(int argb) {
        return ((argb >> 16 & 0xFF) * .3F + (argb >> 8 & 0xFF) * .59F + (argb & 0xFF) * .11F) / 255F;
    }

    private static float noise(int i) { return (Canvas.hash(17, i) - .5F) * .3F; }

    /** A colour on a ramp, {@code t} from 0 (darkest) to 5 (brightest). */
    private static int ramp(int[] ramp, float t, int alpha) {
        t = Math.clamp(t, 0, ramp.length - 1.001F);
        int lo = (int) t;
        float k = t - lo;
        int a = ramp[lo], b = ramp[lo + 1];
        int r = (int) ((a >> 16 & 0xFF) + ((b >> 16 & 0xFF) - (a >> 16 & 0xFF)) * k),
                g = (int) ((a >> 8 & 0xFF) + ((b >> 8 & 0xFF) - (a >> 8 & 0xFF)) * k),
                bl = (int) ((a & 0xFF) + ((b & 0xFF) - (a & 0xFF)) * k);
        return Math.clamp(alpha, 1, 255) << 24 | r << 16 | g << 8 | bl;
    }
}

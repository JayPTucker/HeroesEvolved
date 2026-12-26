package com.jayptucker.heroesevolved.client.aged;

import com.jayptucker.heroesevolved.client.ClientReserves;
import com.jayptucker.heroesevolved.client.effects.setpiece.EmberSight;
import com.jayptucker.heroesevolved.entropy.Place;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A fire with its air taken, on the skin of whoever it was on (pyro/Embers): soot over every pixel of them, and what is still
 * alight showing through it in cracks a pixel wide, red until the air starts to get in and blue after. Two textures are painted
 * once for each skin there is, by where each pixel sits on the body ({@link BodyMap}): the soot, lit as they are, and the
 * cracks, lit by themselves, whose colour and strength are only a tint. So any number of them cost nothing to keep.
 *
 * <p>A pyrokinetic's own hands have the same on them from Level 10, to the wrist.
 */
public final class DarkSkin {
    private static final int SOOT = 0x15100E, SOOT_L = 0x3B302A, RED = 0xFF4A1C, HOT = 0xFF8A38, BLUE = 0x5E92FF;
    private record Key(ResourceLocation texture, boolean hands) {}
    private static final class Paint {
        final ResourceLocation soot = AgedSkin.name(), cracks;
        final DynamicTexture dark, lit;
        long used;
        Paint(int w, int h) {
            dark = new DynamicTexture(new NativeImage(w, h, true)); lit = new DynamicTexture(new NativeImage(w, h, true));
            var textures = Minecraft.getInstance().getTextureManager();
            textures.register(soot, dark);
            textures.register(cracks = AgedSkin.name(), lit);
        }
    }
    private static final Map<Key, Paint> PAINTS = new LinkedHashMap<>();

    private DarkSkin() {}

    /** Over the body of {@code e}, if its fire is dark, or over its hands if they are a pyrokinetic's (from {@link AgeLayer}). */
    static void draw(LivingEntity e, Model model, ResourceLocation texture, PoseStack pose, MultiBufferSource buffers, int light, float partial, boolean clothes) {
        EmberSight.Dark dark = EmberSight.of(e, partial);
        if (dark != null) {
            Paint p = paint(new Key(texture, false), model, e);
            if (p != null) over(p, dark, pose, buffers, light, clothes, (stack, out, l, tint) -> model.renderToBuffer(stack, out, l, OverlayTexture.NO_OVERLAY, tint));
        } else if (!clothes && sooty(e)) {
            Paint p = paint(new Key(texture, true), model, e);
            if (p != null) over(p, hands(e, partial), pose, buffers, light, false, (stack, out, l, tint) -> model.renderToBuffer(stack, out, l, OverlayTexture.NO_OVERLAY, tint));
        }
    }

    /** One of your own hands, its pose already set on {@code arm}. */
    static void arm(Player player, Model model, ResourceLocation texture, ModelPart arm, PoseStack pose, MultiBufferSource buffers, int light, float partial) {
        EmberSight.Dark dark = EmberSight.of(player, partial);
        if (dark == null && !sooty(player)) return;
        Paint p = paint(new Key(texture, dark == null), model, player);
        if (p != null) over(p, dark == null ? hands(player, partial) : dark, pose, buffers, light, false, (stack, out, l, tint) -> arm.render(stack, out, l, OverlayTexture.NO_OVERLAY, tint));
    }

    static boolean shows(Player player) { return sooty(player) || EmberSight.of(player, 0) != null; }

    /** Level 10: five bars, and the hands gone black to the wrist. */
    private static boolean sooty(LivingEntity e) { ClientReserves.Held held = e instanceof Player ? ClientReserves.get(e.getId(), "pyrokinesis") : null; return held != null && held.capacity >= 5; }
    private static EmberSight.Dark hands(LivingEntity e, float partial) {
        ClientReserves.Held held = ClientReserves.get(e.getId(), "pyrokinesis");
        return new EmberSight.Dark(.92F, held.surging() ? 1 : 0, held.spent() ? .1F : .3F + .7F * held.share());
    }

    private interface Draw { void with(PoseStack pose, com.mojang.blaze3d.vertex.VertexConsumer out, int light, int tint); }

    private static void over(Paint p, EmberSight.Dark dark, PoseStack pose, MultiBufferSource buffers, int light, boolean clothes, Draw draw) {
        draw.with(pose, buffers.getBuffer(clothes ? AgedSkin.over(p.soot) : AgedSkin.type(p.soot)), light, FastColor.ARGB32.color(Math.round(255 * dark.soot()), 0xFFFFFF));
        if (dark.lit() < .02F) return;
        int col = Ageing.mix(Ageing.mix(RED, HOT, Mth.clamp(dark.lit() * 1.4F - .7F, 0, 1)), BLUE, dark.blue());
        draw.with(pose, buffers.getBuffer(RenderType.entityTranslucentEmissive(p.cracks)), 0xF000F0, FastColor.ARGB32.color(Math.round(255 * Mth.clamp(.3F * dark.soot() + .85F * dark.lit(), 0, 1)), col));
    }

    private static Paint paint(Key key, Model model, LivingEntity e) {
        Paint p = PAINTS.get(key);
        if (p == null) {
            int[] base = AgedSkin.read(key.texture), size = AgedSkin.size(key.texture);
            BodyMap map = base == null || size == null ? null : BodyMap.of(model, size[0], size[1]);
            if (map == null) return null;
            PAINTS.put(key, p = new Paint(map.w, map.h));
            NativeImage dark = p.dark.getPixels(), lit = p.lit.getPixels();
            if (dark == null || lit == null) return null;
            // As close together on a small thing as on a large one, and never finer than its own pixels.
            float fine = Mth.clamp(4.6F / Math.max(.7F, map.tall), 1.6F, 5);
            for (int i = 0; i < base.length; i++) {
                int x = i % map.w, y = i / map.w, soot = 0, crack = 0;
                float wrist = 1;
                if (key.hands) wrist = map.place[i] != Place.HOLDS.ordinal() ? 0 : Mth.clamp((.98F - map.y[i] + map.wob[i] * .5F) * 9, 0, 1);
                if (map.place[i] >= 0 && base[i] >>> 24 > 25 && wrist > .02F) {
                    float l = Ageing.light(base[i]), m = map.mottle[i];
                    soot = Ageing.abgr(Ageing.mix(SOOT, SOOT_L, .55F * l + .45F * m * map.h1[i]), Math.round(255 * wrist * (.86F + .14F * map.h2[i])));
                    float open = crack(map.x[i], map.y[i], map.z[i], key.hands ? 7 : fine);
                    if (open > 0) crack = Ageing.abgr(0xFFFFFF, Math.round(255 * wrist * Mth.clamp(open * (.5F + .8F * m), 0, 1)));
                }
                dark.setPixelRGBA(x, y, soot);
                lit.setPixelRGBA(x, y, crack);
            }
            p.dark.upload();
            p.lit.upload();
        }
        p.used = e.level().getGameTime();
        return p;
    }

    /** How open a crack is here: the seams between plates of soot, which is where the two nearest of a scatter of points are as near. */
    private static float crack(float x, float y, float z, float fine) {
        x *= fine; y *= fine; z *= fine;
        int i = Mth.floor(x), j = Mth.floor(y), k = Mth.floor(z);
        float one = 9, two = 9;
        for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) for (int c = -1; c <= 1; c++) {
            int seed = (i + a) * 73 + (j + b) * 1291 + (k + c) * 7919;
            float dx = i + a + Ageing.hash(51, seed) - x, dy = j + b + Ageing.hash(52, seed) - y, dz = k + c + Ageing.hash(53, seed) - z, d = Mth.sqrt(dx * dx + dy * dy + dz * dz);
            if (d < one) { two = one; one = d; } else if (d < two) two = d;
        }
        // A pixel of the skin is a sixteenth of a block: the seam is one of them wide, wherever it runs.
        return Mth.clamp(1.3F - (two - one) / (fine / 16 * .85F), 0, 1);
    }

    static void tick() {
        var level = Minecraft.getInstance().level;
        for (Iterator<Paint> it = PAINTS.values().iterator(); it.hasNext(); ) {
            Paint p = it.next();
            if (level != null && Math.abs(level.getGameTime() - p.used) < 400) continue;
            AgedSkin.release(p.soot);
            AgedSkin.release(p.cracks);
            it.remove();
        }
    }
}

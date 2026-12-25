package com.jayptucker.heroesevolved.client.aged;

import com.jayptucker.heroesevolved.client.hole.UndoneFilm;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Armour the fire has been at, on whoever stops time in the ending that is undone ({@link UndoneFilm#seared}): as it comes
 * near, what faces it goes red hot, and holes burn open in it with their edges alight, at the same places in every piece and
 * its trim, until part of it is gone. The one they come back as is still wearing what was left. Only the picture of
 * it: what they really wear is never touched.
 *
 * <p>Each texture of each piece is painted again with the holes in it and drawn in place of its own ({@code
 * mixin/AgedArmorMixin}), its embers over it in their own light, and soot goes on the skin the holes show ({@link AgeLayer}).
 * Where the holes are is counted in blocks on the body ({@link #HOLES}), so any armour at all burns alike, this mod's suits and
 * other mods' included; one whose model can't be read is left whole.</p>
 */
@EventBusSubscriber(modid = com.jayptucker.heroesevolved.HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class SearedArmor {
    private SearedArmor() {}

    /** Where it burns through: out to their left, up from their feet, behind them, and how far across (blocks). */
    private static final float[][] HOLES = {
            // The shoulder that was toward it, down into the chest; what is left of that sleeve; and the other gauntlet.
            {.44F, 1.45F, -.06F, .31F}, {.52F, 1F, -.14F, .13F}, {-.47F, .84F, -.14F, .22F},
            // Across the breastplate, from that shoulder to the other side.
            {.12F, 1.22F, -.2F, .21F}, {-.12F, 1.02F, -.2F, .19F},
            // The helmet: a cheek, up over the eye, and a piece out of the other side of its brow.
            {.17F, 1.7F, -.28F, .25F}, {-.24F, 1.94F, -.24F, .17F},
            // A thigh, and the other knee, down the shin.
            {.2F, .57F, -.17F, .17F}, {-.17F, .3F, -.19F, .16F}};
    /** How many there are; and where the {@code i}th is, as above. */
    public static int holes() { return HOLES.length; }
    public static Vec3 hole(int i) { return new Vec3(HOLES[i][0], HOLES[i][1], HOLES[i][2]); }
    /** Past the edge of a hole: how much of it is alight, black, and scorched or red hot. */
    private static final float LIT = .042F, BLACK = .12F, HOT = .36F;

    private static final int CHAR = 0x15100E, CHAR_L = 0x2C2320, SCORCH = 0x4A2C1C, RED_HOT = 0xD2461A, EMBER = 0xF2520F, HEAT = 0xFFA63C, WHITE_HOT = 0xFFF0C8;

    private record Key(int entity, ResourceLocation texture, boolean left) {}
    private static final class Paint {
        final BodyMap map; final int[] base; final float[] deep; final DynamicTexture texture, embers; final ResourceLocation id, lit;
        int shown = -1; long used;
        Paint(BodyMap map, int[] base, boolean left) {
            this.map = map; this.base = base; deep = deep(map, left);
            texture = new DynamicTexture(new NativeImage(map.w, map.h, true)); embers = new DynamicTexture(new NativeImage(map.w, map.h, true));
            var textures = Minecraft.getInstance().getTextureManager();
            textures.register(id = AgedSkin.name(), texture);
            textures.register(lit = AgedSkin.name(), embers);
        }
        void release() { AgedSkin.release(id); AgedSkin.release(lit); }
    }
    private static final Map<Key, Paint> PAINTS = new LinkedHashMap<>();

    private static float partial() { return Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false); }

    // ---- Drawing it

    /** Whether the fire has been at what {@code e} wears. */
    public static boolean on(@Nullable LivingEntity e) { return e != null && !BurntBodies.busy() && UndoneFilm.seared(e, partial()) > 0; }

    /** One texture of one piece of what {@code e} wears, drawn as it is now; false to have it drawn as it always is. */
    public static boolean draw(@Nullable LivingEntity e, Model model, ResourceLocation texture, int tint, PoseStack pose, MultiBufferSource buffers, int light) {
        if (!on(e)) return false;
        int[] base = AgedSkin.read(texture), size = AgedSkin.size(texture);
        return base != null && size != null && draw(e, model, texture, base, size[0], size[1], tint, pose, buffers, light);
    }

    /** The same for the trim on it, whose texture is a piece of a larger one. */
    public static boolean trim(@Nullable LivingEntity e, Model model, TextureAtlasSprite trim, PoseStack pose, MultiBufferSource buffers, int light) {
        if (!on(e)) return false;
        NativeImage from = trim.contents().getOriginalImage();
        int w = trim.contents().width(), h = trim.contents().height();
        int[] base = new int[w * h];
        for (int i = 0; i < base.length; i++) { int c = from.getPixelRGBA(i % w, i / w); base[i] = c & 0xFF00FF00 | (c & 255) << 16 | c >> 16 & 255; }
        return draw(e, model, trim.contents().name(), base, w, h, -1, pose, buffers, light);
    }

    private static boolean draw(LivingEntity e, Model model, ResourceLocation texture, int[] base, int w, int h, int tint, PoseStack pose, MultiBufferSource buffers, int light) {
        // (Small textures twice as fine: an edge alight is thinner than one of their pixels.)
        int times = w <= 64 ? 2 : 1;
        BodyMap map = BodyMap.of(model, w * times, h * times);
        if (map == null) return false;
        float burnt = UndoneFilm.seared(e, partial()), glow = UndoneFilm.embers(e, partial());
        int alight = FastColor.ARGB32.colorFromFloat(1, glow, glow * glow, glow * glow);
        halves(model, left -> {
            Paint p = PAINTS.computeIfAbsent(new Key(e.getId(), texture, left), k -> new Paint(map, finer(base, w, h, times), left));
            p.used = e.level().getGameTime();
            boolean cold = UndoneFilm.cooled(e);
            int now = cold ? 1000 : Math.round(burnt * 120);
            if (now != p.shown) { paint(p, burnt, cold); p.shown = now; }
            model.renderToBuffer(pose, buffers.getBuffer(AgedSkin.over(p.id)), light, OverlayTexture.NO_OVERLAY, tint);
            if (glow > .02F) model.renderToBuffer(pose, buffers.getBuffer(AgedSkin.over(p.lit)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, alight);
        });
        return true;
    }

    private static int[] finer(int[] base, int w, int h, int times) {
        if (times == 1) return base;
        int[] out = new int[w * h * times * times];
        for (int i = 0; i < out.length; i++) out[i] = base[i / (w * times) / times * w + i % (w * times) / times];
        return out;
    }

    /** {@code draw}, for a model's left arm and leg and then for the rest of it: most armour has one texture for both arms, and only one of them burns so. */
    static void halves(Model model, Consumer<Boolean> draw) {
        if (!(model instanceof HumanoidModel<?> m)) { draw.accept(false); return; }
        boolean arm = m.leftArm.visible, leg = m.leftLeg.visible, head = m.head.visible, hat = m.hat.visible, body = m.body.visible, right = m.rightArm.visible, other = m.rightLeg.visible;
        try {
            m.leftArm.visible = m.leftLeg.visible = false;
            if (head || hat || body || right || other) draw.accept(false);
            if (!arm && !leg) return;
            m.setAllVisible(false);
            m.leftArm.visible = arm;
            m.leftLeg.visible = leg;
            draw.accept(true);
        } finally {
            m.leftArm.visible = arm; m.leftLeg.visible = leg; m.head.visible = head; m.hat.visible = hat; m.body.visible = body; m.rightArm.visible = right; m.rightLeg.visible = other;
        }
    }

    // ---- What there is of it

    /** How far inside a hole each pixel is, in blocks, once they are as large as they get; below 0 outside them. {@code left}: it is the left arm's or leg's. */
    private static float[] deep(BodyMap map, boolean left) {
        float[] out = new float[map.w * map.h];
        for (int i = 0; i < out.length; i++) {
            out[i] = -9;
            if (map.place[i] < 0) continue;
            float x = left ? Math.abs(map.x[i]) : map.x[i];
            for (float[] hole : HOLES) {
                float dx = x - hole[0], dy = map.y[i] - hole[1], dz = map.z[i] - hole[2];
                out[i] = Math.max(out[i], hole[3] - Mth.sqrt(dx * dx + dy * dy + dz * dz));
            }
            out[i] += map.wob[i] * .36F;
        }
        return out;
    }

    /** How far out the holes still have to come, {@code burnt} of the way: from nothing even warm, to nothing. */
    private static float still(float burnt) { return (.36F + HOT) * (1 - burnt); }

    private static void paint(Paint p, float burnt, boolean cold) {
        NativeImage to = p.texture.getPixels(), embers = p.embers.getPixels();
        if (to == null || embers == null) return;
        float still = still(burnt);
        BodyMap map = p.map;
        for (int i = 0; i < p.base.length; i++) {
            int base = p.base[i], px = 0, lit = 0;
            float in = p.deep[i] - still;
            if (map.place[i] >= 0 && base >>> 24 > 25 && in < 0) {
                px = Ageing.abgr(tone(map, i, base & 0xFFFFFF, in, burnt, cold), 255);
                // (An edge is a pixel wide whatever the texture is, and alight all the way round.)
                if (in > -LIT) lit = Ageing.abgr(in > -LIT * .5F ? Ageing.mix(HEAT, WHITE_HOT, map.h2[i] * .7F) : Ageing.mix(EMBER, HEAT, map.h2[i] * .5F), 255);
                else if (in > -BLACK && map.h3[i] > .93F) lit = Ageing.abgr(EMBER, 255);
            }
            to.setPixelRGBA(i % map.w, i / map.w, px);
            embers.setPixelRGBA(i % map.w, i / map.w, lit);
        }
        p.texture.upload();
        p.embers.upload();
    }

    private static int tone(BodyMap map, int i, int base, float in, float burnt, boolean cold) {
        int coal = Ageing.mix(CHAR, CHAR_L, map.h2[i]), sooty = Ageing.mix(base, CHAR, .55F * Mth.clamp(burnt * 2, 0, 1) * Mth.clamp(.5F - map.z[i] * 2.4F, 0, 1) * Mth.clamp(map.mottle[i] * 1.7F - .3F, 0, 1));
        if (in > -BLACK) return Ageing.mix(coal, base, .12F);
        float k = Mth.clamp((in + HOT) / (HOT - BLACK), 0, 1);
        // Metal glows before it goes; and once it is cold again there is only the scorch.
        return cold ? Ageing.mix(sooty, Ageing.mix(SCORCH, coal, k), .12F + .68F * k) : Ageing.mix(sooty, RED_HOT, .9F * k);
    }

    /** A texture of a piece as it is left, for whoever draws the last of the one who came back ({@link BurntBodies}). */
    static int[] left(BodyMap map, int[] base, boolean left) {
        float[] deep = deep(map, left);
        int[] out = base.clone();
        for (int i = 0; i < out.length; i++) if (map.place[i] >= 0) out[i] = deep[i] >= 0 ? 0 : base[i] & 0xFF000000 | tone(map, i, base[i] & 0xFFFFFF, deep[i], 1, true);
        return out;
    }

    // ---- What shows through it

    private static final Map<Key, Paint> SOOT = new LinkedHashMap<>();

    /** The soot on their own skin and clothes where the armour has gone, and round it. */
    static void soot(LivingEntity e, Model model, ResourceLocation texture, PoseStack pose, MultiBufferSource buffers, int light) {
        float burnt = UndoneFilm.seared(e, partial());
        if (burnt <= .3F || e.isInvisible()) return;
        Key key = new Key(e.getId(), texture, false);
        Paint p = SOOT.get(key);
        if (p == null) {
            int[] base = AgedSkin.read(texture), size = AgedSkin.size(texture);
            BodyMap map = base == null || size == null ? null : BodyMap.of(model, size[0], size[1]);
            if (map == null) return;
            SOOT.put(key, p = new Paint(map, base, false));
        }
        p.used = e.level().getGameTime();
        int now = Math.round(burnt * 60);
        if (now != p.shown) {
            NativeImage to = p.texture.getPixels();
            if (to == null) return;
            float still = still(burnt);
            for (int i = 0; i < p.base.length; i++) {
                float in = p.deep[i] - still, k = p.map.place[i] < 0 || p.base[i] >>> 24 <= 25 ? 0 : Mth.clamp(1 + in / .12F, 0, 1) * (.24F + .5F * Mth.clamp(p.map.mottle[i] * 1.8F - .4F, 0, 1));
                to.setPixelRGBA(i % p.map.w, i / p.map.w, k < .03F ? 0 : Ageing.abgr(Ageing.mix(CHAR, SCORCH, p.map.h2[i] * .5F), Math.round(255 * k)));
            }
            p.texture.upload();
            p.shown = now;
        }
        model.renderToBuffer(pose, buffers.getBuffer(AgedSkin.type(p.id)), light, OverlayTexture.NO_OVERLAY, -1);
    }

    // ---- Letting go of it

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) { forget(PAINTS); forget(SOOT); }
    private static void forget(Map<Key, Paint> paints) {
        if (paints.isEmpty()) return;
        var level = Minecraft.getInstance().level;
        for (Iterator<Paint> it = paints.values().iterator(); it.hasNext(); ) {
            Paint p = it.next();
            if (level != null && Math.abs(level.getGameTime() - p.used) < 60) continue;
            p.release();
            it.remove();
        }
    }
}

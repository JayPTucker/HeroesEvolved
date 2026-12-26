package com.jayptucker.heroesevolved.client.aged;

import com.jayptucker.heroesevolved.client.hole.UndoneFilm;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerModelPart;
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
 * other mods' included; one that another mod draws itself, with no texture of its own, has them cut out of what it draws
 * ({@link BurntQuads}), and where it hides the body in it, that is there again in the holes ({@link #shown}).</p>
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
    /** Every other time they tried (endgame/TriesGeometry), it had them from the other side, or from lower down. */
    private static final float[][][] SIDES = {HOLES, mirrored(), {
            {-.1F, 1.38F, -.2F, .24F}, {.2F, .98F, -.16F, .25F}, {-.5F, 1.26F, -.1F, .27F}, {.48F, .8F, -.1F, .2F},
            {-.05F, 1.86F, -.27F, .2F}, {.25F, 2F, .1F, .24F}, {-.2F, .62F, -.17F, .2F}, {.18F, .24F, -.18F, .19F}, {0, 1.2F, .2F, .22F}}};
    private static float[][] mirrored() {
        float[][] out = new float[HOLES.length][];
        for (int i = 0; i < out.length; i++) out[i] = new float[]{-HOLES[i][0], HOLES[i][1], HOLES[i][2], HOLES[i][3]};
        return out;
    }
    /** How many there are; and where the {@code i}th is, as above. */
    public static int holes() { return HOLES.length; }
    public static Vec3 hole(int i) { return new Vec3(HOLES[i][0], HOLES[i][1], HOLES[i][2]); }
    /** Past the edge of a hole: how much of it is alight, black, and scorched or red hot. */
    private static final float LIT = .042F, BLACK = .12F, HOT = .36F;

    private static final int CHAR = 0x15100E, CHAR_L = 0x2C2320, SCORCH = 0x4A2C1C, RED_HOT = 0xD2461A, EMBER = 0xF2520F, HEAT = 0xFFA63C, WHITE_HOT = 0xFFF0C8;

    /** ({@code look}: UndoneFilm.look, the same for everyone it is the same on.) */
    record Key(int look, ResourceLocation texture, int tint, boolean left) {}
    static final class Paint {
        final BodyMap map; final int[] base; final float[] deep; final DynamicTexture texture, embers; final ResourceLocation id, lit;
        int shown = -1; long used;
        Paint(BodyMap map, int[] base, boolean left, int side) {
            this.map = map; this.base = base; deep = deep(map, left, side);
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

    /** Whether the fire has been at what {@code e} wears, or the dust of it all. */
    public static boolean on(@Nullable LivingEntity e) { return e != null && !BurntBodies.busy() && (UndoneFilm.seared(e, partial()) > 0 || UndoneFilm.filthy(e)); }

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
            boolean filthy = UndoneFilm.filthy(e);
            Paint p = PAINTS.computeIfAbsent(new Key(UndoneFilm.look(e), texture, tint, left), k -> new Paint(map, finer(dyed(base, tint), w, h, times), left, UndoneFilm.side(e)));
            p.used = e.level().getGameTime();
            boolean cold = UndoneFilm.cooled(e);
            int now = cold ? 1000 : Math.round(burnt * 120);
            if (now != p.shown) { paint(p, burnt, cold, filthy); p.shown = now; }
            model.renderToBuffer(pose, buffers.getBuffer(AgedSkin.over(p.id)), light, OverlayTexture.NO_OVERLAY, -1);
            if (glow > .02F) model.renderToBuffer(pose, buffers.getBuffer(AgedSkin.over(p.lit)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, alight);
        });
        return true;
    }

    /** A texture as it is dyed (leather), so that what the fire does to it isn't dyed too. */
    static int[] dyed(int[] base, int tint) {
        if ((tint & 0xFFFFFF) == 0xFFFFFF) return base;
        int[] out = new int[base.length];
        for (int i = 0; i < out.length; i++) out[i] = base[i] & 0xFF000000 | FastColor.ARGB32.multiply(base[i] | 0xFF000000, tint | 0xFF000000) & 0xFFFFFF;
        return out;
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
    private static float[] deep(BodyMap map, boolean left, int side) {
        float[] out = new float[map.w * map.h];
        for (int i = 0; i < out.length; i++) out[i] = map.place[i] < 0 ? -9 : deep(SIDES[side], left ? Math.abs(map.x[i]) : map.x[i], map.y[i], map.z[i]) + map.wob[i] * RAGGED;
        return out;
    }
    private static float deep(float[][] holes, float x, float y, float z) {
        float out = -9;
        for (float[] hole : holes) {
            float dx = x - hole[0], dy = y - hole[1], dz = z - hole[2];
            out = Math.max(out, hole[3] - Mth.sqrt(dx * dx + dy * dy + dz * dz));
        }
        return out;
    }
    /** How much the edges wander, and the most that comes to. */
    private static final float RAGGED = .36F, MOST = RAGGED * .23F;

    /** How far out the holes still have to come, {@code burnt} of the way: from nothing even warm, to nothing. */
    private static float still(float burnt) { return (.36F + HOT) * (1 - burnt); }

    private static void paint(Paint p, float burnt, boolean cold, boolean filthy) {
        NativeImage to = p.texture.getPixels(), embers = p.embers.getPixels();
        if (to == null || embers == null) return;
        float still = still(burnt);
        BodyMap map = p.map;
        for (int i = 0; i < p.base.length; i++) {
            int base = p.base[i], px = 0, lit = 0;
            float in = p.deep[i] - still;
            if (map.place[i] >= 0 && base >>> 24 > 25 && in < 0) {
                int over = cover(in, burnt, cold, map.z[i], map.mottle[i], map.h2[i]);
                if (filthy) over = filth(over, map.x[i], map.y[i], map.z[i], map.mottle[i], map.wob[i], map.h1[i], in, burnt > 0);
                px = Ageing.abgr(under(over, base), 255);
                if (in > -LIT && !held(p, i, still)) { to.setPixelRGBA(i % map.w, i / map.w, 0); embers.setPixelRGBA(i % map.w, i / map.w, 0); continue; }
                int fire = alight(in, map.h2[i], map.h3[i]);
                if (fire != 0) lit = Ageing.abgr(fire, 255);
            }
            to.setPixelRGBA(i % map.w, i / map.w, px);
            embers.setPixelRGBA(i % map.w, i / map.w, lit);
        }
        p.texture.upload();
        p.embers.upload();
    }

    /** Whether the edge at pixel {@code i} is the edge of anything: a sliver with none of the armour left behind it hung in the air, alight all over. */
    private static boolean held(Paint p, int i, float still) {
        int x = i % p.map.w, y = i / p.map.w, whole = 0;
        for (int ny = Math.max(0, y - 2); ny <= Math.min(p.map.h - 1, y + 2); ny++) for (int nx = Math.max(0, x - 2); nx <= Math.min(p.map.w - 1, x + 2); nx++) {
            int n = ny * p.map.w + nx;
            if (p.map.place[n] >= 0 && p.base[n] >>> 24 > 25 && p.deep[n] - still <= -LIT) whole++;
        }
        return whole >= 4;
    }

    /** What the fire has put over a spot {@code in} from the edge of a hole: its colour, and how much of it (argb). */
    private static int cover(float in, float burnt, boolean cold, float z, float mottle, float h2) {
        int coal = Ageing.mix(CHAR, CHAR_L, h2);
        if (in > -BLACK) return over(0, coal, .88F);
        int soot = over(0, CHAR, .55F * Mth.clamp(burnt * 2, 0, 1) * Mth.clamp(.5F - z * 2.4F, 0, 1) * Mth.clamp(mottle * 1.7F - .3F, 0, 1));
        float k = Mth.clamp((in + HOT) / (HOT - BLACK), 0, 1);
        // Metal glows before it goes; and once it is cold again there is only the scorch.
        return cold ? over(soot, Ageing.mix(SCORCH, coal, k), .12F + .68F * k) : over(soot, RED_HOT, .9F * k);
    }
    private static final int EARTH = 0x7A6848, EARTH_L = 0x9A8860, BLOOD = 0x84120D, BLOOD_D = 0x4E0E0B;
    /**
     * The dust of it over what they wear, thickest on the shoulders, the knees and the feet, and their own blood out from under the
     * edges of the holes and down. (On their skin it is the fall's own: render/LastDayGrimeLayer.)
     */
    private static int filth(int over, float x, float y, float z, float mottle, float wob, float h1, float in, boolean bled) {
        float low = Mth.clamp(1 - y / .55F, 0, 1), top = Mth.clamp((y - 1.32F) / .16F, 0, 1) * Mth.clamp((1.56F - y) / .06F, 0, 1);
        float dust = Mth.clamp((mottle + wob * .8F - .62F + .42F * Math.max(low, top)) * 2.6F, 0, .82F) * (.72F + .28F * h1);
        int out = over(over, Ageing.mix(EARTH, EARTH_L, h1), dust);
        // In drips a pixel or two across, from where it burnt through to them.
        float drip = Ageing.hash(63, Math.round(x * 16) * 31 + (z < 0 ? 7 : 0));
        if (in > -LIT || !bled) return out;
        for (float[] hole : HOLES) {
            float under = hole[1] - y;
            if (Math.abs(x - hole[0]) > .9F * hole[3] || z * hole[2] < 0 || under < 0) continue;
            // (Soaked in right under it, and then only where it has run.)
            float past = under - .8F * hole[3], runs = drip < .5F ? 0 : .12F + .42F * drip * drip;
            if (past < .07F * mottle || past < runs) return over(out, Ageing.mix(BLOOD, BLOOD_D, h1), .88F);
        }
        return out;
    }
    /** An edge is a pixel wide whatever the texture is, and alight all the way round; 0 where it isn't. */
    private static int alight(float in, float h2, float h3) {
        if (in > -LIT) return in > -LIT * .5F ? Ageing.mix(HEAT, WHITE_HOT, h2 * .7F) : Ageing.mix(EMBER, HEAT, h2 * .5F);
        return in > -BLACK && h3 > .93F ? EMBER : 0;
    }
    /** {@code k} of {@code colour} over what is there already (argb); and {@code base} under it. */
    static int over(int there, int colour, float k) {
        float was = (there >>> 24) / 255F, all = 1 - (1 - was) * (1 - k);
        return all <= 0 ? 0 : Math.round(all * 255) << 24 | Ageing.mix(there & 0xFFFFFF, colour, k / all);
    }
    private static int under(int cover, int base) { return Ageing.mix(base & 0xFFFFFF, cover & 0xFFFFFF, (cover >>> 24) / 255F); }

    // ---- Where another mod draws it

    /** What {@code e} wears that has no texture to paint, burnt the same ({@link BurntQuads}). */
    static BurntQuads.Burn burn(LivingEntity e) { return new Burnt(UndoneFilm.seared(e, partial()), UndoneFilm.cooled(e), UndoneFilm.embers(e, partial()), UndoneFilm.filthy(e)); }
    /** As it is left once it is cold, its edges out. */
    static final BurntQuads.Burn LEFT = new Burnt(1, true, 0, true);

    private record Burnt(float burnt, boolean cold, float glow, boolean filthy) implements BurntQuads.Burn {
        @Override public void at(BurntQuads.Spot spot, BurntQuads.Now to) {
            float in = spot.deep - still(burnt);
            if (in >= 0) { to.gone = true; return; }
            to.over = cover(in, burnt, cold, spot.z, spot.mottle, spot.h2);
            if (filthy) to.over = filth(to.over, spot.x, spot.y, spot.z, spot.mottle, 0, spot.h1, in, burnt > 0);
            int fire = glow > .02F ? alight(in, spot.h2, spot.h3) : 0;
            if (fire != 0) to.lit = Math.round(255 * Math.min(1, glow)) << 24 | fire;
        }
        @Override public int per(float x, float y, float z, float r) { return deep(HOLES, x, y, z) + r + MOST - still(burnt) > -BLACK ? BurntQuads.FINE : filthy ? BurntQuads.PIXEL : BurntQuads.COARSE; }
        @Override public int inside() { return burnt < .4F ? 0 : 0xFF000000 | CHAR_L; }
    }
    /** How far inside a hole a spot is, for good ({@code ragged}: its own {@link Ageing#ragged}). */
    static float deep(float x, float y, float z, float ragged) { return deep(HOLES, x, y, z) + ragged * RAGGED; }

    /**
     * Draws {@code model} with what another mod keeps from being drawn while its own armour is on (Mekanism's suit, which hides all of
     * the body) there again; {@code only}: that and nothing else, and not at all where nothing is hidden.
     */
    static void shown(LivingEntity e, Model model, boolean only, Runnable draw) {
        if (!(model instanceof HumanoidModel<?> m) || m.head.visible && m.body.visible && m.rightArm.visible && m.leftArm.visible && m.rightLeg.visible && m.leftLeg.visible) { if (!only) draw.run(); return; }
        PlayerModel<?> p = model instanceof PlayerModel<?> player ? player : null;
        ModelPart[] limbs = {m.head, m.body, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg};
        ModelPart[] over = {m.hat, p == null ? null : p.jacket, p == null ? null : p.rightSleeve, p == null ? null : p.leftSleeve, p == null ? null : p.rightPants, p == null ? null : p.leftPants};
        boolean[] was = new boolean[12];
        for (int i = 0; i < 6; i++) {
            was[i] = limbs[i].visible;
            limbs[i].visible = !only || !was[i];
            if (over[i] == null) continue;
            was[6 + i] = over[i].visible;
            over[i].visible = was[i] ? !only && was[6 + i] : !(e instanceof Player who) || who.isModelPartShown(CLOTHES[i]);
        }
        try { draw.run(); }
        finally { for (int i = 0; i < 6; i++) { limbs[i].visible = was[i]; if (over[i] != null) over[i].visible = was[6 + i]; } }
    }
    private static final PlayerModelPart[] CLOTHES = {PlayerModelPart.HAT, PlayerModelPart.JACKET, PlayerModelPart.RIGHT_SLEEVE, PlayerModelPart.LEFT_SLEEVE, PlayerModelPart.RIGHT_PANTS_LEG, PlayerModelPart.LEFT_PANTS_LEG};
    /** A skin where the holes in what is over it are once it is cold, and nothing anywhere else. */
    static int[] through(BodyMap map, int[] base) {
        float[] deep = deep(map, false, 0);
        int[] out = base.clone();
        for (int i = 0; i < out.length; i++) if (deep[i] < -LIT) out[i] = 0;
        return out;
    }

    /** A texture of a piece as it is left, for whoever draws the last of the one who came back ({@link BurntBodies}). */
    static int[] left(BodyMap map, int[] base, boolean left) {
        float[] deep = deep(map, left, 0);
        int[] out = base.clone();
        for (int i = 0; i < out.length; i++) if (map.place[i] >= 0) out[i] = deep[i] >= 0 ? 0 : base[i] & 0xFF000000 | under(filth(cover(deep[i], 1, true, map.z[i], map.mottle[i], map.h2[i]), map.x[i], map.y[i], map.z[i], map.mottle[i], map.wob[i], map.h1[i], deep[i], true), base[i]);
        return out;
    }

    // ---- What shows through it

    private static final Map<Key, Paint> SOOT = new LinkedHashMap<>(), SKIN = new LinkedHashMap<>();

    /** The soot on their own skin and clothes where the armour has gone, and round it; and that skin itself, where whoever draws the armour left it out. */
    static void soot(LivingEntity e, Model model, ResourceLocation texture, PoseStack pose, MultiBufferSource buffers, int light) {
        float burnt = UndoneFilm.seared(e, partial());
        if (burnt <= .3F || e.isInvisible() || e.isSpectator()) return;
        int now = Math.round(burnt * 60);
        float still = still(burnt);
        shown(e, model, true, () -> skin(SKIN, e, model, texture, now, pose, buffers, light, (p, i) -> p.deep[i] - still < -LIT ? 0 : Ageing.abgr(p.base[i] & 0xFFFFFF, 255)));
        shown(e, model, false, () -> skin(SOOT, e, model, texture, now, pose, buffers, light, (p, i) -> {
            float k = Mth.clamp(1 + (p.deep[i] - still) / .12F, 0, 1) * (.24F + .5F * Mth.clamp(p.map.mottle[i] * 1.8F - .4F, 0, 1));
            return k < .03F ? 0 : Ageing.abgr(Ageing.mix(CHAR, SCORCH, p.map.h2[i] * .5F), Math.round(255 * k));
        }));
    }
    interface Pixel { int of(Paint p, int i); }
    static void skin(Map<Key, Paint> paints, LivingEntity e, Model model, ResourceLocation texture, int now, PoseStack pose, MultiBufferSource buffers, int light, Pixel pixel) {
        Key key = new Key(UndoneFilm.look(e), texture, -1, false);
        Paint p = paints.get(key);
        if (p == null) {
            int[] base = AgedSkin.read(texture), size = AgedSkin.size(texture);
            BodyMap map = base == null || size == null ? null : BodyMap.of(model, size[0], size[1]);
            if (map == null) return;
            paints.put(key, p = new Paint(map, base, false, UndoneFilm.side(e)));
        }
        p.used = e.level().getGameTime();
        if (now != p.shown) {
            NativeImage to = p.texture.getPixels();
            if (to == null) return;
            for (int i = 0; i < p.base.length; i++) to.setPixelRGBA(i % p.map.w, i / p.map.w, p.map.place[i] < 0 || p.base[i] >>> 24 <= 25 ? 0 : pixel.of(p, i));
            p.texture.upload();
            p.shown = now;
        }
        model.renderToBuffer(pose, buffers.getBuffer(AgedSkin.type(p.id)), light, OverlayTexture.NO_OVERLAY, -1);
    }

    // ---- Letting go of it

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) { forget(PAINTS); forget(SOOT); forget(SKIN); ScorchedSkin.tick(); DarkSkin.tick(); BurntQuads.tick(); }
    static void forget(Map<Key, Paint> paints) {
        if (paints.isEmpty()) return;
        var level = Minecraft.getInstance().level;
        // (They come and go for as long as it is on, and none of it is painted twice.)
        int kept = UndoneFilm.on() ? 600 : 60;
        for (Iterator<Paint> it = paints.values().iterator(); it.hasNext(); ) {
            Paint p = it.next();
            if (level != null && Math.abs(level.getGameTime() - p.used) < kept) continue;
            p.release();
            it.remove();
        }
    }
}

package com.jayptucker.heroesevolved.client.aged;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.ClientAged;
import com.jayptucker.heroesevolved.client.ClientReserves;
import com.jayptucker.heroesevolved.entropy.Place;
import com.jayptucker.heroesevolved.entropy.Places;
import com.jayptucker.heroesevolved.entropy.Stuff;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.opengl.GL11;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * The aged pixels of one body or one piece of what it wears, painted on a clear copy of its own texture and laid over it
 * ({@link AgeLayer}): its own texture says how light each pixel was and where there is nothing at all, {@link BodyMap} where
 * on the body the pixel sits, {@link ClientAged} how far the edge has got, and {@link Ageing} the colour. Painted again only
 * when something has moved, and at most {@link #A_FRAME} of them in one frame.
 */
public final class AgedSkin {
    private static final int A_FRAME = 10, KEPT = 120;
    /** The largest texture painted pixel for pixel; a finer one is painted at this. */
    private static final int LARGEST = 128;

    private record Key(int entity, int part, ResourceLocation texture) {}
    private static final class Paint {
        final BodyMap map, fine;
        final int[] base;
        final int times;
        final DynamicTexture texture;
        final ResourceLocation id;
        long shown = Long.MIN_VALUE, used;
        Paint(BodyMap map, @Nullable BodyMap fine, int[] base, int times, DynamicTexture texture, ResourceLocation id) { this.map = map; this.fine = fine; this.base = base; this.times = times; this.texture = texture; this.id = id; }
    }
    /** Everything the painter needs to know at once. */
    private static final class Look {
        /** How far the edge has reached on each place, in blocks; under 0 it isn't there. */
        final float[] reach = {-9, -9, -9, -9}, spent = new float[4];
        final Stuff[] stuff = {Stuff.FLESH, Stuff.FLESH, Stuff.FLESH, Stuff.FLESH};
        final int[] from = {-1, -1, -1, -1};
        final boolean[] print = new boolean[4];
        boolean back, left;
        float dying, clean, ash, fallen;
        /** A wielder's: how many streaks, how far up they reach (blocks), how far the grey is over the rest of them. */
        boolean grey, slim; int growth; float streaks, over;
        boolean any() { return ash > 0 || grey || reach[0] > -1 || reach[1] > -1 || reach[2] > -1 || reach[3] > -1; }
        long hash() {
            long h = 17;
            for (int i = 0; i < 4; i++) { h = h * 31 + Math.round(Math.min(reach[i], 9) * 64); h = h * 31 + Math.round(spent[i] * 12); h = h * 31 + stuff[i].ordinal() + from[i] * 16 + (print[i] ? 256 : 0); }
            h = h * 31 + Math.round(dying * 8); h = h * 31 + Math.round(clean * 24); h = h * 31 + Math.round(ash * 40); h = h * 31 + Math.round(fallen * 60);
            h = h * 31 + (back ? 1 : 0) + (left ? 2 : 0) + (grey ? 4 : 0) + (slim ? 8 : 0); h = h * 31 + Math.round(streaks * 24) + growth * 1024L; return h * 31 + Math.round(over * 60);
        }
    }

    private static final Map<Key, Paint> PAINTS = new LinkedHashMap<>();
    private static final Map<ResourceLocation, int[]> READ = new HashMap<>();
    private static final Map<ResourceLocation, int[]> SIZES = new HashMap<>();
    private static final Set<ResourceLocation> UNREADABLE = new HashSet<>();
    /** What is drawn of a body that has fallen to ash: only this ({@link AshBodies}). */
    private static final Set<RenderType> TYPES = new HashSet<>();
    private static final java.util.ArrayDeque<ResourceLocation> FREE = new java.util.ArrayDeque<>();
    private static int painted, made;

    private AgedSkin() {}

    static RenderType type(ResourceLocation id) { RenderType type = RenderType.entityTranslucent(id); TYPES.add(type); return type; }
    /** The same for what lies over something drawn a hair in front of the body or later than it: armour, and things in hands. */
    static RenderType over(ResourceLocation id) { RenderType type = RenderType.armorCutoutNoCull(id); TYPES.add(type); return type; }
    /** Lets a texture go, and its name with it. */
    static void release(ResourceLocation id) { TYPES.remove(RenderType.entityTranslucent(id)); TYPES.remove(RenderType.armorCutoutNoCull(id)); Minecraft.getInstance().getTextureManager().release(id); FREE.push(id); }
    /** A name for a new one: used again, since the game keeps every render type it was ever asked for. */
    static ResourceLocation name() { return FREE.isEmpty() ? ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "aged/" + made++) : FREE.pop(); }
    static boolean ours(RenderType type) { return TYPES.contains(type); }

    // ---- What to paint

    /** The overlay for a body's own skin, or null if there is nothing on it. */
    static @Nullable ResourceLocation body(LivingEntity e, Model model, ResourceLocation texture, float partial) {
        Look look = look(e, null, ItemStack.EMPTY, partial);
        return look == null ? null : of(new Key(e.getId(), -1, texture), model, -1, look);
    }
    /** The overlay for a piece of armour ({@code layer}: one of its textures). */
    static @Nullable ResourceLocation worn(LivingEntity e, EquipmentSlot slot, ItemStack stack, Model model, ResourceLocation texture, float partial) {
        Look look = look(e, slot, stack, partial);
        return look == null ? null : of(new Key(e.getId(), slot.ordinal(), texture), model, ClientAged.place(slot).ordinal(), look);
    }

    private static @Nullable Look look(LivingEntity e, @Nullable EquipmentSlot slot, ItemStack stack, float partial) {
        AshBodies.Turn ash = AshBodies.drawing();
        ClientAged.Body b = ClientAged.get(e.getId());
        ClientReserves.Held held = slot == null && e instanceof Player ? ClientReserves.get(e.getId(), "entropy") : null;
        if (b == null && held == null && ash == null) return null;
        double now = e.level().getGameTime() + (double) partial;
        Look look = new Look();
        look.left = e.getMainArm() == HumanoidArm.LEFT;
        if (ash != null) { look.ash = ash.ash(); look.fallen = ash.fallen(); }
        if (b != null) {
            look.back = b.back; look.dying = b.dying(now); look.clean = b.clean(now);
            Stuff self = Stuff.self(e);
            for (int i = 0; i < 4; i++) {
                if (b.state[i] == Places.FRESH || slot != null && ClientAged.place(slot).ordinal() != i) continue;
                look.from[i] = b.from[i];
                look.reach[i] = b.done(i, now);
                look.print[i] = slot == null && b.from[i] < 0 && !b.worn;
                look.spent[i] = b.worn ? 1 : b.state[i] == Places.GONE ? Mth.clamp(b.gone(i, now) / 8, 0, 1) : 0;
                boolean covered = false;
                for (EquipmentSlot s : Stuff.slots(Place.ALL[i])) covered |= !e.getItemBySlot(s).isEmpty();
                // Under the armour, and on the hand that holds the sword, it is still them.
                look.stuff[i] = slot != null ? Stuff.of(stack, b.stuff[i]) : covered ? self : b.stuff[i];
            }
        }
        if (held != null) {
            look.grey = true;
            look.growth = Math.clamp((int) held.growth, 0, 3);
            look.streaks = held.surging() ? held.capacity : held.shown;
            look.over = ClientAged.over(e.getId(), partial);
            look.ash = Math.max(look.ash, ClientAged.dust(e.getId(), partial));
        }
        return look.any() ? look : null;
    }

    // ---- Keeping the paints

    private static @Nullable ResourceLocation of(Key key, Model model, int all, Look look) {
        Paint p = PAINTS.get(key);
        long now = Minecraft.getInstance().level == null ? 0 : Minecraft.getInstance().level.getGameTime();
        if (p == null) {
            if (UNREADABLE.contains(key.texture) || painted >= A_FRAME) return null;
            p = make(key, model);
            if (p == null) { UNREADABLE.add(key.texture); return null; }
            PAINTS.put(key, p);
        }
        p.used = now;
        long want = look.hash();
        if (want != p.shown && (painted < A_FRAME || p.shown == Long.MIN_VALUE)) {
            painted++;
            paint(p, look, all);
            p.shown = want;
        }
        return p.shown == Long.MIN_VALUE ? null : p.id;
    }

    private static @Nullable Paint make(Key key, Model model) {
        int[] base = read(key.texture);
        if (base == null) return null;
        int[] size = SIZES.get(key.texture);
        BodyMap map = BodyMap.of(model, size[0], size[1]);
        if (map == null) return null;
        int times = size[0] <= 64 ? 2 : 1;
        BodyMap fine = times == 1 ? null : BodyMap.of(model, size[0] * 2, size[1] * 2);
        DynamicTexture texture = new DynamicTexture(new NativeImage(size[0] * times, size[1] * times, true));
        ResourceLocation id = name();
        Minecraft.getInstance().getTextureManager().register(id, texture);
        return new Paint(map, fine, base, times, texture, id);
    }

    /** A texture's own pixels (argb), read back once; null if they can't be. */
    static int @Nullable [] read(ResourceLocation texture) {
        int[] known = READ.get(texture);
        if (known != null) return known;
        try {
            AbstractTexture on = Minecraft.getInstance().getTextureManager().getTexture(texture);
            GlStateManager._bindTexture(on.getId());
            int w = GlStateManager._getTexLevelParameter(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH), h = GlStateManager._getTexLevelParameter(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT);
            if (w < 8 || h < 8 || w > 2048 || h > 2048) return null;
            int down = 1;
            while (w / down > LARGEST || h / down > LARGEST) down *= 2;
            int tw = w / down, th = h / down;
            int[] out = new int[tw * th];
            try (NativeImage image = new NativeImage(w, h, false)) {
                image.downloadTexture(0, false);
                for (int y = 0; y < th; y++) for (int x = 0; x < tw; x++) {
                    int c = image.getPixelRGBA(x * down + down / 2, y * down + down / 2);
                    out[y * tw + x] = c & 0xFF00FF00 | (c & 255) << 16 | c >> 16 & 255;
                }
            }
            if (READ.size() > 160) { READ.clear(); SIZES.clear(); }
            READ.put(texture, out);
            SIZES.put(texture, new int[]{tw, th});
            return out;
        } catch (RuntimeException e) {
            HeroesEvolved.LOGGER.debug("Couldn't read {} to age it", texture, e);
            return null;
        }
    }

    /** How large {@link #read} had {@code texture}, or null before it has been read. */
    static int @Nullable [] size(ResourceLocation texture) { return SIZES.get(texture); }

    /** One frame's paints are counted from here. */
    static void frame() { painted = 0; }

    // ---- Painting

    private static void paint(Paint p, Look look, int all) {
        NativeImage to = p.texture.getPixels();
        if (to == null) return;
        BodyMap map = p.map;
        float[][] source = new float[4][];
        float[] reach = new float[4];
        boolean[] both = new boolean[4];
        for (int i = 0; i < 4; i++) {
            reach[i] = -9;
            if (look.reach[i] < 0 || all < 0 && !map.has(Place.ALL[i])) continue;
            source[i] = map.source(i, look.from[i], look.back, look.left, all >= 0);
            both[i] = BodyMap.both(i, look.from[i]);
            // At the end of its time it is past the farthest pixel, crust, flecks and all.
            reach[i] = look.reach[i] * (map.reach(i, look.from[i], look.back, look.left, all >= 0) + Ageing.SETTLED + .24F);
        }
        float top = 1.02F - look.fallen * 1.25F;
        for (int i = 0; i < map.place.length; i++) {
            int c = Ageing.FRESH, base = p.base[i];
            if (map.place[i] >= 0 && base >>> 24 > 25) {
                int at = all >= 0 ? all : map.place[i];
                float h1 = map.h1[i], h2 = map.h2[i], m = map.mottle[i];
                if (reach[at] > -1 && (look.clean <= 0 || h1 * .8F + .2F * m > look.clean))
                    c = Ageing.tone(look.stuff[at], base & 0xFFFFFF, reach[at] - map.far(i, source[at], both[at]) + map.wob[i], h1, h2, map.h3[i], m, look.dying, look.spent[at]);
                if (look.grey) { int g = grey(map, i, look, base & 0xFFFFFF); if (g != Ageing.FRESH) c = g; }
                if (look.ash > 0 && h1 * .6F + m * .4F < look.ash * 1.05F) c = Ageing.mix(Ageing.ash(m, h2), Ageing.dim(Ageing.ASH, .5F + .9F * Ageing.light(base)), .45F);
                if (look.fallen > 0 && map.y[i] / map.tall + (map.wob[i] * .6F + (h1 - .5F) * .1F) > top) c = Ageing.FRESH;
            }
            int px = c == Ageing.FRESH ? 0 : Ageing.abgr(c, 255), tx = i % map.w * p.times, ty = i / map.w * p.times;
            for (int a = 0; a < p.times; a++) for (int b = 0; b < p.times; b++) to.setPixelRGBA(tx + a, ty + b, px);
        }
        if (p.fine != null && all < 0) for (int i = 0; i < 4; i++) if (look.print[i] && look.clean <= 0 && look.fallen <= 0 && reach[i] > -1 && map.has(Place.ALL[i])) {
            // The print is the first thing there, pale, and the last thing you can still make out, dark.
            float k = Mth.clamp(reach[i] / .3F, 0, 1);
            int col = Ageing.mix(Ageing.mix(Ageing.mix(Ageing.VERD_L, Ageing.VERD, Math.min(1, k * 2)), Ageing.RUST_D, k * 2 - 1), Ageing.ASH_D, look.spent[i]);
            for (int f : p.fine.print(i, look.back, look.left)) {
                int fx = f % p.fine.w, fy = f / p.fine.w;
                if (p.base[fy / 2 * map.w + fx / 2] >>> 24 > 25) to.setPixelRGBA(fx, fy, Ageing.abgr(Ageing.dim(col, .92F + .16F * Ageing.hash(77, f)), 255));
            }
        }
        p.texture.upload();
    }

    private static final float PX = 1 / 16F;
    /** How far up the arms a streak can climb at each growth: the wrists, the elbows, the shoulders, and past them. */
    private static final float[] CLIMBS = {4.6F * PX, 7.6F * PX, 11.5F * PX, 13 * PX};
    /**
     * The grey a wielder carries: one cracked streak up the arm for every touch it comes from, with the same green crust at the
     * top of it that they put on everything else. The hands are always grey. The right fills first; the left has its own
     * from Level 10. {@code over}: worn out, it comes over all of them from the hands.
     */
    private static int grey(BodyMap map, int i, Look look, int base) {
        float x = map.x[i], y = map.y[i], z = map.z[i], b = -9;
        int at = map.place[i];
        if (at == Place.HOLDS.ordinal()) {
            boolean main = x < 0 != look.left;
            float middle = (look.slim ? 5.5F : 6) * PX, dx = Math.abs(x) - middle, a = (float) (Math.atan2(dx, -z) / Mth.TWO_PI + .5) * 5;
            int s = Math.min(4, (int) a), order = main ? s : 5 + s;
            float side = Math.abs(a - s - .5F) * 2, up = y - 12 * PX, full = main || look.growth > 0 ? Mth.clamp(look.streaks - order, 0, 1) : 0;
            float top = full * CLIMBS[look.growth] * (.78F + .22F * Ageing.hash(77, order)) + 1.4F * PX;
            b = top - up - .05F * side * side + map.wob[i] * .28F;
            // Between two streaks the skin still shows, in a crack a pixel wide.
            if (up > 1.8F * PX && side > .82F && b < CLIMBS[look.growth] * .8F) b = -1;
        } else if (at == Place.HEAD.ordinal() && look.growth >= 2) b = .13F + map.wob[i] * .5F - near(map, i, 4.1F * PX, 27 * PX, -1.2F * PX);
        else if (at == Place.CHEST.ordinal() && look.growth >= 3) b = .17F + map.wob[i] * .5F - near(map, i, 3.4F * PX, 23.5F * PX, -2 * PX);
        if (look.over > 0) b = Math.max(b, look.over * 1.5F - near(map, i, 6 * PX, 12 * PX, 0) + map.wob[i]);
        if (b <= 0) return b > -.05F && b > -9 && at == Place.HOLDS.ordinal() ? Ageing.mix(base, Ageing.ASH_D, .25F) : Ageing.FRESH;
        if (at != Place.HOLDS.ordinal() && look.over <= 0) return map.h3[i] < b * 7 ? Ageing.mix(base, Ageing.ash(map.mottle[i], map.h2[i]), .8F) : Ageing.FRESH;
        b *= 3.2F;
        int c = b < Ageing.SETTLED ? Ageing.tone(Stuff.FLESH, base, b, map.h1[i], map.h2[i], map.h3[i], map.mottle[i], .35F, 0) : 0;
        return b < Ageing.EDGE || b < Ageing.SETTLED && map.h3[i] > (b - Ageing.EDGE) / Ageing.FLECKS ? c : Ageing.ash(map.mottle[i], map.h2[i]);
    }
    /** From a pixel to the nearer of the two spots mirrored across the body. */
    private static float near(BodyMap map, int i, float x, float y, float z) {
        float dx = Math.abs(map.x[i]) - x, dy = map.y[i] - y, dz = map.z[i] - z;
        return Mth.sqrt(dx * dx + dy * dy + dz * dz);
    }

    // ---- Letting go of them

    @EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
    public static final class Keeper {
        private Keeper() {}
        @SubscribeEvent
        public static void tick(ClientTickEvent.Post event) {
            var level = Minecraft.getInstance().level;
            if (PAINTS.isEmpty()) return;
            for (Iterator<Paint> it = PAINTS.values().iterator(); it.hasNext(); ) {
                Paint p = it.next();
                if (level != null && level.getGameTime() - p.used < KEPT && level.getGameTime() >= p.used) continue;
                release(p.id);
                it.remove();
            }
            if (PAINTS.isEmpty()) UNREADABLE.clear();
        }
        @SubscribeEvent
        public static void frame(net.neoforged.neoforge.client.event.RenderFrameEvent.Pre event) { AgedSkin.frame(); }
    }
}

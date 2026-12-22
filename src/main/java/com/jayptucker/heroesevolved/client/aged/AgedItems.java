package com.jayptucker.heroesevolved.client.aged;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.ClientAged;
import com.jayptucker.heroesevolved.compat.iris.IrisLink;
import com.jayptucker.heroesevolved.entropy.Place;
import com.jayptucker.heroesevolved.entropy.Places;
import com.jayptucker.heroesevolved.entropy.Stuff;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * What a body holds, going old from the grip up: the item is drawn once more, its own model's faces kept instead of drawn,
 * and laid back over it with aged pixels painted on a copy of each sprite ({@link Ageing}). Works for anything whose model is
 * made of sprites, in any hand and in first person ({@code mixin/AgedItemMixin}). An item with a renderer of its own (a
 * trident, a gun) is tinted instead; one that has given way isn't drawn at all.
 */
public final class AgedItems {
    private record Key(int entity, boolean left, TextureAtlasSprite sprite) {}
    private static final class Paint {
        final DynamicTexture texture; final ResourceLocation id; long shown = Long.MIN_VALUE, used;
        Paint(DynamicTexture texture, ResourceLocation id) { this.texture = texture; this.id = id; }
    }
    private static final Map<Key, Paint> PAINTS = new HashMap<>();
    private static int made;
    private static boolean drawing;

    private AgedItems() {}

    /** Whether it isn't there to be drawn. */
    public static boolean gone(LivingEntity holder) { return !drawing && ClientAged.gone(holder, Place.HOLDS); }

    /** The whole of it browned, for a model that can't be read. */
    public static MultiBufferSource tinted(LivingEntity holder, ItemStack stack, MultiBufferSource buffers) {
        if (drawing || holder == null || stack.isEmpty()) return buffers;
        ClientAged.Body b = ClientAged.get(holder.getId());
        if (b == null && !AshBodies.busy() || b != null && b.state[0] == Places.FRESH) return buffers;
        if (!Minecraft.getInstance().getItemRenderer().getModel(stack, holder.level(), holder, 0).isCustomRenderer()) return buffers;
        float now = holder.level().getGameTime(), k = b == null ? 1 : b.done(0, now) * (1 - b.clean(now));
        return type -> new Browned(buffers.getBuffer(type), Mth.lerp(k, 1, .62F), Mth.lerp(k, 1, .42F), Mth.lerp(k, 1, .30F));
    }

    public static void draw(LivingEntity holder, ItemStack stack, ItemDisplayContext context, boolean left, PoseStack pose, MultiBufferSource buffers, int light) {
        if (drawing || holder == null || stack.isEmpty() || IrisLink.shadowPass()) return;
        ClientAged.Body b = ClientAged.get(holder.getId());
        AshBodies.Turn ash = AshBodies.drawing();
        if (ash == null && (b == null || b.state[0] == Places.FRESH)) return;
        Minecraft mc = Minecraft.getInstance();
        float now = holder.level().getGameTime() + mc.getTimer().getGameTimeDeltaPartialTick(false);
        ItemStack plain = stack.copy();
        plain.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, false);
        Faces faces = new Faces();
        drawing = true;
        try { mc.getItemRenderer().renderStatic(holder, plain, context, left, pose, type -> faces, holder.level(), light, OverlayTexture.NO_OVERLAY, holder.getId() + context.ordinal()); }
        finally { drawing = false; }
        for (var e : faces.faces.entrySet()) {
            ResourceLocation id = paint(new Key(holder.getId(), left, e.getKey()), b, Stuff.of(stack, Stuff.WOOD), now, ash);
            if (id == null) continue;
            VertexConsumer out = buffers.getBuffer(AgedSkin.type(id));
            for (float[] f : e.getValue()) for (int i = 0; i < 4; i++)
                out.addVertex(f[i * 5], f[i * 5 + 1], f[i * 5 + 2]).setColor(255, 255, 255, 255).setUv(f[i * 5 + 3], f[i * 5 + 4]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(f[20], f[21], f[22]);
        }
    }

    private static ResourceLocation paint(Key key, ClientAged.Body b, Stuff of, float now, AshBodies.Turn ash) {
        int w = key.sprite.contents().width(), h = key.sprite.contents().height();
        if (w > 128 || h > 128) return null;
        Paint p = PAINTS.computeIfAbsent(key, k -> {
            DynamicTexture texture = new DynamicTexture(new NativeImage(w, h, true));
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "aged_item/" + made++);
            Minecraft.getInstance().getTextureManager().register(id, texture);
            return new Paint(texture, id);
        });
        p.used = (long) now;
        float done = b == null || b.state[0] == Places.FRESH ? 0 : b.done(0, now), dying = b == null ? 0 : b.dying(now), clean = b == null ? 0 : b.clean(now), spent = b != null && b.worn ? .6F : 0;
        long want = ((Math.round(done * 64) * 64L + Math.round(dying * 8)) * 64 + Math.round(clean * 24)) * 256 + (ash == null ? 0 : 1 + Math.round(ash.ash() * 20) * 2 + Math.round(ash.fallen() * 40) * 50) + of.ordinal() * 7919L * 100003;
        if (want == p.shown) return p.id;
        NativeImage from = key.sprite.contents().getOriginalImage(), to = p.texture.getPixels();
        if (to == null) return null;
        float reach = done * (.85F + Ageing.SETTLED + .24F);
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int c = from.getPixelRGBA(x, y), base = (c & 255) << 16 | c & 0xFF00 | c >> 16 & 255, i = y * w + x, col = Ageing.FRESH;
            if (c >>> 24 > 25) {
                // Up from the grip, which is the corner a tool is held by.
                float along = ((x + .5F) / w + (h - y - .5F) / h) * .425F, wob = Ageing.ragged(x * .0625 * 16 / w + 3, y * .0625 * 16 / h, .3), m = Ageing.mottle(x * 1.0 / w, y * 1.0 / h, 4), h1 = Ageing.hash(311, i), h2 = Ageing.hash(312, i);
                if (done > 0 && h1 >= clean) col = Ageing.tone(of, base, reach - along + wob * .7F, h1, h2, Ageing.hash(313, i), m, dying, spent);
                if (ash != null && h1 * .6F + m * .4F < ash.ash() * 1.05F) col = Ageing.mix(Ageing.ash(m, h2), Ageing.dim(Ageing.ASH, .5F + .9F * Ageing.light(base)), .45F);
                if (ash != null && 1 - along + wob > 1.1F - ash.fallen() * 1.6F) col = Ageing.FRESH;
            }
            to.setPixelRGBA(x, y, col == Ageing.FRESH ? 0 : Ageing.abgr(col, 255));
        }
        p.texture.upload();
        p.shown = want;
        return p.id;
    }

    /** Keeps an item's faces by sprite instead of drawing them: x, y, z, u, v (over the sprite) four times, then the normal. */
    private static final class Faces implements VertexConsumer {
        final Map<TextureAtlasSprite, List<float[]>> faces = new LinkedHashMap<>();
        @Override
        public void putBulkData(PoseStack.Pose pose, BakedQuad quad, float[] bright, float r, float g, float b, float a, int[] lights, int overlay, boolean colours) {
            TextureAtlasSprite s = quad.getSprite();
            int[] v = quad.getVertices();
            int stride = v.length / 4;
            float[] f = new float[23];
            Vector3f at = new Vector3f();
            for (int i = 0; i < 4; i++) {
                pose.pose().transformPosition(Float.intBitsToFloat(v[i * stride]), Float.intBitsToFloat(v[i * stride + 1]), Float.intBitsToFloat(v[i * stride + 2]), at);
                f[i * 5] = at.x; f[i * 5 + 1] = at.y; f[i * 5 + 2] = at.z;
                f[i * 5 + 3] = Mth.clamp((Float.intBitsToFloat(v[i * stride + 4]) - s.getU0()) / (s.getU1() - s.getU0()), .002F, .998F);
                f[i * 5 + 4] = Mth.clamp((Float.intBitsToFloat(v[i * stride + 5]) - s.getV0()) / (s.getV1() - s.getV0()), .002F, .998F);
            }
            var n = quad.getDirection().getNormal();
            pose.transformNormal(n.getX(), n.getY(), n.getZ(), at);
            f[20] = at.x; f[21] = at.y; f[22] = at.z;
            faces.computeIfAbsent(s, k -> new ArrayList<>()).add(f);
        }
        @Override public VertexConsumer addVertex(float x, float y, float z) { return this; }
        @Override public VertexConsumer setColor(int r, int g, int b, int a) { return this; }
        @Override public VertexConsumer setUv(float u, float v) { return this; }
        @Override public VertexConsumer setUv1(int u, int v) { return this; }
        @Override public VertexConsumer setUv2(int u, int v) { return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { return this; }
    }
    private record Browned(VertexConsumer inner, float r, float g, float b) implements VertexConsumer {
        @Override public VertexConsumer addVertex(float x, float y, float z) { inner.addVertex(x, y, z); return this; }
        @Override public VertexConsumer setColor(int red, int green, int blue, int a) { inner.setColor((int) (red * r), (int) (green * g), (int) (blue * b), a); return this; }
        @Override public VertexConsumer setUv(float u, float v) { inner.setUv(u, v); return this; }
        @Override public VertexConsumer setUv1(int u, int v) { inner.setUv1(u, v); return this; }
        @Override public VertexConsumer setUv2(int u, int v) { inner.setUv2(u, v); return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { inner.setNormal(x, y, z); return this; }
    }

    @EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
    public static final class Keeper {
        private Keeper() {}
        @SubscribeEvent
        public static void tick(ClientTickEvent.Post event) {
            if (PAINTS.isEmpty()) return;
            var level = Minecraft.getInstance().level;
            PAINTS.values().removeIf(p -> {
                if (level != null && Math.abs(level.getGameTime() - p.used) < 120) return false;
                Minecraft.getInstance().getTextureManager().release(p.id);
                return true;
            });
        }
    }
}

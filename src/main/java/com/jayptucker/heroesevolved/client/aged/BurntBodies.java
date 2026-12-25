package com.jayptucker.heroesevolved.client.aged;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.hole.UndoneFilm;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import org.jetbrains.annotations.Nullable;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A body burning down to the bone, in whatever pose it is in, in the fire at the end of the ending that is undone
 * ({@link UndoneFilm#burnt}): the skin and every piece of armour char from the side the fire is on, go to embers and then
 * to nothing, a pixel at a time, and there is a skeleton standing in them. The body is drawn by its own renderer with its
 * colours thrown away, as {@link AshBodies} does it; what is kept is its own texture, painted again. How far gone it is
 * comes from the film and nothing else, so it all comes back as time does.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class BurntBodies {
    private BurntBodies() {}

    private record Key(int entity, ResourceLocation texture, boolean left) {}
    private static final class Paint {
        final BodyMap map; final int[] base; final DynamicTexture texture; final ResourceLocation id;
        int shown = -1; long used;
        Paint(BodyMap map, int[] base, DynamicTexture texture, ResourceLocation id) { this.map = map; this.base = base; this.texture = texture; this.id = id; }
    }
    private static final Map<Key, Paint> PAINTS = new LinkedHashMap<>();
    private static final ResourceLocation BONES = ResourceLocation.withDefaultNamespace("textures/entity/skeleton/skeleton.png");
    private static @Nullable ModelPart bones;

    /** How far gone whoever is being drawn is: 0 nobody, 1 to the bone, 2 when there is nothing left (UndoneGeometry.burnt). */
    private static float drawing;
    /** Not burning, but coming apart into their own light: whoever came back, once none of that ever happened (UndoneFilm.never). */
    private static boolean golden;

    static boolean busy() { return drawing > 0; }

    /** What is burning goes through here: our own paint as it is, what they hold blackened, and nothing else. */
    private record Only(MultiBufferSource inner) implements MultiBufferSource {
        @Override public VertexConsumer getBuffer(RenderType type) {
            if (AgedSkin.ours(type) || type == RenderType.entityCutoutNoCull(BONES)) return inner.getBuffer(type);
            boolean held = type == Sheets.cutoutBlockSheet() || type == Sheets.solidBlockSheet() || type == Sheets.translucentCullBlockSheet() || type == Sheets.translucentItemSheet();
            if (golden) return held && drawing < .4F ? inner.getBuffer(type) : AshBodies.NONE;
            float left = 1 - Mth.clamp(drawing * 2.2F, 0, 1);
            return held && drawing < .75F ? new Charred(inner.getBuffer(type), .06F + .94F * left) : AshBodies.NONE;
        }
    }
    private record Charred(VertexConsumer inner, float left) implements VertexConsumer {
        @Override public VertexConsumer addVertex(float x, float y, float z) { inner.addVertex(x, y, z); return this; }
        @Override public VertexConsumer setColor(int r, int g, int b, int a) { inner.setColor((int) (r * left), (int) (g * left * left), (int) (b * left * left), a); return this; }
        @Override public VertexConsumer setUv(float u, float v) { inner.setUv(u, v); return this; }
        @Override public VertexConsumer setUv1(int u, int v) { inner.setUv1(u, v); return this; }
        @Override public VertexConsumer setUv2(int u, int v) { inner.setUv2(u, v); return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { inner.setNormal(x, y, z); return this; }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void render(RenderLivingEvent.Pre<?, ?> event) {
        if (busy()) return;
        LivingEntity e = event.getEntity();
        float never = UndoneFilm.never(e, event.getPartialTick()), burnt = never > 0 ? never : UndoneFilm.burnt(e, event.getPartialTick());
        if (burnt <= 0) return;
        event.setCanceled(true);
        if (burnt >= 2) return;
        drawing = burnt;
        golden = never > 0;
        try {
            float partial = event.getPartialTick();
            // In the light of it, more and more.
            int was = event.getPackedLight(), lit = LightTexture.pack(Math.max(LightTexture.block(was), Math.round(15 * Math.min(1, burnt * 4))), LightTexture.sky(was));
            ((LivingEntityRenderer) event.getRenderer()).render(e, Mth.rotLerp(partial, e.yRotO, e.getYRot()), partial, event.getPoseStack(), new Only(event.getMultiBufferSource()), lit);
        } finally { drawing = 0; golden = false; }
    }

    /** Its own skin, and the bones in it (from {@link AgeLayer}, on every body there is). */
    static void body(LivingEntity e, Model model, ResourceLocation texture, PoseStack pose, MultiBufferSource buffers, int light) {
        if (!golden && model instanceof HumanoidModel<?> body && drawing > .22F) bones(body, pose, buffers.getBuffer(RenderType.entityCutoutNoCull(BONES)));
        worn(e, model, texture, pose, buffers, light, false);
    }

    /** One texture of what is over it. */
    static void worn(LivingEntity e, Model model, ResourceLocation texture, PoseStack pose, MultiBufferSource buffers, int light, boolean over) {
        if (drawing >= 1.02F) return;
        // (Whoever came back goes in what the fire had left of their armour: SearedArmor.)
        boolean seared = golden && over;
        if (seared) SearedArmor.halves(model, left -> put(of(e, model, texture, left, true), model, pose, buffers, light, true));
        else put(of(e, model, texture, false, false), model, pose, buffers, light, over);
    }
    private static void put(@Nullable ResourceLocation id, Model model, PoseStack pose, MultiBufferSource buffers, int light, boolean over) {
        if (id != null) model.renderToBuffer(pose, buffers.getBuffer(over ? AgedSkin.over(id) : AgedSkin.type(id)), light, OverlayTexture.NO_OVERLAY, -1);
    }

    private static final float THIN = .9F;
    private static void bones(HumanoidModel<?> body, PoseStack pose, VertexConsumer out) {
        if (bones == null) bones = Minecraft.getInstance().getEntityModels().bakeLayer(ModelLayers.SKELETON);
        // Lit through by it; and blackening, once there is nothing else left to burn.
        float hot = Mth.clamp(drawing - 1, 0, 1), pulse = .92F + .08F * Mth.sin(drawing * 40);
        int tint = net.minecraft.util.FastColor.ARGB32.colorFromFloat(1, Mth.lerp(hot, 1, .95F) * pulse, Mth.lerp(hot, .86F, .5F) * pulse, Mth.lerp(hot, .66F, .22F) * pulse);
        bone(bones.getChild("head"), body.head, 0, 4 * (1 - THIN) * -1, THIN, pose, out, tint);
        bone(bones.getChild("body"), body.body, 0, 6 * (1 - THIN), THIN, pose, out, tint);
        bone(bones.getChild("right_arm"), body.rightArm, -1, 0, 1, pose, out, tint);
        bone(bones.getChild("left_arm"), body.leftArm, 1, 0, 1, pose, out, tint);
        bone(bones.getChild("right_leg"), body.rightLeg, 0, 0, 1, pose, out, tint);
        bone(bones.getChild("left_leg"), body.leftLeg, 0, 0, 1, pose, out, tint);
    }
    private static void bone(ModelPart bone, ModelPart in, float x, float y, float size, PoseStack pose, VertexConsumer out, int tint) {
        pose.pushPose();
        in.translateAndRotate(pose);
        pose.translate(x / 16, y / 16, 0);
        pose.scale(size, size, size);
        bone.setPos(0, 0, 0);
        bone.setRotation(0, 0, 0);
        bone.render(pose, out, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, tint);
        pose.popPose();
    }

    // ---- The paint

    private static @Nullable ResourceLocation of(LivingEntity e, Model model, ResourceLocation texture, boolean left, boolean seared) {
        Key key = new Key(e.getId(), texture, left);
        Paint p = PAINTS.get(key);
        if (p == null) {
            int[] base = AgedSkin.read(texture), size = AgedSkin.size(texture);
            BodyMap map = base == null || size == null ? null : BodyMap.of(model, size[0], size[1]);
            if (map == null) return null;
            if (seared) base = SearedArmor.left(map, base, left);
            DynamicTexture on = new DynamicTexture(new NativeImage(size[0], size[1], true));
            ResourceLocation id = AgedSkin.name();
            Minecraft.getInstance().getTextureManager().register(id, on);
            PAINTS.put(key, p = new Paint(map, base, on, id));
        }
        p.used = e.level().getGameTime();
        int now = Math.round(drawing * 160);
        if (now != p.shown) { paint(p, drawing); p.shown = now; }
        return p.id;
    }

    private static final int CHAR = 0x17110F, CHAR_L = 0x2E2420, SCORCH = 0x6B3A1E, EMBER = 0xE8420C, HEAT = 0xFFA23A, WHITE_HOT = 0xFFF1CF;

    private static final int GOLD = 0xFFC44A, PALE = 0xFFF0B8;

    private static void paint(Paint p, float burnt) {
        NativeImage to = p.texture.getPixels();
        if (to == null) return;
        BodyMap map = p.map;
        for (int i = 0; i < map.w * map.h; i++) {
            int base = p.base[i], px = 0;
            if (map.place[i] >= 0 && base >>> 24 > 25) {
                if (golden) {
                    // From the feet up, a pixel at a time, each of them gold as it goes.
                    float left = .1F + .74F * Mth.clamp((map.y[i] - map.foot) / map.tall, 0, 1) + .16F * map.h1[i] - burnt;
                    if (left > 0) px = Ageing.abgr(left < .035F ? PALE : left < .13F ? Ageing.mix(GOLD, base & 0xFFFFFF, (left - .035F) / .095F) : base & 0xFFFFFF, 255);
                    to.setPixelRGBA(i % map.w, i / map.w, px);
                    continue;
                }
                // The side of it that faces the fire goes first (they are turned to it), in patches, from their edges in.
                float side = Mth.clamp(.5F + .5F * map.z[i] / Math.max(.05F, map.deep), 0, 1), order = .34F * side + .48F * map.mottle[i] + .18F * map.h1[i];
                float x = burnt * 1.62F - order * .95F;
                if (x < .6F) px = Ageing.abgr(tone(base & 0xFFFFFF, x, map.h2[i], map.h3[i]), 255);
            }
            to.setPixelRGBA(i % map.w, i / map.w, px);
        }
        p.texture.upload();
    }
    private static int tone(int base, float x, float h2, float h3) {
        if (x < 0) return Ageing.mix(base, SCORCH, .25F * Mth.clamp(1 + x * 3, 0, 1));
        if (x < .2F) return Ageing.mix(Ageing.mix(base, SCORCH, .25F + x * 2.4F), CHAR, x * 5);
        int coal = Ageing.mix(CHAR, CHAR_L, h2);
        if (x < .46F) return h3 > .9F - .5F * (x - .2F) ? Ageing.mix(coal, EMBER, .75F) : coal;
        if (x < .54F) return Ageing.mix(EMBER, HEAT, (x - .46F) / .08F);
        return Ageing.mix(HEAT, WHITE_HOT, (x - .54F) / .06F);
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (PAINTS.isEmpty()) return;
        var level = Minecraft.getInstance().level;
        for (Iterator<Paint> it = PAINTS.values().iterator(); it.hasNext(); ) {
            Paint p = it.next();
            if (level != null && Math.abs(level.getGameTime() - p.used) < 60) continue;
            AgedSkin.release(p.id);
            it.remove();
        }
    }
}

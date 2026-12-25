package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.helix.EclipseArmour;
import com.jayptucker.heroesevolved.helix.HelixItems;
import com.jayptucker.heroesevolved.ore.Gift;
import com.jayptucker.heroesevolved.ore.OreItems;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidArmorModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ArmorStandRenderer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

import static com.jayptucker.heroesevolved.client.ArmourBoxes.ARMS;
import static com.jayptucker.heroesevolved.client.ArmourBoxes.LEGS;
import static com.jayptucker.heroesevolved.client.ArmourBoxes.at;
import static com.jayptucker.heroesevolved.client.ArmourBoxes.limbs;
import static com.jayptucker.heroesevolved.client.ArmourBoxes.mesh;
import static com.jayptucker.heroesevolved.client.ArmourBoxes.one;
import static com.jayptucker.heroesevolved.client.ArmourBoxes.pair;
import static com.jayptucker.heroesevolved.client.ArmourBoxes.twin;

/**
 * The Eclipse armour's own model (Trello #247; made again December 25, 2026, for 2.0). Its one idea is totality: black plate
 * is the moon, and light only ever comes from behind it. The seams, the edges and the great ring are the armour's resource
 * made visible: dull gilt while it is dormant, lit white-gold by {@link SeamLayer} as each piece fills.
 * <ul>
 *   <li><b>Helmet:</b> a gilt crescent on the brow, a sweep down each side of the head and one lit slit (one opening, not
 *   two: two read as a face).</li>
 *   <li><b>Chestplate:</b> the eclipsed sun, a black disc standing off its own ring, and behind the shoulders the
 *   <b>corona</b>: a thin ring of rays, as wide as the wearer. The disc takes the colour of the core fitted in it
 *   ({@code ore/Gifts}). Layered pauldrons, and a crescent blade off each forearm.</li>
 *   <li><b>Leggings:</b> a tasset round each thigh, a crescent on each knee, a split tail behind.</li>
 *   <li><b>Boots:</b> a cuff, a lit ridge down the shin and a pointed toe.</li>
 * </ul>
 * The boxes are written with {@link ArmourBoxes}, and {@code tools/generate-eclipse-armour-textures.py} reads them from here.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class EclipseArmourModels {
    static final ModelLayerLocation OUTER = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "eclipse_armour"), "outer"),
            INNER = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "eclipse_armour"), "inner");
    /** The seams alone, drawn full bright over the armour as it holds Corona. */
    static final ResourceLocation SEAMS_OUTER = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "textures/models/armor/eclipse_seams_layer_1.png"),
            SEAMS_INNER = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "textures/models/armor/eclipse_seams_layer_2.png"),
            /** The disc on the chest, in white: drawn in the colour of the core that is in it. */
            CORE = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "textures/models/armor/eclipse_core_layer_1.png");

    private static HumanoidArmorModel<LivingEntity> outer, inner;

    private EclipseArmourModels() {}

    /** The helmet, the chestplate and the boots. */
    static LayerDefinition eclipseOuter() {
        MeshDefinition mesh = mesh(.65F, .45F, .42F, .4F);
        PartDefinition root = mesh.getRoot(), head = root.getChild("head"), body = root.getChild("body");
        PartDefinition[] arms = limbs(root, ARMS), legs = limbs(root, LEGS);
        one(head, "crescent", 32, 11, -3.5F, -10.6F, -5, 7, 4, 1, 0, 0, -.2F);
        one(head, "visor", 100, 24, -4, -5.4F, -5.1F, 8, 2, 1, .5F, 0, 0);
        twin(head, "cheek", 107, 17, -5, -4, -5, 3, 4, 3, .1F, .3F, 0);
        twin(head, "sweep", 90, 0, -.5F, -1, 0, 1, 2, 8, 0, 0, 0, at(-4.8F, -6.4F, -4.2F, 14, 0, 0));
        one(body, "breast", 56, 19, -4, .8F, -3.2F, 8, 5, 1, .1F, 0, 0);
        one(body, "ring", 110, 10, -3, .8F, -3.9F, 6, 6, 1, .1F, .1F, -.2F);
        one(body, "moon", 118, 23, -2, 1.8F, -4, 4, 4, 1, .15F, .15F, 0);
        one(body, "fauld", 86, 24, -3, 7.2F, -3, 6, 4, 1, .4F, 0, 0);
        one(body, "corona", 52, 0, -9, -8.5F, 4.7F, 18, 18, 1, .3F, .3F, -.35F);
        one(body, "spine", 32, 0, -2, .4F, 2.2F, 4, 9, 2, .2F, 0, .2F);
        one(body, "mount", 0, 0, -1, 4, 4, 2, 5, 1, 0, 0, .1F);
        pair(arms, "pauldron", 90, 10, -4, -3, -2.5F, 5, 3, 5, .35F, .1F, .35F, at(0, 0, 0, 0, 0, -10));
        pair(arms, "rim", 85, 18, -4, 0, -2.5F, 5, 1, 5, .15F, .2F, .15F, at(0, 0, 0, 0, 0, -10));
        pair(arms, "vambrace", 108, 0, -3, 4, -2, 4, 6, 4, .6F, 0, .6F);
        pair(arms, "blade", 44, 0, -4.3F, 3.4F, -1.5F, 1, 6, 3, -.2F, 0, 0);
        pair(legs, "cuff", 70, 21, -2, 6.4F, -2, 4, 2, 4, .65F, .1F, .65F);
        pair(legs, "ridge", 24, 0, -1, 5.4F, -3.2F, 2, 5, 1, 0, .1F, 0);
        pair(legs, "toe", 100, 0, -2, 10, -3.7F, 4, 2, 2, .3F, 0, 0);
        return LayerDefinition.create(mesh, 128, 64);
    }

    /** The leggings: a belt, a tasset round each thigh, a crescent on each knee and a long split tail behind. */
    static LayerDefinition eclipseInner() {
        MeshDefinition mesh = mesh(.4F, .36F, .4F, .3F);
        PartDefinition root = mesh.getRoot(), body = root.getChild("body");
        PartDefinition[] legs = limbs(root, LEGS);
        one(body, "belt", 58, 0, -4, 9.6F, -2, 8, 2, 4, .55F, .1F, .55F);
        one(body, "clasp", 24, 0, -1, 9.4F, -3.4F, 2, 2, 1, .2F, .2F, 0);
        pair(legs, "tasset", 42, 0, -2, 0, -2, 4, 5, 4, .6F, .1F, .6F);
        pair(legs, "tail", 32, 0, -2, 0, 0, 4, 9, 1, .2F, 0, -.3F, at(0, .2F, 2.4F, 5, 0, 0));
        pair(legs, "knee", 0, 0, -1.5F, 5, -3.1F, 3, 3, 1, .1F, 0, 0);
        return LayerDefinition.create(mesh, 128, 64);
    }

    @SubscribeEvent
    public static void layers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(OUTER, EclipseArmourModels::eclipseOuter);
        event.registerLayerDefinition(INNER, EclipseArmourModels::eclipseInner);
    }

    @SubscribeEvent
    public static void addLayers(EntityRenderersEvent.AddLayers event) {
        outer = inner = null;
        for (var skin : event.getSkins()) {
            PlayerRenderer renderer = event.getSkin(skin);
            if (renderer != null) renderer.addLayer(new SeamLayer<>(renderer));
        }
        ArmorStandRenderer stand = event.getRenderer(EntityType.ARMOR_STAND);
        if (stand != null) stand.addLayer(new SeamLayer<>(stand));
    }

    static HumanoidArmorModel<LivingEntity> model(boolean legs) {
        Minecraft mc = Minecraft.getInstance();
        if (legs) return inner != null ? inner : (inner = new HumanoidArmorModel<>(mc.getEntityModels().bakeLayer(INNER)));
        return outer != null ? outer : (outer = new HumanoidArmorModel<>(mc.getEntityModels().bakeLayer(OUTER)));
    }

    @SubscribeEvent
    public static void extensions(RegisterClientExtensionsEvent event) {
        event.registerItem(new IClientItemExtensions() {
            @Override
            public HumanoidModel<?> getHumanoidArmorModel(LivingEntity entity, ItemStack stack, EquipmentSlot slot, HumanoidModel<?> original) {
                return model(slot == EquipmentSlot.LEGS);
            }
        }, HelixItems.ECLIPSE_HELM.get(), HelixItems.ECLIPSE_CUIRASS.get(), HelixItems.ECLIPSE_GREAVES.get(), HelixItems.ECLIPSE_SABATONS.get());
    }

    /** A charged piece's icon shows its lit seams ({@code models/item/eclipse_*.json}'s override on {@code charged}). */
    @SubscribeEvent
    public static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            for (var piece : java.util.List.of(HelixItems.ECLIPSE_HELM, HelixItems.ECLIPSE_CUIRASS, HelixItems.ECLIPSE_GREAVES, HelixItems.ECLIPSE_SABATONS))
                ItemProperties.register(piece.get(), ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "charged"),
                        (stack, level, entity, seed) -> EclipseArmour.charge(stack) > 0 ? 1 : 0);
        });
    }

    /** What glows on worn armour, any of it ({@link Seams}). */
    public static RenderType seams(ResourceLocation texture) { return Seams.of(texture); }

    /** How many lit pieces' seams have been drawn (the suit preview checks the glow really draws). */
    public static int seamsDrawn;

    /**
     * The seams, drawn again full bright over every charged piece, as bright as it is full (a third lit when nearly
     * spent, all of it when full), breathing a little. Players and armour stands both draw it.
     */
    static final class SeamLayer<T extends LivingEntity, M extends HumanoidModel<T>> extends RenderLayer<T, M> {
        SeamLayer(RenderLayerParent<T, M> parent) { super(parent); }

        @Override
        @SuppressWarnings("unchecked")
        public void render(PoseStack pose, MultiBufferSource buffers, int light, T entity, float swing, float amount,
                           float partial, float age, float yaw, float pitch) {
            // (Burnt through, it is out: client/aged/SearedArmor.)
            if (entity.isInvisible() || com.jayptucker.heroesevolved.client.hole.UndoneFilm.seared(entity, partial) > .25F) return;
            for (EquipmentSlot slot : EclipseArmour.ORDER) {
                ItemStack stack = entity.getItemBySlot(slot);
                float glow = EclipseArmour.glow(stack);
                if (glow <= 0) continue;
                glow *= 0.9F + 0.1F * Mth.sin(age * 0.12F + slot.ordinal());
                boolean legs = slot == EquipmentSlot.LEGS;
                HumanoidArmorModel<LivingEntity> model = model(legs);
                ((HumanoidModel<LivingEntity>) (HumanoidModel<?>) getParentModel()).copyPropertiesTo(model);
                ArmourBoxes.show(model, slot);
                int c = Mth.clamp(Math.round(255 * glow), 0, 255);
                seamsDrawn++;
                model.renderToBuffer(pose, buffers.getBuffer(Seams.of(legs ? SEAMS_INNER : SEAMS_OUTER)), 0xF000F0,
                        OverlayTexture.NO_OVERLAY, 0xFF000000 | c << 16 | c << 8 | c);
                Gift core = slot == EquipmentSlot.CHEST ? stack.get(OreItems.CORE.get()) : null;
                if (core != null) model.renderToBuffer(pose, buffers.getBuffer(Seams.of(CORE)), 0xF000F0, OverlayTexture.NO_OVERLAY, 0xFF000000 | core.color);
            }
        }
    }

    /**
     * Vanilla's eyes (full bright, added on top, no depth written) with the armour's own layering. Armour draws pulled a
     * hair toward the camera ({@code VIEW_OFFSET_Z_LAYERING}, as its glint does), so plain eyes over the same model sat
     * just behind it, failed the depth test and never showed. Both sides, as armour draws.
     */
    private static final class Seams extends RenderType {
        private static final java.util.function.Function<ResourceLocation, RenderType> TYPES = net.minecraft.Util.memoize(texture ->
                create(HeroesEvolved.MOD_ID + "_eclipse_seams", com.mojang.blaze3d.vertex.DefaultVertexFormat.NEW_ENTITY,
                        com.mojang.blaze3d.vertex.VertexFormat.Mode.QUADS, 1536, false, true, CompositeState.builder()
                                .setShaderState(RENDERTYPE_EYES_SHADER)
                                .setTextureState(new TextureStateShard(texture, false, false))
                                .setTransparencyState(ADDITIVE_TRANSPARENCY)
                                .setWriteMaskState(COLOR_WRITE)
                                .setCullState(NO_CULL)
                                .setLayeringState(VIEW_OFFSET_Z_LAYERING)
                                .createCompositeState(false)));

        static RenderType of(ResourceLocation texture) { return TYPES.apply(texture); }

        private Seams(String name, com.mojang.blaze3d.vertex.VertexFormat format, com.mojang.blaze3d.vertex.VertexFormat.Mode mode,
                      int size, boolean crumbling, boolean sort, Runnable setup, Runnable clear) {
            super(name, format, mode, size, crumbling, sort, setup, clear);
        }
    }
}

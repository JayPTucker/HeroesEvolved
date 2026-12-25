package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.helix.EclipseArmour;
import com.jayptucker.heroesevolved.helix.HelixItems;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidArmorModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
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

/**
 * The Eclipse armour's own model (Trello #247), built by the armor skill's rules: Helix Plates (deep teal-black steel
 * with a lit top edge and a shadowed foot) over the netherite piece underneath, which shows dark between them as the
 * under-layer, and the seams where plate meets plate are the armour's resource made visible: dark while it is dormant,
 * lit white-gold by {@link SeamLayer} as each piece fills.
 * <ul>
 *   <li><b>Helm:</b> a low crest from brow to nape (it rises less than a pixel past the crown, so from behind it is a
 *   ridge, not a horn) and a visor band standing off the face with one lit slit across it (one opening, not two: two
 *   read as a face).</li>
 *   <li><b>Cuirass:</b> a raised breastplate with the emblem standing off it, the eclipsed sun (a dark disc whose seam
 *   ring is the corona), a backplate down the spine, a two-lame pauldron on each shoulder and a vambrace on each
 *   forearm.</li>
 *   <li><b>Greaves:</b> a tasset round each thigh and a plate on each knee.</li>
 *   <li><b>Sabatons:</b> a cuff, a toe cap and a thick sole.</li>
 * </ul>
 * The texture is 128x64 with vanilla's layout in the corner; every detail box below is listed again, with the same
 * texture offset and size, in {@code tools/generate-eclipse-armour-textures.py} ({@code OUTER}, {@code INNER}), which
 * checks that the two agree and that no two boxes share texture. Change both together.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class EclipseArmourModels {
    static final ModelLayerLocation OUTER = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "eclipse_armour"), "outer"),
            INNER = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "eclipse_armour"), "inner");
    /** The seams alone, drawn full bright over the armour as it holds Corona. */
    static final ResourceLocation SEAMS_OUTER = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "textures/models/armor/eclipse_seams_layer_1.png"),
            SEAMS_INNER = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "textures/models/armor/eclipse_seams_layer_2.png");

    private static HumanoidArmorModel<LivingEntity> outer, inner;

    private EclipseArmourModels() {}

    /** Vanilla's armour mesh with each part at its own inflation and no hat box (its texture is the details' room). */
    private static MeshDefinition mesh(float head, float body, float arms, float legs) {
        MeshDefinition mesh = HumanoidArmorModel.createBodyLayer(new CubeDeformation(body));
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0)
                .addBox(-4, -8, -4, 8, 8, 8, new CubeDeformation(head)), PartPose.ZERO);
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
        root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(16, 16)
                .addBox(-4, 0, -2, 8, 12, 4, new CubeDeformation(body)), PartPose.ZERO);
        root.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(40, 16)
                .addBox(-3, -2, -2, 4, 12, 4, new CubeDeformation(arms)), PartPose.offset(-5, 2, 0));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(40, 16).mirror()
                .addBox(-1, -2, -2, 4, 12, 4, new CubeDeformation(arms)), PartPose.offset(5, 2, 0));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(0, 16)
                .addBox(-2, 0, -2, 4, 12, 4, new CubeDeformation(legs)), PartPose.offset(-1.9F, 12, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(0, 16).mirror()
                .addBox(-2, 0, -2, 4, 12, 4, new CubeDeformation(legs)), PartPose.offset(1.9F, 12, 0));
        return mesh;
    }

    private static CubeListBuilder mirrored(CubeListBuilder builder, boolean mirror) { return mirror ? builder.mirror() : builder; }

    private static float armX(int side) { return side < 0 ? -3 : -1; }

    /** The helm, the cuirass and the sabatons. */
    static LayerDefinition outer() {
        MeshDefinition mesh = mesh(.75F, .6F, .55F, .5F);
        PartDefinition root = mesh.getRoot(), head = root.getChild("head"), body = root.getChild("body");
        head.addOrReplaceChild("crest", CubeListBuilder.create().texOffs(32, 0)
                .addBox(-.5F, -9.4F, -3.5F, 1, 1, 7), PartPose.ZERO);
        head.addOrReplaceChild("visor", CubeListBuilder.create().texOffs(32, 8)
                .addBox(-4, -5.4F, -5.05F, 8, 2, 1, new CubeDeformation(.55F, 0, 0)), PartPose.ZERO);
        body.addOrReplaceChild("breastplate", CubeListBuilder.create().texOffs(64, 0)
                .addBox(-3, 1, -3.15F, 6, 6, 1), PartPose.ZERO);
        body.addOrReplaceChild("emblem", CubeListBuilder.create().texOffs(80, 0)
                .addBox(-2, 2, -3.75F, 4, 4, 1, new CubeDeformation(0, 0, -.3F)), PartPose.ZERO);
        body.addOrReplaceChild("backplate", CubeListBuilder.create().texOffs(96, 0)
                .addBox(-3, 1, 2.15F, 6, 7, 1), PartPose.ZERO);
        for (int side = -1; side <= 1; side += 2) {
            PartDefinition arm = root.getChild(side < 0 ? "right_arm" : "left_arm");
            arm.addOrReplaceChild("pauldron", mirrored(CubeListBuilder.create().texOffs(64, 8), side > 0)
                    .addBox(armX(side), -2.6F, -2, 4, 2, 4, new CubeDeformation(.62F, .12F, .62F)), PartPose.ZERO);
            arm.addOrReplaceChild("lame", mirrored(CubeListBuilder.create().texOffs(80, 8), side > 0)
                    .addBox(armX(side), -.5F, -2, 4, 1, 4, new CubeDeformation(.59F, .08F, .59F)), PartPose.ZERO);
            arm.addOrReplaceChild("vambrace", mirrored(CubeListBuilder.create().texOffs(96, 8), side > 0)
                    .addBox(armX(side), 5, -2, 4, 3, 4, new CubeDeformation(.6F, .06F, .6F)), PartPose.ZERO);
            root.getChild(side < 0 ? "right_leg" : "left_leg").addOrReplaceChild("sabaton", mirrored(CubeListBuilder.create(), side > 0)
                    .texOffs(64, 16).addBox(-2, 6.5F, -2, 4, 1, 4, new CubeDeformation(.66F, .15F, .66F))
                    .texOffs(80, 16).addBox(-2, 11, -2, 4, 1, 4, new CubeDeformation(.62F, .25F, .62F))
                    .texOffs(96, 16).addBox(-2, 10, -3, 4, 2, 1, new CubeDeformation(.22F)), PartPose.ZERO);
        }
        return LayerDefinition.create(mesh, 128, 64);
    }

    /** The greaves: a tasset round each thigh and a plate on each knee. */
    static LayerDefinition inner() {
        MeshDefinition mesh = mesh(.45F, .45F, .45F, .42F);
        PartDefinition root = mesh.getRoot();
        for (int side = -1; side <= 1; side += 2) {
            PartDefinition leg = root.getChild(side < 0 ? "right_leg" : "left_leg");
            leg.addOrReplaceChild("tasset", mirrored(CubeListBuilder.create().texOffs(32, 0), side > 0)
                    .addBox(-2, 0, -2, 4, 4, 4, new CubeDeformation(.56F, .1F, .56F)), PartPose.ZERO);
            leg.addOrReplaceChild("knee", mirrored(CubeListBuilder.create().texOffs(48, 0), side > 0)
                    .addBox(-1.5F, 5, -2.95F, 3, 3, 1), PartPose.ZERO);
        }
        return LayerDefinition.create(mesh, 128, 64);
    }

    @SubscribeEvent
    public static void layers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(OUTER, EclipseArmourModels::outer);
        event.registerLayerDefinition(INNER, EclipseArmourModels::inner);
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
                model.setAllVisible(false);
                switch (slot) {
                    case HEAD -> model.head.visible = true;
                    case CHEST -> { model.body.visible = true; model.rightArm.visible = true; model.leftArm.visible = true; }
                    case LEGS -> { model.body.visible = true; model.rightLeg.visible = true; model.leftLeg.visible = true; }
                    default -> { model.rightLeg.visible = true; model.leftLeg.visible = true; }
                }
                int c = Mth.clamp(Math.round(255 * glow), 0, 255);
                seamsDrawn++;
                model.renderToBuffer(pose, buffers.getBuffer(Seams.of(legs ? SEAMS_INNER : SEAMS_OUTER)), 0xF000F0,
                        OverlayTexture.NO_OVERLAY, 0xFF000000 | c << 16 | c << 8 | c);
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

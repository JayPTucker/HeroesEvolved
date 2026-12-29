package com.jayptucker.heroesevolved.client.conjure;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.conjure.ConjureGeometry;
import com.jayptucker.heroesevolved.conjure.Element;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidArmorModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * Conjured armour on a player's body: Rime Mail, a glacier knight of ice plates over dark mail with swept horns, spiked
 * pauldrons and glowing eyes and core ({@link #rime}); Bedrock Mail, an earth knight of cut stone over deepslate with
 * glowing jade seams, a crested helm, boulder pauldrons and massive boots ({@link #bedrock}). Built the armor skill's way: vanilla's armour mesh just past the
 * skin, details as children of the part they belong to, textures from {@code tools/generate-conjured-armor-textures.py}.
 *
 * <p>Each piece appears on the tick the server gives it its protection ({@link ConjureGeometry}), with a bright sheen
 * that fades ({@link ConjureGeometry#FLASH}); until then the coming pieces show as a faint plan. Wear shows as cracks
 * that deepen as the piece weakens. Mountain Armor is Bedrock Mail roused: from the tick it closes, the jade blazes.</p>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class ConjuredArmorLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final ModelLayerLocation RIME_OUTER = location("rime", "outer"), RIME_INNER = location("rime", "inner"),
            BEDROCK_OUTER = location("bedrock", "outer"), BEDROCK_INNER = location("bedrock", "inner");
    private static final ResourceLocation RIME = texture("conjured_rime"), BEDROCK = texture("conjured_bedrock");
    /** Rime Mail's eyes, core and buckle gem, drawn again at full brightness (black elsewhere: the pass adds light). */
    private static final ResourceLocation RIME_GLOW = texture("conjured_rime_glow");
    /** Bedrock Mail's eye slit, gems and, dimmer, its jade seams, drawn the same way. */
    private static final ResourceLocation BEDROCK_GLOW = texture("conjured_bedrock_glow");
    /** Cracks by wear, each armour's cut to its own boxes: a first one, then across and branching, then broken up. */
    private static final ResourceLocation[] CRACKS = {texture("conjured_crack_1"), texture("conjured_crack_2"), texture("conjured_crack_3")},
            BEDROCK_CRACKS = {texture("conjured_bedrock_crack_1"), texture("conjured_bedrock_crack_2"), texture("conjured_bedrock_crack_3")};

    private final HumanoidArmorModel<AbstractClientPlayer> rimeOuter, rimeInner, bedrockOuter, bedrockInner;

    private ConjuredArmorLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent, EntityRenderersEvent.AddLayers event) {
        super(parent);
        rimeOuter = new HumanoidArmorModel<>(event.getContext().bakeLayer(RIME_OUTER));
        rimeInner = new HumanoidArmorModel<>(event.getContext().bakeLayer(RIME_INNER));
        bedrockOuter = new HumanoidArmorModel<>(event.getContext().bakeLayer(BEDROCK_OUTER));
        bedrockInner = new HumanoidArmorModel<>(event.getContext().bakeLayer(BEDROCK_INNER));
    }

    private static ModelLayerLocation location(String name, String layer) {
        return new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "conjured_" + name), layer);
    }

    private static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "textures/models/armor/" + name + ".png");
    }

    // ------------------------------------------------------------------
    // Models
    // ------------------------------------------------------------------

    @SubscribeEvent
    public static void definitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(RIME_OUTER, () -> rime(true));
        event.registerLayerDefinition(RIME_INNER, () -> rime(false));
        event.registerLayerDefinition(BEDROCK_OUTER, () -> bedrock(true));
        event.registerLayerDefinition(BEDROCK_INNER, () -> bedrock(false));
    }

    @SubscribeEvent
    public static void layers(EntityRenderersEvent.AddLayers event) {
        // Resources reloaded: copies bake their meshes again too.
        copyRimeOuter = copyRimeInner = copyBedrockOuter = copyBedrockInner = null;
        com.jayptucker.heroesevolved.client.effects.Likeness.reset();
        com.jayptucker.heroesevolved.client.SelfFigure.reset();
        com.jayptucker.heroesevolved.client.reborn.Figure.reset();
        for (PlayerSkin.Model skin : event.getSkins())
            if (event.getSkin(skin) instanceof PlayerRenderer renderer) renderer.addLayer(new ConjuredArmorLayer(renderer, event));
    }

    /** Vanilla's armour mesh just past the skin (the armor skill's thin base), the hat freed for the details' texture. */
    private static MeshDefinition base(boolean outer) {
        MeshDefinition mesh = HumanoidArmorModel.createBodyLayer(new CubeDeformation(outer ? .45F : .38F));
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-4, -8, -4, 8, 8, 8, new CubeDeformation(.6F)), PartPose.ZERO);
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
        return mesh;
    }

    /**
     * Rime Mail, a glacier knight (redesigned 5 December 2026 from the user's reference pictures of armour mods): pale
     * ice plates with a lit top edge and a deep-blue lower edge over dark frost-blue mail, so the plates read as separate
     * pieces; a silhouette of swept-back horns, crystal-spiked pauldrons and frozen shards on the back; a dark visor whose
     * eyes, with the diamond core on the chest and the belt's gem, glow ({@link #RIME_GLOW}).
     *
     * <p>The texture is 128x64 (vanilla's 64x32 layout in the top-left corner) so every detail has its own painted
     * faces. Its boxes are listed again, with the same offsets and sizes, in {@code RIME_BOXES} of
     * {@code tools/generate-conjured-armor-textures.py}: change both together. The boots and the leggings' waist sample
     * their own copies of the leg and body (texture rows 32-48), painted only where those pieces cover, so boots worn
     * alone never cover the thigh.</p>
     */
    private static LayerDefinition rime(boolean outer) {
        MeshDefinition mesh = base(outer);
        PartDefinition root = mesh.getRoot();
        PartDefinition head = root.getChild("head"), body = root.getChild("body");
        if (outer) {
            // Boots: the leg box on its own texture, painted from the shin down.
            for (int side = -1; side <= 1; side += 2)
                root.addOrReplaceChild(side < 0 ? "right_leg" : "left_leg", mirrored(CubeListBuilder.create().texOffs(0, 32), side > 0)
                        .addBox(-2, 0, -2, 4, 12, 4, new CubeDeformation(.35F)), PartPose.offset(side * 1.9F, 12, 0));
            // The helm: a brow ridge over the visor, a jaw guard below it, and two horns of ice swept up and back.
            // The brow sits right over the visor's one slit (texture row 3), so the eyes glow from under it.
            head.addOrReplaceChild("brow", CubeListBuilder.create().texOffs(64, 0).addBox(-4, -6.1F, -4.95F, 8, 1, 1), PartPose.ZERO);
            head.addOrReplaceChild("jaw", CubeListBuilder.create().texOffs(64, 2).addBox(-3.5F, -3.9F, -4.9F, 7, 3, 1), PartPose.ZERO);
            for (int side = -1; side <= 1; side += 2) {
                PartDefinition horn = head.addOrReplaceChild(side < 0 ? "horn_r" : "horn_l", mirrored(CubeListBuilder.create().texOffs(54, 0), side > 0)
                        .addBox(-1, -5, -1, 2, 5, 2), PartPose.offsetAndRotation(side * 3.1F, -7.6F, -.4F, -.45F, 0, side * .38F));
                horn.addOrReplaceChild("tip", mirrored(CubeListBuilder.create().texOffs(56, 16), side > 0)
                        .addBox(-.5F, -4, -.5F, 1, 4, 1), PartPose.offsetAndRotation(0, -4.6F, 0, -.5F, 0, side * .15F));
            }
            // The cuirass: a breastplate, a diamond core of glowing ice, two lames over the belly, and a raised backplate.
            // (Shards on the back, thin or flat, read as a bundle of sticks from behind with the horns and shoulder
            // crystals: the back is the view third person shows most, so it stays clean.)
            body.addOrReplaceChild("breast", CubeListBuilder.create().texOffs(64, 6).addBox(-3.5F, .8F, -3.1F, 7, 5, 1), PartPose.ZERO);
            body.addOrReplaceChild("core", CubeListBuilder.create().texOffs(56, 24).addBox(-1, -1, -.5F, 2, 2, 1),
                    PartPose.offsetAndRotation(0, 3.3F, -3.35F, 0, 0, Mth.PI / 4));
            body.addOrReplaceChild("lames", CubeListBuilder.create().texOffs(64, 12)
                    .addBox(-4, 6.8F, -2, 8, 1, 4, new CubeDeformation(.68F))
                    .addBox(-4, 8.9F, -2, 8, 1, 4, new CubeDeformation(.6F)), PartPose.ZERO);
            body.addOrReplaceChild("backplate", CubeListBuilder.create().texOffs(104, 0).addBox(-3.5F, .8F, 2.1F, 7, 7, 1), PartPose.ZERO);
            // Arms: a layered pauldron with a crystal rising from it and a smaller one before it, and a bracer with a
            // ridge down its outer side.
            for (int side = -1; side <= 1; side += 2) {
                PartDefinition arm = root.getChild(side < 0 ? "right_arm" : "left_arm");
                // The left arm's frame (-1..3) is the right's (-3..1) mirrored through x = 0, so its x is the negation.
                arm.addOrReplaceChild("pauldron", mirrored(CubeListBuilder.create(), side > 0)
                        .texOffs(32, 0).addBox(side < 0 ? -4.1F : -.9F, -3.3F, -3, 5, 2, 6)
                        .texOffs(32, 8).addBox(side < 0 ? -4.2F : 3.2F, -1.4F, -2.5F, 1, 3, 5), PartPose.ZERO);
                arm.addOrReplaceChild("shard", mirrored(CubeListBuilder.create().texOffs(54, 0), side > 0)
                        .addBox(-1, -5, -1, 2, 5, 2), PartPose.offsetAndRotation(side * 2.6F, -3, .3F, -.1F, 0, side * .35F));
                arm.addOrReplaceChild("shard2", mirrored(CubeListBuilder.create().texOffs(88, 13), side > 0)
                        .addBox(-.5F, -3, -.5F, 1, 3, 1), PartPose.offsetAndRotation(side * 1.5F, -3, -1.3F, .25F, 0, side * .15F));
                arm.addOrReplaceChild("bracer", mirrored(CubeListBuilder.create(), side > 0)
                        .texOffs(44, 8).addBox(side < 0 ? -3 : -1, 4, -2, 4, 4, 4, new CubeDeformation(.7F))
                        .texOffs(60, 8).addBox(side < 0 ? -4.4F : 3.4F, 3.8F, -.5F, 1, 4, 1), PartPose.ZERO);
            }
            // Boots: a cuff where the boot ends, a toe cap and a thick sole.
            for (int side = -1; side <= 1; side += 2)
                root.getChild(side < 0 ? "right_leg" : "left_leg").addOrReplaceChild("boot", mirrored(CubeListBuilder.create(), side > 0)
                        .texOffs(88, 0).addBox(-2, 7, -2, 4, 1, 4, new CubeDeformation(.72F))
                        .texOffs(88, 5).addBox(-2, 11.1F, -2, 4, 1, 4, new CubeDeformation(.6F))
                        .texOffs(88, 10).addBox(-2, 9.8F, -3.25F, 4, 2, 1), PartPose.ZERO);
        } else {
            // The leggings' waist on its own texture, painted only where the belt sits.
            root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(16, 32).addBox(-4, 0, -2, 8, 12, 4, new CubeDeformation(.38F)), PartPose.ZERO);
            root.getChild("body").addOrReplaceChild("belt", CubeListBuilder.create()
                    .texOffs(64, 17).addBox(-4, 10, -2, 8, 2, 4, new CubeDeformation(.56F))
                    .texOffs(56, 24).addBox(-1, 10, -3.1F, 2, 2, 1), PartPose.ZERO);
            // Tassets hanging over the thighs and plates over the knees, on the legs so they swing with them.
            for (int side = -1; side <= 1; side += 2)
                root.getChild(side < 0 ? "right_leg" : "left_leg").addOrReplaceChild("plates", mirrored(CubeListBuilder.create(), side > 0)
                        .texOffs(64, 23).addBox(-2.5F, -.2F, -2.85F, 5, 4, 1)
                        .texOffs(56, 27).addBox(-1.5F, 4.3F, -2.95F, 3, 3, 1), PartPose.ZERO);
        }
        return LayerDefinition.create(mesh, 128, 64);
    }

    private static CubeListBuilder mirrored(CubeListBuilder builder, boolean mirror) {
        return mirror ? builder.mirror() : builder;
    }

    /**
     * Bedrock Mail, an earth knight (redesigned 5 December 2026 the way Rime Mail was): bevelled slabs of warm cut stone
     * over dark deepslate, with jade seams of the earthbender's power running through them; a heavy, blocky silhouette of
     * a crested helm with a brow, a faceplate and cheek guards, boulders on the pauldrons, gauntlets with knuckle plates,
     * and massive boots. The eye slit, the gems and the seams glow ({@link #BEDROCK_GLOW}).
     *
     * <p>Every box is listed again, with the same offsets and sizes, in {@code BEDROCK_BOXES} of
     * {@code tools/generate-conjured-armor-textures.py}: change both together. The boots and the waist use their own
     * copies of the leg and body, like Rime Mail's.</p>
     */
    private static LayerDefinition bedrock(boolean outer) {
        MeshDefinition mesh = base(outer);
        PartDefinition root = mesh.getRoot();
        PartDefinition head = root.getChild("head"), body = root.getChild("body");
        if (outer) {
            for (int side = -1; side <= 1; side += 2)
                root.addOrReplaceChild(side < 0 ? "right_leg" : "left_leg", mirrored(CubeListBuilder.create().texOffs(0, 32), side > 0)
                        .addBox(-2, 0, -2, 4, 12, 4, new CubeDeformation(.35F)), PartPose.offset(side * 1.9F, 12, 0));
            // The helm: a heavy brow over a faceplate whose top row is the eye slit, cheek guards either side (short
            // enough to clear the pauldrons), and a stepped crest of stone along the crown, like a ridge of hills.
            head.addOrReplaceChild("brow", CubeListBuilder.create().texOffs(104, 6).addBox(-4.5F, -7, -5.6F, 9, 2, 1), PartPose.ZERO);
            head.addOrReplaceChild("face", CubeListBuilder.create().texOffs(98, 10).addBox(-4, -5, -5, 8, 5, 1), PartPose.ZERO);
            head.addOrReplaceChild("crest", CubeListBuilder.create()
                    .texOffs(38, 5).addBox(-2, -9.5F, -3.2F, 4, 1, 6)
                    .texOffs(80, 10).addBox(-1, -11.4F, -2.6F, 2, 2, 4), PartPose.ZERO);
            for (int side = -1; side <= 1; side += 2)
                head.addOrReplaceChild(side < 0 ? "cheek_r" : "cheek_l", mirrored(CubeListBuilder.create().texOffs(116, 9), side > 0)
                        .addBox(side < 0 ? -5.2F : 4.2F, -5.6F, -4.8F, 1, 4, 5), PartPose.ZERO);
            // The cuirass: a slab over the chest with a jade gem set in it, a fauld over the belly, a slab down the back.
            body.addOrReplaceChild("slab", CubeListBuilder.create().texOffs(64, 18).addBox(-3.5F, .8F, -3.4F, 7, 6, 1), PartPose.ZERO);
            body.addOrReplaceChild("gem", CubeListBuilder.create().texOffs(56, 16).addBox(-1, 2.6F, -3.9F, 2, 2, 1), PartPose.ZERO);
            body.addOrReplaceChild("fauld", CubeListBuilder.create().texOffs(112, 19).addBox(-3, 7.4F, -3, 6, 3, 1), PartPose.ZERO);
            body.addOrReplaceChild("back", CubeListBuilder.create().texOffs(64, 9).addBox(-3.5F, .8F, 2.4F, 7, 8, 1), PartPose.ZERO);
            for (int side = -1; side <= 1; side += 2) {
                PartDefinition arm = root.getChild(side < 0 ? "right_arm" : "left_arm");
                // A thick pauldron with a lame below its outer edge (the left arm's x is the right's negated), a boulder
                // on it with a smaller stone on top, and a gauntlet over the forearm with knuckles and an outer ridge.
                arm.addOrReplaceChild("pauldron", mirrored(CubeListBuilder.create(), side > 0)
                        .texOffs(64, 0).addBox(side < 0 ? -5 : -1, -3.2F, -3, 6, 3, 6, new CubeDeformation(.15F))
                        .texOffs(112, 23).addBox(side < 0 ? -5.4F : 4.4F, -.6F, -2.5F, 1, 3, 5), PartPose.ZERO);
                PartDefinition boulder = arm.addOrReplaceChild("boulder", mirrored(CubeListBuilder.create().texOffs(32, 0), side > 0)
                        .addBox(-1.5F, -2, -1.5F, 3, 2, 3), PartPose.offsetAndRotation(side * 3.4F, -3.1F, .2F, .1F, 0, side * .3F));
                boulder.addOrReplaceChild("top", mirrored(CubeListBuilder.create().texOffs(44, 0), side > 0)
                        .addBox(-1, -2, -1, 2, 2, 2), PartPose.offsetAndRotation(side * .4F, -1.6F, -.2F, -.1F, 0, side * .2F));
                arm.addOrReplaceChild("gauntlet", mirrored(CubeListBuilder.create(), side > 0)
                        .texOffs(88, 0).addBox(side < 0 ? -3 : -1, 4, -2, 4, 6, 4, new CubeDeformation(.75F))
                        .texOffs(98, 24).addBox(side < 0 ? -3 : -1, 8.4F, -3.35F, 4, 2, 1, new CubeDeformation(.2F))
                        .texOffs(32, 5).addBox(side < 0 ? -4.45F : 3.45F, 4.4F, -1, 1, 4, 2), PartPose.ZERO);
            }
            // Boots: a wide cuff, a thick sole and a toe cap on the ground in front of it.
            for (int side = -1; side <= 1; side += 2)
                root.getChild(side < 0 ? "right_leg" : "left_leg").addOrReplaceChild("boot", mirrored(CubeListBuilder.create(), side > 0)
                        .texOffs(96, 19).addBox(-2, 6, -2, 4, 1, 4, new CubeDeformation(.8F))
                        .texOffs(80, 19).addBox(-2, 10, -2, 4, 2, 4, new CubeDeformation(.65F))
                        .texOffs(76, 25).addBox(-2.5F, 10.6F, -3.7F, 5, 2, 1), PartPose.ZERO);
        } else {
            root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(16, 32).addBox(-4, 0, -2, 8, 12, 4, new CubeDeformation(.38F)), PartPose.ZERO);
            root.getChild("body").addOrReplaceChild("belt", CubeListBuilder.create()
                    .texOffs(104, 0).addBox(-4, 9.4F, -2, 8, 2, 4, new CubeDeformation(.65F))
                    .texOffs(56, 16).addBox(-1, 9.4F, -3.35F, 2, 2, 1), PartPose.ZERO);
            for (int side = -1; side <= 1; side += 2)
                root.getChild(side < 0 ? "right_leg" : "left_leg").addOrReplaceChild("plates", mirrored(CubeListBuilder.create(), side > 0)
                        .texOffs(64, 25).addBox(-2.5F, -.6F, -3, 5, 4, 1)
                        .texOffs(88, 25).addBox(-2, 4, -3.05F, 4, 3, 1), PartPose.ZERO);
        }
        return LayerDefinition.create(mesh, 128, 64);
    }

    // ------------------------------------------------------------------
    // Drawing
    // ------------------------------------------------------------------

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing, float limbSwingAmount,
                       float partial, float ageInTicks, float netHeadYaw, float headPitch) {
        ClientConjure.State state = ClientConjure.state(player.getId());
        if (state == null || state.armor() == null || state.armor() == Element.LODE // AuroraArt draws its Lodes
                || player.isInvisible() || player.isSpectator()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        long now = mc.level.getGameTime();
        // The slow breathing of its glow, in a float that still holds a part of a tick in an old world.
        float breath = now % 24000 + partial;
        boolean stone = state.armor() == Element.STONE;
        ResourceLocation texture = stone ? BEDROCK : RIME;
        ConjurePalette palette = ConjurePalette.of(state.armor());
        for (int i = 0; i < 4; i++) {
            if (state.formed()[i] < 0) continue;
            EquipmentSlot slot = ConjureGeometry.SLOTS[i];
            HumanoidArmorModel<AbstractClientPlayer> model = slot == EquipmentSlot.LEGS ? (stone ? bedrockInner : rimeInner) : (stone ? bedrockOuter : rimeOuter);
            getParentModel().copyPropertiesTo(model);
            show(model, slot);
            float since = now - state.formed()[i] + partial;
            if (since < 0) {
                // Not landed yet: the plan, faint and glowing.
                float plan = Mth.clamp((since + ConjureGeometry.arrive(i)) / 4F, 0, 1) * .16F;
                model.renderToBuffer(pose, buffers.getBuffer(RenderType.entityTranslucentEmissive(texture)), 0xF000F0, OverlayTexture.NO_OVERLAY,
                        argb(plan, palette.bright()));
                continue;
            }
            // Not armorCutoutNoCull: its view offset would draw the plate in front of its own cracks.
            model.renderToBuffer(pose, buffers.getBuffer(stone ? RenderType.entityCutoutNoCull(texture) : RenderType.entityTranslucent(texture)),
                    light, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
            float worn = 1 - state.left()[i];
            int stage = worn > .65F ? 2 : worn > .35F ? 1 : worn > .08F ? 0 : -1;
            if (stage >= 0)
                model.renderToBuffer(pose, buffers.getBuffer(RenderType.entityTranslucent((stone ? BEDROCK_CRACKS : CRACKS)[stage])), light,
                        OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
            // The eyes, gems (and Bedrock's seams) breathe slowly, and dim as the piece wears. Roused by Mountain Armor,
            // Bedrock's jade blazes: full and drawn twice, pulsing fast.
            boolean roused = stone && state.roused() >= 0 && now >= state.roused();
            float glow = roused ? .85F + .15F * Mth.sin(breath * .3F)
                    : (.72F + .28F * Mth.sin(breath * (stone ? .06F : .09F))) * (.45F + .55F * state.left()[i]);
            for (int pass = roused ? 2 : 1; pass > 0; pass--)
                model.renderToBuffer(pose, buffers.getBuffer(RenderType.eyes(stone ? BEDROCK_GLOW : RIME_GLOW)), 0xF000F0, OverlayTexture.NO_OVERLAY,
                        argb(1, new float[] {glow, glow, glow}));
            float sinceRoused = now - state.roused() + partial;
            if (roused && sinceRoused < ConjureGeometry.FLASH)
                model.renderToBuffer(pose, buffers.getBuffer(RenderType.entityTranslucentEmissive(texture)), 0xF000F0, OverlayTexture.NO_OVERLAY,
                        argb((1 - sinceRoused / ConjureGeometry.FLASH) * .7F, palette.core()));
            if (since < ConjureGeometry.FLASH) {
                float k = since / ConjureGeometry.FLASH;
                model.renderToBuffer(pose, buffers.getBuffer(RenderType.entityTranslucentEmissive(texture)), 0xF000F0, OverlayTexture.NO_OVERLAY,
                        argb((1 - k) * .85F, palette.core()));
            }
        }
    }

    /** The conjured pieces a player wore at one moment, for a copy of them ({@code client/effects/Likeness}). */
    public record Worn(boolean stone, boolean[] pieces) {}

    /** The pieces {@code player} has on now (landed, not still coming), or null if none. */
    public static Worn worn(AbstractClientPlayer player) {
        ClientConjure.State state = ClientConjure.state(player.getId());
        if (state == null || state.armor() == null || state.armor() == Element.LODE || Minecraft.getInstance().level == null) return null;
        long now = Minecraft.getInstance().level.getGameTime();
        boolean[] pieces = new boolean[4];
        boolean any = false;
        for (int i = 0; i < 4; i++) any |= pieces[i] = state.formed()[i] >= 0 && now >= state.formed()[i];
        return any ? new Worn(state.armor() == Element.STONE, pieces) : null;
    }

    private static HumanoidArmorModel<AbstractClientPlayer> copyRimeOuter, copyRimeInner, copyBedrockOuter, copyBedrockInner;

    /**
     * The plates of {@code worn} on a copy's {@code body} (posed and drawn): no plan, sheen, cracks or glow, since the
     * copy is already see-through and tinted by {@code buffers}.
     */
    public static void drawCopy(HumanoidModel<?> body, Worn worn, PoseStack pose, MultiBufferSource buffers, int light) {
        if (copyRimeOuter == null) {
            var models = Minecraft.getInstance().getEntityModels();
            copyRimeOuter = new HumanoidArmorModel<>(models.bakeLayer(RIME_OUTER));
            copyRimeInner = new HumanoidArmorModel<>(models.bakeLayer(RIME_INNER));
            copyBedrockOuter = new HumanoidArmorModel<>(models.bakeLayer(BEDROCK_OUTER));
            copyBedrockInner = new HumanoidArmorModel<>(models.bakeLayer(BEDROCK_INNER));
        }
        ResourceLocation texture = worn.stone() ? BEDROCK : RIME;
        for (int i = 0; i < 4; i++) {
            if (!worn.pieces()[i]) continue;
            EquipmentSlot slot = ConjureGeometry.SLOTS[i];
            HumanoidArmorModel<AbstractClientPlayer> model = slot == EquipmentSlot.LEGS ? (worn.stone() ? copyBedrockInner : copyRimeInner)
                    : (worn.stone() ? copyBedrockOuter : copyRimeOuter);
            @SuppressWarnings("unchecked") HumanoidModel<AbstractClientPlayer> parent = (HumanoidModel<AbstractClientPlayer>) body;
            parent.copyPropertiesTo(model);
            show(model, slot);
            model.renderToBuffer(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(texture)), light, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
        }
    }

    /** Which parts a piece shows, as vanilla's armour layer decides it. */
    private static void show(HumanoidModel<?> model, EquipmentSlot slot) {
        model.setAllVisible(false);
        switch (slot) {
            case HEAD -> { model.head.visible = true; model.hat.visible = true; }
            case CHEST -> { model.body.visible = true; model.rightArm.visible = true; model.leftArm.visible = true; }
            case LEGS -> { model.body.visible = true; model.rightLeg.visible = true; model.leftLeg.visible = true; }
            case FEET -> { model.rightLeg.visible = true; model.leftLeg.visible = true; }
            default -> { }
        }
    }

    private static int argb(float alpha, float[] c) {
        return (int) (Mth.clamp(alpha, 0, 1) * 255) << 24 | (int) (c[0] * 255) << 16 | (int) (c[1] * 255) << 8 | (int) (c[2] * 255);
    }
}

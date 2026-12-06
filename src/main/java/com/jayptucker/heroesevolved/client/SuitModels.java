package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.hazard.SuitArmorItem;
import com.jayptucker.heroesevolved.hazard.SuitItems;
import com.jayptucker.heroesevolved.hazard.Suits;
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
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

/**
 * The suits' own armor models, rebuilt on 5 December 2026 the way Rime and Bedrock Mail were: each suit reads through
 * separate panels with a lit top edge and a shadowed foot, a dark under-layer showing between them, a silhouette that
 * breaks the body's outline, and one emblem. The first versions were one flat colour on vanilla's boxes with a few
 * small details and read as a coloured skin.
 * <ul>
 *   <li><b>The radiation suit</b> is baggy hazmat cloth: a hood with a framed amber visor, a respirator's rubber cup with
 *   a filter cartridge angled out either side, a rubber seal at the neck and a mask harness behind; a raised trefoil
 *   label on the chest, a rubber belt, an air tank with a valve on the back on its straps; rubber gauntlets and
 *   over-boots taped at the cuff, with thick soles and toe caps; a pocket on each thigh.</li>
 *   <li><b>The velocity suit</b> is skin-tight: the dyed weave in panels, a charcoal under-suit at the sides, elbows and
 *   hands, and white ceramic heat-shield plates (undyed): swept fins on the cowl, a chest plate with the V cut through
 *   it, a spine plate with heat vents, shoulder caps, forearm guards, knee guards, the belt and the boots.</li>
 * </ul>
 * <p>Each suit's base stands only just past the player's own outer skin layer (the armor skill's thin base), the hazmat
 * looser than the speedster's. Details are children of the part they belong to, so they move and hide with it. The
 * textures are 128x64, vanilla's 64x32 layout in the top-left corner, so every detail has its own painted faces: every
 * detail box below is listed again, with the same texture offset and size, in {@code tools/generate-suit-textures.py}
 * ({@code RAD_OUTER}, {@code RAD_INNER}, {@code VEL_OUTER}, {@code VEL_INNER}), which checks that the two agree and that
 * no two boxes share texture. Change both together.</p>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class SuitModels {
    private static ModelLayerLocation layer(String name) {
        return new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "suit"), name);
    }

    static final ModelLayerLocation VELOCITY_OUTER = layer("velocity"), VELOCITY_INNER = layer("velocity_inner"),
            RADIATION_OUTER = layer("radiation"), RADIATION_INNER = layer("radiation_inner");

    private static HumanoidArmorModel<LivingEntity> velocityOuter, velocityInner, radiationOuter, radiationInner;

    private SuitModels() {}

    /**
     * Vanilla's armour mesh with each part at its own inflation (model pixels past the body), and no hat box, which frees
     * the texture's hat area for details. The head must clear the hat layer (0.5); the body, arms and boots the jacket,
     * sleeves and pants (0.25) and the leggings under them. Vanilla shrinks armour legs by 0.1; these take the value given.
     */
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

    private static CubeListBuilder mirrored(CubeListBuilder builder, boolean mirror) {
        return mirror ? builder.mirror() : builder;
    }

    private static PartDefinition arm(PartDefinition root, int side) {
        return root.getChild(side < 0 ? "right_arm" : "left_arm");
    }

    private static PartDefinition leg(PartDefinition root, int side) {
        return root.getChild(side < 0 ? "right_leg" : "left_leg");
    }

    /** An arm's box starts at x -3 on the right arm and -1 on the left (the left's frame is the right's mirrored). */
    private static float armX(int side) {
        return side < 0 ? -3 : -1;
    }

    /** The hood, the coat and the over-boots: baggy hazmat cloth over rubber, with the respirator, the label and the tank. */
    static LayerDefinition radiationOuter() {
        MeshDefinition mesh = mesh(.7F, .62F, .55F, .5F);
        PartDefinition root = mesh.getRoot(), head = root.getChild("head"), body = root.getChild("body");
        // The hood: a visor framed in rubber standing off the face, the respirator's cup under it with a filter
        // cartridge angled down and out either side, and a rubber seal round the neck.
        head.addOrReplaceChild("visor", CubeListBuilder.create().texOffs(32, 0).addBox(-4, -7.6F, -5.25F, 8, 5, 1), PartPose.ZERO);
        head.addOrReplaceChild("cup", CubeListBuilder.create().texOffs(32, 6).addBox(-2, -3, -6.1F, 4, 3, 2), PartPose.ZERO);
        for (int side = -1; side <= 1; side += 2)
            head.addOrReplaceChild(side < 0 ? "cartridge_r" : "cartridge_l", mirrored(CubeListBuilder.create().texOffs(50, 0), side > 0)
                    .addBox(-1, -1, -3, 2, 2, 3), PartPose.offsetAndRotation(side * 2.1F, -1.4F, -4.9F, .3F, -side * .6F, 0));
        head.addOrReplaceChild("seal", CubeListBuilder.create().texOffs(64, 0)
                .addBox(-4, -.5F, -4, 8, 1, 8, new CubeDeformation(.92F, .25F, .92F)), PartPose.ZERO);
        // The coat: a raised hazard label on the chest, a rubber belt, and an air tank on the back with its valve.
        body.addOrReplaceChild("label", CubeListBuilder.create().texOffs(64, 9).addBox(-3.5F, 1, -3.1F, 7, 7, 1), PartPose.ZERO);
        // The trefoil stands off the label in black: three thin blades at its true angles round a dot, each a wedge of a
        // narrow box inside a wide one. Drawn flat in seven pixels, every version of it read as a face (a creeper's, on a
        // Minecraft body), and so did square blades.
        for (int i = 0; i < 3; i++)
            body.addOrReplaceChild("blade" + i, CubeListBuilder.create()
                    .texOffs(80, 9).addBox(-.5F, -2.1F, -.5F, 1, 1, 1, new CubeDeformation(.2F, .05F, -.35F))
                    .texOffs(80, 12).addBox(-1.5F, -3.1F, -.5F, 3, 1, 1, new CubeDeformation(-.1F, .05F, -.35F)),
                    PartPose.offsetAndRotation(0, 4.5F, -3.1F, 0, 0, Mth.PI / 3 * (2 * i - 1)));
        body.addOrReplaceChild("dot", CubeListBuilder.create().texOffs(86, 9)
                .addBox(-.5F, -.5F, -.5F, 1, 1, 1, new CubeDeformation(.1F, .1F, -.35F)), PartPose.offset(0, 4.5F, -3.1F));
        body.addOrReplaceChild("belt", CubeListBuilder.create().texOffs(64, 17)
                .addBox(-4, 9, -2, 8, 2, 4, new CubeDeformation(.85F, .3F, .85F)), PartPose.ZERO);
        body.addOrReplaceChild("tank", CubeListBuilder.create().texOffs(96, 0)
                .addBox(-2, .5F, 2.5F, 4, 9, 3, new CubeDeformation(.3F)), PartPose.ZERO);
        body.addOrReplaceChild("valve", CubeListBuilder.create()
                .texOffs(110, 0).addBox(-1, -1.4F, 3, 2, 2, 2)
                .texOffs(110, 7).addBox(-1.5F, -2.2F, 3.5F, 3, 1, 1), PartPose.ZERO);
        // Rubber gauntlets over the forearms, taped where they meet the sleeve.
        for (int side = -1; side <= 1; side += 2)
            arm(root, side).addOrReplaceChild("glove", mirrored(CubeListBuilder.create().texOffs(64, 23), side > 0)
                    .addBox(armX(side), 6, -2, 4, 4, 4, new CubeDeformation(.9F, .2F, .9F)), PartPose.ZERO);
        // Over-boots: a taped cuff, a thick sole and a toe cap.
        for (int side = -1; side <= 1; side += 2)
            leg(root, side).addOrReplaceChild("boot", mirrored(CubeListBuilder.create(), side > 0)
                    .texOffs(88, 17).addBox(-2, 6, -2, 4, 2, 4, new CubeDeformation(.85F, .2F, .85F))
                    .texOffs(104, 17).addBox(-2, 11, -2, 4, 1, 4, new CubeDeformation(.8F, .3F, .8F))
                    .texOffs(110, 4).addBox(-2, 10, -3, 4, 2, 1, new CubeDeformation(.35F)), PartPose.ZERO);
        return LayerDefinition.create(mesh, 128, 64);
    }

    /** The trousers: baggy cloth with a pocket on the outside of each thigh. */
    static LayerDefinition radiationInner() {
        MeshDefinition mesh = mesh(.4F, .4F, .4F, .35F);
        PartDefinition root = mesh.getRoot();
        for (int side = -1; side <= 1; side += 2)
            leg(root, side).addOrReplaceChild("pocket", mirrored(CubeListBuilder.create().texOffs(32, 0), side > 0)
                    .addBox(side < 0 ? -2.95F : 1.95F, 2, -1.5F, 1, 3, 3), PartPose.ZERO);
        return LayerDefinition.create(mesh, 128, 64);
    }

    /** The cowl, the suit and the boots: the dyed weave, the charcoal under-suit and white ceramic plates. */
    static LayerDefinition velocityOuter() {
        MeshDefinition mesh = mesh(.55F, .42F, .42F, .36F);
        PartDefinition root = mesh.getRoot(), head = root.getChild("head"), body = root.getChild("body");
        // Fins swept back and up from the temples, each with a tip rising off its tail.
        for (int side = -1; side <= 1; side += 2) {
            PartDefinition fin = head.addOrReplaceChild(side < 0 ? "fin_r" : "fin_l", mirrored(CubeListBuilder.create().texOffs(32, 0), side > 0)
                    .addBox(-.5F, -2, 0, 1, 2, 5), PartPose.offsetAndRotation(side * 4.75F, -3.8F, -1.2F, .26F, side * .22F, 0));
            // Swept more steeply or rising past the crown, the fins read as horns from behind.
            fin.addOrReplaceChild("tip", mirrored(CubeListBuilder.create().texOffs(44, 0), side > 0)
                    .addBox(-.5F, -2, 0, 1, 2, 2), PartPose.offsetAndRotation(0, -.6F, 3.6F, .1F, 0, 0));
        }
        // The chest plate with the V cut through it, a spine plate with heat vents down the back, the belt.
        body.addOrReplaceChild("plate", CubeListBuilder.create().texOffs(50, 0).addBox(-3, 1.5F, -2.95F, 6, 5, 1), PartPose.ZERO);
        body.addOrReplaceChild("spine", CubeListBuilder.create().texOffs(48, 7).addBox(-2, 1, 2.1F, 4, 7, 1), PartPose.ZERO);
        body.addOrReplaceChild("belt", CubeListBuilder.create().texOffs(80, 0)
                .addBox(-4, 10, -2, 8, 2, 4, new CubeDeformation(.5F)), PartPose.ZERO);
        // A cap over each shoulder and a guard over each forearm, the charcoal glove showing below it.
        for (int side = -1; side <= 1; side += 2) {
            PartDefinition arm = arm(root, side);
            arm.addOrReplaceChild("shoulder", mirrored(CubeListBuilder.create().texOffs(64, 0), side > 0)
                    .addBox(armX(side), -2.6F, -2, 4, 2, 4, new CubeDeformation(.62F, .12F, .62F)), PartPose.ZERO);
            arm.addOrReplaceChild("guard", mirrored(CubeListBuilder.create().texOffs(32, 7), side > 0)
                    .addBox(armX(side), 5, -2, 4, 3, 4, new CubeDeformation(.58F, .06F, .58F)), PartPose.ZERO);
        }
        // Boots: a cuff where the white begins, a charcoal sole and a toe cap.
        for (int side = -1; side <= 1; side += 2)
            leg(root, side).addOrReplaceChild("boot", mirrored(CubeListBuilder.create(), side > 0)
                    .texOffs(64, 6).addBox(-2, 6.5F, -2, 4, 1, 4, new CubeDeformation(.62F, .15F, .62F))
                    .texOffs(80, 6).addBox(-2, 11, -2, 4, 1, 4, new CubeDeformation(.6F, .25F, .6F))
                    .texOffs(96, 6).addBox(-2, 10, -2.9F, 4, 2, 1, new CubeDeformation(.2F)), PartPose.ZERO);
        return LayerDefinition.create(mesh, 128, 64);
    }

    /** The leggings: the dyed weave with a charcoal stripe down the outside and a ceramic guard on each knee. */
    static LayerDefinition velocityInner() {
        MeshDefinition mesh = mesh(.38F, .38F, .38F, .3F);
        PartDefinition root = mesh.getRoot();
        for (int side = -1; side <= 1; side += 2)
            leg(root, side).addOrReplaceChild("knee", mirrored(CubeListBuilder.create().texOffs(32, 0), side > 0)
                    .addBox(-1.5F, 3, -2.85F, 3, 3, 1), PartPose.ZERO);
        return LayerDefinition.create(mesh, 128, 64);
    }

    @SubscribeEvent
    public static void layers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(VELOCITY_OUTER, SuitModels::velocityOuter);
        event.registerLayerDefinition(VELOCITY_INNER, SuitModels::velocityInner);
        event.registerLayerDefinition(RADIATION_OUTER, SuitModels::radiationOuter);
        event.registerLayerDefinition(RADIATION_INNER, SuitModels::radiationInner);
    }

    @SubscribeEvent
    public static void reload(EntityRenderersEvent.AddLayers event) {
        velocityOuter = velocityInner = radiationOuter = radiationInner = null;
    }

    private static HumanoidArmorModel<LivingEntity> bake(ModelLayerLocation layer) {
        return new HumanoidArmorModel<>(Minecraft.getInstance().getEntityModels().bakeLayer(layer));
    }

    /** Leggings take the inner model, every other piece the outer one (vanilla's split). */
    private static HumanoidArmorModel<LivingEntity> model(Suits.Kind kind, boolean legs) {
        if (kind == Suits.Kind.VELOCITY) {
            if (legs) return velocityInner != null ? velocityInner : (velocityInner = bake(VELOCITY_INNER));
            return velocityOuter != null ? velocityOuter : (velocityOuter = bake(VELOCITY_OUTER));
        }
        if (legs) return radiationInner != null ? radiationInner : (radiationInner = bake(RADIATION_INNER));
        return radiationOuter != null ? radiationOuter : (radiationOuter = bake(RADIATION_OUTER));
    }

    @SubscribeEvent
    public static void extensions(RegisterClientExtensionsEvent event) {
        event.registerItem(new IClientItemExtensions() {
            @Override
            public HumanoidModel<?> getHumanoidArmorModel(LivingEntity entity, ItemStack stack, EquipmentSlot slot, HumanoidModel<?> original) {
                Suits.Kind kind = stack.getItem() instanceof SuitArmorItem suit ? suit.kind() : Suits.Kind.RADIATION;
                return model(kind, slot == EquipmentSlot.LEGS);
            }
        }, SuitItems.RADIATION_HOOD.get(), SuitItems.RADIATION_COAT.get(), SuitItems.RADIATION_TROUSERS.get(), SuitItems.RADIATION_BOOTS.get(),
                SuitItems.VELOCITY_COWL.get(), SuitItems.VELOCITY_SUIT.get(), SuitItems.VELOCITY_LEGGINGS.get(), SuitItems.VELOCITY_BOOTS.get());
    }
}

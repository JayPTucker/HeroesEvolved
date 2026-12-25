package com.jayptucker.heroesevolved.client.ore;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.ArmourBoxes;
import com.jayptucker.heroesevolved.client.EclipseArmourModels;
import com.jayptucker.heroesevolved.ore.Gift;
import com.jayptucker.heroesevolved.ore.OreArmorItem;
import com.jayptucker.heroesevolved.ore.OreItems;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidArmorModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ArmorStandRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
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
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import static com.jayptucker.heroesevolved.client.ArmourBoxes.ARMS;
import static com.jayptucker.heroesevolved.client.ArmourBoxes.LEGS;
import static com.jayptucker.heroesevolved.client.ArmourBoxes.at;
import static com.jayptucker.heroesevolved.client.ArmourBoxes.limbs;
import static com.jayptucker.heroesevolved.client.ArmourBoxes.mesh;
import static com.jayptucker.heroesevolved.client.ArmourBoxes.one;
import static com.jayptucker.heroesevolved.client.ArmourBoxes.pair;
import static com.jayptucker.heroesevolved.client.ArmourBoxes.twin;

/**
 * The four ores' armour, a shape of its own for each (the armor skill): what the ore does is what the set looks like.
 * <ul>
 *   <li><b>Polarite</b> is a magnet you wear: graphite plate, everything on the right side a red pole and everything on the
 *   left a blue one, a bar magnet across the chest, and a coil of copper down the back.</li>
 *   <li><b>Dayglass</b> is a sunrise: brass round panes of lit glass, a crown of short rays, and a fan of glass rays
 *   standing behind the shoulders.</li>
 *   <li><b>Nightglass</b> is a hood and a torn mantle of black glass, blades off the forearms, one star on the chest. Its
 *   stars show only in the dark.</li>
 *   <li><b>Ballast</b> is weight: slabs, a collar like a diver's, shoulders wider than anyone's, a pack of ingots behind.</li>
 * </ul>
 * The textures are drawn by {@code tools/generate-ore-armour-textures.py}, which reads the boxes from here.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class OreArmourModels {
    private record Set(ModelLayerLocation outer, ModelLayerLocation inner, Supplier<LayerDefinition> outside, Supplier<LayerDefinition> inside, List<DeferredItem<OreArmorItem>> pieces) {}
    private static final Map<Gift, Set> SETS = new EnumMap<>(Gift.class);
    private static final Map<ModelLayerLocation, HumanoidArmorModel<LivingEntity>> BAKED = new java.util.HashMap<>();

    static {
        set(Gift.POLARITE, "polarite", OreArmourModels::polariteOuter, OreArmourModels::polariteInner, OreItems.POLARITE_ARMOR);
        set(Gift.DAYLIGHT, "dayglass", OreArmourModels::dayglassOuter, OreArmourModels::dayglassInner, OreItems.DAYGLASS_ARMOR);
        set(Gift.NIGHT, "nightglass", OreArmourModels::nightglassOuter, OreArmourModels::nightglassInner, OreItems.NIGHTGLASS_ARMOR);
        set(Gift.WEIGHT, "ballast", OreArmourModels::ballastOuter, OreArmourModels::ballastInner, OreItems.BALLAST_ARMOR);
    }

    private OreArmourModels() {}

    private static void set(Gift gift, String name, Supplier<LayerDefinition> outside, Supplier<LayerDefinition> inside, List<DeferredItem<OreArmorItem>> pieces) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, name + "_armour");
        SETS.put(gift, new Set(new ModelLayerLocation(id, "outer"), new ModelLayerLocation(id, "inner"), outside, inside, pieces));
    }

    // ------------------------------------------------------------------ Polarite

    static LayerDefinition polariteOuter() {
        MeshDefinition mesh = mesh(.7F, .5F, .45F, .42F);
        PartDefinition root = mesh.getRoot(), head = root.getChild("head"), body = root.getChild("body");
        PartDefinition rightArm = root.getChild("right_arm"), leftArm = root.getChild("left_arm"), rightLeg = root.getChild("right_leg"), leftLeg = root.getChild("left_leg");
        PartDefinition[] arms = limbs(root, ARMS), legs = limbs(root, LEGS);
        one(head, "cap", 93, 9, -3, -9.4F, -3, 6, 1, 7, .2F, 0, .2F);
        one(head, "visor", 56, 20, -4, -5.4F, -5.1F, 8, 2, 1, .3F, 0, 0);
        one(head, "jaw", 24, 0, -3, -2.2F, -5.1F, 6, 2, 1, .2F, .2F, 0);
        one(head, "north_ear", 76, 0, -5.7F, -6.4F, -2, 1, 5, 5, 0, 0, 0);
        one(head, "south_ear", 88, 0, 4.7F, -6.4F, -2, 1, 5, 5, 0, 0, 0);
        one(body, "breast", 52, 10, -4, .6F, -3.2F, 8, 7, 1, -.2F, 0, 0);
        one(body, "bar", 70, 16, -4, 2.2F, -4.1F, 8, 3, 1, .3F, 0, 0);
        one(body, "coil", 100, 0, -2, 1.4F, 2.2F, 4, 7, 2, .2F, 0, .1F);
        one(body, "coil_top", 85, 17, -3, .2F, 2.1F, 6, 1, 3, 0, .2F, 0);
        one(body, "coil_foot", 103, 17, -3, 8.6F, 2.1F, 6, 1, 3, 0, .2F, 0);
        one(rightArm, "north_shoulder", 32, 0, -4, -3, -3, 5, 4, 6, .2F, .1F, .1F, at(0, 0, 0, 0, 0, -6));
        one(leftArm, "south_shoulder", 54, 0, -1, -3, -3, 5, 4, 6, .2F, .1F, .1F, at(0, 0, 0, 0, 0, 6));
        pair(arms, "winding", 112, 0, -3, 5, -2, 4, 4, 4, .75F, -.1F, .75F);
        pair(legs, "shin", 0, 0, -1.5F, 6.4F, -3.1F, 3, 4, 1, 0, 0, 0);
        one(rightLeg, "north_sole", 32, 10, -2, 10.6F, -3, 4, 1, 5, .55F, .4F, .35F);
        one(leftLeg, "south_sole", 70, 10, -2, 10.6F, -3, 4, 1, 5, .55F, .4F, .35F);
        return LayerDefinition.create(mesh, 128, 64);
    }

    static LayerDefinition polariteInner() {
        MeshDefinition mesh = mesh(.4F, .36F, .4F, .3F);
        PartDefinition root = mesh.getRoot(), body = root.getChild("body");
        PartDefinition[] legs = limbs(root, LEGS);
        one(body, "buckle", 24, 0, -2, 9.2F, -3.2F, 4, 2, 1, 0, .2F, 0);
        pair(legs, "tasset", 32, 0, -2, 0, -2, 4, 5, 4, .6F, .1F, .6F);
        pair(legs, "knee", 0, 0, -1.5F, 5.4F, -3.2F, 3, 2, 1, .1F, .1F, 0);
        return LayerDefinition.create(mesh, 128, 64);
    }

    // ------------------------------------------------------------------ Dayglass

    static LayerDefinition dayglassOuter() {
        MeshDefinition mesh = mesh(.65F, .45F, .42F, .4F);
        PartDefinition root = mesh.getRoot(), head = root.getChild("head"), body = root.getChild("body");
        PartDefinition[] arms = limbs(root, ARMS), legs = limbs(root, LEGS);
        one(head, "band", 50, 0, -4, -8.4F, -4, 8, 1, 8, .95F, .1F, .95F);
        one(head, "visor", 58, 9, -4, -5.6F, -5.1F, 8, 3, 1, .1F, 0, 0);
        one(head, "ray", 24, 0, -.5F, -11.4F, -5.1F, 1, 4, 1, .1F, 0, -.2F);
        twin(head, "ray_near", 28, 0, -.5F, -3, 0, 1, 3, 1, .1F, 0, -.2F, at(-2.4F, -7.6F, -5.1F, 0, 0, -12));
        twin(head, "ray_far", 50, 0, -.5F, -2, 0, 1, 2, 1, .1F, 0, -.2F, at(-4.3F, -7.6F, -5.1F, 0, 0, -26));
        one(body, "breast", 100, 0, -4, 1, -3.1F, 8, 6, 1, -.3F, 0, 0);
        one(body, "sun", 118, 0, -2, 2, -3.8F, 4, 4, 1, .1F, .1F, 0);
        one(body, "hub", 118, 5, -2, 3, 2.4F, 4, 4, 1, .2F, .2F, .2F);
        one(body, "fan", 32, 0, -1, -14, -.5F, 2, 14, 1, 0, 0, -.25F, at(0, 4.5F, 3.5F, -26, 0, 0));
        twin(body, "fan_near", 38, 0, -1, -13, -.5F, 2, 13, 1, 0, 0, -.25F, at(0, 4.8F, 3.4F, -20, 0, -36));
        twin(body, "fan_far", 44, 0, -1, -11, -.5F, 2, 11, 1, 0, 0, -.25F, at(0, 5.2F, 2.9F, -10, 0, -68));
        pair(arms, "shoulder", 96, 7, -4, -3, -2, 5, 2, 4, .3F, .2F, .6F, at(0, 0, 0, 0, 0, -8));
        pair(arms, "shoulder_glass", 90, 0, -4.6F, -1, -2, 1, 4, 4, 0, 0, .2F, at(0, 0, 0, 0, 0, 12));
        pair(arms, "bracer", 74, 0, -3, 5, -2, 4, 4, 4, .65F, -.1F, .65F);
        pair(legs, "cuff", 46, 9, -2, 6.4F, -2, 4, 1, 4, .65F, .1F, .65F);
        pair(legs, "shin_glass", 0, 0, -1, 6.6F, -3, 2, 4, 1, .1F, .3F, 0);
        pair(legs, "sole", 77, 8, -2, 10.8F, -2.5F, 4, 1, 5, .5F, .25F, .3F);
        return LayerDefinition.create(mesh, 128, 64);
    }

    static LayerDefinition dayglassInner() {
        MeshDefinition mesh = mesh(.4F, .36F, .4F, .3F);
        PartDefinition root = mesh.getRoot(), body = root.getChild("body");
        PartDefinition[] legs = limbs(root, LEGS);
        one(body, "buckle", 0, 0, -1, 9, -3, 2, 2, 1, .2F, .2F, 0);
        pair(legs, "tasset", 32, 0, -2, 0, -2, 4, 5, 4, .6F, .1F, .6F);
        pair(legs, "knee", 24, 0, -1, 5.2F, -3.3F, 2, 2, 1, .2F, .2F, 0);
        return LayerDefinition.create(mesh, 128, 64);
    }

    // ------------------------------------------------------------------ Nightglass

    static LayerDefinition nightglassOuter() {
        MeshDefinition mesh = mesh(.7F, .42F, .42F, .38F);
        PartDefinition root = mesh.getRoot(), head = root.getChild("head"), body = root.getChild("body");
        PartDefinition[] arms = limbs(root, ARMS), legs = limbs(root, LEGS);
        one(head, "brim", 46, 9, -4, -9, -5.6F, 8, 2, 2, .95F, 0, 0);
        twin(head, "brim_side", 64, 0, -5.1F, -7.2F, -5.6F, 1, 7, 2, .1F, .2F, 0);
        one(head, "peak", 70, 0, -3, -.8F, 0, 6, 2, 6, .5F, 0, 0, at(0, -8.2F, -1, 5, 0, 0));
        one(head, "peak_tip", 82, 8, -2, -1, 0, 4, 2, 4, .2F, 0, 0, at(0, -7.6F, 4.4F, -24, 0, 0));
        one(body, "mantle", 94, 0, -4, -.6F, -2, 8, 4, 4, 1.1F, .2F, .95F);
        one(body, "star", 114, 8, -2.5F, 3.6F, -3.3F, 5, 5, 1, 0, 0, -.3F);
        one(body, "tail", 32, 0, -1.5F, 0, 0, 3, 13, 1, .2F, 0, -.3F, at(0, 2, 2.6F, 7, 0, 0));
        twin(body, "tail_side", 40, 0, -1.5F, 0, 0, 3, 10, 1, 0, 0, -.3F, at(-2.9F, 2, 2.5F, 6, 0, 5));
        pair(arms, "shoulder", 48, 0, -3, -2, -2, 4, 5, 4, .85F, .3F, .85F);
        pair(arms, "wrap", 66, 8, -3, 6, -2, 4, 3, 4, .62F, 0, .62F);
        pair(arms, "blade", 0, 0, -.5F, -6, 0, 1, 6, 2, -.2F, 0, 0, at(-1, 8.5F, 2.3F, -24, 0, 0));
        pair(legs, "cuff", 98, 8, -2, 6.6F, -2, 4, 2, 4, .6F, 0, .6F);
        pair(legs, "toe", 24, 0, -1, 10.6F, -3.8F, 2, 1, 2, .4F, .35F, 0);
        return LayerDefinition.create(mesh, 128, 64);
    }

    static LayerDefinition nightglassInner() {
        MeshDefinition mesh = mesh(.4F, .34F, .4F, .28F);
        PartDefinition root = mesh.getRoot(), body = root.getChild("body");
        PartDefinition[] legs = limbs(root, LEGS);
        one(body, "sash", 48, 0, -4, 9.4F, -2, 8, 2, 4, .6F, 0, .6F);
        pair(legs, "skirt", 32, 0, -2, 0, -2, 4, 8, 4, .55F, 0, .55F);
        return LayerDefinition.create(mesh, 128, 64);
    }

    // ------------------------------------------------------------------ Ballast

    static LayerDefinition ballastOuter() {
        MeshDefinition mesh = mesh(.8F, .7F, .6F, .6F);
        PartDefinition root = mesh.getRoot(), head = root.getChild("head"), body = root.getChild("body");
        PartDefinition[] arms = limbs(root, ARMS), legs = limbs(root, LEGS);
        one(head, "slab", 56, 0, -4, -9.4F, -4, 8, 2, 8, 1.3F, 0, 1.3F);
        one(head, "grille", 70, 18, -3.5F, -5.6F, -5.6F, 7, 5, 1, 0, 0, 0);
        one(body, "collar", 52, 10, -4, -1.4F, -3, 8, 2, 6, 1.1F, .2F, .7F);
        one(body, "breast", 104, 0, -4, 1.4F, -4.3F, 8, 7, 2, .3F, 0, 0);
        one(body, "weight", 24, 0, -2, 2.6F, -5, 4, 5, 1, .1F, 0, 0);
        one(body, "pack", 88, 0, -3, 1.4F, 2.6F, 6, 8, 2, .6F, .2F, .3F);
        pair(arms, "shoulder", 32, 0, -5, -4, -3, 6, 5, 6, .15F, .2F, .3F, at(0, 0, 0, 0, 0, -7));
        pair(arms, "gauntlet", 100, 9, -3, 5, -2, 4, 5, 4, 1, .15F, 1);
        pair(legs, "boot", 80, 10, -2, 6.6F, -2, 4, 4, 4, .85F, .1F, .85F);
        pair(legs, "sole", 56, 18, -2, 10.4F, -3, 4, 1, 6, .8F, .6F, .5F);
        return LayerDefinition.create(mesh, 128, 64);
    }

    static LayerDefinition ballastInner() {
        MeshDefinition mesh = mesh(.45F, .45F, .45F, .4F);
        PartDefinition root = mesh.getRoot(), body = root.getChild("body");
        PartDefinition[] legs = limbs(root, LEGS);
        one(body, "belt", 42, 0, -4, 9, -2, 8, 2, 4, 1, .2F, 1);
        pair(legs, "tasset", 66, 0, -2, 0, -3.4F, 4, 5, 1, .3F, .2F, .1F);
        pair(legs, "tasset_side", 32, 0, -3.2F, 0, -2, 1, 5, 4, 0, .1F, .1F);
        pair(legs, "knee", 24, 0, -2, 5.6F, -3.1F, 4, 2, 1, .1F, .1F, 0);
        return LayerDefinition.create(mesh, 128, 64);
    }

    // ------------------------------------------------------------------ wearing it

    @SubscribeEvent
    public static void layers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        for (Set set : SETS.values()) {
            event.registerLayerDefinition(set.outer, set.outside);
            event.registerLayerDefinition(set.inner, set.inside);
        }
    }

    @SubscribeEvent
    public static void addLayers(EntityRenderersEvent.AddLayers event) {
        BAKED.clear();
        for (var skin : event.getSkins()) if (event.getSkin(skin) instanceof PlayerRenderer renderer) renderer.addLayer(new Glow<>(renderer));
        ArmorStandRenderer stand = event.getRenderer(EntityType.ARMOR_STAND);
        if (stand != null) stand.addLayer(new Glow<>(stand));
    }

    private static HumanoidArmorModel<LivingEntity> model(Gift gift, boolean legs) {
        Set set = SETS.get(gift);
        return BAKED.computeIfAbsent(legs ? set.inner : set.outer, layer -> new HumanoidArmorModel<>(Minecraft.getInstance().getEntityModels().bakeLayer(layer)));
    }

    @SubscribeEvent
    public static void extensions(RegisterClientExtensionsEvent event) {
        for (Map.Entry<Gift, Set> set : SETS.entrySet()) event.registerItem(new IClientItemExtensions() {
            @Override public HumanoidModel<?> getHumanoidArmorModel(LivingEntity wearer, ItemStack stack, EquipmentSlot slot, HumanoidModel<?> original) {
                return model(set.getKey(), slot == EquipmentSlot.LEGS);
            }
        }, set.getValue().pieces.stream().map(DeferredItem::get).toArray(OreArmorItem[]::new));
    }

    /** What of a set gives light: Dayglass always, Nightglass's stars only as far as it is dark round its wearer. */
    private static final class Glow<T extends LivingEntity, M extends HumanoidModel<T>> extends RenderLayer<T, M> {
        private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

        Glow(RenderLayerParent<T, M> parent) { super(parent); }

        @Override
        @SuppressWarnings("unchecked")
        public void render(PoseStack pose, MultiBufferSource buffers, int light, T entity, float swing, float amount, float partial, float age, float yaw, float pitch) {
            if (entity.isInvisible()) return;
            for (EquipmentSlot slot : SLOTS) {
                if (!(entity.getItemBySlot(slot).getItem() instanceof OreArmorItem piece) || piece.gift() != Gift.DAYLIGHT && piece.gift() != Gift.NIGHT) continue;
                boolean day = piece.gift() == Gift.DAYLIGHT, legs = slot == EquipmentSlot.LEGS;
                float bright = day ? .8F : 1 - Math.max(LightTexture.block(light), LightTexture.sky(light) * ((net.minecraft.client.multiplayer.ClientLevel) entity.level()).getSkyDarken(partial)) / 11F;
                bright *= .9F + .1F * Mth.sin(age * (day ? .06F : .1F) + slot.ordinal());
                if (bright <= .02F) continue;
                HumanoidArmorModel<LivingEntity> model = model(piece.gift(), legs);
                ((HumanoidModel<LivingEntity>) (HumanoidModel<?>) getParentModel()).copyPropertiesTo(model);
                ArmourBoxes.show(model, slot);
                int c = Mth.clamp(Math.round(255 * bright), 0, 255);
                model.renderToBuffer(pose, buffers.getBuffer(EclipseArmourModels.seams(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID,
                        "textures/models/armor/" + (day ? "dayglass" : "nightglass") + "_glow_layer_" + (legs ? 2 : 1) + ".png"))),
                        LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0xFF000000 | c << 16 | c << 8 | c);
            }
        }
    }
}

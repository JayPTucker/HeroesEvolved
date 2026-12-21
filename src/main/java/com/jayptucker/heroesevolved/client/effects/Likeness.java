package com.jayptucker.heroesevolved.client.effects;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.conjure.ConjuredArmorLayer;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidArmorModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.armortrim.ArmorTrim;
import net.neoforged.neoforge.client.ClientHooks;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * A copy of a player is the player: an afterimage, a ghost or a stand-in wears what they wore and holds what they held
 * (the user's rule, 5 December 2026). {@link #gear} takes a snapshot of it with the body's pose; {@link #draw} puts it on
 * a posed body, faded and tinted like that body. Draw the gear <em>before</em> the body's skin: each faded type is its
 * own batch, flushed in the order it is asked for, so the gear's depth hides the skin it covers, as opaque armour does.
 * Skin drawn first shows through a see-through helmet like a face in a glass box.
 *
 * <p>Armour is drawn the way vanilla's armour layer draws it, through the NeoForge hooks, so a set with its own model
 * (the suits' {@code SuitModels}, another mod's) shows its own shape, texture and dye. Held items are drawn the way the
 * held-item layer draws them, through {@code ItemInHandRenderer} (so a conjured coat on a tool comes too). Conjured
 * armour is asked of {@link ConjuredArmorLayer}. Everything goes through {@link Faded}: each render type made
 * see-through (blending on, the rest of its state kept), each vertex's colour multiplied by the copy's tint and alpha.
 * Enchantment glints are left off a copy.</p>
 *
 * <p>Copies: {@link SpeedAfterimages} (every speedster afterimage, the slowed-time blur and a vibrating body),
 * {@code SpeedCyclone}'s lap ghosts, {@link TimeGhosts}, {@link TimeVeilClient}'s stand-in, {@link VibeEchoes}' replayed
 * blows (in what the creature wears now), and Arc Step's facade ({@link ElectricalAfterimages}, through its field). The
 * Other You is a {@code ShapeDecoy} dressed by its renderer from the player it copies.</p>
 */
public final class Likeness {
    /**
     * What a player wore and held at one moment: copies, so a later change of slot never changes a copy already left
     * behind. {@code wearer} is only for the item and armour hooks that want an entity.
     */
    public record Gear(ItemStack head, ItemStack chest, ItemStack legs, ItemStack feet, ItemStack main, ItemStack off,
                       HumanoidArm mainArm, LivingEntity wearer, ConjuredArmorLayer.Worn conjured) {
        public static final Gear NONE = new Gear(ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY,
                ItemStack.EMPTY, ItemStack.EMPTY, HumanoidArm.RIGHT, null, null);

        public ItemStack armor(EquipmentSlot slot) {
            return switch (slot) {
                case HEAD -> head; case CHEST -> chest; case LEGS -> legs; case FEET -> feet;
                default -> ItemStack.EMPTY;
            };
        }

        public ItemStack held(HumanoidArm arm) { return arm == mainArm ? main : off; }
    }

    /** Vanilla's order: chest, legs, feet, then head. */
    private static final EquipmentSlot[] ARMOR = {EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.HEAD};
    private static final Map<RenderType, RenderType> FADED = new WeakHashMap<>();
    /** Items whose drawing threw once: drawn no more on copies, so one broken model never stops every afterimage. */
    private static final Set<Item> BROKEN = new HashSet<>();
    private static HumanoidArmorModel<LivingEntity> inner, outer, slimInner, slimOuter;
    /** One snapshot per player per tick: a ring of twenty afterimages shares it. */
    private static LivingEntity lastWearer;
    private static long lastTick = -1000;
    private static Gear last;

    private Likeness() {}

    /** What {@code wearer} wears and holds now. */
    public static Gear gear(LivingEntity wearer) {
        long tick = wearer.level().getGameTime();
        if (wearer == lastWearer && tick == lastTick && last != null) return last;
        Gear gear = new Gear(wearer.getItemBySlot(EquipmentSlot.HEAD).copy(), wearer.getItemBySlot(EquipmentSlot.CHEST).copy(),
                wearer.getItemBySlot(EquipmentSlot.LEGS).copy(), wearer.getItemBySlot(EquipmentSlot.FEET).copy(),
                wearer.getMainHandItem().copy(), wearer.getOffhandItem().copy(), wearer.getMainArm(), wearer,
                wearer instanceof AbstractClientPlayer player ? ConjuredArmorLayer.worn(player) : null);
        lastWearer = wearer; lastTick = tick; last = gear;
        return gear;
    }

    /**
     * Sets the arm poses vanilla gives {@code player} for what they hold (a held item lifts the arm, a drawn bow raises
     * both), before the copy's {@code setupAnim}, so a held item sits in the hand as it does on the real body.
     */
    public static void hold(HumanoidModel<?> model, LivingEntity player) {
        HumanoidModel.ArmPose main = armPose(player, InteractionHand.MAIN_HAND), off = armPose(player, InteractionHand.OFF_HAND);
        if (main.isTwoHanded()) off = player.getOffhandItem().isEmpty() ? HumanoidModel.ArmPose.EMPTY : HumanoidModel.ArmPose.ITEM;
        boolean right = player.getMainArm() == HumanoidArm.RIGHT;
        model.rightArmPose = right ? main : off;
        model.leftArmPose = right ? off : main;
    }

    /** {@code PlayerRenderer.getArmPose}, which is private (for any living body: a mob's copy holds its sword the same way). */
    private static HumanoidModel.ArmPose armPose(LivingEntity player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (stack.isEmpty()) return HumanoidModel.ArmPose.EMPTY;
        if (player.getUsedItemHand() == hand && player.getUseItemRemainingTicks() > 0) {
            UseAnim use = stack.getUseAnimation();
            if (use == UseAnim.BLOCK) return HumanoidModel.ArmPose.BLOCK;
            if (use == UseAnim.BOW) return HumanoidModel.ArmPose.BOW_AND_ARROW;
            if (use == UseAnim.SPEAR) return HumanoidModel.ArmPose.THROW_SPEAR;
            if (use == UseAnim.CROSSBOW) return HumanoidModel.ArmPose.CROSSBOW_CHARGE;
            if (use == UseAnim.SPYGLASS) return HumanoidModel.ArmPose.SPYGLASS;
            if (use == UseAnim.TOOT_HORN) return HumanoidModel.ArmPose.TOOT_HORN;
            if (use == UseAnim.BRUSH) return HumanoidModel.ArmPose.BRUSH;
        } else if (!player.swinging && stack.is(Items.CROSSBOW) && CrossbowItem.isCharged(stack)) {
            return HumanoidModel.ArmPose.CROSSBOW_HOLD;
        }
        try {
            HumanoidModel.ArmPose custom = IClientItemExtensions.of(stack).getArmPose(player, hand, stack);
            if (custom != null) return custom;
        } catch (RuntimeException ignored) {
            // Another mod's pose hook failed: the plain held pose still shows the item.
        }
        return HumanoidModel.ArmPose.ITEM;
    }

    /**
     * Draws {@code gear} on {@code body} (a player's, a {@code slim} one for slim skins, or any humanoid mob's), which is
     * posed at {@code pose}: armour, then held items, at {@code alpha}, every colour multiplied by {@code tint} (white
     * keeps the gear's own colours). Call it before drawing the body's skin (see the class note).
     */
    public static void draw(HumanoidModel<?> body, boolean slim, Gear gear, PoseStack pose, MultiBufferSource buffers, int light, float alpha,
                            int tint) {
        if (gear == null || alpha <= .01F) return;
        drawIn(body, slim, gear, pose, new Faded(buffers, alpha, tint), light);
    }

    /**
     * Draws {@code gear} into {@code buffers} exactly as given, for a copy that is not a faded likeness: Arc Step's
     * electrical facade sends it all through its field ({@link #as}).
     */
    public static void drawIn(HumanoidModel<?> body, boolean slim, Gear gear, PoseStack pose, MultiBufferSource buffers, int light) {
        if (gear == null) return;
        for (EquipmentSlot slot : ARMOR) armor(body, slim, gear, slot, pose, buffers, light);
        if (gear.conjured() != null) ConjuredArmorLayer.drawCopy(body, gear.conjured(), pose, buffers, light);
        hand(body, gear, HumanoidArm.RIGHT, pose, buffers, light);
        hand(body, gear, HumanoidArm.LEFT, pose, buffers, light);
    }

    /**
     * A buffer source that draws everything as {@code type} (glints left off), coloured {@code tint} at {@code alpha}.
     * Only what is written the way {@code type} is (the same vertex elements, drawn the same way) can be redrawn as it;
     * anything else is left off. A coat's glow (plain coloured quads) once went into an entity buffer, left every vertex
     * without its texture, light and normal, and crashed the game at the next flush (December 2026).
     */
    public static MultiBufferSource as(MultiBufferSource buffers, RenderType type, float alpha, int tint) {
        return asked -> glint(asked) || !redrawable(asked, type) ? Nowhere.INSTANCE
                : new Fade(buffers.getBuffer(type), alpha, (tint >> 16 & 255) / 255F, (tint >> 8 & 255) / 255F, (tint & 255) / 255F);
    }

    /** {@code buffers} with everything drawn into them see-through at {@code alpha}, coloured {@code tint}: a whole renderer's work, faded. */
    public static MultiBufferSource faded(MultiBufferSource buffers, float alpha, int tint) { return new Faded(buffers, alpha, tint); }

    /** True when what is written for {@code asked} can be sent to {@code into} as it is: one vertex format, one mode. */
    static boolean redrawable(RenderType asked, RenderType into) {
        return asked.format().equals(into.format()) && asked.mode() == into.mode();
    }

    /** Drops the baked armour meshes, so they are baked again from the current resources. */
    public static void reset() { inner = outer = slimInner = slimOuter = null; }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void armor(HumanoidModel<?> body, boolean slim, Gear gear, EquipmentSlot slot, PoseStack pose, MultiBufferSource buffers, int light) {
        ItemStack stack = gear.armor(slot);
        if (!(stack.getItem() instanceof ArmorItem item) || item.getEquipmentSlot() != slot || BROKEN.contains(stack.getItem())) return;
        try {
            boolean legs = slot == EquipmentSlot.LEGS;
            HumanoidArmorModel<LivingEntity> base = base(slim, legs);
            ((HumanoidModel) body).copyPropertiesTo(base);
            show(base, slot);
            LivingEntity wearer = gear.wearer();
            Model model = wearer == null ? base : ClientHooks.getArmorModel(wearer, stack, slot, base);
            IClientItemExtensions extensions = IClientItemExtensions.of(stack);
            if (wearer != null) extensions.setupModelAnimations(wearer, stack, slot, model, 0, 0, 0, 0, 0, 0);
            ArmorMaterial material = item.getMaterial().value();
            int fallback = extensions.getDefaultDyeColor(stack);
            for (int i = 0; i < material.layers().size(); i++) {
                ArmorMaterial.Layer layer = material.layers().get(i);
                int colour = wearer == null ? (layer.dyeable() ? fallback : -1) : extensions.getArmorLayerTintColor(stack, wearer, layer, i, fallback);
                if (colour == 0) continue;
                var texture = wearer == null ? layer.texture(legs) : ClientHooks.getArmorTexture(wearer, stack, layer, legs, slot);
                model.renderToBuffer(pose, buffers.getBuffer(RenderType.armorCutoutNoCull(texture)), light, OverlayTexture.NO_OVERLAY, colour);
            }
            ArmorTrim trim = stack.get(DataComponents.TRIM);
            if (trim != null) {
                TextureAtlasSprite sprite = Minecraft.getInstance().getModelManager().getAtlas(Sheets.ARMOR_TRIMS_SHEET)
                        .getSprite(legs ? trim.innerTexture(item.getMaterial()) : trim.outerTexture(item.getMaterial()));
                model.renderToBuffer(pose, sprite.wrap(buffers.getBuffer(Sheets.armorTrimsSheet(trim.pattern().value().decal()))),
                        light, OverlayTexture.NO_OVERLAY);
            }
        } catch (RuntimeException broken) {
            BROKEN.add(stack.getItem());
            HeroesEvolved.LOGGER.warn("An afterimage could not draw {}; it is left off copies from now on", stack.getItem(), broken);
        }
    }

    private static void hand(HumanoidModel<?> body, Gear gear, HumanoidArm arm, PoseStack pose, MultiBufferSource buffers, int light) {
        ItemStack stack = gear.held(arm);
        if (stack.isEmpty() || BROKEN.contains(stack.getItem())) return;
        Minecraft mc = Minecraft.getInstance();
        boolean left = arm == HumanoidArm.LEFT;
        ItemDisplayContext context = left ? ItemDisplayContext.THIRD_PERSON_LEFT_HAND : ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
        pose.pushPose();
        try {
            // ItemInHandLayer's own placement.
            body.translateToHand(arm, pose);
            pose.mulPose(Axis.XP.rotationDegrees(-90));
            pose.mulPose(Axis.YP.rotationDegrees(180));
            pose.translate((left ? -1 : 1) / 16F, .125F, -.625F);
            if (gear.wearer() != null)
                mc.getEntityRenderDispatcher().getItemInHandRenderer().renderItem(gear.wearer(), stack, context, left, pose, buffers, light);
            else mc.getItemRenderer().renderStatic(stack, context, light, OverlayTexture.NO_OVERLAY, pose, buffers, mc.level, 0);
        } catch (RuntimeException broken) {
            BROKEN.add(stack.getItem());
            HeroesEvolved.LOGGER.warn("An afterimage could not draw {}; it is left off copies from now on", stack.getItem(), broken);
        } finally {
            pose.popPose();
        }
    }

    private static HumanoidArmorModel<LivingEntity> base(boolean slim, boolean legs) {
        var models = Minecraft.getInstance().getEntityModels();
        if (inner == null) {
            inner = new HumanoidArmorModel<>(models.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR));
            outer = new HumanoidArmorModel<>(models.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR));
            slimInner = new HumanoidArmorModel<>(models.bakeLayer(ModelLayers.PLAYER_SLIM_INNER_ARMOR));
            slimOuter = new HumanoidArmorModel<>(models.bakeLayer(ModelLayers.PLAYER_SLIM_OUTER_ARMOR));
        }
        return slim ? (legs ? slimInner : slimOuter) : (legs ? inner : outer);
    }

    /** Which parts a piece shows, as vanilla's armour layer decides it. */
    public static void show(HumanoidModel<?> model, EquipmentSlot slot) {
        model.setAllVisible(false);
        switch (slot) {
            case HEAD -> { model.head.visible = true; model.hat.visible = true; }
            case CHEST -> { model.body.visible = true; model.rightArm.visible = true; model.leftArm.visible = true; }
            case LEGS -> { model.body.visible = true; model.rightLeg.visible = true; model.leftLeg.visible = true; }
            case FEET -> { model.rightLeg.visible = true; model.leftLeg.visible = true; }
            default -> { }
        }
    }

    /** {@code type} with blending on, so a vertex's alpha fades it; every other part of its state is its own. */
    static RenderType faded(RenderType type) {
        return FADED.computeIfAbsent(type, t -> new RenderType(HeroesEvolved.MOD_ID + "_faded_" + t, t.format(), t.mode(), t.bufferSize(),
                t.affectsCrumbling(), t.sortOnUpload(), () -> {
                    t.setupRenderState();
                    RenderSystem.enableBlend();
                    RenderSystem.defaultBlendFunc();
                }, () -> {
                    RenderSystem.disableBlend();
                    t.clearRenderState();
                }) {});
    }

    /** True for the enchantment glints, which a copy leaves off: they add light, so they'd show at full strength. */
    private static boolean glint(RenderType type) {
        return type == RenderType.armorEntityGlint() || type == RenderType.glint() || type == RenderType.glintTranslucent()
                || type == RenderType.entityGlint() || type == RenderType.entityGlintDirect();
    }

    /** A buffer source whose every buffer is see-through and coloured like the copy. */
    record Faded(MultiBufferSource inner, float alpha, int tint) implements MultiBufferSource {
        @Override public VertexConsumer getBuffer(RenderType type) {
            if (glint(type)) return Nowhere.INSTANCE;
            return new Fade(inner.getBuffer(faded(type)), alpha, (tint >> 16 & 255) / 255F, (tint >> 8 & 255) / 255F, (tint & 255) / 255F);
        }
    }

    private record Fade(VertexConsumer inner, float alpha, float r, float g, float b) implements VertexConsumer {
        @Override public VertexConsumer addVertex(float x, float y, float z) { inner.addVertex(x, y, z); return this; }
        @Override public VertexConsumer setColor(int red, int green, int blue, int a) {
            inner.setColor((int) (red * r), (int) (green * g), (int) (blue * b), (int) (a * alpha));
            return this;
        }
        @Override public VertexConsumer setUv(float u, float v) { inner.setUv(u, v); return this; }
        @Override public VertexConsumer setUv1(int u, int v) { inner.setUv1(u, v); return this; }
        @Override public VertexConsumer setUv2(int u, int v) { inner.setUv2(u, v); return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { inner.setNormal(x, y, z); return this; }
    }

    private enum Nowhere implements VertexConsumer {
        INSTANCE;
        @Override public VertexConsumer addVertex(float x, float y, float z) { return this; }
        @Override public VertexConsumer setColor(int red, int green, int blue, int alpha) { return this; }
        @Override public VertexConsumer setUv(float u, float v) { return this; }
        @Override public VertexConsumer setUv1(int u, int v) { return this; }
        @Override public VertexConsumer setUv2(int u, int v) { return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { return this; }
    }
}

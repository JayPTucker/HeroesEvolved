package com.jayptucker.heroesevolved.entity.client;

import com.jayptucker.heroesevolved.client.ClientTeam;
import com.jayptucker.heroesevolved.client.DuplicationClient;
import com.jayptucker.heroesevolved.client.MorphClient;
import com.jayptucker.heroesevolved.client.effects.Careful;
import com.jayptucker.heroesevolved.duplication.DupGeometry;
import com.jayptucker.heroesevolved.shapeshift.ShapeDecoy;
import com.jayptucker.heroesevolved.shapeshift.ShapeshiftForm;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderNameTagEvent;
import net.neoforged.neoforge.common.util.TriState;

/**
 * Draws a Decoy as the shape its maker wore: the same creature, or the same person (a double with their skin and name
 * tag), standing still where they were. The seam down its back is drawn by {@code ShapeTrickArt}; that seam is the only
 * thing that tells a careful eye it is empty.
 */
public final class ShapeDecoyRenderer extends EntityRenderer<ShapeDecoy> {
    private static final ResourceLocation NONE = ResourceLocation.withDefaultNamespace("textures/misc/white.png");

    public ShapeDecoyRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = .45F;
    }

    /** The body drawn for {@code decoy}, made on first use; null if it can't be. */
    public static LivingEntity standIn(ShapeDecoy decoy) {
        if (decoy.standIn instanceof LivingEntity existing) return existing;
        ShapeshiftForm form = decoy.form();
        if (form == null || !(decoy.level() instanceof ClientLevel level)) return null;
        LivingEntity made;
        if (form.person()) made = MorphClient.person(level, form.personOrNull());
        else {
            made = MorphClient.creature(level, form);
            if (made == null) return null;
        }
        made.setSilent(true);
        decoy.standIn = made;
        return made;
    }

    /**
     * Puts the decoy's place, facing, swing and hurt flash on the body drawn for it. A speedster's copy (a Mirage's, or
     * a Between Heartbeats illusion) and a Space-Time user's other self are also dressed in their maker's own armour and
     * held items: they are them.
     */
    public static void sync(ShapeDecoy decoy, LivingEntity body) {
        body.setPosRaw(decoy.getX(), decoy.getY(), decoy.getZ());
        body.xo = decoy.xo; body.yo = decoy.yo; body.zo = decoy.zo;
        body.setYRot(decoy.getYRot()); body.yRotO = decoy.yRotO;
        body.yBodyRot = decoy.yBodyRot; body.yBodyRotO = decoy.yBodyRotO;
        body.yHeadRot = decoy.yHeadRot; body.yHeadRotO = decoy.yHeadRotO;
        body.setOnGround(true);
        body.tickCount = decoy.tickCount;
        body.hurtTime = decoy.hurtTime;
        body.swinging = decoy.swinging;
        body.swingingArm = decoy.swingingArm;
        body.swingTime = decoy.swingTime;
        body.attackAnim = decoy.attackAnim;
        body.oAttackAnim = decoy.oAttackAnim;
        if (decoy.copy()) {
            // Gestures, leans and carried poses are all looked up by id: it answers to its own.
            body.setId(decoy.getId());
            if (body instanceof MorphClient.Double person && decoy.level().getEntity(decoy.ownerId()) instanceof LivingEntity owner) person.like(owner, decoy.distanceToSqr(owner) < 24 * 24);
        }
        if ((decoy.speedster() || decoy.secondSelf()) && decoy.ownerId() >= 0 && decoy.level().getEntity(decoy.ownerId()) instanceof LivingEntity owner)
            dress(owner, body);
    }

    /** The maker's armour and held items on the copy, changed only when they differ. */
    private static void dress(LivingEntity owner, LivingEntity body) {
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot.getType() != EquipmentSlot.Type.HAND && slot.getType() != EquipmentSlot.Type.HUMANOID_ARMOR) continue;
            ItemStack worn = owner.getItemBySlot(slot);
            if (!ItemStack.matches(body.getItemBySlot(slot), worn)) body.setItemSlot(slot, worn.copy());
        }
    }

    // ---- One of a Duplicator's bodies

    /** Whether it is still opening out like cut paper: {@code DupArt} draws it until it is there. */
    public static boolean opening(ShapeDecoy decoy, float partial) { return decoy.copy() && decoy.tickCount + partial < DupGeometry.SPLIT; }

    private static ShapeDecoy drawing;

    /** Whose name goes over which of them: over all of them to a stranger, only over the one they are in to a friend, and to them, small, over the others. */
    public static void name(RenderNameTagEvent event) {
        if (drawing == null || event.getEntity() != drawing.standIn) return;
        var me = Minecraft.getInstance().player;
        var maker = drawing.form() == null ? null : drawing.form().personOrNull();
        if (me != null && (drawing.ownerId() == me.getId() || maker != null && ClientTeam.ally(maker.getId()))) event.setCanRender(TriState.FALSE);
    }

    private void copy(ShapeDecoy decoy, LivingEntity body, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        if (opening(decoy, partial) || DuplicationClient.eyes() == decoy.getId()) return;
        Minecraft mc = Minecraft.getInstance();
        // For the tick in which they change places the other is still standing in your eyes.
        if (mc.player != null && decoy.ownerId() == mc.player.getId() && mc.options.getCameraType().isFirstPerson() && decoy.getBoundingBox().inflate(.15).contains(mc.gameRenderer.getMainCamera().getPosition())) return;
        float thin = DuplicationClient.thinned(decoy.getId(), partial);
        pose.pushPose();
        if (thin > 0) {
            // Edge on to the eye, whichever way they face: they are there, and what is behind them can be seen.
            Vec3 way = decoy.getPosition(partial).subtract(mc.gameRenderer.getMainCamera().getPosition());
            float turn = (float) Math.atan2(way.x, way.z);
            pose.mulPose(Axis.YP.rotation(turn));
            pose.scale(Mth.lerp(thin, 1, .07F), 1, 1);
            pose.mulPose(Axis.YP.rotation(-turn));
        }
        drawing = decoy;
        try { Careful.draw(body, pose, buffers, to -> mc.getEntityRenderDispatcher().getRenderer(body).render(body, decoy.getYRot(), partial, pose, to, light)); } finally { drawing = null; }
        pose.popPose();
        if (mc.player != null && decoy.ownerId() == mc.player.getId() && decoy.form() != null && decoy.form().person() && Minecraft.renderNames() && thin < .5F) {
            pose.pushPose();
            pose.translate(0, (decoy.getBbHeight() + .5F) * .42F - .12F, 0);
            pose.scale(.58F, .58F, .58F);
            renderNameTag(decoy, mc.player.getDisplayName(), pose, buffers, light, partial);
            pose.popPose();
        }
    }

    @Override
    public void render(ShapeDecoy decoy, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        ShapeshiftForm form = decoy.form();
        if (form != null && form.isBlock()) {
            // A block's empty shell: the block itself, standing where you stood.
            pose.pushPose();
            pose.translate(-.5, 0, -.5);
            com.jayptucker.heroesevolved.client.BlockFormClient.draw(pose, buffers, decoy.level(), form.blockOrNull(),
                    net.minecraft.core.BlockPos.containing(decoy.getX(), decoy.getY() + .5, decoy.getZ()), false);
            pose.popPose();
            return;
        }
        LivingEntity body = standIn(decoy);
        if (body == null) return;
        sync(decoy, body);
        if (decoy.copy()) { copy(decoy, body, partial, pose, buffers, light); return; }
        float size = decoy.getScale();
        pose.pushPose();
        if (Math.abs(size - 1) > 1e-3) pose.scale(size, size, size);
        Careful.draw(body, pose, buffers, to -> Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(body).render(body, decoy.getYRot(), partial, pose, to, light));
        pose.popPose();
    }

    @Override public ResourceLocation getTextureLocation(ShapeDecoy decoy) { return NONE; }
}

package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.client.effects.KatanaTrail;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.BodyRig;
import com.jayptucker.heroesevolved.network.ClientArmPoseState;
import com.jayptucker.heroesevolved.network.ClientFists;
import com.jayptucker.heroesevolved.network.ClientSwordWorn;
import com.jayptucker.heroesevolved.network.SwordMovePayload;
import com.jayptucker.heroesevolved.sword.Katana;
import com.jayptucker.heroesevolved.sword.KatanaMotion;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;

/**
 * Hiro's sword in the hands of the players on screen: a click becomes the next cut ({@link #swing}), taking it in hand draws
 * it and changing to something else puts it back ({@link #tick}); its arms in third person ({@link #third}) and all of it in
 * first person ({@link #first}). {@link SwordBackLayer} draws the sword and its sheath on a body. The shapes and timing are
 * {@link KatanaMotion}'s, the order of the cuts {@link Katana}'s.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class KatanaClient {
    /** Milliseconds the sword takes from where it was into a move in first person, and to come back to vanilla's hold. */
    private static final int INTO = 70;
    /** Ticks a cut or a draw takes at its end to come back to vanilla's hold. */
    private static final float BACK = 4;
    /** How much of the look's pitch a cut follows. */
    private static final float PITCH = .65F;

    // The local player's: the last cut and when, whether the attack key is behind this swing, and what the hand held.
    private static ArmPose last;
    private static int lastAt = -1000, clicked = -1000, drawnAt = -1000;
    private static boolean held;
    private static LocalPlayer whose;

    // First person: the sword as last drawn, and what the move showing began from.
    private static final Matrix4f shown = new Matrix4f(), from = new Matrix4f();
    private static long shownAt = -1000, key, since;

    /** The wrist of a body holding the sword, blended like its limbs are ({@link BodyMotion}). */
    private static final class Grip {
        final Blend blend = new Blend();
        final Quaternionf turn = new Quaternionf(), left = new Quaternionf();
    }

    private static final Map<Integer, Grip> GRIPS = new HashMap<>();

    private KatanaClient() {}

    // ------------------------------------------------------------------
    // Making the moves
    // ------------------------------------------------------------------

    /** The attack key, as opposed to a hand swung for a door or a lever. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void click(InputEvent.InteractionKeyMappingTriggered event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (event.isAttack() && player != null) clicked = player.tickCount;
    }

    /** A body swings the sword: true if it is one of its cuts, and vanilla's own swing is not to be drawn. */
    public static boolean swing(LivingEntity body) {
        Minecraft mc = Minecraft.getInstance();
        if (!(body instanceof AbstractClientPlayer)) return false;
        if (body != mc.player) {
            ArmPose pose = ClientArmPoseState.get(body.getId());
            return pose != null && KatanaMotion.cut(pose);
        }
        LocalPlayer player = mc.player;
        if (clicked != player.tickCount || mc.gameMode == null || mc.gameMode.isDestroying()) return false;
        int gap = player.tickCount - lastAt;
        if (gap >= 0 && gap < Katana.SOONEST) return true;
        boolean falling = !player.onGround() && player.fallDistance > .2F && !player.isInWater() && !player.onClimbable() && !player.isPassenger()
                && !player.isFallFlying() && !player.getAbilities().flying;
        last = Katana.next(last, gap < 0 ? 1000 : gap, player.isSprinting() && player.onGround(), falling);
        lastAt = player.tickCount;
        play(player, last);
        return true;
    }

    private static void play(LocalPlayer player, ArmPose pose) {
        ClientArmPoseState.set(player.getId(), pose, Katana.length(pose));
        player.level().playLocalSound(player.getX(), player.getY() + 1, player.getZ(), Katana.sound(pose), SoundSource.PLAYERS,
                KatanaMotion.cut(pose) ? .55F : .7F, Katana.pitch(pose) * (.97F + player.getRandom().nextFloat() * .06F), false);
        PacketDistributor.sendToServer(new SwordMovePayload(pose.ordinal()));
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) return;
        boolean holds = Katana.ready(player);
        if (player != whose) {
            // Joining, waking or changing world with it already in hand is not drawing it.
            whose = player;
            held = holds;
            last = null;
            lastAt = clicked = drawnAt = -1000;
        }
        // (In Sylar's death's film the sword comes and goes as that has it: client/hole/UndoneFilm.)
        if (com.jayptucker.heroesevolved.client.hole.LastCutFilm.playing()) held = holds;
        if (holds != held && !mc.isPaused()) {
            held = holds;
            ArmPose playing = ClientArmPoseState.get(player.getId());
            if (player.isSpectator() || !player.isAlive()) playing = null;
            else if (holds) {
                drawnAt = player.tickCount;
                last = null;
                // Moved over from the other hand, it is out already.
                if (!Katana.is(player.getOffhandItem()) && (playing == null || KatanaMotion.owns(playing))) play(player, ArmPose.KATANA_DRAW);
            } else if (Katana.carries(player) && !Katana.drawn(player)) {
                // Scrolled past before it was out of the sheath: the hand just comes away again.
                if (player.tickCount - drawnAt < KatanaMotion.CLEAR) ClientArmPoseState.set(player.getId(), ArmPose.KATANA_DRAW, -1);
                else if (playing == null || KatanaMotion.owns(playing)) play(player, ArmPose.KATANA_SHEATHE);
            } else if (playing != null && KatanaMotion.owns(playing)) ClientArmPoseState.set(player.getId(), playing, -1);
        }
        // Vanilla turns a body to face what it swings at; these swings aren't vanilla's, so do the same for them.
        for (AbstractClientPlayer body : mc.level.players()) {
            ArmPose pose = ClientArmPoseState.get(body.getId());
            if (pose != null && KatanaMotion.cut(pose) && !body.isPassenger()) body.yBodyRot = Mth.approachDegrees(body.yBodyRot, body.getYHeadRot(), 35);
        }
    }

    @SubscribeEvent
    public static void leave(EntityLeaveLevelEvent event) {
        if (!event.getLevel().isClientSide || !(event.getEntity() instanceof Player)) return;
        ClientSwordWorn.set(event.getEntity().getId(), false);
        GRIPS.remove(event.getEntity().getId());
    }

    @SubscribeEvent
    public static void out(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientSwordWorn.clear();
        GRIPS.clear();
        whose = null;
        shownAt = -1000;
    }

    /** Whether the sheath is on this body's back: your own from your own pack, anyone else's as the server says. */
    public static boolean worn(AbstractClientPlayer body) {
        return Katana.drawn(body) || (body == Minecraft.getInstance().player ? Katana.carries(body) : ClientSwordWorn.is(body.getId()));
    }

    // ------------------------------------------------------------------
    // On a body
    // ------------------------------------------------------------------

    static boolean owns(ArmPose pose) { return KatanaMotion.owns(pose); }

    private static float side(LivingEntity body) { return body.getMainArm() == HumanoidArm.RIGHT ? 1 : -1; }

    /** The arms, in third person: a cut follows the look up and down, the thrust goes exactly where it points. */
    static void third(PlayerModel<?> model, LivingEntity body, ArmPose pose, ModelPart main, ModelPart off) {
        float age = ClientArmPoseState.ageTicks(body.getId());
        KatanaMotion.Shape shape = KatanaMotion.shape(pose, age);
        KatanaMotion.Frame frame = KatanaMotion.frame(shape, side(body), body.getOffhandItem().isEmpty());
        Quaternionf look = new Quaternionf();
        if (pose == ArmPose.KATANA_TSUKI) look.rotateY(model.head.yRot).rotateX(model.head.xRot);
        else if (KatanaMotion.cut(pose)) look.rotateX(model.head.xRot * PITCH);
        turn(main, new Quaternionf(look).mul(frame.main()));
        turn(off, shape.grip() > 0 ? new Quaternionf().slerp(look, shape.grip()).mul(frame.off()) : frame.off());
    }

    private static void turn(ModelPart arm, Quaternionf to) {
        Vector3f angles = BodyRig.angles(to);
        arm.setRotation(angles.x, angles.y, angles.z);
    }

    /**
     * The wrist a body holds the sword with now, on top of vanilla's grip, or null for vanilla's own: a move's, carried
     * over from the one before and back to nothing after it. Call it once a frame, as the body is drawn.
     */
    static Quaternionf wrist(LivingEntity body) {
        int id = body.getId();
        ArmPose pose = ClientArmPoseState.get(id);
        boolean ours = pose != null && KatanaMotion.owns(pose);
        Grip grip = GRIPS.get(id);
        if (!ours && grip == null) return null;
        if (grip == null) GRIPS.put(id, grip = new Grip());
        Quaternionf target = ours ? KatanaMotion.frame(pose, ClientArmPoseState.ageTicks(id), side(body), true).wrist() : new Quaternionf();
        long now = ClientArmPoseState.now(id);
        if (grip.blend.changes(ours ? ClientArmPoseState.key(id) : 0, now, ours ? ClientArmPoseState.began(id) : now,
                ours ? BodyMotion.STRIKE : BodyMotion.REST, !ours)) {
            if (grip.blend.stale()) grip.left.identity();
            else grip.left.set(grip.turn).mul(new Quaternionf(target).conjugate());
            if (grip.left.w < 0) grip.left.set(-grip.left.x, -grip.left.y, -grip.left.z, -grip.left.w);
        }
        float left = grip.blend.left(now);
        grip.turn.set(new Quaternionf().slerp(grip.left, left).mul(target));
        if (!ours && left <= 0) {
            GRIPS.remove(id);
            return null;
        }
        return new Quaternionf(grip.turn);
    }

    /** Whether {@link SwordBackLayer} draws what this body's main hand holds, so vanilla leaves it out. */
    public static boolean takes(LivingEntity body, ItemStack stack, HumanoidArm arm) {
        if (!(body instanceof AbstractClientPlayer) || arm != body.getMainArm()) return false;
        ArmPose pose = ClientArmPoseState.get(body.getId());
        // The hand is still putting the sword away: what it takes next isn't in it yet.
        if (pose == ArmPose.KATANA_SHEATHE) return ClientArmPoseState.ageTicks(body.getId()) < KatanaMotion.HOME && worn((AbstractClientPlayer) body);
        return Katana.is(stack) && (pose != null && KatanaMotion.owns(pose) || GRIPS.containsKey(body.getId()));
    }

    /** Draws the sword with {@code pose} already at its model's own space, in sixteenths of a block. */
    static void draw(LivingEntity body, ItemStack stack, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.scale(16, 16, 16);
        pose.translate(.5F, .5F, .5F);
        Minecraft.getInstance().getEntityRenderDispatcher().getItemInHandRenderer().renderItem(body, stack, ItemDisplayContext.NONE, false, pose, buffers, light);
        pose.popPose();
    }

    // ------------------------------------------------------------------
    // In first person
    // ------------------------------------------------------------------

    /** The sword's moves in first person, for {@code events/FirstPersonArmEvents}: true if this hand is drawn here. */
    public static boolean first(RenderHandEvent event, AbstractClientPlayer player) {
        ArmPose pose = ClientArmPoseState.get(player.getId());
        if (pose == null || !KatanaMotion.owns(pose)) return false;
        boolean away = pose == ArmPose.KATANA_SHEATHE;
        float age = ClientArmPoseState.ageTicks(player.getId());
        if (event.getHand() == InteractionHand.OFF_HAND) return false;
        if (!away && !Katana.is(event.getItemStack())) return false;
        if (away && age >= KatanaMotion.MOUTH + 1) return false;      // out of sight behind the shoulder: the next thing comes up
        long now = ClientArmPoseState.now(player.getId());
        float side = side(player);
        Matrix4f idle = KatanaMotion.idle(side, away ? 0 : event.getEquipProgress());
        if (ClientArmPoseState.key(player.getId()) != key) {
            key = ClientArmPoseState.key(player.getId());
            since = now;
            boolean on = now - shownAt >= 0 && now - shownAt < 150;
            from.set(on ? shown : idle);
            // A draw brings the sword from over the shoulder, whatever was in the hand.
            if (pose == ArmPose.KATANA_DRAW && !on) since = now - INTO;
        }
        KatanaMotion.Eye eye = KatanaMotion.eye(pose, age);
        Matrix4f target = KatanaMotion.eyeSword(eye, side);
        float into = Beats.ease(Beats.Ease.SMOOTH, Mth.clamp((now - since) / (float) INTO, 0, 1));
        float back = away ? 0 : Beats.move(age, Katana.length(pose) - BACK, Katana.length(pose), Beats.Ease.SMOOTH);
        Matrix4f sword = KatanaMotion.mix(KatanaMotion.mix(from, target, into), idle, back);
        shown.set(sword);
        shownAt = now;
        // Vanilla's next item waits under the view until the sword is away.
        if (away) Minecraft.getInstance().gameRenderer.itemInHandRenderer.itemUsed(InteractionHand.MAIN_HAND);

        PoseStack stack = event.getPoseStack();
        MultiBufferSource buffers = event.getMultiBufferSource();
        int light = event.getPackedLight();
        stack.pushPose();
        stack.mulPose(sword);
        draw(player, away ? carried(player) : event.getItemStack(), stack, buffers, light);
        stack.popPose();
        arm(stack, buffers, light, player, player.getMainArm(), KatanaMotion.eyeArm(sword, side, false, 1 - back * back));
        if (eye.grip() > 0 && player.getOffhandItem().isEmpty())
            arm(stack, buffers, light, player, player.getMainArm().getOpposite(), KatanaMotion.eyeArm(sword, side, true, eye.grip() * into * (1 - back)));
        if (KatanaMotion.cut(pose)) {
            Matrix4f fix = new Matrix4f(sword).mul(new Matrix4f(target).invert());
            KatanaTrail.draw(stack, buffers, pose, age, at -> new Matrix4f(fix).mul(KatanaMotion.eyeSword(KatanaMotion.eye(pose, at), side)), 1 - back, .024F);
        }
        return true;
    }

    /** The sword wherever it is in this player's pack, or a plain one for a body whose pack can't be seen. */
    static ItemStack carried(Player player) {
        if (Katana.is(player.getMainHandItem())) return player.getMainHandItem();
        if (Katana.is(player.getOffhandItem())) return player.getOffhandItem();
        for (ItemStack stack : player.getInventory().items) if (Katana.is(stack)) return stack;
        if (plain == null) plain = new ItemStack(com.jayptucker.heroesevolved.registry.ModItems.HIRO_SWORD.get());
        return plain;
    }

    /** Made when first asked for: this class loads before there are any items. */
    private static ItemStack plain;

    static void arm(PoseStack stack, MultiBufferSource buffers, int light, AbstractClientPlayer player, HumanoidArm which, Matrix4f at) {
        PlayerRenderer renderer = (PlayerRenderer) Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(player);
        boolean right = which == HumanoidArm.RIGHT;
        ModelPart arm = right ? renderer.getModel().rightArm : renderer.getModel().leftArm;
        ModelPart sleeve = right ? renderer.getModel().rightSleeve : renderer.getModel().leftSleeve;
        var texture = player.getSkin().texture();
        var form = MorphClient.formArm(player, which);
        if (form != null) {
            arm = form.arm();
            texture = form.texture();
        }
        var was = arm.storePose();
        var sleeveWas = sleeve.storePose();
        stack.pushPose();
        stack.mulPose(at);
        stack.scale(16, 16, 16);        // a part draws in blocks
        try {
            arm.setPos(0, 0, 0);
            arm.setRotation(0, 0, 0);
            var buffer = buffers.getBuffer(form != null ? RenderType.entityCutoutNoCull(texture) : RenderType.entityTranslucent(texture));
            arm.render(stack, buffer, light, OverlayTexture.NO_OVERLAY);
            if (form == null && player.isModelPartShown(right ? PlayerModelPart.RIGHT_SLEEVE : PlayerModelPart.LEFT_SLEEVE)) {
                sleeve.copyFrom(arm);
                sleeve.render(stack, buffer, light, OverlayTexture.NO_OVERLAY);
            }
            if (form == null) com.jayptucker.heroesevolved.render.LastDayGrimeLayer.firstPersonArm(stack, buffers, light, player, which, arm, sleeve, Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false));
            ShardBlade.firstPersonArm(stack, buffers, light, player, which, arm, Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false));
            BarkSkin.firstPersonArm(stack, buffers, light, player, which, arm, Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false));
        } finally {
            arm.loadPose(was);
            sleeve.loadPose(sleeveWas);
            stack.popPose();
        }
    }

    /** Whether this body's fists are up, with what it holds put by ({@code combat/FightingStyles}). */
    static boolean stowed(LivingEntity body, ItemStack stack) {
        return ClientFists.hides(body, stack) || com.jayptucker.heroesevolved.client.hole.LastCutClient.hides(body, stack);
    }
}

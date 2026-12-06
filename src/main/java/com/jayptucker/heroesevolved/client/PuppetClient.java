package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.effects.PuppetCamera;
import com.jayptucker.heroesevolved.network.MindInputPayload;
import com.jayptucker.heroesevolved.network.PuppetCorrectionPayload;
import com.jayptucker.heroesevolved.network.PuppetMovePayload;
import com.jayptucker.heroesevolved.telepathy.PuppetBodies;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.CalculatePlayerTurnEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Puppet, walked here. While you hold a body, this client moves it with your keys and its own physics, the way it moves
 * your own player, and tells the server each step ({@link PuppetMovePayload}); the server checks the step and corrects
 * it only when it disagrees ({@link PuppetCorrectionPayload}). Before, every key went to the server and the body only
 * moved when the server's update came back, three ticks late and in jumps, with the view tied to it.
 *
 * <p>The body counts as "controlled here" ({@code PuppetDriveMixin}), so vanilla runs its physics on this client and
 * stops pulling it toward the server's position; the server's motion updates for it are ignored
 * ({@code PuppetMotionMixin}) because the server sends what pushed it instead. A player body's client never walks
 * itself, so {@code PuppetWalkMixin} walks it after its tick.
 *
 * <p>The possessed player's own client is the other half: their body is moved for them, so their view follows the
 * server's pose each tick, eased between ticks, and their mouse can't turn it.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class PuppetClient {
    /** The body this client walks right now. A plain field: the mixins ask about it for every entity. */
    private static Entity driven;
    /** The number of the server's last correction, which every step carries. */
    private static int snap;
    private static boolean jump;
    private static int jumpDelay;

    /** Where a possessed player's body is, as the server last said, and the pose before it (eased between). */
    private static Vec3 posed;
    private static float posedYaw, posedPitch, lastYaw, lastPitch;
    private static long posedAt = -1000;

    private PuppetClient() {}

    /** Whether this client walks {@code entity} (a body held with Puppet). */
    public static boolean drives(Entity entity) {
        return entity != null && entity == driven;
    }

    /** Puppet control began: this client walks the body from now. */
    static void take(Entity body) {
        if (driven == body) return;
        release();
        driven = body;
        snap = 0;
        jumpDelay = 0;
    }

    /** Control ended: the body goes back to following the server. */
    static void release() {
        if (driven instanceof LivingEntity body) {
            body.xxa = 0;
            body.yya = 0;
            body.zza = 0;
            body.setJumping(false);
            body.setShiftKeyDown(false);
            if (!(body instanceof Mob)) body.setSprinting(false);
        }
        driven = null;
        posed = null;
    }

    private static float axis(boolean a, boolean b) { return (a ? 1 : 0) - (b ? 1 : 0); }

    /** The keys, onto the body, before it ticks. */
    @SubscribeEvent
    public static void beforeTick(ClientTickEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null) { driven = null; posed = null; return; }
        if (TelepathyClient.role() != 2 || !(driven instanceof LivingEntity body) || !body.isAlive() || body.level() != mc.level) return;
        boolean input = mc.screen == null;
        var o = mc.options;
        float forward = input ? axis(o.keyUp.isDown(), o.keyDown.isDown()) : 0, strafe = input ? axis(o.keyLeft.isDown(), o.keyRight.isDown()) : 0;
        boolean sneak = input && o.keyShift.isDown(), sprint = input && o.keySprint.isDown() && forward > 0 && !sneak;
        jump = input && o.keyJump.isDown();
        boolean attack = input && o.keyAttack.isDown(), use = input && o.keyUse.isDown();
        body.setYRot(p.getYRot());
        body.setXRot(p.getXRot());
        body.setYHeadRot(p.getYRot());
        Vec3 steer = PuppetBodies.steering(body, forward, strafe, p.getXRot(), jump, sneak);
        if (body instanceof Mob mob) {
            // setSpeed also sets the forward input (a mob's own AI walks that way), so it goes first.
            mob.setSpeed(PuppetBodies.walkSpeed(mob) * (sprint ? 1.3F : 1));
            mob.setXxa((float) steer.x);
            mob.setYya((float) steer.y);
            mob.setZza((float) steer.z);
            mob.setJumping(jump && !PuppetBodies.steersInThreeD(mob));
        } else {
            body.xxa = (float) steer.x;
            body.zza = (float) steer.z;
            body.setSprinting(sprint);
            body.setShiftKeyDown(sneak);
        }
        // The keys still go to the server too: sneaking, sprinting and a creeper's held swell are its to show.
        int held = (sprint ? 1 : 0) | (attack ? 2 : 0) | (use ? 4 : 0);
        PacketDistributor.sendToServer(new MindInputPayload(0, held, 0, forward, strafe, p.getYRot(), p.getXRot(), jump, sneak));
    }

    /** A player body never walks itself on another client: walk it here, after its tick ({@code PuppetWalkMixin}). */
    public static void walkPlayer(RemotePlayer player) {
        if (player != driven) return;
        if (jumpDelay > 0) jumpDelay--;
        if (jump && player.onGround() && jumpDelay == 0) {
            player.jumpFromGround();
            jumpDelay = 10;
        }
        player.travel(new Vec3(player.xxa, player.yya, player.zza));
    }

    /** The step the body took this tick, to the server. */
    @SubscribeEvent
    public static void afterTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || TelepathyClient.role() != 2 || !(driven instanceof LivingEntity body) || !body.isAlive()) return;
        body.setYHeadRot(p.getYRot());
        Vec3 v = body.getDeltaMovement();
        PacketDistributor.sendToServer(new PuppetMovePayload(snap, body.getX(), body.getY(), body.getZ(),
                (float) v.x, (float) v.y, (float) v.z, p.getYRot(), p.getXRot()));
    }

    /** The server's word on a held body (see {@link PuppetCorrectionPayload}). */
    public static void correct(PuppetCorrectionPayload c) {
        Minecraft mc = Minecraft.getInstance();
        switch (c.kind()) {
            case PuppetCorrectionPayload.IMPULSE -> {
                if (driven != null && c.snap() == snap) driven.setDeltaMovement(driven.getDeltaMovement().add(c.vx(), c.vy(), c.vz()));
            }
            case PuppetCorrectionPayload.SNAP -> {
                if (driven == null) return;
                Vec3 before = driven.getEyePosition();
                snap = c.snap();
                driven.setPos(c.x(), c.y(), c.z());
                driven.xo = driven.xOld = c.x();
                driven.yo = driven.yOld = c.y();
                driven.zo = driven.zOld = c.z();
                driven.setDeltaMovement(c.vx(), c.vy(), c.vz());
                // The view eases across the jump instead of cutting.
                PuppetCamera.jolt(before.subtract(driven.getEyePosition()));
            }
            case PuppetCorrectionPayload.POSE -> {
                if (mc.player == null) return;
                long now = mc.level == null ? 0 : mc.level.getGameTime();
                // A first pose (or one after a pause) starts from itself, not from a stale one.
                if (posed == null || now - posedAt > 10) { lastYaw = c.yaw(); lastPitch = c.pitch(); }
                else { lastYaw = posedYaw; lastPitch = posedPitch; }
                posed = new Vec3(c.x(), c.y(), c.z());
                posedYaw = c.yaw();
                posedPitch = c.pitch();
                posedAt = now;
            }
            default -> { }
        }
    }

    /** Whether someone else is moving this player's own body now. */
    private static boolean held(Minecraft mc) {
        return mc.player != null && mc.level != null && TelepathyClient.role() == 3 && TelepathyClient.controlled()
                && posed != null && mc.level.getGameTime() - posedAt <= 10;
    }

    /** A possessed player's body goes where the server put it, after their own tick (so the step is drawn eased). */
    @SubscribeEvent
    public static void afterOwnTick(PlayerTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.getEntity() != mc.player || !held(mc)) return;
        LocalPlayer p = mc.player;
        p.setPos(posed);
        p.setDeltaMovement(Vec3.ZERO);
        p.setYRot(posedYaw);
        p.setXRot(posedPitch);
        p.setYHeadRot(posedYaw);
    }

    /** ...and their view turns smoothly with it between ticks: a player's own view is never eased by the game. */
    @SubscribeEvent
    public static void frame(RenderFrameEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        if (!held(mc)) return;
        float t = event.getPartialTick().getGameTimeDeltaPartialTick(true);
        mc.player.setYRot(Mth.rotLerp(t, lastYaw, posedYaw));
        mc.player.setXRot(Mth.lerp(t, lastPitch, posedPitch));
    }

    /** Their mouse can't turn a head that isn't theirs. */
    @SubscribeEvent
    public static void turn(CalculatePlayerTurnEvent event) {
        if (held(Minecraft.getInstance())) event.setMouseSensitivity(-1 / 3D);
    }
}

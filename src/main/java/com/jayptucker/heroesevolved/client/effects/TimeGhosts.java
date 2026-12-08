package com.jayptucker.heroesevolved.client.effects;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.network.TimeGhostPayload;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * Ghosts of a time manipulator, drawn with their own skin, armour and held items ({@link Likeness}) in a violet-gold wash. Echoes are where they
 * were (Fold Space's starting point, the path a Rewind unwinds) and fade on their own, each posed as the body was at
 * that moment ({@link PoseTape}). The marker is where Rewind would take you right now: faint, slowly breathing, only on
 * your own screen, and played back from the tape every frame, so it walks, turns, crouches and swings exactly as you did
 * that many seconds ago, smooth between ticks (Trello #231: it stood stiff and hopped between the server's samples).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class TimeGhosts {
    private static final int MAX = 32;
    private static final int ECHO_TINT = 0xE8D4FF, MARKER_TINT = 0xB7A2FF;
    private record Ghost(int entity, Vec3 position, float yaw, ResourceLocation skin, boolean slim, PartPose[] poses,
                         Likeness.Gear gear, int mode, long born, int life, PoseTape.Frame frame) {}
    /**
     * The marker's playback: how far back it shows (eased toward what the server last asked, so the dial's ghost slides
     * along your path instead of jumping), and where the server last put it with where it was before (drawn between the
     * two when the tape doesn't reach, so even then it glides rather than hops).
     */
    private static final class Playback {
        int entity; double back = -1, wanted; Vec3 server, before; long received;
    }
    private static final Playback MARKER_PLAYBACK = new Playback();
    /** The marker eases this share of the way to a new depth each tick. */
    private static final double EASE = 0.3;
    private static final List<Ghost> GHOSTS = new ArrayList<>();
    private static ClientLevel world;
    private static PlayerModel<AbstractClientPlayer> wide, slim;
    private static MultiBufferSource.BufferSource buffers;

    private TimeGhosts() {}

    private static PlayerModel<AbstractClientPlayer> model(boolean narrow) {
        Minecraft mc = Minecraft.getInstance();
        if (wide == null) wide = new PlayerModel<>(mc.getEntityModels().bakeLayer(ModelLayers.PLAYER), false);
        if (slim == null) slim = new PlayerModel<>(mc.getEntityModels().bakeLayer(ModelLayers.PLAYER_SLIM), true);
        return narrow ? slim : wide;
    }

    private static ModelPart[] parts(PlayerModel<?> m) {
        return new ModelPart[] {m.head, m.hat, m.body, m.leftArm, m.rightArm, m.leftLeg, m.rightLeg,
                m.jacket, m.leftSleeve, m.rightSleeve, m.leftPants, m.rightPants};
    }

    /** For previews and debugging: how many Rewind markers are showing. */
    public static long markers() { return GHOSTS.stream().filter(g -> g.mode == TimeGhostPayload.MARKER).count(); }

    public static void receive(TimeGhostPayload payload) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != world) { GHOSTS.clear(); world = mc.level; wide = null; slim = null; }
        if (world == null || !(world.getEntity(payload.entityId()) instanceof AbstractClientPlayer player)) return;
        boolean narrow = player.getSkin().model() == PlayerSkin.Model.SLIM;
        var m = model(narrow);
        m.young = false; m.riding = false; m.attackTime = 0; m.swimAmount = 0;
        m.leftArmPose = HumanoidModel.ArmPose.EMPTY; m.rightArmPose = HumanoidModel.ArmPose.EMPTY;
        Likeness.hold(m, player);
        // How the body really was at that moment, if this client saw it then and it was there.
        PoseTape.Frame frame = payload.back() > 0 ? PoseTape.ago(payload.entityId(), payload.back(), 1) : null;
        if (frame != null && frame.position().distanceToSqr(payload.position()) > 4) frame = null;
        if (payload.mode() == TimeGhostPayload.MARKER) {
            Playback play = MARKER_PLAYBACK;
            if (play.entity != payload.entityId() || play.back < 0 || play.server == null) {
                play.entity = payload.entityId(); play.back = payload.back(); play.before = payload.position();
            } else {
                play.before = serverSpot(play, 1);
            }
            play.wanted = payload.back(); play.server = payload.position(); play.received = world.getGameTime();
        }
        if (frame != null) {
            PoseTape.pose(m, player, frame);
        } else if (payload.mode() == TimeGhostPayload.MARKER) {
            // Not taped (you just arrived): standing, arms at your sides.
            m.crouching = false;
            m.setupAnim(player, 0, 0, 0, 0, 0);
        } else {
            m.crouching = player.isCrouching();
            m.setupAnim(player, player.walkAnimation.position(), player.walkAnimation.speed(), player.tickCount,
                    Mth.wrapDegrees(player.yHeadRot - player.yBodyRot), player.getXRot());
        }
        var parts = parts(m);
        PartPose[] poses = new PartPose[parts.length];
        for (int i = 0; i < parts.length; i++) poses[i] = parts[i].storePose();
        long now = world.getGameTime(), born = now + payload.delay();
        int life = payload.life();
        if (payload.mode() == TimeGhostPayload.MARKER) {
            // Only ever one marker. A refresh keeps its age and extends its life, so it never flickers.
            Ghost old = GHOSTS.stream().filter(g -> g.mode == TimeGhostPayload.MARKER && g.entity == payload.entityId()).findFirst().orElse(null);
            if (old != null) { GHOSTS.remove(old); born = old.born; life = (int) (now - born) + payload.life(); }
        }
        while (GHOSTS.size() >= MAX) GHOSTS.removeFirst();
        GHOSTS.add(new Ghost(payload.entityId(), payload.position(), payload.yaw(), player.getSkin().texture(), narrow, poses,
                Likeness.gear(player), payload.mode(), born, life, payload.mode() == TimeGhostPayload.MARKER ? null : frame));
    }

    /** Where the server's marker is drawn without a tape: gliding from where it was to where it was last put. */
    private static Vec3 serverSpot(Playback play, float partial) {
        if (play.server == null) return Vec3.ZERO;
        if (play.before == null || world == null) return play.server;
        float f = Mth.clamp((world.getGameTime() - play.received + partial) / 5F, 0, 1);
        return play.before.lerp(play.server, f);
    }

    /** The marker's moment this frame, played back from the tape; null when the tape doesn't reach it. */
    private static PoseTape.Frame playback(Ghost g, float partial) {
        Playback play = MARKER_PLAYBACK;
        if (play.entity != g.entity || play.back < 0) return null;
        PoseTape.Frame frame = PoseTape.ago(g.entity, play.back, partial);
        // Never show a moment far from where the server says you would land.
        return frame != null && play.server != null && frame.position().distanceToSqr(play.server) <= 9 ? frame : null;
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != world) { GHOSTS.clear(); world = mc.level; wide = null; slim = null; }
        if (world == null) return;
        long now = world.getGameTime();
        GHOSTS.removeIf(g -> now - g.born >= g.life);
        if (GHOSTS.stream().noneMatch(g -> g.mode == TimeGhostPayload.MARKER)) MARKER_PLAYBACK.back = -1;
        else if (MARKER_PLAYBACK.back >= 0) {
            // Ease toward the depth asked for: a steady tap's depth stays put, the dial's slides.
            double gap = MARKER_PLAYBACK.wanted - MARKER_PLAYBACK.back;
            MARKER_PLAYBACK.back = Math.abs(gap) < 0.5 ? MARKER_PLAYBACK.wanted : MARKER_PLAYBACK.back + gap * EASE;
        }
        if (now % 5 != 0) return;
        for (Ghost g : GHOSTS) {
            if (g.mode != TimeGhostPayload.MARKER || mc.player == null) continue;
            PoseTape.Frame frame = playback(g, 0);
            Vec3 spot = frame != null ? frame.position() : serverSpot(MARKER_PLAYBACK, 0);
            if (spot.distanceToSqr(mc.player.position()) < 1.5) continue;
            Vec3 floor = spot.add(0, 0.05, 0);
            java.util.List<Vec3> ring = new java.util.ArrayList<>();
            for (int i = 0; i <= 24; i++) {
                double angle = i * Math.PI * 2 / 24;
                ring.add(floor.add(Math.cos(angle) * 0.7, 0, Math.sin(angle) * 0.7));
            }
            LightningRenderer.stroke(ring, 0.12F, 0.12F, TimeEffects.DEEP, 0.35F, 6, 0);
            LightningRenderer.stroke(ring, 0.03F, 0.03F, TimeEffects.VIOLET, 0.8F, 6, 0);
            world.addParticle(net.minecraft.core.particles.ParticleTypes.REVERSE_PORTAL, floor.x + (world.random.nextDouble() - 0.5) * 0.8,
                    floor.y + 0.1, floor.z + (world.random.nextDouble() - 0.5) * 0.8, 0, 0.04, 0);
        }
    }

    private static float alpha(Ghost g, float age) {
        if (age < 0) return 0;
        if (g.mode == TimeGhostPayload.MARKER) {
            float fadeIn = Math.min(1, age / 6F), fadeOut = Math.min(1, (g.life - age) / 4F);
            return (0.3F + 0.08F * Mth.sin(age * 0.18F)) * fadeIn * Math.max(0, fadeOut);
        }
        float t = age / g.life;
        return 0.55F * Math.min(1, age / 2F) * (1 - t) * (1 - t);
    }

    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || world == null || world != mc.level || GHOSTS.isEmpty()) return;
        if (buffers == null) buffers = MultiBufferSource.immediate(new ByteBufferBuilder(256 * 1024));
        Vec3 camera = event.getCamera().getPosition();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        for (Ghost g : GHOSTS) {
            float age = world.getGameTime() - g.born + partial;
            float alpha = alpha(g, age);
            var m = model(g.slim);
            var parts = parts(m);
            for (int i = 0; i < parts.length; i++) { parts[i].loadPose(g.poses[i]); parts[i].visible = true; }
            // An echo keeps the moment it was posed at; the marker plays back a new one every frame.
            PoseTape.Frame frame = g.frame;
            Vec3 position = g.position;
            if (g.mode == TimeGhostPayload.MARKER) {
                frame = playback(g, partial);
                position = frame != null ? frame.position() : serverSpot(MARKER_PLAYBACK, partial);
                if (frame != null && world.getEntity(g.entity) instanceof AbstractClientPlayer player) {
                    m.leftArmPose = HumanoidModel.ArmPose.EMPTY; m.rightArmPose = HumanoidModel.ArmPose.EMPTY;
                    Likeness.hold(m, player);
                    PoseTape.pose(m, player, frame);
                }
            } else if (frame != null) {
                position = frame.position();
            }
            if (alpha <= 0.01F || position.distanceToSqr(camera) > 96 * 96) continue;
            // Don't put a ghost across your own eyes.
            if (position.add(0, 1.5, 0).distanceToSqr(camera) < 0.8) continue;
            if (g.mode == TimeGhostPayload.MARKER && mc.player != null && position.distanceToSqr(mc.player.position()) < 1.5) continue;
            PoseStack pose = new PoseStack();
            pose.translate(position.x - camera.x, position.y - camera.y, position.z - camera.z);
            if (frame != null) PoseTape.orient(pose, frame);
            else pose.mulPose(Axis.YP.rotationDegrees(180 - g.yaw));
            pose.scale(-0.9375F, -0.9375F, 0.9375F);
            pose.translate(0, -1.501, 0);
            int tint = g.mode == TimeGhostPayload.MARKER ? MARKER_TINT : ECHO_TINT;
            Likeness.draw(m, g.slim, g.gear, pose, buffers, 0xF000F0, Math.clamp(alpha, 0, 1), tint); // gear first: it hides the skin it covers
            m.renderToBuffer(pose, buffers.getBuffer(RenderType.entityTranslucent(g.skin)), 0xF000F0, OverlayTexture.NO_OVERLAY,
                    ((int) (Math.clamp(alpha, 0, 1) * 255) << 24) | tint);
        }
        buffers.endBatch();
    }
}

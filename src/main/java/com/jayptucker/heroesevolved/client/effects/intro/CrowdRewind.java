package com.jayptucker.heroesevolved.client.effects.intro;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.effects.Careful;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.story.actor.CivilianEntity;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.client.event.RenderNameTagEvent;
import net.neoforged.neoforge.common.util.TriState;
import org.joml.Matrix4f;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import com.jayptucker.heroesevolved.client.effects.EffectShaders;

/**
 * Everything at Ted's side, run back. Every person there ({@code CivilianEntity}), Peter, Sylar and Ted, and every player
 * is followed from the moment the visitors arrive. When time stops they hold where they are, mid-stride, and while it
 * runs back they run back too, all the way to the arrival, along the very paths they took, with violet trails behind them
 * the way Rewrite the Moment draws a path through time. The players' ghosts are themselves (their skin and their gear),
 * walking backwards through everything they did since arriving, drawn only once they have left where the player stands.
 * The real people and actors are hidden meanwhile and stand-ins drawn in their place, on this client only; at the
 * beginning the server has put the real ones back where it all started.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
final class CrowdRewind {
    /** Samples a tick holds: x, y, z, body yaw, head yaw, pitch. */
    private static final int S = 6;
    /** The longest act followed, in ticks (the scene's own cap is fifteen minutes). */
    private static final int MOST = 20 * 60 * 16;
    /** A player's ghost is drawn only this far from where the player stands (they'd be inside each other). */
    private static final double GHOST_CLEAR = 0.8;

    private enum Kind { CIVILIAN, ACTOR, PLAYER }

    /** One body's path: a sample per tick since the visitors arrived. */
    private static final class Track {
        final Kind kind;
        float[] samples = new float[256 * S];
        byte[] poses;
        int first = -1, last = -1;
        int look = -1;
        float scale = 1;
        StoryActorEntity.Role role;
        GameProfile profile;
        LivingEntity puppet;
        float lastX, lastZ;

        Track(Kind kind) {
            this.kind = kind;
            if (kind == Kind.ACTOR) poses = new byte[256];
        }

        void record(int tick, LivingEntity e) {
            if (tick < 0 || tick >= MOST) return;
            if (first < 0) first = tick;
            if ((tick + 1) * S > samples.length) {
                samples = Arrays.copyOf(samples, Math.min(MOST * S, Math.max(samples.length * 2, (tick + 1) * S)));
                if (poses != null) poses = Arrays.copyOf(poses, samples.length / S);
            }
            // Fill any gap (out of sight for a moment) with where they were last seen.
            for (int t = Math.max(first, last + 1); t < tick; t++) {
                System.arraycopy(samples, last * S, samples, t * S, S);
                if (poses != null) poses[t] = poses[last];
            }
            int i = tick * S;
            samples[i] = (float) e.getX(); samples[i + 1] = (float) e.getY(); samples[i + 2] = (float) e.getZ();
            samples[i + 3] = e.yBodyRot; samples[i + 4] = e.yHeadRot; samples[i + 5] = e.getXRot();
            if (poses != null && e instanceof StoryActorEntity a) {
                poses[tick] = (byte) a.pose().ordinal();
                role = a.role();
            }
            if (e instanceof CivilianEntity v) look = v.look();
            if (e instanceof AbstractClientPlayer p) profile = p.getGameProfile();
            scale = e.getScale();
            last = tick;
        }

        /** Whether they were here at {@code clock} (a few ticks' grace at the arrival, for those who came a moment late). */
        boolean present(float clock) { return first >= 0 && clock >= Math.max(0, first - 3) && clock <= last + 0.5F; }

        /** Where they were at {@code clock} (in ticks since arrival), between samples. */
        float[] at(float clock) {
            float c = Mth.clamp(clock, first, last);
            int a = (int) Math.floor(c), b = Math.min(last, a + 1);
            float k = c - a;
            float[] out = new float[S];
            for (int j = 0; j < S; j++) {
                float va = samples[a * S + j], vb = samples[b * S + j];
                out[j] = j >= 3 ? va + Mth.wrapDegrees(vb - va) * k : Mth.lerp(k, va, vb);
            }
            return out;
        }

        StoryActorEntity.Pose pose(float clock) {
            int t = Math.round(Mth.clamp(clock, first, last));
            StoryActorEntity.Pose[] all = StoryActorEntity.Pose.values();
            return all[Math.clamp(poses[t], 0, all.length - 1)];
        }
    }

    /** A player's ghost: their profile (so their skin and cape) and their gear, never added to the world. */
    private static final class Ghost extends RemotePlayer {
        Ghost(ClientLevel level, GameProfile profile) { super(level, profile); }

        void dress(Player owner) {
            entityData.set(DATA_PLAYER_MODE_CUSTOMISATION, owner.getEntityData().get(DATA_PLAYER_MODE_CUSTOMISATION));
            for (EquipmentSlot slot : EquipmentSlot.values()) setItemSlot(slot, owner.getItemBySlot(slot).copy());
        }
    }

    private static final Map<Integer, Track> TRACKS = new HashMap<>();
    /** True while the stand-ins are being drawn, so hiding the real ones doesn't hide them too. */
    private static boolean drawing;

    private CrowdRewind() {}

    static void reset() { TRACKS.clear(); }

    private static boolean running() { return IntroScene.active && IntroScene.vision && IntroScene.arrival >= 0 && !IntroScene.beginning; }

    /** Each client tick before time stops: where everyone is. */
    static void record(Minecraft mc) {
        if (!running() || IntroScene.stopped() || mc.level == null) return;
        int tick = (int) (mc.level.getGameTime() - IntroScene.arrival);
        for (Entity e : mc.level.entitiesForRendering()) {
            Kind kind = e instanceof CivilianEntity ? Kind.CIVILIAN : e instanceof StoryActorEntity ? Kind.ACTOR
                    : e instanceof AbstractClientPlayer p && !p.isSpectator() ? Kind.PLAYER : null;
            if (kind != null && e instanceof LivingEntity living && living.isAlive())
                TRACKS.computeIfAbsent(e.getId(), id -> new Track(kind)).record(tick, living);
        }
    }

    /** Everyone's clock, in ticks since arrival: held while time is stopped, then run back to the arrival. */
    static float clock(float partial) { return IntroScene.visionClock(partial); }

    /** Hides the real people and actors once time has stopped: their stand-ins are drawn instead. */
    @SubscribeEvent public static void hide(RenderLivingEvent.Pre<?, ?> event) {
        if (drawing || !running() || !IntroScene.stopped()) return;
        LivingEntity e = event.getEntity();
        if ((e instanceof CivilianEntity || e instanceof StoryActorEntity) && TRACKS.containsKey(e.getId())) event.setCanceled(true);
    }

    /** No name over anyone's ghost. */
    @SubscribeEvent public static void nameTag(RenderNameTagEvent event) {
        if (event.getEntity() instanceof Ghost) event.setCanRender(TriState.FALSE);
    }

    /** Each client tick while stopped: the stand-ins' legs move as fast as they are carried, and their poses play. */
    static void tick(Minecraft mc) {
        if (!running() || !IntroScene.stopped() || mc.level == null) return;
        float clock = clock(0);
        boolean moving = IntroScene.rewinding(0);
        for (Track track : TRACKS.values()) {
            if (track.puppet == null || !track.present(clock)) continue;
            float[] p = track.at(clock);
            float moved = Mth.sqrt((p[0] - track.lastX) * (p[0] - track.lastX) + (p[2] - track.lastZ) * (p[2] - track.lastZ));
            track.lastX = p[0]; track.lastZ = p[2];
            track.puppet.walkAnimation.update(moving ? Math.min(1, moved * 3) : 0, 0.4F);
            if (moving) track.puppet.tickCount++;
        }
    }

    /** Makes the stand-in a track is drawn with, the first time it is needed. */
    private static LivingEntity puppet(Minecraft mc, Track track) {
        if (track.puppet != null) return track.puppet;
        switch (track.kind) {
            case CIVILIAN -> {
                CivilianEntity v = new CivilianEntity(ModEntities.CIVILIAN.get(), mc.level);
                if (track.look >= 0) v.look(track.look);
                v.child(track.scale < 0.9F);
                track.puppet = v;
            }
            case ACTOR -> {
                StoryActorEntity a = new StoryActorEntity(ModEntities.STORY_ACTOR.get(), mc.level);
                if (track.role != null) a.role(track.role);
                track.puppet = a;
            }
            case PLAYER -> {
                if (track.profile == null) return null;
                Ghost g = new Ghost(mc.level, track.profile);
                for (Player live : mc.level.players())
                    if (live.getUUID().equals(track.profile.getId())) { g.dress(live); break; }
                track.puppet = g;
            }
        }
        return track.puppet;
    }

    /** Whether a player's ghost shows: only while running back, and once it has left where that player stands. */
    private static boolean ghostShows(Minecraft mc, Track track, float[] p, float partial) {
        if (!IntroScene.rewinding(partial) || track.profile == null) return false;
        for (Player live : mc.level.players())
            if (live.getUUID().equals(track.profile.getId()))
                return live.position().distanceToSqr(p[0], p[1], p[2]) > GHOST_CLEAR * GHOST_CLEAR;
        return true;
    }

    /** The stand-ins, where everyone's clock says they were. */
    static void render(Vec3 camera, float partial, PoseStack pose, MultiBufferSource.BufferSource buffers) {
        Minecraft mc = Minecraft.getInstance();
        if (!running() || !IntroScene.stopped() || mc.level == null || TRACKS.isEmpty()) return;
        float clock = clock(partial);
        var dispatcher = mc.getEntityRenderDispatcher();
        drawing = true;
        try {
            for (Track track : TRACKS.values()) {
                if (!track.present(clock)) continue;
                float[] p = track.at(clock);
                double dx = p[0] - camera.x, dy = p[1] - camera.y, dz = p[2] - camera.z;
                if (dx * dx + dy * dy + dz * dz > 128 * 128) continue;
                if (track.kind == Kind.PLAYER && !ghostShows(mc, track, p, partial)) continue;
                boolean fresh = track.puppet == null;
                LivingEntity v = puppet(mc, track);
                if (v == null) continue;
                if (fresh) { track.lastX = p[0]; track.lastZ = p[2]; }
                if (v instanceof StoryActorEntity a) {
                    StoryActorEntity.Pose was = a.pose(), now = track.pose(clock);
                    if (was != now) a.pose(now);
                }
                v.setPos(p[0], p[1], p[2]);
                v.xo = p[0]; v.yo = p[1]; v.zo = p[2];
                v.setYRot(p[3]); v.yRotO = p[3];
                v.yBodyRot = v.yBodyRotO = p[3];
                v.yHeadRot = v.yHeadRotO = p[4];
                v.setXRot(p[5]); v.xRotO = p[5];
                pose.pushPose();
                pose.translate(dx, dy, dz);
                Careful.draw(v, pose, buffers, to -> dispatcher.render(v, 0, 0, 0, p[3], partial, pose, to, dispatcher.getPackedLightCoords(v, partial)));
                pose.popPose();
            }
        } finally { drawing = false; }
        buffers.endBatch();
    }

    private static final float[] DEEP = {0.36F, 0.25F, 0.82F}, VIOLET = {0.6F, 0.49F, 1}, PALE = {0.96F, 0.92F, 1};

    /** While they run back: a violet trail behind each, along where they just were in reverse. */
    static void trails(Vec3 camera, float partial) {
        Minecraft mc = Minecraft.getInstance();
        if (!running() || !IntroScene.rewinding(partial) || mc.level == null || TRACKS.isEmpty()) return;
        float clock = clock(partial);
        float since = IntroScene.since(IntroScene.freeze, partial) - com.jayptucker.heroesevolved.time.intro.IntroBlast.FREEZE_TICKS;
        // How much of everyone's time a trail covers: about a third of a second of the rewind, however fast it runs.
        float speed = Math.max(1, (IntroScene.freeze - IntroScene.arrival) / (float) Math.max(1, IntroScene.rewind));
        float span = Mth.clamp(speed * 7 * Mth.clamp(since / 8, 0.3F, 1), 6, 140);
        float fade = Mth.clamp(since / 4, 0, 1) * Mth.clamp((IntroScene.rewind - since) / 6, 0, 1);
        if (fade <= 0.01F) return;
        Matrix4f m = new Matrix4f();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        RenderSystem.disableCull();
        RenderSystem.setShader(EffectShaders::positionColor);
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        try {
            BufferBuilder out = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
            for (Track track : TRACKS.values()) {
                if (!track.present(clock)) continue;
                float[] head = track.at(clock);
                if ((head[0] - camera.x) * (head[0] - camera.x) + (head[2] - camera.z) * (head[2] - camera.z) > 96 * 96) continue;
                if (track.kind == Kind.PLAYER && !ghostShows(mc, track, head, partial)) continue;
                int n = 10;
                float[][] pts = new float[n + 1][];
                for (int i = 0; i <= n; i++) {
                    float[] q = track.at(Math.min(track.last, clock + span * i / n));
                    pts[i] = new float[] {(float) (q[0] - camera.x), (float) (q[1] + 1.0 - camera.y), (float) (q[2] - camera.z)};
                }
                ribbon(out, m, pts, 0.32F, DEEP, 0.35F * fade);
                ribbon(out, m, pts, 0.12F, VIOLET, 0.8F * fade);
                ribbon(out, m, pts, 0.04F, PALE, 0.9F * fade);
            }
            MeshData mesh = out.build();
            if (mesh != null) BufferUploader.drawWithShader(mesh);
        } finally {
            RenderSystem.defaultBlendFunc();
            RenderSystem.depthMask(true);
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
        }
    }

    /** A soft band through camera-relative points, facing the camera, bright at the first point and gone by the last. */
    private static void ribbon(BufferBuilder out, Matrix4f m, float[][] p, float width, float[] c, float alpha) {
        int n = p.length;
        float[][] side = new float[n][];
        for (int i = 0; i < n; i++) {
            int a = Math.max(0, i - 1), b = Math.min(n - 1, i + 1);
            float tx = p[b][0] - p[a][0], ty = p[b][1] - p[a][1], tz = p[b][2] - p[a][2];
            float sx = ty * p[i][2] - tz * p[i][1], sy = tz * p[i][0] - tx * p[i][2], sz = tx * p[i][1] - ty * p[i][0];
            float l = Mth.sqrt(sx * sx + sy * sy + sz * sz);
            side[i] = l < 1e-5F ? new float[] {width, 0, 0} : new float[] {sx / l * width, sy / l * width, sz / l * width};
        }
        for (int i = 0; i + 1 < n; i++) {
            float a0 = alpha * (1 - i / (float) (n - 1)), a1 = alpha * (1 - (i + 1) / (float) (n - 1));
            if (a0 <= 0.003F) continue;
            for (int s = -1; s <= 1; s += 2) {
                float[] e0 = {p[i][0] + side[i][0] * s, p[i][1] + side[i][1] * s, p[i][2] + side[i][2] * s};
                float[] e1 = {p[i + 1][0] + side[i + 1][0] * s, p[i + 1][1] + side[i + 1][1] * s, p[i + 1][2] + side[i + 1][2] * s};
                vertex(out, m, p[i], c, a0); vertex(out, m, e0, c, 0); vertex(out, m, e1, c, 0);
                vertex(out, m, p[i], c, a0); vertex(out, m, e1, c, 0); vertex(out, m, p[i + 1], c, a1);
            }
        }
    }

    private static void vertex(BufferBuilder out, Matrix4f m, float[] p, float[] c, float a) {
        out.addVertex(m, p[0], p[1], p[2]).setColor(c[0], c[1], c[2], a);
    }
}

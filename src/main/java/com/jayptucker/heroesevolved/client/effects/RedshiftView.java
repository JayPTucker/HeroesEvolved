package com.jayptucker.heroesevolved.client.effects;

import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.relic.RelicGeometry;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient;
import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.ClientReserves;
import com.jayptucker.heroesevolved.client.ClientTimeFlow;
import com.jayptucker.heroesevolved.client.effects.setpiece.RedshiftGlow;
import com.jayptucker.heroesevolved.client.reborn.DoorFilm;
import com.jayptucker.heroesevolved.config.ClientVisualSettings;
import com.jayptucker.heroesevolved.network.TimeFlowPayload;
import com.jayptucker.heroesevolved.reborn.TowerGeometry;
import com.jayptucker.heroesevolved.redshift.RedshiftGeometry;
import com.jayptucker.heroesevolved.redshift.RedshiftService;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * What light does to the whole view for a Redshift, as one pass over the finished frame before the hand is drawn (so their
 * hands keep their own colours): the world crowding toward where the runner is going, teal in the middle and ember red at
 * the edges (theirs alone, as strong as <i>Speed view</i> says), and the red of held light over the ground it holds, which
 * everyone sees. The runner, whoever keeps time with them and anything pressed teal keep their own colours in it.
 *
 * <p>It reads the frame's colour and depth and writes a frame of its own, which is copied back: nothing is read and written
 * at once, and with nothing to show it does nothing at all. The sums are {@code shaders/core/redshift_view} (the approved
 * sketch's, {@code tools/effect-sketches/kit.js}).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class RedshiftView {
    private static final int PLACES = 16, BODIES = 8;
    /** How fast it looks (as a part of light's), how strong the colour, and how much wider the view: off, half and full. */
    private static final float[][] VIEW = {{0, .12F, .02F}, {.36F, .34F, .06F}, {.62F, .7F, .12F}};
    private static final float[] EMBER = {.95F, .18F, .1F}, TEAL = {.1F, 1.15F, 1.02F};

    /** One runner's held light, as this client has watched it come and go. */
    private static final class Place { double from = -1, leaving = -1, far, wide = RedshiftGeometry.SLOW; long seen; }
    private static final Map<Integer, Place> HELD = new HashMap<>();

    private static ShaderInstance shader;
    private static TextureTarget out;
    private static boolean broken;
    /** Frames it has been drawn on since the game started (previews check it really ran). */
    private static int frames;

    private RedshiftView() {}

    @SubscribeEvent
    public static void shaders(RegisterShadersEvent event) {
        try {
            event.registerShader(new ShaderInstance(event.getResourceProvider(), ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "redshift_view"),
                    DefaultVertexFormat.POSITION_TEX), s -> { shader = s; broken = false; });
        } catch (IOException | RuntimeException failed) {
            broken = true;
            HeroesEvolved.LOGGER.warn("Redshift's view is off: its shader did not load", failed);
        }
    }

    public static int frames() { return frames; }
    /** Whether it can be drawn at all on this machine: a film that needs the red paints its own over the screen if not. */
    public static boolean draws() { return shader != null && !broken; }

    /** One of {@link #VIEW}'s three numbers at the player's own setting. */
    private static float view(int which) {
        float v = Mth.clamp(ClientVisualSettings.SPEED_VIEW.get().floatValue(), 0, 1) * 2;
        return v < 1 ? Mth.lerp(v, VIEW[0][which], VIEW[1][which]) : Mth.lerp(v - 1, VIEW[1][which], VIEW[2][which]);
    }
    /** How wide a runner's view may open, times their own field of view. */
    public static float widest(LocalPlayer player) { return 1 + view(2) * Math.max(.3F, RedshiftGlow.fast(player.getId(), 1)); }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL || shader == null || broken) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Vec3 eye = event.getCamera().getPosition();
        Matrix4f there = new Matrix4f(event.getProjectionMatrix()).mul(event.getModelViewMatrix());

        // Speed: whoever's own eyes these are.
        float fast = event.getCamera().getEntity() == mc.player ? RedshiftGlow.fast(mc.player.getId(), partial) : 0;
        Vec3 way = RedshiftGlow.way(mc.player.getId(), partial);
        Vector4f warp = new Vector4f(.5F, .5F, 1, 0);
        if (fast > .02F && way != null) warp = warp(there, way, view(0) * fast, view(1) * fast);
        // Held light: everyone's, wherever they look from.
        List<Vector4f> places = new ArrayList<>(), own = new ArrayList<>();
        float[] rim = {0, 0, 0, 0};
        places(mc.level, eye, partial, places, own, rim);
        if (warp.w < .004F && Math.abs(warp.z - 1) < .004F && places.isEmpty()) return;
        // In red light the teal ahead would only fight it.
        if (!places.isEmpty() && inside(places)) warp.w *= .35F;
        draw(there, warp, way == null ? new Vec3(0, 0, 1) : way, places, own, rim);
    }

    /**
     * Run through somebody and there is a frame or two in which the runner's own eye is inside them, and all it shows is the
     * back of their coat, filling the view. They are left out for as long as it is.
     */
    @SubscribeEvent
    public static void through(net.neoforged.neoforge.client.event.RenderLivingEvent.Pre<?, ?> event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || event.getEntity() == mc.player || mc.gameRenderer.getMainCamera().getEntity() != mc.player) return;
        float partial = event.getPartialTick();
        if (RedshiftGlow.fast(mc.player.getId(), partial) < .3F) return;
        Entity them = event.getEntity();
        Vec3 off = mc.gameRenderer.getMainCamera().getPosition().subtract(them.getPosition(partial));
        if (off.horizontalDistance() < them.getBbWidth() * .5 + .4 && off.y > -.3 && off.y < them.getBbHeight() + .4) event.setCanceled(true);
    }

    /** Where on the screen they are going, how much smaller things look there, and how strong the colour is. */
    private static Vector4f warp(Matrix4f there, Vec3 way, float beta, float shift) {
        Vector4f at = there.transform(new Vector4f((float) way.x, (float) way.y, (float) way.z, 0));
        // Looking back at where they came from it is the other way about: that end spreads, instead of crowding.
        boolean back = at.w < 0;
        float w = Math.max(1e-3F, Math.abs(at.w)), x = at.x / at.w, y = at.y / at.w;
        // Side on, neither end is anywhere near the picture and nothing bends.
        float facing = smooth(.15F, .85F, w), near = facing * (1 - smooth(1.1F, 2.6F, (float) Math.hypot(x, y)));
        float squeeze = (float) Math.sqrt((1 + beta * near) / (1 - beta * near));
        return new Vector4f(Mth.clamp(x * .5F + .5F, .06F, .94F), Mth.clamp(y * .5F + .5F, .06F, .94F), back ? 1 / squeeze : squeeze, shift);
    }

    private static void places(ClientLevel level, Vec3 eye, float partial, List<Vector4f> places, List<Vector4f> own, float[] rim) {
        if (film(eye, partial, places, own, rim)) return;
        TunnelRed.places(level, eye, partial, places, own);
        List<TimeFlowPayload.Field> light = ClientTimeFlow.light();
        if (light.isEmpty()) { HELD.clear(); return; }
        double now = level.getGameTime() + (double) partial;
        for (TimeFlowPayload.Field f : light) {
            Place place = HELD.computeIfAbsent(f.owner(), id -> new Place());
            if (place.from < 0) place.from = now;
            place.seen = level.getGameTime();
            ClientReserves.Held held = ClientReserves.get(f.owner(), "redshift");
            boolean leaving = held != null && held.flag(RedshiftService.LETTING_GO);
            place.wide = f.radius();
            // Somebody with the Red Signal Lamp (relic/OnRed): theirs goes by its own clock.
            var lamp = SetPieceClient.boundTo(Piece.RELIC_LAMP, f.owner());
            if (lamp != null && f.radius() < RedshiftGeometry.SLOW) leaving = lamp.age(partial) >= RelicGeometry.RED_TICKS - RelicGeometry.RED_CLOSES;
            if (!leaving) place.leaving = -1; else if (place.leaving < 0) place.leaving = now;
            Entity owner = level.getEntity(f.owner());
            double off = owner == null ? 0 : owner.getPosition(partial).subtract(f.center()).horizontalDistance();
            place.far = place.leaving < 0 ? Math.max(off, place.far * .98) : place.far;
            places.add(circle(f.center(), eye, reach(place, now, off)));
        }
        HELD.values().removeIf(p -> p.seen < level.getGameTime() - 2);
        for (Map.Entry<Integer, Place> e : HELD.entrySet()) {
            Place place = e.getValue();
            if (!(level.getEntity(e.getKey()) instanceof Entity owner)) continue;
            // It goes where they go, between one of the server's circles and the next.
            places.add(circle(owner.getPosition(partial), eye, reach(place, now, 0)));
            own.add(body(owner, eye, partial));
            boolean leaving = place.leaving >= 0;
            float[] col = leaving ? TEAL : EMBER;
            System.arraycopy(col, 0, rim, 0, 3);
            rim[3] = leaving ? 1.5F : .22F + .9F * (1 - smooth(0, RedshiftGeometry.SLOW_IN + 6, (float) (now - place.from)));
        }
        ClientTimeFlow.guests().forEach((guest, host) -> { if (HELD.containsKey(host) && level.getEntity(guest) instanceof Entity friend) own.add(body(friend, eye, partial)); });
        places.sort(Comparator.comparingDouble(c -> Math.hypot(c.x, c.y) - c.z));
        own.sort(Comparator.comparingDouble(b -> b.x * b.x + b.z * b.z));
    }
    /**
     * The runner's light at the iron door, on the film's own clock ({@code client/reborn/DoorFilm}): out from their feet as anybody's
     * goes, and on over everything there is to see from up there; and in again to them as the reactor's light takes it off them.
     */
    private static boolean film(Vec3 eye, float partial, List<Vector4f> places, List<Vector4f> own, float[] rim) {
        float t = DoorFilm.red(partial);
        Entity runner = t < 0 ? null : DoorFilm.person(TowerGeometry.RUNS_IN);
        if (runner == null) return false;
        float in = RedshiftGeometry.SLOW_IN, out = TowerGeometry.DIMS - TowerGeometry.SLOW, on = smooth(in - 2, in + 12, t);
        double all = (RedshiftGeometry.SLOW + .8) * smooth(0, in, t) + 420 * on * on * on;
        if (t > out) all = 46 * (1 - smooth(0, TowerGeometry.SHUT - TowerGeometry.DIMS - 1, t - out));
        places.add(circle(runner.getPosition(partial), eye, (float) all));
        own.add(body(runner, eye, partial));
        System.arraycopy(t > out ? TEAL : EMBER, 0, rim, 0, 3);
        rim[3] = t > out ? 1.5F : .22F + .9F * (1 - smooth(0, in + 6, t));
        return true;
    }
    /** How far it reaches round a point {@code off} blocks from its runner: out from the road as it opens, and in again to them from its far end. */
    private static float reach(Place place, double now, double off) {
        double all = place.wide + .8, in = smooth(0, RedshiftGeometry.SLOW_IN, (float) (now - place.from));
        if (place.leaving < 0) return (float) (all * in);
        double shut = Math.pow(Mth.clamp((now - place.leaving) / RedshiftGeometry.SLOW_OUT, 0, 1), 1.15);
        return (float) Math.clamp((place.far + all) * (1 - shut) - off, 0, all * in);
    }
    private static Vector4f circle(Vec3 at, Vec3 eye, float r) { return new Vector4f((float) (at.x - eye.x), (float) (at.z - eye.z), Math.max(r, .06F), 0); }
    private static Vector4f body(Entity e, Vec3 eye, float partial) {
        Vec3 at = e.getPosition(partial).subtract(eye);
        return new Vector4f((float) at.x, (float) at.y, (float) at.z, e.getBbHeight() + .35F);
    }
    private static boolean inside(List<Vector4f> places) {
        for (Vector4f c : places) if (Math.hypot(c.x, c.y) < c.z - 1) return true;
        return false;
    }
    private static float smooth(float a, float b, float x) { float k = Mth.clamp((x - a) / (b - a), 0, 1); return k * k * (3 - 2 * k); }

    private static Matrix4f four(List<Vector4f> of, int from) {
        Matrix4f m = new Matrix4f().zero();
        for (int i = 0; i < 4 && from + i < of.size(); i++) m.setColumn(i, of.get(from + i));
        return m;
    }

    private static void draw(Matrix4f there, Vector4f warp, Vec3 way, List<Vector4f> places, List<Vector4f> own, float[] rim) {
        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        int bound = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        try {
            if (out == null) out = new TextureTarget(main.width, main.height, false, Minecraft.ON_OSX);
            else if (out.width != main.width || out.height != main.height) out.resize(main.width, main.height, Minecraft.ON_OSX);
            main.setFilterMode(GL11.GL_LINEAR);
            out.bindWrite(true);
            RenderSystem.disableBlend(); RenderSystem.disableDepthTest(); RenderSystem.disableCull(); RenderSystem.depthMask(false);
            RenderSystem.colorMask(true, true, true, true);
            RenderSystem.setShader(() -> shader);
            RenderSystem.setShaderTexture(0, main.getColorTextureId());
            RenderSystem.setShaderTexture(1, main.getDepthTextureId());
            shader.safeGetUniform("Unproject").set(new Matrix4f(there).invert());
            shader.safeGetUniform("Warp").set(warp.x, warp.y, warp.z, warp.w);
            shader.safeGetUniform("Way").set((float) way.x, (float) way.y, (float) way.z);
            shader.safeGetUniform("SlowBy").set(places.isEmpty() ? 0F : .94F);
            shader.safeGetUniform("Rim").set(rim[0], rim[1], rim[2], rim[3]);
            for (int i = 0; i < PLACES / 4; i++) shader.safeGetUniform("Slow" + i).set(four(places, i * 4));
            for (int i = 0; i < BODIES / 4; i++) shader.safeGetUniform("Own" + i).set(four(own, i * 4));
            BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
            b.addVertex(-1, -1, 0).setUv(0, 0);
            b.addVertex(1, -1, 0).setUv(1, 0);
            b.addVertex(1, 1, 0).setUv(1, 1);
            b.addVertex(-1, 1, 0).setUv(0, 1);
            BufferUploader.drawWithShader(b.buildOrThrow());
            GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, out.frameBufferId);
            GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, main.frameBufferId);
            GlStateManager._glBlitFrameBuffer(0, 0, out.width, out.height, 0, 0, main.width, main.height, GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST);
            frames++;
        } catch (RuntimeException failure) {
            broken = true;
            HeroesEvolved.LOGGER.warn("Redshift's view failed to draw and is now off", failure);
        } finally {
            main.setFilterMode(GL11.GL_NEAREST);
            GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, bound);
            RenderSystem.viewport(0, 0, main.width, main.height);
            RenderSystem.depthMask(true); RenderSystem.enableDepthTest(); RenderSystem.enableCull(); RenderSystem.defaultBlendFunc();
            RenderSystem.setShaderTexture(1, 0);
            RenderSystem.setShader(net.minecraft.client.renderer.GameRenderer::getPositionTexShader);
        }
    }
}

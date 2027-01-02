package com.jayptucker.heroesevolved.client.newworld;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.DazeView;
import com.jayptucker.heroesevolved.client.VisualComfort;
import com.jayptucker.heroesevolved.client.hole.HeldClient;
import com.jayptucker.heroesevolved.newworld.Beginning;
import com.jayptucker.heroesevolved.newworld.LoadingGeometry;
import com.jayptucker.heroesevolved.newworld.NewWorldGeometry;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/**
 * The new world's loading screen: you come to on your back in the sky, falling, your arms flung up in front of you and the
 * wind in your ears, and can't see straight, for as long as your own game takes to load the land ({@link LoadingGeometry}).
 * Then you blink, and see clearly, and {@link LandfallClient} goes on from there: the same sky, the same arms, the same
 * swaying and the same air going by ({@code client/effects/setpiece/LandfallArt}), so nothing jumps. {@link LoadingWord} stands in the corner meanwhile.
 * <p>
 * The sky is the world's own, drawn by the game (a shader pack's too, and the sun the powers struck): it needs no land. The
 * land is made ready behind your back: while you look up, the game picks what to build as if you looked down
 * ({@code mixin/LandBehindMixin}, {@link #down}), and your eyes don't clear until it is there and drawn, or
 * {@link LoadingGeometry#MOST} has gone by.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class LoadingFall {
    /** How far the game looks for land to build, straight down, in degrees from edge to edge: all that they roll over to see. */
    private static final float WIDE = 110;
    /** What shut eyes see with the sun on them. */
    static final int LIDS = 0x2A0B06;
    /** Ticks since it began, or -1; since the land was there, or -1; how white and how lettered the screen was as it began. */
    private static int age = -1, leaving = -1;
    /** Whether there is no land to wait for yet (the server is still choosing it: {@code newworld/Beginning}); and how old it was when there was. */
    private static boolean nowhere;
    private static int from;
    private static float light, lettered, drawn;
    private static int frames;
    /** Whether the game has asked {@link #down} lately: if some other mod has taken that away, nothing builds the land unseen, and it is not waited for. */
    private static int asked;

    private LoadingFall() {}

    public static boolean on() { return age >= 0; }
    /** Frames drawn, and how much of the land asked for was there at last look (previews). */
    public static int frames() { return frames; }
    public static float drawn() { return drawn; }
    /** Ticks since it began. */
    public static float age(float partial) { return age + (Minecraft.getInstance().isPaused() ? 0 : partial); }
    /** Whether they are coming to (previews). */
    public static boolean leaving() { return leaving >= 0; }

    /** From a screen as white as {@code white} (black if 0), with the word on it already as far as {@code word}. */
    static void begin(float white, float word) { word = Math.max(word, LoadingGeometry.smooth(.4F, 1, before())); Beginning.seen(); age = 0; leaving = -1; from = 0; nowhere = false; light = white; lettered = word; drawn = 0; asked = 0; }
    static void stop() { age = leaving = -1; nowhere = false; }
    /** There is nowhere to fall to yet; and now there is: it goes on as it was, through the change of world. */
    static void nowhere() { nowhere = true; }
    static boolean waiting() { return on() && nowhere; }
    static void somewhere() { nowhere = false; from = age; asked = 0; drawn = 0; }

    /** One tick of it, falling toward {@code aim}. True once the land is there and their eyes are shut on it. */
    static boolean tick(Minecraft mc, Vec3 aim) {
        age++;
        if (asked > 0) asked--;
        if (leaving >= 0) {
            if (++leaving < LoadingGeometry.SHUT + LoadingGeometry.DARK) return false;
            HeroesEvolved.LOGGER.info("The new world was there after {} ticks, {}% of the land round the landing drawn", age, Math.round(drawn * 100));
            return true;
        }
        if (nowhere) return false;
        // (The land has as long to come as it always had, counted from when there was any.)
        int since = age - from;
        if (age % 2 == 0 || since >= LoadingGeometry.MOST) {
            drawn = land(mc, aim, LoadingGeometry.round(since));
            if (LoadingGeometry.over(Math.max(since, Math.min(age, LoadingGeometry.LEAST)), drawn)) leaving = 0;
        }
        return false;
    }

    /** How much of the land within {@code round} chunks of {@code aim} is there and drawn. */
    private static float land(Minecraft mc, Vec3 aim, int round) {
        int most = Mth.clamp(mc.options.getEffectiveRenderDistance() - 1, 1, round), cx = Mth.floor(aim.x) >> 4, cz = Mth.floor(aim.z) >> 4, all = 0, there = 0;
        for (int x = -most; x <= most; x++) for (int z = -most; z <= most; z++) {
            if (x * x + z * z > most * most) continue;
            all++;
            if (!(mc.level.getChunkSource().getChunk(cx + x, cz + z, ChunkStatus.FULL, false) instanceof LevelChunk chunk)) continue;
            int bx = chunk.getPos().getMiddleBlockX(), bz = chunk.getPos().getMiddleBlockZ();
            if (asked <= 0 || mc.levelRenderer.isSectionCompiled(new BlockPos(bx, chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, bx, bz), bz))) there++;
        }
        return there / (float) all;
    }

    /**
     * What the game takes for its view as it picks the land to build and draw: {@code seen}, but straight down and wide
     * while they lie looking up at the sky.
     */
    public static Frustum down(Camera camera, Frustum seen) {
        asked = 20;
        return LandfallClient.skyward() ? facing(camera, 0, 90, WIDE) : seen;
    }

    /** What a lens {@code wide} degrees top to bottom sees from where {@code camera} is, turned to {@code yaw} and {@code pitch}. */
    static Frustum facing(Camera camera, float yaw, float pitch, float wide) {
        Minecraft mc = Minecraft.getInstance();
        Matrix4f turned = new Matrix4f().rotation(new Quaternionf().rotationYXZ(Mth.PI - yaw * Mth.DEG_TO_RAD, -pitch * Mth.DEG_TO_RAD, 0).conjugate());
        Matrix4f lens = new Matrix4f().setPerspective((float) Math.toRadians(wide), Math.max(1, mc.getWindow().getWidth() / (float) Math.max(1, mc.getWindow().getHeight())), .05F, 4096);
        Frustum seen = new Frustum(turned, lens);
        Vec3 at = camera.getPosition();
        seen.prepare(at.x, at.y, at.z);
        return seen;
    }

    /**
     * A world that begins with the fall is being made ({@link Beginning#making}): what the game shows meanwhile (its square of chunks, "Loading
     * terrain...") goes dark at once, and the word is there, until their eyes open. How far that has come, 0 to 1.
     */
    private static float before() {
        if (!Beginning.making() || Minecraft.getInstance().getSingleplayerServer() == null) { darkSince = 0; return 0; }
        long now = net.minecraft.Util.getMillis();
        if (darkSince == 0) darkSince = now;
        return Mth.clamp((now - darkSince) / 900F, 0, 1);
    }
    private static long darkSince;

    @SubscribeEvent public static void before(ScreenEvent.Render.Post event) {
        if (on() || !(event.getScreen() instanceof LevelLoadingScreen || event.getScreen() instanceof ReceivingLevelScreen || event.getScreen() instanceof GenericMessageScreen)) return;
        float dark = before();
        if (dark <= 0) return;
        GuiGraphics g = event.getGuiGraphics();
        g.flush();
        g.pose().pushPose();
        g.pose().translate(0, 0, 400);
        g.fill(0, 0, g.guiWidth(), g.guiHeight(), Math.round(255 * Math.min(1, dark * 1.5F)) << 24);
        LoadingWord.draw(g, LoadingGeometry.smooth(.4F, 1, dark));
        g.pose().popPose();
    }

    /** The game's own loading screen, which is up for the first of it, gives way. */
    @SubscribeEvent public static void loading(ScreenEvent.Render.Pre event) {
        if (on() && event.getScreen() instanceof ReceivingLevelScreen) event.setCanceled(true);
    }

    /** How loud the wind is: from nothing as they come to, and far off while their head swims. */
    static float wind() { return .62F * LoadingGeometry.smooth(0, LoadingGeometry.OPENED, age) + (leaving < 0 ? 0 : .2F * LoadingGeometry.smooth(0, 8, leaving)); }

    /** How far up their arms have come. */
    static float raised(float t) { return LoadingGeometry.smooth(LoadingGeometry.TRY, LoadingGeometry.OPENED - 6, t); }

    /** Out of focus, all of it; in waves, never clear. Before anything of the screen's own is drawn. */
    static void focus(float partial) {
        float t = age(partial);
        if (LoadingGeometry.open(t) <= 0) return;
        int radius = Math.round(9.2F + .8F * Mth.sin(t * .07F));
        // The game's blur is so many dots wide, whatever the screen: over again on a finer one.
        int times = Mth.clamp(Math.round(Minecraft.getInstance().getMainRenderTarget().height / 420F), 1, 4);
        for (int i = 0; i < times; i++) DazeView.swim(radius, partial);
    }

    /** Over the view: too bright for them, their lids, the light it began in, and the word. */
    static void over(GuiGraphics g, float partial) {
        int w = g.guiWidth(), h = g.guiHeight();
        float t = age(partial), open = LoadingGeometry.open(t) * (leaving < 0 ? 1 : LoadingGeometry.shutting(leaving + partial));
        glare(g, Mth.lerp(LoadingGeometry.smooth(LoadingGeometry.OPEN + 4, LoadingGeometry.OPENED + 26, t), .8F, .2F));
        if (open < 1) DazeView.eyelids(g, open, 1, 14, LIDS);
        float in = 1 - LoadingGeometry.smooth(0, LoadingGeometry.IN, t);
        if (in > 0) g.fill(0, 0, w, h, Math.round(255 * in) << 24 | shade(HeldClient.LIGHT, light));
        LoadingWord.draw(g, Math.max(lettered, LoadingGeometry.smooth(6, 24, t)) * (leaving < 0 ? 1 : 1 - LoadingGeometry.smooth(0, LoadingGeometry.SHUT, leaving + partial)));
        frames++;
    }

    /** The sky, too bright for eyes that have only just opened. */
    static void glare(GuiGraphics g, float bright) {
        int alpha = Math.round(255 * bright);
        if (alpha > 0) g.fill(0, 0, g.guiWidth(), g.guiHeight(), alpha << 24 | HeldClient.LIGHT);
    }

    private static int shade(int rgb, float k) {
        return Math.round((rgb >> 16 & 255) * k) << 16 | Math.round((rgb >> 8 & 255) * k) << 8 | Math.round((rgb & 255) * k);
    }
}

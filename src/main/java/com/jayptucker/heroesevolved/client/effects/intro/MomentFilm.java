package com.jayptucker.heroesevolved.client.effects.intro;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.effects.FilmBodies;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.CalculatePlayerTurnEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.client.event.RenderNameTagEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.common.util.TriState;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

/**
 * Plays the first volume's films, one at a time. The way back's: Sylar waking in the stopped second ({@link WakeFilm})
 * before his fight, and after it the butterfly effect ({@link ButterflyFilm}) and then his theft ({@link TheftFilm}). And
 * its chapters' titles ({@link com.jayptucker.heroesevolved.client.effects.ChapterFilm}). Each is a {@link Reel}: how long it runs, its shots, its cuts to black and its sounds, timed on the
 * level's clock, as the server's beats are. While one plays you are held still, eyes and all, and drawn where you stand, the
 * game's screen and hand are hidden, and only a line someone says shows over the letterbox. Hold Sneak for a second to skip it.
 *
 * <p>A film with players in it names them ({@link Reel#cast}) and says what each looks at ({@link Reel#looks}): {@link FilmBodies}
 * turns them all, on every screen alike.</p>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class MomentFilm {
    /** One film. Ticks count from its start. */
    public interface Reel {
        /** How long it runs, in ticks. */
        int end();
        /** The shot at {@code t}: where the camera is and what it looks at. */
        @Nullable Vec3[] camera(float t);
        /** The same with its own look, for a lens that looks straight down (which no point to look at can say the turn of). */
        default @Nullable TempestCamera.Shot shot(float t) {
            Vec3[] cam = camera(t);
            if (cam == null) return null;
            Vec3 look = cam[1].subtract(cam[0]);
            return new TempestCamera.Shot(cam[0], (float) (Mth.atan2(-look.x, look.z) * Mth.RAD_TO_DEG),
                    (float) (-Mth.atan2(look.y, look.horizontalDistance()) * Mth.RAD_TO_DEG));
        }
        /** Whether the player is where it plays: it is gone when they leave. */
        default boolean there() { return IntroScene.inMoment(); }
        /** How black the picture is at {@code t}, 0 to 1. */
        float black(float t);
        /** Plays whatever sounds at tick {@code at}, through {@link #play}. */
        void sound(int at);
        /** Whoever and whatever isn't in the picture at {@code t}, though it is there in the world. (Not blocks.) */
        default boolean hides(Entity e, float t) { return false; }
        /** What only this film has, drawn with the world's own people: {@code cam} is where the lens is. */
        default void stage(Vec3 cam, float t, PoseStack pose, MultiBufferSource.BufferSource buffers) {}
        /**
         * The two ways light comes from onto whoever is in the picture (both the same strength), or null for the world's own: that one is
         * fixed, with north and south bright, so in a street that runs east and west everybody's face is in the dark at noon.
         */
        default Vec3 @Nullable [] light(float t) { return null; }
        /** What is done to the picture once the world is drawn, under the letterbox. */
        default void grade(GuiGraphics g, float t) {}
        /**
         * Whether what the fight before it still sounds is cut off as it begins. A stare is over fourteen seconds long, and at half its pitch
         * nearly thirty: the keeper's was heard all through his ending, much louder than anything in it.
         */
        default boolean hushes() { return false; }
        /** This player has skipped it (a film the server ends early once everyone has says so here). */
        default void skipped() {}

        /** The players in it, whom every screen turns alike ({@link FilmBodies}). With nobody, they are left as they are. */
        default List<Player> cast() { return List.of(); }
        /** What {@code who} looks at at {@code t}, or null to leave them as they are. */
        default @Nullable Vec3 looks(Player who, int t) { return null; }
        /** How much of the way round to it they come in a tick; 1 is a cut. */
        default float quick(Player who, int t) { return t < 2 ? 1 : .3F; }
        /**
         * Where {@code who} is stood for it, if it knows. One that doesn't goes by where they are on this screen a few ticks in, and on a server
         * that was slow about it that was still where they had come from: they were kept there all the way through.
         */
        default @Nullable Vec3 placed(Player who) { return null; }
        /** Where {@code who} is at {@code t}, for the screens of the others when they have skipped it and gone off; null to let them go. */
        default @Nullable Vec3 stands(Player who, int t) { return FilmBodies.spot(who); }
    }

    /** Hold Sneak this many ticks to skip it. */
    static final int SKIP_HOLD = 20;
    /** A film that begins within this many ticks shows its first frame until it does. */
    private static final int SOON = 40;
    private static @Nullable Reel reel;
    /** The level tick it began on. (Below nothing for one begun late in a new world: {@link #reel} alone says whether there is one.) */
    private static long startedAt;
    private static boolean skipped;
    /** Skipped with a key that is still down: it isn't theirs again until they let go of it, or the others watching see them sneak through the rest. */
    private static boolean heldOver;
    /** It stands by, all black, until the server says when it begins ({@link #standBy}). */
    private static boolean waits;
    private static int sneakHeld, lastSound = -1;
    private static @Nullable CameraType before;
    private static final Set<SoundInstance> OWN = Collections.newSetFromMap(new IdentityHashMap<>());

    private MomentFilm() {}

    /** The server's word: {@code film} began at level tick {@code now}. It takes over from any before it. */
    public static void start(Reel film, long now) {
        FilmBodies.let(film);
        reel = film;
        startedAt = now;
        waits = false;
        skipped = false;
        sneakHeld = 0;
        lastSound = -1;
        if (film.hushes()) Minecraft.getInstance().getSoundManager().stop(null, SoundSource.HOSTILE);
        HeroesEvolved.LOGGER.info("{} starts", film.getClass().getSimpleName());
    }

    /** The server's word: {@code film} is about to begin. It is held on its first (black) frame, with the lens still your own. */
    public static void standBy(Reel film) {
        start(film, 0);
        waits = true;
    }

    /** Whether {@code film} stands by on this screen. */
    public static boolean waits(Reel film) { return waits && t(film, 0) >= 0; }

    /** Ticks into {@code film}, skipped or not, or -1 when it isn't the one running. */
    static float clock(Reel film, float partial) {
        if (reel != film || !film.there()) return -1;
        if (waits) return 0;
        float t = IntroScene.since(startedAt, Minecraft.getInstance().isPaused() ? 0 : partial);
        // This level's clock may run a little behind the server's: a film a few ticks off is about to begin, not over. (It was
        // dropped for good on its first tick, and the fight waited out a title nobody saw.)
        if (t < 0 && t > -SOON) return 0;
        return t < 0 || t >= film.end() ? -1 : t;
    }

    /** Ticks into {@code film} while it is on this screen, or -1 (over, skipped, or another one plays). */
    public static float t(Reel film, float partial) { return skipped ? -1 : clock(film, partial); }

    private static float t(float partial) { return reel == null ? -1 : t(reel, partial); }

    /** Whether a film of the moment is on this screen. */
    public static boolean playing() { return t(0) >= 0; }

    /** The server's word: {@code film} is off, if it is the one on. */
    public static void stop(Reel film) { if (reel == film) stop(); }

    /** Stops it here (skipped, or the world left). */
    static void stop() {
        skipped = true;
        sneakHeld = 0;
        Minecraft mc = Minecraft.getInstance();
        for (SoundInstance s : OWN) mc.getSoundManager().stop(s);
        OWN.clear();
        ownView(mc);
        if (reel != null) FilmBodies.let(reel);
    }

    /** Your own view back. */
    private static void ownView(Minecraft mc) {
        if (before == null) return;
        mc.options.setCameraType(before);
        before = null;
    }

    /**
     * The lens for this frame: the shot's own place and look; null with no film. Never while the world still loads: the game
     * takes its loading screen away once the ground under you has been drawn, and it is only drawn if your own lens sees it.
     */
    public static @Nullable TempestCamera.Shot shot(float partial) {
        float t = t(partial);
        return t < 0 || waits || Minecraft.getInstance().screen instanceof ReceivingLevelScreen ? null : reel.shot(t);
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (reel == null) return;
        float t = t(0);
        if (t < 0) {
            ownView(mc);
            FilmBodies.let(reel);
            if (clock(reel, 0) < 0) reel = null;
            return;
        }
        // Seen from where the camera is: you are drawn where you stand, if the shot finds you.
        if (before == null) before = mc.options.getCameraType();
        if (mc.options.getCameraType() != CameraType.THIRD_PERSON_BACK) mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        mc.getToasts().clear();
        if (mc.options.keyShift.isDown()) { if (++sneakHeld >= SKIP_HOLD) { Reel film = reel; stop(); heldOver = true; film.skipped(); return; } } else sneakHeld = 0;
        if (waits) return;
        for (int at = lastSound + 1; at <= (int) t; at++) reel.sound(at);
        lastSound = Math.max(lastSound, (int) t);
        if (!mc.isPaused()) FilmBodies.hold(reel, (int) t);
    }

    @SubscribeEvent public static void left(ClientPlayerNetworkEvent.LoggingOut event) { stop(); reel = null; }

    /** A film's own sound, at the listener wherever they stand (the stage is often too far for the server's). */
    public static void play(SoundEvent sound, float volume, float pitch) {
        SoundInstance s = SimpleSoundInstance.forUI(sound, pitch, volume);
        OWN.add(s);
        Minecraft.getInstance().getSoundManager().play(s);
    }

    /** Held still: you are watching. */
    @SubscribeEvent public static void movement(MovementInputUpdateEvent event) {
        if (heldOver) { heldOver = Minecraft.getInstance().options.keyShift.isDown(); event.getInput().shiftKeyDown = false; }
        if (!playing()) return;
        event.getInput().forwardImpulse = 0;
        event.getInput().leftImpulse = 0;
        event.getInput().jumping = false;
        event.getInput().shiftKeyDown = false;
    }

    /** And so are their eyes: a hand on the mouse turned their head in everybody else's film, and not in their own. */
    @SubscribeEvent public static void turn(CalculatePlayerTurnEvent event) { if (playing()) event.setMouseSensitivity(-1 / 3D); }

    /** Nobody is drawn sneaking in a film: not for the key that skips it, nor for something low over their head on the way. */
    @SubscribeEvent(priority = EventPriority.HIGHEST) public static void upright(RenderPlayerEvent.Pre event) {
        if (playing()) event.getRenderer().getModel().crouching = false;
    }

    /** No swinging, using or picking while you watch. */
    @SubscribeEvent public static void hands(InputEvent.InteractionKeyMappingTriggered event) {
        if (!playing()) return;
        event.setSwingHand(false);
        event.setCanceled(true);
    }

    @SubscribeEvent public static void hand(RenderHandEvent event) { if (playing()) event.setCanceled(true); }

    /** Nothing of the game's screen while it plays: just the film. */
    @SubscribeEvent public static void hud(RenderGuiLayerEvent.Pre event) { if (playing()) event.setCanceled(true); }
    /** No names over anybody's head, whichever film it is. */
    @SubscribeEvent public static void names(RenderNameTagEvent event) { if (playing()) event.setCanRender(TriState.FALSE); }

    /** Whether the film on this screen has {@code e} out of the picture: asked for things here (mixin/UnseenObjectMixin), and for people below. */
    public static boolean hides(Entity e) {
        if (reel == null) return false;
        float t = t(Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false));
        return t >= 0 && reel.hides(e, t);
    }
    /** Whether the light {@code e}'s power makes about them would be all there is to see: they are out of the picture, or right beside the lens and not what it looks at. */
    public static boolean blinds(Entity e) {
        if (!playing()) return false;
        if (hides(e)) return true;
        Minecraft mc = Minecraft.getInstance();
        Camera lens = mc.gameRenderer.getMainCamera();
        Vec3 to = e.getPosition(mc.getTimer().getGameTimeDeltaPartialTick(false)).add(0, e.getBbHeight() * .75, 0).subtract(lens.getPosition());
        double far = to.length();
        return far < 1.2 || far < 2.6 && to.dot(new Vec3(lens.getLookVector())) < .92 * far;
    }
    @SubscribeEvent(priority = EventPriority.HIGHEST) public static void others(RenderLivingEvent.Pre<?, ?> event) {
        if (hides(event.getEntity())) { event.setCanceled(true); return; }
        float t = lit || reel == null ? -1 : t(event.getPartialTick());
        Vec3[] from = t < 0 ? null : reel.light(t);
        if (from == null) return;
        lit = true;
        RenderSystem.setShaderLights(from[0].toVector3f(), from[1].toVector3f());
    }
    /** The people of this frame are lit by the film's own light ({@link Reel#light}); it is the world's again once they are drawn. */
    private static boolean lit;

    @SubscribeEvent public static void stage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        if (lit) {
            lit = false;
            if (Minecraft.getInstance().level.effects().constantAmbientLight()) Lighting.setupNetherLevel(); else Lighting.setupLevel();
        }
        float t = t(event.getPartialTick().getGameTimeDeltaPartialTick(false));
        if (t >= 0) reel.stage(event.getCamera().getPosition(), t, event.getPoseStack(), Minecraft.getInstance().renderBuffers().bufferSource());
    }

    /** The letterbox, the cuts to black, and how to skip it: drawn under the dialogue box, which the films speak through. */
    @SubscribeEvent(priority = EventPriority.HIGH) public static void bars(RenderGuiEvent.Post event) {
        float t = t(event.getPartialTick().getGameTimeDeltaPartialTick(true));
        if (t < 0) return;
        var g = event.getGuiGraphics();
        int w = g.guiWidth(), h = g.guiHeight(), bar = Math.round(h * .11F), end = reel.end();
        reel.grade(g, t);
        float black = Mth.clamp(reel.black(t), 0, 1);
        if (black > 0) g.fill(0, 0, w, h, Math.round(255 * black) << 24);
        g.fill(0, 0, w, bar, 0xFF000000);
        g.fill(0, h - bar, w, h, 0xFF000000);
        float hint = Mth.clamp((t - 20) / 16, 0, 1) * (1 - Mth.clamp((t - (end - 30)) / 16, 0, 1));
        if (hint > 0) {
            int a = Math.max(8, Math.round(150 * hint));
            var font = Minecraft.getInstance().font;
            Component text = Component.translatable("hud.heroesevolved.flare.skip");
            // In the top bar: the bottom one is where a line is said (gui/screen/DialogueScreen).
            g.drawString(font, text, w - font.width(text) - 10, bar / 2 - 4, a << 24 | 0xB0B0B0, false);
            if (sneakHeld > 0) {
                int fill = Math.round(font.width(text) * Math.min(1, sneakHeld / (float) SKIP_HOLD));
                g.fill(w - font.width(text) - 10, bar / 2 + 6, w - font.width(text) - 10 + fill, bar / 2 + 7, a << 24 | 0xFFC94A);
            }
        }
    }

    /** Black in from the cut out of your own eyes over six ticks, and out again over the last eight of {@code end}. */
    static float edges(float t, int end) {
        return Math.max(1 - Mth.clamp(t / 6, 0, 1), Mth.clamp((t - (end - 8)) / 8, 0, 1));
    }
}

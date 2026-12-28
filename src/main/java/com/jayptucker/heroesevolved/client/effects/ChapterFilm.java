package com.jayptucker.heroesevolved.client.effects;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.effects.intro.MomentFilm;
import com.jayptucker.heroesevolved.cutscene.ChapterTitles;
import com.jayptucker.heroesevolved.cutscene.ChapterTitles.Chapter;
import com.jayptucker.heroesevolved.cutscene.TitleMove;
import com.jayptucker.heroesevolved.network.ChapterTitlePayload;
import com.jayptucker.heroesevolved.network.FilmReadyPayload;
import com.jayptucker.heroesevolved.network.FilmSkippedPayload;
import com.jayptucker.heroesevolved.newworld.VolumeGeometry;
import com.jayptucker.heroesevolved.wither.ChapterFourScore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderNameTagEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/**
 * The first volume's chapter titles on this screen (cutscene/ChapterTitles): VOLUME ONE lying on the ground, one slow glide
 * that never stops over it and past everyone, and the chapter's card hung before what they are about to fight. Where it goes
 * is the chapter's {@link TitleMove}; the letters are {@link GroundLetters}'; {@link MomentFilm} plays it (the letterbox, the
 * black, holding you still, Sneak to skip).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class ChapterFilm {
    private static final ResourceLocation VOLUME = picture("volume_one");
    /** How far off the card hangs (blocks). */
    private static final double HANGS = 9;

    private static @Nullable Chapter chapter;
    private static @Nullable TitleMove move;
    private static @Nullable GroundLetters letters;
    private static @Nullable ClientLevel where;
    /** It stands by until everyone has loaded, and whether this client has said it has. */
    private static boolean standing, said;
    /**
     * Just arrived, the game stutters: chunks come in, and in a big modpack every mod's code runs for the first time in a while. So it
     * says it has loaded once this many frames in a row have each come within {@link #LATE} ms, or after {@link #SETTLE} ticks of trying.
     */
    private static final int STEADY = 15, LATE = 60, SETTLE = 60;
    private static int steady, settling;
    private static long frameAt;

    private static final MomentFilm.Reel REEL = new MomentFilm.Reel() {
        @Override public int end() { return move == null ? 0 : move.end; }
        @Override public @Nullable Vec3[] camera(float t) { return null; }
        @Override public @Nullable TempestCamera.Shot shot(float t) { return move == null ? null : new TempestCamera.Shot(move.at(t), move.yaw(t), move.pitch(t)); }
        @Override public boolean there() { return where != null && Minecraft.getInstance().level == where; }
        @Override public float black(float t) { return move == null ? 0 : move.black(t); }
        @Override public void skipped() { PacketDistributor.sendToServer(FilmSkippedPayload.INSTANCE); }

        @Override public void sound(int at) {
            // (Chapter Three has the user's own track under it, from the moment they land: client/sound/WayBackMusic. Chapter Four's music
            // is wither/ChapterFourScore, and the Wither's own score waits for that: quiet.)
            if (at == move.read()[0] - 14) {
                MomentFilm.play(SoundEvents.BELL_RESONATE, .55F, .5F);
                MomentFilm.play(SoundEvents.AMETHYST_BLOCK_RESONATE, .5F, .5F);
            }
        }
    };

    private ChapterFilm() {}

    private static ResourceLocation picture(String name) { return ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "textures/effect/" + name + ".png"); }

    /** The server's word ({@link ChapterTitlePayload}). */
    public static void told(ChapterTitlePayload payload) {
        Minecraft mc = Minecraft.getInstance();
        Chapter c = ChapterTitles.of(payload.chapter());
        if (c == null || mc.level == null) { stop(); return; }
        boolean waits = payload.began() == ChapterTitlePayload.STAND_BY;
        // It begins, but it was skipped here while it stood by (the server hears of that in a moment).
        if (!waits && standing && !MomentFilm.waits(REEL)) { standing = false; return; }
        standing = waits;
        said = false;
        steady = settling = 0;
        chapter = c;
        move = c.move(payload.count());
        where = mc.level;
        com.jayptucker.heroesevolved.client.Warmup.picture(picture(c.picture));
        letters = GroundLetters.flat(VOLUME, move.letters, move.lettersYaw, move.size);
        if (mc.screen != null && !(mc.screen instanceof ReceivingLevelScreen)) mc.setScreen(null);
        if (waits) MomentFilm.standBy(REEL);
        else MomentFilm.start(REEL, payload.began());
        mc.getMusicManager().stopPlaying();
    }

    private static void stop() {
        MomentFilm.stop(REEL);
        where = null;
        chapter = null;
        letters = null;
        standing = false;
    }

    @SubscribeEvent public static void frame(RenderFrameEvent.Pre event) {
        if (!standing || said) return;
        long now = net.minecraft.Util.getMillis();
        steady = now - frameAt > LATE || Minecraft.getInstance().screen instanceof ReceivingLevelScreen ? 0 : steady + 1;
        frameAt = now;
    }

    /** The world has loaded round you, and the picture has settled: say so, once. */
    @SubscribeEvent public static void loaded(ClientTickEvent.Post event) {
        if (!standing || said || !MomentFilm.waits(REEL) || Minecraft.getInstance().screen instanceof ReceivingLevelScreen) return;
        if (steady < STEADY && ++settling < SETTLE) return;
        said = true;
        PacketDistributor.sendToServer(FilmReadyPayload.INSTANCE);
    }

    @SubscribeEvent public static void left(ClientPlayerNetworkEvent.LoggingOut event) { stop(); }

    /** Ticks into it, or -1 when none is on this screen. */
    public static float t(float partial) { return move == null ? -1 : MomentFilm.t(REEL, partial); }

    public static boolean playing() { return t(0) >= 0; }

    /** Where Chapter Four's title is for its music, in ticks, or -1: nothing sounds while it stands by for the others to load. */
    public static double four() { return chapter == Chapter.FOUR && !standing ? t(0) : -1; }

    /** Whether the Wither's score waits: its chapter's title is on, with its own music. */
    public static boolean quiet() { float t = t(0); return chapter == Chapter.FOUR && t >= 0 && t < ChapterFourScore.ITS_OWN; }

    /** The lens it is filmed with, whatever anyone's own field of view. */
    @SubscribeEvent public static void lens(ViewportEvent.ComputeFov event) {
        if (!event.usedConfiguredFov()) return;
        float t = t((float) event.getPartialTick());
        if (t >= 0) event.setFOV(move.lens(t));
    }

    /** No words on the screen but the title. */
    @SubscribeEvent public static void nameTag(RenderNameTagEvent event) { if (playing()) event.setCanRender(TriState.FALSE); }

    @SubscribeEvent public static void draw(RenderLevelStageEvent event) {
        var stage = event.getStage();
        if (stage != RenderLevelStageEvent.Stage.AFTER_PARTICLES && stage != RenderLevelStageEvent.Stage.AFTER_LEVEL) return;
        float t = t(event.getPartialTick().getGameTimeDeltaPartialTick(false));
        if (t < 0) return;
        if (stage == RenderLevelStageEvent.Stage.AFTER_PARTICLES) { letters.draw(event); return; }
        float shown = move.shown(t);
        if (shown <= .004F) return;
        // It stays where it hangs as the lens comes on toward it.
        Vec3 way = move.cardWay(), right = VolumeGeometry.forward(move.yaw(move.end) + 90);
        double half = move.half(HANGS);
        Vec3 at = move.at(move.end).add(way.scale(HANGS)).subtract(event.getCamera().getPosition());
        GroundLetters.hang(event, picture(chapter.picture), at, right.scale(half), right.cross(way).scale(half * VolumeGeometry.HEIGHT / VolumeGeometry.WIDTH), shown);
    }
}

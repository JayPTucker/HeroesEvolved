package com.jayptucker.heroesevolved.client.newworld;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.FilmClock;
import com.jayptucker.heroesevolved.client.effects.intro.MomentFilm;
import com.jayptucker.heroesevolved.dungeon.EndbornEntity.Act;
import com.jayptucker.heroesevolved.dungeon.EndbornEntity.Kind;
import com.jayptucker.heroesevolved.network.FilmSkippedPayload;
import com.jayptucker.heroesevolved.network.GirdersPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import static com.jayptucker.heroesevolved.newworld.FeltGeometry.*;
import static com.jayptucker.heroesevolved.newworld.ThroneGeometry.DAIS;
import static com.jayptucker.heroesevolved.newworld.ThroneGeometry.FLOOR;
import static com.jayptucker.heroesevolved.newworld.ThroneGeometry.HAULERS;
import static com.jayptucker.heroesevolved.newworld.ThroneGeometry.KING;
import static com.jayptucker.heroesevolved.newworld.ThroneGeometry.MIDDLE;

/**
 * "Too late. One of them knows.": the first power wakes, and the Endborn feel it ({@code nights/Felt} plays it for everybody out
 * there at once; the user, December 25, 2026). A quiet hall, every head in it round at the same moment, and the First. On
 * {@code newworld/FeltGeometry}'s beats, over wherever this player stands ({@link ThroneStage}): their own eyes go dark for it, and
 * come back after, and they never move.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class FeltFilm {
    private static final int KING_IS = 0;

    private static @Nullable ThroneStage stage;
    private static @Nullable ClientLevel where;
    private static Vec3 under = Vec3.ZERO;
    /** The level's tick the film's first black is due; and the one their eyes began to come back on, or -1. */
    private static long start, opened = -1;
    private static boolean begun;

    private static final MomentFilm.Reel REEL = new MomentFilm.Reel() {
        @Override public int end() { return END; }
        @Override public Vec3[] camera(float t) {
            if (stage == null) return null;
            double[] l = lens(t);
            return new Vec3[] {stage.set.at(new Vec3(l[0], l[1], l[2])), stage.set.at(new Vec3(l[3], l[4], l[5]))};
        }
        @Override public boolean there() { return ThroneStage.there(stage); }
        @Override public float black(float t) { return stage == null || t >= CUT ? 1 : stage.black(t, BLACK, IN); }
        @Override public void skipped() { over(); PacketDistributor.sendToServer(FilmSkippedPayload.INSTANCE); }
        @Override public void sound(int at) { FeltFilm.sound(at); }
    };

    private FeltFilm() {}

    /** The server's word: it is about to begin. The hall is read ahead, so nothing waits for that when it is put up. */
    public static void begin(GirdersPayload p, ClientLevel level) {
        forget();
        where = level;
        under = p.origin().getBottomCenter();
        start = p.start();
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null) mc.setScreen(null);
        net.minecraft.Util.backgroundExecutor().execute(ThroneSet::drawing);
    }
    /** The server's word: it is over, if it was on. */
    public static void stop() { if (where != null && opened < 0) over(); }

    /** Played out, skipped or stopped: the hall is gone, and their own eyes come back from the black. */
    private static void over() {
        strike();
        opened = FilmClock.tick();
    }
    private static void strike() {
        if (stage == null) return;
        MomentFilm.stop(REEL);
        stage.strike();
        stage = null;
    }
    private static void forget() { strike(); where = null; begun = false; opened = -1; }

    public static float t(float partial) { return stage == null ? -1 : MomentFilm.t(REEL, partial); }
    public static boolean playing() { return t(0) >= 0; }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (where == null || Minecraft.getInstance().isPaused()) return;
        if (Minecraft.getInstance().level != where) { forget(); return; }
        if (opened >= 0) { if (FilmClock.since(opened, 0) > OPENS) forget(); return; }
        if (!begun) {
            // (Never while they can still see: the hall is a few thousand blocks.)
            if (FilmClock.since(start, 0) < 0) return;
            begun = true;
            stage = new ThroneStage(where, under);
            stage.add(Kind.FIRST, 0);
            for (int i = 0; i < STAND.length; i++) stage.add(i < HAULERS ? Kind.HAULER : Kind.STRIDER, new int[] {0, 1, 2, 0, 1, 3}[i]);
            move(0);
            MomentFilm.start(REEL, start);
            return;
        }
        float t = t(0);
        if (t < 0) { over(); return; }
        stage.tick((int) t);
        move((int) t);
    }

    /** Everyone where they are at tick {@code t}. */
    private static void move(int t) {
        if (stage == null) return;
        float[] looks = looks(t);
        stage.put(KING_IS, KING, 90, looks[1], looks[0], .17F, Act.FEELS, t);
        // They stand as they stand, and then every head is round, in the time it takes to blink.
        for (int i = 0; i < STAND.length; i++)
            stage.put(1 + i, new Vec3(STAND[i][0], FLOOR, STAND[i][1]), faces(i), t < FEELS ? 8 : 2, turned(i, t), i < HAULERS ? .55F : .8F, Act.FEELS, t);
    }

    /** Whoever else is up there (a bird) is not in it. */
    @SubscribeEvent(priority = EventPriority.HIGHEST) public static void others(RenderLivingEvent.Pre<?, ?> event) {
        if (playing() && stage.strays(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent public static void fov(ViewportEvent.ComputeFov event) {
        float t = t((float) event.getPartialTick());
        if (t >= 0 && event.usedConfiguredFov()) event.setFOV(lens(t)[6]);
    }

    /** Their own eyes going dark before it, and coming back after. (The film's own black is {@link MomentFilm}'s.) */
    @SubscribeEvent(priority = EventPriority.HIGH) public static void eyes(RenderGuiEvent.Post event) {
        if (where == null || Minecraft.getInstance().level != where) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(true);
        float black = opened >= 0 ? 1 - FilmClock.since(opened, partial) / OPENS : begun ? 0 : 1 + FilmClock.since(start, partial) / CLOSES;
        if (black > 0) event.getGuiGraphics().fill(0, 0, event.getGuiGraphics().guiWidth(), event.getGuiGraphics().guiHeight(), Math.round(255 * Mth.clamp(black, 0, 1)) << 24);
    }

    // ------------------------------------------------------------------ what is heard

    private static void sound(int at) {
        if (stage == null) return;
        // MUSIC HOOK (the user's own cue): silence until every head comes round (FEELS), and out with the cut after "knows".
        if (at == 0) stage.here(SoundEvents.RESPAWN_ANCHOR_AMBIENT, new Vec3(68, DAIS + 1, MIDDLE), 1.6F, .5F);
        if (at == FEELS) {
            MomentFilm.play(SoundEvents.WARDEN_HEARTBEAT, 1.2F, .5F);
            MomentFilm.play(SoundEvents.AMETHYST_BLOCK_RESONATE, .9F, .5F);
        }
        // Six coats, all at once.
        if (at == FEELS + 1) for (double[] s : STAND) stage.here(SoundEvents.ARMOR_EQUIP_LEATHER.value(), new Vec3(s[0], FLOOR + 2, s[1]), 1.2F, .55F);
        if (at == SAYS) stage.first(KING_IS, LATE);
        if (at == LOOKS) stage.here(SoundEvents.ARMOR_EQUIP_LEATHER.value(), KING.add(0, 2, 0), .9F, .5F);
        if (at == KNOWS) stage.first(KING_IS, KNOWS_LINE);
        if (at == KNOWS + 22) MomentFilm.play(SoundEvents.WARDEN_HEARTBEAT, 1, .55F);
        if (at == CUT) {
            stage.hush();
            MomentFilm.play(SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), .9F, .5F);
        }
    }
}

package com.jayptucker.heroesevolved.client.sound;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.sounds.FilmMarks;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.DoubleSupplier;
import javax.annotation.Nullable;
import javax.sound.sampled.AudioFormat;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import org.lwjgl.stb.STBVorbis;
import org.lwjgl.stb.STBVorbisInfo;
import org.lwjgl.system.MemoryStack;

/**
 * One recorded piece that plays under a scene and keeps to it. It is told every tick where in the recording the scene is
 * ({@link #follow}) and plays from there; where that is somewhere else than what is heard (the scene is shorter this time, it was
 * brought in late, the server fell behind, it goes round while something loads) a second player begins there under the first and they
 * cross over, or it comes in hard on a great beat ({@link FilmMarks#step}). So it never stops and never starts again.
 *
 * <p>A player begins anywhere in the file at once, and reads many seconds ahead, so the game standing still while a world loads
 * isn't heard. (The game's own reader can only begin at the start.) Where it is, is told by the clock on the wall, less the time the game
 * was paused, which stops its sounds too.</p>
 */
final class FilmScore {
    /** Ticks: the last of it as it is told to go; a cross-over; how long a player has to have begun before it is thought lost. */
    static final int AWAY = 60;
    private static final int ACROSS = 32, LOST = 40;
    /** The game asks for a second at a time and keeps four of them ahead: after the first few it is given this many instead. */
    private static final int AHEAD = 5;

    private final ResourceLocation id;
    private final FilmMarks marks;
    /** The whole file, read once and kept for as long as it plays. */
    private @Nullable CompletableFuture<ByteBuffer> file;
    /** Every player still heard, the one it is about last. */
    private final List<Player> players = new ArrayList<>();
    /** How many players it has begun since it was last silent (previews). */
    private int begun;

    FilmScore(String name, FilmMarks marks) {
        id = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, name);
        this.marks = marks;
    }

    /** Whether it is this one that {@code other} plays. */
    boolean is(ResourceLocation other) { return id.equals(other); }

    /** The scene is {@code at} seconds into it now; past {@code end} there is nothing more to begin. Once a tick. */
    void follow(double at, double end) {
        tick();
        Player now = now();
        if (now == null) {
            if (at < end && audible()) begin(at, at < .4 || !Double.isNaN(marks.blow(at, .16)) ? 1 : ACROSS, 0);
            return;
        }
        if (at >= end) return;
        switch (marks.step(at, now.at(), now.age)) {
            case CROSS -> { if (!back(at)) begin(at, ACROSS, ACROSS); }
            case STRIKE -> begin(marks.blow(at, .16), 1, 8);
            case ON -> {}
        }
    }

    /** The one it has only just crossed over from is where it should be after all: that one comes back up instead of a third beginning. */
    private boolean back(double at) {
        for (Player p : players) if (p.going() && p.level > .35F && marks.step(at, p.at(), p.age) == FilmMarks.Step.ON) {
            for (Player other : players) if (other != p) other.leave(ACROSS);
            players.remove(p);
            players.add(p);
            p.out = p.age = 0;
            return true;
        }
        return false;
    }

    /** From its first note to its last, with nothing to keep to. */
    void play() { tick(); if (audible()) begin(0, 1, ACROSS); }

    /** Once a tick with nothing to tell it: it just goes on. */
    void tick() {
        Minecraft mc = Minecraft.getInstance();
        for (Player p : players) p.clock(mc.isPaused());
        if (mc.isPaused()) return;
        // Played out, faded away, or stopped by the game (every sound is, as the player changes worlds).
        players.removeIf(p -> p.isStopped() || p.age > LOST && !mc.getSoundManager().isActive(p));
        if (players.isEmpty()) { file = null; begun = 0; }
    }

    /** It goes away. */
    void fade() { fade(AWAY); }
    void fade(int ticks) { for (Player p : players) p.leave(ticks); }

    /** Nothing of it, at once. */
    void cut() {
        players.forEach(Minecraft.getInstance().getSoundManager()::stop);
        players.clear();
        file = null;
        begun = 0;
    }

    boolean playing() { return !players.isEmpty(); }

    /** Seconds into it that is heard now, or NaN; and how many times it has had to begin (previews). */
    double at() { Player p = now(); return p == null ? Double.NaN : p.at(); }
    int begun() { return begun; }

    private @Nullable Player now() { return players.isEmpty() || players.getLast().going() ? null : players.getLast(); }

    private void begin(double at, int in, int out) {
        Minecraft mc = Minecraft.getInstance();
        mc.getMusicManager().stopPlaying();
        if (out > 0) for (Player p : players) p.leave(out);
        if (file == null) file = CompletableFuture.supplyAsync(() -> read(id.withPath("sounds/music/" + id.getPath() + ".ogg")), Util.ioPool());
        Player next = new Player(at, in, in == 1);
        players.add(next);
        begun++;
        mc.getSoundManager().play(next);
    }

    private static boolean audible() {
        var options = Minecraft.getInstance().options;
        return options.getSoundSourceVolume(SoundSource.MUSIC) > 0 && options.getSoundSourceVolume(SoundSource.MASTER) > 0;
    }

    private static ByteBuffer read(ResourceLocation path) {
        try (InputStream in = Minecraft.getInstance().getResourceManager().open(path)) {
            byte[] all = in.readAllBytes();
            return ByteBuffer.allocateDirect(all.length).order(ByteOrder.nativeOrder()).put(all).flip();
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    /** One player of it, from one place on. */
    private final class Player extends AbstractTickableSoundInstance {
        /** Where it began, whether it must begin just there (on a beat) however long the file took to open, and when it did (-1, not yet). */
        private final double from;
        private volatile long since;
        private volatile long paused;
        private long last = System.nanoTime();
        /** How many ticks it takes to come up, and to go (0, it isn't going). */
        private final int in;
        private int out, age;
        /** How far up it is, 0 to 1: a step each way every tick, so one called back comes up from where it is. */
        private float level;

        Player(double from, int in, boolean exact) {
            super(SoundEvent.createVariableRangeEvent(id), SoundSource.MUSIC, SoundInstance.createUnseededRandom());
            this.from = from;
            this.in = in;
            since = exact ? -1 : last;
            looping = false;
            delay = 0;
            relative = true;
            attenuation = Attenuation.NONE;
            level = in <= 1 ? 1 : 0;
            volume = Math.max(.001F, level);
        }

        double at() { long s = since; return s < 0 ? from : from + (System.nanoTime() - s - paused) / 1e9; }

        void clock(boolean still) {
            long now = System.nanoTime();
            if (still && since >= 0) paused += now - last;
            last = now;
        }

        /** It goes, in {@code ticks} (sooner, if it was going sooner already). */
        void leave(int ticks) { out = out > 0 ? Math.min(out, ticks) : ticks; }

        boolean going() { return out > 0; }

        @Override public boolean canStartSilent() { return true; }

        @Override public CompletableFuture<AudioStream> getStream(SoundBufferLibrary buffers, Sound sound, boolean looping) {
            return file.<AudioStream>thenApplyAsync(all -> new Sought(all, () -> { if (since < 0) since = System.nanoTime(); return at(); }), Util.backgroundExecutor())
                    .exceptionally(e -> {
                        HeroesEvolved.LOGGER.error("No music: {} can't be read", id, e);
                        return new Nothing();
                    });
        }

        @Override public void tick() {
            age++;
            level = out > 0 ? level - 1F / out : Math.min(1, level + 1F / in);
            if (level <= 0) { stop(); return; }
            // Two of them crossing are as loud together as either alone.
            volume = Math.max(.001F, Mth.sin(Mth.HALF_PI * level));
        }
    }

    /** An Ogg Vorbis file in memory, from wherever {@code from} says as the game asks for the first of it. */
    private static final class Sought implements AudioStream {
        /** Kept: the decoder reads out of it. */
        private final ByteBuffer file;
        private final DoubleSupplier from;
        private final AudioFormat format;
        private long ogg;
        private int reads;

        Sought(ByteBuffer file, DoubleSupplier from) {
            this.file = file.duplicate();
            this.from = from;
            try (MemoryStack stack = MemoryStack.stackPush()) {
                var error = stack.mallocInt(1);
                ogg = STBVorbis.stb_vorbis_open_memory(this.file, error, null);
                if (ogg == 0) throw new IllegalStateException("not an Ogg Vorbis file (" + error.get(0) + ")");
                var info = STBVorbis.stb_vorbis_get_info(ogg, STBVorbisInfo.malloc(stack));
                format = new AudioFormat(info.sample_rate(), 16, info.channels(), true, ByteOrder.nativeOrder() == ByteOrder.BIG_ENDIAN);
            }
        }

        @Override public AudioFormat getFormat() { return format; }

        @Override public synchronized ByteBuffer read(int size) {
            if (ogg == 0) return null;
            if (reads == 0) STBVorbis.stb_vorbis_seek(ogg, Math.clamp((long) (from.getAsDouble() * format.getSampleRate()), 0, STBVorbis.stb_vorbis_stream_length_in_samples(ogg) - 1));
            ByteBuffer out = ByteBuffer.allocateDirect(reads++ < 4 ? size : size * AHEAD).order(ByteOrder.nativeOrder());
            int frames = STBVorbis.stb_vorbis_get_samples_short_interleaved(ogg, format.getChannels(), out.asShortBuffer());
            return frames <= 0 ? null : out.limit(frames * format.getFrameSize());
        }

        @Override public synchronized void close() {
            if (ogg != 0) STBVorbis.stb_vorbis_close(ogg);
            ogg = 0;
        }
    }

    /** In place of a file that can't be read: the game lets go of it by itself. */
    private static final class Nothing implements AudioStream {
        @Override public AudioFormat getFormat() { return new AudioFormat(44100, 16, 2, true, false); }
        @Override public ByteBuffer read(int size) { return null; }
        @Override public void close() {}
    }
}

package com.jayptucker.heroesevolved.story.sylar;

import com.jayptucker.heroesevolved.config.HeroesEvolvedConfig;
import com.jayptucker.heroesevolved.telepathy.MindVoice;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Sylar speaking in a friend's real voice while he wears their face (docs/sylar.md, "Voices"). It is opt-in twice: the
 * server's {@code sylar.voiceMimicry}, and the consent of the person whose voice it is (their own client setting, sent
 * by {@code VoiceConsentPayload}). Without both, nothing of anyone's voice is kept.
 *
 * <p>What is kept: the last minute of words a consenting player said, as the voice chat's own encoded frames, in
 * memory only ({@code MindVoice}). Nothing is written to disk or the world, and it is dropped when they log out, take
 * their consent back, the switch goes off, or the server stops. A clip is played to one listener only, from where his
 * disguise stands, with a faint metallic ring ({@link #ring}): the tell.</p>
 *
 * <p>No voice chat types here: {@code MindVoice} is the one class that touches Simple Voice Chat. This class answers
 * "may this voice be kept or used?" (one question, one place) and is read from the voice thread, so it publishes a
 * snapshot once a second.</p>
 */
public final class SylarMimicry {
    private static final Set<UUID> CONSENT = ConcurrentHashMap.newKeySet();
    private static volatile boolean allowed;

    /** Frames kept per speaker: this long, and at most this many (20 ms each). */
    public static final long KEEP_NANOS = 60_000_000_000L;
    public static final int KEEP_FRAMES = 1500;
    /** One spoken phrase: frames less than this far apart; a usable clip lasts between these many frames. */
    public static final long PHRASE_GAP_NANOS = 320_000_000L;
    public static final int CLIP_MIN = 25, CLIP_MAX = 220;
    /** How far the borrowed voice carries from his mouth (it is only ever sent to one listener). */
    public static final float RANGE = 24;

    private SylarMimicry() {}

    /** A player's own answer, from their client. Taking it back drops what was kept at once. */
    public static void consent(ServerPlayer player, boolean yes) {
        if (yes) CONSENT.add(player.getUUID());
        else { CONSENT.remove(player.getUUID()); MindVoice.forgetBorrowed(player.getUUID()); }
    }

    public static boolean consented(UUID player) { return CONSENT.contains(player); }

    /** The server's switch, as last published ({@link #publish}). */
    public static boolean allowed() { return allowed; }

    /** Whether this speaker's words may be kept, and used: the server allows it and they agreed. Voice thread safe. */
    public static boolean keeps(UUID speaker) { return allowed && CONSENT.contains(speaker); }

    /** Once a second, from the server thread: the switch's state for the voice thread; off drops everything kept. */
    public static void publish() {
        boolean now = HeroesEvolvedConfig.COMMON.sylarVoiceMimicry.get() && HeroesEvolvedConfig.COMMON.sylarEnabled.get();
        if (allowed && !now) MindVoice.forgetBorrowed(null);
        allowed = now;
    }

    /**
     * Plays a few words {@code speaker} really said, to {@code listener} only, from {@code at}. False if the voice may not
     * be used or nothing usable was kept (then he says nothing aloud; chat carries the line).
     */
    public static boolean speak(UUID speaker, ServerPlayer listener, Vec3 at) {
        if (!keeps(speaker) || speaker.equals(listener.getUUID())) return false;
        return MindVoice.speakBorrowed(speaker, listener.getUUID(), listener.serverLevel(), at.x, at.y, at.z);
    }

    /**
     * A few words {@code speaker} really said, with the ring, for a radio to carry to {@code listener}'s frequency
     * ({@code radio/RadioVoice}); null if the voice may not be used or nothing usable was kept. Over the radio anyone
     * tuned to that frequency nearby hears it, the friend too (the user, December 2026).
     */
    public static short[] clip(UUID speaker, UUID listener) {
        if (!keeps(speaker) || speaker.equals(listener)) return null;
        return MindVoice.borrowedClip(speaker);
    }

    /** Logging out: their consent and anything kept go. */
    public static void forget(UUID player) { CONSENT.remove(player); MindVoice.forgetBorrowed(player); }

    public static void clear() { CONSENT.clear(); MindVoice.forgetBorrowed(null); allowed = false; }

    /**
     * The tell in a borrowed voice: a faint metallic ring (the brass of a watch case), so a careful ear knows it isn't
     * them. A slow ring modulation at 58 Hz a quarter deep and a 2 ms comb a third strong, kept under full scale.
     * 48 kHz mono, as the voice chat decodes it.
     */
    public static short[] ring(short[] pcm) {
        short[] out = new short[pcm.length];
        int delay = 96;
        double peak = 1;
        double[] mixed = new double[pcm.length];
        for (int i = 0; i < pcm.length; i++) {
            double x = pcm[i] + (i >= delay ? .33 * pcm[i - delay] : 0);
            double mod = .75 + .25 * Math.cos(2 * Math.PI * 58 * i / 48_000.0);
            mixed[i] = x * mod;
            peak = Math.max(peak, Math.abs(mixed[i]));
        }
        double scale = peak > 30_000 ? 30_000 / peak : 1;
        for (int i = 0; i < pcm.length; i++) out[i] = (short) Math.round(mixed[i] * scale);
        return out;
    }

    /**
     * Which kept frames make the clip: the latest phrase (frames under {@link #PHRASE_GAP_NANOS} apart) at least
     * {@link #CLIP_MIN} frames long, its last {@link #CLIP_MAX} frames if longer. {@code times} ascend. Returns
     * {@code {from, to}} (to exclusive), or null.
     */
    public static int[] phrase(long[] times) {
        int end = times.length;
        while (end > 0) {
            int start = end - 1;
            while (start > 0 && times[start] - times[start - 1] < PHRASE_GAP_NANOS) start--;
            if (end - start >= CLIP_MIN) return new int[] {Math.max(start, end - CLIP_MAX), end};
            end = start;
        }
        return null;
    }
}

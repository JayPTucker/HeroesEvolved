package com.jayptucker.heroesevolved.time;

/**
 * Voices in changed time, 48 kHz mono. {@link #tail}: the last quarter-second of a voice caught as time stops drags down
 * in pitch, reverberates, and dies into exact silence. {@link Drag}: a voice speaking on inside slowed time, played on
 * slower and lower for those outside it.
 */
public final class TemporalVoice {
    public static final int FRAME = 960, HISTORY = FRAME * 12, LENGTH = 48_000 * 3;

    private TemporalVoice() {}

    public static short[] tail(short[] recent) {
        short[] result = new short[LENGTH];
        if (recent.length == 0) return result;
        float[] echo = new float[16_384];
        double read = Math.max(0, recent.length - HISTORY);
        for (int i = 0; i < result.length; i++) {
            double seconds = i / 48_000D;
            int index = (int) read;
            float dry = 0;
            if (index < recent.length - 1) {
                float fraction = (float) (read - index);
                dry = (recent[index] * (1 - fraction) + recent[index + 1] * fraction) / 32768F;
            }
            // The pitch falls continuously instead of simply replaying the fragment at one low pitch.
            read += .65 * Math.exp(-2.2 * seconds) + .045;
            float reflected = echo[(i - 4_081) & 16_383] * .43F
                    + echo[(i - 6_337) & 16_383] * .32F + echo[(i - 10_103) & 16_383] * .21F;
            echo[i & 16_383] = dry + reflected * .68F;
            double fade = Math.pow(1 - i / (double) LENGTH, 1.7);
            // Avoid a click at the join, and guarantee silence at the end of the three-second tail.
            double edge = Math.min(1, i / 240D) * Math.min(1, (LENGTH - i - 1) / 2400D);
            result[i] = (short) Math.round(Math.tanh((dry * .72 + reflected * .65) * fade * edge) * 32767);
        }
        return result;
    }

    /**
     * A voice inside slowed time, as heard from outside it: what is said plays on at {@code speed} (tape-style, so the
     * pitch falls with it), with a little reverb, at the real pace one 20 ms frame at a time. Speech arrives faster than
     * it plays, so it waits, in order, for as long as the slowed time lasts: up to {@link #BACKLOG}, more than any field
     * runs. Once the speech runs out, the reverb rings for {@link #RING} samples and the voice ends in silence; when time
     * runs again for the speaker, {@link #release} lets what still waits go, faded out over {@link #FADE}. One per
     * stream; not thread-safe.
     * <p>
     * The backlog was two seconds until December 2026. Someone talking on through a slowmo filled it in under four, and
     * from then on two frames in three were thrown away, so the slowed voice broke up into a stutter well before the
     * slowmo ended ("slows down for longer than before, but still not the whole slowmo period", Discord).
     */
    public static final class Drag {
        /** The slowest a dragged voice plays: below this, words turn to rumble. */
        public static final double FLOOR = .45;
        /** At most thirty seconds of speech wait to be played: more than any slowed time lasts. */
        public static final int BACKLOG = 48_000 * 30;
        static final int RING = 48_000 * 2 / 5;
        /** How long the waiting speech takes to fade when time runs again for the speaker: 60 ms, so it never clicks. */
        public static final int FADE = 48_000 * 3 / 50;
        /** The speech waiting, by absolute sample index modulo its length; it starts small and doubles as speech piles up. */
        private short[] input = new short[1 << 16];
        private final float[] echo = new float[16_384];
        private long written, out, began;
        private double read;
        private int ringing, fading = -1;
        private float low;

        /** Speech just heard; dropped once the backlog is full or the voice is fading out. Returns whether it was kept. */
        public boolean feed(short[] pcm) {
            if (pcm == null || pcm.length == 0) return true;
            if (fading >= 0 || queued() + pcm.length > BACKLOG) return false;
            // Speaking again after the voice fell silent: ease in afresh, as at the very start.
            if (!playing()) began = out;
            room(written + pcm.length - (long) read + 2);
            int mask = input.length - 1;
            for (short sample : pcm) input[(int) (written++ & mask)] = sample;
            ringing = RING;
            return true;
        }

        /** Grows the store (doubling) until {@code need} samples fit, keeping every one not yet played where it was. */
        private void room(long need) {
            if (need <= input.length) return;
            int size = input.length;
            while (size < need) size <<= 1;
            short[] grown = new short[size];
            for (long i = Math.max(0, (long) read); i < written; i++) grown[(int) (i & (size - 1))] = input[(int) (i & (input.length - 1))];
            input = grown;
        }

        /** Time runs again for the speaker: what still waits is let go, fading out over {@link #FADE}. */
        public void release() { if (fading < 0) fading = FADE; }

        /** Samples of speech still waiting to be played. */
        public long queued() { return Math.max(0, written - 1 - (long) read); }

        /** Whether anything is left to play: speech waiting, or reverb still ringing, and not yet faded out. */
        public boolean playing() { return fading != 0 && (queued() > 0 || ringing > 0); }

        /** The next 20 ms, or {@code null} once speech and reverb are both done. */
        public short[] frame(double speed) {
            if (!playing()) return null;
            speed = Math.clamp(speed, FLOOR, 1);
            int mask = input.length - 1;
            short[] result = new short[FRAME];
            for (int i = 0; i < FRAME; i++) {
                long index = (long) read;
                float dry = 0;
                if (index + 1 < written) {
                    float fraction = (float) (read - index);
                    dry = (input[(int) (index & mask)] * (1 - fraction) + input[(int) ((index + 1) & mask)] * fraction) / 32768F;
                    read += speed;
                } else if (ringing > 0) ringing--;
                // Slowed speech is darker as well as lower: a gentle one-pole low-pass.
                low += (dry - low) * .55F;
                int at = (int) (out & 16_383);
                float reflected = echo[(at - 3_119) & 16_383] * .38F + echo[(at - 5_407) & 16_383] * .27F
                        + echo[(at - 8_221) & 16_383] * .18F;
                echo[at] = low + reflected * .5F;
                // Ease in from the first sample, out over the last 50 ms of the ring, and down to nothing when let go.
                double edge = Math.min(1, (out - began) / 240D) * (queued() > 0 ? 1 : Math.min(1, ringing / 2400D));
                if (fading >= 0) { edge *= fading / (double) FADE; if (fading > 0) fading--; }
                result[i] = (short) Math.round(Math.tanh((low * .85 + reflected * .4) * edge) * 32767);
                out++;
            }
            return result;
        }
    }
}

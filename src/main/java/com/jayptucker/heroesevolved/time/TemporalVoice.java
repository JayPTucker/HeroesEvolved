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
     * it plays, so what waits is capped at {@link #BACKLOG} samples of input; more is dropped until it catches up. Once
     * the speech runs out, the reverb rings for {@link #RING} samples and the voice ends in silence. One per stream; not
     * thread-safe.
     */
    public static final class Drag {
        /** The slowest a dragged voice plays: below this, words turn to rumble. */
        public static final double FLOOR = .45;
        /** At most two seconds of speech wait to be played. */
        public static final int BACKLOG = 48_000 * 2;
        static final int RING = 48_000 * 2 / 5;
        private static final int SIZE = 1 << 17, MASK = SIZE - 1;
        private final float[] input = new float[SIZE];
        private final float[] echo = new float[16_384];
        private long written, out;
        private double read;
        private int ringing;
        private float low;

        /** Speech just heard; dropped if the backlog is full. Returns whether it was kept. */
        public boolean feed(short[] pcm) {
            if (pcm == null || pcm.length == 0) return true;
            if (queued() + pcm.length > BACKLOG) return false;
            for (short sample : pcm) input[(int) (written++ & MASK)] = sample / 32768F;
            ringing = RING;
            return true;
        }

        /** Samples of speech still waiting to be played. */
        public long queued() { return Math.max(0, written - 1 - (long) read); }

        /** Whether anything is left to play: speech waiting, or reverb still ringing. */
        public boolean playing() { return queued() > 0 || ringing > 0; }

        /** The next 20 ms, or {@code null} once speech and reverb are both done. */
        public short[] frame(double speed) {
            if (!playing()) return null;
            speed = Math.clamp(speed, FLOOR, 1);
            short[] result = new short[FRAME];
            for (int i = 0; i < FRAME; i++) {
                long index = (long) read;
                float dry = 0;
                if (index + 1 < written) {
                    float fraction = (float) (read - index);
                    dry = input[(int) (index & MASK)] * (1 - fraction) + input[(int) ((index + 1) & MASK)] * fraction;
                    read += speed;
                } else if (ringing > 0) ringing--;
                // Slowed speech is darker as well as lower: a gentle one-pole low-pass.
                low += (dry - low) * .55F;
                int at = (int) (out & 16_383);
                float reflected = echo[(at - 3_119) & 16_383] * .38F + echo[(at - 5_407) & 16_383] * .27F
                        + echo[(at - 8_221) & 16_383] * .18F;
                echo[at] = low + reflected * .5F;
                // Ease in from the first sample, and out over the last 50 ms of the ring, so it never clicks.
                double edge = Math.min(1, out / 240D) * (queued() > 0 ? 1 : Math.min(1, ringing / 2400D));
                result[i] = (short) Math.round(Math.tanh((low * .85 + reflected * .4) * edge) * 32767);
                out++;
            }
            return result;
        }
    }
}

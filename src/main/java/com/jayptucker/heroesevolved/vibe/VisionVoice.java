package com.jayptucker.heroesevolved.vibe;

/**
 * What a voice sounds like to a viber watching it in a vision: the words stay clear and undistorted, but a little
 * removed, as if heard from inside a memory. The hiss and boom are softened away, a faint airy hall hangs behind
 * every word, and the level swells and settles very slowly. One per speaker and listener, because the hall carries
 * from one 20 ms frame to the next. Pure arithmetic on 48 kHz mono samples, so it can be tested without the voice
 * chat ({@code telepathy/MindVoice} decodes, calls {@link #process} and encodes again).
 */
public final class VisionVoice {
    private static final int RATE = 48_000, SIZE = 16384, MASK = SIZE - 1;
    /** The hall's reflections (41, 67, 97, 149 and 211 ms back) and how much of them comes round again. */
    private static final int[] TAPS = {1968, 3216, 4656, 7152, 10128};
    private static final float[] GAINS = {.26F, .21F, .17F, .13F, .1F};
    private static final float FEEDBACK = .38F, DRY = .82F, WET = .5F;
    /** A silence this long (nanoseconds) clears the hall, so a new sentence doesn't start in the last one's tail. */
    private static final long GAP = 500_000_000L;

    private final float[] line = new float[SIZE];
    private int write;
    private double swell;
    private float low, lowSecond, high, highPrevious;
    private long last = Long.MIN_VALUE / 2;

    /** Turns one frame (in place) into the voice as a vision hears it; {@code nanos} is when it arrived. */
    public void process(short[] pcm, long nanos) {
        if (nanos - last > GAP) reset();
        last = nanos;
        for (int i = 0; i < pcm.length; i++) {
            float dry = pcm[i] / 32768F;
            // Soften it: a gentle high-pass near 120 Hz, then two poles of low-pass near 4.5 kHz.
            float hp = .984F * (high + dry - highPrevious);
            highPrevious = dry;
            high = hp;
            low += .44F * (hp - low);
            lowSecond += .44F * (low - lowSecond);
            float x = lowSecond;
            float hall = 0;
            for (int t = 0; t < TAPS.length; t++) hall += GAINS[t] * line[(write - TAPS[t]) & MASK];
            line[write] = x + hall * FEEDBACK;
            // A slow swell, a few percent, so it never sounds quite like the room you're in.
            swell += 2 * Math.PI * .35 / RATE;
            float wet = (DRY * x + WET * hall) * (float) (1 + .05 * Math.sin(swell));
            // A soft limit, so the hall never clips.
            pcm[i] = (short) Math.round(Math.tanh(wet * 1.05F) * 32767);
            write = (write + 1) & MASK;
        }
        if (swell > 2 * Math.PI) swell -= 2 * Math.PI;
    }

    private void reset() {
        java.util.Arrays.fill(line, 0);
        low = lowSecond = high = highPrevious = 0;
    }
}

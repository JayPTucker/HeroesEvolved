package com.jayptucker.heroesevolved.client.sound;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;

import java.util.Random;

/**
 * The ground rumbling under a meteor that is coming down near you (December 2026, the user: like the grocery store's wave
 * on the Last Day, {@link WaveRumble}): a deep swell and the low grind of the ground, with the roar of air on top and
 * debris rattling as it nears. One plays at a time, for whichever meteor is loudest here ({@code client/ClientMeteors});
 * its loudness is the channel's volume, set every tick from {@code MeteorGeometry.rumbleLoud}, and how near the landing
 * is ({@link #update}'s {@code nearness}) brightens it as it renders. Made on the fly, as texture under the score.
 */
public final class MeteorRumble extends PcmStream {
    private static final int RATE = 44100;
    /** Ticks to wait before starting one again after it would not start (streaming channels are few). */
    private static final int RETRY = 40;

    private static volatile float nearness;
    private static SynthSound playing;
    private static long nextTry;

    private final Dsp.Noise noise = new Dsp.Noise(0x3E7E0A1L);
    private final Dsp.Wander sway = new Dsp.Wander(RATE, 1.8F, 3);
    private final Dsp.LowPass ground = new Dsp.LowPass(RATE, 60), ground2 = new Dsp.LowPass(RATE, 60);
    private final Dsp.Biquad roar = Dsp.Biquad.bandPass(RATE, 280, 0.6F), hiss = Dsp.Biquad.bandPass(RATE, 900, 0.8F),
            rattle = Dsp.Biquad.bandPass(RATE, 2200, 2.5F);
    private final Random random = new Random(1400);
    private double phase;
    private float click, near;
    private int at;

    private MeteorRumble() { super(RATE, 2); }

    /**
     * Rumbles at {@code volume} (0 to 1) with its landing {@code nearness} of the way here (0 to 1); called every client
     * tick. At no volume it fades out and stops.
     */
    public static void update(float volume, float nearness, long now) {
        MeteorRumble.nearness = Math.max(0, Math.min(1, nearness));
        Minecraft mc = Minecraft.getInstance();
        if (volume <= 0.003F) { stop(10); return; }
        if (playing != null && !mc.getSoundManager().isActive(playing) && now >= nextTry) playing = null;
        if (playing == null) {
            if (now < nextTry) return;
            nextTry = now + RETRY;
            playing = new SynthSound(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "meteor_rumble"),
                    "subtitles.heroesevolved.meteor_rumble", SoundSource.WEATHER, MeteorRumble::new);
            playing.set(Math.min(1, volume), 1);
            mc.getSoundManager().play(playing);
        }
        playing.set(Math.min(1, volume), 1);
    }

    /** Fades it out over {@code ticks}. */
    public static void stop(int ticks) {
        if (playing == null) return;
        if (ticks <= 0) playing.end(); else playing.fadeOut(ticks);
        playing = null;
        nextTry = 0;
    }

    /** Whether it is playing (previews). */
    public static boolean playing() { return playing != null; }

    @Override protected int render(float[] out, int frames) {
        for (int i = 0; i < frames; i++) {
            // Eased toward how near the landing is, so a jump between ticks never clicks.
            near += (nearness - near) * 0.00005F;
            float p = near;
            // The swell under everything: deep, rising a little in pitch as it nears, wavering.
            phase += (30 + 18 * p) / RATE;
            float sub = (float) Math.sin(phase * Dsp.TAU) * (0.7F + 0.3F * sway.next());
            float n = noise.next();
            float low = ground2.run(ground.run(n)) * 6;
            // The roar of air on top, coming in as it nears.
            float air = roar.run(n) * 1.3F * p * p + hiss.run(noise.next()) * 0.45F * p * p * p;
            // Debris: clicks and rattles, more of them as it nears.
            if (random.nextFloat() < 0.0007F * p * p) click = 0.5F + 0.5F * random.nextFloat();
            click *= 0.9965F;
            float debris = rattle.run(click * noise.next()) * 1.3F * p;
            float mix = sub * 0.55F + low * 0.6F + air * 0.9F + debris;
            float fade = Dsp.ramp(at, 0, RATE * 0.4F);
            float sample = Dsp.soft(mix * fade * 0.85F);
            out[2 * i] = sample;
            out[2 * i + 1] = sample;
            at = Math.min(at + 1, RATE);
        }
        return frames;
    }
}

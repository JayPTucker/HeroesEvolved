package com.jayptucker.heroesevolved.client.sound;

import com.jayptucker.heroesevolved.HeroesEvolved;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.sounds.JOrbisAudioStream;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.phys.Vec3;

import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;

/**
 * The people of the city when the sirens start, in two layers.
 *
 * <p>All around: a crowd panicking in every street, made on the fly from the CC0 crowd recording
 * (sounds/intro/crowd_panic*.ogg). Overlapping pieces of it, each at its own pitch, distance and
 * direction, so it is dense, wide, and never repeats. Before the sirens, while the light is still
 * new ({@link #distant}), the same crowd far off and muffled, with a scream carrying now and then.
 *
 * <p>Close by: single voices, each riding one of the people running past, so they sweep by and
 * fall away behind as they flee. A voice screams two to four times with breaths between, every
 * scream from the same performer: clean CC0 recordings of one person each (audio/panic/VOICE_N.ogg,
 * cut by tools/prepare-screams.py), so a runner never changes voice between screams. Each runner
 * keeps one voice, with a little of their own pitch and a touch of Doppler.
 */
public final class PanicSounds {
    private static final int MAX_VOICES = 3;
    private static final float VOICE_REACH = 36;

    /** Every scream by voice (one performer each), all of them together, and the crowd. */
    private record Clips(Map<String, List<float[]>> voices, List<float[]> screams, int screamRate, List<float[]> crowd,
                         int crowdRate) {}

    private static volatile Clips clips;
    private static boolean loading;
    private static SynthSound bed;
    private static final List<RunnerVoice> VOICES = new ArrayList<>();
    private static final Map<Integer, Long> LAST_VOICED = new HashMap<>();
    private static boolean panicking, detonated, muffled, far;
    private static long since, nextVoice;
    private static final Random RANDOM = new Random();

    private PanicSounds() {}

    /** Reads the recordings off the main thread, ahead of when they are needed. */
    public static void preload() {
        if (clips != null || loading) return;
        loading = true;
        ResourceManager resources = Minecraft.getInstance().getResourceManager();
        CompletableFuture.runAsync(() -> {
            try {
                clips = load(resources);
            } catch (IOException | RuntimeException e) {
                HeroesEvolved.LOGGER.error("Could not load the panic recordings", e);
            }
        }, Util.backgroundExecutor()).whenComplete((done, error) -> loading = false);
    }

    /** The sirens: the crowd rises all around and people start screaming as they run. */
    public static void panic(long now) {
        preload();
        panicking = true;
        detonated = far = false;
        since = now;
        nextVoice = now + 16;
    }

    /**
     * Something has happened up the avenue, and the city is only beginning to scream: the crowd far off and muffled, as
     * heard through a shop's walls, with a scream carrying now and then. No voices close by. The sirens' {@link #panic}
     * takes over from it.
     */
    public static void distant(long now) {
        if (panicking) return;
        preload();
        panicking = far = true;
        detonated = false;
        since = now;
    }

    /**
     * The flash: the crowd's scream peaks, and only the nearest voice goes on. Minecraft streams on
     * about eight channels and frees a stopped one only on its next tick, so this makes room now
     * for the blast half a second later.
     */
    public static void detonate() {
        detonated = true;
        VOICES.sort(Comparator.comparingDouble(RunnerVoice::distance));
        while (VOICES.size() > 1) Minecraft.getInstance().getSoundManager().stop(VOICES.removeLast());
    }

    /**
     * Heard through rock and a steel lid (the Last Day's safe house and pods): only the crowd, far off and quiet, and no
     * single voices.
     */
    public static void muffle(boolean muffle) {
        muffled = muffle;
        if (muffle) {
            for (RunnerVoice voice : VOICES) Minecraft.getInstance().getSoundManager().stop(voice);
            VOICES.clear();
        }
    }

    public static void stop() {
        panicking = detonated = muffled = far = false;
        if (bed != null) Minecraft.getInstance().getSoundManager().stop(bed);
        bed = null;
        for (RunnerVoice voice : VOICES) Minecraft.getInstance().getSoundManager().stop(voice);
        VOICES.clear();
        LAST_VOICED.clear();
    }

    /** Every client tick while the vision runs. */
    public static void tick(Minecraft mc) {
        if (!panicking || mc.level == null || mc.player == null) return;
        Clips ready = clips;
        if (ready == null) return;
        long now = mc.level.getGameTime();
        if (bed == null) {
            bed = new SynthSound(id("panic_crowd"), "subtitles.heroesevolved.crowd_panic", SoundSource.AMBIENT,
                    () -> new Crowd(ready.crowd, ready.crowdRate, ready.screams, ready.screamRate));
            bed.set(0, 1);
            mc.getSoundManager().play(bed);
        }
        // Far off before the sirens; fades in over three seconds as they wind up; louder still once the light falls.
        float target = muffled ? 0.09F : detonated ? 0.5F : far ? Math.min(0.22F, (now - since) / 80F * 0.22F)
                : Math.min(0.32F, (now - since) / 60F * 0.32F);
        bed.set(bed.volume() + Mth.clamp(target - bed.volume(), -0.02F, 0.04F), 1);
        Crowd.far = far;

        VOICES.removeIf(voice -> !mc.getSoundManager().isActive(voice));
        if (!detonated && !muffled && !far) voice(mc, ready, now, mc.player.getBoundingBox().inflate(28, 10, 28));
    }

    /**
     * A village running from a meltdown: the same single voices as Odessa's streets, riding villagers who run near
     * {@code from}, but no crowd all around (a village is a few people, not a city). Called every client tick while a
     * meltdown is near.
     */
    public static void village(Minecraft mc, Vec3 from) {
        if (panicking || mc.level == null || mc.player == null) return;
        preload();
        Clips ready = clips;
        if (ready == null) return;
        voice(mc, ready, mc.level.getGameTime(), new net.minecraft.world.phys.AABB(from, from).inflate(24, 10, 24));
    }

    /** One more runner screaming, if there is room and it is time. */
    private static void voice(Minecraft mc, Clips ready, long now, net.minecraft.world.phys.AABB where) {
        VOICES.removeIf(voice -> !mc.getSoundManager().isActive(voice));
        if (VOICES.size() >= MAX_VOICES || now < nextVoice || ready.screams.isEmpty()) return;
        Villager runner = runner(mc, now, where);
        if (runner != null) {
            LAST_VOICED.put(runner.getId(), now);
            // Their own voice, always the same one for the same person; a child running calls in a child's voice.
            List<String> names = new ArrayList<>(ready.voices.keySet());
            names.remove("k1");
            String name = runner.isBaby() && ready.voices.containsKey("k1") ? "k1"
                    : names.get(Math.floorMod(runner.getUUID().hashCode() * 31 + 7, names.size()));
            List<float[]> theirs = ready.voices.get(name);
            float person = 0.95F + Math.floorMod(runner.getUUID().hashCode(), 11) * 0.01F;
            long seed = RANDOM.nextLong();
            RunnerVoice voice = new RunnerVoice(runner, person, () -> new Voice(theirs, ready.screamRate, new Random(seed)));
            VOICES.add(voice);
            mc.getSoundManager().play(voice);
        }
        nextVoice = now + 12 + RANDOM.nextInt(22);
    }

    /** Someone running in {@code where} who has not screamed for a while, among the few closest to you. */
    private static Villager runner(Minecraft mc, long now, net.minecraft.world.phys.AABB where) {
        List<Villager> near = mc.level.getEntitiesOfClass(Villager.class, where,
                v -> v.isAlive() && v.position().subtract(v.xo, v.yo, v.zo).horizontalDistanceSqr() > 0.05 * 0.05
                        && now - LAST_VOICED.getOrDefault(v.getId(), -1000L) > 120
                        && VOICES.stream().noneMatch(voice -> voice.runner == v));
        if (near.isEmpty()) return null;
        near.sort(Comparator.comparingDouble(v -> v.distanceToSqr(mc.player)));
        return near.get(RANDOM.nextInt(Math.min(4, near.size())));
    }

    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, path); }

    // ------------------------------------------------------------------
    // The recordings
    // ------------------------------------------------------------------

    private static Clips load(ResourceManager resources) throws IOException {
        Map<String, List<float[]>> voices = new TreeMap<>();
        List<float[]> screams = new ArrayList<>();
        int screamRate = 44100;
        Map<ResourceLocation, Resource> found = new TreeMap<>(resources.listResources("audio/panic",
                location -> location.getNamespace().equals(HeroesEvolved.MOD_ID) && location.getPath().endsWith(".ogg")));
        for (Map.Entry<ResourceLocation, Resource> entry : found.entrySet()) {
            String file = entry.getKey().getPath().substring(entry.getKey().getPath().lastIndexOf('/') + 1);
            float[] samples = ogg(entry.getValue());
            String voice = file.substring(0, Math.max(1, file.indexOf('_')));
            voices.computeIfAbsent(voice, k -> new ArrayList<>()).add(samples);
            screams.add(samples);
        }
        List<float[]> crowd = new ArrayList<>();
        int crowdRate = 44100;
        for (String name : new String[] {"crowd_panic", "crowd_panic_2", "crowd_panic_3"}) {
            try (InputStream in = resources.open(id("sounds/intro/" + name + ".ogg")); JOrbisAudioStream ogg = new JOrbisAudioStream(in)) {
                int channels = ogg.getFormat().getChannels();
                crowdRate = (int) ogg.getFormat().getSampleRate();
                FloatArrayList samples = new FloatArrayList();
                while (ogg.readChunk(samples::add)) { }
                float[] mono = new float[samples.size() / channels];
                for (int i = 0; i < mono.length; i++) {
                    float sum = 0;
                    for (int c = 0; c < channels; c++) sum += samples.getFloat(i * channels + c);
                    mono[i] = sum / channels;
                }
                crowd.add(mono);
            }
        }
        return new Clips(voices, List.copyOf(screams), screamRate, List.copyOf(crowd), crowdRate);
    }

    /** A mono Ogg Vorbis file, as samples (the panic's own cuts are all 44.1 kHz). */
    private static float[] ogg(Resource resource) throws IOException {
        try (InputStream in = resource.open(); JOrbisAudioStream ogg = new JOrbisAudioStream(in)) {
            int channels = ogg.getFormat().getChannels();
            FloatArrayList samples = new FloatArrayList();
            while (ogg.readChunk(samples::add)) { }
            float[] mono = new float[samples.size() / channels];
            for (int i = 0; i < mono.length; i++) {
                float sum = 0;
                for (int c = 0; c < channels; c++) sum += samples.getFloat(i * channels + c);
                mono[i] = sum / channels;
            }
            return mono;
        }
    }


    // ------------------------------------------------------------------
    // The crowd all around
    // ------------------------------------------------------------------

    /** Overlapping pieces of the crowd recording, each its own distance, direction and pitch. */
    static final class Crowd extends PcmStream {
        private static final int RATE = 44100;
        private final List<float[]> clips, screams;
        private final float step, screamStep;
        private final Grain[] grains = new Grain[8];
        /** Heard from far off (before the sirens): every grain distant and dull, a lone scream carrying now and then. */
        static volatile boolean far;
        private final Random random = new Random();
        private final Dsp.Reverb streets = new Dsp.Reverb(RATE, 1.4F, 2.2F, 0.45F);
        private final Dsp.Biquad lowCutLeft = Dsp.Biquad.highPass(RATE, 140, 0.7F), lowCutRight = Dsp.Biquad.highPass(RATE, 140, 0.7F);
        private final float[] wet = new float[2];
        private int untilNext;

        Crowd(List<float[]> clips, int clipRate, List<float[]> screams, int screamRate) {
            super(RATE, 2);
            this.clips = clips;
            this.step = clipRate / (float) RATE;
            this.screams = screams;
            this.screamStep = screamRate / (float) RATE;
        }

        @Override protected int render(float[] out, int frames) {
            for (int i = 0; i < frames; i++) {
                if (--untilNext <= 0) {
                    spawn();
                    untilNext = (int) (RATE * (0.18F + 0.35F * random.nextFloat()));
                }
                float left = 0, right = 0, send = 0;
                for (int g = 0; g < grains.length; g++) {
                    Grain grain = grains[g];
                    if (grain == null) continue;
                    float s = grain.next();
                    if (grain.done()) grains[g] = null;
                    left += s * grain.left;
                    right += s * grain.right;
                    send += s * grain.send;
                }
                streets.run(send, wet);
                out[2 * i] = Dsp.soft(lowCutLeft.run(left + wet[0] * 0.6F));
                out[2 * i + 1] = Dsp.soft(lowCutRight.run(right + wet[1] * 0.6F));
            }
            return frames;
        }

        private void spawn() {
            int slot = -1;
            for (int g = 0; g < grains.length; g++) if (grains[g] == null) { slot = g; break; }
            if (slot < 0 || clips.isEmpty()) return;
            float pan = random.nextFloat() * 1.8F - 0.9F;
            // A single scream, far up the street, now and then: whole, dull with distance, mostly reverb.
            if (!screams.isEmpty() && random.nextFloat() < (Crowd.far ? 0.22F : 0.1F)) {
                float[] scream = screams.get(random.nextInt(screams.size()));
                float rate = screamStep * (0.94F + 0.1F * random.nextFloat());
                int length = (int) ((scream.length - 2) / rate);
                grains[slot] = new Grain(scream, 0, rate, length, 0.32F + 0.2F * random.nextFloat(),
                        Crowd.far ? 900 + 600 * random.nextFloat() : 1600 + 1400 * random.nextFloat(), 0.9F, pan);
                return;
            }
            float[] clip = clips.get(random.nextInt(clips.size()));
            float rate = step * (0.9F + 0.18F * random.nextFloat());
            int length = (int) (RATE * (1.6F + 1.6F * random.nextFloat()));
            length = Math.min(length, (int) ((clip.length - 2) / rate * 0.95F));
            if (length < RATE / 4) return;
            double start = random.nextFloat() * (clip.length - 2 - length * rate);
            boolean far = Crowd.far || random.nextFloat() < 0.65F;
            if (Crowd.far) {
                grains[slot] = new Grain(clip, start, rate, length, 0.3F + 0.2F * random.nextFloat(), 700 + 700 * random.nextFloat(), 0.95F, pan);
                return;
            }

            grains[slot] = new Grain(clip, start, rate, length,
                    far ? 0.35F + 0.25F * random.nextFloat() : 0.6F + 0.3F * random.nextFloat(),
                    far ? 1800 + 1200 * random.nextFloat() : 4500 + 2500 * random.nextFloat(),
                    far ? 0.8F : 0.35F, pan);
        }

        private static final class Grain {
            final float[] clip;
            final float rate, gain, left, right, send;
            final int length;
            final Dsp.LowPass distance;
            double position;
            int age;

            Grain(float[] clip, double start, float rate, int length, float gain, float cutoff, float send, float pan) {
                this.clip = clip;
                this.position = start;
                this.rate = rate;
                this.length = length;
                this.gain = gain;
                this.send = send;
                this.left = (float) Math.cos((pan + 1) * Math.PI / 4);
                this.right = (float) Math.sin((pan + 1) * Math.PI / 4);
                distance = new Dsp.LowPass(RATE, cutoff);
            }

            float next() {
                int i = (int) position;
                float f = (float) (position - i);
                float s = clip[i] + (clip[i + 1] - clip[i]) * f;
                position += rate;
                float u = age++ / (float) length;
                float envelope = Dsp.ramp(u, 0, 0.3F) * (1 - Dsp.ramp(u, 0.7F, 1));
                return distance.run(s) * envelope * gain;
            }

            boolean done() { return age >= length; }
        }
    }

    // ------------------------------------------------------------------
    // Heard while knocked senseless
    // ------------------------------------------------------------------

    /**
     * The screaming as someone knocked out cold by the Last Day's wave hears it, for {@code holdTicks} and then fading
     * as they come to (two seconds more): the crowd and single screams from the same recordings, slowed and wavering,
     * smeared, under water, swelling and sinking with their pulse. On the master channel, so the ringing's muffling
     * ({@code mixin/SoundEngineDuckMixin}) leaves it alone. Null if the recordings aren't read yet.
     */
    public static SynthSound dazed(int holdTicks) {
        preload();
        Clips ready = clips;
        if (ready == null) return null;
        SynthSound sound = new SynthSound(id("panic_dazed"), "subtitles.heroesevolved.crowd_panic", SoundSource.MASTER,
                () -> new Dazed(ready, holdTicks));
        sound.set(0.85F, 1);
        return sound;
    }

    /** Slowed, wavering, muffled screams over a smeared crowd, pulsing like a heartbeat. */
    static final class Dazed extends PcmStream {
        private static final int RATE = 44100;
        private final Clips clips;
        private final float crowdStep, screamStep;
        private final double[] position = new double[6];
        private final float[][] source = new float[6][];
        private final float[] rate = new float[6], gain = new float[6], left = new float[6], right = new float[6];
        private final int[] age = new int[6], length = new int[6];
        private final Random random = new Random();
        private final Dsp.Wander wow = new Dsp.Wander(RATE, 0.6F, 7), murk = new Dsp.Wander(RATE, 0.35F, 11);
        private final Dsp.LowPass lowLeft = new Dsp.LowPass(RATE, 800), lowRight = new Dsp.LowPass(RATE, 800);
        private final Dsp.Reverb room = new Dsp.Reverb(RATE, 1.8F, 3.2F, 0.6F);
        private final float[] wet = new float[2];
        private final int hold, total;
        private int at, untilNext;

        Dazed(Clips clips, int holdTicks) {
            super(RATE, 2);
            this.clips = clips;
            crowdStep = clips.crowdRate / (float) RATE;
            screamStep = clips.screamRate / (float) RATE;
            hold = holdTicks * RATE / 20;
            total = hold + 2 * RATE;
        }

        @Override protected int render(float[] out, int frames) {
            for (int i = 0; i < frames; i++) {
                if (at >= total) return i;
                if (--untilNext <= 0) {
                    spawn();
                    untilNext = (int) (RATE * (0.15F + 0.3F * random.nextFloat()));
                }
                // Everything slowed to about two thirds, and wavering as the head swims.
                float warp = 0.62F + 0.07F * wow.next();
                float l = 0, r = 0, send = 0;
                for (int g = 0; g < source.length; g++) {
                    float[] clip = source[g];
                    if (clip == null) continue;
                    int k = (int) position[g];
                    if (k + 1 >= clip.length || age[g] >= length[g]) { source[g] = null; continue; }
                    float f = (float) (position[g] - k);
                    float sample = clip[k] + (clip[k + 1] - clip[k]) * f;
                    position[g] += rate[g] * warp;
                    float u = age[g]++ / (float) length[g];
                    float v = sample * gain[g] * Dsp.ramp(u, 0, 0.25F) * (1 - Dsp.ramp(u, 0.7F, 1));
                    l += v * left[g];
                    r += v * right[g];
                    send += v;
                }
                // Under water: the top of every sound gone, how much drifting.
                float cutoff = 620 + 300 * murk.next();
                lowLeft.set(cutoff);
                lowRight.set(cutoff);
                room.run(send * 0.5F, wet);
                // The pulse: a double thump at seventy a minute, everything swelling with it.
                float beat = (at / (float) RATE * 1.17F) % 1F;
                float thump = (float) Math.exp(-beat * 10) + (beat > 0.17F ? 0.6F * (float) Math.exp(-(beat - 0.17F) * 10) : 0);
                float pulse = 0.5F + 0.5F * Math.min(1, thump);
                float envelope = Dsp.ramp(at, 0, RATE * 0.3F) * (1 - Dsp.ramp(at, hold, total));
                out[2 * i] = Dsp.soft(lowLeft.run(l + wet[0] * 0.8F) * pulse * envelope * 1.6F);
                out[2 * i + 1] = Dsp.soft(lowRight.run(r + wet[1] * 0.8F) * pulse * envelope * 1.6F);
                at++;
            }
            return frames;
        }

        /** Another stretch of the crowd, or one scream, somewhere off to the side. */
        private void spawn() {
            int slot = -1;
            for (int g = 0; g < source.length; g++) if (source[g] == null) { slot = g; break; }
            if (slot < 0) return;
            boolean scream = !clips.screams.isEmpty() && (clips.crowd.isEmpty() || random.nextFloat() < 0.45F);
            List<float[]> from = scream ? clips.screams : clips.crowd;
            if (from.isEmpty()) return;
            float[] clip = from.get(random.nextInt(from.size()));
            float step = (scream ? screamStep : crowdStep) * (0.9F + 0.2F * random.nextFloat());
            int len = scream ? (int) ((clip.length - 2) / (step * 0.7F)) : (int) (RATE * (1.4F + 1.4F * random.nextFloat()));
            len = Math.min(len, (int) ((clip.length - 2) / (step * 0.7F) * 0.95F));
            if (len < RATE / 5) return;
            double start = scream ? 0 : random.nextFloat() * Math.max(0, clip.length - 2 - len * step * 0.7F);
            float pan = random.nextFloat() * 1.6F - 0.8F;
            source[slot] = clip;
            position[slot] = start;
            rate[slot] = step;
            gain[slot] = scream ? 0.5F + 0.25F * random.nextFloat() : 0.45F + 0.2F * random.nextFloat();
            left[slot] = (float) Math.cos((pan + 1) * Math.PI / 4);
            right[slot] = (float) Math.sin((pan + 1) * Math.PI / 4);
            age[slot] = 0;
            length[slot] = len;
        }
    }

    // ------------------------------------------------------------------
    // One person running
    // ------------------------------------------------------------------

    /** Two to four screams from one person, with breaths between, written out in full up front. */
    static final class Voice extends PcmStream {
        private final float[] track;
        private int at;

        Voice(List<float[]> screams, int rate, Random random) {
            super(rate, 1);
            List<Integer> order = new ArrayList<>();
            for (int i = 0; i < screams.size(); i++) order.add(i);
            java.util.Collections.shuffle(order, random);
            int count = 2 + random.nextInt(3);
            float level = 0.62F + 0.12F * random.nextFloat();
            FloatArrayList out = new FloatArrayList();
            pad(out, (int) (rate * (0.05F + 0.3F * random.nextFloat())));
            for (int k = 0; k < count; k++) {
                float[] scream = screams.get(order.get(k % order.size()));
                // Out of breath: later screams are sometimes cut short, with a fade so it never clicks.
                int keep = Math.max(Math.min(scream.length, (int) (0.3F * rate)), (int) (scream.length * (0.7F + 0.3F * random.nextFloat())));
                int fade = Math.min(keep, (int) (0.08F * rate));
                float gain = level * (0.85F + 0.15F * random.nextFloat());
                for (int i = 0; i < keep; i++) {
                    float tail = i < keep - fade || keep == scream.length ? 1 : (keep - i) / (float) fade;
                    out.add(scream[i] * gain * tail);
                }
                if (k < count - 1) pad(out, (int) (rate * (0.25F + 0.75F * random.nextFloat())));
            }
            track = out.toFloatArray();
        }

        private static void pad(FloatArrayList out, int samples) { for (int i = 0; i < samples; i++) out.add(0); }

        @Override protected int render(float[] out, int frames) {
            int made = Math.min(frames, track.length - at);
            System.arraycopy(track, at, out, 0, Math.max(0, made));
            at += Math.max(0, made);
            return made;
        }
    }

    /** A voice heard from wherever its runner is now, fading out if they are gone. */
    private static final class RunnerVoice extends SynthSound {
        final Entity runner;
        private final float person;
        private double lastDistance = -1;
        private boolean fading;

        RunnerVoice(Entity runner, float person, java.util.function.Supplier<PcmStream> stream) {
            super(id("panic_scream"), "subtitles.heroesevolved.panic_scream", SoundSource.NEUTRAL, stream);
            at(runner.getX(), runner.getEyeY(), runner.getZ(), VOICE_REACH);
            this.runner = runner;
            this.person = person;
            pitch = person;
        }

        double distance() { return lastDistance < 0 ? Double.MAX_VALUE : lastDistance; }

        @Override public void tick() {
            Minecraft mc = Minecraft.getInstance();
            if (fading || runner.isRemoved() || mc.level == null || runner.level() != mc.level) {
                fading = true;
                volume *= 0.5F;
                if (volume < 0.03F) stop();
                return;
            }
            x = runner.getX(); y = runner.getEyeY(); z = runner.getZ();
            double d = mc.gameRenderer.getMainCamera().getPosition().distanceTo(new Vec3(x, y, z));
            // Doppler: a little higher coming, a little lower going (blocks a tick to metres a second).
            if (lastDistance >= 0) pitch = person * (float) Mth.clamp(343 / (343 + (d - lastDistance) * 20), 0.97, 1.03);
            lastDistance = d;
        }
    }
}

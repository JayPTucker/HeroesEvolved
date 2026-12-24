package com.jayptucker.heroesevolved.client.effects.intro;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.sound.BunkerAlarm;
import com.jayptucker.heroesevolved.client.sound.CitySiren;
import com.jayptucker.heroesevolved.client.sound.PanicSounds;
import com.jayptucker.heroesevolved.client.sound.SynthSound;
import com.jayptucker.heroesevolved.gui.TimeIntroCaption;
import com.jayptucker.heroesevolved.network.ClientCameraShakeState;
import com.jayptucker.heroesevolved.network.TimeIntroPayload;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.time.intro.IntroBlast;
import com.jayptucker.heroesevolved.time.intro.TimeIntroService;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

import java.util.function.Supplier;

/**
 * Runs the show on the client: cues from the server, the sound of the city's last half-minute, the
 * haze and the light, and when to draw what. In the Time vision, time stops a few blocks from the
 * wave and runs the explosion backwards; on the avenue, runners are simply pulled home.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class IntroDirector {
    private static SynthSound siren;
    private static Loop hum, roar;
    /** The vision's held moment: the low ring of time standing still. */
    private static Loop held;
    private static Loop blast;
    private static boolean rewindHeard;
    private static boolean prologueBlastHeard;

    private IntroDirector() {}

    // The city's rules ask WayBack.fighting on this side too (TimeIntroEvents), so the client's own use of items and
    // blocks in Sylar's fight is predicted as the server allows it. Runs as this subscriber is registered, at load.
    static {
        com.jayptucker.heroesevolved.time.wayback.WayBack.clientFight(IntroScene::fightOn);
        com.jayptucker.heroesevolved.time.wayback.WayBack.clientPast(IntroScene::inMoment);
    }

    public static void cue(int stage) {
        cue(stage, java.util.List.of());
    }

    /** {@code players}: with FREEZE, the entity ids of the visitors whose power stops time, drawn on them as it runs back. */
    public static void cue(int stage, java.util.List<Integer> players) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        long now = mc.level.getGameTime();
        switch (stage) {
            case TimeIntroPayload.CANCEL -> { clear(); TimeIntroCaption.clear(); TimeIntroCaption.clearHint(); }
            case TimeIntroPayload.RETURN -> {
                clear();
                TimeIntroCaption.show(stage);
                instruct("vision_home", 300, JOURNAL);
            }
            case TimeIntroPayload.BUNKER_ALARM -> BunkerAlarm.play(true);
            case TimeIntroPayload.BUNKER_HALL_ALARM -> BunkerAlarm.play(false);
            case TimeIntroPayload.BUNKER_POWER -> BunkerAlarm.stop(true);
            case TimeIntroPayload.BUNKER_QUIET -> BunkerAlarm.stop(false);
            case TimeIntroPayload.ARRIVAL -> {
                clear();
                IntroScene.active = true;
                IntroScene.vision = true;
                IntroScene.arrival = now;
                PanicSounds.preload(); // The sirens start later.
                // Thrown back to Ted's side: minutes before the light.
                TimeIntroCaption.showKey("intro.heroesevolved.earlier");
                instruct("vision_arrival", -1);
            }
            case TimeIntroPayload.GLOW -> {
                if (hum == null) hum = play(new Loop(() -> SoundEvents.BEACON_AMBIENT, SoundSource.AMBIENT, 0.1F, 0.6F));
            }
            case TimeIntroPayload.VISION_SWORD -> {
                // The Last Day's ending, held still the instant Sylar appears.
                clear();
                IntroScene.active = IntroScene.vision = true;
                IntroScene.finale = com.jayptucker.heroesevolved.story.prologue.LastDayFinale.Finale.decode(players, 0);
                IntroScene.still = players.size() > 7 ? players.get(7) / 10F : com.jayptucker.heroesevolved.time.intro.VisionGeometry.STILL;
                held = play(new Loop(() -> SoundEvents.BEACON_AMBIENT, SoundSource.AMBIENT, 0.14F, 0.5F));
                TimeIntroCaption.show(TimeIntroPayload.ARRIVAL);
                instruct("vision_sword", -1);
            }
            case TimeIntroPayload.PAST_HELD -> {
                // The way back (and Vibe's vision of it): the same held frame, only to watch.
                clear();
                IntroScene.active = IntroScene.vision = true;
                IntroScene.watchOnly = true;
                IntroScene.finale = com.jayptucker.heroesevolved.story.prologue.LastDayFinale.Finale.decode(players, 0);
                IntroScene.still = players.size() > 7 ? players.get(7) / 10F : com.jayptucker.heroesevolved.time.intro.VisionGeometry.STILL;
                IntroScene.moment = players.size() > 8 && players.get(8) == 1;
                // A world where Sylar already took Claire: Noah's arms are empty from the start.
                if (players.size() > 9 && players.get(9) == 1) IntroScene.claireGoneAt = now - IntroScene.GONE_BEFORE;
                held = play(new Loop(() -> SoundEvents.BEACON_AMBIENT, SoundSource.AMBIENT, 0.14F, 0.5F));
            }
            // The way back: the sword goes in anyway, and the held film runs on through the thrust.
            case TimeIntroPayload.PAST_STAB -> { if (IntroScene.inMoment()) IntroScene.stabAt = now; }
            // The hold: each slip brings the frozen dust nearer, and it shudders as it comes.
            case TimeIntroPayload.PAST_GRIP -> {
                if (!IntroScene.inMoment() || players.size() < 2) break;
                IntroScene.creptFrom = IntroScene.creep(0);
                IntroScene.crept = players.get(1) / 100F;
                IntroScene.slipAt = players.get(0) > 0 ? now : -1;
            }
            // The hold is lost: time runs, and the blast comes on down the avenue.
            case TimeIntroPayload.PAST_LOST -> { if (IntroScene.inMoment()) IntroScene.lostAt = now; }
            // Sylar wakes in the held frame: the film's own two move again, and only they do (WakeFilm).
            case TimeIntroPayload.PAST_WAKE -> {
                if (!IntroScene.inMoment()) break;
                IntroScene.wakeAt = now;
                WakeFilm.start(now);
            }
            // Sylar's second fight: the real Sylar takes the film's place, and Peter lies where he fell.
            case TimeIntroPayload.PAST_FIGHT -> { if (IntroScene.inMoment()) IntroScene.fightAt = now; }
            // Sylar is gone: the real Peter lies where the film's did, and the film's stands down.
            case TimeIntroPayload.PAST_PETER -> { if (IntroScene.inMoment()) IntroScene.peterAt = now; }
            // Sylar is down to one hit: his fight's music ends (client/sound/WayBackMusic).
            case TimeIntroPayload.PAST_BEATEN -> { if (IntroScene.inMoment()) IntroScene.beatenAt = now; }
            // The player's later self comes back to stop him, and shows him how: its film (ButterflyFilm).
            case TimeIntroPayload.PAST_BUTTERFLY -> { if (IntroScene.inMoment()) ButterflyFilm.start(now, players.isEmpty() ? -1 : players.getFirst()); }
            // Sylar's theft: its film plays (TheftFilm), and at the take she is gone from the hall.
            case TimeIntroPayload.PAST_THEFT -> { if (IntroScene.inMoment()) TheftFilm.start(now); }
            case TimeIntroPayload.PAST_TAKEN -> { if (IntroScene.inMoment()) IntroScene.claireGoneAt = now; }
            case TimeIntroPayload.VISION_GRAB -> {
                // Hands on the sword: time spins back, the held film running backwards under the whirl.
                IntroScene.stillSpun = now;
                VisionSpin.begin(now);
                stop(held); held = null;
                TimeIntroCaption.clearHint();
            }
            case TimeIntroPayload.VISION_REACH -> {
                if (!players.isEmpty()) VisionReach.ted(players.getFirst());
                instruct("vision_reach", -1, COMBO_KEY);
            }
            case TimeIntroPayload.VISION_REACH_END -> { VisionReach.done(); TimeIntroCaption.clearHint(); }
            case TimeIntroPayload.VISION_BURN -> VisionReach.burn(now);
            case TimeIntroPayload.VISION_WAVE -> {
                IntroScene.wave = now;
                IntroScene.waveLead = players.isEmpty() ? 30 : players.getFirst();
            }
            case TimeIntroPayload.VISION_BEGINNING -> {
                // Run all the way back, and held: the moment before any of it.
                IntroScene.beginning = true;
                IntroScene.freeze = -1;
                RewindSigil.reset();
                CrowdRewind.reset();
                TimeIntroCaption.showKey("intro.heroesevolved.beginning");
                instruct("vision_beginning", -1);
            }
            case TimeIntroPayload.VISION_PUSH -> TimeIntroCaption.clearHint();
            case TimeIntroPayload.SIREN -> {
                if (siren == null) siren = sirens();
                PanicSounds.panic(now);
                TimeIntroCaption.show(stage);
            }
            case TimeIntroPayload.DETONATION -> {
                if (!IntroScene.active) { IntroScene.active = true; IntroScene.vision = true; }
                IntroScene.detonation = now;
                stop(hum); hum = null;
                if (siren != null) siren.set(0.25F, 1);
                PanicSounds.detonate();
                roar = play(new Loop(() -> SoundEvents.ELYTRA_FLYING, SoundSource.AMBIENT, 0.05F, 0.5F));
                TimeIntroCaption.show(stage);
                // From the flash on, nothing to read: just watch.
                TimeIntroCaption.clearHint();
            }
            case TimeIntroPayload.BLAST_SOUND -> {
                if (IntroScene.active) {
                    stop(blast);
                    blast = play(new Loop(ModSounds.NUCLEAR_BLAST, SoundSource.AMBIENT, 1, 1).once());
                }
            }
            case TimeIntroPayload.FREEZE -> freeze(now, players);
            case TimeIntroPayload.PROLOGUE_APARTMENT -> {
                clear();
                TimeIntroCaption.clear();
                TimeIntroCaption.clearHint();
                // Waking from the nap: the one line that says where you are and what to do (the thread leads the way).
                instruct("prologue_wake", -1);
            }
            case TimeIntroPayload.PROLOGUE_EVENING -> {
                clear();
                IntroScene.active = true;
                IntroScene.prologue = true;
                IntroScene.arrival = now;
                PanicSounds.preload();
                instruct("prologue_evening", 600);
                // Everyone said they're ready and the street doors open: the user's track for the evening.
                com.jayptucker.heroesevolved.client.sound.StoryTrack.LEAVING.start();
            }
            case TimeIntroPayload.PROLOGUE_SNATCH -> IntroScene.snatch = com.jayptucker.heroesevolved.story.prologue.LastDayFight.Snatch.decode(players, 0);
            case TimeIntroPayload.PROLOGUE_LIGHT -> {
                boolean fresh = !IntroScene.prologue || IntroScene.light == IntroScene.DARK;
                if (!IntroScene.prologue) { clear(); IntroScene.active = IntroScene.prologue = true; IntroScene.arrival = now; }
                // The run's length, how far into the light we already are (a late cue, a jump), and the fight's facades.
                if (!players.isEmpty()) IntroScene.run = Math.max(1, players.getFirst());
                IntroScene.light = now - (players.size() > 1 ? players.get(1) : 0);
                IntroScene.facades = com.jayptucker.heroesevolved.story.prologue.LastDayFight.Facades.decode(players, 2);
                IntroScene.snatch = com.jayptucker.heroesevolved.story.prologue.LastDayFight.Snatch.decode(players, 17);
                IntroScene.rescue = com.jayptucker.heroesevolved.story.prologue.LastDayFinale.Rescue.decode(players, 26);
                IntroScene.finale = com.jayptucker.heroesevolved.story.prologue.LastDayFinale.Finale.decodeTaken(players, 39);
                if (hum == null) hum = play(new Loop(() -> SoundEvents.BEACON_AMBIENT, SoundSource.AMBIENT, 0.1F, 0.6F));
                // The screams heard while knocked out by the wave come from the panic recordings: read them now.
                PanicSounds.preload();
                // First just the light; what to do comes after the wave. Nothing to read: the rumble says it.
                if (fresh) TimeIntroCaption.clearHint();
            }
            case TimeIntroPayload.PROLOGUE_SIRENS -> {
                if (siren == null) siren = sirens();
                PanicSounds.panic(now);
                if (IntroScene.underground) underground();
            }
            case TimeIntroPayload.PROLOGUE_UNDERGROUND -> {
                IntroScene.underground = true;
                underground();
                // (Nothing to do for someone only being shown the film.)
                if (players.isEmpty()) instruct("prologue_hall", -1);
            }
            case TimeIntroPayload.PROLOGUE_POD, TimeIntroPayload.PROLOGUE_WARD -> {
                // Out cold and sealed in: nothing of the city reaches them (no sirens, no screaming), only the music
                // over the dark until the title.
                IntroScene.underground = true;
                com.jayptucker.heroesevolved.client.sound.StoryTrack.AFTER_BLAST.exit();
                com.jayptucker.heroesevolved.client.sound.StoryTrack.LEAVING.exit();
                GuideArt.reset();
                if (!IntroScene.prologue) { IntroScene.active = IntroScene.prologue = true; }
                stop(siren); siren = null;
                stop(hum); hum = null;
                PanicSounds.stop();
                underground();
                TimeIntroCaption.clearHint();
                // The film's song carries the dark after the knockout; the sting only plays without it (a late join).
                if (!com.jayptucker.heroesevolved.client.sound.FinaleMusic.playing())
                    cue(stage == TimeIntroPayload.PROLOGUE_WARD ? ModSounds.STORY_WARD : ModSounds.STORY_SEALED);
            }
            case TimeIntroPayload.PROLOGUE_YEARS -> { com.jayptucker.heroesevolved.client.sound.FinaleMusic.exit(); cue(ModSounds.STORY_YEARS); }
            // Out of the pod and the alarm over: the waking's music plays until the way out, and fades away there.
            case TimeIntroPayload.BUNKER_MUSIC -> com.jayptucker.heroesevolved.client.sound.BunkerMusic.start();
            case TimeIntroPayload.BUNKER_EXIT -> com.jayptucker.heroesevolved.client.sound.BunkerMusic.exit();
            case TimeIntroPayload.BUNKER_TOP -> com.jayptucker.heroesevolved.client.sound.BunkerMusic.surface();
            case TimeIntroPayload.PROLOGUE_MUSIC_CARD -> MusicCard.show();
            case TimeIntroPayload.PROLOGUE_BLAST -> {
                if (prologueBlastHeard) break;
                prologueBlastHeard = true;
                // Through rock and steel: one deep blow, and then the city goes quiet. Its own sound at its own pitch:
                // the city's blast slowed to 0.62 smeared into mud.
                stop(blast);
                blast = play(new Loop(ModSounds.POD_BLAST, SoundSource.AMBIENT, 0.9F, 1).once());
                stop(siren); siren = null;
                stop(hum); hum = null;
                PanicSounds.stop();
            }
            case TimeIntroPayload.PROLOGUE_NOAH -> {
                TimeIntroCaption.clearHint();
                com.jayptucker.heroesevolved.client.sound.StoryTrack.AFTER_BLAST.exit();
                com.jayptucker.heroesevolved.client.sound.StoryTrack.LEAVING.exit();
            }
            // After the wave, what to do as it changes: dig out whoever is trapped, lift them, carry them, get to the stair.
            case TimeIntroPayload.PROLOGUE_DIG -> instruct("prologue_dig", -1);
            case TimeIntroPayload.PROLOGUE_LIFT -> instruct("prologue_carry", -1);
            case TimeIntroPayload.PROLOGUE_CARRYING -> instruct("prologue_carrying", -1);
            case TimeIntroPayload.PROLOGUE_GO -> { if (!IntroScene.underground) instruct("prologue_run", -1); }
            // The waking line already says to go: the lobby's own line is the ready button, once there.
            case TimeIntroPayload.PROLOGUE_LOBBY -> { }
            case TimeIntroPayload.PROLOGUE_MARKET -> instruct("prologue_market", -1);
            case TimeIntroPayload.PROLOGUE_OUTSIDE -> instruct("prologue_outside", -1);
            case TimeIntroPayload.PROLOGUE_GUYNORMAN -> instruct("prologue_guynorman", -1);
            case TimeIntroPayload.PROLOGUE_FAMILY -> instruct("prologue_family", -1);
            case TimeIntroPayload.PROLOGUE_BACK -> instruct("prologue_back", -1);
            case TimeIntroPayload.PROLOGUE_STAY -> instruct("prologue_stay", -1);
            case TimeIntroPayload.PROLOGUE_LIFT_GUY -> instruct("prologue_lift_guy", -1);
            case TimeIntroPayload.PROLOGUE_BREACH_CARRY -> instruct("prologue_breach_carry", -1);
            case TimeIntroPayload.PROLOGUE_BREACH -> instruct("prologue_breach", -1);
            case TimeIntroPayload.PROLOGUE_RESCUE -> IntroScene.rescue = com.jayptucker.heroesevolved.story.prologue.LastDayFinale.Rescue.decode(players, 0);
            case TimeIntroPayload.PROLOGUE_FINALE -> {
                IntroScene.finale = com.jayptucker.heroesevolved.story.prologue.LastDayFinale.Finale.decodeTaken(players, 0);
                LastDayCinematic.silent = true;
                TimeIntroCaption.clearHint();
                // Everything else stops, screaming and explosions included, and stays out for the whole film
                // (LastDayCinematic.hush): just the song, fading in as the music after the wave fades away under it.
                for (net.minecraft.sounds.SoundSource source : net.minecraft.sounds.SoundSource.values())
                    if (source != net.minecraft.sounds.SoundSource.MUSIC) Minecraft.getInstance().getSoundManager().stop(null, source);
                com.jayptucker.heroesevolved.client.sound.StoryTrack.AFTER_BLAST.exit();
                com.jayptucker.heroesevolved.client.sound.StoryTrack.LEAVING.exit();
                com.jayptucker.heroesevolved.client.sound.FinaleMusic.start();
            }
            case TimeIntroPayload.PROLOGUE_END -> { clear(); TimeIntroCaption.clearHint(); }
            default -> { }
        }
    }

    /**
     * Time stops. Everything held: the wave, the dust, the pieces in the air, the sound. Only the clockwork
     * of the power under whoever's power it is still moves ({@link RewindSigil}).
     */
    private static void freeze(long now, java.util.List<Integer> players) {
        if (!IntroScene.active || IntroScene.detonation < 0) return;
        IntroScene.frozenAt = IntroScene.t(0);
        IntroScene.freeze = now;
        // The vision runs back over everything since the arrival, as long as the server holds everyone for it.
        if (IntroScene.vision && IntroScene.arrival >= 0) IntroScene.rewind = IntroBlast.visionRewind((int) (now - IntroScene.arrival));
        RewindSigil.begin(players);
        rewindHeard = false;
        stop(roar); roar = null;
        stop(blast); blast = null;
        stop(siren); siren = null;
        PanicSounds.stop();
        ClientCameraShakeState.reset();
        Minecraft mc = Minecraft.getInstance();
        mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.AMETHYST_BLOCK_RESONATE, 0.5F, 1));
        mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BEACON_DEACTIVATE, 0.4F, 1));
        TimeIntroCaption.show(TimeIntroPayload.FREEZE);
    }

    private static final Object JOURNAL = new Object(), COMBO_KEY = new Object();
    /** The instruction line, by key: what to do now. {@code JOURNAL} in the arguments becomes the Journal key. */
    private static String instruction;

    private static void instruct(String key, int ticks, Object... args) {
        Object[] resolved = new Object[args.length];
        for (int i = 0; i < args.length; i++)
            resolved[i] = args[i] == JOURNAL ? net.minecraft.network.chat.Component.keybind("key.heroesevolved.open_journal")
                    : args[i] == COMBO_KEY ? net.minecraft.network.chat.Component.keybind("key.heroesevolved.combo") : args[i];
        instruction = key;
        TimeIntroCaption.hint(net.minecraft.network.chat.Component.translatable("hint.heroesevolved." + key, resolved), ticks);
    }

    /** Down in the safe house: the sirens and the crowd far above, the light's hum barely there. */
    private static void underground() {
        if (siren != null) siren.set(0.16F, 0.92F);
        if (hum != null) hum.set(0.03F, 0.5F);
        PanicSounds.muffle(true);
        com.jayptucker.heroesevolved.client.sound.StoryTrack.AFTER_BLAST.underground();
        com.jayptucker.heroesevolved.client.sound.StoryTrack.LEAVING.underground();
    }

    private static void clear() {
        prologueBlastHeard = false;
        LastDayCinematic.silent = false;
        stop(siren); stop(hum); stop(roar); stop(blast); stop(held);
        siren = null;
        hum = roar = blast = held = null;
        VisionReach.reset();
        PanicSounds.stop();
        com.jayptucker.heroesevolved.client.sound.StoryTrack.AFTER_BLAST.stop();
        com.jayptucker.heroesevolved.client.sound.StoryTrack.LEAVING.stop();
        com.jayptucker.heroesevolved.client.sound.FinaleMusic.stop();
        LastDayCinematic.wake();
        LastDayArt.reset();
        WaveApproach.reset();
        GuideArt.reset();
        CityShatter.reset();
        RewindSigil.reset();
        CrowdRewind.reset();
        IntroScene.reset();
        BlastRenderer.forget();
    }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        clear();
        LastDayCinematic.reset();
        TimeIntroCaption.clear();
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (!IntroScene.active) return;
        if (mc.level == null || !TimeIntroService.isCity(mc.level)) { clear(); return; }
        float t = IntroScene.t(0);
        CityShatter.tick(t);
        if (IntroScene.prologue) {
            PanicSounds.tick(mc);
            LastDayArt.tick();
            // The big wave coming: its rumble, and the head turned to it before it hits.
            WaveApproach.tick();
            // The wave hits: the evening's track fades away under it.
            if (IntroScene.sinceLight(0) >= com.jayptucker.heroesevolved.story.prologue.PrologueTimeline.WAVE)
                com.jayptucker.heroesevolved.client.sound.StoryTrack.LEAVING.exit();
            // On your feet after the wave: the user's track comes in (once; not after the film).
            if (IntroScene.sinceLight(0) >= com.jayptucker.heroesevolved.story.prologue.PrologueTimeline.WAVE
                    + com.jayptucker.heroesevolved.story.prologue.PrologueTimeline.DAZE
                    && !com.jayptucker.heroesevolved.client.sound.StoryTrack.AFTER_BLAST.begun() && !IntroScene.finale.on()) {
                com.jayptucker.heroesevolved.client.sound.StoryTrack.AFTER_BLAST.start();
                if (IntroScene.underground) com.jayptucker.heroesevolved.client.sound.StoryTrack.AFTER_BLAST.underground();
            }
            // The rumble under the market's floor: the city starts to scream, far off, before the sirens.
            float since = IntroScene.sinceLight(0);
            if (since >= com.jayptucker.heroesevolved.story.prologue.PrologueTimeline.PULSES[0]
                    && since < com.jayptucker.heroesevolved.story.prologue.PrologueTimeline.SIRENS && !IntroScene.underground)
                PanicSounds.distant(mc.level.getGameTime());
        }
        if (IntroScene.vision) {
            PanicSounds.tick(mc);
            CrowdRewind.record(mc);
            CrowdRewind.tick(mc);
        }
        if (hum != null && !IntroScene.underground) {
            float g = BlastRenderer.glowStrength(t);
            hum.set(0.08F + 0.55F * g, 0.55F + 0.5F * g);
        }
        if (roar != null && mc.player != null) {
            double distance = IntroBlast.distance(mc.player.getX(), mc.player.getZ()) - IntroBlast.front(t);
            roar.set((float) Mth.clamp(1 - distance / 150, 0.06, 1), (float) Mth.clamp(0.45 + (1 - distance / 150) * 0.25, 0.45, 0.8));
            // The ground shakes harder the closer the wall comes.
            if (!IntroScene.stopped() && distance < 90) ClientCameraShakeState.start((float) (0.05 + 0.4 * (1 - distance / 90)), 6);
        }
        if (IntroScene.rewinding(0) && !rewindHeard) {
            rewindHeard = true;
            mc.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.TIME_UNSLOW.get(), 0.6F, 1));
        }
    }

    // ------------------------------------------------------------------
    // Haze and drawing
    // ------------------------------------------------------------------

    /** The air this frame, worked out once for the city's fog and for the cloud, so they always match. */
    private static void atmosphere(ViewportEvent event) {
        float t = IntroScene.active ? IntroScene.t((float) event.getPartialTick()) : -1;
        Vec3 camera = event.getCamera().getPosition();
        BlastRenderer.atmosphere(t, IntroBlast.distance(camera.x, camera.z), Minecraft.getInstance().gameRenderer.getRenderDistance());
    }

    @SubscribeEvent public static void fogColor(ViewportEvent.ComputeFogColor event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !TimeIntroService.isCity(mc.level)) return;
        atmosphere(event);
        event.setRed(BlastRenderer.FOG[0]);
        event.setGreen(BlastRenderer.FOG[1]);
        event.setBlue(BlastRenderer.FOG[2]);
    }

    @SubscribeEvent public static void fog(ViewportEvent.RenderFog event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !TimeIntroService.isCity(mc.level)) return;
        atmosphere(event);
        event.setFarPlaneDistance(Math.min(BlastRenderer.fogEnd, event.getFarPlaneDistance()));
        event.setNearPlaneDistance(Math.min(BlastRenderer.fogStart, event.getFarPlaneDistance() * 0.55F));
        // The film's shot from high over the city looks down through hundreds of blocks of air, further than the render
        // distance the fog normally ends at: its haze is pushed past the ground, or the streets under the blast are lost.
        if (LastDayCinematic.aerial()) {
            event.setFarPlaneDistance(BlastRenderer.fogEnd);
            event.setNearPlaneDistance(BlastRenderer.fogStart);
        }
        event.setCanceled(true);
    }

    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (!IntroScene.active || mc.level == null || !TimeIntroService.isCity(mc.level)) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        float t = IntroScene.t(partial);
        Vec3 camera = event.getCamera().getPosition();
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            BlastRenderer.opaque(camera, t, event.getFrustum());
            CityShatter.render(camera, t, mc.renderBuffers().bufferSource());
            CrowdRewind.render(camera, partial, event.getPoseStack(), mc.renderBuffers().bufferSource());
            LastDayArt.render(camera, partial, event.getPoseStack(), mc.renderBuffers().bufferSource());
            LastDayCinematic.render(camera, partial, event.getPoseStack(), mc.renderBuffers().bufferSource());
        } else if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            BlastRenderer.veil(camera, t, event.getCamera().rotation());
            BlastRenderer.glowing(camera, t);
            RewindSigil.render(camera, partial);
            CrowdRewind.trails(camera, partial);
        }
    }

    // ------------------------------------------------------------------
    // Sound
    // ------------------------------------------------------------------

    private static Loop play(Loop sound) {
        Minecraft.getInstance().getSoundManager().play(sound);
        return sound;
    }

    /**
     * A story beat's music cue (tools/generate-story-cues.py), once, on the music channel: whatever background track the
     * game was playing steps aside for it.
     */
    private static void cue(Supplier<SoundEvent> sound) {
        Minecraft mc = Minecraft.getInstance();
        mc.getMusicManager().stopPlaying();
        mc.getSoundManager().play(new SimpleSoundInstance(sound.get().getLocation(), SoundSource.MUSIC, 1, 1,
                SoundInstance.createUnseededRandom(), false, 0, SoundInstance.Attenuation.NONE, 0, 0, 0, true));
    }

    /** The city's air-raid sirens, made live (CitySiren): they wind up from rest and never loop. */
    private static SynthSound sirens() {
        SynthSound sound = new SynthSound(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "nuclear_siren"),
                "subtitles.heroesevolved.nuclear_siren", SoundSource.AMBIENT, CitySiren::new)
                .whileTrue(() -> IntroScene.active && Minecraft.getInstance().level != null && TimeIntroService.isCity(Minecraft.getInstance().level));
        sound.set(0.75F, 1);
        Minecraft.getInstance().getSoundManager().play(sound);
        return sound;
    }

    private static void stop(SoundInstance sound) {
        if (sound != null) Minecraft.getInstance().getSoundManager().stop(sound);
    }

    /** A sound heard everywhere in the scene at once, whose volume and pitch the director moves. */
    private static final class Loop extends AbstractTickableSoundInstance {
        Loop(Supplier<SoundEvent> sound, SoundSource source, float volume, float pitch) {
            super(sound.get(), source, SoundInstance.createUnseededRandom());
            looping = true;
            delay = 0;
            relative = true;
            attenuation = Attenuation.NONE;
            this.volume = volume;
            this.pitch = pitch;
        }
        void set(float volume, float pitch) { this.volume = volume; this.pitch = pitch; }
        /**
         * Plays it through once. Call before {@link #play}: the sound engine reads {@code isLooping} when the sound
         * starts, so clearing it afterwards left the blast looping (three booms in the pods).
         */
        Loop once() { looping = false; return this; }
        @Override public void tick() {
            Minecraft mc = Minecraft.getInstance();
            if (!IntroScene.active || mc.level == null || !TimeIntroService.isCity(mc.level)) stop();
        }
    }
}

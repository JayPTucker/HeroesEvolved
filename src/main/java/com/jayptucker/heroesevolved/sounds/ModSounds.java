package com.jayptucker.heroesevolved.sounds;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public final class ModSounds {
    private static final DeferredRegister<SoundEvent> SOUND_EVENTS =
            DeferredRegister.create(BuiltInRegistries.SOUND_EVENT, HeroesEvolved.MOD_ID);

    public static final Supplier<SoundEvent> NEW_BEGINNING =
            SOUND_EVENTS.register("new_beginning", () ->
                    SoundEvent.createVariableRangeEvent(
                            ResourceLocation.fromNamespaceAndPath(
                                    HeroesEvolved.MOD_ID,
                                    "new_beginning"
                            )
                    )
            );

    public static final Supplier<SoundEvent> TIME_BLINK =
            SOUND_EVENTS.register("time_blink", () ->
                    SoundEvent.createVariableRangeEvent(
                            ResourceLocation.fromNamespaceAndPath(
                                    HeroesEvolved.MOD_ID,
                                    "time_blink"
                            )
                    )
            );

    public static final Supplier<SoundEvent> TIME_SLOW =
            SOUND_EVENTS.register("time_slow", () ->
                    SoundEvent.createVariableRangeEvent(
                            ResourceLocation.fromNamespaceAndPath(
                                    HeroesEvolved.MOD_ID,
                                    "time_slow"
                            )
                    )
            );

    public static final Supplier<SoundEvent> TIME_UNSLOW =
            SOUND_EVENTS.register("time_unslow", () ->
                    SoundEvent.createVariableRangeEvent(
                            ResourceLocation.fromNamespaceAndPath(
                                    HeroesEvolved.MOD_ID,
                                    "time_unslow"
                            )
                    )
            );

    /** Slowed time (Between Seconds, Perception), heard by everyone it reaches: start, held loop, and the end as time runs on. */
    public static final Supplier<SoundEvent> TIME_SLOW_START = SOUND_EVENTS.register("time_slow_start", () ->
            SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "time_slow_start")));
    public static final Supplier<SoundEvent> TIME_SLOW_LOOP = SOUND_EVENTS.register("time_slow_loop", () ->
            SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "time_slow_loop")));
    public static final Supplier<SoundEvent> TIME_SLOW_END = SOUND_EVENTS.register("time_slow_end", () ->
            SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "time_slow_end")));

    /** Shared cue for activating or releasing local Time Slow/Time Stop. */
    public static final Supplier<SoundEvent> TIME_SLOW_STOP =
            SOUND_EVENTS.register("time_slow_stop", () ->
                    SoundEvent.createVariableRangeEvent(
                            ResourceLocation.fromNamespaceAndPath(
                                    HeroesEvolved.MOD_ID,
                                    "time_slow_stop"
                            )
                    )
            );

    /**
     * Stopped time as everyone in it hears it (client/sound/TimeStopSound): the user's own recording, played once. It runs
     * 83.6 s and only that class can fade it, so nothing else plays it: a sting is {@link #TIME_SLOW_STOP}.
     */
    public static final Supplier<SoundEvent> TIME_STOP =
            SOUND_EVENTS.register("time_stop", () ->
                    SoundEvent.createVariableRangeEvent(
                            ResourceLocation.fromNamespaceAndPath(
                                    HeroesEvolved.MOD_ID,
                                    "time_stop"
                            )
                    )
            );
        
        public static final Supplier<SoundEvent> FLIGHT_LAUNCH =
            SOUND_EVENTS.register("flight_launch", () ->
                SoundEvent.createVariableRangeEvent(
                        ResourceLocation.fromNamespaceAndPath(
                                HeroesEvolved.MOD_ID,
                                "flight_launch"
                        )
                )
        );

        public static final DeferredHolder<SoundEvent, SoundEvent> FLIGHT_BOOST =
                SOUND_EVENTS.register("flight_boost", () ->
                        SoundEvent.createVariableRangeEvent(
                                ResourceLocation.fromNamespaceAndPath(
                                        HeroesEvolved.MOD_ID, 
                                        "flight_boost"
                                )
                        )
        );

    // Keep the server's delivery radius aligned with the sample's attenuation distance in sounds.json.
    public static final Supplier<SoundEvent> SKYBURST_BOOM = SOUND_EVENTS.register("skyburst_boom", () ->
            SoundEvent.createFixedRangeEvent(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "skyburst_boom"), 192));

    public static final Supplier<SoundEvent> MUSIC_CONTAINMENT = story("music_disc.containment");

    public static final Supplier<SoundEvent> MUSIC_INHERITANCE = story("music_disc.inheritance");
    /** The end of Chapter One (client/reborn/DoorFilm): the sky tearing open, and whoever fell out of it hitting the ground. A meteor's far boom, under names of their own. */
    public static final Supplier<SoundEvent> REBORN_SKY_BREAKS = story("reborn_sky_breaks"), REBORN_FAR_STRIKE = story("reborn_far_strike");
    private ModSounds() {
    }
    public static final Supplier<SoundEvent> SONIC_CRY = SOUND_EVENTS.register("sonic_cry", () ->
            SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "sonic_cry")));
    public static final Supplier<SoundEvent> SONIC_SCREAM = SOUND_EVENTS.register("sonic_scream", () ->
            SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "sonic_scream")));
    public static final Supplier<SoundEvent> SONIC_BURST = SOUND_EVENTS.register("sonic_burst", () ->
            SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "sonic_burst")));
    /** The ringing in a player's ears after a sonic's cry hits them (a loop; {@code client/SonicDazeClient}). */
    public static final Supplier<SoundEvent> SONIC_TINNITUS = SOUND_EVENTS.register("sonic_tinnitus", () ->
            SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "sonic_tinnitus")));

    public static final Supplier<SoundEvent> NUCLEAR_SIREN = SOUND_EVENTS.register("nuclear_siren", () ->
            SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "nuclear_siren")));
    public static final Supplier<SoundEvent> CROWD_PANIC = SOUND_EVENTS.register("crowd_panic", () ->
            SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "crowd_panic")));
    public static final Supplier<SoundEvent> NUCLEAR_BLAST = SOUND_EVENTS.register("nuclear_blast", () ->
            SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "nuclear_blast")));
    /** The same blast felt through a hundred feet of rock, in the prologue's pods (tools/generate-pod-blast.py). */
    public static final Supplier<SoundEvent> POD_BLAST = SOUND_EVENTS.register("pod_blast", () ->
            SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "pod_blast")));
    /** A meteor striking, heard close by and from far away (client/MeteorBooms; tools/generate-meteor-booms.py). */
    public static final Supplier<SoundEvent> METEOR_BOOM_NEAR = SOUND_EVENTS.register("meteor_boom_near", () ->
            SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "meteor_boom_near")));
    public static final Supplier<SoundEvent> METEOR_BOOM_FAR = SOUND_EVENTS.register("meteor_boom_far", () ->
            SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "meteor_boom_far")));
    public static final Supplier<SoundEvent> NUCLEAR_CHARGE = SOUND_EVENTS.register("nuclear_charge", () ->
            SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "nuclear_charge")));
    public static final Supplier<SoundEvent> SYLAR_WATCH = SOUND_EVENTS.register("sylar_watch", () ->
            SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "sylar_watch")));
    /** The record of Sylar's theme (tools/generate-sylar-music.py), a rare re-fight drop played by a jukebox. */
    public static final Supplier<SoundEvent> MUSIC_DISC_THE_COLLECTION = SOUND_EVENTS.register("music_disc.the_collection", () ->
            SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "music_disc.the_collection")));

    public static final Supplier<SoundEvent> VIBE_PULSE = vibeSound("vibe_pulse");
    public static final Supplier<SoundEvent> VIBE_BREACH = vibeSound("vibe_breach");
    public static final Supplier<SoundEvent> VIBE_SHUT = vibeSound("vibe_shut");
    /** The hum heard from an open breach's mouths (client/sound/BreachHum; tools/prepare-breach-loop.py). */
    public static final Supplier<SoundEvent> VIBE_BREACH_LOOP = vibeSound("vibe_breach_loop");
    public static final Supplier<SoundEvent> VIBE_ECHO = vibeSound("vibe_echo");
    public static final Supplier<SoundEvent> VIBE_COLLAPSE = vibeSound("vibe_collapse");

    /** Redshift's own (tools/generate-redshift-audio.py): {@code redshift/RedshiftSounds} names each once. */
    public static Supplier<SoundEvent> redshift(String name) { return REDSHIFT.get(name); }
    private static final java.util.Map<String, Supplier<SoundEvent>> REDSHIFT = redshiftSounds();
    private static java.util.Map<String, Supplier<SoundEvent>> redshiftSounds() {
        java.util.Map<String, Supplier<SoundEvent>> all = new java.util.HashMap<>();
        for (String name : java.util.List.of("pass", "swing", "stop", "coming", "through", "home", "late", "front", "wake", "slow", "resume", "ready", "past_red", "shutter", "scuff"))
            all.put(name, vibeSound("redshift_" + name));
        return java.util.Map.copyOf(all);
    }

    /** Every power's signature cues ({@link PowerCue}), keyed by event path, e.g. {@code power.pyrokinesis.cast}. */
    public static final java.util.Map<String, Supplier<SoundEvent>> POWER_CUES = powerCues();

    private static java.util.Map<String, Supplier<SoundEvent>> powerCues() {
        java.util.Map<String, Supplier<SoundEvent>> cues = new java.util.HashMap<>();
        for (String power : PowerCue.POWERS) {
            for (PowerCue cue : PowerCue.values()) {
                if (PowerCue.has(power, cue)) cues.put(PowerCue.event(power, cue), vibeSound(PowerCue.event(power, cue)));
            }
        }
        return java.util.Map.copyOf(cues);
    }

    private static Supplier<SoundEvent> vibeSound(String id) {
        return SOUND_EVENTS.register(id, () -> SoundEvent.createVariableRangeEvent(
                ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, id)));
    }

    /** Story music (tools/generate-story-cues.py): sealed in a pod, 103 years later, the Helix Ward, and the waking. */
    public static final Supplier<SoundEvent> STORY_SEALED = story("story_sealed"), STORY_YEARS = story("story_years"),
            STORY_WARD = story("story_ward"), STORY_WAKE_MUSIC = story("story_wake_music"),
            /** The Last Day's film, from its first frame into the dark after it (the user's own track). */
            STORY_PETER = story("story_peter"),
            /** The Last Day's film while it is on Ted, fading in and out over his shot (the user's own track). */
            STORY_TED = story("story_ted"),
            /** The Last Day after the wave, from getting up in the street until the film (the user's own track). */
            STORY_AFTER_BLAST = story("story_after_blast"),
            /** The Last Day from the street doors opening until the wave (the user's own track). */
            STORY_LEAVING = story("story_leaving"),
            /** Exploring the bunker after waking, in the present (the user's own track; BunkerMusic). */
            STORY_EXPLORING = story("story_exploring"),
            /** Reaching the head of the bunker's stair and going out into the world, played once (the user's own track; BunkerMusic). */
            STORY_EXIT = story("story_exit"),
            /** A Company raid, from its warning until it ends, looped (the user's own track; client/sound/RaidMusic). */
            COMPANY_RAID_MUSIC = story("company_raid_music"),
            /** The way back (the user's own tracks; client/sound/WayBackMusic): landing in it, Sylar's fight, and after his last blow. */
            SYLAR_WAYBACK_INTRO = story("sylar_wayback_intro"), SYLAR_WAYBACK_FIGHT = story("sylar_wayback_fight"),
            SYLAR_WAYBACK_END = story("sylar_wayback_end");

    /**
     * The Last Day (tools/generate-lastday-music.py): the ringing in your ears after the wave, and the crash of every
     * window bursting at once. (Its music is the user's own tracks: STORY_AFTER_BLAST and STORY_PETER.)
     */
    public static final Supplier<SoundEvent> LASTDAY_RINGING = story("lastday_ringing"), LASTDAY_SHATTER = story("lastday_shatter");

    /** Electrokinesis's own sounds (tools/generate-electro-audio.py), in place of the vanilla beacons, anchors and
     * pitched-up lightning its moves used to borrow. */
    public static final Supplier<SoundEvent> ELECTRO_ZAP = story("electro.zap");
    public static final Supplier<SoundEvent> ELECTRO_BOLT = story("electro.bolt");
    public static final Supplier<SoundEvent> ELECTRO_THUNDER = story("electro.thunder");
    public static final Supplier<SoundEvent> ELECTRO_POWER_UP = story("electro.power_up");
    public static final Supplier<SoundEvent> ELECTRO_POWER_DOWN = story("electro.power_down");
    public static final Supplier<SoundEvent> ELECTRO_ARC = story("electro.arc");
    public static final Supplier<SoundEvent> ELECTRO_FRY = story("electro.fry");

    /** Hiro's sword (tools/generate-katana-audio.py): out of its sheath, back into it, a cut, and the two-handed cut. */
    public static final Supplier<SoundEvent> KATANA_DRAW = story("katana.draw"), KATANA_SHEATHE = story("katana.sheathe"),
            KATANA_CUT = story("katana.cut"), KATANA_HEAVY = story("katana.heavy");

    /** One long breath out, of whoever has tried it 2,473 times (tools/generate-sigh-audio.py, endgame/TriesGeometry). */
    public static final Supplier<SoundEvent> SIGH = story("story.sigh");

    /** Volume Two, Chapter One (tools/generate-reborn-audio.py): a sliver of steel in a dish, his radio opening, the bell over Peter's door. */
    public static final Supplier<SoundEvent> REBORN_DISH = story("reborn.dish"), REBORN_RADIO = story("reborn.radio"), REBORN_BELL = story("reborn.shop_bell"),
            /** A rope goes, up by the wheel; and what it held is in the street. */
            REBORN_ROPE = story("reborn.rope"), REBORN_IRON = story("reborn.iron"),
            /** Lily's tracker; what stirs in whoever Aurora or Sunborn sleeps in; the two together, and what they do to a wall. */
            REBORN_BEEP = story("reborn.beep"), REBORN_STIR = story("reborn.stir"), REBORN_HUM = story("reborn.hum"), REBORN_BEAM = story("reborn.beam"),
            /** The reactor's door home in its frame, with the wheel run round behind it. */
            REBORN_DOOR = story("reborn.door");
    /** The day the new world's sun is struck (tools/generate-sun-strike-audio.py, client/StrikeClient): the bang, the blow, the ground. */
    public static final Supplier<SoundEvent> SUN_BANG = story("sun.bang"), SUN_STRUCK = story("sun.struck"), SUN_QUAKE = story("sun.quake");

    private static Supplier<SoundEvent> story(String name) {
        return SOUND_EVENTS.register(name, () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, name)));
    }

    public static void register(IEventBus modEventBus) {
        SOUND_EVENTS.register(modEventBus);
    }
}

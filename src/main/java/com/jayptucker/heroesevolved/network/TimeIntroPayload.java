package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.effects.TimeIntroClient;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Reliable scene cues, independent of particle settings or distant entity tracking. {@code players}: with
 * FREEZE, the entity ids of the visitors whose power stops and rewinds time, so each client can draw it on them.
 */
public record TimeIntroPayload(int stage, java.util.List<Integer> players) implements CustomPacketPayload {
    public TimeIntroPayload(int stage) { this(stage, java.util.List.of()); }

    public static final int ARRIVAL = 0, DETONATION = 1, RETURN = 2, BLAST_SOUND = 3, CANCEL = 4;
    // 5 to 9 were the retired avenue at 6:14's, and 13 and 14 Night Three's and the Hourglass Annex's: never reuse them.
    /** The vision: Sprague's glow noticed, the sirens, and time stopping a few blocks from the wave. */
    public static final int GLOW = 10, SIREN = 11, FREEZE = 12;
    /** Waking in the stasis bunker: the pod alarm, from the moment the power comes back until the lid opens. */
    public static final int BUNKER_ALARM = 15;
    /** The sleeper stepped out of the pod: the alarm stops, and with POWER the main breaker closes as well. */
    public static final int BUNKER_POWER = 16, BUNKER_QUIET = 17;
    /** Someone else is waking: the alarm as heard out in the bunker, until a BUNKER_POWER or BUNKER_QUIET. */
    public static final int BUNKER_HALL_ALARM = 18;
    /**
     * The Last Day (story/prologue): waking in your apartment, the ordinary evening, the light (players: the run's length
     * in ticks), the sirens, reaching the safe house, sealed in a pod as the city screams, the blast heard through rock,
     * and the end of it all (on to the bunker, 103 years later).
     */
    public static final int PROLOGUE_APARTMENT = 19, PROLOGUE_EVENING = 20, PROLOGUE_LIGHT = 21, PROLOGUE_SIRENS = 22,
            PROLOGUE_UNDERGROUND = 23, PROLOGUE_POD = 24, PROLOGUE_BLAST = 25, PROLOGUE_END = 26,
            /** Noah's scene begins: the objective line steps aside for the dialogue. */
            PROLOGUE_NOAH = 27,
            /** Sealed in the Helix Ward's private pod instead of the hall (in place of PROLOGUE_POD). */
            PROLOGUE_WARD = 28,
            /** "103 years later...": the title over the black. */
            PROLOGUE_YEARS = 29;
    /** The waking's music, fading in and looping until the player leaves the bunker, then fading away (client/sound/BunkerMusic). */
    public static final int BUNKER_MUSIC = 30, BUNKER_EXIT = 31;
    /** At the head of the bunker's stair: the waking's music fades and the user's "Exit the Bunker" plays, once (BunkerMusic). */
    public static final int BUNKER_TOP = 57;
    /** Joining the Last Day: the black card that says to turn the music up, while Odessa loads (client/effects/intro/MusicCard). */
    public static final int PROLOGUE_MUSIC_CARD = 58;
    /**
     * The way back (time/wayback) and the Vibe owner's vision of it: the Last Day's ending held still at the awakening's
     * frame ({@code players} as VISION_SWORD's), only to watch: no caption, no instructions, no sword to grab.
     */
    public static final int PAST_HELD = 59;
    /** The way back: the frame lurches and the held film runs on through the thrust (time/wayback/WayBackMoment). */
    public static final int PAST_STAB = 60;
    /**
     * The way back's hold (time/wayback/WayBackHold): the grip as it stands ({@code players}: the slips so far, and how
     * many hundredths of a block the frozen dust has come nearer), sent when the stab is caught and on every slip.
     */
    public static final int PAST_GRIP = 61;
    /** The hold is lost: time runs, and the frozen blast comes down the avenue until everyone is home. */
    public static final int PAST_LOST = 62;
    /**
     * Sylar's second fight has begun in the way back (story/sylar/FrozenCityFight): the film's Sylar stands down for the real
     * one, who has drawn the sword out of Peter, and Peter lies in the road where he fell.
     */
    public static final int PAST_FIGHT = 63;
    /**
     * Sylar is beaten and gone (time/wayback/WayBackPeter): a real Peter now lies in the road where the film drew him, so
     * the film's Peter stands down.
     */
    public static final int PAST_PETER = 64;
    /**
     * Sylar's theft (time/wayback/WayBackTheft): shown how to travel, he folds back into the moment, crosses the breach
     * and takes Claire. Its film starts now (client/effects/intro/TheftFilm), its shots on time/wayback/TheftGeometry.
     */
    public static final int PAST_THEFT = 65;
    /** He folded away with her: the hall's Claire is drawn no more, and Noah's arms hold nobody. */
    public static final int PAST_TAKEN = 66;
    /** Sylar is beaten, one hit left (story/sylar/FrozenCityFight): the fight's music gives way to the end's. */
    public static final int PAST_BEATEN = 67;
    /**
     * The butterfly effect (time/wayback/WayBackButterfly): the player's later self comes back to stop him, and shows him
     * how. Its film starts now (client/effects/intro/ButterflyFilm). {@code players}: the later self's entity id.
     */
    public static final int PAST_BUTTERFLY = 68;
    /**
     * Sylar steps into the stopped second (time/wayback/WayBackWake): run through and held, the film's own Sylar moves.
     * Its film starts now (client/effects/intro/WakeFilm), on time/wayback/WakeGeometry.
     */
    public static final int PAST_WAKE = 69;
    /**
     * The Last Day after the wave, the instruction line as it changes: dig out whoever is trapped, lift them, carry them,
     * get to the stair; and before the doors open, go down to the lobby.
     */
    public static final int PROLOGUE_DIG = 32, PROLOGUE_LIFT = 33, PROLOGUE_CARRYING = 34, PROLOGUE_GO = 35, PROLOGUE_LOBBY = 36;
    /**
     * Guynorman and Theresa (story/prologue/LastDayFamily): go out and see what that was; get to him under the slab;
     * find Theresa up the avenue; go back to him; stay with him; lift him once Peter has freed him; carry him through
     * the breach.
     */
    public static final int PROLOGUE_OUTSIDE = 37, PROLOGUE_GUYNORMAN = 38, PROLOGUE_FAMILY = 39, PROLOGUE_BACK = 40,
            PROLOGUE_STAY = 41;
    /** Sylar's snatch (story/prologue/LastDaySnatch): its start, who, where they stood and Peter's hit, for the drawing. */
    public static final int PROLOGUE_SNATCH = 42;
    /**
     * The ending (story/prologue/LastDayFinale): lift Guynorman; carry him through the breach; go through it; Peter's rescue
     * (its timeline, for the drawing); the cinematic (its start and places).
     */
    public static final int PROLOGUE_LIFT_GUY = 43, PROLOGUE_BREACH_CARRY = 44, PROLOGUE_BREACH = 45, PROLOGUE_RESCUE = 46,
            PROLOGUE_FINALE = 47;
    /** Inside the City Market on the errand: look round for what you came for. */
    public static final int PROLOGUE_MARKET = 48;
    /**
     * The Space-Time vision (December 2026). VISION_SWORD: the first act, the Last Day's ending held still at the moment
     * Sylar appears ({@code players}: the film's places, {@code Finale.encode}, then the still's film tick in tenths).
     * VISION_GRAB: someone took hold of the sword, and time spins back. VISION_REACH: Ted can be reached for
     * ({@code players}: his entity id), VISION_REACH_END: not any more. VISION_BURN: the reaching hand burns. VISION_WAVE:
     * Ted's wave goes out ({@code players}: the ticks until he goes off). VISION_BEGINNING: it has all run back to the
     * start, held still: Sylar's hand on Ted. VISION_PUSH: time comes back and Sylar throws everyone off.
     */
    public static final int VISION_SWORD = 49, VISION_GRAB = 50, VISION_REACH = 51, VISION_REACH_END = 52, VISION_BURN = 53,
            VISION_WAVE = 54, VISION_BEGINNING = 55, VISION_PUSH = 56;
    public static final Type<TimeIntroPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
            HeroesEvolved.MOD_ID, "time_intro"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TimeIntroPayload> STREAM_CODEC =
            StreamCodec.of((buf, value) -> {
                buf.writeVarInt(value.stage);
                buf.writeVarInt(value.players.size());
                value.players.forEach(buf::writeVarInt);
            }, buf -> {
                int stage = buf.readVarInt();
                int count = buf.readVarInt();
                java.util.List<Integer> players = new java.util.ArrayList<>(Math.min(count, 16));
                for (int i = 0; i < count; i++) players.add(buf.readVarInt());
                return new TimeIntroPayload(stage, java.util.List.copyOf(players));
            });

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    public static void handle(TimeIntroPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> TimeIntroClient.cue(payload.stage, payload.players));
    }
}

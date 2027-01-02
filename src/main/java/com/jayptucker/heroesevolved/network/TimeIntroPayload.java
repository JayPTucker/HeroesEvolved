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
    // 5 to 9, 13 to 48, 57 and 58 were Volume One's (the Last Day, the bunker, what came after): free for anything new.
    /** The vision: Sprague's glow noticed, the sirens, and time stopping a few blocks from the wave. */
    public static final int GLOW = 10, SIREN = 11, FREEZE = 12;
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

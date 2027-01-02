package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.progression.StoryDiscoveries;
import com.jayptucker.heroesevolved.story.StoryLead;
import com.jayptucker.heroesevolved.telepathy.FutureVisions;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;

/**
 * One player's story progress, sent when they open the journal. {@code crossed}: they are in Volume Two, and the story's page
 * is its page; {@code sofar} what they missed of it by joining late, {@code roll} who fell together and who is here ({@code reborn/Reborn}).
 */
public record StoryJournalPayload(
        String lead,
        List<String> records,
        int recordTotal,
        List<String> memories,
        int memoryTotal,
        boolean seenFutureCity,
        int temporalMilestones,
        boolean crossed,
        String sofar,
        List<String> roll
) implements CustomPacketPayload {
    public static final Type<StoryJournalPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "story_journal"));

    /** The most of each that fits: more than a packet holds drops the player from a server. */
    public static final int LEAD = 512, SOFAR = 1024, ROLL = 64;
    private static final StreamCodec<RegistryFriendlyByteBuf, List<String>> STRINGS = Fits.lines(512, 64);

    public StoryJournalPayload {
        lead = Fits.text(lead, LEAD);
        sofar = Fits.text(sofar, SOFAR);
        if (roll.size() > ROLL) roll = List.copyOf(roll.subList(0, ROLL));
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, StoryJournalPayload> STREAM_CODEC =
            StreamCodec.of((buffer, payload) -> {
                buffer.writeUtf(payload.lead, LEAD);
                STRINGS.encode(buffer, payload.records);
                buffer.writeVarInt(payload.recordTotal);
                STRINGS.encode(buffer, payload.memories);
                buffer.writeVarInt(payload.memoryTotal);
                buffer.writeBoolean(payload.seenFutureCity);
                buffer.writeVarInt(payload.temporalMilestones);
                buffer.writeBoolean(payload.crossed);
                buffer.writeUtf(payload.sofar, SOFAR);
                STRINGS.encode(buffer, payload.roll);
            }, buffer -> new StoryJournalPayload(buffer.readUtf(LEAD), STRINGS.decode(buffer),
                    buffer.readVarInt(), STRINGS.decode(buffer), buffer.readVarInt(),
                    buffer.readBoolean(), buffer.readVarInt(),
                    buffer.readBoolean(), buffer.readUtf(SOFAR), STRINGS.decode(buffer)));

    /** Gathers everything the journal shows for this player. */
    public static StoryJournalPayload of(ServerPlayer player) {
        return new StoryJournalPayload(
                StoryLead.next(player),
                StoryDiscoveries.recovered(player),
                StoryDiscoveries.journalTotal(player),
                FutureVisions.heard(player),
                FutureVisions.fragmentCount(),
                player.getData(ModDataAttachments.PLAYER_SEEN_FUTURE_CITY.get()),
                player.getData(ModDataAttachments.TEMPORAL_STORY),
                com.jayptucker.heroesevolved.newworld.NewWorld.crossed(player),
                com.jayptucker.heroesevolved.reborn.Reborn.sofar(player),
                com.jayptucker.heroesevolved.newworld.NewWorld.crossed(player) ? com.jayptucker.heroesevolved.reborn.Reborn.roll(player.getServer()) : List.of()
        );
    }

    public static void send(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, of(player));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(StoryJournalPayload payload, IPayloadContext context) {
        ClientJournalState.update(payload);
    }
}

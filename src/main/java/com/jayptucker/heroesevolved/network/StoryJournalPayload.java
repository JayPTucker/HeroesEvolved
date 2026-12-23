package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.progression.StoryDiscoveries;
import com.jayptucker.heroesevolved.story.LastSignalService;
import com.jayptucker.heroesevolved.story.LastSignalService.Phase;
import com.jayptucker.heroesevolved.story.StoryLead;
import com.jayptucker.heroesevolved.story.sylar.SylarData;
import com.jayptucker.heroesevolved.story.sylar.SylarGeometry;
import com.jayptucker.heroesevolved.telepathy.FutureVisions;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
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
        int sylarChapter,
        int sylarDefeats,
        List<String> sylarLearned,
        List<String> sylarList,
        Phase signalPhase,
        BlockPos signalLocation,
        int signalRescued,
        boolean crossed,
        String sofar,
        List<String> roll
) implements CustomPacketPayload {
    public static final Type<StoryJournalPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "story_journal"));

    /** The most of each that fits: more than a packet holds drops the player from a server. */
    public static final int LEAD = 512, SOFAR = 1024, ROLL = 64;
    private static final StreamCodec<RegistryFriendlyByteBuf, List<String>> STRINGS =
            ByteBufCodecs.stringUtf8(512).apply(ByteBufCodecs.list(64)).cast();

    public StoryJournalPayload {
        lead = fits(lead, LEAD);
        sofar = fits(sofar, SOFAR);
        if (roll.size() > ROLL) roll = List.copyOf(roll.subList(0, ROLL));
    }
    private static String fits(String text, int most) { return text.length() <= most ? text : text.substring(0, most - 1) + "…"; }

    public static final StreamCodec<RegistryFriendlyByteBuf, StoryJournalPayload> STREAM_CODEC =
            StreamCodec.of((buffer, payload) -> {
                buffer.writeUtf(payload.lead, LEAD);
                STRINGS.encode(buffer, payload.records);
                buffer.writeVarInt(payload.recordTotal);
                STRINGS.encode(buffer, payload.memories);
                buffer.writeVarInt(payload.memoryTotal);
                buffer.writeBoolean(payload.seenFutureCity);
                buffer.writeVarInt(payload.temporalMilestones);
                buffer.writeVarInt(payload.sylarChapter);
                buffer.writeVarInt(payload.sylarDefeats);
                STRINGS.encode(buffer, payload.sylarLearned);
                STRINGS.encode(buffer, payload.sylarList);
                buffer.writeEnum(payload.signalPhase);
                buffer.writeBoolean(payload.signalLocation != null);
                if (payload.signalLocation != null) buffer.writeBlockPos(payload.signalLocation);
                buffer.writeVarInt(payload.signalRescued);
                buffer.writeBoolean(payload.crossed);
                buffer.writeUtf(payload.sofar, SOFAR);
                STRINGS.encode(buffer, payload.roll);
            }, buffer -> new StoryJournalPayload(buffer.readUtf(LEAD), STRINGS.decode(buffer),
                    buffer.readVarInt(), STRINGS.decode(buffer), buffer.readVarInt(),
                    buffer.readBoolean(), buffer.readVarInt(), buffer.readVarInt(),
                    buffer.readVarInt(), STRINGS.decode(buffer), STRINGS.decode(buffer), buffer.readEnum(Phase.class),
                    buffer.readBoolean() ? buffer.readBlockPos() : null, buffer.readVarInt(),
                    buffer.readBoolean(), buffer.readUtf(SOFAR), STRINGS.decode(buffer)));

    /** Gathers everything the journal shows for this player. */
    public static StoryJournalPayload of(ServerPlayer player) {
        SylarData sylar = SylarData.get(player.getServer());
        int wins = sylar.wins(player.getUUID());
        // Chapters: 0 nothing yet, 1 he is awake in Level 5, 2 his cell is open, 3 someone has beaten him, 4 you have.
        int chapter = wins > 0 ? 4 : sylar.stage();
        List<String> collection = chapter == 0 ? List.of() : SylarGeometry.CASES.stream().filter(java.util.Objects::nonNull)
                .filter(power -> SylarData.holds(player.getServer(), power)).map(ResourceLocation::toString).toList();
        return new StoryJournalPayload(
                StoryLead.next(player),
                StoryDiscoveries.recovered(player),
                StoryDiscoveries.journalTotal(player),
                FutureVisions.heard(player),
                FutureVisions.fragmentCount(),
                player.getData(ModDataAttachments.PLAYER_SEEN_FUTURE_CITY.get()),
                player.getData(ModDataAttachments.TEMPORAL_STORY),
                chapter,
                wins,
                collection,
                com.jayptucker.heroesevolved.story.sylar.SylarStory.journal(player.getServer(), player),
                LastSignalService.phase(player),
                LastSignalService.location(player),
                LastSignalService.rescued(player),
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

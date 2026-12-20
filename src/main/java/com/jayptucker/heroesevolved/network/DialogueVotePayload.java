package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;

/**
 * The tally of a vote in the dialogue box (story/dialogue/Dialogue's vote page), to each player in it: how many picked
 * each reply, which one this player picked ({@code mine}, -1 for none yet), how many ticks are left, and how many of
 * how many have voted. Sent as the page appears and on every vote.
 */
public record DialogueVotePayload(int talk, int page, List<Integer> counts, int mine, int ticksLeft, int voted, int voters)
        implements CustomPacketPayload {
    public static final Type<DialogueVotePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "dialogue_vote"));
    public static final StreamCodec<RegistryFriendlyByteBuf, DialogueVotePayload> STREAM_CODEC = StreamCodec.ofMember(DialogueVotePayload::write, DialogueVotePayload::read);

    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeVarInt(talk);
        buf.writeVarInt(page);
        ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(DialoguePayload.MAX_REPLIES)).encode(buf, counts);
        buf.writeVarInt(mine + 1);
        buf.writeVarInt(ticksLeft);
        buf.writeVarInt(voted);
        buf.writeVarInt(voters);
    }

    private static DialogueVotePayload read(RegistryFriendlyByteBuf buf) {
        return new DialogueVotePayload(buf.readVarInt(), buf.readVarInt(), ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(DialoguePayload.MAX_REPLIES)).decode(buf),
                buf.readVarInt() - 1, buf.readVarInt(), buf.readVarInt(), buf.readVarInt());
    }

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(DialogueVotePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.gui.screen.DialogueScreen.vote(payload));
    }
}

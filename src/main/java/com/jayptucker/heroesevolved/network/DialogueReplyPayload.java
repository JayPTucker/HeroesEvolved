package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * The player's answer to a page of the dialogue box: go on ({@link Dialogue#CONTINUE}), the reply they picked (0 up), or
 * leave the conversation ({@link Dialogue#SKIP}). The server ignores it unless it's for the page it is showing them.
 */
public record DialogueReplyPayload(int talk, int page, int choice) implements CustomPacketPayload {
    public static final Type<DialogueReplyPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "dialogue_reply"));
    public static final StreamCodec<RegistryFriendlyByteBuf, DialogueReplyPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, DialogueReplyPayload::talk, ByteBufCodecs.VAR_INT, DialogueReplyPayload::page,
            ByteBufCodecs.VAR_INT, DialogueReplyPayload::choice, DialogueReplyPayload::new);

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(DialogueReplyPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player)
            context.enqueueWork(() -> Dialogue.reply(player, payload.talk, payload.page, payload.choice));
    }
}

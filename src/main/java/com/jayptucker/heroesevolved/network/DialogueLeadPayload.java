package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.UUID;

/**
 * The leader of a group conversation in the dialogue box hands the lead to {@code to}, someone else in it. The server
 * ignores it unless the sender leads conversation {@code talk} and {@code to} is in it.
 */
public record DialogueLeadPayload(int talk, UUID to) implements CustomPacketPayload {
    public static final Type<DialogueLeadPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "dialogue_lead"));
    public static final StreamCodec<RegistryFriendlyByteBuf, DialogueLeadPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, DialogueLeadPayload::talk, UUIDUtil.STREAM_CODEC, DialogueLeadPayload::to, DialogueLeadPayload::new);

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(DialogueLeadPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player)
            context.enqueueWork(() -> Dialogue.handOff(player, payload.talk, payload.to));
    }
}

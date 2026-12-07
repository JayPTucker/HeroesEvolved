package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.config.ClientVisualSettings;
import com.jayptucker.heroesevolved.story.sylar.SylarMimicry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * A player's own answer to "Let Sylar copy my voice" (their client setting, {@link ClientVisualSettings#SYLAR_VOICE}),
 * sent on joining and on every change. The server keeps it in memory for the session ({@link SylarMimicry}); without
 * it (an older client, or no answer yet) the answer is no.
 */
public record VoiceConsentPayload(boolean consent) implements CustomPacketPayload {
    public static final Type<VoiceConsentPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "voice_consent"));
    public static final StreamCodec<RegistryFriendlyByteBuf, VoiceConsentPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, VoiceConsentPayload::consent, VoiceConsentPayload::new);

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    /** Client: tells the server this player's current answer. */
    public static void send() {
        try { PacketDistributor.sendToServer(new VoiceConsentPayload(ClientVisualSettings.SYLAR_VOICE.get())); }
        catch (RuntimeException ignored) { /* not connected */ }
    }

    public static void handle(VoiceConsentPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player)
            context.enqueueWork(() -> SylarMimicry.consent(player, payload.consent));
    }
}

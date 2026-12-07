package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ConfiguredText;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.HashMap;
import java.util.Map;

/** The server's configured numbers as players read them in descriptions ({@link ConfiguredText}). */
public record ConfiguredTextPayload(Map<String, String> values) implements CustomPacketPayload {
    public static final Type<ConfiguredTextPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "configured_text"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ConfiguredTextPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.map(HashMap::new, ByteBufCodecs.stringUtf8(128), ByteBufCodecs.stringUtf8(256), 256),
            ConfiguredTextPayload::values, ConfiguredTextPayload::new);

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(ConfiguredTextPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ConfiguredText.receive(payload.values()));
    }
}

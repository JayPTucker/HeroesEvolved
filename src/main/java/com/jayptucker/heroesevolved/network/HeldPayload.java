package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * This player is held by Sylar's black hole, or let go (endgame/hole/BlackHole; 2.0 part one). Held: the eruption film
 * plays from {@code film} ticks in (-1 for none, as at a login), then *To be Continued...* stays up. Let go: the screen
 * closes and the game goes on.
 */
public record HeldPayload(boolean held, int film) implements CustomPacketPayload {
    public static final Type<HeldPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "held"));
    public static final StreamCodec<RegistryFriendlyByteBuf, HeldPayload> STREAM_CODEC =
            StreamCodec.composite(ByteBufCodecs.BOOL, HeldPayload::held, ByteBufCodecs.VAR_INT, p -> p.film + 1, (held, film) -> new HeldPayload(held, film - 1));

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(HeldPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.hole.HeldClient.held(payload.held, payload.film));
    }
}

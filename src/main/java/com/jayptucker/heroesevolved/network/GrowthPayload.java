package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * What a regenerating body has grown, for everyone who can see it ({@code regeneration/Growths}): for each of the five parts, what's on
 * it, what else is, and what it's closing over (three bits each: 0 for nothing), and how many ticks ago it was opened and grown.
 */
public record GrowthPayload(int entity, int[] kinds, int[] opened, int[] grown) implements CustomPacketPayload {
    public static final Type<GrowthPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "growth"));
    public static final StreamCodec<RegistryFriendlyByteBuf, GrowthPayload> STREAM_CODEC = StreamCodec.of(
            (b, v) -> { b.writeVarInt(v.entity); for (int i = 0; i < 5; i++) { b.writeVarInt(v.kinds[i]); b.writeVarInt(Math.max(0, v.opened[i])); b.writeVarInt(Math.max(0, v.grown[i])); } },
            b -> {
                int entity = b.readVarInt();
                int[] kinds = new int[5], opened = new int[5], grown = new int[5];
                for (int i = 0; i < 5; i++) { kinds[i] = b.readVarInt(); opened[i] = b.readVarInt(); grown[i] = b.readVarInt(); }
                return new GrowthPayload(entity, kinds, opened, grown);
            });

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    public static void handle(GrowthPayload payload, IPayloadContext context) { context.enqueueWork(() -> com.jayptucker.heroesevolved.regeneration.SeenGrowths.accept(payload, context.player().level().getGameTime())); }
}

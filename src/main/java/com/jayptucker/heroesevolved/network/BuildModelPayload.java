package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.vibe.BreachSnapshot;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * A build from the old world as this client will see it (builds/BuildCopy#look): adrift in space, {@code place} 0 and up
 * being how near the front of everyone's it is and {@code of} how many there are; or below 0, the one about to come down
 * whose fall ({@link BuildFallPayload}) has the id {@code -place}.
 */
public record BuildModelPayload(int place, int of, BreachSnapshot blocks) implements CustomPacketPayload {
    public static final Type<BuildModelPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "build_model"));
    public static final StreamCodec<RegistryFriendlyByteBuf, BuildModelPayload> STREAM_CODEC = StreamCodec.of(
            (b, p) -> { b.writeInt(p.place); b.writeVarInt(p.of); p.blocks.write(b); },
            b -> new BuildModelPayload(b.readInt(), b.readVarInt(), BreachSnapshot.read(b)));

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(BuildModelPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.effects.setpiece.BuildArt.accept(payload));
    }
}

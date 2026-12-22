package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.Nullable;

/** The corners this admin has marked for a build (builds/BuildMarking), and whether their empty hand is marking now. */
public record BuildBoxPayload(boolean marking, @Nullable BlockPos a, @Nullable BlockPos b) implements CustomPacketPayload {
    public static final Type<BuildBoxPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "build_box"));
    public static final StreamCodec<RegistryFriendlyByteBuf, BuildBoxPayload> STREAM_CODEC = StreamCodec.of(
            (b, p) -> { b.writeBoolean(p.marking); b.writeNullable(p.a, BlockPos.STREAM_CODEC); b.writeNullable(p.b, BlockPos.STREAM_CODEC); },
            b -> new BuildBoxPayload(b.readBoolean(), b.readNullable(BlockPos.STREAM_CODEC), b.readNullable(BlockPos.STREAM_CODEC)));

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(BuildBoxPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.BuildBoxClient.accept(payload));
    }
}

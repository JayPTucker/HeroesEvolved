package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.core.Vec3i;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;

/**
 * How big each of the builds is that this player will see adrift in space (builds/BuildSky), theirs first: where all of them
 * hang is worked out from that alone (builds/BuildSpread). What they look like follows, a slice at a time ({@link BuildModelPayload}).
 */
public record BuildSkyPayload(List<Vec3i> sizes) implements CustomPacketPayload {
    public static final Type<BuildSkyPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "build_sky"));
    public static final StreamCodec<RegistryFriendlyByteBuf, BuildSkyPayload> STREAM_CODEC = StreamCodec.of(
            (b, p) -> b.writeCollection(p.sizes, (o, s) -> { o.writeVarInt(s.getX()); o.writeVarInt(s.getY()); o.writeVarInt(s.getZ()); }),
            b -> new BuildSkyPayload(b.readCollection(ArrayList::new, i -> new Vec3i(i.readVarInt(), i.readVarInt(), i.readVarInt()))));

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(BuildSkyPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.effects.setpiece.BuildArt.accept(payload));
    }
}

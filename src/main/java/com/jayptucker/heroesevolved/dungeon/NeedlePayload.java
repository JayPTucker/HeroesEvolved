package com.jayptucker.heroesevolved.dungeon;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.Optional;

/** Where the Ship's Compass points for whoever holds it: their nearest teammate, or nowhere. */
public record NeedlePayload(Optional<GlobalPos> to) implements CustomPacketPayload {
    public static final Type<NeedlePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "needle"));
    public static final StreamCodec<RegistryFriendlyByteBuf, NeedlePayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> buf.writeOptional(p.to, (b, g) -> GlobalPos.STREAM_CODEC.encode(b, g)),
            buf -> new NeedlePayload(buf.readOptional(GlobalPos.STREAM_CODEC::decode)));

    private static volatile Optional<GlobalPos> points = Optional.empty();
    /** On the client: where it points now. */
    public static Optional<GlobalPos> points() { return points; }
    public static void forget() { points = Optional.empty(); }

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    public static void handle(NeedlePayload payload, IPayloadContext context) { context.enqueueWork(() -> points = payload.to); }
}

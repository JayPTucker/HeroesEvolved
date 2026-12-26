package com.jayptucker.heroesevolved.dungeon;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;
import java.util.Optional;

/** Every dungeon standing in the save (so a client seals the same ground), what drags at every compass, and the lighthouse's lamp while it burns. */
public record SealedPayload(List<Sealed.Area> areas, Optional<GlobalPos> pull, Optional<GlobalPos> lamp) implements CustomPacketPayload {
    public static final Type<SealedPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "sealed"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SealedPayload> STREAM_CODEC = StreamCodec.of((buf, p) -> {
        buf.writeCollection(p.areas, (b, a) -> a.write((RegistryFriendlyByteBuf) b));
        buf.writeOptional(p.pull, (b, g) -> GlobalPos.STREAM_CODEC.encode(b, g));
        buf.writeOptional(p.lamp, (b, g) -> GlobalPos.STREAM_CODEC.encode(b, g));
    }, buf -> new SealedPayload(buf.readList(b -> Sealed.Area.read((RegistryFriendlyByteBuf) b)), buf.readOptional(GlobalPos.STREAM_CODEC::decode), buf.readOptional(GlobalPos.STREAM_CODEC::decode)));

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    /** What the client knows drags at its compasses. */
    private static volatile Optional<GlobalPos> pulled = Optional.empty();
    public static Optional<GlobalPos> pulled() { return pulled; }
    /** The lamp this client can see from anywhere by night, and where. */
    private static volatile Optional<GlobalPos> burning = Optional.empty();
    public static Optional<GlobalPos> burning() { return burning; }

    public static void handle(SealedPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> { Sealed.client(payload.areas); pulled = payload.pull; burning = payload.lamp; });
    }
    /** Left the server: the next one says its own. */
    public static void forget() { Sealed.client(List.of()); pulled = Optional.empty(); burning = Optional.empty(); }
}

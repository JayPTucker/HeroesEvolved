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

/** Every dungeon standing in the save (so a client seals the same ground), and what drags at every compass. */
public record SealedPayload(List<Sealed.Area> areas, Optional<GlobalPos> pull) implements CustomPacketPayload {
    public static final Type<SealedPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "sealed"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SealedPayload> STREAM_CODEC = StreamCodec.of((buf, p) -> {
        buf.writeCollection(p.areas, (b, a) -> a.write((RegistryFriendlyByteBuf) b));
        buf.writeOptional(p.pull, (b, g) -> GlobalPos.STREAM_CODEC.encode(b, g));
    }, buf -> new SealedPayload(buf.readList(b -> Sealed.Area.read((RegistryFriendlyByteBuf) b)), buf.readOptional(GlobalPos.STREAM_CODEC::decode)));

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    /** What the client knows drags at its compasses. */
    private static volatile Optional<GlobalPos> pulled = Optional.empty();
    public static Optional<GlobalPos> pulled() { return pulled; }

    public static void handle(SealedPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> { Sealed.client(payload.areas); pulled = payload.pull; });
    }
    /** Left the server: the next one says its own. */
    public static void forget() { Sealed.client(List.of()); pulled = Optional.empty(); }
}

package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * How old a body's four places are ({@code entropy/Places}), sent when one changes. {@code flags}: 1 the hand was laid on
 * its back, 2 the edge has died (what is old will clean itself), 4 it is a wielder worn out. For each {@code entropy/Place}
 * {@code places} packs its state (2 bits: fresh, going, old, gone), what it is made of (4), the place the edge came from
 * plus one (3) and how far through it is, in hundredths; {@code ticks} is how long it still takes (going) or how long it has
 * been so (old, gone). All four fresh clears it.
 */
public record AgedPayload(int body, int seed, int flags, int[] places, int[] ticks) implements CustomPacketPayload {
    public static final Type<AgedPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "aged"));
    public static final StreamCodec<RegistryFriendlyByteBuf, AgedPayload> STREAM_CODEC = StreamCodec.of((b, p) -> {
        b.writeVarInt(p.body); b.writeVarInt(p.seed); b.writeByte(p.flags);
        for (int i = 0; i < 4; i++) { b.writeVarInt(p.places[i]); b.writeVarInt(p.ticks[i]); }
    }, b -> {
        int body = b.readVarInt(), seed = b.readVarInt(), flags = b.readByte();
        int[] places = new int[4], ticks = new int[4];
        for (int i = 0; i < 4; i++) { places[i] = b.readVarInt(); ticks[i] = b.readVarInt(); }
        return new AgedPayload(body, seed, flags, places, ticks);
    });

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(AgedPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.ClientAged.accept(payload));
    }
}

package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * The places {@code body} may cut a door to, hung in an arc before them while they choose ({@code worldwalking/BrokenBlade}):
 * the way they faced as it began, each place's colour, and which one they mean. No colours: they have chosen.
 */
public record WorldcutPayload(int body, float yaw, int[] colours, int picked) implements CustomPacketPayload {
    public static final Type<WorldcutPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "worldcut"));
    public static final StreamCodec<RegistryFriendlyByteBuf, WorldcutPayload> STREAM_CODEC = StreamCodec.of(
            (b, p) -> { b.writeVarInt(p.body); b.writeFloat(p.yaw); b.writeByte(p.colours.length); for (int c : p.colours) b.writeInt(c); b.writeByte(p.picked); },
            b -> { int body = b.readVarInt(); float yaw = b.readFloat(); int[] colours = new int[b.readUnsignedByte()]; for (int i = 0; i < colours.length; i++) colours[i] = b.readInt(); return new WorldcutPayload(body, yaw, colours, b.readByte()); });

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(WorldcutPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.ClientWaymarks.accept(payload));
    }
}

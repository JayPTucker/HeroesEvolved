package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * {@code entity} goes through the mouth known as {@code view} and is at {@code at} from now on (-1: through a door of its own
 * that nobody else sees into). Whoever watches moves their copy there at once, where it would otherwise slide over the land from
 * one door to the other. Told of themselves, a player's eye follows over {@code glide} ticks (0: as the door turns it;
 * below it, out of a door just behind and above where they come out).
 */
public record BreachPassPayload(int entity, int view, Vec3 at, float yaw, float pitch, Vec3 velocity, int glide) implements CustomPacketPayload {
    public static final Type<BreachPassPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "breach_pass"));
    public static final StreamCodec<RegistryFriendlyByteBuf, BreachPassPayload> STREAM_CODEC = StreamCodec.of(
            (b, p) -> { b.writeVarInt(p.entity); b.writeInt(p.view); b.writeVec3(p.at); b.writeFloat(p.yaw); b.writeFloat(p.pitch); b.writeVec3(p.velocity); b.writeByte(p.glide); },
            b -> new BreachPassPayload(b.readVarInt(), b.readInt(), b.readVec3(), b.readFloat(), b.readFloat(), b.readVec3(), b.readByte()));

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(BreachPassPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.BreachWalkClient.passed(payload));
    }
}

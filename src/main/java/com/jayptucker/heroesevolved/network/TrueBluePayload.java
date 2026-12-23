package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * One tick of True Blue ({@code combo/TrueBlue}), to everyone near it: who the two are, how old it is ({@code age} -1:
 * over), the tick it is spent on, which side of the middle the Aurora stands on, where their hands meet, which way they stand, which way it points, how far it reaches
 * and whether something stops it there.
 */
public record TrueBluePayload(int id, int aurora, int sunborn, int age, int spent, int side, Vec3 hands, float stands, float yaw, float pitch,
                              float reach, boolean stopped) implements CustomPacketPayload {
    public static final Type<TrueBluePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "true_blue"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TrueBluePayload> STREAM_CODEC = StreamCodec.of((b, p) -> {
        b.writeVarInt(p.id); b.writeVarInt(p.aurora); b.writeVarInt(p.sunborn); b.writeVarInt(p.age + 1); b.writeVarInt(p.spent); b.writeBoolean(p.side > 0);
        b.writeDouble(p.hands.x); b.writeDouble(p.hands.y); b.writeDouble(p.hands.z);
        b.writeFloat(p.stands); b.writeFloat(p.yaw); b.writeFloat(p.pitch); b.writeFloat(p.reach); b.writeBoolean(p.stopped);
    }, b -> new TrueBluePayload(b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt() - 1, b.readVarInt(), b.readBoolean() ? 1 : -1,
            new Vec3(b.readDouble(), b.readDouble(), b.readDouble()), b.readFloat(), b.readFloat(), b.readFloat(), b.readFloat(), b.readBoolean()));

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(TrueBluePayload payload, IPayloadContext context) { context.enqueueWork(() -> ClientTrueBlue.run(payload)); }
}

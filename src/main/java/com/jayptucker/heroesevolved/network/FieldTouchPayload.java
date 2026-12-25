package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Something came up against force field {@code id} at {@code at}: it rings there, {@code strength} from a hand (.3) to a blast (1). */
public record FieldTouchPayload(int id, Vec3 at, float strength) implements CustomPacketPayload {
    public static final Type<FieldTouchPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "force_field_touch"));
    public static final StreamCodec<FriendlyByteBuf, FieldTouchPayload> STREAM_CODEC = StreamCodec.of((buf, p) -> {
        buf.writeVarInt(p.id);
        buf.writeVec3(p.at);
        buf.writeFloat(p.strength);
    }, buf -> new FieldTouchPayload(buf.readVarInt(), buf.readVec3(), buf.readFloat()));

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(FieldTouchPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.ClientFields.touched(payload.id, payload.at, payload.strength));
    }
}

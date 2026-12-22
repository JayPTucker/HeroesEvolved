package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * A body behind the glass of a Worldwalker's seams ({@code worldwalking/Exile}): hidden here, and drawn tumbling in the
 * old land of {@code land}, drifting {@code way} from where it went in. {@code ticks} 0: it is back. For the player it is
 * about, it is they who tumble.
 */
public record ExilePayload(int body, int land, Vec3 way, int ticks, int age) implements CustomPacketPayload {
    public static final Type<ExilePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "exile"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ExilePayload> STREAM_CODEC = StreamCodec.of((b, p) -> {
        b.writeVarInt(p.body); b.writeVarInt(p.land); b.writeFloat((float) p.way.x); b.writeFloat((float) p.way.y); b.writeFloat((float) p.way.z); b.writeVarInt(p.ticks); b.writeVarInt(p.age);
    }, b -> new ExilePayload(b.readVarInt(), b.readVarInt(), new Vec3(b.readFloat(), b.readFloat(), b.readFloat()), b.readVarInt(), b.readVarInt()));

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(ExilePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.ClientExiles.accept(payload));
    }
}

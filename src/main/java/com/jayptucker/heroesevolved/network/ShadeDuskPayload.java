package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** A patch of ground a Shade has made dark ({@code shade/Dusk}): where it is now, how old, and how long it has left. */
public record ShadeDuskPayload(int id, int body, Vec3 at, float radius, int age, int ticks) implements CustomPacketPayload {
    public static final Type<ShadeDuskPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "shade_dusk"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ShadeDuskPayload> STREAM_CODEC = StreamCodec.of((b, p) -> {
        b.writeVarInt(p.id); b.writeVarInt(p.body); b.writeVec3(p.at); b.writeFloat(p.radius); b.writeVarInt(p.age); b.writeVarInt(p.ticks);
    }, b -> new ShadeDuskPayload(b.readVarInt(), b.readVarInt(), b.readVec3(), b.readFloat(), b.readVarInt(), b.readVarInt()));

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(ShadeDuskPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.shade.Dusk.accept(context.player().level(), payload));
    }
}

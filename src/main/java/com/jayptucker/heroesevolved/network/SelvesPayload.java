package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;

/**
 * To a Duplicator alone: every one of them there is just now, with the hearts each has ({@code duplication/Selves}), so
 * their own screen can draw a small figure for each. Nobody else is told which of them has what.
 */
public record SelvesPayload(float own, int limit, boolean home, List<Self> others) implements CustomPacketPayload {
    /** {@code job}: what it has been told ({@code duplication/One.Job}'s place in the list). */
    public record Self(int entity, float hearts, int job) {}
    public static final Type<SelvesPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "selves"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SelvesPayload> STREAM_CODEC = StreamCodec.of((b, p) -> {
        b.writeFloat(p.own); b.writeByte(p.limit); b.writeBoolean(p.home); b.writeByte(p.others.size());
        for (Self s : p.others) { b.writeVarInt(s.entity); b.writeFloat(s.hearts); b.writeByte(s.job); }
    }, b -> {
        float own = b.readFloat(); int limit = b.readByte(); boolean home = b.readBoolean(); int n = b.readByte();
        List<Self> others = new ArrayList<>(n);
        for (int i = 0; i < n; i++) others.add(new Self(b.readVarInt(), b.readFloat(), b.readByte()));
        return new SelvesPayload(own, limit, home, others);
    });

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    public static void handle(SelvesPayload p, IPayloadContext c) { c.enqueueWork(() -> com.jayptucker.heroesevolved.client.DuplicationClient.selves(p)); }
}

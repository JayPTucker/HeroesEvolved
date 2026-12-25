package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * What a Duplicator's own view does: the paper screen that shuts as they become another of them, whose eyes they are
 * looking out of; and, to everyone, a bridge of their backs, which each client has to know is there to run across.
 */
public record SelvesViewPayload(int kind, int entity, Vec3 from, Vec3 to, int ticks) implements CustomPacketPayload {
    public static final int SCREEN = 0, LOOK = 1, BACK = 2, BRIDGE = 3;
    public static final Type<SelvesViewPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "selves_view"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SelvesViewPayload> STREAM_CODEC = StreamCodec.of((b, p) -> {
        b.writeByte(p.kind); b.writeVarInt(p.entity + 1);
        if (p.kind == BRIDGE) { b.writeVec3(p.from); b.writeVec3(p.to); b.writeVarInt(p.ticks); }
    }, b -> {
        int kind = b.readByte(), entity = b.readVarInt() - 1;
        return kind == BRIDGE ? new SelvesViewPayload(kind, entity, b.readVec3(), b.readVec3(), b.readVarInt()) : new SelvesViewPayload(kind, entity, Vec3.ZERO, Vec3.ZERO, 0);
    });

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    public static void handle(SelvesViewPayload p, IPayloadContext c) { c.enqueueWork(() -> com.jayptucker.heroesevolved.client.DuplicationClient.view(p)); }
}

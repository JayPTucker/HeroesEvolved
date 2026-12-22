package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Sent by a player lying flat, or steering the shadow they have sent ahead: the spot of ground, and the face of the block it is. */
public record ShadeCrawlPayload(boolean scout, Vec3 at, int face) implements CustomPacketPayload {
    public static final Type<ShadeCrawlPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "shade_crawl"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ShadeCrawlPayload> STREAM_CODEC = StreamCodec.of((b, p) -> {
        b.writeBoolean(p.scout); b.writeVec3(p.at); b.writeByte(p.face);
    }, b -> new ShadeCrawlPayload(b.readBoolean(), b.readVec3(), b.readByte()));

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(ShadeCrawlPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer p) || !Double.isFinite(payload.at.lengthSqr())) return;
            if (payload.scout) com.jayptucker.heroesevolved.shade.Scout.crawl(p, payload.at, payload.face);
            else com.jayptucker.heroesevolved.shade.Under.crawl(p, payload.at, payload.face);
        });
    }
}

package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.capture.Cuffs;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** A cuffed player pressed an arrow key to struggle ({@link Cuffs#UP} to {@link Cuffs#RIGHT}). */
public record StrugglePayload(int key) implements CustomPacketPayload {
    public static final Type<StrugglePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "struggle"));
    public static final StreamCodec<ByteBuf, StrugglePayload> STREAM_CODEC = ByteBufCodecs.VAR_INT.map(StrugglePayload::new, StrugglePayload::key);

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(StrugglePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> { if (context.player() instanceof ServerPlayer p) Cuffs.press(p, payload.key); });
    }
}

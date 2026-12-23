package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * The light in the story's Noonday as it is now ({@code reborn/NoonTower}, drawn by {@code client/effects/setpiece/TowerArt}).
 *
 * @param stage  {@link #OUT}: nothing of the story's; {@link #SHINES}: the reactor lit, with somebody against it; {@link #RUNS}: every
 *               lamp out, and the light in the shaft; {@link #PAST}: past the red; {@link #COOLS}: the reactor gone, and the iron door that held it still hot
 * @param origin the first block of its drawing, and {@code turn} how that is turned
 */
public record NoonLightPayload(byte stage, BlockPos origin, byte turn) implements CustomPacketPayload {
    public static final byte OUT = 0, SHINES = 1, RUNS = 2, PAST = 3, COOLS = 4;
    public static final NoonLightPayload NONE = new NoonLightPayload(OUT, BlockPos.ZERO, (byte) 0);

    public static final Type<NoonLightPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "noon_light"));
    public static final StreamCodec<ByteBuf, NoonLightPayload> STREAM_CODEC = StreamCodec.of((buf, p) -> {
        buf.writeByte(p.stage);
        if (p.stage == OUT) return;
        BlockPos.STREAM_CODEC.encode(buf, p.origin);
        buf.writeByte(p.turn);
    }, buf -> {
        byte stage = buf.readByte();
        return stage <= OUT || stage > COOLS ? NONE : new NoonLightPayload(stage, BlockPos.STREAM_CODEC.decode(buf), buf.readByte());
    });

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(NoonLightPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.effects.setpiece.TowerArt.told(payload));
    }
}

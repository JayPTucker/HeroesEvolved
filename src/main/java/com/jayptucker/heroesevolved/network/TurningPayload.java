package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;

/**
 * What the new world's sky shows of turning the flare (turning/Turning): the feet of the masts already turned, where their lights
 * come down ({@link BlockPos#ZERO} while each only stands over its own mast), and what is
 * happening at Noonday: {@link #QUIET} or one more than the stage of {@code NoonFight}, where its drawing starts and how it
 * is turned, how many ticks into the stage it is, how full the field and the light are, and whether it is under the open sky
 * (the story's fight for the way in: there is no dome).
 */
public record TurningPayload(List<BlockPos> masts, BlockPos meet, int stage, BlockPos origin, int turn, int age, float field, float light, boolean open) implements CustomPacketPayload {
    public static final int QUIET = 0;
    public static final Type<TurningPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "turning"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TurningPayload> STREAM_CODEC = StreamCodec.of((buf, p) -> {
        buf.writeVarInt(p.masts.size());
        for (BlockPos at : p.masts) buf.writeBlockPos(at);
        buf.writeBlockPos(p.meet);
        buf.writeByte(p.stage);
        buf.writeBlockPos(p.origin);
        buf.writeByte(p.turn);
        buf.writeVarInt(p.age);
        buf.writeFloat(p.field);
        buf.writeFloat(p.light);
        buf.writeBoolean(p.open);
    }, buf -> {
        int n = Math.min(64, buf.readVarInt());
        List<BlockPos> masts = new ArrayList<>();
        for (int i = 0; i < n; i++) masts.add(buf.readBlockPos());
        return new TurningPayload(masts, buf.readBlockPos(), buf.readByte(), buf.readBlockPos(), buf.readByte(), buf.readVarInt(), buf.readFloat(), buf.readFloat(), buf.readBoolean());
    });

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(TurningPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.TurningClient.set(payload));
    }
}

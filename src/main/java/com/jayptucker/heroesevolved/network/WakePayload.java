package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;

/** What a runner's pulling along, and how far back each one hangs: everyone's own game puts it there, on the runner's own trail. */
public record WakePayload(int runner, List<One> in, boolean cantStop) implements CustomPacketPayload {
    public record One(int id, float back, boolean willing) {
        static final StreamCodec<ByteBuf, One> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, One::id, ByteBufCodecs.FLOAT, One::back, ByteBufCodecs.BOOL, One::willing, One::new);
    }
    public static final Type<WakePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "wake"));
    public static final StreamCodec<ByteBuf, WakePayload> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, WakePayload::runner,
            One.CODEC.apply(ByteBufCodecs.list(32)), WakePayload::in, ByteBufCodecs.BOOL, WakePayload::cantStop, WakePayload::new);
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void send(ServerPlayer p, List<One> in, boolean cantStop) {
        if (p.connection == null) return;
        try { PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, new WakePayload(p.getId(), in, cantStop)); } catch (RuntimeException ignored) {}
    }
    public static void handle(WakePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.ClientWakes.told(payload));
    }
}

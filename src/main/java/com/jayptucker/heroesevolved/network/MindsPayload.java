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

/** Every head this player can see into, and what's in it: for a telepath, and for whichever friends are meant to know. Nobody else is told. */
public record MindsPayload(List<One> minds) implements CustomPacketPayload {
    /** {@code flags}: see the constants. {@code about} is who it's about, or -1; {@code left} is how long whatever was done to it lasts, in ticks. */
    public record One(int id, int kind, int about, int flags, int left) {
        static final StreamCodec<ByteBuf, One> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, One::id, ByteBufCodecs.VAR_INT, One::kind, ByteBufCodecs.VAR_INT, One::about,
                ByteBufCodecs.VAR_INT, One::flags, ByteBufCodecs.VAR_INT, One::left, One::new);
        public boolean is(int flag) { return (flags & flag) != 0; }
    }
    /** It's empty; it was given what it's thinking; read all the way; nobody can take it out; it's about to throw something; it's a friend's reading, not theirs. */
    public static final int EMPTY = 1, GIVEN = 2, DEEP = 4, FIXED = 8, SOON = 16, SHARED = 32;
    public static final int MOST = 48;
    public static final Type<MindsPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "minds"));
    public static final StreamCodec<ByteBuf, MindsPayload> STREAM_CODEC = StreamCodec.composite(One.CODEC.apply(ByteBufCodecs.list(MOST)), MindsPayload::minds, MindsPayload::new);
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void send(ServerPlayer p, List<One> minds) {
        if (p.connection == null) return;
        try { PacketDistributor.sendToPlayer(p, new MindsPayload(minds)); } catch (RuntimeException ignored) {}
    }
    public static void handle(MindsPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.ClientMinds.told(payload));
    }
}

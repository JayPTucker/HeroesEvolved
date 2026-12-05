package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.time.intro.TimeIntroService;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * The Finisher key pressed at one of the Space-Time vision's beats, intent only: {@code SWORD}, reach for Sylar's sword
 * in the held moment; {@code TED}, reach for Ted to take him away. The server checks the scene, the beat and the reach.
 */
public record VisionReachPayload(int beat) implements CustomPacketPayload {
    public static final int SWORD = 0, TED = 1;
    public static final Type<VisionReachPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "vision_reach"));
    public static final StreamCodec<RegistryFriendlyByteBuf, VisionReachPayload> STREAM_CODEC = StreamCodec.of(
            (b, p) -> b.writeVarInt(p.beat), b -> new VisionReachPayload(b.readVarInt()));

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(VisionReachPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer sender) TimeIntroService.reach(sender, payload.beat);
        });
    }
}

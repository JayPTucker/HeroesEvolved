package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.time.TimeSlowService;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * One notch of the mouse wheel while holding Between Seconds (Trello #271): -1 lets time run a step faster, +1 slows it
 * a step further. The server checks the field is the sender's and that the speed is one they have.
 */
public record TimeSpeedInputPayload(int direction) implements CustomPacketPayload {
    public static final Type<TimeSpeedInputPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "time_speed_input"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TimeSpeedInputPayload> STREAM_CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, TimeSpeedInputPayload::direction, TimeSpeedInputPayload::new);

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(TimeSpeedInputPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer sender) context.enqueueWork(() -> TimeSlowService.shift(sender, payload.direction()));
    }
}

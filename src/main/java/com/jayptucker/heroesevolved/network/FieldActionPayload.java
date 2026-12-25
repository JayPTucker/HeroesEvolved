package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.forcefield.FieldActions;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** A button of the Force Field Generator's screen was pressed ({@code LOOK}: nothing was, the screen only wants to be up to date). */
public record FieldActionPayload(BlockPos at, What what, int value) implements CustomPacketPayload {
    public enum What { LOOK, REACH, ON, ANYONE, UPGRADE }

    public static final Type<FieldActionPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "force_field_action"));
    public static final StreamCodec<FriendlyByteBuf, FieldActionPayload> STREAM_CODEC = StreamCodec.of((buf, p) -> {
        buf.writeBlockPos(p.at);
        buf.writeEnum(p.what);
        buf.writeByte(p.value);
    }, buf -> new FieldActionPayload(buf.readBlockPos(), buf.readEnum(What.class), buf.readByte()));

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(FieldActionPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> { if (context.player() instanceof ServerPlayer p) FieldActions.press(p, payload); });
    }
}

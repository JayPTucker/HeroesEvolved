package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.outpost.OutpostStructure;
import com.jayptucker.heroesevolved.reborn.LastNightGeometry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * The shield over the last night, as it is now ({@code reborn/LastNight}, drawn by {@code client/effects/setpiece/LastNightArt}).
 *
 * @param on      whether there is one
 * @param growths how often it has grown, and {@code aurora} and {@code sunborn} how full the two rings are, 0 to 1
 * @param held    whether he has hold of one of the three ribbons
 * @param floor   whether it lies out from the balcony as a floor
 */
public record ShieldPayload(boolean on, BlockPos origin, int turn, int growths, float aurora, float sunborn, boolean held, boolean floor) implements CustomPacketPayload {
    public static final ShieldPayload NONE = new ShieldPayload(false, BlockPos.ZERO, 0, 0, 0, 0, false, false);

    public static final Type<ShieldPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "last_shield"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ShieldPayload> STREAM_CODEC = StreamCodec.of((buf, p) -> {
        buf.writeBoolean(p.on);
        if (!p.on) return;
        buf.writeBlockPos(p.origin);
        buf.writeByte(p.turn);
        buf.writeByte(p.growths);
        buf.writeFloat(p.aurora);
        buf.writeFloat(p.sunborn);
        buf.writeBoolean(p.held);
        buf.writeBoolean(p.floor);
    }, buf -> buf.readBoolean() ? new ShieldPayload(true, buf.readBlockPos(), buf.readByte(), buf.readByte(), buf.readFloat(), buf.readFloat(), buf.readBoolean(), buf.readBoolean()) : NONE);

    public OutpostStructure.Site site() { return LastNightGeometry.site(origin, turn); }

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(ShieldPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.ShieldClient.set(payload));
    }
}

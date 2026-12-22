package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Whether a player has Hiro's sword, and so its sheath on their back ({@code sword/Katana}, {@code client/SwordBackLayer}). */
public record SwordWornPayload(int entity, boolean worn) implements CustomPacketPayload {
    public static final Type<SwordWornPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "sword_worn"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SwordWornPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SwordWornPayload::entity, ByteBufCodecs.BOOL, SwordWornPayload::worn, SwordWornPayload::new);

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(SwordWornPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ClientSwordWorn.set(payload.entity(), payload.worn()));
    }
}

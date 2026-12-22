package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.mojang.authlib.GameProfile;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;

/**
 * A player standing in another world, seen through a seam ({@code worldwalking/Glimpse}): behind the seams that look on
 * {@code land}, at {@code at} as this world would have it. {@code worn} is what they wear and hold, by {@link EquipmentSlot},
 * or empty when it is as it was.
 */
public record StayedPayload(int land, GameProfile who, Vec3 at, float yaw, float pitch, boolean crouched, List<ItemStack> worn) implements CustomPacketPayload {
    public static final Type<StayedPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "stayed"));
    public static final StreamCodec<RegistryFriendlyByteBuf, StayedPayload> STREAM_CODEC = StreamCodec.of((b, p) -> {
        b.writeVarInt(p.land); b.writeUUID(p.who.getId()); b.writeUtf(p.who.getName(), 64); b.writeVec3(p.at); b.writeFloat(p.yaw); b.writeFloat(p.pitch); b.writeBoolean(p.crouched);
        b.writeVarInt(p.worn.size());
        for (ItemStack stack : p.worn) ItemStack.OPTIONAL_STREAM_CODEC.encode(b, stack);
    }, b -> {
        int land = b.readVarInt();
        GameProfile who = new GameProfile(b.readUUID(), b.readUtf(64));
        Vec3 at = b.readVec3();
        float yaw = b.readFloat(), pitch = b.readFloat();
        boolean crouched = b.readBoolean();
        List<ItemStack> worn = new ArrayList<>();
        for (int i = Math.min(8, b.readVarInt()); i > 0; i--) worn.add(ItemStack.OPTIONAL_STREAM_CODEC.decode(b));
        return new StayedPayload(land, who, at, yaw, pitch, crouched, worn);
    });

    public static StayedPayload of(int land, ServerPlayer p, Vec3 moved, boolean dressed) {
        List<ItemStack> worn = new ArrayList<>();
        if (dressed) for (EquipmentSlot slot : EquipmentSlot.values()) worn.add(slot == EquipmentSlot.BODY ? ItemStack.EMPTY : p.getItemBySlot(slot).copy());
        return new StayedPayload(land, new GameProfile(p.getUUID(), p.getGameProfile().getName()), p.position().add(moved), p.getYHeadRot(), p.getXRot(), p.isCrouching(), worn);
    }

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(StayedPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.effects.setpiece.StayedView.accept(payload));
    }
}

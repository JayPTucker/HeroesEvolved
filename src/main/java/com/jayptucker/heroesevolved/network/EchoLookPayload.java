package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;
import java.util.UUID;

/**
 * How someone looked when Read the Vibe's memory of them was made (Trello #287): who they were (a player's profile,
 * for their skin) and what they wore and held, head to feet then both hands. Sent privately just before the
 * {@code VIBE_ECHO} piece standing at {@code at}, so a ghost wears its armour even when that body has gone.
 */
public record EchoLookPayload(Vec3 at, UUID profile, String name, List<ItemStack> gear) implements CustomPacketPayload {
    public static final UUID NOBODY = new UUID(0, 0);
    /**
     * The longest name that travels: a real player's. Another mod's fake player can carry a longer one, which would
     * fail to encode and drop the reader from the server ({@code vibe/VibeSight}'s {@code Look.of} cuts it to this).
     */
    public static final int NAME_LENGTH = 16;
    public static final Type<EchoLookPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "echo_look"));
    private static final StreamCodec<RegistryFriendlyByteBuf, Vec3> VEC = StreamCodec.composite(
            ByteBufCodecs.DOUBLE, Vec3::x, ByteBufCodecs.DOUBLE, Vec3::y, ByteBufCodecs.DOUBLE, Vec3::z, Vec3::new);
    public static final StreamCodec<RegistryFriendlyByteBuf, EchoLookPayload> STREAM_CODEC = StreamCodec.composite(
            VEC, EchoLookPayload::at,
            UUIDUtil.STREAM_CODEC, EchoLookPayload::profile,
            ByteBufCodecs.stringUtf8(NAME_LENGTH), EchoLookPayload::name,
            ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list(6)), EchoLookPayload::gear,
            EchoLookPayload::new);

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(EchoLookPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.effects.VibeEchoes.look(payload));
    }
}

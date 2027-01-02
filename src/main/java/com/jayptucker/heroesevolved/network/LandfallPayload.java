package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Player {@code who} is coming down into the new world (newworld/Landfall): {@link #FALLING} out of the sky toward
 * {@code at} (the ground the fall is aimed at), {@link #STRUCK} the ground at {@code at}, or {@link #DONE} (on their own).
 * {@link #TITLED}: struck, and the volume's title comes after ({@code client/newworld/VolumeTitle}); {@link #TITLE}: lying
 * there already, for a showing of the title alone. {@link #LOADING}: {@link #FALLING}, but first
 * the loading fall, for as long as their game takes to load the land ({@code client/newworld/LoadingFall}). {@code throne} is how
 * long the scene in the throne room keeps them down after that ({@code client/newworld/ThroneFilm}; 0 without it), and
 * {@link #THRONE} is lying there already, for a showing of that scene alone.
 * {@link #WAITING}: the loading fall has begun, and there is nowhere to fall to yet: it goes on until {@link #LOADING} says where ({@code newworld/Beginning}).
 * Sent to them (who film it) and to whoever sees them (who see their body fall: render/FreefallPoseRenderer).
 */
public record LandfallPayload(int who, int stage, Vec3 at, int throne) implements CustomPacketPayload {
    public static final int FALLING = 0, STRUCK = 1, DONE = 2, TITLED = 3, TITLE = 4, LOADING = 5, THRONE = 6, WAITING = 7;
    /** {@code throne} of a {@link #DONE} that ends a showing: they are back where they were, and nothing of it goes on. */
    public static final int WAS_SHOWN = 1;
    public static final Type<LandfallPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "landfall"));
    public static final StreamCodec<RegistryFriendlyByteBuf, LandfallPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, LandfallPayload::who, ByteBufCodecs.VAR_INT, LandfallPayload::stage,
            ByteBufCodecs.DOUBLE, p -> p.at.x, ByteBufCodecs.DOUBLE, p -> p.at.y, ByteBufCodecs.DOUBLE, p -> p.at.z, ByteBufCodecs.VAR_INT, LandfallPayload::throne,
            (who, stage, x, y, z, throne) -> new LandfallPayload(who, stage, new Vec3(x, y, z), throne));

    /** To {@code p} and everyone who sees them. */
    public static void send(net.minecraft.server.level.ServerPlayer p, int stage, Vec3 at) { send(p, stage, at, 0); }
    public static void send(net.minecraft.server.level.ServerPlayer p, int stage, Vec3 at, int throne) {
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, new LandfallPayload(p.getId(), stage, at, throne));
    }

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(LandfallPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.newworld.LandfallClient.heard(payload.who, payload.stage, payload.at, payload.throne));
    }
}

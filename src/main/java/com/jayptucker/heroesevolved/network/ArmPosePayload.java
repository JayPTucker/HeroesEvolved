package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.Gestures;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Tells clients how a player is holding their arms for a power. A zero
 * duration clears the pose. Sent to everyone tracking the player, and the
 * player themself for third-person and first-person views.
 */
public record ArmPosePayload(
        int entityId,
        ArmPose pose,
        int durationTicks,
        /** The other way round: a mimic doing somebody's punch with the other hand. */
        boolean mirrored
) implements CustomPacketPayload {
    public static final Type<ArmPosePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(
                    HeroesEvolved.MOD_ID,
                    "arm_pose"
            ));

    private static final StreamCodec<RegistryFriendlyByteBuf, ArmPose> POSE_CODEC =
            ByteBufCodecs.VAR_INT.<RegistryFriendlyByteBuf>cast().map(
                    index -> ArmPose.values()[Math.floorMod(index, ArmPose.values().length)],
                    ArmPose::ordinal
            );

    public static final StreamCodec<
            RegistryFriendlyByteBuf,
            ArmPosePayload
    > STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT,
            ArmPosePayload::entityId,
            POSE_CODEC,
            ArmPosePayload::pose,
            ByteBufCodecs.VAR_INT,
            ArmPosePayload::durationTicks,
            ByteBufCodecs.BOOL,
            ArmPosePayload::mirrored,
            ArmPosePayload::new
    );

    public ArmPosePayload(int entityId, ArmPose pose, int durationTicks) { this(entityId, pose, durationTicks, false); }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ArmPosePayload payload, IPayloadContext context) {
        ClientArmPoseState.set(payload.entityId(), payload.pose(),
                payload.durationTicks(), payload.mirrored());
    }

    /** The gesture the server last sent for each player, and the game ticks it began and ends on. */
    private record Shown(ArmPose pose, long since, long until, boolean mirrored) {}
    private static final java.util.Map<ServerPlayer, Shown> SHOWN = new java.util.WeakHashMap<>();

    /** A gesture still playing, and its age in ticks. */
    public record Playing(ArmPose pose, float age) {}

    /** The gesture still playing for {@code player} and how old it is, or null. */
    public static Playing gesture(ServerPlayer player) {
        Shown shown = SHOWN.get(player);
        if (shown == null || player.getServer() == null) return null;
        long now = player.getServer().overworld().getGameTime();
        return shown.until <= now ? null : new Playing(shown.pose, now - shown.since);
    }

    /**
     * The gesture still playing for {@code player}, or null. A held pose re-sent on a timer (a stance) asks this first,
     * so it takes over only once a move's own gesture has finished, instead of cutting it off half-way.
     */
    public static ArmPose playing(ServerPlayer player) {
        Playing playing = gesture(player);
        return playing == null ? null : playing.pose();
    }

    /** Whether the gesture they're showing is somebody else's done with the other hand. */
    public static boolean mirrored(ServerPlayer player) { return gesture(player) != null && SHOWN.get(player).mirrored; }

    /** Holds a pose for a while, e.g. the moment a blast leaves the hand. */
    public static void show(ServerPlayer player, ArmPose pose, int durationTicks) { show(player, pose, durationTicks, false); }
    public static void show(ServerPlayer player, ArmPose pose, int durationTicks, boolean mirrored) {
        remember(player, pose, durationTicks, mirrored);
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(
                player,
                new ArmPosePayload(player.getId(), pose, durationTicks, mirrored)
        );
    }

    /** The same for everyone but the player, who began it on their own screen already ({@code sword/Katana}). */
    public static void showOthers(ServerPlayer player, ArmPose pose, int durationTicks) {
        remember(player, pose, durationTicks, false);
        PacketDistributor.sendToPlayersTrackingEntity(player, new ArmPosePayload(player.getId(), pose, durationTicks));
    }

    private static void remember(ServerPlayer player, ArmPose pose, int durationTicks, boolean mirrored) {
        if (player.getServer() != null) {
            long now = player.getServer().overworld().getGameTime();
            Playing playing = gesture(player);
            boolean same = playing != null && playing.pose() == pose;
            // A negative length ends only its own gesture, as it does on the client, never a newer one.
            if (durationTicks > 0)
                SHOWN.put(player, new Shown(pose, same && Gestures.held(pose) ? SHOWN.get(player).since : now, now + durationTicks, mirrored));
            else if (durationTicks == 0 || same) SHOWN.remove(player);
        }
    }

    /** Drops any pose at once, e.g. when a held power is released. */
    public static void clear(ServerPlayer player) {
        show(player, ArmPose.TWO_HANDS, 0);
    }

    /** Ends one gesture without dropping a newer pose started by a different action. */
    public static void clearIf(ServerPlayer player, ArmPose pose) {
        show(player, pose, -1);
    }
}

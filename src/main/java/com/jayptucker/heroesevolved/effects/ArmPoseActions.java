package com.jayptucker.heroesevolved.effects;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import net.minecraft.server.level.ServerPlayer;

import java.util.Map;

/**
 * How the arms move for actions that send no gesture of their own, applied
 * after they succeed. <b>Never list an action that poses itself:</b> this
 * runs last, so it would replace that gesture on the same tick. Induced
 * Radioactivity's rows did exactly that after its rework, and its Meltdown
 * Beam dropped its arms after 15 ticks while the beam was still firing.
 */
public final class ArmPoseActions {
    private record Pose(ArmPose pose, int ticks) {
    }

    private static final Map<String, Pose> POSES = Map.ofEntries(
            Map.entry("time_blink", new Pose(ArmPose.TIME_BLINK, 6)),
            Map.entry("time_slow", new Pose(ArmPose.TIME_STILL, 20)),
            Map.entry("time_stop", new Pose(ArmPose.TIME_STILL, 30)),
            Map.entry("time_rewind", new Pose(ArmPose.TIME_WIND, 20)),
            Map.entry("temporal_snapshot", new Pose(ArmPose.TIME_FRAME, 25)),
            Map.entry("telepathy_read_mind", new Pose(ArmPose.TELE_READ, 20)),
            Map.entry("telepathy_suggestion", new Pose(ArmPose.TELE_SUGGEST, 20)),
            Map.entry("telepathy_mind_link", new Pose(ArmPose.TELE_LINK, 24)),
            Map.entry("telepathy_puppet", new Pose(ArmPose.TELE_PUPPET, 40)),
            Map.entry("telepathy_nightmare", new Pose(ArmPose.TELE_NIGHTMARE, 24))
    );

    private ArmPoseActions() {
    }

    public static void onAction(ServerPlayer player, String actionPath) {
        Pose pose = POSES.get(actionPath);
        if (pose != null) {
            ArmPosePayload.show(player, pose.pose(), pose.ticks());
        }
    }
}

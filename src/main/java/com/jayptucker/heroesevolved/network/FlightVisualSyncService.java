package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.flight.FlightService;
import com.jayptucker.heroesevolved.flight.FlightDynamicsService;
import com.jayptucker.heroesevolved.flight.DiveBombService;
import com.jayptucker.heroesevolved.flight.FlightSkillService;
import com.jayptucker.heroesevolved.pyro.PyroFlightService;
import com.jayptucker.heroesevolved.pyro.PyroService;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

public final class FlightVisualSyncService {
    private FlightVisualSyncService() {
    }

    public static void syncToTrackingPlayers(ServerPlayer player) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, state(player));
    }

    public static void syncToPlayer(ServerPlayer flyingPlayer, ServerPlayer receivingPlayer) {
        PacketDistributor.sendToPlayer(receivingPlayer, state(flyingPlayer));
    }

    private static FlightVisualStatePayload state(ServerPlayer player) {
        if (PyroFlightService.isFlying(player)) {
            int fireTelemetry = Math.clamp((int) Math.round(PyroFlightService.momentum(player)), 0, 100)
                    | (PyroFlightService.isChargingBoost(player) ? 128 : 0)
                    | (PyroFlightService.isDiving(player) ? 256 : 0)
                    | 32768
                    | (PyroService.isBlue(player) ? 65536 : 0)
                    | (PyroFlightService.isBoosting(player) ? 131072 : 0)
                    | (PyroFlightService.isTakingOff(player) ? FlightVisualStatePayload.TAKEOFF : 0)
                    | (PyroFlightService.isPlunging(player) ? FlightVisualStatePayload.DIVE_RELEASED : 0);
            return new FlightVisualStatePayload(player.getId(), PyroFlightService.visualPoseActive(player),
                    false, true, PyroFlightService.speedStep(player), fireTelemetry);
        }
        var flight = player.getData(ModDataAttachments.PLAYER_FLIGHT.get());
        return new FlightVisualStatePayload(player.getId(),
                flight.visualPoseActive() || DiveBombService.isDiving(player)
                || FlightDynamicsService.isBursting(player) || FlightSkillService.isRolling(player)
                || flight.launchTicksRemaining() > 0 || com.jayptucker.heroesevolved.flight.SkyhookLift.isLifting(player)
                || com.jayptucker.heroesevolved.combat.Ultimates.run(player) instanceof com.jayptucker.heroesevolved.flight.FlightUltimates.Stratosphere sky && sky.flown(),
                FlightService.isCycloneActive(player), flight.flightEnabled(), flight.speedStep(), telemetry(player));
    }

    // Seven bits of Momentum, charge/dive/roll flags, then four bits of roll age (0..12).
    private static int telemetry(ServerPlayer player) {
        return Math.clamp((int) Math.round(FlightDynamicsService.momentum(player)), 0, 100)
                | (FlightDynamicsService.isCharging(player) ? 128 : 0)
                | (DiveBombService.isDiving(player) ? 256 : 0)
                | (FlightSkillService.isRolling(player) ? 512 : 0)
                | (Math.clamp((int) Math.round(FlightSkillService.rollProgress(player) * 12), 0, 12) << 10)
                | (FlightSkillService.isRolling(player) && FlightSkillService.rollDirection(player) < 0 ? 16384 : 0)
                | (player.getData(ModDataAttachments.PLAYER_FLIGHT.get()).launchTicksRemaining() > 0 ? FlightVisualStatePayload.TAKEOFF : 0)
                | (FlightDynamicsService.isBursting(player) ? FlightVisualStatePayload.BURST : 0)
                | (DiveBombService.isPlunging(player) ? FlightVisualStatePayload.DIVE_RELEASED : 0)
                | (FlightSkillService.isChanneling(player) ? FlightVisualStatePayload.VACUUM : 0)
                | (FlightSkillService.hasWideVacuum(player) ? FlightVisualStatePayload.WIDE_VACUUM : 0)
                | (FlightSkillService.isFlipping(player) ? FlightVisualStatePayload.FLIP : 0)
                | (com.jayptucker.heroesevolved.flight.SoundBarrier.ready(player) ? FlightVisualStatePayload.BARRIER_READY : 0)
                | (com.jayptucker.heroesevolved.flight.SkyhookLift.isSpinning(player) ? FlightVisualStatePayload.SKYHOOK_SPIN
                    | com.jayptucker.heroesevolved.flight.SkyhookLift.throwIndex(player) << FlightVisualStatePayload.SKYHOOK_DIRECTION_SHIFT : 0);
    }
}

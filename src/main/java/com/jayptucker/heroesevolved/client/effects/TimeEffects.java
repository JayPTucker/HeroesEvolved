package com.jayptucker.heroesevolved.client.effects;

import com.jayptucker.heroesevolved.network.AbilityEffectPayload.Kind;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;

/**
 * The old cues of Space-Time ({@code AbilityEffects}), sent from all over the mod, each turned into the set piece that draws it now
 * ({@code setpiece/TimeArt}); a field's own ground is {@code setpiece/TimeFieldArt}'s, and a blast bent time has hold of is {@link TimeFires}'s to
 * remember and {@code setpiece/TimeWellArt}'s to draw.
 */
final class TimeEffects {
    private TimeEffects() {}

    static boolean play(ClientLevel level, Kind kind, Vec3 origin, Vec3 target, float size, boolean detail) {
        switch (kind) {
            case TEMPORAL_FIELD -> piece(Piece.TIME_TAKES, origin, target, size, 0);
            case TEMPORAL_BURST -> piece(Piece.TIME_BURST, origin, target, size, 0);
            case TEMPORAL_REWIND -> { if (origin.distanceToSqr(target) > 1.0E-4) piece(Piece.TIME_ROAD, origin, target, size, 0); }
            case TIME_FOLD -> piece(Piece.TIME_HOLE, origin, target, size, 0);
            case TIME_SLOW_PULSE, TIME_STOP_PULSE -> piece(Piece.TIME_PULSE, origin, target, size, kind == Kind.TIME_STOP_PULSE ? 1 : 0);
            case TIME_REWIND_ARRIVE -> piece(Piece.TIME_ARRIVE, origin, target, size, 0);
            case TIME_BLAST -> TimeFires.heard(level, origin, target, size);
            default -> { return false; }
        }
        return true;
    }

    private static void piece(Piece piece, Vec3 origin, Vec3 target, float size, int seed) {
        SetPieceClient.play(piece, origin, target, Math.clamp(size, .05F, 64), -1, seed == 0 && piece != Piece.TIME_PULSE ? origin.hashCode() : seed);
    }
}

package com.jayptucker.heroesevolved.client.effects;

import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient;
import com.jayptucker.heroesevolved.network.AbilityEffectPayload.Kind;
import com.jayptucker.heroesevolved.styles.Piece;
import java.util.List;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/**
 * Superspeed's old one-off effects, for whoever still sends one: gifted mobs, awakenings, story actors, Perception's field and a few of
 * the run's own (a landing, a wall). Each is shown as the piece of the wake it's nearest to ({@code setpiece/TowArt}), so a fast mob and a
 * fast player leave the same air behind them. A new move sends its {@code Piece.WAKE_*} itself.
 */
final class SpeedEffects {
    private static final int GOLD = 0xF3B53A, AIR = 0xDADFE0;
    private static final Vec3 UP = new Vec3(0, 1, 0);
    private SpeedEffects() {}

    static boolean play(ClientLevel level, Kind kind, Vec3 origin, Vec3 target, float size, boolean detail) {
        Vec3 way = target.subtract(origin);
        way = way.lengthSqr() < 1e-4 ? UP : way.normalize();
        switch (kind) {
            case SPEED_TRAIL -> piece(Piece.WAKE_DASH, origin, target, .55F * size);
            case SPEED_ZIP, SPEED_STREAK, SPEED_SLIPSTREAM -> piece(Piece.WAKE_DASH, origin, target, .8F);
            case SPEED_BOLT, SPEED_THROW -> piece(Piece.WAKE_DASH, origin, target, .3F);
            case SPEED_BURST -> piece(Piece.WAKE_OFF, origin, origin.add(UP), Mth.clamp(size * .45F, .3F, 2));
            case SPEED_BOOM -> piece(Piece.WAKE_OFF, origin, origin.add(way), Mth.clamp(size * .55F, .3F, 2));
            case SPEED_IMPACT, SPEED_VIBRATE -> piece(Piece.WAKE_HITS, target, target.add(way), Mth.clamp(size * .6F, .35F, 2));
            case SPEED_STRIKE -> { piece(Piece.WAKE_DASH, origin, target, .8F); piece(Piece.WAKE_HITS, target, target.add(way), Mth.clamp(size * .8F, .5F, 2)); }
            case SPEED_DODGE -> { piece(Piece.WAKE_DASH, origin, target, .7F); piece(Piece.WAKE_SKID, origin, target, .8F); }
            case SPEED_AURA -> piece(Piece.WAKE_OFF, origin, origin.add(UP), .3F);
            case SPEED_VORTEX -> piece(Piece.WAKE_RING, origin, origin.add(UP), Math.max(1.2F, size * .8F));
            case SPEED_CYCLONE -> piece(Piece.WAKE_LAP, origin, origin.add(UP), size);
            case SPEED_FOCUS -> piece(Piece.WAKE_STEP, origin, origin.add(UP), 1);
            case SPEED_PULSE -> piece(Piece.WAKE_OFF, origin, origin.add(UP), Mth.clamp(size * .22F, .8F, 3));
            case SPEED_PERCEPTION -> perception(origin, size, level.random, detail);
            case SPEED_MIRAGE -> mirage(level, origin, detail);
            default -> { return false; }
        }
        return true;
    }
    private static void piece(Piece piece, Vec3 from, Vec3 to, float scale) { SetPieceClient.play(piece, from, to, scale, -1, (int) (from.x * 31 + from.z * 17)); }

    /**
     * Perception, where it began: whatever was in the air has stopped in it. Short strokes of air hung every way round the spot, hardly
     * drifting, and one gold ring on the ground. The field's real edge, far beyond, is drawn every tick from the field picture
     * ({@link TimeEffects#edges}).
     */
    private static void perception(Vec3 feet, float size, RandomSource random, boolean detail) {
        // Unknown for a tick as it starts (the field picture follows the piece).
        float field = com.jayptucker.heroesevolved.client.ClientTimeFlow.radiusAt(feet, -1), radius = Math.clamp(field > 0 ? field : size, 2, 16);
        LightningRenderer.stroke(LightningRenderer.circle(feet.add(0, .06, 0), new Vec3(1, 0, 0), new Vec3(0, 0, 1), Math.min(radius * .4, 3), 48), .05F, .04F, GOLD, .5F, 14, 0);
        for (int i = 0; i < (detail ? 18 : 6); i++) {
            double angle = random.nextDouble() * Math.PI * 2, distance = 1.4 + random.nextDouble() * (radius - 1.4), lean = random.nextDouble() * .7 - .35;
            Vec3 at = feet.add(Math.cos(angle) * distance, .3 + random.nextDouble() * 2.3, Math.sin(angle) * distance), along = new Vec3(-Math.sin(angle + lean), 0, Math.cos(angle + lean)).scale(.35 + random.nextDouble() * .5);
            LightningRenderer.stroke(List.of(at.subtract(along), at.add(0, .05, 0), at.add(along)), .03F, .015F, i % 5 == 0 ? GOLD : AIR, .55F, 18, random.nextInt(6));
        }
    }

    /** In several places at once: pictures of them stood round where they really are, facing every way. */
    private static void mirage(ClientLevel level, Vec3 feet, boolean detail) {
        long now = level.getGameTime();
        for (int i = 0; i < (detail ? 3 : 1); i++) {
            // Placed by the clock, not the random source: every viewer sees the same crowd.
            double angle = (now % 24000 * .77 + i * 2.1) % (Math.PI * 2), distance = 1.2 + ((now * 31 + i * 17) % 13) / 10.0;
            Vec3 spot = feet.add(Math.cos(angle) * distance, 0, Math.sin(angle) * distance);
            SpeedAfterimages.at(feet, spot, (now * 47 + i * 120) % 360);
            if (now % 3 == 0) piece(Piece.WAKE_DASH, feet, spot, .4F);
        }
    }
}

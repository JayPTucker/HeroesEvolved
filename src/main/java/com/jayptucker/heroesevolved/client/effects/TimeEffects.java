package com.jayptucker.heroesevolved.client.effects;

import com.jayptucker.heroesevolved.client.ClientTimeFlow;
import com.jayptucker.heroesevolved.network.AbilityEffectPayload.Kind;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * The old cues of Space-Time ({@code AbilityEffects}), sent from all over the mod, each turned into the set piece that draws it now
 * ({@code setpiece/TimeArt}); a field's own ground is {@code setpiece/TimeFieldArt}'s. What is still drawn here is a blast that bent time
 * has hold of ({@link com.jayptucker.heroesevolved.time.TimeBlasts}): that is fire, not clockwork.
 */
final class TimeEffects {
    private static final Vec3 UP = new Vec3(0, 1, 0);
    private static final int GOLD = 0xFFC04D, DEEP = 0x5B3FD1, ICE = 0xD2CAFF;
    /** A blast's fire, held or crawling: the heat of it, and the white of its heart. */
    static final int FLAME = 0xFF6A1F, EMBER = 0xFFB050, WHITE = 0xFFFFFF;

    private TimeEffects() {}

    static boolean play(ClientLevel level, Kind kind, Vec3 origin, Vec3 target, float size, boolean detail) {
        switch (kind) {
            case TEMPORAL_FIELD -> piece(Piece.TIME_TAKES, origin, target, size, 0);
            case TEMPORAL_BURST -> piece(Piece.TIME_BURST, origin, target, size, 0);
            case TEMPORAL_REWIND -> { if (origin.distanceToSqr(target) > 1.0E-4) piece(Piece.TIME_ROAD, origin, target, size, 0); }
            case TIME_FOLD -> piece(Piece.TIME_HOLE, origin, target, size, 0);
            case TIME_SLOW_PULSE, TIME_STOP_PULSE -> piece(Piece.TIME_PULSE, origin, target, size, kind == Kind.TIME_STOP_PULSE ? 1 : 0);
            case TIME_REWIND_ARRIVE -> piece(Piece.TIME_ARRIVE, origin, target, size, 0);
            case TIME_BLAST -> blast(level, origin, target, size);
            default -> { return false; }
        }
        return true;
    }

    private static void piece(Piece piece, Vec3 origin, Vec3 target, float size, int seed) {
        SetPieceClient.play(piece, origin, target, Math.clamp(size, .05F, 64), -1, seed == 0 && piece != Piece.TIME_PULSE ? origin.hashCode() : seed);
    }

    // ------------------------------------------------------------------
    // Blasts in bent time (TimeBlasts)
    // ------------------------------------------------------------------

    /** What this client knows of a blast bent time took in hand, carried on between cues at the place's own rate. */
    private static final class Blast {
        final Vec3 center;
        final double reach;
        double front;
        boolean held;
        long seen;
        /** Its frozen flames point the same way every tick. */
        final long seed;

        Blast(Vec3 center, double reach) {
            this.center = center;
            this.reach = reach;
            this.seed = center.hashCode();
        }
    }

    private static final java.util.Map<Vec3, Blast> BLASTS = new java.util.HashMap<>();
    /** A blast whose cues stop (out of range, or the server lost it) is forgotten after this many ticks. */
    private static final int BLAST_STALE = 25;

    /** A blast's cue: the target's height over its heart says whether it is held, spreading (and how far) or gone off. */
    private static void blast(ClientLevel level, Vec3 center, Vec3 target, float reach) {
        double height = target.y - center.y;
        if (height < 0) {
            Blast was = BLASTS.remove(center);
            blastEnd(center, was == null ? reach : was.reach, was != null && was.held);
            return;
        }
        Blast blast = BLASTS.computeIfAbsent(center, at -> new Blast(at, reach));
        blast.seen = level.getGameTime();
        blast.held = height < com.jayptucker.heroesevolved.time.TimeBlasts.CUE_FRONT;
        if (!blast.held) blast.front = height - com.jayptucker.heroesevolved.time.TimeBlasts.CUE_FRONT;
    }

    /**
     * Every blast this client knows of, redrawn each tick as held strokes: a fireball hanging still where time is stopped,
     * a shell spreading at {@link com.jayptucker.heroesevolved.time.TimeGeometry#blastStep} where it is slowed (the
     * server breaks blocks and strikes creatures as that same front reaches them).
     */
    static void blasts(ClientLevel level) {
        if (BLASTS.isEmpty()) return;
        long now = level.getGameTime();
        BLASTS.values().removeIf(b -> now - b.seen > BLAST_STALE || b.front >= b.reach);
        for (Blast blast : BLASTS.values()) {
            if (!blast.held) blast.front = Math.min(blast.reach,
                    blast.front + com.jayptucker.heroesevolved.time.TimeGeometry.blastStep(ClientTimeFlow.rate(blast.center)));
            LightningRenderer.hold(blast, () -> {
                if (blast.held) fireball(blast);
                else shell(blast);
            });
        }
    }

    /** The fireball of a blast at its heart: almost a third of its reach across, never smaller than a block. */
    private static double fireballRadius(double reach) { return Math.clamp(reach * 0.3, 1.0, 5.0); }

    /**
     * A blast held in stopped time: a white heart in a ball of fire (rings round it every way, so it reads as round from
     * anywhere), flames thrown out and frozen mid-reach, and a thin violet ring of glass round its middle, the sign that
     * time holds it. Nothing moves.
     */
    private static void fireball(Blast blast) {
        Vec3 c = blast.center;
        double r = fireballRadius(blast.reach);
        LightningRenderer.star(c, (float) (r * 0.6), WHITE, 1F, 1, 0);
        LightningRenderer.star(c, (float) (r * 1.0), EMBER, 0.85F, 1, 0);
        LightningRenderer.star(c, (float) (r * 1.3), FLAME, 0.5F, 1, 0);
        Vec3 x = new Vec3(1, 0, 0), z = new Vec3(0, 0, 1);
        float width = (float) Math.clamp(r * 0.06, 0.07, 0.25);
        for (int i = 0; i < 6; i++) {
            double turn = i * Math.PI / 6;
            ring(c, new Vec3(Math.cos(turn), 0, Math.sin(turn)), UP, r * 0.9, width, FLAME, EMBER, 0.8F);
        }
        ring(c, x, z, r * 0.95, width * 1.2F, FLAME, EMBER, 0.9F);
        ring(c.add(0, r * 0.55, 0), x, z, r * 0.75, width, FLAME, GOLD, 0.75F);
        ring(c.add(0, -r * 0.55, 0), x, z, r * 0.75, width, FLAME, GOLD, 0.75F);
        ring(c, x, z, r * 0.5, width * 0.8F, EMBER, WHITE, 0.9F);
        java.util.Random random = new java.util.Random(blast.seed);
        for (int i = 0; i < 22; i++) {
            Vec3 dir = new Vec3(random.nextGaussian(), random.nextGaussian() * 0.8, random.nextGaussian()).normalize();
            double from = r * (0.6 + random.nextDouble() * 0.2), to = r * (1.2 + random.nextDouble() * 0.6);
            Vec3 bend = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).scale(r * 0.08);
            List<Vec3> flame = List.of(c.add(dir.scale(from)), c.add(dir.scale((from + to) / 2)).add(bend), c.add(dir.scale(to)));
            LightningRenderer.stroke(flame, width * 4, 0.03F, FLAME, 0.5F, 1, 0);
            LightningRenderer.stroke(flame, width * 1.3F, 0.01F, i % 3 == 0 ? WHITE : EMBER, 0.95F, 1, 0);
        }
        ring(c, x, z, r * 1.45, 0.05F, DEEP, ICE, 0.9F);
        ring(c, new Vec3(1, 0.35, 0).normalize(), z, r * 1.55, 0.03F, DEEP, ICE, 0.6F);
    }

    /**
     * A blast going off slowly: its front, a shell of fire (a ring round the ground and four standing, a cage you can see
     * the far side through) spreading out and fading as it nears its reach, short streaks thrown ahead of it, and the
     * heart cooling behind.
     */
    private static void shell(Blast blast) {
        Vec3 c = blast.center;
        double front = Math.max(0.3, blast.front), spent = front / blast.reach;
        float alpha = (float) (0.95 * Math.sqrt(Math.max(0, 1 - spent)));
        double heart = fireballRadius(blast.reach) * (1 - spent);
        if (heart > 0.2) {
            LightningRenderer.star(c, (float) (heart * 0.6), WHITE, alpha, 1, 0);
            LightningRenderer.star(c, (float) heart, EMBER, alpha * 0.75F, 1, 0);
        }
        Vec3 x = new Vec3(1, 0, 0), z = new Vec3(0, 0, 1);
        float width = (float) Math.clamp(0.1 + front * 0.035, 0.1, 0.4);
        ring(c, x, z, front, width, FLAME, EMBER, alpha);
        for (int i = 0; i < 4; i++) {
            double turn = i * Math.PI / 4;
            ring(c, new Vec3(Math.cos(turn), 0, Math.sin(turn)), UP, front, width * 0.75F, FLAME, GOLD, alpha * 0.7F);
        }
        java.util.Random random = new java.util.Random(blast.seed);
        for (int i = 0; i < 20; i++) {
            Vec3 dir = new Vec3(random.nextGaussian(), random.nextGaussian() * 0.7, random.nextGaussian()).normalize();
            double back = Math.min(front, 0.5 + front * 0.2);
            List<Vec3> streak = List.of(c.add(dir.scale(front - back)), c.add(dir.scale(front + 0.2)));
            LightningRenderer.stroke(streak, 0.03F, width * 1.4F, EMBER, alpha * 0.9F, 1, 0);
        }
    }

    /** A blast has gone off: a held one flashes where it hung (the bang comes with vanilla's own); a slow one's last ring fades. */
    private static void blastEnd(Vec3 c, double reach, boolean held) {
        int life = com.jayptucker.heroesevolved.time.TimeGeometry.BLAST_BURST;
        double r = fireballRadius(reach);
        Vec3 x = new Vec3(1, 0, 0), z = new Vec3(0, 0, 1);
        if (held) {
            LightningRenderer.star(c, (float) (r * 1.4), WHITE, 1F, 4, 0);
            LightningRenderer.star(c, (float) (r * 2.2), EMBER, 0.6F, life, 0);
            for (int step = 0; step < 4; step++) {
                final double ring = r * (1.3 + step * 0.9);
                final float a = 0.8F - step * 0.18F;
                ElectroEffects.later(step, () -> {
                    LightningRenderer.stroke(LightningRenderer.circle(c, x, z, ring, 48), 0.3F, 0.3F, FLAME, a * 0.4F, 3, 0);
                    LightningRenderer.stroke(LightningRenderer.circle(c, x, z, ring, 48), 0.08F, 0.08F, ICE, a, 2, 0);
                });
            }
            return;
        }
        LightningRenderer.stroke(LightningRenderer.circle(c, x, z, reach, 64), 0.4F, 0.4F, FLAME, 0.3F, life, 0);
        LightningRenderer.stroke(LightningRenderer.circle(c, x, z, reach, 64), 0.1F, 0.1F, EMBER, 0.6F, life, 0);
    }

    /** One ring of fire: a wide glow and a bright core, in the plane of {@code a} and {@code b}. */
    private static void ring(Vec3 center, Vec3 a, Vec3 b, double radius, float width, int glow, int color, float alpha) {
        int points = net.minecraft.util.Mth.clamp((int) (radius * 10), 24, 96);
        List<Vec3> circle = LightningRenderer.circle(center, a, b, radius, points);
        LightningRenderer.stroke(circle, width * 3.2F, width * 3.2F, glow, alpha * 0.4F, 1, 0);
        LightningRenderer.stroke(circle, width, width, color, alpha, 1, 0);
    }
}

package com.jayptucker.heroesevolved.client.effects;

import com.jayptucker.heroesevolved.client.ClientTimeFlow;
import com.jayptucker.heroesevolved.network.AbilityEffectPayload.Kind;
import com.jayptucker.heroesevolved.time.TimeFlow;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * Time reads as clockwork made of light: gold clock faces with twelve hour marks and sweeping hands,
 * in a violet glow. Slowed time is warm amber and drifts; stopped time is cold violet and holds still;
 * rewound time runs backwards (trails draw from now to then, hands spin the wrong way). Glows use the
 * additive ribbons the lightning uses, so they read in daylight.
 */
final class TimeEffects {
    private static final Vec3 UP = new Vec3(0, 1, 0);
    static final int GOLD = 0xFFD27A, AMBER = 0xE8A43C, VIOLET = 0x9A7CFF, DEEP = 0x5B3FD1, PALE = 0xF4EBFF, ICE = 0xC9C2FF;
    /** The bright core of a slowed field's edge: amber alone vanished against sand and dry grass in daylight. */
    static final int PALE_GOLD = 0xFFEBC0;
    /** A blast's fire, held or crawling: the heat of it, and the white of its heart. */
    static final int FLAME = 0xFF6A1F, EMBER = 0xFFB050, WHITE = 0xFFFFFF;
    private static final DustParticleOptions SAND = new DustParticleOptions(new Vector3f(1.0F, 0.78F, 0.38F), 0.7F);
    private static final DustParticleOptions FROZEN = new DustParticleOptions(new Vector3f(0.78F, 0.74F, 1.0F), 0.9F);

    private TimeEffects() {}

    static boolean play(ClientLevel level, Kind kind, Vec3 origin, Vec3 target, float size, boolean detail) {
        switch (kind) {
            case TEMPORAL_FIELD -> field(level, origin, size, detail);
            case TEMPORAL_BURST -> burst(level, origin, size, detail);
            case TEMPORAL_REWIND -> rewindPath(level, origin, target, size, detail);
            case TIME_FOLD -> fold(level, origin, target, detail);
            case TIME_SLOW_PULSE -> dome(level, origin, size, detail, false);
            case TIME_STOP_PULSE -> dome(level, origin, size, detail, true);
            case TIME_REWIND_ARRIVE -> arrive(level, origin, size, detail);
            case TIME_SNAPSHOT -> snapshot(level, origin, size, detail);
            case TIME_BLAST -> blast(level, origin, target, size);
            default -> { return false; }
        }
        return true;
    }

    // ------------------------------------------------------------------
    // Clockwork
    // ------------------------------------------------------------------

    /** A clock face lying on the ground: two rings, twelve hour marks (every third longer), and its hands. */
    static void clock(ClientLevel level, Vec3 center, double radius, int life, int delay, float alpha, int color, int glow) {
        loop(center, radius, 0.035F, glow, color, alpha, life, delay);
        loop(center, radius * 0.86, 0.018F, glow, color, alpha * 0.7F, life, delay);
        for (int i = 0; i < 12; i++) {
            double angle = i * Math.PI / 6;
            double inner = radius * (i % 3 == 0 ? 0.66 : 0.76);
            Vec3 a = center.add(Math.cos(angle) * inner, 0, Math.sin(angle) * inner);
            Vec3 b = center.add(Math.cos(angle) * radius * 0.86, 0, Math.sin(angle) * radius * 0.86);
            LightningRenderer.stroke(List.of(a, b), i % 3 == 0 ? 0.05F : 0.03F, i % 3 == 0 ? 0.05F : 0.03F, color, alpha, life, delay);
        }
    }

    /** The clock's two hands at these angles (radians, measured on the ground). */
    static void hands(Vec3 center, double radius, double hour, double minute, int life, int delay, float alpha, int color) {
        Vec3 h = center.add(Math.cos(hour) * radius * 0.42, 0, Math.sin(hour) * radius * 0.42);
        Vec3 m = center.add(Math.cos(minute) * radius * 0.7, 0, Math.sin(minute) * radius * 0.7);
        LightningRenderer.stroke(List.of(center, h), 0.07F, 0.03F, color, alpha, life, delay);
        LightningRenderer.stroke(List.of(center, m), 0.05F, 0.015F, color, alpha, life, delay);
        LightningRenderer.star(center, 0.12F, PALE, alpha, life, delay);
    }

    /** Hands sweeping over {@code ticks}: the minute hand turns {@code turns} times (negative runs backwards). */
    static void sweep(ClientLevel level, Vec3 center, double radius, int ticks, double turns, float alpha, int color) {
        double start = level.random.nextDouble() * Math.PI * 2;
        for (int t = 0; t < ticks; t += 1) {
            double minute = start + turns * Math.PI * 2 * t / ticks;
            final double hour = start / 12 + minute / 12, m = minute;
            final float a = alpha * (1 - 0.6F * t / ticks);
            ElectroEffects.later(t, () -> hands(center, radius, hour, m, 2, 0, a, color));
        }
    }

    // ------------------------------------------------------------------
    // The kit's cues
    // ------------------------------------------------------------------

    /** A time field taking hold: a clock face spreads out at its radius and its hands make one turn. */
    private static void field(ClientLevel level, Vec3 feet, float radius, boolean detail) {
        Vec3 floor = feet.add(0, 0.06, 0);
        // Fields reach over a hundred blocks; the clock stays at a readable size around the caster. The real edge is
        // drawn by the field's own pulses (dome), which know its size.
        double r = Math.clamp(radius, 0.8, 5.5);
        clock(level, floor, r, 18, 0, 0.85F, GOLD, VIOLET);
        if (detail) clock(level, floor.add(0, 0.6, 0), r * 0.35, 14, 3, 0.5F, PALE, VIOLET);
        sweep(level, floor.add(0, 0.02, 0), r, 16, 1, 0.9F, GOLD);
        LightningRenderer.star(feet.add(0, 1, 0), 0.7F, GOLD, 0.7F, 6, 0);
        for (int i = 0; i < (detail ? 14 : 5); i++) {
            double angle = level.random.nextDouble() * Math.PI * 2, d = Math.sqrt(level.random.nextDouble()) * r;
            vanilla(level, ParticleTypes.END_ROD, floor.add(Math.cos(angle) * d, 0.1, Math.sin(angle) * d), new Vec3(0, 0.03 + level.random.nextDouble() * 0.03, 0));
        }
    }

    /** A moment snapping: a gold flash and the hour marks thrown outward. */
    private static void burst(ClientLevel level, Vec3 at, float size, boolean detail) {
        float s = Math.clamp(size, 0.3F, 8);
        LightningRenderer.star(at.add(0, 0.9, 0), 0.5F + s * 0.35F, PALE, 0.95F, 5, 0);
        LightningRenderer.star(at.add(0, 0.9, 0), 0.9F + s * 0.5F, VIOLET, 0.45F, 7, 0);
        Vec3 center = at.add(0, 0.9, 0);
        for (int step = 0; step < 5; step++) {
            final double r = 0.4 + s * 0.35 * (step + 1);
            final float a = 0.9F * (1 - step / 5F);
            ElectroEffects.later(step, () -> {
                for (int i = 0; i < 12; i++) {
                    double angle = i * Math.PI / 6;
                    Vec3 dir = new Vec3(Math.cos(angle), 0, Math.sin(angle));
                    LightningRenderer.stroke(List.of(center.add(dir.scale(r)), center.add(dir.scale(r + 0.25 + s * 0.08))),
                            0.04F, 0.02F, i % 3 == 0 ? GOLD : PALE, a, 2, 0);
                }
            });
        }
        if (detail) for (int i = 0; i < 10; i++) vanilla(level, ParticleTypes.END_ROD, center, jitter(level, 0.18));
    }

    /**
     * One stretch of a Rewind's path. The server sends them newest first, with {@code age} saying how far back
     * (0 to 20); each draws a moment later than the last, so the trail runs backwards from now to then.
     */
    private static void rewindPath(ClientLevel level, Vec3 from, Vec3 to, float age, boolean detail) {
        if (from.distanceToSqr(to) < 1.0E-4) return;
        int delay = (int) Math.clamp(age * 0.6F, 0, 14);
        List<Vec3> line = List.of(from.add(0, 0.9, 0), to.add(0, 0.9, 0));
        LightningRenderer.stroke(line, 0.22F, 0.22F, DEEP, 0.4F, 12, delay);
        LightningRenderer.stroke(line, 0.07F, 0.07F, VIOLET, 0.85F, 10, delay);
        LightningRenderer.stroke(line, 0.025F, 0.025F, PALE, 1F, 8, delay, false);
        if (detail && level.random.nextFloat() < 0.5F) {
            Vec3 mid = from.lerp(to, 0.5).add(0, 0.9, 0);
            ElectroEffects.later(delay, () -> vanilla(level, ParticleTypes.REVERSE_PORTAL, mid, new Vec3(0, 0.02, 0)));
        }
    }

    /** Fold Space: the air where you stood pinches shut, a seam of light runs to where you are, and opens there. */
    private static void fold(ClientLevel level, Vec3 from, Vec3 to, boolean detail) {
        Vec3 axis = to.subtract(from).multiply(1, 0, 1);
        Vec3 side = axis.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : new Vec3(-axis.z, 0, axis.x).normalize();
        // The tear behind you closes: two edges of light pinch together.
        for (int step = 0; step < 5; step++) {
            final double gap = 0.6 * (1 - step / 5.0);
            final float a = 0.9F - step * 0.12F;
            ElectroEffects.later(step, () -> tear(from, side, gap, a, GOLD));
        }
        // The seam.
        LightningRenderer.stroke(List.of(from.add(0, 1, 0), to.add(0, 1, 0)), 0.1F, 0.1F, VIOLET, 0.45F, 5, 0);
        LightningRenderer.stroke(List.of(from.add(0, 1, 0), to.add(0, 1, 0)), 0.025F, 0.025F, PALE, 0.9F, 4, 0, false);
        // The tear ahead opens.
        for (int step = 0; step < 5; step++) {
            final double gap = 0.6 * (step + 1) / 5.0;
            final float a = 0.95F - step * 0.15F;
            ElectroEffects.later(step + 1, () -> tear(to, side, gap, a, PALE));
        }
        burst(level, to, 1.2F, detail);
        clock(level, to.add(0, 0.06, 0), 1.3, 10, 1, 0.7F, GOLD, VIOLET);
    }

    /** Two upright edges of light, {@code gap} apart, a body's height. */
    private static void tear(Vec3 feet, Vec3 side, double gap, float alpha, int color) {
        for (int s : new int[] {-1, 1}) {
            Vec3 base = feet.add(side.scale(gap * s));
            List<Vec3> edge = new ArrayList<>();
            for (int i = 0; i <= 8; i++) edge.add(base.add(side.scale(-s * 0.08 * Math.sin(i * Math.PI / 8))).add(0, 0.05 + i * 0.24, 0));
            LightningRenderer.stroke(edge, 0.06F, 0.06F, color, alpha, 2, 0);
        }
    }

    /**
     * The outline of a time field while it lasts: a dome of rings at its radius. Slowed time is amber,
     * turns slowly and sheds sand that barely falls; stopped time is violet, holds perfectly still, and
     * motes hang in the air where they are.
     */
    private static void dome(ClientLevel level, Vec3 center, float radius, boolean detail, boolean stopped) {
        // The piece's scale stops at 64; the field's real size comes from the field picture (unknown for the tick it
        // starts, as the picture follows the piece).
        float known = ClientTimeFlow.radiusAt(center, -1);
        double r = Math.max(1, known > 0 ? known : radius);
        int color = stopped ? ICE : AMBER, glow = stopped ? DEEP : GOLD;
        Vec3 floor = center.add(0, 0.08, 0);
        // The edge, where time really changes, is drawn every tick from the field picture (edges), not with the pulse.
        // A clock where it began: slowed hands crawl round, stopped hands hold at ten past ten.
        double face = Math.min(2.6, r * 0.3);
        clock(level, floor, face, 12, 0, 0.75F, color, glow);
        double hour = stopped ? -Math.PI / 3 : level.getGameTime() * 0.004, minute = stopped ? -Math.PI * 2 / 3 : level.getGameTime() * 0.05;
        hands(floor.add(0, 0.02, 0), face, hour, minute, 12, 0, 0.85F, stopped ? PALE : GOLD);
        // Inside it, the air itself: sand that barely falls, or motes hanging perfectly still, around whoever is looking.
        Vec3 eye = net.minecraft.client.Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        if (ClientTimeFlow.everywhere() || TimeFlow.within(center, r, eye.x, eye.z)) {
            for (int i = 0; i < (detail ? 18 : 6); i++) {
                Vec3 at = eye.add(jitter(level, 6)).add(0, -0.5, 0);
                if (at.distanceToSqr(eye) < 2.5) continue;
                vanilla(level, stopped ? FROZEN : SAND, at, stopped ? Vec3.ZERO : new Vec3(0, -0.003, 0));
            }
        }
    }

    /** Arriving at the end of a Rewind: rings collapse in on you, the hands spin backwards, and the moment closes. */
    private static void arrive(ClientLevel level, Vec3 feet, float size, boolean detail) {
        Vec3 floor = feet.add(0, 0.06, 0);
        double r = 1.4 + size * 0.5;
        for (int step = 0; step < 6; step++) {
            final double ring = r * (1 - step / 6.0) + 0.2;
            final float a = 0.5F + step * 0.08F;
            ElectroEffects.later(step, () -> {
                loop(floor, ring, 0.04F, DEEP, VIOLET, a, 2, 0);
                loop(floor.add(0, 1.0, 0), ring * 0.7, 0.03F, DEEP, GOLD, a * 0.7F, 2, 0);
            });
        }
        clock(level, floor, r, 12, 0, 0.75F, GOLD, VIOLET);
        sweep(level, floor.add(0, 0.02, 0), r, 12, -2, 0.95F, PALE);
        ElectroEffects.later(6, () -> {
            LightningRenderer.star(feet.add(0, 1, 0), 1.0F, PALE, 1F, 5, 0);
            LightningRenderer.star(feet.add(0, 1, 0), 1.6F, VIOLET, 0.5F, 6, 0);
        });
        if (detail) for (int i = 0; i < 16; i++) {
            Vec3 from = feet.add(0, 1, 0).add(jitter(level, 1).normalize().scale(1.8));
            vanilla(level, ParticleTypes.REVERSE_PORTAL, from, feet.add(0, 1, 0).subtract(from).scale(0.08));
        }
    }

    /** Remembering a moment: a golden frame snaps out around you and a flash, like a photograph being taken. */
    private static void snapshot(ClientLevel level, Vec3 feet, float size, boolean detail) {
        Vec3 floor = feet.add(0, 0.06, 0);
        double r = Math.clamp(size, 1.5, 12);
        for (int step = 0; step < 6; step++) {
            final double half = r * (0.3 + 0.7 * step / 5.0);
            final float a = 0.95F - step * 0.1F;
            ElectroEffects.later(step, () -> {
                List<Vec3> frame = List.of(floor.add(-half, 0, -half), floor.add(half, 0, -half), floor.add(half, 0, half),
                        floor.add(-half, 0, half), floor.add(-half, 0, -half));
                LightningRenderer.stroke(frame, 0.07F, 0.07F, GOLD, a, 3, 0);
                LightningRenderer.stroke(frame, 0.2F, 0.2F, VIOLET, a * 0.3F, 3, 0);
            });
        }
        LightningRenderer.star(feet.add(0, 1.2, 0), 1.6F, 0xFFFFFF, 1F, 4, 0);
        clock(level, floor, r * 0.4, 16, 2, 0.6F, GOLD, VIOLET);
        if (detail) for (int i = 0; i < 12; i++) vanilla(level, ParticleTypes.END_ROD, feet.add(0, 1, 0), jitter(level, 0.2));
    }

    // ------------------------------------------------------------------

    /** How far from the camera a field's edge is drawn, and how close its wall of light rises. */
    private static final double EDGE_SIGHT = 192, WALL_SIGHT = 48;
    /** The wall's height, and how high the line along the ground sits (above short grass and snow). */
    private static final double WALL = 2.6, LIFT = 0.2;
    /**
     * The ground line's core half-width up close, how much it widens per block from the camera (about a pixel either side
     * at any distance, or it thins to nothing 150 blocks off), how much wider its glow is, and how many points each piece
     * of it takes (each piece tapers from its first point's width to its last, so the widths meet).
     */
    private static final float LINE = 0.09F, LINE_PER_BLOCK = 0.0028F, LINE_GLOW = 3.8F;
    private static final int LINE_PIECE = 12;

    /**
     * A field's edge, drawn where time really changes. The first try (a thin ring at the ground and a few faint strands
     * near the camera, its width scaled with the field) could not be seen at all: it was a few hundredths of a block wide
     * and under the grass. Now: a line of light laid along the ground the whole way round (it rises and falls with the
     * land, and breaks at a cliff rather than cut through the rock), and within {@link #WALL_SIGHT} of the camera a wall
     * of light standing on it, uprights every step and a band along the top, swaying slowly (stopped time's holds still), so whoever walks up to it
     * sees where time changes before they cross. {@code radius} is the field's own (a field reaches beyond any piece's
     * scale).
     */
    static void edge(ClientLevel level, Vec3 center, double radius, int glow, int color, float alpha, boolean still) {
        final int life = 1; // held: redrawn every tick (see edges)
        Vec3 eye = net.minecraft.client.Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        int segments = net.minecraft.util.Mth.clamp((int) (radius * 2.4), 48, 640);
        List<Vec3> run = new ArrayList<>();
        Vec3 lastTop = null;
        float lastFade = 0;
        for (int i = 0; i <= segments; i++) {
            double angle = i * Math.PI * 2 / segments;
            double x = center.x + Math.cos(angle) * radius, z = center.z + Math.sin(angle) * radius;
            int bx = net.minecraft.util.Mth.floor(x), bz = net.minecraft.util.Mth.floor(z);
            double dx = x - eye.x, dz = z - eye.z;
            if (dx * dx + dz * dz > EDGE_SIGHT * EDGE_SIGHT || !level.hasChunk(bx >> 4, bz >> 4)) {
                ground(run, eye, glow, color, alpha, life);
                lastTop = null;
                continue;
            }
            Vec3 at = new Vec3(x, surface(level, bx, bz) + LIFT, z);
            if (!run.isEmpty() && Math.abs(run.getLast().y - at.y) > 3) { ground(run, eye, glow, color, alpha, life); lastTop = null; }
            run.add(at);
            double near = at.distanceTo(eye);
            if (near >= WALL_SIGHT) { lastTop = null; continue; }
            float fade = (float) (1 - near / WALL_SIGHT);
            fade = fade * fade * (3 - 2 * fade);
            double sway = still ? 0 : Math.sin(angle * 37 + level.getGameTime() * 0.05);
            Vec3 top = at.add(0, WALL + 0.25 * sway, 0);
            LightningRenderer.stroke(List.of(at, top), 0.2F, 0.06F, glow, alpha * fade * 0.3F, life + 1, 0);
            LightningRenderer.stroke(List.of(at, top), 0.05F, 0.015F, color, alpha * fade * 0.75F, life, 0);
            if (lastTop != null) {
                float a = Math.min(fade, lastFade);
                LightningRenderer.stroke(List.of(lastTop, top), 0.22F, 0.22F, glow, alpha * a * 0.3F, life + 1, 0);
                LightningRenderer.stroke(List.of(lastTop, top), 0.06F, 0.06F, color, alpha * a * 0.85F, life, 0);
            }
            lastTop = top;
            lastFade = fade;
        }
        ground(run, eye, glow, color, alpha, life);
    }

    /**
     * The top of the ground at a column, as the client sees it: the first block down from the {@code MOTION_BLOCKING}
     * heightmap that blocks motion and isn't leaves, or holds a fluid. Clients are sent only {@code WORLD_SURFACE} and
     * {@code MOTION_BLOCKING}; asking for {@code MOTION_BLOCKING_NO_LEAVES} on the client put the edge far below the land.
     */
    static int surface(ClientLevel level, int x, int z) {
        net.minecraft.core.BlockPos.MutableBlockPos at = new net.minecraft.core.BlockPos.MutableBlockPos(x,
                level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, x, z) - 1, z);
        int floor = Math.max(level.getMinBuildHeight(), at.getY() - 40);
        while (at.getY() > floor) {
            net.minecraft.world.level.block.state.BlockState state = level.getBlockState(at);
            if (!state.getFluidState().isEmpty() || (state.blocksMotion() && !state.is(net.minecraft.tags.BlockTags.LEAVES))) break;
            at.move(0, -1, 0);
        }
        return at.getY() + 1;
    }

    /**
     * Every field's edge in this world, redrawn each client tick from the field picture so it holds steady and reaches
     * everyone who can see it (anyone the picture went to, which is everyone; the pulse only draws the clock where the
     * field began). Stopped time is violet, slowed time (Between Seconds, Perception) amber.
     */
    static void edges(ClientLevel level) {
        if (ClientTimeFlow.everywhere()) return;
        for (com.jayptucker.heroesevolved.network.TimeFlowPayload.Field field : ClientTimeFlow.fields()) {
            if (!field.dimension().equals(level.dimension().location())) continue;
            boolean stopped = field.interval() <= 0;
            LightningRenderer.hold(field, () -> edge(level, field.center(), field.radius(),
                    stopped ? VIOLET : AMBER, stopped ? PALE : PALE_GOLD, stopped ? 0.9F : 0.8F, stopped));
        }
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

    /** Lays one unbroken stretch of the edge along the ground, wider the farther it is from {@code eye}, then starts the next. */
    private static void ground(List<Vec3> run, Vec3 eye, int glow, int color, float alpha, int life) {
        for (int from = 0; from + 1 < run.size(); from += LINE_PIECE) {
            List<Vec3> piece = List.copyOf(run.subList(from, Math.min(run.size(), from + LINE_PIECE + 1)));
            float start = lineWidth(piece.getFirst(), eye), end = lineWidth(piece.getLast(), eye);
            LightningRenderer.stroke(piece, start * LINE_GLOW, end * LINE_GLOW, glow, alpha * 0.4F, life + 1, 0);
            LightningRenderer.stroke(piece, start, end, color, alpha, life, 0);
        }
        run.clear();
    }

    private static float lineWidth(Vec3 at, Vec3 eye) {
        return (float) Math.max(LINE, at.distanceTo(eye) * LINE_PER_BLOCK);
    }

    /** A ring of glow on the ground plane around {@code center}. */
    private static void loop(Vec3 center, double radius, float width, int glow, int color, float alpha, int life, int delay) {
        List<Vec3> points = new ArrayList<>();
        for (int i = 0; i <= 32; i++) {
            double angle = i * Math.PI * 2 / 32;
            points.add(center.add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius));
        }
        LightningRenderer.stroke(points, width * 3, width * 3, glow, alpha * 0.35F, life + 1, delay);
        LightningRenderer.stroke(points, width, width, color, alpha, life, delay);
    }

    private static Vec3 jitter(ClientLevel level, double scale) {
        return new Vec3(level.random.nextDouble() - 0.5, level.random.nextDouble() - 0.5, level.random.nextDouble() - 0.5).scale(scale * 2);
    }

    private static void vanilla(ClientLevel level, ParticleOptions type, Vec3 at, Vec3 velocity) {
        level.addParticle(type, at.x, at.y, at.z, velocity.x, velocity.y, velocity.z);
    }
}

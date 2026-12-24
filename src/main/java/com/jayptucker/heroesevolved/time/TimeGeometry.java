package com.jayptucker.heroesevolved.time;

import com.jayptucker.heroesevolved.motion.BodyAnchors;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The numbers Space-Time's skills and {@code TimeArt} share: reaches, radii, timings, the flags packed into a piece's
 * scale, and the body anchors effects start from.
 */
public final class TimeGeometry {
    /** Stasis Seal: how far it can be set, its radius (five with Held Volley), how long it lasts, how long it holds a creature. */
    public static final double SEAL_REACH = 24, SEAL_RADIUS = 3, SEAL_WIDE = 5;
    public static final int SEAL_TICKS = 160, SEAL_HOLD = 40, SEAL_SHOTS = 24;
    /** Moment's Edge: reach and targets (Long Edge: 20 and five), ticks between cuts, how long Thousand Cuts holds them after. */
    public static final double EDGE_RANGE = 12, EDGE_LONG_RANGE = 20;
    public static final int EDGE_TARGETS = 3, EDGE_LONG_TARGETS = 5, EDGE_STEP = 2, EDGE_LINGER = 40;
    /** Snap Shut's reach round the hole Fold Space leaves. */
    public static final double SNAP_RADIUS = 3;
    /** Fast Forward: reach, how far it winds a clock (five seconds), Wider Era's spread and its growth radii. */
    public static final double FORWARD_RANGE = 20, ERA_SPREAD = 4;
    public static final int FORWARD_TICKS = 100, GROWTH_RADIUS = 3, GROWTH_WIDE = 5;
    /** Flags added to a piece's scale: a friend's Fast Forward, the growth version, a replayed blow (Era's End). */
    public static final float FRIEND = 32, GROWTH = 16, REPLAY = 10;
    /**
     * Stopped Clock (Stillness, December 2026): how long you can stand outside time, the shell's radius (shots that
     * reach it hang), and how long a creature that strikes the shell is stopped.
     */
    public static final int CLOCK_TICKS = 60, CLOCK_HOLD = 20;
    public static final double CLOCK_RADIUS = 1.6;
    /** Added to the shell's first sending's scale, so only that one plays the build (the plan, then the faces). */
    public static final float CLOCK_FIRST = 10;
    /**
     * Shortcut (Wayfinder, December 2026): how far you can strike through a fold, how long the next strike waits for
     * its press, how many strikes, and how far in front of you the last one leaves its target.
     */
    public static final double SHORT_RANGE = 20, SHORT_PULL = 1.6;
    public static final int SHORT_WINDOW = 60, SHORT_STRIKES = 3;
    /** One Shortcut strike's damage at a tier: 2 + half a point a tier. */
    public static float shortDamage(int tier) { return 2 + .5F * tier; }
    /** Where Shortcut's fold opens beside its target for strike {@code index} (0, 1, 2): right, left, then above. */
    public static Vec3 foldSide(Vec3 from, LivingEntity target, int index) {
        Vec3 c = target.getBoundingBox().getCenter(), dir = c.subtract(from).multiply(1, 0, 1);
        dir = dir.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : dir.normalize();
        Vec3 side = dir.cross(new Vec3(0, 1, 0)).normalize();
        double out = target.getBbWidth() * .5 + .9;
        return switch (index) {
            case 0 -> c.add(side.scale(out)).add(dir.scale(-.3));
            case 1 -> c.subtract(side.scale(out)).add(dir.scale(-.3));
            default -> c.add(0, target.getBbHeight() * .5 + .9, 0).add(dir.scale(.4));
        };
    }
    /**
     * Take It Back (Historian, December 2026): how far you can aim, how far back a foe is wound (four seconds), how
     * long it stays lost afterwards, and how often foes near a traveller who knows it are remembered.
     */
    public static final double BACK_RANGE = 24;
    public static final int BACK_TICKS = 80, BACK_LOST = 40, BACK_SAMPLE = 4;
    /** Behind You: how far behind its target you land, and how long the strike waits. */
    public static final double BEHIND = 1.3;
    public static final int BEHIND_TICKS = 40;
    /** Foreknowledge: how long you remember them. Second Chance and Shared Hour reach back five seconds. */
    public static final int MARK_TICKS = 200, SECOND_TICKS = 100;
    public static final double SHARED_RADIUS = 6;
    /** Who comes along when space folds or the anchor calls you home: friends this near you, at most this many. */
    public static final double COMPANY_REACH = 3;
    public static final int COMPANY_MOST = 3;
    /** Anyone else comes only touching you (a villager pulled out of danger): this near your body. */
    public static final double COMPANY_TOUCH = 1;

    /**
     * A blast in bent time ({@link TimeBlasts}): how fast its front spreads, in blocks a tick, as if time ran (so 2 / n
     * in a field slowed to one tick in n, and nothing while stopped). The server breaks and hits by it and the client
     * draws the shell by it ({@link #blastStep}).
     */
    public static final double BLAST_SPEED = 2;
    /** How long a blast's last burst is drawn once time runs and the rest goes off at once. */
    public static final int BLAST_BURST = 8;

    /**
     * Between Seconds' speeds (Trello #271), from the lightest: Slow, Slower, Slowest. A thing caught lives one tick in
     * {@code SPEED_INTERVALS[i]}; the speed opens at Power Level {@code SPEED_LEVELS[i]} and drains
     * {@code SPEED_DRAINS[i]} stamina a second (before the server's cost scale; the table's {@code time_slow} drain is the
     * Slowest's, and the others scale from it). H starts at the slowest you have; the mouse wheel moves between them
     * while the field is up. Freeze (Still World) is Shift + H from {@code time_stop}'s tier (Level 6).
     */
    public static final int[] SPEED_INTERVALS = {5, 10, 20}, SPEED_LEVELS = {1, 3, 5};

    /**
     * Cracked time (time/TimeCrack, after Sylar's dying strike): a held Freeze gives out after {@code CRACKED_HOLD}
     * ticks, and a fixed one lasts {@code CRACKED_SHORT} of its length; every {@code CRACKED_STUTTER_EVERY} ticks it
     * lapses for {@code CRACKED_STUTTER_TICKS} and what it holds moves; slowed time drains {@code CRACKED_SLOW_COST}
     * times as much. A world's state, not a price: the table's costs are untouched.
     */
    public static final int CRACKED_HOLD = 100, CRACKED_STUTTER_EVERY = 24, CRACKED_STUTTER_TICKS = 3;
    public static final double CRACKED_SHORT = .5, CRACKED_SLOW_COST = 1.5;
    /** Whether a Freeze {@code age} ticks old is in one of its cracked lapses. */
    public static boolean lapsing(int age) { return age > 0 && age % CRACKED_STUTTER_EVERY >= CRACKED_STUTTER_EVERY - CRACKED_STUTTER_TICKS; }
    public static final double[] SPEED_DRAINS = {3, 4, 5};
    public static final String[] SPEED_NAMES = {"slow", "slower", "slowest"};

    /**
     * How far Spatial Anchor reaches home, by Power Level (December 2026, the user: "higher levels should have further
     * teleport ranges than 512"): 512 blocks from the start, then 768 from Level 6, 1,024 from 10, 1,536 from 15 and
     * 2,048 at 20, a step at each stage. An anchor was planted on ground someone stood on, so however far it is, the
     * jump only loads chunks from disk and never generates them.
     */
    public static final int[] ANCHOR_RANGES = {512, 768, 1024, 1536, 2048}, ANCHOR_LEVELS = {1, 6, 10, 15, 20};

    /**
     * From this Power Level the recall goes to the newest anchor in any world, Nether to End or back (December 2026, the
     * user: "higher level space-time users ... should also be able to go across dimensions").
     */
    public static final int ANCHOR_WORLDS_LEVEL = 10;

    /** Spatial Anchor's reach at a Power Level, in blocks. */
    public static int anchorRange(int powerLevel) {
        int range = ANCHOR_RANGES[0];
        for (int i = 1; i < ANCHOR_LEVELS.length; i++) if (powerLevel >= ANCHOR_LEVELS[i]) range = ANCHOR_RANGES[i];
        return range;
    }

    /** How many speeds a Power Level has opened (at least Slow). */
    public static int speeds(int powerLevel) {
        int n = 1;
        for (int i = 1; i < SPEED_LEVELS.length; i++) if (powerLevel >= SPEED_LEVELS[i]) n = i + 1;
        return n;
    }

    /** The slowest speed a Power Level has opened: where H starts. */
    public static int deepest(int powerLevel) { return speeds(powerLevel) - 1; }

    /** One speed's interval, the index clamped to the speeds that exist. */
    public static int interval(int speed) { return SPEED_INTERVALS[Math.clamp(speed, 0, SPEED_INTERVALS.length - 1)]; }

    /**
     * Trade Places (Z, Trello #271's new move): how far you can see the one you swap with, and how long a foe you swap
     * stays lost (its target dropped, slowed) before it finds you again.
     */
    public static final double TRADE_RANGE = 32;
    public static final int TRADE_LOST = 30;

    private TimeGeometry() {}

    /** How far a blast's front moves in a tick where time runs at {@code rate} (1/n slowed, 0 stopped). */
    public static double blastStep(double rate) { return BLAST_SPEED * rate; }

    /** The casting hand along {@code direction}, from the shoulder the body (not the head) turns with. */
    public static Vec3 hand(LivingEntity entity, Vec3 direction, float partial) {
        return BodyAnchors.mainShoulder(entity, partial, true).add(direction.scale(.72));
    }

    /** A point {@link #BEHIND} blocks behind where a creature faces, at its feet. */
    public static Vec3 behind(LivingEntity target) {
        double yaw = Math.toRadians(target.getYRot());
        return target.position().add(Math.sin(yaw) * BEHIND, 0, -Math.cos(yaw) * BEHIND);
    }

    /** The yaw and pitch that look from {@code from} (feet) at a creature's chest. */
    public static float[] facing(Vec3 from, LivingEntity target) {
        Vec3 d = target.getBoundingBox().getCenter().subtract(from.add(0, 1.62, 0));
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)));
        return new float[] {yaw, pitch};
    }

    public static void show(ServerLevel level, Piece piece, Vec3 at, Vec3 to, float scale, Entity bound) {
        SetPiecePayload.send(level, piece, at, to, scale, bound);
    }

    public static void show(ServerLevel level, Piece piece, Vec3 at, Vec3 to, float scale, Entity bound, int delay) {
        SetPiecePayload.send(level, piece, at, to, scale, bound, delay);
    }

    /**
     * Somebody stopped, for as long as that is known ({@code ticks}: the clock at their feet runs down with it) or for as long as a hand is
     * on them (0: say it again every ten ticks).
     */
    public static void stopped(ServerLevel level, LivingEntity t, int ticks) { stopped(level, t, ticks, ticks); }
    /** The same, told again when {@code left} of its {@code ticks} are still to go. The seed carries both: {@code left | ticks << 8}. */
    public static void stopped(ServerLevel level, LivingEntity t, int left, int ticks) {
        int all = Math.clamp(ticks, 0, Piece.TIME_STASIS.ticks - 1);
        SetPiecePayload.sendSeeded(level, Piece.TIME_STASIS, t.position(), t.getEyePosition(), t.getBbHeight(), t, 0, Math.clamp(left, 0, all) | all << 8);
    }

    /** A piece only one player sees (Foreknowledge's marks). */
    public static void showTo(ServerPlayer viewer, Piece piece, Vec3 at, Vec3 to, float scale, Entity bound) {
        PacketDistributor.sendToPlayer(viewer, new SetPiecePayload(piece.ordinal(), at, to, scale,
                bound == null ? -1 : bound.getId(), viewer.getRandom().nextInt(), 0));
    }
}

package com.jayptucker.heroesevolved.vibe;

import com.jayptucker.heroesevolved.motion.BodyAnchors;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Quaternionf;
import org.joml.Vector3d;

/** The planes, timings and hand anchors shared by gameplay and the breach renderer. */
public final class VibeGeometry {
    public static final double PORTAL_HEIGHT = 1.27, PORTAL_WIDTH = .96;
    /** Wide Load: seven blocks across and tall enough for a rider; and the flag its springing open carries in its scale. */
    public static final float WIDE = 3.64F, WIDE_TALL = 1.36F, WIDE_FLAG = 10;
    public static final float GUARD_WIDTH = 1.28F;
    public static final int BREACH_OPEN_TICKS = 8, LOCK_WARNING_TICKS = 16;
    /** Prism Lock's patch of floor. */
    public static final double PRISM_RADIUS = 6.8;
    /** How long a mouth's view outlasts its breach, so the tear can be seen shutting. Shots don't cross in that time. */
    public static final int VIEW_LINGER_TICKS = 10;
    public static final Vec3 UP = new Vec3(0, 1, 0);
    /**
     * How long a tapped Breach's marker waits for a hold (15 seconds). The server drops the marker and the client stops
     * drawing its outline on the same tick, because the {@code VIBE_MARKER} piece lasts exactly this long.
     */
    public static final int MARKER_TICKS = 300;
    /**
     * Added to a channelled tear's scale when it is The Way Back (a breach to where the viber last died), so the client
     * draws it in the colour of the past. The channel's own scale runs 1 to 2, so the two never overlap.
     */
    public static final float WAY_BACK_FLAG = 4;

    private VibeGeometry() {}

    /**
     * How long a breach from the Breach key takes to tear open while the viber channels it: 30 ticks at tier 1, three
     * fewer each tier (18 at tier 5). The server opens it and the client grows it on the same clock.
     */
    /**
     * How long a breach channelled with the beam takes to open, by Power Level: 30 ticks at Level 1, three fewer each
     * Level to 18 at Level 5, then one fewer each Level to 14 at Level 9. From {@link #PUNCH_LEVEL} it is punched open
     * instead ({@link #punchTicks}).
     */
    public static int channelTicks(int level) {
        return level <= 5 ? 33 - 3 * Math.max(level, 1) : 18 - (Math.min(level, PUNCH_LEVEL - 1) - 5);
    }

    /**
     * From this Power Level the beam is gone: a quick punch cracks the breach open, and the viber needn't keep holding
     * or stand still (Trello #262: "faster the more you level up ... a quick punch to crack one open").
     */
    public static final int PUNCH_LEVEL = 10;

    public static boolean punches(int level) { return level >= PUNCH_LEVEL; }

    /**
     * From this Power Level there is nothing left to wait for (the user, December 2026: "higher level vibe players can instantly
     * open a breach with a punch that's very fast"): the fist goes out as the key goes down, and the door is open as it lands.
     */
    public static final int INSTANT_LEVEL = 14;
    /** Ticks from the key going down to an instant door standing open: as long as a jab takes, and enough to tell a hold from a tap. */
    public static final int JAB_TICKS = 4;

    /** How long a punched breach takes to crack open: 8 ticks at Level 10, 7 from Level 12, and none from {@link #INSTANT_LEVEL}. */
    public static int punchTicks(int level) {
        return level >= INSTANT_LEVEL ? 0 : 8 - (Math.max(level, PUNCH_LEVEL) - PUNCH_LEVEL) / 2;
    }

    public static Vec3 side(Vec3 direction) {
        Vec3 right = direction.cross(UP);
        return right.lengthSqr() < 1e-8 ? new Vec3(-1, 0, 0) : right.normalize();
    }

    /**
     * The rim of a breach is a standing wave: this many lobes swing in and out against each other round twice as many
     * points that never move. {@code VibeArt.iris} draws the swing's two extremes and glints on the still points.
     */
    public static final int LIP_LOBES = 6;
    private static final double LIP_SWING = .045, LIP_BEAT = .8;

    /** The moving inner edge shared by the iris and its cutout. */
    public static double lipScale(float angle, float time) {
        return 1 + LIP_SWING * Math.cos(angle * LIP_LOBES) * Math.cos(time * LIP_BEAT)
                + .016 * Math.cos(angle * 10 + .7) * Math.cos(time * .53 + 1);
    }

    /** The furthest the rim swings at an angle: {@code sign} +1 one way, -1 the other. */
    public static double lipExtreme(float angle, int sign) { return 1 + sign * LIP_SWING * Math.cos(angle * LIP_LOBES); }

    /** The gather before a tapped blast leaves the palm: a palm blast's, a heavier one's, and one slung out of a breach. */
    public static final int GATHER_PALM = 3, GATHER_HEAVY = 6, GATHER_SLUNG = 1;
    /** A held blast: the ticks before its first pulse leaves the palm, and between pulses. */
    public static final int STREAM_GATHER = 3, STREAM_PULSE = 6;
    /**
     * How fast a held blast's pulses fly, in blocks a tick. The client draws each pulse as a ring leaving the palm at
     * this speed, and the server lands its hit when the ring arrives ({@link #pulseTicks}).
     */
    public static final double PULSE_SPEED = 2.4;
    /** How far apart the still points of a blast's standing wave sit along it, in blocks. */
    public static final double NODE_STEP = 1.2;
    /** Return Fire: the ticks the banked rings take from the guard to the palm, before the wave leaves it. */
    public static final int RETURN_TICKS = 3;
    /** A struck body stands either side of itself for this long ({@link #shiver}). */
    public static final int SHIVER_TICKS = 7;

    /** The ticks a held blast's pulse takes to cross {@code distance} blocks. */
    public static int pulseTicks(double distance) { return Math.max(1, (int) Math.round(distance / PULSE_SPEED)); }

    /**
     * How far to each side a struck body's two doubles stand at an age, in its own widths: wide at once, beating, and
     * dying away as a struck bell's ring does.
     */
    public static double shiver(float age) {
        if (age < 0 || age >= SHIVER_TICKS) return 0;
        return .2 * (1 - age / SHIVER_TICKS) * (.6 + .4 * Math.cos(age * 2.4));
    }

    // ------------------------------------------------------------------
    // The actives of December 2026 (vibe/Kickback, WrongDoor, SameWavelength): the server and VibeArt read these.
    // ------------------------------------------------------------------

    /**
     * Kickback: its blast reaches this far from the palm along the aim; the recoil throws the viber the other way at
     * {@link #KICK_SPEED} blocks a tick, with {@link #KICK_LIFT} added upward and the climb held under
     * {@link #KICK_RISE_MAX} (about seven blocks across, or eight up). The free second kick, in the air within
     * {@link #KICK_WINDOW} ticks of the first, throws {@link #KICK_SECOND} as hard. Falls are cushioned for
     * {@link #KICK_CUSHION} ticks after each kick.
     */
    public static final double KICK_REACH = 4, KICK_SPEED = 1.0, KICK_LIFT = .32, KICK_RISE_MAX = 1.25, KICK_SECOND = .75;
    public static final int KICK_WINDOW = 40, KICK_CUSHION = 50;

    /** Kickback's blast at a tier: 3 + 1 per tier. */
    public static float kickDamage(int tier) { return 3 + Math.clamp(tier, 1, 5); }

    /** The recoil of a kick aimed along {@code aim}: the other way, lifted, the climb capped. */
    public static Vec3 recoil(Vec3 aim, double scale) {
        Vec3 push = aim.normalize().reverse().scale(KICK_SPEED * scale).add(0, KICK_LIFT * scale, 0);
        return new Vec3(push.x, Math.min(push.y, KICK_RISE_MAX * scale), push.z);
    }

    /**
     * Wrong Door: the foe may be this far off; the tear holds it for {@link #DOOR_HOLD} ticks waiting for the second
     * press; the exit may be {@link #DOOR_EXIT_RANGE} from the viber; a foe left alone is thrown {@link #DOOR_AWAY}
     * blocks farther from them. It comes out slowed for {@link #DOOR_DAZE} ticks; a boss is only slowed that long.
     */
    public static final double DOOR_RANGE = 20, DOOR_EXIT_RANGE = 24, DOOR_AWAY = 10;
    public static final int DOOR_HOLD = 40, DOOR_DAZE = 24;

    /** The tear that holds a body: a little wider and taller than it, so it reads as a door round the body. */
    public static double doorWidth(double bodyWidth) { return Math.max(PORTAL_WIDTH * .8, bodyWidth * .9 + .25); }

    public static double doorHeight(double bodyHeight) { return Math.max(PORTAL_HEIGHT * .8, bodyHeight * .62 + .15); }

    /**
     * Same Wavelength: the first foe may be {@link #TUNE_RANGE} off, the second within {@link #TUNE_SPAN} of it; they
     * stay tuned {@link #TUNE_TICKS} ticks, or until {@link #TUNE_BREAK} blocks apart. {@link #TUNE_SHARE} of a blow
     * on one rings down the string into the other (at most {@link #TUNE_CAP}), arriving after a held blast's pulse
     * would ({@link #pulseTicks}). The free pluck lands {@link #PLUCK_TICKS} ticks after the press, when Reverb's
     * gesture pulls the hands apart.
     */
    public static final double TUNE_RANGE = 24, TUNE_SPAN = 8, TUNE_BREAK = 20;
    public static final int TUNE_TICKS = 160, PLUCK_TICKS = GATHER_HEAVY, TUNE_LOBES = 3;
    public static final float TUNE_SHARE = .5F, TUNE_CAP = 4;

    /** The pluck at a tier, to each of the two: 3 + 1 per tier. */
    public static float pluckDamage(int tier) { return 3 + Math.clamp(tier, 1, 5); }

    public static Vec3 hand(LivingEntity entity, Vec3 direction, float partial, boolean offHand) {
        return BodyAnchors.mainShoulder(entity, partial, !offHand).add(direction.scale(.69));
    }

    public static double waveTravel(double distance) { return Mth.clamp(distance / 3.2, 2.5, 24); }

    /** A direction's yaw, in Minecraft's convention (0 is +Z, 90 is −X). */
    public static float yaw(Vec3 direction) { return (float) Math.toDegrees(Math.atan2(-direction.x, direction.z)); }

    public static float pitch(Vec3 direction) {
        return (float) Math.toDegrees(Math.atan2(-direction.y, direction.horizontalDistance()));
    }

    /** Rotation from one mouth's local frame to the other, including their pitch. */
    public static Quaternionf rotation(Vec3 from, float fromYaw, Vec3 to, float toYaw) {
        // In Minecraft, yaw increases clockwise when seen from above and pitch increases downward.
        return new Quaternionf().rotationY(-toYaw * Mth.DEG_TO_RAD)
                .rotateX((pitch(to) - pitch(from)) * Mth.DEG_TO_RAD)
                .rotateY(fromYaw * Mth.DEG_TO_RAD);
    }

    public static Vec3 rotate(Vec3 vector, Vec3 from, float fromYaw, Vec3 to, float toYaw) {
        Vector3d turned = rotation(from, fromYaw, to, toYaw).transform(new Vector3d(vector.x, vector.y, vector.z));
        return new Vec3(turned.x, turned.y, turned.z);
    }

    /** Where a shot comes out of a breach: its place, velocity and heading (in a projectile's rotation convention). */
    public record Routed(Vec3 position, Vec3 velocity, float yaw, float pitch) {}

    /**
     * A shot that crosses the mouth at {@code center} at {@code hit} leaves the other mouth at the same place across its
     * face, just past it, turned with it, at full speed. The server routes real shots with this, and each client moves
     * its own copy of the shot with it the same tick, so the shot is never seen flying on past the mouth it entered.
     */
    public static Routed route(Vec3 hit, Vec3 motion, float shotYaw, float shotPitch, Vec3 center, Vec3 normal, float yaw,
                               Vec3 farCenter, Vec3 farNormal, float farYaw) {
        Vec3 velocity = rotate(motion, normal, yaw, farNormal, farYaw);
        double side = Math.copySign(.025, velocity.dot(farNormal));
        Vec3 out = farCenter.add(rotate(hit.subtract(center), normal, yaw, farNormal, farYaw)).add(farNormal.scale(side));
        // Projectile rotations use atan2(+x, z), the opposite of player yaw.
        Vec3 heading = rotate(Vec3.directionFromRotation(-shotPitch, -shotYaw), normal, yaw, farNormal, farYaw);
        return new Routed(out, velocity, -yaw(heading), -pitch(heading));
    }

    public static Vec3 clip(ServerPlayer player, Vec3 from, Vec3 to) {
        var hit = player.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        return hit.getType() == HitResult.Type.MISS ? to : hit.getLocation();
    }

    /** Segment crossing against the same ellipse the viewer sees. Coordinates refer to the entity's centre. */
    public static Vec3 crossing(Vec3 from, Vec3 to, Vec3 center, Vec3 normal, double width, double height) {
        return crossing(from, to, center, normal, width, height, false);
    }

    /** The same against a square opening, a door's ({@link Doorway}), when {@code square}. */
    public static Vec3 crossing(Vec3 from, Vec3 to, Vec3 center, Vec3 normal, double width, double height, boolean square) {
        double start = from.subtract(center).dot(normal), end = to.subtract(center).dot(normal);
        if (start == end || start * end > 0) return null;
        Vec3 point = from.lerp(to, start / (start - end));
        return inside(point.subtract(center), normal, width, height, square) ? point : null;
    }

    /** Whether an offset falls inside the opening when projected onto its plane. */
    public static boolean inside(Vec3 offset, Vec3 normal, double width, double height) { return inside(offset, normal, width, height, false); }

    /** The same for a square opening when {@code square}. */
    public static boolean inside(Vec3 offset, Vec3 normal, double width, double height, boolean square) {
        Vec3 across = side(normal), up = across.cross(normal).normalize();
        double x = offset.dot(across) / width, y = offset.dot(up) / height;
        return square ? Math.abs(x) <= 1 && Math.abs(y) <= 1 : x * x + y * y <= 1;
    }

    static void privatePiece(ServerPlayer player, Piece piece, Vec3 at, Vec3 to, float scale, int entity, int delay) {
        PacketDistributor.sendToPlayer(player, new SetPiecePayload(piece.ordinal(), at, to, scale,
                entity, player.getRandom().nextInt(), delay));
    }
}

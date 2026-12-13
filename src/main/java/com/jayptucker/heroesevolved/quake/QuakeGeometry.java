package com.jayptucker.heroesevolved.quake;

import com.jayptucker.heroesevolved.motion.BodyAnchors;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Numbers and body anchors Quake's server code and {@code QuakeArt} share, so a blast leaves the palm the player sees. */
public final class QuakeGeometry {
    /** Shockwave's follow-up: the other palm may answer within this many ticks, once. */
    public static final int DOUBLE_TAP_WINDOW = 14;
    /** The Vibration Shell: its radius and how long it stands. */
    public static final double SHELL_RADIUS = 3.2;
    public static final int SHELL_TICKS = 80;
    /** Seismic Lance's reach, and the beat between the punch and the column bursting up. */
    public static final double LANCE_RANGE = 24;
    public static final int LANCE_DELAY = 5;
    /** Pressure Step's launch speed along the aim (about eight blocks). */
    public static final double DASH_SPEED = 1.9;
    /** Read the Pulse: how long a felt heartbeat stays marked, and how much harder the next quake on it lands. */
    public static final int PULSE_TICKS = 100;
    public static final float PULSE_BONUS = 1.25F;
    /** A bullet this close to a blast's line, or about to cross it this tick, is caught. */
    public static final double BULLET_CATCH = 1.8;

    // The three actives of December 2026 (quake/Liquefaction, ShakeLoose, SkippingStone), read by QuakeArt too.

    /** Liquefaction: how far she can aim it and its radius; the beat before the ground turns, and how long it stays liquid. */
    public static final double LIQUEFY_RANGE = 18, LIQUEFY_RADIUS = 3.5;
    public static final int LIQUEFY_DELAY = 12, LIQUEFY_TICKS = 60;
    /** Her foot comes down this many ticks into the stamp (her {@code QUAKE_ROOT} gesture): the ripple leaves it then. */
    public static final int LIQUEFY_STAMP = (int) QuakeMotion.STOMPED;
    /** How long the set ground holds whoever it caught, and the Slowness a body wades through the slurry with. */
    public static final int LIQUEFY_HOLD = 20, LIQUEFY_SLOW = 3;
    /** A body's feet this far under or over the zone's ground still stand in it. */
    public static final double LIQUEFY_DEPTH = 1.25, LIQUEFY_ABOVE = .6;
    public static final int LIQUEFY_STRAIN = 12;

    /** The blow when the slurry sets: 2 + tier. */
    public static float liquefyDamage(int tier) { return 2 + tier; }

    /** Shake Loose: its reach, the beat while the frequency is found, and how long the weapon is gone and the arm numb. */
    public static final double LOOSE_RANGE = 16;
    public static final int LOOSE_TUNE = 8, LOOSE_TICKS = 80, LOOSE_STRAIN = 8;
    /** How long the weapon flies before it lands, and how long it takes to fly back into the hand at the end. */
    public static final int LOOSE_FLY = 10, LOOSE_RETURN = 6;
    /** A numbed body's blows (and shots) land at this share. */
    public static final float LOOSE_NUMB = .5F;

    /** The tear as the weapon comes loose: 2 + half a point per tier. */
    public static float looseDamage(int tier) { return 2 + tier * .5F; }

    /**
     * Where a body holds its weapon: low on its main-hand side, a little in front. The server throws the weapon from here
     * and the drawing shakes it here, so both agree.
     */
    public static Vec3 weaponHand(LivingEntity body, float partial) {
        float yaw = Mth.rotLerp(partial, body.yBodyRotO, body.yBodyRot) * Mth.DEG_TO_RAD;
        Vec3 forward = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw)), right = new Vec3(-Mth.cos(yaw), 0, -Mth.sin(yaw));
        if (body.getMainArm() == HumanoidArm.LEFT) right = right.reverse();
        double w = Math.max(.3, body.getBbWidth());
        return body.getPosition(partial).add(0, body.getBbHeight() * .5, 0).add(right.scale(w * .6)).add(forward.scale(w * .35));
    }

    /** Skipping Stone: blocks a tick, its whole path, its reach round a body, how many surfaces it skips off. */
    public static final double SKIP_SPEED = 2.4, SKIP_RANGE = 36, SKIP_RADIUS = .35;
    public static final int SKIP_SKIPS = 2, SKIP_STRAIN = 6;

    /** Its sting: 4 + half a point per tier, half again for every skip before it struck. */
    public static float skipDamage(int tier, int skips) { return (4 + tier * .5F) * (1 + .5F * skips); }

    /** The way a pellet leaves a surface: its travel mirrored across the face. */
    public static Vec3 reflect(Vec3 travel, Vec3 normal) { return travel.subtract(normal.scale(2 * travel.dot(normal))); }

    private QuakeGeometry() {}

    /** A palm held out along the look: the main hand, or the other one for Double Tap. */
    public static Vec3 palm(Player player, float partial, boolean offHand, double reach) {
        return BodyAnchors.mainShoulder(player, partial, !offHand).add(player.getViewVector(partial).scale(reach));
    }

    /** Between both palms, pushed out along the look. */
    public static Vec3 palms(Player player, float partial, double reach) {
        Vec3 middle = BodyAnchors.shoulder(player, partial, true).lerp(BodyAnchors.shoulder(player, partial, false), .5);
        // The anchors stand too high on a crouching body (the animation skill's rig.md); this keeps the beam where it was.
        return middle.add(player.getViewVector(partial).scale(reach)).subtract(0, player.isCrouching() ? .15 : 0, 0);
    }

    public static void show(ServerLevel level, Piece piece, Vec3 from, Vec3 to, double size, Entity bound) {
        SetPiecePayload.send(level, piece, from, to, (float) size, bound);
    }
}

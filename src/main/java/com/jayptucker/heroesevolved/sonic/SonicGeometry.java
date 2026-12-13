package com.jayptucker.heroesevolved.sonic;

import com.jayptucker.heroesevolved.motion.BodyAnchors;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Numbers and body anchors shared by the server (where a sound starts and how fast it travels) and
 * {@code SonicArt} (where it is drawn), so the voice leaves the mouth the player sees and a pushed wall is
 * drawn exactly where it hits.
 */
public final class SonicGeometry {
    /** A pushed Wall of Sound rolls this far each tick, for this many ticks (twelve blocks). */
    public static final int WALL_PUSH_TICKS = 16;
    public static final double WALL_PUSH_SPEED = 0.75, WALL_HALF = 2.6;
    /** How long Ringing lasts on a target, and what shattering it adds. */
    public static final int RING_TICKS = 120, RING_DAMAGE = 6, RING_RESONANCE = 10;
    /** Sonic Dive: how fast you fall, and how wide and hard the landing is next to an ordinary one. */
    public static final double DIVE_SPEED = 2.4, DIVE_RADIUS = 6;
    public static final int DIVE_MAX = 40;
    /** A harmonic burst or a Note fed by a scream sends this much on top of the scale. */
    public static final float HARMONIC_FLAG = 32;
    /** Echo Map's ring sweeps out at this many blocks a tick. */
    public static final float ECHO_SPEED = 0.8F;

    // The three actives added in December 2026 (rank rewards took the passives' places). The server and SonicArt both
    // read these, so the trail, the boom, the bouncing note and the answer are drawn exactly where and when they land.

    /**
     * Supersonic ({@link Supersonic}): how far the dash flings her and over how many ticks, how wide the boom is round
     * her path, the tick (after the press) it sets off from where she left, and how fast it runs down the path.
     */
    public static final double SUPERSONIC_REACH = 10, SUPERSONIC_WIDTH = 1.8, SUPERSONIC_BOOM_SPEED = 2.5;
    public static final int SUPERSONIC_TICKS = 6, SUPERSONIC_BOOM = 8;
    /** The tick (after the press) the boom reaches a point {@code along} blocks down her path. */
    public static float supersonicBoomAt(double along) { return SUPERSONIC_BOOM + (float) (along / SUPERSONIC_BOOM_SPEED); }
    public static float supersonicDamage(int tier) { return 3 + tier; }

    /**
     * Slapback ({@link Slapback}): how far the note flies in all, how many surfaces it bounces off, how fast it goes,
     * how close it must pass a foe to strike it, and how long a struck foe glows for the singer.
     */
    public static final double SLAPBACK_LENGTH = 40, SLAPBACK_SPEED = 4, SLAPBACK_WIDTH = 1.2;
    public static final int SLAPBACK_BOUNCES = 4, SLAPBACK_GLOW = 100;
    /** A strike after {@code bounces} bounces: louder each time it echoes. */
    public static float slapbackDamage(int tier, int bounces) { return 4 + tier + 2 * bounces; }
    /** The tick (after the throw) the note reaches a point {@code distance} blocks along its path. */
    public static int slapbackAt(double distance) { return (int) Math.ceil(distance / SLAPBACK_SPEED); }

    /**
     * Counterpoint ({@link Counterpoint}): how long the note is held, how far round her it covers a friend, and how far
     * away a shot's thrower can still be answered.
     */
    public static final int COUNTER_TICKS = 40;
    public static final double COUNTER_RADIUS = 5, COUNTER_REACH = 24;
    public static float counterDamage(int tier) { return 4 + tier; }

    private SonicGeometry() {}

    /** Just in front of the mouth: where every cry starts. It moves with her chest and head as a gesture bends them. */
    public static Vec3 mouth(Player player, float partial) {
        Vec3 eye = player.getEyePosition(partial);
        return eye.add(0, -0.12, 0).add(player.getViewVector(partial).scale(0.3)).add(BodyAnchors.neck(player, partial));
    }

    /** The main hand held out along the look: where a Note or a Shatter Note leaves. */
    public static Vec3 hand(Player player, float partial, double reach) {
        return BodyAnchors.mainShoulder(player, partial, true).add(player.getViewVector(partial).scale(reach));
    }

    /** Where a Wall of Sound stands for a player facing {@code normal}: 2.2 blocks ahead at chest height. */
    public static Vec3 wallCenter(Vec3 feet, Vec3 normal) { return feet.add(0, 1.2, 0).add(normal.scale(2.2)); }

    /** Where a pushed wall is after {@code age} ticks. */
    public static Vec3 pushed(Vec3 start, Vec3 normal, float age) {
        return start.add(normal.scale(WALL_PUSH_SPEED * Mth.clamp(age, 0, WALL_PUSH_TICKS)));
    }

    public static void show(ServerLevel level, Piece piece, Vec3 from, Vec3 to, double size, Entity bound) {
        SetPiecePayload.send(level, piece, from, to, (float) size, bound);
    }
}

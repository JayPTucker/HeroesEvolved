package com.jayptucker.heroesevolved.intro;

import com.jayptucker.heroesevolved.combat.Ultimates;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Every awakening is filmed the way an Ultimate is (December 2026: "when an ability intro happens it should be similar
 * to a super; 3rd person camera"). The owner's view leaves their eyes as the power takes hold and plays as a
 * letterboxed shot on the Ultimate camera ({@link Ultimates.Cam}), then hands back when the release has played:
 * <ul>
 *   <li><b>The charge</b> ({@link #charge}): from over the shoulder, round to their side, ending low in front of them,
 *   looking up at a body that is no longer its own.</li>
 *   <li><b>The release</b> starts exactly where the charge ended and goes one of three ways: {@link #wide}, out and up
 *   until the power's whole reach is in frame (a ring of fire, a cold dome, a fracture); {@link #ward}, out to the
 *   side so the owner and the ally it woke for are both in frame; or {@link #follow}, keeping pace with a body that
 *   leaves (a breach), which a take-off ({@link #launch}) starts by holding still outside the crater.</li>
 * </ul>
 * All of it is in one frame per awakening, where the owner stood and the flat way they faced as it began
 * ({@code Session.facing}), so the shots join without a jump. Superspeed keeps its own pair ({@link SpeedRelay#charge},
 * {@link SpeedRelay#lapCam}), Space-Time is left as it was (December 2026: "ignore the intro for Space-Time for now"),
 * and Radiation a far shot of its blast ({@link #blast}). The client setting "Ultimate camera: your own eyes" turns all
 * of it off.
 */
public final class AwakeningCamera {
    /** Where the charge's shot ends (forward, right, up in the frame, and the height it looks at). */
    static final double END_F = 2.6, END_S = 1.9, END_U = .75, END_LOOK = 1.35;
    /** Ticks the charge's shot holds past the release; the release's own shot takes over at once. */
    static final int CHARGE_HOLD = 10;
    /** Ticks after the last key before the view hands back. */
    static final int LINGER = 4;

    private AwakeningCamera() {}

    /** The flat way someone faces (their look, or south if they look straight up or down). */
    public static Vec3 facing(Entity body) {
        Vec3 look = body.getLookAngle().multiply(1, 0, 1);
        return look.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : look.normalize();
    }

    /** The charge's path over {@code ticks}: over the shoulder, round to the side, low in front as it peaks. */
    public static Ultimates.Cam charge(Vec3 origin, Vec3 facing, int ticks) { return charge(origin, facing, ticks, 1); }
    /** The same from one {@code side} of them or the other. */
    public static Ultimates.Cam charge(Vec3 origin, Vec3 facing, int ticks, int side) {
        int round = Math.max(2, Math.round(ticks * .55F));
        return Ultimates.Cam.of(origin, facing)
                .key(0, -3, 1.6, 2, 0, 0, 1.2)
                .key(round, .4, 3.6 * side, 1.7, 0, 0, 1.15)
                .key(Math.max(round + 1, ticks), END_F, END_S * side, END_U, 0, 0, END_LOOK);
    }

    /** {@code who}, seen from whichever side has fewer people in the way of {@code shot}: their right, unless that is worse. */
    public static AwakeningScene.Who seen(AwakeningScene.Who who, java.util.function.Function<AwakeningScene.Who, Ultimates.Cam> shot) {
        java.util.List<net.minecraft.world.phys.AABB> bodies = who.owner().level().getEntitiesOfClass(LivingEntity.class,
                who.owner().getBoundingBox().inflate(8), other -> other != who.owner() && other.isAlive() && !other.isSpectator()).stream().map(LivingEntity::getBoundingBox).toList();
        if (bodies.isEmpty()) return who.from(1);
        return shot.apply(who.from(-1)).hidden(bodies) < shot.apply(who.from(1)).hidden(bodies) ? who.from(-1) : who.from(1);
    }

    /** Starts the charge's shot for {@code owner}; returns the frame's facing, which the release keeps. */
    static Vec3 charge(ServerPlayer owner, int ticks) {
        Vec3 facing = facing(owner);
        charge(owner.position(), facing, ticks).send(owner, ticks + CHARGE_HOLD);
        return facing;
    }

    /**
     * Out and up from the charge's last frame until a ring of {@code reach} round the owner is all in view, seen from in
     * front and to the side so their face is in it too, then a slow drift while it plays, handing back at {@code hold}.
     */
    public static Ultimates.Cam wide(Vec3 origin, Vec3 facing, double reach, int hold) { return wide(origin, facing, reach, hold, 1); }
    private static Ultimates.Cam wide(Vec3 origin, Vec3 facing, double reach, int hold, int side) {
        double f = 2 + reach * .55, s = 3 + reach * .8, u = 2.5 + reach * .55;
        int out = Mth.clamp((int) Math.round(4 + reach * .4), 5, 12);
        return Ultimates.Cam.of(origin, facing)
                .key(0, END_F, END_S * side, END_U, 0, 0, END_LOOK)
                .key(out, f, s * side, u, 0, 0, 1)
                .key(Math.max(out + 1, hold), f * .8, (s * 1.12 + 1) * side, u * 1.05, 0, 0, 1)
                .until(Math.max(out + 1, hold) + LINGER);
    }

    /**
     * Owner and ward both in frame: the eye out to the side of the line between them (the side the charge's shot was
     * on), far enough back to hold both, looking at the point between them, handing back at {@code hold}.
     */
    public static Ultimates.Cam ward(Vec3 origin, Vec3 facing, Vec3 owner, Vec3 ward, int hold) { return ward(origin, facing, owner, ward, hold, 1); }
    private static Ultimates.Cam ward(Vec3 origin, Vec3 facing, Vec3 owner, Vec3 ward, int hold, int on) {
        Vec3 line = ward.subtract(owner).multiply(1, 0, 1);
        double d = line.length();
        Vec3 along = d < 1e-3 ? facing : line.scale(1 / d);
        Vec3 side = new Vec3(-along.z, 0, along.x);
        // The side the charge's shot ended on: the frame's right, or its left.
        Vec3 right = new Vec3(-facing.z, 0, facing.x).scale(on);
        if (side.dot(right) < 0) side = side.scale(-1);
        Vec3 mid = owner.add(ward).scale(.5).add(0, 1, 0);
        double back = Math.max(7, d * .8 + 5), up = 3 + d * .25;
        Vec3 eye = mid.add(side.scale(back)).subtract(along.scale(back * .25)).add(0, up, 0);
        Vec3 later = mid.add(side.scale(back + 1.5)).add(along.scale(back * .15)).add(0, up + .6, 0);
        int out = Mth.clamp((int) Math.round(5 + d * .3), 6, 12);
        Ultimates.Cam cam = Ultimates.Cam.of(origin, facing).key(0, END_F, END_S * on, END_U, 0, 0, END_LOOK);
        cam.key(out, eye, mid);
        cam.key(Math.max(out + 1, hold), later, mid);
        return cam.until(Math.max(out + 1, hold) + LINGER);
    }

    /** Keeps pace with {@code body} (behind, to the side and above it, looking at it) until {@code hold}. */
    public static Ultimates.Cam follow(Vec3 origin, Vec3 facing, Entity body, double back, double up, int hold) {
        return Ultimates.Cam.of(origin, facing)
                .key(0, END_F, END_S, END_U, 0, 0, END_LOOK)
                .follow(6, -back, back * .45, up, body)
                .follow(Math.max(7, hold), -back * 1.1, back * .5, up * 1.1, body)
                .until(Math.max(7, hold) + LINGER);
    }

    /**
     * Worldwalking's release: out to the side while the blade goes round them, then round behind, because what matters is
     * through the cut in front of them. As they go to it the view goes with them, round to the side of the hand that is out,
     * so that what is left between it and the seam is seen when that shuts. Then back and up, for where the splinters go, and
     * it stays until {@code hold} for what falls when the heart goes on. {@code ahead}: how far in front of them it may look
     * (4 in the open); {@code goes}: how far they get; {@code stands}: how far off the seam is; {@code hand}: the side the
     * hand is on (1 their right). Whatever has stopped in {@code bodies} stays in the way, so the shot takes the other side,
     * or goes over their heads, if that shows more: from between two zombies there was nothing to see but zombie.
     */
    public static Ultimates.Cam home(Vec3 origin, Vec3 facing, double ahead, double goes, double stands, int hold, int hand, java.util.List<net.minecraft.world.phys.AABB> bodies) {
        int shuts = com.jayptucker.heroesevolved.worldwalking.WorldwalkingGeometry.WAKE_SHUTS;
        double by = hand, up = 0;
        int least = Integer.MAX_VALUE;
        for (double over : new double[]{0, .8, 1.6, 2.4}) for (int side : new int[]{hand, -hand}) {
            int hidden = 0;
            // The three it stays on longest, and who is seen in each: them, and what is past them.
            double[][] shots = {{-3, 1.2, 2.15, 0, ahead}, {goes * .35 - 2.1, 1.5, 1.95, goes * .35, stands}, {goes - .7, 2.7, 1.75, goes, stands}};
            for (double[] shot : shots) {
                Vec3 eye = place(origin, facing, shot[0], side * shot[1], shot[2] + over);
                for (net.minecraft.world.phys.AABB body : bodies) {
                    if (body.inflate(.7).contains(eye)) hidden += 4;
                    if (body.clip(eye, place(origin, facing, shot[3], 0, 1.45)).isPresent()) hidden += 2;
                    if (body.clip(eye, place(origin, facing, shot[4], 0, 1.45)).isPresent()) hidden++;
                }
            }
            if (hidden < least) { least = hidden; by = side; up = over; }
        }
        return Ultimates.Cam.of(origin, facing)
                .key(0, END_F, END_S, END_U, 0, 0, END_LOOK)
                .key(4, .8, 5.8, 2.4, .2, 0, 1.15)
                .key(9, -.6, 5.4, 2.4, .8, 0, 1.25)
                .key(17, -3, by * 1.2, 2.15 + up, ahead, 0, 1.45)
                .key(shuts - 14, goes * .35 - 2.1, by * 1.5, 1.95 + up, Math.min(ahead, stands + .4), 0, 1.45)
                .key(shuts - 3, goes - .7, by * 2.7, 1.75 + up, (goes + stands) / 2 + .15, 0, 1.4)
                .key(shuts + 2, goes - .9, by * 2.9, 1.8 + up, (goes + stands) / 2 + .1, 0, 1.4)
                .key(shuts + 7, goes - 5.6, by * 4.2, 4.3 + up * .4, stands - .6, 0, .9)
                .key(hold - 1, goes - 6.4, by * 4.6, 4.7 + up * .4, stands - .8, 0, .7)
                .until(hold);
    }
    private static Vec3 place(Vec3 origin, Vec3 facing, double ahead, double right, double up) { return origin.add(facing.scale(ahead)).add(-facing.z * right, up, facing.x * right); }

    /** Ticks a take-off holds on its crater before the view tilts up after the flyer. */
    public static final int LAUNCH_WATCH = 12;

    /**
     * A take-off. The climb leaves at {@code FlightRescue.PEAK} blocks a tick, out of any fixed frame in a tick or two,
     * so the shot holds on what it leaves behind: a fast pull-out to the side of the crater, looking just above it, as
     * the bowl blows open and everything near is thrown out of it (the flyer a streak up out of frame); then a whip-tilt
     * up after them and keeping pace with the climb ({@link #follow}'s offsets) until {@code hold}. Watching the flyer
     * from the ground instead showed only sky and a speck.
     */
    public static Ultimates.Cam launch(Vec3 origin, Vec3 facing, Entity body, int hold) {
        int end = Math.max(LAUNCH_WATCH + 12, hold);
        return Ultimates.Cam.of(origin, facing)
                .key(0, END_F, END_S, END_U, 0, 0, END_LOOK)
                .key(3, 2, 12, 2.5, 0, 0, 2.5)
                .key(LAUNCH_WATCH, 1.2, 13, 3.4, 0, 0, 3.5)
                .follow(LAUNCH_WATCH + 5, -7, 3.2, 3, body)
                .follow(end, -7.7, 3.5, 3.3, body)
                .until(end + LINGER);
    }

    /**
     * The release's shot for an owner whose power reaches {@code reach} (or who saved an ally, then both in frame), sent
     * at once; it begins where the charge's shot ended.
     */
    static void release(ServerPlayer owner, Vec3 origin, Vec3 facing, LivingEntity ward, double reach, int hold) { release(owner, origin, facing, ward, reach, hold, 1); }
    static void release(ServerPlayer owner, Vec3 origin, Vec3 facing, LivingEntity ward, double reach, int hold, int side) {
        Ultimates.Cam cam = ward != null && ward != owner && ward.isAlive()
                ? ward(origin, facing, owner.position(), ward.position(), hold, side)
                : wide(origin, facing, reach, hold, side);
        cam.send(owner, hold + LINGER);
    }

    /**
     * Radiation's last seconds, seen from far off: the view leaves over the shoulder and rises to a high distant shot
     * over {@code ticks}, and cuts at the flash ({@code PowerIntroService} ends it then), when the blackout and the
     * waking on the crater floor are seen from inside.
     */
    public static Ultimates.Cam blast(Vec3 origin, Vec3 facing, int ticks) {
        return Ultimates.Cam.of(origin, facing)
                .key(0, -3, 1.6, 2, 0, 0, 1.2)
                .key(ticks / 3, -9, 6, 4, 0, 0, 1.4)
                .key(ticks, -38, 22, 24, 0, 0, 6)
                .until(ticks + 2);
    }
}

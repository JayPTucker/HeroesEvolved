package com.jayptucker.heroesevolved.cutscene;

import com.jayptucker.heroesevolved.newworld.VolumeGeometry;
import net.minecraft.world.phys.Vec3;

/** How long a chapter's title can be read and how calmly it moves, from its move alone ({@link TitleMove}): for the chapters' own tests. */
public final class TitleReads {
    private TitleReads() {}

    /** Ticks that the whole of the volume's title, VOLUME ONE and "Evolved" under it, is in the picture, inside the letterbox (11% top and bottom), and lit. */
    public static int lettering(TitleMove move) {
        Vec3 up = Vec3.directionFromRotation(0, move.lettersYaw), right = Vec3.directionFromRotation(0, move.lettersYaw + 90);
        // (The letters themselves: the picture has a wide empty border for their shadow.)
        double wide = VolumeGeometry.WIDTH * move.size * .46, high = VolumeGeometry.HEIGHT * move.size * .3;
        int ticks = 0;
        for (int t = 0; t <= move.end; t++) {
            boolean in = move.black(t) < .3F;
            for (int i = 0; i < 4 && in; i++) in = in(move, t, move.letters.add(right.scale(i % 2 == 0 ? wide : -wide)).add(up.scale(i < 2 ? high : -high)));
            if (in) ticks++;
        }
        return ticks;
    }

    /** How fast it turns at its quickest, in degrees a second (over 50 it swings instead of gliding). */
    public static double quickest(TitleMove move) {
        double most = 0;
        for (int t = 1; t <= move.end; t++) {
            Vec3 was = Vec3.directionFromRotation(move.pitch(t - 1), move.yaw(t - 1)), is = Vec3.directionFromRotation(move.pitch(t), move.yaw(t));
            most = Math.max(most, Math.toDegrees(Math.acos(Math.min(1, was.dot(is)))) * 20);
        }
        return most;
    }

    private static boolean in(TitleMove move, float t, Vec3 point) {
        Vec3 look = Vec3.directionFromRotation(move.pitch(t), move.yaw(t)), top = Vec3.directionFromRotation(move.pitch(t) - 90, move.yaw(t));
        Vec3 to = point.subtract(move.at(t)), side = look.cross(top);
        double off = to.dot(look), half = Math.tan(Math.toRadians(move.lens(t) / 2));
        return off > 0 && Math.abs(to.dot(top)) < off * half * .78 && Math.abs(to.dot(side)) < off * half * 16 / 9;
    }
}

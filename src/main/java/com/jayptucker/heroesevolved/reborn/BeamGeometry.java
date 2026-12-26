package com.jayptucker.heroesevolved.reborn;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * The numbers of the scene at Guynorman's kitchen table (docs/volume-two-chapter-one.md, "The tracker"): what the server
 * ({@link TrackerScene}), the lens ({@code client/reborn/BeamFilm}) and the drawing ({@code client/effects/setpiece/BeamArt})
 * all read. Every place is in the lab's own drawing ({@code tools/generate-town-buildings.py}, {@code lab}; its kitchen is x 2
 * to 13, z 20 to 30, and the wall that goes is at z 31), in blocks.
 */
public final class BeamGeometry {
    private BeamGeometry() {}

    // ---- when, in ticks
    /** Both reach for it; their hands meet on it; the colours come down their arms; they try to let go. */
    public static final int REACH = 24, MEET = 38, RUNS = 48, HELD = 62;
    /** Where the hands meet it turns blue; it goes off; it is over. */
    public static final int BLUE = 86, OFF = 106, SPENT = 150;
    /** The lens is out over the roof from here, and back in the kitchen from here. */
    public static final int OUTSIDE = OFF + 5, INSIDE = 152;
    /** The clock lets go of the wall, and is on the floor; everybody looks at him; it is over. */
    public static final int CLOCK = 200, FLOOR = 209, LOOKS = 222, END = 262;

    // ---- where
    /** The tracker on the table; the hands over it; the two who reach, and where he stands behind his chair. */
    public static final Vec3 TRACKER = new Vec3(7.5, 2.03, 24.4), HANDS = new Vec3(7.5, 2.36, 24.34), LEFT = new Vec3(6.85, 1.0625, 23.62), RIGHT = new Vec3(8.15, 1.0625, 23.62),
            HIS = new Vec3(7.5, 1.0625, 27.45);
    /** Where it goes through the wall, and how steeply it climbs from there on. */
    public static final Vec3 WALL = new Vec3(7.5, 3.62, 31.5);
    /** The clock's frame on the wall, and where it comes to lie. */
    public static final Vec3 HANGS = new Vec3(13.9, 3.5, 26.5), LIES = new Vec3(13.35, 1.05, 26.6);
    /** How far it goes across the sky, in blocks, and how wide it is. */
    public static final double FAR = 220;
    public static final float WIDE = .34F;

    /** Which way it goes, one block long. */
    public static final Vec3 WAY = WALL.subtract(HANDS).normalize();
    public static Vec3 along(double blocks) { return HANDS.add(WAY.scale(blocks)); }

    /** How far its front has come at {@code t}, in blocks. */
    public static double front(float t) { return t < OFF ? 0 : FAR * (1 - Math.pow(1 - Mth.clamp((t - OFF) / 9F, 0, 1), 2)); }
    /** How strong it is: at once, a long steady push, and then it thins and is gone. */
    public static float power(float t) {
        if (t < OFF) return 0;
        float in = Mth.clamp((t - OFF) / 2F, 0, 1), out = 1 - Mth.clamp((t - (SPENT - 16)) / 16F, 0, 1);
        return in * out * (.93F + .07F * Mth.sin(t * 1.9F));
    }
    /** How far down their arms the colours have come, shoulder to hand, and how blue it is where they meet. */
    public static float runs(float t) { return Mth.clamp((t - RUNS) / 14F, 0, 1); }
    public static float blue(float t) { float k = Mth.clamp((t - (BLUE - 6)) / 14F, 0, 1); return k * k * (3 - 2 * k); }

    /** Where the {@code i}th of those who only watch stands: round the ends of the table, clear of the two, of him and of the beam. */
    public static Vec3 watcher(int i) {
        Vec3[] all = {new Vec3(4.4, 1.0625, 24.4), new Vec3(10.7, 1.0625, 24.3), new Vec3(4.4, 1.0625, 25.9), new Vec3(10.7, 1.0625, 25.6), new Vec3(5.2, 1.0625, 22.6), new Vec3(10.2, 1.0625, 22.6)};
        Vec3 at = all[i % all.length];
        return i < all.length ? at : at.add(i % 2 == 0 ? -.6 : .6, 0, -.7);
    }
    /** Where the {@code i}th of everybody in it stands: the two hands first, or the one who has both of them ({@code alone}) between their places. */
    public static Vec3 stands(int i, boolean alone) {
        return i == 0 ? alone ? new Vec3(HANDS.x, LEFT.y, LEFT.z) : LEFT : i == 1 ? RIGHT : watcher(i - 2);
    }
    /** Where Peter stands and leans, if he is there: by the kitchen's door. */
    public static final Vec3 PETER = new Vec3(12.4, 1, 21.6);

    /** Whether somebody whose feet are at {@code feet} (in the drawing), {@code tall} high, is in the way of it. */
    public static boolean hits(Vec3 feet, double tall) {
        double z = feet.z - HANDS.z;
        if (z < -.4) return false;
        double y = HANDS.y + WAY.y / WAY.z * z, x = HANDS.x;
        return Math.abs(feet.x - x) < .3 + WIDE && y - WIDE < feet.y + tall && y + WIDE > feet.y;
    }
}

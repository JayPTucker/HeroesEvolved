package com.jayptucker.heroesevolved.time.intro;

import com.jayptucker.heroesevolved.story.prologue.LastDayFinale;
import com.jayptucker.heroesevolved.time.intro.city.CityGrid;
import net.minecraft.world.phys.Vec3;

/**
 * The Space-Time vision's places and reaches (December 2026), shared by the server (who may reach, where people stand,
 * where they may walk) and the drawing (the prompt, the glow, the blur), so a prompt never shows where the server would
 * refuse the reach.
 *
 * <p>Act one is the Last Day's ending held still ({@link LastDayFinale#visionFinale}, at {@link #STILL}): Sylar just out
 * of nowhere behind Peter with Hiro's sword drawn back. Act two is Ted's side, north of ground zero.
 */
public final class VisionGeometry {
    private VisionGeometry() {}

    /** The film tick the first act is held at. */
    public static final float STILL = LastDayFinale.VISION_STILL;

    private static LastDayFinale.Finale finale;

    /** The film's places for the first act (the Last Day's own, with nobody's slab moved). */
    public static LastDayFinale.Finale finale() {
        if (finale == null) finale = LastDayFinale.visionFinale();
        return finale;
    }

    /** Where Sylar stands in the held moment (his feet, a block above the road as the film's places are). */
    public static Vec3 sylar() { return finale().sylar(STILL); }

    /** What the first act's reach is measured to: Sylar's sword hand, drawn back at his right shoulder. */
    public static Vec3 swordHand() { return sylar().add(-0.45, 1.35, 0.1); }

    /** How near the sword hand a visitor's eyes must be to take hold of it. */
    public static final double SWORD_REACH = 3.2;

    /** How far from Sylar the world starts to swim (it is clearest beyond this and worst at arm's length). */
    public static final double BLUR_FROM = 10;

    /** How blurred the world is at {@code distance} blocks from Sylar, 0 (clear) to 1 (at arm's length). */
    public static float blur(double distance) {
        double k = (BLUR_FROM - distance) / (BLUR_FROM - 1.5);
        return (float) Math.clamp(k, 0, 1);
    }

    /** Where the first act begins: up the avenue south of Peter's breach, in sight of all of it, facing it. */
    public static Vec3 swordArrival() {
        Vec3 entry = finale().entry();
        return new Vec3(entry.x, CityGrid.STREET_Y, entry.z + 16);
    }

    /** Where the visitors may walk in the first act: the avenue and its sidewalks, from Sylar's back to well south. */
    public static double[] swordBox() {
        Vec3 s = sylar(), entry = finale().entry();
        return new double[] {-5, 13, s.z - 2.5, entry.z + 26};
    }

    /**
     * Where everyone stands as they reach for the sword in the cutscene (x, z from Sylar): the one who took hold at his
     * right hand, the rest close round it on both sides.
     */
    public static final double[][] GRAB_RING = {{-1.15, 0.2}, {-1.05, -0.95}, {-1.3, 1.1}, {1.1, 0.25}, {1.0, -0.9},
            {-2.1, 0.05}, {2.0, 0.1}, {-1.9, 1.6}, {1.9, 1.5}, {0, -1.6}};

    /** Act two's arrival: up the avenue north of Ted, facing him (south), about 37 blocks off. */
    public static final Vec3 ARRIVAL = new Vec3(4.4, CityGrid.STREET_Y, -114);

    /** Where the visitors may walk in act two: the streets round the plaza, north of it and a little past it. */
    public static final double TED_X0 = -28, TED_X1 = 36, TED_Z0 = -126, TED_Z1 = -64;

    /** Nobody gets nearer Ted than this: the heat pushes them back. */
    public static final double HEAT = 2.6;

    /** How near Ted (horizontally) a visitor must be to reach for him, and for Peter to talk to them. */
    public static final double TED_REACH = 7, PETER_TALK = 8;

    /** Whether eyes at {@code eye} can take hold of the sword. */
    public static boolean reachesSword(Vec3 eye) { return eye.distanceTo(swordHand()) <= SWORD_REACH; }

    /** Whether someone standing at {@code at} can reach for Ted. */
    public static boolean reachesTed(Vec3 at) { return IntroBlast.distance(at.x, at.z) <= TED_REACH; }

    /** At the beginning, how near Sylar anyone may come before time comes back and he throws them off. */
    public static final double PUSH_FROM = 12;
}

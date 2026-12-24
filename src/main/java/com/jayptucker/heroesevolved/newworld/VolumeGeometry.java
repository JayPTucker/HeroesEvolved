package com.jayptucker.heroesevolved.newworld;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * The volume's title (docs/the-new-world.md; the user, December 2026: "a camera that faces down ... pan forward slowly,
 * showing 2D flat text on the ground", and "the camera will pan to the crater AFTER the title card is shown ... it will pan past the crater, then look
 * to the sky, reading: CHAPTER ONE / REBORN", with "the solar flared sun in the background"): its times, the camera's path and where the lettering lies. It opens on
 * bare ground ("start on the blank ground, then move up to the volume, then the crater"), goes slowly forward, up the
 * screen, over the volume's lettering without stopping ("just keep panning by slow"), over the crater and the player lying in it and past them. Then it rises
 * and turns, the day going down to dusk meanwhile, to the first town far off, the lamp on its dome sweeping round and the chapter's title in the sky over it (December 24, 2026: "once our
 * chapter title is shown, instead of looking at the [solar flare], point it at the town. Where we should see the lighthouse light that goes around from the lab"). In
 * a world with no first town it looks up at the sun, struck and flaring, as it did. The server's clock ({@link Landfall}) and the film
 * ({@code client/newworld/VolumeTitle}) both read it. Both letterings are pictures ({@code
 * tools/generate-volume-title.py}) whose shape {@link #WIDTH} by {@link #HEIGHT} must keep.
 */
public final class VolumeGeometry {
    private VolumeGeometry() {}

    /**
     * How long the shot is (ticks), between the strike's film ({@link NewWorldGeometry#AFTER}) and your coming round.
     * Everything after the strike waits this much longer when it is shown.
     */
    public static final int TITLE = 610;
    /**
     * Up from black by {@code IN}, down to it over the last {@code OUT}, with {@code BLACK} ticks of nothing at each end; and
     * how long the strike's own film takes to go to black before it. (All of it was a third quicker, and the fades half as
     * long, until the user: "Make the camera panning and the black-to-white transitions a bit slower. Feels rushed".)
     */
    public static final int BLACK = 4, IN = 34, OUT = 30, CLOSE = 14;
    /** The camera sets off over bare ground at {@code COME} and takes {@code PAN} to go over the lettering, over you and past, in one slow glide. */
    public static final int COME = 20, PAN = 360;
    /** About when it is squarely over the lettering, and over you. */
    public static final int OVER_TITLE = 160, OVER_BODY = 259;
    /** It begins to look up as you leave the bottom of the screen, still going, and takes this long about it; what is left is for reading the sky. */
    public static final int LOOK = COME + PAN - 62, TILT = 140;
    /**
     * The hour it is on the film's own sky, morning or afternoon (whichever puts the sun nearer the way it is going): the
     * sun half way up, so the flare lies along the sky and no land comes into the picture.
     */
    public static final int EAST = 2280, WEST = 9720;
    /** With a town to look at: the hour it opens at, the hour it is by the time the town is in sight, and at the end. The dome's lamp ({@code town/LabGeometry}) is lit by then. */
    public static final int DAY = 9720, DUSK = 13350, LATE = 13700;
    /** When the dome's lamp points straight at the lens; it goes round as fast as it always does. */
    public static final int FACES = 530;
    /** The lens goes in on the town, to between these many degrees, so that a town {@link #TOWN_WIDE} blocks across fills about half the picture; and this much wider than that as it comes to rest, still going in. */
    public static final float TOWN_LENS_LEAST = 12.5F, TOWN_LENS_MOST = 30, TOWN_LENS_EASE = 1.12F;
    public static final double TOWN_WIDE = 135;
    /** Where the town's ground is on the screen, and the middle of the lettering over it: parts of the way from the middle to the edge, down. */
    public static final double TOWN_DOWN = .46, LETTERS_UP = .3;
    /** How much higher the lens rises to see the town over the land before it, at least and at most, in blocks, and how far over the town's own ground it is by then; it is up there well before it has turned to it. */
    public static final double RISE_LEAST = 12, RISE_MOST = 150, RISE_OVER = 22;
    /** Nearer than this (blocks) the town isn't far off, and it looks at the sun. */
    public static final double TOWN_FAR = 220;

    /** Degrees the sun stands over the middle of the screen once it looks up, and the lettering's middle under it. */
    public static final float SUN_OVER = 3.5F, LETTERS_UNDER = 6;
    /** How far along the flare looks as the sun comes into sight and at the end ({@code flare/FlareGeometry}: its wave swells as they read). */
    public static final float FLARE_FROM = com.jayptucker.heroesevolved.flare.FlareGeometry.WAITING, FLARE_TO = .62F;
    /**
     * And over the fall before it (the user: "When the player is falling, the sun you see in the cutscene isn't solar
     * flared"): as far along as space left it ({@code DriftSunArt}'s wave), then this much further a tick up to the title's.
     */
    public static final float FLARE_FALL = .1F, FLARE_A_TICK = .001F;

    /** The camera's height over the ground you struck, and how far short of you it opens, is over the lettering (which reads true from there), and stops (less than 0: past you), in blocks. */
    public static final double UP = 13, START = 18, FROM = 8.4, TO = -8;
    /** The lens: this many degrees top to bottom, whatever the player's own setting. */
    public static final float LENS = 50;
    /** The lettering's size on the ground, and how far short of you its middle lies: before the rubble round the crater. */
    public static final double WIDTH = 14, HEIGHT = 5.25, SHORT = 8.9;

    /** How far up and down from its middle the picture reaches on the ground, between the black bars (the lettering is out of it at the start). */
    public static double seen() { return UP * Math.tan(Math.toRadians(LENS / 2)) * (1 - 2 * .11); }

    /** {@link #away(float, double)} at the height it keeps over open ground. */
    public static double away(float t) { return away(t, 1); }

    /**
     * How far short of the body the camera is, {@code t} ticks in: gathering way over bare ground, steady over the
     * lettering and the body, slowing to a stop past it. {@code tall} times as high as {@link #UP} it sees that much more, and starts so much farther off.
     */
    public static double away(float t, double tall) {
        double from = FROM + (START - FROM) * tall;
        return from + (TO - from) * glide((t - COME) / PAN, .15);
    }

    /** How far it has looked up, {@code t} ticks in: 0 straight down, 1 at the sky. */
    public static float up(float t) {
        return (float) glide((t - LOOK) / TILT, .4);
    }

    /** The hour, {@code t} ticks in, with a town to look at: the day goes by as the lens rises and turns to it. */
    public static double hour(float t) {
        return Mth.lerp(glide((t - (LOOK - 50)) / (TILT + 30), .4), DAY, DUSK) + (LATE - DUSK) * Mth.clamp((t - LOOK - TILT + 20) / (TITLE - LOOK - TILT + 20), 0, 1);
    }

    /** How much of its rise is done. */
    public static double risen(float t) { return glide((t - (LOOK - 40)) / 120.0, .4); }

    /** The lens, in degrees, for a town {@code off} blocks away: at rest, and {@code t} ticks in. */
    public static float townLens(double off) { return (float) Mth.clamp(Math.toDegrees(Math.atan(TOWN_WIDE / off)) * 1.1, TOWN_LENS_LEAST, TOWN_LENS_MOST); }
    public static float lens(float t, double off) {
        float rest = townLens(off);
        return Mth.lerp((float) glide((t - LOOK - 20) / (TILT + 10), .4), LENS, rest * TOWN_LENS_EASE) - rest * (TOWN_LENS_EASE - 1) * Mth.clamp((t - LOOK - TILT) / (TITLE - LOOK - TILT), 0, 1);
    }

    /** Degrees from the middle of a lens {@code lens} degrees high to {@code part} of the way to its edge. */
    public static double down(double part, float lens) { return Math.toDegrees(Math.atan(part * Math.tan(Math.toRadians(lens / 2)))); }

    /** From 0 to 1: gathering way over the first {@code ease} of it, steady, and slowing over the last. Its quickest is as slow as it can be. */
    private static double glide(double at, double ease) {
        double k = Mth.clamp(at, 0, 1), full = 1 / (1 - ease);
        return k < ease ? full * k * k / (2 * ease) : k > 1 - ease ? 1 - full * (1 - k) * (1 - k) / (2 * ease) : full * (k - ease / 2);
    }

    /** How far along the flare looks, {@code t} ticks in. */
    public static float flare(float t) {
        float k = Mth.clamp((t - LOOK - TILT / 2F) / (TITLE - LOOK - TILT / 2F), 0, 1);
        return FLARE_FROM + (FLARE_TO - FLARE_FROM) * k * (2 - k);
    }

    /** How far along the flare looks {@code ticks} into the fall, from the moment they open their eyes. */
    public static float falling(float ticks) { return Math.min(FLARE_FROM, FLARE_FALL + FLARE_A_TICK * Math.max(0, ticks)); }

    /** How black the screen is, {@code t} ticks in. */
    public static float black(float t) {
        return Math.max(1 - soft((t - BLACK) / (IN - BLACK)), soft((t - (TITLE - OUT)) / (OUT - BLACK)));
    }

    /** A fade that starts and ends gently. */
    public static float soft(float at) {
        float k = Mth.clamp(at, 0, 1);
        return k * k * (3 - 2 * k);
    }

    /** Level, the way {@code yaw} faces: up the screen of a camera that looks straight down. */
    public static Vec3 forward(float yaw) {
        double r = Math.toRadians(yaw);
        return new Vec3(-Math.sin(r), 0, Math.cos(r));
    }

    /**
     * Where on the picture the lens sees {@code x, y, z}, as {u, v}, from where it is held at {@code eye} over the ground
     * {@code at}: the lettering is laid flat at that height and carried down (or up) each line of sight onto the real land, so
     * from there it reads true however the ground lies.
     */
    public static float[] uv(Vec3 at, float yaw, Vec3 eye, double x, double y, double z) {
        return lettered(at.add(forward(yaw).scale(-SHORT)), yaw, eye, x, y, z);
    }

    /** The same for a picture of this size lying with its middle at {@code middle} (the first volume's is on the End's island). */
    public static float[] lettered(Vec3 middle, float yaw, Vec3 eye, double x, double y, double z) {
        double k = (eye.y - middle.y) / Math.max(.5, eye.y - y);
        double dx = eye.x + (x - eye.x) * k - middle.x, dz = eye.z + (z - eye.z) * k - middle.z;
        Vec3 f = forward(yaw);
        double along = dx * f.x + dz * f.z, right = -dx * f.z + dz * f.x;
        return new float[]{(float) (.5 + right / WIDTH), (float) (.5 - along / HEIGHT)};
    }
}

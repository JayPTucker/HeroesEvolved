package com.jayptucker.heroesevolved.company;

import net.minecraft.world.phys.Vec3;

/**
 * The holding camp's numbers that the server and the drawing share ({@link Camp}, the {@code company_camp} blueprint drafted
 * by {@code tools/draft-company-camp.py}, and the floodlights' night beams in {@code CompanyArt.campLights}).
 * {@code CampGameTests} compares the blueprint's {@code @lamp} cells with {@link #lamps}.
 */
public final class CampLayout {
    private CampLayout() {}

    /** The blueprint the camp is drawn from. */
    public static final String BLUEPRINT = "company_camp";
    /** The fence runs this far out from the middle (a square {@code 2R + 1} across); its way in faces south. */
    public static final int R = 13;
    /** The ground is levelled to the middle's height out to {@code R + 1}, then eased into the land over this many. */
    public static final int FEATHER = 4;
    /** The floodlights stand on the fence's corners, this high over the ground people stand on. */
    public static final int LAMP_UP = 7;

    /** The four floodlights' middles, from the bottom middle of the camp's middle block, clockwise from the north-west. */
    public static Vec3[] lamps() {
        return new Vec3[] {new Vec3(-R, LAMP_UP + .5, -R), new Vec3(R, LAMP_UP + .5, -R), new Vec3(R, LAMP_UP + .5, R),
                new Vec3(-R, LAMP_UP + .5, R)};
    }
}

package com.jayptucker.heroesevolved.time.wayback;

import com.jayptucker.heroesevolved.cutscene.TitleMove;
import com.jayptucker.heroesevolved.cutscene.TitleMove.Track;
import com.jayptucker.heroesevolved.newworld.VolumeGeometry;
import com.jayptucker.heroesevolved.time.intro.city.CityGrid;
import net.minecraft.world.phys.Vec3;

/**
 * VOLUME ONE, CHAPTER THREE, "103 Years Ago...", as the party lands in the stopped second (docs/volume-one/way-back-plan.md, "The
 * title"): where its lens goes, and when ({@link TitleMove}).
 *
 * <p>The lettering lies in the crossroads south of where they land ({@link WayBackMoment#LANDING}): the only ground there as
 * wide as it is with nothing over it. The street up to them has its trees' crowns over both sides, the lamps, and cars at the
 * curbs, and its walks are a step up. From there the lens goes up the middle of that street between the trees, coming down
 * behind the party, and on past them by the near end of their line. It looks up the street the whole way: the held blast
 * stands across the far end of it, dark, and the card hangs before that, over their heads. (The first one turned the way
 * they face at the end: Sylar and the breach are round the corner from there, so it ended on a parked cab with nobody in
 * it.) Nothing there moves yet: {@link WayBackPast} waits for it.</p>
 */
public final class ChapterThreeGeometry {
    private ChapterThreeGeometry() {}

    /** Where the crossing is, its middle, and the way up the lettering (north, up the street). */
    private static final double Y = CityGrid.STREET_Y;
    public static final Vec3 LETTERS = new Vec3(36, Y, 99.8);
    private static final float NORTH = 180;
    /** Eight blocks wide, curb to curb. */
    public static final double SIZE = 8 / VolumeGeometry.WIDTH;
    /** How high over the street the lens is over the lettering, and past them (their heads stay under the card). */
    private static final double HIGH = VolumeGeometry.UP * SIZE, LOW = 1.75;

    public static final int END = 392;

    /** The move past a party of {@code count}. */
    public static TitleMove move(int count) {
        // The end of their line nearest the way up the street (WayBackMoment.landing).
        Vec3 last = WayBackMoment.landing(0);
        for (int i = 1; i < Math.min(count, 5); i++) if (WayBackMoment.landing(i).x > last.x) last = WayBackMoment.landing(i);
        return TitleMove.of(END).black(10).gather(.45)
                .way(4, END - 10, new Vec3(36, 0, LETTERS.z + 2.7), new Vec3(36, 0, 92), new Vec3(36.1, 0, 82), last.add(1, 0, 2.5))
                .look(Track.of(Y + HIGH, new double[]{150, 150, Y + LOW}),
                        Track.of(NORTH, new double[]{200, 150, 174}),
                        Track.of(90, new double[]{126, 166, -9}))
                .lens(Track.of(VolumeGeometry.LENS, new double[]{230, 130, 56}))
                .letters(LETTERS, NORTH, SIZE)
                .card(276, END - 10, 18, -6, .52)
                .build();
    }
}

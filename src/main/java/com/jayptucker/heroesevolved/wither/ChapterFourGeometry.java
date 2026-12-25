package com.jayptucker.heroesevolved.wither;

import com.jayptucker.heroesevolved.cutscene.TitleMove;
import com.jayptucker.heroesevolved.cutscene.TitleMove.Track;
import com.jayptucker.heroesevolved.newworld.VolumeGeometry;
import net.minecraft.world.phys.Vec3;

/**
 * VOLUME ONE, CHAPTER FOUR, "Fight or Flight", before the Wither that has Claire (docs/wither.md, "The title"): where its lens
 * goes, and when ({@link TitleMove}).
 *
 * <p>The lettering lies on the Ossuary's floor west of the way in, between the pylon and the broken pillar: the open floor
 * nearest them that is as wide as it is. The lens goes east over it and looks up, still high over the floor (over the broken
 * pillar, which filled half the picture from any lower): to Claire first, close, shut in her cage under the crown (the user,
 * December 22, 2026: "Make sure in the Wither cutscene it shows Claire trapped at the top in her cage"). Then it comes down
 * behind their backs as the Wither drops out of its tear before them, and rests by the floor: them, the Wither over them,
 * the card, and her over it all. The arrival itself waits for {@link #ARRIVES}.</p>
 */
public final class ChapterFourGeometry {
    private ChapterFourGeometry() {}

    /** Where the lettering's middle lies from the floor's middle, and the way up it (east): as near the pylon as VOLUME ONE's own tops clear it. Its size: ten and a half blocks across. */
    private static final double X = -12.75, Z = -20.8;
    private static final float EAST = -90;
    public static final double SIZE = .72;
    private static final double HIGH = VolumeGeometry.UP * SIZE, OVER = 11, LOW = .95;

    /** The lens is on her from about here until then. */
    public static final int HER = 222, HER_TO = 268;
    /** The tear opens over the dais this far in: it drops into the shot as the lens comes down from her. */
    public static final int ARRIVES = HER_TO + 4, LANDS = ARRIVES + WitherGeometry.ARRIVAL_LAND;
    public static final int END = LANDS + 130;

    /** Where the {@code i}th of the party stands: side by side across the way in, facing the dais. */
    public static Vec3 stands(int i) {
        double[] across = {0, -1.4, 1.4, -2.8, 2.8, -4.2, 4.2};
        return WitherGeometry.floor().add(across[i % across.length], 0, -19.5 - i / across.length * 1.5);
    }

    /** The move past a party of {@code count}. */
    public static TitleMove move(int count) {
        Vec3 floor = WitherGeometry.floor();
        double end = 0;
        for (int i = 0; i < Math.min(count, 7); i++) end = Math.max(end, stands(i).x - floor.x);
        Vec3 rest = floor.add(end + 1.7, 0, -25.4), her = WitherGeometry.claireCage().add(0, WitherGeometry.CLAIRE_CAGE_HEIGHT * .5, 0);
        // Nearly to the dais: a little to their side of it.
        float yaw = (float) (Math.toDegrees(Math.atan2(rest.x - floor.x, floor.z - rest.z)) * .8);
        // (The turn up to her is slow on purpose, 45 degrees a second at its quickest: at 59 it was a swing.)
        return TitleMove.of(END).black(10)
                // (It sets off this near the lettering so that both lines of it are in the picture for three seconds.)
                .way(4, END - 10, floor.add(X - 2.6, 0, Z), floor.add(X + 3, 0, Z), floor.add(-3.2, 0, -22), rest)
                .look(Track.of(floor.y + HIGH, new double[]{100, 104, floor.y + OVER}, new double[]{HER_TO - 14, 84, floor.y + LOW}),
                        Track.of(EAST, new double[]{94, 142, yaw}),
                        Track.of(90, new double[]{92, 140, -22.5}))
                .focus(her, Track.of(0, new double[]{92, 136, 1}, new double[]{HER_TO - 6, 62, 0}))
                .lens(Track.of(VolumeGeometry.LENS, new double[]{112, 114, 15}, new double[]{HER_TO - 6, 56, 70}))
                .letters(floor.add(X, 0, Z), EAST, SIZE)
                .card(LANDS + 14, END - 10, 18, -8.5F, .6)
                .build();
    }
}

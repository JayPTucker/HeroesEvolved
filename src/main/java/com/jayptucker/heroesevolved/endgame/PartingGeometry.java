package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.endgame.ReckoningGeometry.Cast;
import com.jayptucker.heroesevolved.endgame.ReckoningGeometry.Who;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * The parting (docs/the-living-seal.md, "The ending that is undone"): whoever ran him through from behind does not go as soon as it is
 * done. They pull the blade out of him and stand back while the one they were finishes it; and with that one hurt on the ground and
 * everyone gathered round them, they look to Peter. The user, December 25, 2026: "he would instead look to Peter (this is after
 * the present day space time user hits the ground hurt and everyone gathers) Peter would say 'W- what did you do?! You can't step on a
 * butterfly…' and the space-time user from the future would say 'I'm… so sorry for what is to come.  It was the only way' Sylar would be
 * staggered on the ground laughing as we watch the space-time user fade away like in the current cutscene." And of what they answer, December
 * 27, 2026: "Just change it to, 'I.. I'm so sorry...' and then they fade away out of the timeline as they no longer exist."
 *
 * <p>It is put into the last cut after the others have seen to the one the burst threw ({@link LastCutGeometry#TEND}) and before he cracks:
 * the cut's own clock stands still for {@link #TICKS} more ({@link LastCutGeometry#cut}), the same with anyone there and with nobody.
 * Beats count from when it begins ({@code p}). Only where the ending that is undone was seen first; there is nobody to part from without
 * it. Read by the server ({@link LastCut}, {@link Reckoning}), the film ({@code client/hole/PartingFilm}), the bodies ({@link UndoneMotion},
 * {@code story/actor/RuptureMotion}) and the drawing ({@code setpiece/UndoneArt}).</p>
 */
public final class PartingGeometry {
    private PartingGeometry() {}

    public static final int TICKS = 330;

    /** His legs begin to go; and he is down on both knees and a hand. */
    public static final int DOWN = 6, FALLEN = 22;
    /** Whoever came back walks in from here, and stands by the second; takes their eyes off the one they were, for Peter. */
    public static final int WALKS = 4, STANDS = 40, REGARDS = 44;
    /** Peter asks it; it is theirs to answer, and for a while they can't; "I.."; and, once that has been got past, their eyes on his: "I'm so sorry..." */
    public static final int ASKS = 58, HEARS = 150, ANSWERS = 186, SORRY = ANSWERS + 8;
    /** He laughs, from the first of it: a breath through the nose; and then all of it, his face to the sky. */
    public static final int LAUGHS = 232, HOWLS = LAUGHS + 20;
    /** They begin to come apart; and there never was anyone there. */
    public static final int GOES = 262, NEVER = 302;

    /** How much of whoever came back is still there, 1 to 0. */
    public static float there(float p) { return 1 - ease(p, GOES, NEVER); }

    /** Who asks them: Peter; Claire with only her there; nobody with neither. */
    public static Who asks(Cast cast) { return cast.peter() ? Who.PETER : cast.claire() ? Who.CLAIRE : null; }

    /** How hard he laughs, 0 to 1, over how hard it ever gets; each of it is a {@link #HA} long. */
    public static float laughs(float p) { return .3F * ease(p, LAUGHS, LAUGHS + 5) + .7F * ease(p, LAUGHS + 12, HOWLS + 4); }
    public static final float HA = 5.2F;

    // ------------------------------------------------------------------ where whoever came back stands

    /** How far they step back as the blade comes out of him, and where they stand after: behind him, in line with the one before him. */
    private static final double STEP = 1.15, BEHIND = 2.9;
    /** How far the burst shoves them. */
    private static final double SHOVED = .55;
    /** Where they stand for the parting: off to Peter and Claire's side of him, a little behind. */
    private static final double BACK = 1.5, BESIDE = 2.4;
    /** The walk round to behind him: over by the time the one they were is there. */
    private static final int ROUND = UndoneGeometry.CLEAR + 5, SETTLED = UndoneGeometry.LEAD + LastCutGeometry.BLINK_IN + 2;

    /** How far back from where they struck they are at {@code u}. */
    public static double step(float u) { double k = Mth.clamp((u - UndoneGeometry.PULLS - 1) / (UndoneGeometry.CLEAR - UndoneGeometry.PULLS), 0, 1); return STEP * k * (2 - k); }

    /**
     * Where they stand at {@code u} on the film's clock, {@code p} into the parting (below 0 before it), on the flat: {@code out} is the way from him to
     * where they struck, {@code facing} to the one before him, {@code to} the side of him Peter and Claire are on.
     */
    public static Vec3 stands(Vec3 him, Vec3 out, Vec3 facing, Vec3 to, float u, float p) {
        Vec3 struck = LastCutGeometry.front(him, out).add(out.scale(step(u)));
        Vec3 behind = him.subtract(facing.scale(BEHIND + SHOVED * shoved(u - UndoneGeometry.LEAD)));
        if (u <= ROUND) return struck;
        // Round him, not through him.
        float k = ease(u, ROUND, SETTLED);
        Vec3 at = struck.lerp(behind, k);
        if (p <= 0) return at;
        return at.lerp(him.subtract(facing.scale(BACK)).add(to.scale(BESIDE)), ease(p, WALKS, STANDS));
    }
    private static double shoved(float t) { double k = Mth.clamp(LastCutGeometry.burst(t) / 9, 0, 1); return 1 - (1 - k) * (1 - k); }

    /** How far they have looked round from the one they were to Peter, 0 to 1; and back to the one they were, as they go. */
    public static float regards(float p) { return ease(p, REGARDS, REGARDS + 11) * (1 - ease(p, LAUGHS + 8, LAUGHS + 22)); }

    /** How far everyone's eyes are on whoever came back, 0 to 1, from Peter and Claire (or the one on the ground) to him again. */
    public static float minded(float p) { return ease(p, 2, 14) * (1 - ease(p, NEVER + 4, NEVER + 16)); }

    private static float ease(float at, float from, float to) { return UndoneGeometry.ease(at, from, to); }
}

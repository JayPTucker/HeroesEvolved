package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.hole.TriesFilm;
import com.jayptucker.heroesevolved.endgame.LastCut;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.hash;
import static com.jayptucker.heroesevolved.endgame.TriesGeometry.COUNTED;
import static com.jayptucker.heroesevolved.endgame.TriesGeometry.TIMELINES;
import static net.minecraft.util.Mth.*;

/**
 * Where every mark they scratched in the ground is (endgame/TriesGeometry has how many of them there are by when): in fives, a stroke across each four, on the
 * tops of the blocks round where they stand, the nearest first, and none in the fire. {@link TriesArt} draws them; {@link TriesFilm} has somebody at the
 * {@link com.jayptucker.heroesevolved.endgame.TriesGeometry#COUNTED one} that is scratched before the lens, with the point of the sword on it.
 */
public final class TriesMarks {
    private TriesMarks() {}

    /** How many there are to a block: four fives. */
    private static final int FIVES = 4, A_BLOCK = 5 * FIVES;
    /** About where the one before the lens is, from where they all began: away from the fire, and toward the side it is filmed from. */
    private static final double BACK = .7, ALONG = -.1;

    /** One stroke of it: where its ends are (from {@link #ox} and {@link #oz}), how high, and how wide. */
    record Mark(float ax, float az, float bx, float bz, float y, float wide) {}
    private static final List<Mark> MARKS = new ArrayList<>();
    private static @Nullable Vec3 marked;
    private static @Nullable ClientLevel in;
    /** The block they are measured from, so that far out in a world they are where they should be. */
    static double ox, oz;

    /** All of them, worked out once. */
    static List<Mark> all(TriesFilm.Place place) { scratch(place); return MARKS; }

    /** The two ends of the one before the lens, the one it is begun at first; or null with nowhere to scratch it. */
    public static Vec3 @Nullable [] counted(TriesFilm.Place place) {
        scratch(place);
        if (MARKS.size() < COUNTED) return null;
        Mark m = MARKS.get(COUNTED - 1);
        return new Vec3[]{new Vec3(m.ax + ox, m.y, m.az + oz), new Vec3(m.bx + ox, m.y, m.bz + oz)};
    }

    private record Top(int x, int z, double y, double far) {}

    private static void scratch(TriesFilm.Place place) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc == null ? null : mc.level;
        if (place.at().equals(marked) && level == in) return;
        in = level; marked = place.at();
        MARKS.clear();
        ox = Math.floor(marked.x); oz = Math.floor(marked.z);
        List<Top> tops = new ArrayList<>();
        for (int x = -12; x <= 12; x++) for (int z = -12; z <= 12; z++) {
            Vec3 mid = new Vec3(ox + x + .5, marked.y, oz + z + .5), from = mid.subtract(marked);
            if (from.dot(place.away()) < -2.2) continue;
            // (With no world, tools/cut-stills.py's plain floor.)
            Double y = level == null ? (Double) marked.y : LastCut.top(level, mid, marked.y + 1.3, marked.y - 1.6);
            if (y == null) continue;
            tops.add(new Top(x, z, y, from.horizontalDistance() + .8 * hash(51, x * 31 + z)));
        }
        tops.sort(Comparator.comparingDouble(Top::far));
        // The one before the lens is where there is room for whoever is at it.
        int shown = (COUNTED - 1) / A_BLOCK;
        if (tops.size() > shown) {
            Vec3 wants = marked.add(place.away().scale(BACK)).add(place.side().scale(ALONG));
            int best = 0;
            for (int i = 1; i < tops.size(); i++) if (off(tops.get(i), wants) < off(tops.get(best), wants)) best = i;
            Top one = tops.get(best);
            tops.set(best, tops.get(shown));
            tops.set(shown, one);
        }
        for (int i = 0; i < TIMELINES; i++) {
            if (i / A_BLOCK >= tops.size()) break;
            Top top = tops.get(i / A_BLOCK);
            int block = i / A_BLOCK, five = i % A_BLOCK / 5, k = i % 5, id = block * 100 + five * 10;
            // (Each block of them the way whoever scratched it was facing.)
            float turn = block == shown ? (float) Math.atan2(-place.away().x, place.away().z) : (int) (4 * hash(52, block)) * HALF_PI + .22F * (hash(53, block) - .5F), size = .36F + .06F * hash(54, id);
            float cx = (five % 2 - .5F) * .47F + .05F * (hash(55, id) - .5F), cz = (five / 2 - .5F) * .47F + .05F * (hash(56, id) - .5F);
            float ax, az, bx, bz;
            if (k < 4) {
                ax = cx + (k - 1.5F) * .098F + .02F * (hash(57, id + k) - .5F); bx = ax + .035F * (hash(58, id + k) - .5F);
                az = cz - size / 2 + .05F * hash(59, id + k); bz = cz + size / 2 - .06F * hash(60, id + k);
            } else { ax = cx - .22F; bx = cx + .22F; az = cz + .13F; bz = cz - .12F; }
            float s = sin(turn), o = cos(turn);
            MARKS.add(new Mark(top.x + .5F + ax * o - az * s, top.z + .5F + ax * s + az * o, top.x + .5F + bx * o - bz * s, top.z + .5F + bx * s + bz * o, (float) top.y + .006F, .013F + .007F * hash(61, id + k)));
        }
    }
    private static double off(Top top, Vec3 wants) { return Math.hypot(ox + top.x + .5 - wants.x, oz + top.z + .5 - wants.z); }
}

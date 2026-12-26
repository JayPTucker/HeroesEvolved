package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.hole.TriesFilm;
import com.jayptucker.heroesevolved.endgame.LastCut;
import com.jayptucker.heroesevolved.endgame.TriesGeometry.Act;
import com.jayptucker.heroesevolved.endgame.TriesGeometry.Try;
import com.jayptucker.heroesevolved.endgame.TriesMotion;
import com.jayptucker.heroesevolved.endgame.UndoneGeometry;
import com.jayptucker.heroesevolved.network.LastCutPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.hash;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.smooth;
import static com.jayptucker.heroesevolved.endgame.TriesGeometry.*;
import static net.minecraft.util.Mth.*;

/**
 * Every other time they tried, as drawn ({@link TriesFilm}; {@link UndoneArt} calls this): a mark scratched in the ground for each
 * of them, in fives, spreading out from where they stand until there are as many as they say there are; the seam each of them
 * comes and goes by, smaller and quieter the less time they have; the dust they come down in; and behind it all a clock's
 * face against the fire, its hands thrown back once more every time they go.
 */
final class TriesArt {
    private TriesArt() {}

    private static final Vec3 SKY = new Vec3(0, 1, 0);
    private static final float[] CUT = Canvas.rgb(0x3E3626), CHALK = Canvas.rgb(0xE6E2B4), ASH = Canvas.rgb(0xCFC79A);

    static void draw(Canvas c, LastCutPayload cut, float u, float comfort) {
        if (u < FIRST - 6 || u > UndoneGeometry.REWIND + UNDONE) return;
        TriesFilm.Place place = TriesFilm.place(cut);
        if (place == null) return;
        if (c.solid()) marks(c, place, u);
        if (u < UndoneGeometry.LEAVES) { comings(c, place, u, comfort); dial(c, place, u, comfort); }
        if (u >= ALL && u < UndoneGeometry.LEAVES + 2) UndoneArt.smoulders(c, place.at(), place.away(), u, smooth(ALL, ALL + 6, u));
        // It goes to the last of them as it did to the first: with the cut.
        if (u >= FIRST - 3 && u < FIRST + 9) LastCutArt.seam(c, place.at(), u - FIRST + 3, comfort);
    }

    // ------------------------------------------------------------------ there and back again

    private static void comings(Canvas c, TriesFilm.Place place, float u, float comfort) {
        for (Try t : ALL_OF_THEM) {
            float here = t.out() - t.in();
            if (u < t.in() - 3 || u > t.out() + 8) continue;
            // (Those who are only there because the lens has moved have been there all along.)
            boolean came = t.in() != TALK && t.in() != TALK_TWO && t.in() != TALK_MORE && t.in() != ALL;
            Vec3 at = TriesFilm.stands(place, t, u);
            if (at == null) continue;
            // The less time there is, the less there is of it: many of them a second are a flicker and not a flash.
            float much = clamp(here / 30, .3F, 1), lasts = 4 + 6 * much, bright = comfort * (t.in() >= ALL ? .55F : .25F + .75F * much);
            if (came) LastCutArt.seam(c, at, (u - t.in() + 2) * 10 / lasts, bright);
            if (t.goes()) LastCutArt.seam(c, at, (u - t.out() + 2) * 10 / lasts, bright);
            float down = u - t.in() - TriesMotion.DOWN;
            if (t.act() == Act.COMES && here > 14 && down > 0 && down < 24) InheritanceArt.dust(c, at, .25F, 1.4F, down, 24, 9, .3F, .4F, ASH, 1300 + t.id());
        }
    }

    /** The clock of it, standing against the fire: back a whole turn each time they go, and the hands still going when the next one does. */
    private static void dial(Canvas c, TriesFilm.Place place, float u, float comfort) {
        if (!c.glow()) return;
        float shown = .5F * smooth(FIRST, FIRST + 8, u) * (1 - .55F * smooth(TALK - 2, TALK, u)) * (1 - smooth(THINS, ALONE, u));
        if (shown <= .01F) return;
        float turned = 0;
        List<Try> again = again();
        turned -= turn(u - FIRST, 14);
        for (int i = 0; i < again.size() - 1; i++) turned -= turn(u - again.get(i).out(), Math.min(14, again.get(i + 1).out() - again.get(i).out()));
        // (While they talk, it keeps what time there is.)
        if (u > TALK) turned -= .02F * (u - TALK);
        UndoneArt.face(c, place.at().subtract(place.away().scale(2.15)).add(0, 1.9, 0), place.away(), 2.7F, turned, shown * comfort);
    }
    private static float turn(float since, float takes) { float k = clamp(since / takes, 0, 1); return TWO_PI * (1 - (1 - k) * (1 - k) * (1 - k)); }

    // ------------------------------------------------------------------ one for each of them

    /** How long they take to go from the ground again, as it all runs back. */
    private static final float UNDONE = 26;
    /** How many there are to a block: four fives, a stroke across each four. */
    private static final int FIVES = 4, A_BLOCK = 5 * FIVES;

    /** One stroke of it: where its ends are. */
    private record Mark(float ax, float az, float bx, float bz, float y, float wide) {}
    private static final List<Mark> MARKS = new ArrayList<>();
    private static @Nullable Vec3 marked;
    private static @Nullable ClientLevel in;

    private static void marks(Canvas c, TriesFilm.Place place, float u) {
        scratch(place);
        float undone = clamp((u - UndoneGeometry.REWIND - 4) / (UNDONE - 4), 0, 1);
        int n = Math.min(MARKS.size(), Math.round(tried(u) * (1 - undone) * (1 - undone)));
        for (int i = 0; i < n; i++) {
            Mark m = MARKS.get(i);
            float dx = m.bx - m.ax, dz = m.bz - m.az, long_ = sqrt(dx * dx + dz * dz), px = -dz / long_ * m.wide, pz = dx / long_ * m.wide;
            // Deep and dark where the point went in, and the ground's own pale dust along one side of it.
            stroke(c, m.ax + 1.2F * px, m.az + 1.2F * pz, m.bx + 1.2F * px, m.bz + 1.2F * pz, m.y, .45F * px, .45F * pz, CHALK);
            stroke(c, m.ax, m.az, m.bx, m.bz, m.y + .002F, px, pz, CUT);
        }
    }
    /** From wide to nothing, flat on the ground (seen from over it). */
    private static void stroke(Canvas c, float ax, float az, float bx, float bz, float y, float px, float pz, float[] tint) {
        c.v(ax - px + ox, y, az - pz + oz, tint, 1); c.v(ax + px + ox, y, az + pz + oz, tint, 1); c.v(bx + .35F * px + ox, y, bz + .35F * pz + oz, tint, 1);
        c.v(ax - px + ox, y, az - pz + oz, tint, 1); c.v(bx + .35F * px + ox, y, bz + .35F * pz + oz, tint, 1); c.v(bx - .35F * px + ox, y, bz - .35F * pz + oz, tint, 1);
    }
    /** The block they are measured from, so that far out in a world they are where they should be. */
    private static double ox, oz;

    /** Works out where each of them goes, once: on the tops of the blocks round where they stand, the nearest first, and none in the fire. */
    private static void scratch(TriesFilm.Place place) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || level == in && place.at().equals(marked)) return;
        in = level; marked = place.at();
        MARKS.clear();
        ox = Math.floor(marked.x); oz = Math.floor(marked.z);
        record Top(int x, int z, double y, double far) {}
        List<Top> tops = new ArrayList<>();
        for (int x = -12; x <= 12; x++) for (int z = -12; z <= 12; z++) {
            Vec3 mid = new Vec3(ox + x + .5, marked.y, oz + z + .5), from = mid.subtract(marked);
            if (from.dot(place.away()) < -2.2) continue;
            Double y = LastCut.top(level, mid, marked.y + 1.3, marked.y - 1.6);
            if (y == null) continue;
            tops.add(new Top(x, z, y, from.horizontalDistance() + .8 * hash(51, x * 31 + z)));
        }
        tops.sort(java.util.Comparator.comparingDouble(Top::far));
        for (int i = 0; i < TIMELINES; i++) {
            if (i / A_BLOCK >= tops.size()) break;
            Top top = tops.get(i / A_BLOCK);
            int block = i / A_BLOCK, five = i % A_BLOCK / 5, k = i % 5, id = block * 100 + five * 10;
            // (Each block of them the way whoever scratched it was facing.)
            float turn = (int) (4 * hash(52, block)) * HALF_PI + .22F * (hash(53, block) - .5F), size = .36F + .06F * hash(54, id);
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
}

package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.hole.TriesFilm;
import com.jayptucker.heroesevolved.endgame.TriesGeometry.Act;
import com.jayptucker.heroesevolved.endgame.TriesGeometry.Try;
import com.jayptucker.heroesevolved.endgame.TriesMotion;
import com.jayptucker.heroesevolved.endgame.UndoneGeometry;
import com.jayptucker.heroesevolved.network.LastCutPayload;
import net.minecraft.world.phys.Vec3;

import java.util.List;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.hash;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.smooth;
import static com.jayptucker.heroesevolved.endgame.TriesGeometry.*;
import static net.minecraft.util.Mth.*;

/**
 * Every other time they tried, as drawn ({@link TriesFilm}; {@link UndoneArt} calls this): a mark scratched in the ground for each
 * of them, in fives, spreading out from where they stand until there are as many as they say there are; the seam each of them
 * comes and goes by, smaller and quieter the less time they have; the dust they come down in; the sword that scratches one of the
 * marks before the lens; and behind it all a clock's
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
        if (u >= TALLY && u < IDEA) scratched(c, cut, place, u);
        if (u >= BREAKS && u < ALL) down(c, place, u, comfort);
        if (u >= ALL && u < UndoneGeometry.LEAVES + 2) UndoneArt.smoulders(c, place.at(), place.away(), u, smooth(ALL, ALL + 6, u));
        // It goes to the last of them as it did to the first: with the cut.
        if (u >= FIRST - 3 && u < FIRST + 9) LastCutArt.seam(c, place.at(), u - FIRST + 3, comfort);
    }

    // ------------------------------------------------------------------ there and back again

    private static void comings(Canvas c, TriesFilm.Place place, float u, float comfort) {
        for (Try t : ALL_OF_THEM) {
            float here = t.out() - t.in();
            if (u < t.in() - 3 || u > t.out() + 8 || t.mirage()) continue;
            // (Those who are only there because the lens has moved have been there all along.)
            boolean came = !CUTS.contains((int) t.in());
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
        // (While they beat at their own head for it, it goes round and round; and stops.)
        float mad = smooth(THINK + 10, HITS_AGAIN, u) * (1 - smooth(CLEARS - 2, CLEARS + 1, u)), after = smooth(CLEARS - 2, CLEARS + 1, u) * (u < ALL ? 1 : 0);
        float shown = .5F * smooth(FIRST, FIRST + 8, u) * (1 - .55F * smooth(TALLY - 2, TALLY, u)) * (1 - smooth(THINS, ALONE, u)) * (1 + 1.3F * mad) * (1 - .6F * after);
        if (shown <= .01F) return;
        float turned = 0;
        List<Try> again = again();
        turned -= turn(u - FIRST, 14);
        for (int i = 0; i < again.size() - 1; i++) turned -= turn(u - again.get(i).out(), Math.min(14, again.get(i + 1).out() - again.get(i).out()));
        // (While they talk, it keeps what time there is.)
        if (u > TALLY) turned -= .02F * (u - TALLY);
        float spins = clamp(u, THINK, CLEARS) - THINK;
        turned -= .0045F * spins * spins;
        UndoneArt.face(c, place.at().subtract(place.away().scale(2.15)).add(0, 1.9, 0), place.away(), 2.7F, turned, shown * comfort);
    }
    private static float turn(float since, float takes) { float k = clamp(since / takes, 0, 1); return TWO_PI * (1 - (1 - k) * (1 - k) * (1 - k)); }

    // ------------------------------------------------------------------ what it does to them

    /** The sword in the hands of whoever scratches one more of them (their fists are put on it: BodyMotion), and what comes up out of the ground before its point. */
    private static void scratched(Canvas c, LastCutPayload cut, TriesFilm.Place place, float u) {
        TriesFilm.Held held = TriesFilm.held(place, u);
        Vec3[] ends = TriesMarks.counted(place);
        if (held == null || ends == null) return;
        LastCutArt.steel(c, cut.blade(), held.grip(), held.along(), place.side());
        float since = u - SCORES;
        if (since < 0) return;
        Vec3 way = ends[1].subtract(ends[0]).normalize();
        for (int i = 0; i < 9; i++) {
            float at = i * (SCORED - SCORES) / 9F, age = since - at;
            if (age < 0 || age > 22) continue;
            Vec3 on = ends[0].lerp(ends[1], scored(SCORES + at));
            InheritanceArt.dust(c, on, .02F, .22F, age, 22, 3, .07F, .34F, ASH, 1700 + i);
            InheritanceArt.chips(c, on, way.scale(.5).add(0, .7, 0), age, 11, 3, .1F, .018F, CHALK, 1720 + i);
        }
    }

    /** Whoever has given out coming down in the dust of it, on a knee and then a fist; and, where a hand was, a little of the light it was made of. */
    private static void down(Canvas c, TriesFilm.Place place, float u, float comfort) {
        for (Try t : ALL_OF_THEM) if (t.act() == Act.BREAKS) {
            Vec3 at = TriesFilm.stands(place, t, u);
            if (at == null) return;
            float knee = u - BREAKS - TriesMotion.KNEE, gone = u - NOTHING_THERE;
            if (knee > 0 && knee < 26) InheritanceArt.dust(c, at, .25F, 1.3F, knee, 26, 10, .34F, .42F, ASH, 1750);
            if (gone < 0 || gone > 26 || !c.glow()) continue;
            Vec3 hand = at.add(place.away().scale(.98)).add(0, 1.2, 0);
            c.glow(hand, .5F, LastCutArt.GOLD, .5F * (1 - smooth(0, 8, gone)) * comfort);
            for (int i = 0; i < 34; i++) {
                float k = gone / (12 + 14 * hash(961, i));
                if (k >= 1) continue;
                double turn = hash(962, i) * TWO_PI, out = (.05 + .42 * hash(963, i)) * k;
                Vec3 on = hand.add(place.away().scale(.12 + .4 * hash(964, i) + Math.cos(turn) * out)).add(place.side().scale(Math.sin(turn) * out + .16 * (hash(965, i) - .5))).add(0, .25 * (hash(966, i) - .5) + .3 * k * k, 0);
                c.glow(on, .035F * (1 - k) + .012F, i % 3 == 0 ? LastCutArt.PALE : LastCutArt.GOLD, .9F * (1 - k));
            }
        }
    }

    // ------------------------------------------------------------------ one for each of them

    /** How long they take to go from the ground again, as it all runs back. */
    private static final float UNDONE = 26;

    private static void marks(Canvas c, TriesFilm.Place place, float u) {
        List<TriesMarks.Mark> all = TriesMarks.all(place);
        float undone = clamp((u - UndoneGeometry.REWIND - 4) / (UNDONE - 4), 0, 1);
        int n = Math.min(all.size(), Math.round(tried(u) * (1 - undone) * (1 - undone)));
        for (int i = 0; i < n; i++) {
            TriesMarks.Mark m = all.get(i);
            // (Only as far as the point has got with the one that is being scratched.)
            float done = i == COUNTED - 1 && n == COUNTED ? scored(u) : 1, bx = lerp(done, m.ax(), m.bx()), bz = lerp(done, m.az(), m.bz());
            float dx = m.bx() - m.ax(), dz = m.bz() - m.az(), long_ = sqrt(dx * dx + dz * dz), px = -dz / long_ * m.wide(), pz = dx / long_ * m.wide();
            // Deep and dark where the point went in, and the ground's own pale dust along one side of it.
            stroke(c, m.ax() + 1.2F * px, m.az() + 1.2F * pz, bx + 1.2F * px, bz + 1.2F * pz, m.y(), .45F * px, .45F * pz, CHALK);
            stroke(c, m.ax(), m.az(), bx, bz, m.y() + .002F, px, pz, CUT);
        }
    }
    /** From wide to nothing, flat on the ground (seen from over it). */
    private static void stroke(Canvas c, float ax, float az, float bx, float bz, float y, float px, float pz, float[] tint) {
        c.v(ax - px + TriesMarks.ox, y, az - pz + TriesMarks.oz, tint, 1); c.v(ax + px + TriesMarks.ox, y, az + pz + TriesMarks.oz, tint, 1); c.v(bx + .35F * px + TriesMarks.ox, y, bz + .35F * pz + TriesMarks.oz, tint, 1);
        c.v(ax - px + TriesMarks.ox, y, az - pz + TriesMarks.oz, tint, 1); c.v(bx + .35F * px + TriesMarks.ox, y, bz + .35F * pz + TriesMarks.oz, tint, 1); c.v(bx - .35F * px + TriesMarks.ox, y, bz - .35F * pz + TriesMarks.oz, tint, 1);
    }
}

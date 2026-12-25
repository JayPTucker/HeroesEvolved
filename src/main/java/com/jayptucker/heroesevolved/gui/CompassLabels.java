package com.jayptucker.heroesevolved.gui;

import com.jayptucker.heroesevolved.gui.CompassTree.Place;
import net.minecraft.client.gui.Font;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Where the words on a {@link CompassTree} go: every skill's name beside its node and every branch's name at its end, so
 * that nothing is written over anything else. All the names are placed together, once for a page's size, whether or not
 * the skills are open yet: a name never moves when another is learned, and a locked skill's Level is written in the place
 * its name will take.
 *
 * <p>Each name has a list of places it could go, each a little worse than the one before (the other side, two lines, a
 * nudge along the branch). They all start in their favourite and are moved until none is on another name, a node, the
 * middle or the edge. If that can't be done, {@link #clean} is false and {@code CompassTree} tries again with smaller
 * letters.</p>
 */
final class CompassLabels {
    enum Side { RIGHT, LEFT, ABOVE, BELOW }

    record Box(float x, float y, float w, float h) {
        /** How much of the two lie over each other, in square pixels. */
        float over(Box o) {
            float across = Math.min(x + w, o.x + o.w) - Math.max(x, o.x), down = Math.min(y + h, o.y + o.h) - Math.max(y, o.y);
            return across <= 0 || down <= 0 ? 0 : across * down;
        }
        boolean inside(float left, float top, float right, float bottom) { return x >= left && y >= top && x + w <= right && y + h <= bottom; }
    }
    /** A skill's name: which side of its node it is on, its lines, and the room they take. */
    record Label(Place place, Side side, List<String> lines, Box box) {}
    /** A branch's name, with a line under it for how much of it is learned. */
    record Title(int branch, String name, Box box) {}

    private record Spot(Side side, List<String> lines, Box box, float cost) {}

    /** Clear space kept between a name and whatever is next to it. */
    private static final float GAP = 2;
    /** What writing over something costs: more than any choice of place ever does. */
    private static final float HARD = 1000;

    final float scale, titleScale;
    final List<Label> labels = new ArrayList<>();
    final List<Title> titles = new ArrayList<>();
    /** Whether every word has a place of its own, and how much of the page they cover between them. */
    final boolean clean;
    final float share;

    private final CompassTree c;
    private final Font font;
    private final List<Box> solid = new ArrayList<>(), bars = new ArrayList<>(), lines;
    private final List<List<Spot>> spots = new ArrayList<>();
    private int[] at;

    CompassLabels(CompassTree c, Font font, List<Place> places, List<String> branches, List<String> longestUnder, float scale) {
        this.c = c; this.font = font; this.scale = scale;
        titleScale = Math.min(1, scale + .25F);
        for (Place p : places) { float e = c.extent(p.node()) * .92F; solid.add(new Box(p.x() - e, p.y() - e, 2 * e, 2 * e)); }
        solid.add(c.heart());
        for (Place p : places) for (Place o : places) if (p.node().id().equals(o.node().rival()) && o.index() > p.index())
            bars.add(new Box(Math.min(p.x(), o.x()) - 1, Math.min(p.y(), o.y()) - 1, Math.abs(p.x() - o.x()) + 2, Math.abs(p.y() - o.y()) + 2));
        lines = c.lines(places);
        for (int i = 0; i < places.size(); i++) spots.add(around(places.get(i), i, places));
        for (int b = 0; b < branches.size(); b++) spots.add(ends(b, branches.get(b), longestUnder.get(b), places));
        settle();
        clean = total() < HARD;
        for (int i = 0; i < places.size(); i++) { Spot s = spots.get(i).get(at[i]); labels.add(new Label(places.get(i), s.side, s.lines, s.box)); }
        for (int b = 0; b < branches.size(); b++) titles.add(new Title(b, branches.get(b), spots.get(places.size() + b).get(at[places.size() + b]).box));
        float covered = 0;
        for (Label one : labels) covered += one.box.w * one.box.h;
        for (Title one : titles) covered += one.box.w * one.box.h;
        share = covered / (c.width * c.height);
    }

    // ---- The places a name could go

    static float tall(int lines, float scale) { return (9 * lines - 1) * scale; }

    private List<Spot> around(Place p, int index, List<Place> places) {
        List<Spot> out = new ArrayList<>();
        List<String> whole = List.of(p.node().name()), split = halves(font, p.node().name());
        boolean flat = CompassTree.side(p.node().branch()), stacked = p.of() > 1;
        float middle = (p.of() - 1) / 2F, off = p.index() - middle;
        // A pair of evolutions is joined: the name of the one inside the stack goes on the side its other half isn't.
        int joined = 0;
        for (Place o : places) if (o.node().id().equals(p.node().rival())) joined = Integer.signum(o.index() - p.index());
        float reach = Math.max(c.extent(p.node()), Math.abs(off) < .1F || !stacked ? c.clear(p.node().branch()) : 0) + GAP;
        for (List<String> lines : split.size() > 1 ? List.of(whole, split) : List.of(whole)) {
            float w = 0, h = tall(lines.size(), scale);
            for (String line : lines) w = Math.max(w, font.width(line) * scale);
            boolean two = lines.size() > 1;
            if (flat) {
                // Along an east or west branch: over or under the node, the next one's on the other side.
                float pitch = c.rx * .145F, long_ = !two && split.size() > 1 ? .8F + Math.max(0, w - pitch * 1.3F) * .05F : 0;
                for (Side side : new Side[] {Side.ABOVE, Side.BELOW}) {
                    int way = side == Side.ABOVE ? -1 : 1;
                    float cost = long_ + (off != 0 ? Math.signum(off) == way ? 0 : 6 : stacked || joined != 0 ? joined == way ? 6 : 0 : (p.ring() % 2 == 0) == (way < 0) ? 0 : .6F);
                    float y = way < 0 ? p.y() - reach - h : p.y() + reach;
                    for (float nudge : new float[] {0, .2F, -.2F, .4F, -.4F}) add(out, side, lines, p.x() - w / 2 + nudge * w, y, w, h, cost + Math.abs(nudge) * 2.5F);
                    // At the rim it is pushed back in, and right against the frame only if that is what it takes.
                    for (float rim = 3; rim >= 2; rim--)
                        add(out, side, lines, Math.clamp(p.x() - w / 2, c.left + rim, Math.max(c.left + rim, c.left + c.width - rim - w)), y, w, h, cost + .3F + (3 - rim));
                    add(out, side, lines, p.x() - w / 2, y + way * 4, w, h, cost + 1.5F);
                }
                for (int way = -1; way <= 1; way += 2) add(out, way < 0 ? Side.LEFT : Side.RIGHT, lines, way < 0 ? p.x() - reach - w : p.x() + reach, p.y() - h / 2, w, h, off != 0 ? 2 + (two ? 0 : .5F) : 9);
            } else {
                // Along a north or south one: beside it, out to whichever side the node stands on.
                for (Side side : new Side[] {Side.RIGHT, Side.LEFT}) {
                    int way = side == Side.LEFT ? -1 : 1;
                    float cost = (two ? 1.2F : 0) + (off != 0 ? Math.signum(off) == way ? 0 : 6 : stacked || joined != 0 ? joined == way ? 6 : 0 : way > 0 ? 0 : .6F);
                    for (float further : new float[] {0, 4, 9, 15}) for (float drop : new float[] {0, -2.5F, 2.5F})
                        add(out, side, lines, way < 0 ? p.x() - reach - further - w : p.x() + reach + further, p.y() - h / 2 + drop, w, h, cost + further * .12F + Math.abs(drop) * .3F);
                }
                for (int way = -1; way <= 1; way += 2) for (float nudge : new float[] {0, .3F, -.3F})
                    add(out, way < 0 ? Side.ABOVE : Side.BELOW, lines, p.x() - w / 2 + nudge * w, way < 0 ? p.y() - reach - h : p.y() + reach, w, h, 4 + Math.abs(nudge));
            }
        }
        return priced(out, index);
    }

    /** A branch's name at its outer end: over an east or west branch, beside a north or south one. */
    private List<Spot> ends(int branch, String name, String under, List<Place> places) {
        List<Spot> out = new ArrayList<>();
        float w = Math.max(font.width(name) * titleScale, font.width(under) * scale), h = 9 * titleScale + 8 * scale, bearing = CompassTree.BEARING[branch];
        if (CompassTree.side(branch)) {
            // Best just past the names of whatever stands furthest from the branch, so it reads as a heading and not as one of them.
            int way = Math.cos(bearing) > 0 ? 1 : -1;
            float edge = way > 0 ? c.left + c.width - 5 - w : c.left + 5, far = 0;
            for (Place p : places) if (p.node().branch() == branch) far = Math.max(far, Math.abs(p.y() - c.cy) + c.extent(p.node()));
            far += tall(2, scale) + 10;
            for (int up = -1; up <= 1; up += 2) for (float d = 6; d < c.height; d += 3) {
                float y = up < 0 ? c.cy - d - h : c.cy + d;
                if (y < c.top + 3 || y + h > c.top + c.height - 3) break;
                for (float in = 0; in < c.rx * .5F; in += 5) add(out, Side.ABOVE, List.of(), edge - way * in, y, w, h, (up < 0 ? 0 : 4) + Math.abs(d - far) * .05F + in * .02F);
            }
        } else {
            int way = Math.sin(bearing) > 0 ? 1 : -1;
            for (int side = -1; side <= 1; side += 2) for (float d = c.clear(branch) + 5; d + w < c.rx; d += 4) for (float in = 0; in < c.ry * .4F; in += 3)
                add(out, Side.LEFT, List.of(), side < 0 ? c.cx - d - w : c.cx + d, way > 0 ? c.top + c.height - 4 - h - in : c.top + 4 + in, w, h, (side < 0 ? 0 : 3) + d * .02F + in * .06F);
        }
        return priced(out, -1);
    }

    private void add(List<Spot> out, Side side, List<String> lines, float x, float y, float w, float h, float cost) { out.add(new Spot(side, lines, new Box(x, y, w, h), cost)); }

    /** The places inside the page, with what it costs to lie on a node, the middle or a pair's bar added in. */
    private List<Spot> priced(List<Spot> all, int own) {
        List<Spot> out = new ArrayList<>();
        for (Spot s : all) {
            if (!s.box.inside(c.left + 2, c.top + 2, c.left + c.width - 2, c.top + c.height - 2)) continue;
            float cost = s.cost;
            Box wide = roomy(s.box);
            for (int i = 0; i < solid.size(); i++) if (i != own) cost += hard(wide.over(solid.get(i)));
            for (Box bar : bars) cost += Math.min(3, s.box.over(bar) * .2F);
            for (Box line : lines) if (s.box.over(line) > 0) cost += 12;
            out.add(new Spot(s.side, s.lines, s.box, cost));
        }
        // A page too small for any of them: take the first as it is, and say so.
        if (out.isEmpty()) out.add(new Spot(all.getFirst().side, all.getFirst().lines, all.getFirst().box, HARD));
        return out;
    }
    private static float hard(float over) { return over <= 0 ? 0 : HARD + over * 10; }
    private static Box roomy(Box b) { return new Box(b.x - .75F, b.y - .75F, b.w + 1.5F, b.h + 1.5F); }
    private Box beside(Box b) { return new Box(b.x - 7 * scale, b.y + 1, b.w + 14 * scale, b.h - 2); }

    // ---- Moving them until they all fit

    private float cost(int i, int k) {
        Spot s = spots.get(i).get(k);
        float cost = s.cost;
        Box wide = roomy(s.box);
        for (int j = 0; j < at.length; j++) if (j != i) {
            Box other = spots.get(j).get(at[j]).box;
            // Side by side with less than a letter between them, two names read as one.
            cost += hard(wide.over(other)) + (beside(s.box).over(other) > 0 ? 2.5F : 0);
        }
        return cost;
    }
    private float total() {
        float sum = 0;
        for (int i = 0; i < at.length; i++) sum += (cost(i, at[i]) + spots.get(i).get(at[i]).cost) / 2;
        return sum;
    }
    private void sweep(int most) {
        for (int pass = 0; pass < most; pass++) {
            boolean moved = false;
            for (int i = 0; i < at.length; i++) {
                int best = at[i];
                float least = cost(i, best) - .001F;
                for (int k = 0; k < spots.get(i).size(); k++) { float q = spots.get(i).get(k).cost >= least ? least : cost(i, k); if (q < least) { least = q; best = k; } }
                if (best != at[i]) { at[i] = best; moved = true; }
            }
            if (!moved) return;
        }
    }
    private void settle() {
        at = new int[spots.size()];
        for (int i = 0; i < at.length; i++) for (int k = 1; k < spots.get(i).size(); k++) if (spots.get(i).get(k).cost < spots.get(i).get(at[i]).cost) at[i] = k;
        sweep(30);
        // Stuck with two on each other: push one of them somewhere else and let the rest make room. The same every time.
        Random random = new Random(7);
        float least = total();
        for (int kick = 0; kick < 240 && least >= HARD; kick++) {
            int[] kept = at.clone();
            List<Integer> stuck = new ArrayList<>();
            for (int i = 0; i < at.length; i++) if (cost(i, at[i]) >= HARD) stuck.add(i);
            for (int push = 0; push < 2; push++) { int i = push == 0 ? stuck.get(random.nextInt(stuck.size())) : random.nextInt(at.length); at[i] = random.nextInt(spots.get(i).size()); }
            sweep(4);
            float now = total();
            if (now < least) least = now; else at = kept;
        }
    }

    /** A name cut between two words into the two most even halves, or left whole. */
    static List<String> halves(Font font, String name) {
        int best = -1, narrowest = font.width(name);
        for (int i = name.indexOf(' '); i > 0; i = name.indexOf(' ', i + 1)) {
            int w = Math.max(font.width(name.substring(0, i)), font.width(name.substring(i + 1)));
            if (w < narrowest) { narrowest = w; best = i; }
        }
        return best < 0 ? List.of(name) : List.of(name.substring(0, best), name.substring(best + 1));
    }
}

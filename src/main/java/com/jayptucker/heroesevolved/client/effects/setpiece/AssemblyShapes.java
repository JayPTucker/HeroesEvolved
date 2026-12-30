package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.assembly.BitKind;
import com.jayptucker.heroesevolved.assembly.MachineKind;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.rgb;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.smooth;

/**
 * Matter Assembly's five pieces, and the ten machines they make, as things: a plate with a rim, a coil, a blade, a wheel with six spokes,
 * an eye in its ring. Three colours, and each of them only ever means one thing: {@link #AMBER} is a piece, {@link #RESIN} is where two
 * have locked, and {@link #SPARK} is the moment they do (and every edge that cuts). Everything's boxes, lit by the sun, built in a
 * {@link Frame} of its own; the same code draws the thin lines you see before you let go ({@link #ghost}).
 */
final class AssemblyShapes {
    static final float[] AMBER = rgb(0xF2A63A), HONEY = rgb(0xFFD58A), RESIN = rgb(0x5A3414), SPARK = rgb(0xFFF4D6), DEEP = rgb(0xB8701C);
    static final float PI = Mth.PI, HALF = Mth.HALF_PI, TAU = Mth.TWO_PI;

    /** Somewhere to build one thing: where it is, and which way's ahead (x), up (y) and to the right (z). */
    record Frame(Vec3 p, Vec3 x, Vec3 y, Vec3 z) {
        static final Vec3 UP = new Vec3(0, 1, 0);
        /** Standing, facing {@code yaw} degrees (a body's). */
        static Frame of(Vec3 p, float yaw) { Vec3 x = Vec3.directionFromRotation(0, yaw); return new Frame(p, x, UP, x.cross(UP)); }
        /** Pointing along {@code way}, its own up as near the world's as it goes. */
        static Frame along(Vec3 p, Vec3 way) {
            Vec3 x = way.lengthSqr() < 1e-9 ? new Vec3(1, 0, 0) : way.normalize(), z = Math.abs(x.y) > .999 ? new Vec3(0, 0, 1) : x.cross(UP).normalize();
            return new Frame(p, x, z.cross(x), z);
        }
        Vec3 at(double a, double b, double c) {
            return new Vec3(p.x + x.x * a + y.x * b + z.x * c, p.y + x.y * a + y.y * b + z.y * c, p.z + x.z * a + y.z * b + z.z * c);
        }
        Frame on(double a, double b, double c) { return new Frame(at(a, b, c), x, y, z); }
        private static Vec3 mix(Vec3 a, double k, Vec3 b, double l) { return new Vec3(a.x * k + b.x * l, a.y * k + b.y * l, a.z * k + b.z * l); }
        /** Turned about its own up, so that ahead goes to its left for more than nothing. */
        Frame yaw(float g) { double c = Math.cos(g), s = Math.sin(g); return new Frame(p, mix(x, c, z, -s), y, mix(x, s, z, c)); }
        /** Tipped nose up. */
        Frame pitch(float g) { double c = Math.cos(g), s = Math.sin(g); return new Frame(p, mix(x, c, y, s), mix(x, -s, y, c), z); }
        /** Over on its side: its top goes to the right. */
        Frame roll(float g) { double c = Math.cos(g), s = Math.sin(g); return new Frame(p, x, mix(y, c, z, s), mix(y, -s, z, c)); }
        /** The same, laid down on its back. */
        Frame flat() { return pitch(-HALF); }
    }

    private final Canvas c;
    /** Thin lines this strong, or nought for the thing itself. */
    private float lines;
    /** Everything this much bigger, about this. */
    private float size = 1;
    private Vec3 about = Vec3.ZERO;
    private final double[][] corners = new double[8][3];
    AssemblyShapes(Canvas c) { this.c = c; }
    AssemblyShapes ghost(float alpha) { lines = alpha; return this; }
    AssemblyShapes sized(Vec3 about, float size) { this.about = about; this.size = size; return this; }
    Canvas canvas() { return c; }
    /** Whether anything's drawn in this pass that isn't glass or light. */
    private boolean draws() { return lines > 0 ? !c.solid() : c.solid(); }

    /** A box by its half sizes, its middle on {@code f}. */
    void box(Frame f, double hx, double hy, double hz, float[] col) {
        if (!draws()) return;
        double px = f.p.x, py = f.p.y, pz = f.p.z;
        if (size != 1) { px = about.x + (px - about.x) * size; py = about.y + (py - about.y) * size; pz = about.z + (pz - about.z) * size; hx *= size; hy *= size; hz *= size; }
        if (lines > 0) {
            // Whichever way it's longest, that's the line.
            Vec3 way = hx >= hy && hx >= hz ? f.x.scale(hx) : hy >= hz ? f.y.scale(hy) : f.z.scale(hz);
            Vec3 at = new Vec3(px, py, pz);
            if (c.soft()) c.line(at.subtract(way), at.add(way), .05F, DEEP, lines * .45F, lines * .45F);
            else c.line(at.subtract(way), at.add(way), .02F, HONEY, lines, lines);
            return;
        }
        for (int i = 0; i < 8; i++) {
            double a = (i & 1) == 0 ? -hx : hx, b = (i & 2) == 0 ? -hy : hy, d = (i & 4) == 0 ? -hz : hz;
            corners[i][0] = px + f.x.x * a + f.y.x * b + f.z.x * d;
            corners[i][1] = py + f.x.y * a + f.y.y * b + f.z.y * d;
            corners[i][2] = pz + f.x.z * a + f.y.z * b + f.z.z * d;
        }
        c.hull(corners, col, 1);
    }
    void box(Frame f, double x, double y, double z, double hx, double hy, double hz, float[] col) { if (draws()) box(f.on(x, y, z), hx, hy, hz, col); }
    private void glass(Frame f, double hx, double hy, double hz, float alpha) {
        if (lines > 0 || !c.soft()) return;
        Vec3 p = size == 1 ? f.p : about.add(f.p.subtract(about).scale(size));
        double a = hx * size, b = hy * size, d = hz * size;
        for (int i = 0; i < 8; i++) {
            Vec3 q = p.add(f.x.scale((i & 1) == 0 ? -a : a)).add(f.y.scale((i & 2) == 0 ? -b : b)).add(f.z.scale((i & 4) == 0 ? -d : d));
            corners[i][0] = q.x; corners[i][1] = q.y; corners[i][2] = q.z;
        }
        c.hull(corners, AMBER, alpha);
    }
    private void glow(Vec3 at, double radius, float[] col, float alpha) {
        if (lines > 0 || !c.glow()) return;
        c.glow(size == 1 ? at : about.add(at.subtract(about).scale(size)), (float) (radius * size), col, alpha);
    }

    // ------------------------------------------------------------------ the five

    /** A plate, standing across the way it faces, its middle on {@code f}: {@code w} and {@code h} are half sizes. */
    void plate(Frame f, double w, double h, float glass) {
        double d = .055;
        for (int s = -1; s <= 1; s += 2) { box(f, 0, 0, s * (w - .05), d, h, .055, HONEY); box(f, 0, s * (h - .05), 0, d, .055, w, HONEY); }
        box(f, d * .7, .022, w, DEEP);
        box(f, d * .7, h, .022, DEEP);
        glass(f, .03, h - .08, w - .08, glass);
        glow(f.p, Math.max(w, h) * 1.1, AMBER, .08F);
    }
    void plate(Frame f, double w, double h) { plate(f, w, h, .42F); }
    /** The same lying down: {@code w} across it, {@code l} along. */
    void floor(Frame f, double w, double l) { plate(f.flat(), w, l, .42F); }
    /** The rim round a plate of real blocks, its middle on {@code f}: half sizes along, up and across. The panes are the blocks' own. */
    void pane(Frame f, double x, double y, double z, boolean flat) {
        if (!draws()) return;
        double o = .012, w = .045;
        for (int a = -1; a <= 1; a += 2) for (int b = -1; b <= 1; b += 2) {
            box(f, a * (x + o - w * .5), b * (y + o - w * .5), 0, w, w, z + o, HONEY);
            box(f, a * (x + o - w * .5), 0, b * (z + o - w * .5), w, y + o, w, HONEY);
            box(f, 0, a * (y + o - w * .5), b * (z + o - w * .5), x + o, w, w, HONEY);
        }
        // The two bars across each face, and a dark pin where they cross.
        for (int s = -1; s <= 1; s += 2) {
            Frame g = flat ? f.on(0, s * y, 0) : f.on(s * x, 0, 0);
            if (flat) { box(g, x, .014, .022, DEEP); box(g, .022, .014, z, DEEP); box(g, .07, .026, .07, RESIN); }
            else { box(g, .014, .022, z, DEEP); box(g, .014, y, .022, DEEP); box(g, .026, .07, .07, RESIN); }
        }
    }
    /** From one place to another, {@code w} to each side of the middle. */
    void beam(Vec3 a, Vec3 b, double w, float[] col) {
        Vec3 way = b.subtract(a);
        double l = way.length();
        if (l > 1e-4) box(Frame.along(a.lerp(b, .5), way), l * .5, w, w, col);
    }
    /** One block of a plate, its middle on {@code f}: what the blocks they leave behind look like, while it's still on its way to being one. */
    void cell(Frame f) {
        double h = .5, w = .045;
        for (int a = -1; a <= 1; a += 2) for (int b = -1; b <= 1; b += 2) {
            box(f, a * (h - w), b * (h - w), 0, w, w, h, HONEY);
            box(f, a * (h - w), 0, b * (h - w), w, h, w, HONEY);
            box(f, 0, a * (h - w), b * (h - w), h, w, w, HONEY);
        }
        glass(f, .455, .455, .455, .4F);
    }
    /** A coil {@code h} high, standing on {@code f}. */
    void coil(Frame f, double h, double r, int turns) {
        if (!draws()) return;
        int m = turns * 9;
        for (int i = 0; i < m; i++) {
            float g = i / 9F * TAU;
            box(f.on(Math.cos(g) * r, .05 + (h - .1) * i / m, Math.sin(g) * r).yaw(-g), .034, .034, r * .38, i % 9 < 4 ? HONEY : AMBER);
        }
        box(f, 0, .03, 0, r * .95, .028, r * .95, AMBER);
        box(f, 0, h - .02, 0, r * .95, .028, r * .95, AMBER);
    }
    /** A blade, its root on {@code f}, pointing ahead, its edge down. */
    void blade(Frame f, double l, double w) {
        if (!draws()) return;
        box(f, l * .44, 0, 0, l * .44, w, .022, AMBER);
        box(f, l * .44, -w, 0, l * .44, .03, .03, SPARK);
        box(f.on(l * .88, 0, 0).pitch(PI / 4), w * .72, w * .72, .021, HONEY);
        box(f, .05, w * 1.15, .05, DEEP);
    }
    /** A wheel, its hub on {@code f}, rolling the way it faces, {@code spin} radians on. */
    void wheel(Frame f, double r, float spin, double w, boolean teeth) {
        glow(f.p, r * 1.2, AMBER, .08F);
        if (!draws()) return;
        Frame g = f.pitch(-spin);
        int n = 14;
        for (int i = 0; i < n; i++) {
            float a = i * TAU / n;
            box(g.on(Math.cos(a) * r, Math.sin(a) * r, 0).pitch(a), .05, r * .235, w, i % 2 == 0 ? HONEY : AMBER);
        }
        for (int i = 0; i < 3; i++) box(g.pitch(i * PI / 3), .028, r * .95, .035, DEEP);
        box(g, .09, .09, w + .03, HONEY);
        if (teeth) for (int i = 0; i < 10; i++) {
            float a = i * TAU / 10;
            box(g.on(Math.cos(a) * (r + .1), Math.sin(a) * (r + .1), 0).pitch(a + .6F), .13, .09, .02, SPARK);
        }
    }
    void wheel(Frame f, double r, float spin) { wheel(f, r, spin, .08, false); }
    /** An eye in its ring, looking ahead. {@code open}: one, or nearly nothing for a blink. */
    void eye(Frame f, double r, float open) {
        glow(f.at(r * .4, 0, 0), r * 1.5, HONEY, .3F * open);
        if (!draws()) return;
        for (int i = 0; i < 12; i++) {
            float a = i * TAU / 12;
            box(f.on(0, Math.cos(a) * r, Math.sin(a) * r).roll(a), .045, .035, r * .29, i % 2 == 0 ? HONEY : AMBER);
        }
        double k = Math.max(.15, open);
        box(f.roll((float) (PI / 4 * k)), r * .5, r * .55 * k, r * .55, SPARK);
        box(f, r * .46, 0, 0, .06, r * .27 * k, r * .27, RESIN);
    }
    /** Where two have locked. */
    void pin(Frame f, double r) {
        glow(f.p, r * 5, AMBER, .12F);
        if (!draws()) return;
        box(f, r, r, r, RESIN);
        box(f, r * .5, r * .5, r * 1.16, AMBER);
        box(f, r * 1.16, r * .5, r * .5, AMBER);
    }
    /** Two little arrows on the top of something: that way. */
    void arrows(Frame f, double wide) { for (int s = -1; s <= 1; s += 2) box(f.on(0, 0, s * wide * .5).yaw(s * .7F), .03, .012, wide * .75, SPARK); }

    // ------------------------------------------------------------------ one by itself

    /** A spring: a pad on a coil. {@code pop}: how far it's gone off; {@code wound}: one to three. */
    void spring(Frame f, float pop, int wound) {
        double h = (.34 - (wound - 1) * .09) * (1 + 1.9 * pop) + .18 * (wound - 1) * pop;
        coil(f, h, .3, 2);
        Frame top = f.on(0, h, 0);
        box(top, 0, .03, 0, .5, .04, .5, AMBER);
        for (int i = 0; i < wound; i++) arrows(top.on(.08 - i * .2 + (wound - 1) * .1, .075, 0), .3);
        glow(f.at(0, .3, 0), .8, AMBER, .1F);
    }
    /** Blades set edge up in a board: nobody walks over that twice. */
    void set(Frame f) {
        for (int i = -1; i <= 1; i++) blade(f.on(-.45, .18, i * .35).roll(PI), 1, .14);
        box(f, 0, .04, 0, .5, .03, .5, DEEP);
    }
    /** An eye on its stalk, {@code h} up. */
    void stalk(Frame f, double h, float look, float open) {
        box(f, 0, .05, 0, .24, .05, .24, AMBER);
        box(f, 0, h / 2, 0, .04, h / 2, .04, DEEP);
        eye(f.on(0, h + .18, 0).yaw(look), .27, open);
    }
    /** One hanging in the air under two little blades that go round. */
    void hanging(Frame f, float look, float spin, float open) {
        eye(f.yaw(look), .32, open);
        box(f, 0, .38, 0, .02, .08, .02, DEEP);
        for (int s = -1; s <= 1; s += 2) box(f.on(0, .44, 0).yaw(spin).on(s * .28, 0, 0), .26, .015, .06, HONEY);
    }
    /** A wheel on its stand, turning. */
    void turning(Frame f, float spin) {
        box(f, 0, .06, 0, .3, .06, .3, RESIN);
        for (int s = -1; s <= 1; s += 2) box(f, 0, .3, s * .16, .05, .3, .03, AMBER);
        wheel(f.on(0, .56, 0), .46, spin);
    }
    /** Folded flat, as they are in a hand or on the ground. */
    void folded(Frame f, double k) { box(f, .2 * k, .16 * k, .05 * k, HONEY); box(f, .03 * k, .02 * k, .07 * k, .17 * k, .13 * k, .03 * k, AMBER); }
    /** One of the five, small, as a third part of something else. */
    void small(BitKind kind, Frame f, float spin) {
        pin(f, .07);
        switch (kind) {
            case PLATE -> plate(f.on(-.1, .22, 0), .24, .22);
            case BLADE -> blade(f.on(0, .1, 0).pitch(HALF), .42, .07);
            case SPRING -> coil(f.on(0, .04, 0), .34, .12, 2);
            case WHEEL -> wheel(f.on(-.06, .24, 0), .18, spin, .04, false);
            case EYE -> eye(f.on(0, .24, 0), .15, 1);
        }
    }

    // ------------------------------------------------------------------ the ten

    /** What a machine's doing: how far it's gone off, how far it's rolled, how far round it's looking, its clock, and where its plate has got to. */
    record Doing(float k, float rolled, float look, float up, float clock, Vec3 out) {
        static final Doing NOTHING = new Doing(0, 0, 0, 0, 0, Vec3.ZERO);
    }
    void machine(MachineKind kind, Frame f, Doing d) {
        switch (kind) {
            case CHOPPER -> chopper(f, d.k);
            case KICKER -> kicker(f, d.k);
            case SNAPPER -> snapper(f, d.k);
            case CART -> cart(f, d.rolled);
            case RUNAWAY -> runaway(f, d.rolled, 1 - d.k);
            case SAW -> saw(f, d.rolled + d.clock * .25F);
            case SHUTTER -> shutter(f, d.out, d.look);
            case FLINGER -> flinger(f, d.k, d.look);
            case THROWER -> thrower(f, d.k, d.look, d.up);
            case ERRAND -> errand(f, d.rolled, d.look, d.k, d.clock);
        }
    }
    private void chopper(Frame f, float k) {
        for (int s = -1; s <= 1; s += 2) {
            box(f, 0, 1.35, s * .85, .07, 1.35, .07, HONEY);
            box(f, 0, .04, s * .85, .3, .05, .12, AMBER);
            glass(f.on(0, 1.35, s * .76), .03, 1.3, .05, .4F);
        }
        box(f, 0, 2.7, 0, .09, .07, .95, HONEY);
        double y = Mth.lerp(k, 2.25, .32);
        box(f, 0, y, 0, .035, .24, .72, AMBER);
        box(f, 0, y - .24, 0, .045, .045, .72, SPARK);
        for (int s = -1; s <= 1; s += 2) pin(f.on(0, y + .16, s * .76), .08);
    }
    private void kicker(Frame f, float k) {
        float a = k;
        coil(f.on(-.35, 0, 0), .2 + .855 * Math.sin(Math.max(0, a)), .24, 2);
        Frame g = f.on(.85, .2, 0).pitch(-a);
        floor(g.on(-.85, .05, 0), .85, .85);
        for (int s = -1; s <= 1; s += 2) pin(g.on(0, 0, s * .7), .08);
        for (int i = 0; i < 3; i++) arrows(g.on(-1.3 + i * .42, .13, 0), .24);
    }
    private void snapper(Frame f, float k) {
        coil(f, .14 + .1 * k, .2, 1);
        for (int s = -1; s <= 1; s += 2) {
            Frame g = f.on(0, .08, 0).roll(-s * Mth.lerp(k, .08F, 1.32F));
            box(g, 0, 0, s * .36, .06, .04, .36, AMBER);
            box(g, 0, 0, s * .72, .62, .05, .05, HONEY);
            for (int i = 0; i < 5; i++) box(g.on(-.5 + .25 * i + (s > 0 ? 0 : .06), .13, s * .72).pitch(PI / 4), .07, .12, .02, SPARK);
        }
        pin(f.on(.12, .08, 0), .07); pin(f.on(-.12, .08, 0), .07);
    }
    private void cart(Frame f, float w) {
        floor(f.on(0, .5, 0), .62, .95);
        plate(f.on(.95, .92, 0), .62, .42);
        for (int x = -1; x <= 1; x += 2) for (int s = -1; s <= 1; s += 2) {
            wheel(f.on(x * .6, .3, s * .72), .29, w / .29F, .05, false);
            pin(f.on(x * .6, .36, s * .6), .06);
        }
    }
    /** {@code k}: how tight it's still wound. The key on its side goes round as it runs down. */
    private void runaway(Frame f, float w, float k) {
        Frame g = f.on(0, .62, 0);
        wheel(g, .6, w / .6F, .13, false);
        for (int s = -1; s <= 1; s += 2) coil(g.on(0, 0, s * .12).roll(s * HALF), .16 + .12 * k, .24, 2);
        Frame h = g.on(0, 0, .5).pitch(w * 2.2F);
        box(h, 0, 0, -.08, .04, .04, .12, RESIN);
        for (int s = -1; s <= 1; s += 2) box(h, 0, s * .13, .04, .05, .1, .03, SPARK);
        pin(g.on(0, 0, .22), .07);
    }
    private void saw(Frame f, float w) {
        wheel(f.on(0, .5, 0), .42, w / .42F, .05, true);
        pin(f.on(0, .5, .1), .07); pin(f.on(0, .5, -.1), .07);
    }
    /** Along its rail as far as that goes, and out on its arm for the rest: a row of crosses that open as the plate's pushed. */
    private void shutter(Frame f, Vec3 out, float look) {
        box(f, 0, .05, 0, .09, .05, 1.9, AMBER);
        double z = Math.clamp(out.z, -1.15, 1.15);
        Vec3 arm = new Vec3(out.x, out.y, out.z - z);
        Frame g = f.on(arm.x, .1 + arm.y, z + arm.z);
        double far = arm.length();
        if (far > .25) {
            Frame from = Frame.along(f.at(0, .35, z), g.at(0, .92, 0).subtract(f.at(0, .35, z)));
            double reach = g.at(0, .92, 0).distanceTo(f.at(0, .35, z));
            int crosses = Math.max(2, (int) Math.ceil(reach / .55));
            double each = reach / crosses, half = Math.sqrt(Math.max(.02, .1225 - each * each * .25));
            float lean = (float) Math.atan2(half, each * .5);
            for (int i = 0; i < crosses; i++) for (int s = -1; s <= 1; s += 2) {
                box(from.on((i + .5) * each, 0, s * .035).pitch(s * lean), .35, .035, .022, s < 0 ? HONEY : AMBER);
                if (s > 0) pin(from.on((i + .5) * each, 0, 0), .05);
            }
        }
        plate(g.on(0, .92, 0), .75, .92);
        for (int s = -1; s <= 1; s += 2) pin(g.on(0, .03, s * .55), .08);
        eye(g.on(.02, 2.08, 0).yaw(look), .22, 1);
    }
    private void flinger(Frame f, float k, float look) {
        box(f, 0, .06, 0, .45, .06, .4, AMBER);
        coil(f.on(-.1, .1, 0), .62, .24, 3);
        Frame g = f.on(0, .85, 0).yaw(look).pitch(Mth.lerp(k, 2.75F, .75F));
        box(g, .95, 0, 0, 1, .06, .07, HONEY);
        box(g, -.3, 0, 0, .3, .1, .12, AMBER);
        box(g, 1.95, -.05, 0, .24, .05, .3, AMBER);
        for (int s = -1; s <= 1; s += 2) box(g, 1.95, .08, s * .28, .24, .12, .04, HONEY);
        pin(f.on(0, .85, 0), .12);
        eye(f.on(.12, 1.25, 0).yaw(look), .2, 1);
    }
    private void thrower(Frame f, float k, float look, float up) {
        for (int i = 0; i < 3; i++) {
            float g = i * TAU / 3 + .5F;
            box(f.on(Math.cos(g) * .3, .45, Math.sin(g) * .3).yaw(-g).pitch(.6F), .04, .52, .04, AMBER);
        }
        Frame g = f.on(0, 1.12, 0).yaw(look).pitch(up);
        box(g, 0, -.2, 0, .12, .08, .12, RESIN);
        eye(g, .3, 1);
        for (int s = -1; s <= 1; s += 2) { blade(g.on(-.25 + .3 * (1 - k), .02, s * .42), .75, .09); pin(g.on(0, 0, s * .35), .06); }
    }
    /** {@code k}: how pleased it is. */
    private void errand(Frame f, float w, float look, float k, float clock) {
        double j = .05 * Math.abs(Math.sin(w * 3)) + .12 * k * Math.abs(Math.sin(clock * .5F));
        wheel(f.on(0, .27, 0), .25, w / .25F, .09, false);
        for (int s = -1; s <= 1; s += 2) box(f, 0, .42 + j, s * .17, .05, .2, .03, AMBER);
        pin(f.on(0, .58 + j, 0), .08);
        eye(f.on(.02, .78 + j, 0).yaw(look).pitch(.25F * Mth.sin(clock * .13F) * (1 + k)), .24, blink(clock));
        box(f.on(-.24, .6 + j, 0).roll(.6F * Mth.sin(clock * (.3F + .5F * k))).on(0, .13, 0), .025, .16, .025, HONEY);
    }
    /** Every so often. */
    static float blink(float clock) { float t = clock % 83; return t < 4 ? Math.abs(t - 2) / 2 : 1; }

    /** A plate, a spring and a wheel against a wall: a lift, {@code up} off its foot. */
    void lift(Frame f, double up, float turn) {
        floor(f.on(0, .06, 0), .95, .95);
        coil(f.on(0, -up, 0), Math.max(.25, up), .3, Math.min(6, 2 + (int) (up / 4)));
        wheel(f.on(.92, .7, -.62), .36, turn, .07, false);
        pin(f.on(.88, .12, .62), .1); pin(f.on(.88, .12, -.62), .1);
    }
    /** A plate, a blade and an eye in a field. */
    void scarecrow(Frame f, float clock) {
        box(f, 0, .9, 0, .05, .9, .05, DEEP);
        plate(f.on(0, 1.15, 0), .3, .38);
        for (int s = -1; s <= 1; s += 2) blade(f.on(0, 1.4, s * .28).yaw(-s * HALF).pitch(-.12F + .05F * Mth.sin(clock * .07F + s)), .62, .07);
        eye(f.on(.02, 1.86, 0).yaw(.7F * Mth.sin(clock * .03F)), .24, blink(clock));
        box(f, 0, 2.16, 0, .22, .03, .22, RESIN); box(f, 0, 2.26, 0, .12, .1, .12, RESIN);
    }

    // ------------------------------------------------------------------ how they come and go

    /** How big something opening is, {@code e} ticks after it landed folded: it goes a bit past, and comes back. */
    static float opens(float e, float takes) {
        float k = Mth.clamp(e / takes, 0, 1);
        return k < .6F ? Mth.lerp(k / .6F, .3F, 1.12F) : Mth.lerp((k - .6F) / .4F, 1.12F, 1);
    }
    /** Up in two ticks, and down again shaking. */
    static float pop(float e) { return e < 0 || e > 24 ? 0 : e < 2 ? e / 2 : (1 - smooth(2, 20, e)) * (.75F + .25F * Mth.cos(e * .8F)); }
}

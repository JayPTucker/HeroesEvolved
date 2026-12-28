package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.FlareWatchClient;
import com.jayptucker.heroesevolved.client.ShieldClient;
import com.jayptucker.heroesevolved.client.TurningClient;
import com.jayptucker.heroesevolved.client.BodyTrace;
import com.jayptucker.heroesevolved.client.reborn.LastNightFilm;
import com.jayptucker.heroesevolved.guynorman.GuyAct;
import com.jayptucker.heroesevolved.guynorman.GuyEntity;
import com.jayptucker.heroesevolved.guynorman.GuyRig;
import com.jayptucker.heroesevolved.network.LastNightPayload;
import com.jayptucker.heroesevolved.network.ShieldPayload;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.outpost.OutpostStructure.Site;
import com.jayptucker.heroesevolved.reborn.LastNightGeometry;
import com.jayptucker.heroesevolved.turning.NoonGeometry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.UP;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.hash;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.rgb;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.smooth;
import static com.jayptucker.heroesevolved.client.effects.setpiece.SpaceStage.fbm;
import static com.jayptucker.heroesevolved.client.effects.setpiece.SpaceStage.noise;

/**
 * The last night at Noonday (docs/guynorman.md, "The last night"): <b>the flare is a ceiling</b>, and it is coming down. It is one sheet of fire over all
 * of the land, as low as there is time left, and there is nothing else in the sky. What the two of them put up against it is a dome in <b>two halves</b>: Aurora's
 * from the north in green, in folds like a curtain, and Sunborn's from the south in gold, in straight rays. Each rises from the rim as high as whoever makes it
 * has filled it, they meet over the balcony the two are standing on, and <b>where they meet there is a line that neither of them reaches</b>. The fire is
 * dented by it and runs off down the outside.
 * <p>
 * All of it is one {@link Sky}: from what the server says ({@link ShieldClient}), or as one of the films has it ({@link LastNightFilm#sky}).
 */
public final class LastNightArt {
    private static final float PI = Mth.PI, TAU = Mth.TWO_PI;
    private static final float[] GREEN = rgb(0x58E89A), TEAL = rgb(0x37CDBE), VIOLET = rgb(0x9A72FF), PALE = rgb(0xE4FFEE), GOLD = rgb(0xFFD277), SUN = rgb(0xFFB23E), AMBER = rgb(0xFF7A3C), CREAM = rgb(0xFFEFC4), WHITE = rgb(0xFFFBEF);
    /** Fire from its cold skin to its heart. */
    private static final float[][] FIRE = {rgb(0x1A0705), rgb(0x4E1206), rgb(0xA62A08), rgb(0xF0661A), rgb(0xFFC04E), rgb(0xFFF4D2)};

    /** How high the flare hangs over the yard with all of the night left, and at the end of it; and before the night has a clock. */
    public static final double HIGH = 178, LOW = 50, FAR = 330;

    /** How all of it is in one frame. The films set what they need of it. */
    public static final class Sky {
        public final Site site;
        /** How high the flare is over the yard, and how much of it there is, 0 to 1. */
        public double high = HIGH;
        public float fire = 1;
        /** How far out the dome stands in blocks, how strong its light is, and how newly it has grown (1 as it does). */
        public double out;
        public float strong = 1, fresh;
        /** What it was before it grew, running out to it: how far, and how much of it is left to see. */
        public double was;
        public float going;
        /** The one that is being built outside it: how far out, and how high either half of it has come. */
        public double next;
        public float aurora, sunborn;
        /** How far it has come apart along where they meet, 0 to 1; how much of its light hangs down out of that, and how far that leans to {@code to}. */
        public float torn, hangs;
        public double leans;
        public @Nullable Vec3 to;
        /** The floor of light, 0 to 1; the two rings; Lily's light in the mirror; and how much of that is drawn out of it to {@code hand}. */
        public float floor, rings = 1, light = 1, pulled;
        public @Nullable Vec3 hand;
        /** How far it has gone back: to standing round the edge of the night, and no higher. */
        public float edge;
        /** How far up out of their hands the light of the two of them has come, 0 to 1, and how strong it is ({@link #beams}). */
        public float up, strength;
        /** The mast at this place among them gives its light to {@code held}, and how much; or none does. */
        public int ribbon = -1;
        public float has;
        public @Nullable Vec3 held;

        public Sky(Site site) { this.site = site; }
        /** The foot of the mirror, on the yard's floor: the middle of all of it. */
        Vec3 middle() { return LastNightGeometry.at(site, LastNightGeometry.MIRROR.x, LastNightGeometry.YARD, LastNightGeometry.MIRROR.z); }
        /** The way from Sunborn's place to Aurora's, level. */
        Vec3 north() { return LastNightGeometry.at(site, LastNightGeometry.AURORA).subtract(LastNightGeometry.at(site, LastNightGeometry.SUNBORN)).normalize(); }
    }

    private LastNightArt() {}

    // ------------------------------------------------------------------
    // What there is
    // ------------------------------------------------------------------

    /** How tall a dome {@code out} blocks wide is. */
    public static double tall(double out) { return out * (out < 100 ? .84 : Mth.lerp(smooth(100, 900, (float) out), .7F, .42F)); }

    /** As the server has it, or null with no such night. */
    public static @Nullable Sky live(float partial) {
        ShieldPayload p = ShieldClient.now();
        ClientLevel level = Minecraft.getInstance().level;
        if (!p.on() || level == null || !level.dimension().equals(NewWorld.WORLD)) return null;
        double now = level.getGameTime() + (double) partial;
        Sky s = new Sky(LastNightGeometry.site(p.origin(), p.turn()));
        long left = FlareWatchClient.remaining();
        boolean runs = FlareWatchClient.active() && left <= LastNightGeometry.LASTS;
        s.high = runs ? Mth.lerp(Math.pow(left / (double) LastNightGeometry.LASTS, .8), LOW, HIGH) : FAR;
        s.fire = runs ? 1 : .55F;
        double k = ShieldClient.grown(now);
        int n = p.growths();
        // It stands where it was built, at once: what it was before runs out to it, and is gone in it.
        if (n > 0) { s.out = LastNightGeometry.OUT[n - 1]; s.was = Mth.lerp(k, n > 1 ? LastNightGeometry.OUT[n - 2] : 6, s.out); s.going = (float) (1 - k); }
        s.fresh = (float) Math.max(0, 1 - ShieldClient.since(now) / (LastNightGeometry.GROWS * 1.4));
        if (n < LastNightGeometry.GROWTHS) { s.next = LastNightGeometry.OUT[n]; s.aurora = ShieldClient.aurora(partial); s.sunborn = ShieldClient.sunborn(partial); }
        s.floor = p.floor() ? 1 : 0;
        // One of the three ribbons is his: down out of the sky to his arm, and back when he has let go of it.
        s.ribbon = n % 3;
        s.has = p.held() ? smooth(0, 14, (float) ShieldClient.held(now)) : 1 - smooth(0, 9, (float) ShieldClient.held(now));
        if (s.has > .001F) { hold(level, partial); s.held = lastHeld; }
        return s;
    }
    private static @Nullable Vec3 lastHeld;
    /** Where he has the end of it: his big hand while he winds it in, and the arm itself when it is in there. */
    private static void hold(ClientLevel level, float partial) {
        for (Entity e : level.entitiesForRendering()) if (e instanceof GuyEntity g && g.played == null) {
            Vec3 at = g.getPosition(partial);
            lastHeld = GuyRig.world(at, g.facing(partial), GuyRig.bones(g.pose(partial, at)), g.act() == GuyAct.WINDS ? GuyRig.Bone.HAND : GuyRig.Bone.CORE, 0, 0, 0);
            return;
        }
    }

    private static @Nullable Sky sky(float partial) {
        Sky film = LastNightFilm.sky(partial);
        return film != null || LastNightFilm.playing() ? film : live(partial);
    }
    static boolean live() { return ShieldClient.now().on() || LastNightFilm.playing(); }

    /** What the light of the mast at {@code foot} does now: drawn here (it has been taken down to him), or as it always is (false). */
    static boolean takes(Canvas c, BlockPos foot, Vec3 meets, float strength) {
        if (!live()) return false;
        Sky s = sky(c.partial());
        if (s == null || s.ribbon < 0 || s.held == null || s.has <= .001F || TurningClient.masts().indexOf(foot) != s.ribbon % Math.max(1, TurningClient.masts().size())) return false;
        KiteArt.arc(c, foot, meets.lerp(s.held, s.has), 1, strength * (1 + .4F * s.has));
        if (c.glow()) c.glow(s.held, 1.6F + .3F * Mth.sin(c.time() * .4F), GREEN, .5F * s.has);
        return true;
    }

    static void drawLive(Canvas c) {
        if (!live()) return;
        Sky s = sky(c.partial());
        if (s == null) return;
        if (NoonGeometry.tower(s.site).distanceTo(c.camera()) < 160) LastNightProps.draw(c, s.site);
        if (c.solid()) return;
        if (s.fire > .01F) fire(c, s);
        if (s.next > 0 && (s.aurora > .004F || s.sunborn > .004F)) dome(c, s, s.next, s.aurora, s.sunborn, .75F);
        if (s.out > 1) dome(c, s, s.out, 1, 1, 1);
        if (s.going > .01F && s.was > 1) dome(c, s, s.was, 1, 1, .55F * s.going);
        if (s.hangs > .01F) hangs(c, s);
        if (s.up > 0 && s.strength > .01F) beams(c, s);
        Vec3 mirror = NoonGeometry.tower(s.site);
        if (mirror.distanceTo(c.camera()) > 420) return;
        mirror(c, s, mirror);
        if (s.floor > .005F) floor(c, s);
        if (s.rings > .01F && s.next + s.out > 0) {
            NoonArt.ring(c, s.site, LastNightGeometry.at(s.site, LastNightGeometry.AURORA), s.next > 0 ? s.aurora : 1, s.rings, NoonArt.GREEN, NoonArt.VIOLET, 3, (float) LastNightGeometry.RING);
            NoonArt.ring(c, s.site, LastNightGeometry.at(s.site, LastNightGeometry.SUNBORN), s.next > 0 ? s.sunborn : 1, s.rings, NoonArt.GOLD, NoonArt.ORANGE, 9, (float) LastNightGeometry.RING);
        }
    }

    /** What is drawn of the world has an end: anything past it is brought in along its own bearing. */
    private static double far() { return Minecraft.getInstance().gameRenderer.getRenderDistance() * 2.1; }

    // ------------------------------------------------------------------
    // The flare
    // ------------------------------------------------------------------

    private static final int COLS = 100, ROWS = 26;
    private static final float[][] HEAT = new float[ROWS + 1][COLS + 1], THICK = new float[ROWS + 1][COLS + 1];
    private static final float[] A = new float[3], B = new float[3], C = new float[3], D = new float[3];

    /** Fire's colour: 0 is its skin, 1 its heart. */
    private static void fire(float heat, float[] into) {
        float x = Mth.clamp(heat, 0, .999F) * (FIRE.length - 1), k = x - (int) x;
        float[] a = FIRE[(int) x], b = FIRE[(int) x + 1];
        for (int i = 0; i < 3; i++) into[i] = Mth.lerp(k, a[i], b[i]);
    }

    private static float elevation(int i) { return i == 0 ? -.03F : PI / 2 * (float) Math.pow((i - 1) / (float) (ROWS - 1), 1.55); }

    /**
     * The sheet of it, as it is seen from here: every direction up is followed to where it meets the sheet, which hangs level over the land but
     * for where the shield is under it, and there lies on that. So it slides over itself as one walks, and gets bigger as it comes down.
     */
    private static void fire(Canvas c, Sky s) {
        Vec3 eye = c.camera(), mid = s.middle(), from = eye.subtract(mid);
        double above = Math.max(3, s.high - from.y), far = far() * 1.04, wide = Math.max(1, s.out), tall = Math.max(1, tall(s.out));
        float time = c.time();
        if (c.soft()) for (int i = 0; i <= ROWS; i++) for (int j = 0; j < COLS; j++) {
            float el = elevation(i), az = j * TAU / COLS;
            double dx = Mth.cos(az) * Mth.cos(el), dy = Mth.sin(el), dz = Mth.sin(az) * Mth.cos(el);
            double plane = dy < .012 ? 1600 : Math.min(1600, above / dy), dome = -1;
            if (s.out > 8) {
                double qx = from.x / wide, qy = from.y / tall, qz = from.z / wide, ex = dx / wide, ey = dy / tall, ez = dz / wide;
                double a = ex * ex + ey * ey + ez * ez, b = qx * ex + qy * ey + qz * ez, h = b * b - a * (qx * qx + qy * qy + qz * qz - 1);
                if (h > 0) dome = (-b + Math.sqrt(h)) / a;
            }
            double at = Math.max(plane, dome);
            float x = (float) (from.x + dx * at), z = (float) (from.z + dz * at), near = 1 - smooth(260, 1300, (float) at), w = time * .0032F;
            // It turns over on itself, slowly: it is as big as the land under it.
            float u = x * .0105F, v = z * .0105F;
            float n = fbm(u + 1.5F * noise(u * 1.3F, v * 1.3F, w + 9), v + 1.5F * noise(u * 1.3F + 17, v * 1.3F, w), w * 1.6F, 4);
            float vein = 1 - Math.min(1, Math.abs(n - .5F) * 7);
            float heat = Mth.lerp(near, .5F, .1F + .52F * smooth(.3F, .72F, n) + .5F * vein * vein * vein);
            // On the shield it is thin, and runs down off it.
            float on = dome <= 0 ? 0 : smooth(-2, 16, (float) (dome - plane));
            if (on > 0) {
                float bearing = (float) Math.atan2(z, x), r = (float) (Math.hypot(x, z) / wide);
                float m = fbm(Mth.cos(bearing) * 7 + 3, Mth.sin(bearing) * 7 - 5, r * 4.5F - time * .022F, 3), run = 1 - Math.min(1, Math.abs(m - .5F) * 6);
                heat = Mth.lerp(on, heat, .3F + .3F * smooth(.35F, .7F, m) + .45F * run * run);
                // Where it is lifted off the land it breaks.
                heat += .5F * (1 - Math.abs(on * 2 - 1));
            }
            float thick = Mth.lerp(on, .94F, .62F);
            if (s.edge > 0) {
                // Gone back, it is what the edge of the land stands in front of: tongues of it a third of the way up, that never quite come down.
                float sx = Mth.cos(az), sz = Mth.sin(az), high = .3F + .5F * fbm(sx * 3.1F + 5, sz * 3.1F, time * .0035F, 3), m = fbm(sx * 8 + 3, sz * 8 - 5, el * 5 - time * .009F, 3), run = 1 - Math.min(1, Math.abs(m - .5F) * 6);
                float left = 1 - Mth.clamp(Math.max(0, el) / high, 0, 1);
                heat = Mth.lerp(s.edge, heat, .12F + .52F * left * left + .34F * run * run * left);
                thick = Mth.lerp(s.edge, thick, .96F * smooth(0, .62F, left));
            }
            HEAT[i][j] = heat;
            THICK[i][j] = thick * smooth(-.03F, .045F, el);
        }
        for (int i = 0; i <= ROWS; i++) { HEAT[i][COLS] = HEAT[i][0]; THICK[i][COLS] = THICK[i][0]; }
        float strong = s.fire * (c.soft() ? 1 : .55F);
        for (int i = 0; i < ROWS; i++) {
            float e0 = elevation(i), e1 = elevation(i + 1);
            for (int j = 0; j < COLS; j++) {
                float a0 = j * TAU / COLS, a1 = (j + 1) * TAU / COLS;
                float h00 = HEAT[i][j], h10 = HEAT[i][j + 1], h01 = HEAT[i + 1][j], h11 = HEAT[i + 1][j + 1];
                float t00 = strong * THICK[i][j], t10 = strong * THICK[i][j + 1], t01 = strong * THICK[i + 1][j], t11 = strong * THICK[i + 1][j + 1];
                if (c.glow()) {
                    t00 *= smooth(.58F, 1.05F, h00); t10 *= smooth(.58F, 1.05F, h10); t01 *= smooth(.58F, 1.05F, h01); t11 *= smooth(.58F, 1.05F, h11);
                    if (t00 + t10 + t01 + t11 < .01F) continue;
                }
                fire(h00, A); fire(h10, B); fire(h11, C); fire(h01, D);
                Vec3 p00 = sphere(eye, far, a0, e0), p10 = sphere(eye, far, a1, e0), p11 = sphere(eye, far, a1, e1), p01 = sphere(eye, far, a0, e1);
                c.v(p00.x, p00.y, p00.z, A, t00); c.v(p10.x, p10.y, p10.z, B, t10); c.v(p11.x, p11.y, p11.z, C, t11);
                c.v(p00.x, p00.y, p00.z, A, t00); c.v(p11.x, p11.y, p11.z, C, t11); c.v(p01.x, p01.y, p01.z, D, t01);
            }
        }
    }
    private static Vec3 sphere(Vec3 eye, double far, float az, float el) { double cs = Mth.cos(el) * far; return eye.add(Mth.cos(az) * cs, Mth.sin(el) * far, Mth.sin(az) * cs); }

    // ------------------------------------------------------------------
    // The shield
    // ------------------------------------------------------------------

    private static final int ROUND = 120, HIGH_ROWS = 18;

    /** How far from the line between them (0 to 1 of the dome's own size) its light begins. */
    static final float SEAM = .011F;

    /** Both halves of it at {@code out} blocks, as high as each has come. */
    private static void dome(Canvas c, Sky s, double out, float aurora, float sunborn, float alpha) {
        Vec3 mid = s.middle(), north = s.north(), along = new Vec3(-north.z, 0, north.x);
        double tall = tall(out), far = far();
        // From inside there is nothing to look at it against but the fire, and the fire is what has to be seen through it.
        Vec3 in = c.camera().subtract(mid);
        float inside = 1 - smooth(.8F, 1.05F, (float) Math.sqrt((in.x * in.x + in.z * in.z) / (out * out) + in.y * in.y / (tall * tall)));
        float time = c.time(), body = alpha * s.strong * (c.soft() ? .58F : .34F) * (1 + .3F * s.fresh) * (1 - .42F * inside);
        float[] low = new float[3], high = new float[3];
        for (int j = 0; j < ROUND; j++) {
            // (Never a strip that has both: they don't touch.)
            float g0 = j * TAU / ROUND, g1 = (j + 1) * TAU / ROUND;
            boolean hers = Mth.cos((g0 + g1) / 2) > 0;
            float up = hers ? aurora : sunborn;
            if (up < .004F) continue;
            for (int i = 0; i < HIGH_ROWS; i++) {
                float u0 = i / (float) HIGH_ROWS * up, u1 = (i + 1) / (float) HIGH_ROWS * up;
                tint(hers, u0, low);
                tint(hers, u1, high);
                float a00 = light(s, hers, g0, u0, up, time, inside) * body, a10 = light(s, hers, g1, u0, up, time, inside) * body, a01 = light(s, hers, g0, u1, up, time, inside) * body, a11 = light(s, hers, g1, u1, up, time, inside) * body;
                if (a00 + a10 + a01 + a11 < .004F) continue;
                Vec3 p00 = skin(c, mid, north, along, out, tall, far, g0, u0, time), p10 = skin(c, mid, north, along, out, tall, far, g1, u0, time), p01 = skin(c, mid, north, along, out, tall, far, g0, u1, time), p11 = skin(c, mid, north, along, out, tall, far, g1, u1, time);
                c.v(p00.x, p00.y, p00.z, low, a00); c.v(p10.x, p10.y, p10.z, low, a10); c.v(p11.x, p11.y, p11.z, high, a11);
                c.v(p00.x, p00.y, p00.z, low, a00); c.v(p11.x, p11.y, p11.z, high, a11); c.v(p01.x, p01.y, p01.z, high, a01);
            }
        }
        // The two edges that look at each other.
        for (int side = 0; side < 2; side++) {
            float up = side == 0 ? aurora : sunborn;
            if (up < .02F) continue;
            int n = 72;
            Vec3[] p = new Vec3[n + 1];
            float[] w = new float[n + 1], a = new float[n + 1];
            for (int i = 0; i <= n; i++) {
                float q = i / (float) n * 2 - 1, u = 1 - Math.abs(q);
                // Along the line from one rim over the top to the other, as far to its own side as the gap is wide there.
                float off = gap(s, q, side == 0, time) * (side == 0 ? 1 : -1);
                double el = Math.min(u, up) * PI / 2, cs = Math.cos(el) * Math.signum(q == 0 ? 1 : q);
                Vec3 at = mid.add(along.scale(cs * out)).add(north.scale(off * out)).add(0, Math.sin(el) * tall, 0);
                p[i] = near(c, at, far);
                w[i] = (float) (p[i].distanceTo(c.camera()) * (.0032 + .003 * s.torn));
                a[i] = u > up ? 0 : alpha * s.strong * (c.soft() ? .5F : .8F) * (.6F + .4F * Mth.sin(q * 60 + time * .3F * (side == 0 ? 1 : -1)));
            }
            c.ribbon(p, w, side == 0 ? c.soft() ? GREEN : PALE : c.soft() ? SUN : CREAM, a);
        }
    }
    /** Half the width of what is open between them {@code q} of the way along (-1 to 1), on one side of it. */
    private static float gap(Sky s, float q, boolean hers, float time) {
        float ragged = .62F + .6F * noise(q * 9 + (hers ? 3 : 41), time * .012F, hers ? 1 : 7) + .3F * noise(q * 31, time * .03F, hers ? 5 : 13);
        return SEAM + s.torn * .3F * Math.max(0, 1 - q * q * 1.15F) * ragged;
    }
    private static Vec3 skin(Canvas c, Vec3 mid, Vec3 north, Vec3 along, double out, double tall, double far, float g, float u, float time) {
        double el = u * PI / 2, ruffle = Mth.cos(g) > 0 ? out * (.006 * Mth.sin(g * 21 + time * .05F) * (1 - u) + .009 * Mth.sin(g * 5 - time * .021F) * Mth.sin(u * PI)) : 0, cs = Math.cos(el) * out + ruffle;
        return near(c, mid.add(north.scale(Mth.cos(g) * cs)).add(along.scale(Mth.sin(g) * cs)).add(0, Math.sin(el) * tall, 0), far);
    }
    private static Vec3 near(Canvas c, Vec3 at, double far) {
        Vec3 way = at.subtract(c.camera());
        double off = way.length();
        return off <= far ? at : c.camera().add(way.scale(far / off));
    }
    /** How bright it is at one point: hers in folds, theirs in rays; nothing within the gap; and its rising edge the brightest. */
    private static float light(Sky s, boolean hers, float g, float u, float up, float time, float inside) {
        float cs = Mth.cos(u * PI / 2), side = Math.abs(Mth.cos(g)) * cs, q = Mth.sin(g) * Mth.sqrt(Math.max(0, 1 - u * u * .25F)) * (1 - .5F * u);
        float open = gap(s, Mth.clamp(q, -1, 1), hers, time), in = smooth(open, open + .035F + .05F * s.torn, side);
        if (in <= 0) return 0;
        float drawn;
        if (hers) {
            float bright = .5F + .5F * Mth.sin(g * 21 + time * .05F + Mth.sin(u * 3 + time * .03F) * 1.4F), broad = .5F + .5F * Mth.sin(g * 4 - time * .017F + u * 2);
            drawn = (.24F + .76F * bright * bright) * (.5F + .5F * broad);
        } else {
            float ray = .5F + .5F * Mth.sin(g * 34 + 2 * Mth.sin(g * 7)), pulse = .5F + .5F * Mth.sin(u * 13 - time * .16F + g * 3);
            drawn = Mth.lerp(inside, .3F + .42F * ray * ray + .28F * pulse, .06F + .62F * ray * ray * ray + .16F * pulse);
        }
        float edge = up < .995F ? smooth(up * .86F, up, u) * .9F : 0;
        // (Overhead it is thin enough to see what is on it.)
        // (And from inside, thin where the land ends: a whole horizon of it is a wall.)
        return in * (drawn * Mth.lerp(smooth(.3F, 1, u), 1, .42F) + edge + .5F * s.fresh * (1 - u)) * (1 - .55F * inside * (1 - smooth(0, .22F, u)));
    }
    private static void tint(boolean hers, float u, float[] into) {
        float[] a = hers ? u < .4F ? GREEN : u < .75F ? TEAL : VIOLET : u < .4F ? SUN : u < .75F ? GOLD : CREAM, b = hers ? u < .4F ? TEAL : VIOLET : u < .4F ? GOLD : CREAM;
        float k = u < .4F ? u / .4F : u < .75F ? (u - .4F) / .35F : 0;
        for (int i = 0; i < 3; i++) into[i] = Mth.lerp(k, a[i], b[i]);
    }

    /** What comes loose of it hangs down out of the gap in threads, green and gold, first over the two of them; and then it leans. */
    private static void hangs(Canvas c, Sky s) {
        Vec3 mid = s.middle(), north = s.north(), along = new Vec3(-north.z, 0, north.x);
        Vec3 under = LastNightGeometry.at(s.site, 11, LastNightGeometry.UP + 7, 54.5), to = s.to == null ? under : s.to;
        float time = c.time();
        double top = Math.min(tall(Math.max(s.out, 40)), far() * .7);
        for (int k = 0; k < 26; k++) {
            boolean hers = k % 2 == 0;
            float q = hash(k, 21) * 1.5F - .75F, late = hash(k, 22) * .5F, down = smooth(late, late + .5F, s.hangs), lean = (float) s.leans * (.8F + .2F * hash(k, 23));
            if (down <= .01F) continue;
            Vec3 from = mid.add(along.scale(q * Math.min(s.out, 260) * .5)).add(north.scale((hers ? 1 : -1) * Math.min(s.out, 260) * .06)).add(0, top, 0);
            // They all come to one place: over the two of them, and then over her.
            Vec3 end = under.lerp(to, lean).add((hash(k, 24) - .5) * 5 * (1 - lean * .8), hash(k, 25) * 9 * (1 - lean * .7), (hash(k, 26) - .5) * 5 * (1 - lean * .8));
            Vec3 bend = new Vec3(Mth.lerp(.3, from.x, end.x), Mth.lerp(.62, from.y, end.y), Mth.lerp(.3, from.z, end.z));
            int n = 26;
            Vec3[] p = new Vec3[n + 1];
            float[] w = new float[n + 1], a = new float[n + 1];
            for (int i = 0; i <= n; i++) {
                float u = i / (float) n * down;
                double x = 1 - u, sway = Mth.sin(u * 9 - time * .09F + k) * 1.8 * u * (1 - .7 * lean);
                p[i] = from.scale(x * x).add(bend.scale(2 * x * u)).add(end.scale(u * u)).add(along.scale(sway)).add(north.scale(Mth.sin(u * 7 + time * .07F + k * 2) * 1.2 * u * (1 - lean)));
                w[i] = Mth.lerp(u, 2.4F, .16F) * (c.soft() ? 1 : .45F);
                a[i] = Math.min(1, u * 5) * Math.min(1, (n - i) / 2F + .15F) * (.6F + .4F * Mth.sin(u * 20 - time * .5F + k)) * (c.soft() ? .8F : .7F);
            }
            c.ribbon(p, w, hers ? c.soft() ? TEAL : GREEN : c.soft() ? SUN : GOLD, a);
        }
    }

    // ------------------------------------------------------------------
    // The light of the two of them
    // ------------------------------------------------------------------

    /**
     * Straight up out of their hands and through the fire, hers green and theirs gold, each a little toward the other's: where they meet is too high to be seen from
     * here ({@link LastNightSpace}). Both palms give their own, and those are one over their head.
     */
    private static void beams(Canvas c, Sky s) {
        float time = c.time(), k = s.strength * (.94F + .06F * Mth.sin(time * .9F));
        double far = far(), rise = 420 * Math.pow(s.up, 1.6);
        Vec3 hers = hands(c, s, true, 0).lerp(hands(c, s, true, 1), .5), theirs = hands(c, s, false, 0).lerp(hands(c, s, false, 1), .5), mid = hers.lerp(theirs, .5);
        for (int who = 0; who < 2; who++) {
            boolean green = who == 0;
            float[] tint = green ? GREEN : SUN, pale = green ? PALE : CREAM;
            Vec3 left = hands(c, s, green, 0), right = hands(c, s, green, 1), join = left.lerp(right, .5).add(0, 1.5, 0), way = mid.add(0, 900, 0).subtract(join).normalize();
            int n = 30;
            for (Vec3 palm : new Vec3[] {left, right}) {
                Vec3[] p = new Vec3[9];
                float[] w = new float[9], a = new float[9];
                for (int i = 0; i < 9; i++) {
                    float u = i / 8F;
                    p[i] = palm.lerp(palm.add(0, 1.1, 0), u).lerp(join.add(way.scale(1.4)), u * u);
                    w[i] = .1F + .06F * u; a[i] = k;
                }
                Radiance.plasma(c, p, w, a, tint, .3F, .8F, who * 3 + (palm == left ? 0 : 1.3F));
                Radiance.glow(c, palm, .34F, pale, k, .7F, .4F, who);
            }
            Vec3[] p = new Vec3[n + 1], wound = new Vec3[n + 1];
            float[] haze = new float[n + 1], body = new float[n + 1], heart = new float[n + 1], thread = new float[n + 1], a = new float[n + 1];
            Vec3 side = way.cross(new Vec3(1, 0, 0)).normalize(), over = way.cross(side);
            for (int i = 0; i <= n; i++) {
                float u = i / (float) n;
                double up = rise * u * u;
                Vec3 at = join.add(way.scale(up));
                // (However high it is, it can be seen.)
                float wide = (float) Math.max(1, at.distanceTo(c.camera()) * .055);
                p[i] = near(c, at, far);
                wound[i] = near(c, at.add(side.scale(Math.cos(up * .5 - time * .35) * .3 * wide)).add(over.scale(Math.sin(up * .5 - time * .35) * .3 * wide)), far);
                haze[i] = .8F * wide; body[i] = .26F * wide; heart[i] = .1F * wide; thread[i] = .1F * wide;
                a[i] = k * Math.min(1, u * 6 + .35F) * (s.up < 1 ? Math.min(1, (n - i) / 2F) : 1);
            }
            Radiance.column(c, p, haze, scaled(a, .5F), tint, 1, who * 1.7F);
            Radiance.plasma(c, p, body, a, tint, .3F, .75F, 2 + who * 2.3F);
            Radiance.plasma(c, wound, thread, scaled(a, .8F), pale, .3F, .6F, 5 + who * 1.1F);
            Radiance.column(c, p, heart, a, pale, .5F, who * 2.9F);
            if (s.up < 1) Radiance.glow(c, p[n], (float) p[n].distanceTo(c.camera()) * .09F, pale, k, .6F, .4F, who);
            // The fire over them has a hole in it.
            float open = s.strength * smooth(.55F, 1, s.up);
            if (open <= .01F || s.fire < .1F) continue;
            Vec3 hole = c.camera().add(join.add(way.scale(420)).subtract(c.camera()).normalize().scale(far)), aim = hole.subtract(c.camera()).normalize();
            float r = (float) far * .1F * open;
            Radiance.halo(c, hole, aim, r, r * .7F, tint, .9F * open, 0, .5F, who * 2.1F);
            Radiance.glow(c, hole, r * 1.3F, pale, .75F * open, .3F, .5F, 7 + who);
        }
    }
    private static float[] scaled(float[] a, float by) { float[] out = new float[a.length]; for (int i = 0; i < a.length; i++) out[i] = a[i] * by; return out; }
    /** One of the hands of either of the two, as it is drawn; or where it would be. */
    private static Vec3 hands(Canvas c, Sky s, boolean aurora, int side) {
        var body = LastNightFilm.player(aurora ? LastNightPayload.AURORA : LastNightPayload.SUNBORN);
        BodyTrace.Limbs l = body == null ? null : BodyTrace.of(body);
        if (l != null) return l.hand[side];
        Vec3 feet = body == null ? LastNightGeometry.at(s.site, aurora ? LastNightGeometry.HERS : LastNightGeometry.THEIRS) : body.getPosition(c.partial());
        return feet.add(0, 2, 0).add(s.north().scale(side == 0 ? .3 : -.3));
    }

    // ------------------------------------------------------------------
    // The mirror, and the floor
    // ------------------------------------------------------------------

    /** Lily's light in the big mirror, up from it to the top of the dome, and as much of it as he has pulled out. */
    private static void mirror(Canvas c, Sky s, Vec3 at) {
        float beat = .92F + .08F * Mth.sin(c.time() * .13F), in = s.light * beat;
        if (s.light > .01F) {
            if (c.glow()) { c.glow(at, 5.5F, GREEN, .5F * in); c.glow(at, 2.6F, PALE, .7F * in); }
            else c.glow(at, 2.2F, WHITE, .85F * in);
        }
        if (s.out > 1 && s.strong > .01F) {
            Vec3 crown = s.middle().add(0, Math.min(tall(s.out) - 1, 150), 0);
            NoonArt.rope(c, at, crown, 20, 1, 2.2F, 71, s.strong * (c.soft() ? .6F : .45F), c.time() * .05F);
            NoonArt.shaft(c, at, crown, .5F, 1.6F, s.strong * (c.soft() ? .4F : .35F), 0);
        }
        if (s.pulled <= .01F || s.hand == null) return;
        // Out of the glass and round his hand: it comes, and it doesn't come off.
        int n = 18;
        for (int k = 0; k < 7; k++) {
            Vec3[] p = new Vec3[n + 1];
            float[] w = new float[n + 1], a = new float[n + 1];
            float turn = k * TAU / 7;
            Vec3 d = s.hand.subtract(at), side = d.cross(UP).normalize(), over = side.cross(d).normalize();
            for (int i = 0; i <= n; i++) {
                float u = i / (float) n, r = 2.4F * (1 - u) + .35F, g = turn + u * 5 + c.time() * .06F;
                p[i] = at.add(d.scale(u * s.pulled)).add(side.scale(Mth.cos(g) * r)).add(over.scale(Mth.sin(g) * r)).add(0, -1.3 * Mth.sin(u * PI) * (1 - s.pulled * .5), 0);
                w[i] = Mth.lerp(u, .5F, .12F);
                a[i] = s.pulled * (.55F + .45F * Mth.sin(u * 14 - c.time() * .4F + k)) * (c.soft() ? .8F : .7F);
            }
            c.ribbon(p, w, k % 3 == 0 ? VIOLET : k % 3 == 1 ? GREEN : c.soft() ? TEAL : PALE, a);
        }
        if (c.glow()) c.glow(at.lerp(s.hand, s.pulled), 2.4F, PALE, .75F * s.pulled);
    }

    /** What it lies out from the balcony as: enough to stand on. Hers on her side, theirs on theirs, and a line across it. */
    private static void floor(Canvas c, Sky s) {
        Vec3 on = LastNightGeometry.at(s.site, LastNightGeometry.LIGHT).add(0, .05, 0), north = s.north(), along = new Vec3(-north.z, 0, north.x);
        double wide = LastNightGeometry.WIDE * Math.min(1, s.floor);
        int cols = 72, rows = 9;
        float time = c.time(), body = c.soft() ? .62F : .3F;
        float[] tint = new float[3], next = new float[3];
        for (int j = 0; j < cols; j++) {
            float g0 = j * TAU / cols, g1 = (j + 1) * TAU / cols;
            for (int i = 0; i < rows; i++) {
                float r0 = i / (float) rows, r1 = (i + 1) / (float) rows;
                floorTint(Mth.cos((g0 + g1) / 2) * r0, tint);
                floorTint(Mth.cos((g0 + g1) / 2) * r1, next);
                Vec3 p00 = on.add(north.scale(Mth.cos(g0) * r0 * wide)).add(along.scale(Mth.sin(g0) * r0 * wide)), p10 = on.add(north.scale(Mth.cos(g1) * r0 * wide)).add(along.scale(Mth.sin(g1) * r0 * wide));
                Vec3 p01 = on.add(north.scale(Mth.cos(g0) * r1 * wide)).add(along.scale(Mth.sin(g0) * r1 * wide)), p11 = on.add(north.scale(Mth.cos(g1) * r1 * wide)).add(along.scale(Mth.sin(g1) * r1 * wide));
                float a00 = floorLight(g0, r0, time) * body, a10 = floorLight(g1, r0, time) * body, a01 = floorLight(g0, r1, time) * body, a11 = floorLight(g1, r1, time) * body;
                c.v(p00.x, p00.y, p00.z, tint, a00); c.v(p10.x, p10.y, p10.z, tint, a10); c.v(p11.x, p11.y, p11.z, next, a11);
                c.v(p00.x, p00.y, p00.z, tint, a00); c.v(p11.x, p11.y, p11.z, next, a11); c.v(p01.x, p01.y, p01.z, next, a01);
            }
        }
        // Its rim, each half in its own light, and rings going out over it.
        float lead = 1 - smooth(.9F, 1, s.floor);
        for (int side = 0; side < 2; side++) {
            int n = 40;
            Vec3[] rim = new Vec3[n + 1];
            for (int i = 0; i <= n; i++) { float g = (side == 0 ? -PI / 2 : PI / 2) + i * PI / n; rim[i] = on.add(north.scale(Mth.cos(g) * wide)).add(along.scale(Mth.sin(g) * wide)); }
            c.ribbon(rim, .14F + .3F * lead, side == 0 ? c.soft() ? GREEN : PALE : c.soft() ? SUN : CREAM, .9F, .9F);
        }
        for (int k = 0; k < 3; k++) {
            float q = (time * .012F + k / 3F) % 1;
            c.ring(on.add(0, .02, 0), (float) (wide * q), .07F, k % 2 == 0 ? PALE : CREAM, (c.soft() ? .35F : .4F) * Mth.sin(q * PI));
        }
    }
    private static void floorTint(float side, float[] into) {
        float k = smooth(-.12F, .12F, side);
        for (int i = 0; i < 3; i++) into[i] = Mth.lerp(k, SUN[i], GREEN[i]);
    }
    private static float floorLight(float g, float r, float time) {
        float swirl = .5F + .5F * Mth.sin(g * 6 + r * 7 - time * .05F + 2 * Mth.sin(g * 2 + time * .02F)), line = smooth(0, .05F, Math.abs(Mth.cos(g) * r));
        return (.55F + .45F * swirl) * (.55F + .45F * r) * (.35F + .65F * line);
    }
}

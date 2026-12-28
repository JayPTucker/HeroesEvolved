package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.FlareClient;
import com.jayptucker.heroesevolved.client.TurningClient;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.outpost.OutpostStructure;
import com.jayptucker.heroesevolved.turning.DirectorEntity;
import com.jayptucker.heroesevolved.turning.MastSocket;
import com.jayptucker.heroesevolved.turning.NoonFight;
import com.jayptucker.heroesevolved.turning.NoonGeometry;
import com.jayptucker.heroesevolved.turning.NoonMirror;
import com.jayptucker.heroesevolved.turning.NoonMoves;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.UP;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.fade;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.hash;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.mix;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.rgb;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.smooth;

/**
 * The Director's fight and the push (docs/the-director.md): <b>noon</b>. His light is white with a gold edge and falls
 * straight; every mark is the Bureau's own sign, an orange ring closing on the ground with the meridian drawn across it.
 * Against it, the players' light is aurora: green into violet, in curtains, never straight. It is always fought by day on
 * pale stone, where added light washes out, so the shapes are painted (the SOFT pass) and only their hot cores glow.
 */
final class NoonArt {
    private static final float PI = Mth.PI, TAU = Mth.TWO_PI;
    static final float[] WHITE = rgb(0xFFFBEF), GOLD = rgb(0xFFD277), ORANGE = rgb(0xF07E1C), EMBER = rgb(0xC8480C), INK = rgb(0x24170C),
            SLATE = rgb(0x3B4654), SLATE_LIGHT = rgb(0x5C6978), BRASS = rgb(0xB88A3C), SILVER = rgb(0xDCE8EE), SKY = rgb(0x9CC4DE),
            GREEN = rgb(0x58E89A), TEAL = rgb(0x37CDBE), VIOLET = rgb(0x9A72FF), ROSE = rgb(0xE07CD8);

    private NoonArt() {}

    // ------------------------------------------------------------------
    // Who is here
    // ------------------------------------------------------------------

    private static ClientLevel foundIn;
    private static long foundAt = -1000;
    private static DirectorEntity director;
    private static List<NoonMirror> mirrors = List.of();

    /** Him and his mirrors, found once a tick. */
    private static void find() {
        ClientLevel level = Minecraft.getInstance().level;
        long tick = level == null ? 0 : level.getGameTime();
        if (level == foundIn && tick == foundAt) return;
        foundIn = level; foundAt = tick; director = null; mirrors = List.of();
        if (level == null || TurningClient.stage() == null) return;
        List<NoonMirror> found = new ArrayList<>();
        for (Entity e : level.entitiesForRendering()) { if (e instanceof DirectorEntity d) director = d; else if (e instanceof NoonMirror m) found.add(m); }
        mirrors = found;
    }

    static boolean live() {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || !level.dimension().equals(com.jayptucker.heroesevolved.newworld.NewWorld.WORLD)) return false;
        return !TurningClient.masts().isEmpty() || !MastSocket.Entity.loaded().isEmpty() || TurningClient.dome(0) > 0 || TurningClient.open();
    }

    static void drawLive(Canvas c) {
        if (!live()) return;
        find();
        for (BlockPos mast : TurningClient.masts()) mast(c, mast);
        for (MastSocket.Entity socket : MastSocket.Entity.loaded()) climb(c, socket);
        OutpostStructure.Site site = TurningClient.site();
        float up = TurningClient.dome(c.partial());
        boolean open = TurningClient.open();
        if (site == null || up <= 0 && !open) return;
        Vec3 centre = NoonGeometry.centre(site);
        if (centre.distanceTo(c.camera()) > 260) return;
        NoonFight.Stage stage = TurningClient.stage();
        // (With no dome there is no flare on them either: the mirrors have their light from the big one on the tower.)
        if (open) tower(c, NoonGeometry.tower(site)); else { feeders(c, site, up); dome(c, centre, up, stage); }
        for (NoonMirror m : mirrors) mirror(c, m, open ? NoonGeometry.tower(site) : null);
        if (stage == NoonFight.Stage.PUSH || stage == NoonFight.Stage.FINISH) rings(c, site, stage);
    }

    /** Where the sun stands from here. */
    private static Vec3 sun(Canvas c) {
        float a = c.level.getTimeOfDay(c.partial()) * TAU;
        return new Vec3(-Mth.sin(a), Math.max(.12F, Mth.cos(a)), 0).normalize();
    }

    // ------------------------------------------------------------------
    // The masts' lights
    // ------------------------------------------------------------------

    /**
     * A turned mast: one long ribbon of aurora standing over it, seen from anywhere it could be. Past what is drawn of the
     * world it is brought in along its bearing and drawn as wide as it would have looked. Faint once the flare is gone.
     */
    private static void mast(Canvas c, BlockPos foot) {
        if (c.solid() || KiteArt.has(c, foot)) return;
        Vec3 meets = TurningClient.meet();
        if (meets != null && LastNightArt.takes(c, foot, meets, (1 - .45F * c.daylight) * (c.soft() ? .55F : .5F))) return;
        if (meets != null && TurningClient.stage() == null) { KiteArt.arc(c, foot, meets, 1, (FlareClient.scarred() ? 1 : .3F) * (1 - .45F * c.daylight) * (c.soft() ? .55F : .5F)); return; }
        Vec3 at = Vec3.atBottomCenterOf(foot).add(0, 33, 0), from = at.subtract(c.camera());
        double far = Math.hypot(from.x, from.z), most = Minecraft.getInstance().gameRenderer.getRenderDistance() * 2.2;
        float near = 1;
        if (far > most) { near = (float) (most / far); at = c.camera().add(from.x * near, from.y * near, from.z * near); }
        double seen = Math.min(far, most);
        float strength = (FlareClient.scarred() ? 1 : .3F) * (1 - .45F * c.daylight) * (c.soft() ? .55F : .5F);
        strand(c, at, 150 * Math.max(near, .4F), (float) Math.max(1.1, seen * .009), foot.hashCode(), strength);
        if (c.glow() && far < 200) c.glow(at, 3, GREEN, .5F * strength);
    }

    /** The riser's height over its socket, and how often the light goes round it on the way up. */
    private static final float RISER = 27, ROUNDS = 6;

    /** How far from the middle the light winds at {@code high} over the socket: out of it, round the legs, over the deck's rim, and in with the mast. */
    private static float winds(float high) {
        float r = Mth.lerp(smooth(0, 3.4F, high), .7F, 3.75F);
        r = Mth.lerp(smooth(9.5F, 11.5F, high), r, 4.6F);
        r = Mth.lerp(smooth(13.5F, 17, high), r, 2.35F);
        return Mth.lerp(smooth(24, 27, high), r, 1);
    }

    /**
     * What a mast has in it, wound round it from its socket up: two amber threads as high as its Forge Energy has come, running upwards, and
     * then the players' own light, green and thicker, taking their place from the foot. With all its electricity in and nobody's
     * power, the lamp on top beats: it is waiting. Turned, a little of the green stays.
     */
    private static void climb(Canvas c, MastSocket.Entity socket) {
        if (c.solid() || socket.getLevel() != c.level) return;
        float power = socket.turned() ? 0 : socket.drawnPower(c.partial()), coil = socket.drawnCoil(c.partial());
        if (power < .003F && coil < .003F) return;
        Vec3 foot = Vec3.atBottomCenterOf(socket.getBlockPos()).add(0, 1, 0);
        double far = foot.distanceTo(c.camera());
        if (far > 170) return;
        float seen = (float) Math.max(1, far * .035), strength = c.soft() ? .8F : .55F;
        for (int k = 0; k < 2; k++) thread(c, foot, coil, power, k * PI, .13F * seen, GOLD, ORANGE, strength * .85F, 5);
        for (int k = 0; k < 3; k++) thread(c, foot, 0, coil, k * TAU / 3 + .4F, .17F * seen, k == 0 ? GREEN : k == 1 ? TEAL : VIOLET, GREEN, strength * (socket.turned() ? .4F : 1), 3);
        if (power > coil && power < .995F) lead(c, foot, power, GOLD, ORANGE);
        if (coil > .003F && !socket.turned()) lead(c, foot, coil, WHITE, GREEN);
        if (power >= .995F && coil < .003F && c.glow()) {
            float beat = .5F + .5F * Mth.sin(c.time() * .16F);
            c.glow(foot.add(0, 32.5, 0), 1.4F + .8F * beat, GOLD, .35F + .4F * beat);
        }
    }

    /** One thread wound round the riser between two shares of its height, brighter where the current in it is passing. */
    private static void thread(Canvas c, Vec3 foot, float from, float to, float phase, float wide, float[] core, float[] body, float alpha, float pace) {
        float high = (to - from) * RISER;
        if (high < .05F) return;
        int n = Math.max(6, Mth.ceil(high * 6));
        Vec3[] p = new Vec3[n + 1];
        float[] w = new float[n + 1], a = new float[n + 1];
        for (int i = 0; i <= n; i++) {
            float u = Mth.lerp(i / (float) n, from, to), turn = u * ROUNDS * TAU + phase;
            float out = winds(u * RISER);
            p[i] = foot.add(Mth.cos(turn) * out, u * RISER - .5, Mth.sin(turn) * out);
            float pass = .5F + .5F * Mth.sin(u * 46 - c.time() * .06F * pace + phase);
            w[i] = wide * (.7F + .6F * pass);
            a[i] = alpha * (.35F + .65F * pass) * Math.min(1, (n - i) / 3F + .25F) * (.15F + .85F * smooth(0, 2.2F, u * RISER));     // (thin at the socket, so its gauge can be read)
        }
        c.ribbon(p, w, c.soft() ? body : core, a);
    }

    /** The head of what is climbing: a ring round the mast, and its light. */
    private static void lead(Canvas c, Vec3 foot, float share, float[] core, float[] body) {
        Vec3 at = foot.add(0, share * RISER - .5, 0);
        float beat = .5F + .5F * Mth.sin(c.time() * .5F);
        c.ring(at, winds(share * RISER) + .1F * beat, .2F, c.soft() ? body : core, c.soft() ? .8F : .6F);
        if (c.glow()) c.glow(at, 1.5F + .4F * beat, body, .4F);
    }

    /** One hanging strip of aurora, {@code high} tall and {@code wide} across, turned to the camera and always moving. */
    private static void strand(Canvas c, Vec3 foot, float high, float wide, int seed, float alpha) {
        int n = 22;
        float time = c.time() * .02F, phase = hash(seed, 1) * 40;
        Vec3 to = foot.subtract(c.camera());
        Vec3 side = new Vec3(-to.z, 0, to.x).normalize();
        float[][] tints = {GREEN, TEAL, VIOLET};
        for (int k = 0; k < 3; k++) {
            Vec3[] p = new Vec3[n + 1];
            float[] w = new float[n + 1], a = new float[n + 1];
            for (int i = 0; i <= n; i++) {
                float u = i / (float) n;
                float sway = (Mth.sin(u * 5 + time * 1.7F + phase + k * 1.3F) + .5F * Mth.sin(u * 11 - time * 2.3F + phase)) * wide * (.25F + 1.6F * u);
                p[i] = foot.add(side.scale(sway)).add(0, u * high, 0);
                w[i] = wide * (k == 2 ? 1.5F : 1 - .3F * k) * (.35F + u * .9F);
                a[i] = alpha * (k == 2 ? smooth(.2F, .6F, u) * .7F : 1 - .8F * u) * (1 - smooth(.62F, 1, u)) * (.75F + .25F * Mth.sin(u * 17 + time * 5 + phase));
            }
            c.ribbon(p, w, tints[k], a);
        }
    }

    // ------------------------------------------------------------------
    // The dome
    // ------------------------------------------------------------------

    /** The masts' lights coming in to the mirror on the tower, and down from it onto the dome. */
    private static void feeders(Canvas c, OutpostStructure.Site site, float up) {
        if (c.solid()) return;
        Vec3 tower = NoonGeometry.tower(site), crown = NoonGeometry.centre(site).add(0, NoonGeometry.DOME_HIGH, 0);
        float a = up * (c.soft() ? .6F : .4F), time = c.time() * .05F;
        for (BlockPos mast : TurningClient.masts()) {
            Vec3 way = Vec3.atCenterOf(mast).subtract(tower).multiply(1, 0, 1).normalize();
            rope(c, tower.add(way.scale(190)).add(0, 95, 0), tower, 26, 2.6F, .7F, mast.hashCode(), a * smooth(0, .5F, up), time);
        }
        rope(c, tower, crown, 14, .8F, 1.6F, 71, a * smooth(.3F, .8F, up), time);
        if (c.glow()) c.glow(tower, 5, GREEN, .5F * up);
        if (c.soft()) c.glow(tower, 2.2F, WHITE, .8F * up);
    }

    /** Aurora drawn out thin: three strands twisting round each other from {@code a} to {@code b}. */
    static void rope(Canvas c, Vec3 a, Vec3 b, int n, float wideA, float wideB, int seed, float alpha, float time) {
        Vec3 d = b.subtract(a), side = d.cross(UP).normalize(), over = side.cross(d).normalize();
        float[][] tints = {GREEN, TEAL, VIOLET};
        for (int k = 0; k < 3; k++) {
            Vec3[] p = new Vec3[n + 1];
            float[] w = new float[n + 1], al = new float[n + 1];
            for (int i = 0; i <= n; i++) {
                float u = i / (float) n, wide = Mth.lerp(u, wideA, wideB), turn = u * 9 - time * 3 + k * TAU / 3 + hash(seed, k) * 2;
                float off = wide * .8F * Mth.sin(u * PI);
                p[i] = a.add(d.scale(u)).add(side.scale(Mth.cos(turn) * off)).add(over.scale(Mth.sin(turn) * off));
                w[i] = wide * .55F;
                al[i] = alpha * Math.min(1, u * 5) * (.7F + .3F * Mth.sin(u * 22 - time * 14 + k));
            }
            c.ribbon(p, w, tints[k], al);
        }
    }

    /**
     * The dome: curtains of aurora standing in a ring and leaning in to meet over the yard, thin enough overhead to fight
     * under; and outside it the flare, which runs down it from the sun's side like rain down glass and burns in a wall
     * round its foot.
     */
    private static void dome(Canvas c, Vec3 at, float up, NoonFight.Stage stage) {
        if (c.solid()) return;
        float r = (float) NoonGeometry.DOME, h = (float) NoonGeometry.DOME_HIGH, time = c.time(), rise = smooth(0, 1, up);
        boolean finish = stage == NoonFight.Stage.FINISH;
        float press = stage == null ? 0 : stage == NoonFight.Stage.RISING ? smooth(.75F, 1, up) : finish ? 1 - smooth(20, 90, TurningClient.age(c.partial())) : 1;
        int cols = 84, rows = 12;
        float body = up * (c.soft() ? .5F : .26F);
        float[] tint = new float[3];
        for (int j = 0; j < cols; j++) {
            float g0 = j * TAU / cols, g1 = (j + 1) * TAU / cols;
            for (int i = 0; i < rows; i++) {
                float u0 = i / (float) rows * rise, u1 = (i + 1) / (float) rows * rise;
                curtain(tint, u0);
                float a00 = fold(g0, u0, time) * body, a10 = fold(g1, u0, time) * body, a01 = fold(g0, u1, time) * body, a11 = fold(g1, u1, time) * body;
                Vec3 p00 = skin(at, r, h, g0, u0, time), p10 = skin(at, r, h, g1, u0, time), p01 = skin(at, r, h, g0, u1, time), p11 = skin(at, r, h, g1, u1, time);
                float[] low = {tint[0], tint[1], tint[2]};
                curtain(tint, u1);
                c.v(p00.x, p00.y, p00.z, low, a00); c.v(p10.x, p10.y, p10.z, low, a10); c.v(p11.x, p11.y, p11.z, tint, a11);
                c.v(p00.x, p00.y, p00.z, low, a00); c.v(p11.x, p11.y, p11.z, tint, a11); c.v(p01.x, p01.y, p01.z, tint, a01);
            }
        }
        // Where it stands on the ground.
        c.ring(at.add(0, .08, 0), r * .995F, .35F, GREEN, up * .85F);
        if (press <= .01F) return;
        // The flare on it: streams from the sun's side over the top and down, breaking at the foot.
        Vec3 sun = sun(c);
        float bearing = (float) Math.atan2(sun.z, sun.x), high = (float) Math.asin(Mth.clamp(sun.y, 0, 1));
        for (int k = 0; k < 40; k++) {
            float spread = (hash(k, 3) - .5F) * TAU, speed = .012F + .014F * hash(k, 4), head = (time * speed + hash(k, 5)) % 1.35F;
            int n = 14;
            Vec3[] p = new Vec3[n + 1];
            float[] w = new float[n + 1], a = new float[n + 1];
            for (int i = 0; i <= n; i++) {
                float u = Mth.clamp(head - (n - i) * .028F, 0, 1);
                // From the point under the sun, along the dome, to its foot at this stream's bearing.
                float el = Mth.lerp(u, Math.min(high, 1.35F), 0), az = bearing + spread * smooth(0, .8F, u);
                double cs = Mth.cos(el) * (r + .35);
                p[i] = at.add(Mth.cos(az) * cs, Mth.sin(el) * (h + .35), Mth.sin(az) * cs);
                w[i] = .22F + .5F * hash(k, 6) * (i / (float) n);
                a[i] = press * (i / (float) n) * (head > 1 ? Math.max(0, 1 - (head - 1) * 3) : 1) * (c.soft() ? .75F : .5F);
            }
            c.ribbon(p, w, c.soft() ? (k % 3 == 0 ? GOLD : ORANGE) : GOLD, a);
        }
        // The wall of it round the foot: tongues of fire leaning on the glass from outside.
        for (int k = 0; k < 72; k++) {
            float g = k * TAU / 72, beat = Mth.sin(time * .21F + k * 1.7F) * .5F + Mth.sin(time * .13F + k * 2.9F) * .5F, tall = 1.6F + 1.5F * hash(k, 8) + .8F * beat;
            Vec3 foot = at.add(Mth.cos(g) * (r + 1.1), 0, Mth.sin(g) * (r + 1.1));
            Vec3 tip = at.add(Mth.cos(g + .05F * beat) * (r + .5), tall * press, Mth.sin(g + .05F * beat) * (r + .5));
            Vec3 mid = foot.add(tip).scale(.5).add(Mth.cos(g) * .3, 0, Mth.sin(g) * .3);
            Vec3[] tongue = {foot, mid, tip};
            if (c.soft()) c.ribbon(tongue, new float[] {.95F, .7F, .05F}, k % 2 == 0 ? ORANGE : EMBER, new float[] {.75F * press, .6F * press, 0});
            else c.ribbon(tongue, new float[] {.5F, .3F, .02F}, GOLD, new float[] {.55F * press, .4F * press, 0});
        }
    }
    /** The dome's surface: a curtain's folds push it in and out a little. {@code u} 0 at the foot, 1 at the crown. */
    private static Vec3 skin(Vec3 at, float r, float h, float g, float u, float time) {
        float el = u * PI / 2, ruffle = .28F * Mth.sin(g * 21 + time * .05F) * (1 - u) + .4F * Mth.sin(g * 5 - time * .021F) * Mth.sin(u * PI);
        double cs = Mth.cos(el) * r + ruffle;
        return at.add(Mth.cos(g) * cs, Mth.sin(el) * h, Mth.sin(g) * cs);
    }
    private static float fold(float g, float u, float time) {
        float bright = .5F + .5F * Mth.sin(g * 21 + time * .05F + Mth.sin(u * 3 + time * .03F) * 1.4F), broad = .5F + .5F * Mth.sin(g * 4 - time * .017F + u * 2);
        return (.22F + .78F * bright * bright) * (.45F + .55F * broad) * Mth.lerp(smooth(.35F, 1, u), 1, .28F);
    }
    private static void curtain(float[] into, float u) {
        float[] a = u < .4F ? GREEN : u < .7F ? TEAL : VIOLET, b = u < .4F ? TEAL : u < .7F ? VIOLET : ROSE;
        float k = u < .4F ? u / .4F : u < .7F ? (u - .4F) / .3F : (u - .7F) / .3F;
        for (int i = 0; i < 3; i++) into[i] = Mth.lerp(k, a[i], b[i]);
    }

    // ------------------------------------------------------------------
    // His mirrors
    // ------------------------------------------------------------------

    /** The big mirror on the tower, turned down at the yard: it burns while any of the others has light from it. */
    private static void tower(Canvas c, Vec3 at) {
        if (mirrors.isEmpty() || c.solid()) return;
        float beat = .9F + .1F * Mth.sin(c.time() * .17F);
        if (c.glow()) { c.glow(at, 4.5F, GOLD, .5F * beat); c.glow(at, 2, WHITE, .8F * beat); }
        else c.glow(at, 1.8F, WHITE, .7F * beat);
    }

    /** A heliostat: a slate post out of the ground, a brass yoke, a dish of twelve silvered leaves turned to throw the sun onto him. */
    private static void mirror(Canvas c, NoonMirror m, @org.jetbrains.annotations.Nullable Vec3 tower) {
        float age = m.tickCount + c.partial(), up = smooth(0, 16, age), left = m.left();
        Vec3 foot = m.getPosition(c.partial()).add(0, (up - 1) * 3.4, 0), glass = foot.add(0, NoonGeometry.MIRROR_HIGH, 0);
        Vec3 sun = tower == null ? sun(c) : tower.subtract(glass).normalize(), aim = director == null ? new Vec3(0, 1, 0) : director.getPosition(c.partial()).add(0, 1.3, 0).subtract(glass).normalize();
        boolean throwing = director != null && up >= 1 && director.state() != DirectorEntity.REELING && director.state() != DirectorEntity.KNEELING;
        // A heliostat's glass stands halfway between the sun and what it lights.
        Vec3 face = sun.add(aim.scale(1.6)).normalize();
        Vec3 right = face.cross(UP).normalize(), over = right.cross(face).normalize();
        float r = (float) NoonGeometry.MIRROR_HALF;
        if (c.solid()) {
            c.box(foot.add(0, .12, 0), .55F, .12F, .55F, .4F, 0, 0, SLATE, 1);
            c.box(foot.add(0, .34, 0), .3F, .12F, .3F, .4F, 0, 0, BRASS, 1);
            c.box(foot.add(0, 1.05, 0), .13F, .75F, .13F, .4F, 0, 0, SLATE_LIGHT, 1);
            float yaw = (float) Math.atan2(right.z, right.x);
            Vec3 back = glass.subtract(face.scale(.18));
            c.box(back, .32F, .16F, .16F, yaw, 0, 0, BRASS, 1);
            int leaves = 12;
            float[] shade = new float[3];
            for (int i = 0; i < leaves; i++) {
                float a0 = i * TAU / leaves + .02F, a1 = (i + 1) * TAU / leaves - .02F;
                // Its own tilt and place on the sky in each leaf, so it reads as many mirrors in one.
                float bright = .72F + .28F * Mth.sin(i * 2.4F + 1) + .1F * Mth.sin(c.time() * .06F + i);
                float[] tint = mix(SKY, SILVER, Mth.clamp(bright, 0, 1));
                Vec3 hub = glass.add(face.scale(.02)), e0 = rim(glass, right, over, a0, r).add(face.scale(.1)), e1 = rim(glass, right, over, a1, r).add(face.scale(.1));
                float day = .5F + .5F * c.daylight;
                shade[0] = tint[0] * day; shade[1] = tint[1] * day; shade[2] = tint[2] * day;
                c.tri(hub, e0, e1, shade, 1, 1, 1);
                Vec3 b0 = e0.subtract(face.scale(.07)), b1 = e1.subtract(face.scale(.07)), behind = glass.subtract(face.scale(.1));
                float[] slate = {SLATE[0] * day, SLATE[1] * day, SLATE[2] * day}, brass = {BRASS[0] * day, BRASS[1] * day, BRASS[2] * day};
                c.tri(behind, b1, b0, slate, 1, 1, 1);
                Vec3 o0 = rim(glass, right, over, a0, r * 1.09F).add(face.scale(.05)), o1 = rim(glass, right, over, a1, r * 1.09F).add(face.scale(.05));
                c.tri(e0, o0, o1, brass, 1, 1, 1); c.tri(e0, o1, e1, brass, 1, 1, 1);
                c.tri(b0, o1, o0, brass, 1, 1, 1); c.tri(b0, b1, o1, brass, 1, 1, 1);
            }
            return;
        }
        float pulse = .85F + .15F * Mth.sin(c.time() * .3F + m.index());
        // Its cracks, and the light getting out of them.
        if (left < .99F) {
            int cracks = Math.round((1 - left) * 16) + 2;
            for (int k = 0; k < cracks; k++) {
                float a = hash(m.getId(), k) * TAU, q = 0;
                Vec3 last = glass.add(face.scale(.13));
                for (int s = 1; s <= 3; s++) {
                    a += (hash(m.getId() + k, s) - .5F) * .9F; q = s / 3F * (.6F + .4F * hash(k, s + 4));
                    Vec3 next = rim(glass, right, over, a, r * q).add(face.scale(.13));
                    if (c.soft()) c.line(last, next, .035F, INK, .9F, .9F); else c.line(last, next, .02F, GOLD, .7F * (1 - left), .5F * (1 - left));
                    last = next;
                }
            }
        }
        if (up < 1) return;
        // Down from the sun onto it (or all the way from the tower's own), and off it onto him.
        if (tower == null) shaft(c, glass.add(sun.scale(16)), glass, .9F, .75F, 0, (c.soft() ? .3F : .35F) * pulse);
        else shaft(c, tower, glass, .35F, .75F, (c.soft() ? .4F : .45F) * pulse, (c.soft() ? .22F : .28F) * pulse);
        if (c.glow()) c.glow(glass.add(face.scale(.2)), 1.5F, WHITE, .55F * pulse);
        if (!throwing) return;
        Vec3 him = director.getPosition(c.partial()).add(0, 1.2, 0);
        shaft(c, glass, him, .55F, .3F, (c.soft() ? .55F : .55F) * pulse, (c.soft() ? .6F : .5F) * pulse);
        // The light he stands in.
        float t = c.time() * .05F;
        if (m == mirrors.getFirst()) {
            c.shell(him.subtract(0, .15, 0), .85F, 1.25F, .85F, PI, c.soft() ? GOLD : WHITE, c.soft() ? .55F : .4F, .2F, Canvas.hexes(9, .16F, .25F), t);
            c.ring(him.subtract(0, 1.1, 0), 1.05F, .1F, ORANGE, c.soft() ? .8F : .3F);
        }
    }
    private static Vec3 rim(Vec3 at, Vec3 right, Vec3 over, float a, float r) { return at.add(right.scale(Mth.cos(a) * r)).add(over.scale(Mth.sin(a) * r)); }

    /** Sunlight between two points: a broad soft body, gold at its edges, and a white core. */
    static void shaft(Canvas c, Vec3 a, Vec3 b, float wa, float wb, float from, float to) {
        int n = 6;
        Vec3[] p = new Vec3[n + 1];
        float[] w = new float[n + 1], al = new float[n + 1], core = new float[n + 1];
        for (int i = 0; i <= n; i++) { float u = i / (float) n; p[i] = a.lerp(b, u); w[i] = Mth.lerp(u, wa, wb); al[i] = Mth.lerp(u, from, to); core[i] = w[i] * .35F; }
        c.ribbon(p, w, GOLD, al);
        c.ribbon(p, core, WHITE, al);
    }

    // ------------------------------------------------------------------
    // The two rings of the push
    // ------------------------------------------------------------------

    private static void rings(Canvas c, OutpostStructure.Site site, NoonFight.Stage stage) {
        float[] fills = c.soft() ? (shown = TurningClient.fills()) : shown;
        if (c.solid()) return;
        float age = TurningClient.age(c.partial()), in = stage == NoonFight.Stage.PUSH ? smooth(0, 20, age) : 1 - smooth(120, 150, age);
        ring(c, site, NoonGeometry.at(site, NoonGeometry.FIELD), fills[0], in, GREEN, VIOLET, 3, (float) NoonGeometry.FEED);
        ring(c, site, NoonGeometry.at(site, NoonGeometry.LIGHT), fills[1], in, GOLD, ORANGE, 9, (float) NoonGeometry.FEED);
        // The noon line between them, drawn from his door to the gate.
        Vec3 a = site.point(NoonGeometry.CX, NoonGeometry.FLOOR + .07, 1.5), b = site.point(NoonGeometry.CX, NoonGeometry.FLOOR + .07, 22);
        flat(c, a, b, .12F, WHITE, in * (c.soft() ? .9F : .4F));
    }
    private static float[] shown = {0, 0};

    /** One of them: its rim fills round like a clock, its floor brightens, and what is in it stands up in a column and leans to the tower. */
    static void ring(Canvas c, OutpostStructure.Site site, Vec3 at, float fill, float in, float[] tint, float[] edge, int seed, float r) {
        float time = c.time();
        Vec3 p = at.add(0, .09, 0);
        boolean soft = c.soft();
        c.ring(p, r, .16F, edge, in * (soft ? .85F : .35F));
        c.disc(p, UP, r, tint, in * (.1F + .3F * fill) * (soft ? 1 : .6F), in * (.2F + .25F * fill) * (soft ? 1 : .6F));
        c.ring(p.add(0, .03, 0), UP, r * .84F, .22F, -PI / 2, -PI / 2 + TAU * Math.max(.001F, fill), soft ? tint : WHITE, in * (soft ? 1 : .6F));
        for (int i = 0; i < 12; i++) c.spoke(p, UP, i * TAU / 12, r * (i % 3 == 0 ? .62F : .7F), r * .76F, .05F, edge, in * (soft ? .8F : .3F));
        // Something turning in its floor, faster as it fills.
        for (int k = 0; k < 5; k++) {
            float g = time * (.02F + .05F * fill) + k * TAU / 5;
            Vec3[] arm = new Vec3[7];
            for (int i = 0; i < 7; i++) { float q = i / 6F; arm[i] = p.add(Mth.cos(g + q * 1.3F) * r * .6F * q, .02 + q * .05, Mth.sin(g + q * 1.3F) * r * .6F * q); }
            c.ribbon(arm, .1F + .1F * fill, tint, in * (soft ? .8F : .5F), 0);
        }
        float high = 1 + 5 * fill;
        c.tube(p, r * .8F, high, tint, in * (.08F + .22F * fill) * (soft ? 1 : .8F), 0, (th, h) -> .45F + .55F * Mth.sin(th * 7 + time * .06F + h * 4), time * .01F);
        if (fill > .04F) {
            Vec3 tower = NoonGeometry.tower(site), from = p.add(0, high * .8, 0);
            float a = in * smooth(0, .3F, fill) * (.35F + .65F * fill);
            if (seed == 3) rope(c, from, tower, 16, .5F + fill, .5F, seed, a * (soft ? .7F : .5F), time * .05F);
            else shaft(c, from, tower, .35F + .5F * fill, .4F, a * (soft ? .6F : .5F), a * (soft ? .7F : .6F));
        }
    }

    /** A strip painted on the ground. */
    private static void flat(Canvas c, Vec3 a, Vec3 b, float half, float[] tint, float alpha) {
        Vec3 d = b.subtract(a).multiply(1, 0, 1).normalize(), s = new Vec3(-d.z, 0, d.x).scale(half);
        c.tri(a.add(s), a.subtract(s), b.subtract(s), tint, alpha, alpha, alpha);
        c.tri(a.add(s), b.subtract(s), b.add(s), tint, alpha, alpha, alpha);
    }

    // ------------------------------------------------------------------
    // What the server sends
    // ------------------------------------------------------------------

    static void draw(Canvas c, Active a, float t) {
        if (c.solid()) return;
        switch (a.piece()) {
            case NOON_RING_MARK -> { int life = life(a); if (stands(a, t)) ringMark(c, a.at(c), a.scale(), t / life, fade(t, life + 1, 1, 1)); }
            case NOON_LANE_MARK -> { int life = life(a); if (stands(a, t)) laneMark(c, a.origin(), a.target(), a.scale(), t / life, fade(t, life + 1, 1, 1)); }
            case NOON_RING -> pillar(c, a, t);
            case NOON_LANE -> lane(c, a, t);
            case NOON_SWEEP -> sweep(c, a, t);
            case NOON_FLASH_MARK -> { if (stands(a, t)) flashMark(c, a, t); }
            case NOON_FLASH -> flash(c, a, t);
            case NOON_BURST_MARK -> { if (stands(a, t)) burstMark(c, a, t); }
            case NOON_BURST -> burst(c, a, t);
            case NOON_WICK -> { if (stands(a, t)) wick(c, a, t); }
            case NOON_CRACK -> crack(c, a, t);
            case NOON_BACKFIRE -> backfire(c, a, t);
            case NOON_FALL -> fall(c, a, t);
            case NOON_FEED -> feed(c, a, t);
            case NOON_TURN -> turn(c, a, t);
            default -> {}
        }
    }

    private static int life(Active a) { return Math.max(1, a.seed() & 4095); }
    /** Whether a mark is still to be believed: not run out, and if it is his, he is still in the middle of it. */
    private static boolean stands(Active a, float t) {
        boolean his = (a.seed() & NoonMoves.HIS) != 0 || a.piece() == com.jayptucker.heroesevolved.styles.Piece.NOON_FLASH_MARK
                || a.piece() == com.jayptucker.heroesevolved.styles.Piece.NOON_BURST_MARK || a.piece() == com.jayptucker.heroesevolved.styles.Piece.NOON_WICK;
        if (t > life(a) + 1) return false;
        if (!his || t < 3) return true;
        find();
        if (director == null) return true;
        // The one it belongs to: a new move doesn't keep the last one's warnings up.
        NoonMoves.Move now = director.move();
        return now != null && switch (a.piece()) {
            case NOON_LANE_MARK -> now == (a.scale() < (NoonGeometry.THRUST_HALF + NoonGeometry.LINE_HALF) / 2 ? NoonMoves.Move.THRUST : NoonMoves.Move.LINE);
            case NOON_RING_MARK -> now == NoonMoves.Move.FOCUS || now == NoonMoves.Move.WICK;
            case NOON_FLASH_MARK -> now == NoonMoves.Move.FLASH;
            case NOON_BURST_MARK -> now == NoonMoves.Move.NOON;
            case NOON_WICK -> now == NoonMoves.Move.WICK;
            default -> true;
        };
    }

    /**
     * The Bureau's sign drawing itself on the ground: eight orange arcs come in from outside and lock into a ring, the hours
     * tick round it, the floor fills from the rim, and the meridian falls across it as it lands ({@code k} reaching 1).
     */
    private static void ringMark(Canvas c, Vec3 at, float r, float k, float alpha) {
        k = Mth.clamp(k, 0, 1);
        Vec3 p = at.add(0, .1, 0);
        boolean soft = c.soft();
        float in = smooth(0, .45F, k), w = Math.max(.09F, r * .05F), off = 1 - in;
        c.disc(p, UP, r, soft ? ORANGE : GOLD, alpha * (soft ? .1F + .3F * k : .15F * k * k), alpha * (soft ? .28F + .35F * k : .25F * k));
        for (int i = 0; i < 8; i++) {
            float g = i * TAU / 8 + off * (i % 2 == 0 ? .8F : -.8F);
            c.ring(p.add(0, off * 1.2, 0), UP, r * (1 + off * .7F), w, g + .05F, g + TAU / 8 - .05F, soft ? ORANGE : GOLD, alpha * (.35F + .65F * in) * (soft ? 1 : .5F));
        }
        // A second ring closing from the rim to the middle: when it gets there, it lands.
        c.ring(p.add(0, .02, 0), r * (1 - k) + .02F, w * .8F, soft ? EMBER : WHITE, alpha * (soft ? .95F : .6F));
        int hours = Math.round(12 * smooth(.25F, .9F, k));
        for (int i = 0; i < hours; i++) c.spoke(p, UP, i * TAU / 12 - PI / 2, r * (i % 3 == 0 ? .7F : .8F), r * .93F, w * .45F, soft ? WHITE : GOLD, alpha * (soft ? .9F : .4F));
        float line = smooth(.55F, 1, k);
        if (line > 0) flat(c, p.add(0, .03, -r * 1.25 * line), p.add(0, .03, r * 1.25 * line), w * .5F, soft ? WHITE : GOLD, alpha * line * (soft ? .95F : .5F));
    }

    /** A strip of ground: its edges run out from the near end, hours tick along them, the fill follows and a white line comes down the middle. */
    private static void laneMark(Canvas c, Vec3 a, Vec3 b, float half, float k, float alpha) {
        k = Mth.clamp(k, 0, 1);
        boolean soft = c.soft();
        Vec3 d = b.subtract(a).multiply(1, 0, 1);
        double length = d.length();
        if (length < .1) return;
        Vec3 dir = d.normalize(), side = new Vec3(-dir.z, 0, dir.x), p = a.add(0, .1, 0);
        float run = smooth(0, .4F, k), fill = smooth(.1F, 1, k);
        Vec3 end = p.add(d.scale(run)), full = p.add(d.scale(fill));
        flat(c, p, end, half, soft ? ORANGE : GOLD, alpha * (soft ? .22F : .1F));
        flat(c, p.add(0, .01, 0), full, half, soft ? ORANGE : GOLD, alpha * (soft ? .15F + .3F * k : .15F * k));
        for (int s = -1; s <= 1; s += 2) flat(c, p.add(side.scale(half * s)).add(0, .02, 0), end.add(side.scale(half * s)).add(0, .02, 0), .07F, soft ? EMBER : GOLD, alpha * (soft ? .95F : .4F));
        for (double u = 1; u < length * run; u += 1.5) {
            Vec3 m = p.add(dir.scale(u)).add(0, .02, 0);
            for (int s = -1; s <= 1; s += 2) flat(c, m.add(side.scale(half * s)), m.add(side.scale(half * s * .72)), .05F, soft ? WHITE : GOLD, alpha * (soft ? .8F : .3F));
        }
        float line = smooth(.45F, 1, k);
        if (line > 0) flat(c, p.add(0, .03, 0), p.add(d.scale(line)).add(0, .03, 0), .06F + .06F * line, soft ? WHITE : GOLD, alpha * line * (soft ? 1 : .6F));
    }

    /** Noon coming down on a ring: a column of it, straight from overhead, gone thin in a moment, and the ground lit after. */
    private static void pillar(Canvas c, Active a, float t) {
        float life = a.piece().ticks, r = a.scale(), hit = smooth(0, 2, t), out = 1 - smooth(4, life, t);
        Vec3 p = a.origin().add(0, .08, 0);
        boolean soft = c.soft();
        float thin = 1 - .75F * smooth(3, 12, t), high = (float) (a.target().y - a.origin().y);
        c.tube(p, r * thin, high, soft ? GOLD : WHITE, hit * out * (soft ? .7F : .6F), hit * out * .1F, (th, h) -> .7F + .3F * Mth.sin(th * 9 + h * 3), t * .05F);
        c.tube(p, r * thin * .55F, high, WHITE, hit * out * (soft ? .9F : .8F), hit * out * .2F, Canvas.PLAIN, 0);
        c.ring(p, r * (1 + .5F * smooth(0, 9, t)), .3F, soft ? ORANGE : GOLD, out * (soft ? .95F : .6F));
        c.disc(p, UP, r, soft ? WHITE : GOLD, out * (soft ? .85F : .5F), out * .3F);
        c.disc(p.add(0, .01, 0), UP, r, INK, soft ? smooth(4, 10, t) * out * .5F : 0, 0);
        for (int k = 0; k < 14; k++) {
            float g = hash(a.seed(), k) * TAU, far = r * (.5F + 1.2F * hash(a.seed(), k + 20)) * smooth(0, 12, t), y = (1 + 2.4F * hash(a.seed(), k + 40)) * t * .13F - t * t * .014F;
            Vec3 q = p.add(Mth.cos(g) * far, Math.max(0, y), Mth.sin(g) * far);
            c.line(q, q.subtract(Mth.cos(g) * .4, .25, Mth.sin(g) * .4), .06F, soft ? ORANGE : GOLD, out, 0);
        }
    }

    /** The line: light standing on the ground from end to end, then falling to embers. */
    private static void lane(Canvas c, Active a, float t) {
        float life = a.piece().ticks, out = 1 - smooth(3, life, t), run = smooth(0, 2.5F, t), half = a.scale();
        Vec3 from = a.origin().add(0, .1, 0), d = a.target().subtract(a.origin()).multiply(1, 0, 1), to = from.add(d.scale(run));
        boolean soft = c.soft();
        flat(c, from, to, half * (1 - .5F * smooth(3, life, t)), soft ? GOLD : ORANGE, out * (soft ? .8F : .5F));
        flat(c, from.add(0, .02, 0), to.add(0, .02, 0), half * .4F * out, WHITE, out * (soft ? 1 : .8F));
        // A sheet of it standing up along the line.
        float high = 3.2F * out;
        Vec3 up = new Vec3(0, high, 0);
        float[] tint = soft ? GOLD : WHITE;
        float al = out * (soft ? .8F : .6F);
        c.tri(from, to, to.add(up), tint, al, al, 0);
        c.tri(from, to.add(up), from.add(up), tint, al, 0, 0);
        int n = 16;
        for (int k = 0; k < n; k++) {
            float u = (k + .5F) / n;
            if (u > run) break;
            Vec3 q = from.add(d.scale(u)).add(0, t * (.05 + .12 * hash(a.seed(), k)), 0);
            float s = (hash(a.seed(), k + 30) - .5F) * 2 * half * (1 + t * .06F);
            Vec3 side = new Vec3(-d.z, 0, d.x).normalize().scale(s);
            c.line(q.add(side), q.add(side).add(0, .5, 0), .07F, soft ? ORANGE : GOLD, out, 0);
        }
    }

    /** The staff's arc: a crescent of light across his front, its glass leading. */
    private static void sweep(Canvas c, Active a, float t) {
        float life = a.piece().ticks, k = smooth(0, 4, t), out = 1 - smooth(3, life, t), r = a.scale();
        Vec3 at = a.origin(), f = a.facing();
        float mid = (float) Math.atan2(f.z, f.x), way = (a.seed() & 1) == 0 ? 1 : -1, from = mid - way * 1.45F, to = Mth.lerp(k, from, mid + way * 1.45F);
        int n = 20;
        float[] tint = c.soft() ? GOLD : WHITE;
        for (int layer = 0; layer < 2; layer++) {
            Vec3[] p = new Vec3[n + 1];
            float[] w = new float[n + 1], al = new float[n + 1];
            for (int i = 0; i <= n; i++) {
                float u = i / (float) n, g = Mth.lerp(u, from, to);
                float rr = r * (layer == 0 ? .82F : .95F);
                p[i] = at.add(Mth.cos(g) * rr, .15 * Mth.sin(u * PI) - .1, Mth.sin(g) * rr);
                w[i] = (layer == 0 ? .5F : .13F) * Mth.sin(u * PI * .85F + .2F);
                al[i] = out * u * (c.soft() ? .8F : .6F);
            }
            c.ribbon(p, w, layer == 0 ? tint : WHITE, al);
        }
    }

    /** The flash coming: light drawn in to the glass along thin lines, a ring of leaves shutting on it, the eye of it opening. */
    private static void flashMark(Canvas c, Active a, float t) {
        Vec3 glass = glass(c, a);
        float k = Mth.clamp(t / life(a), 0, 1);
        boolean soft = c.soft();
        Vec3 look = c.camera().subtract(glass).normalize();
        for (int i = 0; i < 18; i++) {
            float at = (k * 2.6F + hash(7, i)) % 1, g = i * 2.4F, el = (hash(8, i) - .5F) * 2.4F;
            Vec3 way = new Vec3(Mth.cos(g) * Mth.cos(el), Mth.sin(el), Mth.sin(g) * Mth.cos(el));
            float far = 4.5F * (1 - at);
            c.line(glass.add(way.scale(far + .3)), glass.add(way.scale(far + 1.2F)), .06F, soft ? ORANGE : GOLD, k * at, 0);
        }
        float r = Mth.lerp(k, 2.6F, .7F);
        c.ring(glass, look, r, .1F + .08F * k, 0, TAU, soft ? ORANGE : GOLD, (.4F + .6F * k) * (soft ? 1 : .6F));
        for (int i = 0; i < 8; i++) c.spoke(glass, look, i * TAU / 8 + k * 2, r, r * 1.35F, .09F, soft ? ORANGE : GOLD, .3F + .7F * k);
        c.glow(glass, .4F + 1.3F * k * k, WHITE, soft ? .9F * k : .7F * k);
    }
    private static Vec3 glass(Canvas c, Active a) { return a.bound(c) instanceof DirectorEntity d ? d.seen(c.partial()) : a.origin(); }

    private static void flash(Canvas c, Active a, float t) {
        Vec3 glass = glass(c, a);
        float out = 1 - smooth(1, a.piece().ticks, t), r = a.scale();
        Vec3 look = c.camera().subtract(glass).normalize();
        c.glow(glass, r * (3 + t * .9F), WHITE, out * out);
        c.ring(glass, look, r * (.6F + t * 1.1F), .5F, 0, TAU, c.soft() ? GOLD : WHITE, out);
        for (int i = 0; i < 12; i++) c.spoke(glass, look, i * TAU / 12 + .1F, r * .4F, r * (3 + 5 * smooth(0, 5, t)) * (i % 2 == 0 ? 1 : .6F), .22F, c.soft() ? GOLD : WHITE, out * .8F);
    }

    /**
     * His noon: over the long windup a second sun swells at the head of his staff, the yard goes to hard light, and every
     * standing mirror throws a shadow across it, the only dark places left: stand in one.
     */
    private static void burstMark(Canvas c, Active a, float t) {
        find();
        float k = Mth.clamp(t / life(a), 0, 1), dome = a.scale(), time = c.time();
        boolean soft = c.soft();
        Vec3 glass = director == null ? a.origin() : director.seen(c.partial()).lerp(a.origin(), .5), centre = a.target().add(0, .11, 0);
        // The floor, in rings of the hours closing on him.
        c.disc(centre, UP, dome, soft ? GOLD : WHITE, .3F * k * k, .42F * k * (soft ? 1 : .6F));
        c.ring(centre.add(0, .02, 0), dome * (1 - k * .98F), .35F, soft ? ORANGE : GOLD, (soft ? .95F : .5F) * smooth(0, .1F, k));
        for (int i = 0; i < 24; i++) c.spoke(centre.add(0, .02, 0), UP, i * TAU / 24, dome * (i % 6 == 0 ? .8F : .88F), dome * .97F, .1F, soft ? ORANGE : GOLD, smooth(i / 40F, i / 40F + .2F, k) * (soft ? .9F : .4F));
        // The shadows, cast from where his light will leave.
        for (NoonMirror m : mirrors) {
            Vec3 foot = m.position(), away = foot.subtract(a.origin()).multiply(1, 0, 1);
            double near = away.length();
            if (near < .5) continue;
            Vec3 dir = away.normalize(), side = new Vec3(-dir.z, 0, dir.x);
            // As far as the light over the glass's top comes back down to a head's height.
            double top = foot.y + NoonGeometry.MIRROR_HIGH + NoonGeometry.MIRROR_HALF, eye = foot.y + 1.62, reach = a.origin().y > top ? near * (a.origin().y - eye) / Math.max(.05, a.origin().y - top) : 40;
            double end = Math.min(reach, near + dome) - near;
            float wide = (float) NoonGeometry.MIRROR_HALF, spread = (float) ((near + end) / near);
            Vec3 l0 = foot.add(side.scale(wide)).add(0, .14, 0), r0 = foot.subtract(side.scale(wide)).add(0, .14, 0), l1 = foot.add(dir.scale(end)).add(side.scale(wide * spread)).add(0, .14, 0), r1 = foot.add(dir.scale(end)).subtract(side.scale(wide * spread)).add(0, .14, 0);
            float in = smooth(.08F, .35F, k);
            if (soft) {
                float[] shade = rgb(0x1A2A4C);
                c.tri(l0, r0, r1, shade, .8F * in, .8F * in, .55F * in);
                c.tri(l0, r1, l1, shade, .8F * in, .55F * in, .55F * in);
            }
            float beat = .7F + .3F * Mth.sin(time * .35F);
            flat(c, l0, l1, .07F, soft ? SKY : TEAL, in * beat);
            flat(c, r0, r1, .07F, soft ? SKY : TEAL, in * beat);
            flat(c, l1, r1, .07F, soft ? SKY : TEAL, in * beat);
        }
        // The second sun.
        float r = .25F + 1.5F * k * k;
        c.glow(glass, r * 2.6F, soft ? GOLD : ORANGE, .8F * k);
        c.glow(glass, r * 1.25F, WHITE, Math.min(1, .3F + k));
        Vec3 look = c.camera().subtract(glass).normalize();
        for (int i = 0; i < 16; i++) c.spoke(glass, look, i * TAU / 16 + time * .01F, r * 1.1F, r * (1.5F + 1.1F * k + .3F * Mth.sin(time * .4F + i * 2)), .1F, soft ? ORANGE : GOLD, k);
        c.ring(glass, look, r * 1.15F, .07F, 0, TAU, soft ? ORANGE : GOLD, k);
        c.line(a.target().add(0, .2, -dome * k), a.target().add(0, .2, dome * k), .1F, WHITE, k * .7F, k * .7F);
    }

    private static void burst(Canvas c, Active a, float t) {
        float out = 1 - smooth(2, a.piece().ticks, t), dome = a.scale(), k = smooth(0, 6, t);
        Vec3 at = a.origin(), floor = a.target().add(0, .12, 0);
        c.sphere(at, dome * 1.1F * k, c.soft() ? GOLD : WHITE, out * .7F);
        c.glow(at, 6 + 6 * k, WHITE, out * out);
        c.disc(floor, UP, dome, WHITE, out * out * .8F, out * .4F);
        for (int i = 0; i < 3; i++) c.ring(floor.add(0, .05 * i, 0), dome * smooth(i * 2, 9 + i * 3, t), .7F, c.soft() ? (i == 0 ? WHITE : ORANGE) : GOLD, out * (1 - .2F * i));
    }

    /** The light he pours into one of them: a white cord from the glass that fattens as it runs, and they shine with it more and more. */
    private static void wick(Canvas c, Active a, float t) {
        find();
        Vec3 glass = director == null ? a.origin() : director.seen(c.partial());
        Entity e = a.bound(c);
        Vec3 chest = e == null ? a.target().add(0, 1.1, 0) : e.getPosition(c.partial()).add(0, e.getBbHeight() * .62, 0);
        float windup = a.scale(), all = life(a), time = c.time();
        boolean soft = c.soft();
        if (t < windup) {
            // Finding them: a thin line that settles on their chest.
            float k = t / windup;
            Vec3 wander = new Vec3(Mth.sin(t * .5F), Mth.cos(t * .37F) * .6, Mth.cos(t * .43F)).scale(1.4 * (1 - k));
            c.line(glass, chest.add(wander), .035F + .03F * k, soft ? ORANGE : GOLD, .9F, .9F);
            c.ring(chest, c.camera().subtract(chest).normalize(), Mth.lerp(k, 1.7F, .5F), .06F, 0, TAU, soft ? ORANGE : GOLD, k);
            return;
        }
        float k = Mth.clamp((t - windup) / (all - windup), 0, 1);
        int n = 16;
        Vec3 d = chest.subtract(glass);
        for (int layer = 0; layer < 2; layer++) {
            Vec3[] p = new Vec3[n + 1];
            float[] w = new float[n + 1], al = new float[n + 1];
            for (int i = 0; i <= n; i++) {
                float u = i / (float) n, bead = Mth.sin(u * 16 - time * .9F);
                p[i] = glass.add(d.scale(u)).add(0, -.5 * Mth.sin(u * PI), 0);
                w[i] = (layer == 0 ? .3F : .1F) * (.6F + .4F * k) * (1 + .35F * Math.max(0, bead));
                al[i] = soft ? .9F : .7F;
            }
            c.ribbon(p, w, layer == 0 ? (soft ? GOLD : ORANGE) : WHITE, al);
        }
        c.glow(chest, .7F + 1.4F * k, soft ? GOLD : WHITE, .35F + .5F * k);
        Vec3 look = c.camera().subtract(chest).normalize();
        c.ring(chest, look, .75F + .2F * k, .08F, -PI / 2, -PI / 2 + TAU * k, soft ? ORANGE : GOLD, 1);
        for (int i = 0; i < 6; i++) c.spoke(chest, look, i * TAU / 6 + time * .05F, .5F, .8F + 1.2F * k, .07F, soft ? GOLD : WHITE, k * .8F);
    }

    /** Light breaking off glass: a flash on its face, and slivers of it thrown wide. */
    private static void crack(Canvas c, Active a, float t) {
        float out = 1 - smooth(1, a.piece().ticks, t), big = a.scale();
        Vec3 at = a.origin();
        c.glow(at, .7F * big * (1 + t * .1F), WHITE, out * out * .9F);
        int n = Math.round(10 * big * big);
        for (int k = 0; k < n; k++) {
            float g = hash(a.seed(), k) * TAU, el = (hash(a.seed(), k + 50) - .35F) * 2, v = (.12F + .2F * hash(a.seed(), k + 90)) * big;
            Vec3 way = new Vec3(Mth.cos(g) * Mth.cos(el), Mth.sin(el), Mth.sin(g) * Mth.cos(el));
            Vec3 p = at.add(way.scale(v * t * (1 - t * .02F))).add(0, -.012 * t * t, 0);
            float spin = t * .5F + k, s = .1F * big * out + .02F;
            c.box(p, s, s * 1.7F, .015F, spin, spin * .7F, spin * 1.3F, k % 3 == 0 ? GOLD : SILVER, out);
        }
        if (big >= 1.9F) c.ring(at, c.camera().subtract(at).normalize(), .8F + t * .35F, .18F, 0, TAU, c.soft() ? ORANGE : GOLD, out);
    }

    /** The mirror's beam swings loose across the yard and onto him, and does not stop at him. */
    private static void backfire(Canvas c, Active a, float t) {
        float out = 1 - smooth(6, a.piece().ticks, t), k = smooth(0, 4, t);
        Vec3 from = a.origin(), him = a.bound(c) instanceof DirectorEntity d ? d.getBoundingBox().getCenter() : a.target(), d = him.subtract(from);
        Vec3 side = new Vec3(-d.z, 0, d.x).normalize();
        Vec3 end = him.add(side.scale(4 * (1 - k))).add(0, 3 * (1 - k), 0);
        shaft(c, from, end, .3F, .9F * out + .1F, out * (c.soft() ? .9F : .8F), out * (c.soft() ? .9F : .8F));
        if (k < 1) return;
        shaft(c, him, him.add(d.normalize().scale(5)), .7F * out, .1F, out * .8F, 0);
        c.glow(him, 2.4F, WHITE, out * .9F);
        c.ring(him, d.normalize(), .8F + (t - 4) * .25F, .2F, 0, TAU, c.soft() ? ORANGE : GOLD, out);
    }

    /** All the light he ever kept, leaving him: it goes up out of the glass and through him, and there is only a shadow on the line. */
    private static void fall(Canvas c, Active a, float t) {
        Entity e = a.bound(c);
        Vec3 at = e == null ? a.origin() : e.getPosition(c.partial());
        float in = smooth(0, 10, t), out = 1 - smooth(34, 50, t), high = (float) (a.target().y - a.origin().y);
        boolean soft = c.soft();
        c.tube(at.add(0, .1, 0), .9F * (1 - .5F * in) + .1F, high * in, soft ? GOLD : WHITE, in * out * (soft ? .75F : .6F), in * out * .15F, (th, h) -> .6F + .4F * Mth.sin(th * 5 + h * 9 - t * .4F), t * .03F);
        for (int k = 0; k < 26; k++) {
            float u = (t * .022F + hash(5, k)) % 1, g = hash(6, k) * TAU + u * 3, r = .75F * (1 - u);
            Vec3 p = at.add(Mth.cos(g) * r, .3 + u * high * in, Mth.sin(g) * r);
            c.line(p, p.add(0, .7, 0), .05F, k % 3 == 0 ? WHITE : GOLD, in * out, 0);
        }
        c.glow(at.add(0, 1, 0), 2.2F, WHITE, in * out * .6F);
        // What stays: his shadow, lying along the noon line.
        if (soft) flat(c, at.add(0, .1, 0), at.add(0, .1, -2.2 * smooth(24, 44, t)), .32F, INK, .75F * smooth(20, 40, t) * (1 - smooth(46, 50, t)));
    }

    /** A power going in: it leaves the hand, winds once round the ring and is off up to the mirror. */
    private static void feed(Canvas c, Active a, float t) {
        float life = a.piece().ticks, head = smooth(0, life * .8F, t), out = 1 - smooth(life * .7F, life, t);
        float[] tint = a.seed() == 1 ? GREEN : GOLD, core = a.seed() == 1 ? VIOLET : WHITE;
        Vec3 from = a.origin(), d = a.target().subtract(from);
        int n = 16;
        Vec3[] p = new Vec3[n + 1];
        for (int i = 0; i <= n; i++) {
            float u = Mth.clamp(head - (n - i) * .02F, 0, 1);
            float turn = u * 9, r = 1.4F * Mth.sin(Math.min(1, u * 2.5F) * PI);
            p[i] = from.add(d.scale(u * u)).add(Mth.cos(turn) * r, u * 3 * (1 - u) * 2, Mth.sin(turn) * r);
        }
        c.ribbon(p, .3F, tint, 0, out * (c.soft() ? .9F : .7F));
        c.ribbon(p, .1F, core, 0, out);
        c.glow(p[n], .7F, tint, out * .8F);
    }

    /**
     * Two hundred and twelve: both rings empty themselves up the tower, the mirror holds it for a breath, and it all goes at
     * the sun at once: a column of aurora round a core of the flare's own light. The sky answers in
     * {@code render/FlareSkyRenderer}: the wave runs back out of it and the scar closes.
     */
    private static void turn(Canvas c, Active a, float t) {
        Vec3 tower = a.origin(), sun = sun(c), far = tower.add(sun.scale(320));
        float hold = smooth(0, 36, t) * (1 - smooth(NoonGeometry.THROWN + 40, NoonGeometry.THROWN + 90, t));
        boolean soft = c.soft();
        c.glow(tower, 3 + 7 * hold, soft ? WHITE : GREEN, hold * .9F);
        for (int k = 0; k < 3; k++) {
            float r = (3.5F + 3 * k) * (1 - .8F * ((t * .03F + k / 3F) % 1));
            c.ring(tower, sun, r, .25F, 0, TAU, k % 2 == 0 ? GREEN : VIOLET, hold * smooth(0, 30, t) * (1 - smooth(34, 44, t)));
        }
        float go = smooth(34, 46, t), end = 1 - smooth(NoonGeometry.THROWN + 20, NoonGeometry.THROWN + 80, t);
        if (go <= 0 || end <= 0) return;
        Vec3 reach = tower.lerp(far, go);
        float beat = 1 + .15F * Mth.sin(t * .9F);
        shaft(c, tower, reach, 1.6F * beat * end, 5 * end, end * (soft ? .85F : .7F), end * (soft ? .8F : .7F));
        for (int s = 0; s < 3; s++) rope(c, tower, reach, 30, 1.8F, 9, 11 + s, end * (soft ? .7F : .5F), t * .12F + s * 2);
        // Rings going out along it, at the sun.
        for (int k = 0; k < 7; k++) {
            float u = (t * .028F + k / 7F) % 1;
            c.ring(tower.lerp(reach, u), sun, 2 + 13 * u, .5F + u, 0, TAU, k % 2 == 0 ? GREEN : GOLD, end * (1 - u) * go);
        }
        // As it is thrown back: one wide ring over the whole land.
        float wave = smooth(NoonGeometry.THROWN, NoonGeometry.THROWN + 70, t);
        if (wave > 0 && wave < 1) {
            Vec3 over = tower.add(0, 24, 0);
            c.ring(over, 6 + 230 * wave, 6 + 8 * wave, GREEN, (1 - wave) * (soft ? .8F : .6F));
            c.ring(over.add(0, 3, 0), 4 + 215 * wave, 5, VIOLET, (1 - wave) * (soft ? .6F : .5F));
        }
    }
}

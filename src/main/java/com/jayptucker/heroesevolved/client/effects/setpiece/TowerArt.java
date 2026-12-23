package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.BodyTrace;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.client.reborn.DoorFilm;
import com.jayptucker.heroesevolved.client.reborn.HallFilm;
import com.jayptucker.heroesevolved.network.NoonLightPayload;
import com.jayptucker.heroesevolved.outpost.OutpostStructure.Site;
import com.jayptucker.heroesevolved.reborn.TowerGeometry;
import com.jayptucker.heroesevolved.registry.NoonIronworkBlock;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.hash;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.rgb;
import static com.jayptucker.heroesevolved.reborn.TowerGeometry.*;

/**
 * Noonday in the story ({@code reborn/NoonTower}, {@code LastRun}, {@code IronDoor}), on {@link TowerGeometry}'s places:
 * <ul>
 *   <li><b>The light</b>: the reactor at the top of the tower, what comes down its shaft, brighter the higher whoever looks at it
 *   has climbed, and the sun it lays on the table in the hall, with somebody's shadow in it: one hand flat against glass.</li>
 *   <li><b>A lamp</b> as somebody runs past it ({@code LAMP_BURSTS}).</li>
 *   <li><b>The iron door</b> ({@code client/reborn/DoorFilm}'s clock): the leaf as it moves, the light through what is left of the
 *   gap, the curtains that join over them and turn blue; the room filling; the iron hit, and bowed, and hot; what gets out round it
 *   and is parted by the field; and the light in every slit and crack of the tower, while it shakes.</li>
 *   <li><b>The door afterwards</b> ({@code NoonLightPayload.COOLS}): still hot.</li>
 * </ul>
 * Palette: the reactor's amber, gold and white at its heart; Aurora's green and violet; the two powers' blue ({@link BeamArt}); hot
 * iron, from dull red to white; soot.
 */
@EventBusSubscriber(modid = com.jayptucker.heroesevolved.HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class TowerArt {
    private static final float[] AMBER = rgb(0xFFB648), GOLD = rgb(0xFFD27A), SUN_WHITE = rgb(0xFFF0CC), ALARM = rgb(0xFF3A22), EMBER = rgb(0xFF6A3C), SOOT = rgb(0x4A443E), PALE_SMOKE = rgb(0x9A948C), DARK = rgb(0x1A0D05), COOL = rgb(0xE8F2FF);
    private static final double FAR = 150;
    private static NoonLightPayload light = NoonLightPayload.NONE;

    private TowerArt() {}

    public static void told(NoonLightPayload p) { light = p; }
    @SubscribeEvent public static void left(ClientPlayerNetworkEvent.LoggingOut event) { light = NoonLightPayload.NONE; }

    static boolean live() { return light.stage() != NoonLightPayload.OUT || HallFilm.site() != null || DoorFilm.site() != null; }

    static void drawLive(Canvas c) {
        if (DoorFilm.sky() != null) SkyRiftArt.draw(c, DoorFilm.sky(), DoorFilm.t(c.partial()));
        Site door = DoorFilm.site(), hall = HallFilm.site(), s = door != null ? door : hall != null ? hall : light.stage() == NoonLightPayload.OUT ? null : TowerGeometry.site(light.origin(), light.turn());
        if (s == null || s.point(20.5, 20, 31).distanceToSqr(c.camera()) > FAR * FAR) return;
        if (door == null && hall == null && light.stage() == NoonLightPayload.COOLS) { cools(c, s); return; }
        float t = door == null ? -1 : DoorFilm.clock(c.partial());
        int stage = door != null ? NoonLightPayload.RUNS : hall != null ? NoonLightPayload.SHINES : light.stage();
        // (Once it fills the room nothing else of it matters: only so many lamps are ever drawn, and these are the ones.)
        if (t >= FILLS && t < STRIKES_IT) reactor(c, s, 1, 1 + .15F * Mth.sin(clock(c) * .25F), t);
        else if (t < STRIKES_IT) shines(c, s, stage, t);
        if (door != null) door(c, s, t);
    }
    static void draw(Canvas c, Active a, float t) { lamp(c, a, t); }

    private static Vec3 at(Site s, Vec3 in) { return s.point(in.x, in.y, in.z); }

    // =====================================================================================================
    // The light
    // =====================================================================================================

    private static void shines(Canvas c, Site s, int stage, float t) {
        float clock = clock(c), past = t < 0 ? 0 : smooth(OPENS, NEEDLES, t), runs = stage >= NoonLightPayload.RUNS ? 1 : 0;
        // How far up out of the hall the eye is: every floor of the way there is more of it.
        float up = smooth(8, (float) FLOOR, (float) (c.camera().y - s.origin().getY())), power = .55F + runs * (.25F + .75F * up);
        float beat = 1 + (.05F + .1F * past) * Mth.sin(clock * (.09F + .16F * past));
        int n = 22;
        Vec3[] line = new Vec3[n + 1];
        float[] w = new float[n + 1], a = new float[n + 1], heart = new float[n + 1];
        for (int i = 0; i <= n; i++) {
            float k = i / (float) n;
            line[i] = at(s, shaft(Mth.lerp(k, SHAFT_TO, SHAFT_FROM)));
            // It comes down in long slow pulses.
            float pulse = .72F + .28F * Mth.sin(k * 19 - clock * (.16F + .2F * runs));
            w[i] = 1.25F + .3F * power;
            heart[i] = .5F;
            a[i] = Math.min(1, .5F * power * pulse * beat) * unit(k * 9) * unit((1 - k) * 14);
        }
        Radiance.column(c, line, w, a, AMBER, .8F, .3F);
        for (int i = 0; i <= n; i++) a[i] = Math.min(1, a[i] * 1.4F);
        Radiance.column(c, line, heart, a, SUN_WHITE, .5F, .8F);
        for (double z : new double[] {25, 34, 43}) Radiance.lamp(c, at(s, shaft(z)), 7, AMBER, .9F * power * beat, false, 0, .3F);
        // Out through the slits into the stair, and up through the glass in the front hall's floor.
        for (double z : new double[] {28, 32}) {
            Vec3 slit = at(s, new Vec3(22.6, z - 14.6, z)), over = at(s, new Vec3(26.6, z - 14.8, z));
            Radiance.shaft(c, slit, over, .5F, 1.15F, AMBER, .42F * power * beat, 3, .7F, (float) z);
            Radiance.lamp(c, slit.lerp(over, .35), 6.5F, AMBER, .95F * power * beat, true, 0, .7F);
        }
        Radiance.lamp(c, at(s, new Vec3(20.5, 18.2, 31)), 7, AMBER, .8F * power * beat, true, 0, .1F);
        // The sun on the table.
        Vec3 table = at(s, TABLE);
        Radiance.lamp(c, table.add(0, .8, 0), 10, AMBER, 1.15F * beat, true, 0, .5F);
        Radiance.glow(c, table.add(0, .25, 0), 2.7F, AMBER, .2F * beat, .02F, .5F, .4F);
        if (table.distanceToSqr(c.camera()) < 42 * 42 && t < FALLS) shadow(c, s, clock);
        reactor(c, s, past, beat, t);
    }

    /** What it all comes from, in its cage. */
    private static void reactor(Canvas c, Site s, float past, float beat, float t) {
        Vec3 heart = at(s, HEART);
        float clock = clock(c), swell = 1 + .3F * past * (.5F + .5F * Mth.sin(clock * .4F)) + (t < 0 ? 0 : .3F * smooth(SHUT, FILLS, t)),
                // At the end it comes out through the cage on every side, and there is less and less of the room round it.
                grows = grown(t), dims = t < FILLS ? 1 : through(t) ? 0 : 1 - .72F * smooth(FILLS, FILLS + 9, t), close = 1 - smooth(50, 90, (float) heart.distanceTo(c.camera()));
        float[] tint = Canvas.mix(AMBER, SUN_WHITE, .35F * past);
        Radiance.star(c, heart, 1.05F * swell + 4.7F * grows, 1, .75F + .25F * past, .2F, .3F);
        Radiance.corona(c, heart, null, .95F * swell + 4.6F * grows, 3.6F * swell + 4.5F * grows, tint, .7F * beat, .8F, 1, .4F);
        Radiance.glow(c, heart, 5.5F * swell, tint, (.3F + .22F * past) * beat, .06F, .45F, .9F);
        Radiance.lamp(c, heart, 17, tint, (1.15F + .9F * past) * beat * dims, true, 0, .2F);
        // Up into the mirror it hangs under, and out of the doorway onto the balcony.
        Radiance.column(c, heart.add(0, 1, 0), at(s, new Vec3(20.5, 44, 54.5)), .7F, 1.5F, .55F * beat, .2F, tint, .7F, .2F);
        if (close > 0 && t < 0) gap(c, s, DOOR_Z0, close * (.7F + .5F * past), tint);
        // An alarm lamp nobody is there to answer.
        if (past > 0 && dims > .9F) {
            float turn = Math.max(0, Mth.sin(clock * Mth.TWO_PI / 31));
            Radiance.lamp(c, at(s, new Vec3(11, 36.6, 54.5)), 7, ALARM, 1.1F * turn * past, true, 0, .6F);
            Radiance.lamp(c, at(s, new Vec3(23.5, 36, 57.4)), 7, ALARM, .9F * turn * past, false, 0, .8F);
        }
    }
    /** How far the reactor's light has come out of its cage at {@code t}, 0 to 1: at 1 it is all there is in the room. */
    private static float grown(float t) { return t < FILLS || t >= STRIKES_IT ? 0 : (float) Math.pow(unit((t - FILLS) / (WHITE - 4 - FILLS)), .8); }
    /** Whether it is only seen through the window: nothing of it may light the iron on this side. */
    private static boolean through(float t) { return t >= SHADOW - 6 && t < STRIKES_IT; }
    /** The light out of what is still open of the doorway, from {@code edge} to its far side. */
    private static void gap(Canvas c, Site s, double edge, float power, float[] tint) {
        double wide = DOOR_Z1 - edge, mid = (DOOR_Z1 + edge) / 2;
        if (wide < .02 || power <= .01F) return;
        float k = (float) Math.min(1, wide / 1.4);
        for (int i = 0; i < 2; i++) {
            double y = i == 0 ? 35.8 : 34.4;
            Vec3 from = at(s, new Vec3(13.9, y, mid)), to = at(s, new Vec3(7.4, y - 1.7, mid - .1));
            // (A shaft is a sheet turned to the eye: with the lens standing in it, all there is to see is the sheet's edge across the picture.)
            float clear = smooth(1, 2.4F, (float) off(c.camera(), from, to));
            Radiance.shaft(c, from, to, (float) wide * .5F, (float) wide * .75F + .2F, tint, .5F * power * Math.min(1, k + .25F) * clear, 3, .75F, i * 2.3F + .4F);
        }
        Radiance.lamp(c, at(s, new Vec3(12.5, 35, mid)), 7.5F, tint, 1.15F * power * k, true, 0, .4F);
    }

    /** How far {@code eye} is from the line between two places. */
    private static double off(Vec3 eye, Vec3 from, Vec3 to) {
        Vec3 way = to.subtract(from);
        return eye.distanceTo(from.add(way.scale(Mth.clamp(eye.subtract(from).dot(way) / way.lengthSqr(), 0, 1))));
    }

    // =====================================================================================================
    // Somebody's shadow
    // =====================================================================================================

    /** Her body: a line from one point to another, and how thick at each end. In blocks, x across, y up from the middle of the table. */
    private static final float[][] BODY = {{0, 1.2F, .02F, 1.06F, .23F, .25F}, {0, .9F, 0, .74F, .1F, .1F}, {-.27F, .68F, .27F, .68F, .12F, .12F}, {0, .58F, 0, -.1F, .26F, .23F}, {0, -.1F, 0, -.6F, .26F, .35F},
            {-.14F, -.6F, -.17F, -1.5F, .12F, .085F}, {.15F, -.6F, .18F, -1.5F, .12F, .085F}, {-.35F, .64F, -.47F, .12F, .1F, .08F}, {-.47F, .12F, -.43F, -.36F, .08F, .06F}, {-.09F, .78F, -.17F, .02F, .085F, .06F},
            {.35F, .64F, .63F, .24F, .1F, .08F}, {.63F, .24F, .67F, .84F, .08F, .055F}},
            /* The hand is flat against the glass, so there is no blur in it: palm, four fingers, thumb. */
            HAND = {{.67F, .84F, .675F, 1.0F, .05F, .095F}, {.605F, 1.04F, .575F, 1.23F, .026F, .021F}, {.65F, 1.07F, .64F, 1.285F, .027F, .022F}, {.7F, 1.07F, .71F, 1.275F, .027F, .022F}, {.745F, 1.04F, .775F, 1.21F, .024F, .02F},
                    {.6F, .94F, .5F, 1.03F, .03F, .022F}};

    private static void shadow(Canvas c, Site s, float clock) {
        if (!c.soft()) return;
        // It breathes; and now and then it shifts its weight.
        float breath = 1 + .012F * Mth.sin(clock * .11F), lean = .035F * Mth.sin(clock * .021F);
        cast(c, s, BODY, -.95F, -1.85F, 1.05F, 1.65F, .055F, .1F, breath, lean);
        cast(c, s, HAND, .44F, .74F, .86F, 1.36F, .014F, .02F, 1, 0);
    }
    /** One sheet of it, so that no part of her is darker for another lying over it. */
    private static void cast(Canvas c, Site s, float[][] parts, float x0, float y0, float x1, float y1, float cell, float blur, float breath, float lean) {
        int w = Mth.ceil((x1 - x0) / cell), h = Mth.ceil((y1 - y0) / cell);
        float[] last = null;
        Vec3[] lastAt = null;
        for (int j = 0; j <= h; j++) {
            float[] a = new float[w + 1];
            Vec3[] p = new Vec3[w + 1];
            float y = y0 + j * cell;
            for (int i = 0; i <= w; i++) {
                float x = x0 + i * cell, near = 9, bx = (x - lean * (y + 1.5F) / 3) / breath;
                for (float[] q : parts) near = Math.min(near, off(q, bx, y));
                // The light eats into the edges of her: she is a long way up it.
                a[i] = .86F * smooth(blur, -blur * .8F, near);
                p[i] = at(s, TABLE.add(x * 1.25, .012, -y * 1.25 - .15));
            }
            if (last != null) for (int i = 0; i < w; i++) {
                if (a[i] + a[i + 1] + last[i] + last[i + 1] < .01F) continue;
                c.tri(lastAt[i], lastAt[i + 1], p[i + 1], DARK, last[i], last[i + 1], a[i + 1]);
                c.tri(lastAt[i], p[i + 1], p[i], DARK, last[i], a[i + 1], a[i]);
            }
            last = a; lastAt = p;
        }
    }
    /** How far outside one part of her a point is (inside, less than 0). */
    private static float off(float[] q, float x, float y) {
        float dx = q[2] - q[0], dy = q[3] - q[1], k = Mth.clamp(((x - q[0]) * dx + (y - q[1]) * dy) / Math.max(1e-6F, dx * dx + dy * dy), 0, 1), ox = x - q[0] - dx * k, oy = y - q[1] - dy * k;
        return Mth.sqrt(ox * ox + oy * oy) - Mth.lerp(k, q[4], q[5]);
    }

    // =====================================================================================================
    // A lamp goes
    // =====================================================================================================

    /** The tick of it that the glass goes on ({@code LastRun.FLARES}). */
    private static final float GOES_AT = 9;

    private static void lamp(Canvas c, Active a, float t) {
        Vec3 at = a.origin();
        float big = a.scale(), swells = smooth(0, GOES_AT, t), flash = t < GOES_AT ? 0 : 1 - smooth(GOES_AT, GOES_AT + 6, t);
        float[] tint = a.seed() == 0 ? COOL : AMBER;
        if (t < GOES_AT + 6) {
            float buzz = t < GOES_AT ? .75F + .25F * Mth.sin(t * 5.1F) : 1;
            Radiance.lamp(c, at, 5 + 4 * swells + 3 * flash, tint, (t < GOES_AT ? .5F + 1.3F * swells * swells : 2.2F * flash) * buzz, true, 0, hash(a.seed(), 2));
            Radiance.glow(c, at, (.5F + .55F * swells + .9F * flash) * big, tint, (t < GOES_AT ? .7F * swells : flash) * buzz, .4F, .35F, .6F);
        }
        float since = t - GOES_AT;
        if (since < 0) return;
        // Bits of it, still hot, falling.
        if (c.glow() && since < 16) for (int i = 0; i < 16; i++) {
            double turn = Mth.TWO_PI * hash(i, a.seed() + 3), speed = (.07 + .16 * hash(i, 5)) * (1 - since * .02), up = .04 + .15 * hash(i, 6);
            Vec3 way = new Vec3(Math.cos(turn) * speed, up, Math.sin(turn) * speed), now = at.add(way.scale(since)).add(0, -.017 * since * since, 0), was = at.add(way.scale(Math.max(0, since - 1.3))).add(0, -.017 * Math.max(0, since - 1.3) * Math.max(0, since - 1.3), 0);
            c.line(was, now, .03F, Canvas.mix(tint, EMBER, unit(since / 10)), 0, 1 - since / 16);
        }
        if (c.soft()) for (int i = 0; i < 4; i++) {
            float r = (.12F + .02F * since) * (.8F + .5F * hash(i, 8)) * big, alpha = .4F * unit(since / 3) * (1 - smooth(8, 30, since));
            if (alpha > .01F) c.cloud(at.add((hash(i, 9) - .5) * .4, .1 + .018 * since * (1 + hash(i, 10)), (hash(i, 11) - .5) * .4), r, r, r, i, i + since * .02F, alpha, Shades.smoke(c, SOOT, 0));
        }
    }

    // =====================================================================================================
    // The iron door
    // =====================================================================================================

    private static void door(Canvas c, Site s, float t) {
        if (t < 0) return;
        for (int part : new int[] {RUNS_IN, SHIELDS, LENDS}) if (DoorFilm.person(part) != null) BodyTrace.follow(DoorFilm.person(part));
        // (It is nowhere in the world while it moves; and once it is hit, this is drawn in front of what the world still has there.)
        // (And for a moment after, until this machine has the world's own door built.)
        if (t >= MOVES - 1 && t < SHUT + 9 || t >= STRIKES_IT && t < SET + 9) leaf(c, s, t);
        float[] tint = Canvas.mix(AMBER, SUN_WHITE, .4F);
        if (t < SHUT) gap(c, s, edge(t), 1.25F, tint);
        else if (t < STRIKES_IT) {
            // All that comes out of there now comes through one small window.
            Vec3 from = at(s, WINDOW.add(-.4, .1, 0)), to = at(s, new Vec3(8.6, 33.9, 54.5));
            float clear = smooth(.25F, 1.4F, (float) off(c.camera(), from, to));
            if (!through(t)) Radiance.shaft(c, from, to, .13F, .5F, tint, (.75F + .25F * smooth(FILLS, WHITE, t)) * clear, 2, .6F, .3F);
            Radiance.lamp(c, at(s, WINDOW.add(-1.1, 0, 0)), 4.5F, tint, through(t) ? .35F + .5F * smooth(SHADOW, WHITE, t) : .8F + 1.6F * smooth(JOINED, WHITE, t), true, 0, .7F);
        }
        if (t >= GATHERS && t < STRIKES_IT) thrown(c, s, t);
        Entity runner = DoorFilm.person(RUNS_IN);
        if (runner != null && DoorFilm.lit()) { drowns(c, runner, t - DROWNS); drowns(c, runner, t - DIMS); }
        if (t >= FILLS && t < SPENT) fills(c, s, t);
        // (With the lens at the window it would be a wash of colour over the whole of the picture.)
        if (t >= CURTAINS && t < CLOSES + 14 && !through(t)) field(c, s, t);
        if (t >= STRIKES_IT) held(c, s, t);
    }

    /** The door while it moves, and while it gives: twelve cells of iron, each as its own model has it ({@code tools/generate-noon-ironwork.py}). */
    private static void leaf(Canvas c, Site s, float t) {
        if (!c.solid()) return;
        double gone = 3 * shuts(t), judder = t < MOVES + 3 ? .02 * Mth.sin(t * 4) : 0, out = bows(t);
        float turn = (float) Math.atan(out), wide = .5F / Mth.cos(turn);
        for (int col = 0; col < NoonIronworkBlock.WIDE; col++) for (int row = 0; row < NoonIronworkBlock.HIGH; row++) {
            // The middle of it is pushed straight out; each side hangs from its outer edge, and turns with it.
            Vec3 at = new Vec3(14.5 + judder - (col == 1 ? out : 0), 33.5 + row, 52.5 - col + gone);
            float yaw = 0;
            if (out > 0 && col != 1) {
                int way = col == 0 ? -1 : 1;
                yaw = way * turn;
                at = new Vec3(14 + wide * Mth.cos(yaw) - way * wide * Mth.sin(yaw), at.y, (col == 0 ? 56 : 53) + wide * Mth.sin(yaw) + way * wide * Mth.cos(yaw));
            }
            float half = yaw == 0 ? .5F : wide;
            c.block((t < BLASTS ? NoonIronworkBlock.leaf(Direction.WEST, col, row) : NoonIronworkBlock.marked(Direction.WEST, col, row)).rotate(s.turn()), at(s, at), half, .5F, half, yaw, 0, 0);
        }
    }

    /** The runner's light, torn off them at the doorway: it streams back out of the room and is gone. */
    private static void drowns(Canvas c, Entity runner, float since) {
        if (since < 0 || since > 20) return;
        Vec3 feet = runner.getPosition(c.partial()), back = Vec3.directionFromRotation(0, runner.getViewYRot(c.partial())).scale(-1);
        float k = 1 - smooth(4, 20, since), long_ = .4F + 2.2F * easeOut(since / 12);
        for (int i = 0; i < 7; i++) {
            Vec3 from = feet.add(0, .25 + 1.5 * hash(i, 4), 0).add((hash(i, 5) - .5) * .5, 0, (hash(i, 6) - .5) * .5);
            Vec3[] line = new Vec3[9];
            float[] w = new float[9], a = new float[9];
            for (int j = 0; j < 9; j++) {
                float u = j / 8F;
                line[j] = from.add(back.scale(.15 * since * .3 + long_ * u)).add(0, .3 * u * Mth.sin(since * .4F + i + u * 5), 0);
                w[j] = .09F * (1 - .6F * u);
                a[j] = .9F * k * unit(u * 6) * (1 - u);
            }
            Radiance.plasma(c, line, w, a, EMBER, .5F, .4F, i * 1.3F);
        }
        Radiance.lamp(c, feet.add(0, 1.1, 0), 5, EMBER, 1.2F * k, true, 0, .3F);
    }

    // ---- all the sun one of them has, thrown at it

    /** Gathered between their hands; out at the door in one beam that breaks on the iron and runs off over it; and a patch of it red hot, and then only black. */
    private static void thrown(Canvas c, Site s, float t) {
        Vec3 on = at(s, MARK), out = at(s, MARK.add(-1, 0, 0)).subtract(on);
        float clock = clock(c), since = t - BLASTS - 1;
        if (t < FADES + 3) {
            BodyTrace.Limbs l = BodyTrace.of(DoorFilm.person(LENDS));
            Vec3 from = l == null ? at(s, mark(LENDS, true, t).add(.75, 1.35, -.1)) : l.hand[0].lerp(l.hand[1], .5);
            from = from.add(on.subtract(from).normalize().scale(.24));
            float fills = smooth(GATHERS + 2, BLASTS - 3, t), beam = smooth(BLASTS - .5F, BLASTS + 1, t) * (1 - smooth(FADES - 6, FADES + 2, t)), first = 1 - smooth(BLASTS, BLASTS + 8, t);
            SunbornShapes.sunlet(c, from, .05F + .16F * fills + .1F * beam, t < BLASTS ? smooth(GATHERS, GATHERS + 8, t) : beam, 1, 4, 27);
            Radiance.lamp(c, from, 5 + 6 * fills, GOLD, (.5F + 1.5F * fills) * (t < BLASTS ? 1 : beam), true, 0, .2F);
            // It comes to them from every side, faster and faster.
            if (t < BLASTS + 1) for (int i = 0; i < 16; i++) {
                float life = 9 + 5 * hash(i, 21), u = Mth.positiveModulo((t - GATHERS) / life + hash(i, 22), 1);
                if ((t - GATHERS) / life + hash(i, 22) < 1 && u < hash(i, 22) + .02F) continue;
                Vec3 far = new Vec3(hash(i, 23) - .5, .75 * hash(i, 24) - .2, hash(i, 25) - .5).normalize().scale(1.5 + .9 * hash(i, 26));
                Vec3[] line = new Vec3[8];
                float[] w = new float[8], a = new float[8];
                for (int j = 0; j < 8; j++) {
                    float at = Mth.clamp(u * u + .16F * j / 7F * (1 - u), 0, 1), turn = 1.9F * (1 - at);
                    line[j] = from.add(far.scale(1 - at).yRot(turn));
                    w[j] = .035F + .05F * fills;
                    a[j] = .9F * unit(j * .5F) * unit(u * 5) * (1 - .4F * u) * smooth(GATHERS, GATHERS + 6, t);
                }
                Radiance.plasma(c, line, w, a, GOLD, .3F, .8F, i * 1.1F);
            }
            if (beam > .01F) {
                SunbornShapes.shaft(c, from, on, .3F + .16F * first, beam, smooth(BLASTS - .5F, BLASTS + 1.5F, t), 1.4F, GOLD);
                Radiance.corona(c, from, null, .28F, 2.4F, GOLD, beam, 1, 1, .5F);
                SunbornShapes.burning(c, on, out, (1.5F + .7F * first) * beam, smooth(BLASTS, BLASTS + 2, t));      // (It draws in as it goes out: a fading ball is a glass one.)
                Radiance.glow(c, on.add(out.scale(.4)), 2.2F + 2.4F * first, SUN_WHITE, (.35F + .65F * first) * beam, .5F, .6F, .3F);
                Radiance.lamp(c, on.add(out.scale(1.1)), 13, GOLD, (2.2F + 2 * first) * beam * (.9F + .1F * Mth.sin(clock * 2.1F)), true, .3F, .5F);
                // What the iron won't take runs off over the face of it, every way there is.
                for (int i = 0; i < 18; i++) {
                    float round = Mth.TWO_PI * (i + .6F * hash(i, 31)) / 18, flare = .45F + .55F * Mth.sin(clock * (.7F + .6F * hash(i, 32)) + i * 2.1F), reach = (.7F + 1.5F * hash(i, 33)) * (.6F + .4F * flare) * smooth(BLASTS + .5F, BLASTS + 4, t);
                    Vec3[] line = new Vec3[9];
                    float[] w = new float[9], a = new float[9];
                    for (int j = 0; j < 9; j++) {
                        float u = j / 8F, bend = round + .35F * u * Mth.sin(clock * .5F + i);
                        // (Along the door as far as it goes, and lifting off it.)
                        line[j] = at(s, MARK.add(-.05 - .55 * u * u, reach * u * Math.sin(bend), reach * u * Math.cos(bend)));
                        w[j] = .17F * (1 - .6F * u);
                        a[j] = beam * (.5F + .5F * flare) * (1 - u);
                    }
                    Radiance.plasma(c, line, w, a, i % 3 == 0 ? SUN_WHITE : GOLD, .6F, .7F, i * 1.7F);
                }
            }
            for (int i = 0; i < 4; i++) {
                float age = since - i * 6.5F;
                if (age >= 0 && since < FADES - BLASTS + 18) SunbornShapes.spray(c, on.add(out.scale(.1)), out, 15, age, 22, .22F, .035F, 41 + i * 7);
            }
        }
        // Then it is over, and the door is as it was, but for that.
        float hot = since < 0 ? 0 : t < FADES ? smooth(BLASTS, BLASTS + 7, t) : (float) Math.exp((FADES - t) / 21F);
        if (hot > .02F && c.glow()) for (int i = 0; i < 48; i++) for (int j = 0; j < 64; j++) {
            double z = 56 - 3 * (i + .5) / 48, y = 33 + 4 * (j + .5) / 64, off = Math.hypot(z - MARK.z, y - MARK.y) / .72;
            if (off > 1.1) continue;
            float k = Mth.clamp(hot * (1.2F - (float) off) + .22F * hot * (hash(i * 67 + j, 5) - .5F), 0, 1), a = Math.min(1, .2F + .9F * k) * unit(k * 7);
            if (a <= .02F || k <= .02F) continue;
            float[] col = iron(k);
            Vec3 p0 = face(s, i, j, 48, 64, 0), p1 = face(s, i + 1, j, 48, 64, 0), p2 = face(s, i + 1, j + 1, 48, 64, 0), p3 = face(s, i, j + 1, 48, 64, 0);
            c.tri(p0, p1, p2, col, a, a, a);
            c.tri(p0, p2, p3, col, a, a, a);
        }
        if (hot > .03F && t >= FADES) Radiance.lamp(c, on.add(out.scale(.5)), 3.5F, iron(Math.max(.4F, hot)), 1.1F * hot, false, 0, .4F);
        // (Gone by the time anybody is at the window: this near, a wisp is a fog over the lens.)
        wisps(c, s, MARK.add(-.06, 0, 0), .55F, 1.9F, 8, smooth(BLASTS + 8, FADES + 4, t) * (1 - smooth(WINDOW_AT - 26, WINDOW_AT - 6, t)), t, 42);
    }

    // ---- what the two of them hold up

    /** Curtains round everybody, from the floor of the balcony up, until they meet; and then the sun is in them. */
    private static void field(Canvas c, Site s, float t) {
        Vec3 at = at(s, FIELD);
        float clock = clock(c), joins = smooth(CURTAINS, JOINED, t), blue = smooth(BLUE, BLUE + 13, t), shut = 1 - smooth(CLOSES - 6, CLOSES + 12, t), blow = Math.min(1, leaks(t) * 1.6F), strain = 1 - holds(t),
                beat = 1 + .06F * Mth.sin(clock * .5F) + (.14F * blow + .3F * strain) * Mth.sin(clock * 1.9F);
        Vec3 way = at(s, new Vec3(14, 33, 54.5)).subtract(at);
        float toward = (float) Math.atan2(way.z, way.x), r = (float) FIELD_R, front = (float) (TowerGeometry.face(t) / FIELD_R);
        corona(c, at, r, clock, dome().rise(.12F + .88F * joins).alpha((1.05F - .55F * blue) * (1 - .35F * strain) * shut).rays(2.1F).dented(toward, front));
        Radiance.lamp(c, at.add(0, 2, 0), 8, Canvas.mix(GREEN, BeamArt.BLUE_LIGHT, blue), (.8F * joins + .8F * blue) * shut * beat, true, 0, .4F);
        arms(c, blue, joins * shut, t);
        if (blue <= .01F) return;
        // It runs out from under the hand on Aurora's back, up over them and down every side.
        int around = 26, tiers = 4;
        for (int k = 0; k < tiers; k++) {
            float reach = unit(blue * (tiers + 1) - (tiers - 1 - k)), e0 = Mth.HALF_PI * k / tiers, e1 = Mth.HALF_PI * (k + 1.12F) / tiers;
            if (reach <= 0) continue;
            for (int i = 0; i < around; i++) {
                float a = Mth.TWO_PI * (i + .5F * (k & 1)) / around, push = Math.max(0, Mth.cos(a - toward)) * blow, hum = .62F + .38F * Mth.sin(a * 3 + clock * .21F + k * 1.4F) * Mth.sin(a * 5 - clock * .13F);
                float faces = Math.max(0, Mth.cos(a - toward)) * Mth.cos(e0), out = r * .985F * (1 - (1 - front) * faces * faces);
                // As it gives, pieces of it go out, and come back, and go out.
                if (strain > .3F && hash(i * 7 + k, (int) (clock / 2.6F)) < (strain - .3F) * (.5F + .9F * faces)) reach *= .1F;
                Vec3 foot = flat(at, out * Mth.cos(e0), a, Math.max(.02, out * Mth.sin(e0))), top = flat(at, out * Mth.cos(Math.min(e1, 1.55F)), a, out * Mth.sin(Math.min(e1, 1.55F))), along = new Vec3(-Mth.sin(a), 0, Mth.cos(a));
                float half = (float) (Math.PI * out / around) * 1.12F;
                Radiance.panel(c, foot, top, along, half * Mth.cos(e0), half * Mth.cos(Math.min(e1, 1.55F)) + .02F, Canvas.mix(BeamArt.BLUE_LIGHT, BeamArt.PALE_BLUE, .25F + .75F * push), Math.min(1, (.5F + .6F * push) * hum * reach) * (1 - .3F * strain) * shut * beat, 3, .8F, i * .37F + k * 2.1F);
            }
        }
        if (c.glow() && front > .995F) c.shell(at, r * 1.01F, r * 1.01F, r * 1.01F, Mth.HALF_PI, BeamArt.BLUE_LIGHT, .3F * blue * shut * beat, .12F, Canvas.PLAIN, 0);
        // Where it is being hit it burns white.
        if (blow > .01F) for (int i = 0; i < 6; i++) {
            Vec3 hit = at(s, outside(FIELD.add(4, .5 + 2.6 * hash(i, 2), 3.4 * (hash(i, 3) - .5)), t));
            Radiance.glow(c, hit, 1.1F + .5F * Mth.sin(clock * 1.3F + i * 2) + .7F * strain, Canvas.mix(BeamArt.PALE_BLUE, SUN_WHITE, strain), (.4F + .3F * strain) * blow * shut, .4F, .7F, i * .9F);
        }
        // And at the worst of it, it is through: a few tongues of it, this side, in their faces.
        float through = smooth(NEARLY - 24, NEARLY - 6, t) * (1 - smooth(NEARLY + 3, NEARLY + 10, t));
        if (through > .01F) for (int i = 0; i < 7; i++) {
            float flare = smooth(-.2F, .8F, Mth.sin(clock * (.5F + .4F * hash(i, 4)) + i * 2.4F)) * through;
            if (flare <= .02F) continue;
            Vec3 in = outside(FIELD.add(4, .7 + 2.4 * hash(i, 5), 3 * (hash(i, 6) - .5)), t);
            Vec3[] line = new Vec3[9];
            float[] w = new float[9], a = new float[9];
            for (int j = 0; j < 9; j++) {
                float u = j / 8F;
                line[j] = at(s, in.add(.25 - (1 + .7 * hash(i, 7)) * flare * u, .28 * u * Math.sin(u * 4 + clock * .6 + i), .3 * u * Math.sin(u * 5 + clock * .9 + i * 2)));
                w[j] = .2F * (1 - .7F * u);
                a[j] = flare * unit(u * 8) * (1 - u);
            }
            Radiance.plasma(c, line, w, a, GOLD, .7F, .6F, i * 1.7F);
        }
    }
    /** {@code p}, in the drawing, put out on the face of the field if it is inside it. */
    private static Vec3 outside(Vec3 p, float t) {
        Vec3 off = p.subtract(FIELD);
        double far = Math.max(1e-3, off.length()), faces = Math.max(0, off.x / far), stands = FIELD_R * 1.03 * (1 - (1 - TowerGeometry.face(t) / FIELD_R) * faces * faces);
        return far >= stands ? p : FIELD.add(off.scale(stands / far));
    }
    /** Out of Sunborn's hand into Aurora's back, and out along both of the arms that hold it up. */
    private static void arms(Canvas c, float blue, float k, float t) {
        Entity holds = DoorFilm.person(SHIELDS), lends = DoorFilm.person(LENDS);
        BodyTrace.Limbs l = BodyTrace.of(holds);
        if (l == null || k <= .01F) return;
        float[] tint = Canvas.mix(GREEN, BeamArt.BLUE_LIGHT, blue);
        for (int side = 0; side < 2; side++) {
            StirArt.wind(c, l.shoulder[side], l.hand[side].add(l.hand[side].subtract(l.shoulder[side]).scale(.12)), .17, 0, 1, 2.2F, clock(c) * .16F, .13F, .8F * k * (1 - .8F * blue), side * 2.1F);
            Radiance.glow(c, l.hand[side], .5F + .25F * blue, tint, .55F * k, .35F, .4F, side + .3F);
            if (blue > .01F) {
                Vec3[] line = StirArt.fine(l.chest, l.shoulder[side], l.elbow[side], l.hand[side]);
                float[] w = new float[line.length], a = new float[line.length];
                for (int i = 0; i < line.length; i++) { w[i] = .13F; a[i] = .9F * blue * k; }
                Radiance.plasma(c, StirArt.skin(c, line), w, a, BeamArt.BLUE_LIGHT, .3F, .6F, side * 3.1F);
            }
        }
        BodyTrace.Limbs m = BodyTrace.of(lends);
        float gives = smooth(JOINED - 2, BLUE, t) * k;
        if (m == null || gives <= .01F) return;
        int hand = m.hand[0].distanceToSqr(l.chest) < m.hand[1].distanceToSqr(l.chest) ? 0 : 1;
        StirArt.gold(c, StirArt.skin(c, StirArt.fine(m.chest, m.shoulder[hand], m.elbow[hand], m.hand[hand])), 1.15F, .17F, gives, 2.2F);
        Radiance.glow(c, m.hand[hand], .75F, Canvas.mix(AMBER, BeamArt.BLUE_LIGHT, blue * .7F), .7F * gives, .4F, .4F, .2F);
    }

    // ---- in the room

    /** A place on the inside of the room's walls: {@code round} (0 to 1) the way round them, {@code up} (0 to 1) the way up. */
    private static Vec3 wall(float round, float up) {
        double x0 = ROOM_X0 + .08, x1 = ROOM_X1 - .08, z0 = ROOM_Z0 + .08, z1 = ROOM_Z1 - .08, w = x1 - x0, d = z1 - z0, way = Mth.positiveModulo(round, 1) * 2 * (w + d), y = Mth.lerp(up, FLOOR + .1, ROOM_TOP - .1);
        return way < w ? new Vec3(x0 + way, y, z0) : way < w + d ? new Vec3(x1, y, z0 + way - w) : way < 2 * w + d ? new Vec3(x1 - (way - w - d), y, z1) : new Vec3(x0, y, z1 - (way - 2 * w - d));
    }
    /** It comes out of its cage, over the ceiling and down the walls, until there is nothing in there but it. */
    private static void fills(Canvas c, Site s, float t) {
        float u0 = unit((t - FILLS) / (WHITE - 4 - FILLS)), k = u0 * (2 - u0), stays = 1 - smooth(NEARLY + 4, SPENT, t), clock = clock(c);
        if (stays <= .01F || c.camera().distanceToSqr(at(s, HEART)) > 40 * 40) return;
        Vec3 heart = at(s, HEART);
        Radiance.lamp(c, at(s, new Vec3(20.5, 36, 54.5)), 15, GOLD, (through(t) ? 0 : t < STRIKES_IT ? .3F + 1.5F * k : 3.4F) * stays, true, 0, .1F);
        // It hangs in the air, thickest round the cage, and there is more of it all the time.
        for (int i = 0; i < 34; i++) {
            Vec3 in = new Vec3(Mth.lerp(hash(i, 1), 15, 26), Mth.lerp(hash(i, 2), 33.6, 41.5), Mth.lerp(hash(i, 3), 50.8, 58.2)).add(.5 * Math.sin(clock * .05 + i), .4 * Math.sin(clock * .07 + i * 2), .5 * Math.sin(clock * .06 + i * 3));
            float off = (float) in.distanceTo(HEART) / 9, own = smooth(off * .7F, off * .7F + .34F, k);
            if (own > .01F) Radiance.glow(c, at(s, in), (1.3F + 1.5F * hash(i, 4)) * (.6F + .6F * own), Canvas.mix(AMBER, SUN_WHITE, own * .8F), (.2F + .3F * k) * own * stays, .12F, .7F, i * .37F);
        }
        // Out of the cage in ropes, up over the ceiling and down the walls to the floor.
        for (int i = 0; i < 11; i++) {
            float grows = smooth(i * .045F, .3F + i * .045F, k);
            if (grows <= .01F) continue;
            float round = i / 11F + .03F * Mth.sin(clock * .04F + i);
            Vec3 top = wall(round, .97F), low = wall(round + .05F * (hash(i, 5) - .5F), .02F), mid = HEART.add(top.subtract(HEART).scale(.5)).add(0, 1.2, 0);
            int n = 20;
            Vec3[] line = new Vec3[n + 1];
            float[] w = new float[n + 1], a = new float[n + 1];
            for (int j = 0; j <= n; j++) {
                float u = j / (float) n * grows;
                Vec3 p = u < .5F ? HEART.lerp(mid, u * 4 < 1 ? u * 4 : 1).lerp(mid.lerp(top, Mth.clamp((u - .2F) / .3F, 0, 1)), Mth.clamp(u * 2, 0, 1)) : top.lerp(low, (u - .5F) * 2);
                line[j] = at(s, p.add(.12 * Math.sin(u * 17 + clock * .4 + i), .1 * Math.sin(u * 13 - clock * .3), .12 * Math.sin(u * 15 + clock * .35 + i * 2)));
                w[j] = .2F + .34F * k;
                a[j] = .95F * stays * unit(j * .7F) * unit((n - j) * .5F);
            }
            Radiance.plasma(c, line, w, a, Canvas.mix(GOLD, SUN_WHITE, .4F * k), .6F, .6F, i * 1.9F);
        }
        // Arcs along the walls, every one of them somewhere else a moment later; and a few that jump to them.
        if (c.glow()) for (int i = 0; i < 26; i++) {
            if (k * 34 < i) break;
            int seed = i * 97 + (int) ((clock + i * 1.7F) / (2.2F + 1.6F * hash(i, 6))) * 31;
            float round = hash(seed, 1), up = .05F + .9F * hash(seed, 2);
            // (Nor any so near the window that it would cross the lens.)
            if (through(t) && wall(round, up).distanceTo(WINDOW) < 3.4) continue;
            Vec3 from = wall(round, up), to = i % 5 == 0 ? HEART.add(0, -.6, 0) : wall(round + .03F + .06F * hash(seed, 3), Mth.clamp(up + .5F * (hash(seed, 4) - .6F), .03F, .97F));
            c.bolt(at(s, from), at(s, to), seed, i % 5 == 0 ? .7F : .3F, .045F + .03F * k, i % 3 == 0 ? SUN_WHITE : GOLD, .85F * stays);
            if (i % 2 == 0) Radiance.glow(c, at(s, from), .55F, GOLD, .5F * stays, .3F, .5F, i * .7F);
        }
        // From outside there is only the window: it takes the edges of whoever stands in it, and then the rest of them.
        float eats = smooth(WHITE - 26, WHITE + 2, t) * stays;
        if (eats > .01F) for (int i = 0; i < 3; i++)
            Radiance.glow(c, at(s, new Vec3(14.62 + .1 * i, 34.63, 54.5)), (.2F + 1.1F * eats) * (1 + .4F * i), i == 0 ? SUN_WHITE : GOLD, eats, .7F, .3F, i * .8F);
        // (Low down behind her as well, where the great round of it doesn't reach.)
        if (through(t)) for (int i = 0; i < 3; i++) Radiance.glow(c, at(s, new Vec3(18.2, 33.9 + .3 * i, 53.2 + 1.3 * i)), 3.4F, SUN_WHITE, .75F, .5F, .5F, i * .6F);
        if (t < STRIKES_IT) Radiance.glow(c, heart, 7 + 6 * k, Canvas.mix(GOLD, SUN_WHITE, k), .5F * k, .3F, .5F, .2F);
    }

    // ---- what the iron holds, and what it can't

    private static void held(Canvas c, Site s, float t) {
        hot(c, s, heat(t), bows(t), t);
        float k = leaks(t), clock = clock(c), first = 1 - smooth(STRIKES_IT, STRIKES_IT + 13, t);
        if (k > .01F) {
            Vec3 door = at(s, new Vec3(13.3, 35, 54.5));
            Radiance.lamp(c, door, 17, GOLD, (2.1F * k + 1.6F * first) * (.88F + .12F * Mth.sin(clock * 2.3F)), true, 0, .5F);
            Radiance.glow(c, door, 3.2F + 1.6F * first, GOLD, .4F * k + .5F * first, .2F, .7F, .4F);
            jets(c, s, t, k, clock);
            around(c, s, t, k, clock);
        }
        breaks(c, s, t);
        smokes(c, s, t);
    }

    /** What iron looks like at {@code k}, from only just red to white. */
    private static float[] iron(float k) {
        return k < .35F ? Canvas.mix(rgb(0x2A0602), rgb(0xA81C08), k / .35F) : k < .62F ? Canvas.mix(rgb(0xA81C08), rgb(0xFF6A1E), (k - .35F) / .27F) : k < .85F ? Canvas.mix(rgb(0xFF6A1E), rgb(0xFFC25E), (k - .62F) / .23F) : Canvas.mix(rgb(0xFFC25E), rgb(0xFFF4DA), Math.min(1, (k - .85F) / .15F));
    }
    /** The door, hot: hottest round the window and down the middle of it, where it was hit. Two of its own pixels to a square of it. */
    private static void hot(Canvas c, Site s, float heat, float bow, float t) {
        if (!c.glow() || heat <= .01F) return;
        int n = 24, m = 32;
        float clock = clock(c), lives = .06F * Mth.sin(clock * .11F) + (t >= 0 && t < SPENT ? .05F * Mth.sin(clock * 1.7F) : 0);
        for (int i = 0; i < n; i++) for (int j = 0; j < m; j++) {
            double z = 56 - 3 * (i + .5) / n, y = 33 + 4 * (j + .5) / m, near = Math.hypot((z - 54.5) / 1.7, (y - 34.9) / 2.5);
            float k = Mth.clamp(heat * (1.12F - .62F * (float) near) + .2F * heat * (hash(i * 41 + j, 5) - .5F) + lives * heat, 0, 1);
            if (k <= .03F) continue;
            float[] col = iron(k);
            float a = Math.min(1, .25F + .85F * k) * unit(k * 8);
            Vec3 p0 = face(s, i, j, n, m, bow), p1 = face(s, i + 1, j, n, m, bow), p2 = face(s, i + 1, j + 1, n, m, bow), p3 = face(s, i, j + 1, n, m, bow);
            c.tri(p0, p1, p2, col, a, a, a);
            c.tri(p0, p2, p3, col, a, a, a);
        }
        Radiance.lamp(c, at(s, new Vec3(12.9, 34.9, 54.5)), 4 + 4 * heat, iron(Math.max(.45F, heat)), 1.3F * heat, true, 0, .3F);
        Radiance.glow(c, at(s, new Vec3(13.7 - bow, 34.9, 54.5)), 2.1F, iron(Math.max(.4F, heat * .8F)), .3F * heat, .1F, .5F, .6F);
    }
    private static Vec3 face(Site s, int i, int j, int n, int m, float bow) {
        double u = 3.0 * i / n, out = bow * Math.min(1, Math.min(u, 3 - u));
        return at(s, new Vec3(13.98 - out, 33 + 4.0 * j / m, 56 - u));
    }

    /** A place on the edge of the doorway, {@code u} (0 to 1) of the way up one side of it, over the top and down the other. */
    private static Vec3 seam(float u) {
        double way = Mth.clamp(u, 0, 1) * 11;
        return way < 4 ? new Vec3(13.95, 33 + way, 53) : way < 7 ? new Vec3(13.95, 37, 53 + way - 4) : new Vec3(13.95, 37 - (way - 7), 56);
    }
    /** Round the edges of it: each finds its own way out, and swings as the iron gives, as far as the field and along it. */
    private static void jets(Canvas c, Site s, float t, float k, float clock) {
        int many = 30, n = 11;
        for (int i = 0; i < many; i++) {
            float at = (i + .7F * hash(i, 1)) / many, flare = .55F + .45F * Mth.sin(clock * (.5F + .5F * hash(i, 2)) + i * 2.1F);
            Vec3 from = seam(at), out = new Vec3(0, from.y - 35, from.z - 54.5).normalize(), aim = new Vec3(-1, 0, 0).add(out.scale(.35 + .5 * hash(i, 3))).add(0, .12 * Math.sin(clock * .8 + i), .12 * Math.sin(clock * .7 + i * 2)).normalize();
            double reach = (1.1 + 3.6 * hash(i, 4) * hash(i, 5) + .8 * k) * k * flare;
            Vec3[] line = new Vec3[n + 1];
            float[] w = new float[n + 1], a = new float[n + 1];
            for (int j = 0; j <= n; j++) {
                float u = j / (float) n;
                line[j] = at(s, outside(from.add(aim.scale(reach * u)).add(0, .5 * u * u * reach * .4, 0), t));
                w[j] = .07F + .26F * u * k;
                a[j] = Math.min(1, 1.2F * k) * unit(j * 1.4F) * (1 - u) * (.6F + .4F * flare);
            }
            Radiance.plasma(c, line, w, a, Canvas.mix(GOLD, i % 3 == 0 ? SUN_WHITE : EMBER, .45F), .6F, .7F, i * 1.3F);
        }
        // The edge of it itself, white all the way round.
        Vec3[] edge = new Vec3[45];
        float[] w = new float[45], a = new float[45];
        for (int j = 0; j < 45; j++) { edge[j] = at(s, seam(j / 44F)); w[j] = .09F + .05F * Mth.sin(clock * 1.9F + j * 1.7F); a[j] = Math.min(1, 1.5F * k); }
        Radiance.plasma(c, edge, w, a, SUN_WHITE, .3F, .8F, .4F);
    }
    /** What would have been all over them, parted by the field and gone past on every side. */
    private static void around(Canvas c, Site s, float t, float k, float clock) {
        int lines = 30, n = 18;
        for (int i = 0; i < lines; i++) {
            float u0 = (i + .6F * hash(i, 1)) / lines, head = (clock * (.05F + .035F * hash(i, 2)) + hash(i, 3)) % 1, own = smooth(hash(i, 8) * .8F, hash(i, 8) * .8F + .25F, k * 1.1F);
            if (own <= .01F) continue;
            Vec3 from = seam(u0), side = new Vec3(0, Math.max(.05, from.y - 33.6), (from.z - 54.5) * 1.6).normalize();
            Vec3[] line = new Vec3[n + 1];
            float[] w = new float[n + 1], a = new float[n + 1];
            for (int j = 0; j <= n; j++) {
                float u = j / (float) n, bend = .5F + 1.9F * u;
                // Out of the edge of the door, over the face of the field, round its side, and straight on behind.
                double r = FIELD_R * (1.05 + .05 * Math.sin(u * 9 + i + clock * .7)), x = bend < Mth.HALF_PI ? r * Math.cos(bend) : -(bend - Mth.HALF_PI) * r * 2.4;
                Vec3 p = FIELD.add(x, 0, 0).add(side.scale(r * Math.sin(Math.min(bend, Mth.HALF_PI)) + Math.max(0, bend - Mth.HALF_PI) * .9));
                line[j] = at(s, from.lerp(outside(p, t), smooth(0, .22F, u)));
                w[j] = .1F + (.2F + .3F * k) * u;
                a[j] = .85F * own * unit(u * 9) * unit((1 - u) * 5) * (.3F + .7F * (1 - unit(Mth.positiveModulo(head - u, 1) * 2.2F)));
            }
            Radiance.plasma(c, line, w, a, Canvas.mix(GOLD, i % 3 == 0 ? SUN_WHITE : EMBER, .5F), .7F, .5F, i * 1.9F);
        }
    }

    /** Where the light finds a way through the walls of the room under it: along one of them, over the ceiling. From, to, and which way the wall faces (0: along x, 1: up and down, 2: along z). */
    private static final double[][] INNER = {{17.03, 30.9, 52.1, 17.03, 27.3, 54.7, 0, 1}, {17.03, 30.9, 56.4, 17.03, 28.1, 53.3, 0, 1}, {18.3, 30.9, 51.03, 21, 27.4, 51.03, 2, 1}, {22.7, 30.9, 51.03, 20.7, 28, 51.03, 2, 1},
            {17.6, 30.96, 55.6, 21.6, 30.96, 51.4, 1, -1}, {23.4, 30.96, 56.3, 18.8, 30.96, 53.2, 1, -1}, {23.97, 30.9, 51.8, 23.97, 27.5, 55, 0, -1}},
            /* And down the outside of the tower, where its drawing has cracks (tools/generate-outposts.py, burnt). */
            OUTER = {{15.95, 31.9, 53.5, 15.95, 21, 56.5, 0, -1}, {15.95, 31.4, 56.5, 15.95, 19.8, 52.6, 0, -1}, {12.95, 43.6, 56.5, 12.95, 34, 58.8, 0, -1}, {12.95, 38.9, 51.6, 12.95, 32.4, 49.8, 0, -1},
                    {17.5, 43.6, 60.05, 20.2, 34.6, 60.05, 2, 1}, {18.5, 31.5, 59.05, 22, 18.6, 59.05, 2, 1}, {23.5, 38.8, 60.05, 21.1, 32.4, 60.05, 2, 1}, {18.5, 43.6, 48.95, 16.2, 36, 48.95, 2, -1}, {22.5, 31.5, 49.95, 19, 19.8, 49.95, 2, -1}},
            /* The glass and the slits: the middle, half how wide, and which way out. */
            GLASS = {{12.9, 40.5, 51, .8, 0, -1}, {12.9, 40.5, 54.5, 1.3, 0, -1}, {12.9, 40.5, 58, .8, 0, -1}, {15.5, 40.5, 48.9, 1.3, 2, -1}, {20.5, 40.5, 48.9, 2.2, 2, -1}, {25.5, 40.5, 48.9, 1.3, 2, -1}, {15.5, 40.5, 60.1, 1.3, 2, 1}, {20.5, 40.5, 60.1, 2.2, 2, 1},
                    {25.5, 40.5, 60.1, 1.3, 2, 1}, {15.9, 22.5, 54.5, .5, 0, -1}, {15.9, 29, 54.5, .5, 0, -1}, {20.5, 22.5, 49.9, .5, 2, -1}, {20.5, 29, 49.9, .5, 2, -1}, {20.5, 22.9, 59.1, .5, 2, 1}};
    private static Vec3 faces(double[] q, int at) { return new Vec3(q[at] == 0 ? q[at + 1] : 0, q[at] == 1 ? q[at + 1] : 0, q[at] == 2 ? q[at + 1] : 0); }

    /** The rest of the tower: light in every crack and every slit of it, and the dust shaken off it. */
    private static void breaks(Canvas c, Site s, float t) {
        float over = 1 - smooth(NEARLY + 6, SPENT + 2, t), clock = clock(c), shakes = .8F + .2F * Mth.sin(clock * 2.1F);
        if (over > .01F && t > QUAKES - 6) {
            for (int i = 0; i < INNER.length; i++) crack(c, s, INNER[i], smooth(QUAKES + 2 + i * 3, QUAKES + 13 + i * 3, t), over * shakes, i);
            for (int i = 0; i < OUTER.length; i++) crack(c, s, OUTER[i], smooth(YARD - 8 + i * 2, YARD + 12 + i * 2, t), over * shakes, i + 20);
        }
        float blazes = smooth(STRIKES_IT, STRIKES_IT + 6, t) * over * shakes;
        if (blazes > .01F && t > QUAKES - 8) {
            for (int i = 0; i < GLASS.length; i++) {
                double[] q = GLASS[i];
                Vec3 from = new Vec3(q[0], q[1], q[2]), way = faces(q, 4);
                Radiance.shaft(c, at(s, from), at(s, from.add(way.scale(5.5 + 4 * hash(i, 1))).add(0, -.6 + 1.4 * hash(i, 2), 0)), (float) q[3], (float) q[3] * 1.8F, GOLD, .6F * blazes, 3, .7F, i * 1.1F);
                Radiance.glow(c, at(s, from.add(way.scale(.3))), (float) q[3] * 1.5F + .5F, GOLD, .55F * blazes, .4F, .5F, i * .6F);
            }
            // And what the mirror takes, it throws straight up.
            Radiance.column(c, at(s, new Vec3(20.5, 43.5, 54.5)), at(s, new Vec3(20.5, 74, 54.5)), 1.1F, 2.6F, .85F * blazes, 0, GOLD, .8F, .3F);
            Radiance.lamp(c, at(s, new Vec3(20.5, 29, 53.5)), 9, GOLD, 1.5F * blazes, false, 0, .8F);
        }
        // Dust, in there and down the outside.
        if (!c.soft() || t < QUAKES || t > LEAKS + 30) return;
        for (int i = 0; i < 26; i++) {
            float own = t - QUAKES - 2 - 60 * hash(i, 11);
            if (own <= 0 || own > 34) continue;
            boolean in = i < 12;
            Vec3 at = in ? new Vec3(Mth.lerp(hash(i, 12), 17.4, 23.6), 30.8 - .006 * own * own, Mth.lerp(hash(i, 13), 51.4, 56)) : new Vec3(hash(i, 14) < .5 ? 12.6 : Mth.lerp(hash(i, 12), 14, 27), 43 - 14 * hash(i, 15) - .009 * own * own, hash(i, 14) < .5 ? Mth.lerp(hash(i, 13), 50, 59) : hash(i, 16) < .5 ? 48.6 : 60.4);
            float r = (in ? .14F : .5F) * (1 + own * .05F);
            c.cloud(at(s, at), r, r * .8F, r, i, i + own * .03F, (in ? .4F : .5F) * unit(own / 4) * (1 - smooth(18, 34, own)), Shades.smoke(c, PALE_SMOKE, .1F));
        }
    }
    /** One crack with the light behind it, {@code k} of the way open. */
    private static void crack(Canvas c, Site s, double[] q, float k, float power, int seed) {
        if (k <= .01F) return;
        Vec3 from = new Vec3(q[0], q[1], q[2]), to = new Vec3(q[3], q[4], q[5]), way = faces(q, 6), across = way.cross(to.subtract(from)).normalize();
        if (at(s, from).distanceToSqr(c.camera()) > 60 * 60) return;
        int n = Math.max(7, (int) (from.distanceTo(to) * 1.6)), now = Math.max(1, Mth.ceil(n * k));
        double jag = Math.min(.5, .1 * from.distanceTo(to));
        Vec3[] line = new Vec3[now + 1];
        float[] w = new float[now + 1], a = new float[now + 1];
        for (int j = 0; j <= now; j++) {
            float u = Math.min(j / (float) n, k);
            line[j] = at(s, from.lerp(to, u).add(across.scale(j == 0 ? 0 : jag * (hash(seed, j + 2) - .5) * 2)));
            w[j] = .1F + .05F * hash(seed, j + 40);
            a[j] = power * unit((now - j) * .8F + .25F);
        }
        Radiance.plasma(c, line, w, a, GOLD, .25F, .9F, seed * .7F);
        for (int j = 1; j < now; j += 2) Radiance.shaft(c, line[j], line[j].add(at(s, way).subtract(at(s, Vec3.ZERO)).scale(1.3 + 1.6 * hash(seed, j + 60))).add(0, -.25, 0), .1F, .42F, GOLD, .5F * power, 2, .8F, seed + j * .3F);
    }

    /** Smoke out of the top of the door, and nothing else. */
    /**
     * Smoke off hot iron: {@code n} thin threads that curl as they go up, wider and fainter all the way, from along {@code wide}
     * blocks of it. (Threads, not puffs: a small puff over a glowing thing is a ball of coloured glass.)
     */
    private static void wisps(Canvas c, Site s, Vec3 from, float wide, float high, int n, float k, float t, int seed) {
        if (!c.soft() || k <= .01F) return;
        for (int i = 0; i < n; i++) {
            int m = 14;
            float life = 70 + 50 * hash(seed, i), at = (t / life + hash(seed + 1, i)) % 1, z = wide * (hash(seed + 2, i) - .5F), tall = high * (.55F + .45F * hash(seed + 3, i));
            Vec3[] line = new Vec3[m + 1];
            float[] w = new float[m + 1], al = new float[m + 1];
            for (int j = 0; j <= m; j++) {
                float u = j / (float) m, up = (at * 1.5F - .5F + .5F * u), climb = Math.max(0, up), curl = (.05F + .24F * climb);
                line[j] = at(s, from.add(-.05 - .35 * climb, tall * climb, z + curl * Mth.sin(climb * 7 + i * 1.7F + t * .02F)));
                w[j] = .035F + .15F * climb;
                al[j] = .3F * k * Mth.sin(Mth.PI * u) * (1 - Math.min(1, climb)) * unit(climb * 9);
            }
            c.ribbon(line, w, PALE_SMOKE, al);
        }
    }
    private static void smokes(Canvas c, Site s, float t) {
        float k = smooth(SPENT - 6, SPENT + 20, t);
        if (!c.soft() || k <= .01F) return;
        wisps(c, s, new Vec3(13.7, 36.8, 54.5), 2.4F, 3.6F, 11, k, t, 12);
    }
    /** The door as it is until they have gone from there: hot, still, and a little smoke off it. */
    private static void cools(Canvas c, Site s) {
        hot(c, s, heat(DOOR_END), BOWED, -1);
        smokes(c, s, DOOR_END + clock(c) % 100000);
    }

    private static float smooth(float from, float to, float v) { return Canvas.smooth(from, to, v); }
}

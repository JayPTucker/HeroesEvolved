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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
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
 *   gap, the curtains that join over them and turn blue, and the blast breaking round it.</li>
 * </ul>
 * Palette: the reactor's amber, white at its heart; Aurora's green and violet; the two powers' blue ({@link BeamArt}); fire and soot.
 */
@EventBusSubscriber(modid = com.jayptucker.heroesevolved.HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class TowerArt {
    private static final float[] AMBER = rgb(0xFFB648), SUN_WHITE = rgb(0xFFF0CC), ALARM = rgb(0xFF3A22), EMBER = rgb(0xFF6A3C), SOOT = rgb(0x4A443E), PALE_SMOKE = rgb(0x9A948C), DARK = rgb(0x1A0D05), COOL = rgb(0xE8F2FF);
    private static final double FAR = 150;
    /** What the tower's head was made of, thrown about once it goes. */
    private static final BlockState[] BITS = {Blocks.CUT_SANDSTONE.defaultBlockState(), Blocks.SMOOTH_SANDSTONE.defaultBlockState(), Blocks.YELLOW_STAINED_GLASS.defaultBlockState(), Blocks.IRON_BLOCK.defaultBlockState(),
            Blocks.COPPER_BLOCK.defaultBlockState(), Blocks.POLISHED_ANDESITE.defaultBlockState(), Blocks.WAXED_EXPOSED_COPPER.defaultBlockState()};

    private static NoonLightPayload light = NoonLightPayload.NONE;

    private TowerArt() {}

    public static void told(NoonLightPayload p) { light = p; }
    @SubscribeEvent public static void left(ClientPlayerNetworkEvent.LoggingOut event) { light = NoonLightPayload.NONE; }

    static boolean live() { return light.stage() != NoonLightPayload.OUT || HallFilm.site() != null || DoorFilm.site() != null; }

    static void drawLive(Canvas c) {
        Site door = DoorFilm.site(), hall = HallFilm.site(), s = door != null ? door : hall != null ? hall : light.stage() == NoonLightPayload.OUT ? null : TowerGeometry.site(light.origin(), light.turn());
        if (s == null || s.point(20.5, 20, 31).distanceToSqr(c.camera()) > FAR * FAR) return;
        float t = door == null ? -1 : DoorFilm.clock(c.partial());
        int stage = door != null ? NoonLightPayload.PAST : hall != null ? NoonLightPayload.SHINES : light.stage();
        if (t < WHITE + 2) shines(c, s, stage, t);
        if (door != null) door(c, s, t);
    }
    static void draw(Canvas c, Active a, float t) { lamp(c, a, t); }

    private static Vec3 at(Site s, Vec3 in) { return s.point(in.x, in.y, in.z); }

    // =====================================================================================================
    // The light
    // =====================================================================================================

    private static void shines(Canvas c, Site s, int stage, float t) {
        float clock = clock(c), past = stage == NoonLightPayload.PAST ? 1 : 0, runs = stage >= NoonLightPayload.RUNS ? 1 : 0;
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
        float clock = clock(c), swell = 1 + .3F * past * (.5F + .5F * Mth.sin(clock * .4F)) + (t < 0 ? 0 : .5F * smooth(SHUT, WHITE, t)), close = 1 - smooth(50, 90, (float) heart.distanceTo(c.camera()));
        float[] tint = Canvas.mix(AMBER, SUN_WHITE, .35F * past);
        Radiance.star(c, heart, 1.05F * swell, 1, .75F + .25F * past, .2F, .3F);
        Radiance.corona(c, heart, null, .95F * swell, 3.6F * swell, tint, .7F * beat, .8F, 1, .4F);
        Radiance.glow(c, heart, 5.5F * swell, tint, (.3F + .22F * past) * beat, .06F, .45F, .9F);
        Radiance.lamp(c, heart, 17, tint, (1.15F + .9F * past) * beat, true, 0, .2F);
        // Up into the mirror it hangs under, and out of the doorway onto the balcony.
        Radiance.column(c, heart.add(0, 1, 0), at(s, new Vec3(20.5, 44, 54.5)), .7F, 1.5F, .55F * beat, .2F, tint, .7F, .2F);
        if (close > 0 && t < 0) gap(c, s, DOOR_Z0, close * (.7F + .5F * past), tint);
        // An alarm lamp nobody is there to answer.
        if (past > 0) {
            float turn = Math.max(0, Mth.sin(clock * Mth.TWO_PI / 31));
            Radiance.lamp(c, at(s, new Vec3(11, 36.6, 54.5)), 7, ALARM, 1.1F * turn, true, 0, .6F);
            Radiance.lamp(c, at(s, new Vec3(23.5, 36, 57.4)), 7, ALARM, .9F * turn, false, 0, .8F);
        }
    }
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
        if (t >= MOVES - 1 && t < SHUT + 1) leaf(c, s, t);
        float[] tint = Canvas.mix(AMBER, SUN_WHITE, .4F);
        if (t < SHUT) gap(c, s, edge(t), 1.25F, tint);
        else if (t < WHITE) {
            // All that comes out of there now comes through one small window.
            Radiance.shaft(c, at(s, WINDOW.add(-.4, 0, 0)), at(s, new Vec3(8.6, 33.9, 54.5)), .13F, .5F, tint, .75F, 2, .6F, .3F);
            Radiance.lamp(c, at(s, WINDOW.add(-1.1, 0, 0)), 4.5F, tint, .8F + .5F * smooth(JOINED, WHITE, t), true, 0, .7F);
        }
        Entity runner = DoorFilm.person(RUNS_IN);
        if (runner != null && DoorFilm.lit()) { drowns(c, runner, t - DROWNS); drowns(c, runner, t - DIMS); }
        if (t >= CURTAINS && t < CLOSES + 14) field(c, s, t);
        if (t >= GONE) blast(c, s, t - GONE, t);
        haze(c, s, t);
    }

    /** The door while it moves: twelve cells of iron that are nowhere in the world. */
    private static void leaf(Canvas c, Site s, float t) {
        if (!c.solid()) return;
        double gone = 3 * shuts(t);
        float judder = t < MOVES + 6 ? .02F * Mth.sin(t * 4) : 0;
        for (int col = 0; col < NoonIronworkBlock.WIDE; col++) for (int row = 0; row < NoonIronworkBlock.HIGH; row++)
            c.block(NoonIronworkBlock.leaf(Direction.WEST, col, row).rotate(s.turn()), at(s, new Vec3(14.5 + judder, 33.5 + row, 52.5 - col + gone)), .5F, .5F, .5F, 0, 0, 0);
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

    // ---- what the two of them hold up

    /** Curtains round everybody, from the floor of the balcony up, until they meet; and then the sun is in them. */
    private static void field(Canvas c, Site s, float t) {
        Vec3 at = at(s, FIELD);
        float clock = clock(c), joins = smooth(CURTAINS, JOINED, t), blue = smooth(BLUE, BLUE + 13, t), shut = 1 - smooth(CLOSES - 6, CLOSES + 12, t), blow = smooth(GONE - 2, GONE + 4, t) * (1 - smooth(BURNS_OUT - 14, BURNS_OUT + 16, t)),
                beat = 1 + .06F * Mth.sin(clock * .5F) + .14F * blow * Mth.sin(clock * 1.9F);
        Vec3 way = at(s, BLAST).subtract(at);
        float toward = (float) Math.atan2(way.z, way.x), r = (float) FIELD_R;
        corona(c, at, r, clock, dome().rise(.12F + .88F * joins).alpha((1.05F - .55F * blue) * shut).rays(2.1F).pressed(toward, .55F * blow));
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
                float out = r * (.985F - .1F * push);
                Vec3 foot = flat(at, out * Mth.cos(e0), a, Math.max(.02, out * Mth.sin(e0))), top = flat(at, out * Mth.cos(Math.min(e1, 1.55F)), a, out * Mth.sin(Math.min(e1, 1.55F))), along = new Vec3(-Mth.sin(a), 0, Mth.cos(a));
                float half = (float) (Math.PI * out / around) * 1.12F;
                Radiance.panel(c, foot, top, along, half * Mth.cos(e0), half * Mth.cos(Math.min(e1, 1.55F)) + .02F, Canvas.mix(BeamArt.BLUE_LIGHT, BeamArt.PALE_BLUE, .25F + .75F * push), Math.min(1, (.5F + .6F * push) * hum * reach) * shut * beat, 3, .8F, i * .37F + k * 2.1F);
            }
        }
        if (c.glow()) c.shell(at, r * 1.01F, r * 1.01F, r * 1.01F, Mth.HALF_PI, BeamArt.BLUE_LIGHT, .3F * blue * shut * beat, .12F, Canvas.PLAIN, 0);
        // Where it is being hit it burns white.
        if (blow > 0) for (int i = 0; i < 5; i++) {
            Vec3 hit = at.add(norm(way.normalize().add(0, .25 + .5 * hash(i, 2), 0).add(at(s, new Vec3(0, 0, hash(i, 3) - .5)).subtract(at(s, Vec3.ZERO)).scale(1.3))).scale(r * .98));
            Radiance.glow(c, hit, 1.5F + .5F * Mth.sin(clock * 1.3F + i * 2), BeamArt.PALE_BLUE, .5F * blow * shut, .4F, .7F, i * .9F);
        }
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

    // ---- and what they hold it up against

    private static void blast(Canvas c, Site s, float age, float t) {
        Vec3 from = at(s, BLAST);
        float roars = smooth(-1, 3, age) * (1 - smooth(BURNS_OUT - GONE - 24, BURNS_OUT - GONE + 10, age)), first = 1 - smooth(6, 34, age), clock = clock(c);
        if (roars > .01F) {
            Radiance.star(c, from, 2.5F + 6.5F * easeOut(age / 16), first, 1, 0, .7F);
            Radiance.corona(c, from, null, 3 + 5 * easeOut(age / 16), 30, SUN_WHITE, .9F * first, 1, easeOut(age / 12), .2F);
            Radiance.glow(c, from, 13, AMBER, .5F * roars, .12F, .6F, .9F);
            Radiance.lamp(c, from, 44, AMBER, 2.6F * roars * (.9F + .1F * Mth.sin(clock * 2.3F)), false, 0, .5F);
        }
        around(c, s, from, age, roars, clock);
        if (c.solid() && age < 96) bits(c, s, from, age);
        if (c.soft()) fires(c, s, from, age, t);
    }
    /** Fire that would have been all over them, parted by the field and gone past on every side. */
    private static void around(Canvas c, Site s, Vec3 from, float age, float roars, float clock) {
        if (roars <= .01F) return;
        Vec3 at = at(s, FIELD).add(0, .8, 0), axis = norm(from.subtract(at));
        Vec3[] b = across(axis);
        double r = FIELD_R * 1.07;
        int lines = 34, n = 18;
        for (int i = 0; i < lines; i++) {
            double round = Mth.TWO_PI * (i + .4 * hash(i, 1)) / lines;
            Vec3 side = b[0].scale(Math.cos(round)).add(b[1].scale(Math.sin(round)));
            if (side.y < -.5) continue;   // through the tower itself
            float head = (clock * (.05F + .035F * hash(i, 2)) + hash(i, 3)) % 1;
            Vec3[] line = new Vec3[n + 1];
            float[] w = new float[n + 1], a = new float[n + 1];
            for (int j = 0; j <= n; j++) {
                float u = j / (float) n, bend = .1F + 1.9F * u;
                // Down onto the front of it, round its side, and straight on behind.
                double out = r * (1 + .05 * Math.sin(u * 9 + i + clock * .7)) * Math.sin(Math.min(bend, Mth.HALF_PI)), along = bend < Mth.HALF_PI ? r * Math.cos(bend) : -(bend - Mth.HALF_PI) * r * 2.6;
                line[j] = at.add(axis.scale(along)).add(side.scale(out + Math.max(0, bend - Mth.HALF_PI) * .9));
                float behind = Mth.positiveModulo(head - u, 1);
                w[j] = .34F + .5F * u;
                a[j] = roars * unit(u * 7) * unit((1 - u) * 5) * (.35F + .65F * (1 - unit(behind * 2.2F)));
            }
            Radiance.plasma(c, line, w, a, Canvas.mix(AMBER, i % 3 == 0 ? SUN_WHITE : EMBER, .5F), .7F, .55F, i * 1.9F);
        }
    }
    /** What the top of the tower was. */
    private static void bits(Canvas c, Site s, Vec3 from, float age) {
        Vec3 east = at(s, new Vec3(1, 0, 0)).subtract(at(s, Vec3.ZERO)), south = at(s, new Vec3(0, 0, 1)).subtract(at(s, Vec3.ZERO));
        for (int i = 0; i < 130; i++) {
            // The iron side holds: nearly all of it goes the other way, and up.
            double turn = (hash(i, 1) - .5) * Math.PI * 1.5, speed = .35 + 1.05 * hash(i, 2), up = .25 + .95 * hash(i, 3), drag = 26 * (1 - Math.exp(-age / 26));
            Vec3 start = from.add(east.scale(-3 + 6 * hash(i, 4))).add(south.scale(-4 + 8 * hash(i, 5))).add(0, -3 + 7 * hash(i, 6), 0);
            Vec3 now = start.add(east.scale(Math.cos(turn) * speed * drag)).add(south.scale(Math.sin(turn) * speed * drag)).add(0, up * age - .034 * age * age, 0);
            if (now.y < s.origin().getY() + 1) continue;
            float size = (.12F + .4F * hash(i, 7) * hash(i, 8)) * (1 - smooth(80, 96, age)), spin = age * (.08F + .3F * hash(i, 9)) + i;
            c.block(BITS[i % BITS.length], now, size, size, size * (.5F + .5F * hash(i, 10)), spin, spin * .7F, i);
        }
    }
    /** The fire of it, then its smoke, which leans away downwind and thins until the sky is behind it. */
    private static void fires(Canvas c, Site s, Vec3 from, float age, float t) {
        Vec3 east = at(s, new Vec3(1, 0, 0)).subtract(at(s, Vec3.ZERO)), south = at(s, new Vec3(0, 0, 1)).subtract(at(s, Vec3.ZERO));
        float thins = 1 - smooth(ALONE, LETTERS + 40, t);
        for (int i = 0; i < 58; i++) {
            float late = 26 * hash(i, 1) * hash(i, 1), own = age - late, grows = easeOut(own / 22);
            if (own <= 0) continue;
            double turn = (hash(i, 2) - .5) * Math.PI * 1.35, out = (2 + 11 * hash(i, 3)) * grows, up = (-3 + 13 * hash(i, 4)) * grows + own * (.035 + .05 * hash(i, 5));
            Vec3 at = from.add(east.scale(Math.cos(turn) * out + own * .03)).add(south.scale(Math.sin(turn) * out + own * .012)).add(0, up, 0);
            float r = (1.6F + 3.4F * hash(i, 6)) * (.35F + .65F * grows) * (1 + own * .004F), heat = Math.max(0, 1 - own / (22 + 46 * hash(i, 7))), alpha = .92F * unit(own / 3) * (heat > .3F ? 1 : Mth.lerp(heat / .3F, .62F * thins, 1));
            if (alpha <= .01F) continue;
            c.cloud(at, r, r * .85F, r, i, i * 1.3F + own * .006F, alpha, heat > .3F ? Shades.fire(heat) : Shades.smoke(c, Canvas.mix(SOOT, PALE_SMOKE, unit(own / 200)), heat));
        }
        // What is left up there smoulders.
        float ash = smooth(40, 110, age) * (1 - smooth(LETTERS, DOOR_END, t) * .6F);
        if (ash > .01F) for (int i = 0; i < 9; i++) {
            float climb = (age * (.012F + .006F * hash(i, 12)) + hash(i, 13)) % 1, r = .4F + 1.5F * climb;
            Vec3 at = at(s, new Vec3(16 + 9 * hash(i, 14), 32.6, 50.5 + 7.5 * hash(i, 15))).add(east.scale(3.5 * climb * climb)).add(0, 9 * climb, 0);
            c.cloud(at, r, r, r, i, i + climb * 2, .5F * ash * unit(climb * 6) * (1 - climb), Shades.smoke(c, SOOT, .25F * (1 - climb)));
        }
    }

    /** What is left of it, drifting over the balcony between whoever looks up and the sky, until there is only sky. */
    private static void haze(Canvas c, Site s, float t) {
        float thins = smooth(BURNS_OUT, SKY - 10, t) * (1 - smooth(LETTERS - 6, LETTERS + 74, t));
        if (thins <= .01F) return;
        Vec3 east = at(s, new Vec3(1, 0, 0)).subtract(at(s, Vec3.ZERO));
        for (int i = 0; i < 22; i++) {
            // (Each goes when its own time comes, so that it opens in patches and not all at once.)
            float own = Mth.clamp(thins * 1.7F - .7F * hash(i, 23), 0, 1), r = 1.3F + 2.1F * hash(i, 20);
            if (own <= .01F) continue;
            Vec3 at = at(s, new Vec3(-4 + 21 * hash(i, 21), 39 + 9 * hash(i, 22), 56.5 + 5 * hash(i, 24))).add(east.scale(-.024 * (t - SKY))).add(0, .006 * (t - SKY), 0);
            HeavyweightShapes.puff(c, at, r * 1.15F, .42F * own, i + 60, Canvas.mix(SOOT, PALE_SMOKE, .45F + .5F * hash(i, 25)));
        }
    }

    private static float smooth(float from, float to, float v) { return Canvas.smooth(from, to, v); }
}

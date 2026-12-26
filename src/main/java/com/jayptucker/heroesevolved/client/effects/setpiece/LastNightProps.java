package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.reborn.LastNightFilm;
import com.jayptucker.heroesevolved.guynorman.GuyRig.Bone;
import com.jayptucker.heroesevolved.motion.BodyAnchors;
import com.jayptucker.heroesevolved.network.LastNightPayload;
import com.jayptucker.heroesevolved.outpost.OutpostStructure.Site;
import com.jayptucker.heroesevolved.reborn.LastNightGeometry;
import com.jayptucker.heroesevolved.reborn.LastNightGeometry.Film;
import com.jayptucker.heroesevolved.reborn.LastNightGeometry.Holds;
import com.jayptucker.heroesevolved.reborn.LastNightGeometry.Pulls;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.UP;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.hash;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.rgb;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.smooth;

/**
 * What is on the floor and in people's hands on the last night at Noonday: the plate and the candle he laid before Lily's door, which are there all night;
 * and in the films ({@link LastNightFilm}) his landing, the shard as it comes out of him, the light going up out from under him, a red line
 * where somebody ran, and the mirror's glass.
 */
final class LastNightProps {
    private static final float[] CHINA = rgb(0xEDE7DA), EDGE = rgb(0x6C8FB4), MEAT = rgb(0x7A4326), GRAVY = rgb(0x4B2615), POTATO = rgb(0xD9B25E), PEA = rgb(0x5E9A34), STEEL = rgb(0xAEB6BE),
            WICK = rgb(0xFFF2C0), FLAME = rgb(0xFF9C3C), VIOLET = rgb(0x9A5CFF), LILAC = rgb(0xDCC4FF), SHARD = rgb(0x8E56E8), GREEN = rgb(0x58E89A), GOLD = rgb(0xFFC85E), WHITE = rgb(0xFFFBEF),
            RED = rgb(0xFF3A3A), ROSE = rgb(0xFFB0A0), GLASS = rgb(0xCFE6EA);

    private LastNightProps() {}

    static void draw(Canvas c, Site site) {
        Film film = LastNightFilm.which();
        float t = film == null ? -1 : LastNightFilm.t(c.partial());
        Vec3 plate = LastNightGeometry.at(site, LastNightGeometry.PLATE);
        if (plate.distanceTo(c.camera()) < 48) supper(c, site, plate);
        if (film == Film.PULLS && t >= Pulls.LANDS) {
            Vec3 at = LastNightGeometry.at(site, LastNightGeometry.LANDS);
            float age = t - Pulls.LANDS;
            GuyArt.crater(c, at, 2.8, smooth(-.5F, 2, age), 77);
            GuyArt.burst(c, at, age, 36, 78, .36, .26);
            GuyArt.dust(c, at, age, 3.4, .6);
        }
        if (film != Film.HOLDS) return;
        shard(c, t);
        if (!c.solid()) { rises(c, site, t); runs(c, site, t); }
        mirror(c, site, t);
    }

    // ------------------------------------------------------------------ his supper, which is hers

    private static void supper(Canvas c, Site site, Vec3 at) {
        Vec3 door = LastNightGeometry.at(site, LastNightGeometry.DOOR).subtract(at).multiply(1, 0, 1).normalize(), side = door.cross(UP);
        float yaw = (float) Math.atan2(-door.x, door.z);
        Vec3 candle = at.add(side.scale(.62)).add(door.scale(.12)), flame = candle.add(0, .47, 0);
        if (c.solid()) {
            // A plate, and what is on it, with a fork by it: the good china.
            for (int i = 0; i < 4; i++) c.box(at.add(0, .02, 0), .34F, .02F, .15F, yaw + i * Mth.PI / 4, 0, 0, CHINA, 1);
            for (int i = 0; i < 16; i++) {
                float a = i * Mth.TWO_PI / 16;
                c.box(at.add(Mth.cos(a) * .35, .045, Mth.sin(a) * .35), .028F, .014F, .07F, -a, 0, 0, i % 2 == 0 ? EDGE : CHINA, 1);
            }
            c.box(at.add(door.scale(.06)).add(side.scale(-.08)).add(0, .075, 0), .13F, .035F, .1F, yaw + .5F, 0, 0, MEAT, 1);
            c.box(at.add(door.scale(.06)).add(side.scale(-.08)).add(0, .112, 0), .1F, .005F, .07F, yaw + .5F, 0, 0, GRAVY, 1);
            c.box(at.add(door.scale(-.1)).add(side.scale(.1)).add(0, .075, 0), .06F, .04F, .05F, yaw + .2F, 0, 0, POTATO, 1);
            c.box(at.add(door.scale(-.15)).add(side.scale(-.04)).add(0, .07, 0), .05F, .035F, .045F, yaw - .6F, 0, 0, POTATO, 1);
            for (int i = 0; i < 9; i++) c.box(at.add(door.scale(.02 + .17 * hash(61, i))).add(side.scale(.1 + .12 * hash(62, i))).add(0, .055 + .02 * (i % 2), 0), .018F, .018F, .018F, i, 0, 0, PEA, 1);
            Vec3 fork = at.add(side.scale(-.48));
            c.box(fork.add(door.scale(-.08)).add(0, .012, 0), .014F, .008F, .14F, yaw, 0, 0, STEEL, 1);
            for (int i = -1; i < 2; i++) c.box(fork.add(door.scale(.13)).add(side.scale(.025 * i)).add(0, .012, 0), .008F, .008F, .07F, yaw, 0, 0, STEEL, 1);
            c.block(Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.LIT, true), candle.add(0, .5, 0), .5F, .5F, .5F, yaw, 0, 0);
            return;
        }
        float time = c.time(), flicker = 1 + .06F * Mth.sin(time * .9F) + .05F * Mth.sin(time * 2.3F);
        Vec3 lean = flame.add(.012 * Mth.sin(time * .31F), .05 * flicker, .012 * Mth.sin(time * .43F));
        if (c.soft()) { c.disc(at.add(0, .012, 0).lerp(candle, .7), UP, 1.7F * flicker, FLAME, .3F, 0); return; }
        c.glow(flame, .05F * flicker, WICK, 1);
        c.glow(lean, .1F * flicker, FLAME, .95F);
        c.glow(flame, .9F * flicker, FLAME, .22F);
        c.glow(flame, 2.6F, FLAME, .1F);
    }

    // ------------------------------------------------------------------ what comes out of him

    private static void shard(Canvas c, float t) {
        if (t < Holds.IN - 4 || t > Holds.FALLS) return;
        Vec3 core = LastNightFilm.his(c.partial(), Bone.CORE, 0, -2, 0);
        if (core == null) return;
        Player who = LastNightFilm.player(LastNightPayload.WALKER);
        Vec3 look = who == null ? new Vec3(0, 0, 1) : Vec3.directionFromRotation(who.getViewXRot(c.partial()), who.getPreciseBodyRotation(c.partial()));
        Vec3 hand = who == null ? core.add(0, 0, 1.6) : BodyAnchors.mainShoulder(who, c.partial(), true).add(look.scale(.62)).add(0, .05, 0);
        float out = smooth(Holds.OUT - 1, Holds.OUT + 5, t), work = smooth(Holds.IN - 4, Holds.IN + 6, t) * (1 - smooth(Holds.OUT + 6, Holds.OUT + 30, t)), beat = .75F + .25F * Mth.sin(t * 1.3F);
        if (c.glow()) {
            c.glow(core, 1.3F, VIOLET, .7F * work * beat);
            c.glow(core, .5F, LILAC, .8F * work * beat);
            float flash = out * (float) Math.exp(-Math.max(0, t - Holds.OUT) * .16F);
            c.glow(core.lerp(hand, .5), 4.5F, VIOLET, .8F * flash);
        }
        // Light through his fingers' work while it is still in there, and off the tear it leaves.
        if (!c.solid()) for (int k = 0; k < 9; k++) {
            float a = k * 2.4F, on = work * (.4F + .6F * Mth.sin(t * .8F + k * 2)) * (1 - out * .6F);
            if (on <= .02F) continue;
            Vec3 way = new Vec3(Mth.cos(a) * .7, .5 * Mth.sin(a * 1.7F), Mth.sin(a) * .7).add(hand.subtract(core).normalize().scale(.8)).normalize();
            c.ribbon(new Vec3[] {core, core.add(way.scale(.9 + 1.1 * hash(71, k)))}, new float[] {.05F, .28F}, k % 2 == 0 ? VIOLET : LILAC, new float[] {.8F * on, 0});
        }
        if (out <= 0 || t > Holds.FALLS - 2) return;
        Vec3 at = core.lerp(hand, out), up = new Vec3(.24 * Mth.sin(t * .05F), 1, .24 * Mth.cos(t * .05F)).normalize();
        if (c.solid()) { c.shard(at.subtract(up.scale(.14)), at.add(up.scale(.46)), .085F, 5, t * .03F, SHARD, 1); return; }
        if (c.glow()) { c.glow(at.add(up.scale(.12)), .5F, VIOLET, .6F); c.glow(at.add(up.scale(.12)), .2F, LILAC, .7F); }
        // What still holds it to him, going one by one.
        for (int k = 0; k < 6; k++) {
            float left = 1 - smooth(Holds.OUT + 2 + k * 3, Holds.OUT + 7 + k * 3, t);
            if (left <= .02F) continue;
            Vec3 mid = core.lerp(at, .5).add((hash(73, k) - .5) * .5, -.12 + (hash(74, k) - .5) * .5, (hash(75, k) - .5) * .5);
            c.ribbon(new Vec3[] {core, core.lerp(mid, .6), mid, mid.lerp(at, .5), at}, new float[] {.07F, .04F, .025F, .03F, .05F}, k % 2 == 0 ? VIOLET : LILAC, new float[] {left, left, .8F * left, left, left});
        }
    }

    // ------------------------------------------------------------------ where the light goes

    /** What they were standing on, up into the mirror, in threads. */
    private static void rises(Canvas c, Site site, float t) {
        float from = Holds.FALLS - 18;
        if (t < from || t > Holds.CAUGHT + 10) return;
        Vec3 mirror = LastNightGeometry.at(site, LastNightGeometry.GLASS), on = LastNightGeometry.at(site, LastNightGeometry.LIGHT);
        for (int k = 0; k < 34; k++) {
            float a = hash(81, k) * Mth.TWO_PI, late = 14 * hash(82, k), head = smooth(0, 26, t - from - late), tail = smooth(12, 40, t - from - late);
            if (head <= tail) continue;
            double r = LastNightGeometry.WIDE * Math.sqrt(hash(83, k));
            Vec3 foot = on.add(Mth.cos(a) * r, 0, Mth.sin(a) * r), bend = new Vec3(foot.x, Mth.lerp(.8, foot.y, mirror.y), foot.z);
            int n = 16;
            Vec3[] p = new Vec3[n + 1];
            float[] w = new float[n + 1], al = new float[n + 1];
            for (int i = 0; i <= n; i++) {
                double u = Mth.lerp(i / (double) n, tail, head), x = 1 - u;
                p[i] = foot.scale(x * x).add(bend.scale(2 * x * u)).add(mirror.scale(u * u));
                w[i] = (c.soft() ? .3F : .16F) * (1 - .6F * (float) u);
                al[i] = Mth.sin(Mth.PI * i / n) * .9F;
            }
            c.ribbon(p, w, foot.z > on.z == (k % 5 != 0) ? GREEN : GOLD, al);
        }
    }

    /** Somebody, a moment ago, all the way from the gate. */
    private static void runs(Canvas c, Site site, float t) {
        float head = smooth(Holds.CAUGHT - 11, Holds.CAUGHT - 1, t), gone = smooth(Holds.CAUGHT + 1, Holds.CAUGHT + 26, t);
        if (head <= 0 || gone >= 1) return;
        Vec3[] way = {LastNightGeometry.at(site, 19, LastNightGeometry.YARD, 6), LastNightGeometry.at(site, 13, LastNightGeometry.YARD, 20), LastNightGeometry.at(site, 6, LastNightGeometry.YARD, 32), LastNightGeometry.at(site, LastNightGeometry.UNDER)};
        for (int k = 0; k < 7; k++) {
            int n = 24;
            Vec3[] p = new Vec3[n + 1];
            float[] w = new float[n + 1], a = new float[n + 1];
            double high = .15 + 1.6 * k / 6D;
            for (int i = 0; i <= n; i++) {
                float u = Mth.lerp(i / (float) n, gone, Math.max(head, gone));
                float x = u * (way.length - 1), f = x - (int) x;
                int at = Math.min(way.length - 2, (int) x);
                if (at < (int) x) f = 1;
                p[i] = way[at].lerp(way[at + 1], f).add(0, high + .07 * Mth.sin(u * 40 + k), 0);
                w[i] = (c.soft() ? .13F : .3F) * (.3F + .7F * i / n);
                a[i] = (.25F + .75F * i / n) * (1 - gone);
            }
            c.ribbon(p, w, k % 2 == 0 ? RED : ROSE, a);
        }
        if (c.glow()) c.glow(LastNightGeometry.at(site, LastNightGeometry.UNDER).add(0, 1.1, 0), 2.4F, RED, .7F * smooth(.9F, 1, head) * (1 - gone));
    }

    // ------------------------------------------------------------------ the mirror goes

    private static void mirror(Canvas c, Site site, float t) {
        if (t < Holds.PUSH - 4 || t > Holds.BURSTS + 90) return;
        Vec3 at = LastNightGeometry.at(site, LastNightGeometry.MIRROR);
        float push = (float) Holds.push(t), age = t - Holds.BURSTS;
        if (c.glow()) {
            if (push > .01F) {
                c.glow(at, 5 + 9 * push, WHITE, .8F * push);
                NoonArt.shaft(c, at, at.add(0, 90, 0), 1.4F + 2.6F * push, 5 + 9 * push, push, .5F * push);
            }
            if (age >= 0 && age < 26) {
                float k = (float) Math.exp(-age * .15F);
                c.glow(at, 9 + 26 * (1 - k), WHITE, k);
                c.glow(at, 24 + 40 * (1 - k), GOLD, .6F * k);
                c.ring(at, 3 + 3.4F * age, 1.4F * k, WHITE, .9F * k);
            }
        }
        if (age < 0) return;
        // All of its glass, over the yard, with the sky in it.
        for (int k = 0; k < 110; k++) {
            float a = hash(91, k) * Mth.TWO_PI;
            double v = .16 + .5 * hash(92, k), up = .25 + .75 * hash(93, k), y = up * age - .022 * age * age;
            if (at.y + y < LastNightGeometry.at(site, LastNightGeometry.CENTRE).y) continue;
            Vec3 p = at.add(Mth.cos(a) * v * age, y, Mth.sin(a) * v * age);
            float s = .1F + .3F * hash(94, k), turn = age * (.2F + .5F * hash(95, k)) + k;
            if (c.solid()) c.box(p, s, .018F, s * (.5F + .5F * hash(96, k)), turn, turn * .7F, turn * .4F, GLASS, 1);
            else if (c.glow()) c.glow(p, s * 1.6F, k % 2 == 0 ? WHITE : GOLD, .8F * (float) Math.pow(Math.max(0, Mth.sin(turn * 1.3F)), 6));
        }
    }
}

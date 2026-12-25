package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static net.minecraft.util.Mth.*;

/**
 * The Sky Shield's dome (helix/MeteorDeflector). It is only seen when somebody asks how much it covers, or while the sun is
 * leaning on it: ribs of light run down it from the lens' own crown to the ground, and a line is laid over the ground itself where
 * it stands, hills and all, so a builder sees which of their blocks are in and which are out. Under the heat the side facing the
 * sun runs with slow gold ripples, from where the light strikes it square.
 * <p>And a Launch Pad (ore/LaunchPadBlock): the two poles of its rails run on past its end into the air, red and blue, with hoops of force
 * between them that the thrown one goes through.
 */
final class SkyArt {
    private static final float[] PALE = rgb(0xFFF2CE), GOLD = rgb(0xFFCF5E), AMBER = rgb(0xE8932E), TEAL = rgb(0x56C9BE);
    private static final int RIBS = 16, STEPS = 24, GROUND = 144;

    private SkyArt() {}

    static void draw(Canvas c, Active a, float t) {
        if (c.solid()) return;
        Vec3 lens = a.origin();
        float r = (float) a.target().distanceTo(lens);
        switch (a.piece()) {
            case SKY_BUBBLE -> bubble(c, lens, r, t, a.piece().ticks);
            case SKY_HOLDS -> holds(c, lens, r, t, a.piece().ticks);
            case PAD_THROW -> pad(c, lens, a.target().subtract(lens).normalize(), a.scale(), t, a.piece().ticks);
            default -> { }
        }
    }

    /** A place on the dome: {@code turn} round it, {@code down} from its crown. */
    private static Vec3 on(Vec3 lens, float r, float turn, float down) {
        return lens.add(sin(down) * cos(turn) * r, cos(down) * r, sin(down) * sin(turn) * r);
    }

    /** How many ticks a bubble takes to stand whole. */
    static final int STANDS = 28;
    private static void bubble(Canvas c, Vec3 lens, float r, float t, int life) {
        float grown = smooth(0, 18, t), alpha = fade(t, life, 4, 26), reach = r * grown, width = .05F + r * .0012F;
        if (c.soft()) {
            c.shell(lens, reach, reach, reach, HALF_PI, GOLD, .22F * alpha, .3F, PLAIN, 0, 14, 72);
            // Its ribs, down from the crown one after another; they thin where they near it.
            for (int i = 0; i < RIBS; i++) {
                float turn = i * TWO_PI / RIBS, falls = smooth(i % 4 * 3, 18 + i % 4 * 3, t);
                Vec3[] rib = new Vec3[STEPS + 1];
                for (int k = 0; k <= STEPS; k++) rib[k] = on(lens, reach, turn, HALF_PI * (.05F + .95F * falls * k / STEPS));
                c.ribbon(rib, width * (i % 4 == 0 ? 2 : 1), i % 4 == 0 ? TEAL : PALE, .25F * alpha, .85F * alpha);
            }
            for (int k = 1; k < 4; k++) hoop(c, lens, reach, HALF_PI * k / 4, width, .4F * alpha);
            ground(c, lens, reach, .3F + r * .002F, alpha);
            return;
        }
        // A bright band runs out from the crown to the ground, again and again.
        float down = HALF_PI * ((t * .012F) % 1);
        hoop(c, lens, reach, down, width * 3, .7F * alpha * sin(down * 2));
    }

    private static void hoop(Canvas c, Vec3 lens, float r, float down, float width, float alpha) {
        c.ring(lens.add(0, cos(down) * r, 0), new Vec3(0, 1, 0), sin(down) * r, width, 0, TWO_PI, PALE, alpha);
    }

    /** The line on the ground where it stands, over hills and roofs, with a post of light on it every so often. */
    private static void ground(Canvas c, Vec3 lens, float r, float width, float alpha) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        Vec3 first = null, last = null;
        for (int i = 0; i <= GROUND; i++) {
            float turn = i * TWO_PI / GROUND;
            double x = lens.x + cos(turn) * r, z = lens.z + sin(turn) * r;
            at.set(Mth.floor(x), Mth.floor(lens.y), Mth.floor(z));
            double y = c.level.hasChunkAt(at) ? c.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX(), at.getZ()) + .12 : lens.y - .6;
            Vec3 here = i == GROUND ? first : new Vec3(x, y, z);
            if (first == null) first = here;
            // A step up or down is drawn as a step, so the line never cuts through a wall.
            if (last != null) {
                Vec3 corner = new Vec3(here.x, last.y, here.z);
                c.line(last, corner, width, GOLD, alpha, alpha);
                if (Math.abs(here.y - last.y) > .01) c.line(corner, here, width, GOLD, alpha, alpha);
            }
            if (i % 9 == 0 && i < GROUND) c.line(here, here.add(0, 2.4, 0), width * .7F, PALE, .9F * alpha, 0);
            last = here;
        }
    }

    private static final float[] RED = rgb(0xE8463C), BLUE = rgb(0x3C78E8);

    private static void pad(Canvas c, Vec3 at, Vec3 way, float row, float t, int life) {
        Vec3 side = way.cross(new Vec3(0, 1, 0)).normalize(), rise = way.add(0, .55, 0).normalize();
        float run = smooth(0, 6, t) * (1.6F + .9F * row), gone = smooth(4, life, t), alpha = fade(t, life, 1, 9);
        for (int s = -1; s <= 1; s += 2) {
            Vec3[] rail = new Vec3[13];
            for (int i = 0; i <= 12; i++) {
                float k = gone + (1 - gone) * i / 12F;
                rail[i] = at.add(way.scale(-.5)).add(side.scale(s * (.42 - .16 * k))).add(way.scale(.6 * k)).add(rise.scale(run * k));
            }
            c.ribbon(rail, c.soft() ? .2F : .07F, s < 0 ? RED : BLUE, (c.soft() ? .5F : 1) * alpha, 0);
        }
        int hoops = 1 + Math.round(row);
        for (int i = 0; i < hoops; i++) {
            float k = clamp(t / 7F - i * .22F, 0, 1);
            if (k <= 0 || k >= 1) continue;
            c.ring(at.add(rise.scale(run * (i + 1F) / hoops)).add(0, .5, 0), rise, .35F + .55F * k, c.soft() ? .14F : .05F, 0, TWO_PI, PALE, (1 - k) * (c.soft() ? .5F : .9F));
        }
    }

    /** The heat running off it: slow rings spreading over the dome from where the sun strikes it square. */
    private static void holds(Canvas c, Vec3 lens, float r, float t, int life) {
        float alpha = fade(t, life, 16, 24);
        float angle = c.level.getSunAngle(c.partial());
        Vec3 sun = new Vec3(-sin(angle), Math.max(.12, cos(angle)), 0).normalize();
        Vec3 side = new Vec3(0, 0, 1), up = sun.cross(side).normalize();
        for (int i = 0; i < 4; i++) {
            float k = (t / life + i * .25F) % 1, off = .12F + 1.1F * k, strength = alpha * sin(k * PI);
            Vec3[] ring = new Vec3[61];
            float[] seen = new float[61], width = new float[61];
            for (int j = 0; j <= 60; j++) {
                float turn = j * TWO_PI / 60;
                Vec3 n = sun.scale(cos(off)).add(up.scale(sin(off) * cos(turn))).add(side.scale(sin(off) * sin(turn)));
                ring[j] = lens.add(n.scale(r));
                seen[j] = strength * (c.soft() ? .35F : .5F) * (float) smooth(0, .15F, (float) n.y);
                width[j] = r * (c.soft() ? .035F : .008F) * (1 - .5F * k);
            }
            c.ribbon(ring, width, c.soft() ? AMBER : GOLD, seen);
        }
        if (!c.soft()) c.glow(lens.add(sun.scale(r)), r * .16F, GOLD, .35F * alpha);
    }
}

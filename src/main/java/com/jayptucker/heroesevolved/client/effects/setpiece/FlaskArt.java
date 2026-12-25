package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.effects.intro.CloudMesh;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.ore.Flasks;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.PLAIN;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.UP;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.fade;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.hash;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.rgb;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.smooth;
import static net.minecraft.util.Mth.HALF_PI;
import static net.minecraft.util.Mth.TWO_PI;
import static net.minecraft.util.Mth.cos;
import static net.minecraft.util.Mth.sin;

/**
 * The four flasks breaking (ore/Flasks), each as far as it reaches and as long as it holds. Dayglass is a dome of noon that swells and
 * is gone, with hard rays through it. Nightglass is a bank of black smoke with nothing in it but a few cold stars. Ballast is
 * weight: plumb lines falling out of the air, each with its lead on the end, onto a ring pressed into the ground. Polarite is a magnet's
 * own field: loops from the red pole to the blue, drawing in.
 */
final class FlaskArt {
    private static final float[] NOON = rgb(0xFFF6DA), SUN = rgb(0xFFC94A), EMBER = rgb(0xF08A2C), NIGHT = rgb(0x14121F), STAR = rgb(0xB9ACFF), LEAD = rgb(0x6E6A66),
            PALE = rgb(0xD8D2C6), RED = rgb(0xE8463C), BLUE = rgb(0x3C78E8);

    private FlaskArt() {}

    static void draw(Canvas c, Active a, float t) {
        Flasks.Kind kind = Flasks.Kind.values()[Mth.clamp(Math.round(a.scale()) - 1, 0, 3)];
        float life = kind.holds + 24;
        if (t > life) return;
        switch (kind) {
            case DAYGLASS -> noon(c, a.origin(), kind.reach, t, a.seed());
            case NIGHTGLASS -> night(c, a.origin(), kind.reach, t, kind.holds, a.seed());
            case BALLAST -> weight(c, a.origin(), kind.reach, t, kind.holds, a.seed());
            case POLARITE -> pull(c, a.origin(), kind.reach, t, kind.holds);
        }
    }

    private static void noon(Canvas c, Vec3 at, float r, float t, int seed) {
        if (c.solid()) return;
        float out = smooth(0, 5, t), gone = 1 - smooth(5, 20, t);
        if (gone <= 0) return;
        float reach = r * (.25F + .75F * out);
        if (c.soft()) {
            c.shell(at, reach, reach, reach, Mth.PI, SUN, .34F * gone, .15F, PLAIN, 0);
            c.shell(at, reach * .55F, reach * .55F, reach * .55F, Mth.PI, NOON, .55F * gone, .2F, PLAIN, 0);
            return;
        }
        c.glow(at, reach * 1.15F, NOON, .8F * gone);
        for (int i = 0; i < 22; i++) {
            float turn = hash(seed, i) * TWO_PI, tilt = (hash(seed + 7, i) - .35F) * 1.7F, far = reach * (.8F + .5F * hash(seed + 3, i));
            Vec3 way = new Vec3(cos(turn) * cos(tilt), sin(tilt), sin(turn) * cos(tilt));
            c.line(at.add(way.scale(far * .45F * smooth(2, 16, t))), at.add(way.scale(far)), .06F + .08F * hash(seed + 5, i), i % 3 == 0 ? EMBER : NOON, .9F * gone, 0);
        }
        ring(c, at, reach, .12F, SUN, .9F * gone);
    }

    private static void night(Canvas c, Vec3 at, float r, float t, float holds, int seed) {
        float alpha = fade(t, holds + 20, 6, 30), grown = .35F + .65F * smooth(0, 14, t);
        if (c.soft()) {
            CloudMesh.Shade shade = Shades.smoke(c, NIGHT, 0);
            // A ring of billows round a big one, turning slowly, low and wide.
            c.cloud(at.add(0, 1, 0), r * .62F * grown, r * .5F * grown, r * .62F * grown, seed & 15, t * .004F, .9F * alpha, shade);
            for (int i = 0; i < 15; i++) {
                float turn = i * TWO_PI / 15 * 2 + t * .006F * (i % 2 == 0 ? 1 : -.6F), far = r * grown * (i % 3 == 0 ? .42F : .68F), high = (i % 3) * .95F + .3F + .25F * sin(t * .05F + i);
                float puff = r * grown * (.26F + .1F * hash(seed, i));
                c.cloud(at.add(cos(turn) * far, high, sin(turn) * far), puff, puff * .8F, puff, i, t * .01F + i, .85F * alpha, shade);
            }
            return;
        }
        if (!c.glow()) return;
        for (int i = 0; i < 26; i++) {
            float turn = hash(seed + 1, i) * TWO_PI + t * .004F, far = r * grown * (.35F + .62F * hash(seed + 2, i)), blink = .5F + .5F * sin(t * .13F + i * 2.4F);
            c.glow(at.add(cos(turn) * far, .3 + 3.4 * hash(seed + 4, i), sin(turn) * far), .07F + .07F * blink, STAR, .8F * alpha * blink);
        }
    }

    private static void weight(Canvas c, Vec3 at, float r, float t, float holds, int seed) {
        float alpha = fade(t, holds + 16, 3, 20);
        float high = 11;
        int lines = 30;
        for (int i = 0; i < lines; i++) {
            float turn = hash(seed, i) * TWO_PI, far = r * Mth.sqrt(hash(seed + 1, i)) * .97F;
            float beat = 24 + 10 * hash(seed + 2, i), along = (t + beat * hash(seed + 3, i)) % beat / beat, fall = along * along;
            Vec3 ground = floor(c, at, cos(turn) * far, sin(turn) * far);
            Vec3 bob = ground.add(0, high * (1 - fall) + .2, 0);
            float near = alpha * smooth(0, .15F, along) * (1 - smooth(.96F, 1, along));
            if (c.solid()) { if (near > .5F) c.shard(bob.add(0, .34, 0), bob.add(0, -.3, 0), .16F, 6, i, LEAD, 1); }
            else if (c.soft()) c.line(bob.add(0, .3, 0), bob.add(0, 1.2 + 3.4 * along, 0), .035F, PALE, .7F * near, 0);
        }
        if (c.soft()) {
            // The ground takes it: rings pressing outward from where it broke.
            for (int i = 0; i < 3; i++) {
                float k = (t * .016F + i / 3F) % 1;
                ring(c, at, r * k, .22F, LEAD, .75F * alpha * (1 - k));
            }
            ring(c, at, r, .16F, PALE, .8F * alpha);
        }
    }

    private static void pull(Canvas c, Vec3 at, float r, float t, float holds) {
        if (c.solid()) return;
        float alpha = fade(t, holds + 12, 3, 14), spin = t * .05F;
        Vec3 heart = at.add(0, .7, 0);
        int loops = 14;
        for (int i = 0; i < loops; i++) {
            float turn = i * TWO_PI / loops + spin, draws = 1 - (t * .035F + (i % 4) * .25F) % 1, size = r * (.2F + .8F * draws);
            Vec3 out = new Vec3(cos(turn), 0, sin(turn));
            Vec3[] loop = new Vec3[17];
            // A dipole's line: out of one pole, round, and into the other.
            for (int k = 0; k <= 16; k++) {
                float th = .16F + (Mth.PI - .32F) * k / 16F, far = size * sin(th) * sin(th);
                loop[k] = heart.add(out.scale(far * sin(th))).add(0, far * cos(th) * .8, 0);
            }
            float near = alpha * smooth(0, .2F, draws) * (1 - smooth(.8F, 1, draws));
            c.ribbon(java.util.Arrays.copyOfRange(loop, 0, 9), c.soft() ? .13F : .04F, RED, (c.soft() ? .35F : 1) * near, (c.soft() ? .35F : 1) * near);
            c.ribbon(java.util.Arrays.copyOfRange(loop, 8, 17), c.soft() ? .13F : .04F, BLUE, (c.soft() ? .35F : 1) * near, (c.soft() ? .35F : 1) * near);
        }
        if (c.soft()) ring(c, at, r * (1 - (t * .04F) % 1), .12F, PALE, .5F * alpha);
        else { c.glow(heart.add(0, .5, 0), .6F, RED, .8F * alpha); c.glow(heart.add(0, -.5, 0), .6F, BLUE, .8F * alpha); }
    }

    /** A ring laid over the ground, up steps and down them. */
    private static void ring(Canvas c, Vec3 at, float r, float width, float[] colour, float alpha) {
        if (r < .2F || alpha <= .01F) return;
        int n = 40;
        Vec3[] round = new Vec3[n + 1];
        for (int i = 0; i <= n; i++) round[i] = floor(c, at, cos(i * TWO_PI / n) * r, sin(i * TWO_PI / n) * r);
        c.ribbon(round, width, colour, alpha, alpha);
    }

    /** The ground beside where it broke, unless that is a cliff or a roof away. */
    private static Vec3 floor(Canvas c, Vec3 at, double x, double z) {
        BlockPos pos = BlockPos.containing(at.x + x, at.y, at.z + z);
        double y = at.y;
        if (c.level.hasChunkAt(pos)) {
            int top = c.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ());
            if (Math.abs(top - at.y) < 3) y = top;
        }
        return new Vec3(at.x + x, y + .08, at.z + z);
    }
}

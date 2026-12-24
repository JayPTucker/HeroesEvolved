package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.SelfFigure;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.mimicry.MimicColors;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.worldwalking.OldPower;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.WorldwalkingShapes.*;
import static com.jayptucker.heroesevolved.worldwalking.WorldwalkingGeometry.*;
import static net.minecraft.util.Mth.*;

/**
 * The one who never crossed, in the old land behind their other self's seams ({@code worldwalking/OldSelf}): they run to
 * the seam they will strike from, draw back and let go, and what they throw comes out of it into this world (that half is
 * {@link WorldwalkingGreatArt}'s, on the same {@link #thrown}). They stand where whoever is watching can see them through it.
 */
final class OldSelfView {
    private OldSelfView() {}

    /** Where one is: on their way from one place to the next since {@code since}. */
    private static final class Track {
        long self = Long.MIN_VALUE, hit = Long.MIN_VALUE, since;
        Vec3 from, to, aim;
        float yaw;
    }
    private static final Map<Integer, Track> TRACKS = new HashMap<>();
    private static final float ARRIVES = 6;

    static float[] colour(int power) { return power < 0 ? PALE : rgb(MimicColors.color(power)); }

    static void draw(int land, Canvas c, PoseStack pose, MultiBufferSource.BufferSource buffers, float partial) {
        Active self = newest(Piece.WW_SELF, land);
        if (self == null || self.seed() < 0 || !(c.level.getEntity(land) instanceof AbstractClientPlayer body)) { TRACKS.remove(land); return; }
        float t = self.age(partial);
        if (t > OLD_SELF_TICKS) return;
        long now = c.level.getGameTime();
        Track k = TRACKS.computeIfAbsent(land, id -> new Track());
        if (k.self != self.start()) {
            k.self = self.start(); k.hit = Long.MIN_VALUE; k.since = now - 100;
            k.to = k.from = floor(land, stand(c.camera(), self.origin(), null));
            k.aim = null;
        }
        Active hit = null;
        for (Active a : SetPieceClient.running(Piece.WW_SELF_HIT)) if (a.seed() >> 5 == land && a.scale() > .9F && (hit == null || a.start() > hit.start())) hit = a;
        if (hit != null && hit.start() != k.hit) {
            k.from = where(k, now + (double) partial); k.hit = hit.start(); k.since = hit.start();
            k.to = floor(land, stand(c.camera(), hit.origin(), hit.at(c))); k.aim = hit.at(c);
        }
        float h = hit != null && hit.start() == k.hit ? hit.age(partial) : 100, moving = now - k.since + partial;
        Vec3 at = where(k, now + (double) partial), goes = k.to.subtract(k.from).multiply(1, 0, 1);
        float run = goes.length() < .3 ? 0 : 1 - smooth(ARRIVES - 1.5F, ARRIVES + 1, moving);
        float wind = smooth(4, SELF_HITS - 3.5F, h) * (1 - smooth(SELF_HITS + 9, SELF_HITS + 14, h)), thrown = smooth(SELF_HITS - 3.4F, SELF_HITS - 1.6F, h), wave = smooth(OLD_SELF_TICKS - 27, OLD_SELF_TICKS - 21, t);
        if (h >= 100) { wind = 0; thrown = 0; }
        // Turned the way they run, then to whoever they strike; at the end, and until the first, to the other of them.
        Vec3 to = wave > .5F || k.aim == null ? body.getPosition(partial).add(0, 1.4, 0) : k.aim;
        Vec3 look = run > .5F ? goes : to.subtract(at);
        float yaw = (float) Math.toDegrees(Math.atan2(-look.x, look.z));
        k.yaw = rotLerp(.3F, k.yaw, yaw);
        if (moving > 90 && h > 90) k.yaw = yaw;
        Vec3 shoulder = at.add(0, 1.4, 0), d = to.subtract(shoulder);
        float up = (float) Math.atan2(d.y, Math.max(.4, d.horizontalDistance()));
        float size = smooth(0, 5, t) * (1 - smooth(OLD_SELF_TICKS - 5, OLD_SELF_TICKS, t));
        SelfFigure.draw(body, at.subtract(c.camera()), k.yaw, .55F + .45F * size, pose, buffers, LightTexture.FULL_BRIGHT,
                SelfFigure.old(body, t, moving * .75F, run, wind * (1 - wave), thrown * (1 - smooth(SELF_HITS + 5, SELF_HITS + 12, h)), wave, up), null, 0, partial);
        buffers.endBatch();
        int power = (self.seed() & 31) - 1;
        float[] col = colour(power);
        boolean right = body.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT;
        Vec3 way = norm(d), side = new Vec3(-way.z, 0, way.x).normalize().scale(right ? .3 : -.3);
        Vec3 hand = shoulder.add(side).add(way.scale(lerp(thrown, -.35, .72))).add(0, lerp(thrown, -.35F, .02F), 0);
        for (Pass pass : new Pass[]{Pass.SOFT, Pass.GLOW}) {
            OldLandView.begin(c, pass);
            // What they stand on, where the old land is water or has nothing there.
            if (c.soft()) { c.disc(at.add(0, .02, 0), UP, .62F, VIOLET_D, .5F * size, 0); }
            if (c.glow()) {
                c.ring(at.add(0, .04, 0), UP, .55F, .1F, 0, TWO_PI, WorldwalkingShapes.VIOLET, .5F * size);
                float hot = wind * (1 - smooth(SELF_HITS + 4, SELF_HITS + 9, h)) * (1 - wave);
                c.glow(hand, .34F + .2F * hot, col, (.25F + .75F * hot) * size); c.glow(hand, .15F + .08F * hot, WHITE, .9F * hot);
                if (size < 1) c.glow(at.add(0, 1, 0), 1.3F, WorldwalkingShapes.VIOLET, .8F * (1 - size));
            }
            if (hit != null && h < 24) thrown(c, OldPower.of(power), col, hand, hit.origin(), hit.at(c), true, h, hit.seed());
            OldLandView.end(c);
        }
    }

    private static @Nullable Active newest(Piece piece, int entity) {
        Active best = null;
        for (Active a : SetPieceClient.running(piece)) if (a.entity() == entity && (best == null || a.start() > best.start())) best = a;
        return best;
    }

    private static Vec3 where(Track k, double now) {
        float u = smooth(0, ARRIVES, (float) (now - k.since));
        return k.from.lerp(k.to, u);
    }

    /** Behind the seam from whoever watches, and somewhat behind it from the one they strike. */
    private static Vec3 stand(Vec3 camera, Vec3 mouth, @Nullable Vec3 foe) {
        Vec3 way = mouth.subtract(camera).multiply(1, 0, 1);
        way = way.lengthSqr() < .01 ? new Vec3(0, 0, 1) : way.normalize();
        if (foe != null) {
            Vec3 off = mouth.subtract(foe).multiply(1, 0, 1);
            if (off.lengthSqr() > .04) { Vec3 both = way.add(off.normalize().scale(.14)); if (both.lengthSqr() > .05) way = both.normalize(); }
        }
        return mouth.add(way.scale(2.5)).add(0, -1.3, 0);
    }

    /** The old land's own ground there, if it has any near; else as high as the seam's foot. */
    private static Vec3 floor(int land, Vec3 at) {
        BlockPos near = BlockPos.containing(at);
        for (int dy : new int[]{0, 1, -1, -2, 2, -3}) {
            BlockPos b = near.above(dy);
            var under = OldLandView.state(land, b.below());
            var here = OldLandView.state(land, b);
            var over = OldLandView.state(land, b.above());
            if (under == null || here == null || over == null || under.isAir() || !under.blocksMotion() && under.getFluidState().isEmpty()) continue;
            if (here.blocksMotion() || over.blocksMotion() || !here.getFluidState().isEmpty()) continue;
            return new Vec3(at.x, b.getY(), at.z);
        }
        return at;
    }

    // ---- What they throw

    /**
     * The blow, from {@code hand} through {@code mouth} to {@code foe}; {@code inside} draws the part of it in the old
     * land, else the part out here. It leaves three ticks before {@code SELF_HITS} and is there on it.
     */
    static void thrown(Canvas c, OldPower shape, float[] col, Vec3 hand, Vec3 mouth, Vec3 foe, boolean inside, float t, int seed) {
        float h = t - (SELF_HITS - 3), split = .3F;
        if (h < 0 || c.solid()) return;
        float lead = h / 3, last = (h - 5.5F) / 4;
        float lo = inside ? 0 : split, hi = inside ? split : 1;
        Path path = u -> u < split ? hand.lerp(mouth, u / split) : mouth.lerp(foe, (u - split) / (1 - split));
        float[] deep = mix(col, rgb(0x101018), .35F), hot = mix(col, WHITE, .65F);
        Vec3 way = norm(foe.subtract(mouth));
        Vec3[] b = across(way);
        float after = t - SELF_HITS;
        switch (shape) {
            case JET -> {
                float from = max(lo, last), to = min(hi, lead);
                if (to > from + .01F) {
                    int n = 14;
                    for (int s = 0; s < 3; s++) {
                        Vec3[] p = new Vec3[n];
                        float[] w = new float[n], a = new float[n];
                        for (int i = 0; i < n; i++) {
                            float u = lerp(i / (n - 1F), from, to), r = (.05F + .3F * u) * (s == 0 ? 0 : 1);
                            double turn = u * 9 - t * .9 + s * Math.PI;
                            p[i] = path.at(u).add(b[0].scale(Math.cos(turn) * r)).add(b[1].scale(Math.sin(turn) * r));
                            w[i] = (.1F + .3F * u) * (s == 0 ? 1.25F : .7F) * (1 - .55F * smooth(.85F, 1, u / max(.01F, lead)));
                            a[i] = 1 - .5F * smooth(0, .4F, last);
                        }
                        if (c.soft()) c.ribbon(p, w, s == 0 ? col : deep, scaled(a, .8F));
                        else { c.ribbon(p, scaled(w, 1.5F), col, scaled(a, .45F)); if (s == 0) c.ribbon(p, scaled(w, .5F), hot, scaled(a, .9F)); }
                    }
                    if (c.glow()) for (int i = 0; i < 9; i++) {
                        float u = (i / 9F + t * .11F) % 1;
                        if (u < from || u > to) continue;
                        double turn = i * 2.4 + t * .4;
                        c.glow(path.at(u).add(b[0].scale(Math.cos(turn) * .3 * u)).add(b[1].scale(Math.sin(turn) * .3 * u)), .16F + .3F * u, i % 3 == 0 ? hot : col, .7F);
                    }
                }
            }
            case LANCES -> {
                for (int i = 0; i < 5; i++) {
                    float u = (h - i * .55F) / 3;
                    Vec3 off = b[0].scale((hash(seed, i) - .5) * .8).add(b[1].scale((hash(seed, i + 9) - .5) * .9));
                    double long_ = .85 + .35 * hash(seed, i + 4);
                    if (u <= 0) continue;
                    if (u < 1) {
                        if (u < lo || u > hi) continue;
                        Vec3 at = path.at(u).add(off.scale(u)), d = norm(path.at(min(1, u + .05F)).subtract(path.at(u)));
                        if (c.glow()) c.glow(at, .4F, col, .5F);
                        sliver(c, at.subtract(d.scale(long_ * .6)), at.add(d.scale(long_ * .5)), .13, null, 1, i % 2 == 0 ? col : hot);
                    } else if (!inside) {
                        // They stay in whoever they struck, and break.
                        float gone = (h - i * .55F) - 3;
                        Vec3 at = foe.add(off).add(way.scale(-.15));
                        if (gone < 7) sliver(c, at.subtract(way.scale(long_ * .8)), at.add(way.scale(long_ * .3)), .13, null, 1 - smooth(5, 7, gone), i % 2 == 0 ? col : hot);
                    }
                }
            }
            case BOLT -> {
                if (lead >= .55F && h < 9) {
                    float a = (1 - smooth(4, 9, h)) * (((int) (t * 1.1F)) % 3 == 1 ? .45F : 1);
                    Vec3 p0 = path.at(lo), p1 = path.at(hi);
                    for (int i = 0; i < 2; i++) c.bolt(p0, p1, seed + i * 31 + (int) (t / 2) * 7, .16F, i == 0 ? .13F : .06F, c.soft() ? deep : i == 0 ? col : hot, a);
                    if (c.glow()) c.bolt(p0, p1, seed + (int) (t / 2) * 7, .16F, .05F, WHITE, a);
                }
            }
            case RINGS -> {
                for (int i = 0; i < 4; i++) {
                    float u = (h - i * 1.1F) / 3.4F;
                    if (u < max(lo, .02F) || u > min(hi, 1.02F)) continue;
                    float r = .22F + 1.05F * u, a = (1 - .18F * i) * smooth(0, .15F, u);
                    Vec3 at = path.at(min(1, u));
                    c.ring(at, way, r, .3F, 0, TWO_PI, c.soft() ? deep : col, .75F * a);
                    if (c.glow()) c.ring(at.add(way.scale(.04)), way, r, .08F, 0, TWO_PI, hot, .9F * a);
                }
            }
            case GRIP -> {
                // A hand's breadth of light along the way, and rings closing on them.
                float a = smooth(0, 2, h) * (1 - smooth(7, 12, h));
                Vec3[] line = new Vec3[9];
                for (int i = 0; i < 9; i++) { float u = lerp(i / 8F, lo, min(hi, max(lo, lead))); line[i] = path.at(u).add(0, .12 * sin(u * 7 - t * .8F), 0); }
                c.ribbon(line, c.soft() ? .1F : .2F, c.soft() ? deep : col, .55F * a, .55F * a);
                if (!inside && h > 2) for (int i = 0; i < 3; i++) {
                    float close = smooth(2 + i * .6F, 5 + i * .6F, h);
                    Vec3 axis = norm(new Vec3(Math.sin(i * 2.1 + t * .12), i == 0 ? 1.4 : .4, Math.cos(i * 2.1 + t * .12)));
                    c.ring(foe, axis, 1.7F - 1.05F * close, .16F, 0, TWO_PI, c.soft() ? deep : col, .85F * a);
                    if (c.glow()) c.ring(foe, axis, 1.7F - 1.05F * close, .05F, 0, TWO_PI, hot, .9F * a);
                }
            }
            case SLASHES -> {
                for (int i = 0; i < 3; i++) {
                    float s = h - i * 1.4F, u = s / 3;
                    if (u > 0 && u < 1 && u >= lo && u <= hi) {
                        Vec3 at = path.at(u), d = path.at(min(1, u + .06F)).subtract(path.at(max(0, u - .12F)));
                        Vec3 off = b[0].scale((i - 1) * .3).add(b[1].scale((i % 2) * .3 - .1));
                        sliver(c, at.add(off).subtract(d), at.add(off).add(d), .11, null, .95F, col);
                    }
                    float cut = s - 3;
                    if (inside || cut < 0 || cut > 6) continue;
                    Vec3 lean = b[0].scale(Math.cos(i * 1.15 + .5)).add(b[1].scale(Math.sin(i * 1.15 + .5)));
                    Vec3[] arc = new Vec3[9];
                    float[] w = new float[9], al = new float[9];
                    for (int j = 0; j < 9; j++) { float x = j / 4F - 1; arc[j] = foe.add(lean.scale(x * .95)).add(way.scale(-.35 - .3 * (1 - x * x))); w[j] = .13F * (1 - x * x); al[j] = (1 - cut / 6) * (cut < 1.5F && j / 8F > (cut + .3F) / 1.5F ? 0 : 1); }
                    c.ribbon(arc, w, c.soft() ? col : hot, al);
                    if (c.glow()) c.ribbon(arc, scaled(w, 2), col, scaled(al, .5F));
                }
            }
        }
        if (inside || !c.glow()) return;
        // Out of the seam, and where it lands.
        float mouthAt = fade(h - 1, 9, 1.5F, 5);
        c.glow(mouth, 1.05F, col, .75F * mouthAt); c.glow(mouth, .45F, WHITE, .6F * mouthAt);
        if (after < 0) return;
        c.glow(foe, 1.35F, col, .8F * (1 - after / 9)); c.glow(foe, .6F, WHITE, .75F * (1 - after / 5));
        c.ring(foe, way.scale(-1), .3F + easeOut(after / 9) * 1.2F, .2F, 0, TWO_PI, col, .8F * (1 - smooth(2, 10, after)));
    }
    private interface Path { Vec3 at(float u); }
    private static float[] scaled(float[] v, float k) { return WorldwalkingArt.scaled(v, k); }
    private static float min(float a, float b) { return Math.min(a, b); }
    private static float max(float a, float b) { return Math.max(a, b); }
}

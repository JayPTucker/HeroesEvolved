package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.aged.SearedArmor;
import com.jayptucker.heroesevolved.client.effects.intro.CloudMesh;
import com.jayptucker.heroesevolved.client.hole.LastCutClient;
import com.jayptucker.heroesevolved.client.hole.UndoneFilm;
import com.jayptucker.heroesevolved.endgame.LastCutGeometry;
import com.jayptucker.heroesevolved.endgame.PartingGeometry;
import com.jayptucker.heroesevolved.endgame.TriesGeometry;
import com.jayptucker.heroesevolved.endgame.UndoneGeometry;
import com.jayptucker.heroesevolved.endgame.UndoneGeometry.Part;
import com.jayptucker.heroesevolved.endgame.UndoneGeometry.Scene;
import com.jayptucker.heroesevolved.entity.client.Dragonskin;
import com.jayptucker.heroesevolved.network.LastCutPayload;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.hash;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.smooth;
import static com.jayptucker.heroesevolved.endgame.UndoneGeometry.*;
import static net.minecraft.util.Mth.*;

/**
 * The ending that nearly happened, as drawn ({@link UndoneGeometry}; {@link LastCutArt} calls this until its own beats begin): the
 * blows going in to him; his telekinesis, a hand of it for each of them and all of them hung from his two palms; the
 * throw, and the ground giving under everyone it comes down on; what Ted Sprague had in him, in his hands, coming off him in
 * waves; and the whole of it: a dome of fire along the ground, as far out as {@link UndoneGeometry#front} has it, and the rest
 * going up over everyone's heads. It stops where they stop it. All of that is worked out from the scene's own time and from nothing that has gone
 * before, so it runs back in to him as it came out. Theirs is gold, as Space-Time's always is: the cut they leave by, the
 * seam behind him they come out of, and what they come apart into.
 */
final class UndoneArt {
    private UndoneArt() {}

    private static final Vec3 SKY = new Vec3(0, 1, 0);
    private static final float[] ASH = Canvas.rgb(0xCFC79A), CHIP = Canvas.rgb(0xDBD79C), DUST = Canvas.rgb(0xB79A72),
            BLACK = Canvas.rgb(0x1C1614), EMBER = Canvas.rgb(0xFF4A0C), HEAT = Canvas.rgb(0xFF9330), WHITE_HOT = Canvas.rgb(0xFFF2D2), HIDE = Canvas.rgb(0x2A2230), SOOT = Canvas.rgb(0x9C948C);

    /** Every pass, {@code u} on the film's own clock. */
    static void draw(Canvas c, LastCutPayload cut, float u, float comfort) {
        Scene scene = cut.undone();
        Vec3 him = cut.ground();
        float s = scene(u);
        double far = far(scene, him);
        boolean again = again(u);
        if (!again) blows(c, scene, him, s);
        if (s > GRAB - 4 && s < THROW + 26) held(c, cut, u, s);
        if (!again && s > THROW - 5) thrown(c, scene, him, s, comfort);
        if (!again && s > GLOW - 2 && s < BLAST + 6) burning(c, him, s, comfort);
        if (!again && s >= WAVE && s < BLAST + 10) for (int i = 0; i < WAVES; i++) wave(c, him, UndoneGeometry.wave(i, s), i, comfort);
        if (!again && s > GLOW) reached(c, scene, him, s, far, way(scene, him, cut.facing()));
        if (!again && s > BLAST) blast(c, him, s, far, scene.witness().rest().y, way(scene, him, cut.facing()), comfort);
        time(c, cut, u, comfort);
    }

    private static Vec3 way(Scene scene, Vec3 him, Vec3 facing) { return LastCutGeometry.facing(him, scene.witness().rest(), facing); }

    // ------------------------------------------------------------------ on him, and in his hand

    /** Each blow, as it lands: a short hard flash of light on that side of him, chips of his hide, and the dust it shakes off him. */
    private static void blows(Canvas c, Scene scene, Vec3 him, float s) {
        if (s < scene.upon() || s > GRAB + 8) return;
        for (Part p : scene.parts()) {
            float x = positiveModulo(s - lag(p) - LANDS, BLOW), at = s - x;
            if (at < scene.upon() + 1 || at > GRAB - 3) continue;
            int seed = p.who() * 31 + (int) at;
            Vec3 out = LastCutGeometry.facing(him, p.spot(), SKY), hit = him.add(out.scale(.34)).add(0, .95 + .55 * hash(seed, 1), 0);
            if (x < 5) {
                Radiance.glow(c, hit, .5F * (1 - x / 7), WHITE_HOT, 1 - x / 5, .8F, .5F, hash(seed, 2));
                Radiance.hoop(c, hit, out, .12F + .16F * x, .07F, 0, TWO_PI, HEAT, .8F * (1 - x / 5), .3F, .7F, hash(seed, 3));
            }
            InheritanceArt.chips(c, hit, out.add(0, .3, 0), x, 12, 5, .2F, .06F, HIDE, seed);
            InheritanceArt.dust(c, hit, .05F, .5F, x, 12, 4, .2F, .3F, ASH, seed);
        }
    }

    /** All of them in it: from both his palms, and out of it when he throws them, or when somebody else has made him let go. */
    private static void held(Canvas c, LastCutPayload cut, float u, float s) {
        Entity sylar = LastCutClient.sylar();
        if (sylar == null) return;
        boolean again = again(u);
        Scene scene = cut.undone();
        Vec3 him = cut.ground(), front = toward(scene, him, cut.facing()), left = SKY.cross(front);
        // Ticks since he no longer has them, below 0 while he does.
        float loose = again ? u - DROPS : s - THROW;
        if (again && loose > 26) return;
        for (int hand = 0; hand < 2; hand++) {
            Vec3 palm = palm(c, sylar, him, front, hand == 0);
            if (c.glow()) {
                float on = loose < 0 ? smooth(GRAB - 4, GRAB, s) : 1 - smooth(0, 5, loose);
                c.glow(palm, .16F + .1F * on, KineticArt.BLUSH, .6F * on);
            }
        }
        for (Part p : scene.parts()) {
            // Whoever is on that side of him hangs from that hand.
            boolean right = LastCutGeometry.facing(him, p.mark(), front).dot(left) < 0;
            hand(c, scene, p, him, palm(c, sylar, him, front, right), u, s, loose, again);
        }
    }

    private static void hand(Canvas c, Scene scene, Part p, Vec3 him, Vec3 palm, float u, float s, float loose, boolean again) {
        float since = s - GRAB + 3, clock = c.time() + p.who() * 7;
        if (since < 0) return;
        Vec3 body = UndoneGeometry.at(scene, p, him, loose > 0 ? again ? DROPS : THROW : u), chest = body.add(0, 1.1, 0), way = chest.subtract(palm);
        float out = smooth(0, 3, since), shut = smooth(2, 5, since);
        if (loose <= 0) {
            float hard = 1 - smooth(HELD, HELD + 14, s), wrung = again ? 0 : smooth(THROW - 8, THROW - 1, s);
            GripArt.strands(c, palm, palm.add(way.scale(out)), way.scale(out), clock, out * (.15F + .6F * Math.max(hard, wrung)), .35F + .65F * Math.max(hard, wrung));
            if (shut > 0) GripArt.fist(c, body, way.reverse(), way.reverse(), shut, .5F * Math.max(hard, wrung), .24F + .5F * hard, clock);
            float closed = s - GRAB;
            if (!again && closed >= 0 && closed < 9) GripArt.flung(c, chest, way.normalize(), closed / 9);
        } else if (loose < 12) {
            // Thrown, it opens at once and goes with them; let go of, the fingers come apart where they are.
            float fade = .7F * (1 - loose / 12);
            Vec3 on = again ? body : body.add(LastCutGeometry.facing(him, p.mark(), SKY).scale(.35 * loose));
            GripArt.fist(c, on, way.reverse(), way.reverse(), 1 - .8F * smooth(0, again ? 7 : 3, loose), 0, .8F * fade * fade, clock);
            GripArt.strands(c, palm.lerp(chest, .5F * loose / 12), chest.subtract(0, .5 * loose / 12, 0), way.scale(1 - .5 * loose / 12), clock, .5F * fade * fade, 0);
        }
        float hoist = s - HOIST, down = again ? u - DROPS - FALLS : -1;
        if (!again && hoist >= 0 && hoist < 24) InheritanceArt.dust(c, p.mark(), .2F, 1.3F, hoist, 24, 6, .34F, .3F, ASH, p.who());
        if (down >= 0 && down < 22) InheritanceArt.dust(c, p.mark(), .3F, 1.5F, down, 22, 8, .4F, .34F, ASH, p.who() + 3);
        // What came up off the ground with them, turning under their feet for as long as he has them, and falling after.
        if (c.solid() && hoist > 0 && loose < 9) for (int i = 0; i < 7; i++) {
            float up = smooth(i * .8F, 12 + i * .8F, hoist), turn = hash(71 + p.who(), i) * TWO_PI + clock * (.012F + .012F * hash(72, i)), r = .35F + .55F * hash(73 + p.who(), i), size = .03F + .05F * hash(74, i);
            double high = -.05 + up * (.12 + .9 * hash(76 + p.who(), i) + .05 * sin(clock * .07F + i * 1.9F));
            if (loose > 0) high = Math.max(-.05, high - .05 * loose * loose);
            c.box(p.mark().add(cos(turn) * r, high, sin(turn) * r), size, size * .8F, size, clock * .02F + i, clock * .014F * (i % 2 == 0 ? 1 : -1), i, CHIP, 1);
        }
    }

    /** One of his open hands as it was last drawn, or about where it is. */
    private static Vec3 palm(Canvas c, Entity him, Vec3 at, Vec3 front, boolean right) {
        Vec3 drawn = Dragonskin.drawn(him.getId(), right ? Dragonskin.Point.RIGHT_CLAW : Dragonskin.Point.LEFT_CLAW), feet = him.getPosition(c.partial);
        if (drawn != null && drawn.distanceToSqr(feet) < 9) return drawn;
        return at.add(front.scale(.4)).add(SKY.cross(front).scale(right ? -.5 : .5)).add(0, 1.95, 0);
    }

    // ------------------------------------------------------------------ thrown

    /** The push off him, a wall of pressed air and the island's dust in front of it; and the ground where each of them hits it, and along the way they roll. */
    private static void thrown(Canvas c, Scene scene, Vec3 him, float s, float comfort) {
        float x = s - THROW;
        if (x < 0) {
            // Drawn in, first.
            if (c.glow()) c.glow(him.add(0, 1.3, 0), .5F + 1.1F * (-x / 5), KineticArt.ORCHID, .5F * smooth(-5, -1, x));
            return;
        }
        if (x < 22) {
            float k = 1 - (float) Math.pow(1 - x / 22, 2.2), fade = 1 - x / 22, r = .8F + 17 * k;
            if (c.glow()) {
                c.shell(him.add(0, .2, 0), r, r * .62F, r, HALF_PI, KineticArt.ORCHID, .3F * fade * fade * comfort, .1F, Canvas.PLAIN, 0);
                Radiance.hoop(c, him.add(0, .35, 0), SKY, r, .5F, 0, TWO_PI, KineticArt.BLUSH, .9F * fade, .5F, .5F, .3F);
            }
            Refraction.band(c, him.add(0, .8, 0), SKY, r * .82F, r * 1.05F, 1.1F, .9F * fade, .3F, .1F, fade);
            InheritanceArt.dust(c, him, .8F, 17, x, 30, 26, .9F, .5F, ASH, 501);
        }
        for (Part p : scene.parts()) {
            boolean one = p == scene.witness();
            float since = s - touches(p), roll = roll(p);
            if (since < 0 || since > roll + 40) continue;
            Vec3 way = p.rest().subtract(p.land());
            way = way.horizontalDistanceSqr() < .01 ? LastCutGeometry.facing(him, p.land(), SKY) : way.normalize();
            float hard = one ? 1.5F : .8F;
            InheritanceArt.dust(c, p.land(), .2F, 1.7F * hard, since, 26, one ? 14 : 8, .45F * hard, .5F, ASH, p.who() + 11);
            bits(c, p.land().add(0, .1, 0), way.add(0, .8, 0), since, one ? 18 : 6, .3F * hard, .09F * hard, p.who() + 17);
            // Off the ground again and again, and all the way along it.
            int puffs = one ? 13 : 4;
            for (int i = 1; i <= puffs; i++) {
                float at = roll * .8F * i / puffs, old = since - at;
                if (old < 0 || old > 20) continue;
                Vec3 on = p.land().lerp(p.rest(), 1 - Math.pow(1 - at / roll, 2.1));
                InheritanceArt.dust(c, on, .15F, (one ? 1.3F : .8F) * (1 - .5F * at / roll), old, 20, 5, .34F * hard, .42F, ASH, p.who() + 40 + i);
            }
        }
    }

    /** Bits of the ground, thrown up and down again. */
    private static void bits(Canvas c, Vec3 at, Vec3 way, float t, int n, float fast, float size, int seed) {
        if (!c.solid() || t >= 26) return;
        for (int i = 0; i < n; i++) {
            Vec3 v = way.normalize().add(1.2 * (hash(seed, i * 5) - .5), .9 * hash(seed, i * 5 + 1), 1.2 * (hash(seed, i * 5 + 2) - .5)).scale(fast * (.5 + .8 * hash(seed, i * 5 + 3)));
            float s = size * (.6F + .9F * hash(seed, i * 5 + 4)) * (1 - smooth(16, 26, t)), spin = t * (.25F + .35F * hash(seed, i));
            c.box(at.add(v.x * t, Math.max(-.05, v.y * t - .022 * t * t), v.z * t), s, s * .5F, s * .8F, spin, spin * 1.3F, spin * .4F, CHIP, 1);
        }
    }

    // ------------------------------------------------------------------ what Ted Sprague had

    /** A little nearer whoever looks on, or farther: a star hides what is behind it, and what is just where it is comes through it in stripes. */
    private static Vec3 off(Canvas c, Vec3 at, double nearer) { return at.add(c.camera().subtract(at).normalize().scale(nearer)); }

    /** It in him: his hands first; then his chest, and out through all of him, until he can't be looked at. */
    private static void burning(Canvas c, Vec3 him, float s, float comfort) {
        Entity sylar = LastCutClient.sylar();
        if (sylar == null) return;
        float on = glow(s), hands = smooth(GLOW, GLOW + 14, s), beat = .8F + .2F * sin(s * .55F), in = smooth(BLAST - 11, BLAST - 1, s), gone = 1 - smooth(BLAST, BLAST + 5, s);
        Vec3 chest = him.add(0, 1.25, 0);
        for (int i = 0; i < 2; i++) {
            Vec3 palm = Dragonskin.drawn(sylar.getId(), i == 0 ? Dragonskin.Point.RIGHT_CLAW : Dragonskin.Point.LEFT_CLAW);
            if (palm == null || palm.distanceToSqr(him) > 9) continue;
            Radiance.star(c, palm, (.07F + .13F * hands + .1F * on) * beat, hands * gone, .55F + .45F * on, .3F, i * .4F);
            Radiance.corona(c, off(c, palm, -.04), null, .1F, .35F + 1.1F * on, HEAT, .8F * hands * gone, .7F, 1, .2F + i * .37F);
            Radiance.glow(c, off(c, palm, .04), .5F + .7F * on, EMBER, .7F * hands * gone, .5F, .4F, i * .3F);
        }
        float r = .18F + .5F * on * (1 - .55F * in);
        // (Light through his coat, and no ball of it: a star hides what is behind it, and he leans, so his coat cut it in two.)
        Radiance.glow(c, off(c, chest, .34), r * 2.4F * beat, on < .5F ? HEAT : WHITE_HOT, smooth(.08F, .5F, on) * gone * comfort, .85F, .3F, .7F);
        Radiance.corona(c, off(c, chest, -.04), null, .1F, 1.1F + 3.4F * on * (1 - .6F * in), HEAT, smooth(.05F, .4F, on) * gone * comfort, .8F, 1, .5F);
        Radiance.glow(c, off(c, chest, .36), 1.2F + 3.8F * on, EMBER, .6F * on * beat * gone * comfort, .45F, .5F, .9F);
        Radiance.rays(c, chest, SKY, .3F, 3 + 9 * on, 1.4F, HEAT, .55F * on * on * gone * comfort, 7, .7F, .15F);
        Radiance.lamp(c, chest.add(0, .3, 0), 5 + 30 * on, on < .5F ? HEAT : WHITE_HOT, (.5F * hands + 2.4F * on * beat) * gone, true, 0, .4F);
        // It draws what is round him in as it goes back into him.
        if (in > 0 && s < BLAST && c.glow()) for (int i = 0; i < 18; i++) {
            float a = hash(611, i) * TWO_PI, own = positiveModulo(in * 1.6F + hash(612, i), 1), far = 5 * (1 - own);
            Vec3 dir = new Vec3(cos(a), .7 * hash(613, i) - .1, sin(a)), at = chest.add(dir.scale(far));
            c.ribbon(new Vec3[]{at.add(dir.scale(1.1)), at.add(dir.scale(.5)), at}, new float[]{.02F, .07F, .11F}, HEAT, new float[]{0, .5F * in, in});
        }
        // Ash off the ground round him, standing up into it.
        if (c.solid() && on > .1F) for (int i = 0; i < 40; i++) {
            float a = hash(621, i) * TWO_PI, r2 = 1 + 6.5F * hash(622, i), up = positiveModulo(s * (.012F + .012F * hash(623, i)) + hash(624, i), 1), size = .025F + .05F * hash(625, i);
            c.box(him.add(cos(a) * r2, up * 3.4, sin(a) * r2), size * (1 - up), size * .7F * (1 - up), size * (1 - up), s * .05F + i, s * .04F * (i % 2 == 0 ? 1 : -1), i, CHIP, 1);
        }
    }

    /** One of them, {@code r} out: a shell of it, its bright foot on the ground, and the ground's own dust thrown up by it. */
    private static void wave(Canvas c, Vec3 him, float r, int i, float comfort) {
        if (r < 0 || r > 104) return;
        float thin = (1 - .62F * smooth(34, 70, r)) * (1 - smooth(82, 104, r)) * (.65F + .1F * i), high = Math.min(r * .8F, 7 + r * .12F);
        if (c.glow()) {
            c.shell(him.add(0, .1, 0), r, high, r, HALF_PI, HEAT, .34F * thin * comfort, .06F, Canvas.PLAIN, 0);
            Radiance.hoop(c, him.add(0, .3, 0), SKY, r, .55F + .02F * r, 0, TWO_PI, WHITE_HOT, thin, .55F, .9F, .2F + i * .17F);
            Radiance.hoop(c, him.add(0, .7, 0), SKY, r * .985F, 1.2F + .03F * r, 0, TWO_PI, EMBER, .55F * thin, .7F, .5F, .4F + i * .17F);
        }
        Refraction.band(c, him.add(0, 1.2, 0), SKY, r * .9F, r * 1.02F, 1.4F, .8F * thin, .3F, .1F, thin);
        if (c.soft()) {
            int n = clamp((int) (r * 2.2F), 10, 54);
            for (int j = 0; j < n; j++) {
                float a = (j + .7F * hash(700 + i, j)) * TWO_PI / n, size = .3F + Math.min(1.5F, .045F * r) * (.7F + .6F * hash(710 + i, j)), back = r - (.5F + 1.2F * hash(720 + i, j));
                if (back < .4F) continue;
                Vec3 at = him.add(cos(a) * back, size * .35, sin(a) * back);
                if (at.distanceToSqr(c.camera()) < 2) continue;
                c.cloud(at, size * 1.3F, size * .7F, size * 1.3F, j, r * .05F + j, .32F * thin, Shades.smoke(c, DUST, .28F * thin));
            }
        }
    }

    // ------------------------------------------------------------------ the whole of it

    /** Going up over everyone's heads: how high the middle of it is and how far across half of it is, {@code x} ticks after he goes. */
    private static float rises(float x) { return 9 + 60 * (1 - (float) Math.exp(-x / 26)) + .12F * x; }
    private static float swells(float x) { return 40 * (1 - (float) Math.exp(-x / 13)) + .1F * x; }

    private static void blast(Canvas c, Vec3 him, float s, double far, double low, Vec3 out, float comfort) {
        float x = s - BLAST, r = front(s, far);
        Vec3 looks = new Vec3(net.minecraft.client.Minecraft.getInstance().gameRenderer.getMainCamera().getLookVector());
        dome(c, him, r, x, out, far, him.y - low, looks);
        cap(c, him, r, x, looks);
        float y = rises(x), wide = swells(x);
        if (c.glow()) {
            // The light it all stands in.
            Radiance.glow(c, him.add(0, y, 0), wide * 3.4F, HEAT, .8F * comfort, .25F, .25F, .4F);
            Radiance.hoop(c, him.add(0, .35, 0), SKY, r + .25F, .5F + .012F * r, 0, TWO_PI, WHITE_HOT, 1, .8F, 1, .2F);
            Radiance.hoop(c, him.add(0, 1.1, 0), SKY, r + .1F, 1.5F + .02F * r, 0, TWO_PI, HEAT, .7F * comfort, .9F, .8F, .7F);
            // The air shoved out ahead of it, up and away over the island.
            float w = 5 + x * 1.9F, gone = 1 - smooth(12, 60, x);
            if (gone > 0) c.shell(him.add(0, y * .4, 0), w, w, w, PI, WHITE_HOT, .13F * gone * comfort, .02F, Canvas.PLAIN, 0, 40, 96);
            // Its embers, ahead of it.
            for (int i = 0; i < 90; i++) {
                float a = atan(out) + (hash(801, i) - .5F) * (i < 60 ? 28 / Math.max(5, r) : TWO_PI), lead = .4F + 3.4F * hash(802, i) * hash(803, i), up = .2F + 4.5F * hash(804, i) * hash(805, i);
                Vec3 at = him.add(Math.sin(a) * (r + lead), up + .25 * Math.sin(x * .09 + i), Math.cos(a) * (r + lead)), way = new Vec3(Math.sin(a), .25 * (hash(806, i) - .3), Math.cos(a));
                float size = .02F + .035F * hash(807, i);
                c.ribbon(new Vec3[]{at.subtract(way.scale(.12 + .5 * hash(808, i))), at}, new float[]{0, size}, HEAT, new float[]{0, .95F});
            }
        }
        Radiance.lamp(c, him.add(0, Math.min(y, 9 + r * .3F), 0), 26 + 1.1F * r, WHITE_HOT, 3.2F, false, 0, .4F);
        // All of the island, from over it.
        Radiance.lamp(c, him.add(0, y * .8F, 0), 40 + 2.4F * wide, HEAT, 1.7F * smooth(0, 10, x), false, 0, .2F);
        // On whoever it is about to have.
        Radiance.lamp(c, him.add(out.scale(Math.max(1, r - 1))).add(0, 2.4, 0), 15, HEAT, 2.6F, true, 0, .7F);
    }
    private static float atan(Vec3 way) { return (float) Math.atan2(way.x, way.z); }

    /** Whether a billow of it is worth drawing: not round the lens, nor behind it. */
    private static boolean seen(Canvas c, Vec3 at, float size, Vec3 looks) {
        Vec3 from = at.subtract(c.camera());
        double far = from.length();
        return far > size * 1.25 && (far < size * 2.5 || from.dot(looks) > far * .3 - size);
    }

    /** The largest a billow of the wall gets, and how far to either side of the way it is going there are any. */
    private static final float BILLOW = 5, SIDES = 66;

    /** Along the ground: a wall of fire on a dome, billow over billow, burning at the foot of it and in its hollows, soot where it has burnt out. */
    private static void dome(Canvas c, Vec3 him, float r, float x, Vec3 out, double far, double falls, Vec3 looks) {
        if (!c.solid()) return;
        // (The island falls away toward its edge, and it keeps to the ground.)
        him = him.subtract(0, falls * smooth(.3F, .9F, (float) (r / far)), 0);
        // (A ball at first; then the ground has it, and it spreads out wider than it is high.)
        float high = r < 9 ? r : 9 + (r - 9) * .3F, mid = atan(out);
        float size = Math.min(BILLOW, r * .21F), apart = size * 1.16F, slack = size * 1.12F;
        for (int row = 0; ; row++) {
            float y = size * (.42F + .92F * row), left = smooth(0, size, high - y + size * .5F);
            if (left <= 0) break;
            float round = Math.max(0, r - slack) * sqrt(Math.max(0, 1 - y * y / ((high + size) * (high + size))));
            int n = (int) (Math.min(PI * Math.max(round, .01F), SIDES) / apart);
            for (int i = -n; i <= n; i++) {
                int id = 5000 + row * 400 + i;
                float a = mid + (i + (row % 2) * .5F + .4F * (hash(821, id) - .5F)) * apart / Math.max(round, .2F), boil = .22F * size * sin(x * .045F + id * 2.1F);
                float big = size * (.86F + .3F * hash(822, id)) * left;
                // (None of them out before the front itself: close to, that is made of far finer ones.)
                float reach = Math.min(round + boil, Math.max(0, r - 1.2F * big));
                Vec3 at = him.add(sin(a) * reach, y, cos(a) * reach);
                if (!seen(c, at, big, looks)) continue;
                float hot = clamp(1.02F - .3F * y / high - .0012F * x + .3F * (hash(823, id) - .5F), .2F, 1);
                c.cloud(at, big, big * .92F, big, id, x * .006F * (id % 2 == 0 ? 1 : -1) + id, 1, fire(hot, x, 1.6F / Math.max(1, size)));
            }
        }
        // Close to, it is made of far more than that: before the lens and whoever it is coming for, in the size a body can be measured by.
        if (r < 6) return;
        float grown = smooth(6, 12, r), across = 1.7F;
        Vec3 side = SKY.cross(out), lens = c.camera().subtract(him);
        // (By where the lens is round it, for the ones it has first; and by the way they were thrown, for the one it stops short of.)
        double angle = r > far * .4 ? 0 : Math.atan2(lens.dot(side), lens.dot(out));
        int step = Math.round((float) (angle * r / across));
        for (int row = 0; row < 9; row++) for (int i = -14; i <= 14; i++) {
            int id = i + step + 400 + row * 137;
            float y = .3F + row * 1.22F + .05F * row * row + .3F * hash(833, id);
            if (y > high * .85F) continue;
            float a = mid + (i + step + (row % 2) * .5F + .4F * (hash(831, id) - .5F)) * across / r, big = (.8F + .65F * hash(832, id)) * grown * (1 + .1F * row);
            float back = (r - big) * sqrt(Math.max(0, 1 - y * y / (high * high))) + .22F * sin(x * .05F + id);
            Vec3 at = him.add(sin(a) * back, y, cos(a) * back);
            if (!seen(c, at, big, looks)) continue;
            c.cloud(at, big, big * .92F, big, id, x * .009F * (id % 2 == 0 ? 1 : -1) + id, 1, fire(clamp(1.04F - .07F * row + .4F * (hash(834, id) - .5F), .22F, 1), x, 1.5F));
        }
    }

    /** The rest of it, over all of that: a ball of fire going up on its own stalk, and rolling over. */
    private static void cap(Canvas c, Vec3 him, float r, float x, Vec3 looks) {
        if (!c.solid()) return;
        float y = rises(x), wide = swells(x), turns = smooth(18, 100, x);
        int n = 72;
        for (int i = 0; i < n; i++) {
            float k = (i + .5F) / n, phi = (float) Math.acos(1 - 2 * k), theta = i * 2.39996F, ring = i * TWO_PI * .618034F, roll = hash(841, i) * TWO_PI - x * .02F;
            float major = wide * .74F, minor = wide * .4F, rr = major + minor * .8F * cos(roll);
            Vec3 ball = new Vec3(sin(phi) * cos(theta), cos(phi) * .85, sin(phi) * sin(theta)).scale(wide * .7), torus = new Vec3(cos(ring) * rr, minor * .8F * sin(roll), sin(ring) * rr);
            float size = wide * (.27F + .1F * hash(842, i));
            Vec3 at = him.add(0, y, 0).add(ball.lerp(torus, turns));
            if (!seen(c, at, size, looks)) continue;
            // (Under it, and where it rolls in on itself, it still burns.)
            float hot = clamp(.98F - .0028F * x - .3F * turns * (.5F + .5F * (float) (at.y - him.y - y) / Math.max(1, minor)) + .24F * (hash(843, i) - .5F), .16F, 1);
            c.cloud(at, size, size * .9F, size, 200 + i, x * .004F + i, 1, fire(hot, x, .2F));
        }
        // The stalk, out of the dome (and no wider there than it).
        float foot = (r < 9 ? r : 9 + (r - 9) * .3F) * .55F, top = y - wide * .25F;
        if (top > foot) for (int i = 0; i < 22; i++) {
            float k = i / 21F, thick = 2 + .15F * wide, size = lerp(smooth(0, .3F, k), Math.min(thick, r * .9F), thick * (1.05F + .35F * k * k));
            Vec3 at = him.add(.3 * size * sin(i * 1.9F + x * .02F), lerp(k, foot, top), .3 * size * cos(i * 2.3F + x * .017F));
            if (seen(c, at, size, looks)) c.cloud(at, size, size * 1.15F, size, 260 + i, x * .012F * (i % 2 == 0 ? 1 : -1), 1, fire(clamp(.9F - .25F * k - .002F * x + .3F * (hash(844, i) - .5F), .14F, 1), x, .5F));
        }
    }

    /**
     * Fire with soot in it, lit by nothing but itself: {@code hot} (0 to 1) is how much of it still burns, and what does shows
     * through what doesn't in seams and hollows, {@code fine} of them to a block, that crawl as it turns over.
     */
    private static CloudMesh.Shade fire(float hot, float x, float fine) {
        float f = fine * 1.9F, g = fine * 4.3F, up = x * .035F;
        return (nx, ny, nz, bump, wx, wy, wz, rgb) -> {
            float n = sin(wx * f + 1.7F * sin(wz * f * .7F)) * sin((wy - up) * f * 1.1F + 1.3F * sin(wx * f * .6F)) * sin(wz * f + 1.5F * sin(wy * f * .8F)), m = sin(wx * g + wy * g * .7F) * sin(wz * g - wy * g * .6F + up);
            float h = clamp(hot * (.74F + .34F * Math.max(0, -ny) + bump * 1.5F) + (.34F * n + .13F * m) * (1.15F - .5F * hot), 0, 1);
            // Black, deep red, orange, gold, white.
            if (h < .3F) mix(rgb, h / .3F, .055F, .035F, .035F, .42F, .075F, .015F);
            else if (h < .52F) mix(rgb, (h - .3F) / .22F, .42F, .075F, .015F, 1, .33F, .045F);
            else if (h < .76F) mix(rgb, (h - .52F) / .24F, 1, .33F, .045F, 1, .72F, .24F);
            else mix(rgb, (h - .76F) / .24F, 1, .72F, .24F, 1, .97F, .84F);
        };
    }
    private static void mix(float[] rgb, float k, float r0, float g0, float b0, float r1, float g1, float b1) {
        rgb[0] = r0 + (r1 - r0) * k; rgb[1] = g0 + (g1 - g0) * k; rgb[2] = b0 + (b1 - b0) * k;
    }

    // ------------------------------------------------------------------ on them

    /** What there is of it where the one who watches is, all the way out there: its light on them and what the wind of it brings; and what comes off everyone it has. */
    private static void reached(Canvas c, Scene scene, Vec3 him, float s, double far, Vec3 out) {
        Vec3 rest = scene.witness().rest(), lamp = rest.subtract(out.scale(8)).add(0, 4.5, 0);
        float x = s - BLAST, pass = 0;
        for (int i = 0; i < WAVES; i++) { float w = UndoneGeometry.wave(i, s); if (w > 0) pass = Math.max(pass, 1 - Math.min(1, Math.abs(w - (float) far) / 9)); }
        float light = x < 0 ? .75F * glow(s) + 1.1F * pass : 1.5F + 1.7F * smooth(0, 5, x) * (1 - smooth(5, 30, x)) + 1.6F * smooth(40, STOP - BLAST, x);
        Radiance.lamp(c, lamp, 21, x < 0 ? HEAT : WHITE_HOT, light, true, 0, .8F);
        // Ash and sparks going by them, with it.
        float blown = moved(s) - WAVE;
        if (blown > 0 && (c.solid() || c.glow())) {
            Vec3 side = SKY.cross(out);
            float on = smooth(0, 40, blown);
            for (int i = 0; i < 70; i++) {
                float fast = .28F + .5F * hash(852, i), along = positiveModulo(blown * fast + 17 * hash(851, i), 17) - 11, fade = smooth(-11, -7, along) * (1 - smooth(3, 6, along)) * on;
                double wide = 7 * (hash(853, i) - .5) + .3 * Math.sin(blown * .1 + i), up = .15 + 3.2 * hash(854, i) + .2 * Math.sin(blown * .13 + 2 * i);
                Vec3 at = rest.add(out.scale(along)).add(side.scale(wide)).add(0, up, 0);
                fade *= clear(c, at);
                if (i % 3 == 0) {
                    if (c.solid()) { float size = (.02F + .035F * hash(855, i)) * fade; c.box(at, size, size * .5F, size, blown * .2F + i, blown * .13F, i, CHIP, 1); }
                } else if (c.glow()) {
                    float size = (.012F + .022F * hash(856, i)) * fade;
                    c.ribbon(new Vec3[]{at.subtract(out.scale(.12 + .5 * fast)), at}, new float[]{0, size}, i % 2 == 0 ? HEAT : EMBER, new float[]{0, .95F * fade});
                }
            }
        }
        // Everyone else, going to ash: off the side of them away from it, as each bit of them goes.
        if (x > 0) for (Part p : scene.parts()) if (p != scene.witness() && burnt(scene, p, him, s) > .05F) ashes(c, scene, p, him, s);
        if (s > SEARS) flakes(c, rest, out, s);
    }

    /** 0 for what is right before the lens, where a flake would fill the picture, to 1 a block and a half off. */
    private static float clear(Canvas c, Vec3 at) { return smooth(.5F, 1.5F, (float) at.distanceTo(c.camera())); }

    /** What they wear going, a flake at a time, out of the holes burning in it ({@link SearedArmor}) and away behind them: lit as it leaves, then black. */
    private static void flakes(Canvas c, Vec3 rest, Vec3 out, float s) {
        Vec3 left = out.cross(SKY);
        for (int i = 0; i < 130; i++) {
            float age = s - lerp(hash(871, i), SEARS + 17, SEARED + 4), life = age / 46;
            if (age < 0 || life >= 1) continue;
            Vec3 on = on(rest, left, out, i, .9);
            Vec3 now = on.add(out.scale(age * (.02 + .045 * hash(873, i)))).add(0, .5 * life * hash(874, i) + .1 * Math.sin(life * 4 + i) * life, 0).add(left.scale((hash(875, i) - .5) * 1.1 * life));
            // (None of it across the lens.)
            float size = (.016F + .034F * hash(876, i) * hash(877, i)) * (1 - life * life) * clear(c, now);
            boolean lit = age < 8 + 16 * hash(878, i);
            if (c.solid()) c.box(now, size, size * .35F, size * (.6F + .8F * hash(879, i)), age * .16F + i, age * .11F, i * 1.7F, lit ? i % 4 == 0 ? HEAT : EMBER : BLACK, 1);
            else if (lit && c.glow()) c.glow(now, size * 3.4F, HEAT, .7F * (1 - age / 24));
        }
    }

    /** Somewhere in one of the holes, on somebody at {@code rest} who has their back {@code out}, bent down to {@code tall} of their height. */
    private static Vec3 on(Vec3 rest, Vec3 left, Vec3 out, int i, double tall) {
        Vec3 hole = SearedArmor.hole(i % SearedArmor.holes());
        // (Out of a helmet by the side of it, and not across the face in it.)
        if (hole.y > 1.6) hole = new Vec3(Math.signum(hole.x) * .4, hole.y, .06);
        return rest.add(left.scale(hole.x + .3 * (hash(882, i) - .5))).add(0, tall * (hole.y + .3 * (hash(883, i) - .5)), 0).add(out.scale(hole.z));
    }

    /** What the last of them has on them, and the one who came back with it (who is the same one): a thread or two of smoke off what is left of their armour, and a spark now and then still coming out of it. */
    static void smoulders(Canvas c, Vec3 at, Vec3 out, float u, float shown) {
        Vec3 left = SKY.cross(out.reverse());
        if (shown <= 0) return;
        if (c.glow()) for (int i = 0; i < 4; i++) {
            Vec3 from = on(at, left, out, i == 3 ? 5 : i, 1);
            Vec3[] way = new Vec3[9];
            float[] wide = new float[9], a = new float[9];
            for (int k = 0; k < way.length; k++) {
                float up = k / 8F, bends = up * up * .16F;
                way[k] = from.add(left.scale(bends * Math.sin(up * 5 - u * .11 + i * 2))).add(out.scale(.05 + bends * Math.cos(up * 4 - u * .09 + i))).add(0, up * (.7 + .3 * hash(891, i)), 0);
                wide[k] = .012F + .05F * up;
                a[k] = .2F * shown * smooth(0, .15F, up) * (1 - up);
            }
            c.ribbon(way, wide, SOOT, a);
        }
        for (int i = 0; i < 9; i++) {
            float span = 22 + 14 * hash(892, i), own = u - TriesGeometry.ALL + span * hash(893, i), age = positiveModulo(own, span), life = age / span, size = .013F * (1 - life);
            int id = 9 + i + 40 * (int) (own / span);
            Vec3 now = on(at, left, out, id, 1).add(left.scale(.35 * life * (hash(894, id) - .5))).add(0, .3 * life - .9 * life * life, 0);
            if (c.solid()) c.box(now, size, size, size, age * .2F, age * .1F, id, HEAT, 1);
            else if (c.glow()) c.glow(now, size * 5, EMBER, .8F * (1 - life) * shown);
        }
    }

    private static void ashes(Canvas c, Scene scene, Part p, Vec3 him, float s) {
        if (!c.solid() && !c.glow()) return;
        Vec3 way = LastCutGeometry.facing(him, p.rest(), SKY), side = SKY.cross(way);
        // How far gone they were, going back from now, a tick and a half of the scene at a time.
        float[] was = new float[30];
        for (int k = 0; k < was.length; k++) was[k] = burnt(scene, p, him, s - 1.5F * k);
        for (int i = 0; i < 110; i++) {
            // (Off the skin first, and then off the bones.)
            float at = i < 80 ? .12F + .85F * hash(861 + p.who(), i) : 1 + .95F * hash(861 + p.who(), i);
            if (was[0] < at || was[was.length - 1] >= at) continue;
            int k = 0;
            while (was[k + 1] >= at) k++;
            float age = 1.5F * (k + (was[k] - at) / Math.max(1e-4F, was[k] - was[k + 1])), life = age / 42, h = .15F + 1.65F * hash(862 + p.who(), i);
            if (life >= 1) continue;
            Vec3 on = p.rest().add(side.scale((hash(863 + p.who(), i) - .5) * (h > .75 && h < 1.4 ? .9 : .45))).add(0, h, 0);
            Vec3 now = on.add(way.scale(.1 + age * (.022 + .03 * hash(864, i)))).add(0, .25 * Math.sin(life * 3 + i) * life + .4 * life * hash(865, i), 0).add(side.scale(.22 * Math.sin(age * .12 + i) * life));
            float size = (.028F + .045F * hash(866, i)) * (1 - life * life);
            boolean lit = age < 9 + 9 * hash(867, i);
            if (c.solid()) c.box(now, size, size * .45F, size, age * .11F + i, age * .07F, i * 1.7F, lit ? EMBER : BLACK, 1);
            else if (lit && i % 2 == 0) c.glow(now, size * 3, HEAT, .6F * (1 - age / 18));
        }
    }

    // ------------------------------------------------------------------ theirs

    /** Everything of Space-Time's in it. */
    private static void time(Canvas c, LastCutPayload cut, float u, float comfort) {
        Scene scene = cut.undone();
        Vec3 him = cut.ground(), rest = scene.witness().rest();
        // It stops: a ring of it out of their two hands, over the face of the fire.
        float stopped = u - STOP;
        if (stopped > -2 && stopped < 28) {
            Vec3 back = LastCutGeometry.facing(rest, him, cut.facing().reverse()), hands = rest.add(back.scale(.75)).add(0, 1.35, 0);
            float open = 1 - (float) Math.pow(1 - clamp((stopped + 2) / 10, 0, 1), 3), shown = 1 - smooth(4, 13, stopped);
            face(c, hands.add(back.scale(.5)), back, 2.3F * open, 0, shown * comfort);
            if (stopped < 14) Radiance.glow(c, hands, 1.6F, LastCutArt.GOLD, (1 - stopped / 14) * comfort, .7F, .4F, .3F);
            if (c.glow() && stopped < 26) c.ring(rest.add(0, .06, 0), SKY, .4F + 9 * smooth(0, 26, stopped), .1F, 0, TWO_PI, LastCutArt.GOLD, .8F * (1 - stopped / 26));
        }
        // And runs back: the clock of it round where he is, all the way out, its hands going the wrong way.
        if (u > REWIND - 4 && u < RETURN + 6) {
            float k = clamp((u - REWIND) / (RETURN - REWIND), 0, 1), fade = smooth(REWIND - 4, REWIND + 5, u) * (1 - smooth(RETURN - 4, RETURN + 6, u)), radius = lerp(k * k * (3 - 2 * k), (float) far(scene, him) * .8F, 7);
            if (c.glow()) {
                Vec3 floor = him.add(0, .25, 0);
                c.ring(floor, SKY, radius, .008F * radius, 0, TWO_PI, LastCutArt.GOLD, .95F * fade);
                c.ring(floor, SKY, radius * .86F, .006F * radius, 0, TWO_PI, LastCutArt.AMBER, .8F * fade);
                for (int i = 0; i < 12; i++) c.spoke(floor, SKY, i * TWO_PI / 12, radius * .88F, radius * .98F, (i % 3 == 0 ? .008F : .004F) * radius, LastCutArt.PALE, .9F * fade);
                c.spoke(floor, SKY, -k * TWO_PI * 5, .5F, radius * .8F, .004F * radius, LastCutArt.PALE, fade);
                c.spoke(floor, SKY, -k * TWO_PI * .42F, .5F, radius * .55F, .006F * radius, LastCutArt.GOLD, fade);
            }
        }
        // Every other time they tried, in the middle of it.
        TriesArt.draw(c, cut, u, comfort);
        // The cut they go by; and the one they come by.
        float leaves = u - LEAVES + 3;
        if (leaves >= 0 && leaves < 12) LastCutArt.seam(c, rest, leaves, comfort);
        Vec3 out = behind(scene, him, cut.facing());
        if (c.glow()) LastCutArt.seam(c, LastCutGeometry.front(him, out), u - ARRIVES + 2, comfort);
        if (u >= STABS - 2 && u < CLEAR) blade(c, cut, him.add(out.scale(PartingGeometry.step(u))), out, u, comfort);
    }

    /** Whoever came back, for as long as they are here (LastCutArt draws it over the last cut's own): still smoking; and then going. */
    static void later(Canvas c, LastCutPayload cut, float u, float comfort) {
        Entity them = UndoneFilm.later();
        float p = u - LEAD - cut.parts();
        if (u < ARRIVES || p > PartingGeometry.NEVER + 14 || them == null && p < PartingGeometry.NEVER) return;
        Vec3 at = them == null ? PartingGeometry.stands(cut.ground(), behind(cut.undone(), cut.ground(), cut.facing()), cut.facing(), side(cut), u, p) : them.getPosition(c.partial);
        // Away from whoever they are turned to: the way the fire was on them.
        Vec3 out = them instanceof net.minecraft.world.entity.LivingEntity body ? Vec3.directionFromRotation(0, body.getPreciseBodyRotation(c.partial)).reverse() : cut.facing().reverse();
        smoulders(c, at, out, u, smooth(ARRIVES, ARRIVES + 8, u) * (1 - smooth(PartingGeometry.GOES, PartingGeometry.GOES + 14, p)));
        if (p >= PartingGeometry.GOES) never(c, at, out, p, comfort);
    }
    private static Vec3 side(LastCutPayload cut) { return cut.company().cast() == com.jayptucker.heroesevolved.endgame.ReckoningGeometry.Cast.NONE ? SKY.cross(cut.facing()).normalize() : cut.company().to(); }

    /** A clock's face standing in the air at {@code at}, across {@code way}. */
    static void face(Canvas c, Vec3 at, Vec3 way, float r, float turned, float a) {
        if (!c.glow() || r < .05F || a <= .01F) return;
        c.ring(at, way, r, .05F, 0, TWO_PI, LastCutArt.GOLD, a);
        c.ring(at, way, r * .84F, .02F, 0, TWO_PI, LastCutArt.AMBER, .8F * a);
        for (int i = 0; i < 12; i++) c.spoke(at, way, i * TWO_PI / 12, r * .87F, r * .97F, i % 3 == 0 ? .06F : .03F, LastCutArt.PALE, a);
        c.spoke(at, way, turned, .05F, r * .74F, .03F, LastCutArt.PALE, a);
        c.spoke(at, way, turned / 12 + 1.1F, .05F, r * .5F, .05F, LastCutArt.GOLD, a);
    }

    /** Through him from behind: the last cut's own blade, on its places, from the other side. */
    private static void blade(Canvas c, LastCutPayload cut, Vec3 him, Vec3 out, float u, float comfort) {
        LastCutArt.steel(c, cut, him, out, thrust(u));
        Vec3 along = LastCutGeometry.along(out), tip = LastCutGeometry.grip(him, out, thrust(u)).add(along.scale(LastCutGeometry.BLADE));
        float since = u - STABS;
        if (since >= -1 && since < 8) {
            float gleam = 1 - Math.max(0, since) / 8;
            if (c.glow()) { c.glow(tip, .5F + .5F * gleam, LastCutArt.WHITE, .8F * gleam * comfort); c.line(tip.subtract(along.scale(.25)), tip.add(along.scale(.06)), .05F, LastCutArt.WHITE, 0, gleam * comfort); }
            Radiance.hoop(c, tip.subtract(along.scale(.3)), along, .1F + .09F * Math.max(0, since), .07F, 0, TWO_PI, LastCutArt.GOLD, gleam, .3F, .6F, .3F);
        }
        InheritanceArt.chips(c, tip.subtract(along.scale(.35)), along.add(0, .3, 0), since, 18, 10, .3F, .07F, HIDE, 903);
    }

    /** Nobody was ever there: they, and the sword, go to flakes of their own light, from the feet up, and there is nothing in the air to say so ({@code p} into the parting). */
    private static void never(Canvas c, Vec3 at, Vec3 out, float p, float comfort) {
        float x = p - PartingGeometry.GOES, on = 1 - smooth(PartingGeometry.NEVER, PartingGeometry.NEVER + 14, p);
        Radiance.glow(c, at.add(0, 1.1, 0), 1.5F, LastCutArt.GOLD, .4F * smooth(0, 8, x) * on * comfort, .4F, .5F, .2F);
        if (!c.glow()) return;
        Vec3 side = SKY.cross(out);
        for (int i = 0; i < 130; i++) {
            float h = 1.85F * hash(911, i), leaves = (PartingGeometry.NEVER - PartingGeometry.GOES) * (h / 1.85F * .75F + .2F * hash(912, i)), age = x - leaves;
            if (age < 0 || age > 18) continue;
            float k = age / 18, wide = h > 1.4F ? .24F : h > .75F ? .42F : .2F, turn = hash(913, i) * TWO_PI;
            Vec3 from = at.add(side.scale((hash(914, i) - .5) * 2 * wide)).add(out.scale((hash(915, i) - .5) * .3)).add(0, h, 0);
            Vec3 now = from.add(0, .5 * k + .5 * k * k, 0).add(side.scale(.3 * k * Math.sin(turn + 3 * k))).add(out.scale(.35 * k));
            float size = (.03F + .05F * hash(916, i)) * (1 - k);
            Vec3 lies = new Vec3(Math.cos(turn + age * .2), .6, Math.sin(turn + age * .2)).normalize().scale(size);
            c.ribbon(new Vec3[]{now.subtract(lies), now.add(lies)}, new float[]{size, size * .7F}, i % 3 == 0 ? LastCutArt.PALE : LastCutArt.GOLD, new float[]{1 - k, 1 - k});
        }
    }
}

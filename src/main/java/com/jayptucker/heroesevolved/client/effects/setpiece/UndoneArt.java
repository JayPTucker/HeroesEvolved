package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.effects.intro.CloudMesh;
import com.jayptucker.heroesevolved.client.hole.LastCutClient;
import com.jayptucker.heroesevolved.client.hole.UndoneFilm;
import com.jayptucker.heroesevolved.endgame.LastCutGeometry;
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
    private static final float[] ASH = Canvas.rgb(0xCFC79A), CHIP = Canvas.rgb(0xDBD79C), SOOT = Canvas.rgb(0x3A2C26), DUST = Canvas.rgb(0xB79A72),
            EMBER = Canvas.rgb(0xFF4A0C), HEAT = Canvas.rgb(0xFF9330), WHITE_HOT = Canvas.rgb(0xFFF2D2), HIDE = Canvas.rgb(0x2A2230);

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
        if (!again && s > BLAST) blast(c, him, s, far, way(scene, him, cut.facing()), comfort);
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
            InheritanceArt.chips(c, p.land().add(0, .1, 0), way.add(0, .8, 0), since, 26, one ? 18 : 6, .3F * hard, .09F * hard, CHIP, p.who() + 17);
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

    // ------------------------------------------------------------------ what Ted Sprague had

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
            Radiance.corona(c, palm, null, .1F, .35F + 1.1F * on, HEAT, .8F * hands * gone, .7F, 1, .2F + i * .37F);
            Radiance.glow(c, palm, .5F + .7F * on, EMBER, .7F * hands * gone, .5F, .4F, i * .3F);
        }
        float r = .18F + .5F * on * (1 - .55F * in);
        Radiance.star(c, chest, r * beat, smooth(.08F, .35F, on) * gone, .5F + .5F * on, .4F * (1 - on), .7F);
        Radiance.corona(c, chest, null, r, 1.1F + 3.4F * on * (1 - .6F * in), HEAT, smooth(.05F, .4F, on) * gone * comfort, .8F, 1, .5F);
        Radiance.glow(c, chest, 1.2F + 3.8F * on, EMBER, .6F * on * beat * gone * comfort, .45F, .5F, .9F);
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
        if (r < 0 || r > 92) return;
        float thin = (1 - smooth(34, 92, r)) * (.65F + .1F * i), high = Math.min(r * .8F, 7 + r * .12F);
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
    private static float rises(float x) { return 7 + 36 * (1 - (float) Math.exp(-x / 26)) + .16F * x; }
    private static float swells(float x) { return 24 * (1 - (float) Math.exp(-x / 13)) + .1F * x; }

    private static void blast(Canvas c, Vec3 him, float s, double far, Vec3 out, float comfort) {
        float x = s - BLAST, r = front(s, far);
        dome(c, him, r, x, out, far);
        cap(c, him, r, x);
        float y = rises(x), wide = swells(x);
        if (c.glow()) {
            // The light it all stands in.
            Radiance.glow(c, him.add(0, y, 0), wide * 3.2F, HEAT, .55F * comfort, .3F, .3F, .4F);
            Radiance.hoop(c, him.add(0, .35, 0), SKY, r + .25F, .5F + .012F * r, 0, TWO_PI, WHITE_HOT, 1, .8F, 1, .2F);
            Radiance.hoop(c, him.add(0, 1.1, 0), SKY, r + .1F, 1.5F + .02F * r, 0, TWO_PI, HEAT, .7F * comfort, .9F, .8F, .7F);
            // The air shoved out ahead of it, up and away over the island.
            float w = 5 + x * 1.5F, gone = 1 - smooth(20, 74, x);
            if (gone > 0) c.shell(him.add(0, y * .4, 0), w, w, w, PI, WHITE_HOT, .16F * gone * comfort, .04F, Canvas.PLAIN, 0);
            // Its embers, ahead of it.
            for (int i = 0; i < 90; i++) {
                float a = atan(out) + (hash(801, i) - .5F) * (i < 60 ? 28 / Math.max(5, r) : TWO_PI), lead = .4F + 3.4F * hash(802, i) * hash(803, i), up = .2F + 4.5F * hash(804, i) * hash(805, i);
                Vec3 at = him.add(Math.sin(a) * (r + lead), up + .25 * Math.sin(x * .09 + i), Math.cos(a) * (r + lead)), way = new Vec3(Math.sin(a), .25 * (hash(806, i) - .3), Math.cos(a));
                float size = .02F + .035F * hash(807, i);
                c.ribbon(new Vec3[]{at.subtract(way.scale(.12 + .5 * hash(808, i))), at}, new float[]{0, size}, HEAT, new float[]{0, .95F});
            }
        }
        Radiance.lamp(c, him.add(0, Math.min(y, 9 + r * .3F), 0), 26 + 1.1F * r, WHITE_HOT, 3.2F, false, 0, .4F);
        // On whoever it is about to have.
        Radiance.lamp(c, him.add(out.scale(Math.max(1, r - 1))).add(0, 2.4, 0), 15, HEAT, 2.6F, true, 0, .7F);
    }
    private static float atan(Vec3 way) { return (float) Math.atan2(way.x, way.z); }

    /** Along the ground: billows of fire on a dome, burning at the foot of it and in its hollows, smoke where it has burnt out. */
    private static void dome(Canvas c, Vec3 him, float r, float x, Vec3 out, double far) {
        if (!c.solid()) return;
        // (A ball at first; then the ground has it, and it spreads out wider than it is high.)
        float high = r < 9 ? r : 9 + (r - 9) * .3F;
        int[] round = {34, 28, 20, 11, 1};
        float[] lift = {.05F, .34F, .66F, 1.02F, HALF_PI}, over = {0, .1F, .5F, .2F, 0};
        for (int row = 0; row < round.length; row++) for (int i = 0; i < round[row]; i++) {
            int id = row * 40 + i;
            float a = (i + over[row] + .5F * hash(821, id)) * TWO_PI / round[row], up = lift[row], boil = .06F * sin(x * .045F + id * 2.1F), size = r * (.185F + .06F * hash(822, id)) * (row == 0 ? .85F : 1.1F);
            float reach = (r - size * .8F) * cos(up) * (1 + boil);
            Vec3 at = him.add(sin(a) * reach, sin(up) * high * .92 + (row == 0 ? size * .15 : 0), cos(a) * reach);
            if (at.distanceToSqr(c.camera()) < size * size * 1.4) continue;
            float hot = clamp((row == 0 ? 1.0F : row == 1 ? .78F : .55F) + .3F * (hash(823, id) - .5F) - .0022F * x, .12F, 1);
            c.cloud(at, size, size * .9F, size, id, x * .006F * (i % 2 == 0 ? 1 : -1) + id, 1, fire(c, hot));
        }
        // Close to, it is made of far more than that: before the lens and whoever it is coming for, in the size a body can be measured by.
        if (r < 6) return;
        float grown = smooth(6, 12, r), across = 1.7F;
        Vec3 side = SKY.cross(out), lens = c.camera().subtract(him);
        double looks = lens.dot(side), ahead = lens.dot(out);
        // (By where the lens is round it, for the ones it has first; and by the way they were thrown, for the one it stops short of.)
        double angle = r > far * .4 ? 0 : Math.atan2(looks, ahead);
        int step = Math.round((float) (angle * r / across));
        for (int row = 0; row < 5; row++) for (int i = -11; i <= 11; i++) {
            int id = i + step + 400 + row * 37;
            float a = atan(out) + (i + step + (row % 2) * .5F + .4F * (hash(831, id) - .5F)) * across / r, size = (.85F + .7F * hash(832, id)) * grown * (1 + .16F * row);
            float back = r - size * .75F - row * row * .17F + .22F * sin(x * .05F + id), y = .35F + row * 1.35F + .3F * hash(833, id);
            if (y > high * .8F) continue;
            Vec3 at = him.add(sin(a) * back, y, cos(a) * back);
            if (at.distanceToSqr(c.camera()) < size * size * 1.6) continue;
            c.cloud(at, size, size * .92F, size, id, x * .009F * (id % 2 == 0 ? 1 : -1) + id, 1, fire(c, clamp(1.02F - .13F * row + .35F * (hash(834, id) - .5F), .2F, 1)));
        }
    }

    /** The rest of it, over all of that: a ball of fire going up on its own stalk, and rolling over. */
    private static void cap(Canvas c, Vec3 him, float r, float x) {
        if (!c.solid()) return;
        float y = rises(x), wide = swells(x), turns = smooth(18, 100, x);
        int n = 34;
        for (int i = 0; i < n; i++) {
            float k = (i + .5F) / n, phi = (float) Math.acos(1 - 2 * k), theta = i * 2.39996F, ring = i * TWO_PI / n, roll = hash(841, i) * TWO_PI - x * .02F;
            float major = wide * .72F, minor = wide * .4F, rr = major + minor * .8F * cos(roll);
            Vec3 ball = new Vec3(sin(phi) * cos(theta), cos(phi) * .85, sin(phi) * sin(theta)).scale(wide * .62), torus = new Vec3(cos(ring) * rr, minor * .75F * sin(roll), sin(ring) * rr);
            float size = wide * lerp(turns, .44F, .36F) * (.85F + .3F * hash(842, i)), hot = clamp(1 - .0035F * x - turns * .3F * (.5F + .5F * cos(roll)) + .2F * (hash(843, i) - .5F), .1F, 1);
            c.cloud(him.add(0, y, 0).add(ball.lerp(torus, turns)), size, size * .9F, size, 200 + i, x * .004F + i, 1, fire(c, hot));
        }
        // The stalk, out of the dome.
        float top = y - wide * .3F, foot = (r < 9 ? r : 9 + (r - 9) * .3F) * .8F;
        if (top > foot) for (int i = 0; i < 12; i++) {
            float k = (i + .5F) / 12, size = (2.4F + .16F * wide) * (1.35F - .6F * sin(k * PI)) * smooth(0, 6, x);
            Vec3 at = him.add(1.1 * sin(i * 1.9F + x * .02F), lerp(k, foot, top), 1.1 * cos(i * 2.3F + x * .017F));
            c.cloud(at, size, size * 1.4F, size, 260 + i, x * .012F * (i % 2 == 0 ? 1 : -1), 1, fire(c, clamp(.82F - .002F * x + .25F * (hash(844, i) - .5F), .1F, 1)));
        }
    }

    /** Fire that has soot in it: by its own heat, white where it is deepest in and dark at its edges. */
    private static CloudMesh.Shade fire(Canvas c, float hot) { return Shades.smoke(c, SOOT, hot); }

    // ------------------------------------------------------------------ theirs

    /** Everything of Space-Time's in it. */
    private static void time(Canvas c, LastCutPayload cut, float u, float comfort) {
        Scene scene = cut.undone();
        Vec3 him = cut.ground(), rest = scene.witness().rest();
        // It stops: a ring of it out of their two hands, over the face of the fire.
        float stopped = u - STOP;
        if (stopped > -2 && stopped < REWIND - STOP + 6) {
            Vec3 back = LastCutGeometry.facing(rest, him, cut.facing().reverse()), hands = rest.add(back.scale(.75)).add(0, 1.35, 0);
            float open = 1 - (float) Math.pow(1 - clamp((stopped + 2) / 10, 0, 1), 3), fade = 1 - smooth(REWIND - STOP - 4, REWIND - STOP + 4, stopped), shown = (.35F + .65F * (1 - smooth(4, 26, stopped))) * fade;
            face(c, hands.add(back.scale(.5)), back, 2.3F * open, 0, shown * comfort);
            if (stopped < 14) Radiance.glow(c, hands, 1.6F, LastCutArt.GOLD, (1 - stopped / 14) * comfort, .7F, .4F, .3F);
            if (c.glow() && stopped < 26) c.ring(rest.add(0, .06, 0), SKY, .4F + 9 * smooth(0, 26, stopped), .1F, 0, TWO_PI, LastCutArt.GOLD, .8F * (1 - stopped / 26));
        }
        // And runs back: the clock of it round where he is, all the way out, its hands going the wrong way.
        if (u > REWIND - 4 && u < RETURN + 6) {
            float k = clamp((u - REWIND) / (RETURN - REWIND), 0, 1), fade = smooth(REWIND - 4, REWIND + 5, u) * (1 - smooth(RETURN - 4, RETURN + 6, u)), radius = lerp(k * k * (3 - 2 * k), (float) far(scene, him) * .8F, 7);
            if (c.glow()) {
                Vec3 floor = him.add(0, .25, 0);
                c.ring(floor, SKY, radius, .014F * radius, 0, TWO_PI, LastCutArt.GOLD, .95F * fade);
                c.ring(floor, SKY, radius * .86F, .006F * radius, 0, TWO_PI, LastCutArt.AMBER, .8F * fade);
                for (int i = 0; i < 12; i++) c.spoke(floor, SKY, i * TWO_PI / 12, radius * .88F, radius * .98F, (i % 3 == 0 ? .016F : .008F) * radius, LastCutArt.PALE, .9F * fade);
                c.spoke(floor, SKY, -k * TWO_PI * 5, .5F, radius * .8F, .008F * radius, LastCutArt.PALE, fade);
                c.spoke(floor, SKY, -k * TWO_PI * .42F, .5F, radius * .55F, .013F * radius, LastCutArt.GOLD, fade);
            }
        }
        // The cut they go by; and the one they come by.
        float leaves = u - LEAVES + 3;
        if (leaves >= 0 && leaves < 12) LastCutArt.seam(c, rest, leaves, comfort);
        Vec3 out = behind(scene, him, cut.facing()), at = LastCutGeometry.front(him, out);
        if (c.glow()) LastCutArt.seam(c, at, u - ARRIVES + 2, comfort);
        if (u >= STABS - 2 && u < NEVER) blade(c, cut, him, out, u, comfort);
        if (u >= GOES && u < NEVER + 14) never(c, at, out, u, comfort);
    }

    /** A clock's face standing in the air at {@code at}, across {@code way}. */
    private static void face(Canvas c, Vec3 at, Vec3 way, float r, float turned, float a) {
        if (!c.glow() || r < .05F || a <= .01F) return;
        c.ring(at, way, r, .05F, 0, TWO_PI, LastCutArt.GOLD, a);
        c.ring(at, way, r * .84F, .02F, 0, TWO_PI, LastCutArt.AMBER, .8F * a);
        for (int i = 0; i < 12; i++) c.spoke(at, way, i * TWO_PI / 12, r * .87F, r * .97F, i % 3 == 0 ? .06F : .03F, LastCutArt.PALE, a);
        c.spoke(at, way, turned, .05F, r * .74F, .03F, LastCutArt.PALE, a);
        c.spoke(at, way, turned / 12 + 1.1F, .05F, r * .5F, .05F, LastCutArt.GOLD, a);
    }

    /** Through him from behind: the last cut's own blade, on its places, from the other side. */
    private static void blade(Canvas c, LastCutPayload cut, Vec3 him, Vec3 out, float u, float comfort) {
        float there = there(u);
        if (there > .5F) LastCutArt.steel(c, cut, him, out, thrust(u));
        Vec3 along = LastCutGeometry.along(out), tip = LastCutGeometry.grip(him, out, thrust(u)).add(along.scale(LastCutGeometry.BLADE));
        float since = u - STABS;
        if (since >= -1 && since < 8) {
            float gleam = 1 - Math.max(0, since) / 8;
            if (c.glow()) { c.glow(tip, .5F + .5F * gleam, LastCutArt.WHITE, .8F * gleam * comfort); c.line(tip.subtract(along.scale(.25)), tip.add(along.scale(.06)), .05F, LastCutArt.WHITE, 0, gleam * comfort); }
            Radiance.hoop(c, tip.subtract(along.scale(.3)), along, .1F + .09F * Math.max(0, since), .07F, 0, TWO_PI, LastCutArt.GOLD, gleam, .3F, .6F, .3F);
        }
        InheritanceArt.chips(c, tip.subtract(along.scale(.35)), along.add(0, .3, 0), since, 18, 10, .3F, .07F, HIDE, 903);
    }

    /** Nobody was ever there: they, and the sword, go to flakes of their own light, from the feet up, and there is nothing in the air to say so. */
    private static void never(Canvas c, Vec3 at, Vec3 out, float u, float comfort) {
        Entity them = UndoneFilm.later();
        float x = u - GOES, on = 1 - smooth(NEVER, NEVER + 14, u);
        if (them == null && u < NEVER) return;
        Radiance.glow(c, at.add(0, 1.1, 0), 1.5F, LastCutArt.GOLD, .4F * smooth(0, 8, x) * on * comfort, .4F, .5F, .2F);
        if (!c.glow()) return;
        Vec3 side = SKY.cross(out);
        for (int i = 0; i < 130; i++) {
            float h = 1.85F * hash(911, i), leaves = (NEVER - GOES) * (h / 1.85F * .75F + .2F * hash(912, i)), age = x - leaves;
            if (age < 0 || age > 18) continue;
            float k = age / 18, wide = h > 1.4F ? .24F : h > .75F ? .42F : .2F, turn = hash(913, i) * TWO_PI;
            Vec3 from = at.add(side.scale((hash(914, i) - .5) * 2 * wide)).add(out.scale((hash(915, i) - .5) * .3)).add(0, h, 0);
            Vec3 p = from.add(0, .5 * k + .5 * k * k, 0).add(side.scale(.3 * k * Math.sin(turn + 3 * k))).add(out.scale(.35 * k));
            float size = (.03F + .05F * hash(916, i)) * (1 - k);
            Vec3 lies = new Vec3(Math.cos(turn + age * .2), .6, Math.sin(turn + age * .2)).normalize().scale(size);
            c.ribbon(new Vec3[]{p.subtract(lies), p.add(lies)}, new float[]{size, size * .7F}, i % 3 == 0 ? LastCutArt.PALE : LastCutArt.GOLD, new float[]{1 - k, 1 - k});
        }
    }
}

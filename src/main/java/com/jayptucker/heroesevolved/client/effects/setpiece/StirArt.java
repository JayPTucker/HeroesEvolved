package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.BodyTrace;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.reborn.Stirring.When;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.smooth;
import static com.jayptucker.heroesevolved.client.effects.setpiece.SunbornShapes.SUN;

/**
 * Aurora and Sunborn stirring under somebody's skin before either is awake ({@code reborn/Stirring}). Aurora is a ribbon of
 * green and violet that winds round the body; Sunborn is gold light that runs along the limbs themselves. Both are laid on the
 * body as it was drawn ({@link BodyTrace}), so they lie down with it in the crater and lift with its arms.
 * <ul>
 *   <li>{@link When#CRATER}: the ribbon runs once up and round and goes out; the gold rolls from head to foot and goes out.</li>
 *   <li>{@link When#DAWN}: two ribbons stay for a breath or two; the gold climbs the arms, and drains away.</li>
 *   <li>{@link When#CALL}: low, on the forearms, and it doesn't go out: each showing fades in over the last one's end.</li>
 * </ul>
 */
final class StirArt {
    /** {@link When#CALL} fades in and out over this many ticks, which is how long two showings of it overlap. */
    private static final float OVER = 20;
    /** How far a limb's skin lies off its bone, and a little over. */
    private static final double SKIN = .19;

    private StirArt() {}

    static void draw(Canvas c, Active a, float t) {
        if (c.solid() || !(a.bound(c) instanceof LivingEntity body) || !body.isAlive() || body.isInvisible()) return;
        When when = When.values()[Math.clamp(a.seed() >> 1, 0, When.values().length - 1)];
        if (t < 0 || t >= when.ticks) return;
        boolean gold = (a.seed() & 1) == 1;
        BodyTrace.follow(body);
        BodyTrace.Limbs l = ConjureArt.self(body) ? null : BodyTrace.of(body);
        if (l == null && !ConjureArt.self(body)) return;
        float seed = body.getId() % 17 * .41F;
        switch (when) {
            case CRATER -> {
                if (l == null) { low(c, body, null, gold, .8F * bell(t / when.ticks), seed); return; }
                if (gold) wave(c, l, t / when.ticks, seed); else ribbon(c, l, t / when.ticks, seed);
            }
            case DAWN -> {
                float env = smooth(0, 22, t) * (1 - smooth(when.ticks - 38, when.ticks, t));
                if (l == null) { low(c, body, null, gold, env, seed); return; }
                if (gold) climb(c, l, smooth(4, 46, t) * (1 - smooth(when.ticks - 34, when.ticks - 4, t)), seed);
                else {
                    Vec3 feet = feet(l), up = l.crown.subtract(feet);
                    float turn = t * .045F;
                    wind(c, feet.subtract(up.scale(.04)), l.crown.add(up.scale(.1)), .5, 0, 1, 1.35F, turn, .42F, .85F * env, seed);
                    wind(c, feet.subtract(up.scale(.04)), l.crown.add(up.scale(.02)), .42, 0, 1, 1.2F, turn + 3.4F, .3F, .6F * env, seed + 2);
                    Radiance.lamp(c, l.chest, 4.5F, GREEN, .5F * env, true, 0, seed);
                }
            }
            case CALL -> low(c, body, l, gold, Math.min(unit(t / OVER), unit((when.ticks - t) / OVER)), seed);
        }
    }

    private static float bell(float k) { return Mth.sin(Mth.PI * unit(k)); }
    private static Vec3 feet(BodyTrace.Limbs l) { return l.foot[0].lerp(l.foot[1], .5); }

    // =====================================================================================================
    // Aurora's
    // =====================================================================================================

    /** Once up and round the body from its feet, its tail after it, and out. */
    private static void ribbon(Canvas c, BodyTrace.Limbs l, float k, float seed) {
        Vec3 feet = feet(l), up = l.crown.subtract(feet);
        float head = 1.65F * AuroraShapes.easeOut(k / .82F), env = smooth(0, .08F, k) * (1 - smooth(.62F, 1, k));
        wind(c, feet.subtract(up.scale(.06)), l.crown.add(up.scale(.12)), .52, Math.max(0, head - .8F), Math.min(1, head), 1.6F, .6F, .46F, env, seed);
        wind(c, feet.subtract(up.scale(.06)), l.crown.add(up.scale(.04)), .44, Math.max(0, head - .95F), Math.min(1, head - .12F), 1.6F, 3.5F, .3F, .7F * env, seed + 3);
        Radiance.lamp(c, feet.lerp(l.crown, unit(head - .3F)), 4, GREEN, .7F * env, true, 0, seed);
    }

    /** A ribbon of aurora winding round the line from {@code from} to {@code to}, {@code r} off it: the stretch of it between {@code a} and {@code b}, {@code high} along the line. */
    static void wind(Canvas c, Vec3 from, Vec3 to, double r, float a, float b, float turns, float turn, float high, float alpha, float seed) {
        if (alpha <= .01F || b - a < .03F) return;
        Vec3 axis = to.subtract(from);
        Vec3[] basis = across(axis);
        int n = steps(c, from, Math.max(10, (int) (34 * (b - a) * Math.max(1, turns))));
        Vec3[] path = new Vec3[n + 1];
        for (int i = 0; i <= n; i++) {
            float u = Mth.lerp(i / (float) n, a, b);
            path[i] = on(from.add(axis.scale(u)), basis, turn + u * turns * Mth.TWO_PI, r * (.72 + .28 * Mth.sin(Mth.PI * unit(u))) * (1 + .05 * Mth.sin(u * 17 + clock(c) * .13F)));
        }
        streamer(c, path, norm(axis), k -> high * (.45F + .55F * Mth.sin(Mth.PI * k)), clock(c), look().rows(4).open(Math.max(2, n / 5)).rayMin(.4F).alpha(alpha).seed(seed).flow(.012F, 2));
    }

    // =====================================================================================================
    // Sunborn's
    // =====================================================================================================

    /** Every limb as a line, from the crown and the shoulders out. */
    private static List<Vec3[]> lines(BodyTrace.Limbs l) {
        List<Vec3[]> out = new ArrayList<>();
        Vec3 neck = l.shoulder[0].lerp(l.shoulder[1], .5);
        for (int side = 0; side < 2; side++) {
            out.add(fine(neck, l.shoulder[side], l.elbow[side], l.hand[side]));
            out.add(fine(l.crown, neck.lerp(l.shoulder[side], .3), l.hip[side], l.knee[side], l.foot[side]));
        }
        return out;
    }
    /** The same line in short pieces. */
    static Vec3[] fine(Vec3... points) {
        int each = 5;
        Vec3[] out = new Vec3[(points.length - 1) * each + 1];
        for (int i = 0; i < out.length; i++) { int s = Math.min(i / each, points.length - 2); out[i] = points[s].lerp(points[s + 1], (i - s * each) / (double) each); }
        return out;
    }

    /** {@code line} lifted off the bone toward whoever is looking: light run down the middle of a limb is hidden inside it. */
    static Vec3[] skin(Canvas c, Vec3[] line) {
        Vec3 eye = c.camera();
        Vec3[] out = new Vec3[line.length];
        for (int i = 0; i < line.length; i++) out[i] = line[i].add(eye.subtract(line[i]).normalize().scale(SKIN));
        return out;
    }

    /** Gold rolls over them from head to foot, and out. */
    private static void wave(Canvas c, BodyTrace.Limbs l, float k, float seed) {
        Vec3 feet = feet(l), axis = l.crown.subtract(feet);
        double long2 = axis.lengthSqr();
        float at = 1.2F - 1.5F * unit(k / .85F), env = smooth(0, .06F, k) * (1 - smooth(.8F, 1, k));
        int i = 0;
        for (Vec3[] line : lines(l)) {
            float[] w = new float[line.length], a = new float[line.length];
            for (int j = 0; j < line.length; j++) {
                float u = (float) (line[j].subtract(feet).dot(axis) / long2), d = u - at;
                // A sharp front, and a longer glow behind it.
                float lit = (float) Math.exp(-d * d / (d < 0 ? .006 : .06));
                w[j] = .17F + .1F * lit;
                a[j] = env * lit;
            }
            Radiance.plasma(c, skin(c, line), w, a, SUN, .4F, .55F, seed + i++);
        }
        Vec3 front = feet.add(axis.scale(Math.clamp(at, 0, 1)));
        Radiance.glow(c, front, .95F, SUN, .6F * env, .22F, .5F, seed);
        Radiance.lamp(c, front, 4.5F, SUN, .9F * env, true, 0, seed);
    }

    /** The light climbs both arms as far as {@code far} (0 to 1), and is drunk at the heart. */
    private static void climb(Canvas c, BodyTrace.Limbs l, float far, float seed) {
        if (far <= .01F) return;
        for (int side = 0; side < 2; side++) gold(c, skin(c, fine(l.hand[side], l.elbow[side], l.shoulder[side], l.chest)), 1.15F * far, .16F, .95F, seed + side);
        Radiance.glow(c, l.chest, .55F, SUN, .45F * smooth(.7F, 1, far), .2F, .4F, seed);
        Radiance.lamp(c, l.chest, 4, SUN, .6F * far, true, 0, seed);
    }
    /** Gold along {@code line} from its beginning, {@code far} of the way (0 to 1), its front the brightest. */
    static void gold(Canvas c, Vec3[] line, float far, float wide, float alpha, float seed) {
        if (alpha <= .01F || far <= .01F) return;
        float[] w = new float[line.length], a = new float[line.length];
        for (int j = 0; j < line.length; j++) {
            float u = j / (line.length - 1F), behind = far - u;
            a[j] = alpha * unit(behind * 7) * (.55F + .45F * (float) Math.exp(-behind * 5)) * (.85F + .15F * Mth.sin(u * 9 - clock(c) * .5F));
            w[j] = wide * (.8F + .6F * (float) Math.exp(-behind * 6));
        }
        Radiance.plasma(c, line, w, a, SUN, .35F, .7F, seed);
    }

    // =====================================================================================================
    // Low, on the forearms
    // =====================================================================================================

    /** On both forearms, theirs or your own. */
    private static void low(Canvas c, LivingEntity body, BodyTrace.@Nullable Limbs l, boolean gold, float env, float seed) {
        if (env <= .01F) return;
        for (int side = 0; side < 2; side++) {
            Vec3 elbow, hand;
            if (l != null) { elbow = l.elbow[side]; hand = l.hand[side]; }
            else {
                // Your own, in your own view: from the bottom corner of it to your hand.
                boolean main = (body.getMainArm() == HumanoidArm.RIGHT) == (side == 0);
                hand = AuroraShapes.hand(c, body, main);
                Vec3 look = body.getViewVector(c.partial()), right = Vec3.directionFromRotation(0, body.getViewYRot(c.partial()) + 90), up = right.cross(look).normalize();
                elbow = hand.subtract(look.scale(.3)).subtract(up.scale(.26)).add(right.scale(side == 0 ? .1 : -.1));
            }
            float breath = .8F + .2F * Mth.sin(clock(c) * .11F + side);
            if (gold) {
                Vec3[] arm = fine(elbow, elbow.lerp(hand, .5), hand);
                gold(c, l == null ? arm : skin(c, arm), 1.2F, l == null ? .035F : .13F, .62F * env * breath, seed + side);
                Radiance.glow(c, hand, l == null ? .14F : .3F, SUN, .4F * env * breath, .15F, .4F, seed + side);
            } else {
                wind(c, elbow, hand.add(hand.subtract(elbow).scale(.25)), l == null ? .09 : .16, 0, 1, 1.5F, clock(c) * .05F + side * 2.5F, l == null ? .06F : .13F, .8F * env * breath, seed + side);
            }
        }
        if (l != null) Radiance.lamp(c, l.chest, 3, gold ? SUN : GREEN, .22F * env, false, 0, seed);
    }
}

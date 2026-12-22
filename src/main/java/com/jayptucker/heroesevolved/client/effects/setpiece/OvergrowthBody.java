package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.BodyTrace;
import com.jayptucker.heroesevolved.client.ClientPlants;
import com.jayptucker.heroesevolved.client.ClientReserves;
import com.jayptucker.heroesevolved.client.ClientReserves.Held;
import com.jayptucker.heroesevolved.overgrowth.GrowthGeometry;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;

import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.clock;
import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.easeOut;
import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.hand;
import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.norm;
import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.unit;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.OvergrowthShapes.*;
import static com.jayptucker.heroesevolved.overgrowth.OvergrowthService.*;
import static net.minecraft.util.Mth.*;

/**
 * What lasts as long as the server says it does: every plant ({@link OvergrowthPlants}), and an Overgrowth's own body as it
 * goes on growing with them. Leaves on the shoulders from Level 10, flowers opening in their footprints from Level 20, a
 * crown of short boughs from Level 30; a seed being fed in the palm; three buds; boughs standing out of the back in Gone
 * Wild and, left too long, the tree they turn into. The rings of bark on their arms, and the bark that climbs the rest of
 * them, are {@code client/BarkSkin}'s, on the skin itself.
 */
final class OvergrowthBody {
    private OvergrowthBody() {}

    /** How long this one has been Gone Wild and how far their boughs are out, eased here because nothing else needs it. */
    private static final class Wild { double since = -1; float out, before; long tick; }
    private static final Map<Integer, Wild> WILD = new HashMap<>();
    private record Print(Vec3 at, float yaw, double born) {}
    private static final Map<Integer, ArrayDeque<Print>> PRINTS = new HashMap<>();
    private static final int PRINT = 70;

    static boolean live() { return ClientPlants.any() || ClientReserves.any("overgrowth"); }

    static void drawLive(Canvas c) {
        OvergrowthPlants.draw(c);
        if (!ClientReserves.any("overgrowth")) { WILD.clear(); PRINTS.clear(); return; }
        for (Held held : ClientReserves.of("overgrowth")) {
            if (!(c.level.getEntity(held.entity) instanceof LivingEntity body) || !body.isAlive() || body.isSpectator() || body.isInvisible()
                    || body.position().distanceToSqr(c.camera()) > 120 * 120) continue;
            bearer(c, held, body, clock(c));
        }
    }

    /** How long somebody has been Gone Wild (ticks), or below 0. */
    static float wild(Canvas c, int entity) { Wild w = WILD.get(entity); return w == null || w.since < 0 ? -1 : (float) (c.level.getGameTime() + c.partial - w.since); }

    private static void bearer(Canvas c, Held h, LivingEntity body, float t) {
        float p = c.partial;
        boolean self = ConjureArt.self(body);
        Wild w = WILD.computeIfAbsent(h.entity, id -> new Wild());
        long tick = c.level.getGameTime();
        if (w.tick != tick) {
            w.before = w.out; w.tick = tick;
            w.out = Math.clamp(w.out + (h.surging() ? .08F : -.14F), 0, 1);
            if (!h.surging()) w.since = -1; else if (w.since < 0) w.since = tick;
        }
        Vec3 feet = body.getPosition(p);
        float wood = h.eased(WOODEN, p), wild = Mth.lerp(p, w.before, w.out);
        ground(c, h, body, feet, t);
        if (h.eased(FEEDING, p) > .01F) seed(c, h, body, h.eased(FEEDING, p), t);
        if (h.eased(DRIFTING, p) > .01F) dandelion(c, body, h.eased(DRIFTING, p), h.flag(DRIFTING), h.since(DRIFTING, p), t);
        if (h.eased(COILING, p) > .01F) arm(c, body, h.eased(COILING, p), self);
        if (wood > .01F) { wooden(c, feet, body, h.flag(WOODEN), wood, h.since(WOODEN, p), self, t); if (wood > .95F) return; }
        float held = wild(c, h.entity) / GrowthGeometry.WILD;
        if (held > 0 || wild > .01F) roots(c, feet, wild, unit(held));
        if (!self) {
            BodyTrace.Limbs l = BodyTrace.of(body);
            if (l != null && l.crown != null) worn(c, h, l, wild, unit(held), (float) (1 - wood), t);
        }
    }

    // ---- The body itself

    /** Shoulders, buds, crown and, Gone Wild, whole boughs: all of it off the body as it was drawn. */
    private static void worn(Canvas c, Held h, BodyTrace.Limbs l, float wild, float older, float k, float t) {
        if (k <= .02F || !c.solid() && !c.glow()) return;
        float p = c.partial, mast = h.eased(MAST, p), ready = Math.max(h.eased(IN_FLOWER, p), Math.max(mast, wild));
        Vec3 right = norm(l.shoulder[0].subtract(l.shoulder[1])), mid = l.collar[0].lerp(l.collar[1], .5), up = norm(mid.subtract(l.hip[0].lerp(l.hip[1], .5))), back = norm(up.cross(right).scale(1));
        // The model's collar sits behind the body: that is which way back is.
        if (back.dot(l.spine.subtract(l.chest)) < 0) back = back.scale(-1);
        up = norm(back.cross(right)); if (up.y < 0 && mid.y > l.hip[0].y) up = up.scale(-1);
        int lv = (int) h.growth;
        if (c.solid() && lv >= 1) for (int s = 0; s < 2; s++) {
            Vec3 out = right.scale(s == 0 ? 1 : -1), o = l.shoulder[s].add(up.scale(.14)).add(out.scale(.03));
            for (int i = 0; i < (lv >= 2 ? 5 : 3); i++) {
                Vec3 d = norm(back.scale(.45 - .42 * i).add(up.scale(.5 + .12 * sin(t * .05F + i))).add(out.scale(.75)));
                leaf(c, o.add(back.scale(.11 - .1 * i)), d, (.21F + .045F * (i % 3)) * (lv >= 2 ? 1.25F : 1) * k, .078F, .9F, own(c, i % 2 == 0 ? LEAF : LEAF_L));
            }
        }
        // Three buds, one for each good picking: two on the shoulders and one at the throat of the back.
        float buds = h.glowShown * 3;
        for (int i = 0; i < 3; i++) {
            float open = Math.max(unit(buds - i), wild * .9F);
            if (open <= .02F) continue;
            Vec3 at = i == 2 ? mid.add(up.scale(.05)).add(back.scale(.06)) : l.shoulder[i].add(up.scale(.2)).add(back.scale(.05));
            boolean full = buds > 2.9F;
            flower(c, at, up.add(back.scale(.5)), (full ? .21F + .02F * sin(t * .3F + i) : .18F) * k, open, i);
        }
        if (mast > .02F) for (int i = 0; i < 12; i++) {
            // A Mast Year: they are in blossom all over.
            float s = hash(i, 3);
            int side = i % 2;
            Vec3 from = i < 6 ? l.shoulder[side].lerp(l.elbow[side], s) : i < 9 ? mid.lerp(l.hip[side], s * .8) : l.hip[side].lerp(l.knee[side], s);
            Vec3 d = norm(right.scale(side == 0 ? 1 : -1).add(back.scale(hash(i, 5) - .4)));
            flower(c, from.add(d.scale(.15)), d, .15F, mast * smooth(0, 1, mast * 1.5F - .5F * s), i);
        }
        if (lv >= 3) crown(c, l, right, up, back, ready, k);
        if (wild > .02F) boughs(c, l, right, up, back, wild, older, t);
    }
    /** A head's crown of short boughs, in leaf, that blossoms whenever anything of theirs is ripe. */
    private static void crown(Canvas c, BodyTrace.Limbs l, Vec3 right, Vec3 up, Vec3 back, float bloom, float k) {
        Vec3 top = l.crown, crest = norm(top.subtract(l.collar[0].lerp(l.collar[1], .5)));
        for (int s = -1; s <= 1; s += 2) for (int i = 0; i < 2; i++) {
            Vec3 x = right.scale(s);
            Path b = i == 0 ? Path.through(at(top, x, crest, back, .15, -.03, 0), at(top, x, crest, back, .28, .26, -.07), at(top, x, crest, back, .31, .45, -.18), at(top, x, crest, back, .45, .7, -.22))
                    : Path.through(at(top, x, crest, back, .19, -.04, .08), at(top, x, crest, back, .38, .2, .14), at(top, x, crest, back, .42, .44, .08), at(top, x, crest, back, .57, .68, .17));
            stem().r(.045F).tip(.3F).fat(.25F).leaves(.08F, .2F).unfold(.12F).seed(i + s + 2).step(.1F).sides(4).blooms(new Bloom(.62F, bloom, .13F), new Bloom(.97F, bloom, .16F)).draw(c, b, b.length * k);
        }
    }
    private static Vec3 at(Vec3 o, Vec3 x, Vec3 y, Vec3 z, double a, double b, double d) { return o.add(x.scale(a)).add(y.scale(b)).add(z.scale(d)); }
    /** Boughs standing out of the shoulders: longer, and heavier, the longer they are left. */
    private static void boughs(Canvas c, BodyTrace.Limbs l, Vec3 right, Vec3 up, Vec3 back, float k, float older, float t) {
        Vec3 mid = l.collar[0].lerp(l.collar[1], .5);
        for (int s = -1; s <= 1; s += 2) for (int i = 0; i < 3; i++) {
            Vec3 x = right.scale(s);
            double g = 1 + .45 * older, sway = .04 * Math.sin(t * .09 + i + s);
            Path b = Path.through(at(mid, x, up, back, .22 + .06 * i, -.1, .06), at(mid, x, up, back, .52 + .15 * i * g, .24 + .13 * i, .22 + .1 * i), at(mid, x, up, back, .86 + .16 * i * g, .62 + .16 * i * g + sway, .24 + .06 * i),
                    at(mid, x, up, back, .92 + (2 - i) * .34 * g + sway, 1.06 + .13 * i * g, .08 + .12 * i));
            stem().r(.075F + .025F * older).tip(.3F).fat(.5F).curl(1 - k).leaves(.15F, .34F).unfold(.3F).seed(i + s * 3 + 9).step(.13F).blooms(new Bloom(.55F, k, .19F), new Bloom(.8F, k, .17F), new Bloom(.98F, k, .21F)).draw(c, b, b.length * k);
        }
    }

    // ---- In the hand

    /** A seed in the palm, a ring of bark older each time it is fed. */
    private static void seed(Canvas c, Held h, LivingEntity body, float k, float t) {
        Vec3 at = hand(c, body, true).add(0, .1, 0);
        float since = h.since(FEEDING, c.partial), a = .5F * k + .8F * easeOut((since - 2) / 7) + 1.75F * easeOut((since - 12) / 8);
        // The second ring is only drawn in if it was there to give.
        if (h.amount < 1 && h.spent()) a = Math.min(a, 1.3F);
        burr(c, at, norm(new Vec3(.1, 1, .1)), a, (ConjureArt.self(body) ? .42F : .8F) * k, 5, false, 0);
        if (!c.solid()) return;
        // Chips of bark run down the arm into it.
        BodyTrace.Limbs l = ConjureArt.self(body) ? null : BodyTrace.of(body);
        for (int ring = 0; ring < 2; ring++) for (int i = 0; i < 7; i++) {
            float e = (since - 1 - ring * 10 - i * .6F) / 6;
            if (e <= 0 || e >= 1) continue;
            int side = body.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT ? 0 : 1;
            Vec3 from = l != null ? l.elbow[side] : at.add(0, -.35, 0);
            double q = i * 1.7 + e * 4;
            c.box(from.lerp(at, e * e).add(Math.cos(q) * .14 * (1 - e), .05 * Math.sin(q), Math.sin(q) * .14 * (1 - e)), .032F, .032F, .032F, i, i, 0, own(c, BARK_L), 1);
        }
    }

    /** A vine down the whole of one arm, before it is let go. */
    private static void arm(Canvas c, LivingEntity body, float k, boolean self) {
        Vec3 h = hand(c, body, true);
        BodyTrace.Limbs l = self ? null : BodyTrace.of(body);
        int side = body.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT ? 0 : 1;
        Vec3 from = l != null ? l.shoulder[side] : h.add(body.getViewVector(c.partial).scale(-.5)).add(0, -.3, 0), d = norm(h.subtract(from));
        Vec3[] b = AuroraShapes.across(d), pts = new Vec3[29];
        double len = from.distanceTo(h) + .12;
        for (int i = 0; i < pts.length; i++) { double s = i / 28.0, q = s * 13; pts[i] = from.add(d.scale(len * s)).add(b[0].scale(Math.cos(q) * .16)).add(b[1].scale(Math.sin(q) * .16)); }
        Path v = Path.raw(pts);
        stem().r(.036F).tip(.6F).fat(.6F).bark(.4F).curl(1).leaves(.4F, .17F).thorns(.3F, .09F).step(.12F).sides(4).draw(c, v, v.length * k);
    }

    /** A dandelion clock held overhead by its stalk; let go, its seeds blow away. */
    private static void dandelion(Canvas c, LivingEntity body, float k, boolean held, float since, float t) {
        if (!c.solid()) return;
        Vec3 h = hand(c, body, true), v = body.getDeltaMovement();
        float sway = .14F * sin(t * .09F + body.getId()), size = (ConjureArt.self(body) ? .8F : 1) * easeOut(k);
        Vec3 top = h.add(-v.x * 1.4 + sway, 1.05 * size, -v.z * 1.4 + sway * .5);
        Path stalk = Path.through(h.add(0, -.2, 0), h.lerp(top, .5).add(.05, 0, 0), top);
        if (held) stem().r(.03F).tip(.8F).fat(.2F).bark(0).step(.2F).sides(4).draw(c, stalk, stalk.length);
        c.shard(up(top, -.09 * size), up(top, .11 * size), .09F * size, 6, 0, own(c, BARK_L), 1);
        float r = .95F * size, away = held ? 0 : 1 - k;
        float[] silk = own(c, new float[]{.86F, .84F, .76F});
        int n = AuroraShapes.minimal() ? 24 : 46;
        for (int i = 0; i < n; i++) {
            double y = 1 - 1.72 * (i + .5) / n, w = Math.sqrt(1 - y * y), a = i * 2.4 + t * .01;
            Vec3 d = new Vec3(Math.cos(a) * w, y, Math.sin(a) * w), drift = new Vec3(1.6 * away + .4 * away * Math.sin(i), .8 * away * hash(i, 3), 1.2 * away * (hash(i, 4) - .5));
            Vec3 from = top.add(d.scale(.08)).add(drift), to = top.add(d.scale(r)).add(drift);
            Vec3[] b = AuroraShapes.across(d);
            for (Vec3 u : b) face(c, from.add(u.scale(.006)), from.subtract(u.scale(.006)), to, silk, d);
            // Each ends in a little parasol of seven hairs.
            for (int j = 0; j < 7; j++) {
                double q = j * TWO_PI / 7 + i;
                Vec3 o = b[0].scale(Math.cos(q)).add(b[1].scale(Math.sin(q))), e = to.add(o.scale(.17 * size)).add(d.scale(.1 * size)), s = o.cross(d).scale(.011);
                face(c, to.add(s), to.subtract(s), e, silk, d);
            }
        }
    }

    // ---- At the feet

    /** Young grass where they stand still; and, from Level 20, small flowers that open in their footprints. */
    private static void ground(Canvas c, Held h, LivingEntity body, Vec3 feet, float t) {
        if (!c.solid()) return;
        double now = c.level.getGameTime() + (double) c.partial;
        ArrayDeque<Print> prints = PRINTS.computeIfAbsent(h.entity, id -> new ArrayDeque<>());
        while (!prints.isEmpty() && (now - prints.getLast().born > PRINT || now < prints.getLast().born)) prints.removeLast();
        boolean stands = body.onGround() && body.getDeltaMovement().horizontalDistanceSqr() < .0012 && !h.flag(RUNNING);
        // Their trail is one place a tick: still for as many ticks as they have been in one of them.
        int still = 0;
        for (Vec3 at : h.trail) { if (at.distanceToSqr(body.position()) > .02) break; still++; }
        float came = Math.min(30, still) - 6;
        if (stands && still > 6) meadow(c, feet.add(0, .01, 0), .28F, h.growth >= 2 ? 1.05F : .7F, h.entity % 91 + (int) (Math.floor(feet.x) * 7 + Math.floor(feet.z) * 13) % 50, h.growth >= 2 ? 12 : 9, h.growth >= 2, (d, i) -> smooth(d * 10, 12 + d * 12, came) * .8F);
        if (h.growth < 2 || !body.onGround() || h.flag(RUNNING)) return;
        if (prints.isEmpty() || prints.getFirst().at.distanceToSqr(feet) > .85 * .85) {
            boolean left = prints.size() % 2 == 0;
            Vec3 way = Vec3.directionFromRotation(0, body.getPreciseBodyRotation(c.partial) + 90).scale(left ? .16 : -.16), at = feet.add(way);
            var hit = c.level.clip(new ClipContext(at.add(0, .4, 0), at.add(0, -.5, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, body));
            if (hit.getType() != HitResult.Type.MISS && !hit.isInside()) prints.addFirst(new Print(hit.getLocation(), body.getYRot(), now));
            if (prints.size() > 24) prints.removeLast();
        }
        for (Print f : prints) {
            float e = (float) (now - f.born), k = easeOut(e / 9) * (1 - smooth(PRINT - 18, PRINT, e));
            int s = (int) (f.born % 97);
            for (int i = 0; i < 3; i++) {
                double q = i * 2.1 + s;
                Vec3 at = f.at.add(Math.cos(q) * .11, 0, Math.sin(q) * .11);
                float high = (.09F + .06F * hash(s, i)) * k;
                c.box(up(at, high / 2), .01F, high / 2, .01F, 0, 0, 0, own(c, LEAF), 1);
                leaf(c, at, norm(new Vec3(Math.cos(q + 1), .8, Math.sin(q + 1))), .13F * k, .035F, .8F, own(c, LEAF_L));
                if (i < 2) flower(c, up(at, high), new Vec3(.2 * Math.cos(q), 1, .2 * Math.sin(q)), .085F, k, i + s);
            }
        }
    }

    /** Roots catching at their feet, a little farther out each second they are left. */
    private static void roots(Canvas c, Vec3 feet, float k, float older) {
        float g = smooth(.08F, 1, older) * k;
        if (g <= .02F) return;
        for (int i = 0; i < 7; i++) {
            double q = i * TWO_PI / 7, l = .5 + .95 * g;
            Path r = Path.through(up(feet, .34 * g), feet.add(Math.cos(q) * .25, .17, Math.sin(q) * .25), feet.add(Math.cos(q + .3) * l * .7, .06, Math.sin(q + .3) * l * .7), feet.add(Math.cos(q + .6) * l, -.08, Math.sin(q + .6) * l));
            stem().r(.09F).tip(.3F).fat(.4F).step(.14F).seed(i).draw(c, r, r.length * g);
        }
    }

    /** The wood has closed over them: staves, and a small tree in blossom standing where they did. */
    private static void wooden(Canvas c, Vec3 at, LivingEntity body, boolean shut, float k, float since, boolean self, float t) {
        if (c.soft()) { shade(c, at, 1.6F, .3F * k); return; }
        float in = smooth(0, 13, since), open = shut ? 0 : 1 - k;
        staves(c, at, in * (1 - .5F * open), 1 - .95F * open, 10, self ? .85F : .62F, 2.5F, self ? .19F : .25F, 1, open, 0, 3);
        Vec3 neck = up(at, 2.15);
        for (int i = 0; i < 7; i++) {
            double q = i * 2.4, l = 1.3 + .35 * (i % 3);
            float g = smooth(6 + i, 22 + i, since) * (1 - open);
            if (g <= .01F) continue;
            Path b = Path.through(up(neck, -.25), neck.add(Math.cos(q) * l * .4, .5, Math.sin(q) * l * .4), neck.add(Math.cos(q) * l, .7 + .16 * i, Math.sin(q) * l));
            stem().r(.13F).tip(.35F).fat(.6F).seed(i).step(.2F).draw(c, b, b.length * g);
            clump(c, b.at(b.length * g).add(.04 * Math.sin(t * .05 + i), 0, 0), .8F, smooth(.4F, 1, g), i * 3, 14, 1, smooth(24 + i, 44 + i, since), open, LEAF, DEAD);
        }
    }
}

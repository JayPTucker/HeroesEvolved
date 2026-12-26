package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.ClientReserves;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.pyro.PyroGeometry;
import com.jayptucker.heroesevolved.pyro.PyroMoves;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.PyroArt.*;
import static net.minecraft.util.Mth.*;

/**
 * Fire that has had its air taken, and what happens when it gets it back (docs/pyrokinesis.md): soot, torn smoke, air you can see
 * moving, and the burst that comes out of the dark. Burning things are {@link PyroArt}'s, whose flames these are; the soot on a
 * body itself is painted on its own skin ({@code client/aged/DarkSkin}).
 *
 * <p>Three colours, always the same: orange is burning, black with red in its cracks is starved, blue is air getting in. Soot is
 * drawn in the soft pass and never glows; a burst is the soot torn open, never a ball of light.
 */
final class EmberArt {
    private static final float[] BLACK = rgb(0x17110F), ASH = rgb(0x3A302C), RED = rgb(0xC8321A), CRACK = rgb(0xFF7A2E), AIR = rgb(0xDCE3E6), ROOT = rgb(0x4B78F0);
    /** Lines of moving air that are drawn at once. */
    private static int air() { return minimal() ? 5 : detail() ? 14 : 9; }

    private EmberArt() {}

    static void draw(Canvas c, Active a, float t, Vec3 at, Vec3 end, float size, float phase, float alpha, Fire fire) {
        switch (a.piece()) {
            case PYRO_DARK -> dark(c, a, t, phase);
            case PYRO_STARVE -> starve(c, a, t, at, end, size, phase, fire);
            case PYRO_OUT -> {
                soot(c, at.add(0, size * .55, 0), .28F + size * .12F, t, 20, a.seed(), 3, .5F);
                if (c.glow()) for (int i = 0; i < 4; i++) c.glow(at.add((hash(a.seed(), i) - .5) * .6, size * (.3 + .15 * i) + t * .02, (hash(a.seed(), i + 9) - .5) * .6), .06F, RED, (1 - smooth(0, 9, t)) * .6F);
            }
            case PYRO_DRAG -> drawn(c, at.add(0, .35, 0), size, t, a.piece().ticks, a.seed(), .8F);
            case PYRO_BACKDRAFT -> backdraft(c, a, at.add(0, .8, 0), size, t, phase, fire);
            case PYRO_INHALE -> inhale(c, a, at, end, size > 1.5F, t, phase, alpha);
            case PYRO_PUFF -> puff(c, a, at, end, t);
            case PYRO_PIN -> pin(c, a, at, end, t, phase, alpha);
            case PYRO_SPARK -> {
                float u = smooth(0, 6, t), back = Math.max(0, u - .3F), lift = (float) at.distanceTo(end) * .22F;
                Vec3 head = at.lerp(end, u).add(0, lift * sin(PI * u), 0), tail = at.lerp(end, back).add(0, lift * sin(PI * back), 0);
                flame(c, head, tail, .11F, phase * 1.5F, alpha, fire);
                if (c.glow()) c.glow(head, .16F, fire.gold(), alpha * .6F);
            }
            case PYRO_HOOP -> hoop(c, a, at, end, size, t, phase, fire);
            case PYRO_ROLL -> {
                Vec3 now = at.lerp(end, clamp(t / 2, 0, 1));
                if (gone(a, t)) return;
                orb(c, now.add(0, size, 0), size, phase * 2, 1, fire);
                curtain(c, now, size * .7F, .5F, phase * 2, .7F, fire);
            }
            case PYRO_LID -> lid(c, a, at, size, t, phase);
            case PYRO_WALL -> wall(c, a, at, end, t, phase, fire);
            case PYRO_BLACK_SUN -> blackSun(c, a, at, end, size, t, phase);
            case PYRO_TRAIL -> trail(c, a, at, end, size > 1.5F, t, phase, fire);
            case PYRO_SMOULDER -> {
                float in = smooth(0, 3, t) * (1 - smooth(17, 22, t));
                wisp(c, at.add(0, .25, 0), t, a.seed(), .16F, in * .5F);
                if (c.glow()) c.glow(at.add(0, .1, 0), .13F + .03F * sin(phase * .7F), RED, in * .55F);
            }
            case PYRO_SMOKE -> smokeBank(c, a, at, size, t);
            case PYRO_RUNAWAY -> runaway(c, a, t, phase);
            case PYRO_PUFFED -> {
                // Three coughs of it, each smaller, out of a bent-over mouth.
                Vec3 mouth = a.bound(c) instanceof Player p ? mouth(c, p).add(0, firstPerson(p) ? -.35 : -.3, 0) : at.add(0, 1, 0);
                Vec3 way = a.bound(c) instanceof Player p ? flat(p.getViewVector(c.partial)) : new Vec3(0, 0, 1);
                for (int i = 0; i < 3; i++) {
                    float age = t - i * 11;
                    if (age > 0) soot(c, mouth.add(way.scale(.15 + .55 * smooth(0, 9, age))), .16F - .03F * i, age, 16, a.seed() + i * 31, 2, .55F);
                }
            }
            case PYRO_FLUE -> {
                float up = smooth(0, 7, t), gone = 1 - smooth(14, 28, t);
                Vec3 top = at.lerp(end, up);
                jet(c, at, top, .5F * size, phase * 1.4F, gone, EMBER, minimal() ? 2 : 5, .3F * size);
                soot(c, top, .5F * size, t, 28, a.seed(), 4, .5F);
            }
            case PYRO_SEEN -> seen(c, a, t);
            case PYRO_PILLAR -> pillar(c, a, at, end, size, t, phase);
            default -> { }
        }
    }

    // ---- The pieces everything here is made of

    /** Whether a piece sent again every few ticks has been, so the older one stops as the new one takes over. */
    private static boolean gone(Active a, float t) { return t > 2 && SetPieceClient.retold(a); }

    private static Vec3 mouth(Canvas c, Player p) { return PyroGeometry.breathOrigin(p, c.partial).add(0, firstPerson(p) ? -.2 : 0, 0); }

    /** A burst of torn soot rolling up and thinning, {@code life} ticks long. */
    static void soot(Canvas c, Vec3 at, float size, float t, float life, int seed, int puffs, float alpha) {
        if (!c.soft() || t < 0 || t >= life) return;
        // It isn't faded away, it is eaten: the sheet's frames are one puff's whole life.
        float k = clamp(alpha * 1.8F, 0, .94F) * smooth(0, 1.5F, t) * (1 - smooth(life * .85F, life, t));
        if (k < .01F) return;
        for (int i = 0; i < (minimal() ? 1 : puffs); i++) {
            // Each a little ahead of the one before it, so they never tear together.
            float u = clamp(t / life * (.8F + .35F * hash(seed, i + 60)), 0, .999F);
            float grow = size * (.7F + .8F * smooth(0, 1, u)) * (.75F + .5F * hash(seed, i)) * 2.5F;
            Vec3 puff = at.add((hash(seed, i + 20) - .5) * size * 2.4 * (1 + t * .05), t * .045 + i * size * .4, (hash(seed, i + 40) - .5) * size * 2.4 * (1 + t * .05));
            int frame = (int) (u * 8), row = hash(seed, i + 80) < .5F ? 0 : 1;
            boolean turned = hash(seed, i + 90) < .5F;
            c.sprite(SMOKE, puff.add(0, -grow * .5, 0), new Vec3(0, 1, 0), grow, grow, (turned ? frame + 1 : frame) / 8F, row * .5F, (turned ? frame : frame + 1) / 8F, row * .5F + .5F,
                    k * PyroArt.cameraClearance(c, puff, grow));
        }
    }
    private static final net.minecraft.resources.ResourceLocation SMOKE = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(com.jayptucker.heroesevolved.HeroesEvolved.MOD_ID, "textures/effects/pyro_smoke.png");

    /** One thin thread of smoke, winding up out of a spot for as long as it is asked for. */
    private static void wisp(Canvas c, Vec3 at, float time, int seed, float width, float alpha) {
        if (!c.soft() || alpha < .01F) return;
        int n = minimal() ? 5 : 9;
        Vec3[] line = new Vec3[n];
        float[] wide = new float[n], thin = new float[n];
        for (int i = 0; i < n; i++) {
            float u = i / (n - 1F), wind = time * .16F - u * 5 + hash(seed, 1) * TWO_PI;
            line[i] = at.add(sin(wind) * .16 * u, u * 1.15, cos(wind * .8F) * .16 * u);
            wide[i] = width * (.35F + 1.1F * u);
            thin[i] = alpha * (1 - u) * smooth(0, .15F, u) * cameraClearance(c, line[i]);
        }
        c.ribbon(line, wide, BLACK, thin);
    }

    /** A tongue that has had its air taken: black, with a red crack up the middle of it. */
    static void sooty(Canvas c, Vec3 from, Vec3 to, float width, float alpha) {
        Vec3 path = to.subtract(from);
        if (path.lengthSqr() < 1e-4 || alpha < .01F) return;
        Vec3 bow = PyroArt.side(path.normalize()).scale(width * .6);
        Vec3[] line = {from, from.lerp(to, .35).add(bow), from.lerp(to, .7).subtract(bow.scale(.5)), to};
        if (c.soft()) c.ribbon(line, new float[] {width * .7F, width, width * .7F, .01F}, BLACK, new float[] {alpha, alpha, alpha * .85F, 0});
        if (c.glow()) c.ribbon(line, new float[] {width * .1F, width * .17F, width * .1F, .01F}, RED, new float[] {alpha * .8F, alpha, alpha * .6F, 0});
    }

    /** Air on its way: short pale strokes along {@code from} to {@code to}, {@code u} how far they have got, bowed so they read as moving round something. */
    private static void stroke(Canvas c, Vec3 from, Vec3 to, float u, float length, float bow, float width, float alpha) {
        if (!c.soft() || alpha < .01F) return;
        Vec3 path = to.subtract(from);
        if (path.lengthSqr() < 1e-4) return;
        Vec3 out = PyroArt.side(path.normalize());
        Vec3[] line = new Vec3[5];
        float[] wide = new float[5], thin = new float[5];
        for (int i = 0; i < 5; i++) {
            float k = clamp(u - length * (1 - i / 4F), 0, 1);
            line[i] = from.add(path.scale(k)).add(out.scale(bow * sin(PI * k)));
            wide[i] = width * (.3F + .7F * i / 4F);
            thin[i] = alpha * (i / 4F) * smooth(0, .1F, k) * (1 - smooth(.9F, 1, k)) * cameraClearance(c, line[i]);
        }
        c.ribbon(line, wide, AIR, thin);
    }

    /** Air dragged in from all round a spot over {@code life} ticks: strokes, and the dust off the ground with them. */
    private static void drawn(Canvas c, Vec3 at, float radius, float t, float life, int seed, float alpha) {
        int n = air();
        for (int i = 0; i < n; i++) {
            float angle = i * TWO_PI / n + hash(seed, i) * .7F, late = hash(seed, i + 30) * .3F, u = clamp((t / life - late) / (1 - late), 0, 1);
            Vec3 from = at.add(cos(angle) * radius, .1 + hash(seed, i + 60) * 1.1, sin(angle) * radius);
            stroke(c, from, at.add(0, .4, 0), u * u, .3F, .5F * (i % 2 == 0 ? 1 : -1), .07F, alpha * .55F);
        }
        if (c.soft()) c.ring(at.add(0, -.3, 0), radius * (1 - .85F * smooth(0, life, t)), .09F, ASH, alpha * .4F * (1 - smooth(life * .7F, life, t)));
    }

    /** A flat piece of soot, torn off and turning over as it goes. */
    private static void flake(Canvas c, Vec3 at, float size, float turn, int seed, float hot, float alpha) {
        Vec3 a = new Vec3(cos(turn), sin(turn * 1.3F + seed), sin(turn)).normalize(), b = a.cross(UP).normalize();
        Vec3 p = at.add(a.scale(size)), q = at.subtract(a.scale(size * .7)).add(b.scale(size * .6)), r = at.subtract(a.scale(size * .5)).subtract(b.scale(size * .75));
        if (c.soft()) c.tri(p, q, r, BLACK, alpha, alpha, alpha);
        if (c.glow() && hot > .01F) { c.line(p, q, size * .14F, CRACK, hot * alpha, hot * alpha); c.line(q, r, size * .14F, RED, hot * alpha, hot * alpha * .5F); }
    }

    // ---- Dark

    /** What rises off a dark foe: the skin itself is painted by {@code DarkSkin}. Sent again every half second with its age in the target. */
    private static void dark(Canvas c, Active a, float t, float phase) {
        if (!(a.bound(c) instanceof LivingEntity e) || !e.isAlive() || t > 3 && SetPieceClient.superseded(a, Piece.PYRO_DARK, c.level.getGameTime()) || opened(a, e)) return;
        float age = (float) a.target().x + t, blue = (float) a.target().y, out = (float) a.target().z, h = e.getBbHeight(), w = e.getBbWidth();
        Vec3 at = e.getPosition(c.partial);
        float in = smooth(0, 8, age) * (1 - smooth(out - 8, out, age)), clock = c.time();
        int n = minimal() ? 1 : 3;
        for (int i = 0; i < n; i++) {
            float angle = i * 2.1F + a.entity();
            wisp(c, at.add(cos(angle) * w * .35, h * (.55 + .17 * i), sin(angle) * w * .35), clock + i * 23, a.entity() + i, .2F, in * .75F);
        }
        // Ticking as it cools: a chip of soot jumps off it now and then, sooner the longer it has kept.
        int every = age > blue ? 7 : 13;
        float since = age % every;
        int which = (int) (age / every);
        float side = hash(a.entity(), which) * TWO_PI;
        Vec3 chip = at.add(cos(side) * (w * .5 + since * .035), h * (.3 + .5 * hash(a.entity(), which + 50)) + since * .03 - since * since * .006, sin(side) * (w * .5 + since * .035));
        flake(c, chip, .05F, since * .6F, which, 1 - since / every, in * (1 - smooth(every - 3, every, since)));
        // Air is getting in at the feet and the shoulders: small blue roots, there and gone.
        if (age > blue) for (int i = 0; i < (minimal() ? 1 : 3 + Math.min(3, a.seed())); i++) {
            float lick = Math.max(0, sin(phase * .55F + i * 2.4F)), turn = i * 1.9F + a.entity();
            Vec3 from = at.add(cos(turn) * w * .5, h * (.12 + .27 * i % .9), sin(turn) * w * .5);
            flame(c, from, from.add(cos(turn) * .08, .16 + .2 * lick, sin(turn) * .08), .06F, phase + i, in * lick * .9F, BLUE);
        }
    }

    /** Whether this fire has been let out, or gone out, since {@code a} was sent. */
    static boolean opened(Active a, LivingEntity e) {
        for (Piece end : new Piece[] {Piece.PYRO_BACKDRAFT, Piece.PYRO_OUT})
            for (Active o : SetPieceClient.running(end)) if (o.start() >= a.start() && o.origin().distanceToSqr(e.position()) < 4) return true;
        return false;
    }

    /** The fire leaving a foe for the mouth that called it: it tears off in tongues, tail first, and narrows as it is drawn in. */
    private static void starve(Canvas c, Active a, float t, Vec3 at, Vec3 end, float height, float phase, Fire fire) {
        if (a.bound(c) instanceof Player p) end = mouth(c, p);
        int n = minimal() ? 3 : detail() ? 8 : 5;
        for (int i = 0; i < n; i++) {
            float late = i * .35F, u = clamp((t - late) / 7.5F, 0, 1);
            if (u <= 0 || u >= 1) continue;
            u = u * u * (1.6F - .6F * u);
            float angle = hash(a.seed(), i) * TWO_PI, loose = height * .32F * (1 - u);
            Vec3 off = new Vec3(cos(angle) * loose, (hash(a.seed(), i + 11) - .5) * height * .8 * (1 - u) + .35 * sin(PI * u), sin(angle) * loose);
            Vec3 head = at.lerp(end, Math.min(1, u + .12F)).add(off.scale(.7)), tail = at.lerp(end, Math.max(0, u - .1F)).add(off);
            flame(c, tail, head, (.16F + .05F * height) * (1 - .75F * u), phase * 1.4F + i * 1.7F, 1 - smooth(.85F, 1, u), fire);
        }
        if (t < 6) for (int i = 0; i < 4; i++) stroke(c, at.add((hash(a.seed(), i + 70) - .5) * 1.6, (hash(a.seed(), i + 80) - .5) * height, (hash(a.seed(), i + 90) - .5) * 1.6), end, smooth(0, 6, t), .3F, .15F, .05F, .5F);
    }

    // ---- Open

    /**
     * A backdraft: for a tick and a half the cracks go blue; then the soot is torn off in pieces and the fire comes out through
     * the gaps, low and outward along the ground and up in one lick, blue at the root, orange where it has its air; then smoke.
     */
    private static void backdraft(Canvas c, Active a, Vec3 at, float size, float t, float phase, Fire fire) {
        boolean blue = fire == BLUE;
        int seed = a.seed(), n = minimal() ? 6 : detail() ? 15 : 10;
        float out = 1 - (1 - clamp(t / 6, 0, 1)) * (1 - clamp(t / 6, 0, 1)), dying = 1 - smooth(6, 16, t), root = 1 - smooth(3, 8, t);
        for (int i = 0; i < n; i++) {
            float angle = i * TWO_PI / n + hash(seed, i) * .8F, tilt = -.25F + 1.05F * hash(seed, i + 20), reach = size * (.65F + .45F * hash(seed, i + 40)) * out;
            Vec3 way = new Vec3(cos(angle) * cos(tilt), sin(tilt), sin(angle) * cos(tilt));
            Vec3 from = at.add(way.scale(reach * (.2 + .5 * smooth(4, 14, t)))), to = at.add(way.scale(reach)).add(0, .06 * t, 0);
            flame(c, from, to, (.2F + size * .07F) * (1 - .4F * out), phase * 1.3F + i * 1.9F, dying, fire);
            if (root > .01F) flame(c, at.add(way.scale(.15)), at.add(way.scale(reach * .55)), .13F + size * .03F, phase * 1.7F + i, root * .9F, BLUE);
            // The rag of soot this tongue came through, thrown ahead of it.
            float fly = size * (.5F + 1.1F * hash(seed, i + 60)) * (1 - (1 - clamp(t / 14, 0, 1)) * (1 - clamp(t / 14, 0, 1)));
            Vec3 rag = at.add(way.scale(.3 + fly)).add(0, .12 * t - .011 * t * t, 0);
            flake(c, rag, (.09F + .11F * hash(seed, i + 80)) * (1 - .5F * smooth(8, 22, t)), t * .45F + i, i, 1 - smooth(4, 14, t), 1 - smooth(14, 22, t));
        }
        // One lick straight up out of the middle, where it was held longest.
        flame(c, at.add(0, -.4, 0), at.add(0, size * (1.1 + (blue ? .5 : 0)) * out, 0), .3F + size * .09F, phase, dying, fire);
        if (c.soft()) {
            Vec3 floor = at.add(0, -.75, 0);
            c.ring(floor, size * out * 1.15F, .3F * (1 - out) + .06F, AIR, .5F * (1 - smooth(2, 8, t)));
        }
        if (c.glow()) c.ring(at, UP, .5F + size * .9F * out, .1F * (1 - out) + .02F, 0, TWO_PI, blue ? ROOT : fire.gold(), .5F * (1 - smooth(1, 6, t)));
        if (t > 2) soot(c, at, .32F + size * .14F, t - 2, 24, seed, 5, .62F);
        sparks(c, at.add(0, -.5, 0), size, t, 1 - smooth(9, 20, t), fire, seed);
    }

    // ---- Breath

    /** The breath in: the air ahead (or all round) running to the mouth in long bowed strokes, with what embers there are in it. */
    private static void inhale(Canvas c, Active a, Vec3 at, Vec3 end, boolean round, float t, float phase, float alpha) {
        Player p = a.bound(c) instanceof Player b ? b : null;
        Vec3 path = end.subtract(at);
        double reach = path.length();
        if (p != null) { at = mouth(c, p); if (!round) path = p.getViewVector(c.partial).scale(reach); }
        if (reach < .1) return;
        Vec3 aim = path.normalize(), right = PyroArt.side(aim), up = aim.cross(right);
        boolean own = p != null && firstPerson(p);
        int n = air();
        for (int i = 0; i < n; i++) {
            float angle = i * 2.4F + a.seed() % 7, u = frac(t / 8 + hash(a.seed(), i)), open = (.25F + .75F * hash(a.seed(), i + 30)) * (float) (reach * PyroGeometry.BREATH_SLOPE);
            Vec3 from = round ? at.add(cos(angle) * reach, (hash(a.seed(), i + 60) - .6) * 1.6, sin(angle) * reach)
                    : at.add(aim.scale(reach)).add(right.scale(cos(angle) * open)).add(up.scale(sin(angle) * open));
            Vec3 to = own ? at.add(aim.scale(.7)) : at;
            stroke(c, from, to, u, .22F, .35F, .06F, alpha * .7F);
            if (i % 3 == 0) ember(c, from.lerp(to, u), .13F * (1 - .6F * u), phase + i, alpha * (1 - smooth(.85F, 1, u)), EMBER);
        }
    }

    /** One short puff. It lights nothing: a lens of pushed air, dust off its lip, a little of last time's smoke in it. */
    private static void puff(Canvas c, Active a, Vec3 at, Vec3 end, float t) {
        Vec3 path = end.subtract(at);
        double reach = path.length();
        if (reach < .1) return;
        if (a.bound(c) instanceof Player p && t < 2) at = mouth(c, p);
        Vec3 aim = path.normalize(), right = PyroArt.side(aim), up = aim.cross(right);
        float u = 1 - (1 - clamp(t / 9, 0, 1)) * (1 - clamp(t / 9, 0, 1)), fade = 1 - smooth(4, 12, t);
        Vec3 front = at.add(aim.scale(.5 + (reach - .5) * u));
        float wide = Math.min(2.4F, .15F + (float) (reach * u * PyroGeometry.BREATH_SLOPE * .6));
        if (c.soft()) {
            c.ring(front, aim, wide, .07F, 0, TWO_PI, AIR, fade * .55F * cameraClearance(c, front));
            c.ring(front.subtract(aim.scale(.45)), aim, wide * .7F, .05F, 0, TWO_PI, AIR, fade * .3F * cameraClearance(c, front));
        }
        for (int i = 0; i < air(); i++) {
            float angle = i * 2.4F;
            Vec3 off = right.scale(cos(angle) * wide).add(up.scale(sin(angle) * wide));
            stroke(c, at.add(aim.scale(.4)), front.add(off), .55F + .45F * u, .4F, .1F, .05F, fade * .5F);
        }
        soot(c, at.lerp(front, .55), .12F + wide * .18F, t, 12, a.seed(), 2, .22F);
    }

    // ---- What the moves leave

    /** A spear left standing in someone: a black shaft with the fire still going at the end that is in them. */
    private static void pin(Canvas c, Active a, Vec3 at, Vec3 end, float t, float phase, float alpha) {
        Vec3 way = end.subtract(at);
        if (way.lengthSqr() < 1e-4) return;
        way = way.normalize();
        Vec3 heart = a.bound(c) instanceof LivingEntity e ? e.getPosition(c.partial).add(0, e.getBbHeight() * .6, 0) : end;
        Vec3 butt = heart.subtract(way.scale(1.3));
        sooty(c, heart, butt, .13F, alpha);
        flame(c, heart.subtract(way.scale(.25)), heart.subtract(way.scale(.7)).add(0, .25, 0), .1F, phase, alpha, EMBER);
    }

    private static void hoop(Canvas c, Active a, Vec3 at, Vec3 end, float size, float t, float phase, Fire fire) {
        if (gone(a, t)) return;
        Vec3 way = flat(end.subtract(at)), now = at.lerp(end, clamp(t / 2, 0, 1)).add(0, size, 0);
        int n = minimal() ? 7 : detail() ? 16 : 11;
        float turn = (a.seed() + t) * .42F;
        for (int i = 0; i < n; i++) {
            float angle = i * TWO_PI / n - turn, back = angle + .75F;
            Vec3 on = now.add(way.scale(cos(angle) * size)).add(0, sin(angle) * size, 0);
            Vec3 tail = now.add(way.scale(cos(back) * size * 1.12)).add(0, sin(back) * size * 1.12, 0);
            flame(c, on, tail, .15F, phase + i * 1.7F, 1, fire);
        }
        if (c.glow()) c.ring(now, way.cross(UP).normalize(), size, .07F, 0, TWO_PI, fire.gold(), .6F);
    }

    /** The lid: a sheet of soot drawn shut over the ring from its edge to its middle, and everything under it pressed down. */
    private static void lid(Canvas c, Active a, Vec3 at, float radius, float t, float phase) {
        float shut = smooth(0, PyroGeometry.LID, t), fade = 1 - smooth(10, 18, t), low = 1.9F - 1.75F * smooth(1, PyroGeometry.LID + 1, t);
        Vec3 sheet = at.add(0, low, 0);
        int n = minimal() ? 10 : 18;
        for (int i = 0; i < n; i++) {
            float angle = i * TWO_PI / n, next = angle + TWO_PI / n, in = radius * (1 - shut) * (.8F + .4F * hash(a.seed(), i));
            Vec3 p = sheet.add(cos(angle) * radius, 0, sin(angle) * radius), q = sheet.add(cos(next) * radius, 0, sin(next) * radius), r = sheet.add(cos(angle + .1F) * in, .12, sin(angle + .1F) * in);
            Vec3 s = sheet.add(cos(next) * in, .05, sin(next) * in);
            if (c.soft()) { c.tri(p, q, r, BLACK, fade * .82F, fade * .82F, fade * .6F); c.tri(q, s, r, BLACK, fade * .82F, fade * .6F, fade * .6F); }
            if (c.glow()) c.line(p, r, .035F, i % 3 == 0 ? CRACK : RED, fade * .7F, fade * .2F);
        }
        if (t < 8) curtain(c, at, radius * (1 - .3F * shut), 1.6F * (1 - shut) + .15F, phase, 1 - shut, EMBER);
        soot(c, at.add(0, .3, 0), radius * .28F, t - 5, 13, a.seed(), 5, .5F);
    }

    /** A line of fire left standing, for as long as the seed says. */
    private static void wall(Canvas c, Active a, Vec3 at, Vec3 end, float t, float phase, Fire fire) {
        float stands = clamp(a.seed(), 10, a.piece().ticks), k = smooth(0, 4, t) * (1 - smooth(stands - 9, stands, t));
        if (k < .01F) return;
        double length = at.distanceTo(end);
        int n = Math.max(2, (int) Math.ceil(length * (minimal() ? 1.2 : 2.4)));
        Vec3 off = length < .05 ? Vec3.ZERO : PyroArt.side(end.subtract(at).normalize());
        for (int i = 0; i < n; i++) {
            float h = hash(at.hashCode(), i);
            Vec3 foot = at.lerp(end, (i + .5) / n).add(off.scale((h - .5) * .3));
            flame(c, foot, foot.add(off.scale(.18 * sin(phase * .7F + i))).add(0, (1.1 + .9 * h) * k, 0), .23F, phase + i * 1.9F, k, fire);
        }
    }

    /**
     * The exhaust that hangs: a rope of soot with a red thread down it; and, caught ({@code lit}), fire run along it from the end
     * that was touched.
     */
    private static void trail(Canvas c, Active a, Vec3 at, Vec3 end, boolean lit, float t, float phase, Fire fire) {
        if (lit) {
            float k = 1 - smooth(8, 18, t);
            if (k < .01F) return;
            jet(c, at, at.lerp(end, smooth(0, 4, t)), .3F, phase * 1.4F, k, fire, minimal() ? 1 : 3, .3F);
            soot(c, at.lerp(end, .5), .4F, t - 6, 24, a.seed(), 2, .4F);
            return;
        }
        for (Active o : SetPieceClient.running(Piece.PYRO_TRAIL)) if (o.scale() > 1.5F && o.start() > a.start() && o.origin().equals(a.origin())) return;
        float k = smooth(0, 6, t) * (1 - smooth(100, 120, t));
        Vec3 sag = at.lerp(end, .5).add(0, .06 * sin(t * .07F + a.seed()), 0);
        Vec3[] line = {at, sag, end};
        float wide = .22F + .16F * smooth(0, 60, t);
        if (c.soft()) c.ribbon(line, new float[] {wide, wide * 1.15F, wide}, ASH, new float[] {k * .5F, k * .6F, k * .5F});
        if (c.glow()) c.ribbon(line, new float[] {.03F, .045F, .03F}, RED, new float[] {k * .5F, k * (.5F + .3F * sin(phase * .4F)), k * .5F});
    }

    /** Smoke thick enough to lose someone in: a low bank that rolls where it stands. */
    private static void smokeBank(Canvas c, Active a, Vec3 at, float radius, float t) {
        if (!c.soft()) return;
        float k = smooth(0, 8, t) * (1 - smooth(65, 90, t));
        int n = minimal() ? 4 : detail() ? 11 : 7;
        for (int i = 0; i < n; i++) {
            float angle = i * 2.4F + t * .008F, r = radius * sqrt((i + .5F) / n) * .8F, s = radius * (.3F + .16F * hash(a.seed(), i));
            Vec3 puff = at.add(cos(angle) * r, .35 + .55 * hash(a.seed(), i + 9) + .1 * sin(t * .05F + i), sin(angle) * r);
            // Whole near its middle, and torn at its edge; it is all eaten through as it goes.
            int frame = (int) clamp(5F * i / n * .7F + 6 * smooth(50, 90, t), 0, 7);
            c.sprite(SMOKE, puff.add(0, -s, 0), new Vec3(0, 1, 0), s * 2.6F, s * 2, frame / 8F, (i % 2) * .5F, (frame + 1) / 8F, (i % 2) * .5F + .5F, k * .9F * PyroArt.cameraClearance(c, puff, s * 2));
        }
    }

    // ---- The black sun

    private static void blackSun(Canvas c, Active a, Vec3 heart, Vec3 ground, float reach, float t, float phase) {
        if (gone(a, t)) return;
        float age = a.seed() + t, in = smooth(0, 10, age), radius = 1.15F * in;
        blackBall(c, heart, radius, age, 1);
        // Everything under it that breathes is breathing towards it.
        int n = air();
        for (int i = 0; i < n; i++) {
            float angle = i * 2.4F, r = reach * (.35F + .65F * hash(11, i)), u = frac(age / 26 + hash(12, i));
            stroke(c, ground.add(cos(angle) * r, .1, sin(angle) * r), heart.add(0, -radius, 0), u, .2F, .9F, .07F, in * .6F);
        }
        if (c.soft()) c.ring(ground.add(0, .06, 0), reach, .12F, BLACK, in * .7F);
        if (c.glow()) for (int i = 0; i < 9; i++) c.ring(ground.add(0, .07, 0), UP, reach, .05F, i * .7F + .1F, i * .7F + .1F + .35F, RED, in * (.4F + .2F * sin(phase * .5F + i)));
    }

    /** The ball itself: a lump of soot with the fire shut in it, seen only through the cracks, which open wider as it ages. */
    private static void blackBall(Canvas c, Vec3 at, float radius, float age, float alpha) {
        if (radius < .02F) return;
        if (c.soft()) {
            c.sphere(at, radius, BLACK, alpha);
            c.sphere(at, radius * .93F, BLACK, alpha);
            if (detail()) for (int i = 0; i < 5; i++) {
                float angle = i * 1.26F + age * .03F;
                Vec3 rag = at.add(cos(angle) * radius * .8, .3 * radius * sin(age * .05F + i * 2), sin(angle) * radius * .8);
                c.sprite(SMOKE, rag.add(0, -radius * .5, 0), new Vec3(0, 1, 0), radius, radius, ((i + (int) (age * .1F)) % 5) / 8F, (i % 2) * .5F, ((i + (int) (age * .1F)) % 5 + 1) / 8F, (i % 2) * .5F + .5F, alpha * .8F);
            }
        }
        if (!c.glow()) return;
        int cracks = minimal() ? 5 : 11;
        for (int i = 0; i < cracks; i++) {
            float yaw = hash(3, i) * TWO_PI + age * .018F, pitch = (hash(4, i) - .5F) * 2.6F;
            Vec3[] line = new Vec3[5];
            for (int k = 0; k < 5; k++) {
                float y = yaw + (k - 2) * .17F * (hash(5, i) > .5F ? 1 : -1), q = pitch + (hash(6 + k, i) - .5F) * .45F;
                line[k] = at.add(cos(y) * cos(q) * radius * 1.02, sin(q) * radius * 1.02, sin(y) * cos(q) * radius * 1.02);
            }
            float pulse = .65F + .35F * sin(age * .25F + i);
            c.ribbon(line, .05F * Math.max(1, radius), i % 3 == 0 ? CRACK : RED, alpha * pulse, alpha * pulse * .4F);
        }
    }

    /** The black sun let go: it falls without a flame on it, and the fire is where it lands. */
    static void blackFall(Canvas c, Active a, Vec3 sky, Vec3 ground, float radius, float t, float alpha) {
        float p = clamp(t / PyroGeometry.SUN_FLIGHT, 0, 1);
        if (p >= 1) return;
        Vec3 head = sky.lerp(ground, p * p);
        if (c.soft()) c.ring(ground.add(0, .06, 0), radius, .13F, BLACK, alpha * .7F);
        if (c.glow()) c.ring(ground.add(0, .07, 0), UP, radius, .07F, 0, TWO_PI * p, ROOT, alpha * .8F);
        blackBall(c, head, 1.15F, t * 2, 1);
        for (int i = 0; i < air(); i++) {
            float angle = i * 2.4F;
            stroke(c, head.add(cos(angle) * .9, .5, sin(angle) * .9), head.add(cos(angle) * .5, 4.5, sin(angle) * .5), frac(t * .16F + hash(a.seed(), i)), .35F, .1F, .06F, .6F);
        }
    }

    // ---- Themselves

    /** One breath more than there is room for: the bars burst, and it all comes out blue. */
    private static void runaway(Canvas c, Active a, float t, float phase) {
        Player p = a.bound(c) instanceof Player b ? b : null;
        Vec3 at = a.at(c), chest = at.add(0, 1.15, 0);
        boolean own = p != null && firstPerson(p);
        if (t < 7) { drawn(c, chest, 5, t, 7, a.seed(), 1); return; }
        float u = t - 7, out = 1 - (1 - clamp(u / 7, 0, 1)) * (1 - clamp(u / 7, 0, 1)), fade = 1 - smooth(8, 22, u);
        int n = minimal() ? 6 : 13;
        for (int i = 0; i < n; i++) {
            float angle = i * TWO_PI / n, tilt = -.1F + .9F * hash(a.seed(), i);
            Vec3 way = new Vec3(cos(angle) * cos(tilt), sin(tilt), sin(angle) * cos(tilt));
            float reach = (2.2F + hash(a.seed(), i + 9)) * out;
            flame(c, chest.add(way.scale(own ? .9 + reach * .3 : .25 + reach * .3)), chest.add(way.scale(.3 + reach)), .24F, phase * 1.4F + i * 1.7F, fade, BLUE);
            flake(c, chest.add(way.scale(.4 + 1.5 * reach)), .13F, u * .4F + i, i, fade, fade);
        }
        curtain(c, at, 1 + 1.8F * out, 1.1F * fade + .1F, phase, fade * .8F, BLUE);
    }

    /** Someone in the smoke, by their cracks: only its maker is sent these. */
    private static void seen(Canvas c, Active a, float t) {
        if (!c.glow()) return;
        var near = c.level.getEntities((net.minecraft.world.entity.Entity) null, new net.minecraft.world.phys.AABB(a.origin(), a.origin()).inflate(2.5), o -> o instanceof LivingEntity && o.isAlive() && Math.abs(o.getBbHeight() - a.scale()) < .1F);
        Vec3 at = near.isEmpty() ? a.origin() : near.getFirst().getPosition(c.partial);
        float k = smooth(0, 3, t) * (1 - smooth(9, 12, t)), h = a.scale();
        Vec3 right = PyroArt.side(c.camera().subtract(at).multiply(1, 0, 1).add(1e-3, 0, 0).normalize());
        for (int i = 0; i < 7; i++) {
            Vec3 from = at.add(right.scale((hash(a.seed(), i) - .5) * h * .3)).add(0, h * (.12 + .125 * i), 0);
            Vec3 bend = from.add(right.scale((hash(a.seed(), i + 9) - .5) * .3)).add(0, .13, 0), to = bend.add(right.scale((hash(a.seed(), i + 18) - .5) * .3)).add(0, .1, 0);
            c.ribbon(new Vec3[] {from, bend, to}, .035F, i % 2 == 0 ? CRACK : RED, k, k * .4F);
        }
    }

    /** Pillar of Flame: they go out like a match, all soot; then it catches from the feet and goes up. */
    private static void pillar(Canvas c, Active a, Vec3 at, Vec3 end, float size, float t, float phase) {
        Vec3 feet = a.at(c);
        double high = end.y - at.y;
        if (t < 9) { drawn(c, feet.add(0, .3, 0), 5, t, 9, a.seed(), 1); soot(c, feet.add(0, .9, 0), .4F, t, 14, a.seed(), 4, .7F); return; }
        float u = t - 9, up = 1 - (1 - clamp(u / 8, 0, 1)) * (1 - clamp(u / 8, 0, 1)), fade = 1 - smooth(18, 34, u);
        float clear = smooth(.4F, 2.4F, (float) c.camera().distanceTo(feet.add(0, 1, 0)));
        int rows = minimal() ? 2 : 4;
        for (int i = 0; i < rows; i++) {
            float r = size * (.95F - .17F * i), y = (float) high * up * i / rows;
            curtain(c, feet.add(0, y, 0), r, (float) high * up / rows * 1.5F + .4F, (i % 2 == 0 ? 1 : -1) * phase * 1.5F + i, fade * (.35F + .65F * clear), i == 0 ? BLUE : EMBER);
        }
        sparks(c, feet, 3, u, fade, EMBER, a.seed());
        soot(c, feet.add(0, high * up, 0), .7F, u, 34, a.seed(), 4, .5F);
    }

    // ---- What is there as long as they are

    /** Jets off: they glide, and there is no fire to see them by. */
    static boolean darkJets(int entity) {
        for (ClientReserves.Held held : ClientReserves.of("pyrokinesis")) if (held.entity == entity) return held.flag(PyroMoves.DARK_JETS);
        return false;
    }

    static boolean live() { return ClientReserves.any("pyrokinesis"); }

    static void drawLive(Canvas c) {
        for (ClientReserves.Held held : ClientReserves.of("pyrokinesis")) {
            if (!(c.level.getEntity(held.entity) instanceof Player p) || !p.isAlive() || p.isSpectator() || p.isInvisible() || p.position().distanceToSqr(c.camera()) > 64 * 64) continue;
            float phase = clock(c), clock = c.time();
            boolean own = firstPerson(p);
            Vec3 at = p.getPosition(c.partial);
            // The next spear is somebody else's fire: it goes on in the fist, black, until it is thrown.
            if (held.flag(PyroMoves.SNATCHED)) {
                Vec3 fist = PyroGeometry.castingHand(p, c.partial);
                blackBall(c, fist, .13F, clock, 1);
                wisp(c, fist, clock, p.getId(), .09F, .5F);
            }
            // Runaway: nothing is kept in. It licks off their back and arms, all of it blue.
            if (held.surging() && !own) for (int i = 0; i < (minimal() ? 3 : 7); i++) {
                float turn = i * 2.4F + p.getId(), lick = .5F + .5F * sin(phase * .8F + i * 2.2F);
                Vec3 from = at.add(cos(turn) * .3, .5 + .2 * i, sin(turn) * .3);
                flame(c, from, from.add(cos(turn) * .15, .3 + .35 * lick, sin(turn) * .15), .1F, phase * 1.2F + i, .75F, BLUE);
            }
            // Jets off, in the air: two threads of smoke off the boots, and nothing else to see them by.
            if (held.flag(PyroMoves.DARK_JETS) && !own) for (int s : new int[] {-1, 1}) {
                Vec3 back = p.getDeltaMovement().scale(-6);
                Vec3 side = PyroArt.side(flat(p.getViewVector(c.partial))).scale(.12 * s), from = at.add(side).add(0, .1, 0);
                if (c.soft()) c.ribbon(new Vec3[] {from, from.add(back.scale(.5)), from.add(back)}, new float[] {.07F, .12F, .18F}, ASH, new float[] {.4F, .25F, 0});
            }
            // Their breath smokes, out for three and in for three; at rest, with nobody hurrying them.
            if (!own && !held.spent()) {
                float breath = clock % 120 - 62;
                if (breath > 0 && breath < 26) soot(c, mouth(c, p).add(flat(p.getViewVector(c.partial)).scale(.1 + breath * .012)), .07F, breath, 26, p.getId(), 1, .35F);
            }
        }
    }
}

package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.combat.PowerCombos;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.client.effects.PhoenixGeometry;
import com.jayptucker.heroesevolved.flight.FlightVisualGeometry;
import com.jayptucker.heroesevolved.network.ClientFlightVisualState;
import com.jayptucker.heroesevolved.pyro.PyroFlightGeometry;
import com.jayptucker.heroesevolved.pyro.PyroGeometry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.List;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static net.minecraft.util.Mth.*;

/**
 * Dense flame tongues roll outward and lift away as embers. Every tongue is drawn from Pyrokinesis's own animated pixel
 * flames (Trello #286, {@code tools/generate-pyro-flames.py}): cards from one sheet, crisp bands from a dark red rim to
 * a white-gold heart, each palette in its own rows.
 */
public final class PyroArt {
    /** {@code row}: the palette's first row of tongues on the sheet; its ember row is {@link #EMBER_ROW} plus its index. */
    private record Fire(float[] edge, float[] body, float[] gold, int row, int embers) {}
    private static final Fire EMBER = new Fire(rgb(0xA32813), rgb(0xF76A13), rgb(0xFFBE42), 0, 0);
    private static final Fire BLUE = new Fire(rgb(0x38409E), rgb(0x447EF4), rgb(0x74CCF3), 2, 1);

    /** The sheet the generator bakes: 8 frames of 16 by 24 pixels a row, two rows a palette, then the ember rows. */
    static final net.minecraft.resources.ResourceLocation SHEET = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(
            com.jayptucker.heroesevolved.HeroesEvolved.MOD_ID, "textures/effects/pyro_flames.png");
    private static final float SHEET_SIZE = 128, FRAME_W = 16, FRAME_H = 24, EMBER_CELL = 8, EMBER_ROW = 96;
    private static final int FRAMES = 8;
    private static final float[] SOOT = rgb(0x493833);

    private PyroArt() {}

    static void draw(Canvas c, Active a, float t) {
        if (c.solid()) return;
        boolean blue = a.scale() >= PyroGeometry.BLUE_SCALE;
        float size = a.scale() - (blue ? PyroGeometry.BLUE_SCALE : 0);
        Fire fire = blue ? BLUE : EMBER;
        float phase = (c.tick() % 2400 + c.tickPartial()) * .33F;
        float alpha = fade(t, a.piece().ticks, 1.4F, Math.min(12, a.piece().ticks * .38F));
        Vec3 at = a.origin(), end = a.target();
        switch (a.piece()) {
            case PYRO_FORGE -> {
                Vec3 palm = a.bound(c) instanceof Player p ? PyroGeometry.castingHand(p, c.partial) : at;
                orb(c, palm, .13F + size * .29F, phase, alpha, fire);
                jet(c, palm, palm.add(0, .2 + .58 * size, 0), .18F + .15F * size, phase, alpha, fire, 3, 0);
            }
            case PYRO_SPEAR -> {
                // A fast-moving head unfurls the wake from the palm, and the far end breaks into flame.
                float step = smooth(0, 3.5F, t);
                Vec3 head = at.lerp(end, step);
                Vec3 tail = at.lerp(end, smooth(2.5F, 10, t) * .94F);
                billows(c, head, tail, .29F * size, .45F * size, phase, alpha, fire, a.seed());
                if (t < 8) orb(c, head, size * .24F, phase, alpha, fire);
            }
            case PYRO_BREATH -> {
                Vec3 path = end.subtract(at);
                float reach = (float) path.length();
                if (a.bound(c) instanceof Player p) {
                    at = PyroGeometry.breathOrigin(p, c.partial);
                    end = at.add(path);
                }
                float open = smooth(0, 3, t);
                Vec3 front = at.lerp(end, .42F + .58F * open);
                billows(c, at, front, .28F + size * .15F,
                        reach * (float) PyroGeometry.BREATH_SLOPE * .82F * open, phase, alpha, fire, a.seed());
            }
            case PYRO_FIRESTORM_PRIME -> {
                marker(c, at, size, phase, alpha, fire);
                curtain(c, at, size * (1.22F - smooth(0, a.piece().ticks, t) * .22F), .7F, phase, alpha, fire);
            }
            case PYRO_FIRESTORM -> curtain(c, at, size, 2.05F, phase, alpha, fire);
            case PYRO_COLLAPSE -> {
                marker(c, at, size, phase, alpha * .65F, fire);
                curtain(c, at, size * (1 - .92F * smooth(0, PyroGeometry.COLLAPSE_WARNING, t)),
                        1.2F + t * .20F, -phase * 1.5F, alpha, fire);
            }
            case PYRO_BURST -> burst(c, at, size, t, alpha, phase, fire, a.seed());
            case PYRO_SUN_CHARGE -> {
                float radius = .48F + size * .91F;
                marker(c, end, 4 + 6 * size, phase, alpha, fire);
                orb(c, at, radius, phase, alpha, fire);
            }
            case PYRO_SUN_DROP -> fall(c, at, end, size, PyroGeometry.SUN_FLIGHT, t, phase, alpha, fire);
            case PYRO_LASH -> {
                if (a.bound(c) instanceof Player p) at = PyroGeometry.castingHand(p, c.partial);
                // Two snaking edges wrap the same tether, which shortens with the pulled target.
                jet(c, at, end, .13F, -phase * 1.9F, alpha, fire, minimal() ? 1 : 3, .38F);
                orb(c, end, .20F, phase, alpha, fire);
            }
            case PYRO_MANTLE -> {
                Vec3 body = a.at(c).add(0, .25, 0);
                float clear = smooth(.4F, 2.4F, (float) c.camera().distanceTo(body));
                curtain(c, body, size,
                        1.45F, phase, alpha * (.27F + clear * .73F), fire);
            }
            case PYRO_CAUTERIZE -> {
                Vec3 recipient = a.at(c).add(0, .16, 0);
                curtain(c, recipient, size * .60F, 1.25F, -phase, alpha * .74F, fire);
                if (c.glow()) c.glow(recipient.add(0, 1.1, 0), 1.3F, fire.gold, alpha * .30F);
            }
            case PYRO_MINE_ARM -> {
                marker(c, at, .46F, phase, alpha * .6F, fire);
                orb(c, at.add(0, .10, 0), .10F, phase, alpha, fire);
            }
            case PYRO_MINE_WARN -> {
                marker(c, at, size, -phase, alpha, fire);
                curtain(c, at, size * smooth(0, 5, t), .65F, phase, alpha, fire);
            }
            case PYRO_LANCE -> {
                Vec3 front = at.lerp(end, smooth(0, 2.8F, t));
                Vec3 trail = at.lerp(end, smooth(2, 8, t) * .92F);
                billows(c, front, trail, .40F * size, .8F, -phase * 1.6F, alpha, fire, a.seed());
            }
            case PYRO_SHEPHERD -> {
                if (a.bound(c) instanceof Player p) end = PyroGeometry.castingHand(p, c.partial);
                Vec3 front = at.lerp(end, smooth(0, 9, t));
                Vec3 back = at.lerp(end, smooth(3, 13, t));
                flame(c, back, front, .21F, phase + hash(a.seed(), 2) * TWO_PI, alpha, fire);
            }
            case PYRO_TAKEOFF -> {
                float r = .32F + 1.6F * smooth(0, 10, t);
                curtain(c, at, r, 1.4F * (1 - t / 22), phase, alpha, fire);
                smoke(c, at, t, alpha * .55F, a.seed());
            }
            case PYRO_WAKE -> {
                float thinning = 1 - smooth(0, a.piece().ticks, t);
                Vec3 side = side(end.subtract(at).normalize()).scale(.28 + t * .015);
                Vec3 lift = UP.scale(t * .04);
                for (int sign : new int[]{-1, 1}) {
                    Vec3 offset = side.scale(sign).add(lift);
                    flame(c, end.add(offset), at.add(offset), .13F + size * .12F,
                            phase + sign * 1.7F, thinning * .42F, fire);
                }
                smoke(c, at.lerp(end, .5), t, thinning * .40F, a.seed());
            }
            case PYRO_PHOENIX -> {
                double sweep = clamp((size - 1) / .4F, 0, 1);
                double flap = (1 - sweep) * (.64 * sin(phase * 1.5F) + .12) - sweep * .14;
                Vec3 head = at.lerp(end, Math.min(.9, c.partial));
                float visible = .88F * (1 - smooth(1, 3, t));
                var bird = PhoenixGeometry.pose(head, end.subtract(at), flap, sweep, phase * 1.2);
                if (c.soft()) for (var edge : List.of(bird.leftWing(), bird.rightWing())) {
                    Vec3[] points = edge.toArray(Vec3[]::new);
                    for (int i = 1; i < points.length; i++)
                        c.tri(points[i - 1], points[i], head.subtract(end.subtract(at).normalize().scale(.9)),
                                fire.body, visible * .65F, visible * .45F, 0);
                    c.ribbon(points, .25F, fire.gold, visible * .8F, visible * .34F);
                }
                flame(c, bird.head(), bird.body().getLast(), .34F, phase, visible, fire);
                for (int i = 0; i < bird.feathers().size(); i += minimal() ? 3 : 1) {
                    var feather = bird.feathers().get(i);
                    flame(c, feather.getFirst(), feather.getLast(), .22F, phase + i * .83F, visible, fire);
                }
                for (int i = 0; i < bird.tail().size(); i++) {
                    var plume = bird.tail().get(i);
                    flame(c, plume.getFirst(), plume.getLast(), .24F, phase + i * 1.2F, visible, fire);
                }
                if (c.glow()) c.glow(bird.head(), .33F, fire.gold, visible * .4F);
            }
            case PYRO_JAB -> jab(c, a, at, end, size, t, phase, alpha, fire);
            case PYRO_KICK -> {
                // The rear leg sweeps from its own side across: the crescent unrolls behind the foot and flies out.
                Vec3 forward = flat(end.subtract(at)), right = new Vec3(-forward.z, 0, forward.x);
                int sweep = a.bound(c) instanceof Player p && p.getMainArm() == HumanoidArm.LEFT ? -1 : 1;
                float open = smooth(0, PyroGeometry.KICK_OPEN, t), half = (float) Math.toRadians(PyroGeometry.KICK_HALF_ANGLE);
                float radius = .9F + ((float) PyroGeometry.KICK_REACH - .9F) * (1 - (1 - open) * (1 - open));
                crescent(c, at, forward, right, radius, sweep * half, -sweep * half, smooth(0, 3.2F, t),
                        .25F, phase, alpha * (1 - smooth(7, 12, t) * .55F), fire, a.seed());
            }
            case PYRO_FLIP -> {
                // The feet come up from under the body and over the head: an arc rises in front and flies out.
                Vec3 forward = flat(end.subtract(at));
                float open = smooth(0, PyroGeometry.KICK_OPEN, t);
                float radius = .8F + ((float) PyroGeometry.FLIP_REACH - .8F) * (1 - (1 - open) * (1 - open));
                crescent(c, at, forward, UP, radius, -.55F, 1.45F, smooth(0, 4, t), .23F, .6F, phase,
                        alpha * (1 - smooth(7, 14, t) * .55F), fire, a.seed());
            }
            case PYRO_SWEEP_KICK -> {
                // One leg swept through a full turn at ankle height: a wheel of fire rolls out across the ground.
                float spread = smooth(0, PyroGeometry.SWEEP_OPEN, t);
                float radius = .7F + (size - .7F) * (1 - (1 - spread) * (1 - spread));
                Vec3 floor = at.add(0, .12, 0);
                float start = hash(a.seed(), 1) * TWO_PI;
                crescent(c, floor, new Vec3(1, 0, 0), new Vec3(0, 0, 1), radius, start,
                        start + TWO_PI * smooth(0, PyroGeometry.SWEEP_SPIN, t), 1, .2F, phase, alpha, fire, a.seed());
                curtain(c, at, radius, .2F + .55F * (1 - smooth(3, 14, t)), phase, alpha * .7F, fire);
                marker(c, at, radius, -phase, alpha * .5F, fire);
                smoke(c, at, t, alpha * .7F, a.seed());
            }
            case PYRO_JET_STEP -> jetStep(c, a, at, end, size > 1.5F, t, phase, alpha, fire);
            case PYRO_COUNTER -> {
                // A blow passes through where you were: a flare of flame snaps round the body and lifts away.
                Vec3 body = a.at(c);
                float r = .45F + 1.55F * smooth(0, 5, t);
                float clear = smooth(.4F, 2.4F, (float) c.camera().distanceTo(body.add(0, 1, 0)));
                curtain(c, body, r, 1.7F * (1 - smooth(2, 12, t)) + .2F, -phase * 2, alpha * (.3F + .7F * clear), fire);
                if (c.glow()) c.glow(body.add(0, 1.05, 0), 1.4F * (1 - smooth(0, 8, t)) + .2F, fire.gold, alpha * .45F);
                sparks(c, body, 1.8F, t, alpha, fire, a.seed());
            }
            case PYRO_FLASHOVER -> flashover(c, a, at, end, size, t, phase, fire);
            case PYRO_GLARE -> glare(c, a, at, end, size, t, phase);
            case PYRO_GLARE_HIT -> glareHit(c, a, at, end, size, t, phase);
            case PYRO_WINGBEAT -> wingbeat(c, a, at, end, size, t, phase, fire);
            default -> { }
        }
    }

    private static final float[] WHITE_HOT = rgb(0xF4FBFF);

    /** A fist of flame: a muzzle flare at the knuckles, a tight head with a combed tail, then a splash where it lands. */
    private static void jab(Canvas c, Active a, Vec3 at, Vec3 end, float size, float t, float phase, float alpha, Fire fire) {
        boolean blazing = size > 1.5F;
        float s = blazing ? 1.75F : 1, flight = PyroGeometry.JAB_FLIGHT * (blazing ? 1.35F : 1);
        Vec3 path = end.subtract(at);
        if (path.lengthSqr() < .01) return;
        Vec3 aim = path.normalize();
        float travel = smooth(0, flight, t);
        Vec3 head = at.lerp(end, travel);
        Vec3 tail = at.lerp(end, smooth(1.1F, flight + 4.5F, t) * .97F);
        float flying = alpha * (1 - smooth(flight, flight + 1.5F, t));
        float flare = alpha * (1 - smooth(0, 3, t));
        flame(c, at, at.add(aim.scale(.55 * s)), .13F * s, phase, flare, fire);
        billows(c, head, tail, .15F * s, .2F * s, -phase * 1.3F, flying, fire, a.seed());
        orb(c, head, .15F * s, phase, flying, fire);
        // The splash opens back toward the thrower and lifts.
        float splash = smooth(flight - .5F, flight + 1.5F, t) * (1 - smooth(flight + 1.5F, 9, t));
        if (splash > .01F) {
            Vec3 right = side(aim), up = aim.cross(right);
            int count = minimal() ? 3 : detail() ? 8 : 5;
            for (int i = 0; i < count; i++) {
                float angle = i * TWO_PI / count + hash(a.seed(), i) * .8F;
                Vec3 out = right.scale(cos(angle)).add(up.scale(sin(angle))).scale(.8).add(aim.scale(-.55)).add(0, .25, 0);
                flame(c, end, end.add(out.scale((.45 + .35 * hash(a.seed(), i + 9)) * s * (.4 + .6 * splash))),
                        .12F * s, phase + i * 1.7F, alpha * splash, fire);
            }
            if (c.glow()) c.glow(end, .55F * s, fire.gold, alpha * splash * .5F);
        }
    }

    /**
     * A kicked crescent: tongues of flame along an arc from angle {@code from} to {@code to} in the plane of
     * {@code forward} and {@code lateral}, unrolled to {@code reveal} of its length. Each tongue trails back the way
     * the foot came, and a bright lip runs along the leading edge.
     */
    private static void crescent(Canvas c, Vec3 center, Vec3 forward, Vec3 lateral, float radius, float from, float to,
                                 float reveal, float width, float phase, float alpha, Fire fire, int seed) {
        crescent(c, center, forward, lateral, radius, from, to, reveal, width, .16F, phase, alpha, fire, seed);
    }

    /** {@code thickness}: how far the tongues stray out of the arc's plane, so an arc seen edge-on still has body. */
    private static void crescent(Canvas c, Vec3 center, Vec3 forward, Vec3 lateral, float radius, float from, float to,
                                 float reveal, float width, float thickness, float phase, float alpha, Fire fire, int seed) {
        if (alpha < .01F || reveal <= .01F) return;
        int count = minimal() ? 6 : detail() ? 16 : 11;
        Vec3 normal = forward.cross(lateral).normalize();
        Vec3[] lip = new Vec3[count];
        float[] lipAlpha = new float[count];
        int shown = 0;
        for (int i = 0; i < count; i++) {
            float u = i / (count - 1F);
            if (u > reveal) break;
            float angle = from + (to - from) * u;
            Vec3 radial = forward.scale(cos(angle)).add(lateral.scale(sin(angle)));
            Vec3 back = forward.scale(sin(angle)).add(lateral.scale(-cos(angle))).scale(Math.signum(to - from));
            float taper = .35F + .65F * sin(PI * u);
            // The newest tongues, just thrown from the foot, burn hottest.
            float fresh = .7F + .3F * (1 - smooth(0, .3F, reveal - u));
            // A thick arc (the flip kick, seen edge-on from behind) scatters its roots across the plane as well.
            double stray = thickness > .3F ? thickness * .6 * (hash(seed, i + 40) - .5) : 0;
            Vec3 base = center.add(radial.scale(radius)).add(normal.scale(stray));
            Vec3 tip = base.add(back.scale(.5 + .55 * taper)).add(radial.scale(-.2))
                    .add(normal.scale(thickness * sin(phase * 1.3F + i * 2.1F)));
            flame(c, base, tip, width * (.55F + .65F * taper), phase + i * 1.9F + hash(seed, i), alpha * taper * fresh, fire);
            lip[i] = base.add(radial.scale(.06));
            lipAlpha[i] = alpha * taper * fresh;
            shown++;
        }
        if (c.glow() && shown >= 2) {
            Vec3[] points = java.util.Arrays.copyOf(lip, shown);
            float[] halo = new float[shown], core = new float[shown], wide = new float[shown], thin = new float[shown];
            for (int i = 0; i < shown; i++) {
                float clear = cameraClearance(c, points[i]);
                halo[i] = lipAlpha[i] * .28F * clear;
                core[i] = lipAlpha[i] * .85F * clear;
                wide[i] = width * .9F;
                thin[i] = width * .16F;
            }
            c.ribbon(points, wide, fire.body, halo);
            c.ribbon(points, thin, fire.gold, core);
        }
    }

    /**
     * A jet step: flame blasts from the feet and the trailing palm against the direction of travel, leaves two
     * scorched skid marks and a thin wake. A backflip (flip) fires both feet down and forward instead.
     */
    private static void jetStep(Canvas c, Active a, Vec3 at, Vec3 end, boolean flip, float t, float phase, float alpha, Fire fire) {
        Vec3 path = end.subtract(at);
        if (path.lengthSqr() < .01) return;
        Vec3 dir = path.normalize(), right = side(dir);
        Vec3 feet = a.bound(c) instanceof Player p ? p.getPosition(c.partial) : at.lerp(end, smooth(0, 5, t));
        float pushing = alpha * (1 - smooth(3, 8, t));
        Vec3 exhaust = flip ? dir.scale(-.55).add(0, -.85, 0).normalize() : dir.scale(-1).add(0, -.12, 0).normalize();
        for (int foot : new int[]{-1, 1}) {
            Vec3 nozzle = feet.add(right.scale(foot * .12)).add(0, .12, 0);
            jet(c, nozzle, nozzle.add(exhaust.scale(1.25 + .25 * sin(phase + foot))), .15F, phase + foot,
                    pushing, fire, minimal() ? 1 : 3, .16F);
        }
        if (!flip) {
            // The far arm is flung straight out against the dash: the palm is at shoulder height, an arm's length out.
            Vec3 palm = feet.add(0, 1.36, 0).add(dir.scale(-1.0));
            flame(c, palm, palm.add(dir.scale(-1.05)).add(0, .1, 0), .15F, phase * 1.2F, pushing, fire);
        }
        // The launch blast where the dodge began, spreading and rising away.
        float launch = alpha * (1 - smooth(1, 9, t));
        billows(c, at.add(0, .15, 0), at.add(exhaust.scale(1.8)).add(0, .35, 0), .22F, .55F, phase, launch, fire, a.seed());
        if (c.soft() && !flip) {
            // Two scorched skid marks along the ground, drawn dark with normal blending.
            float scorch = alpha * .55F * (1 - smooth(8, 14, t));
            for (int foot : new int[]{-1, 1}) {
                Vec3 offset = right.scale(foot * .17).add(0, .03, 0);
                Vec3[] marks = new Vec3[6];
                for (int i = 0; i < marks.length; i++)
                    marks[i] = at.lerp(end, .7 * i / (marks.length - 1.0) * smooth(0, 4, t)).add(offset);
                c.ribbon(marks, .06F, SOOT, scorch * .4F, scorch);
            }
        }
        smoke(c, at, t, alpha * .8F, a.seed());
    }

    private static Vec3 flat(Vec3 v) {
        Vec3 level = new Vec3(v.x, 0, v.z);
        return level.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : level.normalize();
    }

    private static void fall(Canvas c, Vec3 sky, Vec3 ground, float radius, float duration,
                             float t, float phase, float alpha, Fire fire) {
        float p = clamp(t / duration, 0, 1);
        Vec3 head = sky.lerp(ground, p * p);
        Vec3 tail = head.lerp(sky, .28).add(0, .6, 0);
        marker(c, ground, radius, phase, alpha, fire);
        jet(c, head, tail, .55F + radius * .07F, phase, alpha, fire, minimal() ? 2 : 6, .85F);
        orb(c, head, .50F + radius * .08F, phase, alpha, fire);
    }

    private static void burst(Canvas c, Vec3 at, float radius, float t, float alpha, float phase, Fire fire, int seed) {
        float p = smooth(0, 12, t);
        float r = radius * (.13F + .87F * p);
        curtain(c, at, r, 1.2F + radius * .31F * sin(PI * (.12F + p * .75F)), phase, alpha, fire);
        float flare = 1 - smooth(3, 16, t);
        jet(c, at.add(0, .17, 0), at.add(0, 1 + radius * .90F * smooth(0, 8, t), 0),
                .6F + radius * .10F, -phase, alpha * flare, fire, minimal() ? 2 : 6, radius * .15F);
        if (c.glow()) c.glow(at.add(0, .5, 0), 1 + radius * .52F, fire.body, alpha * flare * .30F);
        sparks(c, at, radius, t, alpha * flare, fire, seed);
        smoke(c, at, t, alpha, seed);
    }

    private static void marker(Canvas c, Vec3 at, float radius, float phase, float alpha, Fire fire) {
        Vec3 floor = at.add(0, .045, 0);
        if (c.soft()) c.ring(floor, radius, .13F, fire.edge, alpha * .63F);
        if (c.glow()) {
            c.ring(floor, radius, .047F, fire.gold, alpha * .62F);
            for (int i = 0; i < 4; i++)
                c.ring(floor, UP, radius * .94F, .11F, phase + i * HALF_PI, phase + i * HALF_PI + .67F,
                        fire.body, alpha * .52F);
        }
    }

    private static void curtain(Canvas c, Vec3 at, float radius, float height, float phase, float alpha, Fire fire) {
        if (alpha < .005F || radius < .03F) return;
        int count = minimal() ? 7 : detail() ? 19 : 12;
        for (int i = 0; i < count; i++) {
            float angle = i * TWO_PI / count + phase * .12F;
            float tongue = .64F + .36F * sin(phase * 1.8F + i * 2.31F);
            Vec3 base = at.add(cos(angle) * radius, .06, sin(angle) * radius);
            Vec3 tip = base.add(-sin(angle) * height * .39, height * (.40 + tongue * .60), cos(angle) * height * .39);
            flame(c, base, tip, .18F + radius * .105F, phase + i * 1.57F, alpha, fire);
        }
    }

    /** A ball of fire: a heart of pixel flame with tongues licking out all round it and up off its crown. */
    private static void orb(Canvas c, Vec3 at, float radius, float phase, float alpha, Fire fire) {
        if (c.soft()) {
            // Tongues thrown out all round the heart, turning with it.
            int round = minimal() ? 4 : 7;
            for (int i = 0; i < round; i++) {
                float angle = i * TWO_PI / round + phase * .21F, tilt = .35F + .5F * sin(i * 2.1F);
                Vec3 out = new Vec3(cos(angle) * cos(tilt), sin(tilt) * .8 + .25, sin(angle) * cos(tilt)).normalize();
                flame(c, at.subtract(out.scale(radius * .35)), at.add(out.scale(radius * (1.05 + .25 * sin(phase * 1.3F + i)))),
                        radius * .3F, phase + i * 1.3F, alpha, fire);
            }
            // The heart itself, standing up through the middle.
            flame(c, at.add(0, -radius * .95, 0), at.add(0, radius * 1.05, 0), radius * .46F, phase * 1.2F, alpha, fire);
            for (int i = 0; i < 4; i++) {
                float angle = phase * .66F + i * HALF_PI;
                Vec3 rim = at.add(cos(angle) * radius * .65, -.16 * radius, sin(angle) * radius * .65);
                flame(c, rim, rim.add(cos(angle) * radius * .6, radius * (1.18 + .24 * sin(phase + i)),
                        sin(angle) * radius * .6), radius * .52F, phase + i, alpha * .8F, fire);
            }
        }
        if (c.glow()) {
            c.glow(at, radius * 1.8F, fire.body, alpha * .32F);
            c.glow(at, radius * .72F, fire.gold, alpha * .44F);
        }
    }

    private static void smoke(Canvas c, Vec3 at, float t, float alpha, int seed) {
        if (!c.soft() || !detail()) return;
        for (int i = 0; i < 3; i++) {
            float s = .30F + t * .045F;
            Vec3 puff = at.add((hash(seed, i) - .5) * t * .15, .4 + t * .12, (hash(seed, i + 8) - .5) * t * .15);
            // A puff rising through the camera would fill the view; it clears near the eye like the flames do.
            c.cloud(puff, s, s * 1.25F, s, seed + i, t * .06F, alpha * .18F * smooth(1, 8, t) * cameraClearance(c, puff),
                    Shades.smoke(c, SOOT, 0));
        }
    }

    private static void sparks(Canvas c, Vec3 at, float radius, float t, float alpha, Fire fire, int seed) {
        if (c.solid() || alpha < .01F || minimal()) return;
        float spread = smooth(0, 15, t);
        int count = detail() ? 18 : 9;
        for (int i = 0; i < count; i++) {
            float angle = hash(seed, i) * TWO_PI;
            float reach = (.28F + hash(seed, i + count) * .76F) * radius * spread;
            float lift = t * (.06F + .16F * hash(seed, i + count * 2));
            Vec3 ember = at.add(cos(angle) * reach, .3 + lift, sin(angle) * reach);
            if (c.glow()) c.glow(ember, .048F + .032F * hash(seed, i + count * 3), fire.gold, alpha * .55F);
            else ember(c, ember, .16F + .1F * hash(seed, i + count * 3), t * .7F + i * 3, alpha, fire);
        }
    }

    /** A stream of separate tongues that roll over one another and spread as they travel. */
    private static void billows(Canvas c, Vec3 at, Vec3 end, float width, float spread, float phase,
                                float alpha, Fire fire, int seed) {
        Vec3 path = end.subtract(at);
        double length = path.length();
        if (length < .03 || alpha < .01F) return;
        Vec3 axis = path.scale(1 / length), right = side(axis), up = axis.cross(right);
        int count = minimal() ? 4 : detail() ? 11 : 7;
        float stride = phase * .21F;
        for (int i = 0; i < count; i++) {
            float u = frac(stride + (i + hash(seed, i) * .7F) / count);
            float tip = Math.min(1, u + .28F + hash(seed, i + count) * .22F);
            float angle = i * 2.4F + phase * .34F;
            Vec3 radial = right.scale(cos(angle)).add(up.scale(sin(angle)));
            double roll = (.35 + hash(seed, i + count * 2) * .65) * spread;
            Vec3 root = at.lerp(end, u).add(radial.scale(roll * u * .57));
            Vec3 tipAt = at.lerp(end, tip).add(radial.scale(roll * tip)).add(0, width * tip * .5, 0);
            float strength = smooth(0, .14F, u + .07F) * (1 - smooth(.67F, 1, u));
            flame(c, root, tipAt, width * (.75F + .42F * u) + spread * u * .14F,
                    phase * 1.5F + i * 2.1F, strength * alpha, fire);
        }
    }

    private static void jet(Canvas c, Vec3 at, Vec3 end, float width, float phase, float alpha,
                            Fire fire, int count, float spread) {
        Vec3 axis = end.subtract(at).normalize();
        if (axis.lengthSqr() < .01) return;
        Vec3 right = side(axis), up = axis.cross(right);
        for (int i = 0; i < count; i++) {
            float angle = phase * .48F + i * TWO_PI / count;
            float flicker = .73F + .27F * sin(phase * 1.9F + i * 2.2F);
            Vec3 rim = right.scale(cos(angle) * spread * flicker).add(up.scale(sin(angle) * spread * flicker));
            Vec3 tip = at.lerp(end, i == 0 ? .61F + .22F * flicker : .53F + flicker * .47F).add(rim);
            flame(c, at.lerp(end, i == 0 ? 0 : .1F * i / count).add(rim.scale(.10)), tip,
                    width * (i == 0 ? 1.6F : 1.12F), phase + i * 2.3F, alpha, fire);
        }
    }

    /**
     * A tongue of pixel flame from {@code base} toward {@code tip}: a card from the sheet a long tongue stacks two to
     * four of, narrowing toward the tip, each on its own frame of the loop, with an ember or two breaking off the top.
     * {@code width} is the old ribbon's measure: a card is about 4.4 times it across.
     */
    private static void flame(Canvas c, Vec3 base, Vec3 tip, float width, float phase, float alpha, Fire fire) {
        Vec3 path = tip.subtract(base);
        double length = path.length();
        if (alpha < .005F || length < .02) return;
        Vec3 axis = path.scale(1 / length);
        if (c.glow()) {
            Vec3 hot = base.lerp(tip, .18 + .09 * sin(phase));
            c.glow(hot, width * 1.40F, fire.body, alpha * .25F * cameraClearance(c, hot));
            return;
        }
        if (!c.soft()) return;
        float cardW = width * 4.4F, cardH = cardW * FRAME_H / FRAME_W;
        int cards = (int) clamp(Math.round(length / (cardH * .75)), 1, minimal() ? 2 : 4);
        int shape = (Float.floatToIntBits(width) >>> 4) & 1;
        for (int i = 0; i < cards; i++) {
            float u = cards == 1 ? 0 : i / (cards - 1F);
            float h = cards == 1 ? (float) Math.max(length, cardW * .9) : (float) Math.min(length, cardH) * (1 - .22F * u);
            Vec3 foot = base.add(axis.scale((length - h) * u));
            float frame = phase * 1.6F + i * 3.1F;
            float w = cardW * (1 - .34F * u);
            float clear = cameraClearance(c, foot.add(axis.scale(h * .5)), Math.max(w, h));
            int row = fire.row + ((shape + i) & 1);
            int f = Math.floorMod((int) Math.floor(frame), FRAMES);
            c.sprite(SHEET, foot, axis, w, h, f * FRAME_W / SHEET_SIZE, row * FRAME_H / SHEET_SIZE,
                    (f + 1) * FRAME_W / SHEET_SIZE, (row + 1) * FRAME_H / SHEET_SIZE, alpha * clear);
        }
        if (minimal()) return;
        // Embers break off the top and rise, each on its own loop.
        for (int k = 0; k < (detail() ? 2 : 1); k++) {
            float life = frac(phase * .085F + k * .5F + (shape * .27F));
            Vec3 from = base.lerp(tip, .7);
            Vec3 at = from.add(UP.scale(life * (.5 + length * .5))).add(side(axis).scale(sin(phase * .4F + k * 2.3F) * width * 1.2));
            ember(c, at, width * (1.6F - life * .6F), phase * 2 + k * 5, alpha * (1 - life) * cameraClearance(c, at), fire);
        }
    }

    /** One ember from the sheet's ember row: a winking spark, {@code size} across. */
    private static void ember(Canvas c, Vec3 at, float size, float frame, float alpha, Fire fire) {
        if (alpha < .01F || !c.soft()) return;
        int f = Math.floorMod((int) Math.floor(frame), FRAMES);
        float v0 = (EMBER_ROW + fire.embers * EMBER_CELL) / SHEET_SIZE;
        c.sprite(SHEET, at.add(0, -size * .5, 0), UP, size, size, f * EMBER_CELL / SHEET_SIZE, v0,
                (f + 1) * EMBER_CELL / SHEET_SIZE, v0 + EMBER_CELL / SHEET_SIZE, alpha);
    }

    private static float cameraClearance(Canvas c, Vec3 point) {
        return smooth(.48F, 5.76F, (float) point.distanceToSqr(c.cx, c.cy, c.cz));
    }

    /**
     * How far a card of flame {@code size} blocks big shows at {@code point}: it fades out as the camera comes within
     * about its own size, so a flame the camera stands in never fills the screen with a few giant pixels.
     */
    private static float cameraClearance(Canvas c, Vec3 point, float size) {
        float near = .45F * size + .35F, far = 1.3F * size + 1.1F;
        return smooth(near * near, far * far, (float) point.distanceToSqr(c.cx, c.cy, c.cz));
    }

    private static Vec3 side(Vec3 axis) { return (Math.abs(axis.y) > .93 ? new Vec3(0, 0, 1) : UP).cross(axis).normalize(); }
    private static boolean minimal() { return Minecraft.getInstance().options.particles().get() == ParticleStatus.MINIMAL; }
    private static boolean detail() { return Minecraft.getInstance().options.particles().get() == ParticleStatus.ALL; }

    static boolean live() {
        var level = Minecraft.getInstance().level;
        return level != null && level.players().stream().anyMatch(p -> ClientFlightVisualState.isPyroFlight(p.getId()));
    }

    /**
     * Pyrokinesis's own ember flame, for fire that is the power but not a player's move: an overload's wildfire
     * ({@code OverloadArt}), the road burning round Ted in the Last Day's film ({@code LastDayCinematic}). Draw it in the
     * soft and glow passes only.
     */
    public static void emberFlame(Canvas c, Vec3 base, Vec3 tip, float width, float phase, float alpha) {
        flame(c, base, tip, width, phase, alpha, EMBER);
    }

    /** The ember palette's edge, body and gold, for drawing that sits beside {@link #emberFlame}. */
    static float[][] emberColors() { return new float[][] {EMBER.edge(), EMBER.body(), EMBER.gold()}; }

    static void drawLive(Canvas c) {
        if (c.solid()) return;
        for (Player player : c.level.players()) {
            int id = player.getId();
            if (!ClientFlightVisualState.isPyroFlight(id) || !player.isAlive()
                    || player.position().distanceToSqr(c.camera()) > 96 * 96) continue;
            boolean posed = ClientFlightVisualState.isFlightActive(id), diving = ClientFlightVisualState.isPlunging(id);
            boolean boosted = ClientFlightVisualState.isPyroBoosting(id);
            boolean spooling = ClientFlightVisualState.isCharging(id);
            Fire fire = ClientFlightVisualState.isPyroBlue(id) ? BLUE : EMBER;
            Vec3 body = FlightVisualGeometry.bodyCenter(player.getPosition(c.partial));
            float clear = smooth(.55F, 2.35F, (float) c.camera().distanceTo(body));
            if (clear < .01F) continue;
            float phase = (c.tick() % 2400 + c.tickPartial()) * .59F + id;
            if (ClientFlightVisualState.isDiving(id) && !diving) {
                float age = ClientFlightVisualState.phaseAge(id, c.level.getGameTime(), c.partial);
                curtain(c, body.add(0, -.58, 0), 1.45F - smooth(0, 8, age) * .86F,
                        1.48F, -phase, clear * .85F, fire);
                continue;
            }
            Vec3 exhaust = posed ? PyroFlightGeometry.axis(player, true, diving, c.partial).scale(-1) : UP.scale(-1);
            float length = boosted ? 6.4F : diving ? 4.1F : spooling ? 3.6F : posed ? 2.65F : 1.38F;
            Vec3 boots = PyroFlightGeometry.feet(player, posed, diving, c.partial);
            Vec3 lateral = side(exhaust);
            for (int hand : new int[]{-1, 1}) {
                Vec3 palm = PyroFlightGeometry.palm(player, posed, hand, diving, c.partial);
                Vec3 nozzle = boots.add(lateral.scale(hand * .11));
                jet(c, nozzle, nozzle.add(exhaust.scale(length)).add(lateral.scale(hand * (boosted ? .62 : .20))),
                        boosted ? .20F : .15F, phase + hand, .85F * clear, fire, minimal() ? 1 : 3, boosted ? .38F : .15F);
                Vec3 palmExhaust = exhaust.scale(length * .73).add(palm.subtract(body).scale(boosted ? 1.55 : .43));
                flame(c, palm, palm.add(palmExhaust), boosted ? .22F : .14F, phase + hand * 1.4F, clear, fire);
                if (spooling && c.glow()) c.glow(palm, .65F, fire.gold, clear * .55F);
            }
        }
    }

    // ------------------------------------------------------------------
    // Ultimates (pyro/PyroUltimates)
    // ------------------------------------------------------------------

    private static float clock(Canvas c) { return (c.tick() % 2400 + c.tickPartial()) * .33F; }

    /**
     * Rising Sun ({@code PyroUltimates.RisingSun}): the jet-step in, a crescent off the rising knee, a jet of fire from
     * each fist of the flurry, boot jets as the firebender climbs, a wheel of flame round the kicking leg turning blue,
     * the blue axe kick's crescent and the streak it drives down, the dome of fire where the foe lands, and the sun
     * that rises out of it.
     */
    static void sun(Canvas c, Active a, float t) {
        if (c.solid() || UltArt.cut(c, a)) return;
        Player runner = a.bound(c) instanceof Player p ? p : null;
        var foe = UltArt.foe(c, a);
        Vec3 base = a.target(), facing = a.facing(), side = UltArt.side(facing);
        float phase = clock(c);
        int seed = a.seed() * 13 + 3;
        float fh = foe != null ? foe.getBbHeight() : 1.8F;
        Vec3 foeAt = foe != null ? foe.getPosition(c.partial) : base.add(0, com.jayptucker.heroesevolved.pyro.PyroUltimates.RisingSun.height(t), 0);
        Vec3 chest = foeAt.add(0, fh * .6, 0);
        int knee = com.jayptucker.heroesevolved.pyro.PyroUltimates.RisingSun.KNEE, flurry = com.jayptucker.heroesevolved.pyro.PyroUltimates.RisingSun.FLURRY,
                every = com.jayptucker.heroesevolved.pyro.PyroUltimates.RisingSun.EVERY, blows = com.jayptucker.heroesevolved.pyro.PyroUltimates.RisingSun.BLOWS,
                rise = com.jayptucker.heroesevolved.pyro.PyroUltimates.RisingSun.RISE, wheel = com.jayptucker.heroesevolved.pyro.PyroUltimates.RisingSun.WHEEL,
                axe = com.jayptucker.heroesevolved.pyro.PyroUltimates.RisingSun.AXE, impact = com.jayptucker.heroesevolved.pyro.PyroUltimates.RisingSun.IMPACT;
        // The jet-step: fire blasting back from the feet as the body crosses the gap.
        if (t < knee + 2 && runner != null) {
            Vec3 feet = runner.getPosition(c.partial).add(0, .15, 0);
            jet(c, feet, feet.subtract(facing.scale(1.6)).add(0, .2, 0), .22F, phase, UltArt.window(t, 0, knee + 2, 1, 3), EMBER, 3, .12F);
        }
        // The rising knee: a crescent of flame swept up under the foe.
        if (t >= knee && t < knee + 12) {
            float k = smooth(knee, knee + 4, t), f = 1 - smooth(knee + 4, knee + 12, t);
            crescent(c, base.add(0, .9, 0).subtract(facing.scale(.3)), UP, facing, 1.1F, -PI * .6F, PI * .4F, k, .22F, phase, f, EMBER, seed);
            if (c.glow()) c.glow(chest, 1.1F * f, EMBER.gold, f * .5F);
        }
        // The flurry: each blow a jet of fire from the fist that threw it, a burst where it lands.
        for (int i = 0; i < blows; i++) {
            float at = flurry + i * every, age = t - at;
            if (age < 0 || age > 10) continue;
            float f = 1 - smooth(3, 10, age);
            Vec3 fist = runner != null ? PyroGeometry.hand(runner, c.partial, i % 2 == 0) : chest.subtract(facing.scale(1));
            Vec3 tip = fist.lerp(chest, smooth(0, 2, age));
            billows(c, fist, tip.add(facing.scale(.4)), .16F, .22F, phase + i, f, EMBER, seed + i);
            if (age > 1.5F) burst(c, chest.subtract(0, .4, 0), 1.1F, age - 1.5F, f * .7F, phase, EMBER, seed + i * 7);
        }
        // Boot jets while they climb above the foe and hang there; a wheel of flame round the kicking leg that turns blue.
        if (runner != null && t > rise && t < axe + 2) {
            float f = UltArt.window(t, rise, axe + 2, 2, 2);
            Vec3 feet = runner.getPosition(c.partial).add(0, .1, 0);
            for (int s = -1; s <= 1; s += 2) {
                Vec3 boot = feet.add(side.scale(.14 * s));
                jet(c, boot, boot.add(0, -1.3, 0), .14F, phase + s, f, t > wheel + 4 ? BLUE : EMBER, 3, .08F);
            }
            if (t > wheel) {
                float spin = (t - wheel) * .9F;
                Fire fire = t > wheel + 5 ? BLUE : EMBER;
                Vec3 hip = runner.getPosition(c.partial).add(0, .7, 0);
                crescent(c, hip, facing, UP, 1, spin, spin + PI * 1.4F, 1, .2F, .2F, phase, f, fire, seed + 40);
                if (c.glow()) c.glow(hip, .9F, fire.gold, f * .45F);
            }
        }
        // The axe kick: a blue crescent swept down onto the foe, and the streak it drives it down along.
        if (t >= axe && t < impact + 8) {
            float k = smooth(axe, axe + 3, t), f = 1 - smooth(impact, impact + 8, t);
            Vec3 top = base.add(0, com.jayptucker.heroesevolved.pyro.PyroUltimates.RisingSun.ABOVE + .6, 0).subtract(facing.scale(.6));
            crescent(c, top.lerp(chest, .5), facing, UP, 2.2F, PI * .1F, PI * 1.2F, k, .32F, .24F, phase, f, BLUE, seed + 60);
            billows(c, base.add(0, com.jayptucker.heroesevolved.pyro.PyroUltimates.RisingSun.LIFT + 1, 0), foeAt.add(0, fh * .5, 0), .3F, .3F, phase, f, BLUE, seed + 61);
        }
        // The landing: a dome of fire blooms, then a sun rises out of the crater, rays turning slowly.
        if (t >= impact) {
            float age = t - impact, life = a.piece().ticks - impact, f = fade(age, life, 0, 18);
            burst(c, base, 5, age, f, phase, EMBER, seed + 80);
            if (age < 10) burst(c, base, 2.4F, age * 1.4F, f * (1 - age / 10), phase, BLUE, seed + 81);
            float up = smooth(4, 30, age);
            Vec3 sun = base.add(facing.scale(1.6)).add(0, -1.2 + 3.2 * up, 0);
            float r = .6F + 1.5F * up;
            if (c.soft()) c.shell(sun, r, r, r, PI, EMBER.body, f * .55F * up, .7F,
                    (theta, phi) -> .8F + .2F * sin(theta * 6 + phase), phase * .1F);
            if (c.glow()) {
                c.glow(sun, r * 2.4F, EMBER.gold, f * .45F * up);
                c.glow(sun, r * 1.1F, WHITE_HOT, f * .6F * up);
                Vec3 face = facing.scale(-1);
                for (int i = 0; i < 12; i++)
                    c.spoke(sun, face, i * TWO_PI / 12 + phase * .05F, r * 1.15F, r * (1.8F + .4F * sin(phase + i)), .08F, EMBER.gold, f * .5F * up);
            }
        }
    }

    /**
     * Living Flame, one second of it (re-sent each second; the second in the seed, 0 the start): tongues of fire over the
     * whole body, a blue heart at the chest, a ring of heat at the feet. The first second roars up from the ground.
     */
    static void livingFlame(Canvas c, Active a, float t) {
        if (c.solid() || UltArt.cut(c, a)) return;
        var body = a.bound(c);
        if (body == null) return;
        int second = a.seed();
        boolean last = second >= com.jayptucker.heroesevolved.pyro.PyroUltimates.LivingFlame.TICKS / 20 - 1;
        float f = Math.clamp(t / 2 + (second > 0 ? .5F : 0), 0, 1) * (last ? 1 - smooth(8, 22, t) : Math.clamp((a.piece().ticks - t) / 2 + .3F, 0, 1));
        float phase = clock(c);
        Vec3 feet = body.getPosition(c.partial);
        float h = body.getBbHeight();
        float grow = second == 0 ? smooth(0, 10, t) : 1;
        // Tongues licking up from shoulders, arms, hips and back, the body's silhouette in flame.
        int n = UltArt.minimal() ? 6 : 14;
        for (int i = 0; i < n; i++) {
            float ang = i * TWO_PI / n + hash(i, 3) * .4F;
            float y = (.15F + .75F * hash(i, 7)) * h * grow;
            Vec3 root = feet.add(cos(ang) * .3, y, sin(ang) * .3);
            Vec3 tip = root.add(cos(ang) * .25, .5 + .35 * sin(phase + i), sin(ang) * .25);
            flame(c, root, tip, .14F, phase + i * 1.7F, f, EMBER);
        }
        curtain(c, feet, .45F, .8F * grow, phase, f * .8F, EMBER);
        Vec3 heart = feet.add(0, h * .62, 0);
        if (c.glow()) {
            c.glow(heart, .5F, BLUE.gold, f * .7F);
            c.glow(heart, 1.4F, EMBER.body, f * .25F);
            c.ring(feet.add(0, .05, 0), UP, 1.1F + .1F * sin(phase), .05F, 0, TWO_PI, EMBER.gold, f * .5F);
        }
        if (second == 0) burst(c, feet, 2.4F, t * 1.4F, 1 - smooth(4, 20, t), phase, EMBER, a.seed() + 5);
    }

    /** A flare off Living Flame: a jet thrown at someone who struck (seed 0) or a shot burned up (seed 1). */
    static void flare(Canvas c, Active a, float t) {
        if (c.solid()) return;
        float f = fade(t, a.piece().ticks, 0, 7), phase = clock(c);
        Vec3 from = a.origin(), to = a.target();
        if (a.seed() == 1) {
            orb(c, to, .18F * (1 - smooth(0, 8, t)), phase, f, EMBER);
            sparks(c, to, .7F, t, f, EMBER, (int) (to.x * 31));
            return;
        }
        billows(c, from, from.lerp(to, smooth(0, 3, t)), .2F, .3F, phase, f, EMBER, (int) (to.z * 17));
        if (t > 2) burst(c, to.subtract(0, .5, 0), 1.2F, t - 2, f, phase, EMBER, (int) (to.x * 11));
    }

    /** Living Flame's end: the heat taken in goes out in a ring of fire (the scale its radius). */
    static void nova(Canvas c, Active a, float t) {
        if (c.solid()) return;
        float life = a.piece().ticks, f = fade(t, life, 0, 12), phase = clock(c);
        float r = a.scale() * smooth(0, 10, t);
        curtain(c, a.origin(), .5F + r, 1.2F + .6F * (1 - smooth(0, life, t)), phase, f, EMBER);
        burst(c, a.origin(), 2, t, f, phase, BLUE, a.seed());
        if (c.glow()) c.ring(a.origin().add(0, .1, 0), UP, .5F + r, .12F, 0, TWO_PI, EMBER.gold, f * .7F);
    }

    /**
     * Bonfire Vigil, one second (re-sent each second; the second in the seed, 0 the lighting): a pyre of flame tongues
     * standing taller than a person, a hot heart, embers drifting out over everyone it shelters, and a warm ring on the
     * ground where its shelter ends (the scale its radius).
     */
    static void bonfire(Canvas c, Active a, float t) {
        if (c.solid()) return;
        int second = a.seed();
        boolean last = second >= com.jayptucker.heroesevolved.pyro.PyroUltimates.BonfireVigil.TICKS / 20 - 1;
        float f = Math.clamp(t / 2 + (second > 0 ? .5F : 0), 0, 1) * (last ? 1 - smooth(6, 22, t) : Math.clamp((a.piece().ticks - t) / 2 + .3F, 0, 1));
        float phase = clock(c), grow = second == 0 ? smooth(0, 16, t) : 1;
        Vec3 at = a.origin();
        jet(c, at.add(0, .1, 0), at.add(0, 1.2 + 3.8 * grow, 0), .55F, phase, f, EMBER, UltArt.minimal() ? 3 : 7, .5F);
        curtain(c, at, .9F * grow + .2F, 2.2F * grow, phase, f, EMBER);
        orb(c, at.add(0, .8, 0), .45F * grow, phase, f, EMBER);
        float radius = a.scale();
        if (c.glow()) {
            c.glow(at.add(0, 1.5, 0), 4.5F * grow, EMBER.body, f * .22F);
            c.ring(at.add(0, .05, 0), UP, radius, .06F, 0, TWO_PI, EMBER.gold, f * .35F);
            int embers = UltArt.minimal() ? 10 : 34;
            for (int i = 0; i < embers; i++) {
                float k = frac((c.time() * .006F) + hash(second, i) + i / (float) embers);
                float ang = hash(i, 11) * TWO_PI + k * 1.3F, r = .4F + k * radius * .9F;
                Vec3 p = at.add(cos(ang) * r, 1.5 + 4 * sin(k * PI), sin(ang) * r);
                c.glow(p, .06F, i % 4 == 0 ? WHITE_HOT : EMBER.gold, f * .8F * (1 - k * .6F));
            }
        }
        smoke(c, at.add(0, 3, 0), 6 + t * .3F, f * .7F, second);
    }

    /** A friend wrapped in Bonfire Vigil's cocoon of flame (bound to them; scale their height), closing and healing. */
    static void cocoon(Canvas c, Active a, float t) {
        if (c.solid()) return;
        var body = a.bound(c);
        Vec3 feet = body != null ? body.getPosition(c.partial) : a.origin();
        float life = a.piece().ticks, f = fade(t, life, 2, 10), phase = clock(c), h = Math.max(.6F, a.scale());
        float close = 1 - smooth(0, 10, t) * .55F;
        int n = UltArt.minimal() ? 5 : 9;
        for (int i = 0; i < n; i++) {
            float ang = i * TWO_PI / n + phase * .05F;
            Vec3 root = feet.add(cos(ang) * .8 * close, .05, sin(ang) * .8 * close);
            Vec3 tip = feet.add(cos(ang + .6F) * .2, h * 1.05, sin(ang + .6F) * .2);
            flame(c, root, tip, .16F, phase + i, f * .9F, EMBER);
        }
        if (c.glow()) c.glow(feet.add(0, h * .55, 0), h * .7F, EMBER.gold, f * .5F * smooth(6, 16, t));
    }

    // ------------------------------------------------------------------
    // Power combos (combo/ThermalShock, combo/Comet)
    // ------------------------------------------------------------------

    private static final float[] STEAM = rgb(0xE6ECF0);

    /** Where a pyrokinetic's palm is as the viewer sees it: in their own first-person view, in camera space. */
    private static Vec3 palm(Canvas c, Player p, double reach) {
        Minecraft mc = Minecraft.getInstance();
        if (p == mc.player && mc.options.getCameraType() == net.minecraft.client.CameraType.FIRST_PERSON) {
            Vec3 look = p.getViewVector(c.partial), right = Vec3.directionFromRotation(0, p.getViewYRot(c.partial) + 90);
            Vec3 up = right.cross(look).normalize();
            return OwnHand.at(c, p, true, c.camera().add(look.scale(reach + .13)).add(right.scale(p.getMainArm() == HumanoidArm.RIGHT ? .39 : -.39)).subtract(up.scale(.43)));
        }
        return PyroGeometry.hand(p, c.partial, true).add(p.getViewVector(c.partial).scale(reach - .64));
    }

    /**
     * Thermal Shock, the pyrokinetic's half: fire fed into a ball between cupped palms, growing, tongues of flame drawn
     * into it; then the palm thrust out and a jet of fire driven into the ice; at the strike a blast of steam boils out of
     * the bursting ice, a ring of heat runs over the ground, sparks fly. Origin the foe's feet, target the cryokinetic's,
     * scale the foe's height, seed the foe's id.
     */
    static void thermalFire(Canvas c, Active a, float t) {
        if (c.solid()) return;
        Player owner = a.bound(c) instanceof Player p ? p : null;
        var foeBody = c.level.getEntity(a.seed());
        Vec3 feet = foeBody != null ? PowerCombos.feet(foeBody, c.partial) : a.origin();
        float h = Math.max(.6F, a.scale()), life = a.piece().ticks, f = fade(t, life, 1.4F, 10), phase = clock(c);
        int palmAt = com.jayptucker.heroesevolved.combo.ThermalShock.PALM, land = com.jayptucker.heroesevolved.combo.ThermalShock.LAND;
        int seed = a.seed() * 3 + 11;
        Vec3 chest = feet.add(0, h * .5, 0);
        Vec3 hand = owner != null ? palm(c, owner, .55) : a.target().add(0, 1.3, 0);
        // The fire fed between the palms.
        if (t < palmAt + 2) {
            float k = smooth(2, palmAt - 2, t), gone = 1 - smooth(palmAt, palmAt + 2, t);
            orb(c, hand, .1F + .2F * k, phase, f * gone, EMBER);
            int tongues = minimal() ? 2 : 4;
            for (int i = 0; i < tongues; i++) {
                float u = frac(c.time() * .06F + i / (float) tongues);
                float ang = i * TWO_PI / tongues + phase * .1F;
                Vec3 from = hand.add(cos(ang) * (.9 - .7 * u), -.3 + .5 * u, sin(ang) * (.9 - .7 * u));
                flame(c, from, from.lerp(hand, .6), .09F, phase + i, f * gone * sin(PI * u) * k, EMBER);
            }
        }
        // The jet into the ice.
        if (t >= palmAt && t < land + 5) {
            float reach = smooth(palmAt, land, t), out = 1 - smooth(land + 1, land + 5, t);
            Vec3 head = hand.lerp(chest, reach);
            jet(c, hand, head, .3F + .12F * reach, phase, f * out, EMBER, minimal() ? 3 : 6, .18F + .1F * reach);
            billows(c, hand, head, .26F, .4F, phase, f * out * .8F, EMBER, seed);
            if (c.glow()) c.glow(head, .7F, EMBER.gold(), f * out * .5F);
        }
        // The steam, the ring of heat and the sparks.
        if (t >= land) {
            float age = t - land, g = fade(age, life - land, 0, 12);
            if (c.soft()) {
                int puffs = minimal() ? 4 : 9;
                for (int i = 0; i < puffs; i++) {
                    float ang = hash(seed, i) * TWO_PI;
                    double d = (.4 + 2.8 * (1 - Math.exp(-age / 5))) * (.6 + .4 * hash(seed, i + 20));
                    float s = (.7F + age * .06F) * (.7F + .5F * hash(seed, i + 30));
                    Vec3 puff = chest.add(cos(ang) * d, -.3 + age * .07 + hash(seed, i + 40) * h * .6, sin(ang) * d);
                    c.cloud(puff, s, s * .8F, s, seed + i, age * .03F + ang, .6F * g * cameraClearance(c, puff), Shades.smoke(c, STEAM, 0));
                }
            }
            if (c.glow()) {
                float k = smooth(0, 9, age);
                c.ring(feet.add(0, .05, 0), UP, .5F + (float) com.jayptucker.heroesevolved.combat.PowerCombos.SPLASH_RADIUS * k, .12F, 0, TWO_PI,
                        EMBER.body(), .6F * g * (1 - k));
                c.ring(feet.add(0, .06, 0), UP, .5F + (float) com.jayptucker.heroesevolved.combat.PowerCombos.SPLASH_RADIUS * k, .04F, 0, TWO_PI,
                        EMBER.gold(), .8F * g * (1 - k));
                if (age < 4) c.glow(chest, 2.2F, WHITE_HOT, f * (1 - age / 4));
            }
            sparks(c, feet, 3, age, g, EMBER, seed);
        }
    }

    /**
     * Comet, the pyrokinetic's half: fire thrown up from the palm to the foe hanging in the far hand, a shroud of flame
     * round it while it hangs, then a comet's head and a tail of flame along its arc down, and a ring of fire where it
     * lands, a column of flame and sparks. For a boss (the scale past {@code Comet.UNHELD}) the fire gathers into a ball
     * over its head instead and that is what falls. Origin where the foe stood, target the landing, seed the foe's id.
     */
    static void cometFire(Canvas c, Active a, float t) {
        if (c.solid()) return;
        Player owner = a.bound(c) instanceof Player p ? p : null;
        var foeBody = c.level.getEntity(a.seed());
        boolean unheld = a.scale() >= com.jayptucker.heroesevolved.combo.Comet.UNHELD;
        float h = Math.max(.6F, a.scale() - (unheld ? com.jayptucker.heroesevolved.combo.Comet.UNHELD : 0));
        float width = foeBody != null ? PowerCombos.width(foeBody) : .6F;
        float life = a.piece().ticks, f = fade(t, life, 1.4F, 12), phase = clock(c);
        int ignite = com.jayptucker.heroesevolved.combo.Comet.IGNITE, thrown = com.jayptucker.heroesevolved.combo.Comet.THROW,
                land = com.jayptucker.heroesevolved.combo.Comet.LAND;
        int seed = a.seed() * 5 + 13;
        Vec3 from = unheld ? a.origin().add(0, h, 0) : a.origin(), to = unheld ? a.origin().add(0, h * .5, 0) : a.target();
        float tt = Math.min(t, land);
        Vec3 at = com.jayptucker.heroesevolved.combo.Comet.at(from, to, tt);
        Vec3 mid = unheld ? at : at.add(0, h * .5, 0);
        // Fire thrown up from the palm to it.
        if (owner != null && t >= ignite - 4 && t < ignite + 4) {
            float k = smooth(ignite - 4, ignite, t), out = 1 - smooth(ignite + 1, ignite + 4, t);
            Vec3 hand = palm(c, owner, .55);
            billows(c, hand, hand.lerp(mid, k), .3F, .5F, phase, f * out, EMBER, seed);
            jet(c, hand, hand.lerp(mid, k), .26F, phase, f * out, EMBER, minimal() ? 2 : 5, .2F);
        }
        float burning = smooth(ignite, ignite + 3, t) * (1 - smooth(land, land + 1, t));
        if (burning > 0) {
            if (unheld) {
                // A ball of fire gathered over the boss's head.
                float grow = smooth(ignite, thrown, t);
                orb(c, mid, .35F + .6F * grow, phase, f * burning, EMBER);
            } else {
                // A shroud of flame round the held body.
                curtain(c, at, (width * .5F + .15F) * (t < thrown ? 1 : .8F), h * 1.1F, phase, f * burning, EMBER);
                if (c.glow()) c.glow(mid, h * .8F, EMBER.body(), f * burning * .35F);
            }
        }
        // The comet: a head of fire and a tail back along its arc.
        if (t >= thrown && t < land + 1) {
            float back = Math.max(thrown, tt - 3);
            Vec3 tail = com.jayptucker.heroesevolved.combo.Comet.at(from, to, back).add(0, unheld ? 0 : h * .5, 0);
            Vec3 way = mid.subtract(tail);
            Vec3 end = way.lengthSqr() < 1e-4 ? mid.add(0, 1.5, 0) : mid.subtract(way.normalize().scale(2.2 + way.length()));
            jet(c, mid, end, .5F + width * .3F, phase, f, EMBER, minimal() ? 3 : 7, .35F + width * .2F);
            billows(c, mid, end, .45F, .7F, phase, f * .9F, EMBER, seed + 3);
            orb(c, mid, .3F + width * .35F, phase, f, EMBER);
            sparks(c, mid, 1.2F, t - thrown, f, EMBER, seed + 5);
        }
        // Where it lands.
        if (t >= land) {
            float age = t - land;
            Vec3 ground = unheld ? a.origin() : a.target();
            burst(c, ground, 3.8F + width, age, fade(age, life - land, 0, 10), phase, EMBER, seed);
            if (c.glow() && age < 4) c.glow(ground.add(0, 1, 0), 3F, WHITE_HOT, f * (1 - age / 4));
        }
    }

    /**
     * Firewhirl, the pyrokinetic's half ({@code combo/Firewhirl}): fire gathered between the palms while the speedster
     * runs; a jet of it driven into the funnel's foot; flame climbing the wall in a spiral until the whole funnel burns;
     * the foe burning as it rises up the middle, then a comet's tail as it is flung out; a burst of fire where it lands
     * and the whirl dying away. Origin the foe's feet, target where the pyrokinetic stood, seed the foe's id.
     */
    static void whirlFire(Canvas c, Active a, float t) {
        if (c.solid()) return;
        Player owner = a.bound(c) instanceof Player p ? p : null;
        var foeBody = c.level.getEntity(a.seed());
        boolean held = a.scale() < com.jayptucker.heroesevolved.combo.Firewhirl.UNHELD;
        float h = Math.max(.6F, held ? a.scale() : a.scale() - com.jayptucker.heroesevolved.combo.Firewhirl.UNHELD);
        float width = foeBody != null ? PowerCombos.width(foeBody) : .6F;
        Vec3 feet = a.origin(), landing = com.jayptucker.heroesevolved.combo.Firewhirl.landing(feet, a.target());
        double ring = com.jayptucker.heroesevolved.combo.Firewhirl.ring(width), height = com.jayptucker.heroesevolved.combo.Firewhirl.HEIGHT;
        int feed = com.jayptucker.heroesevolved.combo.Firewhirl.FEED, burning = com.jayptucker.heroesevolved.combo.Firewhirl.BURNING,
                lift = com.jayptucker.heroesevolved.combo.Firewhirl.LIFT, fling = com.jayptucker.heroesevolved.combo.Firewhirl.FLING,
                land = com.jayptucker.heroesevolved.combo.Firewhirl.LAND;
        float life = a.piece().ticks, f = fade(t, life, 1.4F, 10), phase = clock(c);
        int seed = a.seed() * 7 + 3;
        Vec3 hand = owner != null ? palm(c, owner, .55) : a.target().add(0, 1.3, 0);
        // Fire gathered between the palms.
        if (t < feed + 2) {
            float k = smooth(2, feed - 2, t), gone = 1 - smooth(feed, feed + 2, t);
            orb(c, hand, .08F + .2F * k, phase, f * gone, EMBER);
        }
        // Driven into the funnel's foot on the near side.
        Vec3 toHand = hand.subtract(feet).multiply(1, 0, 1);
        toHand = toHand.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : toHand.normalize();
        Vec3 foot = feet.add(toHand.scale(com.jayptucker.heroesevolved.combo.Firewhirl.wall(.6, ring))).add(0, .6, 0);
        if (t >= feed && t < feed + 7) {
            float reach = smooth(feed, feed + 2, t), out = 1 - smooth(feed + 4, feed + 7, t);
            Vec3 head = hand.lerp(foot, reach);
            jet(c, hand, head, .3F, phase, f * out, EMBER, minimal() ? 3 : 6, .2F);
            billows(c, hand, head, .25F, .4F, phase, f * out * .8F, EMBER, seed);
        }
        // The whirl: flame climbing the wall in a spiral, turning with the wind, until the whole funnel burns.
        if (t >= feed && t < life) {
            float climbed = smooth(feed + 1, burning, t), dying = smooth(land, land + 12, t);
            double top = height * climbed * (1 - .7 * dying);
            float alpha = f * (1 - dying);
            float turn = (float) (com.jayptucker.heroesevolved.combo.Firewhirl.laps(Math.min(t, land)) * TWO_PI);
            int tongues = minimal() ? 3 : 6;
            for (int i = 0; i < tongues && alpha > .01F && top > .2; i++) {
                int n = 12;
                Vec3[] pts = new Vec3[n];
                float off = turn * .8F + i * TWO_PI / tongues + .4F;
                for (int k = 0; k < n; k++) {
                    double hgt = top * (.03 + .97 * k / (n - 1));
                    double r = com.jayptucker.heroesevolved.combo.Firewhirl.wall(hgt, ring) * (.82 + .12 * sin(phase * .7F + i + k));
                    float ang = off + (float) hgt * .55F;
                    pts[k] = feet.add(cos(ang) * r, hgt, sin(ang) * r);
                }
                if (c.soft()) c.ribbon(pts, .5F, EMBER.edge(), alpha * .35F, 0);
                if (c.glow()) {
                    c.ribbon(pts, .28F, EMBER.body(), alpha * .75F, 0);
                    c.ribbon(pts, .09F, EMBER.gold(), alpha * .9F, 0);
                }
            }
            // The wall itself: rings of flame licking up and round it, one above another as far as the fire has climbed.
            int levels = minimal() ? 1 : 3;
            for (int l = 0; l < levels; l++) {
                double y = top * l / (levels + .5);
                if (y > top - .3) break;
                float r = (float) com.jayptucker.heroesevolved.combo.Firewhirl.wall(y + .4, ring) * .9F;
                float tall = (float) Math.min(1.6 + .4 * l, top - y);
                curtain(c, feet.add(0, y, 0), r, tall * (l == 0 ? climbed : 1), phase + l * 2.1F + turn * .3F, alpha * (.85F - l * .15F), EMBER);
            }
            if (c.glow()) c.glow(feet.add(0, top * .45, 0), (float) top * .35F + .4F, EMBER.body(), alpha * .22F);
            if (t >= land) sparks(c, feet.add(0, top * .5, 0), 2.2F, t - land, alpha, EMBER, seed + 9);
        }
        // The foe burning as it rises up the middle; a comet's tail as it is flung out.
        if (held && t >= lift && t < land + 1) {
            float tt = Math.min(t, land);
            Vec3 at = com.jayptucker.heroesevolved.combo.Firewhirl.at(feet, landing, tt);
            Vec3 mid = at.add(0, h * .5, 0);
            float lit = smooth(lift, burning, t);
            curtain(c, at, width * .5F + .15F, h * 1.1F, phase, f * lit, EMBER);
            if (t >= fling) {
                Vec3 tail = com.jayptucker.heroesevolved.combo.Firewhirl.at(feet, landing, Math.max(fling, tt - 2.5F)).add(0, h * .5, 0);
                Vec3 way = mid.subtract(tail);
                Vec3 end = way.lengthSqr() < 1e-4 ? mid.add(0, 1, 0) : mid.subtract(way.normalize().scale(1.6 + way.length()));
                jet(c, mid, end, .45F + width * .3F, phase, f, EMBER, minimal() ? 3 : 6, .3F);
                orb(c, mid, .25F + width * .3F, phase, f, EMBER);
            }
        } else if (!held && t >= burning && t < land + 1) {
            curtain(c, feet, width * .5F + .3F, h * 1.1F, phase, f * smooth(burning, burning + 4, t), EMBER);
        }
        // Where it comes down.
        if (t >= land) {
            float age = t - land;
            Vec3 ground = held ? landing : feet;
            burst(c, ground, 3F + width, age, fade(age, life - land, 0, 10), phase, EMBER, seed);
            smoke(c, ground.add(0, .5, 0), age, fade(age, life - land, 0, 10) * .6F, seed + 4);
            if (c.glow() && age < 4) c.glow(ground.add(0, 1, 0), 2.4F, WHITE_HOT, f * (1 - age / 4));
        }
    }

    /**
     * Eruption, the pyrokinetic's half ({@code combo/Eruption}): fire gathered between the palms while the cone closes;
     * a jet of it driven into the cone's foot; the seams between its rings glowing from dull red to white as it fills,
     * smoke and light out of its top; then the blow, a column of flame out of the top with the foe thrown up burning on
     * it, a burst of fire round the foot, and the seams of what is left cooling. Origin the foe's feet, target the
     * geokinetic, seed the foe's id, scale the foe's height.
     */
    static void eruptFire(Canvas c, Active a, float t) {
        if (c.solid()) return;
        Player owner = a.bound(c) instanceof Player p ? p : null;
        net.minecraft.world.entity.Entity foeBody = c.level.getEntity(a.seed());
        float h = Math.max(.6F, a.scale()), width = foeBody != null ? PowerCombos.width(foeBody) : .6F;
        Vec3 feet = a.origin();
        int closed = com.jayptucker.heroesevolved.combo.Eruption.CLOSED, feed = com.jayptucker.heroesevolved.combo.Eruption.FEED,
                land = com.jayptucker.heroesevolved.combo.Eruption.LAND, rings = com.jayptucker.heroesevolved.combo.Eruption.RINGS,
                kept = com.jayptucker.heroesevolved.combo.Eruption.KEPT;
        float life = a.piece().ticks, f = fade(t, life, 1.4F, 10), phase = clock(c), heat = com.jayptucker.heroesevolved.combo.Eruption.heat(t);
        double rh = com.jayptucker.heroesevolved.combo.Eruption.ringHeight(h);
        float foot = (float) com.jayptucker.heroesevolved.combo.Eruption.foot(width);
        int seed = a.seed() * 11 + 7;
        Vec3 hand = owner != null ? palm(c, owner, .55) : feet.add(2, 1.3, 0);
        // Fire gathered between the palms.
        if (t < feed + 2) {
            float k = smooth(2, feed - 2, t), gone = 1 - smooth(feed, feed + 2, t);
            orb(c, hand, .08F + .2F * k, phase, f * gone, EMBER);
        }
        // Driven into the cone's foot, and held there while it fills.
        Vec3 toHand = hand.subtract(feet).multiply(1, 0, 1);
        toHand = toHand.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : toHand.normalize();
        Vec3 mouth = feet.add(toHand.scale(foot + .25)).add(0, .45, 0);
        if (t >= feed && t < land) {
            float reach = smooth(feed, feed + 2, t), out = 1 - smooth(land - 4, land, t), thin = 1 - .4F * smooth(feed + 4, land - 4, t);
            Vec3 head = hand.lerp(mouth, reach);
            jet(c, hand, head, .3F * thin, phase, f * out, EMBER, minimal() ? 3 : 6, .2F);
            if (reach >= 1) burst(c, mouth, .6F, (t - feed - 2) % 6, .6F * out * f, phase, EMBER, seed + (int) ((t - feed) / 6));
        }
        // The seams between the rings: dull red, then orange, then white-gold; the kept ones cool after the blow.
        if (t >= closed && c.glow()) {
            for (int k = 1; k < rings; k++) {
                float glow = k < kept ? (t < land ? heat : heat * (1 - smooth(land, land + 10, t))) : (t < land ? heat : 0);
                if (glow <= .01F) continue;
                double r = (com.jayptucker.heroesevolved.combo.Eruption.radius(k - 1, width) + com.jayptucker.heroesevolved.combo.Eruption.radius(k, width)) * .5 + .32;
                Vec3 at = feet.add(0, rh * k, 0);
                float[] col = glow < .5F ? EMBER.edge() : glow < .85F ? EMBER.body() : EMBER.gold();
                c.ring(at, UP, (float) r, .3F, 0, TWO_PI, EMBER.edge(), f * glow * .5F);
                c.ring(at, UP, (float) r, .09F, 0, TWO_PI, col, f * glow);
            }
        }
        Vec3 top = feet.add(0, rh * rings + .1, 0);
        // Light and smoke out of the top while it fills.
        if (t >= feed && t < land) {
            if (c.glow()) c.glow(top, .5F + .6F * heat, EMBER.body(), f * heat * .6F);
            sparks(c, top, .5F + .5F * heat, (t - feed) % 8, f * heat, EMBER, seed + (int) ((t - feed) / 8));
        }
        // The blow: a column of flame out of the top, the foe burning on it, a burst round the foot.
        if (t >= land) {
            float age = t - land, gone = fade(age, life - land, 0, 12);
            Vec3 mouthTop = feet.add(0, rh * kept, 0);
            float rise = smooth(0, 4, age), sink = smooth(6, 16, age);
            Vec3 tip = mouthTop.add(0, 7.5 * rise - 2 * sink, 0);
            // Pixel flame cards are 4.4 times a flame's width across: many narrow tongues, not a few giant ones.
            if (sink < 1) jet(c, mouthTop, tip, .5F + width * .2F, phase, gone * (1 - sink), EMBER, minimal() ? 5 : 12, .65F);
            burst(c, mouthTop.add(0, .4, 0), 1.6F + width * .6F, age, gone, phase, EMBER, seed);
            sparks(c, mouthTop.add(0, 2, 0), 3.5F, age, gone, EMBER, seed + 3);
            if (age >= 6) smoke(c, mouthTop.add(0, 5, 0), age - 6, gone * .6F, seed + 5);
            curtain(c, feet, foot + .3F, 1.6F * (1 - smooth(4, 14, age)), phase, gone, EMBER);
            if (c.glow() && age < 4) c.glow(mouthTop.add(0, 1, 0), 3.2F, WHITE_HOT, f * (1 - age / 4));
            if (foeBody != null && foeBody.isAlive() && age < 14) {
                Vec3 at = PowerCombos.feet(foeBody, c.partial);
                curtain(c, at, width * .5F + .15F, h * 1.1F, phase, gone * (1 - smooth(8, 14, age)), EMBER);
            }
        }
    }

    // ------------------------------------------------------------------
    // The tree's actives of December 2026 (pyro/Flashover, SearingGlare, Wingbeat)
    // ------------------------------------------------------------------

    private static boolean firstPerson(Player p) {
        Minecraft mc = Minecraft.getInstance();
        return p == mc.player && mc.options.getCameraType() == net.minecraft.client.CameraType.FIRST_PERSON;
    }

    /**
     * A ring marked on the ground that fills until it bursts: its whole line at once, faint (the plan); from {@code from}
     * a tongue of flame runs round it, closing the circle exactly on {@code until}, while low flames along it rise toward
     * the burst. The burst itself is {@code PYRO_BURST}, which the server sends on that tick; the ring is gone with it.
     */
    private static void fuse(Canvas c, Vec3 at, float radius, float t, float from, float until, float phase, float alpha, Fire fire) {
        float a = alpha * (1 - smooth(until - .5F, until + 1.5F, t));
        if (a < .01F || radius < .05F) return;
        float filled = clamp((t - from) / Math.max(.5F, until - from), 0, 1), lit = smooth(from - 1, from + .5F, t);
        Vec3 floor = at.add(0, .05, 0);
        float start = HALF_PI, head = start + TWO_PI * filled;
        Vec3 tip = floor.add(cos(head) * radius, 0, sin(head) * radius);
        if (c.glow()) {
            c.ring(floor, radius, .035F, fire.gold, a * (.35F + .3F * lit));
            if (filled > 0) c.ring(floor, UP, radius, .12F, start, head, fire.gold, a * .65F * lit);
            c.glow(tip.add(0, .2, 0), .45F + .3F * filled, WHITE_HOT, a * .5F * lit);
        }
        if (c.soft()) {
            c.ring(floor, radius, .1F, fire.edge, a * .45F);
            if (filled > 0) c.ring(floor, UP, radius, .16F, start, head, fire.body, a * .55F * lit);
            // The running head of the fuse, and the flames it leaves standing behind it, rising as the time runs out.
            flame(c, tip, tip.add(0, .45 + .35 * filled, 0), .16F, phase * 1.4F, a * lit, fire);
            if (!minimal()) {
                int count = detail() ? 12 : 7;
                for (int i = 0; i < count; i++) {
                    float u = i / (float) count;
                    if (u > filled) break;
                    float angle = start + TWO_PI * u;
                    Vec3 base = floor.add(cos(angle) * radius, 0, sin(angle) * radius);
                    float rise = (.14F + .5F * filled) * (.7F + .3F * sin(phase * 1.7F + i * 2.3F));
                    flame(c, base, base.add(0, rise, 0), .1F + .03F * radius, phase + i * 1.9F, a * lit * .8F, fire);
                }
            }
        }
    }

    /**
     * Flashover, one marked foe: an ember thrown from the visible hand along a low arc with a hot tail lands where the foe
     * stood by {@code FLASHOVER_THROWN}, snapping its ring in with a bright seam, and the ring's fuse burns round until it
     * bursts on {@code FLASHOVER_WARNING}. Origin the hand, target the fixed spot, scale the ring's radius.
     */
    private static void flashover(Canvas c, Active a, Vec3 at, Vec3 end, float radius, float t, float phase, Fire fire) {
        float flight = PyroGeometry.FLASHOVER_THROWN, until = PyroGeometry.FLASHOVER_WARNING;
        if (t < flight + 1) {
            Vec3 hand = a.bound(c) instanceof Player p ? palm(c, p, .55) : at;
            Vec3 land = end.add(0, .3, 0);
            float arc = (float) hand.distanceTo(land) * .16F;
            float u = clamp(t / flight, 0, 1), back = Math.max(0, u - .28F);
            Vec3 head = hand.lerp(land, 1 - (1 - u) * (1 - u)).add(0, arc * sin(PI * u), 0);
            Vec3 tail = hand.lerp(land, 1 - (1 - back) * (1 - back)).add(0, arc * sin(PI * back), 0);
            float f = 1 - smooth(flight, flight + 1, t);
            jet(c, head, tail, .1F, phase * 1.6F, f * .9F, fire, minimal() ? 1 : 2, .04F);
            orb(c, head, .13F, phase, f, fire);
        }
        // The seam the ember lights as it lands: a bright ring thrown out to the fuse's line.
        float seam = smooth(flight - .5F, flight + 2, t) * (1 - smooth(flight + 1.5F, flight + 4, t));
        if (seam > .01F) {
            float r = radius * (.2F + .8F * smooth(flight - .5F, flight + 1.5F, t));
            if (c.glow()) c.ring(end.add(0, .07, 0), r, .09F, WHITE_HOT, seam * .8F);
            if (c.soft()) c.ring(end.add(0, .06, 0), r, .14F, fire.gold, seam * .5F);
            sparks(c, end, radius * .7F, t - flight, seam, fire, a.seed());
        }
        fuse(c, end, radius, t, flight, until, phase, 1, fire);
    }

    /**
     * Searing Glare, the cast (bound to the caster): the cone's line faint from the press (the plan), a point of fire fed
     * between the cupped palms that grows and whitens through {@code GLARE_WINDUP}, then the flash: a white heart at the
     * palms, a ring thrown out across the aim, and rays running down the cone to its reach. Origin the hand at the press,
     * target the cone's far end along the fixed aim, scale its reach.
     */
    private static void glare(Canvas c, Active a, Vec3 at, Vec3 end, float reach, float t, float phase) {
        Fire fire = BLUE;
        float windup = PyroGeometry.GLARE_WINDUP;
        Vec3 aim = end.subtract(at);
        if (aim.lengthSqr() < 1e-4) return;
        aim = aim.normalize();
        Player p = a.bound(c) instanceof Player b ? b : null;
        boolean own = p != null && firstPerson(p);
        Vec3 hand = p != null && t < windup + 1 ? palm(c, p, .42) : at;
        // The plan: the cone's edges and its far arc, faint, fixed from the press.
        float plan = smooth(0, 2, t) * (1 - smooth(windup, windup + 2, t));
        if (plan > .01F && (c.glow() || c.soft())) {
            Vec3 level = flat(aim), right = new Vec3(-level.z, 0, level.x);
            float half = (float) Math.toRadians(PyroGeometry.GLARE_HALF_ANGLE), heading = (float) Math.atan2(level.z, level.x);
            float[] color = c.glow() ? fire.gold : fire.edge;
            for (int sign : new int[] {-1, 1}) {
                Vec3 edge = level.scale(cos(half)).add(right.scale(sign * sin(half)));
                c.line(at.add(edge.scale(.8)), at.add(edge.scale(reach)), .05F, color, plan * .35F, plan * .1F);
            }
            c.ring(at, UP, reach, .06F, heading - half, heading + half, color, plan * .3F);
        }
        if (t < windup) {
            // Fire fed into a point between the palms: tongues drawn in from all round, the point growing and whitening.
            float u = smooth(0, windup, t);
            orb(c, hand, .05F + .13F * u, phase * 1.5F, .9F, fire);
            if (c.soft() && !minimal()) for (int i = 0; i < 4; i++) {
                float angle = i * HALF_PI + phase * .4F;
                Vec3 out = new Vec3(cos(angle), .5 * sin(angle * 2), sin(angle)).normalize().scale(.45 * (1 - u) + .1);
                flame(c, hand.add(out), hand, .07F, phase + i * 2, .7F * (1 - u * .5F), fire);
            }
            if (c.glow()) c.glow(hand, .12F + .3F * u, WHITE_HOT, .3F + .6F * u);
            return;
        }
        // The flash: it burns white for an instant, then it is gone.
        float age = t - windup, f = 1 - smooth(0, 5, age);
        if (f < .01F) return;
        if (c.glow()) {
            c.glow(at, (own ? .9F : 2.8F) * (.6F + .4F * f), WHITE_HOT, f * (own ? .55F : .95F));
            c.glow(at.add(aim.scale(2)), 1.6F * f, fire.gold, f * .35F);
        }
        Vec3 across = side(aim), over = aim.cross(across);
        if (c.glow() || c.soft())
            c.ring(at.add(aim.scale(.4)), aim, .2F + 1.6F * smooth(0, 3, age), .07F, 0, TWO_PI, c.glow() ? WHITE_HOT : fire.body, f * .7F);
        int rays = minimal() ? 5 : detail() ? 13 : 9;
        float half = (float) Math.toRadians(PyroGeometry.GLARE_HALF_ANGLE) * .9F, run = smooth(0, 2, age);
        for (int i = 0; i < rays; i++) {
            float spin = hash(a.seed(), i) * TWO_PI, open = half * sqrt(hash(a.seed(), i + rays));
            Vec3 dir = aim.scale(cos(open)).add(across.scale(sin(open) * cos(spin))).add(over.scale(sin(open) * sin(spin)));
            Vec3 from = at.add(dir.scale(own ? 1.2 : .4)), to = at.add(dir.scale(reach * (.55F + .45F * hash(a.seed(), i + 2 * rays)) * Math.max(.05F, run)));
            if (c.glow()) c.line(from, to, .1F * f, WHITE_HOT, f * .7F, 0);
            else if (c.soft()) c.line(from, to, .05F * f, fire.gold, f * .5F, 0);
        }
    }

    /**
     * Searing Glare, one seared foe (bound to it): a white flash on its face, a ring thrown out on the face's plane toward
     * the light, chips of blue-white fire thrown off it, and a wisp of smoke after. Origin its eyes, target the light,
     * scale its height.
     */
    private static void glareHit(Canvas c, Active a, Vec3 at, Vec3 light, float height, float t, float phase) {
        Vec3 eyes = a.bound(c) instanceof net.minecraft.world.entity.LivingEntity e ? e.getEyePosition(c.partial) : at;
        Vec3 toward = light.subtract(eyes);
        toward = toward.lengthSqr() < 1e-4 ? UP : toward.normalize();
        float scale = clamp(height / 1.8F, .5F, 3);
        Vec3 face = eyes.add(toward.scale(.3 * scale));
        float f = 1 - smooth(0, 5, t), ring = 1 - smooth(2, 9, t);
        if (c.glow()) c.glow(face, (.5F + .35F * f) * scale, WHITE_HOT, f * .85F);
        if (c.glow() || c.soft())
            c.ring(face, toward, (.15F + .85F * smooth(0, 6, t)) * scale, .06F, 0, TWO_PI, c.glow() ? WHITE_HOT : BLUE.body, ring * .7F);
        sparks(c, face.add(0, -.3, 0), .8F * scale, t, 1 - smooth(4, 13, t), BLUE, a.seed());
        smoke(c, face.add(0, -.3, 0), t, .5F * (1 - smooth(7, 14, t)), a.seed());
    }

    /**
     * Wingbeat (bound to the caster): wings of flame burst raised from the back and beat once, down and forward, then
     * fold away as fire; a downdraft of flame is driven into the ground; the ring there, marked at once, fills until it
     * bursts on {@code WING_WARNING}. In first person the wings are anchored at the camera and swept far enough forward
     * that their tips cross the lower corners of the view. Origin the marked ground, target a step along the aim, scale
     * the ring's radius (0 for the second beat: the wings alone).
     */
    private static void wingbeat(Canvas c, Active a, Vec3 at, Vec3 end, float radius, float t, float phase, Fire fire) {
        Player p = a.bound(c) instanceof Player b ? b : null;
        if (radius > .1F) {
            fuse(c, at, radius, t, 0, PyroGeometry.WING_WARNING, phase, 1, fire);
            if (p != null) {
                float draft = smooth(0, 1.5F, t) * (1 - smooth(3, PyroGeometry.WING_WARNING, t));
                Vec3 body = p.getPosition(c.partial).add(0, .8, 0);
                if (body.y - at.y > .6) jet(c, body, at.add(0, .1, 0), .3F, -phase * 1.3F, draft * .8F, fire, minimal() ? 2 : 4, radius * .22F);
            }
        }
        if (p == null) return;
        float beat = smooth(0, 3, t), fold = 1 - smooth(5, 13, t);
        if (fold < .01F) return;
        boolean own = firstPerson(p);
        Vec3 forward = Vec3.directionFromRotation(0, p.getViewYRot(c.partial)), right = new Vec3(-forward.z, 0, forward.x);
        Vec3 root = own ? c.camera().add(0, -.25, 0).subtract(forward.scale(.1))
                : p.getPosition(c.partial).add(0, 1.3, 0).subtract(forward.scale(.25));
        float span = 2.5F, lift = lerp(beat, 1.0F, -.55F), sweep = lerp(beat, -.3F, own ? .95F : .45F);
        int points = 6;
        for (int sign : new int[] {-1, 1}) {
            Vec3[] edge = new Vec3[points];
            for (int k = 0; k < points; k++) {
                float u = k / (points - 1F), l = lift * (.65F + .35F * u) + .1F * sin(phase * .9F + u * 3), s = sweep * (.4F + .6F * u);
                Vec3 dir = right.scale(sign * cos(l) * cos(s)).add(forward.scale(cos(l) * sin(s))).add(UP.scale(sin(l)));
                edge[k] = root.add(right.scale(sign * .18)).add(dir.scale(span * u));
            }
            // Feathers trail against the stroke: up and back on the downbeat, drooping as the wing folds.
            Vec3 trail = UP.scale(beat < 1 ? .55 * (1 - beat) - .3 * beat : -.3).subtract(forward.scale(.35));
            int first = own ? 2 : 1;
            if (c.soft()) {
                for (int k = first; k < points; k++) {
                    Vec3 hang = edge[k].add(trail.scale(1.4 * (1 - .12 * k)));
                    if (!own) c.tri(edge[k - 1], edge[k], hang, fire.body, fold * .5F, fold * .45F, 0);
                    flame(c, edge[k], hang, .2F - .015F * k, phase + k * 1.3F + sign, fold * .9F, fire);
                }
                c.ribbon(java.util.Arrays.copyOfRange(edge, first - 1, points), .14F, fire.gold, fold * .8F, fold * .3F);
            }
            if (c.glow()) c.glow(edge[points - 1], .4F, fire.gold, fold * .4F);
        }
    }
}

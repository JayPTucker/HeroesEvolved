package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.combat.PowerCombos;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.flight.FlightVisualGeometry;
import com.jayptucker.heroesevolved.hydro.HydroGeometry;
import com.jayptucker.heroesevolved.hydro.HydroService;
import com.jayptucker.heroesevolved.network.ClientArmPoseState;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static net.minecraft.util.Mth.*;

/**
 * Living water. Every Hydrokinesis piece is drawn from a handful of shapes: a {@link #tube} of glassy water lit by the
 * sun (sea-blue in its depths, teal where it thins, paler at the silhouette), a {@link #sheet} for waves and walls, a
 * white {@link #foam} lip wherever water curls or breaks, {@link #spray} thrown in arcs that fall, {@link #ripple}s on
 * the ground, and a {@link #splash} that combines them. Water is drawn with normal blending, so it reads as water and
 * not as light; only thin specular glints go in the glow pass.
 *
 * <p>Palette: {@code DEEP 0B3A5C} depths and shadow, {@code SEA 1F78B4} body, {@code TEAL 3CC2D6} thin water,
 * {@code SHALLOW 9EE8F2} highlights and healing glow, {@code FOAM F2FBFF} foam and spray, {@code ICE CDEFFF} ice.
 * Water pulled from the air (too little carried) is drawn thinner and paler.</p>
 */
final class HydroArt {
    static final float[] DEEP = rgb(0x0B3A5C), SEA = rgb(0x1F78B4), TEAL = rgb(0x3CC2D6);
    static final float[] SHALLOW = rgb(0x9EE8F2), FOAM = rgb(0xF2FBFF), ICE = rgb(0xCDEFFF), CLOUD = rgb(0x5E6E7E);

    private HydroArt() {}

    static void draw(Canvas c, Active a, float t) {
        if (c.solid()) return;
        boolean thin = a.scale() >= HydroGeometry.THIN;
        float size = a.scale() - (thin ? HydroGeometry.THIN : 0);
        float k = thin ? .62F : 1, pale = thin ? .35F : 0;
        float alpha = fade(t, a.piece().ticks, 1.2F, Math.min(9, a.piece().ticks * .45F)) * (thin ? .8F : 1);
        float phase = (c.tick() % 2400 + c.tickPartial()) * .35F;
        Vec3 at = a.origin(), end = a.target();
        Player owner = a.bound(c) instanceof Player p ? p : null;
        int seed = a.seed();
        switch (a.piece()) {
            case HYDRO_SPLASH -> splash(c, at, size, t, alpha, seed, pale, true);
            case HYDRO_WHIRLPOOL -> whirlpool(c, at, size, t, alpha, phase, seed, pale);
            case HYDRO_DELUGE -> deluge(c, at, size, t, alpha, phase, seed, pale);
            case HYDRO_VAULT -> geyser(c, at, size * .6F, 3.4F, t, a.piece().ticks, alpha, phase, seed, pale);
            case HYDRO_POUR -> {
                // A bucket poured into the reservoir: water spills from the main hand, arcs down into the waist and
                // closes round it as a ring that joins the stream carried there (the Undertow's climb, the other way).
                if (owner == null) return;
                Vec3 hand = hand(c, owner, true);
                Vec3 waist = HydroGeometry.waist(owner, c.partial);
                float pour = smooth(0, 6, t), join = smooth(5, 11, t);
                Vec3 into = waist.add(cos(phase * .2F) * .62, 0, sin(phase * .2F) * .62);
                arm(c, hand, hand.lerp(into, pour), .1F, .05F, UP.scale(.45), phase, alpha * (1 - .7F * join), seed, pale);
                ringTube(c, waist, .95F - .33F * join, .07F + .03F * join, phase * 2, TWO_PI * (.35F + .65F * join), alpha * join, pale);
                if (t < 8) splash(c, hand, .35F, t, alpha * .6F, seed, pale, false);
                if (t > 5) splash(c, into, .45F, t - 5, alpha * .7F, seed, pale, false);
            }
            case HYDRO_GEYSER_MARK -> {
                // Rings close in on the spot as the water gathers under it; bubbles break the surface.
                float build = smooth(0, HydroGeometry.GEYSER_DELAY, t);
                Vec3 floor = at.add(0, .05, 0);
                ripple(c, floor, size, .07F, alpha * (.45F + .45F * build));
                for (int i = 0; i < 3; i++) {
                    float r = size * (1 - frac(build * 1.6F + i / 3F));
                    ripple(c, floor, r, .05F, alpha * .7F);
                }
                bubbles(c, floor, size * .8F, t, alpha * build, seed);
                if (c.soft()) c.disc(floor, UP, size * .55F * build, DEEP, alpha * .35F, 0);
            }
            case HYDRO_GEYSER -> geyser(c, at, size, 7, t, a.piece().ticks, alpha, phase, seed, pale);
            case HYDRO_RAIN -> rain(c, owner != null ? owner.getPosition(c.partial) : at, size, fade(t, a.piece().ticks, 2, 2), phase, seed);
            case HYDRO_AWAKEN -> awaken(c, owner != null ? owner.getPosition(c.partial) : at, end, size, t, alpha, phase, seed);
            default -> WaterArt.draw(c, a, t);
        }
    }

    // ------------------------------------------------------------------
    // The kit
    // ------------------------------------------------------------------

    /**
     * A whip: it unrolls from the hand along a bowed arc ({@code bend}), a pulse of water running ahead to the tip;
     * the arc straightens as it cracks at {@code flight}, then the water snaps back into the hand.
     */
    private static void whip(Canvas c, Vec3 from, Vec3 to, float t, float flight, float width, float alpha, float phase,
                             int seed, Vec3 bend, float pale) {
        Vec3 path = to.subtract(from);
        double length = path.length();
        if (length < .05 || alpha < .01F) return;
        Vec3 aim = path.scale(1 / length), across = side(aim);
        float unroll = smooth(0, flight, t), crack = smooth(flight - 1, flight + 1, t), retract = smooth(flight + 2, flight + 7, t);
        float tip = unroll * (1 - retract);
        if (tip < .02F) return;
        int n = minimal() ? 10 : 16;
        Vec3[] spine = new Vec3[n];
        float[] radius = new float[n], alphas = new float[n];
        float gone = alpha * (1 - smooth(flight + 6, flight + 9, t));
        for (int i = 0; i < n; i++) {
            float u = tip * i / (n - 1F);
            double sway = sin(u * TWO_PI * 1.2F - t * 1.3F + phase * .2F) * .14 * (1 - crack * .7F) * u;
            spine[i] = from.add(aim.scale(length * u)).add(bend.scale(sin(PI * u / Math.max(.3F, unroll)) * length * .13 * (1 - crack)))
                    .add(across.scale(sway));
            float pulse = (float) Math.exp(-(u - unroll) * (u - unroll) / .012F) * (1 - crack);
            radius[i] = width * (1 - .55F * u) + width * .6F * pulse;
            alphas[i] = gone * (.75F + .25F * smooth(0, .1F, u));
        }
        tube(c, spine, radius, alphas, pale);
        // The crack: a flash of foam at the tip as it snaps straight.
        if (crack > 0 && crack < 1 && c.glow()) c.glow(spine[n - 1], .32F, SHALLOW, gone * .5F * sin(PI * crack));
    }

    /** Water turning on the ground, {@code ring} out. */
    private static void whirlpool(Canvas c, Vec3 at, float ring, float t, float alpha, float phase, int seed, float pale) {
        WaterShapes.whirl(c, at.add(0, .03, 0), ring, c.time() * 1.2F, .35F, false, skin(new float[] {alpha}, pale));
    }

    /** A dome of standing water over the field: thin enough to see through, ribs of it running round, foam at its foot. */
    private static void dome(Canvas c, Vec3 center, float radius, float alpha, float phase, int seed) {
        if (alpha < .01F || !c.soft() || radius < .2F) return;
        int rows = 9, m = minimal() ? 20 : 34;
        Vec3[][] g = new Vec3[rows + 1][m];
        for (int i = 0; i <= rows; i++) for (int j = 0; j < m; j++) {
            float v = i / (float) rows * HALF_PI, a = j / (float) m * TWO_PI, r = radius * (1 + .015F * sin(a * 6 - phase * 1.4F + v * 5));
            g[i][j] = center.add(cos(a) * cos(v) * r, .03 + sin(v) * r * .85, sin(a) * cos(v) * r);
        }
        WaterShapes.skin(c, g, true, true, 1, WaterShapes.Look.PLAIN.fade(.34F * alpha), (i, j) -> i == 0 ? .9F : sin(j * TWO_PI / m * 6 + i * .8F - phase * .9F) > .9F ? .55F : 0);
        for (int k = 0; k < (minimal() ? 3 : 6); k++) {
            float turn = k / 6F * TWO_PI + phase * .12F;
            WaterShapes.rope(c, WaterShapes.line(16, u -> { float v = u * HALF_PI * .96F, a = turn + u * 1.4F; return center.add(cos(a) * cos(v) * radius, .05 + sin(v) * radius * .85, sin(a) * cos(v) * radius); }),
                    u -> radius * .022F * (1.2F - u), c.time(), 0, WaterShapes.Look.PLAIN.fade(.85F * alpha));
        }
    }

    /** A spring at a friend's feet: still water with a little fountain standing in it. */
    private static void spring(Canvas c, Vec3 center, float radius, float alpha, float phase, int seed) {
        if (alpha < .01F) return;
        float t = c.time();
        WaterShapes.whirl(c, center.add(0, .03, 0), radius, t * .3F, .05F, true, skin(new float[] {alpha}, .35F));
        WaterShapes.pillar(c, center.add(0, .04, 0), 1.05F * alpha, .16F, .07F, t, WaterShapes.Look.PLAIN.fade(alpha));
        WaterShapes.drops(c, center.add(0, 1.05, 0), t % 12, 5, .08F, (int) (t / 12) + seed, 1, Vec3.ZERO, 12, alpha);
    }

    /** The waterspout coming down: a column of water falls on the spot and runs outward in a ring that breaks. */
    private static void deluge(Canvas c, Vec3 at, float radius, float t, float alpha, float phase, int seed, float pale) {
        float fall = smooth(0, 4, t);
        Vec3 floor = at.add(0, .05, 0);
        if (t < 8) {
            float top = 12 * (1 - fall) + .5F, collapse = 1 - smooth(3, 8, t);
            int n = 8;
            Vec3[] spine = new Vec3[n];
            float[] r = new float[n], a = new float[n];
            for (int i = 0; i < n; i++) {
                float u = i / (n - 1F);
                spine[i] = floor.add(sin(phase + u * 3) * .3, top + (14 - top) * u, cos(phase + u * 3) * .3);
                r[i] = radius * .32F * collapse * (1 - .4F * u);
                a[i] = alpha * collapse;
            }
            tube(c, spine, r, a, pale);
        }
        float spread = smooth(3, 16, t);
        float height = 1.6F * (1 - smooth(6, 20, t));
        WaterArt.surge(c, floor, radius * spread, height * .8F, c.time(), skin(new float[] {alpha * (1 - smooth(16, 26, t))}, pale));
        ripple(c, floor, radius * smooth(2, 22, t), .1F, alpha * (1 - smooth(16, 26, t)));
        if (t > 3) splash(c, floor, radius * .45F, t - 3, alpha, seed, pale, true);
    }

    /**
     * A geyser: the column of water shoots up from the ground to its height, a crown of foam bursts at the top and falls
     * as spray, and the column collapses from the top down. Used for a Geyser and for a Geyser Vault.
     */
    private static void geyser(Canvas c, Vec3 at, float radius, float top, float t, int life, float alpha, float phase,
                               int seed, float pale) {
        Vec3 floor = at.add(0, .03, 0);
        float shoot = smooth(0, 3, t), collapse = smooth(life * .45F, life * .85F, t);
        float height = top * shoot * (1 - collapse * .9F);
        if (height > .1F) WaterShapes.pillar(c, floor, height, radius * .7F, radius * .42F, c.time() * 1.6F, skin(new float[] {alpha * (1 - collapse * .5F)}, pale));
        Vec3 crown = floor.add(0, height, 0);
        // It boils over at the top: a thick head of it, and what is thrown off falls all round.
        if (height > .4F) WaterShapes.mound(c, crown.add(0, -.12, 0), radius * .62F, radius * .42F, c.time() * 2.2F, .5F, false, skin(new float[] {alpha * (1 - collapse)}, pale));
        for (int i = 0; i < 3; i++) WaterShapes.drops(c, crown.add(0, .2, 0), t - 1.5F - i * 2.5F, 9, .15F * (float) Math.sqrt(radius), seed + i * 13, 1.3F, Vec3.ZERO, 22, alpha);
        ripple(c, floor, radius * (1 + smooth(0, life, t)), .08F, alpha * .8F);
        bubbles(c, floor, radius, t, alpha * (1 - shoot), seed);
    }

    /** A Rain Call cloud: dark billows overhead, rain streaks falling through the field, rings where the drops land. */
    private static void rain(Canvas c, Vec3 center, float radius, float alpha, float phase, int seed) {
        if (alpha < .01F) return;
        double sky = center.y + 7;
        if (c.soft()) {
            int puffs = minimal() ? 6 : 12;
            for (int i = 0; i < puffs; i++) {
                float angle = i * TWO_PI / puffs + hash(seed, i) * .5F + phase * .003F;
                float r = radius * (.2F + .7F * hash(seed, i + 20));
                Vec3 p = new Vec3(center.x + cos(angle) * r, sky + hash(seed, i + 40) * .8, center.z + sin(angle) * r);
                float s = 1.6F + 1.2F * hash(seed, i + 60);
                c.cloud(p, s * 1.4F, s * .5F, s * 1.4F, seed + i, angle, alpha * .45F, Shades.smoke(c, CLOUD, 0));
            }
            int drops = minimal() ? 20 : detail() ? 70 : 40;
            float clock = (c.tick() % 4800 + c.tickPartial());
            for (int i = 0; i < drops; i++) {
                float angle = hash(seed, i + 100) * TWO_PI, r = radius * (float) Math.sqrt(hash(seed, i + 200));
                float fall = frac(clock * .09F + hash(seed, i + 300));
                double y = sky - fall * 7.5;
                Vec3 p = new Vec3(center.x + cos(angle) * r, y, center.z + sin(angle) * r);
                c.line(p, p.add(0, .55, 0), .025F, SHALLOW, alpha * .6F, 0);
            }
        }
        int rings = minimal() ? 4 : 10;
        float clock = (c.tick() % 4800 + c.tickPartial());
        for (int i = 0; i < rings; i++) {
            float k = frac(clock * .06F + hash(seed, i + 400));
            float angle = hash(seed, i + 500 + (int) (clock * .06F + hash(seed, i + 400))) * TWO_PI;
            float r = radius * (float) Math.sqrt(hash(seed, i + 600 + (int) (clock * .06F)));
            ripple(c, new Vec3(center.x + cos(angle) * r, center.y + .04, center.z + sin(angle) * r), .1F + .5F * k, .03F, alpha * (1 - k) * .7F);
        }
    }

    /** The awakening: water spirals up round the bender, a bubble closes over the ward, then the water is flung out. */
    private static void awaken(Canvas c, Vec3 feet, Vec3 ward, float reach, float t, float alpha, float phase, int seed) {
        // Up round the bender, then out as one wave at AWAKEN_FLING, which is when the server lands it.
        int flung = com.jayptucker.heroesevolved.hydro.HydroGeometry.AWAKEN_FLING;
        float rise = smooth(0, flung, t), fling = smooth(flung, flung + 6, t), out = Math.max(1.5F, reach) - 1.1F;
        for (int s = 0; s < 3; s++) {
            int n = 18;
            Vec3[] spine = new Vec3[n];
            float[] r = new float[n], a = new float[n];
            for (int i = 0; i < n; i++) {
                float u = i / (n - 1F) * rise, angle = s * TWO_PI / 3 + u * TWO_PI * 1.4F + phase * .8F;
                float rad = 1.1F + out * .6F * fling;
                spine[i] = feet.add(cos(angle) * rad, u * 3.2 * (1 - fling * .7F), sin(angle) * rad);
                r[i] = .13F * (1 - fling * .6F);
                a[i] = alpha * (1 - fling * .8F) * clearance(c, spine[i], 1.1F);
            }
            tube(c, spine, r, a, 0);
        }
        if (c.soft() && ward.distanceToSqr(feet) > 1) c.shell(ward.add(0, .9, 0), 1.2F, 1.2F, 1.2F, PI, TEAL, alpha * .3F, .25F, wobble(phase), phase * .1F);
        if (t > flung) splash(c, feet, 2.5F, t - flung, alpha, seed, 0, true);
        ripple(c, feet.add(0, .05, 0), 1 + out * fling, .12F, alpha * (1 - fling * .7F));
        if (reach > 3 && t > flung) ripple(c, feet.add(0, .08, 0), 1 + out * smooth(flung, flung + 8, t), .3F,
                alpha * .6F * (1 - smooth(flung + 4, flung + 12, t)));
    }

    // ------------------------------------------------------------------
    // Live: what lasts as long as a state does
    // ------------------------------------------------------------------

    /**
     * Maelstrom's additions to the shared tornado (drawn by {@code SpeedArt} in the waterspout's colours): the
     * whirlpool turning at its foot, its dark eye, a crown of spray where the spout leaves the water, foam bands spiralling up.
     */
    static void waterspout(Canvas c, Vec3 o, float built, float f, float ring, float height, float collapse) {
        if (f < .01F) return;
        Vec3 floor = o.add(0, .06, 0);
        float spin = built * .3F;
        int arms = minimal() ? 3 : 5;
        for (int s = 0; s < arms; s++) {
            int n = minimal() ? 14 : 32;
            Vec3[] spiral = new Vec3[n];
            float[] w = new float[n], a = new float[n];
            for (int i = 0; i < n; i++) {
                float u = i / (n - 1F), r = ring * (1.8F - u * 1.5F);
                float angle = s * TWO_PI / arms + spin + u * 4.5F;
                spiral[i] = floor.add(cos(angle) * r, 0, sin(angle) * r);
                w[i] = .2F + .12F * (1 - u);
                a[i] = f * .7F * smooth(0, .15F, u) * (1 - smooth(.85F, 1, u));
            }
            foam(c, spiral, w, a);
        }
        if (c.soft()) {
            c.disc(floor, UP, ring * .55F, DEEP, f * .55F, 0);
            c.disc(floor.add(0, .01, 0), UP, ring * 1.8F, SEA, f * .2F, 0);
        }
        int seed = (int) (o.x * 31 + o.z * 17);
        for (int i = 0; i < 4; i++)
            spray(c, floor.add(cos(i * HALF_PI + spin) * ring * .5, 0, sin(i * HALF_PI + spin) * ring * .5),
                    new Vec3(cos(i * HALF_PI + spin), 1.6, sin(i * HALF_PI + spin)).normalize(), .5F, .4F,
                    (built * 1.3F + i * 2.5F) % 10, 10, f, seed + i, 5, 0);
        if (c.glow() && !minimal()) for (int band = 0; band < 3; band++) {
            int n = 24;
            Vec3[] helix = new Vec3[n];
            float[] w = new float[n], a = new float[n];
            for (int i = 0; i < n; i++) {
                float u = i / (n - 1F), h = u * height * .9F;
                float wall = com.jayptucker.heroesevolved.speed.TornadoShape.radius(h, height, ring) * .97F;
                float angle = band * TWO_PI / 3 + u * 7 + built * (.5F - .3F * u);
                helix[i] = o.add(cos(angle) * wall, h, sin(angle) * wall);
                w[i] = .12F + wall * .02F;
                a[i] = f * .35F * sin(PI * u) * (u < collapse ? 0 : 1);
            }
            c.ribbon(helix, w, FOAM, a);
        }
    }

    // ------------------------------------------------------------------
    // Shapes
    // ------------------------------------------------------------------

    /** What it is made of here: as clear as the most of it, and {@code pale} where it is pulled thin. */
    private static WaterShapes.Look skin(float[] alpha, float pale) {
        float most = 0;
        for (float a : alpha) most = Math.max(most, a);
        WaterShapes.Look look = WaterShapes.Look.PLAIN.fade(Math.min(1, most * 1.25F));
        return pale > 0 ? look.tint(FOAM, pale * .6F) : look;
    }

    /** A rope of water along {@code spine} ({@link WaterShapes#rope}). */
    private static void tube(Canvas c, Vec3[] spine, float[] radius, float[] alpha, float pale) {
        int n = spine.length;
        WaterShapes.rope(c, spine, u -> radius[Math.round(u * (n - 1))], c.time(), 0, skin(alpha, pale));
    }

    /** One arm of water from {@code root} to {@code tip}, bowed by {@code bend}, tapering from {@code thick} to {@code fine}. */
    private static void arm(Canvas c, Vec3 root, Vec3 tip, float thick, float fine, Vec3 bend, float phase, float alpha, int seed, float pale) {
        Vec3 path = tip.subtract(root);
        double length = path.length();
        if (length < .05 || alpha < .01F) return;
        int n = minimal() ? 7 : 12;
        Vec3[] spine = new Vec3[n];
        float[] r = new float[n], a = new float[n];
        Vec3 across = side(path.normalize());
        for (int i = 0; i < n; i++) {
            float u = i / (n - 1F);
            double wave = sin(u * PI * 1.6F - phase * .5F) * .18 * u * length * .3;
            spine[i] = root.add(path.scale(u)).add(bend.scale(sin(PI * u) * length * .25)).add(across.scale(wave));
            r[i] = lerp(u, thick, fine) * (1 + .12F * sin(phase + u * 9));
            a[i] = alpha * clearance(c, spine[i], .8F);
        }
        tube(c, spine, r, a, pale);
    }

    /** A ring of water lying flat round {@code center}, {@code span} radians long, turning with {@code spin}. */
    private static void ringTube(Canvas c, Vec3 center, float radius, float thick, float spin, float span, float alpha, float pale) {
        int n = minimal() ? 10 : 18;
        Vec3[] spine = new Vec3[n];
        float[] r = new float[n], a = new float[n];
        for (int i = 0; i < n; i++) {
            float u = i / (n - 1F), angle = spin + span * u;
            spine[i] = center.add(cos(angle) * radius, .04 * sin(angle * 3 + spin), sin(angle) * radius);
            r[i] = thick * (span < TWO_PI - .1F ? sin(PI * u) : 1);
            a[i] = alpha * clearance(c, spine[i], .8F);
        }
        tube(c, spine, r, a, pale);
    }

    /** A ball of water. */
    private static void orb(Canvas c, Vec3 at, float radius, float phase, float alpha, float pale) {
        int rows = 8, m = minimal() ? 12 : 18;
        Vec3[][] g = new Vec3[rows + 1][m];
        for (int i = 0; i <= rows; i++) for (int j = 0; j < m; j++) {
            float v = i / (float) rows * PI, a = j / (float) m * TWO_PI, r = radius * (1 + .06F * sin(a * 3 + phase + v * 4) * sin(v));
            g[i][j] = at.add(cos(a) * sin(v) * r, cos(v) * r * .94, sin(a) * sin(v) * r);
        }
        WaterShapes.skin(c, g, true, false, -1, skin(new float[] {alpha}, pale), (i, j) -> i < 1 ? .5F : 0);
    }

    /** A sheet of water through a grid of points ({@code grid[i][j]}: across, then along its profile); {@code tint} 1 is its foaming edge. */
    private static void sheet(Canvas c, Vec3[][] grid, float[][] tint, float[][] alpha, float pale) {
        float most = 0;
        for (float[] row : alpha) for (float a : row) most = Math.max(most, a);
        WaterShapes.skin(c, grid, false, true, 1, skin(new float[] {most}, pale), (i, j) -> tint[i][j] > .8F ? (tint[i][j] - .8F) * 4.5F : 0);
    }

    /** A line of white foam along {@code line}. */
    private static void foam(Canvas c, Vec3[] line, float[] width, float[] alpha) {
        if (line.length < 2 || !c.soft()) return;
        float[] a = new float[line.length], w = new float[line.length];
        for (int i = 0; i < line.length; i++) { a[i] = alpha[i] * .85F * clearance(c, line[i], .9F); w[i] = width[i] * (.6F + .8F * hash(i, 3)); }
        c.ribbon(line, w, WaterShapes.dim(FOAM, WaterShapes.day(c)), a);
    }

    /**
     * Drops thrown from {@code at} round {@code up} (spreading by {@code spread}) at {@code speed} blocks a tick, falling
     * under gravity: each a short streak along its flight, gone by {@code life} ticks.
     */
    private static void spray(Canvas c, Vec3 at, Vec3 up, float spread, float speed, float t, float life, float alpha, int seed,
                              int count, float pale) {
        if (!c.soft() || alpha < .01F || t < 0 || t > life) return;
        int n = minimal() ? Math.max(1, count / 3) : detail() ? count * 2 : count;
        Vec3 right = side(up), fwd = up.cross(right);
        float[] col = mix(FOAM, SHALLOW, .25F + pale * .2F);
        for (int i = 0; i < n; i++) {
            float angle = hash(seed, i) * TWO_PI, tilt = hash(seed, i + 50) * spread;
            Vec3 v = right.scale(cos(angle) * tilt).add(fwd.scale(sin(angle) * tilt)).add(up.scale(1 - tilt * .4F))
                    .scale(speed * (.55F + .45F * hash(seed, i + 100)));
            float tt = t * (.8F + .4F * hash(seed, i + 150));
            if (tt > life) continue;
            Vec3 p = at.add(v.scale(tt)).add(0, -.045 * tt * tt, 0);
            Vec3 vel = v.add(0, -.09 * tt, 0);
            float k = alpha * (1 - tt / life) * clearance(c, p, .7F);
            c.line(p.subtract(vel.scale(.8)), p, .03F, col, k * .2F, k);
        }
    }

    // ------------------------------------------------------------------ Leviathan

    /**
     * The serpent of water ({@code hydro/Leviathan}): a glassy body rising out of the pool in an S, thick at the water
     * and tapering to a blunt head, a foam crest down its back, two pale glints for eyes. {@code emerge} 0 to 1 is how
     * much of it stands out of the pool; {@code head} is where its head is.
     */
    private static void serpent(Canvas c, Vec3 pool, Vec3 head, Vec3 facing, float emerge, float phase, float alpha, int seed) {
        if (emerge <= .01F || alpha < .01F) return;
        Vec3 side = new Vec3(-facing.z, 0, facing.x);
        Vec3 root = pool.add(0, -.6, 0);
        Vec3 c1 = pool.add(side.scale(.9 * sin(phase))).add(facing.scale(-.6)).add(0, 1.6 * emerge, 0);
        Vec3 c2 = head.subtract(facing.scale(1.3)).add(side.scale(-.5 * sin(phase + 1))).add(0, .5, 0);
        int n = 14;
        Vec3[] spine = new Vec3[n + 1];
        float[] r = new float[n + 1], a = new float[n + 1];
        int shown = Math.max(2, Math.round(n * emerge));
        for (int i = 0; i <= n; i++) {
            float u = i / (float) n, v = 1 - u;
            spine[i] = root.scale(v * v * v).add(c1.scale(3 * v * v * u)).add(c2.scale(3 * v * u * u)).add(head.scale(u * u * u));
            r[i] = lerp(u, .85F, .42F) * (1 + .06F * sin(phase * 2 + u * 9));
            a[i] = i <= shown ? alpha * .9F : 0;
        }
        // Only what has risen is drawn: slide the spine down so its top is the head when fully out.
        if (shown < n) {
            Vec3 lift = new Vec3(0, -(1 - emerge) * (head.y - pool.y + .6), 0);
            for (int i = 0; i <= n; i++) spine[i] = spine[i].add(lift);
        }
        tube(c, spine, r, a, 0);
        // The head: a blunt bulb a little ahead of the neck, and its eyes.
        Vec3 tip = spine[n];
        Vec3 snout = tip.add(facing.scale(.35)).add(0, -.05, 0);
        tube(c, new Vec3[] {tip.subtract(facing.scale(.15)), tip.add(facing.scale(.1)), snout}, new float[] {.42F, .4F, .2F},
                new float[] {alpha * .9F, alpha * .9F, alpha * .8F}, 0);
        Vec3[] crest = new Vec3[n - 2];
        float[] cw = new float[crest.length], ca = new float[crest.length];
        for (int i = 2; i < n; i++) {
            Vec3 d = spine[Math.min(n, i + 1)].subtract(spine[i - 1]);
            Vec3 back = d.cross(side);
            back = back.lengthSqr() < 1e-6 ? UP : back.normalize();
            if (back.y < 0) back = back.scale(-1);
            crest[i - 2] = spine[i].add(back.scale(r[i] * .95));
            cw[i - 2] = .09F;
            ca[i - 2] = a[i] * .9F;
        }
        foam(c, crest, cw, ca);
        if (c.glow() && emerge > .8F) for (int s = -1; s <= 1; s += 2) {
            Vec3 eye = tip.add(side.scale(s * .2)).add(facing.scale(.18)).add(0, .14, 0);
            c.glow(eye, .1F, SHALLOW, alpha);
            c.glow(eye, .04F, FOAM, alpha);
        }
        spray(c, pool.add(0, .1, 0), UP, 1, .12F, (phase * 6) % 10, 10, alpha * .5F, seed, 6, 0);
        ripple(c, pool.add(0, .04, 0), 1.1F + .15F * sin(phase * 3), .06F, alpha * .8F);
    }

    /** The serpent's head at rest over the pool, swaying, looking along {@code facing}. */
    private static Vec3 restingHead(Vec3 pool, Vec3 facing, float phase) {
        Vec3 side = new Vec3(-facing.z, 0, facing.x);
        return pool.add(facing.scale(.5)).add(side.scale(.35 * sin(phase * .7F))).add(0, com.jayptucker.heroesevolved.hydro.Leviathan.HEAD + .15 * sin(phase), 0);
    }

    /**
     * Leviathan's three phases from one shape: RISE (the pool opening and the serpent coming up out of it), STRIKE (rearing
     * back over the pool while a ring of water fills on the spot, the lunge onto it with a splash, then back to rest) and
     * DIVE (sinking into the pool, which closes). Origin the pool; target the struck spot (or a point it faces); the
     * seed is the strike's index. Timings are {@code Leviathan}'s.
     */
    static void leviathan(Canvas c, Active a, float t) {
        Vec3 pool = a.origin().add(0, .02, 0), target = a.target();
        Vec3 flat = target.subtract(pool).multiply(1, 0, 1);
        Vec3 facing = flat.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : flat.normalize();
        float clock = (c.tick() % 2400 + c.tickPartial()) * .12F, life = a.piece().ticks;
        int seed = a.seed() * 7 + 3;
        switch (a.piece()) {
            case HYDRO_LEVIATHAN_RISE -> {
                float k = smooth(2, life, t);
                splash(c, pool, 1.6F, t, 1, seed, 0, true);
                serpent(c, pool, restingHead(pool, facing, clock), facing, k, clock, 1, seed);
            }
            case HYDRO_LEVIATHAN_STRIKE -> {
                int windup = com.jayptucker.heroesevolved.hydro.Leviathan.WINDUP, lunge = com.jayptucker.heroesevolved.hydro.Leviathan.LUNGE;
                float bite = Math.max(.5F, a.scale());
                Vec3 rest = restingHead(pool, facing, clock);
                Vec3 reared = pool.subtract(facing.scale(.9)).add(0, com.jayptucker.heroesevolved.hydro.Leviathan.HEAD + 1.1, 0);
                Vec3 struck = target.add(0, .5, 0);
                Vec3 head;
                if (t < windup) head = rest.lerp(reared, smooth(0, windup * .7F, t));
                else if (t < windup + lunge) head = reared.lerp(struck, smooth(windup, windup + lunge, t));
                else head = struck.lerp(rest, smooth(windup + lunge + 1, life, t));
                serpent(c, pool, head, facing, 1, clock, 1, seed);
                // The warning: a ring of water filling on the spot until the lunge lands.
                if (t < windup + lunge + 1) {
                    float k = clamp(t / (windup + lunge), 0, 1);
                    ripple(c, target.add(0, .05, 0), bite, .05F + .05F * k, .5F + .5F * k);
                    if (c.soft()) c.disc(target.add(0, .04, 0), UP, bite * k, SEA, .18F * k, .1F * k);
                    if (c.glow()) c.ring(target.add(0, .06, 0), UP, bite, .03F, 0, TWO_PI, SHALLOW, .4F + .5F * k);
                }
                if (t >= windup + lunge) splash(c, target, bite, t - windup - lunge, 1, seed + 11, 0, true);
            }
            case HYDRO_LEVIATHAN_DIVE -> {
                float k = 1 - smooth(0, life - 3, t);
                Vec3 head = restingHead(pool, facing, clock).lerp(pool.add(facing.scale(.6)).add(0, -.4, 0), smooth(0, life - 2, t));
                serpent(c, pool, head, facing, Math.max(.05F, k), clock, 1, seed);
                splash(c, pool, 1.4F, t - (life - 6), 1, seed + 5, 0, true);
            }
            default -> { }
        }
    }

    /** A ring on the ground or water: one broken line of foam. */
    private static void ripple(Canvas c, Vec3 at, float radius, float width, float alpha) {
        if (alpha < .01F || radius < .03F || !c.soft()) return;
        c.ring(at, UP, radius, width * 1.2F, 0, TWO_PI, WaterShapes.dim(FOAM, WaterShapes.day(c)), alpha * .6F);
    }

    /** Where it lands ({@link WaterShapes#splash}); {@code hard} for a full crown, otherwise a small one. */
    private static void splash(Canvas c, Vec3 at, float radius, float t, float alpha, int seed, float pale, boolean hard) {
        if (t < 0 || alpha < .01F) return;
        WaterShapes.splash(c, at, t * 1.6F, radius * (hard ? 1 : .7F), seed, skin(new float[] {alpha}, pale));
    }

    /** Bubbles breaking a surface: small rings that pop and spread. */
    private static void bubbles(Canvas c, Vec3 at, float radius, float t, float alpha, int seed) {
        if (alpha < .01F || minimal()) return;
        for (int i = 0; i < 6; i++) {
            float k = frac(t * .14F + hash(seed, i + 30));
            float angle = hash(seed, i + 40 + (int) (t * .14F + hash(seed, i + 30))) * TWO_PI;
            float r = radius * (float) Math.sqrt(hash(seed, i + 50));
            ripple(c, at.add(cos(angle) * r, .02, sin(angle) * r), .05F + .25F * k, .025F, alpha * (1 - k));
        }
    }

    private static Canvas.Pattern wobble(float phase) {
        return (theta, phi) -> .7F + .3F * sin(theta * 5 + phase * .8F + phi * 4) * sin(phi * 3 - phase * .5F);
    }

    private static Vec3[] circle(Vec3 center, float radius, int n, float spin) {
        Vec3[] points = new Vec3[n + 1];
        for (int i = 0; i <= n; i++) {
            float angle = spin + i * TWO_PI / n;
            points[i] = center.add(cos(angle) * radius, 0, sin(angle) * radius);
        }
        return points;
    }

    /** Fades a point out as it nears the camera, inside {@code near} blocks, so water passing the eye never fills the view. */
    private static float clearance(Canvas c, Vec3 point, float near) {
        return smooth(near * .55F, near * 1.6F, (float) point.distanceTo(c.camera()));
    }

    /** {@code v} with its component along {@code along} removed, normalized (or zero if they are parallel). */
    private static Vec3 perpendicular(Vec3 along, Vec3 v) {
        if (along.lengthSqr() < 1e-6) return v;
        Vec3 axis = along.normalize();
        Vec3 off = v.subtract(axis.scale(v.dot(axis)));
        return off.lengthSqr() < 1e-6 ? side(axis) : off.normalize();
    }

    private static Vec3 flat(Vec3 v) {
        Vec3 level = new Vec3(v.x, 0, v.z);
        return level.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : level.normalize();
    }

    private static Vec3 side(Vec3 axis) { return (Math.abs(axis.y) > .93 ? new Vec3(0, 0, 1) : UP).cross(axis).normalize(); }

    /**
     * A hand as the viewer sees it: {@code main} for the main arm. In the bender's own first-person view it is the
     * camera-space hand, on its own side of the crosshair.
     */
    static Vec3 hand(Canvas c, Player owner, boolean main) {
        Minecraft mc = Minecraft.getInstance();
        if (owner != mc.player || mc.options.getCameraType() != CameraType.FIRST_PERSON) return HydroGeometry.hand(owner, c.partial, main);
        Vec3 look = owner.getViewVector(c.partial);
        Vec3 right = Vec3.directionFromRotation(0, owner.getViewYRot(c.partial) + 90);
        Vec3 cameraUp = right.cross(look).normalize();
        boolean rightSide = (owner.getMainArm() == HumanoidArm.RIGHT) == main;
        return OwnHand.at(c, owner, main, c.camera().add(look.scale(.77)).add(right.scale(rightSide ? .39 : -.39)).subtract(cameraUp.scale(.43)));
    }

    private static boolean minimal() { return Minecraft.getInstance().options.particles().get() == ParticleStatus.MINIMAL; }
    private static boolean detail() { return Minecraft.getInstance().options.particles().get() == ParticleStatus.ALL; }

    // ------------------------------------------------------------------
    // Ultimates (hydro/HydroUltimates)
    // ------------------------------------------------------------------

    /** A hoop of water round {@code centre} in the plane across {@code axis}, spinning: one band of a tumbling drum. */
    private static void hoop(Canvas c, Vec3 centre, Vec3 axis, float radius, float thick, float spin, float alpha, float pale) {
        Vec3 n = axis.normalize(), u = (Math.abs(n.y) > .9 ? new Vec3(1, 0, 0) : UP).cross(n).normalize(), v = n.cross(u).normalize();
        int count = minimal() ? 10 : 18;
        Vec3[] spine = new Vec3[count];
        float[] r = new float[count], a = new float[count];
        for (int i = 0; i < count; i++) {
            float ang = spin + i * TWO_PI / (count - 1);
            spine[i] = centre.add(u.scale(cos(ang) * radius)).add(v.scale(sin(ang) * radius));
            r[i] = thick * (.8F + .2F * sin(ang * 3 + spin));
            a[i] = alpha * clearance(c, spine[i], .8F);
        }
        tube(c, spine, r, a, pale);
    }

    /**
     * Riptide Barrel ({@code HydroUltimates.RiptideBarrel}): the wave rising behind the waterbender and carrying them
     * in, its lip curling over the foe, the barrel closing into a drum of water that tumbles it, the geyser under it,
     * the two whips that wrap it and pull it down, and the whirlpool that swallows the landing.
     */
    static void barrel(Canvas c, Active a, float t) {
        if (UltArt.cut(c, a)) return;
        Entity rider = a.bound(c), foe = UltArt.foe(c, a);
        Vec3 base = a.target(), facing = a.facing(), right = UltArt.side(facing);
        float phase = c.time() * .3F;
        int seed = a.seed() * 7 + 1;
        float fh = foe != null ? foe.getBbHeight() : 1.8F;
        Vec3 foeAt = foe != null ? foe.getPosition(c.partial) : base.add(0, com.jayptucker.heroesevolved.hydro.HydroUltimates.RiptideBarrel.height(t), 0);
        Vec3 chest = foeAt.add(0, fh * .55, 0);
        int rise = com.jayptucker.heroesevolved.hydro.HydroUltimates.RiptideBarrel.RISE,
                close = com.jayptucker.heroesevolved.hydro.HydroUltimates.RiptideBarrel.CLOSE,
                tumble = com.jayptucker.heroesevolved.hydro.HydroUltimates.RiptideBarrel.TUMBLE,
                geyserAt = com.jayptucker.heroesevolved.hydro.HydroUltimates.RiptideBarrel.GEYSER,
                whips = com.jayptucker.heroesevolved.hydro.HydroUltimates.RiptideBarrel.WHIPS,
                wrap = com.jayptucker.heroesevolved.hydro.HydroUltimates.RiptideBarrel.WRAP,
                slam = com.jayptucker.heroesevolved.hydro.HydroUltimates.RiptideBarrel.SLAM;
        // The wave: a wall of curling water behind the rider, its lip reaching further forward until it closes over the foe.
        float wave = UltArt.window(t, 0, close + 6, 4, 6);
        if (wave > 0) {
            Vec3 behind = rider != null ? rider.getPosition(c.partial).subtract(facing.scale(.6)) : a.origin();
            Vec3 foot = new Vec3(behind.x, a.origin().y, behind.z);
            float height = (float) com.jayptucker.heroesevolved.hydro.HydroUltimates.RiptideBarrel.CREST * smooth(0, rise, t);
            float reach = (float) (.6 + 2.4 * smooth(rise, close, t));
            int strands = minimal() ? 4 : 8;
            for (int s = 0; s < strands; s++) {
                float lat = (s / (strands - 1F) - .5F) * 6;
                int n = 12;
                Vec3[] spine = new Vec3[n];
                float[] r = new float[n], al = new float[n];
                for (int i = 0; i < n; i++) {
                    float u = i / (n - 1F), up = sin(u * PI * .62F), fwd = (1 - cos(u * PI)) * .5F;
                    spine[i] = foot.add(right.scale(lat * (1 - .15 * u))).add(0, height * up + .1, 0).add(facing.scale(reach * fwd * (1 + .15F * sin(phase + s))));
                    r[i] = (.7F - .4F * u) * (.7F + .3F * smooth(0, rise, t));
                    al[i] = wave * (.85F - .25F * u);
                }
                tube(c, spine, r, al, .1F + .2F * (s % 2));
                if (t > 4) splash(c, spine[n - 1], .5F, (t + s * 3) % 10, wave * .6F, seed + s, .6F, false);
            }
        }
        // The drum: hoops of water spinning round the foe, a shell of it over them.
        float drum = UltArt.window(t, close, geyserAt + 2, 3, 3);
        if (drum > 0) {
            float spin = t * .5F;
            for (int i = 0; i < 4; i++) hoop(c, chest.add(right.scale((i - 1.5) * .45)), right, 1.4F, .22F, spin + i * .7F, drum, .15F + .1F * i);
            orb(c, chest, 1.5F, phase, drum * .45F, .1F);
            bubbles(c, chest, 1.2F, t - close, drum, seed);
        }
        // The geyser under it.
        if (t >= geyserAt && t < geyserAt + 24)
            geyser(c, base, 1.1F, (float) com.jayptucker.heroesevolved.hydro.HydroUltimates.RiptideBarrel.THROW + 1, t - geyserAt, 24, 1, phase, seed + 30, .25F);
        // The whips: cracked up from both hands, wrapping the foe, then hauled down.
        if (t >= whips && t < slam + 8 && rider instanceof Player p) {
            float gone = 1 - smooth(slam + 4, slam + 8, t);
            for (int side = 0; side < 2; side++) {
                Vec3 hand = hand(c, p, side == 0);
                whip(c, hand, chest, t - whips, 5, .14F, gone, phase, seed + 40 + side, right.scale(side == 0 ? 1 : -1).add(0, .6, 0), .3F);
            }
            if (t >= wrap) for (int i = 0; i < 3; i++) hoop(c, chest.add(0, (i - 1) * .4, 0), UP, .55F, .08F, t * .8F + i, gone, .35F);
        }
        // The landing: a hard splash and a whirlpool that drags them under.
        if (t >= slam + 4) {
            float age = t - slam - 4, f = fade(age, a.piece().ticks - slam - 4, 0, 12);
            splash(c, base, 3, age, f, seed + 50, .5F, true);
            whirlpool(c, base, 3.6F, age + 20, f, phase, seed + 51, .2F);
            ripple(c, base.add(0, .05, 0), 1 + 7 * smooth(0, 14, age), .12F, f * (1 - smooth(6, 16, age)));
        }
    }

    /**
     * Tidal Citadel, one second (re-sent each second; the second in the seed, -1 its fall): the dome of moving water
     * (the scale its radius), rising out of the ground on the first second, and falling outward as a ring of surf.
     */
    static void citadel(Canvas c, Active a, float t) {
        int second = a.seed();
        float phase = c.time() * .3F, r = a.scale();
        Vec3 centre = a.origin();
        if (second < 0) {
            float k = smooth(0, 12, t), f = 1 - smooth(6, a.piece().ticks, t);
            int n = minimal() ? 6 : 14;
            for (int i = 0; i < n; i++) {
                float ang = i * TWO_PI / n;
                splash(c, centre.add(cos(ang) * r * (1 + k * .6), 0, sin(ang) * r * (1 + k * .6)), 1.2F, t, f, i * 7 + 3, .4F, true);
            }
            ripple(c, centre.add(0, .05, 0), r * (1 + k), .14F, f);
            return;
        }
        boolean last = second >= com.jayptucker.heroesevolved.hydro.HydroUltimates.TidalCitadel.TICKS / 20 - 1;
        float f = Math.clamp(t / 2 + (second > 0 ? .5F : 0), 0, 1) * (last ? 1 - smooth(10, 22, t) : Math.clamp((a.piece().ticks - t) / 2 + .3F, 0, 1));
        float grow = second == 0 ? smooth(0, 14, t) : 1;
        dome(c, centre, r * grow, f, phase, 61);
        if (second == 0 && t < 14) for (int i = 0; i < 8; i++) {
            float ang = i * TWO_PI / 8;
            spray(c, centre.add(cos(ang) * r, 0, sin(ang) * r), UP, .5F, .3F, t, 14, 1 - t / 14, i * 5, 6, .3F);
        }
    }

    /** A shot swallowed by the citadel: a small splash where it went in. */
    static void swallow(Canvas c, Active a, float t) {
        splash(c, a.origin(), .5F, t, fade(t, a.piece().ticks, 0, 6), a.seed(), .5F, false);
    }

    /**
     * Monsoon, one second (re-sent each second; the second in the seed): the rain cloud and its rain over the scale's
     * radius, gathering on the first second.
     */
    static void monsoon(Canvas c, Active a, float t) {
        int second = a.seed();
        boolean last = second >= com.jayptucker.heroesevolved.hydro.HydroUltimates.Monsoon.TICKS / 20 - 1;
        float f = Math.clamp(t / 2 + (second > 0 ? .5F : 0), 0, 1) * (last ? 1 - smooth(10, 22, t) : Math.clamp((a.piece().ticks - t) / 2 + .3F, 0, 1));
        float grow = second == 0 ? smooth(0, 18, t) : 1;
        rain(c, a.origin(), a.scale() * (.4F + .6F * grow), f * grow, c.time() * .3F, 71);
        if (c.soft()) c.disc(a.origin().add(0, .04, 0), UP, a.scale(), SEA, f * .08F, f * .02F);
    }

    /** A spring bursting up under a friend in the Monsoon (bound; scale their height). */
    static void ultSpring(Canvas c, Active a, float t) {
        Entity body = a.bound(c);
        Vec3 feet = body != null ? body.getPosition(c.partial) : a.origin();
        float life = a.piece().ticks, f = fade(t, life, 1, 10);
        geyser(c, feet, .55F, Math.max(.6F, a.scale()) * 1.4F, t, (int) life, f, c.time() * .3F, a.seed(), .6F);
        spring(c, feet, 1, f, c.time() * .3F, a.seed());
    }

    // ------------------------------------------------------------------
    // Power combos (combo/LiveWater)
    // ------------------------------------------------------------------

    /**
     * Live Water, the waterbender's half: ropes of water rise out of the ground round the foe and a whip of it leaves the
     * bender's hand; the ropes wind into hoops that close round the foe into a sphere of water, wobbling, bubbles rising
     * in it; at the strike it bursts, a crown of water thrown up and out, spray, rings over the ground and mist. Origin the
     * foe's feet, target the electrokinetic's feet, scale the foe's height, seed the foe's id.
     */
    static void waterSphere(Canvas c, Active a, float t) {
        if (c.solid()) return;
        Player owner = a.bound(c) instanceof Player p ? p : null;
        Entity foeBody = c.level.getEntity(a.seed());
        Vec3 feet = foeBody != null ? PowerCombos.feet(foeBody, c.partial) : a.origin();
        float h = Math.max(.6F, a.scale()), width = foeBody != null ? PowerCombos.width(foeBody) : .6F;
        float life = a.piece().ticks, f = fade(t, life, 1, 8);
        float phase = (c.tick() % 2400 + c.tickPartial()) * .35F;
        int drawn = com.jayptucker.heroesevolved.combo.LiveWater.DRAWN, closed = com.jayptucker.heroesevolved.combo.LiveWater.CLOSED,
                land = com.jayptucker.heroesevolved.combo.LiveWater.LAND;
        Vec3 center = com.jayptucker.heroesevolved.combo.LiveWater.center(feet, h);
        float r = com.jayptucker.heroesevolved.combo.LiveWater.radius(h, width);
        int seed = a.seed() * 5 + 1;
        // The whip from the hand, drawing the water in.
        if (owner != null && t < closed + 6) {
            Vec3 from = hand(c, owner, true);
            Vec3 bend = side(center.subtract(from).lengthSqr() < 1e-4 ? UP : center.subtract(from).normalize()).scale(.6).add(0, .7, 0);
            whip(c, from, center, t, 7, .1F, f, phase, seed, bend, 0);
        }
        // Ropes of water rising out of the ground, spiralling in toward the foe.
        int ropes = minimal() ? 3 : 5;
        float rise = smooth(0, drawn, t), wind = smooth(drawn - 2, closed, t);
        if (t < closed + 2) for (int i = 0; i < ropes; i++) {
            float ang = i * TWO_PI / ropes + hash(seed, i) * .5F;
            float out = r * 1.9F - r * .9F * wind;
            Vec3 ground = feet.add(cos(ang) * out, .02, sin(ang) * out);
            splash(c, ground, .45F, t - i, f * (1 - wind), seed + i, 0, false);
            int n = minimal() ? 8 : 12;
            Vec3[] spine = new Vec3[n];
            float[] rad = new float[n], al = new float[n];
            float grown = Math.clamp(rise * 1.15F - i * .03F, 0, 1);
            if (grown < .03F) continue;
            for (int k = 0; k < n; k++) {
                float u = grown * k / (n - 1F);
                // Up and round: each rope coils toward the sphere's skin as it rises, and lies along it once wound.
                float turn = ang + u * (1.6F + 2.4F * wind) + phase * .05F;
                float y = (float) (center.y - feet.y) * (u * 1.6F - .2F);
                float rr = lerp(u, out, r * 1.02F);
                spine[k] = feet.add(cos(turn) * rr, Math.max(.02F, Math.min(y, (float) (center.y - feet.y) + r * .9F)), sin(turn) * rr);
                rad[k] = (.11F + .04F * width) * (1 - .45F * u) * (1 - wind * .4F);
                al[k] = f * (1 - smooth(closed - 2, closed + 2, t));
            }
            tube(c, spine, rad, al, 0);
        }
        // The hoops closing round the foe into a sphere.
        float form = smooth(drawn, closed, t), hold = 1 - smooth(land, land + 1, t);
        if (form > 0 && hold > 0) {
            float rr = r * (1.35F - .35F * form);
            int hoops = minimal() ? 2 : 3;
            for (int i = 0; i < hoops; i++) {
                float tilt = i * PI / hoops + phase * .02F;
                Vec3 axis = new Vec3(cos(tilt), .35 + .3 * i, sin(tilt));
                hoop(c, center, axis, rr, .06F + .05F * (1 - form), phase * (i % 2 == 0 ? .08F : -.08F), f * hold * (.5F + .5F * (1 - form * .5F)), 0);
            }
            orb(c, center, rr, phase, f * hold * form * .9F, 0);
            // Bubbles rising inside.
            if (c.glow() && !minimal()) for (int i = 0; i < 8; i++) {
                float u = frac(c.time() * .03F + hash(seed, i + 60));
                float ang = hash(seed, i + 70) * TWO_PI, d = rr * .6F * hash(seed, i + 80);
                Vec3 b = center.add(cos(ang) * d, (u - .5F) * rr * 1.5F, sin(ang) * d);
                c.glow(b, .05F + .03F * hash(seed, i + 90), FOAM, f * hold * form * .6F * sin(PI * u));
            }
        }
        // The burst.
        if (t >= land) {
            float k = t - land;
            splash(c, feet, r * 2F, k, f, seed, 0, true);
            spray(c, center, UP, 1.5F, .32F, k, 14, f, seed + 7, 14, 0);
            ripple(c, feet.add(0, .04, 0), .5F + 3.8F * smooth(0, 10, k), .07F, f * (1 - smooth(6, 14, k)));
            if (c.glow() && k < 4) c.glow(center, r * 1.5F, SHALLOW, f * (1 - k / 4) * .6F);
        }
    }
}

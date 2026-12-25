package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.client.BodyTrace;
import com.jayptucker.heroesevolved.client.ClientReserves;
import com.jayptucker.heroesevolved.client.ClientSeams;
import com.jayptucker.heroesevolved.client.SelfFigure;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.worldwalking.OldPower;
import com.jayptucker.heroesevolved.worldwalking.WorldwalkingGeometry;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.across;
import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.clock;
import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.easeOut;
import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.flat;
import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.norm;
import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.unit;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.WorldwalkingArt.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.WorldwalkingShapes.*;
import static com.jayptucker.heroesevolved.worldwalking.WorldwalkingGeometry.*;
import static net.minecraft.util.Mth.*;

/** Worldwalking's great moves: the broken blade on its hilt, the cage, the Old Self and the three Supers, on {@link WorldwalkingShapes}. */
final class WorldwalkingGreatArt {
    private WorldwalkingGreatArt() {}

    static void draw(Canvas c, Active a, float t) {
        switch (a.piece()) {
            case WW_SWORD_OUT -> drawnOut(c, a, t);
            case WW_SWORD_BACK -> putBack(c, a, t);
            case WW_HEAVY -> heavy(c, a, t);
            case WW_REND -> rent(c, a, t);
            case WW_WORLDCUT -> worldcut(c, a, t);
            case WW_TURN -> turned(c, a, t);
            case WW_PLANT -> planted(c, a, t);
            case WW_CAGE -> caged(c, a, t);
            case WW_SELF -> called(c, a, t);
            case WW_SELF_HIT -> {
                int power = (a.seed() & 31) - 1;
                Vec3 mouth = a.origin(), foe = a.bound(c) instanceof LivingEntity l && l.isAlive() ? l.getPosition(c.partial).add(0, l.getBbHeight() * .5, 0) : a.at(c);
                OldSelfView.thrown(c, OldPower.of(power), OldSelfView.colour(power), mouth, mouth, foe, false, t, a.seed());
                if (t >= SELF_HITS && a.scale() > .9F) shatter(c, foe.add(norm(mouth.subtract(foe)).scale(.45)), norm(mouth.subtract(foe)), .45F, t - SELF_HITS, a.seed(), STRUCK);
            }
            case WW_ULT_DOORS -> thousand(c, a, t);
            case WW_ULT_OTHER -> { if (a.seed() == 1) given(c, a, t); else circled(c, a, t); }
            case WW_ULT_CROSSROADS -> crossroads(c, a, t);
            default -> {}
        }
    }

    // ---- The cage

    /** One shard's part of it: out along an arc, down and up its seams with the plan of each before it, and out of sight in the last. */
    private static void caged(Canvas c, Active a, float t) {
        if (a.seed() < 0) return;
        for (Active other : SetPieceClient.running(a.piece())) if (other.seed() < 0 && other.entity() == a.entity() && other.start() >= a.start()) return;
        int i = a.seed() & 15, n = Math.max(1, a.seed() >> 4), each = cageEach(n), m = n * each;
        Vec3 centre = a.target(), from = a.origin();
        double r = a.scale();
        float now = clock(c);
        for (int k = 0; k < each; k++) {
            int j = i * each + k;
            float begins = (float) cageCut(i, n, k);
            Vec3 at = cageAt(centre, r, j, m), along = cageAlong(j, m, each), base = at.subtract(along.scale(CAGE_LENGTH / 2)), end = at.add(along.scale(CAGE_LENGTH / 2));
            plan(c, at, along, CAGE_LENGTH, smooth(1 + j * .3F, 5 + j * .3F, t) * (1 - smooth(begins + 1, begins + 3.5F, t)), now);
            // There from the heart, or from the end of its last cut.
            float left = k == 0 ? 1 : begins - (float) CAGE_BETWEEN;
            Vec3 was = k == 0 ? from : cageAt(centre, r, j - 1, m).add(cageAlong(j - 1, m, each).scale(CAGE_LENGTH / 2));
            if (t > left && t < begins) { float go = (t - left) / (begins - left); double lift = k == 0 ? 2.4 : .35; fly(c, x -> arc(was, base, lift, x), k == 0 ? go * go * (3 - 2 * go) : go, 1.25F); }
            else if (t >= begins && t < begins + 3) fly(c, x -> base.lerp(end, x), (t - begins) / 3, 1.4F);
            float cut = t - begins - 1.5F;
            if (c.glow() && cut > 0 && cut < 7) { c.glow(at, 1.3F, WHITE, .4F * (1 - cut / 4)); c.glow(at, 2, VIOLET, .4F * (1 - cut / 7)); }
        }
        if (i != 0) return;
        // The ground it stands on, and all of it shutting at once.
        float open = smooth(5, 12, t) * (1 - smooth(CAGE_SLAMS, CAGE_SLAMS + 4, t)), slam = t - CAGE_SLAMS;
        Vec3 floor = centre.add(0, .05, 0);
        if (c.soft()) { c.disc(floor, UP, (float) r, OLD_HAZE, .3F * open, .12F * open); c.ring(floor.add(0, .01, 0), UP, (float) r, .36F, 0, TWO_PI, VIOLET_D, .55F * open); }
        if (c.glow()) { c.ring(floor.add(0, .02, 0), UP, (float) r, .24F, 0, TWO_PI, VIOLET, .7F * open); c.ring(floor.add(0, .03, 0), UP, (float) r, .06F, 0, TWO_PI, WHITE, .6F * open); }
        // Before it shuts the light in it draws together.
        float told = smooth(CAGE_CUTS, CAGE_SLAMS, t) * (1 - smooth(CAGE_SLAMS, CAGE_SLAMS + 1, t));
        if (c.glow() && told > 0) c.ring(floor.add(0, .04, 0), UP, (float) r * (1 - .92F * told), .18F, 0, TWO_PI, PALE, .85F * told);
        if (slam < 0) return;
        for (int j = 0; j < m; j++) {
            // Each edge's own light runs in to the middle.
            Vec3 at = cageAt(centre, r, j, m), in = at.lerp(centre.add(0, CAGE_MID, 0), .92);
            float x = easeOut(slam / 3), fa = 1 - smooth(2, 7, slam);
            if (fa > .01F) sliver(c, at.lerp(in, x * .25), at.lerp(in, x), .5, new Vec3(0, 1, 0), .75F * fa, PALE);
            if (j % 2 == 0) shatter(c, at.lerp(centre, .16).add(0, (j % 4 == 0 ? .5 : -.4), 0), norm(centre.subtract(at)), .62F, slam, j * 17 + 5, BREAKING);
        }
        if (!c.glow()) return;
        Vec3 mid = centre.add(0, 1.2, 0);
        c.glow(mid, 3.6F, WHITE, .5F * (1 - slam / 5)); c.glow(mid, 5, VIOLET, .5F * (1 - slam / 11));
        c.ring(floor.add(0, .05, 0), UP, .8F + easeOut(slam / 14) * (float) (r + 2.4), .55F, 0, TWO_PI, PALE, .75F * (1 - smooth(3, 15, slam)));
        c.ring(floor.add(0, .06, 0), UP, .8F + easeOut(slam / 14) * (float) (r + 2.4), .13F, 0, TWO_PI, WHITE, .8F * (1 - smooth(3, 13, slam)));
    }

    // ---- The one who never crossed

    /** The call: the heart answers, and every seam's edge takes the lost power's colour as long as they are there. */
    private static void called(Canvas c, Active a, float t) {
        if (a.seed() < 0) return;
        for (Active other : SetPieceClient.running(a.piece())) if (other != a && other.entity() == a.entity() && other.start() >= a.start()) return;
        float[] col = OldSelfView.colour((a.seed() & 31) - 1);
        Vec3 chest = chest(c, a);
        float k = smooth(0, 5, t) * (1 - smooth(12, 26, t));
        if (c.glow()) {
            c.glow(chest, 1.1F, col, .6F * k); c.glow(chest, .45F, WHITE, .7F * k);
            for (int i = 0; i < 2; i++) { float s = t - 3 - i * 6; if (s > 0 && s < 14) c.ring(chest, toEye(c, chest), .3F + easeOut(s / 14) * 3.6F, .26F, 0, TWO_PI, i == 0 ? VIOLET : col, .65F * (1 - s / 14)); }
        }
        float there = smooth(4, 14, t) * (1 - smooth(OLD_SELF_TICKS - 14, OLD_SELF_TICKS, t));
        if (there <= .01F) return;
        for (ClientSeams.Seam s : ClientSeams.all()) {
            if (s.land != a.entity() || s.flat() || s.door() || s.shut()) continue;
            float open = s.open(c.partial);
            Vec3 at = s.at(c.partial);
            Eye e = eye(c.camera(), at, s.along, null, s.length * 1.06F, s.width * 1.12F, open, s.seed);
            Vec3 front = toEye(c, at).scale(.03);
            for (Vec3[] side : new Vec3[][]{e.up(), e.down()}) {
                Vec3[] edge = new Vec3[side.length];
                float[] al = new float[side.length], w = new float[side.length];
                for (int j = 0; j < edge.length; j++) { edge[j] = side[j].add(front); al[j] = there * open * (.55F + .3F * sin(t * .35F + j * .8F)); w[j] = .05F; }
                if (c.soft()) c.ribbon(edge, w, mix(col, VIOLET_D, .4F), al);
                else if (c.glow()) c.ribbon(edge, scaled(w, 2.2F), col, scaled(al, .8F));
            }
            // Their light on the ground on this side of it.
            Vec3 ground = at.add(0, -Math.abs(s.along.y) * s.length * .5 - .05, 0);
            if (c.glow()) c.disc(ground, UP, 1.5F, col, .3F * there * open, 0);
        }
    }

    // ---- Thousand Doors

    private static final ArmPose[] CUTS = {ArmPose.WW_CUT_UP, ArmPose.WW_CUT_DOWN, ArmPose.WW_CUT_ACROSS};

    private static void thousand(Canvas c, Active a, float t) {
        Vec3 foot = a.origin(), toward = way(a);
        double wide = a.scale(), r = doorsRing(wide);
        float now = clock(c), open = smooth(2, 10, t) * (1 - smooth(DOORS_END, DOORS_END + 5, t));
        Entity foe = a.seed() > 0 ? c.level.getEntity(a.seed() - 1) : null;
        Vec3 mid = foe == null ? foot.add(0, 1, 0) : foe.getPosition(c.partial).add(0, foe.getBbHeight() * .5, 0);
        for (int i = 0; i < DOORS_SEAMS; i++) {
            Vec3 at = doorsAt(foot, toward, r, i);
            float opens = doorsOpen(i) + 2;
            plan(c, at, doorsAlong(toward, i), 2.8, smooth(opens - 5, opens - 1, t) * (1 - smooth(opens, opens + 3, t)), now);
            float hit = t - opens;
            if (c.glow() && hit > 0 && hit < 8) { c.glow(at, 1.2F, WHITE, .5F * (1 - hit / 5)); c.glow(at, 1.9F, VIOLET, .45F * (1 - hit / 8)); }
        }
        if (c.solid()) selves(c, a, t, foot, toward, r, wide, mid);
        Vec3 floor = foot.add(0, .05, 0);
        if (c.soft()) { c.disc(floor, UP, (float) r, VIOLET_D, .1F * open, .32F * open); c.ring(floor.add(0, .01, 0), UP, (float) r, .3F, 0, TWO_PI, VIOLET_D, .55F * open); }
        if (c.glow()) { c.ring(floor.add(0, .02, 0), UP, (float) r, .22F, 0, TWO_PI, VIOLET, .7F * open); c.ring(floor.add(0, .03, 0), UP, (float) r, .06F, 0, TWO_PI, WHITE, .6F * open); }
        for (int k = 0; k < DOORS_COUNT; k++) {
            float s = t - doorsStep(k);
            if (s < 0 || s > SELF_TAKES + 6) continue;
            // The way they came, cracked light behind them, and the two seams they pass through.
            float to = Math.min(s, SELF_TAKES), from = Math.max(0, s - 4.5F);
            if (to > from + .05F) {
                Vec3[] p = new Vec3[10];
                float[] w = new float[10], al = new float[10];
                for (int j = 0; j < 10; j++) { float x = j / 9F; p[j] = doorsSelf(foot, toward, r, wide, k, lerp(x, from, to)).add(0, 1.05, 0); w[j] = .34F * x; al[j] = .75F * x * (s > SELF_TAKES ? 1 - (s - SELF_TAKES) / 5 : 1); }
                if (c.soft()) c.ribbon(p, w, VIOLET_D, scaled(al, .8F));
                else if (c.glow()) { c.ribbon(p, scaled(w, 1.4F), VIOLET, scaled(al, .7F)); c.ribbon(p, scaled(w, .35F), WHITE, scaled(al, .8F)); }
            }
            if (c.glow()) {
                float out = s, in = s - SELF_TAKES;
                Vec3 a0 = doorsAt(foot, toward, r, doorsFrom(k)), b0 = doorsAt(foot, toward, r, doorsTo(k));
                if (out < 5) { c.glow(a0, 1.2F, WHITE, .7F * (1 - out / 5)); c.glow(a0, 1.7F, VIOLET, .6F * (1 - out / 5)); }
                if (in > -1 && in < 5) c.glow(b0, 1.3F, PALE, .7F * (1 - Math.abs(in) / 5));
            }
        }
        float last = t - DOORS_END;
        if (last < -1.5F) return;
        // The bearer's own: one line through all of it.
        Vec3 side = new Vec3(-toward.z, 0, toward.x);
        float k = unit((last + 1.5F) / 2);
        sheet(c, mid.subtract(toward.scale(1.9)).add(0, .1, 0), norm(toward.add(0, .12, 0)), norm(side.scale(-1).add(0, .5, 0)), -1.3, -1.3 + 2.6 * k, .7, 3.6 + wide * .5, 1 - smooth(1, 8, last));
        if (last < 0) return;
        for (int i = 0; i < 5; i++) shatter(c, mid.add(side.scale((i - 2) * .42)).add(0, (i % 2) * .5 - .2, 0), norm(toward.scale(-1).add(side.scale((i - 2) * .3))), .62F, last, i * 23 + 7, i == 2 ? STRUCK : BREAKING);
        if (!c.glow()) return;
        c.glow(mid, 2.6F, WHITE, .6F * (1 - last / 5)); c.glow(mid, 3.8F, VIOLET, .55F * (1 - last / 12));
        c.ring(floor.add(0, .04, 0), UP, .6F + easeOut(last / 14) * (float) (r + 2.2), .5F, 0, TWO_PI, PALE, .75F * (1 - smooth(3, 15, last)));
    }

    /** The others, in the flesh: each out of its seam at a run, one cut as they pass, and into the next. */
    private static void selves(Canvas c, Active a, float t, Vec3 foot, Vec3 toward, double r, double wide, Vec3 mid) {
        if (!(a.bound(c) instanceof net.minecraft.client.player.AbstractClientPlayer body)) return;
        for (int k = 0; k < DOORS_COUNT; k++) {
            float s = t - doorsStep(k);
            if (s < 0 || s > SELF_TAKES) continue;
            Vec3 at = doorsSelf(foot, toward, r, wide, k, s), ahead = doorsSelf(foot, toward, r, wide, k, Math.min(SELF_TAKES, s + .6)), behind = doorsSelf(foot, toward, r, wide, k, Math.max(0, s - .6));
            Vec3 go = ahead.subtract(behind).multiply(1, 0, 1), to = mid.subtract(at).multiply(1, 0, 1);
            // Running the way they go, turned to whoever they cut as they cut.
            float turned = smooth(1.4F, 3, s) * (1 - smooth(5, 7, s));
            float yaw = rotLerp(turned * .75F, (float) Math.toDegrees(Math.atan2(-go.x, go.z)), (float) Math.toDegrees(Math.atan2(-to.x, to.z)));
            float size = smooth(-.2F, 1.4F, s) * (1 - smooth(SELF_TAKES - 1.3F, SELF_TAKES, s));
            ArmPose cut = CUTS[k % CUTS.length];
            float age = Math.max(0, s - SELF_CUTS + CUT_AT), run = 1 - .7F * turned, stride = s * .95F + k;
            int light = net.minecraft.client.renderer.LevelRenderer.getLightColor(c.level, net.minecraft.core.BlockPos.containing(at.add(0, 1, 0)));
            int lit = net.minecraft.client.renderer.LightTexture.pack(Math.max(9, net.minecraft.client.renderer.LightTexture.block(light)), net.minecraft.client.renderer.LightTexture.sky(light));
            Vec3 from = at.subtract(c.camera());
            float partial = c.partial;
            BodyCopies.figure((pose, buffers) -> SelfFigure.draw(body, from, yaw, .35F + .65F * size, pose, buffers, lit, SelfFigure.cutting(body, cut, age, stride, run), cut, age, partial));
        }
    }

    // ---- Other Side

    /** The ring round the team: what it takes in and gives back is told at the seam and on whoever struck. */
    private static void circled(Canvas c, Active a, float t) {
        Entity body = a.bound(c);
        Vec3 feet = (body == null ? a.origin() : body.getPosition(c.partial)).add(0, .06, 0);
        float r = a.scale(), open = smooth(3, 14, t) * (1 - smooth(OTHER_SIDE_TICKS - 4, OTHER_SIDE_TICKS + 2, t)), now = clock(c);
        boolean self = body instanceof LivingEntity l && ConjureArt.self(l);
        float grown = r * easeOut(t / 14);
        if (c.soft()) {
            c.disc(feet, UP, grown, OLD_HAZE, .05F * open, .24F * open);
            c.ring(feet.add(0, .01, 0), UP, grown, .42F, 0, TWO_PI, VIOLET_D, .55F * open);
        }
        if (c.glow()) {
            c.ring(feet.add(0, .02, 0), UP, grown, .28F, 0, TWO_PI, VIOLET, .7F * open);
            c.ring(feet.add(0, .03, 0), UP, grown, .07F, 0, TWO_PI, WHITE, .65F * open);
        }
        // From seam to seam, broad arcs of the evening's light: the whole ring is theirs, not only where it is open.
        for (int i = 0; i < RING_SEAMS; i++) {
            float in = smooth(RING_OPENS + i, RING_OPENS + i + 4, t) * open;
            if (in <= .01F) continue;
            double from = Math.PI * 2 * i / RING_SEAMS + RING_TURNS * Math.max(0, t - RING_OPENS - i) + .17, to = from + Math.PI * 2 / RING_SEAMS - .34;
            for (int band = 0; band < 2; band++) {
                Vec3[] p = new Vec3[9];
                float[] w = new float[9], al = new float[9];
                for (int j = 0; j < 9; j++) {
                    float x = j / 8F;
                    double ang = from + (to - from) * x;
                    p[j] = feet.add(Math.cos(ang) * r, (band == 0 ? .75 : 1.95) + .12 * Math.sin(now * .06 + ang * 3 + band * 2), Math.sin(ang) * r);
                    w[j] = .2F * sin(x * PI); al[j] = in * (self ? .3F : .5F) * sin(x * PI) * (.8F + .2F * sin(now * .2F + j + i));
                }
                if (c.soft()) c.ribbon(p, w, band == 0 ? VIOLET_D : OLD_HAZE, al);
                else if (c.glow()) c.ribbon(p, scaled(w, 1.3F), band == 0 ? VIOLET : OLD_HAZE, scaled(al, .8F));
            }
        }
        float end = t - OTHER_SIDE_TICKS;
        if (end < 0 || !c.glow()) return;
        c.ring(feet.add(0, .05, 0), UP, r + easeOut(end / 12) * 3, .5F, 0, TWO_PI, PALE, .75F * (1 - smooth(3, 13, end)));
    }

    /** Their own blow, back out of the nearest seam. */
    private static void given(Canvas c, Active a, float t) {
        if (t > 10) return;
        Vec3 from = a.origin(), to = a.target(), d = to.subtract(from);
        float x = Math.min(1, (t + 1) / 2.5F), fa = 1 - smooth(3, 10, t);
        sliver(c, from.add(d.scale(.1 * x)), from.add(d.scale(x)), .34, null, fa, PALE);
        if (!c.glow()) return;
        c.glow(from, 1.3F, OLD_HAZE, .8F * fa); c.glow(from, .5F, WHITE, .8F * fa);
        c.ring(from, norm(d), .35F + .14F * t, .22F, 0, TWO_PI, VIOLET, .8F * fa);
    }

    // ---- Crossroads

    private static void crossroads(Canvas c, Active a, float t) {
        Vec3 at = a.origin(), look = way(a);
        float[] col = rgb(a.seed());
        double tall = a.scale();
        plan(c, at, UP, tall * 1.04, smooth(1, ROADS_CUT - 2, t) * (1 - smooth(ROADS_CUT, ROADS_CUT + 3, t)), clock(c));
        float hit = t - ROADS_CUT;
        if (hit < 0) {
            // Both hands take hold of the world where it will part.
            if (c.glow()) { float g = smooth(2, 8, t); c.glow(at.add(0, -.3, 0), .9F, VIOLET, .6F * g); c.glow(at.add(0, -.3, 0), .35F, WHITE, .7F * g); }
            return;
        }
        Vec3 foot = at.add(0, -tall * .46, 0), side = look.cross(UP).normalize();
        for (int i = 0; i < 9 && hit < 26; i++) shatter(c, at.add(side.scale((i % 3 - 1) * .55)).add(0, (i / 3 - 1) * tall * .28, 0), norm(toEye(c, at).add(side.scale((i % 3 - 1) * .6))), .6F, hit, i * 13 + 5, BREAKING);
        float fa = smooth(0, 8, hit) * (1 - smooth(CROSSROADS_TICKS - ROADS_CUT - 20, CROSSROADS_TICKS - ROADS_CUT - 4, hit)), breath = .88F + .12F * sin(clock(c) * .09F);
        // The place's own evening falls out of it, along the ground toward whoever comes.
        if (c.soft()) { c.disc(foot.add(0, .06, 0), UP, 4.4F, col, .34F * fa * breath, 0); c.ring(foot.add(0, .065, 0), UP, (float) ROADS_MENDS, .3F, 0, TWO_PI, mix(col, VIOLET_D, .5F), .35F * fa); }
        if (!c.glow()) return;
        c.disc(foot.add(0, .07, 0), UP, 4.4F, col, .42F * fa * breath, 0);
        c.ring(foot.add(0, .075, 0), UP, (float) ROADS_MENDS, .16F, 0, TWO_PI, col, .4F * fa);
        c.glow(at, 2.6F, col, .16F * fa);
        if (hit < 16) {
            c.glow(at, 3, WHITE, .65F * (1 - hit / 6)); c.glow(at, 4, col, .5F * (1 - hit / 15));
            c.ring(foot.add(0, .08, 0), UP, .6F + easeOut(hit / 14) * (float) ROADS_MENDS, .55F, 0, TWO_PI, PALE, .75F * (1 - smooth(3, 15, hit)));
        }
    }

    // ---- The broken blade on its hilt

    private static Vec3 ahead(Canvas c, LivingEntity body) { return Vec3.directionFromRotation(0, body.yBodyRotO + wrapDegrees(body.yBodyRot - body.yBodyRotO) * c.partial); }
    /** The middle of the chest, as the body is bent. */
    static Vec3 heart(Canvas c, Active a) {
        if (!(a.bound(c) instanceof LivingEntity body)) return a.origin();
        BodyTrace.Limbs l = ConjureArt.self(body) ? null : BodyTrace.of(body);
        return l == null ? body.getPosition(c.partial).add(0, body.getBbHeight() * .7, 0) : l.chest;
    }
    /** The mouth in the chest it comes out of: on the breastbone, a hair off the clothes. */
    static void wound(Canvas c, Active a, float open, float t) {
        if (open <= .01F || !(a.bound(c) instanceof LivingEntity body) || ConjureArt.self(body)) return;
        Vec3 ahead = ahead(c, body), at = heart(c, a).add(ahead.scale(.2));
        boolean right = body.getMainArm() == HumanoidArm.RIGHT;
        Vec3 along = slant(ahead, right ? 58 : -58);
        Eye e = eye(c.camera(), at, along, null, .72F, .2F, open, a.seed());
        if (c.soft()) for (int j = 0; j + 1 < e.up().length; j++) quad(c, e.up()[j], e.down()[j], e.down()[j + 1], e.up()[j + 1], OLD_HAZE, .9F, .9F, .9F, .9F);
        seam(c, e, open, t, 1, .8F, a.seed());
        if (c.glow()) { c.glow(at, .75F, VIOLET, .7F * open); c.glow(at, .32F, WHITE, .8F * open); }
    }

    /** It comes out of them: a seam opens on the heart, the pieces follow the hilt, and one great stroke clears them. */
    private static void drawnOut(Canvas c, Active a, float t) {
        float open = smooth(4, 8, t) * (1 - smooth(DRAW_OUT - 5, DRAW_OUT + 1, t));
        wound(c, a, open, clock(c));
        Vec3 chest = chest(c, a), feet = chest.add(0, -1.2, 0);
        boolean self = a.bound(c) instanceof LivingEntity body && ConjureArt.self(body);
        // Time breaks round them while it does.
        stutter(c, feet, self ? 3.4 : 2.3, .7F * fade(t - 5, DRAW_OUT, 4, 8), clock(c), 77, 12, 2.4);
        float cleared = t - (DRAW_OUT - 2);
        if (!c.glow()) return;
        c.glow(chest, 1.5F, VIOLET, .35F * open);
        if (cleared >= 0) {
            c.ring(feet.add(0, .08, 0), UP, .5F + easeOut(cleared / 12) * 3.6F, .34F, 0, TWO_PI, VIOLET, .7F * (1 - smooth(3, 14, cleared)));
            c.ring(feet.add(0, .09, 0), UP, .5F + easeOut(cleared / 12) * 3.6F, .1F, 0, TWO_PI, WHITE, .8F * (1 - smooth(3, 12, cleared)));
        }
    }

    private static void putBack(Canvas c, Active a, float t) {
        float open = smooth(1, 5, t) * (1 - smooth(PUT_BACK - 2, PUT_BACK + 4, t));
        wound(c, a, open, clock(c));
        Vec3 chest = chest(c, a);
        float shut = t - PUT_BACK;
        if (shut >= 0) form(c, chest, shut, .8F);
        if (!c.glow() || shut < 0) return;
        c.ring(chest, toEye(c, chest), 1.5F * (1 - easeOut(shut / 9)) + .15F, .12F, 0, TWO_PI, VIOLET, .6F * (1 - smooth(5, 11, shut)));
    }

    /**
     * The path of a great stroke: a broad sheet from {@code in} to {@code out} blocks off {@code mid}, over the angles from
     * {@code from} to {@code to} in the plane of {@code x} and {@code y}, brightest at its leading, outer edge.
     */
    static void sheet(Canvas c, Vec3 mid, Vec3 x, Vec3 y, double from, double to, double in, double out, float a) {
        if (c.solid() || a <= .01F || Math.abs(to - from) < .01) return;
        int n = Math.max(3, (int) Math.ceil(Math.abs(to - from) / .09));
        Vec3[] tip = new Vec3[n + 1];
        float[] wide = new float[n + 1], al = new float[n + 1];
        Vec3 p0 = null, m0 = null, q0 = null;
        float a0 = 0;
        for (int i = 0; i <= n; i++) {
            float k = i / (float) n, lead = k * k;
            double ang = from + (to - from) * k;
            Vec3 d = x.scale(Math.cos(ang)).add(y.scale(Math.sin(ang)));
            Vec3 p = mid.add(d.scale(in)), m = mid.add(d.scale(in + (out - in) * .62)), q = mid.add(d.scale(out));
            if (i > 0) {
                float s = c.soft() ? .55F : .5F;
                float[] col = c.soft() ? PALE : VIOLET;
                quad(c, p0, m0, m, p, col, 0, s * .45F * a0, s * .45F * lead * a, 0);
                quad(c, m0, q0, q, m, col, s * .45F * a0, s * a0, s * lead * a, s * .45F * lead * a);
            }
            p0 = p; m0 = m; q0 = q; a0 = lead * a;
            tip[i] = q; wide[i] = .05F + .13F * lead; al[i] = lead * a;
        }
        if (c.soft()) c.ribbon(tip, scaled(wide, 1.3F), VIOLET_D, scaled(al, .6F));
        else { c.ribbon(tip, scaled(wide, 1.5F), VIOLET, scaled(al, .8F)); c.ribbon(tip, scaled(wide, .55F), WHITE, al); }
    }

    /**
     * The path of a great stroke with the broken blade: a cut for every piece of it, side by side, and clear air between them
     * where no steel went. The angles, the plane and the reach are {@link #sheet}'s. {@code shards}: how many are in it.
     */
    static void strokes(Canvas c, int shards, Vec3 mid, Vec3 x, Vec3 y, double from, double to, double in, double out, float a) {
        if (c.solid() || a <= .01F || Math.abs(to - from) < .01) return;
        int n = Math.max(4, (int) Math.ceil(Math.abs(to - from) / .05));
        Vec3[] way = new Vec3[n + 1];
        for (int i = 0; i <= n; i++) { double ang = from + (to - from) * i / n; way[i] = x.scale(Math.cos(ang)).add(y.scale(Math.sin(ang))); }
        float[] col = c.soft() ? PALE : VIOLET;
        Vec3[] edge = new Vec3[n + 1];
        float[] wide = new float[n + 1], al = new float[n + 1];
        for (int j = 0; j < PLACES; j++) {
            if (missing(j, shards)) continue;
            // Each a little behind or ahead of the next, as they fly.
            double r0 = in + (out - in) * (j + .1) / PLACES, r1 = in + (out - in) * (j + .8) / PLACES;
            float far = .5F + .5F * j / (PLACES - 1), last = 1 - .1F * hash(83, j);
            for (int i = 0; i <= n; i++) {
                float k = i / (float) n, lead = k > last ? 0 : k * k / (last * last);
                edge[i] = mid.add(way[i].scale(r1)); wide[i] = (.012F + .045F * lead) * (.6F + .6F * far); al[i] = lead * a * far;
                if (i > 0) quad(c, mid.add(way[i - 1].scale(r0)), edge[i - 1], edge[i], mid.add(way[i].scale(r0)), col, .1F * al[i - 1], .85F * al[i - 1], .85F * al[i], .1F * al[i]);
            }
            if (c.soft()) c.ribbon(edge, scaled(wide, 1.3F), VIOLET_D, scaled(al, .6F));
            else { c.ribbon(edge, scaled(wide, 1.5F), VIOLET, scaled(al, .7F)); c.ribbon(edge, scaled(wide, .55F), WHITE, al); }
        }
    }
    /** How many pieces hang on the hilt of whoever {@code a} is drawn on. */
    private static int shards(Canvas c, Active a) {
        Entity body = a.bound(c);
        var held = body == null ? null : ClientReserves.get(body.getId(), "worldwalking");
        return held == null ? PLACES : Math.round(held.capacity);
    }

    /** Long Cut: the plan of its seam while the blade is up, every piece falling side by side, and the ground rings with it. */
    private static void heavy(Canvas c, Active a, float t) {
        Vec3 at = a.origin(), along = way(a);
        plan(c, at, along, a.scale(), smooth(0, HEAVY_AT - 1, t) * (1 - smooth(HEAVY_AT, HEAVY_AT + 3, t)), clock(c));
        Entity body = a.bound(c);
        Vec3 eye = body == null ? at.add(0, .3, 0) : body.getEyePosition(c.partial).add(0, -.25, 0), look = norm(at.subtract(eye));
        look = norm(look.subtract(along.scale(look.dot(along))));
        // Down: from the high end of the seam to the low one.
        Vec3 down = along.y > 0 ? along.scale(-1) : along;
        float k = unit((t - HEAVY_AT + 1.8F) / 2.6F), fa = 1 - smooth(HEAVY_AT + 1, HEAVY_AT + 8, t);
        boolean self = body instanceof LivingEntity l && ConjureArt.self(l);
        if (k > 0) strokes(c, shards(c, a), eye, look, down, -1.35, -1.35 + 2.5 * k, self ? 1.5 : .8, HEAVY_REACH * .62, fa * (self ? .7F : 1));
        float hit = t - HEAVY_AT;
        if (!c.glow() || hit < 0) return;
        c.glow(at, 1.9F, WHITE, .55F * (1 - hit / 5)); c.glow(at, 2.6F, VIOLET, .55F * (1 - hit / 10));
        Vec3 low = at.add(down.scale(a.scale() * .5));
        c.ring(low, UP, .4F + easeOut(hit / 10) * 2.4F, .3F, 0, TWO_PI, PALE, .7F * (1 - smooth(2, 11, hit)));
    }

    /** Rend: a ring on the ground shows how far it goes; the pieces pass over it once, as {@link WorldwalkingGeometry#rend} turns it. */
    private static void rent(Canvas c, Active a, float t) {
        Entity body = a.bound(c);
        Vec3 feet = body == null ? a.origin() : body.getPosition(c.partial), look = way(a);
        float side = a.seed() == 0 ? -1 : 1, r = a.scale();
        Vec3 right = look.cross(UP).normalize().scale(side);
        float told = smooth(0, 3, t) * (1 - smooth(REND_AT + 2, REND_AT + 9, t));
        if (c.soft()) c.disc(feet.add(0, .05, 0), UP, r, VIOLET_D, .05F * told, .3F * told);
        if (c.glow()) { c.ring(feet.add(0, .07, 0), UP, r, .22F, 0, TWO_PI, VIOLET, .6F * told); c.ring(feet.add(0, .08, 0), UP, r, .06F, 0, TWO_PI, WHITE, .6F * told); }
        float now = Math.min(t, 11.2F), fa = 1 - smooth(10.5F, 17, t);
        if (now > 3.2F) {
            double lead = Math.toRadians(rend(now)), tail = Math.toRadians(Math.min(rend(3.2F), rend(now) + 215));
            boolean self = body instanceof LivingEntity l && ConjureArt.self(l);
            strokes(c, shards(c, a), feet.add(0, 1.15, 0), look, right, tail, lead, self ? 1.7 : .9, r * .93, fa * (self ? .6F : 1));
        }
        float hit = t - REND_AT;
        if (hit < 0) return;
        for (int i = 0; i < 6; i++) shatter(c, flat(feet, r * .8, i * 1.05 + .4, .9 + .3 * (i % 2)), new Vec3(cos(i * 1.05F + .4F), .25, sin(i * 1.05F + .4F)), .42F, hit, a.start() > 0 ? (int) (a.start() & 255) + i : i, EDGES);
        if (c.glow()) c.ring(feet.add(0, .1, 0), UP, r * (.3F + .75F * easeOut(hit / 9)), .5F, 0, TWO_PI, PALE, .6F * (1 - smooth(2, 12, hit)));
    }

    /** Worldcut: the plan of the door, the light running up the blade, the stroke, and the place's own light on the ground. */
    private static void worldcut(Canvas c, Active a, float t) {
        Vec3 at = a.origin(), along = way(a);
        float[] col = rgb(a.seed());
        plan(c, at, along, a.scale() * 1.05, smooth(1, WORLDCUT_AT - 1, t) * (1 - smooth(WORLDCUT_AT, WORLDCUT_AT + 3, t)), clock(c));
        Vec3 foot = at.add(0, -a.scale() * .46, 0);
        float hit = t - WORLDCUT_AT;
        Entity body = a.bound(c);
        Vec3 eye = body == null ? at : body.getEyePosition(c.partial).add(0, -.2, 0), look = at.subtract(eye).multiply(1, 0, 1).normalize();
        boolean self = body instanceof LivingEntity l && ConjureArt.self(l);
        float k = unit((hit + 1.6F) / 2.2F);
        if (k > 0) strokes(c, shards(c, a), eye, look, new Vec3(0, -1, 0), -1.5, -1.5 + 2.4 * k, self ? 1.6 : .8, 3, (1 - smooth(1, 8, hit)) * (self ? .6F : 1));
        if (hit < 0) return;
        for (int i = 0; i < 5; i++) shatter(c, at.add(0, (i - 2) * a.scale() * .2, 0), toEye(c, at).add(new Vec3(hash(i, 3) - .5, hash(i, 4) - .5, hash(i, 5) - .5).scale(.7)), .5F, hit, i * 13 + 5, BREAKING);
        float la = smooth(0, 5, hit) * (1 - smooth(14, 20, hit));
        if (c.soft()) c.disc(foot.add(0, .06, 0), UP, 2.6F, col, .34F * la, 0);
        if (!c.glow()) return;
        c.glow(at, 2, WHITE, .6F * (1 - hit / 6)); c.glow(at, 2.8F, col, .5F * (1 - hit / 14));
        c.disc(foot.add(0, .07, 0), UP, 2.6F, col, .4F * la, 0);
        c.ring(foot.add(0, .08, 0), UP, .5F + easeOut(hit / 12) * 3.4F, .34F, 0, TWO_PI, col, .7F * (1 - smooth(3, 14, hit)));
    }

    /** Turn Aside: a blow stops dead on the steel. */
    private static void turned(Canvas c, Active a, float t) {
        Vec3 at = a.origin(), way = way(a);
        shatter(c, at.add(way.scale(.15)), way, .5F, t, a.seed(), STRUCK);
        Vec3[] b = across(way);
        for (int i = 0; i < 5; i++) {
            // Sparks of steel thrown off it, back at whoever struck.
            float ang = i * 1.26F + a.seed();
            Vec3 d = norm(way.add(b[0].scale(.9 * cos(ang))).add(b[1].scale(.9 * sin(ang)))), p = at.add(d.scale(.25 + .16 * t)).add(0, -.012 * t * t, 0);
            sliver(c, p.subtract(d.scale(.1)), p.add(d.scale(.14)), .03, null, 1 - smooth(5, 11, t), WHITE);
        }
        if (c.glow()) c.ring(at, way, .25F + easeOut(t / 8) * .85F, .13F, 0, TWO_PI, PALE, .8F * (1 - smooth(2, 9, t)));
    }

    /** Waymark: the point goes into the ground, and the ground cracks like glass. */
    private static void planted(Canvas c, Active a, float t) {
        Vec3 at = a.origin().add(0, .05, 0);
        float hit = t - PLANT_AT, told = smooth(0, PLANT_AT - 2, t) * (1 - smooth(PLANT_AT, PLANT_AT + 3, t));
        if (c.glow()) c.ring(at, UP, 1.7F - .7F * told, .1F, 0, TWO_PI, PALE, .45F * told);
        if (hit < 0) return;
        shatter(c, at.add(0, .06, 0), UP, .8F, hit, a.seed() + 9, BREAKING);
        for (int i = 0; i < 4; i++) shatter(c, flat(at, .95, i * 1.57 + .5, .06), UP, .42F, hit - 1, i * 11 + 3, EDGES);
        if (!c.glow()) return;
        c.glow(at.add(0, .3, 0), 1.1F, WHITE, .75F * (1 - hit / 6)); c.glow(at.add(0, .3, 0), 1.7F, VIOLET, .6F * (1 - hit / 13));
        c.ring(at, UP, .3F + easeOut(hit / 12) * 3, .3F, 0, TWO_PI, VIOLET, .75F * (1 - smooth(3, 14, hit)));
        c.ring(at, UP, .3F + easeOut(hit / 12) * 3, .08F, 0, TWO_PI, WHITE, .75F * (1 - smooth(3, 12, hit)));
    }
}

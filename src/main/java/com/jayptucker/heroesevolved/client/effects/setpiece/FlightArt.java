package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.flight.CruiseStrikes;
import com.jayptucker.heroesevolved.flight.Cutback;
import com.jayptucker.heroesevolved.flight.FlightService;
import com.jayptucker.heroesevolved.flight.FlightUltimates.Stratosphere;
import com.jayptucker.heroesevolved.flight.FlightVisualGeometry;
import com.jayptucker.heroesevolved.flight.SoundBarrier;
import com.jayptucker.heroesevolved.flight.WindShear;
import com.jayptucker.heroesevolved.flight.Windbreak;
import com.jayptucker.heroesevolved.client.effects.intro.CloudMesh;
import com.jayptucker.heroesevolved.speed.TornadoShape;
import com.jayptucker.heroesevolved.network.ClientFlightVisualState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static net.minecraft.util.Mth.*;

/** The same folds of compressed air, opening, tightening or streaming off the body. */
public final class FlightArt {
    private static final float[] SHADOW = rgb(0x535A5A);
    private static final float[] VAPOR = rgb(0xD2D4CE);
    private static final float[] CORE = rgb(0xF6F4EC);
    private static final float[] CONDENSATION = rgb(0xDCDDD5);

    private FlightArt() {}

    static void draw(Canvas c, Active a, float t) {
        if (c.solid()) return;
        if (a.piece() == com.jayptucker.heroesevolved.styles.Piece.FLIGHT_BARRIER) {
            barrier(c, a, t);
            return;
        }
        float alpha = fade(t, a.piece().ticks, 1.3F, 6);
        if (alpha < .003F) return;
        Vec3 at = a.origin();
        Vec3 direction = a.target().subtract(at).normalize();
        if (direction.lengthSqr() < .5) direction = UP;
        float radius = a.scale();
        float time = (float) (c.tick() % 2400) + c.tickPartial();
        switch (a.piece()) {
            case FLIGHT_RELEASE -> release(c, at, direction, radius, t, alpha, hash(a.seed(), 1) * TWO_PI);
            case FLIGHT_SKYBURST -> {
                skyburst(c, at, direction, radius, t, alpha, a.seed());
                SurfaceWake.front(c, at, 5 + radius, t, a.seed());
            }
            case FLIGHT_IMPACT -> impact(c, at, direction, radius, t, alpha, a.seed());
            case FLIGHT_RESCUE -> rescue(c, at, a.target(), radius, t, alpha);
            case FLIGHT_SHELTER -> shelter(c, at, radius, time, alpha * .58F);
            case FLIGHT_CURRENT -> current(c, at, a.target(), radius, time, alpha * .58F);
            case FLIGHT_THERMAL_MARK -> thermalMark(c, at, radius, t, alpha);
            case FLIGHT_THERMAL_RISE -> thermalRise(c, at, radius, (float) a.target().distanceTo(at), t, alpha);
            case FLIGHT_INTERCEPT -> {
                float r = .22F + smooth(0, 9, t) * radius;
                arc(c, at.add(direction.scale(t * .045)), direction, r, .055F,
                        t * .18F, TWO_PI, alpha * .88F);
            }
            default -> {}
        }
    }

    private static void skyburst(Canvas c, Vec3 at, Vec3 axis, float size, float age, float alpha, int seed) {
        float phase = hash(seed, 1) * TWO_PI;
        // The first pressure front snaps open, then the slower folds peel off into the wake.
        int fronts = minimal() ? 1 : 3;
        for (int i = 0; i < fronts; i++) {
            float t = age - i * 2.5F;
            float life = fade(t, 25, 1.1F, 13);
            if (life <= 0) continue;
            float p = clamp(t / (10 + i * 2), 0, 1);
            float spread = 1 - (1 - p) * (1 - p) * (1 - p);
            float r = .65F + spread * size * (1 - i * .16F);
            Vec3 center = at.subtract(axis.scale(t * (.20 + i * .18)));
            float width = lerp(spread, .26F, .44F) * (1 - i * .15F);
            arc(c, center, axis, r, width, phase + i * 2.3F, i == 0 ? TWO_PI : 4.85F,
                    alpha * life * (1 - i * .23F));
            if (c.soft() && i == 0) {
                c.disc(center, axis, r, CONDENSATION, 0, .065F * alpha * life);
                if (detail()) {
                    for (int j = 0; j < 5; j++) {
                        float angle = phase + (j + hash(seed, 10 + j) * .75F) * TWO_PI / 5;
                        float drift = hash(seed, 20 + j);
                        Vec3 mist = center.subtract(axis.scale(.15F + spread * drift * 1.4F));
                        crest(c, mist, axis, r * (.83F + drift * .22F), width * (1.9F + drift),
                                angle + spread * .45F, .8F + drift * .7F, CONDENSATION, .36F * alpha * life);
                    }
                }
            }
        }
        if (!minimal()) {
            float run = smooth(0, 13, age);
            for (int i = 0; i < 3; i++)
                spiral(c, at, axis.scale(-1), 1.5F + size * 1.65F * run, .42F, size * .68F,
                        phase + i * TWO_PI / 3 + age * .1F, 2.15F, .20F,
                        alpha * (1 - smooth(10, 23, age)) * .82F);
        }
    }

    private static void release(Canvas c, Vec3 at, Vec3 axis, float size, float age, float alpha, float phase) {
        // A tight shock collar sheds successive rings backward into the space the flyer just left.
        for (int i = 0; i < (minimal() ? 2 : 4); i++) {
            float t = age - i * 2.2F;
            float life = fade(t, 19, 1.4F, 7);
            if (life <= 0) continue;
            float run = smooth(0, 18, t);
            float r = (.26F + run * .61F + i * .10F) * size;
            Vec3 center = at.subtract(axis.scale(run * (1.9 + i * .8))).add(axis.scale(.16 * i));
            arc(c, center, axis, r, (.13F - run * .055F) * size,
                    phase + i * 1.6F + run, i == 0 ? TWO_PI : 4.9F, alpha * life * (.9F - i * .14F));
        }
        if (!minimal()) {
            float reach = smooth(0, 15, age);
            for (int side = 0; side < 2; side++)
                spiral(c, at, axis.scale(-1), 1 + 4 * reach, .21F * size, .95F * size,
                        phase + side * PI + age * .12F, 3.8F, .12F * size, alpha * .7F);
        }
        if (c.soft() && detail()) {
            Vec3 side = transverse(axis);
            for (int i = 0; i < 3; i++) {
                float drift = smooth(0, 14, age);
                Vec3 wisp = at.subtract(axis.scale(.6 + drift * (1 + i)))
                        .add(side.scale((i - 1) * size * (.22 + .36 * drift)));
                float s = (.22F + drift * .45F) * size;
                c.cloud(wisp, s, s * .52F, s * 1.5F, i, phase + drift, alpha * .13F,
                        Shades.smoke(c, CONDENSATION, 0));
            }
        }
    }

    private static void impact(Canvas c, Vec3 at, Vec3 normal, float radius, float age, float alpha, int seed) {
        // The first front hugs the contact plane. The second folds over it and leaves scallops of mist.
        int fronts = minimal() ? 1 : 3;
        for (int i = 0; i < fronts; i++) {
            float t = age - i * 3;
            float life = fade(t, 21, 1.2F, 8);
            if (life <= 0) continue;
            float p = smooth(0, 16, t);
            float r = radius * (.09F + p * (.91F - i * .15F));
            Vec3 center = at.add(normal.scale(.03 + i * .21 + p * .23));
            arc(c, center, normal, r, (.10F + radius * .031F) * (1 - .5F * p),
                    i * 2 + age * .03F, i == 0 ? TWO_PI : 5.1F, alpha * life * (1 - i * .2F));
            if (c.soft() && i == 0) {
                c.disc(center, normal, r, CONDENSATION, .02F * life, .16F * life);
                if (detail()) {
                    Vec3 side = transverse(normal), lift = normal.cross(side);
                    for (int j = 0; j < 9; j++) {
                        float angle = TWO_PI * (j + hash(seed, j) * .6F) / 9;
                        Vec3 edge = center.add(side.scale(cos(angle) * r)).add(lift.scale(sin(angle) * r));
                        float s = (.25F + .5F * p) * (1 + hash(seed, j + 9) * .45F);
                        c.cloud(edge, s, s * .45F, s, j, angle, alpha * life * .24F,
                                Shades.smoke(c, CONDENSATION, 0));
                    }
                }
            }
        }
    }

    /**
     * Microburst ({@code flight/Microburst}): a lid of cloud gathering over the spot while a ring of wind circles the
     * ground under it and draws tighter (the warning); at {@code SLAM} a column of condensation falls out of the lid and
     * hits the ground as a flattened ring of mist, then the outflow curls away along the ground past the ring. Origin the
     * ground centre, target the cloud's centre, scale the radius; the timings are {@code Microburst}'s.
     */
    static void microburst(Canvas c, Active a, float t) {
        int slam = com.jayptucker.heroesevolved.flight.Microburst.SLAM, out = com.jayptucker.heroesevolved.flight.Microburst.OUTFLOW;
        float r = Math.max(2, a.scale()), life = a.piece().ticks, alpha = fade(t, life, 1, 12);
        float outer = (float) com.jayptucker.heroesevolved.flight.Microburst.OUTER;
        Vec3 ground = a.origin().add(0, .05, 0), lid = a.target();
        float height = (float) (lid.y - ground.y);
        int seed = a.seed();
        // The lid: billows gathering in a disc over the spot, darkening as it loads, thinning after.
        float gather = smooth(0, slam, t), spent = smooth(slam + 4, life, t);
        if (c.soft()) {
            int puffs = minimal() ? 7 : 14;
            for (int i = 0; i < puffs; i++) {
                float ang = TWO_PI * (i + hash(seed, i) * .5F) / puffs + t * .01F;
                float rr = r * (1.25F - .35F * gather) * (.4F + .6F * hash(seed, i + 20));
                Vec3 at = lid.add(cos(ang) * rr, (hash(seed, i + 40) - .5) * .8, sin(ang) * rr);
                float s = (.9F + 1.1F * hash(seed, i + 60)) * (.4F + .6F * gather);
                c.cloud(at, s * 1.4F, s * .6F, s * 1.4F, i, ang, alpha * (.18F + .22F * gather) * (1 - spent * .8F),
                        Shades.smoke(c, mix(CONDENSATION, SHADOW, .35F * gather), 0));
            }
            c.disc(lid.add(0, -.4, 0), UP, r * 1.2F, SHADOW, .14F * gather * alpha * (1 - spent), 0);
        }
        // The warning on the ground: a ring of wind turning and drawing tighter.
        if (t < slam + 2) {
            float k = smooth(0, slam, t);
            arc(c, ground, UP, r * (1.05F + .3F * (1 - k)), .09F + .05F * k, t * .12F, 5.2F, alpha * (.35F + .65F * k));
            arc(c, ground.add(0, .02, 0), UP, r * .55F * (1 + .2F * (1 - k)), .07F, -t * .15F + 2, 4.2F, alpha * .5F * k);
            // Streaks of air already falling.
            if (c.glow() && t > slam - 8) for (int i = 0; i < 6; i++) {
                float ang = i * TWO_PI / 6 + seed % 7, u = ((t - (slam - 8)) / 8F + hash(seed, i + 80)) % 1;
                Vec3 top = lid.add(cos(ang) * r * .6, -u * height, sin(ang) * r * .6);
                c.line(top, top.add(0, 1.6, 0), .05F, CORE, 0, alpha * .4F);
            }
        }
        // The column: falling out of the lid and hitting the ground.
        if (t >= slam - 4 && t < out + 8) {
            float fall = smooth(slam - 4, slam, t), fadeCol = 1 - smooth(slam + 2, out + 8, t);
            float bottom = height * (1 - fall);
            Vec3 base = ground.add(0, bottom, 0);
            float h = height - bottom;
            if (c.soft() && h > .1F) {
                c.tube(base, r * .8F, h, CONDENSATION, .32F * alpha * fadeCol, .12F * alpha * fadeCol,
                        (theta, phi) -> .45F + .55F * abs(sin(theta * 5 + phi * 6 - t * .8F)), t * .05F);
                c.tube(base, r * .45F, h, VAPOR, .22F * alpha * fadeCol, .08F * alpha * fadeCol, PLAIN, -t * .07F);
            }
            if (c.glow() && h > .1F) for (int i = 0; i < 10; i++) {
                float ang = i * TWO_PI / 10 + hash(seed, i + 100), u = ((t * .2F) + hash(seed, i + 120)) % 1;
                float rr = r * (.3F + .45F * hash(seed, i + 140));
                Vec3 p = base.add(cos(ang) * rr, h * (1 - u), sin(ang) * rr);
                c.line(p, p.add(0, 1.4 + h * .1, 0), .045F, CORE, 0, alpha * fadeCol * .5F);
            }
        }
        // The hit: a flattened ring of mist spreading under the column.
        if (t >= slam) impact(c, ground, UP, r * 1.15F, t - slam, alpha, seed);
        // The outflow: curling sheets of air rolling out past the ring.
        if (t >= out - 2) {
            float age = t - (out - 2), p = smooth(0, 16, age), f = 1 - smooth(10, 22, age);
            for (int i = 0; i < (minimal() ? 1 : 2); i++)
                arc(c, ground.add(0, .25 + .35 * p + i * .3, 0), UP, r + (outer - r + 1.5F) * p - i * .6F, .16F - i * .04F,
                        age * .04F + i * 1.7F, i == 0 ? TWO_PI : 5.4F, alpha * f * (1 - i * .3F));
        }
    }

    private static void rescue(Canvas c, Vec3 from, Vec3 to, float size, float age, float alpha) {
        float arrive = smooth(0, 6, age);
        Vec3 reached = from.lerp(to, arrive);
        float length = (float) from.distanceTo(reached);
        if (length > .05F) {
            Vec3 dir = reached.subtract(from).normalize();
            spiral(c, from, dir, length, .15F, .46F * size, -age * .19F,
                    7.4F, .105F, alpha * (1 - smooth(10, 22, age)));
            if (detail()) spiral(c, from, dir, length, .15F, .46F * size,
                    PI - age * .19F, 7.4F, .075F, alpha * .62F);
        }
        float catchAlpha = smooth(4, 7, age) * alpha;
        arc(c, to.add(0, -.4 + age * .044, 0), UP, (.5F + arrive * .44F) * size, .09F,
                -age * .16F, TWO_PI, catchAlpha);
    }

    private static void shelter(Canvas c, Vec3 at, float radius, float time, float alpha) {
        if (c.soft()) c.shell(at, radius, radius, radius, HALF_PI, CONDENSATION, .18F * alpha,
                .03F, (theta, phi) -> .4F + .6F * abs(sin(theta * 3 + phi * 8 - time * .10F)), 0);
        arc(c, at.add(0, .05, 0), UP, radius, .105F, time * .06F, TWO_PI, alpha);
        for (int i = 0; i < (minimal() ? 1 : 3); i++) {
            float p = (time * .037F + i / 3F) % 1;
            float h = p * radius;
            float r = sqrt(radius * radius - h * h);
            arc(c, at.add(0, h, 0), UP, r, .14F, time * .09F + i * 2,
                    4.6F, alpha * sin(p * PI));
        }
    }

    private static void current(Canvas c, Vec3 from, Vec3 to, float radius, float time, float alpha) {
        Vec3 dir = to.subtract(from).normalize();
        float length = (float) from.distanceTo(to);
        if (length < .05F) return;
        // Continuous helical lanes with faster crests travelling toward the open end.
        int count = minimal() ? 1 : 3;
        for (int i = 0; i < count; i++)
            spiral(c, from, dir, length, radius * .78F, radius * .78F,
                    -time * .12F + i * TWO_PI / count, 3.8F, .17F, alpha * .86F);
        int pulses = minimal() ? 2 : 5;
        for (int i = 0; i < pulses; i++) {
            float p = (time * .058F + i / (float) pulses) % 1;
            arc(c, from.lerp(to, p), dir, radius, .15F, -time * .11F + i * 1.7F,
                    2.85F, alpha * sin(p * PI) * .85F);
        }
    }

    private static void thermalMark(Canvas c, Vec3 at, float radius, float age, float alpha) {
        arc(c, at, UP, radius, .08F, 0, TWO_PI, alpha * .8F);
        arc(c, at.add(0, .08, 0), UP, radius * (1 - smooth(0, 8, age) * .72F),
                .19F, age * .4F, TWO_PI, alpha);
        if (c.soft()) c.disc(at, UP, radius, VAPOR, alpha * .12F, 0);
    }

    private static void thermalRise(Canvas c, Vec3 at, float radius, float height, float age, float alpha) {
        float top = Math.max(.1F, height * smooth(0, 9, age));
        int count = minimal() ? 1 : 3;
        for (int i = 0; i < count; i++)
            spiral(c, at, UP, top, radius, radius * .72F, age * .22F + i * TWO_PI / count,
                    4.2F, .24F, alpha * .93F);
        arc(c, at.add(0, top, 0), UP, radius * .78F, .16F, age * .23F, 5.5F, alpha * .92F);
        arc(c, at.add(0, .08, 0), UP, radius, .12F, 0, TWO_PI, alpha * .7F);
    }

    static boolean live() {
        var level = Minecraft.getInstance().level;
        return level != null && (FlightContrails.visible() || level.players().stream().anyMatch(FlightArt::hasAir));
    }

    private static boolean hasAir(Player player) {
        int id = player.getId();
        return player.isAlive() && !ClientFlightVisualState.isPyroFlight(id) && !ClientFlightVisualState.isSunflight(id)
                && (ClientFlightVisualState.isFlightActive(id) || ClientFlightVisualState.isCharging(id)
                    || ClientFlightVisualState.isGatheringVacuum(id));
    }

    static void drawLive(Canvas c) {
        if (c.solid()) return;
        // The soft pass comes first each frame: the boots are sampled where they are drawn, then both passes draw.
        if (c.soft()) FlightContrails.sample(c);
        FlightContrails.draw(c);
        float time = (float) (c.tick() % 2400) + c.tickPartial();
        for (Player player : c.level.players()) {
            if (!hasAir(player) || player.position().distanceToSqr(c.camera()) > 96 * 96) continue;
            int id = player.getId();
            Vec3 center = FlightVisualGeometry.bodyCenter(player.getPosition(c.partial));
            Vec3 look = FlightVisualGeometry.direction(player, false, c.partial);
            float age = ClientFlightVisualState.phaseAge(id, c.level.getGameTime(), c.partial);
            if (ClientFlightVisualState.isCharging(id) || ClientFlightVisualState.isGatheringVacuum(id)
                    || ClientFlightVisualState.isDiving(id) && !ClientFlightVisualState.isPlunging(id)) {
                gather(c, id, center, look, age);
                continue;
            }
            if (player.onGround()) continue;
            Vec3 movement = FlightVisualGeometry.travel(player);
            if (movement.lengthSqr() < .03) continue;
            Vec3 dir = movement.normalize();
            boolean roll = ClientFlightVisualState.isRolling(id);
            boolean dive = ClientFlightVisualState.isPlunging(id);
            boolean burst = ClientFlightVisualState.isBursting(id) && movement.lengthSqr() > 3.6 * 3.6;
            int momentum = ClientFlightVisualState.momentum(id);
            float speed = (float) Mth.clamp(movement.length() / 2, .1, 1);
            float strength = speed * (.46F + momentum * .003F);
            if (roll || dive || ClientFlightVisualState.isBursting(id)) strength = .89F;
            // With the camera inside your own wake, show only the forward collar.
            float clear = smooth(.85F, 2.6F, (float) c.camera().distanceTo(center));
            float phase = roll ? ClientFlightVisualState.rollProgress(id) * TWO_PI * ClientFlightVisualState.rollDirection(id) : time * .16F;
            float r = burst ? 1.12F : dive ? .52F : .77F;
            wake(c, center, dir, r, phase, dive ? 5.6F : 3.9F, burst ? Math.min(20, (float) movement.length() * 2.2F) : 1.2F + 2.6F * speed,
                    roll ? 7.5F : 2.5F, strength, clear);
            // Past the sound barrier a cone of vapour stands round the body; from cruise speed, air streams past it.
            float blocks = (float) movement.length();
            float cone = smooth((float) SoundBarrier.BARRIER - .2F, 3.6F, blocks);
            if (cone > .01F && !roll) vaporCone(c, center, dir, .9F + .35F * cone, cone * clear, time, id);
            // Cruise's own strikes (flight/CruiseStrikes) show what they will do before they do it.
            if (!roll && !dive && !ClientFlightVisualState.isBursting(id)) {
                if (ClientFlightVisualState.isBarrierReady(id)) barrierCollar(c, center, dir, blocks, time, clear);
                Vec3 path = flown(player);
                if (CruiseStrikes.diving(path)) diveMark(c, player, center, path, momentum, time);
            }
            if (clear > .01F) streaks(c, center, dir, blocks, .55F, 1.25F, 1.6F, -2.6F, time, id, clear, 1);
            // In first person the same air streams past the view's edges instead, bolder and more of it, since the
            // lines sit a few blocks off the eye (photographed thin and faint at the first weight).
            if (player == Minecraft.getInstance().player && Minecraft.getInstance().options.getCameraType().isFirstPerson())
                streaks(c, c.camera(), dir, blocks, 1.3F, 3.4F, 9, -3, time, id + 7, 1, 2.4F);
        }
    }

    /**
     * The cone of vapour that stands round a body past the sound barrier: a bright lip just behind the head, flaring back
     * over the shoulders and thinning away behind the hips, rippling as it shimmers.
     */
    private static void vaporCone(Canvas c, Vec3 center, Vec3 dir, float size, float alpha, float time, int seed) {
        if (alpha < .003F) return;
        Vec3 side = transverse(dir), lift = dir.cross(side);
        int around = minimal() ? 16 : detail() ? 36 : 26, rows = 6;
        Vec3[] previous = null;
        float[] previousAlpha = null;
        for (int j = 0; j <= rows; j++) {
            float u = j / (float) rows;
            Vec3 ring = center.add(dir.scale(.5 - 1.7 * u));
            float r = (.4F + .95F * (float) Math.sqrt(u)) * size;
            Vec3[] points = new Vec3[around + 1];
            float[] opacity = new float[around + 1];
            for (int i = 0; i <= around; i++) {
                float angle = i * TWO_PI / around;
                float ripple = 1 + .07F * sin(angle * 5 + time * .7F + u * 5 + seed);
                points[i] = ring.add(side.scale(cos(angle) * r * ripple)).add(lift.scale(sin(angle) * r * ripple));
                opacity[i] = alpha * (float) Math.pow(1 - u, 1.4) * (.72F + .28F * sin(angle * 3 - time * .45F + seed * 1.7F));
            }
            if (previous != null) {
                float[] col = c.soft() ? VAPOR : CORE;
                float k = c.soft() ? .3F : .1F * lerp(c.daylight, .6F, .35F);
                for (int i = 0; i < around; i++) {
                    c.tri(previous[i], previous[i + 1], points[i + 1], col, previousAlpha[i] * k, previousAlpha[i + 1] * k, opacity[i + 1] * k);
                    c.tri(previous[i], points[i + 1], points[i], col, previousAlpha[i] * k, opacity[i + 1] * k, opacity[i] * k);
                }
            }
            previous = points;
            previousAlpha = opacity;
        }
        // The shock itself: a thin bright lip where the cone begins.
        Vec3 lip = center.add(dir.scale(.5));
        if (c.glow()) c.ring(lip, dir, .4F * size, .035F, 0, TWO_PI, CORE, alpha * .55F * lerp(c.daylight, .6F, .35F));
        else if (c.soft()) c.ring(lip, dir, .4F * size, .07F, 0, TWO_PI, VAPOR, alpha * .5F);
    }

    /**
     * The boom to come ({@code CruiseStrikes.shockwave}): from {@code SHOCK_WARN} up to the barrier, a collar of
     * condensation tightens on the air just ahead of the body, and as it nears the speed a faint ring stands across the
     * travel at the shockwave's reach, where foes will be thrown from.
     */
    private static void barrierCollar(Canvas c, Vec3 center, Vec3 dir, float blocks, float time, float clear) {
        float near = smooth((float) CruiseStrikes.SHOCK_WARN, (float) SoundBarrier.BARRIER, blocks);
        float alpha = near * (1 - smooth((float) SoundBarrier.BARRIER, (float) SoundBarrier.BARRIER + .25F, blocks));
        if (alpha < .01F) return;
        Vec3 ahead = center.add(dir.scale(1.05 - .35 * near));
        arc(c, ahead, dir, 1.55F - .95F * near, .05F + .06F * near, time * .22F, TWO_PI, alpha * (.35F + .3F * clear));
        arc(c, ahead.subtract(dir.scale(.25)), dir, 1.9F - 1.0F * near, .035F, -time * .17F + 2, 4.4F, alpha * .3F * clear);
        float reach = smooth(.45F, 1, near);
        if (reach > .01F) {
            float r = (float) CruiseStrikes.SHOCK_RADIUS;
            if (c.glow()) c.ring(center, dir, r, .04F, 0, TWO_PI, CORE, reach * .22F * lerp(c.daylight, .6F, .35F));
            else if (c.soft()) c.ring(center, dir, r, .09F, 0, TWO_PI, VAPOR, reach * .16F);
        }
    }

    /** Each flyer's last few steps, and the tick they were last taken. */
    private static final java.util.Map<Integer, Vec3[]> FLOWN = new java.util.HashMap<>();
    private static final java.util.Map<Integer, Long> FLOWN_AT = new java.util.HashMap<>();

    /**
     * The way a flyer is going, a block a tick: the longest of their last three steps. Not the local player's velocity:
     * between the server's motion packets the client takes vanilla's flying friction off it (0.6 up and down, 0.91
     * across), so it points shallower than the path, and on a tick no packet came the client coasts on that shallower
     * velocity, sometimes two ticks running. Logged December 2026: a dive steered at 55 degrees stepped 54, 54, 42, 30,
     * 54; the velocity read 42 and put the mark four or five blocks past the landing, and a mean of three steps swung
     * the ring two blocks either way. The longest step is the server's own velocity, which the dive's last stretch
     * follows exactly ({@code CruiseStrikes.diveInto} sets the flyer down along it), so the ring holds still and, if
     * anything, starts a little short and settles onto the spot as the dive closes.
     */
    private static Vec3 flown(Player player) {
        int id = player.getId();
        long now = player.level().getGameTime();
        Long at = FLOWN_AT.get(id);
        Vec3[] steps = FLOWN.get(id);
        if (steps == null || at == null || now - at > 3) {
            if (FLOWN.size() > 64) { FLOWN.clear(); FLOWN_AT.clear(); }
            steps = new Vec3[] {Vec3.ZERO, Vec3.ZERO, Vec3.ZERO};
            FLOWN.put(id, steps);
            at = null;
        }
        if (at == null || at != now) {
            Vec3 step = player.position().subtract(player.xOld, player.yOld, player.zOld);
            if (step.lengthSqr() > 30 * 30) step = Vec3.ZERO; // a teleport
            steps[(int) Math.floorMod(now, 3L)] = step;
            FLOWN_AT.put(id, now);
        }
        Vec3 longest = steps[0];
        for (Vec3 step : steps) if (step.lengthSqr() > longest.lengthSqr()) longest = step;
        return longest;
    }

    /**
     * Where a steep cruise dive will strike ({@code CruiseStrikes.diveInto}): the ground it is heading for, ringed at the
     * strike's reach for this speed and Momentum, fading in over the last two seconds and closing round as it nears, with
     * a column of pressed air leaning down to it.
     */
    private static void diveMark(Canvas c, Player player, Vec3 center, Vec3 movement, int momentum, float time) {
        double speed = movement.length();
        Vec3 dir = movement.normalize();
        HitResult hit = c.level.clip(new ClipContext(center, center.add(dir.scale(48)), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.ANY, player));
        if (hit.getType() != HitResult.Type.BLOCK) return;
        Vec3 normal = Vec3.atLowerCornerOf(((BlockHitResult) hit).getDirection().getNormal());
        if (normal.y < .5) return; // a wall: the dive will slide, not strike
        float ticks = (float) (hit.getLocation().distanceTo(center) / speed);
        float alpha = 1 - smooth(18, 40, ticks);
        if (alpha < .01F) return;
        float radius = (float) CruiseStrikes.diveRadius(speed, momentum), close = 1 - Mth.clamp(ticks / 40, 0, 1);
        Vec3 at = hit.getLocation().add(normal.scale(.06));
        // The reach, drawn round as the dive closes in, and a second ring falling in to it.
        arc(c, at, normal, radius, .08F + radius * .02F, time * .05F, TWO_PI * (.35F + .65F * close), alpha * .7F);
        arc(c, at.add(normal.scale(.04)), normal, radius * (1.6F - .6F * close), .05F, -time * .09F, 3.2F, alpha * .35F * close);
        if (c.glow()) c.ring(at, normal, radius, .05F, 0, TWO_PI, CORE, alpha * close * .5F * lerp(c.daylight, .6F, .35F));
        else if (c.soft()) c.disc(at, normal, radius, CONDENSATION, .0F, .07F * alpha * close);
    }

    /**
     * A wingtip vortex ({@code CruiseStrikes}, drawn by {@code SpeedArt.tornado}): while it forms, a thin ring on the
     * ground at the reach it will draw foes from closes round; once it pulls, arcs of air curl in along the ground to its
     * foot.
     */
    static void vortex(Canvas c, Vec3 foot, float built, float alpha) {
        if (c.solid() || alpha < .01F) return;
        float form = CruiseStrikes.WAKE_FORM, pull = (float) CruiseStrikes.WAKE_PULL;
        Vec3 ground = foot.add(0, .07, 0);
        float plan = smooth(0, form, built), pulling = smooth(form - 2, form + 4, built);
        arc(c, ground, UP, pull, .06F, built * .04F, TWO_PI * (.25F + .75F * plan), alpha * (.55F - .3F * pulling));
        if (c.glow() && plan >= 1 && pulling < 1)
            c.ring(ground, UP, pull, .035F, 0, TWO_PI, CORE, alpha * (1 - pulling) * .5F * lerp(c.daylight, .6F, .35F));
        if (pulling < .01F) return;
        for (int i = 0; i < 3; i++) {
            float p = (built * .045F + i / 3F) % 1;
            float r = Mth.lerp(p, pull, .8F);
            arc(c, ground.add(0, .05 * i, 0), UP, r, .05F + .03F * (1 - p), -built * .32F + i * 2.1F, 2.3F,
                    alpha * pulling * .5F * sin(p * PI));
        }
    }

    /**
     * Thin streaks of air running back past a fast flyer, from {@code ahead} to {@code behind} along {@code dir} round
     * {@code center}, between {@code r0} and {@code r1} out: faint from cruise speed, more and longer as it climbs.
     */
    private static void streaks(Canvas c, Vec3 center, Vec3 dir, float speed, float r0, float r1, float ahead, float behind,
            float time, int seed, float clear, float weight) {
        float k = smooth(1.1F, 3.4F, speed) * clear * Math.min(1.6F, weight);
        int count = Math.round((minimal() ? 3 : detail() ? 12 : 7) * (weight > 1 ? 1.5F : 1));
        if (k < .01F) return;
        Vec3 side = transverse(dir), lift = dir.cross(side);
        float length = .7F + speed * .55F, rate = .06F + .012F * speed;
        for (int i = 0; i < count; i++) {
            float angle = hash(seed, i) * TWO_PI + time * .01F, r = lerp(hash(seed, i + 40), r0, r1);
            float p = (time * rate * (.8F + .4F * hash(seed, i + 80)) + hash(seed, i + 120)) % 1;
            float along = lerp(p, ahead, behind), a = sin(p * PI) * k * .34F;
            Vec3 off = side.scale(cos(angle) * r).add(lift.scale(sin(angle) * r));
            Vec3 front = center.add(dir.scale(along)).add(off);
            Vec3[] line = {front, front.subtract(dir.scale(length * .4)), front.subtract(dir.scale(length))};
            float w = weight;
            if (c.soft()) c.ribbon(line, new float[] {.012F * w, .026F * w, .012F * w}, VAPOR, new float[] {0, a * .55F, 0});
            else if (c.glow()) c.ribbon(line, new float[] {.005F * w, .011F * w, .005F * w}, CORE, new float[] {0, a * .7F * lerp(c.daylight, .6F, .35F), 0});
        }
    }

    /**
     * Breaking the sound barrier ({@code flight/SoundBarrier}): the vapour cone flashes round the flyer and peels off, and
     * a clean ring of pressed air snaps open on the plane across the travel, where it broke, with a sheet of condensation
     * filling it for a moment; a second, smaller ring follows it and billows are thrown off the rim.
     */
    private static void barrier(Canvas c, Active a, float t) {
        Vec3 at = a.origin();
        Vec3 dir = a.target().subtract(at);
        dir = dir.lengthSqr() < 1e-4 ? UP : dir.normalize();
        float alpha = fade(t, a.piece().ticks, .8F, 12);
        if (alpha < .003F) return;
        SurfaceWake.front(c, at, 9, t, a.seed());
        float speed = a.scale(), reach = 5.2F + 1.3F * Mth.clamp((speed - 2.3F) / 3, 0, 1);
        float time = (float) (c.tick() % 2400) + c.tickPartial();
        var flyer = a.bound(c);
        if (flyer != null && t < 12) {
            Vec3 body = FlightVisualGeometry.bodyCenter(flyer.getPosition(c.partial));
            float flash = 1 - smooth(1, 12, t), clear = smooth(.85F, 2.6F, (float) c.camera().distanceTo(body));
            vaporCone(c, body.subtract(dir.scale(smooth(0, 12, t) * .9)), dir, 1.2F + .5F * smooth(0, 12, t), flash * clear, time, a.seed());
        }
        // Fronts of pressed air: Flight's own crest (the Skyburst release's look) over a soft ring with a thin bright
        // edge, a full one where it broke and two partial ones shed behind it, and a sheet of condensation filling the
        // first. Photographed (December 2026): flat rings alone read as thin wires, crests alone vanished against the
        // sky, and puffs on the rim looked like grey gems, so there are none.
        int rings = minimal() ? 1 : 3;
        for (int i = 0; i < rings; i++) {
            float ti = t - i * 2.2F, life = fade(ti, 26, .8F, 12);
            if (life <= 0) continue;
            float p = clamp(ti / 13, 0, 1), open = 1 - (1 - p) * (1 - p) * (1 - p);
            float r = .7F + open * reach * (1 - i * .22F);
            Vec3 center = at.subtract(dir.scale(i * 1.3 + open * (1.1 + i * .6)));
            float w = (.42F - .2F * open) * (1 - i * .2F), k = alpha * life * (1 - i * .24F);
            float sweep = i == 0 ? TWO_PI : 4.6F, start = a.seed() * .37F + i * 1.9F + open * .8F;
            arc(c, center, dir, r, w, start, sweep, k);
            if (c.soft()) {
                c.ring(center, dir, r, w * 1.6F, start, start + sweep, SHADOW, k * .1F);
                c.ring(center, dir, r, w * 1.1F, start, start + sweep, VAPOR, k * .8F);
                if (i == 0) c.disc(center, dir, r * .96F, CONDENSATION, 0, .16F * k * (1 - smooth(2, 14, ti)));
            } else if (c.glow()) {
                c.ring(center, dir, r + w * .1F, w * .34F, start, start + sweep, CORE, k * .9F * lerp(c.daylight, .6F, .35F));
            }
        }
    }

    /** A flyer's wake: the collar of air ahead of the body and the two folds streaming off it behind. */
    private static void wake(Canvas c, Vec3 center, Vec3 dir, float r, float phase, float collar, float length, float turns,
            float strength, float clear) {
        arc(c, center.add(dir.scale(.7)), dir, r, .095F, phase, collar, strength * Math.max(.23F, clear));
        if (!minimal() && clear > .003F) {
            Vec3 tail = center.subtract(dir.scale(.65));
            for (int i = 0; i < 2; i++)
                spiral(c, tail, dir.scale(-1), length, .35F, r * 1.2F, phase + i * PI, turns, .115F, strength * clear);
        }
    }

    /**
     * Flight's own wake on a scripted flyer (a story actor, Peter in the Last Day), as a flying player wears it:
     * {@code center} is the body's middle and {@code velocity} its travel in blocks a tick. Nothing below a crawl.
     */
    public static void scriptedWake(Canvas c, Vec3 center, Vec3 velocity, float time) {
        if (c.solid() || velocity.lengthSqr() < .0004) return;
        Vec3 dir = velocity.normalize();
        float speed = (float) Mth.clamp(velocity.length() / .6, .1, 1);
        float clear = smooth(.85F, 2.6F, (float) c.camera().distanceTo(center));
        wake(c, center, dir, .77F, time * .16F, 3.9F, 1.4F + 4F * speed, 2.5F, .4F + .45F * speed, clear);
    }

    /**
     * The reach a Tempest pulls from, drawn on the ground as bands spiralling inward; {@code warning} (1 while it is
     * still forming, fading once it pulls) makes them stronger, so targets see it coming.
     */
    static void tempest(Canvas c, Vec3 center, float age, float alpha, float warning) {
        if (c.solid()) return;
        float reach = (float) FlightService.TEMPEST_PULL;
        Vec3 ground = center.add(0, .13, 0);
        int count = minimal() ? 3 : 6;
        for (int i = 0; i < count; i++) {
            float phase = i * TWO_PI / count + age * .035F;
            arc(c, ground, UP, reach, .12F, phase, TWO_PI / count * .68F, alpha * (.22F + warning * .32F));
            if (!minimal()) {
                float progress = (age * .044F + i / (float) count) % 1;
                arc(c, ground.add(0, .05, 0), UP, reach * (1 - progress * .8F),
                        .18F, phase + progress * .6F, 1.05F, alpha * sin(progress * PI) * .52F);
            }
        }
    }

    /**
     * A Tempest forming: the flyer laps the eye and the wind they whip up shows the funnel to come, then builds it.
     * The plan first, a faint outline of the whole funnel ({@link #plan}), lit ring by ring from the bottom as the laps
     * build the wind up to it. A wake runs round the orbit behind the flyer and condensation is laid down from them
     * spiralling to the ground, more of it the further it has formed; a skirt of cloud gathers on the ground and a low
     * foot rises from it; the reach it will pull from is warned on the ground. {@code flyer} is null before the laps
     * begin. If a lap is blocked ({@code broke} 0 to 1, else -1), all of it blows apart and thins away.
     */
    static void forming(Canvas c, Vec3 center, Vec3 flyer, float progress, float age, float alpha, float broke, float ring) {
        if (c.solid() || alpha < .003F) return;
        float open = broke < 0 ? 0 : broke, a = alpha * (1 - open) * (1 - open), spread = 1 + open * 1.8F;
        plan(c, center, ring, progress, a, spread, age);
        if (flyer != null) {
            Vec3 off = flyer.subtract(center);
            float r = (float) Math.sqrt(off.x * off.x + off.z * off.z), at = (float) atan2(off.x, off.z);
            float height = (float) (flyer.y + .9 - center.y);
            // The wake round the orbit behind the flyer, longer as the laps spin up.
            arc(c, new Vec3(center.x, flyer.y + .9, center.z), UP, r * spread, .2F + .12F * progress, at + .12F,
                    1.4F + 2.2F * progress, a);
            // Condensation dragged down from the flyer to the ground, a strand a lap, its top end on the flyer.
            int strands = minimal() ? 1 : 1 + (int) (progress * 4.99F);
            float twist = -(3.6F + 3F * progress);
            for (int k = 0; k < strands; k++)
                spiral(c, center.add(0, .2, 0), UP, height, 1.3F * spread, r * spread, at - twist + k * TWO_PI / strands, twist,
                        .11F + .08F * progress, a * (.35F + .45F * progress));
        }
        if (c.soft()) {
            CloudMesh.Shade cloud = Shades.smoke(c, CONDENSATION, 0);
            int count = minimal() ? 6 : 8 + (int) (progress * 10);
            for (int j = 0; j < count; j++) {
                float ang = j * TWO_PI / count + age * (.06F + .18F * progress) + hash(31, j);
                float rr = (ring * .9F + (hash(37, j) - .5F) * 2) * spread, size = (.5F + hash(41, j) * .5F) * (.6F + .6F * progress);
                c.cloud(center.add(sin(ang) * rr, .2 + size * .25, cos(ang) * rr), size * 1.4F, size * .35F, size * 1.4F, j, ang,
                        a * (.12F + .25F * progress), cloud);
            }
            // The foot of the funnel, rising to the height it will stand up from.
            int foot = (int) (progress * 8);
            for (int j = 0; j < foot; j++) {
                float h = j * .38F, ang = j * 2.1F + age * .3F;
                float rr = TornadoShape.radius(h, TornadoShape.height(0), ring) * .55F * spread;
                c.cloud(center.add(sin(ang) * rr * .4, h + .3, cos(ang) * rr * .4), rr * .7F, .45F, rr * .7F, j + 50, ang,
                        a * .22F * progress, cloud);
            }
        }
        tempest(c, center, age, a * (.4F + .6F * progress), 1);
    }

    /**
     * The plan of a Tempest's funnel: faint rings at its full shape, ring over ring with a few meridians, each ring
     * lit with a bright seam as {@code lit} (0 to 1) reaches its height from the bottom. {@code spread} pushes it out as
     * it blows apart.
     */
    static void plan(Canvas c, Vec3 center, float ring, float lit, float alpha, float spread, float age) {
        if (c.solid() || alpha < .003F) return;
        int rings = minimal() ? 5 : 10;
        for (int i = 0; i < rings; i++) {
            float u = (i + .5F) / rings, h = u * TornadoShape.HEIGHT;
            float r = TornadoShape.radius(h, TornadoShape.HEIGHT, ring) * spread;
            float reached = smooth(u - .1F, u, lit), seam = reached * (1 - smooth(u, u + .14F, lit));
            Vec3 at = center.add(0, h, 0);
            if (c.soft()) c.ring(at, UP, r, .07F + .05F * reached, 0, TWO_PI, VAPOR, alpha * (.1F + .22F * reached));
            if (c.glow()) {
                c.ring(at, UP, r, .025F, 0, TWO_PI, CORE, alpha * (.12F + .26F * reached));
                if (seam > .01F) c.ring(at, UP, r, .1F, 0, TWO_PI, CORE, alpha * .75F * seam);
            }
        }
        if (minimal() || !c.glow()) return;
        for (int m = 0; m < 6; m++) {
            float ang = m * TWO_PI / 6 + age * .01F;
            Vec3[] p = new Vec3[12];
            for (int k = 0; k < 12; k++) {
                float h = k / 11F * TornadoShape.HEIGHT, r = TornadoShape.radius(h, TornadoShape.HEIGHT, ring) * spread;
                p[k] = center.add(sin(ang) * r, h, cos(ang) * r);
            }
            c.ribbon(p, .02F, CORE, alpha * .16F, alpha * .05F);
        }
    }

    /**
     * The moment a Tempest forms ({@code built} ticks ago): a bright seam runs out round its foot and a ring of pressed
     * air bursts outward, while the plan's lit outline fades as the real funnel rises inside it.
     */
    static void formed(Canvas c, Vec3 center, float ring, float built, float alpha) {
        if (c.solid() || built > 20) return;
        plan(c, center, ring, 1, alpha * (1 - smooth(2, 20, built)), 1, built);
        float k = Math.clamp(built / 10, 0, 1);
        if (k >= 1) return;
        float r = ring * (.6F + 1.4F * (1 - (1 - k) * (1 - k)));
        if (c.glow()) c.ring(center.add(0, .25, 0), UP, r, .08F, 0, TWO_PI, CORE, alpha * (1 - k));
        if (c.soft()) c.ring(center.add(0, .25, 0), UP, r * 1.2F, .45F, 0, TWO_PI, VAPOR, alpha * .5F * (1 - k));
        arc(c, center.add(0, 8.9, 0), UP, (float) FlightService.TEMPEST_TIGHT_ORBIT * (1 + k), .3F, built * .2F, TWO_PI, alpha * (1 - k));
    }

    private static void gather(Canvas c, int id, Vec3 center, Vec3 look, float age) {
        boolean vacuum = ClientFlightVisualState.isGatheringVacuum(id);
        boolean dive = ClientFlightVisualState.isDiving(id);
        Vec3 axis = dive ? UP : look;
        float begin = vacuum || dive ? 0 : 4;
        float alpha = smooth(begin, begin + 2, age);
        if (alpha < .003F) return;
        float compress = smooth(begin, vacuum ? 8 : dive ? 10 : 28, age);
        float span = vacuum ? (ClientFlightVisualState.hasWideVacuum(id) ? 8.35F : 5.35F) : dive ? 2.25F : 2.5F;
        float clear = smooth(.75F, 2.1F, (float) c.camera().distanceTo(center));
        int bands = minimal() ? 2 : 4;
        for (int i = 0; i < bands; i++) {
            float flow = (age * (.12F + compress * .04F) + i / (float) bands) % 1;
            float r = .65F + span * (1 - flow) * (1 - compress * .55F);
            Vec3 at = center.add(axis.scale((flow - .45F) * (vacuum ? .6 : 1.7)));
            arc(c, at, axis, r, .075F + (1 - flow) * .06F, -age * .32F + i * 1.45F,
                    dive ? 5.1F : 3.7F, alpha * sin(flow * PI) * (.42F + .58F * clear));
        }
    }

    /** A gust has a broad translucent sheet, a turning lip, and wisps that taper away. */
    private static void arc(Canvas c, Vec3 at, Vec3 axis, float radius, float width, float start, float length, float alpha) {
        if (alpha < .003F || radius < .04F) return;
        if (c.soft()) {
            crest(c, at, axis, radius, width * 2.6F, start, length, SHADOW, alpha * .24F);
            crest(c, at, axis, radius, width * 1.65F, start, length, VAPOR, alpha * .55F);
            if (!minimal() && radius > .5F) {
                crest(c, at.add(axis.scale(width * .6)), axis, radius + width * 1.7F, width * .8F,
                        start + length * .12F, length * .64F, CONDENSATION, alpha * .32F);
            }
        } else if (c.glow()) {
            float light = alpha * lerp(c.daylight, .55F, .30F);
            crest(c, at, axis, radius, width * .68F, start, length, CORE, light);
        }
    }

    private static void crest(Canvas c, Vec3 at, Vec3 axis, float radius, float width, float start,
                              float length, float[] color, float alpha) {
        Vec3 right = transverse(axis);
        Vec3 up = axis.cross(right);
        int steps = Math.clamp((int) (length * (5 + radius)), 9, detail() ? 48 : 27);
        Vec3 previousInner = at, previousMiddle = at, previousOuter = at;
        float previousAlpha = 0;
        for (int i = 0; i <= steps; i++) {
            float t = i / (float) steps;
            float angle = start + length * t;
            float taper = sin(PI * t);
            float ripple = sin(angle * 3.2F + start) * .36F + sin(angle * 7.5F) * .11F;
            float thickness = width * taper * (.58F + .29F * sin(angle * 2 + start));
            float r = radius + width * (ripple + (t - .45F) * .72F);
            Vec3 radial = right.scale(cos(angle)).add(up.scale(sin(angle)));
            Vec3 middle = at.add(radial.scale(r)).add(axis.scale(width * ripple * .4F));
            Vec3 inner = middle.subtract(radial.scale(Math.min(r, thickness * 1.85F)));
            Vec3 outer = middle.add(radial.scale(thickness * .52F)).add(axis.scale(thickness * .27F));
            float opacity = alpha * taper * (.65F + .35F * cos(angle * 4 - start));
            if (i > 0) {
                c.tri(previousInner, previousMiddle, middle, color, 0, previousAlpha, opacity);
                c.tri(previousInner, middle, inner, color, 0, opacity, 0);
                c.tri(previousMiddle, previousOuter, outer, color, previousAlpha, 0, 0);
                c.tri(previousMiddle, outer, middle, color, previousAlpha, 0, opacity);
            }
            previousInner = inner;
            previousMiddle = middle;
            previousOuter = outer;
            previousAlpha = opacity;
        }
    }

    private static void spiral(Canvas c, Vec3 base, Vec3 axis, float length, float r0, float r1,
                               float phase, float twist, float width, float alpha) {
        if (alpha < .003F) return;
        Vec3 side = transverse(axis), lift = axis.cross(side);
        int n = detail() ? 19 : 12;
        double[] x = new double[n], y = new double[n], z = new double[n];
        float[] opacity = new float[n], widths = new float[n];
        for (int i = 0; i < n; i++) {
            float p = i / (float) (n - 1), angle = phase + p * twist;
            float r = lerp(p, r0, r1);
            Vec3 at = base.add(axis.scale(p * length)).add(side.scale(cos(angle) * r)).add(lift.scale(sin(angle) * r));
            x[i] = at.x; y[i] = at.y; z[i] = at.z;
            float taper = sin(PI * p);
            opacity[i] = taper * alpha * (.63F + .37F * cos(4 * angle + phase));
            widths[i] = width * (.5F + taper * (.9F + .45F * cos(3 * angle)));
        }
        if (c.soft()) {
            for (int i = 0; i < n; i++) { widths[i] *= 2.6F; opacity[i] *= .36F; }
            c.ribbon(x, y, z, opacity, widths, SHADOW);
            for (int i = 0; i < n; i++) { widths[i] *= .73F; opacity[i] *= 1.65F; }
            c.ribbon(x, y, z, opacity, widths, VAPOR);
        } else if (c.glow()) {
            for (int i = 0; i < n; i++) { widths[i] *= .61F; opacity[i] *= lerp(c.daylight, .54F, .31F); }
            c.ribbon(x, y, z, opacity, widths, CORE);
        }
    }

    private static Vec3 transverse(Vec3 axis) {
        return (abs((float) axis.y) > .9F ? new Vec3(1, 0, 0) : UP).cross(axis).normalize();
    }

    private static boolean minimal() { return Minecraft.getInstance().options.particles().get() == ParticleStatus.MINIMAL; }
    private static boolean detail() { return Minecraft.getInstance().options.particles().get() == ParticleStatus.ALL; }

    // ------------------------------------------------------------------
    // Ultimates (flight/FlightUltimates)
    // ------------------------------------------------------------------

    /**
     * Stratosphere ({@code FlightUltimates.Stratosphere}), each beat drawn where the foe's path puts it: wind drawn in
     * round the flyer as it gathers; the vapour streak of the dash and a ring off the punch; wind wound under the foe as
     * it is lifted; the uppercut's sonic boom (a flash, a collar shed off the fist, a ring blown flat across the air); a
     * twisting trail up behind the foe with a ring of condensation each time it passes eight more blocks; the boom off
     * the ground as the flyer springs after it and the column of vapour it climbs; a boom in the air at each blow, blown
     * along the way the foe is thrown, with the streak it leaves; a ring round both at the catch; the vapour cone and
     * column of the dive; and the crater of mist and a burst of spray where they land. The scale is the run's height.
     */
    static void sky(Canvas c, Active a, float t) {
        if (UltArt.cut(c, a)) return;
        net.minecraft.world.entity.Entity foe = UltArt.foe(c, a), flyer = a.bound(c);
        Vec3 base = a.target(), facing = a.facing();
        double height = a.scale(), held = Stratosphere.held(height), apex = Stratosphere.apex(height), knock = Stratosphere.KNOCK;
        float phase = c.time() * .2F;
        int seed = a.seed() * 7 + 3;
        // Bodies where they are drawn; without them, where the server has them.
        Vec3 body = foe != null ? foe.getPosition(c.partial).add(0, foe.getBbHeight() * .5, 0)
                : Stratosphere.foe(t - Stratosphere.LAG, height, base, facing).add(0, 1, 0);
        Vec3 chest = flyer != null ? flyer.getPosition(c.partial).add(0, .9, 0) : a.origin().add(0, 1, 0);
        Vec3 spot = UltArt.frame(base, facing, knock, 0, 0);
        // The gathering: wind drawn in tight round the flyer.
        float gather = UltArt.window(t, 0, Stratosphere.CHARGE + 2, 2, 3);
        if (gather > 0) {
            float k = smooth(0, Stratosphere.CHARGE, t);
            Vec3 feet = chest.add(0, -.9, 0);
            for (int i = 0; i < (minimal() ? 1 : 3); i++)
                spiral(c, feet, UP, 2.1F, 1.9F - 1.2F * k, .45F, phase * 4 + i * TWO_PI / 3, 2.4F, .12F, gather * .8F);
            if (c.glow()) c.glow(chest, 1 + k, CORE, gather * .3F * k);
        }
        // The dash: a streak of vapour laid along the way in, and a ring off the punch.
        Vec3 from = a.origin().add(0, 1, 0), reach = UltArt.frame(base, facing, -1, 0, 1);
        float dash = UltArt.window(t, Stratosphere.CHARGE, Stratosphere.STRIKE + 8, 1, 7);
        double run = reach.distanceTo(from);
        if (dash > 0 && run > .5)
            spiral(c, from, reach.subtract(from).normalize(), (float) Math.max(.5, run * smooth(Stratosphere.CHARGE, Stratosphere.STRIKE, t)),
                    .15F, .5F, phase, 4, .1F, dash);
        if (t >= Stratosphere.STRIKE && t < Stratosphere.STRIKE + 22) {
            float age = t - Stratosphere.STRIKE;
            Vec3 at = UltArt.frame(base, facing, -.3, 0, 1.1);
            impact(c, at, facing, 3.4F, age, 1, seed + 1);
            release(c, at, facing, 1.2F, age, 1 - smooth(10, 22, age), phase);
            flash(c, at, age, 2);
        }
        // The lift: wind wound tight under the foe while it is held up.
        float lift = UltArt.window(t, Stratosphere.GRAB, Stratosphere.LAUNCH + 2, 3, 3);
        double up = Stratosphere.foe(t, height, base, facing).y - base.y;
        if (lift > 0) spiral(c, spot.add(0, .1, 0), UP, (float) Math.max(.6, Math.min(up, held) + .3), .35F, .9F, phase * 3, 3, .1F, lift * .75F);
        // The uppercut: a flash at the fist, a collar of vapour shed down off it and a ring blown flat across the air.
        int launch = Stratosphere.LAUNCH;
        if (t >= launch && t < launch + 26) {
            float age = t - launch;
            Vec3 fist = UltArt.frame(base, facing, knock - .6, 0, held + .4);
            release(c, fist, UP, 2.4F, age, 1, phase);
            impact(c, fist, UP, 7, age, 1 - smooth(14, 26, age), seed);
            flash(c, fist, age, 3);
        }
        // The launch: a twisting trail from the fist to the foe, and a ring burst each time it passes eight more blocks.
        Vec3 fist = UltArt.frame(base, facing, knock, 0, held + .6);
        float trail = UltArt.window(t, launch, Stratosphere.HIT1 + 4, 1, 8);
        double risen = body.y - fist.y;
        if (trail > 0 && risen > .5) for (int s = 0; s < 2; s++)
            spiral(c, fist, UP, (float) risen, .3F, 1.1F, phase + s * PI, 6, .16F, trail);
        for (int i = 1; held + i * 8 < apex; i++) {
            double h = held + i * 8;
            float crossed = -1;
            for (int k = launch; k <= Stratosphere.APEX; k++)
                if (Stratosphere.foe(k, height, base, facing).y - base.y >= h) { crossed = k + Stratosphere.LAG; break; }
            if (crossed < 0 || t < crossed || t > crossed + 22) continue;
            float age = t - crossed, k = smooth(0, 14, age), f = 1 - smooth(6, 22, age);
            arc(c, UltArt.frame(base, facing, knock, 0, h + .6), UP, 1 + 3.2F * k, .3F * (1 - .5F * k), i * 1.3F + age * .05F, TWO_PI, f);
        }
        // The leap: a boom off the ground, and a column of vapour up after the flyer.
        int leap = Stratosphere.LEAP;
        Vec3 crouch = UltArt.frame(base, facing, knock - 1.6, 0, .1);
        if (t >= leap && t < leap + 26) {
            float age = t - leap;
            impact(c, crouch, UP, 6.5F, age, 1 - smooth(16, 26, age), seed + 2);
            flash(c, crouch.add(0, .6, 0), age, 2.5F);
        }
        float climb = UltArt.window(t, leap, Stratosphere.HIT1 + 6, 1, 10);
        double climbed = chest.distanceTo(crouch);
        if (climb > 0 && climbed > 1) {
            Vec3 way = chest.subtract(crouch).normalize();
            for (int s = 0; s < (minimal() ? 1 : 2); s++)
                spiral(c, crouch, way, (float) climbed, .5F, .25F, phase * 2 + s * PI, 5, .2F, climb * .8F);
            if (t < Stratosphere.HIT1 - 2) release(c, chest.add(0, 1, 0), UP, 1.2F, t - leap, climb * .7F, phase);
        }
        // Above the clouds: a boom at each blow, blown the way the foe is thrown.
        int flung = Stratosphere.FLUNG;
        airBlow(c, t - Stratosphere.HIT1, Stratosphere.foe(Stratosphere.HIT1, height, base, facing),
                Stratosphere.foe(Stratosphere.HIT1 + flung, height, base, facing), body, seed + 3, phase);
        airBlow(c, t - Stratosphere.HIT2, Stratosphere.foe(Stratosphere.HIT2, height, base, facing),
                Stratosphere.foe(Stratosphere.HIT2 + flung, height, base, facing), body, seed + 4, phase);
        // The catch: a ring round them both as the flyer turns over.
        float caught = UltArt.window(t, Stratosphere.CATCH, Stratosphere.DIVE + 2, 2, 4);
        if (caught > 0) arc(c, body, UP, 1.6F + .4F * smooth(Stratosphere.CATCH, Stratosphere.DIVE, t), .12F, phase * 2, TWO_PI, caught * .7F);
        // The dive: a cone of vapour shed back up the way they came, and the column they leave.
        int dive = Stratosphere.DIVE, landed = Stratosphere.IMPACT;
        if (t >= dive && t < landed + 2) {
            float f = UltArt.window(t, dive, landed + 2, 2, 3);
            release(c, body.add(0, -.8, 0), new Vec3(0, -1, 0), 1.4F + 1.2F * smooth(dive, landed, t), t - dive, f, phase);
            Vec3 top = Stratosphere.foe(dive, height, base, facing).add(0, 1, 0);
            double fallen = top.y - body.y;
            if (fallen > 1) for (int s = 0; s < (minimal() ? 1 : 2); s++)
                spiral(c, body, top.subtract(body).normalize(), (float) fallen, .9F, .3F, phase * 2 + s * PI, 6, .2F, f * .8F);
        }
        // The landing: fronts of mist across the ground, a ring of dust rolling out, spray thrown up.
        if (t >= landed) {
            float age = t - landed, f = fade(age, a.piece().ticks - landed, 0, 16);
            Vec3 crater = spot.add(0, .1, 0);
            impact(c, crater, UP, 9, age, f, seed);
            flash(c, crater.add(0, .5, 0), age, 4);
            if (c.soft()) for (int i = 0; i < (minimal() ? 4 : 10); i++) {
                float ang = i * TWO_PI / 10 + hash(seed, i);
                double d = 1 + 6 * (1 - Math.exp(-age / 6));
                c.cloud(crater.add(cos(ang) * d, .3 + age * .02, sin(ang) * d), 1.2F, .6F, 1.2F, i, ang, .45F * f, Shades.smoke(c, CONDENSATION, 0));
            }
            float spray = (1 - smooth(4, 20, age)) * f;
            if (spray > 0) for (int s = 0; s < (minimal() ? 1 : 3); s++)
                spiral(c, crater, UP, 4 + 10 * smooth(0, 10, age), 1.4F, .5F + 1.5F * smooth(0, 12, age), phase + s * TWO_PI / 3, 2, .3F, spray);
        }
    }

    /** One blow in the air ({@code age} since it landed): a boom along the throw, its collar and the streak behind. */
    private static void airBlow(Canvas c, float age, Vec3 from, Vec3 to, Vec3 body, int seed, float phase) {
        if (age < 0 || age > 30) return;
        Vec3 at = from.add(0, 1, 0), way = to.subtract(from);
        way = way.lengthSqr() < 1e-4 ? UP : way.normalize();
        float f = 1 - smooth(18, 30, age);
        impact(c, at, way, 5, age, f, seed);
        release(c, at, way, 1.6F, age, f, phase);
        flash(c, at, age, 3.2F);
        double gone = body.distanceTo(at);
        if (age < 20 && gone > .6) spiral(c, at, body.subtract(at).normalize(), (float) gone, .2F, .7F, phase * 3, 3, .14F, 1 - smooth(10, 20, age));
    }

    /** A blow's white flash, gone in a third of a second. */
    private static void flash(Canvas c, Vec3 at, float age, float size) {
        if (!c.glow()) return;
        float f = 1 - smooth(0, 7, age);
        if (f > 0) c.glow(at, size * f + .5F, CORE, .9F * f);
    }

    /**
     * Eye of the Storm, one second (re-sent each second; the second in the seed, -1 the break): a wall of wind wheeling
     * round the flyer at the scale's radius, spirals climbing it and curling sheets at three heights; the break throws
     * fronts out along the ground.
     */
    static void eye(Canvas c, Active a, float t) {
        if (UltArt.cut(c, a)) return;
        net.minecraft.world.entity.Entity body = a.bound(c);
        Vec3 feet = body != null ? body.getPosition(c.partial) : a.origin();
        int second = a.seed();
        float r = a.scale(), phase = c.time() * .35F;
        if (second < 0) {
            impact(c, feet.add(0, .2, 0), UP, r * 2.2F, t, 1, 9);
            return;
        }
        boolean last = second >= com.jayptucker.heroesevolved.flight.FlightUltimates.EyeOfTheStorm.TICKS / 20 - 1;
        float f = Math.clamp(t / 2 + (second > 0 ? .5F : 0), 0, 1) * (last ? 1 - smooth(10, 22, t) : Math.clamp((a.piece().ticks - t) / 2 + .3F, 0, 1));
        float grow = second == 0 ? smooth(0, 12, t) : 1;
        int walls = minimal() ? 3 : 6;
        for (int i = 0; i < walls; i++) {
            float start = phase * 1.3F + i * TWO_PI / walls;
            Vec3 at = feet.add(cos(start) * r * grow, 0, sin(start) * r * grow);
            spiral(c, at, UP, 5 * grow, .3F, .8F, phase * 2 + i, 2.5F, .2F, f);
        }
        for (int h = 0; h < 3; h++) arc(c, feet.add(0, .6 + h * 1.6, 0), UP, r * grow * (1 + h * .08F), .45F, phase * (1.4F + h * .3F) + h, 4.6F, f * .9F);
    }

    /** Airlift's vapour wings on a friend (bound; scale their height), and the updraft under their feet. */
    static void wings(Canvas c, Active a, float t) {
        net.minecraft.world.entity.Entity body = a.bound(c);
        if (body == null) return;
        Vec3 feet = body.getPosition(c.partial);
        float h = Math.max(.6F, a.scale()), life = a.piece().ticks, f = fade(t, life, 3, 6), phase = c.time() * .3F;
        float yaw = body instanceof net.minecraft.world.entity.LivingEntity l ? Mth.rotLerp(c.partial, l.yBodyRotO, l.yBodyRot) * DEG_TO_RAD : 0;
        Vec3 back = new Vec3(sin(yaw), 0, -cos(yaw)), right = new Vec3(-cos(yaw), 0, -sin(yaw));
        Vec3 shoulders = feet.add(0, h * .72, 0).add(back.scale(.2));
        for (int s = -1; s <= 1; s += 2) {
            Vec3 axis = right.scale(s).add(back.scale(.7)).add(0, .35, 0).normalize();
            arc(c, shoulders.add(right.scale(s * .3)), axis.cross(UP).normalize(), .9F, .22F, phase * .2F + (s > 0 ? 0 : PI), 2.2F, f);
        }
        spiral(c, feet.add(0, -1.2, 0), UP, 1.4F, .3F, .6F, phase * 2, 3, .1F, f * .7F);
    }

    /**
     * Endless Fall, the flier's half: a wake on the flier as they rise to wait by the sky breach; a wake on the falling
     * foe that grows with every faster fall, streaks rushing past it; the vapour cone round the flier as they dive in
     * after it on the last fall; and the landing: a ring of pressed air flattened on the ground, a flash. Origin the
     * foe's feet when it began, target the flier's start, scale the foe's height (plus {@code EndlessFall.UNHELD} for a
     * boss), seed its id; the paths are {@code EndlessFall}'s.
     */
    static void fallDive(Canvas c, Active a, float t) {
        if (c.solid()) return;
        boolean held = a.scale() < com.jayptucker.heroesevolved.combo.EndlessFall.UNHELD;
        float h = Math.max(.6F, held ? a.scale() : a.scale() - com.jayptucker.heroesevolved.combo.EndlessFall.UNHELD);
        int land = com.jayptucker.heroesevolved.combo.EndlessFall.LAND, dive = com.jayptucker.heroesevolved.combo.EndlessFall.DIVE;
        Vec3 feet = a.origin(), start = a.target();
        float life = a.piece().ticks, f = fade(t, life, 1, 8), time = c.time();
        int seed = a.seed() * 13 + 7;
        if (t < land) {
            // The flier's own wake along their path, on the body BodyCopies draws there (the server glides them along it).
            Vec3 now = com.jayptucker.heroesevolved.combo.EndlessFall.flier(feet, start, h, held, t),
                    next = com.jayptucker.heroesevolved.combo.EndlessFall.flier(feet, start, h, held, t + 1);
            Vec3 body = now.add(0, .9, 0);
            Vec3 v = next.subtract(now);
            if (v.lengthSqr() > .01) scriptedWake(c, body, v, time);
            if (t >= dive && v.lengthSqr() > .04) {
                Vec3 dir = v.normalize();
                vaporCone(c, body.add(dir.scale(.4)), dir, 1.1F, f * smooth(dive, dive + 1.5F, t), time, seed);
                streaks(c, body, dir, (float) v.length() * 3, .4F, 1.1F, .8F, -2.4F, time, seed + 3, 1, 1.2F);
            }
            // The foe's wake as it falls, stronger every time.
            if (held && t > com.jayptucker.heroesevolved.combo.EndlessFall.FIRST_FALL) {
                Vec3 at = com.jayptucker.heroesevolved.combo.EndlessFall.at(feet, h, t),
                        then = com.jayptucker.heroesevolved.combo.EndlessFall.at(feet, h, t + .5F);
                Vec3 fall = then.subtract(at).scale(2);
                if (fall.y < -.05 && fall.lengthSqr() < 16 && at.y > feet.y - .2) {
                    Vec3 mid = at.add(0, h * .5, 0);
                    scriptedWake(c, mid, fall, time);
                    streaks(c, mid, fall.normalize(), (float) fall.length() * 2.5F, .35F + h * .2F, .9F + h * .3F, h * .5F, -2.2F,
                            time, seed + 9, 1, 1);
                }
            }
            return;
        }
        // The landing.
        float age = t - land;
        impact(c, feet.add(0, .05, 0), UP, 4.6F, age, f, seed);
        if (c.glow() && age < 4) {
            float k = age / 4, r = 1.6F * (1 - k) + .3F;
            c.glow(feet.add(0, r, 0), r, CORE, f * (1 - k));
        }
    }

    /**
     * Earthfall, the flier's half ({@code combo/Earthfall}): the flier's wake across to the foe and up the climb, on the
     * body BodyCopies draws on the server's path; a vapor cone and streaks on the dive, the foe's own wake as it is driven
     * down; the impact on the ground. Origin the foe's feet, target where the flier started, seed the foe's id, scale the
     * foe's height (plus {@code UNHELD} for a boss).
     */
    static void earthfallDive(Canvas c, Active a, float t) {
        if (c.solid()) return;
        boolean held = a.scale() < com.jayptucker.heroesevolved.combo.Earthfall.UNHELD;
        float h = Math.max(.6F, held ? a.scale() : a.scale() - com.jayptucker.heroesevolved.combo.Earthfall.UNHELD);
        int land = com.jayptucker.heroesevolved.combo.Earthfall.LAND, dive = com.jayptucker.heroesevolved.combo.Earthfall.DIVE,
                grab = com.jayptucker.heroesevolved.combo.Earthfall.GRAB;
        Vec3 feet = a.origin(), start = a.target();
        float life = a.piece().ticks, f = fade(t, life, 1, 8), time = c.time();
        int seed = a.seed() * 13 + 9;
        if (t < land) {
            Vec3 now = com.jayptucker.heroesevolved.combo.Earthfall.flier(feet, start, h, held, t),
                    next = com.jayptucker.heroesevolved.combo.Earthfall.flier(feet, start, h, held, Math.min(land, t + 1));
            Vec3 body = now.add(0, .9, 0), v = next.subtract(now);
            if (v.lengthSqr() > .01) scriptedWake(c, body, v, time);
            // The grab: a ring where the hands close on it.
            if (t >= grab && t < grab + 5 && c.glow()) {
                float k = (t - grab) / 5;
                Vec3 at = (held ? com.jayptucker.heroesevolved.combo.Earthfall.foe(feet, t) : feet).add(0, h * .55, 0);
                Vec3 side = com.jayptucker.heroesevolved.combo.Earthfall.side(feet, start);
                c.ring(at.add(side.scale(.35)), side, .3F + .7F * k, .06F, 0, TWO_PI, CORE, (1 - k) * f);
            }
            if (t >= dive && v.lengthSqr() > .04) {
                Vec3 dir = v.normalize();
                float on = smooth(dive, dive + 1.5F, t);
                vaporCone(c, body.add(dir.scale(.5)), dir, 1.3F, f * on, time, seed);
                streaks(c, body, dir, (float) v.length() * 3, .45F, 1.3F, .9F, -2.6F, time, seed + 3, 1, 1.2F);
                if (held) {
                    Vec3 mid = com.jayptucker.heroesevolved.combo.Earthfall.foe(feet, t).add(0, h * .5, 0);
                    streaks(c, mid, dir, (float) v.length() * 2.5F, .35F + h * .2F, .9F + h * .3F, h * .5F, -2.2F, time, seed + 9, 1, 1);
                }
            }
            return;
        }
        // The landing: the flier's impact on the ground, and a flash.
        float age = t - land;
        impact(c, feet.add(0, .05, 0), UP, 4.4F, age, f, seed);
        if (c.glow() && age < 4) {
            float k = age / 4, r = 1.8F * (1 - k) + .3F;
            c.glow(feet.add(0, r, 0), r, CORE, f * (1 - k));
        }
    }

    // ------------------------------------------------------------------
    // December 2026: Windbreak, Cutback and Wind Shear (flight/Windbreak, flight/Cutback, flight/WindShear)
    // ------------------------------------------------------------------

    /**
     * Windbreak ({@code flight/Windbreak}): a curved sheet of compressed air wrapped round the flyer's front. It opens from
     * the hands held out in front ({@code Windbreak.spread}): first a hairline at each edge as it spreads, then folds of air
     * stacked up the sheet, running out across it from the middle and curling at its edges. Bound to the flyer, who it
     * follows; it faces the way it was raised (origin to target); scale its radius. Thinner when the camera is inside it.
     */
    static void windbreak(Canvas c, Active a, float t) {
        if (c.solid()) return;
        net.minecraft.world.entity.Entity body = a.bound(c);
        Vec3 feet = body != null ? body.getPosition(c.partial) : a.origin(), facing = a.facing();
        float life = a.piece().ticks, f = fade(t, life, 1, 6);
        if (f < .003F) return;
        float r = Math.max(.6F, a.scale()), spread = (float) Windbreak.spread(t), open = smooth(0, Windbreak.OPEN, t);
        Vec3 axis = Windbreak.axis(feet);
        float mid = (float) Math.atan2(facing.x, facing.z), time = c.time();
        float clear = .45F + .55F * smooth(1.2F, 3, (float) c.camera().distanceTo(axis.add(facing.scale(r))));
        float pivot = (float) FlightVisualGeometry.PIVOT_HEIGHT;
        float low = (float) Windbreak.LOW - pivot, high = (float) Windbreak.HIGH - pivot;
        // From the hands (about chest height, just ahead) out to the sheet's full height.
        float hands = 1.15F - pivot;
        int layers = minimal() ? 3 : 6;
        for (int i = 0; i < layers; i++) {
            float k = i / (float) (layers - 1);
            float h = lerp(open, hands, lerp(k, low + .25F, high - .3F));
            float sway = .06F * sin(time * .4F + i * 1.3F);
            float width = spread * (1 - .18F * abs(k - .5F) * 2);
            arc(c, axis.add(0, h, 0), UP, r + sway, .2F, mid - width, 2 * width, f * clear * (.75F + .25F * open));
        }
        // Air running out across it from the middle: short crests sliding to either edge.
        if (c.soft() && !minimal()) for (int i = 0; i < 6; i++) {
            float u = (time * .09F + i / 6F) % 1, side = i % 2 == 0 ? 1 : -1;
            float h = lerp(hash(i, 3), low + .4F, high - .5F);
            crest(c, axis.add(0, lerp(open, hands, h), 0), UP, r * 1.04F, .16F, mid + side * u * spread - .25F, .5F,
                    CONDENSATION, f * clear * .45F * sin(u * PI));
        }
        // The plan: a hairline at each edge while it spreads, gone once it has.
        if (c.glow() && t < Windbreak.OPEN + 3) {
            float g = (1 - smooth(Windbreak.OPEN, Windbreak.OPEN + 3, t)) * f * .7F;
            for (int s = -1; s <= 1; s += 2) {
                float ang = mid + s * spread;
                Vec3 edge = axis.add(sin(ang) * r, 0, cos(ang) * r);
                c.line(edge.add(0, lerp(open, hands, low), 0), edge.add(0, lerp(open, hands, high), 0), .035F, CORE, g, g);
            }
        }
    }

    /**
     * Cutback, one pass ({@code flight/Cutback}): a ring shed where the pass began, the twisting wake of the flyer along
     * the line as far as the body has flown, and a shock collar round the body while it flies, gone near the camera.
     * Bound to the flyer; origin where the pass began, target where it ends (both at the body's middle); scale the pass
     * (1 to 3). The pace is {@code Cutback.flown}.
     */
    static void cutback(Canvas c, Active a, float t) {
        if (c.solid()) return;
        Vec3 from = a.origin(), way = a.target().subtract(from);
        double length = way.length();
        if (length < .2) return;
        way = way.scale(1 / length);
        float life = a.piece().ticks, f = fade(t, life, .5F, 8);
        if (f < .003F) return;
        float ticks = (float) (length / Cutback.SPEED), pass = Math.max(1, a.scale());
        net.minecraft.world.entity.Entity body = a.bound(c);
        double flown = body != null
                ? Mth.clamp(FlightVisualGeometry.bodyCenter(body.getPosition(c.partial)).subtract(from).dot(way), 0, length)
                : Math.min(length, Cutback.flown(t));
        Vec3 head = from.add(way.scale(flown));
        float flying = 1 - smooth(ticks, ticks + 3, t), wake = 1 - smooth(ticks + 2, life, t), phase = pass * 2.1F;
        if (flown > .3) {
            float turns = (float) (flown / 5);
            spiral(c, from, way, (float) flown, .14F, .55F, phase - t * .3F, turns * TWO_PI, .11F, f * wake);
            if (!minimal()) spiral(c, from, way, (float) flown, .14F, .55F, phase + PI - t * .3F, turns * TWO_PI, .08F, f * wake * .7F);
        }
        // Shed where it began.
        float shed = smooth(0, 10, t);
        arc(c, from, way, .35F + 1.1F * shed, .1F * (1 - .5F * shed), phase, TWO_PI, f * (1 - smooth(4, 14, t)));
        // The collar round the body.
        float clear = smooth(.85F, 2.6F, (float) c.camera().distanceTo(head));
        if (flying > 0) {
            arc(c, head.add(way.scale(.45)), way, .62F, .13F, phase + t * .4F, TWO_PI, f * flying * clear);
            if (c.glow()) c.line(head.subtract(way.scale(Math.min(flown, 3.2))), head, .06F, CORE, 0, .55F * f * flying * clear);
        }
    }

    /**
     * Wind Shear ({@code flight/WindShear}). Seed 0, the plan: a hairline drawn out from the caster's visible hand along
     * the way while the hand sweeps, a ring where the way ends, both gone as it leaves. Seed 1, the crescent: a flat blade
     * of air bowed forward, leaving the visible hand and flying the way at {@code WindShear.front}, a lip of condensation
     * on its edge and a streak behind; it thins out at the end of its way. Bound to the caster; origin the hand, target
     * where the way ends.
     */
    static void shear(Canvas c, Active a, float t) {
        if (c.solid()) return;
        Vec3 from = a.origin(), way = a.target().subtract(from);
        float length = (float) way.length();
        if (length < .2F) return;
        way = way.scale(1 / length);
        net.minecraft.world.entity.Entity owner = a.bound(c);
        Vec3 hand = owner != null ? palm(c, owner, way) : from;
        if (a.seed() == 0) {
            float g = 1 - smooth(WindShear.RELEASE, WindShear.RELEASE + 2, t);
            if (g <= 0) return;
            float draw = smooth(0, WindShear.RELEASE, t);
            Vec3 tip = hand.add(way.scale(length * draw));
            if (c.glow()) c.line(hand, tip, .03F, CORE, .55F * g, .15F * g);
            if (c.soft()) c.line(hand, tip, .08F, VAPOR, .22F * g, .05F * g);
            arc(c, a.target(), way, .55F, .05F, t * .2F, TWO_PI, g * draw * .7F);
            return;
        }
        float arrive = length / (float) WindShear.SPEED, d = (float) Math.min(length, WindShear.front(t));
        float f = fade(t, a.piece().ticks, .3F, 6) * (1 - smooth(arrive, arrive + 4, t));
        if (f < .003F) return;
        // Out of the hand you see, onto the server's line over its first three blocks.
        Vec3 onLine = from.add(way.scale(d));
        Vec3 at = onLine.add(hand.add(way.scale(d)).subtract(onLine).scale(Math.max(0, 1 - d / 3)));
        Vec3 side = new Vec3(-way.z, 0, way.x);
        side = side.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : side.normalize();
        Vec3 normal = way.cross(side).normalize(), right = transverse(normal), up = normal.cross(right);
        float mid = (float) Math.atan2(way.dot(up), way.dot(right));
        float r = (float) WindShear.HALF_WIDTH * (.35F + .65F * smooth(0, 2, t));
        float clear = .4F + .6F * smooth(.9F, 2.4F, (float) c.camera().distanceTo(at));
        arc(c, at.subtract(way.scale(r)), normal, r, .22F, mid - 1.15F, 2.3F, f * clear);
        if (c.soft() && !minimal())
            crest(c, at.subtract(way.scale(r * .92F)), normal, r * .97F, .12F, mid - .95F, 1.9F, CONDENSATION, f * clear * .55F);
        if (c.glow()) {
            float back = Math.min(d, 3.5F);
            c.line(at.subtract(way.scale(back)), at, .05F, CORE, 0, .6F * f * clear);
            for (int s = -1; s <= 1; s += 2) {
                Vec3 tip = at.subtract(way.scale(r * .45F)).add(side.scale(s * r * .82F));
                c.line(tip.subtract(way.scale(back * .7F)), tip, .03F, CORE, 0, .35F * f * clear);
            }
        }
    }

    /**
     * Something cut, or turned on Windbreak's sheet: a white flash where, a ring on the plane across the way it went,
     * and chips of air thrown off along it. Origin where; target one block along the way; scale 2 for Cutback's throw.
     */
    static void struck(Canvas c, Active a, float t) {
        if (c.solid()) return;
        Vec3 at = a.origin(), way = a.target().subtract(at);
        way = way.lengthSqr() < 1e-4 ? UP : way.normalize();
        float big = a.scale() >= 2 ? 1.6F : 1, f = fade(t, a.piece().ticks, .5F, 8);
        if (f < .003F) return;
        flash(c, at, t, 1.3F * big);
        float p = smooth(0, 9, t);
        arc(c, at.add(way.scale(.1 + p * .45)), way, (.25F + p * 1.05F) * big, .075F * big, t * .2F + a.seed() % 7, TWO_PI, f * .9F);
        if (minimal()) return;
        Vec3 side = transverse(way), lift = way.cross(side);
        for (int i = 0; i < 6; i++) {
            float ang = (i + hash(a.seed(), i) * .6F) * TWO_PI / 6, go = p * (1 + hash(a.seed(), i + 6));
            Vec3 out = side.scale(cos(ang)).add(lift.scale(sin(ang)));
            Vec3 chip = at.add(way.scale(go * 1.2)).add(out.scale((.3F + go * 1.1F) * big));
            Vec3 tail = chip.subtract(way.scale(.3)).subtract(out.scale(.25));
            if (c.glow()) c.line(tail, chip, .045F, CORE, 0, .7F * f * (1 - p));
            else if (c.soft()) c.line(tail, chip, .09F, VAPOR, 0, .5F * f * (1 - p));
        }
    }

    /** The hand a cast leaves: in camera space for your own first-person view, else the drawn hand along the aim. */
    private static Vec3 palm(Canvas c, net.minecraft.world.entity.Entity owner, Vec3 aim) {
        Minecraft mc = Minecraft.getInstance();
        if (owner == mc.player && mc.options.getCameraType().isFirstPerson()) {
            Vec3 look = owner.getViewVector(c.partial), right = Vec3.directionFromRotation(0, owner.getViewYRot(c.partial) + 90);
            return c.camera().add(look.scale(.7)).add(right.scale(.38)).subtract(right.cross(look).scale(.35));
        }
        return owner instanceof net.minecraft.world.entity.LivingEntity body ? WindShear.hand(body, aim, c.partial) : owner.getEyePosition(c.partial);
    }
}

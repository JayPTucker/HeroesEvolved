package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.ClientBeats;
import com.jayptucker.heroesevolved.client.ClientBeats.Beat;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.config.ClientVisualSettings;
import com.jayptucker.heroesevolved.vibe.VibeGeometry;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.hash;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.mix;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.rgb;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.smooth;
import static com.jayptucker.heroesevolved.client.effects.setpiece.VibeArt.*;

/**
 * Vibe's beat, in {@link VibeArt}'s standing waves. Three colours, always meaning the same: <b>cobalt</b> is a beat that has been
 * found, <b>pale aqua</b> is a thing shaking, <b>apricot</b> is now (strike), and whatever is open. A ring closes on every body whose
 * beat is known and lands on it as it comes round ({@link ClientBeats}, the server's own sum), and the more often it has been
 * struck in time the more lobes both its rings have: three, four, then six, and six is open. Nothing here is jagged: strings
 * swing between points that never move, rings breathe, and what lies loose on a struck floor gathers on the lines that stay still.
 */
final class BeatArt {
    static final float[] COBALT = rgb(0x3A72FF), AQUA = rgb(0x9FF2EE), APRICOT = rgb(0xFFA552);
    private static final float[] EMBER = rgb(0x7A3A10), DEEP = rgb(0x0A1C4E), SAND = rgb(0xE9DFC0), LEAD = rgb(0x6C7A90);
    private static final Vec3 UP = new Vec3(0, 1, 0);
    /** How far off a beat's ring is still drawn, and from where it is drawn bolder so that it can still be read. */
    private static final double SEEN = 72, BOLDER = 9;

    private BeatArt() {}

    static boolean live() { return ClientBeats.any(); }

    static void drawLive(Canvas c) {
        if (c.solid()) return;
        double clock = ClientBeats.clock(c.partial());
        for (Beat b : ClientBeats.all())
            if (c.level.getEntity(b.entity) instanceof LivingEntity body && body.isAlive() && body.position().distanceToSqr(c.camera()) < SEEN * SEEN) beat(c, b, body, clock);
        stride(c);
    }

    static void draw(Canvas c, Active a, float t) {
        switch (a.piece()) {
            case VIBE_FOUND -> found(c, a, t);
            case VIBE_SHAKE -> shake(c, a, t);
            case VIBE_OPENED -> opened(c, a, t);
            case VIBE_FEEDBACK -> feedback(c, a, t);
            case VIBE_FEEDBACK_BEAT -> pulse(c, a, t);
            case VIBE_SILENCE -> silence(c, a, t);
            case VIBE_SLAM -> slam(c, a, t);
            case VIBE_BURST -> burst(c, a, t);
            case VIBE_WIDE -> wide(c, a, t);
            case VIBE_POINT -> point(c, a, t);
            case VIBE_QUICK -> quick(c, a, t);
            case VIBE_FIST -> fist(c, a, t);
            case VIBE_STUCK -> stuck(c, a, t);
            case VIBE_LATE -> late(c, a, t);
            case VIBE_HEARD -> heard(c, a, t);
            case VIBE_WIND -> wind(c, a, t);
            case VIBE_BRUSH -> brush(c, a, t);
            case VIBE_PLATE -> plate(c, a, t);
            case VIBE_HUMMING -> humming(c, a, t);
            case VIBE_RIFT_FLOOR -> riftFloor(c, a, t);
            case VIBE_RIFT_UP -> riftUp(c, a, t);
            default -> { }
        }
    }

    // ------------------------------------------------------------------ what everything here is drawn with

    /**
     * A standing ring in one of the three colours: {@link VibeArt#mode} at night, and by day a dark seam with the colour laid
     * over it solidly, since light added to a bright sky is not there to be seen.
     */
    private static void ring(Canvas c, Vec3 at, Vec3 normal, double r, int lobes, float depth, float time, float width, float alpha, float[] tint) {
        ring(c, at, normal, r, r, lobes, depth, time, width, alpha, tint);
    }
    private static void ring(Canvas c, Vec3 at, Vec3 normal, double rx, double ry, int lobes, float depth, float time, float width, float alpha, float[] tint) {
        if (alpha <= .005F || Math.max(rx, ry) < .01 || c.solid()) return;
        if (!c.soft()) { mode(c, at, normal, rx, ry, lobes, depth, time, width, alpha, tint); return; }
        Vec3 side = VibeGeometry.side(normal), up = side.cross(normal).normalize();
        Vec3[] points = loop(at, side, up, rx, ry, lobes, depth * Mth.cos(time * WAVE), minimal() ? Math.max(16, lobes * 4) : Math.max(28, lobes * 8));
        float k = alpha * near(c, at) * (.4F + .4F * c.daylight);
        c.ribbon(points, width * 2.3F, tint == APRICOT ? EMBER : DEEP, k, k);
        if (c.daylight > .3F) c.ribbon(points, width, tint, k, k);
    }
    /** How fast a standing wave swings, as {@link VibeArt}'s does. */
    private static final float WAVE = 1.25F;

    private static float ease(float k) { k = Mth.clamp(k, 0, 1); return 1 - (1 - k) * (1 - k) * (1 - k); }

    /** Rings running out on the plane that was struck, from a flash, each with one lobe more than the last. */
    private static void knock(Canvas c, Vec3 at, Vec3 normal, float t, float size, float[] tint, float time) {
        if (t < 0 || t > 16) return;
        for (int i = 0; i < (minimal() ? 1 : 3); i++) {
            float q = t - i * 1.8F;
            if (q <= 0) continue;
            ring(c, at.add(normal.scale(.06 + .05 * i)), normal, size * .95 * ease(q / 12), 3 + i + (i > 1 ? 1 : 0), .1F, time + i * 2, .034F * Mth.sqrt(size), (1 - q / 15) * (1 - .25F * i), i == 0 ? tint : COBALT);
        }
        if (!c.glow()) return;
        c.glow(at, .8F * size, tint, .5F * Math.max(0, 1 - t / 6) * near(c, at));
        c.glow(at, .34F * size, WHITE, Math.max(0, 1 - t / 3) * near(c, at));
    }

    /** Chips of whatever floor this is, knocked up along {@code normal} and falling back. */
    private static void chips(Canvas c, Active a, Vec3 at, Vec3 normal, float t, int n, float spread, double pace) {
        if (!c.solid() || t < 0 || t > 20 || minimal()) return;
        BlockState floor = c.level.getBlockState(BlockPos.containing(at.subtract(normal.scale(.3))));
        if (floor.isAir() || floor.getRenderShape() != RenderShape.MODEL) return;
        int seed = a.seed() * 31 + BlockPos.containing(at).hashCode();
        for (int i = 0; i < n; i++) {
            double angle = hash(seed, i) * Mth.TWO_PI, out = spread * (.35 + .65 * hash(seed, i + 40)), up = pace * (.6 + .8 * hash(seed, i + 80));
            double y = up * t - .045 * t * t;
            if (y < -.1) continue;
            Vec3 p = at.add(Math.cos(angle) * (out + .05 * t), y, Math.sin(angle) * (out + .05 * t));
            float s = (.07F + .08F * hash(seed, i + 120)) * (1 - smooth(14, 20, t));
            c.block(floor, p, s, s, s, t * .3F + i, t * .4F * (hash(seed, i + 7) - .5F), t * .35F);
        }
    }

    /**
     * What lies loose on a struck floor: grains scattered at {@code gather} 0, drawn up on the figure's still lines at 1, hopping
     * as it rings. Small flat squares of sand, so it is matter and not light.
     */
    private static void sand(Canvas c, Vec3 at, float size, int step, float gather, float hop, float time, float alpha) {
        if (!c.soft() || alpha <= .01F) return;
        float[] lines = nodal(step);
        int stride = minimal() ? 16 : 4, i = 0;
        for (int k = 0; k + 3 < lines.length; k += stride, i++) {
            float x = (lines[k] + lines[k + 2]) * .5F, z = (lines[k + 1] + lines[k + 3]) * .5F, rim = x * x + z * z;
            if (rim > 1) continue;
            float q = Mth.clamp(gather * 1.35F - .35F * hash(21, i), 0, 1);
            q = q * q * (3 - 2 * q);
            double gx = Mth.lerp(q, x + (hash(17, i) - .5F) * .5F, x + (hash(19, i) - .5F) * .03F) * size, gz = Mth.lerp(q, z + (hash(18, i) - .5F) * .5F, z + (hash(20, i) - .5F) * .03F) * size;
            double y = .025 + hop * Math.abs(Math.sin(time * .9 + i)) * hash(22, i), s = .028 + .03 * hash(23, i);
            float shown = alpha * (1 - smooth(.7F, 1, Mth.sqrt(rim)));
            Vec3 p = at.add(gx, y, gz);
            Vec3 one = p.add(-s, 0, -s), two = p.add(s, 0, -s), three = p.add(s, 0, s), four = p.add(-s, 0, s);
            c.tri(one, two, three, SAND, shown, shown, shown);
            c.tri(one, three, four, SAND, shown, shown, shown);
        }
    }

    private static Vec3 chest(Canvas c, LivingEntity body) { return body.getPosition(c.partial()).add(0, body.getBbHeight() * .55, 0); }
    private static Vec3 toEye(Canvas c, Vec3 at) { Vec3 n = c.camera().subtract(at); return n.lengthSqr() < 1e-6 ? UP : n.normalize(); }
    private static boolean mine(LivingEntity body) { return body == Minecraft.getInstance().player && Minecraft.getInstance().options.getCameraType().isFirstPerson(); }
    private static int lobes(Beat b) { return b.count <= 0 ? 3 : b.count >= b.need - 1 ? 6 : Math.min(5, 3 + b.count); }

    // ------------------------------------------------------------------ the beat

    /** The ring on a body whose beat is known. It lies where the blow should land, facing whoever looks, a little this side of it. */
    private static void beat(Canvas c, Beat b, LivingEntity body, double clock) {
        if (mine(body)) return;
        Vec3 chest = chest(c, body), n = toEye(c, chest);
        Vec3 at = chest.add(n.scale(Math.min(.35 + body.getBbWidth() * .4, chest.distanceTo(c.camera()) * .4)));
        boolean larger = ClientVisualSettings.BEAT_LARGER.get(), own = b.owner == Minecraft.getInstance().player.getId();
        double far = at.distanceTo(c.camera());
        float size = Mth.clamp(body.getBbHeight() / 1.9F, .55F, 3) * (larger ? 1.45F : 1), bold = (float) Math.max(1, far / BOLDER) * (larger ? 1.5F : 1);
        // A friend's beat is there to be used too, but it is quieter.
        float alpha = Mth.clamp((float) (clock - b.found) / 3, 0, 1) * (own ? 1 : .55F) * (float) (1 - Mth.clamp((far - SEEN * .8) / (SEEN * .2), 0, 1));
        float time = (float) (clock % 24000), r0 = .62F * size;
        double struck = clock - b.struck;
        float jolt = struck >= 0 && struck < 8 ? (float) (1 - struck / 8) : 0;
        if (b.open(clock)) {
            float left = (float) Mth.clamp(b.left(clock) / 10, 0, 1), just = (float) Mth.clamp((clock - b.opened) / 6, 0, 1);
            // Open: six lobes, wide, and apricot until it closes.
            ring(c, at, n, r0 * (1.75 - .55 * ease(just)), 6, .15F, time, .046F * size * bold, alpha * left, APRICOT);
            ring(c, at, n, r0 * .74, 6, .1F, time + 1.3F, .022F * size * bold, alpha * left * .6F, APRICOT);
            if (c.glow()) c.glow(at, r0 * 1.3F, APRICOT, .22F * alpha * left * near(c, at));
            return;
        }
        float k = b.phase(clock), off = (float) Math.abs(b.off(clock));
        float now = 1 - smooth(b.window * .72F, b.window * 1.02F, off), land = 1 - Mth.clamp(off / 3, 0, 1);
        int lobes = lobes(b);
        float[] tint = mix(mix(COBALT, AQUA, Mth.clamp(k * 1.25F, 0, 1)), APRICOT, now);
        // Where it lands: fixed, thin, and it answers a blow in time by swinging.
        ring(c, at, n, r0, lobes, .05F + .16F * jolt, time, .02F * size * bold * (1 + jolt), alpha * (.42F + .4F * Math.max(jolt, land)), now > .5F ? APRICOT : COBALT);
        // What closes on it. Just after it has landed it rests there a moment, going out, and the next one comes in from afar.
        boolean landed = b.off(clock) >= 0 && b.off(clock) < b.window;
        float r = landed ? r0 : r0 + (1 - k) * .95F * size;
        float shown = landed ? 1 - (float) b.off(clock) / b.window : Mth.clamp((k - .16F) * 3.2F, 0, 1);
        ring(c, at, n, r, lobes, .1F - .05F * now, time, (.033F + .024F * now) * size * bold, alpha * shown, now > .5F ? pick(tint) : tint);
        if (c.glow() && land > 0) c.glow(at, .95F * size, APRICOT, .4F * land * alpha * near(c, at));
    }
    /** Mostly apricot is apricot: its daytime edge is chosen by the colour itself. */
    private static float[] pick(float[] tint) { return tint[0] > .95F ? APRICOT : tint; }

    /**
     * The ring round their own running feet: it lands every {@link ClientBeats#STRIDE} ticks, and a jump as it does opens a door
     * ahead. Seen from outside it is round the feet; through their own eyes, where the feet can't be seen, it lies on the ground
     * where the door will open.
     */
    private static void stride(Canvas c) {
        float k = ClientBeats.stride(c.partial());
        var player = Minecraft.getInstance().player;
        if (k < 0 || player == null) return;
        Vec3 feet = player.getPosition(c.partial());
        if (Minecraft.getInstance().options.getCameraType().isFirstPerson()) {
            Vec3 way = player.getViewVector(c.partial()).multiply(1, 0, 1);
            if (way.lengthSqr() < 1e-4) return;
            Vec3 ahead = feet.add(way.normalize().scale(3.4));
            HitResult floor = c.level.clip(new ClipContext(ahead.add(0, 1.2, 0), ahead.subtract(0, 3, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, player));
            if (floor.getType() == HitResult.Type.MISS) return;
            feet = floor.getLocation();
        }
        float ticks = Math.min(k, 1 - k) * ClientBeats.STRIDE, now = 1 - smooth(2, 3.4F, ticks), time = (float) (ClientBeats.clock(c.partial()) % 24000);
        int lobes = Math.min(6, 3 + ClientBeats.strides());
        Vec3 at = feet.add(0, .05, 0);
        float[] tint = now > .5F ? APRICOT : mix(COBALT, AQUA, k);
        ring(c, at, UP, .5, lobes, .05F, time, .02F, .5F, now > .5F ? APRICOT : COBALT);
        ring(c, at, UP, k < .15F ? .5 : .5 + (1 - k) * .75, lobes, .09F, time, .03F + .02F * now, k < .15F ? 1 - k / .15F : Mth.clamp((k - .2F) * 3, 0, .9F), tint);
    }

    /** Felt: a ring opens out of them and stays where the next will land. */
    private static void found(Canvas c, Active a, float t) {
        if (c.solid()) return;
        LivingEntity body = a.bound(c) instanceof LivingEntity e ? e : null;
        Vec3 at = body == null ? a.origin() : chest(c, body), n = toEye(c, at);
        float size = Mth.clamp(a.scale() / 1.9F, .55F, 3), alpha = fade(t, 16, 1, 9), time = clock(a, t);
        at = at.add(n.scale(.4 * size));
        ring(c, at, n, .62 * size * ease(t / 7), 3, .22F * (1 - t / 16), time, .034F * size, alpha, COBALT);
        ring(c, at, n, 1.5 * size * ease(t / 13), 3, .12F, time + 1, .022F * size, alpha * .6F, COBALT);
        if (c.glow()) c.glow(at, .7F * size, COBALT, .5F * (1 - t / 16) * near(c, at));
    }

    /** Struck in time: rings on the plane of the blow, more of them and wider each time, and the figure its body rings in. */
    private static void shake(Canvas c, Active a, float t) {
        if (c.solid()) return;
        Vec3 n = a.target().subtract(a.origin());
        n = n.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : n.normalize();
        LivingEntity body = a.bound(c) instanceof LivingEntity e ? e : null;
        float wide = body == null ? .6F : body.getBbWidth(), count = a.scale(), size = (.75F + .16F * count) * Mth.clamp(wide / .6F, .7F, 2.6F);
        Vec3 at = (body == null ? a.origin() : chest(c, body)).subtract(n.scale(wide * .5 + .05));
        knock(c, at, n.reverse(), t, size, APRICOT, clock(a, t));
        if (c.glow()) figure(c, at.subtract(n.scale(.04)), n, size * (.55F + .3F * ease(t / 8)), Math.min(6, (int) count * 2), fade(t, 13, 0, 9) * .85F, t < 3 ? WHITE : AQUA, .026F);
    }

    /** Out of step with the world: one great apricot ring breaks off it, and two run the length of its body. */
    private static void opened(Canvas c, Active a, float t) {
        if (c.solid()) return;
        LivingEntity body = a.bound(c) instanceof LivingEntity e ? e : null;
        float h = Math.max(.6F, a.scale()), size = Mth.clamp(h / 1.9F, .55F, 3), wide = body == null ? .6F : body.getBbWidth(), time = clock(a, t);
        Vec3 feet = body == null ? a.origin().subtract(0, h * .5, 0) : body.getPosition(c.partial()), at = feet.add(0, h * .55, 0), n = toEye(c, at);
        Vec3 face = at.add(n.scale(.45 * size));
        ring(c, face, n, size * (.5 + 1.9 * ease(t / 15)), 6, .16F * (1 - t / 26), time, .06F * size * (1 - t / 34), fade(t, 20, 0, 13), APRICOT);
        ring(c, face, n, size * (.3 + 1.25 * ease((t - 2) / 14)), 6, .16F, time + 1.7F, .034F * size, t < 2 ? 0 : fade(t - 2, 16, 0, 11) * .8F, AQUA);
        for (int i = 0; i < 2; i++) {
            float q = ease((t - 1 - i * 3) / 13);
            if (t < 1 + i * 3) continue;
            ring(c, feet.add(0, h * (i == 0 ? q : 1 - q), 0), UP, wide * .75 + .15, 6, .14F, time + i, .03F * size, fade(t - 1 - i * 3, 15, 1, 6), i == 0 ? APRICOT : AQUA);
        }
        if (!c.glow()) return;
        c.glow(at, 1.5F * size * (1 - t / 34), APRICOT, .75F * Math.max(0, 1 - t / 10) * near(c, at));
        if (t < 3) c.glow(at, .8F * size, WHITE, (1 - t / 3) * near(c, at));
        fragments(c, a, at, n, t, 20, .9F * size);
    }

    // ------------------------------------------------------------------ Feedback

    /** Every band let go: they stand up off the arms round the whole body, and the first wave of it leaves along the ground. */
    private static void feedback(Canvas c, Active a, float t) {
        Vec3 feet = a.at(c), floor = feet.add(0, .06, 0);
        float time = clock(a, t), reach = a.scale();
        chips(c, a, a.origin(), UP, t, 26, 3.4F, .34);
        sand(c, floor, 5.5F, 5, smooth(0, 18, t), .3F * (1 - t / 30), time, fade(t, 30, 2, 12));
        if (c.solid()) return;
        for (int i = 0; i < (minimal() ? 1 : 3); i++) {
            float q = t - i * 2.5F;
            if (q > 0) ring(c, floor, UP, reach * ease(q / 24) * (1 - .12 * i), 12, .035F, time + i, .11F - .025F * i, (1 - q / 27) * (1 - .25F * i), i == 0 ? APRICOT : i == 1 ? AQUA : COBALT);
        }
        boolean own = a.bound(c) instanceof LivingEntity body && mine(body);
        for (int i = 0; i < 7 && !own; i++) {
            float q = ease((t - i * .7F) / 12);
            if (q <= 0) continue;
            ring(c, feet.add(0, .15 + .27 * i, 0), UP, .4 + (.5 + .16 * Math.abs(3 - i)) * q, 6, .1F, time + i * .9F, .03F, fade(t - i * .7F, 24, 1, 14), i % 2 == 0 ? APRICOT : AQUA);
        }
        if (!c.glow()) return;
        figure(c, floor.add(0, .02, 0), UP, 5.5F * ease(t / 8), 6, fade(t, 24, 0, 16) * .9F, t < 4 ? WHITE : APRICOT, .045F);
        if (!own) c.glow(feet.add(0, 1.1, 0), 2.4F * (1 - t / 30), APRICOT, .7F * Math.max(0, 1 - t / 12));
    }

    /** Its beat, once a second for as long as it is held: one ring out along the ground to as far as it is felt. */
    private static void pulse(Canvas c, Active a, float t) {
        if (c.solid()) return;
        Vec3 feet = a.at(c), floor = feet.add(0, .06, 0);
        float time = clock(a, t), q = ease(t / 18);
        ring(c, floor, UP, .4 + a.scale() * q, 9, .04F, time, .075F * (1 - .5F * q), fade(t, 20, 1, 12) * .8F, t < 5 ? APRICOT : AQUA);
        ring(c, floor, UP, .4 + a.scale() * .55 * q, 6, .05F, time + 1, .04F, fade(t, 16, 1, 10) * .5F, COBALT);
        figure(c, floor.add(0, .02, 0), UP, 2.6F, 4, fade(t, 14, 0, 11) * .6F, APRICOT, .03F);
    }

    /** What it costs: every ring runs back in and goes flat, one lobe at a time, until there is a line, and then there isn't. */
    private static void silence(Canvas c, Active a, float t) {
        if (c.solid()) return;
        Vec3 feet = a.at(c), chest = feet.add(0, 1.15, 0);
        boolean own = a.bound(c) instanceof LivingEntity body && mine(body);
        float time = clock(a, t) * .6F;
        for (int i = 0; i < 3; i++) {
            float q = Mth.clamp((t - i * 2) / 16, 0, 1);
            int lobes = Math.max(1, Math.round(Mth.lerp(q, 6, 1)));
            ring(c, feet.add(0, .06 + (own ? 0 : 1.05 * q), 0), UP, (4 - i) * (1 - q) * (1 - q) + .28, lobes, .12F * (1 - q), time + i, .05F * (1 - .5F * q), fade(t, 26, 1, 8) * (1 - .2F * i), q > .5F ? LEAD : COBALT);
        }
        if (own || t < 15) return;
        // The flat line.
        Vec3 n = toEye(c, chest), side = VibeGeometry.side(n);
        float q = fade(t - 15, 11, 1, 5), half = .75F * (1 - smooth(20, 26, t));
        Vec3 at = chest.add(n.scale(.5));
        if (c.soft()) c.line(at.subtract(side.scale(half)), at.add(side.scale(half)), .05F, DEEP, q * .6F, q * .6F);
        else c.line(at.subtract(side.scale(half)), at.add(side.scale(half)), .024F, LEAD, q, q);
    }

    // ------------------------------------------------------------------ Vibe Blast's other presses

    /** Straight down: a string from either palm to the ground, and what it does there, for as far as it reaches. */
    private static void slam(Canvas c, Active a, float t) {
        Vec3 ground = a.origin().add(0, .06, 0), feet = a.target();
        float falls = Math.max(1, (float) feet.distanceTo(a.origin()) / 4), e = t - falls, time = clock(a, t);
        chips(c, a, a.origin(), UP, e, 22, a.scale() * .6F, .24);
        if (c.solid()) return;
        if (a.bound(c) instanceof LivingEntity body && t < 11) {
            Vec3 look = body.getViewVector(c.partial()).multiply(1, 0, 1), side = VibeGeometry.side(look.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : look.normalize());
            Vec3 from = body.getPosition(c.partial()).add(0, .75, 0);
            for (int s = -1; s <= 1; s += 2) {
                Vec3 palm = mine(body) ? from.add(side.scale(.45 * s)) : from.add(side.scale(.42 * s)), foot = new Vec3(ground.x + side.x * .55 * s, ground.y, ground.z + side.z * .55 * s);
                float alpha = fade(t, 11, 0, 7);
                if (c.glow()) string(c, palm, foot, Math.max(2, (int) Math.round(palm.distanceTo(foot) / .8)), .11F, time, .045F, alpha, AQUA, Mth.clamp(t / falls, 0, 1));
                if (c.glow()) c.glow(palm, .3F, COBALT, alpha * .6F * near(c, palm));
            }
        }
        if (e < 0) return;
        for (int i = 0; i < (minimal() ? 1 : 3); i++) {
            float q = e - i * 2;
            if (q > 0) ring(c, ground, UP, a.scale() * (1.05 - .12 * i) * ease(q / 12), 6, .06F, time + i * 1.6F, .065F - .012F * i, Math.max(0, 1 - q / 16) * (1 - .2F * i), i == 0 ? AQUA : COBALT);
        }
        if (c.glow() && e < 5) c.glow(ground, 1.5F * (1 - e / 5), WHITE, .7F * (1 - e / 5) * near(c, ground));
    }

    /** Off the shoulder at a run: a stack of rings thrown the length of it, each a little behind the last. */
    private static void burst(Canvas c, Active a, float t) {
        if (c.solid()) return;
        Vec3 from = a.origin(), line = a.target().subtract(from), way = facing(a);
        double length = Math.max(1, line.length());
        float time = clock(a, t), size = a.scale();
        for (int i = 0; i < 4; i++) {
            float s = (t + .6F - i * .8F) / 3.4F;
            if (s <= 0) continue;
            float gone = Math.max(0, s - 1), k = Math.min(1, s);
            Vec3 at = from.add(way.scale(length * k + gone * .5));
            float shown = (1 - .22F * i) * Math.max(0, 1 - gone / 2.2F) * smooth(.6F, 2.2F, (float) at.distanceTo(c.camera()));
            ring(c, at, way, size * (.28 + .5 * k + .22 * gone), 3 + (i & 1), .15F, time + i, .055F - .009F * i, shown, i == 0 ? AQUA : COBALT);
        }
        if (c.glow() && t < 5) c.glow(from, .5F * (1 - t / 5), WHITE, .6F * (1 - t / 5) * near(c, from));
    }

    /** Both palms, low: one ring off either hand, meeting, and a floor that rings under everyone it catches. */
    private static void wide(Canvas c, Active a, float t) {
        Vec3 from = a.origin(), way = facing(a), side = VibeGeometry.side(way);
        Vec3 floor = new Vec3(from.x, a.at(c).y + .06, from.z);
        if (a.bound(c) == null) floor = from.subtract(0, .45, 0);
        float time = clock(a, t), r = a.scale(), e = t - 2;
        sand(c, floor, r * .95F, 3, smooth(2, 15, t), .22F * (1 - t / 22), time, fade(t, 22, 3, 9));
        if (c.solid()) return;
        for (int s = -1; s <= 1; s += 2) {
            Vec3 hand = from.add(side.scale(.55 * s)).add(way.scale(.35));
            if (t < 8) ring(c, hand, UP, .2 + .6 * ease(t / 8), 3, .15F, time, .035F, fade(t, 8, 0, 5) * near(c, hand), AQUA);
        }
        for (int i = 0; i < (minimal() ? 1 : 3); i++) {
            float q = e - i * 2.2F;
            if (q > 0) ring(c, floor, UP, r * ease(q / 13), 6, .05F, time + i * 1.3F, .07F - .014F * i, Math.max(0, 1 - q / 18) * (1 - .22F * i), i == 0 ? AQUA : COBALT);
        }
        figure(c, floor.add(0, .02, 0), UP, r * .95F, 3, fade(t - 3, 17, 3, 9) * .6F, AQUA, .035F);
    }

    /** A palm laid flat: rings close into it, then all of it goes in at once. */
    private static void point(Canvas c, Active a, float t) {
        if (c.solid()) return;
        Vec3 way = facing(a), at = a.target().subtract(way.scale(.35));
        float time = clock(a, t);
        if (t < 3) for (int i = 0; i < 3; i++) ring(c, at.subtract(way.scale(.12 * i)), way, .16 + (.55 + .2 * i) * (1 - t / 3), 6, .08F, time + i, .03F, .9F - .2F * i, i == 0 ? APRICOT : COBALT);
        knock(c, at, way.reverse(), t - 2, 1.35F, APRICOT, time);
        if (t > 2) for (int i = 0; i < 2; i++) ring(c, a.target().add(way.scale((t - 2) * (.32 + .12 * i))), way, .4 + .14 * (t - 2), 4 + i, .14F, time + i, .04F, Math.max(0, 1 - (t - 2) / 9) * .8F, i == 0 ? AQUA : COBALT);
    }

    // ------------------------------------------------------------------ quick doors

    /** A tear for one body: it is open in two ticks, apricot at the lip because it has just been used, and shut behind them. */
    private static void quick(Canvas c, Active a, float t) {
        if (c.solid()) return;
        Vec3 way = facing(a), at = a.origin();
        boolean flat = Math.abs(way.y) > .6;
        float open = ease(t / 3) * (1 - smooth(8, 13, t)), alpha = fade(t, 14, 1, 3) * smooth(.35F, 1.2F, (float) at.distanceTo(c.camera())), time = clock(a, t);
        double w = (flat ? .85 : .62) * a.scale(), h = (flat ? .85 : 1.08) * a.scale();
        iris(c, at, way, w, h, open, alpha, time, false, 0);
        float hot = Math.max(0, 1 - t / 8);
        ring(c, at.add(way.scale(.03)), way, w * (1.06 + .5 * ease(t / 9)) * open, h * (1.06 + .4 * ease(t / 9)) * open, 6, .06F, time, .036F, alpha * hot, APRICOT);
        if (c.glow() && t > 9) c.glow(at, .5F * a.scale() * (1 - (t - 9) / 5), WHITE, .7F * (1 - (t - 9) / 5) * near(c, at));
    }

    /** A blow gone in at one small door and out at another, behind the head it was thrown from. */
    private static void fist(Canvas c, Active a, float t) {
        if (c.solid()) return;
        Vec3 in = a.origin(), out = a.target(), way = facing(a);
        // Out behind them, heading for the back of their head.
        LivingEntity body = a.bound(c) instanceof LivingEntity e ? e : null;
        Vec3 home = body == null ? way.reverse() : body.getEyePosition(c.partial()).subtract(out);
        home = home.lengthSqr() < 1e-4 ? way.reverse() : home.normalize();
        float time = clock(a, t), open = ease(t / 2.5F) * (1 - smooth(10, 16, t)), alpha = fade(t, 18, 1, 4);
        iris(c, in, way, .36, .4, open, alpha * smooth(.3F, 1, (float) in.distanceTo(c.camera())), time, false, 0);
        iris(c, out, home, .36, .4, open, alpha, time + 9, false, 0);
        ring(c, out.add(home.scale(.04)), home, .42 + .4 * ease((t - 2) / 7), 6, .1F, time, .034F, t < 2 ? 0 : Math.max(0, 1 - (t - 2) / 8), APRICOT);
        if (body == null || t < 2) return;
        Vec3 head = body.getEyePosition(c.partial()).subtract(home.scale(body.getBbWidth() * .4));
        if (a.scale() >= 1.5F && c.glow()) { float k = Mth.clamp((t - 2) / 2, 0, 1), left = Math.max(0, 1 - (t - 2) / 6); c.line(out, out.lerp(head, k), .05F, WHITE, left * .2F, left); }
        knock(c, head, home.reverse(), t - 3.5F, .7F, AQUA, time);
    }

    /** Half of somebody in a door that has shut: it grips them where it closed, and shivers. */
    private static void stuck(Canvas c, Active a, float t) {
        if (c.solid()) return;
        LivingEntity body = a.bound(c) instanceof LivingEntity e ? e : null;
        boolean near = a.scale() < 1.5F;
        Vec3 way = facing(a), at = near && body != null ? body.getPosition(c.partial()).add(0, body.getBbHeight() * .5, 0) : a.origin();
        float w = body == null ? .6F : body.getBbWidth(), h = body == null ? 1.8F : body.getBbHeight(), alpha = fade(t, 60, 2, 8), time = clock(a, t);
        float grip = 1.35F - .35F * ease(t / 4) + .05F * Mth.sin(t * 2.6F) * smooth(0, 6, t);
        ring(c, at, way, (w * .62 + .12) * grip, (h * .56 + .08) * grip, 6, .045F, time * 1.4F, .045F, alpha, t < 8 ? APRICOT : COBALT);
        ring(c, at, way, (w * .62 + .3) * grip, (h * .56 + .24) * grip, 6, .06F, time + 2, .022F, alpha * .5F, COBALT);
        if (c.glow() && t < 5) c.glow(at, h * .7F * (1 - t / 5), WHITE, .6F * (1 - t / 5) * near(c, at));
    }

    // ------------------------------------------------------------------ what they read

    /** A blow that hasn't landed yet, hanging where it will: a ring closing on the spot in the time that is left. */
    private static void late(Canvas c, Active a, float t) {
        if (c.solid()) return;
        Vec3 from = a.origin(), at = a.target(), way = facing(a);
        float wait = Math.max(2, a.scale()), k = Mth.clamp(t / wait, 0, 1), alpha = fade(t, 14, 1, 2), time = clock(a, t);
        float close = smooth(.5F, 1.6F, (float) at.distanceTo(c.camera()));
        ring(c, at, way, .3, 6, .06F, time, .02F, alpha * .5F * close, APRICOT);
        ring(c, at, way, .3 + 1.1 * (1 - k), k < .5F ? 3 : 6, .1F, time, .035F, alpha * close, k > .7F ? APRICOT : mix(COBALT, AQUA, k));
        if (c.glow()) string(c, from, at, Math.max(3, (int) Math.round(from.distanceTo(at) / .7)), .07F, time, .02F, alpha * .55F * close, AQUA, 1);
    }

    /**
     * A beat heard through a wall, for whoever listens. Brought up close along the line of sight, at the size it would look,
     * so that no wall is in front of it: a small ring that beats at the speed its heart does.
     */
    private static void heard(Canvas c, Active a, float t) {
        if (c.solid()) return;
        float period = Math.abs(a.scale() - 40);
        boolean friend = a.scale() < 40;
        LivingEntity body = a.bound(c) instanceof LivingEntity e ? e : null;
        Vec3 real = body == null ? a.origin() : chest(c, body), to = real.subtract(c.camera());
        double far = to.length();
        if (far < 1.2) return;
        double shrink = 1 / far, r = Math.max(.02, .5 * shrink);
        Vec3 n = to.normalize(), at = c.camera().add(n);
        float beat = (float) (ClientBeats.clock(c.partial()) % Math.max(4, period)) / Math.max(4, period), alpha = fade(t, 14, 2, 4), time = clock(a, t);
        float[] tint = friend ? AQUA : COBALT;
        float width = (float) Math.max(.0022, .03 * shrink);
        ring(c, at, n, r, 3, .08F, time, width, alpha * .75F, tint);
        ring(c, at, n, r * (1 + 1.6 * beat), 3, .12F, time, width * .8F, alpha * (1 - beat), beat < .2F ? APRICOT : tint);
        if (c.glow()) c.glow(at, (float) r * 1.2F, tint, alpha * .35F * (1 - beat));
    }

    /** A door that was opened here once: only the draught of it, its outline going round, and a ring drawn in to where it was. */
    private static void wind(Canvas c, Active a, float t) {
        t -= a.seed();
        if (t < 0 || c.solid()) return;
        Vec3 way = facing(a), at = a.origin();
        float alpha = fade(t, VibeGeometry.MARKER_TICKS - Math.min(VibeGeometry.MARKER_TICKS - 20, a.seed()), 8, 20) * .7F, time = clock(a, t);
        VibeArt.outline(c, at, way, 1, alpha, time * 2.4F, 1, COBALT);
        for (int i = 0; i < 2; i++) {
            float k = (t / 34 + i * .5F) % 1;
            ring(c, at, way, VibeGeometry.PORTAL_WIDTH * (1 - .85 * k), VibeGeometry.PORTAL_HEIGHT * (1 - .85 * k), 3, .06F, time, .018F, alpha * .7F * Mth.sin(k * Mth.PI), COBALT);
        }
    }

    /** A hand trailed past them: one thread, and it knows them. */
    private static void brush(Canvas c, Active a, float t) {
        if (c.solid() || !(a.bound(c) instanceof LivingEntity owner)) return;
        Vec3 at = a.target(), way = at.subtract(a.origin());
        if (way.lengthSqr() < 1e-4) return;
        way = way.normalize();
        Vec3 hand = VibeArt.hand(c, a, false);
        float alpha = fade(t, 14, 1, 8), time = clock(a, t);
        if (c.glow()) string(c, hand, at, Math.max(2, (int) Math.round(hand.distanceTo(at) / .6)), .06F, time, .022F, alpha * (mine(owner) ? .5F : .9F), COBALT, smooth(0, 3, t));
        ring(c, at, way, .2 + .4 * ease(t / 9), 3, .16F, time, .028F, alpha, COBALT);
    }

    // ------------------------------------------------------------------ what stays

    /** The figure a struck floor holds: what is loose on it draws up on the lines that stay still, and stays there. */
    private static void plate(Canvas c, Active a, float t) {
        float life = Math.max(20, a.seed()), alpha = fade(t, life, 2, 14), time = clock(a, t), ring = Math.max(0, 1 - t / 16);
        Vec3 at = a.origin().add(0, .03, 0);
        sand(c, at, a.scale(), 3, smooth(0, 18, t), .28F * ring + .03F, time, alpha);
        if (c.solid()) return;
        figure(c, at.add(0, .02, 0), UP, a.scale(), 3, alpha * (.3F + .55F * ring), ring > .5F ? AQUA : COBALT, .035F);
        ring(c, at, UP, a.scale() * .98, 9, .02F, time, .035F, alpha * .6F, COBALT);
    }

    /** A wave left standing in the air: it goes on ringing after they have gone. */
    private static void humming(Canvas c, Active a, float t) {
        if (c.solid()) return;
        Vec3 from = a.origin(), to = a.target();
        float life = Math.max(20, a.seed()), alpha = fade(t, life, 4, 16), time = clock(a, t);
        double length = from.distanceTo(to);
        int loops = Math.max(2, (int) Math.round(length / 1.1));
        float beat = .5F + .5F * Mth.cos(t * Mth.TWO_PI / 20);
        if (c.glow()) string(c, from, to, loops, .2F + .06F * beat, time, .042F, alpha, mix(COBALT, AQUA, beat), smooth(0, 5, t));
        else {
            // The dark side of it by day: two plain threads the wave swings between.
            Vec3 lift = new Vec3(0, .12, 0);
            for (int s = -1; s <= 1; s += 2) c.line(from.add(lift.scale(s)), to.add(lift.scale(s)), .03F, DEEP, alpha * .3F * c.daylight, alpha * .3F * c.daylight);
        }
        Vec3 way = to.subtract(from).normalize();
        for (Vec3 end : new Vec3[]{from, to}) ring(c, end, way, .16 + .04 * beat, 4, .12F, time, .028F, alpha * near(c, end), COBALT);
    }

    // ------------------------------------------------------------------ Rift Fall

    /** The floor of it, held open: a pit that anyone may walk into, and the door they come out of up in the sky. */
    private static void riftFloor(Canvas c, Active a, float t) {
        float life = Math.max(20, a.seed()), r = a.scale(), time = clock(a, t), open = ease(t / 6) * (1 - smooth(life - 8, life, t)), alpha = fade(t, life, 2, 4);
        Vec3 floor = a.origin().add(0, .07, 0), sky = a.target();
        if (c.solid()) return;
        iris(c, floor, UP, r, r, open, alpha, time, false, 0);
        iris(c, sky, UP.reverse(), r, r, open, alpha, time + 11, false, 0);
        // Rings going down inside it, so that it reads as a hole and not as a plate.
        for (int i = 0; i < 3; i++) {
            float k = 1 - (t * .025F + i / 3F) % 1;
            ring(c, floor.subtract(0, .02, 0), UP, r * .92 * k * open, 6, .05F, time + i, .03F, alpha * .6F * k, COBALT);
        }
        ring(c, floor.add(0, .02, 0), UP, r * 1.04 * open, 6, .05F, time, .05F, alpha * .85F, APRICOT);
        if (c.glow()) c.line(floor, sky, .03F, AQUA, alpha * .16F, alpha * .3F);
    }

    /** Turned over: the ground is the door they come out of, upward. */
    private static void riftUp(Canvas c, Active a, float t) {
        float r = a.scale(), time = clock(a, t);
        Vec3 floor = a.origin().add(0, .07, 0);
        chips(c, a, a.origin(), UP, t, 24, r, .42);
        if (c.solid()) return;
        iris(c, floor, UP, r, r, ease(t / 3) * (1 - smooth(16, 26, t)), fade(t, 28, 1, 6), time, false, 0);
        for (int i = 0; i < (minimal() ? 2 : 4); i++) {
            float q = t - i * 1.6F;
            if (q <= 0 || q > 18) continue;
            ring(c, floor.add(0, 7 * ease(q / 16), 0), UP, r * (.95 - .13 * i) * (1 - .35 * q / 18), 6 - (i & 1), .1F, time + i, .06F - .01F * i, (1 - q / 18) * (1 - .15F * i), i == 0 ? APRICOT : i == 1 ? AQUA : COBALT);
        }
    }
}

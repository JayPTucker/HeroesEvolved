package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.combat.BossLocks;
import com.jayptucker.heroesevolved.wither.HungerHeart;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.wither.RiftWitherEntity;
import com.jayptucker.heroesevolved.wither.WitherGeometry;
import com.jayptucker.heroesevolved.wither.WitherGeometry.Move;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import java.util.List;
import java.util.Set;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static net.minecraft.util.Mth.*;

/**
 * The Wither: a broken cage around a hungry star. Every drawing speaks in four things: the breach (a torn, jagged rim
 * of mint and white round violet-black depth that recedes behind it), bone (pale spires and plates, lit and solid), the
 * star's light (mint, then violet, then ember as the phases turn) and soot (cracks and scorch, drawn dark). Every
 * warning fills over exactly its move's windup and has the shape the server will hit; none of it is particles.
 */
final class WitherArt {
    private static final Vec3 UP = new Vec3(0, 1, 0);
    private static final float[] MINT = rgb(0x6EE9CF), WHITE = rgb(0xE8FFF4), VIOLET = rgb(0xA18AE4), DEEP = rgb(0x2C1E5C),
            DARK = rgb(0x05060D), EMBER = rgb(0xFF947F), BONE = rgb(0xD9D0B4), CHAR = rgb(0x1E1A19), ASH = rgb(0x6F706A),
            PLATE = rgb(0x8C877C);
    private static final Set<Piece> CANCEL = Set.of(Piece.WITHER_CANCEL, Piece.WITHER_BACKFIRE, Piece.WITHER_PHASE, Piece.WITHER_DEATH);
    private WitherArt() {}

    private static float[] tint(int phase) { return phase >= 3 ? EMBER : phase == 2 ? VIOLET : MINT; }
    private static int phaseOf(Active a, Canvas c) { return a.bound(c) instanceof RiftWitherEntity b ? b.phase() : 1; }

    static void draw(Canvas c, Active a, float t) {
        float alpha = Math.min(smooth(0, 2, t), 1 - smooth(a.piece().ticks - 4, a.piece().ticks, t));
        switch (a.piece()) {
            case WITHER_BREACH -> gate(c, a.origin(), normal(a), WitherGeometry.GATE_W, WitherGeometry.GATE_H, 1, alpha, c.time(), 7);
            case WITHER_FORM -> form(c, a, t);
            case WITHER_TEAR -> {
                float[] g = WitherGeometry.arrivalGateSize(t);
                gate(c, a.origin(), normal(a), g[0], g[1], g[2], 1 - smooth(WitherGeometry.ARRIVAL_SHUT, WitherGeometry.ARRIVAL_SHUT + 4, t), c.time(), 3);
                if (t > WitherGeometry.ARRIVAL_SHUT - 8 && t < WitherGeometry.ARRIVAL_SHUT + 12) slamFlash(c, a.origin(), normal(a), t - (WitherGeometry.ARRIVAL_SHUT - 4), 3);
            }
            case WITHER_OPEN -> open(c, a, t);
            case WITHER_AURA -> aura(c, a, alpha);
            case WITHER_WARNING -> warning(c, a, t);
            case WITHER_HEAD_WARN -> {
                if (SetPieceClient.superseded(a, CANCEL, c.level.getGameTime()) || t > WitherGeometry.HEAD_WINDUP) return;
                float p = clamp(t / WitherGeometry.HEAD_WINDUP, 0, 1), in = smooth(0, 2, t);
                if (c.glow()) {
                    glowStar(c, a.origin(), .18F + .4F * p, MINT, in);
                    c.line(a.origin(), a.target(), .02F, MINT, in * .5F, in * .2F);
                    target(c, a.target(), WitherGeometry.SKULL_RADIUS, p, MINT, in);
                }
            }
            case WITHER_MUZZLE -> {
                if (!c.glow()) return;
                float fade = 1 - smooth(0, 12, t);
                Vec3 dir = a.target().subtract(a.origin()).normalize();
                glowStar(c, a.origin(), (.35F + t * .07F) * fade, WHITE, fade);
                for (int i = 0; i < 3; i++) c.ring(a.origin().add(dir.scale(.3 + i * .35 + t * .08)), dir, .25F + i * .18F + t * .05F, .05F, 0, TWO_PI, MINT, fade * (1 - i * .25F));
            }
            case WITHER_FIRE -> fire(c, a, t);
            case WITHER_WAKE -> {
                Vec3 dir = a.target().subtract(a.origin());
                if (dir.lengthSqr() < 1e-4) return;
                Vec3 side = dir.normalize().cross(UP);
                float[] tint = tint(phaseOf(a, c));
                float fade = 1 - smooth(4, 18, t);
                if (c.glow()) for (int s : new int[]{-1, 1}) {
                    Vec3 o = side.scale(s * 2.6);
                    c.line(a.origin().add(o), a.target().add(o), .45F, tint, 0, fade * .25F);
                    c.line(a.origin().add(o), a.target().add(o), .08F, WHITE, 0, fade * .7F);
                }
                if (c.soft()) for (int i = 0; i < 3; i++) {
                    Vec3 at = a.origin().lerp(a.target(), i / 3D);
                    Vec3 ground = new Vec3(at.x, WitherGeometry.floor().y + .4 + t * .04, at.z);
                    c.cloud(ground.add(side.scale((i - 1) * 2.2)), .9F + t * .07F, .45F + t * .03F, .9F + t * .07F, i + a.seed(), t * .03F, fade * .45F, Shades.smoke(c, ASH, 0));
                }
            }
            case WITHER_ARC -> arc(c, a, t);
            case WITHER_PULSE -> pulse(c, a, t);
            case WITHER_IMPACT -> impact(c, a, t);
            case WITHER_NOVA -> nova(c, a, t);
            case WITHER_BACKFIRE -> {
                float fade = 1 - smooth(14, 36, t);
                Vec3 core = a.bound(c) instanceof RiftWitherEntity b ? b.core() : a.target();
                if (c.glow()) {
                    for (int i = 0; i < 3; i++) c.bolt(a.origin(), core, (int) (t / 2) * 7 + i * 31, 1.1F, .18F * fade, i == 0 ? WHITE : MINT, fade);
                    glowStar(c, core, 1.6F * fade + .4F, WHITE, fade);
                    for (int i = 0; i < 3; i++) c.ring(a.origin(), UP, .8F + t * (.35F + i * .12F), .1F, 0, TWO_PI, i == 0 ? WHITE : MINT, fade * (1 - i * .3F));
                }
                if (c.solid()) for (int i = 0; i < 8; i++) {
                    float h1 = hash(i, 31), h2 = hash(i, 47), fly = Math.min(t, 24);
                    Vec3 at = a.origin().add((h1 - .5) * fly * .5, fly * .25 - fly * fly * .012, (h2 - .5) * fly * .5);
                    c.shard(at, at.add((h2 - .5) * .5, .55, (h1 - .5) * .5), .14F, 4, t * .2F, rgb(0x3B3346), 1);
                }
            }
            case WITHER_PHASE -> phase(c, a, t);
            case WITHER_CRACK -> {
                if (c.glow() && a.seed() >= 8) { heartCrack(c, a, t); return; }
                if (!c.glow() || !(a.bound(c) instanceof RiftWitherEntity b)) return;
                float fade = 1 - smooth(4, 16, t);
                Vec3 core = b.core(), ahead = WitherGeometry.forward(b.getYRot()), side = ahead.cross(UP);
                int cracks = 3 + 2 * a.seed();
                for (int i = 0; i < cracks; i++) {
                    double angle = hash(a.seed() * 13, i) * TWO_PI;
                    Vec3 end = core.add(side.scale(Math.cos(angle) * 2.6)).add(0, Math.sin(angle) * 2.4, 0).add(ahead.scale(.8));
                    c.bolt(core.add(ahead.scale(.9)), end, a.seed() * 17 + i, .35F, .05F, WHITE, fade);
                }
                glowStar(c, core.add(ahead.scale(.9)), 1.1F * fade, WHITE, fade);
            }
            case WITHER_SPIRES -> spires(c, a, t);
            case WITHER_SPEW -> spew(c, a, t);
            case WITHER_DEATH -> death(c, a, t);
            case WITHER_DETONATE -> detonate(c, a, t);
            case WITHER_KEY -> key(c, a, t);
            case WITHER_HEART_BREAK -> heartBreak(c, a, t);
            case WITHER_WARD_BREAK -> wardBreak(c, a, t);
            case WITHER_WARD_HIT -> {
                if (!c.glow() || !(a.bound(c) instanceof RiftWitherEntity b)) return;
                float fade = 1 - smooth(0, 12, t);
                Vec3 core = b.core();
                for (int i = 0; i < 3; i++) c.ring(core, new Vec3(cos(i * 2.1F), .4, sin(i * 2.1F)).normalize(), 3.3F + t * .05F, .06F, 0, TWO_PI, WHITE, fade * .8F);
                c.glow(core, 4.2F, MINT, fade * .18F);
            }
            case WITHER_MARK -> mark(c, a, t);
            case WITHER_STEP -> {
                // A Breach Step's tears: the far one stays open while it comes out, then slams shut; the near one closes.
                boolean leaving = a.seed() == 1;
                float open = leaving ? 1 - smooth(0, 8, t) : 1 - smooth(WitherGeometry.STEP_TICKS + 2, WitherGeometry.STEP_TICKS + 10, t);
                gate(c, a.origin(), normal(a), STEP_W, STEP_H, Math.max(.02F, open), 1 - smooth(14, 20, t), c.time(), leaving ? 11 : 13);
                if (!leaving && t > WitherGeometry.STEP_TICKS + 4 && t < WitherGeometry.STEP_TICKS + 16) slamFlash(c, a.origin(), normal(a), t - (WitherGeometry.STEP_TICKS + 8), 3);
            }
            case WITHER_CAGE -> cage(c, a, t);
            case WITHER_WELL -> well(c, a, t);
            case WITHER_HOLD -> hold(c, a, t);
            case WITHER_SCATTER -> scatter(c, a, t);
            case WITHER_MEND -> mend(c, a, t);
            case WITHER_SPARED -> spared(c, a, t);
            case WITHER_COLLAPSE -> collapse(c, a, t);
            case WITHER_RIBFALL -> ribFall(c, a, t);
            case WITHER_SHED -> shed(c, a, t);
            case WITHER_UNDERTOW -> undertow(c, a, t);
            case WITHER_VAULTFALL -> vaultfall(c, a, t);
            default -> {}
        }
    }

    // ================================================================ the breach

    private static Vec3 normal(Active a) {
        Vec3 n = a.target().subtract(a.origin());
        return n.lengthSqr() < 1e-6 ? new Vec3(0, 0, 1) : n.normalize();
    }

    /**
     * A tear in the world: a near-black body ringed by a jagged rim (violet haze, mint body, white core), a tunnel of
     * shrinking rims receding behind it away from the viewer, star specks drifting down that tunnel, cracks leaking into
     * the air round it and dark shards of broken space orbiting it. {@code open} 0 is a hairline seam, 1 fully open;
     * {@code w} and {@code h} are its half width and half height.
     */
    static void gate(Canvas c, Vec3 at, Vec3 normal, float w, float h, float open, float alpha, float time, int seed) {
        if (alpha <= .003F || h <= .01F) return;
        Vec3 side = normal.cross(UP).normalize();
        Vec3 toCamera = c.camera().subtract(at);
        Vec3 recede = normal.scale(toCamera.dot(normal) >= 0 ? -1 : 1);
        float width = w * Math.max(.02F, open);
        if (open < .05F) {
            // A hairline seam of light, crackling at its edges.
            if (c.glow()) {
                Vec3 top = at.add(0, h, 0), bottom = at.add(0, -h, 0);
                c.bolt(bottom, top, seed * 31 + (int) (time / 2), .14F, .05F, WHITE, alpha);
                c.bolt(bottom, top, seed * 37 + (int) (time / 3), .25F, .12F, MINT, alpha * .6F);
                for (int i = 0; i < 6; i++) {
                    float k = hash(seed, i) * 2 - 1;
                    Vec3 from = at.add(0, k * h * .85, 0);
                    Vec3 to = from.add(side.scale((hash(seed + 1, i) - .5) * 1.6)).add(0, (hash(seed + 2, i) - .5) * .8, 0);
                    c.bolt(from, to, seed * 13 + i + (int) (time / 2), .12F, .02F, MINT, alpha * .7F * (.5F + .5F * sin(time * .7F + i)));
                }
                c.glow(at, h * .9F, MINT, alpha * .12F);
            }
            return;
        }
        int n = 56;
        Vec3[] rim = new Vec3[n + 1];
        for (int i = 0; i <= n; i++) {
            float angle = i * TWO_PI / n;
            float jag = 1 + .07F * sin(i * 2.7F + time * .11F) + .045F * cos(i * 4.1F - time * .08F) + .06F * (hash(seed, i % n) - .5F);
            rim[i] = at.add(side.scale(cos(angle) * width * jag)).add(0, sin(angle) * h * jag, 0);
        }
        if (c.soft()) {
            // The body of the tear: a hole, black through three quarters of it, deep violet only at the torn lip.
            for (int i = 0; i < n; i++) {
                Vec3 i0 = at.add(rim[i].subtract(at).scale(.74)), i1 = at.add(rim[i + 1].subtract(at).scale(.74));
                c.v(at.x, at.y, at.z, DARK, alpha * .98F);
                c.v(i0.x, i0.y, i0.z, DARK, alpha * .97F);
                c.v(i1.x, i1.y, i1.z, DARK, alpha * .97F);
                c.tri(i0, rim[i], rim[i + 1], DEEP, alpha * .97F, alpha * .9F, alpha * .9F);
                c.tri(i0, rim[i + 1], i1, DARK, alpha * .97F, alpha * .9F, alpha * .97F);
            }
        }
        if (c.glow()) {
            // The tunnel: rims receding behind the tear, each smaller, turning, fading toward violet.
            for (int k = 1; k <= 5; k++) {
                float s = 1 - k * .15F, fade = alpha * .5F * (1 - k / 6F);
                Vec3[] ring = new Vec3[n + 1];
                for (int i = 0; i <= n; i++) {
                    Vec3 off = rim[i].subtract(at);
                    double turn = k * .25 + time * .01 * k;
                    Vec3 r = side.scale(off.dot(side) * Math.cos(turn) * s).add(0, off.y * s, 0).add(side.scale(-off.y * Math.sin(turn) * s * .15));
                    ring[i] = at.add(r).add(recede.scale(k * .65 * Math.max(1, h * .5)));
                }
                c.ribbon(ring, .05F + .02F * k, mix(MINT, VIOLET, k / 5F), fade, fade);
            }
            // Star specks falling away down the tunnel.
            for (int i = 0; i < 14; i++) {
                float u = (time * .012F + hash(seed + 5, i)) % 1;
                double angle = hash(seed + 6, i) * TWO_PI;
                Vec3 off = side.scale(Math.cos(angle) * width * .75 * (1 - u)).add(0, Math.sin(angle) * h * .75 * (1 - u), 0);
                c.glow(at.add(off).add(recede.scale(u * 4 * Math.max(1, h * .5))), .07F + .05F * (1 - u), i % 3 == 0 ? WHITE : MINT, alpha * (1 - u) * .9F);
            }
            // The rim, three layers.
            c.ribbon(rim, .2F, VIOLET, alpha * .4F, alpha * .4F);
            c.ribbon(rim, .065F, MINT, alpha * .9F, alpha * .9F);
            c.ribbon(rim, .018F, WHITE, alpha, alpha);
            // Cracks leaking out into the air from the rim, flickering.
            for (int i = 0; i < 9; i++) {
                int at0 = (int) (hash(seed + 9, i) * n);
                float flicker = .5F + .5F * sin(time * (.3F + hash(seed, i) * .4F) + i * 2);
                Vec3 from = rim[at0], out = from.subtract(at).normalize();
                Vec3 to = from.add(out.scale(.5 + hash(seed + 3, i) * (.6 + .3 * h))).add(normal.scale((hash(seed + 4, i) - .5) * .5));
                c.bolt(from, to, seed * 7 + i + (int) (time / 3), .1F, .025F, MINT, alpha * flicker * .75F);
            }
            c.glow(at, Math.max(width, h) * 1.6F, VIOLET, alpha * .07F);
        }
        if (c.solid() && alpha > .3F) {
            // Shards of broken space circling the tear.
            for (int i = 0; i < 9; i++) {
                float angle = i * TWO_PI / 9 + time * (.008F + hash(seed + 8, i) * .006F);
                float r = 1.25F + hash(seed + 10, i) * .5F;
                Vec3 p = at.add(side.scale(cos(angle) * (width + .5) * r)).add(0, sin(angle) * (h + .4) * r * .9, 0).add(normal.scale((hash(seed + 11, i) - .5) * .8));
                Vec3 tip = p.add(side.scale(cos(angle + 1.2F) * .35)).add(0, .45 + hash(seed, i) * .2, 0).add(normal.scale(.15));
                c.shard(p, tip, .09F + .06F * hash(seed + 12, i), 4, time * .05F + i, rgb(0x241B3D), 1);
            }
        }
    }
    /** A breach snapping shut: a flash across its plane and a ring thrown out. */
    private static void slamFlash(Canvas c, Vec3 at, Vec3 normal, float t, float size) {
        if (!c.glow() || t < 0) return;
        float fade = 1 - smooth(0, 14, t);
        c.glow(at, size * (1.2F + t * .1F), WHITE, fade * .5F);
        c.ring(at, normal, size * .5F + t * .45F, .14F, 0, TWO_PI, MINT, fade);
        c.ring(at, normal, size * .3F + t * .3F, .05F, 0, TWO_PI, WHITE, fade);
    }

    /** The summoning site: the body knits, a seam opens behind it and tears wide, it is dragged through, the tear seals. */
    private static void form(Canvas c, Active a, float t) {
        Vec3 body = a.origin(), gate = a.target();
        Vec3 flat = body.subtract(gate).multiply(1, 0, 1);
        Vec3 normal = flat.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : flat.normalize();
        float scale = WitherGeometry.INTRO_SCALE / WitherGeometry.ARENA_SCALE;
        Vec3 core = WitherGeometry.core(body).subtract(body).scale(scale).add(body);
        if (t < WitherGeometry.FORM_END + 6) {
            // Soul smoke spirals in and knits the body; threads of light run to the star.
            float in = 1 - smooth(WitherGeometry.FORM_END - 6, WitherGeometry.FORM_END + 6, t);
            if (c.soft()) for (int i = 0; i < 10; i++) {
                float k = i / 10F, angle = k * TWO_PI * 2 + t * .2F, r = 3.4F * (1 - smooth(0, WitherGeometry.FORM_END, t) * .7F) * (1 - k * .3F);
                Vec3 at = body.add(cos(angle) * r, k * 5.5, sin(angle) * r);
                c.cloud(at, .7F, .55F, .7F, i, t * .05F, in * .55F, Shades.smoke(c, CHAR, 0));
            }
            if (c.glow()) {
                for (int i = 0; i < 8; i++) {
                    float angle = i * TWO_PI / 8 + t * .05F;
                    Vec3 from = body.add(cos(angle) * 3.2, .3 + hash(4, i) * 4, sin(angle) * 3.2);
                    c.line(from.lerp(core, smooth(0, WitherGeometry.FORM_END, t) * .6), core, .04F, MINT, 0, in * .7F);
                }
                glowStar(c, core, .3F + .5F * smooth(10, WitherGeometry.FORM_END, t), MINT, in);
            }
        }
        float[] g = WitherGeometry.introGate(t);
        float alpha = 1 - smooth(WitherGeometry.INTRO_TICKS - 2, WitherGeometry.INTRO_TICKS + 6, t);
        if (t >= WitherGeometry.SEAM) {
            gate(c, gate, normal, g[0], g[1], g[2], alpha, c.time(), 5);
            if (t < WitherGeometry.OPENED + 4 && c.glow()) {
                // The seam splitting: cracks race out from it across the air.
                float spread = smooth(WitherGeometry.SEAM, WitherGeometry.SPLIT + 6, t);
                Vec3 side = normal.cross(UP).normalize();
                for (int i = 0; i < 12; i++) {
                    float k = hash(51, i) * 2 - 1;
                    Vec3 from = gate.add(0, k * g[1] * .9, 0);
                    Vec3 to = from.add(side.scale((hash(52, i) - .5) * 5 * spread)).add(0, (hash(53, i) - .5) * 2.5 * spread, 0);
                    c.bolt(from, to, 300 + i * 11 + (int) (t / 2), .2F, .03F, i % 3 == 0 ? WHITE : MINT, (1 - smooth(WitherGeometry.OPENED - 4, WitherGeometry.OPENED + 4, t)) * .8F);
                }
            }
            if (t >= WitherGeometry.SPLIT && t < WitherGeometry.SPLIT + 16) slamFlash(c, gate, normal, t - WitherGeometry.SPLIT, 2.5F);
        }
        if (t > WitherGeometry.PULL - 6 && t < WitherGeometry.THROUGH + 10) {
            // Air and dust streaming into the breach.
            float pull = smooth(WitherGeometry.PULL - 6, WitherGeometry.PULL + 8, t) * (1 - smooth(WitherGeometry.THROUGH, WitherGeometry.THROUGH + 10, t));
            Vec3 side = normal.cross(UP).normalize();
            for (int i = 0; i < 16; i++) {
                float u = (t * (.035F + hash(61, i) * .02F) + hash(62, i)) % 1;
                Vec3 start = gate.add(normal.scale(2 + hash(63, i) * 6)).add(side.scale((hash(64, i) - .5) * 10)).add(0, (hash(65, i) - .55) * 5, 0);
                Vec3 at = start.lerp(gate, u * u), next = start.lerp(gate, Math.min(1, u * u + .12));
                if (c.glow()) c.line(at, next, .03F, MINT, 0, pull * .45F * (1 - u));
                if (c.soft() && i % 2 == 0) {
                    Vec3 ground = new Vec3(at.x, body.y + .3 + u * .8, at.z);
                    c.cloud(ground, .45F * (1 - u * .5F), .25F, .45F * (1 - u * .5F), i, t * .04F, pull * .4F * (1 - u), Shades.smoke(c, ASH, 0));
                }
            }
        }
        if (t >= WitherGeometry.THROUGH - 2) slamFlash(c, gate, normal, t - (WitherGeometry.THROUGH - 2), 3);
    }

    /** The way out tearing open where the Wither died (seed 0), or the summoning site's breach slamming shut (seed 1). */
    private static void open(Canvas c, Active a, float t) {
        Vec3 normal = normal(a);
        if (a.seed() == 1) {
            float swell = smooth(0, 8, t), shut = smooth(8, 13, t);
            float h = WitherGeometry.GATE_H * (1 + .25F * swell) * (1 - shut * .97F), w = WitherGeometry.GATE_W * (1 + .3F * swell);
            gate(c, a.origin(), normal, w, h, 1 - shut, 1 - smooth(13, 16, t), c.time(), 7);
            slamFlash(c, a.origin(), normal, t - 12, 2.5F);
            return;
        }
        float seam = smooth(0, 10, t), open = smooth(10, 24, t);
        float alpha = 1 - smooth(26, 34, t);
        gate(c, a.origin(), normal, WitherGeometry.GATE_W, WitherGeometry.GATE_H * (.4F + .6F * seam), Math.max(.02F * seam, open), alpha, c.time(), 9);
        slamFlash(c, a.origin(), normal, t - 10, 2.2F);
        if (c.glow()) c.glow(a.origin().add(0, -WitherGeometry.GATE_LIFT + .1, 0), 2.5F, MINT, (1 - smooth(10, 40, t)) * .4F);
    }

    // ================================================================ the star and its room

    private static void aura(Canvas c, Active a, float alpha) {
        if (!(a.bound(c) instanceof RiftWitherEntity b) || b.dying()) return;
        int phase = a.seed() & 3;
        float[] tint = tint(phase);
        Vec3 core = WitherGeometry.core(b.getPosition(c.partial));
        float time = c.tick() % 24000 + c.tickPartial();
        if (c.glow()) {
            float exposed = b.exposed() ? 1 : 0;
            glowStar(c, core, .55F + phase * .15F + exposed * .25F + .05F * sin(time * .3F), tint, alpha);
            c.glow(core, 3 + phase, tint, alpha * (.08F + exposed * .06F));
            // Stance: three arcs round the star; a cracked one burns white.
            for (int i = 0; i < 3; i++) {
                boolean cracked = i < b.stance();
                c.ring(core, WitherGeometry.forward(b.getYRot()), 1.05F + i * .16F, cracked ? .05F : .025F, -HALF_PI + i * .3F, HALF_PI + i * .3F,
                        cracked ? WHITE : tint, alpha * (cracked ? .95F : .22F));
            }
        }
        hearts(c, b, core, alpha, time);
        if (b.holdsClaire()) claire(c, b, core, alpha, time);
        int index = ((a.seed() >>> 5) & 3) - 1;
        if (index >= 0 && index < WitherGeometry.ANCHORS.size()) {
            // A lit anchor: its filament drinks toward the star in pulses.
            Vec3 at = WitherGeometry.heartCenter(index);
            if (c.glow()) {
                thread(c, at, core, .07F, tint, alpha * .85F, time);
                for (int i = 0; i < 4; i++) {
                    float u = (time * .05F + i * .25F) % 1;
                    c.glow(at.lerp(core, u), .25F, WHITE, alpha * sin(u * PI) * .8F);
                }
                c.ring(at, UP, 1.3F + .15F * sin(time * .4F), .06F, 0, TWO_PI, tint, alpha);
                c.ring(at.add(0, -2.85, 0), UP, 2.2F, .08F, 0, TWO_PI, tint, alpha * .6F);
                c.glow(at, 1.6F, tint, alpha * .35F);
            }
        }
    }

    // ================================================================ warnings

    private static void warning(Canvas c, Active a, float t) {
        if (SetPieceClient.superseded(a, CANCEL, c.level.getGameTime())) return;
        Move move = Move.values()[Math.floorMod(a.seed() & 31, Move.values().length)];
        float windup = (a.seed() >> 8 & 255) > 0 ? a.seed() >> 8 & 255 : move.windup;
        if (t > windup) return;
        float p = clamp(t / windup, 0, 1), alpha = smooth(0, 3, t), urgent = .7F + .3F * sin(t * (.4F + p * 1.2F));
        Vec3 from = a.origin(), to = a.target();
        int phase = phaseOf(a, c);
        float[] tint = tint(phase);
        double floorY = WitherGeometry.floor().y + .06;
        switch (move) {
            case BITE -> lane(c, flat(from, floorY), flat(to, floorY), WitherGeometry.BITE_RADIUS, p, tint, alpha * urgent, true);
            case RAKE -> {
                if (!(a.bound(c) instanceof RiftWitherEntity)) return;
                Vec3 at = flat(from, floorY);
                float yaw = (float) Math.atan2(to.z - from.z, to.x - from.x), half = WitherGeometry.RAKE_HALF_ANGLE;
                boolean left = ((a.seed() >> 5) & 1) == 0;
                float start = left ? yaw + half : yaw - half, sweep = (left ? -2 : 2) * half * p;
                sector(c, at, 2.5F, WitherGeometry.RAKE_REACH, yaw - half, yaw + half, tint, alpha * .5F);
                if (c.glow()) {
                    c.ring(at, UP, WitherGeometry.RAKE_REACH, .05F, Math.min(start, start + sweep), Math.max(start, start + sweep), WHITE, alpha);
                    Vec3 edge = at.add(cos(start + sweep) * WitherGeometry.RAKE_REACH, 0, sin(start + sweep) * WitherGeometry.RAKE_REACH);
                    c.line(at.add(cos(start + sweep) * 2.5, 0, sin(start + sweep) * 2.5), edge, .07F, WHITE, alpha * .4F, alpha);
                }
            }
            case VERDICT, TETHER -> {
                float radius = move == Move.TETHER ? WitherGeometry.TETHER_RADIUS : WitherGeometry.VERDICT_RADIUS;
                tubeLane(c, from, to, radius, p, tint, alpha * urgent);
                if (c.glow()) {
                    glowStar(c, from, .2F + .55F * p, move == Move.TETHER ? WHITE : tint, alpha);
                    if (move == Move.TETHER) hook(c, to, to.subtract(from).normalize(), .6F + .3F * p, WHITE, alpha);
                }
            }
            case LUNGE -> {
                boolean crash = ((a.seed() >> 6) & 1) == 1;
                boolean grounded = Math.abs(to.y - from.y) < .5 && from.y - WitherGeometry.LUNGE_LIFT < floorY + 1.5;
                if (grounded) {
                    lane(c, flat(from, floorY), flat(to, floorY), WitherGeometry.LUNGE_RADIUS, p, tint, alpha * urgent, false);
                    chevrons(c, flat(from, floorY), flat(to, floorY), WitherGeometry.LUNGE_RADIUS * .7F, t, tint, alpha);
                } else tubeLane(c, from, to, WitherGeometry.LUNGE_RADIUS, p, tint, alpha * urgent);
                if (crash && c.glow()) {
                    // Where the charge will meet stone: a burst glyph, so baiting it into a pillar is readable.
                    Vec3 dir = to.subtract(from).normalize(), at = to.add(dir.scale(WitherGeometry.WIDTH / 2));
                    for (int i = 0; i < 8; i++) {
                        float angle = i * TWO_PI / 8 + .2F;
                        Vec3 side = dir.cross(UP).normalize();
                        Vec3 tip = at.add(side.scale(cos(angle) * (1 + p))).add(0, sin(angle) * (1 + p), 0);
                        c.line(at, tip, .06F, EMBER, alpha, 0);
                    }
                    c.glow(at, 1.2F, EMBER, alpha * .4F * urgent);
                }
            }
            case RAIN -> {
                boolean grounded = to.y - .8 < floorY + .4;
                Vec3 at = grounded ? flat(to, floorY) : to.add(0, -.75, 0);
                target(c, at, WitherGeometry.SKULL_RADIUS, p, tint, alpha * urgent);
                if (c.glow()) {
                    Vec3 top = to.add(0, WitherGeometry.RAIN_HEIGHT, 0);
                    c.line(top, at, .025F, tint, alpha * .1F, alpha * .5F);
                    c.glow(top.lerp(at, p * .85), .3F, WHITE, alpha * .8F);
                }
                if (c.soft()) c.disc(at.add(0, .01, 0), UP, WitherGeometry.SKULL_RADIUS, CHAR, alpha * .28F * p, alpha * .12F * p);
            }
            case SLAM -> {
                Vec3 at = flat(to, floorY);
                target(c, at, WitherGeometry.SLAM_RADIUS, p, tint, alpha * urgent);
                if (c.glow()) for (int i = 0; i < 8; i++) c.spoke(at, UP, i * TWO_PI / 8 + p * .6F, WitherGeometry.SLAM_RADIUS * .35F, WitherGeometry.SLAM_RADIUS * (.6F + .4F * p), .05F, tint, alpha * .6F);
                if (c.soft()) c.disc(at.add(0, .01, 0), UP, WitherGeometry.SLAM_RADIUS, CHAR, alpha * .35F * p, alpha * .1F);
            }
            case PULSE -> {
                Vec3 at = flat(from, floorY);
                if (c.glow()) {
                    // The hunger draws in before it rolls out: rings converge on its feet, then the charge ring closes.
                    for (int i = 0; i < 3; i++) {
                        float k = ((p * 2 + i / 3F) % 1), r = 9 - k * 6;
                        c.ring(at, UP, r, .07F, 0, TWO_PI, tint, alpha * k * .7F);
                    }
                    c.ring(at, UP, 3, .14F, -HALF_PI, -HALF_PI + TWO_PI * p, WHITE, alpha);
                    c.ring(at, UP, 3, .5F, 0, TWO_PI, tint, alpha * .25F);
                }
            }
            case HORIZON -> {
                if (!c.glow()) return;
                glowStar(c, from, .5F + p * 1.4F, WHITE, alpha);
                c.glow(from, 3 + p * 5, tint, alpha * .2F * p);
                horizonRays(c, from, tint, alpha * (.25F + .5F * p), .02F + .02F * p, false);
                for (int i = 0; i < 3; i++) {
                    float k = ((t * .03F + i / 3F) % 1);
                    c.ring(from, UP, 14 * (1 - k), .08F, 0, TWO_PI, tint, alpha * k * .6F);
                }
                // The last moment, when a power used carries a dodging or time-stopping key out of it: a white ring closes on the star.
                float now = smooth(windup - WitherGeometry.HORIZON_DODGE, windup - WitherGeometry.HORIZON_DODGE + 2, t);
                if (now > 0) {
                    float k = clamp((t - (windup - WitherGeometry.HORIZON_DODGE)) / WitherGeometry.HORIZON_DODGE, 0, 1);
                    c.ring(from, UP, 6 * (1 - k) + 2.2F, .16F, 0, TWO_PI, WHITE, alpha * now);
                    c.ring(from, WitherGeometry.forward(0), 6 * (1 - k) + 2.2F, .1F, 0, TWO_PI, WHITE, alpha * now * .7F);
                }
            }
            case SPIRES -> {}
            case STEP -> {
                // Two tears opening: one where it stands, one past you (it will come out of that one facing you), and the
                // ring its arrival will shake.
                Vec3 at = flat(to, floorY), dir = new Vec3(to.x - from.x, 0, to.z - from.z);
                dir = dir.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : dir.normalize();
                gate(c, at.add(0, WitherGeometry.HEIGHT / 2, 0), dir.scale(-1), STEP_W, STEP_H, .04F + .96F * p, alpha, c.time(), 13);
                gate(c, from.add(0, WitherGeometry.HEIGHT / 2, 0), dir, STEP_W * .85F, STEP_H * .9F, .04F + .7F * p, alpha * .8F, c.time(), 11);
                target(c, at, WitherGeometry.STEP_RADIUS, p, tint, alpha * urgent);
                if (c.soft()) c.disc(at.add(0, .01, 0), UP, WitherGeometry.STEP_RADIUS, CHAR, alpha * .3F * p, alpha * .1F);
            }
            case TAIL -> {
                // A low band all round it, swept by a white edge from where the tail lies: jump it as the edge comes.
                if (!(a.bound(c) instanceof RiftWitherEntity)) return;
                Vec3 at = flat(from, floorY);
                float facing = (float) Math.atan2(to.z - from.z, to.x - from.x), start = facing + PI;
                sector(c, at, WitherGeometry.TAIL_INNER, WitherGeometry.TAIL_REACH, 0, TWO_PI, tint, alpha * .45F);
                if (c.glow()) {
                    c.ring(at, UP, WitherGeometry.TAIL_REACH, .1F, start, start + TWO_PI * p, WHITE, alpha * urgent);
                    c.ring(at, UP, WitherGeometry.TAIL_INNER, .05F, 0, TWO_PI, tint, alpha * .6F);
                    // The height a jump must clear.
                    c.ring(at.add(0, WitherGeometry.TAIL_HEIGHT, 0), UP, WitherGeometry.TAIL_REACH * .92F, .03F, 0, TWO_PI, tint, alpha * .35F * p);
                    Vec3 tip = at.add(cos(start) * WitherGeometry.TAIL_REACH, .3, sin(start) * WitherGeometry.TAIL_REACH);
                    c.line(at.add(cos(start) * WitherGeometry.TAIL_INNER, .3, sin(start) * WitherGeometry.TAIL_INNER), tip, .08F, WHITE, alpha * .5F, alpha);
                }
            }
            case CAGE -> {
                // Eight rib tips breaking the floor round you, each with the arc of the rib that will land there.
                Vec3 at = flat(to, floorY);
                target(c, at, WitherGeometry.CAGE_RADIUS, p, BONE, alpha * urgent);
                for (Vec3 bar : WitherGeometry.cageBars(at)) {
                    Vec3 base = flat(bar, floorY);
                    if (c.solid()) c.shard(base, base.add(0, .25 + .6 * p, 0), .1F, 4, 0, BONE, 1);
                    if (c.glow()) {
                        c.glow(base.add(0, .2, 0), .35F, tint, alpha * p);
                        Vec3[] arc = new Vec3[13];
                        for (int i = 0; i <= 12; i++) arc[i] = WitherGeometry.spewArc(from, base, i / 12F);
                        c.ribbon(arc, .03F, BONE, alpha * .05F, alpha * .45F * p);
                    }
                }
                if (c.soft()) c.disc(at.add(0, .01, 0), UP, WitherGeometry.CAGE_RADIUS, CHAR, alpha * .3F * p, alpha * .1F);
            }
            case WELL -> {
                // A dark star swelling in its mouth, and the thread of its first drift toward the one it wants.
                if (!c.glow()) return;
                glowStar(c, from, .25F + .7F * p, VIOLET, alpha);
                c.glow(from, 1.4F + p, DEEP, alpha * .5F);
                c.line(from, to, .03F, VIOLET, alpha * .6F, alpha * .1F);
                target(c, flat(to, floorY), WitherGeometry.WELL_BLAST * .6F, p, VIOLET, alpha * .6F);
            }
            case UNDERTOW -> {
                // The fallen arc lights from its middle outward as the breach draws breath, and the air over the floor
                // starts to run for it, slowly at first: wherever stone will shelter a body, the air stays still.
                tide(c, (a.seed() >> 16) & 15, t, .2F + .5F * p, p, tint, alpha * (.75F + .25F * urgent));
            }
            case VAULT -> {
                // The band the rib will strike, filling from the rim inward as its lengths will land; the rib it has
                // chosen lit along its whole curve, its seats on the wall cracking; the thread from its claw to the bone.
                int rib = WitherGeometry.VAULT_RIBS[((a.seed() >> 16) & 15) % WitherGeometry.VAULT_RIBS.length];
                vaultBand(c, rib, p, tint, alpha * urgent);
                if (!c.glow()) return;
                Vec3 floor = WitherGeometry.floor();
                double line = WitherGeometry.vaultLine(rib);
                for (int s : new int[]{-1, 1}) {
                    Vec3[] curve = new Vec3[17];
                    for (int i = 0; i <= 16; i++) {
                        double[] v = WitherGeometry.vault(rib, i / 16D * .97);
                        curve[i] = new Vec3(floor.x + s * (v[0] - 1.2), floor.y + v[1] - 1.5, line);
                    }
                    float beat = .75F + .25F * sin(t * (.5F + urgent));
                    c.ribbon(curve, 1.5F, tint, alpha * (.18F + .3F * p) * beat, alpha * (.18F + .3F * p) * beat);
                    c.ribbon(curve, .45F, tint, alpha * (.4F + .5F * p), alpha * (.4F + .5F * p));
                    c.ribbon(curve, .13F, WHITE, alpha * (.3F + .7F * p), alpha * (.3F + .7F * p));
                    for (int i = 2; i <= 14; i += 3) c.glow(curve[i], 1 + 1.6F * p, tint, alpha * .3F * p * beat);
                    Vec3 seat = curve[0];
                    for (int j = 0; j < 3; j++) c.bolt(seat.add(0, 1.2, 0), seat.add(-s * (1.5 + j), -1 + j * 1.7, (j - 1) * 1.6), (int) (t / 2) * 5 + j + s * 9, .5F,
                            .05F + .06F * p, j == 0 ? WHITE : tint, alpha * p);
                    c.glow(seat, 1 + 2.2F * p, WHITE, alpha * .35F * p * urgent);
                }
                if (a.bound(c) instanceof RiftWitherEntity b) {
                    float[] claw = WitherGeometry.VAULT_CLAW;
                    Vec3 hand = WitherGeometry.point(b.getPosition(c.partial()), b.yBodyRot, WitherGeometry.ARENA_SCALE, claw[0], claw[1], claw[2]);
                    double x = clamp(hand.x - floor.x, -WitherGeometry.ribFoot(rib) + 3, WitherGeometry.ribFoot(rib) - 3);
                    Vec3 bone = new Vec3(floor.x + x, floor.y + WitherGeometry.vaultOver(rib, x) - 1.5, line);
                    float reach = smooth(2, windup * .5F, t);
                    Vec3 tip = hand.lerp(bone, reach);
                    if (reach > .02F) {
                        thread(c, hand, tip, .06F, tint, alpha, t);
                        hook(c, tip, bone.subtract(hand).normalize(), 1.1F, WHITE, alpha);
                    }
                    if (reach >= 1) c.glow(bone, .9F + .6F * urgent, WHITE, alpha * .7F);
                }
            }
            case BROOD -> {
                // Where each one will land: a bone-white circle with a skull's two eyes, and the arc it will fly.
                Vec3 at = flat(to, floorY);
                target(c, at, WitherGeometry.BROOD_LAND, p, BONE, alpha * urgent);
                if (c.glow()) {
                    Vec3[] arc = new Vec3[17];
                    for (int i = 0; i <= 16; i++) arc[i] = WitherGeometry.spewArc(from, at, i / 16F);
                    c.ribbon(arc, .04F, BONE, alpha * .05F, alpha * .5F * p);
                    Vec3 side = at.subtract(from).multiply(1, 0, 1).normalize().cross(UP);
                    for (int s : new int[]{-1, 1}) c.glow(at.add(side.scale(s * .45)).add(0, .1, 0), .3F, tint, alpha * p);
                    glowStar(c, from, .2F + .5F * p, tint, alpha);
                }
                if (c.soft()) c.disc(at.add(0, .01, 0), UP, WitherGeometry.BROOD_LAND, CHAR, alpha * .3F * p, alpha * .1F);
            }
        }
    }
    /** A skeleton of its brood in flight: a smoking trail along the same arc the server flies it on. */
    private static void spew(Canvas c, Active a, float t) {
        if (t > WitherGeometry.BROOD_FLIGHT + 10) return;
        Vec3 from = a.origin(), to = a.target();
        float k = Math.min(1, t / WitherGeometry.BROOD_FLIGHT), fade = 1 - smooth(WitherGeometry.BROOD_FLIGHT, WitherGeometry.BROOD_FLIGHT + 10, t);
        float tail = Math.max(0, k - .4F);
        float[] tint = tint(a.seed());
        Vec3[] trail = new Vec3[13];
        for (int i = 0; i <= 12; i++) trail[i] = WitherGeometry.spewArc(from, to, tail + (k - tail) * i / 12F).add(0, .8, 0);
        if (c.glow()) {
            c.ribbon(trail, .35F, tint, 0, fade * .35F);
            c.ribbon(trail, .08F, WHITE, 0, fade * .7F);
            if (k < 1) c.glow(trail[12], .9F, tint, fade * .5F);
        }
        if (c.soft()) for (int i = 0; i < 6; i++) {
            Vec3 at = WitherGeometry.spewArc(from, to, Math.max(0, k - i * .07F)).add(0, .8, 0);
            c.cloud(at, .35F + i * .06F, .3F, .35F + i * .06F, i + a.entity(), t * .05F, fade * .4F * (1 - i / 6F), Shades.smoke(c, CHAR, 0));
        }
        if (t < 6 && c.glow()) glowStar(c, from, .8F * (1 - t / 6), WHITE, 1 - t / 6);
    }
    private static Vec3 flat(Vec3 at, double y) { return new Vec3(at.x, y, at.z); }

    /** A band on the floor from {@code a} to {@code b}: a dark scorch, mint edges, and a white center filling as it nears. */
    private static void lane(Canvas c, Vec3 a, Vec3 b, float radius, float p, float[] tint, float alpha, boolean jaws) {
        Vec3 dir = b.subtract(a);
        if (dir.lengthSqr() < 1e-4) return;
        Vec3 side = dir.normalize().cross(UP).scale(radius);
        if (c.soft()) {
            Vec3 a0 = a.add(side), a1 = a.subtract(side), b0 = b.add(side), b1 = b.subtract(side);
            c.tri(a0, a1, b1, CHAR, alpha * .3F, alpha * .3F, alpha * .3F);
            c.tri(a0, b1, b0, CHAR, alpha * .3F, alpha * .3F, alpha * .3F);
        }
        if (c.glow()) {
            c.line(a.add(side), b.add(side), .06F, tint, alpha * .5F, alpha);
            c.line(a.subtract(side), b.subtract(side), .06F, tint, alpha * .5F, alpha);
            c.line(a.add(side), a.subtract(side), .05F, tint, alpha * .6F, alpha * .6F);
            c.line(b.add(side), b.subtract(side), .05F, tint, alpha, alpha);
            c.line(a, a.lerp(b, p), .09F, WHITE, alpha * .5F, alpha);
            c.line(a.add(side.scale(.5)), a.add(side.scale(.5)).lerp(b.add(side.scale(.5)), p), .03F, WHITE, 0, alpha * .6F);
            c.line(a.subtract(side.scale(.5)), a.subtract(side.scale(.5)).lerp(b.subtract(side.scale(.5)), p), .03F, WHITE, 0, alpha * .6F);
            if (jaws) {
                // Two fangs at the end of the lane, closing as the snap nears.
                Vec3 f = dir.normalize();
                for (int s : new int[]{-1, 1}) {
                    Vec3 root = b.add(side.scale(s * (1.2 - .9 * p)));
                    c.line(root.subtract(f.scale(1.4)), root.add(f.scale(.6)).subtract(side.scale(s * .35)), .07F, WHITE, alpha * .3F, alpha);
                }
            }
        }
    }
    /** Chevrons along a lane, running toward its end. */
    private static void chevrons(Canvas c, Vec3 a, Vec3 b, float size, float t, float[] tint, float alpha) {
        if (!c.glow()) return;
        Vec3 dir = b.subtract(a);
        double length = dir.length();
        if (length < 1) return;
        dir = dir.scale(1 / length);
        Vec3 side = dir.cross(UP);
        for (int i = 0; i < 6; i++) {
            double u = ((i / 6D + t * .03) % 1) * length;
            Vec3 tip = a.add(dir.scale(u + size * .6));
            for (int s : new int[]{-1, 1}) c.line(tip.subtract(dir.scale(size * .7)).add(side.scale(s * size)), tip, .07F, tint, 0, alpha * .8F);
        }
    }
    /** A lane through the air: rings along it, edges, and a white thread filling it. */
    private static void tubeLane(Canvas c, Vec3 a, Vec3 b, float radius, float p, float[] tint, float alpha) {
        if (!c.glow()) return;
        Vec3 dir = b.subtract(a);
        double length = dir.length();
        if (length < .1) return;
        Vec3 n = dir.scale(1 / length);
        Vec3 side = n.cross(UP);
        side = side.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : side.normalize();
        Vec3 up = side.cross(n).normalize();
        for (Vec3 o : new Vec3[]{side, side.scale(-1), up, up.scale(-1)}) c.line(a.add(o.scale(radius)), b.add(o.scale(radius)), .025F, tint, alpha * .2F, alpha * .55F);
        int rings = Math.max(3, (int) (length / 2.5));
        for (int i = 0; i <= rings; i++) {
            float k = i / (float) rings, lit = k <= p ? 1 : .3F;
            c.ring(a.add(dir.scale(k)), n, radius, .035F, 0, TWO_PI, k <= p ? WHITE : tint, alpha * lit * (.4F + .6F * k));
        }
        c.line(a, a.add(dir.scale(p)), .06F, WHITE, alpha * .4F, alpha);
        c.ring(b, n, radius * (1.3F - .3F * p), .07F, -HALF_PI, -HALF_PI + TWO_PI * p, WHITE, alpha);
    }
    /** A circle the hit will fill: a faint rim, a white arc closing round it, and an inner ring tightening to the center. */
    private static void target(Canvas c, Vec3 at, float radius, float p, float[] tint, float alpha) {
        if (!c.glow()) return;
        c.ring(at, UP, radius, .04F, 0, TWO_PI, tint, alpha * .6F);
        c.ring(at, UP, radius, .1F, -HALF_PI, -HALF_PI + TWO_PI * p, WHITE, alpha * .9F);
        c.ring(at, UP, radius * (1 - p) + .1F, .05F, 0, TWO_PI, VIOLET, alpha * .7F);
        c.ring(at, UP, radius, .5F, 0, TWO_PI, tint, alpha * .12F);
    }
    /** A flat sector of an annulus on the floor, dark beneath and outlined in light. */
    private static void sector(Canvas c, Vec3 at, float r0, float r1, float from, float to, float[] tint, float alpha) {
        int n = 24;
        if (c.soft()) for (int i = 0; i < n; i++) {
            float a0 = from + (to - from) * i / n, a1 = from + (to - from) * (i + 1) / n;
            Vec3 i0 = at.add(cos(a0) * r0, 0, sin(a0) * r0), o0 = at.add(cos(a0) * r1, 0, sin(a0) * r1);
            Vec3 i1 = at.add(cos(a1) * r0, 0, sin(a1) * r0), o1 = at.add(cos(a1) * r1, 0, sin(a1) * r1);
            c.tri(i0, o0, o1, CHAR, alpha * .5F, alpha * .5F, alpha * .5F);
            c.tri(i0, o1, i1, CHAR, alpha * .5F, alpha * .5F, alpha * .5F);
        }
        if (c.glow()) {
            c.ring(at, UP, r1, .05F, from, to, tint, alpha * 1.6F);
            c.ring(at, UP, r0, .04F, from, to, tint, alpha * 1.2F);
            for (float angle : new float[]{from, to}) c.line(at.add(cos(angle) * r0, 0, sin(angle) * r0), at.add(cos(angle) * r1, 0, sin(angle) * r1), .05F, tint, alpha * 1.2F, alpha * 1.6F);
        }
    }
    private static void hook(Canvas c, Vec3 at, Vec3 dir, float size, float[] col, float alpha) {
        Vec3 side = dir.cross(UP);
        side = side.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : side.normalize();
        Vec3[] barb = new Vec3[7];
        for (int i = 0; i < 7; i++) {
            float k = i / 6F, angle = k * PI * 1.2F;
            barb[i] = at.add(dir.scale(-size * sin(angle))).add(side.scale(size * (1 - cos(angle)) * .6F)).add(0, -size * .2F * k, 0);
        }
        c.ribbon(barb, .06F, col, alpha, alpha * .4F);
    }

    // ================================================================ landings

    private static void fire(Canvas c, Active a, float t) {
        if (!c.glow()) return;
        Move move = Move.values()[Math.floorMod(a.seed(), Move.values().length)];
        float[] tint = tint(phaseOf(a, c));
        Vec3 from = a.origin(), to = a.target(), dir = to.subtract(from);
        if (dir.lengthSqr() < 1e-4) return;
        Vec3 n = dir.normalize();
        if (move == Move.TETHER) {
            // The hook snaps out, bites, and reels back.
            float out = smooth(0, 3, t), back = smooth(4, 12, t), fade = 1 - smooth(10, 16, t);
            Vec3 tip = from.lerp(to, out * (1 - back));
            c.bolt(from, tip, a.seed() * 7 + (int) t, .25F, .06F, WHITE, fade);
            c.line(from, tip, .2F, tint, fade * .3F, fade * .3F);
            hook(c, tip, n, .7F, WHITE, fade);
            if (t < 5) c.glow(to, 1, WHITE, (1 - t / 5) * .6F);
            return;
        }
        float hold = WitherGeometry.VERDICT_FIRE;
        float on = smooth(0, 1.5F, t) * (1 - smooth(hold, hold + 5, t));
        float r = a.scale();
        float wob = 1 + .08F * sin(t * 2.3F);
        c.line(from, to, r * 1.5F * wob, tint, on * .28F, on * .2F);
        c.line(from, to, r * .55F * wob, tint, on * .85F, on * .7F);
        c.line(from, to, r * .18F, WHITE, on, on);
        double length = dir.length();
        for (int i = 0; i < 7; i++) {
            float u = (i / 7F + t * .12F) % 1;
            c.ring(from.add(dir.scale(u)), n, r * (.8F + .5F * u), .05F, 0, TWO_PI, WHITE, on * (1 - u) * .8F);
        }
        glowStar(c, from, r * 1.1F * on, WHITE, on);
        c.glow(to, r * 2.2F, tint, on * .6F);
        c.glow(to, r * .9F, WHITE, on * .8F);
        if (length > 2) c.ring(to.subtract(n.scale(.05)), n, r * 1.6F * (1 + t * .05F), .08F, 0, TWO_PI, tint, on * .7F);
    }
    private static void arc(Canvas c, Active a, float t) {
        Move move = Move.values()[Math.floorMod(a.seed() & 31, Move.values().length)];
        float[] tint = tint(phaseOf(a, c));
        float fade = 1 - smooth(6, 20, t);
        if (move == Move.TAIL) {
            // One step of the tail's circle: a low smear trailing its sweep, a white leading edge, dust thrown out.
            Vec3 at = a.origin();
            float dir = (float) Math.atan2(a.target().z - at.z, a.target().x - at.x), quick = 1 - smooth(2, 10, t);
            float trail = TWO_PI / WitherGeometry.TAIL_TICKS * 1.3F;
            if (c.glow()) {
                for (int k = 0; k < 2; k++) {
                    Vec3 ring = at.add(0, .35 + k * .3, 0);
                    c.ring(ring, UP, WitherGeometry.TAIL_REACH * (.62F + k * .22F), .9F, dir - trail, dir, tint, quick * .28F);
                    c.ring(ring, UP, WitherGeometry.TAIL_REACH * (.62F + k * .22F), .08F, dir - trail * .3F, dir, WHITE, quick * .9F);
                }
                c.line(at.add(cos(dir) * WitherGeometry.TAIL_INNER, .5, sin(dir) * WitherGeometry.TAIL_INNER),
                        at.add(cos(dir) * WitherGeometry.TAIL_REACH, .5, sin(dir) * WitherGeometry.TAIL_REACH), .1F, WHITE, quick * .4F, quick);
            }
            if (c.soft()) {
                Vec3 tip = at.add(cos(dir) * WitherGeometry.TAIL_REACH * .85, .3 + t * .03, sin(dir) * WitherGeometry.TAIL_REACH * .85);
                c.cloud(tip, .7F + t * .05F, .35F, .7F + t * .05F, a.seed() >> 5, t * .03F, fade * .4F, Shades.smoke(c, ASH, 0));
            }
            return;
        }
        if (move == Move.BITE) {
            Vec3 from = a.origin(), to = a.target(), dir = to.subtract(from).normalize(), side = dir.cross(UP);
            float snap = smooth(0, 3, t);
            if (c.glow()) {
                c.line(from, to, .3F, tint, fade * .3F, fade * .5F);
                c.line(from, to, .07F, WHITE, fade * .5F, fade);
                for (int s : new int[]{-1, 1}) {
                    Vec3[] jaw = new Vec3[9];
                    for (int i = 0; i < 9; i++) {
                        float k = i / 8F, angle = (k - .5F) * PI * .9F;
                        jaw[i] = to.add(dir.scale(cos(angle) * 1.6 - .6)).add(side.scale(s * (sin(abs(angle)) * .2 + (1.4 - snap * 1.1)))).add(0, .3, 0);
                    }
                    c.ribbon(jaw, .12F, WHITE, fade, fade);
                }
                c.glow(to.add(0, .4, 0), 1.6F, WHITE, fade * .5F);
            }
            if (c.soft()) for (int i = 0; i < 4; i++) {
                Vec3 at = to.add(side.scale((i - 1.5) * .9)).add(0, .3 + t * .03, 0);
                c.cloud(at, .5F + t * .05F, .3F + t * .02F, .5F + t * .05F, i, t * .03F, fade * .45F, Shades.smoke(c, ASH, 0));
            }
            return;
        }
        // Rending Claw: three claw arcs sweep across the sector the warning showed, with trails.
        Vec3 at = a.origin();
        float yaw = (float) Math.atan2(a.target().z - at.z, a.target().x - at.x), half = WitherGeometry.RAKE_HALF_ANGLE;
        boolean left = ((a.seed() >> 5) & 1) == 0;
        float sweep = smooth(0, 5, t), start = left ? yaw + half : yaw - half, end = start + (left ? -2 : 2) * half * sweep;
        if (c.glow()) for (int k = 0; k < 3; k++) {
            float r = a.scale() * (.72F + k * .14F), y = .5F + k * .45F;
            Vec3 ring = at.add(0, y, 0);
            float trail = (left ? 1 : -1) * 1.1F;
            c.ring(ring, UP, r, .28F, Math.min(end, end + trail), Math.max(end, end + trail), tint, fade * .35F);
            c.ring(ring, UP, r, .06F, Math.min(start, end), Math.max(start, end), WHITE, fade * (sweep < 1 ? 1 : .7F));
        }
        if (c.soft()) for (int i = 0; i < 5; i++) {
            float angle = start + (end - start) * i / 4F, r = a.scale() * .85F;
            c.cloud(at.add(cos(angle) * r, .4 + t * .02, sin(angle) * r), .6F, .3F, .6F, i, t * .02F, fade * .35F * sweep, Shades.smoke(c, ASH, 0));
        }
    }
    private static void pulse(Canvas c, Active a, float t) {
        if (SetPieceClient.superseded(a, Set.of(Piece.WITHER_CANCEL, Piece.WITHER_DEATH), c.level.getGameTime())) return;
        float speed = (a.seed() & 1023) / 100F;
        if (speed <= 0) speed = WitherGeometry.PULSE_SPEED;
        float[] tint = tint(a.seed() >> 10 & 3);
        float r = (float) WitherGeometry.ripple(t, speed), reach = a.scale();
        if (r > reach + 1) return;
        float fade = 1 - smooth(reach * .8F, reach + 1, r);
        Vec3 at = a.origin().add(0, .1, 0);
        if ((a.seed() >> 12 & 1) == 1) {
            // A straight front (a fallen rib's aftershock): it rolls along z from its line, as wide as the floor there.
            double dir = Math.signum(a.target().z - a.origin().z), z = at.z + dir * r, off = z - WitherGeometry.floor().z;
            double half = Math.min((a.seed() >> 13) & 63, Math.sqrt(Math.max(0, WitherGeometry.RADIUS * WitherGeometry.RADIUS - off * off)));
            if (half < 1) return;
            Vec3 left = new Vec3(at.x - half, at.y, z), right = new Vec3(at.x + half, at.y, z), up = new Vec3(0, WitherGeometry.WAVE_HEIGHT * .6, 0);
            if (c.glow()) {
                c.line(left, right, .45F, tint, fade * .35F, fade * .35F);
                c.line(left.add(up), right.add(up), .06F, WHITE, fade * .8F, fade * .8F);
                c.line(left.add(0, 0, -dir * 1.4), right.add(0, 0, -dir * 1.4), .12F, tint, fade * .2F, fade * .2F);
            }
            if (c.soft()) {
                int n = Math.max(4, (int) (half * .7));
                for (int i = 0; i < n; i++) {
                    Vec3 puff = left.lerp(right, (i + hash(a.seed(), i) * .6) / n).add(0, .25, -dir * .8);
                    c.cloud(puff, .55F, .35F, .55F, i, t * .02F, fade * .32F, Shades.smoke(c, ASH, 0));
                }
            }
            return;
        }
        if (c.glow()) {
            c.ring(at, UP, r, .45F, 0, TWO_PI, tint, fade * .35F);
            c.ring(at.add(0, WitherGeometry.WAVE_HEIGHT * .6, 0), UP, r, .06F, 0, TWO_PI, WHITE, fade * .8F);
            c.ring(at, UP, Math.max(.1F, r - 1.4F), .12F, 0, TWO_PI, tint, fade * .2F);
        }
        if (c.soft()) {
            // Dust kicked up just behind the rolling front.
            int n = Math.min(28, 8 + (int) (r * 1.1F));
            for (int i = 0; i < n; i++) {
                float angle = i * TWO_PI / n + hash(a.seed(), i) * .3F;
                Vec3 puff = at.add(cos(angle) * (r - .8), .35, sin(angle) * (r - .8));
                c.cloud(puff, .55F, .35F, .55F, i, t * .02F, fade * .32F, Shades.smoke(c, ASH, 0));
            }
        }
    }
    private static void impact(Canvas c, Active a, float t) {
        float r = a.scale(), fade = 1 - smooth(r > 3 ? 8 : 4, a.piece().ticks, t);
        Vec3 at = a.origin();
        float[] tint = tint(phaseOf(a, c));
        if (c.glow()) {
            c.glow(at.add(0, .5, 0), r * (1.2F - .5F * smooth(0, 6, t)), WHITE, (1 - smooth(0, 8, t)) * .6F);
            c.ring(at, UP, r * (.4F + 1.4F * smooth(0, 14, t)), .3F, 0, TWO_PI, tint, fade * .6F);
            c.ring(at, UP, r * (.3F + 1.1F * smooth(0, 10, t)), .06F, 0, TWO_PI, WHITE, fade);
        }
        if (c.soft()) {
            // Scorched cracks radiating from the point of impact, and dust thrown out low.
            if (r > 2) for (int i = 0; i < 9; i++) {
                float angle = i * TWO_PI / 9 + hash(7, i);
                Vec3 end = at.add(cos(angle) * r * (.8 + hash(8, i) * .5), .02, sin(angle) * r * (.8 + hash(8, i) * .5));
                c.line(at.add(0, .02, 0), end, .12F, CHAR, fade * .8F, 0);
            }
            int n = r > 3 ? 12 : 6;
            for (int i = 0; i < n; i++) {
                float angle = i * TWO_PI / n + hash(9, i) * .4F, d = r * (.4F + .8F * smooth(0, 16, t));
                c.cloud(at.add(cos(angle) * d, .5 + t * .03, sin(angle) * d), .8F + t * .05F, .5F + t * .03F, .8F + t * .05F, i, t * .02F,
                        fade * .55F, Shades.smoke(c, ASH, 0));
            }
        }
    }
    private static void nova(Canvas c, Active a, float t) {
        if (!c.glow()) return;
        float[] tint = tint(phaseOf(a, c));
        float flash = 1 - smooth(0, 10, t), fade = 1 - smooth(4, 24, t);
        glowStar(c, a.origin(), 2.5F * fade + .3F, WHITE, fade);
        c.glow(a.origin(), 12 * flash + 2, WHITE, flash * .45F);
        horizonRays(c, a.origin(), WHITE, fade, .1F * fade + .02F, true);
        horizonRays(c, a.origin(), tint, fade * .4F, .35F * fade, true);
        c.ring(new Vec3(a.origin().x, WitherGeometry.floor().y + .1, a.origin().z), UP, t * 2.4F, .4F, 0, TWO_PI, tint, fade * .4F);
    }
    /** Rays from the star across the floor, each stopping at the first stone: the shadows behind cover are the safe places. */
    private static void horizonRays(Canvas c, Vec3 from, float[] col, float alpha, float width, boolean blaze) {
        int n = 72;
        Vec3[] edge = new Vec3[n + 1];
        double floorY = WitherGeometry.floor().y + .08;
        for (int i = 0; i <= n; i++) {
            double angle = i * Math.PI * 2 / n;
            Vec3 end = new Vec3(from.x + Math.cos(angle) * WitherGeometry.HORIZON_REACH, floorY, from.z + Math.sin(angle) * WitherGeometry.HORIZON_REACH);
            var hit = c.level.clip(new ClipContext(from, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
            Vec3 stop = hit.getType() == HitResult.Type.MISS ? end : hit.getLocation();
            edge[i] = new Vec3(stop.x, Math.max(floorY, stop.y), stop.z);
            if (i < n) {
                c.line(from, stop, width, col, alpha * (blaze ? 1 : .2F), alpha * (blaze ? .5F : .6F));
                c.glow(stop, blaze ? .5F : .18F, col, alpha * .6F);
            }
        }
        c.ribbon(edge, .08F, col, alpha * .7F, alpha * .7F);
    }
    private static void phase(Canvas c, Active a, float t) {
        int phase = a.seed();
        float[] tint = tint(phase);
        Vec3 ground = a.origin();
        float fade = 1 - smooth(10, 50, t);
        if (c.glow()) {
            for (int i = 0; i < 3; i++) {
                float k = Math.max(0, t - i * 4);
                c.ring(ground, UP, 2 + k * .9F, .35F, 0, TWO_PI, tint, fade * (1 - i * .25F) * .6F);
                c.ring(ground, UP, 2 + k * .9F, .07F, 0, TWO_PI, WHITE, fade * (1 - i * .25F));
            }
            Vec3 core = a.bound(c) instanceof RiftWitherEntity b ? b.core() : a.target();
            c.line(ground, core.add(0, 30 * smooth(0, 8, t), 0), 1.2F * fade, tint, fade * .25F, 0);
            glowStar(c, core, 2 * fade + .5F, WHITE, fade);
        }
        // The second phase: its armour plates are thrown off and crash to the floor.
        if (phase == 2 && c.solid() && a.bound(c) instanceof RiftWitherEntity b && t > 8) {
            float yaw = b.getYRot();
            for (int s = 0; s < 2; s++) {
                Vec3 shoulder = WitherGeometry.point(ground, yaw, WitherGeometry.ARENA_SCALE, (s == 0 ? -1 : 1) * 21, 52, -2);
                Vec3 out = shoulder.subtract(ground).multiply(1, 0, 1).normalize();
                float k = Math.min(t - 8, 22);
                double y = Math.max(WitherGeometry.floor().y + .3, shoulder.y + k * .35 - k * k * .045);
                Vec3 at = new Vec3(shoulder.x, y, shoulder.z).add(out.scale(k * .22));
                float spin = Math.min(t - 8, 20) * .18F * (s == 0 ? 1 : -1);
                float sink = smooth(42, 50, t);
                c.box(at.add(0, -sink * .5, 0), 1.1F, .3F, .9F, yaw * DEG_TO_RAD + s, spin, spin * .6F, PLATE, 1);
                c.box(at.add(0, .35 - sink * .5, 0), .8F, .25F, .7F, yaw * DEG_TO_RAD + s, spin, spin * .6F, rgb(0x6E6A62), 1);
            }
        }
    }
    private static void spires(Canvas c, Active a, float t) {
        if (SetPieceClient.superseded(a, CANCEL, c.level.getGameTime())) return;
        Vec3 from = a.origin(), mark = a.target();
        List<Vec3> line = WitherGeometry.spires(from, mark);
        if (line.isEmpty()) return;
        float windup = (a.seed() >> 4) > 0 ? a.seed() >> 4 : Move.SPIRES.windup, p = clamp(t / windup, 0, 1);
        float[] tint = tint(a.seed() & 15);
        Vec3 end = line.getLast();
        double floorY = WitherGeometry.floor().y + .05;
        // The crack runs out ahead of the spires and glows hotter as they come.
        Vec3 start = new Vec3(from.x, floorY, from.z).add(line.getFirst().subtract(from).multiply(1, 0, 1).normalize().scale(2));
        Vec3 tip = start.lerp(new Vec3(end.x, floorY, end.z), Math.min(1, p * 1.2));
        Vec3[] crack = new Vec3[16];
        Vec3 side = tip.subtract(start).normalize().cross(UP);
        for (int i = 0; i < 16; i++) crack[i] = start.lerp(tip, i / 15D).add(side.scale((hash(a.seed() + 3, i) - .5) * .5 * (i == 0 || i == 15 ? 0 : 1)));
        float crackFade = 1 - smooth(windup + line.size() * WitherGeometry.SPIRE_RATE, windup + line.size() * WitherGeometry.SPIRE_RATE + 16, t);
        if (c.soft()) c.ribbon(crack, .22F, CHAR, crackFade * .9F, crackFade * .9F);
        if (c.glow()) {
            c.ribbon(crack, .07F, tint, crackFade * (.4F + .6F * p), crackFade * (.4F + .6F * p));
            c.ribbon(crack, .02F, WHITE, crackFade * p, crackFade * p);
            if (t < windup) target(c, new Vec3(end.x, floorY, end.z), WitherGeometry.SPIRE_RADIUS + .3F, p, tint, (1 - smooth(windup - 2, windup, t)));
        }
        for (int i = 0; i < line.size(); i++) {
            float since = t - (windup + i * WitherGeometry.SPIRE_RATE);
            if (since < -3) continue;
            Vec3 base = line.get(i);
            Vec3 at = new Vec3(base.x, floorY, base.z);
            if (since < 0) {
                if (c.glow()) c.glow(at.add(0, .1, 0), .8F, tint, (since + 3) / 3 * .6F);
                continue;
            }
            float rise = smooth(0, 3, since), sink = smooth(WitherGeometry.SPIRE_LINGER - 8, WitherGeometry.SPIRE_LINGER, since);
            float h = WitherGeometry.SPIRE_HEIGHT * rise * (1 - sink) * (.85F + .3F * hash(a.seed() + 7, i));
            if (h <= .05F) continue;
            if (c.solid()) {
                float lean = (hash(a.seed() + 11, i) - .5F) * .5F;
                Vec3 tipAt = at.add(side.scale(lean)).add(0, h, 0);
                c.shard(at.add(0, -.3, 0), tipAt, WitherGeometry.SPIRE_RADIUS * .55F * (1 - sink * .5F), 5, i * 1.3F, BONE, 1);
                for (int s : new int[]{-1, 1}) {
                    Vec3 root = at.add(side.scale(s * .55)), small = root.add(side.scale(s * .5)).add(0, h * .5, 0);
                    c.shard(root.add(0, -.2, 0), small, .22F * (1 - sink), 4, i + s, mix(BONE, rgb(0x8A8270), .4F), 1);
                }
            }
            if (c.glow() && since < 8) {
                float flash = 1 - smooth(0, 8, since);
                c.ring(at.add(0, .1, 0), UP, WitherGeometry.SPIRE_RADIUS * (1 + since * .15F), .12F, 0, TWO_PI, tint, flash);
                c.glow(at.add(0, h * .4, 0), 1.2F, WHITE, flash * .35F);
            }
            if (c.soft() && since < 14) c.cloud(at.add(0, .4 + since * .03, 0), .7F + since * .05F, .4F, .7F + since * .05F, i, since * .03F,
                    (1 - smooth(0, 14, since)) * .5F, Shades.smoke(c, ASH, 0));
        }
    }

    // ================================================================ death

    private static void death(Canvas c, Active a, float t) {
        if (t > WitherGeometry.DETONATE + 2) return;
        Vec3 core = a.bound(c) instanceof RiftWitherEntity b ? WitherGeometry.core(b.getPosition(c.partial)) : a.target();
        float time = c.tick() % 24000 + c.tickPartial();
        if (!c.glow()) {
            if (c.soft() && t > WitherGeometry.IMPLODE - 10) {
                // Everything drawn in: dark smoke spiralling into the star.
                float k = smooth(WitherGeometry.IMPLODE - 10, WitherGeometry.DETONATE, t);
                for (int i = 0; i < 12; i++) {
                    float angle = i * TWO_PI / 12 + t * .15F, r = 7 * (1 - k) + .5F;
                    c.cloud(core.add(cos(angle) * r, sin(angle * 2) * r * .3, sin(angle) * r), .9F * (1 - k * .5F), .6F, .9F * (1 - k * .5F), i, t * .05F, .5F * k, Shades.smoke(c, CHAR, 0));
                }
            }
            return;
        }
        float thrash = smooth(0, 4, t) * (1 - smooth(26, 32, t));
        // Light cracks flicker across the dying body.
        if (thrash > 0) for (int i = 0; i < 4; i++) {
            int seed = (int) (t / 2) * 5 + i;
            Vec3 end = core.add((hash(seed, 1) - .5) * 6, (hash(seed, 2) - .4) * 6, (hash(seed, 3) - .5) * 6);
            c.bolt(core, end, seed, .5F, .05F, WHITE, thrash * .8F);
        }
        if (t >= WitherGeometry.RIBS_BURST && t < WitherGeometry.RIBS_BURST + 14) slamFlash(c, core, UP, t - WitherGeometry.RIBS_BURST, 3);
        // Beams breaking out through every fracture, more and longer as the star swells, drawn back in before it goes.
        float swell = smooth(WitherGeometry.RIBS_BURST, WitherGeometry.IMPLODE, t), drink = smooth(WitherGeometry.IMPLODE, WitherGeometry.DETONATE - 2, t);
        int beams = (int) (3 + swell * 13);
        for (int i = 0; i < beams; i++) {
            double yaw = hash(41, i) * Math.PI * 2, pitch = (hash(42, i) - .35) * 1.6;
            Vec3 dir = new Vec3(Math.cos(yaw) * Math.cos(pitch), Math.sin(pitch), Math.sin(yaw) * Math.cos(pitch));
            float born = WitherGeometry.RIBS_BURST + i * 3;
            float length = (8 + hash(43, i) * 20) * smooth(born, born + 10, t) * (1 - drink);
            if (length <= .05F) continue;
            float flicker = .75F + .25F * sin(time * .9F + i);
            Vec3 end = core.add(dir.scale(length));
            c.line(core, end, .6F, MINT, flicker * .3F, 0);
            c.line(core, end, .18F, WHITE, flicker * .9F, 0);
        }
        float starSize = .6F + 2.6F * swell;
        starSize = lerp(drink, starSize, .25F);
        glowStar(c, core, starSize, mix(MINT, WHITE, swell), 1);
        c.glow(core, starSize * 4, MINT, .2F + .2F * swell);
        if (drink > 0) {
            // Rings closing on the star, faster and faster.
            for (int i = 0; i < 4; i++) {
                float k = (t * .08F + i / 4F) % 1;
                c.ring(core, UP, 16 * (1 - k), .15F, 0, TWO_PI, WHITE, drink * k);
                c.ring(core, new Vec3(1, 0, 0), 12 * (1 - k), .1F, 0, TWO_PI, MINT, drink * k * .6F);
            }
        }
    }
    private static void detonate(Canvas c, Active a, float t) {
        Vec3 core = a.origin(), ground = a.target();
        float radius = a.scale();
        float flash = 1 - smooth(0, 12, t), shock = smooth(0, 30, t), fade = 1 - smooth(20, 60, t);
        if (c.glow()) {
            c.glow(core, 40 * flash + 4, WHITE, flash);
            c.glow(core, 10 + 20 * shock, MINT, fade * .25F);
            // The shock dome, and its foot racing across the floor.
            c.shell(core, radius * shock, radius * shock * .6F, radius * shock, PI, mix(WHITE, MINT, shock), fade * .45F, .05F, PLAIN, t * .01F);
            c.ring(ground.add(0, .15, 0), UP, radius * shock, 1.4F, 0, TWO_PI, MINT, fade * .7F);
            c.ring(ground.add(0, .25, 0), UP, radius * shock, .25F, 0, TWO_PI, WHITE, fade);
            c.ring(ground.add(0, .15, 0), UP, radius * smooth(4, 50, t) * .7F, .6F, 0, TWO_PI, VIOLET, (1 - smooth(30, 70, t)) * .5F);
            // A pillar of light to the vault, then embers drifting down.
            float pillar = 1 - smooth(4, 30, t);
            c.line(ground, ground.add(0, 60, 0), 3.5F * pillar, MINT, pillar * .5F, 0);
            c.line(ground, ground.add(0, 60, 0), 1F * pillar, WHITE, pillar, 0);
            if (t > 10) for (int i = 0; i < 60; i++) {
                float h1 = hash(71, i), h2 = hash(72, i), h3 = hash(73, i);
                float life = (t - 10 - h3 * 60);
                if (life < 0 || life > 80) continue;
                Vec3 at = ground.add((h1 - .5) * 50, 26 - life * .3 + sin(life * .1F + i) * .5, (h2 - .5) * 50);
                c.glow(at, .14F, i % 3 == 0 ? WHITE : MINT, sin(life / 80 * PI) * .8F);
            }
        }
        if (c.soft()) {
            // Smoke rolling out along the floor, and the scorch left where it stood.
            for (int i = 0; i < 28; i++) {
                float angle = i * TWO_PI / 28 + hash(81, i) * .2F, d = radius * .55F * smooth(0, 40, t) * (.7F + .3F * hash(82, i));
                c.cloud(ground.add(cos(angle) * d, 1 + hash(83, i), sin(angle) * d), 2.2F + t * .03F, 1.2F, 2.2F + t * .03F, i, t * .01F,
                        (1 - smooth(30, 110, t)) * .55F * smooth(0, 4, t), Shades.smoke(c, ASH, 0));
            }
            float scorch = smooth(2, 8, t) * (1 - smooth(120, 150, t));
            c.disc(ground.add(0, .03, 0), UP, 7, CHAR, scorch * .85F, 0);
            for (int i = 0; i < 12; i++) {
                float angle = i * TWO_PI / 12 + hash(84, i) * .3F;
                c.line(ground.add(0, .04, 0), ground.add(cos(angle) * (6 + hash(85, i) * 7), .04, sin(angle) * (6 + hash(85, i) * 7)), .18F, CHAR, scorch * .9F, 0);
            }
        }
    }

    // ================================================================ its other ways to fight

    /** A Breach Step's tear: half width and half height, tall enough for its body. */
    private static final float STEP_W = 2.3F, STEP_H = 4.6F;
    private static final Set<Piece> CAGE_ENDS = Set.of(Piece.WITHER_CAGE, Piece.WITHER_CANCEL, Piece.WITHER_PHASE, Piece.WITHER_DEATH, Piece.WITHER_BACKFIRE);

    /**
     * The Bone Cage: eight ribs standing round a fighter, curving in over them like a hand closing. Seed 0 holds someone
     * (until a later cage piece ends it), 2 is empty and crumbles, 1 shatters outward (a power broke it), 3 sinks.
     */
    private static void cage(Canvas c, Active a, float t) {
        int mode = a.seed();
        boolean ending = mode == 1 || mode == 3;
        if (!ending && SetPieceClient.superseded(a, CAGE_ENDS, c.level.getGameTime())) return;
        Vec3 center = a.origin();
        float rise = ending ? 1 : smooth(0, 4, t);
        float fade = mode == 2 ? 1 - smooth(10, 18, t) : mode == 3 ? 1 - smooth(0, 10, t) : mode == 1 ? 1 - smooth(4, 14, t) : 1;
        if (fade <= .01F) return;
        float burst = mode == 1 ? smooth(0, 10, t) : 0, sink = mode == 3 ? smooth(0, 10, t) : 0;
        int phase = phaseOf(a, c);
        for (Vec3 bar : WitherGeometry.cageBars(center)) {
            Vec3 in = center.subtract(bar).multiply(1, 0, 1).normalize();
            Vec3 base = bar.add(in.scale(-burst * 1.5)).add(0, -sink * 3.2, 0);
            Vec3[] pts = new Vec3[5];
            for (int i = 0; i < 5; i++) {
                float k = i / 4F, h = 3.4F * rise * k;
                // Bowed in over the fighter: up and inward, the tip leaning in by over a block.
                pts[i] = base.add(in.scale(1.5 * k * k * rise - burst * k * 2)).add(0, h + burst * k * .8, 0);
            }
            if (c.solid()) for (int i = 0; i < 4; i++) c.shard(pts[i], pts[i + 1], .2F - i * .035F, 5, i, i == 3 ? rgb(0xEFE8D2) : BONE, fade);
            if (c.glow()) {
                c.glow(pts[4], .35F, tint(phase), fade * .8F);
                c.line(pts[0], pts[4], .03F, tint(phase), fade * .4F, fade * .7F);
            }
        }
        if (c.glow()) {
            c.ring(center.add(0, .06, 0), UP, WitherGeometry.CAGE_RADIUS, .08F, 0, TWO_PI, BONE, fade * .6F);
            c.ring(center.add(0, 3.2 * rise, 0), UP, 1.7F, .05F, 0, TWO_PI, tint(phase), fade * .4F * (1 - burst));
            if (mode == 1) glowStar(c, center.add(0, 1.4, 0), 1.6F * (1 - burst) + .2F, WHITE, fade);
        }
    }
    /** A Starving Well (re-sent every other tick as it drifts): a black star in turning violet rings, drinking light; the ring beneath fills to its collapse. */
    /**
     * The wall it holds everyone back with while it speaks (wither/WitherSpeech): a ring of mint light on the floor round
     * the dais, ribs of light standing up from it and fading as they rise, a slow white band climbing them. Re-sent each
     * second, each one fading into the next; a negative scale is the wall coming down, sinking into the floor.
     */
    private static void hold(Canvas c, Active a, float t) {
        if (!c.glow()) return;
        boolean down = a.scale() < 0;
        float r = Math.abs(a.scale()), life = a.piece().ticks;
        float fade = down ? 1 - smooth(0, life, t) : smooth(0, 4, t) * (1 - smooth(life - 4, life, t)) + (t > life - 4 ? .0F : 0);
        float height = 4.5F * (down ? 1 - smooth(0, life * .7F, t) : 1);
        float time = c.time();
        Vec3 ground = flat(a.origin(), WitherGeometry.floor().y + .06);
        c.ring(ground, UP, r, .22F, 0, TWO_PI, MINT, .75F * fade);
        c.ring(ground, UP, r + .35F, .08F, 0, TWO_PI, WHITE, .5F * fade);
        int ribs = 36;
        for (int i = 0; i < ribs; i++) {
            float ang = i * TWO_PI / ribs + time * .004F;
            Vec3 foot = ground.add(cos(ang) * r, 0, sin(ang) * r);
            c.line(foot, foot.add(0, height, 0), .07F, i % 3 == 0 ? WHITE : MINT, .6F * fade, 0);
        }
        float band = (time * .03F) % 1;
        c.ring(ground.add(0, band * height, 0), UP, r, .1F, 0, TWO_PI, WHITE, .45F * fade * (1 - band));
    }

    // ================================================================ hard mode: its light falls on the Overworld

    /** How many streaks of its light fall round whoever sees it. */
    private static final int SCATTER_STREAKS = 70;

    /**
     * The Wither's first defeat, seen from the Overworld (wither/WitherTouch): a seam of mint light opens high over the
     * player, and the star's light falls out of it in long arcs to the land all round, each with a white-hot head and a
     * mint tail, landing with a flash, a ring on the ground and a thread of light that lingers and fades.
     */
    private static void scatter(Canvas c, Active a, float t) {
        if (!c.glow()) return;
        float life = a.piece().ticks, out = 1 - smooth(life - 40, life, t);
        Vec3 eye = a.origin(), cam = c.camera();
        int seed = a.seed();
        float yaw = hash(seed, 0) * TWO_PI;
        Vec3 along = new Vec3(cos(yaw), 0, sin(yaw)), across = new Vec3(-sin(yaw), 0, cos(yaw));
        Vec3 mid = eye.add(0, 90, 0).add(across.scale(-25));
        float open = smooth(0, 30, t), half = 70 * open, flick = .8F + .2F * sin(c.time() * .9F);
        c.line(mid.add(along.scale(-half)), mid.add(along.scale(half)), 1.4F, WHITE, out * flick, out * flick);
        c.line(mid.add(along.scale(-half * 1.1)), mid.add(along.scale(half * 1.1)), 4.5F, MINT, .35F * out, .35F * out);
        for (int i = 0; i < SCATTER_STREAKS; i++) {
            float start = 18 + hash(seed, i * 5 + 1) * 120, fall = 26 + hash(seed, i * 5 + 2) * 16;
            if (t < start) continue;
            Vec3 from = mid.add(along.scale((hash(seed, i * 5 + 3) * 2 - 1) * half));
            float ang = hash(seed, i * 5 + 4) * TWO_PI, reach = 22 + (float) Math.pow(hash(seed, i * 5 + 5), .7) * 95;
            double lx = eye.x + cos(ang) * reach, lz = eye.z + sin(ang) * reach;
            Vec3 land = new Vec3(lx, ground(lx, lz, eye.y), lz);
            float k = clamp((t - start) / fall, 0, 1);
            if (k < 1) {
                Vec3 head = arc(from, land, k);
                float w = (float) clamp(head.distanceTo(cam) * .012, .25, 2.2);
                c.line(arc(from, land, Math.max(0, k - .2F)), head, w, MINT, 0, .9F * out);
                c.line(arc(from, land, Math.max(0, k - .06F)), head, w * .45F, WHITE, .3F * out, out);
                c.glow(head, w * 2.2F, WHITE, out);
            } else {
                float since = t - start - fall, flash = 1 - smooth(0, 10, since), fade = (1 - smooth(10, 60, since)) * out;
                if (fade <= 0) continue;
                float w = (float) clamp(land.distanceTo(cam) * .012, .25, 2.2);
                Vec3 on = land.add(0, .1, 0);
                if (flash > 0) c.glow(on.add(0, 1, 0), w * 6 * flash, WHITE, flash * out);
                c.ring(on, UP, 1.5F + since * .35F, w * .6F, 0, TWO_PI, MINT, fade * .8F);
                c.line(on, on.add(0, 6 + 10 * (1 - fade), 0), w * .5F, MINT, fade * .7F, 0);
            }
        }
    }

    /** A falling arc from the seam to the land: across at an even pace, down faster as it goes. */
    private static Vec3 arc(Vec3 from, Vec3 land, float k) {
        return new Vec3(lerp(k, from.x, land.x), from.y + (land.y - from.y) * k * k, lerp(k, from.z, land.z));
    }

    /** The top of the ground at x, z as this client has it, or {@code fallback} where that chunk isn't loaded. */
    private static double ground(double x, double z, double fallback) {
        var level = net.minecraft.client.Minecraft.getInstance().level;
        if (level == null || !level.hasChunk(floor(x) >> 4, floor(z) >> 4)) return fallback;
        return level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, floor(x), floor(z));
    }

    private static void well(Canvas c, Active a, float t) {
        Vec3 at = a.origin();
        float age = a.seed() + t, k = clamp(age / WitherGeometry.WELL_LIFE, 0, 1), fade = 1 - smooth(2, 3, t);
        boolean last = age > WitherGeometry.WELL_LIFE - 14;
        float time = c.tick() % 24000 + c.tickPartial();
        if (c.solid()) c.sphere(at, .38F + .12F * k, DARK, 1);
        if (!c.glow()) return;
        glowStar(c, at, .5F + .2F * sin(time * .4F), VIOLET, fade);
        for (int i = 0; i < 3; i++) {
            Vec3 axis = new Vec3(sin(time * .05F + i * 2), 1.4, cos(time * .05F + i * 2)).normalize();
            c.ring(at, axis, .9F + i * .35F, .06F, 0, TWO_PI, i == 0 ? WHITE : VIOLET, fade * (.8F - i * .2F));
        }
        // Light drawn in from round it.
        for (int i = 0; i < 6; i++) {
            float u = (time * .06F + i / 6F) % 1, ang = i * TWO_PI / 6 + time * .02F;
            Vec3 from = at.add(cos(ang) * 3.5 * (1 - u), sin(ang * 2) * .6 * (1 - u), sin(ang) * 3.5 * (1 - u));
            c.glow(from, .15F, WHITE, fade * u);
        }
        Vec3 ground = flat(at, WitherGeometry.floor().y + .06);
        target(c, ground, a.scale(), k, last ? WHITE : VIOLET, fade * (last ? .7F + .3F * sin(time * 1.5F) : .7F));
        c.line(at, ground, .03F, VIOLET, fade * .5F, fade * .2F);
    }

    // ================================================================ the locks: hearts, ward, keys, mark, brood

    private static final float[] GLASS = rgb(0x9FF5DE), SLEEP = rgb(0x3B3346), KEY_SWITCH = rgb(0x7FE0FF), KEY_SEVER = rgb(0xD6B8FF),
            KEY_STOP = rgb(0xFFD36B), KEY_OVERLOAD = rgb(0xFF4A4A), KEY_CLEANSE = rgb(0x6FD6FF);
    private static float[] roleTint(int role) {
        BossLocks.Role[] roles = BossLocks.Role.values();
        return switch (roles[Math.floorMod(role, roles.length)]) {
            case SWITCH_OFF -> KEY_SWITCH; case SEVER -> KEY_SEVER; case STOP -> KEY_STOP; case OVERLOAD -> KEY_OVERLOAD;
            case CLEANSE -> KEY_CLEANSE; case BRACE, WALL -> MINT; case DODGE -> WHITE; default -> WHITE;
        };
    }
    /** The local player's awakened power, for the glints only they see. */
    private static net.minecraft.resources.ResourceLocation localPower() {
        var snap = com.jayptucker.heroesevolved.network.ClientPowerState.getSnapshot();
        if (snap == null) return null;
        return snap.abilities().stream().filter(x -> x.unlocked()).map(x -> x.abilityId()).findFirst().orElse(null);
    }

    /** The three hearts in their pylons, the ward they feed, and a glint on each one the local player's power answers. */
    private static void hearts(Canvas c, RiftWitherEntity b, Vec3 core, float alpha, float time) {
        var power = localPower();
        int alive = 0;
        for (int i = 0; i < 3; i++) {
            Vec3 at = WitherGeometry.heartCenter(i);
            int state = b.heartState(i);
            float level = b.heartLevel(i);
            if (state == 0) { if (b.heartMending(i)) forming(c, at, level, alpha, time, i); continue; }
            if (state == HungerHeart.WARDING) alive++;
            heart(c, at, state, level, tint(b.phase()), alpha, time, i);
            if (state == HungerHeart.WARDING && c.glow()) thread(c, at, core, .045F, MINT, alpha * .55F, time + i * 17);
            BossLocks.Lock lock = state == HungerHeart.WARDING ? BossLocks.Lock.SHIELD : state == HungerHeart.FEEDING ? BossLocks.Lock.ROOM_WEAPON : null;
            BossLocks.Key key = lock == null ? null : BossLocks.key(power, lock);
            if (key != null && c.glow()) glint(c, at, .85F, key, alpha, time);
        }
        if (b.warded()) ward(c, b, core, alive, alpha, time);
        if (b.phase() >= 3 && c.glow()) {
            BossLocks.Key key = BossLocks.key(power, BossLocks.Lock.WEAK_POINT);
            if (key != null) glint(c, core, 1.5F, key, alpha * .8F, time);
        }
    }
    // ================================================================ Claire (wither/ClaireCage)

    private static final float[] GOLD = rgb(0xFFD27A), BRASS = rgb(0xC9913E);

    /**
     * Claire's thread and the spool it runs through: gold from her chest down to the brass spool north of the dais, and
     * on into the star. Each drink runs a bright pulse up it from her to the star; cut, two frayed ends hang and the
     * spool is gone. The spool's health is an arc round its foot, and a glint shows if the local player's power answers
     * it. Read from the Wither's synced state (RiftWitherEntity.CLAIRE), so every client draws what the server keeps.
     */
    private static void claire(Canvas c, RiftWitherEntity b, Vec3 core, float alpha, float time) {
        Vec3 chest = WitherGeometry.claireChest(), spool = WitherGeometry.spool(), top = WitherGeometry.spoolTop();
        float h = WitherGeometry.SPOOL_SIZE[1], life = b.claireLife();
        float since = b.tickCount + c.tickPartial() - b.drinkStamp();
        if (b.claireCut()) {
            // Frayed ends, swaying: one from her chest, one from where the spool stood.
            if (c.glow()) {
                float sway = .25F * sin(time * .07F);
                thread(c, chest, chest.add(sway, -3.5, .2), .035F, GOLD, alpha * .5F, time);
                thread(c, spool.add(0, .1, 0), spool.add(-sway, .9, 0), .035F, GOLD, alpha * .4F, time + 9);
                c.glow(chest, .5F, GOLD, alpha * .25F);
            }
            return;
        }
        float level = b.spoolLevel();
        if (level > 0) {
            Vec3 mid = spool.add(0, h / 2, 0);
            float spin = time * .05F;
            if (c.solid()) {
                // Brass flanges and a wound core.
                c.block(net.minecraft.world.level.block.Blocks.WAXED_CUT_COPPER.defaultBlockState(), spool.add(0, .07, 0), .55F, .07F, .55F, spin, 0, 0);
                c.block(net.minecraft.world.level.block.Blocks.WAXED_CUT_COPPER.defaultBlockState(), spool.add(0, h - .07, 0), .55F, .07F, .55F, spin, 0, 0);
                c.block(net.minecraft.world.level.block.Blocks.GOLD_BLOCK.defaultBlockState(), mid, .3F, h / 2 - .1F, .3F, spin * 1.5F, 0, 0);
            }
            if (c.glow()) {
                c.helix(spool.add(0, .16, 0), h - .32F, .34F, .34F, 7, spin * 3, .025F, GOLD, alpha * .8F, 60);
                c.glow(mid, .9F, GOLD, alpha * .18F);
                // Its health: an arc round its foot that shortens as it breaks.
                c.ring(spool.add(0, .03, 0), UP, .8F, .05F, -HALF_PI, -HALF_PI + TWO_PI * Math.max(.02F, level), WHITE, alpha * .8F);
                int cracks = Math.round((1 - level) * 6);
                for (int i = 0; i < cracks; i++) {
                    double angle = hash(31, i) * TWO_PI;
                    Vec3 end = mid.add(cos((float) angle) * .5, (hash(37, i) - .5) * h, sin((float) angle) * .5);
                    c.bolt(mid, end, 41 + i, .08F, .02F, WHITE, alpha);
                }
                BossLocks.Key key = BossLocks.key(localPower(), BossLocks.Lock.SHIELD);
                if (key != null) glint(c, top.add(0, .4, 0), .5F, key, alpha, time);
            }
        }
        if (!c.glow()) return;
        // The thread: her chest to the spool, the spool to the star; dimmer as she is drunk dry.
        float strength = .45F + .55F * life;
        thread(c, chest, top, .04F, GOLD, alpha * strength, time);
        thread(c, top, core, .04F, GOLD, alpha * strength * .8F, time + 5);
        c.glow(chest, .45F + .2F * life, GOLD, alpha * .35F * strength);
        // A drink: a pulse from her chest down to the spool and up into the star, over a second.
        if (since >= 0 && since < 22) {
            float u = since / 22F;
            Vec3 at = u < .5F ? chest.lerp(top, u * 2) : top.lerp(core, (u - .5F) * 2);
            c.glow(at, .55F, WHITE, alpha * sin(u * PI));
            c.glow(at, 1.1F, GOLD, alpha * .5F * sin(u * PI));
            if (u > .9F) c.glow(core, 1.4F, GOLD, alpha * (1 - u) * 6);
        }
    }

    /** A heart: a double crystal of star glass, lit by its state; cracks spread through it as it is hurt. */
    private static void heart(Canvas c, Vec3 at, int state, float level, float[] tint, float alpha, float time, int seed) {
        boolean asleep = state == HungerHeart.DORMANT, feeding = state == HungerHeart.FEEDING;
        float bob = .05F * sin(time * .08F + seed), spin = time * (asleep ? .004F : .02F) + seed;
        Vec3 mid = at.add(0, bob, 0);
        float[] glass = asleep ? SLEEP : feeding ? WHITE : GLASS;
        if (c.solid()) {
            c.shard(mid, mid.add(0, .72, 0), .36F, 6, spin, glass, 1);
            c.shard(mid, mid.add(0, -.66, 0), .36F, 6, spin, glass, 1);
            // Two small satellite shards orbiting it.
            for (int i = 0; i < 2; i++) {
                float a = spin * 3 + i * PI;
                Vec3 p = mid.add(cos(a) * .62, .15 * sin(a * 2), sin(a) * .62);
                c.shard(p.add(0, -.14, 0), p.add(0, .16, 0), .07F, 4, a, glass, 1);
            }
        }
        if (!c.glow()) return;
        float[] col = feeding ? tint : MINT;
        // The star's light inside the glass: the crystal glows by its own light, not the sky's.
        if (!asleep) {
            c.shard(mid, mid.add(0, .72, 0), .37F, 6, spin, col, alpha * .45F);
            c.shard(mid, mid.add(0, -.66, 0), .37F, 6, spin, col, alpha * .45F);
        }
        glowStar(c, mid, asleep ? .22F : feeding ? .7F : .45F + .05F * sin(time * .3F + seed), col, alpha * (asleep ? .35F : 1));
        if (!asleep) {
            c.glow(mid, 1.6F, col, alpha * .18F);
            c.ring(mid, new Vec3(sin(spin), 1, cos(spin)).normalize(), .8F, .03F, 0, TWO_PI, col, alpha * .7F);
            // Its health: an arc round its foot that shortens as it breaks.
            c.ring(mid.add(0, -.8, 0), UP, .95F, .05F, -HALF_PI, -HALF_PI + TWO_PI * Math.max(.02F, level), WHITE, alpha * .8F);
            int cracks = Math.round((1 - level) * 8);
            for (int i = 0; i < cracks; i++) {
                double angle = hash(seed * 7, i) * TWO_PI;
                Vec3 end = mid.add(cos((float) angle) * .42, (hash(seed, i * 3) - .5) * 1.1, sin((float) angle) * .42);
                c.bolt(mid, end, seed * 13 + i, .1F, .022F, WHITE, alpha);
            }
        }
    }
    /** A broken heart re-forming: shards of light drawn in from round the cradle, closing as it nears whole. */
    private static void forming(Canvas c, Vec3 at, float level, float alpha, float time, int seed) {
        float r = 1.3F * (1 - level) + .15F;
        for (int i = 0; i < 6; i++) {
            float angle = i * TWO_PI / 6 + time * .05F + seed;
            Vec3 p = at.add(cos(angle) * r, sin(angle * 2) * r * .3, sin(angle) * r);
            if (c.solid()) c.shard(p, p.add(at.subtract(p).normalize().scale(.22)), .06F, 4, angle, GLASS, 1);
            if (c.glow()) c.glow(p, .18F, MINT, alpha * (.3F + .6F * level));
        }
        if (c.glow()) {
            c.ring(at, UP, r + .2F, .03F, 0, TWO_PI * level, MINT, alpha * .6F);
            c.glow(at, .4F * level, WHITE, alpha * level);
        }
    }
    /** The Star Ward: a lattice of light over its ribs, thinner for every heart that no longer feeds it. */
    private static void ward(Canvas c, RiftWitherEntity b, Vec3 core, int alive, float alpha, float time) {
        if (!c.glow()) return;
        float k = Math.max(.15F, alive / 3F);
        Vec3 ahead = WitherGeometry.forward(b.getYRot()), side = ahead.cross(UP);
        for (int i = 0; i < 6; i++) {
            float angle = i * PI / 6 + time * .006F;
            Vec3 axis = side.scale(cos(angle)).add(ahead.scale(sin(angle)));
            c.ring(core, axis, 3.3F, .025F + .02F * k, 0, TWO_PI, MINT, alpha * (.12F + .3F * k));
        }
        for (int j = -2; j <= 2; j++) {
            double y = j * 1.15;
            float r = (float) Math.sqrt(Math.max(.1, 3.3 * 3.3 - y * y));
            c.ring(core.add(0, y, 0), UP, r, .025F, 0, TWO_PI, MINT, alpha * (.1F + .22F * k));
        }
        // A shimmer climbing the lattice, and the light at its heart.
        float u = (time * .02F) % 1;
        float y = -3 + u * 6, r = (float) Math.sqrt(Math.max(.1, 3.3 * 3.3 - y * y));
        c.ring(core.add(0, y, 0), UP, r, .06F, 0, TWO_PI, WHITE, alpha * .35F * k * sin(u * PI));
        c.glow(core, 4.6F, MINT, alpha * .05F * k);
    }
    /** What only a player whose power answers the lock sees: a turning diamond of light round it, brighter for a strong key. */
    private static void glint(Canvas c, Vec3 at, float size, BossLocks.Key key, float alpha, float time) {
        float[] col = roleTint(key.role().ordinal());
        float k = key.strong() ? 1 : .55F, spin = time * .06F;
        for (int i = 0; i < 4; i++) {
            float a0 = spin + i * HALF_PI, a1 = a0 + HALF_PI;
            Vec3 p0 = at.add(cos(a0) * size * 1.5, 0, sin(a0) * size * 1.5), p1 = at.add(cos(a1) * size * 1.5, 0, sin(a1) * size * 1.5);
            c.line(p0, at.add(0, size * 1.7, 0), .02F, col, alpha * k * .8F, alpha * k * .3F);
            c.line(p0, at.add(0, -size * 1.7, 0), .02F, col, alpha * k * .8F, alpha * k * .3F);
            c.line(p0, p1, .025F, col, alpha * k, alpha * k);
        }
        c.glow(at.add(0, size * 1.9, 0), .12F, WHITE, alpha * k * (.6F + .4F * sin(time * .25F)));
    }
    /** An aimed key reaching a heart, in the colour of what it does: a short-circuit, a severed thread, a stopped clock, a red overload. */
    private static void key(Canvas c, Active a, float t) {
        float fade = 1 - smooth(6, 18, t), in = smooth(0, 2, t);
        float[] col = roleTint(a.seed() & 31);
        boolean strong = (a.seed() & (1 << 5)) != 0;
        BossLocks.Role role = BossLocks.Role.values()[Math.floorMod(a.seed() & 31, BossLocks.Role.values().length)];
        Vec3 from = a.origin(), to = a.target();
        if (c.glow()) {
            float width = strong ? .09F : .06F;
            switch (role) {
                case SWITCH_OFF, OVERLOAD -> { for (int i = 0; i < 3; i++) c.bolt(from, to, (int) (t / 2) * 11 + i * 29, .5F, width * (i == 0 ? 1 : .5F), i == 0 ? WHITE : col, fade * in); }
                case SEVER -> {
                    // The hunger's thread drawn out of the heart and cut through.
                    Vec3 mid = from.lerp(to, .5);
                    float gap = smooth(4, 12, t) * .6F;
                    c.line(from, mid.add(from.subtract(mid).normalize().scale(gap)), width, col, in * fade, in * fade);
                    c.line(mid.add(to.subtract(mid).normalize().scale(gap)), to, width, col, in * fade, in * fade);
                }
                case STOP -> {
                    c.line(from, to, width * .6F, col, in * fade * .6F, in * fade);
                    for (int i = 0; i < 12; i++) c.spoke(to, to.subtract(from).normalize(), i * TWO_PI / 12, .55F, .75F, .03F, col, fade);
                    c.ring(to, to.subtract(from).normalize(), .75F, .04F, 0, TWO_PI, col, fade);
                }
                default -> c.line(from, to, width, col, in * fade * .5F, in * fade);
            }
            glowStar(c, to, (strong ? .7F : .45F) * fade, col, fade);
            for (int i = 0; i < 2; i++) c.ring(to, UP, .5F + t * (.12F + i * .06F), .05F, 0, TWO_PI, col, fade * (1 - i * .4F));
        }
    }
    /** WITHER_CRACK on a heart: white fractures across it as a blow lands. */
    private static void heartCrack(Canvas c, Active a, float t) {
        float fade = 1 - smooth(2, 14, t);
        int cracks = Math.max(2, a.seed() - 8);
        Vec3 at = a.origin();
        for (int i = 0; i < cracks; i++) {
            double angle = hash(a.seed(), i) * TWO_PI;
            Vec3 end = at.add(cos((float) angle) * .55, (hash(i, a.seed()) - .5) * .9, sin((float) angle) * .55);
            c.bolt(at, end, a.seed() * 17 + i, .12F, .03F, WHITE, fade);
        }
        c.glow(at, .7F * fade, WHITE, fade * .6F);
    }
    /** A heart shattering (its shards thrown out of the cradle and a flash down its thread), or one re-forming (light closing in). */
    private static void heartBreak(Canvas c, Active a, float t) {
        Vec3 at = a.origin();
        boolean reform = (a.seed() & (1 << 3)) != 0;
        int state = a.seed() & 3;
        float fade = 1 - smooth(reform ? 4 : 12, reform ? 16 : 34, t);
        float[] col = state == HungerHeart.FEEDING ? EMBER : MINT;
        if (reform) {
            if (c.glow()) {
                for (int i = 0; i < 3; i++) c.ring(at, UP, Math.max(.05F, 1.6F - t * (.12F + i * .05F)), .06F, 0, TWO_PI, i == 0 ? WHITE : MINT, fade);
                glowStar(c, at, .6F * fade, WHITE, fade);
            }
            return;
        }
        if (c.solid()) for (int i = 0; i < 12; i++) {
            float h1 = hash(i, 71), h2 = hash(i, 93), h3 = hash(i, 17), fly = Math.min(t, 30);
            Vec3 dir = new Vec3(h1 - .5, h3 * .8, h2 - .5).normalize();
            Vec3 p = at.add(dir.scale(fly * .18)).add(0, -fly * fly * .006, 0);
            c.shard(p, p.add(dir.scale(.4)), .11F, 4, t * .3F + i, i % 3 == 0 ? WHITE : GLASS, 1);
        }
        if (c.glow()) {
            glowStar(c, at, 1.2F * fade + .2F, WHITE, fade);
            for (int i = 0; i < 3; i++) c.ring(at, UP, .4F + t * (.18F + i * .1F), .07F, 0, TWO_PI, i == 0 ? WHITE : col, fade * (1 - i * .3F));
            // The flash runs down its thread into the star.
            float u = clamp(t / 10, 0, 1);
            c.line(at, at.lerp(a.target(), u), .1F * fade, WHITE, fade, fade * .4F);
            c.glow(at.lerp(a.target(), u), .5F, col, fade);
        }
    }
    /** The Star Ward shattering off its ribs: the lattice bursts into glass that falls to the floor, with a white ring. */
    private static void wardBreak(Canvas c, Active a, float t) {
        Vec3 core = a.bound(c) instanceof RiftWitherEntity b ? b.core() : a.origin();
        float fade = 1 - smooth(20, 46, t);
        if (c.solid()) for (int i = 0; i < 26; i++) {
            float h1 = hash(i, 11), h2 = hash(i, 23), h3 = hash(i, 37), fly = Math.min(t, 40);
            Vec3 dir = new Vec3(h1 - .5, h3 - .3, h2 - .5).normalize();
            Vec3 p = core.add(dir.scale(3.3 + fly * .2)).add(0, -fly * fly * .007, 0);
            if (p.y < WitherGeometry.floor().y + .05) p = new Vec3(p.x, WitherGeometry.floor().y + .05, p.z);
            c.shard(p, p.add(dir.scale(.8 + h1 * .6)), .2F, 4, t * .2F + i, i % 4 == 0 ? WHITE : GLASS, fade);
        }
        if (c.glow()) {
            glowStar(c, core, 2.4F * fade + .3F, WHITE, fade);
            for (int i = 0; i < 4; i++) c.ring(core, i % 2 == 0 ? UP : new Vec3(.3, 1, .2).normalize(), 3.3F + t * (.3F + i * .15F), .1F, 0, TWO_PI, i == 0 ? WHITE : MINT, fade * (1 - i * .2F));
            c.glow(core, 7, MINT, fade * .2F);
        }
    }
    /** The Hunger Mark: a thread from the marked fighter to the star, its pulses flowing into the star; it snaps out of sight. */
    private static void mark(Canvas c, Active a, float t) {
        if (!c.glow()) return;
        var bound = a.bound(c);
        Vec3 from = bound == null ? a.origin() : bound.getPosition(c.partial).add(0, 1.1, 0), to = a.target();
        float time = c.tick() % 24000 + c.tickPartial(), fade = Math.min(smooth(0, 2, t), 1 - smooth(10, 14, t));
        if (a.seed() == 1) {
            // Snapped: both ends recoil and fade.
            float k = smooth(0, 10, t), out = 1 - k;
            Vec3 mid = from.lerp(to, .5);
            c.line(from, from.lerp(mid, .6 - .5 * k), .05F, VIOLET, out, 0);
            c.line(to, to.lerp(mid, .6 - .5 * k), .05F, VIOLET, out, 0);
            c.glow(from, .5F, WHITE, out);
            return;
        }
        boolean unseen = a.seed() == 2;
        thread(c, from, to, unseen ? .025F : .05F, VIOLET, fade * (unseen ? .35F : .9F), time);
        if (!unseen) for (int i = 0; i < 3; i++) {
            float u = (time * .04F + i / 3F) % 1;
            c.glow(from.lerp(to, u), .22F, rgb(0xFF6F8E), fade * sin(u * PI));
        }
        c.ring(from, UP, .5F + .05F * sin(time * .4F), .04F, 0, TWO_PI, VIOLET, fade);
    }
    /** A brood skeleton carrying bone back to it (a pale thread to the star), or climbing into its cage (bone drawn in, a flash). */
    private static void mend(Canvas c, Active a, float t) {
        boolean absorbed = (a.seed() & (1 << 4)) != 0;
        float time = c.tick() % 24000 + c.tickPartial();
        if (absorbed) {
            Vec3 core = a.bound(c) instanceof RiftWitherEntity b ? b.core() : a.target();
            float fade = 1 - smooth(4, 14, t);
            if (c.solid()) for (int i = 0; i < 6; i++) {
                Vec3 p = a.origin().lerp(core, Math.min(1, t / 8F)).add(cos(i + t) * .4, sin(i * 2F) * .4, sin(i + t) * .4);
                c.shard(p, p.add(0, .3, 0), .06F, 4, i, BONE, fade);
            }
            if (c.glow()) {
                glowStar(c, core, .9F * fade, BONE, fade);
                c.ring(core, UP, 1.2F + t * .2F, .06F, 0, TWO_PI, BONE, fade);
            }
            return;
        }
        if (!c.glow()) return;
        var bound = a.bound(c);
        Vec3 from = bound == null ? a.origin() : bound.getPosition(c.partial).add(0, 1.3, 0);
        float fade = Math.min(smooth(0, 2, t), 1 - smooth(10, 14, t));
        thread(c, from, a.target(), .05F, BONE, fade * .8F, time);
        c.glow(from, .55F, BONE, fade * (.7F + .3F * sin(time * .3F)));
        c.ring(from, UP, .45F, .04F, 0, TWO_PI, BONE, fade * .8F);
        for (int i = 0; i < 2; i++) {
            float u = (time * .05F + i * .5F) % 1;
            c.glow(from.lerp(a.target(), u), .2F, WHITE, fade * sin(u * PI) * .8F);
        }
    }
    /** A fighter a power carried out of the discharge: a shield flaring toward the star, or the white streak of a dodge. */
    private static void spared(Canvas c, Active a, float t) {
        if (!c.glow()) return;
        var bound = a.bound(c);
        Vec3 at = bound == null ? a.origin() : bound.getPosition(c.partial).add(0, 1, 0);
        Vec3 dir = a.target().subtract(at);
        dir = dir.lengthSqr() < 1e-4 ? UP : dir.normalize();
        float fade = 1 - smooth(8, 22, t);
        float[] col = roleTint(a.seed());
        for (int i = 0; i < 4; i++) c.ring(at.add(dir.scale(.9 + i * .18)), dir, 1.2F + i * .3F + t * .04F, .1F, 0, TWO_PI, i == 0 ? WHITE : col, fade * (1 - i * .2F));
        c.disc(at.add(dir.scale(.85)), dir, 1.2F + t * .03F, col, fade * .35F, fade * .1F);
        c.glow(at, 2.4F, WHITE, fade * .45F);
    }

    // ================================================================ primitives

    /** The star: layered light with three turning rings and spikes through it. */
    // ---------------------------------------------------------------- the Ossuary coming apart (wither/Ossuary)

    /**
     * An arc of the wall going into the breach: dust boils off it from its middle outward as the real stones leave
     * (the server takes them on the same {@link WitherGeometry#WALL_FALL}), and the breach's light cuts a jagged seam
     * from the wall's top to the floor where each stretch tears away.
     */
    private static void collapse(Canvas c, Active a, float t) {
        Vec3 middle = WitherGeometry.floor(), out = a.target().subtract(a.origin());
        double ring = WitherGeometry.RADIUS + 1.5, mid = Math.atan2(out.z, out.x), half = a.scale() / ring;
        float front = clamp(t / WitherGeometry.WALL_FALL, 0, 1), fade = 1 - smooth(a.piece().ticks - 18, a.piece().ticks, t);
        int n = 9;
        for (int i = 0; i < n; i++) {
            float u = i / (float) (n - 1) * 2 - 1;
            if (Math.abs(u) > front) continue;
            float since = t - Math.abs(u) * WitherGeometry.WALL_FALL;
            double angle = mid + u * half;
            Vec3 foot = new Vec3(middle.x + Math.cos(angle) * ring, middle.y, middle.z + Math.sin(angle) * ring);
            if (c.soft()) for (int k = 0; k < 3; k++) {
                float size = 1.7F + since * .08F + k * .5F;
                c.cloud(foot.add(out.scale(-.8 + k * .9)).add(0, 1.4 + k * 3 - since * .05 * k, 0), size, size * .8F, size, i * 3 + k, since * .015F,
                        fade * .6F * smooth(0, 4, since), Shades.smoke(c, ASH, 0));
            }
            if (c.glow() && since < 10) {
                Vec3 top = foot.add(0, WitherGeometry.WALL_HEIGHT + 1, 0);
                float live = 1 - since / 10F;
                c.bolt(top, foot, 31 * i + 5 + a.seed(), .6F, .1F * live, i % 2 == 0 ? MINT : WHITE, live * .9F);
                c.glow(foot.add(0, 5, 0), 3.5F * live, WHITE, live * .25F);
            }
        }
    }

    private static final net.minecraft.world.level.block.state.BlockState RIB_BONE = net.minecraft.world.level.block.Blocks.BONE_BLOCK.defaultBlockState(),
            RIB_MARROW = net.minecraft.world.level.block.Blocks.CALCITE.defaultBlockState();
    /**
     * The middle rib's lower length coming down along the rim. Its shadow on the floor shows where it will lie and
     * fills as it falls; the bone drops and topples on {@link WitherGeometry#ribFall}, the curve the server times the
     * real bone by; dust rolls off it where it lands.
     */
    private static void ribFall(Canvas c, Active a, float t) {
        int fall = Math.max(1, a.seed());
        Vec3 land = a.origin(), axis = WitherGeometry.floor();
        float side = (float) Math.signum(a.target().x - land.x);
        if (side == 0) side = 1;
        float k = clamp(t / fall, 0, 1);
        if (t < fall) {
            // Where it will lie: a crescent along the rim, white where the bone is about to be.
            if (c.glow()) {
                int n = 12;
                Vec3[] rim = new Vec3[n + 1];
                for (int i = 0; i <= n; i++) {
                    double z = (i / (double) n * 2 - 1) * WitherGeometry.FALLEN_HALF;
                    rim[i] = new Vec3(axis.x + side * Math.sqrt(WitherGeometry.FALLEN_R * WitherGeometry.FALLEN_R - z * z), axis.y + .06, axis.z + z);
                }
                c.ribbon(rim, 3F, VIOLET, .16F + .2F * k, .16F + .2F * k);
                c.ribbon(rim, 3F * k, WHITE, .5F * k, .5F * k);
            }
            if (c.solid()) {
                float[] f = WitherGeometry.ribFall(k);
                float length = WitherGeometry.RIB_BREAK - WitherGeometry.WALL_HEIGHT - 2, tip = f[2] * HALF_PI;
                Vec3 middle = new Vec3(axis.x + side * f[0], axis.y + f[1], axis.z);
                int n = 7;
                for (int i = 0; i < n; i++) {
                    float along = ((i + .5F) / n - .5F) * length, thick = 1.5F - .28F * Math.abs(along) / (length / 2);
                    c.block(i % 3 == 1 ? RIB_MARROW : RIB_BONE, middle.add(0, Math.cos(tip) * along, Math.sin(tip) * along), thick, length / n / 2 + .03F, thick, 0, tip, 0);
                }
            }
            return;
        }
        float since = t - fall, fade = 1 - smooth(4, a.piece().ticks - fall, since);
        if (c.glow()) c.glow(land.add(0, 1.5, 0), 7 * (1 - smooth(0, 6, since)) + .5F, WHITE, (1 - smooth(0, 6, since)) * .5F);
        if (c.soft()) for (int i = 0; i < 9; i++) {
            double z = (i / 8D * 2 - 1) * WitherGeometry.FALLEN_HALF;
            Vec3 at = new Vec3(axis.x + side * (Math.sqrt(WitherGeometry.FALLEN_R * WitherGeometry.FALLEN_R - z * z) - 1.5 - since * .12), axis.y + .8 + since * .04, axis.z + z);
            float size = 1.5F + since * .12F;
            c.cloud(at, size, size * .7F, size, i, since * .02F, fade * .6F, Shades.smoke(c, ASH, 0));
        }
    }

    /**
     * A sheet of the hide torn off the vault and drunk by the star: flakes leave from all round {@code origin} (the
     * vault's axis at the sheet's height, {@code scale} out from it), wheel inward faster and faster, and shrink to
     * nothing at the star, each with a thread of the star's light behind it.
     */
    private static void shed(Canvas c, Active a, float t) {
        int n = Math.clamp(a.seed(), 6, 48), salt = (int) Math.floor(a.origin().y * 7 + a.origin().x * 3);
        Vec3 star = a.target();
        float life = a.piece().ticks - 2;
        float[] tint = a.scale() > 8 ? EMBER : VIOLET;
        for (int i = 0; i < n; i++) {
            float delay = hash(salt + 3, i) * 8, k = clamp((t - delay) / (life - 8), 0, 1);
            if (k <= 0 || k >= 1) continue;
            double angle = hash(salt + 11, i) * TWO_PI, r = a.scale() * (.7 + .3 * hash(salt + 12, i));
            Vec3 from = a.origin().add(Math.cos(angle) * r, (hash(salt + 13, i) - .5) * 5, Math.sin(angle) * r);
            Vec3 at = shedAt(from, star, k), before = shedAt(from, star, Math.max(0, k - .07F));
            float size = (.5F + .55F * hash(salt + 14, i)) * (1 - k * k * .85F);
            if (c.solid()) c.box(at, size, size * .16F, size * .8F, i + t * .31F, i * 1.7F + t * .23F, 0, i % 4 == 0 ? DEEP : CHAR, 1);
            if (c.glow() && k > .12F) c.line(at, before, .05F + .05F * k, tint, .55F * (1 - k), 0);
        }
    }
    private static Vec3 shedAt(Vec3 from, Vec3 star, float k) {
        double e = k * k, turn = e * 1.3;
        Vec3 off = from.subtract(star);
        return star.add(new Vec3(off.x * Math.cos(turn) - off.z * Math.sin(turn), off.y, off.x * Math.sin(turn) + off.z * Math.cos(turn)).scale(1 - e));
    }

    // ---------------------------------------------------------------- the moves that use the broken room

    /** A flat band of light on the floor round {@code centre}, between two compass angles (x = cos, z = sin). */
    private static void floorArc(Canvas c, Vec3 centre, float radius, float width, float from, float to, float[] col, float alpha) {
        c.ring(centre, UP, radius, width, HALF_PI - to, HALF_PI - from, col, alpha);
    }

    /**
     * The floor's current lines toward a gap: rays from the gap's mouth across the floor, and on each, block by block,
     * whether the air runs there or stone shelters it ({@link WitherGeometry#lee}, the server's own test). Found twice
     * a second, so a wall a power raises mid-tide shows its shelter at once.
     */
    private static final int FLOW_LINES = 40;
    private static final double[][] FLOW_RAY = new double[FLOW_LINES][3];
    private static final boolean[][] FLOW_OPEN = new boolean[FLOW_LINES][];
    /** On each ray, how far out the current meets a pocket of still air: the far edge of a shelter. */
    private static final double[][] FLOW_BOW = new double[FLOW_LINES][];
    private static int flowGap = -1;
    private static long flowStamp = -1000;
    private static void flow(Canvas c, int gap) {
        long now = c.level.getGameTime();
        if (flowGap == gap && now >= flowStamp && now - flowStamp < 10) return;
        flowGap = gap; flowStamp = now;
        Vec3 floor = WitherGeometry.floor(), mouth = WitherGeometry.gap(gap), m = mouth.subtract(floor).multiply(1, 0, 1);
        double inward = Math.atan2(-m.z, -m.x), r = WitherGeometry.RADIUS - .6;
        for (int k = 0; k < FLOW_LINES; k++) {
            double angle = inward + ((k + .5) / FLOW_LINES * 2 - 1) * 1.08, dx = Math.cos(angle), dz = Math.sin(angle);
            double b = m.x * dx + m.z * dz, disc = b * b - (m.lengthSqr() - r * r);
            if (disc <= 1) { FLOW_OPEN[k] = null; FLOW_BOW[k] = null; continue; }
            double near = -b - Math.sqrt(disc), far = -b + Math.sqrt(disc);
            FLOW_RAY[k][0] = dx; FLOW_RAY[k][1] = dz; FLOW_RAY[k][2] = near;
            boolean[] open = new boolean[(int) (far - near) + 1];
            for (int n = 0; n < open.length; n++) open[n] = !WitherGeometry.lee(c.level, new Vec3(mouth.x + dx * (near + n), floor.y, mouth.z + dz * (near + n)), gap);
            FLOW_OPEN[k] = open;
            double[] bows = new double[4];
            int found = 0;
            for (int n = 2; n < open.length - 1 && found < bows.length; n++) if (open[n] && !open[n - 1] && open[n + 1]) bows[found++] = near + n - .35;
            FLOW_BOW[k] = found == 0 ? null : java.util.Arrays.copyOf(bows, found);
        }
    }

    private static Vec3 flowPoint(Vec3 mouth, double y, int ray, double out) {
        return new Vec3(mouth.x + FLOW_RAY[ray][0] * out, y, mouth.z + FLOW_RAY[ray][1] * out);
    }

    /** Whether ray {@code k} has a bow within reach of {@code out}: the same pocket seen from the next line over. */
    private static double flowNeighbour(int k, double out) {
        if (k < 0 || k >= FLOW_LINES || FLOW_BOW[k] == null) return -1;
        for (double e : FLOW_BOW[k]) if (Math.abs(e - out) < 2.5) return e;
        return -1;
    }

    /**
     * The Undertow's air. The fallen arc's rim lights from its middle outward ({@code fill}) with teeth of light bent
     * out over the dark, and arcs of light close on the gap across the floor. The floor carries the current itself:
     * lines from every part of the room converging on the gap, with bright lengths running down them, faster and
     * brighter with {@code strength}; streaks of air run with them at the height a body stands. Wherever stone would
     * shelter a fighter the lines break and the air is still, and the current stands off the far edge of that pocket
     * in a bow of light: the shelter is the dark the bow encloses.
     */
    private static void tide(Canvas c, int gap, float time, float strength, float fill, float[] tint, float alpha) {
        if (!c.glow() || gap < 0 || gap >= WitherGeometry.BREACHES.length || alpha <= .01F) return;
        Vec3 floor = WitherGeometry.floor(), mouth = WitherGeometry.gap(gap), ground = floor.add(0, .08, 0);
        float[] arc = WitherGeometry.BREACHES[gap];
        float mid = (float) Math.toRadians((arc[0] + arc[1]) / 2), half = (float) Math.toRadians((arc[1] - arc[0]) / 2);
        float rim = (float) WitherGeometry.RADIUS + .4F;
        floorArc(c, ground, rim, .15F, mid - half, mid + half, tint, alpha * .7F);
        floorArc(c, ground, rim, .4F, mid - half * fill, mid + half * fill, WHITE, alpha * (.55F + .45F * strength));
        floorArc(c, ground, rim + .3F, 2.4F, mid - half * fill, mid + half * fill, tint, alpha * (.2F + .25F * strength));
        int teeth = 13;
        for (int i = 0; i < teeth; i++) {
            float u = i / (float) (teeth - 1) * 2 - 1;
            if (Math.abs(u) > fill + .01F) continue;
            float angle = mid + u * half * .94F;
            Vec3 foot = ground.add(cos(angle) * rim, 0, sin(angle) * rim);
            float tall = (4 + 4 * hash(gap * 7 + 3, i)) * (.5F + .5F * strength), lean = 1.5F + 3.5F * strength + sin(time * .5F + i * 1.9F) * .5F;
            c.line(foot, foot.add(cos(mid) * lean, tall, sin(mid) * lean), .12F + .1F * strength, i % 2 == 0 ? WHITE : tint, alpha, 0);
        }
        c.glow(mouth.add(0, 3, 0), 7 + 4 * strength, DEEP, alpha * .55F * fill);
        // Arcs of light closing on the gap: which way everything is about to go.
        Vec3 at = new Vec3(mouth.x, ground.y, mouth.z);
        float pace = .014F + .03F * strength;
        for (int i = 0; i < 5; i++) {
            float k = (time * pace + i / 5F) % 1, r = 5 + (1 - k) * 34;
            floorArc(c, at, r, .12F + .3F * k, mid + PI - .5F, mid + PI + .5F, i % 2 == 0 ? WHITE : tint, alpha * (.25F + .75F * strength) * sin(k * PI) * .6F);
        }
        // The current on the floor, broken wherever stone shelters.
        flow(c, gap);
        float speed = .3F + .95F * strength, length = 1.6F + 3 * strength, faint = alpha * (.09F + .13F * strength);
        for (int k = 0; k < FLOW_LINES; k++) {
            boolean[] open = FLOW_OPEN[k];
            if (open == null || open.length < 4) continue;
            double dx = FLOW_RAY[k][0], dz = FLOW_RAY[k][1], near = FLOW_RAY[k][2];
            int start = -1;
            // Where the current meets stone it stands off in a bow, joined from line to line: the outline of the still
            // air behind each pillar, stump and fallen arc.
            if (FLOW_BOW[k] != null) for (double d : FLOW_BOW[k]) {
                float lit = alpha * (.3F + .5F * strength), wide = .07F + .06F * strength;
                Vec3 here = flowPoint(mouth, ground.y + .03, k, d);
                double next = flowNeighbour(k + 1, d);
                if (next >= 0) c.line(here, flowPoint(mouth, ground.y + .03, k + 1, next), wide, WHITE, lit, lit);
                else if (flowNeighbour(k - 1, d) < 0) {
                    Vec3 across = new Vec3(-dz, 0, dx).scale(d * 1.08 / FLOW_LINES);
                    c.line(here.subtract(across), here.add(across), wide, WHITE, lit, lit);
                }
            }
            for (int n = 0; n <= open.length; n++) {
                boolean on = n < open.length && open[n];
                if (on && start < 0) start = n;
                if (on || start < 0) continue;
                if (n - 1 > start) c.line(new Vec3(mouth.x + dx * (near + start), ground.y, mouth.z + dz * (near + start)),
                        new Vec3(mouth.x + dx * (near + n - 1), ground.y, mouth.z + dz * (near + n - 1)), .05F, tint, faint, faint);
                start = -1;
            }
            double span = open.length + 4;
            for (int j = 0; j < 3; j++) {
                double run = (time * speed + (hash(gap * 13 + k, j) + j / 3D) * span) % span, head = open.length - 1 - run, tail = head + length;
                if (head < 0 || tail > open.length - 1) continue;
                boolean clear = true;
                for (int n = (int) head; n <= (int) Math.ceil(tail) && clear; n++) clear = open[n];
                if (!clear) continue;
                float glint = (float) Math.min(1, Math.min(head, open.length - 1 - tail) / 3 + .25);
                c.line(new Vec3(mouth.x + dx * (near + tail), ground.y + .02, mouth.z + dz * (near + tail)),
                        new Vec3(mouth.x + dx * (near + head), ground.y + .02, mouth.z + dz * (near + head)),
                        .09F + .09F * strength, (k + j) % 3 == 0 ? WHITE : tint, 0, alpha * glint * (.55F + .45F * strength));
            }
        }
        // The air itself, at the height a body stands.
        float run = 8 + 6 * strength, flow = .15F + .55F * strength, streak = 1.2F + 3.2F * strength;
        double edge = WitherGeometry.RADIUS - .2;
        for (int i = 0; i < 150; i++) {
            double a0 = hash(gap * 31 + 5, i) * TWO_PI, r0 = Math.sqrt(hash(gap * 31 + 6, i)) * (WitherGeometry.RADIUS - .5);
            Vec3 base = floor.add(Math.cos(a0) * r0, .25 + hash(gap * 31 + 7, i) * 2, Math.sin(a0) * r0);
            Vec3 dir = WitherGeometry.undertow(base, gap);
            if (dir == Vec3.ZERO) continue;
            float k = (time * flow / run + hash(gap * 31 + 8, i)) % 1;
            Vec3 p = base.add(dir.scale((k - .5) * run)), off = p.subtract(floor);
            double out = off.horizontalDistance();
            if (out > edge) {
                // Past the rim only where the wall has gone: out through the gap.
                double turn = Math.atan2(off.z, off.x) - mid;
                turn -= TWO_PI * Math.round(turn / TWO_PI);
                if (Math.abs(turn) > half * .9 || out > WitherGeometry.RADIUS + 5) continue;
            } else if (WitherGeometry.lee(c.level, new Vec3(p.x, floor.y, p.z), gap)) continue;
            c.line(p, p.add(dir.scale(streak)), .05F + .05F * strength, i % 3 == 0 ? WHITE : tint, 0, alpha * sin(k * PI) * (.4F + .55F * strength));
        }
    }

    /**
     * The tide while it holds: the same air at full strength, grit and splinters of the room torn loose and flying for
     * the gap, dust streaming out through it, and sparks under its claws where it clings.
     */
    private static void undertow(Canvas c, Active a, float t) {
        if (SetPieceClient.superseded(a, CANCEL, c.level.getGameTime())) return;
        int gap = a.seed() & 15;
        float k = WitherGeometry.tide(t);
        if (gap >= WitherGeometry.BREACHES.length || k <= .01F) return;
        float[] tint = tint(a.seed() >> 4);
        tide(c, gap, t + 200, k, 1, tint, k);
        Vec3 floor = WitherGeometry.floor(), mouth = WitherGeometry.gap(gap);
        if (c.solid()) for (int i = 0; i < 44; i++) {
            double a0 = hash(77 + gap, i) * TWO_PI, r0 = Math.sqrt(hash(78 + gap, i)) * (WitherGeometry.RADIUS - 2);
            Vec3 base = floor.add(Math.cos(a0) * r0, 0, Math.sin(a0) * r0), dir = WitherGeometry.undertow(base, gap);
            if (dir == Vec3.ZERO) continue;
            float life = 26 + 20 * hash(79 + gap, i), u = ((t + hash(80 + gap, i) * life) % life) / life;
            Vec3 at = base.add(dir.scale(u * u * 22)).add(0, .2 + u * 1.6 + sin(u * 9 + i) * .15, 0);
            if (at.subtract(mouth).horizontalDistanceSqr() < 4 || base.subtract(mouth).horizontalDistance() < u * u * 22
                    || WitherGeometry.lee(c.level, new Vec3(base.x, floor.y, base.z), gap)) continue;
            float size = (.13F + .2F * hash(81 + gap, i)) * k;
            c.box(at, size, size * .5F, size * .8F, i + t * .4F, i * 1.3F + t * .31F, 0, i % 3 == 0 ? BONE : i % 3 == 1 ? CHAR : ASH, 1);
        }
        if (c.soft()) {
            Vec3 in = floor.subtract(mouth).multiply(1, 0, 1).normalize(), side = in.cross(UP);
            for (int i = 0; i < 7; i++) {
                float u = (t * .03F + i / 7F) % 1;
                Vec3 at = mouth.add(in.scale(3 + (1 - u) * 13)).add(side.scale((hash(90 + gap, i) - .5) * 14 * (1 - u * .6))).add(0, .7 + u, 0);
                c.cloud(at, 1.2F + u, .6F, 1.2F + u, i, t * .02F, k * .3F * sin(u * PI), Shades.smoke(c, ASH, 0));
            }
        }
        if (c.glow() && a.bound(c) instanceof RiftWitherEntity b) {
            Vec3 feet = b.getPosition(c.partial());
            Vec3 drag = WitherGeometry.undertow(feet, gap);
            for (int s = 0; s < 2; s++) {
                Vec3 hand = WitherGeometry.hand(feet, b.yBodyRot, s);
                Vec3 claw = new Vec3(hand.x, floor.y + .1, hand.z).add(WitherGeometry.forward(b.yBodyRot).scale(1.6));
                c.glow(claw, .45F + .25F * sin(t * 2.3F + s * 2), WHITE, k * .6F);
                for (int j = -1; j <= 1; j++) c.line(claw.add(drag.cross(UP).scale(j * .28)), claw.add(drag.cross(UP).scale(j * .28)).add(drag.scale(1.2 + .5 * sin(t * .9F + j))), .05F, tint, k * .85F, 0);
            }
        }
    }

    /**
     * Vaultfall's band on the floor, drawn as the rib's own shadow: two bright edges the whole length of the chord,
     * a faint wash between them, and rungs across it that light from each rim inward as {@code p} fills, the order
     * its lengths will land in.
     */
    private static void vaultBand(Canvas c, int rib, float p, float[] tint, float alpha) {
        if (alpha <= .01F) return;
        Vec3 floor = WitherGeometry.floor();
        double y = floor.y + .07, line = WitherGeometry.vaultLine(rib), chord = WitherGeometry.vaultChord(rib), half = WitherGeometry.VAULT_HALF;
        if (c.soft()) {
            Vec3 a = new Vec3(floor.x - chord, y - .02, line - half), b = new Vec3(floor.x + chord, y - .02, line - half);
            Vec3 d = new Vec3(floor.x - chord, y - .02, line + half), e = new Vec3(floor.x + chord, y - .02, line + half);
            c.tri(a, d, e, CHAR, alpha * .35F, alpha * .35F, alpha * .35F);
            c.tri(a, e, b, CHAR, alpha * .35F, alpha * .35F, alpha * .35F);
        }
        if (!c.glow()) return;
        for (int s : new int[]{-1, 1}) {
            Vec3 rim = new Vec3(floor.x + s * chord, y, line), mid = new Vec3(floor.x, y, line), to = rim.lerp(mid, p);
            for (int side : new int[]{-1, 1}) {
                Vec3 out = new Vec3(0, 0, side * half);
                // The whole length is marked from the first tick: where it lands never changes after that.
                c.line(rim.add(out), mid.add(out), .3F, tint, alpha * .9F, alpha * .9F);
                c.line(rim.add(out), mid.add(out), .09F, WHITE, alpha * .8F, alpha * .8F);
                c.line(rim.add(out), to.add(out), .34F, WHITE, alpha, alpha);
            }
            // Lit from the rim to the front; a faint wash ahead of it.
            Vec3 a = rim.add(0, 0, -half), b = rim.add(0, 0, half), d = to.add(0, 0, half), e = to.add(0, 0, -half);
            Vec3 f = mid.add(0, 0, half), g = mid.add(0, 0, -half);
            float lid = alpha * (.2F + .16F * p);
            c.tri(a, b, d, tint, lid, lid, lid);
            c.tri(a, d, e, tint, lid, lid, lid);
            c.tri(e, d, f, tint, alpha * .15F, alpha * .15F, alpha * .15F);
            c.tri(e, f, g, tint, alpha * .15F, alpha * .15F, alpha * .15F);
            for (double x = chord - 1; x > 0; x -= 3) {
                float lit = smooth((float) (chord - x) / (float) chord - .04F, (float) (chord - x) / (float) chord + .04F, p);
                Vec3 at = new Vec3(floor.x + s * x, y + .01, line);
                c.line(at.add(0, 0, -half), at.add(0, 0, half), .16F + .16F * lit, lit > .5F ? WHITE : tint, alpha * (.6F + .4F * lit), alpha * (.6F + .4F * lit));
            }
            c.line(to.add(0, .02, -half), to.add(0, .02, half), .4F, WHITE, alpha, alpha);
        }
    }

    /**
     * A rib torn out of the vault and falling. It comes down as the lengths it breaks into, each on the vault's own
     * curve and the fall the server times its blows by ({@link WitherGeometry#vault}, {@link WitherGeometry#vaultFallen}),
     * tumbling a little apart; the lengths over the rim strike first and the crown last, each with a flash, a ring on
     * the floor, splinters thrown to both sides and dust that hangs along the whole line.
     */
    private static void vaultfall(Canvas c, Active a, float t) {
        int index = (a.seed() & 15) % WitherGeometry.VAULT_RIBS.length, rib = WitherGeometry.VAULT_RIBS[index];
        float[] tint = tint(a.seed() >> 4);
        Vec3 floor = WitherGeometry.floor();
        double line = WitherGeometry.vaultLine(rib), fallen = WitherGeometry.vaultFallen(t);
        if (t < WitherGeometry.VAULT_DROP + 1) vaultBand(c, rib, 1, WHITE, (.55F + .45F * sin(t * 2.4F)) * (1 - smooth(WitherGeometry.VAULT_DROP - 2, WitherGeometry.VAULT_DROP + 1, t)));
        int n = 14;
        for (int s : new int[]{-1, 1}) for (int i = 0; i < n; i++) {
            double[] p0 = WitherGeometry.vault(rib, i / (double) n), p1 = WitherGeometry.vault(rib, (i + 1) / (double) n);
            double mx = (p0[0] + p1[0]) / 2, my = (p0[1] + p1[1]) / 2, dx = p1[0] - p0[0], dy = p1[1] - p0[1];
            if (mx > WitherGeometry.vaultChord(rib) + 1) continue;      // its seat on the wall stays where it was torn
            int salt = index * 97 + (s + 1) * 13;
            float lands = (float) Math.sqrt(2 * my / WitherGeometry.VAULT_G), wobble = hash(salt, i) - .5F, since = t - lands;
            Vec3 ground = new Vec3(floor.x + s * mx, floor.y, line);
            if (since < 0 && c.solid()) {
                float thick = 1.3F - .35F * i / n;
                Vec3 at = new Vec3(ground.x + wobble * t * .05, floor.y + my - fallen, line + (hash(salt + 1, i) - .5) * t * .07);
                c.block(i % 3 == 1 ? RIB_MARROW : RIB_BONE, at, (float) Math.hypot(dx, dy) / 2 + .06F, thick, thick,
                        wobble * t * .03F, (hash(salt + 2, i) - .5F) * t * .04F, (float) Math.atan2(dy, s * dx) + wobble * t * .05F);
                continue;
            }
            if (since < 0) {
                if (!c.glow()) continue;
                // Its hot edge and the streak of its fall.
                Vec3 at = new Vec3(ground.x + wobble * t * .05, floor.y + my - fallen, line + (hash(salt + 1, i) - .5) * t * .07);
                Vec3 along = new Vec3(s * dx, dy, 0).normalize().scale(Math.hypot(dx, dy) / 2);
                c.line(at.subtract(along), at.add(along), .16F, WHITE, .8F, .8F);
                c.line(at.subtract(along), at.add(along), .7F, tint, .3F, .3F);
                if (t > 1) c.line(at, at.add(0, Math.min(fallen, 2 + t * .9), 0), .25F, tint, .45F, 0);
                continue;
            }
            if (c.glow() && since < 10) {
                float live = 1 - since / 10;
                c.glow(ground.add(0, .8, 0), 3 * live + .4F, WHITE, live * live * .7F);
                c.ring(ground.add(0, .08, 0), UP, .8F + since * .4F, .1F, 0, TWO_PI, tint, live * .8F);
            }
            if (c.solid() && since < 18) for (int j = -1; j <= 1; j += 2) {
                // Splinters: two lumps of the bone thrown out to either side of the line, turning as they go.
                float fly = since, h = .8F + fly * (.34F + .1F * hash(salt + 3, i)) - fly * fly * .03F;
                if (h < .2F) continue;
                Vec3 at = ground.add(wobble * fly * .1, h, j * (1.2 + fly * (.22 + .1 * hash(salt + 4, i))));
                c.block(i % 2 == 0 ? RIB_BONE : RIB_MARROW, at, .42F, .3F, .34F, fly * .3F * j, fly * .23F + i, wobble * 3);
            }
            if (c.soft() && since < 24) {
                // Small puffs thrown out each side of the line, not one bank of fog over it.
                float size = .8F + since * .055F, out = (i % 2 == 0 ? 1 : -1) * (1.1F + since * .07F);
                c.cloud(ground.add(wobble, .5 + since * .04, out), size, size * .5F, size, i + s, since * .02F, (1 - smooth(6, 24, since)) * .4F, Shades.smoke(c, ASH, 0));
            }
        }
    }

    private static void glowStar(Canvas c, Vec3 at, float radius, float[] tint, float alpha) {
        if (radius <= .01F || alpha <= .003F) return;
        float time = c.tick() % 24000 + c.tickPartial();
        c.glow(at, radius * 2.4F, tint, alpha * .22F);
        c.glow(at, radius * .75F, WHITE, alpha * .7F);
        for (int i = 0; i < 3; i++) {
            Vec3 axis = new Vec3(cos(time * .035F + i * 2), sin(time * .025F + i), sin(time * .035F + i * 2)).normalize();
            c.ring(at, axis, radius, .02F + radius * .015F, 0, TWO_PI, tint, alpha * .8F);
            c.line(at.subtract(axis.scale(radius * 1.6)), at.add(axis.scale(radius * 1.6)), .015F + radius * .01F, WHITE, 0, alpha * .8F);
        }
    }
    private static void thread(Canvas c, Vec3 from, Vec3 to, float width, float[] tint, float alpha, float time) {
        Vec3[] points = new Vec3[13];
        Vec3 side = to.subtract(from).normalize().cross(UP);
        for (int i = 0; i < 13; i++) {
            float p = i / 12F;
            points[i] = from.lerp(to, p).add(side.scale(sin(p * PI) * sin(p * PI * 3 + time * .08F) * .14));
        }
        c.ribbon(points, width * 3, tint, alpha * .15F, alpha * .15F);
        c.ribbon(points, width, tint, alpha * .75F, alpha * .75F);
        c.ribbon(points, width * .2F, WHITE, alpha * .85F, alpha * .85F);
    }
}

package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.CoatTiles;
import com.jayptucker.heroesevolved.client.PartModel;
import com.jayptucker.heroesevolved.client.PartModel.Matter;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.shapeshift.PartKind;
import com.jayptucker.heroesevolved.shapeshift.PartKind.Slot;
import com.jayptucker.heroesevolved.shapeshift.SeenParts;
import com.jayptucker.heroesevolved.shapeshift.ShapeshiftForm;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static net.minecraft.util.Mth.*;

/**
 * What the parts do, drawn by three colours that always mean the same thing: <b>clay</b> is something changing, <b>seam</b>, dark and
 * red-brown, is where it joins on, and <b>horn</b>, pale and hard, is done, and dangerous. A blow leaves the mark of what made it: a
 * crown of splinters for something heavy, four lines for claws, two rows of teeth. Everything's a real thing with weight, in its own coat;
 * there's no smoke, no flash and no slime. The parts themselves are {@link PartModel}'s, worn by {@code client/PartLayer}.
 */
final class PartArt {
    private static final float[] CLAY = PartModel.CLAY, SEAM = PartModel.SEAM, HORN = PartModel.HORN, BONE = PartModel.BONE, PINK = PartModel.PINK, DIRT = rgb(0x6B5238), PALE = rgb(0xF6E9DC);
    private static final PartKind[] KINDS = PartKind.values();
    private static final Vec3 UP = new Vec3(0, 1, 0);
    private static final double[][] CORNER = new double[8][3];

    private PartArt() {}

    // ---- Small things
    private static boolean minimal() { return Minecraft.getInstance().options.particles().get() == ParticleStatus.MINIMAL; }
    private static float out(float k) { k = clamp(k, 0, 1); return 1 - (1 - k) * (1 - k) * (1 - k); }
    private static Vec3[] frame(Vec3 n) { return com.jayptucker.heroesevolved.invisibility.ForceGeometry.frame(n.lengthSqr() < 1e-6 ? UP : n.normalize()); }
    private static Vec3 flat(Vec3 d) { d = d.multiply(1, 0, 1); return d.lengthSqr() < 1e-6 ? new Vec3(0, 0, 1) : d.normalize(); }
    private static void halo(Canvas c, Vec3 p, float r, float[] col, float a) { if (a > .02F && c.glow()) c.glow(p, r * 1.3F, col, a * lerp(c.daylight, .5F, .3F)); }
    private static void hoop(Canvas c, Vec3 p, Vec3 way, float r, float w, float[] col, float a) { if (a > .02F && r > .03F && !c.solid()) c.ring(p, way, r, w, 0, TWO_PI, col, a * (c.glow() ? .3F : 1)); }
    private static ShapeshiftForm form(int who, PartKind kind) {
        SeenParts.Seen s = who < 0 ? null : SeenParts.of(who);
        SeenParts.Part p = s == null ? null : s.parts[kind.slot.ordinal()];
        return p != null && p.kind() == kind ? p.form() : ShapeshiftForm.of(any(kind));
    }
    /** For one that isn't on them any more, or never was: whoever has the best of them. */
    static EntityType<?> any(PartKind kind) {
        return switch (kind) {
            case CLUB -> EntityType.IRON_GOLEM; case CLAW -> EntityType.WOLF; case TENTACLE -> EntityType.SQUID; case HOOVES -> EntityType.HORSE; case SPRINGS -> EntityType.RABBIT; case CLIMBERS -> EntityType.SPIDER;
            case SHELL -> EntityType.TURTLE; case SPINES -> EntityType.PUFFERFISH; case JELLY -> EntityType.SLIME; case JAWS -> EntityType.WOLF; case HORNS -> EntityType.GOAT; case EARS -> EntityType.BAT;
        };
    }
    /** Pieces thrown out along {@code way}, tumbling, and lying where they land until they're gone. */
    private static void chips(Canvas c, Vec3 p, Vec3 way, float t, float life, int seed, float[] one, float[] two, int n, float speed, float size, double floor) {
        if (!c.solid() || t < 0 || t > life) return;
        Vec3[] b = frame(way);
        Vec3 d = way.lengthSqr() < 1e-6 ? UP : way.normalize();
        if (minimal()) n = (n + 1) / 2;
        for (int i = 0; i < n; i++) {
            float g = hash(seed, i) * TWO_PI, w = .25F + .75F * hash(seed, i + 30), s = size * (.6F + .8F * hash(seed, i + 60)) * (1 - smooth(life * .6F, life, t));
            Vec3 v = d.scale(.5 + .7 * hash(seed, i + 90)).add(b[0].scale(cos(g) * w)).add(b[1].scale(sin(g) * w)).scale(speed);
            double y = p.y + v.y * t + .05 * t - .013 * t * t;
            boolean down = y < floor + s * .5;
            float spin = down ? 0 : t * (.2F + .3F * hash(seed, i + 120));
            c.box(new Vec3(p.x + v.x * Math.min(t, 14), Math.max(floor + s * .5, y), p.z + v.z * Math.min(t, 14)), s, s * .4F, s * .9F, i + spin, down ? 0 : i * 2 + spin, 0, i % 3 == 0 ? two : one, 1);
        }
    }
    /** What a hard thing does to whatever it hits: splinters of horn stand up all round the place, back the way it came, and lie down again. */
    private static void crown(Canvas c, Vec3 p, Vec3 way, float r, float t, float life, int n, int seed, float[] one, float[] two) {
        if (!c.solid() || t < 0 || t >= life) return;
        Vec3[] b = frame(way);
        // Nearer than an arm's length and it'd be all they could see.
        r *= clamp((float) c.camera().distanceTo(p) / 4.6F, .4F, 1);
        float k = out(t / 2.5F), gone = 1 - smooth(life * .45F, life, t);
        if (minimal()) n = (n + 1) / 2;
        for (int i = 0; i < n; i++) {
            float g = (i + .6F * hash(seed, i)) / n * TWO_PI, h = hash(seed, i + 40);
            Vec3 side = b[0].scale(cos(g)).add(b[1].scale(sin(g))), root = p.add(side.scale(.14 * r));
            c.shard(root, root.add(side.scale(.95).add(way.scale(-.25 - .5 * h)).scale(r * (.34 + .4 * h) * k * gone)), .075F * r * gone * (.6F + .6F * h), 4, g, i % 3 == 0 ? two : one, 1);
        }
    }
    /** A part anywhere: its own space (ahead, up, to the side) along three ways of the world's, {@code px} blocks to a pixel, in its own colour. */
    private static void part(Canvas c, Vec3 at, Vec3 ahead, Vec3 up, Vec3 side, float px, ShapeshiftForm who, Consumer<PartModel.Sink> what) {
        if (!c.solid() && !c.soft()) return;
        float[] coat = CoatTiles.of(who).mean();
        what.accept((x, y, z, a, b, l, turn, col, of) -> {
            if (c.solid() == (of == Matter.JELLY)) return;
            for (int i = 0; i < 8; i++) {
                float u = (i & 1) == 0 ? -a : a, v = (i & 2) == 0 ? -b : b, w = (i & 4) == 0 ? -l : l, dx = x + u, dy = y + v, dz = z + w;
                if (turn != null) { dx = x + turn[0] * u + turn[3] * v + turn[6] * w; dy = y + turn[1] * u + turn[4] * v + turn[7] * w; dz = z + turn[2] * u + turn[5] * v + turn[8] * w; }
                dx *= px; dy *= px; dz *= px;
                CORNER[i][0] = at.x + ahead.x * dx + up.x * dy + side.x * dz; CORNER[i][1] = at.y + ahead.y * dx + up.y * dy + side.y * dz; CORNER[i][2] = at.z + ahead.z * dx + up.z * dy + side.z * dz;
            }
            c.hull(CORNER, of == Matter.PLAIN || of == Matter.LIT ? col : new float[] {Math.min(1, col[0] * coat[0]), Math.min(1, col[1] * coat[1]), Math.min(1, col[2] * coat[2])}, of == Matter.JELLY ? .55F : 1);
        });
    }

    // ---- A blow
    /** What made it is the mark it leaves. */
    private static void blow(Canvas c, Vec3 p, Vec3 way, float t, PartKind kind, float r, boolean fresh, boolean flat, int seed) {
        Vec3 d = way.lengthSqr() < 1e-6 ? UP : way.normalize();
        Vec3[] b = frame(d);
        float gone = 1 - smooth(4, 14, t);
        if (t < 5) halo(c, p, .5F * r, HORN, (fresh ? 1 : .7F) * (1 - t / 5));
        // Fresh: it was still clay a moment ago, and some of that comes off on them.
        if (fresh) { chips(c, p, d, t, 15, seed + 40, CLAY, SEAM, 9, .15F * r, .06F * r, p.y - 1.2); }
        if (flat) hoop(c, p.add(0, -.7 * r, 0), UP, r * 1.5F * out(t / 9), .1F * gone + .01F, HORN, gone);
        switch (kind) {
            case CLUB, SHELL, HORNS, HOOVES -> {
                // Something heavy.
                crown(c, p, d, r, t, 9, kind == PartKind.CLUB ? 13 : 9, seed, HORN, fresh ? CLAY : SEAM);
                chips(c, p, d, t, 16, seed, HORN, SEAM, kind == PartKind.CLUB ? 9 : 5, .14F * r, .055F * r, p.y - 1.2);
                // And whose foot that was; or whose two horns.
                if (kind == PartKind.HOOVES && t < 9 && !c.solid()) for (int s = -1; s < 2; s += 2) c.ring(p.add(b[0].scale(.24 * s * r)), d, .17F * r, .07F * r, .55F, TWO_PI - .55F, HORN, 1 - smooth(4, 9, t));
                if (kind == PartKind.HORNS) for (int s = -1; s < 2; s += 2) spike(c, p.add(b[0].scale(.22 * s * r)), d.add(0, .35, 0), .55F * r, t, 7);
            }
            case CLAW -> {
                if (!c.solid()) for (int j = 0; j < 4; j++) {
                    float u = out((t - .4F * j) / 4), k = j - 1.5F;
                    if (u <= 0) continue;
                    Vec3[] q = new Vec3[10]; float[] w = new float[10], al = new float[10];
                    for (int i = 0; i < 10; i++) {
                        float g = i / 9F * u;
                        q[i] = p.add(d.scale(.28 * sin(g * PI) * r)).add(b[0].scale((.2 * k + .75 * (g - .5)) * r)).add(b[1].scale((.62 - 1.24 * g + .07 * k) * r));
                        w[i] = .075F * r * sin(i / 9F * PI) + .004F; al[i] = gone * (c.glow() ? .3F : 1);
                    }
                    c.ribbon(q, w, HORN, al);
                }
                chips(c, p, d, t, 13, seed, SEAM, CLAY, 5, .1F * r, .045F * r, p.y - 1.2);
            }
            case TENTACLE, JELLY -> {
                // It hits, and it's a moment before it lets go.
                for (int i = 0; i < 6; i++) { float g = i / 6F * TWO_PI + seed, u = out((t - .3F * i) / 5); if (u > 0) hoop(c, p.add(b[0].scale(cos(g) * .32 * r)).add(b[1].scale(sin(g) * .32 * r)), d, .13F * r * u, .035F * r, kind == PartKind.JELLY ? CLAY : PINK, gone); }
            }
            case SPINES, CLIMBERS -> { for (int i = 0; i < 9; i++) { float g = i / 9F * TWO_PI + seed; spike(c, p.add(d.scale(-.1)).add(b[0].scale(cos(g) * .12 * r)).add(b[1].scale(sin(g) * .12 * r)), d.add(b[0].scale(cos(g) * .8)).add(b[1].scale(sin(g) * .8)), .42F * r, t, 9); } }
            case JAWS -> {
                // Two rows, shut.
                float shut = out(t / 2.5F);
                if (c.solid() && t < 10) for (int row = -1; row < 2; row += 2) for (int i = 0; i < 6; i++) {
                    float g = (i - 2.5F) / 2.5F, far = (1 - shut) * .5F + .04F, a = 1 - smooth(6, 10, t);
                    Vec3 root = p.add(b[0].scale(g * .42 * r)).add(b[1].scale(row * (far + .24) * r)).add(d.scale((.16 - .22 * g * g) * r));
                    c.shard(root, root.add(b[1].scale(-row * .26 * r * a)), .06F * r * a, 4, i, i % 2 == 0 ? BONE : HORN, 1);
                }
                chips(c, p, d, t, 12, seed, SEAM, BONE, 4, .09F * r, .04F * r, p.y - 1.2);
            }
            case EARS, SPRINGS -> crown(c, p, d, .8F * r, t, 8, 8, seed, HORN, CLAY);
        }
    }
    private static void spike(Canvas c, Vec3 p, Vec3 way, float long_, float t, float life) {
        if (!c.solid() || t > life) return;
        float k = out(t / 2) * (1 - smooth(life * .6F, life, t));
        Vec3 d = way.normalize();
        c.shard(p, p.add(d.scale(long_ * k)), .045F * k + .004F, 4, 0, HORN, 1);
    }

    // ---- A long way off
    /** One part of theirs, however far it has to go; and it's back before anybody's thought about it. */
    private static void reach(Canvas c, Active a, float t, Entity whose) {
        int seed = a.seed(), k = seed & 15;
        PartKind kind = KINDS[Math.min(k, KINDS.length - 1)];
        boolean stays = (seed & 32) != 0, takes = (seed & 64) != 0, neck = (seed & 128) != 0;
        float life = Math.max(4, a.scale());
        if (t > life) return;
        Vec3 from = whose instanceof LivingEntity b ? root(b, c, neck, (seed & 16) != 0) : a.origin(), to = a.target();
        // Out in three ticks. If it's holding on to something, it's what comes to that.
        float go = stays ? out(t / 2.5F) : out(t / 3) * (1 - smooth(life * .45F, life, t));
        if (go < .02F) return;
        Vec3 end = from.lerp(to, go), d = end.subtract(from);
        double far = d.length();
        if (far < .05) return;
        ShapeshiftForm who = form(a.entity(), kind);
        float[] coat = CoatTiles.of(who).mean();
        boolean arm = kind.slot == Slot.ARM;
        Vec3[] b = frame(d);
        float thick = arm ? .15F : .13F, sag = stays ? .06F : .14F * (1 - .6F * go), clock = c.time();
        int n = Math.clamp((int) (far * 2.4), 6, 22);
        Vec3 last = from;
        if (c.solid()) {
            for (int i = 1; i <= n; i++) {
                float u = i / (float) n, w = (kind == PartKind.TENTACLE ? thick * (1.25F - .75F * u) : thick * (1 - .18F * sin(u * PI)));
                Vec3 q = from.lerp(end, u).add(0, -sag * far * sin(u * PI), 0).add(b[0].scale(.05 * far * sin(u * 7 - clock * .5F) * u * (1 - u) * (stays ? .5 : 2)));
                Vec3 v = q.subtract(last), mid = last.lerp(q, .5);
                float yaw = (float) -atan2(v.z, v.x), pitch = (float) Math.asin(clamp((float) (v.y / Math.max(1e-6, v.length())), -1, 1)), shade = i % 2 == 0 ? .9F : 1.08F;
                c.box(mid, (float) v.length() * .56F, w, w, yaw, 0, pitch, new float[] {Math.min(1, coat[0] * shade), Math.min(1, coat[1] * shade), Math.min(1, coat[2] * shade)}, 1);
                if (kind == PartKind.TENTACLE && i > 2) c.box(mid.add(0, -w, 0), .04F, .035F, w * .55F, yaw, 0, pitch, PINK, 1);
                last = q;
            }
            c.box(from, thick * 1.35F, thick * 1.35F, thick * 1.35F, 0, 0, 0, SEAM, 1);
        }
        if (kind == PartKind.TENTACLE) { if (stays || t < life * .5F) wrap(c, end, d, coat, clock, thick * .5F); return; }
        // The other end of it's a hand, or a head.
        Vec3 way = d.normalize(), over = UP.subtract(way.scale(way.y));
        over = over.lengthSqr() < 1e-4 ? b[0] : over.normalize();
        Vec3 side = way.cross(over);
        if (arm) part(c, end.add(way.scale(-.55)), over, way.scale(-1), side, 1 / 16F, who, to2 -> PartModel.arm(to2, kind, who.type(), 1, clock));
        else part(c, end.add(way.scale(-.35)), way, over, side, 1 / 16F, who, to2 -> PartModel.head(to2, kind, who.type(), 1, kind == PartKind.JAWS ? PartModel.jaw(t + 1) : 0, clock));
        if (takes && t > 3 && c.solid()) c.box(end, .08F, .08F, .3F, clock * .1F, .4F, 0, HORN, 1);
    }
    /** What's left over goes round and round whatever it's got. */
    private static void wrap(Canvas c, Vec3 p, Vec3 d, float[] coat, float clock, float w) {
        if (!c.solid()) return;
        Vec3[] b = frame(d);
        for (int i = 0; i < 9; i++) {
            float g = i / 9F * TWO_PI * 1.5F, r = .3F - .012F * i;
            c.box(p.add(b[0].scale(cos(g) * r)).add(b[1].scale(sin(g) * r)).add(d.normalize().scale(.05 * i - .2)), w * 1.5F, w, w, g, 0, 0, new float[] {coat[0] * .95F, coat[1] * .95F, coat[2] * .95F}, 1);
        }
    }
    /** Where on them it comes out of: a shoulder, or the side of the neck. */
    private static Vec3 root(LivingEntity e, Canvas c, boolean neck, boolean other) {
        float yaw = rotLerp(c.partial, e.yBodyRotO, e.yBodyRot) * DEG_TO_RAD, h = e.getBbHeight() / 1.8F;
        Vec3 right = new Vec3(-cos(yaw), 0, -sin(yaw)), ahead = new Vec3(-sin(yaw), 0, cos(yaw)), at = e.getPosition(c.partial);
        boolean onRight = !(e instanceof Player p) || p.getMainArm() == HumanoidArm.RIGHT;
        // In first person it would be in the way of everything: a bit lower, and further off.
        boolean own = e == Minecraft.getInstance().player && Minecraft.getInstance().options.getCameraType().isFirstPerson();
        double side = (neck ? .3 : .36) * (onRight != other ? 1 : -1);
        return at.add(right.scale(side * h)).add(ahead.scale((own ? .45 : .12) * h)).add(0, (neck ? 1.5 : own ? 1.12 : 1.3) * h, 0);
    }

    /** Shut, from the inside: what's over them and what's under them, and a slit to look out of. Everyone else sees the thing itself. */
    private static void inside(Canvas c, Entity who, PartKind kind, float in, boolean own) {
        SeenParts.Seen s = SeenParts.of(who.getId());
        if (own && (s == null || !s.is(com.jayptucker.heroesevolved.shapeshift.Parts.SHUT))) return;
        Vec3 look = who.getViewVector(c.partial), up = who.getUpVector(c.partial), side = look.cross(up);
        PartKind of = kind.slot == Slot.HIDE ? kind : PartKind.SHELL;
        part(c, who.getEyePosition(c.partial), look, up, side, 1 / 16F, form(own ? who.getId() : -1, of), to -> {
            Matter m = of == PartKind.JELLY ? Matter.JELLY : Matter.COAT;
            for (int i = -3; i < 4; i++) {
                float lip = .12F * i * i, away = 4 * (1 - in), k = i % 2 == 0 ? .82F : .95F;
                to.box(5.6F, 5.1F - lip + away, i * 2.5F, .35F, 2.4F, 1.32F, null, PartModel.by(new float[] {1, 1, 1}, k), m);
                to.box(5.5F, -5.3F + lip * .6F - away, i * 2.5F, .35F, 2.4F, 1.32F, null, of == PartKind.SHELL ? PartModel.by(PartModel.BELLY, k) : PartModel.by(new float[] {1, 1, 1}, k * .9F), of == PartKind.SHELL ? Matter.PLAIN : m);
                if (of == PartKind.SPINES) for (int row = -1; row < 2; row += 2) to.box(5.6F, row * (2.6F - .5F * lip) + row * away, i * 2.5F + .6F, .14F, .7F, .14F, null, HORN, Matter.PLAIN);
            }
        });
    }

    static void draw(Canvas c, Active a, float t) {
        Vec3 at = a.origin(), end = a.target();
        Entity bound = a.bound(c);
        int seed = a.seed();
        float life = a.piece().ticks, size = a.scale();
        PartKind kind = KINDS[Math.min(seed & 15, KINDS.length - 1)];
        Vec3 feet = bound == null ? at : bound.getPosition(c.partial);
        switch (a.piece()) {
            case SHIFT_BLOW -> blow(c, at, end.subtract(at), t, kind, size, (seed & 16) != 0, (seed & 32) != 0, (int) (at.x * 31 + at.z * 17));
            case SHIFT_REACH -> reach(c, a, t, bound);
            case SHIFT_WAKING -> waking(c, a, bound, t, life);
            case SHIFT_THUD -> {
                // The ground gives, and settles again: slabs of it stand up round them, and lie down.
                float up = sin(PI * clamp(t / 11, 0, 1)), a1 = 1 - smooth(6, 18, t);
                hoop(c, at.add(0, .07, 0), UP, size * out(t / 9), .06F + .22F * a1, HORN, .8F * a1);
                hoop(c, at.add(0, .08, 0), UP, size * .8F * out((t - 1) / 9), .05F, SEAM, .7F * a1);
                if (c.solid() && t < 18) for (int i = 0; i < 14; i++) {
                    float g = i / 14F * TWO_PI + .2F * hash(7, i), r = size * (.42F + .5F * hash(3, i)), h = up * (.1F + .16F * hash(5, i)) * size * .6F;
                    c.box(at.add(cos(g) * r, h * .5 - .06, sin(g) * r), .16F * size * .5F, .07F, .22F * size * .5F, -g, 0, -.5F * up, mix(DIRT, SEAM, .5F * hash(9, i)), 1);
                }
                chips(c, at.add(0, .1, 0), UP, t, 18, 3, DIRT, SEAM, 12, .15F, .08F, at.y);
            }
            case SHIFT_KICKOFF -> {
                Vec3 way = flat(end.subtract(at)), side = new Vec3(-way.z, 0, way.x);
                float a1 = 1 - smooth(5, 15, t);
                // Two feet's worth of ground, left behind.
                for (int s = -1; s < 2; s += 2) {
                    Vec3 p = at.add(side.scale(.18 * s)).add(0, .06, 0);
                    if (kind == PartKind.HOOVES && !c.solid()) { float g = (float) atan2(way.z, way.x); c.ring(p, UP, .16F, .07F, g + PI + .6F, g + PI + TWO_PI - .6F, SEAM, a1); }
                    chips(c, p, way.scale(-1).add(0, .9, 0), t, 16, 11 + s, DIRT, SEAM, 7, .13F, .06F, at.y);
                }
                // And the ground behind them stood up to let them go.
                if (c.solid() && t < 14) for (int i = 0; i < 9; i++) {
                    float g = (float) atan2(-way.z, -way.x) + (i - 4) * .36F, up = sin(PI * clamp(t / 13, 0, 1)), far = size * (.42F + .16F * hash(3, i));
                    c.box(at.add(cos(g) * far, .1 * up - .05, sin(g) * far), .13F * size, .06F, .1F * size, -g, 0, -.85F * up, mix(DIRT, SEAM, .5F * hash(9, i)), 1);
                }
            }
            case SHIFT_PIN -> {
                // Eight legs, all round them, till they're let up.
                float a1 = out(t / 3) * (1 - smooth(life - 6, life - 1, t)), high = (float) (end.y - at.y);
                float[] coat = CoatTiles.of(form(-1, PartKind.CLIMBERS)).mean();
                if (c.solid() && a1 > .03F) for (int i = 0; i < 8; i++) {
                    float g = (i + .5F) / 8 * TWO_PI, r = (.5F * size + .75F) * a1;
                    Vec3 top = feet.add(cos(g) * .3 * size, high * .75, sin(g) * .3 * size), knee = feet.add(cos(g) * r * .8, high * .95 + .2, sin(g) * r * .8), toe = feet.add(cos(g) * r, .02, sin(g) * r);
                    c.shard(knee, toe, .07F, 4, g, new float[] {coat[0] * .85F, coat[1] * .85F, coat[2] * .85F}, 1);
                    c.shard(knee, top, .075F, 4, g, new float[] {coat[0] * 1.1F, coat[1] * 1.1F, coat[2] * 1.1F}, 1);
                }
                if (t < 8) hoop(c, feet.add(0, .07, 0), UP, (.5F * size + .8F) * out(t / 5), .07F, HORN, 1 - t / 8);
            }
            case SHIFT_SHELL -> {
                float held = size * 20, a1 = out(t / 3) * (1 - smooth(held, held + 4, t));
                if (a1 < .03F || bound == null) return;
                boolean own = (seed & 16) != 0;
                if (bound == Minecraft.getInstance().player && Minecraft.getInstance().options.getCameraType().isFirstPerson()) { inside(c, bound, kind, a1, own); return; }
                if (own) return;
                float yaw = (bound instanceof LivingEntity b ? rotLerp(c.partial, b.yBodyRotO, b.yBodyRot) : bound.getYRot()) * DEG_TO_RAD, h = bound.getBbHeight() / 1.8F;
                Vec3 ahead = new Vec3(-sin(yaw), 0, cos(yaw)), side = new Vec3(-cos(yaw), 0, -sin(yaw));
                ShapeshiftForm who = form(-1, kind.slot == Slot.HIDE ? kind : PartKind.SHELL);
                part(c, feet.add(0, .95 * h, 0), ahead, UP, side, 1.25F * h / 16, who, to -> PartModel.hide(to, kind.slot == Slot.HIDE ? kind : PartKind.SHELL, a1, a1, c.time()));
            }
            case SHIFT_CLANG -> {
                // Where it hit, and where it's gone.
                Vec3 d = end.subtract(at);
                d = d.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : d.normalize();
                Vec3 p = at.add(d.scale(.55 * size));
                float a1 = 1 - t / life;
                if (t < 4) halo(c, p, .5F * size, HORN, 1 - t / 4);
                hoop(c, p, d, size * (.1F + .35F * out(t / 6)), .05F * a1, PALE, a1);
                crown(c, p, d.scale(-1), .8F * size, t, 9, 10, 21, HORN, PALE);
                chips(c, p, d, t, 12, 21, HORN, BONE, 7, .19F, .05F, p.y - 1.1);
            }
            case SHIFT_SPLAT -> {
                float[] col = seed == 1 ? rgb(0xE8762A) : CoatTiles.of(form(-1, PartKind.JELLY)).mean();
                float u = out(t / 6), a1 = 1 - smooth(10, life, t);
                // It spreads out, draws back in, and dries up.
                float r = size * u * (1 - .12F * sin(t * .5F) * (1 - smooth(4, 14, t)));
                if (c.soft()) c.disc(at.add(0, .06, 0), UP, r, col, .55F * a1, .3F * a1);
                hoop(c, at.add(0, .08, 0), UP, r, .1F, mix(col, PALE, .3F), .9F * a1);
                if (c.solid()) for (int i = 0; i < 16; i++) {
                    float g = i / 16F * TWO_PI, h = .1F + .14F * hash(2, i), go = size * (.5F + .55F * hash(4, i)) * out(t / 9);
                    double y = at.y + .12 + t * (.16 + .12 * hash(6, i)) - .017 * t * t;
                    float s = h * a1;
                    if (s > .02F) c.box(new Vec3(at.x + cos(g) * go, Math.max(at.y + s * .6, y), at.z + sin(g) * go), s, s * (y < at.y + s ? .5F : 1), s, g, t * .1F, 0, mix(col, SEAM, .25F * hash(8, i)), 1);
                }
                if (seed == 1) halo(c, at.add(0, .2, 0), size * .6F, col, .6F * a1);
            }
            case SHIFT_SHRIEK -> {
                Vec3 mouth = bound == null ? at : bound.getEyePosition(c.partial).subtract(0, .12, 0), d = end.subtract(at);
                double far = d.length();
                d = d.lengthSqr() < 1e-6 ? UP : d.normalize();
                boolean called = d.y > .99;
                for (int i = 0; i < 5; i++) {
                    float u = (t - 1.4F * i) / 9;
                    if (u <= 0 || u >= 1) continue;
                    if (called) hoop(c, mouth.add(0, .4 * u, 0), UP, 1 + size * 2.4F * u, .1F * (1 - u) + .02F, i % 2 == 0 ? HORN : CLAY, .8F * (1 - u));
                    else hoop(c, mouth.add(d.scale(.3 + far * u)), d, .15F + .42F * (float) far * u, .09F * (1 - u) + .015F, i % 2 == 0 ? HORN : CLAY, .9F * (1 - u));
                }
            }
            case SHIFT_SWISH -> {
                // A tail, all the way round: thick where it starts, and gone when it's back.
                Vec3 way = flat(end.subtract(at));
                float from = (float) atan2(way.z, way.x) + 2.2F, u = out(t / 7), a1 = 1 - smooth(6, 12, t);
                Vec3 mid = bound == null ? at : feet.add(0, .38, 0);
                float[] coat = CoatTiles.of(ShapeshiftForm.of(EntityType.CAT)).mean();
                if (c.solid() && t < 9) for (int i = 0; i < 12; i++) {
                    float g = from - TWO_PI * u + i * .085F, r = .25F + (size - .25F) * i / 11F, w = .13F - .007F * i;
                    c.box(mid.add(cos(g) * r, -.02 * i, sin(g) * r), size / 22 + .03F, w, w, -g - .35F, 0, 0, i == 11 ? SEAM : new float[] {Math.min(1, coat[0] * (i % 2 == 0 ? .9F : 1.05F)), Math.min(1, coat[1] * (i % 2 == 0 ? .9F : 1.05F)), Math.min(1, coat[2] * (i % 2 == 0 ? .9F : 1.05F))}, 1);
                }
                if (!c.solid()) c.ring(mid, UP, size, .05F + .12F * a1, from - TWO_PI * u, from, HORN, .7F * a1 * (c.glow() ? .3F : 1));
            }
            case SHIFT_HERD -> herd(c, feet, t, size, life);
            case SHIFT_LEND -> {
                Vec3 to = bound == null ? end : bound.getBoundingBox().getCenter();
                float u = smooth(0, 7, t);
                Vec3 p = at.lerp(to, u).add(0, .5 * sin(PI * u), 0), d = flat(to.subtract(at));
                ShapeshiftForm who = form(-1, kind);
                if (t < 8) part(c, p, d, UP, new Vec3(-d.z, 0, d.x), .8F / 16, who, s -> whole(s, kind, who, 1, c.time()));
                else { float a1 = 1 - (t - 8) / 6; hoop(c, to, d, .3F + .5F * out((t - 8) / 6), .07F * a1, CLAY, a1); }
                if (t > 7) chips(c, to, UP, t - 7, 9, 5, CLAY, SEAM, 8, .1F, .05F, to.y - 1);
            }
            case SHIFT_BLANK -> {
                // The face wipes itself: plates, one after another, all of them the same plain clay; and then they aren't there either.
                if (bound == null || !c.solid()) return;
                Vec3 eye = bound.getEyePosition(c.partial), d = bound.getViewVector(c.partial), side = d.cross(UP).normalize(), over = side.cross(d);
                for (int i = 0; i < 25; i++) {
                    float in = out((t - .35F * i) / 4), off = smooth(14 + .2F * i, 20 + .2F * i, t), s = .055F * in * (1 - off);
                    if (s < .004F) continue;
                    Vec3 p = eye.add(d.scale(.31 + .3 * off)).add(side.scale((i % 5 - 2) * .105)).add(over.scale((2 - i / 5) * .105 - .02));
                    c.box(p, s, s, .018F, (float) -atan2(d.x, -d.z), 0, 0, i % 4 == 0 ? PALE : CLAY, 1);
                }
            }
            default -> { }
        }
    }
    private static void whole(PartModel.Sink s, PartKind kind, ShapeshiftForm who, float a, float clock) {
        switch (kind.slot) {
            case ARM -> PartModel.arm(s, kind, who.type(), a, clock);
            case LEGS -> { if (kind == PartKind.CLIMBERS) PartModel.climbers(s, a, 0, 0, 12, 0); else PartModel.leg(s, kind, who.type(), a); }
            case HIDE -> PartModel.hide(s, kind, a, 0, clock);
            case HEAD -> PartModel.head(s, kind, who.type(), a, 0, clock);
        }
    }
    /** All of them, out of the middle and away, one part each: heads down, and none of them waiting for the others. */
    private static void herd(Canvas c, Vec3 at, float t, float size, float life) {
        for (int i = 0; i < 12; i++) {
            PartKind kind = KINDS[i];
            float u = (t - .5F * i) / 16;
            if (u <= 0 || u >= 1) continue;
            float g = i * 2.4F, r = .5F + size * out(u) * .9F, k = Math.min(1, u * 6) * (1 - smooth(.7F, 1, u));
            Vec3 d = new Vec3(cos(g), 0, sin(g)), p = at.add(d.scale(r)).add(0, .7 + .35 * abs(sin(t * .55F + i)), 0);
            ShapeshiftForm who = ShapeshiftForm.of(any(kind));
            part(c, p, d, UP, new Vec3(-d.z, 0, d.x), (.9F + .06F * size) * k / 16, who, s -> whole(s, kind, who, 1, c.time()));
            // Where it's been: a print dug in behind it at every bound, and what came out of it.
            for (int j = 0; j < 5; j++) {
                float when = (j + .6F) / 5, dug = t - .5F * i - when * 16;
                if (dug <= 0 || dug > 16) continue;
                double far = .5 + size * out(when) * .9;
                Vec3 print = at.add(d.scale(far)).add(-d.z * (j % 2 == 0 ? .14 : -.14), .04, d.x * (j % 2 == 0 ? .14 : -.14));
                if (c.soft()) c.disc(print, UP, .2F, SEAM, .7F * (1 - smooth(8, 16, dug)), 0);
                chips(c, print, d.scale(-.6).add(0, 1, 0), dug, 14, i * 17 + j, DIRT, CLAY, 3, .09F, .1F, at.y);
            }
        }
        if (c.soft() && t < 14) c.ring(at.add(0, .06, 0), UP, size * out(t / 12), .7F * (1 - t / 14), 0, TWO_PI, DIRT, .5F * (1 - t / 14));
    }

    /**
     * It's in there and it doesn't know what it is: a leg, a shell, somebody's jaws, pushing up out of them wherever it likes and going back
     * in, bits of clay coming away each time, quicker and further out until it settles on something.
     */
    private static void waking(Canvas c, Active a, Entity on, float t, float life) {
        if (on == null) return;
        Vec3 feet = on.getPosition(c.partial);
        float size = on.getBbHeight() / 1.8F;
        int n = 18;
        for (int i = 0; i < n; i++) {
            float e = t - (life - 9) * (float) Math.pow(i / (double) n, .7), u = e / 9;
            if (u <= 0) continue;
            PartKind kind = KINDS[(i * 5 + (a.seed() & 7)) % KINDS.length];
            float g = i * 2.4F, k = sin(Math.min(1, u) * PI), high = switch (kind.slot) { case ARM -> 1.25F; case LEGS -> .85F; case HIDE -> 1.05F; case HEAD -> 1.55F; };
            Vec3 d = new Vec3(cos(g), 0, sin(g)), root = feet.add(d.scale(.22 * size)).add(0, high * size, 0);
            chips(c, root, d, e, 16, i * 13, CLAY, i % 2 == 0 ? HORN : SEAM, 4, .07F, .07F * size, feet.y);
            if (u >= 1) continue;
            ShapeshiftForm who = ShapeshiftForm.of(any(kind));
            part(c, root.add(d.scale((.2 + .75 * k + .25 * i / n) * size)), d, UP, new Vec3(-d.z, 0, d.x), size * (.45F + .75F * k) / 16, who, s -> whole(s, kind, who, 1, c.time()));
        }
    }
}

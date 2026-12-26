package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.VisualComfort;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.endgame.hole.HoleGeometry;
import com.jayptucker.heroesevolved.mimicry.MimicColors;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.Set;

import static net.minecraft.util.Mth.*;

/**
 * Sylar's death (docs/the-living-seal.md, "His death"): his dying strike, Hiro's sword breaking, and the black hole he
 * opens, in one palette: the Seal's violet and pale gold for him, white for the strike, and for the hole a dark that
 * swallows what is behind it, a disc of hot light turning round it, the far side of the disc bent over and under the
 * dark, and threads of the twenty gifts' colours spiralling in. Its size and timing are the server's
 * ({@link HoleGeometry}), so the dark you see is the dark that takes you.
 */
final class HoleArt {
    static final float[] BLACK = Canvas.rgb(0x000000), WHITE = Canvas.rgb(0xFFF7E4), HOT = Canvas.rgb(0xFFE3A8),
            GOLD = Canvas.rgb(0xFFC94A), ORANGE = Canvas.rgb(0xFF8A3A), VIOLET = Canvas.rgb(0xB18AFF), DEEP = Canvas.rgb(0x5B2A9E),
            PALE = Canvas.rgb(0xE8E3FF), STEEL = Canvas.rgb(0xDCE2EA);
    private static final Vec3 UP = new Vec3(0, 1, 0);
    private static final Set<Piece> HOLE = Set.of(Piece.END_HOLE);
    private static final int GIFTS = 21;

    private HoleArt() {}

    static void draw(Canvas c, Active a, float t) {
        switch (a.piece()) {
            case END_HOLE -> {
                if (SetPieceClient.superseded(a, HOLE, c.level.getGameTime())) return;
                // It turns, and the wind it makes blows, as slowly as everything else in the film's slow motion.
                c.lag += com.jayptucker.heroesevolved.client.hole.LastCutClient.lag(c.partial);
                HoleWindArt.draw(c, a.origin());
                // Its age since it began to tear: the server sends it again every second with that age in the seed.
                // (No seam where Sylar went into himself: that is all there is to it.)
                hole(c, a.origin(), 1, a.seed() + t, c.camera(), a.seed() + t < HoleGeometry.OPEN_TICKS + 40 && com.jayptucker.heroesevolved.client.hole.LastCutClient.cut() == null);
                eaten(c, a.origin());
            }
            case END_HOLE_BIT -> bit(c, a, t);
            case END_HOLE_ITEM -> torn(c, a, t);
            case END_HOLE_TAKE -> take(c, a, t);
            case END_DYING_STRIKE -> strike(c, a, t);
            case END_SWORD_SHATTER -> shatter(c, a, t);
            default -> { }
        }
    }

    // ------------------------------------------------------------------
    // The hole
    // ------------------------------------------------------------------

    /**
     * The hole at {@code at}, {@code size} times the server's size, {@code age} ticks after it began to tear, seen from
     * {@code eye}. {@code tearing}: draw the white seam it opens from (only while it is new).
     */
    static void hole(Canvas c, Vec3 at, float size, float age, Vec3 eye, boolean tearing) {
        float open = HoleGeometry.opened(age);
        float core = (float) HoleGeometry.CORE * size * open;
        Vec3 toEye = eye.subtract(at);
        if (toEye.lengthSqr() < 1e-4) toEye = new Vec3(0, 0, 1);
        Vec3 face = toEye.normalize();
        float time = c.time();
        // The seam it tears open from: a thin white line that splits wide as the dark comes through.
        if (tearing && c.glow()) {
            float seam = 1 - smoothstep(age / (HoleGeometry.OPEN_TICKS * .55F));
            if (seam > 0) {
                Vec3 side = face.cross(UP).normalize();
                Vec3 along = side.lengthSqr() < .01 ? new Vec3(1, 0, 0) : face.cross(side).normalize();
                float len = (2 + 12 * clamp(age / 14F, 0, 1)) * size, w = (.08F + .6F * open) * size;
                float bright = seam * (VisualComfort.reduceFlashing() ? .6F : 1);
                c.line(at.add(along.scale(len)), at.subtract(along.scale(len)), w, WHITE, bright, bright);
                c.glow(at, (3 + 8 * open) * size, PALE, .6F * bright);
            }
        }
        if (open <= .01F) return;
        // (Small as it is at first, it burns as bright as it ever will.)
        float lit = clamp(open * 5, 0, 1);
        // The dark itself: a disc turned to whoever looks, so it is round from every side and covers what is behind it.
        if (c.solid()) c.disc(at, face, core, BLACK, 1, 1);
        float discIn = HoleGeometry.DISC_IN * size * open, discOut = HoleGeometry.DISC_OUT * size * open;
        // The disc's plane, tipped a little, turning slowly.
        Vec3 axis = new Vec3(Math.sin(.32) * Math.cos(time * .002), Math.cos(.32), Math.sin(.32) * Math.sin(time * .002)).normalize();
        if (c.soft()) {
            // A faint dark halo round the shadow: light bent away.
            c.ring(at, face, core * 1.35F, core * .5F, 0, TWO_PI, BLACK, .55F * lit);
        }
        if (!c.glow()) return;
        // The photon ring: a hair of white just outside the dark.
        c.ring(at, face, core * 1.04F, .07F * size + core * .025F, 0, TWO_PI, WHITE, .95F * lit);
        c.ring(at, face, core * 1.12F, core * .08F, 0, TWO_PI, HOT, .45F * lit);
        // The disc: hot white inside, gold, orange, a violet rim; streaks turning round it, brighter on the side coming
        // toward you.
        int bands = 7;
        for (int b = 0; b < bands; b++) {
            float u = (b + .5F) / bands, r = lerp(u, discIn, discOut), w = (discOut - discIn) / bands * .9F;
            float[] col = u < .2F ? Canvas.mix(WHITE, HOT, u / .2F) : u < .5F ? Canvas.mix(HOT, GOLD, (u - .2F) / .3F)
                    : u < .8F ? Canvas.mix(GOLD, ORANGE, (u - .5F) / .3F) : Canvas.mix(ORANGE, VIOLET, (u - .8F) / .2F);
            float alpha = (.85F - .55F * u) * lit;
            float spin = time * (.09F / (.4F + u));
            int streaks = 5 + b;
            for (int k = 0; k < streaks; k++) {
                float a0 = spin + k * TWO_PI / streaks + Canvas.hash(911 + b, k) * .6F, len = TWO_PI / streaks * (.45F + .4F * Canvas.hash(913 + b, k));
                // Brighter where the disc turns toward the eye (approaching), dimmer where it turns away.
                float mid = a0 + len / 2;
                Vec3[] basis = plane(axis);
                Vec3 tangent = basis[0].scale(-Math.sin(mid)).add(basis[1].scale(Math.cos(mid)));
                float beam = (float) (.55 + .45 * tangent.dot(face));
                c.ring(at, axis, r, w, a0, a0 + len, col, alpha * beam);
            }
            c.ring(at, axis, r, w * .35F, 0, TWO_PI, col, alpha * .25F);
        }
        // The far side of the disc, bent over the top and under the bottom of the dark.
        Vec3 up = upOn(face, axis);
        float lens = core * 1.55F;
        for (int s = -1; s <= 1; s += 2) {
            float centre = s > 0 ? HALF_PI : -HALF_PI;
            Vec3[] basis = facePlane(face, up);
            float a0 = centre - 1.25F, a1 = centre + 1.25F;
            int steps = 24;
            Vec3[] arc = new Vec3[steps];
            float[] width = new float[steps], fade = new float[steps];
            for (int i = 0; i < steps; i++) {
                float k = i / (steps - 1F), ang = lerp(k, a0, a1);
                arc[i] = at.add(basis[0].scale(Math.cos(ang) * lens)).add(basis[1].scale(Math.sin(ang) * lens * .92));
                float edge = sin(k * PI);
                width[i] = core * .32F * edge;
                fade[i] = .6F * lit * edge;
            }
            c.ribbon(arc, width, HOT, fade);
        }
        // Threads of the gifts' colours spiralling in from far out.
        for (int i = 0; i < GIFTS; i++) {
            float phase = Canvas.hash(921, i) * TWO_PI, speed = .5F + Canvas.hash(923, i);
            float u = ((time * .006F * speed + Canvas.hash(925, i)) % 1F);
            int steps = 14;
            Vec3[] thread = new Vec3[steps];
            float[] fade = new float[steps], width = new float[steps];
            Vec3[] basis = plane(axis);
            for (int k = 0; k < steps; k++) {
                float along = clamp(u + k * .03F, 0, 1);
                float r = lerp(along, discOut * 1.9F, core * 1.05F), ang = phase + along * 7 + time * .01F;
                float lift = (1 - along) * (Canvas.hash(927, i) - .5F) * discOut * .5F;
                thread[k] = at.add(basis[0].scale(Math.cos(ang) * r)).add(basis[1].scale(Math.sin(ang) * r)).add(axis.scale(lift));
                fade[k] = open * .55F * sin(along * PI) * (k / (steps - 1F));
                width[k] = (.12F + .25F * (1 - along)) * size;
            }
            c.ribbon(thread, width, Canvas.rgb(MimicColors.color(i % 20)), fade);
        }
    }

    // ------------------------------------------------------------------
    // Eating the End
    // ------------------------------------------------------------------

    /**
     * The End going into it (endgame/hole/HoleEater): every block the client's share of the schedule holds
     * (client/hole/HoleEatClient), torn loose as the server takes it and flown in.
     */
    private static void eaten(Canvas c, Vec3 core) {
        var flying = com.jayptucker.heroesevolved.client.hole.HoleEatClient.flying();
        if (flying.isEmpty()) return;
        double now = com.jayptucker.heroesevolved.client.FilmClock.now(c.partial());
        Vec3 eye = c.camera();
        for (var f : flying) {
            float k = (float) (now - f.left()) / f.flight();
            if (k < 0 || k > 1) continue;
            block(c, f.from(), core, f.state(), f.color(), k, f.turn(), f.seed(), eye);
        }
    }

    /** A block it swept up late (seed: its state), flying in the same way. */
    private static void bit(Canvas c, Active a, float t) {
        var state = net.minecraft.world.level.block.Block.stateById(a.seed());
        if (state.isAir()) return;
        float flight = HoleGeometry.flight(a.origin().distanceTo(a.target()));
        float k = t / flight;
        if (k > 1) return;
        int color = state.getMapColor(c.level, net.minecraft.core.BlockPos.containing(a.origin())).col;
        block(c, a.origin(), a.target(), state, Canvas.rgb(color == 0 ? 0x6E6A5A : color), k, (a.seed() & 1) == 0 ? 1 : -1, a.seed() * 31, c.camera());
    }

    /**
     * One thing the inrush tore out of a pack (endgame/hole/Inrush), gone for good: it flies tumbling from the pack into
     * the heart as a block torn loose does, its own model in the light, a pale streak behind it, smaller as it nears
     * the dark, and a spark as the dark takes it.
     */
    private static void torn(Canvas c, Active a, float t) {
        net.minecraft.world.item.Item item = net.minecraft.core.registries.BuiltInRegistries.ITEM.byId(a.seed());
        if (item == net.minecraft.world.item.Items.AIR) return;
        Vec3 from = a.origin(), core = a.target();
        float flight = HoleGeometry.flight(from.distanceTo(core)) * .8F;
        float k = t / flight;
        if (k > 1) return;
        int turn = (a.seed() & 1) == 0 ? 1 : -1;
        Vec3 at = HoleGeometry.flying(from, core, k, turn);
        double near = at.distanceTo(core);
        float size = .75F * (1 - .4F * k * k) * clamp((float) ((near - HoleGeometry.CORE * .6) / HoleGeometry.DISC_IN), 0, 1);
        if (c.solid() && size > .02F) {
            float spin = t * .35F;
            org.joml.Quaternionf q = new org.joml.Quaternionf().rotationYXZ(spin * turn, spin * .7F, spin * .3F);
            c.item(new net.minecraft.world.item.ItemStack(item), at, q, size, new org.joml.Vector3f(),
                    net.minecraft.world.item.ItemDisplayContext.FIXED, false);
        }
        if (c.glow()) {
            float comfort = VisualComfort.reduceFlashing() ? .5F : 1;
            // Torn out: a pale flash at the pack.
            if (k < .12F) c.glow(from, .7F, PALE, .4F * (1 - k / .12F) * comfort);
            Vec3 back = HoleGeometry.flying(from, core, Math.max(0, k - .1F), turn);
            float heat = (float) clamp(1 - near / (HoleGeometry.DISC_OUT * 1.4), 0, 1);
            c.line(back, at, .07F + size * .25F, Canvas.mix(PALE, HOT, heat), 0, (.35F + .4F * heat) * comfort);
            if (near < HoleGeometry.CORE * 1.3) c.glow(at, .8F, WHITE, .6F * comfort);
        }
    }

    /**
     * One block {@code k} of the way through its flight from {@code from} into the heart at {@code core}
     * (HoleGeometry#flying): a flash where it tore loose, tumbling as it swings round and falls in, smaller as it nears
     * the dark, its own block close up and a box of its colour far off, a hot tail across the disc, and a spark as the
     * dark takes it.
     */
    private static void block(Canvas c, Vec3 from, Vec3 core, net.minecraft.world.level.block.state.BlockState state, float[] color,
                              float k, int turn, int seed, Vec3 eye) {
        Vec3 at = HoleGeometry.flying(from, core, k, turn);
        double near = at.distanceTo(core);
        float size = .5F * (1 - .45F * k * k) * clamp((float) ((near - HoleGeometry.CORE * .6) / HoleGeometry.DISC_IN), 0, 1);
        if (c.glow()) {
            float comfort = VisualComfort.reduceFlashing() ? .5F : 1;
            // The tear: a flash on the face it came from.
            if (k < .1F) c.glow(from, .9F, PALE, .35F * (1 - k / .1F) * comfort);
            // A hot tail once it is in the disc's light.
            if (near < HoleGeometry.DISC_OUT * 1.4) {
                Vec3 back = HoleGeometry.flying(from, core, Math.max(0, k - .07F), turn);
                float heat = (float) (1 - near / (HoleGeometry.DISC_OUT * 1.4));
                c.line(back, at, Math.max(.06F, size * .6F), Canvas.mix(GOLD, HOT, heat), 0, .75F * heat * comfort);
            }
            if (k > .93F) c.glow(core.add(at.subtract(core).scale(.5)), .8F, HOT, .4F * (k - .93F) / .07F * comfort);
            return;
        }
        if (!c.solid() || size <= .02F) return;
        float spin = k * (3 + 5 * Canvas.hash(seed, 1));
        float yaw = spin * (Canvas.hash(seed, 2) - .5F) * 2, pitch = spin * (Canvas.hash(seed, 3) - .5F) * 2, roll = spin * (Canvas.hash(seed, 4) - .5F);
        if (at.distanceToSqr(eye) < 48 * 48) c.block(state, at, size, size, size, yaw, pitch, roll);
        else c.box(at, size, size, size, yaw, pitch, roll, color, 1);
    }

    /** Someone taken at its heart: a flash on the dark's rim and a ring thrown off across the disc. */
    private static void take(Canvas c, Active a, float t) {
        if (!c.glow()) return;
        float k = t / a.piece().ticks, fade = 1 - smoothstep(k);
        Vec3 at = a.origin();
        Vec3 face = c.camera().subtract(at).normalize();
        float core = (float) HoleGeometry.CORE * a.scale();
        float comfort = VisualComfort.reduceFlashing() ? .5F : 1;
        // (Not round Sylar: he is what it opens out of, and it is smaller than that yet.)
        if (a.seed() != 1) c.ring(at, face, core * (1.05F + .6F * k), .25F * fade, 0, TWO_PI, WHITE, fade * comfort);
        c.ring(at, UP, core * (1.5F + HoleGeometry.DISC_OUT * k), .4F * fade, 0, TWO_PI, a.seed() == 1 ? VIOLET : GOLD, .7F * fade);
        // Who was taken: a streak from where they were into the dark.
        c.line(a.target(), at, .3F * fade, a.seed() == 1 ? VIOLET : PALE, 0, fade * .8F);
    }

    // ------------------------------------------------------------------
    // The dying strike and the sword
    // ------------------------------------------------------------------

    /**
     * His dying strike: a bolt of violet and white from his chest to whoever holds the sword (or straight up, when it is
     * far away), arriving at {@code EndGeometry.STRIKE_LAND}.
     */
    private static void strike(Canvas c, Active a, float t) {
        if (!c.glow()) return;
        float land = com.jayptucker.heroesevolved.endgame.EndGeometry.STRIKE_LAND;
        Entity holder = a.bound(c);
        Vec3 from = a.origin(), to = holder != null ? holder.getPosition(c.partial).add(0, holder.getBbHeight() * .55, 0) : a.target();
        float reach = smoothstep(t / land), fade = 1 - smoothstep((t - land) / 10);
        Vec3 head = from.lerp(to, reach);
        float comfort = VisualComfort.reduceFlashing() ? .55F : 1;
        c.bolt(from, head, 4513 + (int) t / 2, .5F, .28F, VIOLET, fade);
        c.line(from, head, .07F, WHITE, fade * comfort, fade * comfort);
        c.glow(head, 1.2F, WHITE, fade * comfort);
        c.glow(from, 1.6F, VIOLET, .6F * fade);
        if (t >= land) {
            float k = (t - land) / 10;
            c.ring(to, UP, .5F + 3 * k, .12F * (1 - k), 0, TWO_PI, PALE, (1 - k) * comfort);
        }
    }

    /** Hiro's sword breaking in its holder's hand: the blade's pieces thrown out, a ring on the break, steel dust. */
    private static void shatter(Canvas c, Active a, float t) {
        Entity holder = a.bound(c);
        Vec3 at = holder != null ? holder.getPosition(c.partial).add(0, holder.getBbHeight() * .5, 0) : a.origin();
        float k = t / a.piece().ticks, fade = 1 - smoothstep(k);
        float comfort = VisualComfort.reduceFlashing() ? .5F : 1;
        if (c.glow()) {
            c.glow(at, 1.4F * (1 - k), WHITE, fade * comfort);
            c.ring(at, UP, .3F + 2.4F * smoothstep(k * 2), .06F, 0, TWO_PI, PALE, fade);
            c.ring(at, new Vec3(1, 0, 0), .3F + 1.8F * smoothstep(k * 2), .04F, 0, TWO_PI, VIOLET, fade * .7F);
        }
        if (c.solid() || c.soft()) {
            // The blade's pieces, thrown out and falling, turning.
            for (int i = 0; i < 9; i++) {
                float ang = Canvas.hash(931, i) * TWO_PI, up = .1F + .25F * Canvas.hash(933, i), speed = .08F + .06F * Canvas.hash(935, i);
                float s = t;
                Vec3 p = at.add(Math.cos(ang) * speed * s, up * s - .02F * s * s, Math.sin(ang) * speed * s);
                float len = .18F + .22F * Canvas.hash(937, i);
                Vec3 dir = new Vec3(Math.cos(ang + s * .3F), Math.sin(s * .25F + i), Math.sin(ang + s * .3F)).normalize();
                if (c.solid()) c.shard(p.subtract(dir.scale(len / 2)), p.add(dir.scale(len / 2)), .045F, 3, s * .2F, STEEL, 1);
            }
        }
    }

    // ------------------------------------------------------------------

    private static float smoothstep(float x) { x = clamp(x, 0, 1); return x * x * (3 - 2 * x); }

    /** Two unit vectors spanning the plane across {@code axis}. */
    private static Vec3[] plane(Vec3 axis) {
        Vec3 a = axis.cross(Math.abs(axis.y) > .9 ? new Vec3(1, 0, 0) : UP).normalize();
        return new Vec3[] {a, axis.cross(a).normalize()};
    }

    /** The disc's axis as seen on the plane facing the eye: "up" for the bent far side. */
    private static Vec3 upOn(Vec3 face, Vec3 axis) {
        Vec3 up = axis.subtract(face.scale(axis.dot(face)));
        return up.lengthSqr() < 1e-4 ? UP : up.normalize();
    }

    /** Right and up on the plane facing the eye, with {@code up} its up. */
    private static Vec3[] facePlane(Vec3 face, Vec3 up) {
        Vec3 right = up.cross(face).normalize();
        return new Vec3[] {right, up};
    }
}

package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.ClientCircuits;
import com.jayptucker.heroesevolved.client.ClientCircuits.Line;
import com.jayptucker.heroesevolved.client.ClientCircuits.Post;
import com.jayptucker.heroesevolved.client.ClientCircuits.Stroke;
import com.jayptucker.heroesevolved.client.ClientReserves;
import com.jayptucker.heroesevolved.client.ClientReserves.Held;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.electro.Conduction;
import com.jayptucker.heroesevolved.electro.ElectroGeometry;
import com.jayptucker.heroesevolved.electro.ElectroMoves;
import com.jayptucker.heroesevolved.motion.BodyAnchors;
import com.jayptucker.heroesevolved.network.ClientArmPoseState;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.ElectroArt.*;
import static net.minecraft.util.Mth.*;

/**
 * The circuit, in {@link ElectroArt}'s lightning. Three blues, always meaning the same: <b>indigo</b> is waiting (a line that is
 * open sags, hums and writhes, and does nothing), <b>electric blue</b> is live (a leader laying it, a palm keeping it closed, a
 * wire being ridden), and <b>white</b> is now: the front runs the whole way round in the two ticks the server counts
 * ({@link ElectroGeometry#CLOSE_FRONT}), then all of it is struck at once. Live from {@link ClientCircuits}; what its owner
 * carries (the rungs up their back, the arc between the palms, Arc Flash and the blown fuse) from {@link ClientReserves}.
 */
final class CircuitArt {
    private static final float[] SMOKE = rgb(0x59617A), GLASS = rgb(0xA9CDBF), GLASS_EDGE = rgb(0xE6F7EF);
    private static final Vec3 UP = new Vec3(0, 1, 0);

    private CircuitArt() {}

    static boolean live() { return ClientCircuits.any() || ClientReserves.any("electrokinesis"); }

    static void drawLive(Canvas c) {
        if (c.solid()) return;
        for (Line line : ClientCircuits.lines()) if (!ClientCircuits.closing(line.owner)) waiting(c, line);
        for (Stroke stroke : ClientCircuits.strokes()) if (stroke.home()) home(c, stroke); else closed(c, stroke);
        for (Held held : ClientReserves.drawn("electrokinesis"))
            if (c.level.getEntity(held.entity) instanceof LivingEntity body && body.isAlive() && !body.isSpectator() && body.position().distanceToSqr(c.camera()) < 96 * 96) {
                if (body instanceof Player p) carried(c, held, p);
                // Anyone else carries nothing: all the server says of them is that they are the bolt (gifted/MobBolt).
                else if (held.flag(ElectroMoves.RIDING)) ridden(c, held, body, false);
            }
    }

    // ---- The line

    /** Its owner's end of it: the hand while they are casting, the hanging hand when they are not. */
    private static Vec3 end(Canvas c, int owner) {
        if (!(c.level.getEntity(owner) instanceof LivingEntity body)) return null;
        if (!(body instanceof Player p)) return ElectroGeometry.palm(body, c.partial);
        return first(p) ? hand(c, p, .62) : casting(owner) ? ElectroGeometry.hand(p, c.partial, .62) : BodyAnchors.mainShoulder(p, c.partial, true).add(0, -.6, 0);
    }
    private static boolean first(Entity p) { Minecraft mc = Minecraft.getInstance(); return p == mc.player && mc.options.getCameraType() == CameraType.FIRST_PERSON; }
    private static boolean casting(int entity) { var pose = ClientArmPoseState.get(entity); return pose != null && pose.name().startsWith("ELECTRO_"); }

    private static List<Vec3> route(Canvas c, int owner, List<Post> posts, boolean loop) {
        List<Vec3> out = new ArrayList<>(posts.size() + 2);
        Vec3 from = end(c, owner);
        if (from != null) out.add(from);
        for (Post post : posts) out.add(post.at(c.partial));
        if (loop && posts.size() > 2) out.add(posts.getFirst().at(c.partial));
        return out;
    }

    private static void waiting(Canvas c, Line line) {
        List<Vec3> route = route(c, line.owner, line.posts, line.loop);
        double now = c.level.getGameTime() + (double) c.partial;
        int skip = route.size() - line.posts.size() - (line.loop && line.posts.size() > 2 ? 1 : 0);
        for (int i = 1; i < route.size(); i++) {
            int post = Math.min(line.posts.size() - 1, i - skip);
            // Yourself to the first of them, seen from your own eyes, would lie across the view: it starts a little way out.
            float age = post < 0 ? 99 : (float) (now - line.posts.get(post).joined);
            int seed = line.owner * 131 + i * 17;
            if (line.kept) kept(c, route.get(i - 1), route.get(i), seed);
            else {
                if (age < 7) bolt(c, route.get(i - 1), route.get(i), age, .05F, 1, seed, ElectroGeometry.LEADER_TICKS, 0, 1, false);
                open(c, route.get(i - 1), route.get(i), seed, smooth(1.5F, 6, age), .075F);
            }
        }
        for (Post post : line.posts) wound(c, post, line.kept ? 1 : 0, (float) (now - post.wound), 1);
    }

    /**
     * One length of the line while it waits: it sags, it writhes slowly (one shape easing into the next, never flickering), and
     * every so often a short piece of it crackles brighter.
     */
    private static void open(Canvas c, Vec3 a, Vec3 b, int seed, float alpha, float sag) {
        double far = a.distanceTo(b);
        if (far < .1 || alpha < .01F) return;
        Vec3[] path = slack(c, a, b, seed, (float) Math.min(1.3, far * sag), (float) Math.min(.2, .05 + far * .02));
        if (c.soft()) c.ribbon(path, .15F, INDIGO, alpha * .5F, alpha * .5F);
        if (!c.glow()) return;
        c.ribbon(path, .075F, INDIGO, alpha * .85F, alpha * .85F);
        c.ribbon(path, .026F, BLUE, alpha * .8F, alpha * .8F);
        float t = c.time();
        int slot = (int) (t / 7) + seed;
        float in = frac(t / 7) * 7;
        if (hash(slot, 3) < .55F && in < 3.5F && path.length > 5) {
            int at = 1 + (int) (hash(slot, 5) * (path.length - 5)), n = Math.min(4, path.length - at);
            Vec3[] bit = new Vec3[n];
            for (int i = 0; i < n; i++) bit[i] = path[at + i].add((hash(slot, 10 + i) - .5) * .12, (hash(slot, 20 + i) - .5) * .12, (hash(slot, 30 + i) - .5) * .12);
            stroke(c, bit, .035F, alpha * (1 - in / 3.5F));
        }
    }

    /**
     * One length strung between two places with nobody on it yet (Sylar's Arc Lattice): it waits as a line does, and the white
     * front runs it in the last {@link ElectroGeometry#CLOSE_FRONT} ticks of {@code life}, so it is struck as its owner's hit lands.
     */
    static void strung(Canvas c, Vec3 a, Vec3 b, int seed, float t, float life) {
        if (c.solid()) return;
        float front = t - (life - ElectroGeometry.CLOSE_FRONT), k = clamp(front / ElectroGeometry.CLOSE_FRONT, 0, 1);
        if (t < 7) bolt(c, a, b, t, .06F, 1, seed, ElectroGeometry.LEADER_TICKS, 0, 1, false);
        open(c, a, b, seed, smooth(1.5F, 6, t) * (1 - k * .6F), .03F);
        if (k <= 0) return;
        Vec3[] path = channel(a, b, seed, 1), lit = java.util.Arrays.copyOf(path, Math.max(2, 1 + (int) (k * (path.length - 1))));
        stroke(c, lit, .12F, 1);
        if (c.glow()) { c.ribbon(lit, .09F, CORE, 1, 1); c.glow(lit[lit.length - 1], .8F, CORE, .9F); }
    }

    private static Vec3[] slack(Canvas c, Vec3 a, Vec3 b, int seed, float sag, float wander) {
        double far = a.distanceTo(b);
        Vec3 axis = b.subtract(a).normalize(), right = side(axis), up = axis.cross(right);
        int n = clamp(5 + (int) (far * 1.5), 6, 28);
        float t = c.time() / 6, k = smooth(0, 1, frac(t));
        int s0 = seed * 7 + (int) t, s1 = s0 + 1;
        Vec3[] out = new Vec3[n];
        for (int i = 0; i < n; i++) {
            float u = i / (n - 1F), edge = sin(PI * u);
            float x = lerp(k, hash(s0, i * 2), hash(s1, i * 2)) - .5F, y = lerp(k, hash(s0, i * 2 + 1), hash(s1, i * 2 + 1)) - .5F;
            out[i] = a.lerp(b, u).add(right.scale(x * 2 * wander * edge)).add(up.scale(y * 2 * wander * edge)).add(0, -4 * u * (1 - u) * sag, 0);
        }
        return out;
    }

    /** Kept closed by a palm on the floor: struck again every other tick, pulses running out along it. */
    private static void kept(Canvas c, Vec3 a, Vec3 b, int seed) {
        Vec3[] path = channel(a, b, seed + (int) (c.tick() / 2) * 31, .9F);
        stroke(c, path, .075F, .85F);
        if (!c.glow()) return;
        for (int i = 0; i < 2; i++) c.glow(path[clamp((int) (frac(c.time() * .16F + i * .5F) * (path.length - 1)), 0, path.length - 1)], .26F, ION, .6F);
    }

    /** The turns of it round one body, wound in from outside as each goes on. {@code live}: 0 waiting, 1 closed. */
    private static void wound(Canvas c, Post post, float live, float since, float alpha) {
        Entity body = post.body();
        if (body == null) {
            Vec3 at = post.at(c.partial);
            if (c.glow()) { c.glow(at, .34F, live > 0 ? ION : BLUE, alpha * (.35F + .3F * live)); c.glow(at, .1F, CORE, alpha * .6F); }
            ring(c, at, UP, .72F, .03F, c.time() * .1F, TWO_PI - .8F, alpha * (.35F + .5F * live));
            return;
        }
        if (first(body)) return;
        Vec3 feet = body.getPosition(c.partial);
        float h = body.getBbHeight(), r = body.getBbWidth() * .5F + .13F, in = smooth(0, 5, since), turns = Math.max(1, post.turns);
        float spin = c.time() * (live > 0 ? .5F : .07F) + body.getId();
        // Heavier with every turn: it is meant to be read from across a fight.
        float width = Math.min(.09F, .035F + .008F * turns), tall = h * Math.min(.66F, .16F + .13F * turns), low = h * .5F - tall / 2;
        int steps = clamp((int) (turns * 14), 16, 70);
        if (post.friend) {
            if (c.glow()) c.helix(feet.add(0, .1, 0), h * .9F, r + .04F, r * .8F, 2, -spin * 2, .04F, ION, alpha * .5F, 30);
            return;
        }
        if (c.soft()) c.helix(feet.add(0, low, 0), tall, r + (1 - in) * .8F, r, turns, spin, width * 2.4F, INDIGO, alpha * .55F * in, steps);
        if (!c.glow()) return;
        c.helix(feet.add(0, low, 0), tall, r + (1 - in) * .8F, r, turns, spin, width * 1.5F, live > 0 ? BLUE : INDIGO, alpha * in, steps);
        c.helix(feet.add(0, low, 0), tall, r + (1 - in) * .8F, r, turns, spin, width * .5F, live > 0 ? CORE : BLUE, alpha * in, steps);
    }

    /** The closing: the white front runs the whole of it in two ticks, and on the second everything on it is struck. */
    private static void closed(Canvas c, Stroke s) {
        float t = (float) (c.level.getGameTime() - s.at()) + c.partial;
        if (t < 0) return;
        List<Vec3> route = route(c, s.owner(), s.posts(), s.loop());
        int lengths = route.size() - 1;
        float weight = Math.min(.17F, .085F + .009F * s.posts().size()), left = 1 - smooth(8, ClientCircuits.STROKE, t);
        for (int i = 1; i <= lengths; i++) {
            Vec3 a = route.get(i - 1), b = route.get(i);
            int seed = s.owner() * 97 + i * 41 + (int) (s.at() % 9973);
            if (t < ElectroGeometry.CLOSE_FRONT) {
                float k = clamp(t / ElectroGeometry.CLOSE_FRONT * lengths - (i - 1), 0, 1);
                open(c, a, b, s.owner() * 131 + i * 17, 1 - k, .075F);
                if (k <= 0) continue;
                Vec3[] path = channel(a, b, seed, 1);
                Vec3[] lit = java.util.Arrays.copyOf(path, Math.max(2, 1 + (int) (k * (path.length - 1))));
                stroke(c, lit, weight * .9F, 1);
                if (c.glow()) { c.ribbon(lit, weight * .7F, CORE, 1, 1); if (k < 1) c.glow(lit[lit.length - 1], .7F, CORE, .9F); }
            } else bolt(c, a, b, t - ElectroGeometry.CLOSE_FRONT, weight, left, seed, 0, 2, 2, false);
        }
        float since = t - ElectroGeometry.CLOSE_FRONT;
        for (int i = 0; i < s.posts().size(); i++) {
            Post post = s.posts().get(i);
            if (since < 0) { wound(c, post, 0, 99, 1); continue; }
            float out = 1 - smooth(0, 7, since);
            wound(c, post, 1, 99, out);
            Vec3 at = post.at(c.partial);
            if (c.glow() && since < 3) c.glow(at, 1.5F * (1 - since / 3) + .3F, CORE, .75F * (1 - since / 3));
            int from = Math.min(route.size() - 1, i + route.size() - s.posts().size() - (s.loop() && s.posts().size() > 2 ? 1 : 0)) - 1;
            if (post.body() != null && from >= 0) {
                Vec3 toward = route.get(from).subtract(at);
                if (toward.lengthSqr() > .01) contact(c, at.add(toward.normalize().scale(post.body().getBbWidth() * .5)), toward.normalize(), post.body().getBbWidth() * 1.3F, since, out, s.owner() + i * 7);
            }
        }
    }

    /** Drunk: it runs the other way, from the far end into them, and the line goes out behind it. */
    private static void home(Canvas c, Stroke s) {
        float t = (float) (c.level.getGameTime() - s.at()) + c.partial;
        if (t < 0 || !(c.level.getEntity(s.owner()) instanceof Player owner)) return;
        List<Vec3> route = route(c, s.owner(), s.posts(), false);
        int lengths = route.size() - 1;
        float k = smooth(0, 9, t);
        for (int i = 1; i <= lengths; i++) {
            // From the last length back to the first, each goes out as the current leaves it.
            float out = clamp(k * lengths - (lengths - i), 0, 1);
            Vec3[] path = channel(route.get(i), route.get(i - 1), s.owner() * 53 + i * 41 + (int) (c.tick() / 2), .9F);
            int first = (int) (out * (path.length - 2));
            if (first >= path.length - 1) continue;
            stroke(c, java.util.Arrays.copyOfRange(path, first, path.length), .08F, 1 - out * .5F);
            if (c.glow() && out > 0) c.glow(path[first], .5F, CORE, .85F);
        }
        Vec3 chest = owner.getPosition(c.partial).add(0, 1.15, 0);
        if (!first(owner)) knot(c, chest, .1F + .22F * k, c.time() * .5F, fade(t, ClientCircuits.HOME, 3, 6), s.owner());
        if (c.glow()) c.glow(chest, .5F + 1.2F * k, BLUE, .4F * fade(t, ClientCircuits.HOME, 4, 6));
    }

    // ---- What they carry

    private static void carried(Canvas c, Held held, Player body) {
        float t = c.time();
        boolean mine = first(body), unseen = body.isInvisible() && !mine;
        if (held.flag(ElectroMoves.SPEAR)) {
            Vec3 palm = mine ? hand(c, body, .7) : casting(body.getId()) ? ElectroGeometry.hand(body, c.partial, .6) : BodyAnchors.mainShoulder(body, c.partial, true).add(0, -.6, 0);
            Vec3 along = body.getViewVector(c.partial).add(0, .12, 0).normalize();
            glass(c, palm.subtract(along.scale(.6)), palm.add(along.scale(mine ? .8 : 1.1)), 1, body.getId());
        }
        // There is no body for the rest of it to be on.
        if (held.flag(ElectroMoves.RIDING)) { ridden(c, held, body, mine); return; }
        if (unseen) return;
        if (!mine) back(c, held, body, t);
        palms(c, held, body, t, mine);
        if (held.surging()) flash(c, held, body, t, mine);
        if (held.spent()) smoke(c, body, t);
        if (held.flag(ElectroMoves.WIRE)) slid(c, body, t);
        if (held.growth >= 2) grown(c, held, body, t, mine);
    }

    /**
     * The rungs: short arcs between two faint uprights up their back, belt to shoulders, one for each that is home. Each climbs
     * a little way in its own place and is struck again, so they can always be counted.
     */
    private static void back(Canvas c, Held held, Player body, float t) {
        int most = Math.max(1, Math.round(held.capacity));
        float home = held.surging() ? most : held.shown;
        if (held.spent() || home < .05F) return;
        Vec3 right = BodyAnchors.shoulder(body, c.partial, true), left = BodyAnchors.shoulder(body, c.partial, false), top = right.lerp(left, .5);
        Vec3 belt = body.getPosition(c.partial).add(0, body.isCrouching() ? .62 : .76, 0), across = right.subtract(left).normalize();
        Vec3 spine = top.subtract(belt), behind = spine.cross(across).normalize();
        // Whichever way the cross came out, the back is away from where the chest faces.
        double yaw = Math.toRadians(rotLerp(c.partial, body.yBodyRotO, body.yBodyRot));
        if (behind.dot(new Vec3(-Math.sin(yaw), 0, Math.cos(yaw))) > 0) behind = behind.scale(-1);
        Vec3 foot = belt.add(behind.scale(.24)), head = top.add(behind.scale(.24));
        double wide = .17;
        if (c.glow()) for (int i = -1; i < 2; i += 2) c.line(foot.add(across.scale(wide * i)), head.add(across.scale(wide * i)), .02F, INDIGO, .5F, .5F);
        for (int i = 0; i < most; i++) {
            float whole = clamp(home - i, 0, 1);
            if (whole < .05F) break;
            float climb = frac(t * .035F + hash(body.getId(), i)), slot = (i + .25F + .5F * climb) / most;
            Vec3 mid = foot.lerp(head, slot);
            // One still on its way back is a thread; one that is home is an arc.
            float bright = whole < .98F ? .3F * whole : .9F * fade(climb, 1, .12F, .12F);
            int s = body.getId() * 31 + i * 7 + (int) (t / 2 + i * .5F) * 13;
            Vec3[] arc = new Vec3[6];
            for (int j = 0; j < arc.length; j++) {
                float u = j / (arc.length - 1F), edge = sin(PI * u);
                arc[j] = mid.add(across.scale(wide * (u * 2 - 1))).add(spine.scale((hash(s, j) - .4) * .09 * edge)).add(behind.scale(.05 * edge + (hash(s, j + 9) - .5) * .05 * edge));
            }
            stroke(c, arc, .022F, bright);
            if (c.glow()) for (int e = 0; e < 2; e++) c.glow(arc[e * (arc.length - 1)], .05F, ION, bright * .8F);
        }
    }

    /** The gap between their hands: sparks in it as it fills, a standing arc when Arc Flash is ready, and the rungs again for their own eyes. */
    private static void palms(Canvas c, Held held, Player body, float t, boolean mine) {
        boolean ready = held.glow >= 1 && !held.spent(), surging = held.surging();
        Vec3 a, b, bow;
        if (mine) {
            Vec3 look = body.getViewVector(c.partial), right = Vec3.directionFromRotation(0, body.getViewYRot(c.partial) + 90), up = right.cross(look).normalize();
            Vec3 mid = c.camera().add(look.scale(.92)).subtract(up.scale(.52));
            a = mid.add(right.scale(.36)); b = mid.subtract(right.scale(.36)); bow = up;
            float seen = Math.max(held.lit(c.partial), held.eased(ElectroMoves.LINE, c.partial)) * .75F;
            int most = Math.max(1, Math.round(held.capacity));
            if (seen > .02F && !surging && !held.spent()) for (int i = 0; i < most; i++) {
                float whole = clamp(held.shown - i, 0, 1);
                if (whole < .98F) break;
                int s = body.getId() + i * 7 + (int) (t / 2 + i * .5F) * 13;
                stroke(c, bowed(a, b, bow, .035 + .024 * i, .012F, s), .0045F, seen);
            }
        } else {
            a = casting(body.getId()) ? ElectroGeometry.fist(body, c.partial, true) : BodyAnchors.shoulder(body, c.partial, true).add(0, -.62, 0);
            b = casting(body.getId()) ? ElectroGeometry.fist(body, c.partial, false) : BodyAnchors.shoulder(body, c.partial, false).add(0, -.62, 0);
            double yaw = Math.toRadians(rotLerp(c.partial, body.yBodyRotO, body.yBodyRot));
            bow = new Vec3(-Math.sin(yaw), .15, Math.cos(yaw));
        }
        if (!ready && !surging) {
            // How near it is: a spark across now and then, oftener the fuller.
            int s = body.getId() * 3 + (int) (t / 3);
            if (held.glowShown > .05F && hash(s, 1) < held.glowShown * .7F) stroke(c, bowed(a, b, bow, mine ? .1 : .22, mine ? .02F : .06F, s), mine ? .006F : .018F, .7F * (1 - frac(t / 3)));
            return;
        }
        int s = body.getId() * 3 + (int) (t / 2) * 11;
        float width = (mine ? .012F : .04F) * (surging ? 1.5F : 1);
        stroke(c, bowed(a, b, bow, mine ? .14 : .28, mine ? .025F : .08F, s), width, .95F);
        if (surging || hash(s, 4) < .5F) stroke(c, bowed(a, b, bow, mine ? .2 : .36, mine ? .035F : .1F, s + 5), width * .6F, .7F);
        if (c.glow()) for (Vec3 palm : new Vec3[]{a, b}) c.glow(palm, mine ? .06F : .2F, ION, .7F);
    }
    private static Vec3[] bowed(Vec3 a, Vec3 b, Vec3 bow, double out, float wander, int seed) {
        Vec3[] path = new Vec3[9];
        for (int i = 0; i < path.length; i++) {
            float u = i / (path.length - 1F), edge = sin(PI * u);
            path[i] = a.lerp(b, u).add(bow.scale(out * edge)).add((hash(seed, i) - .5) * 2 * wander * edge, (hash(seed, i + 20) - .5) * 2 * wander * edge, (hash(seed, i + 40) - .5) * 2 * wander * edge);
        }
        return path;
    }

    /** Arc Flash: they hang in the air and it comes off them everywhere, reaching for the ground. */
    private static void flash(Canvas c, Held held, Player body, float t, boolean mine) {
        Vec3 feet = body.getPosition(c.partial), chest = feet.add(0, 1.05, 0);
        float hard = 1 + .5F * held.burn(c.partial);
        int count = minimal() ? 3 : held.burning() ? 9 : 6;
        for (int i = 0; i < count; i++) {
            float clock = t / 3 + i * .37F, in = frac(clock);
            int s = body.getId() * 13 + (int) clock * 29 + i * 101;
            float turn = hash(s, 1) * TWO_PI, out = 1.1F + 1.5F * hash(s, 2) * hard;
            boolean down = i % 3 != 0;
            Vec3 tip = down ? new Vec3(feet.x + cos(turn) * out, floor(c, feet), feet.z + sin(turn) * out) : chest.add(cos(turn) * out, (hash(s, 3) - .3) * 1.6, sin(turn) * out);
            if (mine && !down) continue;
            Vec3 from = down ? feet.add(cos(turn) * .16, .1, sin(turn) * .16) : chest.add(cos(turn) * .3, (hash(s, 4) - .5) * .8, sin(turn) * .3);
            fork(c, from, tip, .035F * hard, .85F * (1 - in), s, 1);
            if (down) scorch(c, tip, .25F, .6F * (1 - in), s);
        }
        if (c.glow() && !mine) c.glow(chest, 1.5F * hard, BLUE, .22F + .06F * sin(t * .9F));
        if (c.glow()) c.glow(new Vec3(feet.x, floor(c, feet) + .06, feet.z), 1.7F, BLUE, .3F, floor(c, feet));
    }
    private static double floor(Canvas c, Vec3 feet) {
        BlockPos at = BlockPos.containing(feet);
        for (int i = 0; i < 6; i++, at = at.below()) {
            var shape = c.level.getBlockState(at).getCollisionShape(c.level, at);
            if (!shape.isEmpty() && at.getY() + shape.max(net.minecraft.core.Direction.Axis.Y) <= feet.y + .1) return at.getY() + shape.max(net.minecraft.core.Direction.Axis.Y) + .03;
        }
        return feet.y - .3;
    }

    /** A blown fuse: nothing lights. Smoke off the shoulders, and one spark that comes to nothing. */
    private static void smoke(Canvas c, Player body, float t) {
        Vec3 right = BodyAnchors.shoulder(body, c.partial, true), left = BodyAnchors.shoulder(body, c.partial, false);
        if (c.soft()) for (int i = 0; i < (minimal() ? 3 : 7); i++) {
            float life = 24, clock = t + i * life / 7, e = clock % life / life;
            int s = body.getId() + (int) (clock / life) * 17 + i * 5;
            Vec3 at = (i % 2 == 0 ? right : left).add((hash(s, 1) - .5) * .3 + e * (hash(s, 3) - .5) * .5, .1 + e * 1.1, (hash(s, 2) - .5) * .3 + e * (hash(s, 4) - .5) * .5);
            c.glow(at, .1F + .3F * e, SMOKE, .5F * sin(PI * Math.min(1, e * 1.1F)));
        }
        int s = body.getId() * 7 + (int) (t / 5);
        if (hash(s, 1) < .3F && frac(t / 5) < .4F) fork(c, right.lerp(left, hash(s, 2)), right.lerp(left, hash(s, 3)).add(0, -.4, 0), .015F, .6F, s, 0);
    }

    /** How many ticks of the way behind them are still lit, and how thick the bolt is where they are. */
    private static final int TAIL = 9;
    private static final float THICK = .4F;

    /**
     * Ride the Lightning held: there is nobody, only a bolt as thick as one. The channel stays where it was struck, as real
     * ones do, so what runs up behind them is the way they came, going out from the far end; two thinner strands wind round it
     * and it throws branches at whatever it passes. In their own eyes, what it is like inside one.
     */
    private static void ridden(Canvas c, Held held, LivingEntity body, boolean mine) {
        if (mine && body instanceof Player p) { inside(c, p); return; }
        Vec3 up = new Vec3(0, body.getBbHeight() * .5, 0), head = body.getPosition(c.partial).add(up);
        List<Vec3> way = new ArrayList<>();
        way.add(head);
        int n = 0;
        for (Vec3 was : held.trail) {
            // The newest is where this tick ends: ahead of what is drawn.
            if (n++ == 0) continue;
            Vec3 at = was.add(up);
            if (n > TAIL + 1 || at.distanceToSqr(way.getLast()) > 36) break;
            way.add(at);
        }
        long tick = c.level.getGameTime() % 100000;
        float flicker = .86F + .14F * hash(body.getId(), (int) (tick / 2));
        List<Vec3> path = new ArrayList<>();
        path.add(head);
        for (int i = 1; i < way.size(); i++) {
            Vec3[] bit = channel(way.get(i - 1), way.get(i), body.getId() * 7 + (int) (tick - i), 2.1F);
            for (int j = 1; j < bit.length; j++) path.add(bit[j]);
        }
        Vec3 aim = body.getViewVector(c.partial);
        if (path.size() > 1) {
            int m = path.size();
            float[] wide = new float[m], lit = new float[m];
            Vec3[] line = path.toArray(Vec3[]::new);
            for (int i = 0; i < m; i++) { float u = i / (float) (m - 1); wide[i] = THICK * (float) Math.pow(1 - u, .7) + .015F; lit[i] = flicker * (1 - u * u); }
            thick(c, line, wide, lit);
            for (int k = 0; k < (minimal() ? 1 : 2); k++) {
                Vec3[] strand = new Vec3[m];
                float[] thin = new float[m];
                for (int i = 0; i < m; i++) {
                    Vec3 axis = line[Math.max(0, i - 1)].subtract(line[Math.min(m - 1, i + 1)]);
                    axis = axis.lengthSqr() < 1e-6 ? aim : axis.normalize();
                    Vec3 right = side(axis), over = axis.cross(right);
                    float turn = i * .8F + k * PI - c.time() * .5F, u = i / (float) (m - 1), out = (.46F - .3F * u) * (.75F + .5F * hash((int) tick / 2 + k, i));
                    strand[i] = line[i].add(right.scale(cos(turn) * out)).add(over.scale(sin(turn) * out));
                    thin[i] = .07F * (1 - u) + .01F;
                }
                thick(c, strand, thin, lit);
            }
        }
        // Branches: thrown off as it goes by, at the ground if that is near, and gone in five ticks.
        for (int i = 1; i < Math.min(6, way.size()); i++) for (int k = 0; k < (minimal() ? 1 : 2); k++) {
            int s = body.getId() + (int) (tick - i) * 31 + k * 7;
            if (hash(s, 1) > .75F) continue;
            Vec3 from = way.get(i), low = new Vec3(from.x, floor(c, from), from.z), out = new Vec3(hash(s, 2) - .5, hash(s, 3) - .35, hash(s, 4) - .5).normalize().scale(1 + 1.7 * hash(s, 5));
            boolean down = k == 0 && from.y - low.y < 3.4 && low.y < from.y - .3;
            Vec3 tip = down ? low.add(out.x * .7, 0, out.z * .7) : from.add(out);
            float a = 1 - i / 6F;
            fork(c, from, tip, .06F * a + .015F, a, s, 2);
            if (down) scorch(c, tip, .5F, .8F * a, s);
        }
        // The head of it: feeling its way ahead, and what lights everything round it.
        for (int i = 0; i < 4; i++) {
            int s = body.getId() * 3 + (int) tick * 13 + i;
            Vec3 tip = head.add(aim.scale(1.1 + 1.3 * hash(s, 1))).add((hash(s, 2) - .5) * 1.3, (hash(s, 3) - .5) * 1.3, (hash(s, 4) - .5) * 1.3);
            fork(c, head, tip, .06F, .9F, s, 1);
        }
        knot(c, head, .42F, c.time() * .6F, 1, body.getId());
        if (c.glow()) {
            c.glow(head, 2.6F, BLUE, .4F * flicker);
            double low = floor(c, body.getPosition(c.partial));
            if (head.y - low < 4) c.glow(new Vec3(head.x, low + .06, head.z), 3.2F, BLUE, .4F * (float) (1 - (head.y - low) / 4), low);
        }
    }

    /** A stroke whose width and light change along it. */
    private static void thick(Canvas c, Vec3[] path, float[] width, float[] alpha) {
        if (c.soft()) c.ribbon(path, by(width, 2.7F), INDIGO, by(alpha, .6F));
        if (!c.glow()) return;
        c.ribbon(path, by(width, 1.9F), BLUE, by(alpha, .5F));
        c.ribbon(path, width, ION, by(alpha, .8F));
        c.ribbon(path, by(width, .42F), CORE, alpha);
    }
    private static float[] by(float[] of, float k) { float[] out = new float[of.length]; for (int i = 0; i < out.length; i++) out[i] = of[i] * k; return out; }

    /** From inside: strands of it running back past the eyes, all round and never across the middle. */
    private static void inside(Canvas c, Player body) {
        Vec3 aim = body.getViewVector(c.partial), right = Vec3.directionFromRotation(0, body.getViewYRot(c.partial) + 90), over = right.cross(aim).normalize();
        long tick = c.level.getGameTime() % 100000;
        int count = minimal() ? 4 : 9;
        for (int i = 0; i < count; i++) {
            float clock = tick / 3F + c.partial / 3F + i * .29F, in = frac(clock);
            int s = body.getId() + (int) clock * 17 + i * 101;
            float turn = (i + .7F * hash(s, 1)) * TWO_PI / count;
            Vec3 round = right.scale(cos(turn) * 1.25).add(over.scale(sin(turn) * .85));
            double far = 11 - 9 * in;
            Vec3 a = c.camera().add(aim.scale(far)).add(round.scale(1.25 + .1 * far)), b = c.camera().add(aim.scale(Math.max(.5, far - 5))).add(round);
            stroke(c, channel(a, b, s, .8F), .022F + .012F * hash(s, 2), .8F * sin(PI * Math.min(1, in * 1.15F)));
        }
        if (c.glow()) c.glow(c.camera().subtract(over.scale(1.6)).add(aim.scale(1.1)), 1.3F, BLUE, .22F);
    }

    /** On the wire: sparks thrown back off both soles. */
    private static void slid(Canvas c, Player body, float t) {
        Vec3 v = body.position().subtract(new Vec3(body.xo, body.yo, body.zo));
        if (v.lengthSqr() < .01) return;
        Vec3 feet = body.getPosition(c.partial), back = v.normalize().scale(-1), across = side(back);
        for (int i = 0; i < (minimal() ? 2 : 5); i++) {
            float clock = t / 2.5F + i * .31F, in = frac(clock);
            int s = body.getId() + (int) clock * 23 + i * 7;
            Vec3 from = feet.add(across.scale((i % 2 * 2 - 1) * .13)).add(0, .04, 0);
            Vec3 tip = from.add(back.scale(.5 + 1.1 * hash(s, 1))).add(across.scale((hash(s, 2) - .5) * .7)).add(0, .1 + .5 * hash(s, 3), 0);
            fork(c, from.lerp(tip, in * .4), tip, .02F, .9F * (1 - in), s, 0);
        }
        if (c.glow()) c.glow(feet.add(0, .05, 0), .45F, ION, .5F);
    }

    /** Grown: eyes that light while a line of theirs is open, and sparks where they tread on metal or in the wet. */
    private static void grown(Canvas c, Held held, Player body, float t, boolean mine) {
        float open = held.eased(ElectroMoves.LINE, c.partial);
        if (!mine && open > .02F && c.glow()) {
            Vec3 look = body.getViewVector(c.partial), across = Vec3.directionFromRotation(0, body.getViewYRot(c.partial) + 90);
            Vec3 eyes = body.getEyePosition(c.partial).add(BodyAnchors.neck(body, c.partial)).add(look.scale(.27));
            for (int i = -1; i < 2; i += 2) { c.glow(eyes.add(across.scale(.12 * i)), .09F, ION, .8F * open); c.glow(eyes.add(across.scale(.12 * i)), .035F, CORE, open); }
        }
        double speed = body.getX() - body.xo, sideways = body.getZ() - body.zo;
        if (!body.onGround() || speed * speed + sideways * sideways < .003) return;
        BlockPos under = BlockPos.containing(body.getX(), body.getY() - .2, body.getZ());
        if (!body.isInWaterOrRain() && !Conduction.conductive(c.level.getBlockState(under))) return;
        float step = t / 6;
        int s = body.getId() + (int) step * 7;
        if (frac(step) > .45F) return;
        Vec3 foot = body.getPosition(c.partial).add((hash(s, 1) - .5) * .4, .04, (hash(s, 2) - .5) * .4);
        for (int i = 0; i < 3; i++) fork(c, foot, foot.add((hash(s, 5 + i) - .5) * 1.1, .03 + .2 * hash(s, 15 + i), (hash(s, 25 + i) - .5) * 1.1), .02F, .8F * (1 - frac(step) / .45F), s + i, 0);
    }

    // ---- Its set pieces

    static void draw(Canvas c, Active a, float t) {
        Vec3 at = a.origin(), end = a.target();
        LivingEntity body = a.bound(c) instanceof LivingEntity l ? l : null;
        Vec3 feet = body == null ? at : body.getPosition(c.partial);
        float size = a.scale(), life = a.piece().ticks;
        int seed = a.seed();
        switch (a.piece()) {
            case ELECTRO_ROD -> rod(c, at, end, t, life, seed);
            case ELECTRO_ARC_FLASH -> {
                if (c.solid()) return;
                Vec3 chest = feet.add(0, 1.1, 0);
                int arms = minimal() ? 5 : 12;
                for (int i = 0; i < arms; i++) {
                    float turn = (i + hash(seed, i) * .7F) * TWO_PI / arms;
                    double out = size * (.3 + .35 * hash(seed, i + 40));
                    Vec3 tip = i % 2 == 0 ? new Vec3(feet.x + cos(turn) * out, floor(c, feet), feet.z + sin(turn) * out) : chest.add(cos(turn) * out, 1 + 2.4 * hash(seed, i + 60), sin(turn) * out);
                    bolt(c, chest, tip, t - i % 3, .1F, fade(t, life, 0, 9), seed + i * 53, 2, 2, 3, false);
                }
                scorch(c, new Vec3(feet.x, floor(c, feet), feet.z), 2.4F, .8F * fade(t, life, 2, 12), seed);
                if (c.glow() && t < 5) { c.glow(chest, 1 + t, CORE, .9F * (1 - t / 5)); c.glow(chest, 3 + 2 * t, BLUE, .6F * (1 - t / 5)); }
            }
            case ELECTRO_FUSE -> {
                if (c.solid()) return;
                Vec3 chest = feet.add(0, 1.15, 0);
                if (c.glow() && t < 3) { c.glow(chest, 1.6F * size, CORE, .9F * (1 - t / 3)); c.glow(chest, 3 * size, BLUE, .5F * (1 - t / 3)); }
                // Everything it had falls out of it, and goes out on the floor.
                for (int i = 0; i < (minimal() ? 5 : 14); i++) {
                    float turn = hash(seed, i) * TWO_PI, out = 1.4F * hash(seed, i + 20) * size, e = Math.max(0, t - 1 - 2 * hash(seed, i + 40));
                    double y = chest.y + (.12 + .1 * hash(seed, i + 60)) * e - .02 * e * e;
                    if (y < feet.y + .03) continue;
                    Vec3 p = new Vec3(feet.x + cos(turn) * (.2 + out * e / 14), y, feet.z + sin(turn) * (.2 + out * e / 14));
                    if (c.glow()) { c.glow(p, .1F, ION, 1 - e / 18); c.glow(p, .04F, CORE, 1 - e / 18); }
                }
                if (c.soft()) for (int i = 0; i < (minimal() ? 4 : 10); i++) {
                    float e = clamp((t - i * .8F) / 32, 0, 1);
                    if (e <= 0) continue;
                    Vec3 p = chest.add((hash(seed, i + 80) - .5) * .7 * (1 + e), .1 + 1.9 * e * size, (hash(seed, i + 90) - .5) * .7 * (1 + e));
                    c.glow(p, (.2F + .5F * e) * size, SMOKE, .55F * sin(PI * e));
                }
            }
            case ELECTRO_JUMP -> {
                // Started again: it climbs from the floor through both feet and lands in the chest.
                if (c.solid()) return;
                double tall = body == null ? 1.8 : body.getBbHeight(), wide = body == null ? .5 : body.getBbWidth() * .8;
                Vec3 heart = feet.add(0, tall * .62, 0);
                for (int i = 0; i < 4; i++) {
                    float turn = i * HALF_PI + hash(seed, i);
                    Vec3 root = feet.add(cos(turn) * (wide + .5), .05, sin(turn) * (wide + .5)), hip = feet.add(cos(turn) * wide * .5, tall * .35, sin(turn) * wide * .5);
                    bolt(c, root, hip, t - i % 2, .06F * size, fade(t, life, 0, 6), seed + i * 19, 2, 1, 1, false);
                    bolt(c, hip, heart, t - 1 - i % 2, .06F * size, fade(t, life, 0, 6), seed + i * 23, 1, 1, 1, false);
                }
                if (c.glow()) { float beat = Math.max(0, 1 - Math.abs(t - 4) / 3); c.glow(heart, (.5F + .9F * beat) * size, CORE, .85F * beat); c.glow(heart, 1.6F * size, BLUE, .5F * beat); }
            }
            case ELECTRO_SPEAR -> {
                if (c.solid()) return;
                if (size > 1.5F) {
                    // One tick of its flight; the next piece carries on from where this one ends.
                    if (t > 1.6F) return;
                    Vec3 step = end.subtract(at), along = step.normalize(), nose = at.add(step.scale(Math.min(1, t)));
                    glass(c, nose.subtract(along.scale(1.7)), nose, 1, 11);
                    fork(c, nose.subtract(along.scale(3.2)), nose.subtract(along.scale(1.2)), .03F, .7F, seed + (int) c.tick(), 0);
                } else {
                    float in = fade(t, life, 2, 3);
                    glass(c, at.add(0, -.15, 0), at.add(.12, 1.55, .08), in, 11);
                    if (c.glow()) c.glow(at.add(.12, 1.55, .08), .18F + .05F * sin(c.time() * .3F), ION, .6F * in);
                    if (hash((int) (c.time() / 5), 3) < .35F) fork(c, at.add(.1, 1.5, .06), at.add(.03, .5, 0), .015F, .7F * in, (int) (c.time() / 2), 0);
                }
            }
            case ELECTRO_TRIP_LINE -> {
                if (c.solid()) return;
                float in = fade(t, life, 2, 8);
                if (t < 5) bolt(c, at, end, t, .05F, 1, seed, 1, 0, 0, false);
                open(c, at, end, seed, in, .012F);
                if (c.glow()) for (Vec3 tip : new Vec3[]{at, end}) { c.glow(tip, .2F, BLUE, .55F * in); c.glow(tip, .07F, CORE, .7F * in); }
            }
            case ELECTRO_WIRE -> {
                if (c.solid()) return;
                Held held = body == null ? null : ClientReserves.get(body.getId(), "electrokinesis");
                boolean on = held != null && held.flag(ElectroMoves.WIRE);
                float in = t < 4 ? 1 : held == null ? fade(t, 12, 0, 8) : on ? 1 : held.eased(ElectroMoves.WIRE, c.partial);
                Vec3 a0 = at.add(0, .1, 0), b0 = end.add(0, .1, 0);
                if (t < 8 && body instanceof Player p) bolt(c, t < 2 ? nearHand(c, p, .7, a0) : a0, b0, t, .07F, 1, seed, 2, 1, 1, false);
                if (t < 2 || in < .02F) return;
                Vec3[] path = slack(c, a0, b0, seed, .05F, .05F);
                if (c.soft()) c.ribbon(path, .17F, INDIGO, .5F * in, .5F * in);
                if (c.glow()) {
                    c.ribbon(path, .08F, BLUE, .8F * in, .8F * in); c.ribbon(path, .025F, CORE, .9F * in, .9F * in);
                    c.glow(path[clamp((int) (frac(c.time() * .12F) * (path.length - 1)), 0, path.length - 1)], .22F, ION, .6F * in);
                    c.glow(b0, .4F, ION, .6F * in);
                }
            }
            case ELECTRO_BECOME -> { if (!c.solid() && t < 10 && body instanceof LivingEntity p) become(c, p, end.subtract(at), t, seed); }
            case ELECTRO_REFORM -> { if (!c.solid()) reform(c, body instanceof LivingEntity p ? p : null, feet, end.subtract(at), t, seed); }
            default -> { }
        }
    }

    /** Where a body is held together: the neck, both fists by way of the shoulders, both feet by way of the hips. */
    private static Vec3[][] frame(Canvas c, LivingEntity p) {
        Vec3 feet = p.getPosition(c.partial), right = BodyAnchors.shoulder(p, c.partial, true), left = BodyAnchors.shoulder(p, c.partial, false);
        Vec3 across = right.subtract(left).normalize(), neck = right.lerp(left, .5), hips = feet.add(0, .75, 0).add(neck.subtract(feet).multiply(.3, 0, .3)), chest = neck.lerp(hips, .4);
        return new Vec3[][]{
                {chest, neck, neck.add(BodyAnchors.neck(p, c.partial)).add(0, .42, 0)},
                {chest, right, ElectroGeometry.fist(p, c.partial, true)}, {chest, left, ElectroGeometry.fist(p, c.partial, false)},
                {chest, hips.add(across.scale(.12)), feet.add(across.scale(.16)).add(0, .05, 0)}, {chest, hips.subtract(across.scale(.12)), feet.subtract(across.scale(.16)).add(0, .05, 0)}};
    }

    /** Coming apart: it runs in from the ends of them to the chest, thicker each tick, and what is there strains ahead. */
    private static void become(Canvas c, LivingEntity p, Vec3 aim, float t, int seed) {
        float k = smooth(0, 7, t), out = 1 - smooth(7, 10, t);
        int s = seed + (int) c.tick();
        if (first(p) && p instanceof Player me) {
            Vec3 palm = hand(c, me, .7);
            for (int i = 0; i < 3; i++) fork(c, palm, palm.add(aim.scale(1.2 + 2 * k * hash(s, i))).add((hash(s, i + 5) - .5) * .7, (hash(s, i + 9) - .5) * .5, (hash(s, i + 14) - .5) * .7), .012F + .02F * k, .85F * out, s + i, 1);
            if (c.glow()) c.glow(palm, .15F + .3F * k, ION, .6F * out);
            return;
        }
        Vec3[][] frame = frame(c, p);
        for (int i = 0; i < frame.length; i++) {
            Vec3[] limb = frame[i];
            float in = clamp(t / 4 - i * .12F, 0, 1);
            if (in <= 0) continue;
            for (int j = limb.length - 1; j > 0; j--) fork(c, limb[j], limb[j - 1], .02F + .085F * k, in * out, s + i * 11 + j, 1);
        }
        Vec3 chest = frame[0][0];
        for (int i = 0; i < 3; i++) fork(c, chest, chest.add(aim.scale(.4 + 1.8 * k * (.5 + hash(s, i)))).add((hash(s, i + 5) - .5) * .8 * k, (hash(s, i + 9) - .5) * .8 * k, (hash(s, i + 14) - .5) * .8 * k), .03F + .05F * k, .9F * k * out, s + i * 5, 1);
        if (c.glow()) { c.glow(chest, .3F + 1.1F * k, ION, .7F * k * out); c.glow(chest, .8F + 1.8F * k, BLUE, .4F * k * out); }
    }

    /** Somebody again: the last of the bolt runs in at the chest and out along every limb, and goes down into the ground. */
    private static void reform(Canvas c, LivingEntity p, Vec3 feet, Vec3 back, float t, int seed) {
        double low = floor(c, feet);
        boolean landed = feet.y - low < 1.2;
        Vec3 ground = new Vec3(feet.x, low, feet.z);
        if (landed && t < 9) {
            int arms = minimal() ? 4 : 8;
            for (int i = 0; i < arms; i++) {
                float turn = (i + .6F * hash(seed, i)) * TWO_PI / arms, out = 1.1F + 1.2F * hash(seed, i + 20);
                fork(c, ground.add(0, .05, 0), ground.add(cos(turn) * out * smooth(0, 3, t), .05, sin(turn) * out * smooth(0, 3, t)), .035F, 1 - t / 9, seed + i * 7 + (int) (c.tick() / 2), 2);
            }
        }
        if (landed) scorch(c, ground.add(0, .02, 0), 1.4F, .75F * fade(t, 20, 1, 12), seed);
        if (p != null && first(p)) return;
        Vec3[][] frame = p == null ? new Vec3[][]{{feet.add(0, 1.1, 0), feet.add(0, 1.4, 0), feet.add(0, 1.8, 0)}} : frame(c, p);
        Vec3 chest = frame[0][0];
        float gone = 1 - smooth(4, 13, t), run = smooth(0, 3.5F, t), tail = smooth(0, 5, t);
        if (tail < 1) {
            Vec3[] path = channel(chest, chest.add(back.scale(1 - tail)), seed, 1.4F);
            float[] wide = new float[path.length], lit = new float[path.length];
            for (int i = 0; i < path.length; i++) { float u = i / (path.length - 1F); wide[i] = THICK * (1 - .8F * u) * (1 - .5F * tail); lit[i] = 1 - .6F * u; }
            thick(c, path, wide, lit);
        }
        int s = seed + (int) c.tick() * 3;
        if (gone > .01F) for (int i = 0; i < frame.length; i++) {
            Vec3[] limb = frame[i];
            float reach = run * (limb.length - 1);
            for (int j = 1; j < limb.length; j++) {
                float k = clamp(reach - (j - 1), 0, 1);
                if (k > .02F) fork(c, limb[j - 1], limb[j - 1].lerp(limb[j], k), .02F + .13F * gone * gone, gone, s + i * 11 + j, 1);
            }
        }
        if (c.glow()) {
            if (t < 4) c.glow(chest, 1.5F + .5F * t, CORE, .85F * (1 - t / 4));
            c.glow(chest, 2.4F, BLUE, .5F * gone);
            if (landed) c.glow(ground.add(0, .06, 0), 2.2F, BLUE, .45F * gone, low);
        }
    }

    /** Lightning Rod: a real one, thrown end over end, that stands where it struck and gathers whatever is in the air. */
    private static void rod(Canvas c, Vec3 at, Vec3 from, float t, float life, int seed) {
        float fly = clamp(t / 8, 0, 1), sinks = smooth(life - 6, life, t);
        Vec3 foot = from.lerp(at, fly).add(0, sin(PI * fly) * 1.4, 0);
        if (c.solid()) {
            float tilt = fly < 1 ? (1 - fly) * -9 : .06F * sin(t * 2.4F) * (1 - smooth(8, 16, t));
            c.block(Blocks.LIGHTNING_ROD.defaultBlockState(), foot.add(0, fly < 1 ? .3 : .72 - 1.4 * sinks, 0), .5F, .75F, .5F, hash(seed, 1) * 3, tilt, 0);
            return;
        }
        if (fly < 1) { fork(c, from.lerp(at, Math.max(0, fly - .2F)).add(0, sin(PI * Math.max(0, fly - .2F)) * 1.4, 0), foot, .03F, .8F, seed + (int) t, 0); return; }
        float in = smooth(8, 10, t) * (1 - sinks);
        Vec3 tip = at.add(0, 1.45, 0);
        if (t < 16) { contact(c, at.add(0, .05, 0), UP, 1, t - 8, 1 - smooth(8, 16, t), seed); scorch(c, at, .8F, .7F * (1 - smooth(12, 20, t)), seed); }
        corona(c, tip, .13F, c.time() * .4F, in, seed);
        for (int i = 0; i < (minimal() ? 1 : 3); i++) {
            float clock = c.time() / 5 + i * .33F, k = frac(clock);
            int s = seed + (int) clock * 13 + i * 71;
            // Leaders come to it out of the air: it is what everything goes to.
            Vec3 out = tip.add((hash(s, 1) - .5) * 3.4, .4 + 1.6 * hash(s, 2), (hash(s, 3) - .5) * 3.4);
            leader(c, channel(out, tip, s, 1.2F), k, .03F, .75F * in * (1 - k * .4F), s, 1);
        }
        if (c.glow()) c.glow(at.add(0, .05, 0), 1.1F, BLUE, .28F * in, at.y);
    }

    /** A crooked length of the glass lightning makes of sand. */
    private static void glass(Canvas c, Vec3 from, Vec3 to, float alpha, int seed) {
        Vec3 axis = to.subtract(from), right = side(axis.normalize()), up = axis.normalize().cross(right);
        Vec3[] path = new Vec3[6];
        float[] wide = new float[path.length], thin = new float[path.length], full = new float[path.length], edge = new float[path.length];
        for (int i = 0; i < path.length; i++) {
            float u = i / (path.length - 1F);
            path[i] = from.add(axis.scale(u)).add(right.scale(i == 0 || i == path.length - 1 ? 0 : (hash(seed, i) - .5) * .16)).add(up.scale(i == 0 || i == path.length - 1 ? 0 : (hash(seed, i + 9) - .5) * .16));
            wide[i] = .17F * (1 - .85F * u) + .02F; thin[i] = wide[i] * .35F; full[i] = alpha; edge[i] = alpha * .9F;
        }
        if (c.soft()) { c.ribbon(path, wide, GLASS, full); c.ribbon(path, thin, GLASS_EDGE, edge); }
        if (c.glow()) c.ribbon(path, .02F, ION, alpha * .5F, alpha * .9F);
    }
}

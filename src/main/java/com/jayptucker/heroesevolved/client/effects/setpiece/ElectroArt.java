package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.combat.PowerCombos;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.electro.ElectroGeometry;
import com.jayptucker.heroesevolved.electro.ElectroMotion;
import com.jayptucker.heroesevolved.motion.BodyAnchors;
import com.jayptucker.heroesevolved.network.ClientArmPoseState;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static net.minecraft.util.Mth.*;

/**
 * Electrokinesis, drawn as lightning behaves (December 2026 rework). Every bolt is one sequence: a <b>stepped
 * leader</b>, dim and branching, feels its way from the hand to its mark a step at a time; the <b>return stroke</b>
 * lights the whole channel at once, white at the core; two or three <b>re-strikes</b> run the same channel, each dimmer
 * and never branched, and a chain's hops are the dart leaders that dance on to the next body; then an indigo
 * <b>afterglow</b> hangs on the path with the last sparks. The server lands every hit on the stroke's tick
 * ({@code ElectroGeometry.LEADER_TICKS}, {@code HOP_GAP}), so the plan is shown before the hit, as Matter Assembly shows
 * its blueprint before its build. Ball lightning is a knot of short channels, never a sphere; the ground answers a
 * strike with branching crawl and burnt paths, never a ring (Trello #218); every hit answers with a flash on the struck
 * face, a jagged star on its plane and chips thrown off it ({@code ELECTRO_CONTACT}). One palette: shadow, indigo, blue,
 * ion and core. Everything leaves the visible hand ({@link #hand}: camera space in first person).
 */
final class ElectroArt {
    private static final float[] SHADOW = rgb(0x10172D), INDIGO = rgb(0x3D52B8), BLUE = rgb(0x5588FF);
    private static final float[] ION = rgb(0x84D5FF), CORE = rgb(0xEAF5FF);
    private static final Vec3 UP = new Vec3(0, 1, 0);

    private ElectroArt() {}

    static void draw(Canvas c, Active a, float t) {
        if (c.solid()) return;
        Vec3 at = a.origin(), end = a.target();
        Player owner = a.bound(c) instanceof Player p ? p : null;
        Vec3 feet = owner == null ? at : owner.getPosition(c.partial);
        float clock = (c.tick() % 2400 + c.tickPartial()) * .44F;
        float alpha = fade(t, a.piece().ticks, .8F, Math.min(9, a.piece().ticks * .55F));
        float size = a.scale();
        int seed = a.seed();
        switch (a.piece()) {
            case ELECTRO_DRAW -> {
                // Static gathers into the loading hand: a knot grows in the palm and short leaders crawl into it out of
                // the air round the hand, a new one every tick or two. Ball Lightning's (scale 2 and up) forms in the hand
                // cocked behind the hip and rides the sidearm sling, gone from the hand the tick the orb leaves it.
                boolean sling = size >= 2;
                if (sling) size -= 2;
                Vec3 palm = owner == null ? at : sling ? slingHand(c, owner, t) : hand(c, owner, .56 - .15 * smooth(0, 5, t));
                float load = smooth(0, sling ? ElectroMotion.SLUNG : 6, t);
                if (sling) alpha *= 1 - smooth(ElectroMotion.SLUNG, ElectroMotion.SLUNG + 1, t);
                knot(c, palm, (.07F + .11F * load) * size, clock, alpha, seed);
                if (minimal()) break;
                for (int i = 0; i < 3; i++) {
                    int s = seed + i * 17 + (int) (t / 1.5F);
                    Vec3 from = palm.add((hash(s, 1) - .5) * .9, (hash(s, 2) - .5) * .9, (hash(s, 3) - .5) * .9);
                    leader(c, channel(from, palm, s, 1.5F), frac(t / 1.5F), .02F, alpha * .7F, s, 0);
                }
            }
            case ELECTRO_BOLT -> {
                // Chain Lightning's first bolt, from the hand the viewer sees: the leader, the stroke on LEADER_TICKS, the
                // re-strikes, the glow. The seed's lowest bit marks a miss (ElectroService.chainLightning): that leader finds
                // nothing and dies in the air. The rest of the seed shapes the channel.
                if (owner != null) at = nearHand(c, owner, .68, at);
                bolt(c, at, end, t, .085F * size, fade(t, a.piece().ticks, 0, 6), seed * 3 + 1,
                        ElectroGeometry.LEADER_TICKS, ElectroGeometry.RESTRIKES, size > 1.2F ? 5 : 3, (seed & 1) == 1);
            }
            case ELECTRO_HOP -> bolt(c, at, end, t, .07F * size, fade(t, a.piece().ticks, 0, 5), seed * 13 + 5,
                    ElectroGeometry.HOP_GAP, 1, 0, false);
            case ELECTRO_ARC -> {
                // The instant arc every other effect throws: the stroke flashes at once, then re-strikes and glows out.
                if (owner != null && t < 4) at = nearHand(c, owner, .68, at);
                bolt(c, at, end, t, .075F * size, fade(t, a.piece().ticks, 0, 6), seed, 0, 2, 2, false);
            }
            case ELECTRO_CONTACT -> {
                // Where current met a body: on the body's near face, so it rides with it.
                var body = a.bound(c);
                Vec3 toward = end.subtract(at);
                toward = toward.lengthSqr() < 1e-6 ? UP : toward.normalize();
                Vec3 point = body != null ? body.getPosition(c.partial).add(0, body.getBbHeight() * .5, 0).add(toward.scale(Math.max(.15, size * .45))) : at;
                contact(c, point, toward, size, t, fade(t, a.piece().ticks, 0, 3), seed);
            }
            case ELECTRO_CURRENT -> {
                // Live Current: a tether from the hand to the body it holds (the seed), re-struck every two ticks, pulses
                // running down it five a second as the server's shocks do, twigs crackling off where it bends.
                if (owner != null) {
                    Vec3 hand = hand(c, owner, .70);
                    if (hand.distanceToSqr(at) > STALE * STALE) break;
                    at = hand;
                }
                if (seed > 0 && c.level != null && c.level.getEntity(seed) instanceof net.minecraft.world.entity.Entity body)
                    end = body.getPosition(c.partial).add(0, body.getBbHeight() * .55, 0);
                int channelSeed = (owner == null ? seed : owner.getId() * 197) + (int) (c.tick() / 2);
                Vec3[] path = channel(at, end, channelSeed, .9F);
                stroke(c, path, .07F * size, alpha * .9F);
                if (c.glow()) {
                    Vec3 front = path[clamp((int) (frac(clock * .83F) * (path.length - 1)), 0, path.length - 1)];
                    c.glow(front, .3F * size, ION, .55F * alpha);
                    c.glow(end, .4F * size, BLUE, .4F * alpha);
                }
                braid(c, at, end, .19F * size, clock * 2, .6F * alpha, 1.85F);
                if (!minimal()) branches(c, path, path.length, .05F * size, alpha * .55F, channelSeed, 2);
            }
            case ELECTRO_ORB -> {
                // Ball lightning: a knot of channels riding its line, a tail of the channel dying behind it.
                Vec3 center = at.add(end.subtract(at).scale(Math.min(3.5F, t)));
                knot(c, center, size, clock, alpha * .85F, seed);
                if (!minimal()) fork(c, center, center.subtract(end.subtract(at).scale(2.2)), size * .1F, alpha * .4F, seed + (int) t, 0);
            }
            case ELECTRO_PRIME -> {
                // Primed by a bolt: the knot packs tighter while leaders feel out to where the bigger burst will reach.
                float pack = smooth(0, ElectroGeometry.ORB_PRIME, t);
                knot(c, at, size * (1.4F - pack * .5F), -clock * 2, alpha, seed);
                int count = minimal() ? 3 : 6;
                for (int i = 0; i < count; i++) {
                    int s = seed + i * 29;
                    leader(c, channel(at, at.add(onBall(Vec3.ZERO, 4.5F, s, 1)), s, 1.2F), pack, .035F, alpha * .7F, s, 1);
                }
            }
            case ELECTRO_RETURN -> {
                // An orb that found nothing flies home to the hand on an arc, shrinking, and flashes into the palm.
                float life = fade(t, a.piece().ticks, .8F, 2);
                Vec3 home = owner != null ? hand(c, owner, .5) : end;
                float k = smooth(0, ElectroGeometry.ORB_HOME, t), back = Math.max(0, k - .22F);
                Vec3 center = at.lerp(home, k).add(0, sin(PI * k) * .9, 0);
                knot(c, center, size * (1 - .5F * k), clock, life, seed);
                if (!minimal()) fork(c, at.lerp(home, back).add(0, sin(PI * back) * .9, 0), center, size * .1F, life * .5F, seed + (int) (t * 2), 0);
                if (k > .98F && c.glow()) c.glow(home, .35F, CORE, life);
            }
            case ELECTRO_WARN -> warning(c, at, size, t, seed);
            case ELECTRO_STRIKE -> strike(c, at, end, t, size, seed);
            case ELECTRO_PULSE -> pulse(c, at, size, t, alpha, seed, false);
            case ELECTRO_BLACKOUT -> pulse(c, at, size, t, alpha, seed, true);
            case ELECTRO_FIELD -> {
                // Storm Surge's gathering: the ground reaches up to her. Streamers rise from round her feet and climb
                // toward her hands as the charge builds, and the floor under her scorches.
                if (owner != null && ClientArmPoseState.get(owner.getId()) != ArmPose.ELECTRO_COIL) return;
                float build = smooth(0, ElectroGeometry.SURGE_TICKS, t);
                Vec3 floor = owner != null ? new Vec3(feet.x, Math.min(feet.y, at.y) + .035, feet.z) : at.add(0, .035, 0);
                Vec3 hands = owner != null ? ElectroGeometry.chest(feet).add(0, .25, 0) : at.add(0, 1.4, 0);
                int count = minimal() ? 3 : 8;
                for (int i = 0; i < count; i++) {
                    int s = seed + i * 23;
                    float angle = (i + hash(s, 1) * .6F) * TWO_PI / count, r = size * (.25F + .35F * hash(s, 2));
                    Vec3 root = floor.add(cos(angle) * r, 0, sin(angle) * r);
                    float grown = clamp(build * 1.25F - .25F * hash(s, 3), 0, 1);
                    leader(c, channel(root, hands, s + (int) (t / 3), 1.4F), grown, .04F, alpha * (.5F + .5F * build), s, 1);
                }
                scorch(c, floor, size * .3F * build, alpha * .5F * build, seed);
            }
            case ELECTRO_RIDE -> {
                // She is the bolt: the route lights as one return stroke, re-strikes behind her and glows out.
                Vec3 tail = at.add(0, .9, 0), head = end.add(0, .9, 0);
                bolt(c, tail, head, t, .14F * size, fade(t, a.piece().ticks, 0, 5), seed * 7 + 3, 0, 2, 3, false);
                braid(c, tail, head, .24F, -clock * 2, alpha * .6F * (1 - smooth(4, 10, t)), 2.5F);
                if (c.glow() && t < 2) c.glow(head, 1.1F * size, ION, alpha * .5F * (1 - t / 2));
            }
            case ELECTRO_SCAR -> {
                Vec3 ground = at.add(0, .055, 0), finish = end.add(0, .055, 0);
                if (c.soft()) c.line(ground, finish, size * .27F, SHADOW, alpha * .54F, alpha * .38F);
                fork(c, ground, finish, .034F * size, alpha * .64F, seed, 2);
                if (c.glow() && !minimal()) {
                    Vec3 spark = ground.lerp(finish, frac(clock * .29F + hash(seed, 3)));
                    c.glow(spark, .31F, BLUE, .56F * alpha);
                }
            }
            case ELECTRO_COIL, ELECTRO_AURA -> {
                // Charge gathering at the chest: a knot there, and arcs orbiting the body.
                boolean gathering = a.piece() == Piece.ELECTRO_COIL;
                Vec3 center = ElectroGeometry.chest(feet);
                if (gathering) knot(c, center.add(0, .02, 0), .14F + size * .16F, clock * 1.6F, alpha, 19);
                int count = minimal() ? 1 : gathering ? 3 : 2;
                for (int i = 0; i < count; i++) {
                    float spin = clock * 1.3F + i * TWO_PI / count;
                    float width = gathering ? .67F + .33F * size : .48F + .13F * size;
                    Vec3 anchor = center.add(cos(spin) * width, -.69 + i * .34, sin(spin) * width);
                    Vec3 tip = center.add(cos(spin + 1.8F) * width, .52 - i * .12, sin(spin + 1.8F) * width);
                    fork(c, anchor, tip, gathering ? .051F : .038F, alpha * .63F, seed + i * 31, 1);
                }
            }
            case ELECTRO_SIPHON -> {
                // Blackout's drink: a leader crawls out of a machine to her chest over six ticks and strikes once.
                if (owner != null) end = ElectroGeometry.chest(feet);
                bolt(c, at, end, t, .05F + size * .04F, fade(t, a.piece().ticks, 0, 3), seed, 6, 1, 1, false);
            }
            case ELECTRO_SCREEN -> {
                // Static Screen: a dome of struts, each a channel from the ground up to the crown, with crackling eaves.
                Vec3 floor = at.add(0, .045, 0);
                float open = smooth(0, 8, t);
                float radius = size * (.35F + .65F * open);
                int struts = minimal() ? 4 : 8;
                Vec3 crown = floor.add(0, size * .29 + .55, 0);
                for (int i = 0; i < struts; i++) {
                    float angle = i * TWO_PI / struts + clock * .24F;
                    Vec3 root = floor.add(cos(angle) * radius, 0, sin(angle) * radius);
                    Vec3 shoulder = floor.lerp(root, .80).add(0, size * .29 + .55, 0);
                    fork(c, root, shoulder, .063F, alpha * (.55F + .25F * sin(clock + i)), seed + i * 37, 1);
                    if (!minimal() && hash(seed + (int) (c.tick() / 3), i) > .6F) fork(c, shoulder, crown, .03F, alpha * .4F, seed + i * 41 + (int) c.tick(), 0);
                }
                ring(c, floor, UP, radius, .07F, 0, TWO_PI, alpha * .6F);
                ring(c, crown, UP, radius * .8F, .063F, clock * .19F, TWO_PI - .68F, alpha * .5F);
            }
            case ELECTRO_LANCE -> lance(c, owner, at, end, t, alpha, size, clock, seed);
            case ELECTRO_THREAD -> thread(c, at, end, t, alpha, seed);
            case ELECTRO_WATER -> waterRun(c, at, end, size, t, seed);
            case ELECTRO_OVERCHARGE -> overcharge(c, feet, t, alpha, clock, seed);
            case ELECTRO_SINK -> sink(c, at, size, clock, fade(t, a.piece().ticks, 2, 2), seed);
            case ELECTRO_SINK_BURST -> {
                // The rod blows: forks thrown up off its tip, then the stored charge runs out along the ground.
                Vec3 tip = at.add(0, SINK_ROD, 0);
                float flash = 1 - smooth(2, 10, t);
                int forks = minimal() ? 3 : 7;
                for (int i = 0; i < forks; i++) {
                    float angle = (i + hash(seed, i)) * TWO_PI / forks;
                    Vec3 out = tip.add(cos(angle) * 2.2 * size, 1.1 + 1.6 * hash(seed, i + 9), sin(angle) * 2.2 * size);
                    bolt(c, tip, out, t, .07F, alpha * flash, seed + i * 41, 0, 1, 1, false);
                }
                if (c.glow()) c.glow(tip, 1.3F * flash + .2F, CORE, alpha * flash);
                pulse(c, at, 7 * size, t - 2, alpha, seed, false);
            }
            case ELECTRO_ANCHOR -> anchor(c, at, clock, fade(t, a.piece().ticks, 2, 2), seed);
            case ELECTRO_WIRE -> wire(c, at, end, clock, fade(t, a.piece().ticks, 2, 2), seed);
            case ELECTRO_POLE -> pole(c, a, at, end, size, t, clock, seed);
            case ELECTRO_ATTRACT -> attract(c, a, at, end, t, clock, seed);
            case ELECTRO_BREAKER -> {
                // Circuit Breaker, closed: a cage of current round the body, its rails rising from the feet as it closes,
                // and the reach it covers traced on the floor. A blow that trips it (ELECTRO_TRIP) ends it at once.
                if (owner == null || SetPieceClient.superseded(a, Piece.ELECTRO_TRIP, c.tick())) break;
                breaker(c, owner, feet, size, t, fade(t, a.piece().ticks, 1.5F, 3), clock, seed);
            }
            case ELECTRO_TRIP -> {
                // The breaker trips: the blow flashes on the body it was aimed at, goes to ground through it, and (seed 1)
                // the current runs straight back into whoever dealt it.
                Vec3 back = end.subtract(at);
                Vec3 toward = back.lengthSqr() < .01 ? UP : back.normalize();
                int shape = (int) (at.x * 31 + at.y * 7 + at.z * 17);
                contact(c, at, toward, Math.max(.6F, size * 1.4F), t, fade(t, a.piece().ticks, 0, 4), shape);
                Vec3 ground = at.subtract(0, .9, 0);
                bolt(c, at, ground, t, .07F, fade(t, a.piece().ticks, 0, 5), shape * 11 + 5, 0, 1, 1, false);
                scorch(c, ground.add(0, .04, 0), .5F * smooth(0, 3, t), alpha * .7F, shape);
                if (seed == 1) bolt(c, at, end, t, .1F, fade(t, a.piece().ticks, 0, 6), shape * 3 + 1, 0, 2, 2, false);
            }
            case ELECTRO_JET -> jet(c, at, end, size, t, alpha, clock, seed);
            case ELECTRO_DIVE -> dive(c, at, end, size, t, seed);
            case ELECTRO_DEVICE -> device(c, at, t, a.piece().ticks, size >= 1.5F);
            case ELECTRO_JAM -> jam(c, a.bound(c), t, a.piece().ticks, clock, seed);
            case ELECTRO_HAUL -> {
                // Counterweight: the line runs from the reaching hand to the anchor, current flowing out along it.
                if (owner == null) break;
                taut(c, hand(c, owner, .74), at, fade(t, a.piece().ticks, 2, 2), clock, seed);
                knot(c, at, .11F, clock, fade(t, a.piece().ticks, 2, 2), seed);
            }
            case ELECTRO_REEL -> {
                // Winchline: from the lattice anchor to the body it caught, the current running back to the anchor.
                net.minecraft.world.entity.Entity body = a.bound(c);
                if (body == null) break;
                Vec3 chest = body.getPosition(c.partial).add(0, body.getBbHeight() * .55, 0);
                float f = fade(t, a.piece().ticks, 2, 2);
                taut(c, chest, at, f, clock, seed);
                ring(c, chest, UP, Math.max(.35F, body.getBbWidth() * .75F), .045F, clock * .8F, TWO_PI - .9F, f * .8F);
            }
            case ELECTRO_SPARK -> spark(c, owner, at, end, size, t, alpha, clock, seed);
            case ELECTRO_CLAP -> clap(c, owner, at, end, size, t, alpha, clock, seed);
            case ELECTRO_GROUND_ARC -> {
                // The palm goes into the floor: a bolt down through it, a scorch star, then the crawl runs out.
                Vec3 forward = flat(end.subtract(at)), palm = at.add(forward.scale(.62)).add(0, .06, 0);
                bolt(c, palm.add(0, 1.05, 0), palm, t, .085F, alpha * (1 - smooth(3, 7, t)), seed, 0, 1, 2, false);
                float flare = .6F * (1 - smooth(0, 6, t)) + .12F;
                if (c.glow()) c.glow(palm.add(0, flare, 0), flare, CORE, alpha * (1 - smooth(2, 6, t)));
                scorch(c, palm, .55F + .35F * smooth(0, 4, t), alpha * .8F, seed);
                pulse(c, at, size, t - 1, alpha, seed, false);
            }
            case ELECTRO_ARC_STEP -> arcStep(c, owner, at, end, size > 1.5F, t, alpha, clock, seed);
            case ELECTRO_DECOY -> decoy(c, at, end, size, t, alpha, clock, seed);
            case ELECTRO_GROUND_OUT -> {
                // A blow passes through a flash: the current snaps in round the body, runs up into the rear fist, and the
                // floor under her crawls.
                Vec3 body = owner == null ? at : feet;
                float snap = 1 - smooth(0, 5, t);
                knot(c, ElectroGeometry.chest(body), .2F + .4F * snap, -clock * 2.4F, alpha * (.55F + .45F * snap), seed);
                Vec3 fist = owner == null ? body.add(0, 1.375, 0) : fist(c, owner, true, .66);
                int legs = minimal() ? 2 : 4;
                for (int i = 0; i < legs; i++) {
                    float angle = i * TWO_PI / legs + hash(seed, i) * .8F;
                    Vec3 root = body.add(cos(angle) * .55, .05, sin(angle) * .55);
                    leader(c, channel(root, fist, seed + i * 23, 1.2F), smooth(0, 4, t), .045F, alpha * .85F, seed + i * 23, 1);
                }
                pulse(c, body, 2.1F, t, alpha * .7F, seed, false);
            }
            case ELECTRO_LOADED -> {
                if (owner == null) return;
                float live = fade(t, a.piece().ticks, 1.5F, 1.5F);
                Vec3 fist = fist(c, owner, true, .66);
                knot(c, fist, .13F + .03F * sin(clock * 3), clock * 2.2F, live * .9F, seed);
                if (!minimal()) braid(c, fist.add(0, -.25, 0), fist.add(0, .25, 0), .2F, clock * 3, live * .7F, 2.2F);
            }
            default -> { }
        }
    }

    // ------------------------------------------------------------------
    // The lightning language
    // ------------------------------------------------------------------

    /**
     * The channel between two points. The same seed is the same path, so a leader, its return stroke, its re-strikes and
     * its afterglow all run the one channel. A damped walk across the line (a real channel wanders and comes back) with
     * a sharper kink now and then; the ends are exact.
     */
    private static Vec3[] channel(Vec3 start, Vec3 end, int seed, float wander) {
        double distance = start.distanceTo(end);
        Vec3 axis = end.subtract(start).normalize(), right = side(axis), up = axis.cross(right);
        int n = clamp(4 + (int) (distance * 1.8), 5, 31);
        float jitter = (float) Math.min(.9, .06 + distance * .05) * wander;
        Vec3[] points = new Vec3[n];
        float dx = 0, dy = 0;
        for (int i = 0; i < n; i++) {
            float u = i / (n - 1F), edge = sin(PI * u);
            dx = dx * .55F + (hash(seed, i * 2) - .5F) * jitter;
            dy = dy * .55F + (hash(seed, i * 2 + 1) - .5F) * jitter;
            float kink = hash(seed, 400 + i) > .82F ? 1.8F : 1;
            points[i] = start.lerp(end, u).add(right.scale(dx * edge * kink)).add(up.scale(dy * edge * kink));
        }
        return points;
    }

    /** The first {@code k} (0 to 1) of a channel, its last point interpolated. */
    private static Vec3[] partial(Vec3[] path, float k) {
        int n = path.length;
        float along = clamp(k, 0, 1) * (n - 1);
        int whole = Math.min(n - 2, (int) along);
        Vec3[] out = new Vec3[whole + 2];
        System.arraycopy(path, 0, out, 0, whole + 1);
        out[whole + 1] = path[whole].lerp(path[whole + 1], along - whole);
        return out;
    }

    /**
     * A stepped leader feeling its way along a channel: dim and thin, advancing a node at a time (so it visibly steps)
     * behind a bright tip, with branches splitting off the nodes it has passed. {@code k} is how far it has got, 0 to 1.
     */
    private static void leader(Canvas c, Vec3[] path, float k, float width, float alpha, int seed, int branches) {
        if (alpha < .008F || k <= 0) return;
        int n = path.length, steps = Math.max(1, Math.min(n - 1, (int) (k * (n - 1) + 1e-4F)));
        Vec3[] done = java.util.Arrays.copyOf(path, steps + 1);
        stroke(c, done, width, alpha * .8F);
        Vec3 tip = done[steps];
        if (c.glow()) {
            c.glow(tip, Math.max(.12F, width * 5), ION, alpha * .85F);
            c.glow(tip, Math.max(.05F, width * 2), CORE, alpha);
        }
        branches(c, path, steps, width, alpha * .5F, seed, branches);
    }

    /**
     * Branches off a channel's nodes up to {@code reached}: each leaves its node forward and to one side at twenty to
     * forty degrees, grows over the two steps after the leader passed it, and is thinner and dimmer than the channel.
     */
    private static void branches(Canvas c, Vec3[] path, int reached, float width, float alpha, int seed, int count) {
        if (minimal() || count <= 0 || alpha < .008F) return;
        int n = path.length;
        for (int b = 0; b < count; b++) {
            int node = 1 + (int) (hash(seed, 201 + b) * Math.max(1, n - 3));
            if (node >= reached) continue;
            float grown = clamp((reached - node) / 2F, 0, 1);
            Vec3 joint = path[node];
            Vec3 axis = path[Math.min(n - 1, node + 1)].subtract(path[Math.max(0, node - 1)]);
            if (axis.lengthSqr() < 1e-6) continue;
            axis = axis.normalize();
            Vec3 right = side(axis), up = axis.cross(right);
            float angle = TWO_PI * hash(seed, 214 + b), spread = .35F + .4F * hash(seed, 234 + b);
            double length = .2 + joint.distanceTo(path[n - 1]) * (.16 + .2 * hash(seed, 259 + b));
            Vec3 dir = axis.scale(cos(spread)).add(right.scale(cos(angle) * sin(spread))).add(up.scale(sin(angle) * sin(spread)));
            Vec3 tip = joint.add(dir.scale(length * grown));
            Vec3 mid = joint.lerp(tip, .5).add(right.scale((hash(seed, 280 + b) - .5) * length * .3 * grown));
            stroke(c, new Vec3[]{joint, mid, tip}, width * .5F, alpha * grown);
        }
    }

    /** Three dying twigs where a leader found nothing to strike. */
    private static void twigs(Canvas c, Vec3 at, Vec3 aim, float width, float alpha, int seed) {
        if (alpha < .008F) return;
        Vec3 right = side(aim), up = aim.cross(right);
        for (int i = 0; i < 3; i++) {
            float angle = i * TWO_PI / 3 + hash(seed, i + 90);
            Vec3 out = aim.scale(.45).add(right.scale(cos(angle) * .4)).add(up.scale(sin(angle) * .4));
            stroke(c, new Vec3[]{at, at.add(out.scale(.5)).add(up.scale(.08)), at.add(out)}, width, alpha * .8F);
        }
    }

    /**
     * One bolt on the language's clock. The stepped leader reaches its mark over {@code leaderTicks} (0: the stroke
     * flashes at once); the return stroke lights the whole channel then, white at the core, its branches lit with it for
     * that one flash (a {@code miss} leader dies into twigs instead); {@code restrikes} re-strikes follow
     * {@code ElectroGeometry.RESTRIKE_GAP} apart, each dimmer, a little off the channel and never branched; and an
     * indigo afterglow hangs on the path with sparks dying along it.
     */
    private static void bolt(Canvas c, Vec3 start, Vec3 end, float t, float width, float alpha, int seed, float leaderTicks,
                             int restrikes, int branches, boolean miss) {
        if (start.distanceToSqr(end) < .0006 || alpha < .008F || t < 0) return;
        Vec3[] path = channel(start, end, seed, 1);
        int n = path.length;
        if (t < leaderTicks) {
            leader(c, path, t / leaderTicks, width * .85F, alpha, seed, branches);
            return;
        }
        float since = t - leaderTicks;
        if (miss) {
            float die = 1 - smooth(0, 4, since);
            if (die < .01F) return;
            stroke(c, path, width * .5F, alpha * .45F * die);
            twigs(c, path[n - 1], end.subtract(start).normalize(), width * .4F, alpha * die, seed);
            return;
        }
        float flash = since < 1.3F ? 1 - .35F * since / 1.3F : 0;
        if (flash > .01F) {
            stroke(c, path, width * 1.5F, alpha * flash);
            if (c.glow()) {
                c.ribbon(path, width * .6F, CORE, alpha * flash, alpha * flash * .7F);
                c.glow(path[n - 1], width * 5, ION, alpha * flash * .6F);
            }
            branches(c, path, n, width, alpha * flash * .8F, seed, branches);
        }
        for (int i = 1; i <= restrikes; i++) {
            float d = abs(since - i * ElectroGeometry.RESTRIKE_GAP);
            if (d > .9F) continue;
            float k = (1 - d / .9F) * (float) Math.pow(.78, i);
            Vec3[] alt = channel(start, end, seed + 7919 * i, .8F);
            Vec3[] dart = new Vec3[n];
            for (int j = 0; j < n; j++) dart[j] = path[j].lerp(alt[Math.min(j, alt.length - 1)], .3);
            stroke(c, dart, width * (1 - .15F * i), alpha * k);
            if (c.glow()) c.ribbon(dart, width * .4F, CORE, alpha * k, alpha * k * .6F);
        }
        float last = restrikes * ElectroGeometry.RESTRIKE_GAP;
        float glow = alpha * .5F * (1 - smooth(last + 1, last + 8, since));
        if (glow < .01F) return;
        if (c.soft()) c.ribbon(path, width * 3, INDIGO, glow, glow * .4F);
        if (c.glow()) c.ribbon(path, width * .9F, BLUE, glow * .7F, glow * .3F);
        if (c.glow() && !minimal()) for (int i = 0; i < 2; i++) {
            int s = seed + i * 7 + (int) (since * 1.5F);
            if (hash(s, 1) > .6F) continue;
            c.glow(path[1 + (int) (hash(s, 2) * (n - 2))], Math.max(.06F, width * 2), BLUE, glow * .9F);
        }
    }

    /**
     * Where current met a body or a face: a white flash just off the surface, a jagged star of short rays on its plane
     * (a crackling ring on that plane behind it), and chips thrown off it that fly out and die. {@code toward} is the
     * way back to where the current came from; {@code size} the body's width.
     */
    private static void contact(Canvas c, Vec3 at, Vec3 toward, float size, float t, float alpha, int seed) {
        if (alpha < .008F) return;
        Vec3 n = toward.normalize(), u = side(n), v = n.cross(u);
        float flash = 1 - smooth(0, 3, t), spread = smooth(0, 1.5F, t), live = 1 - smooth(2, 6, t);
        if (c.glow() && flash > .01F) {
            c.glow(at.add(n.scale(.12)), .5F * size * flash + .05F, BLUE, alpha * flash * .5F);
            c.glow(at.add(n.scale(.15)), .22F * size * flash + .03F, CORE, alpha * flash);
        }
        int rays = minimal() ? 3 : 6;
        for (int i = 0; i < rays; i++) {
            float angle = (i + hash(seed, i) * .7F) * TWO_PI / rays;
            Vec3 dir = u.scale(cos(angle)).add(v.scale(sin(angle)));
            float reach = size * (.3F + .35F * hash(seed, i + 20)) * spread;
            Vec3 kink = at.add(dir.scale(reach * .5)).add(u.scale((hash(seed, i + 40) - .5) * reach * .35)).add(n.scale(.03));
            Vec3 tip = at.add(dir.scale(reach)).add(v.scale((hash(seed, i + 60) - .5) * reach * .3)).add(n.scale(.05));
            stroke(c, new Vec3[]{at.add(n.scale(.02)), kink, tip}, .03F, alpha * live * (.6F + .4F * hash(seed, i + 80)));
        }
        ring(c, at.add(n.scale(.04)), n, size * (.2F + .45F * smooth(0, 4, t)), .03F, hash(seed, 7) * TWO_PI, TWO_PI, alpha * live * .7F);
        if (minimal()) return;
        int chips = 5;
        for (int i = 0; i < chips; i++) {
            float angle = TWO_PI * hash(seed, i + 100), speed = .18F + .2F * hash(seed, i + 120), life = 1 - smooth(1, 7, t);
            Vec3 dir = u.scale(cos(angle)).add(v.scale(sin(angle))).scale(.85).add(n.scale(.45 + .3 * hash(seed, i + 140))).normalize();
            Vec3 chip = at.add(dir.scale(.15 + speed * t)).subtract(0, .02 * t * t, 0);
            if (c.glow()) c.line(chip, chip.add(dir.scale(.11)), .022F, ION, alpha * life, alpha * life * .3F);
            if (c.soft()) c.line(chip, chip.add(dir.scale(.11)), .04F, SHADOW, alpha * life * .5F, 0);
        }
    }

    /**
     * Ball lightning: not a sphere but a knot of short channels, each from one point on an unseen ball to another and
     * bowed out to skin it, re-struck every tick, round a white heart. Also the static in a loading palm and a loaded fist.
     */
    private static void knot(Canvas c, Vec3 center, float r, float clock, float alpha, int seed) {
        if (alpha < .008F || r < .02F) return;
        if (c.glow()) {
            c.glow(center, r * 1.9F, BLUE, alpha * .45F);
            c.glow(center, r * .7F, CORE, alpha * .9F);
        }
        int tick = (int) c.tick(), count = minimal() ? 2 : 5;
        for (int i = 0; i < count; i++) {
            int s = seed * 31 + tick * 7 + i * 13;
            Vec3 p = onBall(center, r, s, 1), q = onBall(center, r, s, 3);
            if (p.distanceToSqr(q) < r * r * .4) q = center.subtract(q.subtract(center));
            Vec3[] path = channel(p, q, s, 1.2F);
            for (int j = 1; j < path.length - 1; j++) {
                Vec3 out = path[j].subtract(center);
                double l = out.length();
                if (l > 1e-4) path[j] = center.add(out.scale(r / l * (.85 + .3 * hash(s, 90 + j))));
            }
            stroke(c, path, Math.max(.012F, r * .09F), alpha * (.6F + .4F * hash(s, 50)));
        }
    }

    private static Vec3 onBall(Vec3 center, float r, int s, int k) {
        float yaw = TWO_PI * hash(s, k), pitch = (hash(s, k + 1) - .5F) * PI;
        return center.add(cos(yaw) * cos(pitch) * r, sin(pitch) * r, sin(yaw) * cos(pitch) * r);
    }

    /**
     * Upward streamers: the ground answering a charge overhead, as it does before a strike. {@code count} thin channels
     * rise from points within {@code radius} of {@code floor} to {@code height} times {@code build}, each with a bright
     * tip, re-struck every two ticks.
     */
    private static void streamers(Canvas c, Vec3 floor, float radius, int count, float height, float build, float alpha, int seed, float t) {
        if (alpha < .008F || build <= 0) return;
        for (int i = 0; i < count; i++) {
            int s = seed + i * 19;
            float angle = (i + hash(s, 1) * .7F) * TWO_PI / count, r = radius * (.35F + .65F * hash(s, 2));
            Vec3 root = floor.add(cos(angle) * r, 0, sin(angle) * r);
            float rise = height * (.55F + .45F * hash(s, 3)) * clamp(build * 1.3F - .3F * hash(s, 4), 0, 1);
            if (rise < .05F) continue;
            Vec3 tip = root.add((hash(s, 5) - .5) * .4 * rise, rise, (hash(s, 6) - .5) * .4 * rise);
            leader(c, channel(root, tip, s + (int) (t / 2), 1.6F), 1, .04F, alpha * (.7F + .3F * hash(s, 7)), s, 0);
        }
    }

    /**
     * Thunderstrike's warning: not a ring (Trello #218) but lightning doing what it does before it lands. A stepped
     * leader feels its way down out of the sky over the strike's delay, branching as it comes; streamers reach up from
     * the ground to meet it; the floor it will hit scorches darker as they near each other.
     */
    private static void warning(Canvas c, Vec3 at, float radius, float t, int seed) {
        float build = smooth(0, ElectroGeometry.STRIKE_DELAY - 1, t);
        float alpha = smooth(0, 1.5F, t) * (.75F + .25F * build);
        Vec3 floor = at.add(0, .045, 0);
        Vec3[] path = channel(at.add(0, 16, 0), at.add(0, .35, 0), seed, 1.3F);
        leader(c, path, build * .97F, .13F, alpha, seed, minimal() ? 2 : 5);
        streamers(c, floor, radius * .6F, minimal() ? 3 : 7, 2.3F, build, alpha, seed, t);
        scorch(c, floor, radius * (.3F + .7F * build), alpha * .85F * build, seed);
    }

    /**
     * Thunderstrike's bolt: the return stroke races up out of the ground into the sky (that is the bright part of real
     * lightning, and it goes upward), the whole channel lit in under a tick with its branches; three re-strikes run it
     * again, each dimmer; the ground answers with a crawl and the air with a column of light.
     */
    private static void strike(Canvas c, Vec3 floor, Vec3 sky, float t, float size, int seed) {
        Vec3[] path = channel(floor, sky, seed, 1.1F);
        int n = path.length;
        float width = .25F * size;
        if (t < .9F) {
            Vec3[] up = partial(path, smooth(0, .9F, t));
            stroke(c, up, width * 1.6F, 1);
            if (c.glow()) {
                c.ribbon(up, width * .7F, CORE, 1, .8F);
                c.glow(up[up.length - 1], width * 6, CORE, .9F);
            }
        } else {
            float flash = 1 - smooth(.9F, 3, t);
            if (flash > .01F) {
                stroke(c, path, width * 1.5F, flash);
                if (c.glow()) c.ribbon(path, width * .6F, CORE, flash, flash * .7F);
                branches(c, path, n, width, flash * .85F, seed, minimal() ? 2 : 5);
            }
            for (int i = 1; i <= 3; i++) {
                float at = .9F + i * ElectroGeometry.RESTRIKE_GAP * 1.5F, d = abs(t - at);
                if (d > 1) continue;
                float k = (1 - d) * (float) Math.pow(.75, i);
                Vec3[] alt = channel(floor, sky, seed + 7919 * i, .8F), dart = new Vec3[n];
                for (int j = 0; j < n; j++) dart[j] = path[j].lerp(alt[Math.min(j, alt.length - 1)], .3);
                stroke(c, dart, width * (1 - .12F * i), k);
                if (c.glow()) c.ribbon(dart, width * .4F, CORE, k, k * .6F);
            }
            float glow = .35F * (1 - smooth(11, 20, t));
            if (glow > .01F && c.soft()) c.ribbon(path, width * 2, INDIGO, glow, glow * .4F);
        }
        if (c.glow() && t < 6) c.glow(floor.add(0, 3.5, 0), 3.5F * (1 - smooth(0, 6, t)) + .3F, BLUE, .35F * (1 - smooth(0, 6, t)));
        pulse(c, floor, 2.8F * size, Math.max(0, t - .5F), 1, seed, false);
    }

    // ------------------------------------------------------------------
    // The lightning style
    // ------------------------------------------------------------------

    /**
     * A spark from the fist: a knot of static on the knuckles the moment it leaves, then the bolt: a two-tick leader
     * ({@code ElectroGeometry.SPARK_FLIGHT}), the stroke, one re-strike, and twigs dying in the air when it found nothing
     * (the body it hits answers through {@code ELECTRO_CONTACT}). A chained spark (Ground Out) is thicker, branches more
     * and has a braid of ions wound round it.
     */
    private static void spark(Canvas c, Player owner, Vec3 at, Vec3 end, float size, float t, float alpha, float clock, int seed) {
        boolean chained = size >= ElectroGeometry.CHAINED;
        if (chained) size -= ElectroGeometry.CHAINED;
        boolean hit = size > .85F;
        if (owner != null && t < 4) at = fist(c, owner, ClientArmPoseState.get(owner.getId()) != ArmPose.ELECTRO_JAB, .66);
        if (end.subtract(at).lengthSqr() < .01) return;
        float k = chained ? 1.6F : 1;
        knot(c, at, (.08F + .08F * (1 - smooth(0, 3, t))) * k, clock * 2, alpha * (1 - smooth(1, 4, t)), seed);
        bolt(c, at, end, t, .075F * k, alpha * (1 - smooth(5, 8.5F, t)), seed, ElectroGeometry.SPARK_FLIGHT, chained ? 2 : 1, chained ? 3 : 1, !hit);
        if (chained) braid(c, at, end, .17F, clock * 2.5F, alpha * .8F * (1 - smooth(4, 8, t)), 2.4F);
    }

    /**
     * Thunderclap: the palms swing in and meet (a knot of static on each), a white flash and a crackling ring blown off
     * the hands on the meet, then a fan of leaders steps out across the cone over {@code CLAP_OPEN} ticks and strikes as
     * one, a jagged leading edge at its reach. Static crawls along two of the fan's lines as it fades.
     */
    private static void clap(Canvas c, Player owner, Vec3 at, Vec3 end, float reach, float t, float alpha, float clock, int seed) {
        Vec3 forward = flat(end.subtract(at)), right = new Vec3(-forward.z, 0, forward.x);
        if (owner != null && t < 3) at = ElectroGeometry.clap(owner, c.partial, forward);
        float meet = smooth(0, 2, t);
        if (t < 2.5F) for (int s : new int[]{-1, 1})
            knot(c, at.add(right.scale(s * .38 * (1 - meet))), .09F + .05F * meet, clock * 2 * s, alpha, seed + s);
        float flash = 1 - smooth(2, 7, t);
        if (c.glow() && t >= 1.6F) {
            Minecraft mc = Minecraft.getInstance();
            float near = owner == mc.player && mc.options.getCameraType() == CameraType.FIRST_PERSON ? .3F : 1;
            c.glow(at, (.9F * flash + .12F) * near, CORE, alpha * flash * (near < 1 ? .55F : .9F));
            c.glow(at, 1.8F * flash * near, BLUE, alpha * flash * .4F);
        }
        if (t >= 2) {
            float blow = smooth(2, 6, t);
            ring(c, at.add(forward.scale(.2 * blow)), forward, .25F + 1.1F * blow, .06F, clock, TWO_PI, alpha * (1 - blow * .7F));
        }
        if (t < 2) return;
        float half = (float) Math.toRadians(ElectroGeometry.CLAP_HALF_ANGLE), fanAlpha = alpha * (1 - smooth(8, 14, t));
        int forks = minimal() ? 3 : 7;
        for (int i = 0; i < forks; i++) {
            float u = i / (forks - 1F), angle = -half + 2 * half * u + (hash(seed, i) - .5F) * .14F;
            Vec3 dir = forward.scale(cos(angle)).add(right.scale(sin(angle)));
            float length = reach * (.78F + .22F * hash(seed, i + 30));
            Vec3 tip = at.add(dir.scale(length)).add(0, (hash(seed, i + 50) - .55F) * .7F, 0);
            bolt(c, at, tip, t - 2, .055F, fanAlpha * (.65F + .35F * sin(PI * u)), seed + i * 29, ElectroGeometry.CLAP_OPEN, 1, 1, false);
        }
        float open = smooth(2, 2 + ElectroGeometry.CLAP_OPEN, t);
        if (open > .05F) {
            int n = minimal() ? 7 : 13;
            Vec3[] edge = new Vec3[n];
            float r = reach * (1 - (1 - open) * (1 - open));
            for (int i = 0; i < n; i++) {
                float angle = -half + 2 * half * i / (n - 1F);
                float jag = (hash(seed + (int) (t / 2), i + 110) - .5F) * .35F;
                edge[i] = at.add(forward.scale(cos(angle) * (r + jag))).add(right.scale(sin(angle) * (r + jag)))
                        .add(0, (hash(seed, i + 130) - .5F) * .25F, 0);
            }
            stroke(c, edge, .05F, fanAlpha * .85F * open);
        }
        if (t > 6 && !minimal()) for (int i = 0; i < 2; i++) {
            float angle = (hash(seed, i + 150) * 2 - 1) * half;
            Vec3 dir = forward.scale(cos(angle)).add(right.scale(sin(angle)));
            braid(c, at.add(dir.scale(.6)), at.add(dir.scale(reach * .85)), .14F, clock * 2 + i, fanAlpha * .6F, 3);
        }
    }

    /**
     * Arc Step: where the fighter stood, a full-sized charged electrical facade hangs for a moment
     * ({@code ElectricalAfterimages}); a bolt joins it to the body as it flashes away, re-striking, and the floor at
     * each end crawls. A Flashback leaves its facade to {@link #decoy} instead.
     */
    private static void arcStep(Canvas c, Player owner, Vec3 at, Vec3 end, boolean flashback, float t, float alpha,
                                float clock, int seed) {
        Vec3 path = end.subtract(at);
        if (path.lengthSqr() < .01) return;
        Vec3 body = owner != null ? owner.getPosition(c.partial) : at.lerp(end, smooth(0, 3, t));
        Vec3 tail = at.add(0, .9, 0), head = (t < 4 ? body : end).add(0, .9, 0);
        bolt(c, tail, head, t, .075F, alpha * (1 - smooth(6, 11, t)), seed, 0, 2, 3, false);
        braid(c, tail, head, .22F, -clock * 2, alpha * .5F * (1 - smooth(3, 8, t)), 2);
        if (t < 4 && owner != null) knot(c, ElectroGeometry.chest(body), .22F, clock * 2.5F, alpha * (1 - smooth(2, 4, t)), seed);
        pulse(c, at, 1.2F, t, alpha * .8F, seed, false);
        pulse(c, end, 1F, t - 3, alpha * .65F, seed + 5, false);
    }

    /**
     * A Flashback's static: the electrical facade stays where the fighter stood and crackles harder as its fuse burns,
     * streamers rise from the floor round it like the ground before a strike, the floor scorches, and at the end it
     * bursts: a bolt up out of it and a crawl across the ground.
     */
    private static void decoy(Canvas c, Vec3 at, Vec3 end, float radius, float t, float alpha, float clock, int seed) {
        float fuse = ElectroGeometry.FLASHBACK_FUSE, build = smooth(0, fuse, t);
        Vec3 floor = at.add(0, .05, 0);
        if (t < fuse) {
            float crackle = alpha * (.55F + .45F * build) * (.7F + .3F * abs(sin(t * 3.1F)));
            knot(c, ElectroGeometry.chest(at), .3F - .14F * build, -clock * (1.5F + 2 * build), crackle * .8F, seed);
            streamers(c, floor, radius * .8F, minimal() ? 2 : 5, 1.4F, build, alpha, seed, t);
            scorch(c, floor, radius * .6F * build, alpha * .5F * build, seed);
            return;
        }
        float after = t - fuse;
        bolt(c, at.add(0, .1, 0), at.add(0, 2.6, 0), after, .1F, alpha * (1 - smooth(2, 8, after)), seed, 0, 2, 3, false);
        float burst = 1.1F * (1 - smooth(0, 6, after));
        if (c.glow()) c.glow(at.add(0, Math.max(.9F, burst), 0), burst, CORE, alpha);
        pulse(c, at, radius, after, alpha, seed, false);
    }

    /**
     * A dark star burnt into the floor round a palm, drawn with normal blending: kinked, branching rays, densest at the
     * middle. No disc or ring at its heart (Trello #218).
     */
    private static void scorch(Canvas c, Vec3 at, float radius, float alpha, int seed) {
        if (!c.soft() || alpha < .01F) return;
        Vec3 floor = at.add(0, .02, 0);
        int rays = minimal() ? 5 : 11;
        for (int i = 0; i < rays; i++) {
            float angle = (i + hash(seed, i + 170) * .6F) * TWO_PI / rays;
            float reach = radius * (.45F + .55F * hash(seed, i + 190));
            Vec3 dir = new Vec3(cos(angle), 0, sin(angle)), across = new Vec3(-dir.z, 0, dir.x);
            Vec3 kink = floor.add(dir.scale(reach * .5)).add(across.scale((hash(seed, i + 210) - .5) * reach * .3));
            Vec3 end = floor.add(dir.scale(reach)).add(across.scale((hash(seed, i + 230) - .5) * reach * .25));
            c.line(floor, kink, .06F, SHADOW, alpha * .75F, alpha * .5F);
            c.line(kink, end, .04F, SHADOW, alpha * .5F, 0);
            if (!minimal() && hash(seed, i + 250) > .45F) {
                float turn = (hash(seed, i + 270) > .5F ? 1 : -1) * .7F;
                Vec3 twig = kink.add(dir.scale(cos(turn) * reach * .4)).add(across.scale(sin(turn) * reach * .4));
                c.line(kink, twig, .03F, SHADOW, alpha * .4F, 0);
            }
        }
    }

    private static Vec3 flat(Vec3 v) {
        Vec3 level = new Vec3(v.x, 0, v.z);
        return level.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : level.normalize();
    }

    /**
     * Where the slinging hand is through Ball Lightning's sidearm throw: cocked low behind the hip until
     * {@code ElectroMotion.COCKED}, swept out round the side and through along the aim by {@code ElectroMotion.SLUNG}
     * (the arms in {@code PowerArmPoses} and {@code FirstPersonArmGeometry} make the same sweep).
     */
    private static Vec3 slingHand(Canvas c, Player owner, float t) {
        float k = clamp((t - ElectroMotion.COCKED) / (ElectroMotion.SLUNG - ElectroMotion.COCKED), 0, 1);
        k *= k;
        float arc = sin(PI * k);
        Minecraft mc = Minecraft.getInstance();
        Vec3 look = owner.getViewVector(c.partial);
        Vec3 right = Vec3.directionFromRotation(0, owner.getViewYRot(c.partial) + 90);
        Vec3 out = owner.getMainArm() == HumanoidArm.RIGHT ? right : right.scale(-1);
        if (owner == mc.player && mc.options.getCameraType() == CameraType.FIRST_PERSON) {
            Vec3 cameraUp = right.cross(look).normalize();
            return c.camera().add(look.scale(.3 + .35 * k)).add(out.scale(.62 - .32 * k + .1 * arc)).subtract(cameraUp.scale(.62 - .2 * k));
        }
        Vec3 shoulder = BodyAnchors.mainShoulder(owner, c.partial, true);
        return shoulder.add(flat(look).scale(-.25 + .85 * k)).add(out.scale(.1 + .3 * arc)).add(0, -.45 + .35 * k, 0);
    }

    /**
     * A fist as the viewer sees it: {@code main} for the main (rear) arm. In the fighter's own first-person view it is
     * the camera-space hand, on its own side of the crosshair.
     */
    private static Vec3 fist(Canvas c, Player owner, boolean main, double reach) {
        Minecraft mc = Minecraft.getInstance();
        if (owner != mc.player || mc.options.getCameraType() != CameraType.FIRST_PERSON)
            return ElectroGeometry.fist(owner, c.partial, main).add(owner.getViewVector(c.partial).scale(reach - .66));
        Vec3 look = owner.getViewVector(c.partial);
        Vec3 right = Vec3.directionFromRotation(0, owner.getViewYRot(c.partial) + 90);
        Vec3 cameraUp = right.cross(look).normalize();
        boolean rightSide = (owner.getMainArm() == HumanoidArm.RIGHT) == main;
        return c.camera().add(look.scale(reach + .13)).add(right.scale(rightSide ? .39 : -.39)).subtract(cameraUp.scale(.43));
    }

    /** How tall Ground Sink's rod stands, in blocks. */
    private static final float SINK_ROD = 1.35F;

    /**
     * Arc Lance: not a fork but one dead-straight shot, white at the core, gone the moment it lands. Rings blow off
     * the braced palm, a coil of ions spins down the beam, and as it fades the straight line breaks back into
     * ordinary lightning.
     */
    private static void lance(Canvas c, Player owner, Vec3 at, Vec3 end, float t, float alpha, float size, float clock, int seed) {
        if (owner != null && t < 3) at = hand(c, owner, .72);
        Vec3 axis = end.subtract(at);
        if (axis.lengthSqr() < .01) return;
        Vec3 dir = axis.normalize();
        // A shot passing right by the camera (the front view) would fill the screen: thin it out there.
        Minecraft mc = Minecraft.getInstance();
        if (owner != mc.player || mc.options.getCameraType() != CameraType.FIRST_PERSON) {
            Vec3 eye = c.camera();
            double along = Math.clamp(eye.subtract(at).dot(dir), 0, axis.length());
            alpha *= (float) Math.clamp((eye.distanceTo(at.add(dir.scale(along))) - .6) / 1.6, .12, 1);
        }
        float reach = smooth(0, 1.2F, t), straight = 1 - smooth(3, 9, t);
        Vec3 front = at.lerp(end, reach);
        if (straight > .01F) {
            if (c.soft()) c.line(at, front, .19F * size, INDIGO, .5F * alpha * straight, .3F * alpha * straight);
            if (c.glow()) {
                c.line(at, front, .1F * size, BLUE, .7F * alpha * straight, .55F * alpha * straight);
                c.line(at, front, .035F * size, CORE, alpha * straight, alpha * straight);
            }
            if (!minimal() && c.glow()) {
                Vec3 right = side(dir), up = dir.cross(right);
                int turns = (int) Math.max(4, at.distanceTo(front) * 1.2);
                Vec3[] coil = new Vec3[turns * 6 + 1];
                for (int i = 0; i < coil.length; i++) {
                    float u = i / (float) (coil.length - 1), angle = u * turns * TWO_PI - clock * 3;
                    coil[i] = at.lerp(front, u).add(right.scale(cos(angle) * .16F * size)).add(up.scale(sin(angle) * .16F * size));
                }
                c.ribbon(coil, .022F, ION, .7F * alpha * straight, .3F * alpha * straight);
            }
        }
        // Breaking back into lightning as the shot fades.
        if (t > 2.5F) fork(c, at, end, .06F * size, alpha * smooth(2.5F, 5, t) * (1 - smooth(9, 15, t)), seed, 2);
        // Muzzle rings blown off the palm, out along the beam.
        for (int i = 0; i < 2; i++) {
            float age = t - i * 1.5F;
            if (age < 0) continue;
            float out = smooth(0, 6, age);
            ring(c, at.add(dir.scale(.25 + out * .9)), dir, .14F + .42F * out, .05F, 0, TWO_PI, alpha * (1 - out));
        }
        if (reach > .98F) corona(c, end, .32F * size * (1 - smooth(4, 14, t)) + .05F, clock, alpha, seed);
    }

    /** Circuit Thread: current crawling from one conductor to the next, lighting each block's edges as it arrives. */
    private static void thread(Canvas c, Vec3 from, Vec3 to, float t, float alpha, int seed) {
        float crawl = smooth(0, 3, t);
        Vec3 front = from.lerp(to, crawl);
        fork(c, from, front, .045F, alpha * .85F, seed, 1);
        if (c.glow()) c.glow(front, .22F, ION, alpha * .7F);
        if (crawl < .99F) return;
        // The block it reached hums: its edges glow, brightest the moment the current lands.
        float lit = alpha * (.45F + .55F * (1 - smooth(3, 9, t)));
        Vec3 o = to.subtract(.5, 1.03, .5);
        double[][] corners = new double[8][];
        for (int i = 0; i < 8; i++) corners[i] = new double[]{o.x + (i & 1), o.y + (i >> 1 & 1), o.z + (i >> 2 & 1)};
        int[][] edges = {{0, 1}, {2, 3}, {4, 5}, {6, 7}, {0, 2}, {1, 3}, {4, 6}, {5, 7}, {0, 4}, {1, 5}, {2, 6}, {3, 7}};
        for (int[] e : edges) {
            Vec3 p = new Vec3(corners[e[0]][0], corners[e[0]][1], corners[e[0]][2]);
            Vec3 q = new Vec3(corners[e[1]][0], corners[e[1]][1], corners[e[1]][2]);
            if (c.soft()) c.line(p, q, .07F, INDIGO, lit * .45F, lit * .45F);
            if (c.glow()) {
                c.line(p, q, .03F, BLUE, lit * .8F, lit * .8F);
                c.line(p, q, .011F, CORE, lit, lit);
            }
        }
    }

    /**
     * Current racing through water to a body in it (Trello #272): a channel skims the surface from where the current went
     * in, its bright front reaching the body on the tick the server shocks it ({@code travel} ticks after it starts), with
     * a few branches splitting off; then it flickers out. Water takes no burn, so nothing is left behind.
     */
    private static void waterRun(Canvas c, Vec3 from, Vec3 to, float travel, float t, int seed) {
        if (t < 0) return;
        float front = clamp(t / Math.max(1, travel), 0, 1);
        float live = 1 - smooth(travel + 1, travel + 9, t);
        if (live < .01F) return;
        float flicker = .6F + .4F * abs(sin(t * 2.1F + seed * .01F));
        Vec3 tip = from.lerp(to, front);
        crawl(c, from, tip, .05F, live * flicker, 0, seed, minimal() ? 1 : 3);
        if (c.glow()) {
            c.glow(tip.add(0, .14, 0), .16F, ION, live * .8F);
            if (front >= 1) c.glow(to.add(0, .3, 0), .45F * (1 - smooth(travel, travel + 6, t)) + .05F, BLUE, live * .5F);
        }
    }

    /** Overcharge: a band of current climbs the body from the feet to the crown, then flares off the chest. */
    private static void overcharge(Canvas c, Vec3 feet, float t, float alpha, float clock, int seed) {
        float climb = smooth(0, 9, t);
        float height = .05F + 1.85F * climb;
        Vec3 band = feet.add(0, height, 0);
        ring(c, band, UP, .42F + .1F * sin(clock * 3), .06F, clock, TWO_PI, alpha * (1 - smooth(9, 12, t)));
        int crawlers = minimal() ? 2 : 5;
        for (int i = 0; i < crawlers; i++) {
            float angle = i * TWO_PI / crawlers + clock * 1.7F;
            Vec3 low = feet.add(cos(angle) * .36, Math.max(.05, height - .9), sin(angle) * .36);
            Vec3 high = feet.add(cos(angle + .6F) * .4, height, sin(angle + .6F) * .4);
            fork(c, low, high, .035F, alpha * .8F, seed + i * 23 + (int) (t * .5F), 1);
        }
        if (t > 9) {
            float burst = smooth(9, 17, t);
            Vec3 chest = ElectroGeometry.chest(feet);
            ring(c, chest, UP, .4F + 2.1F * burst, .07F, 0, TWO_PI, alpha * (1 - burst));
            if (c.glow()) c.glow(chest, .9F * (1 - burst) + .1F, CORE, alpha * (1 - burst));
        }
    }

    // ------------------------------------------------------------------
    // The tree actives of December 2026: Opposites Attract, Circuit Breaker, Blue Jet
    // ------------------------------------------------------------------

    /**
     * Opposites Attract's charge on a body (scale 1 positive, 2 negative; 3 and 4 the sending that puts it there) or on a
     * block (scale 5): a sign drawn in current floating over the head and facing the viewer, a broken ring turning round
     * the chest (the two charges turn opposite ways), and, as it lands, a flash on the body. Re-sent while it waits, so it
     * rides the body; a newer copy takes over from an older one.
     */
    private static void pole(Canvas c, Active a, Vec3 at, Vec3 end, float size, float t, float clock, int seed) {
        if (SetPieceClient.superseded(a, Piece.ELECTRO_POLE, c.tick())) return;
        float alpha = fade(t, a.piece().ticks, 1, 2);
        if (size > 4.5F) {
            // On a block: the sign on the face it was put on, a ring round it on that plane, and the flash.
            Vec3 n = end.subtract(at);
            n = n.lengthSqr() < 1e-4 ? UP : n.normalize();
            Vec3 face = at.add(n.scale(.06));
            sign(c, face, n, .32F, false, alpha, seed);
            ring(c, face, n, .55F, .045F, -clock, TWO_PI, alpha * .8F);
            contact(c, at, n, .8F, t, alpha * (1 - smooth(0, 6, t)), seed);
            return;
        }
        boolean first = size > 2.5F, positive = (first ? size - 2 : size) < 1.5F;
        Entity body = a.bound(c);
        if (body == null) return;
        Vec3 feet = body.getPosition(c.partial);
        float w = body.getBbWidth();
        Vec3 chest = feet.add(0, body.getBbHeight() * .6, 0), crown = feet.add(0, body.getBbHeight() + .45, 0);
        Vec3 view = c.camera().subtract(crown).multiply(1, 0, 1);
        view = view.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : view.normalize();
        sign(c, crown, view, .24F, positive, alpha, seed);
        ring(c, chest, UP, w * .8F + .25F, .045F, positive ? clock : -clock, TWO_PI, alpha * .7F);
        if (first) contact(c, chest, view, Math.max(.6F, w), t, alpha * (1 - smooth(0, 6, t)), seed);
    }

    /** A plus or a minus drawn in current on the plane facing {@code normal}, re-struck every two ticks. */
    private static void sign(Canvas c, Vec3 center, Vec3 normal, float r, boolean plus, float alpha, int seed) {
        if (alpha < .01F) return;
        Vec3 u = side(normal), v = normal.cross(u);
        int s = seed + (int) (c.tick() / 2) * 13;
        fork(c, center.subtract(u.scale(r)), center.add(u.scale(r)), .05F, alpha, s, 0);
        if (plus) fork(c, center.subtract(v.scale(r)), center.add(v.scale(r)), .05F, alpha, s + 7, 0);
        if (c.glow()) c.glow(center, r * 1.4F, plus ? ION : BLUE, alpha * .4F);
    }

    /**
     * Opposites Attract's pull: from each charged body a line of current pulled taut to where the two will meet, beads
     * running in along both, over {@code ElectroGeometry.POLE_PULL} ticks; on that tick they meet (the server shocks
     * both then) and a white flash bursts where they touch, forks thrown off it and a broken ring opening round it. The
     * seed is the second body (0: the charge went on a block, at {@code struck}).
     */
    private static void attract(Canvas c, Active a, Vec3 meet, Vec3 struck, float t, float clock, int seed) {
        Entity first = a.bound(c);
        Entity second = seed > 0 && c.level != null ? c.level.getEntity(seed) : null;
        float pull = ElectroGeometry.POLE_PULL;
        if (t < pull && first != null) {
            Vec3 from = first.getPosition(c.partial).add(0, first.getBbHeight() * .55, 0);
            Vec3 to = second != null ? second.getPosition(c.partial).add(0, second.getBbHeight() * .55, 0) : struck;
            float f = smooth(0, 1, t);
            taut(c, from, meet, f, clock * 1.6F, seed + 3);
            taut(c, to, meet, f, clock * 1.6F, seed + 7);
            fork(c, from, to, .035F, f * .45F, seed + (int) c.tick() * 5, 1);
        }
        float since = t - pull;
        if (since < -.5F) return;
        float flash = 1 - smooth(0, 6, Math.max(0, since));
        if (flash < .01F) return;
        if (c.glow()) {
            c.glow(meet, 1.6F * flash + .1F, ION, flash * .45F);
            c.glow(meet, .7F * flash + .05F, CORE, flash);
        }
        int forks = minimal() ? 3 : 7;
        for (int i = 0; i < forks; i++) {
            int s = seed * 31 + i * 41;
            float angle = (i + hash(s, 1) * .6F) * TWO_PI / forks;
            Vec3 out = meet.add(cos(angle) * (1 + .6 * hash(s, 2)), (hash(s, 3) - .35) * 1.2, sin(angle) * (1 + .6 * hash(s, 2)));
            bolt(c, meet, out, Math.max(0, since), .055F, flash, s, 0, 1, 0, false);
        }
        ring(c, meet, UP, .4F + 1.6F * smooth(0, 4, Math.max(0, since)), .06F, hash(seed, 5) * TWO_PI, TWO_PI, flash * .8F);
    }

    /**
     * Circuit Breaker, closed: rails of current standing round the body from the feet to the shoulders (below the eyes,
     * so a first-person view sees them when it looks down), rising as it closes and re-struck every two ticks, a broken
     * band at the waist and one at the top, and the reach it covers (friends inside it are covered too) traced on the floor.
     */
    private static void breaker(Canvas c, Player owner, Vec3 feet, float reach, float t, float alpha, float clock, int seed) {
        float close = smooth(0, 4, t), height = .2F + 1.15F * close;
        float r = Math.max(.55F, owner.getBbWidth() * .95F);
        int rails = minimal() ? 3 : 6, beat = (int) (c.tick() / 2);
        for (int i = 0; i < rails; i++) {
            float angle = i * TWO_PI / rails + clock * .35F;
            Vec3 low = feet.add(cos(angle) * r, .05, sin(angle) * r);
            Vec3 high = feet.add(cos(angle + .25F) * r, height, sin(angle + .25F) * r);
            fork(c, low, high, .04F, alpha * (.65F + .35F * hash(seed + beat, i)), seed + i * 29 + beat, 1);
        }
        ring(c, feet.add(0, height * .55, 0), UP, r, .05F, clock, TWO_PI, alpha * .7F);
        ring(c, feet.add(0, height, 0), UP, r * .9F, .045F, -clock, TWO_PI, alpha * .6F * close);
        ring(c, feet.add(0, .06, 0), UP, reach * (.3F + .7F * close), .04F, clock * .2F, TWO_PI, alpha * .35F);
    }

    /**
     * Blue Jet's climb: you go up as upward lightning, the bright part of a real bolt, which races up out of the ground.
     * The return stroke runs from where you stood to where you arrive in under a tick and re-strikes, the floor you left
     * answers with a crawl, and a cone of thin blue leaders fans up off the top (a blue jet is a cone, not a bolt).
     */
    private static void jet(Canvas c, Vec3 from, Vec3 to, float height, float t, float alpha, float clock, int seed) {
        strike(c, from.add(0, .05, 0), to.add(0, 1, 0), t, .5F, seed);
        float spread = smooth(0, 3, t), live = alpha * (1 - smooth(6, 12, t));
        if (live < .01F) return;
        Vec3 crown = to.add(0, 2, 0);
        int fans = minimal() ? 3 : 7;
        for (int i = 0; i < fans; i++) {
            int s = seed + i * 31;
            float angle = (i + hash(s, 1) * .6F) * TWO_PI / fans, lean = .25F + .3F * hash(s, 2), rise = 1.4F + 1.4F * hash(s, 3);
            Vec3 tip = crown.add(cos(angle) * lean * rise, rise, sin(angle) * lean * rise);
            leader(c, channel(crown, tip, s, 1.3F), spread, .035F, live * (.6F + .4F * hash(s, 4)), s, 1);
        }
        if (c.glow()) c.glow(crown.add(0, .9, 0), 1.2F * spread + .1F, BLUE, live * .35F);
    }

    /**
     * Blue Jet's dive: the plan, then the strike. A stepped leader feels its way down from you to the spot over
     * {@code ElectroGeometry.DIVE_TICKS} while streamers rise to meet it from the ground it will hit, the strike's reach
     * scorching darker and traced in broken arcs; on that tick you arrive as the return stroke, which races up out of
     * the ground, and the current crawls out over the whole reach.
     */
    private static void dive(Canvas c, Vec3 sky, Vec3 floor, float radius, float t, int seed) {
        float lead = ElectroGeometry.DIVE_TICKS;
        Vec3 ground = floor.add(0, .045, 0);
        if (t < lead) {
            float build = smooth(0, lead - .5F, t), alpha = smooth(0, 1, t);
            leader(c, channel(sky, floor.add(0, .35, 0), seed, 1.2F), build * .97F, .1F, alpha, seed, minimal() ? 2 : 4);
            streamers(c, ground, radius * .7F, minimal() ? 3 : 6, 1.6F, build, alpha, seed, t);
            scorch(c, ground, radius * (.3F + .7F * build), alpha * .8F * build, seed);
            ring(c, ground.add(0, .02, 0), UP, radius, .045F, 0, TWO_PI, alpha * .55F * build);
            return;
        }
        float since = t - lead;
        // The strike's own crawl runs out to 2.8 times its size: the dive's reach exactly.
        strike(c, floor, sky, since, radius / 2.8F, seed);
        scorch(c, ground, radius, .8F * (1 - smooth(6, 12, since)), seed);
    }

    /** Ground Sink: a rod of current stood in the ground with grounding rings round its foot. Its charge glows at the tip. */
    private static void sink(Canvas c, Vec3 at, float size, float clock, float alpha, int seed) {
        Vec3 foot = at.add(0, .04, 0), tip = at.add(0, SINK_ROD, 0);
        if (c.soft()) c.line(foot, tip, .13F, SHADOW, alpha * .7F, alpha * .5F);
        if (c.glow()) {
            c.line(foot, tip, .06F, BLUE, alpha * .6F, alpha * .8F);
            c.line(foot, tip, .02F, CORE, alpha * .8F, alpha);
        }
        for (int i = 0; i < 3; i++)
            ring(c, foot, UP, .55F + i * .75F, .05F, clock * (i % 2 == 0 ? .5F : -.4F) + i, TWO_PI - .9F - i * .3F,
                    alpha * (.75F - i * .18F));
        float stored = Math.clamp(size - 1, 0, 1);
        corona(c, tip, .12F + .22F * stored, clock, alpha, seed);
        if (!minimal() && stored > .05F) fork(c, tip, foot.add(cos(clock) * 1.2, 0, sin(clock) * 1.2), .03F, alpha * stored, seed + (int) clock, 1);
    }

    /** Arc Lattice's anchor: a three-pronged pylon planted on the surface, a spark caught at its tip. */
    private static void anchor(Canvas c, Vec3 at, float clock, float alpha, int seed) {
        Vec3 base = at.subtract(0, .45, 0), tip = base.add(0, .78, 0);
        for (int i = 0; i < 3; i++) {
            float angle = i * TWO_PI / 3 + hash(seed, i) * .3F;
            Vec3 foot = base.add(cos(angle) * .32, 0, sin(angle) * .32);
            if (c.soft()) c.line(foot, tip, .06F, SHADOW, alpha * .8F, alpha * .6F);
            if (c.glow()) c.line(foot, tip, .018F, ION, alpha * .7F, alpha);
        }
        ring(c, base.add(0, .03, 0), UP, .45F, .04F, clock * .6F, TWO_PI - 1.1F, alpha * .7F);
        corona(c, tip, .1F, clock, alpha, seed);
    }

    /** Arc Lattice's wire: a taut, slightly sagging line of current with a bead of light running along it. */
    private static void wire(Canvas c, Vec3 a, Vec3 b, float clock, float alpha, int seed) {
        Vec3 from = a.add(0, .33, 0), to = b.add(0, .33, 0);
        double length = from.distanceTo(to);
        if (length < .1) return;
        int n = clamp((int) (length * 2), 6, 40);
        Vec3[] points = new Vec3[n + 1];
        for (int i = 0; i <= n; i++) {
            float u = i / (float) n;
            points[i] = from.lerp(to, u).subtract(0, .05 * length * sin(PI * u), 0);
        }
        stroke(c, points, .03F, alpha);
        if (c.glow()) {
            float bead = frac(clock * .45F + hash(seed, 1));
            Vec3 at = points[Math.min(n, (int) (bead * n))];
            c.glow(at, .3F, ION, alpha * .8F);
            c.glow(at, .1F, CORE, alpha);
        }
    }

    /**
     * The device a Remote Hand or Kill Switch bolt reached (machine nodes, {@code electro/ElectroMachines}). Worked: the
     * block's edges flare and settle, as Circuit Thread lights a conductor. Killed: the same edges lit, then a dark line
     * runs down the block from the top and every edge above it goes out, until the whole machine is dead.
     */
    private static void device(Canvas c, Vec3 center, float t, float life, boolean killed) {
        float alpha = fade(t, life, 1, 5);
        float lit = alpha * (.45F + .55F * (1 - smooth(2, 8, t)));
        double top = center.y + .52, bottom = center.y - .52;
        double line = killed ? top - (top - bottom) * smooth(2, 12, t) : bottom - 1;
        Vec3 o = center.subtract(.52, .52, .52);
        int[][] edges = {{0, 1}, {2, 3}, {4, 5}, {6, 7}, {0, 2}, {1, 3}, {4, 6}, {5, 7}, {0, 4}, {1, 5}, {2, 6}, {3, 7}};
        for (int[] e : edges) {
            Vec3 p = o.add((e[0] & 1) * 1.04, (e[0] >> 1 & 1) * 1.04, (e[0] >> 2 & 1) * 1.04);
            Vec3 q = o.add((e[1] & 1) * 1.04, (e[1] >> 1 & 1) * 1.04, (e[1] >> 2 & 1) * 1.04);
            boolean dead = Math.min(p.y, q.y) >= line - .01;
            if (dead) {
                // Dark is matter, not light: drawn in the soft pass so it shows over a bright sky.
                if (c.soft()) c.line(p, q, .05F, SHADOW, alpha * .75F, alpha * .75F);
                continue;
            }
            if (c.soft()) c.line(p, q, .07F, INDIGO, lit * .45F, lit * .45F);
            if (c.glow()) {
                c.line(p, q, .03F, BLUE, lit * .8F, lit * .8F);
                c.line(p, q, .011F, CORE, lit, lit);
            }
        }
        if (killed && t < 13) {
            // The edge of the dark: a thin bright ring sweeping down the block.
            float sweep = alpha * (1 - smooth(10, 13, t));
            Vec3 a = new Vec3(o.x, line, o.z), b = a.add(1.04, 0, 0), d = a.add(1.04, 0, 1.04), e = a.add(0, 0, 1.04);
            stroke(c, new Vec3[]{a, b, d, e, a}, .022F, sweep);
        }
    }

    /**
     * Dead Trigger: the gun in a body's hand spitting sparks. Short forks snap out of the hand in every direction and
     * die, round a small knot of current, while the jam lasts (re-sent, two-tick fades).
     */
    private static void jam(Canvas c, net.minecraft.world.entity.Entity body, float t, float life, float clock, int seed) {
        if (body == null) return;
        Vec3 hand;
        if (body instanceof Player p) hand = hand(c, p, .55);
        else {
            float yaw = net.minecraft.util.Mth.rotLerp(c.partial, body instanceof net.minecraft.world.entity.LivingEntity l ? l.yBodyRotO : body.yRotO,
                    body instanceof net.minecraft.world.entity.LivingEntity l2 ? l2.yBodyRot : body.getYRot()) * net.minecraft.util.Mth.DEG_TO_RAD;
            Vec3 forward = new Vec3(-sin(yaw), 0, cos(yaw)), right = new Vec3(-cos(yaw), 0, -sin(yaw));
            hand = body.getPosition(c.partial).add(0, body.getBbHeight() * .55, 0).add(forward.scale(.42)).add(right.scale(.34));
        }
        float alpha = fade(t, life, 2, 2);
        corona(c, hand, .09F, clock * 1.6F, alpha * .85F, seed);
        int sparks = minimal() ? 1 : 3;
        for (int i = 0; i < sparks; i++) {
            float cycle = (t + i * 2.3F) / 5F, u = frac(cycle);
            int k = (int) cycle;
            float yaw = TWO_PI * hash(seed + k * 31, i), pitch = (hash(seed + k * 31, i + 7) - .3F) * 1.6F;
            Vec3 out = new Vec3(cos(yaw) * cos(pitch), sin(pitch), sin(yaw) * cos(pitch)).scale(.25 + .4 * hash(seed + k * 31, i + 3));
            fork(c, hand, hand.add(out.scale(smooth(0, .35F, u))), .022F, alpha * (1 - u), seed + i * 13 + k * 7, 0);
        }
        if (c.glow()) c.glow(hand, .22F, ION, alpha * (.5F + .3F * sin(clock * 5)));
    }

    /** A line of current pulled dead straight between two points, beads of light running along it from {@code from} to {@code to}. */
    private static void taut(Canvas c, Vec3 from, Vec3 to, float alpha, float clock, int seed) {
        double length = from.distanceTo(to);
        if (length < .1 || alpha < .01F) return;
        int n = clamp((int) (length * 2), 4, 48);
        Vec3[] points = new Vec3[n + 1];
        for (int i = 0; i <= n; i++) points[i] = from.lerp(to, i / (float) n);
        stroke(c, points, .032F, alpha);
        if (!c.glow()) return;
        int beads = minimal() ? 1 : 3;
        for (int i = 0; i < beads; i++) {
            float u = frac(clock * .7F + i / (float) beads + hash(seed, i));
            Vec3 bead = from.lerp(to, u);
            c.glow(bead, .24F, ION, alpha * .7F);
            c.glow(bead, .08F, CORE, alpha);
        }
    }

    /**
     * Where current meets the ground. Never a ring (a clean glowing circle on the floor read as a cheap decal, Trello
     * #218): branching crawlers race out over the floor to the wave's front like a Lichtenberg figure, flickering as
     * they go, short arcs leap off their tips as they arrive, and the same branches are left burnt dark into the ground
     * as the light dies. A Blackout's are more, longer and slower.
     */
    private static void pulse(Canvas c, Vec3 at, float radius, float t, float alpha, int seed, boolean blackout) {
        if (alpha < .005F || t < 0) return;
        float front = smooth(0, blackout ? 11 : 9, t);
        float r = radius * (.11F + .89F * front);
        Vec3 floor = at.add(0, .05, 0);
        float live = alpha * (1 - smooth(blackout ? 9 : 6, blackout ? 16 : 12, t));
        float burnt = alpha * smooth(1, 5, t) * .8F;
        float width = .042F + Math.min(radius, 8) * .004F;
        int crawlers = minimal() ? 4 : blackout ? 12 : 8;
        for (int i = 0; i < crawlers; i++) {
            float angle = (i + hash(seed, i) * .7F) * TWO_PI / crawlers;
            Vec3 dir = new Vec3(cos(angle), 0, sin(angle));
            float reach = r * (.7F + .3F * hash(seed, i + 20));
            Vec3 root = floor.add(dir.scale(Math.min(.2F, reach * .15F))), tip = floor.add(dir.scale(reach));
            // Each crawler flickers on its own beat, the way a channel re-strikes.
            float flicker = .55F + .45F * abs(sin(t * 2.3F + i * 1.7F));
            crawl(c, root, tip, width, live * flicker, burnt, seed + i * 37, blackout ? 3 : 2);
            // Glows are camera-facing sprites: one sitting on the floor is cut square by it, so lift each by its radius.
            float spot = .1F + radius * .012F;
            if (c.glow() && live > .01F) c.glow(tip.add(0, spot, 0), spot, ION, live * flicker * .5F);
            // An arc leaps off the tip as the front reaches it, and lands a little further on.
            float leap = smooth(5, 7, t) * (1 - smooth(8, 11, t));
            if (!minimal() && leap > .01F && hash(seed, i + 60) > .35F) {
                Vec3 across = new Vec3(-dir.z, 0, dir.x);
                Vec3 apex = tip.add(dir.scale(.2)).add(0, .25 + .35 * hash(seed, i + 70), 0);
                Vec3 land = tip.add(dir.scale(.45 + .3 * hash(seed, i + 80))).add(across.scale((hash(seed, i + 90) - .5) * .5));
                fork(c, tip, apex, width * .7F, live * leap, seed + i * 41 + (int) (t / 2), 0);
                fork(c, apex, land, width * .7F, live * leap, seed + i * 43 + (int) (t / 2), 0);
            }
        }
        if (c.glow() && t < 6) {
            float flash = 1 - smooth(0, 6, t), g = Math.min(1.4F, .25F + radius * .25F);
            Vec3 glow = at.add(0, g, 0);
            // Gone near the camera, or a dodge's own flash washes the bottom of a first-person view.
            float near = (float) Math.clamp((c.camera().distanceTo(glow) - g - .6) / 1.5, 0, 1);
            c.glow(glow, g, BLUE, alpha * .35F * flash * near);
        }
    }

    /**
     * A channel of current along the ground from {@code start} to {@code end}: it zig-zags across its line (a damped
     * walk, so it wanders like a real discharge) and hugs the floor, with a few side branches split off it. Drawn as
     * light ({@code light}, the bolt's three layers) and as a dark burn on the same path ({@code dark}, the soft pass).
     */
    private static void crawl(Canvas c, Vec3 start, Vec3 end, float width, float light, float dark, int seed, int branches) {
        double distance = start.distanceTo(end);
        if (distance < .05 || Math.max(light, dark) < .008F) return;
        Vec3 axis = end.subtract(start).normalize(), across = new Vec3(-axis.z, 0, axis.x);
        int n = clamp(4 + (int) (distance * 2.4), 4, 28);
        float jitter = (float) Math.min(.7, .14 + distance * .06);
        Vec3[] channel = new Vec3[n];
        float drift = 0;
        for (int i = 0; i < n; i++) {
            float u = i / (n - 1F);
            if (i > 0) drift = drift * .5F + (hash(seed, i * 2) - .5F) * jitter;
            channel[i] = start.lerp(end, u).add(across.scale(drift)).add(0, hash(seed, i * 2 + 1) * .025, 0);
        }
        crawlStroke(c, channel, width, light, dark);
        if (minimal()) return;
        for (int b = 0; b < branches; b++) {
            int node = 1 + (int) (hash(seed, 301 + b) * (n - 2));
            float turn = (hash(seed, 311 + b) > .5F ? 1 : -1) * (.45F + .6F * hash(seed, 321 + b));
            Vec3 dir = axis.scale(cos(turn)).add(across.scale(sin(turn)));
            Vec3 side = new Vec3(-dir.z, 0, dir.x);
            double length = distance * (.22 + .22 * hash(seed, 331 + b));
            Vec3[] twig = new Vec3[4];
            twig[0] = channel[node];
            for (int i = 1; i < 4; i++)
                twig[i] = twig[0].add(dir.scale(length * i / 3)).add(side.scale((hash(seed, 341 + b * 7 + i) - .5) * length * .35));
            crawlStroke(c, twig, width * .55F, light * .7F, dark * .7F);
        }
    }

    private static void crawlStroke(Canvas c, Vec3[] points, float width, float light, float dark) {
        if (dark > .008F && c.soft()) c.ribbon(points, width * 2.2F, SHADOW, dark * .6F, dark * .25F);
        if (light > .008F) stroke(c, points, width, light);
    }

    /** The older crackling body of light (the Ultimates' and combos' art): the kit itself draws {@link #knot}. */
    private static void corona(Canvas c, Vec3 center, float r, float phase, float alpha, int seed) {
        // A faint body inside the arcs, not a bubble round them: a large lit shell read as a flat disc (Trello #218).
        if (c.soft()) c.shell(center, r * .5F, r * .5F, r * .5F, PI, INDIGO, alpha * .28F, .3F,
                (angle, pitch) -> .74F + .26F * sin(phase + 4 * angle + 3 * pitch), phase);
        if (c.glow()) {
            c.glow(center, r * 2, BLUE, alpha * .51F);
            c.glow(center, r * .68F, CORE, alpha * .91F);
        }
        int count = minimal() ? 1 : 3;
        for (int i = 0; i < count; i++) {
            float angle = phase * (i % 2 == 0 ? 1 : -1) + i * 2.4F;
            Vec3 axis = new Vec3(cos(angle) * .82F, .58, sin(angle) * .82F);
            ring(c, center, axis, r * (.80F + i * .13F), r * .106F, phase + hash(seed, i),
                    3.6F + i * .45F, alpha * .80F);
        }
    }

    /**
     * A ring of current. Never a clean band (smooth glowing circles read as a cheap decal, Trello #218): the circle is
     * broken into a few crackling arcs that wander off it and back, with gaps between, re-struck along fresh jitter
     * every two ticks, each drawn with the bolt's three layers. A ring still reads as a ring (a warning's edge, a
     * blast's front), but as lightning.
     */
    private static void ring(Canvas c, Vec3 center, Vec3 normal, float r, float width, float from, float span, float alpha) {
        if (alpha < .005F || r < .02F) return;
        Vec3 n = normal.normalize(), u = side(n), v = n.cross(u);
        int seed = (int) (c.tick() / 2) * 977 + (int) (r * 24) * 131;
        float length = abs(span) * r;
        int arcs = length < .6F ? 1 : clamp(Math.round(length / .85F), 2, minimal() ? 4 : 10);
        float slot = span / arcs, rough = Math.min(.3F, Math.min(r * .22F, .035F + r * .05F)), w = Math.max(.012F, width * .7F);
        boolean whole = abs(span) >= TWO_PI - .01F;
        for (int k = 0; k < arcs; k++) {
            // Each arc covers most of its slot; a closed ring leaves a gap in every slot, an open one only between arcs.
            float cover = arcs == 1 && !whole ? 1 : .6F + .28F * hash(seed, k);
            float a0 = from + slot * (k + (1 - cover) * hash(seed, k + 40)), a1 = a0 + slot * cover;
            int m = clamp(3 + (int) (abs(a1 - a0) * r * 7), 4, 18);
            Vec3[] points = new Vec3[m];
            for (int i = 0; i < m; i++) {
                float s = i / (m - 1F), angle = a0 + (a1 - a0) * s, edge = sin(PI * s);
                float radial = r + (hash(seed + k * 53, i) - .5F) * 2 * rough * edge;
                float lift = (hash(seed + k * 59, i) - .35F) * rough * .6F * edge;
                points[i] = center.add(u.scale(cos(angle) * radial)).add(v.scale(sin(angle) * radial)).add(n.scale(lift));
            }
            float strength = alpha * (.7F + .3F * hash(seed, k + 80));
            stroke(c, points, w, strength);
            // Now and then a spur jumps outward off the arc.
            if (!minimal() && r > .35F && hash(seed, k + 90) > .6F) {
                Vec3 joint = points[m / 2], out = joint.subtract(center).normalize();
                Vec3 tip = joint.add(out.scale(rough * 2.2)).add(n.scale((hash(seed, k + 95) - .5) * rough * 2));
                stroke(c, new Vec3[]{joint, joint.lerp(tip, .5).add(u.scale(rough * .3)), tip}, w * .5F, strength * .7F);
            }
        }
    }

    private static void braid(Canvas c, Vec3 start, Vec3 end, float radius, float phase, float alpha, float turns) {
        if (minimal() || !c.glow() || alpha < .01F || start.distanceToSqr(end) < .02) return;
        Vec3 axis = end.subtract(start).normalize(), right = side(axis), up = axis.cross(right);
        Vec3[] points = new Vec3[19];
        for (int i = 0; i < points.length; i++) {
            float progress = i / 18F, angle = phase + progress * turns * TWO_PI;
            float width = sin(PI * progress) * radius;
            points[i] = start.lerp(end, progress).add(right.scale(cos(angle) * width)).add(up.scale(sin(angle) * width));
        }
        c.ribbon(points, .032F, ION, alpha, alpha * .38F);
    }

    private static void fork(Canvas c, Vec3 start, Vec3 end, float width, float alpha, int seed, int branches) {
        double distance = start.distanceTo(end);
        if (distance < .025 || alpha < .008F) return;
        Vec3 axis = end.subtract(start).normalize(), right = side(axis), up = axis.cross(right);
        Vec3[] channel = new Vec3[clamp(3 + (int) (distance * 1.5), 4, 23)];
        float jitter = (float) Math.min(1.6, distance * .085);
        for (int i = 0; i < channel.length; i++) {
            float u = i / (float) (channel.length - 1), edge = sin(PI * u);
            channel[i] = start.lerp(end, u).add(right.scale((hash(seed, i * 2) - .5) * jitter * edge))
                    .add(up.scale((hash(seed, i * 2 + 1) - .5) * jitter * edge));
        }
        stroke(c, channel, width, alpha);
        if (minimal()) return;
        for (int i = 0; i < branches; i++) {
            int node = 1 + (int) (hash(seed, 201 + i) * (channel.length - 2));
            Vec3 joint = channel[node];
            float angle = TWO_PI * hash(seed, 214 + i);
            Vec3 reach = right.scale(cos(angle)).add(up.scale(sin(angle))).scale(jitter * (1.4 + hash(seed, 234 + i)));
            Vec3 tip = joint.add(reach).add(axis.scale(jitter * (1 + hash(seed, 259 + i))));
            stroke(c, new Vec3[]{joint, joint.lerp(tip, .41).add(up.scale(jitter * .23)), tip}, width * .42F, alpha * .65F);
        }
    }

    private static void stroke(Canvas c, Vec3[] points, float width, float alpha) {
        if (c.soft()) c.ribbon(points, width * 2.9F, INDIGO, alpha * .56F, alpha * .18F);
        if (c.glow()) {
            c.ribbon(points, width * 1.85F, BLUE, alpha * .46F, alpha * .14F);
            c.ribbon(points, width, ION, alpha * .75F, alpha * .40F);
            c.ribbon(points, width * .35F, CORE, alpha, alpha * .57F);
        }
    }

    private static Vec3 side(Vec3 axis) { return (abs((float) axis.y) > .93F ? new Vec3(1, 0, 0) : UP).cross(axis).normalize(); }

    /**
     * How far the viewer's hand may be from where a piece began before the piece is stale: a stroke bound to the hand
     * keeps starting from the hand as the body sways, but after an Arc Step or a teleport the hand is somewhere else,
     * and a Live Current left behind once drew a 170-block line from the new hand back to its old end.
     */
    private static final double STALE = 2.5;

    /** The viewer's hand, unless it is now far from where the piece began: then the piece stays where it was fired from. */
    private static Vec3 nearHand(Canvas c, Player owner, double reach, Vec3 from) {
        Vec3 hand = hand(c, owner, reach);
        return hand.distanceToSqr(from) > STALE * STALE ? from : hand;
    }

    private static Vec3 hand(Canvas c, Player owner, double reach) {
        Minecraft mc = Minecraft.getInstance();
        if (owner != mc.player || mc.options.getCameraType() != CameraType.FIRST_PERSON)
            return ElectroGeometry.hand(owner, c.partial, reach);
        Vec3 look = owner.getViewVector(c.partial);
        Vec3 right = Vec3.directionFromRotation(0, owner.getViewYRot(c.partial) + 90);
        Vec3 cameraUp = right.cross(look).normalize();
        return c.camera().add(look.scale(reach + .13))
                .add(right.scale(owner.getMainArm() == HumanoidArm.RIGHT ? .39 : -.39)).subtract(cameraUp.scale(.43));
    }

    private static boolean minimal() { return Minecraft.getInstance().options.particles().get() == ParticleStatus.MINIMAL; }

    // ------------------------------------------------------------------
    // Ultimates (electro/ElectroUltimates)
    // ------------------------------------------------------------------

    /** The storm cloud's grey-indigo billows. */
    private static final float[] STORM = rgb(0x2A3150), STORM_LIT = rgb(0x6874A8);

    /**
     * Thunderhead ({@code ElectroUltimates.Thunderhead}): the line of current lashed out and reeled taut, the uppercut's
     * flash, a storm cloud boiling up overhead and lit from inside, the bolt both of them ride up, five bolts out of the
     * cloud into the foe, the colossal bolt that brings them down, and the pulse and scorched star where it lands.
     */
    static void storm(Canvas c, Active a, float t) {
        if (UltArt.cut(c, a)) return;
        Player owner = a.bound(c) instanceof Player p ? p : null;
        var foe = UltArt.foe(c, a);
        Vec3 facing = a.facing();
        Vec3 spot = com.jayptucker.heroesevolved.electro.ElectroUltimates.Thunderhead.reeled(a.origin(), facing);
        float fh = foe != null ? foe.getBbHeight() : 1.8F;
        Vec3 foeAt = foe != null ? foe.getPosition(c.partial) : spot.add(0, com.jayptucker.heroesevolved.electro.ElectroUltimates.Thunderhead.height(t), 0);
        Vec3 chest = foeAt.add(0, fh * .6, 0);
        float clock = c.time() * .3F;
        int seed = a.seed() * 17 + 9;
        int lash = com.jayptucker.heroesevolved.electro.ElectroUltimates.Thunderhead.LASH,
                reeled = com.jayptucker.heroesevolved.electro.ElectroUltimates.Thunderhead.REELED,
                upper = com.jayptucker.heroesevolved.electro.ElectroUltimates.Thunderhead.UPPER,
                cloudAt = com.jayptucker.heroesevolved.electro.ElectroUltimates.Thunderhead.CLOUD,
                strikes = com.jayptucker.heroesevolved.electro.ElectroUltimates.Thunderhead.STRIKES,
                every = com.jayptucker.heroesevolved.electro.ElectroUltimates.Thunderhead.EVERY,
                bolts = com.jayptucker.heroesevolved.electro.ElectroUltimates.Thunderhead.BOLTS,
                ride = com.jayptucker.heroesevolved.electro.ElectroUltimates.Thunderhead.RIDE,
                slam = com.jayptucker.heroesevolved.electro.ElectroUltimates.Thunderhead.SLAM;
        // The lash: a line of current from the hand to the foe, then taut while it reels in.
        if (t < reeled + 2 && owner != null) {
            Vec3 palm = hand(c, owner, .7);
            float f = UltArt.window(t, 0, reeled + 2, 1, 2);
            fork(c, palm, palm.lerp(chest, smooth(0, lash, t)), .06F, f, seed + (int) t, 2);
            if (t > lash) braid(c, palm, chest, .12F, clock * 3, f, 3);
        }
        // The uppercut.
        if (t >= upper && t < upper + 8) {
            float k = smooth(upper, upper + 6, t), f = 1 - k;
            corona(c, chest, .4F + .4F * k, clock, f, seed);
            ring(c, chest, UP, .3F + 1.4F * k, .06F, 0, TWO_PI, f);
        }
        // The storm cloud overhead: billows boiling up, lit from inside by flickers of lightning.
        Vec3 cloud = spot.add(0, com.jayptucker.heroesevolved.electro.ElectroUltimates.Thunderhead.CLOUD_HEIGHT, 0);
        float gather = smooth(lash, cloudAt, t), gone = 1 - smooth(slam + 6, a.piece().ticks, t);
        float cf = gather * gone;
        if (cf > .01F) {
            int puffs = minimal() ? 6 : 14;
            if (c.soft()) for (int i = 0; i < puffs; i++) {
                float ang = hash(seed, i) * TWO_PI, r = (1.5F + hash(seed, i + 30) * 5.5F) * (.5F + .5F * gather);
                float lit = (int) (c.time() + i * 3) % 9 == 0 ? 1 : 0;
                Vec3 p = cloud.add(cos(ang + clock * .02F) * r, (hash(seed, i + 60) - .5) * 1.8, sin(ang + clock * .02F) * r);
                c.cloud(p, 1.6F + hash(seed, i + 90) * 1.4F, 1.1F, 1.6F + hash(seed, i + 90) * 1.4F, i, clock * .03F + i, cf * .8F,
                        Shades.smoke(c, mix(STORM, STORM_LIT, lit * .7F), 0));
            }
            if (c.glow()) {
                for (int i = 0; i < 3; i++) {
                    int s = seed + (int) (c.time() / 2) * 7 + i;
                    if (hash(s, 1) > .55F) continue;
                    Vec3 a0 = cloud.add((hash(s, 2) - .5) * 9, (hash(s, 3) - .5), (hash(s, 4) - .5) * 9);
                    Vec3 a1 = cloud.add((hash(s, 5) - .5) * 9, (hash(s, 6) - .5), (hash(s, 7) - .5) * 9);
                    fork(c, a0, a1, .05F, cf * .8F, s, 1);
                    c.glow(a0.lerp(a1, .5), 3, BLUE, cf * .35F);
                }
            }
        }
        // The ride up: a bolt standing from the ground into the cloud.
        float up = UltArt.window(t, upper, cloudAt + 4, 1, 4);
        if (up > 0) fork(c, spot.add(0, .1, 0), cloud, .14F, up, seed + (int) (t / 2), 3);
        // Five bolts out of the cloud into the foe.
        for (int i = 0; i < bolts; i++) {
            float at = strikes + i * every, age = t - at;
            if (age < 0 || age > 6) continue;
            float f = 1 - smooth(2, 6, age);
            float ang = hash(seed, i + 300) * TWO_PI;
            Vec3 from = cloud.add(cos(ang) * 4, -.5, sin(ang) * 4);
            fork(c, from, chest, .1F, f, seed + i * 31, 3);
            corona(c, chest, .5F, clock, f, seed + i);
        }
        // The colossal bolt down, and the landing.
        float down = UltArt.window(t, ride, slam + 6, 1, 6);
        if (down > 0) {
            fork(c, cloud, spot, .42F, down, seed + 77, 5);
            fork(c, cloud.add(1, 0, -1), spot, .16F, down * .7F, seed + 78, 2);
            if (c.glow()) c.glow(spot.add(0, 4, 0), 4, BLUE, down * .4F);
        }
        if (t >= slam) {
            float age = t - slam, f = fade(age, a.piece().ticks - slam, 0, 14);
            pulse(c, spot, 7, age, f, seed + 90, true);
            scorch(c, spot, 4, f, seed + 91);
            if (age < 10) corona(c, spot.add(0, .6, 0), 1.2F * (1 - age / 10), clock, 1 - age / 10, seed + 92);
        }
    }

    /** One arc of an Ultimate: a fork from the origin to the target (the scale its width), and a flash where it ends. */
    static void arc(Canvas c, Active a, float t) {
        float f = fade(t, a.piece().ticks, 0, 7), w = Math.max(.3F, a.scale());
        Vec3 from = a.origin(), to = a.target();
        fork(c, from, from.lerp(to, smooth(0, 2, t)), .06F * w, f, a.seed() * 13 + (int) (t / 2), 2);
        if (t > 1.5F) corona(c, to, .25F * w * (1 - smooth(2, 8, t)), c.time() * .3F, f, a.seed());
    }

    /**
     * Storm Shell, one second (re-sent each second; the second in the seed, -1 the discharge): a sphere of current
     * round the body, arcs crawling over its skin, a ring of it on the ground. The first second snaps it into being;
     * the discharge pulls it in and lets it go.
     */
    static void shell(Canvas c, Active a, float t) {
        if (UltArt.cut(c, a)) return;
        var body = a.bound(c);
        Vec3 feet = body != null ? body.getPosition(c.partial) : a.origin();
        int second = a.seed();
        float r = a.scale(), clock = c.time() * .3F;
        Vec3 centre = feet.add(0, 1, 0);
        if (second < 0) {
            float k = smooth(0, 8, t), f = 1 - smooth(4, a.piece().ticks, t);
            pulse(c, feet, r * 2, t, f, 501, true);
            corona(c, centre, r * (1 - k) + .3F, clock, f, 502);
            return;
        }
        boolean last = second >= com.jayptucker.heroesevolved.electro.ElectroUltimates.StormShell.TICKS / 20 - 1;
        float f = Math.clamp(t / 2 + (second > 0 ? .5F : 0), 0, 1) * (last ? 1 - smooth(10, 22, t) : Math.clamp((a.piece().ticks - t) / 2 + .3F, 0, 1));
        float grow = second == 0 ? smooth(0, 6, t) : 1;
        if (c.soft()) c.shell(centre, r * grow, r * .8F * grow, r * grow, PI, INDIGO, f * .14F, .2F,
                (angle, pitch) -> .6F + .4F * sin(clock * 2 + 6 * angle + 4 * pitch), clock * .1F);
        if (c.glow()) c.shell(centre, r * grow, r * .8F * grow, r * grow, PI, BLUE, f * .1F, 0, Canvas.PLAIN, 0);
        int arcs = minimal() ? 3 : 8;
        for (int i = 0; i < arcs; i++) {
            int s = (int) (c.time() / 2) * 13 + i * 7 + second;
            float a0 = hash(s, 1) * TWO_PI, p0 = hash(s, 2) * PI * .9F, a1 = a0 + (hash(s, 3) - .5F) * 1.4F, p1 = p0 + (hash(s, 4) - .5F) * 1.1F;
            Vec3 x0 = centre.add(sin(p0) * cos(a0) * r * grow, cos(p0) * r * .8 * grow, sin(p0) * sin(a0) * r * grow);
            Vec3 x1 = centre.add(sin(p1) * cos(a1) * r * grow, cos(p1) * r * .8 * grow, sin(p1) * sin(a1) * r * grow);
            fork(c, x0, x1, .035F, f * .85F, s, 1);
        }
        ring(c, feet.add(0, .05, 0), UP, r * grow, .05F, clock, TWO_PI, f * .7F);
        if (second == 0 && t < 8) corona(c, centre, .8F * (1 - t / 8), clock, 1 - t / 8, 503);
    }

    /**
     * Restart, one friend (bound to them; the seed their order): a line of current from the electrokinetic to them that
     * beats like a heart three times, each beat a bright pulse running down it, and a jolt on the friend at the third.
     */
    static void restart(Canvas c, Active a, float t) {
        if (UltArt.cut(c, a)) return;
        var body = a.bound(c);
        Vec3 from = a.origin().add(0, 1.2, 0);
        Vec3 to = body != null ? body.getPosition(c.partial).add(0, Math.max(.6, a.scale()) * .6, 0) : a.target().add(0, 1, 0);
        float life = a.piece().ticks, f = fade(t, life, 2, 10);
        int beat = com.jayptucker.heroesevolved.electro.ElectroUltimates.Restart.BEAT,
                every = com.jayptucker.heroesevolved.electro.ElectroUltimates.Restart.EVERY,
                beats = com.jayptucker.heroesevolved.electro.ElectroUltimates.Restart.BEATS;
        Vec3 d = to.subtract(from);
        if (d.lengthSqr() > .2) {
            // The line itself: a flat trace with a heartbeat spike where each pulse is.
            Vec3 up = new Vec3(0, 1, 0);
            int n = 28;
            Vec3[] pts = new Vec3[n + 1];
            for (int i = 0; i <= n; i++) {
                float u = i / (float) n, spike = 0;
                for (int b = 0; b < beats; b++) {
                    float pos = (t - (beat + b * every)) / 6F;
                    if (pos < 0 || pos > 1.2F) continue;
                    float dist = Math.abs(u - pos);
                    if (dist < .05F) spike += (1 - dist / .05F) * (dist < .02F ? -.5F : 1F) * .5F;
                }
                pts[i] = from.add(d.scale(u)).add(up.scale(spike));
            }
            stroke(c, pts, .035F, f * .8F);
        }
        for (int b = 0; b < beats; b++) {
            float age = t - (beat + b * every) - 6;
            if (age < 0 || age > 10) continue;
            float k = smooth(0, 8, age), g = 1 - k;
            boolean lastBeat = b == beats - 1;
            ring(c, to, UP, .3F + (lastBeat ? 1.6F : .8F) * k, .05F, 0, TWO_PI, g);
            if (lastBeat) corona(c, to, .5F * g + .1F, c.time() * .3F, g, a.seed());
        }
    }

    // ------------------------------------------------------------------
    // Power combos (combo/ThousandThunders, combo/LiveWater)
    // ------------------------------------------------------------------

    /**
     * Thousand Thunders, the electrokinetic's half: the charge gathers in every copy's hand and the real one's, current
     * runs round the ring the copies stand on, and on one tick every hand throws a bolt into the foe, re-striking for a
     * few ticks; the foe is wrapped in a corona and the floor under it scorched. As each copy leaves, a spark where it
     * stood. Origin the foe's feet, target the electrokinetic's feet, scale the foe's height, seed the foe's id.
     */
    static void thunderBolts(Canvas c, Active a, float t) {
        if (c.solid()) return;
        Player owner = a.bound(c) instanceof Player p ? p : null;
        var foeBody = c.level.getEntity(a.seed());
        Vec3 foe = foeBody != null ? PowerCombos.feet(foeBody, c.partial) : a.origin(), electro = a.target();
        float h = Math.max(.8F, a.scale()), life = a.piece().ticks, f = fade(t, life, 1, 6);
        Vec3 chest = foe.add(0, h * .55, 0);
        float clock = c.time() * .44F;
        int copies = com.jayptucker.heroesevolved.combo.ThousandThunders.COPIES,
                charge = com.jayptucker.heroesevolved.combo.ThousandThunders.CHARGE,
                land = com.jayptucker.heroesevolved.combo.ThousandThunders.LAND;
        int seed = a.seed() * 13 + 5;
        // Every hand that fires: the copies' and the real one's.
        Vec3[] hands = new Vec3[copies + 1];
        for (int i = 0; i < copies; i++) hands[i] = com.jayptucker.heroesevolved.combo.ThousandThunders.hand(a.origin(), electro, i);
        hands[copies] = owner != null ? hand(c, owner, .62) : electro.add(0, 1.3, 0);
        // The charge.
        float gather = smooth(charge, land, t) * (1 - smooth(land, land + 3, t));
        if (gather > .01F) {
            for (int i = 0; i <= copies; i++) {
                if (i < copies && t < com.jayptucker.heroesevolved.combo.ThousandThunders.opens(i) + 4) continue;
                corona(c, hands[i], .1F + .22F * gather, clock + i, f * gather, seed + i);
            }
            // Current running round the ring between the copies' feet.
            for (int i = 0; i < copies; i++) {
                Vec3 s0 = com.jayptucker.heroesevolved.combo.ThousandThunders.spot(a.origin(), electro, i);
                Vec3 s1 = com.jayptucker.heroesevolved.combo.ThousandThunders.spot(a.origin(), electro, (i + 1) % copies);
                int s = seed + i * 7 + (int) (c.time() / 2) * 31;
                if (hash(s, 3) > .55F) crawl(c, s0.add(0, .04, 0), s1.add(0, .04, 0), .05F, f * gather * .7F, f * gather * .3F, s, 1);
            }
        }
        // The strike: every hand at once, re-striking along fresh paths every tick for a few ticks.
        if (t >= land && t < land + 7) {
            float k = t - land, strike = f * (1 - smooth(4, 7, k));
            float flicker = .56F + .44F * sin(k * 2.25F) * sin(k * 2.25F);
            for (int i = 0; i <= copies; i++)
                fork(c, hands[i], chest, .1F, strike * flicker, seed + i * 17 + (int) k * 3, 2);
            corona(c, chest, (.5F + .5F * smooth(0, 4, k)) * Math.max(1, h * .5F), clock, strike, seed);
            if (c.glow()) {
                c.glow(chest, 2.4F * (1 - smooth(0, 5, k)), CORE, f);
                c.glow(chest, 4F * (1 - smooth(0, 6, k)), BLUE, .5F * f);
            }
            ring(c, foe.add(0, .1, 0), UP, .5F + 3.5F * smooth(0, 6, k), .08F, 0, TWO_PI, strike);
        }
        // The scorch, and the current that clings to the foe after.
        if (t >= land) {
            float after = f * (1 - smooth(land + 4, life, t));
            scorch(c, foe, 1.6F + h * .4F, after, seed);
            if (t < land + 14) for (int i = 0; i < 2; i++) {
                int s = seed + 90 + i + (int) (c.time() / 2) * 11;
                Vec3 p0 = chest.add((hash(s, 1) - .5) * .9, (hash(s, 2) - .5) * h * .8, (hash(s, 3) - .5) * .9);
                Vec3 p1 = chest.add((hash(s, 4) - .5) * .9, (hash(s, 5) - .5) * h * .8, (hash(s, 6) - .5) * .9);
                fork(c, p0, p1, .035F, after * (1 - smooth(land + 6, land + 14, t)), s, 1);
            }
        }
        // A spark where each copy stood as it steps back into its fold.
        if (c.glow()) for (int i = 0; i < copies; i++) {
            int leave = com.jayptucker.heroesevolved.combo.ThousandThunders.leaves(i);
            if (t < leave || t >= leave + 4) continue;
            Vec3 spot = com.jayptucker.heroesevolved.combo.ThousandThunders.spot(a.origin(), electro, i).add(0, 1, 0);
            c.glow(spot, .7F, ION, f * (1 - smooth(leave, leave + 4, t)));
        }
    }

    /**
     * Live Water, the electrokinetic's half: the charge cupped in the hands, then one dead-straight lance into the
     * sphere of water; the current fills it, crawling over its skin and forking through it, until the burst throws it out
     * over the ground with the water. Origin the foe's feet, target the waterbender's, scale the foe's height, seed its id.
     */
    static void waterBolt(Canvas c, Active a, float t) {
        if (c.solid()) return;
        Player owner = a.bound(c) instanceof Player p ? p : null;
        var foeBody = c.level.getEntity(a.seed());
        Vec3 foe = foeBody != null ? PowerCombos.feet(foeBody, c.partial) : a.origin();
        float h = Math.max(.6F, a.scale()), width = foeBody != null ? PowerCombos.width(foeBody) : .6F;
        float life = a.piece().ticks, f = fade(t, life, 1, 6);
        int bolt = com.jayptucker.heroesevolved.combo.LiveWater.BOLT, land = com.jayptucker.heroesevolved.combo.LiveWater.LAND;
        Vec3 center = com.jayptucker.heroesevolved.combo.LiveWater.center(foe, h);
        float r = com.jayptucker.heroesevolved.combo.LiveWater.radius(h, width);
        float clock = c.time() * .44F;
        int seed = a.seed() * 7 + 3;
        // The charge cupped in the hands.
        if (owner != null && t < bolt + 1) {
            float k = smooth(bolt - 12, bolt - 1, t);
            if (k > 0) corona(c, hand(c, owner, .5), .12F + .2F * k, clock, f * k, seed);
        }
        // The lance.
        if (t >= bolt && t < bolt + 10) lance(c, owner, owner != null ? hand(c, owner, .72) : a.target().add(0, 1.3, 0), center, t - bolt, f, 1, clock, seed);
        // The current filling the water: crackling rings over its skin, forks through it, a blue light inside.
        float live = smooth(bolt, bolt + 3, t) * (1 - smooth(land, land + 1, t));
        if (live > .01F) {
            for (int i = 0; i < (minimal() ? 2 : 4); i++) {
                int s = seed + i * 29 + (int) (c.time() / 2) * 13;
                Vec3 axis = new Vec3(hash(s, 1) - .5, hash(s, 2) - .5, hash(s, 3) - .5);
                if (axis.lengthSqr() < 1e-3) axis = UP;
                ring(c, center, axis, r * 1.02F, .04F, hash(s, 4) * TWO_PI, 2.5F + hash(s, 5) * 2, f * live * .8F);
                Vec3 p0 = center.add(axis.normalize().scale(r * .95));
                Vec3 p1 = center.add(new Vec3(hash(s, 6) - .5, hash(s, 7) - .5, hash(s, 8) - .5).normalize().scale(r * .9));
                fork(c, p0, p1, .05F, f * live * .9F, s, 1);
            }
            if (c.glow()) {
                c.glow(center, r * (1.2F + .3F * smooth(bolt, land, t)), BLUE, .4F * f * live);
                c.glow(center, r * .5F, CORE, .45F * f * live * smooth(bolt, land, t));
            }
        }
        // The burst: current thrown out over the ground with the water, and a ring running out.
        if (t >= land && t < land + 12) {
            float k = t - land, g = f * (1 - smooth(3, 12, k));
            int arms = minimal() ? 4 : 7;
            for (int i = 0; i < arms; i++) {
                float ang = (i + hash(seed, i + 40) * .6F) * TWO_PI / arms;
                float reach = (2.2F + 1.8F * hash(seed, i + 50)) * smooth(0, 4, k);
                Vec3 out = foe.add(cos(ang) * reach, .05, sin(ang) * reach);
                crawl(c, foe.add(0, .05, 0), out, .06F, g, g * .5F, seed + i * 5 + (int) k, 1);
            }
            ring(c, center, UP, r + 3.4F * smooth(0, 7, k), .07F, 0, TWO_PI, g);
            if (c.glow()) c.glow(center, 3F * (1 - smooth(0, 4, k)), CORE, f);
            scorch(c, foe, 2.2F, f * (1 - smooth(land + 6, life, t)), seed);
        }
    }

    /** Live Water's chain: one hop of the current from one soaked foe's waist (origin) to the next's (target). */
    static void waterChain(Canvas c, Active a, float t) {
        if (c.solid()) return;
        float f = fade(t, a.piece().ticks, 0, 9), k = smooth(0, 1.5F, t);
        float flicker = .56F + .44F * sin(t * 2.25F) * sin(t * 2.25F);
        Vec3 end = a.origin().lerp(a.target(), k);
        fork(c, a.origin(), end, .08F, f * flicker, a.seed() * 11 + (int) (t / 2), 2);
        corona(c, a.target(), .35F, c.time() * .44F, f * k, a.seed());
        if (c.glow()) c.glow(a.target(), 1.1F * (1 - smooth(0, 6, t)), CORE, f);
    }

    // ------------------------------------------------------------------
    // Power combos (combo/IceStorm, combo/Stormgate)
    // ------------------------------------------------------------------

    /** Current flickering through a hanging mass (a cloud, a breach's mouth): a few short forks inside it, re-struck every two ticks. */
    private static void flicker(Canvas c, Vec3 center, float rx, float ry, int count, float alpha, int seed) {
        if (alpha < .01F) return;
        int s0 = seed + (int) (c.time() / 2) * 29;
        for (int i = 0; i < count; i++) {
            int s = s0 + i * 13;
            if (hash(s, 0) < .3F) continue;
            Vec3 p0 = center.add((hash(s, 1) - .5) * 2 * rx, (hash(s, 2) - .5) * 2 * ry, (hash(s, 3) - .5) * 2 * rx);
            Vec3 p1 = center.add((hash(s, 4) - .5) * 2 * rx, (hash(s, 5) - .5) * 2 * ry, (hash(s, 6) - .5) * 2 * rx);
            fork(c, p0, p1, .045F, alpha * (.6F + .4F * hash(s, 7)), s, 1);
        }
    }

    /** A bolt from {@code from} down to {@code to}: re-struck along fresh paths for a few ticks, then gone. */
    private static void strikeDown(Canvas c, Vec3 from, Vec3 to, float k, float width, float alpha, int seed, int branches) {
        if (k < 0 || k >= 6) return;
        float strike = alpha * (1 - smooth(3, 6, k)), flick = .56F + .44F * sin(k * 2.25F) * sin(k * 2.25F);
        fork(c, from, to, width, strike * flick, seed + (int) k * 3, branches);
        // Small: a glow is a camera-facing sprite, and one wider than the chest is high is cut flat by the ground.
        if (c.glow()) c.glow(to, (.7F + width * 3) * (1 - smooth(0, 4, k)), CORE, alpha * .8F);
    }

    /**
     * Ice Storm, the electrokinetic's half: the charge cupped in the hands while the hail cloud forms; the hand goes up and
     * a leader climbs from it into the cloud, which lights from inside with current running through it, brighter and
     * busier until it is white; at the blow three bolts come out of it into the foe one after another, a corona wraps it
     * and the ground under it is scorched. Origin the foe's feet, target the cryokinetic's, scale the foe's height, seed
     * the foe's id; the cloud is {@code IceStorm}'s.
     */
    static void stormBolts(Canvas c, Active a, float t) {
        if (c.solid()) return;
        Player owner = a.bound(c) instanceof Player p ? p : null;
        var foeBody = c.level.getEntity(a.seed());
        Vec3 foe = foeBody != null ? PowerCombos.feet(foeBody, c.partial) : a.origin();
        float h = Math.max(.6F, a.scale()), width = foeBody != null ? PowerCombos.width(foeBody) : .6F;
        float life = a.piece().ticks, f = fade(t, life, 1, 8);
        int charge = com.jayptucker.heroesevolved.combo.IceStorm.CHARGE, lit = com.jayptucker.heroesevolved.combo.IceStorm.LIT,
                land = com.jayptucker.heroesevolved.combo.IceStorm.LAND, bolts = com.jayptucker.heroesevolved.combo.IceStorm.BOLTS,
                every = com.jayptucker.heroesevolved.combo.IceStorm.BOLT_EVERY;
        Vec3 cloud = com.jayptucker.heroesevolved.combo.IceStorm.cloud(foe, h), chest = foe.add(0, h * .55, 0);
        float cr = com.jayptucker.heroesevolved.combo.IceStorm.cloudRadius(width);
        float clock = c.time() * .44F;
        int seed = a.seed() * 23 + 7;
        // The charge in the cupped hands, swelling until the hand goes up.
        if (owner != null && t < charge + 4) {
            float k = smooth(2, charge, t) * (1 - smooth(charge + 1, charge + 4, t));
            if (k > .01F) corona(c, hand(c, owner, .5), .1F + .22F * k, clock, f * k, seed);
        }
        // The leader: from the raised hand up into the cloud, re-striking, with a braid of current round it.
        if (owner != null && t >= charge && t < charge + 6) {
            Vec3 from = hand(c, owner, .6);
            float k = t - charge;
            Vec3 tip = from.lerp(cloud, smooth(0, 1.5F, k));
            strikeDown(c, from, tip, k, .07F, f, seed + 5, 2);
            braid(c, from, tip, .14F, clock * 3, f * (1 - smooth(3, 6, k)), 3);
        }
        // The cloud lit from within: current running through it, busier and brighter toward the blow.
        float inside = smooth(charge, lit, t) * (1 - smooth(land + bolts * every, land + bolts * every + 6, t));
        if (inside > .01F) {
            flicker(c, cloud, cr * .8F, .45F, minimal() ? 2 : 3 + (int) (4 * smooth(charge, lit, t)), f * inside, seed + 40);
            ring(c, cloud.add(0, -.35, 0), UP, cr * .95F, .05F, clock, 2.5F + 3 * inside, f * inside * .7F);
            if (c.glow()) {
                c.glow(cloud, cr * (1 + .4F * inside), BLUE, .3F * f * inside);
                c.glow(cloud, cr * .55F, CORE, .35F * f * inside * smooth(lit - 3, lit, t));
            }
        }
        // The bolts: one after another out of the cloud's belly into the foe.
        for (int i = 0; i < bolts; i++) {
            float k = t - (land + i * every);
            if (k < 0 || k >= 6) continue;
            float ang = hash(seed, i + 60) * TWO_PI;
            Vec3 from = cloud.add(cos(ang) * cr * .45F, -.4, sin(ang) * cr * .45F);
            strikeDown(c, from, chest, k, i == 0 ? .17F : .11F, f, seed + 100 + i * 17, 3);
        }
        // The foe wrapped in current, a ring out over the ground, the scorch left after.
        if (t >= land) {
            float k = t - land, strike = f * (1 - smooth(bolts * every + 2, bolts * every + 8, k));
            if (strike > .01F) corona(c, chest, (.45F + .45F * smooth(0, 4, k)) * Math.max(1, h * .5F), clock, strike, seed);
            if (k < 8) ring(c, foe.add(0, .1, 0), UP, .5F + 3F * smooth(0, 7, k), .07F, 0, TWO_PI, f * (1 - smooth(4, 8, k)));
            scorch(c, foe, 1.4F + h * .35F, f * (1 - smooth(land + 6, life, t)), seed);
        }
    }

    /**
     * Stormgate, the electrokinetic's half: once the breach is open the storm on its far side answers, flickering across
     * the mouth and crackling round its lip, while the charge swells in the electrokinetic's hands; three small bolts come
     * through it one after another, and as the hand is snapped forward the great one comes down, wide and branching, with
     * two thin ones beside it; current pulses out over the ground and leaves it scorched. Origin the foe's feet when the
     * breach opened (where it stays), target where Vibe stood, scale the foe's height, seed its id.
     */
    static void stormgateBolts(Canvas c, Active a, float t) {
        if (c.solid()) return;
        Player owner = a.bound(c) instanceof Player p ? p : null;
        var foeBody = c.level.getEntity(a.seed());
        Vec3 foe = foeBody != null ? PowerCombos.feet(foeBody, c.partial) : a.origin();
        float h = Math.max(.6F, a.scale()), life = a.piece().ticks, f = fade(t, life, 1, 8);
        int open = com.jayptucker.heroesevolved.combo.Stormgate.OPEN, call = com.jayptucker.heroesevolved.combo.Stormgate.CALL,
                land = com.jayptucker.heroesevolved.combo.Stormgate.LAND, shut = com.jayptucker.heroesevolved.combo.Stormgate.SHUT,
                bolts = com.jayptucker.heroesevolved.combo.Stormgate.BOLTS;
        Vec3 gate = com.jayptucker.heroesevolved.combo.Stormgate.gate(a.origin()), chest = foe.add(0, h * .55, 0);
        float mouth = com.jayptucker.heroesevolved.combo.Stormgate.MOUTH;
        float clock = c.time() * .44F;
        int seed = a.seed() * 29 + 3;
        // The storm beyond: from CALL it flickers across the mouth and crackles round the lip until the breach shuts.
        float storm = f * smooth(call - 2, call + 2, t) * (1 - smooth(shut - 4, shut, t));
        if (storm > .01F) {
            float busy = smooth(call, land, t);
            flicker(c, gate.add(0, .3, 0), mouth * .7F, .2F, minimal() ? 2 : 2 + (int) (4 * busy), storm, seed + 40);
            ring(c, gate, UP, mouth * 1.05F, .05F, clock, 2 + 4 * busy, storm * .8F);
            if (c.glow()) c.glow(gate.add(0, .4, 0), mouth * (1.1F + .4F * busy), BLUE, .25F * storm * (.6F + .4F * sin(t * 1.7F) * sin(t * 1.7F)));
        }
        // The charge swelling in the hands, and as the hand comes up the leader that calls the great bolt to it.
        if (owner != null && t >= open && t < land + 3) {
            float k = smooth(open, land - 2, t) * (1 - smooth(land, land + 3, t));
            corona(c, hand(c, owner, .55), .1F + .25F * k, clock, f * k, seed);
            if (t >= land - 6 && t < land) braid(c, hand(c, owner, .6), gate, .2F, clock * 3, f * smooth(land - 6, land - 2, t), 4);
        }
        // The small bolts, one by one.
        for (int i = 0; i < bolts; i++) {
            float k = t - com.jayptucker.heroesevolved.combo.Stormgate.boltAt(i);
            float ang = hash(seed, i + 70) * TWO_PI;
            strikeDown(c, gate.add(cos(ang) * mouth * .5F, 0, sin(ang) * mouth * .5F), chest, k, .07F, f * .9F, seed + 200 + i * 13, 1);
        }
        // The great bolt: wide and branching, with two thin ones beside it.
        if (t >= land && t < land + 8) {
            float k = t - land;
            strikeDown(c, gate, chest, k, .2F, f, seed + 300, 4);
            for (int j = 0; j < 2; j++) {
                float ang = (j + hash(seed, j + 80) * .5F) * PI;
                strikeDown(c, gate.add(cos(ang) * mouth * .7F, 0, sin(ang) * mouth * .7F), foe.add(cos(ang) * .9F, .05, sin(ang) * .9F), k, .06F, f, seed + 320 + j * 7, 1);
            }
            if (c.glow() && k < 5) {
                // Lifted by their radius so the ground doesn't cut them square.
                float core = 1.4F * (1 - smooth(0, 5, k)), wide = 2.6F * (1 - smooth(0, 6, k));
                c.glow(foe.add(0, core + .1, 0), core, CORE, .8F * f);
                c.glow(foe.add(0, wide + .1, 0), wide, BLUE, .35F * f);
            }
        }
        if (t >= land) {
            float k = t - land;
            pulse(c, foe, 4.2F, k, f, seed + 400, false);
            if (k < 12) corona(c, chest, (.5F + .5F * smooth(0, 4, k)) * Math.max(1, h * .5F), clock, f * (1 - smooth(6, 12, k)), seed);
            scorch(c, foe, 1.8F + h * .4F, f * (1 - smooth(land + 8, life, t)), seed);
        }
    }

    /**
     * Railgun, the electrokinetic's half: current gathers in the cupped hands; once the rails stand, a raised hand drives
     * an arc into the breech and the rails light blue along their length while lightning ladders between them, rung
     * after rung racing toward the muzzle faster and faster, a corona swelling there. At the snap the shot leaves: a
     * straight white channel from the muzzle through the foe to wherever it stops, a braid of current round it and
     * rings of discharge thrown off along it, a corona on the foe. Origin where the foe stood, target the breech, scale
     * the foe's height; the rails' shape is {@code Railgun}'s.
     */
    static void railgunCharge(Canvas c, Active a, float t) {
        if (c.solid()) return;
        Player owner = a.bound(c) instanceof Player p ? p : null;
        Vec3 breech = a.target(), aim = com.jayptucker.heroesevolved.combo.Railgun.aim(a.origin(), Math.max(.6F, a.scale()));
        Vec3 along = com.jayptucker.heroesevolved.combo.Railgun.along(breech, aim), across = com.jayptucker.heroesevolved.combo.Railgun.across(along);
        double length = com.jayptucker.heroesevolved.combo.Railgun.length(breech, aim), gap = com.jayptucker.heroesevolved.combo.Railgun.GAP;
        Vec3 muzzle = breech.add(along.scale(length));
        Vec3 far = com.jayptucker.heroesevolved.combo.Railgun.far(c.level, aim, along);
        int charge = com.jayptucker.heroesevolved.combo.Railgun.CHARGE, fire = com.jayptucker.heroesevolved.combo.Railgun.FIRE,
                land = com.jayptucker.heroesevolved.combo.Railgun.LAND;
        float life = a.piece().ticks, f = fade(t, life, 1, 8), clock = c.time() * .44F;
        int seed = (int) (c.tick() / 2) * 31 + 11;
        // Current gathering in the hands as the rails are built, then driven into the breech.
        float k = smooth(charge, fire, t);
        if (owner != null && t < fire + 2) {
            float cup = smooth(0, 8, t) * (1 - smooth(fire, fire + 2, t));
            corona(c, hand(c, owner, .55), .08F + .14F * cup + .1F * k, clock, f * cup, seed);
            if (t >= charge) {
                // Over the foe's head, not through it: the current leaps to the rails on an arc, in three jagged legs.
                Vec3 from = hand(c, owner, .6), to = breech.add(across.scale(hash(seed, 1) > .5F ? gap : -gap));
                Vec3 mid = from.lerp(to, .5);
                Vec3 apex = new Vec3(mid.x, Math.max(mid.y, a.origin().y + Math.max(.6F, a.scale()) + .9), mid.z);
                Vec3 last = from;
                for (int leg = 1; leg <= 3; leg++) {
                    float u = leg / 3F;
                    Vec3 next = from.scale((1 - u) * (1 - u)).add(apex.scale(2 * u * (1 - u))).add(to.scale(u * u));
                    fork(c, last, next, .05F + .05F * k, f * (.5F + .5F * k), seed + 7 + leg * 5, leg == 3 ? 1 : 0);
                    last = next;
                }
            }
        }
        // The rails lit along their length, and lightning laddering between them toward the muzzle.
        if (t >= charge && t < fire + 2) {
            float lit = f * (.25F + .75F * k) * (1 - smooth(fire, fire + 2, t));
            if (c.glow()) for (int s = -1; s <= 1; s += 2) {
                Vec3 off = across.scale(s * gap);
                c.line(breech.add(off), muzzle.add(off), .09F, BLUE, lit * .35F, lit * .5F);
                c.line(breech.add(off), muzzle.add(off), .025F, CORE, lit * .5F, lit * .7F);
            }
            int rungs = minimal() ? 2 : 3 + (int) (4 * k);
            for (int i = 0; i < rungs; i++) {
                float u = (i / (float) rungs + (t - charge) * (.06F + .14F * k)) % 1;
                Vec3 at = breech.add(along.scale(length * u));
                fork(c, at.add(across.scale(-gap)), at.add(across.scale(gap)), .035F + .03F * k, lit, seed + i * 17, 0);
            }
            flicker(c, breech.lerp(muzzle, .5), (float) length * .55F, .15F, minimal() ? 1 : 2 + (int) (3 * k), lit * .6F, seed + 90);
            corona(c, muzzle, .12F + .3F * k, clock, lit, seed + 5);
        }
        // The shot: a straight white channel from the muzzle through the foe to where it stops.
        if (t >= fire + 1 && t < land + 10) {
            float since = t - fire - 1, reach = smooth(0, land - fire - 1 + 1.5F, since), fade = f * (1 - smooth(land - fire, land - fire + 9, since));
            Vec3 tip = muzzle.lerp(far, Math.min(1, reach));
            if (c.glow()) {
                c.line(muzzle, tip, .45F * fade + .05F, BLUE, fade * .3F, fade * .3F);
                c.line(muzzle, tip, .16F * fade + .03F, ION, fade * .7F, fade * .7F);
                c.line(muzzle, tip, .06F, CORE, fade, fade);
            }
            braid(c, muzzle, tip, .22F, clock * 4, fade * .8F, (float) muzzle.distanceTo(tip) * .8F);
            braid(c, muzzle, tip, .22F, clock * 4 + PI, fade * .8F, (float) muzzle.distanceTo(tip) * .8F);
            // Rings of discharge thrown off along it, widening.
            double total = muzzle.distanceTo(far);
            for (double d = .6; d < total * Math.min(1, reach); d += 1.6) {
                float w = smooth(0, 8, since - (float) (d / total) * 2);
                ring(c, muzzle.add(along.scale(d)), along, .15F + .55F * w, .05F, clock + (float) d, TWO_PI, fade * (1 - w) * .9F);
            }
            if (c.glow() && since < 3) c.glow(muzzle, .7F, CORE, f * (1 - since / 3));
        }
        if (t >= land && t < land + 14) {
            float age = t - land;
            corona(c, aim, .4F + .35F * smooth(0, 4, age), clock, f * (1 - smooth(6, 14, age)), seed + 50);
            if (far.distanceToSqr(aim) > 1) corona(c, far, .25F, clock, f * (1 - smooth(4, 10, age)), seed + 60);
        }
    }

    /**
     * Synapse, the electrokinetic's half: current gathers in the cupped hands and the raised one; at the snap a bolt
     * leaps from the hand to the foe's head and runs down the nerves the telepath lit, head to hands and feet, every
     * line struck white; then the foe stands locked, its nerves crackling and flickering while the stun holds, sparks
     * running along them and jumping from its hands and feet. Origin the foe's feet, target the telepath's, scale the
     * foe's height, seed its id; the lines and beats are {@code Synapse}'s.
     */
    static void synapseBolt(Canvas c, Active a, float t) {
        if (c.solid()) return;
        Player owner = a.bound(c) instanceof Player p ? p : null;
        var foe = c.level.getEntity(a.seed());
        Vec3 feet = foe != null ? PowerCombos.feet(foe, c.partial) : a.origin();
        float h = Math.max(.6F, a.scale()), w = foe != null ? Math.max(.4F, PowerCombos.width(foe)) : .6F;
        float life = a.piece().ticks, f = fade(t, life, 1, 14), clock = c.time() * .44F;
        int land = com.jayptucker.heroesevolved.combo.Synapse.LAND, run = com.jayptucker.heroesevolved.combo.Synapse.RUN;
        int seed = (int) (c.tick() / 2) * 41 + 13;
        Vec3 head = feet.add(0, h * .86, 0);
        if (owner != null && t < land + 3) {
            float k = smooth(0, land - 2, t) * (1 - smooth(land, land + 3, t));
            corona(c, hand(c, owner, .55), .1F + .22F * k, clock, f * k, seed);
            if (t >= land - 3 && t < land) braid(c, hand(c, owner, .6), head, .12F, clock * 3, f * smooth(land - 3, land, t), 3);
        }
        if (t < land) return;
        float since = t - land;
        // The leap from the hand to the head.
        if (owner != null && since < 6) {
            float k = 1 - smooth(0, 6, since);
            fork(c, hand(c, owner, .6), head, .1F * k + .03F, f * k, seed + 3, 3);
        }
        // Down the nerves: struck white as the current reaches each line, then locked and crackling.
        float reach = since / run * 1.1F, locked = smooth(run, run + 4, since);
        for (int n = 0; n < com.jayptucker.heroesevolved.combo.Synapse.NERVES.length; n++) {
            float[] path = com.jayptucker.heroesevolved.combo.Synapse.NERVES[n];
            Vec3[] p = TelepathyArt.nerve(c, foe, feet, h, w, path);
            for (int i = 1; i < p.length; i++) {
                float d0 = com.jayptucker.heroesevolved.combo.Synapse.depth(path[i * 2 - 2], path[i * 2 - 1]),
                        d1 = com.jayptucker.heroesevolved.combo.Synapse.depth(path[i * 2], path[i * 2 + 1]);
                if (reach <= d0) break;
                float k = Math.min(1, (reach - d0) / Math.max(.01F, d1 - d0));
                Vec3 end = p[i - 1].lerp(p[i], k);
                // White as it is struck, then a flickering hold.
                float struck = 1 - smooth(d1 * run, d1 * run + 5, since);
                float flick = hash(seed, n * 7 + i) > .35F ? 1 : .35F;
                float alpha = f * Math.max(struck, (.45F + .4F * flick) * locked);
                fork(c, p[i - 1], end, .04F + .05F * struck, alpha, seed + n * 31 + i, 0);
                if (c.glow() && k < 1) c.glow(end, .16F, CORE, f);
            }
            // Sparks off the hands and feet while it is locked.
            if (locked > 0 && p.length == 4 && n >= 4 && n <= 7 && hash(seed, n + 50) > .55F) {
                Vec3 tip = p[p.length - 1], jump = tip.add((hash(seed, n + 60) - .5) * .5, (n >= 6 ? -.04 : -.35) - hash(seed, n + 70) * .2,
                        (hash(seed, n + 80) - .5) * .5);
                fork(c, tip, jump, .025F, f * locked * .8F, seed + n * 11, 0);
            }
        }
        if (since < 10) corona(c, head, .2F + .25F * smooth(0, 3, since), clock, f * (1 - smooth(4, 10, since)), seed + 5);
        if (c.glow() && since < 4) c.glow(feet.add(0, h * .55, 0), h * .5F * (1 - since / 4) + .2F, CORE, .6F * f * (1 - since / 4));
        flicker(c, feet.add(0, h * .5, 0), w * .7F, h * .45F, minimal() ? 1 : 3, f * locked * .5F, seed + 90);
    }
}

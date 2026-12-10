package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.combat.PowerCombos;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.electro.ElectroGeometry;
import com.jayptucker.heroesevolved.network.ClientArmPoseState;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static net.minecraft.util.Mth.*;

/** Indigo leaders, blue channels and pale return strokes. Every branch tapers away from its source. */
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
                Vec3 palm = owner == null ? at : hand(c, owner, .56 - .15 * smooth(0, 5, t));
                corona(c, palm, (.14F + .19F * smooth(0, 6, t)) * size, clock, alpha, seed);
            }
            case ELECTRO_ARC -> {
                if (owner != null && t < 4) at = hand(c, owner, .68);
                float travel = smooth(0, 2.6F, t);
                Vec3 front = at.lerp(end, travel);
                float returnStroke = .56F + .44F * sin(t * 2.25F) * sin(t * 2.25F);
                fork(c, at, front, .082F * size, alpha * returnStroke, seed, 3);
                if (c.glow()) c.glow(front, .25F * size, ION, .5F * alpha);
            }
            case ELECTRO_CURRENT -> {
                if (owner != null) at = hand(c, owner, .70);
                int channelSeed = owner == null ? seed : owner.getId() * 197 + (int) (clock * 1.5F);
                fork(c, at, end, .088F * size, alpha * .85F, channelSeed, 2);
                braid(c, at, end, .21F * size, clock * 2, .65F * alpha, 1.85F);
                if (c.glow()) {
                    Vec3 front = at.lerp(end, frac(clock * .83F));
                    c.glow(front, .30F * size, ION, .53F * alpha);
                    c.glow(end, .43F * size, BLUE, .44F * alpha);
                }
            }
            case ELECTRO_ORB -> {
                Vec3 center = at.add(end.subtract(at).scale(Math.min(3.5F, t)));
                corona(c, center, size, clock, alpha * .80F, 57);
                if (!minimal()) fork(c, center, center.subtract(end.subtract(at).scale(2.8)),
                        size * .12F, alpha * .48F, seed, 1);
            }
            case ELECTRO_PRIME -> {
                float pack = smooth(0, ElectroGeometry.ORB_PRIME, t);
                corona(c, at, size * (1.55F - pack * .42F), -clock * 2, alpha, seed);
                ring(c, at, UP, size * (2.4F - pack * 1.25F), .15F, clock, TWO_PI - .55F, alpha);
            }
            case ELECTRO_WARN -> warning(c, at, size, t, seed);
            case ELECTRO_STRIKE -> {
                float drop = smooth(0, 2, t);
                float flash = (1 - smooth(4, 19, t)) * (.52F + .48F * abs(sin(t * 1.78F)));
                fork(c, end, end.lerp(at, drop), .25F * size, flash, seed, 5);
                if (drop > .5F) pulse(c, at, 2.8F * size, Math.max(0, t - 1), alpha, seed, false);
            }
            case ELECTRO_PULSE -> pulse(c, at, size, t, alpha, seed, false);
            case ELECTRO_BLACKOUT -> pulse(c, at, size, t, alpha, seed, true);
            case ELECTRO_FIELD -> {
                if (owner != null && ClientArmPoseState.get(owner.getId()) != ArmPose.ELECTRO_COIL) return;
                float build = smooth(0, ElectroGeometry.SURGE_TICKS, t);
                Vec3 floor = at.add(0, .035, 0);
                if (owner != null) floor = new Vec3(feet.x, Math.min(feet.y, at.y) + .035, feet.z);
                for (int i = 0; i < 6; i++)
                    ring(c, floor, UP, size, .075F, i * TWO_PI / 6 - clock * .32F,
                            .37F + .40F * build, alpha * (.36F + .38F * build));
            }
            case ELECTRO_RIDE -> {
                float move = smooth(0, 3.5F, t);
                Vec3 head = at.lerp(end, move).add(0, .72, 0);
                Vec3 tail = at.lerp(end, smooth(2, 11, t) * .95F).add(0, .48, 0);
                fork(c, tail, head, .14F * size, alpha, seed, 4);
                braid(c, tail, head, .24F, -clock * 2, alpha * .72F, 2.5F);
                if (c.glow()) c.glow(head, 1.15F * size, ION, alpha * .59F);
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
                boolean gathering = a.piece() == Piece.ELECTRO_COIL;
                Vec3 center = ElectroGeometry.chest(feet);
                if (gathering) corona(c, center.add(0, .02, 0), .24F + size * .22F, clock * 1.6F, alpha, 19);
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
                if (owner != null) end = ElectroGeometry.chest(feet);
                Vec3 runner = at.lerp(end, smooth(0, 6, t));
                fork(c, at, runner, .049F + size * .04F, alpha, seed, 1);
                if (c.glow()) c.glow(runner, .43F, ION, alpha * .62F);
            }
            case ELECTRO_SCREEN -> {
                Vec3 floor = at.add(0, .045, 0);
                float open = smooth(0, 8, t);
                float radius = size * (.35F + .65F * open);
                ring(c, floor, UP, radius, .081F, 0, TWO_PI, alpha * .8F);
                int struts = minimal() ? 4 : 8;
                for (int i = 0; i < struts; i++) {
                    float angle = i * TWO_PI / struts + clock * .24F;
                    Vec3 root = floor.add(cos(angle) * radius, 0, sin(angle) * radius);
                    Vec3 shoulder = floor.lerp(root, .80).add(0, size * .29 + .55, 0);
                    fork(c, root, shoulder, .063F, alpha * (.55F + .25F * sin(clock + i)), seed + i * 37, 1);
                }
                ring(c, floor.add(0, size * .29 + .55, 0), UP, radius * .8F, .063F,
                        clock * .19F, TWO_PI - .68F, alpha * .58F);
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
                    fork(c, tip, tip.lerp(out, smooth(0, 3, t)), .07F, alpha * flash, seed + i * 41, 1);
                }
                if (c.glow()) c.glow(tip, 1.3F * flash + .2F, CORE, alpha * flash);
                pulse(c, at, 7 * size, t - 2, alpha, seed, false);
            }
            case ELECTRO_ANCHOR -> anchor(c, at, clock, fade(t, a.piece().ticks, 2, 2), seed);
            case ELECTRO_WIRE -> wire(c, at, end, clock, fade(t, a.piece().ticks, 2, 2), seed);
            case ELECTRO_DEVICE -> device(c, at, t, a.piece().ticks, size >= 1.5F);
            case ELECTRO_JAM -> jam(c, a.bound(c), t, a.piece().ticks, clock, seed);
            case ELECTRO_HAUL -> {
                // Counterweight: the line runs from the reaching hand to the anchor, current flowing out along it.
                if (owner == null) break;
                taut(c, hand(c, owner, .74), at, fade(t, a.piece().ticks, 2, 2), clock, seed);
                corona(c, at, .13F, clock, fade(t, a.piece().ticks, 2, 2), seed);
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
                // The palm goes into the floor: a bolt down through it, a scorch star, then the ring runs out.
                Vec3 forward = flat(end.subtract(at)), palm = at.add(forward.scale(.62)).add(0, .06, 0);
                float jolt = alpha * (1 - smooth(2, 6, t));
                fork(c, palm.add(0, 1.05, 0), palm, .085F, jolt, seed, 2);
                float flare = .6F * (1 - smooth(0, 6, t)) + .12F;
                if (c.glow()) c.glow(palm.add(0, flare, 0), flare, CORE, jolt);
                scorch(c, palm, .55F + .35F * smooth(0, 4, t), alpha * .8F, seed);
                pulse(c, at, size, t - 1, alpha, seed, false);
            }
            case ELECTRO_ARC_STEP -> arcStep(c, owner, at, end, size > 1.5F, t, alpha, clock, seed);
            case ELECTRO_DECOY -> decoy(c, at, end, size, t, alpha, clock, seed);
            case ELECTRO_GROUND_OUT -> {
                // A blow passes through a flash: the current snaps in round the body and runs up into the rear fist.
                Vec3 body = owner == null ? at : feet;
                float snap = 1 - smooth(0, 5, t);
                corona(c, ElectroGeometry.chest(body), .38F + .75F * snap, -clock * 2.4F, alpha * (.55F + .45F * snap), seed);
                Vec3 fist = owner == null ? body.add(0, 1.375, 0) : fist(c, owner, true, .66);
                int legs = minimal() ? 2 : 4;
                for (int i = 0; i < legs; i++) {
                    float angle = i * TWO_PI / legs + hash(seed, i) * .8F;
                    Vec3 root = body.add(cos(angle) * .55, .05, sin(angle) * .55);
                    fork(c, root, root.lerp(fist, smooth(0, 4, t)), .045F, alpha * .8F, seed + i * 23, 1);
                }
                ring(c, body.add(0, .05, 0), UP, .4F + 1.7F * smooth(0, 9, t), .07F, 0, TWO_PI, alpha * (1 - smooth(5, 14, t)));
            }
            case ELECTRO_LOADED -> {
                if (owner == null) return;
                float live = fade(t, a.piece().ticks, 1.5F, 1.5F);
                Vec3 fist = fist(c, owner, true, .66);
                corona(c, fist, .15F + .03F * sin(clock * 3), clock * 2.2F, live * .9F, seed);
                if (!minimal()) braid(c, fist.add(0, -.25, 0), fist.add(0, .25, 0), .2F, clock * 3, live * .7F, 2.2F);
            }
            default -> { }
        }
    }

    // ------------------------------------------------------------------
    // The lightning style
    // ------------------------------------------------------------------

    /**
     * A spark from the fist: a flash at the knuckles, a leader that races to its end in SPARK_FLIGHT ticks and keeps
     * flickering with return strokes, a burst of side-forks where it lands, or a fizzle into three dying branches when
     * it found nothing. A chained spark (Ground Out) is thicker and has a braid of ions wound round it.
     */
    private static void spark(Canvas c, Player owner, Vec3 at, Vec3 end, float size, float t, float alpha, float clock, int seed) {
        boolean chained = size >= ElectroGeometry.CHAINED;
        if (chained) size -= ElectroGeometry.CHAINED;
        boolean hit = size > .85F;
        if (owner != null && t < 4) at = fist(c, owner, ClientArmPoseState.get(owner.getId()) != ArmPose.ELECTRO_JAB, .66);
        Vec3 path = end.subtract(at);
        if (path.lengthSqr() < .01) return;
        float k = chained ? 1.6F : 1;
        float travel = smooth(0, ElectroGeometry.SPARK_FLIGHT, t);
        Vec3 front = at.lerp(end, travel);
        float returnStroke = t < ElectroGeometry.SPARK_FLIGHT ? 1 : .5F + .5F * abs(sin(t * 2.6F));
        float body = alpha * returnStroke * (1 - smooth(3, 8.5F, t));
        corona(c, at, (.13F + .1F * (1 - smooth(0, 3, t))) * k, clock * 2, alpha * (1 - smooth(1, 4, t)), seed);
        fork(c, at, front, .062F * k, body, seed + (int) (t / 2), chained ? 4 : 2);
        if (chained) braid(c, at, front, .17F, clock * 2.5F, body * .8F, 2.4F);
        if (t < ElectroGeometry.SPARK_FLIGHT) return;
        float land = alpha * (1 - smooth(ElectroGeometry.SPARK_FLIGHT + .5F, 8, t));
        Vec3 aim = path.normalize(), right = side(aim), up = aim.cross(right);
        if (hit) {
            // The bolt hits a body: a ring flung back toward the fist, short forks crawling over the target.
            float open = smooth(ElectroGeometry.SPARK_FLIGHT, ElectroGeometry.SPARK_FLIGHT + 4, t);
            ring(c, end.subtract(aim.scale(.25)), aim, (.2F + .6F * open) * k, .05F, clock, TWO_PI, land * (1 - open * .6F));
            int legs = minimal() ? 2 : 4;
            for (int i = 0; i < legs; i++) {
                float angle = i * TWO_PI / legs + hash(seed, i + 70) * 1.3F;
                Vec3 out = right.scale(cos(angle)).add(up.scale(sin(angle))).scale(.55 + .3 * hash(seed, i + 80));
                fork(c, end, end.add(out).add(aim.scale(-.15)), .035F * k, land, seed + i * 13 + (int) t, 1);
            }
            if (c.glow()) c.glow(end, .5F * k, ION, land * .7F);
        } else {
            // Nothing to ground it: the leader splits and dies in the air.
            for (int i = 0; i < 3; i++) {
                float angle = i * TWO_PI / 3 + hash(seed, i + 90);
                Vec3 out = aim.scale(.45).add(right.scale(cos(angle) * .4)).add(up.scale(sin(angle) * .4));
                fork(c, end, end.add(out.scale(smooth(ElectroGeometry.SPARK_FLIGHT, 5, t))), .03F, land * .8F, seed + i * 17, 0);
            }
        }
    }

    /**
     * Thunderclap: the palms swing in and meet, a white flash and a ring blown off the hands, then a fan of forks opens
     * across the cone and a jagged leading edge races out to its reach. Static crawls along two of the fan's lines as
     * it fades.
     */
    private static void clap(Canvas c, Player owner, Vec3 at, Vec3 end, float reach, float t, float alpha, float clock, int seed) {
        Vec3 forward = flat(end.subtract(at)), right = new Vec3(-forward.z, 0, forward.x);
        if (owner != null && t < 3) at = ElectroGeometry.clap(owner, c.partial, forward);
        float meet = smooth(0, 2, t);
        if (t < 2.5F) for (int s : new int[]{-1, 1})
            corona(c, at.add(right.scale(s * .38 * (1 - meet))), .12F + .06F * meet, clock * 2 * s, alpha, seed + s);
        float flash = 1 - smooth(2, 7, t);
        if (c.glow() && t >= 1.6F) {
            c.glow(at, 1.25F * flash + .15F, CORE, alpha * flash);
            c.glow(at, 2.4F * flash, BLUE, alpha * flash * .45F);
        }
        if (t >= 2) {
            float blow = smooth(2, 6, t);
            ring(c, at.add(forward.scale(.2 * blow)), forward, .25F + 1.1F * blow, .06F, clock, TWO_PI, alpha * (1 - blow * .7F));
        }
        float open = smooth(2, 2 + ElectroGeometry.CLAP_OPEN, t);
        if (open <= 0) return;
        float half = (float) Math.toRadians(ElectroGeometry.CLAP_HALF_ANGLE), fanAlpha = alpha * (1 - smooth(8, 14, t));
        int forks = minimal() ? 3 : 7;
        for (int i = 0; i < forks; i++) {
            float u = i / (forks - 1F), angle = -half + 2 * half * u + (hash(seed, i) - .5F) * .14F;
            Vec3 dir = forward.scale(cos(angle)).add(right.scale(sin(angle)));
            float length = reach * (.78F + .22F * hash(seed, i + 30)) * (1 - (1 - open) * (1 - open));
            Vec3 tip = at.add(dir.scale(length)).add(0, (hash(seed, i + 50) - .55F) * .7F, 0);
            fork(c, at, tip, .058F, fanAlpha * (.65F + .35F * sin(PI * u)), seed + i * 29 + (int) (t / 2), 1);
        }
        // The fan's leading edge: one jagged arc at its reach.
        int n = minimal() ? 7 : 13;
        Vec3[] edge = new Vec3[n];
        float r = reach * (1 - (1 - open) * (1 - open));
        for (int i = 0; i < n; i++) {
            float angle = -half + 2 * half * i / (n - 1F);
            float jag = (hash(seed + (int) (t / 2), i + 110) - .5F) * .35F;
            edge[i] = at.add(forward.scale(cos(angle) * (r + jag))).add(right.scale(sin(angle) * (r + jag)))
                    .add(0, (hash(seed, i + 130) - .5F) * .25F, 0);
        }
        stroke(c, edge, .05F, fanAlpha * .85F);
        if (t > 6 && !minimal()) for (int i = 0; i < 2; i++) {
            float angle = (hash(seed, i + 150) * 2 - 1) * half;
            Vec3 dir = forward.scale(cos(angle)).add(right.scale(sin(angle)));
            braid(c, at.add(dir.scale(.6)), at.add(dir.scale(reach * .85)), .14F, clock * 2 + i, fanAlpha * .6F, 3);
        }
    }

    /**
     * Arc Step: where the fighter stood, a full-sized charged electrical facade hangs for a moment; a bolt joins it to
     * the body as it flashes away, flickering, and a ground ring pops at each end. A Flashback leaves its facade to
     * {@link #decoy} instead.
     */
    private static void arcStep(Canvas c, Player owner, Vec3 at, Vec3 end, boolean flashback, float t, float alpha,
                                float clock, int seed) {
        Vec3 path = end.subtract(at);
        if (path.lengthSqr() < .01) return;
        Vec3 body = owner != null ? owner.getPosition(c.partial) : at.lerp(end, smooth(0, 3, t));
        // ElectricalAfterimages draws the frozen, charged body at the departure point.
        float bolt = alpha * (t < 3 ? 1 : (.45F + .55F * abs(sin(t * 2.3F))) * (1 - smooth(4, 11, t)));
        Vec3 tail = at.add(0, .9, 0), head = (t < 4 ? body : end).add(0, .9, 0);
        fork(c, tail, head, .075F, bolt, seed + (int) (t / 2), 3);
        braid(c, tail, head, .22F, -clock * 2, bolt * .55F, 2);
        if (t < 4 && owner != null) corona(c, ElectroGeometry.chest(body), .32F, clock * 2.5F, alpha * (1 - smooth(2, 4, t)), seed);
        pulse(c, at, 1.2F, t, alpha * .8F, seed, false);
        pulse(c, end, 1F, t - 3, alpha * .65F, seed + 5, false);
    }

    /**
     * A Flashback's static: the electrical facade stays where the fighter stood and crackles harder as its fuse burns, a
     * ring on the ground closes toward it like a strike's warning, and at the end it bursts in a pulse and a bolt.
     */
    private static void decoy(Canvas c, Vec3 at, Vec3 end, float radius, float t, float alpha, float clock, int seed) {
        float fuse = ElectroGeometry.FLASHBACK_FUSE, build = smooth(0, fuse, t);
        if (t < fuse) {
            float crackle = alpha * (.55F + .45F * build) * (.7F + .3F * abs(sin(t * 3.1F)));
            corona(c, ElectroGeometry.chest(at), .5F - .3F * build, -clock * (1.5F + 2 * build), crackle * .8F, seed);
            Vec3 floor = at.add(0, .05, 0);
            ring(c, floor, UP, radius, .06F, 0, TWO_PI, alpha * (.4F + .5F * build));
            ring(c, floor, UP, radius * (1 - .85F * build), .1F, -t * .2F, TWO_PI - .6F, alpha * .7F);
            return;
        }
        float after = t - fuse;
        fork(c, at.add(0, .1, 0), at.add(0, 2.6 * smooth(0, 1.5F, after), 0), .1F, alpha * (1 - smooth(2, 8, after)), seed, 3);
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

    private static void warning(Canvas c, Vec3 at, float radius, float t, int seed) {
        float build = smooth(0, ElectroGeometry.STRIKE_DELAY - 1, t);
        float alpha = smooth(0, 2, t) * (.55F + .40F * build);
        Vec3 floor = at.add(0, .045, 0);
        ring(c, floor, UP, radius, .085F, 0, TWO_PI, alpha);
        ring(c, floor, UP, radius * (1 - .80F * build), .14F, -t * .19F, TWO_PI - .7F, alpha * .72F);
        int leaders = minimal() ? 3 : 7;
        for (int i = 0; i < leaders; i++) {
            float angle = i * TWO_PI / leaders + t * .026F;
            Vec3 root = floor.add(cos(angle) * radius * .79, 0, sin(angle) * radius * .79);
            Vec3 tip = root.lerp(floor, .30 + build * .47).add(0, .18 + 2.05 * build, 0);
            fork(c, root, tip, .042F + .025F * build, alpha * (.35F + .5F * build), seed + i * 17, 1);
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

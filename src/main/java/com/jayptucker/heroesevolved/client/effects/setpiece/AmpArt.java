package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.amplify.AmpGeometry;
import com.jayptucker.heroesevolved.amplify.AmpService;
import com.jayptucker.heroesevolved.client.ClientAmp;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.combo.Overclock;
import com.jayptucker.heroesevolved.combo.WarHorn;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.Map;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static net.minecraft.util.Mth.*;

/**
 * Power Amplification's red lightning (Ando Masahashi's): every piece is drawn from one forked bolt, a crackle that
 * climbs a body, a ring and a ball, in one palette. Red drawn additively washes out to pink in daylight, so a stroke's
 * body is drawn in the SOFT pass (normal blending, so it stays red at noon) and only its hot rim and pale core glow.
 *
 * <p>Palette: shadow {@code 2A0A10}, deep {@code 8E1424}, red {@code E0263A}, hot {@code FF6A5A}, core {@code FFE6DE}.</p>
 */
final class AmpArt {
    private static final float[] SHADOW = rgb(0x2A0A10), DEEP = rgb(0x8E1424), RED = rgb(0xE0263A), HOT = rgb(0xFF6A5A),
            CORE = rgb(0xFFE6DE), BLUE = rgb(0x5588FF), ICE = rgb(0xBFEFFF);
    private static final Vec3 UP = new Vec3(0, 1, 0);

    private AmpArt() {}

    static void draw(Canvas c, Active a, float t) {
        switch (a.piece()) {
            case AMP_ZAP -> zap(c, a, t);
            case AMP_SURGE -> surge(c, a, t);
            case AMP_OVERCHARGE -> overcharge(c, a, t);
            case AMP_BOLT -> bolt(c, a, t);
            case AMP_BEAM -> beam(c, a, t);
            case AMP_BURST, AMP_AWAKEN -> burst(c, a, t);
            case AMP_SHOCK -> shock(c, a, t);
            case AMP_JUMP -> jump(c, a, t);
            case AMP_GATHER -> gather(c, a, t);
            case AMP_WAVE -> wave(c, a, t);
            case AMP_THREAD -> thread(c, a, t);
            case AMP_BURNOUT -> burnout(c, a, t);
            case AMP_WILD -> wild(c, a, t);
            case AMP_DOOR -> door(c, a, t);
            case AMP_DOME -> dome(c, a, t);
            case AMP_STORM -> storm(c, a, t);
            case AMP_BACKLASH -> backlash(c, a, t);
            default -> {}
        }
    }

    // ------------------------------------------------------------------
    // Pieces
    // ------------------------------------------------------------------

    /** A zap from the hand to an ally (or anything near): a short fork that flickers and fades. */
    private static void zap(Canvas c, Active a, float t) {
        float alpha = fade(t, a.piece().ticks, 0, 6) * clamp(a.scale(), .3F, 1.6F);
        Vec3 from = handOf(c, a, a.origin());
        Vec3 to = entityCenter(c, a.seed(), a.target());
        int seed = a.seed() * 31 + (int) (c.time() * 2);
        fork(c, from, to, .05F * clamp(a.scale(), .4F, 1.8F), alpha, seed, 2);
        if (c.glow()) c.glow(to, .25F + .2F * a.scale(), HOT, alpha * .5F);
    }

    /**
     * A Surge taking hold: a ring flashes at the feet. The body itself wears the red field from then on
     * ({@code client/SuperchargeField}, the charged creeper's swirl in red), not sparks.
     */
    private static void surge(Canvas c, Active a, float t) {
        Entity body = a.bound(c);
        Vec3 feet = a.at(c);
        float width = body != null ? body.getBbWidth() : .6F, alpha = fade(t, a.piece().ticks, 0, 8);
        if (t < 10) ring(c, feet.add(0, .05, 0), UP, width * (.6F + t * .12F), .06F, alpha * (1 - t / 10F));
    }

    /**
     * An Overcharge: a ring at the feet that tightens as its six seconds run out, the time an ally has before the backlash.
     * The body's field glows brighter and swirls faster meanwhile ({@code client/SuperchargeField}).
     */
    private static void overcharge(Canvas c, Active a, float t) {
        Entity body = a.bound(c);
        if (body == null) return;
        Vec3 feet = a.at(c);
        float life = a.piece().ticks, k = clamp(t / life, 0, 1);
        float alpha = fade(t, life, 3, 6), width = body.getBbWidth();
        float r = width * (1.5F - .7F * k) + .2F;
        ring(c, feet.add(0, .04, 0), UP, r, .05F, alpha * .8F);
    }

    /** A bolt thrown from the hand: one thick fork with a flash where it lands. */
    private static void bolt(Canvas c, Active a, float t) {
        float alpha = fade(t, a.piece().ticks, 0, 5);
        Vec3 from = handOf(c, a, a.origin());
        float w = .07F * clamp(a.scale(), .8F, 2.4F);
        fork(c, from, a.target(), w, alpha, a.seed() + (int) (t * .7F), 3);
        if (c.glow()) {
            c.glow(a.target(), .5F + .25F * a.scale(), HOT, alpha * .7F);
            c.glow(from, .25F, CORE, alpha * .6F);
        }
    }

    /** The beam: both hands forward, a straight crimson channel with a fork winding round it. */
    private static void beam(Canvas c, Active a, float t) {
        float alpha = fade(t, a.piece().ticks, 0, 5);
        Vec3 from = handOf(c, a, a.origin()), to = a.target();
        float w = .12F * clamp(a.scale(), .8F, 3.2F);
        Vec3[] line = {from, from.lerp(to, .5), to};
        if (c.soft()) {
            c.ribbon(line, w * 2.8F, DEEP, alpha * .55F, alpha * .35F);
            c.ribbon(line, w * 1.6F, RED, alpha * .8F, alpha * .6F);
        }
        if (c.glow()) {
            c.ribbon(line, w * 1.1F, HOT, alpha * .7F, alpha * .5F);
            c.ribbon(line, w * .35F, CORE, alpha, alpha * .8F);
            c.glow(to, .6F + w * 2, HOT, alpha * .6F);
        }
        fork(c, from, to, w * .35F, alpha * .8F, a.seed() + (int) (c.time() * 2), 4);
    }

    /** A burst round a body: forks thrown out in every direction and a ring racing over the ground. */
    private static void burst(Canvas c, Active a, float t) {
        Vec3 at = a.at(c).add(0, 1, 0);
        float life = a.piece().ticks, k = 1 - (1 - clamp(t / 6F, 0, 1)) * (1 - clamp(t / 6F, 0, 1)) * (1 - clamp(t / 6F, 0, 1));
        float alpha = fade(t, life, 0, life * .6F);
        float r = a.scale() * k;
        int arms = minimal() ? 6 : 12;
        for (int i = 0; i < arms; i++) {
            float yaw = TWO_PI * hash(a.seed(), i), pitch = (hash(a.seed(), i + 40) - .3F) * 1.2F;
            Vec3 dir = new Vec3(cos(yaw) * cos(pitch), sin(pitch), sin(yaw) * cos(pitch));
            fork(c, at, at.add(dir.scale(r)), .05F, alpha, a.seed() + i * 13, 1);
        }
        ring(c, a.at(c).add(0, .05, 0), UP, r, .12F, alpha);
        if (c.glow()) c.glow(at, .8F + r * .25F, HOT, alpha * (1 - k) * .9F);
    }

    /** Shock Therapy's jolt: two short forks into the temples and a ring round the head. */
    private static void shock(Canvas c, Active a, float t) {
        Entity body = a.bound(c);
        if (body == null) return;
        float alpha = fade(t, a.piece().ticks, 0, 7);
        Vec3 head = body.getEyePosition(c.partial);
        Vec3 side = Vec3.directionFromRotation(0, body.getViewYRot(c.partial) + 90).scale(.32);
        int seed = a.seed() + (int) (c.time() * 3);
        fork(c, head.add(side.scale(2.2)), head.add(side), .03F, alpha, seed, 0);
        fork(c, head.subtract(side.scale(2.2)), head.subtract(side), .03F, alpha, seed + 5, 0);
        ring(c, head.add(0, .15, 0), UP, .45F + t * .02F, .04F, alpha);
        if (c.glow()) c.glow(head, .4F, CORE, alpha * .5F * (1 - t / 14F));
    }

    /** Jumpstart: a fork into a block, and lit edges crackling round it. */
    private static void jump(Canvas c, Active a, float t) {
        float alpha = fade(t, a.piece().ticks, 0, 8) * clamp(a.scale(), .5F, 1.6F);
        Vec3 from = handOf(c, a, a.origin()), at = a.target();
        if (t < 6) fork(c, from, at, .05F, alpha, a.seed() + (int) t, 2);
        float e = .52F;
        int seed = a.seed() + (int) (c.time() * 2);
        for (int i = 0; i < 4; i++) {
            float ang = i * HALF_PI;
            Vec3 corner = at.add(cos(ang) * e, -e + 2 * e * hash(seed, i), sin(ang) * e);
            Vec3 next = at.add(cos(ang + HALF_PI) * e, -e + 2 * e * hash(seed, i + 9), sin(ang + HALF_PI) * e);
            fork(c, corner, next, .025F, alpha * .8F, seed + i, 0);
        }
        if (c.glow()) c.glow(at, .7F, HOT, alpha * .5F);
    }

    /** A Thousand Times gathering (or a Lightning Cannon): sparks drawn in from round the body to the raised hands. */
    private static void gather(Canvas c, Active a, float t) {
        Entity body = a.bound(c);
        if (body == null) return;
        float life = a.piece().ticks, k = clamp(t / life, 0, 1), alpha = fade(t, life, 4, 4);
        boolean cannon = a.scale() < 4;
        Vec3 focus = cannon && body instanceof Player p ? AmpGeometry.ball(p, c.partial).add(p.getViewVector(c.partial).scale(.3))
                : body.getPosition(c.partial).add(0, body.getBbHeight() + .6, 0);
        int sparks = minimal() ? 5 : 10;
        float reach = (cannon ? 2.2F : a.scale() * .45F) * (1 - k * .7F);
        for (int i = 0; i < sparks; i++) {
            float ang = TWO_PI * hash(a.seed(), i) + c.time() * .2F;
            float y = (hash(a.seed(), i + 20) - .4F) * 2;
            Vec3 from = focus.add(cos(ang) * reach, y * (1 - k), sin(ang) * reach);
            fork(c, from, focus, .03F, alpha * (.5F + .5F * k), a.seed() + i * 11 + (int) (c.time() * 3), 0);
        }
        if (c.glow()) {
            c.glow(focus, .2F + .5F * k, HOT, alpha * .8F);
            c.glow(focus, .1F + .25F * k, CORE, alpha);
        }
        if (c.soft()) c.sphere(focus, .1F + .22F * k, RED, alpha * .6F);
    }

    /** The release: a ring racing out over the ground with forks standing up from it. */
    private static void wave(Canvas c, Active a, float t) {
        float life = a.piece().ticks, k = 1 - (1 - clamp(t / life, 0, 1)) * (1 - clamp(t / life, 0, 1));
        float alpha = fade(t, life, 0, life * .5F);
        Vec3 at = a.at(c).add(0, .08, 0);
        float r = a.scale() * k;
        boolean cold = a.seed() == 2;
        ring(c, at, UP, r, .18F, alpha);
        if (cold && c.glow()) c.ring(at, UP, r * .96F, .12F, 0, TWO_PI, ICE, alpha * .6F);
        int arms = minimal() ? 6 : 14;
        for (int i = 0; i < arms; i++) {
            float ang = i * TWO_PI / arms + hash(a.seed(), i);
            Vec3 foot = at.add(cos(ang) * r, 0, sin(ang) * r);
            fork(c, foot, foot.add(0, .6F + 1.2F * hash(a.seed(), i + 30) * (1 - k), 0), .035F, alpha * .8F, a.seed() + i * 7 + (int) t, 0);
        }
    }

    /** The Partner thread: a thin red line from the hand to the partner. */
    private static void thread(Canvas c, Active a, float t) {
        float alpha = fade(t, a.piece().ticks, 2, 4);
        Vec3 from = handOf(c, a, a.origin()), to = entityCenter(c, a.seed(), a.target());
        if (c.soft()) c.line(from, to, .03F, RED, alpha * .8F, alpha * .8F);
        if (c.glow()) c.line(from, to, .012F, CORE, alpha, alpha);
    }

    /** Burnout or an overload: a cage of crackle round the body over a dark core. */
    private static void burnout(Canvas c, Active a, float t) {
        Entity body = a.bound(c);
        if (body == null) return;
        Vec3 feet = a.at(c);
        float alpha = fade(t, a.piece().ticks, 0, 8), h = a.scale(), w = body.getBbWidth() * .7F;
        if (c.soft()) c.sphere(feet.add(0, h * .55F, 0), Math.max(w, h * .35F), SHADOW, alpha * .25F);
        for (int i = 0; i < 6; i++) {
            float ang = i * TWO_PI / 6 + c.time() * .3F;
            Vec3 low = feet.add(cos(ang) * w, 0, sin(ang) * w), high = feet.add(cos(ang + 1) * w, h, sin(ang + 1) * w);
            fork(c, low, high, .03F, alpha, a.seed() + i * 5 + (int) (c.time() * 3), 0);
        }
    }

    /** A misfire: forks thrown out of the body in every direction at once. */
    private static void wild(Canvas c, Active a, float t) {
        Entity body = a.bound(c);
        Vec3 center = body != null ? body.getBoundingBox().getCenter() : a.origin();
        float alpha = fade(t, a.piece().ticks, 0, 8), r = 1.2F + t * .2F;
        for (int i = 0; i < (minimal() ? 4 : 9); i++) {
            float yaw = TWO_PI * hash(a.seed() + (int) t / 3, i), pitch = (hash(a.seed(), i + 9) - .5F) * 2;
            Vec3 dir = new Vec3(cos(yaw) * cos(pitch), sin(pitch), sin(yaw) * cos(pitch));
            fork(c, center, center.add(dir.scale(r)), .04F, alpha, a.seed() + i * 17 + (int) t, 1);
        }
        if (c.glow()) c.glow(center, .9F, HOT, alpha * .6F);
    }

    /** Doorbuster: a thick bolt into the door and a blast where it was. */
    private static void door(Canvas c, Active a, float t) {
        float alpha = fade(t, a.piece().ticks, 0, 8);
        if (t < 5) fork(c, handOf(c, a, a.origin()), a.target(), .08F, alpha, a.seed() + (int) t, 3);
        float r = 1.4F * smooth(0, 1, t / 5F);
        for (int i = 0; i < 8; i++) {
            float ang = i * TWO_PI / 8;
            fork(c, a.target(), a.target().add(cos(ang) * r, (hash(a.seed(), i) - .5F) * r, sin(ang) * r), .04F, alpha * .8F, a.seed() + i, 0);
        }
        if (c.glow()) c.glow(a.target(), 1.1F, HOT, alpha * .6F);
    }

    /** A dome friends shelter under (an overcharged force field, or a ghost party round a phaser). */
    private static void dome(Canvas c, Active a, float t) {
        float alpha = fade(t, a.piece().ticks, 2, 2);
        Vec3 at = a.entity() >= 0 ? a.at(c) : a.origin();
        float r = a.scale();
        if (c.soft()) c.shell(at, r, r * .8F, r, HALF_PI, RED, alpha * .16F, .4F, hexes(9, .1F, .3F), c.time() * .01F);
        ring(c, at.add(0, .06, 0), UP, r, .08F, alpha * .9F);
        if (c.glow()) c.ring(at.add(0, r * .4F, 0), UP, r * .92F, .03F, 0, TWO_PI, HOT, alpha * .4F);
    }

    /** A storm bolt from the sky, red and blue braided. */
    private static void storm(Canvas c, Active a, float t) {
        float alpha = fade(t, a.piece().ticks, 0, 5);
        fork(c, a.origin(), a.target(), .09F * a.scale(), alpha, a.seed() + (int) t, 4);
        if (c.glow()) {
            Vec3[] blue = {a.origin().add(.25, 0, 0), a.origin().lerp(a.target(), .5).add(-.3, 0, .2), a.target()};
            c.ribbon(blue, .05F, BLUE, alpha * .7F, alpha * .5F);
            c.glow(a.target(), 1.2F, HOT, alpha * .7F);
        }
        ring(c, a.target().add(0, .05, 0), UP, .6F + t * .2F, .08F, alpha);
    }

    /** A backlash: a ring that collapses into the body, and dark sparks. */
    private static void backlash(Canvas c, Active a, float t) {
        Entity body = a.bound(c);
        if (body == null) return;
        Vec3 feet = a.at(c);
        float life = a.piece().ticks, k = clamp(t / life, 0, 1), alpha = fade(t, life, 0, 6);
        float r = body.getBbWidth() * (1.8F - 1.4F * k);
        ring(c, feet.add(0, a.scale() * .5F, 0), UP, r, .06F, alpha);
        if (c.soft()) c.ring(feet.add(0, a.scale() * .5F, 0), UP, r, .14F, 0, TWO_PI, SHADOW, alpha * .5F);
    }

    // ------------------------------------------------------------------
    // Live: charging hands and sparking hands (a supercharged body's field is a render layer, client/SuperchargeField)
    // ------------------------------------------------------------------

    static boolean live() { return !ClientAmp.states().isEmpty() || !ClientAmp.charged().isEmpty(); }

    static void drawLive(Canvas c) {
        if (c.level == null) return;
        Minecraft mc = Minecraft.getInstance();
        double now = c.now();
        for (Map.Entry<Integer, ClientAmp.Charged> e : ClientAmp.charged().entrySet()) {
            Entity body = c.level.getEntity(e.getKey());
            if (body == null || body.isInvisible() || body == mc.getCameraEntity() && firstPerson()) continue;
            ClientAmp.Charged charged = e.getValue();
            boolean over = charged.level() >= 2;
            // Eased in from the start; a Surge fades out over its last 12 ticks (an Overcharge hands back to a Surge).
            float strength = clamp((float) (now - charged.start()) / 8, 0, 1) * (over ? 1 : clamp((float) (charged.until() - now) / 12, 0, 1));
            if (strength > .01F) crackle(c, body, over, strength, e.getKey());
        }
        for (Map.Entry<Integer, ClientAmp.State> e : ClientAmp.states().entrySet()) {
            if (!(c.level.getEntity(e.getKey()) instanceof Player p)) continue;
            ClientAmp.State s = e.getValue();
            boolean self = p == mc.player && firstPerson();
            if (s.chargingSince() >= 0) {
                float age = c.level.getGameTime() - s.chargingSince() + c.partial;
                float r = AmpGeometry.BALL_RADIUS * clamp(.25F + age / AmpGeometry.BALL_TICKS, .25F, 1) * (.6F + .4F * s.charge() / 100F);
                Vec3 ball = self ? firstPersonBall(c, p) : AmpGeometry.ball(p, c.partial);
                if (c.soft()) c.sphere(ball, r, RED, .75F);
                if (c.glow()) { c.glow(ball, r * 2.2F, HOT, .7F); c.glow(ball, r * .9F, CORE, .8F); }
                ballSparks(c, ball, r, 1, p.getId() + (int) (c.time() * 3));
            }
            if (self) continue;
            if ((s.flags() & (AmpService.SPARKING | AmpService.SHOWING)) != 0) {
                Vec3 hand = AmpGeometry.hand(p, c.partial);
                boolean show = (s.flags() & AmpService.SHOWING) != 0;
                int seed = p.getId() * 13 + (int) (c.time() * (show ? 3 : 1.5F));
                for (int i = 0; i < (show ? 3 : 2); i++) {
                    int k = seed * 5 + i * 41;
                    if (!show && hash(k, 1) < .4F) continue;
                    // Any way out of the hand, not just up and to one side.
                    Vec3 dir = new Vec3(hash(k, 2) - .5, hash(k, 3) - .5, hash(k, 4) - .5);
                    if (dir.lengthSqr() < 1e-3) continue;
                    fork(c, hand, hand.add(dir.normalize().scale(.22 + .3 * hash(k, 5))), .02F, show ? .9F : .6F, k, 0, 2.5F);
                }
                if (show) {
                    // Showing it off: the charge arcs from palm to palm.
                    Vec3 other = com.jayptucker.heroesevolved.motion.BodyAnchors.mainShoulder(p, c.partial, false)
                            .add(p.getViewVector(c.partial).scale(AmpGeometry.HAND_REACH));
                    fork(c, hand, other, .022F, .85F, seed + 7, 1, 2);
                }
            }
        }
    }

    // ------------------------------------------------------------------
    // Primitives
    // ------------------------------------------------------------------

    /** Crackle climbing a body: {@code count} short forks between random points on a column round it. */
    private static void climb(Canvas c, Vec3 feet, float height, float radius, float alpha, int seed, int count) {
        if (alpha < .01F || height < .05F) return;
        for (int i = 0; i < count; i++) {
            float ang = TWO_PI * hash(seed, i * 3), y = height * hash(seed, i * 3 + 1);
            Vec3 a = feet.add(cos(ang) * radius, y, sin(ang) * radius);
            float ang2 = ang + (hash(seed, i * 3 + 2) - .5F) * 1.6F;
            Vec3 b = feet.add(cos(ang2) * radius, Math.min(height, y + .25F + .35F * hash(seed, i + 20)), sin(ang2) * radius);
            fork(c, a, b, .025F, alpha, seed + i * 19, 0);
        }
    }

    /**
     * A supercharged body's red lightning (Trello, December 2026: the old field was a creeper swirl scrolling one way,
     * "bland"). Short jagged arcs crawl over the body every way round, up and down, each struck for two ticks and the
     * next ones elsewhere; every few ticks one grounds itself at a spot round the feet, any side, with a flash and a ring
     * where it lands. An Overcharge has nearly twice the arcs, thicker and branching, grounds most strikes and turns a ring
     * at the waist. The faint shell of {@code client/SuperchargeField} stays underneath as a sheen.
     */
    private static void crackle(Canvas c, Entity body, boolean over, float strength, int seed) {
        Vec3 feet = body.getPosition(c.partial);
        float h = body.getBbHeight(), r = Math.max(.3F, body.getBbWidth() * .62F);
        float now = c.tick() % 24000 + c.tickPartial();
        int flick = (int) (now / 2);
        float flash = 1 - (now / 2 - flick) * .45F;
        int count = minimal() ? 2 : over ? 7 : 4;
        for (int i = 0; i < count; i++) {
            int s = seed * 31 + flick * 7 + i * 101;
            float ang = TWO_PI * hash(s, 1), y = h * (.04F + .92F * hash(s, 2));
            float ang2 = ang + (hash(s, 3) - .5F) * 2.6F, y2 = clamp(y + (hash(s, 4) - .5F) * .9F, .02F, h);
            float r2 = r * (1 + .3F * hash(s, 5));
            Vec3 a = feet.add(cos(ang) * r, y, sin(ang) * r), b = feet.add(cos(ang2) * r2, y2, sin(ang2) * r2);
            fork(c, a, b, over ? .042F : .03F, strength * flash * (.55F + .45F * hash(s, 6)), s, over ? 1 : 0, 2.5F);
        }
        int strike = (int) (now / 6);
        float age = now / 6 - strike;
        if (age < .5F && hash(seed * 17 + strike, 9) < (over ? .9F : .5F)) {
            int s = seed * 17 + strike;
            float ang = TWO_PI * hash(s, 10), out = r + .6F + .7F * hash(s, 12), fade = strength * (1 - age * 2);
            Vec3 from = feet.add(cos(ang) * r * .8, h * (.2 + .35 * hash(s, 11)), sin(ang) * r * .8);
            Vec3 to = feet.add(cos(ang) * out, .04, sin(ang) * out);
            fork(c, from, to, over ? .045F : .036F, fade, s, 1, 1.8F);
            ring(c, to, UP, .12F + .5F * age, .025F, fade);
            if (c.glow()) c.glow(to, .4F, HOT, .5F * fade);
        }
        if (over) ring(c, feet.add(0, h * .5, 0), new Vec3(sin(now * .1F) * .25, 1, cos(now * .13F) * .25).normalize(), r + .18F, .03F, strength * .55F);
        if (c.glow()) c.glow(feet.add(0, h * .55, 0), h * .55F, RED, strength * (over ? .16F : .1F));
    }

    private static void ballSparks(Canvas c, Vec3 ball, float r, float alpha, int seed) {
        for (int i = 0; i < 3; i++) {
            Vec3 dir = new Vec3(hash(seed, i) - .5, hash(seed, i + 5) - .5, hash(seed, i + 9) - .5);
            if (dir.lengthSqr() < 1e-4) continue;
            fork(c, ball, ball.add(dir.normalize().scale(r * 1.8)), .015F, alpha * .8F, seed + i, 0);
        }
    }

    /**
     * Overdrive ({@code amplify/Overdrive}): a linked body held open, red lightning crawling up it in short forks and a
     * ring turning at its waist, and (for a friend) a live channel jumping between the amplifier's hand and its chest.
     * Bound to the linked body, the amplifier's id in the seed (-1 on the amplifier himself), scale its height; re-sent
     * each second.
     */
    static void overdrive(Canvas c, Active a, float t) {
        if (SetPieceClient.superseded(a, com.jayptucker.heroesevolved.styles.Piece.AMP_OVERDRIVE, c.level.getGameTime())) return;
        Entity body = a.bound(c);
        if (body == null) return;
        float h = Math.max(.6F, a.scale()), life = a.piece().ticks, f = Math.min(1, t / 3 + .4F) * Math.clamp((life - t) / 2, 0, 1);
        Vec3 feet = body.getPosition(c.partial);
        float clock = (c.tick() % 2400 + c.tickPartial());
        int flick = (int) (clock / 2);
        climb(c, feet, h, Math.max(.3F, body.getBbWidth() * .7F), f, a.seed() * 31 + flick, minimal() ? 2 : 4);
        ring(c, feet.add(0, h * .5, 0), new Vec3(sin(clock * .1F) * .2, 1, cos(clock * .13F) * .2).normalize(), .55F + .05F * sin(clock * .3F), .04F, f * .8F);
        if (c.glow()) c.glow(feet.add(0, h * .55, 0), h * .6F, RED, f * .18F);
        if (a.seed() >= 0 && c.level.getEntity(a.seed()) instanceof Player amp) {
            Vec3 from = AmpGeometry.hand(amp, c.partial), to = feet.add(0, h * .6, 0);
            fork(c, from, to, .05F, f * (.6F + .4F * hash(flick, 3)), a.seed() + flick, 1);
        }
    }

    /** One fork of an Overdrive's discharge, from a linked body to a foe, with a flash where it lands. */
    static void discharge(Canvas c, Active a, float t) {
        Vec3 from = a.origin(), to = a.target();
        float life = a.piece().ticks, f = Math.clamp((life - t) / 5, 0, 1), k = smooth(0, 2, t);
        fork(c, from, from.lerp(to, k), .09F, f, a.seed() + (int) (t / 2), 2);
        if (t >= 2) {
            float b = smooth(2, 9, t);
            ring(c, to, to.subtract(from).normalize(), .2F + .9F * b, .05F, f * (1 - b));
            if (c.glow()) c.glow(to, .5F + .8F * (1 - b), HOT, f * (1 - b));
        }
    }

    private static void ring(Canvas c, Vec3 at, Vec3 axis, float r, float width, float alpha) {
        if (alpha < .01F || r < .02F) return;
        if (c.soft()) c.ring(at, axis, r, width * 2.2F, 0, TWO_PI, RED, alpha * .7F);
        if (c.glow()) {
            c.ring(at, axis, r, width, 0, TWO_PI, HOT, alpha * .6F);
            c.ring(at, axis, r, width * .3F, 0, TWO_PI, CORE, alpha * .7F);
        }
    }

    /** A jagged channel with a few side branches, drawn in three layers (see the class comment for the passes). */
    static void fork(Canvas c, Vec3 start, Vec3 end, float width, float alpha, int seed, int branches) {
        fork(c, start, end, width, alpha, seed, branches, 1);
    }

    /** {@link #fork} with its zig-zag scaled by {@code jag}: short arcs need two or three times the long bolts' jitter. */
    static void fork(Canvas c, Vec3 start, Vec3 end, float width, float alpha, int seed, int branches, float jag) {
        double distance = start.distanceTo(end);
        if (distance < .025 || alpha < .008F) return;
        Vec3 axis = end.subtract(start).normalize(), right = side(axis), up = axis.cross(right);
        Vec3[] channel = new Vec3[clamp(3 + (int) (distance * (jag > 1 ? 6 : 1.6)), 4, 24)];
        float jitter = (float) Math.min(1.4, distance * .1 * jag);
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
            Vec3 tip = joint.add(right.scale(cos(angle)).add(up.scale(sin(angle))).scale(jitter * (1.2 + hash(seed, 234 + i))))
                    .add(axis.scale(jitter * (.8 + hash(seed, 259 + i))));
            stroke(c, new Vec3[]{joint, joint.lerp(tip, .45).add(up.scale(jitter * .2)), tip}, width * .45F, alpha * .65F);
        }
    }

    private static void stroke(Canvas c, Vec3[] points, float width, float alpha) {
        if (c.soft()) {
            c.ribbon(points, width * 2.8F, DEEP, alpha * .5F, alpha * .2F);
            c.ribbon(points, width * 1.6F, RED, alpha * .85F, alpha * .5F);
        }
        if (c.glow()) {
            c.ribbon(points, width * 1.15F, HOT, alpha * .55F, alpha * .3F);
            c.ribbon(points, width * .35F, CORE, alpha, alpha * .6F);
        }
    }

    private static Vec3 side(Vec3 axis) { return (abs((float) axis.y) > .93F ? new Vec3(1, 0, 0) : UP).cross(axis).normalize(); }

    /** Where a piece's red lightning leaves the hand: the bound player's hand as this frame sees it, or where it was cast. */
    private static Vec3 handOf(Canvas c, Active a, Vec3 fallback) {
        Entity owner = a.bound(c);
        if (!(owner instanceof Player p)) return fallback;
        Minecraft mc = Minecraft.getInstance();
        if (p == mc.player && firstPerson()) {
            Vec3 look = p.getViewVector(c.partial);
            Vec3 right = Vec3.directionFromRotation(0, p.getViewYRot(c.partial) + 90);
            Vec3 cameraUp = right.cross(look).normalize();
            return OwnHand.at(c, p, true, c.camera().add(look.scale(.58)).add(right.scale(p.getMainArm() == HumanoidArm.RIGHT ? .38 : -.38)).subtract(cameraUp.scale(.42)));
        }
        return AmpGeometry.hand(p, c.partial);
    }

    private static Vec3 firstPersonBall(Canvas c, Player p) {
        Vec3 look = p.getViewVector(c.partial);
        Vec3 right = Vec3.directionFromRotation(0, p.getViewYRot(c.partial) + 90);
        Vec3 cameraUp = right.cross(look).normalize();
        return c.camera().add(look.scale(.62)).subtract(cameraUp.scale(.3));
    }

    private static Vec3 entityCenter(Canvas c, int id, Vec3 fallback) {
        if (id < 0 || c.level == null) return fallback;
        Entity e = c.level.getEntity(id);
        return e == null ? fallback : e.getBoundingBox().move(e.getPosition(c.partial).subtract(e.position())).getCenter();
    }

    private static boolean firstPerson() { return Minecraft.getInstance().options.getCameraType() == CameraType.FIRST_PERSON; }

    private static boolean minimal() { return Minecraft.getInstance().options.particles().get() == ParticleStatus.MINIMAL; }

    // ------------------------------------------------------------------
    // Ultimates (amplify/AmpUltimates)
    // ------------------------------------------------------------------

    /**
     * Feedback Loop ({@code AmpUltimates.FeedbackLoop}): a red line from his hand to the foe's wrist, red lightning
     * climbing the foe thicker with every jolt and a flash at each, the overflow drawn back along the line into a ball
     * between his palms that grows and spits, and the ball driven home with a burst.
     */
    static void feedback(Canvas c, Active a, float t) {
        if (UltArt.cut(c, a)) return;
        Entity amp = a.bound(c), foe = UltArt.foe(c, a);
        float h = Math.max(.8F, a.scale());
        int seed = a.seed() * 11 + 7;
        int grab = com.jayptucker.heroesevolved.amplify.AmpUltimates.FeedbackLoop.GRAB,
                surge = com.jayptucker.heroesevolved.amplify.AmpUltimates.FeedbackLoop.SURGE,
                jolts = com.jayptucker.heroesevolved.amplify.AmpUltimates.FeedbackLoop.JOLTS,
                every = com.jayptucker.heroesevolved.amplify.AmpUltimates.FeedbackLoop.EVERY,
                draw = com.jayptucker.heroesevolved.amplify.AmpUltimates.FeedbackLoop.DRAW,
                drive = com.jayptucker.heroesevolved.amplify.AmpUltimates.FeedbackLoop.DRIVE;
        Vec3 feet = foe != null ? foe.getPosition(c.partial) : a.target();
        Vec3 chest = feet.add(0, h * .6, 0);
        Vec3 hand = amp != null ? UltArt.hand(amp, c.partial, 1, .6) : a.origin().add(0, 1.3, 0);
        Vec3 palms = amp != null ? amp.getPosition(c.partial).add(0, 1.25, 0).add(amp.getViewVector(c.partial).multiply(1, 0, 1).normalize().scale(.55)) : hand;
        // The line to the wrist.
        float link = UltArt.window(t, 0, drive + 2, 2, 2);
        if (link > 0) fork(c, hand, hand.lerp(chest.subtract(0, h * .15, 0), smooth(0, grab, t)), .03F, link, seed + (int) (t / 2), 1);
        // The foe lit up from inside, more with each jolt.
        float lit = UltArt.window(t, surge, drive + 4, 2, 4);
        if (lit > 0) {
            int count = 4 + (int) (Math.min(jolts, (t - surge) / every) * 3);
            climb(c, feet, h, Math.max(.3F, h * .25F), lit, seed + (int) (t / 2) * 13, minimal() ? 3 : count);
            if (c.glow()) c.glow(chest, h * .5F, RED, lit * .25F);
        }
        for (int i = 0; i < jolts; i++) {
            float age = t - (surge + i * every);
            if (age < 0 || age > 6) continue;
            float f = 1 - age / 6;
            ring(c, chest, UP, .3F + 1.1F * (age / 6), .05F, f);
            if (c.glow()) c.glow(chest, .8F * f, HOT, f);
        }
        // The overflow drawn out along the line into a ball between his palms, growing.
        float ball = UltArt.window(t, draw, drive + 2, 2, 1);
        if (ball > 0) {
            float grow = smooth(draw, drive, t), r = .12F + .38F * grow;
            for (int i = 0; i < 3; i++) {
                float k = ((t - draw) * .12F + i / 3F) % 1;
                Vec3 bead = chest.lerp(palms, k);
                if (c.glow()) c.glow(bead, .12F, HOT, ball * (1 - k));
            }
            if (c.glow()) {
                c.glow(palms, r * 2.6F, RED, ball * .45F);
                c.glow(palms, r, CORE, ball);
            }
            ballSparks(c, palms, r, ball, seed + (int) t);
            ring(c, palms, new Vec3(cos(t * .3F), .6, sin(t * .3F)), r * 1.4F, .03F, ball);
        }
        // Driven home.
        if (t >= drive && t < drive + 18) {
            float age = t - drive, f = 1 - smooth(4, 18, age);
            fork(c, palms, chest, .09F, f, seed + 99, 3);
            ring(c, chest, chest.subtract(palms), .3F + 2.2F * smooth(0, 10, age), .07F, f);
            if (c.glow() && age < 6) c.glow(chest, 2 * (1 - age / 6), CORE, 1 - age / 6);
        }
    }

    /** Red Armor, one second (re-sent each second; the second in the seed): red lightning crawling over the whole body, a ring turning at the waist. */
    static void redArmor(Canvas c, Active a, float t) {
        if (UltArt.cut(c, a)) return;
        Entity body = a.bound(c);
        if (body == null) return;
        int second = a.seed();
        boolean last = second >= com.jayptucker.heroesevolved.amplify.AmpUltimates.RedArmor.TICKS / 20 - 1;
        float f = Math.clamp(t / 2 + (second > 0 ? .5F : 0), 0, 1) * (last ? 1 - smooth(10, 22, t) : Math.clamp((a.piece().ticks - t) / 2 + .3F, 0, 1));
        Vec3 feet = body.getPosition(c.partial);
        float h = Math.max(.6F, a.scale()), clock = c.tick() % 2400 + c.tickPartial();
        climb(c, feet, h, Math.max(.3F, body.getBbWidth() * .65F), f, (int) (clock / 2) * 7 + second, minimal() ? 3 : 9);
        ring(c, feet.add(0, h * .5, 0), new Vec3(sin(clock * .1F) * .2, 1, cos(clock * .13F) * .2).normalize(), .6F, .04F, f * .8F);
        if (c.glow()) c.glow(feet.add(0, h * .55, 0), h * .65F, RED, f * .22F);
        if (second == 0 && t < 10) ring(c, feet.add(0, .1, 0), UP, .4F + 3 * (t / 10), .08F, 1 - t / 10);
    }

    /** Everyone, Now on a friend (bound; his id in the seed; re-sent every three seconds): a red thread from his hand and lightning settling over them. */
    static void ampLink(Canvas c, Active a, float t) {
        Entity friend = a.bound(c), amp = a.seed() >= 0 ? c.level.getEntity(a.seed()) : null;
        if (friend == null) return;
        float h = Math.max(.6F, a.scale()), f = fade(t, a.piece().ticks, 3, 8);
        Vec3 feet = friend.getPosition(c.partial), to = feet.add(0, h * .6, 0);
        if (amp != null && amp != friend) {
            Vec3 from = UltArt.hand(amp, c.partial, 1, .55);
            fork(c, from, from.lerp(to, smooth(0, 6, t)), .025F, f * (1 - smooth(10, 24, t) * .7F), a.seed() + (int) (t / 2), 1);
        }
        climb(c, feet, h, Math.max(.3F, friend.getBbWidth() * .6F), f * .7F, friend.getId() * 3 + (int) (t / 2), minimal() ? 2 : 4);
    }

    // ------------------------------------------------------------------
    // Combos (combat/PowerCombos)
    // ------------------------------------------------------------------

    /**
     * War Horn, the amplifier's half: faint rings where the horn will stand, then rings of red lightning thrown out of his
     * hand one after another, each flying out on an arc with a crackling tail and snapping into place with a flash, each
     * wider than the last so the horn flares toward the foe. Arcs jump from ring to ring once both stand; each ring flares
     * as the cry goes through it, and at the blow they blow outward and go out. Origin the foe's feet, target the sonic's,
     * scale the foe's height, seed its id; the horn's line and beats are WarHorn's.
     */
    static void hornRings(Canvas c, Active a, float t) {
        if (c.solid()) return;
        float tall = Math.max(.6F, a.scale());
        int rings = WarHorn.RINGS, land = WarHorn.LAND, seed = a.seed() * 23 + 7;
        Vec3 from = WarHorn.from(a.target()), to = WarHorn.to(a.origin(), tall), axis = to.subtract(from).normalize();
        Vec3 hand = handOf(c, a, from), right = side(axis), up = axis.cross(right);
        float out = 1 - smooth(land, land + 10, t), burst = smooth(land, land + 8, t);
        if (out <= 0) return;
        Vec3[] at = new Vec3[rings];
        for (int i = 0; i < rings; i++) at[i] = WarHorn.ring(from, to, i);
        for (int i = 0; i < rings; i++) {
            float r = WarHorn.radius(i), since = t - WarHorn.leaves(i);
            // The plan: where it will stand, until it lands there.
            if (t < WarHorn.lands(i) && c.glow()) c.ring(at[i], axis, r, .02F, 0, TWO_PI, HOT, .3F * smooth(0, 3, t));
            if (since < 0) continue;
            if (t < WarHorn.lands(i)) {
                // Thrown: a small ring flying out on an arc, its tail crackling back toward the hand.
                float u = since / WarHorn.FLY, ease = 1 - (1 - u) * (1 - u);
                Vec3 p = arc(hand, at[i], ease, .5F), behind = arc(hand, at[i], Math.max(0, ease - .35F), .5F);
                ring(c, p, axis, r * (.35F + .65F * ease), .05F, .9F);
                fork(c, behind, p, .045F, .8F, seed + i * 31 + (int) t, 1, 2);
                if (c.glow()) c.glow(p, .25F, HOT, .6F);
                continue;
            }
            float snap = (float) Math.exp(-(t - WarHorn.lands(i)) * .6F);
            float passed = t - WarHorn.passes(i), flare = passed < 0 ? 0 : (float) Math.exp(-passed * .4F);
            float rr = r * (1 + .3F * flare + 1.5F * burst);
            ring(c, at[i], axis, rr, .05F + .05F * flare, (.75F + .25F * snap) * out);
            // Lightning crawling round it.
            float spin = t * .25F + i * 1.3F;
            Vec3 a0 = at[i].add(right.scale(cos(spin) * rr)).add(up.scale(sin(spin) * rr));
            Vec3 a1 = at[i].add(right.scale(cos(spin + 1.1F) * rr)).add(up.scale(sin(spin + 1.1F) * rr));
            fork(c, a0, a1, .03F, .7F * out, seed + i * 7 + (int) (t / 2), 0, 2);
            if (c.glow()) {
                if (snap > .05F) c.glow(at[i], r * .9F, HOT, .6F * snap);
                if (flare > .05F) c.glow(at[i], rr * 1.1F, CORE, .35F * flare * out);
            }
            // An arc jumping to the next ring once it stands.
            if (i + 1 < rings && t >= WarHorn.lands(i + 1) && t < land) {
                float r1 = WarHorn.radius(i + 1), ang = TWO_PI * hash(seed, i * 17 + (int) (t / 2));
                Vec3 s = at[i].add(right.scale(cos(ang) * r)).add(up.scale(sin(ang) * r));
                Vec3 e = at[i + 1].add(right.scale(cos(ang + .5F) * r1)).add(up.scale(sin(ang + .5F) * r1));
                fork(c, s, e, .035F, .85F, seed + i * 13 + (int) (t / 2), 1, 2);
            }
        }
    }

    private static Vec3 arc(Vec3 from, Vec3 to, float u, float lift) { return from.lerp(to, u).add(0, sin(u * PI) * lift, 0); }

    /**
     * Overclock, the amplifier's half: forks of red lightning from the hand into the speedster, arcing over the foe between
     * them and thicker as the charge builds, and red lightning climbing them; once they vanish, red lightning crackling along the path between blows;
     * at the last blow a red burst on the foe. Origin the foe's feet, target the speedster's, scale the foe's height, seed
     * its id; the beats and the blows' spots are Overclock's.
     */
    static void clockCharge(Canvas c, Active a, float t) {
        if (c.solid()) return;
        int vanish = Overclock.VANISH, land = Overclock.LAND, seed = a.seed() * 41 + 3;
        Vec3 feet = a.origin(), speed = a.target();
        Entity body = c.level.getEntity(a.seed());
        float width = body != null ? com.jayptucker.heroesevolved.combat.PowerCombos.width(body) : .6F, height = Math.max(.6F, a.scale());
        if (t < vanish) {
            float k = Overclock.charge(t);
            Vec3 hand = handOf(c, a, speed.add(0, 1.2, 0)), chest = speed.add(0, 1.1, 0);
            // Over the foe, not through it (through it reads as a blow on the foe).
            Vec3 mid = hand.lerp(chest, .5);
            mid = new Vec3(mid.x, Math.max(mid.y, feet.y + height + .9), mid.z);
            fork(c, hand, mid, .05F + .06F * k, .9F, seed + (int) t, 2);
            fork(c, mid, chest, .05F + .06F * k, .9F, seed + 50 + (int) t, 2);
            if ((int) t % 2 == 0) fork(c, hand, mid.add(0, .4, 0), .03F, .6F, seed + 100 + (int) t, 1);
            climb(c, speed, 1.9F, .4F, .5F + .5F * k, seed + (int) (t / 2), 2 + (int) (4 * k));
            if (c.glow()) c.glow(chest, .5F + .6F * k, HOT, .4F + .3F * k);
            return;
        }
        // Red lightning along the path between the newest blows.
        for (int i = 1; i < Overclock.STRIKES; i++) {
            float since = t - Overclock.time(i);
            if (since < 0) break;
            if (since > 2) continue;
            Vec3 from = Overclock.strike(feet, width, height, i - 1).add(0, 1, 0), to = Overclock.strike(feet, width, height, i).add(0, 1, 0);
            fork(c, from, to, .03F, .8F * (1 - since / 2), seed + i * 7, 1, 2);
        }
        // The last blow's burst.
        if (t >= land && t < land + 8) {
            float k = (t - land) / 8;
            Vec3 chest = feet.add(0, Math.min(height * .6, 2.2), 0);
            ring(c, chest, UP, .4F + 2F * k, .08F, 1 - k);
            for (int j = 0; j < 4; j++) {
                float ang = j * TWO_PI / 4 + seed;
                fork(c, chest, chest.add(cos(ang) * (1 + 2 * k), .3 - k, sin(ang) * (1 + 2 * k)), .04F, 1 - k, seed + j * 13, 1);
            }
        }
    }
}

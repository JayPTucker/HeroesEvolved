package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.ClientFarHands;
import com.jayptucker.heroesevolved.client.effects.setpiece.FarHandShape.Pose;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.motion.BodyAnchors;
import com.jayptucker.heroesevolved.telekinesis.KineticGeometry;
import com.jayptucker.heroesevolved.telekinesis.KineticMotion;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.UP;
import static com.jayptucker.heroesevolved.client.effects.setpiece.FarHandShape.key;
import static com.jayptucker.heroesevolved.client.effects.setpiece.FarHandShape.track;
import static com.jayptucker.heroesevolved.telekinesis.KineticGeometry.*;
import static net.minecraft.util.Mth.*;

/**
 * Telekinesis: what a far hand does once. The two at their shoulders, and whatever's in them, are {@link FarHandsArt}'s; one that's asked to clap,
 * or flick, or pick its owner up by the collar goes off and does that here, and it's the same hand ({@link FarHandShape}). Orchid is the hand, plum
 * is its grip, and bone is where something's going to land. Nothing's ever conjured: only real things, moved.
 *
 * <p>Round them: {@link #ripple} (the force leaving their own hand), {@link #dent} (pressure on whatever's been struck), {@link #streaks} (air pulled
 * after anything fast) and {@link #grit} (chips and dust off a face). The Ultimates are {@link KineticUltArt}'s.</p>
 */
final class KineticArt {
    static final float[] SHADOW = rgb(0x2A1030), DEEP = FarHandShape.DEEP, ORCHID = FarHandShape.ORCHID, BLUSH = FarHandShape.PALE,
            CORE = rgb(0xFFF8FF), DUST = rgb(0xA8946E), STONE = rgb(0x7C7468), BONE = FarHandShape.BONE;

    private KineticArt() {}

    // =====================================================================================================
    // Where things are
    // =====================================================================================================

    /** The caster's visible hand: in first person, in camera space at the edge of the view; else the main hand. */
    static Vec3 hand(Canvas c, Player p, double reach) {
        Minecraft mc = Minecraft.getInstance();
        if (p == mc.player && mc.options.getCameraType() == CameraType.FIRST_PERSON) {
            Vec3 look = p.getViewVector(c.partial), right = Vec3.directionFromRotation(0, p.getViewYRot(c.partial) + 90);
            Vec3 up = right.cross(look).normalize();
            return OwnHand.at(c, p, true, c.camera().add(look.scale(reach + .15)).add(right.scale(p.getMainArm() == HumanoidArm.RIGHT ? .36 : -.36)).subtract(up.scale(.4)));
        }
        return BodyAnchors.mainShoulder(p, c.partial, true).add(p.getViewVector(c.partial).scale(reach));
    }

    /** The caster named in the piece's seed, if it is a player here. */
    static Player caster(Canvas c, Active a) {
        if (a.seed() < 0) return null;
        Entity e = c.level.getEntity(a.seed());
        return e instanceof Player p ? p : null;
    }

    /** Where the force leaves: the caster's visible hand, or {@code fallback}. */
    static Vec3 source(Canvas c, Active a, Vec3 fallback) {
        Player p = caster(c, a);
        return p != null ? hand(c, p, .62) : fallback;
    }

    static boolean minimal() { return Minecraft.getInstance().options.particles().get() == ParticleStatus.MINIMAL; }
    static float clock(Canvas c) { return c.tick() % 24000 + c.tickPartial(); }
    static Vec3 perpendicular(Vec3 axis) { return (Math.abs(axis.y) > .9 ? new Vec3(1, 0, 0) : UP).cross(axis).normalize(); }
    static Vec3 flat(Vec3 v) { Vec3 level = new Vec3(v.x, 0, v.z); return level.lengthSqr() < 1e-5 ? new Vec3(0, 0, 1) : level.normalize(); }
    private static Vec3 way(Active a) { Vec3 v = a.target().subtract(a.origin()); return v.lengthSqr() < 1e-6 ? new Vec3(0, 0, 1) : v.normalize(); }
    /** The middle of whoever this is bound to, or where it began. */
    private static Vec3 middle(Canvas c, Active a) { Entity e = a.bound(c); return e == null ? a.origin() : e.getPosition(c.partial).add(0, e.getBbHeight() * .5, 0); }
    private static Vec3 feet(Canvas c, Active a) { Entity e = a.bound(c); return e == null ? a.origin() : e.getPosition(c.partial); }
    /** How much of an arm this telekinetic's hands have. */
    static float arm(Canvas c, Active a) {
        Player p = caster(c, a);
        ClientFarHands.Hands hands = ClientFarHands.of(p);
        return hands == null ? 1 : hands.level >= 20 ? 2 : 1;
    }

    // =====================================================================================================
    // Primitives
    // =====================================================================================================

    /** A glowing stroke in three layers: deep halo, orchid body, pale core; and its refraction shadow in the soft pass. */
    static void stroke(Canvas c, Vec3[] points, float width, float from, float to) {
        if (from < .01F && to < .01F) return;
        if (c.soft()) { c.ribbon(points, width * 1.35F, SHADOW, from * .2F, to * .2F); c.ribbon(points, width * .4F, ORCHID, from * .6F, to * .6F); }
        if (!c.glow()) return;
        c.ribbon(points, width, DEEP, from * .32F, to * .32F);
        c.ribbon(points, width * .42F, ORCHID, from * .78F, to * .78F);
        c.ribbon(points, width * .15F, CORE, from, to);
    }
    /**
     * A far hand by its wrist: {@code along} the way its fingers point, {@code palm} the way the palm faces; {@code curl} 0 is an open hand and 1
     * a fist. For other powers' set pieces, which know where they want a wrist ({@link MeteorStrikeArt}, {@link MeteorAnswerArt}).
     */
    static void hand(Canvas c, Vec3 wrist, Vec3 along, Vec3 palm, float size, float curl, float spread, float alpha, float clock) {
        Vec3 up = along.normalize();
        FarHandShape.draw(c, new Pose(wrist.add(up.scale(.3 * size)), palm, up, curl, size * .82F), 1, alpha, curl, 1);
    }
    /** One finger of light: a dark body in the soft pass, an orchid one and a pale line in the glow pass. */
    static void finger(Canvas c, Vec3[] pts, float w, float alpha) {
        if (c.soft()) { c.ribbon(pts, w * 1.25F, SHADOW, .32F * alpha, .22F * alpha); c.ribbon(pts, w * .3F, BLUSH, .6F * alpha, .5F * alpha); }
        if (!c.glow()) return;
        c.ribbon(pts, w * 1.1F, DEEP, .24F * alpha, .18F * alpha);
        c.ribbon(pts, w * .62F, ORCHID, .45F * alpha, .35F * alpha);
        c.ribbon(pts, w * .14F, BLUSH, .75F * alpha, .55F * alpha);
    }

    /** It leaves the hand as a small one, and gets bigger as it gets there: from {@code from} to {@code to} as {@code u} goes 0 to 1. */
    static void ripple(Canvas c, Vec3 from, Vec3 to, float u, float alpha) {
        Vec3 path = to.subtract(from);
        if (path.lengthSqr() < 1e-4 || alpha < .01F) return;
        Vec3 axis = path.normalize(), at = from.add(path.scale(u));
        FarHandShape.draw(c, FarHandShape.flat(at, axis, .16F + .4F * u).curl(.5F * (1 - u)), 1, alpha, 0, 0);
        streaks(c, at, axis, .3F + (float) path.length() * .25F * u, .08F + .14F * u, alpha * .7F, 5);
    }

    /**
     * Where something was pushed: the print of a hand in it, {@code radius} from the middle to the ends of its fingers, as {@code u} goes 0 to 1; and what
     * was in the way, gone out from under it. Which hand and which way up is the place's own, so it's the same every frame.
     */
    static void dent(Canvas c, Vec3 at, Vec3 normal, float radius, float u, float alpha) {
        if (alpha < .01F) return;
        Vec3 n = normal.lengthSqr() < 1e-5 ? UP : normal.normalize();
        int spot = (int) Math.floor(at.x * 2) * 31 + (int) Math.floor(at.z * 2) * 17;
        boolean level = Math.abs(n.y) > .8;
        float lean = level ? hash(spot, 3) * TWO_PI : (hash(spot, 3) - .5F) * .9F;
        Vec3 up = level ? new Vec3(cos(lean), 0, sin(lean)) : UP.scale(cos(lean)).add(n.cross(UP).normalize().scale(sin(lean)));
        // In hard, a little too far, and then the ground has it back.
        float in = smooth(0, .07F, u), over = 1 + .16F * (1 - smooth(.04F, .22F, u)), a = alpha * in * (1 - smooth(.4F, 1, u));
        FarHandShape.print(c, at.add(n.scale(.012)), n, up, (spot & 1) == 0 ? 1 : -1, radius * .86F * over, a);
        if (c.glow()) {
            c.glow(at.add(n.scale(.05)), radius * .55F * (1 - smooth(0, .35F, u)), CORE, alpha * .7F);
            Vec3 side = perpendicular(n), other = side.cross(n).normalize();
            int count = minimal() ? 5 : 11;
            float k = smooth(0, .6F, u), gone = alpha * (1 - smooth(.25F, .75F, u));
            for (int i = 0; i < count; i++) {
                float ang = (i + hash(spot, i + 11) * .8F) * TWO_PI / count, far = radius * (.75F + .55F * hash(spot, i + 23));
                Vec3 out = side.scale(cos(ang)).add(other.scale(sin(ang)));
                Vec3 tip = at.add(out.scale(far * (.5F + .75F * k))).add(n.scale(.06 + .1 * radius * k));
                c.line(at.add(out.scale(far * (.45F + .55F * k * k))).add(n.scale(.04)), tip, .02F + .012F * radius, i % 3 == 0 ? CORE : BLUSH, 0, gone * .75F);
            }
        }
    }
    /** Prints all the way round, fingers outward, {@code r} out, one just after another: everything about them has been pushed off. */
    static void prints(Canvas c, Vec3 at, float r, int count, float size, float u, float alpha, float turn) {
        for (int i = 0; i < count; i++) {
            float ang = turn + i * TWO_PI / count, own = Mth.clamp(u * 1.25F - .25F * hash(count, i), 0, 1);
            if (own <= 0) continue;
            Vec3 out = new Vec3(cos(ang), 0, sin(ang));
            FarHandShape.print(c, at.add(out.scale(r * (.85F + .15F * smooth(0, .3F, own)))), UP, out, (i & 1) == 0 ? 1 : -1, size * (1.12F - .12F * smooth(0, .2F, own)), alpha * smooth(0, .08F, own) * (1 - smooth(.5F, 1, own)));
        }
    }

    /** Air dragged after something fast: thin streaks behind {@code at}, against {@code motion}. */
    static void streaks(Canvas c, Vec3 at, Vec3 motion, float length, float spreadR, float alpha, int seed) {
        if (!c.glow() || alpha < .01F || motion.lengthSqr() < 1e-4) return;
        Vec3 back = motion.normalize().reverse(), side = perpendicular(back), up = side.cross(back).normalize();
        int n = minimal() ? 3 : 6;
        for (int i = 0; i < n; i++) {
            double ang = hash(seed, i) * TWO_PI, rr = spreadR * (.4 + .6 * hash(seed, i + 9));
            Vec3 start = at.add(side.scale(Math.cos(ang) * rr)).add(up.scale(Math.sin(ang) * rr));
            float len = length * (.6F + .4F * hash(seed, i + 17));
            c.line(start, start.add(back.scale(len)), .025F, BLUSH, alpha * .6F, 0);
            c.line(start, start.add(back.scale(len * .7)), .008F, CORE, alpha * .8F, 0);
        }
    }

    /** Chips and dust thrown off a struck face along {@code normal}, falling back as {@code t} runs. */
    static void grit(Canvas c, Vec3 at, Vec3 normal, float size, float t, float alpha, int seed) {
        if (alpha < .01F) return;
        Vec3 n = normal.lengthSqr() < 1e-5 ? UP : normal.normalize(), side = perpendicular(n), up = side.cross(n).normalize();
        int count = minimal() ? 3 : 7;
        if (c.solid()) for (int i = 0; i < count; i++) {
            double ang = hash(seed, i + 40) * TWO_PI, speed = (.08 + .12 * hash(seed, i + 50)) * (.7 + size * .3);
            Vec3 out = n.scale(.7).add(side.scale(Math.cos(ang) * .8)).add(up.scale(Math.sin(ang) * .8)).normalize();
            Vec3 p = at.add(out.scale(speed * t)).add(0, -.02 * t * t, 0);
            if (t > 12) continue;
            float chip = .05F + .05F * hash(seed, i + 60);
            c.box(p, chip, chip * .8F, chip, t * .4F + i, t * .3F, i, STONE, 1);
        }
        if (c.soft() && size >= 1 && !minimal()) {
            float k = smooth(0, 3, t);
            c.cloud(at.add(n.scale(.2 + .05 * t)), .3F * size * (.6F + k), .22F * size * (.6F + k), .3F * size * (.6F + k), seed & 3, t * .1F,
                    alpha * .35F * (1 - smooth(4, 14, t)), Shades.smoke(c, DUST, 0));
        }
    }

    /** Two hands holding a blast back (a telekinetic's nuclear shield, drawn for {@code ShieldArt}). */
    static void brace(Canvas c, Vec3 at, Vec3 toward, float radius, float alpha) {
        Vec3 dir = toward.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : flat(toward), side = across(dir);
        for (int s = -1; s <= 1; s += 2) FarHandShape.draw(c, new Pose(at.add(dir.scale(radius * .72)).add(side.scale(s * radius * .42)), dir, UP.add(side.scale(s * .2)), .06F, radius * .62F), -s, alpha, .3F, 1);
        dent(c, at.add(dir.scale(radius)), dir, radius, clock(c) * .05F % 1, alpha * .6F);
    }
    /** Where something's coming down: it fills up as it gets there. */
    static void lands(Canvas c, Vec3 at, float r, float full, float alpha) {
        if (alpha < .02F || c.solid()) return;
        Vec3 q = at.add(0, .05, 0);
        c.ring(q, UP, r, .09F, 0, TWO_PI, BONE, alpha * (c.soft() ? .8F : .4F));
        if (full > .02F) c.ring(q, UP, r * full, .05F, 0, TWO_PI, BONE, alpha * .7F);
        if (c.soft()) c.disc(q, UP, r * Math.max(.02F, full), BONE, .2F * alpha, .12F * alpha);
    }
    private static void hand(Canvas c, Active a, Pose h, int side, float alpha, float grip) { FarHandShape.draw(c, h, side, alpha, grip, arm(c, a)); }
    /** Pointing: the first finger straight and the rest of them put away. */
    private static final float[] POINTS = {.02F, .92F, .95F, .97F};
    /** With the end of its first finger there. */
    private static Pose points(Vec3 tip, Vec3 way, Vec3 face, double size) { return new Pose(tip.subtract(way.scale(1.08 * size)).subtract(face.cross(way).normalize().scale(-.25 * size)), face, way, .9F, (float) size); }

    // =====================================================================================================
    // Pieces
    // =====================================================================================================

    static void draw(Canvas c, Active a, float t) {
        switch (a.piece()) {
            case KINETIC_SEND -> send(c, a, t);
            case KINETIC_SHOVE -> shove(c, a, t);
            case KINETIC_THROW -> thrown(c, a, t);
            case KINETIC_IMPACT -> impact(c, a, t);
            case KINETIC_SHOT -> shot(c, a, t);
            case KINETIC_RETURN -> returned(c, a, t);
            case KINETIC_PIN -> pin(c, a, t);
            case KINETIC_ROUND_UP -> roundUp(c, a, t);
            case KINETIC_POP -> pop(c, a, t);
            case KINETIC_STEP -> step(c, a, t);
            case KINETIC_LEVITATE -> levitate(c, a, t);
            case KINETIC_CUSHION -> cushion(c, a, t);
            case KINETIC_SKYFALL -> skyfall(c, a, t);
            case KINETIC_GATHER -> gather(c, a, t);
            case KINETIC_FLICK -> flick(c, a, t);
            case KINETIC_HAUL -> haul(c, a, t);
            case KINETIC_WRIST -> wrist(c, a, t);
            case KINETIC_FINGER -> finger(c, a, t);
            case KINETIC_SLAP -> slap(c, a, t);
            case KINETIC_LEAN -> lean(c, a, t);
            case KINETIC_PLOUGH -> plough(c, a, t);
            case KINETIC_CLAP -> clap(c, a, t);
            case KINETIC_THUNDER -> thunder(c, a, t);
            case KINETIC_SWEEP -> sweep(c, a, t);
            case KINETIC_WAKE -> wake(c, a, t);
            case KINETIC_STRIP -> strip(c, a, t);
            case KINETIC_JUGGLE -> juggle(c, a, t);
            case KINETIC_ROW -> row(c, a, t);
            case KINETIC_SEDAN -> sedan(c, a, t);
            case KINETIC_HANDS_UP -> handsUp(c, a, t);
            case KINETIC_WEIGHTLESS -> weightless(c, a, t);
            case KINETIC_CATCH_ME -> catchMe(c, a, t);
            case KINETIC_SNOWBALL -> snowball(c, a, t);
            case KINETIC_BURST -> burst(c, a, t);
            case KINETIC_HAMMER -> hammer(c, a, t);
            case KINETIC_SHADOWS -> shadows(c, a, t);
            case KINETIC_SLING -> sling(c, a, t);
            case KINETIC_NET -> net(c, a, t);
            case KINETIC_HIGH_FIVE -> highFive(c, a, t);
            case KINETIC_GOOD_DOG -> goodDog(c, a, t);
            case KINETIC_TUG -> tug(c, a, t);
            case KINETIC_FOREHEAD -> forehead(c, a, t);
            case KINETIC_FEET -> sweepsFeet(c, a, t);
            case KINETIC_SCRUFF -> scruff(c, a, t);
            case KINETIC_ARMS_LENGTH -> armsLength(c, a, t);
            case KINETIC_EIGHT -> eight(c, a, t);
            case KINETIC_LIMP -> limp(c, a, t);
            default -> { }
        }
    }

    /** One that's sent again while it lasts: in and out over two ticks, so one hands over to the next without a seam. */
    private static float held(Active a, float t) { return fade(t, a.piece().ticks, 2, 2); }

    // ---- Out from their own hand
    private static void send(Canvas c, Active a, float t) {
        Vec3 from = source(c, a, a.origin()), to = a.target();
        float alpha = fade(t, a.piece().ticks, 1, 3);
        ripple(c, from, to, smooth(0, 5, t), alpha * (1 - smooth(5, 7, t) * .6F));
    }
    /** A palm, fingers up, driven along the aim. It gets to whoever's there on the tick the server shoves them ({@link KineticGeometry#shoveTravel}). */
    private static void shove(Canvas c, Active a, float t) {
        Vec3 from = source(c, a, a.origin()), path = a.target().subtract(from);
        if (path.lengthSqr() < .01) return;
        Vec3 dir = path.normalize();
        double reach = path.length();
        float u = shoveTravel(t), life = a.piece().ticks, alpha = fade(t, life, 1, 8), size = Math.min(2.6F, 1 + 1.7F * u), stops = smooth(SHOVE_TRAVEL, SHOVE_TRAVEL + 4, t);
        Vec3 at = from.add(dir.scale(reach * u + stops * .5));
        hand(c, a, FarHandShape.flat(at, dir, size * (1 + .12F * stops)), 1, alpha * (1 - stops * .4F), 0);
        // Where it's just been, it still is, nearly.
        for (int i = 1; i <= (minimal() ? 1 : 3); i++) {
            float along = i / 4F, k = smooth(along * SHOVE_TRAVEL, along * SHOVE_TRAVEL + 6, t);
            if (k > 0 && k < 1) FarHandShape.draw(c, FarHandShape.flat(from.add(dir.scale(reach * along)), dir, 1 + 1.7F * along), 1, alpha * (1 - k) * .3F, 0, 0);
        }
        streaks(c, at, dir, 1.2F + 2 * u, size * .5F, alpha * (1 - stops), (int) (a.start() & 0xFFFF));
        if (t >= SHOVE_TRAVEL) dent(c, a.target(), dir.reverse(), size * .7F, smooth(SHOVE_TRAVEL, life, t), alpha);
    }

    // ---- Letting go
    /** The fingers open, and it's gone. */
    private static void thrown(Canvas c, Active a, float t) {
        float alpha = fade(t, a.piece().ticks, .5F, 7), size = clamp(a.scale() * .8F, .4F, 2.6F);
        Vec3 at = a.origin(), dir = way(a);
        Pose back = FarHandShape.flat(at.subtract(dir.scale(.5 * size)), dir, size);
        hand(c, a, track(t, new FarHandShape.Key(0, 1, back.curl(.55F)), new FarHandShape.Key(2.5F, 2.5F, back.by(dir.scale(1.1 * size)).curl(0)), new FarHandShape.Key(10, 7, back.by(dir.scale(1.3 * size)).curl(.1F))), 1, alpha, .6F * (1 - smooth(0, 3, t)));
        Entity body = a.bound(c);
        if (body != null && body.isAlive() && body.getDeltaMovement().lengthSqr() > .02) streaks(c, middle(c, a), body.getDeltaMovement(), 2.5F, body.getBbWidth() * .7F + .2F, alpha, body.getId());
    }
    /** Something struck something: pressure on the struck face, a flash, and grit; a big one's a ring that bursts. */
    private static void impact(Canvas c, Active a, float t) {
        float life = a.piece().ticks, alpha = fade(t, life, .5F, 6), size = a.scale();
        Vec3 normal = a.target().subtract(a.origin());
        dent(c, a.origin(), normal, size, smooth(0, life * .8F, t), alpha);
        grit(c, a.origin(), normal, Math.min(size, 3), t, alpha, (int) (a.start() & 0xFFFF) ^ a.seed());
    }

    // ---- Caught
    /** Between a finger and a thumb, and turning slowly. */
    private static void shot(Canvas c, Active a, float t) {
        Entity e = a.bound(c);
        if (e != null) shotIn(c, e, held(a, t));
    }
    static void shotIn(Canvas c, Entity e, float alpha) {
        if (c.solid() || alpha < .02F) return;
        Vec3 at = e.getPosition(c.partial).add(0, e.getBbHeight() * .5, 0);
        float ang = clock(c) * .05F + e.getId();
        Vec3 dir = new Vec3(cos(ang), .35, sin(ang)).normalize();
        for (int s = -1; s <= 1; s += 2) {
            Vec3 tip = at.add(dir.scale(s * .09)), base = at.add(dir.scale(s * .42)).add(0, .14, 0);
            finger(c, new Vec3[]{base, base.lerp(tip, .55).add(0, .06, 0), tip}, .09F, alpha);
        }
        if (c.glow()) c.glow(at, .14F, BLUSH, alpha * .45F);
    }
    private static void returned(Canvas c, Active a, float t) {
        float alpha = fade(t, a.piece().ticks, .5F, 5);
        Vec3 dir = way(a);
        dent(c, a.origin(), dir, .5F, smooth(0, 6, t), alpha);
        Entity e = a.bound(c);
        if (e != null && e.isAlive()) streaks(c, e.getPosition(c.partial), dir, 1.8F, .15F, alpha, e.getId());
    }

    // ---- Small ones
    /** Round their wrist, and that's all it's come for. */
    private static void wrist(Canvas c, Active a, float t) {
        Entity e = a.bound(c);
        Vec3 out = flat(a.target().subtract(a.origin())), side = across(out);
        float h = e == null ? a.scale() : e.getBbHeight(), w = e == null ? .6F : e.getBbWidth(), alpha = fade(t, a.piece().ticks, 1, 5), size = clamp(h * .3F, .35F, 1.1F);
        Vec3 at = middle(c, a).add(out.scale(w * .5 + .28)).add(side.scale(-w * .45)).add(0, h * .16, 0);
        hand(c, a, track(t, key(0, 1, at.add(side.scale(-.8 * size)), side, UP, .05, size), key(2, 2, at.add(side.scale(-.14 * size)), side, UP, .8, size), key(14, 8, at.add(side.scale(-.14 * size)).add(0, -.1, 0), side, UP, .85, size)), -1, alpha, smooth(1, 3, t));
    }
    /** One finger: it presses something, or beckons it, or it's somebody's shoulder. */
    private static void finger(Canvas c, Active a, float t) {
        int what = Math.round(a.scale());
        float alpha = fade(t, a.piece().ticks, 1, 4);
        Vec3 home = a.target();
        if (what == 2) {
            // Come here.
            Vec3 at = middle(c, a), in = flat(home.subtract(at));
            float crook = .5F + .5F * sin(t * 1.15F - 1.4F);
            FarHandShape.draw(c, new Pose(at.subtract(in.scale(.55)).add(0, .2, 0), UP, in, .9F, .42F), 1, alpha, 0, arm(c, a), new float[]{.1F + .8F * crook, .92F, .95F, .97F}, .6F);
            return;
        }
        Vec3 there = what == 3 ? middle(c, a).add(flat(home.subtract(a.origin())).scale(-.3)).add(0, .55, 0) : a.origin(), way = what == 3 ? new Vec3(0, -1, 0).add(flat(home.subtract(a.origin())).scale(.7)).normalize() : there.subtract(home).normalize();
        Vec3 face = Math.abs(way.y) > .9 ? perpendicular(way) : new Vec3(0, -1, 0);
        // In, and back; somebody's shoulder gets it twice.
        float push = what == 3 ? Math.max(smooth(1, 3, t) - smooth(4, 6, t), smooth(7, 9, t) - smooth(10, 13, t)) : smooth(0, 3, t) - .8F * smooth(6, 12, t);
        FarHandShape.draw(c, points(there.subtract(way.scale(.5 * (1 - push))), way, face, .42), 1, alpha, 0, arm(c, a), POINTS, .75F);
        if (what == 1 && t > 2.5F) dent(c, there, way.reverse(), .32F, smooth(3, 11, t), alpha);
    }
    /** The flat of it, and on through. */
    private static void slap(Canvas c, Active a, float t) {
        Vec3 dir = way(a), at = a.origin();
        float size = Math.max(.5F, a.scale()), alpha = fade(t, a.piece().ticks, .5F, 6);
        Vec3 up = perpendicular(dir).cross(dir).normalize();
        up = up.y < 0 ? up.reverse() : up;
        Pose hit = new Pose(at.subtract(dir.scale(.3)), dir, up, .06F, size);
        hand(c, a, track(t, new FarHandShape.Key(0, 1, new Pose(at.subtract(dir.scale(1.9 * size)), dir, up.subtract(dir.scale(.5)), .2F, size)), new FarHandShape.Key(SLAP_HIT, 2, hit),
                new FarHandShape.Key(8, 6, new Pose(at.add(dir.scale(1.2 * size)), dir, up.add(dir.scale(.7)), .15F, size))), 1, alpha, 0);
        streaks(c, at.add(dir.scale(-.4 + .15 * t)), dir, 1.6F, size * .45F, alpha, a.seed());
        if (t > SLAP_HIT - .4F) dent(c, at.subtract(dir.scale(.15)), dir.reverse(), .5F + .5F * size, smooth(SLAP_HIT - .4F, 10, t), alpha);
    }

    // ---- Leaning on somebody
    private static void lean(Canvas c, Active a, float t) {
        if (SetPieceClient.superseded(a, a.piece(), c.level.getGameTime())) return;
        Player p = caster(c, a);
        if (p == null) return;
        float alpha = fade(t, a.piece().ticks, a.start() % 2 == 0 ? 2 : 2, 3), far = Math.max(1.5F, a.scale());
        Vec3 dir = p.getViewVector(c.partial), side = across(flat(dir)), at = p.getEyePosition(c.partial).add(dir.scale(far));
        float push = .06F * sin(clock(c) * .9F);
        for (int s = -1; s <= 1; s += 2) hand(c, a, FarHandShape.flat(at.add(side.scale(s * .62)).add(dir.scale(push * s - .1)), dir, 1.05F), s, alpha * .95F, 0);
        if (c.glow()) for (int i = 0; i < 2; i++) { float k = frac(clock(c) * .06F + i * .5F); c.ring(at.add(dir.scale(.1 + .6 * k)), dir, .5F + 1.1F * k, .05F, 0, TWO_PI, BLUSH, alpha * .5F * (1 - k)); }
        stroke(c, new Vec3[]{source(c, a, a.origin()), at.subtract(dir.scale(far * .5)).subtract(0, .15, 0), at.subtract(dir.scale(.4))}, .09F, alpha * .5F, alpha * .1F);
    }
    private static void plough(Canvas c, Active a, float t) {
        Entity e = a.bound(c);
        if (e == null) return;
        Vec3 dir = flat(e.getViewVector(c.partial)), side = across(dir), at = e.getPosition(c.partial).add(dir.scale(1.5)).add(0, .75, 0);
        float alpha = fade(t, a.piece().ticks, 2, 5);
        // The two of them edge to edge, like the front of a plough.
        for (int s = -1; s <= 1; s += 2) hand(c, a, new Pose(at.add(side.scale(s * .5)), dir.add(side.scale(s * .75)), UP.add(side.scale(s * .15)), .04F, 1.05F), s, alpha, 0);
        streaks(c, at, dir, 1.8F, .9F, alpha, e.getId());
        if (((int) t & 1) == 0) for (int s = -1; s <= 1; s += 2) grit(c, at.add(side.scale(s * .9)).subtract(0, .7, 0), side.scale(s).add(UP), .9F, t % 6, alpha, (int) (t / 6) + s);
    }

    // ---- Two of them, and shut
    /** {@code who} says which sides are only a palm: one that's got somebody, or something, in it is drawn by whatever's in it. */
    private static void clap(Canvas c, Active a, float t) {
        int who = (int) (a.scale() / 8);
        float size = a.scale() - who * 8, alpha = fade(t, a.piece().ticks, 1, 6), open = clapOpen(t);
        Entity on = a.bound(c);
        Vec3 across = way(a), at = on != null ? middle(c, a) : a.origin();
        Vec3 up = Math.abs(across.y) > .8 ? flat(source(c, a, at.add(0, 0, 1)).subtract(at)) : UP;
        for (int s = -1; s <= 1; s += 2) if ((who & (s > 0 ? 1 : 2)) != 0) {
            Vec3 out = across.scale(s);
            hand(c, a, new Pose(at.add(out.scale(size * (.14 + 2.4 * open))), out.reverse(), up.add(out.scale(.35 * open)), .02F + .1F * open, size), s, alpha, 0);
            if (t < CLAP_HIT) streaks(c, at.add(out.scale(size * 2.4 * open)), out.reverse(), 1.4F * size, size * .5F, alpha * .8F, a.seed() + s);
        }
        if (t < CLAP_HIT) return;
        float k = smooth(CLAP_HIT, a.piece().ticks, t), gone = 1 - k;
        dent(c, at, across, size * 1.5F, k, alpha);
        if (c.glow()) c.glow(at, size * (1 - smooth(CLAP_HIT, CLAP_HIT + 4, t)), CORE, .7F * gone);
    }
    private static void thunder(Canvas c, Active a, float t) {
        Vec3 across = way(a), at = a.origin();
        float life = a.piece().ticks, alpha = fade(t, life, .5F, 14), k = smooth(0, 14, t), r = a.scale();
        for (int s = -1; s <= 1; s += 2) hand(c, a, new Pose(at.add(across.scale(s * (.3 + .8 * smooth(2, 12, t)))), across.scale(-s), UP.add(across.scale(s * .3 * k)), .05F, 1.7F), s, alpha * (1 - smooth(4, 14, t)), 0);
        for (int i = 0; i < 3; i++) {
            float u = smooth(i * 2.5F, i * 2.5F + 13, t), b = alpha * (1 - u) * (1 - i * .25F);
            Vec3 ground = at.subtract(0, at.y - a.origin().y + .9, 0);
            if (i == 0) for (int q = 0; q < 8 && !minimal(); q++) { float ang = q * TWO_PI / 8; grit(c, ground.add(cos(ang) * r * u, 0, sin(ang) * r * u), new Vec3(cos(ang), 1, sin(ang)), 1.1F, t, b, q * 7); }
        }
        WindArt.gust(c, at.subtract(0, .85, 0), UP, r, t, a.seed() + 3);
        if (c.glow()) c.glow(at, 2.6F * (1 - smooth(0, 5, t)), CORE, .9F);
        Radiance.hoop(c, at, UP, r * (.2F + .9F * k), .5F, 0, TWO_PI, BLUSH, .8F * alpha * (1 - k), .4F, .4F, .3F);
    }
    /** From both sides, along the ground, and everybody between them comes too. */
    private static void sweep(Canvas c, Active a, float t) {
        Entity e = a.bound(c);
        Vec3 dir = e == null ? way(a) : flat(e.getViewVector(c.partial)), side = across(dir), at = feet(c, a);
        float k = smooth(0, SWEEPS, t), alpha = fade(t, a.piece().ticks, 2, 4);
        for (int s = -1; s <= 1; s += 2) {
            Vec3 there = at.add(side.scale(s * Mth.lerp(k, SWEEP_WIDE + .6, 1.1))).add(dir.scale(Mth.lerp(k, SWEEP_FAR * .8, 3.2))).add(0, .75, 0), in = side.scale(-s).subtract(dir.scale(.6 * (1 - k)));
            hand(c, a, new Pose(there, in, dir.scale(-.35).add(0, .4, 0).add(side.scale(-s * .2)), .22F, 1.5F), -s, alpha, .15F);
            streaks(c, there, in, 2, .7F, alpha * .8F, a.seed() + s);
            if (((int) t & 1) == 0) grit(c, there.subtract(0, .7, 0), UP.add(in), .8F, t % 5, alpha, (int) t / 5 + s);
        }
    }
    /** Off it comes, and home. */
    private static void strip(Canvas c, Active a, float t) {
        Vec3 at = middle(c, a), home = source(c, a, a.target()), in = home.subtract(at).normalize();
        float size = clamp(a.scale() * .6F, .5F, 1.4F), alpha = fade(t, a.piece().ticks, 1, 4);
        Vec3 side = across(flat(in));
        Pose on = new Pose(at.add(in.scale(.4)), in.reverse(), side, .1F, size), off = new Pose(at.add(in.scale(1.5)), in.reverse(), side, .85F, size);
        for (int s = -1; s <= 1; s += 2) {
            Vec3 aside = side.scale(s * .32 * size);
            Pose from = new Pose(on.at().add(aside), on.face(), side.scale(s).add(UP.scale(.3)), .05F, size), to = new Pose(off.at().add(aside), off.face(), side.scale(s).add(UP.scale(.3)), .9F, size);
            hand(c, a, track(t, new FarHandShape.Key(0, 1, from.by(in.scale(.5))), new FarHandShape.Key(2, 2, from.curl(.75F)), new FarHandShape.Key(6, 3, to), new FarHandShape.Key(14, 8, to.by(in.scale(1.2)))), -s, alpha, smooth(1, 3, t));
        }
        if (t > 3) { streaks(c, at.add(in.scale(1.4)), in, 1.5F, .4F, alpha, a.seed()); dent(c, at.add(in.scale(.3)), in, .7F, smooth(3, 12, t), alpha); }
    }

    // ---- More than two things
    private static void juggle(Canvas c, Active a, float t) {
        Entity e = a.bound(c);
        if (e == null || SetPieceClient.superseded(a, a.piece(), c.level.getGameTime())) return;
        Vec3 at = e.getPosition(c.partial), dir = KineticGeometry.ahead(e.getViewYRot(c.partial)), r = across(dir);
        float alpha = held(a, t), beat = clock(c) * TWO_PI / 13.3F;
        // One throws as the other one catches.
        for (int s = -1; s <= 1; s += 2) {
            float k = beat + (s > 0 ? 0 : PI), up = sin(k);
            Vec3 there = at.add(r.scale(s * (JUGGLE_WIDE - .25 * cos(k)))).add(0, 1.0 + .28 * up, 0);
            hand(c, a, new Pose(there, UP.add(r.scale(-s * .25 * up)), dir, .3F - .22F * Math.max(0, up), .85F), s, alpha, 0);
        }
    }
    private static void row(Canvas c, Active a, float t) {
        Vec3 across = way(a), at = a.origin(), face = across(across).reverse();
        float n = Math.max(1, a.scale()), alpha = fade(t, a.piece().ticks, 2, 6), wide = n * .75F + .5F;
        // Pushed together from both ends; then one of them goes along the top, patting every one of them down.
        for (int s = -1; s <= 1; s += 2) {
            Vec3 out = across.scale(s), end = at.add(out.scale(wide)).add(0, .9, 0);
            if (s < 0 && t > 15) {
                float k = smooth(15, 28, t), hop = Math.abs(sin(k * n * PI));
                hand(c, a, new Pose(at.add(across.scale(Mth.lerp(k, -wide, wide))).add(0, 2.1 + .25 * hop, 0), UP.reverse(), face, .05F, .6F), s, alpha, 0);
            } else hand(c, a, new Pose(end.add(out.scale(1.4 * (1 - smooth(2, 12, t)))), out.reverse(), UP, .05F, 1.1F), s, alpha * (1 - smooth(16, 22, t)), 0);
        }
    }

    // ---- Holding somebody still
    private static void pin(Canvas c, Active a, float t) {
        Entity e = a.bound(c);
        if (e == null) return;
        Vec3 dir = way(a).reverse(), at = middle(c, a);
        float alpha = held(a, t), size = Math.max(.7F, a.scale() * .85F);
        Vec3 press = at.subtract(dir.scale(e.getBbWidth() * .5 + .1 - .03 * sin(clock(c) * 1.1F)));
        // The heel of it on their chest and a thumb either side of nothing: it isn't even trying.
        hand(c, a, FarHandShape.flat(press, dir, size).curl(.14F), 1, alpha, .5F);
    }
    private static void roundUp(Canvas c, Active a, float t) {
        float r = a.scale(), alpha = held(a, t), clock = clock(c);
        for (int s = -1; s <= 1; s += 2) {
            Vec3 out = new Vec3(s, 0, 0);
            float breathe = .06F * sin(clock * .25F + s);
            hand(c, a, new Pose(a.origin().add(out.scale(r * .62 + breathe)).add(0, 1.1, 0), out.reverse(), new Vec3(-s * .15, .55, .8), .42F, 2.1F), s, alpha, .3F);
        }
        if (c.soft()) c.disc(a.origin().add(0, .06, 0), UP, r * .8F, SHADOW, alpha * .3F, 0);
    }
    /** Up with them, or (2) down. */
    private static void pop(Canvas c, Active a, float t) {
        Entity e = a.bound(c);
        boolean down = a.scale() > 1.5F;
        float h = e == null ? 1.8F : e.getBbHeight(), w = e == null ? .6F : e.getBbWidth(), alpha = fade(t, a.piece().ticks, .5F, 5), size = e == null ? .6F : Math.max(.7F, handScale(w, h) * .8F);
        Vec3 feet = feet(c, a), ahead = flat(source(c, a, a.origin().add(0, 0, 1)).subtract(a.origin()));
        Pose at = down ? new Pose(feet.add(0, h + .12 + .5 * (1 - smooth(0, 2, t)), 0), UP.reverse(), ahead, .05F, size) : new Pose(feet.add(0, -.12 - .4 * smooth(3, 10, t), 0), UP, ahead.reverse(), .12F, size);
        hand(c, a, at, 1, alpha, 0);
        streaks(c, feet.add(0, h * .5, 0), down ? UP.reverse() : UP, 2, w * .6F + .2F, alpha * .8F, a.seed());
        dent(c, feet.add(0, down ? h : 0, 0), UP, .4F + w, smooth(0, 9, t), alpha);
    }

    // ---- Getting about
    /** Their own palm: under both feet, or in the small of the back. */
    private static void step(Canvas c, Active a, float t) {
        Vec3 dir = way(a);
        boolean up = dir.y > .8;
        float alpha = fade(t, a.piece().ticks, .5F, 8);
        Pose at = up ? new Pose(a.origin().subtract(0, .1, 0), UP, flat(source(c, a, a.origin()).subtract(a.origin())), .06F, 1.05F) : FarHandShape.flat(a.origin().subtract(dir.scale(.55)), dir, .95F);
        hand(c, a, at.by(dir.scale(.35 * smooth(0, 2, t) - .2 * smooth(3, 12, t))), 1, alpha, 0);
        dent(c, a.origin(), dir, 1.1F, smooth(0, 12, t), alpha);
    }
    /** Under them, the way you'd carry a cup you'd filled too full. */
    private static void levitate(Canvas c, Active a, float t) {
        Entity e = a.bound(c);
        if (e == null || SetPieceClient.superseded(a, a.piece(), c.level.getGameTime())) return;
        float alpha = held(a, t), clock = clock(c);
        boolean mine = e == Minecraft.getInstance().player && Minecraft.getInstance().options.getCameraType() == CameraType.FIRST_PERSON;
        Vec3 f = KineticGeometry.ahead(e.getViewYRot(c.partial)), at = e.getPosition(c.partial).add(0, -.02 + .02 * sin(clock * .12F), 0).add(f.scale(.05));
        hand(c, a, new Pose(at, UP, f, .22F + .03F * sin(clock * .1F), 1.05F * Math.max(.7F, a.scale())), 1, alpha * (mine ? .7F : 1), .12F);
    }
    private static void cushion(Canvas c, Active a, float t) {
        Entity e = a.bound(c);
        float alpha = fade(t, a.piece().ticks, 1, 8), size = Math.max(.9F, a.scale());
        Vec3 at = feet(c, a), f = e == null ? new Vec3(0, 0, 1) : KineticGeometry.ahead(e.getViewYRot(c.partial));
        hand(c, a, new Pose(at.subtract(0, .14 + .3 * smooth(0, 4, t) - .25 * smooth(4, 12, t), 0), UP, f, .12F + .3F * smooth(0, 3, t) - .3F * smooth(8, 14, t), size), 1, alpha, .15F);
        dent(c, at, UP, size * 1.1F, smooth(0, 12, t), alpha);
    }
    private static void haul(Canvas c, Active a, float t) {
        boolean letGo = a.scale() >= 1.5F;
        if (!letGo && SetPieceClient.superseded(a, a.piece(), c.level.getGameTime())) return;
        Entity bound = a.bound(c);
        Player p = caster(c, a);
        boolean foe = bound != null && bound != p;
        Vec3 grip = foe && bound.isAlive() ? middle(c, a) : a.origin(), normal = way(a);
        float life = a.piece().ticks, clock = clock(c), alpha = letGo ? fade(t, life, .5F, 8) : held(a, t), open = letGo ? smooth(0, 5, t) : 0;
        Vec3 home = p != null ? hand(c, p, .62) : grip.add(normal.scale(3)), out = home.distanceToSqr(grip) < 1e-4 ? normal : home.subtract(grip).normalize();
        float size = foe ? Math.max(.8F, handScale(bound.getBbWidth(), bound.getBbHeight()) * .8F) : .85F;
        Vec3 at, along, palm;
        if (foe) { palm = out.reverse(); along = across(flat(out)); at = grip.add(out.scale(bound.getBbWidth() * .5 + .1)); }
        else {
            // Flat to the face of it, with the fingers over whatever edge there is: up a wall, or away from them on a floor.
            palm = normal.reverse();
            Vec3 up = Math.abs(normal.y) > .7 ? flat(out).reverse() : UP;
            along = up.subtract(normal.scale(up.dot(normal))).normalize();
            at = grip.add(normal.scale(.1 + .4 * open));
        }
        hand(c, a, new Pose(at, palm, along, (foe ? .75F : .5F) * (1 - open), size), 1, alpha * (letGo ? 1 - smooth(3, 8, t) : 1), .8F * (1 - open));
        // The rope between that hand and theirs: tight while it's pulling, slack while they're only hanging there, and back like a tape measure.
        boolean moving = p != null && p.getDeltaMovement().lengthSqr() > .04;
        Vec3 far = letGo ? at.lerp(home, smooth(0, 4, t)) : at;
        double sag = letGo ? 0 : moving ? .05 * Math.sin(clock * 1.3) : Math.min(.9, home.distanceTo(far) * .08);
        Vec3[] rope = new Vec3[7];
        for (int i = 0; i < 7; i++) { float u = i / 6F; rope[i] = home.lerp(far, u).subtract(0, sag * 4 * u * (1 - u), 0); }
        stroke(c, rope, .06F, alpha * .7F, alpha * .5F);
        if (moving && !letGo) streaks(c, p.getPosition(c.partial).add(0, 1, 0), p.getDeltaMovement(), 1.8F, .45F, alpha, p.getId());
        if (letGo && t < 6 && !foe) dent(c, grip, normal, .7F, smooth(0, 6, t), alpha);
    }
    /** One under each side of it. It's only holding it up while there's nothing else to. */
    private static void sedan(Canvas c, Active a, float t) {
        Entity boat = a.bound(c);
        if (boat == null || SetPieceClient.superseded(a, a.piece(), c.level.getGameTime())) return;
        float up = a.scale(), alpha = held(a, t) * (.55F + .45F * Math.min(1, up)), sway = .03F * sin(clock(c) * .13F);
        Vec3 f = KineticGeometry.ahead(boat.getViewYRot(c.partial)), r = across(f), at = boat.getPosition(c.partial);
        for (int s = -1; s <= 1; s += 2) hand(c, a, new Pose(at.add(r.scale(s * .62)).add(0, .02 + sway * s, 0), UP.subtract(r.scale(s * .5)), f, .3F, 1.25F), s, alpha, .25F);
        if (up > .5F && boat.getDeltaMovement().horizontalDistanceSqr() > .06) streaks(c, at.add(0, .3, 0), boat.getDeltaMovement(), 2.2F, .9F, alpha * .8F, boat.getId());
    }

    // ---- The skills
    private static void flick(Canvas c, Active a, float t) {
        float travel = Math.max(1, a.scale()), life = a.piece().ticks, alpha = fade(t, life, .5F, 6);
        Vec3 struck = a.target(), from = source(c, a, a.origin()), way = struck.subtract(from);
        if (way.lengthSqr() < 1e-3) return;
        Vec3 dir = way.normalize(), side = perpendicular(dir);
        ripple(c, from, struck, clamp(t / travel, 0, 1), alpha * (1 - smooth(travel, travel + 2, t)));
        // It's there before the flick is: one finger, held back by a thumb.
        flicked(c, a, struck, dir, side, .62F, t - travel, alpha * smooth(0, travel, t));
        if (t >= travel - .5F) { dent(c, struck, dir.reverse(), .8F, smooth(travel, life, t), alpha); streaks(c, struck, dir, 1.8F, .25F, alpha * (1 - smooth(travel, life, t)), a.seed()); }
    }
    /** A finger cocked against a thumb until {@code t} gets to 0, and then not. */
    static void flicked(Canvas c, Active a, Vec3 struck, Vec3 dir, Vec3 side, float size, float t, float alpha) {
        float snap = smooth(-.6F, .5F, t);
        Pose h = new Pose(struck.subtract(dir.scale((.62 + .2 * (1 - snap)) * size)).subtract(0, .42 * size, 0), dir, UP.add(dir.scale(.1)), .5F, size);
        FarHandShape.draw(c, h, 1, alpha * (1 - smooth(4, 9, t)), 0, a == null ? 1 : arm(c, a), new float[]{Mth.lerp(snap, .82F, -.35F), .82F, .9F, .95F}, Mth.lerp(snap, .85F, .3F));
    }
    /** The haul, the hang and the drop, over a ring that's full when it starts to come down. */
    private static void skyfall(Canvas c, Active a, float t) {
        Vec3 drop = a.origin();
        float r = Math.max(2, a.scale()), life = a.piece().ticks, alpha = fade(t, life, 2, 10), clock = clock(c);
        int impact = SKYFALL_IMPACT, hang = SKYFALL_HAUL + SKYFALL_HANG;
        if (t < impact + 1) lands(c, drop, r, skyfallWarning(t), alpha);
        Entity body = a.bound(c);
        if (t < impact && body != null && body.isAlive()) {
            Vec3 feet = body.getPosition(c.partial), out = flat(source(c, a, drop.add(0, 0, 1)).subtract(drop)), side = across(out);
            float h = body.getBbHeight(), w = body.getBbWidth(), size = Math.max(1, handScale(w, h));
            if (t < hang) {
                // By the scruff of the neck, and up.
                float shut = smooth(0, 4, t), shake = t > SKYFALL_HAUL ? .05F * sin(clock * 2.4F) : 0;
                hand(c, a, FarHandShape.round(feet.add(side.scale(shake)).add(0, h * .5, 0), side, out, w, h, .1 + .5 * shut).size(size * .85F), 1, alpha, shut);
                streaks(c, feet.add(0, h * .5, 0), UP, 2.5F * (1 - smooth(SKYFALL_HAUL - 6, SKYFALL_HAUL, t)), w + .2F, alpha, body.getId());
            } else {
                hand(c, a, new Pose(feet.add(0, h + .2, 0), UP.reverse(), out, .08F, size * 1.25F), 1, alpha, 0);
                streaks(c, feet.add(0, h * .5, 0), UP.reverse(), 5, w + .3F, alpha, body.getId());
            }
        }
        if (t < impact) return;
        float k = smooth(impact, life, t);
        Vec3 ground = drop.add(0, .07, 0);
        dent(c, ground, UP, r * 1.5F, k, alpha);
        grit(c, ground, UP, 3.5F, t - impact, alpha, a.seed());
        if (c.soft() && !minimal()) for (int i = 0; i < 6; i++) {
            float ang = i * TWO_PI / 6 + hash(a.seed(), i) * .6F;
            double out = r * (.4 + .7 * k);
            c.cloud(ground.add(cos(ang) * out, .3 + .25 * k, sin(ang) * out), .7F + .6F * k, .45F + .3F * k, .7F + .6F * k, i & 3, (t - impact) * .08F, alpha * .45F * (1 - smooth(impact + 6, life, t)), Shades.smoke(c, DUST, 0));
        }
        if (c.glow()) c.glow(ground.add(0, .4, 0), r * .5F * (1 - .5F * smooth(impact, impact + 4, t)), CORE, alpha * .7F * (1 - smooth(impact, impact + 4, t)));
    }
    /** Till when the pair by their shoulders isn't there: these are them. */
    static final float WOKEN = KineticMotion.AWAKENED + 42;
    /**
     * They weren't there a moment ago. Two palms press themselves into the ground, push up out of it, and look at themselves; hold up when they do, a beat
     * behind; and when they throw theirs up, so do these, and everything goes with them.
     */
    private static void wake(Canvas c, Active a, float t) {
        Entity e = a.bound(c);
        if (e == null || !e.isAlive()) return;
        if (e.getId() != a.seed()) { holds(c, a, e, t); return; }
        float whole = KineticMotion.AWAKENED, flung = whole + 28, clock = clock(c), shakes = smooth(20, whole, t) * (t < whole ? 1 : 0);
        Vec3 f = KineticGeometry.ahead(e instanceof LivingEntity l ? Mth.rotLerp(c.partial, l.yBodyRotO, l.yBodyRot) : e.getViewYRot(c.partial)), r = across(f), at = e.getPosition(c.partial);
        int right = e instanceof Player p && p.getMainArm() == HumanoidArm.LEFT ? -1 : 1;
        for (int s = -1; s <= 1; s += 2) {
            boolean main = s == right;
            // One's a little later than the other, all the way through.
            float n = t - (main ? 0 : 2.5F);
            Vec3 side = r.scale(s), ground = at.add(side.scale(1.05)).add(f.scale(.25)).add(0, .06, 0), shake = new Vec3(0, .05 * sin(t * 2.7F + s), 0).add(side.scale(.04 * sin(t * 3.3F))).scale(shakes);
            Vec3 up = at.add(side.scale(1.9 + .2 * sin(clock * .2F + s))).add(f.scale(.3)).add(0, 2.7 + .15 * sin(clock * .27F + s * 2), 0);
            Pose pressed = new Pose(ground.add(0, .1, 0), UP.reverse(), f, .05F, 1.15F), pushes = new Pose(ground.add(0, .55, 0), UP.reverse().add(f.scale(.3)), f.add(UP.scale(.6)), .3F, 1.05F);
            Pose looks = new Pose(at.add(side.scale(.95)).add(f.scale(.45)).add(0, main ? 1.35 : 1.15, 0), f.reverse().add(side.scale(-.4)), UP.add(side.scale(.12)), .12F + .55F * (.5F + .5F * sin(n * .55F)) * (1 - smooth(25, 29, n)), .8F);
            // Theirs is up in front of them by now; so's this.
            Pose copies = new Pose(at.add(side.scale(main ? .85 : 1)).add(f.scale(main ? .85 : .3)).add(0, main ? 1.75 : 1.1, 0).add(shake), main ? f : UP, main ? UP.add(side.scale(.1)) : f.add(side.scale(.3)), .1F, main ? 1 : .85F);
            Pose thrown = new Pose(up, UP, side.scale(.5).add(f), .16F, 2.1F), out = new Pose(up.add(side.scale(1.6)).add(0, -.9, 0), side, f.scale(.4).add(UP), .02F, 2), home = new Pose(at.add(side.scale(.8)).subtract(f.scale(.3)).add(0, 1.6, 0), f, UP, .25F, .5F);
            hand(c, a, track(n, new FarHandShape.Key(0, 1, pressed), new FarHandShape.Key(9, 6, pushes), new FarHandShape.Key(15, 6, looks), new FarHandShape.Key(28, 5, copies), new FarHandShape.Key(whole, 2.5F, thrown), new FarHandShape.Key(flung, 3, out), new FarHandShape.Key(flung + 6, 8, home)),
                    -s, smooth(3, 11, n) * (1 - smooth(WOKEN - 3, WOKEN, t)), smooth(whole, whole + 3, n) * (1 - smooth(flung, flung + 3, n)));
            // Where it pressed. There's nothing there, and the grass is flat.
            if (n < 30) dent(c, ground, UP, .95F, smooth(0, 26, n), smooth(0, 3, n) * (1 - smooth(20, 30, n)));
            if (n > 8 && n < 22) grit(c, ground, UP, .7F, n - 8, 1 - smooth(16, 22, n), a.seed() + s);
            if (t >= whole && t < whole + 8) streaks(c, up.subtract(0, 1, 0), UP, 3, .8F, 1 - smooth(whole + 4, whole + 8, t), a.seed() + s);
            if (t >= flung && t < flung + 8) streaks(c, up.add(side.scale(1.2)), side, 2.6F, .9F, 1 - smooth(flung + 4, flung + 8, t), a.seed() - s);
        }
        if (t >= whole && t < whole + 16) { prints(c, at.add(0, .07, 0), 2.4F, 8, 1.05F, smooth(whole, whole + 16, t), 1, (float) Math.atan2(f.z, f.x)); grit(c, at.add(0, .1, 0), UP, 2.5F, t - whole, 1 - smooth(whole + 8, whole + 16, t), a.seed()); }
        if (t >= flung && t < flung + 16) prints(c, at.add(0, .08, 0), 5.2F, 13, 1.5F, smooth(flung, flung + 16, t), 1, (float) Math.atan2(f.z, f.x));
    }
    /** And it's got one of its own under it. */
    private static void holds(Canvas c, Active a, Entity e, float t) {
        float lasts = a.scale() * 10;
        if (t > lasts + 4) return;
        float h = e.getBbHeight(), w = e.getBbWidth(), alpha = fade(t, lasts + 4, 2, 4), shut = smooth(0, 5, t) * (1 - smooth(lasts - 2, lasts + 2, t));
        Vec3 at = e.getPosition(c.partial), out = flat(at.subtract(source(c, a, at.add(0, 0, 1))));
        hand(c, a, new Pose(at.subtract(0, .12 + .5 * (1 - smooth(0, 4, t)), 0), UP, out, .1F + .3F * shut, Math.max(.5F, handScale(w, Math.min(h, w * 1.4F)) * 1.1F)), 1, alpha, shut);
        if (t < 7) streaks(c, at.add(0, h * .5, 0), UP, 1.4F, w + .2F, alpha, e.getId());
    }
    /** One on each of their wrists. It's a long way off for anybody who meant to use those. */
    private static void handsUp(Canvas c, Active a, float t) {
        Entity e = a.bound(c);
        float lasts = a.scale() * 20;
        if (e == null || !e.isAlive() || t > lasts + 4) return;
        float alpha = fade(t, lasts + 4, 1, 5), h = e.getBbHeight(), w = e.getBbWidth(), up = smooth(0, 4, t), size = clamp(w * .6F, .28F, .9F);
        Vec3 f = KineticGeometry.ahead(e instanceof LivingEntity l ? Mth.rotLerp(c.partial, l.yBodyRotO, l.yBodyRot) : e.getViewYRot(c.partial)), r = across(f), at = e.getPosition(c.partial);
        for (int s = -1; s <= 1; s += 2)
            hand(c, a, new Pose(at.add(r.scale(s * (w * .55 + .1))).add(f.scale(.12)).add(0, h * Mth.lerp(up, .55, 1.06) + .03 * sin(clock(c) * .7F + s), 0), r.scale(-s), f.reverse().scale(.6).add(UP.scale(.5)), .15F + .7F * up, size), s, alpha, up);
    }
    /** Nothing weighs anything, over everything two very big hands are under. */
    private static void weightless(Canvas c, Active a, float t) {
        if (SetPieceClient.superseded(a, a.piece(), c.level.getGameTime())) return;
        float r = a.scale(), alpha = held(a, t), clock = clock(c);
        Vec3 at = a.origin(), out = flat(source(c, a, at.add(0, 0, 1)).subtract(at)), side = across(out);
        for (int s = -1; s <= 1; s += 2) hand(c, a, new Pose(at.add(side.scale(s * r * .5)).add(0, .35 + .1 * sin(clock * .1F + s), 0), UP.subtract(side.scale(s * .3)), out.reverse(), .2F, 2.9F), s, alpha * .8F, 0);
        if (c.soft()) c.disc(at.add(0, .06, 0), UP, r, ORCHID, 0, alpha * .3F);
        // Whatever was lying about has got up as well.
        int n = minimal() ? 8 : 22;
        if (c.solid()) for (int i = 0; i < n; i++) {
            float ang = hash(7, i) * TWO_PI, d = r * .95F * Mth.sqrt(hash(9, i)), rise = frac(hash(11, i) + clock * .004F);
            float chip = (.05F + .07F * hash(13, i)) * fade(rise, 1, .15F, .2F);
            c.box(at.add(cos(ang) * d, .2 + rise * 4.5, sin(ang) * d), chip, chip * .8F, chip, clock * .03F + i, clock * .021F, i, i % 3 == 0 ? DUST : STONE, 1);
        }
    }
    /** From one hand to the other, over the top. */
    private static void catchMe(Canvas c, Active a, float t) {
        Entity e = a.bound(c);
        float takes = Math.max(6, a.scale()), alpha = fade(t, takes + 6, 1, 5);
        Vec3 from = a.origin(), to = a.target(), f = flat(to.subtract(from));
        if (t > takes + 6) return;
        lands(c, to, 1.1F, t / takes, 1 - smooth(takes, takes + 4, t));
        hand(c, a, track(t, key(0, 1, from.subtract(0, .12, 0), UP, f, .3, 1.15), key(3, 3, from.add(0, .8, 0).add(f.scale(.5)), UP.add(f.scale(.7)), f, 0, 1.15), key(9, 6, from.add(0, .5, 0), UP, f, .2, 1.1)), 1, alpha * (1 - smooth(6, 11, t)), 0);
        float in = smooth(takes - 5, takes, t);
        hand(c, a, new Pose(to.add(0, .55 - .55 * smooth(takes, takes + 4, t), 0), UP, f.reverse(), .08F + .35F * smooth(takes - 1, takes + 2, t), 1.15F), -1, in * (1 - smooth(takes + 3, takes + 6, t)), 0);
        if (e != null && t < takes) streaks(c, middle(c, a), e.getDeltaMovement().lengthSqr() > .01 ? e.getDeltaMovement() : f, 2.6F, .5F, alpha, e.getId());
    }

    // ---- With somebody else
    private static void lump(Canvas c, Vec3 at, float r, float roll, Vec3 way) {
        if (!c.solid()) return;
        float yaw = (float) Math.atan2(-way.x, way.z);
        for (int i = 0; i < 3; i++) c.block((i == 1 ? Blocks.PACKED_ICE : Blocks.SNOW_BLOCK).defaultBlockState(), at.add(0, .02 * i, 0), r * (.78F - .04F * i), r * (.78F - .04F * i), r * (.78F - .04F * i), yaw + i * .9F, roll + i * .8F, i * .75F);
    }
    private static void snowball(Canvas c, Active a, float t) {
        if (SetPieceClient.superseded(a, a.piece(), c.level.getGameTime())) return;
        Vec3 way = flat(a.target().subtract(a.origin())), side = across(way), at = a.origin().add(way.scale(t * .28));
        float r = a.scale() * .5F, clock = clock(c), alpha = held(a, t);
        lump(c, at, r, clock * .3F / Math.max(.6F, r), way);
        // Pat, pat: one of them, and then the other.
        for (int s = -1; s <= 1; s += 2) {
            float k = .5F + .5F * sin(clock * .55F + (s > 0 ? 0 : PI));
            hand(c, a, new Pose(at.subtract(way.scale(r * (.75 + .3 * k))).add(side.scale(s * r * .5)).add(0, r * (.5 + .4 * k), 0), way.subtract(0, .5, 0), UP.add(way.scale(.5)), .15F, .9F + .25F * r), s, alpha, 0);
        }
        grit(c, at.subtract(0, r * .9, 0).subtract(way.scale(r)), way.reverse().add(0, .5, 0), 1, t, alpha, (int) clock / 6);
    }
    private static void burst(Canvas c, Active a, float t) {
        float r = a.scale(), life = a.piece().ticks, alpha = fade(t, life, 0, 12);
        Vec3 way = way(a), at = a.origin();
        if (c.solid()) for (int i = 0; i < (minimal() ? 6 : 16); i++) {
            float ang = hash(3, i) * TWO_PI, up = .1F + .3F * hash(5, i), out = .12F + .2F * hash(6, i), chip = r * (.07F + .1F * hash(8, i)) * (1 - smooth(14, life, t));
            Vec3 p = at.add(cos(ang) * out * t + way.x * .16 * t, up * t - .018 * t * t, sin(ang) * out * t + way.z * .16 * t);
            c.block((i % 4 == 0 ? Blocks.PACKED_ICE : Blocks.SNOW_BLOCK).defaultBlockState(), p, chip, chip, chip, i + t * .2F, t * .3F, i);
        }
        dent(c, at.subtract(0, r * .45, 0), UP, r * 2.2F, smooth(0, 16, t), alpha);
        if (c.soft() && !minimal()) for (int i = 0; i < 5; i++) { float ang = i * TWO_PI / 5; c.cloud(at.add(cos(ang) * r * (.3 + .06 * t), .1 * i, sin(ang) * r * (.3 + .06 * t)), .8F + .06F * t, .6F, .8F + .06F * t, i & 3, t * .06F, alpha * .5F, Shades.smoke(c, rgb(0xF0F6FA), 0)); }
    }
    /** By the ankles, round and round, and off. */
    private static void hammer(Canvas c, Active a, float t) {
        Entity e = a.bound(c);
        Player p = caster(c, a);
        if (e == null || p == null || t > a.scale() + 5) return;
        float alpha = fade(t, a.scale() + 5, 1, 5);
        Vec3 hub = p.getPosition(c.partial).add(0, 1.2, 0), at = middle(c, a), out = at.subtract(hub), flat = flat(out), on = across(flat);
        Vec3 fist = at.subtract(flat.scale(.75));
        hand(c, a, new Pose(fist, on, UP, .85F * (1 - smooth(a.scale(), a.scale() + 3, t)), .75F), 1, alpha, 1);
        stroke(c, new Vec3[]{hand(c, p, .62), hub.lerp(fist, .5), fist}, .09F, alpha * .7F, alpha * .7F);
        double far = out.horizontalDistance();
        float now = (float) Math.atan2(out.z, out.x), k = smooth(4, a.scale(), t);
        if (!c.solid()) c.ring(hub.add(0, out.y, 0), UP, (float) far, .3F * k, now - 1.9F * k, now, BLUSH, alpha * .3F);
    }

    // ---- Things you find out
    /** Two hands in front of a light, and what's on the wall is a rabbit. */
    private static void shadows(Canvas c, Active a, float t) {
        Vec3 n = way(a), side = Math.abs(n.y) > .8 ? new Vec3(1, 0, 0) : UP.cross(n).normalize(), up = n.cross(side).normalize(), at = a.origin().add(n.scale(.04));
        float alpha = fade(t, a.piece().ticks, 6, 6), ear = .12F * Math.max(0, sin(t * .7F)), nose = .02F * sin(t * 1.9F), hop = Math.abs(sin(t * .22F)) * .14F;
        if (c.soft()) {
            float[] dark = rgb(0x120A14);
            Vec3 head = at.add(side.scale(.38)).add(up.scale(.42 + hop)), body = at.subtract(side.scale(.25)).add(up.scale(.05 + hop * .6));
            c.disc(body, n, .52F, dark, .62F * alpha, .55F * alpha); c.disc(body.subtract(side.scale(.42)).add(up.scale(.02)), n, .17F, dark, .6F * alpha, .5F * alpha);
            c.disc(head, n, .3F, dark, .62F * alpha, .55F * alpha); c.disc(head.add(side.scale(.24 + nose)).subtract(up.scale(.05)), n, .13F, dark, .6F * alpha, .5F * alpha);
            c.ribbon(new Vec3[]{head.add(up.scale(.2)), head.add(up.scale(.55)).subtract(side.scale(.06)), head.add(up.scale(.92 - ear)).subtract(side.scale(.18 + ear))}, new float[]{.14F, .2F, .06F}, dark, new float[]{.6F * alpha, .6F * alpha, .55F * alpha});
            c.ribbon(new Vec3[]{head.add(up.scale(.2)).subtract(side.scale(.1)), head.add(up.scale(.5)).subtract(side.scale(.26)), head.add(up.scale(.8)).subtract(side.scale(.48))}, new float[]{.13F, .18F, .05F}, dark, new float[]{.6F * alpha, .6F * alpha, .55F * alpha});
        }
        // And there's how it's done.
        Vec3 mid = at.add(n.scale(1.5));
        FarHandShape.draw(c, new Pose(mid.add(side.scale(.2)), side.scale(-1), up, .3F, .55F), 1, alpha * .8F, 0, 1, new float[]{ear * 2, .05F + ear, .95F, .95F}, .8F);
        FarHandShape.draw(c, new Pose(mid.subtract(side.scale(.12)).subtract(up.scale(.15)), side, up.scale(.3).subtract(side.scale(.4)), .55F, .55F), -1, alpha * .8F, 0, 1);
    }
    private static void sling(Canvas c, Active a, float t) {
        boolean gone = a.scale() >= 2;
        if (!gone && SetPieceClient.superseded(a, a.piece(), c.level.getGameTime())) return;
        float pull = gone ? (a.scale() - 2) * (1 - smooth(0, 1.5F, t)) : a.scale(), alpha = gone ? fade(t, a.piece().ticks, 0, 8) : held(a, t);
        Vec3 aim = way(a), side = across(flat(aim)), at = a.origin(), back = at.subtract(aim.scale(.3 + 2.1 * pull - (gone ? 1.1 * sin(Math.min(PI, t)) : 0)));
        Entity e = a.bound(c);
        if (!gone && e != null) back = middle(c, a);
        for (int s = -1; s <= 1; s += 2) {
            Vec3 post = at.add(side.scale(s * 1.15)).add(aim.scale(.35 + .1 * pull));
            // Two fingers up, and the rest of it's the handle.
            FarHandShape.draw(c, new Pose(post, side.scale(-s), UP, .6F, .95F), s, alpha, .3F, arm(c, a), new float[]{.05F, .05F, .9F, .95F}, .8F);
            stroke(c, new Vec3[]{post.add(0, .75, 0), post.add(0, .7, 0).lerp(back, .5), back.subtract(aim.scale(.3))}, .13F, alpha, alpha);
        }
        if (gone) streaks(c, at.add(aim.scale(t * .8)), aim, 3, .6F, alpha, a.seed());
    }
    private static void net(Canvas c, Active a, float t) {
        if (SetPieceClient.superseded(a, a.piece(), c.level.getGameTime())) return;
        boolean flat = a.scale() > 1.5F;
        Vec3 across = way(a), at = a.origin(), up = flat ? across(across) : UP;
        float alpha = held(a, t);
        if (c.solid()) return;
        int n = 8;
        double wide = 2.5, tall = flat ? 2.2 : 1.25;
        // Lengthways and crossways, and it hangs a little.
        for (int i = 0; i <= n; i++) for (int dir = 0; dir < 2; dir++) {
            Vec3[] line = new Vec3[9];
            for (int k = 0; k < 9; k++) {
                double u = dir == 0 ? k / 8.0 * 2 - 1 : i / (double) n * 2 - 1, v = dir == 0 ? i / (double) n * 2 - 1 : k / 8.0 * 2 - 1;
                double sag = flat ? .5 * (1 - u * u) * (1 - v * v) : .12 * (1 - u * u);
                line[k] = at.add(across.scale(u * wide)).add(up.scale(v * tall * (.55 + .45 * Math.abs(u)))).subtract(0, sag + .02 * Math.sin(clock(c) * .2 + u * 3), 0);
            }
            c.ribbon(line, .03F, BONE, alpha * (c.soft() ? .75F : .25F), alpha * (c.soft() ? .75F : .25F));
        }
    }
    private static void highFive(Canvas c, Active a, float t) {
        Vec3 dir = way(a), at = a.origin();
        float alpha = fade(t, a.piece().ticks, 0, 8);
        hand(c, a, FarHandShape.flat(at.subtract(dir.scale(.12 + .5 * (1 - smooth(0, 1.5F, t)) + .5 * smooth(3, 12, t))), dir, .8F), 1, alpha, 0);
        dent(c, at, dir, 1.1F, smooth(1, 14, t), alpha);
        if (c.glow()) for (int i = 0; i < 9; i++) {
            float ang = i * TWO_PI / 9 + .2F, k = smooth(1, 9, t);
            Vec3 out = perpendicular(dir).scale(cos(ang)).add(perpendicular(dir).cross(dir).scale(sin(ang)));
            c.line(at.add(out.scale(.3 + 1.2 * k)), at.add(out.scale(.55 + 1.5 * k)), .06F, BLUSH, 0, alpha * (1 - k));
        }
    }
    /** There. There. */
    private static void goodDog(Canvas c, Active a, float t) {
        Entity e = a.bound(c);
        if (e == null) return;
        Vec3 f = KineticGeometry.ahead(e.getViewYRot(c.partial)), at = e.getPosition(c.partial).add(0, e.getBbHeight() * 1.05, 0).add(f.scale(e.getBbWidth() * .3));
        float alpha = fade(t, a.piece().ticks, 4, 6), stroke = sin(t * .55F), lift = Math.max(0, cos(t * .55F)) * .1F;
        hand(c, a, new Pose(at.subtract(f.scale(.18 * stroke)).add(0, .08 + lift, 0), UP.reverse().add(f.scale(.15)), f, .3F, .42F), 1, alpha, 0);
    }
    private static void tug(Canvas c, Active a, float t) {
        Entity what = a.bound(c);
        Player p = caster(c, a);
        if (what == null || p == null || t > 7) return;
        Vec3 mine = hand(c, p, .62), at = middle(c, a), out = flat(mine.subtract(at));
        float alpha = fade(t, 8, 1, 2), shake = .05F * sin(clock(c) * 2.6F + p.getId()), size = Math.max(.55F, handScale(what.getBbWidth(), what.getBbHeight()) * .7F);
        hand(c, a, new Pose(at.add(out.scale(what.getBbWidth() * .5 + .12)).add(0, shake, 0), out.reverse(), across(out), .85F, size), 1, alpha, 1);
        stroke(c, new Vec3[]{mine, mine.lerp(at, .5).add(0, shake * 2, 0), at.add(out.scale(.4))}, .1F, alpha * .8F, alpha * .8F);
    }

    // ---- Hands in Pockets
    private static void forehead(Canvas c, Active a, float t) {
        Vec3 dir = way(a).reverse(), at = a.origin();
        float alpha = fade(t, a.piece().ticks, 1, 5);
        flicked(c, a, at, dir, perpendicular(dir), .6F, t - FLICK_COCK, alpha);
        if (t >= FLICK_COCK) { dent(c, at, dir.reverse(), .75F, smooth(FLICK_COCK, 14, t), alpha); streaks(c, at.add(dir.scale(.5)), dir, 1.2F, .2F, alpha, a.seed()); }
    }
    private static void sweepsFeet(Canvas c, Active a, float t) {
        Vec3 dir = way(a), side = across(dir), from = a.origin();
        double far = a.target().distanceTo(from);
        float alpha = fade(t, a.piece().ticks, 1, 5), k = smooth(0, FEET_HIT + 1.5F, t);
        // Round in front of them and right through, a hand's breadth off the ground.
        double ang = Mth.lerp(k, -1.0, 1.0);
        Vec3 out = dir.scale(Math.cos(ang)).add(side.scale(Math.sin(ang))), at = from.add(out.scale(far * .72)).add(0, .2, 0), on = side.scale(Math.cos(ang)).subtract(dir.scale(Math.sin(ang)));
        hand(c, a, new Pose(at, on, out, .12F, .8F), 1, alpha, 0);
        if (c.glow()) c.ring(from.add(0, .12, 0), UP, (float) (far * .8), .35F, (float) Math.atan2(dir.z, dir.x) - 1, (float) (Math.atan2(dir.z, dir.x) + ang), BLUSH, alpha * .4F * (1 - smooth(5, 12, t)));
        grit(c, at.subtract(0, .15, 0), on.add(UP), .8F, t, alpha, a.seed());
    }
    /** By the collar, and put down a step to the side. */
    private static void scruff(Canvas c, Active a, float t) {
        Entity e = a.bound(c);
        if (e == null) return;
        Vec3 f = KineticGeometry.ahead(e.getViewYRot(c.partial)), at = e.getPosition(c.partial).add(0, e.getBbHeight() * .86, 0).subtract(f.scale(.3));
        float alpha = fade(t, a.piece().ticks, 1, 6), open = smooth(SCRUFF_TICKS, SCRUFF_TICKS + 3, t);
        hand(c, a, new Pose(at.add(0, .22 + .5 * open, 0).subtract(f.scale(.1 + .2 * open)), f, UP.reverse().add(f.scale(.4)), .8F * (1 - open), .52F), 1, alpha, 1 - open);
        if (t < 8) streaks(c, e.getPosition(c.partial).add(0, .9, 0), way(a), 1.5F, .4F, alpha, e.getId());
    }
    /** It can swing all it likes. */
    private static void armsLength(Canvas c, Active a, float t) {
        Entity e = a.bound(c);
        float lasts = a.scale() * 20;
        if (e == null || t > lasts + 3) return;
        Vec3 way = flat(e.getPosition(c.partial).subtract(a.target()));
        Vec3 at = e.getPosition(c.partial).add(0, e.getEyeHeight() + .08, 0).subtract(way.scale(e.getBbWidth() * .5 + .06 + .03 * sin(clock(c) * 1.3F)));
        hand(c, a, new Pose(at, way, UP.subtract(way.scale(.15)), .1F, .62F), 1, fade(t, lasts + 3, 1, 3), 0);
    }

    // ---- Eight of them, and none
    private static void eight(Canvas c, Active a, float t) {
        Entity e = a.bound(c);
        Vec3 f = e == null ? way(a) : KineticGeometry.ahead(e.getViewYRot(c.partial)), at = feet(c, a).add(0, 1.3, 0), r = across(f);
        float alpha = fade(t, a.piece().ticks, 1, 14), k = smooth(0, 9, t);
        // They come out of his shoulders like a hand of cards.
        for (int i = 0; i < 8; i++) {
            double ang = (i - 3.5) * .42;
            Vec3 out = UP.scale(Math.cos(ang)).add(r.scale(Math.sin(ang)));
            hand(c, a, new Pose(at.subtract(f.scale(.35)).add(out.scale(.3 + 1.05 * k)), f, out, .6F * (1 - k), .62F), ang > 0 ? 1 : -1, alpha * (1 - smooth(12, 24, t)), 0);
        }
        if (c.glow()) c.glow(at, 2 * (1 - smooth(0, 6, t)), CORE, .6F);
        prints(c, feet(c, a).add(0, .05, 0), 1.75F, 8, .72F, smooth(0, 24, t), alpha, (float) Math.atan2(f.z, f.x));
    }
    /** A drop, from the nose. And then another. */
    private static void limp(Canvas c, Active a, float t) {
        Entity e = a.bound(c);
        if (e == null || !c.solid() || e == Minecraft.getInstance().player && Minecraft.getInstance().options.getCameraType() == CameraType.FIRST_PERSON) return;
        Vec3 look = e.getViewVector(c.partial), nose = e.getEyePosition(c.partial).add(look.scale(.27)).subtract(0, .1, 0);
        for (int i = 0; i < 4; i++) {
            float age = t - 4 - i * 8;
            if (age < 0 || age > 13) continue;
            float s = .022F * (1 - smooth(9, 13, age));
            c.box(nose.subtract(0, .045 * age * age * .22, 0), s, s * 1.4F, s, 0, 0, 0, rgb(0x9A1420), 1);
        }
    }
    /** A hand under a friend, taking them to where the others are. */
    private static void gather(Canvas c, Active a, float t) {
        Entity e = a.bound(c);
        float alpha = fade(t, a.piece().ticks, 2, 8), size = e != null ? handScale(e.getBbWidth(), e.getBbHeight()) : 1.2F;
        Vec3 along = flat(a.target().subtract(a.origin()));
        hand(c, a, new Pose(feet(c, a).subtract(0, .1 + .4 * smooth(10, 20, t), 0), UP, along, .4F - .3F * smooth(8, 14, t), size), 1, alpha * (1 - smooth(14, 24, t)), .2F);
        if (t < 11) stroke(c, new Vec3[]{a.origin().add(0, .3, 0), a.origin().lerp(a.target(), .5).add(0, 1.4, 0), a.target().add(0, .3, 0)}, .07F, alpha * .5F * (1 - smooth(8, 11, t)), alpha * .5F * smooth(0, 10, t));
    }
}

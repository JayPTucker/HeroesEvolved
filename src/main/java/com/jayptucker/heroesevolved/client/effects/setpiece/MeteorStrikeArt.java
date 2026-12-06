package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.effects.intro.CloudMesh;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.meteor.MeteorGeometry;
import com.jayptucker.heroesevolved.meteor.MeteorStrikes.Approach;
import com.jayptucker.heroesevolved.meteor.MeteorStrikes.Look;
import com.jayptucker.heroesevolved.motion.BodyAnchors;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.UP;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.fade;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.hash;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.hexes;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.rgb;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.smooth;
import static net.minecraft.util.Mth.PI;
import static net.minecraft.util.Mth.TWO_PI;
import static net.minecraft.util.Mth.cos;
import static net.minecraft.util.Mth.sin;

/**
 * An Offense Super played on a meteor ({@code meteor/MeteorStrike}, piece {@code METEOR_STRIKE}), in its own power's
 * colours, on the timeline the server keeps ({@link MeteorGeometry#strike}): the blow is drawn landing on the tick the
 * rock takes it. Every glowing stroke is three layers (deep halo, body, pale core), and everything thrown leaves the
 * caster's visible hand.
 * <ul>
 *   <li><b>Rise</b> (the server carries the body): Rising Sun's boot jets and a blue-white axe-kick arc over the rock;
 *   Stratosphere's wind wound round the body and a spiral bored through the rock; Apex Predator's blur and three claw
 *   rakes across its face.</li>
 *   <li><b>Launch</b>: a thin line of the aim first, the power gathering in the hand, then the shot flying the line and
 *   landing as the server strikes: a forked bolt, a lance of ice, a spear of water wound in a spiral, rings of sound, a
 *   burning beam, a shell built piece by piece then fired, a hex-cut lance of force, a spear of stone pulled up out of
 *   the ground, a boulder torn up and thrown.</li>
 *   <li><b>Grip</b>: two great far hands flying up and crushing it; a clock face round it whose hand sweeps once while it
 *   greys and crumbles.</li>
 * </ul>
 * The blow answers on the struck face: a flash, a ring on its plane, chips of crust, and the power's own burst.
 */
final class MeteorStrikeArt {
    /** A power's three glow layers and the colour of anything solid it throws. */
    private record Pal(float[] deep, float[] body, float[] core, float[] solid) {}

    private static final Pal FIRE = new Pal(rgb(0xA32813), rgb(0xF76A13), rgb(0xFFBE42), rgb(0x493833)),
            BLUE_FIRE = new Pal(rgb(0x38409E), rgb(0x447EF4), rgb(0xE8F6FF), rgb(0x74CCF3)),
            WIND = new Pal(rgb(0x535A5A), rgb(0xD2D4CE), rgb(0xF6F4EC), rgb(0xDCDDD5)),
            BEAST = new Pal(rgb(0x1F2A3D), rgb(0x3E6F86), rgb(0x8FCFC6), rgb(0xC29A5E)),
            STORM = new Pal(rgb(0x3D52B8), rgb(0x84D5FF), rgb(0xEAF5FF), rgb(0x5588FF)),
            ICE = new Pal(rgb(0x2E5470), rgb(0x5AA8E8), rgb(0xF6FCFF), rgb(0xA6D8EE)),
            WATER = new Pal(rgb(0x0B3A5C), rgb(0x3CC2D6), rgb(0xF2FBFF), rgb(0x1F78B4)),
            SOUND = new Pal(rgb(0xA97CFF), rgb(0xFFB547), rgb(0xFFF8EE), rgb(0xFF6F91)),
            RADIANT = new Pal(rgb(0x5FAE1E), rgb(0xC4F23C), rgb(0xFFF2D2), rgb(0xFF9330)),
            MATTER = new Pal(rgb(0x7A4513), rgb(0xF2A848), rgb(0xFFF1C8), rgb(0xC79A62)),
            FORCE = new Pal(rgb(0x3F6FD8), rgb(0x9CC8FF), rgb(0xE8F4FF), rgb(0xB6A2FF)),
            EARTH = new Pal(rgb(0x2E5E3A), rgb(0x5FA36A), rgb(0xCFEBC9), rgb(0x7A6450)),
            QUAKE = new Pal(rgb(0x7FA8D8), rgb(0xCFE6FF), rgb(0xFFFFFF), rgb(0x6E675E)),
            KINETIC = new Pal(KineticArt.DEEP, KineticArt.ORCHID, KineticArt.CORE, KineticArt.STONE),
            CLOCK = new Pal(rgb(0x5B3FD1), rgb(0x9A7CFF), rgb(0xF4EBFF), rgb(0xFFD27A));
    private static final float[][] TONES = {rgb(0xFF6F91), rgb(0xFFB547), rgb(0x7BE6C4), rgb(0x5DA8FF), rgb(0xA97CFF)};
    private static final float[] CRUST = rgb(0x3E3836), DUST = rgb(0xA8946E), GREY = rgb(0x8A8580), WHITE = rgb(0xFFFFFF);

    private MeteorStrikeArt() {}

    private static boolean minimal() { return Minecraft.getInstance().options.particles().get() == ParticleStatus.MINIMAL; }

    private static Pal pal(Look look) {
        return switch (look) {
            case FIRE_KICK -> FIRE;
            case WIND_DRILL -> WIND;
            case BEAST_CLAW -> BEAST;
            case BOLT -> STORM;
            case ICE_LANCE -> ICE;
            case WATER_LANCE -> WATER;
            case SOUND_RINGS -> SOUND;
            case RAD_BEAM -> RADIANT;
            case MATTER_LANCE -> MATTER;
            case FORCE_LANCE -> FORCE;
            case ROCK_SPEAR -> EARTH;
            case BOULDER -> QUAKE;
            case KINETIC_HANDS -> KINETIC;
            case CLOCK -> CLOCK;
        };
    }

    static void draw(Canvas c, Active a, float t) {
        Look look = Look.of(a.seed() & 0xFF);
        Approach approach = look.approach();
        Vec3 target = a.target();
        float rock = Math.max(0.5F, a.scale());
        MeteorGeometry.Strike time = MeteorGeometry.strike(approach.ordinal(), a.origin().add(0, 1.62, 0).distanceTo(target));
        if (t > time.length() + 2) return;
        Entity caster = a.entity() >= 0 ? c.level.getEntity(a.entity()) : null;
        Pal pal = pal(look);
        int seed = a.entity() * 31 + look.ordinal();
        switch (approach) {
            case RISE -> rise(c, look, pal, caster, target, rock, time, t, seed);
            case LAUNCH -> launch(c, look, pal, caster, a.origin(), target, rock, time, t, seed);
            case GRIP -> grip(c, look, pal, caster, a.origin(), target, rock, time, t, seed);
        }
        float after = t - time.strike();
        if (after >= 0) {
            Vec3 from = caster != null ? caster.getPosition(c.partial()).add(0, 1, 0) : a.origin();
            blow(c, look, pal, target, rock, from, after, seed);
        }
    }

    // ------------------------------------------------------------------
    // Shared strokes
    // ------------------------------------------------------------------

    private static void stroke(Canvas c, Vec3[] pts, float w, Pal p, float a0, float a1) {
        if (!c.glow() || a0 < 0.01F && a1 < 0.01F) return;
        c.ribbon(pts, w, p.deep, a0 * 0.35F, a1 * 0.35F);
        c.ribbon(pts, w * 0.45F, p.body, a0 * 0.8F, a1 * 0.8F);
        c.ribbon(pts, w * 0.16F, p.core, a0, a1);
    }

    private static void line(Canvas c, Vec3 a, Vec3 b, float w, Pal p, float a0, float a1) { stroke(c, new Vec3[]{a, b}, w, p, a0, a1); }

    private static void orb(Canvas c, Vec3 at, float r, Pal p, float alpha) {
        if (!c.glow() || alpha < 0.01F) return;
        c.glow(at, r * 2.2F, p.deep, alpha * 0.4F);
        c.glow(at, r * 1.3F, p.body, alpha * 0.7F);
        c.glow(at, r * 0.6F, p.core, alpha);
    }

    /** The caster's visible hand (camera space in first person), or a point at shoulder height over {@code fallback}. */
    private static Vec3 hand(Canvas c, Entity caster, Vec3 fallback) {
        if (caster instanceof Player p) return KineticArt.hand(c, p, 0.62);
        if (caster instanceof LivingEntity l) return BodyAnchors.mainShoulder(l, c.partial(), true).add(l.getViewVector(c.partial()).scale(0.6));
        return fallback.add(0, 1.4, 0);
    }

    private static Vec3 perpendicular(Vec3 axis) {
        Vec3 ref = Math.abs(axis.y) > 0.9 ? new Vec3(1, 0, 0) : UP;
        return ref.cross(axis).normalize();
    }

    /** Chips of black crust thrown off a struck face along {@code out}. */
    private static void chips(Canvas c, Vec3 face, Vec3 out, float rock, float u, int seed) {
        if (!c.solid() || u >= 1) return;
        int n = minimal() ? 4 : 10;
        Vec3 s = perpendicular(out), up = out.cross(s).normalize();
        for (int i = 0; i < n; i++) {
            double a = hash(seed, i) * TWO_PI, spread = 0.3 + 0.7 * hash(seed, i + 20);
            Vec3 dir = out.add(s.scale(Math.cos(a) * spread)).add(up.scale(Math.sin(a) * spread)).normalize();
            Vec3 at = face.add(dir.scale(rock * (0.3 + 2.4 * u))).add(0, -1.5 * u * u * rock, 0);
            float size = rock * 0.18F * (0.6F + 0.8F * hash(seed, i + 40)) * (1 - u * 0.6F);
            c.box(at, size, size * 0.8F, size, u * 6 + i, u * 5 + i * 2, i, CRUST, 1);
        }
    }

    // ------------------------------------------------------------------
    // Rise: the body is carried up to it
    // ------------------------------------------------------------------

    private static void rise(Canvas c, Look look, Pal pal, Entity caster, Vec3 target, float rock, MeteorGeometry.Strike time, float t, int seed) {
        if (caster == null) return;
        Vec3 feet = caster.getPosition(c.partial());
        Vec3 middle = feet.add(0, caster.getBbHeight() * 0.5, 0);
        boolean flying = t > time.wind() && t < time.home();
        float strength = smooth(time.wind() - 4, time.wind() + 2, t) * (1 - smooth(time.home() - 4, time.home(), t));
        switch (look) {
            case FIRE_KICK -> {
                // Boot jets: two cones of flame pushing down from the feet, longer in the climb.
                if (strength > 0.01F) {
                    float len = 1.2F + (flying ? 2.4F : 0.6F) * strength;
                    for (int s = -1; s <= 1; s += 2) {
                        Vec3 boot = feet.add(caster.getViewVector(c.partial()).cross(UP).normalize().scale(0.16 * s)).add(0, 0.1, 0);
                        Vec3[] jet = {boot, boot.add(0, -len * 0.5, 0), boot.add(0, -len, 0)};
                        stroke(c, jet, 0.42F, FIRE, strength, 0);
                        orb(c, boot, 0.22F, FIRE, strength * 0.8F);
                    }
                }
                // The axe kick: a blue-white arc over the rock's top as the heel comes down.
                float arc = fade(t - (time.strike() - 4), 18, 3, 10);
                if (arc > 0.01F && t >= time.strike() - 4) {
                    Vec3 top = target.add(0, rock * 0.85, 0);
                    Vec3 f = new Vec3(target.x - feet.x, 0, target.z - feet.z);
                    f = f.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : f.normalize();
                    int n = 12;
                    Vec3[] sweep = new Vec3[n + 1];
                    float sweptTo = smooth(time.strike() - 4, time.strike(), t);
                    for (int i = 0; i <= n; i++) {
                        float q = i / (float) n * sweptTo, ang = PI * 0.85F * (1 - q) - PI * 0.1F;
                        sweep[i] = top.add(f.scale(-cos(ang) * 2.2)).add(0, sin(ang) * 2.8 + 0.3, 0);
                    }
                    stroke(c, sweep, 0.9F, BLUE_FIRE, arc * 0.4F, arc);
                }
            }
            case WIND_DRILL -> {
                // Wind wound round the body, tighter and faster as it climbs.
                if (strength > 0.01F && c.glow()) {
                    float spin = t * (0.5F + 0.6F * strength);
                    c.helix(feet.add(0, -0.6, 0), 3.2F, 0.9F, 0.5F, 2.5F, spin, 0.12F, WIND.body, strength * 0.7F, 32);
                    c.helix(feet.add(0, -0.6, 0), 3.2F, 0.7F, 0.35F, 2.5F, spin + PI, 0.06F, WIND.core, strength * 0.9F, 32);
                }
            }
            case BEAST_CLAW -> {
                // A dark blur behind the leaping body.
                if (strength > 0.01F && flying && c.glow()) {
                    Vec3 back = caster.getPosition(c.partial() - 2);
                    line(c, middle, back.add(0, caster.getBbHeight() * 0.5, 0), 0.9F, BEAST, strength * 0.6F, 0);
                }
            }
            default -> {}
        }
    }

    // ------------------------------------------------------------------
    // Launch: the power leaves the hand for it
    // ------------------------------------------------------------------

    private static void launch(Canvas c, Look look, Pal pal, Entity caster, Vec3 origin, Vec3 target, float rock, MeteorGeometry.Strike time,
                               float t, int seed) {
        Vec3 hand = hand(c, caster, origin);
        Vec3 to = target.subtract(hand);
        Vec3 dir = to.lengthSqr() < 1.0E-4 ? UP : to.normalize();
        Vec3 face = target.subtract(dir.scale(rock * 0.85));
        float wind = time.wind(), fire = time.arrive(), strike = time.strike();
        float charge = smooth(0, wind, t), gone = 1 - smooth(fire, fire + 3, t);
        // The plan first: a thin line of the aim, drawn out from the hand to the rock over the windup.
        if (t < strike + 2) {
            float plan = smooth(0, wind * 0.7F, t) * (1 - smooth(strike, strike + 2, t));
            if (c.glow() && plan > 0.01F) c.line(hand, hand.lerp(face, smooth(0, wind * 0.7F, t)), 0.04F, pal.core, plan * 0.6F, plan * 0.25F);
        }
        // The power gathers in the hand.
        if (t < fire + 3) gather(c, look, pal, hand, dir, charge * gone, t, seed, origin);
        // The shot: from the hand along the line, landing as the rock is struck.
        if (t >= fire && t <= strike + 1) {
            float u = Math.min(1, (t - fire) / Math.max(1, strike - fire));
            shot(c, look, pal, hand, face, dir, rock, u, t, seed);
        }
        // A beam stays a moment after it lands; a bolt's whole length flashes.
        if (t > strike && (look == Look.RAD_BEAM || look == Look.BOLT)) {
            float hold = fade(t - strike, look == Look.BOLT ? 6 : 14, 0, look == Look.BOLT ? 5 : 10);
            if (look == Look.BOLT) bolt(c, hand, face, seed + (int) t, rock, hold);
            else beam(c, hand, target.add(dir.scale(rock * 1.4)), rock, hold, t);
        }
    }

    /** What gathers in the hand before the shot leaves it. */
    private static void gather(Canvas c, Look look, Pal pal, Vec3 hand, Vec3 dir, float k, float t, int seed, Vec3 origin) {
        if (k < 0.01F) return;
        switch (look) {
            case BOLT -> {
                orb(c, hand, 0.25F + 0.2F * k, STORM, k);
                if (c.glow()) for (int i = 0; i < 4; i++) {
                    float a = hash(seed, i + (int) t) * TWO_PI;
                    Vec3 out = hand.add(perpendicular(dir).scale(0.5 * k).yRot(a)).add(0, (hash(seed, i + 9) - 0.5) * 0.6 * k, 0);
                    c.bolt(hand, out, seed + i + (int) t * 3, 0.15F, 0.04F, STORM.core, k * 0.9F);
                }
            }
            case ICE_LANCE -> {
                if (c.solid()) c.shard(hand.subtract(dir.scale(0.5 * k)), hand.add(dir.scale(1.4 * k)), 0.16F * k, 6, t * 0.05F, ICE.solid, 0.95F);
                orb(c, hand, 0.25F * k, ICE, k * 0.8F);
            }
            case WATER_LANCE -> {
                if (c.glow()) c.helix(hand.subtract(0, 0.6, 0), 1.2F * k, 0.45F, 0.25F, 2, t * 0.6F, 0.1F, WATER.body, k * 0.85F, 24);
                orb(c, hand, 0.3F * k, WATER, k * 0.7F);
            }
            case SOUND_RINGS -> {
                if (c.glow()) for (int i = 0; i < 3; i++) {
                    float phase = (t * 0.12F + i / 3F) % 1;
                    c.ring(hand, dir, 0.2F + 0.6F * phase * k, 0.05F, 0, TWO_PI, TONES[i], k * (1 - phase));
                }
                orb(c, hand, 0.2F * k, SOUND, k * 0.6F);
            }
            case RAD_BEAM -> orb(c, hand, 0.3F + 0.35F * k, RADIANT, k);
            case MATTER_LANCE -> {
                // A shell's blueprint at the hand, its plates flying in and seating with a bright seam.
                Vec3 at = hand.add(dir.scale(0.9));
                if (c.glow()) c.ring(at, dir, 0.3F, 0.03F, 0, TWO_PI, MATTER.core, 0.6F);
                for (int i = 0; i < 6; i++) {
                    float in = smooth(i * 0.12F, i * 0.12F + 0.25F, k);
                    if (in <= 0) continue;
                    float a = i * TWO_PI / 6;
                    Vec3 seat = at.add(perpendicular(dir).yRot(a).scale(0.22));
                    Vec3 from = seat.add(perpendicular(dir).yRot(a).scale(1.6)).add(0, -0.8, 0);
                    Vec3 p = from.lerp(seat, in);
                    if (c.solid()) c.box(p, 0.18F, 0.5F, 0.08F, a, 0, 0, MATTER.solid, 1);
                    if (c.glow() && in >= 1) c.glow(seat, 0.18F, MATTER.core, 0.7F * (1 - smooth(0, 0.2F, k - i * 0.12F - 0.25F)));
                }
            }
            case FORCE_LANCE -> {
                if (c.glow()) c.shell(hand.add(dir.scale(0.5)), 0.35F * k, 0.35F * k, 0.35F * k, PI, FORCE.body, k * 0.5F, 0.15F, hexes(6, 0.12F, 0.2F), t * 0.04F);
                orb(c, hand, 0.2F * k, FORCE, k * 0.7F);
            }
            case ROCK_SPEAR -> {
                // Stone pulled up out of the ground under the caster and drawn into a spear at the hand.
                Vec3 ground = origin.add(dir.x * 1.5, 0, dir.z * 1.5);
                for (int i = 0; i < 5; i++) {
                    float in = smooth(i * 0.12F, i * 0.12F + 0.4F, k);
                    Vec3 seat = hand.add(dir.scale(-0.4 + i * 0.45));
                    Vec3 p = ground.add((hash(seed, i) - 0.5) * 2, 0, (hash(seed, i + 3) - 0.5) * 2).lerp(seat, in);
                    if (c.solid()) c.box(p, 0.32F, 0.32F, 0.32F, t * 0.1F + i, i, 0, EARTH.solid, 1);
                }
                orb(c, hand, 0.25F * k, EARTH, k * 0.5F);
            }
            case BOULDER -> {
                // The ground tears: a boulder lifts out of it in front of the caster.
                Vec3 ground = origin.add(dir.x * 2.2, 0, dir.z * 2.2);
                Vec3 lifted = ground.add(0, 0.6 + 2.4 * k, 0);
                boulder(c, lifted, 1.1F, t, seed);
                if (c.glow()) c.ring(ground.add(0, 0.05, 0), UP, 1.3F + 0.8F * k, 0.1F, 0, TWO_PI, QUAKE.body, k * 0.7F);
            }
            default -> {}
        }
    }

    /** The shot, {@code u} of the way from the hand to the face it strikes. */
    private static void shot(Canvas c, Look look, Pal pal, Vec3 hand, Vec3 face, Vec3 dir, float rock, float u, float t, int seed) {
        Vec3 tip = hand.lerp(face, u);
        Vec3 tail = hand.lerp(face, Math.max(0, u - 0.35F));
        switch (look) {
            case BOLT -> bolt(c, hand, tip, seed + (int) t, rock, 1);
            case ICE_LANCE -> {
                if (c.solid()) c.shard(tip.subtract(dir.scale(2.2)), tip, 0.35F, 6, t * 0.2F, ICE.solid, 1);
                line(c, tail, tip, 0.5F, ICE, 0, 0.9F);
                orb(c, tip, 0.4F, ICE, 0.8F);
            }
            case WATER_LANCE -> {
                line(c, tail, tip, 0.9F, WATER, 0, 1);
                if (c.glow()) {
                    Vec3 s = perpendicular(dir), up = dir.cross(s).normalize();
                    int n = 14;
                    Vec3[] spiral = new Vec3[n + 1];
                    for (int i = 0; i <= n; i++) {
                        float q = i / (float) n, a = t * 0.8F + q * 9;
                        spiral[i] = tail.lerp(tip, q).add(s.scale(cos(a) * 0.45)).add(up.scale(sin(a) * 0.45));
                    }
                    c.ribbon(spiral, 0.12F, WATER.core, 0.1F, 0.9F);
                }
                orb(c, tip, 0.5F, WATER, 0.9F);
            }
            case SOUND_RINGS -> {
                if (c.glow()) for (int i = 0; i < 5; i++) {
                    float q = u - i * 0.08F;
                    if (q < 0 || q > 1) continue;
                    c.ring(hand.lerp(face, q), dir, 0.5F + 1.4F * q, 0.09F, 0, TWO_PI, TONES[i], 0.9F * (1 - i * 0.15F));
                }
            }
            case RAD_BEAM -> beam(c, hand, tip, rock, 1, t);
            case MATTER_LANCE -> {
                // The built shell, flying nose first, a hot tail behind it.
                if (c.solid()) c.shard(tip.subtract(dir.scale(1.6)), tip, 0.3F, 6, 0, MATTER.solid, 1);
                line(c, tail, tip.subtract(dir.scale(1.2)), 0.45F, MATTER, 0, 0.9F);
                orb(c, tip.subtract(dir.scale(1.6)), 0.3F, MATTER, 0.8F);
            }
            case FORCE_LANCE -> {
                if (c.glow()) c.shard(tip.subtract(dir.scale(2.4)), tip, 0.4F, 6, t * 0.1F, FORCE.body, 0.6F);
                line(c, tail, tip, 0.4F, FORCE, 0, 0.8F);
                orb(c, tip, 0.35F, FORCE, 0.9F);
            }
            case ROCK_SPEAR -> {
                for (int i = 0; i < 5; i++)
                    if (c.solid()) c.box(tip.subtract(dir.scale(i * 0.5)), 0.34F - i * 0.03F, 0.34F - i * 0.03F, 0.34F, t * 0.3F + i, i, 0, EARTH.solid, 1);
                line(c, tail, tip.subtract(dir.scale(2.2)), 0.5F, EARTH, 0, 0.6F);
            }
            case BOULDER -> {
                // Thrown on an arc: up first, then down onto the rock.
                Vec3 arc = tip.add(0, Math.sin(Math.PI * u) * Math.max(3, hand.distanceTo(face) * 0.12), 0);
                boulder(c, arc, 1.1F, t * 3, seed);
                line(c, hand.lerp(face, Math.max(0, u - 0.2F)).add(0, Math.sin(Math.PI * Math.max(0, u - 0.2F)) * Math.max(3, hand.distanceTo(face) * 0.12), 0),
                        arc, 1.2F, QUAKE, 0, 0.5F);
            }
            default -> {}
        }
    }

    private static void bolt(Canvas c, Vec3 from, Vec3 to, int seed, float rock, float alpha) {
        if (!c.glow() || alpha < 0.01F) return;
        float jitter = (float) Math.min(2.5, from.distanceTo(to) * 0.05);
        c.bolt(from, to, seed, jitter, 0.6F, STORM.deep, alpha * 0.45F);
        c.bolt(from, to, seed, jitter, 0.25F, STORM.body, alpha * 0.85F);
        c.bolt(from, to, seed, jitter, 0.08F, STORM.core, alpha);
        // A fork or two off the main stroke.
        for (int i = 0; i < 2; i++) {
            Vec3 at = from.lerp(to, 0.4 + 0.3 * hash(seed, i));
            Vec3 off = at.add((hash(seed, i + 5) - 0.5) * 4, (hash(seed, i + 6) - 0.5) * 3, (hash(seed, i + 7) - 0.5) * 4);
            c.bolt(at, off, seed + 13 * i, 0.6F, 0.1F, STORM.body, alpha * 0.6F);
        }
    }

    private static void beam(Canvas c, Vec3 from, Vec3 to, float rock, float alpha, float t) {
        if (alpha < 0.01F) return;
        float pulse = 0.85F + 0.15F * sin(t * 1.3F);
        line(c, from, to, (0.9F + rock * 0.15F) * pulse, RADIANT, alpha, alpha);
        orb(c, from, 0.4F, RADIANT, alpha * 0.8F);
        orb(c, to, 0.6F + rock * 0.2F, RADIANT, alpha);
    }

    private static void boulder(Canvas c, Vec3 at, float size, float t, int seed) {
        if (!c.solid()) return;
        for (int i = 0; i < 4; i++) {
            Vec3 o = i == 0 ? at : at.add((hash(seed, i) - 0.5) * size, (hash(seed, i + 4) - 0.5) * size, (hash(seed, i + 8) - 0.5) * size);
            float s = size * (i == 0 ? 1 : 0.6F);
            c.box(o, s, s * 0.85F, s * 0.9F, t * 0.08F + i, t * 0.06F + i * 2, i, i == 0 ? QUAKE.solid : DUST, 1);
        }
    }

    // ------------------------------------------------------------------
    // Grip: the power closes on it where it hangs
    // ------------------------------------------------------------------

    private static void grip(Canvas c, Look look, Pal pal, Entity caster, Vec3 origin, Vec3 target, float rock, MeteorGeometry.Strike time,
                             float t, int seed) {
        float reach = smooth(0, time.arrive(), t), squeeze = smooth(time.arrive(), time.strike(), t);
        float gone = 1 - smooth(time.strike() + 2, time.strike() + 14, t);
        if (gone <= 0.01F) return;
        Vec3 hand = hand(c, caster, origin);
        Vec3 to = target.subtract(hand);
        Vec3 dir = to.lengthSqr() < 1.0E-4 ? UP : to.normalize();
        if (look == Look.KINETIC_HANDS) {
            // Two great hands fly up from the caster's on arcs, cup the rock from either side, and crush it.
            Vec3 side = perpendicular(dir);
            for (int s = -1; s <= 1; s += 2) {
                // Wide of the rock's glow, and big enough to wrap it, so the hands read against its light.
                Vec3 cup = target.add(side.scale(s * rock * 1.7));
                Vec3 arcMid = hand.lerp(cup, 0.5).add(side.scale(s * Math.max(3, hand.distanceTo(cup) * 0.25)));
                float e = reach * reach * (3 - 2 * reach);
                Vec3 wrist = bezier(hand, arcMid, cup, e);
                Vec3 along = target.subtract(wrist);
                along = along.lengthSqr() < 1.0E-4 ? dir : along.normalize();
                Vec3 palm = along.cross(UP).lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : along.cross(UP).normalize().scale(s);
                KineticArt.hand(c, wrist, along, palm, rock * (0.7F + 1.2F * reach), 0.15F + 0.85F * squeeze, 0.8F - 0.5F * squeeze, gone, t);
                if (reach < 1) {
                    int n = 8;
                    Vec3[] trail = new Vec3[n + 1];
                    for (int i = 0; i <= n; i++) trail[i] = bezier(hand, arcMid, cup, Math.max(0, e - 0.3F * i / n));
                    KineticArt.stroke(c, trail, 0.35F, gone * 0.7F, 0);
                }
            }
            // The rock strains: refraction rings tighten round it as the hands close.
            if (c.glow() && squeeze > 0) c.ring(target, dir, rock * (1.6F - 0.4F * squeeze), 0.08F, 0, TWO_PI, KineticArt.BLUSH, squeeze * gone * 0.6F);
        } else {
            // A clock face forms round the rock; its hand sweeps once as a thousand years pass for it.
            Vec3 axis = dir.scale(-1);
            float r = rock * 2.2F;
            if (c.glow()) {
                c.ring(target, axis, r, 0.14F, 0, TWO_PI * reach, CLOCK.body, gone * 0.85F);
                c.ring(target, axis, r * 1.06F, 0.05F, 0, TWO_PI * reach, CLOCK.core, gone * 0.7F);
                Vec3 u = perpendicular(axis), v = axis.cross(u).normalize();
                for (int i = 0; i < 12; i++) {
                    float a = i * TWO_PI / 12;
                    if (a > TWO_PI * reach) break;
                    Vec3 rim = target.add(u.scale(cos(a) * r)).add(v.scale(sin(a) * r));
                    c.line(rim, target.lerp(rim, 0.88), i % 3 == 0 ? 0.16F : 0.08F, CLOCK.solid, gone, gone);
                }
                float hourAngle = -PI / 2 + TWO_PI * squeeze;
                Vec3 tip = target.add(u.scale(cos(hourAngle) * r * 0.9)).add(v.scale(sin(hourAngle) * r * 0.9));
                c.line(target, tip, 0.2F, CLOCK.solid, gone, gone);
                c.glow(target, rock * 1.2F, CLOCK.deep, squeeze * gone * 0.4F);
            }
            // It greys as it ages: dust lifts off it.
            if (c.soft() && squeeze > 0 && !minimal()) {
                CloudMesh.Shade dust = Shades.flat(GREY);
                for (int i = 0; i < 6; i++) {
                    float a = hash(seed, i) * TWO_PI;
                    Vec3 at = target.add(cos(a) * rock * 0.9, (hash(seed, i + 9) - 0.3) * rock + squeeze * rock * 0.6, sin(a) * rock * 0.9);
                    float s = rock * 0.4F * squeeze;
                    c.cloud(at, s, s * 0.7F, s, i + seed, t * 0.01F, squeeze * gone * 0.5F, dust);
                }
            }
        }
    }

    private static Vec3 bezier(Vec3 a, Vec3 b, Vec3 c, float u) {
        return a.lerp(b, u).lerp(b.lerp(c, u), u);
    }

    // ------------------------------------------------------------------
    // The blow lands
    // ------------------------------------------------------------------

    /** The blow on the rock, {@code after} ticks since it landed: a flash, a ring on the struck face, chips, and the power's burst. */
    private static void blow(Canvas c, Look look, Pal pal, Vec3 target, float rock, Vec3 from, float after, int seed) {
        if (after > 30) return;
        Vec3 in;
        Vec3 face;
        switch (look) {
            case FIRE_KICK -> { in = new Vec3(0, -1, 0); face = target.add(0, rock * 0.85, 0); }
            case WIND_DRILL -> { in = UP; face = target.subtract(0, rock * 0.85, 0); }
            default -> {
                Vec3 d = target.subtract(from);
                in = d.lengthSqr() < 1.0E-4 ? UP : d.normalize();
                face = target.subtract(in.scale(rock * 0.85));
            }
        }
        Pal burst = look == Look.FIRE_KICK ? BLUE_FIRE : pal;
        float flash = fade(after, 10, 0, 8);
        orb(c, face, rock * 0.9F, burst, flash);
        if (c.glow()) {
            c.glow(face, rock * 1.4F, WHITE, fade(after, 4, 0, 3));
            c.ring(face, in, rock * (0.6F + 2.8F * smooth(0, 14, after)), rock * 0.12F, 0, TWO_PI, burst.body, fade(after, 18, 0, 12) * 0.9F);
        }
        chips(c, face, in.scale(-1), rock, after / 24F, seed);
        switch (look) {
            case FIRE_KICK -> {
                // A dome of fire blooms over the top.
                if (c.glow()) c.shell(face, rock * (0.6F + 1.4F * smooth(0, 10, after)), rock * (0.4F + 0.9F * smooth(0, 10, after)),
                        rock * (0.6F + 1.4F * smooth(0, 10, after)), PI * 0.5F, FIRE.body, fade(after, 20, 0, 14) * 0.6F, 0.2F, Canvas.PLAIN, 0);
            }
            case WIND_DRILL -> {
                // A spiral bored through the rock, out through its top.
                if (c.glow()) c.helix(target.subtract(0, rock * 1.2, 0), rock * 2.6F, rock * 0.5F, rock * 0.3F, 3, after * 0.6F, 0.18F,
                        WIND.core, fade(after, 16, 0, 10) * 0.9F, 40);
            }
            case BEAST_CLAW -> {
                // Three rakes across the face.
                if (c.glow()) {
                    Vec3 s = perpendicular(in), up = in.cross(s).normalize();
                    float rake = smooth(0, 3, after);
                    for (int i = -1; i <= 1; i++) {
                        Vec3 a = face.add(s.scale(i * rock * 0.3)).add(up.scale(rock * 0.8)).subtract(in.scale(0.2));
                        Vec3 b = face.add(s.scale(i * rock * 0.3 + rock * 0.2)).subtract(up.scale(rock * 0.8)).subtract(in.scale(0.2));
                        stroke(c, new Vec3[]{a, a.lerp(b, rake)}, 0.35F, BEAST, fade(after, 16, 0, 10), fade(after, 16, 0, 10));
                    }
                }
            }
            case BOLT -> {
                // Lightning runs over the rock.
                if (c.glow()) for (int i = 0; i < 5; i++) {
                    float a = hash(seed, i + 50) * TWO_PI, b = (hash(seed, i + 60) - 0.5F) * PI;
                    Vec3 out = target.add(new Vec3(cos(a) * cos(b), sin(b), sin(a) * cos(b)).scale(rock * 1.1));
                    c.bolt(face, out, seed + i + (int) after, rock * 0.3F, 0.08F, STORM.core, fade(after, 12, 0, 8));
                }
            }
            case ICE_LANCE -> {
                // Spikes of ice burst out through the rock.
                if (c.solid()) for (int i = 0; i < 6; i++) {
                    float a = hash(seed, i + 70) * TWO_PI, b = (hash(seed, i + 80) - 0.5F) * PI;
                    Vec3 d = new Vec3(cos(a) * cos(b), sin(b), sin(a) * cos(b));
                    float grow = smooth(0, 4, after) * (1 - smooth(18, 28, after));
                    if (grow > 0.02F) c.shard(target.add(d.scale(rock * 0.5)), target.add(d.scale(rock * (0.6 + 0.9 * grow))), rock * 0.16F * grow, 5, 0, ICE.solid, 1);
                }
            }
            case WATER_LANCE -> steam(c, face, rock, after, seed);
            case SOUND_RINGS -> {
                if (c.glow()) for (int i = 0; i < 4; i++) {
                    float q = smooth(i * 2, 14 + i * 2, after);
                    c.ring(target, i % 2 == 0 ? UP : in, rock * (1.1F + 2.4F * q), rock * 0.1F, 0, TWO_PI, TONES[i], (1 - q) * 0.9F);
                }
            }
            case MATTER_LANCE, FORCE_LANCE, ROCK_SPEAR, BOULDER, RAD_BEAM -> {
                // Shards of the shot thrown back off the face.
                if (c.solid() && after < 16) for (int i = 0; i < 5; i++) {
                    float a = hash(seed, i + 90) * TWO_PI;
                    Vec3 d = in.scale(-1).add(perpendicular(in).yRot(a).scale(0.8)).normalize();
                    Vec3 at = face.add(d.scale(rock * 0.4 + after * 0.25)).add(0, -0.02 * after * after, 0);
                    c.box(at, 0.25F, 0.25F, 0.25F, after * 0.3F + i, i, 0, pal.solid, 1);
                }
            }
            case KINETIC_HANDS -> {
                if (c.glow()) c.glow(target, rock * 2.2F, KineticArt.ORCHID, fade(after, 10, 0, 8) * 0.6F);
            }
            case CLOCK -> {
                // It crumbles: flakes of rock drift apart in a gold light.
                if (c.glow()) c.glow(target, rock * 2.4F, CLOCK.solid, fade(after, 12, 0, 10) * 0.5F);
                if (c.solid()) for (int i = 0; i < 8; i++) {
                    float a = hash(seed, i + 100) * TWO_PI, b = (hash(seed, i + 110) - 0.5F) * PI;
                    Vec3 d = new Vec3(cos(a) * cos(b), sin(b), sin(a) * cos(b));
                    Vec3 at = target.add(d.scale(rock * (0.7 + after * 0.06))).add(0, -0.01 * after * after, 0);
                    float s = rock * 0.25F * (1 - after / 30F);
                    if (s > 0.02F) c.box(at, s, s * 0.4F, s, after * 0.05F + i, i, 0, GREY, 1);
                }
            }
        }
    }

    private static void steam(Canvas c, Vec3 at, float rock, float after, int seed) {
        if (!c.soft() || minimal()) return;
        CloudMesh.Shade shade = Shades.flat(rgb(0xE4E8EA));
        for (int i = 0; i < 8; i++) {
            float a = hash(seed, i + 120) * TWO_PI;
            Vec3 p = at.add(cos(a) * rock * (0.5 + after * 0.08), after * 0.1, sin(a) * rock * (0.5 + after * 0.08));
            float s = rock * (0.4F + after * 0.04F);
            c.cloud(p, s, s * 0.8F, s, i + seed, after * 0.02F, fade(after, 30, 0, 18) * 0.6F, shade);
        }
    }
}

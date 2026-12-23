package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.aurora.AuroraGeometry;
import com.jayptucker.heroesevolved.aurora.AuroraUltimates;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.aurora.AuroraGeometry.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static net.minecraft.util.Mth.*;

/**
 * Aurora's moves (docs/aurora.md), drawn with {@link AuroraShapes}; what she wears and holds is {@link AuroraBody}.
 *
 * <ul>
 *   <li><b>Iron rides the aurora.</b> A band of it reaches out first (the plan), then carries the iron home (the build).</li>
 *   <li><b>Areas are told by the aurora itself</b> ({@link AuroraShapes#mark}): night falls on the spot inside an oval of
 *   light, and its rays reach in until they meet as the hit lands. Never compass needles on the ground.</li>
 *   <li><b>A shot that meets the field slides</b> over it, and light runs out through the curtain from where it struck.</li>
 * </ul>
 *
 * Every tick here is {@link AuroraGeometry}'s, which the server moves things by.
 */
final class AuroraArt {
    private AuroraArt() {}

    static void draw(Canvas c, Active a, float t) {
        switch (a.piece()) {
            case AURORA_PULL -> pull(c, a, t);
            case AURORA_REEL -> reel(c, a, t);
            case AURORA_PUSH -> push(c, a, t);
            case AURORA_SCRAP -> scrap(c, a, t);
            case AURORA_HOME -> home(c, a, t);
            case AURORA_HIT -> strike(c, a.origin(), a.origin().subtract(a.target()), t, a.scale(), a.seed());
            case AURORA_STORM -> storm(c, a, t);
            case AURORA_MAGNETIZED -> magnetized(c, a, t);
            case AURORA_FALLEN -> fallen(c, a, t);
            case AURORA_BOARD -> board(c, a, t);
            case AURORA_DRIVER -> driver(c, a, t);
            case AURORA_TRAIL -> trail(c, a, t);
            case AURORA_REPULSE -> repulse(c, a, t);
            case AURORA_RIPPLE -> ripple(c, a, t);
            case AURORA_SHOVE -> shove(c, a, t);
            case AURORA_LEAP -> leap(c, a, t);
            case AURORA_ANCHOR -> anchor(c, a, t);
            case AURORA_DOME -> dome(c, a, t);
            case AURORA_GROUND -> grounded(c, a, t);
            case AURORA_BOUND -> bound(c, a, t);
            case AURORA_RIBBON -> ribbon(c, a, t);
            case AURORA_SWING -> swing(c, a, t);
            case AURORA_CUT -> { }
            case AURORA_TRIP -> trip(c, a, t);
            case AURORA_TIE -> tie(c, a, t);
            case AURORA_TRAP -> trap(c, a, t);
            case AURORA_LASH -> lash(c, a, t);
            case AURORA_WEB -> web(c, a, t);
            case AURORA_NEEDLE, AURORA_LODE -> blade(c, a, t);
            case AURORA_LODE_HOME -> bladeHome(c, a, t);
            case AURORA_DRIVE -> drive(c, a, t);
            case AURORA_MINE -> mine(c, a, t);
            case AURORA_MINE_BURST -> mineBurst(c, a, t);
            case AURORA_RAIL -> rail(c, a, t);
            case AURORA_ANVIL -> anvil(c, a, t);
            case AURORA_CURTAIN -> wall(c, a, t);
            case AURORA_LENS -> lens(c, a, t);
            case AURORA_COMPASS -> compass(c, a, t);
            case AURORA_FIST -> fist(c, a, t);
            case AURORA_KICK -> kick(c, a, t);
            case AURORA_SCRAPSTORM -> scrapstorm(c, a, t);
            case AURORA_SCRAPBURST -> scrapburst(c, a, t);
            case AURORA_SHIFT -> shift(c, a, t);
            case AURORA_ULT_TIDE -> tide(c, a, t);
            case AURORA_ULT_DOME -> magnetosphere(c, a, t);
            case AURORA_ULT_LIGHTS -> lights(c, a, t);
            case AURORA_WAKE -> wake(c, a, t);
            default -> { }
        }
    }

    // =====================================================================================================
    // Who and where
    // =====================================================================================================

    static Vec3 from(Canvas c, Active a) { return a.bound(c) instanceof LivingEntity body ? hand(c, body, true) : a.origin(); }
    static Vec3 middle(Canvas c, Entity e) { return e.getPosition(c.partial).add(0, e.getBbHeight() * .5, 0); }
    /** The thing named in the seed, or where it was. */
    static Vec3 to(Canvas c, Active a) {
        Entity e = a.seed() >= 0 ? c.level.getEntity(a.seed()) : null;
        return e != null ? middle(c, e) : a.target();
    }
    private static Vec3 arc(Vec3 a, Vec3 b, double k, double high) { return a.lerp(b, k).add(0, high * Math.sin(Math.PI * k), 0); }
    /** The end of an animation that lasts as long as its piece says. */
    private static float out(Active a, float t, float over) { return 1 - smooth(a.piece().ticks - over, a.piece().ticks, t); }
    /** Your own move, seen along its own line: held narrower, so it never fills the view. */
    static float slim(Canvas c, Active a) { return a.bound(c) instanceof LivingEntity body && ConjureArt.self(body) ? .5F : 1; }
    private static void tail(Canvas c, Vec3[] path, float height, int seed, float red) {
        streamer(c, path, UP, height, clock(c), band().open(0).tail().alpha(.95F).seed(seed).rayMin(.5F).red(red).boost((p, h) -> .8F * (float) Math.exp(-p.distanceToSqr(path[0]) * 5)));
    }

    // =====================================================================================================
    // Pull
    // =====================================================================================================

    /** Four petals of aurora from the palm to what it takes, turning a quarter turn apart, their hems meeting down the middle. */
    private static void petals(Canvas c, Vec3 palm, Vec3 end, float reveal, float spread, float taut, float alpha, float size, float flow) {
        if (c.solid() || alpha <= .01F) return;
        float clock = clock(c), length = (float) palm.distanceTo(end);
        Vec3[] b = across(end.subtract(palm)), path = line(palm, end, steps(c, palm, 28));
        float wide = size * spread * Math.min(1, length / 5);
        for (int k = 0; k < (minimal() ? 2 : 4); k++) {
            Vec3 way = on(Vec3.ZERO, b, k * HALF_PI + clock * .06, 1);
            streamer(c, path, way, s -> .1F + wide * (float) Math.pow(sin(PI * unit(s)), .7), clock,
                    band().rows(6).reveal(reveal).flow(flow, 3).alpha(alpha).seed(k).rayMin(.4F).hue(1.1F).lift(.04F).boost(taut * .6F));
        }
        cord(c, path, (.13F + .16F * taut) * (size > .8F ? 1 : .6F), alpha, reveal, .55F + .45F * taut, .3F);
    }

    private static void pull(Canvas c, Active a, float t) {
        Vec3 palm = from(c, a), end = to(c, a);
        float taut = smooth(PULL_TAUT - 3, PULL_TAUT, t) * (1 - smooth(PULL_TEAR, PULL_HOME, t)), retract = smooth(PULL_TEAR + 2, PULL_HOME + 3, t);
        // Reeling, the held piece carries on from the taut line.
        float gone = SetPieceClient.superseded(a, Piece.AURORA_REEL, c.level.getGameTime()) ? 1 - smooth(PULL_TAUT, PULL_TAUT + 3, t) : 1;
        petals(c, palm, end, smooth(0, PULL_TAUT - 2, t) * (1 - retract), 1.15F - .6F * smooth(PULL_TAUT - 4, PULL_TAUT, t), .6F * taut, gone * out(a, t, 4), slim(c, a), -.12F);
        if (c.soft()) {
            shine(c, palm, .4F, SEAM, .6F * fade(t, 12, 2, 6) * slim(c, a));
            // What it takes glows from within before it comes loose.
            float k = smooth(2, PULL_TAUT, t) * (1 - smooth(PULL_TEAR, PULL_TEAR + 3, t));
            shine(c, end, a.scale() * 1.1F, TEAL, .4F * k);
            shine(c, end, a.scale() * .5F, SEAM, .55F * k);
        }
        if (a.seed() >= 0) strike(c, end, palm.subtract(end), t - PULL_TEAR, .9F, a.start() < 0 ? 1 : (int) (a.start() & 1023));
    }

    private static void reel(Canvas c, Active a, float t) {
        AuroraBody.Seen seen = AuroraBody.seen(c, a.entity());
        float held = seen == null ? 0 : seen.held().eased(com.jayptucker.heroesevolved.aurora.AuroraService.REELING, c.partial);
        Vec3 palm = from(c, a), end = to(c, a);
        petals(c, palm, end, 1, .55F + .08F * sin(clock(c) * .5F), .35F, held, slim(c, a), -.22F);
        if (c.soft()) shine(c, end, a.scale() * .5F, SEAM, .3F * held);
    }

    /** The poles meet: hoops leave the palm and burst on what is thrown off. */
    private static void push(Canvas c, Active a, float t) {
        Vec3 palm = from(c, a), end = to(c, a), way = end.subtract(palm);
        for (int i = 0; i < 3; i++) {
            float k = (t - i * 1.6F) / 6;
            if (k <= 0 || k >= 1) continue;
            hoop(c, palm.add(way.scale(easeOut(k))), way, (.25F + .75F * k) * slim(c, a), 1 - k, .6F, 0, clock(c), look().alpha(1 - k * k).seed(i));
        }
        strike(c, end, palm.subtract(end), t - 3, 1.2F, a.seed());
    }

    /** A plate torn off, tumbling home on the aurora: the shape of the armour it was. */
    private static void scrap(Canvas c, Active a, float t) {
        Vec3 from = a.origin(), to = from(c, a);
        float k = easeIn(t / 11);
        if (t < 11) {
            Vec3 at = arc(from, to, k, .7);
            net.minecraft.world.item.Item piece = a.seed() <= net.minecraft.world.entity.EquipmentSlot.OFFHAND.ordinal() ? net.minecraft.world.item.Items.IRON_SWORD : a.seed() == net.minecraft.world.entity.EquipmentSlot.HEAD.ordinal() ? net.minecraft.world.item.Items.IRON_HELMET : a.seed() == net.minecraft.world.entity.EquipmentSlot.CHEST.ordinal() ? net.minecraft.world.item.Items.IRON_CHESTPLATE
                    : a.seed() == net.minecraft.world.entity.EquipmentSlot.LEGS.ordinal() ? net.minecraft.world.item.Items.IRON_LEGGINGS : net.minecraft.world.item.Items.IRON_BOOTS;
            c.item(new net.minecraft.world.item.ItemStack(piece), at, new org.joml.Quaternionf().rotationYXZ(t * .5F, t * .3F, t * .3F), 1.1F, new org.joml.Vector3f(), net.minecraft.world.item.ItemDisplayContext.FIXED, false);
            Vec3[] path = new Vec3[12];
            for (int j = 0; j < 12; j++) path[j] = arc(from, to, Math.max(0, k - j * .04F), .7);
            tail(c, path, .45F, 9, 0);
            if (c.soft()) shine(c, at, .5F, SEAM, .55F);
        } else if (c.soft()) shine(c, to, .55F, SEAM, .8F * fade(t - 11, 9, .5F, 8) * slim(c, a));
    }

    /** Lodes flying back to the orbit, each with a short hot tail. */
    private static void home(Canvas c, Active a, float t) {
        Entity body = a.bound(c);
        Vec3 heart = body == null ? a.target().add(0, 1, 0) : body.getPosition(c.partial).add(0, body.getBbHeight() * .56, 0);
        int n = Math.min(minimal() ? 4 : 10, Math.max(1, Math.round(a.scale())));
        for (int i = 0; i < n; i++) {
            float k = (t - i * .7F) / 9;
            if (k <= 0 || k > 1.6F) continue;
            float az = i * 2.4F + a.seed();
            Vec3 slot = flat(heart, .7, az, 0), start = a.origin().add((hash(i, 3) - .5) * .8, .1 + hash(i, 4) * .4, (hash(i, 5) - .5) * .8);
            if (k < 1) {
                float ease = easeIn(k), high = .5F + .5F * hash(i, 6);
                Vec3 at = arc(start, slot, ease, high), next = arc(start, slot, ease + .02, high);
                lode(c, at, next.subtract(at), .4F, 1, 0);
                Vec3[] path = new Vec3[8];
                for (int j = 0; j < 8; j++) path[j] = arc(start, slot, Math.max(0, ease - j * .045F), high);
                tail(c, path, .22F, i, 0);
            } else if (c.soft()) shine(c, slot, .35F, SEAM, .7F * (1.6F - k) / .6F * smooth(.3F, .9F, (float) slot.distanceTo(c.camera())));
        }
    }

    /** Mass Driver: a slug down its hoops, the air it went through hung with light behind it. */
    private static void driver(Canvas c, Active a, float t) {
        Vec3 from = a.origin(), end = a.target(), way = end.subtract(from), d = norm(way);
        double length = way.length(), gone = Math.min(length, t * 7);
        float fade = 1 - smooth(6, 22, t), power = a.scale();
        if (length < .5) return;
        Vec3 tip = from.add(d.scale(gone));
        if (gone < length) { dart(c, tip, d, .45F + .25F * power, .07F + .04F * power, .9F, 1); Radiance.lamp(c, tip, 9, CAST, 2.2F, true, 0, 0); }
        Vec3[] path = line(from, tip, steps(c, from, 34));
        streamer(c, path, UP, s -> (.2F + .55F * s) * power, clock(c), band().alpha(fade).flow(.35F, 5).seed(2).boost(.6F * fade));
        streamer(c, path, UP.scale(-1), s -> (.12F + .3F * s) * power, clock(c), band().alpha(.7F * fade).flow(.35F, 5).seed(5));
        for (int i = 0; i < 7; i++) {
            double at = 1.2 + i * 2.1;
            float since = (float) (t - at / 7);
            if (at > length || since < 0 || since > 14) continue;
            float k = since / 14;
            hoop(c, from.add(d.scale(at)), d, (.35F + .9F * easeOut(k)) * power, 1 - k, .32F, since < 3 ? 1 - since / 3 : 0, clock(c), look().alpha(1 - k).seed(i));
        }
        strike(c, end, d.scale(-1), t - (float) (length / 7), 1.4F * power, 21);
    }

    /** A strip of aurora left standing where she slid: it fades from the tail in. */
    private static void trail(Canvas c, Active a, float t) {
        float life = Math.min(26, a.piece().ticks), k = 1 - t / life;
        if (k <= 0) return;
        Vec3[] path = line(a.origin().add(0, .06, 0), a.target().add(0, .06, 0), 12);
        streamer(c, path, UP, s -> (.55F + .35F * sin(PI * unit(s))) * a.scale(), clock(c), band().rows(5).alpha(.9F * k).seed(a.start() & 7).rise(.3F + .7F * smooth(0, 4, t)));
    }

    // =====================================================================================================
    // Repulse
    // =====================================================================================================

    private static void repulse(Canvas c, Active a, float t) {
        float reach = a.scale(), clock = clock(c);
        boolean low = a.seed() == 2;
        for (int w = 0; w < (a.seed() == 1 ? 2 : 1); w++) {
            float age = t - w * 3;
            if (age <= 0 || age > WAVE_TICKS + 9) continue;
            float r = (float) wave(reach, age), share = r / reach, late = smooth(WAVE_TICKS * .6F, WAVE_TICKS + 9, age);
            float tall = (low ? .5F : .9F + reach * .14F) * (1 - .45F * share) * (w == 0 ? 1 : .7F);
            oval(c, a.origin(), r, tall, clock, ring().n(84).flare(.5F / Math.max(1, r)).wobble(.04F), look().rows(6).alpha((w == 0 ? 1 : .65F) * (1 - late)).seed(3 + w).rayMin(.4F).boost(.7F * (1 - share)));
        }
        // The ground it passes over is lit from under it, and the dark inside it closes again.
        float gone = 1 - smooth(WAVE_TICKS * .7F, 22, t), f = fade(t, 12, .4F, 10);
        Radiance.field(c, a.origin(), (float) wave(reach, Math.min(t, WAVE_TICKS)), 2.4F, .35F, gone, 1.1F, low ? .1F : .34F, 0, .3F);
        Radiance.lamp(c, a.origin().add(0, 1.2, 0), reach * 1.6F, CAST, 1.7F * f, true, 0, 0);
        shine(c, a.origin().add(0, .9, 0), 1 + reach * .22F, SEAM, .6F * f * smooth(1.2F, 3, (float) a.origin().add(0, 1, 0).distanceTo(c.camera())));
    }

    /** Light spreading through the curtain from where something struck it. */
    private static void ripple(Canvas c, Active a, float t) {
        Vec3 n = norm(a.target().subtract(a.origin()));
        float k = t / a.piece().ticks, size = a.scale();
        for (int i = 0; i < 2; i++) {
            float u = unit(k * 1.35F - i * .3F);
            if (u <= 0 || u >= 1) continue;
            hoop(c, a.origin(), n, (.15F + 1.1F * easeOut(u)) * size, 1 - u, .16F * size, 0, clock(c), look().alpha((1 - u) * .9F).seed(i + 4));
        }
        if (c.soft()) { shine(c, a.origin(), .34F * size, SEAM, .7F * fade(t, 7, .3F, 6)); shine(c, a.origin(), 1.1F * size, GREEN, .25F * fade(t, 12, .3F, 11)); }
    }

    /** A cone of curtain driven ahead: a third of a ring, tall in the middle. */
    private static void shove(Canvas c, Active a, float t) {
        Vec3 way = a.target().subtract(a.origin());
        float aim = (float) Math.atan2(way.z, way.x), rise = (float) (way.y / Math.max(.1, way.length())), clock = clock(c);
        for (int w = 0; w < 2; w++) {
            float age = t - w * 2;
            if (age <= 0 || age > WAVE_TICKS + 6) continue;
            float r = (float) wave(a.scale(), age), share = r / a.scale(), alpha = 1 - smooth(WAVE_TICKS * .6F, WAVE_TICKS + 6, age);
            int n = steps(c, a.origin(), 26);
            Vec3[] hem = new Vec3[n + 1], top = new Vec3[n + 1];
            for (int i = 0; i <= n; i++) {
                float u = i / (float) n * 2 - 1, angle = aim + u * .62F, tall = (.7F + 1.3F * share) * (1 - .55F * u * u);
                hem[i] = flat(a.origin(), r, angle, rise * r);
                top[i] = hem[i].add(Math.cos(angle) * tall * .5, tall, Math.sin(angle) * tall * .5);
            }
            curtain(c, hem, top, clock, look().rows(6).open(4).alpha(alpha * (w == 0 ? 1 : .6F)).seed(5 + w).rayMin(.4F).boost(.6F * (1 - share)));
        }
        if (c.soft()) shine(c, a.origin().add(0, 1, 0).add(way.normalize().scale(.6)), 1.3F, SEAM, .5F * fade(t, 9, .4F, 8) * smooth(.8F, 2, (float) a.origin().add(0, 1, 0).distanceTo(c.camera())));
    }

    /** The ground's field pushing something up (or, seed 1, holding what comes down to it; 2, a friend lifted). */
    private static void leap(Canvas c, Active a, float t) {
        Vec3 at = a.seed() > 0 ? a.at(c) : a.origin();
        float k = t / a.piece().ticks, f = 1 - smooth(.5F, 1, k), clock = clock(c);
        oval(c, at.add(0, .05, 0), a.scale() * (.45F + .55F * easeOut(k * 1.6F)), 1.1F * (1 - .5F * k), clock, ring().n(36).flare(.35F), look().rows(5).alpha(f).seed(2).boost(.5F * (1 - k)));
        if (a.seed() != 1) oval(c, at.add(0, .05, 0), a.scale() * .42F, 2.6F * easeOut(k * 2), clock, ring().n(18).flare(.02F).wobble(.15F), look().rows(8).alpha(.7F * f).seed(6).lift(.12F));
        Radiance.field(c, at, a.scale(), 1.6F, .4F, f, .9F, .16F, 0, .7F);
    }

    /** Anchored: the field has hold of the ground under them, and the iron in it stands up round their feet. */
    private static void anchor(Canvas c, Active a, float t) {
        float life = a.scale() * 20, k = Math.min(1, fade(t, life, 4, 6));
        if (t > life) return;
        Vec3 at = a.at(c);
        // Iron dust climbs out of the ground round the feet and stands there, holding them.
        Radiance.field(c, at, 1.25F, 1.6F, .45F + .08F * sin(clock(c) * .12F), k, .85F, .3F, 0, .2F);
        for (int i = 0; i < 6; i++) bristle(c, flat(at, .52, i / 6F * TWO_PI + .3F, .01), UP, .17F, .42F, easeOut((t - i * .5F) / 4) * k, 3, .9F, 0, i * 5);
        oval(c, at.add(0, .04, 0), .72F, .32F, clock(c), ring().n(30).flare(-.3F).wobble(.03F), look().rows(4).alpha(.8F * k).seed(1));
    }

    // =====================================================================================================
    // Fields
    // =====================================================================================================

    /** Where shots lately met the field, as light running out through a curtain of it. */
    static Boost struck(Canvas c, float speed, float width) {
        java.util.List<Active> hits = SetPieceClient.running(Piece.AURORA_RIPPLE);
        if (hits.isEmpty()) return null;
        int n = Math.min(8, hits.size());
        Vec3[] at = new Vec3[n];
        float[] age = new float[n];
        for (int i = 0; i < n; i++) { Active hit = hits.get(hits.size() - 1 - i); at[i] = hit.origin(); age[i] = hit.age(c.partial); }
        return (p, h) -> {
            float g = 0;
            for (int i = 0; i < n; i++) {
                float d = (float) p.distanceTo(at[i]), run = (d - age[i] * speed) / width, near = d / width;
                g += 1.2F * (float) Math.exp(-run * run) * (1 - age[i] / 16) + 1.6F * (float) Math.exp(-near * near) * Math.max(0, 1 - age[i] / 7);
            }
            return g;
        };
    }

    private static void dome(Canvas c, Active a, float t) {
        // A friend's: it stands for as long as its seed says, though the piece itself is short.
        float life = Math.min(a.seed(), a.piece().ticks);
        corona(c, a.at(c), a.scale(), clock(c), AuroraShapes.dome().rise(easeOut(t / DOME_RISE)).alpha(Math.min(1, fade(t, life, 1, 10))).boost(struck(c, .2F, .55F)));
    }

    /** Grounding: a bolt or a blast poured down the outside of the field into the earth. */
    private static void grounded(Canvas c, Active a, float t) {
        float k = easeOut(t / 7), f = 1 - smooth(9, 24, t), clock = clock(c);
        for (int i = 0; i < 6; i++) {
            float angle = i / 6F * TWO_PI + clock * .03F;
            Vec3[] path = new Vec3[13];
            for (int j = 0; j <= 12; j++) path[j] = loop(a.target(), angle, j / 12.0 * .98, a.scale() * 1.2, 2.5);
            streamer(c, path, new Vec3(Math.cos(angle), .2, Math.sin(angle)), .4F, clock, band().reveal(k).alpha(f).seed(i).flow(.3F, 3).boost(.8F * (1 - smooth(0, 9, t))));
        }
        oval(c, a.target().add(0, .05, 0), a.scale() * (.8F + 2.2F * k), .6F, clock, ring().n(48), look().rows(4).alpha(f * smooth(3, 6, t)).seed(9));
        if (c.soft()) shine(c, a.origin(), 1.4F, SEAM, .7F * fade(t, 9, .5F, 8));
    }

    /** A hanging wall of aurora across the way. */
    private static void wall(Canvas c, Active a, float t) {
        Vec3 aim = a.facing(), side = new Vec3(-aim.z, 0, aim.x);
        float clock = clock(c), rise = easeOut(t / 9), f = out(a, t, 16);
        Boost hits = struck(c, .2F, .6F);
        for (int layer = 0; layer < 3; layer++) {
            int n = steps(c, a.origin(), 54);
            Vec3[] hem = new Vec3[n + 1], top = new Vec3[n + 1];
            for (int i = 0; i <= n; i++) {
                float u = i / (float) n - .5F, fold = .28F * sin(u * 16 + clock * .05F + layer * 2) + .12F * sin(u * 37 - clock * .08F);
                hem[i] = a.origin().add(side.scale(u * CURTAIN_WIDTH)).add(aim.scale(fold + (layer - .5F) * .35F)).add(0, .05 + layer * .25, 0);
                top[i] = hem[i].add(aim.scale(-fold * .5)).add(0, CURTAIN_HEIGHT * (.85 + .2 * sin(u * 9 + layer - clock * .04F)), 0);
            }
            curtain(c, hem, top, clock, look().rows(9).open(4).alpha(f * (1 - .18F * layer)).rise(rise).seed(layer * 3 + 1).rayMin(layer == 1 ? .55F : .16F).rays(1.7F, 2).lift(.025F).boost(hits));
        }
        Radiance.lane(c, a.origin().subtract(side.scale(CURTAIN_WIDTH * .5)), a.origin().add(side.scale(CURTAIN_WIDTH * .5)), 1.1F, 1.8F, .5F, f * rise, .75F, .26F, 0, .4F);
        for (int i = -1; i <= 1; i += 2) Radiance.lamp(c, a.origin().add(side.scale(i * CURTAIN_WIDTH * .25)).add(0, 1.4, 0), 7, CAST, .8F * f * rise, false, 0, 0);
    }

    /** Field Lens: three hoops in the air, one inside another, turning opposite ways. */
    private static void lens(Canvas c, Active a, float t) {
        Vec3 aim = norm(a.target().subtract(a.origin()));
        float open = easeOut(t / 8), f = out(a, t, 12), clock = clock(c), size = a.scale(), lit = 0;
        for (Active hit : SetPieceClient.running(Piece.AURORA_RIPPLE)) if (hit.origin().distanceTo(a.origin()) < size + .4F) lit = Math.max(lit, 1 - hit.age(c.partial) / 12);
        for (int i = 0; i < 3; i++) hoop(c, a.origin().add(aim.scale(.16 * i)), aim, size * open * (1 - .3F * i), .55F + .45F * lit, .34F, lit * .5F, (i % 2 == 0 ? 1 : -1) * clock, look().alpha(f * (1 - .2F * i)).seed(i * 2));
        shine(c, a.origin(), size * open, SEAM, .5F * lit);
    }

    /** Compass Needle: a fold of aurora leans out of her toward the vein, and the vein answers. */
    private static void compass(Canvas c, Active a, float t) {
        Vec3 way = a.target().subtract(a.at(c).add(0, 1.2, 0)), d = norm(way), at = a.at(c).add(0, 1.0, 0).add(norm(way.multiply(1, 0, 1)).scale(.9));
        float f = Math.min(1, fade(t, a.piece().ticks, 5, 10));
        Vec3 across = norm(d.cross(UP));
        Vec3[] path = line(at, at.add(d.scale(Math.min(7, way.length()))), 20);
        for (int i = 0; i <= 20; i++) path[i] = path[i].add(across.scale(.22 * Math.sin(i * .5 - t * .2) * (i / 20.0))).add(0, .12 * Math.sin(i * .37 + t * .13), 0);
        streamer(c, path, UP, s -> .55F * (1 - .5F * s), clock(c), band().tail().open(2).reveal(smooth(0, 12, t)).alpha(.8F * f * slim(c, a)).flow(.08F, 2).rayMin(.4F));
        shine(c, a.target(), 1.1F, GREEN, .6F * f * smooth(5, 12, t) * (.8F + .2F * sin(t * .5F)));
    }

    // =====================================================================================================
    // Ribbons
    // =====================================================================================================

    /** The whip: a loose S from the hand that pulls taut as it lands. */
    private static void ribbon(Canvas c, Active a, float t) {
        Vec3 palm = from(c, a), end = to(c, a), side = norm(end.subtract(palm).multiply(1, 0, 1)).cross(UP);
        float reveal = smooth(WHIP_OUT - 2, WHIP_LANDS, t), taut = smooth(WHIP_LANDS - 1, WHIP_LANDS + 3, t), back = smooth(WHIP_LANDS + 5, a.piece().ticks, t), loose = (1 - taut) * slim(c, a);
        Vec3[] path = whip(palm, end, side, loose, t, 30);
        Vec3 tip = path[Math.min(30, Math.round(reveal * 30))];
        streamer(c, path, UP, s -> .52F + .15F * sin(s * 9 - t * .3F), clock(c), band().reveal(reveal * (1 - back)).flow(.25F, 4).seed(2).rayMin(.5F).boost((p, h) -> t < WHIP_LANDS + 2 ? (float) Math.exp(-p.distanceToSqr(tip) * 3) : 0));
        cord(c, path, .16F, slim(c, a), reveal * (1 - back), .6F + .4F * taut, .7F);
        if (c.soft() && t < WHIP_LANDS) shine(c, tip, .5F, SEAM, .8F * reveal);
    }
    private static Vec3[] whip(Vec3 palm, Vec3 end, Vec3 side, float loose, float t, int n) {
        Vec3[] path = new Vec3[n + 1];
        for (int i = 0; i <= n; i++) {
            float s = i / (float) n;
            path[i] = palm.lerp(end, s).add(0, (1.1 * Math.sin(Math.PI * s) + .25 * Math.sin(s * 9.4 - t * .6)) * loose, 0).add(side.scale(.5 * Math.sin(s * 6.28 - t * .5) * loose));
        }
        return path;
    }

    /** A coil round whoever is held: the legs, or (bit 8) the whole of them, hung on two more that rise out of the ground. */
    private static void bound(Canvas c, Active a, float t) {
        if (!(a.bound(c) instanceof LivingEntity foe) || !foe.isAlive()) return;
        int ticks = a.seed() & 255;
        boolean whole = (a.seed() >> 8 & 1) != 0, again = (a.seed() >> 9 & 1) != 0;
        if (t > ticks || SetPieceClient.superseded(a, Piece.AURORA_BOUND, c.level.getGameTime())) return;
        float wrap = again ? 1 : smooth(0, whole ? 9 : 6, t), f = 1 - smooth(ticks - 6, ticks, t), clock = clock(c), r = foe.getBbWidth() * .5F + .12F;
        Vec3 feet = foe.getPosition(c.partial);
        double high = whole ? foe.getBbHeight() * .98 : Math.min(.75, foe.getBbHeight() * .4);
        int n = steps(c, feet, whole ? 60 : 36);
        Vec3[] coil = new Vec3[n + 1];
        for (int i = 0; i <= n; i++) { float s = i / (float) n; coil[i] = flat(feet, r, s * (whole ? 5 : 2.6) * TWO_PI + clock * .05, .06 + high * s); }
        streamer(c, coil, UP, .17F, clock, look().rows(3).reveal(wrap).flow(.3F, 5).alpha(f).seed(5).rayMin(.55F).boost(.6F * (again ? 0 : 1 - smooth(4, 12, t))));
        if (c.soft()) shine(c, feet.add(0, high * .5, 0), r * 2.2F, TEAL, .16F * f);
        // Off the ground, it hangs on something.
        double over = 0;
        while (over < 4 && c.level.getBlockState(net.minecraft.core.BlockPos.containing(feet.x, feet.y - over - .1, feet.z)).getCollisionShape(c.level, net.minecraft.core.BlockPos.containing(feet.x, feet.y - over - .1, feet.z)).isEmpty()) over += .5;
        if (whole && over > .8 && over < 4) for (int side = -1; side <= 1; side += 2) {
            Vec3 root = feet.add(side * 1.5, -over + .02, .3 * side), top = feet.add(0, foe.getBbHeight() * .5, 0);
            Vec3[] path = new Vec3[21];
            for (int i = 0; i <= 20; i++) { double s = i / 20.0; path[i] = root.lerp(top, s).add(side * .35 * Math.sin(Math.PI * s), 0, 0); }
            streamer(c, path, new Vec3(.6, .7, 0), .32F, clock, band().flow(.15F, 3).alpha(f).seed(side + 7).rayMin(.4F));
        }
    }

    /** The ribbon she swings on, from her hand to the hook. */
    private static void swing(Canvas c, Active a, float t) {
        AuroraBody.Seen seen = AuroraBody.seen(c, a.entity());
        float held = seen == null ? 0 : seen.held().eased(com.jayptucker.heroesevolved.aurora.AuroraService.SWING, c.partial);
        if (SetPieceClient.superseded(a, Piece.AURORA_SWING, c.level.getGameTime()) || held <= 0) return;
        Vec3 palm = from(c, a);
        Vec3[] path = whip(palm, a.origin(), new Vec3(1, 0, 0), 1 - smooth(1, 5, t), t, 26);
        cord(c, path, .16F, held * slim(c, a), smooth(0, 4, t), .8F, .7F);
        streamer(c, path, new Vec3(.5, .5, .5), .5F, clock(c), band().reveal(smooth(0, 4, t)).alpha(held).flow(.2F, 4).seed(3).rayMin(.5F));
        if (c.soft()) shine(c, a.origin(), .6F, SEAM, .5F * held);
    }

    /** A strip laid low across the ground behind her: it trips. */
    private static void trip(Canvas c, Active a, float t) {
        // The server's cast keeps the line for longer than the piece: these are laid one after another, and overlap.
        float f = Math.min(1, fade(t, a.piece().ticks, 2, 7));
        streamer(c, line(a.origin().add(0, .28, 0), a.target().add(0, .28, 0), 6), UP, .28F, clock(c), look().rows(3).alpha(f).seed(4).rayMin(.6F).flow(.2F, 1));
    }

    /** Two foes tied to each other, or (seed below 0) one tied to a post. */
    private static void tie(Canvas c, Active a, float t) {
        int ticks = a.seed() < 0 ? -1 - a.seed() : 130;
        Entity one = a.bound(c), two = a.seed() < 0 ? null : c.level.getEntity(a.seed());
        if (one == null || !one.isAlive() || a.seed() >= 0 && (two == null || !two.isAlive()) || t > ticks) return;
        Vec3 from = middle(c, one), to = two == null ? a.target() : middle(c, two);
        double sag = Math.max(0, 1.4 - from.distanceTo(to) * .18);
        Vec3[] path = new Vec3[21];
        for (int i = 0; i <= 20; i++) { double s = i / 20.0; path[i] = from.lerp(to, s).subtract(0, sag * Math.sin(Math.PI * s), 0); }
        float f = Math.min(1, fade(t, ticks, 3, 8));
        cord(c, path, .11F, f, smooth(0, 5, t), .6F, .2F);
        streamer(c, path, UP, .42F, clock(c), band().reveal(smooth(0, 5, t)).alpha(f).flow(.18F, 4).seed(6).rayMin(.5F));
        streamer(c, path, UP.scale(-1), .16F, clock(c), band().reveal(smooth(0, 5, t)).alpha(.7F * f).flow(.18F, 4).seed(8).rayMin(.5F));
    }

    /** A ring of ribbon lying in wait: low and dim, so it can be missed. */
    private static void trap(Canvas c, Active a, float t) {
        float life = 66, f = Math.min(1, fade(t, life, 6, 6));
        if (t > life) return;
        oval(c, a.origin().add(0, .04, 0), a.scale(), .22F, clock(c), ring().n(34).spin(.02F).wobble(.05F), look().rows(3).alpha(.5F * f).seed(2).rayMin(.5F));
        Radiance.field(c, a.origin(), a.scale() * 1.02F, 1.4F, .18F, .5F * f, .7F, .18F, 0, .6F);
    }

    /** Lash: a wide band thrown across, back, and then straight down. */
    private static void lash(Canvas c, Active a, float t) {
        Vec3 palm = from(c, a), aim = norm(a.target().subtract(a.origin()).multiply(1, 0, 1)), side = aim.cross(UP);
        int step = a.seed();
        float k = smooth(1, 6, t), f = 1 - smooth(8, 18, t);
        Vec3[] path = new Vec3[31], up = new Vec3[31];
        for (int i = 0; i <= 30; i++) {
            float s = i / 30F, lag = k * 1.35F - s * .35F, swept = unit(lag);
            Vec3 way;
            if (step < 2) {
                double angle = (step == 0 ? 1 : -1) * Mth.lerp(swept, 1.25, -1.1);
                way = aim.scale(Math.cos(angle)).add(side.scale(Math.sin(angle)));
            } else { double angle = Mth.lerp(swept, 1.9, -.1); way = aim.scale(Math.cos(angle)).add(0, Math.sin(angle), 0); }
            path[i] = palm.add(way.scale(LASH_RANGE * s * smooth(0, 4, t)));
            up[i] = path[i].add(0, .34 + .5 * s, 0);
        }
        Vec3 tip = path[30];
        cord(c, path, .15F, f, 1, .75F, step * .3F);
        curtain(c, path, up, clock(c), band().rows(5).alpha(f).flow(.3F, 4).seed(step).rayMin(.55F).boost((p, h) -> .9F * (float) Math.exp(-p.distanceToSqr(tip) * .6)));
        if (c.soft()) shine(c, tip, .9F, SEAM, .7F * fade(t - 4, 8, 1, 6));
        if (step == 2) strike(c, a.origin().add(aim.scale(LASH_RANGE * .8)).multiply(1, 0, 1).add(0, a.target().y - 1, 0), UP, t - 6, 1.5F, 8);
    }

    /** A net of ribbons thrown out, opening as it falls. */
    private static void web(Canvas c, Active a, float t) {
        float k = unit(t / 9), open = easeOut(k), f = 1 - smooth(18, a.piece().ticks, t), clock = clock(c), r = a.scale() * open;
        Vec3 at = arc(a.origin(), a.target().add(0, .08, 0), k, 2.2 * (1 - k * .4));
        // Spun like a real web: uneven spokes, and threads that sag between them. Never rings round a cross.
        int spokes = 9;
        float[] turn = new float[spokes + 1], far = new float[spokes + 1];
        for (int i = 0; i <= spokes; i++) { int s = i % spokes; turn[i] = (i + .5F * hash(81, s)) / spokes * TWO_PI + clock * .006F; far[i] = r * (.82F + .2F * hash(82, s)); }
        for (int i = 0; i < spokes; i++) {
            float droop = k < 1 ? -.55F * open : .03F, glow = .55F + .45F * sin(clock * .2F + i * 2.3F);
            cord(c, line(at, flat(at, far[i], turn[i], droop), 8), .10F, f, 1, .45F + .4F * glow, i * .13F);
            for (int ring = 1; ring <= 4; ring++) {
                float u = (ring + .35F * hash(83, i + ring)) / 4.4F, v = (ring + .35F * hash(83, (i + 1) % spokes + ring)) / 4.4F;
                Vec3[] thread = new Vec3[5];
                for (int q = 0; q <= 4; q++) {
                    float s = q / 4F, sag = 1 - .17F * sin(PI * s), out = Mth.lerp(s, u * far[i], v * far[i + 1]) * sag;
                    thread[q] = flat(at, out, Mth.lerp(s, turn[i], turn[i + 1]), droop * out / Math.max(.1F, r) + (k < 1 ? 0 : .05 + .04 * Math.sin(clock * .3 + ring + i)));
                }
                cord(c, thread, .055F, .8F * f, 1, .35F, ring * .21F + i * .07F);
            }
        }
        // Down, it draws up round whoever stands in it.
        if (k >= 1) oval(c, at, r * .94F, .75F * smooth(9, 13, t), clock, ring().n(40).flare(-.12F).wobble(.05F), look().rows(4).alpha(.8F * f).seed(6).rayMin(.2F));
        mark(c, a.target(), a.scale(), t / 9, fade(t, 15, 1, 6), 0, .5F);
    }

    // =====================================================================================================
    // Lodes thrown
    // =====================================================================================================

    private static double bow(Active a) { return (a.seed() >>> 16) / 8.0 - 8; }

    private static void blade(Canvas c, Active a, float t) {
        boolean needle = a.piece() == Piece.AURORA_NEEDLE;
        float flight = a.scale();
        // It has turned for home: the way back is its own piece.
        for (Active back : SetPieceClient.running(Piece.AURORA_LODE_HOME)) if ((back.seed() & 0xFFFF) == (a.seed() & 0xFFFF) && back.start() >= a.start()) return;
        if (t > flight + 2) return;
        Vec3 aim = a.bound(c) instanceof LivingEntity foe && foe.isAlive() ? middle(c, foe) : a.target();
        flying(c, k -> AuroraGeometry.lode(a.origin(), aim, bow(a), k), Math.min(1, t / flight), flight, needle, a.seed());
    }
    private static void bladeHome(Canvas c, Active a, float t) {
        float flight = a.scale();
        if (t > flight + 6) return;
        Entity body = a.bound(c);
        Vec3 heart = body == null ? a.target() : body.getPosition(c.partial).add(0, body.getBbHeight() * .56, 0);
        double high = Math.min(2.2, a.origin().distanceTo(heart) * .16), side = -bow(a);
        if (t < flight) flying(c, k -> AuroraGeometry.lode(a.origin(), heart, side, k).add(0, high * Math.sin(Math.PI * k), 0), t / flight, flight, false, a.seed());
        else if (c.soft()) shine(c, heart, .4F, SEAM, .6F * (1 - (t - flight) / 6) * smooth(.5F, 1.4F, (float) heart.distanceTo(c.camera())));
    }
    private interface Path { Vec3 at(double k); }
    private static void flying(Canvas c, Path way, float k, float flight, boolean needle, int seed) {
        Vec3 at = way.at(k), before = way.at(Math.max(0, k - .04)), d = k < .02 ? way.at(.04).subtract(at) : at.subtract(before);
        float spin = clock(c) * 1.2F + (seed & 31);
        // A blade turns end over end as it goes; a flechette flies straight.
        Vec3[] b = across(d);
        Vec3 dir = needle ? norm(d) : norm(d).scale(cos(spin)).add(b[1].scale(sin(spin)));
        lode(c, at, dir, needle ? .5F : .62F, 1, 0);
        Vec3[] path = new Vec3[11];
        for (int j = 0; j <= 10; j++) path[j] = way.at(Math.max(0, k - j * .45 / flight));
        tail(c, path, needle ? .12F : .3F, seed & 7, 0);
        if (c.soft()) shine(c, at, needle ? .22F : .4F, TEAL, .5F);
    }

    /** Down from above: the spot is marked, then a Lode is driven to the head into the ground. */
    private static void drive(Canvas c, Active a, float t) {
        float lands = a.seed();
        Vec3 high = a.target().add(0, 6, 0).add(a.origin().subtract(a.target()).normalize().scale(1.5));
        mark(c, a.target(), a.scale() * .85F, t / lands, t < lands ? Math.min(1, t) : 1 - unit((t - lands) / 7), 0, .2F);
        if (t < lands) {
            float up = easeOut(t / (lands * .5F)), down = easeIn((t - lands * .55F) / (lands * .45F));
            Vec3 at = a.origin().lerp(high, up).lerp(a.target(), down), was = a.origin().lerp(high, up).lerp(a.target(), Math.max(0, down - .3F));
            lode(c, at, UP, .7F, 1, 0);
            if (down > 0) tail(c, line(at, was, 8), .4F, 3, 0);
        } else {
            strike(c, a.target().add(0, .06, 0), UP, t - lands, 1.3F, (int) a.start() & 63);
            float k = (t - lands) / 9;
            if (k < 1) oval(c, a.target().add(0, .03, 0), .3F + 1.6F * easeOut(k), .8F * (1 - k), clock(c), ring().n(30), look().rows(4).alpha(1 - k).seed(2));
        }
    }

    /** Lodes under the ground's skin: only their tips show, quivering, and a breath of light round them. */
    private static void mine(Canvas c, Active a, float t) {
        float life = 64, f = Math.min(1, fade(t, life, 5, 5));
        if (t > life) return;
        float breath = .5F + .5F * sin(clock(c) * .16F);
        Radiance.field(c, a.origin(), .85F, 1.2F, .25F + .3F * breath, .75F * f, .6F, .24F, 0, .9F);
        bristle(c, a.origin(), UP, .24F, .17F + .03F * breath, f, 5, .6F, 0, 3);
        oval(c, a.origin().add(0, .03, 0), .34F, .14F, clock(c), ring().n(18), look().rows(3).alpha(.5F * f).seed(1));
    }
    private static void mineBurst(Canvas c, Active a, float t) {
        // In (six ticks), then up.
        float in = unit(t / 6), clock = clock(c), k = unit((t - 6) / 12);
        if (t < 7) oval(c, a.origin().add(0, .05, 0), a.scale() * (1 - .85F * easeIn(in)), .9F, clock, ring().n(60).flare(-.1F), look().rows(5).alpha(smooth(0, 2, t)).seed(4).boost(.4F * in));
        if (t < 6) return;
        for (int i = 0; i < 3; i++) lode(c, flat(a.origin(), .5 + .3 * k, i * 2.1, 2.8 * easeOut(k * 1.4F)), UP, .7F, 1 - k, 0);
        oval(c, a.origin().add(0, .05, 0), .6F + .5F * k, 3.4F * easeOut(k * 1.6F), clock, ring().n(24).flare(.05F).wobble(.15F), look().rows(9).alpha(1 - k).seed(7).lift(.15F).boost(.7F * (1 - k)));
        strike(c, a.origin().add(0, .1, 0), UP, t - 6, 1.7F, 14);
    }

    // =====================================================================================================
    // Rail Line, Anvil Call
    // =====================================================================================================

    private static void rail(Canvas c, Active a, float t) {
        float ride = a.seed() - RAIL_OUT - 6, clock = clock(c), out = unit(t / RAIL_OUT), back = smooth(a.seed() - 6, a.seed(), t);
        if (t > a.seed()) return;
        // Bound: the foe she rides to moves, and the line goes with it.
        Vec3 from = a.origin(), to = a.bound(c) != null ? middle(c, a.bound(c)) : a.target(), aim = to.subtract(from);
        int n = steps(c, from, 34);
        Vec3[] path = new Vec3[n + 1];
        for (int i = 0; i <= n; i++) path[i] = AuroraGeometry.rail(from, to, Mth.lerp(i / (double) n, back, out)).add(0, .25, 0);
        cord(c, path, .14F, 1, 1, .7F, .4F);
        streamer(c, path, UP, .9F, clock, band().rows(6).flow(.2F, 4).seed(1).rayMin(.5F).lift(.05F));
        streamer(c, path, UP.scale(-1), .4F, clock, band().flow(.2F, 4).alpha(.7F).seed(4).rayMin(.5F));
        int hoops = Math.clamp(Math.round((float) aim.length() / 2.2F), 2, 12);
        for (int i = 0; i < hoops; i++) {
            double k = (i + 1.0) / (hoops + 1);
            float appear = smooth((float) k * RAIL_OUT, (float) k * RAIL_OUT + 3, t), passed = t - RAIL_OUT - (float) k * ride, flash = passed > 0 ? Math.max(0, 1 - passed / 7) : 0;
            if (appear <= 0 || back > k) continue;
            Vec3 at = AuroraGeometry.rail(from, to, k).add(0, .9, 0), along = AuroraGeometry.rail(from, to, k + .03).add(0, .9, 0).subtract(at);
            hoop(c, at, along, (1.05F + .35F * flash) * appear, .3F + .7F * flash, .5F, flash, clock, look().alpha(appear).seed(i));
        }
        if (c.soft()) shine(c, to, .8F, SEAM, .45F * out * (1 - back));
    }

    /** Anvil Call: the spot is marked, Lodes stream up into an anvil's shape, and it comes down. */
    private static void anvil(Canvas c, Active a, float t) {
        Vec3 at = a.target(), high = at.add(0, ANVIL_HEIGHT, 0);
        float form = unit(t / ANVIL_FORMS), fall = easeIn((t - ANVIL_FORMS) / (float) (ANVIL_LANDS - ANVIL_FORMS)), clock = clock(c), after = t - ANVIL_LANDS;
        mark(c, at, a.scale(), t / ANVIL_LANDS, after < 0 ? Math.min(1, t / 3) : 1 - unit(after / 12), 0, .1F);
        Vec3 spot = high.lerp(at, unit(fall));
        // Each Lode that arrives is taken into it, and it stands up that much larger.
        float whole = 0;
        for (int i = 0; i < 5; i++) {
            float lands = 6 + i * 2.6F, built = unit((t - lands) / 3);
            if (t < lands + 3) {
                float k = easeIn((t - lands + 6) / 6);
                if (k > 0 && k < 1) {
                    Vec3 p = arc(a.origin(), high, k, 1.5), before = arc(a.origin(), high, Math.max(0, k - .2), 1.5);
                    lode(c, p, p.subtract(before), .5F, 1, 0);
                    tail(c, line(p, before, 8), .3F, i, 0);
                }
            }
            whole += .2F * easeOut(built);
            shine(c, spot.add(0, 1.4, 0), 2.6F, SEAM, .55F * fade(t - lands, 7, .5F, 6));
        }
        float size = 1.55F * (.22F + .78F * whole) * smooth(0, 1, whole * 5);
        if (after < 0) {
            Vec3 mid = spot.add(0, size, 0);
            c.block(net.minecraft.world.level.block.Blocks.ANVIL.defaultBlockState(), mid, size, size, size, (1 - form) * 2.4F, 0, 0);
            // Held up in a cradle of aurora until it is let go.
            AuroraShapes.petals(c, spot.add(0, -.8, 0), 1.2 + size * .7, 1.6 + size * 2.2, clock, .8F * smooth(0, 6, t) * (1 - unit(fall * 2)), 0, 4);
            shine(c, mid, size * 1.8F, GREEN, .35F * smooth(0, 4, t));
        } else if (after < 9) {
            // Driven in to its waist, and gone back to Lodes.
            float left = 1 - smooth(4, 9, after);
            c.block(net.minecraft.world.level.block.Blocks.ANVIL.defaultBlockState(), at.add(0, 1.55 * left - .35, 0), 1.55F * left, 1.55F * left, 1.55F * left, 0, .06F, .05F);
        }
        if (t >= ANVIL_FORMS && after < 0) oval(c, spot.add(0, .4, 0), 1.1F, 3.5F * unit(fall * 1.6F), clock, ring().n(30).flare(-.05F).wobble(.12F), look().rows(8).alpha(.9F).seed(3).lift(.2F).boost(.4F));
        if (after >= 0) {
            float k = after / 14;
            strike(c, at.add(0, .1, 0), UP, after, 2.6F, 31);
            for (int i = 0; i < 5; i++) { float g = i / 5F * TWO_PI + .4F, u = easeOut(after / 9); if (after < 16) lode(c, flat(at, .6 + 1.9 * u, g, .3 + 1.6 * sin(PI * unit(after / 16))), new Vec3(Math.cos(g), 1 - u, Math.sin(g)), .6F, 1 - after / 16, 0); }
            Radiance.lamp(c, at.add(0, 1, 0), 11, CAST, 3.2F * (1 - unit(after / 14)), true, 0, 0);
            if (k < 1) oval(c, at.add(0, .05, 0), .8F + (a.scale() + 1) * easeOut(k), 2 * (1 - k), clock, ring().n(60).flare(.1F), look().rows(6).alpha(1 - k).seed(5).boost(.6F * (1 - k)));
        }
    }
    // =====================================================================================================
    // Lodestone style
    // =====================================================================================================

    /** A fist's reach of aurora past the knuckles, and the jolt where it lands. */
    private static void fist(Canvas c, Active a, float t) {
        Vec3 from = a.bound(c) instanceof LivingEntity body ? hand(c, body, a.seed() == 1) : a.origin(), way = a.target().subtract(from);
        float k = easeOut(t / 3), f = 1 - smooth(3, 10, t);
        hoop(c, from.add(way.scale(.5 * k)), way, (.16F + .22F * k) * a.scale(), .9F, .2F, 0, clock(c), look().alpha(f).seed(1));
        streamer(c, line(from, from.add(way.scale(k)), 10), UP, s -> .1F + .2F * s * a.scale(), clock(c), band().open(1).alpha(f).seed(2).rayMin(.6F));
        if (c.soft()) shine(c, from, .35F * a.scale(), SEAM, .7F * f * slim(c, a));
    }

    private static void kick(Canvas c, Active a, float t) {
        Vec3 aim = a.facing(), side = aim.cross(UP);
        float k = easeOut((t - 1) / 5), f = 1 - smooth(5, 14, t);
        // The heel's path: a third of a ring at the waist, thrown out as it lands.
        Vec3[] hem = new Vec3[21], top = new Vec3[21];
        for (int i = 0; i <= 20; i++) {
            double s = i / 20.0, angle = Mth.lerp(Math.max(0, k - s * .55), -1.9, .35), r = 1.5 + .6 * k;
            hem[i] = a.at(c).add(0, .75 + .35 * k, 0).add(aim.scale(Math.cos(angle) * r)).add(side.scale(Math.sin(angle) * r));
            top[i] = hem[i].add(0, .55, 0);
        }
        Vec3 heel = hem[0];
        curtain(c, hem, top, clock(c), band().open(2).tail().alpha(f).seed(3).rayMin(.6F).boost((p, h) -> .8F * f * (1 - h) * (float) Math.exp(-p.distanceToSqr(heel) * 1.2)));
        strike(c, a.target(), aim.scale(-1), t - 4, 1.3F, 6);
    }

    // =====================================================================================================
    // The storm, and what is left after it
    // =====================================================================================================

    /** A pillar of aurora into the sky, and a low ring running out from under her. */
    private static void storm(Canvas c, Active a, float t) {
        // Their awakening opens the storm too, and has a sky of its own.
        for (Active w : SetPieceClient.running(Piece.AURORA_WAKE)) if (w.seed() >= 0 && w.entity() == a.entity()) return;
        Vec3 at = a.at(c);
        float k = t / a.piece().ticks, f = fade(t, a.piece().ticks, 1, 16), clock = clock(c);
        // Loose folds with the sky between them, clear of the body inside, and gone up after the light by the end.
        crown(c, at.add(0, 15 + 5 * k, 0), 2 + 13 * easeOut(t / 14), 6 + 3 * k, clock, f, 0, 8);
        Radiance.lamp(c, at.add(0, 2.4, 0), 18, CAST, 2.6F * f, true, 0, 0);
        for (int i = 0; i < 4; i++)
            oval(c, at.add(0, .1 + (9 + 5 * i) * k * k, 0), 1.6F + .9F * k, 30 * smooth(0, 6, t), clock, ring().n(34).arc(.36F, i * TWO_PI / 4 + clock * .04F).flare(.01F).wobble(.12F),
                    look().rows(16).foot(.32F * smooth(0, .12F, k)).alpha(f).seed(8 + i).rayMin(.08F).rays(1, 1.4F).lift(.05F));
        oval(c, at.add(0, .05, 0), .5F + 7 * easeOut(k * 1.4F), 1.3F * (1 - k), clock, ring().n(70).flare(.1F), look().rows(6).alpha(f).seed(4).boost(.5F * (1 - k)));
        if (c.soft()) shine(c, at.add(0, 1.2, 0), 1.2F, GREEN, .35F * f * smooth(1, 3, (float) at.add(0, 1, 0).distanceTo(c.camera())));
    }

    private static void magnetized(Canvas c, Active a, float t) {
        Entity foe = a.bound(c);
        if (foe == null || !foe.isAlive()) return;
        float f = Math.min(1, fade(t, a.piece().ticks, 4, 14)), clock = clock(c), r = foe.getBbWidth() * .6F + .15F;
        Vec3 at = foe.getPosition(c.partial).add(0, foe.getBbHeight() * .62, 0);
        // Two short arcs circling the chest, opposite one another: a needle's two ends.
        for (int i = 0; i < 2; i++) oval(c, at, r, .22F, clock, ring().n(30).arc(.28F, i * PI + clock * .09F).wobble(0).flare(0), look().rows(3).alpha(.85F * f).seed(i).rayMin(.6F).red(i));
    }

    /** Lodes she dropped, lying dull until they are pulled home. */
    private static void fallen(Canvas c, Active a, float t) {
        for (Active back : SetPieceClient.running(Piece.AURORA_HOME)) if (back.start() > a.start() && back.origin().distanceToSqr(a.origin()) < .5) return;
        int n = Math.min(20, Math.round(a.scale()));
        for (int i = 0; i < n; i++) {
            float angle = i / (float) n * TWO_PI, drop = unit((t - i % 5) / 8), bounce = Math.abs(sin(drop * PI * 1.5F)) * (1 - drop) * .35F;
            Vec3 rest = flat(a.origin(), .8 + .6 * hash(3, i), angle + .2 * hash(4, i), .05), start = flat(a.origin(), .8, angle, 1);
            Vec3 at = start.lerp(rest, drop).add(0, bounce, 0), lying = new Vec3(Math.cos(angle + i), .05, Math.sin(angle + i));
            lode(c, at, UP.lerp(lying, drop), .36F, .1F * (.5F + .5F * sin(clock(c) * .1F + i)) * out(a, t, 20), 0);
        }
    }

    // =====================================================================================================
    // Field Surf
    // =====================================================================================================

    /** The Lodes slide down out of the ring and under the feet. */
    private static void board(Canvas c, Active a, float t) {
        Vec3 at = a.at(c);
        float k = t / a.piece().ticks;
        oval(c, at.add(0, .9 * (1 - easeOut(k * 1.5F)) + .05, 0), .85F - .2F * k, .6F, clock(c), ring().n(30).flare(.1F), look().rows(4).alpha(1 - smooth(.6F, 1, k)).seed(3).boost(.6F * (1 - k)));
        Radiance.field(c, at, 1.2F, 1.4F, .4F, 1 - k, .9F, .15F, 0, .1F);
    }

    // =====================================================================================================
    // Signatures
    // =====================================================================================================

    /** Down the outside of a magnet's loop (s 0 to .72), then up the middle. */
    private static Vec3 pouring(Vec3 at, double angle, double s, double size) {
        if (s < .72) {
            double q = s / .72 * Math.PI, r = .1 + size * Math.pow(Math.sin(q), 1.35);
            return new Vec3(at.x + Math.cos(angle) * (r + .5), at.y + 3.7 + 3.4 * Math.cos(q), at.z + Math.sin(angle) * (r + .5));
        }
        double k = (s - .72) / .28, r = .6 * (1 - Math.sin(Math.PI * k) * .5);
        return new Vec3(at.x + Math.cos(angle) * r, at.y + .3 + 6.8 * k, at.z + Math.sin(angle) * r);
    }
    private static void junk(Canvas c, int i, Vec3 at, float spin) { AuroraShapes.junk(c, i, at, spin, 1); }
    /** Whether its cancel (or the burst that ends it) has been sent. */
    private static boolean over(Active a, Piece burst) {
        for (Active cut : SetPieceClient.running(Piece.AURORA_CUT)) if (cut.seed() == -2 && cut.start() >= a.start() && cut.origin().distanceToSqr(a.origin()) < 4) return true;
        if (burst != null) for (Active end : SetPieceClient.running(burst)) if (end.start() > a.start() && end.origin().distanceToSqr(a.origin()) < 16) return true;
        return false;
    }
    /** Cut signatures leave a trace in the list for only a moment, so the art remembers which were cut. */
    private static final java.util.Set<Long> CUT = new java.util.HashSet<>();
    private static boolean ended(Active a, Piece burst) {
        long key = a.start() * 31 + a.piece().ordinal() * 1_000_003L + Double.hashCode(a.origin().x);
        if (over(a, burst)) { if (CUT.size() > 64) CUT.clear(); CUT.add(key); }
        return CUT.contains(key);
    }

    private static void scrapstorm(Canvas c, Active a, float t) {
        if (ended(a, Piece.AURORA_SCRAPBURST)) return;
        Vec3 at = a.origin();
        float clock = clock(c), live = smooth(STORM_GATHERS, STORM_GATHERS + 10, t), plan = Math.max(live, smooth(8, STORM_GATHERS, t) * .35F);
        // Told first, then held: while it turns, the light under it lies low.
        float gathers = unit(t / STORM_GATHERS);
        mark(c, at, (float) STORM_RADIUS, Mth.lerp(live, gathers, .22F), Math.min(1, t / 3) * (1 - .35F * live), 0, .4F);
        Radiance.lamp(c, at.add(0, 3, 0), 15, CAST, 1.5F * live, true, 0, 0);
        // Five petals of aurora on the outside of the loop, hems at the bottom, waves pouring down them.
        int n = steps(c, at, 14);
        for (int k = 0; k < 5; k++) {
            Vec3[][] cols = new Vec3[n + 1][15];
            for (int j = 0; j <= n; j++) {
                double angle = k / 5.0 * TWO_PI + clock * .03 + j / (double) n * .8;
                for (int i = 0; i <= 14; i++) cols[j][i] = pouring(at, angle, .7 * (1 - i / 14.0) + .01, STORM_RADIUS * .62);
            }
            sheet(c, cols, clock, look().alpha(plan).rise(plan).open(3).lift(-.04F).seed(k).rays(1, 1.3F).hue(1.1F));
        }
        lines(c, at.add(0, .1, 0), STORM_RADIUS * .66, 7.6, clock, plan, 0, minimal() ? 6 : 13);
        oval(c, at.add(0, .2, 0), .7F, 7, clock, ring().n(26).wobble(.14F).flare(.05F), look().rows(8).alpha(.85F * live).seed(2).lift(.08F));
        oval(c, at.add(0, 7.1, 0), 1.6F, 1.1F, clock, ring().n(36).spin(.01F), look().alpha(live));
        for (int i = 0; i < (minimal() ? 9 : 24); i++) {
            double angle = hash(7, i) * TWO_PI + clock * .035, s = Mth.positiveModulo(hash(8, i) + (t - STORM_GATHERS) * .0068F * (.8F + .4F * hash(9, i)), 1);
            Vec3 start = flat(at, 2 + hash(6, i) * STORM_RADIUS * .8, hash(5, i) * TWO_PI, .1);
            float up = easeOut((t - STORM_GATHERS - i * .4F) / 10);
            if (up <= 0) continue;
            Vec3 p = start.lerp(pouring(at, angle, s, STORM_RADIUS * .55), up);
            junk(c, i, p, clock * .15F + i);
            if (c.soft()) shine(c, p, .35F, TEAL, .25F * up);
        }
    }

    /** Everything it held, out at once. */
    private static void scrapburst(Canvas c, Active a, float t) {
        float k = t / 18, clock = clock(c);
        Vec3 ground = a.origin().subtract(0, 3, 0);
        oval(c, ground.add(0, .1, 0), 1 + a.scale() * easeOut(k), 3.6F * (1 - unit(k)), clock, ring().n(84).flare(.08F), look().rows(8).alpha(1 - unit(k)).seed(3).boost(.7F * (1 - unit(k))));
        for (int i = 0; i < (minimal() ? 9 : 22); i++) {
            float go = unit(t / (13 + 5 * hash(i, 2))), angle = hash(i, 1) * TWO_PI, f = 1 - smooth(20, 26, t);
            Vec3 end = flat(ground, a.scale() * (.5 + .55 * hash(i, 3)), angle, .12), p = arc(a.origin().add(0, 1 - 2 * hash(i, 4), 0), end, go, 1.6);
            if (f <= .02F) continue;
            junk(c, i, p, go >= 1 ? angle : clock * .4F + i);
            if (go < 1) tail(c, line(p, arc(a.origin(), end, Math.max(0, go - .16), 1.6), 6), .3F, i, 0);
            strike(c, end, UP, t - (13 + 5 * hash(i, 2)), .7F, i);
        }
        if (c.soft()) shine(c, a.origin(), 4 + t * .3F, SEAM, .55F * fade(t, 10, .5F, 9));
    }

    private static void shift(Canvas c, Active a, float t) {
        Vec3 at = a.origin();
        float clock = clock(c), size = a.scale();
        boolean slam = a.seed() == 1;
        if (!slam && ended(a, null)) return;
        if (!slam) for (Active s : SetPieceClient.running(Piece.AURORA_SHIFT)) if (s.seed() == 1 && s.start() > a.start() && s.origin().distanceToSqr(at) < 1) { t = Math.max(t, SHIFT_SLAMS); break; }
        if (!slam && t >= SHIFT_SLAMS) return;
        // The ground is told before the flip: red while the field is wrong way up, its rays reaching in until it turns
        // over; then green, low, filling once more as they are about to come down.
        if (!slam) {
            float turned = smooth(SHIFT_FLIPS - 2, SHIFT_FLIPS + 3, t);
            mark(c, at, size * smooth(0, 6, t), t < SHIFT_FLIPS ? t / SHIFT_FLIPS : Math.max(.16F, Math.max(1 - (t - SHIFT_FLIPS) / 9, smooth(SHIFT_SLAMS - 18, SHIFT_SLAMS, t))), Math.min(1, t / 4) * (1 - .3F * turned), 1 - turned, .8F);
        } else mark(c, at, size, 1, 1 - smooth(5, 14, t), 0, .8F);
        if (slam) {
            // It all comes back down: the light falls first, and the ground answers.
            float fall = unit(t / 6), after = t - 6;
            if (fall < 1) overturned(c, at, size, 1 - easeIn(fall), clock, .9F);
            if (after > 0) oval(c, at.add(0, .05, 0), 2 + size * easeOut(after / 11), 1.8F * (1 - unit(after / 12)), clock, ring().n(96).flare(.05F), look().rows(6).alpha(1 - unit(after / 12)).seed(5).boost(.6F * (1 - unit(after / 12))));
            return;
        }
        float sweep = smooth(0, SHIFT_FLIPS - 2, t);
        oval(c, at.add(0, .03, 0), size * sweep, .8F, clock, ring().n(96).flare(.03F), look().rows(4).red(1).alpha(.75F * (1 - smooth(SHIFT_FLIPS - 2, SHIFT_FLIPS + 4, t))).seed(7));
        float wave = (t - SHIFT_FLIPS) / 9;
        if (wave > 0 && wave < 1) oval(c, at.add(0, .03, 0), size * easeOut(wave), 2.6F * (1 - wave * .6F), clock, ring().n(96).flare(.05F), look().rows(6).alpha(1 - smooth(.7F, 1, wave)).seed(3).rayMin(.4F).boost(.5F));
        float rise = smooth(SHIFT_FLIPS + 3, SHIFT_HANGS, t);
        // The sky was over them; now it stands on the ground, its bright hem on top.
        overturned(c, at, size, rise, clock, .9F);
        for (Entity e : c.level.entitiesForRendering()) if (e instanceof LivingEntity foe && foe.isAlive() && !foe.onGround() && foe.getY() > at.y + 1.5 && foe.position().subtract(at).multiply(1, 0, 1).length() < size && foe.getY() < at.y + SHIFT_HEIGHT + 2
                && !(foe instanceof net.minecraft.world.entity.player.Player)) {
            Vec3 feet = foe.getPosition(c.partial);
            oval(c, new Vec3(feet.x, at.y + .05, feet.z), foe.getBbWidth() * .7F, (float) (feet.y - at.y) + foe.getBbHeight() * .4F, clock, ring().n(16).flare(.02F).wobble(.15F), look().rows(8).alpha(.7F * rise).seed(e.getId() & 15).lift(.06F));
        }
    }
    /** The sky upside down: rings of curtain with their feet in the air, a bright hem on top and the rays running down into the ground. */
    private static void overturned(Canvas c, Vec3 at, float size, float rise, float clock, float alpha) {
        if (rise <= .02F) return;
        for (int k = 0; k < 2; k++) {
            float r = size * (k == 0 ? 1 : .66F), tall = (float) SHIFT_HEIGHT * (k == 0 ? .82F : .52F);
            int n = steps(c, at, 110 - 30 * k), lap = n / 8;
            Vec3[] hem = new Vec3[n + lap + 1], top = new Vec3[n + lap + 1];
            for (int i = 0; i <= n + lap; i++) {
                float ang = i / (float) n * TWO_PI, fold = 1 + .035F * sin(ang * 7 + clock * .03F + k) + .018F * sin(ang * 17 - clock * .05F);
                hem[i] = flat(at, r * fold, ang, tall * rise * (1 + .16F * sin(ang * 5 - clock * .025F + k * 2) + .06F * sin(ang * 13 + clock * .04F)));
                top[i] = flat(at, r * (fold - .03F), ang, .05);
            }
            curtain(c, hem, top, clock, look().rows(6).lap(lap).alpha(alpha * (k == 0 ? 1 : .65F)).seed(9 + k).rayMin(.03F).lift(-.02F));
        }
    }

    // =====================================================================================================
    // Supers
    // =====================================================================================================

    /** Iron Tide: borrowed iron rises behind her into a wave, goes over her head and down her aim. */
    private static void tide(Canvas c, Active a, float t) {
        Vec3 aim = a.facing(), side = new Vec3(-aim.z, 0, aim.x), o = a.origin();
        float clock = clock(c), half = a.scale(), rise = smooth(4, TIDE_RISES, t), after = t - TIDE_CRASHES;
        double crest = AuroraUltimates.IronTide.crest(t);
        float curl = smooth(TIDE_RISES, TIDE_CRASHES, t), tall = 6.2F * rise * (after > 0 ? 1 - unit(after / 7) : 1 - .25F * curl);
        // The lane is told before it goes: the light runs down it, and fills as the wave comes.
        lane(c, o, o.add(aim.scale(TIDE_LENGTH)), half, t / TIDE_CRASHES, Math.min(1, t / 4) * (1 - smooth(TIDE_CRASHES, TIDE_CRASHES + 8, t)), .3F);
        if (tall > .1F) Radiance.lamp(c, o.add(aim.scale(crest + 2)).add(0, 2.2, 0), 13, CAST, 2.2F * rise, true, 0, 0);
        int n = steps(c, o, 30);
        // The wave itself: sheets of aurora on a curl, their bright hem the lip.
        if (tall > .1F) for (int layer = 0; layer < 3; layer++) {
            Vec3[][] cols = new Vec3[n + 1][11];
            for (int j = 0; j <= n; j++) {
                float u = j / (float) n * 2 - 1;
                for (int i = 0; i <= 10; i++) cols[j][i] = swell(o, aim, side, crest - layer * .8, u * half, 1 - i / 10.0, tall * (1 - .12F * layer), curl, clock, layer);
            }
            sheet(c, cols, clock, look().alpha(1 - .2F * layer).open(3).seed(layer * 2).rayMin(.30F).lift(-.05F).boost(.35F * curl));
            // Its face: the same sheet lit from the foot as well, so it stands as a wall and not as a lip in the air.
            if (layer > 0) continue;
            for (int j = 0; j <= n; j++) for (int i = 0; i <= 10; i++) cols[j][i] = swell(o, aim, side, crest - .15, (j / (float) n * 2 - 1) * half, i / 10.0, tall * .98F, curl, clock, 0);
            sheet(c, cols, clock, look().alpha(.78F).open(3).seed(7).rayMin(.42F).lift(.06F).boost((p, h) -> .22F * rise));
        }
        // The lines it hangs on, over the lip and back down behind it.
        if (tall > .1F && after < 6) for (int i = 0; i < (minimal() ? 3 : 7); i++) {
            float u = (i + .5F) / (minimal() ? 3 : 7) * 2 - 1;
            Vec3[] path = new Vec3[19];
            for (int j = 0; j <= 18; j++) {
                float s = j / 18F;
                path[j] = s < .7F ? swell(o, aim, side, crest + .15, u * half, s / .7F, tall, curl, clock, 0)
                        : swell(o, aim, side, crest + .15, u * half, 1, tall, curl, clock, 0).lerp(o.add(aim.scale(crest - 5.5)).add(side.scale(u * half)).add(0, .1, 0), (s - .7F) / .3F).add(0, 1.5 * sin(PI * (s - .7F) / .3F) * rise, 0);
            }
            cord(c, path, .11F, .42F * rise * (.4F + .6F * Math.max(0, sin(t * .3F + i * 2.1F))), 1, .5F, i * .21F);
        }
        if (after < 4) for (int i = 0; i < (minimal() ? 24 : 96); i++) {
            // Thickest along the lip, as foam is.
            float u = hash(i, 1) * 2 - 1, h = i % 3 == 0 ? .86F + .14F * hash(i, 2) : (hash(i, 2) + (after < 0 ? clock * .012F : 0)) % 1, up = easeOut((t - 3 - hash(i, 3) * (TIDE_RISES - 12)) / 10);
            if (up <= 0) continue;
            Vec3 ground = o.add(aim.scale(-9 + 6 * hash(i, 4))).add(side.scale(u * half * 1.6)).add(0, .1, 0);
            AuroraShapes.junk(c, i, ground.lerp(swell(o, aim, side, crest - .5 + .5 * hash(i, 12), u * half, h, tall, curl, clock, 0), up).add(0, .3 * hash(i, 13), 0), clock * .2F + i, 1.15F + .7F * hash(i, 11));
        }
        if (after >= 0) {
            Vec3 end = a.target();
            oval(c, end.add(0, .05, 0), 1 + (half + 3) * easeOut(after / 14), 4 * (1 - unit(after / 18)), clock, ring().n(90).flare(.08F), look().rows(8).alpha(1 - unit(after / 20)).seed(3).boost(.7F * (1 - unit(after / 10))));
            for (int i = 0; i < 20; i++) {
                float go = unit(after / (10 + 8 * hash(i, 6)));
                Vec3 p = arc(end.add(side.scale((hash(i, 7) * 2 - 1) * half * .6)).add(0, 1.5, 0), flat(end, 3 + hash(i, 8) * half, hash(i, 9) * TWO_PI, .12), go, 2);
                if (after < 26) junk(c, i, p, go >= 1 ? i : clock * .4F + i);
            }
            for (int i = 0; i < 4; i++) strike(c, flat(end, 1.5 + i, i * 1.7, .15), UP, after - i, 2, 40 + i);
        }
    }
    /** A point on the wave: {@code h} up its face (0 the foot, 1 the lip), which curls over as it runs. */
    private static Vec3 swell(Vec3 o, Vec3 aim, Vec3 side, double crest, double across, double h, float tall, float curl, float clock, int layer) {
        double shape = Math.pow(h, .8), over = Math.max(0, h - .55) / .45, ripple = .35 * Math.sin(across * .9 + clock * .12 + layer);
        double y = tall * (shape - .35 * over * over * curl) * (1 + .08 * Math.sin(across * 1.4 - clock * .09 + layer)), ahead = -1.8 * (1 - h) + 2.6 * over * over * (.35 + .65 * curl) + ripple;
        return o.add(aim.scale(crest + ahead)).add(side.scale(across)).add(0, Math.max(.05, y), 0);
    }

    private static void magnetosphere(Canvas c, Active a, float t) {
        float f = easeOut(t / 16) * out(a, t, 14), clock = clock(c);
        // It leans away from whatever is shooting at it, and draws out a tail behind, as the real one does.
        Vec3 press = Vec3.ZERO;
        for (Active hit : SetPieceClient.running(Piece.AURORA_RIPPLE)) press = press.add(hit.origin().subtract(a.origin()).multiply(1, 0, 1).normalize());
        PRESS = press.lengthSqr() > .1 ? turn(Float.isNaN(PRESS) ? (float) Math.atan2(press.z, press.x) : PRESS, (float) Math.atan2(press.z, press.x), .06F) : PRESS;
        corona(c, a.origin(), a.scale(), clock, AuroraShapes.dome().n(200).rays(2.6F).rise(f).alpha(out(a, t, 14)).boost(struck(c, .42F, 1.2F)).pressed(Float.isNaN(PRESS) ? 0 : PRESS, Float.isNaN(PRESS) ? 0 : .7F * f));
        Radiance.field(c, a.origin(), a.scale() * 1.06F, 3, .16F, f, .9F, .30F, 0, .5F);
        Radiance.lamp(c, a.origin().add(0, a.scale() * .55, 0), a.scale() * 1.5F, CAST, 1.1F * f, false, 0, 0);
    }
    private static float PRESS = Float.NaN;

    /** Northern Lights: the whole sky answers. */
    private static void lights(Canvas c, Active a, float t) {
        sky(c, a.origin(), clock(c), t, out(a, t, 40), 0, 7, a.scale() * .42F);
        float k = t / 20;
        if (k < 1) oval(c, a.origin().add(0, .1, 0), .9F + .6F * k, 26 * easeOut(k), clock(c), ring().n(22).flare(.01F).wobble(.12F), look().rows(12).alpha(1 - k * k).seed(8).boost(.5F * (1 - k)));
        crown(c, a.origin().add(0, 30, 0), 11, 13, clock(c), .75F * out(a, t, 40) * smooth(14, 40, t), 0, 7);
        // Everyone under it is lit from above.
        Radiance.lamp(c, a.origin().add(0, 17, 0), a.scale(), CAST, 2.6F * out(a, t, 40) * smooth(4, 24, t) * (.9F + .1F * sin(clock(c) * .1F)), false, 0, 0);
    }

    /** Curtains hung across the sky over {@code at}: {@code count} of them, starting {@code near} blocks out. */
    static void sky(Canvas c, Vec3 at, float clock, float t, float alpha, float red, int count, float near) {
        if (c.solid() || alpha <= .01F) return;
        int n = minimal() ? 30 : 64;
        for (int k = 0; k < count; k++) {
            Vec3[] hem = new Vec3[n + 1], top = new Vec3[n + 1];
            for (int i = 0; i <= n; i++) {
                float angle = -2.6F + k * 1.15F + i / (float) n * 2.1F, r = near + (k % 4) * 3.5F + 1.6F * sin(i * .22F + clock * .045F + k) + .6F * sin(i * .7F - clock * .08F);
                hem[i] = flat(at, r, angle, 13 + (k % 4) * 1.6);
                top[i] = flat(at, r + 3, angle, 27 + (k % 4) * 2);
            }
            curtain(c, hem, top, clock, look().rows(9).open(5).alpha(.95F * alpha).reveal(smooth(k * 3, 20 + k * 3, t)).red(red).seed(k + 1).rayMin(.15F));
        }
    }

    /** The corona of an aurora seen from under it: curtains hung round one point overhead, all their rays running to it. */
    static void crown(Canvas c, Vec3 zenith, float r, float drop, float clock, float alpha, float red, int count) {
        if (alpha <= .01F) return;
        int n = steps(c, zenith, 16);
        for (int k = 0; k < count; k++) {
            Vec3[] hem = new Vec3[n + 1], top = new Vec3[n + 1];
            for (int i = 0; i <= n; i++) {
                float u = i / (float) n, a = (k + u * 1.15F) / count * TWO_PI + clock * .004F, fold = 1 + .13F * sin(u * 9 + clock * .05F + k * 2) + .06F * sin(u * 23 - clock * .07F);
                hem[i] = flat(zenith, r * fold * (.8F + .3F * hash(41, k)), a, -drop * (.85 + .3 * hash(42, k)));
                top[i] = flat(zenith, r * .10F, a, 0);
            }
            curtain(c, hem, top, clock, look().rows(6).open(3).alpha(alpha).red(red).seed(k * 1.7F + 3).rayMin(.06F));
        }
    }

    /**
     * The awakening. An oval of aurora comes in over the ground from far off while night falls round them; the lights are
     * drawn down out of the sky in a spiral; the iron in the ground stirs, stands up and finds the lines of their field.
     * Then it breaks: a corona opens overhead, curtains run out in every direction, and the iron flies home.
     */
    private static void wake(Canvas c, Active a, float t) {
        if (a.seed() < 0 || !(a.bound(c) instanceof LivingEntity body) || !body.isAlive()) return;
        for (Active o : SetPieceClient.running(Piece.AURORA_WAKE)) if (o.seed() < 0 && o.entity() == a.entity() && o.start() >= a.start()) return;
        float total = com.jayptucker.heroesevolved.aurora.AuroraMotion.AWAKENED + 1, after = t - total, k = unit(t / total), clock = clock(c);
        Vec3 feet = a.at(c), heart = feet.add(0, 1.15, 0), eye = c.camera().subtract(heart);
        float near = smooth(1.2F, 3, (float) eye.length()), gone = 1 - smooth(-1, 5, after);
        // Before: the lights come down to them.
        if (gone > 0) {
            float dark = smooth(0, 18, t) * gone;
            Radiance.glow(c, heart.subtract(norm(eye).scale(2.4)), 11 + 8 * k, SunbornShapes.DUSK, .72F * dark, 0, 0, 0);
            Radiance.field(c, feet, Mth.lerp(easeOut(k), 13, 2.4F), 3, k * k, dark, 1.1F, .6F, 0, .2F);
            int n = steps(c, feet, 120);
            Vec3[] hem = new Vec3[n + 1], top = new Vec3[n + 1];
            float drawn = smooth(4, total, t);
            for (int i = 0; i <= n; i++) {
                float u = i / (float) n, in = u * drawn, ang = 1.1F + u * (1.2F + 1.9F * drawn) * TWO_PI + clock * .035F + t * .02F, r = Mth.lerp((float) Math.pow(in, .8), 8.5F, .95F) + .35F * sin(u * 30 + clock * .1F) * (1 - .8F * in);
                hem[i] = flat(feet, r, ang, Mth.lerp(in * in * (3 - 2 * in), 8.4F, 1.9F));
                top[i] = hem[i].add(hem[i].subtract(feet).multiply(.10, 0, .10)).add(0, 5.5 * (1 - .62 * in), 0);
            }
            curtain(c, hem, top, clock, look().rows(5).open(9).reveal(smooth(0, 15, t)).alpha(gone).seed(2).rayMin(.12F).boost((p, h) -> .55F * k * k));
        }
        // The iron: out of the ground, onto the lines, thrown wide as it breaks, and home to the waist.
        int count = minimal() ? 9 : 20;
        for (int i = 0; i < count; i++) {
            float az = i / (float) count * TWO_PI + .3F * hash(51, i), up = smooth(3 + 9 * hash(52, i), 20 + 9 * hash(52, i), t), burst = smooth(0, 5, after), homes = smooth(9 + 8 * hash(53, i), 24 + 8 * hash(53, i), after);
            if (homes >= 1) continue;
            Vec3 lying = flat(feet, 2.6 + 4.4 * hash(54, i), az, .04);
            float s = .16F + .68F * hash(55, i), run = az + clock * .02F;
            Vec3 line = loop(feet, run, s, 1.15 + 1.9 * burst, 2.6 + 1.2 * burst), next = loop(feet, run, s + .02, 1.15 + 1.9 * burst, 2.6 + 1.2 * burst), waist = flat(feet, .62, run, 1.05);
            Vec3 at = lying.lerp(line, up).add(0, .9 * sin(PI * up), 0).lerp(waist, homes), dir = new Vec3(Math.cos(az * 3), .04 + .9 * smooth(0, .25F, up), Math.sin(az * 3)).lerp(norm(next.subtract(line)), up).lerp(UP, homes);
            // It trembles before it lets go of the ground.
            float shake = smooth(1, 8, t) * (1 - up) * .03F;
            lode(c, at.add(shake * sin(t * 3.1F + i), shake * .5F, shake * cos(t * 2.7F + i)), dir, .46F, .15F + .85F * Math.max(up, homes), 0);
        }
        bristle(c, feet, UP, 1.05F, .5F, smooth(8, total, t) * (1 - smooth(0, 6, after)), 22, .8F, 0, 7);
        Radiance.lamp(c, heart.add(0, 1.4, 0), 9 + 15 * smooth(0, 3, after), CAST, (after < 0 ? .2F + 1.1F * k * k : 4.4F * (1 - unit(after / 36))) * near, true, 0, 0);
        if (after < 0) return;
        // It breaks.
        float open = easeOut(after / 9), f = 1 - smooth(28, 54, after);
        shine(c, heart, 4.6F, SEAM, near * Math.max(0, 1 - after / 7));
        crown(c, feet.add(0, 11 + 6 * open, 0), 3 + 11 * open, 5 + 4 * open, clock, f * open, 0, 8);
        for (int i = 0; i < 3; i++) {
            float u = unit((after - i * 5) / 22);
            if (u <= 0 || u >= 1) continue;
            float r = 1 + (13 - 2 * i) * easeOut(u);
            oval(c, feet.add(0, .05, 0), r, (3.4F - .7F * i) * (1 - .55F * u), clock, ring().n(110).flare(.10F).wobble(.03F), look().rows(6).alpha(1 - u * u).seed(i * 3 + 2).rayMin(.10F).boost(.25F * (1 - u)));
            if (i == 0) Radiance.field(c, feet, r, 3, .5F, 1 - u, 1.4F, .42F, 0, .6F);
        }
        for (int i = 0; i < 3; i++)
            oval(c, feet.add(0, .1 + 9 * smooth(8, 34, after), 0), 1.25F + 1.1F * open, 22 * open, clock, ring().n(26).arc(.27F, i * TWO_PI / 3 + clock * .03F).flare(.02F).wobble(.12F),
                    look().rows(12).foot(.2F * smooth(6, 20, after)).alpha(near * (1 - smooth(14, 40, after))).seed(8 + i).rayMin(.08F).lift(.04F));
    }
}

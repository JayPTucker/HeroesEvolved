package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.aurora.AuroraGeometry;
import com.jayptucker.heroesevolved.client.BodyTrace;
import com.jayptucker.heroesevolved.client.ClientReserves;
import com.jayptucker.heroesevolved.client.ClientReserves.Held;
import com.jayptucker.heroesevolved.client.conjure.ClientConjure;
import com.jayptucker.heroesevolved.conjure.Element;
import com.jayptucker.heroesevolved.newpower.Soaring;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.aurora.AuroraService.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static net.minecraft.util.Mth.*;

/**
 * What an Aurora wielder wears and holds, drawn every frame from what the server says of them ({@link ClientReserves}):
 * the Lodes round the waist (their number is the resource), which pour round the body's field lines while she casts, the
 * ribbons, crown and cape her Levels bring, and everything that lasts as long as a key is down (the dome, the grinding
 * orbit, the star in the palm, the board under her feet).
 */
final class AuroraBody {
    /** How far out the Lodes stand at Levels 1, 10, 20 and 30. */
    private static final float[] OUT = {.62F, .7F, .8F, .95F};

    private AuroraBody() {}

    record Seen(Held held, LivingEntity body) {}
    static Seen seen(Canvas c, int entity) {
        Held held = ClientReserves.get(entity, "aurora");
        return held != null && c.level.getEntity(entity) instanceof LivingEntity body ? new Seen(held, body) : null;
    }

    static boolean live() { return ClientReserves.any("aurora"); }

    static void drawLive(Canvas c) {
        for (Held held : ClientReserves.drawn("aurora")) {
            if (!(c.level.getEntity(held.entity) instanceof LivingEntity body) || !body.isAlive() || body.isSpectator() || body.isInvisible()
                    || body.position().distanceToSqr(c.camera()) > 160 * 160) continue;
            draw(c, held, body);
        }
    }

    private static void draw(Canvas c, Held h, LivingEntity body) {
        float t = clock(c), p = c.partial, lit = h.lit(p), red = h.burn(p), storm = h.surging() ? 1 : 0;
        Vec3 feet = body.getPosition(p);
        boolean self = ConjureArt.self(body);
        BodyTrace.Limbs limbs = self ? null : BodyTrace.of(body);
        float tall = Math.max(1.2F, body.getBbHeight());
        lodes(c, h, body, feet, tall, t, lit, red);
        // Lying flat, swimming or gliding, the field has no upright loops to pour round.
        if (!body.isVisuallySwimming() && !body.isFallFlying())
        {
            petals(c, feet, OUT[(int) h.growth] + .3, tall * 1.14, t, .26F * lit * (self ? .5F : 1), red, h.growth >= 2 ? 4 : 3);
            lines(c, feet, OUT[(int) h.growth] + .3, tall * 1.14, t, .85F * lit * (self ? .35F : 1), red, minimal() ? 4 : 8);
        }
        if (limbs != null) worn(c, h, body, limbs, t, red);
        held(c, h, body, feet, t, red);
        if (storm > 0) {
            float on = smooth(4, 26, sinceStorm(h, c));
            AuroraArt.sky(c, feet, t, 60, on * (body.distanceToSqr(c.camera()) < 90 * 90 ? 1 : 0), red, 4, 16);
        }
        // Spent, the field gutters: a low scrap of it comes and goes round the feet.
        if (h.spent()) oval(c, feet.add(0, .04, 0), .95F, .5F, t, ring().n(26).arc(.55F, t * .03F).flare(.1F), look().alpha(.4F * smooth(.35F, .9F, .5F + .5F * sin(t * .21F) * sin(t * .067F + 1))).seed(5).red(red));
        if (c.soft() && !self) shine(c, feet.add(0, tall * .58, 0), 1.5F, mix(TEAL, RED, red), (.05F + .1F * lit) * (h.spent() ? 0 : 1));
    }
    private static float sinceStorm(Held h, Canvas c) {
        // The storm's own pillar is its opening; the sky follows it in.
        var opening = SetPieceClient.boundTo(com.jayptucker.heroesevolved.styles.Piece.AURORA_STORM, h.entity);
        return opening == null ? 60 : opening.age(c.partial);
    }

    // ---- The Lodes

    private static void lodes(Canvas c, Held h, LivingEntity body, Vec3 feet, float tall, float t, float lit, float red) {
        int slots = Math.round(h.capacity);
        float out = OUT[(int) h.growth], grind = h.eased(GRINDING, c.partial), gather = h.eased(GATHERING, c.partial), flow = lit * (1 - grind) * (1 - gather);
        // Your own: a wider, lower ring that never crosses your eyes, and none poured past your face.
        boolean self = ConjureArt.self(body);
        if (self) { flow = 0; out += .35F; }
        boolean saw = h.flag(SAWRING), storm = h.surging();
        float spin = grind > 0 ? h.since(GRINDING, c.partial) * .42F : 0, radius = Mth.lerp(grind, out - .22F * gather, (float) (saw ? AuroraGeometry.SAWRING : AuroraGeometry.GRIND) * .8F);
        int copies = storm ? 2 : 1;
        for (int i = 0; i < slots * copies; i++) {
            float here = storm ? 1 : unit(h.shown - i);
            if (here <= .02F) continue;
            int ring = i % 2;
            float way = grind > .01F && ring == 1 ? -1 : 1, az = i / (float) (slots * copies) * TWO_PI + way * (t * .02F * (1 + flow * 1.5F) + spin);
            Vec3 rest = flat(feet, radius, az, tall * ((self ? .46F : .565F) + .028F * sin(t * .08F + i * 1.7F)) + (ring == 0 ? -.25F : .3F) * grind), dir = new Vec3(.08 * cos(az), 1, .08 * sin(az));
            float seam = here * (h.spent() ? .1F : 1);
            if (flow > .01F) {
                float s = Mth.positiveModulo(i * .618F + t * .011F * (storm ? 1.6F : 1), 1);
                if (s >= .82F) { if (flow > .5F) continue; seam *= 1 - flow; }
                else {
                    Vec3 q = loop(feet, az, s / .82F, out + .25, tall * 1.14), next = loop(feet, az, Math.min(1, s / .82F + .02), out + .25, tall * 1.14);
                    rest = rest.lerp(q, flow); dir = dir.lerp(norm(next.subtract(q)), flow);
                }
            }
            if (grind > .01F) {
                Vec3 along = new Vec3(-sin(az), 0, cos(az)).scale(way);
                dir = dir.lerp(along, grind);
                Vec3[] tail = new Vec3[13];
                for (int j = 0; j <= 12; j++) tail[j] = flat(feet, radius, az - way * j * .055F, rest.y - feet.y - .1);
                Vec3 hot = rest;
                streamer(c, tail, UP, saw ? .4F : .28F, t, band().rows(3).open(0).tail().alpha(grind).seed(i).rayMin(.5F).red(red).boost((q, k) -> .7F * (float) Math.exp(-q.distanceToSqr(hot) * 9)));
            }
            float clear = self ? smooth(.8F, 1.35F, (float) rest.distanceTo(c.camera())) : 1;
            if (clear > .05F) lode(c, rest, dir, (.34F + .24F * grind) * clear, seam, red);
        }
    }

    // ---- What her Levels bring

    private static void worn(Canvas c, Held h, LivingEntity body, BodyTrace.Limbs l, float t, float red) {
        if (c.solid()) return;
        float out = h.spent() ? .15F : 1;
        if (h.growth >= 1) for (int side = 0; side < 2; side++) {
            Vec3 a = l.shoulder[side], b = l.hand[side], along = b.subtract(a);
            Vec3[] frame = across(along), path = new Vec3[25];
            for (int i = 0; i <= 24; i++) { float k = i / 24F; path[i] = on(a.lerp(b, .3 + .75 * k), frame, k * 1.6F * TWO_PI + t * .12F * (side == 0 ? 1 : -1), .17); }
            streamer(c, path, norm(along).scale(-1), .22F, t, band().alpha(.8F * out).seed(side + 2).rayMin(.4F).lift(.05F).red(red));
            if (c.soft()) shine(c, b, .25F, mix(GREEN, RED, red), .3F * out);
        }
        if (h.growth >= 2) {
            Vec3 up = norm(l.crown.subtract(l.shoulder[0].lerp(l.shoulder[1], .5)));
            oval(c, l.crown.add(up.scale(.14)), .36F, .32F, t, ring().n(30).up(up), look().alpha(.9F * out).red(red));
        }
        if (h.growth >= 3) cape(c, body, l, t, red, .95F * out);
    }

    /** A curtain hung from the shoulders, its bright hem trailing behind the legs, drawn out by how fast she goes. */
    private static void cape(Canvas c, LivingEntity body, BodyTrace.Limbs l, float t, float red, float alpha) {
        Vec3 right = l.collar[0], left = l.collar[1], across = left.subtract(right), spine = l.spine.subtract(l.chest).normalize();
        Vec3 heels = l.foot[0].lerp(l.foot[1], .5), down = norm(heels.subtract(right.lerp(left, .5)));
        Vec3 moved = new Vec3(body.getX() - body.xo, body.getY() - body.yo, body.getZ() - body.zo);
        double speed = Math.min(1.2, moved.length());
        Vec3 drag = moved.lengthSqr() < 1e-4 ? Vec3.ZERO : moved.normalize().scale(-speed * 1.5);
        int n = steps(c, heels, 22);
        Vec3[] hem = new Vec3[n + 1], top = new Vec3[n + 1];
        for (int i = 0; i <= n; i++) {
            float u = i / (float) n - .5F, wave = sin(u * 7 + t * .12F) * .1F + sin(t * .05F + u * 3) * .07F + (float) speed * .12F * sin(u * 9 + t * .9F);
            top[i] = right.lerp(left, u + .5).add(across.scale(u * .15));
            hem[i] = right.lerp(left, .5).add(down.scale(1.26 - Math.abs(u) * .22)).add(across.scale(u * 2.1)).add(spine.scale(.5 + wave)).add(drag.scale(1 - .3 * Math.abs(u)));
        }
        curtain(c, hem, top, t, look().rows(6).alpha(alpha).seed(3).red(red));
    }

    // ---- What a key held down holds up

    private static void held(Canvas c, Held h, LivingEntity body, Vec3 feet, float t, float red) {
        float p = c.partial;
        boolean self = ConjureArt.self(body);
        float dome = h.eased(DOME, p), front = h.eased(FRONT, p), gather = h.eased(GATHERING, p), star = h.eased(LODESTAR, p), charge = h.eased(CHARGING, p),
                board = h.eased(BOARD, p), hover = h.eased(HOVER, p), mail = armoured(body), trail = h.eased(TRAIL, p);
        if (dome > 0) {
            float size = (float) (h.flag(WIDE) ? AuroraGeometry.HAVEN : AuroraGeometry.DOME);
            corona(c, feet, size, t, AuroraShapes.dome().rise(easeOut(dome)).alpha(dome * (self ? .62F : 1)).red(red).boost(AuroraArt.struck(c, .2F, .55F)));
            Radiance.field(c, feet, size * 1.06F, 2.4F, .14F, dome, .9F, .30F, red, .5F);
            Radiance.lamp(c, feet.add(0, size * .55, 0), size * 1.7F, mix(CAST, RED, red), .9F * dome, false, 0, 0);
        }
        if (front > 0) front(c, body, feet, front, t);
        if (gather > 0) {
            float held = h.since(GATHERING, p) + AuroraGeometry.REPULSE_FIRES + 4, full = unit(held / AuroraGeometry.REPULSE_FULL), reach = (float) AuroraGeometry.repulse((int) held);
            oval(c, feet.add(0, .85, 0), .95F, .34F, t, ring().n(36).arc(full, -HALF_PI).flare(.05F).wobble(.03F), look().rows(3).alpha(.95F * gather).seed(6).boost(full >= 1 ? .4F : 0));
            mark(c, feet, reach, full, gather, red, .4F);
        }
        if (star > 0) star(c, body, star, h.since(LODESTAR, p), t);
        if (charge > 0) {
            Vec3 palm = hand(c, body, true), aim = body.getViewVector(p);
            float full = unit(h.since(CHARGING, p) / AuroraGeometry.DRIVER_CHARGE);
            for (int i = 0; i < 6; i++) {
                float in = unit(full * 6 - i + .4F);
                if (in > 0) hoop(c, palm.add(aim.scale(1.1 + i * 1.3)), aim, (.42F + .1F * sin(t * .3F + i)) * in * (self ? .8F : 1), .4F + .6F * unit(full * 6 - i - .4F), .3F, full >= 1 ? .3F + .2F * sin(t * .8F) : 0, t, look().alpha(charge * in).seed(i));
            }
            dart(c, palm.add(aim.scale(.35)), aim, (.1F + .25F * full) * charge, .03F + .05F * full, .15F + .75F * full, .6F * charge);
        }
        if (board > 0) board(c, h, body, feet, board, t);
        if (hover > 0) {
            oval(c, feet.add(0, -.06, 0), .75F, 1, t, ring().n(30).up(UP.scale(-1)).flare(.4F), look().rows(5).alpha(.85F * hover).seed(4));
            if (c.soft()) shine(c, feet.add(0, -.1, 0), 1, GREEN, .35F * hover);
        }
        if (trail > 0 && h.trail.size() > 3) streamer(c, path(h, p, 14, .28), UP, .3F, t, look().rows(3).tail().alpha(trail).seed(4).rayMin(.6F).flow(.2F, 2));
        if (mail > 0) mail(c, body, feet, t);
    }

    /** The first moments of Deflection Field: a quarter of a dome held out ahead. */
    private static void front(Canvas c, LivingEntity body, Vec3 feet, float up, float t) {
        float yaw = (float) Math.toRadians(body.getViewYRot(c.partial) + 90), r = (float) AuroraGeometry.DOME * .8F;
        Vec3 heart = feet.add(0, 1, 0);
        int n = steps(c, feet, 30);
        Vec3[][] cols = new Vec3[n + 1][9];
        for (int j = 0; j <= n; j++) {
            double a = yaw + (j / (double) n - .5) * 2.3;
            for (int i = 0; i <= 8; i++) { double e = -.35 + i / 8.0 * 1.45, q = r * (.55 + .45 * up); cols[j][i] = heart.add(Math.cos(a) * Math.cos(e) * q, Math.sin(e) * q, Math.sin(a) * Math.cos(e) * q); }
        }
        sheet(c, cols, t, look().alpha(up).open(4).rays(1.8F, 2).rayMin(.12F).lift(.05F).seed(2).boost(AuroraArt.struck(c, .2F, .5F)));
    }

    /** Lodestar: a small star in the palm, and a funnel of aurora pouring into it. */
    private static void star(Canvas c, LivingEntity body, float up, float since, float t) {
        Vec3 aim = body.getViewVector(c.partial), palm = hand(c, body, true).add(aim.scale(.2));
        boolean self = ConjureArt.self(body);
        float s = (.6F + .15F * sin(t * .3F)) * (self ? .6F : 1);
        hoop(c, palm, aim.scale(-1), .32F * s * up, 1, .35F * s, 0, t, look().seed(3));
        hoop(c, palm, aim.scale(-1), .62F * s * up, .6F, .5F * s, 0, t, look().alpha(.7F).seed(6));
        if (c.soft()) { shine(c, palm, .7F * s, SEAM, .8F * up); shine(c, palm, 1.8F * s, TEAL, .2F * up); }
        Vec3[] b = across(aim);
        double length = AuroraGeometry.LODESTAR_RANGE;
        for (int k = 0; k < (minimal() ? 4 : 9); k++) {
            Vec3[] path = new Vec3[23];
            for (int i = 0; i <= 22; i++) {
                double q = i / 22.0, along = length * q * (.6 + .4 * hash(71, k)), wide = AuroraGeometry.LODESTAR_CONE * along * (.25 + .7 * hash(72, k)) * (1.25 - .35 * q);
                path[i] = on(palm.add(aim.scale(along)), b, k * 2.4 + t * .015 + q * 1.1, wide);
            }
            cord(c, path, .13F * (self ? .6F : 1), (.45F + .55F * Math.max(0, sin(t * .35F + k * 1.9F))) * up * (self ? .5F : 1), smooth(0, 10, since), .65F, k * .19F);
        }
        int n = steps(c, palm, 28);
        for (int k = 0; k < 5; k++) {
            Vec3[] hem = new Vec3[n + 1], top = new Vec3[n + 1];
            for (int i = 0; i <= n; i++) {
                // From the palm out, twisting as it opens, and gone before its far end.
                double q = i / (double) n, along = length * q * (.85 + q * .15), wide = AuroraGeometry.LODESTAR_CONE * along * .85, a = k / 5.0 * TWO_PI + t * .015 + q * 1.5;
                Vec3 mid = palm.add(aim.scale(along));
                hem[i] = on(mid, b, a, wide); top[i] = on(mid, b, a + .7, wide);
            }
            curtain(c, hem, top, t, look().rows(5).tail().reveal(smooth(0, 10, since)).flow(-.12F, 4).alpha((self ? .4F : .7F) * up).seed(k).rayMin(.25F).boost((v, w) -> .6F * smooth(4, .5F, (float) v.distanceTo(palm))));
        }
    }

    /** Where they have been, newest first, smoothed between ticks. */
    static Vec3[] path(Held h, float partial, int most, double up) {
        Vec3[] all = h.trail.toArray(new Vec3[0]);
        int n = Math.min(most, all.length - 1);
        Vec3[] out = new Vec3[Math.max(1, n)];
        for (int k = 0; k < n; k++) out[k] = all[k + 1].lerp(all[k], partial).add(0, up, 0);
        if (n < 1) out[0] = all[0].add(0, up, 0);
        return out;
    }

    /** Field Surf: four Lodes for a deck, a skirt of aurora under it, and a wake standing where it went. */
    private static void board(Canvas c, Held h, LivingEntity body, Vec3 feet, float up, float t) {
        float yaw = (float) Math.toRadians(Mth.rotLerp(c.partial, body.yBodyRotO, body.yBodyRot) + 90), fly = h.eased(FLYING, c.partial), wind = h.eased(SOLAR_WIND, c.partial);
        Vec3 ahead = new Vec3(Math.cos(yaw), 0, Math.sin(yaw)), side = new Vec3(-ahead.z, 0, ahead.x), deck = feet.add(0, -.1, 0);
        for (int i = 0; i < Soaring.BOARD_LODES; i++) {
            double along = i < 2 ? .3 : -.3, over = i % 2 == 0 ? .15 : -.15;
            Vec3 from = flat(feet, OUT[(int) h.growth], i * HALF_PI + t * .02F, 1), slot = deck.add(ahead.scale(along)).add(side.scale(over));
            lode(c, from.lerp(slot, easeOut(up)), UP.lerp(ahead, easeOut(up)), .34F + .26F * up, 1, 0);
        }
        oval(c, deck.add(0, -.02, 0), .68F, .4F + .5F * fly, t, ring().n(28).up(UP.scale(-1)).flare(.12F).wobble(.05F), look().rows(3).alpha(up).seed(4));
        if (c.soft()) { shine(c, deck.add(0, -.1, 0), 1.1F, GREEN, .4F * up); shine(c, deck, .5F, SEAM, .3F * up); }
        Vec3[] path = path(h, c.partial, wind > 0 ? 28 : 20, -.14);
        if (path.length < 4 || path[0].distanceToSqr(path[path.length - 1]) < .4) return;
        // On the ground the wake stands up behind her; in the sky it hangs down.
        double drop = 0;
        while (drop < 5 && c.level.getBlockState(net.minecraft.core.BlockPos.containing(feet.x, feet.y - drop - .6, feet.z)).isAir()) drop++;
        float high = unit(((float) drop - 1.5F) / 3) * fly;
        for (int s = -1; s <= 1; s += 2) {
            Vec3 lean = (high > .5F ? UP.scale(-1) : UP).add(side.scale(s * .35));
            streamer(c, path, lean, k -> (1.2F + 1.3F * high + wind) * (.8F + .2F * sin(k * 11 - t * .3F)) * (.3F + .7F * smooth(0, .15F, k)), t, look().rows(5).open(2).tail().alpha(up).seed(7 + s).rayMin(.15F).boost(.35F * wind));
        }
    }

    // ---- Lodestone Mail

    private static float armoured(LivingEntity body) {
        var state = ClientConjure.state(body.getId());
        return state != null && state.armor() == Element.LODE ? 1 : 0;
    }

    /** Lodes lying on the body as plates: each piece that stands is a row of them, closing in from the ring as it forms. */
    private static void mail(Canvas c, LivingEntity body, Vec3 feet, float t) {
        var state = ClientConjure.state(body.getId());
        BodyTrace.Limbs l = BodyTrace.of(body);
        if (l == null) return;
        Vec3 across = l.collar[1].subtract(l.collar[0]).normalize(), out = l.chest.subtract(l.spine).normalize(), up = across.cross(out).normalize();
        if (up.y < 0) up = up.scale(-1);
        for (int piece = 0; piece < 4; piece++) {
            if (!state.has(piece)) continue;
            float k = easeOut((c.level.getGameTime() - state.formed()[piece] + c.partial) / 7F);
            for (int side = 0; side < 2; side++) {
                float s = side == 0 ? -1 : 1;
                switch (piece) {
                    // Boots, leggings, chestplate, helmet: conjure's own order.
                    case 0 -> plate(c, l.knee[side].lerp(l.foot[side], .62).add(out.scale(.15)), l.foot[side].subtract(l.knee[side]), feet, k, .3F, t, side);
                    case 1 -> { plate(c, l.hip[side].lerp(l.knee[side], .5).add(out.scale(.15)), l.knee[side].subtract(l.hip[side]), feet, k, .34F, t, side + 2); plate(c, l.hip[side].lerp(l.knee[side], .5).add(across.scale(s * .16)), l.knee[side].subtract(l.hip[side]), feet, k, .34F, t, side + 4); }
                    case 2 -> {
                        for (int i = 0; i < 3; i++) plate(c, l.chest.add(across.scale(s * (.07 + .07 * i))).add(out.scale(.06)).add(up.scale(-.12 * i)), up.add(across.scale(s * .5)), feet, k, .36F, t, side * 3 + i + 6);
                        for (int i = 0; i < 2; i++) plate(c, l.shoulder[side].lerp(l.elbow[side], .15 + .4 * i).add(across.scale(s * .17)), l.elbow[side].subtract(l.shoulder[side]), feet, k, .26F, t, side * 2 + i + 12);
                    }
                    default -> { plate(c, l.crown.add(across.scale(s * .2)).add(up.scale(-.12)), up, feet, k, .3F, t, side + 16); plate(c, l.brow.add(across.scale(s * .1)).add(up.scale(.12)), across.add(up.scale(s * .3)), feet, k, .22F, t, side + 18); }
                }
            }
        }
    }
    private static void plate(Canvas c, Vec3 at, Vec3 dir, Vec3 feet, float k, float size, float t, int i) {
        Vec3 from = flat(feet, .8, i * 1.3F + t * .02F, 1.02), way = norm(dir);
        Vec3 now = from.lerp(at, k);
        Vec3 lies = norm(UP.lerp(way, k)).scale(size * .5);
        Radiance.iron(c, now.subtract(lies), now.add(lies), new float[] {.018F, .042F, .05F, .042F, .018F}, 6, 1, .05F + .05F * sin(t * .15F + i), 0, i * .13F);
        shine(c, now, size * .5F, GREEN, .28F);
    }
}

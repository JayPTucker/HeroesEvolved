package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.BodyTrace;
import com.jayptucker.heroesevolved.client.ClientReserves;
import com.jayptucker.heroesevolved.client.ClientReserves.Held;
import com.jayptucker.heroesevolved.sunborn.SunbornGeometry;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;

import java.util.List;

import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.SunbornShapes.*;
import static com.jayptucker.heroesevolved.sunborn.SunbornService.*;
import static net.minecraft.util.Mth.*;

/**
 * What a Sunborn wears and holds, drawn every frame from what the server says of them ({@link ClientReserves}). The
 * Daylight in their veins lies on the skin itself ({@code client/SunVeins}); here is the light that stands off the body:
 * the halo behind the head (Level 20, and Zenith's gauge), the aureole of rays (Level 30), Sunflight's glow and beam, and
 * everything that lasts as long as a key is down (the held beam, the gathering lens, the prism, the shield).
 */
final class SunbornBody {
    /** Sunflight by growth (Levels 1, 10, 20, 30): how far the glow stands off the body, and the beam's reach in ticks, blocks and half width. */
    private static final float[] STAND = {.1F, .1F, .24F, .34F}, REACH = {15, 15, 21, 27}, MOST = {11, 11, 16, 22}, WIDTH = {.4F, .4F, .52F, .62F};

    private SunbornBody() {}

    static boolean live() { return ClientReserves.any("sunborn"); }

    static void drawLive(Canvas c) {
        if (c.solid()) return;
        for (Held held : ClientReserves.of("sunborn")) {
            if (!(c.level.getEntity(held.entity) instanceof LivingEntity body) || !body.isAlive() || body.isSpectator() || body.isInvisible()
                    || body.position().distanceToSqr(c.camera()) > 200 * 200) continue;
            draw(c, held, body);
        }
    }

    private static void draw(Canvas c, Held h, LivingEntity body) {
        float p = c.partial, t = clock(c), lit = h.lit(p), burn = h.burn(p);
        boolean self = ConjureArt.self(body);
        BodyTrace.Limbs l = self ? null : BodyTrace.of(body);
        Vec3 feet = body.getPosition(p);
        float zenith = h.surging() ? 1 : 0;
        if (l != null) worn(c, h, body, l, t, lit, zenith, burn);
        fly(c, h, body, l, feet, self);
        if (zenith > 0 && l != null) aura(c, l.foot[0].lerp(l.foot[1], .5), l.crown, .34F, .9F, burn > .02F ? mix(GOLD, ROSE, burn * (.6F + .4F * sin(t * 1.3F))) : GOLD);
        held(c, h, body, l, feet, self);
        // Drinking: whoever stands under the sun with room for more.
        if (c.glow() && !h.surging() && h.share() < .98F && !self && c.level.isDay() && c.level.dimensionType().hasSkyLight()
                && c.level.getBrightness(LightLayer.SKY, body.blockPosition().above()) >= 15 && !c.level.isRaining()) {
            float sip = .55F * (1 - smooth(.85F, .98F, h.share()));
            drink(c, l != null ? l.hand[0] : feet.add(0, 1, 0), sip, 10, 1); drink(c, l != null ? l.hand[1] : feet.add(0, 1, 0), sip, 10, 2);
        }
    }

    // ---- What their Levels bring

    private static void worn(Canvas c, Held h, LivingEntity body, BodyTrace.Limbs l, float t, float lit, float zenith, float burn) {
        Vec3 across = l.collar[1].subtract(l.collar[0]).normalize(), back = l.spine.subtract(l.chest).normalize(), neck = l.shoulder[0].lerp(l.shoulder[1], .5), up = norm(l.crown.subtract(neck));
        boolean out = h.spent();
        if (c.glow() && !out) {
            for (int side = 0; side < 2; side++) bloom(c, l.hand[side], .3F, (.25F + .45F * lit) * Math.min(1, h.share() * 5));
            if (h.growth >= 1) for (int s = -1; s <= 1; s += 2) { Vec3 eye = l.brow.add(across.scale(s * .115)).add(back.scale(-.012)); c.glow(eye, .1F, AMBER, .35F); c.glow(eye, .05F, CORE, .9F); }
        }
        if (h.growth >= 2) {
            Vec3 at = l.crown.subtract(up.scale(.24)).add(back.scale(.34));
            float full = h.surging() ? 1 : h.glowShown;
            if (c.soft()) c.ring(at, back, .43F, .1F, 0, TWO_PI, out ? ASH : DEEP, out ? .6F : .5F * under(c));
            else if (!out) {
                c.ring(at, back, .42F, .07F, 0, TWO_PI, GOLD, .55F);
                c.ring(at, back, .42F, .025F, 0, TWO_PI, CORE, .5F);
                if (full > .01F) c.ring(at, back, .42F, .06F, HALF_PI, HALF_PI + full * TWO_PI, WHITE, 1);
                if (full >= 1) bloom(c, at, .9F, .55F);
            }
        }
        if (h.growth >= 3 || zenith > 0) {
            Vec3 at = l.spine.add(back.scale(.16));
            float reach = zenith > 0 ? 1.75F : 1.25F;
            if (!out) burst(c, at, back, .4F, reach, zenith > 0 ? 20 : 16, t * (zenith > 0 ? .02F : .012F), zenith > 0 ? .85F : .65F, .4F, .55F, burn > .02F ? mix(GOLD, ROSE, burn) : GOLD);
        }
        if (h.eased(LANTERN, c.partial) > 0 && c.glow()) c.disc(body.getPosition(c.partial).add(0, .05, 0), UP, 4.5F, AMBER, .16F * h.eased(LANTERN, c.partial), 0);
    }

    // ---- Sunflight

    /** A golden glow round the whole body and a beam of sunlight behind it, along the way really flown; at a hover it hangs. */
    private static void fly(Canvas c, Held h, LivingEntity body, BodyTrace.Limbs l, Vec3 feet, boolean self) {
        float p = c.partial, on = h.eased(FLYING, p);
        if (on <= 0) return;
        float t = clock(c), streak = h.eased(STREAK, p);
        int g = (int) h.growth;
        Vec3 heels = l != null ? l.foot[0].lerp(l.foot[1], .5) : feet, crown = l != null ? l.crown : feet.add(0, body.getBbHeight(), 0);
        Vec3 root = l != null ? l.hip[0].lerp(l.hip[1], .5).lerp(l.spine, g >= 3 ? .8 : .35) : feet.add(0, .5, 0);
        if (!self) aura(c, heels, crown, STAND[g], on, GOLD);
        Vec3[] all = h.trail.toArray(new Vec3[0]);
        double speed = all.length < 3 ? 0 : all[0].distanceTo(all[2]) / 2;
        float power = smooth(.12F, 1.5F, (float) speed), going = smooth(.08F, .5F, (float) speed);
        int n = 24;
        Vec3[] way = back(all, p, REACH[g] * (1 + streak), MOST[g] * (1 + streak), n), path = new Vec3[n + 1];
        Vec3 off = way == null ? Vec3.ZERO : root.subtract(way[0]);
        float hang = 2.1F + .2F * sin(t * .2F);
        for (int i = 0; i <= n; i++) {
            float k = i / (float) n;
            Vec3 still = root.add(.06 * sin(t * .13F + k * 3) * k, -hang * k, .06 * cos(t * .11F + k * 3) * k);
            path[i] = way == null ? still : still.lerp(way[i].add(off), going);
        }
        // In your own view it starts behind you: enough to see when you look back, never across the eye.
        sunBeam(c, path, WIDTH[g] * (1 + .5F * streak), .3F + .7F * power, on * (.55F + .45F * power) * (self ? .6F : 1));
        if (c.glow() && !self) bloom(c, root, .8F, .5F * on);
        if (c.glow() && c.level.isDay() && !self) drink(c, feet.add(0, 1.2, 0), .5F * on, 10, 3);
    }

    /** {@code n + 1} points back along where they were: {@code ticks} ago at the most, and never longer than {@code most} blocks. */
    private static Vec3[] back(Vec3[] all, float partial, float ticks, float most, int n) {
        if (all.length < 4) return null;
        double length = 0;
        float span = Math.min(ticks, all.length - 2), cut = span;
        for (int i = 0; i < span; i++) { length += all[i].distanceTo(all[i + 1]); if (length > most) { cut = i + 1 - (float) ((length - most) / all[i].distanceTo(all[i + 1])); break; } }
        Vec3[] out = new Vec3[n + 1];
        for (int i = 0; i <= n; i++) {
            float at = i / (float) n * cut + 1 - partial;
            int k = Math.min(all.length - 2, (int) at);
            out[i] = all[k].lerp(all[k + 1], Math.min(1, at - k));
        }
        return out;
    }

    // ---- What a key held down holds up

    static Vec3 hands(Canvas c, LivingEntity body) { return hand(c, body, true).lerp(hand(c, body, false), .5); }

    /** Where the held beam stops: the first wall, prism, field or body along the look. */
    private static Vec3 end(Canvas c, Held h, LivingEntity body, double range) {
        Vec3 eye = body.getEyePosition(c.partial), way = body.getViewVector(c.partial), far = eye.add(way.scale(range));
        far = c.level.clip(new ClipContext(eye, far, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, body)).getLocation();
        if (h.flag(PRISM)) return eye.add(way.scale(Math.min(1.7, eye.distanceTo(far))));
        double most = eye.distanceTo(far);
        for (Piece kind : List.of(Piece.SUN_PRISM)) for (SetPieceClient.Active a : SetPieceClient.running(kind)) {
            Vec3 to = a.origin().subtract(eye);
            double along = to.dot(way);
            if (along > 0 && along < most && to.subtract(way.scale(along)).length() < SunbornGeometry.PRISM_RADIUS && (a.seed() & 0xFFFF) > a.age(c.partial)) most = along;
        }
        // Into a Worldwalker's seam, when it has another to come out of.
        for (var s : com.jayptucker.heroesevolved.client.ClientSeams.all()) {
            if (s.shut() || s.door() || s.guard() || s.age(c.partial) < 2 || com.jayptucker.heroesevolved.client.ClientSeams.all().stream().noneMatch(o -> o != s && o.land == s.land && !o.shut() && !o.door() && !o.guard() && !o.ring())) continue;
            Vec3 in = com.jayptucker.heroesevolved.worldwalking.WorldwalkingGeometry.crossing(eye, eye.add(way.scale(most)), s.at(c.partial), s.along, s.length, s.width, s.flat());
            if (in != null) most = eye.distanceTo(in);
        }
        for (Entity e : c.level.getEntities(body, body.getBoundingBox().expandTowards(way.scale(most)).inflate(1), e -> e instanceof LivingEntity foe && foe.isAlive() && !e.isSpectator())) {
            var hit = e.getBoundingBox().inflate(.25).clip(eye, eye.add(way.scale(most)));
            if (hit.isPresent()) most = eye.distanceTo(hit.get());
        }
        return eye.add(way.scale(most));
    }

    private static void held(Canvas c, Held h, LivingEntity body, BodyTrace.Limbs l, Vec3 feet, boolean self) {
        float p = c.partial, t = clock(c);
        Vec3 look = body.getViewVector(p), eye = body.getEyePosition(p);
        float beam = h.eased(BEAM, p), charge = h.eased(CHARGING, p), aim = h.eased(AIMING, p), prism = h.eased(PRISM, p), dogs = h.eased(DOGS, p),
                shield = h.eased(SHIELD, p), flash = h.eased(FLASHING, p), hang = h.eased(HANGING, p);
        if (beam > 0) {
            float since = h.since(BEAM, p);
            boolean focus = h.flag(FOCUS_BEAM);
            float w = (float) (focus ? .14 : SunbornGeometry.beam((int) since)) * (h.flag(WIDE) ? 2 : 1);
            Vec3 from = hands(c, body).add(look.scale(.35)), to = end(c, h, body, SunbornGeometry.GLASS_RANGE * (focus ? 1.8 : 1));
            float seen = h.flag(BEAM) ? 1 : smooth(.2F, 1, beam);
            // Close to your own eye the shaft is held slimmer, or the haze fills the view.
            shaft(c, from, to, w * (self ? .7F : 1), seen * (self ? .85F : 1), smooth(0, 3, since));
            lens(c, from, look, .3F * (self ? .6F : 1), seen * .8F, 0, 0);
            Vec3 back = look.scale(-1);
            for (int i = 0; i < 2; i++) { float age = Mth.positiveModulo(t + i * 5, 10); answer(c, to, back, age, (.6F + w) * seen, i); }
        }
        float gather = Math.max(charge, aim);
        if (gather > 0) {
            boolean aimed = aim > charge;
            float full = unit(h.since(aimed ? AIMING : CHARGING, p) / (aimed ? SunbornGeometry.AIM_FULL : SunbornGeometry.HEAVY_FULL)), s = self ? .55F : 1;
            Vec3 at = hand(c, body, true).add(look.scale(.3));
            lens(c, at, look, (.12F + (aimed ? .26F : .43F) * full) * s, gather, full, .5F);
            if (aimed) lens(c, at.add(look.scale(.55)), look, .16F * s * full, gather * full, 0, 0);
            if (full >= 1) burst(c, at.add(look.scale(.5)), look, .1F * s, .75F * s, 10, t * .06F, .7F * gather);
        }
        if (prism > 0) prism(c, eye.add(look.scale(1.7)), easeOut(prism) * (self ? .7F : 1), prism * (self ? .28F : 1));
        if (dogs > 0) {
            float yaw = (float) Math.toRadians(Mth.rotLerp(p, body.yRotO, body.getYRot()));
            Vec3 right = new Vec3(-cos(yaw), 0, -sin(yaw));
            for (int s = -1; s <= 1; s += 2) {
                Vec3 at = feet.add(right.scale(s * 1.15)).add(0, 2.05 + .06 * sin(t * .1F + s), 0);
                bloom(c, at, .55F * dogs, dogs); burst(c, at, null, .14F, .5F * dogs, 8, t * .03F * s, .8F * dogs);
                if (c.glow()) c.ring(at, toCamera(c, at), .34F * dogs, .05F, 0, TWO_PI, CORE, .6F * dogs);
            }
        }
        if (shield > 0) {
            Vec3 at = eye.add(look.scale(1.1)).add(0, -.25, 0);
            float size = 1.35F * easeOut(shield), a = shield * (self ? .5F : .95F);
            lens(c, at, look, size, a, 0, 0);
            burst(c, at, look, size * 1.02F, size * 1.4F, 16, t * .02F, .7F * a, .4F, .55F, GOLD);
        }
        if (flash > 0) { float full = unit(h.since(FLASHING, p) / SunbornGeometry.FLASH_FULL); clear(c, hands(c, body).add(look.scale(.15)), (.35F + .8F * full) * (self ? .6F : 1), flash); }
        if (hang > 0 && c.glow()) c.ring(feet.add(0, -.05, 0), .5F + .1F * sin(t * .4F), .12F, GOLD, .7F * hang);
    }
}

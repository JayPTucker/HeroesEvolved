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
 * the glow that wraps them while they use it, the halo behind the head (Level 20, and Zenith's gauge), the aureole of rays
 * (Level 30), Sunflight's glow and beam, and
 * everything that lasts as long as a key is down (the held beam, the gathering lens, the prism, the shield).
 */
final class SunbornBody {
    /** Sunflight by growth (Levels 1, 10, 20, 30): how far the glow stands off the body, and the beam's reach in ticks, blocks and half width. */
    private static final float[] STAND = {.1F, .1F, .24F, .34F},
            /** The glow while they use their light: how far its currents stand off the body. */
            OUT = {.42F, .5F, .62F, .74F}, REACH = {15, 15, 21, 27}, MOST = {11, 11, 16, 22}, WIDTH = {.4F, .4F, .52F, .62F};

    private SunbornBody() {}

    static boolean live() { return ClientReserves.any("sunborn"); }

    static void drawLive(Canvas c) {
        if (c.solid()) return;
        for (Held held : ClientReserves.drawn("sunborn")) {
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
        casting(c, h, body, l, feet, self, lit * (1 - Math.max(zenith, h.eased(FLYING, p))));
        fly(c, h, body, l, feet, self);
        if (zenith > 0 && l != null) aura(c, l.foot[0].lerp(l.foot[1], .5), l.crown, .34F, .9F, burn > .02F ? mix(GOLD, ROSE, burn * (.6F + .4F * sin(t * 1.3F))) : GOLD);
        held(c, h, body, l, feet, self);
        // Drinking: whoever stands under the sun with room for more.
        if (c.soft() && !h.surging() && h.share() < .98F && !self && c.daylight > .5F && c.level.dimensionType().hasSkyLight()
                && c.level.getBrightness(LightLayer.SKY, body.blockPosition().above()) >= 15 && !c.level.isRaining()) {
            float sip = .55F * (1 - smooth(.85F, .98F, h.share()));
            drink(c, l != null ? l.hand[0] : feet.add(0, 1, 0), sip, 3, 1); drink(c, l != null ? l.hand[1] : feet.add(0, 1, 0), sip, 3, 2);
        }
    }

    // ---- What their Levels bring

    private static void worn(Canvas c, Held h, LivingEntity body, BodyTrace.Limbs l, float t, float lit, float zenith, float burn) {
        if (!c.soft()) return;
        Vec3 across = l.collar[1].subtract(l.collar[0]).normalize(), back = l.spine.subtract(l.chest).normalize(), neck = l.shoulder[0].lerp(l.shoulder[1], .5), up = norm(l.crown.subtract(neck));
        boolean out = h.spent();
        float share = Math.min(1, h.share() * 5), night = 1 - under(c), lantern = h.eased(LANTERN, c.partial);
        float[] warm = burn > .02F ? mix(SUN, DAWN, burn) : SUN;
        if (!out) {
            for (int side = 0; side < 2; side++) Radiance.glow(c, l.hand[side], .34F, SUN, (.3F + .5F * lit) * share, .35F + .4F * lit, .4F, side);
            if (h.growth >= 1) for (int s = -1; s <= 1; s += 2) Radiance.glow(c, l.brow.add(across.scale(s * .115)).add(back.scale(-.012)), .15F, SUN, .9F, .8F, 0, 0);
            // They light the ground they stand on: a little by night, all round with the lantern lit.
            float shine = Math.max(.45F * share * night * (.6F + .4F * lit), Math.max(1.15F * lantern, 1.4F * zenith));
            if (shine > .05F) Radiance.lamp(c, l.chest.add(back.scale(-.55)), 5 + 6 * lantern + 7 * zenith, warm, shine, true, .45F * lantern, .3F);
        }
        if (h.growth >= 2) {
            // A ring of sun behind the head, like the last of it round the moon; its bright bead is Zenith's gauge.
            Vec3 at = l.crown.subtract(up.scale(.24)).add(back.scale(.34));
            float full = h.surging() ? 1 : h.glowShown;
            if (out) Radiance.hoop(c, at, back, .42F, .05F, 0, TWO_PI, EMBER, .45F, .2F, 0, 0);
            else {
                Radiance.hoop(c, at, back, .42F, .06F, 0, TWO_PI, warm, .8F, .25F, .3F, 0);
                Radiance.corona(c, at.subtract(toCamera(c, at).scale(.12)), null, .41F, .82F + .3F * full, warm, .45F + .5F * full, 1, 1, .4F);
                if (full > .01F) {
                    Radiance.hoop(c, at, back, .42F, .085F, HALF_PI, HALF_PI + full * TWO_PI, PALE, 1, .2F, 1, .3F);
                    Radiance.glow(c, AuroraShapes.on(at, across(back), HALF_PI + full * TWO_PI, .42), .3F + .5F * smooth(.95F, 1, full), PALE, 1, 1, .2F, 0);
                }
            }
        }
        if ((h.growth >= 3 || zenith > 0) && !out) {
            // Whichever side you see them from, the sun is behind them.
            Vec3 heart = l.spine, behind = heart.subtract(toCamera(c, heart).scale(.45));
            Radiance.corona(c, behind, null, .5F, zenith > 0 ? 2.7F : 1.75F, warm, zenith > 0 ? 1 : .6F, 1, 1, .15F);
            if (zenith > 0) { Radiance.glow(c, behind, 3, warm, .5F, .1F, .5F, 0); loops(c, behind, .62F, 6, .5F, .9F, 34, 51); }
        }
    }

    // ---- While they use it

    /**
     * A golden glow round the whole body for as long as they use their light, as an Aurora's field pours round hers: a soft
     * aura close to the skin, currents of sun climbing round it from the feet to over the head, and its light on whatever
     * is near. In flight and in Zenith the body is lit already, and brighter.
     */
    private static void casting(Canvas c, Held h, LivingEntity body, BodyTrace.Limbs l, Vec3 feet, boolean self, float k) {
        if (k <= .01F) return;
        int g = (int) h.growth;
        if (h.spent()) k *= .35F;
        float[] warm = h.spent() ? EMBER : SUN;
        Vec3 heels = l != null ? l.foot[0].lerp(l.foot[1], .5) : feet, crown = l != null ? l.crown : feet.add(0, body.getBbHeight(), 0), heart = heels.lerp(crown, .58);
        if (!self) {
            // Neither reaches under their feet, or the ground cuts it off in a hard line (the aura runs past both its ends).
            aura(c, heels.lerp(crown, .17), crown, STAND[g] * .85F + .04F, .85F * k, h.spent() ? EMBER : GOLD);
            Radiance.glow(c, heart.subtract(toCamera(c, heart).scale(.35)), (float) Math.min(1.5 + STAND[g], heart.distanceTo(heels) * .95), warm, .5F * k, .05F, .5F, .7F);
        }
        currents(c, heels, crown, OUT[g] + (self ? .35F : 0), warm, k * (self ? .4F : 1), minimal() ? 4 : 6 + g);
        Radiance.lamp(c, heart, 4.5F + g, warm, .8F * k, true, 0, .5F);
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
        if (!c.soft()) return;
        // Two threads of plasma wind down the beam behind them.
        int threads = minimal() || self ? 0 : 2;
        for (int s = 0; s < threads; s++) {
            Vec3[] line = new Vec3[n + 1];
            float[] w = new float[n + 1], al = new float[n + 1];
            Vec3[] b = across(path[n].subtract(path[0]));
            for (int i = 0; i <= n; i++) { float k = i / (float) n; line[i] = AuroraShapes.on(path[i], b, s * PI + k * 9 + t * .5F, WIDTH[g] * (.35F + .5F * sin(PI * k)) * (.6F + .4F * power)); w[i] = WIDTH[g] * .3F * (1 - .6F * k); al[i] = on * .85F * smooth(0, .1F, k) * (1 - k) * (.4F + .6F * power); }
            Radiance.plasma(c, line, w, al, SUN, .5F, .6F, s * .4F);
        }
        if (!self) { Vec3 heart = heels.lerp(crown, .55); Radiance.corona(c, heart.subtract(toCamera(c, heart).scale(.4)), null, .35F, 1.5F + 2 * STAND[g], SUN, .45F * on, 1, 1, .6F); }
        Radiance.lamp(c, root.add(0, -.4, 0), 7 + g, SUN, (1 + .8F * power) * on, false, .2F, 0);
        if (c.daylight > .5F && !self) drink(c, feet.add(0, 1.2, 0), .5F * on, 3, 3);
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
            // In your own eyes one arm holds it, so it leaves that hand; others see it stand off the chest.
            Vec3 from = self ? hand(c, body, true).add(look.scale(.1)) : hands(c, body).add(look.scale(.35)), to = end(c, h, body, SunbornGeometry.GLASS_RANGE * (focus ? 1.8 : 1));
            float seen = h.flag(BEAM) ? 1 : smooth(.2F, 1, beam);
            // Close to your own eye the shaft is held slimmer, or the haze fills the view.
            shaft(c, from, to, w * (self ? .7F : 1), seen * (self ? .85F : 1), smooth(0, 3, since));
            lens(c, from, look, .3F * (self ? .6F : 1), seen, 0, 0);
            burning(c, to, look.scale(-1), .75F + 1.6F * w, seen);
            double reach = from.distanceTo(to);
            for (int i = 0; i < 2; i++) if (reach > 4 + i * 8) Radiance.lamp(c, from.lerp(to, i == 0 ? Math.min(.5, 5 / reach) : 12 / reach), 7, SUN, 1.5F * seen, true, .15F, i * .3F);
        }
        if (!c.soft()) return;
        float gather = Math.max(charge, aim);
        if (gather > 0) {
            // A star grown in front of the palm: light runs into it, it takes on a face, and its loops begin to stand up.
            boolean aimed = aim > charge;
            float full = unit(h.since(aimed ? AIMING : CHARGING, p) / (aimed ? SunbornGeometry.AIM_FULL : SunbornGeometry.HEAVY_FULL)), s = self ? .5F : 1;
            Vec3 palm = hand(c, body, true), at = palm.add(look.scale(.42 * (self ? 1.4 : 1)));
            float beat = full >= 1 ? 1 + .07F * sin(t * 1.1F) : 1;
            sunlet(c, at, (.05F + (aimed ? .1F : .17F) * full) * s * beat, gather, .55F + .45F * full, full > .35F ? 5 : 0, 13);
            lens(c, at.add(look.scale(.3 * s)), look, (.14F + (aimed ? .24F : .3F) * full) * s, gather, 0, 0);
            if (aimed) lens(c, at.add(look.scale(.95 * s)), look, .2F * s * full, gather * full, 0, 0);
            if (full < 1) for (int i = 0; i < 4; i++) {
                float k = Mth.positiveModulo(t / 9 + i * .25F, 1), turn = i * 2.4F + Mth.floor(t / 9 + i * .25F) * 1.7F;
                Vec3[] b = across(look), line = new Vec3[8];
                float[] w = new float[8], al = new float[8];
                for (int j = 0; j < 8; j++) { float u = unit(k * 1.3F - .3F * (1 - j / 7F)), off = 1 - u; line[j] = AuroraShapes.on(at.subtract(look.scale(.2 * off)), b, turn + u * 2.6F, 1.1F * off * s); w[j] = (.03F + .05F * j / 7) * s; al[j] = gather * j / 7F * sin(PI * k); }
                Radiance.plasma(c, line, w, al, SUN, .3F, .8F, i * .3F);
            }
            Radiance.lamp(c, at, 4 + 5 * full, SUN, (.5F + 1.2F * full) * gather, true, .2F, 0);
        }
        if (prism > 0) { prism(c, eye.add(look.scale(1.7)), easeOut(prism) * (self ? .7F : 1), prism * (self ? .55F : 1)); Radiance.lamp(c, eye.add(look.scale(1.7)), 5, PALE, .7F * prism, false, 1, .4F); }
        if (dogs > 0) {
            // Mock suns: two, one at each shoulder, and the arc of halo that joins them over the head.
            float yaw = (float) Math.toRadians(Mth.rotLerp(p, body.yRotO, body.getYRot())), r = 1.2F;
            Vec3 right = new Vec3(-cos(yaw), 0, -sin(yaw)), way = new Vec3(-sin(yaw), 0, cos(yaw)), mid = feet.add(0, 1.72, 0);
            for (int s = -1; s <= 1; s += 2) {
                Vec3 at = mid.add(right.scale(s * r)).add(0, .3 + .05 * sin(t * .1F + s), 0);
                sunlet(c, at, .17F * dogs, dogs, 1, 4, 3 + s);
                Radiance.lamp(c, at, 5, SUN, .7F * dogs, true, 0, 0);
            }
            Radiance.halo(c, mid, way, r * dogs, .55F, .2F, PI - .2F, SUN, .85F * dogs, 1, .4F, .2F);
        }
        if (shield > 0) {
            // A lens as tall as they are. What comes at them is seen huge and bent in it, and its rim is the edge of the sun.
            Vec3 at = eye.add(look.scale(1.1)).add(0, -.25, 0);
            float size = 1.35F * easeOut(shield), a = shield * (self ? .55F : 1);
            Radiance.lens(c, at, look, size, size * .2F, a, .9F, SUN);
            Radiance.hoop(c, at, look, size, .17F, 0, TWO_PI, SUN, a, .7F, .8F, 0);
            Radiance.halo(c, at, look, size, .7F, SUN, .85F * a, .9F, .7F, .2F);
            Radiance.corona(c, at.subtract(look.scale(.1)), look, size * .98F, size * 1.75F, SUN, .8F * a, 1, easeOut(shield), .3F);
            Radiance.lamp(c, at.add(look.scale(.5)), 7, SUN, 1.1F * shield, true, .8F, .2F);
        }
        if (flash > 0) {
            float full = unit(h.since(FLASHING, p) / SunbornGeometry.FLASH_FULL), s = self ? .55F : 1;
            Vec3 at = hands(c, body).add(look.scale(.2));
            sunlet(c, at, (.08F + .2F * full) * s, flash, .6F + .4F * full, full > .4F ? 6 : 2, 23);
            Radiance.lamp(c, at, 5 + 6 * full, PALE, (.6F + 2 * full) * flash, true, .2F, 0);
        }
        if (hang > 0) { Radiance.hoop(c, feet.add(0, -.05, 0), UP, .55F + .06F * sin(t * .4F), .13F, 0, TWO_PI, SUN, .8F * hang, .7F, .7F, 0); Radiance.lens(c, feet.add(0, -.08, 0), UP, .5F, .07F, hang, .6F, SUN); }
    }
}

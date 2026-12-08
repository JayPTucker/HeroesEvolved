package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.absorption.AbsorbFinishers;
import com.jayptucker.heroesevolved.absorption.AbsorbGeometry;
import com.jayptucker.heroesevolved.absorption.AbsorptionSkills;
import com.jayptucker.heroesevolved.absorption.AbsorptionUltimates;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.mimicry.MimicGeometry;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static net.minecraft.util.Mth.*;

/**
 * Power Absorption: a hand of light that reaches into people. Its one shape is that hand, four fingers and a thumb of
 * crimson light that close round something in a chest; what it takes comes home along a braided thread as beads in the
 * taken power's own colour and blooms in the absorber's heart. Palette: {@code 9E1B32} crimson, {@code F6E7EA} a pale
 * bone core, {@code 3B0A16} the soft oxblood halo, {@code 8C8C8C} ash for what is emptied, plus the colour of whatever
 * power is involved (the seed's low 24 bits, -1 for none). Every hit answers: a flash on the struck body, a ring on its
 * plane, chips thrown off it. The timings are {@link AbsorbGeometry}'s, which the server keeps.
 */
final class AbsorbArt {
    private static final float[] BLOOD = rgb(0x9E1B32), CORE = rgb(0xF6E7EA), HALO = rgb(0x3B0A16), ASH = rgb(0x8C8C8C),
            VIOLET = rgb(0x6A2A7E);
    private static final Vec3 UP = new Vec3(0, 1, 0);

    private AbsorbArt() {}

    static void draw(Canvas c, Active a, float t) {
        if (c.solid() && !solidPiece(a)) return;
        switch (a.piece()) {
            case ABSORB_THREAD -> thread(c, a, t);
            case ABSORB_TAKEN -> taken(c, a, t);
            case ABSORB_RETURN -> goingHome(c, a, t);
            case ABSORB_SENSE -> sense(c, a, t);
            case ABSORB_GRIP -> grip(c, a, t);
            case ABSORB_SIPHON -> siphon(c, a, t);
            case ABSORB_HURL -> hurl(c, a, t);
            case ABSORB_SHED -> shed(c, a, t);
            case ABSORB_BREATH -> breath(c, a, t);
            case ABSORB_WISP -> wisp(c, a, t);
            case ABSORB_PRESS -> press(c, a, t);
            case ABSORB_AWAKEN -> awaken(c, a, t);
            case ABSORB_STRINGS -> strings(c, a, t);
            case ABSORB_TEAR -> tear(c, a, t);
            case ABSORB_ULT_HOLLOW -> hollowOut(c, a, t);
            case ABSORB_ULT_DRINK -> drink(c, a, t);
            case ABSORB_ULT_BURST -> burst(c, a, t);
            case ABSORB_ULT_TRANSFUSION -> transfusion(c, a, t);
            case FINISH_HEART_RIP -> heartRip(c, a, t);
            case FINISH_DRAWN_OUT -> drawnOut(c, a, t);
            case FINISH_HOLLOW -> hollow(c, a, t);
            default -> { }
        }
    }

    /** Only the chips thrown off a struck body are solid. */
    private static boolean solidPiece(Active a) {
        return switch (a.piece()) {
            case ABSORB_GRIP, ABSORB_HURL, ABSORB_PRESS, ABSORB_TEAR, ABSORB_ULT_HOLLOW, FINISH_HEART_RIP, FINISH_HOLLOW -> true;
            default -> false;
        };
    }

    // ------------------------------------------------------------------
    // The draw
    // ------------------------------------------------------------------

    /**
     * The draw: a hand of light closed round something in their chest, gripping tighter as the draw goes on, and a braided
     * thread from it to your heart with beads of their power running home along it.
     */
    private static void thread(Canvas c, Active a, float t) {
        Entity owner = a.bound(c);
        Vec3 heart = heart(c, owner, a.target()), chest = a.origin();
        float[] tint = tint(a);
        float progress = Math.clamp(a.scale() + t / AbsorbGeometry.DRAW_TICKS, 0, 1);
        // Re-sent every second while the draw lasts: each copy hands over to the next in a short crossfade.
        if (t > 22) return;
        float f = fade(t, 22, 3, 3);
        Vec3 toward = heart.subtract(chest);
        Vec3 fwd = toward.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : toward.normalize();
        // The hand reaches into them from your side: wrist toward you, palm facing their heart, fingers curled round it.
        hand(c, chest.add(fwd.scale(.42)), fwd.scale(-1), UP, .7F, .55F + .35F * progress, tint, f, false);
        braid(c, chest, heart, tint, f * near(c, heart), c.time() * .15F, .035F + .02F * progress, .14F * (1 - progress) + .04F);
        for (int i = 0; i < 3; i++) {
            float u = ((t * (.045F + .03F * progress)) + i / 3F) % 1F;
            bead(c, chest.lerp(heart, u), .12F + .08F * progress, tint, f * near(c, chest.lerp(heart, u)));
        }
        if (c.glow()) c.glow(chest, .4F + .3F * progress, tint, f * (.25F + .35F * progress));
    }

    /** The power arriving: rings close on the heart, it blooms in its colour, and veins of it spread across the chest. */
    private static void taken(Canvas c, Active a, float t) {
        Entity owner = a.bound(c);
        Vec3 heart = heart(c, owner, a.origin());
        float[] tint = tint(a);
        float k = smooth(0, 6, t), scale = Math.max(.5F, a.scale());
        float dim = near(c, heart);
        for (int i = 0; i < 3; i++) {
            float r = (1.3F - 1.15F * k) * scale * (1 + i * .3F);
            ring(c, heart, i == 1 ? new Vec3(1, 0, 0) : i == 2 ? new Vec3(0, 0, 1) : UP, r, .05F, tint, (1 - k * .7F) * dim * .8F);
        }
        if (t >= 5) {
            float b = smooth(5, 12, t), out = fade(t - 5, a.piece().ticks - 5, 1, 8);
            if (c.glow()) {
                c.glow(heart, (.3F + .7F * b) * scale, tint, out * Math.max(dim, .35F));
                c.glow(heart, .12F * scale, CORE, out * Math.max(dim, .35F));
            }
            ring(c, heart, UP, (.2F + 1.1F * b) * scale, .04F, tint, out * (1 - b) * Math.max(dim, .5F));
            if (owner instanceof LivingEntity body) veins(c, body, heart, tint, b, out);
        }
    }

    /** Branching veins of the power's colour spread over the chest from the heart. */
    private static void veins(Canvas c, LivingEntity body, Vec3 heart, float[] tint, float grow, float alpha) {
        if (!c.glow() || minimal()) return;
        float yaw = rotLerp(c.partial, body.yBodyRotO, body.yBodyRot) * DEG_TO_RAD;
        Vec3 fwd = new Vec3(-sin(yaw), 0, cos(yaw)), side = new Vec3(cos(yaw), 0, sin(yaw));
        for (int i = 0; i < 6; i++) {
            double ang = i * TWO_PI / 6 + .4;
            Vec3 dir = side.scale(Math.cos(ang)).add(UP.scale(Math.sin(ang) * .9));
            Vec3[] p = new Vec3[4];
            for (int j = 0; j < 4; j++) {
                float u = j / 3F * grow;
                p[j] = heart.add(fwd.scale(.04 + .02 * j)).add(dir.scale(.32 * u)).add(side.scale(hash(i, j) * .05 - .025));
            }
            c.ribbon(p, widthsTaper(4, .025F), tint, fadeAlong(4, alpha * .8F));
        }
    }

    /** A held power going home: it leaves the heart as a comet in its own colour and flies to where it belongs. */
    private static void goingHome(Canvas c, Active a, float t) {
        float[] tint = tint(a);
        Vec3 from = a.origin(), to = a.target();
        float u = smooth(2, 20, t), f = fade(t, a.piece().ticks, 1, 8);
        Vec3 head = from.lerp(to, u).add(0, Math.sin(PI * u) * .6, 0);
        comet(c, head, head.subtract(from.lerp(to, Math.max(0, u - .12F)).add(0, Math.sin(PI * Math.max(0, u - .12F)) * .6, 0)), .22F, tint, f);
        if (t < 6) ring(c, from, UP, .2F + .5F * t / 6, .04F, tint, (1 - t / 6) * near(c, from));
        if (t > 18) {
            float k = smooth(18, 26, t);
            ring(c, to, UP, .2F + .9F * k, .05F, tint, (1 - k) * .8F);
        }
    }

    /**
     * The tap: two heartbeats of crimson race out along the ground to its reach. A person found (sent only to you): when
     * the beat reaches them, a ring in their power's colour flares at their chest, and a thin thread rises off them.
     */
    private static void sense(Canvas c, Active a, float t) {
        float life = a.piece().ticks;
        if ((a.seed() & AbsorptionSkills.FOUND) == 0) {
            Entity owner = a.bound(c);
            Vec3 feet = owner != null ? owner.getPosition(c.partial) : a.target();
            float reach = a.scale();
            for (float beat : new float[]{2, 9}) {
                float u = t - beat;
                if (u < 0) continue;
                float k = smooth(0, 20, u), f = (1 - k) * Math.clamp(u / 2, 0, 1);
                ring(c, feet.add(0, .08, 0), UP, .5F + reach * k, .07F + .18F * k, BLOOD, f * (.9F - .5F * k));
            }
            Vec3 heart = heart(c, owner, a.origin());
            if (c.glow()) c.glow(heart, .3F + .15F * sin(t * .5F), BLOOD, fade(t, life, 3, 10) * near(c, heart) * .7F);
            return;
        }
        Entity them = a.bound(c);
        Vec3 chest = them instanceof LivingEntity l ? MimicGeometry.chest(l, c.partial) : a.target();
        float arrive = 2 + 20 * smooth(0, 1, (float) (a.origin().distanceTo(chest) / AbsorptionSkills.SENSE_RANGE));
        if (t < arrive) return;
        float u = t - arrive, f = fade(u, life - arrive, 1, 12);
        float[] tint = rgb(a.seed() & 0xFFFFFF);
        ring(c, chest, UP, .3F + .7F * smooth(0, 8, u), .06F, tint, f);
        if (c.glow()) {
            c.glow(chest, .45F, tint, f * .7F);
            c.line(chest, chest.add(0, 1.4 + .6 * smooth(0, 10, u), 0), .04F, tint, f * .7F, 0);
        }
    }

    // ------------------------------------------------------------------
    // The Hand
    // ------------------------------------------------------------------

    /**
     * Heart Grip: a thin outline of a hand draws itself in front of the foe's heart (the plan), fills in, and closes into
     * a fist on GRIP_LAND, when a flash, a ring on the plane between you and chips answer the blow.
     */
    private static void grip(Canvas c, Active a, float t) {
        Entity foe = a.bound(c);
        Vec3 chest = foe instanceof LivingEntity l ? MimicGeometry.chest(l, c.partial) : a.origin();
        Vec3 toward = a.target().subtract(chest);
        Vec3 fwd = toward.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : toward.normalize();
        float[] tint = tint(a);
        float size = .55F + .25F * Math.min(2, a.scale());
        float shaped = smooth(0, AbsorbGeometry.GRIP_SHAPED, t), close = smooth(AbsorbGeometry.GRIP_SHAPED, AbsorbGeometry.GRIP_LAND, t);
        float f = fade(t, a.piece().ticks, 1, 6);
        if (!c.solid()) {
            if (t < AbsorbGeometry.GRIP_SHAPED) hand(c, chest.add(fwd.scale(.45)), fwd.scale(-1), UP, size, 0, tint, f * shaped * .7F, true);
            else hand(c, chest.add(fwd.scale(.45 - .2 * close)), fwd.scale(-1), UP, size, close, tint, f, false);
            // A faint line back to the hand that cast it.
            if (c.glow() && t < AbsorbGeometry.GRIP_LAND + 2) c.line(a.target(), chest, .02F, tint, .25F * f, .5F * f);
        }
        if (t >= AbsorbGeometry.GRIP_LAND) answer(c, chest, fwd, t - AbsorbGeometry.GRIP_LAND, tint, a.seed() ^ 31, size);
    }

    /** Siphon (and Take Everything's kept blows): a bead travels from them to your heart over BEAD_TRAVEL and blooms. */
    private static void siphon(Canvas c, Active a, float t) {
        Entity owner = a.bound(c);
        Vec3 heart = heart(c, owner, a.target()), from = a.origin();
        float[] tint = tint(a);
        float u = smooth(0, AbsorbGeometry.BEAD_TRAVEL, t);
        if (t <= AbsorbGeometry.BEAD_TRAVEL) {
            Vec3 at = from.lerp(heart, u).add(0, Math.sin(PI * u) * .35, 0);
            bead(c, at, .17F, tint, near(c, at));
            braid(c, from, at, tint, .5F * near(c, at) * (1 - u * .5F), c.time() * .2F, .02F, .06F);
            if (t < 3) ring(c, from, UP, .2F + .35F * t / 3, .04F, tint, 1 - t / 3);
        } else {
            float k = smooth(AbsorbGeometry.BEAD_TRAVEL, a.piece().ticks, t);
            ring(c, heart, UP, .1F + .4F * k, .035F, tint, (1 - k) * Math.max(near(c, heart), .4F));
            if (c.glow()) c.glow(heart, .25F * (1 - k) + .05F, tint, (1 - k) * near(c, heart));
        }
    }

    // ------------------------------------------------------------------
    // The Taken
    // ------------------------------------------------------------------

    /**
     * Unleash: the held power flies from the hand as a comet in its colour, a braid trailing it, and lands on the tick the
     * server's blow does (scale: the ticks it flies), with a flash, a ring and chips.
     */
    private static void hurl(Canvas c, Active a, float t) {
        int arrives = Math.max(2, Math.round(a.scale()));
        Entity foe = a.bound(c);
        Vec3 end = foe instanceof LivingEntity l ? MimicGeometry.chest(l, c.partial) : a.target();
        float[] tint = tint(a);
        float u = AbsorbGeometry.flown(t, arrives);
        Vec3 from = a.origin(), dir = end.subtract(from);
        Vec3 fwd = dir.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : dir.normalize();
        if (t <= arrives && !c.solid()) {
            Vec3 head = from.lerp(end, u);
            comet(c, head, fwd.scale(Math.min(2.2, from.distanceTo(head))), .25F, tint, 1);
            if (c.glow() && t < 3) c.glow(from, .5F * (1 - t / 3), tint, near(c, from));
        }
        if (t >= arrives) answer(c, end, fwd.scale(-1), t - arrives, tint, a.seed() ^ 77, 1);
    }

    /** Cast Off: the ring fills round you while the arms cross over it, then the held power bursts out to its reach. */
    private static void shed(Canvas c, Active a, float t) {
        Entity owner = a.bound(c);
        Vec3 feet = owner != null ? owner.getPosition(c.partial) : a.origin();
        Vec3 spot = a.origin();
        float[] tint = tint(a);
        float reach = a.scale();
        int land = AbsorbGeometry.CAST_OFF_LAND;
        if (t < land) {
            float k = t / land;
            // The telegraph: its edge drawn at once, the fill creeping out to meet it as it lands.
            ring(c, spot.add(0, .06, 0), UP, reach, .05F, tint, .55F);
            if (c.soft()) c.disc(spot.add(0, .05, 0), UP, reach * k, HALO, .35F * k, .1F);
            if (c.glow()) {
                Vec3 heart = heart(c, owner, feet.add(0, 1.2, 0));
                c.glow(heart, .3F + .5F * k, tint, .6F * near(c, heart));
            }
            return;
        }
        float u = t - land, k = smooth(0, 9, u), f = 1 - smooth(4, a.piece().ticks - land, u);
        ring(c, spot.add(0, .1, 0), UP, reach * (.3F + .9F * k), .14F, tint, f);
        ring(c, spot.add(0, 1.0, 0), UP, reach * (.2F + .8F * k), .08F, tint, f * .7F);
        if (c.glow()) {
            c.glow(spot.add(0, 1.1, 0), 1.2F + reach * .4F * k, tint, f * .5F);
            for (int i = 0; i < 10 && !minimal(); i++) {
                double ang = i * TWO_PI / 10 + hash(a.seed(), i);
                Vec3 out = new Vec3(Math.cos(ang), 0, Math.sin(ang));
                c.line(spot.add(0, 1, 0).add(out.scale(reach * .2 * k)), spot.add(0, 1 + .3 * hash(i, 3), 0).add(out.scale(reach * k)), .05F, tint, f * .8F, 0);
            }
        }
    }

    // ------------------------------------------------------------------
    // The Heart
    // ------------------------------------------------------------------

    /** Stolen Breath round you: a ring drawn in toward you along the ground, and the chest glowing as the breath arrives. */
    private static void breath(Canvas c, Active a, float t) {
        Entity owner = a.bound(c);
        Vec3 feet = owner != null ? owner.getPosition(c.partial) : a.origin();
        float reach = a.scale(), arrive = AbsorbGeometry.BREATH_ARRIVE;
        float k = smooth(0, arrive, t), f = fade(t, a.piece().ticks, 2, 8);
        ring(c, feet.add(0, .07, 0), UP, reach * (1 - k) + .4F, .08F, BLOOD, f * (.4F + .5F * k));
        ring(c, feet.add(0, .07, 0), UP, reach * (1 - k) * .7F + .3F, .05F, VIOLET, f * .5F);
        if (t > arrive - 2 && c.glow()) {
            Vec3 heart = heart(c, owner, feet.add(0, 1.2, 0));
            float g = 1 - smooth(arrive, a.piece().ticks, t);
            c.glow(heart, .6F * g + .1F, BLOOD, g * Math.max(near(c, heart), .3F));
        }
    }

    /** A breath leaving a foe: a pale ribbon that curls out of its chest and is drawn into your mouth. */
    private static void wisp(Canvas c, Active a, float t) {
        Entity owner = a.bound(c);
        Vec3 mouth = owner != null ? owner.getEyePosition(c.partial).subtract(0, .15, 0) : a.target();
        Vec3 from = a.origin();
        float arrive = AbsorbGeometry.BREATH_ARRIVE, head = smooth(0, arrive, t), tail = smooth(3, arrive + 3, t);
        if (head <= tail + .01F) return;
        Vec3 side = mouth.subtract(from).cross(UP);
        side = side.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : side.normalize();
        int n = 12;
        Vec3[] p = new Vec3[n];
        float[] al = new float[n];
        for (int i = 0; i < n; i++) {
            float u = lerp(i / (float) (n - 1), tail, head);
            p[i] = from.lerp(mouth, u).add(side.scale(Math.sin(u * TWO_PI * 1.5 + a.seed()) * .25 * (1 - u))).add(0, Math.sin(PI * u) * .4, 0);
            al[i] = (i / (float) (n - 1)) * near(c, p[i]);
        }
        if (c.soft()) c.ribbon(p, widthsTaper(n, .16F), HALO, scaled(al, .3F));
        if (c.glow()) {
            c.ribbon(p, widthsTaper(n, .07F), mix(CORE, ASH, .3F), scaled(al, .7F));
            c.ribbon(p, widthsTaper(n, .025F), CORE, al);
        }
    }

    /**
     * Nullify: a palm print of light lands flat on the foe's chest on NULLIFY_LAND, and a dark ring closes in on its
     * heart, greying as the power goes quiet.
     */
    private static void press(Canvas c, Active a, float t) {
        Entity foe = a.bound(c);
        Vec3 chest = foe instanceof LivingEntity l ? MimicGeometry.chest(l, c.partial) : a.origin();
        Vec3 toward = a.target().subtract(chest);
        Vec3 fwd = toward.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : toward.normalize();
        int land = AbsorbGeometry.NULLIFY_LAND;
        float k = smooth(0, land, t), f = fade(t, a.piece().ticks, 1, 8);
        if (!c.solid()) {
            // The palm flat against them, fingers up, coming in from your side.
            hand(c, chest.add(fwd.scale(.75 - .45 * k)).subtract(0, .22, 0), UP, fwd, .6F, 0, t < land ? BLOOD : mix(BLOOD, ASH, smooth(land, land + 10, t)), f, t < 1);
            if (t >= land) {
                float u = smooth(land, a.piece().ticks, t);
                ring(c, chest, fwd, 1.1F - .9F * u, .06F, mix(VIOLET, ASH, u), f * (1 - u * .5F));
                ring(c, chest, UP, .9F - .7F * u, .04F, ASH, f * .6F);
            }
        }
        if (t >= land) answer(c, chest, fwd, t - land, BLOOD, a.seed() ^ 13, .7F);
    }

    /** The awakening: a thread torn out of each threat and dragged into the heart, a bead of its life running ahead. */
    private static void awaken(Canvas c, Active a, float t) {
        Entity owner = a.bound(c);
        Vec3 heart = heart(c, owner, a.target()), from = a.origin();
        float f = fade(t, a.piece().ticks, 1, 10), u = smooth(0, 10, t);
        braid(c, from, from.lerp(heart, u), BLOOD, f * near(c, heart), c.time() * .3F, .04F, .12F * (1 - u));
        if (t <= 10) bead(c, from.lerp(heart, u), .22F, BLOOD, f * near(c, from.lerp(heart, u)));
        if (t < 6) ring(c, from, UP, .2F + .6F * t / 6, .05F, BLOOD, 1 - t / 6);
    }

    // ------------------------------------------------------------------
    // Heartstrings (the signature)
    // ------------------------------------------------------------------

    /**
     * Heartstrings: a string from your heart into a foe. The first sending shoots it out with an open hand at its tip that
     * hooks into the foe's chest on {@code Heartstrings.STRUNG}; after that it hangs taut, the hook closed in them, and on
     * a pulse a bead of their life comes home along it over {@code BEAD_TRAVEL}, landing as the server heals you. Each
     * copy lives two ticks past the next sending and crossfades into it.
     */
    private static void strings(Canvas c, Active a, float t) {
        if (t > a.piece().ticks || ended(a)) return;
        Entity owner = a.bound(c), foe = c.level.getEntity(a.seed());
        Vec3 heart = heart(c, owner, a.target());
        Vec3 chest = foe instanceof LivingEntity l ? MimicGeometry.chest(l, c.partial) : a.origin();
        Vec3 toward = heart.subtract(chest);
        Vec3 fwd = toward.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : toward.normalize();
        boolean first = a.scale() > 1.5F, pulse = !first && a.scale() > .75F;
        int strung = com.jayptucker.heroesevolved.absorption.Heartstrings.STRUNG;
        float f = fade(t, a.piece().ticks, first ? 1 : 2, 2);
        if (first && t < strung) {
            // The plan before the build: a thin line marks where it will go, and the string races out along it.
            float k = smooth(0, strung, t);
            Vec3 tip = heart.lerp(chest, k);
            if (c.glow()) c.line(heart, chest, .012F, BLOOD, .35F * f, .35F * f);
            braid(c, heart, tip, BLOOD, f * near(c, tip), c.time() * .25F, .04F, .1F * (1 - k) + .03F);
            hand(c, tip.add(fwd.scale(.3)), fwd.scale(-1), UP, .55F, smooth(strung - 2, strung, t) * .8F, BLOOD, f, false);
            return;
        }
        // Taut now: less sag, a slow twist, the hook closed in their chest.
        braid(c, chest, heart, BLOOD, f * .9F * near(c, heart), c.time() * .12F, .04F, .085F);
        hand(c, chest.add(fwd.scale(.38)), fwd.scale(-1), UP, .5F, .85F, BLOOD, f * .9F, false);
        if (c.glow()) c.glow(chest, .3F, BLOOD, f * .3F * near(c, chest));
        if (first) answer(c, chest, fwd, t - strung, BLOOD, a.seed() ^ 41, .45F);
        if (!pulse) return;
        int travel = AbsorbGeometry.BEAD_TRAVEL;
        // The bite as the bead leaves them, then the bead home along the string and a bloom at the heart as it lands.
        answer(c, chest, fwd, t, BLOOD, a.seed() ^ 59, .5F);
        if (t <= travel) {
            float u = smooth(0, travel, t);
            Vec3 at = chest.lerp(heart, u).subtract(0, .1 * Math.sin(PI * u), 0);
            bead(c, at, .16F, BLOOD, near(c, at));
        } else {
            float k = smooth(travel, a.piece().ticks, t);
            ring(c, heart, fwd, .1F + .3F * k, .03F, BLOOD, (1 - k) * Math.max(near(c, heart), .4F));
        }
    }

    /** True once this foe's string has been torn or snapped after {@code a} was sent, so the taut copy stops drawing. */
    private static boolean ended(Active a) {
        for (Active end : SetPieceClient.running(Piece.ABSORB_TEAR))
            if (end.seed() == a.seed() && end.entity() == a.entity() && end.start() >= a.start()) return true;
        return false;
    }

    /**
     * A Heartstrings string ending. Torn (scale 1): the hook rips out of their chest with what it holds and whips home
     * along the string into your heart, a blow answered on them as it goes. Snapped (scale .5, they got away or behind a
     * wall): the string breaks in the middle, greys to ash and both halves recoil.
     */
    private static void tear(Canvas c, Active a, float t) {
        Entity owner = a.bound(c), foe = c.level.getEntity(a.seed());
        Vec3 heart = heart(c, owner, a.target());
        Vec3 chest = foe instanceof LivingEntity l ? MimicGeometry.chest(l, c.partial) : a.origin();
        Vec3 toward = heart.subtract(chest);
        Vec3 fwd = toward.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : toward.normalize();
        if (a.scale() > .75F) {
            answer(c, chest, fwd, t, BLOOD, a.seed() ^ 71, .9F);
            if (c.solid()) return;
            float k = smooth(0, 7, t), f = fade(t, a.piece().ticks, 1, 8);
            Vec3 hook = chest.lerp(heart, k);
            if (t < 7) {
                braid(c, hook, heart, BLOOD, f * near(c, heart), c.time() * .3F, .035F, .04F);
                hand(c, hook.add(fwd.scale(.2)), fwd.scale(-1), UP, .55F, 1, BLOOD, f, false);
                bead(c, hook, .22F, BLOOD, f * near(c, hook));
                if (c.glow()) c.line(chest, hook, .05F, CORE, .7F * (1 - k), .2F * (1 - k));
            } else {
                float u = smooth(7, a.piece().ticks, t);
                ring(c, heart, fwd, .15F + .55F * u, .045F, BLOOD, (1 - u) * Math.max(near(c, heart), .4F));
                if (c.glow()) c.glow(heart, .35F * (1 - u) + .05F, BLOOD, (1 - u) * Math.max(near(c, heart), .35F));
            }
            return;
        }
        if (c.solid()) return;
        float k = smooth(0, 10, t), f = fade(t, a.piece().ticks, 1, 10);
        float[] grey = mix(BLOOD, ASH, k);
        Vec3 mid = chest.lerp(heart, .5);
        // The heart's half pulls home; the foe's half drops away from them.
        braid(c, mid.lerp(heart, k), heart, grey, f * near(c, heart), c.time() * .2F, .025F, .1F * k);
        braid(c, chest, mid.lerp(chest, k).subtract(0, .5 * k, 0), grey, f * .7F * near(c, chest), c.time() * .2F, .025F, .1F * k);
        if (c.glow() && t < 4) c.glow(mid, .25F * (1 - t / 4), CORE, near(c, mid));
    }

    // ------------------------------------------------------------------
    // Ultimates
    // ------------------------------------------------------------------

    /**
     * Hollow Out: a great hand closes round the foe and lifts it; five times it is pulled and a bead of what it is comes
     * down the thread into your chest, each brighter; then the last tear rips everything left out of it at once.
     */
    private static void hollowOut(Canvas c, Active a, float t) {
        Entity owner = a.bound(c), foe = c.level.getEntity(a.seed());
        if (owner == null) return;
        Vec3 heart = heart(c, owner, a.origin());
        Vec3 chest = foe instanceof LivingEntity l ? MimicGeometry.chest(l, c.partial) : a.target().add(0, 1, 0);
        Vec3 toward = heart.subtract(chest);
        Vec3 fwd = toward.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : toward.normalize();
        float size = .9F + .25F * Math.min(2, a.scale());
        int rip = AbsorptionUltimates.HollowOut.RIP;
        float grip = smooth(0, AbsorptionUltimates.HollowOut.GRIPPED, t), f = fade(t, a.piece().ticks, 2, 12);
        if (!c.solid() && t < rip + 4) {
            hand(c, chest.add(fwd.scale(.6 - .2 * grip)), fwd.scale(-1), UP, size, .3F + .65F * grip, BLOOD, f, t < 2);
            braid(c, chest, heart, BLOOD, f * near(c, heart) * grip, c.time() * .2F, .05F, .1F);
        }
        for (int i = 0; i < AbsorptionUltimates.HollowOut.PULLS; i++) {
            float at = AbsorptionUltimates.HollowOut.FIRST + i * AbsorptionUltimates.HollowOut.EVERY;
            if (t < at || t > at + 14) continue;
            float u = smooth(at, at + 10, t);
            if (!c.solid() && u < 1) bead(c, chest.lerp(heart, u), .2F + .05F * i, mix(BLOOD, CORE, i / 6F), near(c, chest.lerp(heart, u)));
            if (t >= at && t < at + 6) ring(c, chest, fwd, .3F + .7F * (t - at) / 6, .05F, BLOOD, 1 - (t - at) / 6);
            if (t >= at + 10) ring(c, heart, UP, .15F + .5F * (t - at - 10) / 4, .04F, BLOOD, (1 - (t - at - 10) / 4) * near(c, heart));
        }
        if (t >= rip) {
            float u = smooth(rip, rip + 8, t);
            if (!c.solid() && u < 1) {
                Vec3 head = chest.lerp(heart, u);
                comet(c, head, fwd.scale(-Math.min(2.0, chest.distanceTo(head))), .45F, mix(BLOOD, CORE, .4F), 1);
            }
            answer(c, chest, fwd, t - rip, BLOOD, 91, 1.4F);
            if (t >= rip + 8) {
                float k = smooth(rip + 8, rip + 18, t);
                if (c.glow()) c.glow(heart, (1.2F - k) * .8F, BLOOD, (1 - k) * Math.max(near(c, heart), .4F));
                ring(c, heart, UP, .2F + 1.4F * k, .06F, BLOOD, (1 - k) * Math.max(near(c, heart), .5F));
            }
        }
    }

    /** Take Everything: a dark corona of slow ribbons turning round you, fuller and brighter the more it has kept. */
    private static void drink(Canvas c, Active a, float t) {
        Entity owner = a.bound(c);
        if (owner == null) return;
        Vec3 mid = owner.getPosition(c.partial).add(0, owner.getBbHeight() * .55, 0);
        float full = Math.clamp(a.scale(), 0, 1), f = Math.clamp(t / 4, 0, 1) * Math.clamp((a.piece().ticks - t) / 4 + .2F, 0, 1);
        float clock = c.time();
        int bands = minimal() ? 2 : 4;
        for (int b = 0; b < bands; b++) {
            int n = 24;
            Vec3[] p = new Vec3[n + 1];
            float[] al = new float[n + 1];
            float tilt = .35F * (b - 1.5F), r = .95F + .12F * b;
            for (int i = 0; i <= n; i++) {
                double ang = i * TWO_PI / n + clock * (.05 + .015 * b) * (b % 2 == 0 ? 1 : -1);
                p[i] = mid.add(Math.cos(ang) * r, Math.sin(ang) * r * tilt * .5 + Math.sin(ang * 3 + clock * .1) * .08, Math.sin(ang) * r);
                al[i] = f * near(c, p[i]) * (.35F + .4F * full);
            }
            if (c.soft()) c.ribbon(p, widthsTaper(n + 1, .22F), HALO, al);
            if (c.glow()) c.ribbon(p, widthsTaper(n + 1, .06F + .04F * full), mix(VIOLET, BLOOD, full), al);
        }
        if (c.glow()) c.glow(heart(c, owner, mid), .3F + .5F * full, BLOOD, f * (.3F + .5F * full) * near(c, mid));
    }

    /** What Take Everything kept, let out: a shockwave of crimson along the ground and a burst off the body. */
    private static void burst(Canvas c, Active a, float t) {
        Vec3 spot = a.origin();
        float reach = a.scale(), k = smooth(0, 10, t), f = 1 - smooth(5, a.piece().ticks, t);
        ring(c, spot.add(0, .1, 0), UP, reach * (.2F + .9F * k), .16F, BLOOD, f);
        ring(c, spot.add(0, 1, 0), UP, reach * (.15F + .75F * k), .08F, VIOLET, f * .8F);
        if (c.glow()) c.glow(spot.add(0, 1.1, 0), 1.5F + reach * .3F * k, BLOOD, f * .5F);
    }

    /**
     * Transfusion: a thread to a friend; grey motes of what ails them drift out along it toward you while warm crimson
     * beads run the other way, and their chest blooms as the warmth arrives (on ARRIVES). Your own (seed 1) is a bloom.
     */
    private static void transfusion(Canvas c, Active a, float t) {
        Entity friend = a.bound(c);
        Vec3 chest = friend instanceof LivingEntity l ? MimicGeometry.chest(l, c.partial) : a.target();
        Vec3 heart = a.origin();
        int arrives = AbsorptionUltimates.Transfusion.ARRIVES;
        float f = fade(t, a.piece().ticks, 2, 10);
        if (a.seed() != 1) {
            braid(c, heart, chest, BLOOD, f * .6F * near(c, heart), c.time() * .2F, .025F, .06F);
            for (int i = 0; i < 3; i++) {
                float u = smooth(i * 2, arrives, t);
                if (u > 0 && u < 1) {
                    bead(c, chest.lerp(heart, u), .1F, ASH, f * near(c, chest.lerp(heart, u)));
                    bead(c, heart.lerp(chest, u), .14F, BLOOD, f * near(c, heart.lerp(chest, u)));
                }
            }
        }
        if (t >= arrives) {
            float k = smooth(arrives, a.piece().ticks, t);
            ring(c, chest, UP, .2F + 1.0F * k, .05F, BLOOD, (1 - k) * Math.max(near(c, chest), .5F));
            if (c.glow()) c.glow(chest, .7F * (1 - k) + .1F, mix(BLOOD, CORE, .3F), (1 - k) * Math.max(near(c, chest), .35F));
        }
    }

    // ------------------------------------------------------------------
    // Finishers
    // ------------------------------------------------------------------

    /** Heart Rip: a palm into the chest, fingers closing on a bright heart inside, and the heart torn out into yours. */
    private static void heartRip(Canvas c, Active a, float t) {
        Entity foe = a.bound(c), owner = c.level.getEntity(a.seed());
        Vec3 chest = foe instanceof LivingEntity l ? MimicGeometry.chest(l, c.partial) : a.origin().add(0, 1, 0);
        Vec3 heart = owner instanceof LivingEntity o ? MimicGeometry.heart(o, c.partial) : a.target().add(0, 1.2, 0);
        Vec3 toward = heart.subtract(chest);
        Vec3 fwd = toward.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : toward.normalize();
        float in = smooth(0, AbsorbFinishers.RIP_IN, t), close = smooth(AbsorbFinishers.RIP_IN, AbsorbFinishers.RIP_CLOSED, t);
        int land = AbsorbFinishers.RIP_LAND;
        if (!c.solid()) {
            if (t < land) {
                hand(c, chest.add(fwd.scale(.7 - .55 * in)), fwd.scale(-1), UP, .6F, .2F + .75F * close, BLOOD, 1, false);
                if (c.glow() && t > AbsorbFinishers.RIP_IN) {
                    float beat = .5F + .5F * sin(t * 1.4F);
                    c.glow(chest, .2F + .12F * beat, mix(BLOOD, CORE, .4F), .9F);
                }
            } else {
                float u = smooth(land, land + 7, t);
                if (u < 1) {
                    Vec3 head = chest.lerp(heart, u);
                    hand(c, head.add(fwd.scale(-.1)), fwd.scale(-1), UP, .6F, .95F, BLOOD, 1 - u * .5F, false);
                    bead(c, head, .25F, mix(BLOOD, CORE, .4F), near(c, head));
                    braid(c, chest, head, BLOOD, .8F * near(c, head), c.time() * .3F, .03F, .05F);
                } else {
                    float k = smooth(land + 7, a.piece().ticks, t);
                    ring(c, heart, UP, .15F + .7F * k, .05F, BLOOD, (1 - k) * Math.max(near(c, heart), .4F));
                }
            }
        }
        if (t >= land) answer(c, chest, fwd, t - land, BLOOD, 7, 1);
    }

    /** Drawn Out: the foe's own colour pours out of it along a thick braid as it greys, until the last of it snaps. */
    private static void drawnOut(Canvas c, Active a, float t) {
        Entity foe = a.bound(c), owner = c.level.getEntity(a.seed());
        Vec3 chest = foe instanceof LivingEntity l ? MimicGeometry.chest(l, c.partial) : a.origin().add(0, 1, 0);
        Vec3 heart = owner instanceof LivingEntity o ? MimicGeometry.heart(o, c.partial) : a.target().add(0, 1.2, 0);
        int land = AbsorbFinishers.DRAWN_LAND;
        float drain = smooth(0, land, t), f = fade(t, a.piece().ticks, 2, 6);
        if (t < land) {
            braid(c, chest, heart, mix(BLOOD, ASH, drain * .3F), f * near(c, heart), c.time() * .25F, .05F + .03F * drain, .08F);
            for (int i = 0; i < 4; i++) {
                float u = ((t * .07F) + i / 4F) % 1F;
                bead(c, chest.lerp(heart, u), .14F, BLOOD, f * near(c, chest.lerp(heart, u)) * (1 - drain * .5F));
            }
            if (c.soft()) c.glow(chest, .9F * drain, HALO, .5F * drain);
            if (c.glow()) c.glow(chest, .5F * (1 - drain) + .1F, BLOOD, (1 - drain) * .8F);
        } else {
            float k = smooth(land, a.piece().ticks, t);
            Vec3 mid = chest.lerp(heart, .5);
            ring(c, mid, heart.subtract(chest).normalize(), .2F + .8F * k, .06F, BLOOD, 1 - k);
            if (c.glow()) c.glow(heart, .6F * (1 - k), BLOOD, (1 - k) * Math.max(near(c, heart), .4F));
        }
    }

    /** Hollow: a far hand closes; grey creeps out from the foe's chest over its body; then it breaks into ash and falls. */
    private static void hollow(Canvas c, Active a, float t) {
        Entity foe = a.bound(c);
        Vec3 feet = foe != null ? foe.getPosition(c.partial) : a.origin();
        float height = Math.max(.6F, a.scale());
        Vec3 chest = feet.add(0, height * .62, 0);
        Vec3 toward = a.target().add(0, 1.2, 0).subtract(chest);
        Vec3 fwd = toward.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : toward.normalize();
        int closed = AbsorbFinishers.HOLLOW_CLOSED, land = AbsorbFinishers.HOLLOW_LAND;
        float grey = smooth(closed, land, t);
        if (!c.solid() && t < land) {
            hand(c, chest.add(fwd.scale(.5)), fwd.scale(-1), UP, .55F + .2F * height, smooth(0, closed, t), BLOOD, 1 - grey * .6F, false);
            // Grey rings climbing up and down the body from the chest.
            for (int i = 0; i < 4; i++) {
                float y = (i < 2 ? 1 : -1) * (i % 2 + 1) * .5F * grey;
                ring(c, chest.add(0, y * height * .5, 0), UP, .38F + .08F * height, .05F, ASH, .7F * grey);
            }
            if (c.soft()) c.glow(chest, .8F * grey, ASH, .45F * grey);
        }
        if (t >= land) {
            float k = smooth(land, a.piece().ticks, t);
            if (c.solid() && !minimal())
                for (int i = 0; i < 14; i++) {
                    float hx = hash(a.seed(), i) - .5F, hz = hash(i, a.seed()) - .5F, hy = hash(i * 7, 3);
                    Vec3 at = feet.add(hx * .7, height * (.15 + .8 * hy) * (1 - k * k * (1 - hy * .5)), hz * .7).add(hx * k * .6, 0, hz * k * .6);
                    c.shard(at, at.add(0, .1 + .06 * hy, 0), .05F * (1 - k), 4, i, ASH, 1);
                }
            if (c.soft()) c.glow(feet.add(0, height * .3, 0), .9F * (1 - k), ASH, .5F * (1 - k));
            ring(c, feet.add(0, .08, 0), UP, .3F + 1.1F * k, .06F, ASH, 1 - k);
        }
    }

    // ------------------------------------------------------------------
    // The shapes
    // ------------------------------------------------------------------

    /**
     * The hand of light, palm toward {@code palm} (what it reaches for), its fingers pointing along {@code fingers}: four
     * fingers and a thumb, curling toward the palm by {@code curl} (0 open, 1 a fist). {@code outline} draws only a thin
     * line of it, the plan before the build.
     */
    static void hand(Canvas c, Vec3 wrist, Vec3 palm, Vec3 fingers, float size, float curl, float[] tint, float alpha, boolean outline) {
        if (alpha < .01F || c.solid()) return;
        Vec3 u = palm.normalize();
        Vec3 f = fingers.subtract(u.scale(fingers.dot(u)));
        if (f.lengthSqr() < 1e-4) f = Math.abs(u.y) > .9 ? new Vec3(1, 0, 0) : UP.subtract(u.scale(UP.dot(u)));
        f = f.normalize();
        Vec3 s = f.cross(u).normalize();
        float dim = near(c, wrist);
        alpha *= dim;
        if (alpha < .01F) return;
        Vec3 palmMid = wrist.add(f.scale(.2 * size));
        float w = outline ? .012F * size : .045F * size;
        // The palm's rim and the wrist.
        if (c.glow()) {
            c.ring(palmMid, u, .17F * size, outline ? .01F * size : .025F * size, 0, TWO_PI, tint, alpha * .8F);
            c.line(wrist.subtract(f.scale(.25 * size)), wrist, w, tint, 0, alpha * .7F);
            if (!outline) c.glow(palmMid, .3F * size, tint, alpha * .35F);
        }
        if (c.soft() && !outline) c.glow(palmMid, .55F * size, HALO, alpha * .4F);
        for (int i = 0; i < 5; i++) {
            boolean thumb = i == 4;
            Vec3 base = thumb ? palmMid.subtract(s.scale(.17 * size)).subtract(f.scale(.04 * size))
                    : palmMid.add(f.scale(.16 * size)).add(s.scale((i - 1.5) * .085 * size));
            Vec3 dir = thumb ? f.scale(.45).subtract(s.scale(.9)).normalize() : f;
            float[] seg = thumb ? new float[]{.13F, .1F} : new float[]{.15F, .11F, .09F};
            float bend = curl * (thumb ? 55 : 78 + i * 4) * DEG_TO_RAD;
            Vec3[] p = new Vec3[seg.length + 1];
            p[0] = base;
            Vec3 d = dir;
            for (int j = 0; j < seg.length; j++) {
                d = rotate(d, thumb ? f : s, thumb ? -bend : bend);
                p[j + 1] = p[j].add(d.scale(seg[j] * size));
            }
            float[] al = new float[p.length];
            java.util.Arrays.fill(al, alpha);
            if (c.soft() && !outline) c.ribbon(p, widthsTaper(p.length, w * 2.6F), HALO, scaled(al, .35F));
            if (c.glow()) {
                c.ribbon(p, widthsTaper(p.length, w), tint, scaled(al, .85F));
                if (!outline) c.ribbon(p, widthsTaper(p.length, w * .35F), CORE, scaled(al, .9F));
            }
        }
    }

    /** {@code v} turned by {@code angle} round the unit {@code axis} (toward {@code axis x v}). */
    private static Vec3 rotate(Vec3 v, Vec3 axis, float angle) {
        double cos = Math.cos(angle), sin = Math.sin(angle);
        return v.scale(cos).add(axis.cross(v).scale(sin)).add(axis.scale(axis.dot(v) * (1 - cos)));
    }

    /** Two strands twisting round each other from {@code from} to {@code to}, sagging a little. */
    private static void braid(Canvas c, Vec3 from, Vec3 to, float[] tint, float alpha, float phase, float width, float twist) {
        if (alpha < .01F || c.solid()) return;
        Vec3 axis = to.subtract(from);
        if (axis.lengthSqr() < 1e-4) return;
        Vec3 side = axis.normalize().cross(UP);
        side = side.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : side.normalize();
        Vec3 up = side.cross(axis.normalize()).normalize();
        int n = 17;
        for (int k = 0; k < 2; k++) {
            Vec3[] p = new Vec3[n];
            float[] al = new float[n];
            for (int i = 0; i < n; i++) {
                float u = i / (float) (n - 1), edge = sin(PI * u);
                double a = phase + u * TWO_PI * 2 + k * PI;
                p[i] = from.lerp(to, u).subtract(0, .12 * edge, 0)
                        .add(side.scale(Math.sin(a) * twist * edge)).add(up.scale(Math.cos(a) * twist * edge));
                al[i] = alpha * (float) Math.clamp((p[i].distanceTo(c.camera()) - .8) / 1.6, 0, 1);
            }
            if (c.soft()) c.ribbon(p, widthsTaper(n, width * 3), HALO, scaled(al, .3F));
            if (c.glow()) {
                c.ribbon(p, widthsTaper(n, width * 1.4F), tint, scaled(al, .7F));
                c.ribbon(p, widthsTaper(n, width * .4F), CORE, scaled(al, .85F));
            }
        }
    }

    /** A bright bead: the colour round a pale core. */
    private static void bead(Canvas c, Vec3 at, float size, float[] tint, float alpha) {
        if (!c.glow() || alpha < .01F) return;
        c.glow(at, size, tint, alpha);
        c.glow(at, size * .4F, CORE, alpha);
    }

    /** A comet: a bright head at {@code head} with a tail back along {@code back}. */
    private static void comet(Canvas c, Vec3 head, Vec3 back, float size, float[] tint, float alpha) {
        if (alpha < .01F) return;
        Vec3 tailEnd = head.subtract(back);
        if (c.soft()) c.glow(head, size * 2.2F, HALO, alpha * .4F);
        if (c.glow()) {
            c.glow(head, size * 1.4F, tint, alpha);
            c.glow(head, size * .5F, CORE, alpha);
            c.line(head, tailEnd, size * .9F, tint, alpha * .8F, 0);
            c.line(head, tailEnd, size * .3F, CORE, alpha, 0);
        }
    }

    /** A blow answered: a flash on the body, a ring on the plane facing {@code normal}, chips thrown off it. */
    private static void answer(Canvas c, Vec3 at, Vec3 normal, float u, float[] tint, int seed, float size) {
        if (u > 14) return;
        float k = smooth(0, 8, u), f = 1 - smooth(2, 14, u);
        if (c.glow()) {
            if (u < 4) c.glow(at, (.9F - .15F * u) * size, CORE, (1 - u / 4) * near(c, at));
            c.glow(at, .6F * size * (1 - k) + .1F, tint, f * near(c, at));
        }
        ring(c, at, normal, (.25F + 1.1F * k) * size, .06F * size, tint, f * near(c, at));
        if (c.solid() && !minimal()) {
            Vec3 n = normal.normalize();
            Vec3 side = n.cross(UP);
            side = side.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : side.normalize();
            Vec3 up = side.cross(n).normalize();
            for (int i = 0; i < 7; i++) {
                double ang = i * TWO_PI / 7 + hash(seed, i) * .8;
                Vec3 dir = side.scale(Math.cos(ang)).add(up.scale(Math.sin(ang))).add(n.scale(.6 + .5 * hash(i, seed)));
                Vec3 p = at.add(dir.scale(.15 + 1.2 * k * size)).subtract(0, .6 * k * k, 0);
                float r = .045F * size * (1 - k * .8F);
                if (r > .005F) c.shard(p, p.add(dir.normalize().scale(r * 2.4)), r, 4, i + u * .3F, mix(tint, HALO, .4F), 1);
            }
        }
    }

    /** A ring of light in three layers on the plane facing {@code axis}. */
    private static void ring(Canvas c, Vec3 at, Vec3 axis, float radius, float width, float[] tint, float alpha) {
        if (alpha < .01F || radius < .02F) return;
        if (c.soft()) c.ring(at, axis, radius, width * 2.4F, 0, TWO_PI, HALO, alpha * .3F);
        if (c.glow()) {
            c.ring(at, axis, radius, width, 0, TWO_PI, tint, alpha * .8F);
            c.ring(at, axis, radius, width * .35F, 0, TWO_PI, CORE, alpha * .85F);
        }
    }

    // ------------------------------------------------------------------
    // Small things
    // ------------------------------------------------------------------

    /** The taken power's colour (or the absorber's crimson). */
    private static float[] tint(Active a) {
        return a.seed() == -1 || a.seed() == 0 ? BLOOD : mix(rgb(a.seed() & 0xFFFFFF), BLOOD, .2F);
    }

    private static Vec3 heart(Canvas c, Entity e, Vec3 fallback) {
        return e instanceof LivingEntity l ? MimicGeometry.heart(l, c.partial) : fallback;
    }

    /** Dims a shape near the camera, so the absorber's own hand and heart never fill their first-person view. */
    private static float near(Canvas c, Vec3 at) { return (float) Math.clamp((at.distanceTo(c.camera()) - .6) / 1.2, 0, 1); }

    private static float[] widthsTaper(int n, float width) {
        float[] w = new float[n];
        for (int i = 0; i < n; i++) w[i] = width * (1 - .5F * i / Math.max(1, n - 1));
        return w;
    }

    private static float[] fadeAlong(int n, float alpha) {
        float[] a = new float[n];
        for (int i = 0; i < n; i++) a[i] = alpha * (1 - i / (float) n);
        return a;
    }

    private static float[] scaled(float[] alpha, float k) {
        float[] out = new float[alpha.length];
        for (int i = 0; i < alpha.length; i++) out[i] = alpha[i] * k;
        return out;
    }

    private static boolean minimal() { return Minecraft.getInstance().options.particles().get() == ParticleStatus.MINIMAL; }

}

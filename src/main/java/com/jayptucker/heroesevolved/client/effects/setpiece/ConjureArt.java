package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.conjure.ConjurePalette;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.conjure.ConjureGeometry;
import com.jayptucker.heroesevolved.conjure.ConjureMotion;
import com.jayptucker.heroesevolved.conjure.Element;
import com.jayptucker.heroesevolved.motion.BodyAnchors;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.fade;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.hash;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.smooth;

/**
 * Coats and conjured armour, drawn the Matter Assembly way: shapes, not particles, each element's own (ice shards, flame
 * tongues, current, stone chips) in one palette ({@link ConjurePalette}), and everything leaves the visible hand.
 *
 * <ul>
 *   <li>{@code CONJURE_COAT}: the element drawn from the free hand along an arc onto the tool hand, closing round it
 *       with a ring as the coat lands ({@link ConjureGeometry#COAT}). The coat itself is {@code ImbueCoatRenderer}.</li>
 *   <li>{@code CONJURE_STRIKE}: a coated blow answering: a flash on the struck point, a ring across the blow and the
 *       element thrown off it.</li>
 *   <li>{@code CONJURE_FORM}: the plan first (a thin ring at each piece's height), then a fragment leaves the hand for
 *       each piece and lands on the tick the server gives it its protection, with a bright seam round it. The pieces
 *       themselves are {@code ConjuredArmorLayer}.</li>
 *   <li>{@code CONJURE_BREAK}: a piece falling away, its shards or rocks thrown out and dropping.</li>
 * </ul>
 */
final class ConjureArt {
    private ConjureArt() {}

    private static final Vec3 UP = new Vec3(0, 1, 0);

    static void draw(Canvas c, Active a, float t) {
        Element e = Element.byId(a.seed() & 255);
        if (e == null) return;
        ConjurePalette p = ConjurePalette.of(e);
        switch (a.piece()) {
            case CONJURE_COAT -> coat(c, a, t, e, p);
            case CONJURE_STRIKE -> strike(c, a, t, e, p);
            case CONJURE_FORM -> form(c, a, t, e, p);
            case CONJURE_BREAK -> fall(c, a, t, e, p);
            default -> { }
        }
    }

    private static boolean minimal() { return Minecraft.getInstance().options.particles().get() == ParticleStatus.MINIMAL; }

    /** A hand: from the shoulder along the look, or where the first-person hand is seen, low at the side of the view. */
    static Vec3 hand(Canvas c, LivingEntity body, boolean main) {
        Minecraft mc = Minecraft.getInstance();
        if (body == mc.player && mc.options.getCameraType() == CameraType.FIRST_PERSON) {
            Vec3 look = body.getViewVector(c.partial), right = Vec3.directionFromRotation(0, body.getViewYRot(c.partial) + 90);
            Vec3 up = right.cross(look).normalize();
            boolean rightSide = (body.getMainArm() == HumanoidArm.RIGHT) == main;
            return OwnHand.at(c, body, main, c.camera().add(look.scale(.75)).add(right.scale(rightSide ? .36 : -.36)).subtract(up.scale(.4)));
        }
        return BodyAnchors.mainShoulder(body, c.partial, main).add(body.getViewVector(c.partial).scale(.5));
    }

    /** Your own first-person view? */
    static boolean self(LivingEntity body) {
        Minecraft mc = Minecraft.getInstance();
        return body != null && body == mc.player && mc.options.getCameraType() == CameraType.FIRST_PERSON;
    }

    /**
     * A point given in the hands' own view space ({@code ConjurePoses.first} draws there, at a fixed 70 degree field of
     * view) placed in the world so it is seen at the same spot on screen whatever the player's field of view.
     */
    static Vec3 view(Canvas c, LivingEntity body, float x, float y, float z) {
        Vec3 look = body.getViewVector(c.partial), right = Vec3.directionFromRotation(0, body.getViewYRot(c.partial) + 90);
        Vec3 up = right.cross(look).normalize();
        double fov = Minecraft.getInstance().options.fov().get();
        double k = Math.tan(Math.toRadians(fov / 2)) / Math.tan(Math.toRadians(35));
        return c.camera().add(look.scale(-z)).add(right.scale(x * k)).add(up.scale(y * k));
    }

    // ------------------------------------------------------------------ Shapes, one per element

    /** One piece of the element at {@code at}, heading along {@code dir}: a shard, a tongue, a spark or a chip. */
    private static void bit(Canvas c, Element e, ConjurePalette p, Vec3 at, Vec3 dir, float size, float spin, float alpha) {
        if (alpha < .01F) return;
        Vec3 d = dir.lengthSqr() < 1e-6 ? UP : dir.normalize();
        switch (e) {
            case FROST -> {
                if (c.soft()) c.shard(at.subtract(d.scale(size * 1.2)), at.add(d.scale(size * 1.4)), size * .45F, 4, spin, p.body(), .8F * alpha);
                if (c.glow()) c.glow(at, size * 1.6F, p.bright(), .35F * alpha);
            }
            case FLAME -> {
                if (c.glow()) {
                    c.glow(at, size * 2.2F, p.body(), .55F * alpha);
                    c.glow(at.add(0, size * .6, 0), size * 1.1F, p.core(), .7F * alpha);
                    c.line(at, at.add(0, size * 2.6, 0).add(d.scale(size * .5)), size * .9F, p.bright(), .6F * alpha, 0);
                }
            }
            case CHARGE -> {
                if (c.glow()) {
                    c.bolt(at.subtract(d.scale(size * 2)), at.add(d.scale(size * 2)), (int) (spin * 7), size * .9F, size * .25F, p.bright(), .9F * alpha);
                    c.glow(at, size * 1.4F, p.core(), .5F * alpha);
                }
            }
            case STONE -> {
                if (c.solid()) c.box(at, size * 1.5F, size * 1.2F, size * 1.4F, spin * 40, spin * 25, spin * 15, p.body(), 1);
                if (c.glow()) c.glow(at, size * 1.2F, p.bright(), .25F * alpha);
            }
        }
    }

    /** A bit flying from {@code from} to {@code to} along an arc, {@code k} 0 to 1, with a hot tail behind it. */
    private static void flight(Canvas c, Element e, ConjurePalette p, Vec3 from, Vec3 to, float k, float lift, float size, int seed, float alpha) {
        if (k <= 0 || k >= 1) return;
        float s = k * k * (3 - 2 * k), back = Math.max(0, s - .2F);
        Vec3 at = from.lerp(to, s).add(0, Mth.sin(s * Mth.PI) * lift, 0);
        Vec3 tail = from.lerp(to, back).add(0, Mth.sin(back * Mth.PI) * lift, 0);
        bit(c, e, p, at, at.subtract(tail), size, seed + k * 5, alpha);
        if (c.glow()) c.line(tail, at, size * .5F, p.bright(), 0, .55F * alpha);
    }

    // ------------------------------------------------------------------ The coat

    private static void coat(Canvas c, Active a, float t, Element e, ConjurePalette p) {
        LivingEntity body = a.bound(c) instanceof LivingEntity l ? l : null;
        Vec3 free = body != null ? hand(c, body, false) : a.origin(), tool = body != null ? hand(c, body, true) : a.target();
        Vec3 closing = tool;
        float near = 1;
        if (self(body)) {
            // In first person: from the palm the player sees running up the tool (ConjurePoses.first), onto the blade,
            // and it closes where the palm ends its stroke.
            float stroke = smooth(ConjureMotion.STROKE, ConjureGeometry.COAT, t), s = body.getMainArm() == HumanoidArm.RIGHT ? 1 : -1;
            free = view(c, body, s * Mth.lerp(stroke, .37F, .28F), Mth.lerp(stroke, -.27F, .12F), -.7F);
            tool = view(c, body, s * .36F, -.08F, -.8F);
            closing = free; near = .45F;
        }
        int bits = minimal() ? 3 : 7;
        for (int i = 0; i < bits; i++) {
            float start = i * (ConjureGeometry.COAT - 3F) / bits, k = (t - start) / 3F;
            Vec3 aside = new Vec3(hash(a.seed() + 3, i) - .5, hash(a.seed() + 7, i) * .5, hash(a.seed() + 11, i) - .5).scale(.12);
            flight(c, e, p, free.add(aside), tool.add(aside.scale(.5)), k, .18F, .045F, i, 1);
        }
        // The coat closing: a ring round the tool hand, and a flash as it lands.
        float shut = smooth(ConjureGeometry.COAT - 2, ConjureGeometry.COAT, t), f = fade(t, a.piece().ticks, 0, 6);
        if (c.glow() && t >= ConjureGeometry.COAT - 2) {
            Vec3 axis = body != null ? body.getViewVector(c.partial) : UP;
            c.ring(closing, axis, near * (.1F + .25F * (1 - shut)), near * .03F, 0, Mth.TWO_PI, p.bright(), .8F * f);
            c.glow(closing, near * .35F * (1 - smooth(ConjureGeometry.COAT, ConjureGeometry.COAT + 6, t)), p.core(), .9F * f);
        }
    }

    // ------------------------------------------------------------------ A coated blow

    private static void strike(Canvas c, Active a, float t, Element e, ConjurePalette p) {
        float size = Math.max(.3F, a.scale()), f = fade(t, a.piece().ticks, 0, 6), k = smooth(0, 7, t);
        Vec3 at = a.origin(), n = a.target().subtract(at);
        n = n.lengthSqr() < 1e-6 ? UP : n.normalize();
        if (c.glow()) {
            c.glow(at, (.45F + .25F * size) * (1 - smooth(0, 4, t)), p.core(), f);
            c.ring(at, n, .1F + .55F * size * k, .045F, 0, Mth.TWO_PI, p.bright(), .8F * f * (1 - k));
        }
        int bits = minimal() ? 3 : 7;
        for (int i = 0; i < bits; i++) {
            Vec3 spray = n.add((hash(a.seed(), i) - .5) * 1.6, (hash(a.seed(), i + 5) - .3) * 1.4, (hash(a.seed(), i + 9) - .5) * 1.6).normalize();
            float rise = e == Element.FLAME ? .25F : -.35F;
            Vec3 q = at.add(spray.scale(.75 * size * k)).add(0, rise * k * k, 0);
            bit(c, e, p, q, spray, .05F * size, i + t * .3F, f * (1 - k * .8F));
        }
    }

    // ------------------------------------------------------------------ The armour forming

    private static void form(Canvas c, Active a, float t, Element e, ConjurePalette p) {
        if (!(a.bound(c) instanceof LivingEntity body)) return;
        int mask = a.seed() >> 8 & 15;
        boolean regrow = (a.seed() >> 16 & 1) != 0;
        Vec3 from = regrow ? a.origin() : hand(c, body, true);
        boolean self = body == Minecraft.getInstance().player && Minecraft.getInstance().options.getCameraType() == CameraType.FIRST_PERSON;
        for (int i = 0; i < 4; i++) {
            if ((mask & 1 << i) == 0) continue;
            int lands = regrow ? 4 : ConjureGeometry.arrive(i);
            Vec3 at = ConjureGeometry.at(body, i, c.partial);
            float radius = (i == 3 ? .3F : .38F) * body.getBbWidth() / .6F;
            // The plan: a thin ring where the piece will sit, until it lands. Left out round your own head in first person.
            if (c.glow() && t < lands && !(self && i == 3)) {
                float plan = smooth(0, 3, t);
                c.ring(at, UP, radius, .018F, 0, Mth.TWO_PI, p.bright(), .45F * plan);
            }
            // Fragments from the hand, timed to land on the piece's tick.
            int bits = minimal() ? 1 : 3;
            for (int j = 0; j < bits; j++) {
                float leave = lands - 6 - j, k = (t - leave) / 6F;
                double ang = hash(a.seed() + i, j) * Mth.TWO_PI;
                Vec3 spot = at.add(Math.cos(ang) * radius, (hash(a.seed() + 13, i * 3 + j) - .5) * .2, Math.sin(ang) * radius);
                flight(c, e, p, from, spot, k, .25F, .05F, i * 3 + j, 1);
            }
            // The seam: a bright ring snapping tight round the piece as it lands, then the sheen fading.
            float since = t - lands;
            if (c.glow() && since >= 0 && since < ConjureGeometry.FLASH && !(self && i == 3)) {
                float k = since / ConjureGeometry.FLASH;
                c.ring(at, UP, radius * (1.25F - .25F * smooth(0, 2, since)), .05F, 0, Mth.TWO_PI, p.core(), (1 - k) * .9F);
                c.glow(at, .45F * (1 - k), p.bright(), .5F * (1 - k));
            }
        }
    }

    // ------------------------------------------------------------------ A piece falling away

    private static void fall(Canvas c, Active a, float t, Element e, ConjurePalette p) {
        float hard = Math.max(1, a.scale()), f = fade(t, a.piece().ticks, 0, 10), k = smooth(0, 6, t);
        Vec3 at = a.origin();
        if (c.glow()) {
            c.glow(at, .5F * hard * (1 - smooth(0, 5, t)), p.core(), f);
            c.ring(at, UP, .3F + .5F * k * hard, .04F, 0, Mth.TWO_PI, p.bright(), .7F * f * (1 - k));
        }
        int bits = minimal() ? 4 : 10;
        for (int i = 0; i < bits; i++) {
            double ang = hash(a.seed(), i) * Mth.TWO_PI;
            Vec3 out = new Vec3(Math.cos(ang), (hash(a.seed(), i + 20) - .2) * .8, Math.sin(ang));
            float s = t / 20F;
            Vec3 q = at.add(out.scale(.35 + .9 * hard * smooth(0, 10, t))).add(0, -2.4 * s * s, 0);
            bit(c, e, p, q, out, .06F + .03F * hash(a.seed(), i + 40), i * 1.7F + t * .4F, f);
        }
    }
}

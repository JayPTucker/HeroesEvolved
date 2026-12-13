package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.shapeshift.FeralHand;
import com.jayptucker.heroesevolved.shapeshift.PeckingOrder;
import com.jayptucker.heroesevolved.shapeshift.ShapeshiftGeometry;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.ShapeArt.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.ShapeInstinctArt.*;
import static net.minecraft.util.Mth.*;

/**
 * Shapeshifting's actives of December 2026, in the power's one language of plates flipping slate to brass:
 * <ul>
 *   <li>Empty Skin: the hull standing loose off the body, rippling, while it waits for a blow; when one lands, the empty
 *       skin is struck (a flash, a ring, chips thrown off it) and caves in where you stood, a sheen runs to where you
 *       stepped out, and your plates snap shut there;</li>
 *   <li>Feral Hand: a sleeve of plates out of the hand to a beast's part, three brass talons raking, a curved horn
 *       driven in, or a jaw of brass teeth closing; every strike answers with a flash, a ring on the struck face and
 *       chips;</li>
 *   <li>Pecking Order: a thin ring tightens on the creature (the plan) while a handful of plates fly from the hand along
 *       arcs with hot tails, landing on it as the server changes it (the change itself is the morph shell
 *       {@code MorphClient} draws), or bouncing off a player or a boss.</li>
 * </ul>
 * Each leaves the hand you can see: in first person, the one at the bottom corner of the view.
 */
final class ShapeSkillArt {
    private static final Vec3 UP = new Vec3(0, 1, 0);

    private ShapeSkillArt() {}

    private static Vec3 horizontal(float yaw) { return new Vec3(-sin(yaw), 0, cos(yaw)); }

    private static boolean firstPerson(Entity e) {
        Minecraft mc = Minecraft.getInstance();
        return e == mc.player && mc.options.getCameraType() == CameraType.FIRST_PERSON;
    }

    /** Where a player's power leaves: the hand they see in first person, the shoulder a little along the look otherwise. */
    private static Vec3 hand(Canvas c, Player p) {
        return firstPerson(p) ? viewHand(c, p) : ShapeshiftGeometry.shoulder(p, c.partial).add(p.getViewVector(c.partial).scale(.35));
    }

    /** A hit answering: a flash on the struck face, a ring on its plane, and chips thrown back off it. */
    private static void answer(Canvas c, Vec3 at, Vec3 facing, float age, float size, int seed) {
        if (age < 0 || age > 14) return;
        float k = 1 - smooth(0, 7, age);
        if (c.glow()) {
            c.glow(at, (.55F + .3F * size) * k, BRASS, .6F * k);
            c.glow(at, .18F * size * k, HIGHLIGHT, k);
            seamRing(c, at, facing, (.18F + .75F * easeOut(age / 7)) * size, 1 - smooth(3, 11, age));
        }
        int chips = minimal() ? 3 : 7;
        Vec3[] b = basis(facing);
        for (int i = 0; i < chips; i++) {
            float th = hash(seed, i) * TWO_PI;
            Vec3 out = facing.scale(-.8).add(b[0].scale(cos(th))).add(b[1].scale(sin(th))).add(0, .4, 0).normalize();
            Vec3 chip = at.add(out.scale((.12 + .1 * hash(seed + 1, i)) * age)).add(0, -.012 * age * age, 0);
            loose(c, chip, out, age * .7F * (i % 2 == 0 ? 1 : -1), (1 - smooth(6, 14, age)) * .8F, .13F, seed, i);
        }
    }

    // ------------------------------------------------------------------
    // Empty Skin
    // ------------------------------------------------------------------

    /**
     * The skin hanging loose: the hull stands a hand's width off the body, its plates drooping and lifting in a slow
     * wave that runs up and round it, a brass edge showing where they lift. In your own first-person view, a cuff of
     * the same plates hangs loose round the hand you see.
     */
    static void skin(Canvas c, Active a, float t, Entity body) {
        float alpha = fade(t, ShapeshiftGeometry.SKIN_TICKS, 3, 6);
        // A blow found the skin: the slip draws from here on.
        if (alpha <= .01F || SetPieceClient.superseded(a, Piece.SHIFT_SKIN_SLIP, c.level.getGameTime())) return;
        if (insideOf(body)) {
            if (!(body instanceof Player self)) return;
            Vec3 look = self.getViewVector(c.partial);
            around(viewHand(c, self), look.scale(-1), .1F, 7, t * .08F, .14F, a.seed(), s -> {
                float wave = .5F + .5F * sin(t * .5F + s.col() * .9F);
                if (c.solid()) scale(c, s, s.hinge(), .35F + .9F * wave, 0, alpha, face(s), 1);
                else if (c.glow() && wave > .7F) c.glow(s.hinge(), .04F, BRASS, .35F * alpha);
            });
            return;
        }
        Vec3 feet = body.getPosition(c.partial);
        float w = body.getBbWidth(), h = body.getBbHeight(), yaw = yawOf(body, c.partial);
        float loose = easeOut(t / 5);
        hull(feet, yaw, w + .16F * loose, h + .05F, a.seed(), s -> {
            float wave = .5F + .5F * sin(t * .45F - s.fy() * 7 + s.col() * .55F);
            Vec3 hinge = s.hinge().add(s.out().scale((.04 + .05 * wave) * loose)).add(0, -.03 * loose, 0);
            if (c.solid()) scale(c, s, hinge, s.lean() + (.15F + .55F * wave) * loose, 0, alpha, face(s), 1);
            else if (c.glow() && detail() && wave > .8F && (s.col() & 1) == 0)
                c.glow(hinge.add(s.out().scale(.05)), .06F, BRASS, .35F * alpha);
        });
        // The seam where the skin parts from the body: a faint sheen ring at the waist, breathing with the wave.
        if (c.glow()) {
            float breathe = .5F + .5F * sin(t * .3F);
            c.ring(feet.add(0, h * .5, 0), UP, w * .62F + .14F, .02F, 0, TWO_PI, SHEEN, .35F * alpha * breathe);
        }
    }

    /**
     * A blow lands in the empty skin: it is struck (flash, ring, chips), sags and caves in on itself where you stood,
     * plates tipping out and dropping as it empties; a sheen runs to where you stepped out, and there your own plates
     * snap shut from the feet up.
     */
    static void slip(Canvas c, Active a, float t, Entity body) {
        Vec3 old = a.origin(), now = a.target();
        float h = Math.max(.5F, a.scale()), w = body != null ? body.getBbWidth() : .6F;
        Vec3 path = now.subtract(old).multiply(1, 0, 1);
        Vec3 facing = path.lengthSqr() < 1.0E-4 ? (body != null ? horizontal(yawOf(body, c.partial)) : new Vec3(0, 0, 1)) : path.normalize();
        float yaw = (float) Math.atan2(-facing.x, facing.z);
        // The empty skin, caving in.
        float cave = smooth(2, 16, t), shrink = 1 - smooth(15, ShapeshiftGeometry.SKIN_SLIP_TICKS, t);
        if (shrink > .01F) hull(old, yaw, w + .12F, h, a.seed(), s -> {
            Vec3 hinge = s.hinge();
            double drop = (hinge.y - old.y) * cave * (.55 + .35 * s.fy());
            Vec3 at = hinge.add(s.out().scale(cave * (.1 + .25 * s.fy()))).add(0, -drop, 0);
            if (c.solid()) scale(c, s, at, s.lean() + .2F + 1.3F * cave * (.4F + .6F * s.hash()), 0, shrink, face(s), 1);
        });
        Vec3 middle = old.add(0, h * .55, 0);
        answer(c, middle, facing, t, 1.2F, a.seed());
        // The way you went: a sheen from the skin to where you stepped out.
        if (path.lengthSqr() > .25) streak(c, middle, now.add(0, h * .55, 0), .025F, -.25F, SHEEN, (1 - smooth(0, 8, t)) * .85F);
        // Closing up where you stepped out.
        if (body == null || t > 10) return;
        if (insideOf(body)) {
            if (!(body instanceof Player self)) return;
            around(viewHand(c, self), self.getViewVector(c.partial).scale(-1), .1F, 7, 0, .14F, a.seed() + 5, s -> {
                if (c.solid()) scale(c, s, s.hinge(), .3F + 1.5F * (1 - snap(t / 6)), 0, 1 - smooth(6, 10, t), face(s), 1);
            });
            return;
        }
        Vec3 feet = body.getPosition(c.partial);
        float bh = body.getBbHeight(), bw = body.getBbWidth(), by = yawOf(body, c.partial);
        float shut = snap(t / 6), gone = 1 - smooth(6, 10, t);
        hull(feet, by, bw, bh, a.seed() + 11, s -> {
            float late = clamp(shut * 1.4F - s.fy() * .4F, 0, 1);
            if (c.solid()) scale(c, s, s.hinge(), s.lean() + 1.6F * (1 - late), 0, gone, face(s), 1);
        });
        seamRing(c, feet.add(0, bh * easeOut(t / 6), 0), UP, bw * .62F + .1F, gone);
    }

    // ------------------------------------------------------------------
    // Feral Hand
    // ------------------------------------------------------------------

    /**
     * One strike: a sleeve of plates shoots out of the hand in {@link ShapeshiftGeometry#FERAL_REACHED} ticks and ends
     * in the beast's part (scale 1 talons, 2 a horn, 3 a jaw), which strikes, holds a beat and draws back in.
     */
    static void feral(Canvas c, Active a, float t, Entity body) {
        int kind = Math.round(a.scale()) - 1;
        boolean first = body != null && insideOf(body);
        Vec3 from = body instanceof Player p ? hand(c, p) : a.origin();
        Vec3 to = a.target();
        Vec3 dir = to.subtract(from);
        double full = dir.length();
        if (full < .2) return;
        dir = dir.normalize();
        float reached = ShapeshiftGeometry.FERAL_REACHED;
        float reach = easeOut(t / reached) * (1 - smooth(8, 14, t));
        double length = full * reach;
        float thin = first ? .6F : 1;
        Vec3 camera = c.camera();
        double clear = first ? .3 : .6;
        // The next strike's arm takes this one's place; this one's mark on the foe still finishes.
        boolean replaced = SetPieceClient.superseded(a, Piece.SHIFT_FERAL, c.level.getGameTime());
        if (length > .05 && !replaced) {
            int rings = Math.max(2, (int) (length / .14));
            for (int i = 0; i <= rings; i++) {
                float u = i / (float) rings;
                Vec3 centre = from.add(dir.scale(length * u));
                if (centre.distanceTo(camera) < clear) continue;
                float flared = 1 - smooth(0, .45F, (float) ((1 - u) * length));
                around(centre, dir.scale(-1), lerp(u, .15F, .11F) * thin, 6, i * .52F, .2F * thin, a.seed() + i, s -> {
                    if (c.solid()) scale(c, s, s.hinge(), .3F + 1.3F * flared, 0, 1, face(s), 1);
                    else if (c.glow() && flared > .5F && detail()) c.glow(s.hinge(), .05F, BRASS, .3F * flared);
                });
            }
            Vec3 tip = from.add(dir.scale(length));
            if (tip.distanceTo(camera) >= clear) switch (kind) {
                case FeralHand.CLAW -> talons(c, tip, dir, t, thin);
                case FeralHand.HORN -> horn(c, tip, dir, t, thin);
                default -> jaw(c, tip, dir, t, thin);
            }
        }
        // The answer where it lands, and the beast's own mark on the struck face.
        float age = t - reached;
        if (age < 0) return;
        answer(c, to, dir.scale(-1), age, kind == FeralHand.HORN ? 1.3F : 1, a.seed() + 31);
        if (kind == FeralHand.CLAW) rake(c, to, dir, age);
        if (kind == FeralHand.JAW) bite(c, to, dir, age, a.seed());
    }

    /** Three brass talons, splayed as the arm reaches and swept across as they rake. */
    private static void talons(Canvas c, Vec3 tip, Vec3 dir, float t, float thin) {
        if (!c.solid()) return;
        Vec3[] b = basis(dir);
        float sweep = smooth(1, 4, t);
        for (int k = -1; k <= 1; k++) {
            Vec3 side = b[0].scale(k * .1 * thin);
            Vec3 bend = b[1].scale(lerp(sweep, .2F, -.25F) * thin);
            c.shard(tip.add(side), tip.add(dir.scale(.38 * thin)).add(side.scale(1.6)).add(bend), .035F * thin, 4, k, BRASS, 1);
        }
    }

    /** A curved horn of brass shards, thick at the root and bending up to a point. */
    private static void horn(Canvas c, Vec3 tip, Vec3 dir, float t, float thin) {
        if (!c.solid()) return;
        Vec3 up = basis(dir)[1];
        int n = 5;
        Vec3 prev = tip;
        for (int i = 1; i <= n; i++) {
            float u = i / (float) n;
            Vec3 next = tip.add(dir.scale(.55 * u * thin)).add(up.scale(.22 * u * u * thin));
            c.shard(prev, next, lerp(u, .1F, .03F) * thin, 5, i * .3F, i == n ? HIGHLIGHT : BRASS, 1);
            prev = next;
        }
    }

    /** Two rows of brass teeth above and below the tip, closing as the jaw bites. */
    private static void jaw(Canvas c, Vec3 tip, Vec3 dir, float t, float thin) {
        if (!c.solid()) return;
        Vec3[] b = basis(dir);
        float gap = lerp(smooth(1, 3, t), .26F, .04F) * thin;
        for (int row = -1; row <= 1; row += 2) {
            Vec3 lip = tip.add(b[1].scale(row * gap));
            for (int k = -2; k <= 1; k++) {
                Vec3 root = lip.add(b[0].scale((k + .5) * .08 * thin)).add(dir.scale(.12 * thin));
                c.shard(root, root.add(b[1].scale(-row * .12 * thin)).add(dir.scale(.04 * thin)), .025F * thin, 4, k, BRASS, 1);
            }
            c.shard(lip, lip.add(dir.scale(.3 * thin)), .05F * thin, 5, row, SLATE, 1);
        }
    }

    /** Three claw marks raked across the struck face, drawn in a stroke and fading. */
    private static void rake(Canvas c, Vec3 at, Vec3 dir, float age) {
        if (!c.glow()) return;
        Vec3 side = dir.cross(UP);
        side = side.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : side.normalize();
        Vec3 up = side.cross(dir).normalize();
        float head = easeOut(age / 3), tail = smooth(2, 8, age), alpha = 1 - smooth(6, 12, age);
        for (int k = -1; k <= 1; k++) {
            int n = 8;
            Vec3[] points = new Vec3[n];
            float[] al = new float[n];
            for (int i = 0; i < n; i++) {
                float u = lerp(i / (n - 1F), tail, head);
                points[i] = at.add(side.scale(-.5 + u)).add(up.scale(.4 - .8 * u + k * .17)).add(dir.scale(-.12));
                al[i] = alpha * sin(PI * i / (n - 1F));
            }
            layer(c, points, .09F, SLATE, al, .3F);
            layer(c, points, .03F, BRASS, al, .9F);
            layer(c, points, .01F, HIGHLIGHT, al, 1);
        }
    }

    /** The jaw's hold: a band of plates clamped round the bitten point, for as long as it holds. */
    private static void bite(Canvas c, Vec3 at, Vec3 dir, float age, int seed) {
        float hold = 1 - smooth(ShapeshiftGeometry.FERAL_HOLD * .5F, 14, age);
        if (hold <= .01F) return;
        float clamp = snap(age / 3);
        around(at, dir.scale(-1), .32F - .1F * clamp, 8, 0, .16F, seed + 3, s -> {
            if (c.solid()) scale(c, s, s.hinge(), HALF_PI - .3F * clamp, 0, hold, face(s), 1);
        });
    }

    // ------------------------------------------------------------------
    // Pecking Order
    // ------------------------------------------------------------------

    /**
     * A thin ring of light tightens round the creature (the plan) while the plates fly from the hand along bowed arcs
     * with hot tails, each landing on its own spot of the body as the server changes it. Landing on a creature, each
     * leaves a bright seam and the whole answers with a flash and a ring; on a player or a boss they bounce off.
     */
    static void peck(Canvas c, Active a, float t, Entity body) {
        float flight = ShapeshiftGeometry.PECK_FLIGHT;
        boolean changes = Math.round(a.scale()) == PeckingOrder.CHANGED;
        Vec3 feet = body != null ? body.getPosition(c.partial) : a.target().add(0, -.5, 0);
        float w = body != null ? body.getBbWidth() : .6F, h = body != null ? body.getBbHeight() : 1;
        float yaw = body != null ? yawOf(body, c.partial) : 0;
        Vec3 middle = feet.add(0, h * .5, 0);
        Entity caster = c.level.getEntity(a.seed());
        Vec3 from = caster instanceof Player p ? hand(c, p) : a.origin();
        Vec3 dir = middle.subtract(from);
        if (dir.lengthSqr() < 1.0E-4) return;
        dir = dir.normalize();
        Vec3 bow = dir.cross(UP);
        bow = bow.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : bow.normalize();
        Vec3 camera = c.camera();
        boolean inside = body != null && insideOf(body);

        // The plan: a ring tightening round the body as the plates close in.
        if (c.glow() && !inside && t < flight + 2) {
            float k = clamp(t / flight, 0, 1);
            c.ring(middle, UP, lerp(k, w * .9F + .45F, w * .55F + .08F), .018F, 0, TWO_PI, SHEEN, .45F * (1 - smooth(flight, flight + 2, t)));
        }
        Vec3 forward = horizontal(yaw), side = new Vec3(cos(yaw), 0, sin(yaw));
        int n = minimal() ? 5 : ShapeshiftGeometry.PECK_PLATES;
        for (int i = 0; i < n; i++) {
            float th = (i + hash(a.seed(), i) * .6F) * TWO_PI / n, fy = .15F + .7F * hash(a.seed() + 1, i);
            Vec3 out = side.scale(cos(th)).add(forward.scale(sin(th)));
            Vec3 spot = feet.add(out.scale(w * .55 + .04)).add(0, h * fy, 0);
            float depart = i * 1.4F / n, u = clamp((t - depart) / (flight - depart), 0, 1);
            float swing = (hash(a.seed() + 2, i) - .5F) * 2;
            if (u < 1 && u > 0) {
                Vec3 head = arc(from, spot, bow, swing, u);
                if (head.distanceTo(camera) > .25) {
                    Vec3 travel = head.subtract(arc(from, spot, bow, swing, Math.max(0, u - .08F)));
                    loose(c, head, travel.lengthSqr() < 1.0E-6 ? dir : travel.normalize(), t * .9F, .9F, .16F, a.seed(), i);
                    if (c.glow()) {
                        int m = 6;
                        Vec3[] tail = new Vec3[m];
                        float[] al = new float[m];
                        for (int j = 0; j < m; j++) {
                            float v = j / (m - 1F);
                            tail[j] = arc(from, spot, bow, swing, Math.max(0, u - .3F * (1 - v)));
                            al[j] = v * clamp((float) tail[j].distanceTo(camera) / 1.2F - .2F, 0, 1);
                        }
                        layer(c, tail, .07F, SLATE, al, .3F);
                        layer(c, tail, .025F, BRASS, al, .85F);
                        layer(c, tail, .009F, HIGHLIGHT, al, 1);
                    }
                }
            }
            float age = t - flight;
            if (age < 0 || inside && spot.distanceTo(camera) < 1.2) continue;
            if (changes) {
                // A bright seam where each plate snaps on; the morph shell itself is drawn by MorphClient.
                if (c.glow() && age < 6) c.glow(spot, .1F, BRASS, .7F * (1 - age / 6));
            } else {
                // Thrown back off a body the plates could not take.
                Vec3 off = out.add(0, .5, 0).normalize();
                Vec3 chip = spot.add(off.scale(.14 * age)).add(0, -.014 * age * age, 0);
                loose(c, chip, off, age * .6F * (i % 2 == 0 ? 1 : -1), 1 - smooth(6, 12, age), .16F, a.seed(), i);
            }
        }
        float age = t - flight;
        if (age >= 0 && !inside) {
            if (c.glow()) {
                float k = (changes ? 1 : .6F) * (1 - smooth(0, 6, age));
                c.glow(middle, (.6F + h * .5F) * k, BRASS, .55F * k);
                c.glow(middle, .22F * k, HIGHLIGHT, k);
            }
            seamRing(c, changes ? feet.add(0, .05, 0) : middle, changes ? UP : dir.scale(-1),
                    w * .6F + .2F + 1.1F * easeOut(age / 8), 1 - smooth(4, 12, age));
        }
    }

    /** A point {@code u} of the way along a plate's flight: bowed to one side and lifted, landing square on its spot. */
    private static Vec3 arc(Vec3 from, Vec3 to, Vec3 bow, float swing, float u) {
        float lift = sin(PI * u);
        double span = from.distanceTo(to);
        return from.lerp(to, easeOut(u) * .35F + u * .65F).add(bow.scale(swing * lift * Math.min(1.2, span * .18)))
                .add(0, lift * Math.min(.9, span * .12), 0);
    }
}

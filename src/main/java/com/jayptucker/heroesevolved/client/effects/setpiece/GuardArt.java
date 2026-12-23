package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.ClientGifted;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.gifted.GuardGeometry;
import com.jayptucker.heroesevolved.mimicry.MimicColors;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.clock;
import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.easeOut;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.hash;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.smooth;

/**
 * What a gifted mob stands behind ({@code gifted/Guards}): real matter, in its own power's hand, never a sign for "blocked".
 * Three walls that stand up out of the ground between it and whoever struck it (ice, a slab of the ground there, plates of
 * Matter snapping together), and four things that close all round it (a field of force, water, a skin of radiation, scales).
 * What is left of it shows on it: pieces go missing as it is worn down. A blow on it knocks chips off where it landed, and the
 * last one brings it all down.
 *
 * <p>Sizes and times are the server's ({@link GuardGeometry}). Each power's colours are its own art's.</p>
 */
final class GuardArt {
    /** What it is made of. */
    private enum Stuff { ICE, EARTH, MATTER, FORCE, WATER, RADIATION, SCALES }

    private GuardArt() {}

    static void draw(Canvas c, Active a, float t) {
        String power = MimicColors.power((int) a.scale());
        if (power == null || t < 0) return;
        Stuff stuff = switch (power) {
            case "cryokinesis" -> Stuff.ICE;
            case "phasing" -> Stuff.EARTH;
            case "matter_assembly" -> Stuff.MATTER;
            case "hydrokinesis" -> Stuff.WATER;
            case "induced_radioactivity" -> Stuff.RADIATION;
            case "shapeshifting" -> Stuff.SCALES;
            default -> Stuff.FORCE;
        };
        Block of = BuiltInRegistries.BLOCK.byId(a.seed() >> 8);
        BlockState ground = of.defaultBlockState();
        switch (a.piece()) {
            case GUARD_UP -> up(c, a, t, stuff, ground);
            case GUARD_HIT -> hit(c, a, t, stuff, ground);
            case GUARD_BROKEN -> broken(c, a, t, stuff, ground);
            default -> { }
        }
    }

    private static boolean wall(Stuff s) { return s.ordinal() <= Stuff.MATTER.ordinal(); }

    private static void up(Canvas c, Active a, float t, Stuff stuff, BlockState ground) {
        int life = a.seed() & 255;
        Entity body = a.bound(c);
        ClientGifted.State state = ClientGifted.get(body);
        // Broken, or let go of: whatever comes down is another piece's.
        if (t > life || t > 4 && (state == null || !state.guarded())) return;
        float left = state == null || !state.guarded() ? 1 : state.wardLeft(), stands = 1 - smooth(life - GuardGeometry.SINKS, life, t);
        if (wall(stuff)) {
            for (int i = 0; i < PARTS; i++) {
                float in = Math.abs(i % ACROSS - (ACROSS - 1) / 2F) / ACROSS, k = back(Mth.clamp((t - in * 3) / GuardGeometry.RISES, 0, 1)) * stands;
                if (k > .02F) part(c, stuff, a.origin(), a.facing(), i, k, hash(i, 71) > left + .12F, t, ground);
            }
            if (stuff == Stuff.ICE) Radiance.lamp(c, a.origin().add(a.facing().scale(.8)).add(0, .6, 0), 2.6F, CryoArt.ICE, .25F * stands, false, .5F, 3);
            return;
        }
        if (body instanceof LivingEntity living) shield(c, stuff, living, t, Math.min(1, t / GuardGeometry.RISES) * stands, left);
    }
    /** Past its height for a moment, then down onto it: it is thrown up, not raised. */
    private static float back(float x) { float y = x - 1; return 1 + 2.4F * y * y * y + 1.4F * y * y; }

    // ------------------------------------------------------------------ walls

    private static final int ACROSS = 6, ROWS = 3, PARTS = ACROSS * ROWS;

    /**
     * One part of a wall, {@code k} of the way up. {@code gone}: knocked off already. The wall is {@link #ACROSS} wide; ice and
     * earth grow in columns out of the ground, Matter in rows of plates.
     */
    private static void part(Canvas c, Stuff stuff, Vec3 foot, Vec3 faces, int i, float k, boolean gone, float t, BlockState ground) {
        Vec3 along = new Vec3(-faces.z, 0, faces.x);
        int col = i % ACROSS, row = i / ACROSS;
        double wide = GuardGeometry.WALL_HALF * 2 / ACROSS, x = (col + .5) * wide - GuardGeometry.WALL_HALF;
        float yaw = (float) Math.atan2(faces.x, faces.z), h = hash(i, 5), h2 = hash(i, 9);
        switch (stuff) {
            case ICE -> {
                // Three to a column: a tall one, and two that lean out of its foot.
                double high = GuardGeometry.WALL_HIGH * (row == 0 ? .78 + .22 * h : row == 1 ? .4 + .2 * h : .22 + .16 * h) * (gone ? .45 : 1) * (1 - .12 * Math.abs(x)), lean = row == 0 ? .06 : row == 1 ? .3 : .5;
                Vec3 base = foot.add(along.scale(x + (h2 - .5) * .22)).add(faces.scale(row == 0 ? (h - .5) * .1 : row == 1 ? .16 : -.18)).add(0, -.12, 0);
                Vec3 tip = base.add(along.scale((h - .5) * .5 * lean * 3)).add(faces.scale((row == 2 ? -1 : 1) * lean * high * .5)).add(0, high * k, 0);
                float r = (row == 0 ? .34F : .22F) * (.85F + .3F * h2);
                if (c.solid()) c.shard(base, tip, r * .8F, 6, h * 6, row == 0 ? CryoArt.GLACIER : CryoArt.ICE, 1);
                CryoArt.crystal(c, base, tip, r, 6, h * 6, .9F);
            }
            case EARTH -> {
                if (gone && row > 0) return;
                double cell = GuardGeometry.WALL_HIGH / ROWS, y = (row + .5) * cell - (1 - k) * GuardGeometry.WALL_HIGH;
                if (y < -cell * .5) return;
                Vec3 at = foot.add(along.scale(x + (h2 - .5) * .06)).add(faces.scale((h - .5) * .16)).add(0, y, 0);
                float s = 1 + .1F * h2;
                c.block(ground, at, (float) wide * .5F * s, (float) cell * .52F * s, (float) GuardGeometry.WALL_THICK * (.9F + .5F * h), yaw, (h - .5F) * .1F, (h2 - .5F) * .09F);
            }
            default -> {
                // Where it is going to be, first; then the plate itself, from its hand.
                double cell = GuardGeometry.WALL_HIGH / ROWS;
                Vec3 at = foot.add(along.scale(x)).add(0, (row + .5) * cell, 0);
                float lands = 2 + row * 1.6F + col * .5F, in = Mth.clamp((t - lands + 3) / 3, 0, 1), sheen = 1 - smooth(lands, lands + 9, t);
                float w = (float) wide * .47F, hh = (float) cell * .47F;
                if (gone) return;
                if (in < 1) {
                    if (c.glow()) outline(c, at, along, w, hh, AssemblyArt.SEAM, .5F * (1 - in));
                    Vec3 from = foot.subtract(faces.scale(GuardGeometry.WALL_OUT)).add(0, 1.2, 0);
                    if (in > 0 && c.solid()) c.box(from.lerp(at, easeOut(in)), w * .5F, hh * .5F, .05F, yaw + (1 - in) * 4, (1 - in) * 3, 0, AssemblyArt.PLATE, 1);
                    return;
                }
                float down = Math.min(1, k + .001F);
                if (c.solid()) {
                    c.box(at, w * down, hh * down, .07F, yaw, 0, 0, AssemblyArt.PLATE, 1);
                    c.box(at.add(faces.scale(.06)), w * .62F * down, hh * .62F * down, .05F, yaw, 0, 0, AssemblyArt.HEAD, 1);
                }
                if (c.glow()) outline(c, at.add(faces.scale(.08)), along, w, hh, AssemblyArt.SEAM, (.12F + .85F * sheen) * down);
            }
        }
    }
    private static void outline(Canvas c, Vec3 at, Vec3 along, float w, float h, float[] tint, float a) {
        Vec3 r = along.scale(w), u = new Vec3(0, h, 0);
        Vec3[] p = {at.subtract(r).subtract(u), at.add(r).subtract(u), at.add(r).add(u), at.subtract(r).add(u), at.subtract(r).subtract(u)};
        c.ribbon(p, .03F, tint, a, a);
    }

    // ------------------------------------------------------------------ what closes round it

    private static void shield(Canvas c, Stuff stuff, LivingEntity body, float t, float k, float left) {
        Vec3 feet = body.getPosition(c.partial), at = GuardGeometry.shieldAt(feet, body.getBbHeight());
        float r = (float) GuardGeometry.shieldRadius(body.getBbHeight()), time = clock(c), grown = easeOut(k);
        switch (stuff) {
            case FORCE -> ForceArt.cage(c, at, r * (.6F + .4F * grown), time * .02F, Canvas.UP, k * (.45F + .55F * left), 1 - smooth(0, 8, t), ForceArt.EDGE);
            case WATER -> {
                // A skin of water running round it, thinner as it is worn down, with foam where the streams cross.
                if (c.soft()) {
                    c.shell(at, r * grown, r * grown, r * grown, Mth.PI, HydroArt.TEAL, k * (.2F + .24F * left), .3F, (theta, phi) -> .62F + .38F * Mth.sin(theta * 5 - time * .35F + 3 * Mth.sin(phi * 3 + time * .1F)), time * .06F);
                    c.shell(at, r * 1.03F * grown, r * 1.03F * grown, r * 1.03F * grown, Mth.PI, HydroArt.SEA, k * .2F * left, .12F, (theta, phi) -> .5F + .5F * Mth.sin(theta * 3 + phi * 7 + time * .2F), -time * .05F);
                }
                int streams = Math.max(1, Math.round(6 * left));
                for (int i = 0; i < streams; i++) stream(c, at, r * 1.02F * grown, i, time, k);
            }
            case RADIATION -> {
                float beat = .8F + .2F * Mth.sin(time * .5F);
                Radiance.glow(c, at, r * 1.35F * grown, RadiationArt.TOXIC, k * .34F * beat * (.4F + .6F * left), .1F, .8F, body.getId() % 9);
                Radiance.lamp(c, at, r * 3.2F, RadiationArt.TOXIC, .6F * k * beat, true, 0, 2);
                if (c.soft()) c.shell(at, r * grown, r * grown, r * grown, Mth.PI, RadiationArt.TOXIC_DEEP, k * .3F * left, .08F, (theta, phi) -> {
                    float cell = Mth.sin(theta * 4 + time * .09F) * Mth.sin(phi * 5 - time * .13F) + .5F * Mth.sin(theta * 9 - phi * 6 + time * .2F);
                    return Mth.clamp(.35F + .65F * cell, 0, 1);
                }, 0);
                // Sparks of it, thrown off and falling back.
                if (c.glow()) for (int i = 0; i < 14; i++) {
                    float life = (time * .05F + hash(i, 3)) % 1, turn = hash(i, 4 + (int) (time * .05F + hash(i, 3))) * Mth.TWO_PI, up = hash(i, 6) * 2 - 1, flat = Mth.sqrt(1 - up * up);
                    Vec3 out = new Vec3(Mth.cos(turn) * flat, up, Mth.sin(turn) * flat), p = at.add(out.scale(r * (1 + .35 * Math.sin(life * Math.PI))));
                    c.line(p, p.add(out.scale(.14)), .035F, i % 3 == 0 ? RadiationArt.WHITE_HOT : RadiationArt.TOXIC, k * (1 - life), 0);
                }
            }
            default -> {
                // Scales, from the feet up, flat and shut; the ones that are worn off are gone.
                float yaw = Mth.rotLerp(c.partial, body.yBodyRotO, body.yBodyRot) * Mth.DEG_TO_RAD;
                ShapeArt.hull(feet, yaw, body.getBbWidth() + .16F, body.getBbHeight() + .06F, body.getId(), 1.5F, s -> {
                    float shuts = Mth.clamp((k * 1.5F - s.fy()) * 3, 0, 1);
                    if (shuts <= 0 || s.hash() > left + .15F) return;
                    if (c.solid()) ShapeArt.scale(c, s, s.hinge(), s.lean() * .5F + (1 - easeOut(shuts)) * 1.4F, 0, 1, ShapeArt.face(s), 1);
                    else if (c.glow() && t < 14 && Math.abs(s.fy() * 12 - t) < 1.2F && (s.col() & 1) == 0) c.glow(s.hinge().add(s.out().scale(.05)), .09F, ShapeArt.BRASS, .6F);
                });
            }
        }
    }
    /** One stream of water round a ball of it, on a tilted path of its own. */
    private static void stream(Canvas c, Vec3 at, float r, int i, float time, float k) {
        Vec3 axis = new Vec3(hash(i, 1) - .5, .7, hash(i, 2) - .5).normalize();
        Vec3[] b = AuroraShapes.across(axis), p = new Vec3[14];
        float[] w = new float[14], al = new float[14];
        double high = (hash(i, 3) - .5) * 1.3 * r, round = Math.sqrt(Math.max(.05, r * r - high * high));
        for (int j = 0; j < p.length; j++) {
            float u = j / (p.length - 1F);
            p[j] = AuroraShapes.on(at.add(axis.scale(high + .08 * Math.sin(u * 9 + time * .3))), b, i * 1.9F + time * (.16F + .05F * hash(i, 7)) + u * 1.9F, (float) round);
            w[j] = .13F * Mth.sin(u * Mth.PI) + .02F;
            al[j] = k * .8F * u;
        }
        if (c.soft()) c.ribbon(p, w, HydroArt.SHALLOW, al);
        for (int j = 0; j < p.length; j++) w[j] *= .3F;
        if (c.glow()) c.ribbon(p, w, HydroArt.FOAM, al);
    }

    // ------------------------------------------------------------------ struck, and down

    /** A blow on it, at the origin; the target is the way the chips fly. */
    private static void hit(Canvas c, Active a, float t, Stuff stuff, BlockState ground) {
        float life = a.piece().ticks, f = 1 - smooth(life * .4F, life, t);
        Vec3 out = a.target().subtract(a.origin()).normalize();
        for (int i = 0; i < 9; i++) {
            Vec3 way = out.scale(.6 + hash(i, 21)).add((hash(i, 22) - .5) * 1.5, hash(i, 23) * .9, (hash(i, 24) - .5) * 1.5);
            chip(c, stuff, a.origin().add(way.scale(t * .11)).add(0, -.02 * t * t * (floats(stuff) ? .15 : 1), 0), .07F + .06F * hash(i, 25), t, i, f, ground);
        }
        float flash = 1 - smooth(0, 5, t);
        Radiance.glow(c, a.origin(), .5F + .1F * t, tint(stuff), .7F * flash, .5F, .7F, a.seed() % 7);
        if (stuff == Stuff.FORCE) ForceArt.lens(c, a.origin(), out, .35F + .09F * t, .1F, t * .1F, .8F * f, flash);
    }
    /** The last of it, coming down: every part that was left, away from whoever broke it. */
    private static void broken(Canvas c, Active a, float t, Stuff stuff, BlockState ground) {
        float life = a.piece().ticks, f = 1 - smooth(life * .55F, life, t);
        Vec3 faces = a.facing(), along = new Vec3(-faces.z, 0, faces.x);
        Entity body = a.bound(c);
        double high = body == null ? 2 : body.getBbHeight(), r = GuardGeometry.shieldRadius(high);
        int n = 34;
        for (int i = 0; i < n; i++) {
            Vec3 from, way;
            if (wall(stuff)) {
                from = a.origin().add(along.scale((hash(i, 31) * 2 - 1) * GuardGeometry.WALL_HALF)).add(0, hash(i, 32) * GuardGeometry.WALL_HIGH, 0);
                way = faces.scale(-.5 - .9 * hash(i, 33)).add(along.scale((hash(i, 34) - .5) * 1.1)).add(0, .5 + .6 * hash(i, 35), 0);
            } else {
                double turn = hash(i, 31) * Math.PI * 2, up = hash(i, 32) * 2 - 1, flat = Math.sqrt(1 - up * up);
                way = new Vec3(Math.cos(turn) * flat, up, Math.sin(turn) * flat);
                from = GuardGeometry.shieldAt(a.origin(), high).add(way.scale(stuff == Stuff.SCALES ? r * .6 : r));
                way = way.scale(.7 + .5 * hash(i, 33)).add(0, .3, 0);
            }
            Vec3 at = from.add(way.scale(easeOut(Math.min(1, t / 22)) * 2.1)).add(0, -.012 * t * t * (floats(stuff) ? .1 : 1), 0);
            if (at.y < a.origin().y + .05) at = new Vec3(at.x, a.origin().y + .05, at.z);
            chip(c, stuff, at, (wall(stuff) ? .17F : .11F) + .14F * hash(i, 36), at.y <= a.origin().y + .06 ? 20 + i : t, i, f, ground);
        }
        float flash = 1 - smooth(0, 7, t);
        Vec3 mid = wall(stuff) ? a.origin().add(0, 1.2, 0) : GuardGeometry.shieldAt(a.origin(), high);
        Radiance.glow(c, mid, 1.5F + .2F * t, tint(stuff), .6F * flash, .4F, .8F, 4);
        Radiance.lamp(c, mid, 5, tint(stuff), .9F * flash, true, 0, 1);
    }
    private static boolean floats(Stuff s) { return s == Stuff.FORCE || s == Stuff.RADIATION; }
    private static float[] tint(Stuff s) {
        return switch (s) {
            case ICE -> CryoArt.ICE;
            case EARTH -> DUST;
            case MATTER -> AssemblyArt.SEAM;
            case WATER -> HydroArt.SHALLOW;
            case RADIATION -> RadiationArt.TOXIC;
            case SCALES -> ShapeArt.BRASS;
            case FORCE -> ForceArt.EDGE;
        };
    }
    private static final float[] DUST = Canvas.rgb(0xB79E7C);

    /** One loose bit of it, tumbling. */
    private static void chip(Canvas c, Stuff stuff, Vec3 at, float size, float t, int i, float a, BlockState ground) {
        float turn = t * (.2F + .3F * hash(i, 41)) + i, tip = t * (.15F + .3F * hash(i, 42));
        if (a <= .02F) return;
        switch (stuff) {
            case ICE -> {
                Vec3 way = new Vec3(Mth.sin(turn), Mth.cos(tip), Mth.cos(turn)).scale(size * 1.7);
                if (c.solid()) c.shard(at.subtract(way), at.add(way), size * .6F * a, 5, turn, i % 2 == 0 ? CryoArt.ICE : CryoArt.GLACIER, 1);
            }
            case EARTH -> c.block(ground, at, size * a, size * .8F * a, size * .7F * a, turn, tip, 0);
            case MATTER -> {
                if (c.solid()) c.box(at, size * a, size * .8F * a, size * .2F * a, turn, tip, 0, i % 3 == 0 ? AssemblyArt.HEAD : AssemblyArt.PLATE, 1);
                if (c.glow() && t < 10) c.glow(at, size, AssemblyArt.SEAM, .4F * a);
            }
            case SCALES -> { if (c.solid()) c.box(at, size * .8F * a, size * a, size * .12F * a, turn, tip, tip * .6F, i % 4 == 0 ? ShapeArt.BRASS : ShapeArt.SLATE, 1); }
            case WATER -> {
                Vec3 way = new Vec3(0, size * (1 + .06 * t), 0);
                if (c.soft()) c.shard(at.subtract(way), at.add(way), size * .55F * a, 5, turn, HydroArt.SHALLOW, .75F * a);
                if (c.glow()) c.glow(at, size * .7F, HydroArt.FOAM, .4F * a);
            }
            case RADIATION -> { if (c.glow()) { Vec3 way = new Vec3(Mth.sin(turn), .4, Mth.cos(turn)).scale(size * 1.6); c.line(at, at.add(way), size * .4F, i % 3 == 0 ? RadiationArt.WHITE_HOT : RadiationArt.TOXIC, a, 0); } }
            case FORCE -> {
                Vec3 way = new Vec3(Mth.sin(turn), Mth.cos(tip), Mth.cos(turn)).scale(size * 1.5);
                if (c.soft()) c.shard(at.subtract(way), at.add(way), size * .7F, 3, turn, ForceArt.EDGE, .5F * a);
                if (c.glow()) c.line(at.subtract(way), at.add(way), .02F, ForceArt.EDGE, .8F * a, .3F * a);
            }
        }
    }
}

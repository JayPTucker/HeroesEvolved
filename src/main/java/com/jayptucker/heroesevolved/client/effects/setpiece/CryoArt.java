package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.combat.PowerCombos;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.client.effects.intro.CloudMesh;
import com.jayptucker.heroesevolved.cryo.CryoBlastGeometry;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import com.jayptucker.heroesevolved.cryo.FrostConstructBlock;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static net.minecraft.util.Mth.*;

/**
 * Cryokinesis, drawn in one place with one palette: <b>cold made visible</b>. Frost creeps over what it touches in a
 * front of rime and feathered veins, ice grows in faceted shards, mist rolls off both palms, and the only warm colour is
 * heat being drawn out (Last Warmth, a siphoned reactor, Absolute Zero). Solid ice that stands in the world keeps the
 * ice block's own texture ({@code CryoSkillVisuals}, {@code CryoMeshVisuals}, {@code FrozenVisuals}), so a construct
 * and a placed ice block match; everything else is here.
 *
 * <p>Palette: {@code 2E5470} deep (the shadow side of ice, cracks and seams, soft pass), {@code 5AA8E8} glacier (halo,
 * body of cold light), {@code A6D8EE} ice, {@code DDF1F8} rime (frost, mist, lit faces), {@code F6FCFF} core (glints),
 * and {@code FF9A3C}/{@code FFE0A0} warmth.</p>
 */
final class CryoArt {
    static final float[] DEEP = Canvas.rgb(0x2E5470), GLACIER = Canvas.rgb(0x5AA8E8), ICE = Canvas.rgb(0xA6D8EE),
            RIME = Canvas.rgb(0xDDF1F8), CORE = Canvas.rgb(0xF6FCFF), WARM = Canvas.rgb(0xFF9A3C), WARM_CORE = Canvas.rgb(0xFFE0A0);
    /** The cloud shading runs from this to rime. */
    private static final float[] SHADOW = Canvas.mix(DEEP, ICE, .55F);
    private static final float[] MIST = RIME, WHITE = CORE, HEAT = WARM;
    private static final Vec3 UP = new Vec3(0, 1, 0);

    private CryoArt() {}

    static void draw(Canvas c, Active a, float t) {
        if (c.solid()) return;
        if (a.piece() == Piece.CRYO_TERRAIN_FROST) {
            if (c.soft()) terrainFrost(c, a, t);
            return;
        }
        if (a.piece() == Piece.CRYO_QUENCH) {
            quench(c, a, t);
            return;
        }
        var mc = Minecraft.getInstance();
        boolean minimal = mc.options.particles().get() == ParticleStatus.MINIMAL;
        Player player = a.bound(c) instanceof Player caster ? caster : null;
        Vec3 end = a.target();
        float now = c.tick() % 2400 + c.tickPartial();
        boolean cast = a.piece() == Piece.CRYO_CAST;
        float alpha = cast ? Canvas.fade(t, a.piece().ticks, 2, 6)
                : .76F * (1 - Canvas.smooth(2, a.piece().ticks, t)) * Canvas.smooth(0, 2, t);
        boolean siphon = !cast && a.scale() > 1.5F;
        if (alpha < .01F || c.glow() && !siphon) return;
        Vec3 right = player == null ? Vec3.ZERO : Vec3.directionFromRotation(0, player.getViewYRot(c.partial) + 90);
        Vec3 aim = player == null ? end.subtract(a.origin()).normalize() : player.getViewVector(c.partial);
        boolean firstPerson = player != null && player == mc.player && mc.options.getCameraType().isFirstPerson();
        float flight = cast ? (float) Math.clamp(a.origin().distanceTo(end) / 3, 2, 6) : 0;
        float front = cast ? Canvas.smooth(0, flight, t) : 1;
        float tail = cast ? Canvas.smooth(6, a.piece().ticks, t) : 0;
        for (int side = -1; side <= 1; side += 2) {
            Vec3 start = a.origin().add(aim.scale(.6)).add(0, -.2, 0);
            if (firstPerson) start = player.getEyePosition(c.partial).add(aim.scale(.61))
                    .add(right.scale(side * .40)).subtract(right.cross(aim).scale(.33));
            else if (player != null) {
                Vec3 shoulder = CryoBlastGeometry.shoulder(player, c.partial, side);
                start = cast ? shoulder.add(end.subtract(shoulder).normalize().scale(CryoBlastGeometry.ARM_REACH))
                        : CryoBlastGeometry.palm(player, c.partial, side);
            }
            Vec3 lead = start.lerp(end, front);
            Vec3 trail = start.lerp(end, tail);
            if (trail.distanceToSqr(lead) > (cast ? .04 : .12))
                stream(c, trail, lead, side, now, alpha, minimal, siphon, a.entity(), cast ? a.scale() : 1);
        }
        if (c.soft() && !minimal && (cast ? t >= flight : a.scale() >= 1)) {
            float spread = cast ? a.scale() : 1;
            float impact = cast ? Canvas.smooth(flight, flight + 2, t) : 1;
            Vec3 landing = cast ? end : end.subtract(aim.scale(.15));
            c.cloud(landing, .44F * spread, .37F * spread, .44F * spread, 2, now * .19F,
                    (cast ? .42F : .28F) * alpha * impact, frost(c));
        }
    }

    private static void terrainFrost(Canvas c, Active a, float age) {
        BlockPos pos = BlockPos.containing(a.origin());
        if (!c.level.hasChunkAt(pos)) return;
        var state = c.level.getBlockState(pos);
        if (state.isAir()) return;
        Vec3 normal = a.target().subtract(a.origin()).normalize();
        Vec3 right = Math.abs(normal.y) > .5 ? new Vec3(1, 0, 0) : normal.cross(UP);
        Vec3 up = normal.cross(right);
        Vec3 center = a.origin().add(normal.scale(.504));
        if (normal.y > .5 && (state.is(Blocks.WATER) || state.is(Blocks.LAVA))) {
            double height = state.getFluidState().getHeight(c.level, pos);
            center = center.add(0, height - 1, 0);
        }

        // The rime starts as a small star and spreads until, just before the block turns, it frosts the whole face.
        float growth = Math.max(0, a.scale() - .12F * (1 - Canvas.smooth(0, 5, age)));
        float alpha = (0.4F + .45F * growth) * (1 - Canvas.smooth(58, a.piece().ticks, age));
        float radius = .74F * (float) Math.sqrt(growth);
        int seed = Long.hashCode(pos.asLong());
        boolean minimal = Minecraft.getInstance().options.particles().get() == ParticleStatus.MINIMAL;
        float rim = alpha * (.38F + .4F * growth);
        for (int i = 0; i < 8; i++) {
            Vec3 left = frostEdge(center, right, up, radius, seed, i);
            Vec3 edge = frostEdge(center, right, up, radius, seed, (i + 1) % 8);
            float[] tint = Canvas.mix(ICE, MIST, Canvas.hash(seed, i + 8));
            c.tri(center, left, edge, tint, alpha, rim, rim);
        }
        if (minimal || growth < .12F) return;
        // Frost feathers: white veins from the impact, each with barbs swept back toward it.
        for (int i = 0; i < 6; i++) {
            double angle = i * Math.PI / 3 + (Canvas.hash(seed, i + 32) - .5) * .7;
            double reach = radius * (.75 + .3 * Canvas.hash(seed, i + 40));
            Vec3 tip = frostPoint(center, right, up, Math.cos(angle) * reach, Math.sin(angle) * reach);
            c.line(center, tip, .014F, WHITE, alpha * .7F, alpha * .15F);
            for (int b = 1; b <= 3; b++) {
                double along = reach * b / 4, barb = reach * (.22 - .04 * b);
                for (int side = -1; side <= 1; side += 2) {
                    double branch = angle + side * .75;
                    Vec3 root = frostPoint(center, right, up, Math.cos(angle) * along, Math.sin(angle) * along);
                    Vec3 end = frostPoint(center, right, up, Math.cos(angle) * along + Math.cos(branch) * barb,
                            Math.sin(angle) * along + Math.sin(branch) * barb);
                    c.line(root, end, .009F, WHITE, alpha * .5F, alpha * .08F);
                }
            }
        }
    }

    private static Vec3 frostEdge(Vec3 center, Vec3 right, Vec3 up, float radius, int seed, int i) {
        double angle = i * Math.PI / 4 + (Canvas.hash(seed, i) - .5) * .35;
        double reach = radius * (.8 + Canvas.hash(seed, i + 16) * .57);
        return frostPoint(center, right, up, Math.cos(angle) * reach, Math.sin(angle) * reach);
    }

    /** A point on the struck face, kept inside it. */
    private static Vec3 frostPoint(Vec3 center, Vec3 right, Vec3 up, double x, double y) {
        return center.add(right.scale(Math.clamp(x, -.489, .489))).add(up.scale(Math.clamp(y, -.489, .489)));
    }

    private static void stream(Canvas c, Vec3 start, Vec3 end, int side, float now, float alpha,
                               boolean minimal, boolean siphon, int seed, float width) {
        Vec3 path = end.subtract(start), axis = path.normalize();
        Vec3 right = axis.cross(Math.abs(axis.y) > .95 ? new Vec3(0, 0, 1) : UP).normalize();
        Vec3 up = right.cross(axis);
        if (c.soft()) {
            var shade = frost(c);
            int billows = minimal ? 4 : 8;
            for (int i = 0; i < billows; i++) {
                float u = (now * .0875F + (i + (side > 0 ? .5F : 0)) / billows) % 1;
                float spin = i * 2.39996F + side * now * .31F;
                float spread = (.07F + u * .42F) * width;
                Vec3 at = start.lerp(end, u).add(right.scale(Mth.cos(spin) * spread))
                        .add(up.scale(Mth.sin(spin) * spread * .78F)).add(0, -.16F * u * u, 0);
                float radius = (.12F + u * .48F) * (.78F + .44F * Canvas.hash(seed, i)) * width;
                float fade = Canvas.smooth(0, .09F, u) * (1 - Canvas.smooth(.82F, 1, u));
                float stretch = (float) Math.min(.53, path.length() * .06);
                c.cloud(at, radius + stretch * (float) Math.abs(axis.x), radius * .83F + stretch * (float) Math.abs(axis.y),
                        radius + stretch * (float) Math.abs(axis.z), i, spin, .32F * alpha * fade * clearance(c, at), shade);
            }
            int flakes = minimal ? 5 : 16;
            for (int i = 0; i < flakes; i++) {
                float u = (now * .1675F + (i + Canvas.hash(seed, i + 50)) / flakes) % 1;
                float angle = i * 2.39996F + side * now * .24F;
                float spread = (.09F + u * .62F) * Canvas.hash(seed, i + 23) * width;
                Vec3 drift = right.scale(Mth.cos(angle)).add(up.scale(Mth.sin(angle)));
                Vec3 at = start.lerp(end, u).add(drift.scale(spread)).add(0, -.21F * u * u, 0);
                Vec3 tip = at.add(axis.scale(.07F + .14F * Canvas.hash(seed, i + 104)))
                        .add(drift.scale(.06F + Mth.sin(now * .9F + i) * .09F));
                float fade = Canvas.smooth(0, .06F, u) * (1 - Canvas.smooth(.88F, 1, u));
                c.shard(at, tip, .021F + .041F * Canvas.hash(seed, i + 112), 4, angle + now * .46F,
                        i % 3 == 0 ? ICE : WHITE, alpha * fade * clearance(c, at));
            }
        }
        if (c.glow() && siphon) {
            int embers = minimal ? 2 : 5;
            for (int i = 0; i < embers; i++) {
                float u = (now * .0825F + (i + Canvas.hash(seed, i + 80)) / embers + side * .075F + 1) % 1;
                float flare = Mth.sin(u * Mth.PI);
                float angle = now * .34F + i * 2.39996F;
                Vec3 at = end.lerp(start, u).add(right.scale(.28F * flare * Mth.cos(angle)))
                        .add(up.scale(.32F * flare * Mth.sin(angle)));
                c.glow(at, .088F, HEAT, .68F * flare * alpha * clearance(c, at));
            }
        }
    }

    private static CloudMesh.Shade frost(Canvas c) {
        float daylight = c.daylight;
        return (nx, ny, nz, bump, x, y, z, rgb) -> {
            float light = Mth.clamp(.56F + daylight * .2F + ny * .21F + bump * .7F, .22F, 1);
            for (int i = 0; i < rgb.length; i++) rgb[i] = Mth.lerp(light, SHADOW[i], MIST[i]);
        };
    }

    private static float clearance(Canvas c, Vec3 at) {
        return Canvas.smooth(.28F, .9F, (float) at.distanceTo(c.camera()));
    }

    private static void quench(Canvas c, Active a, float t) {
        float age = t / a.piece().ticks;
        float alpha = Canvas.smooth(0, 2, t) * (1 - Canvas.smooth(.3F, 1, age));
        Vec3 center = a.bound(c) instanceof Player target
                ? target.getPosition(c.partial).add(0, target.getBbHeight() * .5, 0) : a.origin();
        float size = a.scale(), radius = size * (.17F + .66F * Canvas.smooth(0, .5F, age));
        if (c.soft()) {
            c.cloud(center.add(0, age * .4, 0), radius, radius * .7F, radius, 3, age,
                    .51F * alpha, frost(c));
            int count = Minecraft.getInstance().options.particles().get() == ParticleStatus.MINIMAL ? 4 : 9;
            for (int i = 0; i < count; i++) {
                double angle = (i + Canvas.hash(a.seed(), i) * .5) * Math.PI * 2 / count;
                Vec3 base = center.add(Math.cos(angle) * radius, age * .47 - .26, Math.sin(angle) * radius);
                Vec3 tip = base.add(Math.cos(angle) * .13, size * (.16 + Canvas.hash(a.seed(), i + count) * .34),
                        Math.sin(angle) * .13);
                c.shard(base, tip, size * .062F, 4, (float) angle, i % 3 == 0 ? ICE : WHITE, alpha);
            }
        }
    }

    // ------------------------------------------------------------------ frost constructs

    /** One frost-construct cell: faceted faces lit by the sun, a crest on walls, icicles under decks. */
    static void cell(Canvas c, BlockPos pos, FrostConstructBlock.Form form) {
        double low = form.bottom, high = form.top;
        var below = CryoConstructArt.form(pos.below());
        var above = CryoConstructArt.form(pos.above());
        Vec3 root = Vec3.atLowerCornerOf(pos);
        if (high < 1 || above == null || above.bottom > 0) {
            face(c, root.add(0, high, 0), new Vec3(1, 0, 0), new Vec3(0, 0, 1), Direction.UP, pos);
            if (c.solid() && (form == FrostConstructBlock.Form.WALL || form == FrostConstructBlock.Form.CROWN))
                crest(c, root.add(0, high, 0), Long.hashCode(pos.asLong()));
        }
        if (low > 0 || below == null || below.top < 1)
            face(c, root.add(0, low, 0), new Vec3(1, 0, 0), new Vec3(0, 0, 1), Direction.DOWN, pos);
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            var neighbor = CryoConstructArt.form(pos.relative(dir));
            if (neighbor == null || high <= neighbor.bottom || low >= neighbor.top) {
                side(c, pos, root, dir, low, high);
                if (c.solid() && neighbor == null && (form == FrostConstructBlock.Form.DECK || form == FrostConstructBlock.Form.LOW)
                        && (low > 0 || below == null && c.level.getBlockState(pos.below()).isAir()))
                    icicle(c, root.add(.5, low, .5), dir, Long.hashCode(pos.asLong()));
            }
            else if (neighbor.bottom > low) side(c, pos, root, dir, low, neighbor.bottom);
            else if (neighbor.top < high) side(c, pos, root, dir, neighbor.top, high);
        }
    }

    private static void crest(Canvas c, Vec3 root, int seed) {
        for (int i = 0; i < 3; i++) {
            double x = .26 + .51 * Canvas.hash(seed, 4*i);
            double z = .24 + .53 * Canvas.hash(seed, 4*i+1);
            Vec3 at = root.add(x, -.11, z);
            Vec3 tip = at.add((x-.5)*.68, .36 + .42 * Canvas.hash(seed, 4*i+2), (z-.5)*.61);
            c.shard(at, tip, .12F + .10F * Canvas.hash(seed, 4*i+3), 5, i*2.4F, i == 0 ? RIME : ICE, 1);
        }
    }

    private static void icicle(Canvas c, Vec3 center, Direction side, int seed) {
        int variant = seed ^ side.ordinal() * 997;
        if (Canvas.hash(variant, 0) < .28F) return;
        Vec3 normal = Vec3.atLowerCornerOf(side.getNormal());
        Vec3 along = new Vec3(-normal.z, 0, normal.x);
        Vec3 root = center.add(normal.scale(.32)).add(along.scale(Canvas.hash(variant, 1) * .49 - .245)).add(0, .16, 0);
        Vec3 tip = root.add(normal.scale(.05)).add(along.scale(.14)).add(0, -.33 - .38 * Canvas.hash(variant, 2), 0);
        c.shard(root, tip, .15F + .08F * Canvas.hash(variant, 3), 5, Canvas.hash(variant, 4) * 5, ICE, 1);
    }

    private static void side(Canvas c, BlockPos pos, Vec3 root, Direction dir, double low, double high) {
        var along = dir.getAxis() == Direction.Axis.X ? new Vec3(0, 0, 1) : new Vec3(1, 0, 0);
        face(c, root.add(Math.max(0, dir.getStepX()), low, Math.max(0, dir.getStepZ())), along,
                new Vec3(0, high - low, 0), dir, pos);
    }

    private static void face(Canvas c, Vec3 root, Vec3 u, Vec3 v, Direction dir, BlockPos pos) {
        int seed = Long.hashCode(pos.asLong()) ^ dir.ordinal() * 293;
        Vec3 inward = Vec3.atLowerCornerOf(dir.getNormal()).scale(-.065);
        Vec3 center = root.add(u.scale(.24 + Canvas.hash(seed, 0) * .52))
                .add(v.scale(.23 + Canvas.hash(seed, 1) * .54)).add(inward);
        Vec3[] rim = {root, root.add(u.scale(.5)), root.add(u), root.add(u).add(v.scale(.5)),
                root.add(u).add(v), root.add(v).add(u.scale(.5)), root.add(v), root.add(v.scale(.5))};
        float daylight = .53F + c.daylight * .47F;
        float light = switch (dir) {
            case UP -> .93F;
            case DOWN -> .18F;
            case EAST, SOUTH -> .58F;
            default -> .46F;
        };
        if (c.solid()) {
            for (int i = 0; i < rim.length; i++) {
                float tint = (light + Canvas.hash(seed, i + 2) * .24F) * daylight;
                float[] color = Canvas.mix(DEEP, dir == Direction.UP ? RIME : ICE, Math.min(1, tint));
                c.tri(rim[i], rim[(i + 1) % rim.length], center, color, 1, 1, 1);
            }
            return;
        }
        // Pale seams catch light inside the facets, with no outline between adjoining cells.
        Vec3 forward = inward.scale(-1.08);
        Vec3 vein = center.add(forward);
        int edge = (int) (Canvas.hash(seed, 24) * 7);
        c.line(vein, vein.lerp(rim[edge].add(forward), .84), .022F, RIME, .64F * daylight, .12F);
        c.line(vein, vein.lerp(rim[(edge + 3) % rim.length].add(forward), .59), .013F, RIME, .48F * daylight, .06F);
    }

    // ------------------------------------------------------------------ Glacier Ride

    /**
     * One tick of Glacier Ride's carve ({@code cryo/CryoRideService}): two grooves where the blades ran, white as they are
     * cut and settling to a pale line, a faint polished band between them, and (ride pieces only, scale over 1.01, 1.05 +
     * momentum) the plan of the ribbon running out ahead, gone as the ice arrives; at speed a rooster tail of ice off the
     * blades, and at full glide the cold cutting the air in front of the shins. The Ice Skater's glide (scale 1) gets the
     * grooves only.
     */
    private static void ride(Canvas c, Vec3 o, Vec3 to, Vec3 path, float size, float t, int seed) {
        if (path.horizontalDistanceSqr() < 1e-4) return;
        boolean ride = size > 1.01F;
        float life = 26, alpha = fade(t, life, .5F, 14), glide = ride ? Mth.clamp(size - 1.05F, 0, 1) : 0;
        Vec3 flat = new Vec3(path.x, 0, path.z).normalize(), side = new Vec3(-flat.z, 0, flat.x);
        float hot = 1 - smooth(0, 6, t);
        for (int s = -1; s <= 1; s += 2) {
            Vec3 a0 = o.add(side.scale(s * .16)).add(0, .02, 0), a1 = to.add(side.scale(s * .16)).add(0, .02, 0);
            frostLine(c, a0, a1, .014F + .012F * glide + .01F * hot, alpha, alpha);
        }
        if (c.soft()) c.line(o.add(0, .015, 0), to.add(0, .015, 0), .28F + .1F * glide, ICE, alpha * .16F, alpha * .16F);
        if (!ride) return;
        float plan = (1 - smooth(0, 4, t)) * alpha;
        if (plan > .02F && c.glow()) {
            Vec3 lead = to.add(0, .04, 0), tip = lead.add(flat.scale(1.4 + path.horizontalDistance() * 2.2));
            c.line(lead, tip, .012F, RIME, plan * .8F, 0);
            for (int s = -1; s <= 1; s += 2)
                c.line(lead.add(side.scale(s * .5)), tip.add(side.scale(s * .5)), .008F, GLACIER, plan * .4F, 0);
        }
        if (glide > .2F && seed % 3 == 0)
            chips(c, o.add(0, .05, 0), flat.reverse().add(0, .7, 0), .4F + glide, t, alpha * glide, seed);
        if (glide > .55F && t < 5 && c.glow()) {
            float k = (glide - .55F) / .45F * (1 - t / 5);
            Vec3 nose = to.add(flat.scale(.45)).add(0, .35, 0);
            for (int s = -1; s <= 1; s += 2)
                frostLine(c, nose, nose.add(flat.scale(-.7)).add(side.scale(s * .55)).add(0, -.25, 0), .012F, k * .8F, 0);
        }
    }

    /**
     * A leap (origin the take-off, target the landing, scale the arc's height): the ribbon flicks up under the skates in a
     * fan of crystal blades that break off, the arc's plan is dotted out ahead, and a frost ring at the landing closes as
     * the rider falls to it: the landing is telegraphed.
     */
    private static void rideLeap(Canvas c, Vec3 o, Vec3 to, Vec3 path, float size, float t, int seed) {
        float life = 28, alpha = fade(t, life, .5F, 8), apex = Math.max(.5F, size);
        Vec3 flatPath = new Vec3(path.x, 0, path.z);
        Vec3 dir = flatPath.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : flatPath.normalize(), side = new Vec3(-dir.z, 0, dir.x);
        float flick = smooth(0, 3, t) * (1 - smooth(6, 14, t));
        if (flick > .02F) for (int i = 0; i < 5; i++) {
            float u = (i - 2) / 2F;
            Vec3 base = o.add(side.scale(u * .35)).add(dir.scale(-.2));
            Vec3 tip = base.add(dir.scale(.5 + .25 * hash(seed, i))).add(0, .55 * flick + .2, 0).add(side.scale(u * .15));
            crystal(c, base, base.lerp(tip, flick), .11F, 5, i * 1.3F, alpha);
        }
        if (t > 6) chips(c, o.add(0, .3, 0), dir.reverse().add(0, .8, 0), 1, t - 6, alpha, seed);
        float plan = alpha * (1 - smooth(4, 18, t));
        if (plan > .02F && c.glow()) for (int i = 1; i < 16; i++) {
            float u = i / 16F;
            c.glow(o.lerp(to, u).add(0, 4 * apex * u * (1 - u), 0), .05F, RIME, plan * .7F);
        }
        float close = smooth(2, 18, t), last = 1 - smooth(20, 26, t);
        hexRing(c, to.add(0, .05, 0), UP, 1.6F - .9F * close, .025F, t * .03F, alpha * (.4F + .6F * close) * last);
        feather(c, to.add(0, .03, 0), UP, .9F, close, alpha * .5F * last, seed);
    }

    /** A landing (scale 1 + momentum; under 1, the kick-off at the start of a ride): rings of frost and feathers running out over the ice. */
    private static void rideLand(Canvas c, Vec3 o, float size, float t, int seed) {
        float life = 22, alpha = fade(t, life, .5F, 10), power = Mth.clamp(size, .4F, 2), grow = smooth(0, 7, t);
        hexRing(c, o.add(0, .05, 0), UP, (.4F + 1.8F * grow) * power, .035F, seed * .1F, alpha * (1 - smooth(4, 16, t)));
        hexRing(c, o.add(0, .05, 0), UP, (.3F + 1.0F * grow) * power, .02F, seed * .1F + .5F, alpha * .7F * (1 - smooth(6, 18, t)));
        feather(c, o.add(0, .03, 0), UP, 1.4F * power, grow, alpha * .8F, seed);
        if (size >= 1) chips(c, o.add(0, .15, 0), UP, power, t, alpha, seed);
        if (c.glow()) c.glow(o.add(0, .1, 0), .6F * power * (1 - smooth(0, 5, t)), CORE, alpha * .6F);
    }

    /**
     * The launch on letting go at speed (scale the speed): the end of the ribbon curls up in front of the skates into a
     * lip of crystal blades that holds a moment and shatters, a ring of frost hangs where the rider left the ice, and a
     * streak runs on the way they went.
     */
    private static void rideLaunch(Canvas c, Vec3 o, Vec3 path, float size, float t, int seed) {
        float life = 26, alpha = fade(t, life, .5F, 10);
        Vec3 dir = path.horizontalDistanceSqr() < 1e-4 ? new Vec3(0, 0, 1) : new Vec3(path.x, 0, path.z).normalize();
        Vec3 side = new Vec3(-dir.z, 0, dir.x);
        float curl = smooth(0, 3, t), gone = smooth(8, 14, t);
        if (gone < 1) for (int i = 0; i < 4; i++) {
            float k = i / 3F;
            Vec3 base = o.add(dir.scale(-.3 + .35 * i)).add(0, .2 * k * k, 0);
            Vec3 tip = base.add(dir.scale(.3)).add(0, .35 + .5 * k, 0);
            for (int s = -1; s <= 1; s += 2) {
                Vec3 off = side.scale(s * .3);
                crystal(c, base.add(off), base.add(off).lerp(tip.add(off), curl), .12F, 5, i + s, alpha * (1 - gone));
            }
        }
        if (t >= 8) chips(c, o.add(dir.scale(.4)).add(0, .5, 0), dir.add(0, .6, 0), 1.4F, t - 8, alpha, seed);
        hexRing(c, o.add(dir.scale(.6)).add(0, 1, 0), dir, .5F + 1.2F * smooth(0, 10, t), .03F, seed * .1F,
                alpha * (1 - smooth(6, 20, t)));
        frostLine(c, o.add(0, .1, 0), o.add(dir.scale(2.5 + size * 2)).add(0, 1.2, 0), .02F, alpha * (1 - smooth(0, 8, t)), 0);
    }

    // ------------------------------------------------------------------ the Ice Skater

    /** The Ice Skater's strip: frost laid flat on the ground, glittering as it lingers. */
    static void strip(Canvas c, Vec3 from, Vec3 to, float t, int life, int seed) {
        Vec3 path = to.subtract(from);
        double length = path.length();
        if (length < .3) return;
        Vec3 dir = path.scale(1 / length), right = new Vec3(-dir.z, 0, dir.x);
        float laid = smooth(0, 5, t), melt = smooth(life - 20, life, t), k = smooth(0, 1.5F, t) * (1 - melt);
        int n = 10;
        if (c.soft()) {
            Vec3[] spine = new Vec3[n];
            float[] w = new float[n], a = new float[n];
            for (int i = 0; i < n; i++) {
                float u = laid * i / (n - 1F);
                spine[i] = from.add(dir.scale(length * u)).add(0, .035, 0);
                // As it melts, it breaks into patches.
                float patch = .6F + .4F * sin(i * 2.3F + seed);
                w[i] = .5F * (1 - melt * (1 - patch));
                a[i] = k * (.45F + .15F * patch) * (1 - smooth(.7F, 1, (float) i / (n - 1)) * .5F);
            }
            c.ribbon(spine, w, ICE, a);
            for (int s : new int[]{-1, 1}) {
                Vec3[] edge = new Vec3[n];
                for (int i = 0; i < n; i++) edge[i] = spine[i].add(right.scale(s * w[i] * .9));
                c.ribbon(edge, .03F, GLACIER, k * .5F, k * .5F);
            }
        }
        if (c.glow() && !minimal()) {
            float clock = (c.tick() % 2400 + c.tickPartial());
            for (int i = 0; i < 9; i++) {
                float u = hash(seed, i), twinkle = .5F + .5F * sin(clock * .5F + i * 2.7F);
                Vec3 at = from.add(dir.scale(length * u * laid)).add(right.scale((hash(seed, i + 9) - .5F) * .7F)).add(0, .05, 0);
                c.glow(at, .07F + .05F * twinkle, RIME, k * twinkle * .8F);
            }
        }
    }

    // ------------------------------------------------------------------
    // Puppeteer (Telekinesis): the unseen hand, seen
    // ------------------------------------------------------------------


    private static boolean minimal() { return Minecraft.getInstance().options.particles().get() == ParticleStatus.MINIMAL; }

    // ------------------------------------------------------------------ frost primitives (one shape language)

    /** A cold line in three layers: a glacier halo, an ice body, a white core. */
    static void frostLine(Canvas c, Vec3 a, Vec3 b, float width, float from, float to) {
        if (!c.glow() || from < .01F && to < .01F) return;
        c.line(a, b, width * 2.6F, GLACIER, from * .3F, to * .3F);
        c.line(a, b, width, ICE, from * .8F, to * .8F);
        c.line(a, b, width * .35F, CORE, from, to);
    }

    /** Ice's own ring: a hexagon of cold light on a plane, a dark seam under it at noon. */
    static void hexRing(Canvas c, Vec3 at, Vec3 normal, float radius, float width, float spin, float alpha) {
        if (alpha < .01F || radius <= .02F) return;
        Vec3 n = normal.lengthSqr() < 1e-5 ? UP : normal.normalize();
        Vec3 u = (Math.abs(n.y) > .9 ? new Vec3(1, 0, 0) : UP).cross(n).normalize(), v = n.cross(u).normalize();
        for (int i = 0; i < 6; i++) {
            float a0 = spin + i * TWO_PI / 6, a1 = spin + (i + 1) * TWO_PI / 6;
            Vec3 p0 = at.add(u.scale(Math.cos(a0) * radius)).add(v.scale(Math.sin(a0) * radius));
            Vec3 p1 = at.add(u.scale(Math.cos(a1) * radius)).add(v.scale(Math.sin(a1) * radius));
            if (c.soft()) c.line(p0, p1, width * 2.2F, DEEP, alpha * .25F, alpha * .25F);
            frostLine(c, p0, p1, width, alpha, alpha);
            if (c.glow()) c.glow(p0, width * 3.5F, CORE, alpha * .5F);
        }
    }

    /** Frost feathers on a plane: veins growing out from {@code at} with barbs swept back, as on a cold window. */
    static void feather(Canvas c, Vec3 at, Vec3 normal, float radius, float grow, float alpha, int seed) {
        if (alpha < .01F || grow <= 0) return;
        Vec3 n = normal.lengthSqr() < 1e-5 ? UP : normal.normalize();
        Vec3 u = (Math.abs(n.y) > .9 ? new Vec3(1, 0, 0) : UP).cross(n).normalize(), v = n.cross(u).normalize();
        int veins = minimal() ? 4 : 6;
        for (int i = 0; i < veins; i++) {
            double angle = i * TWO_PI / veins + (hash(seed, i) - .5) * .6;
            double reach = radius * grow * (.7 + .4 * hash(seed, i + 9));
            Vec3 dir = u.scale(Math.cos(angle)).add(v.scale(Math.sin(angle)));
            Vec3 tip = at.add(dir.scale(reach));
            if (c.soft()) c.line(at, tip, .05F, DEEP, alpha * .3F, alpha * .05F);
            frostLine(c, at, tip, .016F, alpha * .9F, alpha * .1F);
            for (int b = 1; b <= 3; b++) {
                double along = reach * b / 4, barb = reach * (.24 - .05 * b);
                for (int s = -1; s <= 1; s += 2) {
                    double branch = angle + s * .8;
                    Vec3 root = at.add(dir.scale(along));
                    Vec3 end = root.add(u.scale(Math.cos(branch) * barb)).add(v.scale(Math.sin(branch) * barb));
                    if (c.glow()) c.line(root, end, .01F, RIME, alpha * .55F, alpha * .05F);
                }
            }
        }
    }

    /** Chips of ice thrown off a point along {@code dir} and falling as {@code t} runs; glints in the glow pass. */
    static void chips(Canvas c, Vec3 at, Vec3 dir, float size, float t, float alpha, int seed) {
        if (alpha < .01F || t > 16) return;
        Vec3 n = dir.lengthSqr() < 1e-5 ? UP : dir.normalize();
        Vec3 u = (Math.abs(n.y) > .9 ? new Vec3(1, 0, 0) : UP).cross(n).normalize(), v = n.cross(u).normalize();
        int count = minimal() ? 4 : 9;
        for (int i = 0; i < count; i++) {
            double ang = hash(seed, i + 70) * TWO_PI, speed = (.1 + .14 * hash(seed, i + 80)) * (.7 + size * .3);
            Vec3 out = n.scale(.6).add(u.scale(Math.cos(ang) * .8)).add(v.scale(Math.sin(ang) * .8)).normalize();
            Vec3 p = at.add(out.scale(speed * t)).add(0, -.025 * t * t, 0);
            float chip = (.05F + .06F * hash(seed, i + 90)) * Math.max(.6F, size * .5F);
            Vec3 tip = p.add(out.scale(chip * 2.2));
            // Clear ice, not stone: a translucent body, a bright edge and a glint.
            if (c.soft()) c.shard(p, tip, chip, 4, t * .5F + i, i % 3 == 0 ? RIME : ICE, alpha * .55F);
            if (c.glow()) { c.line(p, tip, chip * .25F, CORE, alpha * .6F, alpha * .2F); c.glow(p, chip * 1.4F, CORE, alpha * .35F * (1 - t / 16)); }
        }
    }

    /** Snow falling (and drifting round) in a column, deterministic so every viewer sees the same. */
    static void snowfall(Canvas c, Vec3 centre, float radius, float height, float swirl, float alpha, int seed) {
        if (!c.glow() || alpha < .01F) return;
        float now = c.tick() % 24000 + c.tickPartial();
        int flakes = minimal() ? 10 : 30;
        for (int i = 0; i < flakes; i++) {
            float fall = (now * (.02F + .02F * hash(seed, i)) + hash(seed, i + 40)) % 1;
            double a = i * 2.39996 + now * swirl, r = Math.sqrt((i + .5) / flakes) * radius;
            Vec3 p = centre.add(Math.cos(a) * r, height * (1 - fall), Math.sin(a) * r);
            c.glow(p, .045F + .03F * hash(seed, i + 7), i % 4 == 0 ? ICE : CORE, alpha * .8F * Mth.sin(fall * PI));
        }
    }

    // ------------------------------------------------------------------ the older short effects, as shapes

    /** What a {@code CRYO_*} effect draws now (the kind's ordinal is in the seed's high bits). */
    static void fx(Canvas c, Active a, float t) {
        var kinds = com.jayptucker.heroesevolved.network.AbilityEffectPayload.Kind.values();
        int ordinal = a.seed() >>> 16, seed = a.seed() & 0xFFFF;
        if (ordinal >= kinds.length) return;
        Vec3 o = a.origin(), to = a.target(), path = to.subtract(o);
        float size = a.scale();
        switch (kinds[ordinal]) {
            case CRYO_BOLT -> {
                float life = 16, alpha = fade(t, life, .5F, 8), reach = smooth(0, 2, t);
                Vec3 dir = path.lengthSqr() < 1e-4 ? UP : path.normalize();
                frostLine(c, o, o.lerp(to, reach), .05F, alpha, alpha);
                int rings = Math.clamp((int) (path.length() / 3), 1, 8);
                for (int i = 1; i <= rings; i++) {
                    float k = smooth(i * .25F, i * .25F + 6, t);
                    if (k > 0 && k < 1) hexRing(c, o.lerp(to, i / (rings + 1F)), dir, .18F + .3F * k, .02F, i * .4F, alpha * (1 - k));
                }
                if (t >= 2) { feather(c, to, dir.reverse(), .8F, smooth(2, 8, t), alpha, seed); chips(c, to, dir.reverse(), 1, t - 2, alpha, seed); }
            }
            case CRYO_CHILL -> {
                float life = 18, alpha = fade(t, life, 1, 8), h = (float) Math.clamp(path.y, .5, 6), r = Math.max(.4F, size * .6F);
                hexRing(c, o.add(0, .06, 0), UP, r * (.6F + .5F * smooth(0, 6, t)), .025F, seed * .01F, alpha * .8F);
                for (int k = 0; k < 2; k++) hexRing(c, o.add(0, h * smooth(k * 2, 10 + k * 2, t), 0), UP, r * .55F, .018F, k + t * .02F, alpha * .6F);
            }
            case CRYO_FREEZE -> {
                float life = 22, alpha = fade(t, life, 1, 8), h = (float) Math.clamp(path.y, .6, 8), r = Math.max(.45F, size * .5F);
                float creep = smooth(0, 10, t);
                for (int k = 0; k < 2; k++) {
                    double y = k == 0 ? h * .5 * creep : h * (1 - .5 * creep);
                    hexRing(c, o.add(0, y, 0), UP, r, .03F, k * .5F, alpha * (1 - smooth(10, 14, t)));
                }
                if (t >= 10) {
                    float seal = smooth(10, 13, t);
                    if (c.soft()) c.shell(o.add(0, h * .5, 0), r * 1.05F, h * .58F, r * 1.05F, PI, ICE, alpha * .3F * seal, .6F, Canvas.hexes(6, .12F, .4F), 0);
                    if (c.glow()) c.glow(o.add(0, h * .5, 0), r * 2 * (1 - smooth(10, 15, t)), CORE, alpha * (1 - smooth(10, 15, t)));
                }
            }
            case CRYO_SHATTER -> {
                float life = 24, alpha = fade(t, life, .5F, 10);
                Vec3 centre = o.lerp(to, .5);
                if (c.glow()) c.glow(centre, Math.max(1, size) * (1 - smooth(0, 4, t)), CORE, alpha);
                chips(c, centre, UP, Math.max(1.5F, size * 1.5F), t, alpha, seed);
                hexRing(c, o.add(0, .06, 0), UP, .3F + Math.max(1, size) * 2 * smooth(0, 10, t), .03F, seed * .01F, alpha * (1 - smooth(4, 14, t)));
                snowfall(c, centre.subtract(0, 1, 0), Math.max(.8F, size), 2.2F, .02F, alpha * smooth(4, 8, t), seed);
            }
            case CRYO_ICE_GROWTH, CRYO_SCULPT -> {
                float life = 18, alpha = fade(t, life, 1, 8);
                hexRing(c, o.add(0, .05, 0), UP, .4F + .7F * smooth(0, 6, t), .025F, seed * .01F, alpha * .8F);
                feather(c, o.add(0, .04, 0), UP, 1.1F, smooth(0, 8, t), alpha * .8F, seed);
            }
            case CRYO_PRISON -> {
                float life = 14, alpha = fade(t, life, 2, 2), h = (float) Math.clamp(path.y, .6, 6), grown = Math.clamp(size, 0, 1);
                hexRing(c, o.add(0, .05, 0), UP, .7F, .03F, seed * .01F, alpha);
                for (int k = 0; k < 3; k++) if (k / 3F <= grown) hexRing(c, o.add(0, h * (.2 + .3 * k) * grown, 0), UP, .55F, .02F, k * .7F, alpha * .7F);
            }
            case CRYO_FRACTURE -> {
                float life = 24, alpha = fade(t, life, .5F, 10), r = Math.max(1, size);
                hexRing(c, o.add(0, .08, 0), UP, r * smooth(0, 8, t), .04F, 0, alpha * (1 - smooth(6, 16, t)));
                feather(c, o.add(0, .04, 0), UP, r, smooth(0, 6, t), alpha, seed);
                chips(c, o.add(0, .6, 0), UP, 1.5F, t, alpha, seed);
            }
            case CRYO_WHITEOUT -> {
                float life = 14, alpha = fade(t, life, 2, 2), r = Math.max(2, size);
                float spin = (c.tick() % 24000 + c.tickPartial()) * .006F;
                hexRing(c, o.add(0, .08, 0), UP, r, .05F, spin, alpha * .8F);
                feather(c, o.add(0, .05, 0), UP, r, 1, alpha * .45F, seed);
                snowfall(c, o, r, 5, .03F, alpha, 7);
            }
            case CRYO_BRANCH, CRYO_RIBBON, CRYO_LOOM, CRYO_CONSTELLATION -> {
                float life = 18, alpha = fade(t, life, 1, 8), grow = smooth(0, 6, t);
                if (path.lengthSqr() < 1e-4) return;
                Vec3 tip = o.lerp(to, grow), dir = path.normalize(), side = (Math.abs(dir.y) > .9 ? new Vec3(1, 0, 0) : UP).cross(dir).normalize();
                frostLine(c, o, tip, .02F, alpha, alpha * .6F);
                int forks = Math.clamp((int) (path.length() * 1.5 * grow), 1, 10);
                for (int i = 1; i <= forks; i++) {
                    Vec3 root = o.lerp(to, i / (forks + 1F) * grow);
                    Vec3 end = root.subtract(dir.scale(.18)).add(side.scale((i % 2 == 0 ? 1 : -1) * (.2 + .2 * hash(seed, i))));
                    if (c.glow()) c.line(root, end, .012F, RIME, alpha * .6F, alpha * .05F);
                }
            }
            case CRYO_RIDE -> ride(c, o, to, path, size, t, seed);
            case CRYO_RIDE_LEAP -> rideLeap(c, o, to, path, size, t, seed);
            case CRYO_RIDE_LAND -> rideLand(c, o, size, t, seed);
            case CRYO_RIDE_LAUNCH -> rideLaunch(c, o, path, size, t, seed);
            case CRYO_RIDE_RAM -> {
                // A flash where the blow landed, a ring on its plane and chips thrown on with it.
                float life = 18, alpha = fade(t, life, .5F, 8);
                Vec3 dir = path.lengthSqr() < 1e-4 ? UP : path.normalize();
                if (c.glow()) c.glow(o, .55F * (1 - smooth(0, 4, t)), CORE, alpha);
                hexRing(c, o, dir, .3F + 1.1F * smooth(0, 8, t), .03F, seed * .1F, alpha * (1 - smooth(4, 14, t)));
                feather(c, o, dir.reverse(), .7F, smooth(0, 4, t), alpha * .6F, seed);
                chips(c, o, dir.add(0, .4, 0), 1 + size * .1F, t, alpha, seed);
            }
            case CRYO_RIME_STREAM -> {
                float life = 8, alpha = fade(t, life, .5F, 4);
                if (path.lengthSqr() < 1e-4) return;
                Vec3 dir = path.normalize(), side = (Math.abs(dir.y) > .9 ? new Vec3(1, 0, 0) : UP).cross(dir).normalize(), up = side.cross(dir);
                Vec3 prev = o;
                for (int i = 1; i <= 10; i++) {
                    double u = i / 10.0, phase = (c.tick() % 24000 + c.tickPartial()) * .3 + u * 10;
                    Vec3 p = o.add(path.scale(u)).add(side.scale(Math.sin(phase) * .06 * u)).add(up.scale(Math.cos(phase) * .06 * u));
                    frostLine(c, prev, p, .018F, alpha, alpha);
                    prev = p;
                }
                feather(c, to, dir.reverse(), .5F, 1, alpha * .8F, seed);
            }
            case CRYO_BLIZZARD -> {
                float life = 22, alpha = fade(t, life, 3, 6), r = Math.max(2, size);
                snowfall(c, o, r, 7, .05F, alpha, seed);
                if (c.soft()) for (int k = 0; k < 3; k++)
                    c.ring(o.add(0, .6 + k * 1.6, 0), UP, r * (.5F + k * .15F), .35F, 0, TWO_PI, RIME, alpha * .12F);
            }
            case CRYO_AWAKEN_CHARGE, CRYO_AWAKEN_RELEASE -> {
                boolean release = kinds[ordinal] == com.jayptucker.heroesevolved.network.AbilityEffectPayload.Kind.CRYO_AWAKEN_RELEASE;
                float life = release ? 30 : 16, alpha = fade(t, life, 1, 8), r = Math.max(1, size);
                hexRing(c, o.add(0, .08, 0), UP, (release ? r * 2 : r) * smooth(0, life * .6F, t) + .4F, .04F, t * .02F, alpha);
                if (c.glow()) c.helix(o, release ? 4 : 2.5F, .4F, r * .9F, 2, t * .1F, .03F, RIME, alpha * .6F, 32);
                if (release) { chips(c, o.add(0, 1, 0), UP, 2, t, alpha, seed); snowfall(c, o, r * 1.5F, 4, .03F, alpha, seed); }
            }
            case CRYO_SNAP -> {
                float life = 14, alpha = fade(t, life, .5F, 8);
                hexRing(c, o.add(0, .04, 0), UP, Math.max(.4F, size) * smooth(0, 6, t) + .2F, .03F, 0, alpha * (1 - smooth(4, 12, t)));
            }
            case CRYO_LANCE_FORGE -> {
                float alpha = fade(t, 10, .5F, 5);
                if (c.glow()) c.glow(o.add(path.lengthSqr() > 1e-4 ? path.normalize().scale(.3) : Vec3.ZERO), .18F, CORE, alpha * .6F);
            }
            default -> { }
        }
    }

    // ------------------------------------------------------------------ Absolute Zero (the signature)

    /** Where a caster's palms are, in camera space for their own first-person view. */
    private static Vec3 palm(Canvas c, Player p, int side) {
        Minecraft mc = Minecraft.getInstance();
        if (p == mc.player && mc.options.getCameraType().isFirstPerson()) {
            Vec3 aim = p.getViewVector(c.partial), right = Vec3.directionFromRotation(0, p.getViewYRot(c.partial) + 90);
            return c.camera().add(aim.scale(.7)).add(right.scale(side * .42)).subtract(right.cross(aim).scale(.35));
        }
        return com.jayptucker.heroesevolved.cryo.CryoBlastGeometry.palm(p, c.partial, side);
    }

    /**
     * Absolute Zero round its caster: for the channel, hexagonal rims of frost close in over the ground toward them and
     * the cold gathers at the palms; on the release a white flash, a hexagonal frost wave races out to the reach with
     * feathered frost behind it, and snow hangs in the air.
     */
    static void zero(Canvas c, Active a, float t) {
        Entity e = a.bound(c);
        Vec3 feet = e != null ? e.getPosition(c.partial) : a.origin();
        float r = Math.max(2, a.scale()), life = a.piece().ticks, alpha = fade(t, life, 2, 12);
        int channel = com.jayptucker.heroesevolved.cryo.AbsoluteZero.CHANNEL;
        Vec3 ground = feet.add(0, .06, 0);
        if (t < channel + 1) {
            float k = smooth(0, channel, t);
            if (c.glow()) c.ring(ground, UP, r, .06F, 0, TWO_PI, GLACIER, alpha * .4F);
            for (int i = 0; i < 3; i++) {
                float u = ((t / channel) * 1.5F + i / 3F) % 1;
                hexRing(c, ground, UP, r * (1 - u) + .4F, .03F, i * .3F + t * .01F, alpha * u * .8F);
            }
            if (e instanceof Player p) for (int s = -1; s <= 1; s += 2) {
                Vec3 at = palm(c, p, s);
                if (c.glow()) { c.glow(at, .2F + .3F * k, ICE, alpha * .5F); c.glow(at, .08F + .1F * k, CORE, alpha); }
            }
            snowfall(c, feet, r * .6F, 3.5F, -.03F, alpha * k * .6F, a.seed());
        } else {
            float k = smooth(channel, channel + 10, t), after = t - channel;
            if (c.glow()) c.glow(feet.add(0, 1, 0), 2.5F * (1 - smooth(channel, channel + 4, t)), CORE, alpha);
            hexRing(c, ground, UP, .5F + r * k, .06F, 0, alpha * (1 - smooth(channel + 8, channel + 18, t)));
            feather(c, ground, UP, r, k, alpha * (1 - smooth(channel + 14, life, t)), a.seed());
            chips(c, feet.add(0, 1, 0), UP, 2.5F, after, alpha, a.seed());
            snowfall(c, feet, r, 4.5F, .01F, alpha * (1 - smooth(channel + 20, life, t)), a.seed() + 1);
        }
    }

    /**
     * One foe giving up its warmth: an ember leaves the chest and runs along a thread to the caster's nearer palm (the
     * only warm colour in the kit), and frost rims creep up from the feet and down from the crown as it goes.
     */
    static void ember(Canvas c, Active a, float t) {
        Entity foe = a.bound(c), owner = c.level.getEntity(a.seed());
        if (foe == null || !(owner instanceof Player p)) return;
        int channel = com.jayptucker.heroesevolved.cryo.AbsoluteZero.CHANNEL;
        float life = a.piece().ticks, alpha = fade(t, life, 2, 4), h = Math.max(.6F, a.scale());
        Vec3 feet = foe.getPosition(c.partial), chest = feet.add(0, h * .6, 0);
        Vec3 palm = palm(c, p, (int) Math.signum(hash(foe.getId(), 1) - .5F + 1e-3F));
        float creep = smooth(0, channel, t);
        float r = Math.max(.45F, foe.getBbWidth() * .7F);
        for (int k = 0; k < 2; k++) {
            double y = k == 0 ? h * (.05 + .45 * creep) : h * (.98 - .45 * creep);
            hexRing(c, feet.add(0, y, 0), UP, r, .02F, k * .5F + t * .02F, alpha * (.3F + .6F * creep) * (1 - smooth(channel, channel + 3, t)));
        }
        if (t < channel + 1 && c.glow()) {
            for (int i = 0; i < 3; i++) {
                float u = ((t * .06F) + i / 3F) % 1;
                Vec3 at = chest.lerp(palm, u).add(0, Mth.sin(u * PI) * .4, 0);
                c.glow(at, .34F, WARM, alpha * .55F * Mth.sin(u * PI));
                c.glow(at, .13F, WARM_CORE, alpha * Mth.sin(u * PI));
            }
            Vec3 mid = chest.lerp(palm, .5).add(0, .4, 0);
            c.line(chest, mid, .05F, WARM, alpha * .25F, alpha * .2F);
            c.line(mid, palm, .05F, WARM, alpha * .2F, alpha * .1F);
            c.line(chest, mid, .018F, RIME, alpha * .55F, alpha * .45F);
            c.line(mid, palm, .018F, RIME, alpha * .45F, alpha * .15F);
            c.glow(chest, .3F * (1 - creep), WARM, alpha * .6F * (1 - creep));
        }
    }

    // ------------------------------------------------------------------
    // The actives of December 2026 (cryo/FrostWheel, FloeStep, Permafrost)
    // ------------------------------------------------------------------

    /** Two directions across a plane facing {@code normal}, and the normal itself. */
    private static Vec3[] across(Vec3 normal) {
        Vec3 n = normal.lengthSqr() < 1e-5 ? UP : normal.normalize();
        Vec3 u = (Math.abs(n.y) > .9 ? new Vec3(1, 0, 0) : UP).cross(n).normalize();
        return new Vec3[]{u, n.cross(u).normalize(), n};
    }

    /** A corner of a hexagon on the plane {@code b} (from {@link #across}). */
    private static Vec3 corner(Vec3 at, Vec3[] b, float radius, float angle) {
        return at.add(b[0].scale(Math.cos(angle) * radius)).add(b[1].scale(Math.sin(angle) * radius));
    }

    /**
     * The wheel itself: a hexagon of clear ice with six spokes (a snowflake's), a bright rim and a tooth of ice raked
     * back at each corner, spinning about {@code normal}. Faint ghost rims trail the spin when it is fast.
     */
    private static void wheelBody(Canvas c, Vec3 at, Vec3 normal, float r, float spin, float blur, float alpha) {
        if (alpha < .01F) return;
        Vec3[] b = across(normal);
        Vec3[] k = new Vec3[6];
        for (int i = 0; i < 6; i++) k[i] = corner(at, b, r, spin + i * TWO_PI / 6);
        if (c.soft()) for (int i = 0; i < 6; i++) {
            c.tri(at, k[i], k[(i + 1) % 6], ICE, alpha * .3F, alpha * .55F, alpha * .55F);
            Vec3 radial = k[i].subtract(at).normalize(), tangent = b[2].cross(radial).normalize();
            c.shard(k[i], k[i].add(radial.scale(r * .22)).add(tangent.scale(r * .38)), r * .1F, 4, spin + i, RIME, alpha * .75F);
        }
        for (int i = 0; i < 6; i++) {
            frostLine(c, k[i], k[(i + 1) % 6], .022F, alpha, alpha);
            frostLine(c, at, k[i], .012F, alpha * .6F, alpha * .9F);
        }
        if (c.glow()) {
            c.glow(at, r * .45F, CORE, alpha * .6F);
            for (int g = 1; g <= 2 && blur > 0; g++) {
                float ghost = spin - g * .35F * blur;
                for (int i = 0; i < 6; i++)
                    c.line(corner(at, b, r, ghost + i * TWO_PI / 6), corner(at, b, r, ghost + (i + 1) * TWO_PI / 6), .02F, ICE,
                            alpha * .25F / g, alpha * .25F / g);
            }
        }
    }

    /** A wheel segment's end near the caster's hand is drawn on the hand they see (camera space in first person). */
    private static Vec3 atHand(Canvas c, Entity owner, Vec3 point) {
        if (!(owner instanceof Player p)) return point;
        Vec3 server = CryoBlastGeometry.palm(p, c.partial, 1);
        return point.distanceToSqr(server) < 1.8 * 1.8 ? palm(c, p, 1) : point;
    }

    /**
     * Frost Wheel forged on the palm ({@code CRYO_WHEEL_FORGE}, bound to the caster): the wheel's plan first, a thin
     * hexagon; then its six edges one at a time, each a chip of rime flying in to the hand on a curve with a bright tail
     * and snapping into place with a flash; a sheen round the rim just before the throw.
     */
    static void wheelForge(Canvas c, Active a, float t) {
        if (!(a.bound(c) instanceof Player p)) return;
        int forge = com.jayptucker.heroesevolved.cryo.FrostWheel.FORGE;
        float alpha = fade(t, forge + 2, 1, 1.5F) * (1 - smooth(forge, forge + 1, t));
        if (alpha < .01F) return;
        Minecraft mc = Minecraft.getInstance();
        boolean firstPerson = p == mc.player && mc.options.getCameraType().isFirstPerson();
        Vec3 hand = palm(c, p, 1), aim = p.getViewVector(c.partial);
        Vec3 normal = UP.add(aim.scale(-.45)).normalize();
        float r = firstPerson ? .2F : .34F, spin = t * .18F + hash(a.seed(), 1) * TWO_PI;
        Vec3[] b = across(normal);
        // The plan.
        hexRing(c, hand, normal, r, .008F, spin, alpha * .45F * smooth(0, 2, t));
        float sheen = smooth(forge - 2, forge, t);
        for (int i = 0; i < 6; i++) {
            float lands = 2 + i * 1.5F, k = smooth(lands - 1.5F, lands, t);
            Vec3 c0 = corner(hand, b, r, spin + i * TWO_PI / 6), c1 = corner(hand, b, r, spin + (i + 1) * TWO_PI / 6);
            if (k <= 0) continue;
            if (k < 1) {
                // A chip of rime curving in from beside the hand, its tail behind it.
                Vec3 from = hand.add(b[0].scale(Math.cos(i * 1.7) * r * 3)).add(b[1].scale(Math.sin(i * 1.7) * r * 3)).add(0, r * 1.4, 0);
                Vec3 mid = c0.lerp(c1, .5);
                float behind = Math.max(0, k - .25F);
                Vec3 now = from.lerp(mid, k).add(0, Mth.sin(k * PI) * r * .8, 0);
                Vec3 tail = from.lerp(mid, behind).add(0, Mth.sin(behind * PI) * r * .8, 0);
                if (c.glow()) { c.line(tail, now, .03F, GLACIER, 0, alpha * .6F); c.glow(now, .07F, CORE, alpha); }
                continue;
            }
            // Built: its edge and spoke, with a flash on the tick it snapped in.
            frostLine(c, c0, c1, .018F, alpha, alpha);
            frostLine(c, hand, c0, .01F, alpha * .5F, alpha * .8F);
            if (c.soft()) c.tri(hand, c0, c1, ICE, alpha * .25F, alpha * .45F, alpha * .45F);
            float seam = 1 - smooth(lands, lands + 2, t);
            if (seam > 0 && c.glow()) c.glow(c0.lerp(c1, .5), .16F, CORE, alpha * seam);
            if (sheen > 0 && sheen < 1 && c.glow()) {
                float along = sheen * 6 - i;
                if (along > 0 && along < 1) c.glow(c0.lerp(c1, along), .12F, CORE, alpha);
            }
        }
        if (c.glow()) c.glow(hand, r * .6F, ICE, alpha * .3F * smooth(0, forge, t));
    }

    /**
     * One tick of the thrown Frost Wheel ({@code CRYO_WHEEL}; its scale says which: out, home, caught, broken, a cut).
     * In flight the wheel crosses the segment in the tick and leaves a fading trail of rime and snow; caught, it folds
     * into the palm with a flash; broken, it bursts into chips and a hexagon of rime; a cut flashes on the struck face
     * with a ring across the wheel's way and chips thrown on along it.
     */
    static void wheel(Canvas c, Active a, float t) {
        int kind = Math.round(a.scale());
        Entity owner = a.bound(c);
        Vec3 o = a.origin(), to = a.target();
        int seed = a.seed();
        switch (kind) {
            case 1, 2 -> {
                if (kind == 2) to = atHand(c, owner, to);
                else o = atHand(c, owner, o);
                Vec3 path = to.subtract(o);
                Vec3 at = o.lerp(to, Math.min(1, t));
                float trail = 1 - smooth(0, 7, t);
                if (c.glow() && trail > 0) {
                    c.line(o, at, .09F, GLACIER, trail * .08F, trail * .22F);
                    c.line(o, at, .025F, RIME, trail * .2F, trail * .6F);
                    for (int i = 0; i < 3; i++) {
                        Vec3 mote = o.lerp(at, (i + hash(seed, i + 7)) / 3).add(0, -.02 * t * t, 0);
                        c.glow(mote, .045F, CORE, trail * .6F);
                    }
                }
                if (t < 1.15F) {
                    Vec3 dir = path.lengthSqr() < 1e-6 ? UP : path.normalize();
                    float spin = (c.tick() % 2400 + c.tickPartial()) * 1.4F + hash(seed, 1) * TWO_PI;
                    wheelBody(c, at, UP.add(dir.scale(-.2)), .42F, spin, 1, 1 - smooth(1, 1.15F, t));
                }
            }
            case 3 -> {
                Vec3 hand = owner instanceof Player p ? palm(c, p, 1) : o;
                float k = smooth(0, 5, t), alpha = 1 - k;
                Vec3 normal = owner instanceof Player p ? UP.add(p.getViewVector(c.partial).scale(-.45)) : UP;
                wheelBody(c, hand, normal, .34F * (1 - k * .8F), (c.tick() % 2400 + c.tickPartial()) * .4F, 0, alpha);
                if (c.glow()) c.glow(hand, .35F * (1 - k), CORE, alpha);
            }
            case 4 -> {
                float alpha = fade(t, 16, 0, 8);
                hexRing(c, o, UP, .42F + 1.4F * smooth(0, 8, t), .03F, hash(seed, 2), alpha * (1 - smooth(4, 12, t)));
                chips(c, o, UP, 1.6F, t, alpha, seed);
                if (c.glow() && t < 3) c.glow(o, .8F * (1 - t / 3), CORE, 1);
            }
            default -> {
                // A cut: the flash on the struck face, a ring on its plane, chips thrown along the wheel's way.
                Vec3 along = to.subtract(o);
                float alpha = fade(t, 16, 0, 8);
                if (c.glow() && t < 3) c.glow(o, .55F * (1 - t / 3), CORE, 1);
                hexRing(c, o, along, .25F + .6F * smooth(0, 6, t), .025F, hash(seed, 3), alpha * (1 - smooth(3, 9, t)));
                chips(c, o, along, 1.1F, t, alpha, seed + (int) (o.x * 7 + o.z * 13));
            }
        }
    }

    /**
     * A floe stepped off ({@code CRYO_FLOE}): its plan flashes under the feet, the plate of ice snaps in, cracks feather
     * across it from the kick, and it bursts: six wedges tumble down, chips fall on whatever is below, and a hexagon of
     * rime runs out across the plane it lay in.
     */
    static void floe(Canvas c, Active a, float t) {
        Vec3 at = a.origin().add(0, .02, 0);
        int seed = a.seed();
        float life = a.piece().ticks, alpha = fade(t, life, .5F, 10), r = .85F, spin = hash(seed, 4) * TWO_PI;
        float built = smooth(0, 1.5F, t), burst = smooth(3, 5, t);
        Vec3[] b = across(UP);
        if (t < 2) hexRing(c, at, UP, r, .01F, spin, alpha * (1 - built) * .8F);
        if (burst < 1) {
            float plate = alpha * built * (1 - burst);
            Vec3[] k = new Vec3[6];
            for (int i = 0; i < 6; i++) k[i] = corner(at, b, r, spin + i * TWO_PI / 6);
            if (c.soft()) for (int i = 0; i < 6; i++) c.tri(at, k[i], k[(i + 1) % 6], ICE, plate * .4F, plate * .6F, plate * .6F);
            for (int i = 0; i < 6; i++) frostLine(c, k[i], k[(i + 1) % 6], .03F, plate, plate);
            feather(c, at, UP, r * .9F, smooth(1.5F, 4, t), plate, seed);
            if (c.glow()) c.glow(at, r * (1 - smooth(1, 3, t)), CORE, plate);
        }
        if (t >= 3.5F) {
            float age = t - 3.5F;
            for (int i = 0; i < (minimal() ? 3 : 6); i++) {
                float ang = spin + (i + .5F) * TWO_PI / 6;
                Vec3 out = new Vec3(cos(ang), 0, sin(ang));
                Vec3 wedge = at.add(out.scale(r * .5 + .07 * age)).add(0, -.035 * age * age, 0);
                if (c.soft()) c.shard(wedge, wedge.add(out.scale(.3)).add(0, -.05, 0), .1F, 3, age * .4F + i, ICE, alpha * .6F);
            }
            chips(c, at, new Vec3(0, -1, 0), 1.4F, age, alpha, seed);
            hexRing(c, at, UP, r + 1.8F * smooth(0, 8, age), .03F, spin, alpha * (1 - smooth(3, 10, age)));
        }
    }

    /**
     * Permafrost ({@code CRYO_PERMAFROST}): frost pours from the palms to the ground and races to the ring with feathers
     * growing off it; the ring's hexagon stands at its full size from the start (what to step out of), and rime closes
     * in from its rim over {@code Permafrost.CLOSE} ticks; at the close a flash, teeth of ice snap up round the rim,
     * chips fly and the rime lies white over the ground as it fades.
     */
    static void permafrost(Canvas c, Active a, float t) {
        int close = com.jayptucker.heroesevolved.cryo.Permafrost.CLOSE;
        Entity caster = a.bound(c);
        float life = a.piece().ticks, alpha = fade(t, life, 1, 14), r = Math.max(1, a.scale());
        Vec3 centre = a.origin().add(0, .04, 0), feet = a.target().add(0, .04, 0);
        Vec3 toward = centre.subtract(feet).multiply(1, 0, 1);
        Vec3 way = toward.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : toward.normalize();
        Vec3 start = feet.add(way.scale(.7)), edge = centre.subtract(way.scale(r));
        int seed = a.seed();
        // From the palms to the ground, then along it to the ring.
        if (caster instanceof Player p && t < close && c.glow()) {
            float pour = 1 - smooth(close - 4, close, t);
            for (int s = -1; s <= 1; s += 2) c.line(palm(c, p, s), start, .04F, ICE, alpha * pour * .7F, alpha * pour * .3F);
        }
        float reach = smooth(0, 6, t), line = alpha * (1 - smooth(close + 4, close + 16, t));
        if (toward.lengthSqr() > (r + .7) * (r + .7)) {
            frostLine(c, start, start.lerp(edge, reach), .05F, line, line);
            int feathers = minimal() ? 3 : 6;
            for (int i = 0; i < feathers; i++) {
                float u = (i + .5F) / feathers;
                if (u > reach) break;
                feather(c, start.lerp(edge, u), UP, .45F, smooth(u * 6, u * 6 + 5, t), line * .7F, seed + i);
            }
        }
        // The ring: its boundary, and the rime closing in from it.
        float k = smooth(3, close, t), closed = smooth(close, close + 2, t), after = 1 - smooth(close + 8, life, t);
        float pulse = .6F + .4F * Mth.sin((c.tick() % 2400 + c.tickPartial()) * .9F);
        hexRing(c, centre, UP, r, .05F, 0, alpha * (t < close ? pulse : 1 - smooth(close, close + 8, t)));
        if (c.soft() && k > 0) c.ring(centre, UP, r - r * k * .5F, r * k * .5F, 0, TWO_PI, RIME, alpha * .22F * (1 - closed * .4F));
        for (int i = 0; i < 6 && k > 0; i++) {
            Vec3 rim = centre.add(cos(i * TWO_PI / 6) * r * .92, 0, sin(i * TWO_PI / 6) * r * .92);
            feather(c, rim, UP, r * .55F, k, alpha * after * .8F, seed + 10 + i);
        }
        if (t < close) return;
        float age = t - close;
        if (c.soft()) c.disc(centre, UP, r, RIME, alpha * .28F * after, alpha * .14F * after);
        if (c.glow() && age < 4) c.glow(centre.add(0, .3, 0), r * (1 - age / 4), CORE, alpha);
        hexRing(c, centre, UP, r + 1.2F * smooth(0, 8, age), .04F, .5F, alpha * (1 - smooth(3, 10, age)));
        int teeth = minimal() ? 6 : 12;
        for (int i = 0; i < teeth; i++) {
            float ang = i * TWO_PI / teeth + hash(seed, i + 20) * .3F;
            Vec3 root = centre.add(cos(ang) * r, 0, sin(ang) * r);
            Vec3 tip = root.add(-cos(ang) * .25, .45 + .3 * hash(seed, i + 30), -sin(ang) * .25);
            crystal(c, root, root.lerp(tip, Math.max(.05F, closed)), .07F, 4, ang, alpha * after);
        }
        chips(c, centre.add(0, .2, 0), UP, 2, age, alpha, seed);
    }

    /**
     * A rooted foe's feet ({@code CRYO_FETTER}, bound; scale the ticks it holds): spikes of ice snap up round the ankles
     * leaning in, with a flash as they close and a rim of frost at the feet, then crack and fall away as it lets go.
     */
    static void fetter(Canvas c, Active a, float t) {
        Entity foe = a.bound(c);
        if (foe == null) return;
        float hold = Math.max(10, a.scale()), grow = smooth(0, 3, t);
        float alpha = smooth(0, 1, t) * (1 - smooth(hold - 3, hold + 1, t));
        Vec3 feet = foe.getPosition(c.partial);
        float w = Math.max(.35F, foe.getBbWidth() * .6F), h = Math.min(.9F, Math.max(.4F, foe.getBbHeight() * .35F));
        int seed = a.seed(), spikes = minimal() ? 4 : 6;
        if (alpha > .01F) {
            for (int i = 0; i < spikes; i++) {
                float ang = i * TWO_PI / spikes + hash(seed, i) * .5F;
                Vec3 root = feet.add(cos(ang) * w * 1.15, 0, sin(ang) * w * 1.15);
                Vec3 tip = feet.add(cos(ang) * w * .5, h * (.8 + .4 * hash(seed, i + 9)), sin(ang) * w * .5);
                crystal(c, root, root.lerp(tip, Math.max(.05F, grow)), .09F, 4, ang, alpha);
            }
            hexRing(c, feet.add(0, .05, 0), UP, w * 1.3F, .03F, hash(seed, 3), alpha * .7F);
            if (c.soft()) c.disc(feet.add(0, .03, 0), UP, w * 1.3F, RIME, alpha * .25F, alpha * .1F);
            if (c.glow() && t < 5) c.glow(feet.add(0, h * .4, 0), w * 1.6F * (1 - smooth(2, 5, t)), CORE, alpha);
        }
        if (t >= hold - 3) chips(c, feet.add(0, h * .5, 0), UP, 1.3F, t - (hold - 3), 1 - smooth(hold, hold + 12, t), seed);
    }

    // ------------------------------------------------------------------
    // Ultimates (cryo/CryoUltimates)
    // ------------------------------------------------------------------

    /** A faceted shard of ice from {@code base} to {@code tip}: a translucent body, a bright edge and a glint. */
    static void crystal(Canvas c, Vec3 base, Vec3 tip, float radius, int sides, float twist, float alpha) {
        if (alpha < .01F) return;
        if (c.soft()) c.shard(base, tip, radius, sides, twist, ICE, alpha * .6F);
        if (c.soft()) c.shard(base, base.lerp(tip, .6), radius * 1.06F, sides, twist, DEEP, alpha * .18F);
        if (c.glow()) {
            c.line(base, tip, radius * .18F, CORE, alpha * .7F, alpha * .25F);
            c.glow(tip, radius * 1.2F, RIME, alpha * .3F);
        }
    }

    /** A prism of ice round a body: shards standing round it and leaning in, grown from the feet up to {@code grow}. */
    private static void prism(Canvas c, Vec3 feet, float h, float grow, float alpha, int seed) {
        int n = minimal() ? 5 : 9;
        for (int i = 0; i < n; i++) {
            float ang = i * TWO_PI / n + hash(seed, i) * .4F, r = .55F + .2F * hash(seed, i + 9);
            Vec3 root = feet.add(cos(ang) * r, 0, sin(ang) * r);
            Vec3 tip = feet.add(cos(ang) * r * .35, h * (.85 + .35 * hash(seed, i + 19)) * grow, sin(ang) * r * .35);
            crystal(c, root, root.lerp(tip, Math.max(.05F, grow)), .26F, 5, ang, alpha);
        }
        if (c.soft()) c.shell(feet.add(0, h * .5 * grow, 0), .7F, h * .55F * grow, .7F, PI, ICE, alpha * .16F, .3F, PLAIN, 0);
    }

    /** One block of the glacier: its blueprint edges, or (grown) a lit slab of ice. */
    private static void block(Canvas c, Vec3 centre, float sx, float sy, float sz, float yaw, float grow, float plan, float alpha) {
        if (plan > .01F && c.glow()) {
            Vec3[] corners = new Vec3[8];
            float cy = cos(yaw), syw = sin(yaw);
            for (int i = 0; i < 8; i++) {
                double x = ((i & 1) == 0 ? -sx : sx), y = ((i & 2) == 0 ? -sy : sy), z = ((i & 4) == 0 ? -sz : sz);
                corners[i] = centre.add(x * cy - z * syw, y, x * syw + z * cy);
            }
            int[][] edges = {{0, 1}, {2, 3}, {4, 5}, {6, 7}, {0, 2}, {1, 3}, {4, 6}, {5, 7}, {0, 4}, {1, 5}, {2, 6}, {3, 7}};
            for (int[] e : edges) frostLine(c, corners[e[0]], corners[e[1]], .02F, plan * alpha * .7F, plan * alpha * .7F);
        }
        if (grow > .01F) {
            if (c.soft()) c.box(centre, sx * grow, sy * grow, sz * grow, yaw, 0, 0, ICE, alpha * .7F);
            if (c.glow()) c.glow(centre, Math.max(sx, sz) * 1.2F * grow, RIME, alpha * .12F);
        }
    }

    /**
     * Glacier Fall ({@code CryoUltimates.GlacierFall}): frost racing over the ground to the foe and climbing it into a
     * prism, the glacier's plan drawn overhead and its blocks growing into it with a sheen, the fall, the shattering
     * (prism and glacier together, shards thrown, a hexagonal rime ring) and the foe's warmth rising into the palm.
     */
    static void glacier(Canvas c, Active a, float t) {
        if (UltArt.cut(c, a)) return;
        Entity caster = a.bound(c), foe = UltArt.foe(c, a);
        Vec3 base = a.target(), facing = a.facing();
        float h = Math.max(.8F, a.scale());
        int seed = a.seed() * 11 + 5;
        int creep = com.jayptucker.heroesevolved.cryo.CryoUltimates.GlacierFall.CREEP,
                sealed = com.jayptucker.heroesevolved.cryo.CryoUltimates.GlacierFall.SEALED,
                plan = com.jayptucker.heroesevolved.cryo.CryoUltimates.GlacierFall.PLAN,
                built = com.jayptucker.heroesevolved.cryo.CryoUltimates.GlacierFall.BUILT,
                drop = com.jayptucker.heroesevolved.cryo.CryoUltimates.GlacierFall.DROP,
                impact = com.jayptucker.heroesevolved.cryo.CryoUltimates.GlacierFall.IMPACT,
                warmth = com.jayptucker.heroesevolved.cryo.CryoUltimates.GlacierFall.WARMTH;
        // Frost across the ground to the foe: a line of rime with feathers growing off it.
        float frost = UltArt.window(t, 0, impact + 4, 1, 6);
        if (frost > 0) {
            Vec3 from = a.origin().add(0, .03, 0), to = base.add(0, .03, 0);
            float reach = smooth(0, creep, t);
            frostLine(c, from, from.lerp(to, reach), .05F, frost, frost);
            int feathers = minimal() ? 3 : 6;
            for (int i = 0; i < feathers; i++) {
                float u = (i + .5F) / feathers;
                if (u > reach) break;
                feather(c, from.lerp(to, u), UP, .6F, smooth(u * creep, u * creep + 6, t), frost * .8F, seed + i);
            }
        }
        // The prism round the foe, climbing from its feet.
        float sealedK = smooth(creep - 4, sealed, t), standing = 1 - smooth(impact, impact + 1, t);
        if (sealedK > 0 && standing > 0) prism(c, foe != null ? foe.getPosition(c.partial) : base, h, sealedK, standing, seed + 20);
        // The glacier overhead: its plan, then the blocks growing in, a sheen across it, then the fall.
        Vec3 top = base.add(0, com.jayptucker.heroesevolved.cryo.CryoUltimates.GlacierFall.GLACIER, 0);
        float fall = com.jayptucker.heroesevolved.cryo.CryoUltimates.GlacierFall.fall(t);
        Vec3 g = top.lerp(base.add(0, h + 1.2, 0), fall);
        float present = UltArt.window(t, plan, impact + 1, 2, 1);
        if (present > 0) {
            int blocks = 7;
            for (int i = 0; i < blocks; i++) {
                float ang = i * TWO_PI / (blocks - 1), r = i == 0 ? 0 : 1.6F;
                Vec3 at = g.add(cos(ang) * r, (i == 0 ? .4 : -.1) + hash(seed, i + 40) * .5, sin(ang) * r);
                float start = plan + 4 + i * 2, grown = smooth(start, start + 5, t);
                float sx = .9F + .4F * hash(seed, i + 50), sy = .8F + .5F * hash(seed, i + 60), sz = .9F + .4F * hash(seed, i + 70);
                block(c, at, sx, sy, sz, ang + hash(seed, i) * .5F, grown, smooth(plan, plan + 3, t) * (1 - grown), present);
                if (t >= start && t < start + 5 && c.glow()) c.glow(at, 1.1F * (1 - smooth(start, start + 5, t)), CORE, present);
            }
            // The sheen once it is whole.
            if (t >= built && t < built + 6 && c.glow()) {
                float s = smooth(built, built + 6, t);
                c.line(g.add(-2.6 + 5.2 * s, -1.2, -2), g.add(-2.6 + 5.2 * s, 1.6, 2), .18F, CORE, (1 - s) * present, (1 - s) * present);
            }
        }
        // The shattering.
        if (t >= impact) {
            float age = t - impact, f = fade(age, a.piece().ticks - impact, 0, 14);
            Vec3 at = base.add(0, h * .5, 0);
            for (int i = 0; i < 6; i++) {
                float ang = i * TWO_PI / 6 + hash(seed, i + 80);
                chips(c, at, new Vec3(cos(ang), .6, sin(ang)), 2.2F, age, f, seed + i * 9);
            }
            hexRing(c, base.add(0, .05, 0), UP, .6F + 6.5F * smooth(0, 12, age), .06F, age * .02F, f * (1 - smooth(8, 20, age)));
            if (c.soft() && age < 20) for (int i = 0; i < (minimal() ? 3 : 7); i++) {
                float ang = i * TWO_PI / 7 + hash(seed, i + 90);
                double d = 1 + 3.5 * (1 - Math.exp(-age / 6));
                c.cloud(base.add(cos(ang) * d, .5 + age * .03, sin(ang) * d), 1, .6F, 1, i, ang, .5F * f * (1 - age / 20), frost(c));
            }
            if (age < 4 && c.glow()) c.glow(at, 3, CORE, 1 - age / 4);
            snowfall(c, base, 4, 5, .01F, f * .8F, seed + 99);
        }
        // The foe's warmth drawn up out of the wreck into the palm.
        if (t >= warmth && t < warmth + 26 && caster instanceof Player p && c.glow()) {
            float k = smooth(warmth, warmth + 20, t), f = 1 - smooth(warmth + 20, warmth + 26, t);
            Vec3 to = palm(c, p, 1), from = base.add(0, .6, 0);
            Vec3 ember = from.lerp(to, k).add(0, sin(k * PI) * 1.2, 0);
            c.glow(ember, .3F, WARM, f);
            c.glow(ember, .12F, WARM_CORE, f);
            c.line(from.lerp(to, Math.max(0, k - .25F)).add(0, sin(Math.max(0, k - .25F) * PI) * 1.2, 0), ember, .05F, WARM, 0, f * .6F);
        }
    }

    /**
     * Winter Citadel, one second (re-sent each second; the second in the seed, -1 its bursting): ice walls in a ring
     * round the scale's radius, grown from the ground on the first second, snow falling inside; the burst throws shards
     * out from every wall.
     */
    static void citadel(Canvas c, Active a, float t) {
        int second = a.seed();
        Vec3 centre = a.origin();
        float r = a.scale();
        int walls = com.jayptucker.heroesevolved.cryo.CryoUltimates.WinterCitadel.WALLS;
        if (second < 0) {
            float f = 1 - smooth(4, a.piece().ticks, t);
            for (int i = 0; i < walls; i++) {
                float ang = i * TWO_PI / walls;
                chips(c, centre.add(cos(ang) * r, 1.2, sin(ang) * r), new Vec3(cos(ang), .4, sin(ang)), 2.4F, t, f, i * 13 + 5);
            }
            hexRing(c, centre.add(0, .05, 0), UP, r + 4 * smooth(0, 12, t), .06F, 0, f);
            return;
        }
        boolean last = second >= com.jayptucker.heroesevolved.cryo.CryoUltimates.WinterCitadel.TICKS / 20 - 1;
        float f = Math.clamp(t / 2 + (second > 0 ? .5F : 0), 0, 1) * (last ? 1 - smooth(10, 22, t) : Math.clamp((a.piece().ticks - t) / 2 + .3F, 0, 1));
        float grow = second == 0 ? smooth(0, 12, t) : 1;
        for (int i = 0; i < walls; i++) {
            float ang = (i + .5F) * TWO_PI / walls, h = 2.6F + .6F * hash(i, 31);
            Vec3 foot = centre.add(cos(ang) * r, 0, sin(ang) * r);
            // A slab standing tangent to the ring, with a crest of shards along its top.
            if (c.soft()) c.box(foot.add(0, h * .5 * grow, 0), 1.2F, h * .5F * grow, .3F, -ang + HALF_PI, 0, 0, ICE, f * .55F);
            crystal(c, foot.add(0, h * grow * .8, 0), foot.add(0, (h + .7) * grow, 0), .25F, 4, ang, f);
            if (c.glow()) c.line(foot.add(0, .05, 0), foot.add(0, h * grow, 0), .04F, CORE, f * .5F, f * .2F);
        }
        hexRing(c, centre.add(0, .05, 0), UP, r, .05F, c.time() * .005F, f * .7F);
        snowfall(c, centre, r * .9F, 4, .01F, f, 7);
    }

    /** A shot shattering on an ice wall: chips thrown back off it. */
    static void wallShard(Canvas c, Active a, float t) {
        Vec3 d = a.origin().subtract(a.target());
        chips(c, a.origin(), d, 1.2F, t, fade(t, a.piece().ticks, 0, 6), a.seed());
    }

    /** Hibernation, one second (re-sent each second; the second in the seed): soft snow over the scale's radius and rime on the ground. */
    static void hibernation(Canvas c, Active a, float t) {
        int second = a.seed();
        boolean last = second >= com.jayptucker.heroesevolved.cryo.CryoUltimates.Hibernation.TICKS / 20 - 1;
        float f = Math.clamp(t / 2 + (second > 0 ? .5F : 0), 0, 1) * (last ? 1 - smooth(10, 22, t) : Math.clamp((a.piece().ticks - t) / 2 + .3F, 0, 1));
        float grow = second == 0 ? smooth(0, 16, t) : 1;
        Vec3 centre = a.origin();
        snowfall(c, centre, a.scale() * grow, 7, .006F, f, 13);
        snowfall(c, centre, a.scale() * .6F * grow, 5, -.008F, f, 14);
        hexRing(c, centre.add(0, .05, 0), UP, a.scale() * grow, .04F, 0, f * .5F);
        if (c.soft()) c.disc(centre.add(0, .03, 0), UP, a.scale() * grow, RIME, f * .12F, f * .03F);
    }

    /** A friend armoured in frost by Hibernation (bound; scale their height): feathers of frost over the body, settling to a glint. */
    static void frostArmour(Canvas c, Active a, float t) {
        Entity body = a.bound(c);
        if (body == null) return;
        Vec3 feet = body.getPosition(c.partial);
        float h = Math.max(.6F, a.scale()), f = fade(t, a.piece().ticks, 2, 12), grow = smooth(0, 10, t);
        Vec3 chest = feet.add(0, h * .62, 0);
        Vec3 look = body.getViewVector(c.partial).multiply(1, 0, 1);
        if (look.lengthSqr() < 1e-4) look = new Vec3(0, 0, 1);
        feather(c, chest.add(look.normalize().scale(.3)), look, .45F, grow, f, a.seed());
        hexRing(c, chest, UP, .55F * grow, .025F, t * .05F, f);
    }

    /** A friend sealed in Hibernation's crystal cocoon (bound; scale their height), melting open in a warm glow. */
    static void cocoon(Canvas c, Active a, float t) {
        Entity body = a.bound(c);
        Vec3 feet = body != null ? body.getPosition(c.partial) : a.origin();
        float h = Math.max(.6F, a.scale()), life = a.piece().ticks;
        float close = smooth(0, 8, t), melt = smooth(life - 12, life, t), f = 1 - melt;
        if (c.soft()) c.shell(feet.add(0, h * .5, 0), .75F * close, h * .62F * close, .75F * close, PI, ICE, f * .35F, .4F, PLAIN, 0);
        prism(c, feet, h * 1.05F, close, f, a.seed() + 3);
        if (c.glow() && melt > 0) c.glow(feet.add(0, h * .5, 0), h * .9F, WARM, melt * (1 - melt) * 2);
    }

    // ------------------------------------------------------------------
    // Power combos (combo/ThermalShock)
    // ------------------------------------------------------------------

    /**
     * Thermal Shock, the cryokinetic's half: frost runs over the ground from the palms to the foe and feathers out round
     * its feet, rims of frost climb it and a prism of ice grows up round it until it is sealed; when the fire meets the
     * ice the prism glows from inside and cracks run through it, and at the strike it bursts into flying shards and
     * chips, a hexagon of rime running out over the ground, snow hanging in the air after. Origin the foe's feet, target
     * the pyrokinetic's feet, scale the foe's height, seed the foe's id.
     */
    static void thermalFrost(Canvas c, Active a, float t) {
        if (c.solid()) return;
        Entity caster = a.bound(c), foeBody = c.level.getEntity(a.seed());
        Vec3 feet = foeBody != null ? PowerCombos.feet(foeBody, c.partial) : a.origin();
        float h = Math.max(.6F, a.scale()), width = foeBody != null ? PowerCombos.width(foeBody) : .6F;
        float life = a.piece().ticks, f = fade(t, life, 1, 10);
        int sealed = com.jayptucker.heroesevolved.combo.ThermalShock.SEALED, fire = com.jayptucker.heroesevolved.combo.ThermalShock.PALM,
                land = com.jayptucker.heroesevolved.combo.ThermalShock.LAND;
        int seed = a.seed() * 11 + 7;
        // 1 round a person; a big body (a Warden, the Dragon's chest) adds its extra width, not a multiple of it.
        float size = Math.max(1, (width + .9F) / 1.5F);
        Vec3 ground = feet.add(0, .04, 0);
        // Frost over the ground from the palms to the foe.
        float run = smooth(0, 8, t), frost = f * (1 - smooth(land, land + 8, t));
        if (caster instanceof Player p) for (int s = -1; s <= 1; s += 2) {
            Vec3 hand = palm(c, p, s);
            if (c.glow() && t < sealed) { c.glow(hand, .22F, ICE, frost * .5F); c.glow(hand, .09F, CORE, frost); }
            Vec3 from = p.getPosition(c.partial).add(0, .04, 0);
            frostLine(c, from, from.lerp(ground, run), .04F, frost * .8F, frost);
        }
        feather(c, ground, UP, 1.1F * size, smooth(4, sealed, t), frost, seed);
        // Rims of frost climbing the foe.
        float climb = smooth(2, sealed, t);
        for (int k = 0; k < 3; k++) {
            float y = h * Math.min(1, climb * (1.1F - k * .3F));
            hexRing(c, feet.add(0, y, 0), UP, (.45F + width * .5F), .025F, k * .6F + t * .02F, frost * (1 - smooth(sealed, sealed + 3, t)) * .9F);
        }
        // The prism, standing until the strike.
        float standing = 1 - smooth(land, land + 1, t);
        if (standing > 0) {
            float grow = smooth(3, sealed, t);
            prism(c, feet, h, size, grow, f * standing, seed);
            // Sealed: a sheen once across it.
            if (c.glow() && t >= sealed && t < sealed + 6) {
                float s = smooth(sealed, sealed + 6, t);
                Vec3 across = new Vec3(.9 * size, 0, 0);
                c.line(feet.add(across.scale(-1 + 2 * s)).add(0, .1, 0), feet.add(across.scale(-1 + 2 * s)).add(0, h * 1.1, 0), .14F, CORE,
                        (1 - s) * f, (1 - s) * f);
            }
            // The fire meeting it: a warm light inside and cracks running through the ice.
            float heat = smooth(fire + 2, land, t);
            if (heat > 0) {
                if (c.glow()) {
                    c.glow(feet.add(0, h * .5, 0), h * .6F * size, WARM, heat * .45F * f * standing);
                    c.glow(feet.add(0, h * .5, 0), h * .25F * size, WARM_CORE, heat * .6F * f * standing);
                }
                int cracks = minimal() ? 3 : 6;
                for (int i = 0; i < cracks; i++) {
                    if (hash(seed, i + 100) > heat) continue;
                    float ang = hash(seed, i + 110) * TWO_PI, rr = (.55F + .2F * hash(seed, i + 115)) * size;
                    Vec3 p0 = feet.add(cos(ang) * rr, h * hash(seed, i + 120), sin(ang) * rr);
                    Vec3 p1 = p0.add(cos(ang + 1.6F) * .3 * size, h * (hash(seed, i + 130) - .5) * .7, sin(ang + 1.6F) * .3 * size);
                    if (c.soft()) c.line(p0, p1, .05F, DEEP, f * standing * .6F, f * standing * .2F);
                    if (c.glow()) c.line(p0, p1, .025F, WARM_CORE, f * standing * heat, f * standing * heat * .3F);
                }
            }
        }
        // The shattering.
        if (t >= land) {
            float age = t - land, g = fade(age, life - land, 0, 12);
            Vec3 mid = feet.add(0, h * .5, 0);
            int dirs = minimal() ? 5 : 8;
            for (int i = 0; i < dirs; i++) {
                float ang = i * TWO_PI / dirs + hash(seed, i + 140) * .4F;
                Vec3 out = new Vec3(cos(ang), .35 + .5 * hash(seed, i + 150), sin(ang));
                chips(c, mid, out, 2.6F * size, age, g, seed + i * 9);
                // A big shard of the prism thrown out, tumbling, falling.
                if (age < 14) {
                    double speed = .32 + .18 * hash(seed, i + 160);
                    Vec3 at = mid.add(out.normalize().scale(speed * age)).add(0, -.03 * age * age, 0);
                    Vec3 tip = at.add(new Vec3(cos(ang + age * .4F), .6, sin(ang + age * .4F)).normalize().scale(.45 * size));
                    crystal(c, at, tip, .14F * size, 5, ang + age * .3F, g * (1 - smooth(9, 14, age)));
                }
            }
            hexRing(c, ground, UP, .6F + (float) com.jayptucker.heroesevolved.combat.PowerCombos.SPLASH_RADIUS * smooth(0, 10, age), .06F,
                    age * .02F, g * (1 - smooth(8, 18, age)));
            feather(c, ground, UP, 2.4F * size, 1, g * (1 - smooth(6, 20, age)), seed + 5);
            if (age < 4 && c.glow()) c.glow(mid, 2.6F * size, CORE, f * (1 - age / 4));
            snowfall(c, feet, 3, 4, .01F, g * .8F, seed + 99);
        }
    }

    /** A prism of ice round a body {@code size} times wider than a player's, grown from the feet up to {@code grow}. */
    private static void prism(Canvas c, Vec3 feet, float h, float size, float grow, float alpha, int seed) {
        int n = minimal() ? 5 : 9;
        for (int i = 0; i < n; i++) {
            float ang = i * TWO_PI / n + hash(seed, i) * .4F, r = (.55F + .2F * hash(seed, i + 9)) * size;
            Vec3 root = feet.add(cos(ang) * r, 0, sin(ang) * r);
            Vec3 tip = feet.add(cos(ang) * r * .35, h * (.85 + .35 * hash(seed, i + 19)) * grow, sin(ang) * r * .35);
            crystal(c, root, root.lerp(tip, Math.max(.05F, grow)), .26F * size, 5, ang, alpha);
        }
        if (c.soft()) c.shell(feet.add(0, h * .5 * grow, 0), .7F * size, h * .55F * grow, .7F * size, PI, ICE, alpha * .16F, .3F, PLAIN, 0);
    }

    // ------------------------------------------------------------------
    // Power combos (combo/IceAge, combo/IceStorm, combo/Snowslide)
    // ------------------------------------------------------------------

    /** The foe a combo piece carries in its seed, or null. */
    private static Entity comboFoe(Canvas c, Active a) { return c.level.getEntity(a.seed()); }

    /** Cold mist from both palms along a path from each to {@code to}, bowed {@code bow} blocks up in the middle. */
    private static void palmsTo(Canvas c, Player p, Vec3 to, float reach, float bow, float alpha) {
        if (alpha < .01F) return;
        for (int s = -1; s <= 1; s += 2) {
            Vec3 hand = palm(c, p, s);
            if (c.glow()) { c.glow(hand, .22F, ICE, alpha * .5F); c.glow(hand, .09F, CORE, alpha); }
            int n = 8;
            Vec3 prev = hand;
            for (int i = 1; i <= n; i++) {
                float u = i / (float) n * reach;
                Vec3 at = hand.lerp(to, u).add(0, Math.sin(u * PI) * bow, 0).add(s * Math.sin(u * PI) * .25, 0, 0);
                frostLine(c, prev, at, .035F, alpha * (1 - (i - 1F) / n * .5F), alpha * (1 - i / (float) n * .5F));
                prev = at;
            }
        }
    }

    /**
     * Ice Age, the cryokinetic's half: frost runs from the palms to the foe and feathers out round it; inside the hurried
     * time the glacier grows round the foe one layer at a time, each layer's plan drawn in frost lines a moment before it
     * snaps in with a flash, while days flicker across its face as bands of light; time snaps back and the glacier is
     * crushed in on the foe, cracking, then shatters into thrown shards, a rime ring and snow. Origin the foe's feet,
     * target the time-bender's, scale the foe's height, seed its id; the shape is {@code IceAge}'s.
     */
    static void iceAgeGlacier(Canvas c, Active a, float t) {
        if (c.solid()) return;
        Entity caster = a.bound(c), foe = comboFoe(c, a);
        Vec3 feet = foe != null ? PowerCombos.feet(foe, c.partial) : a.origin();
        float h = Math.max(.6F, a.scale()), width = foe != null ? PowerCombos.width(foe) : .6F;
        float life = a.piece().ticks, f = fade(t, life, 1, 10);
        int frostAt = com.jayptucker.heroesevolved.combo.IceAge.FROST, layers = com.jayptucker.heroesevolved.combo.IceAge.LAYERS,
                whole = com.jayptucker.heroesevolved.combo.IceAge.WHOLE, snap = com.jayptucker.heroesevolved.combo.IceAge.SNAP,
                land = com.jayptucker.heroesevolved.combo.IceAge.LAND, first = com.jayptucker.heroesevolved.combo.IceAge.FIRST_LAYER;
        float R = com.jayptucker.heroesevolved.combo.IceAge.radius(width), H = com.jayptucker.heroesevolved.combo.IceAge.height(h);
        int seed = a.seed() * 17 + 3;
        Vec3 ground = feet.add(0, .04, 0);
        // The frost: cold mist from both palms down onto the foe's feet (a line from the caster's own feet read as a
        // laser on the ground), then feathering out where the glacier will stand.
        float frost = f * (1 - smooth(snap, land, t));
        if (caster instanceof Player p && t < whole + 2) {
            float run = smooth(0, frostAt, t), keep = 1 - smooth(whole - 2, whole + 2, t);
            palmsTo(c, p, ground.add(0, .35, 0), run, .5F, frost * keep);
        }
        feather(c, ground, UP, R * 1.35F, smooth(frostAt - 2, first + 4, t), frost * .9F, seed);
        // The glacier, layer by layer; crushed inward between the snap and the blow.
        float crush = smooth(snap, land, t), standing = 1 - smooth(land, land + 1, t);
        float layerH = H / layers;
        if (standing > 0) {
            float built = 0;
            for (int i = 0; i < layers; i++) {
                int at = com.jayptucker.heroesevolved.combo.IceAge.layerAt(i);
                float plan = smooth(at - 4, at - 2, t), grown = smooth(at - 1, at + 1, t);
                if (plan <= 0) continue;
                if (grown > 0) built = (i + grown) / layers;
                float r = com.jayptucker.heroesevolved.combo.IceAge.layerRadius(i, width) * (1 - .32F * crush);
                int n = Math.max(4, 8 - i);
                float y = layerH * (i + .5F);
                for (int k = 0; k < n; k++) {
                    float ang = k * TWO_PI / n + i * .45F + hash(seed, i * 11 + k) * .2F;
                    Vec3 centre = feet.add(cos(ang) * r, y, sin(ang) * r);
                    float sx = r * sin(PI / n) * 1.08F, sy = layerH * .58F, sz = .28F + .12F * hash(seed, i * 13 + k);
                    block(c, centre, sx, sy, sz, ang + PI / 2, grown, plan * (1 - grown), f * standing);
                }
                // The seam as the layer lands: a flash round it.
                if (t >= at - 1 && t < at + 4) {
                    float k = smooth(at - 1, at + 4, t);
                    hexRing(c, feet.add(0, y, 0), UP, r + .3F * k, .04F, i * .5F, f * (1 - k));
                    if (c.glow()) c.glow(feet.add(0, y, 0), r * (1 - k * .5F), CORE, f * .5F * (1 - k));
                }
            }
            // The body of the ice between the slabs, and the crown of crystals once the last layer is down.
            if (built > 0 && c.soft())
                c.shell(feet.add(0, H * built * .48, 0), R * .9F * (1 - .3F * crush), H * built * .55F, R * .9F * (1 - .3F * crush),
                        PI, ICE, f * standing * .2F, .3F, PLAIN, 0);
            float crown = smooth(whole, whole + 3, t);
            if (crown > 0) for (int k = 0; k < 5; k++) {
                float ang = k * TWO_PI / 5 + hash(seed, k + 70);
                Vec3 root = feet.add(cos(ang) * R * .25, H * .92, sin(ang) * R * .25);
                crystal(c, root, root.add(cos(ang) * .3, (.5 + .4 * hash(seed, k + 75)) * crown, sin(ang) * .3), .16F, 5, ang, f * standing * crown);
            }
            // Days passing: bands of light sweep across the glacier, faster and faster.
            if (t >= first && t < snap && c.glow()) {
                float since = t - first, phase = since * (.12F + .012F * since);
                for (int d = 0; d < 2; d++) {
                    float u = (phase + d * .5F) % 1;
                    Vec3 across = new Vec3(R * 1.1 * (2 * u - 1), 0, 0);
                    float day = sin(u * PI) * f * (1 - smooth(snap - 2, snap, t));
                    c.line(feet.add(across).add(0, .1, -R * .7), feet.add(across.scale(.6)).add(0, H * built, 0), .12F, RIME, day * .35F, day * .1F);
                    c.line(feet.add(across).add(0, .1, R * .7), feet.add(across.scale(.6)).add(0, H * built, 0), .05F, CORE, day * .5F, day * .15F);
                }
            }
            // Crushed in: cracks running through it.
            if (crush > 0) {
                int cracks = minimal() ? 4 : 9;
                for (int i = 0; i < cracks; i++) {
                    if (hash(seed, i + 100) > crush + .2F) continue;
                    float ang = hash(seed, i + 110) * TWO_PI, rr = R * (.55F + .3F * hash(seed, i + 115)) * (1 - .3F * crush);
                    Vec3 p0 = feet.add(cos(ang) * rr, H * hash(seed, i + 120) * .9, sin(ang) * rr);
                    Vec3 p1 = p0.add(cos(ang + 1.6F) * .45, H * (hash(seed, i + 130) - .5) * .6, sin(ang + 1.6F) * .45);
                    if (c.soft()) c.line(p0, p1, .06F, DEEP, f * standing * .7F, f * standing * .2F);
                    if (c.glow()) c.line(p0, p1, .025F, CORE, f * standing * crush, f * standing * crush * .3F);
                }
            }
        }
        // Snow falling fast inside the hurried time.
        snowfall(c, feet, R * .9F, H + 1, .04F, f * smooth(first, first + 6, t) * (1 - smooth(snap, snap + 2, t)), seed + 5);
        // The shattering.
        if (t >= land) {
            float age = t - land, g = fade(age, life - land, 0, 14);
            Vec3 mid = feet.add(0, H * .45, 0);
            int dirs = minimal() ? 6 : 10;
            for (int i = 0; i < dirs; i++) {
                float ang = i * TWO_PI / dirs + hash(seed, i + 140) * .4F;
                Vec3 out = new Vec3(cos(ang), .3 + .5 * hash(seed, i + 150), sin(ang));
                chips(c, mid, out, 2.8F * Math.max(1, R * .7F), age, g, seed + i * 9);
                if (age < 16) {
                    double speed = .34 + .2 * hash(seed, i + 160);
                    Vec3 at = mid.add(out.normalize().scale(speed * age)).add(0, -.03 * age * age, 0);
                    Vec3 tip = at.add(new Vec3(cos(ang + age * .4F), .6, sin(ang + age * .4F)).normalize().scale(.6 * Math.max(1, R * .6F)));
                    crystal(c, at, tip, .2F, 5, ang + age * .3F, g * (1 - smooth(10, 16, age)));
                }
            }
            hexRing(c, ground, UP, .6F + (float) com.jayptucker.heroesevolved.combat.PowerCombos.SPLASH_RADIUS * smooth(0, 10, age), .07F,
                    age * .02F, g * (1 - smooth(8, 18, age)));
            feather(c, ground, UP, 3F, 1, g * (1 - smooth(6, 20, age)), seed + 9);
            if (age < 4 && c.glow()) c.glow(mid, 3.2F, CORE, f * (1 - age / 4));
            if (c.soft() && age < 20) for (int i = 0; i < (minimal() ? 3 : 7); i++) {
                float ang = i * TWO_PI / 7 + hash(seed, i + 90);
                double d = 1 + 3 * (1 - Math.exp(-age / 6));
                c.cloud(feet.add(cos(ang) * d, .4 + age * .03, sin(ang) * d), 1, .6F, 1, i, ang, .45F * g * (1 - age / 20), frost(c));
            }
            snowfall(c, feet, 3.5F, 4.5F, .01F, g * .8F, seed + 99);
        }
    }

    /** A cold storm cloud's shading: deep blue-black underneath, ice on the lit tops. */
    private static CloudMesh.Shade stormCloud(Canvas c) {
        float daylight = c.daylight;
        float[] dark = Canvas.mix(DEEP, new float[]{.06F, .09F, .14F}, .5F);
        return (nx, ny, nz, bump, x, y, z, rgb) -> {
            float light = Mth.clamp(.25F + daylight * .15F + ny * .28F + bump * .5F, .05F, .85F);
            for (int i = 0; i < rgb.length; i++) rgb[i] = Mth.lerp(light, dark[i], SHADOW[i]);
        };
    }

    /**
     * Ice Storm, the cryokinetic's half: the cold thrown up off both palms in curling threads; a small black cloud
     * gathering over the foe; hail rattling down on it, every stone a clear shard that skips off the ground in a glint;
     * then at the blow a heavier burst of hail and the cloud falling apart into snow. Origin the foe's feet, target the
     * electrokinetic's, scale the foe's height, seed its id; the cloud is {@code IceStorm.cloud}.
     */
    static void stormHail(Canvas c, Active a, float t) {
        if (c.solid()) return;
        Entity caster = a.bound(c), foe = comboFoe(c, a);
        Vec3 feet = foe != null ? PowerCombos.feet(foe, c.partial) : a.origin();
        float h = Math.max(.6F, a.scale()), width = foe != null ? PowerCombos.width(foe) : .6F;
        float life = a.piece().ticks, f = fade(t, life, 1, 10);
        int hailAt = com.jayptucker.heroesevolved.combo.IceStorm.HAIL, formed = com.jayptucker.heroesevolved.combo.IceStorm.FORMED,
                land = com.jayptucker.heroesevolved.combo.IceStorm.LAND;
        Vec3 cloud = com.jayptucker.heroesevolved.combo.IceStorm.cloud(feet, h);
        float cr = com.jayptucker.heroesevolved.combo.IceStorm.cloudRadius(width);
        int seed = a.seed() * 19 + 11;
        // The cold thrown up into the sky off both palms.
        if (caster instanceof Player p) palmsTo(c, p, cloud, smooth(0, formed - 2, t), 1.2F, f * (1 - smooth(formed, formed + 6, t)));
        // The cloud: it gathers, boils while it hangs there, and falls apart into snow after the blow.
        float grow = smooth(0, formed, t), apart = smooth(land + 2, life, t);
        float present = f * grow * (1 - apart);
        if (present > .01F && c.soft()) {
            int puffs = minimal() ? 5 : 11;
            float spin = (c.tick() % 24000 + c.tickPartial()) * .02F;
            for (int i = 0; i < puffs; i++) {
                float ang = hash(seed, i) * TWO_PI + spin * (i % 2 == 0 ? 1 : -1), r = i == 0 ? 0 : cr * (.35F + .65F * hash(seed, i + 20)) * (.5F + .5F * grow) * (1 + apart * .5F);
                Vec3 at = cloud.add(cos(ang) * r, (hash(seed, i + 40) - .5) * .7 - apart * 1.2, sin(ang) * r);
                float size = (.8F + .6F * hash(seed, i + 60)) * (.6F + .4F * grow);
                c.cloud(at, size * 1.2F, size * .75F, size * 1.2F, i, spin + i, present * .9F, stormCloud(c));
            }
        }
        // Frost spreading on the ground under it.
        feather(c, feet.add(0, .04, 0), UP, cr * 1.2F, smooth(hailAt, land, t), f * (1 - smooth(land + 4, life, t)) * .8F, seed + 3);
        // The hail: each stone falls from the cloud's base on its own cycle, and skips off the ground in a glint.
        float hail = f * smooth(hailAt - 2, hailAt + 2, t) * (1 - smooth(land + 4, land + 10, t));
        if (hail > .01F) {
            boolean burst = t >= land - 1;
            int stones = minimal() ? 6 : burst ? 34 : 16;
            float period = burst ? 4 : 7, top = (float) (cloud.y - .4 - feet.y);
            for (int i = 0; i < stones; i++) {
                float shifted = t / period + hash(seed, i + 300);
                int cycle = (int) Math.floor(shifted);
                float u = shifted - cycle;
                float ang = hash(seed + cycle * 7, i) * TWO_PI, rr = cr * .85F * Mth.sqrt(hash(seed + cycle * 7, i + 50));
                Vec3 base = feet.add(cos(ang) * rr, 0, sin(ang) * rr);
                Vec3 at = base.add(0, top * (1 - u * u), 0);
                float size = (burst ? .07F : .05F) + .03F * hash(seed, i + 90);
                if (u < .97F) {
                    if (c.soft()) c.shard(at, at.add(0, -size * 2.4, 0), size, 4, i, ICE, hail * .8F);
                    if (c.glow()) { c.line(at, at.add(0, size * 4 + u * .5, 0), size * .4F, CORE, hail * .7F, 0); c.glow(at, size * 1.6F, RIME, hail * .4F); }
                } else if (c.glow()) {
                    c.glow(base.add(0, .08, 0), .18F, CORE, hail * .9F);
                    c.ring(base.add(0, .04, 0), UP, .1F + (u - .97F) * 6, .02F, 0, TWO_PI, RIME, hail * .7F);
                }
            }
        }
        // The blow: the last of the hail breaks on the foe, and the snow comes down after it.
        if (t >= land) {
            float age = t - land, g = fade(age, life - land, 0, 12);
            hexRing(c, feet.add(0, .05, 0), UP, .5F + (float) com.jayptucker.heroesevolved.combat.PowerCombos.SPLASH_RADIUS * smooth(0, 10, age),
                    .05F, age * .02F, g * (1 - smooth(8, 16, age)));
            chips(c, feet.add(0, h * .6, 0), UP, 2.2F, age, g, seed + 50);
            snowfall(c, feet, cr * 1.2F, (float) (cloud.y - feet.y), .01F, g * .9F, seed + 77);
        }
    }

    /**
     * Snowslide, the cryokinetic's half: frost runs from both palms up into the breach in the sky and rimes its lip until
     * the far slope cracks loose; then the torrent pours down through it (billows of snow with blocks of ice tumbling in
     * them, its front coming down faster and faster) and buries the foe in a mound, a ring of powder rolling out over the
     * ground. Origin the foe's feet, target Vibe's, scale the foe's height, seed its id; the breach is {@code Snowslide.breach}.
     */
    static void avalancheSnow(Canvas c, Active a, float t) {
        if (c.solid()) return;
        Entity caster = a.bound(c), foe = comboFoe(c, a);
        Vec3 origin = a.origin(), feet = foe != null ? PowerCombos.feet(foe, c.partial) : origin;
        float h = Math.max(.6F, a.scale()), life = a.piece().ticks, f = fade(t, life, 1, 12);
        int frostAt = com.jayptucker.heroesevolved.combo.Snowslide.FROST, loose = com.jayptucker.heroesevolved.combo.Snowslide.LOOSE,
                pour = com.jayptucker.heroesevolved.combo.Snowslide.POUR, land = com.jayptucker.heroesevolved.combo.Snowslide.LAND,
                shut = com.jayptucker.heroesevolved.combo.Snowslide.SHUT;
        Vec3 sky = com.jayptucker.heroesevolved.combo.Snowslide.breach(origin);
        float mouth = com.jayptucker.heroesevolved.combo.Snowslide.MOUTH;
        int seed = a.seed() * 23 + 7;
        // Frost from both palms up into the breach, and rime round its lip until the slope cracks loose.
        float reach = smooth(frostAt - 6, frostAt + 2, t), thread = f * (1 - smooth(pour, pour + 4, t));
        if (caster instanceof Player p) palmsTo(c, p, sky.add(0, -.2, 0), reach, 1.4F, thread);
        float rime = smooth(frostAt, loose, t) * f * (1 - smooth(shut, shut + 3, t));
        if (rime > .01F) {
            hexRing(c, sky.add(0, -.1, 0), UP, mouth * 1.1F, .05F, (c.tick() % 24000 + c.tickPartial()) * .01F, rime);
            hexRing(c, sky.add(0, -.1, 0), UP, mouth * .8F, .03F, -(c.tick() % 24000 + c.tickPartial()) * .015F, rime * .6F);
            feather(c, sky.add(0, -.12, 0), UP, mouth * 1.2F, smooth(frostAt, loose, t), rime * .7F, seed);
        }
        if (t >= loose && t < loose + 4 && c.glow()) c.glow(sky.add(0, -.3, 0), mouth * 1.3F, CORE, f * (1 - smooth(loose, loose + 4, t)));
        // The torrent: from the breach down to its front, which reaches the foe at the blow; thinning after it until the breach shuts.
        float front = com.jayptucker.heroesevolved.combo.Snowslide.fallen(t);
        float pouring = f * smooth(pour - 1, pour + 1, t) * (1 - smooth(land + 2, shut, t));
        double drop = sky.y - origin.y;
        if (pouring > .01F) {
            double low = sky.y - drop * front;
            int billows = minimal() ? 5 : 12;
            float flow = (c.tick() % 24000 + c.tickPartial()) * .35F;
            if (c.soft()) for (int i = 0; i < billows; i++) {
                double y = sky.y - ((hash(seed, i) * drop + flow) % drop);
                if (y < low - .3) continue;
                float k = (float) ((sky.y - y) / drop), spread = mouth * (.7F + .5F * k);
                float ang = hash(seed, i + 30) * TWO_PI + flow * .05F;
                Vec3 at = new Vec3(origin.x + cos(ang) * spread * .5, y, origin.z + sin(ang) * spread * .5);
                c.cloud(at, spread * .8F, .9F, spread * .8F, i, ang, pouring * .85F, frost(c));
            }
            // The front: a great billow leading the fall.
            if (t < land + 1 && c.soft()) c.cloud(new Vec3(origin.x, low, origin.z), mouth * 1.1F, 1.1F, mouth * 1.1F, 7, flow * .1F, pouring, frost(c));
            // Blocks of ice tumbling in it.
            int blocks = minimal() ? 3 : 8;
            for (int i = 0; i < blocks; i++) {
                double y = sky.y - ((hash(seed, i + 60) * drop + flow * 1.2) % drop);
                if (y < low) continue;
                float ang = hash(seed, i + 70) * TWO_PI, rr = mouth * .6F * hash(seed, i + 80);
                Vec3 at = new Vec3(origin.x + cos(ang) * rr, y, origin.z + sin(ang) * rr);
                float s = .22F + .18F * hash(seed, i + 90), spin = flow * .3F + i;
                if (c.soft()) c.box(at, s, s * .8F, s, spin, spin * .7F, 0, ICE, pouring * .75F);
                if (c.glow()) c.glow(at, s * 1.4F, RIME, pouring * .2F);
            }
        }
        // The burial: a mound of snow round the foe with blocks of ice in it, a ring of powder rolling out, and a glint of cold.
        if (t >= land) {
            float age = t - land, g = fade(age, life - land, 0, 14);
            float settle = smooth(0, 6, age);
            if (c.soft()) {
                int mound = minimal() ? 4 : 9;
                for (int i = 0; i < mound; i++) {
                    float ang = i * TWO_PI / mound + hash(seed, i + 120);
                    double d = i == 0 ? 0 : .7 + .9 * hash(seed, i + 130);
                    Vec3 at = feet.add(cos(ang) * d, (i == 0 ? h * .55 : .35) * (1.3 - .3 * settle), sin(ang) * d);
                    float size = (i == 0 ? Math.max(1.1F, h * .6F) : .9F) * (1.1F - .1F * settle);
                    c.cloud(at, size, size * .8F, size, i, ang, g * .95F, frost(c));
                }
                int ring = minimal() ? 4 : 10;
                for (int i = 0; i < ring && age < 22; i++) {
                    float ang = i * TWO_PI / ring + hash(seed, i + 140) * .3F;
                    double d = 1.2 + (float) com.jayptucker.heroesevolved.combat.PowerCombos.SPLASH_RADIUS * (1 - Math.exp(-age / 5));
                    c.cloud(feet.add(cos(ang) * d, .35 + age * .02, sin(ang) * d), .9F, .6F, .9F, i, ang, .6F * g * (1 - age / 22), frost(c));
                }
                for (int i = 0; i < 4; i++) {
                    float ang = i * TWO_PI / 4 + hash(seed, i + 150);
                    Vec3 at = feet.add(cos(ang) * .9, .3 + hash(seed, i + 155) * h * .5, sin(ang) * .9);
                    c.box(at, .28F, .22F, .28F, ang, .4F * hash(seed, i + 160), .3F, ICE, g * .7F);
                }
            }
            hexRing(c, feet.add(0, .05, 0), UP, .8F + (float) com.jayptucker.heroesevolved.combat.PowerCombos.SPLASH_RADIUS * smooth(0, 10, age),
                    .06F, age * .02F, g * (1 - smooth(8, 18, age)));
            chips(c, feet.add(0, h * .7, 0), UP, 2.6F, age, g, seed + 40);
            if (age < 4 && c.glow()) c.glow(feet.add(0, h * .6, 0), 3, CORE, f * (1 - age / 4));
            snowfall(c, feet, 3, (float) drop, .01F, g * .7F, seed + 88);
        }
    }

    // ------------------------------------------------------------------
    // Glass Choir (combo/GlassChoir)
    // ------------------------------------------------------------------

    /** A point on a glaze: an upright ellipsoid {@code rx} round and {@code ry} high about {@code mid}, at angle and height. */
    private static Vec3 onGlaze(Vec3 mid, float rx, float ry, float ang, float y) {
        float v = clamp(y / ry, -.97F, .97F), r = rx * (float) Math.sqrt(1 - v * v) + .02F;
        return mid.add(cos(ang) * r, y, sin(ang) * r);
    }

    /**
     * Glass Choir, the cryokinetic's half: cold mist from both palms runs to the foe's feet and frost climbs it, rims
     * rising, until it stands in a thin glaze of ice that catches a sheen once. Every note that lands cracks it: the
     * cracks start on the side the sound came from and run round and up the glaze, white as they open, and the whole
     * glaze shivers and brightens; the more notes, the more cracks. At the blow it bursts: shards and chips thrown
     * out, a rime ring, a flash and snow. Origin the foe's feet, target the sonic's, scale the foe's height, seed its id.
     */
    static void shatterGlaze(Canvas c, Active a, float t) {
        if (c.solid()) return;
        Entity caster = a.bound(c), foe = comboFoe(c, a);
        Vec3 feet = foe != null ? PowerCombos.feet(foe, c.partial) : a.origin();
        float h = Math.max(.6F, a.scale()), width = foe != null ? PowerCombos.width(foe) : .6F;
        float life = a.piece().ticks, f = fade(t, life, 1, 10);
        int glazed = com.jayptucker.heroesevolved.combo.GlassChoir.GLAZED, notes = com.jayptucker.heroesevolved.combo.GlassChoir.NOTES,
                land = com.jayptucker.heroesevolved.combo.GlassChoir.LAND;
        int seed = a.seed() * 23 + 5;
        Vec3 ground = feet.add(0, .04, 0);
        float rx = width * .72F + .2F, ry = h * .58F;
        Vec3 mid = feet.add(0, h * .5, 0);
        Vec3 toward = a.target().subtract(feet);
        float facing = (float) Math.atan2(toward.z, toward.x);
        // The frost, from the palms to the feet, and the rims climbing.
        float standing = 1 - smooth(land, land + 1, t);
        if (caster instanceof Player p && t < glazed + 3)
            palmsTo(c, p, ground.add(0, .3, 0), smooth(0, 6, t), .45F, f * (1 - smooth(glazed, glazed + 3, t)));
        feather(c, ground, UP, rx * 1.9F, smooth(2, glazed, t), f * standing * .8F, seed);
        float climb = smooth(1, glazed, t);
        for (int k = 0; k < 3; k++) {
            float y = h * Math.min(1, climb * (1.1F - k * .3F));
            hexRing(c, feet.add(0, y, 0), UP, rx + .05F, .022F, k * .6F + t * .02F, f * (1 - smooth(glazed, glazed + 3, t)) * .9F);
        }
        if (standing > 0) {
            // The glaze: a thin skin of ice grown up from the feet, with frost facets on it.
            float grown = climb, shiver = 0;
            for (int i = 0; i < notes; i++) {
                float since = t - com.jayptucker.heroesevolved.combo.GlassChoir.ringsAt(i);
                if (since >= 0 && since < 4) shiver = Math.max(shiver, 1 - since / 4);
            }
            float wobble = shiver * .04F * sin(t * 9);
            if (c.soft()) c.shell(feet.add(0, ry * grown * .86, 0), rx + wobble, ry * grown, rx + wobble, PI, ICE,
                    f * standing * (.18F + .12F * shiver), .3F, PLAIN, 0);
            if (c.glow() && grown > .3F)
                c.shell(feet.add(0, ry * grown * .86, 0), rx * 1.01F, ry * grown, rx * 1.01F, PI, RIME, f * standing * .2F * shiver, .5F, PLAIN, 0);
            int facets = minimal() ? 5 : 9;
            for (int i = 0; i < facets; i++) {
                float ang = i * TWO_PI / facets + hash(seed, i) * .5F, y = (hash(seed, i + 9) - .45F) * ry * 1.4F;
                float at = .2F + .6F * (y / ry * .5F + .5F);
                float show = smooth(glazed * at - 2, glazed * at + 2, t);
                if (show <= 0) continue;
                Vec3 base = onGlaze(mid, rx, ry, ang, y), tip = onGlaze(mid, rx * 1.12F, ry, ang + .12F, y + .3F * h * .3F);
                crystal(c, base, base.lerp(tip, show), .07F + .04F * hash(seed, i + 3), 4, ang, f * standing * .8F);
            }
            // Once whole: a sheen across it.
            if (c.glow() && t >= glazed && t < glazed + 6) {
                float s = smooth(glazed, glazed + 6, t);
                float ang = facing + PI / 2 - PI * s;
                c.line(onGlaze(mid, rx * 1.02F, ry, ang, -ry * .85F), onGlaze(mid, rx * 1.02F, ry, ang, ry * .85F), .1F, CORE,
                        f * (1 - s) * .8F, f * (1 - s) * .8F);
            }
            // The cracks: each note opens a few more, from the side the sound came from, round and up the glaze.
            int per = minimal() ? 2 : 3;
            for (int i = 0; i < notes; i++) {
                int rings = com.jayptucker.heroesevolved.combo.GlassChoir.ringsAt(i);
                if (t < rings) continue;
                float open = smooth(rings, rings + 2.5F, t), fresh = 1 - smooth(rings, rings + 6, t);
                for (int j = 0; j < per; j++) {
                    int s = seed + i * 31 + j * 7;
                    float ang = facing + (hash(s, 1) - .5F) * (1.2F + i * .7F), y = (hash(s, 2) - .5F) * ry * 1.1F;
                    int segs = 5;
                    Vec3 prev = onGlaze(mid, rx * 1.01F, ry, ang, y);
                    for (int k = 1; k <= segs; k++) {
                        float reach = open * segs - (k - 1);
                        if (reach <= 0) break;
                        float nAng = ang + (hash(s, k + 10) - .5F) * .7F + (j % 2 == 0 ? .25F : -.25F);
                        float nY = clamp(y + (hash(s, k + 20) - .4F) * ry * .45F, -ry * .9F, ry * .9F);
                        Vec3 next = onGlaze(mid, rx * 1.01F, ry, nAng, nY);
                        Vec3 end = prev.lerp(next, Math.min(1, reach));
                        float lit = f * (.55F + .45F * fresh + .4F * shiver);
                        if (c.soft()) c.line(prev, end, .05F, DEEP, lit * .5F, lit * .5F);
                        if (c.glow()) c.line(prev, end, .022F + .02F * fresh, CORE, lit, lit * .8F);
                        // A short branch off every other joint.
                        if (k % 2 == 0 && reach >= 1) {
                            Vec3 twig = onGlaze(mid, rx * 1.01F, ry, nAng + (hash(s, k + 30) - .5F) * .9F, nY + (hash(s, k + 40) - .5F) * ry * .4F);
                            if (c.glow()) c.line(next, next.lerp(twig, .5), .015F, RIME, lit * .7F, lit * .2F);
                        }
                        ang = nAng; y = nY; prev = next;
                    }
                }
                // Where the note struck: a white star on the glaze.
                if (c.glow() && fresh > 0) {
                    Vec3 hit = onGlaze(mid, rx * 1.03F, ry, facing, (i - 1.5F) * ry * .2F);
                    c.glow(hit, .25F + .1F * i, CORE, f * fresh * .8F);
                }
            }
        }
        // The burst.
        if (t >= land) {
            float age = t - land, g = fade(age, life - land, 0, 12);
            float size = Math.max(1, rx / .6F);
            int dirs = minimal() ? 6 : 11;
            for (int i = 0; i < dirs; i++) {
                float ang = i * TWO_PI / dirs + hash(seed, i + 140) * .4F;
                Vec3 out = new Vec3(cos(ang), .25 + .55 * hash(seed, i + 150), sin(ang));
                chips(c, mid, out, 2.4F * size, age, g, seed + i * 9);
                if (age < 14) {
                    double speed = .36 + .2 * hash(seed, i + 160);
                    Vec3 at = mid.add(out.normalize().scale(speed * age)).add(0, -.03 * age * age, 0);
                    Vec3 tip = at.add(new Vec3(cos(ang + age * .5F), .5, sin(ang + age * .5F)).normalize().scale(.32 * size));
                    crystal(c, at, tip, .1F * size, 4, ang + age * .3F, g * (1 - smooth(9, 14, age)));
                }
            }
            hexRing(c, ground, UP, .6F + (float) com.jayptucker.heroesevolved.combat.PowerCombos.SPLASH_RADIUS * smooth(0, 10, age), .06F,
                    age * .02F, g * (1 - smooth(8, 18, age)));
            feather(c, ground, UP, 2.2F * size, 1, g * (1 - smooth(6, 20, age)), seed + 5);
            if (age < 3 && c.glow()) c.glow(mid, 1.6F * size, CORE, f * (1 - age / 3));
            snowfall(c, feet, 2.5F, 3.5F, .02F, g * .7F, seed + 99);
        }
    }
}

package com.jayptucker.heroesevolved.shade;

import com.jayptucker.heroesevolved.newpower.NewPowers;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.ChainBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.WebBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * The one place Shade looks at light. Three questions: is this ground dark ({@link #lit}), which way does a body's shadow
 * fall and how far ({@link #light}, {@link #fall}), and can a shadow get from here to there ({@link #reach}). The server
 * asks for every move and the client asks the same things to draw them, each from its own copy of the world and its own
 * cache.
 *
 * <p>Sky light is no help (it is 15 under open sky and 14 beside a wall at noon), so a ray goes toward the sun, which passes
 * straight overhead from east to west. For a lamp the light itself is climbed: block light grows by one a block toward what
 * gives it, so at most fifteen steps up it stands the lamp. (How it falls off between the six neighbours, which the design
 * suggested, only knows eight directions.)
 */
public final class Shadows {
    public enum Kind { SUN, MOON, LAMP, NONE }

    /**
     * The light on a body. {@code to}: which way the sun or the moon is; {@code lamp}: where a lamp stands. {@code strong}:
     * how black a shadow it throws, 0 to 1.
     */
    public record Light(Kind kind, Vec3 to, @Nullable Vec3 lamp, float strong) {
        /** The way a shadow falls at {@code feet}: level, one long. */
        public Vec3 away(Vec3 feet) {
            Vec3 d = lamp != null ? new Vec3(feet.x - lamp.x, 0, feet.z - lamp.z) : new Vec3(-to.x, 0, -to.z);
            return d.lengthSqr() < 1e-5 ? new Vec3(to.x > 0 ? -1 : 1, 0, 0) : d.normalize();
        }
        /** How long the shadow of something {@code height} tall is, from its feet. */
        public double length(Vec3 feet, double height) {
            if (kind == Kind.NONE) return ShadeGeometry.SHORTEST;
            double long_;
            if (lamp != null) {
                double above = lamp.y - feet.y, far = Math.hypot(feet.x - lamp.x, feet.z - lamp.z);
                long_ = above <= height * 1.06 ? ShadeGeometry.LONGEST : far * height / (above - height);
            } else long_ = height * Math.hypot(to.x, to.z) / Math.max(.04, to.y);
            return Math.clamp(long_, ShadeGeometry.SHORTEST, ShadeGeometry.LONGEST);
        }
        /** Where on level ground at {@code ground} the shadow of a point falls. */
        public Vec3 cast(Vec3 point, double ground) {
            double up = Math.max(0, point.y - ground);
            if (lamp != null) {
                double h = Math.max(.3, lamp.y - ground), k = h / Math.max(h - up, h * .11);
                return new Vec3(lamp.x + (point.x - lamp.x) * k, ground, lamp.z + (point.z - lamp.z) * k);
            }
            if (kind == Kind.NONE) return new Vec3(point.x, ground, point.z);
            double k = up / Math.max(.08, to.y);
            return new Vec3(point.x - to.x * k, ground, point.z - to.z * k);
        }
    }

    /** A body's shadow on the ground: where it starts, where it ends, the light that throws it, whether there is one to see. */
    public record Fall(Vec3 foot, Vec3 tip, Light light, boolean lies) {
        public Vec3 along() { Vec3 d = tip.subtract(foot).multiply(1, 0, 1); return d.lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : d.normalize(); }
        public double length() { return Math.hypot(tip.x - foot.x, tip.z - foot.z); }
        /** How far {@code point} is from the middle line of it, over the ground; far off if it is on another floor. */
        public double off(Vec3 point) {
            if (Math.abs(point.y - foot.y) > 2.2 && Math.abs(point.y - tip.y) > 2.2) return 99;
            double dx = tip.x - foot.x, dz = tip.z - foot.z, l = dx * dx + dz * dz, k = l < 1e-6 ? 0 : Math.clamp(((point.x - foot.x) * dx + (point.z - foot.z) * dz) / l, 0, 1);
            return Math.hypot(point.x - foot.x - dx * k, point.z - foot.z - dz * k);
        }
    }

    /** A way over the ground: how much of it is lit, how long it is, and its points. {@code got}: it arrives. */
    public record Way(List<Vec3> points, double lit, double total, boolean got) {
        public Vec3 end() { return points.getLast(); }
        public Vec3 at(double k) {
            double want = Math.clamp(k, 0, 1) * (points.size() - 1);
            int i = Math.min(points.size() - 1, (int) want);
            return i + 1 < points.size() ? points.get(i).lerp(points.get(i + 1), want - i) : points.get(i);
        }
    }

    // ---- What each side remembers

    private static final class Side {
        /** Lit or not, by half block, with the tick each is good until (sign: lit positive, dark negative). */
        final Long2LongOpenHashMap lit = new Long2LongOpenHashMap();
        final Map<Entity, Long> fellAt = new WeakHashMap<>();
        final Map<Entity, Fall> falls = new WeakHashMap<>();
        long heldAt = -1000, nearAt = -1000, patchedAt = -1000;
        List<Patch> patches = List.of();
        List<Vec3> held = List.of();
        List<Near> near = List.of();
        @Nullable Level level;
    }
    /**
     * A light no block gives: the evening of the old land through a Worldwalker's seam ({@code low}: it comes in level, at any
     * hour), or an Aurora, who glows at night, or a Redshift's late image.
     */
    public record Near(Vec3 at, boolean low) {}
    /**
     * Ground that is dark though the sun is on it, because of what another power has put up: a grown tree of an
     * Overgrowth's, or whatever a Heavyweight holds. {@code by} is the plant ({@code GrowthGeometry.Grown}) or the
     * {@code HeftEntity}; {@code owner} who put it there.
     */
    public record Patch(Vec3 at, double radius, Object by, int owner) { boolean covers(Vec3 p) { return Math.abs(p.y - at.y) < 3 && Math.hypot(p.x - at.x, p.z - at.z) < radius; } }
    /** Where the client keeps its own ({@code ClientShade}): this class loads on a server too. */
    public static java.util.function.Function<Level, List<Near>> clientNear = level -> List.of();
    private static final Side CLIENT = new Side();
    /** By dimension: two Shades in two worlds don't keep emptying each other's. */
    private static final Map<net.minecraft.resources.ResourceKey<Level>, Side> SERVER = new java.util.HashMap<>();
    /** Ticks an answer about a half block of ground is good for. */
    private static final int KEEP = 12;

    private Shadows() {}

    private static Side side(Level level) {
        Side side = level.isClientSide ? CLIENT : SERVER.computeIfAbsent(level.dimension(), d -> new Side());
        if (side.level != level) { side.lit.clear(); side.level = level; side.heldAt = side.nearAt = side.patchedAt = -1000; }
        else if (side.lit.size() > 24_000) side.lit.clear();
        return side;
    }
    /** A light was covered, opened or set down: every answer is asked again. */
    static void changed(Level level) { Side side = side(level); side.lit.clear(); side.fellAt.clear(); }
    static void clear() { SERVER.clear(); }

    // ---- The sky

    /** Which way the sun is; its height is the y, 1 straight up. It passes from east to west and never leans. */
    public static Vec3 sun(Level level) { float a = level.getSunAngle(1); return new Vec3(-Mth.sin(a), Mth.cos(a), 0); }

    private static boolean sky(Level level) { return level.dimensionType().hasSkyLight() && !level.dimensionType().hasCeiling() && !level.dimensionType().hasFixedTime(); }
    /** The sun is up and this world has one. */
    public static boolean day(Level level) { return sky(level) && sun(level).y > .05; }
    private static boolean moon(Level level) { return sky(level) && sun(level).y < -.05 && level.getMoonPhase() != 4; }
    /** Snow or sand by day: so bright round about that a shadow on it shows twice as well, even in the shade. */
    public static boolean glares(Level level, Vec3 at) {
        if (!day(level)) return false;
        BlockPos in = BlockPos.containing(at.x, at.y + .05, at.z);
        BlockState here = level.getBlockState(in), under = level.getBlockState(in.below());
        return here.is(net.minecraft.tags.BlockTags.SNOW) || under.is(net.minecraft.tags.BlockTags.SNOW) || under.is(net.minecraft.tags.BlockTags.SAND);
    }
    /** A night without a moon. */
    public static boolean newMoon(Level level) { return sky(level) && sun(level).y < -.05 && level.getMoonPhase() == 4; }
    /** The sun or the moon is low enough to lay a shadow right across the land. */
    public static boolean low(Level level) { double h = Math.abs(sun(level).y); return sky(level) && h > .05 && h < ShadeGeometry.ROAD_LOW && (day(level) || moon(level)); }

    /** Nothing stands between {@code from} and the sky {@code to}ward it. */
    private static boolean open(Level level, Vec3 from, Vec3 to) {
        BlockPos at = BlockPos.containing(from);
        if (!level.hasChunkAt(at)) return true;
        if (level.getBrightness(LightLayer.SKY, at) == 0) return false;
        double far = to.y > .5 ? 48 : 64;
        Vec3 end = from.add(to.scale(far));
        return BlockGetter.traverseBlocks(from, end, level, (l, pos) -> {
            if (!l.hasChunkAt(pos) || pos.getY() >= l.getMaxBuildHeight()) return Boolean.TRUE;
            // Above everything in its column, most of the way there is only air.
            if (pos.getY() > l.getHeight(Heightmap.Types.WORLD_SURFACE, pos.getX(), pos.getZ())) return null;
            BlockState state = l.getBlockState(pos);
            // What nobody can see (a barrier, water) throws no shadow.
            if (state.isAir() || state.getRenderShape() == net.minecraft.world.level.block.RenderShape.INVISIBLE) return null;
            VoxelShape shape = state.getVisualShape(l, pos, CollisionContext.empty());
            return !shape.isEmpty() && shape.clip(from, end, pos) != null ? Boolean.FALSE : null;
        }, l -> Boolean.TRUE);
    }

    // ---- Is this ground dark?

    /** Torches and lanterns in people's hands: light nothing else knows of. */
    private static List<Vec3> held(Level level, Side side) {
        long now = level.getGameTime();
        if (now - side.heldAt < 5 && now >= side.heldAt) return side.held;
        side.heldAt = now;
        List<Vec3> out = null;
        for (Player p : level.players()) if (!p.isSpectator() && carriesLight(p)) { if (out == null) out = new ArrayList<>(); out.add(p.position().add(0, 1.2, 0)); }
        return side.held = out == null ? List.of() : out;
    }
    /** Whether {@code body} holds something that burns or glows. */
    public static boolean carriesLight(LivingEntity body) {
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = body.getItemInHand(hand);
            if (stack.is(Items.LAVA_BUCKET) || stack.getItem() instanceof BlockItem item && item.getBlock().defaultBlockState().getLightEmission() >= ShadeGeometry.BRIGHT) return true;
        }
        return false;
    }

    /** The patches in {@code level}, worked out every other tick; none without a sun to stand in the way of. */
    public static List<Patch> patches(Level level) {
        Side side = side(level);
        long now = level.getGameTime();
        if (now - side.patchedAt < 2 && now >= side.patchedAt) return side.patches;
        side.patchedAt = now;
        if (!day(level)) return side.patches = List.of();
        List<Patch> out = new ArrayList<>();
        Vec3 sun = sun(level);
        double lean = Math.min(2.5, Math.abs(sun.x) / Math.max(.1, sun.y)), way = -Math.signum(sun.x);
        com.jayptucker.heroesevolved.overgrowth.Shelter.shade(level, (plant, at, high, wide, owner) -> out.add(new Patch(at.add(way * Math.min(8, lean * high), 0, 0), wide, plant, owner)));
        for (Player p : level.players()) {
            int weight = 0;
            Entity over = null;
            for (Entity e : p.getPassengers()) if (e instanceof com.jayptucker.heroesevolved.entity.HeftEntity heft && heft.held()) { weight += heft.weight(); over = heft; }
            if (over != null) out.add(new Patch(p.position().add(way * Math.min(5, lean * 2), 0, 0), com.jayptucker.heroesevolved.heavyweight.HeavyweightGeometry.throwsDark(weight), over, p.getId()));
        }
        return side.patches = List.copyOf(out);
    }
    /** The patch of dark {@code point} is in, or null. */
    public static @Nullable Patch patch(Level level, Vec3 point) { for (Patch patch : patches(level)) if (patch.covers(point)) return patch; return null; }

    /** Whether light falls on the ground at {@code point} (a little above it). By night the open land is dark. */
    public static boolean lit(Level level, Vec3 point) {
        Side side = side(level);
        long key = BlockPos.asLong(Mth.floor(point.x * 2), Mth.floor(point.y * 2 + .1), Mth.floor(point.z * 2)), now = level.getGameTime();
        for (Vec3 torch : held(level, side)) if (torch.distanceToSqr(point) < ShadeGeometry.HELD_LIGHT * ShadeGeometry.HELD_LIGHT && Dusk.at(level, point) == null) return true;
        // Asked before what is remembered: what makes these moves about.
        if (patch(level, point) != null && level.getBrightness(LightLayer.BLOCK, BlockPos.containing(point.x, point.y + .1, point.z)) < ShadeGeometry.BRIGHT) return false;
        long known = side.lit.get(key);
        if (known != 0 && Math.abs(known) > now && Math.abs(known) <= now + KEEP + 1) return known > 0;
        boolean lit = look(level, point);
        side.lit.put(key, lit ? now + KEEP : -(now + KEEP));
        return lit;
    }
    private static boolean look(Level level, Vec3 point) {
        BlockPos pos = BlockPos.containing(point.x, point.y + .1, point.z);
        if (!level.hasChunkAt(pos) || Dusk.at(level, point) != null) return false;
        if (level.getBrightness(LightLayer.BLOCK, pos) >= ShadeGeometry.BRIGHT) return true;
        return day(level) && open(level, point.add(0, .15, 0), sun(level));
    }

    /** What a block of lit ground counts for: half with no sun to stand in, or after a Shade has found the New Moon. */
    public static double weight(Level level, boolean newMoon) {
        return (level.isRaining() && sky(level) ? .5 : 1) * (newMoon ? .5 : 1);
    }

    // ---- Which way does it fall?

    private static List<Near> near(Level level) {
        Side side = side(level);
        long now = level.getGameTime();
        if (now - side.nearAt < 2 && now >= side.nearAt) return side.near;
        side.nearAt = now;
        if (!(level instanceof net.minecraft.server.level.ServerLevel here)) return side.near = clientNear.apply(level);
        List<Near> out = null;
        for (var seam : com.jayptucker.heroesevolved.worldwalking.Seams.in(here)) if (seam.open()) { if (out == null) out = new ArrayList<>(); out.add(new Near(seam.at(), true)); }
        if (!day(level)) for (var p : here.players()) if (NewPowers.wields(p, NewPowers.AURORA)) { if (out == null) out = new ArrayList<>(); out.add(new Near(p.position().add(0, 1.5, 0), false)); }
        if (!day(level)) for (var road : com.jayptucker.heroesevolved.redshift.Reactions.roads(here)) for (var image : road.images) { if (out == null) out = new ArrayList<>(); out.add(new Near(road.at(image.s).add(0, 1.1, 0), false)); }
        return side.near = out == null ? List.of() : out;
    }
    /** The nearest of those that falls on {@code feet}, as a lamp, or null. An Aurora throws no shadow of her own by it. */
    private static @Nullable Light other(Level level, Vec3 feet) {
        Light best = null;
        double least = ShadeGeometry.SEAM_LIGHT;
        for (Near n : near(level)) {
            double d = n.at.distanceTo(feet);
            if (d >= least || !n.low && (d > ShadeGeometry.AURORA_LIGHT || Math.hypot(n.at.x - feet.x, n.at.z - feet.z) < .9)) continue;
            least = d;
            best = new Light(Kind.LAMP, new Vec3(0, 1, 0), n.low ? new Vec3(n.at.x, Math.min(n.at.y, feet.y + .5), n.at.z) : n.at, (float) (n.low ? .9 : .6) * (float) Math.clamp(2 * (1 - d / (n.low ? ShadeGeometry.SEAM_LIGHT : ShadeGeometry.AURORA_LIGHT)), .3, 1));
        }
        return best;
    }

    /** The light on something standing at {@code feet}. */
    public static Light light(Level level, Vec3 feet, double height) {
        Vec3 sun = sun(level), middle = feet.add(0, Math.max(.3, height * .6), 0);
        if (!level.hasChunkAt(BlockPos.containing(feet))) return new Light(Kind.NONE, new Vec3(0, 1, 0), null, 0);
        if (Dusk.at(level, feet) == null) {
            Light other = other(level, feet);
            if (other != null) return other;
            if (day(level) && open(level, middle, sun)) return new Light(Kind.SUN, sun, null, (float) (Math.clamp(sun.y * 4, .35, 1) * (level.isRaining() ? .5 : 1)));
            BlockPos at = BlockPos.containing(middle);
            int bright = level.getBrightness(LightLayer.BLOCK, at);
            if (bright >= 4) {
                Vec3 lamp = lamp(level, at, bright);
                if (lamp != null) return new Light(Kind.LAMP, new Vec3(0, 1, 0), lamp, Math.clamp(bright / 11F, .3F, 1));
            }
        }
        if (moon(level) && open(level, middle, sun.scale(-1))) return new Light(Kind.MOON, sun.scale(-1), null, .4F);
        // In the shade, or in the dark: it falls the way the sun would have it, and there is nothing to see it by.
        Vec3 to = day(level) ? sun : sky(level) ? sun.scale(-1) : new Vec3(.5, .86, 0);
        return new Light(Kind.NONE, to.y < .1 ? new Vec3(to.x, .3, 0).normalize() : to, null, 0);
    }

    /** Climbs the light from {@code at} to what gives it. */
    private static @Nullable Vec3 lamp(Level level, BlockPos at, int bright) {
        BlockPos.MutableBlockPos pos = at.mutable(), look = new BlockPos.MutableBlockPos();
        for (int step = 0; step < 16; step++) {
            if (level.getBlockState(pos).getLightEmission(level, pos) >= bright) return Vec3.atCenterOf(pos).add(0, .1, 0);
            int best = bright;
            Direction way = null;
            // Level ways first: a lamp up a wall is reached along the floor it lights, not through the ceiling.
            for (Direction d : WAYS) {
                look.setWithOffset(pos, d);
                if (!level.hasChunkAt(look)) continue;
                int there = Math.max(level.getBrightness(LightLayer.BLOCK, look), level.getBlockState(look).getLightEmission(level, look));
                if (there > best) { best = there; way = d; }
            }
            if (way == null) return step == 0 ? null : Vec3.atCenterOf(pos);
            pos.move(way); bright = best;
        }
        return null;
    }
    private static final Direction[] WAYS = {Direction.EAST, Direction.WEST, Direction.NORTH, Direction.SOUTH, Direction.UP, Direction.DOWN};

    /** The shadow {@code body} throws now, worked out every other tick. */
    public static Fall fall(Entity body) {
        Level level = body.level();
        Side side = side(level);
        long now = level.getGameTime();
        Long at = side.fellAt.get(body);
        Fall known = side.falls.get(body);
        if (at != null && known != null && now - at < 2 && now >= at) return known;
        Fall fall = drop(level, body.position(), Math.max(.3, body.getBbHeight()), body.onGround());
        side.falls.put(body, fall); side.fellAt.put(body, now);
        return fall;
    }

    /** The shadow of something {@code height} tall whose feet are at {@code feet}: in the air, it lies on the ground below. */
    public static Fall drop(Level level, Vec3 feet, double height, boolean standing) {
        Light light = light(level, feet, height);
        double ground = ground(level, feet.x, feet.y, feet.z, .6, .8);
        Vec3 foot;
        if (standing || !Double.isNaN(ground)) foot = new Vec3(feet.x, Double.isNaN(ground) ? feet.y : ground, feet.z);
        else {
            // It comes down along the light: under a flyer at noon, far off to the side in the evening.
            Vec3 away = light.away(feet);
            double slope = light.kind == Kind.NONE ? 0 : light.lamp != null
                    ? Math.min(3, Math.hypot(feet.x - light.lamp.x, feet.z - light.lamp.z) / Math.max(.4, light.lamp.y - feet.y)) : Math.min(4, Math.hypot(light.to.x, light.to.z) / Math.max(.1, light.to.y));
            if (light.lamp != null && light.lamp.y <= feet.y + .4) slope = 0;
            Vec3 at = feet;
            foot = null;
            for (int i = 0; i < 128 && foot == null; i++) {
                Vec3 next = at.add(away.x * slope * .5, -.5, away.z * slope * .5);
                double g = level.hasChunkAt(BlockPos.containing(next)) ? ground(level, next.x, at.y, next.z, 0, .8) : Double.NaN;
                if (!Double.isNaN(g)) foot = new Vec3(next.x, g, next.z);
                at = next;
            }
            if (foot == null) return new Fall(feet, feet, light, false);
        }
        double length = light.length(foot, height);
        Vec3 way = light.away(feet), tip = foot;
        double y = foot.y;
        for (double d = .5; d <= length + 1e-6; d += .5) {
            double g = ground(level, foot.x + way.x * d, y, foot.z + way.z * d, 1.05, 2.2);
            if (Double.isNaN(g)) break;
            y = g; tip = new Vec3(foot.x + way.x * d, g, foot.z + way.z * d);
        }
        return new Fall(foot, tip, light, light.kind != Kind.NONE);
    }

    /** Whether {@code point} lies in the shadow of {@code body}. */
    public static boolean in(Entity body, Vec3 point) { return fall(body).off(point) < ShadeGeometry.HALF + body.getBbWidth() * .3; }

    // ---- Can a shadow get from here to there?

    /** What a shadow passes under or between: no wall to it, nor to somebody lying flat. */
    public static boolean passes(BlockState state) {
        var block = state.getBlock();
        return block instanceof DoorBlock || block instanceof TrapDoorBlock || block instanceof FenceGateBlock || block instanceof FenceBlock || block instanceof WebBlock
                || block instanceof ChainBlock || block instanceof IronBarsBlock && !state.getSoundType().equals(net.minecraft.world.level.block.SoundType.GLASS);
    }

    /**
     * The top of the ground at {@code x, z}, no more than {@code up} above {@code y} and {@code down} below it, with nothing
     * solid lying on it. Water and lava are ground to a shadow. NaN when there is none.
     */
    public static double ground(Level level, double x, double y, double z, double up, double down) {
        int top = Mth.floor(y + up) + 1, bottom = Mth.floor(y - down - .001);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(Mth.floor(x), top, Mth.floor(z));
        if (!level.hasChunkAt(pos)) return Double.NaN;
        boolean covered = false;
        for (int by = top; by >= bottom; by--) {
            pos.setY(by);
            BlockState state = level.getBlockState(pos);
            if (state.isAir()) { covered = false; continue; }
            if (!state.getFluidState().isEmpty()) {
                double surface = by + state.getFluidState().getHeight(level, pos);
                if (!covered && surface <= y + up + 1e-3 && surface >= y - down - 1e-3) return surface;
                covered = true;
                continue;
            }
            VoxelShape shape = passes(state) ? net.minecraft.world.phys.shapes.Shapes.empty() : state.getCollisionShape(level, pos);
            if (shape.isEmpty()) { covered = false; continue; }
            double surface = by + Math.min(1, shape.max(Direction.Axis.Y));
            if (!covered && surface <= y + up + 1e-3) return surface >= y - down - 1e-3 ? surface : Double.NaN;
            covered = shape.min(Direction.Axis.Y) < .2;
        }
        return Double.NaN;
    }

    /** Walks a straight line over the ground, half a block at a time, and adds up how much of it is lit. */
    public static Way walk(Level level, Vec3 from, Vec3 to, int power, double weight, double most) {
        double dx = to.x - from.x, dz = to.z - from.z, far = Math.hypot(dx, dz);
        int steps = Math.max(1, (int) Math.ceil(far * 2));
        double up = power >= ShadeGeometry.WALLS ? 6 : 1.05, down = power >= ShadeGeometry.WALLS ? 12 : 3, y = from.y, lit = 0, total = 0;
        List<Vec3> points = new ArrayList<>(steps + 1);
        points.add(from);
        for (int i = 1; i <= steps; i++) {
            double k = i / (double) steps, x = from.x + dx * k, z = from.z + dz * k, g = ground(level, x, y, z, 1.05, 1.6);
            if (Double.isNaN(g)) g = ground(level, x, y, z, up, down);
            if (Double.isNaN(g)) return new Way(points, lit, total, false);
            Vec3 at = new Vec3(x, g, z);
            double step = far / steps + Math.max(0, Math.abs(g - y) - .6);
            total += step;
            if (lit(level, at)) lit += step * weight;
            points.add(at);
            y = g;
            if (total > most) return new Way(points, lit, total, false);
        }
        return new Way(points, lit, total, Math.abs(y - to.y) < 1.6);
    }

    /** Where {@code p}'s own shadow lies: under them, or, while they lie in it, where they are. */
    public static Fall own(Player p) { return fall(p); }

    /** How much lit ground {@code p}'s shadow can cross ({@link ShadeGeometry#lit}). */
    public static double stretch(Player p, int level) { return ShadeGeometry.lit(level); }

    /**
     * The way from {@code p}'s shadow to the nearest part of {@code to}'s, or null when it can't get there: too much light
     * lies between, or a wall. Touching the tip of a shadow is touching whoever stands at the other end.
     */
    public static @Nullable Way reach(Player p, Entity to, int level, double stretch, double weight) { return reach(p, own(p), fall(to), level, stretch, weight, ShadeGeometry.DARK); }

    public static @Nullable Way reach(Player p, Fall own, Fall theirs, int level, double stretch, double weight, double most) {
        Vec3 near = own.foot;
        double least = Double.MAX_VALUE;
        Way best = null;
        double long_ = theirs.lies ? theirs.length() : 0;
        if (Math.hypot(theirs.foot.x - near.x, theirs.foot.z - near.z) - long_ - own.length() > most) return null;
        int parts = Math.min(8, (int) Math.ceil(long_ / 1.5));
        for (int start = 0; start < (own.lies && own.length() > 1.4 ? 2 : 1); start++) {
            Vec3 from = start == 0 ? own.foot : own.tip;
            for (int i = 0; i <= parts; i++) {
                Vec3 there = parts == 0 ? theirs.foot : theirs.foot.lerp(theirs.tip, i / (double) parts);
                double flat = Math.hypot(there.x - from.x, there.z - from.z);
                if (flat > most) continue;
                Way way = walk(p.level(), from, there, level, weight, most);
                // The last step is on their own shadow, which is dark whatever lights the ground beside it.
                double lit = Math.max(0, way.lit - .8 * weight);
                if (!way.got || lit > stretch) continue;
                double cost = lit * 3 + way.total * .25;
                if (cost < least) { least = cost; best = start == 0 ? way : from(own, way); }
            }
        }
        return best;
    }
    /** A way that leaves from the tip of a shadow starts at its feet all the same: the hand runs down it first. */
    private static Way from(Fall own, Way way) {
        List<Vec3> points = new ArrayList<>();
        int n = Math.max(1, (int) (own.length() * 2));
        for (int i = 0; i < n; i++) points.add(own.foot.lerp(own.tip, i / (double) n));
        points.addAll(way.points);
        return new Way(points, way.lit, way.total + own.length(), way.got);
    }

    /** As far as a shadow gets toward {@code to} before the light is too much for it, or something is in the way. */
    public static Way toward(Player p, Vec3 to, int level, double stretch, double weight, double most) {
        Way way = walk(p.level(), own(p).foot, to, level, weight, most);
        if (way.lit <= stretch) return way;
        List<Vec3> points = new ArrayList<>();
        double lit = 0, total = 0;
        for (Vec3 at : way.points) {
            if (!points.isEmpty()) { double step = at.distanceTo(points.getLast()); total += step; if (lit(p.level(), at)) lit += step * weight; }
            if (lit > stretch && !points.isEmpty()) break;
            points.add(at);
        }
        return new Way(points, Math.min(lit, stretch), total, false);
    }

    /** The nearest dark ground to {@code at}, within {@code radius}, or null. */
    public static @Nullable Vec3 dark(Level level, Vec3 at, double radius) {
        Vec3 best = null;
        double least = Double.MAX_VALUE;
        for (double r = 1; r <= radius; r += 1) {
            for (int i = 0; i < 8 + r * 3; i++) {
                double a = i * Math.PI * 2 / (8 + Math.floor(r * 3)), x = at.x + Math.cos(a) * r, z = at.z + Math.sin(a) * r, g = ground(level, x, at.y, z, 2.05, 4);
                if (Double.isNaN(g)) continue;
                Vec3 there = new Vec3(x, g, z);
                double d = there.distanceToSqr(at);
                if (d < least && !lit(level, there)) { least = d; best = there; }
            }
            if (best != null) return best;
        }
        return null;
    }

    static int level(net.minecraft.server.level.ServerPlayer p) { return NewPowers.level(p, NewPowers.SHADE); }
    /** Sight straight from the eye to a body's middle, for "did it see that". */
    public static boolean sees(LivingEntity body, Entity other) {
        Vec3 to = other.position().add(0, Math.min(1, other.getBbHeight() * .5), 0).subtract(body.getEyePosition());
        if (to.lengthSqr() > 32 * 32 || body.getLookAngle().dot(to.normalize()) < .25) return false;
        return body.level().clip(new ClipContext(body.getEyePosition(), body.getEyePosition().add(to), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, body)).getType() == net.minecraft.world.phys.HitResult.Type.MISS;
    }
}

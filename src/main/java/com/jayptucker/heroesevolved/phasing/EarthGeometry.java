package com.jayptucker.heroesevolved.phasing;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.motion.BodyAnchors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Earthbending's shared numbers and rules, read by the server ({@code DensityService}, {@code Stones},
 * {@code Earthworks}, {@code EarthStyle}) and the drawing ({@code EarthArt}).
 * <ul>
 *   <li><b>Footing</b>: earth moves pull rock from natural ground ({@link #EARTH}, a block tag modpacks can add to)
 *   under or near the bender. In the air, on planks or on a ship there is none, and Rock Strike throws a pebble.</li>
 *   <li><b>Root</b>: standing planted on earth fills it; leaving the ground empties it. Full Root hits a quarter harder
 *   ({@link #rooted}).</li>
 *   <li><b>Material</b>: the rock is the block it came from, and with Know Your Stone each kind hits its own way.</li>
 * </ul>
 */
public final class EarthGeometry {
    public static final TagKey<Block> EARTH = tag("earth"), HEAVY = tag("earth_heavy"), METAL = tag("earth_metal");

    private static TagKey<Block> tag(String path) {
        return TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, path));
    }

    // ------------------------------------------------------------------ Root and stance
    /** Root gained a tick standing on earth (half while moving), and lost a tick in the air. */
    public static final float ROOT_GAIN = 1 / 40F, ROOT_LOSS = 1 / 10F;
    /** How much harder a fully rooted bender's earth hits. */
    public static final float ROOT_BONUS = .25F;
    /** How far below the feet footing is looked for. */
    public static final double FOOTING_DEPTH = 2.5;
    /**
     * Earth Stamp (G): the lead foot comes down {@code STAMP_WINDUP} ticks after the press (the {@code EARTH_STOMP}
     * gesture's stamp, and the warning ring's fill), shoving every foe within {@code STAMP_RADIUS} back for
     * {@code STAMP_DAMAGE} (times Root). Its four-second rest is the action's cooldown.
     */
    public static final double STAMP_RADIUS = 3.5;
    public static final int STAMP_WINDUP = 4;
    public static final float STAMP_DAMAGE = 2;

    // ------------------------------------------------------------------ Rock Strike
    /** Where a lifted rock hovers: ahead of the chest. How long it waits to be thrown before it drops. */
    public static final double ROCK_AHEAD = 1.3, ROCK_HEIGHT = .8;
    public static final int ROCK_RISE = 5, ROCK_HOVER = 50;
    /** A rock's size grows from a stone to a boulder while the key is held. */
    public static final float ROCK_SIZE = .7F, BOULDER_SIZE = 1.6F, DISC_SIZE = .55F, PEBBLE_SIZE = .35F;
    public static final int BOULDER_TICKS = 16;
    /** Flight: blocks a tick, gravity a tick, and how far before it falls apart. */
    public static final double ROCK_SPEED = 1.9, BOULDER_SPEED = 1.15, ROCK_GRAVITY = .03, ROCK_RANGE = 28;
    /** Damage at the unlock tier, before Root and size: 6 + tier for a stone. */
    public static final float ROCK_DAMAGE = 6, DISC_SHARE = .55F, PEBBLE_SHARE = .6F;
    /** A pebble pulled from no ground costs this much more stamina. */
    public static final int PEBBLE_COST = 4;

    // ------------------------------------------------------------------ Pillar and Wall
    public static final double PILLAR_RANGE = 20;
    public static final int PILLAR_HEIGHT = 3, PILLAR_TICKS = 160, WALL_TICKS = 200, WALL_HALF = 2, WALL_HEIGHT = 3,
            WALL_GAP = 2, SHOVE_STEPS = 8, SHOVE_EVERY = 2;
    public static final float PILLAR_DAMAGE = 4, SHOVE_DAMAGE = 5;

    // ------------------------------------------------------------------ Earth Shackle
    public static final int SHACKLE_TICKS = 60, CRUSH_HOLD = 30;
    public static final float CRUSH_DAMAGE = 4;
    /** Mud (a Soaked foe, or mud and clay underfoot) holds half again as long. */
    public static final float MUD_HOLD = 1.5F;

    // ------------------------------------------------------------------ Rising Mountain
    public static final double MOUNTAIN_RANGE = 24, MOUNTAIN_RADIUS = 3.5, MOUNTAIN_HEIGHT = 7;
    /** The warning, the climb, the longest it holds at the top, and the fall. */
    public static final int MOUNTAIN_WARN = 15, MOUNTAIN_RISE = 30, MOUNTAIN_HOLD = 50, MOUNTAIN_FALL = 5;
    public static final float MOUNTAIN_DAMAGE = 8;

    // ------------------------------------------------------------------ The awakening (December 2026)
    /**
     * Alone ({@code Piece.EARTH_AWAKEN}): {@link #AWAKEN_ROCKS} rocks tear up out of the ground round the bender over
     * {@link #AWAKEN_RISE} ticks and hover in a ring {@link #AWAKEN_RING} out, held there until {@link #AWAKEN_THROW}
     * ticks after the release, when all of them fly out at once ({@link #AWAKEN_FLY} ticks to {@link #AWAKEN_REACH})
     * and everything in that reach is thrown back with them, unhurt. {@link #awakenRock} is the one path the drawing and
     * the tests read.
     */
    public static final double AWAKEN_REACH = 12, AWAKEN_RING = 3.4;
    public static final int AWAKEN_ROCKS = 12, AWAKEN_RISE = 10, AWAKEN_THROW = 16, AWAKEN_FLY = 6;
    /**
     * For an ally ({@code Piece.EARTH_AWAKEN_SHELL}): a shell of rock closes round them in {@link #SHELL_CLOSE} ticks and
     * holds {@link #SHELL_TICKS} (nothing reaches them; jade light leaks through its seams for the last
     * {@link #SHELL_WARN}, the warning), then bursts, and its pieces throw everything within {@link #SHELL_BURST} clear.
     */
    public static final int SHELL_TICKS = 100, SHELL_CLOSE = 8, SHELL_WARN = 14;
    public static final double SHELL_BURST = 7;

    // ------------------------------------------------------------------ The tree's actives of December 2026
    /**
     * Rockfall (Boulder, {@code phasing/Rockfall}): a boulder tears up in front of the bender and rises over the head in
     * {@link #ROCKFALL_RISE} ticks, then flies {@link #ROCKFALL_FLIGHT} more on a high arc to the spot fixed at the press
     * ({@link #rockfallAt}, which the server moves the boulder along and the drawing traces as its plan). It lands at
     * {@link #ROCKFALL_LANDS}, exactly as the warning ring fills: {@code ROCKFALL_DAMAGE + tier / 2} (times the Root it
     * was thrown with) to everything within {@link #ROCKFALL_RADIUS}, knocked back and slowed for {@link #ROCKFALL_SLOW}.
     * The arc is the highest of {@link #ROCKFALL_PEAKS} that clears everything between.
     */
    public static final double ROCKFALL_RANGE = 24, ROCKFALL_RADIUS = 3, ROCKFALL_OVERHEAD = 2.9;
    public static final double[] ROCKFALL_PEAKS = {7, 4, 2};
    public static final int ROCKFALL_RISE = 8, ROCKFALL_FLIGHT = 18, ROCKFALL_LANDS = ROCKFALL_RISE + ROCKFALL_FLIGHT,
            ROCKFALL_SLOW = 30;
    public static final float ROCKFALL_SIZE = 1.4F, ROCKFALL_DAMAGE = 4;

    /**
     * Where Rockfall's boulder is {@code t} ticks after the press: climbing from {@code from} (torn out of the ground)
     * to {@code over} (above the head), then on a parabola {@code peak} blocks above the straight line to {@code to}
     * (its centre on landing), arriving at {@link #ROCKFALL_LANDS}.
     */
    public static Vec3 rockfallAt(Vec3 from, Vec3 over, Vec3 to, double peak, float t) {
        if (t <= ROCKFALL_RISE) {
            double k = Mth.clamp(t / ROCKFALL_RISE, 0, 1);
            return from.lerp(over, 1 - (1 - k) * (1 - k));
        }
        double s = Mth.clamp((t - ROCKFALL_RISE) / ROCKFALL_FLIGHT, 0, 1);
        return over.lerp(to, s).add(0, 4 * peak * s * (1 - s), 0);
    }

    /**
     * Landslip (Mountain, {@code phasing/Landslip}): a ring warns for {@link #SLIP_WARN} ticks at the spot fixed at the
     * press, then the ground within {@link #SLIP_RADIUS} slumps into a bowl over {@link #SLIP_PULL} ticks and every foe
     * on it slides down its own line to {@link #SLIP_GATHER} from the middle ({@link #slipAt}), slowed for
     * {@link #SLIP_SLOW}. The bowl stays open {@link #SLIP_OPEN} ticks for the free second press, the heave:
     * {@code HEAVE_DAMAGE + tier / 2} to everyone within {@link #HEAVE_REACH} of the middle, thrown up at
     * {@link #HEAVE_LIFT}. Unheaved, the bowl closes over its last {@link #SLIP_CLOSE} ticks.
     */
    public static final double SLIP_RANGE = 16, SLIP_RADIUS = 4.5, SLIP_GATHER = 1.2, SLIP_DEPTH = .7, HEAVE_REACH = 2.6,
            HEAVE_LIFT = 1.0;
    public static final int SLIP_WARN = 12, SLIP_PULL = 8, SLIP_OPEN = 40, SLIP_CLOSE = 8, SLIP_SLOW = 40;
    public static final float HEAVE_DAMAGE = 3;

    /** How far into its slide ({@code 0} to {@code 1}) a body is {@code t} ticks after the ground gives: slow, then fast. */
    public static double slipEase(float t) {
        double k = Mth.clamp(t / SLIP_PULL, 0, 1);
        return k * k * (3 - 2 * k);
    }

    /** Where a body that stood at {@code start} is {@code t} ticks into the slide: drawn down its own line to the middle. */
    public static Vec3 slipAt(Vec3 centre, Vec3 start, float t) {
        Vec3 off = start.subtract(centre).multiply(1, 0, 1);
        double d = off.length();
        if (d <= SLIP_GATHER) return start;
        double to = d + (SLIP_GATHER - d) * slipEase(t);
        return new Vec3(centre.x + off.x / d * to, start.y, centre.z + off.z / d * to);
    }

    /**
     * Burrowing Fang (Listener, {@code phasing/BurrowingFang}): up to {@link #FANG_COUNT} fangs leave the bender's feet
     * {@link #FANG_EVERY} ticks apart, each running through the ground at {@link #FANG_SPEED} blocks a tick after one foe
     * felt within {@link #FANG_REACH} (and bursting empty after {@link #FANG_LIFE} ticks). Within {@link #FANG_HIT} of its
     * foe it bursts up ({@link #fangRise}): {@code FANG_DAMAGE + tier / 2} (times Root) and a throw of {@link #FANG_LIFT},
     * if the foe still stands on the ground there.
     */
    public static final double FANG_REACH = 20, FANG_SPEED = 1.1, FANG_HIT = .8, FANG_LIFT = .85;
    public static final int FANG_COUNT = 3, FANG_EVERY = 3, FANG_LIFE = 40, FANG_RISE = 3, FANG_HOLD = 12, FANG_SINK = 6;
    public static final float FANG_DAMAGE = 3, FANG_SIZE = .6F, FANG_STRETCH = 2.6F;

    /** How high a burst fang's centre stands above the ground {@code t} ticks after it bursts: up at once, held, then down. */
    public static double fangRise(float t) {
        double tall = FANG_SIZE * FANG_STRETCH, under = -tall * .5 - .1, up = tall * .5 - .15;
        if (t <= FANG_RISE) { double k = Mth.clamp(t / FANG_RISE, 0, 1); return under + (up - under) * (1 - (1 - k) * (1 - k)); }
        if (t <= FANG_RISE + FANG_HOLD) return up;
        double k = Mth.clamp((t - FANG_RISE - FANG_HOLD) / FANG_SINK, 0, 1);
        return up + (under - up) * k * k;
    }

    /** How wide the shell round {@code body} is: a little more than half its height, so it closes over the head. */
    public static double shellRadius(Entity body) {
        return Math.max(1.3, Math.max(body.getBbWidth(), body.getBbHeight()) * .5 + .7);
    }

    /** Where the awakening's rock {@code i} is {@code t} ticks after the release, round {@code origin} (the bender's feet). */
    public static Vec3 awakenRock(Vec3 origin, int i, float t) {
        double g = (i + .35 * jitter(i, 1)) * Math.PI * 2 / AWAKEN_ROCKS;
        double from = awakenTear(i), height = 1.1 + .9 * jitter(i, 3);
        if (t < AWAKEN_RISE) {
            // Torn up where it lay and lifted out to the ring, turning a little with it.
            double k = ease(t / AWAKEN_RISE), r = from + (AWAKEN_RING - from) * k, turn = g + .15 * k;
            return origin.add(Math.cos(turn) * r, -.4 + (height + .4) * k, Math.sin(turn) * r);
        }
        double held = Math.min(t, AWAKEN_THROW) - AWAKEN_RISE, turn = g + .15 + .012 * held;
        double bob = .12 * Math.sin((Math.min(t, AWAKEN_THROW) + i * 3) * .35);
        if (t < AWAKEN_THROW) return origin.add(Math.cos(turn) * AWAKEN_RING, height + bob, Math.sin(turn) * AWAKEN_RING);
        // Out at once, fastest at the start, dipping as it goes.
        double k = Math.min(1, (t - AWAKEN_THROW) / AWAKEN_FLY), out = 1 - (1 - k) * (1 - k);
        double r = AWAKEN_RING + (AWAKEN_REACH - AWAKEN_RING) * out;
        return origin.add(Math.cos(turn) * r, height + bob - .9 * k * k, Math.sin(turn) * r);
    }

    /** How far from the bender the awakening's rock {@code i} tears up out of the ground. */
    public static double awakenTear(int i) { return AWAKEN_RING * (.45 + .35 * jitter(i, 2)); }

    /** A fixed number in [0, 1) for {@code i} and {@code salt}: the same on the server and in the drawing. */
    public static double jitter(int i, int salt) {
        double v = Math.sin(i * 12.9898 + salt * 78.233) * 43758.5453;
        return v - Math.floor(v);
    }

    private static double ease(double k) {
        k = Math.max(0, Math.min(1, k));
        return k * k * (3 - 2 * k);
    }

    private EarthGeometry() {}

    // ------------------------------------------------------------------ Footing

    /** True if {@code state} is earth a bender can move ({@code metal} also lets metal count). */
    public static boolean earth(BlockState state, boolean metal) {
        return !state.isAir() && (state.is(EARTH) || metal && state.is(METAL));
    }

    /** The first solid block under {@code at}, within {@link #FOOTING_DEPTH}, or null. */
    public static BlockPos ground(BlockGetter level, Vec3 at) { return ground(level, at, FOOTING_DEPTH); }

    /** The first solid block under {@code at}, within {@code depth} blocks, or null. */
    public static BlockPos ground(BlockGetter level, Vec3 at, double depth) {
        for (double d = .05; d <= depth; d += .5) {
            BlockPos pos = BlockPos.containing(at.x, at.y - d, at.z);
            BlockState state = level.getBlockState(pos);
            if (!state.getCollisionShape(level, pos).isEmpty()) return pos;
        }
        return null;
    }

    /** The earth under {@code body}'s feet, or null if there is none to pull from. */
    public static BlockState footing(Entity body, boolean metal) {
        BlockPos pos = ground(body.level(), body.position());
        if (pos == null) return null;
        BlockState state = body.level().getBlockState(pos);
        return earth(state, metal) ? state : null;
    }

    /** The earth at the top of the ground under {@code at}, or null (no ground, or not earth). */
    public static BlockState earthUnder(BlockGetter level, Vec3 at, boolean metal) {
        BlockPos pos = ground(level, at);
        if (pos == null) return null;
        BlockState state = level.getBlockState(pos);
        return earth(state, metal) ? state : null;
    }

    /** The multiplier a bender's Root (0 to 1) puts on the earth they throw. */
    public static float rooted(float root) { return 1 + ROOT_BONUS * Mth.clamp(root, 0, 1); }

    // ------------------------------------------------------------------ Material

    /** What a rock is made of decides, with Know Your Stone, how it hits. */
    public enum Material {
        STONE, HEAVY, SAND, GRAVEL, MUD, METAL;

        public static Material of(BlockState state) {
            if (state.is(EarthGeometry.METAL)) return METAL;
            if (state.is(EarthGeometry.HEAVY)) return HEAVY;
            if (state.is(BlockTags.SAND) || state.is(Blocks.SOUL_SAND)) return SAND;
            if (state.is(Blocks.GRAVEL) || state.is(Blocks.SUSPICIOUS_GRAVEL)) return GRAVEL;
            if (state.is(Blocks.MUD) || state.is(Blocks.CLAY) || state.is(Blocks.MUDDY_MANGROVE_ROOTS) || state.is(Blocks.PACKED_MUD))
                return MUD;
            return STONE;
        }
    }

    /**
     * The block a construct (a pillar, a wall, a lifted rock) is drawn or built from when it comes out of {@code ground}:
     * the same rock, but never one that falls, spreads, hurts or is worth more than the ground it stands for.
     */
    public static BlockState construct(BlockState ground) {
        if (ground == null || ground.isAir()) return Blocks.COBBLESTONE.defaultBlockState();
        Block b = ground.getBlock();
        if (b == Blocks.SAND || b == Blocks.SUSPICIOUS_SAND) return Blocks.SANDSTONE.defaultBlockState();
        if (b == Blocks.RED_SAND) return Blocks.RED_SANDSTONE.defaultBlockState();
        if (b instanceof FallingBlock) return Blocks.COBBLESTONE.defaultBlockState();
        if (ground.is(BlockTags.DIRT) && b != Blocks.MUD) return Blocks.DIRT.defaultBlockState();
        if (b == Blocks.DIRT_PATH || b == Blocks.FARMLAND) return Blocks.DIRT.defaultBlockState();
        if (b == Blocks.MUD) return Blocks.PACKED_MUD.defaultBlockState();
        if (b == Blocks.SOUL_SAND) return Blocks.SOUL_SOIL.defaultBlockState();
        if (b == Blocks.MAGMA_BLOCK || b == Blocks.NETHER_QUARTZ_ORE || b == Blocks.NETHER_GOLD_ORE || b == Blocks.ANCIENT_DEBRIS)
            return Blocks.NETHERRACK.defaultBlockState();
        if (b == Blocks.CRYING_OBSIDIAN) return Blocks.OBSIDIAN.defaultBlockState();
        if (ground.is(BlockTags.DEEPSLATE_ORE_REPLACEABLES) && ground.is(net.neoforged.neoforge.common.Tags.Blocks.ORES))
            return Blocks.DEEPSLATE.defaultBlockState();
        if (ground.is(net.neoforged.neoforge.common.Tags.Blocks.ORES)) return Blocks.STONE.defaultBlockState();
        if (ground.is(METAL)) return ground.is(Blocks.IRON_BARS) || ground.is(Blocks.CHAIN) || ground.is(Blocks.IRON_DOOR)
                || ground.is(Blocks.IRON_TRAPDOOR) || ground.is(BlockTags.ANVIL) ? Blocks.IRON_BLOCK.defaultBlockState() : b.defaultBlockState();
        if (ground.hasBlockEntity()) return Blocks.STONE.defaultBlockState();
        return b.defaultBlockState();
    }

    // ------------------------------------------------------------------ The body

    /** A palm along {@code direction} ({@code main}: the main hand), from the shoulder the body turns with. */
    public static Vec3 palm(LivingEntity body, Vec3 direction, float partial, boolean main) {
        return BodyAnchors.mainShoulder(body, partial, main).add(direction.scale(.72));
    }

    /** Where a lifted rock hovers before it is thrown: ahead of the chest, along the flat look. */
    public static Vec3 hover(Entity body, float partial) {
        Vec3 look = body.getViewVector(partial).multiply(1, 0, 1);
        look = look.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : look.normalize();
        return body.getPosition(partial).add(look.scale(ROCK_AHEAD)).add(0, ROCK_HEIGHT, 0);
    }

    /**
     * Shows a set piece made of {@code block}: the block's id rides in the seed, so the drawing colours its chips and slabs
     * like the ground they came from ({@link #block(int)} reads it back).
     */
    public static void show(net.minecraft.server.level.ServerLevel level, com.jayptucker.heroesevolved.styles.Piece piece, Vec3 at, Vec3 to,
                            float scale, Entity bound, BlockState block) {
        com.jayptucker.heroesevolved.combat.PowerCombos.show(level, piece, at, to, scale, bound, Block.getId(block == null ? Blocks.STONE.defaultBlockState() : block));
    }

    /** The block a {@link #show}n piece was made of. */
    public static BlockState block(int seed) {
        BlockState state = Block.stateById(seed);
        return state.isAir() ? Blocks.STONE.defaultBlockState() : state;
    }

    /** The flat forward direction from a yaw in degrees. */
    public static Vec3 forward(float yaw) {
        double r = Math.toRadians(yaw);
        return new Vec3(-Math.sin(r), 0, Math.cos(r));
    }
}

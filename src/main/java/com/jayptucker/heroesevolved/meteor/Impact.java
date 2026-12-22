package com.jayptucker.heroesevolved.meteor;

import com.jayptucker.heroesevolved.hazard.HazardDamage;
import com.jayptucker.heroesevolved.radiation.NuclearFallout;
import com.jayptucker.heroesevolved.registry.ModBlocks;
import com.jayptucker.heroesevolved.village.PlayerBuilt;
import com.jayptucker.heroesevolved.village.VillageTickets;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * A meteor's landing, paced (December 2026, the user: "explosions are bigger, especially the great meteor's"). Its shock
 * ring runs out along {@link MeteorGeometry#front}, the same function the drawing's ring reads ({@code MeteorArt}), and
 * does what it does as it gets to each thing: inside the blast it hurts, throws and burns; past it, out to the ring's
 * edge, it shoves. Where {@code mobGriefing} allows, it also breaks windows out to its edge and flattens wild trees most
 * of the way, each laid on the ground pointing away from the strike with its stump left standing (and its crown burnt off
 * inside the blast). Meanwhile the crater is dug, top down, over its first ticks under the dust, rubble is thrown out of
 * it as falling blocks, and once it is dug its floor is scorched, its rim heaped with rubble and its meteorite seated.
 *
 * <p>Its ground stays loaded while it runs (its own ticket: the meteor's own went when it landed). Windows and trees are
 * budgeted ({@link #BUDGET} block changes a tick); what is left over waits for the next tick.
 */
public final class Impact {
    /** Block changes the ring may make in one tick for windows and trees; the rest wait their turn. */
    static final int BUDGET = 1500;
    /** Windows heard breaking in one tick (a sound and splinters each); the rest break quietly. */
    static final int HEARD_GLASS = 14;
    /** A felled tree's trunk lies at most this long. */
    static final int LONGEST_TRUNK = 14;
    /** Trees this close to the crater's rim go with it: burnt away whole before it is dug, so no crown is left hanging. */
    static final int GONE = 3;
    /** The most of one tree taken: its wood, and its leaves. */
    static final int MOST_WOOD = 400, MOST_LEAVES = 900;
    /** How far past a fallen tree's own wood and leaves its loose leaves are looked for. */
    static final int LOOSE = 4;
    /** A fallen star does this much harm at the edge of its blast and at its middle; a great meteor this much. */
    static final float LEAST = 2, MOST = 12, GREAT_LEAST = 4, GREAT_MOST = 40;

    private static final List<Impact> RUNNING = new ArrayList<>();
    private static int sequence;
    private static Impact last;

    /** How a tree goes: whole (by the crater), burnt (inside the blast: no crown), or felled (its crown with it). */
    enum Fell { GONE, BURNT, FELLED }

    /**
     * What is left at the bottom of the crater: a Helixite meteorite (Starfall's), a heap of the End's stone veined with
     * Aerolite (a piece of the End that came through Sylar's black hole: docs/the-new-world.md), or nothing (someone who
     * fell out of the sky: newworld/Landfall).
     */
    public enum Seat { HELIXITE, END, NONE }

    final ServerLevel level;
    final Vec3 at;
    final BlockPos center;
    final boolean great, griefing;
    /** Braced by a quake user ({@link MeteorGeometry#BRACED}): harm and shove halved, the crater shallower. */
    final boolean braced;
    /**
     * Into water ({@code Meteors.wet}): the water takes the blow. It digs no crater and throws no rubble; the sea boils
     * off it in steam (the drawing's), and its meteorite sinks to the bed ({@link MeteorGeometry#SEABED}), scorched round.
     */
    final boolean wet;
    final Seat seat;
    /** Who it never touches: whoever struck the ground themselves (null for a meteor). */
    private final @org.jetbrains.annotations.Nullable net.minecraft.world.entity.Entity spare;
    /** What was left of the rock ({@link MeteorGeometry#left}), and the sizes it gives. */
    final float left, blast, shock, trees;
    final int crater;
    private final String key;
    private final RandomSource random;
    private final int id;
    int age;
    private long stepped = -1000;
    private final Set<Integer> struck = new HashSet<>();
    private final LongArrayFIFOQueue columns = new LongArrayFIFOQueue();
    private final List<BoundingBox> fallen = new ArrayList<>();
    private final List<BlockState> ground = new ArrayList<>();
    private long[] dig = new long[0];
    private final BitSet inner = new BitSet();
    private int next;
    private boolean finished, done;
    /** What it did (tests, previews, the admin status): windows broken, trees felled, rubble thrown, blocks dug. */
    int windows, felled, thrown, dug;
    /** The busiest tick's time in milliseconds (tests: it must stay well under a tick). */
    double slowest;

    private Impact(ServerLevel level, Vec3 at, boolean great, float left, boolean griefing, boolean braced, Seat seat,
                   @org.jetbrains.annotations.Nullable net.minecraft.world.entity.Entity spare) {
        this.level = level;
        this.seat = seat;
        this.spare = spare;
        this.braced = braced;
        this.at = at;
        this.center = BlockPos.containing(at);
        this.great = great;
        this.left = Math.max(0, Math.min(1, left));
        this.griefing = griefing;
        this.blast = MeteorGeometry.blast(great) * this.left;
        this.shock = MeteorGeometry.shock(great) * this.left;
        this.trees = shock * MeteorGeometry.TREES;
        this.crater = Math.round(MeteorGeometry.crater(great) * this.left * (braced ? MeteorGeometry.BRACED_CRATER : 1));
        this.wet = Meteors.wet(level, at);
        this.id = ++sequence;
        this.key = "meteor_impact:" + id;
        this.random = level.random;
    }

    /**
     * It lands at {@code at} with {@code left} of its rock: the ring starts out at once (what is beside it is struck this
     * tick), and where {@code griefing} allows, trees by the crater go and its digging is planned. {@code braced}: a quake
     * user braced the ground, so it hurts and shoves half as hard and digs a shallower crater.
     */
    static Impact start(ServerLevel level, Vec3 at, boolean great, float left, boolean griefing) {
        return start(level, at, great, left, griefing, false);
    }

    static Impact start(ServerLevel level, Vec3 at, boolean great, float left, boolean griefing, boolean braced) {
        return start(level, at, great, left, griefing, braced, Seat.HELIXITE, null);
    }

    /** As above, leaving {@code seat} at the bottom and never touching {@code spare}. */
    static Impact start(ServerLevel level, Vec3 at, boolean great, float left, boolean griefing, boolean braced, Seat seat,
                        @org.jetbrains.annotations.Nullable net.minecraft.world.entity.Entity spare) {
        Impact impact = new Impact(level, at, great, left, griefing, braced, seat, spare);
        // Out to the ring's edge, in chunks, and one more.
        VillageTickets.hold(level, impact.center, impact.key, Math.max(VillageTickets.SPOT, (int) Math.ceil(impact.shock / 16) + 2));
        if (griefing && !impact.wet) {
            impact.clearByCrater();
            impact.plan();
        }
        if (griefing && impact.wet) impact.breakIce();
        RUNNING.add(impact);
        last = impact;
        // The landing's blast tears the clouds over it; a great one shoves them into a ring.
        com.jayptucker.heroesevolved.sky.CloudHoles.blast(level, at, (great ? 40 : 14) * Math.max(.4F, left), great);
        impact.step();
        return impact;
    }

    /** Every landing still under way runs one tick (once a tick, from {@code Meteors.tick}). */
    static void tickAll(MinecraftServer server) {
        if (RUNNING.isEmpty()) return;
        for (Impact impact : List.copyOf(RUNNING)) {
            if (impact.level.getServer() != server) continue;
            if (impact.stepped == impact.level.getGameTime()) continue;
            impact.step();
        }
    }

    /** The landings still under way. */
    public static List<Impact> running() { return List.copyOf(RUNNING); }

    /** The last landing started (tests, previews). */
    public static Impact last() { return last; }

    /** Stops every landing where it is (the server stopping, tests). */
    static void clear() {
        for (Impact impact : RUNNING) VillageTickets.release(impact.key);
        RUNNING.clear();
    }

    public boolean done() { return done; }
    public int windows() { return windows; }
    public int felled() { return felled; }
    public int thrown() { return thrown; }
    public int dug() { return dug; }
    public int crater() { return crater; }

    /** Whether it came down in water: no crater dug, no rubble, its meteorite on the bed. */
    public boolean wet() { return wet; }
    public double slowest() { return slowest; }

    private void step() {
        long began = System.nanoTime();
        stepped = level.getGameTime();
        age++;
        float r0 = MeteorGeometry.front(great, left, age - 1), r1 = MeteorGeometry.front(great, left, age);
        if (r1 > r0 || age == 1) strike(r1);
        if (griefing) {
            if (next < dig.length) dig();
            if (age <= MeteorGeometry.digTicks(great) && !wet) throwRubble();
            if (!finished && next >= dig.length) finish();
            if (r1 > r0) band(r0, r1);
            work();
        }
        slowest = Math.max(slowest, (System.nanoTime() - began) / 1.0e6);
        if (age >= MeteorGeometry.shockTicks(great) && (!griefing || finished && columns.isEmpty())) {
            done = true;
            RUNNING.remove(this);
            VillageTickets.release(key);
        }
    }

    // ------------------------------------------------------------------
    // The ring: what it does to the living
    // ------------------------------------------------------------------

    /**
     * Everything alive the ring has reached by {@code reach} and not yet struck: hurt, thrown and set alight inside the
     * blast; shoved past it. A shield-maker's shield covers them and everyone near them it would cover
     * ({@code NuclearShields.cover}): what a shield holds is neither thrown nor set alight.
     */
    private void strike(float reach) {
        float brace = braced ? MeteorGeometry.BRACED : 1;
        float least = (great ? GREAT_LEAST : LEAST) * left * brace, most = (great ? GREAT_MOST : MOST) * left * brace;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(reach + 1),
                e -> e.isAlive() && !e.isSpectator() && e != spare)) {
            double d = e.position().distanceTo(at);
            if (d > reach || !struck.add(e.getId())) continue;
            Vec3 out = e.position().subtract(at);
            out = out.lengthSqr() < 1.0E-4 ? new Vec3(0, 1, 0) : out.normalize();
            if (d <= blast) {
                float k = (float) (1 - d / blast);
                float harm = com.jayptucker.heroesevolved.radiation.NuclearShields.cover(e, at, least + (most - least) * k, MeteorGeometry.COVER);
                if (harm > 0) e.hurt(HazardDamage.source(level, HazardDamage.METEOR), harm);
                if (com.jayptucker.heroesevolved.radiation.NuclearShields.shielded(e)) continue;
                e.push(out.x * (0.6 + 1.4 * k) * brace, (0.4 + 0.6 * k) * brace, out.z * (0.6 + 1.4 * k) * brace);
                e.igniteForSeconds(braced ? (great ? 2 : 1) : great ? 6 : 3);
            } else {
                if (com.jayptucker.heroesevolved.radiation.NuclearShields.shielded(e)) continue;
                double s = MeteorGeometry.shove(great, left, d) * brace;
                if (s < 0.01) continue;
                Vec3 flat = new Vec3(out.x, 0, out.z);
                flat = flat.lengthSqr() < 1.0E-4 ? Vec3.ZERO : flat.normalize();
                e.push(flat.x * MeteorGeometry.SHOVE * s, MeteorGeometry.SHOVE_UP * s, flat.z * MeteorGeometry.SHOVE * s);
            }
            e.hurtMarked = true;
        }
    }

    // ------------------------------------------------------------------
    // The crater
    // ------------------------------------------------------------------

    /**
     * What the crater will take: a sphere {@code crater} across, its middle a little above the ground, listed top down so
     * nothing is left hanging over the hole between ticks. Also samples the ground it goes through, for the rubble.
     */
    private void plan() {
        int r = crater;
        if (r <= 0) { finished = true; return; }
        BlockPos top = center.above(rise(r));
        int in = (r - 1) * (r - 1);
        LongArrayList out = new LongArrayList();
        for (BlockPos p : bowl(center, r)) {
            if (!level.hasChunkAt(p)) continue;
            BlockState s = level.getBlockState(p);
            if (s.isAir()) continue;
            if (p.distSqr(top) <= in) inner.set(out.size());
            out.add(p.asLong());
            if (ground.size() < 24 && p.getY() < center.getY() && rubble(s, p)) ground.add(s);
        }
        dig = out.toLongArray();
    }

    /** How far over the ground the middle of the crater's sphere is. */
    private static int rise(int r) { return Math.round(r * 0.45F); }

    /** Every block of a crater {@code r} across struck at {@code center}, top down ({@link ShownCrater} digs the same). */
    static List<BlockPos> bowl(BlockPos center, int r) {
        BlockPos top = center.above(rise(r));
        List<BlockPos> out = new ArrayList<>();
        // The sphere's lowest layer is one block: a pit the width of a body at the bottom of the bowl, which held anyone
        // lying where it struck out of sight and walled in (the landfall, December 21, 2026).
        for (int y = r; y > -r; y--)
            for (int x = -r; x <= r; x++)
                for (int z = -r; z <= r; z++)
                    if (x * x + y * y + z * z <= r * r) out.add(top.offset(x, y, z));
        return out;
    }

    /** Whether {@code s} can be thrown as rubble: a plain, whole block of the ground. */
    private boolean rubble(BlockState s, BlockPos p) {
        return s.getFluidState().isEmpty() && !s.hasBlockEntity() && s.getDestroySpeed(level, p) >= 0 && s.isCollisionShapeFullBlock(level, p)
                && !s.is(BlockTags.LEAVES) && !s.is(BlockTags.LOGS) && !s.is(Tags.Blocks.GLASS_BLOCKS);
    }

    /** This tick's share of the digging, top down: the crater is dug in {@link MeteorGeometry#digTicks} ticks. */
    private void dig() {
        int per = (int) Math.ceil(dig.length / (double) MeteorGeometry.digTicks(great));
        int end = Math.min(dig.length, next + per);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (; next < end; next++) {
            p.set(dig[next]);
            if (!level.hasChunkAt(p) || !level.getWorldBorder().isWithinBounds(p)) continue;
            BlockState s = level.getBlockState(p);
            if (s.isAir() || !s.getFluidState().isEmpty() || s.getDestroySpeed(level, p) < 0) continue;
            if (NuclearFallout.clear(level, p, inner.get(next))) dug++;
        }
    }

    /**
     * Into a frozen lake: the ice (and snow on it) over the water breaks where it struck, so the meteorite sinks to the
     * bed and the splash is open water. Only ice with water under it breaks, never a player's.
     */
    private void breakIce() {
        int r = Math.max(2, crater);
        for (int dx = -r; dx <= r; dx++)
            for (int dz = -r; dz <= r; dz++) {
                if (dx * dx + dz * dz > r * r + r) continue;
                List<BlockPos> crust = new ArrayList<>();
                BlockPos.MutableBlockPos p = center.offset(dx, 1, dz).mutable();
                for (int i = 0; i < Meteors.ICE_DEPTH + 2; i++, p.move(Direction.DOWN)) {
                    if (!level.hasChunkAt(p)) { crust.clear(); break; }
                    BlockState s = level.getBlockState(p);
                    if (s.getFluidState().is(net.minecraft.tags.FluidTags.WATER)) break;
                    if (s.isAir() && crust.isEmpty()) continue;
                    if ((s.is(BlockTags.ICE) || s.is(BlockTags.SNOW)) && !PlayerBuilt.is(level, p)) { crust.add(p.immutable()); continue; }
                    crust.clear();
                    break;
                }
                // Reached water through nothing but ice and snow: the ice becomes the water it was, snow is gone.
                if (crust.isEmpty() || !level.getFluidState(p).is(net.minecraft.tags.FluidTags.WATER)) continue;
                for (BlockPos c : crust)
                    level.setBlockAndUpdate(c, (level.getBlockState(c).is(BlockTags.ICE) ? Blocks.WATER : Blocks.AIR).defaultBlockState());
            }
    }

    /**
     * Rubble thrown out of the crater while it is dug: real falling blocks of its own ground and scorched rock, landing
     * between its rim and a little past the blast (nearer more often), and dropping nothing where they can't land.
     */
    private void throwRubble() {
        int total = MeteorGeometry.ejecta(great), per = (int) Math.ceil(total / (double) MeteorGeometry.digTicks(great));
        int goal = Math.min(total, thrown + per);
        for (int tries = 0; thrown < goal && tries < per * 4; tries++) {
            double a = random.nextDouble() * Math.PI * 2;
            double near = crater + 1, far = Math.max(near + 1, blast * MeteorGeometry.EJECTA_REACH);
            double reach = near + Math.pow(random.nextDouble(), 1.4) * (far - near);
            double vy = (great ? 0.75 : 0.45) + random.nextDouble() * (great ? 0.45 : 0.25);
            int flight = (int) Math.round(vy / 0.04 * 2);
            double vh = reach * 0.02 / (1 - Math.pow(0.98, flight));
            double from = random.nextDouble() * crater * 0.4;
            BlockPos start = BlockPos.containing(at.x + Math.cos(a) * from, at.y + 1 + random.nextInt(2), at.z + Math.sin(a) * from);
            // Never onto water, nor onto ice over it: a frozen lake would keep the rubble floating once it thawed.
            Vec3 lands = Meteors.ground(level, new Vec3(at.x + Math.cos(a) * (from + reach), at.y, at.z + Math.sin(a) * (from + reach)));
            if (Meteors.wet(level, lands)) continue;
            // Thrown from open air only: a falling block replaces whatever it starts in.
            if (!level.hasChunkAt(start) || !level.getBlockState(start).isAir()) continue;
            FallingBlockEntity piece = FallingBlockEntity.fall(level, start, piece());
            piece.dropItem = false;
            piece.setDeltaMovement(Math.cos(a) * vh, vy, Math.sin(a) * vh);
            if (great) piece.setHurtsEntities(1.0F, 6);
            thrown++;
        }
    }

    private BlockState piece() {
        if (!ground.isEmpty() && random.nextFloat() < 0.45F) return ground.get(random.nextInt(ground.size()));
        float roll = random.nextFloat();
        return (roll < 0.4F ? Blocks.COARSE_DIRT : roll < 0.7F ? Blocks.COBBLED_DEEPSLATE : Blocks.BLACKSTONE).defaultBlockState();
    }

    /**
     * The crater is dug: it heals over the next days into a landmark (village/Scars); its floor is scorched to blackstone
     * and magma; a lip of rubble is heaped round its rim, so it reads as an impact and not a dug pit; its meteorite sits at
     * the bottom (a heap of seven for a great one).
     */
    private void finish() {
        finished = true;
        int r = crater;
        if (r <= 0) return;
        if (!wet) com.jayptucker.heroesevolved.village.Scars.crater(level, center, r + (great ? 5 : 3));
        // Magma under water would drag swimmers down (its bubbles): the bed is scorched to stone instead. Nor under someone
        // who struck the ground themselves: they lie dazed where they fell, and it burned them to death in the hole
        // preview (December 21, 2026).
        BlockPos floor = dress(level, center, r, great, wet, !wet && spare == null, random, level::setBlockAndUpdate);
        if (floor == null) return;
        if (seat == Seat.NONE) return;
        if (seat == Seat.END) { endHeap(floor); return; }
        // The meteorite sits in the floor, or on it where the floor can't be broken (bedrock).
        BlockState meteorite = ModBlocks.HELIXITE_METEORITE.get().defaultBlockState();
        BlockPos seat = level.getBlockState(floor).getDestroySpeed(level, floor) < 0 ? floor.above() : floor;
        level.setBlockAndUpdate(seat, meteorite);
        if (great) {
            for (int[] o : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}}) {
                BlockPos p = seat.offset(o[0], 0, o[1]);
                if (level.getBlockState(p).getDestroySpeed(level, p) >= 0) level.setBlockAndUpdate(p, meteorite);
            }
            level.setBlockAndUpdate(seat.above(), meteorite);
        }
    }

    /** How a dug crater's blocks are set: for good, or for a showing ({@link ShownCrater}). */
    interface Put { void set(BlockPos at, BlockState state); }

    /**
     * A dug crater's floor scorched ({@code magma}: glowing in places) and its rim heaped with rubble, each block set by
     * {@code put}. Returns the floor under the middle, or null if there is none.
     */
    static BlockPos dress(ServerLevel level, BlockPos center, int r, boolean great, boolean wet, boolean magma, RandomSource random, Put put) {
        // The floor is found by looking down from where it struck, never from the heightmap: under a tree or a roof the
        // heightmap's top is the overhang, not the bottom of the bowl. In water it is the bed, however deep, within reason.
        int depth = wet ? MeteorGeometry.SEABED : r + 4;
        BlockPos floor = Meteors.floorUnder(level, center, depth);
        if (floor == null) return null;
        for (int dx = -r; dx <= r; dx++)
            for (int dz = -r; dz <= r; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d > r + 1.5) continue;
                BlockPos bottom = Meteors.floorUnder(level, center.offset(dx, d <= r * 0.75 ? 0 : 1, dz), depth);
                if (bottom == null) continue;
                BlockState was = level.getBlockState(bottom);
                if (was.isAir() || !was.getFluidState().isEmpty() || was.getDestroySpeed(level, bottom) < 0 || level.getBlockEntity(bottom) != null) continue;
                if (d <= r * 0.75) {
                    float roll = random.nextFloat();
                    if (roll < 0.12F && magma) put.set(bottom, Blocks.MAGMA_BLOCK.defaultBlockState());
                    else if (roll < 0.55F) put.set(bottom, (random.nextBoolean() ? Blocks.BLACKSTONE : Blocks.BASALT).defaultBlockState());
                } else if (!wet) com.jayptucker.heroesevolved.hazard.Scorch.column(level, bottom, put::set);
            }
        int lip = wet ? 0 : great ? 160 : 18;
        for (int i = 0; i < lip; i++) {
            double a = random.nextDouble() * Math.PI * 2, d = r + 0.5 + random.nextDouble() * (great ? 5 : 2);
            BlockPos column = center.offset((int) Math.round(Math.cos(a) * d), 2, (int) Math.round(Math.sin(a) * d));
            BlockPos under = Meteors.floorUnder(level, column, 6);
            if (under == null || !level.getBlockState(under).isFaceSturdy(level, under, Direction.UP)) continue;
            BlockPos top = under.above();
            if (!level.getBlockState(top).canBeReplaced() || !level.getBlockState(top).getFluidState().isEmpty()) continue;
            if (Meteors.wet(level, top)) continue;
            float roll = random.nextFloat();
            put.set(top, (roll < 0.45F ? Blocks.COARSE_DIRT : roll < 0.75F ? Blocks.COBBLED_DEEPSLATE : Blocks.BLACKSTONE).defaultBlockState());
        }
        return floor;
    }

    /**
     * A piece of the End, lying in its crater (newworld/Landfall): a rough lump of End stone half sunk in the floor, cracked
     * open, with Aerolite ore through it and on its faces, and a little of the island's obsidian fused into it.
     */
    private void endHeap(BlockPos floor) {
        int r = com.jayptucker.heroesevolved.newworld.NewWorldGeometry.CHUNK_RADIUS;
        BlockPos middle = level.getBlockState(floor).getDestroySpeed(level, floor) < 0 ? floor.above() : floor;
        List<BlockPos> placed = new ArrayList<>();
        for (int dx = -r; dx <= r; dx++)
            for (int dy = -r; dy <= r; dy++)
                for (int dz = -r; dz <= r; dz++) {
                    // Squat and rough: wider than tall, its edge broken by noise.
                    double d = Math.sqrt(dx * dx + dy * dy * 2.2 + dz * dz) + random.nextDouble() * .9;
                    if (d > r + .2) continue;
                    BlockPos p = middle.offset(dx, dy + 1, dz);
                    BlockState was = level.getBlockState(p);
                    if (was.getDestroySpeed(level, p) < 0 || level.getBlockEntity(p) != null) continue;
                    if (!was.isAir() && !was.canBeReplaced() && dy > 0) continue;
                    level.setBlockAndUpdate(p, (random.nextFloat() < .06F ? Blocks.OBSIDIAN : Blocks.END_STONE).defaultBlockState());
                    placed.add(p);
                }
        if (placed.isEmpty()) { level.setBlockAndUpdate(middle, Blocks.END_STONE.defaultBlockState()); placed.add(middle); }
        int ores = com.jayptucker.heroesevolved.newworld.NewWorldGeometry.ORES_LEAST
                + random.nextInt(com.jayptucker.heroesevolved.newworld.NewWorldGeometry.ORES_MOST - com.jayptucker.heroesevolved.newworld.NewWorldGeometry.ORES_LEAST + 1);
        BlockState ore = ModBlocks.AEROLITE_ORE.get().defaultBlockState();
        // Its heart first (so it is always there to dig for), then scattered through it, some showing on its faces: each
        // on a block of its own (picking with repeats once left four where five were promised).
        BlockPos heart = middle.above();
        level.setBlockAndUpdate(heart, ore);
        placed.remove(heart);
        net.minecraft.Util.shuffle(placed, random);
        for (int i = 1; i < ores && i - 1 < placed.size(); i++) level.setBlockAndUpdate(placed.get(i - 1), ore);
    }

    // ------------------------------------------------------------------
    // The ring: windows and trees
    // ------------------------------------------------------------------

    /** The columns the ring crossed this tick, from {@code r0} out to {@code r1}, join the queue. */
    private void band(float r0, float r1) {
        int r = (int) Math.ceil(r1);
        for (int dx = -r; dx <= r; dx++)
            for (int dz = -r; dz <= r; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d > r1 || d <= r0 && r0 > 0) continue;
                columns.enqueue(BlockPos.asLong(center.getX() + dx, 0, center.getZ() + dz));
            }
    }

    /** Works down the queue of columns until this tick's budget is spent. */
    private void work() {
        int budget = BUDGET, heard = 0;
        while (budget > 0 && !columns.isEmpty()) {
            long c = columns.dequeueLong();
            int x = BlockPos.getX(c), z = BlockPos.getZ(c);
            if (!level.hasChunk(x >> 4, z >> 4)) continue;
            double d = Math.sqrt((x + 0.5 - at.x) * (x + 0.5 - at.x) + (z + 0.5 - at.z) * (z + 0.5 - at.z));
            int[] broke = windows(x, z, d, HEARD_GLASS - heard);
            heard += broke[1];
            budget -= 1 + broke[0];
            if (d > crater + GONE && d <= trees) budget -= fell(x, z, d <= blast ? Fell.BURNT : Fell.FELLED);
        }
    }

    /**
     * Windows down the column at {@code x, z}, {@code distance} from the strike, break as the ring reaches them (all of
     * them inside the blast; fewer further out), the first {@code audible} of them with a sound. Returns how many broke,
     * and how many were heard.
     */
    private int[] windows(int x, int z, double distance, int audible) {
        float chance = MeteorGeometry.glass(great, left, distance);
        if (chance <= 0) return new int[] {0, 0};
        int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
        int bottom = Math.max(level.getMinBuildHeight(), Math.max(top - 32, center.getY() - 16));
        int broke = 0, heard = 0;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, top, z);
        for (int y = top; y >= bottom; y--) {
            p.setY(y);
            BlockState s = level.getBlockState(p);
            if (!(s.is(Tags.Blocks.GLASS_BLOCKS) || s.is(Tags.Blocks.GLASS_PANES)) || s.hasBlockEntity() || s.getDestroySpeed(level, p) < 0) continue;
            if (random.nextFloat() >= chance) continue;
            if (heard < audible) { level.destroyBlock(p, false); heard++; }
            else level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            broke++;
        }
        windows += broke;
        return new int[] {broke, heard};
    }

    /** Trees round the crater go with it, whole, before it is dug: none is left with its crown hanging over the hole. */
    private void clearByCrater() {
        int r = crater + GONE;
        for (int dx = -r; dx <= r; dx++)
            for (int dz = -r; dz <= r; dz++)
                if (dx * dx + dz * dz <= r * r) fell(center.getX() + dx, center.getZ() + dz, Fell.GONE);
    }

    /**
     * The wild tree whose trunk stands in the column at {@code x, z}, if there is one, goes as {@code how} says: all of
     * its wood and leaves are taken, then (unless it is gone) its stump is left standing and its trunk laid on the ground
     * pointing away from the strike, with its crown at the end if it is felled outside the blast. A tree is a column of
     * three or more logs standing on soil with leaves that grew there round its top (or did, until a neighbour fell
     * through them), and nothing a player put down: never a log house or a post. Returns the blocks it changed.
     */
    int fell(int x, int z, Fell how) {
        if (!level.hasChunk(x >> 4, z >> 4)) return 0;
        // Down the column from its top (or from well over the strike) to the first log that stands on soil: a branch
        // above the trunk, or anything over it (a roof, an overhang), is looked past.
        int top = Math.min(level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) - 1, center.getY() + 48);
        int bottom = Math.max(level.getMinBuildHeight(), top - 48);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, top, z);
        BlockPos foot = null;
        while (p.getY() > bottom) {
            if (!level.getBlockState(p).is(BlockTags.LOGS)) { p.move(Direction.DOWN); continue; }
            while (p.getY() > bottom && level.getBlockState(p.below()).is(BlockTags.LOGS)) p.move(Direction.DOWN);
            if (level.getBlockState(p.below()).is(BlockTags.DIRT)) { foot = p.immutable(); break; }
            p.move(Direction.DOWN);
        }
        if (foot == null || PlayerBuilt.is(level, foot)) return 0;
        int height = 1;
        while (height < 48 && level.getBlockState(foot.above(height)).is(BlockTags.LOGS)) height++;
        if (height < 3 || !wild(foot.above(height - 1))) return 0;
        BlockState log = level.getBlockState(foot);

        // Its wood: the logs joined to its trunk (and what grows on them), never a block a player put down.
        List<BlockPos> wood = new ArrayList<>(), crown = new ArrayList<>();
        LongOpenHashSet seen = new LongOpenHashSet();
        LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
        seen.add(foot.asLong());
        queue.enqueue(foot.asLong());
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        while (!queue.isEmpty() && wood.size() < MOST_WOOD) {
            BlockPos here = BlockPos.of(queue.dequeueLong());
            wood.add(here);
            for (int dx = -1; dx <= 1; dx++)
                for (int dy = -1; dy <= 1; dy++)
                    for (int dz = -1; dz <= 1; dz++) {
                        q.setWithOffset(here, dx, dy, dz);
                        if (Math.abs(q.getX() - foot.getX()) > 8 || Math.abs(q.getZ() - foot.getZ()) > 8 || q.getY() < foot.getY()
                                || q.getY() > foot.getY() + height + 12 || !seen.add(q.asLong())) continue;
                        BlockState s = level.getBlockState(q);
                        boolean grows = s.is(Blocks.VINE) || s.is(Blocks.COCOA) || s.is(Blocks.BEE_NEST);
                        if ((s.is(BlockTags.LOGS) || grows) && !PlayerBuilt.is(level, q)) {
                            if (grows) wood.add(q.immutable());
                            else queue.enqueue(q.asLong());
                        }
                    }
        }
        // Its leaves: those that grew round its wood, up to five steps out (and the snow on them).
        LongOpenHashSet near = new LongOpenHashSet();
        LongArrayList frontier = new LongArrayList();
        for (BlockPos w : wood) for (Direction d : Direction.values()) {
            long n = w.relative(d).asLong();
            if (near.add(n)) frontier.add(n);
        }
        BlockState leaf = null;
        for (int step = 0; step < 5 && !frontier.isEmpty() && crown.size() < MOST_LEAVES; step++) {
            LongArrayList further = new LongArrayList();
            for (int i = 0; i < frontier.size() && crown.size() < MOST_LEAVES; i++) {
                BlockPos here = BlockPos.of(frontier.getLong(i));
                BlockState s = level.getBlockState(here);
                if (s.is(Blocks.SNOW)) { if (!crown.isEmpty()) crown.add(here); continue; }
                if (!grown(s)) continue;
                if (leaf == null) leaf = s;
                crown.add(here);
                for (Direction d : Direction.values()) {
                    long n = here.relative(d).asLong();
                    if (near.add(n)) further.add(n);
                }
            }
            frontier = further;
        }
        // Taken from the top down, its crown first.
        Comparator<BlockPos> down = Comparator.comparingInt((BlockPos b) -> b.getY()).reversed();
        crown.sort(down);
        wood.sort(down);
        for (BlockPos c : crown) level.setBlock(c, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        for (BlockPos w : wood) if (how == Fell.GONE || !w.equals(foot)) level.setBlock(w, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        List<BlockPos> all = new ArrayList<>(wood);
        all.addAll(crown);
        BoundingBox box = BoundingBox.encapsulatingPositions(all).orElseThrow();
        fallen.add(box);
        felled++;
        int changed = crown.size() + wood.size() + loose(all, box.inflatedBy(LOOSE));
        if (how != Fell.GONE) changed += lay(foot, log, how == Fell.FELLED ? leaf : null, height - 1);
        return changed;
    }

    /** Whether leaves that grew there are round {@code top} (or were, until a tree felled before it took them). */
    private boolean wild(BlockPos top) {
        for (BoundingBox b : fallen) if (b.inflatedBy(2).isInside(top)) return true;
        for (BlockPos p : BlockPos.betweenClosed(top.offset(-2, -1, -2), top.offset(2, 2, 2)))
            if (grown(level.getBlockState(p))) return true;
        return false;
    }

    /** Leaves that grew on a tree (never ones a player put down, which are persistent). */
    private static boolean grown(BlockState s) {
        return s.getBlock() instanceof LeavesBlock && s.hasProperty(LeavesBlock.PERSISTENT) && !s.getValue(LeavesBlock.PERSISTENT);
    }

    /**
     * Grown leaves next to what a fallen tree lost that now touch no log, inside {@code reach}: taken too, from the top
     * down, so nothing is left hanging in the air. A neighbour's fall can cut the way through the leaves from a crown to
     * its trunk, and a crown can reach further than the five steps its tree's own search takes. A group that touches a
     * log, or runs out of {@code reach}, or is bigger than a crown, belongs to something still standing and stays.
     * Returns how many were taken.
     */
    private int loose(List<BlockPos> taken, BoundingBox reach) {
        LongOpenHashSet looked = new LongOpenHashSet(), kept = new LongOpenHashSet();
        List<BlockPos> loose = new ArrayList<>();
        LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
        for (BlockPos t : taken)
            for (Direction d : Direction.values()) {
                BlockPos start = t.relative(d);
                if (!reach.isInside(start) || !grown(level.getBlockState(start)) || !looked.add(start.asLong())) continue;
                List<BlockPos> group = new ArrayList<>();
                LongArrayList mine = new LongArrayList();
                mine.add(start.asLong());
                queue.clear();
                queue.enqueue(start.asLong());
                boolean held = false;
                while (!queue.isEmpty() && !held) {
                    BlockPos here = BlockPos.of(queue.dequeueLong());
                    group.add(here);
                    if (group.size() > MOST_LEAVES) { held = true; break; }
                    for (Direction e : Direction.values()) {
                        BlockPos n = here.relative(e);
                        BlockState s = level.getBlockState(n);
                        if (s.is(BlockTags.LOGS)) { held = true; break; }
                        if (!grown(s)) continue;
                        long key = n.asLong();
                        if (kept.contains(key) || !reach.isInside(n)) { held = true; break; }
                        if (looked.add(key)) { queue.enqueue(key); mine.add(key); }
                    }
                }
                if (held) kept.addAll(mine);
                else loose.addAll(group);
            }
        loose.sort(Comparator.comparingInt((BlockPos b) -> b.getY()).reversed());
        for (BlockPos l : loose) level.setBlock(l, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        return loose.size();
    }

    /**
     * Lays a felled trunk of {@code length} on the ground from beside its stump at {@code foot}, pointing away from the
     * strike, each log on the ground under it, stopping at a wall, water or a drop; then, if it has {@code leaf}, a crown
     * of it on the ground round its far end. Returns the blocks it placed.
     */
    private int lay(BlockPos foot, BlockState log, BlockState leaf, int length) {
        Vec3 out = new Vec3(foot.getX() + 0.5 - at.x, 0, foot.getZ() + 0.5 - at.z);
        if (out.lengthSqr() < 1.0E-4) return 0;
        out = out.normalize();
        Direction.Axis axis = Math.abs(out.x) >= Math.abs(out.z) ? Direction.Axis.X : Direction.Axis.Z;
        BlockState lying = log.hasProperty(RotatedPillarBlock.AXIS) ? log.setValue(RotatedPillarBlock.AXIS, axis) : log;
        int placed = 0, lastX = foot.getX(), lastZ = foot.getZ();
        BlockPos end = null;
        for (int i = 1; i <= Math.min(length, LONGEST_TRUNK); i++) {
            int x = foot.getX() + (int) Math.round(out.x * i), z = foot.getZ() + (int) Math.round(out.z * i);
            if (x == lastX && z == lastZ) continue;
            lastX = x;
            lastZ = z;
            BlockPos under = Meteors.floorUnder(level, new BlockPos(x, foot.getY() + 3, z), 8);
            if (under == null) break;
            BlockPos on = under.above();
            BlockState there = level.getBlockState(on);
            if (Math.abs(on.getY() - foot.getY()) > 3 || !there.canBeReplaced() || !there.getFluidState().isEmpty()) break;
            level.setBlock(on, lying, Block.UPDATE_ALL);
            placed++;
            end = on;
        }
        if (leaf == null || end == null) return placed;
        BlockState leaves = leaf.hasProperty(LeavesBlock.DISTANCE) ? leaf.setValue(LeavesBlock.DISTANCE, 1) : leaf;
        Direction ahead = Direction.fromAxisAndDirection(axis, (axis == Direction.Axis.X ? out.x : out.z) >= 0
                ? Direction.AxisDirection.POSITIVE : Direction.AxisDirection.NEGATIVE);
        Direction side = ahead.getClockWise();
        BlockPos tip = end.relative(ahead);
        // Low first, so each leaf has something under it.
        BlockPos[] spots = {tip, end.relative(side), end.relative(side.getOpposite()), tip.relative(side), tip.relative(side.getOpposite()),
                end.relative(ahead.getOpposite()).relative(side), end.relative(ahead.getOpposite()).relative(side.getOpposite()),
                tip.relative(ahead), end.above(), tip.above()};
        for (BlockPos s : spots) {
            BlockState there = level.getBlockState(s), below = level.getBlockState(s.below());
            if (!there.canBeReplaced() || !there.getFluidState().isEmpty()) continue;
            if (!(below.isFaceSturdy(level, s.below(), Direction.UP) || below.is(BlockTags.LOGS) || below.is(BlockTags.LEAVES))) continue;
            level.setBlock(s, leaves, Block.UPDATE_ALL);
            placed++;
        }
        return placed;
    }

    /** What it has done so far, for the admin status. */
    public String describe() {
        return (great ? "great" : "small") + " landing " + center.toShortString() + " tick " + age + ": " + dug + " dug, "
                + windows + " windows, " + felled + " trees, " + thrown + " thrown, crater " + crater + (braced ? ", braced" : "") + (wet ? ", in water" : "");
    }

    /** Whether a quake user braced the ground under it. */
    public boolean braced() { return braced; }
}

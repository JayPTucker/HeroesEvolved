package com.jayptucker.heroesevolved.electro;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CopperBulbBlock;
import net.minecraft.world.level.block.LightningRodBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Current runs through metal the way real electricity does (Trello #233). Whatever Electrokinesis puts into a conductor
 * (a bolt that ends on iron, a stream held on copper, a Thunderstrike landing on a rail) or into a body standing on or
 * touching one (every hit goes through {@link ElectroService#shock}) surges on through all the metal connected to it,
 * and everything else touching that metal is shocked as the current reaches it: foes on an iron floor, a mob in a
 * minecart on the rails, anyone leaning on the bars.
 *
 * <ul>
 *   <li><b>What conducts</b> is one question, {@link #conductive}: the block tag {@code #heroesevolved:conductive} (iron,
 *   gold, copper, netherite and other mods' metal blocks, bars, chains, rails, anvils, cauldrons, hoppers, lanterns,
 *   bells, iron doors and trapdoors, lightning rods, weighted plates) and anything named copper. Remote Hand, Circuit
 *   Thread and Counterweight ask it too.</li>
 *   <li><b>The server keeps the drawing's schedule.</b> A link of the crawl starts {@link ElectroGeometry#surgeArrives}
 *   ticks in, block by block from where it entered, and a body is shocked on the tick the crawl reaches the metal it
 *   touches, never before.</li>
 *   <li>Each surge carries {@link ElectroGeometry#SURGE_SHARE} of the hit, a little less every block; a body is shocked by
 *   surges at most once every {@link ElectroGeometry#SURGE_GAP} ticks, and a shock a surge gives never starts another.
 *   Friends and the caster are spared, as they are by every hit ({@link ElectroService#hostile}).</li>
 *   <li>A lightning rod in the metal gives off its pulse and a copper bulb toggles, as a real strike would.</li>
 *   <li><b>Water conducts too</b> (Trello #272): a hit on a body in water, or a bolt ending in it, spreads through all the
 *   water connected to it ({@link #water}, out to {@link ElectroGeometry#WATER_REACH} blocks) to every foe in it, at the
 *   same pace and share. A foe in another pond is safe. The caster is a body in the water like any other: in the same
 *   water, they take a jolt ({@link ElectroService#jolt}).</li>
 * </ul>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Conduction {
    public static final TagKey<Block> CONDUCTIVE = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "conductive"));
    /** How close to a block's shape a body counts as touching it. */
    private static final double CONTACT = .12;

    /** The metal current runs through: the blocks, nearest first, and how many blocks along each is from the entry. */
    public record Network(List<BlockPos> blocks, Map<BlockPos, Integer> depth, Map<BlockPos, BlockPos> from) {
        public boolean isEmpty() { return blocks.isEmpty(); }
    }

    /** A shock on its way along the metal or the water: who, how hard, the tick it arrives, and whether it is the caster's own. */
    private record Pending(ServerPlayer owner, LivingEntity target, float damage, long due, boolean self) {
        Pending(ServerPlayer owner, LivingEntity target, float damage, long due) { this(owner, target, damage, due, false); }
    }

    /** The water a caster last electrified and when: one surge reaches everyone in it, so it isn't searched again at once. */
    private record Wet(long at, it.unimi.dsi.fastutil.longs.LongOpenHashSet water) {}
    private static final Map<UUID, Wet> WET = new HashMap<>();

    private static final List<Pending> PENDING = new ArrayList<>();
    /** When each body was last shocked by a surge (game time). */
    private static final Map<UUID, Long> LAST = new HashMap<>();
    /** When each caster's held stream last surged (game time). */
    private static final Map<UUID, Long> STREAM = new HashMap<>();
    /** Shocks given by a surge never start another. */
    private static int surging;

    private Conduction() {}

    /** Does current run through this block's water? Water, a waterlogged block, a bubble column. */
    public static boolean wet(BlockState state) { return state.getFluidState().is(net.minecraft.tags.FluidTags.WATER); }

    /**
     * The water connected to {@code start} (face to face), breadth first, out to {@link ElectroGeometry#WATER_REACH}
     * blocks from it and {@link ElectroGeometry#WATER_MOST_BLOCKS} at most; empty if {@code start} isn't water. Unlike
     * metal it is kept only as a set: a body is reached by how far it is from where the current went in.
     */
    public static it.unimi.dsi.fastutil.longs.LongOpenHashSet water(ServerLevel level, BlockPos start) {
        var found = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();
        if (!level.hasChunkAt(start) || !wet(level.getBlockState(start))) return found;
        var seen = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();
        var queue = new it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue();
        long first = start.asLong();
        queue.enqueue(first); seen.add(first);
        int reach = ElectroGeometry.WATER_REACH * ElectroGeometry.WATER_REACH;
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        while (!queue.isEmpty() && found.size() < ElectroGeometry.WATER_MOST_BLOCKS) {
            long packed = queue.dequeueLong();
            found.add(packed);
            int x = BlockPos.getX(packed), y = BlockPos.getY(packed), z = BlockPos.getZ(packed);
            for (Direction direction : Direction.values()) {
                at.set(x + direction.getStepX(), y + direction.getStepY(), z + direction.getStepZ());
                long next = at.asLong();
                if (seen.contains(next)) continue;
                seen.add(next);
                if (at.distSqr(start) > reach || !level.hasChunkAt(at) || !wet(level.getBlockState(at))) continue;
                queue.enqueue(next);
            }
        }
        return found;
    }

    /** The water this body is in (any block of it its box overlaps), nearest its feet; null if none. */
    public static BlockPos inWater(LivingEntity body) {
        if (!(body.level() instanceof ServerLevel level)) return null;
        return wetContact(level, body, null);
    }

    /** The block of water {@code body} is in that is in {@code water} (any, if null), nearest its feet. */
    private static BlockPos wetContact(ServerLevel level, LivingEntity body, it.unimi.dsi.fastutil.longs.LongOpenHashSet water) {
        AABB box = body.getBoundingBox();
        BlockPos best = null; double bestDistance = Double.MAX_VALUE;
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
            if (water != null && !water.contains(pos.asLong())) continue;
            if (!level.hasChunkAt(pos)) continue;
            var fluid = level.getFluidState(pos);
            if (!fluid.is(net.minecraft.tags.FluidTags.WATER)) continue;
            if (box.minY > pos.getY() + fluid.getHeight(level, pos)) continue;
            double distance = Vec3.atCenterOf(pos).distanceToSqr(body.position());
            if (distance < bestDistance) { bestDistance = distance; best = pos.immutable(); }
        }
        return best;
    }

    /** The top of the water over {@code pos}: where current racing across it is drawn. */
    private static Vec3 surface(ServerLevel level, BlockPos pos) {
        BlockPos.MutableBlockPos top = pos.mutable();
        for (int i = 0; i < 32 && level.getFluidState(top.above()).is(net.minecraft.tags.FluidTags.WATER); i++) top.move(Direction.UP);
        return new Vec3(pos.getX() + .5, top.getY() + level.getFluidState(top).getHeight(level, top) + .02, pos.getZ() + .5);
    }

    /** Does current run through this block? */
    public static boolean conductive(BlockState state) {
        return !state.isAir() && (state.is(CONDUCTIVE) || BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath().contains("copper"));
    }

    /** The conductors connected to {@code start} (face to face), breadth first; empty if {@code start} isn't one. */
    public static Network network(ServerLevel level, BlockPos start) { return network(level, start, false); }

    /**
     * As {@link #network(ServerLevel, BlockPos)}; with {@code gaps}, current also leaps a single empty block between two
     * conductors (Copper Choir, retired with Circuit Thread).
     */
    public static Network network(ServerLevel level, BlockPos start, boolean gaps) {
        List<BlockPos> blocks = new ArrayList<>();
        Map<BlockPos, Integer> depth = new LinkedHashMap<>();
        Map<BlockPos, BlockPos> from = new HashMap<>();
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        start = start.immutable();
        queue.add(start); depth.put(start, 0);
        while (!queue.isEmpty() && seen.size() < ElectroGeometry.SURGE_MOST_BLOCKS * 4 && blocks.size() < ElectroGeometry.SURGE_MOST_BLOCKS) {
            BlockPos pos = queue.removeFirst();
            if (!seen.add(pos) || !level.hasChunkAt(pos) || pos.distSqr(start) > ElectroGeometry.SURGE_REACH * ElectroGeometry.SURGE_REACH
                    || !conductive(level.getBlockState(pos))) {
                if (!pos.equals(start)) depth.remove(pos);
                continue;
            }
            blocks.add(pos);
            int d = depth.get(pos);
            for (Direction direction : Direction.values()) {
                BlockPos next = pos.relative(direction);
                if (!depth.containsKey(next)) { depth.put(next, d + 1); from.put(next, pos); queue.addLast(next); }
                if (gaps) {
                    BlockPos far = pos.relative(direction, 2);
                    if (!depth.containsKey(far) && level.hasChunkAt(next) && level.getBlockState(next).isAir()) {
                        depth.put(far, d + 2); from.put(far, pos); queue.addLast(far);
                    }
                }
            }
        }
        Set<BlockPos> kept = new HashSet<>(blocks);
        depth.keySet().retainAll(kept);
        from.keySet().retainAll(kept);
        return new Network(List.copyOf(blocks), depth, from);
    }

    /** The conductor this body is touching (standing on, inside, or against), nearest its feet; null if none. */
    public static BlockPos touching(LivingEntity body) {
        if (!(body.level() instanceof ServerLevel level)) return null;
        BlockPos best = null; double bestDistance = Double.MAX_VALUE;
        Vec3 feet = body.position();
        for (Entity part : body.getVehicle() instanceof AbstractMinecart cart ? List.of(body, cart) : List.<Entity>of(body)) {
            AABB box = part.getBoundingBox().inflate(CONTACT);
            for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY - .2, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
                if (!level.hasChunkAt(pos)) continue;
                BlockState state = level.getBlockState(pos);
                if (!conductive(state) || !touches(level, pos, state, box)) continue;
                double distance = Vec3.atCenterOf(pos).distanceToSqr(feet);
                if (distance < bestDistance) { bestDistance = distance; best = pos.immutable(); }
            }
        }
        return best;
    }

    private static boolean touches(ServerLevel level, BlockPos pos, BlockState state, AABB box) {
        var shape = state.getShape(level, pos);
        if (shape.isEmpty()) return box.intersects(new AABB(pos));
        for (AABB part : shape.toAabbs()) if (part.move(pos).intersects(box)) return true;
        return false;
    }

    /**
     * A hit of {@code damage} landed on {@code target}: if it touches metal, the current surges on through it to whatever
     * else touches it. Shocks a surge gives never start another, and a held stream ({@code continuous}) surges at most
     * every {@link ElectroGeometry#SURGE_GAP} ticks. Returns how many bodies it will reach.
     */
    public static int fromHit(ServerPlayer owner, LivingEntity target, float damage, boolean continuous) {
        if (surging > 0 || damage <= 0 || !(target.level() instanceof ServerLevel level)) return 0;
        Long streamed = STREAM.get(owner.getUUID());
        if (continuous && streamed != null && level.getGameTime() - streamed < ElectroGeometry.SURGE_GAP) return 0;
        BlockPos metal = touching(target), water = inWater(target);
        if (metal == null && water == null) return 0;
        if (continuous) STREAM.put(owner.getUUID(), level.getGameTime());
        Set<UUID> spared = new HashSet<>(); spared.add(target.getUUID());
        int reached = metal == null ? 0 : surge(owner, level, metal, target.getBoundingBox().getCenter(), damage, spared);
        return reached + (water == null ? 0 : throughWater(owner, level, water, damage, spared));
    }

    /**
     * Current put straight into a block ({@code pos}, reached at {@code at}): a bolt's end, a stream held on it, a strike
     * landing beside it. Surges if it, or metal within a block of {@code at}, conducts. Returns how many bodies it reaches.
     */
    public static int intoBlock(ServerPlayer owner, ServerLevel level, BlockPos pos, Vec3 at, float damage) {
        if (surging > 0 || damage <= 0 || !level.hasChunkAt(pos)) return 0;
        BlockPos metal = conductive(level.getBlockState(pos)) ? pos.immutable() : null;
        if (metal == null) {
            double best = Double.MAX_VALUE;
            for (BlockPos near : BlockPos.betweenClosed(BlockPos.containing(at).offset(-1, -1, -1), BlockPos.containing(at).offset(1, 1, 1))) {
                if (!level.hasChunkAt(near) || !conductive(level.getBlockState(near))) continue;
                double distance = Vec3.atCenterOf(near).distanceToSqr(at);
                if (distance < best && distance <= 2.25) { best = distance; metal = near.immutable(); }
            }
        }
        int reached = metal == null ? 0 : surge(owner, level, metal, at, damage, new HashSet<>());
        // Water where it ended, or a block from it: a bolt into a pond, a strike on the sea.
        BlockPos water = wet(level.getBlockState(pos)) ? pos.immutable() : null;
        if (water == null) {
            double best = Double.MAX_VALUE;
            for (BlockPos near : BlockPos.betweenClosed(BlockPos.containing(at).offset(-1, -1, -1), BlockPos.containing(at).offset(1, 1, 1))) {
                if (!level.hasChunkAt(near) || !wet(level.getBlockState(near))) continue;
                double distance = Vec3.atCenterOf(near).distanceToSqr(at);
                if (distance < best && distance <= 2.25) { best = distance; water = near.immutable(); }
            }
        }
        return reached + (water == null ? 0 : throughWater(owner, level, water, damage, new HashSet<>()));
    }

    /**
     * Current goes into the water at {@code entry}: it spreads through all the water connected to it, and each foe in
     * that water (and the caster, if they are in it) is shocked as it gets there, by how far they are from the entry.
     * A caster's water isn't searched again while their last surge through it is fresh: that one already reached
     * everyone in it. Returns how many bodies it will reach.
     */
    public static int throughWater(ServerPlayer owner, ServerLevel level, BlockPos entry, float damage, Set<UUID> spared) {
        long now = level.getGameTime();
        Wet recent = WET.get(owner.getUUID());
        if (recent != null && now - recent.at() < ElectroGeometry.SURGE_GAP && recent.water().contains(entry.asLong())) return 0;
        var water = water(level, entry);
        if (water.isEmpty()) return 0;
        WET.put(owner.getUUID(), new Wet(now, water));

        Vec3 in = surface(level, entry);
        // Where it went in: branching current over the surface, then the runs racing out to each body.
        ElectroGeometry.show(level, Piece.ELECTRO_PULSE, in, in, 2.5, null, 0);
        level.playSound(null, entry, ModSounds.ELECTRO_ARC.get(), SoundSource.PLAYERS, 1.0F, .8F + level.random.nextFloat() * .15F);
        double reach = ElectroGeometry.WATER_REACH + 1;
        List<LivingEntity> bodies = new ArrayList<>(level.getEntitiesOfClass(LivingEntity.class, new AABB(entry).inflate(reach),
                body -> body.isAlive() && !body.isSpectator() && !spared.contains(body.getUUID())
                        && (body == owner || ElectroService.hostile(owner, body))));
        // The caster is looked for by name as well: a player the level doesn't list (another mod's, a test's) still stands there.
        if (!bodies.contains(owner) && owner.level() == level && owner.isAlive() && !spared.contains(owner.getUUID())
                && owner.position().distanceToSqr(Vec3.atCenterOf(entry)) <= reach * reach) bodies.add(owner);
        Vec3 center = Vec3.atCenterOf(entry);
        bodies.sort(Comparator.comparingDouble(body -> body.position().distanceToSqr(center)));
        int hits = 0;
        for (LivingEntity body : bodies) {
            boolean self = body == owner;
            if (!self && hits >= ElectroGeometry.SURGE_MOST_HITS) continue;
            BlockPos contact = wetContact(level, body, water);
            if (contact == null || !gapPassed(body.getUUID(), now)) continue;
            int depth = (int) Math.round(Math.sqrt(contact.distSqr(entry)));
            int arrives = ElectroGeometry.surgeArrives(depth);
            Vec3 to = surface(level, contact);
            // The run's scale is how long it takes to get there; it starts as the current goes in.
            ElectroGeometry.show(level, Piece.ELECTRO_WATER, in, to, Math.max(1, arrives - ElectroGeometry.SURGE_CRAWL), null,
                    ElectroGeometry.SURGE_CRAWL);
            ElectroGeometry.show(level, Piece.ELECTRO_ARC, to, body.getBoundingBox().getCenter(), .85, null, arrives);
            float share = ElectroGeometry.surgeDamage(damage, depth);
            PENDING.add(new Pending(owner, body, self ? share * ElectroGeometry.JOLT_SHARE : share, now + arrives, self));
            LAST.put(body.getUUID(), now + arrives);
            if (!self) hits++;
        }
        return hits;
    }

    /**
     * Current enters the metal at {@code entry} (coming from {@code from}): it crawls through every connected conductor,
     * and each body touching one (not the owner, not a friend, not {@code spared}) is shocked when it gets there.
     */
    public static int surge(ServerPlayer owner, ServerLevel level, BlockPos entry, Vec3 from, float damage, Set<UUID> spared) {
        Network network = network(level, entry);
        if (network.isEmpty()) return 0;
        long now = level.getGameTime();

        // Who touches this metal, and where: the block they touch nearest the entry.
        AABB reach = new AABB(entry);
        for (BlockPos pos : network.blocks()) reach = reach.minmax(new AABB(pos));
        Map<LivingEntity, BlockPos> bodies = new LinkedHashMap<>();
        for (LivingEntity body : level.getEntitiesOfClass(LivingEntity.class, reach.inflate(1.5), body -> body != owner && body.isAlive()
                && !body.isSpectator() && !spared.contains(body.getUUID()) && ElectroService.hostile(owner, body))) {
            BlockPos contact = contact(level, network, body);
            if (contact != null && gapPassed(body.getUUID(), now)) bodies.put(body, contact);
        }

        // The crawl: from where the current came in, then block to block, each link starting as the last one lands.
        Vec3 entryTop = top(entry);
        ElectroGeometry.show(level, Piece.ELECTRO_THREAD, from, entryTop, .9, null, 0);
        ElectroGeometry.show(level, Piece.ELECTRO_PULSE, entryTop, entryTop, .8, null, ElectroGeometry.SURGE_CRAWL);
        int drawn = 0;
        for (BlockPos pos : network.blocks()) {
            if (pos.equals(entry) || drawn >= 48) continue;
            BlockPos previous = network.from().getOrDefault(pos, entry);
            int depth = network.depth().getOrDefault(pos, 0);
            ElectroGeometry.show(level, Piece.ELECTRO_THREAD, top(previous), top(pos), .8, null,
                    ElectroGeometry.surgeArrives(depth) - ElectroGeometry.SURGE_CRAWL);
            drawn++;
        }
        level.playSound(null, entry, ModSounds.ELECTRO_ARC.get(), SoundSource.PLAYERS, 1.0F, .9F + level.random.nextFloat() * .2F);

        // A real strike works what it runs through: a rod's pulse, a bulb's toggle. Only where the caster may change
        // blocks (WorldMutationPolicy.mayAffect: spawn protection, claims that answer mayInteract, the border), each block
        // asked on its own, since the metal can run from open ground into someone's base. A probe, so no BreakEvent.
        int worked = 0;
        for (BlockPos pos : network.blocks()) {
            if (worked >= 6) break;
            BlockState state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof LightningRodBlock) && !(state.getBlock() instanceof CopperBulbBlock)
                    || !com.jayptucker.heroesevolved.effects.WorldMutationPolicy.mayAffect(owner, level, pos)) continue;
            if (state.getBlock() instanceof LightningRodBlock rod) { rod.onLightningStrike(state, level, pos); worked++; }
            else if (state.getBlock() instanceof CopperBulbBlock) { level.setBlock(pos, state.cycle(CopperBulbBlock.LIT), 3); worked++; }
        }

        // Each body is shocked as the crawl reaches the metal it touches, nearest first.
        List<Map.Entry<LivingEntity, BlockPos>> order = new ArrayList<>(bodies.entrySet());
        order.sort(Comparator.comparingInt(e -> network.depth().getOrDefault(e.getValue(), 0)));
        int hits = 0;
        for (var hit : order) {
            if (hits >= ElectroGeometry.SURGE_MOST_HITS) break;
            LivingEntity body = hit.getKey();
            int depth = network.depth().getOrDefault(hit.getValue(), 0);
            int arrives = ElectroGeometry.surgeArrives(depth);
            Vec3 contact = top(hit.getValue());
            ElectroGeometry.show(level, Piece.ELECTRO_ARC, contact, body.getBoundingBox().getCenter(), .85, null, arrives);
            ElectroGeometry.show(level, Piece.ELECTRO_PULSE, body.position(), body.position(), .7, null, arrives);
            PENDING.add(new Pending(owner, body, ElectroGeometry.surgeDamage(damage, depth), now + arrives));
            LAST.put(body.getUUID(), now + arrives);
            hits++;
        }
        return hits;
    }

    // ---- What the circuit asks (electro/Circuit): who else is on the same metal, or in the same water

    /** Runs {@code what} with nothing it strikes starting a surge: a closing has already counted everyone on the metal. */
    static void quietly(Runnable what) { surging++; try { what.run(); } finally { surging--; } }

    /** Foes standing on (or in) whatever {@code body} is standing on, nearest first, {@link ElectroGeometry#SURGE_MOST_HITS} at most. */
    static List<LivingEntity> sharing(ServerPlayer owner, LivingEntity body) {
        if (!(body.level() instanceof ServerLevel level)) return List.of();
        BlockPos metal = touching(body), water = inWater(body);
        return metal == null && water == null ? List.of() : sharing(owner, level, metal, water, body);
    }
    /** Foes touching the metal or the water that the block at {@code pos} is part of. */
    static List<LivingEntity> sharing(ServerPlayer owner, ServerLevel level, BlockPos pos) {
        if (!level.hasChunkAt(pos)) return List.of();
        BlockState state = level.getBlockState(pos);
        return sharing(owner, level, conductive(state) ? pos : null, wet(state) ? pos : null, null);
    }
    private static List<LivingEntity> sharing(ServerPlayer owner, ServerLevel level, BlockPos metal, BlockPos water, LivingEntity except) {
        if (metal == null && water == null) return List.of();
        Network network = metal == null ? null : network(level, metal);
        var pond = water == null ? null : water(level, water);
        AABB reach = new AABB(metal != null ? metal : water);
        if (network != null) for (BlockPos pos : network.blocks()) reach = reach.minmax(new AABB(pos));
        if (pond != null) reach = reach.minmax(new AABB(water).inflate(ElectroGeometry.WATER_REACH));
        Vec3 from = except != null ? except.position() : Vec3.atCenterOf(metal != null ? metal : water);
        return level.getEntitiesOfClass(LivingEntity.class, reach.inflate(1.5), t -> t != owner && t != except && t.isAlive() && !t.isSpectator()
                        && ElectroService.hostile(owner, t) && !insulated(level, t)
                        && (network != null && contact(level, network, t) != null || pond != null && wetContact(level, t, pond) != null))
                .stream().sorted(Comparator.comparingDouble(t -> t.position().distanceToSqr(from))).limit(ElectroGeometry.SURGE_MOST_HITS).toList();
    }
    /** Wool, honey and slime underfoot: nothing comes up through the floor at them. */
    static boolean insulated(ServerLevel level, LivingEntity t) {
        BlockState under = level.getBlockState(t.getOnPos());
        return t.onGround() && (under.is(net.minecraft.tags.BlockTags.WOOL) || under.is(net.minecraft.tags.BlockTags.WOOL_CARPETS)
                || under.is(net.minecraft.world.level.block.Blocks.HONEY_BLOCK) || under.is(net.minecraft.world.level.block.Blocks.SLIME_BLOCK));
    }

    /** The metal of {@code network} this body touches, nearest the entry; null if none. */
    private static BlockPos contact(ServerLevel level, Network network, LivingEntity body) {
        BlockPos best = null; int bestDepth = Integer.MAX_VALUE;
        for (Entity part : body.getVehicle() instanceof AbstractMinecart cart ? List.of(body, cart) : List.<Entity>of(body)) {
            AABB box = part.getBoundingBox().inflate(CONTACT);
            for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY - .2, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
                Integer depth = network.depth().get(pos);
                if (depth == null || depth >= bestDepth || !touches(level, pos, level.getBlockState(pos), box)) continue;
                best = pos.immutable(); bestDepth = depth;
            }
        }
        return best;
    }

    /** Where current runs over a block: the middle of its top. */
    private static Vec3 top(BlockPos pos) { return Vec3.atCenterOf(pos).add(0, .53, 0); }

    private static boolean gapPassed(UUID id, long now) {
        Long last = LAST.get(id);
        return last == null || now - last >= ElectroGeometry.SURGE_GAP;
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        if (PENDING.isEmpty()) {
            if (event.getServer().getTickCount() % 200 == 0) { LAST.clear(); STREAM.clear(); WET.clear(); }
            return;
        }
        for (Pending hit : List.copyOf(PENDING)) {
            LivingEntity target = hit.target();
            if (!(target.level() instanceof ServerLevel level)) { PENDING.remove(hit); continue; }
            if (level.getGameTime() < hit.due()) continue;
            PENDING.remove(hit);
            // An owner who left (logged out, changed worlds: removed, but not dead) lands nothing in their name;
            // ElectroService.forget drops their shocks too.
            if (!target.isAlive() || hit.owner().isRemoved() || hit.owner().hasDisconnected()) continue;
            surging++;
            try {
                // The caster in their own current's water: a jolt, not a hit (it never surges on, and never feeds them).
                if (hit.self()) ElectroService.jolt(hit.owner(), hit.damage());
                else ElectroService.shock(hit.owner(), target, hit.damage());
            } finally {
                surging--;
            }
            level.playSound(null, target.getX(), target.getY(), target.getZ(), ModSounds.ELECTRO_ZAP.get(), SoundSource.PLAYERS,
                    .7F, .95F + level.random.nextFloat() * .15F);
        }
    }

    /** The caster is gone (logout, a change of world, death): the shocks still on their way in their name are dropped. */
    public static void forget(ServerPlayer owner) {
        PENDING.removeIf(hit -> hit.owner() == owner || hit.owner().getUUID().equals(owner.getUUID()));
    }

    /** For tests and the console: shocks still on their way. */
    public static int pending() { return PENDING.size(); }

    /** Shocks still on their way to this body. */
    public static int pending(LivingEntity target) {
        return (int) PENDING.stream().filter(hit -> hit.target() == target).count();
    }

    @SubscribeEvent
    public static void stopping(ServerStoppingEvent event) {
        PENDING.clear();
        LAST.clear();
        STREAM.clear();
        WET.clear();
    }
}

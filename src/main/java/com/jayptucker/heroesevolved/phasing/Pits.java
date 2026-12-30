package com.jayptucker.heroesevolved.phasing;

import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.cryo.TemporaryBlocks;
import com.jayptucker.heroesevolved.effects.WorldMutationPolicy;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.PitPayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.speed.SpeedService;
import com.jayptucker.heroesevolved.team.Allies;
import com.jayptucker.heroesevolved.time.FixedInTime;
import com.jayptucker.heroesevolved.village.PlayerBuilt;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The rule Geokinesis is made of: <b>every stone that goes up leaves a hole its own shape, and the hole is yours too.</b> Whoever steps
 * in one is stuck to the waist; shut it and it hurts them and puts them out. Every move that lifts hands its cells to {@link #open},
 * and nothing else in the kit knows how the ground is dug, who falls in or how it is put back.
 * <p>
 * A hole is really dug ({@link TemporaryBlocks#hollow}, so a crash, a chunk that unloads or an owner who leaves puts it back) where the
 * owner may change every block of it and nobody built it; otherwise it is only drawn, and works the same: the body is let down into the
 * ground by the shackle's own hold ({@link DensityService#lower}), which is all that being in a hole ever is.
 */
public final class Pits {
    public enum State { WARNED, OPEN, SHUTTING, SHUT }
    /** How a hole shuts: on them, by itself (nobody is hurt), or put back with care. */
    public enum How { HARD, ITSELF, GENTLY }

    public static final class Pit {
        public final int id;
        public final ServerPlayer owner;
        public final ServerLevel level;
        /** The blocks of ground that are gone, top ones only; each of them is {@link #depth} deep. */
        public final List<BlockPos> cells;
        final Map<BlockPos, BlockState> was = new HashMap<>();
        final List<BlockPos> dugCells = new ArrayList<>(), stepped = new ArrayList<>();
        public int depth;
        public boolean dug;
        State state = State.WARNED;
        How how = How.ITSELF;
        long due, until;
        /** Set by a move whose own stone fits it: it stays whatever {@link GeoGeometry#LASTS} says, and doesn't count. */
        boolean kept;
        /** Whoever it has had. A star of trenches, or a disc's hole, has everyone once. */
        final Set<UUID> had = new HashSet<>();
        /** Runs when it has shut, with whoever it shut on. */
        java.util.function.Consumer<List<LivingEntity>> after;
        /** Called as it takes somebody; true if it has dealt with them itself. */
        java.util.function.Predicate<LivingEntity> takes;
        /** A cork (a boulder in the top of it): nobody comes out until then. */
        long corked = -1000;
        Pit(int id, ServerPlayer owner, List<BlockPos> cells, int depth) { this.id = id; this.owner = owner; this.level = owner.serverLevel(); this.cells = cells; this.depth = depth; }

        public State state() { return state; }
        public boolean open() { return state == State.OPEN; }
        public Vec3 middle() {
            double x = 0, y = 0, z = 0;
            for (BlockPos c : cells) { x += c.getX() + .5; y += c.getY() + 1; z += c.getZ() + .5; }
            return new Vec3(x / cells.size(), y / cells.size(), z / cells.size());
        }
        /** The cell a body at {@code at} is over (within {@code lip} of), nearest first, or null. */
        public BlockPos cell(Vec3 at, double lip) {
            BlockPos best = null; double near = Double.MAX_VALUE;
            for (BlockPos c : cells) {
                double dx = Math.max(0, Math.abs(at.x - c.getX() - .5) - .5), dz = Math.max(0, Math.abs(at.z - c.getZ() - .5) - .5);
                if (dx > lip || dz > lip) continue;
                double d = dx * dx + dz * dz + c.distToCenterSqr(at.x, c.getY() + .5, at.z) * .001;
                if (d < near) { near = d; best = c; }
            }
            return best;
        }
        double away(Vec3 at) { double best = Double.MAX_VALUE; for (BlockPos c : cells) best = Math.min(best, c.getCenter().add(0, .5, 0).distanceTo(at)); return best; }
        /** Whoever is stuck in it now. */
        public List<LivingEntity> inside() { return DensityService.in(this); }
    }

    private static final List<Pit> PITS = new ArrayList<>();
    private static final Map<UUID, Long> SAFE = new HashMap<>(), STUMBLED = new HashMap<>();
    private static int next;

    private Pits() {}

    private static long now(Entity e) { return e.getServer().overworld().getGameTime(); }

    // ---- Asking

    public static List<Pit> of(ServerPlayer p) { return PITS.stream().filter(k -> k.owner == p && k.state != State.SHUT).toList(); }
    /** Open and theirs, oldest first, without what a move is still holding up. */
    public static List<Pit> open(ServerPlayer p) { return PITS.stream().filter(k -> k.owner == p && k.state == State.OPEN).toList(); }
    static int count(ServerPlayer p) { int n = 0; for (Pit k : PITS) if (k.owner == p && !k.kept && (k.state == State.OPEN || k.state == State.WARNED)) n++; return n; }
    public static List<Pit> all() { return List.copyOf(PITS); }
    public static Pit at(ServerLevel level, Vec3 at, double lip) {
        for (Pit k : PITS) if (k.level == level && k.state == State.OPEN && k.cell(at, lip) != null && Math.abs(k.middle().y - at.y) < 3) return k;
        return null;
    }
    /** The hole of theirs a stamp shuts: the nearest with somebody in it, or else the nearest. */
    public static Pit nearest(ServerPlayer p) {
        return open(p).stream().filter(k -> !k.kept && k.away(p.position()) <= GeoGeometry.NEAREST)
                .min(Comparator.comparing((Pit k) -> k.inside().isEmpty()).thenComparingDouble(k -> k.away(p.position()))).orElse(null);
    }
    /** The hole of theirs they are looking at. */
    public static Pit looked(ServerPlayer p, double reach) {
        Vec3 eye = p.getEyePosition(), aim = p.getLookAngle();
        Pit best = null; double most = .9;
        for (Pit k : open(p)) {
            Vec3 to = k.middle().subtract(eye);
            double d = to.length();
            if (d > reach) continue;
            double dot = to.normalize().dot(aim) + 1.2 / Math.max(3, d) * .1;
            if (dot > most) { most = dot; best = k; }
        }
        return best;
    }

    // ---- Opening

    /**
     * Opens a hole {@code warn} ticks from now where these blocks of ground are: the top of the ground in each column within two blocks
     * of the one given. Null if there is no earth in any of them.
     */
    public static Pit open(ServerPlayer p, List<BlockPos> columns, int depth, int warn) { return open(p, columns, depth, warn, false); }
    /** {@code kept}: a move is holding it open, so it neither counts nor shuts by itself. */
    static Pit open(ServerPlayer p, List<BlockPos> columns, int depth, int warn, boolean kept) {
        ServerLevel level = p.serverLevel();
        boolean metal = GeoMoves.has(p, GeoNodes.METAL);
        List<BlockPos> cells = new ArrayList<>();
        for (BlockPos column : columns) {
            BlockPos top = top(level, column, 2, metal);
            // Two holes never share a block: the ground there is already gone.
            if (top != null && !cells.contains(top) && !taken(level, top)) cells.add(top);
        }
        if (cells.isEmpty()) return null;
        Pit pit = new Pit(++next, p, cells, Math.max(1, depth));
        for (BlockPos c : cells) pit.was.put(c, level.getBlockState(c));
        pit.due = now(p) + Math.max(1, warn);
        pit.until = pit.due + GeoGeometry.LASTS;
        pit.kept = kept;
        // One more than they are allowed, and the oldest shuts by itself.
        int allowed = GeoGeometry.allowed(GeoMoves.level(p));
        while (!kept && count(p) >= allowed) {
            Pit oldest = PITS.stream().filter(k -> k.owner == p && !k.kept && (k.state == State.OPEN || k.state == State.WARNED)).findFirst().orElse(null);
            if (oldest == null) break;
            shut(oldest, How.ITSELF, 1);
        }
        PITS.add(pit);
        tell(pit);
        return pit;
    }
    /** The top block of earth in this column that has open air over it, within {@code reach} up or down; null if it isn't earth. */
    public static BlockPos top(ServerLevel level, BlockPos column, int reach, boolean metal) {
        for (int y = reach; y >= -reach; y--) {
            BlockPos at = column.above(y);
            if (!level.hasChunkAt(at) || level.isOutsideBuildHeight(at)) return null;
            BlockState state = level.getBlockState(at), over = level.getBlockState(at.above());
            if (state.getCollisionShape(level, at).isEmpty() || !over.getCollisionShape(level, at.above()).isEmpty()) continue;
            return EarthGeometry.earth(state, metal) && over.getFluidState().isEmpty() ? at.immutable() : null;
        }
        return null;
    }
    static boolean taken(ServerLevel level, BlockPos at) {
        for (Pit k : PITS) if (k.level == level && k.state != State.SHUT && k.cells.contains(at)) return true;
        return TemporaryBlocks.isTemporary(level, at);
    }
    /** More of it: a trench that goes on opening ahead of a crack. */
    static void more(Pit pit, BlockPos column) {
        if (pit.state != State.OPEN && pit.state != State.WARNED || pit.cells.size() > 200) return;
        BlockPos top = top(pit.level, column, 2, GeoMoves.has(pit.owner, GeoNodes.METAL));
        if (top == null || pit.cells.contains(top) || taken(pit.level, top)) return;
        pit.cells.add(top);
        pit.was.put(top, pit.level.getBlockState(top));
        if (pit.state == State.OPEN && pit.dug && !(may(pit, top) && dig(pit, top))) undig(pit);
        tell(pit);
    }

    /** Deeper: whoever is in it goes down with the floor. */
    static void deepen(Pit pit, int depth) {
        if (pit.depth >= depth || pit.state != State.OPEN && pit.state != State.WARNED) return;
        pit.depth = depth;
        if (pit.state == State.OPEN && pit.dug) {
            pit.dug = false;
            boolean may = true;
            List<BlockPos> deeper = new ArrayList<>();
            for (BlockPos c : pit.cells) for (int d = 0; d < depth && may; d++) {
                BlockPos at = c.below(d);
                if (pit.dugCells.contains(at)) continue;
                may = solidFor(pit, at) && !pit.level.getBlockState(c.below(depth)).getCollisionShape(pit.level, c.below(depth)).isEmpty();
                if (may) deeper.add(at);
            }
            if (may) for (BlockPos at : deeper) if (TemporaryBlocks.hollow(pit.level, at, GeoGeometry.LASTS + 400, pit.owner)) pit.dugCells.add(at);
            pit.dug = true;
            if (!may) pit.depth = depth - 1;
        }
        tell(pit);
    }
    /** Another hole of the same bender's becomes part of this one. */
    static void join(Pit pit, Pit other) {
        if (pit == other || other.state != State.OPEN || pit.state != State.OPEN) return;
        if (pit.dug != other.dug) { if (pit.dug) undig(pit); else undig(other); }
        for (BlockPos c : other.cells) if (!pit.cells.contains(c)) { pit.cells.add(c); pit.was.put(c, other.was.get(c)); }
        pit.dugCells.addAll(other.dugCells); other.dugCells.clear();
        pit.stepped.addAll(other.stepped); other.stepped.clear();
        pit.depth = Math.max(pit.depth, other.depth);
        DensityService.moved(other, pit);
        other.state = State.SHUT;
        tell(other); tell(pit);
        PITS.remove(other);
    }
    /** Every edge of it goes out by a block. */
    static void widen(Pit pit) {
        for (BlockPos c : List.copyOf(pit.cells)) for (Direction side : Direction.Plane.HORIZONTAL) more(pit, c.relative(side));
    }

    /** Whether all of this block, and what is under it for the depth of the hole, may really be taken out. */
    private static boolean may(Pit pit, BlockPos top) {
        ServerLevel level = pit.level;
        if (FixedInTime.scene(level.dimension()) || FixedInTime.ground(level, top)) return false;
        for (int d = 0; d < pit.depth; d++) {
            if (!solidFor(pit, top.below(d))) return false;
        }
        BlockPos over = top.above(), under = top.below(pit.depth);
        return level.getBlockEntity(over) == null && !PlayerBuilt.is(level, over) && !level.getBlockState(under).getCollisionShape(level, under).isEmpty();
    }
    private static boolean solidFor(Pit pit, BlockPos at) {
        ServerLevel level = pit.level;
        BlockState state = level.getBlockState(at);
        if (state.isAir() || level.getBlockEntity(at) != null || state.getDestroySpeed(level, at) < 0 || !state.isCollisionShapeFullBlock(level, at)
                || PlayerBuilt.is(level, at) || !WorldMutationPolicy.mayAffect(pit.owner, level, at)) return false;
        for (Direction side : Direction.Plane.HORIZONTAL) if (!level.getFluidState(at.relative(side)).isEmpty()) return false;
        return true;
    }
    private static boolean dig(Pit pit, BlockPos top) {
        int life = GeoGeometry.LASTS + 400;
        List<BlockPos> took = new ArrayList<>();
        // What grows on it goes first and comes back last, or it would hang there and drop.
        BlockPos over = top.above();
        BlockState plant = pit.level.getBlockState(over);
        if (!plant.isAir()) {
            BlockPos tip = over.above();
            if (pit.level.getBlockState(tip).is(plant.getBlock()) && TemporaryBlocks.hollow(pit.level, tip, life, pit.owner)) took.add(tip);
            if (TemporaryBlocks.hollow(pit.level, over, life, pit.owner)) took.add(over);
        }
        for (int d = 0; d < pit.depth; d++) {
            if (!TemporaryBlocks.hollow(pit.level, top.below(d), life, pit.owner)) { took.reversed().forEach(at -> TemporaryBlocks.restore(pit.level, at, null)); return false; }
            took.add(top.below(d));
        }
        pit.dugCells.addAll(took);
        return true;
    }
    private static void undig(Pit pit) {
        for (BlockPos at : pit.dugCells.reversed()) TemporaryBlocks.restore(pit.level, at, null);
        pit.dugCells.clear(); pit.stepped.clear();
        pit.dug = false;
    }

    private static void opened(Pit pit) {
        pit.state = State.OPEN;
        pit.dug = true;
        for (BlockPos c : pit.cells) if (!may(pit, c)) { pit.dug = false; break; }
        if (pit.dug) for (BlockPos c : pit.cells) if (!dig(pit, c)) { undig(pit); break; }
        Vec3 at = pit.middle();
        pit.level.playSound(null, at.x, at.y, at.z, SoundEvents.ROOTED_DIRT_BREAK, SoundSource.PLAYERS, 1, .5F);
        pit.level.playSound(null, at.x, at.y, at.z, SoundEvents.DEEPSLATE_BREAK, SoundSource.PLAYERS, .7F, .5F);
        tell(pit);
        GeoNodes.opened(pit);
    }

    // ---- Shutting

    /** Shuts it {@code warn} ticks from now; the jade line runs round it until then. */
    public static void shut(Pit pit, How how, int warn) {
        if (pit.state == State.SHUT || pit.state == State.SHUTTING && how != How.HARD) return;
        if (pit.state == State.WARNED) { pit.state = State.SHUT; tell(pit); return; }
        pit.how = how;
        long due = now(pit.owner) + Math.max(1, warn);
        pit.due = pit.state == State.SHUTTING ? Math.min(pit.due, due) : due;
        pit.state = State.SHUTTING;
        pit.kept = false;
        tell(pit);
    }

    private static void closed(Pit pit) {
        List<LivingEntity> on = new ArrayList<>(pit.inside());
        ServerPlayer p = pit.owner;
        Vec3 at = pit.middle();
        boolean hard = pit.how == How.HARD && !p.isRemoved();
        if (pit.how == How.GENTLY) GeoHidden.buried(pit);
        // Bodies first, then the blocks: nobody is ever left inside one.
        for (LivingEntity t : on) DensityService.release(t);
        AABB box = new AABB(at, at).inflate(1);
        for (BlockPos c : pit.cells) box = box.minmax(new AABB(c).expandTowards(0, -pit.depth, 0).expandTowards(0, .5, 0));
        for (Entity e : pit.level.getEntities((Entity) null, box, e -> !(e instanceof LivingEntity body && on.contains(body)) && !e.isSpectator() && (e instanceof LivingEntity || e instanceof ItemEntity))) {
            BlockPos cell = pit.cell(e.position(), .3);
            if (cell == null || e.getY() >= cell.getY() + 1 || e.getY() < cell.getY() + .5 - pit.depth) continue;
            Vec3 up = new Vec3(e.getX(), cell.getY() + 1.01, e.getZ());
            if (e instanceof LivingEntity body) Earthworks.carry(body, up); else e.setPos(up);
        }
        pit.state = State.SHUT;
        undig(pit);
        List<LivingEntity> struck = new ArrayList<>();
        if (hard) for (LivingEntity t : on) {
            if (!t.isAlive() || !StyleHits.hostile(p, t)) continue;
            StyleHits.hurt(p, t, GeoGeometry.shut(GeoMoves.level(p)) * (float) GeoMoves.strength(p));
            Vec3 out = t.position().subtract(at).multiply(1, 0, 1);
            StyleHits.shove(t, (out.lengthSqr() < 1e-4 ? Vec3.ZERO : out.normalize().scale(.25)).add(0, .55, 0));
            struck.add(t);
        }
        boolean big = pit.cells.size() > 12;
        pit.level.playSound(null, at.x, at.y, at.z, SoundEvents.DEEPSLATE_PLACE, SoundSource.PLAYERS, hard ? 1.4F : .7F, .5F);
        if (hard) pit.level.playSound(null, at.x, at.y, at.z, SoundEvents.WARDEN_ATTACK_IMPACT, SoundSource.PLAYERS, struck.isEmpty() ? .5F : 1, .7F);
        if (!struck.isEmpty() || big && hard) CameraShakePayload.sendAround(pit.level, at, 12, big ? .5F : .25F, 6);
        tell(pit);
        if (pit.after != null) pit.after.accept(struck);
        GeoNodes.shut(pit, struck);
    }

    // ---- Who goes in

    /** Nothing can take them again for a while. */
    static void safe(LivingEntity t) { SAFE.put(t.getUUID(), now(t) + GeoGeometry.SAFE); }
    public static boolean isSafe(LivingEntity t) { return SAFE.getOrDefault(t.getUUID(), -1000L) > now(t); }
    static void unsafe(LivingEntity t) { SAFE.remove(t.getUUID()); }

    /** Puts them in it. False for a boss, who only stumbles, and for anyone who has just come out of one. */
    static boolean take(Pit pit, LivingEntity t, BlockPos cell) {
        ServerPlayer p = pit.owner;
        if (DensityService.immovable(t) || t.getBbHeight() > 4) {
            if (now(t) - STUMBLED.getOrDefault(t.getUUID(), -1000L) < GeoGeometry.STUMBLES) return false;
            STUMBLED.put(t.getUUID(), now(t));
            StyleHits.hurt(p, t, GeoGeometry.STUMBLE * (float) GeoMoves.strength(p));
            t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 2, false, false, true));
            return false;
        }
        if (isSafe(t) || DensityService.embedded(t)) return false;
        if (pit.takes != null && pit.takes.test(t)) return false;
        if (GeoNodes.wrongHole(pit, t)) return false;
        double half = Math.max(0, .5 - t.getBbWidth() / 2 - .02);
        Vec3 surface = new Vec3(Math.clamp(t.getX(), cell.getX() + .5 - half, cell.getX() + .5 + half), cell.getY() + 1, Math.clamp(t.getZ(), cell.getZ() + .5 - half, cell.getZ() + .5 + half));
        int ticks = GeoGeometry.HELD + (EarthGeometry.Material.of(pit.was.get(cell)) == EarthGeometry.Material.MUD || com.jayptucker.heroesevolved.hydro.HydroService.soaked(t) ? 20 : 0);
        double depth = Math.min(pit.depth + (GeoMoves.has(p, GeoNodes.METAL) && GeoNodes.ironclad(t) ? 1 : 0), t.getBbHeight() * .82);
        if (!pit.dug) depth = Math.min(depth, t.getBbHeight() * (pit.depth > 1 ? .8 : .5));
        DensityService.lower(t, p, pit, surface, depth, ticks);
        pit.had.add(t.getUUID());
        GeoMoves.sound(p, surface, SoundEvents.ROOTED_DIRT_FALL, 1, .6F);
        GeoNodes.fellIn(pit, t);
        return true;
    }

    /** Whoever is being dragged over one of theirs goes in, whether they are standing or not. */
    static void over(ServerPlayer p, LivingEntity t) {
        for (Pit pit : PITS) if (pit.owner == p && pit.state == State.OPEN) {
            BlockPos cell = pit.cell(t.position(), 0);
            if (cell != null && Math.abs(t.getY() - cell.getY() - 1) < 1.2 && take(pit, t, cell)) return;
        }
    }

    /** Beside the hole at the level of the ground, nearest to them: where a body comes up. */
    static Vec3 beside(Pit pit, LivingEntity t, Vec3 near) {
        Vec3 best = null; double most = Double.MAX_VALUE;
        for (BlockPos c : pit.cells) for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
            BlockPos at = c.offset(x, 0, z);
            if (pit.cells.contains(at)) continue;
            for (int y = 1; y >= 0; y--) {
                Vec3 spot = new Vec3(at.getX() + .5, at.getY() + 1 + y, at.getZ() + .5);
                double d = spot.distanceToSqr(near);
                if (d < most && SpeedService.safe(t, spot) && !pit.level.getBlockState(at.above(y)).getCollisionShape(pit.level, at.above(y)).isEmpty()) { most = d; best = spot; }
            }
        }
        return best;
    }

    // ---- The world ticking

    public static void tick(MinecraftServer server) {
        long time = server.overworld().getGameTime();
        for (Pit pit : List.copyOf(PITS)) {
            boolean gone = pit.owner.isRemoved() || !pit.owner.isAlive() || pit.owner.level() != pit.level;
            switch (pit.state) {
                case WARNED -> { if (gone) { pit.state = State.SHUT; tell(pit); } else if (time >= pit.due) opened(pit); }
                case OPEN -> {
                    if (gone || !pit.kept && time >= pit.until) { shut(pit, How.ITSELF, gone ? 1 : GeoGeometry.WARN); break; }
                    catches(pit, time);
                    steps(pit);
                    if ((time + pit.id) % 40 == 0) tell(pit);
                }
                case SHUTTING -> { if (time >= pit.due) closed(pit); else if (pit.how == How.HARD) catches(pit, time); }
                case SHUT -> { }
            }
            if (pit.state == State.SHUT) PITS.remove(pit);
        }
        if (time % 100 == 0) { SAFE.values().removeIf(until -> until < time); STUMBLED.values().removeIf(at -> time - at > 400); }
    }

    private static void catches(Pit pit, long time) {
        AABB box = new AABB(pit.cells.get(0));
        for (BlockPos c : pit.cells) box = box.minmax(new AABB(c));
        for (LivingEntity t : pit.level.getEntitiesOfClass(LivingEntity.class, box.inflate(1, pit.depth + 1, 1), t -> t.isAlive() && !t.isPassenger() && StyleHits.hostile(pit.owner, t))) {
            BlockPos cell = pit.cell(t.position(), GeoGeometry.LIP);
            // Loose Edges: stand beside one for a second, and the side goes.
            if (cell == null && t.onGround() && GeoMoves.has(pit.owner, GeoNodes.LOOSE_EDGES)) { cell = pit.cell(t.position(), 1); if (cell != null && !GeoNodes.lingers(pit, t)) cell = null; }
            if (cell == null) continue;
            double over = t.getY() - cell.getY() - 1;
            // On the ground by it, or already on the way down. Whoever jumps it, or flies, is over it.
            if (over > .1 || over < -pit.depth - .6 || !t.onGround() && over > -.05) continue;
            take(pit, t, cell);
        }
    }

    /** A step comes up under a friend's foot just in time, and goes again when they have gone by. */
    private static void steps(Pit pit) {
        if (!pit.dug) return;
        Vec3 at = pit.middle();
        double wide = Math.sqrt(pit.cells.size()) + 3;
        List<LivingEntity> friends = pit.level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(wide + 8, 4, wide + 8),
                t -> t != pit.owner && t.isAlive() && (Allies.allied(pit.owner, t) || t instanceof AbstractVillager && !StyleHits.hostile(pit.owner, t)));
        if (friends.isEmpty() && pit.stepped.isEmpty()) return;
        for (BlockPos c : pit.cells) {
            boolean near = false;
            for (LivingEntity t : friends) {
                Vec3 ahead = t.position().add(t.getDeltaMovement().multiply(4, 0, 4));
                if (Math.abs(t.getY() - c.getY() - 1) < 2.5 && (reach(c, t.position()) < GeoGeometry.STEP || reach(c, ahead) < GeoGeometry.STEP * .6)) { near = true; break; }
            }
            boolean up = pit.stepped.contains(c);
            if (near && !up && pit.inside().stream().noneMatch(t -> reach(c, t.position()) < .4)) {
                for (LivingEntity t : friends) if (reach(c, t.position()) < .3 && t.getY() < c.getY() + 1) Earthworks.carry(t, new Vec3(t.getX(), c.getY() + 1.01, t.getZ()));
                TemporaryBlocks.restore(pit.level, c, null);
                pit.dugCells.remove(c);
                pit.stepped.add(c);
                pit.level.playSound(null, c, SoundEvents.ROOTED_DIRT_PLACE, SoundSource.PLAYERS, .6F, .8F);
            } else if (!near && up) {
                pit.stepped.remove(c);
                if (TemporaryBlocks.hollow(pit.level, c, GeoGeometry.LASTS + 400, pit.owner)) pit.dugCells.add(c);
            }
        }
    }
    private static double reach(BlockPos c, Vec3 at) { return Math.max(Math.abs(at.x - c.getX() - .5), Math.abs(at.z - c.getZ() - .5)) - .5; }

    // ---- Telling

    private static void tell(Pit pit) {
        List<Integer> blocks = new ArrayList<>(pit.cells.size());
        for (BlockPos c : pit.cells) blocks.add(Block.getId(pit.was.getOrDefault(c, Blocks.STONE.defaultBlockState())));
        int due = pit.state == State.WARNED || pit.state == State.SHUTTING ? (int) Math.max(0, pit.due - now(pit.owner)) : pit.how == How.HARD ? 1 : 0;
        Vec3 at = pit.middle();
        PacketDistributor.sendToPlayersNear(pit.level, null, at.x, at.y, at.z, 96,
                new PitPayload(pit.id, pit.owner.getId(), pit.state.ordinal(), due, pit.depth, pit.dug, List.copyOf(pit.cells), blocks));
    }

    /** Puts all of theirs back at once: they have gone, or lost it. */
    public static void forget(ServerPlayer p) {
        for (Pit pit : List.copyOf(PITS)) if (pit.owner == p) away(pit);
    }
    /** Put back at once, and nobody is hurt. */
    static void away(Pit pit) {
        for (LivingEntity t : pit.inside()) DensityService.release(t);
        undig(pit);
        pit.state = State.SHUT;
        tell(pit);
        PITS.remove(pit);
    }
    public static void clear() { for (Pit pit : List.copyOf(PITS)) away(pit); SAFE.clear(); STUMBLED.clear(); }
}

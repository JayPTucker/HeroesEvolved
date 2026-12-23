package com.jayptucker.heroesevolved.builds;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.meteor.MeteorGeometry;
import com.jayptucker.heroesevolved.meteor.Meteors;
import com.jayptucker.heroesevolved.network.BuildFallPayload;
import com.jayptucker.heroesevolved.network.BuildModelPayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.newworld.LandingSpots;
import com.jayptucker.heroesevolved.newworld.Landfall;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.newworld.NewWorldData;
import com.jayptucker.heroesevolved.newworld.NewWorldGen;
import com.jayptucker.heroesevolved.village.PlayerBuilt;
import com.jayptucker.heroesevolved.village.VillageTickets;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Builds from the old world coming down in the new one (docs/falling-builds.md). Once whoever built one is on their feet
 * there and the pieces of the End are down, it falls out of the sky some way off, on open ground nobody has touched:
 * whole and burning as it comes (drawn by {@code client/effects/setpiece/BuildArt} from this clock), then a crater, and
 * the {@link Wreck} set down in it under the dust. It comes once. A build still in the sky when the server stops, or
 * whose owner leaves before it starts, comes again later; one that has struck is finished first.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class BuildFalls {
    /** How long it is in the sky, and how long clients get to build it before it starts down. */
    public static final int FALL = 180, READY = 30;
    /** The first comes this long after its owner is up in the new world (after the End's pieces), the next as long after that. */
    static final int FIRST = 1400, NEXT = 900;
    /** How far from its owner it comes down, and how near anybody it never does. */
    static final int NEAR = 120, FAR = 260, NOBODY_WITHIN = 80;
    /** Ticks from its strike until the crater is dug and the wreck goes in, and blocks set down in one tick. */
    static final int DUG = 14, BUDGET = 1200;
    /** How long it smokes, to be found by. */
    static final int SMOKES = 8400;

    private enum Stage { LOOK, LOAD, SKY, DIG, SET, DONE }

    private record Put(BlockPos at, BlockState state, @Nullable CompoundTag data) {}

    static final class Fall {
        final ServerLevel level;
        final BuildCopy copy;
        /** The build it is, marked as down once it is; null for a test drop, which can be done again. */
        final @Nullable Builds.Build build;
        final ServerPlayer owner;
        final int id;
        final int near, far;
        Stage stage = Stage.LOOK;
        @Nullable Vec3 land;
        /** Where it starts from. */
        @Nullable Vec3 from;
        int tries, waited;
        long start, struck;
        @Nullable Wreck wreck;
        final List<Put> puts = new ArrayList<>();
        /** What stands of it, once set down, and which of that are chests and the like: nothing else is set down over those. */
        final List<BlockPos> set = new ArrayList<>();
        final Set<BlockPos> stores = new HashSet<>();
        /** What is written on them or kept in them, put there once they all stand. */
        final Map<BlockPos, CompoundTag> inside = new HashMap<>();
        int next;

        Fall(ServerLevel level, BuildCopy copy, @Nullable Builds.Build build, ServerPlayer owner, int near, int far) {
            this.level = level; this.copy = copy; this.build = build; this.owner = owner; this.near = near; this.far = far; this.id = ++sequence;
        }

        String key() { return "build_fall:" + id; }
        /** How far round its middle its wreck may lie. */
        int round() { return Wreck.round(copy); }
        /** How much of a great meteor's crater it digs. */
        float strike() { return Mth.clamp(Math.max(copy.sx, copy.sz) * .3F + 2, 6, 11) / MeteorGeometry.crater(true); }
    }

    private record Smoke(ServerLevel level, List<BlockPos> from, long until) {}

    private static int sequence;
    private static final List<Fall> FALLS = new ArrayList<>();
    private static final List<Smoke> SMOKING = new ArrayList<>();
    /** When each player's next may come. */
    private static final Map<UUID, Long> WHEN = new HashMap<>();
    private static @Nullable Fall last;

    private BuildFalls() {}

    // ------------------------------------------------------------------
    // Who one comes for
    // ------------------------------------------------------------------

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) { tick(event.getServer()); }

    static void tick(MinecraftServer server) {
        for (Fall f : List.copyOf(FALLS)) if (f.level.getServer() == server) {
            try { step(f); }
            catch (RuntimeException broken) { HeroesEvolved.LOGGER.error("A falling build broke off", broken); f.stage = Stage.DONE; }
            if (f.stage == Stage.DONE) { FALLS.remove(f); VillageTickets.release(f.key()); }
        }
        long now = server.overworld().getGameTime();
        if (now % 6 == 0) smoke();
        if (now % 20 != 0) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) due(p, now);
    }

    /** Whether one of {@code p}'s builds is due, and if so it starts: they crossed, are up, and nothing of theirs is falling. */
    static boolean due(ServerPlayer p, long now) {
        ServerLevel world = NewWorld.world(p.getServer());
        if (world == null || p.level() != world || !p.isAlive() || Landfall.falling(p)) return false;
        NewWorldData.Crossed crossed = NewWorldData.get(p.getServer()).crossed(p.getUUID());
        if (crossed == null || !crossed.landed()) return false;
        List<Builds.Build> owed = Builds.get(p.getServer()).owed(p.getUUID());
        if (owed.isEmpty()) return false;
        Long when = WHEN.putIfAbsent(p.getUUID(), now + FIRST);
        if (when == null || now < when) return false;
        for (Builds.Build b : owed) {
            if (FALLS.stream().anyMatch(f -> f.build == b || f.build != null && f.owner.getUUID().equals(p.getUUID()))) continue;
            BuildCopy copy = BuildKeeper.get(p.getServer(), b.name);
            WHEN.put(p.getUUID(), now + NEXT);
            if (copy == null) continue;
            FALLS.add(new Fall(world, copy, b, p, NEAR, FAR));
            return true;
        }
        return false;
    }

    /** The console: {@code copy} comes down not far from {@code p}, wherever they are, as often as wanted. */
    public static void drop(ServerPlayer p, BuildCopy copy) { FALLS.add(new Fall(p.serverLevel(), copy, null, p, 70, 130)); }

    /** Tests, previews: {@code copy} starts down on {@code land} now, over {@code p}. */
    static Fall dropAt(ServerPlayer p, BuildCopy copy, Vec3 land) {
        Fall f = new Fall(p.serverLevel(), copy, null, p, 0, 0);
        f.land = land;
        VillageTickets.hold(f.level, BlockPos.containing(land), f.key(), (f.round() >> 4) + 2);
        FALLS.add(f);
        launch(f);
        return f;
    }

    public static int falling() { return FALLS.size(); }

    /** The console's cancel: nothing more comes down now; one that has struck is finished. */
    public static int cancel() {
        int n = 0;
        for (Fall f : List.copyOf(FALLS)) {
            if (f.stage == Stage.DIG || f.stage == Stage.SET) finish(f); else n++;
            if (f.stage == Stage.SKY) for (ServerPlayer p : f.level.players()) PacketDistributor.sendToPlayer(p, BuildFallPayload.gone(f.id));
            VillageTickets.release(f.key());
        }
        FALLS.clear();
        WHEN.replaceAll((id, when) -> when + NEXT);
        return n;
    }

    // ------------------------------------------------------------------
    // One fall
    // ------------------------------------------------------------------

    private static void step(Fall f) {
        long now = f.level.getGameTime();
        switch (f.stage) {
            case LOOK -> look(f);
            case LOAD -> {
                int r = f.round();
                BlockPos at = BlockPos.containing(f.land);
                if (!BuildCopy.loaded(f.level, at.offset(-r, 0, -r), at.offset(r, 0, r))) { if (++f.waited > 1200) f.stage = Stage.LOOK; return; }
                f.land = new Vec3(f.land.x, surface(f.level, at.getX(), at.getZ()), f.land.z);
                if (!free(f)) { f.stage = Stage.LOOK; return; }
                launch(f);
            }
            case SKY -> {
                if (now == f.start) f.level.playSound(null, f.owner.blockPosition(), SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.WEATHER, 1.4F, .5F);
                if (now >= f.start + FALL) strike(f);
            }
            case DIG -> { if (now - f.struck >= DUG) { plan(f); f.stage = Stage.SET; } }
            case SET -> { if (set(f, BUDGET)) settled(f); }
            default -> { }
        }
    }

    /** One more place to come down on: open, dry, level ground as far off as it should be, by the generator alone. */
    private static void look(Fall f) {
        if (f.owner.hasDisconnected()) { f.stage = Stage.DONE; return; }
        if (++f.tries > 160) {
            HeroesEvolved.LOGGER.warn("Found nowhere for a build to come down near {}; it will try again", f.owner.getGameProfile().getName());
            WHEN.put(f.owner.getUUID(), f.level.getServer().overworld().getGameTime() + NEXT);
            f.stage = Stage.DONE;
            return;
        }
        double a = f.level.random.nextDouble() * Math.PI * 2, d = f.near + f.level.random.nextDouble() * (f.far - f.near + f.tries * 2);
        int x = Mth.floor(f.owner.getX() + Math.cos(a) * d), z = Mth.floor(f.owner.getZ() + Math.sin(a) * d), r = Math.max(6, Math.max(f.copy.sx, f.copy.sz) / 3);
        int y = LandingSpots.height(f.level, x, z);
        // Out of land after many tries (an island), anywhere will do.
        if (f.tries < 100 && !LandingSpots.land(f.level, x, y, z)) return;
        int low = y, high = y;
        for (int[] o : new int[][]{{r, 0}, {-r, 0}, {0, r}, {0, -r}}) { int h = LandingSpots.height(f.level, x + o[0], z + o[1]); low = Math.min(low, h); high = Math.max(high, h); }
        if (high - low > 3 + f.tries / 12) return;
        f.land = new Vec3(x + .5, y, z + .5);
        f.waited = 0;
        VillageTickets.hold(f.level, BlockPos.containing(f.land), f.key(), (f.round() >> 4) + 2);
        f.stage = Stage.LOAD;
    }

    /** Whether nobody and nothing of anybody's is where {@code f} would come down (its ground is loaded). */
    private static boolean free(Fall f) {
        Vec3 land = f.land;
        for (ServerPlayer p : f.level.players()) if (p.position().subtract(land).horizontalDistance() < Math.min(NOBODY_WITHIN, f.near)) return false;
        int r = f.round();
        BlockPos at = BlockPos.containing(land);
        if (com.jayptucker.heroesevolved.town.FirstTown.near(f.level, at, r)) return false;
        for (int x = at.getX() - r >> 4; x <= at.getX() + r >> 4; x++) for (int z = at.getZ() - r >> 4; z <= at.getZ() + r >> 4; z++) {
            LevelChunk chunk = f.level.getChunk(x, z);
            if (PlayerBuilt.touched(chunk)) return false;
        }
        for (int x = -r; x <= r; x += r / 2) for (int z = -r; z <= r; z += r / 2) {
            BlockPos p = new BlockPos(at.getX() + x, ground(f.level, at.getX() + x, at.getZ() + z), at.getZ() + z);
            if (f.level.structureManager().hasAnyStructureAt(p)) return false;
        }
        return f.tries >= 100 || f.level.getFluidState(at.below()).isEmpty();
    }

    private static int ground(ServerLevel level, int x, int z) { return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z); }

    private static void launch(Fall f) {
        f.start = f.level.getGameTime() + READY;
        f.stage = Stage.SKY;
        last = f;
        f.from = BuildGeometry.from(f.owner.position(), f.land, f.level.random.nextBoolean() ? 1 : -1);
        BuildModelPayload model = new BuildModelPayload(-f.id, 0, f.copy.look(f.level.registryAccess()));
        BuildFallPayload fall = new BuildFallPayload(f.id, f.from, f.land, f.start, FALL, MeteorGeometry.blast(true) * f.strike());
        for (ServerPlayer p : f.level.players()) { PacketDistributor.sendToPlayer(p, model); PacketDistributor.sendToPlayer(p, fall); }
        if (f.build != null) say(f.owner, Component.translatable("newworld.heroesevolved.build.coming"));
        HeroesEvolved.LOGGER.info("{} comes down at {}", f.build == null ? "A build (a test)" : "The build " + f.build.name, BlockPos.containing(f.land).toShortString());
    }

    private static void strike(Fall f) {
        f.struck = f.level.getGameTime();
        f.stage = Stage.DIG;
        Meteors.crash(f.level, f.land, f.strike());
        CameraShakePayload.sendAround(f.level, f.land, 110, 1, 45);
        f.level.playSound(null, BlockPos.containing(f.land), SoundEvents.GLASS_BREAK, SoundSource.WEATHER, 4, .6F);
        f.level.playSound(null, BlockPos.containing(f.land), SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, SoundSource.WEATHER, 4, .5F);
    }

    /** Where every block of the wreck goes, now that the crater is dug. */
    private static void plan(Fall f) {
        double heading = Math.atan2(f.land.z - f.from.z, f.land.x - f.from.x);
        Wreck w = f.wreck = Wreck.of(f.copy, NewWorldGen.rules(), f.level.random.nextLong(), heading);
        BlockPos at = BlockPos.containing(f.land), foot = at.below(2);
        BlockState rubble = Blocks.COARSE_DIRT.defaultBlockState();
        // The ground still under it, so the big piece rests on something.
        Map<Long, Integer> lowest = new HashMap<>();
        for (Wreck.Cell c : w.big) lowest.merge(BlockPos.asLong(c.at().getX(), 0, c.at().getZ()), c.at().getY(), Math::min);
        lowest.forEach((column, y) -> {
            if (y > 2) return;
            int x = foot.getX() + BlockPos.getX(column), z = foot.getZ() + BlockPos.getZ(column);
            for (int k = 1; k <= 7; k++) {
                BlockPos p = new BlockPos(x, foot.getY() + y - k, z);
                if (f.level.getBlockState(p).isCollisionShapeFullBlock(f.level, p)) break;
                f.puts.add(new Put(p, (x * 7 + z * 13 + k) % 3 == 0 ? Blocks.GRAVEL.defaultBlockState() : rubble, null));
            }
        });
        // (From the bottom, or gravel would fall.)
        f.puts.sort(java.util.Comparator.comparingInt(p -> p.at.getY()));
        for (BlockPos room : w.rooms) f.puts.add(new Put(foot.offset(room), Blocks.AIR.defaultBlockState(), null));
        for (Wreck.Cell c : w.big) f.puts.add(new Put(foot.offset(c.at()), c.state(), c.data()));
        for (Wreck.Piece p : w.small) {
            int x = at.getX() + p.x(), z = at.getZ() + p.z(), y = surface(f.level, x, z);
            for (Wreck.Cell c : p.cells()) f.puts.add(new Put(new BlockPos(x, y, z).offset(c.at()), c.state(), c.data()));
        }
        // The loose ones find the ground when their turn comes: some lie on others.
        for (Wreck.Loose l : w.loose) f.puts.add(new Put(new BlockPos(at.getX() + l.x(), Integer.MIN_VALUE, at.getZ() + l.z()), l.state(), l.data()));
    }

    /** The first free block over the ground at a column, whatever grows there. */
    private static int surface(ServerLevel level, int x, int z) {
        int y = ground(level, x, z);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, y - 1, z);
        while (p.getY() > level.getMinBuildHeight() && (level.getBlockState(p).is(BlockTags.LOGS) || level.getBlockState(p).is(BlockTags.LEAVES) || level.getBlockState(p).canBeReplaced())) p.move(0, -1, 0);
        return p.getY() + 1;
    }

    /** Sets down up to {@code budget} more of it; true once it is all there. */
    private static boolean set(Fall f, int budget) {
        int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
        for (int end = Math.min(f.puts.size(), f.next + budget); f.next < end; f.next++) {
            Put put = f.puts.get(f.next);
            BlockPos at = put.at.getY() == Integer.MIN_VALUE ? new BlockPos(put.at.getX(), surface(f.level, put.at.getX(), put.at.getZ()), put.at.getZ()) : put.at;
            if (!f.level.isInWorldBounds(at) || !f.level.getWorldBorder().isWithinBounds(at) || PlayerBuilt.is(f.level, at)) continue;
            boolean holds = Stores.is(put.state);
            if (f.stores.contains(at)) { if (!holds) continue; while (f.stores.contains(at)) at = at.above(); }
            BlockState was = f.level.getBlockState(at);
            if (was.getDestroySpeed(f.level, at) < 0) continue;
            if (put.state.isAir()) { if (!was.isAir()) f.level.setBlock(at, put.state, Block.UPDATE_CLIENTS); continue; }
            if (!f.level.setBlock(at, put.state, flags)) continue;
            if (put.data != null) f.inside.put(at.immutable(), put.data);
            if (holds) f.stores.add(at.immutable());
            f.set.add(at);
        }
        return f.next >= f.puts.size();
    }

    /** It is all there: what lost its wall is propped up or gone, the edges join up as blocks do, and it is theirs. */
    private static void settled(Fall f) {
        f.stage = Stage.DONE;
        // (Not as each is set down: Create's vaults join up as they are placed, and one filled after that came apart.)
        f.inside.forEach((at, data) -> {
            BlockEntity be = f.level.getBlockEntity(at);
            if (be == null) return;
            try { be.loadWithComponents(data, f.level.registryAccess()); }
            catch (RuntimeException broken) { HeroesEvolved.LOGGER.error("Couldn't put back what was in {} at {}", be.getBlockState(), at, broken); }
            be.setChanged();
            f.level.sendBlockUpdated(at, be.getBlockState(), be.getBlockState(), 3);
        });
        List<BlockPos> all = new ArrayList<>(new LinkedHashSet<>(f.set));
        for (BlockPos p : List.copyOf(all)) {
            BlockState s = f.level.getBlockState(p);
            if (!Salvage.written(s) || s.canSurvive(f.level, p)) continue;
            BlockPos prop = p.relative(hung(s));
            if (f.level.getBlockState(prop).canBeReplaced()) { f.level.setBlock(prop, f.wreck.filler, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE); all.add(prop); }
        }
        for (int pass = 0; pass < 2; pass++) for (BlockPos p : all) {
            BlockState s = f.level.getBlockState(p);
            if (s.isAir()) continue;
            BlockState joined = Block.updateFromNeighbourShapes(s, f.level, p);
            if (!joined.isAir() && !joined.canSurvive(f.level, p)) joined = Blocks.AIR.defaultBlockState();
            if (joined != s) f.level.setBlock(p, joined, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        all.removeIf(p -> f.level.getBlockState(p).isAir());
        for (BlockPos p : all) PlayerBuilt.mark(f.level, p);
        f.set.clear();
        f.set.addAll(all);
        smoulder(f, all);
        BlockPos at = BlockPos.containing(f.land);
        if (f.build != null) {
            Builds.get(f.level.getServer()).fell(f.build, at);
            say(f.owner, Component.translatable("newworld.heroesevolved.build.down" + (f.wreck.inside.stacks() > 0 ? ".chests" : ""), way(f.owner.position(), f.land),
                    Math.max(10, (int) Math.round(f.owner.position().subtract(f.land).horizontalDistance() / 10) * 10)));
        }
        HeroesEvolved.LOGGER.info("{} blocks of {} are left, of {} that could have come and {} in all, at {}; in its {} chests and the like, {} of {} stacks are ash", f.wreck.came(),
                f.build == null ? "a build (a test)" : f.build.name, f.wreck.could, f.copy.blocks(), at.toShortString(), f.stores.size(), f.wreck.inside.ash(), f.wreck.inside.stacks());
    }

    /** Which way the block holding up {@code s} is. */
    private static Direction hung(BlockState s) {
        if (s.is(BlockTags.CEILING_HANGING_SIGNS)) return Direction.UP;
        if (s.is(BlockTags.WALL_HANGING_SIGNS)) return s.getValue(BlockStateProperties.HORIZONTAL_FACING).getClockWise();
        if (s.hasProperty(BlockStateProperties.ATTACH_FACE) && s.getValue(BlockStateProperties.ATTACH_FACE) != AttachFace.WALL) return Direction.DOWN;
        return s.hasProperty(BlockStateProperties.HORIZONTAL_FACING) ? s.getValue(BlockStateProperties.HORIZONTAL_FACING).getOpposite() : Direction.DOWN;
    }

    /** Everything left to do of {@code f}, at once (it has struck). */
    private static void finish(Fall f) {
        if (f.stage == Stage.DIG) { plan(f); f.stage = Stage.SET; }
        if (f.stage == Stage.SET) { set(f, Integer.MAX_VALUE - f.next); settled(f); }
    }

    /** The compass direction of {@code to} from {@code from}, in words. */
    public static Component way(Vec3 from, Vec3 to) {
        String[] ways = {"south", "southwest", "west", "northwest", "north", "northeast", "east", "southeast"};
        double yaw = Math.toDegrees(Math.atan2(-(to.x - from.x), to.z - from.z));
        return Component.translatable("newworld.heroesevolved.way." + ways[Math.floorMod((int) Math.round(yaw / 45), 8)]);
    }

    private static void say(ServerPlayer p, Component line) { p.sendSystemMessage(line.copy().withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC)); }

    // ------------------------------------------------------------------
    // Its smoke
    // ------------------------------------------------------------------

    private static void smoulder(Fall f, List<BlockPos> all) {
        List<BlockPos> open = new ArrayList<>();
        for (BlockPos p : all) if (f.level.canSeeSky(p.above())) open.add(p);
        List<BlockPos> from = new ArrayList<>();
        for (int i = 0; i < 6 && !open.isEmpty(); i++) from.add(open.remove(f.level.random.nextInt(open.size())));
        if (!from.isEmpty()) SMOKING.add(new Smoke(f.level, from, f.level.getGameTime() + SMOKES));
    }

    private static void smoke() {
        SMOKING.removeIf(s -> s.level.getGameTime() > s.until);
        for (Smoke s : SMOKING) for (BlockPos p : s.from) {
            if (s.level.random.nextInt(3) == 0) continue;
            for (ServerPlayer seer : s.level.players()) if (seer.blockPosition().distSqr(p) < 300 * 300)
                s.level.sendParticles(seer, ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, true, p.getX() + .2 + s.level.random.nextDouble() * .6, p.getY() + 1, p.getZ() + .2 + s.level.random.nextDouble() * .6, 0, 0, .09, 0, 1);
        }
    }

    // ------------------------------------------------------------------

    /** Before anything is saved: one that has struck is finished; one still in the sky comes again. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void stopping(ServerStoppingEvent event) {
        for (Fall f : List.copyOf(FALLS)) if (f.stage == Stage.DIG || f.stage == Stage.SET) finish(f);
        FALLS.clear();
        SMOKING.clear();
        WHEN.clear();
        last = null;
    }

    /** The last fall begun (tests, previews). */
    static @Nullable Fall last() { return last; }
    /** The newest on its way, whether or not it is in the sky yet (tests). */
    static Fall newest() { return FALLS.getLast(); }
    static boolean down(Fall f) { return f.stage == Stage.DONE; }
    /** Tests: {@code p}'s next may come now. */
    static void hurry(ServerPlayer p) { WHEN.put(p.getUUID(), -1000L); }
}

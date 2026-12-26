package com.jayptucker.heroesevolved.town;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.dungeon.Dungeons;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.newworld.NewWorldData;
import com.jayptucker.heroesevolved.newworld.NewWorldGeometry;
import com.jayptucker.heroesevolved.reborn.Noonday;
import com.jayptucker.heroesevolved.structure.Blueprint;
import com.jayptucker.heroesevolved.turning.TurningData;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.visitors.CollectFields;
import net.minecraft.nbt.visitors.FieldSelector;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;

/**
 * The town everyone lands round (docs/agents/new-world.md, "The first town"): Guynorman's, with the lab he and Lily live
 * in, the general store, the lot past it and everything else the story needs ({@link TownPlan#STORY}).
 * <p>
 * It is chosen once, while the first players are still in the space scene, before anything of the new world is made: one of
 * the places the world would have tried a town anyway, with a plan that has all of it. Finding one is slow, so it is worked
 * out on another thread ({@link #ready}); then the plan is kept, and the world makes that one there when it comes to it
 * ({@link #pinned}). Every other town stays as random as it was. A world that already had landings or a home for Guynorman
 * when this was added never chooses one: there he lives where he did, or in the first town with an observatory
 * ({@code turning/Neighbour}).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class FirstTown {
    /** How far out it looks, in the regions towns are spread over, and how many plans it tries in each place. */
    private static final int RINGS = 8, GUESSES = 60, PLANS = 4;
    /** How long the choice may hold up the first player who comes down, how long it then has to hand over the best it has, and how long it may take at all, in seconds. */
    private static final int HOLD_UP = 20, HAND_OVER = 5, LONGEST = 90;

    private FirstTown() {}

    // ------------------------------------------------------------------
    // Kept
    // ------------------------------------------------------------------

    /** The choice, kept with the new world itself. */
    static final class Data extends SavedData {
        private static final Factory<Data> FACTORY = new Factory<>(Data::new, Data::load);
        @Nullable ChunkPos chunk;
        @Nullable TownPlan plan;
        /** Peter's barn in the wheat past the last lamp, and whether it is up yet. */
        Barn.@Nullable Spot barn;
        boolean barnUp;
        /** The rooms under the lab have been found: nothing hides them any more. */
        boolean found;
        /** The general store has been opened: until then its doors are locked ({@link Kept}). */
        boolean shopOpen;
        /** The trees behind the lab's kitchen have been felled. */
        boolean yard;
        /** The half-built picture house is up, and its load of girders has come down ({@link PictureHouse}). */
        boolean house, fallen;
        /** Whoever has reached the town. */
        final Set<UUID> arrived = new HashSet<>();

        static Data of(ServerLevel world) { return world.getDataStorage().computeIfAbsent(FACTORY, HeroesEvolved.MOD_ID + "_first_town"); }

        static Data load(CompoundTag t, HolderLookup.Provider access) {
            Data d = new Data();
            if (t.contains("plan")) { d.plan = TownPlan.load(t.getCompound("plan")); d.chunk = new ChunkPos(t.getLong("chunk")); }
            if (t.contains("barn")) d.barn = Barn.Spot.load(t.getCompound("barn"));
            d.barnUp = t.getBoolean("barn_up");
            d.found = t.getBoolean("found");
            d.shopOpen = t.getBoolean("shop_open");
            d.yard = t.getBoolean("yard");
            d.house = t.getBoolean("house");
            d.fallen = t.getBoolean("fallen");
            for (Tag id : t.getList("arrived", Tag.TAG_INT_ARRAY)) d.arrived.add(NbtUtils.loadUUID(id));
            return d;
        }
        @Override public CompoundTag save(CompoundTag t, HolderLookup.Provider access) {
            if (plan != null && chunk != null) { t.put("plan", plan.save()); t.putLong("chunk", chunk.toLong()); }
            if (barn != null) t.put("barn", barn.save());
            t.putBoolean("barn_up", barnUp);
            t.putBoolean("found", found);
            t.putBoolean("shop_open", shopOpen);
            t.putBoolean("yard", yard);
            t.putBoolean("house", house);
            t.putBoolean("fallen", fallen);
            ListTag ids = new ListTag();
            arrived.forEach(id -> ids.add(NbtUtils.createUUID(id)));
            t.put("arrived", ids);
            return t;
        }
    }

    /** Which chunk of which world's generator the first town starts in, its plan and its barn: read by the threads that make the world. */
    private record Pin(ChunkGenerator generator, ChunkPos chunk, TownPlan plan, Barn.@Nullable Spot barn) {}
    private static volatile @Nullable Pin pin;

    /** The first town's plan, if it is what starts in {@code chunk} of {@code generator}'s world. */
    static @Nullable TownPlan pinned(ChunkGenerator generator, ChunkPos chunk) {
        Pin p = pin;
        return p != null && p.generator == generator && p.chunk.equals(chunk) ? p.plan : null;
    }

    /**
     * Whether a pool of lava dug from {@code corner}, the first block of a chunk {@code generator} is planting, could reach the
     * barn, its wheat or the way there: it starts anywhere in that chunk and is sixteen blocks wide. Asked from any thread.
     */
    static boolean barnBy(ChunkGenerator generator, BlockPos corner) {
        Pin p = pin;
        return p != null && p.generator == generator && p.barn != null && p.barn.near(corner.offset(15, 0, 15), 22);
    }

    /** How far another town, a relay station or Noonday stays from the barn's field and the way there: their banks reach twenty blocks, and the land is fitted to them for twelve more. */
    static final int BARN_CLEAR = 32;
    /**
     * Whether something {@code generator} would begin on {@code lot} comes too near the barn, its wheat or the way there. Those are no part of
     * the town's structure, so the sets' own distances don't know of them: of six barns measured, one had a relay station in the
     * corner of its wheat and one had the next one's bank of earth against it (December 2026). Asked from any thread.
     */
    public static boolean barnMeets(ChunkGenerator generator, BoundingBox lot) {
        Pin p = pin;
        return p != null && p.generator == generator && p.barn != null && p.barn.meets(lot, BARN_CLEAR);
    }

    /** What is chosen in {@code world} is told to the threads that make it, and to what hides the rooms under the lab. */
    static void publish(ServerLevel world, Data d) {
        pin = d.plan == null || d.chunk == null ? null : new Pin(world.getChunkSource().getGenerator(), d.chunk, d.plan, d.barn);
        rooms = d.plan == null || d.found ? null : Downstairs.under(d.plan);
        Downstairs.hide(rooms);
    }

    @SubscribeEvent
    public static void loaded(LevelEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel world && world.dimension() == NewWorld.WORLD) publish(world, Data.of(world));
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) {
        stop();
        pin = null;
        rooms = null;
    }

    // ------------------------------------------------------------------
    // Asked
    // ------------------------------------------------------------------

    /** The first town's plan, or null in a world without one. */
    public static @Nullable TownPlan plan(ServerLevel world) { return world.dimension() == NewWorld.WORLD ? Data.of(world).plan : null; }

    /** Its bell, or null in a world without one. */
    public static @Nullable BlockPos bell(ServerLevel world) {
        TownPlan plan = plan(world);
        return plan == null ? null : plan.bell().atY(plan.lots().getFirst().ground() + 2);
    }

    /** Where Peter's barn stands or will, or null. */
    public static Barn.@Nullable Spot barn(ServerLevel world) { return plan(world) == null ? null : Data.of(world).barn; }
    /** Whether it stands there yet: it goes up once somebody is near ({@link Barn}). */
    public static boolean barnUp(ServerLevel world) { return barn(world) != null && Data.of(world).barnUp; }

    /** Whether {@code at} is within {@code r} blocks of the town, of the barn and its wheat, or of the way between them: nothing may crash down there. */
    public static boolean near(ServerLevel world, BlockPos at, int r) { Stands stands = stands(world); return stands != null && stands.near(at, r); }

    /** What there is of it that nothing may crash down on, for any thread to ask ({@code builds/BuildGround}); or null in a world without one. */
    public static @Nullable Stands stands(ServerLevel world) { TownPlan plan = plan(world); return plan == null ? null : new Stands(plan, barn(world)); }
    public record Stands(TownPlan plan, Barn.@Nullable Spot barn) {
        /** Whether {@code at} is within {@code r} blocks of any of it. */
        public boolean near(BlockPos at, int r) { return in(plan, at, r) || barn != null && barn.near(at, r); }
    }
    /** Whether {@code at} is in {@code plan}'s town: on one of its lots or streets, or within {@code r} blocks of one. */
    static boolean in(TownPlan plan, BlockPos at, int r) {
        BlockPos c = plan.in(at.getX(), at.getZ());
        return plan.lots().stream().anyMatch(l -> l.rect().away(c.getX(), c.getZ()) <= r) || plan.streets().stream().anyMatch(s -> s.rect().away(c.getX(), c.getZ()) <= r);
    }

    /** Whether {@code at} is under the town's lamps: on its lots or streets, or a few steps past them. The barn in the wheat isn't. */
    public static boolean inTown(ServerLevel world, BlockPos at) { TownPlan plan = plan(world); return plan != null && in(plan, at, 8); }

    private static volatile Downstairs.@Nullable Rooms rooms;
    /** The rooms under the lab while nobody may find them, or null. */
    public static Downstairs.@Nullable Rooms sealed(ServerLevel world) { return rooms; }

    public static boolean found(ServerLevel world) { return Data.of(world).found; }
    /** Chapter Two finds the rooms under the lab (or the console hides them again): the ground opens to picks, powers and eyes, or shuts. */
    public static void found(ServerLevel world, boolean now) {
        Data d = Data.of(world);
        if (d.plan == null || d.found == now) return;
        d.found = now;
        d.setDirty();
        publish(world, d);
        Dungeons.reseal(world.getServer());
        Downstairs.Rooms under = Downstairs.under(d.plan);
        if (under != null) Downstairs.resend(world, under);
        TownAhead.tellAll(world.getServer());
    }

    public static boolean shopOpen(ServerLevel world) { return Data.of(world).shopOpen; }
    /** Unlocks the general store, once somebody is there to serve in it, or locks it again. */
    public static void openShop(ServerLevel world, boolean open) { Data d = Data.of(world); d.shopOpen = open; d.setDirty(); }

    /** Everything the general store's building stands on and takes up, or null. */
    public static @Nullable BoundingBox shop(ServerLevel world) {
        TownPlan plan = plan(world);
        TownPlan.Lot store = plan == null ? null : plan.lot(TownPlan.STORE);
        return store == null ? null : Kept.box(plan, store);
    }

    public static boolean arrived(ServerLevel world, UUID id) { return Data.of(world).arrived.contains(id); }
    static void arrive(ServerLevel world, UUID id) { Data d = Data.of(world); if (d.arrived.add(id)) d.setDirty(); }

    /**
     * Every place in the first town marked {@code @marker} in its buildings' drawings, in the world: where a later scene puts
     * somebody or something (docs/agents/new-world.md lists them). Empty in a world without the town.
     */
    public static List<BlockPos> marked(ServerLevel world, String marker) {
        List<BlockPos> out = new ArrayList<>();
        TownPlan plan = plan(world);
        if (plan == null) return out;
        for (TownPlan.Lot lot : plan.lots()) {
            if (lot.design() == null) continue;
            String drawing = "town/" + lot.design().id();
            if (!Blueprint.exists(drawing)) continue;
            for (BlockPos at : Blueprint.load(drawing).markerOffsets(marker)) out.add(plan.origin(lot).offset(at.rotate(plan.turn(lot))));
        }
        Downstairs.Rooms below = Downstairs.under(plan);
        if (below != null) for (BlockPos at : Blueprint.load(Downstairs.DRAWING).markerOffsets(marker)) out.add(below.cell(at.getX(), at.getY(), at.getZ()));
        Barn.Spot barn = barn(world);
        if (barn != null) out.addAll(barn.marked(marker));
        PictureHouse.Spot house = PictureHouse.spot(plan);
        if (house != null) out.addAll(house.marked(marker, Data.of(world).fallen));
        return out;
    }

    // ------------------------------------------------------------------
    // Choosing it
    // ------------------------------------------------------------------

    private static @Nullable CompletableFuture<Found> searching;
    private static volatile boolean stopping;
    private static boolean gaveUp;
    private static final Set<ChunkPos> SPOILT = new HashSet<>();

    /** What a search came back with. */
    record Found(ChunkPos chunk, TownPlan plan, Barn.@Nullable Spot barn) {}

    /** Whether {@code world} is to have a first town and hasn't chosen it: nobody has been here before, and it makes towns. */
    static boolean wanted(ServerLevel world) {
        MinecraftServer server = world.getServer();
        return !gaveUp && Data.of(world).plan == null && TurningData.get(server).home == null && !NewWorldData.get(server).any()
                && server.getWorldData().worldGenOptions().generateStructures();
    }

    /**
     * Gets on with choosing the first town of {@code world}, if it is to have one; asked every tick while players are on
     * their way. True once there is nothing to wait for: it is chosen, or there won't be one.
     */
    public static boolean ready(ServerLevel world) {
        if (searching == null) {
            if (!wanted(world)) return true;
            Search search = Search.of(world, Set.copyOf(SPOILT));
            if (search == null) { gaveUp = true; return true; }
            stopping = false;
            long began = Util.getMillis();
            searching = CompletableFuture.supplyAsync(() -> search.run(() -> stopping || Util.getMillis() - began > LONGEST * 1000L), Util.backgroundExecutor());
        }
        if (!searching.isDone()) return false;
        Found found = null;
        try { found = searching.join(); }
        catch (RuntimeException e) { HeroesEvolved.LOGGER.error("Choosing the first town failed; everyone lands by the old rule", e); }
        searching = null;
        if (found == null) { gaveUp = true; HeroesEvolved.LOGGER.warn("No place for a first town near the middle of the new world"); return true; }
        if (!chosen(world, found)) { SPOILT.add(found.chunk); return false; }
        return true;
    }

    /**
     * Settles on {@code found}, and finds the story's Noonday while nothing of this world is being made yet: the wall round it asks
     * where it is in the very next tick, and then the answer waited behind all the land everyone comes down on (36 seconds in which the
     * server stood still, and everyone on it was timed out).
     */
    static boolean chosen(ServerLevel world, Found found) {
        if (!settle(world, found)) return false;
        Noonday.look(world.getServer());
        return true;
    }

    /** As {@link #ready}, for somebody coming down this moment: waits for the choice, but not for ever. */
    public static void await(ServerLevel world) {
        long until = Util.getMillis() + HOLD_UP * 1000L;
        while (!ready(world)) {
            long left = until - Util.getMillis();
            if (left <= 0 && !stopping && searching != null) {
                stopping = true;   // a town with everything but the barn's field, if it has found one
                until += HAND_OVER * 1000L;
                continue;
            }
            if (left <= 0) {
                HeroesEvolved.LOGGER.warn("The first town isn't chosen yet and somebody is coming down: they land by the old rule");
                stop();
                gaveUp = true;
                return;
            }
            CompletableFuture<Found> now = searching;
            if (now == null) continue;
            try { now.get(left, TimeUnit.MILLISECONDS); }
            catch (InterruptedException e) { Thread.currentThread().interrupt(); return; }
            catch (TimeoutException | java.util.concurrent.ExecutionException e) { /* said above, or by ready() */ }
        }
    }

    private static void stop() {
        stopping = true;
        searching = null;
        gaveUp = false;
        SPOILT.clear();
    }

    /** Keeps {@code found} as the first town for good; false if its ground turns out to have been made already. */
    static boolean settle(ServerLevel world, Found found) { return settle(world, found, false); }
    /** The same; {@code again} (tests): though it has been made, as the first town it was before. */
    static boolean settle(ServerLevel world, Found found, boolean again) {
        Data d = Data.of(world);
        d.chunk = found.chunk;
        d.plan = found.plan;
        d.barn = found.barn;
        d.barnUp = d.found = d.shopOpen = d.yard = d.house = d.fallen = false;
        publish(world, d);
        // Its start is made now, so nothing can come to this chunk before the plan does.
        Structure town = world.registryAccess().registryOrThrow(Registries.STRUCTURE).get(TownStructure.TOWN);
        StructureStart start = world.getChunk(found.chunk.x, found.chunk.z, ChunkStatus.STRUCTURE_STARTS).getStartForStructure(town);
        TownPlan made = start == null || !start.isValid() ? null : TownGround.plan(start);
        if (made == null || !made.save().equals(found.plan.save()) || !again && made(world, start.getBoundingBox())) {
            d.chunk = null; d.plan = null; d.barn = null;
            publish(world, d);
            return false;
        }
        d.setDirty();
        Dungeons.reseal(world.getServer());
        TurningData turning = TurningData.get(world.getServer());
        turning.home = turning.hint = Observatory.in(found.plan);
        turning.setDirty();
        TownAhead.tellAll(world.getServer());
        HeroesEvolved.LOGGER.info("The first town is at {}", bell(world).toShortString());
        return true;
    }

    /** Whether any ground under {@code box} was made before the town was thought of. */
    private static boolean made(ServerLevel world, BoundingBox box) {
        List<CompletableFuture<Boolean>> asked = new ArrayList<>();
        for (int x = box.minX() >> 4; x <= box.maxX() >> 4; x++) for (int z = box.minZ() >> 4; z <= box.maxZ() >> 4; z++) {
            if (world.hasChunk(x, z)) return true;
            CollectFields status = new CollectFields(new FieldSelector(StringTag.TYPE, "Status"));
            asked.add(world.getChunkSource().chunkScanner().scanChunk(new ChunkPos(x, z), status).thenApply(v ->
                    status.getResult() instanceof CompoundTag t && t.contains("Status") && ChunkStatus.byName(t.getString("Status")).isOrAfter(ChunkStatus.NOISE)));
        }
        for (CompletableFuture<Boolean> f : asked) try { if (f.join()) return true; } catch (RuntimeException e) { return true; }
        return false;
    }

    /** Forgets the choice (tests): what the world has made stays. */
    static void forget(ServerLevel world) {
        stop();
        Data d = Data.of(world);
        d.chunk = null; d.plan = null; d.barn = null; d.barnUp = d.found = d.shopOpen = d.yard = d.house = d.fallen = false; d.arrived.clear();
        d.setDirty();
        publish(world, d);
        Dungeons.reseal(world.getServer());
    }

    /** Everything the choice asks about a world, none of which makes any of it: safe from any thread. */
    record Search(TownStructure.Ground ground, ChunkGeneratorStructureState state, RandomSpreadStructurePlacement spread, Predicate<Holder<Biome>> biomes,
                  int sea, Set<ChunkPos> spoilt) {
        static @Nullable Search of(ServerLevel world, Set<ChunkPos> spoilt) {
            Holder<Structure> town = world.registryAccess().registryOrThrow(Registries.STRUCTURE).getHolder(TownStructure.TOWN).orElse(null);
            if (town == null) return null;
            var chunks = world.getChunkSource();
            for (var placement : chunks.getGeneratorState().getPlacementsForStructure(town))
                if (placement instanceof RandomSpreadStructurePlacement spread)
                    return new Search(new TownStructure.Ground(chunks.getGenerator(), chunks.randomState(), world), chunks.getGeneratorState(), spread,
                            town.value().biomes()::contains, chunks.getGenerator().getSeaLevel(), spoilt);
            return null;
        }

        /** The places a town could start, nearest the middle of the world first. */
        List<ChunkPos> places() {
            List<ChunkPos> out = new ArrayList<>();
            for (int x = -RINGS; x <= RINGS; x++) for (int z = -RINGS; z <= RINGS; z++) {
                ChunkPos c = spread.getPotentialStructureChunk(state.getLevelSeed(), x * spread.spacing(), z * spread.spacing());
                if (!spoilt.contains(c) && spread.isStructureChunk(state, c.x, c.z)) out.add(c);
            }
            out.sort(Comparator.comparingLong(c -> (long) c.x * c.x + (long) c.z * c.z));
            return out;
        }

        /** The nearest place with everything, the barn's field and room to land included; failing that, the nearest that has the town. */
        @Nullable Found run(BooleanSupplier enough) {
            Found spare = null;
            for (ChunkPos c : places()) {
                if (enough.getAsBoolean()) break;
                Found f = at(c);
                if (f == null) continue;
                if (f.barn != null && landing(f.plan)) return f;
                if (spare == null || spare.barn == null && f.barn != null) spare = f;
            }
            return spare;
        }

        /** The first town as it would stand at {@code c}, or null where the land hasn't room for all of it. */
        @Nullable Found at(ChunkPos c) {
            int x = c.getMiddleBlockX(), z = c.getMiddleBlockZ();
            boolean guess = ground.guesses();
            if (!biomes.test(ground.biome(x, guess ? ground.rough(x, z) : ground.height(x, z), z))) return null;
            TownPlan.Land rough = TownStructure.land(sea, 2, guess ? ground::rough : ground::height), real = TownStructure.land(sea, 3, ground::height);
            RandomSource random = RandomSource.create(state.getLevelSeed() ^ Mth.getSeed(c.x, 7, c.z));
            Found spare = null;
            for (int i = 0, asked = 0; i < GUESSES && asked < PLANS; i++) {
                int cx = x + random.nextInt(25) - 12, cz = z + random.nextInt(25) - 12;   // a town must stay within eight chunks of here
                long seed = random.nextLong();
                if (guess && TownPlan.draw(cx, cz, rough, 2, RandomSource.create(seed), true) == null) continue;
                asked++;
                TownPlan plan = TownPlan.draw(cx, cz, real, 0, RandomSource.create(seed), true);
                // The world asks this too, of the height it starts at.
                if (plan == null || !biomes.test(ground.biome(x, plan.lots().getFirst().ground(), z))) continue;
                Barn.Spot barn = Barn.spot(plan, ground, sea);
                if (barn != null) return new Found(c, plan, barn);
                if (spare == null) spare = new Found(c, plan, null);
            }
            return spare;
        }

        /** Whether there is land on most sides of it to come down on. */
        private boolean landing(TownPlan plan) {
            BlockPos bell = plan.bell();
            int land = 0, sides = 12;
            for (int i = 0; i < sides; i++) {
                double a = Math.PI * 2 * i / sides, d = (NewWorldGeometry.TOWN_LEAST + NewWorldGeometry.TOWN_MOST) / 2.0;
                if (dry(ground, bell.getX() + (int) (Math.cos(a) * d), bell.getZ() + (int) (Math.sin(a) * d), sea)) land++;
            }
            return land * 2 >= sides;
        }
    }

    /** Whether {@code x, z} is dry land, by the shape of the terrain and its biome. */
    static boolean dry(TownStructure.Ground ground, int x, int z, int sea) {
        int y = ground.guesses() ? ground.rough(x, z) : ground.height(x, z);
        if (y <= sea + 1) return false;
        Holder<Biome> b = ground.biome(x, y, z);
        return !b.is(BiomeTags.IS_OCEAN) && !b.is(BiomeTags.IS_RIVER) && !b.is(BiomeTags.IS_BEACH);
    }
}

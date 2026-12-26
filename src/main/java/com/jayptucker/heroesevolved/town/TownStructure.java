package com.jayptucker.heroesevolved.town;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.mojang.serialization.MapCodec;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/**
 * The new world's towns as a structure (docs/agents/new-world.md, "Towns"): plans one for where it starts
 * ({@link TownPlan}), then lays the ground and its streets ({@link TownGround}), the buildings, and what stands on the
 * sidewalks. The buildings are plain template pieces, as a village's houses are, so everything that asks a village about
 * its houses ({@code village/Projects}) gets the same answers from a town.
 */
public final class TownStructure extends Structure {
    public static final MapCodec<TownStructure> CODEC = simpleCodec(TownStructure::new);
    public static final ResourceKey<Structure> TOWN = ResourceKey.create(Registries.STRUCTURE, ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "town"));

    private static final DeferredRegister<StructureType<?>> TYPES = DeferredRegister.create(Registries.STRUCTURE_TYPE, HeroesEvolved.MOD_ID);
    private static final DeferredRegister<StructurePieceType> PIECES = DeferredRegister.create(Registries.STRUCTURE_PIECE, HeroesEvolved.MOD_ID);
    private static final DeferredHolder<StructureType<?>, StructureType<TownStructure>> TYPE = TYPES.register("town", () -> () -> CODEC);
    static final DeferredHolder<StructurePieceType, StructurePieceType.ContextlessType> GROUND = PIECES.register("town_ground", () -> TownGround::new);

    /** Towns are tried this many times round where they'd start, up to this far aside (they must stay within eight chunks of it). */
    private static final int TRIES = 6, ASIDE = 12;

    public static void register(IEventBus bus) { TYPES.register(bus); PIECES.register(bus); }

    private TownStructure(StructureSettings settings) { super(settings); }

    /** The plan of the town generated round {@code at}, with the lanes it has laid since, or null where there is none. */
    public static @Nullable TownPlan planAt(ServerLevel level, BlockPos at) {
        Structure town = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(TOWN);
        if (town == null) return null;
        StructureStart start = level.structureManager().getStructureAt(at, town);
        TownPlan built = start.isValid() ? TownGround.plan(start) : null;
        return built == null ? null : TownLanes.now(level, built);
    }

    /**
     * Whether a pool of lava dug from {@code corner}, the first block of the chunk being planted, could reach a town or the first
     * town's barn. The pools are dug before a town is laid, and a chunk planted after its neighbor digs up to fifteen blocks
     * into what stands there already, so none is dug where one could reach ({@code NewWorldGen.clearOfTowns}).
     */
    public static boolean lakeReaches(WorldGenLevel level, ChunkGenerator generator, BlockPos corner) {
        if (FirstTown.barnBy(generator, corner)) return true;
        Structure town = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(TOWN);
        if (town == null) return false;
        int x = corner.getX() >> 4, z = corner.getZ() >> 4;
        for (int dx = 0; dx <= 1; dx++) for (int dz = 0; dz <= 1; dz++)
            if (!level.getChunk(x + dx, z + dz, ChunkStatus.STRUCTURE_REFERENCES).getReferencesForStructure(town).isEmpty()) return true;
        return false;
    }

    @Override public StructureType<?> type() { return TYPE.get(); }

    @Override protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        ChunkPos chunk = context.chunkPos();
        int x = chunk.getMiddleBlockX(), z = chunk.getMiddleBlockZ();
        // The first town was planned before anyone came down here (FirstTown): it stands where it was put.
        TownPlan first = FirstTown.pinned(context.chunkGenerator(), chunk);
        if (first != null) return Optional.of(new GenerationStub(new BlockPos(x, first.lots().getFirst().ground(), z), pieces -> build(first, context, pieces)));
        if (com.jayptucker.heroesevolved.builds.BuildGround.taken(chunk)) return Optional.empty();
        Ground ground = new Ground(context.chunkGenerator(), context.randomState(), context.heightAccessor());
        int sea = context.chunkGenerator().getSeaLevel();
        // Asking the generator how high its land is costs over a millisecond a column, so every place is tried on a guess
        // at the land first ({@link #rough}): a search for the nearest town asks about dozens of places without one.
        boolean guess = ground.guesses();
        // Asked of the biome first: it is far cheaper than a plan.
        int middle = guess ? ground.rough(x, z) : ground.height(x, z);
        if (!context.validBiome().test(context.biomeSource().getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(middle), QuartPos.fromBlock(z),
                context.randomState().sampler()))) return Optional.empty();
        for (int turn = 0, asked = 0; turn < TRIES && asked < 2; turn++) {
            int cx = x + context.random().nextInt(2 * ASIDE + 1) - ASIDE, cz = z + context.random().nextInt(2 * ASIDE + 1) - ASIDE;
            long seed = context.random().nextLong();
            if (guess && TownPlan.draw(cx, cz, land(sea, 2, ground::rough), 2, RandomSource.create(seed)) == null) continue;
            asked++;
            TownPlan plan = TownPlan.draw(cx, cz, land(sea, 3, ground::height), RandomSource.create(seed));
            if (plan == null || FirstTown.barnMeets(context.chunkGenerator(), TownGround.over(plan))) continue;
            return Optional.of(new GenerationStub(new BlockPos(x, plan.lots().getFirst().ground(), z), pieces -> build(plan, context, pieces)));
        }
        return Optional.empty();
    }

    /** {@code heights} as a plan asks for them: once for each square of {@code 2^bits} blocks (it looks at the same places many times), and water under {@code sea}. */
    static TownPlan.Land land(int sea, int bits, TownPlan.Land heights) {
        Long2IntOpenHashMap seen = new Long2IntOpenHashMap();
        return (wx, wz) -> seen.computeIfAbsent(ChunkPos.asLong(wx >> bits, wz >> bits), k -> {
            int half = 1 << bits - 1, h = heights.at((wx >> bits << bits) + half, (wz >> bits << bits) + half);
            return h < sea ? TownPlan.Land.WATER : h;
        });
    }

    /** A world's land as its generator will make it, asked without making any of it (from any thread). */
    record Ground(ChunkGenerator generator, RandomState random, LevelHeightAccessor heights) {
        /** Whether it can be guessed at from the shape of its terrain ({@link #rough}): not on a superflat. */
        boolean guesses() { return generator instanceof NoiseBasedChunkGenerator; }

        /** About how high the land is, from the shape of the terrain alone, without its small noise or its caves. */
        int rough(int x, int z) {
            var density = random.router().initialDensityWithoutJaggedness();
            int low = heights.getMinBuildHeight(), high = heights.getMaxBuildHeight();
            while (high - low > 1) {
                int y = (low + high) >> 1;
                // The game takes this much off before it adds its noise (NoiseRouterData), so this is where the noise is even.
                if (density.compute(new DensityFunction.SinglePointContext(x, y, z)) > -0.703125) low = y; else high = y;
            }
            return high + 2;   // the noise lifts the land about this much on the whole
        }

        int height(int x, int z) { return generator.getFirstFreeHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, heights, random); }

        Holder<Biome> biome(int x, int y, int z) {
            return generator.getBiomeSource().getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(y), QuartPos.fromBlock(z), random.sampler());
        }
    }

    private static void build(TownPlan plan, GenerationContext context, StructurePiecesBuilder pieces) {
        TownGround.shelves(plan).forEach(pieces::addPiece);
        pieces.addPiece(TownGround.land(plan));
        for (TownPlan.Lot lot : plan.lots()) {
            if (lot.design() == null) continue;
            StructurePoolElement template = StructurePoolElement.single(HeroesEvolved.MOD_ID + ":town/" + lot.design().id()).apply(StructureTemplatePool.Projection.RIGID);
            Rotation turn = plan.turn(lot);
            BlockPos at = plan.origin(lot);
            pieces.addPiece(new PoolElementStructurePiece(context.structureTemplateManager(), template, at, 1, turn,
                    template.getBoundingBox(context.structureTemplateManager(), at, turn), LiquidSettings.IGNORE_WATERLOGGING));
        }
        TownGround below = TownGround.below(plan);
        if (below != null) pieces.addPiece(below);
        pieces.addPiece(TownGround.furniture(plan));
    }
}

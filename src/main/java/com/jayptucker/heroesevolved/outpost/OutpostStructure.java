package com.jayptucker.heroesevolved.outpost;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * A place of the Bureau of Meridian Survey in the new world (docs/meridian.md): one template on ground levelled and banked
 * for it ({@link OutpostGround}). Its JSON says which drawings it may be ({@code tools/generate-outposts.py} makes them),
 * which of their layers lies level with the land, whether it looks for the highest ground nearby (a relay station) or the
 * most level (Noonday), and how uneven the land may be.
 */
public final class OutpostStructure extends Structure {
    public static final MapCodec<OutpostStructure> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(settingsCodec(i),
            ResourceLocation.CODEC.listOf(1, 16).fieldOf("templates").forGetter(s -> s.templates),
            Codec.intRange(0, 64).fieldOf("ground_layer").forGetter(s -> s.ground),
            Codec.BOOL.optionalFieldOf("high_ground", false).forGetter(s -> s.high),
            Codec.intRange(0, 64).fieldOf("uneven").forGetter(s -> s.uneven)).apply(i, OutpostStructure::new));

    public static final ResourceKey<Structure> NOONDAY = key("noonday"), RELAY = key("relay_station");
    /** What the map in a relay station leads to. */
    public static final TagKey<Structure> REPORTS_TO = TagKey.create(Registries.STRUCTURE, NOONDAY.location());

    private static final DeferredRegister<StructureType<?>> TYPES = DeferredRegister.create(Registries.STRUCTURE_TYPE, HeroesEvolved.MOD_ID);
    private static final DeferredRegister<StructurePieceType> PIECES = DeferredRegister.create(Registries.STRUCTURE_PIECE, HeroesEvolved.MOD_ID);
    private static final DeferredHolder<StructureType<?>, StructureType<OutpostStructure>> TYPE = TYPES.register("outpost", () -> () -> CODEC);
    static final DeferredHolder<StructurePieceType, StructurePieceType.ContextlessType> GROUND = PIECES.register("outpost_ground", () -> OutpostGround::new);

    /** How many places round where it starts it looks at, and how far aside. */
    private static final int TRIES = 7, ASIDE = 28;

    private final List<ResourceLocation> templates;
    private final int ground, uneven;
    private final boolean high;

    private OutpostStructure(StructureSettings settings, List<ResourceLocation> templates, int ground, boolean high, int uneven) {
        super(settings);
        this.templates = templates;
        this.ground = ground;
        this.high = high;
        this.uneven = uneven;
    }

    private static ResourceKey<Structure> key(String path) {
        return ResourceKey.create(Registries.STRUCTURE, ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, path));
    }

    public static void register(IEventBus bus) { TYPES.register(bus); PIECES.register(bus); }

    @Override public StructureType<?> type() { return TYPE.get(); }

    /** The lowest corner of a footprint, and which way it is turned. */
    private record Spot(int x, int z, int wide, int deep) {}

    @Override protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        if (com.jayptucker.heroesevolved.builds.BuildGround.taken(context.chunkPos())) return Optional.empty();
        int x = context.chunkPos().getMiddleBlockX(), z = context.chunkPos().getMiddleBlockZ(), sea = context.chunkGenerator().getSeaLevel();
        // The real height of the land costs over a millisecond a column, so places are weighed by a guess at it (as town/TownStructure).
        boolean guess = context.chunkGenerator() instanceof NoiseBasedChunkGenerator;
        int middle = land(context, x, z, guess);
        if (!context.validBiome().test(context.biomeSource().getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(middle), QuartPos.fromBlock(z),
                context.randomState().sampler()))) return Optional.empty();
        // The set has just drawn this same first number to choose between a relay station and Noonday: a new one, or two in three are alike.
        context.random().nextInt();
        ResourceLocation id = templates.get(context.random().nextInt(templates.size()));
        Rotation turn = Rotation.getRandom(context.random());
        Vec3i size = context.structureTemplateManager().getOrCreate(id).getSize(turn);
        Spot best = null;
        int score = Integer.MIN_VALUE;
        for (int i = 0; i < TRIES; i++) {
            int cx = x + context.random().nextInt(2 * ASIDE + 1) - ASIDE, cz = z + context.random().nextInt(2 * ASIDE + 1) - ASIDE;
            Spot spot = new Spot(cx - size.getX() / 2, cz - size.getZ() / 2, size.getX(), size.getZ());
            if (com.jayptucker.heroesevolved.town.FirstTown.barnMeets(context.chunkGenerator(), new BoundingBox(spot.x, 0, spot.z, spot.x + spot.wide - 1, 0, spot.z + spot.deep - 1))) continue;
            int[] h = heights(context, spot, 2, guess);
            int spread = h[h.length - 1] - h[0];
            if (h[0] < sea || spread > uneven + 3) continue;
            int s = high ? 2 * h[h.length / 2] - spread : -spread;
            if (s > score) { score = s; best = spot; }
        }
        if (best == null) return Optional.empty();
        int[] h = corners(context, best);
        if (h[0] < sea || h[h.length - 1] - h[0] > uneven) return Optional.empty();
        // Free height is the air over the land; the drawing's ground layer takes the land's own top block's place.
        int top = h[h.length / 2] - 1;
        if (top - ground < context.heightAccessor().getMinBuildHeight() + 1) return Optional.empty();
        Spot spot = best;
        return Optional.of(new GenerationStub(new BlockPos(x, top, z), pieces -> {
            BoundingBox lot = new BoundingBox(spot.x, top, spot.z, spot.x + spot.wide - 1, top, spot.z + spot.deep - 1);
            BlockPos at = origin(context.structureTemplateManager().getOrCreate(id), lot, turn).below(ground);
            StructurePoolElement element = StructurePoolElement.single(id.toString()).apply(StructureTemplatePool.Projection.RIGID);
            pieces.addPiece(new OutpostGround(id, lot, at, turn));
            pieces.addPiece(new PoolElementStructurePiece(context.structureTemplateManager(), element, at, ground + 1, turn,
                    element.getBoundingBox(context.structureTemplateManager(), at, turn), LiquidSettings.IGNORE_WATERLOGGING));
        }));
    }

    /** Where a template turned {@code turn} is placed from for it to fill {@code lot}. */
    static BlockPos origin(StructureTemplate template, BoundingBox lot, Rotation turn) {
        return template.getZeroPositionWithTransform(new BlockPos(lot.minX(), lot.minY(), lot.minZ()), Mirror.NONE, turn);
    }

    /** The land's heights at {@code n} by {@code n} places over {@code spot}, lowest first. */
    private static int[] heights(GenerationContext context, Spot spot, int n, boolean guess) {
        int[] out = new int[n * n];
        for (int i = 0; i < n; i++) for (int j = 0; j < n; j++)
            out[i * n + j] = land(context, spot.x + (spot.wide - 1) * i / (n - 1), spot.z + (spot.deep - 1) * j / (n - 1), guess);
        Arrays.sort(out);
        return out;
    }

    /** Its real heights in the middle and at the corners, lowest first: five columns, since each costs over a millisecond. */
    private static int[] corners(GenerationContext context, Spot spot) {
        int[] c = heights(context, spot, 2, false), out = Arrays.copyOf(c, 5);
        out[4] = land(context, spot.x + spot.wide / 2, spot.z + spot.deep / 2, false);
        Arrays.sort(out);
        return out;
    }

    private static int land(GenerationContext context, int x, int z, boolean guess) {
        if (!guess) return context.chunkGenerator().getFirstFreeHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, context.heightAccessor(), context.randomState());
        var density = context.randomState().router().initialDensityWithoutJaggedness();
        int low = context.heightAccessor().getMinBuildHeight(), high = context.heightAccessor().getMaxBuildHeight();
        while (high - low > 1) {
            int y = (low + high) >> 1;
            if (density.compute(new DensityFunction.SinglePointContext(x, y, z)) > -0.703125) low = y; else high = y;
        }
        return high + 2;
    }

    /** One of the Bureau's places as it stands: where its drawing starts and which way it is turned. */
    public record Site(BlockPos origin, Rotation turn) {
        /** A cell of the drawing ({@code tools/generate-outposts.py}), in the world. */
        public BlockPos cell(int x, int y, int z) { return origin.offset(new BlockPos(x, y, z).rotate(turn)); }
        /** A point of the drawing (its cells' middles are at .5), in the world. */
        public net.minecraft.world.phys.Vec3 point(double x, double y, double z) {
            double dx = x - .5, dz = z - .5;
            double[] r = switch (turn) { case NONE -> new double[] {dx, dz}; case CLOCKWISE_90 -> new double[] {-dz, dx}; case CLOCKWISE_180 -> new double[] {-dx, -dz}; case COUNTERCLOCKWISE_90 -> new double[] {dz, -dx}; };
            return new net.minecraft.world.phys.Vec3(origin.getX() + .5 + r[0], origin.getY() + y, origin.getZ() + .5 + r[1]);
        }
        /** Where {@code at} is on the drawing: x and z, as {@link #point} takes them. */
        public double[] local(net.minecraft.world.phys.Vec3 at) {
            double wx = at.x - origin.getX() - .5, wz = at.z - origin.getZ() - .5;
            double[] r = switch (turn) { case NONE -> new double[] {wx, wz}; case CLOCKWISE_90 -> new double[] {wz, -wx}; case CLOCKWISE_180 -> new double[] {-wx, -wz}; case COUNTERCLOCKWISE_90 -> new double[] {-wz, wx}; };
            return new double[] {r[0] + .5, r[1] + .5};
        }
    }

    /** What stands at {@code start}, one of these. */
    public static @Nullable Site site(net.minecraft.world.level.levelgen.structure.StructureStart start) {
        for (var piece : start.getPieces()) if (piece instanceof PoolElementStructurePiece p) return new Site(p.getPosition(), p.getRotation());
        return null;
    }

    /** Whichever of the Bureau's places {@code at} is in, or null. */
    public static @Nullable Site at(net.minecraft.server.level.ServerLevel level, BlockPos at, ResourceKey<Structure> which) {
        Structure structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(which);
        if (structure == null) return null;
        var start = level.structureManager().getStructureAt(at, structure);
        return start.isValid() ? site(start) : null;
    }

    /** Where the nearest {@code which} is to {@code near}, by the level's own generation, or null. */
    public static @Nullable BlockPos nearest(net.minecraft.server.level.ServerLevel level, ResourceKey<Structure> which, BlockPos near) {
        var holder = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getHolder(which).orElse(null);
        if (holder == null) return null;
        var found = level.getChunkSource().getGenerator().findNearestMapStructure(level, net.minecraft.core.HolderSet.direct(holder), near, 60, false);
        return found == null ? null : found.getFirst();
    }
}

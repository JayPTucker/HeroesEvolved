package com.jayptucker.heroesevolved.newworld;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.town.FirstTown;
import com.jayptucker.heroesevolved.town.TownStructure;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Predicate;

/**
 * Where someone comes down in the new world (docs/the-new-world.md, "Landfall"): on land, close round the first town, each on
 * their own side of it, or in a world without one a kilometre or two from whoever came down before them; and on open, level ground if there is any, for
 * the volume's title is read off it ({@link VolumeGeometry}). Asked of the world's generator (its biomes and
 * its height), never of chunks, so nothing is generated until the chosen spot is.
 */
public final class LandingSpots {
    /** The biomes too full of trees, bushes or water to read a title off: Minecraft's by their kind, a terrain mod's by name where its own lists don't say. */
    private static final TagKey<Biome> CLOSED = TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "closed_ground"));

    private LandingSpots() {}

    /** A spot to come down on in {@code world}, the ground's height at it as its y (the generator's, before trees). */
    public static BlockPos pick(ServerLevel world, List<BlockPos> taken, RandomSource random) {
        Best best = new Best(world, null);
        for (int i = 0; i < NewWorldGeometry.LOOKS && !best.found; i++) {
            double tried = i / (double) NewWorldGeometry.LOOKS;
            BlockPos at = candidate(taken, random, 1 + (int) (3 * tried));
            double nearest = nearest(taken, at);
            if (!taken.isEmpty() && nearest < NewWorldGeometry.NEVER_NEARER) continue;
            boolean apart = taken.isEmpty() || nearest >= NewWorldGeometry.APART_LEAST && nearest <= NewWorldGeometry.APART_MOST + 200;
            best.weigh(at.getX(), at.getZ(), apart, taken.isEmpty() ? 0 : Math.abs(nearest - (NewWorldGeometry.APART_LEAST + NewWorldGeometry.APART_MOST) / 2.0), i);
        }
        if (best.at != null) return best.at;
        // Nothing far enough from everyone: straight out from the farthest.
        BlockPos from = taken.isEmpty() ? BlockPos.ZERO : taken.get(taken.size() - 1);
        int x = from.getX() + NewWorldGeometry.APART_LEAST + 300, z = from.getZ();
        return new BlockPos(x, height(world, x, z), z);
    }

    /**
     * A spot to come down on close round the first town, whose bell is at {@code bell}: clear of its houses, in the widest gap
     * between those already down as the bell sees them, and still apart from each.
     */
    public static BlockPos round(ServerLevel world, BlockPos bell, List<BlockPos> taken, RandomSource random) {
        return round(world, bell, at -> FirstTown.near(world, at, NewWorldGeometry.TOWN_CLEAR), taken, random);
    }
    /** The same, for a town that is {@code by} the columns it says it is. */
    public static BlockPos round(ServerLevel world, BlockPos bell, Predicate<BlockPos> by, List<BlockPos> taken, RandomSource random) {
        int least = NewWorldGeometry.TOWN_LEAST, most = NewWorldGeometry.TOWN_MOST;
        // Those who came down farther off (by an older rule) are on nobody's side of it.
        double[] gap = gap(bell, taken.stream().filter(p -> flat(p, bell) <= most * 2).toList());
        Best best = new Best(world, bell);
        for (int i = 0; i < NewWorldGeometry.LOOKS && !best.found; i++) {
            // The middle of the gap first, then more and more of it, then anywhere; and further out once that hasn't done.
            double tried = i / (double) NewWorldGeometry.LOOKS, a = tried < .75 ? gap[0] + gap[1] * (random.nextDouble() - .5) * (.3 + tried) : random.nextDouble() * Math.PI * 2;
            double d = least + random.nextDouble() * (most - least) * (tried < .6 ? 1 : 1 + 3 * (tried - .6));
            BlockPos at = new BlockPos(bell.getX() + (int) Math.round(Math.cos(a) * d), 0, bell.getZ() + (int) Math.round(Math.sin(a) * d));
            double nearest = nearest(taken, at);
            if (nearest >= NewWorldGeometry.TOWN_NEVER_NEARER && !by.test(at)) best.weigh(at.getX(), at.getZ(), nearest >= NewWorldGeometry.TOWN_APART, Math.max(0, d - most), i);
        }
        // So many are down round it that there is no room by it at all: by the old rule.
        return best.at != null ? best.at : pick(world, taken, random);
    }

    /** The best spot of a search so far, and whether it is all that is asked of one. */
    private static final class Best {
        private final ServerLevel world;
        /** The bell of the town they come down round, or null. */
        private final @Nullable BlockPos bell;
        private double score = Double.NEGATIVE_INFINITY;
        BlockPos at;
        boolean found;

        Best(ServerLevel world, @Nullable BlockPos bell) { this.world = world; this.bell = bell; }

        /** Weighs a column: {@code apart}, far enough from the others; {@code off}, how far from where it would best be; {@code look}, how many were looked at before it. */
        void weigh(int x, int z, boolean apart, double off, int look) {
            // Its height is dear to ask (over a millisecond), its biome cheap: most columns only have their biome looked at.
            if (look % NewWorldGeometry.LOOKS_EACH != 0 && !promising(world, x, z)) return;
            int y = height(world, x, z);
            boolean land = land(world, x, y, z), clear = land && !places(world, x, z, bell), open = land && open(world, x, y, z);
            // The best seen: land first, then clear of the world's own places, then far enough from the others and not too far, then open ground.
            double worth = (land ? 10000 : 0) + (clear ? 5000 : 0) + (land && apart ? 2000 : 0) + (open ? 300 : 0) - off;
            found = land && apart && clear && open;
            if (!found && worth <= score) return;
            score = worth;
            at = new BlockPos(x, y, z);
        }
    }

    /** Whether the country here is dry and open by its biome alone, asked high up, where no cave has a biome of its own. */
    private static boolean promising(ServerLevel world, int x, int z) {
        Holder<Biome> biome = biome(world, x, world.getMaxBuildHeight() - 1, z);
        return !wet(biome) && !biome.is(CLOSED);
    }

    /** The middle of the widest gap between {@code taken} as seen from {@code bell}, and how wide it is, in radians. */
    private static double[] gap(BlockPos bell, List<BlockPos> taken) {
        if (taken.isEmpty()) return new double[] {0, Math.PI * 2};
        double[] at = taken.stream().mapToDouble(p -> Math.atan2(p.getZ() - bell.getZ(), p.getX() - bell.getX())).sorted().toArray();
        double middle = 0, widest = 0;
        for (int i = 0; i < at.length; i++) {
            double next = i + 1 < at.length ? at[i + 1] : at[0] + Math.PI * 2;
            if (next - at[i] > widest) { widest = next - at[i]; middle = (next + at[i]) / 2; }
        }
        return new double[] {middle, widest};
    }

    /** Open country, level for a good few blocks round: by its biome no wood stands on it and no snow lies, and it doesn't fall away. */
    public static boolean open(ServerLevel world, int x, int y, int z) {
        Holder<Biome> biome = biome(world, x, y, z);
        if (biome.is(CLOSED) || biome.value().coldEnoughToSnow(new BlockPos(x, y, z))) return false;
        for (int[] way : new int[][]{{10, 0}, {-10, 0}, {0, 10}, {0, -10}})
            if (Math.abs(height(world, x + way[0], z + way[1]) - y) > 3) return false;
        return true;
    }

    /** Whether a town, a relay station or a Noonday may stand near: whoever fell on one would take its roof, or its mast, with them. */
    static boolean places(ServerLevel world, int x, int z) { return places(world, x, z, 0, null); }
    /** The same for something that takes up {@code more} chunks further each way than a person does ({@code builds/BuildGround}). Any thread may ask. */
    public static boolean places(ServerLevel world, int x, int z, int more) { return places(world, x, z, more, null); }
    /** The same as for a person, but for the town whose bell is at {@code but} (if any): its houses are asked after one by one ({@link #round}). */
    static boolean places(ServerLevel world, int x, int z, @Nullable BlockPos but) { return places(world, x, z, 0, but); }

    private static boolean places(ServerLevel world, int x, int z, int more, @Nullable BlockPos but) {
        var state = world.getChunkSource().getGeneratorState();
        for (Holder<StructureSet> set : world.registryAccess().registryOrThrow(Registries.STRUCTURE_SET).getTagOrEmpty(NewWorld.ONLY_HERE)) {
            var places = set.value().structures();
            boolean towns = places.stream().anyMatch(e -> e.structure().value() instanceof TownStructure);
            int clear = (towns ? NewWorldGeometry.CLEAR_OF_TOWNS : NewWorldGeometry.CLEAR_OF_OUTPOSTS) + more;
            for (int cx = (x >> 4) - clear; cx <= (x >> 4) + clear; cx++) for (int cz = (z >> 4) - clear; cz <= (z >> 4) + clear; cz++) {
                if (towns && but != null && Math.abs(cx - (but.getX() >> 4)) <= 3 && Math.abs(cz - (but.getZ() >> 4)) <= 3) continue;
                if (!set.value().placement().isStructureChunk(state, cx, cz)) continue;
                // One is tried there. It stands only if it is at home in the biome (asked as TownStructure and OutpostStructure do).
                int mx = (cx << 4) + 8, mz = (cz << 4) + 8;
                Holder<Biome> biome = biome(world, mx, height(world, mx, mz), mz);
                if (places.stream().anyMatch(e -> e.structure().value().biomes().contains(biome))) return true;
            }
        }
        return false;
    }

    private static Holder<Biome> biome(ServerLevel world, int x, int y, int z) {
        return world.getChunkSource().getGenerator().getBiomeSource()
                .getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(y), QuartPos.fromBlock(z), world.getChunkSource().randomState().sampler());
    }

    private static BlockPos candidate(List<BlockPos> taken, RandomSource random, int wide) {
        if (taken.isEmpty()) {
            double a = random.nextDouble() * Math.PI * 2, d = random.nextDouble() * NewWorldGeometry.FIRST_WITHIN * wide;
            return BlockPos.containing(Math.cos(a) * d, 0, Math.sin(a) * d);
        }
        // Out from someone already down, a kilometre or two.
        BlockPos from = taken.get(random.nextInt(taken.size()));
        double a = random.nextDouble() * Math.PI * 2;
        double d = NewWorldGeometry.APART_LEAST + random.nextDouble() * (NewWorldGeometry.APART_MOST - NewWorldGeometry.APART_LEAST);
        return BlockPos.containing(from.getX() + Math.cos(a) * d, 0, from.getZ() + Math.sin(a) * d);
    }

    private static double nearest(List<BlockPos> taken, BlockPos at) {
        double best = Double.MAX_VALUE;
        for (BlockPos p : taken) best = Math.min(best, flat(p, at));
        return best;
    }
    private static double flat(BlockPos a, BlockPos b) { return Math.hypot(a.getX() - b.getX(), a.getZ() - b.getZ()); }

    /** The ground's height at a column, from the generator (no chunk is made). */
    public static int height(ServerLevel world, int x, int z) {
        ChunkGenerator generator = world.getChunkSource().getGenerator();
        RandomState state = world.getChunkSource().randomState();
        return generator.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, world, state);
    }

    /** Whether a column has water standing on it, from the generator. A cave's mouth is low ground too, so its height alone doesn't say. */
    public static boolean water(ServerLevel world, int x, int z) {
        ChunkGenerator generator = world.getChunkSource().getGenerator();
        RandomState state = world.getChunkSource().randomState();
        return generator.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, world, state) > generator.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, world, state);
    }

    /** Dry land above the sea, not a river or an ocean, by the generator's own biomes. */
    public static boolean land(ServerLevel world, int x, int y, int z) {
        if (y <= world.getSeaLevel() + 1) return false;
        Holder<Biome> biome = biome(world, x, y, z);
        return !wet(biome);
    }

    private static boolean wet(Holder<Biome> biome) {
        return biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_DEEP_OCEAN) || biome.is(BiomeTags.IS_RIVER) || biome.is(BiomeTags.IS_BEACH);
    }
}

package com.jayptucker.heroesevolved.builds;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.newworld.NewWorldGen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.AbstractSkullBlock;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.Tags;

/**
 * What of a build can come through the fall into the new world (docs/falling-builds.md): the one place that says so, for
 * the count an admin sees as they mark it and for the wreck.
 */
public final class Salvage {
    private Salvage() {}

    /** Always ash: ores, blocks of metal and gems, and what else is worth more than a wall. */
    public static final TagKey<Block> ASH = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "fall_turns_to_ash"));
    /** Blocks with something behind them that is only for show (a bell, a campfire): they may come like any wall. */
    public static final TagKey<Block> PLAIN = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "fall_may_keep"));

    /**
     * {@code AIR}: nothing there. {@code LEFT_OUT}: its mod or it is left out of the new world, or it could never be
     * moved. {@code WORKS}: it does something (machines, spawners, beacons). {@code ASH}: worth too much. {@code BURNT}:
     * plants, water, fire. {@code KEPT}: signs, beds, banners, heads and lecterns, and chests and all that keeps things
     * ({@link Stores}), which always come. {@code MAY}: the rest, of which as many come as
     * it takes for half of the whole build to stand ({@link Wreck#coming}).
     */
    public enum Fate { AIR, LEFT_OUT, WORKS, ASH, BURNT, KEPT, MAY }

    public static Fate fate(BlockState s, NewWorldGen.Rules rules) {
        if (s.isAir()) return Fate.AIR;
        Block block = s.getBlock();
        if (!rules.keeps(NewWorldGen.Kind.ITEM, BuiltInRegistries.BLOCK.getKey(block))) return Fate.LEFT_OUT;
        if (block instanceof LiquidBlock || block instanceof BaseFireBlock || block instanceof BushBlock || block instanceof VineBlock || block instanceof SnowLayerBlock
                || s.is(BlockTags.LEAVES) || s.canBeReplaced()) return Fate.BURNT;
        if (s.getDestroySpeed(EmptyBlockGetter.INSTANCE, BlockPos.ZERO) < 0) return Fate.LEFT_OUT;
        if (block instanceof BedBlock || written(s)) return Fate.KEPT;
        if (s.is(ASH)) return Fate.ASH;
        if (Stores.is(s)) return Fate.KEPT;
        if (s.hasBlockEntity() && !s.is(PLAIN)) return Fate.WORKS;
        return Fate.MAY;
    }

    /** Whether what is on {@code s} is somebody's own: a sign's words, a banner's pattern, whose head it is, the book on a lectern. */
    static boolean written(BlockState s) { return s.is(BlockTags.ALL_SIGNS) || s.is(BlockTags.BANNERS) || s.getBlock() instanceof AbstractSkullBlock || s.getBlock() instanceof LecternBlock; }

    /** What an admin is told of a build: its blocks, why some of them can't come, and its chests and the stacks in them. */
    public record Count(int blocks, int leftOut, int works, int ash, int burnt, int kept, int may, int stores, int stacks) {
        public String words() {
            StringBuilder s = new StringBuilder().append(blocks).append(" blocks");
            if (blocks == 0) return s.toString();
            int come = Math.max(kept, Wreck.coming(blocks, kept + may));
            s.append("; about ").append(come).append(" would come through (").append(Math.round(come * 100F / blocks)).append("%)");
            if (stores > 0) {
                s.append(", with all ").append(stores).append(" of its chests and other stores");
                if (stacks > 0) s.append(" and the ").append(stacks).append(" stacks in them, ").append(Math.round(Stores.share() * 100)).append("% of those turned to ash");
            }
            int lost = leftOut + works + ash;
            if (lost > 0) s.append(". Never: ").append(leftOut).append(" the new world leaves out, ").append(works).append(" that do something, ").append(ash).append(" too valuable");
            return s.append('.').toString();
        }
    }

    /** What of {@code copy} would come under {@code rules}. (Counted once: a great one takes a while, and is counted before anybody waits for it.) */
    public static Count count(BuildCopy copy, NewWorldGen.Rules rules) {
        BuildCopy.Counted had = copy.counted;
        if (had == null || !had.rules().equals(rules)) copy.counted = had = new BuildCopy.Counted(rules, counted(copy, rules));
        return had.count();
    }

    private static Count counted(BuildCopy copy, NewWorldGen.Rules rules) {
        Fate[] fates = fates(copy, rules);
        int[] n = new int[Fate.values().length];
        boolean[] holds = new boolean[fates.length];
        for (int i = 1; i < holds.length; i++) holds[i] = fates[i] == Fate.KEPT && Stores.is(copy.palette.get(i));
        int[] stores = new int[2];
        copy.cells.each((x, y, z, id) -> {
            int i = copy.index(x, y, z);
            if (copy.ground.get(i)) return;
            n[fates[id].ordinal()]++;
            if (!holds[id]) return;
            stores[0]++;
            if (copy.data.get(i) instanceof CompoundTag inside) stores[1] += Stores.stacks(inside, rules);
        });
        return new Count(copy.blocks(), n[Fate.LEFT_OUT.ordinal()], n[Fate.WORKS.ordinal()], n[Fate.ASH.ordinal()], n[Fate.BURNT.ordinal()], n[Fate.KEPT.ordinal()], n[Fate.MAY.ordinal()], stores[0], stores[1]);
    }

    static Fate[] fates(BuildCopy copy, NewWorldGen.Rules rules) {
        Fate[] out = new Fate[copy.palette.size()];
        for (int i = 0; i < out.length; i++) out[i] = fate(copy.palette.get(i), rules);
        return out;
    }

    /** Smooth noise, 0 to 1. */
    static double noise(double x, double y, double z, int seed) {
        int ix = (int) Math.floor(x), iy = (int) Math.floor(y), iz = (int) Math.floor(z);
        double fx = ease(x - ix), fy = ease(y - iy), fz = ease(z - iz), out = 0;
        for (int i = 0; i < 8; i++) {
            int a = i & 1, b = i >> 1 & 1, c = i >> 2;
            out += (a == 0 ? 1 - fx : fx) * (b == 0 ? 1 - fy : fy) * (c == 0 ? 1 - fz : fz) * point(ix + a, iy + b, iz + c, seed);
        }
        return out;
    }

    private static double ease(double k) { return k * k * (3 - 2 * k); }

    private static double point(int x, int y, int z, int seed) {
        long h = x * 341873128712L + y * 132897987541L + z * 914744123L + seed * 6364136223846793005L;
        h ^= h >>> 29; h *= 0xBF58476D1CE4E5B9L; h ^= h >>> 32;
        return (h & 0xFFFFFF) / (double) 0x1000000;
    }
}

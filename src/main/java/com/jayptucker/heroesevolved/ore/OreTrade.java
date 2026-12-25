package com.jayptucker.heroesevolved.ore;

import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.village.Days;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.biome.Biome;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * What the new world's towns give for its ores, and ask for them. A town sells what the ground round it holds, below what it is
 * worth, and buys the other three; and what it gives for each is its own ({@link #share}), and changes every {@link #WEEK} days. So
 * the same shard is worth twice as much in one town as in the next, and Ballast, which nobody sells, is worth the walk through
 * the Nether anywhere. The garage of a town has them, and the builder's merchant on a market day.
 */
public final class OreTrade {
    /** One ore: what a town of the old kind of ground sells, how many go at once, and what so many are worth, in emeralds. */
    enum Ware {
        POLARITE(OreItems.POLARITE_INGOT, 4, 8), DAYGLASS(OreItems.DAYGLASS_SHARD, 1, 8), NIGHTGLASS(OreItems.NIGHTGLASS_SHARD, 1, 10), BALLAST(OreItems.BALLAST_INGOT, 1, 15);
        final Supplier<? extends Item> item;
        final int count, worth;
        Ware(Supplier<? extends Item> item, int count, int worth) { this.item = item; this.count = count; this.worth = worth; }
    }

    public static final int WEEK = 7;
    /** The least and the most of its worth a town gives for an ore, and what share of it one that sells it asks. */
    static final float LEAST = .55F, MOST = 1.35F, ASKS = .75F;
    private static final int TIMES = 8;

    private OreTrade() {}

    /** What the ground round a town holds: Dayglass where it is dry, Polarite where it is cold, Nightglass anywhere else. */
    static Ware own(Holder<Biome> land) {
        if (land.is(OreItems.HAS_DAYGLASS) || land.is(BiomeTags.HAS_VILLAGE_DESERT) || land.is(BiomeTags.HAS_VILLAGE_SAVANNA) || land.is(BiomeTags.IS_BADLANDS)) return Ware.DAYGLASS;
        if (land.is(BiomeTags.HAS_VILLAGE_SNOWY) || land.is(BiomeTags.HAS_VILLAGE_TAIGA) || land.is(BiomeTags.IS_MOUNTAIN) || land.is(BiomeTags.IS_HILL)) return Ware.POLARITE;
        return Ware.NIGHTGLASS;
    }

    /** How much of its worth the town at {@code bell} gives for {@code ware} in {@code week}. */
    static float share(BlockPos bell, Ware ware, long week) {
        long mix = Mth.murmurHash3Mixer((int) (bell.asLong() ^ bell.asLong() >>> 32)) * 31L + ware.ordinal() * 7919L + week * 104729L;
        return LEAST + (MOST - LEAST) * Math.floorMod(Mth.murmurHash3Mixer((int) (mix ^ mix >>> 32)), 1000) / 999F;
    }

    /** What the town at {@code bell} sells and buys today; nothing outside the new world, whose ground alone holds them. */
    public static List<MerchantOffer> offers(ServerLevel level, @Nullable BlockPos bell) { return bell == null || !NewWorld.is(level) ? List.of() : offers(own(level.getBiome(bell)), bell, Days.today(level) / WEEK); }

    static List<MerchantOffer> offers(Ware own, BlockPos bell, long week) {
        List<MerchantOffer> out = new ArrayList<>();
        out.add(new MerchantOffer(new ItemCost(Items.EMERALD, Math.max(1, Math.round(own.worth * ASKS))), new ItemStack(own.item.get(), own.count), TIMES, 0, .05F));
        for (Ware ware : Ware.values()) if (ware != own)
            out.add(new MerchantOffer(new ItemCost(ware.item.get(), ware.count), new ItemStack(Items.EMERALD, Math.max(1, Math.round(ware.worth * share(bell, ware, week)))), TIMES, 0, .05F));
        return out;
    }
}

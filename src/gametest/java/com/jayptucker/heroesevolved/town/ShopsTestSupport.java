package com.jayptucker.heroesevolved.town;

import com.jayptucker.heroesevolved.village.Growth;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;

import java.util.HashMap;
import java.util.Map;

/** For the tests of other packages: the most emeralds any town's shop ever pays for one of each thing. */
public final class ShopsTestSupport {
    private ShopsTestSupport() {}

    public static Map<Item, Double> pays(ServerLevel level, Growth.Mood... moods) {
        Map<Item, Double> pays = new HashMap<>();
        for (Growth.Mood mood : moods) for (Shops.Trade trade : Shops.Trade.values()) for (int seed = 0; seed < 24; seed++)
            for (MerchantOffer o : Shops.goods(level, trade, mood, RandomSource.create(seed)))
                if (o.getResult().is(Items.EMERALD)) pays.merge(o.getItemCostA().item().value(), o.getResult().getCount() / (double) o.getBaseCostA().getCount(), Math::max);
        return pays;
    }
}

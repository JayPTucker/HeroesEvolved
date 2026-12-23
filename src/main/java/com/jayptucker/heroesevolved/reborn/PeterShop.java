package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.team.HeroTeams;
import com.jayptucker.heroesevolved.village.Days;
import com.jayptucker.heroesevolved.village.Growth;
import com.jayptucker.heroesevolved.village.Markets;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * What Peter sells (docs/volume-two-chapter-one.md, "His shop"): what somebody needs who has just lost everything, new each
 * day, and the shelf by the window: things from home that fell out of the sky. Everyone who crossed, and their team, pays a
 * third less; everyone else pays what any shop asks. He only sells, so nothing goes round in a circle through him.
 * <p>
 * Each customer has a counter of their own for the day: two may look at once, and one's price is not the other's.
 */
final class PeterShop implements Merchant {
    /** What he has on one day; how many things lie on the shelf, and for how many days. */
    static final int SELLS = 8, SHELF = 3, SHELF_DAYS = 3;

    /** Something that fell: what it is, how many, what he asks for it, and what he wrote on its label (reborn.heroesevolved.shelf.*). */
    private record Fallen(Item item, int count, int emeralds, String label) {}
    private static final List<Fallen> FALLEN = List.of(
            new Fallen(Items.MUSIC_DISC_CAT, 1, 12, "record"), new Fallen(Items.MUSIC_DISC_BLOCKS, 1, 12, "record"), new Fallen(Items.MUSIC_DISC_FAR, 1, 12, "record"),
            new Fallen(Items.SPYGLASS, 1, 6, "spyglass"), new Fallen(Items.CLOCK, 1, 6, "clock"), new Fallen(Items.GOAT_HORN, 1, 10, "horn"),
            new Fallen(Items.DIAMOND, 2, 16, "diamond"), new Fallen(Items.GOLDEN_APPLE, 1, 9, "apple"), new Fallen(Items.NAME_TAG, 1, 8, "tag"),
            new Fallen(Items.ENDER_PEARL, 2, 10, "pearl"), new Fallen(Items.SADDLE, 1, 8, "saddle"), new Fallen(Items.BUNDLE, 1, 6, "bundle"),
            new Fallen(Items.HEART_OF_THE_SEA, 1, 20, "heart"), new Fallen(Items.EXPERIENCE_BOTTLE, 6, 10, "bottle"));

    private static final Map<UUID, PeterShop> COUNTERS = new HashMap<>();

    private final long day;
    private MerchantOffers offers = new MerchantOffers();
    private @Nullable Player customer;

    private PeterShop(long day) { this.day = day; }

    static void close() { COUNTERS.clear(); }

    // ------------------------------------------------------------------
    // The shelf by the window
    // ------------------------------------------------------------------

    /** What lies on the shelf these days: the same for everyone. */
    static List<ItemStack> shelf(ServerLevel world) { return fallen(world).stream().map(PeterShop::labelled).toList(); }
    private static List<Fallen> fallen(ServerLevel world) {
        List<Fallen> all = new ArrayList<>(FALLEN);
        net.minecraft.Util.shuffle(all, RandomSource.create(Days.today(world) / SHELF_DAYS * 7919 + world.getSeed()));
        List<Fallen> out = new ArrayList<>();
        for (Fallen f : all) if (out.size() < SHELF && out.stream().noneMatch(o -> o.label.equals(f.label))) out.add(f);
        return out;
    }
    private static ItemStack labelled(Fallen f) {
        ItemStack stack = new ItemStack(f.item, f.count);
        // (A horn with no tune can't be blown: the first of them is as good as any.)
        if (f.item == Items.GOAT_HORN) net.minecraft.core.registries.BuiltInRegistries.INSTRUMENT.holders().findFirst().ifPresent(i -> stack.set(DataComponents.INSTRUMENT, i));
        stack.set(DataComponents.LORE, new ItemLore(List.of(Component.translatable("reborn.heroesevolved.shelf." + f.label).withStyle(s -> s.withItalic(true).withColor(ChatFormatting.GRAY)))));
        return stack;
    }

    /** Whether {@code p} may still take one thing off it for nothing. */
    static boolean owed(ServerPlayer p) { return friend(p, false) && !RebornData.get(p.server).flag("shelf:" + p.getUUID()); }
    static void took(ServerPlayer p, ItemStack what) {
        if (!RebornData.get(p.server).flag("shelf:" + p.getUUID(), true)) return;
        COUNTERS.remove(p.getUUID());
        if (!p.getInventory().add(what)) p.drop(what, false);
    }

    // ------------------------------------------------------------------
    // Prices
    // ------------------------------------------------------------------

    /** Whether {@code p} fell as he did, or ({@code team}) is on a team with somebody who did. */
    static boolean friend(ServerPlayer p, boolean team) {
        if (NewWorld.crossed(p)) return true;
        MinecraftServer server = p.server;
        return team && com.jayptucker.heroesevolved.newworld.NewWorldData.get(server).crossed().keySet().stream().anyMatch(id -> HeroTeams.sameTeam(server, id, p.getUUID()));
    }
    /** What a third off {@code emeralds} takes away: never all of it. */
    static int off(int emeralds) { return Math.min(emeralds - 1, Math.max(1, Math.round(emeralds / 3F))); }

    /** What he has out on {@code day}, at the ordinary price. */
    static MerchantOffers goods(RandomSource random) {
        List<MerchantOffer> all = new ArrayList<>();
        // Nothing here may be sold on to another shop for more than two thirds of this (RebornSceneGameTests checks).
        sell(all, 3, Items.LANTERN, 2); sell(all, 1, Items.TORCH, 12); sell(all, 6, Items.IRON_PICKAXE, 1); sell(all, 6, Items.IRON_AXE, 1); sell(all, 4, Items.IRON_SHOVEL, 1);
        sell(all, 5, Items.BUCKET, 1); sell(all, 3, Items.FLINT_AND_STEEL, 1); sell(all, 5, Items.SHIELD, 1); sell(all, 2, Items.CAMPFIRE, 1); sell(all, 3, Items.FISHING_ROD, 1);
        sell(all, 3, Items.BLUE_BED, 1); sell(all, 2, Items.LADDER, 12); sell(all, 4, Items.CHEST, 2); sell(all, 3, Items.OAK_BOAT, 1);
        List<MerchantOffer> food = new ArrayList<>();
        sell(food, 2, Items.BREAD, 6); sell(food, 1, Items.DRIED_KELP, 16); sell(food, 2, Items.COOKIE, 8); sell(food, 2, Items.PUMPKIN_PIE, 2);
        List<MerchantOffer> seeds = new ArrayList<>();
        sell(seeds, 1, Items.WHEAT_SEEDS, 16); sell(seeds, 1, Items.BEETROOT_SEEDS, 12); sell(seeds, 2, Items.PUMPKIN_SEEDS, 4); sell(seeds, 2, Items.OAK_SAPLING, 4);
        for (List<MerchantOffer> l : List.of(all, food, seeds)) net.minecraft.Util.shuffle(l, random);
        MerchantOffers out = new MerchantOffers();
        // There is always something to eat, something to plant and a light.
        out.add(food.getFirst());
        out.add(seeds.getFirst());
        for (MerchantOffer o : all) if (out.size() < SELLS) out.add(o);
        return out;
    }
    private static void sell(List<MerchantOffer> to, int emeralds, Item item, int count) { to.add(Markets.sell(emeralds, new ItemStack(item, count), Growth.Mood.STEADY)); }

    // ------------------------------------------------------------------
    // Trading
    // ------------------------------------------------------------------

    /** {@code p} looks at what he has. */
    static void open(ServerPlayer p) {
        ServerLevel world = p.serverLevel();
        long today = Days.today(world);
        PeterShop c = COUNTERS.get(p.getUUID());
        if (c == null || c.day != today) {
            c = new PeterShop(today);
            c.offers = goods(RandomSource.create(today * 31 + world.getSeed()));
            if (friend(p, true) && !owed(p)) for (Fallen f : fallen(world))
                c.offers.add(new MerchantOffer(new net.minecraft.world.item.trading.ItemCost(Items.EMERALD, f.emeralds), labelled(f), 1, 0, 0));
            COUNTERS.put(p.getUUID(), c);
        }
        boolean friend = friend(p, true);
        for (MerchantOffer o : c.offers) o.setSpecialPriceDiff(friend ? -off(o.getBaseCostA().getCount()) : 0);
        PeterShop counter = c;
        c.customer = p;
        p.openMenu(new SimpleMenuProvider((id, inventory, q) -> new MerchantMenu(id, inventory, counter), Component.translatable("reborn.heroesevolved.shop")))
                .ifPresent(id -> p.sendMerchantOffers(id, counter.offers, 0, 0, false, true));
    }

    @Override public void setTradingPlayer(@Nullable Player p) { customer = p; }
    @Override public @Nullable Player getTradingPlayer() { return customer; }
    @Override public MerchantOffers getOffers() { return offers; }
    @Override public void overrideOffers(MerchantOffers offers) { this.offers = offers; }
    @Override public void notifyTrade(MerchantOffer offer) { offer.increaseUses(); }
    @Override public void notifyTradeUpdated(ItemStack stack) { }
    @Override public int getVillagerXp() { return 0; }
    @Override public void overrideXp(int xp) { }
    @Override public boolean showProgressBar() { return false; }
    @Override public SoundEvent getNotifyTradeSound() { return SoundEvents.VILLAGER_WORK_CARTOGRAPHER; }
    @Override public boolean isClientSide() { return false; }
}

package com.jayptucker.heroesevolved.town;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.entity.EntityCarryService;
import com.jayptucker.heroesevolved.radio.EmergencyBand;
import com.jayptucker.heroesevolved.ore.OreTrade;
import com.jayptucker.heroesevolved.reborn.OldPeter;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.structure.Blueprint;
import com.jayptucker.heroesevolved.village.Days;
import com.jayptucker.heroesevolved.village.Growth;
import com.jayptucker.heroesevolved.village.Markets;
import com.jayptucker.heroesevolved.village.Mayors;
import com.jayptucker.heroesevolved.village.Projects;
import com.jayptucker.heroesevolved.village.Settlers;
import com.jayptucker.heroesevolved.village.VillageMemory;
import com.jayptucker.heroesevolved.village.Villages;
import com.jayptucker.heroesevolved.weapons.PowerWeapons;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The shops of a town of the new world, each with someone behind the counter from morning to dusk who buys and sells. Where
 * a keeper stands is the {@code @keeper:<trade>} cell of the shop's drawing (tools/generate-town-buildings.py), and which
 * villager keeps it is a tag on them, because Minecraft Comes Alive's swap copies tags and nothing else of ours. Their goods
 * are new every morning, and are their own offers, so the ordinary trading screen (or MCA's) shows the same shop as talking
 * to them does ({@link TownTalk}). What the player sees: {@code docs/the-new-world.md}.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Shops {
    /** A keeper's tag is this and their trade: tools/blueprint.py writes it. */
    public static final String TAG = HeroesEvolved.MOD_ID + "_keeper_";
    /** Shops are open from this time of day to that. */
    public static final int OPEN = 1_000, NOON = 6_000, SHUT = 12_000;
    /** How many things a shop sells and buys on one day. */
    static final int SELLS = 6, BUYS = 3;
    /** The day a keeper's shelves were last filled. */
    private static final String STOCKED = HeroesEvolved.MOD_ID + "_stocked";
    /** A town is kept in order while a player is this near its edge. */
    private static final int NEAR = 32;

    /** What a shop is, what people call it and what they go there for. The names in lower case are the drawings' markers. */
    public enum Trade {
        GROCER("grocery", "food", VillagerProfession.FARMER), BOOKS("bookshop", "books and maps", VillagerProfession.LIBRARIAN),
        HARDWARE("hardware store", "tools, glass and ammunition", VillagerProfession.TOOLSMITH), PHARMACY("pharmacy", "medicine", VillagerProfession.CLERIC),
        BUTCHER("butcher's", "meat", VillagerProfession.BUTCHER), BAKERY("bakery", "bread and cakes", VillagerProfession.FARMER), TAILOR("tailor's", "clothes and cloth", VillagerProfession.SHEPHERD),
        POST("post office", "maps, radios and paper", VillagerProfession.CARTOGRAPHER), HOTEL("hotel", "bedding and a breakfast", VillagerProfession.NITWIT),
        DINER("diner", "a hot meal", VillagerProfession.BUTCHER), GARAGE("garage", "rails, carts, parts and ore", VillagerProfession.WEAPONSMITH);
        public final String title, sells;
        final VillagerProfession clothes;
        Trade(String title, String sells, VillagerProfession clothes) { this.title = title; this.sells = sells; this.clothes = clothes; }
        static @Nullable Trade of(String name) { for (Trade t : values()) if (t.name().toLowerCase(Locale.ROOT).equals(name)) return t; return null; }
        String tag() { return TAG + name().toLowerCase(Locale.ROOT); }
    }

    /** Somewhere in a town that someone works: the marker on the drawing ({@code keeper:grocer}, {@code officer}) and where they stand. */
    public record Post(String marker, BlockPos at) {
        public @Nullable Trade trade() { return marker.startsWith("keeper:") ? Trade.of(marker.substring(7)) : null; }
    }

    private record Keeper(ServerLevel level, Villager who, BlockPos post) {}
    /** Who is keeping which shop now, near players; worked out again every second. */
    private static final List<Keeper> KEEPERS = new ArrayList<>();
    /** The day an empty post was first found empty. */
    private static final Map<BlockPos, Long> EMPTY = new HashMap<>();
    private static final Map<String, List<Post>> DRAWN = new ConcurrentHashMap<>();

    private Shops() {}

    /** Which shop {@code v} keeps, or null. */
    public static @Nullable Trade trade(Villager v) {
        for (String tag : v.getTags()) if (tag.startsWith(TAG)) return Trade.of(tag.substring(TAG.length()));
        return null;
    }

    public static boolean open(ServerLevel level) {
        long time = level.getDayTime() % 24_000;
        // The sun is coming: mornings only for the last days, and then not at all.
        return time >= OPEN && time < (LastDays.late(level) ? NOON : SHUT) && !LastDays.shut(level);
    }

    // ------------------------------------------------------------------
    // Where they are
    // ------------------------------------------------------------------

    /** Every post in {@code v} with a marker that starts with {@code marker}: in the buildings it was made with, and those it put up since. */
    public static List<Post> posts(ServerLevel level, VillageMemory.Village v, String marker) {
        TownPlan plan = TownStructure.planAt(level, v.bell());
        if (plan == null) return List.of();
        List<Post> out = new ArrayList<>();
        for (TownPlan.Lot lot : plan.lots())
            if (lot.design() != null) for (Post p : drawn("town/" + lot.design().id()))
                if (p.marker.startsWith(marker)) out.add(new Post(p.marker, plan.origin(lot).offset(p.at.rotate(plan.turn(lot)))));
        // The first town's general store is Peter's, in a world that has him (reborn/OldPeter); in any other somebody ordinary keeps it.
        if ("keeper:hardware".startsWith(marker) && plan == FirstTown.plan(level) && !OldPeter.here(level.getServer()))
            for (BlockPos at : FirstTown.marked(level, "shop_counter")) out.add(new Post("keeper:hardware", at));
        for (Projects.Home h : v.built())
            for (Post p : drawn(h.template().getPath())) if (p.marker.startsWith(marker)) out.add(new Post(p.marker, h.origin().offset(p.at.rotate(h.rotation()))));
        return out;
    }

    /** The posts on the drawing of a building, by its template's name. */
    private static List<Post> drawn(String name) {
        return DRAWN.computeIfAbsent(name, n -> !Blueprint.exists(n) ? List.of() : Blueprint.load(n).cells().stream()
                .filter(c -> c.marker() != null && (c.marker().startsWith("keeper:") || c.marker().equals("officer"))).map(c -> new Post(c.marker(), c.offset())).toList());
    }

    /** Whoever keeps the shop at {@code post} now, if they are about. */
    public static @Nullable Villager keeper(ServerLevel level, BlockPos post) {
        for (Keeper k : KEEPERS) if (k.level == level && k.post.equals(post) && k.who.isAlive()) return k.who;
        return null;
    }

    /** Towns with a player in or near them. */
    static List<VillageMemory.Village> towns(ServerLevel level) {
        List<VillageMemory.Village> out = new ArrayList<>();
        for (VillageMemory.Village v : VillageMemory.all(level))
            for (ServerPlayer p : level.players())
                if (p.blockPosition().closerThan(v.bell(), v.reach() + NEAR) && level.hasChunkAt(v.bell())) { out.add(v); break; }
        return out;
    }

    /**
     * Whether someone new should take the post at {@code at}, which nobody holds: the day after it was first found empty.
     * Only once the people of the whole town are in the world, or they may only be out of sight.
     */
    static boolean vacant(ServerLevel level, VillageMemory.Village v, BlockPos at) {
        int r = v.reach() >> 4, cx = v.bell().getX() >> 4, cz = v.bell().getZ() >> 4;
        for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++)
            if (!level.areEntitiesLoaded(ChunkPos.asLong(cx + dx, cz + dz))) return false;
        long today = Days.today(level);
        return EMPTY.computeIfAbsent(at, k -> today) < today;
    }

    static void filled(BlockPos at) { EMPTY.remove(at); }

    // ------------------------------------------------------------------
    // Keeping them
    // ------------------------------------------------------------------

    /** Before the world ticks: whatever sent a keeper off last tick is forgotten before they take a step. */
    @SubscribeEvent
    public static void tick(ServerTickEvent.Pre event) {
        if (event.getServer().getTickCount() % 20 == 0) {
            KEEPERS.clear();
            for (ServerLevel level : Villages.worlds(event.getServer())) for (VillageMemory.Village v : towns(level)) staff(level, v, false);
        }
        for (Keeper k : KEEPERS) if (open(k.level)) hold(k.who, k.post);
    }

    /** Finds who keeps each of {@code v}'s shops, fills their shelves, and finds someone for a shop with nobody. {@code now}: without waiting a day. How many are kept. */
    static int staff(ServerLevel level, VillageMemory.Village v, boolean now) {
        List<Post> posts = posts(level, v, "keeper:");
        if (posts.isEmpty()) return 0;
        List<Villager> people = Villages.members(level, v.bell());
        Set<UUID> taken = new HashSet<>();
        int kept = 0;
        for (Post post : posts) {
            Trade trade = post.trade();
            if (trade == null || !level.hasChunkAt(post.at)) continue;
            Vec3 at = Vec3.atBottomCenterOf(post.at);
            Villager who = people.stream().filter(x -> x.isAlive() && x.getTags().contains(trade.tag()) && !taken.contains(x.getUUID()))
                    .min(Comparator.comparingDouble(x -> x.distanceToSqr(at))).orElse(null);
            if (who == null && (now || vacant(level, v, post.at))) who = appoint(level, v, trade, at);
            if (who == null) continue;
            filled(post.at);
            taken.add(who.getUUID());
            KEEPERS.add(new Keeper(level, who, post.at));
            stock(level, v, who, trade);
            kept++;
        }
        return kept;
    }

    /** Someone of {@code v}'s takes a shop on: one without a trade, nearest first. Null if there is nobody. */
    private static @Nullable Villager appoint(ServerLevel level, VillageMemory.Village v, Trade trade, Vec3 at) {
        Villager who = Settlers.people(level, v).stream()
                .filter(x -> !x.isBaby() && trade(x) == null && !Mayors.isMayor(x) && !x.isPassenger() && !x.isTrading()
                        && (x.getVillagerData().getProfession() == VillagerProfession.NONE || x.getVillagerData().getProfession() == VillagerProfession.NITWIT))
                .min(Comparator.comparingDouble(x -> x.distanceToSqr(at))).orElse(null);
        if (who == null) return null;
        // A second level keeps the clothes on without a job block, as the drawing's own keepers are (tools/blueprint.py).
        who.setVillagerData(who.getVillagerData().setProfession(trade.clothes).setLevel(2));
        who.addTag(trade.tag());
        return who;
    }

    /** Behind the counter: they walk there, and stay until the shop shuts. Danger, a talk and a customer come first. */
    private static void hold(Villager who, BlockPos post) {
        if (!who.isAlive() || who.isRemoved() || who.isSleeping() || who.isPassenger() || EntityCarryService.isBeingCarried(who) || Dialogue.with(who) != null) return;
        var brain = who.getBrain();
        for (Activity a : new Activity[] {Activity.PANIC, Activity.HIDE, Activity.RAID, Activity.PRE_RAID}) if (brain.isActive(a)) return;
        if (who.position().distanceToSqr(Vec3.atBottomCenterOf(post)) < 0.7) {
            brain.eraseMemory(MemoryModuleType.WALK_TARGET);
            who.getNavigation().stop();
        } else brain.setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(post, 0.6F, 0));
    }

    // ------------------------------------------------------------------
    // What they buy and sell
    // ------------------------------------------------------------------

    /** Fills {@code who}'s shelves, once a day. */
    private static void stock(ServerLevel level, VillageMemory.Village v, Villager who, Trade trade) {
        long today = Days.today(level);
        var data = who.getPersistentData();
        if (who.isTrading() || data.contains(STOCKED) && data.getLong(STOCKED) == today) return;
        data.putLong(STOCKED, today);
        MerchantOffers goods = goods(level, trade, Growth.mood(level, v), level.random);
        // The garage deals in this world's ores too: what it gives for each is this town's own price.
        if (trade == Trade.GARAGE) goods.addAll(OreTrade.offers(level, v.bell()));
        who.setOffers(goods);
    }

    /**
     * A keeper whose shelves were never filled has nothing, rather than nothing said: asked for goods they haven't got, even to save them,
     * Minecraft makes up an ordinary villager's, and for a post office's keeper that is a sea chart, which looks for a monument through a
     * hundred regions while the server waits. (Empty shelves aren't saved, so what the drawing says of them is lost, and this says it again.)
     */
    @SubscribeEvent
    public static void joined(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide && event.getEntity() instanceof Villager who && trade(who) != null && !who.getPersistentData().contains(STOCKED)) who.setOffers(new MerchantOffers());
    }

    /** {@code p} looks at what {@code who} has. A friend of the town pays less. */
    static void trade(ServerPlayer p, VillageMemory.Village v, Villager who, Trade trade) {
        ServerLevel level = p.serverLevel();
        if (!who.isAlive() || who.isTrading() || p.distanceToSqr(who) > 64) return;
        stock(level, v, who, trade);
        Markets.friendly(v, p, who.getOffers());
        who.setTradingPlayer(p);
        String title = Character.toUpperCase(trade.title.charAt(0)) + trade.title.substring(1);
        // The ordinary trading screen, without a villager's level and bar: a keeper has neither.
        p.openMenu(new SimpleMenuProvider((id, inventory, q) -> new MerchantMenu(id, inventory, who), Component.literal(title)))
                .ifPresent(id -> p.sendMerchantOffers(id, who.getOffers(), 0, 0, false, true));
    }

    /** A day's goods: some of what the trade sells, and some of what it buys. */
    static MerchantOffers goods(ServerLevel level, Trade trade, Growth.Mood mood, RandomSource random) {
        List<MerchantOffer> sells = new ArrayList<>(), buys = new ArrayList<>();
        // Nothing here may be bought in one shop and sold to another for more than it cost (TownLawGameTests checks).
        switch (trade) {
            case GROCER -> {
                sell(sells, mood, 2, Items.BREAD, 6); sell(sells, mood, 2, Items.APPLE, 6); sell(sells, mood, 2, Items.CARROT, 10); sell(sells, mood, 2, Items.POTATO, 12);
                sell(sells, mood, 4, Items.GOLDEN_CARROT, 3); sell(sells, mood, 2, Items.PUMPKIN_PIE, 2); sell(sells, mood, 1, Items.SWEET_BERRIES, 8);
                sell(sells, mood, 2, Items.HONEY_BOTTLE, 2); sell(sells, mood, 2, Items.SUGAR, 8);
                buy(buys, mood, Items.WHEAT, 20); buy(buys, mood, Items.CARROT, 26); buy(buys, mood, Items.POTATO, 30); buy(buys, mood, Items.MELON_SLICE, 24);
                buy(buys, mood, Items.PUMPKIN, 8);
            }
            case BOOKS -> {
                sell(sells, mood, 2, Items.BOOK, 3); sell(sells, mood, 7, Items.BOOKSHELF, 2); sell(sells, mood, 3, Items.WRITABLE_BOOK, 1); sell(sells, mood, 8, Items.NAME_TAG, 1);
                sell(sells, mood, 3, Items.MAP, 1); sell(sells, mood, 5, Items.CLOCK, 1);
                for (int i = 0; i < 2; i++)
                    sells.add(Markets.sell(14, EnchantmentHelper.enchantItem(random, new ItemStack(Items.BOOK), 20, level.registryAccess(), Optional.empty()), mood));
                buy(buys, mood, Items.PAPER, 30); buy(buys, mood, Items.BOOK, 6); buy(buys, mood, Items.INK_SAC, 6); buy(buys, mood, Items.LEATHER, 8);
            }
            case HARDWARE -> {
                sell(sells, mood, 6, Items.IRON_PICKAXE, 1); sell(sells, mood, 6, Items.IRON_AXE, 1); sell(sells, mood, 4, Items.IRON_SHOVEL, 1); sell(sells, mood, 1, Items.TORCH, 12);
                sell(sells, mood, 4, Items.IRON_INGOT, 3); sell(sells, mood, 3, Items.GLASS_PANE, 16); sell(sells, mood, 5, Items.BUCKET, 1); sell(sells, mood, 3, Items.LANTERN, 2);
                sell(sells, mood, 5, Items.SHEARS, 1);
                ItemStack rounds = PowerWeapons.ammo(ResourceLocation.fromNamespaceAndPath("tacz", "9mm"), 30);
                if (!rounds.isEmpty()) sells.add(Markets.sell(5, rounds, mood));
                buy(buys, mood, Items.COAL, 16); buy(buys, mood, Items.GUNPOWDER, 8); buy(buys, mood, Items.COPPER_INGOT, 16); buy(buys, mood, Items.FLINT, 20);
            }
            case PHARMACY -> {
                sells.add(Markets.sell(5, PotionContents.createItemStack(Items.POTION, Potions.HEALING), mood));
                sells.add(Markets.sell(6, PotionContents.createItemStack(Items.POTION, Potions.REGENERATION), mood));
                sells.add(Markets.sell(8, PotionContents.createItemStack(Items.SPLASH_POTION, Potions.HEALING), mood));
                sells.add(Markets.sell(5, PotionContents.createItemStack(Items.POTION, Potions.SWIFTNESS), mood));
                sells.add(Markets.sell(6, PotionContents.createItemStack(Items.POTION, Potions.FIRE_RESISTANCE), mood));
                sell(sells, mood, 3, Items.MILK_BUCKET, 1); sell(sells, mood, 9, Items.GOLDEN_APPLE, 1);
                buy(buys, mood, Items.GLASS_BOTTLE, 12); buy(buys, mood, Items.SPIDER_EYE, 8); buy(buys, mood, Items.KELP, 30); buy(buys, mood, Items.GLOWSTONE_DUST, 6);
                buy(buys, mood, Items.BROWN_MUSHROOM, 12);
            }
            case BUTCHER -> {
                sell(sells, mood, 3, Items.COOKED_BEEF, 4); sell(sells, mood, 3, Items.COOKED_PORKCHOP, 4); sell(sells, mood, 2, Items.COOKED_CHICKEN, 4);
                sell(sells, mood, 2, Items.COOKED_MUTTON, 4); sell(sells, mood, 3, Items.RABBIT_STEW, 1); sell(sells, mood, 2, Items.BONE_MEAL, 8);
                buy(buys, mood, Items.BEEF, 10); buy(buys, mood, Items.PORKCHOP, 10); buy(buys, mood, Items.CHICKEN, 14); buy(buys, mood, Items.MUTTON, 12); buy(buys, mood, Items.RABBIT, 8);
            }
            case BAKERY -> {
                sell(sells, mood, 2, Items.BREAD, 7); sell(sells, mood, 3, Items.CAKE, 1); sell(sells, mood, 2, Items.COOKIE, 10); sell(sells, mood, 2, Items.PUMPKIN_PIE, 2);
                sell(sells, mood, 1, Items.BAKED_POTATO, 6); sell(sells, mood, 2, Items.SUGAR, 8); sell(sells, mood, 2, Items.HONEY_BOTTLE, 2); sell(sells, mood, 2, Items.COCOA_BEANS, 8);
                buy(buys, mood, Items.WHEAT, 20); buy(buys, mood, Items.EGG, 16); buy(buys, mood, Items.PUMPKIN, 8); buy(buys, mood, Items.COCOA_BEANS, 20); buy(buys, mood, Items.SUGAR_CANE, 24);
            }
            case TAILOR -> {
                sell(sells, mood, 3, Items.LEATHER_HELMET, 1); sell(sells, mood, 6, Items.LEATHER_CHESTPLATE, 1); sell(sells, mood, 5, Items.LEATHER_LEGGINGS, 1);
                sell(sells, mood, 3, Items.LEATHER_BOOTS, 1); sell(sells, mood, 3, Items.WHITE_WOOL, 8); sell(sells, mood, 2, Items.WHITE_CARPET, 12);
                sell(sells, mood, 3, Items.WHITE_BANNER, 1); sell(sells, mood, 4, Items.PAINTING, 2);
                buy(buys, mood, Items.WHITE_WOOL, 18); buy(buys, mood, Items.STRING, 20); buy(buys, mood, Items.LEATHER, 8); buy(buys, mood, Items.RABBIT_HIDE, 12);
            }
            case POST -> {
                ItemStack radio = EmergencyBand.radio();
                if (!radio.isEmpty()) sells.add(Markets.sell(6, radio, mood));
                sell(sells, mood, 3, Items.MAP, 1); sell(sells, mood, 4, Items.COMPASS, 1); sell(sells, mood, 1, Items.PAPER, 10); sell(sells, mood, 5, Items.SPYGLASS, 1);
                sell(sells, mood, 3, Items.WRITABLE_BOOK, 1); sell(sells, mood, 5, Items.SADDLE, 1); sell(sells, mood, 7, Items.LEAD, 2);
                buy(buys, mood, Items.PAPER, 30); buy(buys, mood, Items.FEATHER, 20); buy(buys, mood, Items.INK_SAC, 6); buy(buys, mood, Items.HONEYCOMB, 6);
            }
            case HOTEL -> {
                sell(sells, mood, 3, Items.WHITE_BED, 1); sell(sells, mood, 3, Items.RED_BED, 1); sell(sells, mood, 2, Items.CANDLE, 3); sell(sells, mood, 3, Items.CAKE, 1);
                sell(sells, mood, 2, Items.COOKIE, 8); sell(sells, mood, 2, Items.FLOWER_POT, 2); sell(sells, mood, 2, Items.WHITE_CARPET, 12);
                buy(buys, mood, Items.WHITE_WOOL, 18); buy(buys, mood, Items.FEATHER, 20); buy(buys, mood, Items.EGG, 16); buy(buys, mood, Items.HONEYCOMB, 6);
            }
            case DINER -> {
                sell(sells, mood, 2, Items.COOKED_CHICKEN, 4); sell(sells, mood, 1, Items.BAKED_POTATO, 6); sell(sells, mood, 2, Items.PUMPKIN_PIE, 2); sell(sells, mood, 2, Items.COOKIE, 8);
                sell(sells, mood, 3, Items.COOKED_BEEF, 4); sell(sells, mood, 2, Items.MUSHROOM_STEW, 1); sell(sells, mood, 2, Items.COOKED_COD, 5); sell(sells, mood, 3, Items.CAKE, 1);
                buy(buys, mood, Items.EGG, 16); buy(buys, mood, Items.POTATO, 30); buy(buys, mood, Items.COD, 14); buy(buys, mood, Items.PUMPKIN, 8); buy(buys, mood, Items.COCOA_BEANS, 20);
            }
            case GARAGE -> {
                sell(sells, mood, 5, Items.MINECART, 1); sell(sells, mood, 4, Items.RAIL, 12); sell(sells, mood, 6, Items.POWERED_RAIL, 4); sell(sells, mood, 3, Items.REDSTONE, 6);
                sell(sells, mood, 4, Items.PISTON, 2); sell(sells, mood, 5, Items.HOPPER, 1); sell(sells, mood, 3, Items.OAK_BOAT, 1); sell(sells, mood, 2, Items.CHAIN, 2);
                buy(buys, mood, Items.IRON_INGOT, 6); buy(buys, mood, Items.COPPER_INGOT, 16); buy(buys, mood, Items.COAL, 16); buy(buys, mood, Items.REDSTONE, 24);
            }
        }
        Util.shuffle(sells, random);
        Util.shuffle(buys, random);
        MerchantOffers out = new MerchantOffers();
        out.addAll(sells.subList(0, Math.min(LastDays.late(level) ? LastDays.SHELVES : SELLS, sells.size())));
        out.addAll(buys.subList(0, Math.min(BUYS, buys.size())));
        return out;
    }

    private static void sell(List<MerchantOffer> to, Growth.Mood mood, int emeralds, Item item, int count) { to.add(Markets.sell(emeralds, new ItemStack(item, count), mood)); }
    /** An emerald for {@code count} of them. */
    private static void buy(List<MerchantOffer> to, Growth.Mood mood, Item item, int count) { to.add(Markets.buy(item, count, 1, mood)); }

    // ------------------------------------------------------------------
    // The admin console
    // ------------------------------------------------------------------

    /** Who works in the town round {@code at}. */
    public static String status(ServerLevel level, BlockPos at) {
        VillageMemory.Village v = VillageMemory.near(level, at);
        List<Post> posts = v == null ? List.of() : posts(level, v, "");
        if (posts.isEmpty()) return "No town of the new world here.";
        long shops = posts.stream().filter(p -> p.trade() != null).count();
        long kept = posts.stream().filter(p -> p.trade() != null && keeper(level, p.at) != null).count();
        return v.name() + ": " + kept + " of " + shops + " shops kept, " + Police.officers(level, v).size() + " of " + (posts.size() - shops) + " officers on duty."
                + (LastDays.late(level) ? " The flare is close: " + LastDays.boarded(level, v.bell()) + " house(s) boarded up, " + LastDays.broken(level, v.bell()) + " shop(s) broken into." : "");
    }

    /** Fills every empty shop and police post round {@code at} now, without waiting a day. */
    public static String fill(ServerLevel level, BlockPos at) {
        VillageMemory.Village v = VillageMemory.near(level, at);
        if (v == null || posts(level, v, "").isEmpty()) return "No town of the new world here.";
        KEEPERS.removeIf(k -> k.level == level);
        staff(level, v, true);
        Police.staff(level, v, true);
        return status(level, at);
    }

    @SubscribeEvent
    public static void stop(ServerStoppingEvent event) { KEEPERS.clear(); EMPTY.clear(); }
}

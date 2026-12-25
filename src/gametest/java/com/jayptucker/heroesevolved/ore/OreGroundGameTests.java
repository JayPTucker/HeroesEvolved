package com.jayptucker.heroesevolved.ore;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.hazard.SuitPatterns;
import com.jayptucker.heroesevolved.aerolite.InDimensionFilter;
import com.jayptucker.heroesevolved.formula.CentrifugeBlockEntity;
import com.jayptucker.heroesevolved.helix.CoronaCellItem;
import com.jayptucker.heroesevolved.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The four ores in the ground and what becomes of them (docs/new-ores.md): placed in the new world alone, each dropping what it
 * should to the right pickaxe, everything made of them makeable, twice the metal from a Centrifuge, and towns that want each
 * other's.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class OreGroundGameTests {
    @GameTest(template = "rewind_empty", batch = "ore.ground")
    public static void theFourOresArePlacedInTheNewWorldAlone(GameTestHelper h) {
        var access = h.getLevel().registryAccess();
        for (String name : List.of("polarite_ore", "dayglass_ore", "nightglass_ore", "ballast_ore")) {
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, name);
            var placed = access.registryOrThrow(Registries.PLACED_FEATURE).get(id);
            h.assertTrue(placed != null && access.registryOrThrow(NeoForgeRegistries.Keys.BIOME_MODIFIERS).containsKey(id), name + " is placed and its biomes have it");
            h.assertTrue(placed.placement().get(0) instanceof InDimensionFilter f && f.dimension().location().getNamespace().equals(HeroesEvolved.MOD_ID)
                    && !f.passes(Level.OVERWORLD) && !f.passes(Level.NETHER) && !f.passes(Level.END), name + " is the new world's alone, asked first: " + placed.placement().get(0));
        }
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "ore.ground")
    public static void eachOreDropsItsOwnToTheRightPickaxe(GameTestHelper h) {
        record Ore(Block ore, Item drop, Item right, Item wrong) {}
        for (Ore o : List.of(new Ore(OreItems.POLARITE_ORE.get(), OreItems.RAW_POLARITE.get(), Items.IRON_PICKAXE, Items.WOODEN_PICKAXE),
                new Ore(OreItems.DAYGLASS_ORE.get(), OreItems.DAYGLASS_SHARD.get(), Items.IRON_SHOVEL, Items.STONE_SHOVEL),
                new Ore(OreItems.NIGHTGLASS_ORE.get(), OreItems.NIGHTGLASS_SHARD.get(), Items.IRON_PICKAXE, Items.STONE_PICKAXE),
                new Ore(OreItems.BALLAST_ORE.get(), OreItems.RAW_BALLAST.get(), Items.DIAMOND_PICKAXE, Items.IRON_PICKAXE))) {
            BlockState state = o.ore.defaultBlockState();
            h.assertTrue(new ItemStack(o.right).isCorrectToolForDrops(state) && !new ItemStack(o.wrong).isCorrectToolForDrops(state),
                    o.ore + " wants " + o.right + " and gives nothing to " + o.wrong);
            List<ItemStack> drops = Block.getDrops(state, h.getLevel(), h.absolutePos(BlockPos.ZERO), null, null, new ItemStack(o.right));
            h.assertTrue(!drops.isEmpty() && drops.stream().allMatch(s -> s.is(o.drop)), o.ore + " drops " + o.drop + ": " + drops);
            ItemStack silk = new ItemStack(o.right);
            silk.enchant(h.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SILK_TOUCH), 1);
            drops = Block.getDrops(state, h.getLevel(), h.absolutePos(BlockPos.ZERO), null, null, silk);
            h.assertTrue(drops.size() == 1 && drops.getFirst().is(o.ore.asItem()), "And itself to Silk Touch: " + drops);
        }
        h.succeed();
    }

    /** Nothing here exists for no reason: each is dug up, or made at a table, a furnace, a smithing table, a Synthesis Station or a Suit Fabricator. */
    @GameTest(template = "rewind_empty", batch = "ore.ground")
    public static void everythingMadeOfThemCanBeMade(GameTestHelper h) {
        Set<Item> made = new HashSet<>();
        for (var recipe : h.getLevel().getRecipeManager().getRecipes()) made.add(result(h, recipe.value()));
        for (Brews.Brew brew : Brews.all()) made.add(brew.makes().getItem());
        for (SuitPatterns.Pattern pattern : SuitPatterns.all()) made.add(pattern.make().getItem());
        for (Item dug : List.of(OreItems.POLARITE_ORE_ITEM.get(), OreItems.DAYGLASS_ORE_ITEM.get(), OreItems.NIGHTGLASS_ORE_ITEM.get(), OreItems.BALLAST_ORE_ITEM.get(),
                OreItems.RAW_POLARITE.get(), OreItems.RAW_BALLAST.get(), OreItems.DAYGLASS_SHARD.get(), OreItems.NIGHTGLASS_SHARD.get())) made.add(dug);
        List<ItemLike> all = new ArrayList<>(OreItems.all());
        all.addAll(OreGear.all());
        List<String> not = new ArrayList<>();
        for (ItemLike item : all) if (!made.contains(item.asItem())) not.add(item.asItem().toString());
        h.assertTrue(not.isEmpty(), "No way to make " + not);
        h.succeed();
    }

    private static Item result(GameTestHelper h, Recipe<?> recipe) { return recipe.getResultItem(h.getLevel().registryAccess()).getItem(); }

    @GameTest(template = "rewind_empty", batch = "ore.centrifuge")
    public static void aCentrifugeGivesTwoIngotsForARawMetal(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos at = h.absolutePos(new BlockPos(3, 2, 3));
        level.setBlockAndUpdate(at, ModBlocks.CENTRIFUGE.get().defaultBlockState());
        var machine = (CentrifugeBlockEntity) level.getBlockEntity(at);
        machine.stock();
        try {
            for (var metal : List.of(new ItemLike[] {OreItems.RAW_POLARITE, OreItems.POLARITE_INGOT}, new ItemLike[] {OreItems.RAW_BALLAST, OreItems.BALLAST_INGOT},
                    new ItemLike[] {Items.RAW_IRON, Items.IRON_INGOT})) {
                int corona = CoronaCellItem.charge(machine.getItem(CentrifugeBlockEntity.CELL));
                machine.setItem(CentrifugeBlockEntity.INPUT, new ItemStack(metal[0], 2));
                machine.setItem(CentrifugeBlockEntity.OUTPUT, ItemStack.EMPTY);
                for (int i = 0; i < 2 * CentrifugeBlockEntity.METAL_TICKS; i++) CentrifugeBlockEntity.serverTick(level, at, level.getBlockState(at), machine);
                ItemStack out = machine.getItem(CentrifugeBlockEntity.OUTPUT);
                h.assertTrue(out.is(metal[1].asItem()) && out.getCount() == 4 && machine.getItem(CentrifugeBlockEntity.INPUT).isEmpty(),
                        "Two raw make four ingots: " + out + " from " + metal[0].asItem() + ", " + machine.waiting());
                h.assertTrue(corona - CoronaCellItem.charge(machine.getItem(CentrifugeBlockEntity.CELL)) == 2, "For a Corona each");
            }
            h.assertTrue(CentrifugeBlockEntity.spin(level, new ItemStack(OreItems.DAYGLASS_SHARD.get())) == null && !machine.canPlaceItem(CentrifugeBlockEntity.INPUT, new ItemStack(Items.COBBLESTONE)),
                    "It takes no glass and no stone");
            var spins = CentrifugeBlockEntity.spins(level);
            h.assertTrue(spins.stream().anyMatch(s -> s.in().is(Items.RAW_GOLD) && s.finds().getFirst().makes().getCount() == 2), "JEI's list has the vanilla metals too: " + spins.size());
        } finally { level.removeBlock(at, false); }
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "ore.trade")
    public static void townsSellTheirOwnOreAndWantTheOthers(GameTestHelper h) {
        double least = 99, most = 0;
        Set<Integer> prices = new HashSet<>();
        for (OreTrade.Ware own : OreTrade.Ware.values()) for (int town = 0; town < 6; town++) for (long week = 0; week < 6; week++) {
            BlockPos bell = new BlockPos(town * 700, 70, -town * 350);
            List<MerchantOffer> offers = OreTrade.offers(own, bell, week);
            h.assertTrue(offers.size() == 4 && offers.getFirst().getResult().is(own.item.get()), "It sells its own: " + offers.getFirst().getResult());
            for (MerchantOffer o : offers.subList(1, 4)) {
                h.assertTrue(o.getResult().is(Items.EMERALD) && !o.getCostA().is(own.item.get()), "And buys the other three");
                for (OreTrade.Ware w : OreTrade.Ware.values()) if (o.getCostA().is(w.item.get())) {
                    double share = o.getResult().getCount() / (double) w.worth;
                    least = Math.min(least, share); most = Math.max(most, share);
                    if (w == OreTrade.Ware.BALLAST) prices.add(o.getResult().getCount());
                }
            }
        }
        h.assertTrue(least > .4 && least < .75 && most > 1.15 && most < 1.5, "One town gives twice what another does: " + least + " to " + most);
        h.assertTrue(prices.size() > 6, "And it changes: Ballast went for " + prices);
        h.assertTrue(OreTrade.offers(h.getLevel(), BlockPos.ZERO).isEmpty() && OreTrade.offers(h.getLevel(), null).isEmpty(), "Nothing of it in the old world");
        h.succeed();
    }
}

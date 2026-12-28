package com.jayptucker.heroesevolved.machines;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.capture.CaptureGameTests;
import com.jayptucker.heroesevolved.dampener.AbilityDampenerBlockEntity;
import com.jayptucker.heroesevolved.formula.CentrifugeBlockEntity;
import com.jayptucker.heroesevolved.formula.CentrifugeMenu;
import com.jayptucker.heroesevolved.hazard.SuitFabricatorBlockEntity;
import com.jayptucker.heroesevolved.hazard.SuitFabricatorMenu;
import com.jayptucker.heroesevolved.hazard.SuitItems;
import com.jayptucker.heroesevolved.hazard.SuitPatterns;
import com.jayptucker.heroesevolved.hazard.Suits;
import com.jayptucker.heroesevolved.helix.CellMachine;
import com.jayptucker.heroesevolved.helix.CoronaCellItem;
import com.jayptucker.heroesevolved.helix.GuardMenu;
import com.jayptucker.heroesevolved.helix.HelixItems;
import com.jayptucker.heroesevolved.helix.HelixMachines;
import com.jayptucker.heroesevolved.helix.MachinePower;
import com.jayptucker.heroesevolved.ore.OreItems;
import com.jayptucker.heroesevolved.registry.ModBlocks;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberBlock;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberBlockEntity;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

/**
 * What the machines are for (December 2026): every suit of armour out of the Suit Fabricator and nowhere else, lead linings, one-ingot
 * repairs, enchantments and small finds out of the Centrifuge, the Cryochamber as a healing pod, and the screens of the machines that
 * guard a place.
 */
@GameTestHolder(HeroesEvolved.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MachineGameTests {
    private MachineGameTests() {}

    private static final BlockPos AT = new BlockPos(5, 2, 5);

    private static ServerPlayer smith(GameTestHelper h) { return CaptureGameTests.player(h, new BlockPos(3, 2, 5), "Smith"); }
    private static void gone(ServerPlayer p) { p.serverLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED); }

    private static <T extends BlockEntity> T put(GameTestHelper h, Block block, Class<T> type) {
        h.getLevel().setBlockAndUpdate(h.absolutePos(AT), block.defaultBlockState());
        return type.cast(h.getLevel().getBlockEntity(h.absolutePos(AT)));
    }

    private static Holder<Enchantment> enchantment(ServerLevel level, ResourceKey<Enchantment> key) { return level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key); }

    private static SuitPatterns.Pattern pattern(String id) {
        SuitPatterns.Pattern p = SuitPatterns.byId(id);
        if (p == null) throw new AssertionError("no pattern " + id);
        return p;
    }

    /** Runs the bench until its press is up again. */
    private static ItemStack press(GameTestHelper h, SuitFabricatorBlockEntity bench, SuitFabricatorMenu menu, ServerPlayer who) {
        if (!menu.clickMenuButton(who, SuitFabricatorMenu.PRESS)) return ItemStack.EMPTY;
        for (int i = 0; i <= SuitFabricatorBlockEntity.PRESS_TICKS && bench.pressing(); i++)
            SuitFabricatorBlockEntity.serverTick(h.getLevel(), bench.getBlockPos(), bench.getBlockState(), bench);
        ItemStack made = menu.getSlot(SuitFabricatorMenu.RESULT).getItem().copy();
        bench.setItem(SuitFabricatorBlockEntity.OUTPUT, ItemStack.EMPTY);
        return made;
    }

    @GameTest(template = "rewind_empty", batch = "machines.armor", timeoutTicks = 20)
    public static void everyPieceOfArmorIsMadeInTheFabricatorAndNowhereElse(GameTestHelper h) {
        TreeSet<String> armor = new TreeSet<>(), made = new TreeSet<>();
        for (Item item : BuiltInRegistries.ITEM) if (item instanceof ArmorItem && BuiltInRegistries.ITEM.getKey(item).getNamespace().equals(HeroesEvolved.MOD_ID))
            armor.add(BuiltInRegistries.ITEM.getKey(item).getPath());
        for (SuitPatterns.Suit suit : SuitPatterns.suits()) if (suit.makes()) for (SuitPatterns.Pattern p : suit.pieces()) {
            h.assertTrue(BuiltInRegistries.ITEM.getKey(p.make().getItem()).getPath().equals(p.id), p.id + " makes " + p.make());
            made.add(p.id);
        }
        h.assertTrue(made.size() == 33 && armor.equals(made), "Armor with no pattern, or a pattern with no armor: " + armor + " / " + made);
        List<String> elsewhere = new ArrayList<>();
        for (var recipe : h.getLevel().getRecipeManager().getRecipes()) {
            ItemStack out = recipe.value().getResultItem(h.getLevel().registryAccess());
            if (out != null && out.getItem() instanceof ArmorItem && made.contains(BuiltInRegistries.ITEM.getKey(out.getItem()).getPath())) elsewhere.add(recipe.id().toString());
        }
        h.assertTrue(elsewhere.isEmpty(), "Still made elsewhere: " + elsewhere);
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "machines.press", timeoutTicks = 20)
    public static void oneClickPicksAPieceAndSetsOutItsMaterials(GameTestHelper h) {
        ServerPlayer p = smith(h);
        try {
            var bench = put(h, SuitItems.SUIT_FABRICATOR.get(), SuitFabricatorBlockEntity.class);
            var menu = (SuitFabricatorMenu) bench.createMenu(1, p.getInventory(), p);
            h.assertTrue(menu.pattern() == null && SuitPatterns.suit(menu.pattern()) == null && "pick".equals(menu.wants()), "A new bench has nothing picked, and says to pick: " + menu.wants());
            SuitPatterns.Pattern plate = pattern("polarite_chestplate");
            p.getInventory().add(new ItemStack(OreItems.POLARITE_INGOT.get(), 7));
            h.assertTrue(menu.missing(p, plate).equals(List.of(0)), "Seven ingots are one short: " + menu.missing(p, plate));
            p.getInventory().add(new ItemStack(OreItems.POLARITE_INGOT.get(), 3));
            h.assertTrue(menu.missing(p, plate).isEmpty(), "Ten are enough: " + menu.missing(p, plate));
            bench.setItem(0, new ItemStack(Items.DIRT));
            h.assertTrue(menu.clickMenuButton(p, SuitFabricatorMenu.FILL + SuitPatterns.index(plate)), "The button does something");
            h.assertTrue(menu.pattern() == plate && plate.matches(bench), "It picks the piece and sets out eight ingots: " + bench.getItem(0) + ", " + bench.getItem(1));
            h.assertTrue(p.getInventory().countItem(OreItems.POLARITE_INGOT.get()) == 2 && p.getInventory().countItem(Items.DIRT) == 1, "It takes no more than that, and hands back the dirt");
            h.assertTrue("no_power".equals(menu.wants()) && !menu.clickMenuButton(p, SuitFabricatorMenu.PRESS), "Without RF nothing happens: " + menu.wants());
            bench.energy().set(SuitFabricatorBlockEntity.PIECE_RF);
            h.assertTrue(menu.wants() == null, "Polarite takes no Corona: " + menu.wants());
            ItemStack made = press(h, bench, menu, p);
            h.assertTrue(made.is(plate.make().getItem()) && bench.energy().getEnergyStored() == 0 && bench.getItem(0).isEmpty(), "Three seconds later it is done, for its RF: "
                    + made + ", " + bench.energy().getEnergyStored() + " RF, " + bench.getItem(0));
            menu.clickMenuButton(p, SuitPatterns.index(pattern("eclipse_helm")));
            bench.energy().set(SuitFabricatorBlockEntity.PIECE_RF);
            bench.setItem(0, new ItemStack(Items.NETHERITE_HELMET));
            bench.setItem(1, new ItemStack(HelixItems.HELIX_PLATE.get(), 2));
            h.assertTrue("no_cell".equals(menu.wants()), "Eclipse armor takes Corona too: " + menu.wants());
            h.succeed();
        } finally { gone(p); }
    }

    @GameTest(template = "rewind_empty", batch = "machines.lining", timeoutTicks = 20)
    public static void leadGoesIntoAnyArmorOnceAndKeepsRadiationOff(GameTestHelper h) {
        ServerPlayer p = smith(h);
        try {
            var bench = put(h, SuitItems.SUIT_FABRICATOR.get(), SuitFabricatorBlockEntity.class);
            bench.charge();
            var menu = (SuitFabricatorMenu) bench.createMenu(1, p.getInventory(), p);
            ItemStack worn = new ItemStack(Items.DIAMOND_CHESTPLATE);
            worn.enchant(enchantment(h.getLevel(), Enchantments.PROTECTION), 4);
            worn.setDamageValue(40);
            p.setItemSlot(EquipmentSlot.CHEST, worn);
            p.getInventory().add(new ItemStack(SuitItems.LEAD_INGOT.get(), 8));
            p.getInventory().add(new ItemStack(Items.STRING, 2));
            h.assertTrue(Suits.radiation(p) == 0, "Diamond keeps no radiation off");
            ItemStack cursed = worn.copy();
            cursed.enchant(enchantment(h.getLevel(), Enchantments.BINDING_CURSE), 1);
            p.setItemSlot(EquipmentSlot.CHEST, cursed);
            menu.clickMenuButton(p, SuitFabricatorMenu.FILL + SuitPatterns.index(pattern("lining_chestplate")));
            h.assertTrue(p.getItemBySlot(EquipmentSlot.CHEST) == cursed && "materials".equals(menu.wants()), "What is bound to them stays on: " + menu.wants());
            p.setItemSlot(EquipmentSlot.CHEST, worn);
            menu.clickMenuButton(p, SuitFabricatorMenu.FILL + SuitPatterns.index(pattern("lining_chestplate")));
            h.assertTrue(p.getItemBySlot(EquipmentSlot.CHEST).isEmpty() && menu.wants() == null, "It takes the chestplate off their back: " + menu.wants());
            ItemStack made = press(h, bench, menu, p);
            h.assertTrue(made.is(Items.DIAMOND_CHESTPLATE) && Suits.lined(made) && made.getDamageValue() == 40
                    && made.getEnchantmentLevel(enchantment(h.getLevel(), Enchantments.PROTECTION)) == 4, "The same chestplate, lined: " + made + made.getComponents());
            h.assertTrue(p.getInventory().countItem(SuitItems.LEAD_INGOT.get()) == 4, "Four lead");
            p.setItemSlot(EquipmentSlot.CHEST, made);
            h.assertTrue(Suits.radiation(p) == 0.25F, "A quarter of it stays out now: " + Suits.radiation(p));
            boolean[] slows = {false};
            made.forEachModifier(EquipmentSlot.CHEST, (attribute, by) -> slows[0] |= attribute.is(Attributes.MOVEMENT_SPEED) && by.amount() < 0);
            h.assertTrue(slows[0], "Lead weighs");
            bench.setItem(0, made.copy());
            bench.setItem(1, new ItemStack(SuitItems.LEAD_INGOT.get(), 4));
            bench.setItem(2, new ItemStack(Items.STRING));
            h.assertTrue("materials".equals(menu.wants()), "One lining is enough: " + menu.wants());
            h.succeed();
        } finally { gone(p); }
    }

    @GameTest(template = "rewind_empty", batch = "machines.repair", timeoutTicks = 20)
    public static void oneOfItsMaterialMakesAWornThingWhole(GameTestHelper h) {
        ServerPlayer p = smith(h);
        try {
            var bench = put(h, SuitItems.SUIT_FABRICATOR.get(), SuitFabricatorBlockEntity.class);
            var menu = (SuitFabricatorMenu) bench.createMenu(1, p.getInventory(), p);
            for (Item[] each : new Item[][] {{Items.DIAMOND_SWORD, Items.DIAMOND}, {Items.ELYTRA, Items.PHANTOM_MEMBRANE}, {Items.SHIELD, Items.OAK_PLANKS},
                    {OreItems.DAYGLASS_ARMOR.get(1).get(), OreItems.DAYGLASS_SHARD.get()}, {Items.NETHERITE_BOOTS, Items.NETHERITE_INGOT}}) {
                bench.charge();
                ItemStack worn = new ItemStack(each[0]);
                worn.setDamageValue(worn.getMaxDamage() - 1);
                worn.enchant(enchantment(h.getLevel(), Enchantments.UNBREAKING), 3);
                worn.set(net.minecraft.core.component.DataComponents.REPAIR_COST, 63);
                p.getInventory().clearContent();
                p.getInventory().add(worn);
                p.getInventory().add(new ItemStack(each[1], 5));
                h.assertTrue(menu.missing(p, pattern("repair")).isEmpty(), each[0] + " wants " + each[1]);
                menu.clickMenuButton(p, SuitFabricatorMenu.FILL + SuitPatterns.index(pattern("repair")));
                ItemStack made = press(h, bench, menu, p);
                h.assertTrue(made.is(each[0]) && !made.isDamaged() && made.getEnchantmentLevel(enchantment(h.getLevel(), Enchantments.UNBREAKING)) == 3,
                        each[0] + " comes back whole, with what was on it: " + made + " " + made.getDamageValue());
                h.assertTrue(p.getInventory().countItem(each[1]) == 4, "One " + each[1] + " does it: " + p.getInventory().countItem(each[1]) + " left");
            }
            bench.setItem(0, new ItemStack(Items.DIAMOND_SWORD));
            bench.setItem(1, new ItemStack(Items.DIAMOND));
            h.assertTrue("materials".equals(menu.wants()), "There is nothing to mend on a new sword");
            h.succeed();
        } finally { gone(p); }
    }

    private static void spin(GameTestHelper h, CentrifugeBlockEntity centrifuge, int ticks) {
        for (int i = 0; i < ticks; i++) CentrifugeBlockEntity.serverTick(h.getLevel(), centrifuge.getBlockPos(), centrifuge.getBlockState(), centrifuge);
    }

    @GameTest(template = "rewind_empty", batch = "machines.enchantments", timeoutTicks = 20)
    public static void theCentrifugeMovesEnchantmentsOntoABookAndKeepsTheThing(GameTestHelper h) {
        ServerPlayer p = smith(h);
        try {
            var level = h.getLevel();
            var centrifuge = put(h, ModBlocks.CENTRIFUGE.get(), CentrifugeBlockEntity.class);
            centrifuge.stock();
            ItemStack sword = new ItemStack(Items.NETHERITE_SWORD);
            sword.enchant(enchantment(level, Enchantments.SHARPNESS), 5);
            sword.enchant(enchantment(level, Enchantments.LOOTING), 3);
            sword.enchant(enchantment(level, Enchantments.VANISHING_CURSE), 1);
            sword.setDamageValue(12);
            centrifuge.setItem(CentrifugeBlockEntity.INPUT, sword);
            var menu = (CentrifugeMenu) centrifuge.createMenu(1, p.getInventory(), p);
            h.assertTrue("book".equals(menu.wants()), "It asks for a book: " + menu.wants());
            spin(h, centrifuge, CentrifugeBlockEntity.SPIN_TICKS + 1);
            h.assertTrue(centrifuge.getItem(CentrifugeBlockEntity.OUTPUT).isEmpty(), "Without one nothing happens");
            centrifuge.setItem(CentrifugeBlockEntity.BOOK, new ItemStack(Items.BOOK, 2));
            spin(h, centrifuge, CentrifugeBlockEntity.SPIN_TICKS + 1);
            ItemStack book = centrifuge.getItem(CentrifugeBlockEntity.OUTPUT), kept = centrifuge.getItem(CentrifugeBlockEntity.INPUT);
            var on = book.getOrDefault(net.minecraft.core.component.DataComponents.STORED_ENCHANTMENTS, net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY);
            h.assertTrue(book.is(Items.ENCHANTED_BOOK) && on.size() == 2 && on.getLevel(enchantment(level, Enchantments.SHARPNESS)) == 5
                    && on.getLevel(enchantment(level, Enchantments.LOOTING)) == 3, "Both go onto one book: " + on);
            h.assertTrue(kept.is(Items.NETHERITE_SWORD) && kept.getDamageValue() == 12 && kept.getEnchantments().size() == 1
                    && kept.getEnchantmentLevel(enchantment(level, Enchantments.VANISHING_CURSE)) == 1, "The sword stays, and its curse holds on: " + kept.getEnchantments());
            h.assertTrue(centrifuge.getItem(CentrifugeBlockEntity.BOOK).getCount() == 1 && "done".equals(menu.wants()), "One book, and there is no more to take: " + menu.wants());
            spin(h, centrifuge, CentrifugeBlockEntity.SPIN_TICKS + 1);
            h.assertTrue(centrifuge.getItem(CentrifugeBlockEntity.BOOK).getCount() == 1, "It doesn't spin a curse");
            h.succeed();
        } finally { gone(p); }
    }

    /** Something put in where another thing was spinning is paid for and spun from the start. */
    @GameTest(template = "rewind_empty", batch = "machines.swap", timeoutTicks = 20)
    public static void aThingSwappedInMidSpinIsASpinOfItsOwn(GameTestHelper h) {
        var centrifuge = put(h, ModBlocks.CENTRIFUGE.get(), CentrifugeBlockEntity.class);
        centrifuge.stock();
        centrifuge.setItem(CentrifugeBlockEntity.INPUT, new ItemStack(ModItems.BLOOD_SAMPLE.get()));
        spin(h, centrifuge, 300);
        int corona = CoronaCellItem.charge(centrifuge.getItem(CentrifugeBlockEntity.CELL));
        centrifuge.setItem(CentrifugeBlockEntity.INPUT, new ItemStack(Items.RAW_IRON));
        spin(h, centrifuge, 50);
        h.assertTrue(centrifuge.getItem(CentrifugeBlockEntity.OUTPUT).isEmpty() && CoronaCellItem.charge(centrifuge.getItem(CentrifugeBlockEntity.CELL)) == corona - 1,
                "The iron is only half spun, and paid for: " + centrifuge.getItem(CentrifugeBlockEntity.OUTPUT));
        centrifuge.setItem(CentrifugeBlockEntity.INPUT, new ItemStack(ModItems.BLOOD_SAMPLE.get()));
        spin(h, centrifuge, CentrifugeBlockEntity.SPIN_TICKS - 5);
        h.assertTrue(centrifuge.getItem(CentrifugeBlockEntity.OUTPUT).isEmpty() && CoronaCellItem.charge(centrifuge.getItem(CentrifugeBlockEntity.CELL)) == corona - 6, "Blood costs what blood costs");
        spin(h, centrifuge, 6);
        h.assertTrue(centrifuge.getItem(CentrifugeBlockEntity.OUTPUT).is(ModItems.ISOLATED_CATALYST.get()), "and comes out in its own time");
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "machines.sift", timeoutTicks = 40)
    public static void looseThingsSpinIntoSmallFinds(GameTestHelper h) {
        var level = h.getLevel();
        var centrifuge = put(h, ModBlocks.CENTRIFUGE.get(), CentrifugeBlockEntity.class);
        for (Item loose : List.of(Items.SAND, Items.RED_SAND, Items.GRAVEL, ModItems.ASH.get())) {
            var spin = CentrifugeBlockEntity.spin(level, new ItemStack(loose));
            h.assertTrue(spin != null && spin.finds().stream().mapToInt(CentrifugeBlockEntity.Find::chance).sum() == 100 && spin.finds().size() <= CentrifugeBlockEntity.OUTPUTS.length,
                    loose + ": its chances add up to all of them, each with a place to go");
            List<Item> may = spin.finds().stream().map(f -> f.makes().getItem()).toList();
            centrifuge.clearContent();
            centrifuge.stock();
            centrifuge.setItem(CentrifugeBlockEntity.INPUT, new ItemStack(loose, 7));
            spin(h, centrifuge, CentrifugeBlockEntity.METAL_TICKS + 1);
            h.assertTrue(centrifuge.getItem(CentrifugeBlockEntity.OUTPUT).isEmpty(), "Seven " + loose + " are too few");
            centrifuge.setItem(CentrifugeBlockEntity.INPUT, new ItemStack(loose, 64));
            spin(h, centrifuge, 8 * CentrifugeBlockEntity.METAL_TICKS + 8);
            int made = 0;
            for (int slot : CentrifugeBlockEntity.OUTPUTS) if (!centrifuge.getItem(slot).isEmpty()) {
                h.assertTrue(may.contains(centrifuge.getItem(slot).getItem()), loose + " made " + centrifuge.getItem(slot));
                made++;
            }
            h.assertTrue(made > 0 && centrifuge.getItem(CentrifugeBlockEntity.INPUT).isEmpty(), "Sixty-four " + loose + " are eight spins: " + centrifuge.getItem(CentrifugeBlockEntity.INPUT) + " left");
        }
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "machines.pod", timeoutTicks = 200)
    public static void aPoweredPodMakesWhoeverStepsInWhole(GameTestHelper h) {
        ServerPlayer p = smith(h);
        var level = h.getLevel();
        BlockPos base = h.absolutePos(AT);
        level.setBlock(base, ModBlocks.CRYOCHAMBER.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(base.above(), ModBlocks.CRYOCHAMBER.get().defaultBlockState().setValue(CryoChamberBlock.HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
        var pod = (CryoChamberBlockEntity) level.getBlockEntity(base);
        h.assertTrue(level.getBlockEntity(base.above()) == null, "Its works are in the lower half");
        h.assertTrue("no_cell".equals(pod.waiting()), "It comes with no cell: " + pod.waiting());
        var top = level.getCapability(Capabilities.EnergyStorage.BLOCK, base.above(), null);
        h.assertTrue(top != null, "A cable on the upper half reaches its battery");
        while (top.receiveEnergy(4_000, false) > 0);
        h.assertTrue(pod.energy().getEnergyStored() == MachinePower.CRYOCHAMBER.capacity(), "It fills: " + pod.energy().getEnergyStored());
        pod.swapCell(CoronaCellItem.full());
        p.setHealth(3);
        p.addEffect(new MobEffectInstance(MobEffects.WITHER, 6000));
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 6000));
        p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 6000));
        CryoChamberService.enter(p, base, 0);
        h.runAfterDelay(CryoChamberBlockEntity.HEALS_IN / 2, () -> {
            h.assertTrue(level.getBlockState(base).getValue(CryoChamberBlock.CHARGED), "It glows while it works");
            h.assertTrue(p.getHealth() < p.getMaxHealth(), "It takes its time: " + p.getHealth());
        });
        h.runAfterDelay(CryoChamberBlockEntity.HEALS_IN + 10, () -> {
            try {
                h.assertTrue(p.getHealth() == p.getMaxHealth(), "Five seconds, and they are whole: " + p.getHealth());
                h.assertTrue(!p.hasEffect(MobEffects.WITHER) && !p.hasEffect(MobEffects.MOVEMENT_SLOWDOWN) && p.hasEffect(MobEffects.DAMAGE_RESISTANCE),
                        "What was bad is gone, what was good is left: " + p.getActiveEffects());
                h.assertTrue(CoronaCellItem.charge(pod.cell()) == CoronaCellItem.MAX - MachinePower.CRYOCHAMBER.corona()
                        && pod.energy().getEnergyStored() == MachinePower.CRYOCHAMBER.capacity() - MachinePower.CRYOCHAMBER.perJob(CryoChamberBlockEntity.HEALS_IN),
                        "One healing's Corona and RF: " + CoronaCellItem.charge(pod.cell()) + ", " + pod.energy().getEnergyStored());
                h.assertTrue(!level.getBlockState(base).getValue(CryoChamberBlock.CHARGED), "Done, it is dark again");
                h.succeed();
            } finally {
                CryoChamberService.release(p);
                gone(p);
                level.removeBlock(base, false);
            }
        });
    }

    @GameTest(template = "rewind_empty", batch = "machines.screens", timeoutTicks = 20)
    public static void theGuardsScreensSeatCellsAndUpgradesAndWorkTheirSwitches(GameTestHelper h) {
        ServerPlayer p = smith(h);
        try {
            var dampener = put(h, ModBlocks.ABILITY_DAMPENER.get(), AbilityDampenerBlockEntity.class);
            var menu = (GuardMenu) dampener.createMenu(1, p.getInventory(), p);
            menu.getSlot(0).set(CoronaCellItem.full());
            h.assertTrue(CoronaCellItem.is(dampener.cell()) && menu.cell() == CoronaCellItem.MAX, "A cell put in its slot is the machine's");
            int before = dampener.radius();
            menu.clickMenuButton(p, GuardMenu.MORE);
            h.assertTrue(dampener.radius() > before && menu.reach() == dampener.radius(), "+ widens the field: " + before + ", " + dampener.radius());
            for (int i = 0; i < 9; i++) menu.clickMenuButton(p, GuardMenu.MORE);
            h.assertTrue(dampener.radius() == 16, "Without upgrades it stops at 16: " + dampener.radius());
            for (int i = 1; i <= 3; i++) menu.getSlot(i).set(new ItemStack(ModItems.DAMPENER_RANGE_UPGRADE.get()));
            h.assertTrue(dampener.upgrades() == 3 && menu.upgrades() == 3, "Three upgrades go in: " + dampener.upgrades());
            for (int i = 0; i < 9; i++) menu.clickMenuButton(p, GuardMenu.MORE);
            h.assertTrue(dampener.radius() == 48, "With three it goes to 48: " + dampener.radius());
            menu.getSlot(3).set(ItemStack.EMPTY);
            h.assertTrue(dampener.upgrades() == 2 && dampener.radius() <= 32, "One taken out, the field is no wider than two allow: " + dampener.radius());
            boolean on = dampener.enabled();
            menu.clickMenuButton(p, GuardMenu.TOGGLE);
            h.assertTrue(dampener.enabled() != on && menu.on() == dampener.enabled(), "The switch switches");
            // The other two share a block entity: seats, a switch that shows the edge, and numbers that fit a data slot.
            for (Block block : List.of(HelixMachines.METEOR_RADAR.get(), HelixMachines.METEOR_DEFLECTOR.get())) {
                var machine = put(h, block, CellMachine.Entity.class);
                var screen = (GuardMenu) machine.createMenu(2, p.getInventory(), p);
                h.assertTrue("no_cell".equals(screen.waiting()), block + " with nothing in it says so: " + screen.waiting());
                machine.stock();
                h.assertTrue(screen.waiting() == null && screen.energy() == 1000 && screen.cell() == CoronaCellItem.MAX, block + " stocked: " + screen.waiting() + ", " + screen.energy());
                int reach = screen.reach();
                p.getInventory().clearContent();
                p.getInventory().setItem(9, new ItemStack(ModItems.DAMPENER_RANGE_UPGRADE.get(), 2));
                screen.quickMoveStack(p, GuardMenu.SLOTS);
                h.assertTrue(machine.upgrades() == 2 && screen.reach() > reach, block + ": two upgrades shift-clicked in reach further: " + reach + ", " + screen.reach());
                screen.clickMenuButton(p, GuardMenu.TOGGLE);
                h.assertTrue(machine.previewing() == screen.on() && machine.previewing(), block + "'s button leaves its edge showing");
            }
            h.succeed();
        } finally { gone(p); }
    }
}

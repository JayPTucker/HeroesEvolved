package com.jayptucker.heroesevolved.dampener;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.grid.GridDisruption;
import com.jayptucker.heroesevolved.harness.LoadedGround;
import com.jayptucker.heroesevolved.helix.CoronaCellItem;
import com.jayptucker.heroesevolved.registry.ModBlocks;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.weapons.PowerWeapons;
import com.jayptucker.heroesevolved.village.VillagerMeltdown;
import net.minecraft.world.entity.npc.Villager;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

/**
 * The Ability Dampener and the Nullifier: a powered projector holds a field where no power answers, pays for it every
 * tick and drops it when it runs dry, is switched off by redstone and killed by an EMP; a dampener round quiets a body
 * for a while; the Nullifier's rounds come out of an RF battery that a projector, any FE machine or an FE charger
 * fills; and a real TaCZ shot dampens what it hits.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class DampenerGameTests {
    private static final BlockPos PYLON = new BlockPos(1, 2, 6);
    private static long lastTick;

    private static ServerPlayer gifted(GameTestHelper h, BlockPos at) {
        ServerPlayer p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "dampener-test"));
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(at)));
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(ModAbilities.PHASING_ID).unlock(ModAbilities.PHASING_ID));
        return p;
    }

    /** A projector at {@link #PYLON} with a four-block field and {@code fe} in its battery. */
    private static AbilityDampenerBlockEntity pylon(GameTestHelper h, int fe) {
        h.setBlock(PYLON, ModBlocks.ABILITY_DAMPENER.get());
        AbilityDampenerBlockEntity field = (AbilityDampenerBlockEntity) h.getBlockEntity(PYLON);
        while (field.radius() != 4) field.cycleRadius();
        field.fill(fe);
        return field;
    }

    @GameTest(template = "rewind_empty", batch = "dampener.field", timeoutTicks = 100)
    public static void aPoweredDampenerSilencesPowersInsideItsField(GameTestHelper h) {
        AbilityDampenerBlockEntity field = pylon(h, DampenerGeometry.CAPACITY);
        ServerPlayer near = gifted(h, PYLON.offset(2, 0, 0));
        ServerPlayer far = gifted(h, PYLON.offset(9, 0, 0));
        h.assertTrue(PowerRules.canAct(near), "(powers work before it spins up)");
        h.runAfterDelay(DampenerGeometry.SPIN_UP + 3, () -> {
            h.assertTrue(field.live(), "Spun up and paid for, the field is live");
            h.assertTrue(Dampening.dampened(near) && !PowerRules.canAct(near), "Two blocks from it, no power answers");
            h.assertTrue(!Dampening.dampened(far) && PowerRules.canAct(far), "Past its edge, powers work");
            h.assertTrue(h.getBlockState(PYLON).getValue(AbilityDampenerBlock.ACTIVE), "It lights up while it runs");
            int before = field.stored();
            h.runAfterDelay(10, () -> {
                int spent = before - field.stored();
                h.assertTrue(spent >= DampenerGeometry.upkeep(4) * 9 && spent <= DampenerGeometry.upkeep(4) * 11,
                        "It burns its upkeep every tick (spent " + spent + " FE in ten ticks)");
                h.succeed();
            });
        });
    }

    /**
     * Trello #226: three Range Upgrades open 24, 32 and 48 blocks in turn, each with its own upkeep and battery; a fourth
     * won't fit. At 48 blocks the field reaches a player 30 blocks off, and each step up to a dearer radius pays a fresh
     * minute of Corona at its rate (1, then 2, 3 and 4), while stepping back down pays nothing more.
     */
    @GameTest(template = "rewind_empty", batch = "dampener.range", timeoutTicks = 200)
    public static void rangeUpgradesOpenWiderFieldsAtTheirOwnCost(GameTestHelper h) {
        AbilityDampenerBlockEntity field = pylon(h, 0);
        h.assertTrue(DampenerGeometry.next(16, field.upgrades()) == 4, "(16 blocks is the most without upgrades)");
        for (int i = 0; i < DampenerGeometry.MAX_UPGRADES; i++) h.assertTrue(field.fitUpgrade(), "Upgrade " + (i + 1) + " fits");
        h.assertTrue(!field.fitUpgrade() && field.upgrades() == 3, "A fourth won't fit");
        h.assertTrue(field.capacity() == 70_000_000, "Each adds 20,000,000 FE of battery: " + field.capacity());
        StringBuilder steps = new StringBuilder();
        for (int i = 0; i < 7; i++) steps.append(field.cycleRadius()).append(' ');
        h.assertTrue(steps.toString().equals("8 12 16 24 32 48 4 "), "The radius steps on through the upgrades: " + steps);
        h.assertTrue(DampenerGeometry.upkeep(24) == 60_000 && DampenerGeometry.upkeep(32) == 150_000 && DampenerGeometry.upkeep(48) == 500_000
                && DampenerGeometry.upkeep(16) == 20_000 && DampenerGeometry.upkeep(4) == 2_000,
                "Each field has its own upkeep, priced for a power plant");
        while (field.radius() != 16) field.cycleRadius();
        field.fill(field.capacity());
        h.assertTrue(field.stored() == 70_000_000, "It fills to its new size");
        ServerPlayer far = gifted(h, PYLON.offset(30, 0, 0));
        h.runAfterDelay(DampenerGeometry.SPIN_UP + 3, () -> {
            h.assertTrue(field.live() && !Dampening.dampened(far), "(at 16 blocks the far player is outside)");
            h.assertTrue(com.jayptucker.heroesevolved.helix.CoronaCellItem.charge(field.cell()) == 99, "16 blocks paid 1 Corona for its minute");
            field.cycleRadius();
            h.runAfterDelay(2, () -> {
                h.assertTrue(com.jayptucker.heroesevolved.helix.CoronaCellItem.charge(field.cell()) == 97, "Stepping up to 24 paid a fresh minute at 2");
                field.cycleRadius();
                field.cycleRadius();
                h.runAfterDelay(2, () -> {
                    h.assertTrue(field.radius() == 48 && Dampening.dampened(far), "At 48 blocks the field reaches 30 blocks off");
                    h.assertTrue(com.jayptucker.heroesevolved.helix.CoronaCellItem.charge(field.cell()) == 93,
                            "and 48 paid its own minute at 4: " + com.jayptucker.heroesevolved.helix.CoronaCellItem.charge(field.cell()));
                    int before = field.stored();
                    h.runAfterDelay(10, () -> {
                        int spent = before - field.stored();
                        h.assertTrue(spent >= 500_000 * 9 && spent <= 500_000 * 11, "48 blocks burns 500,000 FE a tick (spent " + spent + " in ten)");
                        field.cycleRadius();
                        h.runAfterDelay(2, () -> {
                            h.assertTrue(field.radius() == 4 && com.jayptucker.heroesevolved.helix.CoronaCellItem.charge(field.cell()) == 93,
                                    "Stepping back down pays nothing more this minute");
                            h.succeed();
                        });
                    });
                });
            });
        });
    }

    /**
     * The Dampener is priced for a power plant, but a Company raid's pylon burns at its old rate, so the charge it is set
     * down with lasts a raid and an EMP's drain still empties it; and one transfer can carry the widest field's upkeep.
     * (The raid's own pylon is run in {@code RaidGameTests}.)
     */
    @GameTest(template = "rewind_empty", batch = "dampener.range", timeoutTicks = 20)
    public static void aRaidPylonKeepsItsOldRateAndCablesCanFeedTheWidestField(GameTestHelper h) {
        h.assertTrue(DampenerGeometry.MAX_RECEIVE >= DampenerGeometry.upkeep(48), "One transfer can carry 48 blocks' upkeep");
        int radius = com.jayptucker.heroesevolved.company.CompanyGeometry.PYLON_RADIUS;
        int raidFe = com.jayptucker.heroesevolved.company.CompanyGeometry.PYLON_FE;
        h.assertTrue(DampenerGeometry.raidUpkeep(radius) * 20 * 120 <= raidFe, "A raid pylon's charge lasts two minutes or more");
        h.assertTrue(DampenerGeometry.raidUpkeep(radius) < DampenerGeometry.upkeep(radius) / 10, "far below a player's rate");
        h.assertTrue(raidFe <= 250_000, "and an EMP's 250,000 FE drain still empties it");
        h.succeed();
    }

    /**
     * A Company raid's pylon runs on its own charge: it is set down with no Corona Cell, turns a player's cell and Range
     * Upgrade away (both stay in hand), and gone with its raid it leaves nothing behind, not even a cell an older save
     * left in it.
     */
    @GameTest(template = "rewind_empty", batch = "dampener.company", timeoutTicks = 40)
    public static void aRaidPylonTakesNoCellOrUpgradeAndLeavesNothing(GameTestHelper h) {
        h.setBlock(PYLON, ModBlocks.ABILITY_DAMPENER.get());
        AbilityDampenerBlockEntity field = (AbilityDampenerBlockEntity) h.getBlockEntity(PYLON);
        field.deploy(com.jayptucker.heroesevolved.company.CompanyGeometry.PYLON_RADIUS, com.jayptucker.heroesevolved.company.CompanyGeometry.PYLON_FE);
        h.assertTrue(field.company() && field.cell().isEmpty(), "A raid's pylon is set down with no Corona Cell in it");
        ServerPlayer p = gifted(h, PYLON.offset(2, 0, 0));
        BlockPos at = h.absolutePos(PYLON);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false);
        ItemStack spent = CoronaCellItem.empty();
        p.setItemInHand(InteractionHand.MAIN_HAND, spent);
        h.getBlockState(PYLON).useItemOn(spent, h.getLevel(), p, InteractionHand.MAIN_HAND, hit);
        h.assertTrue(field.cell().isEmpty() && spent.getCount() == 1 && CoronaCellItem.charge(spent) == 0,
                "It turns a spent cell away and gives no full one for it");
        ItemStack upgrade = new ItemStack(ModItems.DAMPENER_RANGE_UPGRADE.get());
        p.setItemInHand(InteractionHand.MAIN_HAND, upgrade);
        h.getBlockState(PYLON).useItemOn(upgrade, h.getLevel(), p, InteractionHand.MAIN_HAND, hit);
        h.assertTrue(field.upgrades() == 0 && upgrade.getCount() == 1, "It turns a Range Upgrade away, and it stays in hand");
        // A pylon saved before that rule still holds the full cell it was set down with.
        field.swapCell(CoronaCellItem.full());
        // No raid owns it, so on its next tick it takes itself away, as it does when its raid ends.
        h.runAfterDelay(3, () -> {
            h.assertTrue(h.getLevel().getBlockState(at).isAir(), "With no raid left it goes");
            var left = h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(3));
            h.assertTrue(left.isEmpty(), "and leaves nothing behind: " + left.stream().map(ItemEntity::getItem).toList());
            h.succeed();
        });
    }

    /** Trello #226: broken, a Dampener keeps its fitted upgrades in its item with its charge, and placed again has them. */
    @GameTest(template = "rewind_empty", batch = "dampener.range", timeoutTicks = 40)
    public static void aBrokenDampenerKeepsItsUpgrades(GameTestHelper h) {
        AbilityDampenerBlockEntity field = pylon(h, 0);
        field.fitUpgrade();
        field.fitUpgrade();
        field.fill(25_000_000);
        var drops = Block.getDrops(h.getBlockState(PYLON), h.getLevel(), h.absolutePos(PYLON), field);
        ItemStack item = drops.stream().filter(s -> s.is(ModItems.ABILITY_DAMPENER.get())).findFirst().orElse(ItemStack.EMPTY);
        h.assertTrue(item.getOrDefault(ModItems.DAMPENER_UPGRADES.get(), 0) == 2, "The dropped item carries its two upgrades");
        h.assertTrue(item.getOrDefault(ModItems.STORED_ENERGY.get(), 0) == 25_000_000, "and all its charge, past the plain battery's size");
        BlockPos again = PYLON.offset(3, 0, 0);
        h.setBlock(again, ModBlocks.ABILITY_DAMPENER.get());
        AbilityDampenerBlockEntity placed = (AbilityDampenerBlockEntity) h.getBlockEntity(again);
        placed.applyComponentsFromItemStack(item);
        h.assertTrue(placed.upgrades() == 2 && placed.capacity() == 50_000_000 && placed.stored() == 25_000_000,
                "Placed again, it has them: " + placed.upgrades() + " upgrades, " + placed.stored() + " / " + placed.capacity());
        StringBuilder steps = new StringBuilder();
        for (int i = 0; i < 6; i++) steps.append(placed.cycleRadius()).append(' ');
        h.assertTrue(steps.toString().equals("12 16 24 32 4 8 "), "Two upgrades open 24 and 32, not 48: " + steps);
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "dampener.power", timeoutTicks = 100)
    public static void aDampenerWithoutEnoughPowerDropsItsField(GameTestHelper h) {
        int ticks = DampenerGeometry.SPIN_UP + 10;
        AbilityDampenerBlockEntity field = pylon(h, DampenerGeometry.upkeep(4) * ticks);
        ServerPlayer near = gifted(h, PYLON.offset(2, 0, 0));
        h.runAfterDelay(DampenerGeometry.SPIN_UP + 3, () -> {
            h.assertTrue(Dampening.dampened(near), "(the field is up while the charge lasts)");
            h.runAfterDelay(15, () -> {
                h.assertTrue(field.stored() < DampenerGeometry.upkeep(4) && !field.live(), "Out of RF, the field drops");
                h.assertTrue(!Dampening.dampened(near) && PowerRules.canAct(near), "...and powers come back");
                h.assertTrue(!h.getBlockState(PYLON).getValue(AbilityDampenerBlock.ACTIVE), "It goes dark");
                h.succeed();
            });
        });
    }

    @GameTest(template = "rewind_empty", batch = "dampener.switch", timeoutTicks = 100)
    public static void redstoneAndTheSwitchTurnItOff(GameTestHelper h) {
        AbilityDampenerBlockEntity field = pylon(h, DampenerGeometry.CAPACITY);
        ServerPlayer near = gifted(h, PYLON.offset(2, 0, 0));
        h.runAfterDelay(DampenerGeometry.SPIN_UP + 3, () -> {
            h.assertTrue(Dampening.dampened(near), "(on first)");
            h.setBlock(PYLON.above(), Blocks.REDSTONE_BLOCK);
            h.runAfterDelay(2, () -> {
                h.assertTrue(!field.live() && !Dampening.dampened(near), "A redstone signal switches it off");
                h.setBlock(PYLON.above(), Blocks.AIR);
                field.toggle();
                h.runAfterDelay(DampenerGeometry.SPIN_UP + 3, () -> {
                    h.assertTrue(!field.enabled() && !field.live(), "Switched off by hand, it stays off with no signal");
                    field.toggle();
                    h.runAfterDelay(DampenerGeometry.SPIN_UP + 3, () -> {
                        h.assertTrue(field.live() && Dampening.dampened(near), "Switched back on, it spins up again");
                        h.succeed();
                    });
                });
            });
        });
    }

    @GameTest(template = "rewind_empty", batch = "dampener.emp", timeoutTicks = 100)
    public static void anEmpKillsTheField(GameTestHelper h) {
        AbilityDampenerBlockEntity field = pylon(h, 100_000);
        ServerPlayer near = gifted(h, PYLON.offset(2, 0, 0));
        h.runAfterDelay(DampenerGeometry.SPIN_UP + 3, () -> {
            h.assertTrue(Dampening.dampened(near), "(on first)");
            int before = field.stored();
            GridDisruption.emp(null, h.getLevel(), h.absolutePos(PYLON.offset(3, 0, 0)), 8, 40);
            h.runAfterDelay(2, () -> {
                try {
                    h.assertTrue(field.stored() < before, "The pulse drains its battery");
                    h.assertTrue(!field.live() && !Dampening.dampened(near) && PowerRules.canAct(near), "...and the stalled projector drops its field");
                    h.succeed();
                } finally {
                    GridDisruption.clear();
                }
            });
        });
    }

    @GameTest(template = "rewind_empty", batch = "dampener.round", timeoutTicks = 260)
    public static void aDampenerRoundQuietsAPowerForAWhile(GameTestHelper h) {
        ServerPlayer p = gifted(h, new BlockPos(5, 2, 5));
        Pig pig = h.spawn(EntityType.PIG, new BlockPos(7, 2, 7));
        h.assertTrue(PowerRules.canAct(p), "(powers work first)");
        int ticks = Dampening.strike(null, p, p.position());
        int pigTicks = Dampening.strike(null, pig, pig.position());
        h.assertTrue(ticks == DampenerGeometry.ROUND_TICKS && ticks == 160, "A round holds a player for eight seconds");
        h.assertTrue(pigTicks == ticks && pig.getEffect(ModItems.DAMPENED).getDuration() == ticks, "...and anything else exactly as long");
        h.assertTrue(Dampening.struck(p) && Dampening.dampened(p) && !PowerRules.canAct(p), "Struck, no power answers");
        h.assertTrue(Dampening.struck(pig), "It marks anything it hits");
        p.removeEffectsCuredBy(net.neoforged.neoforge.common.EffectCures.MILK);
        h.assertTrue(Dampening.struck(p), "Milk doesn't wash it out");
        Dampening.strike(null, p, p.position());
        h.assertTrue(p.getEffect(ModItems.DAMPENED).getDuration() == DampenerGeometry.ROUND_TICKS, "A second round refreshes the time, not adds to it");
        // The test player isn't in the level, so its effects don't tick: the pig shows the hold wearing off.
        h.runAfterDelay(DampenerGeometry.ROUND_TICKS + 5, () -> {
            h.assertTrue(!Dampening.struck(pig) && !Dampening.dampened(pig), "It wears off");
            p.removeEffect(ModItems.DAMPENED);
            h.assertTrue(PowerRules.canAct(p), "...and with it gone, the power comes back");
            pig.discard();
            h.succeed();
        });
    }

    @GameTest(template = "rewind_empty", batch = "dampener.battery")
    public static void theNullifiersRoundsComeFromItsRfBattery(GameTestHelper h) {
        h.assertTrue(PowerWeapons.available(), "The TaCZ link is up");
        ItemStack gun = PowerWeapons.gun(PowerWeapons.DAMPENER_GUN);
        h.assertTrue(Nullifier.is(gun) && PowerWeapons.rounds(gun) >= DampenerGeometry.MAGAZINE, "TaCZ makes a loaded Nullifier");
        h.assertTrue(PowerWeapons.reserve(gun) == 0, "It has a battery (TaCZ's internal reserve) and it starts empty");
        int took = Nullifier.receive(gun, DampenerGeometry.FE_PER_ROUND * 2 + 1_000, false);
        h.assertTrue(took == DampenerGeometry.FE_PER_ROUND * 2 + 1_000 && Nullifier.rounds(gun) == 2, "RF becomes rounds");
        Nullifier.receive(gun, DampenerGeometry.FE_PER_ROUND - 1_000, false);
        h.assertTrue(Nullifier.rounds(gun) == 3, "Part-made rounds are kept until the next charge finishes them");
        Nullifier.receive(gun, Integer.MAX_VALUE, false);
        h.assertTrue(Nullifier.rounds(gun) == DampenerGeometry.BATTERY_ROUNDS, "The battery fills, and stops at " + DampenerGeometry.BATTERY_ROUNDS);

        ItemStack fresh = PowerWeapons.gun(PowerWeapons.DAMPENER_GUN);
        IEnergyStorage storage = fresh.getCapability(Capabilities.EnergyStorage.ITEM);
        h.assertTrue(storage != null && storage.canReceive(), "Any RF charger sees the gun as a Forge Energy item");
        int pushed = 0;
        for (int i = 0; i < 40; i++) pushed += storage.receiveEnergy(DampenerGeometry.GUN_MAX_RECEIVE * 4, false);
        h.assertTrue(Nullifier.rounds(fresh) == DampenerGeometry.BATTERY_ROUNDS && pushed == DampenerGeometry.BATTERY_ROUNDS * DampenerGeometry.FE_PER_ROUND,
                "A charger fills it through the capability (" + Nullifier.rounds(fresh) + " rounds)");
        h.assertTrue(PowerWeapons.gun(PowerWeapons.TASER).getCapability(Capabilities.EnergyStorage.ITEM) == null, "Other TaCZ guns hold no RF");

        Pig pig = h.spawn(EntityType.PIG, new BlockPos(5, 2, 5));
        pig.setItemSlot(EquipmentSlot.MAINHAND, fresh);
        long drained = GridDisruption.drainCarried(pig, 1_000_000);
        h.assertTrue(drained > 0 && Nullifier.rounds(pig.getMainHandItem()) < DampenerGeometry.BATTERY_ROUNDS, "An EMP drains the battery like any other");
        pig.discard();
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "dampener.charge")
    public static void aDampenerChargesTheGunAndKeepsItsChargeWhenBroken(GameTestHelper h) {
        AbilityDampenerBlockEntity field = pylon(h, 100_000);
        ServerPlayer p = gifted(h, PYLON.offset(1, 0, 0));
        ItemStack gun = PowerWeapons.gun(PowerWeapons.DAMPENER_GUN);
        int moved = Nullifier.charge(p, gun, h.absolutePos(PYLON));
        h.assertTrue(moved == DampenerGeometry.MAX_EXTRACT && Nullifier.rounds(gun) == DampenerGeometry.MAX_EXTRACT / DampenerGeometry.FE_PER_ROUND,
                "One use draws up to " + DampenerGeometry.MAX_EXTRACT + " FE from the projector into the gun (moved " + moved + ")");
        h.assertTrue(field.stored() == 100_000 - moved, "...and the projector loses exactly that");

        var drops = Block.getDrops(h.getBlockState(PYLON), h.getLevel(), h.absolutePos(PYLON), field);
        h.assertTrue(drops.size() == 1 && drops.getFirst().is(ModItems.ABILITY_DAMPENER.get())
                && drops.getFirst().getOrDefault(ModItems.STORED_ENERGY.get(), 0) == field.stored(), "Broken, it keeps its charge in the item");
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "dampener.pack")
    public static void theNullifierIsAtTheGunSmithTable(GameTestHelper h) {
        h.assertTrue(!PowerWeapons.ammo(PowerWeapons.DAMPENER_ROUND, 1).isEmpty(), "TaCZ knows the dampener round");
        var recipes = h.getLevel().getRecipeManager();
        var gun = recipes.byKey(ResourceLocation.fromNamespaceAndPath("heroesevolved", "gun/dampener_gun"));
        h.assertTrue(gun.isPresent() && gun.get().value().getType().toString().contains("gun_smith_table"), "The Nullifier is crafted at the gun smith table");
        h.assertTrue(recipes.byKey(ResourceLocation.fromNamespaceAndPath("heroesevolved", "ammo/dampener_round")).isEmpty(),
                "Its rounds have no recipe: they come from the battery");
        h.assertTrue(recipes.byKey(ResourceLocation.fromNamespaceAndPath("heroesevolved", "ability_dampener")).isPresent(), "The projector has a recipe");
        h.succeed();
    }

    /**
     * A real Nullifier shot at a villager in a meltdown switches his gift off and the heat goes out of him (Trello,
     * December 2026: it did nothing).
     */
    @GameTest(template = "rewind_empty", batch = "dampener.meltdown", timeoutTicks = 200)
    public static void aRealNullifierShotEndsAMeltdown(GameTestHelper h) {
        Villager him = h.spawn(EntityType.VILLAGER, new BlockPos(7, 2, 3));
        him.setPersistenceRequired();
        him.setNoAi(true);
        VillagerMeltdown.Meltdown m = VillagerMeltdown.start(him, 4000);
        h.assertTrue(m != null && VillagerMeltdown.critical(him), "He is melting down");
        ArmorStand stand = h.spawn(EntityType.ARMOR_STAND, new BlockPos(2, 2, 3));
        stand.setItemSlot(EquipmentSlot.MAINHAND, PowerWeapons.gun(PowerWeapons.DAMPENER_GUN));
        PowerWeapons.draw(stand);
        h.onEachTick(() -> {
            long wait = 50 - (System.currentTimeMillis() - lastTick);
            if (wait > 0 && wait <= 50) try { Thread.sleep(wait); } catch (InterruptedException ignored) { Thread.currentThread().interrupt(); }
            lastTick = System.currentTimeMillis();
            if (VillagerMeltdown.critical(him) && stand.tickCount > 12 && stand.tickCount % 5 == 0) {
                if (PowerWeapons.rounds(stand.getMainHandItem()) <= 1) PowerWeapons.reload(stand.getMainHandItem());
                PowerWeapons.fire(stand, him.getBoundingBox().getCenter());
            }
        });
        h.succeedWhen(() -> {
            h.assertFalse(VillagerMeltdown.critical(him), "A Nullifier round switches his gift off and the heat goes out of him");
            h.assertTrue(him.isAlive(), "and he lives");
            VillagerMeltdown.cancel(him);
            stand.discard();
            him.discard();
        });
    }

    @GameTest(template = "rewind_empty", batch = "dampener.shot", timeoutTicks = 160)
    public static void aRealNullifierShotDampensItsTarget(GameTestHelper h) {
        Pig pig = h.spawn(EntityType.PIG, new BlockPos(7, 2, 3));
        pig.setPersistenceRequired();
        pig.setNoAi(true);
        ArmorStand stand = h.spawn(EntityType.ARMOR_STAND, new BlockPos(2, 2, 3));
        stand.setItemSlot(EquipmentSlot.MAINHAND, PowerWeapons.gun(PowerWeapons.DAMPENER_GUN));
        PowerWeapons.draw(stand);
        // TaCZ times shots in real milliseconds: hold each tick to 50 ms.
        h.onEachTick(() -> {
            long wait = 50 - (System.currentTimeMillis() - lastTick);
            if (wait > 0 && wait <= 50) try { Thread.sleep(wait); } catch (InterruptedException ignored) { Thread.currentThread().interrupt(); }
            lastTick = System.currentTimeMillis();
            if (stand.tickCount > 12 && stand.tickCount % 5 == 0 && !Dampening.struck(pig)) {
                if (PowerWeapons.rounds(stand.getMainHandItem()) <= 1) PowerWeapons.reload(stand.getMainHandItem());
                PowerWeapons.fire(stand, pig.getBoundingBox().getCenter());
            }
        });
        h.succeedWhen(() -> {
            h.assertTrue(Dampening.struck(pig), "A Nullifier round dampens what it hits");
            stand.discard();
            pig.discard();
        });
    }

    /**
     * A real Nullifier shot at a gifted mob (a renegade with a power) switches its power off: it is struck, it can't
     * start a move, and a windup under way breaks (Trello, December 2026: Nullifiers did nothing to powered mobs).
     */
    @GameTest(template = "rewind_empty", batch = "dampener.gifted", timeoutTicks = 200)
    public static void aRealNullifierShotSilencesAGiftedMob(GameTestHelper h) {
        net.minecraft.world.entity.monster.Pillager mob = h.spawn(EntityType.PILLAGER, new BlockPos(7, 2, 3));
        mob.getPersistentData().putBoolean(com.jayptucker.heroesevolved.gifted.GiftedMobs.ROLLED, true);
        mob.setNoAi(true);
        com.jayptucker.heroesevolved.gifted.GiftedMob g = com.jayptucker.heroesevolved.gifted.GiftedMobs.bestow(mob, ModAbilities.PHASING_ID,
                com.jayptucker.heroesevolved.gifted.Rarity.RARE, true, com.jayptucker.heroesevolved.gifted.Gift.Origin.ADMIN, null, "Test Renegade");
        ArmorStand stand = h.spawn(EntityType.ARMOR_STAND, new BlockPos(2, 2, 3));
        stand.setItemSlot(EquipmentSlot.MAINHAND, PowerWeapons.gun(PowerWeapons.DAMPENER_GUN));
        PowerWeapons.draw(stand);
        h.onEachTick(() -> {
            long wait = 50 - (System.currentTimeMillis() - lastTick);
            if (wait > 0 && wait <= 50) try { Thread.sleep(wait); } catch (InterruptedException ignored) { Thread.currentThread().interrupt(); }
            lastTick = System.currentTimeMillis();
            if (stand.tickCount > 12 && stand.tickCount % 5 == 0 && !Dampening.struck(mob)) {
                if (PowerWeapons.rounds(stand.getMainHandItem()) <= 1) PowerWeapons.reload(stand.getMainHandItem());
                PowerWeapons.fire(stand, mob.getBoundingBox().getCenter());
            }
        });
        h.succeedWhen(() -> {
            h.assertTrue(mob.isAlive(), "The mob lives");
            h.assertTrue(Dampening.struck(mob), "A Nullifier round reaches a gifted mob");
            h.assertTrue(Dampening.dampened(mob) && !g.ready(), "and its power is off: it can't start a move");
            com.jayptucker.heroesevolved.gifted.GiftedMobs.cleanse(mob);
            stand.discard();
            mob.discard();
        });
    }

    // ------------------------------------------------------------------
    // The Longshot (Trello #206): the Nullifier as a sniper rifle
    // ------------------------------------------------------------------

    @GameTest(template = "rewind_empty", batch = "dampener.longshot")
    public static void theLongshotIsANullifierWithAHeavierRound(GameTestHelper h) {
        ItemStack gun = PowerWeapons.gun(PowerWeapons.DAMPENER_SNIPER);
        h.assertTrue(Nullifier.is(gun) && Nullifier.isLongshot(gun) && PowerWeapons.rounds(gun) >= DampenerGeometry.SNIPER_MAGAZINE,
                "TaCZ makes a loaded Longshot, and it counts as a dampener gun");
        h.assertTrue(!Nullifier.isLongshot(PowerWeapons.gun(PowerWeapons.DAMPENER_GUN)), "The pistol is not the Longshot");
        h.assertTrue(PowerWeapons.reserve(gun) == 0, "It has its own battery, empty at first");
        Nullifier.receive(gun, DampenerGeometry.SNIPER_FE_PER_ROUND * 2 + 1_000, false);
        h.assertTrue(Nullifier.rounds(gun) == 2, "A Longshot round costs " + DampenerGeometry.SNIPER_FE_PER_ROUND + " FE");
        IEnergyStorage storage = gun.getCapability(Capabilities.EnergyStorage.ITEM);
        h.assertTrue(storage != null, "Any RF charger sees it as a Forge Energy item");
        for (int i = 0; i < 40; i++) storage.receiveEnergy(DampenerGeometry.GUN_MAX_RECEIVE * 4, false);
        h.assertTrue(Nullifier.rounds(gun) == DampenerGeometry.SNIPER_BATTERY_ROUNDS && Nullifier.batteryRounds(gun) == DampenerGeometry.SNIPER_BATTERY_ROUNDS
                        && storage.getEnergyStored() == DampenerGeometry.SNIPER.capacity(),
                "Its battery fills at " + DampenerGeometry.SNIPER_BATTERY_ROUNDS + " rounds (" + Nullifier.rounds(gun) + ")");
        h.assertTrue(DampenerGeometry.SNIPER.capacity() == DampenerGeometry.PISTOL.capacity(), "The same battery as the pistol, half as many rounds");
        h.assertTrue(Nullifier.longshot().isEmpty() == false && Nullifier.rounds(Nullifier.longshot()) == DampenerGeometry.SNIPER_BATTERY_ROUNDS,
                "The creative tab's Longshot comes charged");

        pylon(h, 100_000);
        ServerPlayer p = gifted(h, PYLON.offset(1, 0, 0));
        ItemStack fresh = PowerWeapons.gun(PowerWeapons.DAMPENER_SNIPER);
        int moved = Nullifier.charge(p, fresh, h.absolutePos(PYLON));
        h.assertTrue(moved == DampenerGeometry.MAX_EXTRACT && Nullifier.rounds(fresh) == DampenerGeometry.MAX_EXTRACT / DampenerGeometry.SNIPER_FE_PER_ROUND,
                "A projector charges it like the pistol (moved " + moved + ")");

        var recipe = h.getLevel().getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath("heroesevolved", "gun/dampener_sniper"));
        h.assertTrue(recipe.isPresent() && recipe.get().value().getType().toString().contains("gun_smith_table"), "The Longshot is crafted at the gun smith table");
        h.succeed();
    }

    /**
     * A real Longshot shot, down its scope, dampens a pig 100 blocks away; the pistol's rounds never reach a second pig
     * at the same distance. Above the arena's lid, with the chunks between held loaded. (At 64 blocks the pistol's drop
     * under that pig's feet by a finger's width, and about one in eight hit it: TaCZ sends bullets off at twice the
     * speed in a gun's own file, so they last some 90 blocks.)
     */
    @GameTest(template = "rewind_empty", batch = "dampener.longshot.range", timeoutTicks = 400)
    public static void aRealLongshotDampensFarBeyondThePistolsReach(GameTestHelper h) {
        int far = 100;
        var level = h.getLevel();
        BlockPos a = h.absolutePos(new BlockPos(0, 12, 0)), b = h.absolutePos(new BlockPos(far + 6, 12, 12));
        LoadedGround.hold(h, net.minecraft.world.level.ChunkPos.rangeClosed(new net.minecraft.world.level.ChunkPos(a), new net.minecraft.world.level.ChunkPos(b))
                .map(c -> c.getMiddleBlockPosition(a.getY())).toArray(BlockPos[]::new));
        Pig target = floating(h, EntityType.PIG.create(level), new BlockPos(2 + far, 12, 3));
        Pig control = floating(h, EntityType.PIG.create(level), new BlockPos(2 + far, 12, 9));
        ArmorStand sniper = floating(h, EntityType.ARMOR_STAND.create(level), new BlockPos(2, 12, 3));
        ArmorStand pistol = floating(h, EntityType.ARMOR_STAND.create(level), new BlockPos(2, 12, 9));
        sniper.setItemSlot(EquipmentSlot.MAINHAND, PowerWeapons.gun(PowerWeapons.DAMPENER_SNIPER));
        pistol.setItemSlot(EquipmentSlot.MAINHAND, PowerWeapons.gun(PowerWeapons.DAMPENER_GUN));
        PowerWeapons.draw(sniper);
        PowerWeapons.draw(pistol);
        int[] pistolShots = {0};
        h.onEachTick(() -> {
            long wait = 50 - (System.currentTimeMillis() - lastTick);
            if (wait > 0 && wait <= 50) try { Thread.sleep(wait); } catch (InterruptedException ignored) { Thread.currentThread().interrupt(); }
            lastTick = System.currentTimeMillis();
            if (sniper.tickCount == 14) { PowerWeapons.aim(sniper, true); PowerWeapons.aim(pistol, true); }
            if (sniper.tickCount > 30 && !Dampening.struck(target)) {
                if (PowerWeapons.rounds(sniper.getMainHandItem()) <= 1) PowerWeapons.reload(sniper.getMainHandItem());
                if ("NEED_BOLT".equals(PowerWeapons.fire(sniper, target.getBoundingBox().getCenter()))) PowerWeapons.bolt(sniper);
            }
            if (pistol.tickCount > 30 && pistol.tickCount % 5 == 0) {
                if (PowerWeapons.rounds(pistol.getMainHandItem()) <= 1) PowerWeapons.reload(pistol.getMainHandItem());
                if ("SUCCESS".equals(PowerWeapons.fire(pistol, control.getBoundingBox().getCenter()))) pistolShots[0]++;
            }
        });
        h.succeedWhen(() -> {
            h.assertTrue(Dampening.struck(target), "A Longshot round dampens a pig " + far + " blocks away");
            h.assertTrue(pistolShots[0] >= 10, "(the pistol has fired ten times: " + pistolShots[0] + ")");
            h.assertFalse(Dampening.struck(control), "The pistol's rounds fall short at " + far + " blocks");
            target.discard(); control.discard(); sniper.discard(); pistol.discard();
        });
    }

    /** {@code entity} placed at {@code at} with no gravity and no AI, so it hangs where the shot is aimed. */
    private static <T extends net.minecraft.world.entity.LivingEntity> T floating(GameTestHelper h, T entity, BlockPos at) {
        entity.moveTo(Vec3.atBottomCenterOf(h.absolutePos(at)));
        entity.setNoGravity(true);
        if (entity instanceof net.minecraft.world.entity.Mob mob) { mob.setNoAi(true); mob.setPersistenceRequired(); }
        h.getLevel().addFreshEntity(entity);
        return entity;
    }
}

package com.jayptucker.heroesevolved.helix;

import com.jayptucker.heroesevolved.capture.CaptureGameTests;
import com.jayptucker.heroesevolved.harness.LoadedGround;
import com.jayptucker.heroesevolved.hazard.SuitFabricatorBlockEntity;
import com.jayptucker.heroesevolved.hazard.SuitFabricatorMenu;
import com.jayptucker.heroesevolved.hazard.SuitItems;
import com.jayptucker.heroesevolved.hazard.SuitPatterns;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Eclipse armour (Trello #247): pressed at the Suit Fabricator from Helix Plates over a netherite piece that keeps its
 * enchantments; its Corona soaks blows before health and lets hazards, hunger and drowning through; the eclipsed sun
 * fills it under open sky only, one piece at a time; a Corona Cell pours into it; lightning tops it up to half, and
 * only for the caster's own side. While the cuirass (its Nether Star) is charged, the set lengthens the stamina bar and
 * strengthens powers, not plain weapons.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class EclipseArmourGameTests {
    private static final EquipmentSlot[] SLOTS = EclipseArmour.ORDER;

    private static void dress(LivingEntity body, boolean charged) {
        var pieces = new net.minecraft.world.item.Item[] {HelixItems.ECLIPSE_HELM.get(), HelixItems.ECLIPSE_CUIRASS.get(),
                HelixItems.ECLIPSE_GREAVES.get(), HelixItems.ECLIPSE_SABATONS.get()};
        for (int i = 0; i < SLOTS.length; i++)
            body.setItemSlot(SLOTS[i], charged ? EclipseArmour.charged(pieces[i]) : new ItemStack(pieces[i]));
    }

    private static ArmorStand stand(GameTestHelper h, BlockPos at) {
        ArmorStand stand = EntityType.ARMOR_STAND.create(h.getLevel());
        stand.moveTo(Vec3.atBottomCenterOf(h.absolutePos(at)));
        h.getLevel().addFreshEntity(stand);
        return stand;
    }

    private static void gone(Entity... bodies) {
        for (Entity e : bodies) {
            if (e == null) continue;
            if (e instanceof ServerPlayer p) p.serverLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED);
            else e.discard();
        }
    }

    private static int pattern(String id) {
        for (int i = 0; i < SuitPatterns.all().size(); i++) if (SuitPatterns.all().get(i).id.equals(id)) return i;
        throw new AssertionError("no pattern " + id);
    }

    @GameTest(template = "rewind_empty", batch = "helix.eclipse_armour.fabricator", timeoutTicks = 20)
    public static void theFabricatorPlatesANetheritePieceAndItKeepsItsEnchantments(GameTestHelper h) {
        ServerPlayer smith = CaptureGameTests.player(h, new BlockPos(2, 2, 2), "Smith");
        BlockPos at = h.absolutePos(new BlockPos(5, 2, 5));
        var level = h.getLevel();
        try {
            level.setBlockAndUpdate(at, SuitItems.SUIT_FABRICATOR.get().defaultBlockState());
            var bench = (SuitFabricatorBlockEntity) level.getBlockEntity(at);
            bench.charge();
            SuitFabricatorMenu menu = (SuitFabricatorMenu) bench.createMenu(0, smith.getInventory(), smith);
            ItemStack chest = new ItemStack(Items.NETHERITE_CHESTPLATE);
            chest.enchant(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.PROTECTION), 4);
            chest.setDamageValue(50);
            bench.setItem(0, chest);
            bench.setItem(1, new ItemStack(HelixItems.HELIX_PLATE.get(), 3));
            menu.clickMenuButton(smith, pattern("eclipse_cuirass"));
            h.assertTrue("materials".equals(menu.wants()), "Three plates are one short of a cuirass: " + menu.wants());
            bench.setItem(1, new ItemStack(HelixItems.HELIX_PLATE.get(), 5));
            h.assertTrue("materials".equals(menu.wants()), "Without a Nether Star there is no cuirass: " + menu.wants());
            bench.setItem(2, new ItemStack(Items.NETHER_STAR));
            h.assertTrue(menu.clickMenuButton(smith, SuitFabricatorMenu.PRESS), "With one there is: " + menu.wants());
            for (int i = 0; i < SuitFabricatorBlockEntity.PRESS_TICKS; i++) SuitFabricatorBlockEntity.serverTick(level, at, bench.getBlockState(), bench);
            ItemStack made = bench.getItem(SuitFabricatorMenu.RESULT);
            var protection = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.PROTECTION);
            h.assertTrue(made.is(HelixItems.ECLIPSE_CUIRASS.get()), "Four plates over a netherite chestplate: an Eclipse Chestplate (" + made + ")");
            h.assertTrue(made.getEnchantmentLevel(protection) == 4 && made.getDamageValue() == 50,
                    "It keeps the chestplate's Protection IV and its wear: " + made.getEnchantments() + ", " + made.getDamageValue());
            h.assertTrue(EclipseArmour.charge(made) == 0, "It comes out dormant");
            h.assertTrue(bench.getItem(0).isEmpty() && bench.getItem(1).getCount() == 1 && bench.getItem(2).isEmpty(),
                    "Pressing it uses the chestplate, four plates and the star: " + bench.getItem(1) + ", " + bench.getItem(2));
            bench.setItem(SuitFabricatorMenu.RESULT, ItemStack.EMPTY);
            menu.clickMenuButton(smith, pattern("eclipse_helm"));
            bench.setItem(0, new ItemStack(Items.DIAMOND_HELMET));
            bench.setItem(1, new ItemStack(HelixItems.HELIX_PLATE.get(), 2));
            h.assertTrue("materials".equals(menu.wants()), "Only netherite takes the plates");
            h.succeed();
        } finally { gone(smith); level.removeBlock(at, false); }
    }

    @GameTest(template = "rewind_empty", batch = "helix.eclipse_armour.soak", timeoutTicks = 20)
    public static void itsCoronaSoaksBlowsBeforeHealthButNotHungerOrHazards(GameTestHelper h) {
        ServerPlayer p = CaptureGameTests.player(h, new BlockPos(3, 2, 3), "Wearer");
        var level = h.getLevel();
        try {
            dress(p, true);
            h.assertTrue(EclipseArmour.charge(p) == EclipseArmour.SET, "A charged set holds " + EclipseArmour.SET);
            p.hurt(level.damageSources().magic(), 6);
            h.assertTrue(p.getHealth() == p.getMaxHealth() && EclipseArmour.charge(p) == EclipseArmour.SET - 6,
                    "Six damage spends six Corona and no health: " + p.getHealth() + ", " + EclipseArmour.charge(p));
            h.assertTrue(EclipseArmour.charge(p.getItemBySlot(EquipmentSlot.CHEST)) == EclipseArmour.CUIRASS - 6,
                    "It is taken from the fullest piece first");
            p.invulnerableTime = 0;
            p.hurt(level.damageSources().starve(), 2);
            h.assertTrue(p.getHealth() == p.getMaxHealth() - 2 && EclipseArmour.charge(p) == EclipseArmour.SET - 6,
                    "Hunger goes straight through: " + p.getHealth());
            p.invulnerableTime = 0;
            p.hurt(com.jayptucker.heroesevolved.hazard.HazardDamage.source(level, com.jayptucker.heroesevolved.hazard.HazardDamage.MELTDOWN), 2);
            h.assertTrue(EclipseArmour.charge(p) == EclipseArmour.SET - 6, "So does meltdown heat: a suit's job, not a blow's");
            p.invulnerableTime = 0;
            float before = p.getHealth();
            p.hurt(com.jayptucker.heroesevolved.energy.OverexertionService.source(p), 3);
            h.assertTrue(EclipseArmour.charge(p) == EclipseArmour.SET - 6 && p.getHealth() < before,
                    "And over-exertion: the body pays, and the Corona isn't burnt for it: " + EclipseArmour.charge(p));
            EclipseArmourCommands.drain(p);
            for (EquipmentSlot slot : SLOTS) EclipseArmour.set(p.getItemBySlot(slot), 0);
            EclipseArmour.set(p.getItemBySlot(EquipmentSlot.HEAD), 3);
            p.setHealth(p.getMaxHealth());
            p.invulnerableTime = 0;
            p.hurt(level.damageSources().magic(), 6);
            h.assertTrue(EclipseArmour.charge(p) == 0 && Math.abs(p.getHealth() - (p.getMaxHealth() - 3)) < 1.0E-3,
                    "With three left it soaks three and the rest lands: " + p.getHealth());
            h.succeed();
        } finally { gone(p); }
    }

    @GameTest(template = "rewind_empty", batch = "helix.eclipse_armour.eclipse", timeoutTicks = 60)
    public static void theEclipsedSunFillsItUnderOpenSkyOnlyOnePieceAtATime(GameTestHelper h) {
        ServerPlayer watcher = CaptureGameTests.player(h, new BlockPos(1, 2, 1), "Watcher");
        ArmorStand stand = stand(h, new BlockPos(5, 2, 5));
        var level = h.getLevel();
        BlockPos roof = h.absolutePos(new BlockPos(5, 5, 5));
        dress(stand, false);
        for (int s = 0; s < 10; s++) EclipseArmour.eclipse(level);
        h.assertTrue(EclipseArmour.charge(stand.getItemBySlot(EquipmentSlot.HEAD)) == EclipseArmour.HELM
                        && EclipseArmour.charge(stand.getItemBySlot(EquipmentSlot.CHEST)) == 0,
                "Ten seconds of totality fill the helm and nothing else yet: " + EclipseArmour.charge(stand));
        EclipseArmour.eclipse(level);
        h.assertTrue(EclipseArmour.charge(stand.getItemBySlot(EquipmentSlot.CHEST)) == EclipseArmour.PER_SECOND,
                "Then the cuirass starts");
        level.setBlockAndUpdate(roof, Blocks.STONE.defaultBlockState());
        LoadedGround.lit(h, roof);
        h.runAfterDelay(10, () -> {
            try {
                int before = EclipseArmour.charge(stand);
                for (int s = 0; s < 5; s++) EclipseArmour.eclipse(level);
                h.assertTrue(EclipseArmour.charge(stand) == before, "Under a roof it drinks nothing");
                level.removeBlock(roof, false);
                LoadedGround.lit(h, roof);
            } catch (RuntimeException e) { gone(watcher, stand); level.removeBlock(roof, false); throw e; }
            h.runAfterDelay(10, () -> {
                try {
                    for (int s = 0; s < 60; s++) EclipseArmour.eclipse(level);
                    h.assertTrue(EclipseArmour.charge(stand) == EclipseArmour.SET, "A whole set fills in under a minute: " + EclipseArmour.charge(stand));
                    h.succeed();
                } finally { gone(watcher, stand); }
            });
        });
    }

    @GameTest(template = "rewind_empty", batch = "helix.eclipse_armour.cell", timeoutTicks = 20)
    public static void aCoronaCellPoursItsChargeIntoTheSeams(GameTestHelper h) {
        ServerPlayer p = CaptureGameTests.player(h, new BlockPos(3, 2, 3), "Wearer");
        var level = h.getLevel();
        try {
            ItemStack cell = CoronaCellItem.full();
            p.setItemInHand(InteractionHand.MAIN_HAND, cell);
            h.assertTrue(!cell.use(level, p, InteractionHand.MAIN_HAND).getResult().consumesAction(), "With no armour on, a cell does nothing");
            dress(p, false);
            EclipseArmour.set(p.getItemBySlot(EquipmentSlot.HEAD), EclipseArmour.HELM);
            EclipseArmour.set(p.getItemBySlot(EquipmentSlot.CHEST), 10);
            cell.use(level, p, InteractionHand.MAIN_HAND);
            int poured = EclipseArmour.SET - EclipseArmour.HELM - 10;
            h.assertTrue(EclipseArmour.charge(p) == EclipseArmour.SET && CoronaCellItem.charge(cell) == CoronaCellItem.MAX - poured,
                    "The cell fills the set and keeps the rest: " + EclipseArmour.charge(p) + ", " + CoronaCellItem.charge(cell));
            h.assertTrue(!cell.use(level, p, InteractionHand.MAIN_HAND).getResult().consumesAction(), "A full set takes no more");
            h.succeed();
        } finally { gone(p); }
    }

    @GameTest(template = "rewind_empty", batch = "helix.eclipse_armour.lightning", timeoutTicks = 20)
    public static void lightningTopsItUpToHalfAndOnlyForFriends(GameTestHelper h) {
        ServerPlayer caster = CaptureGameTests.player(h, new BlockPos(2, 2, 2), "Caster");
        ServerPlayer foe = CaptureGameTests.player(h, new BlockPos(8, 2, 8), "Foe");
        ArmorStand stand = stand(h, new BlockPos(5, 2, 5));
        var level = h.getLevel();
        try {
            dress(stand, false);
            dress(foe, false);
            for (int i = 0; i < 10; i++) EclipseArmour.lightning(level, stand.position(), caster, EclipseArmour.STRIKE);
            h.assertTrue(EclipseArmour.charge(stand) == EclipseArmour.SET / 2,
                    "Strikes fill an armour stand's set to half and no further: " + EclipseArmour.charge(stand));
            for (int i = 0; i < 10; i++) EclipseArmour.lightning(level, foe.position(), caster, EclipseArmour.STRIKE);
            h.assertTrue(EclipseArmour.charge(foe) == 0, "A foe's armour drinks nothing");
            dress(caster, false);
            EclipseArmour.lightning(level, caster.position(), caster, EclipseArmour.BOLT);
            h.assertTrue(EclipseArmour.charge(caster) == EclipseArmour.BOLT, "The caster's own armour drinks a bolt at their feet");
            h.succeed();
        } finally { gone(caster, foe, stand); }
    }

    @GameTest(template = "rewind_empty", batch = "helix.eclipse_armour.gifts", timeoutTicks = 20)
    public static void theChargedCuirassFeedsStaminaAndPowerButNotPlainWeapons(GameTestHelper h) {
        ServerPlayer hero = CaptureGameTests.player(h, new BlockPos(2, 2, 2), "Hero");
        var level = h.getLevel();
        var target = EntityType.ZOMBIE.create(level);
        try {
            target.moveTo(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(4, 2, 2))));
            target.setNoAi(true);
            level.addFreshEntity(target);
            int plainMax = com.jayptucker.heroesevolved.energy.PlayerEnergyService.getMaximumEnergy(hero);
            dress(hero, true);
            int gifted = com.jayptucker.heroesevolved.energy.PlayerEnergyService.getMaximumEnergy(hero);
            h.assertTrue(gifted == Math.round(plainMax * (1 + EclipseArmour.STAMINA_BONUS)),
                    "A whole charged set: a quarter more stamina (" + plainMax + " -> " + gifted + ")");
            // Powers: only a gifted player's, only what isn't a plain weapon.
            float plainPower = hit(target, level.damageSources().source(net.minecraft.world.damagesource.DamageTypes.GENERIC, hero));
            h.assertTrue(Math.abs(plainPower - 10) < 1.0E-3, "Without a power the armour adds nothing to a blow: " + plainPower);
            hero.setData(com.jayptucker.heroesevolved.data.ModDataAttachments.PLAYER_ABILITIES,
                    com.jayptucker.heroesevolved.ability.data.PlayerAbilityData.empty()
                            .assignDormant(com.jayptucker.heroesevolved.ability.registry.ModAbilities.PHASING_ID)
                            .unlock(com.jayptucker.heroesevolved.ability.registry.ModAbilities.PHASING_ID));
            float power = hit(target, level.damageSources().source(net.minecraft.world.damagesource.DamageTypes.GENERIC, hero));
            h.assertTrue(Math.abs(power - 10 * (1 + EclipseArmour.POWER_BONUS)) < 1.0E-3, "A power's hit lands 15% harder: " + power);
            hero.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
            float sword = hit(target, level.damageSources().playerAttack(hero));
            h.assertTrue(Math.abs(sword - 10) < 1.0E-3, "A sword is a plain weapon and gains nothing: " + sword);
            // Without the cuirass charged, the rest only soak.
            EclipseArmour.set(hero.getItemBySlot(EquipmentSlot.CHEST), 0);
            h.assertTrue(EclipseArmour.share(hero) == 0
                            && com.jayptucker.heroesevolved.energy.PlayerEnergyService.getMaximumEnergy(hero) == plainMax
                            && Math.abs(hit(target, level.damageSources().source(net.minecraft.world.damagesource.DamageTypes.GENERIC, hero)) - 10) < 1.0E-3,
                    "The cuirass dark: no gifts from the other three");
            // The cuirass and the helm alone: half the set's Corona, half its gifts.
            EclipseArmour.set(hero.getItemBySlot(EquipmentSlot.CHEST), EclipseArmour.CUIRASS);
            EclipseArmour.set(hero.getItemBySlot(EquipmentSlot.LEGS), 0);
            EclipseArmour.set(hero.getItemBySlot(EquipmentSlot.FEET), 0);
            h.assertTrue(Math.abs(EclipseArmour.share(hero) - (EclipseArmour.HELM + EclipseArmour.CUIRASS) / (float) EclipseArmour.SET) < 1.0E-4,
                    "Each charged piece gives its share: " + EclipseArmour.share(hero));
            h.succeed();
        } finally { gone(hero, target); }
    }

    /** What a 10-point blow from {@code source} comes to after the incoming-damage hooks (the zombie keeps its health). */
    private static float hit(LivingEntity target, net.minecraft.world.damagesource.DamageSource source) {
        var event = new net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent(target,
                new net.neoforged.neoforge.common.damagesource.DamageContainer(source, 10));
        EclipseArmour.strength(event);
        return event.getAmount();
    }
}

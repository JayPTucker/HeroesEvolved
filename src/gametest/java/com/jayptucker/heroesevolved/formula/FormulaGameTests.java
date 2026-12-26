package com.jayptucker.heroesevolved.formula;

import com.jayptucker.heroesevolved.PowerOwnershipTestSupport;
import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.data.PowerOwnershipSavedData;
import com.jayptucker.heroesevolved.ability.registry.AbilityRegistry;
import com.jayptucker.heroesevolved.intro.PowerIntroService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.registry.ModBlocks;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Field;
import java.util.List;
import java.util.UUID;

import com.jayptucker.heroesevolved.gifted.Gift;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.mimicry.GiftedVillagers;
import com.jayptucker.heroesevolved.gifted.Rarity;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import static com.jayptucker.heroesevolved.config.HeroesEvolvedConfig.COMMON;

@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class FormulaGameTests {
    public static ServerPlayer player(GameTestHelper h, String name) {
        ServerPlayer p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), name)) {
            @Override public boolean isInvulnerableTo(DamageSource damage) { return false; }
        };
        try {
            Connection connection = p.connection.getConnection();
            Field channel = Connection.class.getDeclaredField("channel"); channel.setAccessible(true);
            if (connection.channel() == null) channel.set(connection, new EmbeddedChannel());
            Field grace = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
            grace.setAccessible(true); grace.setInt(p, 0);
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 2, 3))));
        return p;
    }

    /** A player allowed to harm others, standing in for a PvP-enabled server. */
    private static ServerPlayer hunter(GameTestHelper h) {
        ServerPlayer p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "hunter")) {
            @Override public boolean canHarmPlayer(net.minecraft.world.entity.player.Player other) { return true; }
        };
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 2, 3))));
        return p;
    }

    private static ServerPlayer regenerator(GameTestHelper h) {
        ServerPlayer p = player(h, "claire");
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty()
                .assignDormant(ModAbilities.REGENERATION_ID).unlock(ModAbilities.REGENERATION_ID));
        PlayerProgressionService.setLevel(p, 3);
        return p;
    }

    private static ItemStack vial(boolean donated) {
        ItemStack stack = new ItemStack(ModItems.FORMULA_VIAL.get());
        stack.set(ModItems.BLOOD_PURITY.get(), new BloodPurity(donated, 1, "test"));
        return stack;
    }

    @GameTest(template = "rewind_empty", batch = "formula.draw")
    public static void theFormulaGoesInOnlyByASyringeDrawnFromTheVial(GameTestHelper h) {
        ServerPlayer p = player(h, "syringe");
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, vial(true));
        h.assertTrue(!com.jayptucker.heroesevolved.formula.FormulaSyringeItem.load(p), "A vial with no syringe in the other hand draws nothing");
        p.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, new ItemStack(ModItems.EMPTY_SYRINGE.get(), 2));
        h.assertTrue(com.jayptucker.heroesevolved.formula.FormulaSyringeItem.load(p), "A vial and a syringe, one in each hand, draw it up");
        ItemStack loaded = p.getInventory().items.stream().filter(s -> s.is(ModItems.FORMULA_SYRINGE.get())).findFirst().orElse(ItemStack.EMPTY);
        h.assertTrue(!loaded.isEmpty() && loaded.get(ModItems.BLOOD_PURITY.get()) != null, "The loaded syringe keeps the vial's purity: " + loaded);
        h.assertTrue(p.getInventory().items.stream().noneMatch(st -> st.is(ModItems.FORMULA_VIAL.get())) && p.getOffhandItem().getCount() == 1,
                "The vial and one syringe are spent");
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "formula.draw")
    public static void bloodIsDonatedWithConsentOrForcedOnlyFromTheHelpless(GameTestHelper h) {
        ServerPlayer donor = regenerator(h), holder = player(h, "pinehearst");
        ItemStack syringe = new ItemStack(ModItems.EMPTY_SYRINGE.get(), 4);

        donor.setShiftKeyDown(true);
        h.assertTrue(FormulaService.draw(holder, donor, syringe) == FormulaService.Draw.DONATED, "Crouching is consent");
        h.assertTrue(syringe.getCount() == 3, "A draw uses one syringe");
        ItemStack sample = holder.getInventory().items.stream().filter(s -> s.is(ModItems.BLOOD_SAMPLE.get())).findFirst().orElseThrow();
        h.assertTrue(sample.get(ModItems.BLOOD_PURITY.get()).donated(), "Donated blood is marked donated");

        donor.setShiftKeyDown(false);
        donor.setHealth(donor.getMaxHealth());
        // The game-test server always has PvP off, so an ordinary attacker is refused.
        h.assertTrue(FormulaService.draw(holder, donor, syringe) == FormulaService.Draw.REFUSED, "Forced draws respect PvP settings");
        holder = hunter(h);
        {
            var healthy = FormulaService.draw(holder, donor, syringe);
            h.assertTrue(healthy == FormulaService.Draw.NOT_HELPLESS, "A healthy owner fights off the needle: " + healthy);
            donor.setHealth(4);
            h.assertTrue(FormulaService.draw(holder, donor, syringe) == FormulaService.Draw.FORCED, "A badly hurt owner can be drained");
            h.assertTrue(donor.hasEffect(ModItems.DRAINED), "A forced draw leaves the owner drained");
            h.assertTrue(FormulaService.draw(holder, donor, syringe) == FormulaService.Draw.PROTECTED, "Each owner is protected after a forced draw");
        }

        ServerPlayer ordinary = player(h, "ordinary");
        ordinary.setShiftKeyDown(true);
        h.assertTrue(FormulaService.draw(holder, ordinary, syringe) == FormulaService.Draw.NOT_REGENERATION, "Only Regeneration blood works");
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "formula.lab")
    public static void centrifugeAndStationTurnBloodIntoTheFormula(GameTestHelper h) {
        BlockPos centrifugePos = h.absolutePos(new BlockPos(1, 2, 1)), stationPos = h.absolutePos(new BlockPos(4, 2, 1));
        h.getLevel().setBlock(centrifugePos, ModBlocks.CENTRIFUGE.get().defaultBlockState(), 3);
        h.getLevel().setBlock(stationPos, ModBlocks.SYNTHESIS_STATION.get().defaultBlockState(), 3);
        var centrifuge = (CentrifugeBlockEntity) h.getLevel().getBlockEntity(centrifugePos);
        var station = (SynthesisStationBlockEntity) h.getLevel().getBlockEntity(stationPos);

        ItemStack sample = new ItemStack(ModItems.BLOOD_SAMPLE.get());
        sample.set(ModItems.BLOOD_PURITY.get(), new BloodPurity(false, 4, "claire"));
        centrifuge.setItem(CentrifugeBlockEntity.INPUT, sample);
        // Nothing turns without a cell and RF: it waits, saying why, and the sample stays put.
        CentrifugeBlockEntity.serverTick(h.getLevel(), centrifugePos, h.getLevel().getBlockState(centrifugePos), centrifuge);
        h.assertTrue("no_cell".equals(centrifuge.waiting()), "Without a cell it waits for one: " + centrifuge.waiting());
        centrifuge.setItem(CentrifugeBlockEntity.CELL, com.jayptucker.heroesevolved.helix.CoronaCellItem.full());
        CentrifugeBlockEntity.serverTick(h.getLevel(), centrifugePos, h.getLevel().getBlockState(centrifugePos), centrifuge);
        h.assertTrue("no_power".equals(centrifuge.waiting()), "Without RF it waits for power: " + centrifuge.waiting());
        h.assertTrue(com.jayptucker.heroesevolved.helix.CoronaCellItem.charge(centrifuge.getItem(CentrifugeBlockEntity.CELL))
                == com.jayptucker.heroesevolved.helix.CoronaCellItem.MAX, "Nothing is taken from the cell while it can't run");
        var spec = com.jayptucker.heroesevolved.helix.MachinePower.CENTRIFUGE;
        centrifuge.energy().set(spec.perJob(CentrifugeBlockEntity.SPIN_TICKS));
        for (int i = 0; i <= CentrifugeBlockEntity.SPIN_TICKS; i++)
            CentrifugeBlockEntity.serverTick(h.getLevel(), centrifugePos, h.getLevel().getBlockState(centrifugePos), centrifuge);
        ItemStack catalyst = centrifuge.getItem(CentrifugeBlockEntity.OUTPUT);
        h.assertTrue(catalyst.is(ModItems.ISOLATED_CATALYST.get()) && centrifuge.getItem(CentrifugeBlockEntity.INPUT).isEmpty(),
                "The Centrifuge must spin blood into catalyst");
        h.assertTrue(com.jayptucker.heroesevolved.helix.CoronaCellItem.charge(centrifuge.getItem(CentrifugeBlockEntity.CELL))
                == com.jayptucker.heroesevolved.helix.CoronaCellItem.MAX - spec.corona(), "One spin takes its Corona from the cell");
        h.assertTrue(centrifuge.energy().getEnergyStored() == 0, "One spin burns its RF: " + centrifuge.energy().getEnergyStored());

        for (int slot = 0; slot < 3; slot++)
            station.setItem(slot, PotionContents.createItemStack(Items.POTION, Potions.WATER));
        station.setItem(SynthesisStationBlockEntity.CELL, com.jayptucker.heroesevolved.helix.CoronaCellItem.full());
        station.energy().set(com.jayptucker.heroesevolved.helix.MachinePower.SYNTHESIS.capacity());
        brew(h, station, stationPos, new ItemStack(Items.BONE_MEAL));
        h.assertTrue(station.getItem(0).is(ModItems.BUFFERED_SALINE.get()) && station.getItem(2).is(ModItems.BUFFERED_SALINE.get()),
                "Water and bone meal make Buffered Saline");
        brew(h, station, stationPos, new ItemStack(ModItems.HELIXITE_SHARD.get()));
        h.assertTrue(station.getItem(1).is(ModItems.UNSTABLE_COMPOUND.get()), "Saline and Helixite make Unstable Compound");
        brew(h, station, stationPos, catalyst.copy());
        ItemStack formula = station.getItem(0);
        h.assertTrue(formula.is(ModItems.FORMULA_VIAL.get()), "Compound and catalyst make the Formula");
        BloodPurity purity = formula.get(ModItems.BLOOD_PURITY.get());
        h.assertTrue(purity != null && !purity.donated() && purity.donorLevel() == 4, "The Formula remembers whose blood it carries");
        h.assertTrue(station.getItem(SynthesisStationBlockEntity.INGREDIENT).isEmpty(), "Each stage uses its ingredient");
        var server = h.getLevel().getServer();
        for (String recipe : new String[] {"centrifuge", "synthesis_station", "empty_syringe"})
            h.assertTrue(server.getRecipeManager().byKey(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("heroesevolved", recipe)).isPresent(),
                    "Missing crafting recipe: " + recipe);
        var stationRecipe = server.getRecipeManager().byKey(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("heroesevolved", "synthesis_station")).orElseThrow();
        h.assertTrue(stationRecipe.value().getIngredients().stream().anyMatch(i -> i.test(new ItemStack(net.minecraft.world.item.Items.NETHER_STAR))),
                "The Synthesis Station takes the Wither's Nether Star (Trello #257)");
        for (String advancement : new String[] {"save_the_cheerleader", "the_formula"})
            h.assertTrue(server.getAdvancements().get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("heroesevolved", advancement)) != null,
                    "Missing advancement: " + advancement);
        h.succeed();
    }

    /** Blood that came through the fall is still catalyst there, and made a Formula nobody could use, out of a Corona Cell and what was brewed for it. */
    @GameTest(template = "rewind_empty", batch = "formula.new_world")
    public static void theStationMakesNoFormulaInTheNewWorld(GameTestHelper h) {
        var world = com.jayptucker.heroesevolved.newworld.NewWorld.world(h.getLevel().getServer());
        var data = com.jayptucker.heroesevolved.newworld.NewWorldData.get(world.getServer());
        BlockPos pos = h.absolutePos(new BlockPos(2, 2, 2)).atY(300);
        world.setBlock(pos, ModBlocks.SYNTHESIS_STATION.get().defaultBlockState(), 2);
        try {
            var station = (SynthesisStationBlockEntity) world.getBlockEntity(pos);
            station.setItem(SynthesisStationBlockEntity.CELL, com.jayptucker.heroesevolved.helix.CoronaCellItem.full());
            station.energy().set(com.jayptucker.heroesevolved.helix.MachinePower.SYNTHESIS.capacity());
            station.setItem(0, new ItemStack(ModItems.UNSTABLE_COMPOUND.get()));
            station.setItem(SynthesisStationBlockEntity.INGREDIENT, new ItemStack(ModItems.ISOLATED_CATALYST.get()));
            Runnable tick = () -> SynthesisStationBlockEntity.serverTick(world, pos, world.getBlockState(pos), station);
            h.assertTrue(!data.oldPowers(), "Old powers are barred there");
            tick.run();
            h.assertTrue("useless".equals(station.waiting()) && !station.brewing() && com.jayptucker.heroesevolved.helix.CoronaCellItem.charge(station.getItem(SynthesisStationBlockEntity.CELL)) == com.jayptucker.heroesevolved.helix.CoronaCellItem.MAX,
                    "It says so and takes nothing: " + station.waiting());
            h.assertTrue("useless".equals(com.jayptucker.heroesevolved.helix.MachinePower.reason(com.jayptucker.heroesevolved.helix.MachinePower.code("useless"))), "And so does its screen");
            station.setItem(1, new ItemStack(ModItems.BUFFERED_SALINE.get()));
            station.setItem(0, ItemStack.EMPTY);
            tick.run();
            h.assertTrue(station.waiting() == null && station.brewing(), "The cure for the strain is made of the same catalyst, and still is: " + station.waiting());
        } finally { world.removeBlock(pos, false); }
        h.succeed();
    }

    private static void brew(GameTestHelper h, SynthesisStationBlockEntity station, BlockPos pos, ItemStack ingredient) {
        station.setItem(SynthesisStationBlockEntity.INGREDIENT, ingredient);
        for (int i = 0; i <= SynthesisStationBlockEntity.BREW_TICKS + 1; i++)
            SynthesisStationBlockEntity.serverTick(h.getLevel(), pos, h.getLevel().getBlockState(pos), station);
    }

    @GameTest(template = "rewind_empty", batch = "formula.inject")
    public static void injectionAwakensOnlyUnclaimedPowersAndRejectsThePowered(GameTestHelper h) {
        ServerPlayer powered = regenerator(h), recipient = player(h, "volunteer"), unlucky = player(h, "unlucky");
        ServerPlayer placeholder = player(h, "placeholder");
        // Held powers are never shared here: the dose must reach the one free power.
        boolean shares = COMMON.formulaSharedPowers.get();
        COMMON.formulaSharedPowers.set(false);
        try {
            ItemStack first = vial(true);
            h.assertTrue(FormulaService.inject(powered, powered, first, 0) == FormulaService.Injection.ALREADY_POWERED,
                    "An awakened body rejects the Formula");
            h.assertTrue(first.isEmpty(), "A rejected dose is still spent");

            ItemStack failing = vial(false);
            h.assertTrue(FormulaService.inject(unlucky, unlucky, failing, 0.99) == FormulaService.Injection.REJECTED,
                    "A bad roll rejects the dose");
            h.assertTrue(!PlayerAbilityService.getData(unlucky).hasAssignedPower(), "Rejection grants nothing");

            // Reserve every role but Telepathy, so the dose cannot pick a destructive awakening
            // (Radiation's meltdown or Quake's blast) that would reach neighbouring tests.
            var ownership = PowerOwnershipSavedData.get(h.getLevel().getServer());
            for (var power : AbilityRegistry.ABILITIES.keySet())
                if (!power.equals(ModAbilities.TELEPATHY_ID)) ownership.claim(power, placeholder.getUUID());
            h.assertTrue(FormulaService.unclaimed(recipient).equals(java.util.List.of(ModAbilities.TELEPATHY_ID)),
                    "Only unclaimed powers are offered");

            ItemStack dose = vial(true);
            FormulaService.Injection result = FormulaService.inject(recipient, recipient, dose, 0);
            h.assertTrue(result == FormulaService.Injection.AWAKENED, "A good roll awakens an unclaimed power: " + result);
            var power = PlayerAbilityService.getData(recipient).assignedPower().orElseThrow();
            h.assertTrue(power.getKey().equals(ModAbilities.TELEPATHY_ID) && power.getValue().isUnlocked()
                            && recipient.getData(ModDataAttachments.FORMULA_BORN),
                    "The unclaimed power is awakened at once and remembered as Formula-born");

            ItemStack spare = vial(true);
            h.assertTrue(FormulaService.inject(unlucky, unlucky, spare, 0) == FormulaService.Injection.NOTHING_LEFT && !spare.isEmpty(),
                    "With every role claimed the vial is kept");
            ServerPlayer stranger = player(h, "stranger");
            h.assertTrue(FormulaService.inject(stranger, recipient, vial(true), 0) == FormulaService.Injection.NOT_CONSENTING,
                    "Injecting someone else needs their consent");
            h.succeed();
        } finally {
            COMMON.formulaSharedPowers.set(shares);
            PowerIntroService.cancel(recipient);
            PowerOwnershipTestSupport.release(recipient);
            PowerOwnershipTestSupport.release(powered);
            PowerOwnershipTestSupport.release(placeholder);
        }
    }

    @GameTest(template = "rewind_empty", batch = "formula.order")
    public static void theBloodOrderNeverRerollsAndToleranceAndTheWaitStopRepeats(GameTestHelper h) {
        ServerPlayer body = player(h, "pinehearst-volunteer"), holder = player(h, "holder");
        boolean shares = COMMON.formulaSharedPowers.get();
        double chance = COMMON.formulaSharedChance.get();
        try {
            List<ResourceLocation> order = FormulaService.bloodOrder(body);
            h.assertTrue(order.equals(FormulaService.bloodOrder(body)) && order.size() == FormulaService.unclaimed(body).size(),
                    "A body's blood order is fixed and holds every power the Formula can wake");
            h.assertTrue(!order.equals(FormulaService.bloodOrder(holder)) || order.size() < 3, "Each body has its own order");
            h.assertTrue(FormulaService.next(body).equals(new FormulaService.Choice(order.get(0), false)),
                    "The first dose wakes the first power in the order");

            ItemStack failing = vial(true);
            h.assertTrue(FormulaService.inject(body, body, failing, 0.99) == FormulaService.Injection.REJECTED, "A bad roll rejects the dose");
            h.assertTrue(FormulaService.next(body).power().equals(order.get(0)), "A rejected dose never re-rolls the power");
            ItemStack early = vial(true);
            h.assertTrue(FormulaService.inject(body, body, early, 0) == FormulaService.Injection.TOO_SOON && !early.isEmpty(),
                    "The body waits after a dose, and the vial is kept");
            h.assertTrue(FormulaService.waitLeft(body) > 0, "The wait is counted");

            // Two earlier awakenings: two steps along the order, and 40 points of tolerance off donated blood's 85.
            body.setData(ModDataAttachments.FORMULA_HISTORY, new FormulaHistory(2, -1));
            h.assertTrue(FormulaService.next(body).power().equals(order.get(2)), "Each awakening moves one step along the order");
            double odds = FormulaService.chanceFor(body, new BloodPurity(true, 1, "test"));
            h.assertTrue(Math.abs(odds - 0.45) < 1e-6, "Tolerance lowers the odds: " + odds);
            body.setData(ModDataAttachments.FORMULA_HISTORY, new FormulaHistory(20, -1));
            h.assertTrue(Math.abs(FormulaService.chanceFor(body, new BloodPurity(true, 1, "test")) - COMMON.formulaMinimumChance.get()) < 1e-6,
                    "Tolerance never takes the odds below the floor");

            // Someone else holds the next power: passed over, or shared, by the body's own fixed draw.
            body.setData(ModDataAttachments.FORMULA_HISTORY, FormulaHistory.NONE);
            PowerOwnershipSavedData.get(h.getLevel().getServer()).claim(order.get(0), holder.getUUID());
            COMMON.formulaSharedChance.set(0.0);
            h.assertTrue(FormulaService.next(body).equals(new FormulaService.Choice(order.get(1), false)), "A held power is passed over");
            COMMON.formulaSharedChance.set(1.0);
            h.assertTrue(FormulaService.next(body).equals(new FormulaService.Choice(order.get(0), true)), "or shared when the blood insists");
            COMMON.formulaSharedPowers.set(false);
            h.assertTrue(FormulaService.next(body).power().equals(order.get(1)), "Without shared powers it is always passed over");
            h.succeed();
        } finally {
            COMMON.formulaSharedPowers.set(shares);
            COMMON.formulaSharedChance.set(chance);
            PowerOwnershipTestSupport.release(body);
            PowerOwnershipTestSupport.release(holder);
        }
    }

    @GameTest(template = "rewind_empty", batch = "formula.shared")
    public static void aSharedAwakeningSitsBesideTheOwnerAndLeavesWithThePower(GameTestHelper h) {
        ServerPlayer body = player(h, "second-telepath"), holder = player(h, "first-telepath");
        boolean shares = COMMON.formulaSharedPowers.get();
        double chance = COMMON.formulaSharedChance.get();
        var ownership = PowerOwnershipSavedData.get(h.getLevel().getServer());
        try {
            COMMON.formulaSharedPowers.set(true);
            COMMON.formulaSharedChance.set(1.0);
            // Every power is held, and the body's place in its order is Telepathy (a quiet awakening for a test).
            for (var power : AbilityRegistry.ABILITIES.keySet()) ownership.claim(power, holder.getUUID());
            int at = FormulaService.bloodOrder(body).indexOf(ModAbilities.TELEPATHY_ID);
            body.setData(ModDataAttachments.FORMULA_HISTORY, new FormulaHistory(at, -1));
            h.assertTrue(FormulaService.inject(body, body, vial(true), 0) == FormulaService.Injection.AWAKENED,
                    "A held power can still be woken");
            var power = PlayerAbilityService.getData(body).assignedPower().orElseThrow();
            h.assertTrue(power.getKey().equals(ModAbilities.TELEPATHY_ID) && power.getValue().isUnlocked(), "It wakes the power the order reached");
            h.assertTrue(ownership.owner(ModAbilities.TELEPATHY_ID).orElseThrow().equals(holder.getUUID())
                            && ownership.shares(ModAbilities.TELEPATHY_ID, body.getUUID()),
                    "The owner keeps it; the new holder is recorded beside them");
            h.assertTrue(FormulaService.history(body).awakenings() == at + 1 && FormulaService.history(body).lastDose() >= 0,
                    "The awakening is counted and the wait starts");
            PowerIntroService.cancel(body);
            PlayerAbilityService.removeAssignedAbility(body);
            h.assertTrue(!ownership.shares(ModAbilities.TELEPATHY_ID, body.getUUID()), "A share ends when the power leaves them");
            h.succeed();
        } finally {
            COMMON.formulaSharedPowers.set(shares);
            COMMON.formulaSharedChance.set(chance);
            PowerIntroService.cancel(body);
            PowerOwnershipTestSupport.release(body);
            PowerOwnershipTestSupport.release(holder);
        }
    }

    public static <T extends Mob> T mob(GameTestHelper h, EntityType<T> type, double x) {
        T mob = type.create(h.getLevel());
        if (mob == null) throw new AssertionError("No " + type);
        mob.moveTo(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(1, 2, 1))).add(x, 0, 0));
        mob.getPersistentData().putBoolean(GiftedMobs.ROLLED, true);
        if (mob instanceof Villager v) GiftedVillagers.give(v, null);
        mob.setNoAi(true);
        h.getLevel().addFreshEntity(mob);
        return mob;
    }

    @GameTest(template = "rewind_empty", batch = "formula.healer")
    public static void aGiftedHealerSellsBloodAndOnlyTheHelplessCanBeDrained(GameTestHelper h) {
        Villager healer = mob(h, EntityType.VILLAGER, 0), baker = mob(h, EntityType.VILLAGER, 2);
        Pillager renegade = mob(h, EntityType.PILLAGER, 4);
        ServerPlayer buyer = player(h, "buyer");
        buyer.setGameMode(GameType.SURVIVAL);
        try {
            GiftedMobs.bestow(healer, ModAbilities.REGENERATION_ID, Rarity.RARE, false, Gift.Origin.GUARDIAN, null, null);
            GiftedMobs.bestow(renegade, ModAbilities.REGENERATION_ID, Rarity.UNCOMMON, true, Gift.Origin.PATROL, null, null);
            h.assertTrue(GiftedBlood.regenerative(healer) && GiftedBlood.regenerative(renegade) && !GiftedBlood.regenerative(baker),
                    "Only a gift of Regeneration gives regenerating blood");
            ItemStack syringe = new ItemStack(ModItems.EMPTY_SYRINGE.get(), 8);
            buyer.setItemInHand(InteractionHand.MAIN_HAND, syringe);

            h.assertTrue(GiftedBlood.draw(buyer, healer, syringe) == GiftedBlood.Draw.UNPAID, "A healer wants paying");
            buyer.getInventory().add(new ItemStack(Items.EMERALD, COMMON.formulaHealerPrice.get()));
            // Through the real right-click, so a villager's trade screen can't take it.
            var click = new PlayerInteractEvent.EntityInteract(buyer, InteractionHand.MAIN_HAND, healer);
            NeoForge.EVENT_BUS.post(click);
            h.assertTrue(click.isCanceled(), "The syringe takes the right-click from trading");
            h.assertTrue(buyer.getInventory().countItem(Items.EMERALD) == 0, "The price is paid");
            ItemStack bought = buyer.getInventory().items.stream().filter(s -> s.is(ModItems.BLOOD_SAMPLE.get())).findFirst().orElseThrow();
            BloodPurity purity = bought.get(ModItems.BLOOD_PURITY.get());
            h.assertTrue(purity.donated() && purity.donorLevel() == 3, "Bought blood is donated, as strong as the gift is rare: " + purity);
            buyer.getInventory().add(new ItemStack(Items.EMERALD, COMMON.formulaHealerPrice.get()));
            h.assertTrue(GiftedBlood.draw(buyer, healer, syringe) == GiftedBlood.Draw.RESTING, "A healer rests between vials");

            healer.getPersistentData().remove(GiftedBlood.LAST_DRAWN);
            buyer.setShiftKeyDown(true);
            h.assertTrue(GiftedBlood.draw(buyer, healer, syringe) == GiftedBlood.Draw.NOT_HELPLESS, "A healthy healer pulls away");
            healer.setHealth(4);
            h.assertTrue(GiftedBlood.draw(buyer, healer, syringe) == GiftedBlood.Draw.FORCED, "One who can't resist is drained");
            h.assertTrue(healer.hasEffect(ModItems.DRAINED) && healer.isAlive(), "Draining weakens but never kills");
            h.assertTrue(healer.getPlayerReputation(buyer) < 0, "The village's people remember it");
            buyer.setShiftKeyDown(false);
            healer.getPersistentData().remove(GiftedBlood.LAST_DRAWN);
            h.assertTrue(GiftedBlood.draw(buyer, healer, syringe) == GiftedBlood.Draw.DISTRUSTED, "and won't sell to you again");

            h.assertTrue(GiftedBlood.draw(buyer, renegade, syringe) == GiftedBlood.Draw.NOT_HELPLESS, "A renegade fights the needle off");
            renegade.setHealth(3);
            h.assertTrue(GiftedBlood.draw(buyer, renegade, syringe) == GiftedBlood.Draw.FORCED, "until it is beaten down");
            h.succeed();
        } finally {
            for (var mob : new Mob[] {healer, baker, renegade}) {
                if (GiftedMobs.isGifted(mob)) GiftedMobs.cleanse(mob);
                mob.discard();
            }
        }
    }

    @GameTest(template = "rewind_empty", batch = "formula.dormant")
    public static void theFormulaWakesADormantAssignmentInstead(GameTestHelper h) {
        ServerPlayer sleeper = player(h, "sleeper");
        sleeper.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(ModAbilities.FLIGHT_ID));
        try {
            h.assertTrue(FormulaService.inject(sleeper, sleeper, vial(true), 0) == FormulaService.Injection.AWAKENED,
                    "A dormant assignment is awakened");
            var power = PlayerAbilityService.getData(sleeper).assignedPower().orElseThrow();
            h.assertTrue(power.getKey().equals(ModAbilities.FLIGHT_ID) && power.getValue().isUnlocked(),
                    "The Formula wakes the power already waiting, not a new one");
            h.succeed();
        } finally {
            PowerIntroService.cancel(sleeper);
            PowerOwnershipTestSupport.release(sleeper);
        }
    }
}

package com.jayptucker.heroesevolved.conjure;

import com.jayptucker.heroesevolved.ability.AbilityAction;
import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.energy.StaminaDrain;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.skills.Loadout;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Coats on held tools ({@link Imbue}) and conjured armour ({@link ConjuredArmor}): what each element adds to a blow and
 * to digging, the upkeep, when a coat ends, armour landing on the drawing's schedule on bare slots only, pieces breaking
 * and growing back, and both being keys in the Loadout.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class ConjureGameTests {
    private static ServerPlayer player(GameTestHelper h, ResourceLocation power) {
        var p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "conjure-test")) {
            @Override public boolean isInvulnerableTo(DamageSource source) { return false; }
            @Override public boolean canHarmPlayer(net.minecraft.world.entity.player.Player other) { return true; }
        };
        try {
            Connection connection = p.connection.getConnection();
            Field channel = Connection.class.getDeclaredField("channel"); channel.setAccessible(true);
            if (connection.channel() == null) channel.set(connection, new EmbeddedChannel());
            p.connection = new ServerGamePacketListenerImpl(p.server, connection, p, CommonListenerCookie.createInitial(p.getGameProfile(), false)) {
                @Override public void send(Packet<?> packet) {}
            };
            Field grace = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime"); grace.setAccessible(true); grace.setInt(p, 0);
        } catch (ReflectiveOperationException ex) { throw new AssertionError(ex); }
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 2, 3))));
        p.setNoGravity(true); p.setYRot(0); p.setXRot(0); p.setGameMode(GameType.SURVIVAL);
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(power).unlock(power));
        p.setData(ModDataAttachments.POWER_INTRO_HISTORY, p.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(power));
        p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200); p.setHealth(200);
        PlayerProgressionService.setLevel(p, 5); PlayerEnergyService.restore(p, 999);
        h.getLevel().addNewPlayer(p);
        return p;
    }

    private static Mob foe(GameTestHelper h, ServerPlayer p, double x, double z) {
        Mob mob = EntityType.PILLAGER.create(h.getLevel()); mob.setNoAi(true); mob.setNoGravity(true); mob.setPersistenceRequired();
        mob.setPos(p.position().add(x, 0, z)); mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100); mob.setHealth(100);
        h.getLevel().addFreshEntity(mob);
        return mob;
    }

    private static void cleanup(ServerPlayer p, Mob... foes) {
        Imbue.end(p, true); ConjuredArmor.end(p, true); StaminaDrain.stop(p, Imbue.drainId()); StaminaDrain.stop(p, ConjuredArmor.drainId());
        for (Mob m : foes) m.discard();
        p.discard();
    }

    private static ItemStack sword(ServerPlayer p) {
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        p.setItemInHand(InteractionHand.MAIN_HAND, sword);
        return sword;
    }

    /** One blow from the player's hand, as a melee swing deals it. */
    private static void swing(ServerPlayer p, Mob foe, float amount) {
        foe.invulnerableTime = 0;
        foe.hurt(p.damageSources().playerAttack(p), amount);
    }

    @GameTest(template = "rewind_empty", batch = "conjure.coat_lifecycle", timeoutTicks = 100)
    public static void aCoatNeedsAToolLastsWhileHeldAndPaysItsUpkeep(GameTestHelper h) {
        ServerPlayer p = player(h, ModAbilities.CRYOKINESIS_ID);
        try {
            h.assertFalse(Imbue.start(p, Element.FROST), "An empty hand has nothing to coat");
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
            h.assertFalse(Imbue.start(p, Element.FROST), "A stick isn't a tool");
            sword(p);
            h.assertTrue(Imbue.start(p, Element.FROST), "A sword takes a coat");
            h.assertTrue(StaminaDrain.active(p, Imbue.drainId()), "A coat pays upkeep while it lasts");
            double before = PlayerEnergyService.getStamina(p);
            h.runAfterDelay(40, () -> {
                h.assertTrue(Imbue.coated(p), "The coat stays while the sword stays in hand");
                h.assertTrue(PlayerEnergyService.getStamina(p) < before, "Two seconds of upkeep were paid");
                // A different stack in the hand (even another iron sword) is not the coated one.
                p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
                h.runAfterDelay(2, () -> {
                    h.assertFalse(Imbue.coated(p), "Putting the tool away ends the coat");
                    h.assertFalse(StaminaDrain.active(p, Imbue.drainId()), "And its upkeep");
                    cleanup(p);
                    h.succeed();
                });
            });
        } catch (RuntimeException | AssertionError e) { cleanup(p); throw e; }
    }

    @GameTest(template = "rewind_empty", batch = "conjure.frost_blow", timeoutTicks = 60)
    public static void aFrostEdgeHitsHarderChillsAndCostsStamina(GameTestHelper h) {
        ServerPlayer p = player(h, ModAbilities.CRYOKINESIS_ID);
        Mob plain = foe(h, p, 0, 2), coated = foe(h, p, 3, 2);
        try {
            sword(p);
            swing(p, plain, 4);
            float bare = 100 - plain.getHealth();
            h.assertTrue(Imbue.start(p, Element.FROST), "Coat the sword");
            double before = PlayerEnergyService.getStamina(p);
            swing(p, coated, 4);
            float iced = 100 - coated.getHealth();
            h.assertTrue(Math.abs(iced - bare - Imbue.bonus(Element.FROST)) < .01, "Frost adds its bonus: " + bare + " -> " + iced);
            h.assertTrue(com.jayptucker.heroesevolved.cryo.CryoService.frostAmount(coated) > 0, "A Frost blow chills");
            h.assertTrue(before - PlayerEnergyService.getStamina(p) >= Imbue.PER_BLOW - .01, "A landed blow is paid for");
            cleanup(p, plain, coated);
            h.succeed();
        } catch (RuntimeException | AssertionError e) { cleanup(p, plain, coated); throw e; }
    }

    @GameTest(template = "rewind_empty", batch = "conjure.flame_blow", timeoutTicks = 60)
    public static void aFlameEdgeSetsFoesAlightAndSmeltsWhatItDigs(GameTestHelper h) {
        ServerPlayer p = player(h, ModAbilities.PYROKINESIS_ID);
        Mob foe = foe(h, p, 0, 2);
        try {
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
            h.assertTrue(Imbue.start(p, Element.FLAME), "A pickaxe takes a coat");
            swing(p, foe, 3);
            h.assertTrue(foe.getRemainingFireTicks() > 0, "A Flame blow sets the foe alight");
            BlockPos at = h.absolutePos(new BlockPos(1, 2, 1));
            List<ItemEntity> drops = new ArrayList<>(List.of(
                    new ItemEntity(h.getLevel(), at.getX(), at.getY(), at.getZ(), new ItemStack(Items.RAW_IRON, 2))));
            Imbue.dug(p, h.getLevel(), Blocks.IRON_ORE.defaultBlockState(), drops);
            h.assertTrue(drops.getFirst().getItem().is(Items.IRON_INGOT) && drops.getFirst().getItem().getCount() == 2,
                    "Raw iron comes out as ingots: " + drops.getFirst().getItem());
            cleanup(p, foe);
            h.succeed();
        } catch (RuntimeException | AssertionError e) { cleanup(p, foe); throw e; }
    }

    @GameTest(template = "rewind_empty", batch = "conjure.charge_blow", timeoutTicks = 60)
    public static void aChargedEdgeJumpsToTheNextFoe(GameTestHelper h) {
        ServerPlayer p = player(h, ModAbilities.ELECTROKINESIS_ID);
        Mob struck = foe(h, p, 0, 2), next = foe(h, p, 1.5, 2.5), far = foe(h, p, 0, 14);
        try {
            sword(p);
            h.assertTrue(Imbue.start(p, Element.CHARGE), "Charge the sword");
            swing(p, struck, 4);
            h.assertTrue(next.getHealth() < 100, "Half the blow jumps to the nearest other foe");
            h.assertTrue(far.getHealth() == 100, "Not to one far away");
            cleanup(p, struck, next, far);
            h.succeed();
        } catch (RuntimeException | AssertionError e) { cleanup(p, struck, next, far); throw e; }
    }

    @GameTest(template = "rewind_empty", batch = "conjure.stone_blow", timeoutTicks = 60)
    public static void aStoneEdgeHitsHardestAndDigsStoneFaster(GameTestHelper h) {
        ServerPlayer p = player(h, ModAbilities.PHASING_ID);
        Mob plain = foe(h, p, 0, 2), coated = foe(h, p, 3, 2);
        try {
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
            swing(p, plain, 4);
            float bare = 100 - plain.getHealth();
            h.assertTrue(Imbue.start(p, Element.STONE), "Case the pickaxe");
            swing(p, coated, 4);
            h.assertTrue(Math.abs(100 - coated.getHealth() - bare - 2) < .01, "Stone adds two");
            h.assertTrue(Imbue.digSpeed(p, Blocks.STONE.defaultBlockState()) > 1, "Stone digs faster");
            h.assertTrue(Imbue.digSpeed(p, Blocks.DIRT.defaultBlockState()) == 1, "But not dirt");
            cleanup(p, plain, coated);
            h.succeed();
        } catch (RuntimeException | AssertionError e) { cleanup(p, plain, coated); throw e; }
    }

    @GameTest(template = "rewind_empty", batch = "conjure.frost_wear", timeoutTicks = 60)
    public static void aFrostEdgeTakesTheToolsWear(GameTestHelper h) {
        ServerPlayer p = player(h, ModAbilities.CRYOKINESIS_ID);
        try {
            ItemStack sword = sword(p);
            h.assertTrue(Imbue.start(p, Element.FROST), "Coat the sword");
            sword.setDamageValue(6);
            h.runAfterDelay(3, () -> {
                h.assertTrue(sword.getDamageValue() == 0, "The ice took the wear: " + sword.getDamageValue());
                cleanup(p);
                h.succeed();
            });
        } catch (RuntimeException | AssertionError e) { cleanup(p); throw e; }
    }

    @GameTest(template = "rewind_empty", batch = "conjure.armor_schedule", timeoutTicks = 80)
    public static void armourLandsFromTheFeetUpOnBareSlotsOnly(GameTestHelper h) {
        ServerPlayer p = player(h, ModAbilities.CRYOKINESIS_ID);
        try {
            p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
            double base = p.getAttributeValue(Attributes.ARMOR);
            h.assertTrue(ConjuredArmor.start(p, Element.FROST), "Rime Mail starts");
            ConjuredArmor.Suit suit = ConjuredArmor.suit(p);
            h.assertFalse(suit.has(3), "No piece forms under a real helmet");
            h.assertTrue(suit.pieces() == 0 && p.getAttributeValue(Attributes.ARMOR) == base, "Nothing protects before it lands");
            h.runAfterDelay(ConjureGeometry.arrive(0) + 1, () -> {
                h.assertTrue(suit.worn(0) && !suit.worn(2), "The boots land first, the chest later");
                h.runAfterDelay(ConjureGeometry.formed() - ConjureGeometry.arrive(0) + 1, () -> {
                    double expected = base + ConjuredArmor.plate(Element.FROST, 0).armor() + ConjuredArmor.plate(Element.FROST, 1).armor()
                            + ConjuredArmor.plate(Element.FROST, 2).armor();
                    h.assertTrue(suit.pieces() == 3, "Three pieces on: " + suit.pieces());
                    h.assertTrue(Math.abs(p.getAttributeValue(Attributes.ARMOR) - expected) < .01,
                            "Armour " + p.getAttributeValue(Attributes.ARMOR) + ", expected " + expected);
                    // Putting real armour on over a piece takes that piece off.
                    p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
                    h.runAfterDelay(2, () -> {
                        h.assertFalse(suit.worn(2), "A real chestplate replaces the ice one");
                        h.assertTrue(p.getAttribute(Attributes.ARMOR).getModifier(ConjuredArmor.modifier(2)) == null, "And its protection goes with it");
                        ConjuredArmor.end(p, true);
                        for (int i = 0; i < 4; i++)
                            h.assertTrue(p.getAttribute(Attributes.ARMOR).getModifier(ConjuredArmor.modifier(i)) == null, "Ending it takes every piece off");
                        cleanup(p);
                        h.succeed();
                    });
                });
            });
        } catch (RuntimeException | AssertionError e) { cleanup(p); throw e; }
    }

    @GameTest(template = "rewind_empty", batch = "conjure.armor_break", timeoutTicks = 220)
    public static void aSpentPieceShattersAndGrowsBack(GameTestHelper h) {
        ServerPlayer p = player(h, ModAbilities.PHASING_ID);
        Mob brute = foe(h, p, 0, 1.2);
        try {
            h.assertTrue(ConjuredArmor.start(p, Element.STONE), "Bedrock Mail starts");
            ConjuredArmor.Suit suit = ConjuredArmor.suit(p);
            h.runAfterDelay(ConjureGeometry.formed() + 1, () -> {
                h.assertTrue(suit.pieces() == 4, "All four pieces on");
                h.assertTrue(p.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) > 0, "Stone is hard to knock back");
                float whole = suit.left(2);
                // A blow from a standing foe lands on the chest.
                p.invulnerableTime = 0;
                p.hurt(p.damageSources().mobAttack(brute), 5);
                h.assertTrue(suit.left(2) < whole && suit.worn(0), "The chest took the blow, the boots didn't: " + suit.left(2));
                for (int i = 0; i < 6 && suit.worn(2); i++) { p.invulnerableTime = 0; p.hurt(p.damageSources().mobAttack(brute), 5); }
                h.assertFalse(suit.worn(2), "The spent chest shattered");
                double stamina = PlayerEnergyService.getStamina(p);
                h.runAfterDelay(ConjureGeometry.REGROW + 8, () -> {
                    h.assertTrue(suit.worn(2) && Math.abs(suit.left(2) - ConjuredArmor.plate(Element.STONE, 2).integrity()) < .01,
                            "The chest grew back whole");
                    h.assertTrue(PlayerEnergyService.getStamina(p) < stamina, "Growing it back cost stamina");
                    cleanup(p, brute);
                    h.succeed();
                });
            });
        } catch (RuntimeException | AssertionError e) { cleanup(p, brute); throw e; }
    }

    @GameTest(template = "rewind_empty", batch = "conjure.armor_covered", timeoutTicks = 40)
    public static void armourIsRefusedWhenEverySlotIsTaken(GameTestHelper h) {
        ServerPlayer p = player(h, ModAbilities.CRYOKINESIS_ID);
        try {
            for (EquipmentSlot slot : ConjureGeometry.SLOTS) p.setItemSlot(slot, new ItemStack(Items.LEATHER_BOOTS));
            p.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.LEATHER_LEGGINGS));
            p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.LEATHER_CHESTPLATE));
            p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
            h.assertFalse(ConjuredArmor.start(p, Element.FROST), "No bare slot, no armour");
            h.assertFalse(ConjuredArmor.wearing(p), "And nothing is kept up");
            cleanup(p);
            h.succeed();
        } catch (RuntimeException | AssertionError e) { cleanup(p); throw e; }
    }

    @GameTest(template = "rewind_empty", batch = "conjure.loadout", timeoutTicks = 40)
    public static void giftsAreKeysForTheirPowersOnly(GameTestHelper h) {
        ServerPlayer p = player(h, ModAbilities.CRYOKINESIS_ID);
        try {
            var keys = Loadout.available(p, ModAbilities.CRYOKINESIS_ID).stream().map(e -> e.key()).toList();
            h.assertTrue(keys.contains("cryo_imbue") && keys.contains("cryo_armor"), "Cryokinesis lists both gifts: " + keys);
            AbilityAction coat = Loadout.resolve(p, ModAbilities.CRYOKINESIS_ID, "cryo_imbue");
            h.assertTrue(coat != null, "The coat resolves as a key");
            h.assertTrue(Loadout.resolve(p, ModAbilities.CRYOKINESIS_ID, "phasing_armor") == null, "Not another power's gift");
            h.assertTrue(ConjureActions.of(ModAbilities.PYROKINESIS_ID).size() == 1, "Pyrokinesis has a coat and no armour");
            h.assertTrue(ConjureActions.of(ModAbilities.FLIGHT_ID).isEmpty(), "Flight has neither");
            h.assertTrue(coat.definition().unlockLevel() == ConjureActions.IMBUE_TIER, "The coat opens at its tier");
            // Through the action: refused with nothing to coat, and a press while coated lets it go.
            var context = new AbilityUseContext(p, ModAbilities.CRYOKINESIS_ID, 5, false);
            h.assertFalse(coat.canUse(context), "Refused with an empty hand");
            sword(p);
            h.assertTrue(coat.canUse(context) && coat.activate(context) == com.jayptucker.heroesevolved.ability.AbilityActivationResult.SUCCESS && Imbue.coated(p), "Coats the sword");
            h.assertTrue(coat.deactivateOnPress(context) && coat.deactivate(context) && !Imbue.coated(p), "A second press lets it go");
            cleanup(p);
            h.succeed();
        } catch (RuntimeException | AssertionError e) { cleanup(p); throw e; }
    }
}

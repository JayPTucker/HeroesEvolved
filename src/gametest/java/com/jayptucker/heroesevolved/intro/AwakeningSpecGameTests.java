package com.jayptucker.heroesevolved.intro;

import com.jayptucker.heroesevolved.PowerOwnershipTestSupport;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.entity.EntityCarryService;
import com.jayptucker.heroesevolved.events.AwakeningService;
import com.jayptucker.heroesevolved.flight.FlightService;
import com.jayptucker.heroesevolved.hydro.HydroGeometry;
import com.jayptucker.heroesevolved.hydro.HydroService;
import com.jayptucker.heroesevolved.invisibility.ForceFieldService;
import com.jayptucker.heroesevolved.phasing.EarthGeometry;
import com.jayptucker.heroesevolved.shapeshift.ShapeshiftTricks;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

/**
 * The December 2026 awakenings: who a power may wake for, what it needs nearby, an empath taking another power's
 * shape, and the releases that changed (the shield that bursts, the minds turned on each other, the chain of lightning,
 * the wave, the ground thrown out, the fracture that leaves nothing behind).
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class AwakeningSpecGameTests {
    private static ServerPlayer player(GameTestHelper helper, String name, int x, int z) {
        ServerPlayer player = new FakePlayer(helper.getLevel(), new GameProfile(UUID.randomUUID(), name)) {
            @Override public boolean isInvulnerableTo(DamageSource source) { return false; }
            @Override public void teleportTo(ServerLevel level, double x, double y, double z, float yaw, float pitch) { absMoveTo(x, y, z, yaw, pitch); }
        };
        player.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(x, 2, z))));
        helper.getLevel().addNewPlayer(player);
        return player;
    }

    private static Zombie husk(GameTestHelper helper, Entity near, double dx, double dz, boolean ai) {
        Zombie zombie = EntityType.HUSK.create(helper.getLevel());
        zombie.setNoAi(!ai);
        zombie.moveTo(near.getX() + dx, near.getY(), near.getZ() + dz);
        helper.getLevel().addFreshEntity(zombie);
        return zombie;
    }

    private static void remove(ServerPlayer... players) {
        for (ServerPlayer player : players) {
            EntityCarryService.release(player);
            PowerOwnershipTestSupport.release(player);
            PowerIntroService.forget(player);
            AwakeningService.forget(player);
            FlightService.stopForPowerRemoval(player);
            player.serverLevel().removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
        }
    }

    /** Radiation and Shapeshifting wake only for their owner: an ally going down doesn't wake them. */
    @GameTest(template = "rewind_empty", timeoutTicks = 40, batch = "AwakeningSpecGameTests.solo")
    public static void soloOnlyPowersDoNotWakeForAnAlly(GameTestHelper helper) {
        ServerPlayer owner = player(helper, "owner", 3, 6), ally = player(helper, "ally", 6, 6);
        Zombie zombie = husk(helper, ally, 1.5, 0, false);
        try {
            helper.assertTrue(Danger.soloOnly("radiation") && Danger.soloOnly("shapeshifting") && Danger.soloOnly("worldwalking") && !Danger.soloOnly("pyrokinesis"),
                    "Radiation, Shapeshifting and Worldwalking are the solo-only powers");
            ally.setHealth(3);
            AwakeningService.recordCombat(ally, ally.damageSources().mobAttack(zombie));
            helper.assertTrue(PlayerAbilityService.assignDormantAbility(owner, ModAbilities.RADIATION_ID), "Dormant radiation assigned");
            helper.assertTrue(!AwakeningService.answerAlly(owner), "Radiation doesn't wake for an ally");
            PlayerAbilityService.removeAssignedAbility(owner);
            PowerOwnershipTestSupport.release(owner);
            helper.assertTrue(PlayerAbilityService.assignDormantAbility(owner, ModAbilities.SHAPESHIFTING_ID), "Dormant shapeshifting assigned");
            helper.assertTrue(!AwakeningService.answerAlly(owner), "Shapeshifting doesn't wake for an ally");
            PlayerAbilityService.removeAssignedAbility(owner);
            PowerOwnershipTestSupport.release(owner);
            helper.assertTrue(PlayerAbilityService.assignDormantAbility(owner, ModAbilities.PYROKINESIS_ID), "Dormant pyrokinesis assigned");
            helper.assertTrue(AwakeningService.answerAlly(owner), "Pyrokinesis does");
            helper.succeed();
        } finally { zombie.discard(); remove(owner, ally); }
    }

    /** Hydrokinesis wakes only with water near; the one kill line is shared and spares bosses and players. */
    @GameTest(template = "rewind_empty", timeoutTicks = 40, batch = "AwakeningSpecGameTests.water")
    public static void hydrokinesisNeedsWaterNear(GameTestHelper helper) {
        ServerPlayer owner = player(helper, "owner", 6, 6);
        Zombie zombie = husk(helper, owner, 1.5, 0, false);
        BlockPos pool = helper.absolutePos(new BlockPos(1, 2, 1));
        try {
            Danger.forgetWater();
            helper.assertTrue(Danger.lethal(zombie), "A husk is under the kill line");
            helper.assertTrue(!Danger.lethal(owner), "A player never is");
            helper.assertTrue(PlayerAbilityService.assignDormantAbility(owner, ModAbilities.HYDROKINESIS_ID), "Dormant hydrokinesis assigned");
            AwakeningService.recordCombat(owner, owner.damageSources().mobAttack(zombie));
            owner.setHealth(3);
            // Another arena's pool may be in reach; only test the refusal when nothing is.
            if (!Danger.nearWater(owner)) {
                AwakeningService.tick(owner);
                helper.assertTrue(AwakeningService.hasDormantPower(owner), "With no water near, hydrokinesis can't wake");
            }
            helper.getLevel().setBlock(pool, Blocks.WATER.defaultBlockState(), 3);
            Danger.forgetWater();
            helper.assertTrue(Danger.nearWater(owner), "A pool in the arena is water near enough");
            AwakeningService.tick(owner);
            helper.assertTrue(!AwakeningService.hasDormantPower(owner), "With water near, it wakes");
            helper.succeed();
        } finally {
            helper.getLevel().setBlock(pool, Blocks.AIR.defaultBlockState(), 3);
            Danger.forgetWater();
            zombie.discard();
            remove(owner);
        }
    }

    /** An empath waking takes the shape of the power beside them, and it plays as that power's awakening. */
    @GameTest(template = "rewind_empty", timeoutTicks = 200, batch = "AwakeningSpecGameTests.mimic")
    public static void anEmpathAwakensAsThePowerBesideThem(GameTestHelper helper) {
        ServerPlayer empath = player(helper, "empath", 6, 6), source = player(helper, "source", 9, 6);
        Zombie zombie = husk(helper, empath, 0, 2, false);
        try {
            helper.assertTrue(PlayerAbilityService.assignDormantAbility(source, ModAbilities.PYROKINESIS_ID)
                    && PlayerAbilityService.unlockAbility(source, ModAbilities.PYROKINESIS_ID), "The source holds pyrokinesis");
            helper.assertTrue(PlayerAbilityService.assignDormantAbility(empath, ModAbilities.MIMICRY_ID), "Dormant mimicry assigned");
            AwakeningService.recordCombat(empath, empath.damageSources().mobAttack(zombie));
            empath.setHealth(3);
            AwakeningService.tick(empath);
            helper.assertTrue(!AwakeningService.hasDormantPower(empath), "The empath wakes");
            helper.assertTrue("empathic_mimicry".equals(PowerIntroService.acting(empath)), "It begins as its own");
        } catch (RuntimeException failure) { zombie.discard(); remove(empath, source); throw failure; }
        float before = zombie.getHealth();
        helper.runAfterDelay(com.jayptucker.heroesevolved.mimicry.MimicMotion.AWAKENED + 4, () -> {
            try {
                helper.assertTrue("pyrokinesis".equals(PowerIntroService.acting(empath)),
                        "At its peak it takes the shape of the power beside it (" + PowerIntroService.acting(empath) + ")");
            } catch (RuntimeException failure) { zombie.discard(); remove(empath, source); throw failure; }
        });
        helper.runAfterDelay(com.jayptucker.heroesevolved.mimicry.MimicMotion.AWAKENED
                + com.jayptucker.heroesevolved.pyro.PyroMotion.AWAKENED + 12, () -> {
            try {
                helper.assertTrue(!zombie.isAlive() || zombie.getHealth() <= before - 10,
                        "The copied ring of fire burns the husk hard (" + zombie.getHealth() + " of " + before + ")");
                helper.succeed();
            } finally { zombie.discard(); remove(empath, source); }
        });
    }

    /** Invisibility for an ally: a shield nothing gets through, and it bursts when it ends. */
    @GameTest(template = "rewind_empty", timeoutTicks = 60, batch = "AwakeningSpecGameTests.shield")
    public static void anAllysShieldBurstsWhenItEnds(GameTestHelper helper) {
        ServerPlayer owner = player(helper, "owner", 3, 6), ally = player(helper, "ally", 7, 6);
        Zombie zombie = husk(helper, ally, 2, 0, false);
        float health = zombie.getHealth();
        try {
            zombie.setTarget(ally);
            ForceFieldService.awakenShield(owner, ally, 20);
            helper.assertTrue(ForceFieldService.awakenShielded(ally), "The ally is inside the shield");
        } catch (RuntimeException failure) { zombie.discard(); remove(owner, ally); throw failure; }
        helper.runAfterDelay(26, () -> {
            try {
                helper.assertTrue(!ForceFieldService.awakenShielded(ally), "The shield has ended");
                helper.assertTrue(zombie.getHealth() <= health - ForceFieldService.AWAKEN_BURST_DAMAGE + .01F,
                        "Its burst hurts what was on them (" + zombie.getHealth() + ")");
                helper.succeed();
            } finally { zombie.discard(); remove(owner, ally); }
        });
    }

    /** Telepathy turns the mobs on a ward on each other. */
    @GameTest(template = "rewind_empty", timeoutTicks = 40, batch = "AwakeningSpecGameTests.telepathy")
    public static void telepathyTurnsAttackersOnEachOther(GameTestHelper helper) {
        ServerPlayer owner = player(helper, "owner", 6, 6);
        Zombie a = husk(helper, owner, 2, 0, false), b = husk(helper, owner, -2, 0, false);
        try {
            WardRelease.shout(owner, owner, List.of(a, b));
            helper.assertTrue(a.getTarget() == b && b.getTarget() == a, "Each husk goes for the other");
            helper.assertTrue(ShapeshiftTricks.turned(a) && ShapeshiftTricks.turned(b), "And won't be talked out of it");
            helper.succeed();
        } finally { a.discard(); b.discard(); remove(owner); }
    }

    /** Electrokinesis for an ally: a chain of lightning through every attacker, cutting down the weak. */
    @GameTest(template = "rewind_empty", timeoutTicks = 60, batch = "AwakeningSpecGameTests.chain")
    public static void lightningChainsThroughAnAllysAttackers(GameTestHelper helper) {
        ServerPlayer owner = player(helper, "owner", 3, 6), ally = player(helper, "ally", 8, 6);
        Zombie a = husk(helper, ally, 2, 0, false), b = husk(helper, ally, 0, 2, false), c = husk(helper, ally, -1, -2, false);
        for (Zombie z : List.of(a, b, c)) z.setTarget(ally);
        try {
            WardRelease.chain(owner, ally);
        } catch (RuntimeException failure) { a.discard(); b.discard(); c.discard(); remove(owner, ally); throw failure; }
        helper.runAfterDelay(1 + 3 * WardRelease.CHAIN_STEP + 4, () -> {
            try {
                helper.assertTrue(!a.isAlive() && !b.isAlive() && !c.isAlive(), "Every husk under the kill line is cut down");
                helper.assertTrue(ally.isAlive() && ally.getHealth() == ally.getMaxHealth(), "The ally is untouched");
                helper.succeed();
            } finally { a.discard(); b.discard(); c.discard(); remove(owner, ally); }
        });
    }

    /** Hydrokinesis alone: the wave lands as it breaks outward, and drowns what is under the kill line. */
    @GameTest(template = "rewind_empty", timeoutTicks = 60, batch = "AwakeningSpecGameTests.wave")
    public static void theWaveDrownsTheWeakAsItBreaks(GameTestHelper helper) {
        ServerPlayer owner = player(helper, "owner", 6, 6);
        Zombie near = husk(helper, owner, 4, 0, false), far = husk(helper, owner, 0, HydroGeometry.AWAKEN_REACH + 3, false);
        try {
            HydroService.awaken(owner, owner, List.of());
            helper.assertTrue(near.isAlive(), "Nothing lands before the wave breaks");
        } catch (RuntimeException failure) { near.discard(); far.discard(); remove(owner); throw failure; }
        helper.runAfterDelay(HydroGeometry.AWAKEN_FLING + 2, () -> {
            try {
                helper.assertTrue(!near.isAlive(), "The husk in reach is drowned");
                helper.assertTrue(far.isAlive() && far.getHealth() == far.getMaxHealth(), "The one beyond the reach is untouched");
                helper.succeed();
            } finally { near.discard(); far.discard(); remove(owner); }
        });
    }

    /**
     * Geokinesis alone: the rocks fly out on their beat and throw everything with them, unhurt; Quake's fracture leaves
     * nothing behind; Flight's take-off blows a crater whose blocks drop.
     */
    @GameTest(template = "rewind_empty", timeoutTicks = 160, batch = "AwakeningSpecGameTests.ground")
    public static void theGroundIsThrownOutOnItsBeat(GameTestHelper helper) {
        ServerPlayer owner = player(helper, "owner", 6, 6);
        Zombie zombie = husk(helper, owner, 3, 0, true);
        PlayerAbilityService.grantAbility(owner, ModAbilities.PHASING_ID);
        double[] before = {0};
        int release = com.jayptucker.heroesevolved.phasing.GeoMotion.AWAKENED + 1;
        helper.runAfterDelay(release + EarthGeometry.AWAKEN_THROW - 2, () -> before[0] = zombie.distanceTo(owner));
        helper.runAfterDelay(release + EarthGeometry.AWAKEN_THROW + 8, () -> {
            try {
                helper.assertTrue(zombie.distanceTo(owner) > before[0] + 2,
                        "The husk is thrown out with the rocks (" + before[0] + " -> " + zombie.distanceTo(owner) + ")");
                helper.assertTrue(zombie.getHealth() == zombie.getMaxHealth(), "Thrown, not hurt (" + zombie.getHealth() + ")");
                helper.assertTrue(EarthGeometry.awakenRock(Vec3.ZERO, 0, EarthGeometry.AWAKEN_THROW + EarthGeometry.AWAKEN_FLY)
                        .horizontalDistance() > EarthGeometry.AWAKEN_REACH - .01, "The drawn rocks reach the edge as the throw lands");
                helper.succeed();
            } finally { zombie.discard(); remove(owner); }
        });
    }

    /**
     * Invisibility alone: the burst lands before the fade, so it neither gives the owner away nor turns what it hit back
     * on them, and the fade outlasts the release that gave it (the preview's owner was once beaten standing still: the
     * fade ended on the next tick, because the awakening locks its owner's powers while it plays).
     */
    @GameTest(template = "rewind_empty", timeoutTicks = 120, batch = "AwakeningSpecGameTests.fade")
    public static void theFadesBurstDoesNotGiveItAway(GameTestHelper helper) {
        ServerPlayer owner = player(helper, "owner", 6, 6);
        Zombie zombie = husk(helper, owner, 3, 0, true);
        zombie.setTarget(owner);
        PlayerAbilityService.grantAbility(owner, ModAbilities.INVISIBILITY_ID);
        helper.runAfterDelay(com.jayptucker.heroesevolved.invisibility.ForceMotion.AWAKENED + 5, () -> {
            try {
                helper.assertTrue(zombie.getHealth() < zombie.getMaxHealth(), "The burst lands (" + zombie.getHealth() + ")");
                helper.assertTrue(com.jayptucker.heroesevolved.invisibility.InvisibilityService.isUnseen(owner),
                        "The owner is still unseen after their own burst, while the release plays");
                helper.assertTrue(zombie.getTarget() != owner, "The husk has lost the owner");
                helper.assertTrue(zombie.getLastHurtByMob() != owner, "The husk forgets who hit it");
                helper.succeed();
            } finally { zombie.discard(); remove(owner); }
        });
    }

    /**
     * A telepath's surge plants its suggestions itself: the attacker is sent away and no menu opens over the owner's view
     * (the surge once opened Plant a Suggestion mid-fight, and it stayed open over everything after).
     */
    @GameTest(template = "rewind_empty", timeoutTicks = 120, batch = "AwakeningSpecGameTests.surge")
    public static void aTelepathsSurgeOpensNoMenu(GameTestHelper helper) {
        ServerPlayer owner = player(helper, "owner", 6, 6);
        Zombie zombie = husk(helper, owner, 4, 0, true);
        PlayerAbilityService.grantAbility(owner, ModAbilities.TELEPATHY_ID);
        PowerIntroService.forget(owner);
        Surge.begin(owner, owner, ModAbilities.TELEPATHY_ID);
        helper.runAfterDelay(40, () -> {
            try {
                helper.assertTrue(!com.jayptucker.heroesevolved.telepathy.SuggestionService.choosing(owner),
                        "No suggestion menu waits on the owner");
                helper.assertTrue(com.jayptucker.heroesevolved.telepathy.SuggestionService.ordered(zombie),
                        "The attacker is following a planted suggestion");
                helper.succeed();
            } finally {
                com.jayptucker.heroesevolved.telepathy.SuggestionService.forget(owner);
                zombie.discard(); remove(owner);
            }
        });
    }

    /**
     * A fighting power's surge throws its combo whatever its owner holds: every new player wakes holding Guynorman's
     * photo, and the surge once did nothing for them at all.
     */
    @GameTest(template = "rewind_empty", timeoutTicks = 140, batch = "AwakeningSpecGameTests.hands")
    public static void aSurgeFightsWhateverIsInHand(GameTestHelper helper) {
        ServerPlayer owner = player(helper, "owner", 6, 6);
        Zombie zombie = husk(helper, owner, 2, 0, false);
        PlayerAbilityService.grantAbility(owner, ModAbilities.PYROKINESIS_ID);
        PowerIntroService.forget(owner);
        owner.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.PAPER));
        Surge.begin(owner, owner, ModAbilities.PYROKINESIS_ID);
        helper.runAfterDelay(50, () -> {
            try {
                helper.assertTrue(!owner.getMainHandItem().isEmpty(), "The owner still holds what they held");
                helper.assertTrue(zombie.getHealth() < zombie.getMaxHealth(),
                        "The surge's combo lands with something in hand (" + zombie.getHealth() + ")");
                helper.succeed();
            } finally { zombie.discard(); remove(owner); }
        });
    }

    /** Quake's fracture breaks the ground and drops nothing. */
    @GameTest(template = "rewind_empty", timeoutTicks = 180, batch = "AwakeningSpecGameTests.quake")
    public static void quakesFractureDropsNothing(GameTestHelper helper) {
        ServerPlayer quaker = player(helper, "quaker", 6, 6);
        BlockPos stone = quaker.blockPosition().offset(3, 0, 0);
        helper.getLevel().setBlock(stone, Blocks.STONE.defaultBlockState(), 3);
        PlayerAbilityService.grantAbility(quaker, ModAbilities.QUAKE_ID);
        int after = com.jayptucker.heroesevolved.quake.QuakeMotion.AWAKENED + Crater.QUAKE_TICKS + 6;
        helper.runAfterDelay(after, () -> {
            try {
                helper.assertTrue(helper.getLevel().getBlockState(stone).isAir(), "The fracture breaks the stone");
                // Only what the fracture could have dropped: items younger than the release.
                List<ItemEntity> drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class,
                        new AABB(quaker.blockPosition()).inflate(14), item -> item.getAge() <= Crater.QUAKE_TICKS + 10);
                helper.assertTrue(drops.isEmpty(), "Nothing drops from the fracture (" + drops.size() + ")");
                helper.succeed();
            } finally { remove(quaker); }
        });
    }

    /** Flight's take-off blows a small crater out of the ground, and its blocks drop. */
    @GameTest(template = "rewind_empty", timeoutTicks = 120, batch = "AwakeningSpecGameTests.takeoff", skyAccess = true)
    public static void flightsTakeoffCraterDropsItsBlocks(GameTestHelper helper) {
        ServerPlayer flyer = player(helper, "flyer", 6, 6);
        BlockPos under = flyer.blockPosition().below();
        helper.getLevel().setBlock(under, Blocks.DIRT.defaultBlockState(), 3);
        PlayerAbilityService.grantAbility(flyer, ModAbilities.FLIGHT_ID);
        helper.runAfterDelay(com.jayptucker.heroesevolved.flight.FlightMotion.AWAKENED + Crater.TAKEOFF_TICKS + 6, () -> {
            try {
                helper.assertTrue(helper.getLevel().getBlockState(under).isAir(), "The take-off blows the ground out");
                List<ItemEntity> drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(under).inflate(8),
                        item -> item.getItem().is(Blocks.DIRT.asItem()));
                helper.assertTrue(!drops.isEmpty(), "Its blocks drop, just in case");
                helper.succeed();
            } finally { remove(flyer); }
        });
    }
}

package com.jayptucker.heroesevolved.electro;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.vehicle.Minecart;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

/**
 * Electrokinesis surges through metal (Trello #233, {@link Conduction}): a hit on a foe standing on iron runs on through
 * the iron to every other foe touching it, on the tick the crawl reaches them and not before; a bolt ending on rails
 * reaches the mob riding a minecart on them; the caster and their pets are spared; a shock a surge gives never starts
 * another; a held stream surges at most every {@link ElectroGeometry#SURGE_GAP} ticks; and what conducts is one tag.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class ConductionGameTests {
    private static ServerPlayer electro(GameTestHelper h, BlockPos at) {
        ServerPlayer p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "surge-test")) {
            @Override public boolean isInvulnerableTo(DamageSource damage) { return false; }
        };
        try {
            Connection connection = p.connection.getConnection();
            java.lang.reflect.Field channel = Connection.class.getDeclaredField("channel"); channel.setAccessible(true);
            if (connection.channel() == null) channel.set(connection, new EmbeddedChannel());
            java.lang.reflect.Field grace = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
            grace.setAccessible(true); grace.setInt(p, 0);
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(at)));
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty()
                .assignDormant(ModAbilities.ELECTROKINESIS_ID).unlock(ModAbilities.ELECTROKINESIS_ID));
        PlayerProgressionService.setLevel(p, 5);
        PlayerEnergyService.restore(p, PlayerEnergyService.getMaximumEnergy(p));
        return p;
    }

    private static <T extends Mob> T still(GameTestHelper h, EntityType<T> type, BlockPos at) {
        T mob = h.spawn(type, at);
        mob.setNoAi(true); mob.setPersistenceRequired();
        return mob;
    }

    private static void done(ServerPlayer p) {
        ElectroService.forget(p);
        p.discard();
    }

    /**
     * A pool one block deep, x0..x1 by z0..z1 inside a stone rim, on a stone floor with open air above: it may run past
     * the 12-block template, so it lays its own floor and clears the world's terrain over it.
     */
    private static void pool(GameTestHelper h, int x0, int x1, int z0, int z1) {
        for (int x = x0 - 1; x <= x1 + 1; x++)
            for (int z = z0 - 1; z <= z1 + 1; z++) {
                boolean rim = x < x0 || x > x1 || z < z0 || z > z1;
                h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
                h.setBlock(new BlockPos(x, 1, z), rim ? Blocks.STONE.defaultBlockState() : Blocks.WATER.defaultBlockState());
                for (int y = 2; y <= 4; y++) h.setBlock(new BlockPos(x, y, z), Blocks.AIR);
            }
    }

    /**
     * Trello #272: water conducts like metal. A hit on a foe in a pool runs through the water to a foe ten blocks along it
     * as the current gets there, but not to one past 24 blocks, one in another pond six blocks off, or the caster's pet.
     */
    @GameTest(template = "rewind_empty", batch = "electro.surge.water", timeoutTicks = 100)
    public static void aHitOnAFoeInWaterRunsThroughTheWaterToFoesInIt(GameTestHelper h) {
        pool(h, 1, 30, 1, 3);
        pool(h, 1, 3, 7, 9);
        h.setBlock(new BlockPos(8, 1, 8), Blocks.STONE);
        ServerPlayer p = electro(h, new BlockPos(8, 2, 8));
        var struck = still(h, EntityType.HUSK, new BlockPos(2, 1, 2));
        var near = still(h, EntityType.HUSK, new BlockPos(12, 1, 2));
        var far = still(h, EntityType.HUSK, new BlockPos(29, 1, 2));
        var other = still(h, EntityType.HUSK, new BlockPos(2, 1, 8));
        Wolf pet = still(h, EntityType.WOLF, new BlockPos(5, 1, 2));
        pet.tame(p);
        h.assertTrue(Conduction.inWater(near) != null && Conduction.inWater(other) != null && Conduction.inWater(p) == null,
                "(the foes stand in water, the caster on dry stone)");
        float nearHealth = near.getHealth(), farHealth = far.getHealth(), otherHealth = other.getHealth(), petHealth = pet.getHealth();
        ElectroService.shock(p, struck, 6);
        h.assertTrue(Conduction.pending(near) == 1, "The foe ten blocks along the water is reached");
        h.assertTrue(Conduction.pending(far) == 0 && Conduction.pending(other) == 0 && Conduction.pending(pet) == 0
                && Conduction.pending(p) == 0 && Conduction.pending(struck) == 0,
                "Not one past 24 blocks, one in another pond, the pet, the caster on land, or the one struck");
        int arrives = ElectroGeometry.surgeArrives(10);
        h.runAfterDelay(arrives - 2, () -> h.assertTrue(near.getHealth() == nearHealth, "Not before the current gets there"));
        h.runAfterDelay(arrives + 2, () -> {
            h.assertTrue(near.getHealth() < nearHealth, "It shocks the foe as the current reaches it");
            h.assertTrue(far.getHealth() == farHealth && other.getHealth() == otherHealth && pet.getHealth() == petHealth,
                    "Out of reach, in other water, or a friend: untouched");
            done(p);
            h.succeed();
        });
    }

    /** Trello #272: the caster standing in the water their current runs through takes a jolt, once, however it comes back. */
    @GameTest(template = "rewind_empty", batch = "electro.surge.water.self", timeoutTicks = 100)
    public static void theCasterInTheSameWaterTakesAJolt(GameTestHelper h) {
        pool(h, 1, 12, 1, 3);
        ServerPlayer p = electro(h, new BlockPos(6, 1, 2));
        var struck = still(h, EntityType.HUSK, new BlockPos(2, 1, 2));
        var foe = still(h, EntityType.HUSK, new BlockPos(10, 1, 2));
        h.assertTrue(Conduction.inWater(p) != null, "(the caster stands in the pool)");
        float mine = p.getHealth();
        ElectroService.shock(p, struck, 6);
        h.assertTrue(Conduction.pending(p) == 1 && Conduction.pending(foe) == 1, "The current comes for the caster too, and the other foe");
        ElectroService.shock(p, struck, 6);
        h.assertTrue(Conduction.pending(p) == 1, "A second hit at once doesn't search the same water again");
        h.runAfterDelay(ElectroGeometry.surgeArrives(8) + 2, () -> {
            float jolted = p.getHealth();
            h.assertTrue(jolted < mine, "The caster takes a jolt (" + mine + " to " + jolted + ")");
            h.assertTrue(!ElectroService.jolt(p, 2), "and no second jolt within " + ElectroGeometry.JOLT_GAP + " ticks");
            h.assertTrue(p.getHealth() == jolted, "(unhurt by it)");
            done(p);
            h.succeed();
        });
    }

    /** Trello #272: a bolt ending in water (a strike on a pond) electrifies it, out to the foes in it. */
    @GameTest(template = "rewind_empty", batch = "electro.surge.water.bolt", timeoutTicks = 60)
    public static void aBoltEndingInWaterElectrifiesIt(GameTestHelper h) {
        pool(h, 1, 14, 1, 3);
        h.setBlock(new BlockPos(7, 1, 6), Blocks.STONE);
        ServerPlayer p = electro(h, new BlockPos(7, 2, 6));
        var foe = still(h, EntityType.HUSK, new BlockPos(10, 1, 2));
        BlockPos water = h.absolutePos(new BlockPos(2, 1, 2));
        int reached = Conduction.intoBlock(p, h.getLevel(), water, Vec3.atCenterOf(water), 8);
        h.assertTrue(reached == 1 && Conduction.pending(foe) == 1, "The bolt into the water reaches the foe in it: " + reached);
        float health = foe.getHealth();
        h.runAfterDelay(ElectroGeometry.surgeArrives(8) + 2, () -> {
            h.assertTrue(foe.getHealth() < health, "and shocks it");
            done(p);
            h.succeed();
        });
    }

    @GameTest(template = "rewind_empty", batch = "electro.surge.floor", timeoutTicks = 100)
    public static void aHitOnAFoeOnIronSurgesToEveryoneElseOnItAsTheCrawlArrives(GameTestHelper h) {
        // An iron floor four blocks long; the caster stands on it too, a pet beside them, a foe on stone off the end.
        for (int x = 1; x <= 8; x++) for (int z = 1; z <= 3; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.IRON_BLOCK);
        h.setBlock(new BlockPos(8, 1, 7), Blocks.STONE);
        ServerPlayer p = electro(h, new BlockPos(4, 2, 2));
        var struck = still(h, EntityType.HUSK, new BlockPos(1, 2, 2));
        var far = still(h, EntityType.HUSK, new BlockPos(8, 2, 2));
        var off = still(h, EntityType.HUSK, new BlockPos(8, 2, 7));
        Wolf pet = still(h, EntityType.WOLF, new BlockPos(5, 2, 3));
        pet.tame(p);
        h.assertFalse(ElectroService.hostile(p, pet), "(a tamed wolf is a friend)");
        float farHealth = far.getHealth(), offHealth = off.getHealth(), petHealth = pet.getHealth(), mine = p.getHealth();
        h.assertTrue(Conduction.touching(far) != null && Conduction.touching(off) == null, "(the far foe stands on the iron, the other on stone)");

        ElectroService.shock(p, struck, 6);
        h.assertTrue(Conduction.pending(far) == 1 && Conduction.pending(struck) == 0 && Conduction.pending(off) == 0
                && Conduction.pending(pet) == 0 && Conduction.pending(p) == 0,
                "Only the other foe on the iron is reached: not the one struck, not the caster, not the pet, not the foe on stone");
        h.assertTrue(far.getHealth() == farHealth, "The surge hasn't reached the far end yet");
        float afterFirst = struck.getHealth();

        // The struck foe touches x=1, the far one x=8: seven blocks along.
        int arrives = ElectroGeometry.surgeArrives(7);
        h.runAfterDelay(arrives - 2, () -> h.assertTrue(far.getHealth() == farHealth, "Not before the crawl gets there"));
        h.runAfterDelay(arrives + 2, () -> {
            h.assertTrue(far.getHealth() < farHealth, "It shocks the far foe as the crawl reaches it");
            h.assertTrue(Conduction.pending(struck) == 0, "A shock a surge gives never starts another (it would come back to the first foe)");
        });
        h.runAfterDelay(2 * arrives + 6, () -> {
            h.assertTrue(off.getHealth() == offHealth && pet.getHealth() == petHealth && p.getHealth() == mine,
                    "Off the metal, a pet and the caster are never shocked");
            h.assertTrue(struck.getHealth() == afterFirst, "The first foe is struck once");
            done(p);
            h.succeed();
        });
    }

    @GameTest(template = "rewind_empty", batch = "electro.surge.rails", timeoutTicks = 100)
    public static void aBoltOnTheRailsReachesTheMobRidingThem(GameTestHelper h) {
        for (int z = 1; z <= 9; z++) {
            h.setBlock(new BlockPos(5, 1, z), Blocks.STONE);
            h.setBlock(new BlockPos(5, 2, z), Blocks.RAIL);
        }
        ServerPlayer p = electro(h, new BlockPos(2, 2, 2));
        Minecart cart = h.spawn(EntityType.MINECART, new BlockPos(5, 2, 9));
        var rider = still(h, EntityType.HUSK, new BlockPos(5, 3, 9));
        rider.startRiding(cart, true);
        float health = rider.getHealth();
        BlockPos rail = h.absolutePos(new BlockPos(5, 2, 1));
        h.assertTrue(Conduction.intoBlock(p, h.getLevel(), rail, Vec3.atCenterOf(rail), 8) == 1, "A bolt on the rails reaches the cart's rider");
        BlockPos stone = h.absolutePos(new BlockPos(2, 1, 8));
        h.setBlock(new BlockPos(2, 1, 8), Blocks.STONE);
        h.assertTrue(Conduction.intoBlock(p, h.getLevel(), stone, Vec3.atCenterOf(stone).add(0, .5, 0), 8) == 0, "A bolt on stone goes nowhere");
        h.runAfterDelay(ElectroGeometry.surgeArrives(8) + 2, () -> {
            h.assertTrue(rider.getHealth() < health, "The rider is shocked as the current gets there");
            done(p);
            h.succeed();
        });
    }

    @GameTest(template = "rewind_empty", batch = "electro.surge.stream")
    public static void aHeldStreamSurgesOnlyNowAndThen(GameTestHelper h) {
        for (int x = 1; x <= 6; x++) h.setBlock(new BlockPos(x, 1, 5), Blocks.COPPER_BLOCK);
        ServerPlayer p = electro(h, new BlockPos(3, 2, 9));
        var held = still(h, EntityType.HUSK, new BlockPos(1, 2, 5));
        still(h, EntityType.HUSK, new BlockPos(6, 2, 5));
        try {
            h.assertTrue(Conduction.fromHit(p, held, 2, true) == 1, "A stream on a foe on copper surges to the other one");
            h.assertTrue(Conduction.fromHit(p, held, 2, true) == 0, "Held, it doesn't surge again on the next pulse");
            h.assertTrue(Conduction.fromHit(p, held, 2, false) == 0, "and a foe just shocked by a surge waits out the gap");
        } finally { done(p); }
        h.succeed();
    }

    /**
     * A caster who leaves (logs out, changes worlds) lands nothing in their name: the shocks still crawling to foes were
     * once landed as that player's hits after they had gone.
     */
    @GameTest(template = "rewind_empty", batch = "electro.surge.gone", timeoutTicks = 60)
    public static void aCasterWhoLeavesLandsNothingAfterwards(GameTestHelper h) {
        for (int x = 1; x <= 6; x++) h.setBlock(new BlockPos(x, 1, 5), Blocks.COPPER_BLOCK);
        ServerPlayer p = electro(h, new BlockPos(3, 2, 9));
        var struck = still(h, EntityType.HUSK, new BlockPos(1, 2, 5));
        var other = still(h, EntityType.HUSK, new BlockPos(6, 2, 5));
        float health = other.getHealth();
        try {
            h.assertTrue(Conduction.fromHit(p, struck, 4, false) == 1 && Conduction.pending(other) == 1, "The surge is on its way");
            ElectroService.forget(p);
            h.assertTrue(Conduction.pending(other) == 0, "The caster is gone: what was on its way is dropped");
        } finally { done(p); }
        h.runAfterDelay(ElectroGeometry.surgeArrives(6) + 2, () -> {
            h.assertTrue(other.getHealth() == health, "and never lands");
            h.succeed();
        });
    }

    /**
     * A surge works the bulbs it runs through, but only where the caster may change blocks: the metal once flipped bulbs
     * and fired rods across a whole network into someone's base. A caster who can't build (here, in adventure mode, as
     * spawn protection or a claim would refuse them) leaves the bulb as it was.
     */
    @GameTest(template = "rewind_empty", batch = "electro.surge.bulb")
    public static void aSurgeWorksBulbsOnlyWhereTheCasterMayChangeBlocks(GameTestHelper h) {
        for (int x = 1; x <= 4; x++) h.setBlock(new BlockPos(x, 1, 5), Blocks.COPPER_BLOCK);
        h.setBlock(new BlockPos(5, 1, 5), Blocks.COPPER_BULB);
        ServerPlayer p = electro(h, new BlockPos(3, 2, 9));
        BlockPos entry = h.absolutePos(new BlockPos(1, 1, 5)), bulb = h.absolutePos(new BlockPos(5, 1, 5));
        try {
            p.setGameMode(net.minecraft.world.level.GameType.ADVENTURE);
            Conduction.intoBlock(p, h.getLevel(), entry, Vec3.atCenterOf(entry).add(0, .5, 0), 4);
            h.assertFalse(h.getLevel().getBlockState(bulb).getValue(net.minecraft.world.level.block.CopperBulbBlock.LIT),
                    "A caster who may not change blocks there leaves the bulb dark");
            p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            Conduction.intoBlock(p, h.getLevel(), entry, Vec3.atCenterOf(entry).add(0, .5, 0), 4);
            h.assertTrue(h.getLevel().getBlockState(bulb).getValue(net.minecraft.world.level.block.CopperBulbBlock.LIT),
                    "One who may lights it");
        } finally { done(p); }
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "electro.surge.tag")
    public static void whatConductsIsOneQuestion(GameTestHelper h) {
        for (var block : new net.minecraft.world.level.block.Block[] {Blocks.IRON_BLOCK, Blocks.IRON_BARS, Blocks.CHAIN, Blocks.RAIL,
                Blocks.POWERED_RAIL, Blocks.GOLD_BLOCK, Blocks.COPPER_BLOCK, Blocks.OXIDIZED_CUT_COPPER, Blocks.WAXED_COPPER_GRATE,
                Blocks.LIGHTNING_ROD, Blocks.ANVIL, Blocks.CAULDRON, Blocks.HOPPER, Blocks.IRON_DOOR, Blocks.LANTERN, Blocks.NETHERITE_BLOCK})
            h.assertTrue(Conduction.conductive(block.defaultBlockState()), block + " conducts");
        for (var block : new net.minecraft.world.level.block.Block[] {Blocks.STONE, Blocks.GLASS, Blocks.OAK_PLANKS, Blocks.AIR, Blocks.WATER})
            h.assertFalse(Conduction.conductive(block.defaultBlockState()), block + " doesn't");
        h.succeed();
    }
}

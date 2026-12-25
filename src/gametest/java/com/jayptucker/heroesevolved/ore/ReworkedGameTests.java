package com.jayptucker.heroesevolved.ore;

import com.jayptucker.heroesevolved.grid.GridDisruption;
import com.jayptucker.heroesevolved.helix.CellMachine;
import com.jayptucker.heroesevolved.helix.HelixMachines;
import com.jayptucker.heroesevolved.helix.MeteorDeflector;
import com.jayptucker.heroesevolved.helix.MeteorRadar;
import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.registry.ModBlocks;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.story.bunker.AlarmBeaconBlock;
import com.jayptucker.heroesevolved.story.bunker.AlarmBeaconBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Things that had no use in the new world and now do (docs/new-ores.md): the Fallfinder's and the Sky Shield's range upgrades,
 * a Block of Polarite holding the power up, an Alarm Beacon that keeps watch, an Anchor of Return and a Worldline Sigil out of the old End.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class ReworkedGameTests {
    @GameTest(template = "rewind_empty", batch = "ore.machines", timeoutTicks = 60)
    public static void rangeUpgradesWidenBothMachinesAndComeBackOut(GameTestHelper h) {
        NewHero hero = new NewHero(h, NewPowers.SUNBORN, 5);
        ServerLevel level = h.getLevel();
        ServerPlayer p = hero.p;
        BlockPos at = p.blockPosition().offset(2, 0, 2), other = at.east(3);
        hero.finish(1, () -> {
            try {
                level.setBlockAndUpdate(at, HelixMachines.METEOR_DEFLECTOR.get().defaultBlockState());
                level.setBlockAndUpdate(other, HelixMachines.METEOR_RADAR.get().defaultBlockState());
                var shield = (MeteorDeflector.Entity) level.getBlockEntity(at);
                hero.ok(shield.reach() == MeteorDeflector.GUARD && !shield.covers(Vec3.atCenterOf(at).add(60, 0, 0)), "48 blocks to begin with");
                ItemStack upgrades = new ItemStack(ModItems.DAMPENER_RANGE_UPGRADE.get(), 8);
                p.setItemInHand(InteractionHand.MAIN_HAND, upgrades);
                for (BlockPos on : new BlockPos[] {at, other}) for (int i = 0; i < 4; i++)
                    level.getBlockState(on).useItemOn(upgrades, level, p, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(on), Direction.UP, on, false));
                hero.ok(upgrades.getCount() == 2 && shield.upgrades() == CellMachine.UPGRADES, "Each takes three and gives the fourth back: " + upgrades.getCount());
                hero.ok(shield.reach() == 96 && shield.covers(Vec3.atCenterOf(at).add(60, -20, 60)) && !shield.covers(Vec3.atCenterOf(at).add(0, 97, 0)), "Three make it twice as wide: " + shield.reach());
                hero.ok(((MeteorRadar.Entity) level.getBlockEntity(other)).reach() == MeteorRadar.range(3) && MeteorRadar.range(3) == 8 * MeteorRadar.range(0), "And the Fallfinder hears eight times as far");
                shield.setPreviewing(true);
                var again = new MeteorDeflector.Entity(at, level.getBlockState(at));
                again.loadWithComponents(shield.saveWithFullMetadata(level.registryAccess()), level.registryAccess());
                hero.ok(again.upgrades() == 3 && again.previewing(), "Both are saved");
                // Lightning anywhere under it comes down on the lens and feeds it.
                shield.energy().set(0);
                LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
                bolt.setPos(Vec3.atBottomCenterOf(at.offset(4, 0, 0)));
                hero.add(bolt);
                hero.ok(shield.energy().getEnergyStored() == MeteorDeflector.BOLT_RF && bolt.position().distanceTo(Vec3.atCenterOf(at)) < 1.5, "It takes the lightning: " + shield.energy().getEnergyStored());
                level.destroyBlock(at, true);
                int out = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(at).inflate(3), e -> e.getItem().is(ModItems.DAMPENER_RANGE_UPGRADE.get()))
                        .stream().mapToInt(e -> { int n = e.getItem().getCount(); e.discard(); return n; }).sum();
                hero.ok(out == 3, "Broken, it gives them back: " + out);
            } finally { level.removeBlock(at, false); level.removeBlock(other, false); }
        });
    }

    @GameTest(template = "rewind_empty", batch = "ore.machines", timeoutTicks = 60)
    public static void aBlockOfPolariteHoldsThePowerUpRoundIt(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos middle = h.absolutePos(new BlockPos(5, 2, 5)), polarite = middle.east(20);
        level.setBlockAndUpdate(polarite, OreItems.POLARITE_BLOCK.get().defaultBlockState());
        h.runAfterDelay(2, () -> {
            try {
                GridDisruption.emp(null, level, middle, 32, 40);
                h.assertTrue(GridDisruption.jammed(level, middle), "A pulse stops what it reaches");
                h.assertTrue(!GridDisruption.jammed(level, polarite.east(3)) && !GridDisruption.jammed(level, polarite.west(11)), "And nothing within 12 blocks of a Block of Polarite");
                h.assertTrue(GridDisruption.jammed(level, polarite.west(14)), "Past that, it does");
            } finally { GridDisruption.clear(); level.removeBlock(polarite, false); }
            h.succeed();
        });
    }

    @GameTest(template = "rewind_empty", batch = "ore.beacon", timeoutTicks = 120)
    public static void anAlarmBeaconKeepsWatchForWhatIsWorthWakingFor(GameTestHelper h) {
        NewHero hero = new NewHero(h, NewPowers.SUNBORN, 5);
        ServerLevel level = h.getLevel();
        BlockPos at = hero.p.blockPosition().offset(0, 3, 6);
        hero.check(() -> {
            hero.ok(AlarmBeaconBlockEntity.danger(hero.foe(3, 3, true)), "A raider is danger");
            LivingEntity zombie = EntityType.ZOMBIE.create(level);
            hero.ok(!AlarmBeaconBlockEntity.danger(zombie), "A zombie in the dark is not");
            zombie.discard();
            level.setBlockAndUpdate(at.above(), Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(at, ModBlocks.ALARM_BEACON.get().defaultBlockState().setValue(AlarmBeaconBlock.LIT, false).setValue(AlarmBeaconBlock.WATCH, true));
        });
        h.runAfterDelay(30, () -> {
            try {
                var state = level.getBlockState(at);
                hero.check(() -> hero.ok(state.getValue(AlarmBeaconBlock.LIT) && state.getSignal(level, at, Direction.DOWN) == 15, "It turns, and powers what it hangs by: " + state));
            } finally { level.removeBlock(at, false); level.removeBlock(at.above(), false); }
            hero.clean();
            h.succeed();
        });
    }

    @GameTest(template = "rewind_empty", batch = "ore.wayback", timeoutTicks = 100)
    public static void anAnchorCatchesAFallOutOfTheWorldAndASigilGoesBackToADeath(GameTestHelper h) {
        NewHero hero = new NewHero(h, NewPowers.SUNBORN, 5, true);
        ServerPlayer p = hero.p;
        BlockPos stood = p.blockPosition();
        hero.after(1, () -> {
            // (A test's player doesn't tick: what notes the ground they stand on is run for them.)
            for (int i = 0; i < 11; i++) { p.tickCount++; p.setOnGround(true); net.neoforged.neoforge.event.EventHooks.firePlayerTickPost(p); }
            p.setPos(p.getX(), h.getLevel().getMinBuildHeight() - 70, p.getZ());
            p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ModItems.ANCHOR_OF_RETURN.get()));
            p.hurt(p.damageSources().fellOutOfWorld(), 4000);
            hero.ok(p.getHealth() > 1 && p.blockPosition().closerThan(stood, 2) && p.getOffhandItem().isEmpty(), "It is spent, and they stand where they last stood: " + p.blockPosition() + ", " + p.getHealth());
        });
        hero.finish(3, () -> {
            ServerLevel there = NewWorld.world(p.server);
            BlockPos died = new BlockPos(40, 0, 40);
            died = died.atY(Math.max(there.getMinBuildHeight() + 20, 200));
            for (BlockPos b : BlockPos.betweenClosed(died.offset(-1, -1, -1), died.offset(1, -1, 1))) there.setBlock(b.immutable(), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
            try {
                ItemStack sigil = new ItemStack(ModItems.WORLDLINE_SIGIL.get());
                p.setItemInHand(InteractionHand.MAIN_HAND, sigil);
                p.setLastDeathLocation(java.util.Optional.of(GlobalPos.of(NewWorld.world(p.server).dimension(), died)));
                sigil.use(h.getLevel(), p, InteractionHand.MAIN_HAND);
                hero.ok(sigil.getCount() == 1 && p.level() == h.getLevel(), "In the old world it does nothing of the kind");
                sigil.use(there, p, InteractionHand.MAIN_HAND);
                hero.ok(sigil.isEmpty() && p.level() == there && p.blockPosition().closerThan(died, 7), "In the new one it takes them back there, once: " + hero.told + ", " + p.blockPosition());
                p.teleportTo(h.getLevel(), stood.getX() + .5, stood.getY(), stood.getZ() + .5, 0, 0);
            } finally { for (BlockPos b : BlockPos.betweenClosed(died.offset(-1, -1, -1), died.offset(1, -1, 1))) there.setBlock(b.immutable(), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS); }
        });
    }
}

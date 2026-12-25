package com.jayptucker.heroesevolved.vibe;

import com.jayptucker.heroesevolved.ability.AbilityUseResult;
import com.jayptucker.heroesevolved.cooldown.CooldownService;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.newpower.NewHero;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

import static com.jayptucker.heroesevolved.vibe.VibeBeatGameTests.BREACH;
import static com.jayptucker.heroesevolved.vibe.VibeBeatGameTests.hero;

/** Two asks of the user's, December 24, 2026: a breach that saves a viber from a fall, and one opened by a single very fast punch. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class VibeFallGameTests {
    private static void fall(NewHero hero, double from, float pitch) {
        hero.lift(from); hero.p.setDeltaMovement(0, -1.6, 0); hero.p.setXRot(pitch); hero.p.fallDistance = 12;
    }
    /** Broken blocks put back when the check is over. */
    private static void put(NewHero hero, List<BlockPos> built, BlockPos at, net.minecraft.world.level.block.Block block) {
        hero.h.getLevel().setBlock(at, block.defaultBlockState(), 2); built.add(at);
    }

    /** At Level 1, tired out and with Breach still resting, it opens under them and sets them down unhurt on the ground below. */
    @GameTest(template = "rewind_empty", batch = "vibe.fall.save", timeoutTicks = 60, skyAccess = true)
    public static void aFallEndsOnTheGroundUnhurt(GameTestHelper h) {
        NewHero hero = hero(h, 1);
        Vec3 stood = hero.p.position();
        float health = hero.p.getHealth();
        hero.check(() -> {
            CooldownService.startCooldown(hero.p, net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("heroesevolved", BREACH), 200);
            PlayerEnergyService.consumeUpTo(hero.p, 100000);
            fall(hero, 22, 0);
            hero.ok(Falls.falling(hero.p), "Twenty-two blocks up, that will hurt");
            hero.ok(hero.press(BREACH) == AbilityUseResult.SUCCESS, "The key is always taken (" + hero.told + ")");
            hero.release(BREACH);
            hero.ok(hero.p.getY() > stood.y + 20, "The door opens first");
            hero.ok(com.jayptucker.heroesevolved.combat.StyleMotion.cushioned(hero.p), "and from now on no landing hurts");
        });
        hero.finish(Falls.THROUGH + 2, () -> {
            Vec3 off = hero.p.position().subtract(stood);
            hero.ok(Math.abs(off.y) < .1 && off.horizontalDistance() < 1.5, "Down on the ground under them: " + off);
            hero.ok(hero.p.getHealth() == health && hero.p.fallDistance == 0, "and unhurt");
            hero.ok(!VibeBreaches.isOpen(hero.p) && !VibeBreaches.marked(hero.p), "No other door, and no marker");
        });
    }

    /** The ledge they look at takes them instead; and looking up it is a leap, not a landing. */
    @GameTest(template = "rewind_empty", batch = "vibe.fall.ledge", timeoutTicks = 60, skyAccess = true)
    public static void theLedgeTheyLookAtTakesThem(GameTestHelper h) {
        NewHero hero = hero(h, 5);
        List<BlockPos> built = new ArrayList<>();
        Vec3 start = hero.p.position();
        BlockPos ledge = BlockPos.containing(start).offset(0, 8, 7);
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) put(hero, built, ledge.offset(x, 0, z), Blocks.STONE);
        Runnable tidy = () -> built.forEach(at -> h.getLevel().setBlock(at, Blocks.AIR.defaultBlockState(), 2));
        try {
            fall(hero, 14, 0);
            hero.look(Vec3.atBottomCenterOf(ledge.above()));
            hero.press(BREACH); hero.release(BREACH);
        } catch (RuntimeException | AssertionError e) { tidy.run(); hero.clean(); throw e; }
        h.runAfterDelay(Falls.THROUGH + 2, () -> {
            Vec3 at = hero.p.position();
            tidy.run();
            hero.check(() -> {
                hero.ok(Math.abs(at.y - ledge.getY() - 1) < .1 && Math.abs(at.z - ledge.getZ() - .5) < 1.6, "On the ledge: " + at.subtract(Vec3.atBottomCenterOf(ledge.above())));
                hero.p.setPos(start);
                fall(hero, 14, -40);
                hero.ok(Falls.falling(hero.p) && !Falls.save(hero.p), "Looking up, the press is a leap");
            });
            hero.clean();
            h.succeed();
        });
    }

    /** Over lava it finds the nearest ground that won't burn; over nothing at all, the last they stood on; a hop is no fall. */
    @GameTest(template = "rewind_empty", batch = "vibe.fall.lava", timeoutTicks = 60, skyAccess = true)
    public static void lavaAndTheVoidAreNoPlaceToLand(GameTestHelper h) {
        NewHero hero = hero(h, 5);
        List<BlockPos> built = new ArrayList<>();
        Vec3 start = hero.p.position();
        BlockPos floor = BlockPos.containing(start).below();
        List<net.minecraft.world.level.block.state.BlockState> was = new ArrayList<>();
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) { was.add(h.getLevel().getBlockState(floor.offset(x, 0, z))); put(hero, built, floor.offset(x, 0, z), Blocks.LAVA); }
        Runnable tidy = () -> { for (int i = 0; i < built.size(); i++) h.getLevel().setBlock(built.get(i), was.get(i), 2); };
        try {
            fall(hero, 16, 0);
            hero.press(BREACH); hero.release(BREACH);
        } catch (RuntimeException | AssertionError e) { tidy.run(); hero.clean(); throw e; }
        h.runAfterDelay(Falls.THROUGH + 2, () -> {
            Vec3 at = hero.p.position();
            boolean burning = !h.getLevel().getFluidState(BlockPos.containing(at.subtract(0, .1, 0))).isEmpty();
            tidy.run();
            hero.check(() -> {
                Vec3 off = at.subtract(start);
                hero.ok(!burning && off.horizontalDistance() > 1.4 && off.horizontalDistance() < 8 && Math.abs(off.y) < 2, "Beside the lava, not in it: " + off);
                hero.p.setPos(start); hero.p.setOnGround(true);
                Falls.walk(hero.p);
                fall(hero, 0, 0);
                hero.p.setPos(start.x, h.getLevel().getMinBuildHeight() - 6, start.z);
                hero.ok(Falls.save(hero.p), "Into the void");
            });
        });
        hero.finish(Falls.THROUGH * 2 + 6, () -> {
            hero.ok(hero.p.position().distanceTo(start) < 1.5, "Back on the last ground they stood on: " + hero.p.position().subtract(start));
            hero.p.fallDistance = 0; hero.lift(1.2); hero.p.setDeltaMovement(0, -.3, 0);
            hero.ok(!Falls.falling(hero.p), "A hop is no fall");
        });
    }

    /** From Level 14 the fist goes out with the key and the door is open as it lands. Let go first, it was only a marker. */
    @GameTest(template = "rewind_empty", batch = "vibe.jab.open", timeoutTicks = 60, skyAccess = true)
    public static void oneFastPunchOpensItAtOnce(GameTestHelper h) {
        NewHero quick = hero(h, VibeGeometry.INSTANT_LEVEL), slow = hero(h, VibeGeometry.INSTANT_LEVEL - 1);
        slow.p.setPos(slow.p.position().add(3, 0, 0));
        Runnable both = () -> { quick.clean(); slow.clean(); };
        Runnable go = () -> { for (NewHero hero : List.of(quick, slow)) hero.ok(hero.press(BREACH) == AbilityUseResult.SUCCESS, "Pressed (" + hero.told + ")"); };
        try { go.run(); } catch (RuntimeException | AssertionError e) { both.run(); throw e; }
        h.runAfterDelay(VibeGeometry.JAB_TICKS + 1, () -> {
            try {
                quick.ok(VibeBreaches.isOpen(quick.p) && VibeBreaches.opening(quick.p) >= 1, "Open already: " + VibeBreaches.opening(quick.p) + " (" + quick.told + ")");
                quick.ok(VibeBreaches.opening(slow.p) < 1, "A Level lower, not yet: " + VibeBreaches.opening(slow.p));
                quick.release(BREACH);
                quick.ok(VibeBreaches.isOpen(quick.p), "It stands without the key");
                VibeBreaches.close(quick.p);
                quick.ready(); quick.press(BREACH);
            } catch (RuntimeException | AssertionError e) { both.run(); throw e; }
        });
        h.runAfterDelay(VibeGeometry.JAB_TICKS + 3, () -> quick.release(BREACH));
        h.runAfterDelay(VibeGeometry.JAB_TICKS * 2 + 8, () -> {
            try {
                quick.ok(VibeBreaches.marked(quick.p) && !VibeBreaches.isOpen(quick.p), "Tapped, it only marks (" + quick.told + ")");
                quick.p.setSprinting(true); quick.ready();
                quick.press(BREACH);
                quick.ok(VibeBreaches.isOpen(quick.p) || quick.told.contains("marker"), "At a run there is no wait at all (" + quick.told + ")");
            } catch (RuntimeException | AssertionError e) { both.run(); throw e; }
            both.run();
            h.succeed();
        });
    }
}

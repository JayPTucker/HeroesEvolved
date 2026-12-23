package com.jayptucker.heroesevolved.combo;

import com.jayptucker.heroesevolved.ability.AbilityUseResult;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.ComboCommands;
import com.jayptucker.heroesevolved.combat.PowerCombos;
import com.jayptucker.heroesevolved.config.HeroesEvolvedConfig;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.HandsPayload;
import com.jayptucker.heroesevolved.network.TrueBluePayload;
import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.village.PlayerBuilt;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.jayptucker.heroesevolved.combo.TrueBlueGeometry.*;
import static com.jayptucker.heroesevolved.newpower.NewHero.hurt;

/** True Blue: it takes both of them to start, burns foes and not friends, and goes through what it may and nothing else. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class TrueBlueGameTests {
    /** An Aurora and a Sunborn on one team, side by side at the near wall and looking down the room. */
    private static final class Two {
        final NewHero aurora, sunborn;

        Two(GameTestHelper h, int level) {
            aurora = new NewHero(h, NewPowers.AURORA, level, true);
            sunborn = new NewHero(h, NewPowers.SUNBORN, level, true);
            aurora.p.setPos(aurora.at(4.2, 2, 2));
            sunborn.p.setPos(sunborn.at(5.8, 2, 2));
            aurora.ally(sunborn);
        }

        ServerPlayer a() { return aurora.p; }
        ServerPlayer s() { return sunborn.p; }
        boolean running() { return TrueBlue.running(a()) || TrueBlue.running(s()); }
        /** Both presses, one after the other. */
        void both() {
            aurora.ok(TrueBlue.press(a()), "One holds out a hand: " + aurora.told);
            aurora.ok(TrueBlue.press(s()) && TrueBlue.running(a()) && TrueBlue.running(s()), "the other takes it: " + aurora.told + " / " + sunborn.told);
        }
        void check(Runnable check) { aurora.check(() -> { try { check.run(); } catch (RuntimeException | AssertionError e) { sunborn.clean(); throw e; } }); }
        void after(int ticks, Runnable check) { aurora.h.runAfterDelay(ticks, () -> check(check)); }
        void finish(int ticks, Runnable check) { aurora.h.runAfterDelay(ticks, () -> { check(check); clean(); aurora.h.succeed(); }); }
        void clean() { aurora.clean(); sunborn.clean(); }
    }

    private static String why(Two two) {
        return two.a().position().subtract(two.aurora.at(0, 0, 0)) + " " + two.s().position().subtract(two.aurora.at(0, 0, 0)) + " told " + two.aurora.told + " / " + two.sunborn.told
                + ", ready " + PowerCombos.ready(two.a()) + PowerCombos.ready(two.s()) + ", partners " + PowerCombos.partners(two.a(), two.s()) + ", sight " + two.a().hasLineOfSight(two.s())
                + ", act " + com.jayptucker.heroesevolved.ability.service.PowerRules.canAct(two.a()) + com.jayptucker.heroesevolved.ability.service.PowerRules.canAct(two.s());
    }

    /** One of them alone gets nowhere, however often they press; with both, each pays, it fires, and they both wait after. */
    @GameTest(template = "rewind_empty", batch = "true_blue", timeoutTicks = 200)
    public static void itTakesBothOfThem(GameTestHelper h) {
        Two two = new Two(h, 10);
        Pillager foe = two.aurora.foe(.8, 6, true);
        two.check(() -> {
            two.aurora.ok(TrueBlue.press(two.a()) && TrueBlue.offering(two.a()), "A hand held out: " + two.aurora.told);
            var shown = ArmPosePayload.gesture(two.a());
            two.aurora.ok(shown != null && shown.pose() == ArmPose.BLUE_OFFER, "and seen to be");
        });
        two.after(10, () -> {
            two.aurora.ok(!two.running(), "Nothing comes of it until it is taken");
            two.aurora.ok(TrueBlue.press(two.a()) && !TrueBlue.offering(two.a()) && !two.running(), "Pressed again, they take it back: " + why(two));
            TrueBlue.press(two.a());
        });
        double[] before = new double[2];
        two.after(20, () -> {
            two.aurora.ready(); two.sunborn.ready();
            before[0] = PlayerEnergyService.getStamina(two.a()); before[1] = PlayerEnergyService.getStamina(two.s());
            two.aurora.ok(TrueBlue.press(two.s()) && two.running(), "Taken, it begins: " + two.sunborn.told);
            two.aurora.ok(PlayerEnergyService.getStamina(two.a()) <= before[0] - 30 && PlayerEnergyService.getStamina(two.s()) <= before[1] - 30, "They both pay");
            two.aurora.ok(!TrueBlue.offering(two.a()) && !TrueBlue.offering(two.s()), "No hand is left out");
        });
        two.after(30, () -> two.aurora.ok(two.aurora.press("aurora_repulse") == AbilityUseResult.CANNOT_USE && two.sunborn.press("sunborn_sunshot") == AbilityUseResult.CANNOT_USE,
                "Neither can do anything else with their hands"));
        two.after(20 + FIRE - 2, () -> two.aurora.ok(hurt(foe) == 0, "Nobody is hurt while it gathers: " + hurt(foe)));
        two.after(20 + FIRE + 30, () -> {
            two.aurora.ok(TrueBlue.run(two.a()).fires() && hurt(foe) > 25, "Then it burns: " + hurt(foe));
            two.aurora.ok(TrueBlue.partner(two.a(), 0) == null, "They have no other hand to give");
        });
        two.finish(20 + SPENT + PARTS + 4, () -> {
            two.aurora.ok(!two.running(), "It is over");
            two.aurora.ok(hurt(foe) > 90 && hurt(foe) < 160, "All of it on one foe: " + hurt(foe));
            long now = h.getLevel().getGameTime();
            two.aurora.ok(PowerCombos.readyAt(two.a()) > now + 1200 && PowerCombos.readyAt(two.s()) > now + 1200, "and they both wait for the next");
            two.aurora.ok(!TrueBlue.press(two.a()), "So nothing comes of the key");
        });
    }

    /** Too low a Level, combos switched off, too far apart, off the ground: no hand is held out. */
    @GameTest(template = "rewind_empty", batch = "true_blue", timeoutTicks = 60)
    public static void whoCantHoldOutAHand(GameTestHelper h) {
        Two two = new Two(h, 10);
        two.finish(2, () -> {
            PlayerProgressionService.setPowerLevel(two.s(), TrueBlue.LEVEL - 1);
            two.aurora.ok(!TrueBlue.press(two.a()) && !TrueBlue.press(two.s()), "Both have to be Power Level " + TrueBlue.LEVEL);
            PlayerProgressionService.setPowerLevel(two.s(), TrueBlue.LEVEL);
            PowerCombos.toggle(two.s());
            two.aurora.ok(!TrueBlue.press(two.a()) && !TrueBlue.press(two.s()), "One who switched combos off is never asked");
            PowerCombos.toggle(two.s());
            two.s().setPos(two.sunborn.at(9.5, 2, 2));
            two.aurora.ok(!TrueBlue.press(two.a()), "They have to stand together");
            two.s().setPos(two.sunborn.at(5.8, 2, 2));
            two.a().setOnGround(false);
            two.aurora.ok(!TrueBlue.press(two.a()), "with their feet on the ground");
            two.a().setOnGround(true);
            two.aurora.ok(TrueBlue.press(two.a()), "Otherwise they can: " + two.aurora.told);
        });
    }

    /** Two with Aurora (an admin can let more than one have it), both holding out a hand: the nearer one's is taken. */
    @GameTest(template = "rewind_empty", batch = "true_blue", timeoutTicks = 60)
    public static void ofTwoHandsTheNearerIsTaken(GameTestHelper h) {
        Two two = new Two(h, 10);
        NewHero far = new NewHero(h, NewPowers.AURORA, 10, true);
        far.p.setPos(far.at(7.9, 2, 2));
        two.sunborn.ally(far);
        two.finish(2, () -> {
            try {
                two.aurora.ok(TrueBlue.press(far.p) && TrueBlue.press(two.a()) && TrueBlue.offering(far.p) && TrueBlue.offering(two.a()), "Two hands held out: " + far.told + " / " + two.aurora.told);
                two.aurora.ok(TrueBlue.press(two.s()) && TrueBlue.running(two.a()) && TrueBlue.running(two.s()) && !TrueBlue.running(far.p), "The nearer one's is taken: " + why(two));
            } finally { far.clean(); }
        });
    }

    /** With a friend and a foe in it, only the foe burns. */
    @GameTest(template = "rewind_empty", batch = "true_blue", timeoutTicks = 200)
    public static void aFriendInItIsNotBurnt(GameTestHelper h) {
        Two two = new Two(h, 10);
        NewHero friend = new NewHero(h, NewPowers.AURORA, 5, true);
        friend.p.setPos(friend.at(5, 2, 5));
        Pillager foe = two.aurora.foe(.8, 6, true);
        two.check(two::both);
        two.finish(FIRE + 20, () -> {
            try { two.aurora.ok(friend.p.getHealth() == friend.p.getMaxHealth() && hurt(foe) > 10, "The friend is whole, the foe behind them burns: " + friend.p.getHealth() + ", " + hurt(foe)); }
            finally { friend.clean(); }
        });
    }

    private static void wall(GameTestHelper h, Block block) {
        for (int x = 3; x <= 7; x++) for (int y = 2; y <= 5; y++) for (int z = 7; z <= 9; z++) h.setBlock(new BlockPos(x, y, z), block);
    }

    /** It goes through stone and leaves the ore's yield, and leaves standing a chest, a stranger's block and what nothing breaks. */
    @GameTest(template = "rewind_empty", batch = "true_blue", timeoutTicks = 200)
    public static void itGoesThroughAWallAndSparesWhatItShould(GameTestHelper h) {
        Two two = new Two(h, 10);
        wall(h, Blocks.STONE);
        BlockPos ore = new BlockPos(5, 3, 7), chest = new BlockPos(6, 3, 8), strangers = new BlockPos(4, 3, 8), bedrock = new BlockPos(5, 3, 10), behind = new BlockPos(5, 3, 11);
        h.setBlock(ore, Blocks.DIAMOND_ORE); h.setBlock(chest, Blocks.CHEST); h.setBlock(strangers, Blocks.OAK_PLANKS);
        h.setBlock(bedrock, Blocks.BEDROCK); h.setBlock(behind, Blocks.STONE);
        PlayerBuilt.mark(h.getLevel(), h.absolutePos(strangers));
        two.check(two::both);
        two.after(FIRE - 2, () -> h.assertBlockPresent(Blocks.DIAMOND_ORE, ore));
        two.finish(SPENT + PARTS + 4, () -> {
            for (int z = 7; z <= 9; z++) h.assertBlockPresent(Blocks.AIR, new BlockPos(5, 3, z));
            h.assertBlockPresent(Blocks.AIR, new BlockPos(5, 4, 8));
            h.assertBlockPresent(Blocks.CHEST, chest);
            h.assertBlockPresent(Blocks.OAK_PLANKS, strangers);
            h.assertBlockPresent(Blocks.BEDROCK, bedrock);
            h.assertBlockPresent(Blocks.STONE, behind);
            h.assertBlockPresent(Blocks.STONE, new BlockPos(3, 5, 8));
            var dropped = h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(h.absolutePos(new BlockPos(5, 3, 6))).inflate(7));
            two.aurora.ok(dropped.stream().anyMatch(i -> i.getItem().is(Items.DIAMOND)), "The ore leaves its diamond");
            two.aurora.ok(dropped.stream().noneMatch(i -> i.getItem().is(Items.COBBLESTONE)), "The stone is burnt to nothing");
            dropped.forEach(ItemEntity::discard);
        });
    }

    /** Where a server has switched that off, it stops at the first wall. */
    @GameTest(template = "rewind_empty", batch = "true_blue.config", timeoutTicks = 200)
    public static void switchedOffItStopsAtTheWall(GameTestHelper h) {
        var breaks = HeroesEvolvedConfig.COMMON.trueBlueBreaksBlocks;
        Two two = new Two(h, 10);
        wall(h, Blocks.STONE);
        two.check(two::both);
        // Off only while it is asked, and back on in the last check: nothing a test has put off runs once it is over.
        two.after(FIRE - 2, () -> breaks.set(false));
        two.finish(FIRE + 30, () -> {
            try {
                two.aurora.ok(TrueBlue.run(two.a()).fires() && TrueBlue.run(two.a()).reach() < 6, "It reaches the wall: " + TrueBlue.run(two.a()).reach());
                for (int x = 3; x <= 7; x++) for (int y = 2; y <= 5; y++) h.assertBlockPresent(Blocks.STONE, new BlockPos(x, y, 7));
            } finally { breaks.set(true); }
        });
    }

    /** Let go of early, nothing comes of it and they soon can again; let go of while it burns, it is spent there and then. */
    @GameTest(template = "rewind_empty", batch = "true_blue", timeoutTicks = 260)
    public static void eitherCanLetGo(GameTestHelper h) {
        Two two = new Two(h, 10);
        Pillager foe = two.aurora.foe(.8, 6, true);
        two.check(two::both);
        two.after(FIRE - 10, () -> {
            two.aurora.ok(TrueBlue.press(two.s()) && !two.running(), "The Sunborn lets go: " + why(two));
            long wait = PowerCombos.readyAt(two.a()) - h.getLevel().getGameTime();
            two.aurora.ok(wait > 0 && wait <= 200, "Nothing was spent, so it is a short wait: " + wait);
        });
        two.after(FIRE + 10, () -> {
            two.aurora.ok(hurt(foe) == 0, "It never fired: " + hurt(foe));
            PowerCombos.resetCooldown(two.a()); PowerCombos.resetCooldown(two.s());
            two.aurora.ready(); two.sunborn.ready();
            two.both();
        });
        float[] burnt = new float[1];
        two.after(FIRE + 10 + FIRE + 20, () -> {
            two.aurora.ok(TrueBlue.press(two.a()) && !TrueBlue.run(two.a()).fires(), "The Aurora lets go while it burns");
            burnt[0] = hurt(foe);
            var shown = ArmPosePayload.gesture(two.a());
            two.aurora.ok(shown != null && (shown.pose() == ArmPose.BLUE_PART || shown.pose() == ArmPose.BLUE_PART_OFF), "Their hands come apart");
        });
        two.finish(FIRE + 10 + FIRE + 20 + PARTS + 6, () -> {
            two.aurora.ok(burnt[0] > 10 && hurt(foe) <= burnt[0] + .01, "It burns nobody after that: " + burnt[0] + ", " + hurt(foe));
            two.aurora.ok(!two.running() && PowerCombos.readyAt(two.s()) > h.getLevel().getGameTime() + 1200, "and it is spent, with the whole wait");
        });
    }

    /** One of them dead or gone, the other is left with nothing in their hand and free to move. */
    @GameTest(template = "rewind_empty", batch = "true_blue", timeoutTicks = 200)
    public static void withoutOneOfThemItEnds(GameTestHelper h) {
        Two two = new Two(h, 10);
        two.check(two::both);
        two.after(FIRE + 10, () -> {
            two.aurora.ok(TrueBlue.run(two.s()).fires(), "It burns");
            two.a().hurt(two.a().damageSources().generic(), 2);
            two.aurora.ok(two.a().getHealth() >= two.a().getMaxHealth() - 1.01F, "What hits them does half: " + two.a().getHealth());
            two.a().setHealth(0);
        });
        two.finish(FIRE + 13, () -> two.aurora.ok(!two.running(), "It ends with them"));
    }

    /** The console plays it with no foe about, names it while it plays, and breaks it. (Alone in its batch: it cancels everyone's.) */
    @GameTest(template = "rewind_empty", batch = "true_blue.console", timeoutTicks = 60)
    public static void theConsolePlaysAndBreaksIt(GameTestHelper h) {
        Two two = new Two(h, 3);
        two.check(() -> {
            String said = ComboCommands.start(two.s(), two.a(), TrueBlue.ID);
            two.aurora.ok(two.running() && TrueBlue.run(two.s()).aurora == two.a(), "Play starts it whatever their Level, and the Aurora aims: " + said);
        });
        two.finish(5, () -> {
            two.aurora.ok(ComboCommands.status(h.getLevel().getServer(), two.a()).contains(two.a().getGameProfile().getName()), "The status names them");
            ComboCommands.stop(two.s());
            two.aurora.ok(!two.running(), "Cancel breaks it");
            ComboCommands.start(two.a(), two.s(), TrueBlue.ID);
            ComboCommands.stopAll();
            two.aurora.ok(!two.running(), "and so does cancelling everything");
        });
    }

    /** What the clients are told survives the wire (single-player never encodes a packet). */
    @GameTest(template = "rewind_empty", batch = "true_blue")
    public static void whatTheClientsAreToldSurvivesTheWire(GameTestHelper h) {
        var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), h.getLevel().registryAccess());
        for (int side : new int[] {1, -1}) {
            var live = new TrueBluePayload(7, 12, 9001, 0, SPENT, side, new Vec3(-30000000.25, 71.3, 5.5), -170, 33.5F, -12, 47.25F, side > 0);
            TrueBluePayload.STREAM_CODEC.encode(buf, live);
            h.assertTrue(TrueBluePayload.STREAM_CODEC.decode(buf).equals(live), "One tick of it");
        }
        var over = new TrueBluePayload(7, 12, 9001, -1, SPENT, 1, Vec3.ZERO, 0, 0, 0, 0, false);
        TrueBluePayload.STREAM_CODEC.encode(buf, over);
        h.assertTrue(TrueBluePayload.STREAM_CODEC.decode(buf).equals(over), "The end of it");
        for (var hands : new HandsPayload[] {HandsPayload.NONE, new HandsPayload(4, HandsPayload.THEIRS, TrueBlue.OFFERED)}) {
            HandsPayload.STREAM_CODEC.encode(buf, hands);
            h.assertTrue(HandsPayload.STREAM_CODEC.decode(buf).equals(hands), "Whose hand: " + hands);
        }
        h.assertTrue(buf.readableBytes() == 0, "Nothing is left over");
        h.succeed();
    }
}

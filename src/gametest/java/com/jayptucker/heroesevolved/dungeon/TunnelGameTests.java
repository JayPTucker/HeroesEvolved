package com.jayptucker.heroesevolved.dungeon;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.BossLocks;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.signal.Aspect;
import com.jayptucker.heroesevolved.signal.PassingPayload;
import com.jayptucker.heroesevolved.signal.Rescue;
import com.jayptucker.heroesevolved.signal.SignalAct;
import com.jayptucker.heroesevolved.signal.SignalFight;
import com.jayptucker.heroesevolved.signal.SignalGeometry;
import com.jayptucker.heroesevolved.signal.SignalLever;
import com.jayptucker.heroesevolved.structure.Blueprint;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

import static com.jayptucker.heroesevolved.dungeon.TunnelGeometry.*;

/**
 * The tunnel the 9:14 never came out of (docs/the-nine-fourteen.md): that it is drawn to the numbers its fights read, what the light of the train does and
 * where it can't, and the Signalman's one rule: on red nothing arrives, on clear all of it does. It stands in the test's flat Overworld, far from every
 * other test, and each test has a batch of its own ({@link FreighterGameTests}).
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class TunnelGameTests {
    private TunnelGameTests() {}
    private static final BlockPos ORIGIN = new BlockPos(6400, 60, 5200);

    private static ServerLevel level(GameTestHelper h) { return h.getLevel().getServer().overworld(); }
    private static void hold(ServerLevel level, boolean on) {
        for (int x = ORIGIN.getX() - MOUTH - 16 >> 4; x <= ORIGIN.getX() - MOUTH + LONG + 16 >> 4; x++)
            for (int z = ORIGIN.getZ() - CZ - 16 >> 4; z <= ORIGIN.getZ() - CZ + WIDE + 16 >> 4; z++) { level.setChunkForced(x, z, on); if (on) level.getChunk(x, z); }
    }
    public static Run stand(GameTestHelper h) {
        clean(h);
        hold(level(h), true);
        return Dungeons.build(level(h), Dungeons.byName(Tunnel.NAME), ORIGIN);
    }
    public static void clean(GameTestHelper h) {
        FreighterGameTests.clean(h);
        Dungeons.remove(h.getLevel().getServer(), Tunnel.NAME);
        level(h).getDataStorage().set(DungeonData.NAME, new DungeonData());
        hold(level(h), false);
    }
    private static void then(GameTestHelper h, int after, Runnable step) {
        h.runAfterDelay(after, () -> { try { step.run(); } catch (Throwable t) { clean(h); throw t; } });
    }
    private static void done(GameTestHelper h) { clean(h); h.succeed(); }
    private static ServerPlayer player(Run run, double x, double z, ResourceLocation power) {
        ServerPlayer p = FreighterGameTests.player(run.level, run.world(x, FEET, z), power);
        p.setHealth(20);
        return p;
    }
    private static ServerPlayer player(Run run, double x, double z) { return player(run, x, z, ModAbilities.PYROKINESIS_ID); }
    private static void put(Run run, ServerPlayer p, double x, double z) { Vec3 at = run.world(x, FEET, z); p.setPos(at.x, at.y, at.z); }
    private static SignalFight fight(GameTestHelper h, Run run) {
        SignalFight f = SignalFight.of(run);
        h.assertTrue(f != null, "He is in there: " + run.fight());
        return f;
    }
    /** The hall with him in it and doing nothing by himself, once {@code p} has walked in. */
    private static SignalFight staged(GameTestHelper h, Run run) {
        SignalFight f = fight(h, run);
        f.stage(true);
        f.wakes();
        f.stands(126, MZ, -90);
        return f;
    }

    // ------------------------------------------------------------------ the ground

    /** Every mark the fights read is there, with room to stand on it; every gate is shut and nobody breaks it; every hole in the wall is one. */
    @GameTest(template = "rewind_empty", batch = "tunnel_plan", timeoutTicks = 400)
    public static void theTunnelIsDrawnToTheNumbersItsFightsRead(GameTestHelper h) {
        Blueprint blue = Blueprint.load("the_nine_fourteen");
        h.assertTrue(blue.width() == LONG && blue.depth() == WIDE && blue.height() == HIGH, "Its size: " + blue.width() + " by " + blue.depth() + " by " + blue.height());
        Run run = stand(h);
        then(h, 2, () -> {
            for (String one : List.of("lever:1", "lever:2", "points", "chair", "hugh", "slate", "lectern:register", "spawn:signalman", "chest:hut", "chest:way")) h.assertTrue(run.marked(one).size() == 1, one + ": " + run.marked(one).size());
            for (String some : List.of("spawn:line", "spawn:hall", "spawn:signalman", "lever:1", "lever:2", "points", "hugh")) {
                h.assertTrue(!run.marked(some).isEmpty(), "Somebody stands at " + some);
                for (BlockPos at : run.marked(some)) h.assertTrue(run.level.getBlockState(at).isAir() && run.level.getBlockState(at.above()).isAir() && !run.level.getBlockState(at.below()).isAir(), "with room to: " + some + " " + at.subtract(run.corner));
            }
            for (int i = 0; i < ROOMS.size(); i++) for (var g : run.plan.gates(i)) {
                int shut = 0;
                for (BlockPos p : BlockPos.betweenClosed(run.world(g.minX(), g.minY(), g.minZ()), run.world(g.maxX(), g.maxY(), g.maxZ()))) if (!run.level.getBlockState(p).isAir()) shut++;
                h.assertTrue(shut > 0, "The way out of room " + i + " is shut");
            }
            h.assertTrue(!run.level.setBlock(run.world(MOUTH + 3, FEET - 1, CZ), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL), "and nobody digs");
            for (int x : REFUGES) for (int dx = 0; dx < 2; dx++) for (int side = -1; side <= 1; side += 2) {
                BlockPos at = run.world(x + dx, FEET, CZ + side * 6);
                h.assertTrue(run.level.getBlockState(at).isAir() && run.level.getBlockState(at.above()).isAir(), "A hole in the wall at " + x + ", " + side);
                h.assertTrue(!inTheWay(false, side < 0 ? 0 : 1, x + dx + .5, CZ + side * 6 + .5), "and it is out of the way of a train");
            }
            for (int x = MOUTH; x < LINE_END; x++) h.assertTrue(inTheWay(false, 0, x + .5, lineZ(0)) && inTheWay(false, 1, x + .5, lineZ(1)) && run.level.getBlockState(run.world(x, FEET, CZ - LINE)).isAir(), "The line is clear at " + x);
            h.assertTrue(ABOARD.size() == 7 && ABOARD.get(NELL).child(), "Seven of them, and she is the last");
            done(h);
        });
    }

    // ------------------------------------------------------------------ the line

    /** Its light hits whoever is on its side of the bore, and nobody in a hole in the wall; and held at red it goes nowhere. */
    @GameTest(template = "rewind_empty", batch = "tunnel_line", timeoutTicks = 900)
    public static void itsLightHitsLikeTheTrain(GameTestHelper h) {
        Run run = stand(h);
        ServerPlayer in = player(run, MOUTH + 6, MZ), hid = player(run, REFUGES[0] + 1, CZ - 5.6);
        boolean[] was = new boolean[2];
        then(h, 6, () -> h.assertTrue(run.fight() != null && run.open() == ON_THE_LINE, "The line wakes: " + run.fight()));
        for (int t = 8; t < 320; t++) then(h, t, () -> {
            for (EndbornEntity e : run.level.getEntitiesOfClass(EndbornEntity.class, run.box(ON_THE_LINE))) e.discard();
            put(run, in, MOUTH + 6, MZ);
            if (in.getHealth() < 20) was[0] = true;
        });
        then(h, 330, () -> {
            h.assertTrue(was[0], "Whoever stands on the line is hit by it: " + in.getHealth());
            h.assertTrue(hid.getHealth() == 20, "and nobody in a hole in the wall: " + hid.getHealth());
            in.setHealth(20);
        });
        // A hand on the lever from now on: whatever is coming stops.
        for (int t = 331; t < 700; t++) then(h, t, () -> {
            for (EndbornEntity e : run.level.getEntitiesOfClass(EndbornEntity.class, run.box(ON_THE_LINE))) e.discard();
            put(run, in, MOUTH + 6, MZ);
            SignalLever l = Tunnel.lever(run, 0);
            if (l != null) l.hold(hid);
            in.setHealth(20);
        });
        then(h, 420, () -> { in.setHealth(20); h.assertTrue(Tunnel.lever(run, 0) != null && Tunnel.lever(run, 0).allOver(), "The lever is over"); h.assertTrue(run.fight().describe().contains("held at red"), run.fight().describe()); });
        then(h, 701, () -> {
            h.assertTrue(run.fight().describe().contains("held at red"), "It is still where it was: " + run.fight().describe());
            put(run, in, GAP_TO + 1, MZ);
            put(run, hid, GAP_TO + 1, MZ);
        });
        then(h, 706, () -> { h.assertTrue(run.open() == TRAIN_ROOM, "Everybody over the long gap: the way is open"); done(h); });
    }

    /** Nobody to fight round the train: they walk round it. */
    @GameTest(template = "rewind_empty", batch = "tunnel_train", timeoutTicks = 400)
    public static void theyWalkRoundTheTrain(GameTestHelper h) {
        Run run = stand(h);
        FreighterGameTests.skipTo(run, TRAIN_ROOM);
        ServerPlayer p = player(run, 158, CZ - 5);
        then(h, 6, () -> h.assertTrue(run.fight() != null && run.open() == TRAIN_ROOM && Tunnel.train(run).hang() == TrainPayload.Hang.HELD, "It hangs there: " + run.fight()));
        then(h, 10, () -> put(run, p, 160, CZ + 6));
        then(h, 14, () -> { h.assertTrue(run.open() == IN_THE_HALL, "Round it, and the heading is open"); done(h); });
    }

    // ------------------------------------------------------------------ his one rule

    /** On red an arrow stops where it is and a blow doesn't arrive; on clear both do. */
    @GameTest(template = "rewind_empty", batch = "tunnel_red", timeoutTicks = 400)
    public static void onRedNothingArrives(GameTestHelper h) {
        Run run = stand(h);
        FreighterGameTests.skipTo(run, IN_THE_HALL);
        ServerPlayer p = player(run, 112, MZ);
        Arrow[] arrow = new Arrow[1];
        float[] full = new float[1];
        then(h, 6, () -> { SignalFight f = staged(h, run); full[0] = f.him().getHealth(); f.says(Aspect.RED); });
        then(h, 20, () -> {
            SignalFight f = fight(h, run);
            h.assertTrue(f.redNow(true) && f.redNow(false), "All of it is red");
            arrow[0] = new Arrow(EntityType.ARROW, run.level);
            arrow[0].setPos(run.world(116, FEET + 1.6, MZ));
            arrow[0].setOwner(p);
            arrow[0].setDeltaMovement(2, 0, 0);
            run.level.addFreshEntity(arrow[0]);
            for (int i = 0; i < 4; i++) f.him().hurt(run.level.damageSources().playerAttack(p), 12);
        });
        then(h, 60, () -> {
            SignalFight f = fight(h, run);
            h.assertTrue(!arrow[0].isRemoved() && arrow[0].position().distanceTo(run.world(116, FEET + 1.6, MZ)) < .2, "It hangs where it was: " + arrow[0].position().subtract(run.world(116, FEET + 1.6, MZ)));
            h.assertTrue(f.him().getHealth() == full[0] && f.hanging() == 4, "and he has felt nothing: " + f.him().getHealth() + ", " + f.hanging());
            f.says(Aspect.CLEAR);
        });
        then(h, 68, () -> {
            SignalFight f = fight(h, run);
            h.assertTrue(f.hanging() == 0 && f.him().getHealth() < full[0] - 20, "All four, at once: " + f.him().getHealth() + " of " + full[0]);
            h.assertTrue(full[0] - f.him().getHealth() <= full[0] * SignalGeometry.SECOND_CAP * SignalGeometry.OWED + 1, "and no more than the red may owe him");
        });
        then(h, 90, () -> { h.assertTrue(arrow[0].isRemoved() || arrow[0].getX() - run.corner.getX() > 122, "The arrow went on: " + (arrow[0].getX() - run.corner.getX())); done(h); });
    }

    /** Their own steps: whoever stands where they stopped is hit by theirs, a step to the side is enough, and Shade leaves none. */
    @GameTest(template = "rewind_empty", batch = "tunnel_steps", timeoutTicks = 400)
    public static void theirOwnStepsComeHome(GameTestHelper h) {
        Run run = stand(h);
        FreighterGameTests.skipTo(run, IN_THE_HALL);
        ServerPlayer stays = player(run, 104, MZ - 5), aside = player(run, 104, MZ + 1), shade = player(run, 104, MZ + 5, NewPowers.SHADE);
        then(h, 6, () -> { staged(h, run); fight(h, run).stands(136, MZ, 90); fight(h, run).says(Aspect.RED); });
        for (int t = 18; t < 58; t++) { int n = t - 17; then(h, t, () -> { put(run, stays, 104 + n * .25, MZ - 5); put(run, aside, 104 + n * .25, MZ + 1); put(run, shade, 104 + n * .25, MZ + 5); }); }
        then(h, 60, () -> {
            SignalFight f = fight(h, run);
            h.assertTrue(f.left(stays) >= 4 && f.left(aside) >= 4, "One every two blocks: " + f.left(stays) + ", " + f.left(aside));
            h.assertTrue(f.left(shade) == 0, "and none of Shade's: " + f.left(shade));
            f.says(Aspect.CLEAR);
        });
        then(h, 63, () -> put(run, aside, 114, MZ + 2.6));
        then(h, 90, () -> {
            h.assertTrue(stays.getHealth() <= 20 - 4 * SignalGeometry.STEP_HURT * .75F, "All of theirs find whoever stands still: " + stays.getHealth());
            h.assertTrue(aside.getHealth() == 20, "and go past whoever is a step to the side: " + aside.getHealth());
            h.assertTrue(shade.getHealth() == 20 && fight(h, run).goingHome().isEmpty(), "They are home");
            done(h);
        });
    }

    /** His blows hang in the red and come down on clear; three hits and one never does; and on the clear side of the hall there is nothing to hold them. */
    @GameTest(template = "rewind_empty", batch = "tunnel_taps", timeoutTicks = 500)
    public static void hisBlowsHangOnRed(GameTestHelper h) {
        Run run = stand(h);
        FreighterGameTests.skipTo(run, IN_THE_HALL);
        ServerPlayer p = player(run, 112, MZ), q = player(run, 130, MZ - 4);
        then(h, 6, () -> { staged(h, run); fight(h, run).says(Aspect.RED); });
        then(h, 20, () -> h.assertTrue(fight(h, run).cast(SignalAct.TAP, p), "He swings"));
        then(h, 60, () -> {
            SignalFight f = fight(h, run);
            h.assertTrue(f.blowsUp().size() == 1 && p.getHealth() == 20, "It hangs over them: " + f.blowsUp().size() + ", " + p.getHealth());
            f.says(Aspect.CLEAR);
        });
        then(h, 74, () -> { h.assertTrue(fight(h, run).blowsUp().isEmpty() && p.getHealth() < 20, "and comes down: " + p.getHealth()); p.setHealth(20); fight(h, run).says(Aspect.RED); });
        then(h, 90, () -> { put(run, p, 112, MZ); fight(h, run).cast(SignalAct.TAP, p); });
        then(h, 110, () -> {
            var b = fight(h, run).blowsUp().getFirst();
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
            for (int i = 0; i < SignalGeometry.BREAKS; i++) { h.assertTrue(!b.isRemoved(), "It stands " + i); b.hurt(run.level.damageSources().playerAttack(p), 2); }
            h.assertTrue(b.isRemoved() && fight(h, run).blowsUp().isEmpty(), "Three hits break it");
            fight(h, run).says(Aspect.CLEAR);
        });
        then(h, 124, () -> { h.assertTrue(p.getHealth() == 20, "and nothing comes down: " + p.getHealth()); fight(h, run).says(Aspect.WEST); });
        then(h, 140, () -> { put(run, p, 110, MZ); put(run, q, 130, MZ - 4); fight(h, run).drops(p); fight(h, run).drops(q); });
        then(h, 190, () -> {
            h.assertTrue(p.getHealth() == 20 && fight(h, run).blowsUp().size() == 1, "On the red side it hangs: " + p.getHealth());
            h.assertTrue(q.getHealth() < 20, "and on the clear side it has come down: " + q.getHealth());
            done(h);
        });
    }

    /** The 9:14 goes down the line nobody changed; and with the lever over it goes down his, and he is on his back. */
    @GameTest(template = "rewind_empty", batch = "tunnel_points", timeoutTicks = 600)
    public static void theTrainCanBeSentDownHisLine(GameTestHelper h) {
        Run run = stand(h);
        FreighterGameTests.skipTo(run, IN_THE_HALL);
        ServerPlayer p = player(run, 112, lineZ(0)), q = player(run, 118, CZ - 5.6);
        then(h, 6, () -> { SignalFight f = staged(h, run); f.stands(126, lineZ(1), -90); f.trainDue(0); f.says(Aspect.RED); });
        then(h, 40, () -> h.assertTrue(fight(h, run).light().phase() == PassingPayload.Phase.SINGS && fight(h, run).light().lit() == 1, "The north line sings"));
        then(h, 110, () -> { h.assertTrue(p.getHealth() == 20, "In the red it stays where it is"); fight(h, run).says(Aspect.CLEAR); });
        then(h, 135, () -> {
            h.assertTrue(p.getHealth() < 12 && fight(h, run).act() != SignalAct.DOWN, "It has been through: " + p.getHealth());
            p.setHealth(20);
            put(run, p, 112, lineZ(0));
            SignalFight f = fight(h, run);
            f.stands(126, lineZ(1), -90);
            f.trainDue(0);
            f.says(Aspect.RED);
        });
        for (int t = 160; t < 242; t++) then(h, t, () -> Tunnel.lever(run, 2).hold(q));
        float[] was = new float[1];
        then(h, 246, () -> { h.assertTrue(fight(h, run).light().lit() == 2, "Four seconds with a hand on it, and the south line has it"); was[0] = fight(h, run).him().getHealth(); fight(h, run).says(Aspect.CLEAR); });
        then(h, 268, () -> {
            SignalFight f = fight(h, run);
            h.assertTrue(f.act() == SignalAct.DOWN, "He is on his back: " + f.act());
            h.assertTrue(p.getHealth() == 20 && f.him().getHealth() < was[0], "and they aren't: " + p.getHealth());
            h.assertTrue(f.hurtFactor() == SignalGeometry.DOUBLE, "with the lamp bare");
            done(h);
        });
    }

    /** The arm level: a head that is down is under it. The arm low: feet off the ground are over it. */
    @GameTest(template = "rewind_empty", batch = "tunnel_round", timeoutTicks = 500)
    public static void neckAndKnee(GameTestHelper h) {
        Run run = stand(h);
        FreighterGameTests.skipTo(run, IN_THE_HALL);
        ServerPlayer up = player(run, 123, MZ), down = player(run, 126, MZ + 3), off = player(run, 126, MZ - 3);
        Runnable places = () -> {
            put(run, up, 123, MZ); put(run, down, 126, MZ + 3); put(run, off, 126, MZ - 3);
            down.setPose(Pose.CROUCHING); down.refreshDimensions();
            off.setPos(off.position().add(0, .7, 0));
        };
        then(h, 6, () -> { staged(h, run); places.run(); fight(h, run).cast(SignalAct.NECK, up); });
        for (int t = 7; t < 58; t++) then(h, t, () -> { if (fight(h, run).act() == SignalAct.NECK) places.run(); });
        int[] after = new int[1];
        then(h, 60, () -> {
            h.assertTrue(up.getHealth() < 20, "Level: whoever stands is hit: " + up.getHealth());
            h.assertTrue(down.getHealth() == 20, "whoever is down isn't: " + down.getHealth());
            h.assertTrue(off.getHealth() < 20, "and it is no use jumping: " + off.getHealth());
            for (ServerPlayer p : List.of(up, down, off)) p.setHealth(20);
            fight(h, run).stands(126, MZ, -90);
            places.run();
            fight(h, run).cast(SignalAct.KNEE, up);
        });
        for (int t = 61; t < 112; t++) then(h, t, () -> { if (fight(h, run).act() == SignalAct.KNEE) places.run(); });
        then(h, 114, () -> {
            h.assertTrue(up.getHealth() < 20 && down.getHealth() < 20, "Low: whoever is on the ground is hit: " + up.getHealth() + ", " + down.getHealth());
            h.assertTrue(off.getHealth() == 20, "and whoever is off it isn't: " + off.getHealth());
            for (ServerPlayer p : List.of(up, down, off)) put(run, p, 106, MZ);
            fight(h, run).stands(126, MZ, -90);
            fight(h, run).cast(SignalAct.KNEE, up);
        });
        then(h, 172, () -> { h.assertTrue(fight(h, run).act() == SignalAct.OVER, "With nobody in the way he goes too far round: " + fight(h, run).act()); done(h); });
    }

    // ------------------------------------------------------------------ his three parts

    /** He takes the other arm; the hall is cut in two; the lamp cracks; and the train comes on with every dip until it is there. */
    @GameTest(template = "rewind_empty", batch = "tunnel_parts", timeoutTicks = 1600)
    public static void bothArmsAndThenItsGoingOut(GameTestHelper h) {
        Run run = stand(h);
        FreighterGameTests.skipTo(run, IN_THE_HALL);
        ServerPlayer p = player(run, 112, MZ);
        then(h, 6, () -> { staged(h, run); fight(h, run).onward(); h.assertTrue(fight(h, run).act() == SignalAct.TAKES, "He goes for the other arm"); });
        then(h, 110, () -> {
            SignalFight f = fight(h, run);
            h.assertTrue(f.part() == 2 && f.him().pose(0).two(), "It is on him: part " + f.part());
            f.stage(true);
            f.stands(126, MZ, 0);
            f.says(Aspect.EAST);
        });
        then(h, 126, () -> {
            SignalFight f = fight(h, run);
            h.assertTrue(!f.redNow(true) && f.redNow(false), "Clear to the west of the seam and red to the east");
            float was = f.him().getHealth();
            put(run, p, 118, MZ);
            f.him().hurt(run.level.damageSources().playerAttack(p), 10);
            h.assertTrue(f.hanging() == 1 && f.him().getHealth() == was, "Nothing gets to him in his red, wherever it is from");
            f.onward();
        });
        then(h, 215, () -> {
            SignalFight f = fight(h, run);
            h.assertTrue(f.part() == 3 && f.dips() == 0, "Part 3");
            f.stage(false);
        });
        for (int i = 0; i < SignalGeometry.DIPS; i++) {
            int n = i + 1;
            then(h, 240 + i * 100, () -> {
                p.setHealth(20);
                put(run, p, 106, MZ);
                SignalFight f = fight(h, run);
                if (f.dips() < n) h.assertTrue(f.dipsNow(), "It dips: " + f.him().says() + ", " + f.dips());
                h.assertTrue(Math.abs(Tunnel.train(run).on() - f.dips() * SignalGeometry.DIP_TAKES) < .01 && f.nose() < HALL_WAITS, "and the train is that much further on: " + Tunnel.train(run).on());
                f.stage(true);
                f.stage(false);
            });
        }
        then(h, 240 + SignalGeometry.DIPS * 100, () -> {
            SignalFight f = fight(h, run);
            h.assertTrue(f.dips() < SignalGeometry.DIPS && f.part() == 3 && f.rescue() == null, "It got there, and they are back where the part began: " + f.dips());
            h.assertTrue(p.isAlive(), "and nobody died of it");
            done(h);
        });
    }

    /** Hands under the arm hold it longer; only whoever has Redshift carries them, Nell last; and with all seven out it is over. */
    @GameTest(template = "rewind_empty", batch = "tunnel_rescue", timeoutTicks = 1600)
    public static void theSevenAreCarriedOut(GameTestHelper h) {
        Run run = stand(h);
        FreighterGameTests.skipTo(run, IN_THE_HALL);
        ServerPlayer runs = player(run, 112, MZ, NewPowers.REDSHIFT), holds = player(run, 112, MZ - 2);
        then(h, 6, () -> { staged(h, run); fight(h, run).onward(); });
        then(h, 110, () -> { fight(h, run).stage(true); fight(h, run).onward(); });
        then(h, 215, () -> { fight(h, run).stage(true); fight(h, run).onward(); h.assertTrue(fight(h, run).rescue() != null && fight(h, run).act() == SignalAct.KNEELS, "He is on one knee"); });
        for (int t = 216; t < 1000; t++) then(h, t, () -> {
            if (SignalFight.of(run) == null) return;
            for (EndbornEntity e : run.level.getEntitiesOfClass(EndbornEntity.class, run.box(IN_THE_HALL))) e.discard();
            // Under the arm: to his right as he kneels.
            Vec3 him = SignalFight.of(run).him().position(), under = him.add(new Vec3(-1.6, 0, 0).yRot((float) Math.toRadians(-SignalFight.of(run).him().facing(0))));
            holds.setPos(under);
        });
        then(h, 222, () -> {
            Rescue r = fight(h, run).rescue();
            h.assertTrue(r.hands() == 1, "Somebody has a hand on it: " + r.hands());
            // Whoever hasn't Redshift takes nobody while there is somebody here who has.
            put(run, holds, 170, CZ + 4);
        });
        for (int i = 0; i < 7; i++) {
            int n = i, t = 230 + i * 20;
            then(h, t, () -> {
                Rescue r = fight(h, run).rescue();
                int next = -1;
                for (int k = 0; k < 7; k++) if ((r.off() >> k & 1) == 0) { next = k; break; }
                h.assertTrue(r.saved() == n && (next != NELL || n == 6), "Out so far: " + r.saved() + ", and next " + next);
                Vec3 at = CARS.get(ABOARD.get(next).car()).point(ABOARD.get(next).x(), 0, ABOARD.get(next).z(), 0);
                put(run, runs, at.x, at.z);
            });
            then(h, t + 5, () -> { h.assertTrue(Integer.bitCount(fight(h, run).rescue().off()) == n + 1, "One over the shoulder: " + Integer.toBinaryString(fight(h, run).rescue().off())); if (n < 6) h.assertTrue((fight(h, run).rescue().off() >> NELL & 1) == 0, "Not her yet"); });
            then(h, t + 10, () -> put(run, runs, HALL_END - 1, CZ + 5.5));
        }
        then(h, 500, () -> {
            h.assertTrue(run.cleared() && run.fight() == null, "It is over: " + run.open());
            h.assertTrue(Tunnel.train(run).hang() == TrainPayload.Hang.ARRIVED, "and the 9:14 is in");
            done(h);
        });
    }
}

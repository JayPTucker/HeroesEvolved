package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.combat.BossLocks;
import com.jayptucker.heroesevolved.endgame.SealGeometry.Move;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

import static com.jayptucker.heroesevolved.endgame.EndBattleGameTests.clean;
import static com.jayptucker.heroesevolved.endgame.EndBattleGameTests.fight;
import static com.jayptucker.heroesevolved.endgame.EndBattleGameTests.player;
import static com.jayptucker.heroesevolved.endgame.EndBattleGameTests.toPhase;

/**
 * The three moves that make the Living Seal's phases (docs/the-living-seal.md): the Chain Sweep's jump and duck, Undertow's
 * fixed place and the ground that opens after it, and The Unmaking's one turn round the island with everything that beats it.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class SealMovesGameTests {
    private static final float HEARTS = 400;

    /** A fighter with room to be hit more than once. */
    private static ServerPlayer tough(GameTestHelper h) {
        ServerPlayer p = player(h, 16);
        p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(HEARTS);
        p.setHealth(HEARTS);
        return p;
    }
    /** Level island round {@code x, z}, with nothing standing on it: other tests leave altars and markers here. */
    private static void level(EndBattle.Encounter e, double x, double z, int round) {
        int top = (int) Math.floor(e.data.floor) - 1, cx = (int) Math.floor(x), cz = (int) Math.floor(z);
        for (int i = -round; i <= round; i++) for (int j = -round; j <= round; j++) {
            if (i * i + j * j > round * round) continue;
            e.level.getChunk(cx + i >> 4, cz + j >> 4);
            for (int y = top - 2; y <= top; y++) e.level.setBlock(new BlockPos(cx + i, y, cz + j), Blocks.END_STONE.defaultBlockState(), 2);
            for (int y = top + 1; y <= top + 14; y++) {
                BlockPos at = new BlockPos(cx + i, y, cz + j);
                if (!e.level.getBlockState(at).isAir()) e.level.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
            }
        }
    }
    private static void stand(EndBattle.Encounter e, ServerPlayer p, Vec3 at, double up) {
        p.setPos(at.x, e.seal.ground(at.x, at.z) + up, at.z);
        p.setDeltaMovement(Vec3.ZERO);
    }
    /** Runs the fight until {@code move} has wound up. */
    private static void wind(EndBattle.Encounter e) { for (int i = 0; i < 200 && e.seal.casting != null; i++) e.tick(); }

    @GameTest(template = "rewind_empty", batch = "seal_moves_01", timeoutTicks = 400)
    public static void theChainIsJumpedThenDuckedAndMissesWhoeverIsUnderTheBodyOrOutOfReach(GameTestHelper h) {
        clean(h);
        try {
            ServerPlayer still = tough(h), nimble = tough(h), under = tough(h), away = tough(h), late = tough(h);
            var e = fight(h, still);
            for (var p : List.of(nimble, under, away, late)) e.join(p);
            Vec3 body = new Vec3(13.5, 0, 13.5);
            level(e, body.x, body.z, 25);
            body = EndBattleGameTests.landed(e, body.x, body.z, 0);
            stand(e, still, body.add(9, 0, 2), 0);
            stand(e, nimble, body.add(-9, 0, 3), 0);
            stand(e, under, body.add(1.5, 0, -2), 0);
            stand(e, away, body.add(-16, 0, -17), 0);
            stand(e, late, body.add(3, 0, 12), 0);
            h.assertTrue(e.seal.start(Move.SWEEP), "With its chains still on it, it can tear one off");
            Vec3 spot = e.seal.spot;
            double laid = e.seal.laid;
            wind(e);
            h.assertTrue(still.getHealth() == HEARTS, "Nothing is hit while it winds up");
            int back = SealGeometry.SWEEP_TURN + SealGeometry.SWEEP_LAG;
            float afterLow = 0;
            for (int t = 0; t <= SealGeometry.SWEEP_ALL + 2; t++) {
                // Over it the first time round; and, for one of them, still in the air when it comes back.
                boolean low = t <= back;
                stand(e, nimble, body.add(-9, 0, 3), low ? 1.1 : 0);
                nimble.setShiftKeyDown(!low);
                nimble.setPose(low ? Pose.STANDING : Pose.CROUCHING);
                stand(e, late, body.add(3, 0, 12), 1.1);
                if (t == back + 2) afterLow = still.getHealth();
                e.tick();
            }
            h.assertTrue(e.seal.spot.equals(spot) && e.seal.laid == laid, "It turns where it stood when it wound up");
            h.assertTrue(afterLow < HEARTS, "Standing still, the chain takes you off your feet");
            h.assertTrue(still.getHealth() < afterLow, "And again at the height of your head on the way back");
            h.assertTrue(nimble.getHealth() == HEARTS, "Jumped and then ducked, it never touches you (" + nimble.getHealth() + ")");
            h.assertTrue(late.getHealth() < HEARTS, "Jumping the second pass is the wrong answer");
            h.assertTrue(under.getHealth() == HEARTS, "Right in under its body the chain goes over you");
            h.assertTrue(away.getHealth() == HEARTS, "Past the end of the chain is safe");
            h.assertTrue(e.seal.playing == null && !e.seal.busy(), "And then it is done, and open");
        } finally { clean(h); }
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "seal_moves_02", timeoutTicks = 400)
    public static void withNoChainLeftThereIsNoSweep(GameTestHelper h) {
        clean(h);
        try {
            var p = tough(h);
            var e = fight(h, p);
            level(e, 13.5, 13.5, 14);
            EndBattleGameTests.landed(e, 13.5, 13.5, 0);
            stand(e, p, new Vec3(20, 0, 13.5), 0);
            for (SealKnot k : e.seal.knots) k.take(k.getHealth() + 1, p);
            e.seal.crash = 0;
            EndBattleGameTests.landed(e, 13.5, 13.5, 0);
            h.assertTrue(!e.seal.start(Move.SWEEP), "Every knot broken, it has no chain to swing");
        } finally { clean(h); }
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "seal_moves_03", timeoutTicks = 400)
    public static void undertowFixesItsPlaceBeforeItComesUpAndTheGroundOpensAfter(GameTestHelper h) {
        clean(h);
        try {
            ServerPlayer hunted = tough(h), stays = tough(h), lane = tough(h);
            var e = fight(h, hunted);
            e.join(stays); e.join(lane);
            toPhase(e, 2);
            level(e, 13.5, 13.5, 34);
            Vec3 start = new Vec3(13.5, 0, 13.5), far = new Vec3(-60, 0, -60);
            stand(e, hunted, start, 0);
            stays.setPos(far.x, 110, far.z); lane.setPos(far.x, 110, far.z);
            e.seal.liftTo(new Vec3(.5, 89, .5));
            boolean began = false;
            for (int i = 0; i < 3 && !began; i++) began = e.seal.start(Move.UNDERTOW);
            h.assertTrue(began, "It goes into the ground from the air");
            for (int i = 0; i < 80 && !e.seal.under; i++) e.tick();
            h.assertTrue(e.seal.under, "Head first, it is gone under the island");
            float hp = e.dragon.getHealth();
            e.dragon.invulnerableTime = 0;
            e.dragon.hurt(e.dragon.damageSources().playerAttack(hunted), 50);
            h.assertTrue(e.dragon.getHealth() == hp, "Nothing reaches it down there");
            for (int i = 0; i < 80 && e.seal.fissures.isEmpty(); i++) { stand(e, hunted, start, 0); e.tick(); }
            h.assertTrue(!e.seal.fissures.isEmpty(), "Where it comes up is marked, and the lanes out from it");
            Vec3 at = e.seal.lure;
            var crack = e.seal.fissures.getFirst();
            Vec3 on = crack.from().lerp(crack.to(), .6);
            Vec3 way = crack.to().subtract(crack.from()).multiply(1, 0, 1).normalize(), between = at.add(way.yRot((float) (Math.PI / SealGeometry.FISSURES)).scale(14));
            stand(e, stays, at, 0); stand(e, lane, on, 0); stand(e, hunted, between, 0);
            for (int i = 0; i < SealGeometry.UNDER_FIX - 1; i++) e.tick();
            h.assertTrue(stays.getHealth() == HEARTS && e.seal.lure.equals(at), "The mark has its whole warning, and running doesn't move it");
            for (int i = 0; i < SealGeometry.UNDER_BREAKS + 2; i++) e.tick();
            h.assertTrue(stays.getHealth() < HEARTS && !e.seal.under, "It bursts up through whoever stayed");
            h.assertTrue(lane.getHealth() == HEARTS, "The lanes open after it, not with it");
            for (int i = 0; i < SealGeometry.FISSURE_LATE + 4; i++) { stand(e, lane, on, 0); stand(e, hunted, between, 0); e.tick(); }
            h.assertTrue(lane.getHealth() < HEARTS, "Then the ground opens along them");
            h.assertTrue(hunted.getHealth() == HEARTS, "Between two of them is safe");
            for (int i = 0; i < 60; i++) e.tick();
            h.assertTrue(e.seal.playing == null && e.dragon.getY() > e.data.floor + 10, "And it is back in the air");
        } finally { clean(h); }
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "seal_moves_04", timeoutTicks = 400)
    public static void breakingTheKnotItDrinksFromSpitsItOutOfTheGround(GameTestHelper h) {
        clean(h);
        try {
            var p = tough(h);
            var e = fight(h, p);
            toPhase(e, 2);
            level(e, 13.5, 13.5, 34);
            stand(e, p, new Vec3(13.5, 0, 13.5), 0);
            e.seal.liftTo(new Vec3(.5, 89, .5));
            h.assertTrue(e.seal.start(Move.UNDERTOW), "It goes under");
            h.assertTrue(e.seal.feeding >= 0, "A knot feeds it while it does");
            for (int i = 0; i < 80 && !e.seal.under; i++) e.tick();
            for (int i = 0; i < 12; i++) e.tick();
            float hp = e.dragon.getHealth();
            e.seal.knots[e.seal.feeding].take(100_000, p);
            h.assertTrue(e.seal.crash > 0 && !e.seal.under && e.seal.playing == null, "The knot broken, the ground throws it out");
            h.assertTrue(e.dragon.getHealth() < hp, "And the light goes back through it");
            for (int i = 0; i < 40; i++) e.tick();
            h.assertTrue(e.dragon.getY() > e.data.floor - 2 && e.seal.fissures.isEmpty(), "It lies on the island, not in it, and nothing else opens");
        } finally { clean(h); }
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "seal_moves_05", timeoutTicks = 400)
    public static void theUnmakingIsOutrunCloseInHiddenFromOrSlippedByAPower(GameTestHelper h) {
        clean(h);
        try {
            ServerPlayer still = tough(h), runner = tough(h), hidden = tough(h), quick = tough(h);
            var e = fight(h, still);
            for (var p : List.of(runner, hidden, quick)) e.join(p);
            toPhase(e, 3);
            level(e, .5, .5, 27);
            e.seal.landAt(new Vec3(.5, e.seal.ground(.5, .5), .5), 0);
            Vec3 middle = new Vec3(.5, 0, .5);
            stand(e, still, middle.add(20, 0, 6), 0);
            stand(e, quick, middle.add(-20, 0, 6), 0);
            stand(e, hidden, middle.add(-4, 0, 22), 0);
            stand(e, runner, middle.add(8, 0, 0), 0);
            h.assertTrue(e.seal.start(Move.UNMAKING), "In the last phase it can unmake the island");
            wind(e);
            h.assertTrue(still.getHealth() == HEARTS && e.seal.playing == Move.UNMAKING, "It has its whole warning first");
            // A wall between the one who hides and its jaws, wherever they stand round the middle.
            BlockPos stood = hidden.blockPosition();
            for (int x = -3; x <= 3; x++) for (int y = 0; y <= 12; y++) e.level.setBlock(stood.offset(x, y, -2), Blocks.OBSIDIAN.defaultBlockState(), 2);
            // Someone running round the middle at a sprint, eight blocks out, from just ahead of where it starts.
            double run = e.seal.laid + e.seal.way * .5, step = .28 / 8;
            int caught = 0, shards = 0;
            for (int t = 1; t <= SealGeometry.UNMAKING_TURN; t++) {
                double fire = e.seal.laid + e.seal.way * Math.PI * 2 * SealGeometry.unmade(t);
                if ((run - fire) * e.seal.way < 1.4) run += e.seal.way * step;
                // (On past where it began: it stops there, and whoever stopped short of that would be under it.)
                stand(e, runner, middle.add(Math.cos(run) * 8, 0, Math.sin(run) * 8), 0);
                BossLocks.markUsed(quick);
                e.tick();
                // The shards it drops where people are running to are dodged on their own; this is about the curtain.
                for (var shard : List.copyOf(e.bolts)) { shard.discard(); shards++; }
                e.bolts.clear();
                if (caught == 0 && still.getHealth() < HEARTS) caught = t;
            }
            h.assertTrue(caught > 0, "Standing still, it goes over you");
            h.assertTrue(shards >= 4, "And shards come down meanwhile (" + shards + ")");
            h.assertTrue(runner.getHealth() == HEARTS, "Close in to the middle, a sprint stays ahead of it (" + runner.getHealth() + ", last hurt by " + (runner.getLastDamageSource() == null ? "nothing" : runner.getLastDamageSource().getMsgId()) + ")");
            h.assertTrue(hidden.getHealth() == HEARTS, "Behind stone its fire can't see you");
            h.assertTrue(quick.getHealth() == HEARTS, "A power used as it reaches you slips it");
            e.tick();
            h.assertTrue(e.seal.crash > 0 && e.seal.playing == null, "Spent, it falls back to the island and lies there");
            level(e, .5, .5, 27);
        } finally { clean(h); }
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "seal_moves_06", timeoutTicks = 400)
    public static void breakingTheFeedingKnotEndsTheUnmaking(GameTestHelper h) {
        clean(h);
        try {
            var p = tough(h);
            var e = fight(h, p);
            toPhase(e, 3);
            level(e, .5, .5, 20);
            e.seal.landAt(new Vec3(.5, e.seal.ground(.5, .5), .5), 0);
            stand(e, p, new Vec3(12, 0, 3), 0);
            h.assertTrue(e.seal.start(Move.UNMAKING) && e.seal.feeding >= 0, "A knot feeds The Unmaking");
            wind(e);
            for (int i = 0; i < 10; i++) e.tick();
            e.seal.knots[e.seal.feeding].take(100_000, p);
            h.assertTrue(e.seal.playing == null && e.seal.crash > 0, "The knot broken, it stops there and comes down");
            p.setHealth(HEARTS);
            for (int i = 0; i < 200; i++) e.tick();
            h.assertTrue(p.getHealth() == HEARTS, "And the fire goes no further round");
        } finally { clean(h); }
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "seal_moves_07", timeoutTicks = 400)
    public static void theConsoleCanCallForEveryMove(GameTestHelper h) {
        clean(h);
        try {
            var p = tough(h);
            h.assertTrue(EndBattle.operatorDragon(p, 0).contains("isn't fighting"), "With no Dragon the row says so");
            var e = fight(h, p);
            var entry = com.jayptucker.heroesevolved.admin.AdminEvents.describe(p.getServer(), p).stream().filter(x -> x.id().equals("dragon_moves")).findFirst().orElseThrow();
            h.assertTrue(entry.starts().size() == SealFight.OPERATOR.size() + 1, "One button for each move, and one for its shackles (" + entry.starts().size() + " of " + (SealFight.OPERATOR.size() + 1) + ")");
            level(e, 13.5, 13.5, 32);
            int phase = 1;
            for (int i = 0; i < SealFight.OPERATOR.size(); i++) {
                Move move = SealFight.OPERATOR.get(i);
                if (move == Move.UNDERTOW && phase == 1) toPhase(e, phase = 2);
                if (move == Move.UNMAKING) toPhase(e, phase = 3);
                p.setHealth(HEARTS);
                stand(e, p, new Vec3(13.5, 0, 13.5), 0);
                if (move == Move.SWOOP) p.setPos(e.data.crowns.getFirst().add(5, 0, 0));
                String said = com.jayptucker.heroesevolved.admin.AdminEvents.start(p.getServer(), p, "dragon_moves", i);
                h.assertTrue(e.seal.casting == move && said.contains("begins"), move + " from the console: " + said);
                for (int t = 0; t < 5; t++) e.tick();
                h.assertTrue(e.seal.status().length() > 5, "And its status says what it is doing");
            }
            com.jayptucker.heroesevolved.admin.AdminEvents.cancel(p.getServer(), p, "dragon_moves");
            h.assertTrue(!EndBattle.active(), "Cancelling the row ends the End fight");
        } finally { clean(h); }
        h.succeed();
    }
}

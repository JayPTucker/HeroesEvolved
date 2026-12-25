package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.admin.AdminEvents;
import com.jayptucker.heroesevolved.dampener.Dampening;
import com.jayptucker.heroesevolved.endgame.SealGeometry.Move;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

import static com.jayptucker.heroesevolved.endgame.EndBattleGameTests.clean;
import static com.jayptucker.heroesevolved.endgame.EndBattleGameTests.player;

/** The tower crystals (endgame/SealSpires): what they mend, the two linked pillars, their domes and guards, and Spire Swoop. */
@GameTestHolder("heroesevolved") @PrefixGameTestTemplate(false)
public final class EndSpiresGameTests {
    private static final int ORDINARY = 8;

    /** A fight with exactly the crystals an untouched End has: one on each linked top and eight more, whatever its chunks have woken. */
    static EndBattle.Encounter fight(GameTestHelper h, ServerPlayer... people) {
        var e = EndBattleGameTests.fight(h, people[0]);
        for (int i = 1; i < people.length; i++) e.join(people[i]);
        for (EndCrystal c : e.crystals) c.discard();
        e.crystals.clear();
        e.clock = 101;
        for (Vec3 top : e.data.crowns) crystal(e, SpireGeometry.heart(top));
        for (int i = 0; i < ORDINARY; i++) crystal(e, new Vec3(Math.cos(i * .7) * 60, 90, Math.sin(i * .7) * 60));
        e.seal.spires.find();
        for (ServerPlayer p : people) EndBattleGameTests.stand(e, p, 10.5, .5);
        return e;
    }
    private static EndCrystal crystal(EndBattle.Encounter e, Vec3 at) {
        EndCrystal c = EntityType.END_CRYSTAL.create(e.level);
        c.setPos(at);
        e.crystals.add(c);
        return c;
    }
    private static SealSpires.Spire spire(EndBattle.Encounter e, int i) { return e.seal.spires.spires.get(i); }
    private static void up(ServerPlayer p, SealSpires.Spire s, double x) { p.setPos(s.top.x + x, s.top.y, s.top.z); p.setDeltaMovement(Vec3.ZERO); }
    private static boolean punch(EndCrystal c, ServerPlayer p) { return c.hurt(c.damageSources().playerAttack(p), 1); }
    /** The pillar's guards killed by {@code p} standing among them. */
    private static void clear(EndBattle.Encounter e, SealSpires.Spire s, ServerPlayer p) {
        run(e, 120);
        up(p, s, 3);
        for (SealboundEntity g : List.copyOf(s.guards)) for (int i = 0; i < 40 && g.isAlive(); i++) { g.invulnerableTime = 0; g.hurt(g.damageSources().playerAttack(p), 8); }
        e.seal.spires.tick();
    }
    /** {@code ticks} of the boss's own time, as the fight counts them, for the pillars alone. */
    private static void run(EndBattle.Encounter e, int ticks) { for (int i = 0; i < ticks; i++) { e.clock++; e.seal.spires.tick(); } }

    @GameTest(template = "rewind_empty", batch = "spires_01", timeoutTicks = 400)
    public static void theTwoLinkedPillarsStandAcrossTheIslandClearOfTheAltars(GameTestHelper h) {
        clean(h);
        try {
            var e = fight(h, player(h, 16));
            var pair = SpireGeometry.pair(e.level);
            h.assertTrue(pair.size() == 2 && e.data.crowns.size() == 2, "Two pillars are linked (" + pair.size() + ", " + e.data.crowns.size() + ")");
            Vec3 a = e.data.crowns.get(0), b = e.data.crowns.get(1);
            h.assertTrue(SpireGeometry.flat(a, b) > 75, "They stand across the island from each other (" + SpireGeometry.flat(a, b) + ")");
            for (int i = 0; i < 2; i++) {
                SealSpires.Spire s = spire(e, i);
                for (Vec3 altar : e.data.anchors) {
                    h.assertTrue(SpireGeometry.flat(s.top, altar) > SpireGeometry.CROWN + 4, "No flat top is over an altar");
                    h.assertTrue(SpireGeometry.flat(s.foot, altar.add(6, 0, 0)) > SpireGeometry.LIFT_RADIUS + 5 && SpireGeometry.flat(s.foot, altar) > 8, "Its way up isn't an altar's (" + s.foot + ", " + altar + ", " + s.top + ")");
                }
                h.assertTrue(SpireGeometry.flat(s.foot, s.top) > SpireGeometry.CROWN + SpireGeometry.LIFT_RADIUS - .5, "The way up goes past the rim, not into the underside");
            }
        } finally { clean(h); }
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "spires_02", timeoutTicks = 400)
    public static void theFlatTopsGoUpRoundThePillarsAndAreTakenAwayAfter(GameTestHelper h) {
        clean(h);
        try {
            var e = fight(h, player(h, 16));
            var level = e.level;
            for (Vec3 top : List.copyOf(e.data.crowns)) {
                BlockPos ring = BlockPos.containing(top.x + 7, top.y - 1, top.z), above = ring.above();
                h.assertTrue(level.getBlockState(ring).isFaceSturdy(level, ring, net.minecraft.core.Direction.UP) && level.getBlockState(above).isAir(), "There is a floor to stand on, and room over it (" + level.getBlockState(ring) + ")");
                h.assertTrue(BlockPos.betweenClosedStream(BlockPos.containing(top).offset(-3, 0, -3), BlockPos.containing(top).offset(3, 4, 3)).noneMatch(p -> level.getBlockState(p).is(Blocks.IRON_BARS)), "No cage stands round its crystal");
                h.assertTrue(e.data.scenery.containsKey(ring), "Every block of it has its receipt");
                // Under it the ground is the island's own, for the marks and for the Dragon's landings.
                double under = e.seal.ground(top.x + 7, top.z);
                h.assertTrue(under < 74 && under > 48, "The ground under the flat top is the island's (" + under + ")");
            }
            List<Vec3> tops = List.copyOf(e.data.crowns);
            EndBattle.reset(h.getLevel().getServer(), false);
            for (Vec3 top : tops) h.assertTrue(level.getBlockState(BlockPos.containing(top.x + 7, top.y - 1, top.z)).isAir(), "The flat top is gone after the fight");
        } finally { clean(h); }
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "spires_03", timeoutTicks = 400)
    public static void underADomeNoPowerAnswersAndNothingFromOutsideGetsIn(GameTestHelper h) {
        clean(h);
        try {
            ServerPlayer p = player(h, 16), q = player(h, 16);
            var e = fight(h, p, q);
            SealSpires.Spire s = spire(e, 0);
            h.assertTrue(s.shut() && !Dampening.dampened(p), "The dome is up, and on the island powers answer");
            up(p, s, 4);
            h.assertTrue(Dampening.dampened(p), "Under it no power answers");
            up(p, s, 8.6);
            h.assertTrue(!Dampening.dampened(p), "At the rim, outside it, one does");
            h.assertTrue(!punch(s.crystal, p) && s.standing(), "From outside the crystal can't be broken");
            up(p, s, 2);
            h.assertTrue(!punch(s.crystal, p) && s.standing(), "Nor from inside while the dome is up");
            // An arrow of somebody's below stops at its face; one shot inside flies on.
            Arrow out = arrow(e, q, s.top.add(12, 2, 0), new Vec3(-3, 0, 0)), in = arrow(e, p, s.top.add(4, 1.5, 0), new Vec3(-1, 0, 0));
            for (int i = 0; i < 4 && !out.isRemoved(); i++) { out.setPos(out.position().add(out.getDeltaMovement())); e.seal.spires.tick(); }
            h.assertTrue(out.isRemoved() && !in.isRemoved(), "A shot from outside stops at the dome, one from inside doesn't (" + out.isRemoved() + ", " + in.isRemoved() + ")");
            Arrow bullet = arrow(e, q, s.top.add(20, 3, 0), new Vec3(-20, 0, 0));
            h.assertTrue(SealSpires.stops(bullet, s.top.add(20, 3, 0), s.top.add(0, 2, 0)) && bullet.isRemoved(), "Nor does a bullet get in, however fast");
            // Nothing of the Dragon's reaches them in there but the swoop.
            up(p, s, 4);
            h.assertTrue(!e.seal.hit(p, Move.BREATH, 5), "Its breath doesn't reach under the dome");
            p.invulnerableTime = 0;
            h.assertTrue(e.seal.hit(p, Move.SWOOP, 5), "Its body does");
        } finally { clean(h); }
        h.succeed();
    }
    private static Arrow arrow(EndBattle.Encounter e, ServerPlayer by, Vec3 at, Vec3 flies) {
        e.level.getChunk(BlockPos.containing(at));
        Arrow a = new Arrow(EntityType.ARROW, e.level);
        a.setOwner(by);
        a.setPos(at);
        a.setDeltaMovement(flies);
        e.level.addFreshEntity(a);
        return a;
    }

    @GameTest(template = "rewind_empty", batch = "spires_04", timeoutTicks = 600)
    public static void theSealboundHoldTheDomeUpUntilTheyAreDead(GameTestHelper h) {
        clean(h);
        try {
            ServerPlayer p = player(h, 16);
            var e = fight(h, p, player(h, 16), player(h, 16), player(h, 16));
            SealSpires.Spire s = spire(e, 0);
            run(e, 120);
            h.assertTrue(s.guards.size() == 3 && spire(e, 1).guards.size() == 3, "Three on each pillar for four players (" + s.guards.size() + ")");
            h.assertTrue(SpireGeometry.guards(1) == 1 && SpireGeometry.guards(2) == 2 && SpireGeometry.guards(6) == 4, "Fewer for fewer, four for six");
            SealboundEntity g = s.guards.getFirst();
            float full = g.getHealth();
            h.assertTrue(!g.hurt(g.damageSources().playerAttack(p), 50) && g.getHealth() == full && !s.fought, "Nothing from outside hurts them");
            up(p, s, 3);
            g.hurt(g.damageSources().playerAttack(p), 5000);
            h.assertTrue(Math.abs(full - g.getHealth() - full * SpireGeometry.GUARD_MOST) < .1F && s.fought, "However hard the blow, a fifth of one at most (" + (full - g.getHealth()) + ")");
            g.invulnerableTime = 0;
            float was = g.getHealth();
            g.hurt(g.damageSources().playerAttack(p), 4);
            h.assertTrue(Math.abs(was - g.getHealth() - full * SpireGeometry.GUARD_LEAST) < .1F, "However weak a full one, a twelfth at least (" + (was - g.getHealth()) + ")");
            // Left alone for ten seconds they are whole again, and no more come.
            EndBattleGameTests.stand(e, p, 10.5, .5);
            run(e, SpireGeometry.GUARDS_REST + 1);
            h.assertTrue(g.getHealth() == full, "Left alone they mend (" + g.getHealth() + ")");
            clear(e, s, p);
            h.assertTrue(!s.domed && s.guards.isEmpty() && s.state() == SpireGeometry.OPEN, "With the last of them the dome comes down");
            h.assertTrue(!Dampening.dampened(p), "And powers answer up there again");
            h.assertTrue(spire(e, 1).domed, "The other pillar's stays up");
            run(e, 200);
            h.assertTrue(s.guards.isEmpty() && !s.domed, "Neither comes back");
        } finally { clean(h); }
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "spires_05", timeoutTicks = 600)
    public static void aSealboundFightsOnlyWhoeverIsUpThereWithIt(GameTestHelper h) {
        clean(h);
        try {
            ServerPlayer p = player(h, 16), q = player(h, 16);
            var e = fight(h, p, q);
            SealSpires.Spire s = spire(e, 0);
            run(e, 60);
            SealboundEntity g = s.guards.get(0), other = s.guards.get(1);
            up(p, s, 3);
            g.setTarget(q);
            h.assertTrue(g.getTarget() == null, "Not somebody down on the island");
            g.setTarget(p);
            h.assertTrue(g.getTarget() == p, "Somebody up there");
            g.act(com.jayptucker.heroesevolved.dungeon.EndbornEntity.Act.RAKE);
            other.act(com.jayptucker.heroesevolved.dungeon.EndbornEntity.Act.RAKE);
            h.assertTrue(g.act() == com.jayptucker.heroesevolved.dungeon.EndbornEntity.Act.RAKE && other.act() == com.jayptucker.heroesevolved.dungeon.EndbornEntity.Act.NONE, "One of them rakes at a time against one player");
            float hp = p.getHealth();
            p.invulnerableTime = 0;
            h.assertTrue(g.strike(p, 1) && p.getHealth() < hp, "And its claws land under the dome");
            h.assertTrue(!g.shouldBeSaved(), "It is never saved with the world");
        } finally { clean(h); }
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "spires_06", timeoutTicks = 600)
    public static void theLinkedCrystalsBreakByHandAndTogetherOrTheFirstComesBack(GameTestHelper h) {
        clean(h);
        try {
            ServerPlayer p = player(h, 16), q = player(h, 16);
            var e = fight(h, p, q);
            SealSpires.Spire a = spire(e, 0), b = spire(e, 1);
            clear(e, a, p);
            clear(e, b, q);
            EndCrystal first = a.crystal;
            up(p, a, 8);
            h.assertTrue(!punch(first, p) && a.standing(), "Out of arm's reach it doesn't break");
            up(p, a, 3);
            Arrow shot = arrow(e, p, a.top.add(3, 1, 0), Vec3.ZERO);
            h.assertTrue(!first.hurt(first.damageSources().arrow(shot, p), 5) && a.standing(), "Nor by a shot from beside it");
            h.assertTrue(punch(first, p) && a.state() == SpireGeometry.BROKEN && b.standing(), "By hand it does");
            h.assertTrue(e.seal.spires.view().together() == e.clock + SpireGeometry.TOGETHER, "And ten seconds begin");
            run(e, SpireGeometry.TOGETHER + 1);
            h.assertTrue(a.standing() && a.crystal != first && a.state() == SpireGeometry.OPEN && a.guards.isEmpty(), "Too slow: it comes back, without its dome and its guards");
            h.assertTrue(punch(a.crystal, p), "Again");
            run(e, SpireGeometry.TOGETHER - 20);
            up(q, b, 3);
            h.assertTrue(punch(b.crystal, q), "And the other in time");
            h.assertTrue(a.state() == SpireGeometry.GONE && b.state() == SpireGeometry.GONE, "Both are gone for good");
            run(e, SpireGeometry.TOGETHER * 2);
            h.assertTrue(!a.standing() && !b.standing() && e.seal.crystals() == ORDINARY, "And stay gone (" + e.seal.crystals() + ")");
            // Both back on their pillars when the fight is called off.
            List<Vec3> tops = List.of(a.top, b.top);
            for (Vec3 top : tops) e.data.crystals.add(SpireGeometry.heart(top));
            EndBattle.reset(h.getLevel().getServer(), true);
            h.assertTrue(SpireGeometry.together(1) > SpireGeometry.TOGETHER, "Someone alone has longer: they have to cross the island");
        } finally { clean(h); }
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "spires_07", timeoutTicks = 600)
    public static void everyStandingCrystalMendsTheDragonAndNoneDoesOnceTheyAreBroken(GameTestHelper h) {
        clean(h);
        try {
            ServerPlayer p = player(h, 16);
            var e = fight(h, p);
            float max = e.dragon.getMaxHealth(), all = ORDINARY * SpireGeometry.MENDS + 2 * SpireGeometry.LINKED_MENDS;
            e.dragon.setHealth(max * .8F);
            while (e.clock % 20 != 0) e.clock++;
            float hp = e.dragon.getHealth();
            run(e, 100);
            h.assertTrue(Math.abs(e.dragon.getHealth() - hp - max * all * 5) < max * .0002F, "All ten give it " + all * 100 + "% a second (" + (e.dragon.getHealth() - hp) / max * 100 + "% in five)");
            // An ordinary one breaks to anything of a fighter's, from anywhere.
            EndCrystal c = e.crystals.stream().filter(x -> x.getY() == 90).findFirst().orElseThrow();
            Arrow shot = arrow(e, p, p.position().add(0, 1, 0), Vec3.ZERO);
            h.assertTrue(c.hurt(c.damageSources().arrow(shot, p), 2) && c.isRemoved(), "An ordinary one breaks to an arrow");
            hp = e.dragon.getHealth();
            run(e, 20);
            h.assertTrue(Math.abs(e.dragon.getHealth() - hp - max * (all - SpireGeometry.MENDS)) < max * .0002F, "And gives nothing more");
            // Never back into a phase that is won.
            e.phase = 2;
            e.dragon.setHealth(max * SealGeometry.phaseTop(2) - .5F);
            run(e, 60);
            h.assertTrue(Math.abs(e.dragon.getHealth() - max * SealGeometry.phaseTop(2)) < .01F, "It mends to the top of its phase and no further (" + e.dragon.getHealth() / max + ")");
            e.seal.spires.operatorBreak();
            e.dragon.setHealth(max * .5F);
            run(e, 200);
            h.assertTrue(e.seal.crystals() == 0 && e.dragon.getHealth() == max * .5F, "With all ten broken nothing mends it");
        } finally { clean(h); }
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "spires_08", timeoutTicks = 600)
    public static void theDragonSwoopsAtWhoeverIsOnAPillarUnlessItIsKeptBusy(GameTestHelper h) {
        clean(h);
        try {
            ServerPlayer p = player(h, 16), q = player(h, 16);
            var e = fight(h, p, q);
            SealSpires.Spire s = spire(e, 0);
            run(e, SpireGeometry.NOTICES + 5);
            h.assertTrue(!e.seal.spires.swoops() && e.seal.spires.heed == 0, "Nobody is up there: it minds its own fight");
            up(p, s, 5);
            h.assertTrue(e.seal.below().equals(List.of(q)), "Its other moves are for whoever is below");
            for (int i = 0; i < SpireGeometry.NOTICES * 2; i++) {
                run(e, 1);
                if (i % 30 == 0) { e.dragon.invulnerableTime = 0; e.dragon.hurt(e.dragon.damageSources().playerAttack(q), 5); }
            }
            h.assertTrue(!e.seal.spires.swoops(), "Hit from below often enough, it never turns on them (" + e.seal.spires.heed + ")");
            // Whoever is up there hitting it themselves doesn't hold its eye off their own pillar.
            for (int i = 0; i < SpireGeometry.NOTICES + SpireGeometry.HOLDS; i++) {
                run(e, 1);
                if (i % 30 == 0) { e.dragon.invulnerableTime = 0; e.dragon.hurt(e.dragon.damageSources().playerAttack(p), 5); }
            }
            h.assertTrue(e.seal.spires.swoops(), "Left alone, it does (" + e.seal.spires.heed + ")");
            e.seal.choose();
            h.assertTrue(e.seal.chain.contains(Move.SWOOP) && !e.seal.spires.swoops(), "It takes the swoop before anything else, and not again at once");
        } finally { clean(h); }
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "spires_09", timeoutTicks = 600)
    public static void theSwoopSweepsItsLaneOverTheTopAndMissesWhoeverStepsOut(GameTestHelper h) {
        clean(h);
        try {
            ServerPlayer p = player(h, 16);
            var e = fight(h, p);
            SealSpires.Spire s = spire(e, 0);
            float stayed = swept(h, e, s, p, false), stepped = swept(h, e, s, p, true);
            h.assertTrue(stayed > 0 && stepped == 0, "It takes who stays in the marked lane (" + stayed + ") and not who steps out (" + stepped + ")");
            h.assertTrue(SpireGeometry.over(s.top, p.position(), 0), "Nobody has to leave the top to be out of it");
        } finally { clean(h); }
        h.succeed();
    }
    private static float swept(GameTestHelper h, EndBattle.Encounter e, SealSpires.Spire s, ServerPlayer p, boolean steps) {
        up(p, s, 5);
        p.setHealth(p.getMaxHealth());
        p.invulnerableTime = 0;
        e.seal.liftTo(EndGeometry.center(e.data.floor).add(0, 40, 0));
        h.assertTrue(e.seal.start(Move.SWOOP), "It starts");
        h.assertTrue(e.seal.windup >= 20, "With a second's warning at least (" + e.seal.windup + ")");
        Vec3 way = e.seal.dir;
        for (int i = 0; i < 140 && (e.seal.casting != null || e.seal.busy()); i++) {
            // Out of the lane to the side that keeps them on the top.
            if (steps && i == 12) {
                Vec3 side = new Vec3(-way.z, 0, way.x), at = p.position();
                if (side.dot(s.top.subtract(at)) < 0) side = side.scale(-1);
                p.setPos(at.add(side.scale(SpireGeometry.SWOOP_RADIUS + 1.2)));
            }
            e.seal.tick();
            e.clock++;
        }
        return p.getMaxHealth() - p.getHealth();
    }

    @GameTest(template = "rewind_empty", batch = "spires_10", timeoutTicks = 600)
    public static void theUpdraftCarriesSomeoneWithNoWingsOnToTheTop(GameTestHelper h) {
        clean(h);
        try {
            ServerPlayer p = player(h, 16);
            var e = fight(h, p);
            for (int i = 0; i < 2; i++) {
                SealSpires.Spire s = spire(e, i);
                p.setPos(s.foot.add(1.2, .1, 0));
                p.setDeltaMovement(Vec3.ZERO);
                p.setShiftKeyDown(false);
                EndMoves.lift(e);
                h.assertTrue(p.getDeltaMovement().equals(Vec3.ZERO), "It takes only whoever crouches in it");
                p.setShiftKeyDown(true);
                int ticks = 0;
                double most = 0;
                while (ticks++ < 200 && !(SpireGeometry.flat(p.position(), s.top) < SpireGeometry.CROWN - .8 && p.getY() < s.top.y + .6)) {
                    EndMoves.lift(e);
                    // As the player's own game moves them: against the blocks, with the pull of the ground.
                    p.move(net.minecraft.world.entity.MoverType.SELF, p.getDeltaMovement());
                    p.setDeltaMovement(p.getDeltaMovement().add(0, -.08, 0).multiply(.91, .98, .91));
                    most = Math.max(most, p.getY());
                }
                h.assertTrue(ticks < 160, "Up on pillar " + (i + 1) + " in " + ticks + " ticks (" + p.position().subtract(s.top) + ", highest " + (most - s.top.y) + ")");
                h.assertTrue(p.fallDistance < 3.5F, "With no fall to pay for (" + p.fallDistance + ")");
            }
        } finally { clean(h); }
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "spires_11", timeoutTicks = 600)
    public static void theConsoleDropsTheDomesBreaksTheCrystalsAndPutsSomeoneUp(GameTestHelper h) {
        clean(h);
        try {
            ServerPlayer p = player(h, 16);
            var e = fight(h, p);
            var server = p.getServer();
            var entry = AdminEvents.describe(server, p).stream().filter(x -> x.id().equals("dragon")).findFirst().orElseThrow();
            h.assertTrue(entry.starts().get(14).equals("Drop the two domes") && entry.starts().get(15).equals("Break every tower crystal") && entry.starts().get(16).equals("Put them on a linked pillar"), "The three are where their buttons say");
            var moves = AdminEvents.describe(server, p).stream().filter(x -> x.id().equals("dragon_moves")).findFirst().orElseThrow();
            int swoop = SealFight.OPERATOR.indexOf(Move.SWOOP);
            h.assertTrue(moves.starts().get(swoop).startsWith("Spire Swoop"), "And so is the swoop");
            h.assertTrue(AdminEvents.start(server, p, "dragon_moves", swoop).startsWith("Nobody is on a pillar"), "Which needs somebody up there");
            AdminEvents.start(server, p, "dragon", 16);
            h.assertTrue(e.seal.spires.onTop(p) == spire(e, 0), "Up they go");
            h.assertTrue(AdminEvents.start(server, p, "dragon_moves", swoop).startsWith("The Dragon begins"), "Now it swoops");
            AdminEvents.start(server, p, "dragon", 14);
            h.assertTrue(!spire(e, 0).domed && !spire(e, 1).domed && e.seal.crystals() == ORDINARY + 2, "Both domes fall and the crystals stand");
            h.assertTrue(EndBattle.dragonStatus().contains("linked pillar 1: open"), "Its status says so (" + EndBattle.dragonStatus() + ")");
            AdminEvents.start(server, p, "dragon", 15);
            h.assertTrue(e.seal.crystals() == 0 && !e.seal.mends(), "And then every crystal goes");
        } finally { clean(h); }
        h.succeed();
    }
}

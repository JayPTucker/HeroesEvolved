package com.jayptucker.heroesevolved.endgame;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

import static com.jayptucker.heroesevolved.endgame.EndPartyGameTests.SPOTS;
import static com.jayptucker.heroesevolved.endgame.EndPartyGameTests.heal;
import static com.jayptucker.heroesevolved.endgame.EndPartyGameTests.party;
import static com.jayptucker.heroesevolved.endgame.EndPartyGameTests.quietly;

/** The End fight against a crowd, three to six of them (docs/the-living-seal.md, "Fighting it together"): what grows, and the moves only a crowd meets. */
@GameTestHolder("heroesevolved") @PrefixGameTestTemplate(false)
public final class EndCrowdGameTests {

    private static boolean hurt(ServerPlayer p) { return p.getHealth() < p.getMaxHealth(); }
    private static void begin(GameTestHelper h, EndBattle.Encounter e, ServerPlayer at, String move) {
        e.duel.ticks = Math.max(e.duel.ticks, 400);
        e.duel.recover = 0;
        h.assertTrue(InheritanceMoves.begin(e.duel, at, InheritanceMoves.byId(move)), "He begins: " + move);
    }
    /** {@code by} swings at him with everything (a charged blow), or with {@code amount} that isn't one. */
    private static void strike(EndBattle.Encounter e, ServerPlayer by, float amount) {
        e.sylar.invulnerableTime = 0;
        e.sylar.hurt(by.damageSources().playerAttack(by), amount);
    }
    /** Everybody runs a quarter of a block a tick across him, for as long as {@code running} says. */
    private static void run(EndBattle.Encounter e, ServerPlayer p, boolean running) {
        Vec3 was = p.position();
        if (running) {
            Vec3 way = was.subtract(e.sylar.position()).multiply(1, 0, 1).normalize();
            EndBattleGameTests.stand(e, p, was.x - way.z * 0.25, was.z + way.x * 0.25);
        }
        p.setKnownMovement(p.position().subtract(was).multiply(1, 0, 1));
    }

    @GameTest(template = "rewind_empty", batch = "endcrowd_01", timeoutTicks = 100)
    public static void everythingAboutACrowdGrowsWithIt(GameTestHelper h) {
        for (int n = 1; n < 8; n++) {
            h.assertTrue(Crowd.health(n + 1) > Crowd.health(n), "One more of them, more health (" + n + ")");
            h.assertTrue(Crowd.hitCap(.05F, n + 1) <= Crowd.hitCap(.05F, n) && Crowd.secondCap(.05F, n + 1) <= Crowd.secondCap(.05F, n), "and no more of it at a time");
            h.assertTrue(Crowd.blows(n + 1) >= Crowd.blows(n) && Crowd.cuts(n + 1) >= Crowd.cuts(n) && Crowd.guard(n + 1) >= Crowd.guard(n), "harder blows, a stronger guard");
            h.assertTrue(Crowd.rest(100, n + 1) <= Crowd.rest(100, n) && Crowd.breath(100, n + 1) <= Crowd.breath(100, n), "less rest");
            h.assertTrue(Crowd.together(n) <= n && Crowd.together(n + 1) >= Crowd.together(n), "and never more of them to break off a move than there are");
        }
        for (int n = 1; n <= Crowd.FEW; n++)
            h.assertTrue(Crowd.cuts(n) == 1 && Crowd.blows(n) == 1 && Crowd.guard(n) == 1 && Crowd.rest(100, n) == 100 && Crowd.hitCap(.05F, n) == .05F && Crowd.together(n) == 1, n + " of them meet him as he always was");
        h.assertTrue(Crowd.cuts(4) < 1.6 && Crowd.cuts(6) > 1.9, "Six are hit much harder than four");
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "endcrowd_02", timeoutTicks = 200)
    public static void sixOfThemMeetMoreOfHimThanFour(GameTestHelper h) {
        float[] health = new float[2], blow = new float[2], dragon = new float[2];
        for (int i = 0; i < 2; i++) {
            int at = i, size = i == 0 ? 4 : 6;
            party(h, size, false, 1, (e, party) -> dragon[at] = e.dragon.getMaxHealth() * e.damage.units(e.dragon));
            party(h, size, true, 1, (e, party) -> {
                health[at] = e.damage.effective();
                e.duel.harm(party.get(1), 8, false);
                blow[at] = party.get(1).getMaxHealth() - party.get(1).getHealth();
                if (at == 0) return;
                h.assertTrue(health[1] > health[0] * 1.3 && dragon[1] > dragon[0] * 1.3, "Six fight more of each (" + health[0] + ", " + health[1] + "; " + dragon[0] + ", " + dragon[1] + ")");
                h.assertTrue(blow[0] > 0 && blow[1] > blow[0] * 1.2, "and the same blow is worse (" + blow[0] + ", " + blow[1] + ")");
            });
        }
    }

    // ------------------------------------------------------------------
    // One Finger
    // ------------------------------------------------------------------

    @GameTest(template = "rewind_empty", batch = "endcrowd_03", timeoutTicks = 200)
    public static void oneFingerCutsEverybodyAtOnce(GameTestHelper h) {
        for (int phase = 1; phase <= 3; phase++) party(h, 6, true, phase, (e, party) -> {
            // (The stones he brings down as the last phase begins would shelter some of them.)
            e.duel.clearPiles();
            begin(h, e, party.getFirst(), "finger");
            h.assertTrue(e.duel.lines.size() == 6, "A line for each of the six (" + e.duel.lines.size() + "; hidden from him: " + hidden(e, party) + ")");
            int sets = InheritanceGeometry.fingers(e.phase);
            for (int i = 0; i < sets; i++) {
                int lands = InheritanceCrowd.lands(i);
                while (e.duel.casting != null && e.duel.castAge < lands - 1) { quietly(e, 1); stay(e, party); }
                h.assertTrue(party.stream().noneMatch(EndCrowdGameTests::hurt), "Set " + i + " hurts nobody until it lands");
                quietly(e, 1);
                for (ServerPlayer p : party) h.assertTrue(hurt(p), "Set " + i + " lands on number " + party.indexOf(p));
                for (ServerPlayer p : party) heal(p);
                stay(e, party);
            }
            h.assertTrue(e.duel.casting == null && e.duel.lines.isEmpty() && e.duel.recover > 0, "and then he is out of breath, after " + sets);
        });
    }
    /** Whom he can't see from where he stands, and what is in the way. */
    private static List<String> hidden(EndBattle.Encounter e, List<ServerPlayer> party) {
        List<String> out = new ArrayList<>();
        for (ServerPlayer p : party) {
            var hit = e.level.clip(new net.minecraft.world.level.ClipContext(e.sylar.getEyePosition(), p.getEyePosition(), net.minecraft.world.level.ClipContext.Block.COLLIDER,
                    net.minecraft.world.level.ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty()));
            if (hit.getType() != net.minecraft.world.phys.HitResult.Type.MISS) out.add(party.indexOf(p) + " behind " + e.level.getBlockState(hit.getBlockPos()) + " at " + hit.getBlockPos());
        }
        return out;
    }
    private static void stay(EndBattle.Encounter e, List<ServerPlayer> party) {
        for (int i = 0; i < party.size(); i++) { EndBattleGameTests.stand(e, party.get(i), SPOTS[i][0], SPOTS[i][1]); party.get(i).setKnownMovement(Vec3.ZERO); }
    }

    @GameTest(template = "rewind_empty", batch = "endcrowd_04", timeoutTicks = 200)
    public static void hisLinesGoWhereTheyAreRunningTo(GameTestHelper h) {
        // Whoever runs on is cut; whoever stops once it is drawn is not.
        for (boolean on : new boolean[]{true, false}) party(h, 3, true, 1, (e, party) -> {
            ServerPlayer p = party.get(2);
            for (int i = 0; i < 4; i++) run(e, p, true);
            begin(h, e, party.getFirst(), "finger");
            for (int i = 0; i < InheritanceGeometry.FINGER; i++) { run(e, p, on || i < 2); quietly(e, 1); }
            h.assertTrue(hurt(p) == on, on ? "Running on into the line he drew ahead of them, they are cut" : "Having stopped, it goes by in front of them");
        });
    }

    @GameTest(template = "rewind_empty", batch = "endcrowd_05", timeoutTicks = 200)
    public static void somethingInTheWayStopsHisLine(GameTestHelper h) {
        party(h, 3, true, 1, (e, party) -> {
            ServerPlayer p = party.get(2);
            begin(h, e, party.getFirst(), "finger");
            List<BlockPos> wall = new ArrayList<>();
            Vec3 between = p.position().lerp(e.sylar.position(), 0.25);
            try {
                for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) for (int y = 0; y < 4; y++) {
                    BlockPos at = BlockPos.containing(between.x + x, p.getY() + y, between.z + z);
                    if (e.level.getBlockState(at).isAir()) { e.level.setBlockAndUpdate(at, Blocks.OBSIDIAN.defaultBlockState()); wall.add(at); }
                }
                quietly(e, InheritanceGeometry.FINGER);
                h.assertTrue(!hurt(p), "Behind something, the line at them stops at it");
                h.assertTrue(hurt(party.getFirst()) && hurt(party.get(1)), "and the others are cut all the same");
            } finally { for (BlockPos at : wall) e.level.setBlockAndUpdate(at, Blocks.AIR.defaultBlockState()); }
        });
    }

    @GameTest(template = "rewind_empty", batch = "endcrowd_06", timeoutTicks = 200)
    public static void itTakesSeveralOfThemToBreakAMoveOff(GameTestHelper h) {
        for (int size : new int[]{2, 4, 6}) party(h, size, true, 1, (e, party) -> {
            begin(h, e, party.getFirst(), "finger");
            quietly(e, 4);
            int needs = size == 2 ? 1 : size == 4 ? 3 : 4;
            for (int i = 0; i < needs - 1; i++) {
                strike(e, party.get(i), 20);
                strike(e, party.get(i), 20);
                h.assertTrue(e.duel.casting != null && e.duel.reeling == 0, size + " of them: he goes on through " + (i + 1) + ", however often each hits him");
            }
            strike(e, party.get(needs - 1), 20);
            h.assertTrue(e.duel.casting == null && e.duel.reeling > 0 && e.duel.lines.isEmpty(), size + " of them: " + needs + " together stagger him out of it");
            quietly(e, InheritanceGeometry.FINGER * 2);
            for (ServerPlayer p : party) h.assertTrue(!hurt(p), "and no line lands");
        });
    }

    @GameTest(template = "rewind_empty", batch = "endcrowd_15", timeoutTicks = 200)
    public static void blowsOnTopOfEachOtherAllCountAndEachMoveStartsAgain(GameTestHelper h) {
        party(h, 6, true, 1, (e, party) -> {
            int needs = Crowd.together(6);
            begin(h, e, party.getFirst(), "finger");
            quietly(e, 4);
            for (int i = 0; i < needs - 1; i++) strike(e, party.get(i), 8);
            e.duel.cancel();
            begin(h, e, party.getFirst(), "finger");
            quietly(e, 4);
            strike(e, party.get(needs - 1), 8);
            h.assertTrue(e.duel.casting != null, "Who hit him during the last move doesn't count towards this one");
            e.duel.cancel();
            begin(h, e, party.getFirst(), "finger");
            quietly(e, 4);
            // All in one tick: only the first of them takes anything off him.
            e.sylar.invulnerableTime = 0;
            float full = e.sylar.getHealth(), first = 0;
            for (int i = 0; i < needs; i++) {
                h.assertTrue(e.duel.casting != null, "Number " + i + " finds him still at it");
                e.sylar.hurt(party.get(i).damageSources().playerAttack(party.get(i)), 8);
                if (i == 0) first = full - e.sylar.getHealth();
            }
            h.assertTrue(first > 0 && Math.abs(full - e.sylar.getHealth() - first) < 0.001, "The rest did him no harm (" + first + ")");
            h.assertTrue(e.duel.casting == null && e.duel.reeling > 0, "and still, together, they stop him");
        });
    }

    // ------------------------------------------------------------------
    // The Hunger
    // ------------------------------------------------------------------

    /** Until he has hold of {@code p}'s power and is drawing it. */
    private static void drawing(GameTestHelper h, EndBattle.Encounter e, ServerPlayer p) {
        begin(h, e, p, "hunger");
        quietly(e, InheritanceGeometry.HUNGER);
        h.assertTrue(e.duel.prey == p && !EndBattle.interference(p), "He has a hold on it, and hasn't taken it yet");
    }

    @GameTest(template = "rewind_empty", batch = "endcrowd_07", timeoutTicks = 200)
    public static void theHungerTakesOnePowerForAWhile(GameTestHelper h) {
        party(h, 6, true, 1, (e, party) -> {
            ServerPlayer p = party.get(1);
            float plain = e.duel.strength();
            drawing(h, e, p);
            quietly(e, InheritanceGeometry.HUNGER_TAKES - 1);
            h.assertTrue(!EndBattle.interference(p) && !hurt(p), "Not until he has drawn all of it");
            quietly(e, 1);
            h.assertTrue(EndBattle.interference(p) && hurt(p), "Then they have nothing");
            for (ServerPlayer q : party) if (q != p) h.assertTrue(!EndBattle.interference(q), "and only they");
            h.assertTrue(e.duel.strength() > plain, "He hits harder with it in him (" + plain + ", " + e.duel.strength() + ")");
            quietly(e, InheritanceGeometry.HUNGER_KEEPS + 1);
            h.assertTrue(!EndBattle.interference(p) && e.duel.robbed == null && Math.abs(e.duel.strength() - plain) < 0.001, "Used up, it is theirs again");
        });
    }

    @GameTest(template = "rewind_empty", batch = "endcrowd_08", timeoutTicks = 200)
    public static void hisGuardBreakingGivesThePowerBack(GameTestHelper h) {
        party(h, 6, true, 1, (e, party) -> {
            ServerPlayer p = party.get(1);
            drawing(h, e, p);
            quietly(e, InheritanceGeometry.HUNGER_TAKES + 5);
            h.assertTrue(EndBattle.interference(p), "He has it");
            e.duel.down(40, 0);
            h.assertTrue(!EndBattle.interference(p) && e.duel.robbed == null, "On his knees he lets go of it");
        });
    }

    @GameTest(template = "rewind_empty", batch = "endcrowd_09", timeoutTicks = 200)
    public static void onlyTheirFriendsCanCutTheHunger(GameTestHelper h) {
        party(h, 6, true, 1, (e, party) -> {
            ServerPlayer p = party.get(1);
            // The others with everything they have.
            drawing(h, e, p);
            for (int i = 0; i < 3; i++) strike(e, p, 20);
            h.assertTrue(e.duel.prey == p, "Their own blows do nothing to it");
            for (int i : new int[]{0, 2, 3}) { strike(e, party.get(i), 8); strike(e, party.get(i), 8); }
            h.assertTrue(e.duel.prey == p, "Three of six aren't enough");
            strike(e, party.get(4), 20);
            h.assertTrue(e.duel.prey == null && e.duel.reeling > 0 && e.duel.stance > 0, "A fourth cuts it, and he reels");
            quietly(e, InheritanceGeometry.HUNGER_TAKES);
            h.assertTrue(!EndBattle.interference(p) && !hurt(p), "They keep it");
            // Or one of them, for long enough, with blows that aren't.
            e.duel.reeling = 0;
            drawing(h, e, p);
            int blows = 0;
            while (e.duel.prey == p && e.duel.preyAge < InheritanceGeometry.HUNGER_TAKES - 1) { strike(e, party.get(0), 7); blows++; quietly(e, 1); }
            h.assertTrue(e.duel.prey == null && e.duel.reeling > 0 && !EndBattle.interference(p) && blows > 3, "Enough small ones do it too (" + blows + ")");
        });
    }

    @GameTest(template = "rewind_empty", batch = "endcrowd_10", timeoutTicks = 200)
    public static void outOfHisSightTheHungerFindsNothing(GameTestHelper h) {
        party(h, 6, true, 1, (e, party) -> {
            ServerPlayer p = party.get(1);
            drawing(h, e, p);
            quietly(e, 10);
            Vec3 at = e.sylar.position().subtract(p.position()).normalize();
            EndBattleGameTests.stand(e, p, p.getX() - at.x * InheritanceGeometry.HUNGER_REACH * 1.3, p.getZ() - at.z * InheritanceGeometry.HUNGER_REACH * 1.3);
            quietly(e, InheritanceGeometry.HUNGER_BLIND + 2);
            h.assertTrue(e.duel.prey == null && !EndBattle.interference(p) && e.duel.reeling == 0, "Away from him, his hand closes on nothing");
        });
    }

    @GameTest(template = "rewind_empty", batch = "endcrowd_11", timeoutTicks = 200)
    public static void aFewOfThemNeverMeetTheHunger(GameTestHelper h) {
        for (int size : new int[]{2, 3}) party(h, size, true, 1, (e, party) -> {
            e.duel.ticks = 400;
            int want = InheritanceCrowd.HUNGER_MOVE.want().of(e.duel, party.get(1), 6);
            h.assertTrue(want > 0 == size >= 3, size + " of them: " + want);
            e.suppressed.put(party.get(1).getUUID(), e.clock + 100);
            h.assertTrue(InheritanceCrowd.HUNGER_MOVE.want().of(e.duel, party.get(1), 6) == 0, "Nor does anybody whose power is out of reach already");
        });
    }

    // ------------------------------------------------------------------
    // The Dragon's shackles
    // ------------------------------------------------------------------

    private static final double[][] PAIRS = {{12, 12}, {16, 12}, {-12, 12}, {-16, 12}, {12, -12}, {16, -12}};
    private static void chained(GameTestHelper h, EndBattle.Encounter e, List<ServerPlayer> party) {
        for (int i = 0; i < party.size(); i++) EndBattleGameTests.stand(e, party.get(i), PAIRS[i][0], PAIRS[i][1]);
        int chains = e.seal.shackles.begin();
        h.assertTrue(chains == SealGeometry.shackles(party.size()), party.size() + " of them, " + chains + " chains");
    }
    private static void pass(EndBattle.Encounter e, int ticks) { for (int i = 0; i < ticks; i++) e.seal.shackles.tick(); }

    @GameTest(template = "rewind_empty", batch = "endcrowd_12", timeoutTicks = 200)
    public static void theDragonChainsThemTwoByTwo(GameTestHelper h) {
        party(h, 6, false, 1, (e, party) -> {
            chained(h, e, party);
            var chains = e.seal.shackles.chains;
            for (int i = 0; i < 6; i += 2) {
                ServerPlayer a = party.get(i), b = party.get(i + 1);
                h.assertTrue(chains.stream().anyMatch(c -> c.holds(a) && c.holds(b)), "The two nearest each other: " + i);
            }
            // Before it has shut on their wrists nothing runs along it.
            e.seal.hit(party.get(0), null, 10);
            h.assertTrue(hurt(party.get(0)) && !hurt(party.get(1)), "Still in the air, it holds nobody");
            heal(party.get(0));
            pass(e, SealGeometry.SHACKLE + 1);
            e.seal.hit(party.get(0), null, 10);
            float one = party.get(0).getMaxHealth() - party.get(0).getHealth(), two = party.get(1).getMaxHealth() - party.get(1).getHealth();
            h.assertTrue(Math.abs(two / one - SealGeometry.SHACKLE_SHARE) < 0.05, "A blow on one is half of one on the other (" + one + ", " + two + ")");
            for (int i = 2; i < 6; i++) h.assertTrue(!hurt(party.get(i)), "and nothing to anyone else");
        });
        party(h, 2, false, 1, (e, party) -> h.assertTrue(e.seal.shackles.begin() == 0, "Two of them it leaves alone"));
    }

    @GameTest(template = "rewind_empty", batch = "endcrowd_13", timeoutTicks = 200)
    public static void pulledApartAShackleBreaksAndLeftAloneItShuts(GameTestHelper h) {
        party(h, 4, false, 1, (e, party) -> {
            chained(h, e, party);
            pass(e, SealGeometry.SHACKLE + 10);
            h.assertTrue(e.seal.shackles.chains.size() == 2, "Both hold");
            // The first two run opposite ways.
            EndBattleGameTests.stand(e, party.get(0), 4, 12);
            EndBattleGameTests.stand(e, party.get(1), 4 + SealGeometry.SHACKLE_SNAPS + 1, 12);
            pass(e, 1);
            h.assertTrue(e.seal.shackles.chains.size() == 1 && !hurt(party.get(0)) && !hurt(party.get(1)), "Pulled far enough it breaks, and costs them nothing");
            pass(e, SealGeometry.SHACKLE_HOLDS - 12);
            h.assertTrue(!hurt(party.get(2)) && !hurt(party.get(3)), "The other two have until it is up");
            pass(e, 1);
            h.assertTrue(e.seal.shackles.chains.isEmpty(), "Then it shuts");
            for (int i = 2; i < 4; i++) {
                Vec3 mid = party.get(2).position().lerp(party.get(3).position(), 0.5).subtract(party.get(i).position());
                h.assertTrue(hurt(party.get(i)) && party.get(i).getDeltaMovement().dot(mid) > 0, "on both of them, and drags them together (" + i + ")");
            }
        });
    }

    @GameTest(template = "rewind_empty", batch = "endcrowd_14", timeoutTicks = 200)
    public static void theShacklesComeRoundAndTheConsoleCanAsk(GameTestHelper h) {
        party(h, 4, false, 1, (e, party) -> {
            for (int i = 0; i < 4; i++) EndBattleGameTests.stand(e, party.get(i), PAIRS[i][0], PAIRS[i][1]);
            e.still(false);
            e.clock = e.seal.shackles.next - 1;
            e.seal.shackles.tick();
            h.assertTrue(e.seal.shackles.chains.isEmpty(), "Not before its time");
            e.clock++;
            e.seal.shackles.tick();
            int wait = e.seal.shackles.next - e.clock;
            h.assertTrue(e.seal.shackles.chains.size() == 2 && wait > SealGeometry.SHACKLE + SealGeometry.SHACKLE_HOLDS, "Then it throws them, and not again until these are done (" + wait + ")");
            e.seal.clear();
            h.assertTrue(e.seal.shackles.chains.isEmpty(), "The fight's end takes them off");
            String said = e.seal.operator(SealFight.OPERATOR.size(), party.get(2));
            h.assertTrue(e.seal.shackles.chains.size() == 1 && e.seal.shackles.chains.getFirst().holds(party.get(2)) && e.seal.shackles.chains.getFirst().holds(party.get(3)), "The console chains whoever it is told to, to the nearest (" + said + ")");
            h.assertTrue(e.seal.status().contains("chained to"), "and says who is (" + e.seal.status() + ")");
            // Someone who leaves the fight takes their end with them.
            party.get(3).setHealth(0);
            e.seal.shackles.tick();
            h.assertTrue(e.seal.shackles.chains.isEmpty(), "Nobody stays chained to someone who is gone");
        });
    }
}

package com.jayptucker.heroesevolved.endgame.hole;

import com.jayptucker.heroesevolved.admin.AdminEvents;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.endgame.EndBattleGameTests;
import com.jayptucker.heroesevolved.endgame.EndData;
import com.jayptucker.heroesevolved.flare.SolarFlare;
import com.jayptucker.heroesevolved.newworld.Landfall;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.newworld.NewWorldGameTests;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/**
 * Sylar's black hole (2.0 part one; docs/the-living-seal.md, "The black hole"): it draws everyone in the End, holds them
 * safe with nothing taken until their films end, lets them go back by the console or on into the new world
 * (newworld/NewWorldGameTests has the crossing itself), and opens in a world that won its End before the update.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class BlackHoleGameTests {
    private static ServerLevel end(GameTestHelper h) { return h.getLevel().getServer().getLevel(Level.END); }

    private static void clean(GameTestHelper h) {
        BlackHole.reset(h.getLevel().getServer());
        NewWorldGameTests.clean(h);
        EndBattleGameTests.clean(h);
    }

    /** Everyone in the End when he dies is drawn in, the nearest first, the rest by the end of the draw; held, they are safe. */
    @GameTest(template = "rewind_empty", batch = "hole_draw", timeoutTicks = 400)
    public static void theDrawnAreTakenAndHeldSafeWithNothingLost(GameTestHelper h) {
        clean(h);
        var server = h.getLevel().getServer();
        ServerLevel end = end(h);
        Vec3 at = new Vec3(.5, 90, .5);
        ServerPlayer near = EndBattleGameTests.player(h, 16), far = EndBattleGameTests.player(h, 22);
        near.setPos(at.subtract(0, near.getBbHeight() / 2, 0));
        far.setPos(60, 70, 0);
        far.getInventory().add(new ItemStack(Items.DIAMOND, 9));
        ServerPlayer creative = EndBattleGameTests.player(h, 16);
        creative.setGameMode(GameType.CREATIVE);
        var power = far.getData(ModDataAttachments.PLAYER_ABILITIES).assignedPower().orElseThrow().getKey();
        int level = PlayerProgressionService.getPowerLevel(far);
        EndData.get(server).home(far.getUUID(), new EndData.Home(Level.OVERWORLD, new Vec3(5.5, 120, 5.5), 0, 0));
        BlackHole.open(end, at, List.of(near, far, creative));
        h.assertTrue(BlackHole.open(server) && HoleData.get(server).drawn().size() == 2, "It opens and draws the two who can be drawn (not creative)");
        h.assertTrue(com.jayptucker.heroesevolved.story.StoryLead.next(creative).contains("End portal") && !com.jayptucker.heroesevolved.journal.Objectives.listed(creative, com.jayptucker.heroesevolved.journal.Objectives.find("seal")),
                "Whoever it doesn't take is sent to it, not to the stronghold: " + com.jayptucker.heroesevolved.story.StoryLead.next(creative));
        h.startSequence()
                .thenExecuteAfter(HoleGeometry.DRAW_FROM + 5, () -> {
                    h.assertTrue(BlackHole.held(near), "The one at its heart is taken as the draw begins");
                    h.assertTrue(!BlackHole.held(far) && !BlackHole.held(creative), "The far one is still being drawn; creative never is");
                })
                .thenWaitUntil(() -> h.assertTrue(BlackHole.held(far), "Everyone drawn is taken by the end of the draw"))
                .thenExecute(() -> {
                    h.assertTrue(far.isSpectator() && near.isSpectator(), "Held as spectators: unseen and untouchable");
                    h.assertTrue(far.position().distanceTo(at) < 1.5, "Held at its heart: " + far.position());
                    far.invulnerableTime = 0;
                    h.assertTrue(!far.hurt(far.damageSources().magic(), 10) && far.getHealth() == 20, "Nothing hurts the held");
                    far.getFoodData().addExhaustion(30);
                    BlackHole.tick(server);
                    h.assertTrue(far.getFoodData().getExhaustionLevel() == 0, "And they never get hungry");
                    h.assertTrue(far.getInventory().countItem(Items.DIAMOND) == 9, "Nothing is taken: their items");
                    h.assertTrue(far.getData(ModDataAttachments.PLAYER_ABILITIES).assignedPower().map(e -> e.getKey().equals(power)).orElse(false),
                            "Nothing is taken: their power");
                    h.assertTrue(PlayerProgressionService.getPowerLevel(far) == level, "Nothing is taken: their level (" + level + ")");
                    var record = HoleData.get(server).held(far.getUUID());
                    h.assertTrue(record != null && record.how().equals("sylar") && record.mode() == GameType.SURVIVAL
                            && Level.OVERWORLD.equals(record.homeIn()), "The world records who, when, how and from where");
                    h.assertTrue(BlackHole.held(server).stream().anyMatch(line -> line.contains("SealTester")), "The console lists them");
                    // The console lets one go: home, as they were.
                    h.assertTrue(BlackHole.release(server, far.getUUID()) && !BlackHole.held(far), "Released");
                    h.assertTrue(far.gameMode.getGameModeForPlayer() == GameType.SURVIVAL, "In the game mode they had");
                    h.assertTrue(far.level().dimension() == Level.OVERWORLD && far.position().distanceTo(new Vec3(5.5, 120, 5.5)) < 2,
                            "Back where they came into the End from: " + far.position());
                    h.assertTrue(far.getInventory().countItem(Items.DIAMOND) == 9, "With everything they had");
                    // The other logs in again while held: their films long over, they cross into the new world.
                    BlackHole.login(new PlayerEvent.PlayerLoggedInEvent(near));
                    h.assertTrue(!BlackHole.held(near) && NewWorld.crossed(near) && NewWorld.is(near.level()),
                            "Held when they come back: they cross into the new world (" + near.level().dimension().location() + ")");
                    h.assertTrue(near.getData(ModDataAttachments.PLAYER_ABILITIES).assignedPower().isEmpty(), "Their power is torn out");
                    h.assertTrue(near.gameMode.getGameModeForPlayer() == GameType.SURVIVAL && Landfall.falling(near), "Falling, in the mode they had");
                    h.assertTrue(BlackHole.releaseAll(server) == 0, "Nobody is left to let go");
                })
                .thenExecute(() -> clean(h))
                .thenSucceed();
    }

    /** Someone held who is away when the console lets them go is let go as they come back. */
    @GameTest(template = "rewind_empty", batch = "hole_later", timeoutTicks = 100)
    public static void releasingSomeoneAwayLetsThemGoAtLogin(GameTestHelper h) {
        clean(h);
        try {
            var server = h.getLevel().getServer();
            ServerPlayer p = EndBattleGameTests.player(h, 16);
            BlackHole.take(p, "admin", false);
            h.assertTrue(BlackHole.held(p) && p.isSpectator(), "Taken by the console");
            BlackHole.logout(new PlayerEvent.PlayerLoggedOutEvent(p));
            h.assertTrue(BlackHole.release(server, p.getUUID()) && HoleData.get(server).releasing().contains(p.getUUID()) && BlackHole.held(p),
                    "Away: let go at their next login");
            BlackHole.login(new PlayerEvent.PlayerLoggedInEvent(p));
            h.assertTrue(!BlackHole.held(p) && !p.isSpectator(), "Let go as they log in");
        } finally {
            clean(h);
        }
        h.succeed();
    }

    /** One of those whose offerings opened the End, away when it took the others: it comes for them when they next join, once. */
    @GameTest(template = "rewind_empty", batch = "hole_late", timeoutTicks = 200)
    public static void whoeverOpenedTheEndAndWasAwayIsTakenWhenTheyJoin(GameTestHelper h) {
        clean(h);
        var server = h.getLevel().getServer();
        var pact = com.jayptucker.heroesevolved.endportal.PortalPact.get(server);
        ServerPlayer opener = EndBattleGameTests.player(h, 16), other = EndBattleGameTests.player(h, 16);
        opener.setServerLevel(server.overworld());
        other.setServerLevel(server.overworld());
        com.jayptucker.heroesevolved.endportal.PortalPactLink.opened(server, opener);
        BlackHole.login(new PlayerEvent.PlayerLoggedInEvent(opener));
        BlackHole.open(end(h), new Vec3(.5, 90, .5), List.of());
        h.startSequence()
                .thenExecuteAfter(70, () -> h.assertTrue(!BlackHole.held(opener), "Joining before there was a hole means nothing"))
                .thenExecute(() -> {
                    BlackHole.login(new PlayerEvent.PlayerLoggedInEvent(opener));
                    BlackHole.login(new PlayerEvent.PlayerLoggedInEvent(other));
                    h.assertTrue(!BlackHole.held(opener), "They see where they are first");
                })
                .thenExecuteAfter(70, () -> {
                    h.assertTrue(BlackHole.held(opener) && HoleData.get(server).held(opener.getUUID()).how().equals("late"), "It comes for the one who opened the End");
                    h.assertTrue(!BlackHole.held(other), "And for nobody else");
                    BlackHole.release(server, opener.getUUID());
                    h.assertTrue(!BlackHole.owed(opener), "Let go by an admin, it doesn't come again");
                    clean(h);
                })
                .thenSucceed();
    }

    private static final String COMING = "Now it is coming for you";

    /**
     * Those who opened the End and are online elsewhere as he dies: once it has everyone it drew, they are told, and taken
     * ten seconds later. In the Asylum nothing is said and nothing takes them until they are home; burned out there, with no
     * power, they cross all the same.
     */
    @GameTest(template = "rewind_empty", batch = "hole_online", timeoutTicks = 900)
    public static void anOpenerElsewhereIsTakenAfterTheOthersAndNeverOutOfTheAsylum(GameTestHelper h) {
        clean(h);
        var server = h.getLevel().getServer();
        HoleData data = HoleData.get(server);
        ServerLevel asylum = server.getLevel(com.jayptucker.heroesevolved.asylum.Asylum.DIMENSION);
        ServerPlayer there = EndBattleGameTests.player(h, 16), away = EndBattleGameTests.player(h, 16), burnt = EndBattleGameTests.player(h, 16),
                back = EndBattleGameTests.player(h, 16), other = EndBattleGameTests.player(h, 16);
        for (ServerPlayer p : List.of(away, other)) p.setServerLevel(server.overworld());
        // One spent their last life against him; one logged out in there, and is back.
        for (ServerPlayer p : List.of(burnt, back)) p.setServerLevel(asylum);
        for (ServerPlayer p : List.of(there, away, burnt, back)) com.jayptucker.heroesevolved.endportal.PortalPactLink.opened(server, p);
        there.setPos(60, 70, 0);
        boolean[] watching = {true};
        long[] told = {-1};
        h.onEachTick(() -> {
            if (!watching[0]) return;
            BlackHole.seek(server, data, List.of(away, burnt, other));
            if (told[0] < 0 && EndBattleGameTests.heard(away, COMING) > 0) {
                told[0] = server.overworld().getGameTime();
                h.assertTrue(BlackHole.held(there), "It has everyone it drew before it says a word to anyone else");
            }
        });
        BlackHole.open(end(h), new Vec3(.5, 90, .5), List.of(there));
        BlackHole.login(new PlayerEvent.PlayerLoggedInEvent(back));
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(BlackHole.held(away), "The one who was elsewhere is taken after the others"))
                .thenExecute(() -> {
                    long waited = server.overworld().getGameTime() - told[0];
                    h.assertTrue(told[0] >= 0 && Math.abs(waited - BlackHole.WARNED) <= 2, "About ten seconds after they are told: " + waited);
                    h.assertTrue(data.held(away.getUUID()).how().equals("late") && EndBattleGameTests.heard(away, COMING) == 1, "Told once");
                })
                .thenExecuteAfter(BlackHole.WARNED + 40, () -> {
                    for (ServerPlayer p : List.of(burnt, back))
                        h.assertTrue(!BlackHole.held(p) && EndBattleGameTests.heard(p, "You gave the ring") == 0, "In the Asylum: not taken, not a word");
                    h.assertTrue(!BlackHole.held(other) && EndBattleGameTests.heard(other, "You gave the ring") == 0, "And nothing for someone who gave no offering");
                    com.jayptucker.heroesevolved.ability.service.PowerWipe.unmake(burnt);
                    for (ServerPlayer p : List.of(burnt, back)) p.setServerLevel(server.overworld());
                })
                .thenExecuteAfter(20, () -> {
                    for (ServerPlayer p : List.of(burnt, back))
                        h.assertTrue(!BlackHole.held(p) && EndBattleGameTests.heard(p, COMING) == 1, "Home: told first");
                })
                .thenWaitUntil(() -> h.assertTrue(BlackHole.held(burnt) && BlackHole.held(back), "Then taken"))
                .thenExecute(() -> {
                    h.assertTrue(!BlackHole.held(other), "Someone who opened nothing is never taken");
                    data.release(burnt.getUUID());
                    h.assertTrue(com.jayptucker.heroesevolved.newworld.Crossing.cross(burnt, "late", GameType.SURVIVAL, true) && NewWorld.crossed(burnt)
                            && com.jayptucker.heroesevolved.newworld.NewWorldData.get(server).crossed(burnt.getUUID()).power() == null, "With no power left to lose, they cross all the same");
                    h.assertTrue(com.jayptucker.heroesevolved.newworld.NewWorldAdmin.undo(burnt).contains("undone") && !BlackHole.owed(burnt), "Undone by an admin, it doesn't come again");
                    watching[0] = false;
                    clean(h);
                })
                .thenSucceed();
    }

    /** A hole the console opens to look at took nobody, so nobody is owed to it: not at login, nor while they play. */
    @GameTest(template = "rewind_empty", batch = "hole_console", timeoutTicks = 100)
    public static void aHoleTheConsoleOpensComesForNobody(GameTestHelper h) {
        clean(h);
        var server = h.getLevel().getServer();
        ServerPlayer opener = EndBattleGameTests.player(h, 16);
        opener.setServerLevel(server.overworld());
        com.jayptucker.heroesevolved.endportal.PortalPactLink.opened(server, opener);
        BlackHole.openHere(server);
        h.assertTrue(BlackHole.open(server) && !BlackHole.owed(opener), "It took no others");
        BlackHole.login(new PlayerEvent.PlayerLoggedInEvent(opener));
        BlackHole.seek(server, HoleData.get(server), List.of(opener));
        h.runAfterDelay(70, () -> {
            h.assertTrue(!BlackHole.held(opener) && EndBattleGameTests.heard(opener, "You gave the ring") == 0, "Left alone");
            clean(h);
            h.succeed();
        });
    }

    /** A world that won its End before part one: no flare countdown, and the hole over the island. Once. */
    @GameTest(template = "rewind_empty", batch = "hole_update", timeoutTicks = 100)
    public static void anOldWorldGetsTheHoleAndLosesItsFlare(GameTestHelper h) {
        clean(h);
        var server = h.getLevel().getServer();
        HoleData data = HoleData.get(server);
        try {
            data.updated(false);
            SolarFlare.begin(server, true);
            EndData.get(server).completed = true;
            BlackHole.update(server);
            h.assertTrue(!SolarFlare.begun(server) && data.flareCleared(), "A running flare countdown is cleared");
            h.assertTrue(BlackHole.open(server) && data.old() && !data.seen()
                    && data.at().distanceTo(HoleGeometry.oldSpot(EndData.get(server).floor)) < 1e-6, "The hole opens over the island, its scene waiting");
            ServerPlayer p = EndBattleGameTests.player(h, 16);
            p.setPos(200, 70, 200);
            BlackHole.login(new PlayerEvent.PlayerLoggedInEvent(p));
            h.assertTrue(data.toldFlare(p.getUUID()), "Players are told once where the flare went");
            BlackHole.reset(server);
            BlackHole.update(server);
            h.assertTrue(!BlackHole.open(server), "Once: a closed hole stays closed after the update ran");
        } finally {
            data.updated(true);
            data.flareCleared(false);
            SolarFlare.clear(server);
            clean(h);
        }
        h.succeed();
    }

    /** Its pull reaches only so far, and grows toward its heart. */
    @GameTest(template = "rewind_empty", batch = "hole_pull", timeoutTicks = 100)
    public static void itsPullGrowsTowardItsHeart(GameTestHelper h) {
        h.assertTrue(HoleGeometry.pull(HoleGeometry.REACH + 1) == 0, "Nothing past its reach");
        h.assertTrue(HoleGeometry.pull(HoleGeometry.CORE + .5) > HoleGeometry.pull(HoleGeometry.REACH - 1)
                && HoleGeometry.pull(HoleGeometry.REACH - 1) > 0, "Stronger near its heart");
        h.assertTrue(HoleGeometry.draw(HoleGeometry.DRAW_TICKS) > HoleGeometry.draw(0), "His death's draw grows");
        h.succeed();
    }

    /** The console: open it, list it, close it; crack and mend time. */
    @GameTest(template = "rewind_empty", batch = "hole_admin", timeoutTicks = 100)
    public static void theConsoleOpensListsAndClosesIt(GameTestHelper h) {
        clean(h);
        var server = h.getLevel().getServer();
        try {
            var row = AdminEvents.describe(server, null).stream().filter(e -> e.id().equals("hole")).findFirst().orElseThrow();
            h.assertTrue(!row.active() && row.starts().size() == 9, "Its row, idle");
            h.assertTrue(AdminEvents.start(server, null, "hole", 3).startsWith("The black hole is open") && BlackHole.open(server), "Open over the island");
            h.assertTrue(AdminEvents.describe(server, null).stream().anyMatch(e -> e.id().equals("hole") && e.active()), "Active now");
            h.assertTrue(!HoleData.get(server).eats(), "Opening it from the console eats nothing");
            h.assertTrue(AdminEvents.start(server, null, "hole", 7).startsWith("The island, its pillars") && !HoleData.get(server).eats(),
                    "Eat asks twice: what is built there never comes back");
            HoleEater.only = new net.minecraft.world.level.levelgen.structure.BoundingBox(0, 300, 0, 0, 300, 0);
            h.assertTrue(AdminEvents.start(server, null, "hole", 7).startsWith("The black hole is eating the End") && HoleData.get(server).eats(),
                    "Pressed again, it begins eating");
            h.assertTrue(BlackHole.status(server).contains("eat"), "The console says so: " + BlackHole.status(server));
            h.assertTrue(AdminEvents.start(server, null, "hole", 0).startsWith("Select"), "Release needs a player");
            h.assertTrue(AdminEvents.cancel(server, null, "hole").startsWith("Everyone held") && !BlackHole.open(server) && !HoleData.get(server).eats(),
                    "Cancel closes it, and it stops eating");
            h.assertTrue(AdminEvents.start(server, null, "hole", 6).contains("time is cracked") && com.jayptucker.heroesevolved.time.TimeCrack.cracked(server), "Crack time");
            h.assertTrue(AdminEvents.start(server, null, "hole", 5).startsWith("Time is whole") && !com.jayptucker.heroesevolved.time.TimeCrack.cracked(server), "Mend time");
        } finally {
            HoleEater.only = null;
            clean(h);
        }
        h.succeed();
    }

    /**
     * The user, December 23, 2026: "one player holding onto the ground as the black hole sucks them in, the space-time one
     * hurt, trying to limp away, other players trying to maintain their ground"; their clock, "but the black hole sucks
     * theirs first"; "then the space time user gets sucked in and everyone else".
     */
    @GameTest(template = "rewind_empty", batch = "hole_halt", timeoutTicks = 500)
    public static void whoeverStopsTimeTriesLosesTheirPowerAndGoesFirst(GameTestHelper h) {
        clean(h);
        var server = h.getLevel().getServer();
        ServerLevel end = end(h);
        Vec3 at = new Vec3(.5, 80, .5);
        List<ServerPlayer> all = new java.util.ArrayList<>();
        for (int i = 0; i < 4; i++) {
            ServerPlayer p = EndBattleGameTests.player(h, 16);
            p.setPos(8.5 * Math.cos(i * 1.2), 66, 8.5 * Math.sin(i * 1.2));
            all.add(p);
        }
        // (The film's order has the stabber last; they are wounded, and can stop time.)
        ServerPlayer holder = all.getLast();
        holder.setData(com.jayptucker.heroesevolved.data.ModDataAttachments.PLAYER_ABILITIES, com.jayptucker.heroesevolved.ability.data.PlayerAbilityData.empty()
                .replaceWithUnlockedPower(com.jayptucker.heroesevolved.ability.registry.ModAbilities.TIME_MANIPULATION_ID));
        int tries = com.jayptucker.heroesevolved.endgame.HaltGeometry.at(com.jayptucker.heroesevolved.endgame.ReckoningGeometry.Cast.NONE);
        BlackHole.open(end, at, all);
        Inrush.begin(all, net.minecraft.util.RandomSource.create(7), new Inrush.Cues(0, tries, holder.getUUID(), holder.getUUID()));
        h.assertTrue(Inrush.way(holder.getUUID()) == com.jayptucker.heroesevolved.ability.ArmPose.END_LIMP, "The wounded one limps");
        h.assertTrue(Inrush.way(all.get(0).getUUID()) == com.jayptucker.heroesevolved.ability.ArmPose.END_CLING && Inrush.way(all.get(1).getUUID()) == com.jayptucker.heroesevolved.ability.ArmPose.END_RESIST
                && Inrush.way(all.get(2).getUUID()) == com.jayptucker.heroesevolved.ability.ArmPose.END_DIG_IN, "One hangs on to the ground, one leans from it, one digs in");
        long[] went = {0, 0, 0, 0};
        // When they turn to it, when it has their power, and when anyone else's (nothing drawn reaches a test's players).
        h.onEachTick(() -> {
            long now = end.getGameTime();
            if (went[1] == 0 && com.jayptucker.heroesevolved.network.ArmPosePayload.playing(holder) == com.jayptucker.heroesevolved.ability.ArmPose.END_HALT) went[1] = now;
            if (went[2] == 0 && BlackHole.torn(holder.getUUID())) went[2] = now;
            if (went[3] == 0 && all.stream().anyMatch(p -> p != holder && BlackHole.torn(p.getUUID()))) went[3] = now;
        });
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(BlackHole.held(holder), "It has the holder"))
                .thenExecute(() -> {
                    went[0] = end.getGameTime();
                    for (int i = 0; i < 3; i++) h.assertTrue(!BlackHole.held(all.get(i)), "Before anyone else");
                    long inrush = HoleData.get(server).drawnAt() + HoleGeometry.INRUSH_FROM + tries;
                    String told = "from " + inrush + ": turned " + went[1] + ", their power " + went[2] + ", anyone else's " + went[3];
                    h.assertTrue(Math.abs(went[1] - inrush) <= 1, "They turn to it and try to, " + told);
                    h.assertTrue(went[2] - went[1] == com.jayptucker.heroesevolved.endgame.HaltGeometry.TEAR, "It has their power before anything stops, " + told);
                    h.assertTrue(went[3] - went[1] == com.jayptucker.heroesevolved.endgame.HaltGeometry.BREAK, "And nobody else's until theirs is gone, " + told);
                })
                .thenWaitUntil(() -> h.assertTrue(all.stream().allMatch(BlackHole::held), "Then the rest of them"))
                .thenExecute(() -> h.assertTrue(end.getGameTime() - went[0] >= HoleGeometry.LEAD && end.getGameTime() - went[0] <= HoleGeometry.LEAD + HoleGeometry.SWEEP_SPREAD + 4,
                        "A little after: " + (end.getGameTime() - went[0])))
                .thenExecute(() -> clean(h))
                .thenSucceed();
    }

    /** They were all round the wounded one with their hands on them: its first pull throws them apart, each on ground of their own. */
    @GameTest(template = "rewind_empty", batch = "hole_scatter", timeoutTicks = 400)
    public static void itsFirstPullThrowsThemApart(GameTestHelper h) {
        clean(h);
        ServerLevel end = end(h);
        Vec3 at = new Vec3(.5, 140, .5), stood = new Vec3(10.5, 121, .5);
        java.util.Map<net.minecraft.core.BlockPos, net.minecraft.world.level.block.state.BlockState> was = new java.util.HashMap<>();
        // Test players keep no chunk loaded, and nobody is scattered onto ground that isn't loaded.
        List<net.minecraft.world.level.ChunkPos> held = net.minecraft.world.level.ChunkPos.rangeClosed(new net.minecraft.world.level.ChunkPos(-1, -1), new net.minecraft.world.level.ChunkPos(1, 1)).filter(c -> end.setChunkForced(c.x, c.z, true)).toList();
        for (net.minecraft.core.BlockPos pos : net.minecraft.core.BlockPos.betweenClosed(-16, 120, -16, 16, 120, 16)) {
            was.put(pos.immutable(), end.getBlockState(pos));
            end.setBlock(pos, net.minecraft.world.level.block.Blocks.END_STONE.defaultBlockState(), 2);
        }
        List<ServerPlayer> all = new java.util.ArrayList<>();
        for (int i = 0; i < 5; i++) {
            ServerPlayer p = EndBattleGameTests.player(h, 16);
            p.setPos(stood.add(i == 4 ? 0 : Math.cos(i * 1.6), 0, i == 4 ? 0 : Math.sin(i * 1.6)));
            all.add(p);
        }
        ServerPlayer hurt = all.getLast();
        BlackHole.open(end, at, all);
        Inrush.begin(all, net.minecraft.util.RandomSource.create(7), new Inrush.Cues(0, 6, null, hurt.getUUID()));
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(all.stream().allMatch(p -> com.jayptucker.heroesevolved.network.ArmPosePayload.playing(p) == Inrush.way(p.getUUID())), "They are all fighting it"))
                .thenExecute(() -> {
                    for (ServerPlayer p : all) {
                        h.assertTrue(p.getY() > 120.5 && p.getY() < 122.5, "Still on the ground: " + p.position());
                        for (ServerPlayer o : all) h.assertTrue(o == p || o.position().subtract(p.position()).horizontalDistance() > HoleGeometry.SCATTER - 1.4,
                                "Apart from each other: " + p.position() + " and " + o.position() + (end.hasChunkAt(net.minecraft.core.BlockPos.containing(9, 120, -4)) ? "" : ", and the ground beside them isn't loaded"));
                    }
                    was.forEach((pos, state) -> end.setBlock(pos, state, 2));
                    held.forEach(c -> end.setChunkForced(c.x, c.z, false));
                    clean(h);
                })
                .thenSucceed();
    }

    /**
     * The inrush (endgame/hole/Inrush): everyone who watched his death fights it, braced, while it tears a few things out
     * of their packs (never the one-of-a-kind or what was just won), then it sweeps them off their feet one after another
     * and takes them, the last of them by the end of its spread.
     */
    @GameTest(template = "rewind_empty", batch = "hole_inrush", timeoutTicks = 500)
    public static void theInrushTearsThingsLooseAndSweepsEveryoneIn(GameTestHelper h) {
        clean(h);
        var server = h.getLevel().getServer();
        ServerLevel end = end(h);
        Vec3 at = new Vec3(.5, 80, .5);
        ServerPlayer first = EndBattleGameTests.player(h, 16), last = EndBattleGameTests.player(h, 16);
        first.setPos(8.5, 66, .5);
        last.setPos(-8.5, 66, .5);
        last.getInventory().add(new ItemStack(Items.DIAMOND, 9));
        last.getInventory().add(new ItemStack(Items.COBBLESTONE, 64));
        last.getInventory().add(new ItemStack(com.jayptucker.heroesevolved.registry.ModItems.HIRO_SWORD_SHARDS.get()));
        last.getInventory().add(new ItemStack(com.jayptucker.heroesevolved.registry.ModItems.HAITIAN_NECKLACE.get()));
        last.getInventory().add(new ItemStack(com.jayptucker.heroesevolved.registry.ModItems.INHERITANCE_CORE.get()));
        // What the last of them is told as it takes them.
        var told = new java.util.ArrayList<com.jayptucker.heroesevolved.network.HeldPayload>();
        last.connection = new net.minecraft.server.network.ServerGamePacketListenerImpl(server, last.connection.getConnection(), last,
                net.minecraft.server.network.CommonListenerCookie.createInitial(last.getGameProfile(), false)) {
            @Override public void send(net.minecraft.network.protocol.Packet<?> packet) {
                if (packet instanceof net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket c
                        && c.payload() instanceof com.jayptucker.heroesevolved.network.HeldPayload held) told.add(held);
            }
        };
        BlackHole.open(end, at, List.of(first, last));
        Inrush.begin(List.of(first, last), net.minecraft.util.RandomSource.create(7));
        h.assertTrue(Inrush.in(first.getUUID()) && Inrush.in(last.getUUID()), "Both fight it instead of being drawn round its ring");
        // What it may tear out: everything but the one-of-a-kind and what was just won.
        for (int i = 0; i < 6; i++) Inrush.tear(last, end, at);
        h.assertTrue(last.getInventory().countItem(Items.DIAMOND) == 0 && last.getInventory().countItem(Items.COBBLESTONE) == 0,
                "It tears out what it can, gone for good");
        h.assertTrue(last.getInventory().countItem(com.jayptucker.heroesevolved.registry.ModItems.HIRO_SWORD_SHARDS.get()) == 1
                && last.getInventory().countItem(com.jayptucker.heroesevolved.registry.ModItems.HAITIAN_NECKLACE.get()) == 1
                && last.getInventory().countItem(com.jayptucker.heroesevolved.registry.ModItems.INHERITANCE_CORE.get()) == 1,
                "Never the hilt, the necklace or the core");
        int lastSwept = HoleGeometry.swept(1, 2) + HoleGeometry.SWEEP_TICKS;
        h.startSequence()
                .thenExecuteAfter(HoleGeometry.SWEEP_FROM - 4, () -> h.assertTrue(!BlackHole.held(first) && !BlackHole.held(last),
                        "Nobody is taken while they fight it"))
                .thenWaitUntil(() -> h.assertTrue(BlackHole.held(first), "Swept in"))
                .thenWaitUntil(() -> h.assertTrue(BlackHole.held(last), "The last of them too"))
                .thenExecute(() -> {
                    long since = end.getGameTime() - HoleData.get(server).drawnAt();
                    h.assertTrue(since <= lastSwept + 4, "By the end of its spread (" + since + " ticks, " + lastSwept + " at most)");
                    h.assertTrue(!Inrush.in(first.getUUID()) || BlackHole.held(first), "Held once it has them");
                    h.assertTrue(told.size() == 1 && told.getFirst().held() && told.getFirst().film() == 0,
                            "And told to see themselves adrift in space, from the start: " + told);
                })
                .thenExecute(() -> clean(h))
                .thenSucceed();
    }
}

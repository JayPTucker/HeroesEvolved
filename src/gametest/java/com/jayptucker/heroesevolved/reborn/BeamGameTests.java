package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.combat.PowerCombos;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.endgame.EndBattleGameTests;
import com.jayptucker.heroesevolved.events.AwakeningService;
import com.jayptucker.heroesevolved.flare.FlareGeometry;
import com.jayptucker.heroesevolved.flare.FlareSky;
import com.jayptucker.heroesevolved.flare.SolarFlare;
import com.jayptucker.heroesevolved.journal.Objectives;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.SleeperData;
import com.jayptucker.heroesevolved.newpower.Sleepers;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.newworld.NewWorldTestHelp;
import com.jayptucker.heroesevolved.newworld.NewWorldTestSupport;
import com.jayptucker.heroesevolved.radio.RadioVoice;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Role;
import com.jayptucker.heroesevolved.story.companion.PeterTestSupport;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.story.dialogue.DialogueTestSupport;
import com.jayptucker.heroesevolved.structure.Blueprint;
import com.jayptucker.heroesevolved.town.Barn;
import com.jayptucker.heroesevolved.town.FirstTown;
import com.jayptucker.heroesevolved.town.FirstTownTestSupport;
import com.jayptucker.heroesevolved.town.PictureHouse;
import com.jayptucker.heroesevolved.turning.Neighbour;
import com.jayptucker.heroesevolved.turning.TurningData;
import com.jayptucker.heroesevolved.village.Days;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

import static com.jayptucker.heroesevolved.reborn.BeamGeometry.*;


/** The quiet days and what ends them: what sleeps until it is its turn, the barn's night and its dawn, his calls, the tracker, and Aurora and Sunborn waking at his table. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class BeamGameTests {
    private static final List<String> NOT_YET = List.of("flare", "endborn", "noonday", "suresh", "relay log", "sunborn", "aurora", "redshift");

    /** Nothing wakes before the girders, the last two not before the tracker; and nobody is left without for ever. */
    @GameTest(template = "rewind_empty", batch = "reborn.beam.holding", timeoutTicks = 40)
    public static void whatSleepsWaitsForItsTurnAndNoLonger(GameTestHelper h) {
        long given = 5_000, first = Sleepers.dawn(given), day = Days.DAY;
        for (boolean pair : new boolean[] {false, true}) {
            h.assertTrue(Holding.holds(Beat.TOWN, pair, given + 10, given, -1), "Not on the first day");
            h.assertTrue(Holding.holds(Beat.TOUR, pair, first + 10, given, -1), "nor at the first dawn, on her tour");
            h.assertTrue(!Holding.holds(Beat.TOWN, pair, first + 12 * day, given, -1), "Nobody waits for ever for a story that isn't going on");
            for (long fell : new long[] {-1, given}) h.assertTrue(!Holding.holds(Beat.TOWN, pair, given + 10, SleeperData.Sleeper.NEVER, fell), "What the console put in them wakes as it always did, the girders down or not");
            for (Beat b : Beat.values()) if (b.from(Beat.TRACKER)) h.assertTrue(!Holding.holds(b, pair, given, given, given), "After the tracker nothing is held: " + b);
        }
        h.assertTrue(!Holding.holds(Beat.TOWN, false, first + 2 * day + 1, given, -1) && Holding.holds(Beat.TOWN, true, first + 2 * day + 1, given, -1), "Three nights for any of them; longer for the two");
        long fell = first + 40 * day;
        h.assertTrue(!Holding.holds(Beat.BARN, false, given, given, fell), "After the girders only the two are held");
        h.assertTrue(Holding.holds(Beat.LOW, true, fell + 5 * day, given, fell) && !Holding.holds(Beat.CALL, true, fell + 11 * day, given, fell), "and they for ten nights from the girders, however late those fell");
        h.assertTrue(Holding.pair("aurora") && Holding.pair("sunborn") && !Holding.pair("redshift") && !Holding.pair("shade"), "Which two");
        h.succeed();
    }

    /** The drawing and the numbers agree: hands over the table, a way out through the hole and nowhere else, nobody in it, and a clock where one hangs. */
    @GameTest(template = "rewind_empty", batch = "reborn.beam.geometry", timeoutTicks = 40)
    public static void itGoesThroughTheWallAndNobodyElse(GameTestHelper h) {
        Blueprint lab = Blueprint.load("town/landmarks/lab"), hole = Blueprint.load("town/landmarks/lab_hole");
        java.util.Map<BlockPos, net.minecraft.world.level.block.state.BlockState> cells = new java.util.HashMap<>();
        lab.cells().forEach(c -> cells.put(c.offset().immutable(), c.state()));
        java.util.function.Predicate<Vec3> empty = at -> {
            var s = cells.get(BlockPos.containing(at));
            if (s == null || s.isAir()) return true;
            var shape = s.getCollisionShape(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
            // (A carpet is under a foot, not in its way.)
            return shape.isEmpty() || shape.max(net.minecraft.core.Direction.Axis.Y) <= at.y - Math.floor(at.y);
        };
        h.assertTrue(!empty.test(TRACKER.add(0, -.6, 0)) || !empty.test(TRACKER.add(0, -.2, 0)), "The tracker lies on the table");
        h.assertTrue(LEFT.distanceTo(RIGHT) > .9 && LEFT.distanceTo(HANDS.multiply(1, 0, 1).add(0, LEFT.y, 0)) < 1.3, "Two of them, side by side, in reach of it");
        List<Vec3> stand = new ArrayList<>(List.of(LEFT, RIGHT, HIS, PETER));
        for (int i = 0; i < 6; i++) stand.add(watcher(i));
        for (int i = 0; i < stand.size(); i++) {
            Vec3 at = stand.get(i);
            for (double up = .1; up < 1.8; up += .5) h.assertTrue(empty.test(at.add(0, up, 0)), "Room to stand at " + at + ", " + up + " up: " + cells.get(BlockPos.containing(at.add(0, up, 0))));
            for (int j = 0; j < i; j++) h.assertTrue(at.distanceTo(stand.get(j)) > .75, "Nobody stands in anybody: " + i + " and " + j);
            if (i > 1 && i != 2) h.assertTrue(!hits(at, 1.8), "nor in its way: " + i + " at " + at);
        }
        h.assertTrue(hits(HIS, 1.8) && !hits(HIS, 1.1), "It goes over him because he ducks");
        // From their hands to the wall only air; the wall itself; then out through what the hole leaves open.
        java.util.Set<BlockPos> gone = new java.util.HashSet<>(cells.keySet());
        java.util.Map<BlockPos, net.minecraft.world.level.block.state.BlockState> after = new java.util.HashMap<>(cells);
        int[] from = {4, 1, 30};
        hole.cells().forEach(c -> after.put(c.offset().offset(from[0], from[1], from[2]), c.state()));
        boolean through = false;
        for (double d = .4; d < 14; d += .1) {
            Vec3 at = along(d);
            BlockPos cell = BlockPos.containing(at);
            var was = cells.get(cell); var is = after.get(cell);
            if (was != null && !was.getCollisionShape(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty()) {
                through = true;
                h.assertTrue(cell.getZ() >= 30 && (is == null || is.isAir()), "Only his wall is in its way, and it is gone after: " + was + " at " + cell);
            }
        }
        h.assertTrue(through, "There is a wall to go through");
        for (int t = 1; t < END; t++) h.assertTrue(t > OFF - RebornMotion.STARTS || RebornMotion.shakes(t) >= RebornMotion.shakes(t - 1) - 1e-3, "It only gets worse until it goes: " + t);
        h.succeed();
    }

    /** One beep every three and a half seconds as far off as it hears the bag, and nearly three a second on top of it. */
    @GameTest(template = "rewind_empty", batch = "reborn.beam.tracker", timeoutTicks = 40)
    public static void itBeepsQuickerTheNearerItIs(GameTestHelper h) {
        h.assertTrue(TrackerItem.every(0) == TrackerItem.QUICK && TrackerItem.every(5_000) == TrackerItem.SLOW, "From one end to the other");
        for (int far = 1; far < 2_000; far++) h.assertTrue(TrackerItem.every(far) >= TrackerItem.every(far - 1), "Never quicker for being farther: " + far);
        h.assertTrue(TrackerItem.every(100) < TrackerItem.every(400) - 8, "and it can be heard: " + TrackerItem.every(100) + ", " + TrackerItem.every(400));
        h.succeed();
    }

    /** In a world whose Peter never came through, nothing sends anybody to him, and nobody names him. */
    @GameTest(template = "rewind_empty", batch = "reborn.beam.alone", timeoutTicks = 1200)
    public static void nobodyIsSentToAPeterWhoIsNotThere(GameTestHelper h) {
        for (boolean fell : new boolean[] {false, true}) try (Told s = new Told(h, fell)) {
            NewWorldTestHelp.land(s.left, s.town.plan.bell().offset(500, 0, 0));
            h.assertTrue(OldPeter.here(s.server) == fell, "Whether he is in this world");
            boolean named = false;
            // (Chapter Two is Peter's to begin: without him it doesn't.)
            for (Beat beat = Beat.GIRDERS; beat.before(Beat.SMOKE); beat = beat.step(1)) {
                s.data.beat = beat;
                String lead = String.valueOf(Reborn.lead(s.left)), track = String.valueOf(Reborn.track(s.left).line());
                named |= (lead + track).contains("Peter");
                h.assertTrue(fell || !(lead + track).contains("Pete"), beat + ": " + lead + " / " + track);
            }
            h.assertTrue(named == fell, "With him there they are");
            s.data.beat = Beat.DONE;
            h.assertTrue(String.valueOf(Smoke.holds(s.server)).contains("never came") != fell, "and the next chapter waits for him: " + Smoke.holds(s.server));
        }
        for (String l : List.of(RadioCalls.ALONE, RadioCalls.HELP)) h.assertTrue(!l.contains("Pete"), l);
        EndBattleGameTests.clean(h);
        h.succeed();
    }

    /** The calendar of the quiet days: his shop opens on the second morning, and the call comes on the fourth, if they are all there to hear it. */
    @GameTest(template = "rewind_empty", batch = "reborn.beam.radio", timeoutTicks = 1200)
    public static void hisCallComesOnTheFourthMorning(GameTestHelper h) {
        try (Told s = new Told(h, true); var woken = new com.jayptucker.heroesevolved.newpower.WokenTestSupport(h.getLevel().getServer())) {
            MinecraftServer server = s.server;
            RebornData data = s.data;
            for (ServerPlayer p : s.both()) { NewWorldTestHelp.land(p, s.town.plan.bell().offset(500, 0, 0)); if (!s.world.players().contains(p)) s.world.addNewPlayer(p); }
            server.overworld().setDayTime(40 * Days.DAY + 12_600);
            com.jayptucker.heroesevolved.nights.Nights.first(server, false);
            data.beat = Beat.LOW;
            Girders.fell(server, 0);
            h.assertTrue(RadioCalls.day(server) == 0, "That night");
            // Peter is hardly out of the door, and Guynorman tries his radio: nobody else comes until that has been heard.
            data.since = server.overworld().getDayTime();
            h.assertTrue(RadioCalls.holdsTheNight(server), "The first of the night is theirs");
            server.overworld().setDayTime(data.since + 1_000);
            h.assertTrue(!RadioCalls.holdsTheNight(server), "and then it isn't");
            server.overworld().setDayTime(data.since);
            // The Endborn's first visit: the night of the first awakening, once they are at the barn; and with none, the next.
            h.assertTrue(!com.jayptucker.heroesevolved.nights.NightsTestSupport.due(s.world), "Nothing has woken in anybody: not tonight");
            s.day(server, 1, 12_600);
            h.assertTrue(com.jayptucker.heroesevolved.nights.NightsTestSupport.due(s.world), "but tomorrow all the same");
            s.day(server, 0, 12_600);
            woken.wake();
            h.assertTrue(com.jayptucker.heroesevolved.nights.NightsTestSupport.due(s.world), "One of them has woken: tonight");
            data.beat = Beat.BARN;
            h.assertTrue(!com.jayptucker.heroesevolved.nights.NightsTestSupport.due(s.world), "and never before Peter has been to the barn");
            data.beat = Beat.LOW;
            s.day(server, 1, 3_000);
            RadioCalls.look(server);
            h.assertTrue(RadioCalls.day(server) == 1 && Reborn.at(server, Beat.LOW), "The next day they keep out of sight");
            s.day(server, 2, 300);
            RadioCalls.look(server);
            h.assertTrue(Reborn.at(server, Beat.LOW), "It isn't morning yet");
            s.day(server, 2, 2_000);
            RadioCalls.look(server);
            h.assertTrue(Reborn.at(server, Beat.SHOP), "The second morning it has blown over: " + Reborn.beat(server));
            // The Endborn came last night: Peter hears of it, and the call is where it always was.
            com.jayptucker.heroesevolved.nights.Nights.first(server, false);
            h.assertTrue(RadioCalls.calls(server) == RadioCalls.CALLS + RadioCalls.PATIENCE, "Rained off every night, the call waits a while and no longer");
            com.jayptucker.heroesevolved.nights.Nights.first(server, true);
            h.assertTrue(RadioCalls.calls(server) == RadioCalls.CALLS, "They came on the second night: the fourth morning, " + RadioCalls.calls(server));
            Reborn.visited(server);
            h.assertTrue(Reborn.at(server, Beat.VISITED) && Reborn.lead(s.left).contains("Peter"), "There is something to tell him");
            data.flag(Reborn.TOLD_PETER, true);
            h.assertTrue(Reborn.lead(s.left).contains("Peter has gone up to the lab"), "and once he knows, he is at the lab");
            // The world was shut in the middle of that night, and nobody ever told the story that it was over.
            Reborn.set(server, Beat.SHOP);
            data.flag(Reborn.VISITED, false);
            RadioCalls.look(server);
            h.assertTrue(Reborn.at(server, Beat.VISITED) && data.flag(Reborn.VISITED), "The morning after, it is behind them all the same: " + Reborn.beat(server));
            s.day(server, 4, 2_000);
            RadioCalls.look(server);
            h.assertTrue(Reborn.at(server, Beat.VISITED), "On the fourth he waits while somebody has never been to the town: " + Reborn.missing(server));
            for (ServerPlayer p : s.both()) s.town.arrive(p.getUUID());
            RadioCalls.look(server);
            h.assertTrue(Reborn.at(server, Beat.CALL), "and once they are all there he calls: " + Reborn.beat(server) + ", " + Reborn.missing(server));
            h.assertTrue(!TrackerItem.lost(s.left), "Nobody has lost what nobody was given");
            Reborn.go(server, Beat.TRACKER);
            h.assertTrue(TrackerItem.lost(s.left), "With the tracker gone he has another");
            TrackerItem.give(s.left);
            h.assertTrue(TrackerItem.has(s.left) && !TrackerItem.lost(s.left), "and one is enough");
        } finally { EndBattleGameTests.clean(h); }
        h.succeed();
    }

    /** A main quest doesn't begin without the people it takes, and says so; an admin can give the power to somebody else, or let them past. */
    @GameTest(template = "rewind_empty", batch = "reborn.beam.team", timeoutTicks = 400)
    public static void aQuestWaitsForItsTeam(GameTestHelper h) {
        try (Told s = new Told(h, true)) {
            for (ServerPlayer p : s.both()) s.into(p, s.town.plan.bell());
            Reborn.set(s.server, Beat.CALL);
            h.assertTrue(Team.lacks(s.both(), Team.Quest.TABLE).isEmpty() && Team.may(s.server, s.both(), Team.Quest.TABLE), "Both of them, asleep in two of them, are a team");
            h.assertTrue(Team.missing(s.server).isEmpty() && !Reborn.lead(s.left).contains("team of Evolved"), "Nothing holds it up: " + Reborn.lead(s.left));
            h.assertTrue(Team.lacks(s.both(), Team.Quest.GIRDERS).equals(List.of(NewPowers.REDSHIFT)), "Nobody has Redshift");
            // Sunborn is gone, and nobody stands in for it.
            s.right.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty());
            h.assertTrue(!Team.may(s.server, s.both(), Team.Quest.TABLE), "One of the two isn't enough");
            h.assertTrue(EndBattleGameTests.heard(s.left, "team of Evolved people") > 0 && EndBattleGameTests.heard(s.left, "Sunborn") == 0, "It says why, and names nothing nobody knows of yet");
            h.assertTrue(Team.missing(s.server).equals(List.of(NewPowers.SUNBORN)) && Reborn.lead(s.left).contains("team of Evolved people") && RebornAdmin.status(s.server).contains("HELD UP: nobody here has Sunborn"),
                    "The tracker and the console say what holds it up: " + RebornAdmin.status(s.server));
            // Two of them are enough, whoever else came down with them and isn't on.
            RebornData.get(s.server).cast.put(java.util.UUID.randomUUID(), "Away");
            net.minecraft.server.level.ServerLevel world = NewWorld.world(s.server);
            Vec3 table = KitchenTable.at(world, "table_middle", 0).subtract(0, 1, 0);
            for (ServerPlayer p : s.both()) p.setPos(table);
            h.assertTrue(!Gathering.here(world, "test", Team.Quest.TABLE, table, 6, List.of(), net.minecraft.network.chat.Component.literal("G"), 0, "Come?"), "One of the two is there, and it isn't enough");
            PlayerAbilityService.assignShared(s.right, NewPowers.SUNBORN);
            h.assertTrue(Team.lacks(s.both(), Team.Quest.TABLE).isEmpty() && Gathering.here(world, "test", Team.Quest.TABLE, table, 6, List.of(), net.minecraft.network.chat.Component.literal("G"), 0, "Come?"),
                    "Both are there, and nobody waits for who is away: " + s.left.position() + s.right.position() + table);
            h.assertTrue(!Gathering.here(world, "test", table, 6, List.of(), net.minecraft.network.chat.Component.literal("G"), 0, "Come?"), "A scene that takes no powers still waits for everyone");
            s.right.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty());
            int past = RebornAdmin.ANYONE;
            h.assertTrue(RebornAdmin.start(s.server, null, past).contains("go on without") && Team.may(s.server, List.of(s.left), Team.Quest.TABLE) && Team.missing(s.server).isEmpty(), "Unless an admin lets them past");
            h.assertTrue(RebornAdmin.start(s.server, null, past).contains("need the people") && !Team.may(s.server, s.both(), Team.Quest.TABLE), "and no longer");
        } finally { EndBattleGameTests.clean(h); }
        h.succeed();
    }

    /** Every line of the barn, the calls and the tracker fits the box, and names nothing nobody has a name for yet. */
    @GameTest(template = "rewind_empty", batch = "reborn.beam.words", timeoutTicks = 200)
    public static void whatIsSaidInTheQuietDays(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer p = EndBattleGameTests.player(h, 12);
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty());
        StoryActorEntity guy = StoryActorEntity.spawn(level, Role.GUYNORMAN, Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(1, 2, 2))), 0, "reborn_test"),
                peter = StoryActorEntity.spawn(level, Role.PETER_OLD, Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(5, 2, 2))), 0, "reborn_test");
        try {
            List<List<String>> all = new ArrayList<>();
            for (boolean ran : new boolean[] {true, false}) for (boolean more : new boolean[] {true, false}) all.add(DialogueTestSupport.lines(BarnNight.script(NewWorld.world(level.getServer()), null, peter, p, ran, more, false)));
            for (boolean ran : new boolean[] {true, false}) {
                List<String> told = DialogueTestSupport.lines(BarnNight.script(NewWorld.world(level.getServer()), null, peter, p, ran, true, true));
                h.assertTrue(told.stream().noneMatch(l -> l.contains("none of you had any")), "He was told that some of them had something: " + told);
                all.add(told);
            }
            for (boolean came : new boolean[] {false, true}) {
                List<String> dawn = DialogueTestSupport.lines(BarnNight.dawnScript(peter, p, came));
                h.assertTrue(dawn.stream().anyMatch(l -> l.contains("Is anybody hurt")) == came, "He asks after the night only if there was one: " + dawn);
                all.add(dawn);
            }
            List<String> place = DialogueTestSupport.lines(BarnNight.placeScript(peter, p));
            h.assertTrue(place.stream().anyMatch(l -> l.contains("This is my place")) && place.stream().anyMatch(l -> l.contains("lay low")), "He tells them whose barn it is, and to lay low: " + place);
            all.add(place);
            all.add(DialogueTestSupport.lines(TrackerScene.before(NewWorld.world(level.getServer()), guy, p)));
            all.add(DialogueTestSupport.lines(TrackerScene.afterScript(NewWorld.world(level.getServer()), guy, p)));
            all.add(RadioCalls.QUIET_DAYS);
            all.add(List.of(RadioCalls.TEST, RadioCalls.ALONE, RadioCalls.HELP));
            all.add(RadioCalls.STILL);
            for (List<String> said : all) {
                h.assertTrue(said.size() >= 2, "Something is said: " + said);
                for (String l : said) {
                    String low = l.toLowerCase(java.util.Locale.ROOT);
                    h.assertTrue(!l.isBlank() && !l.contains("heroesevolved.") && !l.contains("%") && l.length() <= 330, "(" + l.length() + ") " + l);
                    for (String no : NOT_YET) h.assertTrue(!low.contains(no), "Nobody knows of " + no + ": " + l);
                }
            }
            h.assertTrue(all.get(0).stream().anyMatch(l -> l.contains("one or two at a time")) && all.get(1).stream().noneMatch(l -> l.contains("one or two at a time")), "Alone, nobody is told not to come all at once");
        } finally {
            guy.discard();
            peter.discard();
            EndBattleGameTests.clean(h);
        }
        h.succeed();
    }

    /** At the barn: dark, he comes, they have a lamp and a key and he goes; at first light he is back, and sees what is under their skin. */
    @GameTest(template = "rewind_empty", batch = "reborn.beam.barn", timeoutTicks = 12000)
    public static void heComesToTheBarnAtNightAndAtDawn(GameTestHelper h) {
        Told s = new Told(h, true);
        Barn.Spot barn = FirstTown.barn(s.world);
        try {
            h.assertTrue(barn != null, "There is a barn");
            h.assertTrue(!com.jayptucker.heroesevolved.nights.Nights.sheltered(s.world, barn.door()) && com.jayptucker.heroesevolved.nights.Nights.sheltered(s.world, Reborn.place(s.world, Beat.Spot.SHOP)),
                    "The town's lamps keep the Endborn off, and the barn is past the last of them");
            s.hold(barn.door(), 3);
            s.barn();
            Vec3 in = BarnNight.middle(barn);
            // (The day first: what is put in them counts its mornings from it.)
            s.server.overworld().setDayTime(30 * Days.DAY + 12_600);
            for (ServerPlayer p : s.both()) s.into(p, BlockPos.containing(in));
            Reborn.set(s.server, Beat.BARN);
        } catch (RuntimeException | Error broken) { s.close(); EndBattleGameTests.clean(h); throw broken; }
        s.play(h, List.of(
                () -> { h.assertTrue(!BarnNight.due(s.server), "Not before dark"); s.server.overworld().setDayTime(30 * Days.DAY + BarnNight.DARK + 100); return true; },
                // Everybody is gone in the middle of what he says: it hasn't been said, and he comes again.
                () -> {
                    if (Dialogue.of(s.left) == null) { s.keep(BarnNight.middle(barn)); return false; }
                    for (ServerPlayer p : s.both()) p.moveTo(barn.lamp().getX(), barn.lamp().getY() + 1, barn.lamp().getZ());
                    return true;
                },
                () -> !BarnNight.playing() || OldPeter.actor() == null,
                () -> {
                    h.assertTrue(Reborn.at(s.server, Beat.BARN), "Nobody heard him: " + Reborn.beat(s.server));
                    for (BlockPos at : FirstTown.marked(s.world, "barn_lamp")) h.assertTrue(s.world.getBlockState(at).isAir(), "so his lamp isn't on the table: " + s.world.getBlockState(at));
                    return true;
                },
                // And told something else by the console while he talks, the story stays where it was put.
                () -> { if (Dialogue.of(s.left) == null) { s.keep(BarnNight.middle(barn)); return false; } RebornAdmin.to(s.server, Beat.PATCHED); return true; },
                s.wait(8),
                () -> {
                    h.assertTrue(Reborn.at(s.server, Beat.PATCHED) && Dialogue.of(s.left) == null && Dialogue.of(s.right) == null && !BarnNight.playing(), "It is where the console put it: " + Reborn.beat(s.server));
                    Reborn.set(s.server, Beat.BARN);
                    return true;
                },
                () -> { s.keep(BarnNight.middle(barn)); return Reborn.at(s.server, Beat.LOW); },
                () -> {
                    for (BlockPos at : FirstTown.marked(s.world, "barn_lamp")) h.assertTrue(s.world.getBlockState(at).is(Blocks.LANTERN), "His lamp stays on the table: " + s.world.getBlockState(at));
                    for (ServerPlayer p : s.both()) h.assertTrue(p.getInventory().countItem(Items.TRIPWIRE_HOOK) == 1, "A key each");
                    h.assertTrue(AwakeningService.dormantPower(s.left) != null && AwakeningService.dormantPower(s.right) != null, "Nothing has woken in either of them");
                    return true;
                },
                () -> OldPeter.actor() == null && !BarnNight.playing(),
                // Somebody whose game went as he gave them out finds theirs in the barn, and only the one.
                () -> {
                    s.right.getInventory().clearOrCountMatchingItems(x -> x.is(Items.TRIPWIRE_HOOK), -1, s.right.inventoryMenu.getCraftSlots());
                    RebornData.get(s.server).unflag("key:" + s.right.getUUID());
                    return true;
                },
                () -> { s.keep(BarnNight.middle(barn)); return s.right.getInventory().countItem(Items.TRIPWIRE_HOOK) > 0; },
                s.wait(25),
                () -> { for (ServerPlayer p : s.both()) h.assertTrue(p.getInventory().countItem(Items.TRIPWIRE_HOOK) == 1, "One key each, and no more"); return true; },
                () -> { s.server.overworld().setDayTime(31 * Days.DAY + 100); return true; },
                () -> s.left.getInventory().countItem(Items.BREAD) > 0,
                () -> Dialogue.of(s.left) == null && Dialogue.of(s.right) == null && !BarnNight.playing(),
                () -> {
                    h.assertTrue(Reborn.at(s.server, Beat.LOW) && s.left.getInventory().countItem(Items.BREAD) == 2, "Bread, once, and the story is where it was: " + Reborn.beat(s.server));
                    h.assertTrue(AwakeningService.dormantPower(s.left) != null, "It only stirred");
                    h.assertTrue(!BarnNight.dawn(s.server), "He has been this morning");
                    RebornAdmin.to(s.server, Beat.LOW);
                    h.assertTrue(BarnNight.dawn(s.server), "And comes again if the console puts them back to it");
                    return true;
                }));
    }

    /** At the kitchen table: however long they take over it he doesn't give up on them, and if nobody is left to hear it, it hasn't happened. */
    @GameTest(template = "rewind_empty", batch = "reborn.beam.kitchen", timeoutTicks = 12000)
    public static void nobodyHasSatAtHisTableUntilItIsSaid(GameTestHelper h) {
        Told s = new Told(h, true);
        PictureHouse.Spot lab = TrackerScene.lab(s.world);
        List<BlockPos> chairs = FirstTown.marked(s.world, "table_player");
        try {
            s.hold(lab.cell(7, 0, 20), 3);
            for (int i = 0; i < 2; i++) s.into(s.both().get(i), chairs.get(i));
            s.server.overworld().setDayTime(30 * Days.DAY + 3_000);
            s.data.beat = Beat.TOWN;
        } catch (RuntimeException | Error broken) { s.close(); EndBattleGameTests.clean(h); throw broken; }
        Dialogue.Talk[] first = new Dialogue.Talk[1];
        s.play(h, List.of(
                () -> Neighbour.guynorman() != null,
                () -> { KitchenTable.call(s.server); return KitchenTable.playing(); },
                () -> (first[0] = Dialogue.of(s.left)) != null,
                () -> { KitchenTable.called -= 20 * 60 * 9; return true; },
                s.wait(12),
                () -> {
                    h.assertTrue(Dialogue.of(s.left) == first[0] && KitchenTable.playing(), "Nine minutes at the table, and he is still talking to them");
                    for (ServerPlayer p : s.both()) p.moveTo(lab.at(7, 1, 90).x, p.getY(), lab.at(7, 1, 90).z);
                    return true;
                },
                () -> !KitchenTable.playing(),
                () -> {
                    h.assertTrue(Reborn.at(s.server, Beat.TOWN) && !s.data.did(Deed.TABLE, s.left.getUUID()), "Nobody heard it: " + Reborn.beat(s.server));
                    for (int i = 0; i < 2; i++) { Vec3 at = Vec3.atBottomCenterOf(chairs.get(i)); s.both().get(i).moveTo(at.x, at.y, at.z); }
                    KitchenTable.call(s.server);
                    return true;
                },
                () -> Reborn.at(s.server, Beat.PATCHED),
                () -> { h.assertTrue(s.data.did(Deed.TABLE, s.left.getUUID()) && !KitchenTable.playing(), "Told again, it is told"); return true; }));
    }

    /** One scene's question is taken back when another begins to ask, and a yes to the first brings nobody to the second. */
    @GameTest(template = "rewind_empty", batch = "reborn.beam.asked", timeoutTicks = 1200)
    public static void aYesIsForTheSceneThatAsked(GameTestHelper h) {
        try (Told s = new Told(h, true)) {
            BlockPos bell = s.town.plan.bell();
            Vec3 at = Vec3.atBottomCenterOf(bell.offset(300, 0, 0));
            NewWorldTestHelp.land(s.left, BlockPos.containing(at));
            NewWorldTestHelp.land(s.right, bell.offset(600, 0, 0));
            for (ServerPlayer p : s.both()) if (!s.world.players().contains(p)) s.world.addNewPlayer(p);
            s.left.setPos(at);
            Vec3 far = s.right.position();
            java.util.function.Function<String, Boolean> ask = id -> Gathering.here(s.world, id, at, 9, List.of(BlockPos.containing(at)), net.minecraft.network.chat.Component.literal("Somebody"), 100, "Are you coming?");
            h.assertTrue(!ask.apply("one"), "One of them is far off");
            Dialogue.Talk first = Dialogue.of(s.right);
            h.assertTrue(first != null && Dialogue.of(s.left) == null, "and is asked");
            h.assertTrue(!ask.apply("two") && first.over() && Dialogue.of(s.right) != null && Dialogue.of(s.right) != first, "The next scene asks for itself, and the first question is gone");
            Dialogue.choose(s.right, 0);
            h.assertTrue(!ask.apply("three") && s.right.position().distanceTo(far) < 1, "Yes to one isn't yes to another: " + s.right.position());
            Dialogue.choose(s.right, 0);
            ask.apply("three");
            h.assertTrue(s.right.position().distanceTo(at) < 2 && ask.apply("three"), "Yes to this one is: " + s.right.position());
            Gathering.stop();
        } finally { EndBattleGameTests.clean(h); }
        h.succeed();
    }

    /** Whoever won't come yet is left alone for a good while, however often they look in; Guynorman's radio keeps to the same pace. */
    @GameTest(template = "rewind_empty", batch = "reborn.beam.pace", timeoutTicks = 1200)
    public static void nobodyIsCalledAgainAndAgain(GameTestHelper h) {
        var minutes = com.jayptucker.heroesevolved.config.HeroesEvolvedConfig.COMMON.newWorldStoryCallMinutes;
        int usual = minutes.get();
        try (Told s = new Told(h, true)) {
            h.assertTrue(usual == 10, "Ten minutes, unless the server says otherwise: " + usual);
            BlockPos bell = s.town.plan.bell();
            Vec3 at = Vec3.atBottomCenterOf(bell.offset(300, 0, 0)), far = Vec3.atBottomCenterOf(bell.offset(600, 0, 0));
            NewWorldTestHelp.land(s.left, BlockPos.containing(at));
            NewWorldTestHelp.land(s.right, BlockPos.containing(far));
            for (ServerPlayer p : s.both()) if (!s.world.players().contains(p)) s.world.addNewPlayer(p);
            s.left.setPos(at);
            java.util.UUID who = s.right.getUUID();
            // Whether they are being asked, once the scene has looked for them so many minutes after the last time.
            java.util.function.BiFunction<String, Integer, Boolean> asks = (id, later) -> {
                Gathering.ASKED.computeIfPresent(who, (k, v) -> v - later * 60L * 20);
                h.assertTrue(!Gathering.here(s.world, id, at, 9, List.of(BlockPos.containing(at)), net.minecraft.network.chat.Component.literal("Peter"), 88, "Will you be there?"), "It waits for them");
                return Dialogue.of(s.right) != null;
            };
            Gathering.stop();
            h.assertTrue(asks.apply("one", 0), "They are asked at once");
            Dialogue.choose(s.right, 1);
            h.assertTrue(!asks.apply("one", 0) && !asks.apply("one", 9), "Not yet: nine minutes later he has let them be");
            // They look in on the others, and are off again.
            s.right.setPos(at);
            Gathering.here(s.world, "one", at, 9, List.of(BlockPos.containing(at)), net.minecraft.network.chat.Component.literal("Peter"), 88, "Will you be there?");
            s.right.setPos(far);
            h.assertTrue(!asks.apply("one", 0), "Having been there and gone is no reason to call");
            h.assertTrue(asks.apply("one", 1), "After ten he asks once more");
            Dialogue.choose(s.right, 0);
            // They said yes, and were gone before anybody could bring them.
            float health = s.right.getHealth();
            s.right.setHealth(0);
            h.assertTrue(!asks.apply("one", 0), "Nobody asks the dead");
            s.right.setHealth(health);
            h.assertTrue(asks.apply("one", 0), "A yes that came to nothing is asked again at once");
            Dialogue.choose(s.right, 1);
            h.assertTrue(asks.apply("two", 0), "Another scene is another question");
            Dialogue.choose(s.right, 1);
            minutes.set(0);
            h.assertTrue(!asks.apply("two", 600), "Told to ask only once, they ask only once");
            minutes.set(usual);
            Gathering.stop();
            // And Guynorman, over his radio.
            RadioCalls.again();
            java.util.function.Function<Integer, Integer> calls = minute -> { RadioCalls.help(List.of(s.right), minute * 60L * 20); return RadioCalls.CALLED.get(who).times(); };
            h.assertTrue(calls.apply(0) == 1 && calls.apply(1) == 1 && calls.apply(9) == 1, "He calls once, and waits");
            h.assertTrue(calls.apply(10) == 2 && calls.apply(19) == 2 && calls.apply(20) == 3, "and calls again every ten minutes");
            RadioCalls.again();
        } finally { minutes.set(usual); EndBattleGameTests.clean(h); }
        h.succeed();
    }

    /** Guynorman's radio is quiet in a pack until somebody calls: the struck sun puts no static on it. */
    @GameTest(template = "rewind_empty", batch = "reborn.beam.quiet", timeoutTicks = 1200)
    public static void hisRadioIsQuietUntilSomebodyCalls(GameTestHelper h) {
        try (Told s = new Told(h, true)) {
            NewWorldTestHelp.land(s.right, s.town.plan.bell().offset(600, 0, 0));
            h.assertTrue(FlareSky.sunlit(s.right.level().dimension()), "Under the new sun");
            if (!Radios.one().isEmpty()) {
                Radios.give(s.right);
                int before = RadioVoice.onAir();
                long now = s.world.getGameTime();
                for (int i = 0; i < 3; i++) SolarFlare.step(s.right, now + i * (FlareGeometry.STATIC_MAX + 1L), 0, 0);
                h.assertTrue(RadioVoice.tunedTo(s.right) != null, "It is tuned to him");
                h.assertTrue(RadioVoice.onAir() == before, "Nothing goes out over it: " + (RadioVoice.onAir() - before));
            }
        } finally { EndBattleGameTests.clean(h); }
        h.succeed();
    }

    /** What is called off in the street under the picture house is put back, and the ground held for the run is let go. */
    @GameTest(template = "rewind_empty", batch = "reborn.beam.calledoff", timeoutTicks = 12000)
    public static void whatIsCalledOffInTheStreetIsPutBack(GameTestHelper h) {
        Told s = new Told(h, true);
        PictureHouse.Spot spot = PictureHouse.spot(s.world);
        Vec3 under = spot.at(GirdersGeometry.mark(1).x, GirdersGeometry.mark(1).y, GirdersGeometry.mark(1).z);
        BlockPos load = spot.cell(8, 9, 1);
        com.jayptucker.heroesevolved.cutscene.CutsceneSettings.set(com.jayptucker.heroesevolved.cutscene.Cutscene.GIRDERS, false);
        Runnable[] barn = {() -> {}};
        s.after = () -> { com.jayptucker.heroesevolved.cutscene.CutsceneSettings.set(com.jayptucker.heroesevolved.cutscene.Cutscene.GIRDERS, true); barn[0].run(); Girders.stop(); };
        try {
            s.hold(spot.cell(8, 0, 8), 4);
            for (ServerPlayer p : s.both()) s.into(p, BlockPos.containing(under));
            s.server.overworld().setDayTime(30 * Days.DAY + 3_000);
        } catch (RuntimeException | Error broken) { s.close(); EndBattleGameTests.clean(h); throw broken; }
        BooleanSupplier begins = () -> {
            for (Tour.Stop stop : Tour.Stop.values()) Tour.done(s.server, stop);
            Tour.rest(s.server);
            for (ServerPlayer p : s.both()) p.moveTo(under.x, under.y, under.z);
            Lily.lend(StoryActorEntity.spawn(s.world, Role.LILY, spot.at(GirdersGeometry.STARTS.x, GirdersGeometry.STARTS.y, GirdersGeometry.STARTS.z), 0, "reborn_test"));
            // (A world that was shut between the rope and the iron.)
            PictureHouse.hang(s.world, false);
            h.assertTrue(s.world.getBlockState(load).isAir(), "Nothing hangs there");
            Girders.begin(s.world);
            h.assertTrue(!s.world.getBlockState(load).isAir(), "It hangs there again before they are under it");
            String said = Girders.skip(s.server);
            h.assertTrue(PictureHouse.fallen(s.world) && Dialogue.of(s.left) != null && com.jayptucker.heroesevolved.village.VillageTickets.held("reborn:leaving:way"), "It is down, they are talking, and the way out is there: " + said);
            return true;
        };
        s.play(h, List.of(
                () -> PictureHouse.up(s.world),
                () -> { Reborn.set(s.server, Beat.TOUR); return begins.getAsBoolean(); },
                () -> { RebornAdmin.to(s.server, Beat.TOUR); return true; },
                s.wait(8),
                () -> {
                    h.assertTrue(Reborn.at(s.server, Beat.TOUR) && s.data.stop == 0 && !Leaving.playing() && Dialogue.of(s.left) == null, "The console breaks it off, and nobody runs: " + Reborn.beat(s.server) + ", " + s.data.stop);
                    h.assertTrue(!PictureHouse.fallen(s.world) && !s.world.getBlockState(load).isAir() && !com.jayptucker.heroesevolved.village.VillageTickets.held("reborn:leaving:way"), "The load hangs there, and nothing is held loaded");
                    return begins.getAsBoolean();
                },
                // Everybody is gone in the middle of it.
                () -> { for (ServerPlayer p : s.both()) p.moveTo(under.x + 60, under.y, under.z); return true; },
                () -> !Girders.playing(),
                () -> {
                    h.assertTrue(Reborn.at(s.server, Beat.GIRDERS) && !Leaving.playing() && !com.jayptucker.heroesevolved.village.VillageTickets.held("reborn:leaving:way"), "They have only to get to the barn, and the ground is let go");
                    // The story moved back by somebody who isn't near: the street follows as soon as it can.
                    s.data.beat = Beat.PATCHED;
                    return true;
                },
                () -> !PictureHouse.fallen(s.world),
                () -> {
                    h.assertTrue(!s.world.getBlockState(load).isAir(), "Hung again");
                    for (BlockPos left : List.of(new BlockPos(3, 2, 2), new BlockPos(13, 2, 2), new BlockPos(6, 1, 1), new BlockPos(6, 2, 1), new BlockPos(3, 1, 2)))
                        h.assertTrue(s.world.getBlockState(spot.cell(left.getX(), left.getY(), left.getZ())).isAir(), "Nothing of it is left in the street at " + left + ": " + s.world.getBlockState(spot.cell(left.getX(), left.getY(), left.getZ())));
                    barn[0] = s.town.barnless(); s.data.beat = Beat.GIRDERS;
                    return true;
                },
                // A town whose land had no room for the barn, and nobody ran.
                () -> Reborn.at(s.server, Beat.SHOP)));
    }

    /** At his table: broken off before it goes off, nothing has happened; then it does, in both of them at once, through his wall. */
    @GameTest(template = "rewind_empty", batch = "reborn.beam.played", timeoutTicks = 12000)
    public static void theyWakeTogetherAtHisTable(GameTestHelper h) {
        Told s = new Told(h, true);
        PictureHouse.Spot lab = TrackerScene.lab(s.world);
        try {
            h.assertTrue(lab != null, "There is a lab");
            s.hold(lab.cell(7, 0, 20), 3);
            for (int i = 0; i < 2; i++) s.into(s.both().get(i), FirstTown.marked(s.world, "table_player").get(i));
            s.server.overworld().setDayTime(30 * Days.DAY + 3_000);
        } catch (RuntimeException | Error broken) { s.close(); EndBattleGameTests.clean(h); throw broken; }
        BlockPos hit = BlockPos.containing(lab.at(WALL.x, WALL.y, WALL.z));
        AABB clock = AABB.ofSize(lab.at(HANGS.x, HANGS.y, HANGS.z), 1.6, 1.6, 1.6);
        boolean[] off = new boolean[1];
        s.play(h, List.of(
                () -> Neighbour.guynorman() != null && !s.world.getEntitiesOfClass(ItemFrame.class, clock).isEmpty(),
                () -> { s.data.beat = Beat.CALL; h.assertTrue(!s.world.isEmptyBlock(hit), "A wall"); return true; },
                () -> TrackerScene.ticks() >= HELD,
                () -> {
                    h.assertTrue(TrackerScene.watching(s.left) && TrackerScene.watching(s.right) && OldPeter.actor() != null, "They are all in it, and Peter has come");
                    h.assertTrue(s.left.position().distanceTo(lab.at(LEFT.x, LEFT.y, LEFT.z)) < .3 && s.right.position().distanceTo(lab.at(RIGHT.x, RIGHT.y, RIGHT.z)) < .3, "Aurora's on the left, Sunborn's on the right: " + s.left.position() + ", " + s.right.position());
                    s.right.setHealth(0);
                    return true;
                },
                () -> TrackerScene.ticks() < 0,
                () -> {
                    s.right.setHealth(20);
                    h.assertTrue(!s.world.isEmptyBlock(hit) && Reborn.at(s.server, Beat.CALL) && "aurora".equals(AwakeningService.dormantPower(s.left)) && "sunborn".equals(AwakeningService.dormantPower(s.right)),
                            "One of them is gone before it goes off: nothing has happened");
                    return true;
                },
                () -> TrackerScene.ticks() > OFF,
                () -> {
                    h.assertTrue(s.world.isEmptyBlock(hit), "A hole in his wall");
                    h.assertTrue(NewPowers.wields(s.left, NewPowers.AURORA) && NewPowers.wields(s.right, NewPowers.SUNBORN), "Awake in both of them, in the same tick");
                    h.assertTrue(!com.jayptucker.heroesevolved.intro.PowerIntroService.isActive(s.left), "and this was the scene of it");
                    return off[0] = true;
                },
                () -> TrackerScene.ticks() < 0,
                () -> Reborn.at(s.server, Beat.TRACKER),
                () -> {
                    h.assertTrue(TrackerItem.has(s.left) && !TrackerItem.has(s.right) && !TrackerScene.playing(), "One of them has the tracker, and it is over");
                    h.assertTrue(s.world.getEntitiesOfClass(ItemFrame.class, clock).stream().noneMatch(f -> f.getItem().is(Items.CLOCK)), "A clock is off the wall");
                    h.assertTrue(s.data.did(Deed.CALL, s.left.getUUID()), "It counts");
                    for (ServerPlayer p : s.both()) p.moveTo(lab.at(7, 1, 90).x, p.getY(), lab.at(7, 1, 90).z);
                    return true;
                },
                () -> !s.data.flag(TrackerScene.HOLE),
                () -> {
                    TrackerScene.undo(s.world);
                    h.assertTrue(!s.world.isEmptyBlock(hit) && s.world.getEntitiesOfClass(ItemFrame.class, clock).stream().anyMatch(f -> f.getItem().is(Items.CLOCK)), "The console puts his wall and his clock back");
                    return off[0];
                }));
    }

    /** A new world's first town with two of them in it, Aurora asleep in one and Sunborn in the other, put back as it was afterwards. */
    static final class Told implements AutoCloseable {
        final MinecraftServer server;
        final ServerLevel world;
        final RebornData data;
        final CompoundTag before;
        final long clock;
        /** Whether the Director had been beaten: the console, sent past him, beats him for them. */
        final int beaten;
        final Found found;
        final ServerPlayer left, right;
        /** What lies down in the second of them ({@link #into}). */
        net.minecraft.resources.ResourceLocation right_ = NewPowers.SUNBORN;
        final FirstTownTestSupport town;
        final PeterTestSupport peter;
        final List<ChunkPos> held = new ArrayList<>();
        Runnable after = () -> {};
        boolean closed;

        Told(GameTestHelper h, boolean peterFell) {
            server = h.getLevel().getServer();
            world = NewWorld.world(server);
            data = RebornData.get(server);
            before = data.save(new CompoundTag(), server.registryAccess());
            clock = server.overworld().getDayTime();
            beaten = TurningData.get(server).beaten;
            found = Found.now(server);
            left = EndBattleGameTests.player(h, 12);
            right = EndBattleGameTests.player(h, 12);
            town = new FirstTownTestSupport(h);
            peter = new PeterTestSupport(server, peterFell);
            data.restart();
            data.closed = true;
            data.cast.put(left.getUUID(), "Left");
            data.cast.put(right.getUUID(), "Right");
            for (ServerPlayer p : both()) { p.getInventory().clearContent(); Objectives.reset(p); }
        }
        List<ServerPlayer> both() { return List.of(left, right); }
        BooleanSupplier wait(int ticks) { int[] left = {ticks}; return () -> left[0]-- <= 0; }

        void into(ServerPlayer p, BlockPos at) {
            NewWorldTestHelp.land(p, at);
            if (!world.players().contains(p)) world.addNewPlayer(p);
            Vec3 in = Vec3.atBottomCenterOf(at);
            p.moveTo(in.x, in.y, in.z);
            town.arrive(p.getUUID());
            // (Crossing took whatever they had: it lies down in them afterwards.)
            p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty());
            // (Shared: a player of an earlier test may still have the claim to it.)
            if (!PlayerAbilityService.assignShared(p, p == left ? NewPowers.AURORA : right_)) throw new AssertionError("Nothing lies down in " + p.getUUID());
        }
        /** Nobody ticks a test's players: they stay where they were put. */
        void keep(Vec3 at) { for (ServerPlayer p : both()) if (p.position().distanceTo(at) > 6) p.moveTo(at.x, at.y, at.z); }
        void day(MinecraftServer server, int after, int hour) { server.overworld().setDayTime((40L + after) * Days.DAY + hour); }

        void hold(BlockPos round, int reach) {
            ChunkPos.rangeClosed(new ChunkPos(round), reach).filter(c -> !held.contains(c)).toList().forEach(c -> {
                held.add(c);
                world.getChunkSource().addRegionTicket(TicketType.FORCED, c, 2, c);
                world.getChunk(c.x, c.z);
            });
        }

        /** All the land his barn waits for before it goes up, made now ({@link FirstTownTestSupport#barnLand}). */
        void barn() { town.barnLand().forEach(at -> hold(at, 0)); }

        private String why() {
            var home = TurningData.get(server).home;
            BlockPos day = home == null ? null : home.cell(13, 1, 7);
            return "Guynorman " + Neighbour.guynorman() + " of " + day + (day != null && world.isPositionEntityTicking(day) ? ", ticking" : ", asleep") + ", " + world.players().size() + " in the world, frames "
                    + world.getEntitiesOfClass(ItemFrame.class, left.getBoundingBox().inflate(24)).size()
                    + ", " + town.barn() + " and in it " + Bedside.him();
        }

        /** Each of {@code steps} until it says yes, answering whatever is asked on the way; then all of it is put back. */
        void play(GameTestHelper h, List<BooleanSupplier> steps) {
            int[] at = {0, 0};
            h.onEachTick(() -> {
                if (closed) return;
                // (The days a story skips bring an Eclipse with them, and under a black sun nobody has a power to be a team with.)
                com.jayptucker.heroesevolved.events.EclipseService.end(server, com.jayptucker.heroesevolved.data.EclipseSky.NEW);
                try {
                    Dialogue.Talk talk = Dialogue.of(left) != null ? Dialogue.of(left) : Dialogue.of(right);
                    if (talk != null && h.getTick() % 2 == 0) for (ServerPlayer p : both()) if (Dialogue.of(p) == talk) { if (talk.asking()) Dialogue.choose(p, 0); else Dialogue.advance(p); }
                    at[1]++;
                    h.assertTrue(at[1] < 3_000, "Step " + at[0] + " never came: " + Reborn.beat(server) + ", " + TrackerScene.ticks() + ", " + OldPeter.actor() + ", " + why() + ", " + left.position() + ", " + Reborn.missing(server) + ", Claire " + ClaireBack.describe(server) + ", talks " + Dialogue.of(left) + " and " + Dialogue.of(right) + (talk == null ? "" : " with " + talk.speaker + (talk.asking() ? " asking" : ""))
                            + ", team " + Team.enough(server, both(), Team.Quest.CRASH) + ", watching " + com.jayptucker.heroesevolved.cutscene.CutsceneGuard.watching(left) + com.jayptucker.heroesevolved.cutscene.CutsceneGuard.watching(right) + ", right at " + right.position());
                    if (steps.get(at[0]).getAsBoolean()) { at[0]++; at[1] = 0; }
                    if (at[0] == steps.size()) { close(); EndBattleGameTests.clean(h); h.succeed(); }
                } catch (RuntimeException | Error broken) { close(); EndBattleGameTests.clean(h); throw broken; }
            });
        }

        @Override public void close() {
            if (closed) return;
            closed = true;
            after.run();
            KitchenTable.stop();
            TrackerScene.stop();
            BarnNight.stop();
            found.back(world);
            held.forEach(c -> world.getChunkSource().removeRegionTicket(TicketType.FORCED, c, 2, c));
            RebornData old = RebornData.load(before, server.registryAccess());
            data.restart();
            data.beat = old.beat; data.off = old.off; data.owed.clear(); data.without.clear();
            server.overworld().setDayTime(clock);
            TurningData.get(server).beaten = beaten;
            StoryActorEntity him = OldPeter.actor(), guy = Neighbour.guynorman();
            if (him != null) him.discard();
            if (guy != null) guy.discard();
            for (ServerPlayer p : both()) {
                Dialogue.quit(p);
                PowerCombos.still(p);
                p.getInventory().clearContent();
                TurningData.get(server).met.remove(p.getUUID());
                com.jayptucker.heroesevolved.PowerOwnershipTestSupport.release(p);
                NewWorldTestSupport.forget(server, p.getUUID());
                p.discard();
            }
            peter.close();
            town.close();
        }
    }
}

package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.cutscene.Cutscene;
import com.jayptucker.heroesevolved.cutscene.CutsceneGuard;
import com.jayptucker.heroesevolved.cutscene.CutsceneSettings;
import com.jayptucker.heroesevolved.endgame.EndBattleGameTests;
import com.jayptucker.heroesevolved.newworld.NewWorldData;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.town.FirstTown;
import com.jayptucker.heroesevolved.town.PictureHouse;
import com.jayptucker.heroesevolved.turning.Neighbour;
import com.jayptucker.heroesevolved.village.Days;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.locale.Language;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.stream.Stream;

import static com.jayptucker.heroesevolved.reborn.SteelGeometry.*;


/** Guynorman takes the steel out ({@link Splinter}): who sees it, what is left of it when it is broken off, and its numbers ({@link SteelGeometry}). */
@GameTestHolder(HeroesEvolved.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SteelGameTests {
    private SteelGameTests() {}

    /** Both of them are in the town, and {@code left} has the sword in them. */
    private static BeamGameTests.Told begin(GameTestHelper h) {
        BeamGameTests.Told s = new BeamGameTests.Told(h, true);
        NewWorldData world = NewWorldData.get(s.server);
        UUID bore = world.bearer();
        String called = world.bearerName();
        s.after = () -> { Splinter.stop(); CutsceneSettings.set(Cutscene.STEEL, true); world.bearer(bore, called); };
        try {
            s.hold(TrackerScene.lab(s.world).cell(7, 0, 20), 3);
            sit(s);
            s.server.overworld().setDayTime(30 * Days.DAY + 3_000);
            s.data.beat = Beat.TOWN;
            world.bearer(s.left.getUUID(), "Left");
        } catch (RuntimeException | Error broken) { s.close(); EndBattleGameTests.clean(h); throw broken; }
        return s;
    }
    private static void sit(BeamGameTests.Told s) {
        List<BlockPos> chairs = FirstTown.marked(s.world, "table_player");
        for (int i = 0; i < 2; i++) {
            Vec3 at = Vec3.atBottomCenterOf(chairs.get(i));
            if (s.town != null && !s.world.players().contains(s.both().get(i))) s.into(s.both().get(i), chairs.get(i)); else s.both().get(i).moveTo(at.x, at.y, at.z);
        }
    }
    private static void walkOut(BeamGameTests.Told s) { for (ServerPlayer p : s.both()) { Vec3 out = TrackerScene.lab(s.world).at(7, 1, 90); p.moveTo(out.x, p.getY(), out.z); } }
    private static BooleanSupplier calls(BeamGameTests.Told s) { return () -> { KitchenTable.call(s.server); return KitchenTable.playing(); }; }
    private static String said(ServerPlayer p) { return Dialogue.of(p) == null ? "" : Dialogue.of(p).line(); }
    /** The talk has just begun with one of these. (A test's players go on every other tick: they may be a line further.) */
    private static boolean begins(ServerPlayer p, String... with) { return Stream.of(with).anyMatch(said(p)::startsWith); }
    private static final String[] ASKS = {"What happened to you", "Sylar went into the dark"}, ALL = {"Table. Lily", "...Oh."};

    @GameTest(template = "rewind_empty", batch = "reborn.steel.played", timeoutTicks = 12000)
    public static void onePieceComesOutAndHeAsksWhatHappened(GameTestHelper h) {
        BeamGameTests.Told s = begin(h);
        PictureHouse.Spot lab = TrackerScene.lab(s.world);
        s.play(h, List.of(
                () -> Neighbour.guynorman() != null, calls(s),
                Splinter::playing,
                () -> Splinter.ticks() >= CHEST,
                () -> {
                    for (int i = 0; i < 2; i++) {
                        ServerPlayer p = s.both().get(i);
                        Vec3 stands = lab.at(stands(i).x, stands(i).y, stands(i).z);
                        h.assertTrue(Splinter.watching(p) && CutsceneGuard.watching(p) && Dialogue.of(p) == null, "Both of them watch it, and there is no box to answer");
                        h.assertTrue(p.position().distanceTo(stands) < .6, "At his table: " + p.position() + ", not " + stands);
                    }
                    h.assertTrue(!Splinter.out(s.server) && RebornAdmin.status(s.server).contains("taking the steel out of"), "Nothing is out of them yet: " + RebornAdmin.status(s.server));
                    Splinter.skipped(s.right);
                    h.assertTrue(!Splinter.watching(s.right) && Splinter.watching(s.left), "Whoever skips it is out of it, and nobody else");
                    return true;
                },
                () -> Splinter.ticks() >= OUT,
                () -> { h.assertTrue(Splinter.out(s.server) && !Reborn.at(s.server, Beat.PATCHED), "It is out of them, and he has more to say"); return true; },
                () -> Splinter.ticks() >= END,
                () -> !Splinter.playing(),
                () -> {
                    h.assertTrue(Dialogue.of(s.left) != null && Dialogue.of(s.left) == Dialogue.of(s.right) && begins(s.left, ASKS), "He asks both of them: " + said(s.left));
                    walkOut(s);
                    return true;
                },
                () -> !KitchenTable.playing(),
                () -> { h.assertTrue(Reborn.at(s.server, Beat.TOWN) && Splinter.out(s.server), "They haven't told him, but the piece stays out"); sit(s); return true; },
                calls(s),
                () -> Dialogue.of(s.left) != null,
                () -> { h.assertTrue(!Splinter.playing() && begins(s.left, ASKS), "He only does it once: " + said(s.left)); return true; },
                () -> Reborn.at(s.server, Beat.PATCHED),
                () -> {
                    h.assertTrue(s.data.did(Deed.TABLE, s.left.getUUID()) && s.data.did(Deed.TABLE, s.right.getUUID()), "It counts for both");
                    RebornAdmin.to(s.server, Beat.TOWN);
                    h.assertTrue(!Splinter.out(s.server), "Back before it, it is in them again");
                    return true;
                }));
    }

    /** If whoever it is in goes before it is out, it hasn't happened; the console ends it wherever it is; and it can be switched off. */
    @GameTest(template = "rewind_empty", batch = "reborn.steel.broken", timeoutTicks = 12000)
    public static void brokenOffBeforeItIsOutNothingHasHappened(GameTestHelper h) {
        BeamGameTests.Told s = begin(h);
        s.play(h, List.of(
                () -> Neighbour.guynorman() != null, calls(s),
                () -> Splinter.ticks() >= LAST,
                () -> { s.left.setHealth(0); return true; },
                () -> !Splinter.playing(),
                () -> {
                    h.assertTrue(!Splinter.out(s.server) && !KitchenTable.playing() && Reborn.at(s.server, Beat.TOWN) && !Splinter.watching(s.right), "Nothing is out of them, and he waits for them all again");
                    s.left.setHealth(20);
                    sit(s);
                    return true;
                },
                // Everybody skips it: it comes out all the same.
                calls(s),
                () -> Splinter.ticks() >= LAID,
                () -> { for (ServerPlayer p : s.both()) Splinter.skipped(p); return true; },
                () -> Dialogue.of(s.left) != null,
                () -> { h.assertTrue(Splinter.out(s.server) && begins(s.left, ASKS), "Skipped, it is over at once: " + said(s.left)); return true; },
                () -> Reborn.at(s.server, Beat.PATCHED),
                // The console, past it from the middle of it.
                () -> { RebornAdmin.to(s.server, Beat.TOWN); sit(s); return true; },
                calls(s),
                () -> Splinter.ticks() >= LAID,
                () -> { h.assertTrue(KitchenTable.skip(s.server).contains("radios") && !Splinter.playing() && Reborn.at(s.server, Beat.PATCHED), "The console gets past it"); return true; },
                // Switched off, it is in the talk, as it was.
                () -> { CutsceneSettings.set(Cutscene.STEEL, false); RebornAdmin.to(s.server, Beat.TOWN); sit(s); return true; },
                calls(s),
                () -> Dialogue.of(s.left) != null,
                () -> { h.assertTrue(!Splinter.playing() && begins(s.left, ALL), "He does it in the talk: " + said(s.left)); return true; },
                () -> Reborn.at(s.server, Beat.PATCHED)));
    }

    /** What is said is read before the next of it, and it is what was always said there; everything happens in its order, and where it can. */
    @GameTest(template = "rewind_empty", batch = "reborn.steel.numbers", timeoutTicks = 40)
    public static void everythingOfTheSteelIsWhereAndWhenItShouldBe(GameTestHelper h) {
        String all = String.join(" ", LINES.stream().map(Line::text).toList());
        h.assertTrue(all.equals("Table. Lily, clear the, no, leave the jam. Shirt up. ...Oh. Oh, you have been in the wars. That's the only one that's coming. The rest have, I don't know what they've done. "
                + "I can't find where the steel stops and you start. If I took it out I'd be taking you out with it."), "His own words, all of them and no others: " + all);
        for (int i = 1; i < LINES.size(); i++) h.assertTrue(LINES.get(i).at() > LINES.get(i - 1).said() + 10, "There is time to read it: " + LINES.get(i - 1).text());
        int[] order = {0, POT, JAM, NO, LAID, EYES, CHEST, touched(0), touched(1), touched(2), touched(3), LAST, GRIPS, GRABS, KNOCKS, OVER, OUT, ROOM, LOOKS, MACRO, HIM, TURNS, HIS, BACK, THERE, JAR, RUNS, CATCHES, DISH, LETS_GO, RINGS, PALM, THEM, UP, SLIDES, GONE, END};
        for (int i = 1; i < order.length; i++) h.assertTrue(order[i] > order[i - 1], "The " + i + "th of them comes after the one before it: " + order[i - 1] + ", " + order[i]);
        h.assertTrue(PIECES.size() == touches() + 1, "Every piece but one goes in as he touches it");
        for (int i = 0; i < PIECES.size(); i++) {
            Vec3 in = wound(i);
            h.assertTrue(in.x > 5 && in.x < 10 && in.z > 24 && in.z < 26 && in.y > TOP && in.y < TOP + .6, "It stands in somebody on his table: " + in);
            h.assertTrue(stands(i, CHEST) == 1 && stands(i, OUT) == 0, "It is there, and by the end it isn't");
        }
        // Only the room stops; and the jam is in the air while it does, and in her hands before it is on the floor.
        h.assertTrue(moves(OUT) == moves(RUNS) && stopped(MACRO) && !stopped(CATCHES) && moves(END) == END - (RUNS - OUT), "The room's clock stands still, and goes on from there");
        h.assertTrue(jar(KNOCKS).y == TOP && jar(moves(MACRO)).y > TOP && jar(moves(MACRO)).z < 24 && jar(moves(CATCHES)).y > FLOOR + .3, "The jam hangs past the edge of the table: " + jar(moves(MACRO)));
        // Nobody is asked to stand in anybody, or in him, or in the table.
        for (int i = 0; i < 10; i++) {
            Vec3 at = stands(i);
            h.assertTrue(at.x > 2.3 && at.x < 12.7 && at.z > 20.3 && at.z < 29.7 && !(at.x > 4.8 && at.x < 10.2 && at.z > 23.8 && at.z < 26.2), "Round his table: " + at);
            for (Vec3 other : i == 0 ? List.of(GUYS, LILYS) : List.of(GUYS, LILYS, stands(i - 1))) h.assertTrue(at.distanceTo(other) > .6, "Not in anybody: " + at + ", " + other);
        }
        h.assertTrue(Language.getInstance().has("reborn.heroesevolved.splinter.skipped"), "Whoever skips it is told");
        h.succeed();
    }
}

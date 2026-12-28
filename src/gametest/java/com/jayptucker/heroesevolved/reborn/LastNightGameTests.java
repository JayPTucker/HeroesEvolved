package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.cutscene.Cutscene;
import com.jayptucker.heroesevolved.cutscene.CutsceneSettings;
import com.jayptucker.heroesevolved.cutscene.Cutscenes;
import com.jayptucker.heroesevolved.flare.FlareWatch;
import com.jayptucker.heroesevolved.guynorman.GuyFight;
import com.jayptucker.heroesevolved.mission.Missions;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.reborn.LastNightGeometry.Climbs;
import com.jayptucker.heroesevolved.reborn.LastNightGeometry.Film;
import com.jayptucker.heroesevolved.reborn.LastNightGeometry.Holds;
import com.jayptucker.heroesevolved.reborn.LastNightGeometry.Line;
import com.jayptucker.heroesevolved.reborn.LastNightGeometry.Pulls;
import com.jayptucker.heroesevolved.story.companion.PeterTestSupport;
import com.jayptucker.heroesevolved.turning.TurningData;
import com.jayptucker.heroesevolved.village.Days;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.locale.Language;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

/** Volume Two, Chapter Two: the last night, at Noonday. What the shield is to Guynorman is {@code guynorman/GuyNightGameTests}. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class LastNightGameTests {
    private LastNightGameTests() {}

    /** The three films: each beat after the one before it, no line over somebody else's, and all of it said by people who can say it. */
    @GameTest(template = "rewind_empty", batch = "reborn.last.words", timeoutTicks = 40)
    public static void theThreeFilmsKeepTheirOrder(GameTestHelper h) {
        int[][] beats = {{0, Pulls.WALL, Pulls.CROWN, Pulls.YARD, Pulls.STIRS, Pulls.PULLS, Pulls.LURCHES, Pulls.SEES, Pulls.ASKS, Pulls.STEPS, Pulls.LANDS, Pulls.END},
                {0, Climbs.FINGERS, Climbs.GOES, Climbs.WALL, Climbs.OVER, Climbs.SPREADS, Climbs.END},
                {0, Holds.RADIO, Holds.EAT, Holds.PLATE, Holds.LOOK, Holds.LILY, Holds.STEPS, Holds.IN, Holds.OUT, Holds.SHARD, Holds.FALLS, Holds.CAUGHT, Holds.LAID, Holds.TWO, Holds.RISES, Holds.ROUND, Holds.MEET, Holds.CLOSED, Holds.BREAKS, Holds.HANDS,
                        Holds.TEARS, Holds.SAID, Holds.LEANS, Holds.SHE, Holds.HE, Holds.PUSH, Holds.BURSTS, Holds.SLIDES, Holds.FAR, Holds.NIGHT, Holds.KNEES, Holds.CANDLE, Holds.BLACK, Holds.END}};
        for (int[] film : beats) for (int i = 1; i < film.length; i++) h.assertTrue(film[i] > film[i - 1], "Beat " + i + ": " + film[i - 1] + ", " + film[i]);
        List<String> all = new ArrayList<>();
        for (Film film : Film.values()) {
            for (int i = 0; i < film.lines().size(); i++) {
                Line is = film.lines().get(i);
                all.add(is.text());
                if (i > 0) h.assertTrue(is.at() > film.lines().get(i - 1).said() || is == Pulls.AGAIN || is == Pulls.THRICE, "\"" + is.text() + "\" (" + is.at() + ") waits for the one before it (" + film.lines().get(i - 1).said() + ")");
            }
            h.assertTrue(film.lines().getLast().said() <= film.end(), "The last is all out by the end: " + film.lines().getLast().said() + " of " + film.end());
        }
        for (Beat b : List.of(Beat.FOLLOWS, Beat.NOON)) all.add(b.lead);
        all.forEach(l -> GuynormanGameTests.said(h, l));
        for (String key : List.of("level", "shield", "fight", "shield_up", "fight_up", "full", "grew.1", "grew.2", "grew.3", "shop", "fell", "wanted", "lost.gone", "lost.down", "lost.late"))
            h.assertTrue(Language.getInstance().has("reborn.heroesevolved.last." + key), "It is written down: " + key);
        // It goes up in one go or not at all, and it is only ever as big as the smaller of its halves.
        h.assertTrue(LastNightGeometry.size(1, .8F, .3F) == 1.3F && LastNightGeometry.size(3, 1, 1) == 3 && Holds.rises(Holds.MEET) == 1 && Holds.round(Holds.MEET) == 0 && Holds.round(Holds.CLOSED) == 1 && Holds.back(Holds.NIGHT) == 1 && Holds.torn(Holds.TEARS) == 0 && Holds.floor(Holds.FALLS + 6) == 0, "It is as far as it is");
        h.succeed();
    }

    /** All of it, with the four it takes: he wakes, two halves at once, the arm, the light, somebody down and somebody over the edge, and it is over. */
    @GameTest(template = "rewind_empty", batch = "reborn.last.played", timeoutTicks = 24000)
    public static void theyHoldItUpBetweenThem(GameTestHelper h) {
        NoonGameTests.Story s = begin(h);
        ServerPlayer aurora = s.all.get(0), sunborn = s.all.get(1), runner = s.all.get(2), walker = s.all.get(3);
        BlockPos rail = s.site.cell(LastNightGeometry.RAIL, (int) LastNightGeometry.UP, 54), light = s.site.cell(-4, (int) LastNightGeometry.UP - 1, 54);
        BlockState[] was = {null};
        int[] since = {0};
        List<BooleanSupplier> steps = List.of(
                () -> { yard(s); return true; },
                () -> LastNight.part() == LastNight.Part.PULLS && LastNight.ticks() > 5,
                () -> {
                    was[0] = s.world.getBlockState(rail);
                    for (ServerPlayer p : s.all) h.assertTrue(LastNight.watching(p) && LastNight.in(p) && "last".equals(Missions.at(p)), "All of them watch it, and keep what they carry: " + Missions.at(p));
                    h.assertTrue(Math.floorMod(s.server.overworld().getDayTime(), Days.DAY) >= LastNight.MIDNIGHT && LastNight.left() < 0, "It is midnight, and nothing has been pulled at yet");
                    LastNight.skipped(aurora);
                    h.assertTrue(!LastNight.watching(aurora) && LastNight.watching(walker), "Skipped by one, and not by the others");
                    for (ServerPlayer p : s.all) LastNight.skipped(p);
                    return true;
                },
                () -> LastNight.part() == LastNight.Part.YARD,
                () -> {
                    GuyFight.waits(1_000_000);
                    h.assertTrue(GuyFight.now() != null && GuyFight.now().night() != null && GuyFight.now().part() == 1, "He is down in the yard");
                    h.assertTrue(LastNight.ring(s.site, aurora.position()) == 1 && LastNight.ring(s.site, sunborn.position()) == 2 && LastNight.ring(s.site, runner.position()) == 0, "The two of them are at their ends of the balcony, and nobody else is");
                    h.assertTrue(LastNight.left() > 0 && LastNight.left() <= LastNightGeometry.LASTS, "The clock runs: " + LastNight.left());
                    h.assertTrue("Fill your end of the shield".equals(LastNight.track(aurora)) && "Fill your end of the shield".equals(LastNight.track(sunborn)) && "Keep him off the lights".equals(LastNight.track(runner)), "Each is told their own part: " + LastNight.track(runner));
                    // One half alone gets nowhere, and only their own power goes into it.
                    h.assertTrue(!LastNight.used(aurora, NewPowers.SUNBORN, 40) && !LastNight.used(runner, NewPowers.REDSHIFT, 40) && LastNight.used(aurora, NewPowers.AURORA, 60), "Only hers, there");
                    h.assertTrue(Math.abs(LastNight.half(1) - 60 / LastNightGeometry.FILL[0]) < .02 && LastNight.half(2) == 0, "Half of hers: " + LastNight.half(1));
                    fill(1, aurora);
                    return true;
                },
                s.wait(30),
                () -> { h.assertTrue(LastNight.growths() == 0 && LastNight.half(1) == 1, "Hers is full, and holds, and it hasn't grown: " + LastNight.half(1)); fill(2, sunborn); return true; },
                () -> LastNight.growths() == 1,
                () -> { h.assertTrue(LastNight.half(1) == 0 && GuyFight.now().act().open(), "Both: it grows, and his arm is dark"); fill(1, aurora); fill(2, sunborn); return true; },
                s.wait(30),
                () -> { h.assertTrue(LastNight.growths() == 1, "It waits for the ones who fight him"); GuyFight.nextPart(); return true; },
                () -> LastNight.growths() == 2,
                () -> { h.assertTrue(LastNight.part() == LastNight.Part.YARD && s.world.getBlockState(light).isAir(), "Nothing to stand on yet"); GuyFight.nextPart(); return true; },
                () -> LastNight.part() == LastNight.Part.CLIMBS && LastNight.ticks() > 5,
                () -> { h.assertTrue(GuyFight.now().him().isInvisible(), "The film has one of its own"); for (ServerPlayer p : s.all) LastNight.skipped(p); return true; },
                () -> LastNight.part() == LastNight.Part.LIGHT,
                () -> {
                    GuyFight.waits(1_000_000);
                    h.assertTrue(GuyFight.now().part() == 3 && !GuyFight.now().him().isInvisible(), "He is up there: part " + GuyFight.now().part());
                    h.assertTrue(s.world.getBlockState(rail).isAir() && s.world.getBlockState(light).is(Blocks.BARRIER), "The rail has gone with him, and there is a floor of light");
                    h.assertTrue(LastNightGeometry.up(NoonTower.in(s.site, runner.position())) && LastNightGeometry.up(NoonTower.in(s.site, walker.position())), "They are on it: " + NoonTower.in(s.site, runner.position()));
                    // Over the edge.
                    runner.setPos(s.at(-14, LastNightGeometry.YARD + 6, 54));
                    // And down.
                    walker.setHealth(1);
                    h.assertTrue(CommonHooks.onLivingDeath(walker, walker.damageSources().mobAttack(GuyFight.now().him())) && LastNight.inShop(walker) && walker.isAlive(), "Nobody dies of it");
                    h.assertTrue(LastNight.in(walker), "and they are still in it");
                    h.assertTrue("Go back through his door".equals(LastNight.track(walker)) && "Keep him off the two of them".equals(LastNight.track(runner)), "and told the way back: " + LastNight.track(walker));
                    since[0] = s.server.getTickCount();
                    return true;
                },
                s.wait(10),
                () -> { h.assertTrue(LastNightGeometry.up(NoonTower.in(s.site, runner.position())), "The light caught them: " + NoonTower.in(s.site, runner.position())); return true; },
                () -> { for (ServerPlayer p : List.of(aurora, sunborn, runner)) p.setHealth(p.getMaxHealth()); return !LastNight.inShop(walker); },
                () -> {
                    int in = s.server.getTickCount() - since[0];
                    // (With no shop in this town to wait in, they are at the gate already, and it is only the time that has to pass.)
                    h.assertTrue(in <= LastNightGeometry.IN_SHOP + 5, "Back when the door lets them: " + in);
                    h.assertTrue(LastNightGeometry.up(NoonTower.in(s.site, walker.position())), "and up there with the others: " + NoonTower.in(s.site, walker.position()));
                    fill(1, aurora); fill(2, sunborn);
                    return true;
                },
                () -> LastNight.growths() == 3,
                () -> { GuyFight.nextPart(); return true; },
                () -> LastNight.part() == LastNight.Part.HOLDS && LastNight.ticks() > Holds.TWO + 5,
                () -> {
                    h.assertTrue(near(s, aurora, LastNightGeometry.HERS) < .6 && near(s, sunborn, LastNightGeometry.THEIRS) < .6, "The two of them are before her door: " + NoonTower.in(s.site, aurora.position()));
                    for (ServerPlayer p : s.all) LastNight.skipped(p);
                    return true;
                },
                () -> !LastNight.playing(),
                () -> {
                    h.assertTrue(Reborn.at(s.server, Beat.WORN) && GuyFight.now() == null, "It is done: " + Reborn.beat(s.server));
                    h.assertTrue(s.world.getBlockState(rail).equals(was[0]) && s.world.getBlockState(light).isAir() && s.data.kept().isEmpty(), "Noonday is as it was: " + s.world.getBlockState(rail) + ", " + s.world.getBlockState(light));
                    for (ServerPlayer p : s.all) h.assertTrue(s.data.did(Deed.HELD, p.getUUID()) && p.getHealth() == p.getMaxHealth(), "All of them held it");
                    h.assertTrue(LastNight.left() < 0, "and its clock has stopped");
                    return true;
                });
        s.play(h, steps);
    }

    /** Somebody gone, and everybody down: it has to be done again, from the yard, and once he has been taken up from up there; and with the films off it goes on without them. */
    @GameTest(template = "rewind_empty", batch = "reborn.last.lost", timeoutTicks = 24000)
    public static void itIsLostAndBeginsAgainWhereTheyWere(GameTestHelper h) {
        NoonGameTests.Story s = begin(h);
        Runnable after = s.after;
        for (Cutscene c : FILMS) CutsceneSettings.set(c, false);
        s.after = () -> { for (Cutscene c : FILMS) CutsceneSettings.set(c, true); after.run(); };
        ServerPlayer walker = s.all.get(3);
        BlockPos light = s.site.cell(-4, (int) LastNightGeometry.UP - 1, 54);
        List<BooleanSupplier> steps = List.of(
                () -> { yard(s); return true; },
                () -> LastNight.part() == LastNight.Part.YARD,
                () -> { GuyFight.waits(1_000_000); walker.setPos(s.at(20.5, LastNightGeometry.YARD, -90)); return true; },
                () -> { whole(s); return !LastNight.playing(); },
                () -> { h.assertTrue(Reborn.at(s.server, Beat.NOON) && GuyFight.now() == null, "Without one of the four it can't be done"); yard(s); return true; },
                // (It is midnight out there: nobody may be struck down by whoever else is about while they wait.)
                () -> { whole(s); return LastNight.part() == LastNight.Part.YARD; },
                () -> { GuyFight.waits(1_000_000); LastNight.skip(s.server); LastNight.skip(s.server); LastNight.skip(s.server); return true; },
                () -> { if (LastNight.part() == LastNight.Part.LIGHT) return true; LastNight.skip(s.server); return false; },
                () -> {
                    GuyFight.waits(1_000_000);
                    h.assertTrue(LastNight.growths() == 2 && s.world.getBlockState(light).is(Blocks.BARRIER), "Up at once, with no film: " + LastNight.growths());
                    for (ServerPlayer p : s.all) { p.setHealth(1); h.assertTrue(CommonHooks.onLivingDeath(p, p.damageSources().mobAttack(GuyFight.now().him())), "Down"); }
                    return true;
                },
                () -> { whole(s); return !LastNight.playing(); },
                () -> { h.assertTrue(s.world.getBlockState(light).isAir() && s.data.kept().isEmpty(), "Everybody down: lost, and the light has gone out"); yard(s); return true; },
                () -> { whole(s); return LastNight.playing(); },
                () -> {
                    h.assertTrue(LastNight.part() == LastNight.Part.LIGHT && LastNight.growths() == 2 && GuyFight.now().part() == 3, "It begins again from up there: " + LastNight.describe());
                    RebornAdmin.to(s.server, Beat.NOON);
                    h.assertTrue(!LastNight.playing() && s.world.getBlockState(light).isAir() && !s.data.flag(LastNight.UP), "and sent back to its start it has all of it to do");
                    return true;
                });
        s.play(h, steps);
    }

    /** An admin's showing of any of the three plays on one screen, and nothing in the story or at Noonday is different afterwards. */
    @GameTest(template = "rewind_empty", batch = "reborn.last.shown", timeoutTicks = 24000)
    public static void aShowingOfTheLastNightChangesNothing(GameTestHelper h) {
        NoonGameTests.Story s = new NoonGameTests.Story(h, Beat.NOONDAY, NewPowers.REDSHIFT);
        ServerPlayer p = s.all.getFirst();
        s.after = LastNight::stop;
        Vec3 home = s.at(20.5, 17, -TowerGeometry.KEEP - 12);
        BlockPos rail = s.site.cell(LastNightGeometry.RAIL, (int) LastNightGeometry.UP, 54);
        List<BooleanSupplier> steps = new ArrayList<>();
        steps.add(() -> { s.put(0, home); return true; });
        for (Cutscene c : FILMS) {
            steps.add(() -> { if (!Cutscenes.showing(p)) Cutscenes.play(p, List.of(c)); return Cutscenes.showing(p); });
            steps.add(LastNight::playing);
            steps.add(() -> {
                h.assertTrue(!LastNight.in(p) && LastNight.left() < 0 && GuyFight.now() == null, "Shown, it is no part of the story");
                LastNight.skipped(p);
                return true;
            });
            steps.add(() -> !Cutscenes.showing(p) && !LastNight.playing());
            steps.add(s.wait(30));
            steps.add(() -> {
                h.assertTrue(p.position().distanceTo(home) < 2 && Reborn.at(s.server, Beat.NOONDAY) && !s.world.getBlockState(rail).isAir() && !s.data.did(Deed.HELD, p.getUUID()), c + " has changed nothing: " + p.position() + ", " + Reborn.beat(s.server));
                return true;
            });
        }
        s.play(h, steps);
    }

    // ------------------------------------------------------------------ helpers

    private static final List<Cutscene> FILMS = List.of(Cutscene.PULLS, Cutscene.CLIMBS, Cutscene.HOLDS);

    /** The four it takes, sent by Peter, and not there yet. */
    private static NoonGameTests.Story begin(GameTestHelper h) {
        NoonGameTests.Story s = new NoonGameTests.Story(h, Beat.NOON, NewPowers.AURORA, NewPowers.SUNBORN, NewPowers.REDSHIFT, NewPowers.WORLDWALKING);
        PeterTestSupport peter = new PeterTestSupport(s.server, true);
        s.after = () -> { LastNight.to(s.server, Beat.NOON); Gathering.stop(); FlareWatch.clear(s.server); peter.close(); };
        // (Past the Director, and the masts all speak.)
        TurningData.get(s.server).beaten = 1;
        for (ServerPlayer p : s.all) PlayerProgressionService.setPowerLevel(p, 30);
        return s;
    }
    /** Everybody is in the yard, whole. */
    private static void yard(NoonGameTests.Story s) { for (int i = 0; i < s.all.size(); i++) s.put(i, s.at(LastNightGeometry.crowd(i))); whole(s); }
    private static void whole(NoonGameTests.Story s) { for (ServerPlayer p : s.all) if (!LastNight.inShop(p)) p.setHealth(p.getMaxHealth()); }
    private static double near(NoonGameTests.Story s, ServerPlayer p, Vec3 at) { return NoonTower.in(s.site, p.position()).distanceTo(at); }
    /** {@code p} puts everything their half still wants into it. */
    private static void fill(int ring, ServerPlayer p) {
        for (int i = 0; i < 60 && LastNight.half(ring) < 1; i++) LastNight.used(p, ring == 1 ? NewPowers.AURORA : NewPowers.SUNBORN, 40);
        if (LastNight.half(ring) < 1) throw new net.minecraft.gametest.framework.GameTestAssertException("It doesn't fill: " + LastNight.half(ring) + " in " + ring);
    }
}

package com.jayptucker.heroesevolved.time.wayback;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.admin.AdminEvents;
import com.jayptucker.heroesevolved.endgame.EndBattle;
import com.jayptucker.heroesevolved.story.bunker.BunkerLogs;
import com.jayptucker.heroesevolved.story.bunker.ClaireJournals;
import com.jayptucker.heroesevolved.story.companion.PeterData;
import com.jayptucker.heroesevolved.story.companion.PeterHome;
import com.jayptucker.heroesevolved.story.prologue.LastDayFinale;
import com.jayptucker.heroesevolved.story.prologue.LastDayFinale.Finale;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * What the world remembers of the way back (its outcomes): an advancement for taking Peter or leaving him; a world that
 * took him remembers the Last Day so (its film's strangers and Sylar gone at the held moment, sent only on the prologue's
 * own cues), Claire's note and her log say so, and Sylar speaks of it at the End; the console sets it without a trip.
 */
@GameTestHolder(HeroesEvolved.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WayBackOutcomeGameTests {
    private static void check(GameTestHelper h, boolean ok, String why) { if (!ok) h.fail(why); }

    private static String text(ItemStack book) {
        var content = book.get(DataComponents.WRITTEN_BOOK_CONTENT);
        StringBuilder out = new StringBuilder();
        if (content != null) content.pages().forEach(page -> out.append(page.raw().getString()).append('\n'));
        return out.toString();
    }

    /** A real player (a FakePlayer's advancements award nothing). */
    private static ServerPlayer real(GameTestHelper h, String name) {
        return new ServerPlayer(h.getLevel().getServer(), h.getLevel(), new GameProfile(UUID.randomUUID(), name), ClientInformation.createDefault());
    }

    @GameTest(template = "rewind_empty", batch = "wayback.outcome.advance")
    public static void eachChoiceHasItsOwnHiddenAdvancement(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        ServerPlayer took = real(h, "Taker"), left = real(h, "Leaver");
        for (String id : List.of(WayBackPeter.TAKEN, WayBackPeter.LEFT)) {
            var advancement = server.getAdvancements().get(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, id));
            check(h, advancement != null, "No advancement " + id);
            var display = advancement.value().display().orElseThrow();
            check(h, display.isHidden(), id + " is hidden until it is earned: it would spoil the choice");
        }
        WayBackPeter.award(List.of(took), WayBackPeter.TAKEN);
        WayBackPeter.award(List.of(left), WayBackPeter.LEFT);
        var taken = server.getAdvancements().get(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, WayBackPeter.TAKEN));
        var leaving = server.getAdvancements().get(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, WayBackPeter.LEFT));
        check(h, took.getAdvancements().getOrStartProgress(taken).isDone() && !took.getAdvancements().getOrStartProgress(leaving).isDone(),
                "Taking him earns Don't Let Go, and only that");
        check(h, left.getAdvancements().getOrStartProgress(leaving).isDone() && !left.getAdvancements().getOrStartProgress(taken).isDone(),
                "Leaving him earns The Right Call, and only that");
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "wayback.outcome.taken")
    public static void aWorldThatTookPeterRemembersTheLastDaySo(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        ServerPlayer saver = real(h, "Saver");
        try {
            PeterHome.reset(server);
            // Before anyone chose: the dust takes him, and nobody else is in the film.
            check(h, !PeterData.taken(server) && LastDayFinale.takers(server).isEmpty(), "Nobody took him yet");
            check(h, EndBattle.Encounter.peterLine(server) == null, "Sylar says nothing of Peter before the way back");
            ClaireJournals.Day day590 = ClaireJournals.DAYS.stream().filter(d -> d.day() == 590).findFirst().orElseThrow();
            check(h, text(ClaireJournals.book(day590)).contains("Every night I still see Uncle Peter")
                    && !text(ClaireJournals.book(day590)).contains("Strangers took him"), "Her log as it was");
            check(h, text(BunkerLogs.claireNote(false)).contains("I saw Uncle Peter die"), "Her note as it was");

            // The console's Remember taken (as the way back's taking would): the world remembers who took him.
            String said = AdminEvents.start(server, saver, "peter", 2);
            check(h, said.startsWith("The world remembers Peter taken home") && PeterData.taken(server), "The console remembers it: " + said);
            check(h, PeterHome.find(server) == null && PeterHome.status(server).contains("no Peter placed"),
                    "Nobody is placed, and the console says so: " + PeterHome.status(server));
            check(h, LastDayFinale.takers(server).equals(List.of(saver.getUUID())), "The film's strangers are the ones who took him");
            check(h, "endgame.heroesevolved.inheritance.peter_taken".equals(EndBattle.Encounter.peterLine(server)), "Sylar knows he lives");

            String log = text(ClaireJournals.book(day590, true)), note = text(BunkerLogs.claireNote(true));
            check(h, log.contains("Strangers took him") && log.contains("looking ever since") && !log.contains("die"), "Her Day 590 looks for him: " + log);
            check(h, note.contains("strangers round him") && note.contains("Find Peter.") && !note.contains("I saw Uncle Peter die"),
                    "Her note saw him taken: " + note);
            ClaireJournals.Day last = ClaireJournals.DAYS.getLast();
            check(h, text(ClaireJournals.book(last, true)).contains("I looked for you") && text(ClaireJournals.book(last, true)).contains("Find me."),
                    "Her last day speaks to him and still ends asking to be found");
            for (ClaireJournals.Day day : ClaireJournals.DAYS)
                if (day.day() != 590 && day.day() != last.day())
                    check(h, text(ClaireJournals.book(day, true)).equals(text(ClaireJournals.book(day))), "Day " + day.day() + " reads the same");

            // The film: Sylar gone at the held moment, the strangers round him, then nobody; never lifted on the sword.
            Vec3 entry = new Vec3(0.5, 64, 40.5), exit = new Vec3(200.5, 40, 40.5);
            Finale dust = new Finale(0, entry, exit), taken = new Finale(0, entry, exit, LastDayFinale.takers(server));
            check(h, Finale.TAKEN == Math.round(WayBackMoment.STAB_HELD), "The film is taken at the moment the way back holds");
            check(h, taken.taken() && !dust.taken(), "Only a world that took him films it");
            check(h, taken.sylar(Finale.TAKEN - 1) != null && taken.sylar(Finale.TAKEN) == null && dust.sylar(Finale.TAKEN) != null,
                    "Sylar folds away at the held moment, only when taken");
            check(h, !taken.takersShown(Finale.TAKEN - 1) && taken.takersShown(Finale.TAKEN) && !taken.takersShown(Finale.GONE)
                    && !dust.takersShown(Finale.TAKEN), "The strangers stand round him from TAKEN to GONE");
            check(h, taken.peterShown(Finale.GONE - 1) && !taken.peterShown(Finale.GONE) && dust.peterShown(Finale.GONE),
                    "He goes with them, before the dust");
            check(h, taken.peter(Finale.LIFTS + 10).equals(taken.peter(Finale.TAKEN))
                    && !dust.peter(Finale.LIFTS + 10).equals(dust.peter(Finale.TAKEN)), "Nobody lifts him on the sword");
            for (int i = 0; i < Finale.TAKERS; i++) {
                double d = taken.taker(i).distanceTo(taken.peter(Finale.TAKEN));
                check(h, d > 0.6 && d < 1.3, "Stranger " + i + " stands round him: " + d);
            }

            // Sent only on the prologue's own cues: the film's (alone) and the light's (last); the vision's never carry it.
            List<Integer> cue = new ArrayList<>(taken.encode());
            cue.addAll(taken.encodeTakers());
            check(h, Finale.decodeTaken(cue, 0).takers().equals(taken.takers()), "The film's cue carries who took him");
            List<Integer> light = new ArrayList<>(List.of(7, 8, 9));
            light.addAll(taken.encode());
            light.addAll(taken.encodeTakers());
            check(h, Finale.decodeTaken(light, 3).takers().equals(taken.takers()), "So does the light's, after what comes before it");
            List<Integer> vision = new ArrayList<>(taken.encode());
            vision.add(8640);
            check(h, Finale.decode(vision, 0).takers().isEmpty() && vision.size() == 8, "The vision's held frame stays seven numbers and a still");
            check(h, Finale.decodeTaken(new ArrayList<>(dust.encode()), 0).takers().isEmpty(), "An old cue with nothing after it: nobody");
            h.succeed();
        } finally {
            PeterHome.reset(server);
        }
    }

    @GameTest(template = "rewind_empty", batch = "wayback.outcome.left")
    public static void aWorldThatLeftPeterKeepsTheDustAndSylarRemembers(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        ServerPlayer admin = real(h, "Admin");
        try {
            PeterHome.reset(server);
            String said = AdminEvents.start(server, admin, "peter", 3);
            check(h, said.startsWith("The world remembers Peter left") && PeterData.get(server).fate() == PeterData.Fate.LEFT, "Remember left: " + said);
            check(h, !PeterData.taken(server) && LastDayFinale.takers(server).isEmpty(), "The dust takes him in the film");
            check(h, "endgame.heroesevolved.inheritance.peter_left".equals(EndBattle.Encounter.peterLine(server)), "Sylar remembers the mercy");
            // A taken world's console button doesn't undo a real Peter: remembering taken twice says so.
            AdminEvents.start(server, admin, "peter", 2);
            check(h, AdminEvents.start(server, admin, "peter", 2).startsWith("The world already remembers"), "Taken stays taken");
            h.succeed();
        } finally {
            PeterHome.reset(server);
        }
    }
}

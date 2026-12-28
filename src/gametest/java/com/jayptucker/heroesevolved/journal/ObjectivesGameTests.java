package com.jayptucker.heroesevolved.journal;

import com.jayptucker.heroesevolved.compat.ftbquests.FtbQuestsChapter;
import com.jayptucker.heroesevolved.data.LifelongFlags;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newworld.NewWorldTestSupport;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** The Journal's Objectives (Trello #295): one question each, a reward paid once, and an FTB Quests chapter that mirrors them. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class ObjectivesGameTests {

    @GameTest(template = "rewind_empty", batch = "objectives")
    public static void everyObjectiveHasTextACriterionAndRealRewards(GameTestHelper h) {
        Set<String> ids = Objectives.ALL.stream().map(Objectives.Objective::id).collect(Collectors.toSet());
        h.assertTrue(ids.size() == Objectives.ALL.size(), "Every objective has its own id");
        var holder = h.getLevel().getServer().getAdvancements().get(Objectives.ADVANCEMENT);
        h.assertTrue(holder != null && holder.value().display().isEmpty(), "The objectives' advancement exists and is hidden");
        h.assertTrue(holder.value().criteria().keySet().equals(ids), "It has one criterion per objective, named by its id: "
                + holder.value().criteria().keySet());
        var lang = FtbQuestsChapter.lang();
        for (var o : Objectives.ALL) {
            h.assertTrue(lang.containsKey("objective.heroesevolved." + o.id()) && lang.containsKey("objective.heroesevolved." + o.id() + ".hint"),
                    o.id() + " has a title and a hint");
            h.assertTrue(!o.rewards().isEmpty() && o.rewards().stream().allMatch(r -> !r.stack().isEmpty()), o.id() + "'s rewards are real items");
            h.assertTrue(!o.iconStack().isEmpty(), o.id() + "'s icon is a real item");
            h.assertTrue((o.check() == null) == (o.id().equals(Objectives.COMBO) || o.id().equals(Objectives.VILLAGE)),
                    o.id() + ": only the combo and the village are reported by their own systems alone");
        }
        for (String id : Objectives.NEW_GIFTS) h.assertTrue(Objectives.find(id) != null && lang.containsKey("objective.heroesevolved." + id + ".hint.new_gift"),
                id + " has a hint of its own for the new world's powers");
        for (var part : Objectives.Part.values()) h.assertTrue(lang.containsKey(part.key()), part + " has a name");
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "objectives")
    public static void aDoneObjectivesRewardIsPaidOnce(GameTestHelper h) {
        ServerPlayer player = FakePlayerFactory.getMinecraft(h.getLevel());
        var was = Objectives.progress(player);
        try {
            Objectives.reset(player);
            player.getInventory().clearContent();
            h.assertTrue(Objectives.check(player).stream().noneMatch(id -> id.equals(Objectives.COMBO) || id.equals(Objectives.VILLAGE)),
                    "Asking the questions never marks a reported objective");
            Objectives.reset(player);
            Objectives.claim(player, Objectives.COMBO);
            h.assertTrue(player.getInventory().countItem(Items.EXPERIENCE_BOTTLE) == 0, "Nothing is paid before it is done");
            h.assertTrue(Objectives.complete(player, Objectives.COMBO) && !Objectives.complete(player, Objectives.COMBO), "Done once");
            h.assertTrue(Objectives.progress(player).done().contains(Objectives.COMBO), "It is kept as done");
            int xp = player.totalExperience;
            Objectives.claim(player, Objectives.COMBO);
            h.assertTrue(player.getInventory().countItem(Items.EXPERIENCE_BOTTLE) == 16 && player.getInventory().countItem(Items.GOLDEN_APPLE) == 1,
                    "Claiming pays its items");
            h.assertTrue(player.totalExperience > xp, "...and its experience");
            Objectives.claim(player, Objectives.COMBO);
            h.assertTrue(player.getInventory().countItem(Items.EXPERIENCE_BOTTLE) == 16, "A second claim (the Journal's or FTB Quests') pays nothing");

            h.assertTrue(!Objectives.track(player, Objectives.COMBO), "A done objective can't be tracked");
            h.assertTrue(Objectives.track(player, "team") && Objectives.progress(player).tracked().equals("team"), "An open one can");
            h.assertTrue(Objectives.track(player, Objectives.HIDDEN) && Objectives.track(player, Objectives.AUTO), "The tracker hides and follows the next one");
            h.assertTrue(!Objectives.track(player, "no_such_thing"), "An unknown id is refused");

            var progress = Objectives.progress(player);
            var saved = Objectives.Progress.CODEC.encodeStart(NbtOps.INSTANCE, progress).getOrThrow();
            h.assertTrue(Objectives.Progress.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow().equals(progress), "Progress saves and loads");

            h.assertTrue(ObjectiveCommands.complete(player, "all").contains(Objectives.ALL.size() + " of " + Objectives.ALL.size()),
                    "The console can complete every objective: " + Objectives.describe(player));
            Objectives.reset(player);
            h.assertTrue(Objectives.progress(player).done().isEmpty() && Objectives.progress(player).claimed().isEmpty(), "...and forget them");
        } finally {
            player.setData(com.jayptucker.heroesevolved.data.ModDataAttachments.OBJECTIVES, was);
            player.getInventory().clearContent();
        }
        h.succeed();
    }

    /** Of the new world's ten powers only Aurora and Sunborn have a combo: whoever crossed is sent to one only if they could ever do it. */
    @GameTest(template = "rewind_empty", batch = "objectives.combo")
    public static void onlyWhoeverHasAComboInTheNewWorldIsSentToOne(GameTestHelper h) {
        var combo = Objectives.find(Objectives.COMBO);
        for (var power : NewPowers.all()) {
            NewHero hero = new NewHero(h, power, 1);
            boolean has = power.equals(NewPowers.AURORA) || power.equals(NewPowers.SUNBORN);
            try {
                h.assertTrue(Objectives.listed(hero.p, combo), "In the old world it is everybody's");
                NewWorldTestSupport.crossed(hero.p.server, hero.p.getUUID(), "hero", null);
                h.assertTrue(Objectives.listed(hero.p, combo) == has, power + (has ? " has True Blue to come to" : " has no combo, and isn't sent to one"));
                Objectives.complete(hero.p, Objectives.COMBO);
                h.assertTrue(Objectives.listed(hero.p, combo), "Whoever has done it keeps it");
            } finally {
                NewWorldTestSupport.forget(hero.p.server, hero.p.getUUID());
                hero.clean();
            }
        }
        h.succeed();
    }

    /** What the world has done for good while they were away is not what the tracker sends anyone to do. */
    @GameTest(template = "rewind_empty", batch = "objectives")
    public static void nobodyIsSentToWhatTheWorldHasFinished(GameTestHelper h) {
        ServerPlayer player = FakePlayerFactory.getMinecraft(h.getLevel());
        var was = Objectives.progress(player);
        var trip = com.jayptucker.heroesevolved.time.wayback.WayBackData.get(player.server);
        boolean won = trip.won();
        var wayBack = Objectives.find(Objectives.WAY_BACK);
        try {
            Objectives.reset(player);
            trip.reset();
            h.assertTrue(Objectives.listed(player, wayBack), "Still to be won: it is theirs to do");
            trip.win();
            h.assertTrue(!Objectives.listed(player, wayBack), "Won without them: it is nobody's to do any more");
            Objectives.complete(player, Objectives.WAY_BACK);
            h.assertTrue(Objectives.listed(player, wayBack), "Whoever did it keeps it");
            h.succeed();
        } finally {
            trip.reset();
            if (won) trip.win();
            player.setData(com.jayptucker.heroesevolved.data.ModDataAttachments.OBJECTIVES, was);
        }
    }

    @GameTest(template = "rewind_empty", batch = "objectives")
    public static void theFtbQuestsChapterMirrorsEveryObjective(GameTestHelper h) throws Exception {
        String text = FtbQuestsChapter.snbt();
        for (var o : Objectives.ALL) {
            h.assertTrue(text.contains("criterion: \"" + o.id() + "\""), o.id() + " is a quest whose task is its criterion");
            h.assertTrue(text.contains("/heroesevolved objectives claim {p} " + o.id() + "\""), o.id() + "'s reward is the Journal's own claim");
        }
        h.assertTrue(text.contains("advancement: \"heroesevolved:objectives\"") && text.contains("elevate_perms: true"), "Tasks read our advancement; rewards run as an operator");
        h.assertTrue(text.split("disable_toast: true", -1).length - 1 == Objectives.ALL.size(), "FTB's own toast is off on every quest (the Journal's says it)");
        long open = text.chars().filter(c -> c == '{').count(), close = text.chars().filter(c -> c == '}').count();
        long openList = text.chars().filter(c -> c == '[').count(), closeList = text.chars().filter(c -> c == ']').count();
        h.assertTrue(open == close && openList == closeList, "Its braces and brackets balance");
        var matcher = Pattern.compile("id: \"([0-9A-F]{16})\"").matcher(text);
        Set<String> seen = new HashSet<>();
        int count = 0;
        while (matcher.find()) { seen.add(matcher.group(1)); count++; }
        h.assertTrue(count == 1 + Objectives.ALL.size() * 3 && seen.size() == count, "Every chapter, quest, task and reward has its own 16-digit id: " + count);
        h.assertTrue(text.equals(FtbQuestsChapter.snbt()), "It is the same every time (stable ids)");

        Path file = Path.of("build", "objectives-test", "chapters", FtbQuestsChapter.FILE + ".snbt");
        Files.deleteIfExists(file);
        h.assertTrue(FtbQuestsChapter.write(file) && Files.exists(file), "It is written when missing");
        Files.writeString(file, "edited");
        h.assertTrue(!FtbQuestsChapter.write(file) && Files.readString(file).equals("edited"), "A pack's own copy is never overwritten");
        Files.deleteIfExists(file);
        h.succeed();
    }

    /** The first of them all: it waited for an advancement of an episode long retired, and nobody could do it. */
    @GameTest(template = "rewind_empty", batch = "objectives.last_day")
    public static void whoeverLivedTheLastDayHasDoneItAndWhoeverWokeWithoutItIsNotSentTo(GameTestHelper h) {
        NewHero hero = new NewHero(h, NewPowers.AURORA, 1);
        var o = Objectives.find(Objectives.LAST_DAY);
        try {
            LifelongFlags.clear(hero.p, PrologueService.SLEPT);
            hero.p.setData(ModDataAttachments.BUNKER_AWOKEN, false);
            Objectives.reset(hero.p);
            h.assertTrue(Objectives.next(hero.p) == o && !Objectives.check(hero.p).contains(o.id()), "It is a new player's first");
            LifelongFlags.set(hero.p, PrologueService.SLEPT);
            h.assertTrue(!Objectives.check(hero.p).contains(o.id()), "Nothing pops up over the hundred and three years");
            hero.p.setData(ModDataAttachments.BUNKER_AWOKEN, true);
            h.assertTrue(Objectives.check(hero.p).contains(o.id()) && Objectives.listed(hero.p, o), "Done as they wake, and theirs");
            LifelongFlags.clear(hero.p, PrologueService.SLEPT);
            Objectives.reset(hero.p);
            Objectives.check(hero.p);
            h.assertTrue(!Objectives.listed(hero.p, o) && Objectives.next(hero.p) != o, "Who woke without it can't go back for it");
        } finally { hero.clean(); }
        h.succeed();
    }
}

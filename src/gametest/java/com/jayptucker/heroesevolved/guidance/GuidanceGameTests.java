package com.jayptucker.heroesevolved.guidance;

import com.google.gson.JsonObject;
import com.mojang.authlib.GameProfile;
import com.mojang.serialization.JsonOps;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.HashSet;
import java.util.UUID;

@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class GuidanceGameTests {
    /** Every tip has its words, and none sends anybody to a book or a page that isn't there. */
    @GameTest(template = "rewind_empty", batch = "guidance")
    public static void everyNoteHasItsWordsWhereItIsRead(GameTestHelper h) {
        var words = net.minecraft.locale.Language.getInstance();
        for (GuidanceData.Hint hint : GuidanceData.Hint.values()) {
            h.assertTrue(words.has(hint.key()), "There are words for " + hint.key());
            String text = words.getOrDefault(hint.key());
            h.assertTrue(!text.contains("Activating Evolution") && !text.contains("Journal") && !text.contains("Guide"), "It stands by itself: " + text);
        }
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "guidance")
    public static void relevantBlockersTakePriorityAndReadHintsDoNotRepeat(GameTestHelper h) {
        var dormant = new GuidanceData.Context(false, false, false, false, true, true, true);
        var active = new GuidanceData.Context(false, true, false, false, true, true, false);
        var portal = new GuidanceData.Context(true, false, false, false, false, false, false);
        var data = GuidanceData.empty();
        h.assertTrue(data.next(dormant) == GuidanceData.Hint.WELCOME, "Dormant players learn where the menu is");
        h.assertTrue(data.next(portal) == GuidanceData.Hint.PORTAL, "Explain the unusual portal rule where the player encounters it");
        data = data.mark(GuidanceData.Hint.WELCOME);
        h.assertTrue(data.next(dormant) == null, "No fighting or skill tips before awakening, even with stale secondary snapshots");
        h.assertTrue(data.next(active) == GuidanceData.Hint.AWAKENED, "Introduce using powers before spending points");
        data = data.mark(GuidanceData.Hint.AWAKENED).mark(GuidanceData.Hint.SKILLS).mark(GuidanceData.Hint.STYLE);
        h.assertTrue(data.next(active) == null, "Read notes do not repeat");
        var together = new GuidanceData.Context(false, true, false, false, true, true, false, true);
        h.assertTrue(data.next(together) == GuidanceData.Hint.TEAM, "Another player near and no team: explain allies");
        h.assertTrue(data.mark(GuidanceData.Hint.TEAM).next(together) == null, "The team note is read once");
        h.assertTrue(GuidanceData.empty().mark(GuidanceData.Hint.WELCOME).next(new GuidanceData.Context(false, false, false, false, false, false, false, true)) == null,
                "No team note before a power wakes");
        var gifted = new GuidanceData.Context(false, true, false, false, false, false, false, false, true);
        h.assertTrue(data.next(gifted) == GuidanceData.Hint.GIFTS, "An unbound coat or armour is pointed out once it opens");
        h.assertTrue(data.mark(GuidanceData.Hint.GIFTS).next(gifted) == null, "Once");
        var classes = new GuidanceData.Context(false, true, false, false, false, false, false, false, false, true);
        h.assertTrue(data.next(classes) == GuidanceData.Hint.SUPER, "Once a class can be chosen, the note explains it and the Super key");
        h.assertTrue(data.mark(GuidanceData.Hint.SUPER).next(classes) == null, "Once");
        var seams = new GuidanceData.Context(false, true, false, false, false, false, false, false, false, false, false, true, false);
        h.assertTrue(data.next(seams) == GuidanceData.Hint.SEAMS, "A Worldwalker's first open seam is explained");
        h.assertTrue(data.mark(GuidanceData.Hint.SEAMS).next(seams) == null, "Once");
        var sword = new GuidanceData.Context(false, true, false, false, false, false, false, false, false, false, false, false, true);
        h.assertTrue(data.next(sword) == GuidanceData.Hint.BROKEN_BLADE, "And the hilt that answers them");
        h.assertTrue(data.mark(GuidanceData.Hint.BROKEN_BLADE).next(sword) == null, "Once");
        for (GuidanceData.Hint own : java.util.List.of(GuidanceData.Hint.LATE_LIGHT, GuidanceData.Hint.SHADOWS, GuidanceData.Hint.OLD_THINGS, GuidanceData.Hint.RIPE,
                GuidanceData.Hint.SECONDS, GuidanceData.Hint.HANGING, GuidanceData.Hint.THIRTEENTH,
                GuidanceData.Hint.CIRCUIT, GuidanceData.Hint.BEAT, GuidanceData.Hint.THEIR_LINE, GuidanceData.Hint.FELL)) {
            h.assertTrue(data.next(GuidanceData.Context.of(own)) == own, "A new power's own first moment is explained: " + own);
            h.assertTrue(data.mark(own).next(GuidanceData.Context.of(own)) == null, "Once: " + own);
        }
        var loaded = GuidanceData.Context.of(GuidanceData.Hint.LOAD, GuidanceData.Hint.ONE_MORE);
        h.assertTrue(data.next(loaded) == GuidanceData.Hint.LOAD, "A Heavyweight's first load is explained");
        h.assertTrue(data.mark(GuidanceData.Hint.LOAD).next(loaded) == GuidanceData.Hint.ONE_MORE, "And then what full hands are for");
        h.assertTrue(data.mark(GuidanceData.Hint.LOAD).mark(GuidanceData.Hint.ONE_MORE).next(loaded) == null, "Once");
        h.assertTrue(data.next(GuidanceData.Context.of(GuidanceData.Hint.TOGETHER)) == GuidanceData.Hint.TOGETHER, "A friend near with a power that meets yours is worth a note");
        h.assertTrue(java.util.Arrays.stream(GuidanceData.Hint.values()).mapToInt(x -> x.id).distinct().count() == GuidanceData.Hint.values().length,
                "No two notes share a number: it is what the save remembers");
        var beside = new GuidanceData.Context(false, false, false, false, false, false, false, false, false, false, false, false, false, java.util.Set.of(GuidanceData.Hint.CARRY, GuidanceData.Hint.PACE));
        h.assertTrue(data.next(beside) == GuidanceData.Hint.CARRY && data.mark(GuidanceData.Hint.CARRY).next(beside) == null,
                "Anybody is told that people can be carried, power or no power; the pace of monsters waits for a power");
        h.assertTrue(data.next(GuidanceData.Context.of(GuidanceData.Hint.PACE)) == GuidanceData.Hint.PACE, "And then it is told");
        var mover = new GuidanceData.Context(false, true, false, false, false, false, false, false, false, false, true);
        h.assertTrue(data.next(mover) == GuidanceData.Hint.MOVEMENT,
                "A flyer or fighter, even one who read the style note before, learns Movement + a direction");
        h.assertTrue(data.mark(GuidanceData.Hint.MOVEMENT).next(mover) == null, "Once");
        h.assertTrue(data.enabled(false).next(portal) == null, "The off switch suppresses contextual notes too");
        h.succeed();
    }

    /** A mark kept once for a player's whole life outlives a death (a book everybody was given once came back with each). */
    @GameTest(template = "rewind_empty", batch = "guidance")
    public static void aLifelongMarkOutlivesDeath(GameTestHelper h) {
        String mark = "heroesevolved_test_mark";
        GameProfile profile = new GameProfile(UUID.randomUUID(), "MarkDier");
        FakePlayer veteran = new FakePlayer(h.getLevel(), profile);
        com.jayptucker.heroesevolved.data.LifelongFlags.set(veteran, mark);
        // A death: the respawned body is a new player copied from the old one, as ServerPlayer.restoreFrom does.
        FakePlayer reborn = new FakePlayer(h.getLevel(), profile);
        reborn.restoreFrom(veteran, false);
        h.assertTrue(com.jayptucker.heroesevolved.data.LifelongFlags.has(reborn, mark), "It is still theirs after a death");
        // A mark written before the fix, at the top level, still counts, and moves where a death keeps it.
        FakePlayer old = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "MarkOld"));
        old.getPersistentData().putBoolean(mark, true);
        h.assertTrue(com.jayptucker.heroesevolved.data.LifelongFlags.has(old, mark), "An old mark still counts");
        FakePlayer oldReborn = new FakePlayer(h.getLevel(), old.getGameProfile());
        oldReborn.restoreFrom(old, false);
        h.assertTrue(com.jayptucker.heroesevolved.data.LifelongFlags.has(oldReborn, mark), "...and outlives the next death");
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "guidance")
    public static void hintsAndPreferenceSurviveSavingAndRemainPersonal(GameTestHelper h) {
        var oldSave = GuidanceData.CODEC.parse(JsonOps.INSTANCE, new JsonObject()).getOrThrow();
        h.assertTrue(oldSave.enabled() && oldSave.seen() == 0, "Existing characters start with useful tips enabled");
        var first = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "guide-one"));
        var second = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "guide-two"));
        GuidanceService.apply(first, 0, GuidanceData.Hint.WELCOME.id);
        GuidanceService.apply(first, 0, GuidanceData.Hint.PORTAL.id);
        GuidanceService.apply(first, 1, -1);
        var before = first.getData(ModDataAttachments.GUIDANCE);
        var saved = GuidanceData.CODEC.encodeStart(JsonOps.INSTANCE, before).getOrThrow();
        var loaded = GuidanceData.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow();
        h.assertTrue(loaded.equals(before) && !loaded.enabled() && loaded.hasSeen(GuidanceData.Hint.WELCOME)
                && loaded.hasSeen(GuidanceData.Hint.PORTAL) && !loaded.hasSeen(GuidanceData.Hint.SKILLS),
                "Reconnects preserve both the off switch and individual receipts");
        h.assertTrue(second.getData(ModDataAttachments.GUIDANCE).equals(GuidanceData.empty()), "Another player has their own tips");
        first.setData(ModDataAttachments.GUIDANCE, loaded);
        GuidanceService.apply(first, 2, -1);
        h.assertTrue(first.getData(ModDataAttachments.GUIDANCE).equals(before.enabled(true)), "Enabling tips never forgets the ones already read");
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "guidance")
    public static void duplicateAndInvalidReceiptsCannotCorruptPreferences(GameTestHelper h) {
        var p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "guide-invalid"));
        GuidanceService.apply(p, 0, GuidanceData.Hint.STAMINA.id);
        var expected = p.getData(ModDataAttachments.GUIDANCE);
        GuidanceService.apply(p, 0, GuidanceData.Hint.STAMINA.id);
        for (int id : new int[]{-1, 63, 64, Integer.MIN_VALUE, Integer.MAX_VALUE}) GuidanceService.apply(p, 0, id);
        GuidanceService.apply(p, 99, GuidanceData.Hint.PORTAL.id);
        h.assertTrue(p.getData(ModDataAttachments.GUIDANCE).equals(expected), "Only known hints and operations can change the saved ledger");
        var ids = new HashSet<Integer>();
        for (var hint : GuidanceData.Hint.values())
            h.assertTrue(hint.id >= 0 && hint.id < 63 && ids.add(hint.id), "Save IDs are unique and fit the receipt mask");
        h.succeed();
    }
}

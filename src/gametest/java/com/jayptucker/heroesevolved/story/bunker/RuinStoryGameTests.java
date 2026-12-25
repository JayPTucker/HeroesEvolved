package com.jayptucker.heroesevolved.story.bunker;

import com.jayptucker.heroesevolved.dampener.Nullifier;
import com.jayptucker.heroesevolved.progression.StoryDiscoveries;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * The stories in the overworld ruins: every tale can be found, Claire's days come to each reader in order (her refuge
 * three at a time, the Bennet house her note to her father and the next day), and Noah's Nullifier waits in the bunker.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class RuinStoryGameTests {
    /** A written page holds about this much before it runs off the bottom. */
    private static final int PAGE = 236;

    @GameTest(template = "rewind_empty", timeoutTicks = 40, batch = "ruins.tales")
    public static void everyRuinTaleCanBeFoundAndFitsItsPages(GameTestHelper h) {
        Set<String> found = new HashSet<>();
        for (String table : new HashSet<>(ScatteredRuinsGameTests.KINDS.values()))
            for (int seed = 1; seed <= 200; seed++)
                for (ItemStack item : roll(h, table, null, seed)) {
                    var content = item.get(DataComponents.WRITTEN_BOOK_CONTENT);
                    if (content == null) continue;
                    String title = content.title().raw();
                    h.assertTrue(content.author().equals(StoryDiscoveries.NOTES.get(title)),
                            "Every signed book in a ruin is a story note: " + title + " by " + content.author());
                    h.assertTrue(content.pages().stream().allMatch(page -> page.raw().getString().length() <= PAGE),
                            "Each page of " + title + " fits");
                    found.add(title);
                }
        Set<String> days = new HashSet<>();
        ClaireJournals.DAYS.forEach(day -> days.add(day.title()));
        for (var note : StoryDiscoveries.ORDER)
            if (note.place() == StoryDiscoveries.Place.RUINS && !days.contains(note.title()))
                h.assertTrue(found.contains(note.title()), "The ruins give " + note.title());
        h.assertTrue(found.containsAll(StoryDiscoveries.RUIN_TALES.stream().map(StoryDiscoveries.Note::title).toList()),
                "Every tale turns up somewhere");

        int last = 0;
        for (var day : ClaireJournals.DAYS) {
            h.assertTrue(day.day() > last, "Her days run forward: " + day.title());
            last = day.day();
            h.assertTrue(day.pages().length >= 2 && List.of(day.pages()).stream().allMatch(page -> page.length() <= PAGE),
                    "Each page of " + day.title() + " fits");
            h.assertTrue(StoryDiscoveries.NOTES.get(day.title()) != null
                    && StoryDiscoveries.NOTES.get(day.title()).equals(ClaireJournals.AUTHOR), day.title() + " is a story note");
        }
        h.assertTrue(ClaireJournals.DAYS.stream().anyMatch(day -> day.day() == 1389) && last == 3892,
                "She keeps counting past day 1389, out to day 3892");
        for (ItemStack book : List.of(BunkerLogs.nullifierNote(), BunkerLogs.orientation(), BunkerLogs.lockdown()))
            h.assertTrue(book.get(DataComponents.WRITTEN_BOOK_CONTENT).pages().stream().allMatch(page -> page.raw().getString().length() <= PAGE),
                    "The bunker's books fit their pages");
        h.succeed();
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 40, batch = "ruins.claire")
    public static void claireDaysComeToEachReaderInOrder(GameTestHelper h) {
        FakePlayer reader = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "ClaireReader"));
        List<String> expected = ClaireJournals.DAYS.stream().map(ClaireJournals.Day::title).toList();
        h.assertTrue(ClaireJournals.next(null, 2).equals(ClaireJournals.DAYS.subList(0, 2)), "With nobody opening it, her first days");

        List<String> read = new ArrayList<>();
        for (int visit = 0; read.size() < expected.size(); visit++) {
            h.assertTrue(visit < expected.size(), "Her refuge keeps giving days until there are none left");
            List<ItemStack> days = claireDays(roll(h, "claire_refuge", reader, 11 + visit));
            int left = expected.size() - read.size();
            h.assertTrue(days.size() == Math.min(3, left), "Her refuge holds three of her days: " + titles(days));
            for (ItemStack day : days) {
                read.add(title(day));
                h.assertTrue(StoryDiscoveries.found(reader, day), "Each is a discovery for this reader");
                h.assertTrue(day.has(DataComponents.LORE), "Marked as her log");
            }
        }
        h.assertTrue(read.equals(expected), "Read in order, Day 1 to Day 3892: " + read);
        h.assertTrue(claireDays(roll(h, "claire_refuge", reader, 99)).isEmpty(), "Nothing more once every day is found");

        FakePlayer second = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "ClaireSecond"));
        List<ItemStack> house = roll(h, "bennet_house", second, 5);
        h.assertTrue(house.stream().anyMatch(item -> ClaireJournals.HOME.equals(title(item))), "The Bennet house holds her note to her father");
        List<ItemStack> days = claireDays(house);
        h.assertTrue(days.size() == 1 && title(days.getFirst()).equals("Day 1"), "And her first day, for a new reader: " + titles(days));
        second.getInventory().add(days.getFirst());
        h.assertTrue(title(claireDays(roll(h, "bennet_house", second, 6)).getFirst()).equals("Day 2"),
                "A day already in the pocket is not given twice");

        int ordinary = 0;
        for (int seed = 1; seed <= 100; seed++) ordinary += claireDays(roll(h, "ruins_diner", null, seed)).size();
        h.assertTrue(ordinary >= 40 && ordinary <= 80, "About three ordinary ruins in five hold a day of hers: " + ordinary);
        h.succeed();
    }

    /** Where the Nullifier would go in the bunker as it stands: the first of its places that holds things. */
    private static BlockPos keeps(net.minecraft.server.level.ServerLevel level, BunkerData data) {
        for (String marker : BunkerNullifier.PLACES) for (BlockPos cell : data.layout().marker(marker)) {
            BlockPos pos = data.origin.offset(cell);
            level.getChunkAt(pos);
            if (level.getBlockEntity(pos) instanceof Container) return pos;
        }
        return null;
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 200, batch = "ruins.nullifier")
    public static void noahsNullifierWaitsInTheBunkerOnce(GameTestHelper h) {
        var server = h.getLevel().getServer();
        BunkerData data = BunkerService.ensureBuilt(server);
        var level = server.overworld();
        BlockPos place = keeps(level, data);
        if (place == null) {
            // (Every test in the run shares this one bunker, and some of them blow things up: once in a while its locker
            // is gone by now. What is asked is whether one as it is built has somewhere.)
            data.origin = BunkerBuilder.build(level);
            data.powered = false;
            place = keeps(level, data);
        }
        h.assertTrue(place != null, "The bunker has somewhere to keep it");
        h.assertTrue(!data.layout().marker("gun:nullifier").isEmpty() || data.layout().marker("log:bennet4r").isEmpty(),
                "A bunker with the maintenance room has the floor safe");
        boolean had = data.nullifier;
        Container box = (Container) level.getBlockEntity(place);
        List<ItemStack> before = new ArrayList<>();
        for (int i = 0; i < box.getContainerSize(); i++) before.add(box.getItem(i).copy());
        try {
            for (int i = 0; i < box.getContainerSize(); i++)
                if (Nullifier.is(box.getItem(i)) || "If One Wakes Wrong".equals(title(box.getItem(i)))) box.setItem(i, ItemStack.EMPTY);
            data.nullifier = false;
            h.assertTrue(BunkerNullifier.stock(level, data), "It is put down");
            h.assertTrue(data.nullifier, "Remembered");
            h.assertTrue(!BunkerNullifier.stock(level, data), "Once");
            ItemStack gun = ItemStack.EMPTY, note = ItemStack.EMPTY;
            for (int i = 0; i < box.getContainerSize(); i++) {
                if (Nullifier.is(box.getItem(i))) gun = box.getItem(i);
                if ("If One Wakes Wrong".equals(title(box.getItem(i)))) note = box.getItem(i);
            }
            h.assertTrue(!gun.isEmpty() && Nullifier.rounds(gun) == BunkerNullifier.ROUNDS, "A Nullifier with one magazine left: " + gun);
            h.assertTrue(!note.isEmpty() && "N. Bennet".equals(note.get(DataComponents.WRITTEN_BOOK_CONTENT).author()),
                    "With Noah's note beside it");
            h.assertTrue(StoryDiscoveries.NOTES.get("If One Wakes Wrong").equals("N. Bennet"), "His note is a discovery");
            h.succeed();
        } finally {
            for (int i = 0; i < before.size(); i++) box.setItem(i, before.get(i));
            data.nullifier = had || data.nullifier;
        }
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 200, batch = "ruins.logs")
    public static void oldBunkerBooksAreReworded(GameTestHelper h) {
        var server = h.getLevel().getServer();
        BunkerData data = BunkerService.ensureBuilt(server);
        var level = server.overworld();
        BlockPos at = data.origin.offset(data.layout().orientation());
        level.getChunkAt(at);
        for (BlockPos cell : data.layout().marker("log:lockdown")) level.getChunkAt(data.origin.offset(cell));
        ItemStack old = BunkerLogs.book("Stasis Wing: Orientation", "Dr. M. Suresh", "Old wording.");
        int had = data.logs;
        ItemStack[] saved = {ItemStack.EMPTY};
        int[] slot = {-1};
        try {
            if (level.getBlockEntity(at) instanceof LecternBlockEntity lectern) {
                saved[0] = lectern.getBook().copy();
                lectern.setBook(old.copy());
            } else if (level.getBlockEntity(at) instanceof Container box) {
                for (int i = 0; i < box.getContainerSize() && slot[0] < 0; i++)
                    if ("Stasis Wing: Orientation".equals(title(box.getItem(i))) || box.getItem(i).isEmpty()) slot[0] = i;
                h.assertTrue(slot[0] >= 0, "Room for the book");
                saved[0] = box.getItem(slot[0]).copy();
                box.setItem(slot[0], old.copy());
            } else throw new IllegalStateException("No orientation book holder at " + at);
            data.logs = 0;
            BunkerNullifier.rewordLogs(level, data);
            h.assertTrue(data.logs == BunkerNullifier.LOGS, "Reworded once");
            ItemStack now = level.getBlockEntity(at) instanceof LecternBlockEntity lectern ? lectern.getBook()
                    : ((Container) level.getBlockEntity(at)).getItem(slot[0]);
            var pages = now.get(DataComponents.WRITTEN_BOOK_CONTENT).pages();
            h.assertTrue(pages.size() == 4 && pages.getLast().raw().getString().contains("through the airlock"),
                    "The old orientation now says the way up: " + pages.getLast().raw().getString());
            h.succeed();
        } finally {
            if (level.getBlockEntity(at) instanceof LecternBlockEntity lectern) lectern.setBook(saved[0]);
            else if (level.getBlockEntity(at) instanceof Container box && slot[0] >= 0) box.setItem(slot[0], saved[0]);
            data.logs = Math.max(had, data.logs);
        }
    }

    private static List<ItemStack> roll(GameTestHelper h, String table, ServerPlayer opener, long seed) {
        var loot = h.getLevel().getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE,
                ResourceLocation.fromNamespaceAndPath("heroesevolved", "chests/" + table)));
        var params = new LootParams.Builder(h.getLevel())
                .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(h.absolutePos(BlockPos.ZERO)))
                .withOptionalParameter(LootContextParams.THIS_ENTITY, opener)
                .create(LootContextParamSets.CHEST);
        return loot.getRandomItems(params, seed);
    }

    private static List<ItemStack> claireDays(List<ItemStack> items) {
        return items.stream().filter(item -> item.is(Items.WRITTEN_BOOK) && title(item).startsWith("Day ")
                && ClaireJournals.AUTHOR.equals(item.get(DataComponents.WRITTEN_BOOK_CONTENT).author())).toList();
    }

    private static String title(ItemStack stack) {
        var content = stack.get(DataComponents.WRITTEN_BOOK_CONTENT);
        return content == null ? "" : content.title().raw();
    }

    private static List<String> titles(List<ItemStack> books) { return books.stream().map(RuinStoryGameTests::title).toList(); }
}

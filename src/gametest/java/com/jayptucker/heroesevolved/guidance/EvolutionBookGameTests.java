package com.jayptucker.heroesevolved.guidance;

import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.story.bunker.BunkerBuilder;
import com.jayptucker.heroesevolved.story.bunker.BunkerData;
import com.jayptucker.heroesevolved.story.bunker.BunkerLogs;
import com.jayptucker.heroesevolved.story.bunker.BunkerRadios;
import com.jayptucker.heroesevolved.story.bunker.BunkerService;
import com.jayptucker.heroesevolved.story.bunker.EvolutionBooks;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Activating Evolution, the guide as a book: where its copies are found, Claire's own, and the one handed to veterans. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class EvolutionBookGameTests {
    @GameTest(template = "rewind_empty", timeoutTicks = 40, batch = "guidance.book")
    public static void theBunkerOwesSeveralCopiesAndOneForEverySleeper(GameTestHelper h) {
        h.assertTrue(EvolutionBooks.owed(0) == EvolutionBooks.SEVERAL && EvolutionBooks.owed(1) == EvolutionBooks.SEVERAL,
                "Several copies even before anyone wakes");
        h.assertTrue(EvolutionBooks.owed(EvolutionBooks.SEVERAL + 2) == EvolutionBooks.SEVERAL + 2, "Then one for every sleeper");
        ItemStack claire = EvolutionBookItem.claires();
        h.assertTrue(EvolutionBookItem.claires(claire) && !EvolutionBookItem.claires(EvolutionBookItem.copies(1)),
                "Claire's copy is told apart from the others");
        h.assertTrue(!ItemStack.isSameItemSameComponents(claire, EvolutionBookItem.copies(1)), "So it never stacks with them");
        h.succeed();
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 200, batch = "guidance.book.bunker")
    public static void sleepersFindCopiesInTheRecordsChest(GameTestHelper h) {
        var server = h.getLevel().getServer();
        BunkerData data = BunkerService.ensureBuilt(server);
        BlockPos chest = BunkerRadios.chest(data);
        h.assertTrue(chest != null, "The bunker has a Records supply chest");
        var level = server.overworld();
        level.getChunkAt(chest);
        EvolutionBooks.stock(level, data);
        h.assertTrue(data.books == EvolutionBooks.owed(BunkerRadios.players(data)),
                "Stocked for everyone so far: " + data.books + " for " + BunkerRadios.players(data));
        h.assertTrue(count(level.getBlockEntity(chest)) >= EvolutionBooks.SEVERAL, "Several copies are in the chest");
        List<UUID> added = new ArrayList<>();
        try {
            int before = data.books, inChest = count(level.getBlockEntity(chest));
            int more = Math.max(0, EvolutionBooks.SEVERAL - BunkerRadios.players(data)) + 2;
            for (int i = 0; i < more; i++) {
                UUID id = UUID.randomUUID();
                added.add(id);
                data.counted.add(id);
            }
            int given = EvolutionBooks.stock(level, data);
            h.assertTrue(given == data.books - before && data.books == EvolutionBooks.owed(BunkerRadios.players(data)),
                    "More sleepers past the first few, a copy each: " + before + " -> " + data.books);
            h.assertTrue(count(level.getBlockEntity(chest)) == inChest + given, "They are in the chest");
            h.assertTrue(EvolutionBooks.stock(level, data) == 0, "Nothing more is owed");
            h.succeed();
        } finally {
            data.counted.removeAll(added);
        }
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 200, batch = "guidance.book.claire")
    public static void claireLeftHerCopyOnceBesideHerNote(GameTestHelper h) {
        var server = h.getLevel().getServer();
        BunkerData data = BunkerService.ensureBuilt(server);
        var level = server.overworld();
        BlockPos at = BunkerBuilder.claireLectern(data);
        level.getChunkAt(at);
        BunkerBuilder.releaseClaire(level, data);
        boolean had = data.claireBook;
        data.claireBook = false;
        try {
            if (!(level.getBlockEntity(at) instanceof ChestBlockEntity box)) {
                h.succeed();   // an older bunker keeps her note on a lectern; the copy goes on the floor there
                return;
            }
            for (int i = 0; i < box.getContainerSize(); i++) if (EvolutionBookItem.claires(box.getItem(i))) box.setItem(i, ItemStack.EMPTY);
            h.assertTrue(EvolutionBooks.claire(level, data), "Her copy is left beside Pod 14");
            h.assertTrue(!EvolutionBooks.claire(level, data), "Once");
            int slot = -1;
            for (int i = 0; i < box.getContainerSize(); i++) if (EvolutionBookItem.claires(box.getItem(i))) slot = i;
            h.assertTrue(slot >= 0, "It is in the chest with her note");
            // Taking her note brings it back, though the book still shares the chest.
            box.setItem(13, ItemStack.EMPTY);
            BunkerBuilder.releaseClaire(level, data);
            h.assertTrue(box.getItem(13).is(Items.WRITTEN_BOOK), "Her note comes back while her copy is still there");
            h.assertTrue(BunkerLogs.claireNote().get(net.minecraft.core.component.DataComponents.WRITTEN_BOOK_CONTENT).pages().stream()
                    .anyMatch(page -> page.raw().getString().contains("Activating Evolution")), "Her note tells you about the book");
            h.succeed();
        } finally {
            data.claireBook = had || data.claireBook;
        }
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 40, batch = "guidance.book.veteran")
    public static void onlyThoseWhoWokeBeforeTheBookAreHandedOne(GameTestHelper h) {
        var level = h.getLevel();
        FakePlayer newcomer = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "BookNewcomer"));
        FakePlayer veteran = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "BookVeteran"));
        veteran.setData(ModDataAttachments.BUNKER_AWOKEN, true);
        boolean enabled = com.jayptucker.heroesevolved.config.HeroesEvolvedConfig.COMMON.bunkerEnabled.get();
        h.assertTrue(!enabled || !EvolutionBooks.veteran(newcomer), "A new player finds theirs in the bunker");
        h.assertTrue(EvolutionBooks.veteran(veteran), "Someone who woke before the book is handed one");
        h.assertTrue(veteran.getInventory().countItem(ModItems.ACTIVATING_EVOLUTION.get()) == 1, "In their pocket");
        h.assertTrue(!EvolutionBooks.veteran(veteran) && !EvolutionBooks.veteran(newcomer), "Once each");
        h.succeed();
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 40, batch = "guidance.book.after_death")
    public static void dyingDoesNotHandOutAnotherCopy(GameTestHelper h) {
        var level = h.getLevel();
        GameProfile profile = new GameProfile(UUID.randomUUID(), "BookDier");
        FakePlayer veteran = new FakePlayer(level, profile);
        veteran.setData(ModDataAttachments.BUNKER_AWOKEN, true);
        h.assertTrue(EvolutionBooks.veteran(veteran), "Handed one at the first login");
        // A death: the respawned body is a new player copied from the old one, as ServerPlayer.restoreFrom does.
        FakePlayer reborn = new FakePlayer(level, profile);
        reborn.restoreFrom(veteran, false);
        h.assertTrue(!EvolutionBooks.veteran(reborn), "Dying and logging in again hands out no second copy");
        // A mark written before the fix, at the top level, still counts, and moves where a death keeps it.
        FakePlayer old = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "BookOldMark"));
        old.getPersistentData().putBoolean(EvolutionBooks.SETTLED, true);
        h.assertTrue(com.jayptucker.heroesevolved.data.LifelongFlags.has(old, EvolutionBooks.SETTLED), "An old mark still counts");
        FakePlayer oldReborn = new FakePlayer(level, old.getGameProfile());
        oldReborn.restoreFrom(old, false);
        h.assertTrue(com.jayptucker.heroesevolved.data.LifelongFlags.has(oldReborn, EvolutionBooks.SETTLED), "...and outlives the next death");
        h.succeed();
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 40, batch = "guidance.book.recipe")
    public static void aCopyIsMadeFromABookAndAnInkSac(GameTestHelper h) {
        var input = CraftingInput.of(2, 1, List.of(new ItemStack(Items.BOOK), new ItemStack(Items.INK_SAC)));
        var made = h.getLevel().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, h.getLevel())
                .map(recipe -> recipe.value().assemble(input, h.getLevel().registryAccess())).orElse(ItemStack.EMPTY);
        h.assertTrue(made.is(ModItems.ACTIVATING_EVOLUTION.get()) && !EvolutionBookItem.claires(made), "A book and an ink sac make an ordinary copy: " + made);
        h.succeed();
    }

    private static int count(Object box) {
        if (!(box instanceof Container c)) return -1;
        int n = 0;
        for (int i = 0; i < c.getContainerSize(); i++)
            if (c.getItem(i).is(ModItems.ACTIVATING_EVOLUTION.get())) n += c.getItem(i).getCount();
        return n;
    }
}

package com.jayptucker.heroesevolved.guidance;

import com.jayptucker.heroesevolved.registry.ModItems;
import com.mojang.authlib.GameProfile;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

/** Activating Evolution, the guide as a book: the copy everybody is handed once, Claire's own, and the recipe. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class EvolutionBookGameTests {
    @GameTest(template = "rewind_empty", timeoutTicks = 40, batch = "guidance.book")
    public static void everybodyIsHandedACopyOnce(GameTestHelper h) {
        FakePlayer newcomer = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "BookNewcomer"));
        h.assertTrue(EvolutionBooks.hand(newcomer) && newcomer.getInventory().countItem(ModItems.ACTIVATING_EVOLUTION.get()) == 1, "A newcomer has one in their pocket");
        h.assertTrue(!EvolutionBooks.hand(newcomer) && newcomer.getInventory().countItem(ModItems.ACTIVATING_EVOLUTION.get()) == 1, "Once each");
        ItemStack claire = EvolutionBookItem.claires();
        h.assertTrue(EvolutionBookItem.claires(claire) && !EvolutionBookItem.claires(EvolutionBookItem.copies(1)),
                "Claire's copy is told apart from the others");
        h.assertTrue(!ItemStack.isSameItemSameComponents(claire, EvolutionBookItem.copies(1)), "So it never stacks with them");
        h.succeed();
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 40, batch = "guidance.book.after_death")
    public static void dyingDoesNotHandOutAnotherCopy(GameTestHelper h) {
        var level = h.getLevel();
        GameProfile profile = new GameProfile(UUID.randomUUID(), "BookDier");
        FakePlayer veteran = new FakePlayer(level, profile);
        h.assertTrue(EvolutionBooks.hand(veteran), "Handed one at the first login");
        // A death: the respawned body is a new player copied from the old one, as ServerPlayer.restoreFrom does.
        FakePlayer reborn = new FakePlayer(level, profile);
        reborn.restoreFrom(veteran, false);
        h.assertTrue(!EvolutionBooks.hand(reborn), "Dying and logging in again hands out no second copy");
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

}

package com.jayptucker.heroesevolved.compat.jei;

import com.jayptucker.heroesevolved.formula.CentrifugeBlockEntity;
import com.jayptucker.heroesevolved.formula.CentrifugeMenu;
import com.jayptucker.heroesevolved.formula.SynthesisStationMenu;
import com.jayptucker.heroesevolved.hazard.SuitFabricatorMenu;
import com.jayptucker.heroesevolved.hazard.SuitItems;
import com.jayptucker.heroesevolved.hazard.SuitPatterns;
import com.jayptucker.heroesevolved.registry.ModMenus;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.ingredient.IRecipeSlotView;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandler;
import mezz.jei.api.recipe.transfer.IRecipeTransferInfo;
import mezz.jei.api.registration.IRecipeTransferRegistration;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;

import java.util.List;
import java.util.Optional;
import java.util.function.BiFunction;

/** JEI's + button on our machines. */
final class JeiTransfers {
    private JeiTransfers() {}

    static void register(IRecipeTransferRegistration registration) {
        registration.addRecipeTransferHandler(new Bench(), JeiCategories.FABRICATOR);
        registration.addRecipeTransferHandler(new Into<>(CentrifugeMenu.class, ModMenus.CENTRIFUGE.get(), JeiCategories.CENTRIFUGE, CentrifugeBlockEntity.SIZE,
                (menu, spin) -> spin.with().isEmpty() ? List.of(menu.getSlot(CentrifugeBlockEntity.INPUT))
                        : List.of(menu.getSlot(CentrifugeBlockEntity.INPUT), menu.getSlot(CentrifugeBlockEntity.BOOK))));
        registration.addRecipeTransferHandler(new Into<>(SynthesisStationMenu.class, ModMenus.SYNTHESIS_STATION.get(), JeiCategories.SYNTHESIS, 5,
                (menu, brew) -> menu.slots.subList(0, 4)));
    }

    /** A machine whose materials go into {@code into}, in the order of its page's inputs, from the player's slots after its own {@code machine}. */
    private record Into<C extends AbstractContainerMenu, R>(Class<C> menu, MenuType<C> type, RecipeType<R> recipe, int machine, BiFunction<C, R, List<Slot>> into)
            implements IRecipeTransferInfo<C, R> {
        @Override public Class<? extends C> getContainerClass() { return menu; }
        @Override public Optional<MenuType<C>> getMenuType() { return Optional.of(type); }
        @Override public RecipeType<R> getRecipeType() { return recipe; }
        @Override public boolean canHandle(C menu, R recipe) { return true; }
        @Override public List<Slot> getRecipeSlots(C menu, R recipe) { return into.apply(menu, recipe); }
        @Override public List<Slot> getInventorySlots(C menu, R recipe) { return menu.slots.subList(machine, machine + 36); }
    }

    /**
     * The Suit Fabricator's: one click picks the piece on the bench and sets out its materials ({@link SuitFabricatorMenu#FILL}), as
     * the arrow on its own screen does. Short of something, it still picks the piece and sets out the rest, and marks what is short.
     */
    private static final class Bench implements IRecipeTransferHandler<SuitFabricatorMenu, SuitPatterns.Pattern> {
        @Override public Class<? extends SuitFabricatorMenu> getContainerClass() { return SuitFabricatorMenu.class; }
        @Override public Optional<MenuType<SuitFabricatorMenu>> getMenuType() { return Optional.of(SuitItems.FABRICATOR_MENU.get()); }
        @Override public RecipeType<SuitPatterns.Pattern> getRecipeType() { return JeiCategories.FABRICATOR; }

        @Override public IRecipeTransferError transferRecipe(SuitFabricatorMenu menu, SuitPatterns.Pattern pattern, IRecipeSlotsView slots, Player player, boolean max, boolean go) {
            if (go) {
                Minecraft.getInstance().gameMode.handleInventoryButtonClick(menu.containerId, SuitFabricatorMenu.FILL + SuitPatterns.index(pattern));
                return null;
            }
            List<IRecipeSlotView> in = slots.getSlotViews(RecipeIngredientRole.INPUT);
            List<IRecipeSlotView> missing = menu.missing(player, pattern).stream().filter(i -> i < in.size()).map(in::get).toList();
            return missing.isEmpty() ? null : new Short(missing);
        }
    }

    /** Something is short, but the button works. */
    private record Short(List<IRecipeSlotView> missing) implements IRecipeTransferError {
        @Override public Type getType() { return Type.COSMETIC; }
        @Override public void showError(GuiGraphics g, int mouseX, int mouseY, IRecipeSlotsView slots, int x, int y) {
            g.pose().pushPose();
            g.pose().translate(x, y, 0);
            for (IRecipeSlotView slot : missing) slot.drawHighlight(g, 0x66FF0000);
            g.pose().popPose();
        }
        @Override public void getTooltip(ITooltipBuilder tooltip) {
            tooltip.add(Component.translatable("jei.heroesevolved.fabricator.short").withStyle(ChatFormatting.RED));
        }
        @Override public int getMissingCountHint() { return missing.size(); }
    }
}

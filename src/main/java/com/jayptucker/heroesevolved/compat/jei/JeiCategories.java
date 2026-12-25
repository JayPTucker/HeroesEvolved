package com.jayptucker.heroesevolved.compat.jei;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.formula.CentrifugeBlockEntity;
import com.jayptucker.heroesevolved.hazard.SuitFabricatorBlockEntity;
import com.jayptucker.heroesevolved.hazard.SuitItems;
import com.jayptucker.heroesevolved.hazard.SuitPatterns;
import com.jayptucker.heroesevolved.helix.CoronaCellItem;
import com.jayptucker.heroesevolved.helix.MachinePower;
import com.jayptucker.heroesevolved.ore.Brews;
import com.jayptucker.heroesevolved.registry.ModItems;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Unit;
import net.minecraft.world.item.ItemStack;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * The three machines JEI can't read on its own. Each recipe list comes from the machine's own rules
 * ({@link SuitPatterns}, {@link CentrifugeBlockEntity#spins}, {@link Brews}), so JEI can never show a recipe the machine wouldn't
 * make. A page's inputs stand in the order of the machine's own slots, which the + button counts on; the Corona Cell is a catalyst,
 * so the button never asks for one.
 */
final class JeiCategories {
    static final RecipeType<SuitPatterns.Pattern> FABRICATOR = RecipeType.create(HeroesEvolved.MOD_ID, "suit_fabricator", SuitPatterns.Pattern.class);
    static final RecipeType<CentrifugeBlockEntity.Spin> CENTRIFUGE = RecipeType.create(HeroesEvolved.MOD_ID, "centrifuge", CentrifugeBlockEntity.Spin.class);
    static final RecipeType<Brew> SYNTHESIS = RecipeType.create(HeroesEvolved.MOD_ID, "synthesis", Brew.class);

    private JeiCategories() {}

    static List<CentrifugeBlockEntity.Spin> spins() { return CentrifugeBlockEntity.spins(Objects.requireNonNull(Minecraft.getInstance().level)); }

    /** A Synthesis Station brew: three bottles and one ingredient, on RF and a Corona Cell. */
    record Brew(ItemStack bottle, ItemStack ingredient, ItemStack result, int ticks) {
        static List<Brew> all() {
            List<Brew> brews = new ArrayList<>();
            for (Brews.Brew brew : Brews.all())
                for (ItemStack bottle : brew.bottle().getItems()) for (ItemStack with : brew.with().getItems())
                    brews.add(new Brew(bottle, with, brew.of(bottle, with), brew.ticks()));
            return brews;
        }
    }

    /** What every category shares: its type, title, icon and size. */
    private abstract static class Base<T> implements IRecipeCategory<T> {
        private final RecipeType<T> type;
        private final Component title;
        private final IDrawable icon;
        private final int width, height;

        Base(IGuiHelper gui, RecipeType<T> type, String key, ItemStack icon, int width, int height) {
            this.type = type;
            this.title = Component.translatable("jei.heroesevolved.category." + key);
            this.icon = gui.createDrawableItemStack(icon);
            this.width = width;
            this.height = height;
        }

        @Override public RecipeType<T> getRecipeType() { return type; }
        @Override public Component getTitle() { return title; }
        @Override public IDrawable getIcon() { return icon; }
        @Override public int getWidth() { return width; }
        @Override public int getHeight() { return height; }

        /** The Corona Cell at the foot, with how long one job takes and what it costs beside it. */
        final void cell(IRecipeLayoutBuilder builder, MachinePower.Spec spec) {
            if (spec.corona() > 0) builder.addSlot(RecipeIngredientRole.CATALYST, 1, height - 17).setStandardSlotBackground().addItemStack(CoronaCellItem.full());
        }

        final void cost(IRecipeExtrasBuilder builder, MachinePower.Spec spec, int ticks) {
            String time = ticks % 1200 == 0 ? "minutes" : "seconds";
            builder.addText(List.of(Component.translatable("jei.heroesevolved." + time, ticks / (ticks % 1200 == 0 ? 1200 : 20)).withStyle(ChatFormatting.DARK_GRAY),
                    Component.translatable("jei.heroesevolved.machine_cost" + (spec.corona() == 0 ? ".rf" : ""), NumberFormat.getIntegerInstance(Locale.ROOT).format(spec.perJob(ticks)), spec.corona())
                            .withStyle(ChatFormatting.DARK_GRAY)), width - 22, 20).setPosition(spec.corona() > 0 ? 22 : 2, height - 18);
        }
    }

    /**
     * The Suit Fabricator: up to six materials in any order (shown in a 3 × 2 grid) and the piece it makes. A material that can be
     * many things (lead ingots from any mod) goes through them all. The linings and the repair go through every piece in the pack,
     * each with its own result beside it, and looked up from one piece they show that one.
     */
    static final class Fabricator extends Base<SuitPatterns.Pattern> {
        Fabricator(IGuiHelper gui) { super(gui, FABRICATOR, "suit_fabricator", new ItemStack(SuitItems.SUIT_FABRICATOR_ITEM.get()), 132, 64); }

        @Override public void setRecipe(IRecipeLayoutBuilder builder, SuitPatterns.Pattern pattern, IFocusGroup focuses) {
            List<SuitPatterns.Need> needs = pattern.needs();
            SuitPatterns.Need base = needs.getFirst().base() ? needs.getFirst() : null;
            boolean repairs = pattern.id.equals("repair"), brings = repairs || pattern.id.startsWith("lining_");
            List<ItemStack> pieces = brings ? base.shown().get() : List.of(), out = new ArrayList<>(), mends = new ArrayList<>();
            for (ItemStack piece : pieces) {
                ItemStack made = piece.copy();
                if (repairs) {
                    made.setDamageValue(0);
                    mends.add(SuitPatterns.materials(piece).getFirst());
                } else made.set(ModItems.LEAD_LINED.get(), Unit.INSTANCE);
                out.add(made);
            }
            List<IRecipeSlotBuilder> in = new ArrayList<>();
            for (int i = 0; i < SuitFabricatorBlockEntity.INPUTS; i++) {
                IRecipeSlotBuilder slot = builder.addInputSlot(1 + i % 3 * 18, 3 + i / 3 * 18).setStandardSlotBackground();
                in.add(slot);
                if (i >= needs.size()) continue;
                SuitPatterns.Need need = needs.get(i);
                slot.addItemStacks(repairs && i == 1 ? mends : need.shown().get().stream().map(stack -> stack.copyWithCount(need.count())).toList());
            }
            IRecipeSlotBuilder made = builder.addOutputSlot(104, 13).setOutputSlotBackground().addItemStacks(brings ? out : List.of(pattern.make()));
            if (base != null) made.addRichTooltipCallback((slot, tooltip) -> tooltip.add(
                    Component.translatable("jei.heroesevolved.fabricator.keeps").withStyle(ChatFormatting.GRAY)));
            if (repairs) builder.createFocusLink(in.get(0), in.get(1), made);
            else if (brings) builder.createFocusLink(in.get(0), made);
            builder.setShapeless(116, 0);
            cell(builder, pattern.cost());
        }

        @Override public void createRecipeExtras(IRecipeExtrasBuilder builder, SuitPatterns.Pattern pattern, IFocusGroup focuses) {
            builder.addAnimatedRecipeArrowWidget(SuitFabricatorBlockEntity.PRESS_TICKS).setPosition(65, 13);
            cost(builder, pattern.cost(), SuitFabricatorBlockEntity.PRESS_TICKS);
        }

        @Override public ResourceLocation getRegistryName(SuitPatterns.Pattern pattern) {
            return ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "suit_fabricator/" + pattern.id);
        }
    }

    /**
     * The Centrifuge: what goes in, what has to lie beside it, and what comes out. Loose things (sand, gravel, ash) make one of several,
     * each with how often under it. Enchantments show every one there is, with the thing it came off, which is kept.
     */
    static final class Centrifuge extends Base<CentrifugeBlockEntity.Spin> {
        private static final int OUT = 74, STEP = 24;

        Centrifuge(IGuiHelper gui) { super(gui, CENTRIFUGE, "centrifuge", new ItemStack(ModItems.CENTRIFUGE.get()), 168, 58); }

        @Override public void setRecipe(IRecipeLayoutBuilder builder, CentrifugeBlockEntity.Spin spin, IFocusGroup focuses) {
            IRecipeSlotBuilder in = builder.addInputSlot(1, 7).setStandardSlotBackground();
            if (!spin.with().isEmpty()) builder.addInputSlot(21, 7).setStandardSlotBackground().addItemStack(spin.with());
            if (spin.keeps()) {
                List<CentrifugeBlockEntity.Spin> pulls = CentrifugeBlockEntity.pulls(Objects.requireNonNull(Minecraft.getInstance().level));
                IRecipeSlotBuilder book = builder.addOutputSlot(OUT, 7).setStandardSlotBackground(), kept = builder.addOutputSlot(OUT + STEP, 7).setStandardSlotBackground();
                in.addItemStacks(pulls.stream().map(CentrifugeBlockEntity.Spin::in).toList());
                book.addItemStacks(pulls.stream().map(p -> p.finds().getFirst().makes()).toList());
                kept.addItemStacks(pulls.stream().map(p -> CentrifugeBlockEntity.plain(p.in())).toList());
                kept.addRichTooltipCallback((slot, tooltip) -> tooltip.add(Component.translatable("jei.heroesevolved.centrifuge.kept").withStyle(ChatFormatting.GRAY)));
                builder.createFocusLink(in, book, kept);
            } else {
                in.addItemStack(spin.in());
                List<CentrifugeBlockEntity.Find> finds = spin.finds();
                for (int i = 0; i < finds.size(); i++) {
                    CentrifugeBlockEntity.Find find = finds.get(i);
                    IRecipeSlotBuilder out = builder.addOutputSlot(OUT + i * STEP, 7).setStandardSlotBackground().addItemStack(find.makes());
                    if (find.chance() < 100) out.addRichTooltipCallback((slot, tooltip) -> tooltip.add(
                            Component.translatable("jei.heroesevolved.centrifuge.chance", find.chance()).withStyle(ChatFormatting.GRAY)));
                }
            }
            cell(builder, spin.cost());
        }

        @Override public void createRecipeExtras(IRecipeExtrasBuilder builder, CentrifugeBlockEntity.Spin spin, IFocusGroup focuses) {
            builder.addAnimatedRecipeArrowWidget(spin.ticks()).setPosition(43, 7);
            List<CentrifugeBlockEntity.Find> finds = spin.finds();
            if (finds.size() > 1) for (int i = 0; i < finds.size(); i++)
                builder.addText(Component.literal(finds.get(i).chance() + "%").withStyle(ChatFormatting.DARK_GRAY), STEP, 9)
                        .setPosition(OUT - 4 + i * STEP, 26).alignHorizontalCenter();
            cost(builder, spin.cost(), spin.ticks());
        }

        @Override public ResourceLocation getRegistryName(CentrifugeBlockEntity.Spin spin) {
            return ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "centrifuge/" + (spin.keeps() ? "enchantments"
                    : BuiltInRegistries.ITEM.getKey(spin.in().getItem()).toString().replace(':', '_')));
        }
    }

    /** The Synthesis Station: the reagent over the three vials it turns, all three out again. */
    static final class Synthesis extends Base<Brew> {
        Synthesis(IGuiHelper gui) { super(gui, SYNTHESIS, "synthesis", new ItemStack(ModItems.SYNTHESIS_STATION.get()), 142, 64); }

        @Override public void setRecipe(IRecipeLayoutBuilder builder, Brew brew, IFocusGroup focuses) {
            for (int i = 0; i < 3; i++) builder.addInputSlot(1 + i * 18, 23).setStandardSlotBackground().addItemStack(brew.bottle());
            builder.addInputSlot(19, 1).setStandardSlotBackground().addItemStack(brew.ingredient());
            for (int i = 0; i < 3; i++) builder.addOutputSlot(88 + i * 18, 23).setStandardSlotBackground().addItemStack(brew.result());
            cell(builder, MachinePower.SYNTHESIS);
        }

        @Override public void createRecipeExtras(IRecipeExtrasBuilder builder, Brew brew, IFocusGroup focuses) {
            builder.addAnimatedRecipeArrowWidget(brew.ticks()).setPosition(59, 23);
            cost(builder, MachinePower.SYNTHESIS, brew.ticks());
        }

        @Override public ResourceLocation getRegistryName(Brew brew) {
            boolean dyed = brew.result().has(DataComponents.POTION_CONTENTS);
            return ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "synthesis/" + BuiltInRegistries.ITEM.getKey(brew.result().getItem()).getPath()
                    + (dyed ? "_potion" : brew.result().getCount() > 1 ? "_grown" : ""));
        }
    }
}

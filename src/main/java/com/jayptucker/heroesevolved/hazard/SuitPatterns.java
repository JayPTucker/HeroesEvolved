package com.jayptucker.heroesevolved.hazard;

import com.jayptucker.heroesevolved.helix.HelixItems;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;

import java.util.List;
import java.util.function.Supplier;

/**
 * What the Suit Fabricator makes and from what. Each pattern takes its materials from the bench's six input slots in any
 * order; anything else left in them stays.
 * <ul>
 *   <li><b>Radiation suit:</b> a leather garment lined with lead and sealed with slime (standing in for rubber). The
 *   hood adds a leaded-glass visor and a respirator filter.</li>
 *   <li><b>Velocity suit:</b> aramid weave over fired ceramic plates, with a lead lining. The cowl's lenses are leaded
 *   glass.</li>
 *   <li><b>Eclipse armour</b> (Trello #247): Helix Plates laid over a netherite piece, which carries its enchantments,
 *   name and wear into the new piece (its trim does not fit the plates and comes off). Two plates for the helm and the
 *   boots, four for the cuirass and the greaves: a set is a netherite set, twelve Blocks of Helixite and 48 lead.</li>
 * </ul>
 */
public final class SuitPatterns {
    /**
     * One material: what counts, how many, and what to draw for it. A {@code base} is the piece the pattern is laid
     * over: what it carries (enchantments, a name, wear) passes into the result.
     */
    public record Need(Ingredient ingredient, int count, Supplier<ItemStack> icon, boolean base) {
        public Need(Ingredient ingredient, int count, Supplier<ItemStack> icon) { this(ingredient, count, icon, false); }
    }

    public record Pattern(String id, Supplier<? extends Item> result, List<Need> needs) {
        /** The piece as it is shown (a pattern button, JEI). */
        public ItemStack make() { return new ItemStack(result.get()); }

        /** The piece pressed from {@code input}: laid over a base, it keeps what the base carried. */
        public ItemStack make(Container input) {
            for (Need need : needs) {
                if (!need.base) continue;
                for (int i = 0; i < input.getContainerSize(); i++) {
                    ItemStack stack = input.getItem(i);
                    if (stack.isEmpty() || !need.ingredient.test(stack)) continue;
                    ItemStack piece = stack.transmuteCopy(result.get(), 1);
                    piece.remove(DataComponents.TRIM);
                    return piece;
                }
            }
            return make();
        }

        /** Are all its materials in {@code input}? */
        public boolean matches(Container input) {
            for (Need need : needs) if (count(input, need.ingredient) < need.count) return false;
            return true;
        }

        /** Takes its materials out of {@code input}. */
        public void consume(Container input) {
            for (Need need : needs) {
                int left = need.count;
                for (int i = 0; i < input.getContainerSize() && left > 0; i++) {
                    ItemStack stack = input.getItem(i);
                    if (stack.isEmpty() || !need.ingredient.test(stack)) continue;
                    int take = Math.min(left, stack.getCount());
                    input.removeItem(i, take);
                    left -= take;
                }
            }
        }
    }

    private static int count(Container input, Ingredient ingredient) {
        int n = 0;
        for (int i = 0; i < input.getContainerSize(); i++) {
            ItemStack stack = input.getItem(i);
            if (!stack.isEmpty() && ingredient.test(stack)) n += stack.getCount();
        }
        return n;
    }

    private static Need lead(int n) { return new Need(Ingredient.of(SuitMaterials.LEAD_INGOTS), n, () -> new ItemStack(SuitItems.LEAD_INGOT.get())); }
    private static Need of(Item item, int n) { return new Need(Ingredient.of(item), n, () -> new ItemStack(item)); }
    private static Need of(Supplier<? extends Item> item, int n) {
        return new Need(Ingredient.of(item.get()), n, () -> new ItemStack(item.get()));
    }

    private static Need base(Item item) { return new Need(Ingredient.of(item), 1, () -> new ItemStack(item), true); }
    private static Need plates(int n) { return of(HelixItems.HELIX_PLATE, n); }

    private static List<Pattern> all;

    /** The twelve patterns, radiation suit first, then the velocity suit and the Eclipse armour, each head to foot. */
    public static List<Pattern> all() {
        if (all == null) all = List.of(
                new Pattern("radiation_hood", SuitItems.RADIATION_HOOD, List.of(of(Items.LEATHER_HELMET, 1), lead(2),
                        of(SuitItems.LEADED_GLASS_ITEM, 1), of(SuitItems.RESPIRATOR_FILTER, 1), of(Items.SLIME_BALL, 1))),
                new Pattern("radiation_coat", SuitItems.RADIATION_COAT, List.of(of(Items.LEATHER_CHESTPLATE, 1), lead(4), of(Items.SLIME_BALL, 2))),
                new Pattern("radiation_trousers", SuitItems.RADIATION_TROUSERS, List.of(of(Items.LEATHER_LEGGINGS, 1), lead(3), of(Items.SLIME_BALL, 1))),
                new Pattern("radiation_boots", SuitItems.RADIATION_BOOTS, List.of(of(Items.LEATHER_BOOTS, 1), lead(2), of(Items.SLIME_BALL, 1))),
                new Pattern("velocity_cowl", SuitItems.VELOCITY_COWL, List.of(of(SuitItems.ARAMID_FIBER, 3), of(SuitItems.LEADED_GLASS_ITEM, 1), lead(1))),
                new Pattern("velocity_suit", SuitItems.VELOCITY_SUIT, List.of(of(SuitItems.ARAMID_FIBER, 6), of(SuitItems.CERAMIC_PLATE, 2), lead(2))),
                new Pattern("velocity_leggings", SuitItems.VELOCITY_LEGGINGS, List.of(of(SuitItems.ARAMID_FIBER, 5), of(SuitItems.CERAMIC_PLATE, 2), lead(1))),
                new Pattern("velocity_boots", SuitItems.VELOCITY_BOOTS, List.of(of(SuitItems.ARAMID_FIBER, 2), of(SuitItems.CERAMIC_PLATE, 2),
                        lead(1), of(Items.SLIME_BALL, 1))),
                new Pattern("eclipse_helm", HelixItems.ECLIPSE_HELM, List.of(base(Items.NETHERITE_HELMET), plates(2))),
                // The cuirass sets a Nether Star behind its emblem: the heart the set's gifts come from (EclipseArmour.share).
                new Pattern("eclipse_cuirass", HelixItems.ECLIPSE_CUIRASS, List.of(base(Items.NETHERITE_CHESTPLATE), plates(4), of(Items.NETHER_STAR, 1))),
                new Pattern("eclipse_greaves", HelixItems.ECLIPSE_GREAVES, List.of(base(Items.NETHERITE_LEGGINGS), plates(4))),
                new Pattern("eclipse_sabatons", HelixItems.ECLIPSE_SABATONS, List.of(base(Items.NETHERITE_BOOTS), plates(2))));
        return all;
    }

    private SuitPatterns() {}
}

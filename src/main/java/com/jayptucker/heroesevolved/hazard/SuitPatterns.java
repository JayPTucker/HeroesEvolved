package com.jayptucker.heroesevolved.hazard;

import com.jayptucker.heroesevolved.aerolite.AeroliteItems;
import com.jayptucker.heroesevolved.helix.HelixItems;
import com.jayptucker.heroesevolved.helix.MachinePower;
import com.jayptucker.heroesevolved.ore.Gift;
import com.jayptucker.heroesevolved.ore.OreArmorItem;
import com.jayptucker.heroesevolved.ore.OreItems;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.google.common.base.Suppliers;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Unit;
import net.minecraft.world.Container;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.registries.DeferredItem;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * What the Suit Fabricator makes and from what: every suit of armour this mod has ({@link #suits}, one tab of its screen each),
 * and two things it does to armour you already have, a lead lining and a repair. A pattern takes its materials from the bench's
 * six input slots in any order; anything else left in them stays. The bench, its screen and JEI all read this one list.
 * <ul>
 *   <li><b>Polarite</b> is pressed from ingots alone. <b>Dayglass</b> and <b>Nightglass</b> are laid over a diamond piece,
 *   <b>Ballast</b> and <b>Aerolite</b> over a netherite one, each with one block or ingot. Counterweight Boots are Aerolite Boots
 *   with a Ballast Ingot in the soles.</li>
 *   <li><b>Eclipse armour</b> (Trello #247): Helix Plates over a netherite piece, two for the helmet and the boots, four for the
 *   chestplate and the leggings; the chestplate's Nether Star is the heart the set's gifts come from (EclipseArmour.share).</li>
 *   <li><b>Radiation suit:</b> a leather garment lined with lead and sealed with slime (standing in for rubber); the hood adds
 *   a leaded-glass visor and a respirator filter. <b>Velocity suit:</b> aramid weave over fired ceramic plates, lined with lead.</li>
 *   <li><b>Lead lining:</b> any other armour, from any mod, sewn with as much lead as the radiation suit has. The piece counts as
 *   one of a protective suit ({@link Suits#lined}) and weighs what that suit's lead does.</li>
 *   <li><b>Repair:</b> anything an anvil would mend with a material, made whole with one of it.</li>
 * </ul>
 * A piece laid over another keeps what that one carried: its enchantments, name, lining and wear. A trim that does not fit comes off.
 */
public final class SuitPatterns {
    /**
     * One material: what counts, how many, and what to draw for it. A {@code base} is the piece the pattern is laid
     * over: what it carries (enchantments, a name, wear) passes into the result.
     */
    public record Need(Predicate<ItemStack> test, int count, Supplier<List<ItemStack>> shown, boolean base) {
        /** (What to draw is kept for a minute: a lining's is every piece of armour in the pack, and a screen asks each frame.) */
        public Need { shown = Suppliers.memoizeWithExpiration(shown::get, 1, TimeUnit.MINUTES); }

        /** One to draw where one is missing. */
        public ItemStack icon() {
            List<ItemStack> all = shown.get();
            return all.isEmpty() ? ItemStack.EMPTY : all.getFirst();
        }

        /** How many of it lie in the first {@link SuitFabricatorBlockEntity#INPUTS} slots of {@code input}. */
        public int in(Container input) {
            int n = 0;
            for (int i = 0; i < SuitFabricatorBlockEntity.INPUTS; i++) if (test.test(input.getItem(i))) n += input.getItem(i).getCount();
            return n;
        }

        /** The first of it in {@code input}, or nothing. */
        public ItemStack first(Container input) {
            for (int i = 0; i < SuitFabricatorBlockEntity.INPUTS; i++) if (test.test(input.getItem(i))) return input.getItem(i);
            return ItemStack.EMPTY;
        }
    }

    /** One thing the bench does. */
    public static class Pattern {
        public final String id;
        private final Supplier<ItemStack> shown;
        private final List<Need> needs;

        Pattern(String id, Supplier<ItemStack> shown, List<Need> needs) {
            this.id = id;
            this.shown = shown;
            this.needs = needs;
        }

        /** The piece as it is shown (its button, JEI). */
        public ItemStack make() { return shown.get(); }

        /** Its materials. */
        public List<Need> needs() { return needs; }

        /** What pressing it costs: only the Eclipse armour and the protective suits take Corona. */
        public MachinePower.Spec cost() {
            Suit suit = suit(this);
            return suit != null && (suit.id.equals("eclipse") || suit.id.equals("velocity") || suit.id.equals("radiation")) ? MachinePower.FABRICATOR : MachinePower.PRESS;
        }

        /** Its materials with what is in {@code input} in mind: a repair's depend on what is being mended. */
        public List<Need> needs(Container input) { return needs; }

        /** The piece pressed from {@code input}: laid over a base, it keeps what the base carried. */
        public ItemStack make(Container input) {
            ItemStack made = make();
            for (Need need : needs) if (need.base) return over(need.first(input), made);
            return made;
        }

        /** What is laid over {@code base} to make {@code made}. */
        ItemStack over(ItemStack base, ItemStack made) {
            if (base.isEmpty()) return made;
            ItemStack piece = base.transmuteCopy(made.getItem(), 1);
            if (!piece.is(ItemTags.TRIMMABLE_ARMOR)) piece.remove(DataComponents.TRIM);
            return piece;
        }

        /** Are all its materials in {@code input}? */
        public final boolean matches(Container input) {
            for (Need need : needs(input)) if (need.in(input) < need.count) return false;
            return true;
        }

        /** Takes its materials out of {@code input}. */
        public final void consume(Container input) {
            for (Need need : needs(input)) {
                int left = need.count;
                for (int i = 0; i < SuitFabricatorBlockEntity.INPUTS && left > 0; i++) {
                    ItemStack stack = input.getItem(i);
                    if (stack.isEmpty() || !need.test.test(stack)) continue;
                    int take = Math.min(left, stack.getCount());
                    input.removeItem(i, take);
                    left -= take;
                }
            }
        }
    }

    /** Armour lined with lead. */
    private static final class Lining extends Pattern {
        Lining(ArmorItem.Type type, Supplier<? extends Item> shown, int lead) {
            super("lining_" + type.getName(), () -> lined(new ItemStack(shown.get())),
                    List.of(new Need(s -> Suits.linable(s, type), 1, () -> linable(type), true), lead(lead), of(Items.STRING, 1)));
        }

        @Override ItemStack over(ItemStack base, ItemStack made) { return base.isEmpty() ? made : lined(base.copyWithCount(1)); }

        private static ItemStack lined(ItemStack piece) {
            piece.set(ModItems.LEAD_LINED.get(), Unit.INSTANCE);
            return piece;
        }

        /** Every piece in the game it fits, for JEI and the screen. */
        private static List<ItemStack> linable(ArmorItem.Type type) {
            return BuiltInRegistries.ITEM.stream().filter(i -> i instanceof ArmorItem).map(ItemStack::new).filter(s -> Suits.linable(s, type)).toList();
        }
    }

    /** One worn thing and one of what it is made of: the thing, whole. */
    private static final class Repair extends Pattern {
        private static final Predicate<ItemStack> WORN = s -> s.isDamageableItem() && s.isDamaged() && !materials(s).isEmpty();

        Repair() {
            super("repair", () -> new ItemStack(Items.ANVIL), List.of(new Need(WORN, 1, Repair::examples, true), new Need(s -> false, 1, List::of, false)));
        }

        @Override public List<Need> needs(Container input) {
            Need worn = needs().getFirst();
            ItemStack piece = worn.first(input);
            if (piece.isEmpty()) return needs();
            // (A copy: the piece itself is used up before its material is counted out.)
            ItemStack mended = piece.copy();
            return List.of(worn, new Need(s -> !s.isEmpty() && mended.getItem().isValidRepairItem(mended, s), 1, () -> materials(mended), false));
        }

        @Override public ItemStack make(Container input) {
            ItemStack piece = needs().getFirst().first(input);
            if (piece.isEmpty()) return make();
            ItemStack whole = piece.copyWithCount(1);
            whole.setDamageValue(0);
            return whole;
        }

        private static List<ItemStack> examples() {
            List<ItemStack> all = new ArrayList<>();
            for (Item item : BuiltInRegistries.ITEM) {
                ItemStack stack = new ItemStack(item);
                if (!stack.isDamageableItem() || materials(stack).isEmpty()) continue;
                stack.setDamageValue(stack.getMaxDamage() * 3 / 4);
                all.add(stack);
            }
            return all;
        }
    }

    /** What mends {@code worn} on an anvil, or nothing. */
    public static List<ItemStack> materials(ItemStack worn) {
        Ingredient mends = worn.getItem() instanceof ArmorItem armor ? armor.getMaterial().value().repairIngredient().get()
                : worn.getItem() instanceof TieredItem tool ? tool.getTier().getRepairIngredient() : Ingredient.EMPTY;
        if (!mends.isEmpty()) return List.of(mends.getItems());
        List<ItemStack> odd = new ArrayList<>();
        for (Item item : ODD) if (worn.getItem().isValidRepairItem(worn, new ItemStack(item))) odd.add(new ItemStack(item));
        return odd;
    }

    /** What the rest of the game's worn things are mended with (a shield's planks, an elytra's membrane, a mace's rod). */
    private static final List<Item> ODD = List.of(Items.PHANTOM_MEMBRANE, Items.OAK_PLANKS, Items.BREEZE_ROD, Items.IRON_INGOT, Items.LEATHER, Items.STRING);

    /** One tab of the screen: a suit's pieces, head to foot. */
    public record Suit(String id, int color, Supplier<ItemStack> icon, List<Pattern> pieces) {
        public String name() { return "suit.heroesevolved." + id; }
        /** One line on what wearing it does. */
        public String does() { return "suit.heroesevolved." + id + ".does"; }
        /** Whether it makes armour, rather than doing something to a piece you bring. */
        public boolean makes() { return !id.equals("lining") && !id.equals("repair"); }
    }

    private static Need of(Supplier<? extends Item> item, int n) { return of(item.get(), n); }
    private static Need of(Item item, int n) { return new Need(s -> s.is(item), n, () -> List.of(new ItemStack(item)), false); }
    private static Need lead(int n) {
        return new Need(s -> s.is(SuitMaterials.LEAD_INGOTS), n, () -> {
            // Ours first, then every other mod's.
            List<ItemStack> all = new ArrayList<>(List.of(new ItemStack(SuitItems.LEAD_INGOT.get())));
            for (ItemStack s : Ingredient.of(SuitMaterials.LEAD_INGOTS).getItems()) if (!s.is(SuitItems.LEAD_INGOT.get()) && s.is(SuitMaterials.LEAD_INGOTS)) all.add(s);
            return all;
        }, false);
    }
    private static Need base(Item item) { return new Need(s -> s.is(item), 1, () -> List.of(new ItemStack(item)), true); }
    private static Need plates(int n) { return of(HelixItems.HELIX_PLATE, n); }

    private static Pattern piece(DeferredItem<? extends Item> item, Need... needs) {
        return new Pattern(item.getId().getPath(), () -> new ItemStack(item.get()), List.of(needs));
    }

    private static final Item[] DIAMOND = {Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS},
            NETHERITE = {Items.NETHERITE_HELMET, Items.NETHERITE_CHESTPLATE, Items.NETHERITE_LEGGINGS, Items.NETHERITE_BOOTS};

    /** A set laid over {@code bases} with one of {@code with} a piece. */
    private static List<Pattern> laid(List<? extends DeferredItem<? extends Item>> set, Item[] bases, Supplier<? extends Item> with) {
        List<Pattern> all = new ArrayList<>();
        for (int i = 0; i < 4; i++) all.add(piece(set.get(i), base(bases[i]), of(with, 1)));
        return all;
    }

    private static Suit suit(String id, int color, List<Pattern> pieces) {
        Pattern shown = pieces.get(Math.min(1, pieces.size() - 1));
        return new Suit(id, color, shown::make, List.copyOf(pieces));
    }

    private static List<Suit> suits;
    private static List<Pattern> all;

    /** Every suit, then the lining and the repair, in the order their tabs stand. */
    public static List<Suit> suits() {
        if (suits != null) return suits;
        List<DeferredItem<OreArmorItem>> polarite = OreItems.POLARITE_ARMOR;
        int[] ingots = {5, 8, 7, 4};
        List<Pattern> pressed = new ArrayList<>();
        for (int i = 0; i < 4; i++) pressed.add(piece(polarite.get(i), of(OreItems.POLARITE_INGOT, ingots[i])));
        List<Pattern> aerolite = laid(List.of(AeroliteItems.HELMET, AeroliteItems.CHESTPLATE, AeroliteItems.LEGGINGS, AeroliteItems.BOOTS), NETHERITE, ModItems.AEROLITE_INGOT);
        aerolite.add(piece(OreItems.COUNTERWEIGHT_BOOTS, base(AeroliteItems.BOOTS.get()), of(OreItems.BALLAST_INGOT, 1)));
        return suits = List.of(
                suit("polarite", Gift.POLARITE.color, pressed),
                suit("dayglass", Gift.DAYLIGHT.color, laid(OreItems.DAYGLASS_ARMOR, DIAMOND, OreItems.DAYGLASS_BLOCK_ITEM)),
                suit("nightglass", Gift.NIGHT.color, laid(OreItems.NIGHTGLASS_ARMOR, DIAMOND, OreItems.NIGHTGLASS_BLOCK_ITEM)),
                suit("ballast", Gift.WEIGHT.color, laid(OreItems.BALLAST_ARMOR, NETHERITE, OreItems.BALLAST_INGOT)),
                suit("aerolite", 0x8FE3DC, aerolite),
                suit("eclipse", 0xE9A93A, List.of(
                        piece(HelixItems.ECLIPSE_HELM, base(Items.NETHERITE_HELMET), plates(2)),
                        piece(HelixItems.ECLIPSE_CUIRASS, base(Items.NETHERITE_CHESTPLATE), plates(4), of(Items.NETHER_STAR, 1)),
                        piece(HelixItems.ECLIPSE_GREAVES, base(Items.NETHERITE_LEGGINGS), plates(4)),
                        piece(HelixItems.ECLIPSE_SABATONS, base(Items.NETHERITE_BOOTS), plates(2)))),
                suit("velocity", 0xE0463C, List.of(
                        piece(SuitItems.VELOCITY_COWL, of(SuitItems.ARAMID_FIBER, 3), of(SuitItems.LEADED_GLASS_ITEM, 1), lead(1)),
                        piece(SuitItems.VELOCITY_SUIT, of(SuitItems.ARAMID_FIBER, 6), of(SuitItems.CERAMIC_PLATE, 2), lead(2)),
                        piece(SuitItems.VELOCITY_LEGGINGS, of(SuitItems.ARAMID_FIBER, 5), of(SuitItems.CERAMIC_PLATE, 2), lead(1)),
                        piece(SuitItems.VELOCITY_BOOTS, of(SuitItems.ARAMID_FIBER, 2), of(SuitItems.CERAMIC_PLATE, 2), lead(1), of(Items.SLIME_BALL, 1)))),
                suit("radiation", 0xE8C93C, List.of(
                        piece(SuitItems.RADIATION_HOOD, of(Items.LEATHER_HELMET, 1), lead(2), of(SuitItems.LEADED_GLASS_ITEM, 1),
                                of(SuitItems.RESPIRATOR_FILTER, 1), of(Items.SLIME_BALL, 1)),
                        piece(SuitItems.RADIATION_COAT, of(Items.LEATHER_CHESTPLATE, 1), lead(4), of(Items.SLIME_BALL, 2)),
                        piece(SuitItems.RADIATION_TROUSERS, of(Items.LEATHER_LEGGINGS, 1), lead(3), of(Items.SLIME_BALL, 1)),
                        piece(SuitItems.RADIATION_BOOTS, of(Items.LEATHER_BOOTS, 1), lead(2), of(Items.SLIME_BALL, 1)))),
                new Suit("lining", 0x9AA6B8, () -> new ItemStack(SuitItems.LEAD_INGOT.get()), List.of(
                        new Lining(ArmorItem.Type.HELMET, () -> Items.IRON_HELMET, 2), new Lining(ArmorItem.Type.CHESTPLATE, () -> Items.IRON_CHESTPLATE, 4),
                        new Lining(ArmorItem.Type.LEGGINGS, () -> Items.IRON_LEGGINGS, 3), new Lining(ArmorItem.Type.BOOTS, () -> Items.IRON_BOOTS, 2))),
                new Suit("repair", 0x9AD8B0, () -> new ItemStack(Items.ANVIL), List.of(new Repair())));
    }

    /** Every pattern, suit by suit: its place here is its number on the screen's buttons. */
    public static List<Pattern> all() {
        if (all == null) all = suits().stream().flatMap(s -> s.pieces.stream()).toList();
        return all;
    }

    public static @Nullable Pattern byId(String id) {
        for (Pattern p : all()) if (p.id.equals(id)) return p;
        return null;
    }

    /** The number of {@code p} in {@link #all}, or -1. */
    public static int index(@Nullable Pattern p) { return p == null ? -1 : all().indexOf(p); }

    /** The suit {@code p} is a piece of; null for nothing picked (a list from {@code List.of} throws when asked if it holds null). */
    public static @Nullable Suit suit(@Nullable Pattern p) {
        if (p != null) for (Suit s : suits()) if (s.pieces.contains(p)) return s;
        return null;
    }

    private SuitPatterns() {}
}

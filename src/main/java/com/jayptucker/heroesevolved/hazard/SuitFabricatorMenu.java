package com.jayptucker.heroesevolved.hazard;

import com.jayptucker.heroesevolved.formula.MachineMenu;
import com.jayptucker.heroesevolved.helix.CoronaCellItem;
import com.jayptucker.heroesevolved.helix.MachinePower;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The Suit Fabricator's screen: a tab for each suit, a button for each of its pieces, six slots of materials, the PRESS button and the
 * tray. Everything is the bench's own ({@link SuitFabricatorBlockEntity}), so two people at one bench see the same thing. Its buttons go
 * to the server as numbers: a pattern's place in {@link SuitPatterns#all}, the same plus {@link #FILL} to set out its materials from the
 * player's inventory too (the arrow beside the slots, and JEI's + button), and {@link #PRESS}.
 */
public final class SuitFabricatorMenu extends MachineMenu {
    public static final int INPUTS = SuitFabricatorBlockEntity.INPUTS, RESULT = SuitFabricatorBlockEntity.OUTPUT, CELL = SuitFabricatorBlockEntity.CELL,
            INVENTORY = SuitFabricatorBlockEntity.SIZE;
    public static final int FILL = 1000, PRESS = 5000;
    /** Where things stand (tools/generate-machine-screens.py draws the same places). */
    public static final int WINDOW = 114, INPUT_X = 73, INPUT_Y = 102, RESULT_X = 214, RESULT_Y = 102;

    private final Container bench;
    private final ContainerData data;

    public SuitFabricatorMenu(int id, Inventory inventory) {
        this(id, inventory, new SimpleContainer(SuitFabricatorBlockEntity.SIZE), new SimpleContainerData(4));
    }

    public SuitFabricatorMenu(int id, Inventory inventory, Container bench, ContainerData data) {
        super(SuitItems.FABRICATOR_MENU.get(), id, INVENTORY, WINDOW);
        checkContainerSize(bench, SuitFabricatorBlockEntity.SIZE);
        this.bench = bench;
        this.data = data;
        for (int i = 0; i < INPUTS; i++) addSlot(new Slot(bench, i, INPUT_X + i * 18, INPUT_Y) {
            // By hand, anything goes in but a Corona Cell, whose place is the bay. (Hoppers bring only what the pattern wants.)
            @Override public boolean mayPlace(ItemStack stack) { return !CoronaCellItem.is(stack); }
        });
        addSlot(new Slot(bench, RESULT, RESULT_X, RESULT_Y) {
            @Override public boolean mayPlace(ItemStack stack) { return false; }
            @Override public void onTake(Player taker, ItemStack stack) {
                stack.onCraftedBy(taker.level(), taker, stack.getCount());
                if (!taker.level().isClientSide) taker.level().playSound(null, taker.blockPosition(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.BLOCKS, 1, 0.8F);
                super.onTake(taker, stack);
            }
        });
        addCell(bench, CELL);
        addPlayerInventory(inventory);
        addDataSlots(data);
    }

    /** How far the press has come, 0 to 1 (0 while it is up). */
    public float pressed() { return Math.clamp(data.get(0) / (float) SuitFabricatorBlockEntity.PRESS_TICKS, 0, 1); }
    public boolean pressing() { return data.get(0) > 0; }
    @Override public int energy() { return data.get(1); }
    /** Why the bench has no power for a piece ("no_cell", "cell_spent", "no_power"), or null. */
    @Override public String waiting() { return MachinePower.reason(data.get(2)); }
    public int selected() { return data.get(3); }

    public @Nullable SuitPatterns.Pattern pattern() {
        int i = selected();
        return i >= 0 && i < SuitPatterns.all().size() ? SuitPatterns.all().get(i) : null;
    }

    /** What it is made of, and how much of it is there. */
    public Container bench() { return bench; }

    /** What stands between the player and the piece, as a lang key's last part, or null when only the button is left. */
    public @Nullable String wants() {
        SuitPatterns.Pattern p = pattern();
        if (pressing()) return waiting();
        if (p == null) return "pick";
        if (!p.matches(bench)) return "materials";
        return bench.getItem(RESULT).isEmpty() ? waiting() : "tray";
    }

    @Override
    public boolean clickMenuButton(Player who, int id) {
        List<SuitPatterns.Pattern> all = SuitPatterns.all();
        if (id == PRESS) return bench instanceof SuitFabricatorBlockEntity b && b.press();
        boolean fill = id >= FILL;
        int index = fill ? id - FILL : id;
        if (index < 0 || index >= all.size() || !(bench instanceof SuitFabricatorBlockEntity b) || !b.choose(all.get(index))) return false;
        if (fill) fill(who, all.get(index));
        broadcastChanges();
        return true;
    }

    /** Sets out {@code pattern}'s materials from {@code who}'s inventory (its base off their back, if that is where it is), and hands back what it has no use for. */
    private void fill(Player who, SuitPatterns.Pattern pattern) {
        for (int i = 0; i < INPUTS; i++) {
            ItemStack stack = bench.getItem(i);
            if (stack.isEmpty() || pattern.needs(bench).stream().anyMatch(n -> n.test().test(stack))) continue;
            bench.setItem(i, ItemStack.EMPTY);
            who.getInventory().placeItemBackInInventory(stack);
        }
        // Asked again each time: a repair doesn't know its material until the worn thing is in.
        for (int n = 0; n < pattern.needs(bench).size(); n++) {
            SuitPatterns.Need need = pattern.needs(bench).get(n);
            int left = need.count() - need.in(bench);
            Inventory inventory = who.getInventory();
            int from = need.base() ? inventory.items.size() + inventory.armor.size() : inventory.items.size();
            for (int i = 0; i < from && left > 0; i++) {
                ItemStack stack = inventory.getItem(i);
                if (stack.isEmpty() || !need.test().test(stack) || i >= inventory.items.size() && stuck(who, stack)) continue;
                left -= lay(inventory, i, left);
            }
        }
    }

    /** Which of {@code pattern}'s materials neither the bench nor {@code who} has enough of, by their places in its list (JEI marks them). */
    public List<Integer> missing(Player who, SuitPatterns.Pattern pattern) {
        SimpleContainer laid = new SimpleContainer(INPUTS);
        for (int i = 0; i < INPUTS; i++) laid.setItem(i, bench.getItem(i));
        // As it would lie on the bench: a repair's material is known only from the worn thing.
        SuitPatterns.Need base = pattern.needs().getFirst();
        if (base.base() && base.in(laid) == 0) laid.addItem(held(who, base).copyWithCount(1));
        List<SuitPatterns.Need> needs = pattern.needs(laid);
        List<Integer> missing = new ArrayList<>();
        for (int n = 0; n < needs.size(); n++) {
            SuitPatterns.Need need = needs.get(n);
            int has = need.in(laid);
            for (ItemStack stack : who.getInventory().items) if (need.test().test(stack)) has += stack.getCount();
            if (has < need.count()) missing.add(n);
        }
        return missing;
    }

    /** The first of {@code need} {@code who} carries or wears. */
    private static ItemStack held(Player who, SuitPatterns.Need need) {
        for (List<ItemStack> part : List.of(who.getInventory().items, who.getInventory().armor))
            for (ItemStack stack : part) if (!stack.isEmpty() && need.test().test(stack) && !(part == who.getInventory().armor && stuck(who, stack))) return stack;
        return ItemStack.EMPTY;
    }

    /** Whether {@code worn} can't be taken off {@code who}: the Curse of Binding holds here as it does in their inventory. */
    private static boolean stuck(Player who, ItemStack worn) {
        return !who.isCreative() && EnchantmentHelper.has(worn, EnchantmentEffectComponents.PREVENT_ARMOR_CHANGE);
    }

    /** Moves up to {@code n} from an inventory slot into the bench, beside its like or in an empty slot. Returns how many went. */
    private int lay(Inventory inventory, int from, int n) {
        ItemStack stack = inventory.getItem(from);
        int moved = 0;
        for (int pass = 0; pass < 2; pass++)
            for (int i = 0; i < INPUTS && moved < n && !stack.isEmpty(); i++) {
                ItemStack there = bench.getItem(i);
                boolean like = !there.isEmpty() && ItemStack.isSameItemSameComponents(there, stack);
                if (pass == 0 ? !like : !there.isEmpty()) continue;
                int take = Math.min(n - moved, Math.min(stack.getCount(), stack.getMaxStackSize() - (like ? there.getCount() : 0)));
                if (take <= 0) continue;
                ItemStack part = inventory.removeItem(from, take);
                if (like) { there.grow(part.getCount()); bench.setChanged(); } else bench.setItem(i, part);
                moved += part.getCount();
                stack = inventory.getItem(from);
            }
        return moved;
    }

    /** A cell goes to the bay, and anything else to the materials. */
    @Override protected boolean moveIn(ItemStack stack) {
        return CoronaCellItem.is(stack) ? moveItemStackTo(stack, CELL, CELL + 1, false) : moveItemStackTo(stack, 0, INPUTS, false);
    }

    @Override public boolean stillValid(Player who) { return bench.stillValid(who); }
}

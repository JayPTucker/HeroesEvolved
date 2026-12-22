package com.jayptucker.heroesevolved.newworld;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.compat.worn.WornGear;
import com.jayptucker.heroesevolved.config.HeroesEvolvedConfig;
import com.jayptucker.heroesevolved.endgame.hole.Inrush;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * What the fall into the new world burns (docs/the-new-world.md, "What you kept"; the user, December 21, 2026): the armor
 * comes off them piece by piece in the sky, boots first, and when they strike most of the stacks they carried, baubles
 * and backpacks with them, are {@code Ash}. The one-of-a-kind things of the story never burn ({@link Inrush#tearable}).
 * Everything burned is kept with the record of their crossing, so the console's undo gives it back ({@link #restore}).
 * How much burns is the server's to set ({@code newWorldBurnsArmor}, {@code newWorldAshPercent}).
 */
final class Burning {
    /** The parts in the order they burn: {@link NewWorldGeometry#BURN_AT}'s first four; the fifth is the pack. */
    static final EquipmentSlot[] WORN = {EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD};
    static final int PACK = 4;

    private final ServerPlayer player;
    /** A showing (cutscene/Cutscenes): the burning is seen, and nothing is lost. */
    private final boolean show;
    /** The next part to catch, and how long ago each caught (-1: not yet, or it is gone). */
    private int next;
    private final int[] lit = {-1, -1, -1, -1, -1};
    /** Whether any armor burned, and how many stacks did (the narrator's line). */
    boolean armor;
    int stacks;

    Burning(ServerPlayer player, boolean show) { this.player = player; this.show = show; }

    static boolean burnsArmor() { return HeroesEvolvedConfig.COMMON.newWorldBurnsArmor.get(); }
    static double share() { return HeroesEvolvedConfig.COMMON.newWorldAshPercent.get() / 100.0; }

    /** One tick of the fall, {@code height} over where they will strike. */
    void tick(double height) {
        while (next < NewWorldGeometry.BURN_AT.length && height <= NewWorldGeometry.BURN_AT[next]) catches(next++);
        for (int i = 0; i < WORN.length; i++) if (lit[i] >= 0 && ++lit[i] >= NewWorldGeometry.BURN_GONE) gone(i);
    }

    /** Part {@code i} catches: seen by everyone near. */
    private void catches(int i) {
        ItemStack stack;
        if (i < PACK) {
            stack = player.getItemBySlot(WORN[i]);
            if (!burnsArmor() || !Inrush.tearable(stack)) return;
            lit[i] = 0;
        } else {
            if (share() <= 0 || carried(player).isEmpty()) return;
            stack = ItemStack.EMPTY;
        }
        SetPiecePayload.sendSeeded(player.serverLevel(), Piece.LANDFALL_BURN, player.position(), player.position(), 1, player, 0,
                i | BuiltInRegistries.ITEM.getId(stack.getItem()) << 3);
        player.serverLevel().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BLAZE_BURN, SoundSource.PLAYERS, 1.2F, .7F + i * .08F);
    }

    /** Worn part {@code i} is burnt through. */
    private void gone(int i) {
        lit[i] = -1;
        ItemStack stack = player.getItemBySlot(WORN[i]);
        if (!Inrush.tearable(stack)) return;
        armor = true;
        player.serverLevel().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ITEM_BREAK, SoundSource.PLAYERS, .9F, .6F);
        if (show) {
            // Off them only on their own screen; what they wear is untouched (and shown again as they go home).
            player.connection.send(new ClientboundContainerSetSlotPacket(-2, 0, Inventory.INVENTORY_SIZE + WORN[i].getIndex(), ItemStack.EMPTY));
            return;
        }
        keep("armor", WORN[i].getIndex(), stack);
        player.setItemSlot(WORN[i], ItemStack.EMPTY);
    }

    /** They strike (or the console brings them down at once): whatever hadn't burned yet does. */
    void strike() {
        if (burnsArmor()) for (int i = 0; i < WORN.length; i++) if (Inrush.tearable(player.getItemBySlot(WORN[i]))) { if (!show || lit[i] >= 0) gone(i); }
        if (show) return;
        // What an open screen's cursor or crafting grid holds goes back in the pack first, and burns with it.
        player.closeContainer();
        ash(player, player.getRandom());
        player.inventoryMenu.broadcastChanges();
        HeroesEvolved.LOGGER.info("The fall burns {}'s armor ({}) and {} of their stacks", player.getGameProfile().getName(), armor, stacks);
    }

    /** One stack they carry: a slot of the pack, or a bauble (an entry of {@link WornGear#take}). */
    private record Carried(int slot, int bauble) {}

    /** The slots of the pack that could burn (the worn armor is not in it). */
    private static List<Integer> carried(ServerPlayer p) {
        Inventory inv = p.getInventory();
        List<Integer> out = new ArrayList<>();
        for (int i = 0; i < inv.getContainerSize(); i++)
            if ((i < Inventory.INVENTORY_SIZE || i == Inventory.SLOT_OFFHAND) && Inrush.tearable(inv.getItem(i)) && !inv.getItem(i).is(ModItems.ASH.get())) out.add(i);
        return out;
    }

    /** Turns {@link #share} of the stacks they carry to ash, picked at random over the pack and the baubles together. */
    private void ash(ServerPlayer p, RandomSource random) {
        double share = share();
        if (share <= 0) return;
        List<Carried> all = new ArrayList<>();
        for (int slot : carried(p)) all.add(new Carried(slot, -1));
        ListTag worn = WornGear.take(p, p.registryAccess()), kept = new ListTag();
        for (int i = 0; i < worn.size(); i++)
            if (Inrush.tearable(ItemStack.parseOptional(p.registryAccess(), worn.getCompound(i).getCompound("Item")))) all.add(new Carried(-1, i));
        int burn = (int) Math.round(all.size() * share);
        List<Integer> burned = new ArrayList<>();
        for (int n = 0; n < burn; n++) {
            Carried c = all.remove(random.nextInt(all.size()));
            stacks++;
            if (c.slot >= 0) {
                ItemStack was = p.getInventory().getItem(c.slot);
                keep("pack", c.slot, was);
                p.getInventory().setItem(c.slot, ash(was.getCount()));
            } else burned.add(c.bauble);
        }
        for (int i = 0; i < worn.size(); i++) {
            if (!burned.contains(i)) { kept.add(worn.getCompound(i)); continue; }
            NewWorldData.get(p.getServer()).burnt(p.getUUID(), worn.getCompound(i).copy());
        }
        for (ItemStack loose : WornGear.give(p, kept, p.registryAccess())) if (!p.getInventory().add(loose)) p.drop(loose, false);
        // The ash of a bauble falls into the pack, if there is room.
        for (int i = 0; i < burned.size(); i++) p.getInventory().add(ash(1));
    }

    /** What a stack of {@code count} leaves. */
    static ItemStack ash(int count) { return new ItemStack(ModItems.ASH.get(), Math.clamp(count, 1, ModItems.ASH.get().getDefaultMaxStackSize())); }

    /** Something they threw off in the sky burns as well. */
    ItemStack thrown(ItemStack stack) {
        if (show || share() <= 0 || !Inrush.tearable(stack) || stack.is(ModItems.ASH.get())) return stack;
        keep("thrown", 0, stack);
        stacks++;
        return ash(stack.getCount());
    }

    private void keep(String kind, int slot, ItemStack stack) {
        CompoundTag e = new CompoundTag();
        e.putString("Kind", kind);
        e.putInt("Slot", slot);
        e.put("Item", stack.save(player.registryAccess()));
        NewWorldData.get(player.getServer()).burnt(player.getUUID(), e);
    }

    /** Gives back everything {@code burnt} holds, taking the ash it left out of the pack (the console's undo). */
    static int restore(ServerPlayer p, ListTag burnt) {
        Inventory inv = p.getInventory();
        ListTag baubles = new ListTag();
        List<ItemStack> loose = new ArrayList<>();
        for (Tag raw : burnt) {
            CompoundTag e = (CompoundTag) raw;
            ItemStack stack = ItemStack.parseOptional(p.registryAccess(), e.getCompound("Item"));
            if (stack.isEmpty()) continue;
            int slot = e.getInt("Slot");
            switch (e.getString("Kind")) {
                case "armor" -> {
                    if (inv.getItem(Inventory.INVENTORY_SIZE + slot).isEmpty()) inv.setItem(Inventory.INVENTORY_SIZE + slot, stack);
                    else loose.add(stack);
                }
                case "pack" -> {
                    if (inv.getItem(slot).is(ModItems.ASH.get()) || inv.getItem(slot).isEmpty()) inv.setItem(slot, stack);
                    else { sweep(inv, stack.getCount()); loose.add(stack); }
                }
                case "thrown" -> loose.add(stack);
                default -> { sweep(inv, 1); baubles.add(e); }
            }
        }
        if (!baubles.isEmpty()) loose.addAll(WornGear.give(p, baubles, p.registryAccess()));
        for (ItemStack stack : loose) if (!inv.add(stack)) p.drop(stack, false);
        p.inventoryMenu.broadcastChanges();
        return burnt.size();
    }

    private static void sweep(Inventory inv, int count) { inv.clearOrCountMatchingItems(s -> s.is(ModItems.ASH.get()), Math.min(count, 64), inv.player.inventoryMenu.getCraftSlots()); }
}

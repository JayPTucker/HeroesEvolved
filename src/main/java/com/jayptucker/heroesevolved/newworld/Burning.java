package com.jayptucker.heroesevolved.newworld;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.compat.worn.WornGear;
import com.jayptucker.heroesevolved.config.HeroesEvolvedConfig;
import com.jayptucker.heroesevolved.endgame.hole.Inrush;
import com.jayptucker.heroesevolved.helix.EclipseArmour;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.radio.EmergencyBand;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.component.TypedDataComponent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;

import java.util.ArrayList;
import java.util.List;

/**
 * What the fall into the new world burns (docs/the-new-world.md, "What you kept"; the user, December 21 and 22, 2026):
 * half the armor they wear, two pieces of four, comes off them piece by piece in the sky, lowest first, what stays on is
 * all but worn out ({@link #wear}). Nothing else they carry burns (the user, December 23, 2026) but a radio, which never
 * comes through; a server can have a share of the stacks they carried, baubles and backpacks with them, be {@code Ash}
 * when they strike. The one-of-a-kind things of the story never burn ({@link Inrush#tearable}).
 * Everything burned is kept with the record of their crossing, so the console's undo gives it back ({@link #restore}).
 * How much burns is the server's to set ({@code newWorldBurnsArmor}, {@code newWorldArmorPercent}, {@code newWorldArmorLeft},
 * {@code newWorldAshPercent}).
 */
public final class Burning {
    /** The parts in the order they burn: {@link NewWorldGeometry#BURN_AT}'s first four; the fifth is the pack. */
    static final EquipmentSlot[] WORN = {EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD};
    static final int PACK = 4;

    private final ServerPlayer player;
    /** A showing (cutscene/Cutscenes): the burning is seen, and nothing is lost. */
    private final boolean show;
    /** The next part to catch, and how long ago each caught (-1: not yet, or it is gone). */
    private int next;
    private final int[] lit = {-1, -1, -1, -1, -1};
    /** Which of the worn parts burn. */
    private final boolean[] burns = new boolean[WORN.length];
    /** Whether any armor burned, whether any stayed on, whether a radio did, and how many other stacks (the narrator's line). */
    boolean armor, worn, radio;
    int stacks;

    Burning(ServerPlayer player, boolean show) {
        this.player = player;
        this.show = show;
        if (!burnsArmor()) return;
        List<Integer> on = new ArrayList<>();
        for (int i = 0; i < WORN.length; i++) if (Inrush.tearable(player.getItemBySlot(WORN[i]))) on.add(i);
        // (Someone who left as they fell falls again: what burned the first time counts.)
        NewWorldData.Crossed c = show ? null : NewWorldData.get(player.getServer()).crossed(player.getUUID());
        int gone = c == null ? 0 : (int) c.burnt().stream().filter(e -> ((CompoundTag) e).getString("Kind").equals("armor")).count();
        int burn = (int) Math.ceil((on.size() + gone) * HeroesEvolvedConfig.COMMON.newWorldArmorPercent.get() / 100.0) - gone;
        for (; burn > 0 && !on.isEmpty(); burn--) burns[on.remove(player.getRandom().nextInt(on.size()))] = true;
    }

    /** Whether worn part {@code i} is one of those that burn. */
    boolean burns(int i) { return burns[i]; }

    static boolean burnsArmor() { return HeroesEvolvedConfig.COMMON.newWorldBurnsArmor.get(); }
    /** How much of what is carried turns to ash, 0 to 1 (the chests of a build that falls have their own share: builds/Stores). */
    public static double share() { return HeroesEvolvedConfig.COMMON.newWorldAshPercent.get() / 100.0; }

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
            if (!burns[i] || !Inrush.tearable(stack)) return;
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
        for (int i = 0; i < WORN.length; i++) if (burns[i] && Inrush.tearable(player.getItemBySlot(WORN[i]))) { if (!show || lit[i] >= 0) gone(i); }
        if (show) return;
        if (burnsArmor()) for (EquipmentSlot slot : WORN) {
            ItemStack was = player.getItemBySlot(slot).copy();
            if (!Inrush.tearable(was)) continue;
            worn = true;
            if (wear(player.getItemBySlot(slot), HeroesEvolvedConfig.COMMON.newWorldArmorLeft.get() / 100.0)) keep("worn", slot.getIndex(), was);
        }
        // What an open screen's cursor or crafting grid holds goes back in the pack first, and burns with it.
        player.closeContainer();
        ash(player, player.getRandom());
        player.inventoryMenu.broadcastChanges();
        HeroesEvolved.LOGGER.info("The fall burns {}'s armor ({}; some left on, worn out: {}), {} of their stacks and any radio ({})", player.getGameProfile().getName(), armor, worn, stacks, radio);
    }

    /**
     * Leaves {@code stack} at most {@code left} of its durability and of its charge, if it runs on any (never none of its
     * durability: it still holds together). Whether that changed it.
     */
    static boolean wear(ItemStack stack, double left) {
        ItemStack was = stack.copy();
        if (stack.isDamageableItem()) stack.setDamageValue(Math.max(stack.getDamageValue(), stack.getMaxDamage() - Math.max(1, (int) Math.round(stack.getMaxDamage() * left))));
        if (EclipseArmour.is(stack)) EclipseArmour.set(stack, Math.min(EclipseArmour.charge(stack), (int) Math.round(EclipseArmour.capacity(stack) * left)));
        try { discharge(stack, left); }
        catch (RuntimeException broken) { HeroesEvolved.LOGGER.error("Couldn't run down the charge of {}", stack, broken); }
        return !ItemStack.matches(was, stack);
    }

    /** Runs down the energy {@code stack} stores to {@code left} of what it can hold, by whatever way in its mod leaves. (The End's bosses ask this too: endgame/SuitDrain.) */
    public static void discharge(ItemStack stack, double left) {
        IEnergyStorage energy = stack.getCapability(Capabilities.EnergyStorage.ITEM);
        if (energy == null) return;
        int keep = (int) (energy.getMaxEnergyStored() * left);
        // (Many let only so much out at a time.)
        for (int i = 0; i < 4096 && energy.getEnergyStored() > keep; i++) if (energy.extractEnergy(energy.getEnergyStored() - keep, false) <= 0) break;
        if (energy.getEnergyStored() <= keep) return;
        // Armor often lets nobody draw on it (Mekanism's, AE2's): the amount it saves is scaled down where it is.
        double share = keep / (double) energy.getEnergyStored();
        for (TypedDataComponent<?> part : List.copyOf(stack.getComponentsPatch().entrySet().stream().filter(e -> e.getValue().isPresent()).map(e -> stack.getComponents().getTyped(e.getKey())).toList())) {
            ResourceLocation id = part == null ? null : BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(part.type());
            if (id != null && id.getPath().contains("energy") && !id.getPath().contains("max") && !id.getPath().contains("capacity")) scale(stack, part, share);
        }
    }

    private static <T> void scale(ItemStack stack, TypedDataComponent<T> part, double share) {
        if (part.type().codec() == null) return;
        part.type().codec().encodeStart(NbtOps.INSTANCE, part.value()).result().flatMap(saved -> part.type().codec().parse(NbtOps.INSTANCE, scaled(saved, share)).result())
                .ifPresent(less -> stack.set(part.type(), less));
    }

    /** {@code saved} with every number in it {@code share} of what it was. */
    private static Tag scaled(Tag saved, double share) {
        return switch (saved) {
            case CompoundTag c -> { CompoundTag out = new CompoundTag(); for (String key : c.getAllKeys()) out.put(key, scaled(c.get(key), share)); yield out; }
            case LongArrayTag a -> new LongArrayTag(java.util.Arrays.stream(a.getAsLongArray()).map(n -> (long) (n * share)).toArray());
            case ListTag list -> { ListTag out = new ListTag(); for (Tag e : list) out.add(scaled(e, share)); yield out; }
            case IntTag n -> IntTag.valueOf((int) (n.getAsInt() * share));
            case LongTag n -> LongTag.valueOf((long) (n.getAsLong() * share));
            case DoubleTag n -> DoubleTag.valueOf(n.getAsDouble() * share);
            case FloatTag n -> FloatTag.valueOf((float) (n.getAsFloat() * share));
            // Mekanism writes its amounts as words.
            case StringTag s when s.getAsString().matches("\\d{1,18}") -> StringTag.valueOf(Long.toString((long) (Long.parseLong(s.getAsString()) * share)));
            default -> saved;
        };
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

    /** Turns every radio stored anywhere inside {@code tag}, a saved stack, to ash. Whether there was one. */
    static boolean radios(Tag tag) {
        boolean any = false;
        if (tag instanceof CompoundTag c) {
            if (EmergencyBand.isRadioId(c.getString("id"))) {
                c.putString("id", BuiltInRegistries.ITEM.getKey(ModItems.ASH.get()).toString());
                c.remove("components");
                any = true;
            }
            for (String key : List.copyOf(c.getAllKeys())) any |= radios(c.get(key));
        } else if (tag instanceof ListTag l) for (Tag t : l) any |= radios(t);
        return any;
    }

    /** One of the things they carried is ash; a bauble is noted in {@code burned}. */
    private void burn(ServerPlayer p, Carried c, List<Integer> burned) {
        if (c.slot >= 0) {
            ItemStack was = p.getInventory().getItem(c.slot);
            keep("pack", c.slot, was);
            p.getInventory().setItem(c.slot, ash(was.getCount()));
        } else burned.add(c.bauble);
    }

    /** Turns {@link #share} of the stacks they carry to ash, picked at random over the pack and the baubles together; every radio among them always. */
    private void ash(ServerPlayer p, RandomSource random) {
        double share = share();
        List<Carried> all = new ArrayList<>();
        for (int slot : carried(p)) all.add(new Carried(slot, -1));
        ListTag worn = WornGear.take(p, p.registryAccess()), kept = new ListTag();
        for (int i = 0; i < worn.size(); i++)
            if (Inrush.tearable(ItemStack.parseOptional(p.registryAccess(), worn.getCompound(i).getCompound("Item")))) all.add(new Carried(-1, i));
        // A radio never comes through (the user, December 22, 2026): the only ones here are Guynorman's (reborn/Radios).
        List<Integer> burned = new ArrayList<>();
        int burn = (int) Math.round(all.size() * share);
        for (Carried c : List.copyOf(all)) if (EmergencyBand.isRadio(c.slot >= 0 ? p.getInventory().getItem(c.slot) : ItemStack.parseOptional(p.registryAccess(), worn.getCompound(c.bauble).getCompound("Item")))) {
            all.remove(c);
            burn(p, c, burned);
            radio = true;
            burn--;
        }
        for (int n = 0; n < burn; n++, stacks++) burn(p, all.remove(random.nextInt(all.size())), burned);
        for (Carried c : all) {   // nor one in a bag that does
            if (c.bauble >= 0) radio |= radios(worn.getCompound(c.bauble));
            else p.getInventory().setItem(c.slot, bag(p.getInventory().getItem(c.slot)));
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
    public static ItemStack ash(int count) { return new ItemStack(ModItems.ASH.get(), Math.clamp(count, 1, ModItems.ASH.get().getDefaultMaxStackSize())); }

    /** {@code stack} without the radios anywhere in it. */
    private ItemStack bag(ItemStack stack) {
        if (!(stack.save(player.registryAccess()) instanceof CompoundTag t) || !radios(t)) return stack;
        radio = true;
        return ItemStack.parseOptional(player.registryAccess(), t);
    }

    /** Something they threw off in the sky burns as well, where what they carry does; a radio always. */
    ItemStack thrown(ItemStack stack) {
        if (show || !Inrush.tearable(stack) || stack.is(ModItems.ASH.get())) return stack;
        boolean old = EmergencyBand.isRadio(stack);
        if (share() <= 0 && !old) return bag(stack);
        keep("thrown", 0, stack);
        if (old) radio = true; else stacks++;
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
                case "worn" -> {
                    // As it was, wherever they have it now.
                    int at = Inventory.INVENTORY_SIZE + slot;
                    for (int i = 0; i < inv.getContainerSize() && !inv.getItem(at).is(stack.getItem()); i++) if (inv.getItem(i).is(stack.getItem())) at = i;
                    if (inv.getItem(at).is(stack.getItem()) || inv.getItem(at).isEmpty()) inv.setItem(at, stack); else loose.add(stack);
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

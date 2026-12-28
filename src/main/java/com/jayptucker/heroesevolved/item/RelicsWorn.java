package com.jayptucker.heroesevolved.item;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.network.RelicsWornPayload;
import com.jayptucker.heroesevolved.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * Relics on the body (the user, December 28, 2026: "Can they wear them and it be seen on their body?"). One is put on by using it, stays in
 * the pack, and does what it does in a hand while both hands are free. One at a time: putting one on takes the last one off, so a
 * group shares its relics out. Hiro's hilt is outside that: as his sword was on the back of whoever had it, the hilt is in the belt of
 * whoever carries it, and takes no other's place (the user, December 28, 2026: it "is not on their back but for a second").
 *
 * <p>Which of them is on is the one question {@link #on} answers, for everything a relic does. Other people's screens are told what
 * to draw by {@link RelicsWornPayload} ({@code client/RelicLayer}).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class RelicsWorn {
    /** What is on a body, as {@link RelicsWornPayload} says it. */
    public static final int COMPASS = 1, LENS = 2, HILT = 4, LAMP = 8;
    /** In its {@code light}, over the lens's own: the lamp is up. */
    public static final int LAMP_UP = 4;
    /** Under this in its custom data, whoever put it on: in anybody else's pack it is only carried. */
    private static final String BY = "worn_by";
    private static final int LOOK = 5;
    private static final Map<ServerPlayer, RelicsWornPayload> SHOWN = new WeakHashMap<>();

    private RelicsWorn() {}

    // ------------------------------------------------------------------ the questions

    /** Whether {@code stack} was put on, by whoever that was. */
    public static boolean put(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && data.contains(BY);
    }

    /** Whether {@code player} has put {@code stack} on. */
    public static boolean wears(Player player, ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null || !data.contains(BY)) return false;
        UUID by = data.copyTag().getUUID(BY);
        return by.equals(player.getUUID());
    }

    /** The {@code relic} on {@code player}: in either hand, or put on. {@link ItemStack#EMPTY} if it is neither. */
    public static ItemStack on(Player player, Item relic) {
        if (player.getMainHandItem().is(relic)) return player.getMainHandItem();
        if (player.getOffhandItem().is(relic)) return player.getOffhandItem();
        return player.isSpectator() ? ItemStack.EMPTY : worn(player, relic);
    }

    /** The {@code relic} {@code player} has put on, or the hilt they carry; {@link ItemStack#EMPTY} for neither. */
    public static ItemStack worn(Player player, Item relic) {
        var pack = player.getInventory();
        for (int i = 0; i < pack.getContainerSize(); i++) {
            ItemStack stack = pack.getItem(i);
            if (stack.is(relic) && (hilt(stack) || wears(player, stack))) return stack;
        }
        return ItemStack.EMPTY;
    }

    /** Whether {@code stack} is the hilt, which goes in the belt of whoever carries it by itself. */
    public static boolean hilt(ItemStack stack) { return stack.is(ModItems.HIRO_SWORD_SHARDS.get()); }

    /** Whether the hilt is on {@code p}: whoever has it, wherever in their pack it is, or on the cursor while they move it about there. */
    public static boolean hilt(ServerPlayer p) {
        return !p.isSpectator() && (!worn(p, ModItems.HIRO_SWORD_SHARDS.get()).isEmpty() || hilt(p.containerMenu.getCarried()));
    }

    /** The line of a relic's tooltip that says how it is worn, or that it is. */
    public static Component how(ItemStack stack) {
        if (hilt(stack)) return Component.translatable("relic.heroesevolved.belt").withStyle(ChatFormatting.AQUA);
        return Component.translatable("relic.heroesevolved." + (put(stack) ? "worn" : "wear")).withStyle(put(stack) ? ChatFormatting.AQUA : ChatFormatting.DARK_GRAY);
    }

    // ------------------------------------------------------------------ on and off

    /** Puts {@code stack} on, or takes it off. (The hilt is on already.) */
    public static void toggle(ServerPlayer p, ItemStack stack) {
        if (hilt(stack)) return;
        boolean on = !wears(p, stack);
        if (on) {
            var pack = p.getInventory();
            for (int i = 0; i < pack.getContainerSize(); i++) if (wears(p, pack.getItem(i))) off(pack.getItem(i));
            CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putUUID(BY, p.getUUID()));
        } else off(stack);
        p.displayClientMessage(Component.translatable("relic.heroesevolved." + (on ? "put_on" : "taken_off"), stack.getHoverName()).withStyle(ChatFormatting.AQUA), true);
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), on ? SoundEvents.ARMOR_EQUIP_CHAIN.value() : SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.PLAYERS, .8F, on ? .9F : 1);
        look(p);
    }

    private static void off(ItemStack stack) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.remove(BY));
    }

    /** It lies on the ground: nobody wears it. */
    public static void fell(ItemStack stack) { if (put(stack)) off(stack); }

    // ------------------------------------------------------------------ what others see

    /** What {@code p} has on now. */
    public static RelicsWornPayload seen(ServerPlayer p) {
        int what = 0, light = 0;
        if (!p.isSpectator()) {
            if (!worn(p, ModItems.SHIPS_COMPASS.get()).isEmpty()) what |= COMPASS;
            ItemStack lens = worn(p, ModItems.LIGHTHOUSE_LENS.get());
            if (!lens.isEmpty()) { what |= LENS; light = LighthouseLensItem.shown(lens); }
            if (hilt(p)) what |= HILT;
            if (!worn(p, ModItems.RED_SIGNAL_LAMP.get()).isEmpty()) what |= LAMP;
            if (RedSignalLampItem.holds(RedSignalLampItem.on(p), p.level()) > 0) light |= LAMP_UP;
        }
        return new RelicsWornPayload(p.getId(), what, light);
    }

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer p && (p.tickCount + p.getId()) % LOOK == 0) look(p);
    }

    /** Tells everyone if what {@code p} has on isn't what they were last told. */
    static void look(ServerPlayer p) {
        RelicsWornPayload now = seen(p), was = SHOWN.put(p, now);
        if (now.equals(was) || was == null && now.what() == 0) return;
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, now);
    }

    @SubscribeEvent
    public static void watched(PlayerEvent.StartTracking event) {
        if (!(event.getTarget() instanceof ServerPlayer worn) || !(event.getEntity() instanceof ServerPlayer watcher)) return;
        RelicsWornPayload now = seen(worn);
        if (now.what() != 0) PacketDistributor.sendToPlayer(watcher, now);
    }

    /** The world was changed under them: their own screen has forgotten. */
    @SubscribeEvent
    public static void moved(PlayerEvent.PlayerChangedDimensionEvent event) { SHOWN.remove(event.getEntity()); }
}

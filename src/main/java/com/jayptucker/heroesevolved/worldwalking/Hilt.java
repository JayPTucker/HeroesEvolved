package com.jayptucker.heroesevolved.worldwalking;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;

/**
 * There is one hilt of Hiro's sword and no more. A Worldwalker who hasn't got it (left in the old world, or in a chest nobody
 * can get to) is handed it by Peter ({@code reborn/HiltLesson}), and from then on it is the one there is: each carries which
 * it was, and an older one is gone the moment anybody comes upon it, in a pack, in a chest or on the ground.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Hilt {
    private static final String WHICH = "hilt", OPENS = "door";

    private Hilt() {}

    public static boolean is(ItemStack stack) { return stack.is(ModItems.HIRO_SWORD_SHARDS.get()); }
    private static int which(ItemStack stack) { return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getInt(WHICH); }
    private static void which(ItemStack stack, int now) { CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putInt(WHICH, now)); }

    /** Whether whoever carries it knows what it opens, for its tooltip: only the server does. */
    public static boolean opens(ItemStack stack) { return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getBoolean(OPENS); }

    /** Whether {@code stack} is a hilt that another has taken the place of. */
    static boolean old(MinecraftServer server, ItemStack stack) { return server != null && is(stack) && which(stack) != WalkerData.get(server).hilt(); }

    /** Whether {@code p} has the hilt on them. */
    public static boolean has(ServerPlayer p) {
        return p.getInventory().contains(stack -> is(stack) && !old(p.getServer(), stack)) || is(p.containerMenu.getCarried()) && !old(p.getServer(), p.containerMenu.getCarried());
    }

    /** Puts the hilt in {@code p}'s hands, from wherever it was: any other there is, is the old one now. */
    public static ItemStack hand(ServerPlayer p) {
        WalkerData data = WalkerData.get(p.getServer());
        data.hilt(data.hilt() + 1);
        ItemStack stack = new ItemStack(ModItems.HIRO_SWORD_SHARDS.get());
        which(stack, data.hilt());
        if (!p.getInventory().add(stack.copy())) p.drop(stack.copy(), false);
        return stack;
    }

    /** Hiro's sword has just broken (again: the console can go back to before it did): what is left of it now is the first. */
    public static void broke(MinecraftServer server) { WalkerData.get(server).hilt(0); }

    /** In a pack, every tick: true if it is gone. Whoever is in creative gets to keep the one they took out. */
    public static boolean carried(ItemStack stack, ServerPlayer p) {
        if (!old(p.getServer(), stack)) {
            boolean knows = NewPowers.wields(p, NewPowers.WORLDWALKING) && ShopDoor.knows(p);
            if (opens(stack) != knows) CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> { if (knows) tag.putBoolean(OPENS, true); else tag.remove(OPENS); });
            return false;
        }
        if (p.isCreative()) { which(stack, WalkerData.get(p.getServer()).hilt()); return false; }
        stack.setCount(0);
        gone(p);
        return true;
    }
    /** On the ground: true if it is gone. */
    public static boolean lies(ItemEntity item) {
        if (!old(item.getServer(), item.getItem())) return false;
        item.level().playSound(null, item.blockPosition(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 1, .6F);
        item.discard();
        return true;
    }
    private static void gone(ServerPlayer p) {
        p.level().playSound(null, p.blockPosition(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 1, .6F);
        p.sendSystemMessage(Component.translatable("worldwalking.heroesevolved.hilt.gone").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
    }

    @SubscribeEvent
    public static void opened(PlayerContainerEvent.Open event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.isCreative()) return;
        boolean any = false;
        for (Slot slot : event.getContainer().slots) if (slot.container != p.getInventory() && old(p.getServer(), slot.getItem())) { slot.set(ItemStack.EMPTY); any = true; }
        if (any) gone(p);
    }
}

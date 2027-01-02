package com.jayptucker.heroesevolved.combat;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.endgame.Spent;
import com.jayptucker.heroesevolved.story.sylar.FrozenCityFight;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

import javax.annotation.Nullable;

/**
 * Whoever a fight has put down on one knee, and the one question for it ({@link #down}): out of lives in the End ({@link Spent}), whom nobody can
 * lift, or beaten in Sylar's fight in the frozen city ({@link FrozenCityFight#kneeling}), until a friend holds use on them. No power answers them
 * ({@code dampener/Dampening}), no gun fires ({@code weapons/Jamming}), and they have no hands. Server side.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class OneKnee {
    private OneKnee() {}

    public static boolean down(@Nullable Entity entity) {
        return entity instanceof ServerPlayer p && (Spent.down(p) || FrozenCityFight.kneeling(p));
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void useItem(PlayerInteractEvent.RightClickItem event) { if (down(event.getEntity())) event.setCanceled(true); }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void useBlock(PlayerInteractEvent.RightClickBlock event) { if (down(event.getEntity())) event.setCanceled(true); }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void hitBlock(PlayerInteractEvent.LeftClickBlock event) { if (down(event.getEntity())) event.setCanceled(true); }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void touchAt(PlayerInteractEvent.EntityInteractSpecific event) { if (down(event.getEntity())) event.setCanceled(true); }

    /** A friend's hand: held on someone in the frozen city it lifts them; for someone out of lives there is nothing it can do. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void touch(PlayerInteractEvent.EntityInteract event) {
        if (down(event.getEntity())) { event.setCanceled(true); return; }
        if (!(event.getEntity() instanceof ServerPlayer friend) || !(event.getTarget() instanceof ServerPlayer p) || !down(p)) return;
        if (Spent.down(p)) friend.displayClientMessage(Component.translatable("lives.heroesevolved.spent.help", p.getDisplayName()), true);
        else {
            FrozenCityFight.help(p, friend);
            event.setCancellationResult(InteractionResult.SUCCESS);
        }
        event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void attack(AttackEntityEvent event) { if (down(event.getEntity())) event.setCanceled(true); }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void mine(BlockEvent.BreakEvent event) { if (down(event.getPlayer())) event.setCanceled(true); }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void place(BlockEvent.EntityPlaceEvent event) { if (down(event.getEntity())) event.setCanceled(true); }

    @SubscribeEvent
    public static void pickup(ItemEntityPickupEvent.Pre event) { if (down(event.getPlayer())) event.setCanPickup(TriState.FALSE); }
}

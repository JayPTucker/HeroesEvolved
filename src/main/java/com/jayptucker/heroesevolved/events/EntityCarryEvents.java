package com.jayptucker.heroesevolved.events;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.entity.EntityCarryService;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ambient.AmbientCreature;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.WaterAnimal;
import com.jayptucker.heroesevolved.regeneration.BodyService;
import com.jayptucker.heroesevolved.time.TemporalSharing;
import com.jayptucker.heroesevolved.time.intro.TimeIntroService;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * One attached riding graph, with cleanup for both the carrier and the passenger.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class EntityCarryEvents {
    private EntityCarryEvents() {
    }

    /**
     * Sneak + use with an empty hand on an animal is a carry, taken before any other mod sees the click. Animal mods
     * (Carry On among them, at HIGH) cancel that same click on their own creatures, so a NORMAL handler never ran and
     * nothing could be picked up. The plain-use packet may never come at all when the client's own {@code interactAt}
     * answered (a mod's creature or its client handler), so the positioned use is claimed too; the second packet of
     * the same click then finds the animal already in your arms and is swallowed rather than passed to the mob.
     * People and held items keep the ordinary handler below, after our own scenes and items have had their say.
     * Since no claim mod sees the click first, {@code EntityCarryService.canPickUp} asks the protection itself
     * ({@code belongsElsewhere}: someone else's pet, or an animal where the player may not interact) and refuses a viber
     * walking in a vision; a refused click is left uncancelled for the game and other mods.
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onAnimalInteract(PlayerInteractEvent.EntityInteract event) {
        if (claimsAnimal(event, event.getTarget())) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onAnimalInteractAt(PlayerInteractEvent.EntityInteractSpecific event) {
        if (claimsAnimal(event, event.getTarget())) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    /** Whether this click lifts (or already lifted) {@code target}, an animal, into the player's arms. */
    public static boolean claimsAnimal(PlayerInteractEvent event, Entity target) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getHand() != InteractionHand.MAIN_HAND
                || !player.isShiftKeyDown() || !player.getMainHandItem().isEmpty() || !animal(target)) return false;
        if (EntityCarryService.carrierOf(target) == player) return true;
        // Ours that come first: the Last Day's city decides every use there, a stopped-time field's touch invites
        // the creature in, and a missing arm can't lift anything.
        if (TimeIntroService.isCity(player.level()) || TemporalSharing.active(player)
                || !BodyService.canUseHand(player, InteractionHand.MAIN_HAND)) return false;
        return EntityCarryService.pickUp(player, target, EntityCarryService.ORDINARY_REACH);
    }

    /** Animals in the game's sense, which every animal mod's creatures extend: farm, water and ambient ones. */
    private static boolean animal(Entity target) {
        return target instanceof Animal || target instanceof WaterAnimal || target instanceof AmbientCreature;
    }

    @SubscribeEvent
    public static void onEntityInteract(
            PlayerInteractEvent.EntityInteract event
    ) {
        if (!(event.getEntity() instanceof ServerPlayer player)
                || event.getHand() != InteractionHand.MAIN_HAND
                || !player.isShiftKeyDown()) {
            return;
        }

        Entity target = event.getTarget();
        if (!canPickUp(player, target)) {
            if (target instanceof net.minecraft.world.entity.LivingEntity && !com.jayptucker.heroesevolved.entity.CarryGeometry.liftable(target, false))
                player.displayClientMessage(net.minecraft.network.chat.Component.translatable("carry.heroesevolved.too_big"), true);
            return;
        }

        if (EntityCarryService.pickUp(player, target, EntityCarryService.ORDINARY_REACH)) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    @SubscribeEvent
    public static void onRightClickBlock(
            PlayerInteractEvent.RightClickBlock event
    ) {
        if (!(event.getEntity() instanceof ServerPlayer player)
                || event.getHand() != InteractionHand.MAIN_HAND
                || !player.isShiftKeyDown()
                || !EntityCarryService.isCarrying(player)) {
            return;
        }

        BlockPos placementBlock = event.getPos().relative(event.getFace());
        Vec3 destination = Vec3.atBottomCenterOf(placementBlock);
        if (EntityCarryService.setDown(player, destination)) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    private static boolean canPickUp(ServerPlayer player, Entity target) {
        return EntityCarryService.canPickUp(player, target, EntityCarryService.ORDINARY_REACH);
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            EntityCarryService.tick(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            EntityCarryService.release(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerChangedDimension(
            PlayerEvent.PlayerChangedDimensionEvent event
    ) {
        // Without this the anchor stayed behind in the old dimension and
        // dragged the carried entity to the player's new coordinates there.
        if (event.getEntity() instanceof ServerPlayer player) {
            EntityCarryService.release(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerDeath(
            net.neoforged.neoforge.event.entity.living.LivingDeathEvent event
    ) {
        EntityCarryService.releaseEntity(event.getEntity());
    }

    @SubscribeEvent
    public static void onEntityJoined(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide()) EntityCarryService.recover(event.getEntity());
    }

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) EntityCarryService.recover(player);
    }

    @SubscribeEvent
    public static void onServerStopping(net.neoforged.neoforge.event.server.ServerStoppingEvent event) {
        EntityCarryService.releaseAll();
    }

    @SubscribeEvent
    public static void onCarriedEntityAttacked(LivingIncomingDamageEvent event) {
        // Invulnerability is the primary safeguard; cancelling this event as
        // well prevents attack animations and edge-case mod damage while an
        // entity is visibly being carried.
        if (EntityCarryService.isBeingCarried(event.getEntity())) {
            event.setCanceled(true);
        }
    }
}

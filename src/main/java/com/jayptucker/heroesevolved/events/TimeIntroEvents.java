package com.jayptucker.heroesevolved.events;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.time.intro.TimeIntroService;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Mob;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The city is a vision: players cannot die, loot it, or build an escape portal. Travellers fighting Sylar in the way back ({@code WayBack.fighting}) break, build, use
 * and strike as anywhere, and what they change is put back.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class TimeIntroEvents {
    private TimeIntroEvents() {}

    @SubscribeEvent public static void tick(ServerTickEvent.Post event) {
        TimeIntroService.tick(event.getServer());
        com.jayptucker.heroesevolved.time.wayback.WayBack.tick(event.getServer());
    }
    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            TimeIntroService.login(player);
            com.jayptucker.heroesevolved.time.wayback.WayBack.seen(player);
        }
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            TimeIntroService.logout(player);
            com.jayptucker.heroesevolved.time.wayback.WayBack.release(player);
            com.jayptucker.heroesevolved.time.wayback.WayBackVision.logout(player);
        }
    }
    @SubscribeEvent public static void respawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) TimeIntroService.login(player);
    }
    /**
     * Highest, so everyone is home before other mods close for the night: FTB Quests drops its quests on this event and
     * crashes on a player who changes world after it (docs/agents/servers.md, "The server is stopping").
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void stopping(ServerStoppingEvent event) {
        com.jayptucker.heroesevolved.time.wayback.WayBack.shutdown(event.getServer());
        TimeIntroService.shutdown(event.getServer());
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void damage(LivingIncomingDamageEvent event) {
        // The vision's one hurt gets through: a hand reached into Ted's heat (never past a few hearts; see TimeIntroService).
        if (event.getEntity() instanceof ServerPlayer player && TimeIntroService.burning(player)
                && event.getSource().is(com.jayptucker.heroesevolved.hazard.HazardDamage.MELTDOWN)) return;
        if (event.getEntity() instanceof ServerPlayer player && TimeIntroService.isVisiting(player)) event.setCanceled(true);
    }
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void death(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && TimeIntroService.isVisiting(player)) {
            event.setCanceled(true);
            player.setHealth(Math.max(1, player.getHealth()));
        } else if (event.getEntity() instanceof ServerPlayer player
                && com.jayptucker.heroesevolved.time.wayback.WayBack.spare(player)) {
            // Nobody dies in the past (time/wayback).
            event.setCanceled(true);
        }
    }

    @SubscribeEvent public static void spawn(EntityJoinLevelEvent event) {
        // Gravel that slides and lands on something it can't rest on would drop itself as an item; not in the city.
        if (!event.getLevel().isClientSide() && TimeIntroService.isCity(event.getLevel())
                && event.getEntity() instanceof net.minecraft.world.entity.item.ItemEntity item && item.getOwner() == null
                && (item.getItem().is(net.minecraft.world.item.Items.GRAVEL) || item.getItem().is(net.minecraft.world.item.Items.FLINT))) {
            event.setCanceled(true);
            return;
        }
        // Server only. The event also fires as a client receives each entity, and a client knows neither the
        // scene tags nor the vision's crowd, so it would turn away everyone in the vision.
        if (!event.getLevel().isClientSide() && TimeIntroService.isCity(event.getLevel()) && event.getEntity() instanceof Mob
                && !TimeIntroService.isCurrentCrowd(event.getEntity())
                && !com.jayptucker.heroesevolved.time.wayback.WayBackVision.isFigure(event.getEntity())
                && !com.jayptucker.heroesevolved.time.wayback.WayBackPast.isFigure(event.getEntity())) event.setCanceled(true);
    }
    /** In the way back, a hand laid on your own past self (the hall, or the earlier visit walking up) shakes the frozen city. */
    @SubscribeEvent public static void touch(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteract event) {
        if (event.getEntity() instanceof ServerPlayer player && TimeIntroService.isCity(player.level())
                && com.jayptucker.heroesevolved.time.wayback.WayBackPast.touched(player, event.getTarget())) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
        }
    }
    @SubscribeEvent public static void breaking(BlockEvent.BreakEvent event) {
        if (!TimeIntroService.isCity(event.getPlayer().level())) return;
        // In the way back, anything from the street up may be broken the whole trip (by hand, or a power once Sylar's
        // fight is on); it is put back when everyone goes home. Its debris hangs in the frozen air (TemporalParticleMixin).
        if (com.jayptucker.heroesevolved.time.wayback.WayBack.changing(event.getPlayer())) {
            if (!travellerChanges(event.getPlayer(), event.getPos())) event.setCanceled(true);
            return;
        }
        event.setCanceled(true);
    }
    /** Nothing broken in the city drops anything (its gravel included): it's a memory, not a quarry. */
    @SubscribeEvent public static void drops(net.neoforged.neoforge.event.level.BlockDropsEvent event) {
        if (TimeIntroService.isCity(event.getLevel())) event.setCanceled(true);
    }
    @SubscribeEvent public static void placing(BlockEvent.EntityPlaceEvent event) {
        if (event.getEntity() == null || !TimeIntroService.isCity(event.getEntity().level())) return;
        // In the way back a traveller may build from the street up the whole trip (by hand, or a power in the fight); it
        // is put back when everyone goes home.
        if (event.getEntity() instanceof net.minecraft.world.entity.player.Player player
                && com.jayptucker.heroesevolved.time.wayback.WayBack.changing(player)
                && travellerChanges(player, event.getPos())) return;
        event.setCanceled(true);
    }

    /**
     * A traveller in the way back breaks or builds at {@code pos}: from the street up it is allowed and recorded for the
     * put-back ({@code WayBackPast.changed}); the road and what is under it hold, and the bar says so (at most every
     * {@link #ROAD_REST} ticks: a power's area break, or a rewind's put-back, asks for many blocks at once). A client
     * only predicts it, and never touches the server's record.
     */
    private static boolean travellerChanges(net.minecraft.world.entity.player.Player player, net.minecraft.core.BlockPos pos) {
        if (player.level().isClientSide()) return pos.getY() >= com.jayptucker.heroesevolved.time.intro.city.CityGrid.STREET_Y;
        if (com.jayptucker.heroesevolved.time.wayback.WayBackPast.changed(pos)) return true;
        long now = player.level().getGameTime();
        Long told = ROAD_TOLD.get(player.getUUID());
        if (told == null || now - told >= ROAD_REST || now < told) { // (Behind it: another world, opened after the one it was stamped in.)
            ROAD_TOLD.put(player.getUUID(), now);
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("wayback.heroesevolved.road_holds")
                    .withStyle(net.minecraft.ChatFormatting.GRAY), true);
        }
        return false;
    }
    /** Ticks between two "the street holds" lines to the same traveller. */
    private static final int ROAD_REST = 100;
    private static final java.util.Map<java.util.UUID, Long> ROAD_TOLD = new java.util.HashMap<>();
    @SubscribeEvent public static void rightBlock(PlayerInteractEvent.RightClickBlock event) {
        // Fighting Sylar in the way back, the city's blocks are used as anywhere (what is built is put back).
        if (com.jayptucker.heroesevolved.time.wayback.WayBack.fighting(event.getEntity())) return;
        // The rest of the trip a traveller may still build (placing goes through here first), but uses nothing.
        if (com.jayptucker.heroesevolved.time.wayback.WayBack.changing(event.getEntity())
                && event.getItemStack().getItem() instanceof net.minecraft.world.item.BlockItem) {
            event.setUseBlock(net.neoforged.neoforge.common.util.TriState.FALSE);
            return;
        }
        if (TimeIntroService.isCity(event.getLevel())) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.FAIL);
        }
    }
    @SubscribeEvent public static void rightItem(PlayerInteractEvent.RightClickItem event) {
        // Fighting Sylar in the way back, items are used as anywhere: food, bows, potions.
        if (TimeIntroService.isCity(event.getLevel()) && !com.jayptucker.heroesevolved.time.wayback.WayBack.fighting(event.getEntity())) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.FAIL);
        }
    }
    /** Before the ordinary carry's own handler, so the city decides what may be lifted (and how) first. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void interact(PlayerInteractEvent.EntityInteract event) {
        if (TimeIntroService.isCity(event.getLevel())) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.FAIL);
        }
    }

    @SubscribeEvent public static void attack(AttackEntityEvent event) {
        // Fighting Sylar in the way back, blows land (his own rules take them: FrozenCityFight.hurt).
        if (TimeIntroService.isCity(event.getEntity().level()) && !com.jayptucker.heroesevolved.time.wayback.WayBack.fighting(event.getEntity()))
            event.setCanceled(true);
    }
}

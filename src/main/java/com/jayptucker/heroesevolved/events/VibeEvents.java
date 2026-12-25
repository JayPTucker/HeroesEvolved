package com.jayptucker.heroesevolved.events;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.vibe.Belongings;
import com.jayptucker.heroesevolved.vibe.BlockMemory;
import com.jayptucker.heroesevolved.vibe.BreachProjectiles;
import com.jayptucker.heroesevolved.vibe.VibeService;
import com.jayptucker.heroesevolved.vibe.VibeSight;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class VibeEvents {
    private VibeEvents() {}

    @SubscribeEvent public static void tick(ServerTickEvent.Post event) { VibeService.tick(event.getServer()); }
    /** Highest: a vision ends in another world than it began in (docs/agents/servers.md, "The server is stopping"). */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void stop(ServerStoppingEvent event) { VibeService.clear(); }

    @SubscribeEvent public static void damage(LivingDamageEvent.Post event) {
        if (event.getNewDamage() > 0 && event.getSource().getEntity() instanceof LivingEntity attacker) {
            VibeSight.record(event.getEntity(), attacker);
            VibeSight.wounded(event.getEntity(), attacker);
        }
        // Same Wavelength: a blow on one of a tuned pair rings down the string into the other.
        if (!event.getEntity().level().isClientSide())
            com.jayptucker.heroesevolved.vibe.SameWavelength.struck(event.getEntity(), event.getNewDamage());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void beforeProjectileTick(EntityTickEvent.Pre event) {
        var entity = event.getEntity();
        if (entity instanceof Projectile shot
                && shot.level() instanceof ServerLevel level
                && BreachProjectiles.beforeTick(level, shot)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent public static void projectile(ProjectileImpactEvent event) {
        var shot = event.getProjectile();
        if (!(shot.level() instanceof ServerLevel level)) return;
        var to = event.getRayTraceResult().getLocation();
        if (com.jayptucker.heroesevolved.vibe.Guards.intercept(level, shot, shot.position(), to)) event.setCanceled(true);
    }

    /** A rift beast never turns on its owner or their friends, drops nothing (nor does a monster sent Somewhere Else), and never outlives the server's memory of it. */
    @SubscribeEvent public static void beastTarget(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent event) {
        if (com.jayptucker.heroesevolved.vibe.VibeBeast.refuses(event.getEntity(), event.getNewAboutToBeSetTarget()))
            event.setNewAboutToBeSetTarget(null);
    }

    @SubscribeEvent public static void beastDrops(net.neoforged.neoforge.event.entity.living.LivingDropsEvent event) {
        if (com.jayptucker.heroesevolved.vibe.VibeBeast.isBeast(event.getEntity()) || com.jayptucker.heroesevolved.vibe.RiftFall.sentAway(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent public static void beastExperience(net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent event) {
        if (com.jayptucker.heroesevolved.vibe.VibeBeast.isBeast(event.getEntity()) || com.jayptucker.heroesevolved.vibe.RiftFall.sentAway(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent public static void beastJoin(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() && com.jayptucker.heroesevolved.vibe.VibeBeast.orphan(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent public static void visionBodyJoin(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() && com.jayptucker.heroesevolved.vibe.VibeVisions.orphan(event.getEntity())) event.setCanceled(true);
    }

    // --- A viber walking in a vision touches nothing there (Trello #278) ---

    private static boolean ghost(net.minecraft.world.entity.Entity entity) {
        return com.jayptucker.heroesevolved.vibe.VibeVisions.ghost(entity);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void ghostUseBlock(PlayerInteractEvent.RightClickBlock event) {
        if (ghost(event.getEntity())) { event.setCanceled(true); event.setCancellationResult(net.minecraft.world.InteractionResult.FAIL); }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void ghostUseItem(PlayerInteractEvent.RightClickItem event) {
        if (ghost(event.getEntity())) { event.setCanceled(true); event.setCancellationResult(net.minecraft.world.InteractionResult.FAIL); }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void ghostUseEntity(PlayerInteractEvent.EntityInteract event) {
        if (ghost(event.getEntity())) { event.setCanceled(true); event.setCancellationResult(net.minecraft.world.InteractionResult.FAIL); }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void ghostUseEntityAt(PlayerInteractEvent.EntityInteractSpecific event) {
        if (ghost(event.getEntity())) { event.setCanceled(true); event.setCancellationResult(net.minecraft.world.InteractionResult.FAIL); }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void ghostHit(PlayerInteractEvent.LeftClickBlock event) {
        if (ghost(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void ghostAttack(net.neoforged.neoforge.event.entity.player.AttackEntityEvent event) {
        if (ghost(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void ghostPickup(net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent.Pre event) {
        if (ghost(event.getPlayer())) event.setCanPickup(net.neoforged.neoforge.common.util.TriState.FALSE);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void ghostHurt(net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent event) {
        if (ghost(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void ghostTargeted(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent event) {
        if (ghost(event.getNewAboutToBeSetTarget())) event.setCanceled(true);
    }

    /** Beds, chests, furnaces and the like remember who placed them, for a viber's touch. */
    @SubscribeEvent public static void placed(net.neoforged.neoforge.event.level.BlockEvent.EntityPlaceEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getLevel() instanceof ServerLevel level)
            com.jayptucker.heroesevolved.vibe.VibeVisions.placed(level, event.getPos(), player.getUUID());
    }

    // --- What players do to blocks, and whose things are whose (vibe/BlockMemory, vibe/Belongings) ---

    /**
     * Last, so only a break nothing cancelled is remembered, and only once the tick's end shows the block really gone
     * (BlockMemory.broke): a BreakEvent posted to ask whether a block may change is not a break (AGENTS.md).
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void broken(net.neoforged.neoforge.event.level.BlockEvent.BreakEvent event) {
        if (event.getLevel() instanceof ServerLevel level)
            BlockMemory.broke(level, event.getPos(), event.getState(), event.getPlayer());
    }

    @SubscribeEvent public static void settleBreaks(ServerTickEvent.Post event) { BlockMemory.settle(); }

    @SubscribeEvent public static void forgetBreaks(ServerStoppingEvent event) { BlockMemory.clearPending(); }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void builtHere(net.neoforged.neoforge.event.level.BlockEvent.EntityPlaceEvent event) {
        if (event.getEntity() instanceof net.minecraft.world.entity.player.Player player && event.getLevel() instanceof ServerLevel level)
            BlockMemory.note(level, event.getPos(), event.getPlacedBlock(), BlockMemory.Kind.PLACED, player);
    }

    /** A blast a player set off (TNT they lit, a power's explosion): every block it takes, merged per chunk. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void blasted(net.neoforged.neoforge.event.level.ExplosionEvent.Detonate event) {
        if (!(event.getLevel() instanceof ServerLevel level)
                || !(event.getExplosion().getIndirectSourceEntity() instanceof net.minecraft.world.entity.player.Player player)) return;
        for (net.minecraft.core.BlockPos pos : event.getAffectedBlocks())
            if (level.hasChunkAt(pos)) BlockMemory.note(level, pos, level.getBlockState(pos), BlockMemory.Kind.BLASTED, player);
    }

    @SubscribeEvent public static void pickedUp(net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent.Post event) {
        if (event.getPlayer() instanceof ServerPlayer player) Belongings.claimAll(player);
    }

    @SubscribeEvent public static void crafted(PlayerEvent.ItemCraftedEvent event) { Belongings.claim(event.getCrafting(), event.getEntity()); }
    @SubscribeEvent public static void smelted(PlayerEvent.ItemSmeltedEvent event) { Belongings.claim(event.getSmelting(), event.getEntity()); }

    /** What was taken from a chest (or a villager, or an anvil) is the carrier's if it was nobody's. */
    @SubscribeEvent public static void closed(net.neoforged.neoforge.event.entity.player.PlayerContainerEvent.Close event) {
        if (event.getEntity() instanceof ServerPlayer player) Belongings.claimAll(player);
    }

    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            com.jayptucker.heroesevolved.vibe.VibeVisions.login(player);
            Belongings.claimAll(player);
        }
    }

    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) VibeService.forget(player);
    }

    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        // A vision's own crossing (into Odessa and home) is not leaving: it would end the vision as it began.
        if (event.getEntity() instanceof ServerPlayer player && !com.jayptucker.heroesevolved.vibe.VibeVisions.crossing())
            VibeService.forget(player);
    }

    @SubscribeEvent public static void death(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) VibeService.forget(player);
    }
}

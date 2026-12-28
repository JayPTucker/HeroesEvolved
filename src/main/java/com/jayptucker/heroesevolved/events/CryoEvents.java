package com.jayptucker.heroesevolved.events;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.cryo.CryoService;
import com.jayptucker.heroesevolved.cryo.TerrainFrost;
import com.jayptucker.heroesevolved.cryo.TemporaryBlocks;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Mob;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class CryoEvents {
    @SubscribeEvent public static void chunkLoaded(net.neoforged.neoforge.event.level.ChunkEvent.Load event) {
        if (event.getLevel() instanceof net.minecraft.server.level.ServerLevel level
                && event.getChunk() instanceof net.minecraft.world.level.chunk.LevelChunk chunk) TemporaryBlocks.recover(level, chunk);
    }
    private CryoEvents() {
    }

    /** What stands only for a while (ice, a bank of earth thrown up, cover) is no quarry: a copy of an ore would be a second ore. */
    @SubscribeEvent public static void drops(net.neoforged.neoforge.event.level.BlockDropsEvent event) {
        if (TemporaryBlocks.borrowed(event.getLevel(), event.getPos(), event.getState())) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onServerTick(ServerTickEvent.Post event) {
        CryoService.tick(event.getServer());
        TerrainFrost.tick();
        TemporaryBlocks.tick(event.getServer());
    }

    /**
     * Temporary ice must never be saved into the world. Highest: a whiteout ends by shattering whoever it froze, which
     * can kill them (docs/agents/servers.md, "The server is stopping").
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onServerStopping(ServerStoppingEvent event) {
        CryoService.clear();
        TerrainFrost.clear();
        TemporaryBlocks.meltAll();
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onEntityTick(EntityTickEvent.Pre event) {
        if (!event.getEntity().level().isClientSide && CryoService.shouldPauseMob(event.getEntity())) {
            // NoAI is deliberately never changed: it would otherwise survive a save/crash.
            event.getEntity().invulnerableTime = Math.max(0, event.getEntity().invulnerableTime - 1);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent public static void onTracking(PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer player) CryoService.syncTo(player, event.getTarget());
    }
    @SubscribeEvent public static void onDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) CryoService.stopAll(player);
    }
    @SubscribeEvent public static void onFrozenAttack(AttackEntityEvent event) {
        if (CryoService.isFrozen(event.getEntity())) {
            if (event.getEntity() instanceof ServerPlayer player) CryoService.struggle(player);
            event.setCanceled(true);
        }
    }
    @SubscribeEvent public static void onFrozenItem(PlayerInteractEvent.RightClickItem event) {
        if (CryoService.isFrozen(event.getEntity())) event.setCanceled(true);
    }
    @SubscribeEvent public static void onFrozenBlock(PlayerInteractEvent.RightClickBlock event) {
        if (CryoService.isFrozen(event.getEntity())) event.setCanceled(true);
    }
    @SubscribeEvent public static void onFrozenEntity(PlayerInteractEvent.EntityInteract event) {
        if (CryoService.isFrozen(event.getEntity())) event.setCanceled(true);
    }
    @SubscribeEvent public static void onFrozenPreciseEntity(PlayerInteractEvent.EntityInteractSpecific event) {
        if (CryoService.isFrozen(event.getEntity())) event.setCanceled(true);
    }
    @SubscribeEvent public static void onFrozenMining(PlayerInteractEvent.LeftClickBlock event) {
        if (CryoService.isFrozen(event.getEntity())) {
            if (event.getEntity() instanceof ServerPlayer player) CryoService.struggle(player);
            event.setCanceled(true);
        }
    }
    @SubscribeEvent public static void onFrozenBreak(net.neoforged.neoforge.event.level.BlockEvent.BreakEvent event) {
        if (CryoService.isFrozen(event.getPlayer())) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        boolean freezing = event.getSource().is(DamageTypeTags.IS_FREEZING)
                || com.jayptucker.heroesevolved.weapons.PowerWeapons.isColdBullet(event.getSource().getDirectEntity());

        // Tracy cannot freeze, but heat is her weakness.
        if (event.getEntity() instanceof ServerPlayer victim && hasAwakenedCryokinesis(victim)
                && !EclipseService.arePowersSuppressed(victim)) {
            if (freezing) {
                event.setCanceled(true);
                return;
            }
            if (com.jayptucker.heroesevolved.pyro.PyroService.fiery(event.getSource())) {
                event.setAmount(event.getAmount() * 1.25F);
            }
        }

        if (event.getEntity() instanceof ServerPlayer frozen && CryoService.isFrozen(frozen)
                && event.getSource().getEntity() instanceof ServerPlayer helper && helper != frozen
                && (helper.isAlliedTo(frozen) || frozen.isAlliedTo(helper))) {
            CryoService.releaseEntity(frozen);
            event.setCanceled(true);
            return;
        }

        // Frozen solid: any blow shatters the ice for heavy damage.
        event.setAmount(CryoService.onFrozenHit(event.getEntity(), event.getAmount(),
                freezing || CryoService.isApplyingColdDamage()));

        // Cold Touch: a cryokinetic's punches chill whatever they hit.
        if (event.getSource().getEntity() instanceof ServerPlayer attacker
                && event.getSource().getDirectEntity() == attacker
                && event.getSource().is(DamageTypes.PLAYER_ATTACK)
                && !CryoService.isDealingPowerDamage()
                && hasAwakenedCryokinesis(attacker)
                && !EclipseService.arePowersSuppressed(attacker)) {
            CryoService.chill(event.getEntity(), 40, attacker);
        }
    }

    /** Something frozen solid cannot choose a new target. */
    @SubscribeEvent
    public static void onChangeTarget(LivingChangeTargetEvent event) {
        if (event.getEntity() instanceof Mob && CryoService.isFrozen(event.getEntity())
                && event.getNewAboutToBeSetTarget() != null) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            CryoService.stopAll(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            CryoService.stopAll(player);
        }
    }

    public static boolean hasAwakenedCryokinesis(ServerPlayer player) {
        return PlayerAbilityService.getData(player).assignedPower()
                .filter(entry -> entry.getKey().equals(ModAbilities.CRYOKINESIS_ID)
                        && entry.getValue().isUnlocked())
                .isPresent();
    }
}

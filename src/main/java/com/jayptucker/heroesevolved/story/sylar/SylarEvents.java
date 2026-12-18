package com.jayptucker.heroesevolved.story.sylar;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.minecraft.tags.DamageTypeTags;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Sylar's hooks into the game: full-strength swings (which break his concentration), the story's clock (the prisoner and
 * the list, {@link SylarStory}), and keeping the Collection safe to leave (going home after a restart or a logout,
 * getting back what you dropped in his hall when you respawn).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class SylarEvents {
    private static final Map<UUID, Long> SWINGS = new HashMap<>();

    private SylarEvents() {}

    /** Fires before the swing resets the attack meter, so this is where its charge can be read. */
    @SubscribeEvent public static void attack(AttackEntityEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !(event.getTarget() instanceof SylarEntity)) return;
        if (player.getAttackStrengthScale(0.5F) >= 0.9F) swing(player);
        else SWINGS.remove(player.getUUID());
    }

    /** A fully charged swing is landing this tick (tests call this to stand in for one). */
    public static void swing(Player player) { SWINGS.put(player.getUUID(), player.level().getGameTime()); }

    /** Whether the hit landing now is a fully charged swing (each swing counts once). */
    static boolean fullSwing(Player player) {
        Long at = SWINGS.remove(player.getUUID());
        return at != null && player.level().getGameTime() - at <= 1;
    }

    @SubscribeEvent public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        CollectionArena.tick(server);
        SylarVoice.tick(server);
        SylarsWatchItem.tick(server);
        SylarStory.tick(server);
    }

    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        // A restart or a logout mid-fight: nobody stays in his hall without a fight to be in.
        if (CollectionArena.inCollection(player)) {
            SylarEntity boss = CollectionArena.sylar();
            if (boss == null || !boss.party().contains(player)) CollectionArena.sendHome(player);
        }
        if (player.isAlive()) unstash(player);
        // A restart or a logout mid-duel: they go back where he took them from.
        if (player.isAlive() && !CollectionArena.inCollection(player) && SylarData.get(player.getServer()).home(player.getUUID()) != null
                && !SylarDuel.party().contains(player)) SylarDuel.sendHome(player);
    }

    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        SWINGS.remove(event.getEntity().getUUID());
        SylarVoice.forget(event.getEntity().getUUID());
        SylarsWatchItem.forget(event.getEntity().getUUID());
        if (event.getEntity() instanceof ServerPlayer player) SylarStory.left(player);
        if (event.getEntity() instanceof ServerPlayer player && CollectionArena.inCollection(player)) CollectionArena.unsteal(player.getUUID());
    }

    /** Leaving the hall any way but the fight's own: they are no longer owed a way home. */
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && !CollectionArena.moving(player)
                && event.getFrom().equals(SylarGeometry.DIMENSION)) CollectionArena.forget(player);
    }

    /** Nothing touches a fighter he has knocked out. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void incoming(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && CollectionArena.knockedOut(player)
                && !com.jayptucker.heroesevolved.combat.BossGear.unstoppable(event.getSource())) event.setCanceled(true);
    }

    /** The blow that would kill a fighter in his hall knocks them out instead (they wake at home with their things). */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void knockout(LivingDamageEvent.Pre event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !CollectionArena.inCollection(player)) return;
        if (com.jayptucker.heroesevolved.combat.BossGear.unstoppable(event.getSource())) return;
        if (CollectionArena.knockedOut(player)) { event.setNewDamage(0); return; }
        if (event.getNewDamage() >= player.getHealth()) {
            event.setNewDamage(Math.max(0, player.getHealth() - 1));
            CollectionArena.knockOut(player);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void death(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !CollectionArena.inCollection(player)) return;
        // Anything that still kills them there (another mod's damage) knocks them out all the same.
        if (!com.jayptucker.heroesevolved.combat.BossGear.unstoppable(event.getSource())) {
            event.setCanceled(true);
            player.setHealth(1);
            CollectionArena.knockOut(player);
            return;
        }
        CollectionArena.forget(player);
    }

    /** He keeps nothing of yours: what you drop dying in his hall is handed back when you respawn. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void drops(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !CollectionArena.inCollection(player) || event.isCanceled()) return;
        SylarData data = SylarData.get(player.getServer());
        for (ItemEntity drop : event.getDrops()) data.stash(player.getUUID(), drop.getItem(), player.registryAccess());
        event.getDrops().clear();
        event.setCanceled(true);
    }

    @SubscribeEvent public static void respawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) unstash(player);
    }

    private static void unstash(ServerPlayer player) {
        SylarData data = SylarData.get(player.getServer());
        if (!data.hasStash(player.getUUID())) return;
        for (var stack : data.unstash(player.getUUID(), player.registryAccess()))
            if (!player.getInventory().add(stack)) player.drop(stack, false);
        SylarVoice.narrate(player, "story.heroesevolved.sylar.narrate.returned_items");
    }

    @SubscribeEvent public static void stop(ServerStoppingEvent event) {
        CollectionArena.reset(event.getServer());
        SylarStory.reset();
        SylarVoice.clear();
        SylarDrain.clear();
        SylarMimicry.clear();
        SWINGS.clear();
    }
}

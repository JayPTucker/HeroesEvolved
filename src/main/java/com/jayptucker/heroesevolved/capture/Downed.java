package com.jayptucker.heroesevolved.capture;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.company.CompanyAgentEntity;
import com.jayptucker.heroesevolved.company.CompanyAttention;
import com.jayptucker.heroesevolved.company.CompanyDrone;
import com.jayptucker.heroesevolved.network.DownedPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Downed (December 2026, the user's choice: "Company blows only"). A blow from a Company agent (or its drone) that would
 * kill a player instead drops them: {@link #HEALTH} health, crawling, no hands and no power, for {@link #BLEED} ticks.
 * <ul>
 *   <li>A friend crouching with an empty hand helps them up ({@link #revive}).</li>
 *   <li>An agent who reaches them first cuffs them, and the Company takes them to a holding camp ({@link Capture}).</li>
 *   <li>If nobody comes, they bleed out: an ordinary death.</li>
 * </ul>
 * Any other blow that lands while they are down is taken as it comes (a second lethal blow kills). Only while the Company
 * is about at all ({@link CompanyAttention#enabled}), and never in creative.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Downed {
    private Downed() {}

    public static final int BLEED = 600;
    public static final float HEALTH = 2, REVIVED = 6;

    /** Who is down, and the game tick they bleed out at, and the agent who put them there. */
    private record Down(ServerPlayer player, long until, UUID by) {}
    private static final Map<UUID, Down> DOWN = new HashMap<>();

    /** On a client: ticks before the local player bleeds out (0: not down). */
    public static final int[] CLIENT_LEFT = {0};
    /** On a client: the ids of the downed players it can see (itself included). */
    public static final java.util.Set<Integer> CLIENT = java.util.concurrent.ConcurrentHashMap.newKeySet();

    /**
     * The one question: whether {@code entity} is a downed player. A traveller down on one knee in Sylar's second fight
     * ({@code FrozenCityFight.kneeling}) is down too: no power, no gun, no hands, until a friend lifts them. So is whoever
     * is out of lives in the End ({@code endgame/Spent}), whom nobody can lift.
     */
    public static boolean downed(Entity entity) {
        if (!(entity instanceof Player p)) return false;
        if (p.level().isClientSide) return CLIENT.contains(p.getId());
        return DOWN.containsKey(p.getUUID()) || com.jayptucker.heroesevolved.story.sylar.FrozenCityFight.kneeling(p)
                || com.jayptucker.heroesevolved.endgame.Spent.down(p);
    }

    /** The agent who downed {@code player} (to come and cuff them), or null. */
    public static UUID by(ServerPlayer player) {
        Down d = DOWN.get(player.getUUID());
        return d == null ? null : d.by;
    }

    /** Ticks before {@code player} bleeds out (0 if not down). */
    public static int left(ServerPlayer player) {
        Down d = DOWN.get(player.getUUID());
        return d == null ? 0 : (int) Math.max(0, d.until - player.level().getGameTime());
    }

    /** The agent behind {@code source}, or null (a drone's blow downs too, but has no agent to come). */
    static CompanyAgentEntity company(DamageSource source) {
        Entity e = source.getEntity();
        if (e instanceof CompanyAgentEntity a) return a;
        return source.getDirectEntity() instanceof CompanyAgentEntity a ? a : null;
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void dying(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.isCreative() || p.isSpectator() || downed(p)) return;
        CompanyAgentEntity agent = company(event.getSource());
        if (agent == null && !(event.getSource().getEntity() instanceof CompanyDrone)
                && !(event.getSource().getDirectEntity() instanceof CompanyDrone)) return;
        if (!CompanyAttention.enabled()) return;
        event.setCanceled(true);
        down(p, agent);
    }

    /** The Company wants them breathing: no agent or drone hurts a player it already has (down, or hooded on the road). */
    @SubscribeEvent
    public static void spared(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && Capture.secured(p) && (company(event.getSource()) != null
                || event.getSource().getEntity() instanceof CompanyDrone || event.getSource().getDirectEntity() instanceof CompanyDrone))
            event.setCanceled(true);
    }

    /** ...and none takes one for a target. */
    @SubscribeEvent
    public static void ignored(LivingChangeTargetEvent event) {
        if ((event.getEntity() instanceof CompanyAgentEntity || event.getEntity() instanceof CompanyDrone) && Capture.secured(event.getNewAboutToBeSetTarget()))
            event.setCanceled(true);
    }

    /** Puts {@code p} down by {@code agent} (null: a drone, or a test). */
    public static void down(ServerPlayer p, CompanyAgentEntity agent) {
        p.setHealth(HEALTH);
        p.removeAllEffects();
        DOWN.put(p.getUUID(), new Down(p, p.level().getGameTime() + BLEED, agent == null ? null : agent.getUUID()));
        p.setForcedPose(Pose.SWIMMING);
        p.stopUsingItem();
        p.closeContainer();
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, BLEED, 3, false, false, false));
        p.level().playSound(null, p.blockPosition(), SoundEvents.PLAYER_HURT, SoundSource.PLAYERS, 1F, 0.6F);
        p.sendSystemMessage(Component.translatable("downed.heroesevolved.down").withStyle(ChatFormatting.RED));
        for (ServerPlayer q : p.serverLevel().players())
            if (q != p && q.distanceTo(p) <= 48)
                q.sendSystemMessage(Component.translatable("downed.heroesevolved.friend_down", p.getDisplayName()).withStyle(ChatFormatting.GOLD));
        Capture.come(agent, p);
        sync(p);
    }

    /** Ends {@code p}'s downed state without killing them. */
    public static void end(ServerPlayer p) {
        if (DOWN.remove(p.getUUID()) == null) return;
        p.setForcedPose(null);
        p.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
        sync(p);
    }

    /** A friend helps {@code p} up. */
    public static void revive(ServerPlayer p, ServerPlayer friend) {
        // Out of lives in the End: nothing a friend does has them back on their feet before the fight turns.
        if (com.jayptucker.heroesevolved.endgame.Spent.down(p)) {
            friend.displayClientMessage(Component.translatable("lives.heroesevolved.spent.help", p.getDisplayName()), true);
            return;
        }
        end(p);
        p.setHealth(REVIVED);
        p.level().playSound(null, p.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.6F, 1.6F);
        p.sendSystemMessage(Component.translatable("downed.heroesevolved.revived", friend.getDisplayName()).withStyle(ChatFormatting.GREEN));
        friend.sendSystemMessage(Component.translatable("downed.heroesevolved.you_revived", p.getDisplayName()).withStyle(ChatFormatting.GREEN));
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void help(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getEntity() instanceof ServerPlayer friend) || !(event.getTarget() instanceof ServerPlayer p) || !downed(p)) return;
        if (com.jayptucker.heroesevolved.story.sylar.FrozenCityFight.kneeling(p)) {
            // In Sylar's second fight a friend lifts them by holding use on them (each repeat of the held key counts).
            com.jayptucker.heroesevolved.story.sylar.FrozenCityFight.help(p, friend);
            event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
            event.setCanceled(true);
            return;
        }
        if (com.jayptucker.heroesevolved.endgame.Spent.down(p)) {
            if (!downed(friend)) revive(p, friend);
            event.setCanceled(true);
            return;
        }
        if (downed(friend) || Cuffs.cuffed(friend) || !friend.isShiftKeyDown() || !friend.getItemInHand(event.getHand()).isEmpty()) return;
        revive(p, friend);
        event.setCanceled(true);
    }

    /** On the server tick, keeping each one's ServerPlayer: a test's players aren't ticked by the level. */
    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        if (DOWN.isEmpty()) return;
        for (Down d : List.copyOf(DOWN.values())) {
            ServerPlayer p = d.player;
            if (p.getServer() != event.getServer()) continue;
            if (!p.isAlive() || p.isRemoved()) {
                // Dead while down: clients drew them crawling, so they hear it (only this entry: a new body may be down).
                DOWN.remove(p.getUUID(), d);
                if (!p.isRemoved()) sync(p);
                continue;
            }
            p.setForcedPose(Pose.SWIMMING);
            long now = p.level().getGameTime();
            if (now % 20 == 0) sync(p);
            if (now >= d.until) bleedOut(p);
        }
    }

    /** Nobody came: an ordinary death. */
    static void bleedOut(ServerPlayer p) {
        DOWN.remove(p.getUUID());
        p.setForcedPose(null);
        sync(p);
        p.hurt(p.damageSources().genericKill(), Float.MAX_VALUE);
    }

    @SubscribeEvent
    public static void gone(PlayerEvent.PlayerLoggedOutEvent event) {
        // Logging out while down is bleeding out.
        if (event.getEntity() instanceof ServerPlayer p && DOWN.containsKey(p.getUUID())) bleedOut(p);
    }

    @SubscribeEvent
    public static void respawn(PlayerEvent.PlayerRespawnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        // The new body keeps the old one's entity id, and clients keep downed players by id: tell them it is up.
        if (DOWN.containsKey(p.getUUID())) end(p);
        else sync(p);
    }

    private static void sync(ServerPlayer p) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, new DownedPayload(p.getId(), left(p)));
    }

    /**
     * Someone coming into view of a downed player sees them crawling, and of one who isn't sees them up (a watcher who
     * saw them die down, far from where they came back, still holds their entity id: a respawn keeps it).
     */
    @SubscribeEvent
    public static void seen(PlayerEvent.StartTracking event) {
        if (event.getTarget() instanceof ServerPlayer p && event.getEntity() instanceof ServerPlayer watcher)
            PacketDistributor.sendToPlayer(watcher, new DownedPayload(p.getId(), left(p)));
    }

    /** Forgets everyone (server stop, tests). */
    public static void clear() { DOWN.clear(); }
}

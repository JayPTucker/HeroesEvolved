package com.jayptucker.heroesevolved.time;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.expansion.AdvancedTechniques;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.speed.SpeedService;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * A touch brings a player, or a speedster's passive companion, into the caster's fast time until the field ends. So does
 * the server's {@code fieldsCatchPlayers}, for each player it spares, the moment the field reaches them ({@link #spare}).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class TemporalSharing {
    /** {@code spared}: brought in by the server's rule, not a touch (no shared-time ring is drawn round them). */
    private record Guest(ServerPlayer owner, LivingEntity entity, String reason, boolean speed, boolean spared) {}
    private static final Map<UUID, Map<UUID, Guest>> GUESTS = new HashMap<>();

    private TemporalSharing() {}

    private static boolean active(ServerPlayer owner) {
        return TimeStopService.hasActiveField(owner) || TimeSlowService.hasActiveField(owner)
                || AdvancedTechniques.perceiving(owner);
    }

    public static boolean movesWith(UUID owner, Entity entity) {
        var guests = GUESTS.get(owner);
        return guests != null && (guests.containsKey(entity.getUUID()) || guests.containsKey(entity.getRootVehicle().getUUID()));
    }

    public static boolean shared(Entity entity) {
        return GUESTS.values().stream().anyMatch(guests -> guests.containsKey(entity.getUUID()));
    }

    /**
     * The time traveller whose guest {@code player} is (brought in by a touch or by the server's {@code fieldsCatchPlayers}),
     * or null: a speedster's Perception guest has no host here. Their clients draw a clock under the guest's feet while
     * the guest is in a field ({@link TimeFlow#tick}).
     */
    public static ServerPlayer host(ServerPlayer player) {
        for (var guests : GUESTS.values()) {
            Guest guest = guests.get(player.getUUID());
            if (guest != null && !guest.speed
                    && (TimeSlowService.hasActiveField(guest.owner) || TimeStopService.hasActiveField(guest.owner))) return guest.owner;
        }
        return null;
    }

    /** Server-authoritative reach, sight, power and active-field checks, also used by the interaction tests. */
    public static boolean include(ServerPlayer owner, LivingEntity player) {
        boolean speed = SpeedService.awakened(owner) && PlayerProgressionService.getLevel(owner) >= 4;
        boolean passive = speed && AdvancedTechniques.perceiving(owner) && player instanceof Mob mob
                && !(mob instanceof Enemy) && mob.getTarget() == null;
        if ((!SpaceTimeService.awakened(owner) && !speed) || !active(owner) || !PowerRules.canAct(owner)
                || !(player instanceof ServerPlayer) && !passive
                || owner == player || !player.isAlive() || player.isSpectator() || owner.level() != player.level()
                // As far as the crosshair reaches (their hitbox, from your eye), with the slack vanilla gives a click:
                // feet to feet fell short, and a click on someone three blocks off did nothing.
                || !owner.canInteractWithEntity(player, 1)
                || !owner.hasLineOfSight(player)) return false;
        welcome(owner, player, speed, false);
        return true;
    }

    /** Makes {@code entity} {@code owner}'s guest (once): it moves, sees and is heard in their time until the field ends. */
    private static void welcome(ServerPlayer owner, LivingEntity entity, boolean speed, boolean spared) {
        var guests = GUESTS.computeIfAbsent(owner.getUUID(), id -> new HashMap<>());
        if (guests.containsKey(entity.getUUID())) return;
        String reason = TimeVeil.SHARED + owner.getUUID();
        guests.put(entity.getUUID(), new Guest(owner, entity, reason, speed, spared));
        if (entity instanceof ServerPlayer guest) {
            TimeVeil.begin(guest, speed ? TimeVeil.Style.SPEED : TimeVeil.Style.TIME, reason);
            TimeVeil.refresh(guest);
            PlayerTimeSlow.update(guest);
            guest.displayClientMessage(net.minecraft.network.chat.Component.translatable(
                    spared ? "time.heroesevolved.spared" : "time.heroesevolved.shared"), true);
        } else if (entity instanceof Mob mob) MobTimeSync.refresh(mob);
        TemporalVoiceState.publish(owner.getServer());
    }

    /**
     * Players the server's {@code fieldsCatchPlayers} spares ({@link TimeFlow#spares}: none with ALWAYS, the default;
     * those the owner may not harm with PVP; everyone with NEVER) become the owner's guests the moment a field reaches
     * them, walking in included: they aren't slowed or stopped, and they see and hear the owner as they are.
     */
    static void spare(MinecraftServer server) {
        if (com.jayptucker.heroesevolved.config.HeroesEvolvedConfig.COMMON.timeFieldsCatchPlayers.get() == TimeFlow.Catches.ALWAYS)
            return;
        for (TimeFlow.Field field : TimeFlow.fields(server)) {
            ServerPlayer owner = server.getPlayerList().getPlayer(field.owner());
            if (owner == null || !active(owner) || !PowerRules.canAct(owner)) continue;
            for (ServerPlayer player : server.getPlayerList().getPlayers())
                if (player != owner && player.isAlive() && !player.isSpectator() && !movesWith(owner.getUUID(), player)
                        && TimeFlow.reaches(field.dimension(), field.center(), field.radius(), player.level(), player.position())
                        && TimeFlow.spares(owner, player))
                    welcome(owner, player, AdvancedTechniques.perceiving(owner) && !TimeStopService.hasActiveField(owner)
                            && !TimeSlowService.hasActiveField(owner), true);
        }
    }

    /** Called as the last field ends, before its frozen stand-in is revealed. */
    public static void end(ServerPlayer owner) {
        var guests = GUESTS.remove(owner.getUUID());
        if (guests == null) return;
        for (Guest guest : List.copyOf(guests.values())) release(guest);
    }

    private static void release(Guest guest) {
        if (guest.entity instanceof ServerPlayer player) {
            TimeVeil.end(player, guest.reason);
            TimeVeil.refresh(player);
            PlayerTimeSlow.update(player);
        } else if (guest.entity instanceof Mob mob && !mob.isRemoved()) MobTimeSync.refresh(mob);
    }

    public static void tick(MinecraftServer server) {
        spare(server);
        for (var entry : List.copyOf(GUESTS.entrySet())) {
            var guests = entry.getValue();
            for (Guest guest : List.copyOf(guests.values())) {
                if (!active(guest.owner) || !guest.owner.isAlive() || !guest.entity.isAlive()
                        || guest.owner.isRemoved() || guest.entity.isRemoved() || !PowerRules.canAct(guest.owner)
                        || guest.owner.level() != guest.entity.level()
                        || guest.entity instanceof ServerPlayer player && server.getPlayerList().getPlayer(player.getUUID()) != player
                        || guest.entity instanceof Mob && (!SpeedService.awakened(guest.owner)
                            || PlayerProgressionService.getLevel(guest.owner) < 4 || !AdvancedTechniques.perceiving(guest.owner))) {
                    guests.remove(guest.entity.getUUID());
                    release(guest);
                } else if (guest.speed && !guest.spared && server.overworld().getGameTime() % 8 == 0) {
                    for (ServerPlayer viewer : ((net.minecraft.server.level.ServerLevel) guest.entity.level()).players())
                        if (TimeVeil.movesInTime(viewer) && viewer.distanceToSqr(guest.entity) < 128 * 128)
                            PacketDistributor.sendToPlayer(viewer, new SetPiecePayload(Piece.SPEED_SHARED_TIME.ordinal(),
                                    guest.entity.position(), guest.entity.getEyePosition(), 1, guest.entity.getId(),
                                    guest.owner.getId(), 0));
                }
            }
            if (guests.isEmpty()) GUESTS.remove(entry.getKey());
        }
    }

    public static void clear() { GUESTS.clear(); }

    private static boolean interact(PlayerInteractEvent event, Entity target) {
        return event.getHand() == InteractionHand.MAIN_HAND && event.getEntity() instanceof ServerPlayer owner
                && target instanceof LivingEntity player && include(owner, player);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void touch(PlayerInteractEvent.EntityInteract event) {
        if (interact(event, event.getTarget())) { event.setCancellationResult(InteractionResult.SUCCESS); event.setCanceled(true); }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void touch(PlayerInteractEvent.EntityInteractSpecific event) {
        if (interact(event, event.getTarget())) { event.setCancellationResult(InteractionResult.SUCCESS); event.setCanceled(true); }
    }
}

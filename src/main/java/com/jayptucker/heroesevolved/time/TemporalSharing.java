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
 * And a time user (a speedster, a traveller, or an empath channeling either) held in someone else's slowed or stopped time
 * joins it by pressing their own slow or stop ({@link #press}): they become a guest of every field they stand in, whoever
 * holds it (an empath's borrowed field too), until they press again or no other field is left.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class TemporalSharing {
    /**
     * {@code spared}: brought in by the server's rule, not a touch (no shared-time ring is drawn round them).
     * {@code joined}: came in by their own key ({@link #press}); it lasts while the field does, whatever its owner can do.
     */
    private record Guest(ServerPlayer owner, LivingEntity entity, String reason, boolean speed, boolean spared, boolean joined) {}
    private static final Map<UUID, Map<UUID, Guest>> GUESTS = new HashMap<>();
    /**
     * Who has joined others' time with their own key, kept as the player (held things keep their {@code ServerPlayer}:
     * game-test players are not in the player list). Each tick they become a guest of every other field they stand in.
     */
    private static final Map<UUID, Joiner> JOINERS = new HashMap<>();
    /** A joiner, and the key they joined with (the same key lets go; their other time key does its own move). */
    private record Joiner(ServerPlayer player, String key) {}
    /** The keys that join: Between Seconds, Still World and Perception (an Echo or a set's copy of one counts). */
    private static final java.util.Set<String> TIME_KEYS = java.util.Set.of("time_slow", "time_stop",
            com.jayptucker.heroesevolved.expansion.AdvancedTechniques.PERCEPTION_ID);

    private TemporalSharing() {}

    /** Whether {@code owner} holds a field a touch would invite someone into (the touch then belongs to it, not to a carry). */
    public static boolean active(ServerPlayer owner) {
        return TimeStopService.hasActiveField(owner) || TimeSlowService.hasActiveField(owner)
                || AdvancedTechniques.perceiving(owner) || com.jayptucker.heroesevolved.redshift.SlowLight.holds(owner);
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
        ServerPlayer joined = null;
        for (var guests : GUESTS.values()) {
            Guest guest = guests.get(player.getUUID());
            if (guest == null) continue;
            if (!guest.speed && !guest.joined
                    && (TimeSlowService.hasActiveField(guest.owner) || TimeStopService.hasActiveField(guest.owner))) return guest.owner;
            // A joiner wears the clock of a field they stand in (a Perception's too), not one they have walked out of.
            if (guest.joined && active(guest.owner) && (joined == null || stands(player, guest.owner) && !stands(player, joined)))
                joined = guest.owner;
        }
        return joined;
    }

    /** Server-authoritative reach, sight, power and active-field checks, also used by the interaction tests. */
    public static boolean include(ServerPlayer owner, LivingEntity player) {
        boolean speed = SpeedService.awakened(owner) && PlayerProgressionService.getLevel(owner) >= 4;
        boolean passive = speed && AdvancedTechniques.perceiving(owner) && player instanceof Mob mob
                && !(mob instanceof Enemy) && mob.getTarget() == null;
        // An empath holding a borrowed Between Seconds or Still World invites as its owner does.
        if ((!SpaceTimeService.wields(owner) && !speed) || !active(owner) || !PowerRules.canAct(owner)
                || !(player instanceof ServerPlayer) && !passive
                || owner == player || !player.isAlive() || player.isSpectator() || owner.level() != player.level()
                // As far as the crosshair reaches (their hitbox, from your eye), with the slack vanilla gives a click:
                // feet to feet fell short, and a click on someone three blocks off did nothing.
                || !owner.canInteractWithEntity(player, 1)
                || !owner.hasLineOfSight(player)) return false;
        welcome(owner, player, speed, false, false);
        return true;
    }

    /** Rush Hour: a friend inside {@code owner}'s slowed time moves at their pace without being touched. False past {@code most} guests. */
    static boolean hurry(ServerPlayer owner, ServerPlayer friend, int most) {
        var guests = GUESTS.get(owner.getUUID());
        if (guests != null && (guests.containsKey(friend.getUUID()) || guests.size() >= most)) return false;
        welcome(owner, friend, false, false, false);
        return true;
    }

    /** Makes {@code entity} {@code owner}'s guest (once): it moves, sees and is heard in their time until the field ends. */
    private static void welcome(ServerPlayer owner, LivingEntity entity, boolean speed, boolean spared, boolean joined) {
        var guests = GUESTS.computeIfAbsent(owner.getUUID(), id -> new HashMap<>());
        if (guests.containsKey(entity.getUUID())) return;
        String reason = TimeVeil.SHARED + owner.getUUID();
        guests.put(entity.getUUID(), new Guest(owner, entity, reason, speed, spared, joined));
        if (entity instanceof ServerPlayer guest) {
            boolean runner = joined ? TimeFlow.speedster(guest) : speed;
            TimeVeil.begin(guest, runner ? TimeVeil.Style.SPEED : TimeVeil.Style.TIME, reason);
            TimeVeil.refresh(guest);
            PlayerTimeSlow.update(guest);
            // A joiner was told once, as they pressed; walking into a second field says nothing more.
            if (!joined) guest.displayClientMessage(net.minecraft.network.chat.Component.translatable(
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
                            && !TimeSlowService.hasActiveField(owner), true, false);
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
        joiners(server);
        for (var entry : List.copyOf(GUESTS.entrySet())) {
            var guests = entry.getValue();
            for (Guest guest : List.copyOf(guests.values())) {
                // A joiner stays for as long as the field holds, even while its owner is frozen in a third one: the field
                // still slows whoever it reaches, so letting the joiner go would catch them in it again.
                if (guest.joined ? !active(guest.owner) || guest.owner.isRemoved() || guest.entity.isRemoved()
                        || !guest.entity.isAlive() || guest.owner.level() != guest.entity.level()
                        || !JOINERS.containsKey(guest.entity.getUUID())
                        : !active(guest.owner) || !guest.owner.isAlive() || !guest.entity.isAlive()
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

    public static void clear() { GUESTS.clear(); JOINERS.clear(); }

    // ------------------------------------------------------------------
    // Joining someone else's time with your own key
    // ------------------------------------------------------------------

    /** Whether {@code player} has joined others' time with their own key, and stays in it. */
    public static boolean joined(ServerPlayer player) {
        Joiner joiner = JOINERS.get(player.getUUID());
        return joiner != null && joiner.player == player;
    }

    /** A speedster, a time traveller, or an empath channeling either: who may join someone else's time. */
    public static boolean timeUser(ServerPlayer player) {
        if (TimeFlow.speedster(player) || SpaceTimeService.awakened(player)) return true;
        return com.jayptucker.heroesevolved.mimicry.MimicryService.isMimic(player)
                && com.jayptucker.heroesevolved.ability.registry.ModAbilities.TIME_MANIPULATION_ID.equals(
                        com.jayptucker.heroesevolved.mimicry.MimicryService.memory(player).current());
    }

    /**
     * Whether a press of their own slow or stop would join the time that holds {@code player}: a time user someone
     * else's field holds ({@link TimeFlow#holding}), who holds no field of their own, or who is frozen in another's
     * and so could do nothing else (a press otherwise ends their own field, as ever).
     */
    public static boolean mayJoin(ServerPlayer player) {
        return !joined(player) && timeUser(player) && TimeFlow.holding(player) != null
                && (!TimeFlow.holds(player) || TimeStopService.isStopped(player));
    }

    /**
     * A press of an ability key, before anything refuses it (even a frozen player gets here): a time user's own slow or
     * stop joins the time that holds them, and, once joined, the same key lets go of it. True if the press was taken
     * for that; the key's own move then does nothing this press. With Shift ({@code shift}) a held player's key does its
     * own move as ever (Shift + Still World still starts your own, taking a companion), and a joiner's other time key
     * does its own move too. Joining costs nothing: the field's owner is paying for it.
     */
    public static boolean press(ServerPlayer player, java.util.function.Function<net.minecraft.resources.ResourceLocation,
            com.jayptucker.heroesevolved.ability.AbilityAction> chooser, boolean shift) {
        boolean leaving = joined(player);
        if (!leaving && shift) return false;
        // Joined but out of every field joined: the join lapses quietly, and the key does its own move (a field of yours).
        if (leaving && !inJoinedField(player)) {
            leave(player, false);
            leaving = false;
        }
        if (!leaving && !mayJoin(player)) return false;
        if (com.jayptucker.heroesevolved.expansion.ExpansionSkills.preserved(player) || !PowerRules.canActHeldInTime(player)) return false;
        var assigned = com.jayptucker.heroesevolved.ability.service.PlayerAbilityService.getData(player).assignedPower();
        if (assigned.isEmpty() || !assigned.get().getValue().isUnlocked()) return false;
        String key = timeKey(player, chooser.apply(assigned.get().getKey()));
        if (key == null || leaving && !key.equals(JOINERS.get(player.getUUID()).key)) return false;
        if (leaving) leave(player, true);
        else join(player, key);
        return true;
    }

    /**
     * Which joining key {@code action} is (its own id, or for an Echo the id of the move it copies), if it is one and is
     * open to {@code player} now; else null.
     */
    static String timeKey(ServerPlayer player, com.jayptucker.heroesevolved.ability.AbilityAction action) {
        if (action == null) return null;
        var definition = action.definition();
        if (definition.id().getPath().startsWith("mimicry_echo_")) {
            var copied = com.jayptucker.heroesevolved.mimicry.MimicryService.shown(player, action);
            return copied != null && TIME_KEYS.contains(copied.id().getPath())
                    && com.jayptucker.heroesevolved.mimicry.MimicryService.echoLock(player, action) == 0 ? copied.id().getPath() : null;
        }
        return TIME_KEYS.contains(definition.id().getPath()) && definition.isUnlockedAt(PlayerProgressionService.getLevel(player)
                + com.jayptucker.heroesevolved.amplify.Amplification.tierBonus(player)) ? definition.id().getPath() : null;
    }

    /**
     * {@code player} joins every field that holds them now, and any other they walk into, until they press {@code key}
     * again (a joining key's id, {@code time_slow}, {@code time_stop} or Perception's) or no other field is left.
     */
    public static void join(ServerPlayer player, String key) {
        TimeFlow.Field held = TimeFlow.holding(player);
        ServerPlayer owner = held == null ? null : TimeFlow.owner(player.getServer(), held);
        JOINERS.put(player.getUUID(), new Joiner(player, key));
        joinFields(player);
        player.displayClientMessage(net.minecraft.network.chat.Component.translatable(
                held != null && held.stopped() ? "time.heroesevolved.joined.stop" : "time.heroesevolved.joined.slow",
                owner == null ? net.minecraft.network.chat.Component.translatable("time.heroesevolved.joined.someone")
                        : owner.getDisplayName()), true);
        TimeFlow.regather();
    }

    /** {@code player} lets go of others' time: every field they stand in holds them again. {@code told}: say so. */
    public static void leave(ServerPlayer player, boolean told) {
        if (JOINERS.remove(player.getUUID()) == null) return;
        for (var entry : List.copyOf(GUESTS.entrySet())) {
            Guest guest = entry.getValue().get(player.getUUID());
            if (guest == null || !guest.joined) continue;
            entry.getValue().remove(player.getUUID());
            if (entry.getValue().isEmpty()) GUESTS.remove(entry.getKey());
            release(guest);
        }
        if (told) player.displayClientMessage(net.minecraft.network.chat.Component.translatable("time.heroesevolved.joined.left"), true);
        TemporalVoiceState.publish(player.getServer());
    }

    /** Makes a joiner the guest of every other field they stand in (two at once: both, so neither holds them). */
    private static void joinFields(ServerPlayer player) {
        for (TimeFlow.Field field : TimeFlow.fields(player.getServer())) {
            if (field.owner().equals(player.getUUID()) || movesWith(field.owner(), player)
                    || !TimeFlow.reaches(field.dimension(), field.center(), field.radius(), player.level(), player.position())) continue;
            ServerPlayer owner = TimeFlow.owner(player.getServer(), field);
            if (owner != null && owner != player && active(owner)) welcome(owner, player, false, false, true);
        }
    }

    /**
     * Each tick, a joiner who walks into another field joins it too; one who is no longer a time user, or for whom no
     * other field is left in their world, lets go (quietly when the last field simply ended).
     */
    private static void joiners(MinecraftServer server) {
        for (Joiner joiner : List.copyOf(JOINERS.values())) {
            ServerPlayer player = joiner.player;
            if (player.isRemoved() || !player.isAlive() || player.isSpectator() || !timeUser(player)) {
                leave(player, false);
                continue;
            }
            boolean any = false;
            for (TimeFlow.Field field : TimeFlow.fields(server))
                if (!field.owner().equals(player.getUUID()) && (TimeFlow.serverWide() || field.dimension().equals(player.level().dimension()))) any = true;
            if (!any) {
                leave(player, false);
                continue;
            }
            joinFields(player);
        }
    }

    /** Whether a field {@code player} joined reaches where they stand. */
    private static boolean inJoinedField(ServerPlayer player) {
        for (var guests : GUESTS.values()) {
            Guest guest = guests.get(player.getUUID());
            if (guest != null && guest.joined && active(guest.owner) && stands(player, guest.owner)) return true;
        }
        return false;
    }

    /** Whether {@code owner}'s field reaches where {@code player} stands. */
    private static boolean stands(ServerPlayer player, ServerPlayer owner) {
        for (TimeFlow.Field field : TimeFlow.fields(player.getServer()))
            if (field.owner().equals(owner.getUUID())
                    && TimeFlow.reaches(field.dimension(), field.center(), field.radius(), player.level(), player.position())) return true;
        return false;
    }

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

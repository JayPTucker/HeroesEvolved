package com.jayptucker.heroesevolved.combat;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.ability.service.PowerFeedback;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.network.SuperMeterPayload;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.progression.PowerLevels;
import com.jayptucker.heroesevolved.skills.SkillCatalog;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import com.jayptucker.heroesevolved.styles.StyleRuntime;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The Super meter: what a class's Ultimate (its Super) waits on instead of a cooldown. It fills from 0 to {@link #FULL}
 * by playing the class's part in a fight, plus a slow trickle, and the whole of it is spent when the Super is cast.
 *
 * <ul>
 *   <li><b>Offense</b> fills fastest from damage it deals to foes.</li>
 *   <li><b>Defense</b> fills fastest from blows it takes or blocks (counted before armour, and a blow a power turns
 *       aside still counts).</li>
 *   <li><b>Support</b> fills from healing hurt friends near it and from the blows friends near it take.</li>
 *   <li>Everyone also gets a little from damage dealt and blows taken, and {@link #TRICKLE} a second, so a Super
 *       always comes round.</li>
 * </ul>
 *
 * <p>A foe pays at most its own maximum health in damage (shared by everyone who hits it), so healing a captive can't
 * fill a meter. Nothing fills while a Super is playing. The meter is kept through death and logout. One question
 * decides who is worth charging on: {@link #foe}.</p>
 *
 * <p>A class is chosen when the power wakes, but its Super opens only at Power Level {@link #UNLOCK}: before that the
 * meter stays empty and the Super key explains why ({@link #rank} is 0). Then it grows with the power: Rank I at
 * {@link #UNLOCK}, Rank II at Power Level {@link #RANK_TWO}, Rank III at Evolved. Each rank adds a fifth to what it deals and heals ({@link #boost}); a Defense Super also takes a
 * tenth less per rank above I ({@link #guard}). {@code Ultimates} applies both.</p>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class SuperMeter {
    public static final float FULL = 100;
    /** Per second, always: a little over four minutes from empty to full with no fighting at all. */
    public static final float TRICKLE = 0.4F;
    /** Per point of fresh damage dealt to a foe: Offense, and the other classes. */
    public static final float DEALT_OFFENSE = 0.6F, DEALT = 0.25F;
    /** Per point of a foe's blow taken or blocked: Defense, and the other classes. */
    public static final float TAKEN_DEFENSE = 2.0F, TAKEN = 0.4F;
    /** Support: per point healed on a hurt friend near it, and per point of a blow a friend near it takes. */
    public static final float HEALED_SUPPORT = 2.0F, GUARDED_SUPPORT = 0.75F;
    /** How near a friend must be for a Support to be credited with their healing and their blows. */
    public static final double NEAR = 16;
    /** A single blow counts for at most this much (a void or /kill blow is not a fight). */
    private static final float BLOW_CAP = 30;
    /** The Power Level a Super opens at (Rank I), and those at which it reaches Rank II and Rank III. */
    public static final int UNLOCK = PowerLevels.levelForTier(3), RANK_TWO = 12, RANK_THREE = PowerLevels.EVOLVED;
    /** Fresh damage a foe has already paid into meters (it pays at most its maximum health). */
    private static final String PAID = "heroesevolved_super_paid";

    /** What each player's client was last told, so the meter is sent only when what it shows changes. */
    private static final Map<UUID, String> SENT = new HashMap<>();

    private SuperMeter() {}

    // ------------------------------------------------------------------
    // The meter
    // ------------------------------------------------------------------

    public static float charge(ServerPlayer player) { return player.getData(ModDataAttachments.SUPER_METER); }

    /** Whether the Super can be cast: a full meter (or unlimited stamina, the admin's free-play switch). */
    public static boolean full(ServerPlayer player) {
        return charge(player) >= FULL - 1e-3F || PlayerEnergyService.hasUnlimitedEnergy(player);
    }

    public static void set(ServerPlayer player, float value) {
        player.setData(ModDataAttachments.SUPER_METER, Math.clamp(value, 0, FULL));
        sync(player, false);
    }

    /** Adds charge, if the player has a class, their Super has opened ({@link #UNLOCK}) and none is playing. */
    public static void add(ServerPlayer player, float amount) {
        if (amount <= 0 || role(player).isEmpty() || rank(player) == 0 || Ultimates.running(player)) return;
        float before = charge(player);
        if (before >= FULL) return;
        set(player, before + amount);
    }

    /** The whole meter goes into a Super as it is cast. */
    public static void spend(ServerPlayer player) {
        if (!PlayerEnergyService.hasUnlimitedEnergy(player)) set(player, 0);
    }

    /** The chosen class's role ("offense", "defense", "support"), or "" with none. */
    public static String role(ServerPlayer player) { return StyleRuntime.role(player); }

    /** The Super's rank, 1 to 3, from the Power Level; 0 before it opens at {@link #UNLOCK}. */
    public static int rank(ServerPlayer player) { return rank(PlayerProgressionService.getPowerLevel(player)); }

    public static int rank(int powerLevel) {
        return powerLevel >= RANK_THREE ? 3 : powerLevel >= RANK_TWO ? 2 : powerLevel >= UNLOCK ? 1 : 0;
    }

    /** What a Super of this rank multiplies its damage and healing by. */
    public static float boost(int rank) { return 1 + .2F * (Math.clamp(rank, 1, 3) - 1); }

    /** What a Defense Super of this rank multiplies the blows its caster takes by. */
    public static float guard(int rank) { return 1 - .1F * (Math.clamp(rank, 1, 3) - 1); }

    /**
     * The Super key's gate, asked before the Ultimate's own: a meter that is not full explains itself. Runs only on a
     * real cast, so the message is the answer to the press.
     */
    public static boolean ready(AbilityUseContext c) {
        ServerPlayer player = c.player();
        if (rank(player) == 0) {
            PowerFeedback.explain(player, Component.literal("Your Super opens at Power Level " + UNLOCK
                    + ". Until then your class's perk is all it gives."));
            return false;
        }
        if (full(player)) return true;
        PowerFeedback.explain(player, Component.literal("Your Super is charging: " + (int) charge(player) + "%. "
                + switch (role(player)) {
                    case "offense" -> "Deal damage to fill it faster.";
                    case "defense" -> "Take or block blows to fill it faster.";
                    case "support" -> "Heal and stand with your friends to fill it faster.";
                    default -> "";
                }));
        return false;
    }

    // ------------------------------------------------------------------
    // Who is worth charging on
    // ------------------------------------------------------------------

    /**
     * Whether hurting {@code target} (or being hurt by it) is part of a fight for {@code player}: a monster, a gifted
     * villain, a boss, a mob that has turned on them, or another player they may fight. Never a friend, a pet, an
     * armour stand or a passive animal. Not Mastery's question ({@code MasteryService.rewardable}): a Super is spent
     * in the same fight, so spawner mobs and players count here.
     */
    public static boolean foe(ServerPlayer player, LivingEntity target) {
        if (target == null || target == player || target instanceof ArmorStand) return false;
        if (Allies.allied(player, target) && !Allies.sparring(player, target)) return false;
        return target instanceof Enemy || target instanceof Player
                || target.getType().is(net.neoforged.neoforge.common.Tags.EntityTypes.BOSSES)
                || com.jayptucker.heroesevolved.gifted.GiftedMobs.isEvil(target)
                || target instanceof Mob mob && mob.getTarget() == player;
    }

    // ------------------------------------------------------------------
    // Charging
    // ------------------------------------------------------------------

    /** Damage dealt: Offense's best source. A foe pays at most its maximum health in all. */
    @SubscribeEvent
    public static void dealt(LivingDamageEvent.Post event) {
        LivingEntity target = event.getEntity();
        if (target.level().isClientSide || !(event.getSource().getEntity() instanceof ServerPlayer player)) return;
        dealt(player, target, event.getNewDamage());
    }

    /**
     * {@code player} took {@code amount} off {@code target}: charge for it, at most once over the target's whole health.
     * Targets that keep their own health and never pass a blow to vanilla (a meteor, {@code meteor/Meteors.struck}) call
     * this themselves.
     */
    public static void dealt(ServerPlayer player, LivingEntity target, float amount) {
        if (!foe(player, target) || role(player).isEmpty()) return;
        float paid = target.getPersistentData().getFloat(PAID);
        float fresh = Math.max(0, Math.min(Math.min(amount, BLOW_CAP), target.getMaxHealth() - paid));
        if (fresh <= 0) return;
        target.getPersistentData().putFloat(PAID, paid + fresh);
        add(player, fresh * ("offense".equals(role(player)) ? DEALT_OFFENSE : DEALT));
    }

    /**
     * Blows taken or blocked: Defense's best source, and a Support's when the blow lands on a friend near it. Read last
     * and with cancelled blows too, so a blow a power turned aside still counts as one blocked.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void taken(LivingIncomingDamageEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide || !(event.getSource().getEntity() instanceof LivingEntity attacker)) return;
        float amount = Math.min(event.getAmount(), BLOW_CAP);
        if (amount <= 0) return;
        if (victim instanceof ServerPlayer player && foe(player, attacker))
            add(player, amount * ("defense".equals(role(player)) ? TAKEN_DEFENSE : TAKEN));
        for (Player near : victim.level().players())
            if (near instanceof ServerPlayer support) guarded(support, victim, attacker, amount);
    }

    /** A Support near {@code friend} is credited with standing by them through a foe's blow. */
    public static void guarded(ServerPlayer support, LivingEntity friend, LivingEntity attacker, float amount) {
        if (support == friend || support.distanceToSqr(friend) > NEAR * NEAR || !"support".equals(role(support))) return;
        if (Allies.allied(support, friend) && foe(support, attacker)) add(support, Math.min(amount, BLOW_CAP) * GUARDED_SUPPORT);
    }

    /** Healing a hurt friend near you: Support's best source. Only health that was missing counts. */
    @SubscribeEvent
    public static void healed(LivingHealEvent event) {
        LivingEntity friend = event.getEntity();
        if (friend.level().isClientSide || event.getAmount() <= 0) return;
        for (Player near : friend.level().players())
            if (near instanceof ServerPlayer support) healed(support, friend, event.getAmount());
    }

    /**
     * A Support near {@code friend} is credited with healing about to land on them: only health that is missing, and
     * only on a friend hurt in the last ten seconds.
     */
    public static void healed(ServerPlayer support, LivingEntity friend, float amount) {
        if (support == friend || support.distanceToSqr(friend) > NEAR * NEAR || !"support".equals(role(support))) return;
        float missing = Math.min(amount, friend.getMaxHealth() - friend.getHealth());
        if (missing > 0 && hurtLately(friend) && Allies.allied(support, friend)) add(support, missing * HEALED_SUPPORT);
    }

    /** Hurt in the last ten seconds: healing someone who is merely topping up after a fight is not support. */
    private static boolean hurtLately(LivingEntity body) {
        if (body instanceof ServerPlayer player)
            return player.getData(ModDataAttachments.PLAYER_COMBAT).wasDamagedWithin(player.level().getGameTime(), 200);
        return body.getLastHurtByMob() != null && body.tickCount - body.getLastHurtByMobTimestamp() < 200;
    }

    /** The trickle, once a second, and the client's copy kept current. */
    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        int now = event.getServer().getTickCount();
        if (now % 4 != 0) return;
        boolean second = now % 20 == 0;
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            if (second) add(player, TRICKLE);
            sync(player, false);
        }
    }

    @SubscribeEvent
    public static void loggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) sync(player, true);
    }

    @SubscribeEvent
    public static void respawned(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) sync(player, true);
    }

    @SubscribeEvent
    public static void loggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        SENT.remove(event.getEntity().getUUID());
    }

    // ------------------------------------------------------------------
    // The client's copy
    // ------------------------------------------------------------------

    /** The chosen class's node, for the client's gauge (its icon and name). */
    private static String action(ServerPlayer player) {
        return PlayerAbilityService.getData(player).assignedPower().filter(e -> e.getValue().isUnlocked())
                .flatMap(e -> SkillCatalog.chosenStyle(e.getKey().getPath(), SkillTreeService.build(player, e.getKey())))
                .map(SkillCatalog.Node::id).orElse("");
    }

    /** Sends the meter if what the gauge shows has changed (whole percent, class, rank, playing), or always. */
    public static void sync(ServerPlayer player, boolean always) {
        if (player.connection == null) return;
        boolean full = full(player);
        int shown = full ? (int) FULL : (int) charge(player);
        String action = action(player);
        int rank = rank(player);
        boolean running = Ultimates.running(player);
        String key = shown + "|" + action + "|" + rank + "|" + running + "|" + full;
        if (!always && key.equals(SENT.get(player.getUUID()))) return;
        SENT.put(player.getUUID(), key);
        try {
            PacketDistributor.sendToPlayer(player, new SuperMeterPayload(full ? FULL : charge(player), role(player), action, rank, running));
        } catch (RuntimeException ignored) {
            // Game-test players have no real connection.
        }
    }
}

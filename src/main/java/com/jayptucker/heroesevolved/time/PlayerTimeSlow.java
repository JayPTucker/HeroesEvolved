package com.jayptucker.heroesevolved.time;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.expansion.AdvancedTechniques;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.event.entity.EntityAttributeModificationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * How slowed time holds a player. Their input still runs every tick (it is theirs, and their client moves them), so
 * instead of skipping their ticks as a creature's are, everything that happens to them over a tick is cut to the field's
 * share: one synced attribute, {@link #RATE} (1 free, {@code 1/n} in a field running one tick in {@code n}), carries the
 * share to their client, and both sides then move them in slow motion ({@link #travel}), use items on the same slowed
 * clock ({@link #due}), and swing, mine and fire at that rate.
 * <p>
 * A speedster at speed is the exception: slowed time drags at them instead ({@link TimeFlow#drag}), so they stay fast,
 * just not as fast; that rides the stride (movement and swim speed), and their hands stay quick.
 */
public final class PlayerTimeSlow {
    private static final ResourceLocation SLOW = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "time_slow");
    private static final DeferredRegister<Attribute> ATTRIBUTES = DeferredRegister.create(Registries.ATTRIBUTE, HeroesEvolved.MOD_ID);
    /** The share of a tick that passes for a player each tick: 1 free, {@code 1/n} where slowed time holds them. Synced. */
    public static final DeferredHolder<Attribute, Attribute> RATE = ATTRIBUTES.register("time_rate",
            () -> new RangedAttribute("attribute.name.heroesevolved.time_rate", 1, 0, 1).setSyncable(true));

    /** The player each thread is moving in slow motion right now, and at what share ({@link #step}). */
    private static final ThreadLocal<Player> STEPPING = new ThreadLocal<>();
    private static final ThreadLocal<double[]> STEP_RATE = ThreadLocal.withInitial(() -> new double[] {1});
    /**
     * How much of a vanilla tick each slowed player has gathered toward their next velocity change ({@link #travel}).
     * Counted per move, not read from game time, so a move run twice in one tick still counts twice. Weak and
     * synchronised, and one map per side: an entity's {@code equals} is its id, and in single player the client's
     * player and the integrated server's share one, so a single map counted both moves every tick on one entry. The
     * client's jump then kept its rising speed for 3 moves of 7 instead of 7 and rose 1.07 blocks, not 1.25.
     */
    private static final java.util.Map<Player, double[]> GATHERED_SERVER =
            java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());
    private static final java.util.Map<Player, double[]> GATHERED_CLIENT =
            java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

    private static java.util.Map<Player, double[]> gathered(Player player) {
        return player.level().isClientSide ? GATHERED_CLIENT : GATHERED_SERVER;
    }

    private PlayerTimeSlow() {}

    public static void register(IEventBus bus) {
        ATTRIBUTES.register(bus);
        bus.addListener((EntityAttributeModificationEvent event) -> {
            if (!event.has(EntityType.PLAYER, RATE)) event.add(EntityType.PLAYER, RATE);
        });
    }

    public static void update(ServerPlayer player) {
        boolean live = player.isAlive() && !player.isSpectator();
        int interval = live ? Math.max(TimeSlowService.playerSlowInterval(player), Math.max(AdvancedTechniques.playerSlowInterval(player),
                com.jayptucker.heroesevolved.redshift.SlowLight.playerInterval(player))) : 1;
        double drag = live ? TimeFlow.drag(player) : 1;
        // Running through slowed time is running through water: the stride keeps its share, and the hands stay quick.
        // Anyone else is slowed whole, by the rate: their stride is not cut as well, or they would cross the ground at the
        // rate twice over.
        double rate = drag < 1 ? 1 : 1D / interval;
        set(player.getAttribute(Attributes.MOVEMENT_SPEED), Math.min(drag, 1));
        set(player.getAttribute(NeoForgeMod.SWIM_SPEED), Math.min(drag, 1));
        set(player.getAttribute(Attributes.ATTACK_SPEED), rate);
        set(player.getAttribute(Attributes.BLOCK_BREAK_SPEED), rate);
        set(player.getAttribute(RATE), rate);
        // Their client shows a small note while time holds them, by these same numbers.
        TimeHeld.update(player, interval, drag);
    }

    /** The share of the stride a speedster keeps in slowed time (1 for anyone else, who is slowed by {@link #rate}). */
    public static double movementScale(Player player) {
        var speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        var modifier = speed == null ? null : speed.getModifier(SLOW);
        return modifier == null ? 1 : 1 + modifier.amount();
    }

    /** The share of each tick that passes for {@code player}: 1 free, {@code 1/n} where slowed time holds them. Both sides. */
    public static double rate(Player player) {
        AttributeInstance rate = player.getAttribute(RATE);
        return rate == null ? 1 : Math.clamp(rate.getValue(), 0, 1);
    }

    /** The slowest a caught player's head turns: a quarter of the mouse, however strong the field. */
    public static final double LOOK_FLOOR = .25;

    /**
     * How much of the mouse's turn {@code player} gets: their {@link #rate}, no lower than {@link #LOOK_FLOOR}, so a
     * caught player can't whip the camera round at full speed while their body moves at the field's pace (1 when free).
     */
    public static double lookScale(Player player) {
        double rate = rate(player);
        return rate >= 1 || rate <= 0 ? 1 : Math.max(LOOK_FLOOR, rate);
    }

    /**
     * {@code ticks} of {@code player}'s own time, in world ticks: {@code n} times as many where a field of {@code n} holds
     * them, the same where they move freely (free, the field's holder, a guest or joiner, a speedster at speed). Power
     * melee waits by it (a fighting style's gap between strikes, combo window, dodge cooldown and evasion), so a caught
     * fighter strikes, dodges and recovers at the field's one rate, as they walk and jump.
     */
    public static int stretch(Player player, int ticks) {
        double rate = rate(player);
        return rate >= 1 || rate <= 0 || ticks <= 0 ? ticks : (int) Math.ceil(ticks / rate - 1e-9);
    }

    /**
     * Whether this tick counts for {@code player}'s slowed clock: every tick when free, one in {@code n} in a field of
     * {@code n}, staggered by entity id as creatures are ({@link TimeSlowService#shouldSkipEntityTick}), from game time
     * both sides share. Item use (drawing a bow, eating, charging a crossbow) runs on it.
     */
    public static boolean due(Player player) {
        double rate = rate(player);
        if (rate >= 1 || rate <= 0) return true;
        int interval = (int) Math.round(1 / rate);
        return Math.floorMod(player.getId(), interval) == Math.floorMod(player.level().getGameTime(), interval);
    }

    /**
     * One tick of {@code player}'s movement in slow motion: {@code travel} is vanilla's (walking, jumping, falling,
     * swimming, flying, gliding), run as ever, but each step it takes is cut to the rate's share ({@link #step}), and the
     * change it made to their velocity is kept only once a whole tick has gathered ({@code rate} a move). So in a
     * field of {@code n} they trace vanilla's own path, one vanilla tick spread over {@code n}: a jump rises exactly as
     * high and a sprint-jump carries exactly as far, both taking {@code n} times as long, and a run covers its share of
     * the ground. Cutting only the stride (the first try) left jumps, sprint-jumps, falls and knockback at full speed;
     * blending the velocity change by the rate every tick (the second) smoothed vanilla's arc and a jump rose 1.08
     * blocks instead of 1.25. A step stopped by a wall or the ground, or a player standing on it, keeps vanilla's answer.
     */
    public static void travel(Player player, Runnable travel) {
        double rate = rate(player);
        if (rate >= 1 || rate <= 0 || STEPPING.get() != null) {
            if (rate >= 1 && !gathered(player).isEmpty()) gathered(player).remove(player);
            travel.run();
            return;
        }
        Vec3 before = player.getDeltaMovement();
        boolean resting = player.onGround() && before.y <= 0;
        // Leaving the ground (a jump, a blow) starts the arc on a whole tick, or its first stretch would end early.
        if (player.onGround() && before.y > 0) gathered(player).remove(player);
        STEPPING.set(player);
        STEP_RATE.get()[0] = rate;
        try {
            travel.run();
        } finally {
            STEPPING.remove();
        }
        double[] gathered = gathered(player).computeIfAbsent(player, p -> new double[1]);
        gathered[0] += rate;
        if (gathered[0] >= 1 - 1e-6) {
            gathered[0] = Math.max(0, gathered[0] - 1);
            return;
        }
        Vec3 after = player.getDeltaMovement();
        double x = player.horizontalCollision && after.x == 0 ? 0 : before.x;
        double z = player.horizontalCollision && after.z == 0 ? 0 : before.z;
        // Standing, vanilla's own pull keeps their feet on the ground; held at a still 0 they would not be touching it
        // (and could not jump) until a whole tick had gathered.
        double y = player.verticalCollision || resting ? after.y : before.y;
        player.setDeltaMovement(x, y, z);
    }

    /**
     * The share of a step {@code player} takes of their own accord ({@code MoverType.SELF}): the rate's while
     * {@link #travel} moves them in slow motion, a dragged speedster's stride while flying or gliding (flight bypasses the
     * walking speed), else 1.
     */
    public static double step(Player player) {
        if (STEPPING.get() == player) return STEP_RATE.get()[0];
        return player.getAbilities().flying || player.isFallFlying() ? movementScale(player) : 1;
    }

    private static void set(AttributeInstance attribute, double scale) {
        if (attribute == null) return;
        if (scale >= 1) {
            attribute.removeModifier(SLOW);
            return;
        }
        double amount = scale - 1;
        var current = attribute.getModifier(SLOW);
        if (current == null || current.amount() != amount)
            attribute.addOrUpdateTransientModifier(new AttributeModifier(SLOW, amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }
}

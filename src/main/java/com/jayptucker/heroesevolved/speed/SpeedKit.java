package com.jayptucker.heroesevolved.speed;

import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.effects.AbilityEffects;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.network.SpeedCyclonePayload;
import com.jayptucker.heroesevolved.network.AbilityEffectPayload.Kind;
import net.minecraft.ChatFormatting;
import com.jayptucker.heroesevolved.network.CycloneStatusPayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Superspeed's actions, after Daphne Millbrook and the Flash.
 * <ul>
 *   <li>Blitz: rush an enemy and land a flurry; press again in the moment after to chain to the next.
 *   With no one in sight, it is the old Quickstep dash. At 80 Momentum you vibrate through a wall to reach
 *   an enemy you can see through a window or gap.</li>
 *   <li>Snatch: in one blink, take every dropped item nearby, every enemy shot out of the air, and the
 *   weapon from the hand you are looking at. To everyone else you never moved.</li>
 *   <li>Cyclone: run rings around where you stand; the wind drags enemies in and up, then throws them. Hold the
 *   key and the ring rises into a tornado that draws in everything for 24 blocks, carries it high up its funnel
 *   and leaves it no air. Hold on three seconds more and it stands on its own for thirty.</li>
 *   <li>Lightspeed: one streak forward through everything on the line, ending in a sonic boom.</li>
 * </ul>
 */
public final class SpeedKit {
    public static final int CHAIN_WINDOW = 30, FLURRY_HITS = 4, CYCLONE_TICKS = 60, LIGHTSPEED_RANGE = 48, BLITZ_MOMENTUM = 30;
    public static final double CYCLONE_RADIUS = 6.5;
    /**
     * Hold Cyclone this long and the ring rises into a tornado. Keep holding while it stands for {@code TORNADO_ANCHOR}
     * ticks and it is anchored: let go and it stands without you, until {@code TORNADO_STAND} ticks after it rose.
     * The owned vortex pays upkeep every tick, including after anchoring. Let go before anchoring and it comes down.
     */
    public static final int TORNADO_HOLD = 190, TORNADO_ANCHOR = 60, TORNADO_STAND = 600, TORNADO_ENERGY = 4;
    /** How far the tornado draws things in, in blocks. */
    public static final double TORNADO_PULL = 24;
    /**
     * A Cyclone's speed is set with the scroll wheel while it runs, from 1 to the runner's fastest run setting, starting
     * at their current one. Up to {@link #VACUUM_UP_TO} it is a vacuum: the air is dragged out of the ring, so whatever is
     * caught can't breathe, burns out and is held where it is, and it never rises; held, it lasts up to
     * {@link #VACUUM_TICKS} ticks (upkeep from its first tick). Faster, it is the wind that drags them round
     * and up and, held, rises into a tornado, unless a radioactive player or a villager in meltdown is inside the ring:
     * nobody lifts a reactor into the wind.
     */
    public static final int VACUUM_UP_TO = 2, VACUUM_TICKS = 200;
    /**
     * How a vacuum takes the breath of whatever it holds: {@code VACUUM_AIR} air dragged out a tick (vanilla gives back
     * four out of water, so a full breath is gone in a second), and how long something that doesn't breathe (the
     * undead, a fish, a guardian) holds out before the falling pressure tears at it instead: the same second. From
     * then it chokes every half second until it leaves the ring, so even a tapped three-second vacuum bites.
     */
    public static final int VACUUM_AIR = 20, VACUUM_GASP = 20;

    private static final class Chain {
        final int tier; int left; long until; final Set<UUID> struck = new HashSet<>();
        Chain(int tier, int left, long until) { this.tier = tier; this.left = left; this.until = until; }
    }
    private record Hits(ServerPlayer player, LivingEntity target, float damage, int left, long next) {}
    private static final class Cyclone {
        final ServerPlayer player; final ServerLevel level; final Vec3 center; long start; final int tier;
        /** When the run began (never reset, unlike {@code start}), and the laps the body is carried round from then. */
        final long born; CycloneGeometry.Laps laps;
        final Set<UUID> caught = new HashSet<>();
        /** How many ticks each creature has been held in the vacuum without a breath; out of the ring, it breathes again. */
        final Map<UUID, Integer> airless = new HashMap<>();
        /** The key is still down; the tick its tornado began to rise, or -1; the runner has left it standing alone. */
        boolean held, free; long tornado = -1;
        /** How fast it runs (the scroll wheel), and whether a reactor in the ring has kept it from rising. */
        int speed = 1, sentMode = -1; boolean reactor;
        Cyclone(ServerPlayer player, ServerLevel level, Vec3 center, long start, int tier) {
            this.player = player; this.level = level; this.center = center; this.start = start; this.tier = tier;
            born = start;
        }
        /** Ticks since the run began, on the laps' clock. */
        float lapAge(long now) { return now - born; }
    }

    private static final Map<UUID, Chain> CHAINS = new HashMap<>();
    private static final Map<UUID, Hits> HITS = new HashMap<>();
    private static final Map<UUID, Cyclone> CYCLONES = new HashMap<>();

    private SpeedKit() {}

    private static long now(ServerPlayer p) { return p.getServer().overworld().getGameTime(); }

    private static void push(Entity target, Vec3 velocity) {
        target.setDeltaMovement(velocity);
        target.hurtMarked = true;
        if (target instanceof ServerPlayer other) other.connection.send(new ClientboundSetEntityMotionPacket(other));
    }

    // ------------------------------------------------------------------
    // Blitz
    // ------------------------------------------------------------------

    /** True while a chained Blitz can be pressed again. */
    public static boolean chaining(ServerPlayer p) {
        Chain chain = CHAINS.get(p.getUUID());
        return chain != null && chain.left > 0 && now(p) < chain.until;
    }

    /** Rush the enemy you are looking at and land a flurry, or dash if there is no one. */
    public static boolean blitz(ServerPlayer p, int tier) {
        LivingEntity target = SpeedService.target(p, 12 + 2 * tier);
        if (target == null) return SpeedService.dash(p, tier);
        if (!strike(p, target, tier)) return false;
        Chain chain = new Chain(tier, tier, now(p) + CHAIN_WINDOW);
        chain.struck.add(target.getUUID());
        CHAINS.put(p.getUUID(), chain);
        return true;
    }

    /** The next link: the nearest enemy you have not hit yet, within ten blocks. */
    public static boolean chainNext(ServerPlayer p) {
        Chain chain = CHAINS.get(p.getUUID());
        if (chain == null || !chaining(p)) return false;
        LivingEntity next = p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(10),
                        t -> SpeedService.canHit(p, t) && !chain.struck.contains(t.getUUID()) && p.hasLineOfSight(t))
                .stream().min(Comparator.comparingDouble(t -> t.distanceToSqr(p))).orElse(null);
        if (next == null || !strike(p, next, chain.tier)) return false;
        chain.struck.add(next.getUUID());
        chain.left--;
        chain.until = now(p) + CHAIN_WINDOW;
        if (chain.left > 0) p.displayClientMessage(Component.literal("Blitz x" + chain.struck.size() + "  (" + chain.left + " more)")
                .withStyle(ChatFormatting.GOLD), true);
        return true;
    }

    /** Close the distance along a clear path, then four blows in a fraction of a second. Momentum makes them harder. */
    public static boolean strike(ServerPlayer p, LivingEntity target, int tier) {
        Vec3 from = p.position();
        if (p.distanceToSqr(target) > 9) {
            Vec3 delta = target.position().subtract(p.position());
            Vec3 goal = p.position().add(delta.normalize().scale(Math.max(0, delta.length() - 1.6)));
            Vec3 approach = SpeedService.swept(p, goal.subtract(p.position()));
            // At 80 Momentum a window or a gap is enough: you vibrate through the wall around it.
            if (approach.distanceToSqr(target.position()) > 9 && SpeedService.momentum(p) >= SpeedService.VIBRATE_MOMENTUM) {
                Vec3 through = com.jayptucker.heroesevolved.phasing.Passage.sweep(p, goal, SpeedService.VIBRATE_WALL);
                if (through.distanceToSqr(target.position()) <= 9) {
                    AbilityEffects.send(p.serverLevel(), Kind.SPEED_VIBRATE, from, through, 1);
                    approach = through;
                }
            }
            if (approach.distanceToSqr(target.position()) > 9) return false;
            SpeedService.move(p, approach);
        }
        boolean charged = SpeedService.drainMomentum(p, BLITZ_MOMENTUM);
        float damage = 2 + tier * 0.5F + (charged ? 2 : 0);
        HITS.put(p.getUUID(), new Hits(p, target, damage, FLURRY_HITS, now(p)));
        AbilityEffects.send(p.serverLevel(), Kind.SPEED_ZIP, from, p.position(), charged ? 1.5 : 1);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.8F, 1.5F);
        return true;
    }

    private static void tickHits(long now) {
        for (var entry : List.copyOf(HITS.entrySet())) {
            Hits h = entry.getValue();
            if (now < h.next) continue;
            ServerPlayer p = h.player;
            if (h.left <= 0 || !h.target.isAlive() || h.target.level() != p.level() || !PowerRules.canAct(p)
                    || p.distanceToSqr(h.target) > 16 || !SpeedService.canHit(p, h.target)) { HITS.remove(entry.getKey()); continue; }
            h.target.invulnerableTime = 0;
            SpeedService.hit(p, h.target, h.damage * (h.target instanceof ServerPlayer ? 0.6F : 1));
            Vec3 at = h.target.getBoundingBox().getCenter().add((p.getRandom().nextDouble() - 0.5) * 0.6, (p.getRandom().nextDouble() - 0.5) * 0.6, 0);
            AbilityEffects.send(p.serverLevel(), Kind.SPEED_IMPACT, p.getEyePosition(), at, 1);
            p.swing(h.left % 2 == 0 ? net.minecraft.world.InteractionHand.MAIN_HAND : net.minecraft.world.InteractionHand.OFF_HAND, true);
            p.serverLevel().playSound(null, h.target.blockPosition(), SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.PLAYERS, 0.5F, 1.3F + h.left * 0.1F);
            if (h.left == 1) push(h.target, h.target.position().subtract(p.position()).normalize().scale(0.6).add(0, 0.25, 0));
            HITS.put(entry.getKey(), new Hits(p, h.target, h.damage, h.left - 1, now + 2));
        }
    }

    // ------------------------------------------------------------------
    // Snatch
    // ------------------------------------------------------------------

    /** Everything within reach, in one blink. Returns how many things were taken (0 means nothing was there). */
    public static int snatch(ServerPlayer p, int tier) {
        ServerLevel level = p.serverLevel();
        Vec3 eye = p.getEyePosition();
        double reach = 10 + tier;
        int taken = 0;
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(reach), i -> i.isAlive() && visible(p, i.position().add(0, 0.2, 0)))) {
            if (taken >= 16) break;
            ItemStack stack = item.getItem().copy();
            int before = stack.getCount();
            p.getInventory().add(stack);
            if (stack.getCount() == before) continue;
            AbilityEffects.send(level, Kind.SPEED_ZIP, eye, item.position(), 0.6);
            if (stack.isEmpty()) item.discard(); else item.setItem(stack);
            taken++;
        }
        for (Projectile shot : level.getEntitiesOfClass(Projectile.class, p.getBoundingBox().inflate(8), s -> s.isAlive() && s.getDeltaMovement().lengthSqr() > 0.01)) {
            Entity owner = shot.getOwner();
            if (owner == p || owner != null && p.isAlliedTo(owner) || !visible(p, shot.position())) continue;
            if (taken >= 32) break;
            AbilityEffects.send(level, Kind.SPEED_ZIP, eye, shot.position(), 0.6);
            if (shot instanceof AbstractArrow arrow && arrow.pickup == AbstractArrow.Pickup.ALLOWED) p.getInventory().add(new ItemStack(Items.ARROW));
            shot.discard();
            taken++;
        }
        LivingEntity aimed = Targeting.livingEntityInSight(p, 16, t -> SpeedService.canHit(p, t) && !t.getMainHandItem().isEmpty());
        if (aimed != null) {
            ItemStack weapon = aimed.getMainHandItem().copy();
            if (aimed instanceof ServerPlayer victim) {
                // A player's weapon is knocked out of their hand, not stolen outright.
                victim.drop(weapon, false, false);
                victim.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                victim.displayClientMessage(Component.literal("Something tore it out of your hand.").withStyle(ChatFormatting.RED), true);
            } else {
                aimed.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
                if (aimed instanceof Mob mob) mob.setDropChance(EquipmentSlot.MAINHAND, 0);
                if (!p.getInventory().add(weapon)) p.drop(weapon, false);
            }
            AbilityEffects.send(level, Kind.SPEED_ZIP, eye, aimed.getEyePosition(), 1);
            taken++;
        }
        if (taken == 0) return 0;
        // To anyone watching you never moved: an afterimage holds your place while you were everywhere.
        AbilityEffects.send(level, Kind.SPEED_ZIP, p.position(), p.position(), 2);
        level.playSound(null, p.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 1.0F, 1.6F);
        level.playSound(null, p.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.6F, 1.9F);
        p.displayClientMessage(Component.literal("Snatched " + taken + (taken == 1 ? " thing" : " things") + ".").withStyle(ChatFormatting.GOLD), true);
        return taken;
    }

    private static boolean visible(ServerPlayer p, Vec3 at) {
        var hit = p.level().clip(new ClipContext(p.getEyePosition(), at, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        return hit.getType() == HitResult.Type.MISS || hit.getLocation().distanceToSqr(at) < 0.5;
    }

    // ------------------------------------------------------------------
    // Cyclone
    // ------------------------------------------------------------------

    public static boolean cycloning(ServerPlayer p) { return CYCLONES.containsKey(p.getUUID()); }

    /** True once the key has been held long enough for the ring to rise into a tornado. */
    public static boolean tornado(ServerPlayer p) { Cyclone c = CYCLONES.get(p.getUUID()); return c != null && c.tornado >= 0; }

    /** Run rings around where you stand for three seconds (a tap: it never rises into a tornado). */
    public static boolean cyclone(ServerPlayer p, int tier) { return cyclone(p, tier, false); }

    /**
     * Run rings around where you stand. While {@code held}, keeping the key down for {@link #TORNADO_HOLD} ticks
     * raises the ring into a tornado that stands as long as the key is held (up to {@link #TORNADO_TICKS}).
     */
    public static boolean cyclone(ServerPlayer p, int tier, boolean held) {
        if (cycloning(p)) return false;
        Cyclone c = new Cyclone(p, p.serverLevel(), p.position(), now(p), tier);
        c.held = held;
        c.speed = SpeedService.speedStep(p);
        // The runner sets off from where they faced, as fast as the setting they start at.
        c.laps = CycloneGeometry.Laps.start((p.getYRot() + 90) * (float) Math.PI / 180, c.speed);
        CYCLONES.put(p.getUUID(), c);
        if (held) com.jayptucker.heroesevolved.energy.StaminaDrain.start(p, "speed_cyclone",
                com.jayptucker.heroesevolved.ability.PowerBalance.drain("speed_cyclone", TORNADO_ENERGY), false,
                () -> { Cyclone ended = CYCLONES.remove(p.getUUID()); if (ended != null) release(ended, now(p)); });
        status(c);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, 1.0F, 0.7F);
        sync(c, now(p), false);
        return true;
    }

    /**
     * Where the runner's body goes this tick: along the ring's schedule, on the floor {@link CycloneGeometry#floor}
     * finds (up or down a block or two from where the ring began), walked in half-block steps so a wall between two
     * ticks still stops it. Null when the way is blocked: a wall, a climb of more than two blocks, fire or lava.
     */
    private static Vec3 lap(Cyclone c, ServerPlayer p, long now) {
        float age = c.lapAge(now);
        Vec3 to = CycloneGeometry.runner(c.center, CYCLONE_RADIUS, c.laps, age), at = p.position();
        int steps = Math.max(1, (int) Math.ceil(at.subtract(to).horizontalDistance() / .5));
        for (int i = 1; i <= steps; i++) {
            Vec3 flat = i == steps ? to : CycloneGeometry.runner(c.center, CYCLONE_RADIUS, c.laps, age - 1 + i / (float) steps);
            double floor = CycloneGeometry.floor(c.level, flat.x, flat.z, c.center.y);
            if (Double.isNaN(floor) || floor - at.y > CycloneGeometry.STEP + 1e-6) return null;
            Vec3 step = new Vec3(flat.x, floor, flat.z);
            // Fire on the path is blown out by the laps' wind rather than ending them.
            if (!SpeedService.safe(p, step) && (com.jayptucker.heroesevolved.ability.service.Elements.blowOut(p, c.level,
                    p.getBoundingBox().move(step.subtract(p.position())), 4) == 0 || !SpeedService.safe(p, step))) return null;
            at = step;
        }
        return at;
    }

    /** Is this Cyclone slow enough to be a vacuum? */
    private static boolean vacuum(Cyclone c) { return c.tornado < 0 && c.speed <= VACUUM_UP_TO; }

    /** A Cyclone's speed setting, or 0 if they aren't running one (for tests and the HUD). */
    public static int cycloneSpeed(ServerPlayer p) { Cyclone c = CYCLONES.get(p.getUUID()); return c == null || c.free ? 0 : c.speed; }

    /** Is this runner's Cyclone a vacuum right now? */
    public static boolean vacuum(ServerPlayer p) { Cyclone c = CYCLONES.get(p.getUUID()); return c != null && !c.free && vacuum(c); }

    /**
     * The scroll wheel while a Cyclone runs: one setting faster or slower, from 1 to the runner's fastest. A tornado
     * not yet anchored that slows into a vacuum comes down into one.
     */
    public static void cycloneSpeed(ServerPlayer p, int direction) {
        Cyclone c = CYCLONES.get(p.getUUID());
        if (c == null || c.free || direction == 0) return;
        int before = c.speed;
        c.speed = Math.clamp(c.speed + Integer.signum(direction), 1, SpeedService.maximumSpeedStep(p));
        if (c.speed == before) return;
        long now = now(p);
        // The runner speeds up or eases off from wherever they are on the ring; everyone is told the new laps at once.
        c.laps = c.laps.toward(c.lapAge(now), CycloneGeometry.lapSpeed(c.speed));
        if (c.tornado >= 0 && c.speed <= VACUUM_UP_TO && now - c.tornado < TORNADO_ANCHOR) {
            // The wind slows under it: the funnel falls back into the ring, and the ring empties of air.
            c.tornado = -1;
            c.start = now;
        }
        sync(c, now, false);
        Vec3 at = p.position();
        p.serverLevel().playSound(null, c.center.x, c.center.y, c.center.z, SoundEvents.BREEZE_IDLE_AIR, SoundSource.PLAYERS,
                1.0F, 0.6F + 0.2F * c.speed);
        // Faster: the air cracks round the runner as they break into the next pace. Slower: their feet skid.
        if (c.speed > before) p.serverLevel().playSound(null, at.x, at.y, at.z, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(),
                SoundSource.PLAYERS, 0.5F + 0.1F * c.speed, 1.1F + 0.12F * c.speed);
        else p.serverLevel().playSound(null, at.x, at.y, at.z, SoundEvents.SAND_STEP, SoundSource.PLAYERS, 0.9F, 0.7F);
        status(c);
    }

    private static int mode(Cyclone c) {
        return c.tornado >= 0 ? CycloneStatusPayload.TORNADO : c.reactor ? CycloneStatusPayload.REACTOR
                : vacuum(c) ? CycloneStatusPayload.VACUUM : CycloneStatusPayload.RING;
    }

    /** Tells the runner how their Cyclone runs (or that it's over), for the HUD and the scroll wheel. */
    private static void status(Cyclone c) {
        c.sentMode = mode(c);
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(c.player,
                new CycloneStatusPayload(c.speed, SpeedService.maximumSpeedStep(c.player), c.sentMode));
    }

    private static void statusOver(ServerPlayer p) {
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(p, new CycloneStatusPayload(0, 0, 0));
    }

    /** A radioactive player or a villager in meltdown inside the ring: it won't rise round them. */
    private static boolean reactorInside(Cyclone c) {
        for (LivingEntity e : c.level.getEntitiesOfClass(LivingEntity.class, new AABB(c.center, c.center).inflate(CYCLONE_RADIUS + 1),
                e -> e != c.player && e.isAlive() && e.position().subtract(c.center).horizontalDistanceSqr() <= (CYCLONE_RADIUS + 1) * (CYCLONE_RADIUS + 1)))
            if (com.jayptucker.heroesevolved.hazard.Suits.radioactive(e) || com.jayptucker.heroesevolved.village.VillagerMeltdown.critical(e)) return true;
        return false;
    }

    /** True once the tornado stands on its own and its runner has gone. */
    public static boolean standing(ServerPlayer p) { Cyclone c = CYCLONES.get(p.getUUID()); return c != null && c.free; }

    /**
     * The key was let go: a ring runs out its three seconds; a tornado not yet anchored breaks now; an anchored
     * one stands on without its runner.
     */
    public static void releaseCyclone(ServerPlayer p) {
        Cyclone c = CYCLONES.get(p.getUUID());
        if (c == null) return;
        c.held = false;
        if (c.tornado < 0 || c.free) return;
        long now = now(p);
        if (now - c.tornado >= TORNADO_ANCHOR) letGo(c, now);
        else { CYCLONES.remove(p.getUUID()); release(c, now); }
    }

    /** The runner steps out of their tornado; it keeps turning where it stands. */
    private static void letGo(Cyclone c, long now) {
        c.free = true;
        statusOver(c.player);
        c.player.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
        sync(c, now, false);
    }

    private static void sync(Cyclone c, long now, boolean ended) {
        // Its age is the laps' clock, which a tornado falling back into a vacuum does not restart.
        SpeedCyclonePayload.send(c.level, c.player, c.center, (float) CYCLONE_RADIUS, (int) (now - c.born),
                c.tornado < 0 ? -1 : (int) (now - c.tornado), ended, c.free, SpeedCyclonePayload.SPEED, c.laps);
    }

    private static void tickCyclones(long now) {
        for (var entry : List.copyOf(CYCLONES.entrySet())) {
            Cyclone c = entry.getValue();
            ServerPlayer p = c.player;
            long age = now - c.start;
            long built = c.tornado < 0 ? -1 : now - c.tornado;
            if (!c.free && (!PowerRules.canAct(p) || p.level() != c.level || p.isRemoved() || !p.isAlive())) {
                // An anchored tornado outlasts its runner; anything else ends with them.
                if (built >= TORNADO_ANCHOR && !p.isRemoved()) letGo(c, now);
                else { CYCLONES.remove(entry.getKey()); com.jayptucker.heroesevolved.energy.StaminaDrain.stop(p, "speed_cyclone"); statusOver(p); sync(c, now, true); continue; }
            }
            if (c.tornado < 0 && c.held && age >= TORNADO_HOLD && !vacuum(c)) {
                if (reactorInside(c)) {
                    if (!c.reactor) p.displayClientMessage(Component.literal("You can't lift a reactor into the wind. It stays a ring.")
                            .withStyle(ChatFormatting.GOLD), true);
                    c.reactor = true;
                } else { c.reactor = false; rise(c, now); built = 0; }
            }
            // A ring lasts three seconds; held, a vacuum (or a ring a reactor keeps down) lasts as long as it is paid for.
            boolean lingers = c.held;
            int ringTicks = vacuum(c) || c.reactor ? VACUUM_TICKS : TORNADO_HOLD + 1;
            if (c.tornado < 0 && age >= (lingers ? ringTicks : CYCLONE_TICKS)) { CYCLONES.remove(entry.getKey()); release(c, now); continue; }
            if (built >= TORNADO_STAND) { CYCLONES.remove(entry.getKey()); release(c, now); continue; }
            if (built == TORNADO_ANCHOR) anchor(c);
            if (!c.free) {
                // The visible runner is also the body enemies can hit.
                Vec3 next = lap(c, p, now);
                if (next == null) {
                    CYCLONES.remove(entry.getKey()); release(c, now); continue;
                }
                p.teleportTo(c.level, next.x, next.y, next.z, p.getYRot(), p.getXRot());
                p.setPos(next);
                push(p, Vec3.ZERO);
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 3, 6, false, false, false));
                p.fallDistance = 0;
            }
            if (c.tornado >= 0) twister(c, now); else if (vacuum(c)) vacuumRing(c, age); else ring(c, age);
            // The wind of the laps (or the airless vacuum) puts out fire inside the ring; a risen tornado does its own.
            if (c.tornado < 0 && age % 5 == 0)
                com.jayptucker.heroesevolved.ability.service.Elements.blowOut(p, c.level,
                        com.jayptucker.heroesevolved.ability.service.Elements.groundRing(c.center, CYCLONE_RADIUS + 1), 24);
            if (mode(c) != c.sentMode) status(c);
            if (age % 20 == 0 && age > 0) sync(c, now, false);
            // The rush of the laps: quicker, louder and higher the faster they run.
            int beat = Math.max(4, 10 - c.speed);
            if (age % beat == 0) c.level.playSound(null, c.center.x, c.center.y, c.center.z, SoundEvents.BREEZE_IDLE_AIR, SoundSource.PLAYERS,
                    c.tornado >= 0 ? 1.6F : 0.7F + 0.08F * c.speed, c.tornado >= 0 ? 0.7F : 1.0F + 0.13F * c.speed);
        }
    }

    /** The ring: three seconds of wind dragging enemies round and up, flinging their shots away. */
    private static void ring(Cyclone c, long age) {
        ServerPlayer p = c.player;
        for (Entity e : c.level.getEntities(p, new AABB(c.center, c.center).inflate(CYCLONE_RADIUS + 1),
                e -> e instanceof Projectile || e instanceof LivingEntity l && SpeedService.canHit(p, l))) {
            Vec3 radial = e.position().subtract(c.center).multiply(1, 0, 1);
            double distance = radial.length();
            if (distance > CYCLONE_RADIUS + 1) continue;
            Vec3 out = distance < 1.0E-3 ? new Vec3(1, 0, 0) : radial.scale(1 / distance);
            if (e instanceof Projectile shot) { fling(p, shot, out); continue; }
            LivingEntity living = (LivingEntity) e;
            c.caught.add(living.getUUID());
            Vec3 around = new Vec3(-out.z, 0, out.x);
            // Faster settings drag harder: speed 3 is the old wind, 6 half again as strong.
            double drag = 0.75 + 0.08 * c.speed;
            double pull = distance > 2.5 ? -0.14 : 0.06;
            double lift = Math.min(0.12, 0.04 + age * 0.0015);
            push(living, around.scale(0.6 * drag).add(out.scale(pull)).add(0, living.getY() - c.center.y < 3.5 ? lift : 0, 0));
            living.fallDistance = 0;
            // Balanced to its stamina (tools/balance.py): 1.2 + 0.3 a tier every half second, about 12 a target at Level 6,
            // a little more at the top speeds.
            if (age % 10 == 0 && (!c.held || age >= TORNADO_HOLD - 30)) SpeedService.hit(p, living, (1.2F + c.tier * 0.3F) * (0.85F + 0.05F * c.speed) * (living instanceof ServerPlayer ? 0.6F : 1));
        }
    }

    /**
     * A slow Cyclone: the air is dragged out of the ring. Whatever is caught is held where it is (no lift), can't
     * breathe (see {@link #suffocate}), and burns out; shots are still flung away.
     */
    private static void vacuumRing(Cyclone c, long age) {
        ServerPlayer p = c.player;
        if (age % 10 == 0) SetPiecePayload.send(c.level, Piece.SPEED_VACUUM, c.center, c.center.add(0, 1, 0), (float) CYCLONE_RADIUS, p);
        Set<UUID> inside = new HashSet<>();
        for (Entity e : c.level.getEntities(p, new AABB(c.center, c.center).inflate(CYCLONE_RADIUS + 1),
                e -> e instanceof Projectile || e instanceof LivingEntity l && SpeedService.canHit(p, l))) {
            Vec3 radial = e.position().subtract(c.center).multiply(1, 0, 1);
            double distance = radial.length();
            if (distance > CYCLONE_RADIUS + 1) continue;
            Vec3 out = distance < 1.0E-3 ? new Vec3(1, 0, 0) : radial.scale(1 / distance);
            if (e instanceof Projectile shot) { fling(p, shot, out); continue; }
            LivingEntity living = (LivingEntity) e;
            c.caught.add(living.getUUID());
            // Held: their motion bleeds away, and the low pressure draws them a little toward the eye.
            Vec3 held = living.getDeltaMovement().multiply(0.2, 1, 0.2);
            if (distance > 2.5) held = held.add(out.scale(-0.05));
            living.setDeltaMovement(held);
            living.hurtMarked = true;
            living.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 10, 2, false, false));
            living.fallDistance = 0;
            if (living.isOnFire()) living.clearFire();
            inside.add(living.getUUID());
            suffocate(c, living, c.airless.merge(living.getUUID(), 1, Integer::sum));
        }
        c.airless.keySet().retainAll(inside);
    }

    /**
     * Held in the vacuum for {@code held} ticks. Anything that breathes has its air dragged out ({@link #VACUUM_AIR} a
     * tick, so a player watches their bubbles go); once it's gone, or after {@link #VACUUM_GASP} ticks for something
     * that doesn't breathe (the undead once shrugged the vacuum off: Trello, December 2026), it chokes every half
     * second, and its breath is drawn out of it toward the eye. Choking is drowning in the air: it ignores armour,
     * throws nobody back, and the runner is credited with the death.
     */
    private static void suffocate(Cyclone c, LivingEntity living, int held) {
        if (living instanceof net.minecraft.world.entity.player.Player player && player.getAbilities().invulnerable) return;
        boolean breathes = !living.canBreatheUnderwater();
        if (breathes) living.setAirSupply(Math.max(-20, living.getAirSupply() - VACUUM_AIR));
        boolean out = breathes ? living.getAirSupply() <= -20 : held >= VACUUM_GASP;
        if (!out || held % 10 != 0) return;
        float harm = (1.0F + c.tier * 0.25F) * (living instanceof ServerPlayer ? 0.6F : 1);
        living.hurt(c.player.damageSources().source(net.minecraft.world.damagesource.DamageTypes.DROWN, c.player), harm);
        SetPiecePayload.send(c.level, Piece.SPEED_GASP, living.getEyePosition(), c.center.add(0, 1, 0), living.getBbWidth(), living);
    }

    /** How many ticks this creature has been held without a breath in a runner's vacuum, or 0 (for tests). */
    public static int airless(ServerPlayer runner, LivingEntity caught) {
        Cyclone c = CYCLONES.get(runner.getUUID());
        return c == null ? 0 : c.airless.getOrDefault(caught.getUUID(), 0);
    }

    private static void fling(ServerPlayer p, Projectile shot, Vec3 out) {
        if (shot.getOwner() == p || shot.getOwner() != null && p.isAlliedTo(shot.getOwner())) return;
        push(shot, out.scale(1.2).add(0, 0.15, 0));
    }

    /** Held long enough, the ring rises: the wind climbs into a funnel over the runner. */
    private static void rise(Cyclone c, long now) {
        c.tornado = now;
        sync(c, now, false);
        Vec3 o = c.center;
        c.level.playSound(null, o.x, o.y, o.z, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, 1.6F, 0.45F);
        c.level.playSound(null, o.x, o.y, o.z, SoundEvents.ELYTRA_FLYING, SoundSource.PLAYERS, 1.4F, 0.6F);
        com.jayptucker.heroesevolved.network.CameraShakePayload.sendAround(c.level, o, 24, 0.35F, 30);
    }

    /** Held long enough, the tornado is anchored: it can stand without its runner, while its upkeep is paid. */
    private static void anchor(Cyclone c) {
        Vec3 o = c.center;
        c.level.playSound(null, o.x, o.y + 6, o.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 0.9F, 0.7F);
        c.level.playSound(null, o.x, o.y, o.z, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, 1.4F, 0.5F);
        com.jayptucker.heroesevolved.network.CameraShakePayload.sendAround(c.level, o, 28, 0.3F, 16);
    }

    /**
     * The tornado: it draws in everything for {@link #TORNADO_PULL} blocks, whirls what reaches it round the
     * funnel's wall and carries it up, hurts it every half second and leaves it no air (see {@link TornadoWind}).
     */
    private static void twister(Cyclone c, long now) {
        ServerPlayer p = c.player;
        float built = now - c.tornado, height = TornadoShape.height(built);
        TornadoWind.blow(p, c.level, c.center, built, (float) CYCLONE_RADIUS, TORNADO_PULL, 2.5F + c.tier * 0.5F, true, c.caught, now);
        if ((now - c.tornado) % 37 == 11) {
            Vec3 o = c.center;
            c.level.playSound(null, o.x, o.y + height * 0.6, o.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 0.45F, 1.5F);
        }
    }

    /** The ring breaks (or the tornado comes down): everything it carried is thrown up and out. */
    private static void release(Cyclone c, long now) {
        com.jayptucker.heroesevolved.energy.StaminaDrain.stop(c.player, "speed_cyclone");
        boolean tornado = c.tornado >= 0;
        if (!c.free) statusOver(c.player);
        for (UUID id : c.caught) {
            if (!(c.level.getEntity(id) instanceof LivingEntity living) || !living.isAlive()
                    || living.distanceToSqr(c.center) > (tornado ? 40 * 40 : 12 * 12)) continue;
            Vec3 out = living.position().subtract(c.center).multiply(1, 0, 1);
            out = out.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : out.normalize();
            push(living, tornado ? out.scale(1.4).add(0, 0.5, 0) : out.scale(1.1).add(0, 0.9, 0));
        }
        sync(c, now, true);
        AbilityEffects.send(c.level, Kind.SPEED_BOOM, c.center.add(0, 1, 0), c.center.add(0, 2, 0), tornado ? 3 : 2);
        c.level.playSound(null, c.center.x, c.center.y, c.center.z, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), SoundSource.PLAYERS,
                tornado ? 1.8F : 1.3F, tornado ? 0.45F : 0.6F);
        if (tornado) com.jayptucker.heroesevolved.network.CameraShakePayload.sendAround(c.level, c.center, 32, 0.6F, 14);
    }

    // ------------------------------------------------------------------
    // Lightspeed
    // ------------------------------------------------------------------

    /**
     * One streak forward, up to 48 blocks along a clear path. Everything within reach of the line is
     * struck, set briefly alight by the friction and thrown aside; a sonic boom goes off where you stop.
     * Spends all your Momentum for damage. Returns how many were struck, or -1 if there was no room to run.
     */
    public static int lightspeed(ServerPlayer p, int tier) {
        Vec3 direction = SpeedService.horizontal(p.getLookAngle());
        Vec3 start = p.position(), end = SpeedService.swept(p, direction.scale(LIGHTSPEED_RANGE));
        if (end.distanceToSqr(start) < 16) return -1;
        int momentum = SpeedService.spendMomentum(p, 0);
        float damage = 8 + tier + momentum / 5F;
        ServerLevel level = p.serverLevel();
        Vec3 axis = end.subtract(start);
        double length = axis.length();
        Vec3 dir = axis.scale(1 / length), side = new Vec3(-dir.z, 0, dir.x);
        int struck = 0;
        for (LivingEntity t : level.getEntitiesOfClass(LivingEntity.class, new AABB(start, end).inflate(2), t -> SpeedService.canHit(p, t))) {
            Vec3 rel = t.position().subtract(start);
            double along = rel.dot(dir);
            if (along < -0.5 || along > length + 0.5 || Math.abs(rel.dot(side)) > 1.8) continue;
            if (++struck > 24) break;
            t.invulnerableTime = 0;
            SpeedService.hit(p, t, damage * (t instanceof ServerPlayer ? 0.6F : 1));
            t.igniteForSeconds(2);
            push(t, side.scale(rel.dot(side) >= 0 ? 1.0 : -1.0).add(dir.scale(0.5)).add(0, 0.45, 0));
        }
        SpeedService.move(p, end);
        // Nothing heats a body like that streak: without the velocity suit it scorches.
        SpeedFriction.burst(p, SpeedFriction.LIGHTSPEED_HEAT);
        AbilityEffects.send(level, Kind.SPEED_STREAK, start.add(0, 0.05, 0), end.add(0, 0.05, 0), 1 + momentum / 50F);
        AbilityEffects.send(level, Kind.SPEED_BOOM, end.add(0, 1, 0), end.add(0, 1, 0).add(dir), 2.5);
        for (LivingEntity t : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(5), t -> SpeedService.canHit(p, t))) {
            Vec3 out = t.position().subtract(end).multiply(1, 0, 1);
            push(t, (out.lengthSqr() < 1.0E-4 ? dir : out.normalize()).scale(0.9).add(0, 0.4, 0));
            SpeedService.hit(p, t, 4);
        }
        level.playSound(null, p.blockPosition(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 0.8F, 1.3F);
        level.playSound(null, start.x, start.y, start.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 0.4F, 1.8F);
        return struck;
    }

    // ------------------------------------------------------------------

    static void tick(MinecraftServer server, long now) {
        tickHits(now);
        tickCyclones(now);
        SpeedWindArms.tick(now);
        SpeedContainment.tick(now);
        SpeedFriction.tick(server, now);
        CHAINS.entrySet().removeIf(e -> now >= e.getValue().until + 20);
    }

    static void forget(ServerPlayer p) {
        com.jayptucker.heroesevolved.energy.StaminaDrain.stop(p, "speed_cyclone");
        CHAINS.remove(p.getUUID()); HITS.remove(p.getUUID()); SpeedWindArms.forget(p); SpeedContainment.forget(p); SpeedFriction.forget(p);
        Cyclone c = CYCLONES.remove(p.getUUID());
        if (c != null) { statusOver(p); sync(c, now(p), true); }
    }

    static void clear() { for (Cyclone c : List.copyOf(CYCLONES.values())) com.jayptucker.heroesevolved.energy.StaminaDrain.stop(c.player, "speed_cyclone"); CHAINS.clear(); HITS.clear(); CYCLONES.clear(); SpeedWindArms.clear(); SpeedContainment.clear(); SpeedFriction.clear(); }
}

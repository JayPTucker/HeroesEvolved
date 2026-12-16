package com.jayptucker.heroesevolved.electro;

import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.ability.ProjectileRanges;
import com.jayptucker.heroesevolved.ability.AbilityRanges;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.entity.EntityCarryService;
import com.jayptucker.heroesevolved.flight.FlightSkillService;
import com.jayptucker.heroesevolved.grid.GridDisruption;
import static com.jayptucker.heroesevolved.config.HeroesEvolvedConfig.COMMON;
import static com.jayptucker.heroesevolved.electro.ElectroGeometry.*;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.ChargeStatePayload;
import com.jayptucker.heroesevolved.network.ScreenTintPayload;
import com.jayptucker.heroesevolved.progression.MasteryService;
import com.jayptucker.heroesevolved.speed.SpeedService;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CopperBulbBlock;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.LightningRodBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Electrokinesis. Static builds in the electrokinetic as they fight and sprint (Charge, 0 to 100): at 50 they are
 * Charged and their lightning leaps farther; at 100 they are Overcharged and their next power is empowered,
 * spending it all. Past 50, any other ability spends it for a boost ({@link ChargeBoost}). Water bleeds the
 * charge straight back into them.
 *
 * <ul>
 *   <li>Chain Lightning: tap for a forked bolt that leaps between foes; hold for Live Current, a
 *   continuous stream that locks the target's muscles.</li>
 *   <li>Ball Lightning: a homing orb that lashes what it passes; Shift bursts it early.</li>
 *   <li>Thunderstrike: mark a spot, and lightning strikes it a moment later; it electrifies water.</li>
 *   <li>Ride the Lightning: become a bolt, reappear down the line, and leave a live scar behind.</li>
 *   <li>Storm Surge: gather the storm, then release it at everything around you.</li>
 * </ul>
 */
public final class ElectroService {
    /** The same numbers the field and the HUD's meter read ({@link ElectroGeometry}). */
    public static final int MAX_CHARGE = ElectroGeometry.MAX_CHARGE, CHARGED = ElectroGeometry.CHARGED;
    public static final int STATIC_TOUCH_UNLOCK_LEVEL = 2;
    public static final int STATIC_TOUCH_ENERGY_COST = 4;
    /** Held longer than this, Chain Lightning becomes Live Current. */
    public static final int TAP_TICKS = 6;
    private static final int STREAM_TICKS = 80;
    private static final int ELECTRIC_TINT = 0x5555AAFF;
    private static final double ORB_SPEED = .55;
    private static final int ORB_LIFETIME_TICKS = (int) Math.ceil(ProjectileRanges.BALL_LIGHTNING / ORB_SPEED) + 1 + SLING;

    /**
     * One electrokinetic's Charge. It keeps its {@code ServerPlayer} (game-test players are not ticked by the level), and
     * what its owner's client and watchers last heard, so a change goes out once, on the next server tick.
     */
    private static final class Charge {
        ServerPlayer player;
        int value, tier, synced = -1;
        long lastGain;
        boolean refused;
    }
    private static final class Hold {
        final ServerPlayer player; final int level; final long started; final ResourceKey<Level> dimension;
        /** Shift was held as the key went down: a tap at a device switches it off (Remote Hand, Kill Switch). */
        final boolean off;
        boolean streaming, empowered; LivingEntity target;
        Hold(ServerPlayer player, int level, long started, boolean off) {
            this.player = player; this.level = level; this.started = started; this.dimension = player.level().dimension(); this.off = off;
        }
    }
    private record Strike(UUID owner, ServerLevel level, Vec3 at, long due, int powerLevel) {}
    private record Surge(ServerPlayer player, int level, long releaseAt, ResourceKey<Level> dimension, double radius) {}
    private record Scar(UUID owner, ServerLevel level, List<Vec3> path, AABB bounds, long until, int powerLevel, Set<UUID> struck) {}

    /**
     * One Chain Lightning in flight. The leader leaves the hand on the release and the hit lands on
     * {@link ElectroGeometry#LEADER_TICKS}; every hop is a dart leader that dances on from the last body and lands
     * {@link ElectroGeometry#HOP_GAP} ticks later, so the shock always arrives with the drawn return stroke. Keeps its
     * {@code ServerPlayer} (game-test players are not ticked by the level).
     */
    private static final class Bolt {
        final ServerPlayer player;
        final ServerLevel level;
        final int powerLevel;
        final boolean over, off;
        float damage;
        /** What the first stroke lands on: a body (and the hops left after it), a block, or a primed orb. */
        LivingEntity current;
        int hopsLeft, hop;
        BlockHitResult block;
        Orb relay;
        final Set<UUID> struck = new HashSet<>();
        long due;

        Bolt(ServerPlayer player, int powerLevel, boolean over, boolean off, float damage) {
            this.player = player;
            this.level = player.serverLevel();
            this.powerLevel = powerLevel;
            this.over = over;
            this.off = off;
            this.damage = damage;
        }
    }

    private static final Map<UUID, Charge> CHARGE = new HashMap<>();
    private static final Map<UUID, Hold> HOLDS = new HashMap<>();
    private static final List<Orb> ORBS = new ArrayList<>();
    private static final List<Strike> STRIKES = new ArrayList<>();
    private static final Map<UUID, Surge> SURGES = new HashMap<>();
    private static final List<Scar> SCARS = new ArrayList<>();
    private static final List<Bolt> BOLTS = new ArrayList<>();
    /** Light blocks placed for a lightning flash, and when each goes dark again. */
    private static final Map<ServerLevel, Map<BlockPos, Long>> LIGHTS = new HashMap<>();

    private static int powerDamageDepth;

    private ElectroService() {
    }

    public static boolean isDealingPowerDamage() {
        return powerDamageDepth > 0;
    }

    // ------------------------------------------------------------------
    // Charge
    // ------------------------------------------------------------------

    public static int charge(ServerPlayer player) {
        Charge charge = CHARGE.get(player.getUUID());
        return charge == null ? 0 : charge.value;
    }

    public static void addCharge(ServerPlayer player, int amount) {
        Charge charge = CHARGE.computeIfAbsent(player.getUUID(), ignored -> new Charge());
        charge.player = player;
        charge.value = Math.clamp(charge.value + amount, 0, MAX_CHARGE);
        if (amount > 0) charge.lastGain = player.serverLevel().getGameTime();
        announce(player, charge);
    }

    /** Overcharge (the skill) and drinking in lightning fill it at once. */
    public static void fillCharge(ServerPlayer player) {
        addCharge(player, MAX_CHARGE);
    }

    /** Spends a full charge if there is one: the power being cast is empowered. */
    public static boolean spendOvercharge(ServerPlayer player) {
        Charge charge = CHARGE.get(player.getUUID());
        if (charge == null || charge.value < MAX_CHARGE) return false;
        charge.value = 0;
        announce(player, charge);
        player.displayClientMessage(Component.literal("Overcharged!").withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD), true);
        com.jayptucker.heroesevolved.progression.EvolutionTrials.advance(player, ModAbilities.ELECTROKINESIS_ID);
        return true;
    }

    /** Spends whatever charge there is; returns how much. */
    public static int drainCharge(ServerPlayer player) {
        Charge charge = CHARGE.get(player.getUUID());
        if (charge == null || charge.value == 0) return 0;
        int spent = charge.value;
        charge.value = 0;
        announce(player, charge);
        return spent;
    }

    /**
     * A move was refused for lack of Charge: the owner's meter shakes, as the stamina bar does for stamina. Call it
     * wherever a move needs Charge it doesn't have.
     */
    public static void refuseCharge(ServerPlayer player) {
        Charge charge = CHARGE.computeIfAbsent(player.getUUID(), ignored -> new Charge());
        charge.player = player;
        charge.refused = true;
    }

    /** Whether a refusal is waiting to go to this player's meter with the next sync: for tests. */
    public static boolean chargeRefusalPending(ServerPlayer player) {
        Charge charge = CHARGE.get(player.getUUID());
        return charge != null && charge.refused;
    }

    /** What this player's client was last told their Charge is (-1 before anything was sent): for tests. */
    public static int syncedCharge(ServerPlayer player) {
        Charge charge = CHARGE.get(player.getUUID());
        return charge == null ? -1 : charge.synced;
    }

    /** Tells the owner and everyone watching of every Charge that changed (or was refused) since the last tick. */
    private static void syncCharges() {
        for (Charge charge : CHARGE.values()) {
            if (charge.player == null || charge.value == charge.synced && !charge.refused) continue;
            int flags = charge.refused ? ChargeStatePayload.REFUSED : 0;
            charge.synced = charge.value;
            charge.refused = false;
            sendCharge(charge.player, charge.value, flags);
        }
    }

    private static void sendCharge(ServerPlayer player, int value, int flags) {
        if (player.connection == null) return;
        try {
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntityAndSelf(player,
                    new ChargeStatePayload(player.getId(), value, flags));
        } catch (RuntimeException ignored) {
            // A game-test fake player has no tracking set; the Charge still lives on the server.
        }
    }

    /**
     * Someone started watching a player: tell them how charged that body is now, or that it holds none, so a Charge
     * that faded while they were out of sight is never drawn from what they heard before.
     */
    public static void tracking(ServerPlayer watcher, Entity target) {
        if (!(target instanceof ServerPlayer tracked) || watcher.connection == null) return;
        Charge charge = CHARGE.get(tracked.getUUID());
        try {
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(watcher,
                    new ChargeStatePayload(tracked.getId(), charge == null ? -1 : charge.value, 0));
        } catch (RuntimeException ignored) {
            // A fake watcher has no connection to send on.
        }
    }

    private static void announce(ServerPlayer player, Charge charge) {
        int tier = charge.value >= MAX_CHARGE ? 2 : charge.value >= CHARGED ? 1 : 0;
        if (tier == charge.tier) return;
        boolean rising = tier > charge.tier;
        charge.tier = tier;
        if (!rising) return;
        if (tier == 2) {
            player.displayClientMessage(Component.literal("OVERCHARGED: your next power is empowered.")
                    .withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD), true);
            sound(player, ModSounds.ELECTRO_POWER_UP.get(), 0.7F, 1.15F);
        } else {
            player.displayClientMessage(Component.literal("Charged: your lightning leaps farther.")
                    .withStyle(ChatFormatting.AQUA), true);
            sound(player, SoundEvents.COPPER_BULB_TURN_ON, 0.8F, 1.2F);
        }
    }

    /** Every tick for an awakened electrokinetic: static from sprinting and storms, decay, water. */
    public static void playerTick(ServerPlayer player) {
        long now = player.serverLevel().getGameTime();
        if (player.tickCount % 20 == 0) {
            if (player.isSprinting()) addCharge(player, 2);
            if (stormEnergyBonus(player) > 0) addCharge(player, 3);
            Charge charge = CHARGE.get(player.getUUID());
            if (charge != null && charge.value > 0 && now - charge.lastGain > CHARGE_HOLD_TICKS) addCharge(player, -CHARGE_DECAY);
        }
        if (player.isInWaterOrBubble() && charge(player) >= 20) waterDischarge(player);
        // The body wears its Charge as a field (client/ElectroChargeField), drawn from the synced number: nothing to send.
        ambientCrackle(player, now);
    }

    /** Stepping into water with charge in you: it all goes out at once, through the water and through you. */
    private static void waterDischarge(ServerPlayer player) {
        int spent = drainCharge(player);
        ServerLevel level = player.serverLevel();
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(5),
                entity -> hostile(player, entity) && entity.isInWaterOrBubble() && player.hasLineOfSight(entity))) {
            drawArc(level, player.position().add(0, 0.5, 0), entity.getBoundingBox().getCenter(), level.getRandom());
            shock(player, entity, 2 + spent / 12F);
        }
        show(level, Piece.ELECTRO_PULSE, player.position(), player.position(), 4, null);
        jolt(player, 1 + spent / 25F);
        sound(player, ModSounds.ELECTRO_FRY.get(), 0.9F, 1.0F);
        player.displayClientMessage(Component.literal("Your charge bleeds out into the water, and through you!")
                .withStyle(ChatFormatting.RED), true);
    }

    // ------------------------------------------------------------------
    // Chain Lightning and Live Current
    // ------------------------------------------------------------------

    public static boolean isHolding(ServerPlayer player) {
        return HOLDS.containsKey(player.getUUID());
    }

    public static boolean canStartCast(ServerPlayer player) {
        return PowerRules.canAct(player) && !isHolding(player) && !isSurging(player) && !BlackoutService.winding(player);
    }

    /** The Chain Lightning key went down. A quick release fires the bolt; holding on becomes Live Current. */
    public static void press(ServerPlayer player, int powerLevel) { press(player, powerLevel, false); }

    /** As {@link #press(ServerPlayer, int)}; {@code off} when Shift was held, so a tap at a device switches it off. */
    public static void press(ServerPlayer player, int powerLevel, boolean off) {
        if (!canStartCast(player)) return;
        HOLDS.put(player.getUUID(), new Hold(player, powerLevel, player.serverLevel().getGameTime(), off));
        ArmPosePayload.show(player, ArmPose.ELECTRO_DRAW, TAP_TICKS + 1);
        Vec3 palm = handPosition(player);
        show(player.serverLevel(), Piece.ELECTRO_DRAW, palm, palm, 1, player);
    }

    /** The key came up: a tap fires Chain Lightning, a hold ends the stream. */
    public static void release(ServerPlayer player) {
        Hold hold = HOLDS.remove(player.getUUID());
        if (hold == null) return;
        if (hold.streaming) endStream(player);
        else if (PowerRules.canAct(player) && hold.dimension.equals(player.level().dimension())) chainLightning(player, hold.level, hold.off);
    }

    /** Shift + key while streaming: stop at once. */
    public static boolean stopStream(ServerPlayer player) {
        Hold hold = HOLDS.remove(player.getUUID());
        if (hold == null) return false;
        if (hold.streaming) endStream(player);
        else ArmPosePayload.clear(player);
        return true;
    }

    private static void endStream(ServerPlayer player) {
        ArmPosePayload.clear(player);
        sound(player, ModSounds.ELECTRO_POWER_DOWN.get(), 0.45F, 1.15F);
    }

    /** A forked bolt from the fingertips that leaps between foes. Charged adds a leap; Overcharged adds two and hits harder. */
    public static void chainLightning(ServerPlayer player, int powerLevel) { chainLightning(player, powerLevel, false); }

    /**
     * As {@link #chainLightning(ServerPlayer, int)}. A bolt that ends on a block can work it instead of charging it
     * ({@link ElectroMachines#struck}: Remote Hand and Kill Switch); {@code off} is Shift.
     */
    public static void chainLightning(ServerPlayer player, int powerLevel, boolean off) {
        ServerLevel level = player.serverLevel();
        Vec3 hand = handPosition(player);
        Vec3 eye = player.getEyePosition(), aim = player.getLookAngle();
        double reach = ProjectileRanges.CHAIN_LIGHTNING;
        BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(aim.scale(reach)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        boolean charged = charge(player) >= CHARGED;
        LivingEntity target = Targeting.livingEntityInRange(player, ProjectileRanges.CHAIN_LIGHTNING, ClipContext.Fluid.NONE, entity -> hostile(player, entity));
        double limit = Math.min(eye.distanceTo(hit.getLocation()), target == null ? reach : eye.distanceTo(target.getBoundingBox().getCenter()));
        Orb relay = aimedOrb(player, eye, aim, limit);
        boolean over = (target != null || relay != null) && spendOvercharge(player);
        Bolt bolt = new Bolt(player, powerLevel, over, off, (4.0F + powerLevel * 1.5F) * (over ? 1.4F : 1.0F));
        Vec3 end;
        if (relay != null) {
            bolt.relay = relay;
            relay.relayAt = level.getGameTime() + LEADER_TICKS + ORB_PRIME;
            end = relay.position;
        } else if (target == null) {
            bolt.block = hit;
            end = hit.getLocation();
        } else {
            bolt.current = target;
            bolt.hopsLeft = powerLevel - 1 + (charged ? 1 : 0) + (over ? 2 : 0) + (com.jayptucker.heroesevolved.amplify.Amplification.surged(player) ? 1 : 0);
            end = target.getBoundingBox().getCenter();
        }
        bolt.due = level.getGameTime() + LEADER_TICKS;
        BOLTS.add(bolt);
        // The leader leaves the hand now and feels its way to its mark; the return stroke, and the hit, land on
        // LEADER_TICKS (tickBolt). A bolt into open air (a miss) draws as a leader that dies there.
        boolean miss = relay == null && target == null && hit.getType() != HitResult.Type.BLOCK;
        // The seed's lowest bit is the miss (ElectroArt reads it); the rest shapes the channel.
        seeded(level, Piece.ELECTRO_BOLT, hand, end, (over ? 1.7 : charged ? 1.3 : 1) * (miss ? .6 : 1), player,
                level.random.nextInt() << 1 | (miss ? 1 : 0));
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                over ? ModSounds.ELECTRO_BOLT.get() : ModSounds.ELECTRO_ZAP.get(), SoundSource.PLAYERS, over ? 0.7F : 0.6F, 1.0F);
        sound(player, SoundEvents.COPPER_BULB_TURN_ON, 0.7F, 1.6F);
        ArmPosePayload.show(player, ArmPose.ELECTRO_CAST, 12);
        backfireIfWet(player, powerLevel);
        MasteryService.markPowerUse(player, ModAbilities.ELECTROKINESIS_ID);
    }

    /** A bolt's return stroke: the hit lands where the leader went, and a chain's next dart leader sets out. */
    private static void tickBolt(Bolt bolt, long now) {
        if (now < bolt.due) return;
        ServerPlayer player = bolt.player;
        ServerLevel level = bolt.level;
        if (!player.isAlive() || player.isRemoved() || player.serverLevel() != level || !PowerRules.canAct(player)) {
            BOLTS.remove(bolt);
            return;
        }
        if (bolt.relay != null) {
            BOLTS.remove(bolt);
            Orb relay = bolt.relay;
            if (!ORBS.contains(relay)) return;
            show(level, Piece.ELECTRO_PRIME, relay.position, relay.position, .81, null);
            level.playSound(null, relay.position.x, relay.position.y, relay.position.z,
                    ModSounds.ELECTRO_ARC.get(), SoundSource.PLAYERS, .8F, 1.1F);
            return;
        }
        if (bolt.block != null) {
            BOLTS.remove(bolt);
            BlockHitResult hit = bolt.block;
            if (hit.getType() == HitResult.Type.BLOCK) {
                if (!level.hasChunkAt(hit.getBlockPos())) return;
                seeded(level, Piece.ELECTRO_CONTACT, hit.getLocation(), hit.getLocation().add(Vec3.atLowerCornerOf(hit.getDirection().getNormal())), 1, null, (int) (now % 997));
                show(level, Piece.ELECTRO_PULSE, hit.getLocation(), hit.getLocation(), 1.2, null, 2);
                // Shift: a device or machine answers first (Remote Hand, Kill Switch); bare metal hauls you (Counterweight).
                if (!ElectroMachines.struck(player, hit, bolt.off) && !(bolt.off && ElectroMachines.counterweight(player))) {
                    energize(level, hit.getBlockPos(), player, COMMON.gridLightningCharge.get());
                    // A bolt ending on metal runs on through it to whoever touches it (Trello #233).
                    Conduction.intoBlock(player, level, hit.getBlockPos(), hit.getLocation(), bolt.damage);
                }
            } else if (bolt.off) ElectroMachines.counterweight(player); // a lattice anchor in the open
            flashLight(level, hit.getLocation(), 3);
            return;
        }
        LivingEntity target = bolt.current;
        if (target == null || !target.isAlive() || target.level() != level) {
            BOLTS.remove(bolt);
            return;
        }
        shock(player, target, bolt.damage);
        bolt.struck.add(target.getUUID());
        if (bolt.hop == 0) flashLight(level, target.getBoundingBox().getCenter(), 3);
        bolt.damage *= 0.75F;
        LivingEntity next = bolt.hop < bolt.hopsLeft ? nearestUnstruck(level, target, player, bolt.struck, AbilityRanges.ranged(5.0D)) : null;
        if (next == null) {
            BOLTS.remove(bolt);
            return;
        }
        // The dart leader dances on to the next body now (its seed the hop's number); it lands, and shocks, HOP_GAP ticks later.
        seeded(level, Piece.ELECTRO_HOP, target.getBoundingBox().getCenter(), next.getBoundingBox().getCenter(),
                bolt.over ? 1.5 : 1, null, ++bolt.hop);
        level.playSound(null, target.getX(), target.getY(), target.getZ(), ModSounds.ELECTRO_ZAP.get(), SoundSource.PLAYERS,
                .35F, 1.05F + .05F * bolt.hop);
        bolt.current = next;
        bolt.due = now + HOP_GAP;
    }

    private static void tickHold(Hold hold, long now) {
        ServerPlayer player = hold.player;
        if (!player.isAlive() || player.isRemoved() || !PowerRules.canAct(player)
                || !hold.dimension.equals(player.level().dimension())) {
            HOLDS.remove(player.getUUID());
            endStream(player);
            return;
        }
        long held = now - hold.started;
        if (!hold.streaming) {
            if (held < TAP_TICKS) return;
            hold.streaming = true;
            if (!player.isInWaterOrBubble()) hold.empowered = spendOvercharge(player);
            ArmPosePayload.show(player, ArmPose.ELECTRO_STREAM, STREAM_TICKS + 10);
            sound(player, ModSounds.ELECTRO_ARC.get(), 0.7F, 1.0F);
        }
        if (held > STREAM_TICKS + TAP_TICKS || player.isInWaterOrBubble()) {
            if (player.isInWaterOrBubble()) backfireIfWet(player, hold.level);
            HOLDS.remove(player.getUUID());
            endStream(player);
            return;
        }
        if (now % 4 == 0) {
            if (!com.jayptucker.heroesevolved.energy.OverexertionService.drain(player, 3)) { HOLDS.remove(player.getUUID()); endStream(player); return; }
            if (!com.jayptucker.heroesevolved.energy.OverexertionService.straining(player)) MasteryService.awardEnergySpent(player, 3);
        }
        if (now % 2 == 0) streamPulse(hold, now % 4 == 0);
    }

    /** Live Current: a continuous arc to whatever is under the crosshair. Targets seize up while it holds them. */
    private static void streamPulse(Hold hold, boolean damageTick) {
        ServerPlayer player = hold.player;
        ServerLevel level = player.serverLevel();
        Vec3 hand = handPosition(player), eye = player.getEyePosition(), aim = player.getLookAngle();
        double range = ProjectileRanges.LIVE_CURRENT;
        // The stream is a tether: once on a body it bends after it, and lets go only when the body is well off the aim
        // (ElectroGeometry.TETHER_HOLD), out of reach, or out of sight.
        LivingEntity target = hold.target;
        if (target != null && (!hostile(player, target) || target.distanceTo(player) > range + 2
                || target.getBoundingBox().getCenter().subtract(eye).normalize().dot(aim) < TETHER_HOLD || !player.hasLineOfSight(target))) target = null;
        if (target == null) target = Targeting.livingEntityInRange(player, ProjectileRanges.LIVE_CURRENT, ClipContext.Fluid.NONE, entity -> hostile(player, entity));
        hold.target = target;

        Vec3 end;
        BlockHitResult hit = null;
        if (target != null) end = target.getBoundingBox().getCenter();
        else {
            hit = level.clip(new ClipContext(eye, eye.add(aim.scale(range)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
            end = hit.getLocation();
        }
        // The seed carries the tethered body, so the drawn channel follows it between pulses.
        seeded(level, Piece.ELECTRO_CURRENT, hand, end, hold.empowered ? 1.55 : charge(player) >= CHARGED ? 1.25 : 1, player,
                target != null ? target.getId() : -1);
        if (!damageTick) return;
        if (target != null) {
            shock(player, target, (1.5F + hold.level * .3F) * (hold.empowered ? 1.25F : 1), true);
            // Current locks the muscles: the target seizes and twitches.
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 12, 4, false, false));
            if (target instanceof Mob mob) mob.getNavigation().stop();
            RandomSource random = level.getRandom();
            setVelocity(target, target.getDeltaMovement().multiply(0.2, 1, 0.2)
                    .add((random.nextDouble() - 0.5) * 0.12, 0, (random.nextDouble() - 0.5) * 0.12));
        } else if (hit.getType() == HitResult.Type.BLOCK) {
            // Held on a machine, Live Current is a charger: half a bolt's worth on every pulse, five a second.
            GridDisruption.charge(player, level, hit.getBlockPos(), COMMON.gridLightningCharge.get() / 2);
            if (level.getGameTime() % 10 == 0) {
                energize(level, hit.getBlockPos(), player, 0);
                // Held on metal, the stream pours into everything that touches it, a pulse at a time.
                Conduction.intoBlock(player, level, hit.getBlockPos(), hit.getLocation(),
                        (1.5F + hold.level * .3F) * (hold.empowered ? 1.25F : 1) * 2);
            }
        }
        flashLight(level, end, 3);
        level.playSound(null, end.x, end.y, end.z, ModSounds.ELECTRO_ZAP.get(), SoundSource.PLAYERS,
                0.3F, 0.95F + level.getRandom().nextFloat() * 0.15F);
    }

    // ------------------------------------------------------------------
    // Static Touch (Level 2 passive)
    // ------------------------------------------------------------------

    /**
     * An electrokinetic's touch carries a charge. Each melee hit they can pay for shocks and briefly stuns its target.
     *
     * @return the extra damage to add, or 0 if there was no energy for it
     */
    public static float staticTouch(ServerPlayer player, LivingEntity target, int powerLevel) {
        if (!hostile(player, target) || !PlayerEnergyService.tryConsume(player, STATIC_TOUCH_ENERGY_COST)) return 0.0F;
        MasteryService.awardEnergySpent(player, STATIC_TOUCH_ENERGY_COST);
        ServerLevel level = player.serverLevel();
        drawArc(level, handPosition(player), target.getBoundingBox().getCenter(), level.getRandom());
        show(level, Piece.ELECTRO_PULSE, target.position(), target.position(), .8, null);
        level.playSound(null, target.getX(), target.getY(), target.getZ(),
                ModSounds.ELECTRO_ZAP.get(), SoundSource.PLAYERS, 0.45F, 1.1F);
        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 20, 3));
        addCharge(player, 3);
        float bonus = 3.0F + powerLevel + (charge(player) >= CHARGED ? 2.0F : 0.0F);
        return target.isInWaterRainOrBubble() ? bonus * 1.5F : bonus;
    }

    // ------------------------------------------------------------------
    // Ball Lightning
    // ------------------------------------------------------------------

    /** A crackling sphere that drifts forward, curving toward foes and lashing them, then bursts. */
    public static boolean ballLightning(ServerPlayer player, int powerLevel) {
        if (!canStartCast(player)) return false;
        boolean over = spendOvercharge(player);
        // The orb forms between both cupped palms, in front of the chest.
        Vec3 eye = player.getEyePosition(), palm = player.position().add(0, player.isCrouching() ? 1.02 : 1.22, 0)
                .add(player.getLookAngle().scale(.62));
        // A palm pressed into a wall cannot spawn its orb on the far side.
        Vec3 start = visible(player, eye, palm) ? palm : eye;
        Orb orb = new Orb(player, player.serverLevel(), start,
                player.getLookAngle().normalize().scale(ORB_SPEED), powerLevel, over);
        ORBS.add(orb);
        // The knot forms in the hand cocked behind the hip and rides the sidearm sling (scale 2 and up tells the art so);
        // the orb itself first shows when it leaves the hand, on SLING (tickOrb).
        show(orb.level, Piece.ELECTRO_DRAW, start, start, 2 + (over ? 1.45 : 1.1), player);
        ArmPosePayload.show(player, ArmPose.ELECTRO_CUP, 16);
        sound(player, SoundEvents.BREEZE_SHOOT, 0.8F, 1.8F);
        sound(player, ModSounds.ELECTRO_ZAP.get(), 0.5F, 0.95F);
        backfireIfWet(player, powerLevel);
        MasteryService.markPowerUse(player, ModAbilities.ELECTROKINESIS_ID);
        return true;
    }

    /** Shift + key: every orb you have bursts where it is. */
    public static boolean detonate(ServerPlayer player) {
        boolean any = false;
        for (Iterator<Orb> iterator = ORBS.iterator(); iterator.hasNext(); ) {
            Orb orb = iterator.next();
            if (!orb.ownerId.equals(player.getUUID())) continue;
            burst(player, orb, orb.position);
            iterator.remove();
            any = true;
        }
        return any;
    }

    public static boolean hasOrb(ServerPlayer player) {
        return ORBS.stream().anyMatch(orb -> orb.ownerId.equals(player.getUUID()));
    }

    private static Orb aimedOrb(ServerPlayer player, Vec3 eye, Vec3 aim, double reach) {
        Orb nearest = null;
        double distance = reach;
        for (Orb orb : ORBS) {
            if (!orb.ownerId.equals(player.getUUID()) || orb.level != player.level() || orb.relayAt != 0) continue;
            Vec3 delta = orb.position.subtract(eye);
            double along = delta.dot(aim);
            if (along <= 0 || along > distance || delta.subtract(aim.scale(along)).lengthSqr() > .80 * .80
                    || !visible(player, eye, orb.position)) continue;
            nearest = orb;
            distance = along;
        }
        return nearest;
    }

    /** @return true once the orb has burst */
    private static boolean tickOrb(ServerPlayer owner, Orb orb) {
        ServerLevel level = orb.level;
        if (orb.relayAt != 0) {
            if (level.getGameTime() < orb.relayAt) return false;
            burst(owner, orb, orb.position);
            return true;
        }
        if (orb.homeAt != 0) {
            // Flying home (the drawing carries it): the Charge it was made of comes back into the hand.
            if (level.getGameTime() < orb.homeAt) return false;
            addCharge(owner, ORB_HOME_CHARGE);
            sound(owner, ModSounds.ELECTRO_ARC.get(), .5F, 1.3F);
            return true;
        }
        if (orb.ageTicks < SLING) {
            // Still in the slinging hand: it goes where the hand goes, and leaves along the look of the moment it is through.
            orb.ageTicks++;
            orb.position = handPosition(owner);
            if (orb.ageTicks == SLING) {
                orb.velocity = owner.getLookAngle().normalize().scale(ORB_SPEED);
                show(level, Piece.ELECTRO_ORB, orb.position, orb.position.add(orb.velocity), orb.empowered ? .68 : .47, null);
            }
            return false;
        }
        orb.ageTicks++;
        // It curves gently toward the nearest foe ahead of it.
        Vec3 heading = orb.velocity.normalize();
        LivingEntity prey = level.getEntitiesOfClass(LivingEntity.class, new AABB(orb.position, orb.position).inflate(6.0D),
                        entity -> hostile(owner, entity) && Targeting.reachSqr(entity, orb.position) <= 36
                                && entity.getBoundingBox().getCenter().subtract(orb.position).normalize().dot(heading) > .3
                                && visible(owner, orb.position, entity.getBoundingBox().getCenter()))
                .stream().min(Comparator.comparingDouble(entity -> entity.distanceToSqr(orb.position))).orElse(null);
        if (prey != null) {
            Vec3 toward = prey.getBoundingBox().getCenter().subtract(orb.position).normalize();
            orb.velocity = heading.scale(0.85D).add(toward.scale(0.15D)).normalize().scale(orb.velocity.length());
        }
        double step = Math.min(orb.velocity.length(), ProjectileRanges.BALL_LIGHTNING - orb.travelled);
        Vec3 next = orb.position.add(orb.velocity.normalize().scale(step));
        if (!level.hasChunkAt(BlockPos.containing(next)) || !level.getWorldBorder().isWithinBounds(BlockPos.containing(next))) return true;

        BlockHitResult blockHit = level.clip(new ClipContext(orb.position, next,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, owner));
        Vec3 end = blockHit.getLocation();
        var touched = Targeting.firstLivingHit(owner, orb.position, end, .3,
                entity -> hostile(owner, entity) && visible(owner, orb.position, entity.getBoundingBox().getCenter()));
        orb.travelled += step;
        boolean spent = orb.travelled >= ProjectileRanges.BALL_LIGHTNING - 1e-7 || orb.ageTicks >= ORB_LIFETIME_TICKS;
        if (spent && !orb.lashed && blockHit.getType() == HitResult.Type.MISS && touched == null) {
            // Nothing to burst on: it turns and flies back to the hand that threw it.
            orb.homeAt = level.getGameTime() + ORB_HOME;
            show(level, Piece.ELECTRO_RETURN, orb.position, chest(owner.position()), orb.empowered ? .68 : .47, owner);
            sound(owner, ModSounds.ELECTRO_ZAP.get(), .4F, 1.25F);
            return false;
        }
        if (blockHit.getType() != HitResult.Type.MISS || touched != null || spent) {
            Vec3 impact = touched != null ? touched.getLocation() : blockHit.getType() != HitResult.Type.MISS
                    ? blockHit.getLocation().subtract(orb.velocity.normalize().scale(.035)) : next;
            burst(owner, orb, impact);
            return true;
        }

        orb.position = next;
        if (orb.ageTicks % 2 == 0)
            show(level, Piece.ELECTRO_ORB, next, next.add(orb.velocity), orb.empowered ? .68 : .47, null);
        if (orb.ageTicks % 4 == 0) {
            List<LivingEntity> nearest = level.getEntitiesOfClass(LivingEntity.class, new AABB(next, next).inflate(4.0D),
                            entity -> hostile(owner, entity) && Targeting.reachSqr(entity, next) <= 16
                                    && visible(owner, next, entity.getBoundingBox().getCenter()))
                    .stream().sorted(Comparator.comparingDouble(entity -> entity.distanceToSqr(next)))
                    .limit(orb.empowered ? 2 : 1).toList();
            for (LivingEntity entity : nearest) {
                drawArc(level, next, entity.getBoundingBox().getCenter(), level.getRandom());
                shock(owner, entity, 3.0F + orb.powerLevel);
                orb.lashed = true;
            }
            if (!nearest.isEmpty()) flashLight(level, next, 2);
        }
        if (orb.ageTicks % 10 == 0)
            level.playSound(null, next.x, next.y, next.z, ModSounds.ELECTRO_ZAP.get(), SoundSource.PLAYERS, 0.3F, 1.1F);
        return false;
    }

    private static void burst(ServerPlayer owner, Orb orb, Vec3 at) {
        ServerLevel level = orb.level;
        boolean empowered = orb.empowered || orb.relayAt != 0;
        double radius = empowered ? 4.5 : 3;
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(radius),
                entity -> hostile(owner, entity) && at.distanceToSqr(entity.getBoundingBox().getCenter()) <= radius * radius
                        && visible(owner, at, entity.getBoundingBox().getCenter()))) {
            drawArc(level, at, entity.getBoundingBox().getCenter(), level.getRandom());
            shock(owner, entity, 5.0F + orb.powerLevel + (empowered ? 3.0F : 0.0F));
        }
        // The burst lashes into any machine it pops beside, too.
        for (BlockPos machine : GridDisruption.chargeArea(owner, level, BlockPos.containing(at), (int) Math.ceil(radius),
                COMMON.gridLightningCharge.get() * 2, 4))
            drawArc(level, at, Vec3.atCenterOf(machine), level.getRandom());
        // Popping against metal, it pours into the metal too.
        Conduction.intoBlock(owner, level, BlockPos.containing(at), at, 5.0F + orb.powerLevel + (empowered ? 3.0F : 0.0F));
        show(level, Piece.ELECTRO_PULSE, at, at, radius, null);
        flashLight(level, at, 4);
        level.playSound(null, at.x, at.y, at.z, ModSounds.ELECTRO_BOLT.get(), SoundSource.PLAYERS, 0.9F, 1.0F);
        if (empowered) level.playSound(null, at.x, at.y, at.z, ModSounds.ELECTRO_THUNDER.get(), SoundSource.PLAYERS, 0.7F, 1.12F);
    }

    private static final class Orb {
        private final UUID ownerId;
        private final ServerPlayer owner;
        private final ServerLevel level;
        private final int powerLevel;
        private final boolean empowered;
        private Vec3 velocity;
        private Vec3 position;
        private int ageTicks;
        private double travelled;
        private long relayAt;
        /** Whether it ever lashed a body; one that never did flies home instead of bursting on nothing. */
        private boolean lashed;
        /** The tick it reaches the hand again, once it has given up (0 while it hunts). */
        private long homeAt;

        private Orb(ServerPlayer owner, ServerLevel level, Vec3 position, Vec3 velocity, int powerLevel, boolean empowered) {
            this.owner = owner;
            this.ownerId = owner.getUUID();
            this.level = level;
            this.position = position;
            this.velocity = velocity;
            this.powerLevel = powerLevel;
            this.empowered = empowered;
        }
    }

    // ------------------------------------------------------------------
    // Thunderstrike
    // ------------------------------------------------------------------

    /**
     * Marks the spot the electrokinetic points at; lightning strikes it {@value #STRIKE_DELAY} ticks later. It behaves
     * like real lightning for whatever it hits (creepers charge, pigs turn) but never sets the land alight.
     * Overcharged, two more strikes follow nearby. Striking water electrifies everyone in it.
     */
    public static boolean thunderstrike(ServerPlayer player, int powerLevel) {
        if (!canStartCast(player)) return false;
        ServerLevel level = player.serverLevel();
        Vec3 eye = player.getEyePosition();
        BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(player.getLookAngle().scale(AbilityRanges.ranged(48.0D))),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, player));
        if (hit.getType() != HitResult.Type.BLOCK) {
            player.displayClientMessage(Component.literal("There is nothing there to strike."), true);
            return false;
        }
        boolean over = spendOvercharge(player);
        Vec3 impact = hit.getLocation();
        long now = level.getGameTime();
        STRIKES.add(new Strike(player.getUUID(), level, impact, now + STRIKE_DELAY, powerLevel));
        show(level, Piece.ELECTRO_WARN, impact, impact, STRIKE_RADIUS, null);
        if (over) {
            RandomSource random = level.getRandom();
            for (int i = 1; i <= 2; i++) {
                double angle = random.nextDouble() * Math.PI * 2, distance = 2.5 + random.nextDouble() * 2;
                Vec3 at = ground(level, impact.add(Math.cos(angle) * distance, 0, Math.sin(angle) * distance));
                STRIKES.add(new Strike(player.getUUID(), level, at, now + STRIKE_DELAY + i * 6, powerLevel));
                show(level, Piece.ELECTRO_WARN, at, at, STRIKE_RADIUS, null, i * 6);
            }
        }
        level.playSound(null, impact.x, impact.y, impact.z, ModSounds.ELECTRO_POWER_UP.get(), SoundSource.PLAYERS, 1.0F, 1.1F);
        ArmPosePayload.show(player, ArmPose.ELECTRO_CALL, STRIKE_DELAY + 6);
        MasteryService.markPowerUse(player, ModAbilities.ELECTROKINESIS_ID);
        return true;
    }

    /** Whether one of this player's Chain Lightnings is still in flight (its hit or a hop not yet landed). */
    public static boolean boltInFlight(ServerPlayer player) {
        return BOLTS.stream().anyMatch(bolt -> bolt.player == player);
    }

    public static int pendingStrikes(ServerPlayer player) {
        return (int) STRIKES.stream().filter(strike -> strike.owner.equals(player.getUUID())).count();
    }

    private static void land(Strike strike, ServerPlayer owner) {
        ServerLevel level = strike.level;
        Vec3 impact = strike.at;
        Vec3 contact = impact.add(0, .08, 0);
        LightningBolt bolt = reactionBolt(level, impact, owner);
        skyBolt(owner, impact, 28, 1, 0);
        thunder(level, impact, 1.0F);
        float damage = 4.0F + strike.powerLevel * 2.0F;
        Set<UUID> hit = new HashSet<>();
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, new AABB(impact, impact).inflate(STRIKE_RADIUS),
                entity -> entity != owner && entity.isAlive() && Targeting.reachSqr(entity, impact) <= STRIKE_RADIUS * STRIKE_RADIUS
                        && visible(owner, contact, entity.getBoundingBox().getCenter()))) {
            if (!hostile(owner, entity)) continue;
            // Vanilla's lightning reactions: charged creepers, witches, zombified piglins and the rest.
            if (bolt != null) entity.thunderHit(level, bolt);
            shock(owner, entity, damage);
            hit.add(entity.getUUID());
            setVelocity(entity, entity.getDeltaMovement().add(0, 0.35, 0));
        }
        // Landing on water, the strike runs on through all of it (Conduction.intoBlock, below), out to 24 blocks.
        // A real strike is a lot of current: ten bolts' worth into whatever it lands on.
        energize(level, BlockPos.containing(impact.subtract(0, 0.1, 0)), owner, COMMON.gridLightningCharge.get() * 10);
        // Landing on metal (a rail, an iron floor, a cage) or water, the strike runs on through all of it.
        Conduction.intoBlock(owner, level, BlockPos.containing(impact.subtract(0, 0.1, 0)), impact, damage);
        flashLight(level, impact.add(0, 1, 0), 5);
        CameraShakePayload.sendAround(level, impact, 24.0D, 1.4F, 10);
        ScreenTintPayload.sendAround(level, impact, 24.0D, 0x40FFFFFF, 5, ScreenTintPayload.Style.FLASH);
    }

    // ------------------------------------------------------------------
    // Ride the Lightning
    // ------------------------------------------------------------------

    /** The electrokinetic becomes a streak of current and reappears down the line, leaving a live scar on the ground. */
    public static boolean rideTheLightning(ServerPlayer player, int powerLevel) {
        if (player.isPassenger() || !canStartCast(player)) return false;
        ServerLevel level = player.serverLevel();
        boolean over = charge(player) >= MAX_CHARGE;
        Vec3 direction = Vec3.directionFromRotation(0, player.getYRot());
        double maximumDistance = AbilityRanges.ranged(10 + powerLevel) * (over ? 1.6 : 1);
        Vec3 start = player.position();
        // The bolt runs along the ground. Ridden mid-jump, it starts from the ground under you.
        Vec3 grounded = settle(player, start);
        if (grounded == null) return false;
        Vec3 end = start;
        List<Vec3> route = new ArrayList<>();
        route.add(start);
        if (grounded.distanceToSqr(start) > 1e-6) {
            appendPoint(route, grounded);
            end = grounded;
        }
        Vec3 step = direction.scale(.5);
        for (double distance = .5; distance <= maximumDistance; distance += .5) {
            Vec3 next = end.add(step);
            if (!clearLeg(player, end, next)) {
                Vec3 ledge = null;
                for (double rise : new double[]{.6, 1.05}) {
                    Vec3 lifted = end.add(0, rise, 0);
                    if (clearLeg(player, end, lifted) && clearLeg(player, lifted, lifted.add(step))) {
                        ledge = lifted;
                        break;
                    }
                }
                if (ledge == null) break;
                appendPoint(route, ledge);
                next = ledge.add(step);
            }
            // Down slopes and off steps with the ground; at the edge of a deeper drop, the ride ends.
            Vec3 landed = settle(player, next);
            if (landed == null) break;
            appendPoint(route, next);
            appendPoint(route, landed);
            end = landed;
        }
        if (end.distanceToSqr(start) < 1) return false;
        if (over) spendOvercharge(player);

        float damage = 4.0F + powerLevel;
        Set<UUID> struck = new HashSet<>();
        AABB bounds = bounds(route);
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, bounds.inflate(RIDE_RADIUS, 1.5, RIDE_RADIUS),
                entity -> hostile(player, entity) && touchesRoute(player, entity, route, RIDE_RADIUS))) {
            shock(player, entity, damage);
            struck.add(entity.getUUID());
        }
        // Each segment is one piece (its seed the segment); the first is bound to the rider, and
        // client/effects/ElectricalAfterimages leaves her charged facade standing where she left.
        for (int i = 1; i < route.size(); i++)
            seeded(level, Piece.ELECTRO_RIDE, route.get(i - 1), route.get(i), over ? 1.34 : 1, i == 1 ? player : null, i);
        List<Vec3> scar = new ArrayList<>();
        scar.add(ground(level, start, .04, 4));
        for (int i = 1; i < route.size(); i++) {
            Vec3 from = route.get(i - 1), to = route.get(i);
            int samples = Math.max(1, (int) Math.ceil(from.distanceTo(to) / .75));
            for (int sample = 1; sample <= samples; sample++)
                appendPoint(scar, ground(level, from.lerp(to, sample / (double) samples), .04, 4));
        }
        for (int i = 1; i < scar.size(); i++)
            show(level, Piece.ELECTRO_SCAR, scar.get(i - 1), scar.get(i), over ? 1.35 : 1, null);
        sound(player, SoundEvents.TRIDENT_RIPTIDE_1.value(), 0.7F, 1.6F);
        ArmPosePayload.show(player, ArmPose.ELECTRO_RIDE, 12);
        player.teleportTo(end.x, end.y, end.z);
        player.resetFallDistance();
        level.playSound(null, end.x, end.y, end.z, ModSounds.ELECTRO_BOLT.get(), SoundSource.PLAYERS, 0.7F, 1.1F);
        ScreenTintPayload.send(player, 0x40AACCFF, 6, ScreenTintPayload.Style.FLASH);
        flashLight(level, end.add(0, 1, 0), 4);
        SCARS.add(new Scar(player.getUUID(), level, scar, bounds(scar), level.getGameTime() + SCAR_TICKS, powerLevel, struck));
        MasteryService.markPowerUse(player, ModAbilities.ELECTROKINESIS_ID);
        return true;
    }

    private static void tickScar(Scar scar, ServerPlayer owner, long now) {
        if (now % 2 != 0) return;
        for (LivingEntity entity : scar.level.getEntitiesOfClass(LivingEntity.class, scar.bounds.inflate(SCAR_RADIUS, 1.5, SCAR_RADIUS),
                entity -> hostile(owner, entity) && !scar.struck.contains(entity.getUUID())
                        && touchesRoute(owner, entity, scar.path, SCAR_RADIUS))) {
            scar.struck.add(entity.getUUID());
            show(scar.level, Piece.ELECTRO_PULSE, entity.position(), entity.position(), 1, null);
            shock(owner, entity, 2.0F + scar.powerLevel);
            entity.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 1));
        }
    }

    /**
     * The ground under {@code point} within {@link ElectroGeometry#RIDE_DROP}, to a hundredth of a block, or null over a
     * deeper drop (or water too deep to stand in).
     */
    private static Vec3 settle(ServerPlayer player, Vec3 point) {
        Vec3 fell = SpeedService.sweptFrom(player, point, new Vec3(0, -ElectroGeometry.RIDE_DROP, 0),
                p -> EntityCarryService.canTravelTo(player, p), true);
        if (fell.y <= point.y - ElectroGeometry.RIDE_DROP + 1e-6) return null;
        // The sweep moves in quarter blocks: close the last gap to the floor.
        double low = fell.y - .25, high = fell.y;
        for (int i = 0; i < 6; i++) {
            double middle = (low + high) / 2;
            if (SpeedService.safe(player, new Vec3(fell.x, middle, fell.z))) high = middle;
            else low = middle;
        }
        return new Vec3(fell.x, high, fell.z);
    }

    private static boolean clearLeg(ServerPlayer player, Vec3 from, Vec3 to) {
        return SpeedService.sweptFrom(player, from, to.subtract(from), point -> EntityCarryService.canTravelTo(player, point), true)
                .distanceToSqr(to) < 1e-6;
    }

    /** Only turns and changes of height need a waypoint on the wire. */
    private static void appendPoint(List<Vec3> route, Vec3 next) {
        int size = route.size();
        Vec3 last = route.getLast();
        if (next.distanceToSqr(last) < 1e-6) return;
        if (size > 1 && last.subtract(route.get(size - 2)).normalize().dot(next.subtract(last).normalize()) > .9999)
            route.set(size - 1, next);
        else route.add(next);
    }

    private static AABB bounds(List<Vec3> path) {
        AABB box = new AABB(path.getFirst(), path.getFirst());
        for (Vec3 point : path) box = box.minmax(new AABB(point, point));
        return box;
    }

    private static boolean touchesRoute(ServerPlayer owner, LivingEntity target, List<Vec3> path, double radius) {
        Vec3 feet = target.position();
        for (int i = 1; i < path.size(); i++) {
            Vec3 start = path.get(i - 1), delta = path.get(i).subtract(start);
            double fraction = Math.clamp(feet.subtract(start).dot(delta) / Math.max(1e-6, delta.lengthSqr()), 0, 1);
            Vec3 point = start.add(delta.scale(fraction));
            if (feet.subtract(point).horizontalDistanceSqr() <= radius * radius && Math.abs(feet.y - point.y) <= 1.25
                    && visible(owner, point.add(0, .55, 0), target.getBoundingBox().getCenter())) return true;
        }
        return false;
    }

    // ------------------------------------------------------------------
    // Storm Surge
    // ------------------------------------------------------------------

    public static boolean isSurging(ServerPlayer player) {
        return SURGES.containsKey(player.getUUID());
    }

    /** Gathers the storm for a moment and a half, lifting the electrokinetic off their feet. Shift cancels. */
    public static boolean startSurge(ServerPlayer player, int powerLevel) {
        if (!canStartCast(player)) return false;
        ServerLevel level = player.serverLevel();
        double radius = surgeRadius(player);
        SURGES.put(player.getUUID(), new Surge(player, powerLevel, level.getGameTime() + SURGE_TICKS, level.dimension(), radius));
        Vec3 floor = ground(level, player.position(), .04, 4);
        show(level, Piece.ELECTRO_FIELD, floor, floor, radius, player);
        show(level, Piece.ELECTRO_COIL, player.position(), player.position(), .15, player);
        ArmPosePayload.show(player, ArmPose.ELECTRO_COIL, SURGE_TICKS + 2);
        player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, SURGE_TICKS + 30, 0, false, false));
        setVelocity(player, player.getDeltaMovement().add(0, 0.42, 0));
        sound(player, ModSounds.ELECTRO_POWER_UP.get(), 1.0F, 1.0F);
        ScreenTintPayload.send(player, ELECTRIC_TINT, SURGE_TICKS, ScreenTintPayload.Style.VIGNETTE);
        return true;
    }

    public static boolean cancelSurge(ServerPlayer player) {
        if (SURGES.remove(player.getUUID()) == null) return false;
        ArmPosePayload.clear(player);
        player.removeEffect(MobEffects.SLOW_FALLING);
        sound(player, ModSounds.ELECTRO_POWER_DOWN.get(), 0.8F, 1.0F);
        return true;
    }

    /**
     * Everything the electrokinetic has, released at once: every Charge point adds to it. A storm overhead
     * nearly doubles its reach. Creepers caught in it become charged.
     */
    public static void stormSurge(ServerPlayer player, int powerLevel) {
        stormSurge(player, powerLevel, surgeRadius(player));
    }

    private static double surgeRadius(ServerPlayer player) {
        return stormEnergyBonus(player) > 0 ? 16 : 10;
    }

    private static void stormSurge(ServerPlayer player, int powerLevel, double radius) {
        ServerLevel level = player.serverLevel();
        float damage = 8.0F + powerLevel + drainCharge(player) / 10.0F;
        Vec3 center = chest(player.position());
        RandomSource random = level.getRandom();

        List<LivingEntity> targets = level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(radius),
                        entity -> hostile(player, entity) && Targeting.reachSqr(entity, player) <= radius * radius
                                && visible(player, center, entity.getBoundingBox().getCenter()))
                .stream().sorted(Comparator.comparingDouble(player::distanceToSqr)).limit(24).toList();
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
        for (LivingEntity target : targets) {
            show(level, Piece.ELECTRO_ARC, center, target.getBoundingBox().getCenter(), 1.4, null);
            if (target instanceof Creeper creeper && bolt != null) creeper.thunderHit(level, bolt);
            shock(player, target, damage);
            Vec3 away = target.position().subtract(player.position()).multiply(1.0D, 0.0D, 1.0D);
            if (away.lengthSqr() > 0.01D) setVelocity(target, away.normalize().scale(1.2D).add(0.0D, 0.45D, 0.0D));
        }
        // A crown of strikes around them.
        int strikes = radius > 10 ? 6 : 3;
        double rotation = random.nextDouble() * Math.PI * 2;
        for (int strike = 0; strike < strikes; strike++) {
            double angle = rotation + strike * Math.PI * 2 / strikes;
            double distance = 3.0D + random.nextDouble() * (radius - 3.0D);
            Vec3 at = ground(level, player.position().add(Math.cos(angle) * distance, 0.0D, Math.sin(angle) * distance));
            skyBolt(player, at, 24, .8, strike * 2);
        }
        Vec3 floor = ground(level, player.position(), .04, 6);
        show(level, Piece.ELECTRO_PULSE, floor, floor, radius, null);
        // A power surge in the literal sense: every machine in reach takes five bolts' worth, and an arc shows it.
        for (BlockPos machine : GridDisruption.chargeArea(player, level, player.blockPosition(), (int) radius,
                COMMON.gridLightningCharge.get() * 5, 16))
            show(level, Piece.ELECTRO_ARC, center, Vec3.atCenterOf(machine), 1.2, null);
        flashLight(level, center, 6);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.ELECTRO_THUNDER.get(), SoundSource.PLAYERS, 2.0F, 1.0F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.ELECTRO_BOLT.get(), SoundSource.PLAYERS, 1.6F, 1.0F);
        CameraShakePayload.sendAround(level, center, radius * 2.0D, 2.0F, 16);
        ScreenTintPayload.sendAround(level, center, radius * 1.5D, 0x49BBD6FF, 7, ScreenTintPayload.Style.FLASH);
        if (player.isInWaterOrBubble()) {
            // Discharging this much power in water is nearly suicidal.
            player.hurt(backfire(player), 8.0F);
            player.displayClientMessage(Component.literal("The water drives the surge straight back into you!")
                    .withStyle(ChatFormatting.RED), true);
        }
        MasteryService.markPowerUse(player, ModAbilities.ELECTROKINESIS_ID);
    }

    private static void tickSurge(Surge surge, long now) {
        ServerPlayer player = surge.player;
        if (!player.isAlive() || player.isRemoved() || !PowerRules.canAct(player) || !surge.dimension.equals(player.level().dimension())) {
            cancelSurge(player);
            return;
        }
        long remaining = surge.releaseAt - now;
        if (remaining <= 0) {
            SURGES.remove(player.getUUID());
            ArmPosePayload.show(player, ArmPose.ELECTRO_RELEASE, 12);
            stormSurge(player, surge.level, surge.radius);
            return;
        }
        if (remaining % 4 == 0) show(player.serverLevel(), Piece.ELECTRO_COIL, player.position(), player.position(),
                1 - remaining / (double) SURGE_TICKS, player);
        if (remaining % 8 == 0) sound(player, ModSounds.ELECTRO_ARC.get(), 0.6F, 0.95F + (SURGE_TICKS - remaining) / 120F);
        addCharge(player, 1);
    }

    // ------------------------------------------------------------------
    // Passives and overexertion
    // ------------------------------------------------------------------

    /**
     * Lightning cannot hurt an electrokinetic; it recharges them and fills their charge.
     *
     * @return true when the lightning damage should be cancelled
     */
    public static boolean absorbLightning(ServerPlayer player) {
        PlayerEnergyService.restore(player, 30);
        // Filling the Charge flares the field the body wears (client/ElectroChargeField sees the jump).
        fillCharge(player);
        player.displayClientMessage(Component.literal("You drink in the lightning.").withStyle(ChatFormatting.AQUA), true);
        ScreenTintPayload.send(player, ELECTRIC_TINT, 30, ScreenTintPayload.Style.VIGNETTE);
        return true;
    }

    /** Thunderstorms charge an electrokinetic faster: bonus energy per second. */
    public static int stormEnergyBonus(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        return level.isThundering() && level.isRainingAt(player.blockPosition()) ? 2 : 0;
    }

    /** Overexertion: the electrokinetic loses control and the current lashes out at everyone. */
    public static void uncontrolledDischarge(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        Vec3 center = player.position().add(0.0D, 1.0D, 0.0D);
        drainCharge(player);
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(5.0D),
                entity -> hostile(player, entity) && Targeting.reachSqr(entity, player) <= 25
                        && visible(player, center, entity.getBoundingBox().getCenter()))) {
            drawArc(level, center, entity.getBoundingBox().getCenter(), level.getRandom());
            entity.hurt(backfire(player), 3.0F);
        }
        show(level, Piece.ELECTRO_PULSE, player.position(), player.position(), 5, null);
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 200, 1));
        player.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 200, 1));
        level.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.ELECTRO_POWER_DOWN.get(), SoundSource.PLAYERS, 1.0F, 0.88F);
        player.sendSystemMessage(Component.literal("You lose control of the current!").withStyle(ChatFormatting.RED));
    }

    /** Faint static around an electrokinetic while a storm is feeding them. */
    public static void ambientCrackle(ServerPlayer player, long gameTime) {
        if (gameTime % 10 == 0 && stormEnergyBonus(player) > 0) {
            player.serverLevel().sendParticles(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK,
                    player.getX(), player.getY() + 1.0D, player.getZ(), 3, 0.35D, 0.6D, 0.35D, 0.15D);
        }
    }

    // ------------------------------------------------------------------
    // Tick and lifecycle
    // ------------------------------------------------------------------

    public static void tick(MinecraftServer server) {
        long now = server.overworld().getGameTime();
        syncCharges();
        for (Hold hold : List.copyOf(HOLDS.values())) tickHold(hold, hold.player.serverLevel().getGameTime());
        for (Bolt bolt : List.copyOf(BOLTS)) tickBolt(bolt, bolt.level.getGameTime());
        for (Surge surge : List.copyOf(SURGES.values())) tickSurge(surge, surge.player.serverLevel().getGameTime());

        // Walked over a copy: an orb's hit can end its owner, and forgetting them removes their orbs from the live list.
        for (Orb orb : List.copyOf(ORBS)) {
            ServerPlayer owner = orb.owner;
            if (owner.isRemoved() || !owner.isAlive() || owner.level() != orb.level || !PowerRules.canAct(owner)
                    || tickOrb(owner, orb)) ORBS.remove(orb);
        }
        for (Strike strike : List.copyOf(STRIKES)) {
            if (strike.level.getGameTime() < strike.due) continue;
            STRIKES.remove(strike);
            ServerPlayer owner = server.getPlayerList().getPlayer(strike.owner);
            if (owner != null && owner.isAlive() && owner.level() == strike.level && strike.level.hasChunkAt(BlockPos.containing(strike.at))) land(strike, owner);
        }
        for (Scar scar : List.copyOf(SCARS)) {
            ServerPlayer owner = server.getPlayerList().getPlayer(scar.owner);
            long time = scar.level.getGameTime();
            if (owner == null || !owner.isAlive() || owner.level() != scar.level || time >= scar.until) { SCARS.remove(scar); continue; }
            tickScar(scar, owner, time);
        }
        // Spent flashes are taken off the books first and put out after: putting one out updates its neighbours, and a
        // flash lit from inside that walk changed these maps under it (ConcurrentModificationException, November 2026).
        List<Map.Entry<ServerLevel, BlockPos>> spent = new ArrayList<>();
        for (var entry : LIGHTS.entrySet()) {
            ServerLevel level = entry.getKey();
            entry.getValue().entrySet().removeIf(light -> {
                if (level.getGameTime() < light.getValue()) return false;
                spent.add(Map.entry(level, light.getKey()));
                return true;
            });
        }
        LIGHTS.values().removeIf(Map::isEmpty);
        for (var light : spent) {
            ServerLevel level = light.getKey();
            if (level.isLoaded(light.getValue()) && level.getBlockState(light.getValue()).is(Blocks.LIGHT))
                level.setBlock(light.getValue(), Blocks.AIR.defaultBlockState(), 3);
        }
    }

    /** Ends everything this player has running (logout, death, a new dimension, losing the power). */
    public static void forget(ServerPlayer player) {
        UUID id = player.getUUID();
        if (HOLDS.remove(id) != null) ArmPosePayload.clear(player);
        cancelSurge(player);
        BlackoutService.forget(player);
        ChargeBoost.forget(player);
        JOLTED.remove(id);
        ORBS.removeIf(orb -> orb.ownerId.equals(id));
        BOLTS.removeIf(bolt -> bolt.player == player);
        // Shocks still crawling through metal or water in their name land nothing once they've gone.
        Conduction.forget(player);
        STRIKES.removeIf(strike -> strike.owner.equals(id));
        SCARS.removeIf(scar -> scar.owner.equals(id));
        // Watchers drop the field, and the owner's meter empties.
        if (CHARGE.remove(id) != null) sendCharge(player, -1, 0);
        ElectroMachines.forget(player);
        // The tree actives of December 2026: a waiting charge, a closed breaker, a jet in the air.
        OppositesAttract.forget(player);
        CircuitBreaker.forget(player);
        BlueJet.forget(player);
    }

    /** Server stopping: put out every lightning flash and drop all state. */
    public static void clear() {
        Map<ServerLevel, Map<BlockPos, Long>> lit = new HashMap<>(LIGHTS);
        LIGHTS.clear();
        lit.forEach((level, lights) -> List.copyOf(lights.keySet()).forEach(pos -> {
            if (level.isLoaded(pos) && level.getBlockState(pos).is(Blocks.LIGHT)) level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        }));
        CHARGE.clear(); HOLDS.clear(); ORBS.clear(); BOLTS.clear(); STRIKES.clear(); SURGES.clear(); SCARS.clear();
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    public static boolean hostile(ServerPlayer player, LivingEntity target) {
        return FlightSkillService.hostile(player, target);
    }

    static boolean visible(ServerPlayer player, Vec3 from, Vec3 to) {
        return player.serverLevel().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS;
    }

    public static void shock(ServerPlayer player, LivingEntity target, float damage) {
        shock(player, target, damage, false);
    }

    /** One electrokinetic hit. Wet targets take half again as much. Streams ignore the usual hit cooldown. */
    private static void shock(ServerPlayer player, LivingEntity target, float damage, boolean continuous) {
        if (!target.isAlive()) return;
        com.jayptucker.heroesevolved.expansion.PowerReactions.electric(player, target);
        // Water carries current: anyone wet, or soaked by a hydrokinetic, takes half again as much.
        float amount = target.isInWaterRainOrBubble() || com.jayptucker.heroesevolved.hydro.HydroService.soaked(target) ? damage * 1.5F : damage;
        // Power damage uses the player-attack type for aggro and kill credit; the depth counter
        // stops Static Touch from treating it as a punch.
        powerDamageDepth++;
        try {
            if (continuous) target.invulnerableTime = 0;
            target.hurt(player.damageSources().playerAttack(player), amount);
        } finally {
            powerDamageDepth--;
        }
        // Dead Trigger: the current fries the gun in their hand.
        ElectroMachines.jolted(player, target);
        // Standing on or touching metal, they pass it on: it surges through the metal to everyone else touching it.
        Conduction.fromHit(player, target, amount, continuous);
        addCharge(player, continuous ? 2 : 3);
        if (target.level() instanceof ServerLevel level) {
            // Every hit answers (AGENTS.md, "Matter Assembly is the bar"): a flash where the current met the body, a
            // jagged star on that side of it and chips thrown off, riding on the body it struck.
            Vec3 centre = target.getBoundingBox().getCenter(), toward = player.getEyePosition().subtract(centre);
            toward = toward.lengthSqr() < 1e-4 ? new Vec3(0, 1, 0) : toward.normalize();
            seeded(level, Piece.ELECTRO_CONTACT, centre, centre.add(toward), Math.max(.4, target.getBbWidth()) * (continuous ? .6 : 1),
                    target, (int) (level.getGameTime() % 997));
        }
    }

    /**
     * Your own current coming back through water. Not lightning damage: lightning feeds an
     * electrokinetic, and this must not.
     */
    private static net.minecraft.world.damagesource.DamageSource backfire(ServerPlayer player) {
        return player.damageSources().magic();
    }

    private static void backfireIfWet(ServerPlayer player, int powerLevel) {
        if (player.isInWaterOrBubble()) jolt(player, 1.0F + powerLevel);
    }

    /** When each electrokinetic last took their own current back through water (game time). */
    private static final Map<UUID, Long> JOLTED = new HashMap<>();

    /**
     * The one way an electrokinetic's own current comes back into them through water (Trello #272): casting while wet, or
     * standing in the water their current runs through. At most once every {@link ElectroGeometry#JOLT_GAP} ticks however
     * many ways it comes, so a cast in a pond doesn't hurt twice. Returns whether it landed.
     */
    public static boolean jolt(ServerPlayer player, float damage) {
        long now = player.serverLevel().getGameTime();
        Long last = JOLTED.get(player.getUUID());
        if (damage <= 0 || last != null && now - last < ElectroGeometry.JOLT_GAP && now >= last) return false;
        JOLTED.put(player.getUUID(), now);
        player.hurt(backfire(player), damage);
        player.displayClientMessage(Component.translatable("electro.heroesevolved.jolt").withStyle(ChatFormatting.RED), true);
        return true;
    }

    /**
     * Current reaching a machine works it, the way a real strike would: a lightning rod gives off a
     * redstone pulse and copper bulbs toggle, and anything that stores Forge Energy (a Mekanism cube, a
     * Thermal cell, any FE machine) is charged by {@code fe}, and Eclipse armour beside it tops up (a strike more than a
     * bolt). Nothing is broken or placed.
     */
    private static void energize(ServerLevel level, BlockPos pos, ServerPlayer owner, int fe) {
        // Eclipse armour worn by the caster or a friend (or on a stand) beside it drinks the current too, up to half.
        int base = COMMON.gridLightningCharge.get();
        com.jayptucker.heroesevolved.helix.EclipseArmour.lightning(level, Vec3.atCenterOf(pos).add(0, 0.5, 0), owner,
                fe <= 0 ? com.jayptucker.heroesevolved.helix.EclipseArmour.PULSE : fe > base * 2
                        ? com.jayptucker.heroesevolved.helix.EclipseArmour.STRIKE : com.jayptucker.heroesevolved.helix.EclipseArmour.BOLT);
        for (BlockPos near : new BlockPos[] {pos, pos.above(), pos.below()}) {
            if (GridDisruption.charge(owner, level, near, fe) > 0) return;
        }
        for (BlockPos near : new BlockPos[] {pos, pos.above(), pos.below()}) {
            BlockState state = level.getBlockState(near);
            // A rod's pulse or a bulb's toggle changes the block: only where the caster may (as Conduction.surge asks).
            if ((state.getBlock() instanceof LightningRodBlock || state.getBlock() instanceof CopperBulbBlock) && owner != null
                    && !com.jayptucker.heroesevolved.effects.WorldMutationPolicy.mayAffect(owner, level, near)) continue;
            if (state.getBlock() instanceof LightningRodBlock rod) {
                rod.onLightningStrike(state, level, near);
                return;
            }
            if (state.getBlock() instanceof CopperBulbBlock) {
                level.setBlock(near, state.cycle(CopperBulbBlock.LIT), 3);
                level.playSound(null, near, state.getValue(CopperBulbBlock.LIT) ? SoundEvents.COPPER_BULB_TURN_OFF : SoundEvents.COPPER_BULB_TURN_ON,
                        SoundSource.BLOCKS, 1.0F, 1.0F);
                return;
            }
        }
    }

    /**
     * A real flash: an invisible light block for a few ticks where the lightning is, so a strike lights
     * up a dark cave or the bunker. Only ever placed in empty air, and always removed again.
     */
    static void flashLight(ServerLevel level, Vec3 at, int ticks) {
        BlockPos pos = BlockPos.containing(at);
        if (!level.isLoaded(pos) || level.isOutsideBuildHeight(pos)) return;
        Map<BlockPos, Long> lights = LIGHTS.computeIfAbsent(level, ignored -> new HashMap<>());
        if (lights.size() > 64) return;
        BlockState state = level.getBlockState(pos);
        long until = level.getGameTime() + ticks;
        if (lights.containsKey(pos)) { lights.put(pos, Math.max(lights.get(pos), until)); return; }
        if (!state.isAir()) return;
        level.setBlock(pos, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 15), 3);
        lights.put(pos.immutable(), until);
    }

    /** The first standing surface at or below a point (within a few blocks), for strikes that land beside the aim. */
    private static Vec3 ground(ServerLevel level, Vec3 at) {
        return ground(level, at, 4, 6);
    }

    private static Vec3 ground(ServerLevel level, Vec3 at, double up, double down) {
        BlockHitResult hit = level.clip(new ClipContext(at.add(0, up, 0), at.add(0, -down, 0),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, CollisionContextHolder.EMPTY));
        return hit.getType() == HitResult.Type.BLOCK ? hit.getLocation() : at;
    }

    private static LivingEntity nearestUnstruck(ServerLevel level, LivingEntity from, ServerPlayer caster, Set<UUID> struck, double range) {
        return level.getEntitiesOfClass(LivingEntity.class, from.getBoundingBox().inflate(range),
                        entity -> hostile(caster, entity) && !struck.contains(entity.getUUID()) && from.distanceToSqr(entity) <= range * range
                                && visible(caster, from.getBoundingBox().getCenter(), entity.getBoundingBox().getCenter()))
                .stream().min(Comparator.comparingDouble(from::distanceToSqr)).orElse(null);
    }

    /**
     * A lightning bolt that is never added to the world: it only lets vanilla's lightning reactions run
     * (charged creepers, witches, zombified piglins). The strike itself is our own branched bolt, so
     * nothing ever catches fire from the terrain.
     */
    private static LightningBolt reactionBolt(ServerLevel level, Vec3 position, ServerPlayer cause) {
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
        if (bolt != null) {
            bolt.moveTo(position.x, position.y, position.z);
            bolt.setVisualOnly(true);
            bolt.setCause(cause);
        }
        return bolt;
    }

    /** The crack and the rolling thunder of a strike, heard from far away like vanilla lightning. */
    private static void thunder(ServerLevel level, Vec3 at, float volume) {
        RandomSource random = level.getRandom();
        level.playSound(null, at.x, at.y, at.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.WEATHER, 8.0F * volume, 0.8F + random.nextFloat() * 0.2F);
        level.playSound(null, at.x, at.y, at.z, ModSounds.ELECTRO_BOLT.get(), SoundSource.WEATHER, 2.0F * volume, 0.88F + random.nextFloat() * 0.1F);
    }

    private static void skyBolt(ServerPlayer owner, Vec3 impact, double height, double size, int delay) {
        ServerLevel level = owner.serverLevel();
        Vec3 floor = impact.add(0, .085, 0);
        Vec3 sky = level.clip(new ClipContext(floor, floor.add(0, height, 0), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, owner)).getLocation();
        show(level, Piece.ELECTRO_STRIKE, floor, sky, size, null, delay);
    }

    /** A jagged arc of current between two points. */
    public static void drawArc(ServerLevel level, Vec3 from, Vec3 to, RandomSource random) {
        if (from.distanceToSqr(to) < 0.0001D) return;
        show(level, Piece.ELECTRO_ARC, from, to, 1, null);
    }

    private static Vec3 handPosition(ServerPlayer player) {
        return hand(player, 1, .68);
    }

    private static void sound(ServerPlayer player, SoundEvent sound, float volume, float pitch) {
        player.serverLevel().playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundSource.PLAYERS, volume, pitch);
    }

    private static void setVelocity(Entity entity, Vec3 velocity) {
        entity.setDeltaMovement(velocity);
        if (entity instanceof ServerPlayer player) player.connection.send(new ClientboundSetEntityMotionPacket(player));
        else entity.hurtMarked = true;
    }

    /** ClipContext needs an entity or a collision context; ground probes have neither. */
    private static final class CollisionContextHolder {
        static final net.minecraft.world.phys.shapes.CollisionContext EMPTY = net.minecraft.world.phys.shapes.CollisionContext.empty();
    }
}

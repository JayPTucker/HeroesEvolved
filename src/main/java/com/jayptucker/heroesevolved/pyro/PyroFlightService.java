package com.jayptucker.heroesevolved.pyro;

import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.entity.EntityCarryService;
import com.jayptucker.heroesevolved.flight.FlightService;
import com.jayptucker.heroesevolved.flight.FlightSpeedControl;
import com.jayptucker.heroesevolved.network.FlightVisualSyncService;
import static com.jayptucker.heroesevolved.config.HeroesEvolvedConfig.COMMON;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.PyroStatePayload;
import com.jayptucker.heroesevolved.network.SkyburstMotionPayload;
import com.jayptucker.heroesevolved.progression.MasteryService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import com.jayptucker.heroesevolved.speed.SpeedService;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Server-owned flame propulsion, separate from the Flight power's persistent session. */
public final class PyroFlightService {
    private static final ResourceLocation PERMISSION = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "pyro_flight");
    public static final int DIVE_WINDUP = 8;
    private static final int AFTERBURNER_SPOOL = 5, NIGHT = 80;
    private static final double MAX_JET_SPEED = 5.8;
    private static final Map<UUID, Jets> ACTIVE = new HashMap<>();
    private PyroFlightService() {}

    private static final class Jets {
        final ServerPlayer player;
        final net.minecraft.server.level.ServerLevel level;
        final boolean priorFlying;
        final int tier;
        float forward, strafe;
        boolean rise, descend, boost;
        long lastInput;
        int age, diveAge, speedStep = 1, boostTicks, boostFuelUntil, takeoffTicks;
        boolean diving, boosted, airborne;
        /** Jets off, gliding: no light and no sound. {@code quiet} is how long it has been. */
        boolean dark; int quiet; Vec3 trail;
        double momentum, diveMomentum;
        Vec3 lastPosition;
        /** The velocity the jets set last tick, to tell vanilla's air friction from a real push; null when they set none. */
        Vec3 cruising;
        Jets(ServerPlayer player, int tier) {
            this.player = player; this.level = player.serverLevel(); this.priorFlying = player.getAbilities().flying;
            this.tier = tier; this.lastInput = level.getGameTime();
            this.lastPosition = player.position();
            this.takeoffTicks = player.onGround() ? 8 : 0;
        }
    }

    public static boolean isFlying(ServerPlayer player) { return ACTIVE.containsKey(player.getUUID()); }
    public static int speedStep(ServerPlayer player) {
        Jets jets = ACTIVE.get(player.getUUID());
        return jets == null ? 0 : jets.speedStep;
    }
    public static double momentum(ServerPlayer player) {
        Jets jets = ACTIVE.get(player.getUUID());
        return jets == null ? 0 : jets.momentum;
    }
    public static boolean isBoosting(ServerPlayer player) {
        Jets jets = ACTIVE.get(player.getUUID());
        return jets != null && jets.boosted && jets.boostTicks >= AFTERBURNER_SPOOL && !jets.diving;
    }
    public static boolean isChargingBoost(ServerPlayer player) {
        Jets jets = ACTIVE.get(player.getUUID());
        return jets != null && jets.boosted && jets.boostTicks > 0 && jets.boostTicks < AFTERBURNER_SPOOL && !jets.diving;
    }
    public static boolean visualPoseActive(ServerPlayer player) {
        Jets jets = ACTIVE.get(player.getUUID());
        return jets != null && !player.onGround() && (isPlunging(player) || !jets.diving && jets.takeoffTicks == 0
                && jets.forward > 0 && jets.speedStep > 0 && player.getDeltaMovement().lengthSqr() > .04);
    }
    public static void changeSpeed(ServerPlayer player, int direction) {
        Jets jets = ACTIVE.get(player.getUUID());
        if (jets == null || direction == 0 || !canStart(player) || player.onGround() || jets.diving) return;
        int step = FlightSpeedControl.adjust(jets.speedStep, direction, com.jayptucker.heroesevolved.mimicry.MimicryService.workingTier(player, com.jayptucker.heroesevolved.ability.registry.ModAbilities.PYROKINESIS_ID));
        if (step == jets.speedStep) return;
        jets.speedStep = step;
        if (step == 0) push(player, player.getDeltaMovement().scale(.25));
        sync(player);
        player.displayClientMessage(Component.translatable("message.heroesevolved.flight_speed", step + 1,
                FlightSpeedControl.maximumStep(com.jayptucker.heroesevolved.mimicry.MimicryService.workingTier(player, com.jayptucker.heroesevolved.ability.registry.ModAbilities.PYROKINESIS_ID)) + 1), true);
    }
    public static boolean isContainingFire(ServerPlayer player) {
        Jets jets = ACTIVE.get(player.getUUID());
        return player.isShiftKeyDown() || jets != null && jets.descend;
    }
    public static boolean isDiving(ServerPlayer player) {
        Jets jets = ACTIVE.get(player.getUUID());
        return jets != null && jets.diving;
    }
    public static boolean isPlunging(ServerPlayer player) {
        Jets jets = ACTIVE.get(player.getUUID());
        return jets != null && jets.diving && jets.diveAge >= DIVE_WINDUP;
    }
    public static boolean isTakingOff(ServerPlayer player) {
        Jets jets = ACTIVE.get(player.getUUID());
        return jets != null && jets.takeoffTicks > 0;
    }
    public static boolean canStart(ServerPlayer player) {
        // An Echo of Backdraft flies too (December 2026: it was refused, the owner alone could take off).
        return (PyroService.isPyrokinetic(player) || com.jayptucker.heroesevolved.mimicry.MimicryService.isBorrowingPyrokinesis(player))
                && com.jayptucker.heroesevolved.mimicry.MimicryService.unlockTier(player, com.jayptucker.heroesevolved.ability.registry.ModAbilities.PYROKINESIS_ID) >= 3
                && PowerRules.canAct(player) && !player.isPassenger() && !player.isInWaterOrBubble()
                && !player.isFallFlying();
    }

    public static boolean toggle(ServerPlayer player, int tier) {
        if (isFlying(player)) { stop(player, true); return true; }
        if (!canStart(player)) return false;
        var attribute = player.getAttribute(NeoForgeMod.CREATIVE_FLIGHT);
        if (attribute == null) return false;
        Jets jets = new Jets(player, Math.clamp(com.jayptucker.heroesevolved.mimicry.MimicryService.workingTier(player, com.jayptucker.heroesevolved.ability.registry.ModAbilities.PYROKINESIS_ID), 1, 5));
        ACTIVE.put(player.getUUID(), jets);
        attribute.addTransientModifier(new AttributeModifier(PERMISSION, 1, AttributeModifier.Operation.ADD_VALUE));
        player.getAbilities().flying = true;
        player.onUpdateAbilities();
        player.resetFallDistance();
        push(player, new Vec3(0, .55, 0));
        Vec3 feet = player.position();
        PyroGeometry.show(player.serverLevel(), Piece.PYRO_TAKEOFF, feet, feet, 1, PyroService.isBlue(player), null);
        player.displayClientMessage(Component.translatable("pyro.heroesevolved.flight_started"), true);
        player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.FIRECHARGE_USE,
                SoundSource.PLAYERS, 1.1F, .7F);
        sync(player);
        return true;
    }

    /** Meteor Dive: a breath to turn over, then straight down. False if there isn't the strength for it. */
    static boolean dive(ServerPlayer player) {
        Jets jets = ACTIVE.get(player.getUUID());
        if (jets == null || jets.diving || player.onGround() || !canStart(player) || !PyroMoves.free(player) || !PlayerEnergyService.tryConsume(player, 16)) return false;
        MasteryService.awardEnergySpent(player, 16);
        jets.dark = false;
        jets.diving = true;
        jets.diveAge = 0;
        jets.diveMomentum = jets.momentum;
        jets.momentum = 0;
        jets.boosted = false;
        PyroMoves.flag(player, PyroMoves.DARK_JETS, false);
        push(player, Vec3.ZERO);
        ArmPosePayload.show(player, ArmPose.FIRE_DIVE, DIVE_WINDUP + 46);
        player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.BREEZE_CHARGE, SoundSource.PLAYERS, .7F, .62F);
        player.displayClientMessage(Component.translatable("pyro.heroesevolved.meteor"), true);
        sync(player);
        return true;
    }

    public static boolean isDark(ServerPlayer player) { Jets jets = ACTIVE.get(player.getUUID()); return jets != null && jets.dark; }

    /** Breathing in as they fly: the jets go out, and it is only a glide. Nothing hears it and nothing sees it coming. */
    static void dark(ServerPlayer player, boolean dark) {
        Jets jets = ACTIVE.get(player.getUUID());
        if (jets == null || jets.diving || jets.dark == dark) return;
        jets.dark = dark;
        jets.quiet = 0;
        jets.boosted = false;
        jets.boostTicks = 0;
        jets.trail = null;
        PyroMoves.flag(player, PyroMoves.DARK_JETS, dark);
        player.serverLevel().playSound(null, player.blockPosition(), dark ? SoundEvents.FIRE_EXTINGUISH : SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, dark ? .35F : 1, dark ? 1.6F : .8F);
        sync(player);
    }

    /** A glide: it keeps what speed it has, and falls slowly; steeper buys speed. Night Flight is as fast dark as lit, for a while. */
    private static void glide(Jets jets) {
        ServerPlayer player = jets.player;
        jets.quiet++;
        double lit = FlightSpeedControl.speed(Math.max(1, jets.speedStep), COMMON.flightCruiseSpeed.get());
        boolean night = PyroMoves.has(player, "night_flight") && jets.quiet <= NIGHT;
        Vec3 look = player.getLookAngle(), was = FlightService.withoutFriction(player, player.getDeltaMovement(), jets.cruising);
        double speed = night ? lit : Math.max(.28, Math.min(2.6, was.horizontalDistance() * .994 + Math.max(0, -look.y) * .05 - Math.max(0, look.y) * .04));
        Vec3 flat = look.multiply(1, 0, 1);
        flat = flat.lengthSqr() < 1e-4 ? Vec3.ZERO : flat.normalize();
        double down = night ? Math.clamp(look.y, -.8, .5) * lit : Math.clamp(look.y * speed, -1.4, speed > .7 ? .25 : 0) - .07;
        Vec3 next = was.lerp(flat.scale(speed).add(0, down, 0), .2);
        next = next.lengthSqr() >= 1 ? sweep(player, next) : next;
        push(player, next);
        jets.cruising = next;
        jets.lastPosition = player.position();
        jets.momentum = Math.max(0, jets.momentum - .1);
        if (jets.age % 10 == 0) for (net.minecraft.world.entity.Mob mob : jets.level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, player.getBoundingBox().inflate(24),
                m -> m.getTarget() == player && m.distanceToSqr(player) > 64 && !com.jayptucker.heroesevolved.newpower.Casts.boss(m))) mob.setTarget(null);
        if (jets.age % 5 == 0) sync(player);
    }

    public static void input(ServerPlayer player, float forward, float strafe, boolean rise, boolean descend, boolean boost) {
        Jets jets = ACTIVE.get(player.getUUID());
        if (jets == null || !Float.isFinite(forward) || !Float.isFinite(strafe)) return;
        jets.forward = Math.clamp(forward, -1, 1);
        jets.strafe = Math.clamp(strafe, -1, 1);
        jets.rise = rise;
        jets.descend = descend;
        jets.boost = boost;
        jets.lastInput = player.serverLevel().getGameTime();
    }

    public static void tick(ServerPlayer player) {
        Jets jets = ACTIVE.get(player.getUUID());
        if (jets == null) return;
        if (jets.level != player.serverLevel() || !canStart(player)) {
            stop(player, true);
            return;
        }
        jets.age++;
        player.resetFallDistance();
        if (!player.getAbilities().flying) {
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
        }
        if (player.serverLevel().getGameTime() - jets.lastInput > 10) {
            jets.forward = jets.strafe = 0;
            jets.rise = jets.descend = jets.boost = false;
        }
        if (jets.diving) { tickDive(jets); return; }
        if (!player.onGround()) jets.airborne = true;
        else if (jets.airborne && jets.takeoffTicks == 0) { stop(player, true); return; }
        jets.speedStep = Math.min(jets.speedStep, FlightSpeedControl.maximumStep(com.jayptucker.heroesevolved.mimicry.MimicryService.workingTier(player, com.jayptucker.heroesevolved.ability.registry.ModAbilities.PYROKINESIS_ID)));
        if (jets.takeoffTicks > 0) {
            jets.takeoffTicks--;
            push(player, new Vec3(0, Math.min(.7, COMMON.flightAscentSpeed.get()), 0));
            jets.lastPosition = player.position();
            jets.cruising = null;
            if (jets.age % 5 == 0) sync(player);
            return;
        }
        if (jets.dark && !PyroCombat.isDodging(player)) { glide(jets); return; }
        if (PyroCombat.isDodging(player)) {
            // A jet step or backflip owns the body for a moment; cruise picks up again where it leaves off.
            jets.lastPosition = player.position();
            jets.cruising = null;
            return;
        }
        boolean moving = Math.abs(jets.forward) + Math.abs(jets.strafe) > .01 || jets.rise || jets.descend;
        boolean wantsBoost = jets.boost && jets.forward > 0 && jets.speedStep > 0;
        if (wantsBoost && jets.age >= jets.boostFuelUntil && com.jayptucker.heroesevolved.energy.OverexertionService.drain(player, 8)) {
            jets.boostFuelUntil = jets.age + 20;
        }
        jets.boosted = wantsBoost && jets.age < jets.boostFuelUntil;
        jets.boostTicks = jets.boosted ? Math.min(20, jets.boostTicks + 1) : 0;
        boolean boosted = isBoosting(player);
        if (jets.boostTicks == 1) sync(player);
        if (jets.boostTicks == AFTERBURNER_SPOOL) {
            player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 1.3F, .68F);
            CameraShakePayload.sendAround(jets.level, player.position(), 12, .22F, 7);
            sync(player);
        }
        boolean pillar = SkillTreeService.has(player, "pyrokinesis_pillar_of_flame");
        if (jets.age % 20 == 0) {
            int drain = moving ? 10 : pillar ? 4 : 6;
            if (!com.jayptucker.heroesevolved.energy.OverexertionService.drain(player, drain)) { stop(player, true); return; }
            if (!com.jayptucker.heroesevolved.energy.OverexertionService.straining(player)) MasteryService.awardEnergySpent(player, drain);
        }
        double displacement = player.position().distanceTo(jets.lastPosition);
        boolean gaining = jets.forward > 0 && jets.speedStep > 0 && displacement > .12 && displacement < MAX_JET_SPEED + 1
                && player.getDeltaMovement().lengthSqr() > .12 && !player.horizontalCollision;
        jets.momentum = Math.clamp(jets.momentum + (gaining
                ? (.4 + jets.speedStep * .18) * (boosted ? 1.2 : 1) : -.2), 0, 100);
        if (boosted && gaining) {
            Vec3 at = player.position().add(0, .9, 0);
            PyroGeometry.show(jets.level, Piece.PYRO_WAKE, jets.lastPosition.add(0, .9, 0), at,
                    Math.min(1, displacement / 4), PyroService.isBlue(player), null);
        }
        if (jets.age % com.jayptucker.heroesevolved.pyro.Jets.EVERY == 0) {
            Vec3 at = player.position().add(0, .6, 0);
            if (jets.trail != null) com.jayptucker.heroesevolved.pyro.Jets.trail(player, jets.trail, at);
            jets.trail = at;
        }
        jets.lastPosition = player.position();
        Vec3 look = player.getLookAngle();
        Vec3 right = Vec3.directionFromRotation(0, player.getYRot() - 90);
        Vec3 direction = look.scale(jets.forward).add(right.scale(jets.strafe));
        if (direction.lengthSqr() > 1) direction = direction.normalize();
        // The wheel's speed, held to Flight's old top while the world ahead is still loading (as Flight's own cruise is).
        double cruise = jets.speedStep == 0 ? .22 : FlightService.heldToLoadedWorld(player,
                FlightSpeedControl.speed(jets.speedStep, COMMON.flightCruiseSpeed.get()),
                direction.lengthSqr() > .01 ? direction.normalize() : look);
        double spool = Math.min(1, jets.boostTicks / (double) AFTERBURNER_SPOOL);
        double speed = cruise + spool * (cruise * .60 + .28 + jets.momentum * .007);
        double vertical = (jets.rise ? 1 : 0) - (jets.descend ? 1 : 0);
        Vec3 desired = direction.scale(speed).add(0, vertical * (pillar ? .65 : .5), 0);
        if (!moving) {
            // Inexperienced jets hunt gently around equilibrium; level five holds steady.
            double instability = Math.clamp(5 - com.jayptucker.heroesevolved.mimicry.MimicryService.workingTier(player, com.jayptucker.heroesevolved.ability.registry.ModAbilities.PYROKINESIS_ID), 0, 2) / 2.0;
            double phase = jets.age * 0.10 + (player.getUUID().hashCode() & 255) * 0.025;
            desired = desired.add(Math.sin(phase) * 0.075 * instability,
                    Math.sin(phase * 1.4) * 0.035 * instability,
                    Math.cos(phase * 0.85) * 0.075 * instability);
        }
        if (desired.length() > MAX_JET_SPEED) desired = desired.normalize().scale(MAX_JET_SPEED);
        // Ease on from what the jets set last tick, not from what vanilla's air friction left of it (0.91 across and 0.6
        // up and down a packet): eased from that, the top cruise "3" really flew 2.27 blocks a tick, a straight climb
        // 1.24 and the afterburner 4.38 of 5.08 (December 2026). A knock, a wall or another power's slow is kept.
        Vec3 velocity = FlightService.withoutFriction(player, player.getDeltaMovement(), jets.cruising);
        double alignment = desired.lengthSqr() < .01 || velocity.lengthSqr() < .01 ? 1
                : desired.normalize().dot(velocity.normalize());
        Vec3 next = velocity.lerp(desired, moving ? .22 + spool * .14 + .16 * (1 - Math.max(0, alignment)) : .48);
        Vec3 pushed = next.lengthSqr() >= 1 ? sweep(player, next) : next;
        push(player, pushed);
        jets.cruising = pushed;
        if (jets.age % 20 == 0) player.serverLevel().playSound(null, player.blockPosition(),
                SoundEvents.FIRE_AMBIENT, SoundSource.PLAYERS, boosted ? .65F : .35F, boosted ? .7F : 1.15F);
        if (jets.age % 5 == 0) sync(player);
    }

    private static Vec3 sweep(ServerPlayer player, Vec3 velocity) {
        return SpeedService.swept(player, velocity, point -> EntityCarryService.canTravelTo(player, point), false)
                .subtract(player.position());
    }

    private static void tickDive(Jets jets) {
        ServerPlayer player = jets.player;
        if (++jets.diveAge > 60) { stop(player, true); return; }
        if (jets.diveAge < DIVE_WINDUP) {
            push(player, Vec3.ZERO);
            return;
        }
        if (jets.diveAge == DIVE_WINDUP) {
            sync(player);
            jets.level.playSound(null, player.blockPosition(), SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 1.35F, .55F);
        }
        Vec3 look = player.getLookAngle();
        Vec3 direction = new Vec3(look.x, Math.min(-.75, look.y), look.z).normalize();
        Vec3 velocity = direction.scale(Math.min(4.6, 1.2 + (jets.diveAge - DIVE_WINDUP) * .24));
        Vec3 safe = sweep(player, velocity);
        if (player.onGround() || safe.distanceToSqr(velocity) > .001) {
            if (safe.lengthSqr() > .001) player.move(MoverType.SELF, safe);
            player.connection.teleport(player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot());
            impact(jets);
            return;
        }
        push(player, velocity);
        if (jets.diveAge % 5 == 0) sync(player);
    }

    private static void impact(Jets jets) {
        ServerPlayer player = jets.player;
        Vec3 center = player.position();
        boolean blue = PyroService.isBlue(player);
        double radius = 4 + jets.tier * .3 + jets.diveMomentum * .012;
        double power = 5 + jets.tier + jets.diveMomentum * .04;
        // They land as a backdraft themselves: whoever was dark goes with it, and the rest catch.
        List<LivingEntity> near = jets.level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(radius), e -> PyroService.hostile(player, e)
                && Targeting.reachSqr(e, player) <= radius * radius && player.hasLineOfSight(e)).stream().limit(32).toList();
        Embers.open(player, near);
        Embers.blast(player, center, radius, power, blue, null);
        for (LivingEntity target : near) if (Embers.dark(target) == null) PyroService.kindle(player, target, 5);
        for (int i = 0; i < 16; i++) {
            double angle = i * Math.PI / 8;
            BlockPos at = BlockPos.containing(center.add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius));
            PyroService.ignite(player, jets.level, at, blue);
        }
        PyroGeometry.show(jets.level, Piece.PYRO_BURST, center, center, radius, blue, null);
        CameraShakePayload.sendAround(jets.level, center, radius * 3, .75F, 14);
        jets.level.playSound(null, player.blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.5F, .7F);
        stop(player, true);
        push(player, Vec3.ZERO);
    }

    public static void stop(ServerPlayer player, boolean safeLanding) {
        Jets jets = ACTIVE.remove(player.getUUID());
        if (jets == null) return;
        if (jets.diving) ArmPosePayload.clear(player);
        PyroMoves.flag(player, PyroMoves.DARK_JETS, false);
        var attribute = player.getAttribute(NeoForgeMod.CREATIVE_FLIGHT);
        if (attribute != null) attribute.removeModifier(PERMISSION);
        player.getAbilities().flying = jets.priorFlying && player.mayFly();
        player.onUpdateAbilities();
        player.resetFallDistance();
        if (safeLanding && player.isAlive()) {
            player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 120, 0, false, false));
            push(player, player.getDeltaMovement().multiply(.35, .2, .35));
        }
        sync(player);
    }
    public static void forget(ServerPlayer player) { stop(player, false); STATE_SENT.remove(player.getUUID()); }
    public static void clear() { for (Jets jets : List.copyOf(ACTIVE.values())) stop(jets.player, false); STATE_SENT.clear(); }

    /** The flight telemetry last sent to a player, and when. */
    private record StateSent(ServerPlayer player, PyroStatePayload state, long at) {}
    private static final Map<UUID, StateSent> STATE_SENT = new HashMap<>();
    /**
     * An unchanged state is sent again this often. A heated pyrokinetic, flying or not, was sent it every 5 ticks changed
     * or not (December 2026 performance audit); the client lets it lapse 20 ticks after the last one.
     */
    private static final int STATE_HEARTBEAT = 10;

    public static void sync(ServerPlayer player) {
        boolean flying = isFlying(player), diving = isDiving(player), blue = PyroService.isBlue(player);
        PyroStatePayload state = new PyroStatePayload(flying, flying, diving, 0, blue,
                speedStep(player), (int) Math.round(momentum(player)), isBoosting(player));
        long now = player.serverLevel().getGameTime();
        StateSent last = STATE_SENT.get(player.getUUID());
        if (last == null || last.player != player || !last.state.equals(state) || now - last.at < 0 || now - last.at >= STATE_HEARTBEAT) {
            STATE_SENT.put(player.getUUID(), new StateSent(player, state, now));
            PyroStatePayload.send(player, flying, flying, diving, 0, blue);
        }
        FlightVisualSyncService.syncToTrackingPlayers(player);
    }
    private static void push(ServerPlayer player, Vec3 velocity) {
        player.setDeltaMovement(velocity);
        if (velocity.lengthSqr() > 3.8 * 3.8)
            PacketDistributor.sendToPlayer(player, new SkyburstMotionPayload(velocity));
        else player.connection.send(new ClientboundSetEntityMotionPacket(player));
    }
}

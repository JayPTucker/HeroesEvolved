package com.jayptucker.heroesevolved.flight;

import com.jayptucker.heroesevolved.ability.AbilityAction;
import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.AbilityUseResult;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.SimpleAction;
import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.AbilityUseService;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.ability.service.PowerFeedback;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.cooldown.CooldownService;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.mimicry.MimicryService;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.FlightVisualSyncService;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.skills.SkillCatalog;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import com.jayptucker.heroesevolved.speed.SpeedService;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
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
 * Flight's tree techniques and their bounded, transient fields. The three actives of December 2026 ({@link Windbreak},
 * {@link Cutback}, {@link WindShear}) are their own classes, routed here; their state ticks on the server tick.
 */
public final class FlightSkillService {
    /** Barrel Roll: every flyer's passive, on Movement (Left Alt) with a strafe key. Its id is the old skill node's. */
    public static final String ROLL = "flight_1_1";
    private static final int TARGET_LIMIT = 64;
    private static final int ROLL_TICKS = 12;
    /** A backflip's speed in blocks a tick: about ten blocks back over its twelve ticks. */
    private static final double FLIP_SPEED = 1.1;
    private static final double THERMAL_RADIUS = 3.5;
    public static final double THERMAL_HEIGHT = 9;
    private static final double LANE_RADIUS = 2, LANE = 20;
    private static final Map<UUID, State> STATES = new HashMap<>();

    private FlightSkillService() {}

    public static AbilityAction action(SkillCatalog.Node node) { return action(node, 1); }

    private static AbilityAction action(SkillCatalog.Node node, int rollSide) {
        return SimpleAction.builder(node.id(), node.level()).cost(node::energy, node::cooldown)
                .canUse(c -> canUse(c.player(), node.id()))
                .activate(c -> node.id().equals(ROLL) ? canUse(c.player(), ROLL) && roll(c.player(), rollSide)
                        : activate(c.player(), node.id(), c.abilityLevel()))
                // Cutback's next passes are free presses (a press mid-pass waits for the pass to end).
                .followUp(c -> node.id().equals(Cutback.NODE) && Cutback.press(c.player()))
                .deactivate(c -> cancel(c.player(), node.id())).build();
    }

    /**
     * Movement with a strafe key: {@code side} -1 rolls left, 1 rolls right; Movement with Back sends 0, a
     * backflip (Trello, November 2026). The flip is the same innate move, with the same cost and the same evasion. The
     * client only asks; this decides. A tap
     * that can't roll (not flying, mid-maneuver, still cooling down) does nothing and says nothing, because it is
     * also just a player steering. Only running out of stamina is reported, through the normal path.
     */
    public static AbilityUseResult requestRoll(ServerPlayer player, int side) {
        if (side < -1 || side > 1) return AbilityUseResult.CANNOT_USE;
        var node = SkillCatalog.find("flight", ROLL).orElse(null);
        if (node == null) return AbilityUseResult.CANNOT_USE;
        // Refused here first, in silence: a borrowed key says so when it finds nothing to perform.
        if (!canUse(player, ROLL)) return AbilityUseResult.CANNOT_USE;
        AbilityAction action = MimicryService.innate(player, node, action(node, side));
        var context = new AbilityUseContext(player, ModAbilities.FLIGHT_ID, PlayerProgressionService.getLevel(player), false);
        if (!action.canUse(context) || CooldownService.isOnCooldown(player, action.cooldownId(context)))
            return AbilityUseResult.CANNOT_USE;
        AbilityUseResult result = AbilityUseService.activateInnate(player, action);
        PowerFeedback.report(player, result);
        return result;
    }

    public static boolean canUse(ServerPlayer player, String id) {
        if (!eligible(player) || !SkillTreeService.has(player, id) || !freeToManeuver(player)) return false;
        return switch (id) {
            case "flight_0_1" -> rescueTarget(player) != null;
            case "flight_2_1" -> groundAim(player, 20) != null;
            case "flight_1_1" -> FlightService.hasActiveSession(player) && !player.onGround() && !isLaunching(player);
            case "flight_tailwind" -> laneEnd(player, body(player), horizontal(player), LANE).distanceToSqr(body(player)) >= 1;
            case FlightNodes.LOOP, FlightNodes.NO_FLY -> FlightNodes.canUse(player, id);
            case Windbreak.NODE -> Windbreak.canUse(player);
            case Cutback.NODE -> !isLaunching(player) && Cutback.canUse(player);
            case WindShear.NODE -> WindShear.canUse(player);
            default -> false;
        };
    }

    public static boolean activate(ServerPlayer player, String id) {
        return activate(player, id, PlayerProgressionService.getLevel(player));
    }

    /** Casts a learned skill at {@code tier} (the moves whose numbers grow with it read it). */
    public static boolean activate(ServerPlayer player, String id, int tier) {
        if (!canUse(player, id)) return false;
        return switch (id) {
            case Windbreak.NODE -> Windbreak.start(player);
            case Cutback.NODE -> Cutback.start(player, tier);
            case WindShear.NODE -> WindShear.start(player, tier);
            case "flight_0_1" -> rescue(player);
            case "flight_1_1" -> roll(player, 1);
            case "flight_tailwind" -> jetstream(player);
            case "flight_2_1" -> thermal(player);
            case FlightNodes.LOOP, FlightNodes.NO_FLY -> FlightNodes.activate(player, id);
            default -> false;
        };
    }

    public static boolean cancel(ServerPlayer player, String id) {
        switch (id) {
            case Windbreak.NODE -> { return Windbreak.lower(player); }
            case Cutback.NODE -> {
                boolean running = Cutback.running(player);
                Cutback.forget(player);
                return running;
            }
            case WindShear.NODE -> { return WindShear.cancel(player); }
            default -> { }
        }
        State state = STATES.get(player.getUUID());
        if (state == null) return false;
        return switch (id) {
            case "flight_1_1" -> {
                boolean active = state.roll != null;
                if (active) {
                    push(player, Vec3.ZERO);
                    finishRoll(player, state);
                }
                yield active;
            }
            case "flight_tailwind" -> {
                boolean active = state.lane != null;
                state.lane = null;
                yield active;
            }
            case "flight_2_1" -> {
                boolean active = state.thermal != null;
                state.thermal = null;
                yield active;
            }
            default -> false;
        };
    }

    /** G may abort movement without deleting fields that were already placed. */
    public static void cancelBlocking(ServerPlayer player) {
        State state = STATES.get(player.getUUID());
        if (state == null) return;
        boolean active = state.roll != null;
        state.roll = null;
        if (active) {
            push(player, Vec3.ZERO);
            player.resetFallDistance();
            ArmPosePayload.clear(player);
            FlightVisualSyncService.syncToTrackingPlayers(player);
        }
    }

    public static boolean isRolling(ServerPlayer player) {
        State state = STATES.get(player.getUUID());
        return state != null && state.roll != null;
    }

    public static float rollProgress(ServerPlayer player) {
        State state = STATES.get(player.getUUID());
        return state == null || state.roll == null ? 0 : Math.clamp(state.roll.age / (float) ROLL_TICKS, 0, 1);
    }

    /** The roll under way is a backflip (side 0). */
    public static boolean isFlipping(ServerPlayer player) {
        State state = STATES.get(player.getUUID());
        return state != null && state.roll != null && state.roll.side == 0;
    }

    public static int rollDirection(ServerPlayer player) {
        State state = STATES.get(player.getUUID());
        return state == null || state.roll == null ? 1 : state.roll.side;
    }

    /** A friend is the caster, a real teammate, or a pet owned by the caster. */
    public static boolean isFriend(ServerPlayer player, LivingEntity target) {
        return com.jayptucker.heroesevolved.team.Allies.allied(player, target);
    }

    public static void tick(ServerPlayer player) {
        State state = STATES.get(player.getUUID());
        if (state == null) return;
        if (!eligible(player) || state.level != player.serverLevel()) {
            forget(player);
            return;
        }
        // Respec normally forgets everything at once; also defend direct build changes here.
        if (state.lane != null && !SkillTreeService.has(player, "flight_tailwind")) state.lane = null;
        if (state.thermal != null && !SkillTreeService.has(player, "flight_2_1")) state.thermal = null;
        if (state.roll != null && !SkillTreeService.has(player, "flight_1_1")) finishRoll(player, state);
        state.age++;
        tickRoll(player, state);
        tickThermal(player, state);
        if (state.lane != null) {
            if (state.age >= state.lane.until) state.lane = null;
            else tickLane(player, state.lane, state.age % 5 == 0);
        }
        if (state.roll == null && state.thermal == null && state.lane == null) STATES.remove(player.getUUID());
    }

    public static void forget(ServerPlayer player) {
        Windbreak.forget(player);
        Cutback.forget(player);
        WindShear.forget(player);
        State state = STATES.remove(player.getUUID());
        if (state != null && state.roll != null) {
            ArmPosePayload.clear(player);
            FlightVisualSyncService.syncToTrackingPlayers(player);
        }
    }

    public static void clear() { STATES.clear(); }

    private static boolean eligible(ServerPlayer player) {
        return PowerRules.canAct(player) && !player.isRemoved() && !player.isPassenger()
                && !player.isInWaterOrBubble() && !player.isFallFlying()
                // The owner, or a borrower flying on (or casting through) their copy: an empath's Barrel Roll and a copied
                // set's learned skills were refused here, and their state dropped the next tick (December 2026).
                && (PlayerAbilityService.getAbility(player, ModAbilities.FLIGHT_ID)
                        .map(progress -> progress.isUnlocked()).orElse(false)
                    || MimicryService.isBorrowing(player, ModAbilities.FLIGHT_ID));
    }

    private static boolean isLaunching(ServerPlayer player) {
        return player.getData(ModDataAttachments.PLAYER_FLIGHT.get()).launchTicksRemaining() > 0;
    }

    private static boolean freeToManeuver(ServerPlayer player) {
        return !FlightDynamicsService.isCharging(player) && !DiveBombService.isDiving(player)
                && !FlightService.isCycloneActive(player) && !isRolling(player)
                && !Cutback.passing(player) && !FlightMoves.drives(player) && !Height.limp(player) && !Height.HEIGHT.surging(player);
    }

    private static State state(ServerPlayer player) {
        State existing = STATES.get(player.getUUID());
        if (existing != null && existing.level == player.serverLevel()) return existing;
        State created = new State(player.serverLevel());
        STATES.put(player.getUUID(), created);
        return created;
    }

    private static LivingEntity rescueTarget(ServerPlayer player) {
        LivingEntity aimed = Targeting.livingEntityInSight(player, 18,
                entity -> entity != player && isFriend(player, entity));
        if (aimed != null && reachableRescue(player, aimed)) return aimed;
        return living(player, player.position(), 18).stream()
                .filter(entity -> entity != player && isFriend(player, entity) && visible(player, entity)
                        && reachableRescue(player, entity))
                .sorted(Comparator.<LivingEntity>comparingInt(entity -> falling(entity) ? 0 : 1)
                        .thenComparingDouble(entity -> entity.distanceToSqr(player)))
                .findFirst().orElse(null);
    }

    private static boolean falling(LivingEntity entity) {
        return !entity.onGround() && (entity.fallDistance > 2 || entity.getDeltaMovement().y < -.3);
    }

    private static Vec3 rescueDestination(ServerPlayer player, LivingEntity friend) {
        Vec3 delta = friend.position().subtract(player.position());
        return SpeedService.swept(player, delta.normalize().scale(Math.max(0, delta.length() - 1.5)));
    }

    private static boolean reachableRescue(ServerPlayer player, LivingEntity friend) {
        return friend.isAlive() && !friend.isSpectator() && !friend.isPassenger()
                && visible(player, friend) && rescueDestination(player, friend).distanceToSqr(friend.position()) <= 6.25;
    }

    private static boolean rescue(ServerPlayer player) {
        LivingEntity friend = rescueTarget(player);
        if (friend == null) return false;
        Vec3 start = player.position();
        Vec3 destination = rescueDestination(player, friend);
        if (!FlightService.hasActiveSession(player)) FlightService.startFlightSession(player, 0);
        player.teleportTo(player.serverLevel(), destination.x, destination.y, destination.z,
                player.getYRot(), player.getXRot());
        push(player, Vec3.ZERO);
        player.resetFallDistance();
        friend.resetFallDistance();
        friend.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 160, 0, false, false, true));
        friend.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 160, 0, false, false, true));
        // Caught out cold: that brings them round.
        if (friend instanceof ServerPlayer q) Height.wake(q);
        if (SkillTreeService.has(player, "flight_0_2")) {
            // Tandem Lift: both of them, eight blocks up and out of it.
            FlightMoves.hop(player, 8, 10);
            Height.atLeast(player, 8);
            com.jayptucker.heroesevolved.newpower.Casts.start(new FlightMoves.Wind(player) {
                @Override protected boolean tick() {
                    if (!friend.isAlive() || friend.isPassenger()) return false;
                    com.jayptucker.heroesevolved.combat.StyleMotion.push(friend, new Vec3(0, .8, 0));
                    friend.resetFallDistance();
                    return age < 10;
                }
            });
        }
        SetPiecePayload.send(player.serverLevel(), Piece.FLIGHT_RESCUE, FlightVisualGeometry.bodyCenter(start),
                friend.getBoundingBox().getCenter(), 1, null);
        ArmPosePayload.show(player, ArmPose.FLIGHT_CAST, 9);
        player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.BREEZE_JUMP,
                SoundSource.PLAYERS, .8F, 1.4F);
        FlightNodes.lendWings(player, friend);
        com.jayptucker.heroesevolved.progression.MasteryService.awardRescue(player, 15);
        return true;
    }

    private static boolean roll(ServerPlayer player, int side) {
        State state = state(player);
        // A roll keeps your speed; a backflip loops back over itself about ten blocks, whatever your speed was.
        double speed = side == 0 ? FLIP_SPEED : Math.clamp(player.getDeltaMovement().length(), 1.65, 2.7);
        state.roll = new Roll(horizontal(player), side, speed);
        ArmPosePayload.show(player, ArmPose.FLIGHT_ROLL, ROLL_TICKS);
        // It costs none of their speed, and the next key they press answers whoever swung.
        com.jayptucker.heroesevolved.combat.StyleMotion.evade(player, ROLL_TICKS - 2);
        com.jayptucker.heroesevolved.newpower.Press.dodge(player, null);
        FlightVisualSyncService.syncToTrackingPlayers(player);
        player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.BREEZE_JUMP,
                SoundSource.PLAYERS, .8F, 1.7F);
        return true;
    }

    private static void tickRoll(ServerPlayer player, State state) {
        Roll roll = state.roll;
        if (roll == null) return;
        if (player.onGround() || isLaunching(player) || FlightDynamicsService.isCharging(player)
                || FlightMoves.drives(player) || Height.limp(player) || FlightService.isCycloneActive(player)) {
            finishRoll(player, state);
            return;
        }
        double progress = roll.age / (double) ROLL_TICKS;
        Vec3 side = new Vec3(-roll.forward.z, 0, roll.forward.x).scale(roll.side);
        // A backflip goes back and up, over the top, then back and down to the height it started at.
        Vec3 direction = roll.side == 0 ? roll.forward.scale(-.9).add(0, .9 * Math.cos(Math.PI * progress), 0).normalize()
                : roll.forward.scale(.8).add(side.scale(.85 * Math.sin(Math.PI * progress)))
                .add(0, .1 * Math.sin(progress * Math.PI * 2), 0).normalize();
        Vec3 velocity = direction.scale(roll.speed);
        Vec3 safe = SpeedService.swept(player, velocity);
        Vec3 actual = safe.subtract(player.position());
        if (actual.lengthSqr() < .04) {
            push(player, Vec3.ZERO);
            finishRoll(player, state);
            return;
        }
        push(player, actual);
        player.resetFallDistance();
        for (Projectile shot : projectiles(player, body(player), 2)) {
            if (!hostileProjectile(player, shot) || roll.deflected.contains(shot.getUUID())
                    || roll.deflected.size() >= TARGET_LIMIT) continue;
            Vec3 outward = away(shot.position(), body(player), roll.side == 0 ? roll.forward.scale(-1) : side);
            if (shot.getDeltaMovement().dot(outward) >= 0) continue;
            roll.deflected.add(shot.getUUID());
            Vec3 deflection = outward.add(side.scale(.5)).normalize();
            push(shot, deflection
                    .scale(Math.max(.8, shot.getDeltaMovement().length())));
            intercept(player, shot.position(), deflection);
        }
        if (roll.age % 3 == 0) FlightVisualSyncService.syncToTrackingPlayers(player);
        if (++roll.age >= ROLL_TICKS) finishRoll(player, state);
    }

    private static void finishRoll(ServerPlayer player, State state) {
        state.roll = null;
        ArmPosePayload.clear(player);
        FlightVisualSyncService.syncToTrackingPlayers(player);
    }

    private static boolean jetstream(ServerPlayer player) {
        State state = state(player);
        Vec3 from = body(player);
        Vec3 to = laneEnd(player, from, horizontal(player), LANE);
        if (to.distanceToSqr(from) < 1) return false;
        // As fast as they were going when they laid it.
        state.lane = new Lane(from, to, state.age + 160, Math.clamp(Height.speed(player) * .8, .55, 1.5));
        tickLane(player, state.lane, true);
        ArmPosePayload.show(player, ArmPose.FLIGHT_CAST, 10);
        player.serverLevel().playSound(null, player.blockPosition(),
                SoundEvents.BREEZE_SHOOT, SoundSource.PLAYERS, .8F, 1.3F);
        return true;
    }

    private static void tickLane(ServerPlayer player, Lane lane, boolean draw) {
        Vec3 axis = lane.end.subtract(lane.start).normalize();
        AABB bounds = new AABB(lane.start, lane.end).inflate(LANE_RADIUS);
        List<LivingEntity> targets = player.serverLevel().getEntitiesOfClass(LivingEntity.class, bounds,
                entity -> entity.isAlive() && !entity.isSpectator()).stream().limit(TARGET_LIMIT).toList();
        for (LivingEntity target : targets) {
            Vec3 center = target.getBoundingBox().getCenter();
            Vec3 nearest = closestPoint(lane.start, lane.end, center);
            if (nearest.distanceToSqr(center) > LANE_RADIUS * LANE_RADIUS || !visibleFrom(player, nearest, target)) continue;
            if (isFriend(player, target)) {
                // Along it, whichever way they're facing, unless they dig their heels in.
                if (target.isShiftKeyDown() || target == player && FlightMoves.drives(player)) continue;
                double way = target.getLookAngle().dot(axis) < -.2 ? -1 : 1;
                target.resetFallDistance();
                com.jayptucker.heroesevolved.combat.StyleMotion.push(target, axis.scale(lane.speed * way).add(nearest.subtract(center).scale(.2)));
            } else if (hostile(player, target)) {
                push(target, axis.scale(.55).add(0, .06, 0));
            }
        }
        if (draw) SetPiecePayload.send(player.serverLevel(), Piece.FLIGHT_CURRENT, lane.start, lane.end, (float) LANE_RADIUS, null);
    }

    private static boolean thermal(ServerPlayer player) {
        Vec3 center = groundAim(player, 20);
        if (center == null) return false;
        State state = state(player);
        state.thermal = new Thermal(center, state.age + 8, 2);
        markThermal(player, center);
        ArmPosePayload.show(player, ArmPose.FLIGHT_CALL, 8);
        return true;
    }

    private static void tickThermal(ServerPlayer player, State state) {
        Thermal thermal = state.thermal;
        if (thermal == null) return;
        if (state.age < thermal.due) return;
        // The updraft is a column: the second pulse must still reach foes lifted by the first.
        AABB column = new AABB(thermal.center.add(-THERMAL_RADIUS, -.5, -THERMAL_RADIUS),
                thermal.center.add(THERMAL_RADIUS, THERMAL_HEIGHT, THERMAL_RADIUS));
        Vec3 inlet = thermal.center.add(0, .3, 0);
        if (!thermal.ridden && FlightService.hasActiveSession(player) && freeToManeuver(player)
                && !isLaunching(player) && inThermal(player, thermal.center) && visibleFrom(player, inlet, player)) {
            thermal.ridden = true;
            player.resetFallDistance();
            push(player, player.getDeltaMovement().multiply(.35, 0, .35).add(0, .9, 0));
            // Warm air's free, and good for a bit of speed.
            Height.warmed(player);
            FlightDynamicsService.beginBurst(player, 7);
            Height.atLeast(player, 9);
        }
        List<LivingEntity> targets = player.serverLevel().getEntitiesOfClass(LivingEntity.class, column,
                entity -> entity.isAlive() && !entity.isSpectator() && inThermal(entity, thermal.center))
                .stream().limit(TARGET_LIMIT).toList();
        for (LivingEntity target : targets) {
            if (!visibleFrom(player, inlet, target)) continue;
            if (isFriend(player, target)) {
                target.resetFallDistance();
                target.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 80, 0, false, false, true));
            } else if (hostile(player, target)) {
                com.jayptucker.heroesevolved.newpower.Casts.hurt(player, target, FlightMoves.damage(player, 5));
                push(target, target.getDeltaMovement().multiply(.2, 0, .2).add(0, 1.05, 0));
            }
        }
        SetPiecePayload.send(player.serverLevel(), Piece.FLIGHT_THERMAL_RISE, thermal.center,
                thermal.center.add(0, THERMAL_HEIGHT, 0), (float) THERMAL_RADIUS, null);
        player.serverLevel().playSound(null, thermal.center.x, thermal.center.y, thermal.center.z,
                SoundEvents.BREEZE_JUMP, SoundSource.PLAYERS, .9F, .8F);
        if (--thermal.pulses <= 0) state.thermal = null;
        else {
            thermal.due = state.age + 8;
            markThermal(player, thermal.center);
        }
    }

    private static boolean inThermal(LivingEntity target, Vec3 center) {
        Vec3 delta = target.getBoundingBox().getCenter().subtract(center);
        return delta.y >= -.5 && delta.y <= THERMAL_HEIGHT
                && delta.horizontalDistanceSqr() <= THERMAL_RADIUS * THERMAL_RADIUS;
    }

    private static void markThermal(ServerPlayer player, Vec3 center) {
        SetPiecePayload.send(player.serverLevel(), Piece.FLIGHT_THERMAL_MARK, center, center, (float) THERMAL_RADIUS, null);
        player.serverLevel().playSound(null, center.x, center.y, center.z,
                SoundEvents.BREEZE_CHARGE, SoundSource.PLAYERS, .6F, 1.5F);
    }

    private static void intercept(ServerPlayer player, Vec3 at, Vec3 outward) {
        SetPiecePayload.send(player.serverLevel(), Piece.FLIGHT_INTERCEPT, at, at.add(outward), .8F, null);
    }

    private static Vec3 groundAim(ServerPlayer player, double range) {
        Vec3 eye = player.getEyePosition();
        BlockHitResult hit = player.serverLevel().clip(new ClipContext(eye,
                eye.add(player.getLookAngle().scale(range)), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, player));
        if (hit.getType() != HitResult.Type.BLOCK || hit.getLocation().distanceToSqr(eye) > range * range) return null;
        // A floor or ledge supports the field; walls and undersides are not ground.
        if (hit.getDirection() != net.minecraft.core.Direction.UP) return null;
        return hit.getLocation().add(0, .04, 0);
    }

    private static Vec3 laneEnd(ServerPlayer player, Vec3 start, Vec3 direction, double length) {
        Vec3 end = start.add(direction.scale(length));
        BlockHitResult hit = player.serverLevel().clip(new ClipContext(start, end,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        return hit.getType() == HitResult.Type.BLOCK
                ? hit.getLocation().subtract(direction.scale(.15)) : end;
    }

    private static Vec3 horizontal(ServerPlayer player) {
        Vec3 direction = player.getLookAngle().multiply(1, 0, 1);
        return direction.lengthSqr() < .001
                ? Vec3.directionFromRotation(0, player.getYRot()) : direction.normalize();
    }

    private static Vec3 body(ServerPlayer player) { return FlightVisualGeometry.bodyCenter(player.position()); }

    private static Vec3 closestPoint(Vec3 start, Vec3 end, Vec3 point) {
        Vec3 axis = end.subtract(start);
        double along = axis.lengthSqr() < .001 ? 0
                : Math.clamp(point.subtract(start).dot(axis) / axis.lengthSqr(), 0, 1);
        return start.add(axis.scale(along));
    }

    private static Vec3 away(Vec3 point, Vec3 center, Vec3 fallback) {
        Vec3 delta = point.subtract(center);
        return delta.lengthSqr() < .001 ? fallback.normalize() : delta.normalize();
    }

    private static List<LivingEntity> living(ServerPlayer player, Vec3 center, double radius) {
        return player.serverLevel().getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(radius),
                entity -> entity.isAlive() && !entity.isSpectator()
                        && entity.getBoundingBox().getCenter().distanceToSqr(center) <= radius * radius)
                .stream().limit(TARGET_LIMIT).toList();
    }

    private static List<Projectile> projectiles(ServerPlayer player, Vec3 center, double radius) {
        return player.serverLevel().getEntitiesOfClass(Projectile.class, new AABB(center, center).inflate(radius),
                shot -> shot.isAlive() && shot.position().distanceToSqr(center) <= radius * radius
                        && clearLine(player, center, shot.position()))
                .stream().limit(TARGET_LIMIT).toList();
    }

    public static boolean hostile(ServerPlayer player, LivingEntity target) {
        return com.jayptucker.heroesevolved.team.Allies.foe(player, target);
    }

    private static boolean hostileProjectile(ServerPlayer player, Projectile shot) {
        Entity shooter = shot.getOwner();
        return shooter != player && !(shooter instanceof LivingEntity living && com.jayptucker.heroesevolved.team.Allies.shielded(player, living));
    }

    private static boolean visible(ServerPlayer player, LivingEntity target) {
        return player.hasLineOfSight(target);
    }

    private static boolean visibleFrom(ServerPlayer player, Vec3 from, LivingEntity target) {
        return clearLine(player, from, target.getBoundingBox().getCenter());
    }

    private static boolean clearLine(ServerPlayer player, Vec3 from, Vec3 to) {
        return player.serverLevel().clip(new ClipContext(from, to,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS;
    }

    private static void push(Entity entity, Vec3 velocity) {
        boolean changed = entity.getDeltaMovement().distanceToSqr(velocity) > .0001;
        entity.setDeltaMovement(velocity);
        entity.hurtMarked = true;
        if (entity instanceof ServerPlayer player && (changed || velocity.lengthSqr() > .0001 || player.tickCount % 4 == 0))
            player.connection.send(new ClientboundSetEntityMotionPacket(player));
    }

    private static final class State {
        final ServerLevel level;
        int age;
        Lane lane;
        Roll roll;
        Thermal thermal;
        State(ServerLevel level) { this.level = level; }
    }
    private static final class Lane {
        final Vec3 start, end;
        final int until;
        final double speed;
        Lane(Vec3 start, Vec3 end, int until, double speed) { this.start = start; this.end = end; this.until = until; this.speed = speed; }
    }
    private static final class Roll {
        final Vec3 forward;
        final int side;
        final double speed;
        int age;
        final Set<UUID> deflected = new HashSet<>();
        Roll(Vec3 forward, int side, double speed) {
            this.forward = forward; this.side = side; this.speed = speed;
        }
    }
    private static final class Thermal {
        final Vec3 center;
        int due, pulses;
        boolean ridden;
        Thermal(Vec3 center, int due, int pulses) { this.center = center; this.due = due; this.pulses = pulses; }
    }
}

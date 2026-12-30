package com.jayptucker.heroesevolved.cryo;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.effects.WorldMutationPolicy;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.events.EclipseService;
import com.jayptucker.heroesevolved.events.RadiationEvents;
import com.jayptucker.heroesevolved.flight.FlightSkillService;
import com.jayptucker.heroesevolved.intro.PowerIntroService;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.progression.MasteryService;
import com.jayptucker.heroesevolved.pyro.PyroService;
import com.jayptucker.heroesevolved.radiation.RadiationService;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.village.VillagerMeltdown;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** The held ice blast and the heat it steals from flames and unstable reactors. */
public final class CryoBlastService {
    private static final int PULSE_TICKS = 4, PULSE_COST = 2, MAX_TICKS = 160;
    private static final int STABILIZE_TICKS = 12 * 20, RESCUE_MAX_TICKS = MAX_TICKS + STABILIZE_TICKS;
    private static final int SAFE_CORE = 30, CORE_PER_PULSE = 10;
    private static final int RESCUE_HEAT = RadiationService.MAXIMUM_MASS - SAFE_CORE;
    private static final int HEAT_FOR_CHARGE = 16, CHARGE_TICKS = 240;
    private static final Map<UUID, Stream> STREAMS = new HashMap<>();
    private static final Map<UUID, Long> CHARGES = new HashMap<>();

    private static final class Stream {
        final ServerPlayer owner;
        final ServerLevel level;
        final int tier;
        final long began;
        /** A radioactive player, or a villager in meltdown. */
        LivingEntity reactor;
        int contactTicks, absorbed;
        boolean rescued;

        Stream(ServerPlayer owner, int tier) {
            this.owner = owner;
            this.level = owner.serverLevel();
            this.tier = Math.clamp(tier, 1, 5);
            this.began = level.getGameTime();
        }
    }

    private record Contact(Vec3 end, LivingEntity target, BlockHitResult block) {}

    private CryoBlastService() {}

    public static boolean isStreaming(ServerPlayer player) { return STREAMS.containsKey(player.getUUID()); }

    public static boolean start(ServerPlayer player, int tier) {
        if (!PowerRules.canAct(player) || !CryoMoves.authorized(player) || isStreaming(player)) return false;
        STREAMS.put(player.getUUID(), new Stream(player, tier));
        ArmPosePayload.show(player, ArmPose.CRYO_WEAVE, RESCUE_MAX_TICKS);
        player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.POWDER_SNOW_BREAK,
                SoundSource.PLAYERS, .7F, .85F);
        return true;
    }

    public static boolean stop(ServerPlayer player) {
        if (STREAMS.remove(player.getUUID()) == null) return false;
        ArmPosePayload.clearIf(player, ArmPose.CRYO_WEAVE);
        return true;
    }

    public static boolean spendCharge(ServerPlayer player) {
        Long until = CHARGES.remove(player.getUUID());
        return until != null && until > player.server.overworld().getGameTime();
    }

    static void tick(long now) {
        CHARGES.values().removeIf(until -> until <= now);
        for (Stream stream : List.copyOf(STREAMS.values())) {
            ServerPlayer player = stream.owner;
            long age = stream.level.getGameTime() - stream.began;
            if (age >= RESCUE_MAX_TICKS || player.level() != stream.level || player.isRemoved()
                    || !PowerRules.canAct(player) || !CryoMoves.authorized(player)) {
                stop(player);
                continue;
            }
            if (age < 2) continue;
            Contact contact = trace(player, stream.level);
            // On a wildfire's heart, the cold holds the fire back while it lasts.
            if (contact.target != null) com.jayptucker.heroesevolved.village.overload.Overloads.cooled(contact.target);
            LivingEntity reactor = reactorAt(contact.target);
            boolean critical = reactor instanceof ServerPlayer hot ? RadiationService.critical(hot) : reactor != null;
            if (age >= MAX_TICKS && (reactor == null || reactor != stream.reactor
                    || !stream.rescued && (!critical || stream.contactTicks == 0))) {
                stop(player);
                continue;
            }
            boolean pulse = (age - 2) % PULSE_TICKS == 0;
            int cost = critical ? 1 : PULSE_COST;
            if (pulse && !com.jayptucker.heroesevolved.energy.OverexertionService.drain(player, cost)) {
                stop(player);
                continue;
            }
            if (pulse && !com.jayptucker.heroesevolved.energy.OverexertionService.straining(player)) MasteryService.awardEnergySpent(player, cost);
            boolean cooling = coolReactor(stream, reactor, critical, pulse);
            if (pulse) applyPulse(stream, contact, cooling);
            // Every tick, not every pulse: an arrow crosses the stream in a tick or two.
            absorb(stream, freezeShots(stream, contact.end));
            if ((age - 2) % 3 == 0) {
                float style = cooling ? 2 : contact.target != null || contact.block.getType() == HitResult.Type.BLOCK ? 1 : .5F;
                SetPiecePayload.send(stream.level, Piece.CRYO_BLAST, player.getEyePosition(), contact.end, style, player);
            }
            if ((age - 2) % 12 == 0) stream.level.playSound(null, player.blockPosition(),
                    SoundEvents.POWDER_SNOW_BREAK, SoundSource.PLAYERS, .6F, cooling ? .7F : 1.35F);
        }
    }

    private static Contact trace(ServerPlayer player, ServerLevel level) {
        Vec3 eye = player.getEyePosition();
        Vec3 reach = eye.add(player.getLookAngle().scale(CryoBlastGeometry.REACH));
        BlockHitResult block = level.clip(new ClipContext(eye, reach, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, player));
        Vec3 end = block.getLocation();
        var hit = com.jayptucker.heroesevolved.ability.Targeting.firstLivingHit(player, eye, end,
                CryoBlastGeometry.AIM_PADDING, entity -> player.hasLineOfSight(entity));
        LivingEntity first = hit == null ? null : (LivingEntity) hit.getEntity();
        if (hit != null) end = hit.getLocation();
        return new Contact(end, first, block);
    }

    private static LivingEntity reactorAt(LivingEntity contact) {
        if (contact != null && VillagerMeltdown.critical(contact)) return contact;
        return contact instanceof ServerPlayer player && RadiationEvents.hasAwakenedRadiation(player)
                && !EclipseService.arePowersSuppressed(player) && PowerIntroService.radiationChargeRemaining(player) == 0
                ? player : null;
    }

    /** Emergency cooling is safe in co-op. Once latched, the same beam cannot hurt the person it just rescued. */
    private static boolean coolReactor(Stream stream, LivingEntity reactor, boolean critical, boolean pulse) {
        if (stream.reactor != reactor) {
            stream.reactor = null;
            stream.contactTicks = 0;
            stream.rescued = false;
        }
        if (reactor == null) return false;
        if (!(reactor instanceof ServerPlayer target)) return coolMeltdown(stream, reactor, pulse);
        if (stream.reactor == null && !critical && (RadiationService.mass(target) < RadiationService.HOT
                || !target.isShiftKeyDown() && !FlightSkillService.isFriend(stream.owner, target)
                        && !FlightSkillService.hostile(stream.owner, target))) return false;
        stream.reactor = target;
        if (stream.rescued) return true;
        int draw = pulse ? CORE_PER_PULSE : 0;
        if (critical) {
            RadiationService.hold(target);
            int removedSoFar = stream.contactTicks * RESCUE_HEAT / STABILIZE_TICKS;
            stream.contactTicks++;
            // Draw one point whenever the next fraction of the rescue has elapsed.
            draw = stream.contactTicks * RESCUE_HEAT / STABILIZE_TICKS - removedSoFar;
        } else stream.contactTicks = 0;
        if (draw > 0 && RadiationService.mass(target) > SAFE_CORE) {
            int removed = RadiationService.vent(target, Math.min(RadiationService.mass(target) - SAFE_CORE, draw));
            absorb(stream, removed);
        }
        if (critical && stream.contactTicks >= STABILIZE_TICKS && RadiationService.mass(target) <= SAFE_CORE) {
            RadiationService.defuse(target, SAFE_CORE);
            stream.rescued = true;
            primeCharge(stream);
            shatterCue(stream, target);
            stream.owner.displayClientMessage(Component.translatable("cryo.heroesevolved.reactor_stable",
                    target.getDisplayName()), true);
        } else if (critical && pulse) {
            stream.owner.displayClientMessage(Component.translatable("cryo.heroesevolved.reactor_cooling",
                    target.getDisplayName(), Math.min(100, stream.contactTicks * 100 / STABILIZE_TICKS),
                    RadiationService.mass(target)), true);
        }
        return true;
    }

    /**
     * A villager in meltdown has no Core to drain: the stream holds his countdown while it stays on him, and after the
     * same twelve seconds as a reactor rescue the heat is gone out of him for good. He is never hit.
     */
    private static boolean coolMeltdown(Stream stream, LivingEntity villager, boolean pulse) {
        stream.reactor = villager;
        if (stream.rescued) return true;
        VillagerMeltdown.hold(villager);
        stream.contactTicks++;
        if (stream.contactTicks >= STABILIZE_TICKS) {
            stream.rescued = true;
            VillagerMeltdown.defuse(villager, stream.owner);
            primeCharge(stream);
            shatterCue(stream, villager);
            stream.owner.displayClientMessage(Component.translatable("cryo.heroesevolved.reactor_stable",
                    villager.getDisplayName()), true);
        } else if (pulse) {
            stream.owner.displayClientMessage(Component.translatable("cryo.heroesevolved.meltdown_cooling",
                    villager.getDisplayName(), Math.min(100, stream.contactTicks * 100 / STABILIZE_TICKS)), true);
        }
        return true;
    }

    private static void applyPulse(Stream stream, Contact contact, boolean cooling) {
        var player = stream.owner;
        int absorbed = snuffFire(stream, contact.end);
        if (!cooling && contact.target != null) {
            LivingEntity target = contact.target;
            if (FlightSkillService.hostile(player, target)) {
                if (target instanceof ServerPlayer pyro) {
                    int heat = PyroService.freezeFlames(pyro);
                    absorbed += heat;
                    if (heat > 0) shatterCue(stream, target);
                }
                if (target.isOnFire()) {
                    target.clearFire();
                    absorbed += 4;
                }
                // Seven breaths of it and they stop (five with Hoarfrost), or half as many if they're wet.
                CryoService.chill(target, (CryoMoves.has(player, CryoNodes.HOARFROST) ? 28 : 20) * (com.jayptucker.heroesevolved.hydro.HydroService.soaked(target) ? 2 : 1), player);
            } else if (target.isOnFire()) {
                target.clearFire();
                absorbed += 4;
            }
        }
        absorb(stream, absorbed);
        if (contact.target != null || contact.block.getType() != HitResult.Type.BLOCK) return;
        TerrainFrost.blast(stream.level, contact.block, player);
    }

    /** How close to the stream's line a shot or a fuse must pass to be caught by it. */
    static final double CATCH_RADIUS = 1.1;

    /**
     * What the stream catches in flight: arrows freeze and drop out of the air, blaze and ghast fireballs are put out,
     * and primed TNT is doused (the creeper's own fuse is put out by its chill). Returns the heat drawn out.
     */
    private static int freezeShots(Stream stream, Vec3 end) {
        Vec3 start = stream.owner.getEyePosition();
        AABB around = new AABB(start, end).inflate(CATCH_RADIUS + 3);
        int heat = 0;
        for (var shot : stream.level.getEntitiesOfClass(net.minecraft.world.entity.projectile.Projectile.class, around,
                shot -> shot.isAlive() && shot.getOwner() != stream.owner
                        && !(shot.getOwner() instanceof LivingEntity shooter && FlightSkillService.isFriend(stream.owner, shooter)))) {
            Vec3 motion = shot.getDeltaMovement();
            if (motion.lengthSqr() < .01 || !crosses(start, end, shot.position(), motion)) continue;
            if (shot instanceof net.minecraft.world.entity.projectile.Fireball fireball) {
                Vec3 at = fireball.position();
                fireball.discard();
                SetPiecePayload.send(stream.level, Piece.CRYO_QUENCH, at, at, .9F, null);
                stream.level.playSound(null, at.x, at.y, at.z, SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, .8F, 1.1F);
                heat += 4;
            } else if (shot instanceof net.minecraft.world.entity.projectile.AbstractArrow arrow
                    && !(shot instanceof net.minecraft.world.entity.projectile.ThrownTrident)) {
                // Frozen in the air: it stops dead, drops, and can't hurt anyone it lands on.
                arrow.setBaseDamage(0);
                arrow.setCritArrow(false);
                arrow.setDeltaMovement(motion.multiply(.02, 0, .02).add(0, -.05, 0));
                arrow.hurtMarked = true;
                Vec3 at = arrow.position();
                SetPiecePayload.send(stream.level, Piece.CRYO_QUENCH, at, at, .5F, null);
                stream.level.playSound(null, at.x, at.y, at.z, SoundEvents.GLASS_HIT, SoundSource.PLAYERS, .6F, 1.6F);
            }
        }
        for (var tnt : stream.level.getEntitiesOfClass(net.minecraft.world.entity.item.PrimedTnt.class, around,
                tnt -> crosses(start, end, tnt.position().add(0, .5, 0), Vec3.ZERO)))
            if (CryoService.douse(tnt)) heat += 8;
        return heat;
    }

    /** Whether something at {@code at}, moving {@code motion} this tick, passes within reach of the stream. */
    static boolean crosses(Vec3 from, Vec3 to, Vec3 at, Vec3 motion) {
        for (int i = 0; i <= 4; i++)
            if (distanceToSegment(at.add(motion.scale(i / 4.0)), from, to) <= CATCH_RADIUS) return true;
        return false;
    }

    private static double distanceToSegment(Vec3 point, Vec3 from, Vec3 to) {
        Vec3 span = to.subtract(from);
        double length = span.lengthSqr();
        double k = length < 1.0E-6 ? 0 : Math.clamp(point.subtract(from).dot(span) / length, 0, 1);
        return point.distanceTo(from.add(span.scale(k)));
    }

    private static int snuffFire(Stream stream, Vec3 end) {
        Vec3 start = stream.owner.getEyePosition();
        Vec3 span = end.subtract(start);
        int steps = (int) Math.ceil(span.length() * 3);
        BlockPos previous = null;
        int absorbed = 0;
        for (int step = 0; step <= steps && absorbed < 16; step++) {
            BlockPos pos = BlockPos.containing(start.add(span.scale(step / (double) Math.max(1, steps))));
            if (pos.equals(previous)) continue;
            previous = pos;
            if (stream.level.getBlockState(pos).is(BlockTags.FIRE)
                    && WorldMutationPolicy.canEdit(stream.owner, stream.level, pos)
                    && stream.level.removeBlock(pos, false)) {
                absorbed += 4;
                SetPiecePayload.send(stream.level, Piece.CRYO_QUENCH, Vec3.atCenterOf(pos), Vec3.atCenterOf(pos), .65F, null);
                stream.level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, .55F, 1.3F);
            }
        }
        return absorbed;
    }

    private static void absorb(Stream stream, int amount) {
        if (amount <= 0) return;
        PlayerEnergyService.restore(stream.owner, Math.min(2, (amount + 3) / 4));
        stream.absorbed += amount;
        if (stream.absorbed >= HEAT_FOR_CHARGE) {
            stream.absorbed = 0;
            primeCharge(stream);
        }
    }

    private static void primeCharge(Stream stream) {
        boolean fresh = CHARGES.put(stream.owner.getUUID(), stream.owner.server.overworld().getGameTime() + CHARGE_TICKS) == null;
        if (fresh) stream.owner.displayClientMessage(Component.translatable("cryo.heroesevolved.siphon_charged"), true);
    }

    private static void shatterCue(Stream stream, LivingEntity target) {
        Vec3 center = target.getBoundingBox().getCenter();
        SetPiecePayload.send(stream.level, Piece.CRYO_QUENCH, center, center, 1, target);
        stream.level.playSound(null, target.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, .8F, .8F);
    }

    static void forget(ServerPlayer player) {
        stop(player);
        CHARGES.remove(player.getUUID());
    }

    static void clear() {
        for (Stream stream : List.copyOf(STREAMS.values())) stop(stream.owner);
        CHARGES.clear();
    }
}

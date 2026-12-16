package com.jayptucker.heroesevolved.radiation;

import com.jayptucker.heroesevolved.ability.PowerDamage;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PowerFeedback;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.progression.MasteryService;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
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

import static com.jayptucker.heroesevolved.radiation.RadiationGeometry.ROD_CORE;
import static com.jayptucker.heroesevolved.radiation.RadiationGeometry.ROD_HOME;
import static com.jayptucker.heroesevolved.radiation.RadiationGeometry.ROD_RANGE;
import static com.jayptucker.heroesevolved.radiation.RadiationGeometry.ROD_REACH;
import static com.jayptucker.heroesevolved.radiation.RadiationGeometry.ROD_TICKS;

/**
 * Fuel Rod (Reactor, December 2026, in Power Transfer's old place): the caster draws a white-hot rod out of their chest
 * and throws it along the aim, up to {@link RadiationGeometry#ROD_RANGE} blocks. It carries up to
 * {@link RadiationGeometry#ROD_CORE} Core out of them and sticks in the first foe on the line (2 + tier) or in the block
 * it meets. For {@link RadiationGeometry#ROD_TICKS} ticks it radiates: each second every foe within
 * {@link RadiationGeometry#ROD_REACH} blocks of it is dosed, the one it is stuck in too. A second press (a free
 * follow-up) calls it home: it tears free of its foe (1 + tier / 2) and flies back to the hand over
 * {@link RadiationGeometry#ROD_HOME} ticks, giving back the Core it carried as it arrives. Left to burn out, that Core
 * is spent: the Reactor branch's choice between venting now and keeping the heat for later.
 *
 * <p>The server keeps the drawing's schedule: the rod lands at {@link RadiationGeometry#rodFlight} ticks, the same
 * number the drawing ({@code RAD_ROD}) flies it over, and the Core comes back the tick the homing rod ({@code RAD_ROD_HOME})
 * reaches the hand. A rod keeps its {@code ServerPlayer} and ticks on the server tick.
 */
public final class FuelRod {
    /** Ticks between the rod's doses, how long each keeps a foe sick, and its cap: stage I only (amplifier 0). */
    static final int PULSE = 20, DOSE_TICKS = 60, DOSE_CAP = 0;
    /** How far the rod may be from its caster before it is lost. */
    static final double LEASH = 64;

    static final class Rod {
        final ServerPlayer player;
        final ServerLevel level;
        final int tier, core, flight;
        final Vec3 from, to;
        final long thrown;
        /** The foe it will stick in (null for a block), and where on that foe. */
        LivingEntity stuck;
        Vec3 offset = Vec3.ZERO, at;
        long landed = -1, homing = -1;
        Vec3 homeFrom;

        Rod(ServerPlayer player, int tier, int core, Vec3 from, Vec3 to, LivingEntity stuck, long thrown) {
            this.player = player; this.level = player.serverLevel(); this.tier = tier; this.core = core; this.from = from; this.to = to; this.stuck = stuck;
            this.thrown = thrown; this.at = from;
            this.flight = RadiationGeometry.rodFlight(from.distanceTo(to));
            if (stuck != null) offset = to.subtract(stuck.position());
        }
    }
    private static final Map<UUID, Rod> RODS = new HashMap<>();

    private FuelRod() {}

    /** One rod at a time; a second press while it is out calls it home instead. */
    public static boolean canUse(ServerPlayer p) { return !RODS.containsKey(p.getUUID()); }

    static boolean activate(ServerPlayer p, int tier) {
        ServerLevel level = p.serverLevel();
        Vec3 hand = RadiationService.hand(p), eye = p.getEyePosition(), look = p.getLookAngle().normalize();
        BlockHitResult wall = level.clip(new ClipContext(eye, eye.add(look.scale(ROD_RANGE)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        Vec3 end = wall.getType() == HitResult.Type.BLOCK ? wall.getLocation() : null;
        Vec3 limit = end != null ? end : eye.add(look.scale(ROD_RANGE));
        // The first foe on the line before the wall.
        LivingEntity foe = null;
        Vec3 hit = null;
        double best = Double.MAX_VALUE;
        for (LivingEntity t : level.getEntitiesOfClass(LivingEntity.class, new AABB(eye, limit).inflate(1), e -> RadiationService.hostile(p, e))) {
            var clip = t.getBoundingBox().inflate(.3).clip(eye, limit);
            if (clip.isEmpty()) continue;
            double d = clip.get().distanceToSqr(eye);
            if (d < best) { best = d; foe = t; hit = clip.get(); }
        }
        if (foe == null && end == null) {
            PowerFeedback.reject(p, "There's nothing in reach to drive the rod into.");
            return false;
        }
        Vec3 to = foe != null ? hit : end.subtract(look.scale(.15));
        int core = RadiationService.vent(p, ROD_CORE);
        Rod rod = new Rod(p, tier, core, hand, to, foe, level.getGameTime());
        RODS.put(p.getUUID(), rod);
        // The flight, drawn over the same ticks the server lands it at (scale: the flight in ticks; seed: the Core carried).
        SetPiecePayload.sendSeeded(level, Piece.RAD_ROD, hand, to, rod.flight, p, 0, core);
        level.playSound(null, p.blockPosition(), SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 1.0F, .7F);
        level.playSound(null, p.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, .8F, 1.4F);
        ArmPosePayload.show(p, ArmPose.RAD_POINT, 10);
        if (core > 0) p.displayClientMessage(Component.literal("The rod carries " + core + " Core out of you.").withStyle(ChatFormatting.GOLD), true);
        MasteryService.markPowerUse(p, ModAbilities.RADIATION_ID);
        return true;
    }

    /** The second press: the rod tears free and flies home. False with no rod out, or one already on its way back. */
    static boolean recall(ServerPlayer p) {
        Rod rod = RODS.get(p.getUUID());
        if (rod == null || rod.homing >= 0) return false;
        ServerLevel level = rod.level;
        long now = level.getGameTime();
        if (rod.landed < 0) rod.at = rod.from.lerp(rod.to, Math.min(1, (now - rod.thrown) / (double) rod.flight));
        if (rod.landed >= 0 && rod.stuck != null && rod.stuck.isAlive()) {
            Signatures.hit(rod.stuck, PowerDamage.of(p), (1 + rod.tier / 2F) * RadiationService.multiplier(p));
            SetPiecePayload.send(level, Piece.RAD_DOSE, rod.at, rod.at.add(0, 1, 0), rod.stuck.getBbWidth(), null);
        }
        rod.stuck = null;
        rod.homing = now;
        rod.homeFrom = rod.at;
        SetPiecePayload.sendSeeded(level, Piece.RAD_ROD_HOME, rod.at, RadiationService.hand(p), ROD_HOME, p, 0, rod.core);
        level.playSound(null, rod.at.x, rod.at.y, rod.at.z, SoundEvents.TRIDENT_RETURN, SoundSource.PLAYERS, 1.0F, .8F);
        ArmPosePayload.show(p, ArmPose.RAD_GRIP, ROD_HOME + 4);
        return true;
    }

    static void tick(MinecraftServer server) {
        for (Map.Entry<UUID, Rod> e : List.copyOf(RODS.entrySet())) {
            Rod rod = e.getValue();
            ServerPlayer p = rod.player;
            if (p.isRemoved() || !p.isAlive()) { RODS.remove(e.getKey()); continue; }
            ServerLevel level = rod.level;
            long now = level.getGameTime();
            if (rod.homing >= 0) {
                if (now - rod.homing < ROD_HOME) continue;
                // Home: the Core it carried comes back as it reaches the hand.
                RODS.remove(e.getKey());
                if (rod.core > 0) {
                    RadiationService.addMass(p, rod.core);
                    p.displayClientMessage(Component.literal("The rod brings " + rod.core + " Core home.").withStyle(ChatFormatting.GOLD), true);
                }
                level.playSound(null, p.blockPosition(), SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.PLAYERS, .8F, 1.5F);
                continue;
            }
            if (rod.landed < 0) {
                if (now - rod.thrown < rod.flight) continue;
                land(rod, level, now);
            }
            // Stuck in a foe, it rides along; a foe that dies drops it where it fell.
            if (rod.stuck != null) {
                if (rod.stuck.isAlive() && rod.stuck.level() == level) rod.at = rod.stuck.position().add(rod.offset);
                else rod.stuck = null;
            }
            if (now - rod.landed >= ROD_TICKS || p.level() != level || rod.at.distanceToSqr(p.position()) > LEASH * LEASH) {
                burnOut(rod, level);
                RODS.remove(e.getKey());
                continue;
            }
            long age = now - rod.landed;
            if (age % 10 == 0) SetPiecePayload.send(level, Piece.RAD_ROD_HELD, rod.at, rod.at.add(rod.to.subtract(rod.from).normalize()),
                    (float) ROD_REACH, rod.stuck);
            if (age % PULSE == 0) radiate(rod, level);
        }
    }

    private static void land(Rod rod, ServerLevel level, long now) {
        ServerPlayer p = rod.player;
        rod.landed = now;
        rod.at = rod.to;
        if (rod.stuck != null && rod.stuck.isAlive()) {
            rod.at = rod.stuck.position().add(rod.offset);
            Signatures.hit(rod.stuck, PowerDamage.of(p), (2 + rod.tier) * RadiationService.multiplier(p));
            level.playSound(null, rod.at.x, rod.at.y, rod.at.z, SoundEvents.TRIDENT_HIT, SoundSource.PLAYERS, 1.0F, .7F);
        } else {
            rod.stuck = null;
            level.playSound(null, rod.at.x, rod.at.y, rod.at.z, SoundEvents.TRIDENT_HIT_GROUND, SoundSource.PLAYERS, 1.0F, .7F);
        }
        level.playSound(null, rod.at.x, rod.at.y, rod.at.z, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, .6F, 1.8F);
    }

    /** One second's radiation: every foe within reach of the rod is dosed. */
    private static void radiate(Rod rod, ServerLevel level) {
        ServerPlayer p = rod.player;
        for (LivingEntity t : level.getEntitiesOfClass(LivingEntity.class, new AABB(rod.at, rod.at).inflate(ROD_REACH + 1),
                e -> RadiationService.hostile(p, e))) {
            if (t != rod.stuck && t.getBoundingBox().getCenter().distanceToSqr(rod.at) > ROD_REACH * ROD_REACH) continue;
            if (RadiationSickness.dose(t, p, 1, DOSE_TICKS, DOSE_CAP))
                SetPiecePayload.send(level, Piece.RAD_DOSE, t.getBoundingBox().getCenter(), rod.at, t.getBbWidth(), null);
        }
        level.playSound(null, rod.at.x, rod.at.y, rod.at.z, SoundEvents.NOTE_BLOCK_HAT.value(), SoundSource.PLAYERS, .5F, 1.6F);
    }

    private static void burnOut(Rod rod, ServerLevel level) {
        SetPiecePayload.send(level, Piece.RAD_PULSE, rod.at, rod.at.add(0, 1, 0), 1.2F, null);
        level.playSound(null, rod.at.x, rod.at.y, rod.at.z, SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, .8F, .8F);
    }

    // ------------------------------------------------------------------ For tests and the HUD

    /** Where this caster's rod is now (null with none out). */
    public static Vec3 at(ServerPlayer p) { Rod rod = RODS.get(p.getUUID()); return rod == null ? null : rod.at; }

    /** Whether the rod has landed (it radiates from then). */
    public static boolean landed(ServerPlayer p) { Rod rod = RODS.get(p.getUUID()); return rod != null && rod.landed >= 0; }

    /** The foe the rod is stuck in, or null. */
    public static Entity stuck(ServerPlayer p) { Rod rod = RODS.get(p.getUUID()); return rod == null ? null : rod.stuck; }

    /** The Core the rod carries. */
    public static int carried(ServerPlayer p) { Rod rod = RODS.get(p.getUUID()); return rod == null ? 0 : rod.core; }

    public static boolean out(ServerPlayer p) { return RODS.containsKey(p.getUUID()); }

    public static void forget(ServerPlayer p) { RODS.remove(p.getUUID()); }

    static void clear() { RODS.clear(); }
}

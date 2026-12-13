package com.jayptucker.heroesevolved.quake;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.expansion.ExpansionSkills;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.quake.QuakeGeometry.*;

/**
 * Skipping Stone (Seamfinder, December 2026): a pellet of pressure flicked from her palm. It flies
 * {@link QuakeGeometry#SKIP_SPEED} blocks a tick, skips off any face it meets (walls, floors, ceilings) up to
 * {@link QuakeGeometry#SKIP_SKIPS} times, and strikes the first enemy in its way for
 * {@link QuakeGeometry#skipDamage}: half again for every skip before it, so a shot banked round cover is the hard one.
 * The third face it meets, or {@link QuakeGeometry#SKIP_RANGE} blocks of flight, spends it.
 *
 * <p>The server flies it and draws each tick's step as it goes ({@code QUAKE_SKIP}, a step crossed in a tick), with a
 * {@code QUAKE_SKIP_HIT} where it skips or strikes, so the drawing is never ahead of the hit. The first step leaves the
 * palm. It is a single aimed shot, so it needs no warning ring; it is hers ({@code playerAttack}) and spares friends.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class SkippingStone {
    private static final class Run {
        final ServerPlayer owner;
        final ServerLevel level;
        final int tier;
        Vec3 at, dir;
        double travelled;
        int skips, steps;
        Run(ServerPlayer owner, Vec3 at, Vec3 dir, int tier) {
            this.owner = owner; this.level = owner.serverLevel(); this.at = at; this.dir = dir; this.tier = tier;
        }
    }

    private static final Map<UUID, Run> RUNS = new HashMap<>();

    private SkippingStone() {}

    public static boolean canUse(ServerPlayer p) { return !QuakeKit.fractured(p); }

    static boolean start(ServerPlayer p, int tier) {
        ServerLevel level = p.serverLevel();
        // The flick first, so the palm the pellet leaves is the one the gesture puts there.
        ArmPosePayload.show(p, ArmPose.QUAKE_PALM, 9);
        Vec3 dir = p.getLookAngle().normalize();
        Run run = new Run(p, QuakeGeometry.palm(p, 1, false, .6), dir, tier);
        RUNS.put(p.getUUID(), run);
        level.playSound(null, p.getX(), p.getEyeY(), p.getZ(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, .25F, 2);
        level.playSound(null, p.getX(), p.getEyeY(), p.getZ(), SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.PLAYERS, 1, 1.6F);
        QuakeKit.strain(p, SKIP_STRAIN);
        // It leaves on the press, as every palm of hers does.
        if (!step(run)) RUNS.remove(p.getUUID(), run);
        return true;
    }

    /**
     * One tick of flight: on along its line until it has gone {@link QuakeGeometry#SKIP_SPEED}, skipping off every face
     * it meets. False once it has struck, been spent, or flown its whole path.
     */
    private static boolean step(Run run) {
        ServerLevel level = run.level;
        double left = SKIP_SPEED;
        for (int guard = 0; guard <= SKIP_SKIPS + 1 && left > 1.0E-3; guard++) {
            Vec3 from = run.at, to = from.add(run.dir.scale(Math.min(left, SKIP_RANGE - run.travelled)));
            if (!level.hasChunkAt(BlockPos.containing(to))) { spent(run, from, run.dir.reverse()); return false; }
            var wall = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
            Vec3 end = wall.getType() == HitResult.Type.BLOCK ? wall.getLocation() : to;
            // The first enemy along this leg, before the wall.
            LivingEntity foe = null;
            Vec3 struck = null;
            double best = Double.MAX_VALUE;
            for (LivingEntity t : level.getEntitiesOfClass(LivingEntity.class, new AABB(from, end).inflate(1.5), t -> ExpansionSkills.hostile(run.owner, t))) {
                AABB box = t.getBoundingBox().inflate(SKIP_RADIUS);
                Vec3 hit = box.contains(from) ? from : box.clip(from, end).orElse(null);
                if (hit == null) continue;
                double d = hit.distanceToSqr(from);
                if (d < best) { best = d; foe = t; struck = hit; }
            }
            if (foe != null) {
                draw(run, from, struck);
                strike(run, foe, struck);
                return false;
            }
            draw(run, from, end);
            double went = from.distanceTo(end);
            run.travelled += went;
            left -= went;
            if (wall.getType() != HitResult.Type.BLOCK) {
                run.at = end;
                if (run.travelled >= SKIP_RANGE - 1.0E-3) { spent(run, end, run.dir.reverse()); return false; }
                return true;
            }
            Vec3 normal = Vec3.atLowerCornerOf(wall.getDirection().getNormal());
            if (run.skips >= SKIP_SKIPS) { spent(run, end, normal); return false; }
            run.skips++;
            run.dir = reflect(run.dir, normal).normalize();
            run.at = end.add(normal.scale(.05));
            QuakeGeometry.show(level, Piece.QUAKE_SKIP_HIT, end, end.add(normal), 1 + run.skips, null);
            level.playSound(null, end.x, end.y, end.z, SoundEvents.DEEPSLATE_HIT, SoundSource.PLAYERS, 1, 1.2F + .2F * run.skips);
            level.playSound(null, end.x, end.y, end.z, SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.PLAYERS, .8F, 1.3F + .2F * run.skips);
            if (run.travelled >= SKIP_RANGE - 1.0E-3) { spent(run, end, normal); return false; }
        }
        return true;
    }

    /** One step drawn: the first leaves her palm (bound to her, so first person sees it leave the hand it should). */
    private static void draw(Run run, Vec3 from, Vec3 to) {
        if (from.distanceToSqr(to) < 1.0E-4) return;
        SetPiecePayload.sendSeeded(run.level, Piece.QUAKE_SKIP, from, to, 1 + run.skips, run.steps == 0 ? run.owner : null, 0, run.steps);
        run.steps++;
    }

    private static void strike(Run run, LivingEntity foe, Vec3 struck) {
        ServerPlayer p = run.owner;
        ServerLevel level = run.level;
        if (Signatures.hit(foe, p.damageSources().playerAttack(p), skipDamage(run.tier, run.skips) * QuakeKit.power(p))) QuakeKit.landed(p, foe);
        if (!Signatures.boss(foe)) {
            Vec3 push = run.dir.multiply(1, 0, 1);
            push = push.lengthSqr() < 1.0E-4 ? Vec3.ZERO : push.normalize().scale(.45);
            foe.push(push.x, .2, push.z);
            foe.hurtMarked = true;
        }
        QuakeGeometry.show(level, Piece.QUAKE_SKIP_HIT, struck, struck.subtract(run.dir), 10 + run.skips, null);
        level.playSound(null, foe.blockPosition(), SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.PLAYERS, 1, 1.1F + .15F * run.skips);
        level.playSound(null, foe.blockPosition(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, .7F, 1.5F);
    }

    /** It is spent: a last puff where it stopped. */
    private static void spent(Run run, Vec3 at, Vec3 normal) {
        QuakeGeometry.show(run.level, Piece.QUAKE_SKIP_HIT, at, at.add(normal), .5, null);
    }

    @SubscribeEvent
    public static void serverTick(ServerTickEvent.Post event) { if (!RUNS.isEmpty()) tick(event.getServer()); }

    public static void tick(MinecraftServer server) {
        for (Run run : List.copyOf(RUNS.values())) {
            ServerPlayer p = run.owner;
            if (RUNS.get(p.getUUID()) != run) continue;
            if (p.isRemoved() || p.level() != run.level || !PowerRules.canAct(p) || !step(run)) RUNS.remove(p.getUUID(), run);
        }
    }

    /** Whether her pellet is still in flight. */
    public static boolean flying(ServerPlayer p) { return RUNS.containsKey(p.getUUID()); }

    public static void forget(ServerPlayer p) { RUNS.remove(p.getUUID()); }

    @SubscribeEvent
    public static void stopping(ServerStoppingEvent event) { RUNS.clear(); }
}

package com.jayptucker.heroesevolved.assembly;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.effects.WorldMutationPolicy;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.progression.EvolutionTrials;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Felled Span (Architecture, in Buttressed Corners' old slot): a crystal wall three wide and up to four high folds
 * together where you aim (on the foe you aim at, it stands just in front of them), then topples away from you like a
 * felled tree. Everything on the strip it falls on is struck and knocked along the fall, and the fallen wall lies there
 * as a bridge.
 * <p>
 * The standing wall is only drawn: no real block ever stands in the way of its animation. Its strip is fixed at the cast
 * and glows from then on (the telegraph), the hit lands on {@link AssemblyGeometry#SPAN_LAND}, the tick the drawing shows
 * it landing, and the real cells are laid a moment later ({@link #LAY}), once the bodies it struck have been thrown
 * clear. Each cell is one Matter, taken at the cast; a cell that cannot be laid sends its Matter home.
 */
final class FelledSpan {
    /** When the fallen cells become real: a few ticks after the landing, so the bodies it threw are out of them. */
    static final int LAY = AssemblyGeometry.SPAN_LAND + 3;
    private static final Map<UUID, Run> RUNS = new HashMap<>();

    private record Run(ServerPlayer owner, ServerLevel level, BlockPos base, Direction facing, int rows, float damage, long start) {
        int cells() { return rows * AssemblyGeometry.SPAN_WIDTH; }
        Vec3 foot() { return Vec3.atBottomCenterOf(base); }
    }

    private FelledSpan() {}

    static boolean running(ServerPlayer p) { return RUNS.containsKey(p.getUUID()); }

    /** Where the wall stands: in front of the foe you aim at, else where your aim meets a block, else in the air ahead. */
    static BlockPos aim(ServerPlayer p, Direction facing) {
        LivingEntity foe = MatterAssemblyService.aimEnemy(p, AssemblyGeometry.SPAN_RANGE);
        if (foe != null) return foe.blockPosition().relative(facing.getOpposite());
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        BlockHitResult hit = p.serverLevel().clip(new ClipContext(eye, eye.add(look.scale(AssemblyGeometry.SPAN_RANGE)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        return hit.getType() == HitResult.Type.BLOCK ? hit.getBlockPos().relative(hit.getDirection())
                : BlockPos.containing(eye.add(look.scale(AssemblyGeometry.PANEL_AIR)));
    }

    /** A place the drawn wall can stand in: loaded, and nothing solid there. */
    private static boolean open(ServerLevel level, BlockPos pos) {
        return level.hasChunkAt(pos) && level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
    }

    static boolean cast(ServerPlayer p, int tier) {
        ServerLevel level = p.serverLevel();
        if (RUNS.containsKey(p.getUUID())) return false;
        Direction facing = p.getDirection();
        BlockPos base = aim(p, facing);
        int afford = Math.min(AssemblyGeometry.SPAN_ROWS, Matter.of(p) / AssemblyGeometry.SPAN_WIDTH);
        if (afford < 1) {
            MatterAssemblyService.message(p, "Felled Span needs three Matter a row: take a construct apart, or wait for it to regrow.");
            return false;
        }
        // As tall as Matter allows and the space above the spot leaves room for.
        int rows = 0;
        while (rows < afford && open(level, base.above(rows))) rows++;
        if (rows < 1) { MatterAssemblyService.message(p, "No room to raise a wall there."); return false; }
        AssemblyTerrain terrain = AssemblyTerrain.get(level);
        int finalRows = rows;
        boolean room = AssemblyGeometry.spanFallen(base, facing, rows).stream()
                .anyMatch(pos -> level.hasChunkAt(pos) && level.getBlockState(pos).isAir() && WorldMutationPolicy.mayAffect(p, level, pos));
        if (!room || terrain.count(p.getUUID()) + finalRows * AssemblyGeometry.SPAN_WIDTH > AssemblyTerrain.OWNER_LIMIT) {
            MatterAssemblyService.message(p, "No room for it to fall there.");
            return false;
        }
        for (int i = 0; i < rows * AssemblyGeometry.SPAN_WIDTH; i++) Matter.take(p);
        Matter.sync(p, false);
        Run run = new Run(p, level, base, facing, rows, AssemblyGeometry.spanDamage(tier), level.getGameTime());
        RUNS.put(p.getUUID(), run);
        SetPiecePayload.send(level, Piece.MATTER_SPAN, run.foot(), run.foot().add(Vec3.atLowerCornerOf(facing.getNormal())), rows, p);
        ArmPosePayload.show(p, ArmPose.MATTER_FORM, 12);
        MatterAssemblyService.sound(p, SoundEvents.AMETHYST_CLUSTER_PLACE, 1, 1.1F);
        level.playSound(null, base, SoundEvents.GLASS_PLACE, SoundSource.PLAYERS, .8F, 1.3F);
        return true;
    }

    static void tick() {
        for (Run run : List.copyOf(RUNS.values())) {
            if (run.owner.isRemoved() || run.owner.serverLevel() != run.level || !MatterAssemblyService.authorized(run.owner)) {
                RUNS.remove(run.owner.getUUID());
                continue;
            }
            long age = run.level.getGameTime() - run.start;
            if (age == AssemblyGeometry.SPAN_TOPPLE) {
                ArmPosePayload.show(run.owner, ArmPose.MATTER_FLICK, 8);
                run.level.playSound(null, run.base, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1, .6F);
            }
            if (age == AssemblyGeometry.SPAN_LAND) strike(run);
            if (age >= LAY) { RUNS.remove(run.owner.getUUID()); lay(run); }
        }
    }

    /** The landing: every body on the strip (fixed at the cast) is struck and knocked along the fall; a boss keeps its footing. */
    private static void strike(Run run) {
        ServerPlayer p = run.owner;
        Vec3 along = Vec3.atLowerCornerOf(run.facing.getNormal());
        for (LivingEntity target : run.level.getEntitiesOfClass(LivingEntity.class,
                AssemblyGeometry.spanStrike(run.base, run.facing, run.rows), t -> MatterAssemblyService.canHarm(p, t))) {
            if (!Signatures.hit(target, p.damageSources().fallingBlock(p), run.damage)) continue;
            Signatures.fling(target, along.scale(AssemblyGeometry.SPAN_KNOCK).add(0, .35, 0));
            EvolutionTrials.advance(p, ModAbilities.MATTER_ASSEMBLY_ID);
            // The face that struck them answers: a flash on the top of the body, a ring and chips.
            Vec3 at = target.position().add(0, target.getBbHeight(), 0);
            SetPiecePayload.send(run.level, Piece.MATTER_BOUNCE, at, at.add(0, 1, 0), 2, null);
        }
        Vec3 middle = run.foot().add(along.scale(.5 + run.rows * .5));
        run.level.playSound(null, middle.x, middle.y, middle.z, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 1.2F, .7F);
        run.level.playSound(null, middle.x, middle.y, middle.z, SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, .35F, 1.4F);
    }

    /** The fallen wall becomes real cells, leased as a bridge; a cell that cannot be laid sends its Matter home. */
    private static void lay(Run run) {
        AssemblyTerrain terrain = AssemblyTerrain.get(run.level);
        List<BlockPos> fallen = AssemblyGeometry.spanFallen(run.base, run.facing, run.rows);
        int laid = 0;
        for (BlockPos pos : fallen) if (terrain.place(run.owner, pos, AssemblyGeometry.SPAN_TICKS)) laid++;
        if (laid < fallen.size()) Matter.returned(run.owner, MatterAssemblyService.centroid(fallen), fallen.size() - laid);
    }

    /** Taken apart before it fell (Shift plus a key: {@code MatterAssemblyService.dismantle}): the drawing stops and its Matter flies home. */
    static boolean cancel(ServerPlayer p) {
        Run run = RUNS.remove(p.getUUID());
        if (run == null) return false;
        SetPiecePayload.send(run.level, Piece.MATTER_SPAN, run.foot(), run.foot().add(Vec3.atLowerCornerOf(run.facing.getNormal())), .05F, p);
        Matter.returned(p, run.foot().add(0, run.rows * .5, 0), run.cells());
        return true;
    }

    static void forget(ServerPlayer p) { RUNS.remove(p.getUUID()); }
    static void clear() { RUNS.clear(); }
}

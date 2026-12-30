package com.jayptucker.heroesevolved.telekinesis;

import com.jayptucker.heroesevolved.effects.WorldMutationPolicy;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Busy Hands: a tool in a far hand works beside them. It has the next block along of whatever they've just broken, it does the next row
 * when they hoe one, and held out it mines wherever they're looking. It asks before it breaks anything, as their own hand would be asked,
 * and the tool wears out.
 */
final class BusyHands {
    /** How long after theirs it breaks its own, and how far off it can work. */
    private static final int AFTER = 4;
    private static final double REACH = 20;
    /** It's a hand's own doing: what it breaks isn't something they've broken. */
    private static boolean working;
    private BusyHands() {}

    private static FarHand tool(ServerPlayer p, BlockState state) {
        if (!KineticSkills.has(p, KineticSkills.BUSY_HANDS)) return null;
        for (FarHand h : FarHands.holding(p)) if ((h.use() == Uses.TOOL || h.use() == Uses.WEAPON) && h.now() >= h.freeAt && right(h.stack, state)) return h;
        return null;
    }
    private static boolean right(ItemStack s, BlockState state) { return s.getItem() instanceof HoeItem && state.getBlock() instanceof CropBlock || s.isCorrectToolForDrops(state) || s.getDestroySpeed(state) > 1; }

    /** They've broken that. There's another one next to it. */
    static void broke(ServerPlayer p, BlockPos pos, BlockState state) {
        if (working) return;
        FarHand h = tool(p, state);
        if (h == null) return;
        BlockPos next = null;
        Direction facing = p.getDirection();
        for (Direction d : new Direction[]{facing.getClockWise(), facing.getCounterClockWise(), Direction.DOWN, Direction.UP, facing}) {
            BlockPos at = pos.relative(d);
            BlockState there = p.level().getBlockState(at);
            if (there.getBlock() == state.getBlock() && ripe(there)) { next = at; break; }
        }
        if (next == null) return;
        BlockPos at = next;
        h.does(FarHand.Doing.SWINGS, Vec3.atCenterOf(at), null, 12);
        h.freeAt = h.now() + AFTER;
        KineticMoves.after(p, AFTER, () -> { if (p.level().getBlockState(at).getBlock() == state.getBlock()) breaks(h, at); });
    }
    private static boolean ripe(BlockState state) { return !(state.getBlock() instanceof CropBlock crop) || crop.isMaxAge(state); }
    /** They've hoed that. It does the row beside. */
    static void tilled(ServerPlayer p, BlockPos pos, BlockState to) {
        if (working) return;
        FarHand h = null;
        if (KineticSkills.has(p, KineticSkills.BUSY_HANDS)) for (FarHand o : FarHands.holding(p)) if (o.stack.getItem() instanceof HoeItem) h = o;
        if (h == null) return;
        BlockPos at = pos.relative(p.getDirection().getClockWise());
        BlockState was = p.level().getBlockState(at);
        if (was.getBlock() == to.getBlock() || !p.level().getBlockState(at.above()).isAir() || !(was.is(net.minecraft.tags.BlockTags.DIRT) || was.is(net.minecraft.world.level.block.Blocks.DIRT_PATH))) return;
        FarHand hand = h;
        h.does(FarHand.Doing.SWINGS, Vec3.atCenterOf(at).add(0, .6, 0), null, 12);
        KineticMoves.after(p, AFTER, () -> {
            working = true;
            try { if (!p.level().getBlockState(at).equals(was) || !WorldMutationPolicy.place(p, p.serverLevel(), at, to)) return; } finally { working = false; }
            KineticMoves.sound(p, Vec3.atCenterOf(at), SoundEvents.HOE_TILL, 1, 1);
            wears(hand);
        });
    }
    /** Grip's held, with a tool out there and nobody to hit: it gets on with whatever they're looking at. */
    static boolean works(FarHand h) {
        ServerPlayer p = h.owner;
        if (!KineticSkills.has(p, KineticSkills.BUSY_HANDS)) return false;
        Vec3 eye = p.getEyePosition();
        BlockHitResult hit = p.serverLevel().clip(new net.minecraft.world.level.ClipContext(eye, eye.add(p.getLookAngle().scale(REACH)), net.minecraft.world.level.ClipContext.Block.OUTLINE, net.minecraft.world.level.ClipContext.Fluid.NONE, p));
        BlockState state = p.level().getBlockState(hit.getBlockPos());
        float hard = state.getDestroySpeed(p.level(), hit.getBlockPos());
        if (hit.getType() != HitResult.Type.BLOCK || hard < 0 || !right(h.stack, state)) { rests(h); return false; }
        BlockPos pos = hit.getBlockPos();
        if (!pos.equals(h.works)) { rests(h); h.works = pos.immutable(); }
        h.worked += h.stack.getDestroySpeed(state) / Math.max(.05F, hard) / 30;
        if (h.now() - h.doingAt > 9 || h.doing != FarHand.Doing.SWINGS) { h.does(FarHand.Doing.SWINGS, Vec3.atCenterOf(pos), null, 12); KineticMoves.sound(p, Vec3.atCenterOf(pos), state.getSoundType(p.level(), pos, p).getHitSound(), .5F, .8F); }
        p.serverLevel().destroyBlockProgress(-1000 - p.getId() * 8 - h.slot, pos, Math.min(9, (int) (h.worked * 10)));
        if (h.worked >= 1) { breaks(h, pos); rests(h); }
        return true;
    }
    static void rests(FarHand h) {
        if (h.works == null) return;
        h.owner.serverLevel().destroyBlockProgress(-1000 - h.owner.getId() * 8 - h.slot, h.works, -1);
        h.works = null; h.worked = 0;
    }
    private static void breaks(FarHand h, BlockPos pos) {
        ServerPlayer p = h.owner;
        ServerLevel level = p.serverLevel();
        BlockState state = level.getBlockState(pos);
        working = true;
        try {
            if (state.isAir() || !WorldMutationPolicy.canEdit(p, level, pos)) return;
            var be = level.getBlockEntity(pos);
            if (!p.hasInfiniteMaterials() && (!state.requiresCorrectToolForDrops() || h.stack.isCorrectToolForDrops(state))) Block.dropResources(state, level, pos, be, p, h.stack);
            level.levelEvent(2001, pos, Block.getId(state));
            // A row of wheat's a row of wheat: it puts the seed back.
            if (state.getBlock() instanceof CropBlock crop && h.stack.getItem() instanceof HoeItem) level.setBlock(pos, crop.getStateForAge(0), 3);
            else level.removeBlock(pos, false);
        } finally { working = false; }
        wears(h);
        Fingers.did(p, .01);
    }
    private static void wears(FarHand h) {
        h.stack.hurtAndBreak(1, h.owner.serverLevel(), h.owner, item -> KineticMoves.sound(h.owner, h.at, SoundEvents.ITEM_BREAK, .8F, 1));
        if (h.stack.isEmpty()) FarHands.open(h);
    }
}

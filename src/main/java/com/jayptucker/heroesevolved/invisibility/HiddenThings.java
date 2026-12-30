package com.jayptucker.heroesevolved.invisibility;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.effects.WorldMutationPolicy;
import com.jayptucker.heroesevolved.styles.Piece;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.vehicle.VehicleEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * A chest, a door, a cart or a trap that isn't there. Nothing in the world changes: whoever isn't a friend is told there's a barrier
 * where it is (nothing at all, for something you can walk through), so what they walk into is still there. A hand on it finds it.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class HiddenThings {
    static final int TICKS = 600, MOST = 4;
    static final double REACH = 5;
    private record Thing(ServerPlayer owner, ServerLevel level, BlockPos at, long until) {}
    private static final List<Thing> ALL = new ArrayList<>();
    private HiddenThings() {}

    /** What they'd hide: a block they may open, or a cart or a boat. */
    static Object aim(ServerPlayer p) {
        Vec3 eye = p.getEyePosition(), end = eye.add(p.getLookAngle().scale(REACH));
        HitResult wall = p.level().clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
        var cart = ProjectileUtil.getEntityHitResult(p, eye, wall.getLocation(), p.getBoundingBox().inflate(REACH), e -> (e instanceof VehicleEntity || e instanceof net.minecraft.world.entity.item.ItemEntity) && !(e instanceof Projectile), REACH * REACH);
        if (cart != null) return cart.getEntity();
        if (wall.getType() == HitResult.Type.MISS || !(wall instanceof net.minecraft.world.phys.BlockHitResult hit)) return null;
        BlockPos at = hit.getBlockPos();
        return mayTouch(p, at) && thing(p.serverLevel(), at) ? at : null;
    }
    /** Something somebody put there to be used: never a wall, or half a hill. */
    private static boolean thing(ServerLevel level, BlockPos at) {
        BlockState s = level.getBlockState(at);
        Block b = s.getBlock();
        return !s.isAir() && !s.is(Blocks.BARRIER) && (s.hasBlockEntity() || b instanceof DoorBlock || b instanceof net.minecraft.world.level.block.TrapDoorBlock || b instanceof net.minecraft.world.level.block.FenceGateBlock
                || b instanceof net.minecraft.world.level.block.LadderBlock || b instanceof net.minecraft.world.level.block.TntBlock || b instanceof net.minecraft.world.level.block.TripWireHookBlock || s.isSignalSource() || b instanceof net.minecraft.world.level.block.BaseRailBlock
                || b instanceof net.minecraft.world.level.block.CraftingTableBlock || b instanceof net.minecraft.world.level.block.AnvilBlock || b instanceof net.minecraft.world.level.block.TorchBlock || b instanceof net.minecraft.world.level.block.LanternBlock);
    }
    /** Theirs to use: they could open it with their own hand. */
    static boolean mayTouch(ServerPlayer p, BlockPos at) {
        return p.serverLevel().hasChunkAt(at) && WorldMutationPolicy.mayUse(p, p.serverLevel(), at)
                && !(p.level().getBlockEntity(at) instanceof BaseContainerBlockEntity locked && !locked.canOpen(p));
    }
    static boolean hide(ServerPlayer p) {
        Object what = aim(p);
        if (what == null) return ForceMoves.refuse(p, "invisibility.heroesevolved.nothing_to_hide");
        ForceMoves.pose(p, ArmPose.FORCE_QUIET, 16);
        ServerLevel level = p.serverLevel();
        if (what instanceof Entity e) {
            if (InvisibilityService.isHidden(e)) InvisibilityService.unhide(e); else InvisibilityService.hide(e, TICKS);
            return true;
        }
        BlockPos at = (BlockPos) what;
        Thing had = at(level, at);
        if (had != null) { if (had.owner == p) show(had); return true; }
        while (ALL.stream().filter(t -> t.owner == p).count() >= MOST) show(ALL.stream().filter(t -> t.owner == p).findFirst().orElseThrow());
        Thing t = new Thing(p, level, at.immutable(), ForceFieldService.now(p) + TICKS);
        ALL.add(t);
        tell(t);
        Vec3 c = Vec3.atCenterOf(at);
        ForceFieldService.show(p, Piece.FORCE_HIDDEN, c, c, TICKS / 20F, null, true);
        ForceMoves.sound(p, c, SoundEvents.ILLUSIONER_PREPARE_MIRROR, .5F, 1.7F);
        return true;
    }
    /** A door and a double chest go whole. */
    private static List<BlockPos> whole(Thing t) {
        BlockState s = t.level.getBlockState(t.at);
        if (s.hasProperty(DoorBlock.HALF)) return List.of(t.at, s.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER ? t.at.above() : t.at.below());
        if (s.getBlock() instanceof net.minecraft.world.level.block.ChestBlock && s.getValue(net.minecraft.world.level.block.ChestBlock.TYPE) != net.minecraft.world.level.block.state.properties.ChestType.SINGLE)
            return List.of(t.at, t.at.relative(net.minecraft.world.level.block.ChestBlock.getConnectedDirection(s)));
        return List.of(t.at);
    }
    private static Thing at(ServerLevel level, BlockPos at) { for (Thing t : ALL) if (t.level == level && whole(t).contains(at)) return t; return null; }
    public static boolean hidden(ServerLevel level, BlockPos at) { return !ALL.isEmpty() && at(level, at) != null; }

    private static void send(ServerPlayer v, BlockPos at, BlockState s) {
        if (v.connection != null) v.connection.send(new ClientboundBlockUpdatePacket(at, s));
    }
    private static void tell(Thing t) {
        if (!t.level.hasChunkAt(t.at)) return;
        for (ServerPlayer v : t.level.players()) {
            if (ForceFieldService.friend(t.owner, v) || v.blockPosition().distSqr(t.at) > 96 * 96) continue;
            for (BlockPos at : whole(t)) send(v, at, t.level.getBlockState(at).getCollisionShape(t.level, at).isEmpty() ? Blocks.AIR.defaultBlockState() : Blocks.BARRIER.defaultBlockState());
        }
    }
    /** Found, or forgotten about: there it is. */
    private static void show(Thing t) {
        ALL.remove(t);
        if (!t.level.hasChunkAt(t.at)) return;
        for (ServerPlayer v : t.level.players()) for (BlockPos at : whole(t)) {
            send(v, at, t.level.getBlockState(at));
            var be = t.level.getBlockEntity(at);
            if (be != null && v.connection != null && be.getUpdatePacket() != null) v.connection.send(be.getUpdatePacket());
        }
    }
    private static boolean found(Entity by, BlockPos at) {
        if (ALL.isEmpty() || !(by instanceof ServerPlayer p)) return false;
        Thing t = at(p.serverLevel(), at);
        if (t == null || ForceFieldService.friend(t.owner, p)) return false;
        ForceMoves.show(t.owner, Piece.FORCE_SMACK, Vec3.atCenterOf(at), p.getEyePosition(), .6, null);
        ForceMoves.sound(t.owner, Vec3.atCenterOf(at), SoundEvents.AMETHYST_BLOCK_HIT, 1, 1.3F);
        show(t);
        return true;
    }
    @SubscribeEvent(priority = EventPriority.HIGH) public static void opened(PlayerInteractEvent.RightClickBlock event) { if (found(event.getEntity(), event.getPos())) event.setCanceled(true); }
    @SubscribeEvent(priority = EventPriority.HIGH) public static void struck(PlayerInteractEvent.LeftClickBlock event) { if (found(event.getEntity(), event.getPos())) event.setCanceled(true); }
    @SubscribeEvent public static void broken(BlockEvent.BreakEvent event) {
        if (ALL.isEmpty() || !(event.getLevel() instanceof ServerLevel level)) return;
        Thing t = at(level, event.getPos());
        if (t != null) show(t);
    }
    static void tick(long time) {
        if (ALL.isEmpty()) return;
        for (Thing t : List.copyOf(ALL)) {
            if (time >= t.until || t.owner.isRemoved() || t.level.hasChunkAt(t.at) && t.level.getBlockState(t.at).isAir()) show(t);
            // Whoever comes along since, and whatever told them the block again.
            else if (time % 40 == 0) tell(t);
        }
    }
    static void forget(ServerPlayer p) { for (Thing t : List.copyOf(ALL)) if (t.owner == p) show(t); }
    static void clear() { ALL.clear(); }
}

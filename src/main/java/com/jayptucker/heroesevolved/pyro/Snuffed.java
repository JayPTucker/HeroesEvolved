package com.jayptucker.heroesevolved.pyro;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.effects.WorldMutationPolicy;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RedstoneTorchBlock;
import net.minecraft.world.level.block.RedstoneWallTorchBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Torches, campfires, candles and fires breathed in: they go dark like anybody else, and any fire opens them. Nothing is lost:
 * whatever had a flame gets it back when it opens, when it has waited too long, and when its firebender leaves.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Snuffed {
    /** Changes nobody next to it hears about, so an unlit torch isn't asked whether it should light. */
    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    static final int MOST = 48, GROUP = 6;

    private static final class Out {
        final ServerPlayer owner; final ServerLevel level; final BlockPos pos; final BlockState lit, dark; final long until;
        /** Went out with the rest of a room: it comes back without a burst. */
        boolean room;
        int opens = -1;
        Out(ServerPlayer owner, BlockPos pos, BlockState lit, BlockState dark, long until) {
            this.owner = owner; this.level = owner.serverLevel(); this.pos = pos; this.lit = lit; this.dark = dark; this.until = until;
        }
        GlobalPos key() { return GlobalPos.of(level.dimension(), pos); }
    }
    private static final Map<GlobalPos, Out> DARK = new LinkedHashMap<>();

    private Snuffed() {}

    /** What {@code state} looks like without its flame, or null if it has none to take. */
    private static BlockState dark(BlockState state) {
        if (state.is(Blocks.TORCH) || state.is(Blocks.SOUL_TORCH)) return Blocks.REDSTONE_TORCH.defaultBlockState().setValue(RedstoneTorchBlock.LIT, false);
        if (state.is(Blocks.WALL_TORCH) || state.is(Blocks.SOUL_WALL_TORCH))
            return Blocks.REDSTONE_WALL_TORCH.defaultBlockState().setValue(RedstoneWallTorchBlock.LIT, false).setValue(RedstoneWallTorchBlock.FACING, state.getValue(WallTorchBlock.FACING));
        if (state.is(BlockTags.FIRE)) return Blocks.AIR.defaultBlockState();
        if ((state.is(BlockTags.CAMPFIRES) || state.is(BlockTags.CANDLES)) && state.hasProperty(BlockStateProperties.LIT) && state.getValue(BlockStateProperties.LIT))
            return state.setValue(BlockStateProperties.LIT, false);
        return null;
    }
    static boolean alight(BlockState state) { return dark(state) != null; }

    /** The flame they look at, on a block. */
    static BlockPos aimed(ServerPlayer p) {
        Vec3 eye = p.getEyePosition();
        BlockHitResult hit = p.serverLevel().clip(new ClipContext(eye, eye.add(p.getLookAngle().scale(PyroGeometry.SNATCH)), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
        return hit.getType() == HitResult.Type.BLOCK && alight(p.serverLevel().getBlockState(hit.getBlockPos())) ? hit.getBlockPos() : null;
    }

    /** Takes the flame off each of these; how many went dark. */
    static int starve(ServerPlayer p, List<BlockPos> flames) { return starve(p, flames, false); }
    private static int starve(ServerPlayer p, List<BlockPos> flames, boolean room) {
        int n = 0;
        ServerLevel level = p.serverLevel();
        Vec3 mouth = Embers.mouth(p);
        for (BlockPos at : flames) {
            BlockPos pos = at.immutable();
            if (DARK.size() >= 512) break;
            if (!WorldMutationPolicy.mayAffect(p, level, pos)) continue;
            BlockState lit = level.getBlockState(pos), dark = dark(lit);
            if (dark == null) continue;
            boolean fire = lit.is(BlockTags.FIRE);
            // A fire keeps only where there is something under it to smoulder; anywhere else it is simply out.
            boolean keeps = !fire || fuelled(level, pos);
            boolean slow = !fire && !lit.is(BlockTags.CANDLES) || coal(level, pos);
            level.setBlock(pos, dark, fire ? Block.UPDATE_ALL : QUIET);
            if (keeps) {
                Out o = new Out(p, pos, lit, dark, level.getGameTime() + (room || slow ? PyroGeometry.COAL_OUT : PyroGeometry.OUT));
                o.room = room;
                DARK.put(o.key(), o);
            }
            if (n++ < 8) PyroMoves.show(p, Piece.PYRO_STARVE, Vec3.atCenterOf(pos), mouth, .5, p);
        }
        if (n > 0) PyroMoves.sound(p, mouth, SoundEvents.FIRE_EXTINGUISH, .5F, .8F);
        return n;
    }
    private static boolean fuelled(ServerLevel level, BlockPos pos) {
        for (Direction d : Direction.values()) if (level.getBlockState(pos.relative(d)).ignitedByLava() || coal(level, pos)) return true;
        return false;
    }
    private static boolean coal(ServerLevel level, BlockPos pos) { return level.getBlockState(pos.below()).is(net.neoforged.neoforge.common.Tags.Blocks.STORAGE_BLOCKS_COAL); }

    /** The breath in, over blocks: every flame in front of them. In a room with six or more, all of the room. */
    static void breathe(ServerPlayer p, Vec3 mouth, Vec3 aim, double reach, boolean round) {
        ServerLevel level = p.serverLevel();
        List<BlockPos> found = new ArrayList<>();
        int r = (int) Math.ceil(reach);
        for (BlockPos pos : BlockPos.withinManhattan(BlockPos.containing(mouth), r, 5, r)) {
            if (found.size() >= MOST) break;
            Vec3 d = Vec3.atCenterOf(pos).subtract(mouth);
            if (d.lengthSqr() > reach * reach || !level.hasChunkAt(pos) || !alight(level.getBlockState(pos))) continue;
            double along = d.dot(aim);
            if (!round && (along < 0 || d.subtract(aim.scale(along)).length() > along * .6 + 1)) continue;
            found.add(pos.immutable());
        }
        if (found.isEmpty()) return;
        List<BlockPos> room = room(p, mouth);
        if (room.size() >= GROUP && com.jayptucker.heroesevolved.newpower.Techniques.find(p, com.jayptucker.heroesevolved.ability.registry.ModAbilities.PYROKINESIS_ID, "lights_please")) starve(p, room, true);
        else starve(p, found);
    }
    /** Every torch and candle of a closed room, or nothing out of doors. */
    private static List<BlockPos> room(ServerPlayer p, Vec3 mouth) {
        List<BlockPos> out = new ArrayList<>();
        if (!Dragon.indoors(p, BlockPos.containing(mouth))) return out;
        ServerLevel level = p.serverLevel();
        for (BlockPos pos : BlockPos.withinManhattan(BlockPos.containing(mouth), 12, 6, 12)) {
            if (out.size() >= MOST || !level.hasChunkAt(pos)) continue;
            BlockState state = level.getBlockState(pos);
            if (alight(state) && !state.is(BlockTags.FIRE)) out.add(pos.immutable());
        }
        return out;
    }

    // ---- Air again

    static boolean open(ServerPlayer p, BlockPos pos) {
        Out o = DARK.get(GlobalPos.of(p.level().dimension(), pos));
        if (o == null || o.owner != p) return false;
        opened(o);
        return true;
    }
    private static void opened(Out o) {
        if (o.room) { room(o); return; }
        restore(o);
        Vec3 at = Vec3.atBottomCenterOf(o.pos);
        Embers.blast(o.owner, at, PyroGeometry.BURST_RADIUS * Embers.confined(o.level, Vec3.atCenterOf(o.pos)), 5, PyroService.isBlue(o.owner), null);
    }
    /** Lights, Please: they come back one after another, the nearest first. */
    private static void room(Out first) {
        int n = 0;
        for (Out o : DARK.values().stream().filter(o -> o.owner == first.owner && o.level == first.level && o.room && o.opens < 0)
                .sorted(java.util.Comparator.comparingDouble(o -> o.pos.distSqr(first.pos))).toList()) o.opens = 1 + 3 * n++;
    }
    private static void restore(Out o) {
        DARK.remove(o.key(), o);
        if (!o.level.getBlockState(o.pos).is(o.dark.getBlock())) return;
        if (o.lit.is(BlockTags.FIRE)) { if (PyroService.worldFireAllowed(o.owner, o.level) && o.lit.canSurvive(o.level, o.pos)) o.level.setBlock(o.pos, o.lit, Block.UPDATE_ALL); return; }
        o.level.setBlock(o.pos, o.lit, QUIET);
        PyroMoves.sound(o.owner, Vec3.atCenterOf(o.pos), SoundEvents.FLINTANDSTEEL_USE, .3F, 1.2F);
    }

    static void touched(ServerPlayer owner, Vec3 at, double radius) {
        if (DARK.isEmpty()) return;
        for (Out o : DARK.values()) if (o.owner == owner && o.level == owner.level() && o.opens < 0 && Vec3.atCenterOf(o.pos).distanceToSqr(at) < (radius + .8) * (radius + .8)) o.opens = o.room ? 2 : PyroGeometry.LINK;
    }
    static void openCone(ServerPlayer p, Vec3 mouth, Vec3 aim, double reach) {
        for (Out o : List.copyOf(DARK.values())) {
            if (o.owner != p || o.level != p.level() || o.opens >= 0) continue;
            Vec3 d = Vec3.atCenterOf(o.pos).subtract(mouth);
            double along = d.dot(aim);
            if (along > 0 && along < reach + 1 && d.subtract(aim.scale(along)).length() < 1 + along * .2) { opened(o); if (o.room) return; }
        }
    }

    static void tick(MinecraftServer server) {
        for (Out o : List.copyOf(DARK.values())) {
            if (!DARK.containsKey(o.key()) || !o.level.hasChunkAt(o.pos)) continue;
            if (o.opens > 0 && --o.opens == 0) { if (o.room) restore(o); else opened(o); continue; }
            BlockState now = o.level.getBlockState(o.pos);
            if (!now.equals(o.dark)) {
                // Something else is there now; or redstone woke an unlit torch, which is no torch of ours to power.
                if (now.is(o.dark.getBlock()) && !o.lit.is(BlockTags.FIRE)) o.level.setBlock(o.pos, o.dark, QUIET); else DARK.remove(o.key());
                continue;
            }
            if (o.level.getGameTime() < o.until) { if (o.level.getGameTime() % 20 == 0 && !o.room) PyroMoves.show(o.owner, Piece.PYRO_SMOULDER, Vec3.atCenterOf(o.pos), Vec3.atCenterOf(o.pos), .5, null); continue; }
            // A torch lights itself again; a fire that waited too long is out for good.
            if (o.lit.is(BlockTags.FIRE)) DARK.remove(o.key()); else restore(o);
        }
    }

    /** Breaking one gives back the torch it was. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void broken(BlockEvent.BreakEvent event) {
        if (DARK.isEmpty() || !(event.getLevel() instanceof ServerLevel level)) return;
        Out o = DARK.get(GlobalPos.of(level.dimension(), event.getPos()));
        if (o == null || o.lit.is(BlockTags.FIRE)) return;
        restore(o);
        event.setCanceled(true);
    }

    static int count(ServerPlayer p) { return (int) DARK.values().stream().filter(o -> o.owner == p).count(); }
    static void forget(ServerPlayer p) { for (Out o : List.copyOf(DARK.values())) if (o.owner == p) back(o); }
    static void clear() { for (Out o : List.copyOf(DARK.values())) back(o); DARK.clear(); }
    private static void back(Out o) { if (o.lit.is(BlockTags.FIRE)) DARK.remove(o.key()); else restore(o); }
}

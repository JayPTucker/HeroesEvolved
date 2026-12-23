package com.jayptucker.heroesevolved.story.claire;

import com.jayptucker.heroesevolved.company.Camp;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.wither.WitherArena;
import com.jayptucker.heroesevolved.wither.WitherGeometry;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

import static com.jayptucker.heroesevolved.story.claire.SignalGeometry.*;

/**
 * The near end of the cut Sylar took Claire through (docs/claire.md, "Her call"; {@link SignalGeometry} for what it is and
 * its numbers). It shows itself during her call as a crack in the air, somewhere a short walk from whoever held the second
 * he cut; cracks a little further with every tick of its clock; and breaks as her radio screams, so that it stands open on
 * the call's last beat, when {@link ClaireStory} makes it the Wither's way in.
 *
 * <p>Its place is picked by walking: every cell someone could reach on foot from that player is flooded, and one of them is
 * drawn at random ({@link #find}). So it is never behind a wall, over a drop or out at sea when there is land.</p>
 */
final class SignalCrack {
    /** Where it is, and which way it faces: not saved, for a restart mid-call picks another. */
    record Spot(ServerLevel level, Vec3 ground, float facing) {}

    /** The most cells flooded, and the most of them looked at closely, for one place. */
    private static final int MOST_CELLS = 9000, MOST_LOOKED_AT = 160;
    /** Further than this from whoever it is for, it is left behind and another opens. */
    private static final double LEFT = FAR * 2.5;

    private static @Nullable Spot spot;
    /** The tick of the call it opened on. */
    private static long since;

    private SignalCrack() {}

    static void forget() { spot = null; }

    /** Where it is now, while the call is on the air and it has shown itself. */
    static @Nullable Spot spot() { return spot; }

    // ------------------------------------------------------------------
    // During the call
    // ------------------------------------------------------------------

    /** Every tick of the call, {@code age} ticks in, beside {@code by}. Nothing while a breach already stands open: she is in that fight. */
    static void tick(MinecraftServer server, @Nullable ServerPlayer by, long age) {
        if (age < CRACK || age >= ClaireStory.CALL_TICKS) return;
        if (by == null || WitherArena.busy(server)) { forget(); return; }
        if (spot == null || strayed(spot, by)) {
            spot = place(by);
            since = age;
            appear(by);
        }
        Vec3 middle = middle(spot.ground), front = middle.add(WitherGeometry.forward(spot.facing));
        long shown = age - since;
        if (age < BREAK) {
            // Its age goes with it, so someone who comes near late sees it as cracked as it is.
            if (shown % 10 == 0) SetPiecePayload.sendSeeded(spot.level, Piece.SIGNAL_CRACK, middle, front, 1, null, 0, (int) (age - CRACK));
            if ((age - CRACK) % 20 == 0) {
                float k = (age - CRACK) / (float) (BREAK - CRACK);
                sound(middle, SoundEvents.NOTE_BLOCK_HAT.value(), 1.6F, .7F + .3F * k);
                sound(middle, SoundEvents.AMETHYST_CLUSTER_BREAK, 1F + k, .55F + .35F * k);
            }
        } else breaking((int) (age - BREAK), middle, front);
        if (shown % 10 == 0) SetPiecePayload.sendSeeded(spot.level, Piece.SIGNAL_THREAD, middle, by.position(), 1, by, 0, (int) shown);
    }

    /** It breaks, {@code t} ticks in. */
    private static void breaking(int t, Vec3 middle, Vec3 front) {
        if (t == 0) {
            SetPiecePayload.sendSeeded(spot.level, Piece.SIGNAL_BREAK, middle, front, 1, null, 0, 0);
            sound(middle, SoundEvents.BELL_BLOCK, 3F, .5F);
            sound(middle, SoundEvents.SCULK_SHRIEKER_SHRIEK, 1.6F, 1.7F);
        } else if (t == BURST) {
            sound(middle, SoundEvents.GLASS_BREAK, 3F, .5F);
            sound(middle, SoundEvents.AMETHYST_BLOCK_BREAK, 3F, .5F);
            sound(middle, SoundEvents.TRIDENT_THUNDER.value(), 1.2F, 1.4F);
            push();
        } else if (t == DRAWN) {
            sound(middle, SoundEvents.PORTAL_TRIGGER, 2.5F, .6F);
        } else if (t == OPEN - 4) {
            sound(middle, SoundEvents.WARDEN_HEARTBEAT, 3F, .5F);
        }
    }

    /** Whoever stands close as it bursts is pushed back from it, unhurt, so nobody is standing in the way in as it opens. */
    private static void push() {
        for (ServerPlayer p : List.copyOf(spot.level.players())) {
            Vec3 away = p.position().subtract(spot.ground);
            if (p.isSpectator() || away.horizontalDistance() > PUSH || Math.abs(away.y) > PUSH) continue;
            away = away.multiply(1, 0, 1);
            away = away.lengthSqr() < 1e-3 ? WitherGeometry.forward(spot.facing) : away.normalize();
            p.setDeltaMovement(away.scale(.85).add(0, .25, 0));
            p.hurtMarked = true;
            p.connection.send(new ClientboundSetEntityMotionPacket(p));
        }
    }

    /** It is there: everyone near enough to see it is told which way to look. */
    private static void appear(ServerPlayer by) {
        for (ServerPlayer p : ClaireStory.listeners(by.getServer())) {
            if (p.level() != spot.level || p.position().distanceToSqr(spot.ground) > 96 * 96) continue;
            p.sendSystemMessage(Component.translatable("story.heroesevolved.claire.call.crack", Camp.direction(p.position(), spot.ground))
                    .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        }
        sound(middle(spot.ground), SoundEvents.GLASS_BREAK, 2F, .6F);
    }

    private static void sound(Vec3 at, SoundEvent sound, float volume, float pitch) {
        spot.level.playSound(null, at.x, at.y, at.z, sound, SoundSource.AMBIENT, volume, pitch);
    }

    /** The call is over: where it broke open beside {@code by}, or a place for it now if it never showed itself. */
    static Spot take(ServerPlayer by) {
        Spot taken = spot == null || strayed(spot, by) ? place(by) : spot;
        forget();
        return taken;
    }

    /** They have gone to another world or a long way off, or its ground is unloaded. */
    private static boolean strayed(Spot s, ServerPlayer by) {
        return s.level != by.level() || by.position().subtract(s.ground).horizontalDistance() > LEFT || !s.level.hasChunkAt(BlockPos.containing(s.ground));
    }

    // ------------------------------------------------------------------
    // Where
    // ------------------------------------------------------------------

    private static Spot place(ServerPlayer by) {
        ServerLevel level = by.serverLevel();
        Vec3 ground = find(level, by, level.random);
        // Nowhere to walk to at all: in front of them, as near as it must be.
        if (ground == null) ground = inFront(level, by);
        Vec3 d = by.position().subtract(ground);
        return new Spot(level, ground, (float) Math.toDegrees(Math.atan2(-d.x, d.z)));
    }

    /** In front of {@code p}, as far as {@link SignalGeometry#INDOORS} or as the room goes: never through a wall, where they couldn't reach it. */
    static Vec3 inFront(ServerLevel level, ServerPlayer p) {
        Vec3 look = p.getLookAngle().multiply(1, 0, 1), eye = p.getEyePosition();
        look = look.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : look.normalize();
        Vec3 found = p.position().add(look.scale(2));
        for (double d = 2; d <= INDOORS; d += .5) {
            Vec3 ground = p.position().add(look.scale(d));
            AABB door = new AABB(ground.x - .6, ground.y + .2, ground.z - .6, ground.x + .6, ground.y + 2, ground.z + .6);
            if (!level.hasChunkAt(BlockPos.containing(ground)) || !level.noCollision(p, door)
                    || level.clip(new ClipContext(eye, ground.add(0, 1.2, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() != HitResult.Type.MISS) break;
            found = ground;
        }
        return found;
    }

    /**
     * Somewhere for it, at random among the places {@code by} could walk to between {@link SignalGeometry#NEAR} and
     * {@link SignalGeometry#FAR} blocks off and clear of everyone else: on dry land and under the open sky if there is any,
     * with room for all of it, and in sight. Where there is no such place, nearer; null where there is none at all.
     */
    static @Nullable Vec3 find(ServerLevel level, ServerPlayer by, RandomSource random) {
        List<BlockPos> cells = walk(level, by.blockPosition());
        Vec3 far = pick(level, by, cells, NEAR, FAR, random);
        return far != null ? far : pick(level, by, cells, CLOSE, NEAR, random);
    }

    private static @Nullable Vec3 pick(ServerLevel level, ServerPlayer by, List<BlockPos> cells, double from, double to, RandomSource random) {
        List<BlockPos> fit = new ArrayList<>();
        for (BlockPos cell : cells) {
            double d = Vec3.atBottomCenterOf(cell).subtract(by.position()).horizontalDistance();
            if (d >= from && d <= to && clear(level, by, cell)) fit.add(cell);
        }
        Vec3 best = null;
        int least = Integer.MAX_VALUE;
        for (int looked = 0; looked < MOST_LOOKED_AT && !fit.isEmpty() && least > 0; looked++) {
            // One drawn at random, and taken out of the hat.
            int i = random.nextInt(fit.size());
            BlockPos cell = fit.get(i);
            fit.set(i, fit.getLast());
            fit.removeLast();
            Vec3 ground = new Vec3(cell.getX() + .5, cell.getY() + floor(level, cell), cell.getZ() + .5);
            if (!level.noCollision(box(ground, .6, 3.6))) continue;
            int wrong = (dry(level, cell) ? 0 : 8) + (level.canSeeSky(cell) ? 0 : 4) + (level.noCollision(box(ground, W, LIFT + H)) ? 0 : 2)
                    + (seen(level, by, ground) ? 0 : 1);
            if (wrong < least) { least = wrong; best = ground; }
        }
        return best;
    }

    private static AABB box(Vec3 ground, double half, double high) {
        return new AABB(ground.x - half, ground.y + .2, ground.z - half, ground.x + half, ground.y + high, ground.z + half);
    }

    private static boolean clear(ServerLevel level, ServerPlayer by, BlockPos cell) {
        for (ServerPlayer p : level.players())
            if (p != by && !p.isSpectator() && p.position().distanceToSqr(Vec3.atBottomCenterOf(cell)) < CLEAR * CLEAR) return false;
        return true;
    }

    private static boolean seen(ServerLevel level, ServerPlayer by, Vec3 ground) {
        return level.clip(new ClipContext(by.getEyePosition(), middle(ground), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, CollisionContext.empty()))
                .getType() == HitResult.Type.MISS;
    }

    /** Every cell someone could walk to from {@code from} without a jump higher than a block or a drop deeper than three. */
    static List<BlockPos> walk(ServerLevel level, BlockPos from) {
        BlockPos start = below(level, from);
        if (start == null) return List.of();
        LongOpenHashSet known = new LongOpenHashSet();
        ArrayDeque<BlockPos> next = new ArrayDeque<>();
        List<BlockPos> out = new ArrayList<>();
        known.add(start.asLong());
        next.add(start);
        while (!next.isEmpty() && out.size() < MOST_CELLS) {
            BlockPos at = next.poll();
            out.add(at);
            for (Direction way : Direction.Plane.HORIZONTAL) {
                BlockPos side = at.relative(way);
                double dx = side.getX() - from.getX(), dz = side.getZ() - from.getZ();
                if (dx * dx + dz * dz > FAR * FAR || !level.hasChunkAt(side) || !level.getWorldBorder().isWithinBounds(side)) continue;
                for (int dy = 1; dy >= -3; dy--) {
                    BlockPos to = side.above(dy);
                    if (!stands(level, to)) continue;
                    // Up a step needs room over your head here; down one, room to walk out over it.
                    boolean room = dy > 0 ? passable(level, at.above(2)) : dy == 0 || passable(level, side) && passable(level, side.above());
                    if (room && known.add(to.asLong())) next.add(to);
                    break;
                }
            }
        }
        return out;
    }

    /** The first cell under {@code from} to stand in: someone flying gets the land they are over. */
    private static @Nullable BlockPos below(ServerLevel level, BlockPos from) {
        // Under water, the surface over them.
        while (level.getFluidState(from).is(FluidTags.WATER) && passable(level, from.above()) && from.getY() < level.getMaxBuildHeight()) from = from.above();
        for (BlockPos at = from.above(); at.getY() > level.getMinBuildHeight(); at = at.below()) if (stands(level, at)) return at;
        return null;
    }

    /** Whether someone can stand (or swim) with their feet in {@code at}: something under them, room for them, and nothing burning. */
    private static boolean stands(ServerLevel level, BlockPos at) {
        BlockPos under = at.below();
        BlockState feet = level.getBlockState(at), floor = level.getBlockState(under);
        if (feet.getFluidState().is(FluidTags.LAVA) || floor.getFluidState().is(FluidTags.LAVA)) return false;
        if (!passable(level, at.above())) return false;
        double own = floor(level, at);
        if (!passable(level, at)) return own > 0 && own <= .5625;
        VoxelShape shape = floor.getCollisionShape(level, under);
        double top = shape.isEmpty() ? 0 : shape.max(Direction.Axis.Y);
        return top >= .8 && top <= 1 || floor.getFluidState().is(FluidTags.WATER);
    }

    private static boolean passable(ServerLevel level, BlockPos at) {
        BlockState s = level.getBlockState(at);
        return s.getBlock() instanceof DoorBlock || s.getBlock() instanceof FenceGateBlock || s.getBlock() instanceof TrapDoorBlock
                || s.getCollisionShape(level, at).isEmpty();
    }

    private static boolean dry(ServerLevel level, BlockPos at) {
        return level.getFluidState(at).isEmpty() && level.getFluidState(at.below()).isEmpty();
    }

    /** The height of what is underfoot inside the cell itself (a slab, a carpet), above its bottom. */
    private static double floor(ServerLevel level, BlockPos at) {
        BlockState s = level.getBlockState(at);
        if (s.getBlock() instanceof DoorBlock || s.getBlock() instanceof FenceGateBlock || s.getBlock() instanceof TrapDoorBlock) return 0;
        VoxelShape shape = s.getCollisionShape(level, at);
        return shape.isEmpty() ? 0 : shape.max(Direction.Axis.Y);
    }
}

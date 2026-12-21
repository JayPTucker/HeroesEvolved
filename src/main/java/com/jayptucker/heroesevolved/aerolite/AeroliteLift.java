package com.jayptucker.heroesevolved.aerolite;

import com.jayptucker.heroesevolved.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * The lift: a Block of Aerolite carries whatever stands in the open air above it gently up, {@link #REACH_PER_BLOCK}
 * blocks for each block of Aerolite stacked in the column, to {@link #MAX_REACH}, and holds it at the top so it can
 * step off. Sneak sinks instead. Nothing takes fall damage while over one.
 *
 * <p>One question, one place: {@link #top} answers "is this point over a lift, and how high does it carry?" for the
 * player's motion (client), their fall (both sides), item entities ({@link AeroliteEvents}, {@link AeroliteFloat}),
 * the motes ({@link AeroliteMotes}) and Jade. The scan is a single column of block reads down from the feet, at most
 * {@link #MAX_REACH} + 1 long, and runs only for players and item entities.</p>
 *
 * <p>Players move on their own client, so {@link #carry} runs there for the local player (client/aerolite); the
 * server only clears the fall and excuses the floating kick (ability/Airborne).</p>
 */
public final class AeroliteLift {
    /** Blocks of lift for each block of Aerolite in the column, and the most any column gives. */
    public static final int REACH_PER_BLOCK = 6, MAX_REACH = 48;
    /** The column's own height that matters: more blocks than this add nothing. */
    public static final int MAX_STACK = MAX_REACH / REACH_PER_BLOCK;
    /** The climb, in blocks a tick, and the sink while Sneak is held. */
    public static final double SPEED = 0.25, SINK = 0.12;
    /** How much of the way to the wanted speed each tick closes: the ease in and out. */
    public static final double EASE = 0.3;
    /** How quickly the climb slows near the top: the wanted speed is the distance left times this, up to {@link #SPEED}. */
    public static final double SETTLE = 0.25;
    /** Something tossed a little above the top is drawn back down to it rather than dropped. */
    public static final double OVERSHOOT = 1.0;

    private AeroliteLift() {}

    /**
     * The height a lift carries things to, if {@code (x, y, z)} is in open air over one within its reach; NaN if not.
     * Open air means nothing to collide with and no fluid, all the way down to the top block of Aerolite.
     */
    public static double top(Level level, double x, double y, double z) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(Mth.floor(x), Mth.floor(y), Mth.floor(z));
        int floor = level.getMinBuildHeight();
        for (int i = 0; i <= MAX_REACH + 1 && pos.getY() >= floor; i++, pos.move(Direction.DOWN)) {
            if (!level.hasChunkAt(pos)) return Double.NaN;
            BlockState state = level.getBlockState(pos);
            if (state.is(ModBlocks.AEROLITE_BLOCK.get())) {
                double top = pos.getY() + 1 + reach(level, pos);
                return y <= top + OVERSHOOT ? top : Double.NaN;
            }
            if (!open(level, pos, state)) return Double.NaN;
        }
        return Double.NaN;
    }

    /** How far a column whose top block of Aerolite is at {@code top} lifts: six blocks a block, up to 48. */
    public static int reach(BlockGetter level, BlockPos top) {
        int stacked = 0;
        BlockPos.MutableBlockPos pos = top.mutable();
        while (stacked < MAX_STACK && level.getBlockState(pos).is(ModBlocks.AEROLITE_BLOCK.get())) {
            stacked++;
            pos.move(Direction.DOWN);
        }
        return Math.min(MAX_REACH, stacked * REACH_PER_BLOCK);
    }

    /** Air for a lift: nothing to stand on or bump into, and no water or lava. */
    public static boolean open(BlockGetter level, BlockPos pos, BlockState state) {
        return state.getFluidState().isEmpty() && state.getCollisionShape(level, pos).isEmpty();
    }

    /** Whether this entity is over a lift right now: no fall damage there. */
    public static boolean over(Entity entity) {
        return !Double.isNaN(top(entity.level(), entity.getX(), entity.getY(), entity.getZ()));
    }

    /** The climb wanted at {@code y} for a lift whose top is {@code top}: full speed, slowing as the top nears. */
    public static double wanted(double top, double y, boolean sinking) {
        if (sinking) return -SINK;
        return Mth.clamp((top - y) * SETTLE, -SPEED, SPEED);
    }

    /**
     * Carries a player one tick: their own client calls this for itself ({@code client/aerolite/AeroliteClient}).
     * Returns whether they were over a lift. A player in creative flight, gliding on an elytra, riding, or a spectator
     * is left alone.
     */
    public static boolean carry(Player player, boolean sinking) {
        if (player.isSpectator() || player.getAbilities().flying || player.isFallFlying() || player.isPassenger()) return false;
        double top = top(player.level(), player.getX(), player.getY(), player.getZ());
        if (Double.isNaN(top)) return false;
        Vec3 v = player.getDeltaMovement();
        // A player's motion is spent on this tick's move; gravity and drag come off after it. Undo them to find how fast
        // they really moved last tick, then ease from there toward the wanted climb.
        double moved = v.y / 0.98 + player.getGravity();
        double climb = moved + (wanted(top, player.getY(), sinking) - moved) * EASE;
        player.setDeltaMovement(v.x, climb, v.z);
        player.resetFallDistance();
        return true;
    }

    /**
     * Carries an item entity one tick, like a player: the server and each client run it from the entity's tick. An
     * item's gravity comes off before it moves, so it is added back; drifting is damped so it rises in the column.
     * Aerolite's own floating drops ({@link AeroliteFloat}) and anything another mod holds up without gravity are left
     * to themselves.
     */
    public static boolean carry(ItemEntity item) {
        if (item.isNoGravity() || AeroliteFloat.floats(item.getItem())) return false;
        double top = top(item.level(), item.getX(), item.getY(), item.getZ());
        if (Double.isNaN(top)) return false;
        Vec3 v = item.getDeltaMovement();
        double moved = v.y / 0.98;
        double climb = moved + (wanted(top, item.getY(), false) - moved) * EASE;
        item.setDeltaMovement(v.x * 0.9, climb + item.getGravity(), v.z * 0.9);
        return true;
    }
}

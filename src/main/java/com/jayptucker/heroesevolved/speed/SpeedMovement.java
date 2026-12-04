package com.jayptucker.heroesevolved.speed;

import com.jayptucker.heroesevolved.ability.service.PowerRules;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.*;

import java.util.function.UnaryOperator;

/** Shared client prediction/server collision, using server-synchronized eligibility. */
public final class SpeedMovement {
    private static final VoxelShape[] SURFACES = new VoxelShape[10];
    static {
        for (int i = 1; i <= 9; i++)
            SURFACES[i] = Shapes.box(0, 0, 0, 1, Math.min(1, i / 9.0 + .001), 1);
    }
    private SpeedMovement() {}

    /** The deepest drop a runner goes straight down instead of falling. */
    public static final double SNAP_DROP = 2.6;

    /**
     * How far a runner who has just run off an edge drops straight onto the ground below, or 0 when there is no
     * ground within {@link #SNAP_DROP} blocks (a real fall) or it is only a slab's lip (just walked).
     */
    public static double ledge(Player player) {
        var box = player.getBoundingBox();
        double free = 0;
        for (double d = .05; d <= SNAP_DROP; d += .05) {
            if (!player.level().noCollision(player, box.move(0, -d, 0))) return free < .5 ? 0 : free;
            free = d;
        }
        return 0;
    }

    /**
     * Treads one tick of a run may climb. Vanilla's step-up takes the first height that gets the body further and stops
     * there, so a walker climbs one tread a tick: a speedster running up stairs crawled up at half a block a tick
     * whatever their pace (a block on full-block steps), stumbling into every riser (Trello, December 2026).
     */
    public static final int MAX_TREADS = 8;

    /** A runner's move that stepped up a tread and still had ground to cover: a staircase, not a wall. */
    public static boolean shortOnStairs(Player player, Vec3 movement, Vec3 moved) {
        return moved.y > 1.0E-4 && movement.y <= 0 && player.onGround()
                && moved.horizontalDistanceSqr() < movement.horizontalDistanceSqr() * .99 - 1.0E-6
                && player.isSprinting() && !player.isShiftKeyDown() && accelerating(player);
    }

    /**
     * The rest of a runner's move up a staircase, one tread at a time: from where each step left them, the rest of the
     * move is collided again (with its own step-up), until it is all covered, a pass climbs nothing (a wall, or the top),
     * or {@link #MAX_TREADS} treads are climbed. {@code collide} is the entity's own collision for its box as it stands;
     * the box is moved along for each pass and put back after. Runs on both sides, so prediction and the server agree.
     */
    public static Vec3 climb(Player player, Vec3 movement, Vec3 moved, UnaryOperator<Vec3> collide) {
        double want = Math.sqrt(movement.horizontalDistanceSqr());
        Vec3 heading = new Vec3(movement.x, 0, movement.z).scale(1 / want);
        AABB start = player.getBoundingBox();
        Vec3 total = moved, pass = moved;
        try {
            for (int tread = 1; tread < MAX_TREADS; tread++) {
                double left = want - Math.sqrt(total.horizontalDistanceSqr());
                if (left < 1.0E-3 || pass.y <= 1.0E-4) break;
                player.setBoundingBox(start.move(total));
                pass = collide.apply(new Vec3(heading.x * left, movement.y, heading.z * left));
                if (pass.horizontalDistanceSqr() < 1.0E-6) break;
                total = total.add(pass);
            }
        } finally {
            player.setBoundingBox(start);
        }
        return total;
    }

    public static boolean accelerating(Player player) {
        var attribute = player.getAttribute(Attributes.MOVEMENT_SPEED);
        return player.isAlive() && !player.isSpectator() && !player.isPassenger() && !player.isFallFlying()
                && attribute != null && attribute.hasModifier(SpeedService.ACCELERATING)
                && (!(player instanceof ServerPlayer server) || SpeedService.active(server)
                    && SpeedService.awakened(server) && PowerRules.canAct(server));
    }

    public static boolean canAdjustSpeed(Player player) {
        return player.isSprinting() && !player.isShiftKeyDown() && accelerating(player);
    }

    public static VoxelShape waterSurface(BlockGetter level, BlockPos pos, FluidState fluid, CollisionContext context) {
        if (!(context instanceof EntityCollisionContext entityContext)
                || !(entityContext.getEntity() instanceof Player player)
                || !player.isSprinting() || player.isShiftKeyDown()
                || player.fallDistance >= 3 || player.getDeltaMovement().y <= -.5
                || !accelerating(player) || !player.getAttribute(Attributes.MOVEMENT_SPEED).hasModifier(SpeedService.WATER_RUN)
                || !fluid.is(FluidTags.WATER) || level.getFluidState(pos.above()).is(FluidTags.WATER)) return Shapes.empty();
        // Match source/flowing water height, with a tiny clearance to prevent swimming drag.
        int height = Math.clamp(Math.round(fluid.getHeight(level, pos) * 9), 1, 9);
        VoxelShape surface = SURFACES[height];
        // Only catch feet arriving from above. Never lift a submerged swimmer or catch a long fall.
        return context.isAbove(surface, pos, false) ? surface : Shapes.empty();
    }
}

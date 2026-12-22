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
                && player.isSprinting() && !player.isShiftKeyDown() && runner(player);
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
                    && SpeedService.runs(server) && PowerRules.canAct(server));
    }

    /** Whoever the ground treats as a runner: Superspeed under Accelerate, and a Redshift at a run. Stairs, ledges, falls and water ask this. */
    public static boolean runner(Player player) {
        return accelerating(player) || com.jayptucker.heroesevolved.redshift.RedshiftService.running(player);
    }

    public static boolean canAdjustSpeed(Player player) {
        return player.isSprinting() && !player.isShiftKeyDown() && accelerating(player);
    }

    /** How fast (blocks a tick) a runner on the water may still be gliding with no key held and stay up (a skid, a dodge). */
    public static final double WATER_GLIDE = .15;
    /** How far below the water's top a sprint-swimmer's feet may be and still climb back onto it. */
    public static final double SURFACING_DEPTH = 1.2;

    /** Accelerate is on and the server says this runner may run on water (Power Level 3). */
    public static boolean waterRunner(Player player) {
        var speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        return speed != null && (accelerating(player) && speed.hasModifier(SpeedService.WATER_RUN)
                || speed.hasModifier(com.jayptucker.heroesevolved.redshift.Run.WATER) && com.jayptucker.heroesevolved.redshift.RedshiftService.running(player));
    }

    /** Standing on the water's surface on a run right now: the surface is what is under their feet. */
    public static boolean onWaterRun(Player player) {
        return player.onGround() && player.isSprinting() && !player.isShiftKeyDown() && !player.isInWater()
                && waterRunner(player)
                && player.level().getFluidState(BlockPos.containing(player.getX(), player.getY() - .05, player.getZ())).is(FluidTags.WATER);
    }

    /**
     * Whether a runner on the water keeps the sprint vanilla would drop: the surface holds only a sprinter, and vanilla
     * ends the sprint the moment Forward is let go, so a dodge (A, S or D on their own) or a strafe dropped the runner in
     * (Trello #214). It is kept while they still steer or are still gliding; standing still with no key lets them sink.
     */
    public static boolean keepsWaterRun(Player player, boolean steering) {
        return onWaterRun(player)
                && (steering || player.getDeltaMovement().horizontalDistanceSqr() > WATER_GLIDE * WATER_GLIDE);
    }

    /** The top of the water a block of water presents to a runner's feet (its surface shape's top). */
    public static double surfaceTop(BlockGetter level, BlockPos pos) {
        int height = Math.clamp(Math.round(level.getFluidState(pos).getHeight(level, pos) * 9), 1, 9);
        return pos.getY() + Math.min(1, height / 9.0 + .001);
    }

    /**
     * Where a swimming runner's feet go to climb back onto the water: the top of the water above them, when it is
     * within {@link #SURFACING_DEPTH} of their feet, open sky (no water or block) is above it and they fit standing
     * there; otherwise {@code NaN}.
     */
    public static double surfacing(Player player) {
        if (!player.isInWater() || player.isShiftKeyDown() || player.isPassenger() || !waterRunner(player)) return Double.NaN;
        var level = player.level();
        BlockPos pos = BlockPos.containing(player.getX(), player.getY(), player.getZ());
        for (int i = 0; i < 3 && level.getFluidState(pos.above()).is(FluidTags.WATER); i++) pos = pos.above();
        if (!level.getFluidState(pos).is(FluidTags.WATER) || level.getFluidState(pos.above()).is(FluidTags.WATER)) return Double.NaN;
        double top = surfaceTop(level, pos);
        if (top - player.getY() > SURFACING_DEPTH || top < player.getY()) return Double.NaN;
        AABB standing = player.getDimensions(net.minecraft.world.entity.Pose.STANDING).makeBoundingBox(player.getX(), top, player.getZ());
        return level.noCollision(player, standing.deflate(1.0E-3).move(0, .01, 0)) ? top : Double.NaN;
    }

    public static VoxelShape waterSurface(BlockGetter level, BlockPos pos, FluidState fluid, CollisionContext context) {
        if (!(context instanceof EntityCollisionContext entityContext)
                || !(entityContext.getEntity() instanceof Player player)
                || !player.isSprinting() || player.isShiftKeyDown()
                || player.fallDistance >= 3 || player.getDeltaMovement().y <= -.5
                || !waterRunner(player)
                || !fluid.is(FluidTags.WATER) || level.getFluidState(pos.above()).is(FluidTags.WATER)) return Shapes.empty();
        // Match source/flowing water height, with a tiny clearance to prevent swimming drag.
        int height = Math.clamp(Math.round(fluid.getHeight(level, pos) * 9), 1, 9);
        VoxelShape surface = SURFACES[height];
        // Only catch feet arriving from above. Never lift a submerged swimmer or catch a long fall.
        return context.isAbove(surface, pos, false) ? surface : Shapes.empty();
    }
}

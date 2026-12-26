package com.jayptucker.heroesevolved.phasing;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.cryo.TemporaryBlocks;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.speed.SpeedService;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Pillar, six ways: a column comes up ({@link Earthworks} builds it), and beside it is the shaft it came out of. */
final class Columns {
    private Columns() {}

    static boolean press(ServerPlayer p, Press how) {
        return switch (how) {
            case AIR -> meet(p);
            case SPRINT -> steps(p);
            case SNEAK -> wall(p);
            case DODGE -> { LivingEntity foe = GeoMoves.attacker(p, 12); yield foe == null ? up(p) : answer(p, foe, GeoGeometry.TALL, GeoGeometry.COLUMN); }
            default -> up(p);
        };
    }

    /** The shaft a column came out of: the first open block of earth beside it, looking {@code way} first. */
    static Pits.Pit shaft(ServerPlayer p, BlockPos ground, Direction way, int depth) {
        for (Direction d : new Direction[] {way, way.getClockWise(), way.getCounterClockWise(), way.getOpposite()}) {
            BlockPos top = Pits.top(p.serverLevel(), ground.relative(d), 1, GeoMoves.has(p, GeoNodes.METAL));
            if (top == null || Pits.taken(p.serverLevel(), top) || p.blockPosition().below().equals(top)) continue;
            return Pits.open(p, List.of(top), depth, GeoGeometry.TEAR);
        }
        return null;
    }
    /** A column under somebody: they go up with it, off the top and down into the shaft. */
    static boolean answer(ServerPlayer p, LivingEntity foe, int height, double damage) {
        BlockPos ground = Pits.top(p.serverLevel(), foe.blockPosition().below(), 2, GeoMoves.has(p, GeoNodes.METAL));
        if (ground == null) return GeoMoves.refuse(p, "density.heroesevolved.no_earth_there");
        GeoMoves.pose(p, ArmPose.EARTH_RAISE, 12);
        rise(p, ground, height, damage);
        return true;
    }
    static Earthworks.Construct rise(ServerPlayer p, BlockPos ground, int height, double damage) {
        Direction way = GeoMoves.way(Vec3.atCenterOf(ground).subtract(p.position()));
        Earthworks.Construct c = Earthworks.pillarAt(p, ground.above(), Direction.UP, height, p.level().getBlockState(ground), GeoMoves.damage(p, damage));
        Pits.Pit pit = shaft(p, ground, way, GeoGeometry.SHAFT);
        if (pit != null) c.over = pit.middle().subtract(Vec3.atCenterOf(ground)).multiply(1, 0, 1).scale(.09);
        return c;
    }

    // ---- Tap and hold

    /** Where they look; or, held, under their own feet, and on up. */
    private static boolean up(ServerPlayer p) {
        BlockPos ground = GeoMoves.earth(p, GeoGeometry.AIM, true), own = p.onGround() ? GeoMoves.under(p, 2) : null;
        if (ground == null && own == null) return GeoMoves.refuse(p, "density.heroesevolved.no_earth_there");
        GeoMoves.pose(p, ArmPose.EARTH_RAISE, 14);
        if (ground != null) GeoMoves.show(p, Piece.EARTH_LIFT, Vec3.atBottomCenterOf(ground.above()), Vec3.atBottomCenterOf(ground.above(2)), .8, p, p.level().getBlockState(ground));
        Casts.start(new GeoMoves.Busy(p) {
            Earthworks.Construct ride;
            @Override protected boolean tick() {
                if (age < Press.HOLD) return true;
                if (ride == null) {
                    if (own == null || !held(GeoMoves.Move.PILLAR)) {
                        if (ground != null) {
                            Earthworks.Construct c = rise(p, ground, GeoGeometry.TALL, GeoGeometry.COLUMN);
                            c.jack = GeoMoves.has(p, GeoNodes.JACK);
                        } else GeoMoves.say(p, "density.heroesevolved.no_earth_there");
                        return false;
                    }
                    ride = Earthworks.pillarAt(p, own.above(), Direction.UP, 1, level.getBlockState(own), GeoMoves.damage(p, GeoGeometry.COLUMN));
                    ride.quiet = true;
                    shaft(p, own, GeoMoves.way(GeoMoves.forward(p)), GeoGeometry.SHAFT);
                    return true;
                }
                if (!held(GeoMoves.Move.PILLAR) || ride.cells.size() >= GeoGeometry.TALLEST || ride.crumbling) return false;
                if (age % 2 == 0 && ride.queue.isEmpty()) {
                    ride.queue.add(own.above(1 + ride.cells.size()));
                    GeoMoves.sound(p, p.position(), SoundEvents.DEEPSLATE_PLACE, .7F, .5F + .04F * ride.cells.size());
                }
                if (age % 8 == 0) GeoMoves.pose(p, ArmPose.EARTH_STANCE, 12);
                return true;
            }
        });
        return true;
    }

    // ---- In the air

    /** Straight up out of the ground under them, to the soles of their feet. */
    private static boolean meet(ServerPlayer p) {
        BlockPos ground = GeoMoves.under(p, 12);
        if (ground == null) return GeoMoves.refuse(p, "density.heroesevolved.no_earth_there");
        int gap = p.blockPosition().getY() - ground.getY() - 1;
        if (gap < 1) return up(p);
        Earthworks.Construct c = Earthworks.pillarAt(p, ground.above(), Direction.UP, Math.min(GeoGeometry.TALLEST + 2, gap), p.level().getBlockState(ground), GeoMoves.damage(p, GeoGeometry.COLUMN));
        c.quiet = true; c.perTick = 3;
        StyleMotion.push(p, new Vec3(0, .05, 0));
        StyleMotion.cushion(p, 60);
        p.resetFallDistance();
        // Over the middle of it, so that it meets them.
        Vec3 over = new Vec3(ground.getX() + .5, p.getY(), ground.getZ() + .5);
        if (SpeedService.safe(p, over)) StyleHits.blink(p, over);
        shaft(p, ground, GeoMoves.way(GeoMoves.forward(p)), GeoGeometry.SHAFT);
        GeoMoves.pose(p, ArmPose.EARTH_STANCE, 14);
        return true;
    }

    // ---- On the run

    private static BlockState half(BlockState ground) {
        BlockState made = EarthGeometry.construct(ground);
        var slab = made.is(Blocks.SANDSTONE) ? Blocks.SANDSTONE_SLAB : made.is(Blocks.RED_SANDSTONE) ? Blocks.RED_SANDSTONE_SLAB : made.is(Blocks.DEEPSLATE) ? Blocks.COBBLED_DEEPSLATE_SLAB
                : made.is(Blocks.NETHERRACK) ? Blocks.NETHER_BRICK_SLAB : made.is(Blocks.BLACKSTONE) ? Blocks.BLACKSTONE_SLAB : made.is(Blocks.STONE) ? Blocks.STONE_SLAB : made.is(Blocks.DIRT) || made.is(Blocks.PACKED_MUD) || made.is(Blocks.CLAY) ? Blocks.MUD_BRICK_SLAB : Blocks.COBBLESTONE_SLAB;
        return slab.defaultBlockState();
    }
    /** A step under each stride, half a block higher than the last; over water, a stone for each, level. */
    private static boolean steps(ServerPlayer p) {
        BlockState ground = DensityService.footing(p);
        if (ground == null) return GeoMoves.refuse(p, "density.heroesevolved.need_ground");
        GeoMoves.pose(p, ArmPose.EARTH_RAISE, 12);
        BlockPos start = GeoMoves.under(p, 2);
        double floor = Math.floor(p.getY() + .01);
        BlockState half = half(ground), whole = EarthGeometry.construct(ground);
        Casts.start(new GeoMoves.Heave(p) {
            BlockPos last = p.blockPosition();
            int n;
            boolean opened;
            @Override protected boolean tick() {
                if (age > GeoGeometry.STEPS || age > 6 && !p.isSprinting() || n >= GeoGeometry.TALLEST * 2) return false;
                Vec3 ahead = p.position().add(GeoMoves.forward(p).scale(1.15));
                BlockPos at = new BlockPos((int) Math.floor(ahead.x), 0, (int) Math.floor(ahead.z));
                if (at.getX() == last.getX() && at.getZ() == last.getZ()) return true;
                last = at;
                BlockPos water = BlockPos.containing(ahead.x, p.getY() - .4, ahead.z);
                if (level.getFluidState(water).is(FluidTags.WATER) && level.getBlockState(water).is(Blocks.WATER)) {
                    if (!GeoHidden.find(p, "stepping_stones")) return true;
                    if (TemporaryBlocks.place(level, water, whole, 60, p)) GeoMoves.sound(p, ahead, SoundEvents.GENERIC_SPLASH, .5F, 1.2F);
                    return true;
                }
                double top = floor + ++n * .5;
                BlockPos cell = BlockPos.containing(ahead.x, top - .25, ahead.z);
                boolean low = top - Math.floor(top) > .25;
                if (TemporaryBlocks.place(level, cell, low ? half.setValue(SlabBlock.WATERLOGGED, false) : whole, 70, p)) {
                    GeoMoves.sound(p, ahead, SoundEvents.DEEPSLATE_PLACE, .8F, .7F + n * .03F);
                    GeoMoves.dust(level, whole, Vec3.atCenterOf(cell), 4, .4);
                    DensityService.bankEarth(p, 1);
                }
                p.resetFallDistance();
                if (!opened && n > 2 && start != null) { opened = true; Pits.open(p, List.of(start), GeoGeometry.SHAFT, GeoGeometry.TEAR); }
                return true;
            }
        });
        return true;
    }

    // ---- The wall

    /** Five wide and three high, and on the far side the trench it came out of. */
    static boolean wall(ServerPlayer p) {
        Direction facing = p.getDirection(), right = facing.getClockWise();
        boolean metal = GeoMoves.has(p, GeoNodes.METAL);
        List<BlockPos> feet = new ArrayList<>(), trench = new ArrayList<>();
        for (int i = -EarthGeometry.WALL_HALF; i <= EarthGeometry.WALL_HALF; i++) {
            BlockPos top = Pits.top(p.serverLevel(), p.blockPosition().below().relative(facing, EarthGeometry.WALL_GAP).relative(right, i), 2, metal);
            if (top == null) continue;
            feet.add(top);
            trench.add(top.relative(facing));
        }
        if (feet.isEmpty()) return GeoMoves.refuse(p, "density.heroesevolved.no_earth_there");
        BlockState ground = p.level().getBlockState(feet.get(0));
        Earthworks.Construct c = Earthworks.build(p, Earthworks.Shape.WALL, ground, facing, GeoGeometry.WALL_STANDS);
        for (int y = 1; y <= EarthGeometry.WALL_HEIGHT; y++) for (BlockPos f : feet) c.queue.add(f.above(y));
        c.perTick = feet.size();
        Pits.open(p, trench, 1, GeoGeometry.LIFTED);
        Vec3 mid = Vec3.atBottomCenterOf(feet.get(feet.size() / 2).above());
        GeoMoves.show(p, Piece.EARTH_WALL, mid, mid.add(Vec3.atLowerCornerOf(facing.getNormal())), feet.size(), null, ground);
        GeoMoves.pose(p, ArmPose.EARTH_WALL, 14);
        GeoMoves.sound(p, mid, SoundEvents.WARDEN_DIG, 1.2F, .7F);
        CameraShakePayload.sendAround(p.serverLevel(), mid, 10, .15F, 5);
        GeoHidden.sandwich(p, c, mid);
        return true;
    }

    // ---- Domino

    /** Domino: kicked, a standing column goes over the way they look, all of it, onto whoever is there. */
    static boolean kick(ServerPlayer p) {
        if (!GeoMoves.has(p, GeoNodes.DOMINO) || !GeoMoves.free(p)) return false;
        Vec3 fwd = GeoMoves.forward(p);
        Earthworks.Construct c = Earthworks.of(p).stream().filter(k -> k.shape == Earthworks.Shape.PILLAR && k.facing == Direction.UP && !k.crumbling && k.queue.isEmpty() && k.cells.size() > 1).filter(k -> {
            Vec3 to = Vec3.atBottomCenterOf(k.cells.get(0)).subtract(p.position()).multiply(1, 0, 1);
            return to.length() < 4.5 && to.normalize().dot(fwd) > .6;
        }).findFirst().orElse(null);
        if (c == null) return false;
        Direction way = GeoMoves.way(fwd);
        Vec3 dir = Vec3.atLowerCornerOf(way.getNormal()), foot = Vec3.atBottomCenterOf(c.cells.get(0));
        int tall = c.cells.size();
        BlockState block = c.block;
        Slab slab = Earthworks.lift(c);
        Vec3 up = slab.at.subtract(foot);
        GeoMoves.pose(p, ArmPose.EARTH_STRIKE, 12);
        GeoMoves.sound(p, foot, SoundEvents.PLAYER_ATTACK_STRONG, 1, .5F);
        Casts.start(new GeoMoves.Heave(p) {
            static final int FALL = 9;
            final Set<UUID> hit = new HashSet<>();
            @Override protected boolean tick() {
                double k = Math.min(1, age / (double) FALL), a = k * k * Math.PI / 2;
                // About its foot, faster as it goes.
                slab.place(foot.add(dir.scale(Math.sin(a) * up.y + .5 * (1 - Math.cos(a)))).add(0, Math.cos(a) * up.y + .5 * Math.sin(a), 0), way.toYRot(), (float) Math.toDegrees(a));
                if (age < FALL) return true;
                Vec3 end = foot.add(dir.scale(tall + .5));
                for (LivingEntity t : StyleHits.foes(p, foot.add(dir.scale(tall / 2.0)), tall / 2.0 + 1.5)) {
                    Vec3 to = t.position().subtract(foot);
                    double along = to.dot(dir), aside = to.subtract(dir.scale(along)).horizontalDistance();
                    if (along < -.3 || along > tall + .9 || aside > 1.1 + t.getBbWidth() * .5 || !hit.add(t.getUUID())) continue;
                    StyleHits.hurt(p, t, GeoMoves.damage(p, 8));
                    if (!Casts.boss(t) && !DensityService.embedded(t)) StyleHits.shove(t, dir.scale(.4).add(0, .15, 0));
                }
                GeoMoves.dust(level, block, foot.add(dir.scale(tall / 2.0)).add(0, .3, 0), 30, tall * .35);
                GeoMoves.show(p, Piece.EARTH_SHATTER, end, end.add(0, 1, 0), 1, null, block);
                GeoMoves.sound(p, end, SoundEvents.GENERIC_EXPLODE.value(), .7F, .7F);
                CameraShakePayload.sendAround(level, end, 14, .4F, 6);
                return false;
            }
            @Override protected void end() { slab.discard(); }
        });
        return true;
    }
}

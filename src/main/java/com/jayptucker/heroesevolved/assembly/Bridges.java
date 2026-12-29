package com.jayptucker.heroesevolved.assembly;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The bigger things made of plates: stairs with a turn in them, twenty blocks of bridge, a hut, a floor under somebody who's falling, a
 * step under every step, and a door only their own side can see. A piece put down on any of them has its plate already ({@link Fit}).
 */
final class Bridges {
    private record Crossing(ServerLevel level, List<BlockPos> cells) {}
    private static final Map<UUID, Crossing> CROSSINGS = new HashMap<>();
    /** A door in something they've built. It's there or it isn't, depending on who's by it. */
    private static final class Door {
        final ServerPlayer owner; final ServerLevel level; final List<BlockPos> cells; final long until; boolean open;
        Door(ServerPlayer owner, List<BlockPos> cells) { this.owner = owner; level = owner.serverLevel(); this.cells = cells; until = level.getGameTime() + DOOR; }
    }
    private static final List<Door> DOORS = new ArrayList<>();
    static final int DOOR = 1200, DOORS_EACH = 3, STEP_TICKS = 50, CRADLE = 300, SPRINGS_AFTER = 60;
    private Bridges() {}

    // ---- Stairs and a bridge
    static boolean stairs(ServerPlayer p) {
        if (Builds.begin(p, route(p, 14, true), 600, "switchback") == null) return false;
        AssemblyMoves.pose(p, ArmPose.MATTER_UNFOLDS, 22);
        return true;
    }
    /** Twenty blocks, across anything. Pressed again, it folds away from its far end, with whoever's on it. */
    static boolean drawbridge(ServerPlayer p) {
        Crossing crossing = CROSSINGS.remove(p.getUUID());
        if (crossing != null) {
            Builds.drop(p, "drawbridge");
            for (LivingEntity t : crossing.level.getEntitiesOfClass(LivingEntity.class, box(crossing.cells).inflate(.2, 1.4, .2), t -> Casts.foe(p, t) && t.onGround())) Casts.move(t, new Vec3(0, .25, 0));
            Builds.collapse(p, crossing.level, Builds.reversed(crossing.cells), true);
            AssemblyMoves.pose(p, ArmPose.MATTER_CALL, 12);
            return true;
        }
        List<BlockPos> cells = route(p, 20, false);
        if (Builds.begin(p, cells, 400, "drawbridge") == null) return false;
        CROSSINGS.put(p.getUUID(), new Crossing(p.serverLevel(), cells));
        AssemblyMoves.pose(p, ArmPose.MATTER_UNFOLDS, 22);
        return true;
    }
    static boolean crossing(ServerPlayer p) { return CROSSINGS.containsKey(p.getUUID()); }
    private static net.minecraft.world.phys.AABB box(List<BlockPos> cells) {
        net.minecraft.world.phys.AABB all = new net.minecraft.world.phys.AABB(cells.getFirst());
        for (BlockPos c : cells) all = all.minmax(new net.minecraft.world.phys.AABB(c));
        return all;
    }
    /** With a rail on both sides: every other step has a post. */
    static List<BlockPos> route(ServerPlayer p, int length, boolean bend) {
        Direction initial = p.getDirection(), direction = initial;
        BlockPos at = p.blockPosition().below();
        int slope = p.getXRot() < -18 ? 1 : p.getXRot() > 28 ? -1 : 0;
        boolean left = p.getLookAngle().cross(Vec3.atLowerCornerOf(initial.getNormal())).y > 0;
        List<BlockPos> cells = new ArrayList<>(), rail = new ArrayList<>();
        for (int step = 1; step <= length; step++) {
            if (bend && step == length / 2) direction = left ? initial.getCounterClockWise() : initial.getClockWise();
            at = at.relative(direction).above(slope != 0 && step % 2 == 0 ? slope : 0);
            Direction side = direction.getClockWise();
            cells.add(at);
            // A step that's ground already hasn't got a rail: nobody falls off that.
            if (step % 4 == 2 && AssemblyTerrain.get(p.serverLevel()).available(p, at)) { rail.add(at.relative(side).above()); rail.add(at.relative(side, -1).above()); }
        }
        // The way across first: the rail's only if there's Matter over.
        cells.addAll(rail);
        return cells;
    }

    // ---- A hut
    static boolean hut(ServerPlayer p) {
        if (Builds.begin(p, shelter(p), 260, "shelter") == null) return false;
        AssemblyMoves.pose(p, ArmPose.MATTER_HUT, 20);
        return true;
    }
    /** Three by three round them, roofed, with the door behind (with Clean Exit, a wide one). */
    static List<BlockPos> shelter(ServerPlayer p) {
        BlockPos center = p.blockPosition();
        Direction rear = p.getDirection().getOpposite();
        List<BlockPos> shape = new ArrayList<>();
        for (int y = 0; y <= 2; y++) for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
            if (x == 0 && z == 0 && y < 2) continue;
            boolean rearFace = rear.getStepX() == 0 ? z == rear.getStepZ() : x == rear.getStepX();
            int across = rear.getStepX() == 0 ? x : z;
            if (y < 2 && rearFace && Math.abs(across) <= (AssemblySkills.has(p, AssemblySkills.CLEAN_EXIT) ? 1 : 0)) continue;
            shape.add(center.offset(x, y, z));
        }
        return shape;
    }

    // ---- A floor, under somebody who's falling
    private static LivingEntity falling(ServerPlayer p) {
        LivingEntity ally = com.jayptucker.heroesevolved.ability.Targeting.livingEntityInSight(p, 48, t -> t != p && (Allies.allied(p, t) || t instanceof ServerPlayer q && q.isShiftKeyDown()));
        if (ally != null) return ally;
        // Whoever of theirs is coming down fastest, if they aren't looking at anybody.
        return Casts.friends(p, p.position(), 32, true).stream().filter(f -> !f.onGround() && (f.fallDistance > 3 || f.getDeltaMovement().y < -.5)).max(java.util.Comparator.comparingDouble(f -> f.fallDistance)).orElse(p);
    }
    static boolean cradle(ServerPlayer p) {
        LivingEntity ally = falling(p);
        int drop = ally.onGround() ? 1 : 2 + (int) Math.min(6, Math.max(0, -ally.getDeltaMovement().y * 3));
        BlockPos center = ally.blockPosition().below(drop);
        List<BlockPos> shape = new ArrayList<>();
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) shape.add(center.offset(x, 0, z));
        if (Builds.begin(p, shape, CRADLE, "cradle") == null) return false;
        AssemblyMoves.pose(p, ArmPose.MATTER_CRADLE, 18);
        AssemblyMoves.go(new Cradle(p, ally, center));
        return true;
    }
    /** There's a spring in it. */
    private static final class Cradle extends AssemblyMoves.Out {
        final LivingEntity who; final BlockPos middle;
        Cradle(ServerPlayer p, LivingEntity who, BlockPos middle) { super(p); this.who = who; this.middle = middle; Throws.cushion(who, SPRINGS_AFTER); }
        @Override protected boolean tick() {
            if (!who.isAlive() || who.level() != level) return false;
            Throws.cushion(who, 10);
            if (who instanceof ServerPlayer q) com.jayptucker.heroesevolved.combat.StyleMotion.cushion(q, 10);
            if (who.onGround() && who.getY() >= middle.getY() && who.getY() < middle.getY() + 1.6 && age > 1) {
                if (who.isShiftKeyDown() || who.level().getBlockState(who.blockPosition().above(3)).isSolid()) return false;
                Throws.along(p, who, who.getLookAngle().multiply(1, 0, 1).lengthSqr() < 1e-4 ? AssemblyMoves.forward(p) : who.getLookAngle(), 2, 5);
                AssemblyMoves.show(p, Piece.MATTER_BOUNCED, who.position(), who.position().add(0, 1, 0), 1.4, null);
                return false;
            }
            return age < SPRINGS_AFTER;
        }
    }

    // ---- A step under every step
    /** Plate, kept held in the air: for as long as they hold it, there's one under their feet. */
    static final class Skywalk extends AssemblyMoves.Hands {
        Skywalk(ServerPlayer p) { super(p); }
        @Override protected boolean tick() {
            if (!held(AssemblyMoves.Move.PLATE)) return false;
            if (age < 4) return true;
            if (age % 12 == 4) AssemblyMoves.pose(p, ArmPose.MATTER_STRIDE, 18);
            step(p);
            p.resetFallDistance();
            Throws.cushion(p, 20);
            return Matter.of(p) > 0 || p.onGround();
        }
    }
    private static void step(ServerPlayer p) {
        if (p.isShiftKeyDown() || p.getDeltaMovement().y > .05) return;
        BlockPos below = BlockPos.containing(p.getX(), p.getBoundingBox().minY - .2, p.getZ());
        ServerLevel level = p.serverLevel();
        if (!level.getBlockState(below).isAir()) return;
        Direction side = p.getDirection().getClockWise();
        AssemblyTerrain terrain = AssemblyTerrain.get(level);
        int placed = 0;
        for (int offset : new int[]{0, 1, -1}) {
            if (!Matter.take(p)) break;
            if (terrain.place(p, below.relative(side, offset), STEP_TICKS)) placed++; else Matter.give(p, 1);
        }
        if (placed > 0) { AssemblyMoves.show(p, Piece.MATTER_PLATE, Vec3.atCenterOf(below), Vec3.atCenterOf(below).add(AssemblyMoves.forward(p)), 1, null); Matter.sync(p, false); }
    }

    // ---- A door that's only there for some
    private static BlockPos wall(ServerPlayer p) {
        Vec3 eye = p.getEyePosition();
        BlockHitResult hit = p.serverLevel().clip(new net.minecraft.world.level.ClipContext(eye, eye.add(p.getLookAngle().scale(AssemblyGeometry.REACH)), net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, p));
        return hit.getType() == HitResult.Type.BLOCK && AssemblyTerrain.get(p.serverLevel()).owned(p.serverLevel(), hit.getBlockPos(), p.getUUID()) ? hit.getBlockPos() : null;
    }
    static boolean canDoor(ServerPlayer p) { return wall(p) != null || AssemblyMoves.refuse(p, "assembly.heroesevolved.not_yours"); }
    static boolean door(ServerPlayer p) {
        BlockPos at = wall(p);
        if (at == null) return false;
        AssemblyTerrain terrain = AssemblyTerrain.get(p.serverLevel());
        List<BlockPos> cells = new ArrayList<>(List.of(at));
        if (terrain.owned(p.serverLevel(), at.below(), p.getUUID())) cells.addFirst(at.below()); else if (terrain.owned(p.serverLevel(), at.above(), p.getUUID())) cells.add(at.above());
        DOORS.removeIf(d -> d.owner == p && d.cells.contains(at));
        List<Door> theirs = DOORS.stream().filter(d -> d.owner == p).toList();
        if (theirs.size() >= DOORS_EACH) shut(theirs.getFirst(), true);
        DOORS.add(new Door(p, List.copyOf(cells)));
        AssemblyMoves.pose(p, ArmPose.MATTER_DOORWAY, 14);
        AssemblyMoves.show(p, Piece.MATTER_BOUNCE, Vec3.atCenterOf(at), Vec3.atCenterOf(at).subtract(p.getLookAngle()), 1, null);
        AssemblyMoves.sound(p, Vec3.atCenterOf(at), SoundEvents.COPPER_DOOR_OPEN, .8F, 1.4F);
        return true;
    }
    private static void shut(Door d, boolean over) {
        if (d.open) { AssemblyTerrain terrain = AssemblyTerrain.get(d.level); for (BlockPos c : d.cells) if (!terrain.place(d.owner, c, 200)) Matter.give(d.owner, 1); d.open = false; }
        if (over) DOORS.remove(d);
    }
    static void tick() {
        for (Door d : List.copyOf(DOORS)) {
            long now = d.level.getGameTime();
            AssemblyTerrain terrain = AssemblyTerrain.get(d.level);
            if (now >= d.until || d.owner.isRemoved() || !d.open && d.cells.stream().noneMatch(c -> terrain.owned(d.level, c, d.owner.getUUID()))) { DOORS.remove(d); continue; }
            Vec3 middle = Builds.centroid(d.cells);
            boolean by = !Casts.friends(d.owner, middle, d.open ? 2.6 : 2, true).stream().filter(f -> f instanceof ServerPlayer).toList().isEmpty();
            if (by && !d.open) {
                for (BlockPos c : d.cells) terrain.remove(d.level, c, d.owner.getUUID());
                d.open = true;
                AssemblyMoves.sound(d.owner, middle, SoundEvents.COPPER_DOOR_OPEN, .5F, 1.6F);
            } else if (!by && d.open && d.level.getEntitiesOfClass(LivingEntity.class, box(d.cells)).isEmpty()) {
                shut(d, false);
                AssemblyMoves.sound(d.owner, middle, SoundEvents.COPPER_DOOR_CLOSE, .5F, 1.6F);
            }
            // Only their own side is shown where it is.
            if (now % 20 == 0) for (ServerPlayer v : d.level.players()) if (Loose.shares(v, d.owner) && v.position().distanceToSqr(middle) < 24 * 24) AssemblySight.showTo(v, Piece.MATTER_DOOR, middle.subtract(0, d.cells.size() * .5, 0), middle, d.open ? -d.cells.size() : d.cells.size(), null);
        }
    }
    static void forget(ServerPlayer p) { CROSSINGS.remove(p.getUUID()); DOORS.removeIf(d -> d.owner == p); }
    static void clear() { CROSSINGS.clear(); DOORS.clear(); }
}

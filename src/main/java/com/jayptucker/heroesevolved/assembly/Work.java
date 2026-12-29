package com.jayptucker.heroesevolved.assembly;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * One thing of theirs that's standing: a piece by itself, or two that have locked and are a machine ({@link MachineKind}), and perhaps a
 * third, which only has it do its job twice. {@link Works} keeps them all, {@link Machines} and {@link Loose} say what they do.
 */
public final class Work {
    private static int ids;

    final int id = ++ids;
    final ServerPlayer owner;
    final ServerLevel level;
    /** What's in it, in the order it went in: the first two say which machine it is. */
    final List<BitKind> bits = new ArrayList<>(3);
    /** The middle of its foot, and the way it faces (degrees, as a body's). */
    Vec3 at;
    float yaw;
    /** A plate lying down; one that's hanging in the air; an eye left on guard; one a friend carried off and put back. */
    boolean flat, hung, guard, unseen;
    /** Lying folded on the ground, doing nothing, waiting to be picked up: what's left of a Big Machine. */
    boolean folded;
    /** A wheel that's been bowled, and hasn't stopped. */
    boolean rolling;
    /** An eye at somebody's shoulder, and a machine that has been told to be something else (a lighthouse, a music box, a lift). */
    boolean shoulder;
    Turn turned = Turn.NOTHING;
    enum Turn { NOTHING, LIFT, LIGHTHOUSE, MUSIC_BOX, SCARECROW }
    /** A spring: how far it's wound, 1 to 3. A plate: how many across. */
    int size = 1;
    /** A plate by itself is real blocks. In a machine they're gone, and what's drawn is the machine. */
    List<BlockPos> cells = List.of();
    /** The Matter in it, and whether its plate was a bit of something else they've built (that stays where it is). */
    int paid;
    boolean borrowed;

    long born, until, lastTouched, boarded;
    float health = AssemblyGeometry.HEALTH;
    /** A piece has been knocked out of it, and it's coming back by then (Living Blueprint). */
    long mendsAt = -1;

    /** When it last went off, when it can again, when it does it the second time, and whether it was set off by another. */
    long wentAt = -1000, readyAt, againAt = -1, chainAt = -1;
    /** When what it does lands (the blade down, the arm over), or -1. */
    long strikeAt = -1;
    /** Whoever set it off, and the way it's to send them. */
    LivingEntity who;
    float along;
    /** Where it looked, or went, last: what the drawing turns to. */
    Vec3 aim = Vec3.ZERO;
    /** How far round, over or along it is, for the drawing. */
    float turn;

    /** What rolls: which way, where it was put, how long it's been off, whether it's climbing, how fast it's falling. */
    Vec3 way = Vec3.ZERO, home = Vec3.ZERO;
    int phase, climbed;
    double falls;
    /** An Errand's: how long it's been getting no nearer, and how near that is; when it was last pleased. A Cart's: when it was last pushed. */
    int stuck;
    double nearest = 1e9;
    long pleased = -1000, pushed = -1000;
    /** Who's on it, or pushing it. */
    Entity rider;
    /** What it's carrying (an Errand). */
    final List<ItemStack> carries = new ArrayList<>();
    /** Where a spring set for a friend lands them. */
    Vec3 lands;
    /** When it last had each of them. */
    final Map<Entity, Long> had = new WeakHashMap<>();
    /** Whoever its eye has already shown them, or told them about. */
    final Map<UUID, Long> seen = new java.util.HashMap<>();

    long toldAt = -1000;
    boolean gone, tell = true;

    Work(ServerPlayer owner, BitKind kind, Vec3 at, float yaw, int paid) {
        this.owner = owner; level = owner.serverLevel(); bits.add(kind); this.at = at; this.yaw = yaw; this.paid = paid;
        born = lastTouched = now(); until = born + AssemblyGeometry.LONE;
        home = at; way = facing();
    }

    /** Its first cell: the bottom one at its left edge. One that has grown both ways hasn't its cells in order. */
    BlockPos corner() {
        BlockPos first = cells.getFirst();
        Direction right = side().getClockWise(), out = side();
        int x = 0, y = 0, far = 0;
        for (BlockPos c : cells) {
            BlockPos d = c.subtract(first);
            x = Math.min(x, along(d, right)); y = Math.min(y, d.getY()); far = Math.min(far, along(d, out));
        }
        return first.relative(right, x).relative(out, far).above(y);
    }
    private static int along(BlockPos d, Direction way) { return d.getX() * way.getStepX() + d.getZ() * way.getStepZ(); }
    /** The one nearest the middle of a plate, which it was laid from. */
    BlockPos base() { return corner().relative(side().getClockWise(), (size - 1) / 2); }

    long now() { return level.getGameTime(); }
    int age() { return (int) (now() - born); }
    MachineKind kind() { return MachineKind.of(bits); }
    boolean machine() { return bits.size() > 1; }
    boolean is(MachineKind kind) { return kind() == kind; }
    /** One piece, by itself. */
    boolean alone(BitKind kind) { return bits.size() == 1 && bits.getFirst() == kind; }
    boolean has(BitKind kind) { return bits.contains(kind); }
    boolean twice() { return bits.size() > 2; }
    boolean mending() { return mendsAt >= 0; }
    /** The number it goes by on the wire: a piece, or five and a machine. */
    int what() { return machine() ? BitKind.values().length + kind().ordinal() : bits.getFirst().ordinal(); }

    Vec3 facing() { return Vec3.directionFromRotation(0, yaw); }
    Direction side() { return Direction.fromYRot(yaw); }
    void face(Vec3 way) { yaw = (float) (Math.toDegrees(Math.atan2(way.z, way.x)) - 90); }

    /** How tall it stands. */
    double tall() {
        if (alone(BitKind.PLATE)) return flat ? 1 : 2;
        if (!machine()) return switch (bits.getFirst()) { case BLADE, WHEEL -> 1; case EYE -> 1.2; default -> .5; };
        return switch (kind()) { case CHOPPER -> 2.8; case SHUTTER -> 2.3; case FLINGER, THROWER -> 1.5; case RUNAWAY -> 1.25; case CART, SAW, ERRAND -> 1; default -> .5; };
    }
    double wide() { return !machine() ? .4 : switch (kind()) { case SAW, ERRAND -> .4; case SNAPPER, RUNAWAY, FLINGER, THROWER -> .6; default -> .9; }; }
    /** Where it is, for hitting it and aiming at it. */
    AABB box() {
        if (!cells.isEmpty()) {
            AABB all = new AABB(cells.getFirst());
            for (BlockPos c : cells) all = all.minmax(new AABB(c));
            return all;
        }
        double w = wide();
        return new AABB(at.x - w, at.y, at.z - w, at.x + w, at.y + tall(), at.z + w);
    }
    Vec3 middle() { return cells.isEmpty() ? at.add(0, tall() / 2, 0) : box().getCenter(); }

    /** How far {@code point} is from it. */
    double far(Vec3 point) {
        if (cells.isEmpty()) return at.add(0, Math.min(tall(), Math.max(0, point.y - at.y)), 0).distanceTo(point);
        double best = 1e9;
        for (BlockPos c : cells) best = Math.min(best, Math.sqrt(new AABB(c).distanceToSqr(point)));
        return best;
    }
    boolean touches(Vec3 point) { return far(point) <= (machine() ? AssemblyGeometry.TOUCH_MACHINE : cells.isEmpty() ? AssemblyGeometry.TOUCH : AssemblyGeometry.TOUCH_PLATE); }
    /** Whether another piece would do something here. */
    boolean takes(BitKind kind) { return !gone && !folded && !shoulder && !rolling && !mending() && (machine() ? bits.size() < 3 : MachineKind.of(bits.getFirst(), kind) != null); }
}

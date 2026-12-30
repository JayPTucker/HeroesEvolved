package com.jayptucker.heroesevolved.invisibility;

import com.jayptucker.heroesevolved.cryo.TemporaryBlocks;
import com.jayptucker.heroesevolved.newpower.Reserve;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * One pane: where it is, which way it faces, how big, and how much of it has been found. Upright ones aren't blocks: foes walk into
 * them and friends walk through ({@link PaneSolids}). A bridge and a step are {@code minecraft:barrier}, which everybody can stand on.
 */
public final class Pane {
    /**
     * LENS follows the hand that holds it up; WAIT stands where it was left; RUN goes ahead of whoever's running; WALL is the big one;
     * CAGE is one of a ring; SLIDE is what a dodge leaves; SAVE is one nobody saw put there; the rest lie flat.
     */
    public enum Kind {
        LENS, WAIT, RUN, WALL, CAGE, SLIDE, SAVE, LIFT, FLOOR, UMBRELLA, BRIDGE, STEP;
        /** It moves with whoever made it. */
        public boolean carried() { return this == LENS || this == RUN || this == UMBRELLA || this == FLOOR; }
        public boolean flat() { return this == LIFT || this == FLOOR || this == UMBRELLA || this == BRIDGE || this == STEP; }
        /** It counts as one of what they've got. */
        public boolean counts() { return this != SLIDE && this != SAVE && this != UMBRELLA; }
        /** It stands in a foe's way. */
        public boolean upright() { return !flat(); }
    }
    private static int next;

    public final int id = next++;
    public final ServerPlayer owner;
    public final ServerLevel level;
    public final Kind kind;
    public final double width, height;
    public final Found found;
    public final long began;
    public long until;
    /** The ring this is one of, or -1: they're one of what they've got between them. */
    public int ring = -1;
    Vec3 at, normal;
    /** A bridge's far end, and the blocks that hold people up. */
    Vec3 end;
    List<BlockPos> cells = List.of();
    /** What a foe has walked into of it, and when. */
    long bumped = -1000;
    /** Whoever has walked into it already. */
    final java.util.Set<java.util.UUID> met = new java.util.HashSet<>();
    /** Told as it was: only what changed is told again. */
    int told = -1; long toldAt = -1000;
    boolean gone;

    Pane(ServerPlayer owner, Kind kind, Vec3 at, Vec3 normal, double width, double height, float most, int ticks) {
        this.owner = owner; level = owner.serverLevel(); this.kind = kind; this.at = at; this.normal = normal.normalize(); this.width = width; this.height = height;
        found = new Found(most); began = Reserve.now(owner); until = began + ticks;
    }

    /** Its middle now, and which way it faces. */
    public Vec3 at() { return kind.carried() ? ForceGeometry.carriedAt(kind, owner, 1) : at; }
    public Vec3 normal() { return kind.carried() && !kind.flat() ? ForceGeometry.carriedWay(kind, owner, 1) : normal; }
    public int age() { return (int) (Reserve.now(owner) - began); }
    public boolean clear() { return found.clear(Reserve.now(owner)); }

    /** Where a line from {@code a} to {@code b} goes through it, as across and up from its middle, or null if it misses. */
    public Vec3 meets(Vec3 a, Vec3 b) { return ForceGeometry.meets(at(), normal(), width, height, kind == Kind.LENS || kind == Kind.RUN ? .35 : 0, a, b); }
    /** The point on it nearest {@code p}, the same way. */
    float[] nearest(Vec3 p) {
        Vec3[] f = ForceGeometry.frame(normal());
        Vec3 d = p.subtract(at());
        return new float[] {(float) Math.clamp(d.dot(f[0]), -width / 2, width / 2), (float) Math.clamp(d.dot(f[1]), -height / 2, height / 2)};
    }
    Vec3 point(float across, float up) { Vec3[] f = ForceGeometry.frame(normal()); return at().add(f[0].scale(across)).add(f[1].scale(up)); }

    void dissolve() { for (BlockPos cell : cells) TemporaryBlocks.restore(level, cell, null); cells = List.of(); }
}

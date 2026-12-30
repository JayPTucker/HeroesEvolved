package com.jayptucker.heroesevolved.assembly;

import com.jayptucker.heroesevolved.assembly.AssemblyMoves.Move;
import com.jayptucker.heroesevolved.newpower.Press;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** What the previews need of Matter Assembly's own package: pieces and machines already standing, and the keys by how they were pressed. */
public final class AssemblyPreviewLink {
    private AssemblyPreviewLink() {}

    public static void reset(ServerPlayer p) {
        for (Move move : Move.values()) Press.up(p, move.key);
        MatterAssemblyService.forget(p);
        com.jayptucker.heroesevolved.network.ArmPosePayload.clear(p);
        if (Chips.CHIPS.authorized(p)) { Matter.fill(p); Matter.sync(p, true); }
    }
    public static boolean press(ServerPlayer p, Move move, Press how) { Press.down(p, move.key); return AssemblyMoves.press(p, move, how); }
    public static void release(ServerPlayer p, Move move) { AssemblyMoves.release(p, move); }
    public static void surge(ServerPlayer p, boolean on) { if (on) Chips.CHIPS.surge(p, true); else Chips.CHIPS.endSurge(p); }
    public static void fill(ServerPlayer p) { Matter.fill(p); Matter.sync(p, true); }
    public static void empty(ServerPlayer p) { Matter.take(p, Matter.of(p)); Matter.sync(p, true); }
    /** One standing there already, that cost nothing and that nobody's told has just locked: however many there are. */
    public static Work stands(ServerPlayer p, Vec3 at, float yaw, BitKind... bits) {
        Work w = new Work(p, bits[0], at, yaw, 0);
        for (int i = 1; i < bits.length; i++) w.bits.add(bits[i]);
        w.until = w.born + 4000;
        return Works.add(w);
    }
    /** One put together just now, a piece at a time. */
    public static Work locks(ServerPlayer p, Vec3 at, float yaw, BitKind... bits) {
        Work w = Works.add(new Work(p, bits[0], at, yaw, 0));
        for (int i = 1; i < bits.length; i++) Works.lock(w, bits[i], 0, yaw);
        w.until = w.born + 4000;
        return w;
    }
    /** A plate of real blocks, {@code wide} across. */
    public static Work plate(ServerPlayer p, Vec3 at, Direction facing, boolean flat, int wide) {
        List<BlockPos> cells = AssemblyGeometry.plate(BlockPos.containing(at), facing, flat, wide);
        Work w = Works.put(p, new Fit(BitKind.PLATE, AssemblyGeometry.foot(cells), facing.toYRot(), flat, false, wide, cells, null, false));
        if (w != null) w.until = w.born + 4000;
        return w;
    }
    public static void roll(Work w) { w.rolling = true; w.tell = true; }
    public static void sets(Work w, Vec3 lands, int wound) { w.lands = lands; w.size = wound; w.tell = true; }
    public static void guards(Work w) { w.guard = true; w.hung = false; w.tell = true; }
    public static void go(Work w) { Machines.go(w, null, w.yaw, true); }
    public static void push(ServerPlayer p, Work w) { AssemblyHidden.push(p, w); }
    public static void breaks(Work w) { Works.apart(w, true); }
    public static void home(Work w) { Works.takeApart(w); }
    public static void hits(Work w) { Works.hurt(w, 6, null); }
    /** An eye set down there, told what it's on top of. */
    public static void eyeOn(ServerPlayer p, Vec3 at) { AssemblyHidden.put(p, stands(p, at, 180, BitKind.EYE)); }
    public static void bridge(ServerPlayer p) { Bridges.drawbridge(p); }
}

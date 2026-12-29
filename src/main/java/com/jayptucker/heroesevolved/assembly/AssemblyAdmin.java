package com.jayptucker.heroesevolved.assembly;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** The admin console's Matter Assembly row: what's standing, one of each machine to look at, the Big Machine, and all of it taken apart. */
public final class AssemblyAdmin {
    public static final String[] STARTS = {"Selected: the Big Machine (their overcharge)", "Selected: all their Matter back", "Selected: all ten machines in a row, for a minute", "Selected: one piece of each kind, by itself"};
    private AssemblyAdmin() {}

    /** What somebody's got out, in words. */
    static String out(ServerPlayer p) {
        List<Work> theirs = Works.of(p);
        long machines = theirs.stream().filter(Work::machine).count(), pieces = theirs.size() - machines;
        return machines + (machines == 1 ? " machine, " : " machines, ") + pieces + (pieces == 1 ? " piece by itself" : " pieces by themselves");
    }
    public static boolean active() { return !Works.all().isEmpty(); }
    public static String status() {
        long machines = Works.all().stream().filter(Work::machine).count(), pieces = Works.all().size() - machines;
        return Works.all().isEmpty() ? "Nobody's got anything out." : machines + (machines == 1 ? " machine" : " machines") + " and " + pieces + (pieces == 1 ? " piece" : " pieces") + " standing.";
    }
    public static String start(ServerPlayer target, int variant) {
        if (target == null) return "Select an online player.";
        String name = target.getName().getString();
        if (!NewPowers.wields(target, ModAbilities.MATTER_ASSEMBLY_ID)) return name + " hasn't got Matter Assembly: give it to them first.";
        return switch (variant) {
            case 0 -> Chips.CHIPS.surge(target, true) ? "Everything " + name + " has out has built itself round them, for 8 seconds." : name + " is already in it, or hasn't picked it all up yet.";
            case 1 -> { Matter.fill(target); yield name + " has all their Matter."; }
            case 2 -> {
                int n = MachineKind.values().length;
                for (int i = 0; i < n; i++) show(target, i, n, MachineKind.values()[i]);
                yield "All ten, in front of " + name + ".";
            }
            default -> {
                for (int i = 1; i < BitKind.values().length; i++) Works.add(new Work(target, BitKind.values()[i], spot(target, i - 1, 4), target.getYRot(), 0));
                yield "One of each, in front of " + name + ".";
            }
        };
    }
    private static Vec3 spot(ServerPlayer p, int i, int n) {
        Vec3 way = AssemblyMoves.forward(p), side = way.yRot((float) -Math.PI / 2);
        Vec3 at = p.position().add(way.scale(5 + i / 5 * 3.5)).add(side.scale((i % 5 - (Math.min(n, 5) - 1) / 2.0) * 3));
        for (int down = -2; down < 6; down++) {
            var pos = net.minecraft.core.BlockPos.containing(at.x, at.y - down, at.z);
            if (!p.serverLevel().getBlockState(pos.below()).getCollisionShape(p.serverLevel(), pos.below()).isEmpty()) return new Vec3(at.x, pos.getY(), at.z);
        }
        return at;
    }
    /** One to look at: it costs nobody anything, and it isn't one of the three. */
    static Work show(ServerPlayer p, int i, int n, MachineKind kind) {
        Work w = new Work(p, kind.a, spot(p, i, n), p.getYRot(), 0);
        w.bits.add(kind.b);
        w.until = w.now() + AssemblyGeometry.MACHINE;
        Machines.locked(w);
        return Works.add(w);
    }
    public static String reset() {
        int n = 0;
        for (Work w : List.copyOf(Works.all())) { Works.apart(w, false); n++; }
        return "Took " + n + (n == 1 ? " thing" : " things") + " apart.";
    }
}

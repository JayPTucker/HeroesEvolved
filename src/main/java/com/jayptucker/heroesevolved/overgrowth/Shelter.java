package com.jayptucker.heroesevolved.overgrowth;

import com.jayptucker.heroesevolved.overgrowth.GrowthGeometry.Grown;
import com.jayptucker.heroesevolved.overgrowth.GrowthGeometry.Kind;
import com.jayptucker.heroesevolved.shade.Shadows;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.function.Supplier;

/** The shade of grown trees, asked by both sides ({@code shade/Shadows}): a tree of an Overgrowth's is dark underneath at noon. */
public final class Shelter {
    public interface Shade { void add(Grown tree, Vec3 at, double high, double wide, int owner); }
    /** A client's plants and whose they are ({@code client/ClientPlants}): this class loads on a server too. */
    public static Supplier<List<? extends Grown>> client = List::of;
    public static java.util.function.ToIntFunction<Grown> owner = g -> -1;

    private Shelter() {}

    public static void shade(Level level, Shade out) {
        for (Grown g : level.isClientSide ? client.get() : List.copyOf(Garden.solids(level))) {
            if (g.kind() != Kind.TREE || g.stage() < 1 || g.is(GrowthGeometry.LEAN) || g.is(GrowthGeometry.BARE) || g.is(GrowthGeometry.CARRIED)) continue;
            out.add(g, g.root(), GrowthGeometry.tree(g.growth(), g.lived(), g.size(), g.is(GrowthGeometry.LIFT)) * .7, GrowthGeometry.crown(g.growth(), g.size()) + .4,
                    g instanceof Plant plant ? plant.p.getId() : owner.applyAsInt(g));
        }
    }
    /** Whose grown tree {@code at} is in the shade of, on the server, or null; by night, with no sun to lay its shade down, whose crown it is under. */
    static ServerPlayer over(Level level, Vec3 at) {
        Shadows.Patch patch = Shadows.patch(level, at);
        if (patch != null && patch.by() instanceof Plant plant && !plant.isGone()) return plant.p;
        if (Shadows.day(level)) return null;
        ServerPlayer[] found = {null};
        shade(level, (tree, root, high, wide, who) -> {
            if (found[0] == null && tree instanceof Plant plant && !plant.isGone() && Math.abs(at.y - root.y) < 3 && Math.hypot(at.x - root.x, at.z - root.z) < wide) found[0] = plant.p;
        });
        return found[0];
    }
}

package com.jayptucker.heroesevolved.town;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The way on foot through a generated town, from the plan alone: along the sidewalks of its streets, corner by corner, for
 * somebody of the story who walks it ({@code reborn/Tour}). Every town is laid out differently, so nothing may assume a
 * street: this follows whatever the plan has. Every street but main street opens off another, so there is always one way.
 */
public final class TownWay {
    /** How far apart the places on a way are: near enough that a walker's own path-finding only goes round what stands in between. */
    static final int STEP = 6;

    private TownWay() {}

    /** Whether the village round {@code bell} is a generated town. */
    public static boolean town(net.minecraft.server.level.ServerLevel level, BlockPos bell) { return TownStructure.planAt(level, bell) != null; }

    /** The sidewalk in front of the building called {@code design} ("shops/diner"), or null if the town hasn't one. */
    public static @Nullable BlockPos front(TownPlan plan, String design) {
        for (TownPlan.Lot l : plan.lots()) if (l.design() != null && l.design().id().equals(design)) return front(plan, l);
        return null;
    }
    /** The sidewalk in front of the lot held for {@code what} ({@link TownPlan#SITE}), or null. */
    public static @Nullable BlockPos held(TownPlan plan, String what) {
        for (TownPlan.Lot l : plan.lots()) if (what.equals(l.held())) return front(plan, l);
        return null;
    }

    /** (The town hall stands behind its green: its front is the sidewalk before that.) */
    private static @Nullable BlockPos front(TownPlan plan, TownPlan.Lot lot) {
        Direction out = lot.turn().rotate(Direction.NORTH);
        TownPlan.Rect r = lot.rect();
        int u = out.getStepX() == 0 ? r.midU() : out.getStepX() > 0 ? r.u1() : r.u0(), v = out.getStepZ() == 0 ? r.midV() : out.getStepZ() > 0 ? r.v1() : r.v0();
        // The first paving that way: a lot stands at the edge of its street's sidewalk, or a step back from it.
        for (int i = 1; i <= 4; i++) {
            Spot s = spot(plan, u + out.getStepX() * i, v + out.getStepZ() * i);
            if (s != null) return world(plan, s.street, s.along, Mth.sign(s.across) * (s.street.half() + 1));
            for (TownPlan.Lot l : plan.lots()) if (l != lot && l.design() == TownPlan.GREEN && l.rect().holds(u + out.getStepX() * i, v + out.getStepZ() * i)) return front(plan, l);
        }
        return null;
    }

    /** Somewhere on a street: how far along it and how far to the side of its middle line. */
    private record Spot(TownPlan.Street street, int along, int across) {}

    /** The street {@code u, v} of the town's own frame is on: the one whose middle is nearest, where two meet. Null off all of them. */
    private static @Nullable Spot spot(TownPlan plan, int u, int v) {
        Spot best = null;
        for (TownPlan.Street s : plan.streets()) {
            int along = s.along(u, v), across = s.across(u, v);
            if (along < s.from() || along > s.to() || Math.abs(across) > s.half() + TownPlan.WALK) continue;
            if (best == null || Math.abs(across) < Math.abs(best.across)) best = new Spot(s, along, across);
        }
        return best;
    }
    /** The nearest place on any street to {@code at}. */
    private static @Nullable Spot nearest(TownPlan plan, BlockPos at) {
        BlockPos in = plan.in(at.getX(), at.getZ());
        Spot on = spot(plan, in.getX(), in.getZ());
        if (on != null) return on;
        Spot best = null;
        double least = Double.MAX_VALUE;
        for (TownPlan.Street s : plan.streets()) {
            int w = s.half() + 1, along = Mth.clamp(s.along(in.getX(), in.getZ()), s.from(), s.to()), across = Mth.clamp(s.across(in.getX(), in.getZ()), -w, w);
            double d = Mth.square(along - s.along(in.getX(), in.getZ())) + Mth.square(across - s.across(in.getX(), in.getZ()));
            if (d < least) { least = d; best = new Spot(s, along, across); }
        }
        return best;
    }

    private static BlockPos world(TownPlan plan, TownPlan.Street s, int along, int across) {
        return (s.east() ? plan.at(along, s.line() + across) : plan.at(s.line() + across, along)).atY(Math.ceilDiv(s.height(along), 2));
    }

    /** The street {@code s} opens off, or null for main street. */
    private static TownPlan.@Nullable Street parent(TownPlan plan, TownPlan.Street s) {
        for (TownPlan.Street t : plan.streets()) if (s.opensOff(t)) return t;
        return null;
    }
    private static List<TownPlan.Street> line(TownPlan plan, TownPlan.Street s) {
        List<TownPlan.Street> out = new ArrayList<>();
        for (TownPlan.Street t = s; t != null && !out.contains(t); t = parent(plan, t)) out.add(t);
        return out;
    }

    /** The places to walk by from {@code from} to {@code to}, that one last; only {@code to} itself in a town with no way between them. */
    public static List<BlockPos> between(TownPlan plan, BlockPos from, BlockPos to) {
        List<BlockPos> out = new ArrayList<>();
        Spot a = nearest(plan, from), b = nearest(plan, to);
        if (a != null && b != null) {
            // Up from one to the street both open off, and down to the other.
            List<TownPlan.Street> up = line(plan, a.street), down = line(plan, b.street), way = new ArrayList<>();
            TownPlan.Street shared = up.stream().filter(down::contains).findFirst().orElse(null);
            if (shared != null) {
                way.addAll(up.subList(0, up.indexOf(shared) + 1));
                way.addAll(down.subList(0, down.indexOf(shared)).reversed());
                int along = a.along, side = side(a.across, 1);
                for (int i = 0; i < way.size(); i++) {
                    TownPlan.Street s = way.get(i), next = i + 1 < way.size() ? way.get(i + 1) : null;
                    int end = next == null ? b.along : next.opensOff(s) ? next.line() : s.way() > 0 ? s.from() : s.to();
                    if (i > 0) side = side(next == null ? b.across : along - end, 1);
                    walk(plan, s, along, end, side * (s.half() + 1), out);
                    if (next != null) along = next.opensOff(s) ? next.way() > 0 ? next.from() : next.to() : s.line();
                }
            }
        }
        out.add(to);
        return out;
    }
    private static int side(int across, int none) { return across == 0 ? none : Mth.sign(across); }

    private static void walk(TownPlan plan, TownPlan.Street s, int from, int to, int across, List<BlockPos> out) {
        int way = from <= to ? 1 : -1;
        for (int at = from; way * (to - at) > 0; at += way * STEP) out.add(world(plan, s, at, across));
        out.add(world(plan, s, to, across));
    }
}

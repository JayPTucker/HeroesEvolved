package com.jayptucker.heroesevolved.overgrowth;

import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.overgrowth.GrowthGeometry.Kind;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.overgrowth.Bark.BARK;

/** What a photograph of Overgrowth needs that no key does: a garden of any age, bark, and buds (uitest/NewPowersPreview). */
public final class OvergrowthPreviewLink {
    private OvergrowthPreviewLink() {}

    public static void reset(ServerPlayer p) { OvergrowthService.forget(p); BARK.fill(p); BARK.sync(p, true); }
    public static void clear() { OvergrowthService.clear(); }
    public static void buds(ServerPlayer p, double share) { BARK.fill(p); BARK.glow(p, share); BARK.sync(p, true); }
    public static void bark(ServerPlayer p, double rings) { BARK.spend(p, BARK.of(p) - rings); BARK.sync(p, true); }
    /** All of theirs, this old at once. */
    public static void age(ServerPlayer p, double growth) {
        for (Plant g : Garden.of(p)) { while (g.stage() < GrowthGeometry.stage(growth)) if (!g.feed()) break; g.growth = growth; g.tell(); }
    }
    public static void burrs(ServerPlayer p, Vec3 at, int n, double apart) {
        for (int i = 0; i < n; i++) Garden.plant(new Burr(p, at.add((i - (n - 1) / 2.0) * apart, 0, .4 * (i % 2)), new Vec3(0, 1, 0)));
    }
    public static void burr(ServerPlayer p, LivingEntity on) { Garden.plant(new Burr(p, on, Burr.somewhere(p, on))); }
    public static void tree(ServerPlayer p, Vec3 at) { Garden.plant(new Tree(p, at, new Vec3(0, 0, 1), 1)); }
    /** Everything picked, one after another, wherever they look. */
    public static void pick(ServerPlayer p) { for (Plant g : Garden.of(p)) if (g.kind != Kind.STRIDER) Garden.pick(g, Plant.Aim.of(p), 1); }
    public static void burn(ServerPlayer p) { for (Plant g : Garden.of(p)) g.set(GrowthGeometry.ALIGHT, true); }
    public static void bloom(ServerPlayer p) { BARK.fill(p); BARK.glow(p, 1); BARK.sync(p, true); }
    public static void wooden(ServerPlayer p) { Wild.wood(p); }
    public static void seasons(ServerPlayer p) { FourSeasons.activate(p, 1); }
    public static void walks(ServerPlayer p) { WoodWalks.activate(p, 1); }
    public static void awaken(ServerPlayer p) { OvergrowthService.greens(p, p.position()); }
    public static void drift(ServerPlayer p, boolean on) { Runner.drift(p, on); }
    public static String said(ServerPlayer p) {
        StringBuilder out = new StringBuilder("bark " + BARK.of(p) + " mode " + (BARK.surging(p) ? "wild" : "calm") + " plants");
        for (Plant g : Garden.of(p)) out.append(' ').append(g.kind).append('@').append((int) g.growth);
        return out.toString();
    }
    /** {@code runner} has just run by whatever is growing along their road. */
    public static void passed(ServerPlayer runner) { for (var road : com.jayptucker.heroesevolved.redshift.Reactions.roads(runner.serverLevel())) if (road.runner == runner) for (double s = road.tail(); s < road.length(); s += 1) BeforeYouKnowIt.ran(runner, road, road.at(s)); }
}

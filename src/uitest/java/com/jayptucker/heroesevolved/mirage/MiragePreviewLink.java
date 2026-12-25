package com.jayptucker.heroesevolved.mirage;

import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** What the photographs need of Mirage and nobody else may have: every shimmer home, and foes already as sure as a scene wants them. */
public final class MiragePreviewLink {
    private MiragePreviewLink() {}

    public static void reset(ServerPlayer p) {
        Lies.clear(); Belief.clear(); Buildings.clear(); MirageFinds.clear(); HereAllAlong.clear(); AirWalk.forget(p);
        Shimmers.SHIMMERS.forget(p); Shimmers.SHIMMERS.allHome(p); Shimmers.SHIMMERS.sync(p, true);
    }
    /** Everything they've told is believed this far, 0 to 3, by everybody near. */
    public static void believed(ServerPlayer p, double steps) {
        for (Lie l : Lies.of(p)) { l.belief = steps; for (LivingEntity t : com.jayptucker.heroesevolved.combat.StyleHits.foes(p, l.at, 24)) l.watchers.add(t); }
    }
    /** The last thing they told comes true now, wherever they look. */
    public static void truth(ServerPlayer p) { for (Lie l : Lies.of(p)) if (!l.isTrue()) { l.belief = Math.max(1, l.belief); l.clap(); } }
    public static void touch(ServerPlayer p, LivingEntity by) { for (Lie l : Lies.of(p)) l.found(by); }
    /** The last blow they struck was this one's: the nearest foe in front. */
    public static void struck(ServerPlayer p) {
        com.jayptucker.heroesevolved.combat.StyleHits.foes(p, p.position(), 12).stream().min(java.util.Comparator.comparingDouble(t -> t.distanceToSqr(p))).ifPresent(t -> MirageNodes.struckBy(p, t, 4));
    }
    public static void hot(ServerPlayer p) { Shimmers.SHIMMERS.fill(p); Shimmers.SHIMMERS.glow(p, 1); Shimmers.SHIMMERS.sync(p, true); }
    public static void breaks(ServerPlayer p) { if (!Shimmers.SHIMMERS.surging(p)) Shimmers.SHIMMERS.surge(p, true); Shimmers.SHIMMERS.endSurge(p); }
    public static int told(ServerPlayer p) { return Lies.of(p).size(); }
    public static void awaken(ServerPlayer p) { MirageService.show(p, Piece.MIR_AWAKEN, p.position(), p.position().add(0, 0, 2), 1, p); }
    public static void feint(ServerPlayer p, LivingEntity foe, int kind) { MirageService.show(p, Piece.MIR_FEINT, com.jayptucker.heroesevolved.combat.StyleHits.chest(p), foe.position().add(0, foe.getBbHeight() * .6, 0), 1, p, kind); }
    public static void doubts(ServerPlayer p, LivingEntity foe) { MirageService.show(p, Piece.MIR_DOUBTS, foe.position().add(0, 2.2, 0), foe.position().add(0, 3, 0), 1, foe, 40); }
    public static void givesUp(ServerPlayer p, LivingEntity foe) { MirageService.show(p, Piece.MIR_GIVES_UP, foe.position(), foe.position().add(0, 1, 0), 1, foe, 80); }
    public static void show(ServerPlayer p, Piece piece, Vec3 at, Vec3 to, double scale, LivingEntity on, int seed) { MirageService.show(p, piece, at, to, (float) scale, on, seed); }

    /** One of everything in a row, told by {@code p}. */
    public static void giant(ServerPlayer p, Vec3 at, float yaw, double steps) { Lie l = TallTale.giant(p, at, yaw); Lies.tellFree(p, l); l.belief = steps; }
    public static void wolf(ServerPlayer p, Vec3 at, double steps) { Lie l = CryWolf.wolf(p, at); Lies.tellFree(p, l); l.belief = steps; }
    public static void wield(ServerPlayer mate, int level) {
        com.jayptucker.heroesevolved.progression.PlayerProgressionService.setPowerLevel(mate, level);
        Shimmers.SHIMMERS.fill(mate);
        if (!NewPowers.wields(mate, NewPowers.MIRAGE)) throw new IllegalStateException("not a Mirage");
    }
}

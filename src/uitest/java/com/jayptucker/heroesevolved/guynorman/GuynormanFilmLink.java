package com.jayptucker.heroesevolved.guynorman;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** What the film of Guynorman's fight (uitest/GuynormanFilm) sets up between its scenes, from inside his own package. */
public final class GuynormanFilmLink {
    private GuynormanFilmLink() {}

    /** Nothing of his stands about any more, he does nothing, and he stands at {@code at}, turned {@code yaw}. */
    public static void clean(Vec3 at, float yaw) {
        GuyFight f = GuyFight.now();
        if (f == null || f.him() == null) return;
        GuyMoves.lets(f);
        for (GuyFight.Held h : List.copyOf(f.held.values())) f.free(h.who);
        for (GuyPiece p : f.pieces()) p.discard();
        for (GuyThing t : f.things()) f.remove(t.id());
        f.rests();
        GuyFight.waits(100_000);
        Vec3 to = f.ground(at);
        f.him().teleportTo(to.x, to.y, to.z);
        f.him().face(yaw);
        f.him().show(f.things());
    }
    /** His music goes on to that of {@code part}, though he doesn't: for a film that shows all of him in a minute. */
    public static void sounds(int part) { if (GuyFight.now() != null) GuyFight.now().him().part(part); }
    public static void face(float yaw) { if (GuyFight.now() != null) GuyFight.now().him().face(yaw); }
    /** He begins {@code act}, meant for {@code p}. */
    public static boolean begin(GuyAct act, ServerPlayer p) {
        GuyFight f = GuyFight.now();
        if (f == null || !act.his()) return GuyFight.castNow(act);
        f.him().face(GuyFight.yaw(f.him().position(), p.position()));
        GuyMoves.begin(f, act, p);
        return true;
    }
    /** {@code by}'s blow at the fist that hangs. */
    public static boolean sends(ServerPlayer by) { return breaks(GuyPiece.Of.FIST, by); }
    public static boolean topples(ServerPlayer by) { return breaks(GuyPiece.Of.ROD, by); }
    public static boolean snaps(ServerPlayer by) { return breaks(GuyPiece.Of.BLADE, by); }
    private static boolean breaks(GuyPiece.Of of, ServerPlayer by) {
        GuyFight f = GuyFight.now();
        if (f == null) return false;
        for (GuyPiece p : f.pieces()) if (p.of() == of && !p.isRemoved()) { p.take(1000, by); return true; }
        return false;
    }
    /** Where the {@code n}th blade in the ground stands, or null. */
    public static Vec3 rod(int n) {
        GuyFight f = GuyFight.now();
        List<GuyPiece> rods = f == null ? List.of() : f.pieces().stream().filter(p -> p.of() == GuyPiece.Of.ROD).toList();
        return n < rods.size() ? rods.get(n).position() : null;
    }
    public static boolean held(ServerPlayer p) { return GuyFight.now() != null && GuyFight.now().held(p); }
    public static void frees(ServerPlayer p, ServerPlayer friend) { GuyFight.knocked(p, friend); }
    public static void wedge(ServerPlayer by) { if (GuyFight.now() != null) GuyFight.now().wedge(by, 2); }
    public static void drops(ServerPlayer by) { if (GuyFight.now() != null) GuyFight.now().drops(by); }
    /** At the third mast, or on the last night: he has the light in his hand from now on, and nothing else is on his mind till it is over. */
    public static void winds() { GuyFight f = GuyFight.now(); if (f != null && (f.kite() != null || f.night() != null)) f.to(GuyAct.WINDS, GuyGeometry.TAKES, null); }
    /** How often he still has to be made to let go of it, or -1. */
    public static int grips() { return GuyFight.now() == null || GuyFight.now().kite() == null ? -1 : GuyFight.now().kite().grips(); }
    /** On the last night: it is through his fingers, if it isn't yet. */
    public static void slips() { GuyFight f = GuyFight.now(); if (f != null && f.night() != null && f.act() == GuyAct.WINDS) f.night().lets(); }
    /** Slowed light on the split. */
    public static void slows(ServerPlayer by) { if (GuyFight.now() != null) GuyFight.now().hurt(by.damageSources().playerAttack(by), 1); }
}

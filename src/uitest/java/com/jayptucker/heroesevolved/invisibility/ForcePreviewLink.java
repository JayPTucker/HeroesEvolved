package com.jayptucker.heroesevolved.invisibility;

import com.jayptucker.heroesevolved.invisibility.ForceMoves.Move;
import com.jayptucker.heroesevolved.newpower.Press;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** What the previews need of Invisibility's own package: things put up, and somebody finding them. */
public final class ForcePreviewLink {
    private ForcePreviewLink() {}

    public static void reset(ServerPlayer p) { InvisibilityService.forget(p); if (Panes.PANES.authorized(p)) Panes.PANES.sync(p, true); }
    public static boolean press(ServerPlayer p, Move move, Press how) { Press.down(p, move.key); return ForceMoves.press(p, move, how); }
    public static void release(ServerPlayer p, Move move) { ForceMoves.release(p, move); }
    public static void surge(ServerPlayer p) { Panes.PANES.surge(p, true); }
    public static void surgeEnds(ServerPlayer p) { Panes.PANES.endSurge(p); }
    /** A pane standing facing down the way they look. */
    public static void pane(ServerPlayer p, double x, double z, double wide, double high) {
        Panes.put(new Pane(p, Pane.Kind.WAIT, p.position().add(x, high / 2 + .05, z), new Vec3(0, 0, 1), wide, high, ForceMoves.most(p), 400));
    }
    /** Somebody hits everything of theirs, once, at a place of its own on each. */
    public static void hit(ServerPlayer p, LivingEntity by, double hard, double across, double up) {
        for (Pane q : Panes.theirs(p)) Panes.strike(q, hard, q.point((float) across, (float) up), by);
    }
    public static void fade(ServerPlayer p) { InvisibilityService.fade(p, 0, false); }
    public static void find(ServerPlayer p, double much) { InvisibilityService.addExposure(p, much); }
    public static void crush(ServerPlayer p) { ForceFieldService.crush(p); }
    public static void tank(ServerPlayer p) { ForceFieldService.flood(p); }
    public static void umbrella(ServerPlayer p) { Panes.put(new Pane(p, Pane.Kind.UMBRELLA, p.position().add(0, 2.7, 0), new Vec3(0, 1, 0), 4, 4, ForceMoves.most(p), 600)); }
}

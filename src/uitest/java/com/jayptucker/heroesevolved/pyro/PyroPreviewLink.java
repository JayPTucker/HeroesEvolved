package com.jayptucker.heroesevolved.pyro;

import com.jayptucker.heroesevolved.newpower.Press;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import java.util.List;

/** What the previews need of Pyrokinesis's own package: foes already alight or already dark, and a chest that is full. */
public final class PyroPreviewLink {
    private PyroPreviewLink() {}

    public static void reset(ServerPlayer p) { PyroService.forget(p); PyroMoves.forget(p); PyroFlightService.stop(p, false); }
    public static void burning(ServerPlayer p, List<Entity> on) { for (Entity e : List.copyOf(on)) if (e instanceof LivingEntity t) { t.setRemainingFireTicks(400); Embers.lit(p, t); } }
    /** All of them dark, without the ones only just named catching from each other. */
    public static void dark(ServerPlayer p, List<Entity> on) { burning(p, on); for (Entity e : List.copyOf(on)) if (e instanceof LivingEntity t) Embers.starve(p, t); }
    public static void ready(ServerPlayer p) { Breaths.BREATHS.glow(p, 1); }
    /** Runaway, when everything of theirs is blue. */
    public static void blue(ServerPlayer p) { if (!Breaths.BREATHS.surging(p)) Breaths.BREATHS.surge(p, true); }
    public static void puffed(ServerPlayer p) { blue(p); Breaths.BREATHS.endSurge(p); }
    public static boolean press(ServerPlayer p, PyroMoves.Move move, Press how) { Press.down(p, move.key); return PyroMoves.press(p, move, how); }
    public static void release(ServerPlayer p, PyroMoves.Move move) { PyroMoves.release(p, move); }
    public static boolean isDark(LivingEntity t) { return Embers.dark(t) != null; }
}

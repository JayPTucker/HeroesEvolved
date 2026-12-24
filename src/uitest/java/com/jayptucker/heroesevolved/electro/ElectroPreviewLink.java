package com.jayptucker.heroesevolved.electro;

import com.jayptucker.heroesevolved.newpower.Press;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import java.util.List;

/** What the preview needs of Electrokinesis's own package: a fresh back, a full arc, and a line that is already laid. */
public final class ElectroPreviewLink {
    private ElectroPreviewLink() {}

    public static void reset(ServerPlayer p) {
        ElectroMoves.forget(p); ElectroService.forget(p); HighWire.forget(p); Circuit.forget(p); BlueJet.forget(p);
        Rungs.RUNGS.clear();
        Rungs.RUNGS.fill(p);
    }
    /** The arc between the palms, full. */
    public static void ready(ServerPlayer p) { Rungs.RUNGS.fill(p); Rungs.RUNGS.glow(p, 1); Rungs.RUNGS.sync(p, true); }
    public static void line(ServerPlayer p, List<Entity> on, int turns) { for (Entity e : on) if (e instanceof LivingEntity t) Circuit.link(p, t, turns, true); }
    public static boolean press(ServerPlayer p, ElectroMoves.Move move, Press how) { Press.down(p, move.key); return ElectroMoves.press(p, move, how); }
    public static void release(ServerPlayer p, ElectroMoves.Move move) { ElectroMoves.release(p, move); }
    public static void wire(ServerPlayer p) { if (HighWire.on(p) || !HighWire.toggle(p)) throw new IllegalStateException("no wire was thrown"); }
}

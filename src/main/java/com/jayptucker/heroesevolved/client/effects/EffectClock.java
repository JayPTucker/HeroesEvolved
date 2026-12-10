package com.jayptucker.heroesevolved.client.effects;

import com.jayptucker.heroesevolved.client.ClientTimeFlow;
import net.minecraft.world.phys.Vec3;

/**
 * An effect's own clock in bent time (Trello #292), for effects drawn outside set pieces and particles (lightning
 * strokes, afterimages, frost meshes, the cold dome): stopped, its age is pinned where it was; slowed, it runs at the
 * field's pace, between ticks too; when time runs again it goes on from there. Area fields and server-wide time alike.
 * Each effect keeps one, ticks it once a client tick with its own age and {@link #rateAt}, and draws at {@link #age}.
 * Pinned rather than counted: an effect's age follows a clock the server keeps in step, and counting client ticks let a
 * stopped effect creep. Set pieces keep the same rule in {@code SetPieceClient.Hold}.
 */
public final class EffectClock {
    private double offset, frozenAt;
    private boolean frozen;
    private float rate = 1;

    /** A tick: {@code raw} is its age by its own clock at the start of this tick, {@code rate} the pace bent time allows. */
    public void tick(double raw, float rate) {
        if (rate <= 0) {
            if (!frozen) { frozenAt = raw - offset; frozen = true; }
        } else if (frozen) {
            offset = raw - frozenAt;
            frozen = false;
        } else if (rate < 1) offset += 1 - rate;
        this.rate = Math.max(0, Math.min(1, rate));
    }

    /** Its age now: {@code raw} as in {@link #tick}, {@code partial} the frame's part of a tick. */
    public double age(double raw, float partial) {
        if (frozen) return frozenAt;
        return rate >= 1 ? raw + partial - offset : raw - offset + partial * rate;
    }

    /**
     * The pace of bent time at {@code at} for an effect: 0 stopped, 1/n slowed, 1 where time runs or beside someone who
     * moves in bent time (their effects keep their pace). Server fields only: a scene's film times its own.
     */
    public static float rateAt(Vec3 at) {
        if (!ClientTimeFlow.active() || ClientTimeFlow.moverNear(at.x, at.y, at.z, 2.5)) return 1;
        return ClientTimeFlow.fieldRate(at.x, at.y, at.z);
    }

    /** The slower of two places (a bolt's two ends). */
    public static float rateAlong(Vec3 from, Vec3 to) { return Math.min(rateAt(from), rateAt(to)); }
}

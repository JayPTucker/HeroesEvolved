package com.jayptucker.heroesevolved.client.effects;

import com.jayptucker.heroesevolved.client.ClientTimeFlow;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.time.TimeBlasts;
import com.jayptucker.heroesevolved.time.TimeGeometry;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * What this client knows of every blast bent time has hold of ({@link TimeBlasts}): a fireball hanging where time is stopped, or a front
 * spreading at {@link TimeGeometry#blastStep} where it is slowed, the same front the server breaks blocks and strikes creatures with.
 * The server says which now and then; between, it is carried on here at the place's own rate. Drawn by {@code setpiece/TimeWellArt}.
 */
public final class TimeFires {
    /** One of them. {@code front} is how far it has spread, {@code last} how far it had a tick ago. */
    public static final class Fire {
        public final Vec3 center;
        public final double reach;
        /** Its flames stand the same way every frame. */
        public final int seed;
        public boolean held;
        double front, last;
        long seen;

        Fire(Vec3 center, double reach) { this.center = center; this.reach = reach; this.seed = center.hashCode(); }
        public double front(float partial) { return Mth.lerp(partial, last, front); }
        /** The fireball at its heart: almost a third of its reach across, never smaller than a block. */
        public double heart() { return Math.clamp(reach * .3, 1, 5); }
    }

    private static final Map<Vec3, Fire> FIRES = new HashMap<>();
    /** One whose word stops coming (out of range, or the server lost it) is forgotten after this many ticks. */
    private static final int STALE = 25;

    private TimeFires() {}

    public static Collection<Fire> all() { return FIRES.isEmpty() ? List.of() : FIRES.values(); }

    /** The server's word: how high {@code target} is over the heart says whether it is held, spreading (and how far) or gone off. */
    static void heard(ClientLevel level, Vec3 center, Vec3 target, float reach) {
        double height = target.y - center.y;
        if (height < 0) {
            Fire was = FIRES.remove(center);
            // A held one goes off with vanilla's own bang; this is the moment it was let go.
            SetPieceClient.play(Piece.TIME_BURST, center.add(0, -.95, 0), center, was != null && was.held ? 3 : 1.4F, -1, center.hashCode());
            return;
        }
        Fire fire = FIRES.computeIfAbsent(center, at -> new Fire(at, reach));
        fire.seen = level.getGameTime();
        fire.held = height < TimeBlasts.CUE_FRONT;
        if (!fire.held) { fire.front = height - TimeBlasts.CUE_FRONT; fire.last = Math.min(fire.last, fire.front); }
    }

    static void tick(ClientLevel level) {
        if (FIRES.isEmpty()) return;
        long now = level.getGameTime();
        FIRES.values().removeIf(f -> now - f.seen > STALE || now < f.seen || f.front >= f.reach);
        for (Fire fire : FIRES.values()) {
            fire.last = fire.front;
            if (!fire.held) fire.front = Math.min(fire.reach, fire.front + TimeGeometry.blastStep(ClientTimeFlow.rate(fire.center)));
        }
    }
}

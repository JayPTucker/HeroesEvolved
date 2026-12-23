package com.jayptucker.heroesevolved.redshift;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.newpower.Casts;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.List;

import static com.jayptucker.heroesevolved.redshift.RedshiftService.*;

import static com.jayptucker.heroesevolved.redshift.LateImages.IMAGES;

/**
 * Redshift's first run in Volume Two, Chapter One ({@code reborn/Girders}): not a move anyone can make, but one the story makes
 * for them the moment it wakes. It is a {@link Pass} like any other, so their light falls behind on the way and comes home to
 * them when they stop; only its path and its pace are the scene's.
 */
public final class FirstRun {
    private FirstRun() {}

    /** {@code p} has Redshift now: an image of them is left standing where they are, before they have moved. */
    public static void ready(ServerPlayer p) {
        IMAGES.fill(p);
        Run.extra(p);
    }

    /** They run along {@code points} from where they stand, there in {@code ticks}. */
    public static void begin(ServerPlayer p, List<Vec3> points, int ticks) {
        Paths.Path path = new Paths.Path();
        points.forEach(path::add);
        Casts.stop(p, First.class);
        Casts.start(new First(p, path, ticks));
    }

    /** It is over, wherever they had got to: the scene was cut short. */
    public static void stop(ServerPlayer p) { Casts.stop(p, First.class); }

    private static final class First extends Pass {
        First(ServerPlayer p, Paths.Path path, int ticks) {
            super(p);
            run(path, path.length() / (ticks - .01), false);
            pose(p, ArmPose.RS_LINE, ticks);
            sound(p, p.position(), RedshiftSounds.PASS, 1.4F, .6F);
        }
        /** The story is what is moving them: nothing they may or may not do now stops it. */
        @Override protected boolean loose() { return true; }
        @Override protected boolean arrived() {
            DeadStop.still(p);
            if (Run.road(p) != null) Arrival.start(p, Arrival.Kind.STOP, 1.4, 14, null);
            return false;
        }
    }
}

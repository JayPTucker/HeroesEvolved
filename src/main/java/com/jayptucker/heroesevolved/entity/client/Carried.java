package com.jayptucker.heroesevolved.entity.client;

import com.jayptucker.heroesevolved.client.RedshiftRunPose;
import com.jayptucker.heroesevolved.client.reborn.ColdFilm;
import com.jayptucker.heroesevolved.client.reborn.DoorFilm;
import com.jayptucker.heroesevolved.client.reborn.GirdersFilm;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * An actor in somebody's arms ({@link StoryActorEntity.Pose#CARRIED}). They are drawn from the body that has them, as it is drawn
 * this frame, never from where the server has put them: the two reach this player's game at different times, and at a run that
 * left Lily floating a yard behind whoever had saved her (Jay, December 23, 2026).
 */
public final class Carried {
    /** An actor's hips over their feet, and how far back somebody carried lies: along the arms, and well under the face of whoever has them. */
    static final float HIPS = .7F, LAID_BACK = 1.14F;
    /** Where their hips are held: this far in front of the middle of whoever has them, this high, and this far to the side their feet are. */
    private static final double AHEAD = .43, HIGH = .97, ACROSS = .12;

    /** Where their feet would be if they stood where they are held, which way they face, how far into the arms they are (0 to 1), and how wide they are drawn (1, but for somebody being folded away). */
    public record Hold(Vec3 feet, float yaw, float k, float wide) {}

    private Carried() {}

    /** Whose arms {@code actor} is in now, if anybody's: the scenes that carry somebody answer here. */
    static @Nullable Hold in(StoryActorEntity actor, float partial) {
        Hold hold = GirdersFilm.carries(actor, partial);
        if (hold == null) hold = ColdFilm.carries(actor, partial);
        return hold != null ? hold : DoorFilm.carries(actor, partial);
    }

    /** In {@code by}'s arms, {@code k} of the way there, feet to their left. */
    public static @Nullable Hold by(LivingEntity by, float k, float partial) { return by(by, k, 1, partial); }
    /** The same, {@code wide} of their width left. Whoever has them may be a good deal bigger than a player. */
    public static @Nullable Hold by(LivingEntity by, float k, float wide, float partial) {
        if (k <= 0) return null;
        float yaw = Mth.rotLerp(partial, by.yBodyRotO, by.yBodyRot);
        RedshiftRunPose.Stride run = RedshiftRunPose.of(by, partial);
        // Tipped forward into a run from the feet, and them with it.
        float tip = run == null ? 0 : run.tumble();
        double big = by instanceof net.minecraft.world.entity.player.Player ? 1 : by.getBbHeight() / 1.8, AHEAD = Carried.AHEAD * Math.sqrt(big), HIGH = Carried.HIGH * big;
        double ahead = AHEAD * Mth.cos(tip) + HIGH * Mth.sin(tip), high = HIGH * Mth.cos(tip) - AHEAD * Mth.sin(tip);
        Vec3 way = Vec3.directionFromRotation(0, yaw), left = Vec3.directionFromRotation(0, yaw - 90);
        return new Hold(by.getPosition(partial).add(way.scale(ahead)).add(left.scale(ACROSS)).add(0, high - HIPS, 0), yaw - 90, k, wide);
    }
}

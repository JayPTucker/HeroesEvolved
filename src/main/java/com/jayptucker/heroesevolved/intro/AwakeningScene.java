package com.jayptucker.heroesevolved.intro;

import com.jayptucker.heroesevolved.combat.Ultimates;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * How one of the new world's powers wakes, staged by the power itself. {@link PowerIntroService} runs it as it does every
 * awakening: the charge while the power takes hold, the release when it breaks out, and what follows until it hands back.
 * It is the same scene whatever woke it. In danger ({@link Who#danger}) the blow that would have ended them is part of it
 * ({@link Assailant}); with nobody there (a dawn, an Eclipse, a grant) the power does it to them alone.
 *
 * <p>One object per power for the whole server ({@link AwakeningScenes}): what a scene has to remember it keeps by player,
 * and lets go of in {@link #over}.
 */
public interface AwakeningScene {
    /**
     * Whose awakening it is, who it is for (themself, or an ally beside them), what from ({@code null}: nothing is wrong),
     * and the frame its shots are set in: where they stood and the level way they faced as it began, and which side of
     * that the camera is on (1 their right, -1 their left: whichever had fewer people standing in it).
     */
    record Who(ServerPlayer owner, LivingEntity ward, Danger.Peril peril, Vec3 frame, Vec3 facing, int side) {
        public Who(ServerPlayer owner, LivingEntity ward, Danger.Peril peril, Vec3 frame, Vec3 facing) { this(owner, ward, peril, frame, facing, 1); }
        public Who from(int side) { return new Who(owner, ward, peril, frame, facing, side); }
        public boolean danger() { return peril != null; }
        /** It is for somebody else, and they are still here. */
        public boolean ally() { return ward != owner && ward.isAlive() && !ward.isRemoved() && ward.level() == owner.level(); }
        public LivingEntity saved() { return ally() ? ward : owner; }
        public List<LivingEntity> threats(double radius) { return Danger.threats(owner, saved(), radius); }
        /** A point in the frame: {@code ahead}, to their right, and up. */
        public Vec3 at(double ahead, double right, double up) { return frame.add(facing.scale(ahead)).add(-facing.z * right, up, facing.x * right); }
    }

    /** A release that is seen the way the charge left it: no shot is sent, and the scene may send its own later. */
    Ultimates.Cam NONE = Ultimates.Cam.of(Vec3.ZERO, Vec3.ZERO);

    /** Whether it can answer a danger here and now. A power given in peace never waits for this. */
    default boolean can(ServerPlayer owner, LivingEntity ward) { return true; }
    /** What to tell them, as a language key, when it stirs and can't; null if it always can. */
    default String needs() { return null; }

    /** The first tick. */
    default void begin(Who who) {}
    /** Every tick of the charge, 1 to the last before the release. */
    default void charge(Who who, int age) {}
    /** The power breaks out. */
    void release(Who who);
    /** Every tick from the release on (0 is the release's own). */
    default void after(Who who, int tick) {}
    /** It is done ({@code whole}), or was cut short: let go of whatever it held. */
    default void over(ServerPlayer owner, boolean whole) {}

    /** Whether the scene itself ends {@code peril}, so the usual answer ({@link PerilRelease}) isn't given as well. */
    default boolean ends(Danger.Peril peril) { return false; }

    /** The charge's own shot, seen from {@link Who#side}, or null for the one every awakening has. (Asked once for each side.) */
    default Ultimates.Cam charging(Who who, int ticks) { return null; }
    /** The release's own shot, or null for the usual one. */
    default Ultimates.Cam releasing(Who who, int hold) { return null; }
}

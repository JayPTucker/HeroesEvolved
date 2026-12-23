package com.jayptucker.heroesevolved.aurora;

import com.jayptucker.heroesevolved.intro.Assailant;
import com.jayptucker.heroesevolved.intro.AwakeningScene;
import com.jayptucker.heroesevolved.intro.Danger;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Shots;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.aurora.AuroraService.*;

/**
 * How Aurora wakes: the lights come down out of the sky to them while the iron in the ground stirs, and break into a crown
 * of curtains (all of it one drawing, {@code Piece.AURORA_WAKE}). In danger the shots stop short before that: each one
 * meets a sudden curtain and bends away; and when it breaks, everyone who came at them is thrown and whatever iron they
 * had on or in their hands is torn off them.
 */
public final class AuroraWakes implements AwakeningScene {
    /** How far out a shot is met, and when before it breaks the last blow comes. */
    private static final double MET = 2.6;
    private static final int LANDS = AuroraMotion.AWAKENED - 8, STRIPS = 6;
    private record Scene(Assailant foe, Set<UUID> turned) {}
    private final Map<UUID, Scene> scenes = new HashMap<>();

    @Override public void begin(Who who) {
        scenes.put(who.owner().getUUID(), new Scene(Assailant.of(who, 16), new HashSet<>()));
        waking(who.owner(), true);
    }

    @Override public void charge(Who who, int age) {
        Scene s = scenes.get(who.owner().getUUID());
        if (s == null || !who.danger()) return;
        s.foe.comes(who.owner(), who.saved(), age, LANDS);
        ServerPlayer p = who.owner();
        Vec3 middle = Casts.centre(who.saved());
        if (s.foe.arrow() != null) meets(p, s, s.foe.arrow(), middle);
        for (Projectile shot : Shots.near(p, middle, 8)) meets(p, s, shot, middle);
    }
    /** A curtain where the shot would have come through, and off it goes along the face of it. */
    private void meets(ServerPlayer p, Scene s, Projectile shot, Vec3 middle) {
        if (s.turned.contains(shot.getUUID())) return;
        Vec3 at = Shots.meets(shot, middle, MET);
        if (at == null) return;
        s.turned.add(shot.getUUID());
        shot.setNoGravity(false);
        Shots.turn(shot, Shots.slide(shot, at, middle), null);
        show(p, Piece.AURORA_RIPPLE, at, at.add(at.subtract(middle).normalize()), 1.7, null);
        sound(p, at, SoundEvents.CONDUIT_ACTIVATE, .9F, 1.6F);
        sound(p, at, SoundEvents.CHAIN_HIT, .7F, 1.7F);
    }

    @Override public void release(Who who) {
        ServerPlayer p = who.owner();
        awaken(p);
        // Out to whoever it is for: a second ring from where they stand.
        if (who.ally() && who.ward().distanceTo(p) > 5) Repulse.wave(p, who.ward().position().add(0, .1, 0), 7, 2, 1.5, null, 0);
    }
    @Override public void after(Who who, int tick) {
        if (tick != STRIPS || !who.danger()) return;
        int n = 0;
        for (LivingEntity t : who.threats(12)) if (Iron.armoured(t) || Iron.armed(t)) if (n++ < 6) Pull.strip(who.owner(), t);
    }
    @Override public void over(ServerPlayer p, boolean whole) {
        scenes.remove(p.getUUID());
        if (!whole) waking(p, false);
    }
}

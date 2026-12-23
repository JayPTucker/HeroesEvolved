package com.jayptucker.heroesevolved.sunborn;

import com.jayptucker.heroesevolved.intro.Assailant;
import com.jayptucker.heroesevolved.intro.AwakeningScene;
import com.jayptucker.heroesevolved.intro.Danger;
import com.jayptucker.heroesevolved.newpower.Casts;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.sunborn.SunbornService.*;

/**
 * How Sunborn wakes: a sun comes up at their back, a moon crosses it, and the whole of the day goes into them until one
 * bead of it is left; then the bead breaks (all of it one drawing, {@code Piece.SUN_WAKE}). In danger somebody has them on
 * the open ground, and gets the flash in the face as they swing.
 */
public final class SunbornWakes implements AwakeningScene {
    private final Map<UUID, Assailant> foes = new HashMap<>();

    /** Out where there is a day to take in. */
    @Override public boolean can(ServerPlayer owner, LivingEntity ward) { return Danger.openSky(owner); }
    @Override public String needs() { return "awakening.heroesevolved.needs_day"; }

    @Override public void begin(Who who) {
        foes.put(who.owner().getUUID(), Assailant.of(who, 16));
        waking(who.owner(), true);
    }
    /** The swing is on its way as the bead breaks: it never lands. */
    @Override public void charge(Who who, int age) {
        Assailant foe = foes.get(who.owner().getUUID());
        if (foe != null && who.danger()) foe.comes(who.owner(), who.saved(), age, SunbornMotion.AWAKENED + 1);
    }
    @Override public void release(Who who) {
        ServerPlayer p = who.owner();
        awaken(p);
        Vec3 from = p.position();
        if (who.ally() && who.ward().distanceTo(p) > 4) {
            from = who.ward().position();
            Flash.burst(p, who.ward().getEyePosition(), p.getLookAngle(), 9, -1, 80);
        }
        // Whoever came at them gets the most of it.
        for (LivingEntity t : who.threats(8)) {
            Vec3 away = t.position().subtract(from).multiply(1, 0, 1);
            Casts.move(t, (away.lengthSqr() < 1e-4 ? p.getLookAngle().multiply(1, 0, 1) : away).normalize().scale(1.35).add(0, .42, 0));
        }
    }
    @Override public void over(ServerPlayer p, boolean whole) {
        foes.remove(p.getUUID());
        if (!whole) waking(p, false);
    }
}

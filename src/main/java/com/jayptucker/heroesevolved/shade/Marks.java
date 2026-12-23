package com.jayptucker.heroesevolved.shade;

import com.jayptucker.heroesevolved.network.ShadeMarkPayload;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * What a Shade has done to somebody's body or shadow, said to everyone who can see them: the client draws that body, and the
 * shadow it throws, to match. Whoever does it says so again while it lasts, so a late watcher sees it too.
 */
public enum Marks {
    /** Shade has hold of its shadow: the shadow's edge lights up. */
    GRIPPED,
    /** Sunk in its own shadow; the value is how deep, 1 its whole height. */
    SUNK,
    /** It has no shadow, and has gone grey: cut loose, or run off. */
    PARTED,
    /** A friend's shadow lies over it: it casts none, and shows less. */
    SHELTERED,
    /** The runaway, at {@code at}. */
    RUNAWAY,
    /** A shadow sent on ahead, at {@code at}; the value is the face it lies on. */
    SCOUT,
    /** A shadow standing up at {@code at} and doing what its owner does. */
    DOUBLE,
    /** Its own shadow has got up and stands at {@code at}. */
    LOOSE,
    /** Its arm is caught by its own shadow. */
    ARMED,
    /** Asleep on its feet. */
    ASLEEP,
    /** Carrying a light in a closed hand; the value is how many. */
    CARRIES,
    /** Rot runs along its shadow ({@code entropy/MothEaten}): how far, from the feet, 0 to 1. Below 0 it only goes by, and does no harm. */
    HOLED;

    private static final Marks[] ALL = values();
    public static Marks byId(int id) { return id >= 0 && id < ALL.length ? ALL[id] : null; }

    public void on(Entity body, double value, int ticks, Vec3 at) {
        if (body.level().isClientSide) return;
        try { PacketDistributor.sendToPlayersTrackingEntityAndSelf(body, new ShadeMarkPayload(body.getId(), ordinal(), (float) value, ticks, at)); }
        catch (RuntimeException ignored) { /* A game-test fake player has no connection. */ }
    }
    public void on(Entity body, double value, int ticks) { on(body, value, ticks, body.position()); }
    public void off(Entity body) { on(body, 0, 0, body.position()); }
}

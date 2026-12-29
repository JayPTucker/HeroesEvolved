package com.jayptucker.heroesevolved.redshift;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Red light with a clock running slow in it, whoever holds it: a runner's own, along their road ({@link SlowLight}), and what the Red Signal Lamp does round whoever wears it
 * ({@code relic/OnRed}). Whatever the rest of the mod asks about slowed light, {@link SlowLight} asks of all of them.
 */
public interface RedLight {
    ServerPlayer owner();
    ServerLevel where();
    /** Circles, all of one reach: a road's worth, or the one round whoever stands in it. */
    List<Vec3> centres();
    double reach();
    /** One tick in this many. */
    int slows();
    boolean over();
}

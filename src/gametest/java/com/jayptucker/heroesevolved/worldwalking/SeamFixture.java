package com.jayptucker.heroesevolved.worldwalking;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.worldwalking.Shards.SHARDS;
import static com.jayptucker.heroesevolved.worldwalking.WorldwalkingGeometry.*;


/** Seams for a test of another power's: two of {@code owner}'s, upright, that open onto each other. */
public final class SeamFixture {
    private SeamFixture() {}
    public static void two(ServerPlayer owner, Vec3 a, Vec3 b) {
        for (Vec3 at : new Vec3[]{a, b}) Seams.open(owner, at, new Vec3(0, 1, 0), THROWN_LENGTH, WIDEST, false, SHARDS.send(owner), SEAM_TICKS);
    }
}

package com.jayptucker.heroesevolved.story.companion;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;

/** For the tests of other packages: whether this world's Peter went into the hole, without the End. Put back by {@link #close}. */
public final class PeterTestSupport implements AutoCloseable {
    private final MinecraftServer server;
    private final CompoundTag before;

    public PeterTestSupport(MinecraftServer server, boolean crossed) {
        this.server = server;
        before = PeterData.get(server).save(new CompoundTag(), server.registryAccess());
        CompoundTag now = before.copy();
        now.putBoolean("crossed", crossed);
        put(now);
    }
    private void put(CompoundTag tag) {
        server.overworld().getDataStorage().set(NAME, PeterData.load(tag, server.registryAccess()));
    }
    @Override public void close() { put(before); }

    private static final String NAME = com.jayptucker.heroesevolved.HeroesEvolved.MOD_ID + "_peter";
}

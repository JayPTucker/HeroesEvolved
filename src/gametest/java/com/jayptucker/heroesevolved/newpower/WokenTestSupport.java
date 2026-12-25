package com.jayptucker.heroesevolved.newpower;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;

import java.util.UUID;

/** For the tests of other packages: a world where nothing has woken in anybody, until {@link #wake}; closed, it is as it was. */
public final class WokenTestSupport implements AutoCloseable {
    private final MinecraftServer server;
    private final CompoundTag before;

    public WokenTestSupport(MinecraftServer server) {
        this.server = server;
        before = SleeperData.get(server).save(new CompoundTag(), server.registryAccess());
        SleeperData.get(server).all().clear();
    }
    /** The first new power has woken in somebody. */
    public void wake() { SleeperData.get(server).of(new UUID(7, 7)).woke = true; }

    @Override public void close() {
        SleeperData now = SleeperData.get(server);
        now.all().clear();
        now.all().putAll(SleeperData.load(before, server.registryAccess()).all());
    }
}

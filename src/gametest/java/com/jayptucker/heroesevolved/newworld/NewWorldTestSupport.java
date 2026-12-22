package com.jayptucker.heroesevolved.newworld;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/** For the tests of other packages: someone who has crossed already, and a fall that is over. */
public final class NewWorldTestSupport {
    /** On record as having crossed long ago, leaving {@code power} behind. */
    public static void crossed(MinecraftServer server, UUID id, String name, @Nullable ResourceLocation power) {
        NewWorldData.get(server).cross(id, new NewWorldData.Crossed(name, 0, 0, "end", power, 0, new ListTag(), BlockPos.ZERO, true, new ListTag(), false));
    }
    public static void forget(MinecraftServer server, UUID id) { NewWorldData.get(server).forget(id); }
    /** Nobody is falling any more. */
    public static void landed() { Landfall.forget(); }

    private NewWorldTestSupport() {}
}

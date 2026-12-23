package com.jayptucker.heroesevolved.newworld;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/** Previews only: puts it on record that somebody crossed, and with what, without the fall. */
public final class CrossedPreviewLink {
    private CrossedPreviewLink() {}

    public static void crossed(MinecraftServer server, UUID id, String name, @Nullable ResourceLocation power) {
        NewWorldData.get(server).cross(id, new NewWorldData.Crossed(name, 0, 0, "end", power, 0, new ListTag(), BlockPos.ZERO, true, new ListTag(), false));
    }
}

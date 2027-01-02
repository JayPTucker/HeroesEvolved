package com.jayptucker.heroesevolved.data;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;

/**
 * Once-per-player marks that must outlive death: a book handed out once, a note found once, a story lived once.
 * <p>
 * {@link Player#getPersistentData()} is not kept when a player respawns or comes back from the End. Only its
 * {@value Player#PERSISTED_NBT_TAG} part is copied to the new body ({@code ServerPlayer.restoreFrom}). Marks kept at the top
 * level were lost at every death, so a book everybody is given once was handed out again at the next login (December 2026).
 * Marks written there before this fix are still read, and moved across when they are.
 */
public final class LifelongFlags {
    private LifelongFlags() {
    }

    public static boolean has(Player player, String key) {
        CompoundTag data = player.getPersistentData();
        if (data.getCompound(Player.PERSISTED_NBT_TAG).getBoolean(key)) return true;
        if (!data.getBoolean(key)) return false;
        set(player, key); // An old mark, still on this body: keep it for good.
        return true;
    }

    public static void set(Player player, String key) {
        CompoundTag data = player.getPersistentData();
        CompoundTag kept = data.getCompound(Player.PERSISTED_NBT_TAG);
        kept.putBoolean(key, true);
        data.put(Player.PERSISTED_NBT_TAG, kept);
        data.remove(key);
    }

    public static void clear(Player player, String key) {
        CompoundTag data = player.getPersistentData();
        data.remove(key);
        if (data.contains(Player.PERSISTED_NBT_TAG)) data.getCompound(Player.PERSISTED_NBT_TAG).remove(key);
    }
}

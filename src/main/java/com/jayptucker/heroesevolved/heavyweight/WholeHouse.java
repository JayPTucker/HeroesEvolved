package com.jayptucker.heroesevolved.heavyweight;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** The Whole House. */
final class WholeHouse {
    private WholeHouse() {}
    static boolean canUse(ServerPlayer p) { return false; }
    static boolean lift(ServerPlayer p) { return false; }
    static boolean again(ServerPlayer p) { return false; }
    static void tick(ServerLevel level) {}
    static void clear() {}
}

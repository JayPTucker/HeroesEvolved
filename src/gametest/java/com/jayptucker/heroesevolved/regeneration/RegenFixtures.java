package com.jayptucker.heroesevolved.regeneration;

import net.minecraft.server.level.ServerPlayer;

/** What other packages' tests need of Regeneration. */
public final class RegenFixtures {
    private RegenFixtures() {}
    /** Plate on both arms. */
    public static void grow(ServerPlayer p) { for (Growth.Part part : new Growth.Part[]{Growth.Part.RIGHT_ARM, Growth.Part.LEFT_ARM}) Growths.GROWTHS.grow(p, part, Growth.PLATE); }
}

package com.jayptucker.heroesevolved.cryo;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.newpower.Techniques;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;

/** What nobody tells them the ice can do ({@link Techniques}): Snow Angel is here; the rest are where they happen, in {@link Stills}. */
final class CryoHidden {
    private CryoHidden() {}

    static boolean find(ServerPlayer p, String technique) { return Techniques.find(p, ModAbilities.CRYOKINESIS_ID, technique); }

    /** From a long way up into their own snow: it takes the fall, and keeps it, in their shape. */
    static boolean landed(ServerPlayer p, float fell) {
        if (fell < 8 || !CryoMoves.mine(p) || Snows.under(p) == null || !find(p, "snow_angel")) return false;
        Stills.angel(p, fell);
        CryoMoves.sound(p, p.position(), SoundEvents.POWDER_SNOW_FALL, 1.5F, .7F);
        return true;
    }
}

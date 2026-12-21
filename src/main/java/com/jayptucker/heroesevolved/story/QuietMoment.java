package com.jayptucker.heroesevolved.story;

import com.jayptucker.heroesevolved.events.Afk;
import com.jayptucker.heroesevolved.intro.PowerIntroService;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

/**
 * Whether a story scene may take this player now: an ordinary, quiet moment in the present. They are alive, at the
 * keyboard, in the Overworld, standing on dry ground, not burning, not hurt and not fought in the last ten seconds, not
 * in creative or spectator, asleep or riding, and not in a pod, the Last Day or an awakening. The way back's pull and its
 * Vibe vision wait for one. It was the future-self warning's check until that scene was scrapped (December 19, 2026).
 */
public final class QuietMoment {
    private QuietMoment() {}

    public static boolean now(ServerPlayer p) {
        return p != null && p.isAlive() && !p.isRemoved() && p.level().dimension() == Level.OVERWORLD
                && !p.isCreative() && !p.isSpectator() && !p.isSleeping() && !p.isPassenger()
                && p.onGround() && !p.isInWaterOrBubble() && !p.isInLava() && !p.isOnFire()
                && p.hurtTime == 0 && (p.getLastHurtByMob() == null || p.tickCount - p.getLastHurtByMobTimestamp() > 200)
                && !CryoChamberService.isInside(p) && !PrologueService.isMember(p) && !PrologueService.isWaiting(p)
                && !PowerIntroService.isActive(p) && Afk.here(p);
    }
}

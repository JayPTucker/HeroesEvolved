package com.jayptucker.heroesevolved.time;

import com.jayptucker.heroesevolved.sword.Katana;
import net.minecraft.server.level.ServerPlayer;

/**
 * What Space-Time needs Hiro's sword for (the user, December 24, 2026: "some of the space-time abilities will require hiro's sword
 * to use"). He never needed it to stop time; he needed it to aim. So whatever stops, slows or folds works without it, and whatever
 * puts a moment on an exact line doesn't:
 * <ul>
 *   <li>every cut that hangs in the air, and the five the core moves leave ({@link HangingCuts});</li>
 *   <li>{@link ThirteenthHour The Thirteenth Hour};</li>
 *   <li>Thousand Cuts, the Wayfinder's capstone ({@link Folds});</li>
 *   <li>Ten Paces, a hidden technique ({@link TimeTricks}).</li>
 * </ul>
 * Ten Past Ten, the Offense class's Super, works without it and reaches everyone in the circle with it ({@link TimeUltimates.TenPastTen}).
 * This is the only place that asks whether it is there.
 */
public final class HiroSword {
    private HiroSword() {}

    /**
     * Whether {@code p} can aim with it now: Space-Time is their own, it is in their main hand, and it still has a blade (time cracks
     * when it finishes Sylar, {@link TimeCrack}).
     */
    public static boolean aims(ServerPlayer p) { return Katana.ready(p) && master(p); }

    /** The same, for whatever only needs it on their back (Ten Paces starts with it in its sheath). */
    static boolean carries(ServerPlayer p) { return Katana.carries(p) && master(p); }

    private static boolean master(ServerPlayer p) { return SpaceTimeService.awakened(p) && !TimeCrack.cracked(p.getServer()); }

    /** Says what is missing for {@code what} (a {@code time.heroesevolved.needs_sword.} line), and returns false. */
    static boolean missing(ServerPlayer p, String what) {
        TimeMoves.say(p, TimeCrack.cracked(p.getServer()) ? "time.heroesevolved.sword_gone" : "time.heroesevolved.needs_sword." + what);
        return false;
    }
}

package com.jayptucker.heroesevolved.time;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The overcharge. Fill the {@link Dial}, take one second more, and with Hiro's sword in hand press Between Seconds and Rewrite the
 * Moment together: a thirteenth hour strikes. Nothing within {@link #REACH} blocks moves unless its owner has stopped
 * ({@link TimeStopService#keep}). It is safe for eight seconds and can be held for sixteen, and all of it is owed: when it is over
 * time stops for them instead, two seconds and one more for each they stayed past eight, unless a friend gives them one of theirs.
 */
public final class ThirteenthHour {
    /** How far it reaches, how long it can last, and how long standing still takes to count as standing still. */
    public static final double REACH = 48;
    public static final int MOST = 320, STILL = 2;
    /** Less than this in a tick is standing still (a body settling, a slow push). */
    private static final double MOVED = .035;

    private static final class Going { Vec3 at; int still; boolean going; }
    private static final Map<UUID, Going> GOING = new HashMap<>();

    private ThirteenthHour() {}

    /** Whether the two keys together would do anything, saying why when they wouldn't. */
    static boolean ready(ServerPlayer p) {
        if (!Dial.DIAL.ready(p)) return false;
        return HiroSword.aims(p) || HiroSword.missing(p, "hour");
    }

    static void strike(ServerPlayer p) {
        Going g = new Going();
        g.at = p.position();
        GOING.put(p.getUUID(), g);
        TimeSlowService.stop(p);
        TimeStopService.strike(p, REACH);
        TimeMoves.pose(p, ArmPose.TIME_THIRTEENTH, 24);
        TimeMoves.show(p, Piece.TIME_THIRTEENTH, p.position(), p.position().add(0, 1, 0), 1, p);
        TimeMoves.sound(p, p.position(), SoundEvents.BELL_RESONATE, 1.4F, .5F);
        TimeMoves.sound(p, p.position(), SoundEvents.BELL_BLOCK, 1.6F, .5F);
    }

    /** One tick of it; false when it can't go on. */
    static boolean go(ServerPlayer p, int over) {
        Going g = GOING.get(p.getUUID());
        if (g == null || !TimeStopService.hour(p) || over >= MOST - Reserve.SAFE_TICKS) return false;
        // The first beats are the strike itself, whatever the feet are doing.
        boolean moved = p.position().distanceToSqr(g.at) > MOVED * MOVED || p.swinging || Reserve.now(p) - Dial.DIAL.pool(p).surgeAt < 12;
        g.at = p.position();
        g.still = moved ? 0 : g.still + 1;
        boolean going = g.still < STILL;
        if (going != g.going) {
            g.going = going;
            Dial.DIAL.sync(p, true);
            if (!going) TimeMoves.sound(p, p.position(), ModSounds.TIME_UNSLOW.get(), .7F, 1.5F);
        }
        TimeStopService.keep(p, going);
        if (over > 0 && over % 20 == 0) TimeMoves.sound(p, p.position(), SoundEvents.BELL_BLOCK, 1, .5F + over / 640F);
        return true;
    }

    /** Whether time is running round them because they are standing still. */
    static boolean waiting(ServerPlayer p) { Going g = GOING.get(p.getUUID()); return g != null && !g.going; }

    /** What is owed for {@code held} ticks: two seconds, and one for each past the eighth. */
    static int owes(int held) { return 40 + Math.max(0, held - Reserve.SAFE_TICKS); }

    static void over(ServerPlayer p, int ticks) {
        GOING.remove(p.getUUID());
        if (TimeStopService.hour(p)) TimeStopService.stop(p);
        if (!p.isAlive() || p.isRemoved()) return;
        // Whoever is in the middle of dying, leaving or a scene isn't stopped on top of it.
        if (com.jayptucker.heroesevolved.cutscene.CutsceneGuard.watching(p)) { Dial.DIAL.woken(p); return; }
        SpaceTimeSkills.holdFor(p, p, ticks);
        TimeMoves.show(p, Piece.TIME_OWED, p.position(), p.position().add(0, 1, 0), ticks / 20.0, p);
        TimeMoves.sound(p, p.position(), SoundEvents.BELL_BLOCK, 1.4F, .4F);
        TimeMoves.say(p, "time.heroesevolved.owed", (ticks + 19) / 20);
    }

    /** Whether this player is standing still for an Hour they took. */
    public static boolean owing(ServerPlayer p) { return Dial.DIAL.spent(p) && p.getUUID().equals(SpaceTimeSkills.holder(p)); }

    /** A hand on the shoulder of somebody who is paying for it: one of that friend's own seconds, whatever their power, and it's enough. */
    static boolean wake(ServerPlayer friend, ServerPlayer owing) {
        if (friend == owing || !owing(owing) || !Allies.allied(friend, owing)) return false;
        SpaceTimeSkills.letGo(owing.getServer(), owing);
        Dial.DIAL.woken(owing);
        TimeMoves.show(friend, Piece.SECOND_GIVEN, friend.position().add(0, 1.3, 0), owing.position().add(0, 1.2, 0), 20, owing);
        TimeMoves.sound(friend, owing.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 1, 1.4F);
        TimeMoves.say(owing, "time.heroesevolved.woken", friend.getDisplayName());
        return true;
    }

    static void forget(ServerPlayer p) { GOING.remove(p.getUUID()); if (TimeStopService.hour(p)) TimeStopService.stop(p); }
    static void clear() { GOING.clear(); }
}

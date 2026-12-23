package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.SleeperData;
import com.jayptucker.heroesevolved.newpower.Sleepers;
import com.jayptucker.heroesevolved.village.Days;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

/**
 * Which of the new world's powers wait for the story (docs/volume-two-chapter-one.md): the one question
 * {@code events/AwakeningService.answers} (every danger) and {@code newpower/Sleepers.wake} (every dawn) ask.
 * <ul>
 *   <li>Only those the story waits for ({@link Reborn#waitsFor}), and only while it runs: anyone who joins later, and every
 *   world without it, wakes as before.</li>
 *   <li>None of them wakes before the girders have fallen, or {@link #NIGHTS} nights have gone by.</li>
 *   <li>Aurora and Sunborn wait for the tracker, or for {@link #LONG} nights after the girders.</li>
 *   <li>Worldwalking goes its own way and is never held.</li>
 * </ul>
 */
public final class Holding {
    /** Nights in the new world after which nothing waits for the girders, and nights after the girders the last two wait for the tracker. */
    static final int NIGHTS = 3, LONG = 10;

    private Holding() {}

    /** Whether {@code power} (its path) is kept asleep in {@code p} for the story. */
    public static boolean holds(ServerPlayer p, @Nullable String power) {
        MinecraftServer server = p.getServer();
        if (server == null || power == null || NewPowers.WORLDWALKING.getPath().equals(power) || !NewPowers.is(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, power))
                || !Reborn.running(server) || !Reborn.waitsFor(server, p.getUUID())) return false;
        SleeperData.Sleeper s = SleeperData.get(server).sleeper(p.getUUID());
        return holds(Reborn.beat(server), pair(power), Days.clock(server.overworld()), s == null ? SleeperData.Sleeper.NEVER : s.given, RebornData.get(server).fell);
    }

    static boolean pair(String power) { return NewPowers.AURORA.getPath().equals(power) || NewPowers.SUNBORN.getPath().equals(power); }

    /** The same from the numbers alone: {@code now}, when it lay down in them ({@code given}) and when the girders {@code fell}, all by the calendar. */
    static boolean holds(Beat beat, boolean pair, long now, long given, long fell) {
        if (!beat.before(pair ? Beat.TRACKER : Beat.GIRDERS)) return false;
        // (Put in them by hand, with no day to count from: nothing is held, the girders down or not.)
        if (given == SleeperData.Sleeper.NEVER) return false;
        long from = pair && fell >= 0 ? fell : given;
        return now < Sleepers.dawn(from) + ((pair ? LONG : NIGHTS) - 1) * Days.DAY;
    }
}

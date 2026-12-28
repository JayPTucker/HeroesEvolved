package com.jayptucker.heroesevolved.mission;

import com.jayptucker.heroesevolved.dungeon.Dungeons;
import com.jayptucker.heroesevolved.nights.Nights;
import com.jayptucker.heroesevolved.reborn.BarnNight;
import com.jayptucker.heroesevolved.reborn.Listeners;
import com.jayptucker.heroesevolved.reborn.NightCall;
import com.jayptucker.heroesevolved.reborn.NoonTower;
import com.jayptucker.heroesevolved.reborn.Ship;
import com.jayptucker.heroesevolved.reborn.LastNight;
import com.jayptucker.heroesevolved.reborn.ThirdMast;
import com.jayptucker.heroesevolved.reborn.Tour;
import com.jayptucker.heroesevolved.reborn.Underneath;
import com.jayptucker.heroesevolved.turning.Turning;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Predicate;

/**
 * The new world's quest and story missions, and the one question about them: is this player in the middle of one, where they
 * stand now? Whoever dies in one keeps everything they carry ({@link KeptBelongings}). The way to a mission isn't part of it, and
 * neither is a place its story has left, unless it is a dungeon. A new mission is a line in {@link #ALL}.
 */
public final class Missions {
    /** One of them: its name in the log, and whether a player (alive, or dying at this moment) is in the middle of it. */
    public record Mission(String id, Predicate<ServerPlayer> in) {}

    public static final List<Mission> ALL = List.of(
            new Mission("tour", Tour::in),
            new Mission("barn", BarnNight::in),
            new Mission("first_night", Nights::inFirst),
            new Mission("ship", Ship::in),
            new Mission("dungeon", Dungeons::in),
            new Mission("noonday", NoonTower::in),
            new Mission("flare", Turning::in),
            new Mission("crash", Listeners::in),
            new Mission("guynorman", Underneath::in),
            new Mission("night", NightCall::in),
            new Mission("mast", ThirdMast::in),
            new Mission("last", LastNight::in));

    private Missions() {}

    /** The mission {@code p} is in the middle of, or null. */
    public static @Nullable String at(ServerPlayer p) {
        for (Mission m : ALL) if (m.in.test(p)) return m.id;
        return null;
    }
}

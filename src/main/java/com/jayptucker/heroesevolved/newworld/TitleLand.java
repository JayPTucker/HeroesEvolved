package com.jayptucker.heroesevolved.newworld;

import com.jayptucker.heroesevolved.story.prologue.FilmChunks;
import com.jayptucker.heroesevolved.town.FirstTown;
import com.jayptucker.heroesevolved.town.TownAhead;
import com.jayptucker.heroesevolved.village.VillageTickets;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * The land the volume's title is filmed over ({@link VolumeGeometry}): its lens leaves the crater and flies to the first town,
 * while the player lies where they struck and their server sends them only the land round that. So the town is made and kept
 * loaded from before the fall, and while the title plays what they are sent is centred between the two, then goes along with
 * the lens a little ahead of it ({@link FilmChunks}). However near a server or a player's own settings have them see, what
 * the lens looks at is the world itself; where they see far enough, the crater never leaves it, and nothing has to come back.
 */
public final class TitleLand {
    /** How much of the town's land is made and kept, in chunks each way from its bell: its far side and what the lens sees past it. */
    static final int REACH = 11;
    /** The land goes this many ticks ahead of the lens, and is centred anew this often. */
    static final int AHEAD = 20, OFTEN = 5;

    private TitleLand() {}

    private static String key(UUID id) { return "title_land:" + id; }

    /** The first town's land is made, if it isn't, and kept for {@code id} until {@link #done}. */
    static void hold(ServerLevel world, UUID id) {
        BlockPos bell = FirstTown.bell(world);
        if (bell != null) VillageTickets.hold(world, bell, key(id), REACH);
    }

    /** What the title looks at from {@code at}, where somebody struck: the middle of the first town, or null where there is none near enough. */
    static @Nullable Vec3 town(ServerLevel world, Vec3 at) {
        var town = TownAhead.place(world);
        return town == null || !VolumeGeometry.seen(at, town.middle()) ? null : town.middle();
    }

    /** The title plays for {@code p}, who struck at {@code at}, {@code t} ticks of it gone: they are sent what it flies over on its way to {@code town}. */
    static void play(ServerPlayer p, ServerLevel world, Vec3 at, Vec3 town, long t) {
        if (!FilmChunks.watching(p)) {
            long began = world.getGameTime() - t;
            FilmChunks.watch(p, world, (own, view) -> center(own, at, town, world.getGameTime() - began, view));
        } else if (t % OFTEN == 0) FilmChunks.follow(p);
    }

    /** Where what they are sent is centred {@code t} ticks in, for someone in chunk {@code own} who is sent {@code view} chunks each way. */
    static ChunkPos center(ChunkPos own, Vec3 at, Vec3 town, float t, int view) {
        ChunkPos from = FilmChunks.toward(own, new ChunkPos(BlockPos.containing(town)), view);
        // Between where the lens comes to rest and the town: the farther they are sent, the nearer the lens, and the crater stays.
        Vec3 to = VolumeGeometry.rest(at, town, view * 16).lerp(town, Math.min(.5, 4.0 / view));
        double k = Math.min(1, VolumeGeometry.flown(t + AHEAD) * 1.08);
        return new ChunkPos((int) Math.round(Mth.lerp(k, from.x, (to.x - 8) / 16)), (int) Math.round(Mth.lerp(k, from.z, (to.z - 8) / 16)));
    }

    /** It is over for {@code p}: they are sent what is round them, and the town is left to whoever is in it. */
    static void done(ServerPlayer p) {
        if (FilmChunks.watching(p)) FilmChunks.release(p);
        done(p.getUUID());
    }
    static void done(UUID id) { VillageTickets.release(key(id)); }
}

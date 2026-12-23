package com.jayptucker.heroesevolved.admin;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.mojang.authlib.GameProfile;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Players who are not on the server: found from the world's saved player files ({@code playerdata/<uuid>.dat}) and
 * the server's user cache, and read for the admin menu. Reading never writes: a saved player is loaded into a
 * throwaway body that is never added to a level, so the menu describes them with the same services it uses for an
 * online player ({@link AdminService}'s {@code describe}). Edits go through {@link OfflineEdits}, never into the file.
 */
public final class OfflinePlayers {
    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9_]{1,16}");
    /** The most offline players one menu refresh lists; a search narrows the rest. */
    public static final int LISTED = 200;

    /** A saved body, kept until its file changes. */
    private record Read(long modified, ServerPlayer body) {}
    private static final Map<UUID, Read> READS = new HashMap<>();

    private OfflinePlayers() {}

    public static boolean online(MinecraftServer server, UUID id) {
        return server.getPlayerList().getPlayer(id) != null;
    }

    private static Path dir(MinecraftServer server) {
        return server.getWorldPath(LevelResource.PLAYER_DATA_DIR);
    }

    public static Path file(MinecraftServer server, UUID id) {
        return dir(server).resolve(id + ".dat");
    }

    /** Whether the world has saved data for them (they have joined before). */
    public static boolean saved(MinecraftServer server, UUID id) {
        return Files.isRegularFile(file(server, id));
    }

    /** The name they last played under, or their UUID when the user cache has forgotten it. */
    public static String name(MinecraftServer server, UUID id) {
        ServerPlayer online = server.getPlayerList().getPlayer(id);
        if (online != null) return online.getName().getString();
        String waiting = OfflineEdits.get(server).name(id);
        if (waiting != null) return waiting;
        var cache = server.getProfileCache();
        return cache == null ? id.toString() : cache.get(id).map(GameProfile::getName).orElse(id.toString());
    }

    /**
     * Finds a player who is not online, by name or UUID. Only someone the server knows counts: a saved player file, a
     * user-cache entry or edits already waiting for them. A typo never queues edits for nobody.
     * <p>
     * Never {@code GameProfileCache.get(name)}: a name it lacks is looked up at Mojang (a stranger called "Away" once
     * appeared in the list for the search "away"), and an offline-mode server makes one up. Names come from the
     * world's own record ({@link OfflineEdits#seen}) and the cache by UUID, which only reads what is stored.
     */
    public static Optional<GameProfile> find(MinecraftServer server, String nameOrUuid) {
        String text = nameOrUuid.trim();
        UUID id = uuid(text);
        if (id != null) {
            if (online(server, id) || !known(server, id)) return Optional.empty();
            return Optional.of(new GameProfile(id, name(server, id)));
        }
        if (!NAME.matcher(text).matches() || server.getPlayerList().getPlayerByName(text) != null) return Optional.empty();
        var ids = new java.util.LinkedHashSet<>(OfflineEdits.get(server).named());
        ids.addAll(savedIds(server));
        for (UUID known : ids)
            if (!online(server, known) && name(server, known).equalsIgnoreCase(text)) return Optional.of(new GameProfile(known, name(server, known)));
        return Optional.empty();
    }

    public static boolean known(MinecraftServer server, UUID id) {
        if (saved(server, id) || OfflineEdits.get(server).has(id)) return true;
        var cache = server.getProfileCache();
        return cache != null && cache.get(id).isPresent();
    }

    static UUID uuid(String text) {
        if (text.length() != 36) return null;
        try { return UUID.fromString(text); } catch (IllegalArgumentException e) { return null; }
    }

    /** Everyone with a saved player file. */
    public static List<UUID> savedIds(MinecraftServer server) {
        List<UUID> ids = new ArrayList<>();
        try (Stream<Path> files = Files.list(dir(server))) {
            files.forEach(path -> {
                String file = path.getFileName().toString();
                if (file.endsWith(".dat")) {
                    UUID id = uuid(file.substring(0, file.length() - 4));
                    if (id != null) ids.add(id);
                }
            });
        } catch (IOException ignored) {
            // No playerdata folder yet: nobody has been saved.
        }
        return ids;
    }

    /**
     * Offline players for the menu: those with edits waiting first, then most recently saved, matching {@code filter}
     * (part of a name or UUID; empty lists everyone), at most {@link #LISTED}.
     */
    public static List<UUID> list(MinecraftServer server, String filter) {
        String needle = filter.trim().toLowerCase(Locale.ROOT);
        var ids = new java.util.LinkedHashSet<>(OfflineEdits.get(server).players());
        savedIds(server).stream()
                .sorted(java.util.Comparator.comparingLong((UUID id) -> modified(server, id)).reversed())
                .forEach(ids::add);
        // Someone the world saw join but who has no file yet (a whole name typed into the search) can still be found.
        if (!needle.isEmpty()) find(server, filter).ifPresent(profile -> ids.add(profile.getId()));
        return ids.stream()
                .filter(id -> !online(server, id))
                .filter(id -> needle.isEmpty() || id.toString().contains(needle)
                        || name(server, id).toLowerCase(Locale.ROOT).contains(needle))
                .limit(LISTED)
                .toList();
    }

    private static long modified(MinecraftServer server, UUID id) {
        try { return Files.getLastModifiedTime(file(server, id)).toMillis(); } catch (IOException e) { return 0; }
    }

    /**
     * Their saved state, loaded into a body that is never added to a level, or empty if the world has none. Read-only:
     * nothing here writes the file, so a player who joins while the menu is reading them loads exactly what was saved.
     */
    public static Optional<ServerPlayer> read(MinecraftServer server, UUID id) {
        if (online(server, id)) return Optional.empty();
        Path path = file(server, id);
        if (!Files.isRegularFile(path)) return Optional.empty();
        long modified = modified(server, id);
        Read cached = READS.get(id);
        if (cached != null && cached.modified() == modified) return Optional.of(theirs(server, id, cached.body()));
        try {
            CompoundTag tag = NbtIo.readCompressed(path, NbtAccounter.unlimitedHeap());
            tag = DataFixTypes.PLAYER.updateToCurrentVersion(server.getFixerUpper(), tag, NbtUtils.getDataVersion(tag, -1));
            ServerPlayer body = new FakePlayer(server.overworld(), new GameProfile(id, name(server, id)));
            body.load(tag);
            if (READS.size() >= LISTED) READS.clear();
            READS.put(id, new Read(modified, body));
            return Optional.of(theirs(server, id, body));
        } catch (Exception e) {
            HeroesEvolved.LOGGER.warn("[Admin] Couldn't read saved data for {}: {}", id, e.toString());
            return Optional.empty();
        }
    }

    /** Without a power that is somebody else's by now, which only their file still says they have. */
    private static ServerPlayer theirs(MinecraftServer server, UUID id, ServerPlayer body) {
        var powers = com.jayptucker.heroesevolved.ability.service.PlayerAbilityService.getData(body);
        if (powers.assignedPower().filter(e -> com.jayptucker.heroesevolved.data.PowerOwnershipSavedData.gone(server, id, e.getKey())).isPresent())
            body.setData(com.jayptucker.heroesevolved.data.ModDataAttachments.PLAYER_ABILITIES, powers.clearAssignedPower());
        return body;
    }

    /** When their file was last saved, for the menu. */
    public static String lastSeen(MinecraftServer server, UUID id) {
        if (!saved(server, id)) return "offline, never joined this world";
        long minutes = Math.max(0, (System.currentTimeMillis() - modified(server, id)) / 60_000);
        String ago = minutes < 1 ? "just now" : minutes < 60 ? minutes + " min ago"
                : minutes < 2880 ? minutes / 60 + " h ago" : minutes / 1440 + " days ago";
        return "offline, saved " + ago;
    }

    /** Forgets cached reads (a test wants a fresh read). */
    public static void forget() {
        READS.clear();
    }
}

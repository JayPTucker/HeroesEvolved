package com.jayptucker.heroesevolved.admin;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.network.AdminActionPayload;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Edits an operator made to a player who was offline, saved with the world and applied the moment they join.
 * <p>
 * Nothing here writes a player's own file. An edit waits as the same request the menu or a command would have made,
 * and at login it runs through the same code an online edit runs through ({@link AdminService#applyWaiting} for menu
 * actions, the command dispatcher for chat commands), so there is no second copy of any rule. The server handles a
 * login and an admin request on one thread, one after the other: a request either finds the player online and applies
 * at once, or finds them offline and waits here; the login drains the queue before anything else can ask. A player
 * who joins while their edits are being queued therefore never loads half an edit, and nothing can overwrite them.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class OfflineEdits extends SavedData {
    static final String DATA_NAME = "heroesevolved_offline_edits";
    /** Edits one player may have waiting; more is almost certainly a mistake. */
    public static final int MAX_PER_PLAYER = 32;
    /** The {@link Edit#action} of a chat command. */
    public static final String COMMAND = "COMMAND";
    /** Stands for the player's name in a waiting command, filled in with the name they join under. */
    public static final String NAME = "{player}";

    /**
     * One waiting edit: a menu action (by its enum name, so a renumbered enum never changes what a save means) or a
     * chat command and the permission level it was typed with. {@code label} is what the menu shows.
     */
    public record Edit(String action, String argument, int value, int permission, String by, String label, long made) {
        public boolean command() { return COMMAND.equals(action); }

        CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putString("action", action); tag.putString("argument", argument); tag.putInt("value", value);
            tag.putInt("permission", permission); tag.putString("by", by); tag.putString("label", label);
            tag.putLong("made", made);
            return tag;
        }

        static Edit load(CompoundTag tag) {
            return new Edit(tag.getString("action"), tag.getString("argument"), tag.getInt("value"),
                    tag.getInt("permission"), tag.getString("by"), tag.getString("label"), tag.getLong("made"));
        }
    }

    private final Map<UUID, List<Edit>> waiting = new LinkedHashMap<>();
    /**
     * The name each player last joined under, kept for good: the user cache forgets names after a month (and a test
     * server has none), but an operator still types a name to find someone who has been away longer.
     */
    private final Map<UUID, String> names = new HashMap<>();
    /** What the last login applied, per player, for the menu's status. Not saved: it is news, not state. */
    private static final Map<UUID, List<String>> APPLIED = new HashMap<>();

    public static OfflineEdits get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(OfflineEdits::new, OfflineEdits::load), DATA_NAME);
    }

    public boolean has(UUID player) { return waiting.containsKey(player); }
    public Set<UUID> players() { return Set.copyOf(waiting.keySet()); }
    public List<Edit> pending(UUID player) { return List.copyOf(waiting.getOrDefault(player, List.of())); }
    /** The name a player last joined under (or had when edits were queued for them), or null. */
    public String name(UUID player) { return names.get(player); }
    public Set<UUID> named() { return Set.copyOf(names.keySet()); }

    /** Records the name a player joined under. */
    public void seen(UUID player, String name) {
        if (!name.equals(names.put(player, name))) setDirty();
    }
    public static List<String> applied(UUID player) { return APPLIED.getOrDefault(player, List.of()); }

    /** Menu actions that set a value: a newer one replaces an older one still waiting, so the queue reads as the result. */
    private static final Set<String> SETTERS = Set.of("SET_LEVEL", "SET_ATTENTION", "SET_CLASS", "TOGGLE_GOD_MODE",
            "TOGGLE_UNLIMITED_ENERGY", "RESET_PROGRESS");

    /** Queues an edit; false if they already have {@link #MAX_PER_PLAYER} waiting. */
    public boolean queue(UUID player, String name, Edit edit) {
        List<Edit> list = waiting.computeIfAbsent(player, id -> new ArrayList<>());
        if (SETTERS.contains(edit.action())) list.removeIf(old -> old.action().equals(edit.action()));
        // A reset wipes Level and Mastery, so waiting level or Mastery changes before it would be lost anyway.
        if (edit.action().equals("RESET_PROGRESS")) list.removeIf(old -> old.action().equals("SET_LEVEL") || old.action().equals("ADD_MASTERY"));
        if (list.size() >= MAX_PER_PLAYER) return false;
        list.add(edit);
        names.put(player, name);
        setDirty();
        return true;
    }

    /** Drops one waiting edit by its place in the list (0 first), or all of them with -1. Returns what was dropped. */
    public List<Edit> cancel(UUID player, int index) {
        List<Edit> list = waiting.get(player);
        if (list == null) return List.of();
        List<Edit> dropped;
        if (index < 0) { dropped = List.copyOf(list); list.clear(); }
        else if (index < list.size()) dropped = List.of(list.remove(index));
        else dropped = List.of();
        if (list.isEmpty()) waiting.remove(player);
        if (!dropped.isEmpty()) setDirty();
        return dropped;
    }

    private List<Edit> take(UUID player) {
        List<Edit> list = waiting.remove(player);
        if (list != null) setDirty();
        return list == null ? List.of() : list;
    }

    /**
     * Applies everything waiting for a player who just joined, in the order it was queued, then tells the operators.
     * Runs last among login handlers, so the power, Mastery and stamina syncs other handlers send are already out
     * and each edit's own sync wins. Each edit leaves the queue before it runs: one that fails is logged, never
     * retried at every login.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && player.getServer() != null) {
            get(player.getServer()).seen(player.getUUID(), player.getGameProfile().getName());
            apply(player);
        }
    }

    /** What {@link #login} does; public for tests. Returns one line per edit applied. */
    public static List<String> apply(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        if (server == null) return List.of();
        OfflineEdits data = get(server);
        List<Edit> edits = data.take(player.getUUID());
        if (edits.isEmpty()) return List.of();
        List<String> results = new ArrayList<>();
        for (Edit edit : edits) {
            String result;
            try {
                result = edit.command() ? runCommand(server, player, edit) : AdminService.applyWaiting(player, edit);
            } catch (RuntimeException e) {
                HeroesEvolved.LOGGER.error("[Admin] A waiting edit for {} failed: {}", player.getName().getString(), edit.label(), e);
                result = "failed: " + e;
            }
            results.add(edit.label() + " → " + result);
            HeroesEvolved.LOGGER.info("[Admin] Applied {}'s waiting edit to {} at login: {} ({})",
                    edit.by(), player.getName().getString(), edit.label(), result);
        }
        APPLIED.put(player.getUUID(), List.copyOf(results));
        Component note = Component.literal("[Admin] " + player.getName().getString() + " joined: applied "
                + results.size() + " waiting edit" + (results.size() == 1 ? "" : "s") + ".");
        for (ServerPlayer operator : server.getPlayerList().getPlayers())
            if (operator != player && AdminService.isAdmin(operator)) operator.sendSystemMessage(note);
        return results;
    }

    /** A queued chat command runs as the server, at the permission level of the operator who typed it. */
    private static String runCommand(MinecraftServer server, ServerPlayer player, Edit edit) {
        var source = server.createCommandSourceStack().withPermission(edit.permission());
        server.getCommands().performPrefixedCommand(source, edit.argument().replace(NAME, player.getGameProfile().getName()));
        return "ran";
    }

    /** Builds a waiting menu action. */
    public static Edit action(AdminActionPayload.Action action, String argument, int value, String by, String label) {
        return new Edit(action.name(), argument, value, AdminService.REQUIRED_PERMISSION_LEVEL, by, label, System.currentTimeMillis());
    }

    /** Builds a waiting chat command. */
    public static Edit command(String command, String typed, int permission, String by) {
        String text = command.startsWith("/") ? command.substring(1) : command;
        String shown = typed.startsWith("/") ? typed.substring(1) : typed;
        return new Edit(COMMAND, text, 0, permission, by, "/" + shown, System.currentTimeMillis());
    }

    private static OfflineEdits load(CompoundTag tag, HolderLookup.Provider registries) {
        OfflineEdits data = new OfflineEdits();
        ListTag players = tag.getList("players", Tag.TAG_COMPOUND);
        for (int i = 0; i < players.size(); i++) {
            CompoundTag entry = players.getCompound(i);
            UUID id = entry.getUUID("id");
            List<Edit> edits = new ArrayList<>();
            ListTag list = entry.getList("edits", Tag.TAG_COMPOUND);
            for (int j = 0; j < list.size(); j++) edits.add(Edit.load(list.getCompound(j)));
            if (!edits.isEmpty()) data.waiting.put(id, edits);
            if (!entry.getString("name").isEmpty()) data.names.put(id, entry.getString("name"));
        }
        ListTag names = tag.getList("names", Tag.TAG_COMPOUND);
        for (int i = 0; i < names.size(); i++) data.names.put(names.getCompound(i).getUUID("id"), names.getCompound(i).getString("name"));
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag players = new ListTag();
        waiting.forEach((id, edits) -> {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("id", id);
            entry.putString("name", names.getOrDefault(id, ""));
            ListTag list = new ListTag();
            for (Edit edit : edits) list.add(edit.save());
            entry.put("edits", list);
            players.add(entry);
        });
        tag.put("players", players);
        ListTag known = new ListTag();
        names.forEach((id, name) -> {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("id", id);
            entry.putString("name", name);
            known.add(entry);
        });
        tag.put("names", known);
        return tag;
    }
}

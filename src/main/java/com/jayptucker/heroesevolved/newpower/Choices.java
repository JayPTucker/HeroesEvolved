package com.jayptucker.heroesevolved.newpower;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.admin.OfflinePlayers;
import com.jayptucker.heroesevolved.data.PowerOwnershipSavedData;
import com.jayptucker.heroesevolved.network.AdminStatePayload.NewPower;
import com.jayptucker.heroesevolved.newworld.NewWorldData;
import com.jayptucker.heroesevolved.worldwalking.Bearer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * What an operator decides about who gets which of the new world's powers, before anyone crosses or at any time until it
 * has woken in them, whether they are there or not. Saved with the world ({@link SleeperData}), and asked by {@link Draw}
 * and by the shards ({@link Bearer}).
 *
 * <ul>
 * <li>A power set for somebody beats everything else: the marks, the order, the draw's rules, who had Space-Time. One
 *     player has each, so setting it for somebody else moves it, and whoever it slept in is given another.</li>
 * <li>Up to four players can be marked: the main four ({@link NewPowers#MAIN}) go to them before anyone unmarked. Whoever
 *     had Space-Time has one of the four, Worldwalking, without a mark.</li>
 * </ul>
 * Everything here answers in a line for the console; permission is the caller's to check ({@code admin/AdminService}).
 */
public final class Choices {
    private Choices() {}

    // ---- Setting a power

    public static String set(MinecraftServer server, UUID id, ResourceLocation power) {
        if (!NewPowers.is(power)) return power.getPath() + " isn't one of the new world's powers.";
        SleeperData data = SleeperData.get(server);
        String name = name(server, id), what = label(power);
        String no = woken(server, id);
        if (no != null) return no;
        UUID has = holders(server, power).stream().filter(other -> !other.equals(id) && power.equals(awake(server, other))).findFirst().orElse(null);
        if (has != null) return what + " has already woken in " + name(server, has) + ". Player page, Move their power gives it to " + name + " instead; Give awake lets both have it.";
        SleeperData.Choice was = data.choice(power);
        if (was != null && was.id().equals(id)) return what + " is already set for " + name + ".";
        ResourceLocation before = data.set(id);
        data.set(power, id, name);
        StringBuilder said = new StringBuilder(what + " is set for " + name + (before != null ? ", not " + label(before) : "") + ".");
        if (was != null) said.append(" It was set for ").append(was.name()).append(": they are dealt one like anyone now.");
        ResourceLocation slept = Sleepers.asleep(server, id);
        if (slept != null && !slept.equals(power)) {
            Sleepers.takeBack(server, id);
            said.append(" ").append(label(slept)).append(" makes way for it.");
        }
        if (NewPowers.WORLDWALKING.equals(power)) {
            UUID heir = NewWorldData.get(server).bearer();
            said.append(Bearer.choose(server, id, name));
            if (heir != null && !heir.equals(id)) Sleepers.due(server, heir, name(server, heir));
        } else {
            if (id.equals(NewWorldData.get(server).bearer())) {
                Bearer.letGo(server, id);
                Sleepers.due(server, id, name);
                said.append(" They carried the blade's shards: nobody does now, so set Worldwalking for somebody.");
            }
            for (UUID other : List.copyOf(data.all().keySet())) {
                if (other.equals(id) || !power.equals(Sleepers.asleep(server, other))) continue;
                Sleepers.takeBack(server, other);
                said.append(" It was ").append(name(server, other)).append("'s, still asleep: they are given another.");
            }
        }
        return said + missing(server);
    }

    /** Nothing is set for {@code id} any more, nor are they marked. What sleeps in them already stays. */
    public static String clear(MinecraftServer server, UUID id) {
        SleeperData data = SleeperData.get(server);
        String name = name(server, id);
        ResourceLocation set = data.set(id);
        boolean marked = data.marked().containsKey(id);
        if (set == null && !marked) return "Nothing is set for " + name + ", and they aren't marked.";
        String no = woken(server, id);
        if (no != null) return no;
        data.unset(id);
        data.unmark(id);
        return "Cleared for " + name + ": " + (set != null ? label(set) + " isn't set for them" : "") + (set != null && marked ? ", and " : "") + (marked ? "they aren't marked" : "") + " any more." + stays(server, id);
    }

    /** Nothing is set for anybody, and nobody is marked. */
    public static String clearAll(MinecraftServer server) {
        SleeperData data = SleeperData.get(server);
        int set = data.choices().size(), marks = data.marked().size();
        if (set + marks == 0) return "Nothing is set for anyone, and nobody is marked.";
        Set<UUID> who = new LinkedHashSet<>(data.marked().keySet());
        data.choices().values().forEach(c -> who.add(c.id()));
        for (UUID id : who) { data.unset(id); data.unmark(id); stays(server, id); }
        return "Cleared: " + count(set, "set power") + " and " + count(marks, "mark") + ". Whatever already sleeps or has woken in somebody stays theirs.";
    }

    /** What the choice already did for them; one only kept for them, which nobody has seen, is dealt afresh. */
    private static String stays(MinecraftServer server, UUID id) {
        if (id.equals(NewWorldData.get(server).bearer())) return " They still carry the blade's shards.";
        ResourceLocation asleep = Sleepers.asleep(server, id);
        if (asleep == null) return "";
        SleeperData.Sleeper s = SleeperData.get(server).sleeper(id);
        if (s == null || s.given != SleeperData.Sleeper.NEVER) return " " + label(asleep) + " already sleeps in them, and stays.";
        Sleepers.takeBack(server, id);
        return "";
    }

    /** The shards' own console row moved them: Worldwalking isn't set for whoever it was. */
    public static String unsetShards(MinecraftServer server) {
        SleeperData data = SleeperData.get(server);
        SleeperData.Choice was = data.choice(NewPowers.WORLDWALKING);
        if (was == null) return "";
        data.unset(NewPowers.WORLDWALKING);
        return " (Worldwalking was set for " + was.name() + ": it isn't any more.)";
    }

    // ---- Who goes first

    public static String mark(MinecraftServer server, UUID id, boolean on) {
        SleeperData data = SleeperData.get(server);
        String name = name(server, id);
        if (on == data.marked().containsKey(id)) return name + (on ? " is marked already." : " isn't marked.");
        String no = woken(server, id);
        if (no != null) return no;
        if (!on) {
            data.unmark(id);
            return name + " isn't marked any more (" + data.marked().size() + " of " + SleeperData.MARKS + " are)." + (data.set(id) == null ? stays(server, id) : "");
        }
        if (data.marked().size() >= SleeperData.MARKS) return "Four are marked already: " + String.join(", ", data.marked().values()) + ". Unmark one of them first.";
        data.mark(id, name);
        return name + " is marked (" + data.marked().size() + " of " + SleeperData.MARKS + "): the main four go to the marked before anyone else." + deal(server, id, name) + missing(server);
    }

    /** They were marked after the powers were dealt: one of the main four comes to them if any can still move. */
    private static String deal(MinecraftServer server, UUID id, String name) {
        SleeperData data = SleeperData.get(server);
        ResourceLocation set = data.set(id);
        if (set != null) return NewPowers.main(set) ? "" : " " + label(set) + " is set for them, and that comes before the mark.";
        SleeperData.Sleeper s = data.sleeper(id);
        if (main(server, id) || s != null && s.woke) return "";
        ResourceLocation slept = Sleepers.asleep(server, id);
        List<ResourceLocation> open = open(server), drawn = open.stream().filter(NewPowers.FIRST::contains).toList();
        boolean enough = open.size() >= waiting(server).size();
        if (!enough) for (ResourceLocation power : NewPowers.FIRST) {
            if (data.choice(power) != null) continue;
            for (UUID other : List.copyOf(data.all().keySet())) {
                if (other.equals(id) || data.marked().containsKey(other) || !power.equals(Sleepers.asleep(server, other))) continue;
                String whose = name(server, other);
                Sleepers.takeBack(server, other);
                Sleepers.keep(server, id, name, power);
                return " " + label(power) + " was " + whose + "'s, still asleep, and they aren't marked: it goes to " + name + ", and " + whose + " is given another.";
            }
        }
        // Nothing sleeps in them yet: the draw will see to it.
        if (slept == null || drawn.isEmpty()) return "";
        Sleepers.keep(server, id, name, drawn.getFirst());
        return " " + label(slept) + " makes way in them for " + label(drawn.getFirst()) + ".";
    }

    /**
     * Whom the blade's shards go into in a world where nobody had Space-Time: the first of {@code line} (who struck, who had
     * the sword) that no other power is set for. With more marked players than the other three of the main four can serve,
     * Worldwalking is the fourth's: one of the line who is marked, or else one of the marked who is there.
     */
    public static @Nullable UUID shards(MinecraftServer server, List<UUID> line) {
        if (line.isEmpty()) return null;
        SleeperData data = SleeperData.get(server);
        List<UUID> may = line.stream().filter(id -> data.set(id) == null).toList(), waiting = waiting(server);
        if (waiting.size() > open(server).stream().filter(NewPowers.FIRST::contains).count()) {
            for (UUID id : may) if (waiting.contains(id)) return id;
            for (UUID id : waiting) if (Bearer.online(server, id) != null) return id;
        }
        if (!may.isEmpty()) return may.getFirst();
        // Every one of them has another power set: whoever else is there.
        for (UUID id : waiting) if (Bearer.online(server, id) != null) return id;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) if (data.set(p.getUUID()) == null) return p.getUUID();
        return null;
    }

    // ---- As things stand

    /** The new power awake in {@code id}, there or not, or null. (One given to someone who hasn't crossed is only a test's: the crossing takes it.) */
    static @Nullable ResourceLocation awake(MinecraftServer server, UUID id) {
        if (NewWorldData.get(server).crossed(id) == null) return null;
        ServerPlayer p = Bearer.online(server, id);
        if (p == null) {
            SleeperData.Sleeper s = SleeperData.get(server).sleeper(id);
            if (s == null || !s.woke) return null;
            p = OfflinePlayers.read(server, id).orElse(null);
            if (p == null) return s.power;
        }
        return PlayerAbilityService.getData(p).assignedPower().filter(e -> e.getValue().isUnlocked() && NewPowers.is(e.getKey())).map(Map.Entry::getKey).orElse(null);
    }

    private static @Nullable String woken(MinecraftServer server, UUID id) {
        ResourceLocation awake = awake(server, id);
        return awake == null ? null : label(awake) + " has already woken in " + name(server, id) + ", so nothing here can be changed for them. Move or remove it on the Player page first if you mean to.";
    }

    /** Whoever has {@code power}, awake or asleep, or has it kept for them; null: nobody. */
    private static @Nullable UUID holder(MinecraftServer server, ResourceLocation power) { return holders(server, power).stream().findFirst().orElse(null); }
    /** Everyone who does: more than one only where an admin (or the Formula) let them share it. */
    private static List<UUID> holders(MinecraftServer server, ResourceLocation power) {
        Set<UUID> out = new LinkedHashSet<>();
        for (var e : SleeperData.get(server).all().entrySet())
            if (e.getValue().woke ? power.equals(awake(server, e.getKey())) : power.equals(Sleepers.asleep(server, e.getKey()))) out.add(e.getKey());
        PowerOwnershipSavedData owners = PowerOwnershipSavedData.get(server);
        java.util.stream.Stream.concat(owners.owner(power).stream(), owners.sharers(power).stream()).filter(id -> {
            ServerPlayer p = Bearer.online(server, id);
            if (p == null) p = OfflinePlayers.read(server, id).orElse(null);
            return p != null && PlayerAbilityService.getData(p).hasAbility(power);
        }).forEach(out::add);
        return List.copyOf(out);
    }

    /** Whether {@code id} has one of the main four, or is sure of one. */
    private static boolean main(MinecraftServer server, UUID id) {
        ResourceLocation set = SleeperData.get(server).set(id);
        if (set != null) return NewPowers.main(set);
        if (id.equals(Bearer.heir(server))) return true;
        ResourceLocation has = awake(server, id);
        return NewPowers.main(has != null ? has : Sleepers.asleep(server, id));
    }

    /** Which of the main four nobody has or is sure of, and can still be dealt. (Once anyone has crossed there is no last cut to come: only the console gives the shards to somebody then.) */
    private static List<ResourceLocation> open(MinecraftServer server) {
        SleeperData data = SleeperData.get(server);
        List<ResourceLocation> out = new ArrayList<>(NewPowers.MAIN);
        out.removeIf(power -> data.choice(power) != null || (NewPowers.WORLDWALKING.equals(power) ? Bearer.heir(server) != null || NewWorldData.get(server).any() : holder(server, power) != null));
        return out;
    }

    /** The marked who have none of the main four yet, and can still be given one. */
    private static List<UUID> waiting(MinecraftServer server) {
        SleeperData data = SleeperData.get(server);
        return data.marked().keySet().stream().filter(id -> data.set(id) == null && !main(server, id) && awake(server, id) == null).toList();
    }

    /** Whether somebody marked will go without, and why; "" when there is one for each. */
    static String missing(MinecraftServer server) {
        List<UUID> waiting = waiting(server);
        int left = open(server).size(), over = waiting.size() - left;
        if (over <= 0) return "";
        UUID heir = Bearer.heir(server);
        SleeperData data = SleeperData.get(server);
        String why = heir == null && NewWorldData.get(server).any() ? " (Nobody has the blade's shards: set Worldwalking for one of them.)" : heir != null && !data.marked().containsKey(heir) ? " (Worldwalking " + (data.choice(NewPowers.WORLDWALKING) != null ? "is set for " + name(server, heir) : "goes to " + name(server, heir)
                + (hadTime(server, heir) ? ", who had Space-Time" : ", who has the shards")) + ".)" : "";
        return " " + (left == 0 ? "None" : "Only " + left) + " of the main four " + (left == 1 || left == 0 ? "is" : "are") + " left for " + String.join(", ", waiting.stream().map(id -> name(server, id)).toList())
                + ": " + (over == waiting.size() ? over == 1 ? "they" : "they all" : over == 1 ? "one of them" : over + " of them") + " will miss out." + why;
    }

    private static boolean hadTime(MinecraftServer server, UUID id) {
        NewWorldData.Crossed c = NewWorldData.get(server).crossed(id);
        return c == null ? PowerOwnershipSavedData.get(server).owner(ModAbilities.TIME_MANIPULATION_ID).filter(id::equals).isPresent() : ModAbilities.TIME_MANIPULATION_ID.equals(c.power());
    }

    // ---- What the console shows

    /** One player's, for the menu, there or not. */
    public static NewPower view(MinecraftServer server, UUID id) {
        SleeperData data = SleeperData.get(server);
        ResourceLocation set = data.set(id);
        boolean marked = data.marked().containsKey(id);
        return new NewPower(set == null ? "" : set.toString(), marked, set != null || marked || NewWorldData.get(server).crossed(id) != null,
                "Set: " + (set == null ? "nothing" : label(set)) + (marked ? " | Priority player" : "") + " | " + stands(server, id));
    }

    /** What was drawn for them, and whether it has woken. */
    private static String stands(MinecraftServer server, UUID id) {
        ServerPlayer p = Bearer.online(server, id);
        SleeperData.Sleeper s = SleeperData.get(server).sleeper(id);
        NewWorldData.Crossed crossed = NewWorldData.get(server).crossed(id);
        ResourceLocation asleep = Sleepers.asleep(server, id);
        boolean woke = p != null ? awake(server, id) != null : s != null && s.woke;
        if (woke) {
            ResourceLocation awake = awake(server, id);
            return awake == null ? "Woken before, and gone since" : "Woken: " + label(awake);
        }
        if (id.equals(NewWorldData.get(server).bearer())) return "Not woken yet: Worldwalking comes with the blade's shards, which they carry";
        if (asleep != null && s != null && s.given != SleeperData.Sleeper.NEVER) return "Drawn: " + label(asleep) + ", asleep in them, not woken yet";
        if (asleep != null) return "Drawn: " + label(asleep) + ", for when they are on their feet";
        if (crossed == null) return "Not drawn yet: they haven't crossed";
        boolean due = s != null && s.again || (crossed.power() != null || crossed.began()) && (s == null || s.given == SleeperData.Sleeper.NEVER);
        return due ? "Not drawn yet: they get one once they are on their feet" : "Nothing drawn: they get one at the new world's Eclipse";
    }

    /** {@link #summary}, then a line for each player it knows of. */
    public static List<String> overview(MinecraftServer server) {
        List<String> out = summary(server);
        for (UUID id : known(server)) out.add(name(server, id) + ": " + view(server, id).line());
        return out;
    }

    /** The main four and whose each is, what else is set, who is marked, and whether that leaves anyone out. */
    public static List<String> summary(MinecraftServer server) {
        SleeperData data = SleeperData.get(server);
        List<String> out = new ArrayList<>();
        out.add("Main four: " + String.join(" | ", NewPowers.MAIN.stream().map(power -> label(power) + ": " + whose(server, power)).toList()));
        List<String> others = data.choices().entrySet().stream().filter(e -> !NewPowers.main(e.getKey())).map(e -> label(e.getKey()) + " for " + e.getValue().name()).toList();
        if (!others.isEmpty()) out.add("Also set: " + String.join(", ", others));
        out.add(data.marked().isEmpty() ? "Nobody is marked as a priority player (up to " + SleeperData.MARKS + ")"
                : "Priority players (" + data.marked().size() + " of " + SleeperData.MARKS + "): " + String.join(", ", data.marked().values()));
        String missing = missing(server).trim();
        if (!missing.isEmpty()) out.add(missing);
        return out;
    }

    private static String whose(MinecraftServer server, ResourceLocation power) {
        SleeperData.Choice set = SleeperData.get(server).choice(power);
        Set<UUID> all = new LinkedHashSet<>();
        if (NewPowers.WORLDWALKING.equals(power) && Bearer.heir(server) instanceof UUID heir) all.add(heir);
        all.addAll(holders(server, power));
        // (Whom it is set for first, then everyone who shares it with them.)
        List<String> out = new ArrayList<>();
        if (set != null) {
            String state = all.contains(set.id()) ? state(server, set.id(), power) : "";
            out.add(set.name() + " (set" + (state.isEmpty() ? "" : ", " + state) + ")");
            all.remove(set.id());
            // (Somebody it is only kept for is dealt another as soon as they are on their feet.)
            all.removeIf(id -> !power.equals(awake(server, id)));
        }
        for (UUID id : all) {
            String state = state(server, id, power), why = NewPowers.WORLDWALKING.equals(power) && hadTime(server, id) ? "had Space-Time" : "";
            out.add(name(server, id) + (why.isEmpty() && state.isEmpty() ? "" : " (" + why + (why.isEmpty() || state.isEmpty() ? "" : ", ") + state + ")"));
        }
        return out.isEmpty() ? NewPowers.WORLDWALKING.equals(power) && !NewWorldData.get(server).any() ? (NewWorldData.get(server).begins() ? "the first to come down" : "the last cut decides") : "nobody yet" : String.join(", ", out);
    }
    private static String state(MinecraftServer server, UUID id, ResourceLocation power) {
        return power.equals(awake(server, id)) ? "woken" : NewWorldData.get(server).crossed(id) != null ? "not woken" : "";
    }

    /** Everyone who crossed, has a power set for them or is marked, there or not. */
    private static Set<UUID> known(MinecraftServer server) {
        SleeperData data = SleeperData.get(server);
        Set<UUID> out = new LinkedHashSet<>(data.marked().keySet());
        data.choices().values().forEach(c -> out.add(c.id()));
        out.addAll(NewWorldData.get(server).crossed().keySet());
        return out;
    }

    public static String label(ResourceLocation power) { return Component.translatable("ability." + power.getNamespace() + "." + power.getPath()).getString(); }

    private static String name(MinecraftServer server, UUID id) {
        ServerPlayer p = Bearer.online(server, id);
        if (p != null) return p.getGameProfile().getName();
        NewWorldData.Crossed crossed = NewWorldData.get(server).crossed(id);
        return crossed != null && !crossed.name().isEmpty() ? crossed.name() : OfflinePlayers.name(server, id);
    }

    private static String count(int n, String what) { return n + " " + what + (n == 1 ? "" : "s"); }
}

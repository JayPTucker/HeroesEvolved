package com.jayptucker.heroesevolved.newpower;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.cutscene.CutsceneGuard;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.data.PowerOwnershipSavedData;
import com.jayptucker.heroesevolved.endgame.hole.BlackHole;
import com.jayptucker.heroesevolved.events.AwakeningService;
import com.jayptucker.heroesevolved.intro.PowerIntroHistory;
import com.jayptucker.heroesevolved.intro.PowerIntroService;
import com.jayptucker.heroesevolved.intro.Surge;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.newworld.NewWorldData;
import com.jayptucker.heroesevolved.village.Days;
import com.jayptucker.heroesevolved.worldwalking.Bearer;
import com.jayptucker.heroesevolved.worldwalking.WalkerData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The power that sleeps in everyone who came down into the new world: who gets one, when, and when it wakes if nothing
 * wakes it. Everything that asks any of that asks here; {@link Draw} says which, {@link SleeperData} keeps it.
 *
 * <ul>
 * <li>Whoever had a power when they crossed lands with none, and so does everyone in a world that begins with the fall. Once they are on their feet a new one lies down in them,
 *     without a word ({@link #owed}), and wakes the first time they are in real danger, through the same awakening as
 *     any other ({@code events/AwakeningService}).</li>
 * <li>If nothing has by the first dawn after a whole night there, it wakes by itself ({@link #dawn}).</li>
 * <li>Whoever crossed with none, joined for the first time in the new world, or has lost theirs since, has none until an
 *     Eclipse of the new world's own sun gives them one ({@link #totality}). It wakes by the same two rules.</li>
 * <li>Worldwalking is not drawn: it goes to its bearer and wakes its own way ({@link Bearer}).</li>
 * <li>What an operator set for somebody, and whom they marked to go first, is {@link Choices}'; it is kept beside all this
 *     and counts until a power has woken.</li>
 * </ul>
 * Whichever it was, {@link NewPowerWokeEvent} says so once for each player.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Sleepers {
    /** On their feet this long before it lies down in them; and how often any of this is looked at (ticks). */
    static final int SETTLE = 200, STEP = 10;
    /** At dawn it waits this long for a better place (Overgrowth: the ground), then wakes where they are. */
    static final int PATIENCE = 2400;
    /** One wakes at a time this near each other, so everyone sees everyone's. */
    private static final double APART = 48;

    /** When each was first seen on their feet; and when a dawn waking began to wait for its place. Neither is worth saving. */
    private static final Map<UUID, Long> UP = new HashMap<>(), WAITING = new HashMap<>();

    private Sleepers() {}

    // ---- Who is given one

    /** Whether {@code p} is owed a power, for the one they left behind or because this is where their world began: once, whenever they crossed (before this was built, too). */
    public static boolean owed(ServerPlayer p) {
        NewWorldData.Crossed c = NewWorldData.get(p.getServer()).crossed(p.getUUID());
        return c != null && !has(p) && !Bearer.is(p) && ((c.power() != null || c.began()) && !given(p) || again(p));
    }

    /** What slept in them went to somebody else (the console chose so): they are due another. */
    private static boolean again(ServerPlayer p) {
        SleeperData.Sleeper s = SleeperData.get(p.getServer()).sleeper(p.getUUID());
        return s != null && s.again;
    }

    /** Whether {@code p} has no power and nothing on its way: what the new world's Eclipse looks for. */
    public static boolean without(ServerPlayer p) { return NewWorld.crossed(p) && !has(p) && !owed(p) && !bearing(p); }

    private static boolean has(ServerPlayer p) { return PlayerAbilityService.getData(p).hasAssignedPower(); }

    /** The blade's bearer, whose Worldwalking is still to come (or asleep): nothing else is given to them. */
    private static boolean bearing(ServerPlayer p) { return Bearer.is(p) && !WalkerData.get(p.getServer()).of(p.getUUID()).woke; }

    /** A power has been put in them before (one only kept for them is still to be given). */
    private static boolean given(ServerPlayer p) {
        SleeperData.Sleeper s = SleeperData.get(p.getServer()).sleeper(p.getUUID());
        return s != null && (s.given != SleeperData.Sleeper.NEVER || s.woke);
    }

    /** In the new world, on their feet, with nothing playing in front of them. */
    static boolean up(ServerPlayer p) {
        return p.isAlive() && !p.isSpectator() && NewWorld.is(p.level().dimension()) && !CutsceneGuard.watching(p);
    }

    // ---- The draw

    /** One power each for {@code who}, kept for them from now: nobody drawing later can be given it. */
    private static void drawFor(MinecraftServer server, List<ServerPlayer> who) {
        SleeperData data = SleeperData.get(server);
        Map<UUID, ResourceLocation> old = new LinkedHashMap<>();
        for (ServerPlayer p : who) old.put(p.getUUID(), before(p));
        Map<ResourceLocation, Integer> held = held(server, old.keySet());
        List<ResourceLocation> free = new ArrayList<>(NewPowers.DRAWN);
        free.removeIf(held::containsKey);
        Map<UUID, ResourceLocation> drawn = Draw.draw(old, data.wishes(), free, held, server.overworld().getRandom());
        for (ServerPlayer p : who) {
            SleeperData.Sleeper s = data.of(p.getUUID());
            s.name = p.getGameProfile().getName();
            s.power = drawn.get(p.getUUID());
            s.given = SleeperData.Sleeper.NEVER;
            s.shown = false;
            HeroesEvolved.LOGGER.info("The new world draws {} for {} (they had {})", s.power, s.name, old.get(p.getUUID()));
        }
        data.setDirty();
    }

    /** The power {@code p} left in the old world, or still has while the hole holds them. */
    private static @Nullable ResourceLocation before(ServerPlayer p) {
        NewWorldData.Crossed c = NewWorldData.get(p.getServer()).crossed(p.getUUID());
        return c != null ? c.power() : PlayerAbilityService.getData(p).assignedPower().map(Map.Entry::getKey).orElse(null);
    }

    /** How many have each drawn power, or have it kept for them, not counting {@code but}. */
    static Map<ResourceLocation, Integer> held(MinecraftServer server, Set<UUID> but) {
        PowerOwnershipSavedData owners = PowerOwnershipSavedData.get(server);
        Map<ResourceLocation, Set<UUID>> by = new HashMap<>();
        for (ResourceLocation power : NewPowers.DRAWN) {
            Set<UUID> who = new HashSet<>(owners.sharers(power));
            // Someone it was taken from has no claim on it here: it goes round again.
            owners.owner(power).filter(id -> PowerOwnershipSavedData.holds(server, id, power)).ifPresent(who::add);
            SleeperData.get(server).all().forEach((id, s) -> { if (power.equals(s.power) && s.given == SleeperData.Sleeper.NEVER && !s.woke) who.add(id); });
            who.removeAll(but);
            if (!who.isEmpty()) by.put(power, who);
        }
        Map<ResourceLocation, Integer> out = new HashMap<>();
        by.forEach((power, who) -> out.put(power, who.size()));
        return out;
    }

    /** The power kept for {@code p} lies down in them, asleep. */
    private static boolean lieDown(ServerPlayer p, String why) {
        SleeperData data = SleeperData.get(p.getServer());
        SleeperData.Sleeper s = data.of(p.getUUID());
        ResourceLocation power = s.power;
        if (!NewPowers.drawn(power) || has(p)) return false;
        PowerOwnershipSavedData.get(p.getServer()).reclaimForAdmin(p.getServer(), power, p.getUUID());
        if (!PlayerAbilityService.assignShared(p, power)) return false;
        s.given = Days.clock(p.serverLevel());
        s.why = why;
        s.woke = s.again = false;
        data.setDirty();
        // It wakes with its scene, even in someone the console once gave it to.
        Set<ResourceLocation> seen = new HashSet<>(p.getData(ModDataAttachments.POWER_INTRO_HISTORY).seen());
        if (seen.remove(power)) p.setData(ModDataAttachments.POWER_INTRO_HISTORY, new PowerIntroHistory(seen));
        HeroesEvolved.LOGGER.info("{} sleeps in {} ({})", power, p.getGameProfile().getName(), why);
        return true;
    }

    /** Whether what is kept for {@code p} is still theirs to have: a console may have given it to somebody else since, or set them another. */
    private static boolean kept(ServerPlayer p) {
        SleeperData data = SleeperData.get(p.getServer());
        SleeperData.Sleeper s = data.sleeper(p.getUUID());
        if (s == null || s.given != SleeperData.Sleeper.NEVER || !NewPowers.drawn(s.power)) return false;
        ResourceLocation set = data.set(p.getUUID());
        if (NewPowers.drawn(set)) return set.equals(s.power);
        // (A former speedster has Redshift only when nobody else could: the draw saw to that.)
        if (data.another(s.power, p.getUUID()) || !Draw.allowed(before(p), s.power) && !NewPowers.REDSHIFT.equals(s.power)) return false;
        return PowerOwnershipSavedData.get(p.getServer()).owner(s.power).filter(id -> !id.equals(p.getUUID()) && PowerOwnershipSavedData.holds(p.getServer(), id, s.power)).isEmpty();
    }

    /**
     * Everyone owed one draws together, those still in the hole or the air too, so that who lands first doesn't decide who
     * gets which. Nothing kept for them has been seen by anyone, so when somebody more is there to draw they all draw
     * afresh: the main four go by the console's marks and the draw's order, not by who fell in first.
     */
    private static void drawTogether(MinecraftServer server, List<ServerPlayer> online) {
        List<ServerPlayer> who = new ArrayList<>();
        for (ServerPlayer p : online) {
            boolean coming = (BlackHole.held(p) && before(p) != null || com.jayptucker.heroesevolved.newworld.Beginning.held(p)) && !NewWorld.crossed(p) && !Bearer.comes(p);
            // (Whoever has seen a sign of theirs keeps it.)
            if ((coming || owed(p)) && !(kept(p) && SleeperData.get(server).of(p.getUUID()).shown)) who.add(p);
        }
        if (who.stream().anyMatch(p -> !kept(p))) drawFor(server, who);
    }

    /**
     * The power asleep in {@code p}, or kept for them until they are on their feet, for whoever shows a sign of it that soon
     * ({@code reborn/Stirring}, in the crater): it is drawn now if it hasn't been, and nobody draws it afresh after that.
     */
    public static @Nullable ResourceLocation sign(ServerPlayer p) {
        ResourceLocation dormant = dormant(p);
        if (dormant != null || !owed(p)) return dormant;
        MinecraftServer server = p.getServer();
        if (!kept(p)) drawTogether(server, server.getPlayerList().getPlayers());
        if (!kept(p)) return null;
        SleeperData.Sleeper s = SleeperData.get(server).of(p.getUUID());
        if (!s.shown) { s.shown = true; SleeperData.get(server).setDirty(); }
        return s.power;
    }

    // ---- The console moves one ({@link Choices})

    /** The power asleep in {@code id} or only kept for them, there or not; null once one has woken, or with none. */
    static @Nullable ResourceLocation asleep(MinecraftServer server, UUID id) {
        ServerPlayer p = Bearer.online(server, id);
        ResourceLocation dormant = p == null ? null : dormant(p);
        if (dormant != null) return dormant;
        SleeperData.Sleeper s = SleeperData.get(server).sleeper(id);
        return s == null || s.woke || p != null && s.given != SleeperData.Sleeper.NEVER ? null : s.power;
    }
    private static @Nullable ResourceLocation dormant(ServerPlayer p) {
        return PlayerAbilityService.getData(p).assignedPower().filter(e -> !e.getValue().isUnlocked()).map(Map.Entry::getKey).filter(NewPowers::drawn).orElse(null);
    }

    /**
     * What sleeps in {@code id}, or is only kept for them, is free for somebody else. If it slept in them they are due
     * another; someone who isn't here loses it as they join ({@link #login}). Returns what it was, or null: nothing.
     */
    static @Nullable ResourceLocation takeBack(MinecraftServer server, UUID id) {
        ResourceLocation power = asleep(server, id);
        if (power == null) return null;
        SleeperData data = SleeperData.get(server);
        SleeperData.Sleeper s = data.of(id);
        ServerPlayer p = Bearer.online(server, id);
        if (p != null ? dormant(p) != null : s.given != SleeperData.Sleeper.NEVER) {
            s.again = true;
            if (p != null) take(p, power);
            else {
                s.taken = power;
                PowerOwnershipSavedData owners = PowerOwnershipSavedData.get(server);
                if (owners.owner(power).filter(id::equals).isPresent()) owners.release(power);
                owners.unshare(power, id);
            }
        }
        s.power = null;
        s.given = SleeperData.Sleeper.NEVER;
        WAITING.remove(id);
        data.setDirty();
        return power;
    }

    /** {@code power} is kept for {@code id} from now, in place of what slept in them. */
    static void keep(MinecraftServer server, UUID id, String name, ResourceLocation power) {
        takeBack(server, id);
        SleeperData.Sleeper s = SleeperData.get(server).of(id);
        s.name = name;
        s.power = power;
        SleeperData.get(server).setDirty();
    }

    /** Whether {@code power}, still asleep in {@code id}'s saved file, went to somebody else while they were away. */
    public static boolean gone(MinecraftServer server, UUID id, ResourceLocation power) {
        SleeperData.Sleeper s = SleeperData.get(server).sleeper(id);
        return s != null && power.equals(s.taken);
    }

    /**
     * What {@code id} had went to somebody else ({@code admin/PowerMove}), who isn't {@code id}: they are due another, there or
     * not, as if nothing had been drawn for them yet. If it was set for them it is set for {@code to} now.
     */
    public static void moved(MinecraftServer server, UUID id, String name, ResourceLocation power, UUID to, String toName) {
        SleeperData data = SleeperData.get(server);
        SleeperData.Choice set = data.choice(power);
        // (An old power moved in the old world says nothing about what is set for the new one.)
        if (NewPowers.is(power) && NewWorldData.get(server).crossed(to) != null) data.unset(to);
        if (set != null && set.id().equals(id)) data.set(power, to, toName);
        if (NewWorldData.get(server).crossed(id) == null) return;
        SleeperData.Sleeper s = data.of(id);
        s.name = name;
        s.power = null;
        s.given = SleeperData.Sleeper.NEVER;
        s.woke = false;
        s.again = true;
        WAITING.remove(id);
        data.setDirty();
    }

    /** {@code p} is given one by hand: nothing else is kept for them, or due. */
    public static void settle(ServerPlayer p) {
        SleeperData data = SleeperData.get(p.getServer());
        SleeperData.Sleeper s = data.sleeper(p.getUUID());
        if (s == null) return;
        s.power = null;
        s.given = SleeperData.Sleeper.NEVER;
        s.again = false;
        WAITING.remove(p.getUUID());
        data.setDirty();
    }

    /** {@code power} lies down in {@code p}, who has none now, asleep as one that was drawn: it wakes in danger, or at dawn. */
    public static boolean lay(ServerPlayer p, ResourceLocation power) {
        SleeperData.Sleeper s = SleeperData.get(p.getServer()).of(p.getUUID());
        s.name = p.getGameProfile().getName();
        s.power = power;
        s.given = SleeperData.Sleeper.NEVER;
        return lieDown(p, "console");
    }

    /** The shards went from {@code id} to somebody else: they are due a power like anyone. */
    static void due(MinecraftServer server, UUID id, String name) {
        if (NewWorldData.get(server).crossed(id) == null) return;
        SleeperData.Sleeper s = SleeperData.get(server).of(id);
        s.name = name;
        s.again = true;
        SleeperData.get(server).setDirty();
    }

    /** At login, before anything asks what power they have: one that went to somebody else while they were away is gone. */
    public static void login(ServerPlayer p) {
        SleeperData.Sleeper s = SleeperData.get(p.getServer()).sleeper(p.getUUID());
        if (s == null || s.taken == null) return;
        if (s.taken.equals(dormant(p))) take(p, s.taken);
        s.taken = null;
        SleeperData.get(p.getServer()).setDirty();
    }

    private static void take(ServerPlayer p, ResourceLocation power) {
        PlayerAbilityService.removeAssignedAbility(p);
        PowerOwnershipSavedData owners = PowerOwnershipSavedData.get(p.getServer());
        if (owners.owner(power).filter(p.getUUID()::equals).isPresent()) owners.release(power);
    }

    // ---- The new world's Eclipse

    /**
     * Totality over the new world: everyone there without a power gets one, asleep. Asked for as long as it is dark, so
     * someone who joins under it has theirs too. Returns who was given one just now.
     */
    public static List<ServerPlayer> totality(MinecraftServer server, List<ServerPlayer> online) {
        List<ServerPlayer> who = new ArrayList<>();
        for (ServerPlayer p : online) if (without(p) && up(p)) who.add(p);
        if (who.isEmpty()) return who;
        drawFor(server, who);
        who.removeIf(p -> !lieDown(p, "eclipse"));
        return who;
    }

    // ---- Waking

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.overworld().getGameTime() % STEP == 0) tick(server, server.getPlayerList().getPlayers(), server.overworld().getGameTime());
    }

    static void tick(MinecraftServer server, List<ServerPlayer> online, long now) {
        if (!NewWorldData.get(server).any()) return;
        for (ServerPlayer p : online) {
            if (!up(p)) { UP.remove(p.getUUID()); WAITING.remove(p.getUUID()); continue; }
            long since = UP.computeIfAbsent(p.getUUID(), id -> now);
            if (owed(p) && now - since >= SETTLE) {
                if (!kept(p)) drawTogether(server, online);
                lieDown(p, "crossing");
            }
            wake(p, now, online);
            woke(p);
        }
    }

    /** Nothing has woken it, and a whole night has gone by: it wakes by itself, once they stand still with a clear moment. */
    private static void wake(ServerPlayer p, long now, List<ServerPlayer> online) {
        SleeperData.Sleeper s = SleeperData.get(p.getServer()).sleeper(p.getUUID());
        String power = AwakeningService.dormantPower(p);
        if (s == null || s.power == null || s.given == SleeperData.Sleeper.NEVER || s.woke || power == null || !power.equals(s.power.getPath())) return;
        if (com.jayptucker.heroesevolved.reborn.Holding.holds(p, power)) { WAITING.remove(p.getUUID()); return; }
        long today = Days.clock(p.serverLevel());
        // An admin has set the time back: it is counted from now.
        if (today < s.given) { s.given = today; SleeperData.get(p.getServer()).setDirty(); }
        if (today < dawn(s.given)) { WAITING.remove(p.getUUID()); return; }
        if (!Bearer.still(p)) return;
        long since = WAITING.computeIfAbsent(p.getUUID(), id -> now);
        if (!AwakeningService.answers(p, p, power) && now - since < PATIENCE) return;
        for (ServerPlayer other : online)
            if (other != p && other.level() == p.level() && other.distanceToSqr(p) < APART * APART && busy(other)) return;
        if (AwakeningService.wakes(p)) WAITING.remove(p.getUUID());
    }

    /** The dawn it wakes at by itself: the first after a whole night, by the calendar (sleeping counts). The same as Worldwalking's. */
    public static long dawn(long given) { return Bearer.dawn(given); }

    private static boolean busy(ServerPlayer p) { return PowerIntroService.isActive(p) || Surge.active(p); }

    /** Whether a new power has woken in anybody in this world yet: what the Endborn feel ({@code nights/Felt}). */
    public static boolean anyWoke(MinecraftServer server) { return SleeperData.get(server).all().values().stream().anyMatch(s -> s.woke); }

    /** The one place that sees a new power awake in someone for the first time: it is written down, and once its scene is over, said. */
    private static void woke(ServerPlayer p) {
        ResourceLocation power = PlayerAbilityService.getData(p).assignedPower().filter(e -> e.getValue().isUnlocked()).map(Map.Entry::getKey).orElse(null);
        if (!NewPowers.is(power) || !NewWorld.crossed(p)) return;
        SleeperData data = SleeperData.get(p.getServer());
        SleeperData.Sleeper s = data.of(p.getUUID());
        if (!s.woke) {
            s.woke = true;
            s.again = false;
            s.name = p.getGameProfile().getName();
            data.setDirty();
        }
        if (s.told || busy(p)) return;
        s.told = true;
        data.setDirty();
        HeroesEvolved.LOGGER.info("{} has woken in {}", power, p.getGameProfile().getName());
        NeoForge.EVENT_BUS.post(new NewPowerWokeEvent(p, power));
    }

    // ---- The console

    /** What {@code p} has or waits for, in one line. */
    public static String status(ServerPlayer p) {
        String name = p.getGameProfile().getName();
        ResourceLocation set = SleeperData.get(p.getServer()).set(p.getUUID());
        SleeperData.Sleeper s = SleeperData.get(p.getServer()).sleeper(p.getUUID());
        var assigned = PlayerAbilityService.getData(p).assignedPower().orElse(null);
        if (!NewWorld.crossed(p)) return name + ": has not crossed";
        if (assigned != null && assigned.getValue().isUnlocked()) return name + ": " + assigned.getKey().getPath() + ", awake";
        if (assigned != null) {
            if (s == null || s.given == SleeperData.Sleeper.NEVER || !assigned.getKey().equals(s.power)) return name + ": " + assigned.getKey().getPath() + ", asleep";
            long left = dawn(s.given) - Days.clock(p.serverLevel());
            return name + ": " + s.power.getPath() + " sleeps, wakes in danger or " + (left > 0 ? "at dawn in " + Math.max(1, left / 1200) + " min" : "as soon as they stand still");
        }
        if (bearing(p)) return name + ": carries the blade's shards (Worldwalking comes to them)";
        if (owed(p)) return name + ": is given one once on their feet" + (set != null ? " (" + set.getPath() + ")" : s != null && s.power != null ? " (" + s.power.getPath() + ")" : "");
        return name + ": none, until the new world's Eclipse" + (set != null ? " (" + set.getPath() + " then)" : "");
    }

    /** Puts one to sleep in {@code p} now, whatever they are owed. {@code power} null: drawn as usual. */
    public static String sleep(ServerPlayer p, @Nullable ResourceLocation power) {
        String name = p.getGameProfile().getName();
        if (!NewWorld.crossed(p)) return name + " has not crossed into the new world: nothing there can sleep in them.";
        if (has(p)) return name + " already has a power: remove it first (Player page).";
        if (Bearer.is(p) && bearing(p)) return name + " carries the blade's shards: Worldwalking comes to them by itself.";
        if (power != null && !NewPowers.drawn(power)) return power.getPath() + " isn't one of the powers the new world draws.";
        if (power == null) drawFor(p.getServer(), List.of(p));
        else {
            SleeperData data = SleeperData.get(p.getServer());
            ResourceLocation set = data.set(p.getUUID());
            if (data.another(power, p.getUUID())) return Choices.label(power) + " is set for " + data.choice(power).name() + ": clear that first, or set it for " + name + ".";
            if (set != null && !set.equals(power)) return Choices.label(set) + " is set for " + name + ": clear that first, or set " + Choices.label(power) + ".";
            SleeperData.Sleeper s = data.of(p.getUUID());
            s.name = name;
            s.power = power;
            s.given = SleeperData.Sleeper.NEVER;
        }
        return lieDown(p, "console") ? status(p) : "Could not give " + name + " a power.";
    }

    /** Wakes what sleeps in {@code p} now, with its scene, as the first dawn would. */
    public static String wakeNow(ServerPlayer p) {
        String power = AwakeningService.dormantPower(p), name = p.getGameProfile().getName();
        if (power == null) return "Nothing sleeps in " + name + ".";
        return AwakeningService.wakes(p) ? power + " wakes in " + name + "." : power + " can't wake in " + name + " just now (an Eclipse, or a dampener).";
    }

    /** Forgets everything about {@code p}'s new power, asleep or only drawn; one already awake stays. They are given one afresh. */
    public static String forget(ServerPlayer p) {
        ResourceLocation asleep = PlayerAbilityService.getData(p).assignedPower().filter(e -> !e.getValue().isUnlocked()).map(Map.Entry::getKey).orElse(null);
        if (NewPowers.drawn(asleep)) take(p, asleep);
        UP.remove(p.getUUID());
        WAITING.remove(p.getUUID());
        return SleeperData.get(p.getServer()).forget(p.getUUID()) || asleep != null
                ? "Forgot what the new world gave " + p.getGameProfile().getName() + ": it begins again for them." : "The new world has given " + p.getGameProfile().getName() + " nothing yet.";
    }

    /** {@code p} goes back to the old world (the console undid their crossing): no new power goes with them, asleep or awake. */
    public static void undone(ServerPlayer p) {
        PlayerAbilityService.getData(p).assignedPower().map(Map.Entry::getKey).filter(NewPowers::is).ifPresent(power -> take(p, power));
        forget(p);
    }

    /** Everyone in the new world, a line each. */
    public static List<String> status(MinecraftServer server) {
        return server.getPlayerList().getPlayers().stream().filter(NewWorld::crossed).map(Sleepers::status).toList();
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) { UP.remove(event.getEntity().getUUID()); WAITING.remove(event.getEntity().getUUID()); }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) { UP.clear(); WAITING.clear(); }
}

package com.jayptucker.heroesevolved.worldwalking;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.data.PowerOwnershipSavedData;
import com.jayptucker.heroesevolved.events.AwakeningService;
import com.jayptucker.heroesevolved.intro.PowerIntroHistory;
import com.jayptucker.heroesevolved.network.ScreenTintPayload;
import com.jayptucker.heroesevolved.newpower.Choices;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.SleeperData;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.newworld.NewWorldData;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.village.Days;
import com.mojang.authlib.GameProfile;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Who carries the blade's shards, kept in {@link NewWorldData}: everything that asks whose they are asks here. They go to
 * whoever had Space-Time (the sword kept that power's time, and followed it home): at the last cut
 * ({@code endgame/LastCut.burst}), or as that player crosses if it couldn't be told then. Only in a world where nobody had
 * it do they go to whoever held the sword. An operator who set Worldwalking for somebody ({@code newpower/Choices}) comes
 * before all of that, and whoever they set another power for is passed over. They wait for a bearer who stops playing;
 * only an admin moves them after that.
 * Two of the bearer's hearts are steel for as long as they carry them ({@link SteelHearts}).
 *
 * <p>The bearer lands with no power, like everyone. At the first of the two slow beats that aren't quite their own,
 * Worldwalking lies down to sleep in them ({@link #give}), and it wakes in its own way: when their heart stops
 * ({@link Waking}). That is whenever something is about to kill them; and if nothing does all through their first night,
 * the beats come closer and closer together and their heart stops by itself at dawn ({@link #dawn}).
 */
public final class Bearer {
    /** Between one pair of beats and the next, in ticks: by day, and as dawn comes. */
    private static final int LEAST = 700, MOST = 1500, CLOSE = 44;
    /** After they are on their feet, before the first; and how long of the calendar must pass before the dawn it stops at. */
    private static final int FIRST = 200, A_NIGHT = 10_000;
    /** The beats begin to close in this long before that dawn, and are this near it when they say so. */
    private static final int NIGHT = 12_000, NEAR = 3_600;
    private static final ResourceLocation TIME = ModAbilities.TIME_MANIPULATION_ID, POWER = NewPowers.WORLDWALKING;
    private static long next = -1;

    private Bearer() {}

    // ---- Whose they are

    /**
     * The sword has just burst, and its shards go into whoever has Space-Time: the one who ran him through with it if they
     * do, else the one this world's Space-Time belongs to, there or not. With nobody like that in the world they go into
     * whoever ran him through with Hiro's sword; if it was another blade (or nobody), into whoever had it on them; else
     * into whoever struck. What the console set beforehand comes first ({@link Choices}). Nothing changes if they were
     * given out before.
     */
    public static void decide(MinecraftServer server, @Nullable ServerPlayer stabber, boolean hiros, List<ServerPlayer> holders) {
        if (NewWorldData.get(server).bearer() != null) return;
        SleeperData choices = SleeperData.get(server);
        boolean set = choices.choice(POWER) != null;
        UUID to = !set && stabber != null && hadTime(stabber) && open(choices, stabber.getUUID()) ? stabber.getUUID() : heir(server);
        if (to == null) {
            // Who struck with Hiro's sword; else who had it on them; else who struck.
            Map<UUID, String> line = new LinkedHashMap<>();
            if (stabber != null && hiros) line.put(stabber.getUUID(), stabber.getGameProfile().getName());
            for (ServerPlayer p : holders) line.putIfAbsent(p.getUUID(), p.getGameProfile().getName());
            if (stabber != null) line.putIfAbsent(stabber.getUUID(), stabber.getGameProfile().getName());
            to = Choices.shards(server, List.copyOf(line.keySet()));
            if (to != null) move(server, to, line.containsKey(to) ? line.get(to) : name(server, to));
        } else move(server, to, set ? choices.choice(POWER).name() : stabber != null && stabber.getUUID().equals(to) ? stabber.getGameProfile().getName() : name(server, to));
        if (set) WalkerData.get(server).chosen(true);
        if (stabber != null) SteelHearts.settle(stabber);
    }

    /**
     * Whose the shards are as things stand: whoever has them; before the last cut whomever the console set Worldwalking
     * for, or whoever has this world's Space-Time, there or not. Null: the last cut itself decides.
     */
    public static @Nullable UUID heir(MinecraftServer server) {
        UUID has = NewWorldData.get(server).bearer();
        if (has != null) return has;
        SleeperData choices = SleeperData.get(server);
        if (choices.choice(POWER) != null) return choices.choice(POWER).id();
        UUID owner = PowerOwnershipSavedData.get(server).owner(TIME).filter(id -> open(choices, id) && hadTime(server, id)).orElse(null);
        if (owner == null) for (ServerPlayer p : server.getPlayerList().getPlayers()) if (owner == null && open(choices, p.getUUID()) && hadTime(p)) owner = p.getUUID();
        return owner;
    }

    /** Whether the console has set no other power for {@code id}. */
    private static boolean open(SleeperData choices, UUID id) { return choices.set(id) == null || POWER.equals(choices.set(id)); }

    /** Whether {@code p} has the shards, or will have as they cross: they draw no power of their own. */
    public static boolean comes(ServerPlayer p) {
        return is(p) || (hadTime(p) || POWER.equals(SleeperData.get(p.getServer()).set(p.getUUID()))) && claims(p, true);
    }

    /** Whether Space-Time was {@code id}'s power: the one the crossing took, or before they cross the one they have. */
    static boolean hadTime(MinecraftServer server, UUID id) {
        NewWorldData.Crossed c = NewWorldData.get(server).crossed(id);
        return c != null ? TIME.equals(c.power()) : PowerOwnershipSavedData.holds(server, id, TIME);
    }
    private static boolean hadTime(ServerPlayer p) {
        NewWorldData.Crossed c = NewWorldData.get(p.getServer()).crossed(p.getUUID());
        return c != null ? TIME.equals(c.power()) : PlayerAbilityService.getData(p).hasAbility(TIME);
    }

    public static boolean is(ServerPlayer p) { return p.getServer() != null && p.getUUID().equals(NewWorldData.get(p.getServer()).bearer()); }

    /**
     * {@code p} is crossing for the first time, and {@code power} has just been taken from them. The bed or anchor they
     * woke at is remembered (it is what their first cut opens on, if they are the bearer), and if the power was Space-Time
     * (or the console set Worldwalking for them) the shards are theirs.
     */
    public static void crossed(ServerPlayer p, @Nullable ResourceLocation power) {
        WalkerData data = WalkerData.get(p.getServer());
        WalkerData.Walker w = data.of(p.getUUID());
        BlockPos bed = p.getRespawnPosition();
        w.home = bed == null ? null : GlobalPos.of(p.getRespawnDimension(), bed);
        w.given = WalkerData.Walker.NEVER;
        w.woke = w.near = false;
        data.setDirty();
        if (TIME.equals(power) || POWER.equals(SleeperData.get(p.getServer()).set(p.getUUID()))) claim(p, true);
    }

    /**
     * Whoever had Space-Time has the first claim on the shards, unless whoever carries them had it too, or Worldwalking
     * has woken in them, or the console chose: whom it set Worldwalking for claims them instead, and nobody it set another
     * power for does. {@code now}: they are crossing this moment.
     */
    private static void claim(ServerPlayer p, boolean now) {
        if (!claims(p, now)) return;
        MinecraftServer server = p.getServer();
        move(server, p.getUUID(), p.getGameProfile().getName());
        if (SleeperData.get(server).choice(POWER) != null) WalkerData.get(server).chosen(true);
        SteelHearts.settle(p);
    }
    private static boolean claims(ServerPlayer p, boolean now) {
        MinecraftServer server = p.getServer();
        SleeperData choices = SleeperData.get(server);
        UUID has = NewWorldData.get(server).bearer();
        if (p.getUUID().equals(has) || has != null && woke(server, has)) return false;
        if (choices.choice(POWER) != null) return choices.choice(POWER).id().equals(p.getUUID());
        if (!open(choices, p.getUUID()) || WalkerData.get(server).chosen() && (has != null || !now)) return false;
        return has == null || !hadTime(server, has);
    }

    /**
     * {@code p} comes into a world that begins with the fall ({@code newworld/Beginning}), where no last cut ever gave the shards to anybody: they
     * are in whoever comes down first, unless the console has said whose they are, or has set another power for them, or has marked four others
     * for the main four, of which Worldwalking is one. True if they are {@code p}'s.
     */
    public static boolean began(ServerPlayer p) {
        MinecraftServer server = p.getServer();
        SleeperData choices = SleeperData.get(server);
        if (NewWorldData.get(server).bearer() == null && !WalkerData.get(server).chosen() && choices.choice(POWER) == null && open(choices, p.getUUID())
                && (choices.marked().size() < SleeperData.MARKS || choices.marked().containsKey(p.getUUID()))) move(server, p.getUUID(), p.getGameProfile().getName());
        SteelHearts.settle(p);
        return is(p);
    }

    /** Worldwalking has woken in {@code id} (or was given to them awake by the console): the shards stay where they are. */
    static boolean woke(MinecraftServer server, UUID id) {
        WalkerData.Walker w = WalkerData.get(server).of(id);
        return w.woke || w.given < 0 && PowerOwnershipSavedData.holds(server, id, POWER);
    }

    /**
     * At login, before anything else asks what power they have: a power that was sleeping in them when the shards went to
     * someone else is gone; and whoever had Space-Time in a world that crossed before this rule claims the shards now.
     */
    public static void login(ServerPlayer p) {
        MinecraftServer server = p.getServer();
        WalkerData data = WalkerData.get(server);
        WalkerData.Walker w = data.all().get(p.getUUID());
        if (w != null && w.given == WalkerData.Walker.TAKEN) {
            w.given = WalkerData.Walker.NEVER;
            data.setDirty();
            if (!is(p)) asleep(p, true);
        }
        NewWorldData.Crossed c = NewWorldData.get(server).crossed(p.getUUID());
        // (Not once another of the new world's powers is in them: the console had chosen.)
        if (c != null && TIME.equals(c.power()) && PlayerAbilityService.getData(p).assignedPower().filter(e -> NewPowers.is(e.getKey())).isEmpty()) claim(p, false);
    }

    private static void move(MinecraftServer server, @Nullable UUID to, String name) {
        NewWorldData data = NewWorldData.get(server);
        UUID was = data.bearer();
        WalkerData walkers = WalkerData.get(server);
        if (was != null && !was.equals(to)) takeBack(server, walkers, was);
        data.bearer(to, name);
        if (to != null) {
            WalkerData.Walker w = walkers.of(to);
            w.given = WalkerData.Walker.NEVER;
            w.woke = w.near = false;
        }
        walkers.setDirty();
        next = -1;
        // The steel in two of their hearts goes where the shards go.
        SteelHearts.settle(server);
        for (UUID id : new UUID[]{was, to}) if (id != null && online(server, id) instanceof ServerPlayer p) SteelHearts.settle(p);
    }

    /** The console sends {@code p}, who has Space-Time, on without a last cut, and nobody has the shards: the blade went into them. */
    public static void sent(ServerPlayer p) { if (NewWorldData.get(p.getServer()).bearer() == null) claim(p, true); }

    /** The console undoes the crossing of {@code p}, who was given the shards by no last cut: they and what slept or woke with them are gone, and nobody has chosen. */
    public static void undone(ServerPlayer p) {
        if (awake(p)) take(p);
        move(p.getServer(), null, "");
        SteelHearts.settle(p);
    }

    /** What sleeps in {@code was} goes with the shards; someone who isn't there loses it when they next join. */
    private static void takeBack(MinecraftServer server, WalkerData walkers, UUID was) {
        WalkerData.Walker w = walkers.of(was);
        if (w.given < 0 || w.woke) return;
        ServerPlayer p = online(server, was);
        w.given = p == null ? WalkerData.Walker.TAKEN : WalkerData.Walker.NEVER;
        if (p != null) asleep(p, true);
        else if (PowerOwnershipSavedData.get(server).owner(POWER).filter(was::equals).isPresent()) PowerOwnershipSavedData.get(server).release(POWER);
    }

    /** Whether Worldwalking, still asleep in {@code id}'s saved file, went with the shards while they were away. */
    public static boolean gone(MinecraftServer server, UUID id, ResourceLocation power) {
        WalkerData.Walker w = POWER.equals(power) ? WalkerData.get(server).all().get(id) : null;
        return w != null && w.given == WalkerData.Walker.TAKEN;
    }

    /**
     * The shards go to {@code to} with Worldwalking, which the console moved out of whoever had them, awake or asleep
     * ({@code admin/PowerMove}). What is awake is put into them there; what slept lies down in them once they are on their feet.
     */
    public static void hand(MinecraftServer server, UUID from, ServerPlayer to) {
        move(server, to.getUUID(), to.getGameProfile().getName());
        WalkerData data = WalkerData.get(server);
        // (Whoever had it awake has nothing of it left: if the shards ever come back to them it starts over.)
        WalkerData.Walker w = data.of(from);
        if (w.given != WalkerData.Walker.TAKEN) w.given = WalkerData.Walker.NEVER;
        w.woke = w.near = false;
        data.chosen(true);
        SteelHearts.settle(to);
    }

    /** Whether Worldwalking sleeps in {@code p}; {@code take}: and it is taken out of them, free for someone else. */
    private static boolean asleep(ServerPlayer p, boolean take) {
        boolean asleep = PlayerAbilityService.getData(p).ability(POWER).filter(a -> !a.isUnlocked()).isPresent();
        if (asleep && take) take(p);
        return asleep;
    }
    private static void take(ServerPlayer p) {
        PlayerAbilityService.removeAssignedAbility(p);
        PowerOwnershipSavedData owners = PowerOwnershipSavedData.get(p.getServer());
        if (owners.owner(POWER).filter(p.getUUID()::equals).isPresent()) owners.release(POWER);
    }
    private static boolean awake(ServerPlayer p) { return PlayerAbilityService.getData(p).ability(POWER).filter(a -> a.isUnlocked()).isPresent(); }

    public static @Nullable ServerPlayer online(MinecraftServer server, UUID id) {
        ServerPlayer p = server.getPlayerList().getPlayer(id);
        // Game-test players are in no list.
        for (var level : server.getAllLevels()) if (p == null && level.getPlayerByUUID(id) instanceof ServerPlayer there) p = there;
        return p;
    }
    private static String name(MinecraftServer server, UUID id) {
        ServerPlayer p = online(server, id);
        if (p != null) return p.getGameProfile().getName();
        return server.getProfileCache() == null ? "someone" : server.getProfileCache().get(id).map(GameProfile::getName).orElse("someone");
    }

    // ---- The console

    /** The console's: gives them to {@code p}, or (null) to nobody. Never out of someone the power has woken in. */
    public static String set(MinecraftServer server, @Nullable ServerPlayer p) {
        NewWorldData data = NewWorldData.get(server);
        UUID was = data.bearer();
        if (was != null && (p == null || !was.equals(p.getUUID())) && holdsAwake(server, was))
            return "Worldwalking has woken in " + data.bearerName() + ": remove that power from them first (Player page), then move the shards.";
        SleeperData choices = SleeperData.get(server);
        if (p != null && !open(choices, p.getUUID()))
            return Choices.label(choices.set(p.getUUID())) + " is set for " + p.getGameProfile().getName() + " (New world, Powers, Who gets which): clear that first.";
        // This is the later word on whose they are.
        String before = p == null || choices.another(POWER, p.getUUID()) ? Choices.unsetShards(server) : "";
        move(server, p == null ? null : p.getUUID(), p == null ? "" : p.getGameProfile().getName());
        if (p != null) SteelHearts.settle(p);
        WalkerData.get(server).chosen(true);
        if (p == null) return "Nobody carries the blade's shards now; the next last cut, or the next Space-Time player to cross, decides." + before;
        return p.getGameProfile().getName() + " carries the blade's shards now, two of their hearts are steel" + (awake(p) ? ", and Worldwalking is awake in them."
                : NewWorld.is(p.level().dimension()) ? ": Worldwalking goes to sleep in them in a few seconds, and wakes when something is about to kill them, or at dawn." : ": Worldwalking will sleep in them once they are in the new world.") + before;
    }

    /**
     * The console set Worldwalking for {@code id}, there or not. Before anyone has the shards that is all there is to do
     * ({@link #decide} asks); once they have been given out, or anyone has crossed without them, they are {@code id}'s now.
     * Returns what came of it, for the console.
     */
    public static String choose(MinecraftServer server, UUID id, String name) {
        NewWorldData data = NewWorldData.get(server);
        UUID was = data.bearer();
        if (was == null && !data.any()) return data.begins() ? " The blade's shards go into them as they come down." : " The blade's shards go into them at the last cut, whoever strikes it.";
        String from = data.bearerName();
        WalkerData.get(server).chosen(true);
        if (id.equals(was)) return " They carry the blade's shards already.";
        move(server, id, name);
        return was == null ? " The blade's shards are theirs now." : " The blade's shards go from " + from + " to them.";
    }

    /** The console set another power for {@code id}, who has the shards: nobody does now. */
    public static void letGo(MinecraftServer server, UUID id) { if (id.equals(NewWorldData.get(server).bearer())) move(server, null, ""); }
    private static boolean holdsAwake(MinecraftServer server, UUID id) {
        ServerPlayer p = online(server, id);
        return p != null ? awake(p) : woke(server, id) && PowerOwnershipSavedData.holds(server, id, POWER);
    }
    public static String status(MinecraftServer server) {
        NewWorldData data = NewWorldData.get(server);
        if (data.bearer() == null) return "nobody carries the blade's shards" + (data.begins() && !data.any() && !WalkerData.get(server).chosen() && SleeperData.get(server).choice(POWER) == null ? " yet (whoever comes down first does)" : "");
        String who = data.bearerName() + " carries the blade's shards ";
        WalkerData.Walker w = WalkerData.get(server).of(data.bearer());
        if (holdsAwake(server, data.bearer())) return who + "(Worldwalking is awake in them)";
        if (w.given < 0) return who + "(nothing sleeps in them until they are on their feet in the new world with no power)";
        if (w.woke) return who + "(Worldwalking woke in them and was removed since)";
        long left = dawn(w.given) - Days.clock(server.overworld());
        return who + (left > 0 ? "(Worldwalking sleeps in them: their heart stops when something is about to kill them, or by itself at dawn in " + Math.max(1, left / 1200) + " min)"
                : "(Worldwalking sleeps in them: their heart stops as soon as they stand still)");
    }

    // ---- The beat that isn't theirs

    static void tick(MinecraftServer server) {
        long now = server.overworld().getGameTime();
        if (now % 10 != 0) return;
        UUID id = NewWorldData.get(server).bearer();
        ServerPlayer p = id == null ? null : server.getPlayerList().getPlayer(id);
        if (p == null) next = -1; else tick(p, now);
    }

    static void tick(ServerPlayer p, long now) {
        WalkerData data = WalkerData.get(p.getServer());
        WalkerData.Walker w = data.of(p.getUUID());
        // Once it has woken, their heart really skips (Heartbeat).
        if (awake(p) || NewPowers.wields(p, POWER)) {
            if (!w.woke && awake(p)) { w.woke = true; data.setDirty(); }
            next = -1;
            return;
        }
        if (!p.isAlive() || p.isSpectator() || !NewWorld.is(p.level().dimension()) || com.jayptucker.heroesevolved.cutscene.CutsceneGuard.watching(p)) { next = -1; return; }
        long today = Days.clock(p.serverLevel());
        long left = Long.MAX_VALUE;
        if (asleep(p, false) && w.given >= 0) {
            // An admin has set the time back: it is counted from now.
            if (today < w.given) { w.given = today; data.setDirty(); }
            left = dawn(w.given) - today;
            if (left <= 0 && still(p) && AwakeningService.heartStops(p)) { next = -1; return; }
        }
        if (next < 0) { next = now + FIRST; return; }
        if (now < next) return;
        next = now + between(left, p.getRandom().nextFloat());
        beat(p, .9F);
        p.getServer().tell(new net.minecraft.server.TickTask(p.getServer().getTickCount() + 11, () -> beat(p, .7F)));
        NewWorldData world = NewWorldData.get(p.getServer());
        if (!world.heard()) {
            world.heard(true);
            say(p, "worldwalking.heroesevolved.first_beat");
        } else if (left < NEAR && !w.near) {
            w.near = true;
            data.setDirty();
            say(p, "worldwalking.heroesevolved.near_beat");
        }
        give(p, data, w, today);
    }

    /** The dawn a sleeping bearer's heart stops at by itself: the first after a whole night, by the calendar (sleeping counts). */
    public static long dawn(long given) { return (Math.floorDiv(given + A_NIGHT, Days.DAY) + 1) * Days.DAY; }

    /** Ticks to the next pair of beats with {@code left} ticks to that dawn: a slow, uneven wait that closes in all through the night. */
    static int between(long left, float random) {
        float slow = LEAST + random * (MOST - LEAST);
        return Math.round(Mth.lerp(Math.clamp(left / (float) NIGHT, 0, 1), CLOSE, slow));
    }

    /** Worldwalking lies down in them, to wake in its own way. Once: what an admin takes away after that stays away. */
    private static void give(ServerPlayer p, WalkerData data, WalkerData.Walker w, long today) {
        if (w.given >= 0 || PlayerAbilityService.getData(p).hasAssignedPower()) return;
        PowerOwnershipSavedData.get(p.getServer()).reclaimForAdmin(p.getServer(), POWER, p.getUUID());
        // (Whoever else an admin gave it to keeps it: the shards bring it to their bearer all the same.)
        if (!PlayerAbilityService.assignShared(p, POWER)) return;
        w.given = today;
        w.woke = w.near = false;
        data.setDirty();
        // It wakes with its scene, even in someone the console once gave it to.
        Set<ResourceLocation> seen = new HashSet<>(p.getData(ModDataAttachments.POWER_INTRO_HISTORY).seen());
        if (seen.remove(POWER)) p.setData(ModDataAttachments.POWER_INTRO_HISTORY, new PowerIntroHistory(seen));
    }

    /** On their feet with nothing in their hands to finish: it never takes them out of a chest, a bed, a boat or the water. */
    public static boolean still(ServerPlayer p) {
        return p.onGround() && !p.isSleeping() && !p.isPassenger() && !p.isInWater() && !p.isInLava() && p.containerMenu == p.inventoryMenu;
    }

    private static void say(ServerPlayer p, String key) { p.sendSystemMessage(Component.translatable(key).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC)); }

    /** Theirs alone to hear; whoever is near sees the light under the skin. */
    private static void beat(ServerPlayer p, float volume) {
        if (p.connection == null || p.hasDisconnected()) return;
        p.playNotifySound(SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, volume, .6F);
        ScreenTintPayload.send(p, 0x1CC9B4FF, 9, ScreenTintPayload.Style.VIGNETTE);
        WorldwalkingService.show(p, Piece.WW_WAKE, Shards.heart(p), Shards.heart(p).add(0, 1, 0), 1, p, Waking.STIR);
    }

    static void clear() { next = -1; }
}

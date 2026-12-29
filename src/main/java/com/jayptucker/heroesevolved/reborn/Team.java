package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Who a main quest of the new world can't be done without: the one question every scene and place of the story asks. A quest
 * whose people aren't there stops, and says that it takes a team of Evolved people. Nobody stands in for them. <b>It takes only
 * those whose powers it uses</b>: Aurora and Sunborn can do theirs alone, whoever else is away (decided, 2026-12-23). An admin
 * can give a missing player's power to somebody else, or let everyone through without ({@link #ANYONE}: off unless they say so).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Team {
    /** The quests, and the powers each takes: only asleep in somebody, where the quest is what wakes them. */
    public enum Quest {
        /** Lily's tour from its first step ({@link Tour#waits}), and the girders it ends under. */
        GIRDERS(true, NewPowers.REDSHIFT), TABLE(true, NewPowers.AURORA, NewPowers.SUNBORN), SHIP(false, NewPowers.AURORA, NewPowers.SUNBORN), NOONDAY(false, NewPowers.AURORA, NewPowers.SUNBORN),
        /** Chapter Two: the seam at the crash site, and the door home from it. */
        CRASH(false, NewPowers.WORLDWALKING),
        /** The night Guynorman comes to town: somebody isn't there at the end of it. */
        NIGHT(false, NewPowers.SUNBORN),
        /** The lighthouse, from both ends of it: Sunborn is in its cellar. */
        LIGHTHOUSE(false, NewPowers.SUNBORN),
        /** The tunnel Hugh dropped his lamp in ({@link RedLamp}): somebody has to run at the end of it. */
        TUNNEL(false, NewPowers.REDSHIFT),
        /** The last night at Noonday: the shield, the shard and the catch. */
        LAST(false, NewPowers.AURORA, NewPowers.SUNBORN, NewPowers.REDSHIFT, NewPowers.WORLDWALKING);

        final boolean wakes;
        final List<ResourceLocation> powers;
        Quest(boolean wakes, ResourceLocation... powers) { this.wakes = wakes; this.powers = List.of(powers); }
    }

    /** The flag of {@link RebornData} for "anyone may". */
    static final String ANYONE = "team:anyone";
    /** How long before somebody is told again, in ticks. */
    private static final int AGAIN = 20 * 20;
    private static final Map<UUID, Integer> TOLD = new HashMap<>();
    /** Whoever is told as soon as their box is shut, and for which quest. */
    private static final Map<ServerPlayer, Quest> AFTER = new HashMap<>();

    private Team() {}

    /** Whether an admin lets a quest go on without its people. */
    static boolean anyone(MinecraftServer server) { return RebornData.get(server).flag(ANYONE); }

    /** The powers {@code quest} takes that nobody among {@code round} has. */
    static List<ResourceLocation> lacks(Collection<ServerPlayer> round, Quest quest) {
        List<ResourceLocation> out = new ArrayList<>();
        for (ResourceLocation power : quest.powers) if (round.stream().noneMatch(p -> has(p, power, quest.wakes))) out.add(power);
        return out;
    }
    private static boolean has(ServerPlayer p, ResourceLocation power, boolean asleep) {
        return NewPowers.wields(p, power) || asleep && power.getPath().equals(com.jayptucker.heroesevolved.events.AwakeningService.dormantPower(p));
    }

    /** Everybody on the server, wherever they are. */
    static List<ServerPlayer> everyone(MinecraftServer server) {
        List<ServerPlayer> out = new ArrayList<>();
        for (var level : server.getAllLevels()) out.addAll(level.players());
        return out;
    }
    /**
     * Whether {@code round} has everyone {@code quest} takes, whoever else is away. Where an admin lets anyone past, a power
     * nobody on the server has is done without, and one somebody has is still waited for.
     */
    static boolean enough(MinecraftServer server, Collection<ServerPlayer> round, Quest quest) {
        List<ResourceLocation> lacks = lacks(round, quest);
        return lacks.isEmpty() || anyone(server) && !round.isEmpty() && lacks(everyone(server), quest).containsAll(lacks);
    }
    /** {@link #enough}; if not, each of them is told why, now and then. */
    static boolean may(MinecraftServer server, Collection<ServerPlayer> round, Quest quest) {
        if (enough(server, round, quest)) return true;
        round.forEach(p -> refuse(p, quest));
        return false;
    }

    /**
     * "This takes a team of Evolved people": with the powers' names only once they are awake, as nobody knows them before. Somebody who is being
     * talked to is told once that is over: the chat is hidden while the box is up, and the line over the hotbar is gone by the time it shuts.
     */
    static void refuse(ServerPlayer p, Quest quest) {
        if (Dialogue.of(p) != null) { AFTER.put(p, quest); return; }
        int now = p.server.getTickCount();
        Integer told = TOLD.get(p.getUUID());
        if (told != null && now - told < AGAIN && now >= told) return;
        TOLD.put(p.getUUID(), now);
        // (The two of them have no names for it either until the tracker.)
        Component line = quest.wakes || Reborn.beat(p.server).before(Beat.TRACKER) ? Component.translatable("reborn.heroesevolved.team")
                : Component.translatable("reborn.heroesevolved.team.powers", Reborn.names(quest.powers.stream().map(com.jayptucker.heroesevolved.newpower.Choices::label).toList()));
        p.sendSystemMessage(line.copy().withStyle(ChatFormatting.GOLD));
        p.displayClientMessage(line.copy().withStyle(ChatFormatting.GOLD), true);
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        if (AFTER.isEmpty()) return;
        for (var e : List.copyOf(AFTER.entrySet())) {
            ServerPlayer p = e.getKey();
            if (!p.isRemoved() && Dialogue.of(p) != null) continue;
            AFTER.remove(p);
            if (!p.isRemoved()) refuse(p, e.getValue());
        }
    }

    /** What the story comes to next that takes particular people, or null. */
    static @Nullable Quest next(MinecraftServer server) {
        return switch (Reborn.beat(server)) {
            case PATCHED, TOUR -> Quest.GIRDERS;
            case CALL -> Quest.TABLE;
            case TRACKER, SHIP, ABOARD -> Quest.SHIP;
            case FAR, NOONDAY, HALL, RUN -> Quest.NOONDAY;
            case FALL -> Quest.CRASH;
            case PLAN, NIGHT -> Quest.NIGHT;
            case TAKEN -> Quest.LIGHTHOUSE;
            default -> null;
        };
    }

    /** The powers the story's next quest takes that nobody on the server has: what holds it up. */
    static List<ResourceLocation> missing(MinecraftServer server) {
        Quest quest = next(server);
        return quest == null || anyone(server) ? List.of() : lacks(everyone(server), quest);
    }

    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { TOLD.clear(); AFTER.clear(); }
}

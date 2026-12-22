package com.jayptucker.heroesevolved.gifted;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.config.HeroesEvolvedConfig;
import com.jayptucker.heroesevolved.radio.EmergencyBand;
import com.jayptucker.heroesevolved.village.VillageTickets;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.raid.Raid;
import net.minecraft.world.entity.raid.Raider;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Raids with champions: a wave's leader (the one carrying the banner) may carry a power
 * ({@link HeroesEvolvedConfig.Common#giftedRaidChampionChance}, likelier in later waves), and the last wave's leader
 * always does, at Epic or better. A raided village also calls for help on the emergency band for as long as the raid
 * lasts, so other players hundreds of blocks off can come, and remembers how it ended like any other trouble
 * ({@link #remember}: saved, hit or fallen, thanked by {@code VillageThanks}, its flare ending all clear or dark).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class GiftedRaids {
    /** A raid calling for help: its village's bell, how many of the village there were, and who killed how many raiders. */
    private record Watched(Raid raid, ServerLevel level, EmergencyBand.Call call, net.minecraft.core.BlockPos bell, int village,
                           Map<java.util.UUID, Integer> kills) {}
    /** Raids calling for help, by level and raid id. */
    private static final Map<String, Watched> RAIDS = new HashMap<>();
    /** Waves that already have their champion. */
    private static final Set<String> CHAMPIONED = new HashSet<>();
    /**
     * When each village (by level and bell) last remembered a raid. A raid farm brings one every minute or two: only the
     * first in a day is remembered and thanked ({@link #REMEMBER_EVERY}); the rest only say how they ended.
     */
    private static final Map<String, Long> REMEMBERED = new HashMap<>();
    public static final int REMEMBER_EVERY = 24000;

    private GiftedRaids() {}

    private static String key(ServerLevel level, Raid raid) { return level.dimension().location() + "#" + raid.getId(); }

    /** Called as a raider joins its raid: the wave leader may become its champion. True if it did. */
    static boolean champion(Raider raider) {
        Raid raid = raider.getCurrentRaid();
        if (raid == null || !(raider.level() instanceof ServerLevel level)) return false;
        watch(level, raid);
        if (!raider.isPatrolLeader() || !GiftedMobs.mayCarry(raider) || !com.jayptucker.heroesevolved.events.WorldEvent.GIFTED_RAIDERS.on(level)) return false;
        int wave = raider.getWave(), waves = raid.getNumGroups(level.getDifficulty());
        boolean last = wave >= waves;
        String waveKey = key(level, raid) + "/" + wave;
        if (CHAMPIONED.contains(waveKey)) return false;
        double chance = HeroesEvolvedConfig.COMMON.giftedRaidChampionChance.get() * (1 + .25 * (wave - 1));
        if (!last && raider.getRandom().nextDouble() >= chance) return false;
        CHAMPIONED.add(waveKey);
        Rarity floor = last ? Rarity.EPIC : wave * 2 > waves ? Rarity.RARE : Rarity.UNCOMMON;
        GiftedMobs.bestow(raider, GiftedMobs.randomPower(raider.getRandom()), Rarity.roll(raider.getRandom(), floor), true,
                Gift.Origin.RAID, raid.getCenter(), null);
        return true;
    }

    /** A raid has begun: its village calls for help, and stays loaded while the raid lasts. */
    private static void watch(ServerLevel level, Raid raid) {
        String key = key(level, raid);
        if (RAIDS.containsKey(key)) return;
        EmergencyBand.Call call = EmergencyBand.call(level, raid.getCenter(), EmergencyBand.Trouble.RAID, words(level, raid), 20 * 60 * 30);
        VillageTickets.hold(level, raid.getCenter(), "raid:" + key);
        net.minecraft.core.BlockPos bell = com.jayptucker.heroesevolved.village.Villages.bell(level, raid.getCenter());
        RAIDS.put(key, new Watched(raid, level, call, bell, com.jayptucker.heroesevolved.village.Villages.members(level, bell).size(),
                new HashMap<>()));
    }

    private static Component words(ServerLevel level, Raid raid) {
        int waves = raid.getNumGroups(level.getDifficulty());
        return Component.literal("Raiders at the village! Wave " + Math.max(1, raid.getGroupsSpawned()) + " of " + waves
                + ", " + raid.getTotalRaidersAlive() + " raiders. Come quick!");
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.overworld().getGameTime() % 20 != 0 || RAIDS.isEmpty()) return;
        for (Map.Entry<String, Watched> e : Map.copyOf(RAIDS).entrySet()) {
            Watched w = e.getValue();
            if (w.level.getServer() != server) continue;
            if (w.raid.isOver() || w.raid.isStopped() || !EmergencyBand.live(w.call)) {
                end(e.getKey(), w, true);
                continue;
            }
            w.call.say(words(w.level, w.raid));
        }
    }

    /** A raider of a watched raid killed by a player: it counts toward who ended the raid. */
    @SubscribeEvent
    public static void raiderDied(net.neoforged.neoforge.event.entity.living.LivingDeathEvent event) {
        if (!(event.getEntity() instanceof Raider raider) || raider.getCurrentRaid() == null || !(raider.level() instanceof ServerLevel level)
                || !(event.getSource().getEntity() instanceof net.minecraft.server.level.ServerPlayer killer)) return;
        Watched w = RAIDS.get(key(level, raider.getCurrentRaid()));
        if (w != null) w.kills.merge(killer.getUUID(), 1, Integer::sum);
    }

    private static void end(String key, Watched w, boolean over) {
        RAIDS.remove(key);
        // How it ended goes on record first, so the call's last flare says so. A stopped raid (its village gone, the
        // difficulty turned to peaceful, the server closing) is not remembered.
        if (over && (w.raid.isVictory() || w.raid.isLoss())) {
            int alive = com.jayptucker.heroesevolved.village.Villages.members(w.level, w.bell).size();
            remember(w.level, w.raid.getCenter(), w.bell, w.raid.isVictory(), alive, Math.max(w.village, alive), w.kills,
                    fresh(w.level, w.bell));
        }
        EmergencyBand.end(w.call);
        VillageTickets.release("raid:" + key);
        CHAMPIONED.removeIf(k -> k.startsWith(key + "/"));
    }

    /**
     * How a raid's ending is remembered, as a storm's is: won, the village was saved (the chat line says who was lost);
     * lost, it was hit; with nobody left, it fell.
     */
    public static com.jayptucker.heroesevolved.village.VillageMemory.Outcome outcome(boolean victory, int alive, int total) {
        if (total > 0 && alive == 0) return com.jayptucker.heroesevolved.village.VillageMemory.Outcome.FALLEN;
        return victory ? com.jayptucker.heroesevolved.village.VillageMemory.Outcome.SAVED
                : com.jayptucker.heroesevolved.village.VillageMemory.Outcome.HIT;
    }

    /**
     * A raid is over: its village remembers it like any other trouble ({@code record}: the day's first raid there; see
     * {@link #fresh}). Whoever killed the most raiders ended it (if they won); everyone who killed one, and everyone within
     * 48 blocks, was there. Everyone who saw it or is on the band is told how it went.
     */
    public static void remember(ServerLevel level, net.minecraft.core.BlockPos center, net.minecraft.core.BlockPos bell, boolean victory,
                                int alive, int total, Map<java.util.UUID, Integer> kills, boolean record) {
        var outcome = outcome(victory, alive, total);
        java.util.List<net.minecraft.server.level.ServerPlayer> present = new java.util.ArrayList<>();
        net.minecraft.server.level.ServerPlayer hero = null;
        int most = 0;
        for (var e : kills.entrySet()) {
            if (!(level.getPlayerByUUID(e.getKey()) instanceof net.minecraft.server.level.ServerPlayer p)) continue;
            present.add(p);
            if (e.getValue() > most) { most = e.getValue(); hero = p; }
        }
        net.minecraft.world.phys.Vec3 middle = net.minecraft.world.phys.Vec3.atCenterOf(center);
        for (net.minecraft.server.level.ServerPlayer p : level.players())
            if (!present.contains(p) && !p.isSpectator() && p.position().distanceToSqr(middle) <= 48 * 48) present.add(p);
        if (record) com.jayptucker.heroesevolved.village.VillageMemory.record(level, bell, "a raid", outcome, victory ? hero : null, present, alive, total);
        String line = !victory ? (outcome == com.jayptucker.heroesevolved.village.VillageMemory.Outcome.FALLEN ? "The raiders have taken the village. Nobody was left."
                        : total == 0 ? "The raiders won." : "The raiders won. " + alive + " of " + total + " of the village lived.")
                : alive >= total ? "The raiders are beaten. Nobody in the village was lost." : "The raiders are beaten. " + alive + " of " + total + " of the village lived.";
        for (net.minecraft.server.level.ServerPlayer p : EmergencyBand.sawOrHeard(level.players(), middle, net.minecraft.world.phys.Vec3.atCenterOf(bell)))
            p.sendSystemMessage(Component.literal(line).withStyle(victory ? net.minecraft.ChatFormatting.GREEN
                    : outcome == com.jayptucker.heroesevolved.village.VillageMemory.Outcome.FALLEN ? net.minecraft.ChatFormatting.DARK_RED
                    : net.minecraft.ChatFormatting.GOLD));
    }

    /** True, and noted, if this village hasn't remembered a raid in the last {@link #REMEMBER_EVERY} ticks. */
    public static boolean fresh(ServerLevel level, net.minecraft.core.BlockPos bell) {
        String key = level.dimension().location() + "@" + bell.asLong();
        long now = level.getGameTime();
        Long last = REMEMBERED.get(key);
        if (last != null && now - last < REMEMBER_EVERY) return false;
        REMEMBERED.put(key, now);
        return true;
    }

    /** Raids calling now (tests, admin). */
    public static int calling() { return RAIDS.size(); }

    @SubscribeEvent
    public static void stop(ServerStoppingEvent event) {
        for (Map.Entry<String, Watched> e : Map.copyOf(RAIDS).entrySet()) end(e.getKey(), e.getValue(), false);
        CHAMPIONED.clear();
        REMEMBERED.clear();
    }
}

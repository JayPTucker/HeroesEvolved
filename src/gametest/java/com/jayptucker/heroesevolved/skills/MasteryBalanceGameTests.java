package com.jayptucker.heroesevolved.skills;

import com.google.gson.JsonObject;
import com.mojang.authlib.GameProfile;
import com.mojang.serialization.JsonOps;
import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.config.HeroesEvolvedConfig;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.progression.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import java.util.UUID;

@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class MasteryBalanceGameTests {
    private static ServerPlayer player(GameTestHelper h) {
        var p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "mastery-balance"));
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 2, 3))));
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(ModAbilities.PHASING_ID).unlock(ModAbilities.PHASING_ID));
        return p;
    }

    private static Pillager foe(GameTestHelper h, ServerPlayer p) {
        var mob = EntityType.PILLAGER.create(h.getLevel());
        mob.setPos(p.position());
        mob.getPersistentData().putBoolean(com.jayptucker.heroesevolved.gifted.GiftedMobs.ROLLED, true);
        return mob;
    }

    private static PlayerProgressionData roundTrip(PlayerProgressionData data) {
        var saved = PlayerProgressionData.CODEC.encodeStart(JsonOps.INSTANCE, data).getOrThrow();
        return PlayerProgressionData.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow();
    }

    /**
     * December 2026: levels came too fast, and kept coming too fast at three times the Mastery (Trello #245). The curve
     * now climbs steeper toward the top (3,000 / 11,000 / 24,000 / 42,000 for tiers 2 to 5), and a save from any older
     * curve moves to the same level and the same share of the way to the next, so nobody loses a level, ability or point.
     */
    @GameTest(template = "rewind_empty", batch = "mastery.curve")
    public static void levelsClimbSteeplyAndOldSavesKeepTheirPlace(GameTestHelper h) {
        var levels = new int[] {3, 6, 7, 10, 15, 16, 19, 20};
        var needs = new long[] {3000, 11000, 14250, 24000, 42000, 47400, 63600, 69000};
        for (int i = 0; i < levels.length; i++)
            h.assertTrue(PowerLevels.masteryFor(levels[i]) == needs[i],
                    "Level " + levels[i] + " needs " + needs[i] + " Mastery: " + PowerLevels.masteryFor(levels[i]));
        // Each curve's saves: {Mastery saved, where it lands now}. Curve 1 is the original (no "curve" saved).
        long[][][] curves = {
                {{0, 0}, {800, 3000}, {1000, 4000}, {2400, 11000}, {4800, 24000}, {8000, 42000}, {8960, 47400}},
                {{1600, 3000}, {2000, 4000}, {4800, 11000}, {16000, 42000}, {17920, 47400}},
                {{2000, 3000}, {2500, 4000}, {6000, 11000}, {20000, 42000}, {22400, 47400}},
                {{2400, 3000}, {7200, 11000}, {9000, 14250}, {24000, 42000}, {26880, 47400}}};
        for (int c = 0; c < curves.length; c++) for (long[] move : curves[c]) {
            JsonObject old = new JsonObject(); old.addProperty("mastery", move[0]);
            if (c > 0) old.addProperty("curve", c + 1);
            long moved = PlayerProgressionData.CODEC.parse(JsonOps.INSTANCE, old).getOrThrow().mastery();
            h.assertTrue(moved == move[1], "Curve-" + (c + 1) + " " + move[0] + " Mastery moves to " + move[1] + ", the same level and share: " + moved);
        }
        h.assertTrue(PlayerProgressionData.CURVE == 5, "A new curve needs a new CURVE number, or older saves stop moving");
        h.assertTrue(roundTrip(new PlayerProgressionData(1000)).mastery() == 1000, "Mastery saved on the new curve is never moved again");
        // An empath's copied sets move too, on their half curve: Set Level 6 on curves 3 and 4 is Set Level 6 now.
        h.assertTrue(com.jayptucker.heroesevolved.mimicry.MimicSets.fromCurve(3, 3000) == 5500
                        && com.jayptucker.heroesevolved.mimicry.MimicSets.fromCurve(4, 3600) == 5500,
                "A copied set keeps its Set Level: " + com.jayptucker.heroesevolved.mimicry.MimicSets.fromCurve(3, 3000)
                        + ", " + com.jayptucker.heroesevolved.mimicry.MimicSets.fromCurve(4, 3600));
        h.succeed();
    }

    /**
     * December 2026 ("people are leveling way too fast"): a day's everyday Mastery counts in full up to
     * progression.fullMasteryEachDay, then half; milestones never count against it, and a new day starts it over.
     */
    @GameTest(template = "rewind_empty", batch = "mastery.daily")
    public static void aDaysEverydayMasteryCountsInFullThenHalf(GameTestHelper h) {
        var p = player(h);
        var clock = MasteryService.today;
        long allowance = HeroesEvolvedConfig.COMMON.fullMasteryEachDay.get();
        int percent = HeroesEvolvedConfig.COMMON.percentPastDailyMastery.get();
        try {
            h.assertTrue(allowance == 2000 && percent == 50, "The defaults: 2,000 in full, then half");
            long[] day = {100};
            MasteryService.today = () -> day[0];
            h.assertTrue(MasteryService.fullLeftToday(p) == allowance, "A fresh day has the whole allowance");
            h.assertTrue(MasteryService.everyday(p, 1500) == 1500, "Under the limit, everything counts");
            h.assertTrue(MasteryService.everyday(p, 1000) == 500 + 250, "Crossing it: the rest counts half");
            h.assertTrue(MasteryService.fullLeftToday(p) == 0, "Tired until tomorrow");
            h.assertTrue(MasteryService.everyday(p, 1) == 0 && MasteryService.everyday(p, 1) == 1,
                    "Single points past the limit still add up, half each");
            // A save and reload keeps the day: relogging never resets it.
            p.setData(ModDataAttachments.PLAYER_PROGRESSION, roundTrip(PlayerProgressionService.getData(p)));
            h.assertTrue(MasteryService.fullLeftToday(p) == 0, "The day's count is saved with the ledger");
            long before = PlayerProgressionService.getData(p).mastery();
            MasteryService.awardWorldEvent(p, 120);
            h.assertTrue(PlayerProgressionService.getData(p).mastery() == before + 120, "Milestones always count in full");
            day[0] = 101;
            h.assertTrue(MasteryService.fullLeftToday(p) == allowance && MasteryService.everyday(p, 300) == 300, "A new day starts over");
            day[0] = 100;
            MasteryService.everyday(p, 5000);
            MasteryService.freshDay(p);
            h.assertTrue(MasteryService.fullLeftToday(p) == allowance, "An operator's fresh day gives the whole allowance back");
            h.assertTrue(MasteryService.pastDaily().equals("half"), "Chat and the Guide say it in words: " + MasteryService.pastDaily());
            h.succeed();
        } finally {
            MasteryService.today = clock;
            MasteryService.forgetPlayer(p.getUUID());
        }
    }

    @GameTest(template = "rewind_empty", batch = "mastery.ledger")
    public static void oldSavesKeepTheirLevelsAndTheNewLedgerPersists(GameTestHelper h) {
        JsonObject old = new JsonObject(); old.addProperty("mastery", 8000);
        var data = PlayerProgressionData.CODEC.parse(JsonOps.INSTANCE, old).getOrThrow();
        h.assertTrue(data.mastery() == com.jayptucker.heroesevolved.progression.PowerLevels.masteryFor(15) && data.explored().isEmpty(),
                "Old saves migrate without losing their level: 8000 on the old curve was Level 15");
        data = data.explore("overworld|1|2").encounter("overworld|1|2|zombie").practice(4).active(800, false);
        h.assertTrue(roundTrip(data).equals(data), "All anti-farm state survives a save/reload");
        var p = player(h);
        p.setData(ModDataAttachments.PLAYER_PROGRESSION, data);
        PlayerProgressionService.setPowerLevel(p, 20);
        h.assertTrue(PlayerProgressionService.getData(p).encounters().equals(data.encounters())
                && PlayerProgressionService.getData(p).practiceLeft() == 2, "Admin level changes do not reset the ledger");
        h.assertTrue(PlayerEnergyService.getMaximumEnergy(p) == 176, "Level 20 permanently increases max stamina to 176");
        PlayerProgressionService.setPowerLevel(p, 10);
        h.assertTrue(PlayerEnergyService.getMaximumEnergy(p) == 136, "Level 10 has 136 max stamina");
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "mastery.farm")
    public static void localKillRewardsEndAndCannotBeResetByRelogging(GameTestHelper h) {
        var p = player(h);
        int limit = HeroesEvolvedConfig.COMMON.mobKillMaximumRewardedKills.get();
        for (int i = 0; i < limit; i++) MasteryService.awardHostileMobKill(p, foe(h, p));
        long earned = PlayerProgressionService.getData(p).mastery();
        h.assertTrue(earned > 0, "Ordinary encounters reward Mastery");
        MasteryService.forgetPlayer(p.getUUID());
        p.setData(ModDataAttachments.PLAYER_PROGRESSION, roundTrip(PlayerProgressionService.getData(p)));
        var extra = foe(h, p);
        MasteryService.markPowerUse(p, ModAbilities.PHASING_ID);
        MasteryService.awardPowerHit(p, extra, 20);
        MasteryService.awardHostileMobKill(p, extra);
        h.assertTrue(PlayerProgressionService.getData(p).mastery() == earned, "Exhausted farm gives neither hit nor kill rewards after reload");
        var distant = foe(h, p); distant.setPos(p.position().add(512, 0, 0));
        MasteryService.awardHostileMobKill(p, distant);
        long fresh = PlayerProgressionService.getData(p).mastery();
        h.assertTrue(fresh > earned, "Exploring a new encounter region restores rewards for that mob type");
        MasteryService.awardHostileMobKill(p, distant);
        h.assertTrue(PlayerProgressionService.getData(p).mastery() == fresh, "The same death callback cannot pay twice");
        MasteryService.forgetPlayer(p.getUUID());
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "mastery.provenance")
    public static void spawnedFarmMobsGiveNothingAndBossesGiveMuchMore(GameTestHelper h) {
        var p = player(h);
        for (var kind : new MobSpawnType[]{MobSpawnType.SPAWNER, MobSpawnType.TRIAL_SPAWNER, MobSpawnType.SPAWN_EGG,
                MobSpawnType.COMMAND, MobSpawnType.MOB_SUMMONED, MobSpawnType.REINFORCEMENT}) {
            var mob = foe(h, p);
            mob.finalizeSpawn(h.getLevel(), h.getLevel().getCurrentDifficultyAt(mob.blockPosition()), kind, null);
            MasteryService.markPowerUse(p, ModAbilities.PHASING_ID);
            MasteryService.awardPowerHit(p, mob, 20);
            MasteryService.awardHostileMobKill(p, mob);
        }
        h.assertTrue(PlayerProgressionService.getData(p).mastery() == 0, "Spawners, trial spawners, eggs, commands, summons and reinforcements never pay");
        MasteryService.forgetPlayer(p.getUUID());
        MasteryService.awardHostileMobKill(p, foe(h, p));
        long ordinary = PlayerProgressionService.getData(p).mastery();
        var boss = EntityType.WITHER.create(h.getLevel()); boss.setPos(p.position());
        MasteryService.awardHostileMobKill(p, boss);
        long bossReward = PlayerProgressionService.getData(p).mastery() - ordinary;
        h.assertTrue(bossReward >= 120 && bossReward > ordinary * 10, "A real boss gives a much larger reward: " + bossReward);
        MasteryService.forgetPlayer(p.getUUID());
        h.succeed();
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 100, batch = "mastery.afk")
    public static void castingIntoAirDoesNotCountAsPlaytimeOrRefillPractice(GameTestHelper h) {
        var p = player(h);
        h.onEachTick(() -> {
            MasteryService.markPowerUse(p, ModAbilities.PHASING_ID);
            MasteryService.awardEnergySpent(p, 1000);
            MasteryService.tickActiveTime(p);
        });
        h.runAfterDelay(80, () -> {
            try {
                var data = PlayerProgressionService.getData(p);
                h.assertTrue(data.mastery() == PlayerProgressionData.PRACTICE_PER_MINUTE && data.activeTicks() == 0,
                        "Air spam can spend the initial practice allowance but earns no active playtime");
                MasteryService.forgetPlayer(p.getUUID());
                MasteryService.awardEnergySpent(p, 1000);
                h.assertTrue(PlayerProgressionService.getData(p).mastery() == data.mastery(), "Relogging does not refill practice");
                h.succeed();
            } finally { MasteryService.forgetPlayer(p.getUUID()); }
        });
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 100, batch = "mastery.afk")
    public static void aWaterLoopOrAnAutoclickerIsNotPlaytime(GameTestHelper h) {
        var p = player(h);
        Vec3 base = p.position(); long start = h.getLevel().getGameTime();
        h.onEachTick(() -> {
            long age = h.getLevel().getGameTime() - start;
            // Carried round by a current at a fixed look, and "building" at that same look every tick.
            p.setPos(base.add((age / 10) % 2 * 3, 0, 0));
            MasteryService.tickActiveTime(p);
            MasteryService.activity(p);
        });
        h.runAfterDelay(60, () -> {
            var data = PlayerProgressionService.getData(p);
            if (data.activeTicks() != 0 || !data.explored().isEmpty()) {
                MasteryService.forgetPlayer(p.getUUID());
                h.fail("Moving or clicking without ever turning is not play: " + data.activeTicks() + " ticks");
            }
            p.setYRot(45); // Back at the keyboard: they turn to the work.
        });
        h.runAfterDelay(80, () -> {
            try {
                h.assertTrue(PlayerProgressionService.getData(p).activeTicks() > 0, "Turning to work counts as play again");
                h.succeed();
            } finally { MasteryService.forgetPlayer(p.getUUID()); }
        });
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 1300, batch = "mastery.explore")
    public static void activePlayAndNewRegionsBothRewardProgress(GameTestHelper h) {
        var p = player(h);
        Vec3 base = p.position(); long start = h.getLevel().getGameTime();
        MasteryService.awardEnergySpent(p, 1000); // Empty the six-point practice allowance.
        h.onEachTick(() -> {
            long age = h.getLevel().getGameTime() - start;
            p.setPos(base.add((age / 10) % 2 * 2, 0, 0));
            p.setYRot((age / 10) % 2 * 30); // A player at the keyboard turns as they walk.
            MasteryService.tickActiveTime(p);
        });
        h.runAfterDelay(1210, () -> {
            try {
                var data = PlayerProgressionService.getData(p);
                h.assertTrue(data.activeTicks() >= 1200 && data.practiceLeft() == 6, "One active minute refills practice");
                long expected = 6 + MasteryService.EXPLORATION_MASTERY + HeroesEvolvedConfig.COMMON.activeMasteryAmount.get();
                h.assertTrue(data.mastery() == expected && data.explored().size() == 1, "Active time and first exploration are separate rewards");
                p.setPos(base.add(256, 0, 0)); p.setYRot(p.getYRot() + 45); MasteryService.tickActiveTime(p);
                h.assertTrue(PlayerProgressionService.getData(p).mastery() == expected && PlayerProgressionService.getData(p).explored().size() == 1,
                        "A new region pays nothing after only one active minute (Trello #245: no farming by flying in a line)");
                int minute = HeroesEvolvedConfig.COMMON.activeMasteryIntervalTicks.get();
                h.assertTrue(MasteryService.EXPLORE_EVERY_MINUTES == 3 && !MasteryService.exploring(0, minute * 2L, minute)
                        && MasteryService.exploring(minute * 2L, minute, minute) && !MasteryService.exploring(minute * 3L, minute, minute),
                        "Exploration pays again once every three active minutes");
                // Three active minutes in: the allowance is back, and the new region pays.
                p.setData(ModDataAttachments.PLAYER_PROGRESSION, PlayerProgressionService.getData(p).active(minute * 2L, false, true));
                p.setPos(base.add(258, 0, 0)); p.setYRot(p.getYRot() + 45); MasteryService.tickActiveTime(p);
                h.assertTrue(PlayerProgressionService.getData(p).mastery() == expected + MasteryService.EXPLORATION_MASTERY,
                        "A new region earns another exploration reward after three active minutes");
                p.setPos(base); p.setYRot(p.getYRot() + 45); MasteryService.tickActiveTime(p);
                h.assertTrue(PlayerProgressionService.getData(p).explored().size() == 2, "Revisiting an old region never pays twice");
                h.succeed();
            } finally { MasteryService.forgetPlayer(p.getUUID()); }
        });
    }
}

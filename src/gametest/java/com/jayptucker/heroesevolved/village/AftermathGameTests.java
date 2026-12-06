package com.jayptucker.heroesevolved.village;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.gifted.GiftedRaids;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.radio.EmergencyBand;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BellAttachType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * How every village trouble ends (December 2026, Trello card 208): one rule for the village's thanks
 * ({@link VillageThanks}), a distress flare that ends in the outcome's colour ({@code EmergencyBand.settle}), and raids
 * remembered like any other trouble ({@code GiftedRaids.remember}). Each test stands its own bell in its own batch, since
 * a settled call is found within a village's radius.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class AftermathGameTests {
    private static BlockPos at(GameTestHelper h, int x, int z) { return h.absolutePos(new BlockPos(x, 2, z)); }

    private static BlockPos bell(GameTestHelper h) {
        BlockPos bell = at(h, 6, 6);
        h.getLevel().setBlockAndUpdate(bell, Blocks.BELL.defaultBlockState().setValue(BellBlock.ATTACHMENT, BellAttachType.FLOOR));
        return bell;
    }

    /** A player with an awakened power (Mastery is only paid to one), standing at {@code at}. */
    private static ServerPlayer player(GameTestHelper h, BlockPos at, String name) {
        ServerPlayer p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), name));
        p.setPos(Vec3.atBottomCenterOf(at));
        p.setGameMode(GameType.SURVIVAL);
        ResourceLocation power = ModAbilities.PYROKINESIS_ID;
        p.setData(ModDataAttachments.PLAYER_ABILITIES, com.jayptucker.heroesevolved.ability.data.PlayerAbilityData.empty()
                .assignDormant(power).unlock(power));
        h.getLevel().addNewPlayer(p);
        return p;
    }

    private static long mastery(ServerPlayer p) { return PlayerProgressionService.getData(p).mastery(); }

    private static int minutes(ServerPlayer p) {
        MobEffectInstance e = p.getEffect(MobEffects.HERO_OF_THE_VILLAGE);
        return e == null ? 0 : Math.round(e.getDuration() / 1200F);
    }

    private static int level(ServerPlayer p) {
        MobEffectInstance e = p.getEffect(MobEffects.HERO_OF_THE_VILLAGE);
        return e == null ? -1 : e.getAmplifier();
    }

    private static void cleanup(GameTestHelper h, BlockPos bell, Entity... entities) {
        for (Entity e : entities) {
            if (e instanceof ServerPlayer p) p.serverLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED);
            else if (e != null) e.discard();
        }
        if (bell != null) VillageMemory.forget(h.getLevel(), bell);
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 20, batch = "aftermath.rule")
    public static void everyTroubleIsThankedByOneRule(GameTestHelper h) {
        h.assertTrue(VillageThanks.share(VillageMemory.Outcome.SAVED, true) == 1F, "Saved, and someone ended it: a full share");
        h.assertTrue(VillageThanks.share(VillageMemory.Outcome.SAVED, false) == .5F, "Saved on its own: half");
        h.assertTrue(VillageThanks.share(VillageMemory.Outcome.HIT, true) == .5F, "Hit, but someone ended it: half");
        h.assertTrue(VillageThanks.share(VillageMemory.Outcome.HIT, false) == .25F, "Hit, nobody ended it: a quarter");
        h.assertTrue(VillageThanks.share(VillageMemory.Outcome.FALLEN, true) == 0 && VillageThanks.share(VillageMemory.Outcome.FALLEN, false) == 0,
                "Fallen: nothing");
        h.assertTrue(GiftedRaids.outcome(true, 3, 3) == VillageMemory.Outcome.SAVED && GiftedRaids.outcome(true, 1, 3) == VillageMemory.Outcome.SAVED,
                "A raid won saved its village");
        h.assertTrue(GiftedRaids.outcome(false, 2, 3) == VillageMemory.Outcome.HIT, "A raid lost hit it");
        h.assertTrue(GiftedRaids.outcome(false, 0, 3) == VillageMemory.Outcome.FALLEN && GiftedRaids.outcome(true, 0, 3) == VillageMemory.Outcome.FALLEN,
                "With nobody left it fell, won or not");
        h.succeed();
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 20, batch = "aftermath.saved")
    public static void whoEndedItIsThankedMostAndEveryoneThereShares(GameTestHelper h) {
        BlockPos bell = bell(h);
        ServerPlayer hero = player(h, at(h, 4, 6), "Hollis"), friend = player(h, at(h, 8, 6), "Wren");
        try {
            long a = mastery(hero), b = mastery(friend);
            VillageMemory.record(h.getLevel(), bell, "a meltdown", VillageMemory.Outcome.SAVED, hero, List.of(hero, friend), 3, 3);
            h.assertTrue(mastery(hero) - a == VillageThanks.HERO_MASTERY, "Whoever ended it earns the most Mastery: " + (mastery(hero) - a));
            h.assertTrue(mastery(friend) - b == VillageThanks.PRESENT_MASTERY, "Everyone there a share: " + (mastery(friend) - b));
            h.assertTrue(minutes(hero) == VillageThanks.FULL_MINUTES && level(hero) == 1, "Hero of the Village II for them: " + minutes(hero) + " " + level(hero));
            h.assertTrue(minutes(friend) == VillageThanks.FULL_MINUTES && level(friend) == 0, "and I for the rest");
            h.succeed();
        } finally { cleanup(h, bell, hero, friend); }
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 20, batch = "aftermath.hit")
    public static void aVillageThatWasHitThanksHalfAndAFallenOneNothing(GameTestHelper h) {
        BlockPos bell = bell(h);
        ServerPlayer hero = player(h, at(h, 4, 6), "Hollis"), friend = player(h, at(h, 8, 6), "Wren");
        try {
            long a = mastery(hero), b = mastery(friend);
            VillageMemory.record(h.getLevel(), bell, "the wildfire", VillageMemory.Outcome.HIT, hero, List.of(hero, friend), 2, 4);
            h.assertTrue(mastery(hero) - a == VillageThanks.HERO_MASTERY / 2 && mastery(friend) - b == VillageThanks.PRESENT_MASTERY / 2,
                    "Hit: half of everything: " + (mastery(hero) - a) + ", " + (mastery(friend) - b));
            h.assertTrue(minutes(hero) == VillageThanks.HALF_MINUTES && level(hero) == 0, "and a shorter Hero of the Village, level I");
            hero.removeEffect(MobEffects.HERO_OF_THE_VILLAGE);
            a = mastery(hero);
            VillageMemory.record(h.getLevel(), bell, "a renegade", VillageMemory.Outcome.FALLEN, null, List.of(hero), 0, 4);
            h.assertTrue(mastery(hero) == a && minutes(hero) == 0, "A village that fell thanks nobody");
            h.succeed();
        } finally { cleanup(h, bell, hero, friend); }
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 20, batch = "aftermath.paid")
    public static void aTroubleThatPaidMasteryItsOwnWayIsNotPaidTwice(GameTestHelper h) {
        BlockPos bell = bell(h);
        ServerPlayer hero = player(h, at(h, 4, 6), "Hollis");
        try {
            long a = mastery(hero);
            VillageMemory.record(h.getLevel(), bell, "a great meteor", VillageMemory.Outcome.SAVED, hero, List.of(hero), 3, 3, true);
            h.assertTrue(mastery(hero) == a, "A great meteor paid by each striker's share already: no more Mastery");
            h.assertTrue(minutes(hero) == VillageThanks.FULL_MINUTES, "but the village's thanks all the same");
            h.succeed();
        } finally { cleanup(h, bell, hero); }
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 20, batch = "aftermath.live")
    public static void aCallSaysHowItEndedWhileItIsStillCalling(GameTestHelper h) {
        BlockPos bell = bell(h);
        EmergencyBand.Call call = EmergencyBand.call(h.getLevel(), at(h, 3, 3), EmergencyBand.Trouble.MELTDOWN, Component.literal("test"), 600);
        try {
            h.assertTrue(call.outcome() == 0, "A live call has no outcome yet");
            VillageMemory.record(h.getLevel(), bell, "a meltdown", VillageMemory.Outcome.SAVED, null, List.of(), 3, 3);
            h.assertTrue(call.outcome() == VillageMemory.Outcome.SAVED.ordinal() + 1, "Remembered, its call knows how it went: " + call.outcome());
            EmergencyBand.end(call);
            h.assertTrue(!EmergencyBand.live(call), "and it ends with its all-clear");
            h.succeed();
        } finally { EmergencyBand.end(call); cleanup(h, bell); }
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 20 + EmergencyBand.SETTLE_TICKS * 2, batch = "aftermath.settle")
    public static void aCallThatEndsFirstWaitsBrieflyToHearHowItWent(GameTestHelper h) {
        BlockPos bell = bell(h);
        EmergencyBand.Call early = EmergencyBand.call(h.getLevel(), at(h, 3, 3), EmergencyBand.Trouble.RENEGADE, Component.literal("test"), 600);
        EmergencyBand.end(early);
        VillageMemory.record(h.getLevel(), bell, "a renegade", VillageMemory.Outcome.FALLEN, null, List.of(), 0, 2);
        h.assertTrue(early.outcome() == VillageMemory.Outcome.FALLEN.ordinal() + 1,
                "Ended just before its village remembered: it still learns how (" + early.outcome() + ")");
        EmergencyBand.Call late = EmergencyBand.call(h.getLevel(), at(h, 3, 3), EmergencyBand.Trouble.RENEGADE, Component.literal("test"), 600);
        EmergencyBand.end(late);
        h.runAfterDelay(EmergencyBand.SETTLE_TICKS + 5, () -> {
            try {
                VillageMemory.record(h.getLevel(), bell, "a renegade", VillageMemory.Outcome.SAVED, null, List.of(), 2, 2);
                h.assertTrue(late.outcome() == 0, "Long after it ended, its flare has gone quietly: " + late.outcome());
                h.succeed();
            } finally { cleanup(h, bell); }
        });
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 20, batch = "aftermath.raid")
    public static void aRaidIsRememberedAndWhoeverKilledMostEndedIt(GameTestHelper h) {
        BlockPos bell = bell(h);
        ServerPlayer most = player(h, at(h, 4, 6), "Hollis"), some = player(h, at(h, 8, 6), "Wren");
        EmergencyBand.Call call = EmergencyBand.call(h.getLevel(), bell, EmergencyBand.Trouble.RAID, Component.literal("test"), 600);
        try {
            long a = mastery(most), b = mastery(some);
            GiftedRaids.remember(h.getLevel(), bell, bell, true, 3, 4, Map.of(most.getUUID(), 5, some.getUUID(), 2), true);
            var v = VillageMemory.of(h.getLevel(), bell);
            var last = v.history().get(v.history().size() - 1);
            h.assertTrue("a raid".equals(last.what()) && last.outcome() == VillageMemory.Outcome.SAVED && most.getUUID().equals(last.heroId())
                    && last.alive() == 3 && last.total() == 4, "The village remembers the raid, won by whoever killed most: " + last);
            h.assertTrue(mastery(most) - a == VillageThanks.HERO_MASTERY && mastery(some) - b == VillageThanks.PRESENT_MASTERY,
                    "and thanks them by the one rule");
            h.assertTrue(call.outcome() == VillageMemory.Outcome.SAVED.ordinal() + 1, "Its call ends all clear");
            h.succeed();
        } finally { EmergencyBand.end(call); cleanup(h, bell, most, some); }
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 20, batch = "aftermath.raidfarm")
    public static void aRaidFarmIsRememberedOnceADay(GameTestHelper h) {
        BlockPos bell = bell(h);
        h.assertTrue(GiftedRaids.fresh(h.getLevel(), bell), "The day's first raid is remembered");
        h.assertTrue(!GiftedRaids.fresh(h.getLevel(), bell), "The next, minutes later, only says how it ended");
        h.assertTrue(GiftedRaids.fresh(h.getLevel(), bell.offset(200, 0, 0)), "Another village keeps its own count");
        h.assertTrue(GiftedRaids.REMEMBER_EVERY == 24000, "A day");
        h.succeed();
    }
}

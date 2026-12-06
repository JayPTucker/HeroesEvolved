package com.jayptucker.heroesevolved.travel;

import com.jayptucker.heroesevolved.company.CompanyAgentEntity;
import com.jayptucker.heroesevolved.company.CompanyAttention;
import com.jayptucker.heroesevolved.company.Pursuit;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.village.VillageMemory;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

/**
 * The fugitive: met on the road they ask what to do; hidden and lied for, the agents search and go; handed over, the
 * Company pays; standing to fight, their gift wakes; brought safe, they settle as the village's guardian.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class FugitiveGameTests {
    private static BlockPos at(GameTestHelper h, int x, int z) { return h.absolutePos(new BlockPos(x, 2, z)); }

    /** Their village: far enough down the road that they are met (and pursued) before they get there. */
    private static BlockPos bell(GameTestHelper h) { return at(h, 6, 6).offset(0, 0, 90); }

    private static ServerPlayer player(GameTestHelper h, Vec3 at, String name) {
        ServerPlayer p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), name));
        p.setPos(at);
        p.setGameMode(GameType.SURVIVAL);
        p.setData(ModDataAttachments.PLAYER_ABILITIES, com.jayptucker.heroesevolved.ability.data.PlayerAbilityData.empty());
        h.getLevel().addNewPlayer(p);
        return p;
    }

    private static Fugitive start(GameTestHelper h, BlockPos bell) {
        Party party = Travellers.start(h.getLevel(), Party.Kind.FUGITIVE, Vec3.atBottomCenterOf(at(h, 1, 1)), bell);
        if (!(party instanceof Fugitive f) || f.runner() == null) throw new AssertionError("A fugitive on the road: " + party);
        return f;
    }

    private static void cleanup(GameTestHelper h, Fugitive f, BlockPos bell, ServerPlayer p) {
        if (f != null && f.pursuit() != null && !f.pursuit().over()) f.pursuit().cancel();
        if (f != null && f.stage() != Party.Stage.OVER) f.gone();
        if (p != null) {
            CompanyAttention.forget(p);
            p.serverLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED);
        }
        if (f != null && f.runner() != null && !f.runner().isRemoved()) f.runner().discard();
        // Caught, they joined the taken (saved data every test shares): only this test's runner is forgotten.
        if (f != null)
            for (var t : com.jayptucker.heroesevolved.company.Taken.all(h.getLevel()))
                if (t.name().contains(f.name())) com.jayptucker.heroesevolved.company.Taken.forget(h.getLevel(), t.id());
        VillageMemory.forget(h.getLevel(), bell);
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 140, batch = "travel.fugitive.afar")
    public static void metFromFurtherThanTalkReachesTheyRunUpToYouToAsk(GameTestHelper h) {
        BlockPos bell = bell(h);
        Fugitive f = start(h, bell);
        // Across the room: within earshot of the road, further than a conversation holds.
        ServerPlayer p = player(h, Vec3.atBottomCenterOf(at(h, 10, 10)), "Odile");
        h.runAfterDelay(30, () -> {
            try {
                h.assertTrue(f.met() == p, "Seen from across the room, they're met");
                h.assertTrue(f.choice() == Fugitive.Choice.NONE, "and haven't given up on you: " + f.choice());
            } catch (RuntimeException | AssertionError e) { cleanup(h, f, bell, p); throw e; }
        });
        h.runAfterDelay(32, () -> h.succeedWhen(() -> {
            var talk = Dialogue.of(p);
            h.assertTrue(talk != null && Dialogue.with(f.runner()) == talk, "They ask you, and the box stays up");
            h.assertTrue(f.runner().distanceTo(p) <= Fugitive.ASK + 1, "face to face: " + f.runner().distanceTo(p));
            cleanup(h, f, bell, p);
        }));
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 360, batch = "travel.fugitive.hide")
    public static void hiddenAndLiedForTheAgentsSearchAndGo(GameTestHelper h) {
        BlockPos bell = bell(h);
        Fugitive f = start(h, bell);
        ServerPlayer p = player(h, Vec3.atBottomCenterOf(at(h, 2, 2)), "Ines");
        h.runAfterDelay(25, () -> {
            try {
                h.assertTrue(f.met() == p, "Come near, they stop and ask what to do");
                f.decide(Fugitive.Choice.HIDE);
                Dialogue.finish(p);
                h.assertTrue(f.runner().getTags().contains(Pursuit.HIDING) && f.runner().hasEffect(MobEffects.INVISIBILITY),
                        "Hidden down in the grass");
                f.pursueNow();
            } catch (RuntimeException | AssertionError e) { cleanup(h, f, bell, p); throw e; }
        });
        h.runAfterDelay(28, () -> {
            try {
                h.assertTrue(f.pursuit() != null && !f.pursuit().over(), "The agents come up the road");
                f.answer(true);
                h.assertTrue(CompanyAttention.of(p) >= Fugitive.LIED, "Lying to them is a mark in the file: " + CompanyAttention.of(p));
            } catch (RuntimeException | AssertionError e) { cleanup(h, f, bell, p); throw e; }
        });
        h.runAfterDelay(28 + Fugitive.SEARCH + 25, () -> {
            try {
                h.assertTrue(f.pursuit().over(), "They search, find nothing, and go");
                h.assertTrue(!f.runner().getTags().contains(Pursuit.HIDING) && f.choice() == Fugitive.Choice.RUN && f.runner().isAlive(),
                        "and they come out and go on");
                h.succeed();
            } finally { cleanup(h, f, bell, p); }
        });
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 120, batch = "travel.fugitive.handover")
    public static void handedOverTheCompanyPaysAndLeavesYouAlone(GameTestHelper h) {
        BlockPos bell = bell(h);
        Fugitive f = start(h, bell);
        ServerPlayer p = player(h, Vec3.atBottomCenterOf(at(h, 2, 2)), "Wren");
        CompanyAttention.set(p, 20);
        h.runAfterDelay(25, () -> {
            try {
                h.assertTrue(f.met() == p, "Met");
                f.decide(Fugitive.Choice.RUN);
                Dialogue.finish(p);
                f.pursueNow();
            } catch (RuntimeException | AssertionError e) { cleanup(h, f, bell, p); throw e; }
        });
        h.runAfterDelay(28, () -> {
            try {
                h.assertTrue(f.pursuit() != null, "The agents come");
                f.answer(false);
                h.assertTrue(f.handedOver(), "Handed over");
                h.assertTrue(Math.abs(CompanyAttention.of(p) - (20 - Fugitive.HANDED_OVER)) < 0.01, "The Company thinks better of them: " + CompanyAttention.of(p));
                h.assertTrue(p.getInventory().countItem(Items.EMERALD) == Fugitive.ENVELOPE, "and an envelope of emeralds");
            } catch (RuntimeException | AssertionError e) { cleanup(h, f, bell, p); throw e; }
        });
        for (int t = 32; t <= 72; t += 8)
            h.runAfterDelay(t, () -> {
                try {
                    for (CompanyAgentEntity a : f.pursuit().agents())
                        h.assertTrue(a.getTarget() != p, "Never turns on whoever helped them");
                } catch (RuntimeException | AssertionError e) { cleanup(h, f, bell, p); throw e; }
            });
        h.runAfterDelay(76, () -> { h.succeed(); cleanup(h, f, bell, p); });
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 60, batch = "travel.fugitive.fight")
    public static void standingToFightTheirGiftWakes(GameTestHelper h) {
        BlockPos bell = bell(h);
        Fugitive f = start(h, bell);
        ServerPlayer p = player(h, Vec3.atBottomCenterOf(at(h, 2, 2)), "Hollis");
        h.runAfterDelay(25, () -> {
            try {
                h.assertTrue(f.met() == p, "Met");
                h.assertTrue(!GiftedMobs.isGifted(f.runner()), "Their gift asleep until now");
                f.decide(Fugitive.Choice.FIGHT);
                Dialogue.finish(p);
                h.assertTrue(GiftedMobs.isGood(f.runner()) && f.runner().getTags().contains(Pursuit.RESISTS), "It wakes, and they stand with them");
                h.assertTrue(GiftedMobs.of(f.runner()).gift().rarity().ordinal() >= com.jayptucker.heroesevolved.gifted.Rarity.RARE.ordinal(),
                        "Rare or better");
                h.succeed();
            } finally { cleanup(h, f, bell, p); }
        });
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 60, batch = "travel.fugitive.safe")
    public static void broughtSafeTheySettleAsTheVillagesGuardian(GameTestHelper h) {
        BlockPos bell = bell(h);
        Fugitive f = start(h, bell);
        ServerPlayer p = player(h, Vec3.atBottomCenterOf(at(h, 2, 2)), "Vesna");
        h.runAfterDelay(25, () -> {
            try {
                f.decide(Fugitive.Choice.RUN);
                Dialogue.finish(p);
                f.hurry(1000);
            } catch (RuntimeException | AssertionError e) { cleanup(h, f, bell, p); throw e; }
        });
        h.runAfterDelay(30, () -> {
            try {
                h.assertTrue(f.settled(), "They reach the village: " + f.stage());
                h.assertTrue(GiftedMobs.isGood(f.runner()) && bell.equals(GiftedMobs.of(f.runner()).gift().home()), "and guard it");
                h.assertTrue(!f.runner().getTags().contains(Travellers.TAG), "no longer on the road");
                h.succeed();
            } finally { cleanup(h, f, bell, p); }
        });
    }
}

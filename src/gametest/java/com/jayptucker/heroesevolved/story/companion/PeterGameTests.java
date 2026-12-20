package com.jayptucker.heroesevolved.story.companion;

import com.jayptucker.heroesevolved.admin.AdminEvents;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.gifted.GuardianDown;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

/**
 * Peter at home (story/companion): one per world; he follows whoever asked last, waits, goes home; strangers get a hello
 * and only his savers give orders; a bed shown to him is home; a killing blow puts him down and he gets up and goes home;
 * players can't hurt him; he carries Empathic Mimicry as a good gift; the console's row works.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class PeterGameTests {
    private static FakePlayer player(GameTestHelper h, String name, BlockPos at) {
        FakePlayer p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), name));
        p.moveTo(h.absolutePos(at).getBottomCenter(), 180, 0);
        p.setOnGround(true);
        p.setGameMode(GameType.SURVIVAL);
        p.setData(ModDataAttachments.PLAYER_ABILITIES, com.jayptucker.heroesevolved.ability.data.PlayerAbilityData.empty());
        h.getLevel().addNewPlayer(p);
        return p;
    }

    private static void cleanUp(MinecraftServer server, ServerPlayer... players) {
        PeterHome.reset(server);
        for (ServerPlayer p : players) {
            Dialogue.Talk talk = Dialogue.of(p);
            if (talk != null) Dialogue.end(talk);
            if (!p.isRemoved()) p.serverLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED);
        }
    }

    private static void guarded(MinecraftServer server, ServerPlayer[] players, Runnable body) {
        try {
            body.run();
        } catch (RuntimeException | AssertionError e) {
            cleanUp(server, players);
            throw e;
        }
    }

    @GameTest(template = "rewind_empty", batch = "peter.follow", timeoutTicks = 400)
    public static void heFollowsWhoeverAskedWaitsAndGoesHome(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        FakePlayer a = player(h, "pe-ana", new BlockPos(2, 2, 2)), b = player(h, "pe-ben", new BlockPos(3, 2, 2));
        ServerPlayer[] all = {a, b};
        CompanionEntity[] peter = new CompanionEntity[1];
        h.runAtTickTime(398, () -> cleanUp(server, all));
        guarded(server, all, () -> {
            PeterHome.reset(server);
            h.assertTrue(PeterHome.summon(a).startsWith("Peter is here"), "The console brings him");
            CompanionEntity first = PeterHome.find(server);
            h.assertTrue(PeterHome.summon(a).startsWith("Peter is here"), "And again");
            peter[0] = PeterHome.find(server);
            h.assertTrue(first != peter[0] && first.isRemoved(), "There is one Peter per world: the old one goes");
            h.assertTrue(h.getLevel().getEntitiesOfClass(CompanionEntity.class, new AABB(a.blockPosition()).inflate(32)).size() == 1, "Only one");
            h.assertTrue(GiftedMobs.isGood(peter[0]) && com.jayptucker.heroesevolved.gifted.Gift.read(peter[0]) != null
                            && com.jayptucker.heroesevolved.gifted.Gift.read(peter[0]).power().equals(com.jayptucker.heroesevolved.ability.registry.ModAbilities.MIMICRY_ID),
                    "He carries Empathic Mimicry as a good gift: " + com.jayptucker.heroesevolved.gifted.Gift.read(peter[0]) + ", good " + GiftedMobs.isGood(peter[0]));
            h.assertTrue(peter[0].getName().getString().equals("Peter Petrelli"), "Named for himself");
            h.assertTrue(a.getUUID().equals(peter[0].leader()), "Following Ana");
            a.moveTo(h.absolutePos(new BlockPos(10, 2, 10)).getBottomCenter());
        });
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(peter[0].distanceTo(a) <= CompanionEntity.CLOSE + 1, "Waiting for him to catch up: " + peter[0].distanceTo(a)))
                .thenExecute(() -> guarded(server, all, () -> {
                    peter[0].follow(b);
                    h.assertTrue(b.getUUID().equals(peter[0].leader()), "Whoever asked last leads him");
                    peter[0].waitHere();
                    h.assertTrue(peter[0].order() == CompanionEntity.Order.WAIT && peter[0].leader() == null, "Wait here");
                }))
                .thenIdle(20)
                .thenExecute(() -> guarded(server, all, () -> {
                    h.assertTrue(peter[0].distanceTo(a) <= CompanionEntity.CLOSE + 2, "He waits where he was told");
                    BlockPos home = peter[0].home();
                    peter[0].moveTo(h.absolutePos(new BlockPos(2, 2, 10)).getBottomCenter());
                    peter[0].goHome();
                    h.assertTrue(peter[0].order() == CompanionEntity.Order.HOME && home != null, "Go home: to where he landed");
                }))
                .thenWaitUntil(() -> h.assertTrue(peter[0].distanceToSqr(Vec3.atBottomCenterOf(peter[0].home())) <= 9, "Waiting for him to walk home"))
                .thenExecute(() -> {
                    h.assertTrue(PeterHome.status(server).contains("at home"), "The console says so: " + PeterHome.status(server));
                    cleanUp(server, all);
                })
                .thenSucceed();
    }

    @GameTest(template = "rewind_empty", batch = "peter.talk")
    public static void strangersGetAHelloAndHisSaversGiveOrdersAndABed(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        FakePlayer a = player(h, "pt-ana", new BlockPos(2, 2, 2)), stranger = player(h, "pt-sam", new BlockPos(4, 2, 2));
        ServerPlayer[] all = {a, stranger};
        guarded(server, all, () -> {
            PeterHome.reset(server);
            PeterHome.summon(a);
            CompanionEntity peter = PeterHome.find(server);
            h.assertTrue(peter.answers(a) && !peter.answers(stranger), "Ana saved him; Sam didn't");
            peter.interact(stranger, InteractionHand.MAIN_HAND);
            Dialogue.Talk hello = Dialogue.of(stranger);
            h.assertTrue(hello != null && hello.line().startsWith("Hey. I'm Peter.") && !hello.asking(), "A stranger gets a hello");
            Dialogue.finish(stranger);
            h.assertTrue(Dialogue.of(stranger) == null && !hello.asking(), "...and nothing to ask or order");

            // A bed beside Ana, to give him.
            BlockPos foot = h.absolutePos(new BlockPos(2, 2, 4)), head = foot.relative(Direction.SOUTH);
            h.getLevel().setBlock(foot, Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.SOUTH).setValue(BedBlock.PART, BedPart.FOOT), 3);
            h.getLevel().setBlock(head, Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.SOUTH).setValue(BedBlock.PART, BedPart.HEAD), 3);

            peter.interact(a, InteractionHand.MAIN_HAND);
            Dialogue.Talk talk = Dialogue.of(a);
            h.assertTrue(talk != null && talk.asking(), "His saver gets the full talk: " + (talk == null ? "none" : talk.line()));
            h.assertTrue(Dialogue.choose(a, 3) && talk.line().startsWith("She matters"), "Tell me about Claire: " + talk.line());
            h.assertTrue(Dialogue.choose(a, 0), "Where would she go?");
            boolean bones = false;
            for (int guard = 0; guard < 6 && !talk.asking(); guard++) { if (talk.line().contains("room made of bones")) bones = true; Dialogue.advance(a); }
            h.assertTrue(bones, "He tells of the drawing");
            h.assertTrue(Dialogue.choose(a, 0) && talk.line().startsWith("There was a second page"), "How do we get there? " + talk.line());
            Dialogue.advance(a);
            Dialogue.advance(a);
            h.assertTrue(talk.asking() && talk.line().equals("Anything else?"), "Back to the questions: " + talk.line());
            // By its words, not its place: the menu grows ("How do you fight?" came before it, December 20, 2026).
            h.assertTrue(Dialogue.choose(a, Dialogue.replies(talk).indexOf("I need you to do something.")) && talk.asking(),
                    "I need you to do something.");
            h.assertTrue(Dialogue.choose(a, 3) && talk.line().startsWith("Mine?"), "This bed is yours: " + talk.line());
            h.assertTrue(head.equals(peter.bed()) && head.equals(peter.home()), "The bed is his, and home");
            Dialogue.end(talk);

            peter.interact(a, InteractionHand.MAIN_HAND);
            talk = Dialogue.of(a);
            Dialogue.choose(a, Dialogue.replies(talk).indexOf("I need you to do something."));
            h.assertTrue(Dialogue.choose(a, 1) && talk.line().equals("I'll be here."), "Wait here, by the box");
            Dialogue.advance(a);
            h.assertTrue(peter.order() == CompanionEntity.Order.WAIT, "He waits");
        });
        cleanUp(server, all);
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "peter.harm", timeoutTicks = 200)
    public static void aKillingBlowPutsHimDownAndPlayersCantHurtHim(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        FakePlayer a = player(h, "ph-ana", new BlockPos(2, 2, 2));
        ServerPlayer[] all = {a};
        guarded(server, all, () -> {
            PeterHome.reset(server);
            PeterHome.summon(a);
            CompanionEntity peter = PeterHome.find(server);
            float hp = peter.getHealth();
            h.assertTrue(!peter.hurt(peter.damageSources().playerAttack(a), 10) && peter.getHealth() == hp, "A player can't hurt him");
            peter.hurt(peter.damageSources().generic(), 10_000);
            h.assertTrue(peter.isAlive() && GuardianDown.down(peter), "A killing blow puts him down instead (he has Claire's ability)");
            peter.interact(a, InteractionHand.MAIN_HAND);
            Dialogue.Talk talk = Dialogue.of(a);
            h.assertTrue(talk != null && !talk.asking(), "Down, he can't talk");
            Dialogue.end(talk);
            h.assertTrue(GuardianDown.revive(peter) && peter.order() == CompanionEntity.Order.HOME, "Up again, he goes home to mend");
            h.assertTrue(AdminEvents.describe(server, a).stream().anyMatch(e -> e.id().equals("peter")
                    && e.starts().equals(List.of("Bring Peter here", "Reset Peter", "Remember: taken", "Remember: left"))), "The console has his row");
            h.assertTrue(AdminEvents.cancel(server, null, "peter").equals("Peter is sent home."), "Cancel sends him home");
            h.assertTrue(AdminEvents.start(server, a, "peter", 1).startsWith("Peter is reset") && PeterHome.find(server) == null
                    && PeterData.get(server).fate() == PeterData.Fate.NONE, "Reset takes him away");
        });
        cleanUp(server, all);
        h.succeed();
    }
}

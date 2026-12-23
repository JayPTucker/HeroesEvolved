package com.jayptucker.heroesevolved.story.companion;

import com.jayptucker.heroesevolved.admin.AdminEvents;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.gifted.GuardianDown;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.time.wayback.WayBackData;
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

    /**
     * Beating Sylar on the way back always saves him (the user, December 23, 2026). With nobody left to land beside he
     * waits for the first of them who is settled in the world; a world that won without him (a vote could once leave him on
     * the street) gets him too, beside the Space-Time owner; and one the owner has already left through the hole has him go
     * with them.
     */
    @GameTest(template = "rewind_empty", batch = "peter.owed")
    public static void heLandsBesideTheFirstOfThemBackAndAnOldWorldIsOwedHim(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        FakePlayer a = player(h, "pe-owner", new BlockPos(2, 2, 2)), b = player(h, "pe-friend", new BlockPos(6, 2, 6));
        ServerPlayer[] all = {a, b};
        guarded(server, all, () -> {
            PeterHome.reset(server);
            com.jayptucker.heroesevolved.story.claire.ClaireStory.reset(server);
            WayBackData way = WayBackData.get(server);
            way.reset();
            way.win();
            // Everyone logged out as the trip ended.
            h.assertTrue(PeterHome.arrive(server, null, List.of(a.getUUID(), b.getUUID())) == null && PeterData.taken(server), "Taken, with nobody to land beside");
            h.assertTrue(PeterHome.status(server).startsWith("Taken home: lands beside"), "The console says he is on his way: " + PeterHome.status(server));
            var saved = PeterData.load(PeterData.get(server).save(new net.minecraft.nbt.CompoundTag(), server.registryAccess()), server.registryAccess());
            h.assertTrue(saved.arriving() == PeterData.Arriving.HOME && saved.savers().size() == 2, "Which survives saving");
            a.tickCount = b.tickCount = 0;
            h.assertTrue(PeterHome.land(server, List.of(a, b)) == null, "Not beside someone still loading in");
            b.tickCount = PeterHome.SETTLED;
            CompanionEntity c = PeterHome.land(server, List.of(a, b));
            h.assertTrue(c != null && c.distanceTo(b) < 4 && b.getUUID().equals(c.leader()), "Beside the first of them settled in: " + c);
            h.assertTrue(PeterData.get(server).arriving() == PeterData.Arriving.NO, "Landed");
            // An old save that left him on the street.
            var tag = new net.minecraft.nbt.CompoundTag();
            tag.putString("fate", "LEFT");
            var old = PeterData.load(tag, server.registryAccess());
            h.assertTrue(old.fate() == PeterData.Fate.NONE && !old.checkedOld(), "Left on the street reads as not taken yet, and to be looked at");
            PeterHome.reset(server);
            PeterHome.owed(server);
            h.assertTrue(PeterData.taken(server) && PeterData.get(server).arriving() == PeterData.Arriving.LATE, "A world that won without him is owed him");
            a.tickCount = PeterHome.SETTLED;
            h.assertTrue(PeterHome.land(server, List.of(a)) == null, "Not beside a stranger to it all");
            com.jayptucker.heroesevolved.journal.Objectives.complete(a, com.jayptucker.heroesevolved.journal.Objectives.WAY_BACK);
            c = PeterHome.land(server, List.of(a));
            h.assertTrue(c != null && c.distanceTo(a) < 4 && c.savers().contains(a.getUUID()), "Beside one who beat Sylar there: " + c);
            PeterHome.owed(server);
            h.assertTrue(PeterHome.find(server) == c, "Owed once: a Peter at home stays as he is");
            // The console undoes the way back while he is on his way.
            PeterHome.reset(server);
            PeterHome.owed(server);
            way.reset();
            h.assertTrue(PeterData.taken(server), "On his way");
        });
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(!PeterData.taken(server), "Waiting for the undone way back to be noticed"))
                .thenExecute(() -> cleanUp(server, all))
                .thenSucceed();
    }

    /**
     * A hole the update opened in a world whose End was won long before has no last scene to take them in: whichever of the
     * two a player saved goes in after them. (At Sylar's death it has had them both already.)
     */
    @GameTest(template = "rewind_empty", batch = "peter.after")
    public static void whoTheySavedGoesIntoTheHoleAfterThem(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        FakePlayer a = player(h, "pe-hole", new BlockPos(2, 2, 2)), b = player(h, "pe-other", new BlockPos(5, 2, 5));
        ServerPlayer[] all = {a, b};
        try {
            PeterHome.reset(server);
            com.jayptucker.heroesevolved.story.claire.ClaireStory.reset(server);
            PeterHome.summon(a);
            com.jayptucker.heroesevolved.story.claire.ClaireStory.freeNow(a);
            CompanionEntity peter = PeterHome.find(server), claire = com.jayptucker.heroesevolved.story.claire.ClaireHome.find(server);
            h.assertTrue(peter != null && claire != null, "Both are home");
            CompanionTravel.goAfter(b);
            h.assertTrue(PeterHome.find(server) == peter && !PeterData.get(server).crossed(), "Somebody else falls in: they stay with who saved them");
            CompanionTravel.goAfter(a);
            h.assertTrue(peter.isRemoved() && claire.isRemoved(), "Who saved them falls in, and both go after them");
            h.assertTrue(PeterData.get(server).crossed() && com.jayptucker.heroesevolved.story.claire.ClaireData.get(server).crossed(), "Across, both of them");
        } finally {
            com.jayptucker.heroesevolved.story.claire.ClaireStory.reset(server);
            cleanUp(server, all);
        }
        h.succeed();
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

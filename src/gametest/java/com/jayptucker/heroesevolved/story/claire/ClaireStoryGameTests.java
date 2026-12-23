package com.jayptucker.heroesevolved.story.claire;

import com.jayptucker.heroesevolved.admin.AdminEvents;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.journal.Objectives;
import com.jayptucker.heroesevolved.story.StoryLead;
import com.jayptucker.heroesevolved.story.companion.CompanionEntity;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.time.wayback.WayBackData;
import com.jayptucker.heroesevolved.wither.WitherArena;
import com.jayptucker.heroesevolved.wither.WitherData;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Claire's story (story/claire): a won trip schedules her call a minute on; it comes in beats to everyone and breaks a
 * breach open a short walk from the Space-Time owner (or, with a Wither fight already open, she is in that one); the bunker's
 * receiver and the Journal keep it; freed, she lands beside her leader, talks, and lives at home; the End waits for her;
 * the console's row works; an old world gets its call once.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class ClaireStoryGameTests {
    /** A fake player that remembers what chat told them. */
    private static final class Listener extends FakePlayer {
        final List<String> heard = new ArrayList<>();
        Listener(GameTestHelper h, String name) { super(h.getLevel(), new GameProfile(UUID.randomUUID(), name)); }
        @Override public void sendSystemMessage(Component message) { heard.add(message.getString()); }
        @Override public void sendSystemMessage(Component message, boolean overlay) { heard.add(message.getString()); }
        boolean heard(String part) { return heard.stream().anyMatch(line -> line.contains(part)); }
    }

    private static Listener player(GameTestHelper h, String name, BlockPos at) {
        Listener p = new Listener(h, name);
        p.moveTo(h.absolutePos(at).getBottomCenter(), 0, 0);
        p.setOnGround(true);
        p.setGameMode(GameType.SURVIVAL);
        p.setData(ModDataAttachments.PLAYER_ABILITIES, com.jayptucker.heroesevolved.ability.data.PlayerAbilityData.empty());
        h.getLevel().addNewPlayer(p);
        return p;
    }

    /** Leaves the world as the test found it: no Claire, no breach, the way back as it was. */
    private static void cleanUp(MinecraftServer server, boolean wasWon, ServerPlayer... players) {
        ClaireStory.reset(server);
        WitherArena.reset(server, false);
        server.overworld().getDataStorage().set("heroesevolved_wither", new WitherData());
        if (!wasWon) WayBackData.get(server).reset();
        for (ServerPlayer p : players) {
            Dialogue.Talk talk = Dialogue.of(p);
            if (talk != null) Dialogue.end(talk);
            if (!p.isRemoved()) p.serverLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED);
        }
    }

    @GameTest(template = "rewind_empty", batch = "claire.call", timeoutTicks = 700)
    public static void aWonTripCallsHerAndHerSignalBreaksABreachOpen(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        boolean wasWon = WayBackData.get(server).won();
        Listener owner = player(h, "cl-owner", new BlockPos(3, 2, 3));
        h.runAtTickTime(698, () -> cleanUp(server, wasWon, owner));
        ClaireStory.reset(server);
        WitherArena.reset(server, false);
        server.overworld().getDataStorage().set("heroesevolved_wither", new WitherData());
        WayBackData.get(server).win();
        ClaireStory.schedule(server, owner, List.of(owner));
        ClaireData data = ClaireData.get(server);
        long now = server.overworld().getGameTime();
        h.assertTrue(data.stage() == ClaireData.Stage.CALLING && Math.abs(data.callAt() - (now + ClaireStory.CALL_DELAY)) <= 1,
                "A won trip: her call is due a minute on");
        h.assertTrue(owner.getUUID().equals(data.anchor()), "Beside the Space-Time owner");
        ClaireStory.schedule(server, owner, List.of(owner));
        h.assertTrue(Math.abs(data.callAt() - (now + ClaireStory.CALL_DELAY)) <= 1, "Only once");
        h.assertTrue(StoryLead.next(owner).contains("radio"), "The Journal says to keep a radio close: " + StoryLead.next(owner));
        data.moveCall(now);
        Vec3[] crack = {null};
        h.startSequence()
                // No character speaks in chat (story/dialogue/Speech): her words come in the box, a voice with no face.
                .thenWaitUntil(() -> {
                    var talk = com.jayptucker.heroesevolved.story.dialogue.Dialogue.of(owner);
                    h.assertTrue(talk != null && talk.name().getString().contains("Claire") && talk.passing(),
                            "Waiting for her to say who she is, in the dialogue box");
                })
                .thenWaitUntil(() -> h.assertTrue(SignalCrack.spot() != null, "Waiting for the crack to show itself"))
                .thenExecute(() -> {
                    crack[0] = SignalCrack.spot().ground();
                    h.assertTrue(!data.caged() && !WitherArena.busy(server), "Her line about the cut: a crack, and no way in yet");
                    h.assertTrue(owner.heard("a crack of light in the air"), "Chat says which way to look: " + owner.heard);
                })
                .thenWaitUntil(() -> h.assertTrue(data.caged(), "Waiting for the call to end"))
                .thenExecute(() -> {
                    h.assertTrue(owner.heard("Under the static"), "Its first beat: every radio crackles");
                    h.assertTrue(!owner.heard("Bennet"), "Her words never went to chat: " + owner.heard);
                    BlockPos breach = data.breach();
                    h.assertTrue(breach != null && breach.equals(BlockPos.containing(crack[0])), "The breach is where the crack was: " + breach + " vs " + crack[0]);
                    h.assertTrue(Vec3.atBottomCenterOf(breach).subtract(owner.position()).horizontalDistance() <= SignalGeometry.FAR + 1.5,
                            "Within a short walk of the owner: " + breach + " vs " + owner.position());
                    h.assertTrue(WitherArena.busy(server) && WitherArena.ready() && WitherData.get(server).signal(), "And the way in is open, with no skulls");
                    h.assertTrue(owner.heard(breach.getX() + " " + breach.getY() + " " + breach.getZ()), "Chat says where");
                    h.assertTrue(data.heard(owner.getUUID()), "The world knows they heard it");
                    h.assertTrue(StoryLead.next(owner).contains("Claire is caged") && StoryLead.next(owner).contains(String.valueOf(breach.getX())),
                            "The Journal's lead points at her breach: " + StoryLead.next(owner));
                    owner.heard.clear();
                    com.jayptucker.heroesevolved.story.dialogue.Dialogue.end(com.jayptucker.heroesevolved.story.dialogue.Dialogue.of(owner));
                    h.assertTrue(ClaireStory.replay(owner) && owner.heard("recording"), "The bunker's receiver kept the call");
                    var played = com.jayptucker.heroesevolved.story.dialogue.Dialogue.of(owner);
                    h.assertTrue(played != null && played.passing() && com.jayptucker.heroesevolved.story.dialogue.Speech.waiting(owner) >= 1,
                            "...and plays it back in the box, her first line up and the rest waiting their turn");
                    cleanUp(server, wasWon, owner);
                })
                .thenSucceed();
    }

    @GameTest(template = "rewind_empty", batch = "claire.open", timeoutTicks = 700)
    public static void withAWitherFightAlreadyOpenSheIsInThatOne(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        boolean wasWon = WayBackData.get(server).won();
        Listener owner = player(h, "cl-open", new BlockPos(3, 2, 3));
        h.runAtTickTime(698, () -> cleanUp(server, wasWon, owner));
        ClaireStory.reset(server);
        Vec3 gate = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(8, 2, 8)));
        WitherData.get(server).source(new WitherData.Home(h.getLevel().dimension(), gate, 0, 0));
        WitherArena.tick(server);
        h.assertTrue(ClaireStory.callNow(owner).startsWith("Claire's call is on the air"), "The console calls now");
        ClaireData data = ClaireData.get(server);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(data.caged(), "Waiting for the call to end"))
                .thenExecute(() -> {
                    h.assertTrue(data.breach() != null && data.breach().equals(BlockPos.containing(gate)), "No second breach: she is in the open one");
                    h.assertTrue(WitherData.get(server).source.at().distanceTo(gate) < .01 && !WitherData.get(server).signal(), "The open breach is untouched");
                    h.assertTrue(owner.heard("already stands open") && !owner.heard("a crack of light in the air"), "Chat says she is in it, and no crack showed itself: " + owner.heard);
                    cleanUp(server, wasWon, owner);
                })
                .thenSucceed();
    }

    /**
     * Where her breach may open, on a floor of its own high over the test: far enough to look for, all round, only where the
     * owner can walk to and never on a friend; and with nowhere to walk to, in the room with them.
     */
    @GameTest(template = "rewind_empty", batch = "claire.where", timeoutTicks = 100)
    public static void herBreachOpensAShortWalkOff(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos mid = h.absolutePos(new BlockPos(4, 90, 4));
        int r = 34;
        for (int x = mid.getX() - r - 1 >> 4; x <= mid.getX() + r + 1 >> 4; x++) for (int z = mid.getZ() - r - 1 >> 4; z <= mid.getZ() + r + 1 >> 4; z++) level.getChunk(x, z);
        var stone = net.minecraft.world.level.block.Blocks.STONE.defaultBlockState();
        var air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
        for (BlockPos at : BlockPos.betweenClosed(mid.offset(-r, -1, -r), mid.offset(r, -1, r))) level.setBlock(at, stone, 2);
        Listener owner = player(h, "cl-where", new BlockPos(4, 90, 4)), friend = player(h, "cl-near", new BlockPos(24, 90, 4));
        try {
            var random = net.minecraft.util.RandomSource.create(11);
            java.util.Set<Integer> ways = new java.util.HashSet<>();
            for (int i = 0; i < 40; i++) {
                Vec3 at = SignalCrack.find(level, owner, random);
                h.assertTrue(at != null, "There is room for it");
                Vec3 off = at.subtract(owner.position());
                h.assertTrue(off.horizontalDistance() >= SignalGeometry.NEAR && off.horizontalDistance() <= SignalGeometry.FAR && Math.abs(off.y) < .01, "A short walk off, on the floor: " + off);
                h.assertTrue(at.distanceTo(friend.position()) >= SignalGeometry.CLEAR - 1, "Never on a friend: " + at);
                ways.add((int) Math.floor((Math.atan2(off.z, off.x) + Math.PI) / (Math.PI / 2)) % 4);
            }
            h.assertTrue(ways.size() == 4, "On every side in the end: " + ways);
            // Walled in, three blocks each way: nowhere to walk to, and it opens on their side of the wall.
            for (BlockPos at : BlockPos.betweenClosed(mid.offset(-4, 0, -4), mid.offset(4, 4, 4)))
                if (Math.abs(at.getX() - mid.getX()) == 4 || Math.abs(at.getZ() - mid.getZ()) == 4 || at.getY() == mid.getY() + 4) level.setBlock(at.immutable(), stone, 2);
            h.assertTrue(SignalCrack.find(level, owner, random) == null, "Nowhere to walk to");
            for (float yaw : new float[] {0, 45, 90, 200}) {
                owner.setYRot(yaw);
                owner.setYHeadRot(yaw);
                Vec3 off = SignalCrack.inFront(level, owner).subtract(owner.position());
                h.assertTrue(Math.abs(off.x) < 3.5 && Math.abs(off.z) < 3.5, "In the room with them, facing " + yaw + ": " + off);
            }
        } finally {
            for (BlockPos at : BlockPos.betweenClosed(mid.offset(-r, -1, -r), mid.offset(r, 4, r))) if (!level.getBlockState(at).isAir()) level.setBlock(at.immutable(), air, 2);
            for (ServerPlayer p : List.of(owner, friend)) level.removePlayerImmediately(p, Entity.RemovalReason.DISCARDED);
        }
        // What is saved: which kind of way in it is, and which way it faces.
        var access = level.registryAccess();
        WitherData way = new WitherData();
        way.signal(new WitherData.Home(level.dimension(), Vec3.atBottomCenterOf(mid), 70, 0));
        WitherData again = WitherData.load(way.save(new CompoundTag(), access), access);
        h.assertTrue(again.signal() && again.gate().distanceTo(SignalGeometry.middle(Vec3.atBottomCenterOf(mid))) < .01, "Her breach is still hers after a restart");
        way.source(new WitherData.Home(level.dimension(), Vec3.atBottomCenterOf(mid), 0, 0));
        h.assertTrue(!way.signal(), "A built Wither's isn't");
        h.succeed();
    }

    /**
     * Her breach shut without her (her call ended while a fight won before it was still closing) opens again where it was;
     * shut from the console, it stays shut and she is reached by building a Wither.
     */
    @GameTest(template = "rewind_empty", batch = "claire.breach", timeoutTicks = 300)
    public static void herBreachOpensAgainUntilSheIsFree(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        boolean wasWon = WayBackData.get(server).won();
        h.runAtTickTime(298, () -> cleanUp(server, wasWon));
        cleanUp(server, wasWon);
        ClaireData data = ClaireData.get(server);
        BlockPos at = h.absolutePos(new BlockPos(4, 2, 4));
        data.caged(h.getLevel().dimension(), at, 70);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(WitherArena.busy(server), "Waiting for her breach to open again"))
                .thenExecute(() -> {
                    h.assertTrue(WitherArena.ready() && BlockPos.containing(WitherData.get(server).source.at()).equals(at),
                            "Where it was, and ready: " + WitherData.get(server).source.at());
                    h.assertTrue(WitherData.get(server).signal() && WitherData.get(server).source.yaw() == 70, "Still hers, facing the way it did");
                    h.assertTrue(AdminEvents.cancel(server, null, "wither") != null && data.caged() && data.breach() == null,
                            "The console shuts it: she is still caged, with no breach");
                })
                .thenIdle(45)
                .thenExecute(() -> {
                    h.assertTrue(!WitherArena.busy(server), "And it stays shut");
                    cleanUp(server, wasWon);
                })
                .thenSucceed();
    }

    @GameTest(template = "rewind_empty", batch = "claire.home", timeoutTicks = 200)
    public static void freedSheComesHomeTalksAndOpensTheEnd(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        boolean wasWon = WayBackData.get(server).won();
        Listener a = player(h, "cl-ana", new BlockPos(2, 2, 2)), stranger = player(h, "cl-sam", new BlockPos(5, 2, 2));
        try {
            ClaireStory.reset(server);
            WayBackData.get(server).win();
            h.assertTrue(ClaireStory.cageNow(server).startsWith("Claire is caged"), "The console cages her");
            h.assertTrue(!com.jayptucker.heroesevolved.endgame.EndBattle.storyReady(server)
                    && "story_claire".equals(com.jayptucker.heroesevolved.endgame.EndBattle.storyKey(server)), "The End waits for her");
            h.assertTrue(AdminEvents.describe(server, a).stream().anyMatch(e -> e.id().equals("claire") && e.active()), "The console's row shows her caged");
            h.assertTrue(AdminEvents.start(server, a, "claire", 2).startsWith("Claire is free"), "The console frees her beside Ana");
            ClaireData data = ClaireData.get(server);
            h.assertTrue(data.freed() && Objectives.progress(a).done().contains(Objectives.CLAIRE), "Freed, and the Journal marks it");
            h.assertTrue(com.jayptucker.heroesevolved.endgame.EndBattle.storyReady(server), "The End is open to the story");
            h.assertTrue(StoryLead.next(a).contains("End"), "The Journal's lead turns to the End: " + StoryLead.next(a));
            CompanionEntity c = ClaireHome.find(server);
            h.assertTrue(c != null && c.role() == CompanionEntity.Role.CLAIRE && c.distanceTo(a) < 5, "She lands beside Ana");
            h.assertTrue(c.getName().getString().equals("Claire Bennet"), "Named for herself");
            c.interact(stranger, InteractionHand.MAIN_HAND);
            Dialogue.Talk hello = Dialogue.of(stranger);
            h.assertTrue(hello != null, "A stranger gets a word");
            Dialogue.end(hello);
            c.interact(a, InteractionHand.MAIN_HAND);
            h.assertTrue(Dialogue.of(a) != null, "Her saver gets her talk");
            Dialogue.end(Dialogue.of(a));
            a.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(com.jayptucker.heroesevolved.registry.ModItems.EMPTY_SYRINGE.get()));
            h.assertTrue(com.jayptucker.heroesevolved.formula.GiftedBlood.claire(c) && !com.jayptucker.heroesevolved.formula.GiftedBlood.regenerative(c),
                    "No needles: her blood isn't for drawing");
            h.assertTrue(AdminEvents.cancel(server, null, "claire").contains("home"), "The console sends her home");
            h.assertTrue(ClaireStory.status(server).toLowerCase().contains("free"), "The console says she's free: " + ClaireStory.status(server));
            h.assertTrue(ClaireStory.reset(server) != null && ClaireHome.find(server) == null && ClaireData.get(server).stage() == ClaireData.Stage.NONE,
                    "Reset: as if Sylar never took her");
        } finally {
            cleanUp(server, wasWon, a, stranger);
        }
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "claire.data")
    public static void theWorldRemembersHerAndAnOldWorldIsOwedItsCall(GameTestHelper h) {
        var data = new ClaireData();
        h.assertTrue(!data.checkedOld(), "A new world hasn't been looked at");
        data.checkOld(true);
        h.assertTrue(data.checkedOld() && data.owed(), "A world whose trip was won before her story existed is owed her call");
        UUID by = UUID.randomUUID(), saver = UUID.randomUUID();
        data.schedule(100, by, "Hiro");
        h.assertTrue(!data.owed() && data.stage() == ClaireData.Stage.CALLING && data.callAt() == 100, "Scheduled, nothing is owed");
        data.caged(net.minecraft.world.level.Level.OVERWORLD, new BlockPos(10, 64, -5));
        data.refresh(saver);
        var copy = ClaireData.load(data.save(new CompoundTag(), h.getLevel().registryAccess()), h.getLevel().registryAccess());
        h.assertTrue(copy.caged() && new BlockPos(10, 64, -5).equals(copy.breach()) && by.equals(copy.anchor()), "Caged, her breach and her caller survive saving");
        h.assertTrue(!copy.refresh(saver), "So do the fresh lives already given");
        copy.freed(List.of(saver), saver);
        var again = ClaireData.load(copy.save(new CompoundTag(), h.getLevel().registryAccess()), h.getLevel().registryAccess());
        h.assertTrue(again.freed() && again.savers().contains(saver) && again.arriving() && saver.equals(again.leader()), "Freed, and on her way home");
        again.reset();
        h.assertTrue(again.stage() == ClaireData.Stage.NONE && again.checkedOld() && !again.owed(), "A reset never owes a call again");
        h.succeed();
    }
}

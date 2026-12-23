package com.jayptucker.heroesevolved.company;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.dampener.Nullifier;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.harness.LoadedGround;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.village.Days;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Field;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * A knock at the door ({@link Canvass}): who gets one and when, the knock at the front door and the conversation, a
 * name given, Claire and Sylar, a search that takes only Company property, a threat with a Nullifier drawn, a door
 * nobody answers, a power used in front of them, and agents killed dropping their Nullifiers and the log. Each test is
 * in its own batch, in a small hut with its front door on the east wall.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class CanvassGameTests {
    private static BlockPos at(GameTestHelper h, int x, int y, int z) { return h.absolutePos(new BlockPos(x, y, z)); }

    private static BlockPos at(GameTestHelper h, int x, int z) { return at(h, x, 2, z); }

    private static Vec3 spot(GameTestHelper h, int x, int z) { return Vec3.atBottomCenterOf(at(h, x, z)); }

    /** A plank hut from 1 to 5 across, roofed, its door on the east wall at (5, 3): its bed spot, (3, 3). */
    private static BlockPos hut(GameTestHelper h) {
        var level = h.getLevel();
        for (int x = 1; x <= 5; x++)
            for (int z = 1; z <= 5; z++) {
                level.setBlockAndUpdate(at(h, x, 4, z), Blocks.OAK_PLANKS.defaultBlockState());
                boolean wall = x == 1 || x == 5 || z == 1 || z == 5;
                if (!wall || x == 5 && z == 3) continue;
                for (int y = 2; y <= 3; y++) level.setBlockAndUpdate(at(h, x, y, z), Blocks.OAK_PLANKS.defaultBlockState());
            }
        BlockState door = Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.EAST);
        level.setBlock(at(h, 5, 2, 3), door.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER), 2 | 16);
        level.setBlock(at(h, 5, 3, 3), door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), 2 | 16);
        return at(h, 3, 3);
    }

    private static ServerPlayer player(GameTestHelper h, Vec3 at, String name, ResourceLocation power, BlockPos home) {
        ServerPlayer p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), name)) {
            @Override public boolean isInvulnerableTo(DamageSource damage) { return false; }
        };
        try {
            Field grace = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
            grace.setAccessible(true);
            grace.setInt(p, 0);
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        p.setPos(at);
        p.setGameMode(GameType.SURVIVAL);
        var data = com.jayptucker.heroesevolved.ability.data.PlayerAbilityData.empty();
        if (power != null) data = data.assignDormant(power).unlock(power);
        p.setData(ModDataAttachments.PLAYER_ABILITIES, data);
        if (home != null) p.setRespawnPosition(Level.OVERWORLD, home, 0, true, false);
        h.getLevel().addNewPlayer(p);
        return p;
    }

    private static void cleanup(GameTestHelper h, ServerPlayer... players) {
        CompanyOps.callOffAll();
        for (ServerPlayer p : players) {
            if (p == null) continue;
            CompanyRecords.forget(h.getLevel(), p.getName().getString());
            CompanyAttention.forget(p);
            p.serverLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED);
        }
    }

    private static boolean near(float a, float b) { return Math.abs(a - b) < 0.01F; }

    /** Starts a visit to {@code p} at {@code home}, its agents coming from just outside the hut. */
    private static Canvass visit(GameTestHelper h, ServerPlayer p, BlockPos home) {
        Canvass op = Canvass.start(h.getLevel(), p, home, spot(h, 9, 3));
        if (op == null) throw new AssertionError("The Company comes to the door");
        return op;
    }

    // ------------------------------------------------------------------
    // Who, and when
    // ------------------------------------------------------------------

    @GameTest(template = "rewind_empty", timeoutTicks = 40, batch = "company.canvass.who")
    public static void theNoticedTheirNeighboursAndTheNamedGetAKnockNobodyElse(GameTestHelper h) {
        BlockPos home = at(h, 3, 3);
        ServerPlayer watched = player(h, spot(h, 3, 3), "Audra", ModAbilities.PYROKINESIS_ID, home);
        ServerPlayer neighbour = player(h, spot(h, 8, 8), "Bram", null, home.offset(60, 0, 0));
        ServerPlayer far = player(h, spot(h, 9, 9), "Cosima", null, home.offset(0, 0, 5000));
        try {
            h.assertTrue(!Canvass.eligible(watched) && !Canvass.eligible(neighbour), "Nobody has a file yet");
            CompanyAttention.raise(watched, 30, home, "test");
            h.assertTrue(Canvass.eligible(watched), "Noticed: they knock");
            h.assertTrue(Canvass.eligible(neighbour), "Living 60 blocks from where the Company saw someone: a neighbour, power or not");
            h.assertTrue(!Canvass.eligible(far), "Far off: no reason to");
            CompanyAttention.file(far).namedBy = "Audra";
            h.assertTrue(Canvass.eligible(far), "Named at a door: they knock");
            CompanyAttention.file(far).namedBy = null;
            CompanyAttention.set(watched, CompanyAttention.HUNTED);
            h.assertTrue(!Canvass.eligible(watched), "Hunted: they don't knock any more, they come at night");
            h.succeed();
        } finally { cleanup(h, watched, neighbour, far); }
    }

    @GameTest(template = "rewind_empty", skyAccess = true, timeoutTicks = 40, batch = "company.canvass.when")
    public static void theFirstKnockIsPlannedThenComesByDayWhileTheyAreHome(GameTestHelper h) {
        BlockPos home = hut(h);
        ServerPlayer p = player(h, spot(h, 3, 3), "Dorian", null, home);
        try {
            CompanyAttention.raise(p, 30, home, "test");
            long clock = Days.clock(h.getLevel());
            h.assertTrue(CompanyOps.consider(p, 6000) == null, "Not straight away");
            long due = CompanyAttention.file(p).knockDue();
            h.assertTrue(due >= clock + Canvass.FIRST_MIN && due <= clock + Canvass.FIRST_MAX, "Planned for later: " + (due - clock));
            CompanyAttention.file(p).knockDue = clock;
            h.assertTrue(CompanyOps.consider(p, 18_000) == null, "Never after dark");
            h.assertTrue(CompanyOps.consider(p, 500) == null, "Never at dawn");
            p.setRespawnPosition(Level.OVERWORLD, home.offset(0, 0, 200), 0, true, false);
            h.assertTrue(CompanyOps.consider(p, 6000) == null, "Not while they are away from home");
            p.setRespawnPosition(Level.OVERWORLD, home, 0, true, false);
            h.assertTrue(CompanyOps.consider(p, 6000) instanceof Canvass c && c.door() != null, "By day, at home: a knock at the door");
            h.assertTrue(CompanyOps.kind(p) == CompanyOps.Kind.CANVASS, "It's under way");
            h.succeed();
        } finally { cleanup(h, p); }
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 40, batch = "company.canvass.hearsay")
    public static void wordsAtADoorNeverMakeAnyoneWatched(GameTestHelper h) {
        ServerPlayer p = player(h, spot(h, 3, 3), "Esme", null, null);
        try {
            CompanyAttention.raise(p, 45, null, "test");
            CompanyAttention.hearsay(p, CompanyAttention.TIP, "test");
            h.assertTrue(near(CompanyAttention.of(p), CompanyAttention.HEARSAY_CAP), "Never past Noticed on hearsay: " + CompanyAttention.of(p));
            h.assertTrue(CompanyAttention.band(p) == CompanyAttention.Band.NOTICED, "Still only Noticed");
            h.succeed();
        } finally { cleanup(h, p); }
    }

    // ------------------------------------------------------------------
    // At the door
    // ------------------------------------------------------------------

    /** Trello #277: never talked to through a wall, and they walk up from open ground, never out of a roofed place. */
    @GameTest(template = "rewind_empty", skyAccess = true, timeoutTicks = 100, batch = "company.canvass.walls")
    public static void theyNeverTalkThroughAWallAndComeFromOpenGround(GameTestHelper h) {
        BlockPos home = hut(h);
        // Inside, against the east wall beside the shut door: a block of planks from where the agent stands to knock.
        ServerPlayer p = player(h, spot(h, 4, 2), "Wren", null, home);
        Canvass op = visit(h, p, home);
        try {
            CompanyAgentEntity lead = op.lead();
            lead.setNoAi(true);
            lead.teleportTo(spot(h, 6, 2).x, spot(h, 6, 2).y, spot(h, 6, 2).z);
            h.assertFalse(CompanyOps.faceToFace(lead, p, Canvass.TALK), "Two blocks apart with a wall between them: no talk");
            p.setPos(spot(h, 7, 3));
            h.assertTrue(CompanyOps.faceToFace(lead, p, Canvass.TALK), "Out in the open beside him: face to face");
            // A roof over the way the door faces: they don't start under it.
            for (int x = 8; x <= 12; x++) for (int z = 0; z <= 6; z++)
                h.getLevel().setBlockAndUpdate(at(h, x, 5, z), Blocks.OAK_PLANKS.defaultBlockState());
            LoadedGround.lit(h, at(h, 8, 5, 0), at(h, 12, 5, 0), at(h, 8, 5, 6), at(h, 12, 5, 6));
            Vec3 from = CompanyOps.approach(h.getLevel(), Vec3.atBottomCenterOf(at(h, 6, 3)), 0, 5, 4);
            h.assertTrue(from != null && h.getLevel().canSeeSky(BlockPos.containing(from)),
                    "They walk up from under the open sky, got " + from);
            h.succeed();
        } finally { cleanup(h, p); }
    }

    @GameTest(template = "rewind_empty", skyAccess = true, timeoutTicks = 600, batch = "company.canvass.knock")
    public static void theyKnockAtTheFrontDoorAndAnsweringIsAConversation(GameTestHelper h) {
        BlockPos home = hut(h);
        ServerPlayer p = player(h, spot(h, 3, 3), "Fenn", null, home);
        Canvass op = visit(h, p, home);
        CompanyAgentEntity lead = op.lead(), partner = op.partner();
        h.assertTrue(at(h, 5, 3).equals(op.door()), "The front door, with sky outside and a roof in: " + op.door());
        h.assertTrue(Nullifier.is(lead.holstered()) && Nullifier.is(partner.holstered()), "A Nullifier on each hip");
        h.assertTrue(lead.getMainHandItem().is(Items.WRITABLE_BOOK), "The one who talks has his notebook out");
        h.assertTrue(CompanyOps.kind(p) == CompanyOps.Kind.CANVASS, "It's under way");
        AtomicBoolean knocked = new AtomicBoolean();
        h.onEachTick(() -> {
            if (op.stage() == Canvass.Stage.KNOCKING && op.knocks > 0 && !knocked.get()) {
                knocked.set(true);
                // They open the door and step out to them.
                p.setPos(spot(h, 7, 3).add(0, 0, 0));
            }
        });
        h.succeedWhen(() -> {
            h.assertTrue(knocked.get(), "They knock first: " + op.stage());
            h.assertTrue(op.stage() == Canvass.Stage.TALKING, "Answered, it's a conversation: " + op.stage());
            var talk = Dialogue.of(p);
            h.assertTrue(talk != null && Dialogue.with(lead) == talk, "In the dialogue box, with the agent");
            op.decide(Canvass.Answer.DENIED, null, null);
            h.assertTrue(op.stage() == Canvass.Stage.LEAVING, "Saw nothing, and nothing on file: they thank them and go");
            h.assertTrue(CompanyRecords.doors(h.getLevel()).stream().anyMatch(d -> d.name().equals("Fenn") && d.answer().contains("Saw nothing")),
                    "Written down");
            cleanup(h, p);
        });
    }

    @GameTest(template = "rewind_empty", skyAccess = true, timeoutTicks = 400, batch = "company.canvass.named")
    public static void aNameGivenOpensTheirFileAndBringsTheCompanyToThem(GameTestHelper h) {
        BlockPos home = hut(h);
        ServerPlayer p = player(h, spot(h, 3, 3), "Gideon", null, home);
        ServerPlayer q = player(h, spot(h, 10, 10), "Hester", ModAbilities.PYROKINESIS_ID, home.offset(0, 0, 4000));
        try {
            CompanyAttention.raise(p, 30, null, "test");
            Canvass op = visit(h, p, home);
            op.decide(Canvass.Answer.NAMED, q, null);
            CompanyAttention.File named = CompanyAttention.file(q);
            h.assertTrue(near(CompanyAttention.of(q), CompanyAttention.TIP), "Their file opens: " + CompanyAttention.of(q));
            h.assertTrue("Gideon".equals(named.namedBy()), "The Company knows who named them");
            h.assertTrue(named.knockDue() >= 0 && named.knockDue() <= Days.clock(h.getLevel()), "They are visited next");
            h.assertTrue(Canvass.eligible(q), "Named, they get a knock wherever they live");
            h.assertTrue(near(CompanyAttention.of(p), 30 - CompanyAttention.NAMED_CREDIT), "Cooperating lightens your own file: " + CompanyAttention.of(p));
            h.assertTrue(op.stage() == Canvass.Stage.LEAVING, "No search for someone who talks: " + op.stage());
            h.assertTrue(CompanyRecords.tips(h.getLevel()).stream().anyMatch(t -> t.by().equals("Gideon") && t.named().equals("Hester")),
                    "Who gave whom is in their records");
            h.succeed();
        } finally { cleanup(h, p, q); }
    }

    @GameTest(template = "rewind_empty", skyAccess = true, timeoutTicks = 600, batch = "company.canvass.wasted")
    public static void aNameThatLeadsNowhereComesBackToWhoeverGaveIt(GameTestHelper h) {
        BlockPos home = hut(h);
        ServerPlayer p = player(h, spot(h, 3, 3), "Ivo", null, home);
        ServerPlayer q = player(h, spot(h, 10, 10), "Juno", null, home.offset(0, 0, 4000));
        Canvass op = visit(h, p, home);
        op.decide(Canvass.Answer.NAMED, q, null);
        h.succeedWhen(() -> {
            h.assertTrue(op.over(), "They leave: " + op.stage());
            CompanyAttention.File f = CompanyAttention.file(p);
            long clock = Days.clock(h.getLevel());
            h.assertTrue(f.wastedTip(), "Someone with no power: a wasted tip");
            h.assertTrue(f.knockDue() > clock && f.knockDue() <= clock + Days.DAY, "They come back tomorrow: " + (f.knockDue() - clock));
            Canvass again = Canvass.start(h.getLevel(), p, home, spot(h, 9, 3));
            h.assertTrue(again != null && again.suspicious(), "And this time they have a reason to search");
            cleanup(h, p, q);
        });
    }

    @GameTest(template = "rewind_empty", skyAccess = true, timeoutTicks = 400, batch = "company.canvass.story")
    public static void claireOrSylarChangesNothing(GameTestHelper h) {
        BlockPos home = hut(h);
        ServerPlayer p = player(h, spot(h, 3, 3), "Kit", null, home);
        try {
            CompanyAttention.raise(p, 30, null, "test");
            Canvass op = visit(h, p, home);
            op.decide(Canvass.Answer.STORY_NAME, null, Canvass.SYLAR);
            h.assertTrue(op.answer() == Canvass.Answer.STORY_NAME && Canvass.SYLAR.equals(op.named()), "They gave Sylar");
            h.assertTrue(near(CompanyAttention.of(p), 30), "No credit, no mark: " + CompanyAttention.of(p));
            h.assertTrue(op.stage() == Canvass.Stage.LEAVING, "And no search, even on file: " + op.stage());
            h.succeed();
        } finally { cleanup(h, p); }
    }

    @GameTest(template = "rewind_empty", skyAccess = true, timeoutTicks = 1200, batch = "company.canvass.search")
    public static void silenceFromSomeoneOnFileBringsASearchThatTakesOnlyCompanyProperty(GameTestHelper h) {
        BlockPos home = hut(h);
        BlockPos chestAt = at(h, 2, 4);
        h.getLevel().setBlockAndUpdate(chestAt, Blocks.CHEST.defaultBlockState());
        ChestBlockEntity chest = (ChestBlockEntity) h.getLevel().getBlockEntity(chestAt);
        chest.setItem(0, new ItemStack(ModItems.HELIXITE_SHARD.get(), 5));
        chest.setItem(1, new ItemStack(Items.BREAD, 3));
        ItemStack file = new ItemStack(Items.WRITTEN_BOOK);
        file.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough("Company File: Lio"), "Agent Price", 0,
                List.of(Filterable.passThrough(Component.literal("SUBJECT: Lio"))), true));
        chest.setItem(2, file);
        ServerPlayer p = player(h, spot(h, 3, 3), "Lio", ModAbilities.PYROKINESIS_ID, home);
        CompanyAttention.raise(p, 30, null, "test");
        Canvass op = visit(h, p, home);
        h.assertTrue(op.suspicious(), "On file: they have a reason");
        op.decide(Canvass.Answer.SILENT, null, null);
        h.assertTrue(op.stage() == Canvass.Stage.SEARCHING, "Saying nothing to them: a search, " + op.stage());
        h.assertTrue(h.getLevel().getBlockState(at(h, 5, 3)).getValue(DoorBlock.OPEN), "They open the door themselves");
        h.succeedWhen(() -> {
            h.assertTrue(op.stage() == Canvass.Stage.LEAVING || op.over(), "Still searching: " + op.stage() + ", " + op.describe());
            h.assertTrue(chest.getItem(1).is(Items.BREAD) && chest.getItem(1).getCount() == 3, "The bread stays");
            h.assertTrue(chest.getItem(0).isEmpty() && chest.getItem(2).isEmpty(), "The Helixite and the Company's file are gone");
            h.assertTrue(op.took().stream().anyMatch(s -> s.is(ModItems.HELIXITE_SHARD.get()) && s.getCount() == 5), "They took the shards: " + op.took());
            h.assertTrue(near(CompanyAttention.of(p), 30 + CompanyAttention.FOUND), "Company property in their house: " + CompanyAttention.of(p));
            cleanup(h, p);
        });
    }

    @GameTest(template = "rewind_empty", skyAccess = true, timeoutTicks = 600, batch = "company.canvass.threat")
    public static void silenceWithNothingOnFileBringsANullifierDrawnAndAWarning(GameTestHelper h) {
        BlockPos home = hut(h);
        ServerPlayer p = player(h, spot(h, 7, 3), "Mabry", null, home);
        Canvass op = visit(h, p, home);
        h.assertTrue(!op.suspicious(), "Nothing on file");
        op.decide(Canvass.Answer.SILENT, null, null);
        h.assertTrue(op.stage() == Canvass.Stage.THREAT, "A threat: " + op.stage());
        h.assertTrue(near(CompanyAttention.of(p), CompanyAttention.THREAT), "A mark for it: " + CompanyAttention.of(p));
        AtomicBoolean drawn = new AtomicBoolean();
        h.onEachTick(() -> {
            if (op.stage() == Canvass.Stage.THREAT && op.lead().aiming() && Nullifier.is(op.lead().getMainHandItem())) drawn.set(true);
        });
        h.succeedWhen(() -> {
            h.assertTrue(drawn.get(), "He held his Nullifier on them");
            h.assertTrue(op.over(), "Then they go: " + op.stage());
            long clock = Days.clock(h.getLevel()), due = CompanyAttention.file(p).knockDue();
            h.assertTrue(due >= clock + Canvass.SOON_MIN - 200 && due <= clock + Canvass.SOON_MAX, "And come back sooner: " + (due - clock));
            cleanup(h, p);
        });
    }

    @GameTest(template = "rewind_empty", skyAccess = true, timeoutTicks = 600, batch = "company.canvass.card")
    public static void aDoorNobodyAnswersGetsACardUnderIt(GameTestHelper h) {
        BlockPos home = hut(h);
        ServerPlayer p = player(h, spot(h, 2, 2), "Nell", null, home);
        Canvass op = visit(h, p, home);
        h.assertTrue(op.hurry(), "At the door");
        h.runAfterDelay(5, () -> h.assertTrue(op.hurry(), "Knocking, then the last knock"));
        h.succeedWhen(() -> {
            h.assertTrue(op.answer() == Canvass.Answer.IGNORED, "Nobody came: " + op.answer() + ", " + op.stage());
            List<ItemEntity> cards = h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(at(h, 4, 3)).inflate(1.5),
                    e -> e.getItem().is(Items.PAPER) && e.getItem().getHoverName().getString().equals("Calling Card"));
            h.assertTrue(!cards.isEmpty(), "A card slid under the door, inside");
            cards.forEach(Entity::discard);
            cleanup(h, p);
        });
    }

    @GameTest(template = "rewind_empty", skyAccess = true, timeoutTicks = 100, batch = "company.canvass.admin")
    public static void theAdminRowSendsAgentsToTheirDoorShowsTheVisitAndCallsItOff(GameTestHelper h) {
        BlockPos home = hut(h);
        ServerPlayer p = player(h, spot(h, 2, 2), "Wren", null, home);
        var server = h.getLevel().getServer();
        java.util.function.Supplier<String> row = () -> com.jayptucker.heroesevolved.admin.AdminEvents.describe(server, p).stream()
                .filter(e -> e.id().equals("company")).findFirst().orElseThrow().status();
        h.assertTrue(row.get().contains("No reason to knock"), "Nobody has noticed them yet: " + row.get());
        String said = com.jayptucker.heroesevolved.admin.AdminEvents.start(server, p, "company", 6);
        h.assertTrue(said.equals("Started Company door knock."), "The Door knock button starts a visit: " + said);
        h.assertTrue(CompanyOps.current(p) instanceof Canvass visit && visit.home().equals(home), "At their bed, not where they stand");
        h.assertTrue(row.get().contains("Agents at their door"), "The row shows the visit: " + row.get());
        Canvass visit = (Canvass) CompanyOps.current(p);
        com.jayptucker.heroesevolved.admin.AdminEvents.cancel(server, p, "company");
        h.assertTrue(visit.over() && visit.answer() == Canvass.Answer.AWAY, "Cancel calls them off: " + visit.answer());
        h.assertTrue(CompanyAttention.file(p).knockDue() > Days.clock(h.getLevel()), "And they come again another day");
        cleanup(h, p);
        h.succeed();
    }

    @GameTest(template = "rewind_empty", skyAccess = true, timeoutTicks = 400, batch = "company.canvass.power")
    public static void aPowerUsedInFrontOfThemIsAllTheyNeed(GameTestHelper h) {
        BlockPos home = hut(h);
        ServerPlayer p = player(h, spot(h, 9, 2), "Orla", ModAbilities.PYROKINESIS_ID, home);
        Canvass op = visit(h, p, home);
        h.runAfterDelay(10, () -> {
            CompanyAttention.seen(p, "test_small", 10);
            h.assertTrue(op.answer() == Canvass.Answer.POWER && op.stage() == Canvass.Stage.LEAVING, "Seen: they go, " + op.stage());
            h.assertTrue(near(CompanyAttention.of(p), CompanyAttention.AGENT_SAW), "An agent saw it: " + CompanyAttention.of(p));
            h.succeed();
            cleanup(h, p);
        });
    }

    @GameTest(template = "rewind_empty", skyAccess = true, timeoutTicks = 200, batch = "company.canvass.nullifier")
    public static void inAFightTheNullifierComesFirstThenTheGlockOnceTheirPowerIsOff(GameTestHelper h) {
        BlockPos home = hut(h);
        ServerPlayer p = player(h, spot(h, 2, 10), "Pell", ModAbilities.PYROKINESIS_ID, home);
        Canvass op = visit(h, p, home);
        CompanyAgentEntity lead = op.lead();
        op.fought.add(p.getUUID());
        lead.setTarget(p);
        AtomicBoolean first = new AtomicBoolean(), dampened = new AtomicBoolean();
        h.onEachTick(() -> {
            if (!first.get() && Nullifier.is(lead.getMainHandItem())) {
                first.set(true);
                // Its round landed: their power is off for a while.
                p.addEffect(new net.minecraft.world.effect.MobEffectInstance(com.jayptucker.heroesevolved.registry.ModItems.DAMPENED, 160));
                dampened.set(true);
            }
        });
        h.succeedWhen(() -> {
            h.assertTrue(op.stage() == Canvass.Stage.FIGHTING, "A fight: " + op.stage());
            h.assertTrue(first.get(), "The Nullifier first, at someone with a power: " + lead.getMainHandItem());
            h.assertTrue(dampened.get() && lead.getMainHandItem() == lead.pistol(), "Then the Glock, with their power off: " + lead.getMainHandItem());
            cleanup(h, p);
        });
    }

    @GameTest(template = "rewind_empty", skyAccess = true, timeoutTicks = 100, batch = "company.canvass.killed")
    public static void killedTheyDropTheirNullifiersAndTheLogKnowsWhoTalked(GameTestHelper h) {
        BlockPos home = hut(h);
        ServerPlayer p = player(h, spot(h, 9, 2), "Rhea", null, home);
        CompanyRecords.tip(h.getLevel(), "Rhea", "Sorrel");
        CompanyRecords.detained(h.getLevel(), "Wren the Kindler", "Elmwood");
        Canvass op = visit(h, p, home);
        h.runAfterDelay(5, () -> {
            for (CompanyAgentEntity a : op.agents()) a.hurt(p.damageSources().playerAttack(p), 1000);
            h.assertTrue(op.over(), "It's over");
            h.assertTrue(CompanyAttention.of(p) >= 2 * CompanyAttention.KILLED, "Agents who don't come back are noticed: " + CompanyAttention.of(p));
            List<ItemEntity> drops = h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(at(h, 10, 3)).inflate(6));
            long guns = drops.stream().filter(e -> Nullifier.is(e.getItem())).count();
            h.assertTrue(guns == 2, "Each drops his Nullifier: " + guns);
            ItemEntity log = drops.stream().filter(e -> e.getItem().is(Items.WRITTEN_BOOK)).findFirst().orElse(null);
            h.assertTrue(log != null, "The one who talked drops his log");
            WrittenBookContent book = log.getItem().get(DataComponents.WRITTEN_BOOK_CONTENT);
            StringBuilder all = new StringBuilder();
            for (var page : book.pages()) all.append(page.raw().getString()).append('\n');
            String text = all.toString();
            h.assertTrue(text.contains("Claire") && text.contains("SYLAR"), "Claire and Sylar are still on the list");
            h.assertTrue(text.contains("Wren the Kindler"), "Everyone it took");
            h.assertTrue(text.contains("Rhea gave us Sorrel"), "And who gave whom away");
            h.assertTrue(Canvass.contraband(log.getItem()), "Company paper: a search would take it back");
            drops.forEach(Entity::discard);
            CompanyRecords.forget(h.getLevel(), "Wren the Kindler");
            h.succeed();
            cleanup(h, p);
        });
    }
}

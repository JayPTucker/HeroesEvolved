package com.jayptucker.heroesevolved.endgame.hole;

import com.jayptucker.heroesevolved.endgame.EndBattleGameTests;
import com.jayptucker.heroesevolved.harness.LoadedGround;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

/**
 * The black hole eating the End (2.0 part one; docs/the-living-seal.md, "The black hole"): a steady schedule shared with
 * the drawing, every block gone nearest first just as the schedule says, loose things hauled in (a pet spat out at spawn),
 * whatever is left behind swept up, and the players it drew held round it until the last block, then taken. The tests eat
 * only a small box high over the test world's End ({@link HoleEater#only}), so the island the other End tests stand on stays.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class HoleEatGameTests {
    private static ServerLevel end(GameTestHelper h) { return h.getLevel().getServer().getLevel(Level.END); }

    /** The box it may eat: 4 by 4 by 4, in chunk 8, 0, far over the island. */
    private static final BoundingBox BOX = new BoundingBox(130, 150, 2, 133, 153, 5);
    private static final Vec3 CORE = new Vec3(120.5, 152, 3.5);

    private static void clean(GameTestHelper h) {
        HoleEater.only = null;
        BlackHole.reset(h.getLevel().getServer());
        EndBattleGameTests.clean(h);
    }

    /**
     * For a test that lets a real hole run on the world's own ticks: it eats nothing, or it takes a bite out of the island
     * the other End tests stand on, for the rest of the run. Off again in the test's clean-up.
     */
    public static void spareTheIsland(boolean spare) { HoleEater.only = spare ? new BoundingBox(0, 300, 0, 0, 300, 0) : null; }

    /** Guynorman's photograph gets across: neither the hole nor the fall may take it (the man in it asks after it over there). */
    @GameTest(template = "rewind_empty", timeoutTicks = 20)
    public static void theHoleAndTheFallSpareGuynormansPhotograph(GameTestHelper h) {
        var photo = com.jayptucker.heroesevolved.story.Books.book("A Photograph", "Guynorman", "Me, and the sea.");
        h.assertTrue(com.jayptucker.heroesevolved.story.Books.isPhoto(photo) && !Inrush.tearable(photo), "The photograph is kept");
        var book = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.WRITTEN_BOOK);
        h.assertTrue(!com.jayptucker.heroesevolved.story.Books.isPhoto(book) && Inrush.tearable(book), "Any other book can still go");
        h.succeed();
    }

    /**
     * The console's way back: a chunk of the island eaten to the last block is, block for block, the ground the world made
     * there, and what somebody has built in the gap since is left alone.
     */
    @GameTest(template = "rewind_empty", batch = "hole_island", timeoutTicks = 600)
    public static void theIslandComesBackAsItWas(GameTestHelper h) {
        ServerLevel end = end(h);
        net.minecraft.world.level.ChunkPos at = new net.minecraft.world.level.ChunkPos(-5, 0);
        java.util.Map<BlockPos, net.minecraft.world.level.block.state.BlockState> was = new java.util.HashMap<>();
        end.getChunk(at.x, at.z);
        for (BlockPos pos : BlockPos.betweenClosed(at.getMinBlockX(), 0, at.getMinBlockZ(), at.getMaxBlockX(), 100, at.getMaxBlockZ()))
            if (!end.getBlockState(pos).isAir()) was.put(pos.immutable(), end.getBlockState(pos));
        h.assertTrue(was.size() > 2000, "There is ground there: " + was.size());
        for (BlockPos pos : was.keySet()) end.setBlock(pos, Blocks.AIR.defaultBlockState(), 18);
        BlockPos built = was.keySet().iterator().next();
        end.setBlock(built, Blocks.GOLD_BLOCK.defaultBlockState(), 18);
        EndIsland.mend(end, List.of(at), false);
        h.succeedWhen(() -> {
            h.assertTrue(!EndIsland.busy(), "It is still coming back");
            h.assertTrue(end.getBlockState(built).is(Blocks.GOLD_BLOCK), "What was built there stands");
            end.setBlock(built, was.get(built), 18);
            for (BlockPos pos : BlockPos.betweenClosed(at.getMinBlockX(), 0, at.getMinBlockZ(), at.getMaxBlockX(), 100, at.getMaxBlockZ()))
                h.assertTrue(end.getBlockState(pos).equals(was.getOrDefault(pos, Blocks.AIR.defaultBlockState())), "As it was at " + pos.toShortString() + ": " + end.getBlockState(pos));
            int x = built.getX(), z = built.getZ(), top = was.keySet().stream().filter(p -> p.getX() == x && p.getZ() == z).mapToInt(BlockPos::getY).max().orElseThrow();
            h.assertTrue(end.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, x, z) == top + 1, "Whoever comes down there lands on it");
        });
    }

    /** Its schedule: steady, within its limits, and the drawing's inverse of the server's. */
    @GameTest(template = "rewind_empty", batch = "hole_schedule", timeoutTicks = 100)
    public static void itsScheduleKeepsASteadyPace(GameTestHelper h) {
        double[] counts = new double[300];
        for (int i = 20; i < 120; i++) counts[i] = 5000;
        float[] s = HoleGeometry.schedule(counts);
        for (int i = 1; i < s.length; i++) h.assertTrue(s[i] > s[i - 1], "Its edge only ever moves out: " + i);
        float length = HoleGeometry.length(s);
        h.assertTrue(Math.abs(length - (HoleGeometry.EAT_TICKS + 300 / HoleGeometry.FRONT_SPEED)) < 2,
                "Half a million blocks take about " + HoleGeometry.EAT_TICKS + " ticks, plus the edge's sweep: " + length);
        double pace = 5000 / (s[61] - s[60]);
        h.assertTrue(pace <= HoleGeometry.MOST_A_TICK && pace > 600, "A steady pace through the island: " + pace + " a tick");
        h.assertTrue(HoleGeometry.eatenTo(s, -1) == 0 && HoleGeometry.eatenTo(s, length + 1) == Double.MAX_VALUE, "Nothing before, everything after");
        for (double d : new double[] {3.3, 20.5, 64.25, 119.9, 250})
            h.assertTrue(Math.abs(HoleGeometry.eatenTo(s, HoleGeometry.leaves(s, d)) - d) < 1e-3, "The drawing's tick for a block is the server's: " + d);
        float[] huge = HoleGeometry.schedule(new double[] {5_000_000});
        h.assertTrue(5_000_000 / (huge[1] - huge[0] - 1 / HoleGeometry.FRONT_SPEED) <= HoleGeometry.MOST_A_TICK + 1, "A bigger End just takes longer");
        float[] empty = HoleGeometry.schedule(new double[300]);
        h.assertTrue(Math.abs(HoleGeometry.length(empty) - 300 / HoleGeometry.FRONT_SPEED) < 1e-3, "Through empty air, only its edge's sweep");
        h.assertTrue(HoleGeometry.eats(0, 0) && HoleGeometry.eats(100, 0) && HoleGeometry.eats(96, 20) && !HoleGeometry.eats(200, 0),
                "It eats the island, its gateways and the arrival platform, not the void past them");
        h.succeed();
    }

    /** Eat asks twice in the same world: a first press left from another one (singleplayer keeps it in memory) doesn't count. */
    @GameTest(template = "rewind_empty", batch = "hole_armed", timeoutTicks = 100)
    public static void aFirstPressOfEatInAnotherWorldDoesNotCount(GameTestHelper h) {
        clean(h);
        var server = h.getLevel().getServer();
        HoleEater.only = BOX;
        try {
            BlackHole.started(new net.neoforged.neoforge.event.server.ServerStartedEvent(server));
            BlackHole.openHere(server);
            h.assertTrue(HoleEater.beginNow(server).contains("Press Eat again"), "The first press only asks");
            BlackHole.started(new net.neoforged.neoforge.event.server.ServerStartedEvent(server));
            if (!HoleData.get(server).open()) BlackHole.openHere(server);
            h.assertTrue(HoleEater.beginNow(server).contains("Press Eat again") && !HoleData.get(server).eats(), "In the next world opened it asks again");
            h.assertTrue(HoleEater.beginNow(server).startsWith("The black hole is eating") && HoleData.get(server).eats(), "Pressed twice there, it begins");
        } finally {
            clean(h);
        }
        h.succeed();
    }

    /**
     * Every block goes just as the schedule says (nearest its heart first); loose things go in; a pet is spat out at the
     * world's spawn; anything placed after the edge passed is swept up; the players it drew wait round it until the last
     * block, unhurt, then go in.
     */
    @GameTest(template = "rewind_empty", batch = "hole_eat", timeoutTicks = 500)
    public static void itEatsEveryBlockOnScheduleThenTakesThoseItHeld(GameTestHelper h) {
        clean(h);
        var server = h.getLevel().getServer();
        ServerLevel end = end(h);
        end.setChunkForced(8, 0, true);
        end.setChunkForced(7, 0, true);
        // (Until its chunk is awake a creature put there is found by nothing, and the hole would pass it by.)
        h.assertTrue(LoadedGround.ticking(end, BlockPos.containing(CORE), new BlockPos(131, 155, 3)), "The ground it eats is loaded and ticking");
        HoleEater.only = BOX;
        List<BlockPos> blocks = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(BOX.minX(), BOX.minY(), BOX.minZ(), BOX.maxX(), BOX.maxY(), BOX.maxZ())) {
            end.setBlock(pos, (pos.getX() + pos.getY()) % 2 == 0 ? Blocks.END_STONE.defaultBlockState() : Blocks.OBSIDIAN.defaultBlockState(), 3);
            blocks.add(pos.immutable());
        }
        Pig stray = EntityType.PIG.create(end), pet = EntityType.PIG.create(end);
        stray.setPos(131.5, 155, 3.5); pet.setPos(132.5, 155, 3.5); pet.setCustomName(Component.literal("Biscuit"));
        stray.setNoAi(true); pet.setNoAi(true); stray.setNoGravity(true); pet.setNoGravity(true);
        end.addFreshEntity(stray); end.addFreshEntity(pet);
        ServerPlayer drawn = EndBattleGameTests.player(h, 16);
        drawn.setPos(126, 152, 3.5);
        HoleData data = HoleData.get(server);
        long now = server.overworld().getGameTime();
        BlackHole.open(end, CORE, List.of(drawn));
        HoleEater.begin(end, now + 1);
        h.assertTrue(data.eats() && end.getBlockState(blocks.getFirst()).is(Blocks.END_STONE), "It will eat; nothing has gone yet");
        int[] checks = {0};
        h.onEachTick(() -> {
            float[] s = data.schedule();
            long t = server.overworld().getGameTime();
            if (s == null || data.eatDone() >= 0) return;
            float ticks = t - data.eatFrom();
            for (BlockPos pos : blocks) {
                float leaves = HoleGeometry.leaves(s, Vec3.atCenterOf(pos).distanceTo(CORE));
                boolean gone = end.getBlockState(pos).isAir();
                if (leaves < ticks - 1.5F) h.assertTrue(gone, "Gone by its tick: " + pos + " at " + leaves + ", now " + ticks);
                if (leaves > ticks + 1.5F) h.assertTrue(!gone, "Not before its tick: " + pos + " at " + leaves + ", now " + ticks);
            }
            checks[0]++;
            h.assertTrue(!BlackHole.held(drawn) && BlackHole.drawing(drawn), "The drawn wait round it while it eats");
        });
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(data.eatDone() >= 0, "It finishes eating"))
                .thenExecute(() -> {
                    h.assertTrue(checks[0] > 10, "Watched it eat: " + checks[0] + " ticks");
                    h.assertTrue(blocks.stream().allMatch(pos -> end.getBlockState(pos).isAir()) && data.eaten() == blocks.size(),
                            "Nothing left: " + data.eaten() + " of " + blocks.size());
                    h.assertTrue(stray.isRemoved() && stray.getRemovalReason() == Entity.RemovalReason.DISCARDED, "A loose creature goes in");
                    h.assertTrue(pet.isRemoved() && pet.getRemovalReason() == Entity.RemovalReason.CHANGED_DIMENSION, "A named one is spat out at spawn");
                    drawn.invulnerableTime = 0;
                    h.assertTrue(!drawn.hurt(drawn.damageSources().magic(), 5) && drawn.getHealth() == drawn.getMaxHealth(), "Nothing hurts the drawn");
                    h.assertTrue(!BlackHole.held(drawn), "Still round it as the last block goes");
                    end.setBlock(new BlockPos(131, 151, 3), Blocks.COBBLESTONE.defaultBlockState(), 3);
                })
                .thenExecuteAfter(HoleEater.SWEEP_EVERY + 1, () -> h.assertTrue(end.getBlockState(new BlockPos(131, 151, 3)).isAir(),
                        "Something placed after the edge passed is swept up"))
                .thenWaitUntil(() -> h.assertTrue(BlackHole.held(drawn), "Then it takes them"))
                .thenExecute(() -> h.assertTrue(server.overworld().getGameTime() - data.eatDone() >= HoleGeometry.TAKE_AFTER,
                        "Only after the last block (and a beat)"))
                .thenExecute(() -> {
                    end.setChunkForced(8, 0, false);
                    end.setChunkForced(7, 0, false);
                    for (Entity e : List.copyOf(server.overworld().getEntities((Entity) null, new net.minecraft.world.phys.AABB(server.overworld().getSharedSpawnPos()).inflate(32),
                            e -> e.hasCustomName() && "Biscuit".equals(e.getCustomName().getString())))) e.discard();
                    clean(h);
                })
                .thenSucceed();
    }
}

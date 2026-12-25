package com.jayptucker.heroesevolved.landfalls;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.dungeon.FreighterGameTests;
import com.jayptucker.heroesevolved.dungeon.FreighterGeometry;
import com.jayptucker.heroesevolved.dungeon.Run;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newworld.NewWorldData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * The Navigator's chart room (docs/relics-and-dungeons.md, "The chart room"): that everyone who has landed is on her wall and in her book
 * where they really came down, whoever lands later as well; that the book on the stand can be taken and is there again; that nobody's
 * photograph covers another's, for one of you or two dozen; and that she never says what Chapter One keeps for later.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class LandfallGameTests {
    private LandfallGameTests() {}

    /** Runs {@code test} with nobody on the lists, and gives the lists back as they were. */
    private static void alone(GameTestHelper h, java.util.function.Consumer<MinecraftServer> test) {
        MinecraftServer server = h.getLevel().getServer();
        var storage = server.overworld().getDataStorage();
        NewWorldData was = NewWorldData.get(server);
        LandfallData seen = LandfallData.get(server);
        storage.set(NewWorldData.NAME, new NewWorldData());
        storage.set(LandfallData.NAME, new LandfallData());
        try { test.accept(server); }
        finally {
            storage.set(NewWorldData.NAME, was);
            storage.set(LandfallData.NAME, seen);
        }
    }
    private static UUID fell(MinecraftServer server, String name, int x, int z, ResourceLocation power, boolean landed) { return fell(server, UUID.randomUUID(), name, x, z, power, landed); }
    private static UUID fell(MinecraftServer server, UUID id, String name, int x, int z, ResourceLocation power, boolean landed) {
        NewWorldData data = NewWorldData.get(server);
        data.crossed().put(id, new NewWorldData.Crossed(name, 0, 0, "sylar", null, 0, new ListTag(), new BlockPos(x, 70, z), landed, new ListTag(), false));
        LandfallData.get(server).saw(id, "", power);
        return id;
    }

    @GameTest(template = "rewind_empty", batch = "landfalls.chart")
    public static void everyoneWhoLandedIsOnTheWallAndInTheBook(GameTestHelper h) {
        alone(h, server -> {
            UUID ana = fell(server, "Ana", 400, -250, NewPowers.WORLDWALKING, true), ben = fell(server, "Ben_The_Longest1", -1210, 640, NewPowers.AURORA, true),
                    cat = fell(server, "Cat", 90, 1800, NewPowers.SUNBORN, true), dee = fell(server, "Dee", 2600, 300, null, false);
            NewWorldData.get(server).bearer(ana, "Ana");
            Chart chart = Landfalls.chart(server);
            h.assertTrue(chart.fallen().size() == 3, "Whoever is still falling isn't on it yet: " + chart.fallen());
            h.assertTrue(chart.fallen().get(1).id().equals(ben) && chart.fallen().get(1).number() == 2 && chart.fallen().get(1).x() == -1210 && chart.fallen().get(1).z() == 640, "Ben is where he struck: " + chart.fallen().get(1));
            h.assertTrue(chart.fallen().get(0).note() == Chart.Note.STEEL && chart.fallen().get(1).note() == Chart.Note.APART && chart.fallen().get(2).note() == Chart.Note.APART, "What is written on them: " + chart.fallen());
            for (Chart.Fallen f : chart.fallen()) h.assertTrue(ChartLayout.shows(chart, new BlockPos(f.x(), 0, f.z())), f.name() + "'s landing is on the sheet");
            String book = String.join("\n", LandfallBook.pages(server));
            h.assertTrue(book.contains("1. Ana\nX 400  Y 70  Z -250") && book.contains("2. Ben_The_Longest1\nX -1210  Y 70  Z 640") && book.contains("3. Cat\nX 90  Y 70  Z 1800"), "Everybody's coordinates are in it: " + book);
            h.assertTrue(!book.contains("Dee"), "Nobody is in it before they land");

            // Somebody lands a month later.
            fell(server, dee, "Dee", 2600, 300, null, true);
            Chart then = Landfalls.chart(server);
            h.assertTrue(!then.equals(chart) && then.fallen().size() == 4 && then.fallen().get(3).name().equals("Dee") && then.fallen().get(3).note() == Chart.Note.WHAT, "The late one is on it: " + then.fallen());
            h.assertTrue(ChartLayout.shows(then, new BlockPos(2600, 0, 300)), "And the sheet has been drawn wide enough");
            h.assertTrue(String.join("\n", LandfallBook.pages(server)).contains("4. Dee\nX 2600  Y 70  Z 300"), "And in the book");
            h.assertTrue(Chart.load(then.save()).equals(then), "It reaches the clients whole");
            h.assertTrue(Landfalls.chart(server).equals(then), "And is the same when nothing has changed, so it isn't sent again");
        });
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "landfalls.book")
    public static void sheWritesWhatFitsAndNotWhatSheMayNotSay(GameTestHelper h) {
        List<String> all = new ArrayList<>(List.of(LandfallBook.FIRST, LandfallBook.PETER, LandfallBook.FALLING, LandfallBook.SEEN + LandfallBook.COMES, LandfallBook.SEEN + LandfallBook.CAME, LandfallBook.LILY, LandfallBook.GLASS, LandfallBook.NOON,
                LandfallBook.APART.formatted("23. WWWWWWWWWWWWWWWW", "24. WWWWWWWWWWWWWWWW")));
        BlockPos far = new BlockPos(-123456, -60, -123456);
        for (String does : LandfallBook.everything()) all.add(LandfallBook.page(24, "WWWWWWWWWWWWWWWW", far, BlockPos.ZERO, Chart.Land.HIGH, does));
        for (String page : all) {
            h.assertTrue(lines(page) <= 14, "Fourteen lines fit a page: " + lines(page) + " in " + page);
            for (String never : List.of("flare", "Sylar", "Claire", "mast", "Electro", "—")) h.assertTrue(!page.toLowerCase(java.util.Locale.ROOT).contains(never.toLowerCase(java.util.Locale.ROOT)), "She doesn't say \"" + never + "\": " + page);
        }
        // They saw it from space and came down years before it. That it was the players' own, she doesn't know.
        h.assertTrue(LandfallBook.SEEN.contains("Before we fell") && LandfallBook.SEEN.contains("years ahead of it") && !LandfallBook.SEEN.toLowerCase(java.util.Locale.ROOT).contains("your"), "What they saw from the rail");
        String book = String.join("\n", LandfallBook.pages(h.getLevel().getServer()));
        h.assertTrue(book.contains(com.jayptucker.heroesevolved.flare.FlareWatch.struck(h.getLevel().getServer()) ? LandfallBook.CAME : LandfallBook.COMES), "It is in the book, come or not: " + book);
        for (ResourceLocation power : NewPowers.all()) h.assertTrue(LandfallBook.knows(power), "She has seen what " + power + " does");
        h.succeed();
    }
    /** Lines of a page, wrapped at the 19 or so wide letters (or more narrow ones) that fit one: counted a little too many rather than too few. */
    private static int lines(String page) {
        int n = 0;
        for (String line : page.split("\n", -1)) {
            int used = 0;
            n++;
            for (String word : line.split(" ")) {
                int wide = word.chars().map(c -> "il.,'!:".indexOf(c) >= 0 ? 3 : "tI ".indexOf(c) >= 0 ? 4 : "fk".indexOf(c) >= 0 ? 5 : 6).sum();
                if (used > 0 && used + 4 + wide > 114) { n++; used = 0; }
                used += (used > 0 ? 4 : 0) + wide;
            }
        }
        return n;
    }

    @GameTest(template = "rewind_empty", batch = "landfalls.layout")
    public static void nobodysPhotographIsCovered(GameTestHelper h) {
        Random random = new Random(5);
        for (int people = 0; people <= 30; people++) for (int go = 0; go < 4; go++) {
            List<Chart.Fallen> fallen = new ArrayList<>();
            List<BlockPos> places = new ArrayList<>(List.of(new BlockPos(1200, 0, -900)));
            for (int i = 0; i < people; i++) {
                BlockPos at = new BlockPos(random.nextInt(6000) - 3000, 70, random.nextInt(6000) - 3000);
                places.add(at);
                if (i < Chart.MOST) fallen.add(new Chart.Fallen(UUID.randomUUID(), i + 1, "P" + i, "", at.getX(), at.getZ(), Chart.Note.NONE));
            }
            int[] frame = ChartLayout.frame(places);
            boolean story = go % 2 == 0;
            Chart chart = new Chart(frame[0], frame[1], frame[2], new byte[0], fallen, null, places.getFirst(), null, story ? BlockPos.ZERO : null, story);
            for (BlockPos at : places) h.assertTrue(ChartLayout.shows(chart, at), people + " people: " + at + " is on the sheet");
            List<ChartLayout.Pinned> pinned = ChartLayout.pinned(chart);
            h.assertTrue(pinned.size() == fallen.size() + (story ? 6 : 4), people + " people: everything is pinned up once, not " + pinned.size());
            // Noonday isn't what the sheet is drawn for: near by it is marked, far off there is an arrow, and nothing hides either.
            for (int far : new int[]{0, 300, 2500, 40000}) for (int way = 0; way < 8; way++) {
                BlockPos noon = new BlockPos(chart.midX() + (int) (Math.cos(way * Math.PI / 4) * far), 70, chart.midZ() + (int) (Math.sin(way * Math.PI / 4) * far));
                float[] at = ChartLayout.toward(chart, pinned, noon);
                h.assertTrue(at[0] > 60 && at[0] < ChartLayout.W - 60 && at[1] > 60 && at[1] < ChartLayout.H - 90 && pinned.stream().noneMatch(p -> Math.abs(p.x() - at[0]) < p.halfW() + 10 && Math.abs(p.y() - at[1]) < p.halfH() + 10),
                        people + " people, Noonday " + far + " off: " + at[0] + ", " + at[1] + " is in sight");
                h.assertTrue(at[2] == 1 || Math.hypot(at[0] - chart.px(noon.getX()), at[1] - chart.pz(noon.getZ())) < 1, "In its own place unless an arrow says it is further");
                h.assertTrue(far < 40000 || at[2] == 1, "And that far off it is an arrow");
            }
            Set<Integer> faces = new HashSet<>();
            for (ChartLayout.Pinned p : pinned) {
                if (p.kind() == ChartLayout.Kind.FACE) h.assertTrue(faces.add(p.who()), people + " people: nobody is up twice");
                h.assertTrue(p.x() - p.halfW() > 0 && p.x() + p.halfW() < ChartLayout.W && p.y() - p.halfH() > 0 && p.y() + p.halfH() < ChartLayout.H, people + " people: " + p + " is on the board");
                for (ChartLayout.Pinned o : pinned) h.assertTrue(o == p || !p.covers(o, 12), people + " people: " + p + " lies over " + o);
            }
        }
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "landfalls.room", timeoutTicks = 200)
    public static void herWallHangsInTheShipAndTheBookIsAlwaysThere(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        var storage = server.overworld().getDataStorage();
        NewWorldData was = NewWorldData.get(server);
        LandfallData seen = LandfallData.get(server);
        storage.set(NewWorldData.NAME, new NewWorldData());
        storage.set(LandfallData.NAME, new LandfallData());
        Runnable back = () -> { FreighterGameTests.clean(h); storage.set(NewWorldData.NAME, was); storage.set(LandfallData.NAME, seen); };
        try {
            fell(server, "Ana", 400, -250, NewPowers.REDSHIFT, true);
            Run run = FreighterGameTests.stand(h);
            ServerLevel level = run.level;
            BlockPos wall = run.marked(Landfalls.WALL).getFirst(), stand = run.marked(Landfalls.STAND).getFirst();
            int parts = 0;
            for (BlockPos p : BlockPos.betweenClosed(wall.offset(-2, -1, 0), wall.offset(2, 1, 0))) if (level.getBlockState(p).getBlock() instanceof ChartBlock) parts++;
            h.assertTrue(parts == 15, "The board is whole: " + parts);
            h.assertTrue(level.getBlockEntity(wall) instanceof ChartBlockEntity board && board.chart().fallen().size() == 1, "And has Ana on it before anybody comes in");
            h.assertTrue(level.getBlockEntity(stand) instanceof LecternBlockEntity, "The stand is there");
            LecternBlockEntity lectern = (LecternBlockEntity) level.getBlockEntity(stand);
            h.assertTrue(text(lectern.getBook()).contains("1. Ana"), "With the book on it");
            // Her sheet has its country on it, which stays up when a wider one is wanted until that is known as well.
            long began = System.nanoTime();
            while (!Landfalls.survey(server)) h.assertTrue(System.nanoTime() - began < 60_000_000_000L, "The country is asked for in the end");
            HeroesEvolved.LOGGER.info("The chart's country took {} ms", (System.nanoTime() - began) / 1_000_000);
            ((ChartBlockEntity) level.getBlockEntity(wall)).refresh(level);
            // Somebody takes it home, and somebody else falls.
            lectern.setBook(ItemStack.EMPTY);
            fell(server, "Ben", -900, 600, null, true);
            FreighterGameTests.skipTo(run, FreighterGeometry.CREW);
            ServerPlayer p = FreighterGameTests.player(level, run.world(68.5, 3, 5.5), NewPowers.REDSHIFT);
            h.runAfterDelay(60, () -> {
                try {
                    while (!Landfalls.survey(server)) h.assertTrue(((ChartBlockEntity) level.getBlockEntity(wall)).chart().fallen().size() == 1, "The old sheet is still up");
                    ((ChartBlockEntity) level.getBlockEntity(wall)).refresh(level);
                    h.assertTrue(text(lectern.getBook()).contains("2. Ben"), "The book is there again, with the new one in it: " + text(lectern.getBook()));
                    h.assertTrue(((ChartBlockEntity) level.getBlockEntity(wall)).chart().fallen().size() == 2, "And on the wall");
                    h.assertTrue(LandfallData.get(server).told.contains(p.getUUID()), "Whoever walks in is told what they are looking at");
                    h.succeed();
                } finally { back.run(); }
            });
        } catch (Throwable t) { back.run(); throw t; }
    }
    private static String text(ItemStack book) {
        var pages = book.get(DataComponents.WRITTEN_BOOK_CONTENT);
        return pages == null ? "" : String.join("\n", pages.getPages(false).stream().map(net.minecraft.network.chat.Component::getString).toList());
    }

    @GameTest(template = "rewind_empty", batch = "landfalls.board")
    public static void theBoardTurnsAndComesDownWhole(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos middle = h.absolutePos(new BlockPos(2, 3, 2));
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            ChartBlock.hang(level, middle, facing, Block.UPDATE_CLIENTS);
            BlockState at = level.getBlockState(middle);
            h.assertTrue(at.getValue(ChartBlock.PART) == ChartBlock.MIDDLE && level.getBlockEntity(middle) instanceof ChartBlockEntity, facing + ": the middle knows");
            // Reading it, the first part is up on the left.
            BlockPos first = middle.relative(facing.getClockWise(), 2).above();
            h.assertTrue(level.getBlockState(first).getValue(ChartBlock.PART) == 0, facing + ": it reads from the left");
            h.assertTrue(at.rotate(Rotation.CLOCKWISE_90).getValue(ChartBlock.FACING) == facing.getClockWise(), "It turns with its ship");
            level.removeBlock(first, false);
            int left = 0;
            for (BlockPos p : BlockPos.betweenClosed(middle.offset(-2, -1, -2), middle.offset(2, 1, 2))) if (level.getBlockState(p).getBlock() instanceof ChartBlock) left++;
            h.assertTrue(left == 0, facing + ": it comes down whole, " + left + " left");
        }
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "landfalls.survey")
    public static void theSheetLeavesOutPondsAndKeepsTheSea(GameTestHelper h) {
        byte wet = (byte) Chart.Land.SEA.ordinal(), dry = (byte) Chart.Land.WOOD.ordinal();
        byte[] land = new byte[ChartLayout.COLS * ChartLayout.ROWS];
        Arrays.fill(land, dry);
        for (int row = 0; row < ChartLayout.ROWS; row++) for (int col = 100; col < ChartLayout.COLS; col++) land[row * ChartLayout.COLS + col] = wet;
        land[10 * ChartLayout.COLS + 10] = land[10 * ChartLayout.COLS + 11] = wet;
        land[40 * ChartLayout.COLS + 130] = dry;
        byte[] out = LandSurvey.drawn(land);
        h.assertTrue(out[10 * ChartLayout.COLS + 10] == dry && out[10 * ChartLayout.COLS + 11] == dry, "A pond is too small to draw");
        h.assertTrue(out[40 * ChartLayout.COLS + 130] == wet, "So is a rock");
        h.assertTrue(out[50 * ChartLayout.COLS + 120] == wet && out[50 * ChartLayout.COLS + 99] == dry, "The sea isn't");
        h.succeed();
    }
}

package com.jayptucker.heroesevolved.builds;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.village.PlayerBuilt;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.chunk.storage.ChunkSerializer;
import net.minecraft.world.level.chunk.storage.RegionFile;
import net.minecraft.world.level.chunk.storage.RegionStorageInfo;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Bringing builds from another world's folder (builds/OldWorld, OldHomes, BuildImport), tried on a world written here as the game writes
 * them: two town houses, one marked by an admin and one with only somebody's bed in it.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class BuildImportGameTests {
    private BuildImportGameTests() {}

    /** Every chunk of {@code s}, as the game saves it, in {@code world}'s own region files. */
    static void write(Path world, BuildGameTests.Stood s) throws IOException {
        Path region = world.resolve("region");
        Files.createDirectories(region);
        Map<Path, RegionFile> files = new HashMap<>();
        for (int x = s.min().getX() >> 4; x <= s.max().getX() >> 4; x++) for (int z = s.min().getZ() >> 4; z <= s.max().getZ() >> 4; z++) {
            ChunkPos pos = new ChunkPos(x, z);
            Path path = region.resolve("r." + pos.getRegionX() + "." + pos.getRegionZ() + ".mca");
            RegionFile file = files.get(path);
            if (file == null) files.put(path, file = new RegionFile(new RegionStorageInfo("old", Level.OVERWORLD, "chunk"), path, region, false));
            try (DataOutputStream out = file.getChunkDataOutputStream(pos)) { NbtIo.write(ChunkSerializer.write(s.level(), s.level().getChunk(x, z)), out); }
        }
        for (RegionFile file : files.values()) file.close();
    }

    static void delete(Path folder) {
        if (!Files.exists(folder)) return;
        try (var all = Files.walk(folder)) { for (Path p : all.sorted(Comparator.reverseOrder()).toList()) Files.delete(p); }
        catch (IOException e) { HeroesEvolved.LOGGER.warn("Couldn't clear {}", folder, e); }
    }

    private static void same(GameTestHelper h, BuildGameTests.Stood s, BuildCopy brought, BlockPos min) {
        BuildCopy live = s.copy();
        h.assertTrue(brought.blocks() == live.blocks(), "It has as many blocks as stand there: " + brought.blocks() + " for " + live.blocks());
        int n = 0;
        for (BlockPos p : BlockPos.betweenClosed(s.min(), s.max())) {
            BlockPos a = p.subtract(min);
            if (!brought.in(a.getX(), a.getY(), a.getZ())) continue;
            BlockState is = s.level().getBlockState(p), was = brought.state(a.getX(), a.getY(), a.getZ());
            h.assertTrue(is == was || is.isAir() && was.isAir(), "It has " + was + " where " + is + " stands");
            n++;
        }
        h.assertTrue(n > 1000, "Looked at all of it: " + n);
    }

    @GameTest(template = "rewind_empty", batch = "builds_import", timeoutTicks = 1200)
    public static void anOldWorldsBuildsAreFoundAndBrought(GameTestHelper h) throws IOException {
        ServerLevel level = h.getLevel();
        var server = level.getServer();
        for (Builds.Build b : Builds.get(server).all()) BuildAdmin.remove(server, b.name);
        BuildGameTests.Stood marked = BuildGameTests.stand(level, "houses/porch_house_blue", new BlockPos(9004, 80, 12004)), home = BuildGameTests.stand(level, "houses/bungalow_brick", new BlockPos(9200, 80, 12000));
        // In the one nobody marked: a bed somebody wakes in, a chest and a sign of theirs.
        BlockPos inside = null;
        for (BlockPos p : BlockPos.betweenClosed(home.min().offset(4, 6, 4), home.max().offset(-4, 0, -4)))
            if (level.getBlockState(p).isAir() && level.getBlockState(p.north()).isAir() && level.getBlockState(p.south()).isAir() && level.getBlockState(p.east()).isAir() && !level.getBlockState(p.below()).isAir()) { inside = p.immutable(); break; }
        h.assertTrue(inside != null, "Room for a bed");
        BlockState bed = Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH);
        level.setBlock(inside, bed.setValue(BedBlock.PART, BedPart.FOOT), 2 | 16);
        level.setBlock(inside.north(), bed.setValue(BedBlock.PART, BedPart.HEAD), 2 | 16);
        level.setBlock(inside.east(), Blocks.CHEST.defaultBlockState(), 2);
        ((ChestBlockEntity) level.getBlockEntity(inside.east())).setItem(4, new ItemStack(Items.NETHERITE_INGOT, 7));
        level.setBlock(inside.south(), Blocks.OAK_SIGN.defaultBlockState(), 2);
        SignBlockEntity sign = (SignBlockEntity) level.getBlockEntity(inside.south());
        sign.setText(sign.getFrontText().setMessage(1, Component.literal("Wipe your feet")), true);
        // A wall of plain stone on the lawn, known for somebody's only by the record of who put it there.
        BlockPos wall = new BlockPos(home.max().getX() - 1, 80, home.max().getZ() - 1);
        level.setBlock(wall, Blocks.STONE.defaultBlockState(), 2);
        PlayerBuilt.mark(level, wall);

        UUID jo = UUID.randomUUID(), sam = UUID.randomUUID(), al = UUID.randomUUID();
        Path world = FMLPaths.GAMEDIR.get().resolve(OldWorld.SHELF).resolve("The Old World");
        delete(world);
        write(world, marked);
        write(world, home);
        NbtIo.writeCompressed(new CompoundTag(), world.resolve("level.dat"));
        Builds.Build b = new Builds.Build("blue_house", level.dimension(), marked.min(), marked.max());
        b.owners.put(jo, "Jo");
        Builds of = new Builds();
        of.put(b);
        CompoundTag data = new CompoundTag();
        data.put("data", of.save(new CompoundTag(), level.registryAccess()));
        Files.createDirectories(world.resolve("data"));
        NbtIo.writeCompressed(data, world.resolve("data/heroesevolved_builds.dat"));
        Files.createDirectories(world.resolve("playerdata"));
        for (var who : Map.of(jo, inside.north(), sam, inside.north(), al, home.min().offset(-40, 0, 0)).entrySet()) {
            CompoundTag t = new CompoundTag();
            t.putInt("SpawnX", who.getValue().getX());
            t.putInt("SpawnY", who.getValue().getY());
            t.putInt("SpawnZ", who.getValue().getZ());
            t.putString("SpawnDimension", level.dimension().location().toString());
            NbtIo.writeCompressed(t, world.resolve("playerdata").resolve(who.getKey() + ".dat"));
        }
        long before = Files.getLastModifiedTime(world.resolve("level.dat")).toMillis();
        Map<Path, Long> sizes = new HashMap<>();
        try (var all = Files.walk(world)) { for (Path p : all.filter(Files::isRegularFile).toList()) sizes.put(p, Files.size(p)); }

        BuildImport.forget();
        h.assertTrue(BuildImport.names(server).contains("The Old World"), "It is on the list: " + BuildImport.names(server));
        h.assertTrue(BuildImport.buttons(server).contains("Look in \"The Old World\""), "With a button");
        BuildImport.press(server, BuildImport.buttons(server).indexOf("Look in \"The Old World\""));
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue("The Old World".equals(BuildImport.looked()), "It is looked through"))
                .thenExecute(() -> {
                    List<BuildImport.Found> found = BuildImport.found();
                    h.assertTrue(found.size() == 2, "The one that was marked and the one with a bed: " + found);
                    h.assertTrue(found.getFirst().name().equals("blue_house") && found.getFirst().owners().equals(Map.of(jo, "Jo")), "As it was marked: " + found.getFirst());
                    BuildImport.Found f = found.get(1);
                    h.assertTrue(f.name().equals("jo_home") || f.name().startsWith("player_"), "Named for somebody who lives there: " + f.name());
                    h.assertTrue(f.owners().keySet().equals(java.util.Set.of(jo, sam)), "Both who sleep there: " + f.owners());
                    for (BlockPos p : BlockPos.betweenClosed(home.min(), home.max())) {
                        BlockState s = level.getBlockState(p);
                        if (!s.isAir() && !BuildCopy.isLand(s) || p.equals(wall)) h.assertTrue(net.minecraft.world.level.levelgen.structure.BoundingBox.fromCorners(f.min(), f.max()).isInside(p), "All of it is in its box: " + s + " at " + p + " isn't in " + f);
                    }
                    h.assertTrue(f.min().getY() < 80, "With some of the ground under it");
                    h.assertTrue(BuildImport.some(server) && BuildImport.buttons(server).stream().anyMatch(x -> x.startsWith("Bring all 2")), "Buttons for them: " + BuildImport.buttons(server));
                    BuildImport.press(server, BuildImport.names(server).size());
                })
                .thenWaitUntil(() -> h.assertTrue(!BuildImport.busy() && Builds.get(server).all().size() == 2, "Both are brought: " + BuildImport.status(server)))
                .thenExecute(() -> {
                    h.assertTrue(!BuildImport.some(server), "Nothing is left to bring");
                    Builds.Build blue = Builds.get(server).get("blue_house"), other = Builds.get(server).all().stream().filter(x -> x != blue).findFirst().orElseThrow();
                    for (Builds.Build one : List.of(blue, other)) h.assertTrue(one.imported() && one.copied() > 0 && Builds.get(server).owed(jo).contains(one), "It is to fall for whoever it belongs to: " + one.line());
                    BuildKeeper.unload();
                    same(h, marked, BuildKeeper.get(server, blue.name), blue.min);
                    BuildCopy copy = BuildKeeper.get(server, other.name);
                    same(h, home, copy, other.min);
                    String saved = copy.save().toString();
                    h.assertTrue(saved.contains("netherite_ingot") && saved.contains("Wipe your feet"), "With what is in its chest and on its sign");
                    BlockPos w = wall.subtract(other.min);
                    h.assertTrue(copy.built(copy.index(w.getX(), w.getY(), w.getZ())), "Stone somebody put down is part of it");
                    // It stands nowhere here: going to the End must not copy what is at that place in this world instead.
                    long when = blue.copied();
                    BuildKeeper.copyAll(server, "a test");
                    h.assertTrue(!BuildKeeper.busy() && blue.copied() == when, "It is never copied from this world");
                    Builds back = Builds.load(Builds.get(server).save(new CompoundTag(), level.registryAccess()), level.registryAccess());
                    h.assertTrue(back.get("blue_house").from.equals("The Old World"), "Where it is from is saved with it");
                    try {
                        for (var e : sizes.entrySet()) h.assertTrue(Files.size(e.getKey()) == e.getValue(), "The old world is as it was: " + e.getKey());
                        h.assertTrue(Files.getLastModifiedTime(world.resolve("level.dat")).toMillis() == before, "Untouched");
                    } catch (IOException e) { throw new AssertionError(e); }
                })
                .thenExecute(() -> {
                    // What nobody marked and nobody sleeps in: its corners.
                    String said = BuildImport.box(server, "The Old World", level.dimension(), marked.max(), marked.min(), "again", List.of(new com.mojang.authlib.GameProfile(sam, "Sam")), x -> {});
                    h.assertTrue(said.startsWith("Reading again"), said);
                    h.assertTrue(BuildImport.box(server, "../The Old World", level.dimension(), marked.max(), marked.min(), "no", null, x -> {}).startsWith("There is no old world"), "Only a world on the list is read");
                })
                .thenWaitUntil(() -> h.assertTrue(Builds.get(server).get("again") != null, "By its corners: " + BuildImport.status(server)))
                .thenExecute(() -> {
                    h.assertTrue(Builds.get(server).owed(sam).stream().anyMatch(x -> x.name.equals("again")), "Sam's");
                    for (Builds.Build one : Builds.get(server).all()) BuildAdmin.remove(server, one.name);
                    BuildImport.forget();
                    delete(world);
                })
                .thenSucceed();
    }
}

package com.jayptucker.heroesevolved.village;

import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.properties.BellAttachType;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Nothing this mod builds goes up in a player's home, or at its door ({@link PlayerHomes}; the user, December 27, 2026: "make sure any towns or
 * anything from 1.0 or 2.0 don't build into player homes or near them"): what counts as one, and what a village does about it. What else asks
 * is tested where it is: camps, dungeons, the crash site, fallen builds, a town's streets, the bunker and Odessa's ruins.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class PlayerHomesGameTests {
    private static final int R = 64;

    private static boolean home(ServerLevel level, BlockPos at) { return PlayerHomes.near(level, new BoundingBox(at), 0); }

    // ------------------------------------------------------------------ what a home is

    @GameTest(template = "rewind_empty", timeoutTicks = 100, batch = "homes.what")
    public static void aHomeIsWallsSomebodyLivesInNotATorchOrAFence(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos at = new BlockPos(70_004, 200, 70_004);
        List<BoundingBox> put = new ArrayList<>();
        try {
            for (int x = -3; x <= 6; x++) for (int z = -3; z <= 6; z++) level.getChunk((at.getX() >> 4) + x, (at.getZ() >> 4) + z);
            PlayerBuilt.clear(level, at.offset(-60, -10, -60), at.offset(100, 60, 100));
            put.add(new BoundingBox(at).inflatedBy(16));
            // A torch and a bed out in the open, a pillar, a wall: somebody was here, and nobody lives here.
            PlayerHomesTestSupport.put(level, at, Blocks.COBBLESTONE.defaultBlockState(), true);
            PlayerHomesTestSupport.put(level, at.above(), Blocks.TORCH.defaultBlockState(), true);
            h.assertTrue(!home(level, at), "Not a block with a torch on it");
            for (int y = 1; y < 12; y++) PlayerHomesTestSupport.put(level, at.above(y), Blocks.COBBLESTONE.defaultBlockState(), true);
            for (int x = 1; x < 8; x++) for (int y = 0; y < 4; y++) PlayerHomesTestSupport.put(level, at.offset(x, y, 0), Blocks.COBBLESTONE.defaultBlockState(), true);
            h.assertTrue(!home(level, at), "Nor a pillar and a bit of wall");
            PlayerHomesTestSupport.put(level, at.offset(1, 0, 2), Blocks.CHEST.defaultBlockState(), true);
            h.assertTrue(!home(level, at), "Nor with a chest by it");
            PlayerHomesTestSupport.put(level, at.offset(2, 0, 2), Blocks.WHITE_BED.defaultBlockState(), true);
            h.assertTrue(home(level, at), "With a bed there it is somebody's");
            // Broken as a player breaks it: its neighbours are told.
            level.setBlock(at.offset(2, 0, 2), Blocks.AIR.defaultBlockState(), 3);
            h.assertTrue(!home(level, at), "and without it, nobody's again");

            // One seven wide: how far off it is told to be, its height left out or not.
            BlockPos corner = at.offset(70, 0, 0);
            BoundingBox house = PlayerHomesTestSupport.house(level, corner);
            put.add(house);
            PlayerHomes.Near homes = PlayerHomes.round(level, house, 40);
            h.assertTrue(homes.within(corner.west(24), 24) && !homes.within(corner.west(25), 24), "24 blocks from its wall, and no further");
            h.assertTrue(homes.within(corner.above(28), 24) && !homes.within(corner.above(29), 24), "Over its roof too");
            h.assertTrue(homes.beside(corner.getX(), corner.getZ() + 30, corner.getX() + 4, corner.getZ() + 34, 24) && !homes.beside(corner.getX(), corner.getZ() + 31, corner.getX() + 4, corner.getZ() + 34, 24), "Whatever the height");

            // A great deal of anything outside a village is a build, bed or no bed.
            BlockPos tower = at.offset(0, 0, 60);
            for (int y = 0; y < 14; y++) for (int x = 0; x < 4; x++) for (int z = 0; z < 4; z++) PlayerHomesTestSupport.put(level, tower.offset(x, y, z), Blocks.STONE_BRICKS.defaultBlockState(), true);
            put.add(new BoundingBox(tower.getX(), tower.getY(), tower.getZ(), tower.getX() + 3, tower.getY() + 13, tower.getZ() + 3));
            h.assertTrue(home(level, tower), "A tower somebody built");

            // One from before anything was marked: in the old world, by what is in it.
            BlockPos before = at.offset(70, 0, 60);
            put.add(PlayerHomesTestSupport.house(level, before, false));
            h.assertTrue(home(level, before.offset(2, 1, 2)), "An old house with a bed in it");
            level.setBlock(before.offset(1, 1, 4), Blocks.AIR.defaultBlockState(), 2);
            level.setBlock(before.offset(1, 1, 5), Blocks.AIR.defaultBlockState(), 2);
            h.assertTrue(home(level, before.offset(2, 1, 2)), "or a furnace and a chest");
            level.setBlock(before.offset(5, 1, 3), Blocks.AIR.defaultBlockState(), 2);
            h.assertTrue(!home(level, before.offset(2, 1, 2)), "but not a furnace alone");
        } finally { for (BoundingBox b : put) PlayerHomesTestSupport.clear(level, b); }
        h.succeed();
    }

    /** What {@code saved} says, in no order: a map writes its chunks in whatever order it holds them, and one read back holds them in another. */
    private static Set<Object> kept(CompoundTag saved) {
        Set<Object> out = new HashSet<>(saved.getList("beds", Tag.TAG_COMPOUND));
        CompoundTag worlds = saved.getCompound("built");
        for (String world : worlds.getAllKeys()) {
            long[] all = worlds.getLongArray(world);
            for (int i = 0; i + 1 < all.length; i += 2) out.add(List.of(world, all[i], all[i + 1]));
        }
        return out;
    }

    /** What a whole search asks is mostly land nobody has loaded. */
    @GameTest(template = "rewind_empty", timeoutTicks = 4000, batch = "homes.far")
    public static void aHomeIsKnownOfWhenNobodyIsThereAndAfterARestart(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos corner = new BlockPos(72_020, 200, 72_004);
        BoundingBox house = PlayerHomesTestSupport.house(level, corner);
        // (And all down a street: what is kept comes back whole, though not in the order it was written.)
        List<BoundingBox> street = new ArrayList<>();
        for (int i = 1; i <= 6; i++) street.add(PlayerHomesTestSupport.house(level, corner.south(i * 48)));
        h.assertTrue(home(level, corner), "Somebody lives there");
        for (BoundingBox b : street) h.assertTrue(PlayerHomes.near(level, b, 0), "and all down the street");
        h.startSequence().thenWaitUntil(() -> h.assertTrue(level.getChunkSource().getChunkNow(corner.getX() >> 4, corner.getZ() >> 4) == null, "It is out of sight"))
                .thenExecute(() -> {
                    h.assertTrue(home(level, corner) && !home(level, corner.west(4)), "and still known of");
                    CompoundTag saved = PlayerHomes.get(level.getServer()).save(new CompoundTag(), level.registryAccess());
                    PlayerHomes back = PlayerHomes.load(saved, level.registryAccess());
                    h.assertTrue(back.knows(level, new ChunkPos(corner)) && kept(back.save(new CompoundTag(), level.registryAccess())).equals(kept(saved)), "After a restart too");
                    level.getChunk(corner);
                    PlayerHomesTestSupport.clear(level, house);
                    h.assertTrue(!home(level, corner), "Until it is taken down");
                    for (BoundingBox b : street) { level.getChunk(b.getCenter()); PlayerHomesTestSupport.clear(level, b); }
                }).thenSucceed();
    }

    // ------------------------------------------------------------------ what a village does about it

    private static List<ChunkPos> hold(ServerLevel level, BlockPos center) {
        List<ChunkPos> held = new ArrayList<>();
        ChunkPos.rangeClosed(new ChunkPos(center), (R >> 4) + 2).forEach(c -> { if (level.setChunkForced(c.x, c.z, true)) held.add(c); });
        return held;
    }

    private static int off(BoundingBox home, BlockPos p) {
        return Math.max(Math.max(home.minX() - p.getX(), p.getX() - home.maxX()), Math.max(home.minZ() - p.getZ(), p.getZ() - home.maxZ()));
    }

    /** Somebody has built a house twelve blocks from the bell: everything else the village puts up goes somewhere else. */
    @GameTest(template = "rewind_empty", timeoutTicks = 200, batch = "homes.village")
    public static void aVillageBuildsNothingAtAPlayersDoor(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos center = h.absolutePos(new BlockPos(6, 0, 6)).atY(300);
        List<ChunkPos> held = hold(level, center);
        h.runAfterDelay(5, () -> {
            BlockPos bell = center.above();
            FakePlayer hero = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "Neighbour"));
            BoundingBox home = null;
            try {
                PlayerBuilt.clear(level, center.offset(-R - 16, -2, -R - 16), center.offset(R + 16, 19, R + 16));
                for (int dx = -R; dx <= R; dx++) for (int dz = -R; dz <= R; dz++) level.setBlock(center.offset(dx, 0, dz), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
                level.setBlockAndUpdate(bell, Blocks.BELL.defaultBlockState().setValue(BellBlock.ATTACHMENT, BellAttachType.FLOOR));
                var v = VillageMemory.of(level, bell);
                home = PlayerHomesTestSupport.house(level, bell.offset(12, 0, -3));
                h.assertTrue(home(level, bell.offset(14, 1, 0)), "Somebody lives there");

                ResourceLocation small = ResourceLocation.withDefaultNamespace("village/plains/houses/plains_small_house_1");
                Rebuild.Site first = null;
                for (int i = 0; i < 4; i++) {
                    Rebuild.Site site = Growth.grow(level, v, small);
                    h.assertTrue(site != null, "There is room for house " + (i + 1) + " elsewhere");
                    for (BlockPos p : site.positions) h.assertTrue(off(home, p) >= PlayerHomes.BESIDE, "House " + (i + 1) + " keeps its distance: " + p.toShortString() + " is " + off(home, p) + " off");
                    Rebuild.hurry(level, site, 100_000);
                    // (What a village builds has beds and chests in it too.)
                    h.assertTrue(!PlayerHomes.near(level, new BoundingBox(site.center()).inflatedBy(4), 0), "and is nobody's home itself");
                    if (first == null) {
                        first = site;
                        // What stands is only made bigger where nobody has moved in beside it. (Asked before the village has other houses:
                        // it may put the next so close that there is no room for a bigger one, whoever lives where.)
                        ResourceLocation bigger = Projects.TOWN_HOUSES.getFirst();
                        h.assertTrue(Growth.upgradeFits(level, v, first.home(), bigger), "The first house could be made bigger");
                        BlockPos by = first.home().origin().offset(first.home().origin().getX() > bell.getX() ? 18 : -18, 0, 0);
                        BoundingBox second = PlayerHomesTestSupport.house(level, by.atY(bell.getY() + 12));
                        try { h.assertTrue(!Growth.upgradeFits(level, v, first.home(), bigger), "not once somebody lives next door"); }
                        finally { PlayerHomesTestSupport.clear(level, second); }
                        h.assertTrue(Growth.upgradeFits(level, v, first.home(), bigger), "and again once they have gone");
                    }
                    List<BlockPos> path = Paths.route(level, bell, site.home());
                    for (BlockPos p : path) h.assertTrue(off(home, p) > 3, "Its path goes round: " + p.toShortString() + " is " + off(home, p) + " off");
                }

                Projects.Board board = Projects.site(level, bell);
                h.assertTrue(board != null && off(home, board.origin()) > PlayerHomes.STEP, "The board stands clear of it: " + board);
                h.assertTrue(Markets.open(level, v, Projects.Tier.TOWN) && v.market().stalls().size() == 4, "Market day has its four stalls");
                for (BlockPos stall : v.market().stalls()) h.assertTrue(off(home, stall) > PlayerHomes.STEP, "None at their door: " + stall.toShortString());
                Markets.close(level, v, false);
                Statues.Statue statue = Statues.commission(v, hero);
                h.assertTrue(Statues.raise(level, v, statue, false) && off(home, statue.foot()) > PlayerHomes.STEP, "Nor a statue: " + statue.foot());

                // Somebody all round the bell, right to the end of the village: nothing is built, and nothing breaks.
                PlayerHomes.Near everywhere = new PlayerHomes.Near(List.of(new BoundingBox(bell).inflatedBy(Villages.FURTHEST)));
                h.assertTrue(Growth.spot(level, bell, level.getStructureManager().getOrCreate(small), Rotation.NONE, everywhere) == null, "No room at all");
                h.succeed();
            } finally {
                var v = VillageMemory.of(level, bell);
                Markets.close(level, v, false);
                for (var figure : level.getEntitiesOfClass(HeroStatue.class, new AABB(bell).inflate(20))) figure.discard();
                for (Villager x : level.getEntitiesOfClass(Villager.class, new AABB(bell).inflate(R, 30, R))) x.discard();
                for (WanderingTrader x : level.getEntitiesOfClass(WanderingTrader.class, new AABB(bell).inflate(R, 30, R))) x.discard();
                for (Rebuild.Site s : Rebuild.all(level)) if (s.bell().equals(bell)) Rebuild.drop(level, s);
                if (home != null) PlayerHomesTestSupport.clear(level, home);
                for (BlockPos p : BlockPos.betweenClosed(center.offset(-R, -3, -R), center.offset(R, 19, R))) if (!level.getBlockState(p).isAir()) level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
                VillageMemory.forget(level, bell);
                for (ChunkPos c : held) level.setChunkForced(c.x, c.z, false);
            }
        });
    }
}

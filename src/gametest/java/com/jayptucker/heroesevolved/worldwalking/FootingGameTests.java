package com.jayptucker.heroesevolved.worldwalking;

import com.jayptucker.heroesevolved.duplication.DupFixtures;
import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

import static com.jayptucker.heroesevolved.worldwalking.Shards.SHARDS;
import static com.jayptucker.heroesevolved.worldwalking.WorldwalkingGeometry.*;


/**
 * Nobody Worldwalking moves ends up under the world, inside its ground or over nothing ({@link Footing}). A test world is
 * four blocks of ground with the void under it, which is just what the first bearer to fall out of theirs had for an old
 * land. A test's player isn't moved by a client, so {@link Body} works its steps out as one would: gravity, a push, and
 * what stops it. Each test has stretches of the open plain to itself ({@link #plain}), to dig and build in.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class FootingGameTests {
    private static NewHero hero(GameTestHelper h, String... nodes) {
        String[] ids = new String[nodes.length];
        for (int i = 0; i < nodes.length; i++) ids[i] = "worldwalking_" + nodes[i];
        NewHero hero = new NewHero(h, NewPowers.WORLDWALKING, 12, ids);
        SHARDS.fill(hero.p);
        Heartbeat.next(hero.p, 100_000);
        return hero;
    }

    /** Moves a body as its own client would, a tick at a time. */
    private static final class Body {
        final ServerPlayer p;
        double fall = -.0784, lowest;
        Body(ServerPlayer p) { this.p = p; lowest = p.getY(); }
        void tick(Vec3 push) {
            p.move(MoverType.SELF, new Vec3(push.x, fall, push.z));
            fall = p.verticalCollision ? -.0784 : (fall - .08) * .98;
            lowest = Math.min(lowest, p.getY());
        }
    }
    private static final Vec3 EAST = new Vec3(.2, 0, 0);

    // ---- The plain

    /** The stretches the running test keeps loaded. Each test here has a batch of its own, so the next one's first lets the last one's go. */
    private static final java.util.List<ChunkPos> HELD = new java.util.ArrayList<>();
    private static GameTestHelper holder;

    /** A stretch of the plain far from every arena, 96 blocks across and kept loaded: the block over its grass, in the middle. */
    private static BlockPos plain(GameTestHelper h, int which) {
        ServerLevel level = h.getLevel();
        if (holder != h) { for (ChunkPos c : HELD) level.setChunkForced(c.x, c.z, false); HELD.clear(); holder = h; }
        BlockPos at = new BlockPos(6008 + which * 160, 0, 9000);
        ChunkPos mid = new ChunkPos(at);
        for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) { HELD.add(new ChunkPos(mid.x + x, mid.z + z)); level.setChunkForced(mid.x + x, mid.z + z, true); level.getChunk(mid.x + x, mid.z + z); }
        return at.atY(level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX(), at.getZ()));
    }
    private static void fill(GameTestHelper h, BlockPos from, BlockPos to, BlockState state) {
        for (BlockPos at : BlockPos.betweenClosed(from, to)) h.getLevel().setBlock(at, state, 2 | 16);
    }
    /** All of the ground there gone, down to the void. */
    private static void hole(GameTestHelper h, BlockPos on, int x0, int x1, int z) {
        fill(h, on.offset(x0, 0, -z).atY(h.getLevel().getMinBuildHeight()), on.offset(x1, 0, z), Blocks.AIR.defaultBlockState());
    }
    private static void stand(NewHero hero, BlockPos at) { hero.p.setPos(Vec3.atBottomCenterOf(at)); hero.p.setOnGround(true); }

    private static void safe(NewHero hero, Vec3 from) {
        ServerPlayer p = hero.p;
        String where = p.position().subtract(from) + " from where they went in (y " + p.getY() + ")";
        hero.ok(!Walk.walking(p), "The walk is over");
        hero.ok(p.getY() >= p.level().getMinBuildHeight(), "They are in the world: " + where);
        hero.ok(p.level().noCollision(p), "not in its ground: " + where);
        hero.ok(Footing.under(p, p.position()) != null, "nor over the void: " + where);
    }

    // ---- A walk in the old land

    /** Down the hill from where the grounds were lined up, the old land's four blocks are over their head and there is nothing under it: what the first of them fell through. */
    @GameTest(template = "rewind_empty", batch = "worldwalking.footing.under", timeoutTicks = 200)
    public static void aWalkBegunUnderTheOldLandComesUpOntoIt(GameTestHelper h) {
        NewHero hero = hero(h), friend = hero(h);
        BlockPos here = plain(h, 0), old = plain(h, 1);
        stand(hero, here); stand(friend, here.north());
        Vec3 from = hero.p.position();
        Body body = new Body(hero.p), other = new Body(friend.p);
        hero.check(() -> {
            // Its surface is five blocks higher than they stand.
            OldLand.lay(hero.p, h.getLevel(), old.subtract(here.above(5)));
            hero.ok(OldLand.snapshot(hero.p, here) != null, "The old land is known");
            hero.ok(Walk.start(hero.p, List.of(friend.p)) && Walk.walking(friend.p), "They go in: " + hero.told);
        });
        for (int i = 1; i <= WALK_TICKS + 4; i++) hero.after(i, () -> { body.tick(EAST); other.tick(EAST); });
        hero.after(WALK_TICKS / 2, () -> hero.ok(Walk.walking(hero.p) && Math.abs(hero.p.getY() - from.y - 5) < .01 && Math.abs(friend.p.getY() - from.y - 5) < .01,
                "They walk on its surface: " + (hero.p.getY() - from.y) + " and " + (friend.p.getY() - from.y)));

        hero.finish(WALK_TICKS + 40, () -> {
            for (NewHero one : List.of(hero, friend)) safe(one, from);
            hero.ok(body.lowest > from.y - .1 && other.lowest > from.y - .1, "and they fell nowhere: lowest " + (body.lowest - from.y) + ", " + (other.lowest - from.y));
            hero.ok(hero.p.getX() > from.x + 15, "They came out where they had walked to: " + hero.p.position().subtract(from));
            friend.clean();
        });
    }

    /** A Duplicator beside them is taken along unasked, and while another of them stands out here the walk doesn't end; folded in, it does. */
    @GameTest(template = "rewind_empty", batch = "worldwalking.footing.held", timeoutTicks = 420)
    public static void aDuplicatorsOtherSelfHoldsTheirPlace(GameTestHelper h) {
        NewHero hero = hero(h), dup = new NewHero(h, NewPowers.DUPLICATION, 10);
        BlockPos here = plain(h, 3), old = plain(h, 4);
        stand(hero, here); stand(dup, here.north());
        LivingEntity[] out = {null};
        hero.check(() -> {
            hero.ally(dup);
            out[0] = DupFixtures.posted(dup, Vec3.atBottomCenterOf(here.north(3)));
            OldLand.lay(hero.p, h.getLevel(), old.subtract(here));
            hero.ok(OldLand.snapshot(hero.p, here) != null, "The old land is known");
            hero.ok(Walk.start(hero.p, List.of()) && Walk.walking(dup.p), "They go in, and the friend with them: " + hero.told);
        });
        hero.after(WALK_TICKS + 60, () -> {
            hero.ok(Walk.walking(hero.p) && Walk.walking(dup.p), "Long over, if nobody were holding on");
            hero.ok(DupFixtures.knows(hero, NewPowers.WORLDWALKING, "hold_my_place") && DupFixtures.knows(dup, NewPowers.DUPLICATION, "hold_my_place"), "Both are told");
            out[0].discard();
        });
        hero.finish(WALK_TICKS + 60 + 140, () -> { hero.ok(!Walk.walking(hero.p) && !Walk.walking(dup.p), "Nobody out here, and it ends"); dup.clean(); });
    }

    /** With none of it to stand on anywhere near, they don't go in: the two grounds are lined up again. With a seam open on it they can't be. */
    @GameTest(template = "rewind_empty", batch = "worldwalking.footing.none", timeoutTicks = 60)
    public static void nobodyWalksWhereThereIsNoOldGround(GameTestHelper h) {
        NewHero hero = hero(h);
        BlockPos old = plain(h, 2);
        hole(h, old, -34, 34, 34);
        Vec3 from = hero.p.position();
        hero.check(() -> {
            BlockPos offset = old.subtract(hero.p.blockPosition());
            OldLand.lay(hero.p, h.getLevel(), offset);
            Seams.Seam seam = Seams.open(hero.p, from.add(0, 1.2, 3), new Vec3(0, 1, 0), 2, .5, false, -1, 40);
            hero.ok(!Walk.start(hero.p, List.of()) && !Walk.walking(hero.p), "Nothing under them, so they stay");
            hero.ok(hero.told.equals(Component.translatable("worldwalking.heroesevolved.no_footing").getString()) && offset.equals(OldLand.offset(hero.p)), "and are told why; the open seam keeps its view: " + hero.told);
            Seams.shut(seam, false);
            hero.ok(!Walk.start(hero.p, List.of()), "Still nothing");
            hero.ok(hero.told.equals(Component.translatable("worldwalking.heroesevolved.not_yet").getString()) && OldLand.offset(hero.p) == null, "but it is being found again: " + hero.told);
            hero.ok(hero.p.position().equals(from), "They haven't moved");
        });
        hero.finish(2, () -> {});
    }

    /** An island of the old End, or a hole somebody dug to the void: past its edge the walk lets go of them, a few blocks down and not a hundred. */
    @GameTest(template = "rewind_empty", batch = "worldwalking.footing.edge", timeoutTicks = 200)
    public static void aWalkOffTheEdgeOfTheOldLandEnds(GameTestHelper h) {
        NewHero hero = hero(h);
        BlockPos here = plain(h, 3), old = plain(h, 4);
        hole(h, old, 5, 40, 34);
        // A gap to jump first: two blocks of nothing, and ground again.
        hole(h, old, 2, 2, 34);
        // This world's own ground is far lower.
        fill(h, here.offset(-3, 30, -3), here.offset(20, 30, 3), Blocks.STONE.defaultBlockState());
        stand(hero, here.above(31));
        Vec3 from = hero.p.position();
        Body body = new Body(hero.p);
        double[] over = {Double.NaN};
        hero.check(() -> {
            OldLand.lay(hero.p, h.getLevel(), old.subtract(here.above(31)));
            hero.ok(Walk.start(hero.p, List.of()), "They go in: " + hero.told);
        });
        for (int i = 1; i <= 60; i++) hero.after(i, () -> {
            if (Walk.walking(hero.p)) { if (hero.p.getX() > from.x + 1 && hero.p.getX() < from.x + 1.25) body.fall = .42; body.tick(EAST); if (hero.p.getX() > from.x + 4) over[0] = hero.p.getX() - from.x; }
        });
        hero.finish(62, () -> {
            safe(hero, from);
            hero.ok(over[0] > 4, "The gap was jumped, so the walk outlasted it: " + over[0]);
            hero.ok(body.lowest > from.y - 9, "It let go of them soon: " + (body.lowest - from.y));
            hero.ok(hero.p.getY() >= from.y - .01, "and left them on this world's ground: " + hero.p.position().subtract(from));
        });
    }

    /** What the End is made of: there was ground over there, and here there is none. With nowhere near to come back to, they are back where they went in. */
    @GameTest(template = "rewind_empty", batch = "worldwalking.footing.void", timeoutTicks = 200)
    public static void aWalkThatEndsOverTheVoidGoesBack(GameTestHelper h) {
        NewHero hero = hero(h);
        BlockPos here = plain(h, 5), old = plain(h, 6);
        hole(h, here, 3, 45, 34);
        stand(hero, here);
        Vec3 from = hero.p.position();
        Body body = new Body(hero.p);
        hero.check(() -> {
            OldLand.lay(hero.p, h.getLevel(), old.subtract(here));
            hero.ok(Walk.start(hero.p, List.of()), "They go in: " + hero.told);
        });
        for (int i = 1; i <= WALK_TICKS + 20; i++) hero.after(i, () -> body.tick(Walk.walking(hero.p) ? EAST : Vec3.ZERO));
        hero.after(WALK_TICKS - 4, () -> hero.ok(Walk.walking(hero.p) && hero.p.getX() > from.x + 15 && Math.abs(hero.p.getY() - from.y) < .01, "They walk out over the void on the old ground: " + hero.p.position().subtract(from)));
        hero.finish(WALK_TICKS + 24, () -> { safe(hero, from); hero.ok(hero.p.position().distanceTo(from) < .1, "They stand where they went in: " + hero.p.position().subtract(from)); });
    }

    /** Ended in the middle of a hill they are put out of its side if that is near, or else back; and so is whoever the world stops under, or who was saved in there. */
    @GameTest(template = "rewind_empty", batch = "worldwalking.footing.hill", timeoutTicks = 60)
    public static void aWalkThatEndsInsideAHillPutsThemOutOfIt(GameTestHelper h) {
        NewHero hero = hero(h);
        BlockPos here = plain(h, 7), old = plain(h, 8);
        fill(h, here.offset(4, 0, -10), here.offset(24, 34, 10), Blocks.STONE.defaultBlockState());
        // A pocket in the heart of it is room, and no place to be left in.
        fill(h, here.offset(15, 0, 0), here.offset(15, 1, 0), Blocks.AIR.defaultBlockState());
        stand(hero, here);
        Vec3 from = hero.p.position();
        hero.check(() -> {
            OldLand.lay(hero.p, h.getLevel(), old.subtract(here));
            hero.ok(Walk.start(hero.p, List.of()), "They go in: " + hero.told);
            hero.p.setPos(from.add(6, 0, 0));
            Walk.stop(hero.p);
            safe(hero, from);
            hero.ok(hero.p.getX() > from.x + 2 && hero.p.getX() < from.x + 4, "Out of the near side: " + hero.p.position().subtract(from));

            stand(hero, here);
            hero.ok(Walk.start(hero.p, List.of()), "Again: " + hero.told);
            hero.p.setPos(from.add(13, 0, 0));
            Walk.stop(hero.p);
            safe(hero, from);
            hero.ok(hero.p.position().distanceTo(from) < .1, "Too deep in it: back where they went in: " + hero.p.position().subtract(from));

            hero.ok(Walk.start(hero.p, List.of()), "Again: " + hero.told);
            hero.p.setPos(from.add(13, 0, 0));
            var saved = hero.p.getPersistentData().copy();
            Walk.clear();
            safe(hero, from);
            hero.ok(hero.p.position().distanceTo(from) < .1, "The world stopped: they are back before they are saved: " + hero.p.position().subtract(from));

            // A crash: saved in there, and it is known where they went in.
            hero.p.getPersistentData().merge(saved);
            hero.p.setPos(from.add(13, 0, 0));
            Walk.repair(hero.p);
            safe(hero, from);
            hero.ok(hero.p.position().distanceTo(from) < .1, "They log in: " + hero.p.position().subtract(from));
            hero.p.setPos(from.add(-5, 0, 0));
            Walk.repair(hero.p);
            hero.ok(hero.p.getX() < from.x - 4, "It is done once");
        });
        hero.finish(2, () -> {});
    }

    /** Under the whole of this world, however they got there, is never where a walk goes on or ends. */
    @GameTest(template = "rewind_empty", batch = "worldwalking.footing.below", timeoutTicks = 60)
    public static void aWalkNeverGoesOnUnderTheWorld(GameTestHelper h) {
        NewHero hero = hero(h);
        BlockPos here = plain(h, 9), old = plain(h, 10);
        stand(hero, here);
        Vec3 from = hero.p.position();
        hero.check(() -> {
            OldLand.lay(hero.p, h.getLevel(), old.subtract(here));
            hero.ok(Walk.start(hero.p, List.of()), "They go in: " + hero.told);
            hero.p.setPos(from.x, h.getLevel().getMinBuildHeight() - 6, from.z);
        });
        hero.finish(3, () -> safe(hero, from));
    }

    /** Ended on magma or beside lava they are put somewhere cooler; and nobody is let go of high over a pillar in a lake of it, to drift off it as they fall. */
    @GameTest(template = "rewind_empty", batch = "worldwalking.footing.lava", timeoutTicks = 60)
    public static void aWalkNeverEndsOverLava(GameTestHelper h) {
        NewHero hero = hero(h);
        BlockPos here = plain(h, 21), old = plain(h, 22);
        ServerLevel level = h.getLevel();
        fill(h, here.offset(8, -1, -14), here.offset(36, -1, 14), Blocks.LAVA.defaultBlockState());
        fill(h, here.offset(22, -1, 0), here.offset(22, 2, 0), Blocks.STONE.defaultBlockState());
        fill(h, here.offset(3, -1, -1), here.offset(5, -1, 1), Blocks.MAGMA_BLOCK.defaultBlockState());
        stand(hero, here);
        Vec3 from = hero.p.position();
        hero.check(() -> {
            OldLand.lay(hero.p, level, old.subtract(here));
            for (Vec3 end : List.of(new Vec3(4, 0, 0), new Vec3(7, 0, 0), new Vec3(21.4, 16, 0), new Vec3(16, 9, 0))) {
                stand(hero, here);
                hero.ok(Walk.start(hero.p, List.of()), "They go in: " + hero.told);
                hero.p.setPos(from.add(end));
                Walk.stop(hero.p);
                safe(hero, from);
                double x = hero.p.getX() - from.x;
                hero.ok(!Footing.under(hero.p, hero.p.position()).burns() && x < 7.6 && (x < 2.3 || x > 5.7), "Ended at " + end + " they are on cool ground, " + hero.p.position().subtract(from));
            }
        });
        hero.finish(2, () -> {});
    }

    /** This world's lava can't hurt a walker, and doesn't leave them burning when the walk is over; whoever went in on fire still is. */
    @GameTest(template = "rewind_empty", batch = "worldwalking.footing.fire", timeoutTicks = 60)
    public static void aWalkThroughLavaLeavesNobodyAlight(GameTestHelper h) {
        NewHero hero = hero(h);
        BlockPos here = plain(h, 19), old = plain(h, 20);
        stand(hero, here);
        hero.check(() -> {
            OldLand.lay(hero.p, h.getLevel(), old.subtract(here));
            float health = hero.p.getHealth();
            hero.ok(Walk.start(hero.p, List.of()), "They go in: " + hero.told);
            hero.p.lavaHurt();
            hero.ok(hero.p.getRemainingFireTicks() > 200, "The lava they stand in sets them alight");
            Walk.stop(hero.p);
            hero.ok(hero.p.getRemainingFireTicks() <= 0 && hero.p.getHealth() == health, "and it is out as they come back: " + hero.p.getRemainingFireTicks() + ", " + hero.p.getHealth());
            hero.p.setRemainingFireTicks(60);
            hero.ok(Walk.start(hero.p, List.of()), "Again, on fire: " + hero.told);
            hero.p.lavaHurt();
            Walk.stop(hero.p);
            hero.ok(hero.p.getRemainingFireTicks() == 60, "It is no way to put yourself out: " + hero.p.getRemainingFireTicks());
            hero.p.clearFire();
        });
        hero.finish(2, () -> {});
    }

    /** What stops a walker, holds them up and lets them step is what would if the old land were really there: the same course, once in the flesh and once behind the glass. */
    @GameTest(template = "rewind_empty", batch = "worldwalking.footing.course", timeoutTicks = 200)
    public static void theOldLandIsWalkedLikeAnyGround(GameTestHelper h) {
        NewHero real = hero(h), walker = hero(h);
        BlockPos here = plain(h, 11), old = plain(h, 12);
        BlockState[] course = {Blocks.STONE_SLAB.defaultBlockState(), Blocks.STONE.defaultBlockState(), Blocks.OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST), Blocks.DIRT_PATH.defaultBlockState(),
                Blocks.AIR.defaultBlockState(), Blocks.OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.WEST), Blocks.SNOW.defaultBlockState(), Blocks.SOUL_SAND.defaultBlockState(), Blocks.CARVED_PUMPKIN.defaultBlockState()};
        for (int i = 0; i < course.length; i++) fill(h, old.offset(2 + i, 0, -3), old.offset(2 + i, 0, 3), course[i]);
        fill(h, old.offset(8, 1, -3), old.offset(8, 1, 3), Blocks.STONE_SLAB.defaultBlockState());
        fill(h, old.offset(12, 0, -3), old.offset(12, 0, 8), Blocks.OAK_FENCE.defaultBlockState());
        // High over this world, where every block of it is air.
        stand(real, old); stand(walker, here.above(100));
        Vec3 a = real.p.position(), b = walker.p.position();
        Body one = new Body(real.p), two = new Body(walker.p);
        real.check(() -> {
            OldLand.lay(walker.p, h.getLevel(), old.subtract(here.above(100)));
            real.ok(Walk.start(walker.p, List.of()), "They go in: " + walker.told);
            real.p.setPos(a); walker.p.setPos(b);
        });
        for (int i = 1; i < WALK_TICKS - 2; i++) {
            int tick = i;
            Vec3 push = new Vec3(.17, 0, i % 40 < 20 ? .06 : -.05);
            real.after(i, () -> {
                for (Body body : List.of(one, two)) { if (body.p.horizontalCollision && body.p.onGround() && tick < 70) body.fall = .42; body.tick(push); }
                Vec3 apart = walker.p.position().subtract(b).subtract(real.p.position().subtract(a));
                real.ok(apart.length() < 1e-3, "Tick " + tick + ": the walker is " + apart + " from where the ground itself would have them, " + real.p.position().subtract(a));
            });
        }
        real.finish(WALK_TICKS + 4, () -> { real.ok(real.p.getX() > a.x + 9, "They got over most of it: " + real.p.position().subtract(a)); walker.clean(); });
    }

    // ---- Every other move

    /** A step crosses a gap, but never ends over nothing; a seam out there isn't gone through; and whoever is over the void already may move. */
    @GameTest(template = "rewind_empty", batch = "worldwalking.footing.steps", timeoutTicks = 60)
    public static void noStepOrSeamLeavesThemOverTheVoid(GameTestHelper h) {
        NewHero hero = hero(h);
        BlockPos here = plain(h, 13);
        hole(h, here, 3, 40, 34);
        hole(h, here, -3, -2, 34);
        stand(hero, here);
        Vec3 from = hero.p.position(), east = new Vec3(1, 0, 0);
        hero.check(() -> {
            Vec3 edge = StepAside.step(hero.p, east.scale(STEP)), across = StepAside.step(hero.p, east.scale(-STEP));
            hero.ok(Footing.under(hero.p, edge) != null && edge.x > from.x + 1 && edge.x < from.x + 2.6, "It stops short of the edge: " + edge.subtract(from));
            hero.ok(across.x < from.x - STEP + .3 && Footing.under(hero.p, across) != null, "and goes over a gap: " + across.subtract(from));
            hero.ok(StepAside.stand(hero.p, from.add(12, 1.2, 0), east) == null, "Nobody comes out of a seam hung over the void");
            Vec3 near = StepAside.stand(hero.p, from.add(3, 1.2, 0), east);
            hero.ok(near != null && near.x < from.x + 3, "One at the edge puts them on this side of it: " + near);
            hero.p.setPos(from.add(12, 0, 0));
            hero.ok(StepAside.step(hero.p, east.scale(STEP)).x > from.x + 12 + STEP - .3, "Falling already, a step is a step");
        });
        hero.finish(2, () -> {});
    }

    /** A door opens where there is still somewhere to stand, and takes nobody where there isn't: not over the void, into rock, or before that side is loaded. */
    @GameTest(template = "rewind_empty", batch = "worldwalking.footing.doors", timeoutTicks = 80)
    public static void aDoorNeedsSomewhereToStand(GameTestHelper h) {
        NewHero hero = hero(h);
        BlockPos gone = plain(h, 14), rock = plain(h, 15), good = plain(h, 16);
        hole(h, gone, -34, 34, 34);
        fill(h, rock.offset(-14, 0, -14), rock.offset(14, 18, 14), Blocks.STONE.defaultBlockState());
        // Not where they stood any more, but near it.
        fill(h, good.offset(-5, 0, -5), good.offset(5, 8, 5), Blocks.STONE.defaultBlockState());
        ServerLevel level = h.getLevel();
        Vec3 mouth = hero.p.position().add(0, 1.5, 4), up = new Vec3(0, 1, 0);
        Pillager foe = hero.foe(-3, 3, true);
        hero.check(() -> {
            for (BlockPos at : List.of(gone, rock)) {
                hero.ok(!Doors.open(hero.p, new Doors.Choice("test", Component.literal("there"), level.dimension(), at, 0, 0), mouth, up, DOOR_LENGTH, DOOR_WIDTH, DOOR_TICKS) && !Doors.any(hero.p), "No door to nowhere");
                hero.ok(hero.told.equals(Component.translatable("worldwalking.heroesevolved.door.nowhere").getString()), "and they are told: " + hero.told);
            }
            BlockPos stand = Doors.room(level, good);
            hero.ok(stand != null && level.getBlockState(stand).isAir() && !level.getBlockState(stand.below()).isAir(), "Walled in, there is room beside it: " + (stand == null ? null : stand.subtract(good)));
            Vec3 east = new Vec3(1, 0, 0);
            hero.ok(Doors.stand(foe, level, Vec3.atBottomCenterOf(gone).add(0, 1.5, 0), east) == null, "The ground went after it was cut: nobody is let through");
            hero.ok(Doors.stand(foe, level, Vec3.atBottomCenterOf(rock).add(0, 1.5, 0), east) == null, "nor into rock");
            hero.ok(Doors.stand(foe, level, Vec3.atBottomCenterOf(stand).add(0, 1.5, 0), east) != null, "but where there is ground they are");
        });
        hero.finish(2, () -> {});
    }

    /** What went into the old land's sky comes back to a good place though its own was filled in; and a player isn't thrown out over the void. */
    @GameTest(template = "rewind_empty", batch = "worldwalking.footing.exile", timeoutTicks = 60)
    public static void nobodyComesBackFromExileIntoAWall(GameTestHelper h) {
        NewHero hero = new NewHero(h, NewPowers.WORLDWALKING, 12, true), rival = new NewHero(h, NewPowers.AURORA, 12, true);
        SHARDS.fill(hero.p);
        Heartbeat.next(hero.p, 100_000);
        BlockPos here = plain(h, 17);
        hole(h, here, 8, 45, 34);
        stand(hero, here); stand(rival, here.offset(3, 0, 0));
        Pillager foe = hero.foe(-3, 0, true);
        hero.check(() -> {
            hero.pvp();
            BlockPos stood = foe.blockPosition();
            hero.ok(Exile.enter(hero.p, foe, new Vec3(0, 0, 1)), "It goes in");
            fill(h, stood.offset(-1, 0, -1), stood.offset(1, 2, 1), Blocks.STONE.defaultBlockState());
            Exile.out(Exile.of(hero.p).getFirst(), null, new Vec3(0, 0, -1));
            hero.ok(h.getLevel().noCollision(foe) && foe.position().distanceTo(Vec3.atBottomCenterOf(stood)) < 6, "Out beside what was built there: " + foe.position().subtract(Vec3.atBottomCenterOf(stood)));
            Seams.Seam out = Seams.open(hero.p, hero.p.position().add(25, 1.5, 0), new Vec3(0, 1, 0), 2.4, .8, false, -1, 40);
            hero.ok(Exile.enter(hero.p, rival.p, new Vec3(1, 0, 0)), "So does a rival");
            Exile.out(Exile.of(hero.p).getFirst(), out, new Vec3(1, 0, 0));
            hero.ok(Footing.under(rival.p, rival.p.position()) != null, "and doesn't come out over the void: " + rival.p.position().subtract(hero.p.position()));
        });
        hero.finish(2, rival::clean);
    }

    /** Ground borrowed under a low roof waits for whoever stands there, instead of closing on them. */
    @GameTest(template = "rewind_empty", batch = "worldwalking.footing.borrowed", timeoutTicks = 60)
    public static void borrowedGroundNeverClosesOnABody(GameTestHelper h) {
        NewHero hero = hero(h);
        BlockPos here = plain(h, 18), spot = here.offset(0, 0, 3);
        fill(h, spot.offset(-1, 2, -1), spot.offset(1, 2, 1), Blocks.STONE.defaultBlockState());
        stand(hero, here);
        Pillager foe = hero.foe(0, 3, true);
        hero.check(() -> {
            var stand = new BorrowedGround.Stand(hero.p, 30);
            stand.add(spot, Blocks.DIRT.defaultBlockState(), Vec3.atCenterOf(spot.below()), 2);
            stand.add(spot.east(), Blocks.DIRT.defaultBlockState(), Vec3.atCenterOf(spot.east().below()), 2);
            com.jayptucker.heroesevolved.newpower.Casts.start(stand);
        });
        hero.after(5, () -> {
            hero.ok(h.getLevel().getBlockState(spot).isAir() && h.getLevel().noCollision(foe), "It hasn't come up through them");
            hero.ok(h.getLevel().getBlockState(spot.east()).is(Blocks.DIRT), "though it has beside them");
            foe.setPos(foe.position().add(0, 0, 4));
        });
        hero.finish(9, () -> hero.ok(h.getLevel().getBlockState(spot).is(Blocks.DIRT), "They moved, and up it comes"));
    }
}

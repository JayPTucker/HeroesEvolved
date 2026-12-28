package com.jayptucker.heroesevolved.dungeon;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.item.LighthouseLensItem;
import com.jayptucker.heroesevolved.item.Relics;
import com.jayptucker.heroesevolved.keeper.KeeperAct;
import com.jayptucker.heroesevolved.keeper.KeeperFight;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.sunborn.Daylight;
import com.jayptucker.heroesevolved.village.VillageTickets;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.stream.StreamSupport;

import static com.jayptucker.heroesevolved.dungeon.LighthouseGeometry.*;

/**
 * The lighthouse with no sea (docs/the-lighthouse.md): that it is drawn to the numbers its fights read, that a floor wants its mirror and nobody
 * left, that its keeper sees what his light touches and nothing else, what opens him, and what he leaves. It stands in the test's flat Overworld,
 * far from every other test, and each test has a batch of its own ({@link FreighterGameTests}).
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class LighthouseGameTests {
    private LighthouseGameTests() {}
    private static final BlockPos ORIGIN = new BlockPos(5200, 60, 5200);

    private static ServerLevel level(GameTestHelper h) { return h.getLevel().getServer().overworld(); }
    private static void hold(ServerLevel level, boolean on) {
        for (int x = ORIGIN.getX() - CX - 16 >> 4; x <= ORIGIN.getX() - CX + LONG + 16 >> 4; x++)
            for (int z = ORIGIN.getZ() - CZ - 16 >> 4; z <= ORIGIN.getZ() - CZ + WIDE + 16 >> 4; z++) { level.setChunkForced(x, z, on); if (on) level.getChunk(x, z); }
    }
    /** (For the story's tests too, {@code reborn/ShipGameTests}.) */
    public static Run stand(GameTestHelper h) {
        clean(h);
        hold(level(h), true);
        return Dungeons.build(level(h), Dungeons.byName(Lighthouse.NAME), ORIGIN);
    }
    public static void clean(GameTestHelper h) {
        FreighterGameTests.clean(h);
        Dungeons.remove(h.getLevel().getServer(), Lighthouse.NAME);
        for (var e : StreamSupport.stream(level(h).getAllEntities().spliterator(), false).toList())
            if (e instanceof ItemEntity i && i.getItem().is(ModItems.LIGHTHOUSE_LENS.get())) i.discard();
        Relics.reset(h.getLevel().getServer(), Relics.Relic.LIGHTHOUSE_LENS);
        level(h).getDataStorage().set(DungeonData.NAME, new DungeonData());
        hold(level(h), false);
    }
    private static void then(GameTestHelper h, int after, Runnable step) {
        h.runAfterDelay(after, () -> { try { step.run(); } catch (Throwable t) { clean(h); throw t; } });
    }
    private static ServerPlayer player(Run run, Vec3 at) { return FreighterGameTests.player(run.level, at, ModAbilities.PYROKINESIS_ID); }
    /** On the lamp room's boards, {@code far} from the lamp, {@code angle} degrees round it. The posts stand at 45, 135, 225 and 315. */
    private static Vec3 up(Run run, double angle, double far) { return run.world(MX + Math.cos(Math.toRadians(angle)) * far, LAMP + 1, MZ + Math.sin(Math.toRadians(angle)) * far); }

    /** Every mark the fights read is there, once for each thing it is for; where anybody comes out there is room for them; and the only way in is the door. */
    @GameTest(template = "rewind_empty", batch = "lighthouse_plan", timeoutTicks = 400)
    public static void theTowerIsDrawnToTheNumbersItsFightsRead(GameTestHelper h) {
        Run run = stand(h);
        then(h, 2, () -> {
            for (int i = 0; i < 3; i++) for (String mark : List.of("mirror:", "lampmirror:", "rung:")) h.assertTrue(run.marked(mark + i).size() == 1, mark + i + ": " + run.marked(mark + i).size());
            for (int i = 0; i < CELLAR.length; i++) {
                h.assertTrue(!run.marked("burn:" + i).isEmpty(), "There is iron over cellar floor " + i);
                for (BlockPos at : run.marked("burn:" + i)) h.assertTrue(!run.level.getBlockState(at).isAir(), "and it is shut: " + at);
            }
            for (int i = 0; i <= 9; i++) h.assertTrue(run.marked("pod:" + i).size() == 1, "Pod " + i);
            for (String chest : List.of("hall", "bunks", "watch")) h.assertTrue(!run.marked("chest:" + chest).isEmpty(), "A chest in the " + chest);
            for (String log : List.of("keeper", "list")) h.assertTrue(!run.marked("log:" + log).isEmpty(), "Something to read: " + log);
            for (String spawn : List.of("hall", "bunks", "watch", "keeper")) {
                h.assertTrue(!run.marked("spawn:" + spawn).isEmpty(), "Somebody comes out in the " + spawn);
                for (BlockPos at : run.marked("spawn:" + spawn)) h.assertTrue(run.level.getBlockState(at).isAir() && run.level.getBlockState(at.above()).isAir() && !run.level.getBlockState(at.below()).isAir(), "with room to stand: " + spawn + " " + at);
            }
            Vec3 in = Lighthouse.inside(run);
            h.assertTrue(run.level.getBlockState(BlockPos.containing(in)).isAir() && run.level.getBlockState(BlockPos.containing(in).above()).isAir(), "The hall has a floor to stand on by its door");
            h.assertTrue(run.room(in) == HALL && !Lighthouse.under(run, in) && Lighthouse.under(run, Vec3.atBottomCenterOf(run.marked("pod:0").getFirst())), "Over the floor and under it are two places");
            for (int i = 0; i < ROOMS.size(); i++) for (var g : run.plan.gates(i)) {
                BlockState gate = run.level.getBlockState(run.world(g.minX(), g.minY(), g.minZ()));
                h.assertTrue(!gate.isAir(), "The way out of room " + i + " is shut");
                h.assertTrue(!run.level.setBlock(run.world(g.minX(), g.minY(), g.minZ()), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL), "and nobody breaks it");
            }
            clean(h);
            h.succeed();
        });
    }

    /** A floor is won by its mirror all the way round and nobody left on it, and neither will do alone. */
    @GameTest(template = "rewind_empty", batch = "lighthouse_floor", timeoutTicks = 400)
    public static void aFloorWantsItsMirrorAndNobodyLeft(GameTestHelper h) {
        Run run = stand(h);
        ServerPlayer p = player(run, Lighthouse.inside(run));
        then(h, 4, () -> p.setPos(Lighthouse.inside(run).add(2, 0, 0)));
        then(h, 12, () -> {
            h.assertTrue(run.fight() != null && Lighthouse.mirror(run, HALL) != null, "The hall wakes: " + run.fight());
            h.assertTrue(DungeonAdmin.mirror().contains("1 of 3"), "The console turns its mirror");
        });
        then(h, 20, () -> {
            h.assertTrue(run.open() == HALL && Lighthouse.turned(run) == 1, "Round, and they are still standing: it isn't won");
            for (EndbornEntity e : run.level.getEntitiesOfClass(EndbornEntity.class, new AABB(BlockPos.containing(run.world(MX, HOUSE[HALL] + 2, MZ))).inflate(14))) e.discard();
        });
        then(h, 26, () -> {
            h.assertTrue(run.open() == BUNKS, "Nobody left: it is won");
            var g = run.plan.gates(HALL).getFirst();
            h.assertTrue(run.level.getBlockState(run.world(g.minX(), g.minY(), g.minZ())).isAir(), "and its gate is up");
            clean(h);
            h.succeed();
        });
    }

    /** Gone with the ground they stood on, as when everybody has died and woken at home: nobody has beaten them, and the floor starts again. */
    @GameTest(template = "rewind_empty", batch = "lighthouse_unloaded", timeoutTicks = 400)
    public static void whoeverUnloadsWithAFloorIsNotBeaten(GameTestHelper h) {
        Run run = stand(h);
        String held = "dungeon:" + Lighthouse.NAME;
        ServerPlayer p = player(run, Lighthouse.inside(run));
        h.assertTrue(!VillageTickets.held(held), "Nobody holds it before it is fought");
        then(h, 4, () -> p.setPos(Lighthouse.inside(run).add(2, 0, 0)));
        Dungeon.Fight[] first = new Dungeon.Fight[1];
        then(h, 20, () -> {
            first[0] = run.fight();
            h.assertTrue(first[0] != null && VillageTickets.held(held), "The hall wakes, and is held for as long as it is fought");
            DungeonAdmin.mirror();
            List<EndbornEntity> foes = run.level.getEntitiesOfClass(EndbornEntity.class, new AABB(BlockPos.containing(run.world(MX, HOUSE[HALL] + 2, MZ))).inflate(14));
            h.assertTrue(!foes.isEmpty() && Lighthouse.turned(run) == 1, "Its mirror is round, and they are still up: " + foes.size());
            for (EndbornEntity e : foes) e.setRemoved(Entity.RemovalReason.UNLOADED_TO_CHUNK);
        });
        then(h, 26, () -> {
            h.assertTrue(run.open() == HALL && run.fight() != null && run.fight() != first[0], "It isn't won: it has begun again");
            h.assertTrue(Lighthouse.turned(run) == 0, "with its mirror to turn again");
            Dungeons.stopping(new ServerStoppingEvent(h.getLevel().getServer()));
            h.assertTrue(run.fight() == null && !VillageTickets.held(held), "A world that is shut leaves nothing of it running");
            clean(h);
            h.succeed();
        });
    }
    /** The same for its keeper: he is there again, and the lens is still his. */
    @GameTest(template = "rewind_empty", batch = "lighthouse_gone", timeoutTicks = 400)
    public static void aKeeperWhoUnloadsIsNotBeaten(GameTestHelper h) {
        Run run = stand(h);
        FreighterGameTests.skipTo(run, TOP);
        player(run, up(run, 45, 8));
        KeeperFight[] first = new KeeperFight[1];
        then(h, 6, () -> {
            first[0] = fight(h, run);
            first[0].wakes();
            // (What an earlier test let fall up here can come back with its chunk.)
            run.level.getEntitiesOfClass(ItemEntity.class, new AABB(BlockPos.containing(run.world(MX, LAMP + 2, MZ))).inflate(16)).forEach(Entity::discard);
            first[0].him().setRemoved(Entity.RemovalReason.UNLOADED_TO_CHUNK);
        });
        then(h, 12, () -> {
            h.assertTrue(run.open() == TOP && fight(h, run) != first[0] && !fight(h, run).him().isRemoved(), "He is up there again: " + run.open());
            h.assertTrue(run.level.getEntitiesOfClass(ItemEntity.class, new AABB(BlockPos.containing(run.world(MX, LAMP + 2, MZ))).inflate(16)).isEmpty(), "and has left nothing");
            clean(h);
            h.succeed();
        });
    }

    /** Chapter One's ship still stands when they come here: that she is far off says nothing about where they may be in this one. */
    @GameTest(template = "rewind_empty", batch = "lighthouse_ship", timeoutTicks = 400)
    public static void itIsClimbedWithTheShipStandingToo(GameTestHelper h) {
        Run run = stand(h);
        Dungeons.build(level(h), Dungeons.byName(Freighter.NAME), ORIGIN.offset(0, 0, 640));
        FreighterGameTests.skipTo(run, WATCH);
        ServerPlayer p = player(run, Lighthouse.inside(run));
        Vec3 up = Vec3.atBottomCenterOf(run.marked("spawn:bunks").getFirst());
        then(h, 4, () -> p.setPos(up));
        then(h, 12, () -> {
            h.assertTrue(p.position().distanceTo(up) < 3, "Up in the bunks, where they walked to: " + run.room(p.position()) + ", " + p.position().subtract(up));
            // (And past a gate that is shut they are still put back.)
            p.setPos(up(run, 45, 8));
        });
        then(h, 20, () -> {
            h.assertTrue(run.room(p.position()) != TOP && p.position().distanceTo(up) < 3, "Not past a shut gate: " + run.room(p.position()));
            clean(h);
            h.succeed();
        });
    }

    private static KeeperFight fight(GameTestHelper h, Run run) {
        KeeperFight f = KeeperFight.of(run);
        h.assertTrue(f != null, "He is up there: " + run.fight());
        return f;
    }

    /** A post hides whoever is behind it. Whoever the light is on he reaches for, exactly there; and once they have gone he has his arm in the boards. */
    @GameTest(template = "rewind_empty", batch = "lighthouse_sees", timeoutTicks = 500)
    public static void heSeesOnlyWhatHisLightTouches(GameTestHelper h) {
        Run run = stand(h);
        FreighterGameTests.skipTo(run, TOP);
        ServerPlayer hid = player(run, up(run, 45, 8));
        then(h, 6, () -> {
            KeeperFight f = fight(h, run);
            f.wakes();
            f.stands(up(run, 180, 7), 0, Math.toRadians(45), 0);
            hid.setHealth(20);
        });
        then(h, 40, () -> {
            KeeperFight f = fight(h, run);
            h.assertTrue(f.act().idle() && hid.getHealth() == 20, "Behind a post he hasn't seen them: " + f.act());
            hid.setPos(up(run, 0, 7));
            f.stands(up(run, 180, 7), 0, 0, 0);
        });
        then(h, 56, () -> {
            h.assertTrue(fight(h, run).act() == KeeperAct.REACH, "In the light he has: " + fight(h, run).act());
            hid.setPos(up(run, 280, 7));
        });
        then(h, 150, () -> h.assertTrue(hid.getHealth() == 20, "Whoever has gone isn't hit: " + hid.getHealth()));
        then(h, 152, () -> { hid.setPos(up(run, 0, 7)); fight(h, run).stands(up(run, 180, 7), 0, 0, 0); });
        // (By his own hand: nobody he has called up the light.)
        then(h, 175, () -> h.assertTrue(fight(h, run).act() == KeeperAct.REACH && hid.getHealth() == 20, "He has them again: " + fight(h, run).act()));
        then(h, 215, () -> {
            h.assertTrue(fight(h, run).act() == KeeperAct.CAUGHT && hid.getHealth() < 20, "and whoever stays is: " + fight(h, run).act() + ", " + hid.getHealth());
            clean(h);
            h.succeed();
        });
    }

    /** His own light, off a mirror, opens him; and he goes through his three parts, no blow taking him past one. */
    @GameTest(template = "rewind_empty", batch = "lighthouse_keeper", timeoutTicks = 2400)
    public static void aMirrorOpensHimAndHeLeavesTheLens(GameTestHelper h) {
        Run run = stand(h);
        FreighterGameTests.skipTo(run, TOP);
        ServerPlayer p = player(run, up(run, 100, 8));
        float[] plain = new float[1];
        then(h, 6, () -> {
            KeeperFight f = fight(h, run);
            f.wakes();
            f.stands(up(run, 180, 6), 0, Math.toRadians(250), 0);
            float was = f.him().getHealth();
            f.him().invulnerableTime = 0;
            f.him().hurt(p.damageSources().playerAttack(p), 4);
            plain[0] = was - f.him().getHealth();
            h.assertTrue(plain[0] > 0, "A blow counts");
        });
        // (He takes no notice of a mirror for his first three seconds.)
        then(h, 80, () -> {
            KeeperFight f = fight(h, run);
            Vec3 glass = f.lampMirror(0).position().subtract(f.middle());
            f.stands(up(run, 180, 6), 0, Math.atan2(glass.z, glass.x), 0);
            f.lampMirror(0).round(1);
        });
        then(h, 90, () -> {
            KeeperFight f = fight(h, run);
            h.assertTrue(f.act() == KeeperAct.FACE, "He sees his own face: " + f.act());
            float was = f.him().getHealth();
            f.him().invulnerableTime = 0;
            f.him().hurt(p.damageSources().playerAttack(p), 4);
            h.assertTrue(was - f.him().getHealth() > plain[0] * 1.8, "and is open: " + (was - f.him().getHealth()) + ", not " + plain[0]);
            for (int i = 0; i < 6; i++) { f.him().invulnerableTime = 0; f.him().hurt(p.damageSources().playerAttack(p), 5000); }
            h.assertTrue(f.him().getHealth() >= f.him().getMaxHealth() * .85F, "No blow takes much of him: " + f.him().getHealth() + " of " + f.him().getMaxHealth());
            f.nextPart();
            h.assertTrue(f.act() == KeeperAct.TAKES, "He lifts the lens out");
        });
        then(h, 220, () -> { h.assertTrue(fight(h, run).part() == 2, "The second part: " + fight(h, run).part()); fight(h, run).nextPart(); });
        then(h, 230, () -> {
            h.assertTrue(fight(h, run).part() == 3, "The third: he has put it out");
            fight(h, run).nextPart();
            h.assertTrue(fight(h, run).act() == KeeperAct.DOWN, "And it is morning");
        });
        h.onEachTick(() -> {
            if (run.open() <= TOP) return;
            boolean lies = run.level.getEntitiesOfClass(ItemEntity.class, new AABB(BlockPos.containing(run.world(MX, LAMP + 2, MZ))).inflate(16)).stream().anyMatch(i -> i.getItem().is(ModItems.LIGHTHOUSE_LENS.get()));
            if (!lies && !p.getInventory().contains(new ItemStack(ModItems.LIGHTHOUSE_LENS.get()))) return;
            h.assertTrue(Relics.mint(h.getLevel().getServer(), Relics.Relic.LIGHTHOUSE_LENS, "somebody else") == null, "There is only the one");
            clean(h);
            h.succeed();
        });
    }

    /** In Sunborn's hands it is a longer bar and a second one; in anybody else's it is a lamp. */
    @GameTest(template = "rewind_empty", batch = "lighthouse_lens", timeoutTicks = 100)
    public static void theLensIsASecondBarOfDaylight(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Vec3 at = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 2, 3)));
        ServerPlayer sun = FreighterGameTests.player(level, at, NewPowers.SUNBORN), other = player(level, at.add(1, 0, 0));
        try {
            ItemStack lens = new ItemStack(ModItems.LIGHTHOUSE_LENS.get()), theirs = lens.copy();
            sun.setItemInHand(InteractionHand.MAIN_HAND, lens);
            other.setItemInHand(InteractionHand.MAIN_HAND, theirs);
            h.assertTrue(LighthouseLensItem.stamina(sun) == LighthouseLensItem.STAMINA && LighthouseLensItem.stamina(other) == 0, "A longer bar for one of them");
            LighthouseLensItem.light(lens, 1);
            Daylight.DAYLIGHT.spend(sun, Daylight.DAYLIGHT.capacity(sun) * 2);
            double empty = Daylight.DAYLIGHT.of(sun);
            for (int i = 0; i < 40; i++) { sun.tickCount++; lens.inventoryTick(level, sun, 0, true); }
            h.assertTrue(Daylight.DAYLIGHT.of(sun) > empty + 1 && LighthouseLensItem.light(lens) < 1, "It pours back into them: " + Daylight.DAYLIGHT.of(sun) + ", " + LighthouseLensItem.light(lens));
            LighthouseLensItem.light(theirs, 1);
            for (int i = 0; i < 40; i++) { other.tickCount++; theirs.inventoryTick(level, other, 0, true); }
            h.assertTrue(LighthouseLensItem.light(theirs) == 1, "and into nobody else");
        } finally { FreighterGameTests.clean(h); }
        h.succeed();
    }
    private static ServerPlayer player(ServerLevel level, Vec3 at) { return FreighterGameTests.player(level, at, ModAbilities.PYROKINESIS_ID); }
}

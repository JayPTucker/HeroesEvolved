package com.jayptucker.heroesevolved.speed;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.FightingStyles;
import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.speed.SpeedMoves.Move;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Superspeed made again: whatever they run past comes with them, and when they stop it goes on. The five keys, six ways each, and the skills. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class SpeedReworkGameTests {
    /** The hero stands at (5, 2, 2) of it, facing the far side: 26 blocks of flat ground ahead. */
    private static final String T = "cryo_rework_arena";
    static NewHero hero(GameTestHelper h, int level, String... nodes) { return new NewHero(h, ModAbilities.SUPERSPEED_ID, level, nodes); }
    static boolean press(NewHero n, Move move, Press how) { return SpeedMoves.press(n.p, move, how); }
    static boolean hold(NewHero n, Move move) { Press.down(n.p, move.key); return press(n, move, Press.TAP); }
    static void let(NewHero n, Move move) { SpeedMoves.release(n.p, move); }
    /** One that can be moved: a mind, but nothing it wants to do with it. */
    static Pillager foe(NewHero n, double x, double z) { Pillager t = n.foe(x, z, false); t.removeAllGoals(g -> true); t.targetSelector.removeAllGoals(g -> true); return t; }
    static double z(NewHero n, LivingEntity e, double from) { return e.getZ() - from; }
    /** {@code ticks} of running, {@code step} blocks each, from tick {@code at} on. */
    static void run(NewHero n, int at, int ticks, double step) { run(n, at, ticks, new Vec3(0, 0, step)); }
    static void run(NewHero n, int at, int ticks, Vec3 step) {
        for (int i = 0; i < ticks; i++) {
            Runnable one = () -> { if (!SpeedService.active(n.p)) SpeedService.begin(n.p); n.p.setSprinting(true); n.p.setOnGround(true); n.p.setPos(n.p.position().add(step)); };
            if (at + i == 0) n.check(one); else n.after(at + i, one);
        }
    }
    static void wall(NewHero n, double z) {
        BlockPos at = BlockPos.containing(n.p.position().add(0, 0, z));
        for (int x = -3; x <= 3; x++) for (int y = 0; y < 4; y++) n.h.getLevel().setBlock(at.offset(x, y, 0), Blocks.STONE.defaultBlockState(), 2);
    }

    // ---- The rule
    @GameTest(template = T, batch = "speedwork.rule", timeoutTicks = 60)
    public static void whoeverTheyRunPastComesWithThem(GameTestHelper h) {
        NewHero n = hero(h, 1);
        Pillager near = foe(n, 1.4, 3), far = foe(n, 5, 3);
        double from = near.getZ();
        run(n, 0, 14, 1);
        n.finish(15, () -> {
            n.ok(Wake.carries(n.p, near), "It's in the wake");
            n.ok(z(n, near, from) > 4, "and it's come along: " + z(n, near, from));
            n.ok(NewHero.hurt(near) >= 1.9 && NewHero.hurt(near) < 4, "Being caught costs it a heart: " + NewHero.hurt(near));
            n.ok(!Wake.carries(n.p, far) && NewHero.hurt(far) == 0, "Somebody four blocks off isn't");
        });
    }

    /** Up and down the same ground: a full run goes further than the arena does. */
    @GameTest(template = T, batch = "speedwork.flatout", timeoutTicks = 60)
    public static void flatOutTheyreStillThere(GameTestHelper h) {
        NewHero n = hero(h, 20);
        Pillager t = foe(n, 1, 3);
        run(n, 0, 8, 2.8); run(n, 8, 8, -2.8); run(n, 16, 8, 2.8);
        n.finish(23, () -> {
            n.ok(Wake.carries(n.p, t), "It hasn't fallen out");
            n.ok(t.distanceTo(n.p) < 7, "or behind: " + t.distanceTo(n.p));
        });
    }
    @GameTest(template = T, batch = "speedwork.round", timeoutTicks = 60)
    public static void itGoesPastThemAndNotThroughThem(GameTestHelper h) {
        NewHero n = hero(h, 3);
        Pillager t = foe(n, .3, 3);
        double x = n.p.getX(); double[] beside = {-1}, last = {0, -9}; StringBuilder way = new StringBuilder();
        run(n, 0, 12, 1);
        n.after(12, () -> n.ok(press(n, Move.STOP, Press.TAP), "Stop"));
        // How far to one side of them it is as it draws level, between one tick and the next.
        for (int i = 12; i < 24; i++) n.after(i, () -> {
            double dx = t.getX() - n.p.getX(), dz = t.getZ() - n.p.getZ();
            way.append(String.format(" (%.2f, %.2f)", dx, dz));
            if (beside[0] < 0 && last[1] < 0 && dz >= 0) beside[0] = Math.abs(last[0] + (dx - last[0]) * -last[1] / (dz - last[1]));
            last[0] = dx; last[1] = dz;
        });
        n.finish(26, () -> {
            n.ok(beside[0] > .55, "Past one side of them: " + beside[0] + ", going" + way);
            n.ok(Math.abs(t.getX() - x) < 1, "and back on its line after: " + (t.getX() - x));
        });
    }

    @GameTest(template = T, batch = "speedwork.stop", timeoutTicks = 60)
    public static void theyStopAndItDoesnt(GameTestHelper h) {
        NewHero n = hero(h, 3);
        Pillager t = foe(n, 1, 3);
        run(n, 0, 12, 1);
        double[] at = new double[2];
        n.after(12, () -> { n.ok(press(n, Move.STOP, Press.TAP), "Stop"); at[0] = n.p.getZ(); at[1] = t.getZ(); });
        n.after(15, () -> { n.ok(Wake.size(n.p) == 0, "There's nobody behind them now"); n.ok(t.getDeltaMovement().z > .7, "It's still going: " + t.getDeltaMovement()); });
        n.finish(26, () -> { n.ok(t.getZ() > at[0] + 3, "On past them: " + (t.getZ() - at[0])); n.ok(!Wake.carries(n.p, t), "and it can't be juggled"); });
    }

    @GameTest(template = T, batch = "speedwork.wall", timeoutTicks = 60)
    public static void whatItHitsHurtsIt(GameTestHelper h) {
        NewHero n = hero(h, 3), m = hero(h, 3);
        m.p.setPos(m.p.position().add(12, 0, 0));
        Pillager open = foe(n, 1, 3), into = foe(m, 1, 3);
        n.check(() -> wall(m, 17));
        run(n, 0, 12, 1); run(m, 0, 12, 1);
        n.after(12, () -> { press(n, Move.STOP, Press.TAP); press(m, Move.STOP, Press.TAP); });
        n.finish(32, () -> {
            float a = NewHero.hurt(open), b = NewHero.hurt(into);
            m.clean();
            n.ok(b > a + 3, "A wall's worth more than the open: " + b + " against " + a);
            n.ok(a > 3 && b < 16, "4 and their tier, and half as much again: " + a + ", " + b);
        });
    }

    @GameTest(template = T, batch = "speedwork.feet", timeoutTicks = 110)
    public static void aFoeFindsItsFeetAfterThreeSeconds(GameTestHelper h) {
        NewHero n = hero(h, 1);
        Pillager t = foe(n, 1, 2);
        // Back and forth, so there's room.
        for (int lap = 0; lap < 9; lap++) run(n, lap * 9, 9, lap % 2 == 0 ? 1 : -1);
        n.after(40, () -> n.ok(Wake.carries(n.p, t), "Two seconds, and it's still off its feet"));
        n.finish(66, () -> n.ok(!Wake.carries(n.p, t), "Three, and it isn't"));
    }

    @GameTest(template = T, batch = "speedwork.sparks", timeoutTicks = 60)
    public static void moreThanTheySparkForSlowsThemDown(GameTestHelper h) {
        NewHero n = hero(h, 1), ten = hero(h, 10), twenty = hero(h, 20);
        for (int i = 0; i < 5; i++) foe(n, i % 2 == 0 ? 1 : -1, 2 + i);
        n.check(() -> {
            n.ok(Sparks.SPARKS.capacity(n.p) == 3 && Sparks.SPARKS.capacity(ten.p) == 5 && Sparks.SPARKS.capacity(twenty.p) == 7, "Three sparks, five, seven");
            ten.clean(); twenty.clean();
        });
        run(n, 0, 12, 1);
        n.finish(13, () -> { n.ok(Wake.load(n.p) == 5, "Five of them: " + Wake.load(n.p)); n.ok(Math.abs(Wake.drag(n.p) - .8) < .01, "Two past what's easy is a fifth off their pace: " + Wake.drag(n.p)); });
    }

    @GameTest(template = T, batch = "speedwork.friends", timeoutTicks = 60)
    public static void aFriendComesIfTheyAskAndAVillagerNever(GameTestHelper h) {
        NewHero n = hero(h, 1), friend = new NewHero(h, ModAbilities.SUPERSPEED_ID, 1, true);
        Villager v = EntityType.VILLAGER.create(h.getLevel());
        n.check(() -> {
            friend.ally(n);
            friend.p.setPos(n.p.position().add(1, 0, 3));
            v.setNoAi(false); v.setPos(n.p.position().add(-1, 0, 3)); n.add(v);
        });
        run(n, 0, 6, 1);
        n.after(6, () -> { boolean any = Wake.carries(n.p, friend.p); if (any) friend.clean(); n.ok(!any, "Not unless they ask"); friend.p.setPos(n.p.position().add(1, 0, 2)); friend.p.setShiftKeyDown(true); });
        run(n, 7, 4, 1);
        n.finish(12, () -> { boolean asked = Wake.carries(n.p, friend.p); friend.clean(); n.ok(asked, "Sneaking's asking"); n.ok(!Wake.carries(n.p, v) && v.getHealth() == v.getMaxHealth(), "Nobody's villager"); });
    }

    @GameTest(template = T, batch = "speedwork.things", timeoutTicks = 60)
    public static void arrowsAndItemsComeTooAndLostPropertyPocketsThem(GameTestHelper h) {
        NewHero n = hero(h, 10, SpeedSkills.LOST_PROPERTY);
        ItemEntity gem = new ItemEntity(h.getLevel(), 0, 0, 0, new ItemStack(Items.DIAMOND, 3));
        n.check(() -> { gem.setPos(n.p.position().add(1, .2, 4)); gem.setDeltaMovement(Vec3.ZERO); gem.setNeverPickUp(); n.add(gem); });
        run(n, 0, 12, 1);
        n.after(12, () -> { n.ok(Wake.carries(n.p, gem), "It's coming along"); press(n, Move.STOP, Press.TAP); });
        n.finish(16, () -> { n.ok(n.p.getInventory().countItem(Items.DIAMOND) == 3, "In their pockets when they stop: " + n.p.getInventory().countItem(Items.DIAMOND)); });
    }

    @GameTest(template = T, batch = "speedwork.solid", timeoutTicks = 60)
    public static void nothingsDraggedThroughAWall(GameTestHelper h) {
        NewHero n = hero(h, 5);
        Pillager t = foe(n, 0, 2);
        BlockPos[] block = new BlockPos[1];
        run(n, 0, 5, 1);
        // They're round the corner of it already; it isn't.
        n.after(5, () -> { n.ok(Wake.carries(n.p, t), "It's in the wake"); block[0] = BlockPos.containing(t.position()).offset(0, 0, 1);
            for (int x = -4; x <= 4; x++) for (int y = 0; y < 5; y++) h.getLevel().setBlock(block[0].offset(x, y, 0), Blocks.STONE.defaultBlockState(), 2); });
        run(n, 6, 12, 1);
        n.finish(24, () -> { n.ok(t.getZ() < block[0].getZ() + .2, "It didn't come through: " + t.getZ() + ", " + block[0].getZ()); n.ok(!Wake.carries(n.p, t), "and the wake's gone on without it"); });
    }

    // ---- Accelerate
    @GameTest(template = T, batch = "speedwork.run", timeoutTicks = 60)
    public static void theRunSixWays(GameTestHelper h) {
        NewHero n = hero(h, 5);
        Vec3 from = n.p.position();
        n.check(() -> { n.ok(press(n, Move.RUN, Press.TAP) && SpeedService.active(n.p), "On"); n.ok(press(n, Move.RUN, Press.TAP) && !SpeedService.active(n.p), "Off"); });
        n.after(2, () -> { n.p.setOnGround(false); n.look(n.p.getEyePosition().add(0, 2, 5)); double was = n.p.getY(); n.ok(press(n, Move.RUN, Press.AIR), "Off the air"); n.ok(n.p.position().distanceTo(from) > 4 && n.p.getY() > was + 1, "Eight blocks, whichever way: " + n.p.position().subtract(from)); n.ok(Runs.kicked(n.p), "Once"); });
        n.after(4, () -> { n.p.setPos(from); n.p.setXRot(0); n.p.setYRot(0); n.p.setOnGround(true); n.ok(press(n, Move.RUN, Press.SNEAK) && Runs.hushed(n.p), "Quiet feet"); n.ok(press(n, Move.RUN, Press.TAP) && !Runs.hushed(n.p), "and not"); });
        n.after(6, () -> { n.p.setPos(from); Vec3 was = n.p.position(); n.ok(press(n, Move.RUN, Press.SPRINT), "A swerve"); n.ok(Math.abs(n.p.getX() - was.x) > 3, "To the side: " + n.p.position().subtract(was)); });
        n.finish(9, () -> { n.p.setPos(from); n.ok(press(n, Move.RUN, Press.DODGE), "Gone"); n.ok(n.p.getZ() - from.z > 4, "Six blocks off: " + (n.p.getZ() - from.z)); });
    }
    @GameTest(template = T, batch = "speedwork.wind", timeoutTicks = 60)
    public static void woundUpOnTheSpotTheyreOffAtFullPace(GameTestHelper h) {
        NewHero n = hero(h, 5);
        Vec3 from = n.p.position();
        Pillager t = foe(n, 1, 4);
        n.check(() -> n.ok(hold(n, Move.RUN), "Down"));
        n.after(15, () -> { n.ok(Runs.winding(n.p), "Winding up"); n.ok(n.p.position().distanceTo(from) < .5, "on the spot"); });
        n.finish(32, () -> { n.ok(n.p.getZ() - from.z > 6, "and off: " + (n.p.getZ() - from.z)); n.ok(SpeedService.momentum(n.p) >= 90, "Flat out"); n.ok(Wake.carries(n.p, t) || NewHero.hurt(t) > 0, "Whoever was on the way's come too"); });
    }
    @GameTest(template = T, batch = "speedwork.fuse", timeoutTicks = 40)
    public static void shortFuseIsFlatOutFromNothing(GameTestHelper h) {
        NewHero n = hero(h, 10, SpeedSkills.SHORT_FUSE);
        n.check(() -> press(n, Move.RUN, Press.TAP));
        n.finish(4, () -> { press(n, Move.RUN, Press.TAP); n.ok(SpeedService.active(n.p) && SpeedService.momentum(n.p) == 100, "Twice, quickly: " + SpeedService.momentum(n.p)); });
    }

    // ---- Blitz
    @GameTest(template = T, batch = "speedwork.blitz", timeoutTicks = 60)
    public static void straightThroughOneAndItsTheirs(GameTestHelper h) {
        NewHero n = hero(h, 1);
        Pillager t = foe(n, 0, 8);
        n.check(() -> { n.ok(press(n, Move.BLITZ, Press.TAP), "Through it"); n.ok(n.p.getZ() > t.getZ() + 1, "and out the other side"); n.ok(Math.abs(NewHero.hurt(t) - 5) < .6, "4 and their tier: " + NewHero.hurt(t)); });
        n.finish(3, () -> n.ok(Wake.carries(n.p, t), "It's in the wake"));
    }
    @GameTest(template = T, batch = "speedwork.line", timeoutTicks = 80)
    public static void heldItsTheNextAndTheNext(GameTestHelper h) {
        NewHero n = hero(h, 5);
        Pillager[] t = {foe(n, 0, 6), foe(n, 3, 10), foe(n, -2, 14), foe(n, 1, 18)};
        n.check(() -> n.ok(hold(n, Move.BLITZ), "The first"));
        n.finish(24, () -> { int hit = 0; for (Pillager x : t) if (NewHero.hurt(x) > 4) hit++; n.ok(hit == 4, "All four: " + hit); n.ok(Wake.size(n.p) >= 3, "and they all come: " + Wake.size(n.p)); });
    }
    @GameTest(template = T, batch = "speedwork.others", timeoutTicks = 60)
    public static void theRestOfBlitz(GameTestHelper h) {
        NewHero n = hero(h, 5);
        Vec3 from = n.p.position();
        Pillager under = foe(n, 0, 9), armed = foe(n, 8, 6);
        armed.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        n.check(() -> { n.lift(3); n.look(under.position()); n.ok(press(n, Move.BLITZ, Press.AIR), "Down into it"); });
        n.after(12, () -> { n.ok(NewHero.hurt(under) > 6, "and it felt it: " + NewHero.hurt(under)); under.discard(); n.p.setPos(from.add(8, 0, 0)); n.look(armed.getEyePosition()); n.ok(press(n, Move.BLITZ, Press.SNEAK), "On the way by"); });
        n.after(16, () -> { n.ok(armed.getMainHandItem().isEmpty() && n.p.getInventory().countItem(Items.IRON_SWORD) == 1, "They've got its sword"); n.p.setPos(from.add(8, 0, 0)); Press.dodge(n.p, armed); n.ok(press(n, Move.BLITZ, Press.DODGE), "Once round it"); });
        n.finish(18, () -> { n.p.setXRot(0); n.ok(press(n, Move.BLITZ, Press.SPRINT), "A shoulder"); });
    }
    @GameTest(template = T, batch = "speedwork.evolved", timeoutTicks = 60)
    public static void shuntGetsTheNextOneAsWell(GameTestHelper h) {
        NewHero n = hero(h, 10, SpeedSkills.SHUNT);
        Pillager a = foe(n, 0, 6), b = foe(n, 0, 9.5);
        n.check(() -> press(n, Move.BLITZ, Press.TAP));
        n.finish(4, () -> { n.ok(NewHero.hurt(b) > 3, "Knocked into it: " + NewHero.hurt(b)); n.ok(Wake.carries(n.p, a) && Wake.carries(n.p, b), "and then they've got both"); });
    }

    // ---- Full Stop
    @GameTest(template = T, batch = "speedwork.stops", timeoutTicks = 100)
    public static void easedOffTheyrePutDownUnhurt(GameTestHelper h) {
        NewHero n = hero(h, 5);
        Pillager t = foe(n, 1, 3);
        run(n, 0, 8, 1);
        n.finish(8, () -> { float was = NewHero.hurt(t); n.ok(press(n, Move.STOP, Press.SNEAK), "Gently"); n.ok(Wake.size(n.p) == 0 && NewHero.hurt(t) == was && t.getDeltaMovement().horizontalDistance() < .4, "On its feet: " + t.getDeltaMovement()); });
    }
    @GameTest(template = T, batch = "speedwork.air", timeoutTicks = 60)
    public static void inTheAirItAllGoesDown(GameTestHelper h) {
        NewHero n = hero(h, 5);
        Pillager t = foe(n, 1, 3);
        run(n, 0, 8, new Vec3(0, .25, 1));
        n.after(8, () -> { n.p.setOnGround(false); n.ok(press(n, Move.STOP, Press.AIR), "In the air"); n.ok(t.getDeltaMovement().y < -1, "Straight down: " + t.getDeltaMovement()); });
        n.finish(20, () -> n.ok(NewHero.hurt(t) > 6, "and the ground's a wall like any other: " + NewHero.hurt(t)));
    }
    @GameTest(template = T, batch = "speedwork.hairpin", timeoutTicks = 60)
    public static void aHairpinSendsItBackTheOtherWay(GameTestHelper h) {
        NewHero n = hero(h, 5);
        Pillager t = foe(n, 1, 3);
        run(n, 0, 10, 1);
        n.after(10, () -> n.ok(press(n, Move.STOP, Press.SPRINT), "Right round"));
        n.finish(20, () -> { n.ok(!Wake.carries(n.p, t), "The end of it's cracked"); n.ok(NewHero.hurt(t) > 4, "and that hurt: " + NewHero.hurt(t)); });
    }
    @GameTest(template = T, batch = "speedwork.skid", timeoutTicks = 60)
    public static void aSkidFirstIsWorthMore(GameTestHelper h) {
        NewHero n = hero(h, 5);
        Pillager t = foe(n, 1, 3);
        run(n, 0, 8, 1);
        n.after(8, () -> n.ok(hold(n, Move.STOP), "Down on one knee"));
        n.after(12, () -> n.ok(Wake.size(n.p) == 1, "Still coming"));
        n.finish(34, () -> { n.ok(Wake.size(n.p) == 0, "And then it isn't"); n.ok(NewHero.hurt(t) > 5, "Hard: " + NewHero.hurt(t)); });
    }
    @GameTest(template = T, batch = "speedwork.empty", timeoutTicks = 30)
    public static void withNothingBehindThemItsTheAirThatGoesOn(GameTestHelper h) {
        NewHero n = hero(h, 5);
        Pillager t = foe(n, 0, 2.5);
        n.after(1, () -> n.ok(press(n, Move.STOP, Press.TAP), "Stop"));
        n.finish(5, () -> { n.ok(NewHero.hurt(t) > 2 && t.getDeltaMovement().z > .3, "Whoever's in front: " + NewHero.hurt(t) + ", " + t.getDeltaMovement()); });
    }

    // ---- Wind Arms
    @GameTest(template = T, batch = "speedwork.clap", timeoutTicks = 60)
    public static void aClapsOneWallOfAir(GameTestHelper h) {
        NewHero n = hero(h, 6);
        Pillager t = foe(n, 0, 5), behind = foe(n, 0, -1.5);
        n.check(() -> { n.ok(press(n, Move.ARMS, Press.TAP), "Clap"); });
        n.finish(6, () -> { n.ok(NewHero.hurt(t) > 2 && z(n, t, n.p.getZ()) > 5.5, "Back it goes: " + z(n, t, n.p.getZ())); n.ok(NewHero.hurt(behind) == 0, "Only what's in front"); });
    }
    @GameTest(template = T, batch = "speedwork.gently", timeoutTicks = 60)
    public static void gentlyFiresGoOutAndThingsCome(GameTestHelper h) {
        NewHero n = hero(h, 6);
        BlockPos fire = BlockPos.containing(n.p.position().add(2, 0, 4));
        ItemEntity gem = new ItemEntity(h.getLevel(), 0, 0, 0, new ItemStack(Items.DIAMOND));
        double[] was = new double[1];
        n.check(() -> { h.getLevel().setBlockAndUpdate(fire.below(), Blocks.NETHERRACK.defaultBlockState()); h.getLevel().setBlockAndUpdate(fire, Blocks.FIRE.defaultBlockState()); gem.setPos(n.p.position().add(-3, .2, 6)); gem.setNeverPickUp(); n.add(gem); was[0] = gem.distanceTo(n.p); n.ok(press(n, Move.ARMS, Press.SNEAK), "Gently"); });
        n.finish(20, () -> { n.ok(!h.getLevel().getBlockState(fire).is(Blocks.FIRE), "It's out"); n.ok(gem.distanceTo(n.p) < was[0] - 1.5, "It comes to their feet: " + gem.distanceTo(n.p) + " from " + was[0]); });
    }
    @GameTest(template = T, batch = "speedwork.hands", timeoutTicks = 60)
    public static void goodHandsCatchesThem(GameTestHelper h) {
        NewHero n = hero(h, 14, SpeedSkills.GOOD_HANDS);
        Arrow[] shot = new Arrow[1];
        n.check(() -> { n.ok(hold(n, Move.ARMS), "Both arms"); });
        n.after(10, () -> { Pillager by = foe(n, 0, 12); shot[0] = n.arrow(by, new Vec3(0, 1.4, 9), new Vec3(0, 0, -1)); });
        n.finish(20, () -> { n.ok(Wake.carries(n.p, shot[0]) || shot[0].isRemoved(), "In the wake, not turned round: " + shot[0].getDeltaMovement()); n.ok(n.p.getHealth() == n.p.getMaxHealth(), "and it never got there"); });
    }

    // ---- Cyclone
    @GameTest(template = T, batch = "speedwork.lap", timeoutTicks = 80)
    public static void oneLapAndTheyreInTheMiddle(GameTestHelper h) {
        NewHero n = hero(h, 10);
        Vec3[] mid = new Vec3[1];
        Pillager a = foe(n, 14, 14), b = foe(n, 6, 14);
        n.check(() -> { n.p.setPos(n.p.position().add(10, 0, 14)); mid[0] = n.p.position(); n.ok(hold(n, Move.CYCLONE), "Round"); });
        n.after(3, () -> let(n, Move.CYCLONE));
        n.finish(26, () -> {
            double da = a.position().subtract(mid[0]).horizontalDistance(), db = b.position().subtract(mid[0]).horizontalDistance();
            n.ok(!SpeedKit.cycloning(n.p), "Once round, and it's over"); n.ok(da < 3 && db < 3, "Both of them are in the middle: " + da + ", " + db); n.ok(NewHero.hurt(a) > 2, "and it hurt");
        });
    }
    @GameTest(template = T, batch = "speedwork.back", timeoutTicks = 60)
    public static void backwardsItTakesTheAirOut(GameTestHelper h) {
        NewHero n = hero(h, 10);
        n.check(() -> { n.p.setPos(n.p.position().add(5, 0, 12)); n.ok(press(n, Move.CYCLONE, Press.SNEAK), "Backwards"); });
        n.finish(8, () -> n.ok(SpeedKit.vacuum(n.p), "It's a vacuum"));
    }

    // ---- Can't Stop
    @GameTest(template = T, batch = "speedwork.cantstop", timeoutTicks = 260)
    public static void theyCantStopAndThenTheyFallOverIt(GameTestHelper h) {
        NewHero n = hero(h, 5);
        for (int i = 0; i < 6; i++) foe(n, i % 2 == 0 ? 1 : -1, 2 + i);
        n.check(() -> { n.ok(!Sparks.SPARKS.surge(n.p, false), "It isn't full"); Sparks.SPARKS.glow(n.p, 1); n.ok(Sparks.SPARKS.surge(n.p, false), "They can't stop"); });
        run(n, 1, 12, 1);
        n.after(14, () -> { n.ok(Wake.size(n.p) >= 5, "They all come: " + Wake.size(n.p)); n.ok(Wake.drag(n.p) == 1, "and weigh nothing"); Sparks.SPARKS.endSurge(n.p); n.ok(Wake.size(n.p) == 0 && Sparks.SPARKS.spent(n.p), "Then they fall over it"); });
        n.finish(20, () -> n.ok(!SpeedMoves.press(n.p, Move.BLITZ, Press.TAP) || Sparks.SPARKS.spent(n.p), "and lie there"));
    }

    // ---- Skills
    @GameTest(template = T, batch = "speedwork.pileup", timeoutTicks = 60)
    public static void delivery(GameTestHelper h) {
        NewHero n = hero(h, 6, "superspeed_special_delivery");
        Pillager t = foe(n, 0, 4), extra = foe(n, 1.2, 1.5);
        n.check(() -> { Wake.of(n.p).seize(extra, true); n.ok(SpecialDelivery.cast(n.p, 3), "Seized"); n.ok(t.getZ() > n.p.getZ(), "and run"); });
        n.finish(22, () -> { n.ok(t.getZ() - h.absolutePos(BlockPos.ZERO).getZ() > 15, "A long way: " + t.getZ()); n.ok(NewHero.hurt(extra) > 0 && Wake.size(n.p) == 0, "and the wake's landed on top of it"); });
    }
    @GameTest(template = T, batch = "speedwork.round", timeoutTicks = 100)
    public static void lightningRoundBringsThemHome(GameTestHelper h) {
        NewHero n = hero(h, 10, "superspeed_lightning_round");
        n.p.setPos(n.p.position().add(5, 0, 10));
        Pillager[] t = {foe(n, 8, 2), foe(n, -8, 3), foe(n, 0, 10)};
        Vec3 home = n.p.position();
        n.check(() -> n.ok(LightningRound.activate(n.p, 4), "Off"));
        n.finish(50, () -> {
            n.ok(n.p.position().distanceTo(home) < 1, "They're home");
            for (Pillager x : t) { double d = x.position().subtract(home).horizontalDistance(); n.ok(NewHero.hurt(x) >= 7, "Each one was called on: " + NewHero.hurt(x)); n.ok(d < 6.5, "and came back after them: " + d); }
        });
    }
    @GameTest(template = T, batch = "speedwork.rescue", timeoutTicks = 60)
    public static void slipstreamRescueBringsThemIn(GameTestHelper h) {
        NewHero n = hero(h, 3, "superspeed_2_1"), friend = new NewHero(h, ModAbilities.SUPERSPEED_ID, 1, true);
        n.check(() -> { friend.ally(n); friend.p.setPos(n.p.position().add(2, 0, 9)); n.ok(SpeedSkills.activate(new com.jayptucker.heroesevolved.ability.AbilityUseContext(n.p, ModAbilities.SUPERSPEED_ID, 2, false), "2_1", ""), "Off"); });
        n.finish(12, () -> { double d = friend.p.distanceTo(n.p); friend.clean(); n.ok(d < 3, "They're back together: " + d); });
    }
    @GameTest(template = T, batch = "speedwork.mass", timeoutTicks = 60)
    public static void infiniteMassHasAllOfThemInIt(GameTestHelper h) {
        NewHero n = hero(h, 18, "superspeed_infinite_mass");
        Pillager t = foe(n, 0, 2.5);
        n.check(() -> { Wake w = Wake.of(n.p); for (int i = 0; i < 5; i++) w.seize(foe(n, i - 2, -3), true); n.ok(Wake.size(n.p) == 5, "Five behind them");
            t.hurt(n.p.damageSources().playerAttack(n.p), 1); });
        n.finish(6, () -> { n.ok(NewHero.hurt(t) > 15, "All of them in it: " + NewHero.hurt(t)); n.ok(Wake.size(n.p) == 0, "and they've gone"); });
    }
    @GameTest(template = T, batch = "speedwork.look", timeoutTicks = 60)
    public static void secondLookMissesTheFirstOne(GameTestHelper h) {
        NewHero n = hero(h, 5, SpeedSkills.SECOND_LOOK);
        Pillager by = n.foe(0, 14, true);
        n.check(() -> { SpeedService.begin(n.p); SpeedService.atLeastMomentum(n.p, 100); });
        run(n, 0, 6, 1);
        n.finish(6, () -> { n.p.hurt(n.p.damageSources().mobAttack(by), 6); n.ok(n.p.getHealth() == n.p.getMaxHealth(), "They had time to look twice"); n.p.invulnerableTime = 0; n.p.hurt(n.p.damageSources().mobAttack(by), 6); n.ok(n.p.getHealth() < n.p.getMaxHealth(), "Once"); });
    }

    // ---- Blur Boxing
    @GameTest(template = T, batch = "speedwork.style", timeoutTicks = 80)
    public static void jabsAPassAndASkid(GameTestHelper h) {
        NewHero n = hero(h, 5);
        Pillager t = foe(n, 0, 3);
        float[] was = new float[2];
        double[] at = new double[1];
        n.check(() -> { n.ok(FightingStyles.of(n.p) == SpeedStyle.STYLE && SpeedStyle.STYLE.strike(n.p) >= 0, "Three jabs"); was[0] = NewHero.hurt(t); n.ok(was[0] > 1, "too quick to see: " + was[0]); n.p.setYRot(0); });
        n.after(7, () -> { n.look(t.getEyePosition()); n.ok(SpeedStyle.STYLE.strike(n.p) >= 0, "By its shoulder"); was[1] = NewHero.hurt(t); n.ok(was[1] > was[0], "A blow on the way"); n.ok(Wake.carries(n.p, t), "and it's coming too"); });
        n.after(14, () -> { at[0] = t.getZ(); n.p.setYRot(0); n.p.setXRot(0); n.ok(SpeedStyle.STYLE.strike(n.p) >= 0, "They've stopped"); n.ok(!Wake.carries(n.p, t), "and it hasn't"); n.ok(NewHero.hurt(t) > was[1], "The skid: " + NewHero.hurt(t)); });
        n.finish(24, () -> n.ok(t.getZ() > at[0] + 1.5, "On it goes: " + (t.getZ() - at[0])));
    }

    // ---- Hidden
    @GameTest(template = T, batch = "speedwork.wool", timeoutTicks = 100)
    public static void aHundredBlocksOfWool(GameTestHelper h) {
        NewHero n = hero(h, 5);
        n.check(() -> { SpeedService.begin(n.p); for (int z = 0; z < 24; z++) for (int x = -1; x <= 1; x++) h.getLevel().setBlock(BlockPos.containing(n.p.position()).offset(x, -1, z), Blocks.RED_WOOL.defaultBlockState(), 2); });
        for (int lap = 0; lap < 8; lap++) run(n, 1 + lap * 9, 9, lap % 2 == 0 ? 2 : -2);
        n.finish(74, () -> n.ok(SpeedHidden.found(n.p, "carpet_shock"), "They're full of static"));
    }

    @GameTest(template = T, batch = "speedwork.slide", timeoutTicks = 60)
    public static void underItsLegsAndItComesDownInTheWake(GameTestHelper h) {
        NewHero n = hero(h, 10);
        Pillager t = foe(n, 0, 3), up = foe(n, 0, 3);
        n.check(() -> {
            up.setNoGravity(true); up.setPos(n.p.position().add(0, 3, 3));
            n.p.setYRot(0); n.p.setXRot(0);
            n.p.setShiftKeyDown(true); n.p.setPose(net.minecraft.world.entity.Pose.CROUCHING);
            n.ok(SpeedStyle.STYLE.strike(n.p) >= 0, "Low");
            n.ok(NewHero.hurt(t) > 0 && t.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN), "Its legs go: " + NewHero.hurt(t));
            n.ok(Wake.carries(n.p, t), "and it comes too");
            n.ok(NewHero.hurt(up) == 0, "It goes under what's over it: " + NewHero.hurt(up));
        });
        n.finish(8, () -> {});
    }
}

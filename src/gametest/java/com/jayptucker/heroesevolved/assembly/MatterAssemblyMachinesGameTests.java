package com.jayptucker.heroesevolved.assembly;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.assembly.AssemblyMoves.Move;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Techniques;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

import static com.jayptucker.heroesevolved.assembly.BitKind.*;


/** Matter Assembly made again: put two together, and it's a third thing. Every machine, and what's true of all of them. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class MatterAssemblyMachinesGameTests {
    /** The hero stands at (5, 2, 2) of it, facing the far side: 26 blocks of flat ground ahead. */
    static final String T = "cryo_rework_arena";
    static NewHero hero(GameTestHelper h, int level, String... nodes) { NewHero n = new NewHero(h, ModAbilities.MATTER_ASSEMBLY_ID, level, nodes); Matter.fill(n.p); return n; }
    static boolean press(NewHero n, Move move, Press how) { return AssemblyMoves.press(n.p, move, how); }
    static boolean hold(NewHero n, Move move, Press how) { Press.down(n.p, move.key); return press(n, move, how); }
    static void let(NewHero n, Move move) { AssemblyMoves.release(n.p, move); }
    /** With no mind of its own, but it can be thrown about. */
    static Pillager foe(NewHero n, double x, double z) { Pillager t = n.foe(x, z, false); t.removeAllGoals(g -> true); t.targetSelector.removeAllGoals(g -> true); return t; }
    static <M extends Mob> M mob(NewHero n, EntityType<M> type, double x, double z) {
        M t = type.create(n.h.getLevel());
        t.setPos(n.p.position().add(x, 0, z)); t.setPersistenceRequired(); t.removeAllGoals(g -> true); t.targetSelector.removeAllGoals(g -> true);
        return n.add(t);
    }
    static Wolf pet(NewHero n, double x, double z) { Wolf w = mob(n, EntityType.WOLF, x, z); w.setTame(true, true); w.setOwnerUUID(n.p.getUUID()); return w; }
    static Vec3 at(NewHero n, double x, double z) { return n.p.position().add(x, 0, z); }
    /** Put together a piece at a time, as though they had. */
    static Work made(NewHero n, double x, double z, float yaw, BitKind... bits) {
        Work w = Works.add(new Work(n.p, bits[0], at(n, x, z), yaw, Matter.PIECE));
        for (int i = 1; i < bits.length; i++) Works.lock(w, bits[i], Matter.PIECE, yaw);
        return w;
    }
    static Work plate(NewHero n, double x, double y, double z, Direction facing, boolean flat, int wide) {
        List<BlockPos> cells = AssemblyGeometry.plate(BlockPos.containing(at(n, x, z).add(0, y + .1, 0)), facing, flat, wide);
        return Works.put(n.p, new Fit(PLATE, AssemblyGeometry.foot(cells), facing.toYRot(), flat, false, wide, cells, null, false));
    }
    static void look(NewHero n, double x, double y, double z) { n.look(at(n, x, z).add(0, y, 0)); }

    // ---- The rule
    @GameTest(template = T, batch = "machines.rule", timeoutTicks = 60)
    public static void twoThatTouchAreAMachineAndAThirdHasItTwice(GameTestHelper h) {
        NewHero n = hero(h, 1);
        n.check(() -> {
            look(n, 0, 0, 4);
            n.ok(press(n, Move.BLADE, Press.SNEAK), "A blade, set: " + n.told);
            List<Work> out = Works.of(n.p);
            n.ok(out.size() == 1 && out.getFirst().alone(BLADE) && Matter.of(n.p) == 20, "One piece, for four: " + Matter.of(n.p));
            look(n, 0, .4, 4);
            n.ok(Fit.look(n.p, PLATE, Press.TAP, 2).makes() == MachineKind.CHOPPER, "The drawing says so before it's let go of");
            n.ok(press(n, Move.PLATE, Press.TAP), "A plate, against it: " + n.told);
            out = Works.of(n.p);
            n.ok(out.size() == 1 && out.getFirst().is(MachineKind.CHOPPER) && !out.getFirst().twice() && Matter.of(n.p) == 16, "They're a Chopper now: " + out.size() + ", " + Matter.of(n.p));
            n.ok(out.getFirst().until - out.getFirst().born == AssemblyGeometry.MACHINE, "and it's good for a minute");
            look(n, 0, .8, 4);
            n.ok(press(n, Move.BLADE, Press.SNEAK) && Works.of(n.p).size() == 1 && Works.of(n.p).getFirst().twice() && Works.of(n.p).getFirst().is(MachineKind.CHOPPER), "Any third, and it does it twice");
            look(n, 0, .8, 4);
            n.ok(press(n, Move.BLADE, Press.SNEAK) && Works.of(n.p).size() == 2, "A fourth's one by itself: " + n.told);
            Works.takeApart(n.p);
        });
        n.finish(30, () -> n.ok(Matter.of(n.p) == 24 && Works.of(n.p).isEmpty(), "It all comes home: " + Matter.of(n.p)));
    }
    @GameTest(template = T, batch = "machines.table", timeoutTicks = 40)
    public static void tenOfThemAndNoneOfItDependsOnTheOrder(GameTestHelper h) {
        NewHero n = hero(h, 10);
        n.check(() -> {
            java.util.Set<MachineKind> all = new java.util.HashSet<>();
            for (BitKind a : BitKind.values()) for (BitKind b : BitKind.values()) {
                MachineKind m = MachineKind.of(a, b);
                n.ok(a == b ? m == null : m != null && m == MachineKind.of(b, a), a + " and " + b + ": " + m);
                if (m != null) all.add(m);
            }
            n.ok(all.size() == 10, "Ten");
            Work a = made(n, -4, 6, 0, PLATE, SPRING), b = made(n, 0, 6, 0, PLATE, EYE), c = made(n, 4, 6, 0, BLADE, EYE);
            a.born -= 40; b.born -= 20;
            Work d = made(n, 0, 12, 0, WHEEL, EYE);
            n.ok(a.gone && !b.gone && !c.gone && !d.gone && Works.machines(n.p).size() == 3, "Three at once: a fourth takes the oldest apart");
        });
        n.finish(1, () -> {});
    }
    @GameTest(template = T, batch = "machines.leash", timeoutTicks = 60)
    public static void theyStopWhenYouLeaveAndCanBeBroken(GameTestHelper h) {
        NewHero n = hero(h, 10);
        Work[] w = new Work[2];
        n.check(() -> {
            w[0] = made(n, 0, 6, 0, BLADE, EYE);
            w[1] = made(n, 3, 6, 0, PLATE, BLADE);
            Matter.take(n.p, 100);
            int before = Matter.of(n.p);
            Works.hurt(w[1], 5, null);
            n.ok(!w[1].gone, "One blow isn't enough");
            Works.hurt(w[1], 5, null);
            n.ok(w[1].gone, "Two are");
            n.p.setPos(n.p.position().add(0, 0, -60));
            n.ok(before == Matter.of(n.p), "It's on its way back, not here yet");
        });
        n.finish(6, () -> n.ok(w[0].gone, "Sixty blocks off, it folds up"));
    }

    // ---- The ten of them
    @GameTest(template = T, batch = "machines.chopper", timeoutTicks = 80)
    public static void aChopperComesDownOnWhoeverWalksUnderIt(GameTestHelper h) {
        NewHero n = hero(h, 10);
        Pillager t = foe(n, 0, 6), by = foe(n, 3, 6);
        Work[] w = new Work[1];
        n.check(() -> w[0] = made(n, 0, 6, 0, PLATE, BLADE));
        n.finish(16, () -> n.ok(NewHero.hurt(t) > 4 && NewHero.hurt(by) == 0 && w[0].now() < w[0].readyAt, "It's had it, and it's going up again: " + NewHero.hurt(t)));
    }
    @GameTest(template = T, batch = "machines.kicker", timeoutTicks = 100)
    public static void aKickerSendsWhoeverIsOnItTheWayItsFacing(GameTestHelper h) {
        NewHero n = hero(h, 10);
        Pillager t = foe(n, 0, 4);
        Wolf friend = pet(n, 4, 4);
        double[] from = {0, 0};
        n.check(() -> { from[0] = t.getZ(); from[1] = friend.getZ(); made(n, 0, 4, 0, PLATE, SPRING); made(n, 4, 4, 0, PLATE, SPRING); });
        n.finish(60, () -> {
            n.ok(t.getZ() - from[0] > 8 && t.getZ() - from[0] < 16, "Twelve blocks, near enough: " + (t.getZ() - from[0]));
            n.ok(friend.getZ() - from[1] > 8 && friend.getHealth() == friend.getMaxHealth(), "A friend goes too, and lands softly: " + (friend.getZ() - from[1]) + ", " + friend.getHealth());
        });
    }
    @GameTest(template = T, batch = "machines.snapper", timeoutTicks = 60)
    public static void aSnapperHasOneByTheFoot(GameTestHelper h) {
        NewHero n = hero(h, 10);
        Pillager t = foe(n, 0, 6);
        n.check(() -> made(n, 0, 6, 0, SPRING, BLADE));
        n.finish(14, () -> n.ok(NewHero.hurt(t) > 1 && Captives.bound(t), "Shut on it, and holding: " + NewHero.hurt(t)));
    }
    @GameTest(template = T, batch = "machines.cart", timeoutTicks = 80)
    public static void aCartGoesWhereWhoeverIsOnItGoes(GameTestHelper h) {
        NewHero n = hero(h, 10);
        Work[] w = new Work[1];
        double walk = n.p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
        n.check(() -> { w[0] = made(n, 0, 0, 0, PLATE, WHEEL); w[0].rider = n.p; });
        n.after(4, () -> {
            n.ok(n.p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED) > walk * 2, "They're quick on it");
            n.p.setPos(n.p.position().add(0, 0, 2.5));
        });
        n.after(8, () -> { n.ok(w[0].at.distanceTo(n.p.position()) < .2, "It's still under them"); n.p.setShiftKeyDown(true); });
        n.finish(14, () -> n.ok(w[0].rider == null && Math.abs(n.p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED) - walk) < .02, "A crouch, and they're off it"));
    }
    @GameTest(template = T, batch = "machines.runaway", timeoutTicks = 100)
    public static void aRunawayKnocksEverybodyOver(GameTestHelper h) {
        NewHero n = hero(h, 10);
        Pillager a = foe(n, 0, 8), b = foe(n, 0, 12);
        Work[] w = new Work[1];
        n.check(() -> w[0] = made(n, 0, 3, 0, SPRING, WHEEL));
        n.finish(40, () -> n.ok(NewHero.hurt(a) > 2 && NewHero.hurt(b) > 2 && w[0].phase > 0, "Both of them, and it isn't done: " + NewHero.hurt(a) + ", " + NewHero.hurt(b) + ", " + w[0].phase));
    }
    @GameTest(template = T, batch = "machines.saw", timeoutTicks = 160)
    public static void aSawCutsWhoeverAndATree(GameTestHelper h) {
        NewHero n = hero(h, 10);
        Pillager t = foe(n, 0, 6);
        BlockPos foot = n.p.blockPosition().offset(4, 0, 8);
        n.check(() -> {
            for (int y = 0; y < 4; y++) n.h.getLevel().setBlockAndUpdate(foot.above(y), Blocks.OAK_LOG.defaultBlockState());
            for (BlockPos q : BlockPos.betweenClosed(foot.offset(-1, 3, -1), foot.offset(1, 4, 1))) if (n.h.getLevel().isEmptyBlock(q)) n.h.getLevel().setBlockAndUpdate(q.immutable(), Blocks.OAK_LEAVES.defaultBlockState().setValue(net.minecraft.world.level.block.LeavesBlock.DISTANCE, 1));
            made(n, 0, 3, 0, BLADE, WHEEL); made(n, 4, 5, 0, BLADE, WHEEL);
        });
        n.finish(120, () -> {
            n.ok(NewHero.hurt(t) > 4, "It's been over it more than once: " + NewHero.hurt(t));
            n.ok(!n.h.getLevel().getBlockState(foot).is(Blocks.OAK_LOG) && !n.h.getLevel().getBlockState(foot.above(3)).is(Blocks.OAK_LOG), "and the tree's down, from the top");
            for (BlockPos q : BlockPos.betweenClosed(foot.offset(-1, 0, -1), foot.offset(1, 4, 1))) n.h.getLevel().setBlockAndUpdate(q.immutable(), Blocks.AIR.defaultBlockState());
        });
    }
    @GameTest(template = T, batch = "machines.beam", timeoutTicks = 60)
    public static void aSawLeavesSomebodysHouseAlone(GameTestHelper h) {
        NewHero n = hero(h, 10);
        BlockPos beam = n.p.blockPosition().offset(0, 0, 6);
        n.check(() -> { for (int y = 0; y < 3; y++) n.h.getLevel().setBlockAndUpdate(beam.above(y), Blocks.OAK_LOG.defaultBlockState()); made(n, 0, 4, 0, BLADE, WHEEL); });
        n.finish(40, () -> {
            boolean stands = n.h.getLevel().getBlockState(beam).is(Blocks.OAK_LOG) && n.h.getLevel().getBlockState(beam.above(2)).is(Blocks.OAK_LOG);
            for (int y = 0; y < 3; y++) n.h.getLevel().setBlockAndUpdate(beam.above(y), Blocks.AIR.defaultBlockState());
            n.ok(stands, "No leaves on it, so it isn't a tree");
        });
    }
    @GameTest(template = T, batch = "machines.shutter", timeoutTicks = 60)
    public static void aShutterIsInTheWayOfAShot(GameTestHelper h) {
        NewHero n = hero(h, 10);
        Pillager by = foe(n, 0, 16);
        Arrow[] shot = new Arrow[1];
        n.check(() -> made(n, 0, 3, 0, PLATE, EYE));
        n.after(12, () -> shot[0] = n.arrow(by, new Vec3(0, 1.2, 12), new Vec3(0, 0, -1.2)));
        n.finish(26, () -> n.ok(!shot[0].isAlive() && n.p.getHealth() == n.p.getMaxHealth(), "It never got there"));
    }
    @GameTest(template = T, batch = "machines.flinger", timeoutTicks = 100)
    public static void aFlingerThrowsThemWhereYoureLooking(GameTestHelper h) {
        NewHero n = hero(h, 10);
        Pillager t = foe(n, 0, 5);
        Vec3[] was = new Vec3[1];
        n.check(() -> { was[0] = t.position(); look(n, 0, 0, 16); made(n, 0, 4, 0, SPRING, EYE); });
        n.finish(60, () -> n.ok(t.getZ() - was[0].z > 5 && NewHero.hurt(t) > 1, "Off it went: " + (t.getZ() - was[0].z) + ", " + NewHero.hurt(t)));
    }
    @GameTest(template = T, batch = "machines.thrower", timeoutTicks = 100)
    public static void aThrowerHasABladeASecondForThem(GameTestHelper h) {
        NewHero n = hero(h, 10);
        Pillager t = foe(n, 0, 14);
        n.check(() -> made(n, 0, 3, 0, BLADE, EYE));
        n.after(16, () -> n.ok(NewHero.hurt(t) > 1, "One: " + NewHero.hurt(t)));
        n.finish(60, () -> n.ok(NewHero.hurt(t) > AssemblyGeometry.thrown(3) * 2, "and it hasn't stopped: " + NewHero.hurt(t)));
    }
    @GameTest(template = T, batch = "machines.errand", timeoutTicks = 200)
    public static void anErrandFetchesWhatsLyingAbout(GameTestHelper h) {
        NewHero n = hero(h, 10);
        ItemEntity gold = new ItemEntity(n.h.getLevel(), n.p.getX() + 2, n.p.getY() + .2, n.p.getZ() + 9, new ItemStack(Items.GOLD_INGOT, 3));
        gold.setNoPickUpDelay();
        n.add(gold);
        n.check(() -> made(n, 0, 2, 0, WHEEL, EYE));
        n.finish(150, () -> n.ok(!gold.isAlive() && n.p.getInventory().countItem(Items.GOLD_INGOT) == 3, "In their pocket: " + n.p.getInventory().countItem(Items.GOLD_INGOT) + ", " + gold.isAlive()));
    }
    @GameTest(template = T, batch = "machines.lift", timeoutTicks = 200)
    public static void aPlateASpringAndAWheelAgainstAWallIsALift(GameTestHelper h) {
        NewHero n = hero(h, 10);
        Wolf friend = pet(n, 0, 6);
        BlockPos wall = n.p.blockPosition().offset(0, 0, 7);
        Work[] w = new Work[1];
        n.check(() -> {
            for (int x = -1; x < 2; x++) for (int y = 0; y < 7; y++) n.h.getLevel().setBlockAndUpdate(wall.offset(x, y, 0), Blocks.STONE.defaultBlockState());
            w[0] = made(n, 0, 6, 0, PLATE, WHEEL, SPRING);
            n.ok(w[0].turned == Work.Turn.LIFT, "It's a lift: " + w[0].turned);
        });
        double[] top = new double[1];
        for (int i = 1; i < 100; i++) n.after(i, () -> top[0] = Math.max(top[0], friend.getY() - n.p.getY()));
        n.finish(100, () -> {
            for (int x = -1; x < 2; x++) for (int y = 0; y < 7; y++) n.h.getLevel().setBlockAndUpdate(wall.offset(x, y, 0), Blocks.AIR.defaultBlockState());
            n.ok(top[0] > 6, "and it's taken them to the top: " + top[0]);
        });
    }

    // ---- Things nobody's told them
    private static boolean found(NewHero n, String what) { return Techniques.found(n.p, ModAbilities.MATTER_ASSEMBLY_ID, what); }
    @GameTest(template = T, batch = "machines.cradle", timeoutTicks = 100)
    public static void aKnockGoesDownARowOfFive(GameTestHelper h) {
        NewHero n = hero(h, 20);
        Pillager t = foe(n, .5, 9);
        double z = t.getZ();
        Work[] first = new Work[1];
        n.check(() -> { for (int i = 0; i < 5; i++) { Work w = plate(n, 0, 0, 3 + i, Direction.SOUTH, false, 2); n.ok(w != null, "Plate " + i + ": " + n.told); if (i == 0) first[0] = w; } });
        n.after(12, () -> n.ok(Works.hand(n.p, first[0]) && found(n, AssemblyHidden.CRADLE), "Knock"));
        n.finish(60, () -> n.ok(t.getZ() - z > 5 && Works.of(n.p).size() == 5, "and whoever's at the end goes: " + (t.getZ() - z)));
    }
    @GameTest(template = T, batch = "machines.dominoes", timeoutTicks = 100)
    public static void aRowOnEndFallsDown(GameTestHelper h) {
        NewHero n = hero(h, 20);
        Pillager t = foe(n, .5, 16);
        Work[] first = new Work[1];
        n.check(() -> { for (int i = 0; i < AssemblyHidden.ON_END; i++) { Work w = plate(n, 0, 0, 3 + i * 2.4, Direction.SOUTH, false, 2); n.ok(w != null, "Plate " + i + ": " + n.told); if (i == 0) first[0] = w; } });
        n.after(12, () -> n.ok(Works.hand(n.p, first[0]) && found(n, AssemblyHidden.DOMINOES), "Push"));
        n.finish(60, () -> n.ok(NewHero.hurt(t) > 15 && Works.of(n.p).isEmpty(), "The last one's the one that hurts: " + NewHero.hurt(t) + ", " + Works.of(n.p).size()));
    }
    @GameTest(template = T, batch = "machines.toaster", timeoutTicks = 160)
    public static void aKickerByAFireIsAToaster(GameTestHelper h) {
        NewHero n = hero(h, 10);
        BlockPos fire = n.p.blockPosition().offset(1, 0, 5);
        ItemEntity raw = new ItemEntity(n.h.getLevel(), n.p.getX(), n.p.getY() + .3, n.p.getZ() + 5, new ItemStack(Items.BEEF, 2));
        raw.setDeltaMovement(Vec3.ZERO);
        n.add(raw);
        n.check(() -> { n.h.getLevel().setBlockAndUpdate(fire, Blocks.CAMPFIRE.defaultBlockState()); made(n, 0, 5, 0, PLATE, SPRING); });
        n.finish(100, () -> { n.h.getLevel().setBlockAndUpdate(fire, Blocks.AIR.defaultBlockState()); n.ok(raw.getItem().is(Items.COOKED_BEEF) && raw.getItem().getCount() == 2 && found(n, AssemblyHidden.TOASTER), "It's done: " + raw.getItem()); });
    }
    @GameTest(template = T, batch = "machines.lighthouse", timeoutTicks = 60)
    public static void anEyeOnTopOfPlatesIsALighthouse(GameTestHelper h) {
        NewHero n = hero(h, 20);
        n.check(() -> {
            for (int i = 0; i < 4; i++) n.ok(plate(n, 0, i * 2, 6, Direction.SOUTH, false, 2) != null, "Plate " + i + ": " + n.told);
        });
        n.finish(24, () -> {
            Work w = Works.put(n.p, new Fit(EYE, AssemblyGeometry.foot(Works.of(n.p).getFirst().cells).add(0, 8, 0), 0, false, false, 1, List.of(), null, false));
            n.ok(w != null && w.turned == Work.Turn.LIGHTHOUSE && w.guard && found(n, AssemblyHidden.LIGHTHOUSE), "It turns, all night: " + (w == null ? n.told : w.turned));
        });
    }
    @GameTest(template = T, batch = "machines.music", timeoutTicks = 60)
    public static void aSawAgainstNoteBlocksPlaysThem(GameTestHelper h) {
        NewHero n = hero(h, 10);
        BlockPos note = n.p.blockPosition().offset(0, 0, 6);
        Work[] w = new Work[1];
        n.check(() -> { for (int x = -2; x < 3; x++) n.h.getLevel().setBlockAndUpdate(note.offset(x, 0, 0), Blocks.NOTE_BLOCK.defaultBlockState()); w[0] = made(n, 0, 5, 90, BLADE, WHEEL); });
        n.finish(30, () -> {
            for (int x = -2; x < 3; x++) n.h.getLevel().setBlockAndUpdate(note.offset(x, 0, 0), Blocks.AIR.defaultBlockState());
            n.ok(w[0].turned == Work.Turn.MUSIC_BOX && w[0].phase >= 2 && found(n, AssemblyHidden.MUSIC_BOX), "In order, over and over: " + w[0].turned + ", " + w[0].phase);
        });
    }
    @GameTest(template = T, batch = "machines.scarecrow", timeoutTicks = 60)
    public static void aPlateABladeAndAnEyeInAFieldIsAScarecrow(GameTestHelper h) {
        NewHero n = hero(h, 10);
        BlockPos field = n.p.blockPosition().offset(0, -1, 6);
        n.check(() -> {
            java.util.Map<BlockPos, net.minecraft.world.level.block.state.BlockState> was = new java.util.HashMap<>();
            for (BlockPos q : BlockPos.betweenClosed(field.offset(-1, 0, -1), field.offset(1, 0, 1))) { was.put(q.immutable(), n.h.getLevel().getBlockState(q)); n.h.getLevel().setBlock(q, Blocks.FARMLAND.defaultBlockState(), 2); }
            Work w = made(n, 0, 6, 0, PLATE, BLADE, EYE);
            was.forEach((q, s) -> n.h.getLevel().setBlock(q, s, 2));
            n.ok(w.turned == Work.Turn.SCARECROW && found(n, AssemblyHidden.SCARECROW), "Nothing treads on the wheat: " + w.turned);
        });
        n.finish(1, () -> {});
    }
    @GameTest(template = T, batch = "machines.unicycle", timeoutTicks = 280)
    public static void tenSecondsStillOnOneWheelIsTheKnackOfIt(GameTestHelper h) {
        NewHero n = hero(h, 10);
        n.check(() -> n.ok(hold(n, Move.WHEEL, Press.TAP), "Get on: " + n.told));
        n.after(20, () -> n.ok(Wheels.riding(n.p) && !AssemblyHidden.handsFree(n.p), "They're on it"));
        n.finish(240, () -> {
            n.ok(AssemblyHidden.handsFree(n.p), "and they've got it");
            let(n, Move.WHEEL);
            n.ok(press(n, Move.BLADE, Press.TAP) && Wheels.riding(n.p), "They can do anything on it now");
        });
    }
}

package com.jayptucker.heroesevolved.assembly;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.assembly.AssemblyMoves.Move;
import com.jayptucker.heroesevolved.combat.FightingStyles;
import com.jayptucker.heroesevolved.combat.Ultimates;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Remade;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

import static com.jayptucker.heroesevolved.assembly.BitKind.*;
import static com.jayptucker.heroesevolved.assembly.MatterAssemblyMachinesGameTests.*;

/** Matter Assembly's five keys, six ways each; what the tree adds; the Big Machine, the Toolbox, the Ultimates, and what it does with a friend's power. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class MatterAssemblyKeysGameTests {
    private static final String T = MatterAssemblyMachinesGameTests.T;

    /** They've just got out of the way of it. */
    private static void dodged(NewHero n, LivingEntity t) { ((net.minecraft.world.entity.Mob) t).setTarget(n.p); Press.dodge(n.p, t); }
    private static Work only(NewHero n) { List<Work> w = Works.of(n.p); n.ok(w.size() == 1, "One thing of theirs: " + w.size() + ", " + n.told); return w.getFirst(); }

    // ---- Plate
    @GameTest(template = T, batch = "keys.plate", timeoutTicks = 100)
    public static void aPlateGoesOnForAsLongAsItsHeld(GameTestHelper h) {
        NewHero n = hero(h, 20);
        n.check(() -> { look(n, 0, 1.2, 5); n.ok(hold(n, Move.PLATE, Press.TAP), "Plate: " + n.told); });
        n.after(Press.HOLD + 3 * AssemblyGeometry.WIDENS + 2, () -> { n.ok(Works.of(n.p).isEmpty(), "It isn't down till it's let go of"); let(n, Move.PLATE); });
        n.finish(60, () -> {
            Work w = only(n);
            n.ok(w.size == 5 && w.cells.size() == 10 && Matter.of(n.p) == 30, "Five wide and two high: " + w.size + ", " + Matter.of(n.p));
            for (BlockPos c : w.cells) n.ok(n.h.getLevel().getBlockState(c).is(AssemblyBlocks.MATTER.get()), "It's real: " + c);
            Works.takeApart(w);
            for (BlockPos c : w.cells) n.ok(n.h.getLevel().getBlockState(c).isAir(), "and nothing's left behind");
        });
    }
    @GameTest(template = T, batch = "keys.floor", timeoutTicks = 60)
    public static void aPlateGoesUnderThemInTheAirAndTurnsWhenTheyCrouch(GameTestHelper h) {
        NewHero n = hero(h, 20);
        n.check(() -> { n.lift(3); n.p.setNoGravity(true); n.ok(press(n, Move.PLATE, Press.AIR), "Under them: " + n.told); });
        n.after(10, () -> {
            Work w = only(n);
            n.ok(w.flat && w.at.y < n.p.getY() && n.p.getY() - w.at.y <= 1.6, "It's a floor, under their feet: " + (n.p.getY() - w.at.y));
            Works.takeApart(w);
            n.p.setNoGravity(false); n.p.setPos(n.p.position().add(0, -3, 0)); n.p.setOnGround(true);
            plate(n, 0, 0, 5, Direction.SOUTH, false, 3);
        });
        n.after(20, () -> { look(n, 0, 1, 5); n.ok(press(n, Move.PLATE, Press.SNEAK) && Works.of(n.p).size() == 1, "A crouch turns it: " + n.told); });
        n.finish(32, () -> n.ok(only(n).side() == Direction.WEST && only(n).cells.stream().mapToInt(BlockPos::getZ).distinct().count() == 3, "A quarter round: " + only(n).side()));
    }
    @GameTest(template = T, batch = "keys.slam", timeoutTicks = 60)
    public static void rightAfterADodgeItsInTheWay(GameTestHelper h) {
        NewHero n = hero(h, 10), b = hero(h, 10);
        Pillager t = foe(n, 0, 2.6);
        n.check(() -> {
            dodged(n, t);
            n.ok(press(n, Move.PLATE, Press.DODGE), "Plate: " + n.told);
            Work w = only(n);
            n.ok(w.at.z > n.p.getZ() && w.at.z < t.getZ(), "Between them: " + (w.at.z - n.p.getZ()));
            Works.takeApart(n.p);
            dodged(b, t);
            n.ok(press(b, Move.BLADE, Press.DODGE) && NewHero.hurt(t) > 3, "A blade's in the way of its hand: " + NewHero.hurt(t));
            dodged(b, t);
            n.ok(press(b, Move.EYE, Press.DODGE), "and it's seen that one before: " + b.told);
            float before = b.p.getHealth();
            b.p.invulnerableTime = 0; b.p.hurt(b.p.damageSources().mobAttack(t), 8);
            n.ok(before - b.p.getHealth() < 5, "The next is half as hard: " + (before - b.p.getHealth()));
            b.clean();
        });
        n.finish(1, () -> {});
    }

    // ---- Blade
    @GameTest(template = T, batch = "keys.blade", timeoutTicks = 80)
    public static void aBladeFliesAndALongOneGoesThrough(GameTestHelper h) {
        NewHero n = hero(h, 10);
        Pillager a = foe(n, 0, 6), b = foe(n, 0, 10);
        float[] first = new float[1];
        n.check(() -> { n.look(a.getEyePosition()); n.ok(press(n, Move.BLADE, Press.TAP), "Blade: " + n.told); });
        n.after(8, () -> { first[0] = NewHero.hurt(a); n.ok(first[0] > 5 && NewHero.hurt(b) == 0, "One of them: " + first[0]); a.invulnerableTime = 0; n.ok(hold(n, Move.BLADE, Press.TAP), "Held: " + n.told); });
        n.after(8 + AssemblyMoves.DRAWN, () -> let(n, Move.BLADE));
        n.finish(50, () -> n.ok(NewHero.hurt(a) - first[0] > first[0] && NewHero.hurt(b) > 5, "Through the first, harder, and into the second: " + NewHero.hurt(a) + ", " + NewHero.hurt(b)));
    }
    @GameTest(template = T, batch = "keys.disc", timeoutTicks = 100)
    public static void aDiscGoesOutAndComesBack(GameTestHelper h) {
        NewHero n = hero(h, 10);
        Pillager t = foe(n, .4, 6);
        n.check(() -> { n.look(n.p.getEyePosition().add(0, -.05, 6)); n.ok(press(n, Move.BLADE, Press.SPRINT) && AssemblyMoves.Disc.out(n.p), "Disc: " + n.told); });
        n.finish(40, () -> n.ok(NewHero.hurt(t) > AssemblyMoves.shard(n.p) * 1.2 && !AssemblyMoves.Disc.out(n.p), "It had it both ways, and it's home: " + NewHero.hurt(t)));
    }
    @GameTest(template = T, batch = "keys.three", timeoutTicks = 60)
    public static void threeGoStraightDownAndOneSetIsTroddenOn(GameTestHelper h) {
        NewHero n = hero(h, 10);
        Pillager under = foe(n, 0, .6), walks = foe(n, 4, 6);
        n.check(() -> { made(n, 4, 6, 0, BLADE); n.lift(4); n.p.setNoGravity(true); n.ok(press(n, Move.BLADE, Press.AIR), "Three: " + n.told); });
        n.finish(16, () -> n.ok(NewHero.hurt(under) > 3 && NewHero.hurt(walks) > 1, "Under them, and under its foot: " + NewHero.hurt(under) + ", " + NewHero.hurt(walks)));
    }

    // ---- Spring
    @GameTest(template = T, batch = "keys.spring", timeoutTicks = 100)
    public static void aSpringSendsFriendsAlongAndFoesUp(GameTestHelper h) {
        NewHero n = hero(h, 10);
        Pillager t = foe(n, -3, 5);
        Wolf friend = pet(n, 3, 5);
        double[] top = {0};
        double z = friend.getZ(), y = t.getY();
        n.check(() -> { made(n, -3, 5, 0, SPRING); made(n, 3, 5, 0, SPRING); });
        for (int i = 1; i < 40; i++) n.after(i, () -> top[0] = Math.max(top[0], t.getY() - y));
        n.finish(50, () -> n.ok(top[0] > 3 && top[0] < 6 && friend.getZ() - z > 4 && friend.getHealth() == friend.getMaxHealth(), "Up: " + top[0] + ", along: " + (friend.getZ() - z)));
    }
    @GameTest(template = T, batch = "keys.wound", timeoutTicks = 80)
    public static void aSpringHeldIsWoundUpToThree(GameTestHelper h) {
        NewHero n = hero(h, 10);
        n.check(() -> { look(n, 0, 0, 4); n.ok(hold(n, Move.SPRING, Press.TAP), "Wind: " + n.told); });
        n.after(Press.HOLD + 2 * AssemblyMoves.WINDS + 2, () -> let(n, Move.SPRING));
        n.finish(36, () -> n.ok(only(n).size == 3 && only(n).alone(SPRING), "Three times: " + only(n).size));
    }
    @GameTest(template = T, batch = "keys.friend", timeoutTicks = 100)
    public static void aSpringSetForAFriendLandsThemWhereTheyWereMeantTo(GameTestHelper h) {
        NewHero n = hero(h, 10);
        Vec3 there = at(n, 3, 14);
        n.check(() -> { look(n, 0, 0, 3); n.ok(hold(n, Move.SPRING, Press.SNEAK), "Set: " + n.told); });
        n.after(4, () -> n.look(there));
        n.after(8, () -> let(n, Move.SPRING));
        Wolf[] friend = new Wolf[1];
        n.after(12, () -> { Work w = only(n); n.ok(w.lands != null && w.lands.distanceTo(there) < 1.5, "There: " + w.lands); friend[0] = pet(n, w.at.x - n.p.getX(), w.at.z - n.p.getZ()); });
        n.finish(60, () -> n.ok(friend[0].position().distanceTo(there) < 2.5, "and that's where they are: " + friend[0].position().distanceTo(there)));
    }

    // ---- Wheel
    @GameTest(template = T, batch = "keys.wheel", timeoutTicks = 80)
    public static void aWheelIsBowledAndLocksWithWhatItMeets(GameTestHelper h) {
        NewHero n = hero(h, 10), other = hero(h, 10);
        Pillager t = foe(n, 0, 7);
        n.check(() -> { n.ok(press(n, Move.WHEEL, Press.TAP), "Bowl: " + n.told); });
        n.after(16, () -> { n.ok(NewHero.hurt(t) > 4, "Over it goes: " + NewHero.hurt(t)); t.discard(); Works.takeApart(n.p); made(other, 0, 9, 0, EYE); n.ok(press(other, Move.WHEEL, Press.TAP), "Again: " + other.told); });
        n.finish(40, () -> { List<Work> w = Works.of(other.p); n.ok(w.size() == 1 && w.getFirst().is(MachineKind.ERRAND), "It fetched up against an eye, and they're an Errand: " + w.size()); other.clean(); });
    }
    @GameTest(template = T, batch = "keys.toes", timeoutTicks = 60)
    public static void aWheelGoesOverTheirToes(GameTestHelper h) {
        NewHero n = hero(h, 10);
        Pillager t = foe(n, 0, 2.4);
        n.check(() -> { dodged(n, t); n.ok(press(n, Move.WHEEL, Press.DODGE) && Captives.bound(t), "Toes: " + n.told); });
        n.finish(12, () -> n.ok(NewHero.hurt(t) > 2, "and on: " + NewHero.hurt(t)));
    }

    // ---- Eye
    @GameTest(template = T, batch = "keys.eye", timeoutTicks = 80)
    public static void anEyeSeesThemAndOneOnGuardSaysSo(GameTestHelper h) {
        NewHero n = hero(h, 20);
        n.check(() -> { look(n, 0, 0, 5); n.ok(press(n, Move.EYE, Press.SNEAK), "Eye: " + n.told); n.ok(only(n).guard && only(n).until - n.h.getLevel().getGameTime() > 11000, "On guard, for ten minutes"); });
        n.after(4, () -> foe(n, 4, 9));
        n.after(22, () -> { n.ok(n.told.contains("Pillager"), "It says who came by: " + n.told); n.p.setPos(n.p.position().add(0, 0, -80)); });
        n.finish(30, () -> n.ok(Works.of(n.p).size() == 1, "and it doesn't mind how far off they are"));
    }
    @GameTest(template = T, batch = "keys.shoulder", timeoutTicks = 60)
    public static void anEyeRunsAlongAtTheirShoulder(GameTestHelper h) {
        NewHero n = hero(h, 20);
        n.check(() -> n.ok(press(n, Move.EYE, Press.SPRINT) && only(n).shoulder, "Eye: " + n.told));
        n.after(4, () -> n.p.setPos(n.p.position().add(0, 0, 5)));
        n.finish(8, () -> n.ok(only(n).at.distanceTo(n.p.position().add(0, 1.55, 0)) < 1, "Still there: " + only(n).at.distanceTo(n.p.position())));
    }

    // ---- What the tree adds
    @GameTest(template = T, batch = "keys.hinge", timeoutTicks = 60)
    public static void aHingedPlateSlapsWhoeversBehindIt(GameTestHelper h) {
        NewHero n = hero(h, 10, AssemblySkills.HINGE);
        Pillager t = foe(n, .5, 4.6);
        double z = t.getZ();
        n.check(() -> plate(n, 0, 0, 3, Direction.SOUTH, false, 2));
        n.after(8, () -> { look(n, 0, 1, 3); n.ok(press(n, Move.PLATE, Press.TAP) && Works.of(n.p).size() == 1, "Push: " + n.told); });
        n.finish(40, () -> n.ok(NewHero.hurt(t) > 3 && t.getZ() - z > 3, "Slapped: " + NewHero.hurt(t) + ", " + (t.getZ() - z)));
    }
    @GameTest(template = T, batch = "keys.trellis", timeoutTicks = 260)
    public static void aTrellisGrows(GameTestHelper h) {
        NewHero n = hero(h, 20, AssemblySkills.TRELLIS);
        n.check(() -> plate(n, 0, 0, 5, Direction.SOUTH, false, 2));
        n.finish(220, () -> n.ok(only(n).size == 5 && only(n).cells.size() == 10, "Five across, and no more: " + only(n).size));
    }
    @GameTest(template = T, batch = "keys.blueprint", timeoutTicks = 120)
    public static void aLivingBlueprintMends(GameTestHelper h) {
        NewHero n = hero(h, 14, AssemblySkills.BLUEPRINT);
        Work[] w = new Work[1];
        n.check(() -> { w[0] = made(n, 0, 5, 0, BLADE, EYE); Works.hurt(w[0], 20, null); n.ok(!w[0].gone && w[0].mending(), "A piece is out of it"); });
        n.finish(AssemblySkills.MENDS + 4, () -> n.ok(!w[0].gone && !w[0].mending(), "and it's back"));
    }
    @GameTest(template = T, batch = "keys.leads", timeoutTicks = 60)
    public static void oneThingLeadsToAnother(GameTestHelper h) {
        NewHero n = hero(h, 18, AssemblySkills.LEADS_ON);
        Work[] w = new Work[3];
        n.check(() -> { w[0] = made(n, -4, 6, 0, PLATE, BLADE); w[1] = made(n, 0, 6, 0, PLATE, BLADE); w[2] = made(n, 4, 6, 0, PLATE, BLADE); });
        n.after(10, () -> n.ok(Works.hand(n.p, w[0]), "A hand on the first"));
        n.finish(24, () -> n.ok(w[1].wentAt > w[0].wentAt && w[2].wentAt > w[1].wentAt, "and then the next, and then the next: " + w[0].wentAt + ", " + w[1].wentAt + ", " + w[2].wentAt));
    }
    @GameTest(template = T, batch = "keys.pack", timeoutTicks = 60)
    public static void aMachineFoldsUpAndGoesInAPocket(GameTestHelper h) {
        NewHero n = hero(h, 14, AssemblySkills.FLAT_PACK);
        n.check(() -> {
            made(n, 0, 5, 0, BLADE, EYE, SPRING);
            look(n, 0, .8, 5);
            n.ok(AssemblySkills.canPack(n.p) && AssemblySkills.pack(n.p), "Fold: " + n.told);
            n.ok(Works.of(n.p).isEmpty() && AssemblySkills.pocket(n.p) == MachineKind.THROWER, "In their pocket: " + AssemblySkills.pocket(n.p));
            look(n, 4, 0, 5);
            n.ok(AssemblySkills.canPack(n.p) && AssemblySkills.pack(n.p), "Unfold: " + n.told);
            Work w = only(n);
            n.ok(w.is(MachineKind.THROWER) && w.twice() && w.at.x > n.p.getX() + 2 && AssemblySkills.pocket(n.p) == null, "and there it is");
        });
        n.finish(1, () -> {});
    }
    @GameTest(template = T, batch = "keys.drawings", timeoutTicks = 60)
    public static void whatTheyveDrawnGoesUpAllAtOnce(GameTestHelper h) {
        NewHero n = hero(h, 20, AssemblySkills.DRAWINGS);
        n.check(() -> {
            made(n, -2, 5, 0, BLADE, EYE); made(n, 2, 5, 0, PLATE, SPRING);
            n.p.setShiftKeyDown(true);
            n.ok(AssemblySkills.canDraw(n.p) && AssemblySkills.draw(n.p), "Draw: " + n.told);
            n.p.setShiftKeyDown(false);
            Works.takeApart(n.p); Matter.fill(n.p);
            n.p.setPos(n.p.position().add(0, 0, 6)); n.p.setYRot(90); n.p.setYHeadRot(90);
            n.ok(AssemblySkills.canDraw(n.p) && AssemblySkills.draw(n.p), "Up: " + n.told);
            List<Work> w = Works.machines(n.p);
            n.ok(w.size() == 2 && w.stream().allMatch(m -> m.at.x < n.p.getX() - 3) && Matter.of(n.p) == 24, "Both, in front of them, whichever way that is: " + w.stream().map(m -> m.kind() + " " + m.at.subtract(n.p.position())).toList());
        });
        n.finish(1, () -> {});
    }
    @GameTest(template = T, batch = "keys.overwound", timeoutTicks = 80)
    public static void overwoundTheyreHurtMoreInTheAir(GameTestHelper h) {
        NewHero n = hero(h, 10, AssemblySkills.OVERWOUND);
        Pillager t = foe(n, 0, 5);
        double[] top = {0};
        double y = t.getY();
        n.check(() -> made(n, 0, 5, 0, SPRING));
        for (int i = 1; i < 36; i++) n.after(i, () -> top[0] = Math.max(top[0], t.getY() - y));
        n.after(12, () -> { float was = NewHero.hurt(t); t.invulnerableTime = 0; t.hurt(n.p.damageSources().magic(), 10); n.ok(NewHero.hurt(t) - was > 14, "Half as hard again: " + (NewHero.hurt(t) - was)); });
        n.finish(44, () -> n.ok(top[0] > 6.5, "and twice as high: " + top[0]));
    }

    // ---- The Big Machine
    @GameTest(template = T, batch = "keys.big", timeoutTicks = 120)
    public static void theBigMachineIsEverythingTheyveGotOutAndThenItsAllOnTheGround(GameTestHelper h) {
        NewHero n = hero(h, 20);
        Pillager t = foe(n, 0, 2.8);
        n.check(() -> { made(n, -3, 4, 0, PLATE, BLADE); made(n, 3, 4, 0, SPRING, EYE); n.ok(Chips.CHIPS.surge(n.p, true) && BigMachine.of(n.p) != null && Works.of(n.p).isEmpty(), "It's round them, and nothing's left out there"); });
        n.after(20, () -> { t.setPos(at(n, 0, 2.8)); t.setDeltaMovement(Vec3.ZERO); n.look(t.getEyePosition()); n.ok(press(n, Move.PLATE, Press.TAP), "A fist: " + n.told); });
        n.after(28, () -> { n.ok(NewHero.hurt(t) > 10, "It hits: " + NewHero.hurt(t)); float was = n.p.getHealth(); n.p.invulnerableTime = 0; n.p.hurt(n.p.damageSources().mobAttack(t), 10); n.ok(was - n.p.getHealth() < 6, "and it takes a good part of a blow: " + (was - n.p.getHealth())); Chips.CHIPS.endSurge(n.p); });
        n.after(32, () -> {
            n.ok(BigMachine.of(n.p) == null && Matter.of(n.p) == 0 && BigMachine.scattered(n.p), "It's fallen to bits: " + Matter.of(n.p));
            Work w = Works.of(n.p).getFirst();
            n.p.setPos(w.at);
        });
        n.finish(60, () -> n.ok(Matter.of(n.p) >= 4, "They've to walk about and pick it up: " + Matter.of(n.p)));
    }

    // ---- Toolbox
    @GameTest(template = T, batch = "keys.toolbox", timeoutTicks = 120)
    public static void theHammerTheSawAndTheSpannerAllLand(GameTestHelper h) {
        NewHero n = hero(h, 5);
        Pillager t = foe(n, 0, 2);
        float[] was = new float[1];
        n.check(() -> { n.p.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY); n.ok(FightingStyles.of(n.p) == ToolboxStyle.STYLE && ToolboxStyle.STYLE.strike(n.p) >= 0, "The hammer"); });
        for (int i = 1; i < 3; i++) { int blow = i; n.after(i * 14, () -> { n.ok(NewHero.hurt(t) > was[0], "Blow " + blow + " landed: " + NewHero.hurt(t)); was[0] = NewHero.hurt(t); t.invulnerableTime = 0; t.setPos(at(n, 0, 2)); t.setDeltaMovement(Vec3.ZERO); n.rest(); ToolboxStyle.STYLE.strike(n.p); }); }
        n.finish(46, () -> n.ok(NewHero.hurt(t) > was[0], "and the last: " + NewHero.hurt(t)));
    }

    // ---- Ultimates, on the rule
    @GameTest(template = T, batch = "keys.design", timeoutTicks = 160)
    public static void everythingOutGoesIntoTheGrandDesign(GameTestHelper h) {
        NewHero n = hero(h, 20);
        Pillager t = foe(n, 0, 6);
        n.check(() -> { made(n, -3, 4, 0, PLATE, BLADE); made(n, 3, 4, 0, SPRING, EYE); n.ok(Ultimates.start(new AssemblyUltimates.GrandDesign(n.p, 3, t)), "It starts"); n.ok(Works.of(n.p).isEmpty(), "Both go into it"); });
        n.finish(AssemblyUltimates.GrandDesign.IMPACT + 6, () -> n.ok(NewHero.hurt(t) > 22, "and it's heavier for it: " + NewHero.hurt(t)));
    }
    @GameTest(template = T, batch = "keys.twelve", timeoutTicks = 100)
    public static void aPlateOffTheInsideOfTheShellCostsNothing(GameTestHelper h) {
        NewHero n = hero(h, 20);
        n.check(() -> n.ok(Ultimates.start(new AssemblyUltimates.Citadel(n.p, 3, null)), "It starts"));
        int[] had = new int[1];
        n.after(50, () -> { had[0] = Matter.of(n.p); look(n, 0, 1.2, 5); n.ok(press(n, Move.PLATE, Press.TAP) && Works.of(n.p).size() == 1, "Off it comes: " + n.told); });
        // Its cells are paid for as they land.
        n.finish(66, () -> n.ok(only(n).cells.size() == 4 && Matter.of(n.p) >= had[0], "It's one of the twelve: " + had[0] + ", " + Matter.of(n.p)));
    }

    // ---- With a friend's power
    @GameTest(template = T, batch = "keys.partners", timeoutTicks = 100)
    public static void aRunnerWindsItAllUpAndAHandHidesOne(GameTestHelper h) {
        NewHero n = hero(h, 10), runner = new NewHero(h, ModAbilities.SUPERSPEED_ID, 10), hider = new NewHero(h, ModAbilities.INVISIBILITY_ID, 10);
        Pillager t = foe(n, 0, 14);
        Work[] w = new Work[1];
        n.check(() -> { w[0] = made(n, 0, 3, 0, BLADE, EYE); AssemblyPartners.windUp(n.p, runner.p, w[0]); n.ok(AssemblyPartners.fast(n.p) == 3, "Three times as fast"); });
        n.finish(50, () -> {
            n.ok(NewHero.hurt(t) > AssemblyGeometry.thrown(3) * 5, "Three blades a second: " + NewHero.hurt(t));
            n.ok(AssemblyPartners.hides(hider.p, w[0]) && w[0].unseen && !AssemblyPartners.hides(runner.p, w[0]), "Nobody touched it");
            Works.hurt(w[0], 50, null);
            n.ok(!w[0].gone, "It can't be broken till it's gone off");
            runner.clean(); hider.clean();
        });
    }
    @GameTest(template = T, batch = "keys.remade", timeoutTicks = 20)
    public static void anOldBuildHandsItsPointsBack(GameTestHelper h) {
        NewHero n = hero(h, 10);
        n.ok(Remade.is(ModAbilities.MATTER_ASSEMBLY_ID), "It's one of the ones made again");
        n.finish(1, () -> {});
    }
}

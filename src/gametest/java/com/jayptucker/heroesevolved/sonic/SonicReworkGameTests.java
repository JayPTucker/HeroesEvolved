package com.jayptucker.heroesevolved.sonic;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.FightingStyles;
import com.jayptucker.heroesevolved.cryo.CryoService;
import com.jayptucker.heroesevolved.effects.PrivateGlow;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.sonic.Note.Kind;
import com.jayptucker.heroesevolved.sonic.SonicMoves.Move;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/** Sonic Resonance made again: one ring's a nudge, where two cross it breaks; the five keys six ways each, Encore, and the fighting. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class SonicReworkGameTests {
    private static final String T = "rewind_empty";
    private static final Notes N = Notes.NOTES;
    static NewHero hero(GameTestHelper h, int level, String... nodes) { return new NewHero(h, ModAbilities.SONIC_RESONANCE_ID, level, nodes); }
    static boolean press(NewHero n, Move move, Press how) { return SonicMoves.press(n.p, move, how); }
    /** The key down, and kept down. */
    static boolean hold(NewHero n, Move move) { Press.down(n.p, move.key); return press(n, move, Press.TAP); }
    static void let(NewHero n, Move move) { SonicMoves.release(n.p, move); }
    static Vec3 at(NewHero n, double x, double y, double z) { return n.p.position().add(x, y, z); }
    static void near(NewHero n, double is, double should, double slack, String what) { n.ok(Math.abs(is - should) <= slack, what + ": " + is + ", not " + should); }
    static double stamina(NewHero n) { return PlayerEnergyService.getStamina(n.p); }

    // ---- The rule

    @GameTest(template = T, batch = "sonicwork.rule", timeoutTicks = 60)
    public static void oneRingsANudgeAndWhereTwoCrossItBreaks(GameTestHelper h) {
        NewHero n = hero(h, 1);
        LivingEntity between = n.foe(1, 4, true), beside = n.foe(-4, 4, true);
        n.check(() -> { Notes.sing(n.p, at(n, -2, 1, 4)); Notes.sing(n.p, at(n, 4, 1, 4)); n.ok(Notes.out(n.p) == 2, "Two of them"); });
        n.after(5, () -> n.ok(NewHero.hurt(between) == 0, "Neither's got there yet"));
        n.finish(13, () -> {
            near(n, NewHero.hurt(between), SonicGeometry.crossing(1, 2), .3, "Both at once, and it breaks");
            near(n, NewHero.hurt(beside), .5, .1, "One by itself hardly hurts");
            n.ok(N.pool(n.p).glow > .05, "and the crossing's what fills it: " + N.pool(n.p).glow);
        });
    }

    /** A second each: rings that go on crossing on the same body don't break it over and over. */
    @GameTest(template = T, batch = "sonicwork.once", timeoutTicks = 80)
    public static void theyCanOnlyBeCaughtOnceASecond(GameTestHelper h) {
        NewHero n = hero(h, 20);
        LivingEntity foe = n.foe(0, 4, true);
        n.check(() -> { for (double[] q : new double[][] {{-3, 4}, {3, 4}, {0, 7}, {0, 1}}) Notes.sing(n.p, at(n, q[0], 1, q[1])); });
        n.after(15, () -> near(n, NewHero.hurt(foe), SonicGeometry.crossing(SonicMoves.tier(n.p), 4), .3, "Four at once is worth twice what two are"));
        n.finish(38, () -> near(n, NewHero.hurt(foe), 2 * SonicGeometry.crossing(SonicMoves.tier(n.p), 4), 1.2, "and again a second later, once"));
    }

    @GameTest(template = T, batch = "sonicwork.cover", timeoutTicks = 40)
    public static void aRingRunsAlongTheGroundAndAWallStopsIt(GameTestHelper h) {
        NewHero n = hero(h, 1);
        LivingEntity hidden = n.foe(-3, 4, true), open = n.foe(3, 4, true);
        n.check(() -> {
            BlockPos in = BlockPos.containing(at(n, -2, 0, 4));
            for (int y = 0; y < 4; y++) for (int z = -3; z <= 3; z++) h.getLevel().setBlock(in.offset(0, y, z), Blocks.STONE.defaultBlockState(), 2);
            Notes.sing(n.p, at(n, 0, 1, 4));
        });
        n.finish(14, () -> { n.ok(NewHero.hurt(open) > .2, "In the open: " + NewHero.hurt(open)); n.ok(NewHero.hurt(hidden) == 0, "It doesn't go through a wall: " + NewHero.hurt(hidden)); });
    }

    @GameTest(template = T, batch = "sonicwork.shots", timeoutTicks = 60)
    public static void aShotStopsWhereTwoCross(GameTestHelper h) {
        NewHero n = hero(h, 1);
        Arrow[] shot = new Arrow[2];
        n.check(() -> {
            LivingEntity by = n.foe(6, 8, true);
            Notes.sing(n.p, at(n, -2, 1, 3)); Notes.sing(n.p, at(n, 4, 1, 3));
            shot[0] = n.arrow(by, new Vec3(1, .6, 8), new Vec3(0, 0, -.5));
        });
        n.after(6, () -> n.ok(shot[0].getDeltaMovement().length() > .3, "It's coming: " + shot[0].getDeltaMovement()));
        n.finish(16, () -> n.ok(shot[0].isRemoved() || shot[0].getDeltaMovement().horizontalDistance() < .1, "It's stopped in the air, and dropped: " + shot[0].getDeltaMovement() + " at " + shot[0].position().subtract(n.p.position())));
    }

    @GameTest(template = T, batch = "sonicwork.glass", timeoutTicks = 60)
    public static void glassBreaksWhereTheyMeetAndStoneDoesnt(GameTestHelper h) {
        NewHero n = hero(h, 1);
        BlockPos glass = BlockPos.containing(at(n, 1, 0, 4)), stone = glass.above(2);
        n.check(() -> {
            h.getLevel().setBlockAndUpdate(glass, Blocks.GLASS.defaultBlockState()); h.getLevel().setBlockAndUpdate(stone, Blocks.STONE.defaultBlockState());
            Notes.sing(n.p, at(n, -2, 1, 4)); Notes.sing(n.p, at(n, 4, 1, 4));
        });
        n.finish(16, () -> { n.ok(h.getLevel().getBlockState(glass).isAir(), "A pane in the middle of it's gone"); n.ok(h.getLevel().getBlockState(stone).is(Blocks.STONE), "and stone's still stone"); });
    }

    @GameTest(template = T, batch = "sonicwork.room", timeoutTicks = 40)
    public static void twoThenThreeThenFourAndOneMoreIsTheOldestGone(GameTestHelper h) {
        NewHero n = hero(h, 1), ten = hero(h, 10), twenty = hero(h, 20);
        n.check(() -> {
            Note first = Notes.sing(n.p, at(n, 0, 1, 4)), second = Notes.sing(n.p, at(n, 2, 1, 4)), third = Notes.sing(n.p, at(n, 4, 1, 4));
            n.ok(Notes.out(n.p) == 2 && first.gone && !second.gone && !third.gone, "The first one's stopped");
            for (int i = 0; i < 6; i++) { Notes.sing(ten.p, at(n, i, 1, 5)); Notes.sing(twenty.p, at(n, i, 1, 6)); }
            int a = Notes.out(ten.p), b = Notes.out(twenty.p);
            ten.clean(); twenty.clean();
            n.ok(a == 3 && b == 4, "Three from Level 10 and four from 20: " + a + ", " + b);
        });
        n.finish(1, () -> {});
    }

    // ---- Canary Cry

    @GameTest(template = T, batch = "sonicwork.cry", timeoutTicks = 60)
    public static void aCryHitsAndHangsThereAndTheyreTheOtherOne(GameTestHelper h) {
        NewHero n = hero(h, 1);
        LivingEntity foe = n.foe(0, 6, true);
        n.check(() -> {
            n.ok(press(n, Move.CRY, Press.TAP), "Sung: " + n.told);
            near(n, NewHero.hurt(foe), Cries.damage(1), .2, "It hits what it goes to");
            Note left = Notes.left(n.p).getFirst();
            n.ok(left.kind == Kind.SUNG && left.at.distanceTo(foe.getBoundingBox().getCenter()) < .6, "and hangs there: " + left.at);
            n.ok(Notes.theirs(n.p).stream().anyMatch(q -> q.kind == Kind.SELF && q.on == n.p), "and there's a ring from them as well");
            n.ok(SonicDaze.level(foe) > 0, "Their ears are ringing");
        });
        n.finish(12, () -> n.ok(!Cries.screaming(n.p), "A tap's only a tap"));
    }

    @GameTest(template = T, batch = "sonicwork.scream", timeoutTicks = 90)
    public static void heldItsAScreamAndANoteInItSingsTwiceAsFast(GameTestHelper h) {
        NewHero n = hero(h, 10);
        LivingEntity foe = n.foe(0, 6, true);
        double[] had = new double[1];
        n.check(() -> n.ok(hold(n, Move.CRY), "Held: " + n.told));
        n.after(Press.HOLD + 6, () -> {
            n.ok(Cries.screaming(n.p), "They haven't stopped");
            Note there = Notes.left(n.p).getFirst();
            n.ok(there.rate == 2, "and the note's going twice as fast: " + there.rate);
            had[0] = stamina(n);
        });
        n.after(Press.HOLD + 40, () -> {
            n.ok(NewHero.hurt(foe) > Cries.damage(3) + 4, "It goes on hurting: " + NewHero.hurt(foe));
            n.ok(stamina(n) < had[0] - 8, "and costs them: " + had[0] + " to " + stamina(n));
            let(n, Move.CRY);
        });
        n.after(Press.HOLD + 43, () -> { n.ok(!Cries.screaming(n.p), "Let go, and it stops"); n.ok(hold(n, Move.CRY), "Again"); });
        n.after(Press.HOLD * 2 + 48, () -> { n.ok(Cries.screaming(n.p), "Screaming"); CryoService.freezeSolid(n.p, 60, null); });
        n.finish(Press.HOLD * 2 + 51, () -> { boolean on = Cries.screaming(n.p); CryoService.releaseEntity(n.p); n.ok(!on, "Nobody screams frozen solid"); });
    }

    @GameTest(template = T, batch = "sonicwork.cryways", timeoutTicks = 60)
    public static void downAheadLowAndInTheirFace(GameTestHelper h) {
        NewHero n = hero(h, 10);
        n.check(() -> {
            n.lift(1.5);
            Vec3 from = n.p.position();
            n.ok(press(n, Move.CRY, Press.AIR) && n.p.getDeltaMovement().y > .9, "Down, and up they go: " + n.p.getDeltaMovement());
            Note under = Notes.left(n.p).getFirst();
            n.ok(under.at.distanceTo(from.add(0, .8, 0)) < .2, "It's where they were");
            Notes.end(under, false);
            n.p.setPos(n.at(5, 2, 2)); n.p.setOnGround(true); n.p.setDeltaMovement(Vec3.ZERO);
            LivingEntity way = n.foe(0, 4, true);
            n.ok(press(n, Move.CRY, Press.SPRINT) && NewHero.hurt(way) > 3, "On ahead, and through whoever's there: " + NewHero.hurt(way));
            Note ahead = Notes.left(n.p).getFirst();
            near(n, ahead.at.z - n.p.getZ(), SonicGeometry.AHEAD_OF, .6, "where they'll be in a moment");
            Notes.end(ahead, false); way.discard();
            LivingEntity foe = n.foe(1, 3, true);
            Press.dodge(n.p, foe);
            n.ok(SonicMoves.canUse(new com.jayptucker.heroesevolved.ability.AbilityUseContext(n.p, ModAbilities.SONIC_RESONANCE_ID, 3, false), Move.CRY) && press(n, Move.CRY, Press.DODGE), "In their face: " + n.told);
            Note on = Notes.left(n.p).getFirst();
            n.ok(on.kind == Kind.STUCK && on.on == foe && foe.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "and it's stuck to them");
        });
        n.finish(1, () -> {});
    }

    @GameTest(template = T, batch = "sonicwork.hum", timeoutTicks = 100)
    public static void theyComeToAHumAndItDoesntHurt(GameTestHelper h) {
        NewHero n = hero(h, 1);
        Mob foe = n.foe(4, 8, false);
        // One that isn't too big to be led about.
        foe.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(40); foe.setHealth(40);
        double[] was = new double[1];
        n.check(() -> {
            foe.setTarget(n.p);
            n.look(at(n, -2, 0, 5));
            n.ok(press(n, Move.CRY, Press.SNEAK), "Hummed: " + n.told);
            was[0] = foe.position().subtract(Notes.left(n.p).getFirst().base).horizontalDistance();
        });
        n.after(8, () -> n.ok(Notes.lured(foe) && foe.getTarget() == null, "It's forgotten about them"));
        n.finish(60, () -> {
            double now = foe.position().subtract(Notes.left(n.p).getFirst().base).horizontalDistance();
            n.ok(now < was[0] - 1.5, "It's gone to see: " + was[0] + " to " + now);
            n.ok(NewHero.hurt(foe) == 0, "and it's only a hum");
        });
    }

    // ---- Resonant Note

    @GameTest(template = T, batch = "sonicwork.turn", timeoutTicks = 90)
    public static void theyLeaveOneOrTurnTheOneThatsThere(GameTestHelper h) {
        NewHero n = hero(h, 10);
        LivingEntity foe = n.foe(3, 6, false);
        foe.setSilent(true); ((Mob) foe).getNavigation().stop();
        n.check(() -> {
            n.look(at(n, 0, .2, 6));
            n.ok(press(n, Move.NOTE, Press.TAP) && Notes.left(n.p).size() == 1, "Nothing there, so they leave one: " + n.told);
            Note there = Notes.left(n.p).getFirst();
            n.look(there.at);
            n.ok(press(n, Move.NOTE, Press.TAP) && Notes.left(n.p).size() == 1, "and there it is, so they've got hold of it");
        });
        n.after(3, () -> n.ok(Notes.left(n.p).getFirst().way == SonicGeometry.IN, "Its rings run in"));
        n.after(6, () -> n.ok(hold(n, Move.NOTE), "Held this time"));
        n.after(8 + Press.HOLD, () -> {
            Note up = Notes.left(n.p).getFirst();
            n.ok(up.period == SonicGeometry.LOUD_PERIOD && up.loud >= 1.5F && up.way == SonicGeometry.IN, "Turned up, and still in: " + up.period + " " + up.loud);
            let(n, Move.NOTE);
        });
        n.finish(12 + Press.HOLD + SonicGeometry.LOUD_TICKS, () -> n.ok(Notes.left(n.p).isEmpty(), "Three seconds, and that's the end of it"));
    }

    @GameTest(template = T, batch = "sonicwork.noteways", timeoutTicks = 80)
    public static void upHighAtTheirShoulderForFriendsAndUnderTheirFeet(GameTestHelper h) {
        NewHero n = hero(h, 20);
        Wolf[] dog = new Wolf[1];
        n.check(() -> {
            n.lift(3);
            n.ok(press(n, Move.NOTE, Press.AIR), "Hung up: " + n.told);
            Note bell = Notes.left(n.p).getFirst();
            n.ok(bell.kind == Kind.BELL && bell.over() && bell.at.y - bell.base.y > 3, "Its rings come down from up there: " + (bell.at.y - bell.base.y));
            n.p.setPos(n.at(5, 2, 2)); n.p.setOnGround(true);
            Notes.end(bell, false);
            Notes.sing(n.p, at(n, 1, 1, 2));
            n.ok(press(n, Move.NOTE, Press.SPRINT) && Notes.left(n.p).size() == 1 && Notes.left(n.p).getFirst().kind == Kind.CARRIED, "It's at their shoulder, and it's the one that was there");
            n.p.setPos(n.at(7, 2, 2));
            dog[0] = EntityType.WOLF.create(h.getLevel());
            dog[0].setTame(true, false); dog[0].setOwnerUUID(n.p.getUUID()); dog[0].setNoAi(true); dog[0].moveTo(n.at(5, 2, 6)); n.add(dog[0]);
            dog[0].setHealth(dog[0].getMaxHealth() - 6);
            n.look(n.at(5, 2.4, 8));
            n.ok(press(n, Move.NOTE, Press.SNEAK) && Notes.left(n.p).stream().anyMatch(q -> q.kind == Kind.CHORD), "A chord");
            LivingEntity foe = n.foe(3, 5, false);
            Press.dodge(n.p, foe);
            n.ok(press(n, Move.NOTE, Press.DODGE) && foe.hasEffect(MobEffects.MOVEMENT_SLOWDOWN) && foe.getEffect(MobEffects.MOVEMENT_SLOWDOWN).getAmplifier() >= 6, "They're held where they stand");
        });
        n.after(2, () -> {
            Note carried = Notes.left(n.p).stream().filter(q -> q.kind == Kind.CARRIED).findFirst().orElseThrow();
            n.ok(carried.at.distanceTo(n.p.position().add(0, 1.8, 0)) < 1.2, "It's come along: " + carried.at.subtract(n.p.position()));
        });
        n.finish(45, () -> n.ok(dog[0].getHealth() > dog[0].getMaxHealth() - 6, "and friends mend: " + dog[0].getHealth()));
    }

    // ---- The Wall of Sound

    @GameTest(template = T, batch = "sonicwork.wall", timeoutTicks = 80)
    public static void itSendsShotsBackAndAgainItRolls(GameTestHelper h) {
        NewHero n = hero(h, 6);
        LivingEntity foe = n.foe(0, 7, true);
        Arrow[] shot = new Arrow[1];
        n.check(() -> {
            n.ok(press(n, Move.WALL, Press.TAP) && Walls.standing().stream().anyMatch(w -> w.owner == n.p && w.kind == Walls.Kind.STANDS), "Up it goes: " + n.told);
            n.ok(Walls.solids(foe).size() == 1 && Walls.solids(n.p).isEmpty(), "It's in a foe's way, and not in theirs");
            shot[0] = n.arrow(foe, new Vec3(0, 1.2, 6), new Vec3(0, 0, -.8));
        });
        n.after(8, () -> {
            n.ok(shot[0].getOwner() == n.p && shot[0].getDeltaMovement().z > 0 || NewHero.hurt(foe) > 0, "Back it goes, and it's theirs now: " + shot[0].getDeltaMovement());
            shot[0].discard();
            for (Note q : List.copyOf(Notes.theirs(n.p))) Notes.end(q, false);
            foe.setHealth(foe.getMaxHealth());
            n.ok(Walls.again(n.p), "The key again");
        });
        n.finish(30, () -> {
            near(n, NewHero.hurt(foe), 4 + SonicMoves.tier(n.p), 1.2, "It rolls over them, once");
            n.ok(Walls.standing().stream().noneMatch(w -> w.owner == n.p), "and it's gone");
        });
    }

    @GameTest(template = T, batch = "sonicwork.wallways", timeoutTicks = 60)
    public static void aheadOfThemUnderThemAndOfQuiet(GameTestHelper h) {
        NewHero n = hero(h, 6);
        Mob foe = n.foe(0, 7, false);
        n.check(() -> {
            n.p.setSprinting(true);
            n.ok(press(n, Move.WALL, Press.SPRINT), "It runs ahead of them");
        });
        n.after(6, () -> {
            Walls.Wall ahead = Walls.one(n.p, Walls.Kind.AHEAD);
            n.ok(ahead != null && ahead.at.distanceTo(n.p.position()) < 3, "Still in front of them");
            n.p.setSprinting(false);
        });
        n.after(9, () -> {
            n.ok(Walls.one(n.p, Walls.Kind.STANDS) != null, "They've stopped, so it stands");
            n.lift(3);
            n.ok(press(n, Move.WALL, Press.AIR) && Walls.solids(n.p).size() == 1 && Walls.solids(foe).stream().noneMatch(s -> s.kind() == com.jayptucker.heroesevolved.invisibility.Pane.Kind.LIFT), "A floor that holds them, and nobody who isn't a friend");
            n.p.setPos(n.at(5, 2, 2)); n.p.setOnGround(true);
            Walls.forget(n.p);
            foe.moveTo(n.at(5, 2, 9)); foe.setTarget(n.p);
            n.ok(press(n, Move.WALL, Press.SNEAK) && Walls.hushes(h.getLevel(), foe.getEyePosition(), n.p.getEyePosition()), "One of quiet, between them");
        });
        n.finish(20, () -> n.ok(foe.getTarget() == null, "It can't hear them any more: " + foe.getTarget() + " at " + foe.position().subtract(n.p.position()) + ", " + Walls.standing().stream().filter(w -> w.owner == n.p).map(w -> w.kind + " " + w.at.subtract(n.p.position())).toList()));
    }

    @GameTest(template = T, batch = "sonicwork.oneblow", timeoutTicks = 40)
    public static void afterADodgeItTakesOneBlowAndGivesItBack(GameTestHelper h) {
        NewHero n = hero(h, 6);
        Pillager foe = n.foe(0, 2, true);
        n.check(() -> {
            Press.dodge(n.p, foe);
            n.ok(press(n, Move.WALL, Press.DODGE), "Just wide enough: " + n.told);
            n.p.invulnerableTime = 0;
            n.p.hurt(n.p.damageSources().mobAttack(foe), 6);
            n.ok(n.p.getHealth() == n.p.getMaxHealth(), "It doesn't get to them");
            near(n, NewHero.hurt(foe), 6, .2, "It's gone back where it came from");
            n.p.invulnerableTime = 0;
            n.p.hurt(n.p.damageSources().mobAttack(foe), 6);
            n.ok(n.p.getHealth() < n.p.getMaxHealth(), "The next one does");
        });
        n.finish(1, () -> {});
    }

    // ---- Crescendo

    @GameTest(template = T, batch = "sonicwork.crescendo", timeoutTicks = 60)
    public static void allOfThemAtOnceAndThenTheyreGone(GameTestHelper h) {
        NewHero n = hero(h, 10);
        LivingEntity foe = n.foe(0, 4, true);
        n.check(() -> {
            n.ok(!press(n, Move.CRESCENDO, Press.TAP), "There's nothing to do it with");
            Notes.sing(n.p, at(n, -3, 1, 4)); Notes.sing(n.p, at(n, 3, 1, 4));
            n.ok(press(n, Move.CRESCENDO, Press.TAP), "Now there is: " + n.told);
        });
        n.finish(20, () -> {
            int tier = SonicMoves.tier(n.p);
            n.ok(NewHero.hurt(foe) >= SonicGeometry.crossing(tier, 2) + 2 + tier - .5, "They're struck, and crossed: " + NewHero.hurt(foe));
            n.ok(NewHero.hurt(foe) < 30, "but not over and over: " + NewHero.hurt(foe));
            n.ok(Notes.left(n.p).isEmpty(), "and that's all of them used");
        });
    }

    @GameTest(template = T, batch = "sonicwork.meets", timeoutTicks = 120)
    public static void builtTheyAllGetThereTogether(GameTestHelper h) {
        NewHero n = hero(h, 10);
        LivingEntity foe = n.foe(1, 8, true);
        n.check(() -> {
            Notes.sing(n.p, at(n, -4, 1, 1)); Notes.sing(n.p, at(n, 5, 1, 5)); Notes.sing(n.p, at(n, 0, 1, 4));
            n.look(foe.getBoundingBox().getCenter());
            n.ok(hold(n, Move.CRESCENDO), "Drawing it in: " + n.told);
        });
        n.after(25, () -> { foe.setHealth(foe.getMaxHealth()); let(n, Move.CRESCENDO); });
        n.finish(40, () -> {
            int tier = SonicMoves.tier(n.p);
            n.ok(NewHero.hurt(foe) >= SonicGeometry.crossing(tier, 4) + 2, "Four rings, all on them at the same moment: " + NewHero.hurt(foe) + " against " + SonicGeometry.crossing(tier, 4));
        });
    }

    @GameTest(template = T, batch = "sonicwork.crescendoways", timeoutTicks = 90)
    public static void fromAboveOnTheFrontOfItStoppedAndThroughThem(GameTestHelper h) {
        NewHero n = hero(h, 10);
        LivingEntity foe = n.foe(1, 1.5, true);
        n.check(() -> {
            Notes.sing(n.p, at(n, -3, 1, 4)); Notes.sing(n.p, at(n, 3, 1, 4));
            n.lift(3);
            n.ok(press(n, Move.CRESCENDO, Press.AIR), "Down: " + n.told);
        });
        n.after(5, () -> { n.p.setPos(n.at(5, 2, 2)); n.p.setOnGround(true); });
        n.after(8, () -> {
            n.ok(NewHero.hurt(foe) > 6, "They land on it: " + NewHero.hurt(foe));
            n.ok(Notes.theirs(n.p).stream().filter(q -> q.hard && q.kind != Kind.SELF).allMatch(q -> q.base.subtract(n.p.position()).horizontalDistance() < .5), "and every ring starts there");
        });
        n.after(30, () -> {
            for (Note q : List.copyOf(Notes.theirs(n.p))) Notes.end(q, false);
            foe.setHealth(foe.getMaxHealth());
            Note there = Notes.sing(n.p, foe.position().add(3, 1, 0)); there.phase = 7.5;
            n.ok(press(n, Move.CRESCENDO, Press.SNEAK), "Everything stops");
            n.ok(foe.hasEffect(MobEffects.MOVEMENT_SLOWDOWN) && foe.getEffect(MobEffects.MOVEMENT_SLOWDOWN).getAmplifier() >= 6, "and so does whoever's standing in one");
        });
        n.after(34, () -> {
            Note there = Notes.left(n.p).getFirst();
            n.ok(there.rate == 0 && there.phase < 10, "It's hanging there: " + there.phase);
            foe.setHealth(foe.getMaxHealth());
            Press.dodge(n.p, foe);
            n.ok(press(n, Move.CRESCENDO, Press.DODGE), "All of it, through them: " + n.told);
            n.ok(NewHero.hurt(foe) >= 4 + SonicMoves.tier(n.p) + 3 && Notes.left(n.p).isEmpty(), "and it's used: " + NewHero.hurt(foe));
            foe.moveTo(n.at(5, 2, 5)); foe.setHealth(foe.getMaxHealth());
            Notes.sing(n.p, at(n, 3, 1, 4));
            n.ok(press(n, Move.CRESCENDO, Press.SPRINT) && n.p.getDeltaMovement().z > .5, "They're on the front of it: " + n.p.getDeltaMovement());
        });
        for (int i = 35; i < 42; i++) n.after(i, () -> n.p.setPos(n.p.position().add(0, 0, .6)));
        n.finish(43, () -> n.ok(NewHero.hurt(foe) > 6, "and whoever's in the way knows it: " + NewHero.hurt(foe)));
    }

    // ---- Encore

    @GameTest(template = T, batch = "sonicwork.encore", timeoutTicks = 280)
    public static void fullEverythingTheyveSungIsSungAgainAndThenThereIsNoVoice(GameTestHelper h) {
        NewHero n = hero(h, 1);
        n.check(() -> {
            for (int i = 0; i < 5; i++) Notes.sing(n.p, at(n, -4 + 2 * i, 1, 5));
            n.ok(Notes.theirs(n.p).size() == 2, "Two's all they can have");
            n.ok(!N.surge(n.p, false), "and it isn't full");
            N.glow(n.p, 1);
            Press.down(n.p, Move.CRY.key);
            n.ok(SonicMoves.followUp(new com.jayptucker.heroesevolved.ability.AbilityUseContext(n.p, ModAbilities.SONIC_RESONANCE_ID, 1, false), Move.LISTEN) && N.surging(n.p), "Both at once, and it's an Encore: " + n.told);
            Press.forget(n.p);
            n.ok(Notes.theirs(n.p).size() == 5, "All five of them: " + Notes.theirs(n.p).size());
        });
        n.after(Notes.ENCORE - 5, () -> n.ok(N.surging(n.p) && Notes.theirs(n.p).stream().filter(q -> q.kind == Kind.ECHO).count() == 3, "Still at it"));
        n.after(Notes.ENCORE + 4, () -> {
            n.ok(N.endSurge(n.p), "Enough");
            n.ok(Notes.theirs(n.p).stream().noneMatch(q -> q.kind == Kind.ECHO), "They've stopped");
            n.ok(N.spent(n.p) && !SonicMoves.canUse(new com.jayptucker.heroesevolved.ability.AbilityUseContext(n.p, ModAbilities.SONIC_RESONANCE_ID, 1, false), Move.CRY), "and so has their voice");
        });
        n.finish(Notes.ENCORE + Notes.HOARSE + 14, () -> n.ok(!N.spent(n.p), "for a couple of seconds"));
    }

    @GameTest(template = T, batch = "sonicwork.encoremost", timeoutTicks = 380)
    public static void anEncoreCantGoOnForEver(GameTestHelper h) {
        NewHero n = hero(h, 1);
        n.check(() -> { Notes.sing(n.p, at(n, 0, 1, 5)); N.glow(n.p, 1); n.ok(N.surge(n.p, false), "Encore"); });
        n.after(Notes.ENCORE_MOST - 10, () -> n.ok(N.surging(n.p), "Long past what's good for them"));
        n.finish(Notes.ENCORE_MOST + 6, () -> { n.ok(!N.surging(n.p) && N.spent(n.p), "and it's over"); n.ok(N.pool(n.p).spentUntil - Notes.now(n.p) > Notes.HOARSE + 100, "They'll be quiet for as long as they went on: " + (N.pool(n.p).spentUntil - Notes.now(n.p))); });
    }

    // ---- Listening

    @GameTest(template = T, batch = "sonicwork.listen", timeoutTicks = 60)
    public static void whatMakesASoundShowsAndWhatDoesntIsntThere(GameTestHelper h) {
        NewHero n = hero(h, 1);
        Mob still = n.foe(3, 6, true), hunting = n.foe(-3, 6, true);
        n.check(() -> {
            hunting.setTarget(n.p);
            n.ok(press(n, Move.LISTEN, Press.TAP), "Listening");
            n.ok(PrivateGlow.shows(n.p, hunting), "There's one after them");
            n.ok(!PrivateGlow.shows(n.p, still), "and one that hasn't made a sound");
            n.lift(3);
            Mob under = n.foe(0, 1, true); under.setPos(n.at(5, 2, 3));
            n.ok(press(n, Move.LISTEN, Press.AIR) && PrivateGlow.shows(n.p, under) && PrivateGlow.shows(n.p, still), "From up there it's everything, moving or not");
            n.p.setPos(n.at(5, 2, 2)); n.p.setOnGround(true);
        });
        n.finish(1, () -> {});
    }

    @GameTest(template = T, batch = "sonicwork.listenways", timeoutTicks = 60)
    public static void softFeetOneVoiceAndTheNextBlow(GameTestHelper h) {
        NewHero n = hero(h, 6);
        Mob foe = n.foe(0, 3, true);
        n.check(() -> {
            double loud = n.p.getVisibilityPercent(foe);
            n.ok(press(n, Move.LISTEN, Press.SPRINT) && Listening.soft(n.p) && n.p.getVisibilityPercent(foe) < loud * .6, "Nobody hears their feet");
            Mob named = n.foe(3, 8, true);
            named.setCustomName(Component.literal("Fenwick"));
            n.look(named.getEyePosition());
            n.ok(Listening.voice(n.p) == named && press(n, Move.LISTEN, Press.SNEAK) && PrivateGlow.shows(n.p, named), "One voice: " + n.told);
            Press.dodge(n.p, foe);
            n.ok(press(n, Move.LISTEN, Press.DODGE) && Listening.ready(n.p), "They're listening for the next one");
            n.p.invulnerableTime = 0;
            n.p.hurt(n.p.damageSources().mobAttack(foe), 5);
            n.ok(n.p.getHealth() == n.p.getMaxHealth() && !Listening.ready(n.p), "and it misses");
            n.p.invulnerableTime = 0;
            n.p.hurt(n.p.damageSources().mobAttack(foe), 5);
            n.ok(n.p.getHealth() < n.p.getMaxHealth(), "but only that one");
        });
        n.finish(1, () -> {});
    }

    // ---- Getting around, and the fighting

    @GameTest(template = T, batch = "sonicwork.ride", timeoutTicks = 40)
    public static void aRingTakesThemWithIt(GameTestHelper h) {
        NewHero n = hero(h, 6), low = hero(h, 5);
        n.check(() -> { n.p.setSprinting(true); low.p.setSprinting(true); Notes.sing(n.p, at(n, 0, 1, -1.6)); Notes.sing(low.p, at(n, 0, 1, -1.6)); });
        n.finish(9, () -> {
            boolean no = N.throat(low.p).carriedAt < 0;
            low.clean();
            n.ok(N.throat(n.p).carriedAt > 0 && n.p.getDeltaMovement().z > .4, "It went by, and they stepped on: " + n.p.getDeltaMovement());
            n.ok(no, "but not before Level 6");
        });
    }

    @GameTest(template = T, batch = "sonicwork.style", timeoutTicks = 90)
    public static void clapStompAndShout(GameTestHelper h) {
        NewHero n = hero(h, 6);
        LivingEntity foe = n.foe(0, 1.8, true);
        float[] was = new float[2];
        n.check(() -> { n.ok(FightingStyles.of(n.p) == SonicStyle.STYLE, "It's their own"); n.ok(SonicStyle.STYLE.strike(n.p) >= 0, "By their ear"); was[0] = NewHero.hurt(foe); n.ok(was[0] > .7, "It's loud: " + was[0]); });
        n.after(7, () -> { n.ok(SonicStyle.STYLE.strike(n.p) >= 0, "A foot down"); was[1] = NewHero.hurt(foe); n.ok(was[1] > was[0], "and it comes up through theirs"); });
        n.after(14, () -> {
            for (Note q : List.copyOf(Notes.theirs(n.p))) Notes.end(q, false);
            Note there = Notes.sing(n.p, foe.position().add(3, 1, 0)); there.phase = 7.5;
            float before = NewHero.hurt(foe);
            // The clap crossed nothing, or they'd be too fresh from it.
            N.throat(n.p).crossed.clear();
            n.ok(SonicStyle.STYLE.strike(n.p) >= 0, "From the chest");
            near(n, NewHero.hurt(foe) - before, SonicGeometry.crossing(SonicMoves.tier(n.p), 2), .3, "In a ring, a shout's the other one");
        });
        n.finish(30, () -> {
            n.ok(SonicStyle.STYLE.dodge(n.p, FightingStyles.Dodge.LEFT), "Half a step, late");
            n.ok(Notes.theirs(n.p).stream().anyMatch(q -> q.kind == Kind.GHOST), "and there's a hum where they were");
        });
    }
}

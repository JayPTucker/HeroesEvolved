package com.jayptucker.heroesevolved.radiation;

import com.jayptucker.heroesevolved.ability.AbilityUseResult;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.radiation.RadiationMoves.Move;
import com.jayptucker.heroesevolved.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Induced Radioactivity on the kit: it builds, every move lets some out in a different shape, and a dose is passed on as one less. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class RadiationReworkGameTests {
    private static final String T = "rewind_empty";
    private static NewHero hero(GameTestHelper h, int level, double core, String... nodes) {
        NewHero n = new NewHero(h, ModAbilities.RADIATION_ID, level, nodes);
        Core.set(n.p, core);
        return n;
    }
    private static void near(NewHero n, double is, double want, double slack, String what) { n.ok(Math.abs(is - want) <= slack, what + ": " + is + ", not " + want); }

    // ---- The rule

    @GameTest(template = T, batch = "radrework.builds", timeoutTicks = 260)
    public static void itBuildsInAFightAndSettlesOutOfOne(GameTestHelper h) {
        NewHero n = hero(h, 10, 30);
        Core.fought(n.p);
        n.after(41, () -> {
            near(n, Core.in(n.p), 34, .6, "Two a second in a fight");
            n.p.hurt(n.p.damageSources().mobAttack(n.foe(3, 5, true)), 4);
            near(n, Core.in(n.p), 38, .8, "and one for every half-heart they lose");
            Core.CORE.body(n.p).fought = -1000;
        });
        n.finish(142, () -> n.ok(Core.in(n.p) < 36, "Out of a fight it settles by itself: " + Core.in(n.p)));
    }

    @GameTest(template = T, batch = "radrework.worth")
    public static void theHotterTheyAreTheHarderItLands(GameTestHelper h) {
        NewHero n = hero(h, 10, 0);
        n.check(() -> {
            n.foe(0, 4, true);
            double stamina = PlayerEnergyService.getStamina(n.p);
            n.ok(RadiationMoves.press(n.p, Move.HEAT, Press.TAP), "Radiant Heat, with nothing behind it");
        });
        n.finish(4, () -> {
            LivingEntity foe = n.h.getLevel().getEntitiesOfClass(LivingEntity.class, n.p.getBoundingBox().inflate(6), t -> t instanceof net.minecraft.world.entity.monster.Pillager).getFirst();
            near(n, NewHero.hurt(foe), 3, .2, "It still lands for three");
            n.ok(RadiationGeometry.worth(90, 10) == 9 && RadiationGeometry.worth(100, 1) == 7.5, "One more for every fifteen, up to four and half their Level");
        });
    }

    @GameTest(template = T, batch = "radrework.heat")
    public static void radiantHeatTakesEveryoneInFrontAndNobodyBehind(GameTestHelper h) {
        NewHero n = hero(h, 10, 60);
        LivingEntity a = n.foe(.8, 4, true), b = n.foe(-1, 5, true), behind = n.foe(0, -1.8, true);
        double stamina = PlayerEnergyService.getStamina(n.p);
        n.check(() -> n.ok(n.press("radiation_radiant_touch") == AbilityUseResult.SUCCESS, "The key works: " + n.told));
        n.after(2, () -> { n.release("radiation_radiant_touch"); n.ok(ArmPosePayload.playing(n.p) == ArmPose.RAD_PALMS, "In its own gesture: " + ArmPosePayload.playing(n.p)); });
        n.finish(6, () -> {
            near(n, NewHero.hurt(a), 7, .3, "Three, and four for sixty Core");
            n.ok(NewHero.hurt(b) > 6 && NewHero.hurt(behind) == 0, "Everyone in front, and not whoever's behind");
            n.ok(RadiationSickness.depth(a) == 3, "And it's in them: " + RadiationSickness.depth(a));
            n.ok(Core.in(n.p) < 52 && Core.in(n.p) > 46, "Ten of it is out: " + Core.in(n.p));
            n.ok(PlayerEnergyService.getStamina(n.p) >= stamina, "It costs no stamina");
        });
    }

    @GameTest(template = T, batch = "radrework.passes", timeoutTicks = 160)
    public static void aDoseGoesDownByOneAndIsPassedOnAsOneLess(GameTestHelper h) {
        NewHero n = hero(h, 10, 10);
        LivingEntity a = n.foe(0, 4, true), b = n.foe(1.6, 4, true), c = n.foe(3.2, 4, true), far = n.foe(-3.6, 1, true);
        n.check(() -> n.ok(RadiationSickness.give(a, n.p, 5) && RadiationSickness.depth(a) == 5, "All five"));
        n.after(6, () -> n.ok(RadiationSickness.depth(b) == 0, "Not straight away"));
        n.after(24, () -> n.ok(RadiationSickness.depth(b) > 0 && RadiationSickness.depth(b) < 5 && NewHero.hurt(a) > 0, "The one beside has it, one less: " + RadiationSickness.depth(b)));
        n.finish(130, () -> {
            n.ok(NewHero.hurt(c) > 0, "It went on to the one beside them");
            n.ok(NewHero.hurt(a) > NewHero.hurt(b) && NewHero.hurt(b) > NewHero.hurt(c), "And got less each time: " + NewHero.hurt(a) + ", " + NewHero.hurt(b) + ", " + NewHero.hurt(c));
            n.ok(NewHero.hurt(far) == 0, "Whoever stays away hasn't got it");
            n.ok(RadiationSickness.depth(a) + RadiationSickness.depth(b) + RadiationSickness.depth(c) == 0, "And it runs out: nobody catches the same one twice");
        });
    }

    @GameTest(template = T, batch = "radrework.redline", timeoutTicks = 420)
    public static void redLineIsFreeAndThenItHasToGoSomewhere(GameTestHelper h) {
        NewHero n = hero(h, 10, 80);
        LivingEntity foe = n.foe(0, 4, true);
        n.check(() -> n.ok(!Core.CORE.surge(n.p, false), "Not under ninety"));
        n.after(1, () -> Core.set(n.p, 95));
        n.after(3, () -> {
            n.press("radiation_radiant_touch");
            n.press("radiation_pulse");
            n.ok(Core.CORE.surging(n.p), "Radiant Heat and Fission Leap together: " + n.told);
        });
        n.after(30, () -> {
            n.release("radiation_radiant_touch"); n.release("radiation_pulse");
            RadiationMoves.press(n.p, Move.HEAT, Press.TAP);
            n.ok(Core.in(n.p) == 100 && !RadiationService.isDetonating(n.p), "Nothing goes out, and it doesn't go off");
            Core.CORE.endSurge(n.p);
            n.ok(Core.falling(n.p), "Then there are five seconds");
        });
        n.after(125, () -> n.ok(Core.falling(n.p), "Still five seconds"));
        n.finish(136, () -> {
            n.ok(Core.kneeling(n.p) && n.p.isAlive(), "It went off in their hands, and they're on their knees");
            n.ok(!RadiationMoves.canUse(new com.jayptucker.heroesevolved.ability.AbilityUseContext(n.p, ModAbilities.RADIATION_ID, 3, false), Move.HEAT), "And can't use it");
            n.ok(NewHero.hurt(foe) > 8, "Whoever was near had it: " + NewHero.hurt(foe));
        });
    }

    @GameTest(template = T, batch = "radrework.redline_kept")
    public static void gettingUnderHalfInTimeCostsNothing(GameTestHelper h) {
        NewHero n = hero(h, 10, 95);
        n.after(2, () -> n.ok(Core.CORE.surge(n.p, false), "Red Line"));
        n.after(6, () -> { Core.CORE.endSurge(n.p); Core.set(n.p, 40); });
        n.finish(20, () -> n.ok(!Core.falling(n.p) && !Core.kneeling(n.p), "It's done, and they're on their feet"));
    }

    // ---- The moves

    @GameTest(template = T, batch = "radrework.melt")
    public static void oneFingerMeltsBoilsAndSmelts(GameTestHelper h) {
        NewHero n = hero(h, 10, 60);
        BlockPos at = n.p.blockPosition().offset(0, 1, 3);
        h.getLevel().setBlock(at, Blocks.BLUE_ICE.defaultBlockState(), 3);
        n.p.setShiftKeyDown(true);
        Press.down(n.p, Move.HEAT.key);
        n.check(() -> n.ok(RadiationMoves.press(n.p, Move.HEAT, Press.SNEAK), "One finger"));
        n.finish(60, () -> {
            boolean gone = !h.getLevel().getBlockState(at).is(Blocks.BLUE_ICE);
            h.getLevel().removeBlock(at, false);
            n.ok(gone, "The ice has melted");
        });
    }

    @GameTest(template = T, batch = "radrework.leap", timeoutTicks = 80)
    public static void fissionLeapGoesOutThroughTheFeet(GameTestHelper h) {
        NewHero n = hero(h, 10, 60, RadiationSkills.STEPPING);
        LivingEntity foe = n.foe(1.5, 1, true);
        n.check(() -> RadiationLeap.launch(n.p, 0));
        n.after(1, () -> n.ok(NewHero.hurt(foe) > 2 && RadiationSickness.depth(foe) == 2, "Whoever's at their feet has it: " + NewHero.hurt(foe)));
        n.after(6, () -> {
            n.lift(2.2);
            double had = Core.in(n.p);
            n.p.setOnGround(false);
            n.ok(Press.of(n.p) == Press.AIR && RadiationMoves.has(n.p, RadiationSkills.STEPPING), "In the air: " + Press.of(n.p) + ", " + RadiationMoves.has(n.p, RadiationSkills.STEPPING));
            n.ok(RadiationLeap.again(n.p), "Stepping Stones: again, in the air");
            n.ok(Core.in(n.p) < had - 4, "for a bit more of it");
        });
        n.finish(40, () -> n.ok(!RadiationLeap.again(n.p), "Not for ever"));
    }

    @GameTest(template = T, batch = "radrework.slam", timeoutTicks = 100)
    public static void aSlamLeavesTheGroundHot(GameTestHelper h) {
        NewHero n = hero(h, 10, 60);
        LivingEntity foe = n.foe(2.5, 0, true);
        n.check(() -> RadiationLeap.slam(n.p));
        LivingEntity[] late = new LivingEntity[1];
        n.after(2, () -> {
            n.ok(NewHero.hurt(foe) > 6 && RadiationSickness.depth(foe) == 3, "It lands on whoever's there: " + NewHero.hurt(foe) + ", " + RadiationSickness.depth(foe));
            n.ok(RadiationService.inOwnZone(n.p, n.p.position()), "and the ground's hot");
            late[0] = n.foe(-2, 0, true);
        });
        n.finish(50, () -> n.ok(NewHero.hurt(late[0]) > 0, "Whoever walks in after has it too"));
    }

    @GameTest(template = T, batch = "radrework.pulse", timeoutTicks = 60)
    public static void thePulseShovesThemAndAFriendIsLeftAlone(GameTestHelper h) {
        NewHero n = new NewHero(h, ModAbilities.RADIATION_ID, 10, true), friend = new NewHero(h, ModAbilities.FLIGHT_ID, 5, true);
        Core.set(n.p, 60);
        friend.p.setPos(n.p.position().add(-2, 0, 2));
        n.ally(friend);
        LivingEntity foe = n.foe(4, 1, true);
        friend.p.addEffect(new MobEffectInstance(MobEffects.POISON, 400));
        n.check(() -> Pulses.fire(n.p, false));
        n.after(2, () -> {
            n.ok(NewHero.hurt(foe) > 2, "It reaches them: " + NewHero.hurt(foe));
            n.ok(friend.p.getHealth() == friend.p.getMaxHealth(), "It goes round a friend");
            n.ok(Pulses.patient(n.p) == friend.p, "Who's poisoned");
            n.ok(RadiationMoves.press(n.p, Move.PULSE, Press.SNEAK), "Give it here");
        });
        n.finish(40, () -> { boolean well = !friend.p.hasEffect(MobEffects.POISON); friend.clean(); n.ok(well, "It's gone out of them"); });
    }

    @GameTest(template = T, batch = "radrework.beam", timeoutTicks = 80)
    public static void theBeamGoesThroughEverybodyAndRunsUntilTheyreCool(GameTestHelper h) {
        NewHero n = hero(h, 10, 70);
        LivingEntity a = n.foe(0, 4, true), b = n.foe(0, 8, true);
        n.check(() -> n.ok(n.press("radiation_meltdown_beam") == AbilityUseResult.SUCCESS, "The key works: " + n.told));
        n.after(30, () -> {
            n.ok(NewHero.hurt(a) > 3 && NewHero.hurt(b) > 3, "Everyone in the line: " + NewHero.hurt(a) + ", " + NewHero.hurt(b));
            n.ok(ArmPosePayload.playing(n.p) == ArmPose.RAD_BEAM, "In its own gesture: " + ArmPosePayload.playing(n.p));
            n.ok(Core.in(n.p) < 66, "It's going out: " + Core.in(n.p));
            n.release("radiation_meltdown_beam");
        });
        n.finish(40, () -> n.ok(ArmPosePayload.playing(n.p) != ArmPose.RAD_BEAM, "Let go, and it stops"));
    }

    @GameTest(template = T, batch = "radrework.sweep", timeoutTicks = 60)
    public static void aSweepTouchesEachOfThemOnce(GameTestHelper h) {
        NewHero n = hero(h, 10, 60);
        LivingEntity a = n.foe(-4, 6, true), b = n.foe(0, 7, true), c = n.foe(4, 6, true);
        n.check(() -> n.ok(RadiationMoves.press(n.p, Move.BEAM, Press.SPRINT), "Right across"));
        n.finish(20, () -> { for (LivingEntity t : new LivingEntity[] {a, b, c}) n.ok(NewHero.hurt(t) > 3 && NewHero.hurt(t) < 11, "Once each: " + NewHero.hurt(t)); });
    }

    @GameTest(template = T, batch = "radrework.mass", timeoutTicks = 80)
    public static void aPieceOfItGoesOffWhereItLands(GameTestHelper h) {
        NewHero n = hero(h, 10, 80, RadiationSkills.CLUSTER);
        LivingEntity foe = n.foe(0, 7, true), beside = n.foe(2, 7, true);
        n.check(() -> n.ok(RadiationMoves.press(n.p, Move.MASS, Press.TAP), "Out it comes"));
        n.after(9, () -> n.ok(NewHero.hurt(foe) == 0, "It takes a moment to come"));
        n.finish(45, () -> {
            n.ok(NewHero.hurt(foe) > 8 && NewHero.hurt(beside) > 6, "It goes off on them and whoever's beside: " + NewHero.hurt(foe) + ", " + NewHero.hurt(beside));
            n.ok(Core.in(n.p) < 60, "And it's thirty less: " + Core.in(n.p));
        });
    }

    @GameTest(template = T, batch = "radrework.hands", timeoutTicks = 100)
    public static void putInTheirHandsItGoesOffInTwoSeconds(GameTestHelper h) {
        NewHero n = hero(h, 10, 80);
        LivingEntity foe = n.foe(0, 2, true);
        n.check(() -> { Press.dodge(n.p, foe); n.ok(RadiationMoves.press(n.p, Move.MASS, Press.DODGE), "Hold this: " + n.told); });
        n.after(30, () -> n.ok(NewHero.hurt(foe) == 0, "Not yet"));
        n.finish(46, () -> n.ok(NewHero.hurt(foe) > 8, "There it goes: " + NewHero.hurt(foe)));
    }

    @GameTest(template = T, batch = "radrework.fuse", timeoutTicks = 100)
    public static void withAFuseItWaitsUntilTheySay(GameTestHelper h) {
        NewHero n = hero(h, 10, 80, RadiationSkills.FUSE);
        n.p.setXRot(35);
        n.check(() -> RadiationMoves.press(n.p, Move.MASS, Press.TAP));
        LivingEntity[] foe = new LivingEntity[1];
        n.after(50, () -> {
            var lump = com.jayptucker.heroesevolved.newpower.Casts.all(Masses.Lump.class).stream().filter(l -> l.p == n.p).findFirst();
            n.ok(lump.isPresent() && lump.get().waiting, "It's lying there");
            Vec3 at = lump.get().at.subtract(n.p.position());
            foe[0] = n.foe(at.x + 2.4, at.z, true);
            n.ok(Masses.again(n.p), "Now");
        });
        n.finish(53, () -> n.ok(NewHero.hurt(foe[0]) > 6, "It went off: " + NewHero.hurt(foe[0])));
    }

    @GameTest(template = T, batch = "radrework.swallow", timeoutTicks = 100)
    public static void aBombGoesIntoThem(GameTestHelper h) {
        NewHero n = hero(h, 10, 20);
        var tnt = EntityType.TNT.create(h.getLevel());
        tnt.setFuse(15); tnt.setPos(n.at(5, 2, 5)); n.add(tnt);
        n.check(() -> { Press.down(n.p, Move.MASS.key); n.ok(RadiationMoves.press(n.p, Move.MASS, Press.SNEAK), "Arms open"); });
        n.finish(25, () -> n.ok(!tnt.isAlive() && n.p.getHealth() == n.p.getMaxHealth() && Core.in(n.p) > 50, "It's in them now: " + Core.in(n.p)));
    }

    // ---- The tree

    @GameTest(template = T, batch = "radrework.vents", timeoutTicks = 80)
    public static void aCrowdInOneVentAndAChainOfThem(GameTestHelper h) {
        NewHero n = hero(h, 10, 60, RadiationSkills.SEARING_PALMS, RadiationSkills.HEAT_VENT, RadiationSkills.CHAIN_VENT);
        LivingEntity a = n.foe(0, 4, true), b = n.foe(1, 4, true), c = n.foe(-1, 4, true), aside = n.foe(3, 2, true);
        n.check(() -> { RadiationSickness.give(b, n.p, 1); RadiationMoves.press(n.p, Move.HEAT, Press.TAP); });
        n.finish(4, () -> {
            n.ok(Core.in(n.p) < 42, "Twice as much is out: " + Core.in(n.p));
            n.ok(NewHero.hurt(c) > 9.5, "and it's half as hard again: " + NewHero.hurt(c));
            n.ok(NewHero.hurt(aside) > 0, "And the sick one goes off, on whoever's next to them");
        });
    }

    @GameTest(template = T, batch = "radrework.straight", timeoutTicks = 60)
    public static void overEightyOneBlockOfWallIsNothing(GameTestHelper h) {
        NewHero n = hero(h, 14, 90, RadiationSkills.STRAIGHT);
        for (int x = 3; x <= 7; x++) for (int y = 2; y <= 5; y++) h.setBlock(new BlockPos(x, y, 5), Blocks.STONE);
        LivingEntity foe = n.foe(0, 5, true);
        n.check(() -> RadiationMoves.press(n.p, Move.HEAT, Press.TAP));
        n.after(3, () -> {
            n.ok(NewHero.hurt(foe) > 5, "Straight through: " + NewHero.hurt(foe));
            foe.setHealth(foe.getMaxHealth()); foe.invulnerableTime = 0; RadiationSickness.take(foe); Core.set(n.p, 60);
            RadiationMoves.press(n.p, Move.HEAT, Press.TAP);
        });
        n.finish(6, () -> {
            for (int x = 3; x <= 7; x++) for (int y = 2; y <= 5; y++) h.setBlock(new BlockPos(x, y, 5), Blocks.AIR);
            n.ok(NewHero.hurt(foe) == 0, "Under it, a wall's a wall: " + NewHero.hurt(foe));
        });
    }

    @GameTest(template = T, batch = "radrework.kiln", timeoutTicks = 100)
    public static void kilnSoftensWhatTheyreWearing(GameTestHelper h) {
        NewHero n = hero(h, 10, 90, RadiationSkills.KILN);
        LivingEntity foe = n.foe(0, 3, true);
        foe.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_CHESTPLATE));
        n.check(() -> { Press.down(n.p, Move.HEAT.key); RadiationMoves.press(n.p, Move.HEAT, Press.TAP); });
        int[] armour = new int[1];
        n.after(3, () -> armour[0] = foe.getArmorValue());
        n.finish(35, () -> {
            boolean soft = foe.getArmorValue() * 2 <= armour[0] + 1 && armour[0] > 0;
            Press.up(n.p, Move.HEAT.key);
            n.ok(soft, "Half as good: " + foe.getArmorValue() + " of " + armour[0]);
        });
    }

    @GameTest(template = T, batch = "radrework.steady", timeoutTicks = 60)
    public static void steadyHandsStopItAndHotStartStartsIt(GameTestHelper h) {
        NewHero n = hero(h, 14, 10, RadiationSkills.HOT_START, RadiationSkills.STEADY_HANDS);
        n.check(() -> {
            Core.fought(n.p);
            n.ok(Core.in(n.p) == 40, "Into a fight with forty: " + Core.in(n.p));
            n.ok(RadiationSkills.activate(n.p, RadiationSkills.STEADY_HANDS, 3), "Hands together");
        });
        n.after(20, () -> { RadiationMoves.press(n.p, Move.HEAT, Press.TAP); n.p.hurt(n.p.damageSources().magic(), 4); });
        n.finish(26, () -> n.ok(Core.in(n.p) == 40, "It hasn't moved: " + Core.in(n.p)));
    }

    @GameTest(template = T, batch = "radrework.breeder", timeoutTicks = 400)
    public static void breederGoesStraightIntoRedLineOnTheHouse(GameTestHelper h) {
        NewHero n = hero(h, 18, 60, RadiationSkills.BREEDER);
        n.check(() -> { RadiationService.addMass(n.p, 60); });
        n.after(3, () -> n.ok(Core.CORE.surging(n.p) && !RadiationService.isDetonating(n.p), "Past a hundred is only the line"));
        n.finish(200, () -> n.ok(!Core.CORE.surging(n.p) && !Core.falling(n.p) && !Core.kneeling(n.p) && Core.in(n.p) <= 45, "And there's no price: " + Core.in(n.p)));
    }

    @GameTest(template = T, batch = "radrework.carrier", timeoutTicks = 120)
    public static void aCarrierGivesItAsDeepAsTheyHaveIt(GameTestHelper h) {
        NewHero n = hero(h, 14, 40, RadiationSkills.CARRIER, RadiationSkills.SUPERCRITICAL);
        LivingEntity a = n.foe(0, 4, true), b = n.foe(1.5, 4, true);
        n.check(() -> {
            n.ok(!RadiationSkills.canUse(n.p, RadiationSkills.CARRIER), "Nobody's sick yet");
            RadiationSickness.give(a, n.p, 3);
            n.look(a.getBoundingBox().getCenter());
            n.ok(RadiationSkills.canUse(n.p, RadiationSkills.CARRIER) && RadiationSkills.activate(n.p, RadiationSkills.CARRIER, 3), "That one: " + n.told);
        });
        n.finish(40, () -> n.ok(RadiationSickness.carrier(a) && NewHero.hurt(b) > 0, "Whoever they go near has it"));
    }

    @GameTest(template = T, batch = "radrework.supercritical", timeoutTicks = 60)
    public static void overEightyWhoeverTheyFinishGoesOff(GameTestHelper h) {
        NewHero n = hero(h, 18, 85, RadiationSkills.SUPERCRITICAL);
        LivingEntity dead = n.foe(0, 5, true), near = n.foe(2, 5, true);
        n.check(() -> RadiationSkills.onKill(n.p, dead));
        n.finish(6, () -> {
            n.ok(NewHero.hurt(near) > 4, "Everyone round them: " + NewHero.hurt(near));
            n.ok(Core.in(n.p) >= 94, "and ten back: " + Core.in(n.p));
        });
    }

    // ---- Hot Hands, and what isn't written down

    @GameTest(template = T, batch = "radrework.style", timeoutTicks = 60)
    public static void everyBlowLeavesSomeOfIt(GameTestHelper h) {
        NewHero n = hero(h, 10, 50);
        LivingEntity foe = n.foe(0, 1.8, true);
        n.check(() -> {
            n.ok(com.jayptucker.heroesevolved.combat.FightingStyles.of(n.p) == HotHandsStyle.STYLE, "Hot Hands is their style");
            HotHandsStyle.STYLE.strike(n.p);
        });
        n.finish(6, () -> n.ok(NewHero.hurt(foe) > 1 && RadiationSickness.depth(foe) == 1 && Core.in(n.p) < 49, "It hurts, it's in them, and it's out of you: " + NewHero.hurt(foe) + ", " + RadiationSickness.depth(foe) + ", " + Core.in(n.p)));
    }

    @GameTest(template = T, batch = "radrework.slag", timeoutTicks = 60)
    public static void fiveTimesIntoTheSameStoneAndItsSlag(GameTestHelper h) {
        NewHero n = hero(h, 10, 100);
        BlockPos under = n.p.blockPosition().below();
        var was = h.getLevel().getBlockState(under);
        h.getLevel().setBlock(under, Blocks.STONE.defaultBlockState(), 3);
        n.check(() -> { for (int i = 0; i < 5; i++) RadiationHidden.letDown(n.p); });
        n.finish(2, () -> {
            boolean slag = h.getLevel().getBlockState(under).is(ModBlocks.GLOWING_SLAG.get());
            h.getLevel().setBlock(under, was, 3);
            n.ok(slag, "Glowing slag");
        });
    }
}

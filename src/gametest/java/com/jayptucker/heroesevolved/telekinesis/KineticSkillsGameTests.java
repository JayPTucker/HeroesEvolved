package com.jayptucker.heroesevolved.telekinesis;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.AbilityUseResult;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.combat.FightingStyles;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.skills.SkillCatalog;
import com.jayptucker.heroesevolved.telekinesis.KineticMoves.Move;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.stream.Stream;

import static com.jayptucker.heroesevolved.telekinesis.KineticGeometry.HANDS_UP_FOR;
import static com.jayptucker.heroesevolved.telekinesis.KineticGeometry.PIN_HOLD;
import static com.jayptucker.heroesevolved.telekinesis.KineticGeometry.SKYFALL_HAUL;
import static com.jayptucker.heroesevolved.telekinesis.KineticGeometry.SKYFALL_IMPACT;
import static com.jayptucker.heroesevolved.telekinesis.KineticGeometry.UP_FOR;
import static com.jayptucker.heroesevolved.telekinesis.KineticGeometry.WEIGHTLESS_FOR;
import static com.jayptucker.heroesevolved.telekinesis.KineticKeysGameTests.*;
import static com.jayptucker.heroesevolved.telekinesis.KineticSkills.*;

/** Telekinesis's tree: every skill does what its card says, each evolution changes the move it says it does, and friends come out of all of it well. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class KineticSkillsGameTests {
    private static void cast(NewHero n, String what, boolean crouched) { n.rest(); n.ok(KineticSkills.activate(n.p, what, crouched), what + ": " + n.told); }
    private static void wall(GameTestHelper h, int z) { for (int x = 1; x < 10; x++) for (int y = 2; y < 6; y++) h.setBlock(x, y, z, Blocks.STONE); }

    @GameTest(template = T, batch = "tree.whole", timeoutTicks = 40)
    public static void everySkillsThereAndEveryKeyWorksFromThePouch(GameTestHelper h) {
        var tree = SkillCatalog.nodes(ModAbilities.TELEKINESIS_ID.getPath());
        for (String id : new String[]{FLICK, "telekinesis_1_2", ROUND_UP, "telekinesis_1_0", "telekinesis_on_a_string", THUNDERCLAP, APPLAUSE, SKYFALL, HOT_POTATO, PLATE_SPINNER, SPIKE, HAMMER, LIGHT_FINGERS, PIN, PICKPOCKET, LONG_ARM, WHITE_KNUCKLES,
                HOLD_THAT, BUSY_HANDS, HANDS_UP, LEND_A_HAND, "telekinesis_0_0", STEP, "telekinesis_bastion", UP_YOU_GET, CATCH_ME, BUTTERFINGERS, "telekinesis_with_interest", WEIGHTLESS, "telekinesis_look_no_hands"})
            h.assertTrue(tree.stream().anyMatch(n -> n.id().equals(id)), "It's in the tree: " + id);
        h.assertTrue(tree.stream().filter(n -> n.branch() < 3).count() >= 30, "All thirty: " + tree.size());
        NewHero n = hero(h, 6, FLICK);
        n.check(() -> {
            look(n, 0, 6, 5);
            double had = PlayerEnergyService.getEnergy(n.p);
            var none = n.press("telekinesis_flick");
            n.ok(none != AbilityUseResult.SUCCESS && none != AbilityUseResult.OVEREXERTED_SUCCESS && PlayerEnergyService.getEnergy(n.p) == had, "Nobody there, so it's free: " + none + ", " + n.told + ", " + (had - PlayerEnergyService.getEnergy(n.p)));
            Pillager t = n.foe(0, 6, true);
            look(n, t);
            n.ok(n.press("telekinesis_flick") == AbilityUseResult.SUCCESS && PlayerEnergyService.getEnergy(n.p) < had, "and paid for when there is: " + n.told);
        });
        n.finish(3, () -> {});
    }

    // ---- Collision
    @GameTest(template = T, batch = "tree.flick", timeoutTicks = 60)
    public static void aFlickInTheHeadIsHalfAsHardAgain(GameTestHelper h) {
        NewHero n = hero(h, 6, FLICK);
        Pillager body = n.foe(-2, 7, true), head = n.foe(2, 7, true);
        n.check(() -> { n.look(body.position().add(0, .8, 0)); cast(n, FLICK, false); });
        n.after(6, () -> { n.look(head.getEyePosition().add(0, .1, 0)); cast(n, FLICK, false); });
        n.finish(20, () -> n.ok(NewHero.hurt(body) >= 7 && NewHero.hurt(head) >= NewHero.hurt(body) * 1.4, "Body and head: " + NewHero.hurt(body) + ", " + NewHero.hurt(head)));
    }
    @GameTest(template = T, batch = "tree.carom", timeoutTicks = 80)
    public static void caromComesOffTheWallAtSomebodyElse(GameTestHelper h) {
        NewHero n = hero(h, 6, "telekinesis_flick", "telekinesis_1_2");
        wall(h, 10);
        Pillager t = n.foe(0, 4, false), o = n.foe(4, 5, true);
        n.check(() -> { look(n, t); n.ok(press(n, Move.GRIP, Press.TAP), "Grip: " + n.told); });
        n.after(12, () -> { look(n, 0, 1.2, 8); n.ok(press(n, Move.SHOVE, Press.TAP), "Shove: " + n.told); });
        n.finish(50, () -> n.ok(NewHero.hurt(t) > 0 && NewHero.hurt(o) > 0, "Off the wall, at them: " + NewHero.hurt(t) + ", " + NewHero.hurt(o)));
    }
    @GameTest(template = T, batch = "tree.round", timeoutTicks = 120)
    public static void roundUpTiesAKnotAndASecondPressTossesIt(GameTestHelper h) {
        NewHero n = hero(h, 6, ROUND_UP, FLICK);
        Pillager a = n.foe(-3, 5, false), b = n.foe(3, 5, false);
        n.check(() -> { n.look(n.p.position().add(0, .05, 5)); cast(n, ROUND_UP, false); });
        n.after(40, () -> {
            n.ok(a.distanceTo(b) < 2.5, "A knot: " + a.distanceTo(b));
            n.ok(KineticSkills.followUp(new com.jayptucker.heroesevolved.ability.AbilityUseContext(n.p, ModAbilities.TELEKINESIS_ID, 3, false), ROUND_UP), "Again");
        });
        n.finish(52, () -> n.ok(a.getY() - n.p.getY() > 1.5 && b.getY() - n.p.getY() > 1.5, "Up they go: " + (a.getY() - n.p.getY())));
    }
    @GameTest(template = T, batch = "tree.applause", timeoutTicks = 100)
    public static void threeClapsAndEachIsHarder(GameTestHelper h) {
        NewHero n = hero(h, 10, FLICK, APPLAUSE);
        Pillager t = n.foe(0, 4, false);
        float[] was = new float[3];
        n.check(() -> { look(n, t); n.ok(press(n, Move.CLAP, Press.TAP), "One: " + n.told); });
        n.after(14, () -> { was[0] = NewHero.hurt(t); look(n, t); t.invulnerableTime = 0; n.ok(Claps.again(n.p), "Two"); });
        n.after(28, () -> { was[1] = NewHero.hurt(t) - was[0]; look(n, t); t.invulnerableTime = 0; n.ok(Claps.again(n.p), "Three"); });
        n.finish(44, () -> { was[2] = NewHero.hurt(t) - was[0] - was[1]; n.ok(was[1] > was[0] * 1.3 && was[2] > was[1] * 1.3 && !Claps.again(n.p), "Harder, and harder, and that's it: " + was[0] + ", " + was[1] + ", " + was[2]); });
    }
    @GameTest(template = T, batch = "tree.thunder", timeoutTicks = 60)
    public static void thunderclapKnocksEverybodyOver(GameTestHelper h) {
        NewHero n = hero(h, 10, FLICK, THUNDERCLAP);
        Pillager t = n.foe(0, 4, false), o = n.foe(3, 5, false);
        n.check(() -> { look(n, t); n.ok(press(n, Move.CLAP, Press.TAP), "Clap: " + n.told); });
        n.finish(16, () -> n.ok(NewHero.hurt(t) > NewHero.hurt(o) && NewHero.hurt(o) > 0, "The noise of it: " + NewHero.hurt(t) + ", " + NewHero.hurt(o)));
    }
    @GameTest(template = T, batch = "tree.string", timeoutTicks = 100)
    public static void onAStringItComesBack(GameTestHelper h) {
        NewHero n = hero(h, 10, FLICK, "telekinesis_on_a_string");
        Pillager t = n.foe(0, 7, true);
        n.check(() -> { give(n, new ItemStack(Items.IRON_AXE)); look(n, t); });
        n.after(12, () -> n.ok(press(n, Move.SHOVE, Press.TAP) && FarHands.holding(n.p).isEmpty(), "Shove: " + n.told));
        n.finish(60, () -> n.ok(NewHero.hurt(t) >= 6 && FarHands.last(n.p) != null && FarHands.last(n.p).stack.is(Items.IRON_AXE) && all(n, Items.IRON_AXE) == 1, "It's back, and there's only one: " + NewHero.hurt(t) + ", " + all(n, Items.IRON_AXE)));
    }
    @GameTest(template = T, batch = "tree.pockets", timeoutTicks = 120)
    public static void theyNeverTakeTheirHandsOutToFight(GameTestHelper h) {
        NewHero n = hero(h, 10);
        Pillager t = n.foe(0, 2.6, true);
        float[] was = {0};
        // A slap, another, and one finger on the forehead; then, crouched, its feet.
        for (int i = 0; i < 4; i++) {
            int blow = i;
            n.after(1 + i * 16, () -> { t.invulnerableTime = 0; t.setPos(n.p.position().add(0, 0, 2.6)); look(n, t); if (blow == 3) { n.p.setPose(Pose.CROUCHING); n.p.setShiftKeyDown(true); } n.ok(FightingStyles.of(n.p) == PocketStyle.STYLE && PocketStyle.STYLE.strike(n.p) >= 0, "Blow " + blow); });
            n.after(14 + i * 16, () -> { n.ok(NewHero.hurt(t) > was[0], "Blow " + blow + " landed: " + NewHero.hurt(t)); was[0] = NewHero.hurt(t); });
        }
        n.finish(66, () -> n.ok(FarHands.free(n.p) != null, "and nothing's in anybody's hands"));
    }
    @GameTest(template = T, batch = "tree.bowling", timeoutTicks = 80)
    public static void bowlingKnocksDownEverybodyOnTheWay(GameTestHelper h) {
        NewHero n = hero(h, 10, FLICK, "telekinesis_1_0");
        Pillager t = n.foe(0, 3, false), a = n.foe(.2, 5.5, true), b = n.foe(-.2, 8, true);
        n.check(() -> { look(n, t); n.ok(press(n, Move.GRIP, Press.TAP), "Grip: " + n.told); });
        n.after(12, () -> { look(n, b); n.ok(press(n, Move.SHOVE, Press.TAP), "Shove: " + n.told); });
        n.finish(46, () -> n.ok(NewHero.hurt(a) > 3 && NewHero.hurt(b) > 3, "Both of them: " + NewHero.hurt(a) + ", " + NewHero.hurt(b)));
    }
    @GameTest(template = T, batch = "tree.skyfall", timeoutTicks = 100)
    public static void skyfallPutsThemDownOnWhateversUnderThem(GameTestHelper h) {
        NewHero n = hero(h, 10, FLICK, SKYFALL);
        Pillager t = n.foe(0, 6, false), near = n.foe(3, 6, true);
        double[] top = {0};
        n.check(() -> { give(n, new ItemStack(Items.ANVIL)); look(n, t); cast(n, SKYFALL, false); });
        n.after(SKYFALL_HAUL + 6, () -> { top[0] = t.getY() - n.p.getY(); n.ok(NewHero.hurt(t) == 0, "Not yet"); });
        n.finish(SKYFALL_IMPACT + 4, () -> n.ok(top[0] > 3 && NewHero.hurt(t) >= 20 && NewHero.hurt(near) >= 7 && NewHero.hurt(near) < 13 && all(n, Items.ANVIL) == 1, "Up " + top[0] + ", and down: " + NewHero.hurt(t) + ", and beside it " + NewHero.hurt(near)));
    }
    @GameTest(template = T, batch = "tree.spike", timeoutTicks = 60)
    public static void spikeBringsDownWhoeversUpThere(GameTestHelper h) {
        NewHero n = hero(h, 14, FLICK, SPIKE);
        Pillager t = n.foe(0, 5, false), o = n.foe(3, 5, false);
        n.check(() -> { t.setPos(t.position().add(0, 5, 0)); t.setOnGround(false); cast(n, SPIKE, false); });
        n.finish(24, () -> n.ok(NewHero.hurt(t) >= 7 && t.getY() - n.p.getY() < 1 && NewHero.hurt(o) < NewHero.hurt(t), "Down: " + NewHero.hurt(t) + ", " + NewHero.hurt(o)));
    }
    @GameTest(template = T, batch = "tree.potato", timeoutTicks = 100)
    public static void hotPotatoWhatOnesGotTheyveAllGot(GameTestHelper h) {
        NewHero n = hero(h, 14, FLICK, HOT_POTATO);
        Pillager a = n.foe(-1, 3, false), b = n.foe(1, 3, false);
        n.check(() -> { a.addEffect(new MobEffectInstance(MobEffects.POISON, 200)); look(n, 0, 1.4, 6); n.ok(press(n, Move.JUGGLE, Press.TAP), "Juggle: " + n.told); });
        n.finish(20, () -> n.ok(b.hasEffect(MobEffects.POISON), "They've both got it"));
    }
    @GameTest(template = T, batch = "tree.hammer", timeoutTicks = 60)
    public static void anAnvilIsWorseThanYoudThink(GameTestHelper h) {
        NewHero n = hero(h, 18, FLICK, HAMMER);
        Pillager t = n.foe(0, 6, true);
        n.check(() -> { give(n, new ItemStack(Items.ANVIL)); look(n, t); });
        n.after(12, () -> n.ok(press(n, Move.SHOVE, Press.TAP), "Shove: " + n.told));
        n.finish(36, () -> n.ok(NewHero.hurt(t) >= 24, "An anvil: " + NewHero.hurt(t)));
    }

    // ---- Fine Hands
    @GameTest(template = T, batch = "tree.pin", timeoutTicks = 120)
    public static void pinDrivesThemIntoTheWallAndHoldsThemThere(GameTestHelper h) {
        NewHero n = hero(h, 6, LIGHT_FINGERS, PIN);
        wall(h, 11);
        Pillager t = n.foe(0, 4, false);
        n.check(() -> { look(n, t); cast(n, PIN, false); });
        n.after(20, () -> n.ok(NewHero.hurt(t) >= 6 && t.getZ() - n.p.getZ() > 7 && KineticSkills.holds(t), "Against the wall: " + NewHero.hurt(t) + ", " + (t.getZ() - n.p.getZ())));
        n.finish(PIN_HOLD + 24, () -> n.ok(!KineticSkills.holds(t), "Three seconds"));
    }
    @GameTest(template = T, batch = "tree.pocket", timeoutTicks = 60)
    public static void pickpocketHasBothOfThem(GameTestHelper h) {
        NewHero n = hero(h, 6, LIGHT_FINGERS, PICKPOCKET);
        Pillager t = n.foe(0, 8, true);
        t.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD)); t.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
        n.check(() -> {
            look(n, t); cast(n, PICKPOCKET, false);
            n.ok(t.getMainHandItem().isEmpty() && t.getOffhandItem().isEmpty() && FarHands.freeHands(n.p) == 0 && all(n, Items.IRON_SWORD) == 1 && all(n, Items.SHIELD) == 1, "The sword and the shield");
        });
        n.finish(3, () -> {});
    }
    @GameTest(template = T, batch = "tree.corner", timeoutTicks = 80)
    public static void longArmGoesRoundCornersForWhatTheyveSeen(GameTestHelper h) {
        NewHero n = hero(h, 10, LIGHT_FINGERS, LONG_ARM);
        Pillager t = n.foe(0, 8, true);
        n.check(() -> look(n, t));
        // It looks every fourth tick, whichever of them that is.
        for (int i = 1; i <= 4; i++) n.after(i, () -> KineticSkills.looks(n.p));
        n.after(10, () -> {
            for (int x = 3; x < 8; x++) for (int y = 2; y < 6; y++) h.setBlock(x, y, 7, Blocks.STONE);
            n.ok(press(n, Move.GRIP, Press.TAP) && FarHands.on(t) != null, "They know where that is: " + n.told);
        });
        n.finish(13, () -> {});
    }
    @GameTest(template = T, batch = "tree.squeeze", timeoutTicks = 80)
    public static void whiteKnucklesSqueezes(GameTestHelper h) {
        NewHero n = hero(h, 10, LIGHT_FINGERS, WHITE_KNUCKLES);
        Pillager t = n.foe(0, 4, false);
        n.check(() -> { look(n, t); n.ok(press(n, Move.GRIP, Press.TAP), "Grip: " + n.told); });
        n.finish(50, () -> n.ok(NewHero.hurt(t) >= 4 && NewHero.hurt(t) <= 7, "Two a second: " + NewHero.hurt(t)));
    }
    @GameTest(template = T, batch = "tree.hold", timeoutTicks = 120)
    public static void holdThatLeavesASwordOnGuard(GameTestHelper h) {
        NewHero n = hero(h, 10, LIGHT_FINGERS, HOLD_THAT);
        n.check(() -> { give(n, new ItemStack(Items.DIAMOND_SWORD)); look(n, 0, .01, 7); });
        n.after(12, () -> cast(n, HOLD_THAT, false));
        Pillager[] t = new Pillager[1];
        n.after(20, () -> { n.look(n.p.position().add(-6, 1.6, 0)); t[0] = n.foe(1, 7.5, true); });
        n.finish(70, () -> n.ok(NewHero.hurt(t[0]) >= 6 && FarHands.last(n.p) == null | all(n, Items.DIAMOND_SWORD) == 1, "It gets on with it by itself: " + NewHero.hurt(t[0])));
    }
    @GameTest(template = T, batch = "tree.busy", timeoutTicks = 80)
    public static void busyHandsBreaksTheOneBeside(GameTestHelper h) {
        NewHero n = hero(h, 14, LIGHT_FINGERS, BUSY_HANDS);
        for (int x = 4; x < 7; x++) h.setBlock(x, 2, 5, Blocks.STONE);
        BlockPos own = h.absolutePos(new BlockPos(5, 2, 5));
        n.check(() -> {
            give(n, new ItemStack(Items.IRON_PICKAXE));
            n.p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
        });
        n.after(12, () -> n.ok(n.p.gameMode.destroyBlock(own), "They break one"));
        n.finish(30, () -> {
            long left = Stream.of(4, 6).filter(x -> h.getBlockState(new BlockPos(x, 2, 5)).is(Blocks.STONE)).count();
            n.ok(left == 1 && all(n, Items.COBBLESTONE) == 2, "and it breaks one beside it, and that's all: " + left + ", " + all(n, Items.COBBLESTONE));
        });
    }
    @GameTest(template = T, batch = "tree.up", timeoutTicks = 100)
    public static void handsUpAndNobodyCanHitAnybody(GameTestHelper h) {
        NewHero n = hero(h, 14, LIGHT_FINGERS, HANDS_UP);
        Pillager t = n.foe(0, 2, true);
        n.check(() -> {
            cast(n, HANDS_UP, false);
            float had = n.p.getHealth();
            n.p.hurt(n.p.damageSources().mobAttack(t), 6);
            n.ok(KineticSkills.raised(t) && n.p.getHealth() == had, "Not with their hands up: " + n.p.getHealth());
        });
        n.finish(HANDS_UP_FOR + 4, () -> { n.p.invulnerableTime = 0; float had = n.p.getHealth(); n.p.hurt(n.p.damageSources().mobAttack(t), 6); n.ok(!KineticSkills.raised(t) && n.p.getHealth() < had, "and then they can"); });
    }
    @GameTest(template = T, batch = "tree.lend", timeoutTicks = 100)
    public static void lendAHandGivesThemOneOfTheTwo(GameTestHelper h) {
        NewHero n = hero(h, 18, LIGHT_FINGERS, LEND_A_HAND), b = other(h, 6);
        b.p.setPos(n.p.position().add(0, 0, 3));
        n.ally(b);
        Pillager t = n.foe(3, 5, true);
        n.check(() -> {
            give(n, new ItemStack(Items.SHIELD));
            look(n, b.p);
            n.ok(press(n, Move.GRIP, Press.SNEAK), "Grip: " + n.told);
            n.ok(FarHands.freeHands(n.p) == 1 && FarHands.of(n.p).stream().anyMatch(f -> f.lent == b.p) && b.told.contains("lent"), "One's theirs, and one's left: " + FarHands.freeHands(n.p) + ", " + b.told);
        });
        n.after(16, () -> { b.p.hurt(b.p.damageSources().mobAttack(t), 6); n.ok(b.p.getHealth() == b.p.getMaxHealth(), "It gets in the way for them: " + b.p.getHealth()); });
        n.finish(20, b::clean);
    }

    // ---- Levitation
    @GameTest(template = T, batch = "tree.soft", timeoutTicks = 60)
    public static void softLandingOnceInAWhile(GameTestHelper h) {
        NewHero n = new NewHero(h, ModAbilities.TELEKINESIS_ID, 3, true, "telekinesis_0_0");
        n.check(() -> {
            n.p.causeFallDamage(14, 1, n.p.damageSources().fall());
            n.ok(n.p.getHealth() == n.p.getMaxHealth(), "There's a hand under them: " + n.p.getHealth());
            n.p.invulnerableTime = 0; n.p.causeFallDamage(14, 1, n.p.damageSources().fall());
            n.ok(n.p.getHealth() < n.p.getMaxHealth(), "Not twice in twenty seconds");
        });
        n.finish(3, () -> {});
    }
    @GameTest(template = T, batch = "tree.step", timeoutTicks = 60)
    public static void vectorStepAndTheOtherHandDoesTheNext(GameTestHelper h) {
        NewHero n = hero(h, 3, "telekinesis_0_0", STEP);
        n.check(() -> { cast(n, STEP, false); n.ok(n.p.getDeltaMovement().z > .5 && n.p.getDeltaMovement().y > .2, "Forward and up: " + n.p.getDeltaMovement()); n.lift(2); });
        n.after(12, () -> { n.p.setOnGround(false); n.ok(KineticSkills.followUp(new com.jayptucker.heroesevolved.ability.AbilityUseContext(n.p, ModAbilities.TELEKINESIS_ID, 2, false), STEP), "Again: " + FarHands.freeHands(n.p)); });
        n.finish(14, () -> {});
    }
    @GameTest(template = T, batch = "tree.still", timeoutTicks = 60)
    public static void stillAirWhenTheyreOffTheGround(GameTestHelper h) {
        NewHero n = hero(h, 6, "telekinesis_0_0", "telekinesis_bastion");
        Pillager t = n.foe(0, 8, true);
        n.check(() -> { n.lift(2); n.p.setNoGravity(true); });
        n.after(3, () -> n.arrow(t, new Vec3(0, 1.2, 6), new Vec3(0, 0, -1)));
        n.finish(16, () -> n.ok(n.p.getHealth() == n.p.getMaxHealth(), "It stopped: " + n.p.getHealth()));
    }
    @GameTest(template = T, batch = "tree.lift", timeoutTicks = 220)
    public static void upYouGetAndDownLikeAFeather(GameTestHelper h) {
        NewHero n = hero(h, 10, "telekinesis_0_0", UP_YOU_GET);
        Wolf dog = friend(n, 2, 2);
        n.check(() -> cast(n, UP_YOU_GET, false));
        n.after(60, () -> n.ok(dog.getY() - n.p.getY() > 4.5, "Up there: " + (dog.getY() - n.p.getY())));
        n.finish(UP_FOR + 4, () -> n.ok(dog.hasEffect(MobEffects.SLOW_FALLING) && NewHero.hurt(dog) == 0, "and down again softly"));
    }
    @GameTest(template = T, batch = "tree.catchme", timeoutTicks = 80)
    public static void catchMeThrowsThemAndTheOthersAlreadyThere(GameTestHelper h) {
        NewHero n = hero(h, 10, "telekinesis_0_0", CATCH_ME);
        Wolf dog = friend(n, 1.5, 1);
        Pillager t = n.foe(1, 9, false);
        n.check(() -> { n.look(n.p.position().add(0, .02, 9)); cast(n, CATCH_ME, false); });
        n.finish(44, () -> n.ok(dog.getZ() - n.p.getZ() > 6 && NewHero.hurt(dog) == 0 && NewHero.hurt(t) >= 5, "Over there, and somebody's sorry about it: " + (dog.getZ() - n.p.getZ()) + ", " + NewHero.hurt(t)));
    }
    @GameTest(template = T, batch = "tree.butter", timeoutTicks = 80)
    public static void butterfingersCatchesTheBigOnes(GameTestHelper h) {
        NewHero n = hero(h, 14, "telekinesis_0_0", BUTTERFINGERS), plain = hero(h, 14);
        plain.p.setPos(n.p.position().add(-4, 0, 0));
        Pillager t = n.foe(0, 9, true);
        n.check(() -> {
            look(n, t); n.ok(press(n, Move.CATCH, Press.TAP), "Catch: " + n.told);
            PrimedTnt tnt = new PrimedTnt(h.getLevel(), n.p.getX(), n.p.getY() + 1, n.p.getZ() + 2.5, null);
            tnt.setFuse(60); n.add(tnt);
        });
        n.after(20, () -> n.ok(Caught.count(n.p) == 1, "Lit TNT: " + Caught.count(n.p)));
        n.after(22, () -> Caught.again(n.p, Press.TAP));
        n.finish(26, plain::clean);
    }
    @GameTest(template = T, batch = "tree.weightless", timeoutTicks = 140)
    public static void weightlessTheyCanOnlyRunOnTheSpot(GameTestHelper h) {
        NewHero n = hero(h, 14, "telekinesis_0_0", WEIGHTLESS);
        Pillager t = n.foe(0, 5, false);
        Vec3 was = t.position();
        n.check(() -> { t.setTarget(n.p); cast(n, WEIGHTLESS, false); });
        n.after(40, () -> n.ok(t.position().subtract(was).horizontalDistance() < 1.2 && t.getGravity() < .001, "An inch off the ground, and going nowhere: " + t.position().subtract(was)));
        n.finish(WEIGHTLESS_FOR + 6, () -> n.ok(t.getGravity() > .05, "and then they've got their feet back: " + t.getGravity()));
    }
    @GameTest(template = T, batch = "tree.levitate", timeoutTicks = 100)
    public static void levitatingTakesAHandUnlessTheyveLearnedNotToNeedOne(GameTestHelper h) {
        NewHero n = hero(h, 18), k = hero(h, 18, "telekinesis_0_0", "telekinesis_look_no_hands");
        k.p.setPos(n.p.position().add(4, 0, 0));
        n.lift(1.5); k.lift(1.5);
        n.check(() -> n.ok(KineticTravel.levitate(n.p) && KineticTravel.levitate(k.p), "Up: " + n.told));
        n.after(16, () -> n.ok(FarHands.freeHands(n.p) == 1 && FarHands.freeHands(k.p) == 2, "One, and two: " + FarHands.freeHands(n.p) + ", " + FarHands.freeHands(k.p)));
        n.finish(20, () -> { TelekinesisService.stopAll(n.p); n.ok(!KineticTravel.floats(n.p) && !n.p.isNoGravity(), "and down"); TelekinesisService.stopAll(k.p); k.clean(); });
    }
}

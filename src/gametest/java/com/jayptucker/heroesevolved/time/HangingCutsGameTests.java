package com.jayptucker.heroesevolved.time;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.Ultimates;
import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.sword.Katana;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.jayptucker.heroesevolved.newpower.NewHero.hurt;
import static com.jayptucker.heroesevolved.time.SecondsGameTests.*;
import static com.jayptucker.heroesevolved.time.TimeFixtures.*;

/** Hiro's sword in its owner's hand: a cut stays where it was made until the sword is put away, and each of the five moves leaves one too. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class HangingCutsGameTests {
    /** A cut with nobody's dial asked twice: swings are kept apart by {@link Katana#SOONEST} ticks. */
    private static void swing(NewHero hero, ArmPose cut) { hero.p.tickCount += Katana.SOONEST; Katana.show(hero.p, cut); }

    @GameTest(template = "rewind_empty", batch = "time.cuts.hang", timeoutTicks = 120)
    public static void aCutHangsWhereItWasMadeAndLandsWhenTheSwordIsPutAway(GameTestHelper h) {
        NewHero hero = swordsman(h, 10);
        Pillager foe = hero.foe(0, 7, true);
        hero.check(() -> {
            seconds(hero, 3);
            swing(hero, ArmPose.KATANA_YOKO);
            hero.ok(HangingCuts.hanging(hero.p).size() == 1 && seconds(hero) == 2, "A second goes into the cut, and it stays in the air: " + HangingCuts.hanging(hero.p).size());
        });
        hero.after(8, () -> { swing(hero, ArmPose.KATANA_KESA); hero.ok(HangingCuts.hanging(hero.p).size() == 2, "Two of them"); });
        // Whoever walks into them afterwards is the one they find.
        hero.after(12, () -> { foe.setPos(hero.p.position().add(0, 0, 2)); hero.ok(hurt(foe) == 0, "A hanging cut harms nobody"); });
        hero.after(14, () -> HangingCuts.putAway(hero.p));
        hero.finish(14 + HangingCuts.LANDS + 3, () -> {
            double each = hero.p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
            hero.ok(near(hurt(foe), each * 2, .3), "Until the sword goes home: both at once, " + each * 2 + ": " + hurt(foe));
            hero.ok(HangingCuts.hanging(hero.p).isEmpty() && seconds(hero) == 3, "and a second comes home for each that found somebody: " + seconds(hero));
        });
    }

    @GameTest(template = "rewind_empty", batch = "time.cuts.scroll", timeoutTicks = 120)
    public static void takingTheHandOffItIsPuttingItAwayToo(GameTestHelper h) {
        NewHero hero = swordsman(h, 10);
        Pillager foe = hero.foe(0, 2, true);
        hero.check(() -> { seconds(hero, 2); swing(hero, ArmPose.KATANA_YOKO); });
        hero.after(8, () -> hero.p.getInventory().selected = 4);
        hero.finish(8 + HangingCuts.LANDS + 4, () -> hero.ok(hurt(foe) > 4, "Another slot, over the shoulder, and it lands: " + hurt(foe)));
    }

    @GameTest(template = "rewind_empty", batch = "time.cuts.nobody", timeoutTicks = 60)
    public static void withoutASecondOrTheRightHandItIsOnlyASword(GameTestHelper h) {
        NewHero hero = swordsman(h, 10), other = new NewHero(h, com.jayptucker.heroesevolved.ability.registry.ModAbilities.PYROKINESIS_ID, 15);
        other.p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.HIRO_SWORD.get()));
        hero.check(() -> {
            swing(hero, ArmPose.KATANA_KESA);
            hero.ok(HangingCuts.hanging(hero.p).isEmpty(), "Nothing on the dial, nothing left in the air");
            swing(other, ArmPose.KATANA_KESA);
            hero.ok(HangingCuts.hanging(other.p).isEmpty(), "In anyone else's hand it is a very good sword");
        });
        other.clean();
        hero.clean();
        h.succeed();
    }

    /** Folding Cut, Round Cut and Stand Here: a line, a ring, and the spot they left. */
    @GameTest(template = "rewind_empty", batch = "time.cuts.moves", timeoutTicks = 100)
    public static void theFiveMovesLeaveACutBehindThem(GameTestHelper h) {
        NewHero hero = swordsman(h, 10);
        Pillager foe = hero.foe(1, 6, true);
        hero.check(() -> {
            seconds(hero, 8);
            hero.look(hero.at(5, 2, 7)); tap(hero, FOLD);
            var cuts = HangingCuts.hanging(hero.p);
            hero.ok(cuts.size() == 1 && cuts.getFirst().kind() == HangingCuts.Kind.FOLD, "The whole way they folded: " + cuts.size());
        });
        hero.after(4, () -> {
            tap(hero, SLOW);
            hero.ok(HangingCuts.hanging(hero.p).size() == 2 && HangingCuts.hanging(hero.p).getLast().kind() == HangingCuts.Kind.ROUND, "a ring as time slows");
            TimeSlowService.stop(hero.p);
        });
        hero.after(8, () -> {
            hero.p.setPos(hero.at(5, 2, 2)); at(hero, foe); tap(hero, TRADE);
        });
        hero.after(11, () -> hero.ok(HangingCuts.hanging(hero.p).size() == 3 && HangingCuts.hanging(hero.p).getLast().kind() == HangingCuts.Kind.STAND, "and one through the spot they traded away: "
                + HangingCuts.hanging(hero.p).size()));
        hero.after(12, () -> HangingCuts.putAway(hero.p));
        // It lost a second as it arrived: what lands in it waits for the end of it.
        hero.finish(40, () -> hero.ok(hurt(foe) > 4, "Whoever they put there feels it: " + hurt(foe)));
    }

    /** Never Happened: what landed in the time taken back is hanging there again, once. */
    @GameTest(template = "rewind_empty", batch = "time.cuts.again", timeoutTicks = 100)
    public static void theCutsAreNotTakenBack(GameTestHelper h) {
        NewHero hero = swordsman(h, 10);
        Pillager foe = hero.foe(0, 2, true);
        hero.check(() -> { seconds(hero, 2); swing(hero, ArmPose.KATANA_YOKO); HangingCuts.putAway(hero.p); });
        float[] before = new float[1];
        hero.after(HangingCuts.LANDS + 3, () -> {
            before[0] = hurt(foe);
            hero.ok(before[0] > 4 && HangingCuts.again(hero.p, 100) == 1 && HangingCuts.hanging(hero.p).size() == 1, "It landed, and there it hangs again: " + hurt(foe));
            HangingCuts.putAway(hero.p);
        });
        int[] had = new int[1];
        hero.after(HangingCuts.LANDS + 5, () -> had[0] = seconds(hero));
        hero.finish(HangingCuts.LANDS * 2 + 10, () -> hero.ok(hurt(foe) > before[0] + 4 && seconds(hero) == had[0], "A second time, and no second comes home twice: " + hurt(foe)));
    }

    /** One a body feels in full four times over, and a quarter of each after that. */
    @GameTest(template = "rewind_empty", batch = "time.cuts.many", timeoutTicks = 160)
    public static void manyCutsOnOneBodyAreNotManyTimesTheBlow(GameTestHelper h) {
        NewHero hero = swordsman(h, 20);
        Pillager foe = hero.foe(0, 2, true);
        seconds(hero, 12);
        for (int i = 0; i < 8; i++) hero.after(1 + i * 7, () -> swing(hero, ArmPose.KATANA_YOKO));
        hero.after(60, () -> { hero.ok(HangingCuts.hanging(hero.p).size() == 8, "Eight of them: " + HangingCuts.hanging(hero.p).size()); HangingCuts.putAway(hero.p); });
        hero.finish(60 + HangingCuts.LANDS + 3, () -> {
            double each = hero.p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
            hero.ok(near(hurt(foe), each * (HangingCuts.FULL + 4 * HangingCuts.AFTER), .5), "Five blows' worth: " + hurt(foe) + " of " + each);
        });
    }

    /** Ten Past Ten with the sword: everyone inside the circle, and no snap of the fingers. */
    @GameTest(template = "rewind_empty", batch = "time.cuts.ten_past_ten", timeoutTicks = 200)
    public static void withTheSwordTenPastTenIsForEveryoneInTheCircle(GameTestHelper h) {
        NewHero hero = swordsman(h, 15);
        Pillager foe = hero.foe(0, 5, true), near = hero.foe(1.4, 5, true), far = hero.foe(-5, 5, true);
        hero.check(() -> { at(hero, foe); hero.ok(Ultimates.start(new TimeUltimates.TenPastTen(hero.p, 5, foe)), "It starts"); });
        hero.after(TimeUltimates.TenPastTen.SNAP - 12, () -> hero.ok(hurt(foe) == 0 && hurt(near) == 0 && HangingCuts.hanging(hero.p).size() == TimeUltimates.TenPastTen.CUTS, "Eight cuts hang there, and nobody feels them: " + HangingCuts.hanging(hero.p).size()));
        hero.finish(TimeUltimates.TenPastTen.SNAP + 6, () -> hero.ok(near(hurt(near), hurt(foe), 1) && hurt(foe) > 15 && hurt(far) == 0, "They all land: " + hurt(foe) + ", " + hurt(near) + ", " + hurt(far)));
    }

    /** Ten Paces: whoever draws first. */
    @GameTest(template = "rewind_empty", batch = "time.cuts.ten_paces", timeoutTicks = 200)
    public static void whoeverDrawsFirstTakesTheOthersSecond(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        hero.p.getInventory().setItem(3, new ItemStack(ModItems.HIRO_SWORD.get()));
        Pillager foe = hero.foe(0, 7, false);
        foe.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_AXE));
        Vec3[] stood = new Vec3[1];
        // It is free to stroll until it is stared at, so they keep their eyes on it.
        h.onEachTick(() -> { if (stood[0] == null) at(hero, foe); });
        hero.after(75, () -> stood[0] = foe.position());
        hero.after(82, () -> {
            hero.ok(foe.position().distanceTo(stood[0]) < .2, "It stands still too: " + foe.position().distanceTo(stood[0]));
            hero.p.getInventory().selected = 3;
        });
        hero.finish(85, () -> {
            hero.ok(seconds(hero) == 1 && TimeStopService.isStopped(foe), "First out of the sheath, and its second is theirs: " + seconds(hero));
        });
    }
}

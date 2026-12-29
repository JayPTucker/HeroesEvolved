package com.jayptucker.heroesevolved.mimicry;

import com.jayptucker.heroesevolved.ability.AbilitySlot;
import com.jayptucker.heroesevolved.ability.AbilityUseResult;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.Ultimates;
import com.jayptucker.heroesevolved.mimicry.MimicMoves.Move;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.newpower.Press;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.monster.Pillager;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.jayptucker.heroesevolved.ability.registry.ModAbilities.HYDROKINESIS_ID;
import static com.jayptucker.heroesevolved.mimicry.MimicKeysGameTests.COLD;
import static com.jayptucker.heroesevolved.mimicry.MimicKeysGameTests.FIRE;
import static com.jayptucker.heroesevolved.mimicry.MimicKeysGameTests.does;
import static com.jayptucker.heroesevolved.mimicry.MimicKeysGameTests.friend;
import static com.jayptucker.heroesevolved.mimicry.MimicKeysGameTests.mimic;

/** Empathic Mimicry's evolutions, and its three Supers. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class MimicTreeGameTests {
    private static final String T = "rewind_empty";

    @GameTest(template = T, batch = "mimic_tree", timeoutTicks = 200)
    public static void photographicKeepsThreeAndForLonger(GameTestHelper h) {
        NewHero m = mimic(h, 10, MimicSkills.PHOTOGRAPHIC), n = mimic(h, 10), f = friend(h, m, COLD, 10);
        n.p.setPos(m.at(3, 2, 2));
        m.check(() -> {
            does(f, COLD, AbilitySlot.PRIMARY); does(f, COLD, AbilitySlot.SECONDARY); does(f, COLD, AbilitySlot.TERTIARY); does(f, COLD, AbilitySlot.QUATERNARY);
            m.ok(Glimpses.count(m.p) == 3 && Glimpses.count(n.p) == 1, "The last three, and the last one: " + Glimpses.count(m.p) + ", " + Glimpses.count(n.p));
        });
        m.finish(70, () -> { m.ok(Glimpses.bright(n.p) == null && Glimpses.count(m.p) == 3, "And they're still there when the other's gone"); n.clean(); f.clean(); });
    }

    @GameTest(template = T, batch = "mimic_tree", timeoutTicks = 80)
    public static void giveAndTakeIsATrade(GameTestHelper h) {
        NewHero m = mimic(h, 10, MimicSkills.GIVE_AND_TAKE), f = friend(h, m, COLD, 10);
        m.check(() -> {
            MimicryService.remember(m.p, FIRE, 4); MimicryService.beYourself(m.p);
            m.look(f.p.getEyePosition());
            m.ok(MimicMoves.press(m.p, Move.FEEL, Press.SNEAK), "They lend their fire, told " + m.told);
            m.ok(FIRE.equals(MimicryService.channel(f.p)) && COLD.equals(MimicryService.channel(m.p)), "Each of them has the other's");
        });
        m.finish(1, f::clean);
    }

    @GameTest(template = T, batch = "mimic_tree", timeoutTicks = 60)
    public static void aGuardWithRoomForTwo(GameTestHelper h) {
        NewHero m = mimic(h, 14, MimicSkills.ROOM_FOR_TWO), f = friend(h, m, COLD, 10);
        f.p.setPos(m.at(6, 2, 2));
        Pillager foe = m.foe(0, 3, true);
        m.check(() -> {
            m.look(Casts.centre(foe)); f.look(Casts.centre(foe));
            Likewise.guarded(f.p, COLD);
            m.ok(m.press("mimicry_likewise") == AbilityUseResult.SUCCESS, "It's up");
            float was = f.p.getHealth();
            f.p.invulnerableTime = 0;
            f.p.hurt(f.p.damageSources().mobAttack(foe), 6);
            m.ok(was - f.p.getHealth() < 1, "It stops what was coming for whoever's beside them, took " + (was - f.p.getHealth()));
        });
        m.finish(1, f::clean);
    }

    @GameTest(template = T, batch = "mimic_tree", timeoutTicks = 160)
    public static void medleyGoesOnFromOneToTheNextAndAnEncoreIsAFriends(GameTestHelper h) {
        NewHero m = mimic(h, 14, MimicSkills.MEDLEY), n = mimic(h, 14, MimicSkills.ENCORE), f = friend(h, n, FIRE, 10);
        for (NewHero who : new NewHero[]{m, n}) { MimicryService.remember(who.p, FIRE, 5); MimicryService.remember(who.p, COLD, 5); MimicryService.beYourself(who.p); }
        n.p.setPos(m.at(10, 2, 2)); f.p.setPos(m.at(11, 2, 4));
        Pillager a = m.foe(-1, 4, true), b = m.foe(-3, 5, true), far = m.foe(5, 6, true);
        m.check(() -> {
            m.look(Casts.centre(a)); n.look(Casts.centre(far));
            Threads.tie(n.p, f.p);
            m.ok(m.press("mimicry_all_together") == AbilityUseResult.SUCCESS, "Everybody they carry");
            n.ok(n.press("mimicry_all_together") == AbilityUseResult.SUCCESS, "And them");
        });
        float[] once = {0};
        m.after(40, () -> { m.ok(NewHero.hurt(a) > 0 && NewHero.hurt(b) > 0, "The next one starts from where the last one was: " + NewHero.hurt(a) + ", " + NewHero.hurt(b)); once[0] = NewHero.hurt(far); m.ok(once[0] > 0, "And it lands"); });
        m.finish(100, () -> { m.ok(NewHero.hurt(far) > once[0] * 1.3F, "Two seconds on their friend does it all again, half as hard: " + once[0] + ", then " + NewHero.hurt(far)); n.clean(); f.clean(); });
    }

    @GameTest(template = T, batch = "mimic_tree", timeoutTicks = 40)
    public static void threadedToAFriendTheyBothKnowItsComing(GameTestHelper h) {
        NewHero m = mimic(h, 10), f = friend(h, m, FIRE, 10);
        Pillager foe = m.foe(0, 3, true);
        m.check(() -> {
            Threads.tie(m.p, f.p);
            Feels.press(m.p, Press.DODGE);
            for (NewHero who : new NewHero[]{m, f}) {
                who.p.invulnerableTime = 0;
                who.p.hurt(who.p.damageSources().mobAttack(foe), 6);
                m.ok(who.p.getHealth() == who.p.getMaxHealth(), "It's not there to be hit");
            }
        });
        m.finish(1, f::clean);
    }

    // ---- The Supers
    @GameTest(template = T, batch = "mimic_supers", timeoutTicks = 200)
    public static void everythingAtOnceTakesAFriendsBlowsIntoTheRope(GameTestHelper h) {
        NewHero m = mimic(h, 15), f = friend(h, m, FIRE, 10);
        MimicryService.remember(m.p, HYDROKINESIS_ID, 5); MimicryService.beYourself(m.p);
        Pillager foe = m.foe(0, 6, true);
        MimicUltimates.EverythingAtOnce[] run = {null};
        m.check(() -> { m.look(Casts.centre(foe)); run[0] = new MimicUltimates.EverythingAtOnce(m.p, 5, foe); m.ok(Ultimates.start(run[0]), "It starts"); });
        m.after(30, () -> { StyleHits.hurt(f.p, foe, 12); m.ok(Math.abs(run[0].rope() - 6) < .1F, "Half of what a friend does goes into it: " + run[0].rope()); });
        m.finish(MimicUltimates.EverythingAtOnce.LANCE + 6, () -> { m.ok(NewHero.hurt(foe) >= 12 + 14 + 6 + 2.5F * 3 - 1, "And it's all driven through: " + NewHero.hurt(foe)); f.clean(); });
    }

    @GameTest(template = T, batch = "mimic_supers", timeoutTicks = 60)
    public static void mirrorSoulGivesHalfBack(GameTestHelper h) {
        NewHero m = mimic(h, 15);
        Pillager foe = m.foe(0, 3, true);
        m.check(() -> m.ok(Ultimates.start(new MimicUltimates.MirrorSoul(m.p, 5, null)), "It starts"));
        m.finish(MimicUltimates.MirrorSoul.INTRO + 4, () -> {
            float was = m.p.getHealth();
            m.p.invulnerableTime = 0;
            m.p.hurt(m.p.damageSources().mobAttack(foe), 8);
            // (Whatever the difficulty makes of 8, it's half of that each.)
            float felt = was - m.p.getHealth();
            m.ok(felt > 0 && felt <= 4.05F, "They feel half: " + felt);
            m.ok(NewHero.hurt(foe) > 0 && Math.abs(NewHero.hurt(foe) - felt) < 1, "And it feels the other: " + NewHero.hurt(foe) + " against " + felt);
        });
    }

    @GameTest(template = T, batch = "mimic_supers", timeoutTicks = 100)
    public static void sharedGiftMendsAndGivesEverybodySomething(GameTestHelper h) {
        NewHero m = mimic(h, 15), f = friend(h, m, FIRE, 10);
        MimicryService.remember(m.p, HYDROKINESIS_ID, 5); MimicryService.remember(m.p, COLD, 5); MimicryService.beYourself(m.p);
        m.check(() -> { f.p.setHealth(6); m.ok(Ultimates.start(new MimicUltimates.SharedGift(m.p, 5, null)), "It starts"); });
        m.finish(MimicUltimates.SharedGift.INTRO + 20, () -> {
            m.ok(f.p.getHealth() > 6, "They mend: " + f.p.getHealth());
            m.ok(f.p.getActiveEffects().stream().anyMatch(e -> e.getEffect().value().isBeneficial()), "And they've a little of somebody's power");
            f.clean();
        });
    }
}

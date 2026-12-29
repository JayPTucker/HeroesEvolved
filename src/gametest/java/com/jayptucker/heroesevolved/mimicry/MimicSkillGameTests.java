package com.jayptucker.heroesevolved.mimicry;

import com.jayptucker.heroesevolved.ability.AbilitySlot;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.AbilityUseResult;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewHero;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.jayptucker.heroesevolved.mimicry.MimicKeysGameTests.COLD;
import static com.jayptucker.heroesevolved.mimicry.MimicKeysGameTests.FIRE;
import static com.jayptucker.heroesevolved.mimicry.MimicKeysGameTests.does;
import static com.jayptucker.heroesevolved.mimicry.MimicKeysGameTests.friend;
import static com.jayptucker.heroesevolved.mimicry.MimicKeysGameTests.mimic;

/** Empathic Mimicry's tree: what each skill on it does ({@link MimicSkills}). */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class MimicSkillGameTests {
    private static Wolf pet(NewHero m, double x, double z) {
        Wolf wolf = EntityType.WOLF.create(m.h.getLevel());
        wolf.setNoAi(true);
        wolf.moveTo(m.p.getX() + x, m.p.getY(), m.p.getZ() + z, 180, 0);
        m.add(wolf);
        wolf.tame(m.p);
        return wolf;
    }
    private static float struck(LivingEntity t) { return NewHero.hurt(t); }

    @GameTest(template = "rewind_empty", batch = "mimic_skills", timeoutTicks = 60)
    public static void borrowedStrikeHasTheTouchOfWhateverTheyLastSaw(GameTestHelper h) {
        NewHero m = mimic(h, 10, MimicSkills.STRIKE), f = friend(h, m, FIRE, 10);
        Pillager plain = m.foe(-3, 6, true), burnt = m.foe(0, 6, true), chilled = m.foe(3, 6, true);
        m.check(() -> {
            m.look(m.at(5, 12, -8));
            m.ok(m.press(MimicSkills.STRIKE) != AbilityUseResult.SUCCESS, "With nobody in sight it's refused");
            m.look(Casts.centre(plain));
            m.ok(m.press(MimicSkills.STRIKE) == AbilityUseResult.SUCCESS, "A foe in sight is struck");
        });
        m.after(5, () -> {
            m.ok(Math.abs(struck(plain) - 10) < .05F, "6 and one a tier: " + struck(plain));
            m.ok(!plain.isOnFire() && !plain.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "With no touch of anybody's power");
            does(f, FIRE, AbilitySlot.PRIMARY);
            m.ready(); m.look(Casts.centre(burnt));
            m.ok(m.press(MimicSkills.STRIKE) == AbilityUseResult.SUCCESS, "After fire");
        });
        m.after(10, () -> {
            m.ok(burnt.isOnFire(), "It burns");
            Glimpses.forget(m.p); Copies.forget(m.p);
            MimicryService.remember(m.p, COLD, 5);
            m.ok(COLD.equals(MimicryService.channel(m.p)), "Being somebody cold");
            m.ready(); m.look(Casts.centre(chilled));
            m.ok(MimicSkills.strike(m.p), "It's still theirs to throw");
        });
        m.finish(16, () -> { m.ok(chilled.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "And it slows"); f.clean(); });
    }

    @GameTest(template = "rewind_empty", batch = "mimic_skills", timeoutTicks = 60)
    public static void whatTheyveOnlyJustSeenCostsHalfAndDoubleTakeDoesItAgain(GameTestHelper h) {
        NewHero m = mimic(h, 12, MimicSkills.FRESH, MimicSkills.DOUBLE_TAKE), n = mimic(h, 12), f = new NewHero(h, FIRE, 10, true);
        // (Nobody's friend: in step with one, it'd be cheaper still.)
        f.p.setPos(m.at(7, 2, 2)); n.p.setPos(m.at(3, 2, 2));
        Pillager foe = m.foe(0, 6, true);
        m.check(() -> {
            m.look(Casts.centre(foe));
            does(f, FIRE, AbilitySlot.PRIMARY);
            int mine = Copies.cost(m.p, Glimpses.bright(m.p)), theirs = Copies.cost(n.p, Glimpses.bright(n.p));
            m.ok(Math.abs(mine * 2 - theirs) <= 1 && mine > 0, "Half of " + theirs + " while it's fresh, " + mine);
            m.ok(m.press("mimicry_copy_that") == AbilityUseResult.SUCCESS, "Once");
        });
        m.after(20, () -> {
            m.ok(Copies.just(m.p, 200) != null, "It's what they last did");
            does(f, FIRE, AbilitySlot.PRIMARY);
        });
        m.after(45, () -> m.ok(Copies.cost(m.p, Glimpses.bright(m.p)) > 1, "And a second and more later it's not fresh"));
        m.finish(46, () -> { m.ok(struck(foe) > 0, "It landed: " + struck(foe)); f.clean(); n.clean(); });
    }

    @GameTest(template = "rewind_empty", batch = "mimic_skills", timeoutTicks = 40)
    public static void theSameThingDoesHalfTheSecondTimeItsTriedOnThem(GameTestHelper h) {
        NewHero m = mimic(h, 8, MimicSkills.FOOL_ME_ONCE), n = mimic(h, 8);
        Pillager foe = m.foe(0, 3, true);
        var hit = h.getLevel().damageSources().mobAttack(foe);
        m.check(() -> {
            m.ok(MimicSkills.fooled(m.p, hit, 8) == 8, "The first time it does what it does");
            m.ok(MimicSkills.fooled(m.p, hit, 8) == 8, "And one move that hits twice is still the first time");
            m.ok(MimicSkills.fooled(n.p, hit, 8) == 8, "Without the skill nothing's any different");
        });
        m.after(15, () -> m.ok(MimicSkills.fooled(m.p, hit, 8) == 4 && MimicSkills.fooled(n.p, hit, 8) == 8, "The second, it's half"));
        m.after(16, () -> m.ok(MimicSkills.fooled(m.p, h.getLevel().damageSources().lava(), 8) == 8, "Lava doesn't try things on people"));
        m.finish(17, n::clean);
    }

    @GameTest(template = "rewind_empty", batch = "mimic_skills", timeoutTicks = 60)
    public static void simonSaysAndItDoes(GameTestHelper h) {
        NewHero m = mimic(h, 14, MimicSkills.SIMON_SAYS);
        Pillager foe = m.foe(0, 5, true), next = m.foe(0, 3, true);
        foe.setNoAi(false);
        next.setPos(m.at(5, 2, 5.4));
        Vec3 was = foe.position();
        float yaw = foe.getYRot();
        m.check(() -> {
            next.setPos(m.at(1, 2, 9));
            m.look(Casts.centre(foe));
            m.ok(m.press(MimicSkills.SIMON_SAYS) == AbilityUseResult.SUCCESS && MimicSkills.copying(foe), "It has to copy them, told " + m.told);
        });
        for (int i = 1; i <= 10; i++) m.after(i, () -> m.p.setPos(m.p.position().add(.15, 0, 0)));
        m.after(12, () -> {
            // Facing each other, their left is its left: they went one way along, and it went the other.
            m.ok(foe.getX() < was.x - .5, "They went " + (m.p.getX() - m.at(5, 2, 2).x) + " and it went " + (foe.getX() - was.x));
            m.p.setYRot(m.p.getYRot() + 90);
        });
        m.after(14, () -> m.ok(Math.abs(net.minecraft.util.Mth.wrapDegrees(foe.getYRot() - yaw - 90)) < 25, "It turns as they turn: " + (foe.getYRot() - yaw)));
        m.after(15, () -> {
            Vec3 way = MimicMoves.forward(foe);
            next.setPos(foe.position().add(way.scale(1.5)));
            m.p.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
        });
        m.finish(18, () -> {
            m.ok(foe.swinging, "They swing, and it swings");
            m.ok(struck(next) > 0, "At whoever's in front of it: " + struck(next));
            m.ok(foe.getTarget() == null || foe.getTarget() != m.p || MimicSkills.copying(foe), "It has no time for anything of its own");
        });
    }

    @GameTest(template = "rewind_empty", batch = "mimic_skills", timeoutTicks = 40)
    public static void absorbPainTakesAFriendsSicknessAtHalfAndMendsThem(GameTestHelper h) {
        NewHero m = mimic(h, 10, MimicSkills.ABSORB);
        Wolf wolf = pet(m, 0, 3);
        m.check(() -> {
            wolf.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(40);
            wolf.setHealth(10);
            wolf.addEffect(new MobEffectInstance(MobEffects.POISON, 200, 0));
            m.look(Casts.centre(wolf));
            m.ok(m.press(MimicSkills.ABSORB) == AbilityUseResult.SUCCESS, "It finds the friend in sight, told " + m.told);
            m.ok(!wolf.hasEffect(MobEffects.POISON), "Their poison is taken");
            MobEffectInstance taken = m.p.getEffect(MobEffects.POISON);
            m.ok(taken != null && taken.getDuration() <= 100, "And carried for half as long, " + taken);
            m.ok(Math.abs(wolf.getHealth() - 18) < .01F, "And the friend mends for 8, has " + wolf.getHealth());
        });
        m.finish(1, () -> {});
    }

    @GameTest(template = "rewind_empty", batch = "mimic_skills", timeoutTicks = 40)
    public static void calmLiftsWhatHarmsAndLeavesWhatHelps(GameTestHelper h) {
        NewHero m = mimic(h, 5, MimicSkills.CALM);
        Wolf wolf = pet(m, 2, 0);
        m.check(() -> {
            m.p.addEffect(new MobEffectInstance(MobEffects.POISON, 200, 0));
            m.p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 200, 0));
            wolf.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 200, 0));
            wolf.setRemainingFireTicks(100);
            m.ok(m.press(MimicSkills.CALM) == AbilityUseResult.SUCCESS, "Calm settles");
            m.ok(!m.p.hasEffect(MobEffects.POISON), "Their poison lifts");
            m.ok(m.p.hasEffect(MobEffects.MOVEMENT_SPEED), "What helps is left");
            m.ok(!wolf.hasEffect(MobEffects.WEAKNESS) && !wolf.isOnFire(), "A friend's weakness lifts too, and they're put out");
        });
        m.finish(1, () -> {});
    }

    @GameTest(template = "rewind_empty", batch = "mimic_skills", timeoutTicks = 80)
    public static void aSurgePutsEverybodyInStepForOneMove(GameTestHelper h) {
        NewHero m = mimic(h, 8, MimicSkills.SURGE), f = friend(h, m, FIRE, 8);
        Wolf wolf = pet(m, 3, 0);
        Pillager foe = m.foe(-3, 3, true);
        m.check(() -> {
            m.ok(m.press(MimicSkills.SURGE) == AbilityUseResult.SUCCESS, "Two heartbeats");
            m.ok(wolf.hasEffect(MobEffects.DAMAGE_BOOST) && !foe.hasEffect(MobEffects.DAMAGE_BOOST), "A pet hits harder, and a foe doesn't");
            m.ok(Threads.to(m.p, f.p), "There's a thread to the friend");
        });
        // Long after "at the same moment" would have run out.
        m.after(40, () -> {
            does(f, FIRE, AbilitySlot.PRIMARY);
            m.ok(InStep.extra(f.p, foe, 6) == 6, "The next thing the friend does, whenever it is, is in step");
            m.ok(InStep.extra(f.p, foe, 6) == 0, "Once for each body");
        });
        m.finish(41, f::clean);
    }

    @GameTest(template = "rewind_empty", batch = "mimic_skills", timeoutTicks = 40)
    public static void onTheirOwnASurgeIsTheirOwnNextMove(GameTestHelper h) {
        NewHero m = mimic(h, 8, MimicSkills.SURGE);
        Pillager foe = m.foe(0, 3, true);
        m.check(() -> {
            m.ok(m.press(MimicSkills.SURGE) == AbilityUseResult.SUCCESS, "With nobody there");
            StyleHits.hurt(m.p, foe, 6);
            m.ok(Math.abs(struck(foe) - 9) < .05F, "The next blow's half as hard again: " + struck(foe));
        });
        m.finish(1, () -> {});
    }

    @GameTest(template = "rewind_empty", batch = "mimic_skills", timeoutTicks = 40)
    public static void inStepIsMoreWithTheSkillsForIt(GameTestHelper h) {
        NewHero m = mimic(h, 14, MimicSkills.SHARED_BREATH, MimicSkills.DANCE_PARTNER, MimicSkills.ALL_OF_US), f = friend(h, m, FIRE, 10);
        NewHero g = new NewHero(h, FIRE, 10, true);
        g.p.setPos(m.at(3, 2, 2));
        h.getLevel().getScoreboard().addPlayerToTeam(g.p.getScoreboardName(), h.getLevel().getScoreboard().getPlayersTeam(m.p.getScoreboardName()));
        Pillager foe = m.foe(0, 5, true);
        m.check(() -> {
            m.p.setHealth(10); f.p.setHealth(10);
            PlayerEnergyService.tryConsume(f.p, 30);
            double before = PlayerEnergyService.getStamina(f.p);
            does(g, FIRE, AbilitySlot.PRIMARY);
            does(f, FIRE, AbilitySlot.PRIMARY);
            m.ok(InStep.extra(f.p, foe, 6) == 0, "Two owners at once is only two owners");
            does(m, FIRE, AbilitySlot.PRIMARY);
            m.ok(InStep.extra(m.p, foe, 6) == 9, "All three: once for the one, and half again for the other");
            m.ok(m.p.getHealth() == 12 && f.p.getHealth() == 12, "Each mends the other, " + m.p.getHealth() + " and " + f.p.getHealth());
            m.ok(Math.abs(PlayerEnergyService.getStamina(f.p) - before - MimicSkills.SHARED_BREATH_STAMINA) < .01, "And gets their breath back, " + (PlayerEnergyService.getStamina(f.p) - before));
        });
        m.finish(1, () -> { f.clean(); g.clean(); });
    }

    @GameTest(template = "rewind_empty", batch = "mimic_skills", timeoutTicks = 60)
    public static void onePowerGoesThroughThemIntoAnother(GameTestHelper h) {
        NewHero m = mimic(h, 14, MimicSkills.PASS), f = friend(h, m, FIRE, 10);
        NewHero g = new NewHero(h, COLD, 10, true);
        g.p.setPos(m.at(5, 2, 6));
        m.check(() -> {
            m.look(Casts.centre(g.p));
            m.ok(m.press(MimicSkills.PASS) != AbilityUseResult.SUCCESS, "It takes two friends");
            h.getLevel().getScoreboard().addPlayerToTeam(g.p.getScoreboardName(), h.getLevel().getScoreboard().getPlayersTeam(m.p.getScoreboardName()));
            m.ok(m.press(MimicSkills.PASS) == AbilityUseResult.SUCCESS, "And then there are, told " + m.told);
            m.ok(FIRE.equals(MimicryService.channel(g.p)), "Whoever they look at has the other one's power");
            m.ok(MimicryService.loan(f.p, FIRE) == null && MimicryService.loan(m.p, FIRE) == null, "And nobody else does");
        });
        m.finish(2, () -> { f.clean(); g.clean(); });
    }

    @GameTest(template = "rewind_empty", batch = "mimic_skills", timeoutTicks = 60)
    public static void theyCanBeSomebodyAgainOnceADay(GameTestHelper h) {
        NewHero m = mimic(h, 18, MimicSkills.REMEMBER);
        m.check(() -> {
            m.ok(m.press(MimicSkills.REMEMBER) != AbilityUseResult.SUCCESS, "They've never met anybody");
            Met.forgetEverybody(m.p);
            MimicryService.remember(m.p, FIRE, 5);
            MimicryService.remember(m.p, COLD, 5);
            MimicryService.beYourself(m.p);
            m.ok(MimicryService.themselves(m.p) && MimicryService.forgetSlot(m.p, 0), "They let fire go");
            m.ok(Met.everybody(m.p).contains(FIRE) && MimicryService.memory(m.p).slots().stream().noneMatch(i -> i.power().equals(FIRE)), "They don't carry it, but they've met it");
            m.ready();
            m.ok(m.press(MimicSkills.REMEMBER) == AbilityUseResult.SUCCESS && MimicSkills.remembering(m.p), "They think back, told " + m.told);
            m.ok(MimicryService.recallSet(m.p, FIRE) && FIRE.equals(MimicryService.channel(m.p)), "And they're whoever that was");
            m.ok(!MimicSkills.remembering(m.p) && !Met.ready(m.p), "That's once");
            m.ready();
            m.ok(!MimicSkills.canUse(m.p, MimicSkills.REMEMBER), "And not again today");
        });
        m.finish(1, () -> {});
    }

    @GameTest(template = "rewind_empty", batch = "mimic_skills", timeoutTicks = 40)
    public static void sensePowersCountsThemAndAnOverchargeWaitsForTheNextMove(GameTestHelper h) {
        NewHero m = mimic(h, 10, MimicSkills.SENSE, MimicSkills.OVERCHARGE), f = friend(h, m, FIRE, 6);
        m.check(() -> {
            m.ok(m.press(MimicSkills.SENSE) == AbilityUseResult.SUCCESS, "They listen");
            m.ok(!m.told.startsWith("0"), "And there's somebody: " + m.told);
            m.ok(!MimicryService.overcharged(m.p) && m.press(MimicSkills.OVERCHARGE) == AbilityUseResult.SUCCESS && MimicryService.overcharged(m.p), "The next one's as strong as theirs");
        });
        m.finish(1, f::clean);
    }
}

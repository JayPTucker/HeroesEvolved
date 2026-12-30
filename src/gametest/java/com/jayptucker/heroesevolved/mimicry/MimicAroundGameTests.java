package com.jayptucker.heroesevolved.mimicry;

import com.jayptucker.heroesevolved.ability.AbilitySlot;
import com.jayptucker.heroesevolved.ability.AbilityUseResult;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.FightingStyles;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.newpower.Techniques;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.jayptucker.heroesevolved.mimicry.MimicKeysGameTests.FIRE;
import static com.jayptucker.heroesevolved.mimicry.MimicKeysGameTests.COLD;
import static com.jayptucker.heroesevolved.mimicry.MimicKeysGameTests.MIMIC;
import static com.jayptucker.heroesevolved.mimicry.MimicKeysGameTests.does;
import static com.jayptucker.heroesevolved.mimicry.MimicKeysGameTests.friend;
import static com.jayptucker.heroesevolved.mimicry.MimicKeysGameTests.mimic;

/** Empathic Mimicry round the edges: how they get about, how they fight, what's hidden, what they do with others' powers, and the admin's page. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class MimicAroundGameTests {
    private static final String T = "rewind_empty";
    private static <M extends Mob> M creature(NewHero m, EntityType<M> type, double x, double z) {
        M mob = type.create(m.h.getLevel());
        mob.setNoAi(true);
        mob.moveTo(m.at(5 + x, 2, 2 + z));
        mob.setOnGround(true);
        return m.add(mob);
    }
    private static double attribute(NewHero m, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> what) { return m.p.getAttributeValue(what); }
    /** Watching {@code t} for long enough. */
    private static void watches(NewHero m, Mob t) { m.look(Casts.centre(t)); for (int i = 0; i < 10; i++) { m.p.tickCount = i * 5; MimicTravel.tick(m.p); } }

    // ---- How they get about
    @GameTest(template = T, batch = "mimic_feet", timeoutTicks = 40)
    public static void whatTheyveWatchedACreatureDoTheyCanDo(GameTestHelper h) {
        NewHero m = mimic(h, 10), young = mimic(h, 6);
        young.p.setPos(m.at(4, 2, 2));
        Mob horse = creature(m, EntityType.HORSE, 0, 4);
        m.check(() -> {
            double walks = attribute(m, Attributes.MOVEMENT_SPEED);
            watches(m, horse); watches(young, horse);
            m.ok(MimicTravel.feet(m.p) == MimicTravel.Way.RUNS && attribute(m, Attributes.MOVEMENT_SPEED) > walks * 1.25, "A horse: they run like one, " + attribute(m, Attributes.MOVEMENT_SPEED) / walks);
            m.ok(MimicTravel.feet(young.p) == null, "At Level 6 it's only a horse");
            horse.discard();
            Mob spider = creature(m, EntityType.SPIDER, 0, 4);
            watches(m, spider);
            m.ok(MimicTravel.feet(m.p) == MimicTravel.Way.CLIMBS && Math.abs(attribute(m, Attributes.MOVEMENT_SPEED) - walks) < 1e-6, "A spider: they've its feet, and not the horse's as well");
            spider.discard();
            Mob golem = creature(m, EntityType.IRON_GOLEM, 0, 4);
            watches(m, golem);
            m.ok(MimicTravel.feet(m.p) == MimicTravel.Way.FIRM && attribute(m, Attributes.KNOCKBACK_RESISTANCE) > .7, "A golem: nobody shifts them");
            golem.discard();
            MimicTravel.forget(m.p);
            m.ok(attribute(m, Attributes.KNOCKBACK_RESISTANCE) < .01 && MimicTravel.feet(m.p) == null, "And it all comes off again");
        });
        m.finish(1, young::clean);
    }

    @GameTest(template = T, batch = "mimic_feet", timeoutTicks = 60)
    public static void behindSomebodyFastTheyreAsFast(GameTestHelper h) {
        NewHero m = mimic(h, 6), f = friend(h, m, ModAbilities.SUPERSPEED_ID, 10);
        f.p.setPos(m.at(5, 2, 6));
        m.check(() -> {
            double walks = attribute(m, Attributes.MOVEMENT_SPEED);
            m.p.setSprinting(true);
            double runs = attribute(m, Attributes.MOVEMENT_SPEED);
            for (int i = 0; i < 30; i++) { f.p.setKnownMovement(new Vec3(0, 0, .7)); MimicTravel.tick(m.p); }
            m.ok(MimicTravel.keepsUp(m.p) && attribute(m, Attributes.MOVEMENT_SPEED) * 2.158 > .7, "They keep up: " + attribute(m, Attributes.MOVEMENT_SPEED) * 2.158 + " a tick");
            m.p.setSprinting(false);
            MimicTravel.tick(m.p);
            m.ok(!MimicTravel.keepsUp(m.p) && Math.abs(attribute(m, Attributes.MOVEMENT_SPEED) - walks) < 1e-6 && runs > walks, "And when they stop, they've stopped");
        });
        m.finish(1, f::clean);
    }

    @GameTest(template = T, batch = "mimic_feet", timeoutTicks = 200)
    public static void withAFlyerNearTheyCanFlyAndComeDownGentlyWithout(GameTestHelper h) {
        NewHero m = mimic(h, 6), f = friend(h, m, ModAbilities.FLIGHT_ID, 10);
        m.check(() -> {
            f.p.getAbilities().mayfly = true; f.p.getAbilities().flying = true;
            m.p.tickCount = 5; MimicTravel.tick(m.p);
            m.ok(MimicTravel.along(m.p) && m.p.mayFly(), "Somebody's flying: so can they");
            m.p.getAbilities().flying = true; m.p.setPos(m.at(5, 6, 2)); m.p.setOnGround(false);
            f.p.getAbilities().flying = false;
            m.p.tickCount = 10; MimicTravel.tick(m.p);
            m.ok(MimicTravel.along(m.p) && m.p.mayFly(), "Nobody is, now, but there's a moment to get down in");
        });
        m.finish(MimicTravel.GETS_DOWN + 5, () -> {
            m.p.tickCount = 15; MimicTravel.tick(m.p);
            m.ok(!MimicTravel.along(m.p) && !m.p.getAbilities().flying && !m.p.mayFly(), "And then they can't");
            m.ok(m.p.hasEffect(MobEffects.SLOW_FALLING), "It's a gentle way down");
            f.clean();
        });
    }

    @GameTest(template = T, batch = "mimic_feet", timeoutTicks = 40)
    public static void twoAtOnceBringsTheLastOneAlong(GameTestHelper h) {
        NewHero m = mimic(h, 14, MimicSkills.TWO_AT_ONCE);
        m.check(() -> {
            MimicryService.remember(m.p, ModAbilities.HYDROKINESIS_ID, 5);
            MimicryService.remember(m.p, FIRE, 5);
            m.p.tickCount = 5; MimicTravel.tick(m.p);
            m.ok(FIRE.equals(MimicryService.channel(m.p)) && MimicryService.loan(m.p, ModAbilities.HYDROKINESIS_ID) != null, "Being fire, they've water along as well");
            MimicryService.beYourself(m.p);
            m.p.tickCount = 10; MimicTravel.tick(m.p);
        });
        m.finish(25, () -> m.ok(MimicryService.loan(m.p, ModAbilities.HYDROKINESIS_ID) == null, "As themselves, they haven't"));
    }

    // ---- How they fight
    @GameTest(template = T, batch = "mimic_style", timeoutTicks = 100)
    public static void theyFightTheSameAsYou(GameTestHelper h) {
        NewHero m = mimic(h, 10), f = friend(h, m, FIRE, 10);
        f.p.setPos(m.at(5, 2, 7));
        Pillager t = m.foe(0, 2.4, true);
        float[] was = {0};
        // Theirs, the same the other way round, and then their own; and crouched, a foot where its foot was going.
        for (int i = 0; i < 4; i++) {
            int blow = i;
            m.after(1 + i * 16, () -> {
                t.invulnerableTime = 0; t.setPos(m.at(5, 2, 4.4)); m.p.setPos(m.at(5, 2, 2)); m.look(Casts.centre(t));
                if (blow == 3) { m.p.setPose(Pose.CROUCHING); m.p.setShiftKeyDown(true); }
                m.ok(FightingStyles.of(m.p) == SameAsYou.STYLE && SameAsYou.STYLE.strike(m.p) >= 0, "Blow " + blow);
                m.ok(blow != 1 || ArmPosePayload.mirrored(m.p), "The second's the wrong way round");
            });
            m.after(12 + i * 16, () -> { m.ok(NewHero.hurt(t) > was[0], "Blow " + blow + " landed: " + NewHero.hurt(t)); was[0] = NewHero.hurt(t); });
        }
        m.after(64, () -> {
            m.p.setPose(Pose.STANDING); m.p.setShiftKeyDown(false);
            // The friend throws one of theirs, and that's how they hit now.
            f.look(Casts.centre(t));
            FightingStyles.strikeInput(f.p, t.getId());
            ArmPose theirs = ArmPosePayload.playing(f.p);
            m.ok(theirs != null && SameAsYou.theirs(m.p) == theirs, "They saw how that was done: " + theirs);
        });
        m.finish(66, () -> {
            MimicryService.remember(m.p, COLD, 5);
            m.ok(FightingStyles.of(m.p) != SameAsYou.STYLE && FightingStyles.of(m.p) != null, "Being somebody, they fight how that one fights");
            f.clean();
        });
    }

    @GameTest(template = T, batch = "mimic_style", timeoutTicks = 60)
    public static void afterYou(GameTestHelper h) {
        NewHero m = mimic(h, 10);
        Pillager t = m.foe(0, 2.2, true);
        t.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(30);
        m.check(() -> { m.look(Casts.centre(t)); SameAsYou.STYLE.counter(m.p, m.p.damageSources().mobAttack(t)); });
        m.finish(12, () -> m.ok(NewHero.hurt(t) > 2 && NewHero.hurt(t) <= 7.05F, "The swing that was coming, back at it, and 3 and one a tier at most: " + NewHero.hurt(t)));
    }

    // ---- What's hidden
    @GameTest(template = T, batch = "mimic_hidden", timeoutTicks = 60)
    public static void twoWhoCopyEachOtherAreJinxed(GameTestHelper h) {
        NewHero a = mimic(h, 10), b = friend(h, a, MIMIC, 10);
        a.check(() -> {
            MimicHidden.jinx(a.p, b.p);
            a.ok(MimicHidden.jinxed(a.p) && MimicHidden.jinxed(b.p), "Jinx");
            does(friendOf(h, a), FIRE, AbilitySlot.PRIMARY);
            a.ok(a.press("mimicry_copy_that") != AbilityUseResult.SUCCESS, "Neither can say a thing");
            a.ok(MimicHidden.punched(a.p, b.p) && !MimicHidden.jinxed(a.p) && !MimicHidden.jinxed(b.p), "Till one of them hits the other");
        });
        a.finish(1, b::clean);
    }
    /** Somebody with fire, gone again at the end of the check. */
    private static NewHero friendOf(GameTestHelper h, NewHero m) { NewHero f = new NewHero(h, FIRE, 10, true); f.p.setPos(m.at(3, 2, 4)); h.runAfterDelay(1, f::clean); return f; }

    @GameTest(template = T, batch = "mimic_hidden", timeoutTicks = 80)
    public static void theCatTheyCopyIsTheirs(GameTestHelper h) {
        NewHero m = mimic(h, 10);
        Cat cat = creature(m, EntityType.CAT, 0, 2.5);
        m.check(() -> {
            m.p.setPose(Pose.CROUCHING); m.p.setShiftKeyDown(true); m.look(Casts.centre(cat));
            for (int i = 0; i < 20; i++) MimicHidden.look(m.p);
            m.ok(Techniques.found(m.p, MIMIC, MimicHidden.COPYCAT), "Five seconds sat like a cat, and there's a cat sat like them");
        });
        m.finish(1, () -> {});
    }

    @GameTest(template = T, batch = "mimic_hidden", timeoutTicks = 60)
    public static void anEndermanBlinksFirst(GameTestHelper h) {
        NewHero m = mimic(h, 10);
        EnderMan e = creature(m, EntityType.ENDERMAN, 0, 5);
        m.check(() -> {
            for (int i = 0; i < 20; i++) { m.look(e.getEyePosition()); MimicHidden.look(m.p); }
            m.ok(Techniques.found(m.p, MIMIC, MimicHidden.STARING), "It blinked");
            m.ok(Glimpses.bright(m.p) != null && Glimpses.bright(m.p).seen == Seen.STEP, "And they can do what it does");
            for (int i = 0; i < MimicHidden.STEPS; i++) {
                m.p.setPos(m.at(5, 2, 2)); m.p.setOnGround(true); m.ready(); Copies.rest(m.p); m.look(m.at(5, 2, 8));
                m.ok(m.press("mimicry_copy_that") == AbilityUseResult.SUCCESS && m.p.position().distanceTo(m.at(5, 2, 2)) > 2, "Step " + i + ", told " + m.told);
            }
            m.ok(Glimpses.bright(m.p) == null, "Three times");
        });
        m.finish(1, () -> {});
    }

    @GameTest(template = T, batch = "mimic_hidden", timeoutTicks = 60)
    public static void theyGoOffLikeABell(GameTestHelper h) {
        NewHero m = mimic(h, 10);
        Pillager foe = m.foe(0, 6, true);
        m.check(() -> {
            Glimpses.gives(m.p, new Glimpse(foe, Seen.BELL, 1), 1);
            m.ok(m.press("mimicry_copy_that") == AbilityUseResult.SUCCESS && foe.hasEffect(MobEffects.GLOWING), "Everybody after the village shows, told " + m.told);
            m.ok(Techniques.found(m.p, MIMIC, MimicHidden.CRIER), "Town Crier");
        });
        m.finish(10, () -> {});
    }

    // ---- With other people's powers
    @GameTest(template = T, batch = "mimic_partners", timeoutTicks = 80)
    public static void oneRunsAtTheOtherAndTheyHandItOn(GameTestHelper h) {
        NewHero m = mimic(h, 10), f = friend(h, m, ModAbilities.SUPERSPEED_ID, 10);
        Pillager foe = m.foe(0, 8, true);
        m.check(() -> {
            f.p.setPos(m.at(5, 2, 0)); f.p.setKnownMovement(new Vec3(0, 0, .8));
            MimicPartners.look(m.p);
            m.ok(Casts.running(m.p, MimicPartners.Relay.class) == null, "Only somebody who's really running has it to hand on");
            MimicPartners.Relay r = Casts.start(new MimicPartners.Relay(m.p, f.p));
            for (int leg = 1; leg <= MimicPartners.LEGS; leg++) r.passes(leg % 2 == 1 ? m.p : f.p);
            m.ok(r.leg == MimicPartners.LEGS && r.has == f.p && f.p.hasEffect(MobEffects.MOVEMENT_SPEED), "Four hands on");
            f.p.setPos(foe.position().add(0, 0, -1.4));
        });
        m.after(1, () -> f.p.setKnownMovement(new Vec3(0, 0, .8)));
        m.finish(6, () -> {
            m.ok(Math.abs(NewHero.hurt(foe) - 22) < .1F, "And whoever's got it runs somebody down with it: " + NewHero.hurt(foe));
            m.ok(Casts.running(m.p, MimicPartners.Relay.class) == null, "Which is the end of it");
            f.clean();
        });
    }

    // ---- The admin's page
    @GameTest(template = T, batch = "mimic_admin", timeoutTicks = 40)
    public static void anAdminCanStartItMeetPeopleAndPutItAllBack(GameTestHelper h) {
        NewHero m = mimic(h, 10), other = new NewHero(h, FIRE, 10, true);
        other.p.setPos(m.at(8, 2, 2));
        m.check(() -> {
            m.ok(MimicAdmin.start(other.p, 0).contains("hasn't got"), "Only a mimic");
            m.ok(MimicAdmin.start(m.p, 0).contains("8 seconds") && MetEveryone.MET.surging(m.p), "Everyone they've met");
            MimicAdmin.start(m.p, 3);
            m.ok(!MetEveryone.MET.surging(m.p) && !MetEveryone.quiet(m.p), "And only themselves, and rested");
            m.ok(MimicAdmin.memory(m.p, true, FIRE).contains("carries it") && MimicryService.carries(m.p, FIRE) && MimicryService.themselves(m.p), "They've met fire, and they're still themselves");
            m.ok(MimicryService.choose(m.p, 0) && MimicAdmin.doing(m.p).startsWith("being "), MimicAdmin.doing(m.p));
            MimicAdmin.start(m.p, 3);
            m.ok(MimicAdmin.doing(m.p).startsWith("themselves"), MimicAdmin.doing(m.p));
            MimicAdmin.memory(m.p, false, FIRE);
            m.ok(Met.everybody(m.p).isEmpty() && !MimicryService.carries(m.p, FIRE), "And forgotten it");
            m.ok(MimicAdmin.memory(m.p, true, null).contains("met ") && Met.everybody(m.p).size() > 15, "Everybody, at once");
        });
        m.finish(1, other::clean);
    }

    @GameTest(template = T, batch = "mimic_partners", timeoutTicks = 80)
    public static void nobodyCanTellWhichOfThemItIs(GameTestHelper h) {
        NewHero m = mimic(h, 10), f = friend(h, m, ModAbilities.SHAPESHIFTING_ID, 10);
        Pillager foe = m.foe(0, 4, true);
        m.check(() -> {
            f.p.setPos(m.at(3.4, 2, 2));
            MimicPartners.look(m.p);
            m.ok(Casts.running(m.p, MimicPartners.Spot.class) == null, "Not while they look like themselves");
            com.jayptucker.heroesevolved.shapeshift.ShapeshiftService.morph(f.p, com.jayptucker.heroesevolved.shapeshift.ShapeshiftForm.of(m.p.getGameProfile()));
            MimicPartners.look(m.p);
            m.ok(Casts.running(m.p, MimicPartners.Spot.class) != null, "Two of the same one, side by side");
            float was = f.p.getHealth();
            f.p.invulnerableTime = 0;
            f.p.hurt(f.p.damageSources().mobAttack(foe), 6);
            m.ok(f.p.getHealth() == was && NewHero.hurt(foe) >= 5, "The wrong one, and that one was ready: " + f.p.getHealth() + ", " + NewHero.hurt(foe));
        });
        m.finish(4, f::clean);
    }
}

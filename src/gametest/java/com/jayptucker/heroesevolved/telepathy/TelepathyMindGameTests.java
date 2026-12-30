package com.jayptucker.heroesevolved.telepathy;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.FightingStyles;
import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Techniques;
import com.jayptucker.heroesevolved.telepathy.TelepathyMoves.Move;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.jayptucker.heroesevolved.telepathy.ThoughtKind.*;

/** Telepathy made again: take what one of them's thinking, and give it to another. The five keys, six ways each, and the skills. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class TelepathyMindGameTests {
    /** The hero stands at (5, 2, 2) of it, facing the far side: 26 blocks of flat ground ahead. */
    private static final String T = "cryo_rework_arena";
    static NewHero hero(GameTestHelper h, int level, String... nodes) { return new NewHero(h, ModAbilities.TELEPATHY_ID, level, nodes); }
    static boolean press(NewHero n, Move move, Press how) { return TelepathyMoves.press(n.p, move, how); }
    static boolean hold(NewHero n, Move move) { Press.down(n.p, move.key); return press(n, move, Press.TAP); }
    static void let(NewHero n, Move move) { TelepathyMoves.release(n.p, move); }
    /** One with nothing of its own to do, so what it does is what it was given. */
    static Pillager foe(NewHero n, double x, double z) { Pillager t = n.foe(x, z, false); t.removeAllGoals(g -> true); t.targetSelector.removeAllGoals(g -> true); return t; }
    static <M extends Mob> M mob(NewHero n, EntityType<M> type, double x, double z) {
        M t = type.create(n.h.getLevel());
        t.setPos(n.p.position().add(x, 0, z)); t.setPersistenceRequired(); t.removeAllGoals(g -> true); t.targetSelector.removeAllGoals(g -> true);
        return n.add(t);
    }
    static Wolf pet(NewHero n, double x, double z) { Wolf w = mob(n, EntityType.WOLF, x, z); w.setTame(true, true); w.setOwnerUUID(n.p.getUUID()); return w; }
    /** Something to give: what {@code about} was thinking. */
    static void carrying(NewHero n, ThoughtKind kind, LivingEntity about) { Thoughts.add(n.p, new Thought(kind, about), false); }
    static void look(NewHero n, LivingEntity t) { n.look(t.getEyePosition()); }

    // ---- The rule
    @GameTest(template = T, batch = "mindwork.rule", timeoutTicks = 80)
    public static void whatOneOfThemWasThinkingTheOtherDoes(GameTestHelper h) {
        NewHero n = hero(h, 1);
        Pillager after = foe(n, 0, 6), other = foe(n, 3, 6);
        n.check(() -> {
            after.setTarget(n.p);
            n.ok(press(n, Move.TAKE, Press.TAP), "Take: " + n.told);
            Thought th = Thoughts.next(n.p);
            n.ok(th != null && th.kind() == GET_THEM && th.about() == after, "What it was thinking is about it now: " + th);
            n.ok(Minds.blank(after) && after.getTarget() == null, "and it's standing there");
            after.setTarget(n.p);
            n.ok(after.getTarget() == null, "It can't think who it was after");
            look(n, other);
            n.ok(press(n, Move.GIVE, Press.TAP), "Give: " + n.told);
            n.ok(Thoughts.count(n.p) == 0 && Minds.given(other) != null, "It's in the other one's head");
        });
        n.finish(5, () -> {
            n.ok(other.getTarget() == after, "and that's who it's after: " + other.getTarget());
            other.setTarget(n.p);
            n.ok(other.getTarget() == after, "Nothing else gets a look in");
        });
    }
    @GameTest(template = T, batch = "mindwork.wakes", timeoutTicks = 120)
    public static void anEmptyOneWakesWhenItsHit(GameTestHelper h) {
        NewHero n = hero(h, 1);
        Pillager hit = foe(n, 0, 5), left = foe(n, 4, 5);
        n.check(() -> {
            n.ok(Minds.empty(n.p, hit, Minds.EMPTY, 0) && Minds.empty(n.p, left, Minds.EMPTY, 0), "Two empty heads");
            n.p.hurt(n.p.damageSources().mobAttack(hit), 4);
            n.ok(n.p.getHealth() == n.p.getMaxHealth(), "It can't hit anybody like that: " + n.p.getHealth());
            hit.hurt(n.p.damageSources().playerAttack(n.p), 6);
            n.ok(Math.abs(NewHero.hurt(hit) - 10) < .1, "The blow that wakes it is four harder: " + NewHero.hurt(hit));
            n.ok(!Minds.blank(hit), "and it's awake");
            look(n, hit);
            n.ok(press(n, Move.TAKE, Press.TAP) && !Minds.blank(hit), "So soon after, they only get a copy");
        });
        n.after(Minds.EMPTY - 4, () -> n.ok(Minds.blank(left), "Three seconds"));
        n.finish(Minds.EMPTY + 3, () -> n.ok(!Minds.blank(left), "and it has remembered"));
    }
    @GameTest(template = T, batch = "mindwork.fuse", timeoutTicks = 60)
    public static void aLitFuseComesOutOfACreeper(GameTestHelper h) {
        NewHero n = hero(h, 1);
        Creeper c = mob(n, EntityType.CREEPER, 0, 5);
        Pillager t = foe(n, 3, 6);
        n.check(() -> { c.ignite(); c.setSwellDir(1); });
        n.after(6, () -> {
            n.ok(press(n, Move.TAKE, Press.TAP) && Thoughts.next(n.p).kind() == ANY_SECOND, "It was thinking: " + Thoughts.next(n.p));
            look(n, t);
            n.ok(press(n, Move.GIVE, Press.TAP), "Give: " + n.told);
            t.setTarget(n.p);
            n.ok(t.getTarget() == null, "Its eyes are shut");
        });
        n.finish(45, () -> n.ok(c.isAlive() && c.getSwellDir() <= 0 && !c.isIgnited(), "and the creeper has forgotten all about it"));
    }
    @GameTest(template = T, batch = "mindwork.run", timeoutTicks = 80)
    public static void whatAChickenThoughtTheyRunFrom(GameTestHelper h) {
        NewHero n = hero(h, 1);
        Chicken c = mob(n, EntityType.CHICKEN, 0, 4);
        Pillager t = foe(n, 3, 5);
        double[] was = {0};
        n.check(() -> {
            carrying(n, RUN, c);
            look(n, t); was[0] = t.distanceTo(c);
            n.ok(press(n, Move.GIVE, Press.TAP), "Give: " + n.told);
        });
        n.finish(50, () -> n.ok(t.distanceTo(c) > was[0] + 3, "It's a long way from the chicken: " + was[0] + " to " + t.distanceTo(c)));
    }
    @GameTest(template = T, batch = "mindwork.follow", timeoutTicks = 100)
    public static void waitForMeWalksAfterWhoeverItCameFrom(GameTestHelper h) {
        NewHero n = hero(h, 1);
        Cow cow = mob(n, EntityType.COW, -4, 12);
        Pillager t = foe(n, 3, 3);
        n.check(() -> { carrying(n, WAIT_FOR_ME, cow); look(n, t); n.ok(press(n, Move.GIVE, Press.TAP), "Give: " + n.told); });
        n.finish(80, () -> n.ok(t.distanceTo(cow) < 6, "It's gone and stood by the cow: " + t.distanceTo(cow)));
    }

    // ---- Read Mind
    @GameTest(template = T, batch = "mindwork.read", timeoutTicks = 120)
    public static void oneLookReadsItAndHoldingReadsAllOfIt(GameTestHelper h) {
        NewHero n = hero(h, 1);
        Pillager t = foe(n, 0, 8), by = foe(n, 3, 8);
        n.check(() -> {
            n.ok(hold(n, Move.READ), "Read Mind: " + n.told);
            n.ok(Reads.depth(n.p, t) == Reads.READ && !Reads.has(n.p, by), "One look, and only at that one");
        });
        n.after(Reads.DEEP_AFTER + 2, () -> n.ok(Reads.depth(n.p, t) == Reads.DEEP, "Two seconds for what's under it: " + Reads.depth(n.p, t)));
        n.finish(Reads.ALL_AFTER + 3, () -> n.ok(Reads.depth(n.p, t) == Reads.ALL_THE_WAY, "Four for the rest: " + Reads.depth(n.p, t)));
    }
    @GameTest(template = T, batch = "mindwork.read_let", timeoutTicks = 100)
    public static void lettingGoStopsTheReading(GameTestHelper h) {
        NewHero n = hero(h, 1);
        Pillager t = foe(n, 0, 8);
        n.check(() -> n.ok(hold(n, Move.READ), "Read Mind"));
        n.after(12, () -> { n.ok(com.jayptucker.heroesevolved.energy.StaminaDrain.active(n.p, "telepathy_read_mind"), "It costs while it's held"); let(n, Move.READ); });
        n.finish(60, () -> n.ok(Reads.depth(n.p, t) == Reads.READ && !com.jayptucker.heroesevolved.energy.StaminaDrain.active(n.p, "telepathy_read_mind"), "No deeper than a look"));
    }
    @GameTest(template = T, batch = "mindwork.reads", timeoutTicks = 60)
    public static void fromAboveInPassingAndAfterADodge(GameTestHelper h) {
        NewHero n = hero(h, 1), up = hero(h, 1), by = hero(h, 1);
        Pillager a = foe(n, 4, 5), b = foe(n, -4, 6), beside = foe(n, 1.5, 0);
        n.check(() -> {
            up.p.setPos(up.p.position().add(0, 4, 4));
            n.ok(TelepathyMoves.press(up.p, Move.READ, Press.AIR), "In the air: " + up.told);
            n.ok(Reads.has(up.p, a) && Reads.has(up.p, b), "Every mind below them");
            n.ok(TelepathyMoves.press(by.p, Move.READ, Press.SPRINT), "Running");
            n.ok(press(n, Move.READ, Press.DODGE), "After a dodge");
            n.ok(Reads.knowing(n.p) && Reads.has(n.p, a), "They know what's coming, and who from");
        });
        n.after(4, () -> { n.ok(Reads.has(by.p, beside) && !Reads.has(by.p, b), "Only who they brush past"); up.clean(); by.clean(); });
        n.finish(5, () -> {});
    }

    // ---- Take
    @GameTest(template = T, batch = "mindwork.take_two", timeoutTicks = 60)
    public static void holdingTakesTheOneUnderItToo(GameTestHelper h) {
        NewHero n = hero(h, 10), one = hero(h, 1);
        Pillager t = foe(n, 0, 6);
        n.check(() -> { one.clean(); t.setTarget(n.p); n.ok(hold(n, Move.TAKE), "Take"); });
        n.finish(12, () -> {
            n.ok(Thoughts.count(n.p) == 2, "Two of them round their head at Level 10: " + Thoughts.count(n.p));
            n.ok(Minds.left(t) > 90, "and it's gone for six seconds: " + Minds.left(t));
        });
    }
    @GameTest(template = T, batch = "mindwork.room", timeoutTicks = 60)
    public static void theresRoomForSoMany(GameTestHelper h) {
        NewHero n = hero(h, 1), ten = hero(h, 10), all = hero(h, 20);
        n.check(() -> {
            n.ok(Thoughts.room(n.p) == 1 && Thoughts.room(ten.p) == 2 && Thoughts.room(all.p) == 3, "One, two at Level 10, three at 20");
            Cow a = mob(n, EntityType.COW, 0, 5);
            carrying(n, HUNGRY, a); carrying(n, RUN, a);
            n.ok(Thoughts.count(n.p) == 1 && Thoughts.next(n.p).kind() == RUN, "With no room, the old one goes: " + Thoughts.next(n.p));
            Thoughts.knocked(n.p, Thoughts.KNOCKS - 1);
            n.ok(Thoughts.count(n.p) == 1, "A knock doesn't shift it");
            Thoughts.knocked(n.p, Thoughts.KNOCKS + 1);
            n.ok(Thoughts.count(n.p) == 0, "A real one does");
            ten.clean(); all.clean();
        });
        n.finish(1, () -> {});
    }
    @GameTest(template = T, batch = "mindwork.scoop", timeoutTicks = 60)
    public static void fromAboveEverybodyInTheRingGoesBlank(GameTestHelper h) {
        NewHero n = hero(h, 5);
        Pillager a = foe(n, 1, 4), b = foe(n, -1.5, 5), far = foe(n, 0, 14);
        n.check(() -> {
            n.p.setPos(n.p.position().add(0, 4, 4)); n.p.setOnGround(false);
            n.ok(press(n, Move.TAKE, Press.AIR), "Take in the air: " + n.told);
            n.ok(Minds.blank(a) && Minds.blank(b) && !Minds.blank(far), "Everybody in the ring, and nobody else");
            n.ok(Thoughts.count(n.p) == 1, "They keep the one");
        });
        n.finish(1, () -> {});
    }
    @GameTest(template = T, batch = "mindwork.lift", timeoutTicks = 80)
    public static void inPassingItWalksOnBeforeItNotices(GameTestHelper h) {
        NewHero n = hero(h, 5);
        Pillager t = foe(n, 1.5, 1);
        n.check(() -> { n.ok(press(n, Move.TAKE, Press.SPRINT), "Take, running: " + n.told); n.ok(Thoughts.count(n.p) == 1 && !Minds.blank(t), "They have it, and it hasn't noticed"); });
        n.finish(Takes.NOTICES + 3, () -> n.ok(Minds.blank(t), "Now it has"));
    }
    @GameTest(template = T, batch = "mindwork.soothe", timeoutTicks = 60)
    public static void whatTroublesAFriendGoesIntoAFoe(GameTestHelper h) {
        NewHero n = hero(h, 10, TelepathySkills.PENNY);
        Wolf friend = pet(n, 1, 3);
        Pillager t = foe(n, 0, 7);
        n.check(() -> {
            friend.setHealth(1);
            friend.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 200, 1));
            n.p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 200));
            n.ok(press(n, Move.TAKE, Press.SNEAK), "Take, sneaking: " + n.told);
            n.ok(!friend.hasEffect(MobEffects.MOVEMENT_SLOWDOWN) && Thoughts.next(n.p).kind() == TROUBLE, "It's off its mind: " + Thoughts.next(n.p));
            look(n, t);
            n.ok(press(n, Move.GIVE, Press.TAP), "Give: " + n.told);
            n.ok(t.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "and on somebody else's");
        });
        n.finish(45, () -> n.ok(friend.getHealth() > 2.5, "A penny for them mends it as well: " + friend.getHealth()));
    }

    // ---- Give
    @GameTest(template = T, batch = "mindwork.press_in", timeoutTicks = 60)
    public static void withBothHandsNobodyGetsItOut(GameTestHelper h) {
        NewHero n = hero(h, 5);
        Pillager about = foe(n, 5, 9), t = foe(n, 0, 6);
        n.check(() -> { carrying(n, GET_THEM, about); n.ok(hold(n, Move.GIVE), "Give: " + n.told); n.ok(!Minds.fixed(t) && Minds.left(t) <= 200, "Ten seconds"); });
        n.finish(12, () -> {
            n.ok(Minds.fixed(t) && Minds.left(t) > 300, "Twenty, and it's in there: " + Minds.left(t));
            let(n, Move.GIVE);
            n.ok(press(n, Move.TAKE, Press.TAP) && !Minds.blank(t), "All that comes out is a copy");
        });
    }
    @GameTest(template = T, batch = "mindwork.sprinkle", timeoutTicks = 60)
    public static void letGoOfOverThemThreeCatchIt(GameTestHelper h) {
        NewHero n = hero(h, 5);
        Cow about = mob(n, EntityType.COW, 0, 18);
        Pillager[] t = {foe(n, 1, 4), foe(n, -1, 4), foe(n, 0, 6), foe(n, 3, 7)};
        n.check(() -> {
            carrying(n, RUN, about);
            n.p.setPos(n.p.position().add(0, 4, 4)); n.p.setOnGround(false);
            n.ok(press(n, Move.GIVE, Press.AIR), "Give in the air: " + n.told);
            int had = 0;
            for (Pillager x : t) if (Minds.given(x) != null) had++;
            n.ok(had == 3 && Thoughts.count(n.p) == 0, "Three of the four: " + had);
        });
        n.finish(1, () -> {});
    }
    @GameTest(template = T, batch = "mindwork.toss", timeoutTicks = 120)
    public static void oneLeftLyingAboutGoesIntoWhoeverStepsOnIt(GameTestHelper h) {
        NewHero n = hero(h, 5);
        Cow about = mob(n, EntityType.COW, 6, 18);
        n.check(() -> { carrying(n, RUN, about); n.ok(press(n, Move.GIVE, Press.SPRINT), "Give, running: " + n.told); });
        Pillager[] t = {null};
        n.after(14, () -> { n.ok(Gives.lying() >= 1, "It's lying there"); t[0] = foe(n, 0, Gives.THROWN); });
        n.finish(20, () -> n.ok(Minds.given(t[0]) != null && Minds.given(t[0]).kind() == RUN, "It stepped on it"));
    }
    @GameTest(template = T, batch = "mindwork.refuses", timeoutTicks = 60)
    public static void someThingsCantBeGivenAway(GameTestHelper h) {
        NewHero n = hero(h, 5);
        Wolf friend = pet(n, 3, 2);
        Pillager t = foe(n, 0, 6);
        n.check(() -> {
            n.ok(!press(n, Move.GIVE, Press.TAP), "Nothing to give");
            carrying(n, GET_THEM, t);
            n.ok(!press(n, Move.GIVE, Press.TAP) && Thoughts.count(n.p) == 1, "It can't go for itself, and they've still got it");
            Thoughts.spend(n.p);
            carrying(n, GET_THEM, friend);
            n.ok(!press(n, Move.GIVE, Press.TAP) && Minds.given(t) == null, "Nobody's sent after a friend");
        });
        n.finish(1, () -> {});
    }
    @GameTest(template = T, batch = "mindwork.passes_on", timeoutTicks = 60)
    public static void whoeverSwungGetsItAboutTheOneBesideIt(GameTestHelper h) {
        NewHero n = hero(h, 5);
        Pillager swung = foe(n, 0, 3), beside = foe(n, 2.5, 4);
        Cow cow = mob(n, EntityType.COW, 0, 18);
        n.check(() -> {
            carrying(n, GET_THEM, cow);
            n.p.setLastHurtByMob(swung);
            n.ok(press(n, Move.GIVE, Press.DODGE), "Give after a dodge: " + n.told);
            n.ok(Minds.given(swung) != null && Minds.given(swung).about() == beside, "It's about whoever is next to it: " + Minds.given(swung));
        });
        n.finish(1, () -> {});
    }

    // ---- Puppet
    @GameTest(template = T, batch = "mindwork.puppet", timeoutTicks = 100)
    public static void onlyAnEmptyHeadHasRoomInIt(GameTestHelper h) {
        NewHero n = hero(h, 10);
        Pillager t = foe(n, 0, 6);
        n.check(() -> {
            n.ok(!press(n, Move.PUPPET, Press.TAP), "Somebody's home");
            Minds.empty(n.p, t, 60, 0);
            Press.up(n.p, Move.PUPPET.key);
            n.ok(press(n, Move.PUPPET, Press.TAP), "Nobody is: " + n.told);
        });
        n.finish(50, () -> n.ok(PossessionService.controlling(n.p), "They're in"));
    }
    @GameTest(template = T, batch = "mindwork.strings", timeoutTicks = 100)
    public static void atArmsLengthItHitsWhoTheyHit(GameTestHelper h) {
        NewHero n = hero(h, 10);
        Pillager t = foe(n, 0, 5), beyond = foe(n, 0, 7);
        n.check(() -> { Minds.empty(n.p, t, 60, 0); n.ok(hold(n, Move.PUPPET), "Puppet, held: " + n.told); });
        n.after(16, () -> { n.ok(!PossessionService.occupied(n.p), "They're still awake"); n.ok(Minds.blank(t), "and it's still empty"); n.p.swing(InteractionHand.MAIN_HAND); });
        n.after(19, () -> n.ok(NewHero.hurt(beyond) > 2, "They swung, and so did it: " + NewHero.hurt(beyond)));
        n.after(22, () -> let(n, Move.PUPPET));
        n.finish(40, () -> n.ok(!com.jayptucker.heroesevolved.energy.StaminaDrain.active(n.p, "telepathy_arms_length"), "Let go, it's over"));
    }
    @GameTest(template = T, batch = "mindwork.borrow", timeoutTicks = 60)
    public static void forOneSecondItsArmIsTheirs(GameTestHelper h) {
        NewHero n = hero(h, 10);
        Pillager swung = foe(n, 0, 3), beside = foe(n, 2, 4);
        n.check(() -> { n.p.setLastHurtByMob(swung); n.ok(press(n, Move.PUPPET, Press.DODGE), "Puppet after a dodge: " + n.told); });
        n.finish(Puppets.BORROWED + 3, () -> n.ok(NewHero.hurt(beside) > 2 && NewHero.hurt(n.p) == 0, "It has hit the one beside it: " + NewHero.hurt(beside)));
    }
    @GameTest(template = T, batch = "mindwork.leaves", timeoutTicks = 140)
    public static void lettingGoLeavesAThoughtBehind(GameTestHelper h) {
        NewHero n = hero(h, 10);
        Pillager t = foe(n, 0, 5), other = foe(n, 5, 9);
        n.check(() -> { Minds.empty(n.p, t, 60, 0); n.ok(press(n, Move.PUPPET, Press.TAP), "Puppet"); });
        n.after(45, () -> { n.ok(PossessionService.controlling(n.p), "They're in"); carrying(n, GET_THEM, other); PossessionService.end(n.p, "out"); });
        n.finish(48, () -> { n.ok(press(n, Move.PUPPET, Press.SNEAK), "And away: " + n.told); n.ok(Minds.given(t) != null && Minds.given(t).about() == other, "It has something to be getting on with: " + Minds.given(t)); });
    }

    // ---- The skills
    @GameTest(template = T, batch = "mindwork.evolutions", timeoutTicks = 60)
    public static void whatTheEvolutionsDo(GameTestHelper h) {
        NewHero sweep = hero(h, 10, TelepathySkills.CLEAN_SWEEP), copy = hero(h, 10, TelepathySkills.CARBON_COPY), fixed = hero(h, 10, TelepathySkills.FIXED_IDEA), skim = hero(h, 10, TelepathySkills.SKIM);
        Pillager t = foe(sweep, 0, 6), about = foe(sweep, 4, 9), near = foe(sweep, 3, 8);
        sweep.check(() -> {
            sweep.ok(press(skim, Move.READ, Press.TAP) && Reads.has(skim.p, near), "Skim reads everyone standing with it");
            sweep.ok(press(copy, Move.TAKE, Press.TAP) && !Minds.blank(t) && Thoughts.count(copy.p) == 1 && Thoughts.room(copy.p) == 3, "A Carbon Copy leaves it none the wiser");
            sweep.ok(press(sweep, Move.TAKE, Press.TAP) && Minds.left(t) > 95, "Clean Sweep: five seconds: " + Minds.left(t));
            t.hurt(sweep.p.damageSources().playerAttack(sweep.p), 2);
            sweep.ok(Minds.blank(t), "and the first blow doesn't wake it");
            carrying(fixed, GET_THEM, about);
            sweep.ok(press(fixed, Move.GIVE, Press.TAP) && Minds.fixed(t) && Minds.left(t) > 390, "A Fixed Idea: twenty seconds: " + Minds.left(t));
            copy.clean(); fixed.clean(); skim.clean();
        });
        sweep.finish(1, () -> {});
    }
    @GameTest(template = T, batch = "mindwork.catching", timeoutTicks = 80)
    public static void whoeverTheyBumpIntoThinksItToo(GameTestHelper h) {
        NewHero n = hero(h, 10, TelepathySkills.CATCHING);
        Cow about = mob(n, EntityType.COW, 0, 16);
        Pillager t = foe(n, 0, 6), touching = foe(n, .8, 6), apart = foe(n, 6, 3);
        n.check(() -> { carrying(n, WAIT_HERE, about); n.ok(press(n, Move.GIVE, Press.TAP), "Give: " + n.told); });
        n.finish(25, () -> n.ok(Minds.given(touching) != null && Minds.given(apart) == null, "The one it's touching has it, and the one that's not hasn't"));
    }
    @GameTest(template = T, batch = "mindwork.voice", timeoutTicks = 60)
    public static void whoeverHeardItThinksItToo(GameTestHelper h) {
        NewHero n = hero(h, 18, TelepathySkills.EDENS_VOICE);
        Cow about = mob(n, EntityType.COW, 0, 20);
        Pillager t = foe(n, 0, 6), near = foe(n, 4, 8), far = foe(n, 0, 18);
        n.check(() -> { carrying(n, RUN, about); n.ok(press(n, Move.GIVE, Press.TAP), "Give: " + n.told); n.ok(Minds.given(near) != null && Minds.given(far) == null, "The one who heard has it"); });
        n.finish(1, () -> {});
    }

    // ---- Two Fingers
    @GameTest(template = T, batch = "mindwork.style", timeoutTicks = 80)
    public static void twoFingersOnTheForeheadReadsIt(GameTestHelper h) {
        NewHero n = hero(h, 5);
        Pillager t = foe(n, 0, 2);
        n.check(() -> { n.p.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY); n.ok(FightingStyles.of(n.p) == TelepathyStyle.STYLE && TelepathyStyle.STYLE.strike(n.p) >= 0, "Two fingers"); });
        n.finish(8, () -> n.ok(NewHero.hurt(t) > .5 && Reads.has(n.p, t), "It's read: " + NewHero.hurt(t)));
    }

    // ---- Things nobody's told them
    @GameTest(template = T, batch = "mindwork.yourself", timeoutTicks = 60)
    public static void theyCanTellThemselves(GameTestHelper h) {
        NewHero n = hero(h, 5);
        Cow about = mob(n, EntityType.COW, 0, 16);
        n.check(() -> {
            carrying(n, RUN, about); n.p.setXRot(85);
            n.ok(press(n, Move.GIVE, Press.TAP) && n.p.hasEffect(MobEffects.MOVEMENT_SPEED) && Techniques.found(n.p, ModAbilities.TELEPATHY_ID, "talking_to_yourself"), "Run: " + n.told);
            carrying(n, GET_THEM, about);
            n.ok(!press(n, Move.GIVE, Press.TAP) && Thoughts.count(n.p) == 1, "Not everything's worth telling themselves");
        });
        n.finish(1, () -> {});
    }
    @GameTest(template = T, batch = "mindwork.train", timeoutTicks = 100)
    public static void fourInARowAreATrain(GameTestHelper h) {
        NewHero n = hero(h, 10);
        Sheep front = mob(n, EntityType.SHEEP, 0, 12);
        Pillager a = foe(n, 0, 9), b = foe(n, 0, 6), c = foe(n, 0, 3);
        n.check(() -> {
            LivingEntity last = front;
            for (Pillager x : new Pillager[]{a, b, c}) { n.ok(Minds.give(n.p, x, new Thought(WAIT_FOR_ME, last), 200, false, null), "Into the next"); last = x; }
            var line = TelepathyHidden.trains(n.p);
            n.ok(line.size() == 1 && line.getFirst().size() == 4 && line.getFirst().getFirst() == front, "One line of four, with the sheep at the front: " + line);
        });
        n.finish(80, () -> n.ok(c.distanceTo(front) < 12, "They stay together"));
    }
}

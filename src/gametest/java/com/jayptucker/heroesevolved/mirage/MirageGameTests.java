package com.jayptucker.heroesevolved.mirage;

import com.jayptucker.heroesevolved.ability.AbilityUseResult;
import com.jayptucker.heroesevolved.mirage.MirageGeometry.Shape;
import com.jayptucker.heroesevolved.network.LiePayload;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.Painting;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

import static com.jayptucker.heroesevolved.mirage.MirageFixtures.only;
import static com.jayptucker.heroesevolved.mirage.MirageFixtures.wall;
import static com.jayptucker.heroesevolved.mirage.MirageFixtures.wolf;
import static com.jayptucker.heroesevolved.mirage.MirageGeometry.*;
import static com.jayptucker.heroesevolved.mirage.Shimmers.SHIMMERS;
import static com.jayptucker.heroesevolved.newpower.NewHero.hurt;

/**
 * What a Mirage does, on the ticks it is drawn doing it: who believes a lie, how fast and until when; what they do about it;
 * being found out; coming true for one blow; fronts, brawls and giants; the heat and Only Light; walking on nothing; the
 * tree's own answers, its hidden techniques, and that no block and no creature is ever really there.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class MirageGameTests {
    private static final String WOLF = "mirage_cry_wolf", TRUE = "mirage_come_true", FRONT = "mirage_false_front", COAT = "mirage_turncoat", TALE = "mirage_tall_tale";
    private static final int NOON = 6000, NIGHT = 18_000;

    private static NewHero hero(GameTestHelper h, int level, String... nodes) { return hero(h, level, false, nodes); }
    /** At noon, unless the test says otherwise: at dawn everything is half believed already. */
    private static NewHero hero(GameTestHelper h, int level, boolean real, String... nodes) {
        String[] ids = new String[nodes.length];
        for (int i = 0; i < nodes.length; i++) ids[i] = "mirage_" + nodes[i];
        h.getLevel().setDayTime(NOON);
        NewHero hero = new NewHero(h, NewPowers.MIRAGE, level, real, ids);
        MirageFixtures.rested(hero);
        return hero;
    }
    private static void tap(NewHero hero, String move) { hero.ok(hero.press(move) == AbilityUseResult.SUCCESS, move + " casts (" + hero.told + ")"); hero.release(move); }
    private static void hold(NewHero hero, String move) { hero.ok(hero.press(move) == AbilityUseResult.SUCCESS, move + " casts (" + hero.told + ")"); }
    private static void sneaks(NewHero hero, String move) { hero.p.setShiftKeyDown(true); tap(hero, move); hero.p.setShiftKeyDown(false); }
    private static int short_(NewHero hero) { return (int) SHIMMERS.capacity(hero.p) - SHIMMERS.home(hero.p); }
    /** A foe with its body but none of its own plans. */
    private static Pillager plain(NewHero hero, double x, double z) {
        Pillager foe = hero.foe(x, z, false);
        foe.goalSelector.removeAllGoals(g -> true); foe.targetSelector.removeAllGoals(g -> true);
        return foe;
    }
    private static double grown(NewHero hero) { return NewPowers.grown(MirageService.level(hero.p)); }
    private static void strikes(NewHero hero, Pillager foe, float hard) { foe.invulnerableTime = 0; foe.hurt(hero.p.damageSources().playerAttack(hero.p), hard); }
    private static float struck(NewHero hero, Pillager by, float hard) {
        float was = hero.p.getHealth();
        hero.p.invulnerableTime = 0;
        hero.p.hurt(hero.p.damageSources().mobAttack(by), hard);
        return was - hero.p.getHealth();
    }

    /** The cage and the lid a test stands in are walls to anybody's eyes: gone, for something that comes down out of the sky. */
    private static void openSky(GameTestHelper h) { net.minecraft.gametest.framework.StructureUtils.removeBarriers(h.getBounds(), h.getLevel()); }

    // ---- Being believed

    /** One foe takes a second over each step; it is drawn sliding in from nothing, and there is no creature behind it. */
    @GameTest(template = "rewind_empty", batch = "mirage.climbs", timeoutTicks = 120)
    public static void beliefClimbsAStepASecond(GameTestHelper h) {
        NewHero hero = hero(h, 5);
        Pillager foe = hero.foe(0, 7, true);
        int[] bodies = new int[1];
        hero.check(() -> {
            bodies[0] = h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.Entity.class, hero.p.getBoundingBox().inflate(8)).size();
            hero.look(hero.at(5, 2, 6)); tap(hero, WOLF);
            Lie l = only(hero, Shape.WOLF);
            hero.ok(l.belief == 0 && l.steps() == 0 && short_(hero) == 1, "Told, and nobody believes it yet: " + l.belief);
            hero.ok(h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.Entity.class, hero.p.getBoundingBox().inflate(8)).size() == bodies[0], "Nothing has come into the world");
        });
        hero.after(STEP + 5, () -> { Lie l = only(hero, Shape.WOLF); hero.ok(l.steps() == 1 && Belief.believes(foe, l), "A step in a second: " + l.belief); });
        hero.finish(3 * STEP + 8, () -> hero.ok(only(hero, Shape.WOLF).steps() == STEPS, "Certain in three: " + only(hero, Shape.WOLF).belief));
    }

    /** A crowd is easier to fool than one: they look at each other. */
    @GameTest(template = "rewind_empty", batch = "mirage.crowd", timeoutTicks = 60)
    public static void aCrowdBelievesFasterThanOne(GameTestHelper h) {
        NewHero hero = hero(h, 5);
        for (int x = -2; x <= 2; x += 2) hero.foe(x, 7, true);
        hero.check(() -> wolf(hero, hero.at(5, 2, 6), 0));
        hero.finish(STEP / 2 + 3, () -> hero.ok(only(hero, Shape.WOLF).steps() == 1, "Three of them, twice as fast: " + only(hero, Shape.WOLF).belief));
    }

    /** Out of sight nobody believes it, a wolf goes by smell, and a sound is only ever believed one step. */
    @GameTest(template = "rewind_empty", batch = "mirage.sight", timeoutTicks = 100)
    public static void nobodyBelievesWhatTheyCannotSee(GameTestHelper h) {
        NewHero hero = hero(h, 5);
        Pillager foe = hero.foe(0, 8, true);
        net.minecraft.world.entity.animal.Wolf real = EntityType.WOLF.create(h.getLevel());
        real.setNoAi(true); real.moveTo(hero.at(8, 2, 4));
        hero.add(real);
        for (int x = 0; x < 12; x++) for (int y = 2; y < 6; y++) h.setBlock(x, y, 8, Blocks.STONE);
        hero.check(() -> wolf(hero, hero.at(5, 2, 5), 0));
        hero.after(30, () -> {
            Lie l = only(hero, Shape.WOLF);
            hero.ok(l.belief == 0 && !Belief.notices(foe, l), "There is a wall between: " + l.belief);
            hero.ok(!Belief.notices(real, l), "and a real wolf smells nothing there");
            hero.look(Casts.centre(foe)); sneaks(hero, WOLF);
            Lie hiss = only(hero, Shape.HISS);
            hero.ok(hiss.steps() == 1 && Belief.cap(hiss) == 1, "A sound: believed at once, and never more than one step");
        });
        hero.finish(34, () -> {});
    }

    /** Strangers are never told that it's a lie, or how far anybody believes it; the owner and their friends are. */
    @GameTest(template = "rewind_empty", batch = "mirage.told")
    public static void onlyItsOwnSideIsToldItIsALie(GameTestHelper h) {
        NewHero hero = hero(h, 10, true), friend = new NewHero(h, NewPowers.AURORA, 5, true), other = new NewHero(h, NewPowers.SHADE, 5, true);
        friend.p.setPos(hero.at(3, 2, 2)); other.p.setPos(hero.at(5, 2, 9));
        hero.check(() -> {
            hero.ally(friend); hero.pvp();
            Lie l = wolf(hero, hero.at(5, 2, 5), 2);
            l.state |= DRIVEN;
            LiePayload mine = l.payload(hero.p), theirs = l.payload(friend.p), strange = l.payload(other.p);
            hero.ok((mine.wire() & LiePayload.OURS) != 0 && (mine.wire() & LiePayload.MINE) != 0 && mine.belief() == 2, "Their own: " + mine);
            hero.ok((theirs.wire() & LiePayload.OURS) != 0 && theirs.belief() == 2, "A friend: " + theirs);
            hero.ok((strange.wire() & (LiePayload.OURS | LiePayload.MINE)) == 0 && strange.belief() == -1 && strange.owner() == -1 && strange.state() == 0, "A stranger hears of a wolf, and no more: " + strange);
            SHIMMERS.surge(hero.p, true);
            hero.ok((l.payload(hero.p).wire() & LiePayload.OURS) == 0, "and in the heat, neither do they");
        });
        hero.finish(2, () -> { friend.clean(); other.clean(); });
    }

    /** A player only believes what is in front of their eyes. */
    @GameTest(template = "rewind_empty", batch = "mirage.looking", timeoutTicks = 60)
    public static void aPlayerHasToBeLooking(GameTestHelper h) {
        NewHero hero = hero(h, 5, true), other = new NewHero(h, NewPowers.SHADE, 5, true);
        other.p.setPos(hero.at(5, 2, 10));
        hero.check(() -> { hero.pvp(); other.look(hero.at(5, 3, 14)); wolf(hero, hero.at(5, 2, 5), 0); });
        hero.after(16, () -> { hero.ok(only(hero, Shape.WOLF).belief == 0, "Looking the other way: " + only(hero, Shape.WOLF).belief); other.look(hero.at(5, 2.6, 5)); });
        hero.finish(16 + STEP + 8, () -> { hero.ok(only(hero, Shape.WOLF).steps() >= 1, "Looking: " + only(hero, Shape.WOLF).belief); other.clean(); });
    }

    /** A boss gives it a glance, and then has seen enough. */
    @GameTest(template = "rewind_empty", batch = "mirage.boss", timeoutTicks = 100)
    public static void aBossIsOnlyFooledForTwoSeconds(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        var boss = EntityType.WITHER.create(h.getLevel());
        boss.setNoAi(true); boss.moveTo(hero.at(5, 2, 9));
        hero.add(boss);
        hero.check(() -> { hero.ok(Casts.boss(boss), "Fixture: a boss"); wolf(hero, hero.at(5, 2, 5), 1); });
        hero.after(12, () -> hero.ok(Belief.believes(boss, only(hero, Shape.WOLF)), "For a moment"));
        hero.finish(BOSS_SEES + 14, () -> {
            hero.ok(!Belief.believes(boss, only(hero, Shape.WOLF)), "It has looked long enough");
            hero.ok(!Belief.open(boss, only(hero, Shape.WOLF)), "and won't be told again for a while");
        });
    }

    // ---- What they do about it

    /** They keep their distance from something with teeth, by walking there themselves. */
    @GameTest(template = "rewind_empty", batch = "mirage.backs", timeoutTicks = 120)
    public static void theyBackAwayFromIt(GameTestHelper h) {
        NewHero hero = hero(h, 5);
        Pillager foe = plain(hero, 0, 5);
        Vec3 at = hero.at(5, 2, 5.6);
        hero.check(() -> { wolf(hero, at, 1.2); hero.ok(flat(foe.position(), at) < 2, "Fixture: right in front of it"); });
        hero.finish(50, () -> {
            hero.ok(flat(foe.position(), at) >= 2.6, "Three blocks, thank you: " + flat(foe.position(), at));
            hero.ok(hurt(foe) == 0 && !Captives.bound(foe) && !only(hero, Shape.WOLF).ended(), "on its own feet, and none the wiser");
        });
    }

    /** With nowhere left to go it gets brave, strikes the thing that frightens it, and finds out. */
    @GameTest(template = "rewind_empty", batch = "mirage.corner", timeoutTicks = 200)
    public static void corneredItStrikesAndFindsOut(GameTestHelper h) {
        NewHero hero = hero(h, 5);
        Pillager foe = plain(hero, 0, 7);
        for (int x = 4; x <= 6; x++) for (int y = 2; y < 5; y++) for (int z = 8; z <= 10; z++) if (x != 5 || z == 10) h.setBlock(x, y, z, Blocks.STONE);
        hero.check(() -> { foe.setPos(hero.at(5, 2, 9)); wolf(hero, hero.at(5, 2, 7.6), 1.2); });
        boolean[] found = {false};
        for (int t = 10; t < 150; t += 5) hero.after(t, () -> found[0] |= Lies.of(hero.p).isEmpty());
        hero.finish(150, () -> { hero.ok(found[0], "It put its hand through it"); hero.ok(!Belief.open(foe, CryWolf.wolf(hero.p, foe.position())) || hurt(foe) == 0, "and won't fall for that one again soon"); });
    }

    /** Found out: the shimmer is eight seconds coming home, they stumble, the next blow is a critical one, and wolves are no good on them for a while. */
    @GameTest(template = "rewind_empty", batch = "mirage.found", timeoutTicks = 260)
    public static void foundOutItCostsYouAndTheyStumble(GameTestHelper h) {
        NewHero hero = hero(h, 5);
        Pillager foe = hero.foe(0, 3, true), other = hero.foe(3, 3, true);
        hero.check(() -> {
            Lie l = wolf(hero, foe.position(), 2);
            l.hand(foe);
            hero.ok(l.ended() && Lies.of(hero.p).isEmpty() && short_(hero) == 1, "It falls to pieces, and that shimmer is gone for now");
            hero.ok(Captives.is(foe, Captives.How.HELD) && Balance.by(foe) == hero.p, "Off balance");
            hero.ok(!Belief.open(foe, CryWolf.wolf(hero.p, foe.position())), "Fool me once");
            strikes(hero, foe, 6); strikes(hero, other, 6);
            hero.ok(Math.abs(hurt(foe) - hurt(other) * 1.5F) < .1F, "Half as hard again: " + hurt(foe) + " against " + hurt(other));
            float once = hurt(foe);
            strikes(hero, foe, 6);
            hero.ok(Math.abs(hurt(foe) - once - hurt(other)) < .1F, "and only the once");
        });
        hero.after(LOST - 6, () -> hero.ok(short_(hero) == 1, "Not home yet"));
        hero.finish(LOST + 6, () -> hero.ok(short_(hero) == 0, "Home: " + short_(hero)));
    }

    /** An arrow goes straight through one, and takes a step of belief with it. */
    @GameTest(template = "rewind_empty", batch = "mirage.arrow", timeoutTicks = 60)
    public static void anArrowGoesThroughItAndShakesIt(GameTestHelper h) {
        NewHero hero = hero(h, 5);
        Pillager foe = hero.foe(0, 8, true);
        Arrow[] shot = new Arrow[1];
        hero.check(() -> wolf(hero, hero.at(5, 2, 6), 2.5));
        hero.after(FORMS + 2, () -> shot[0] = hero.arrow(foe, new Vec3(0, .6, 6), new Vec3(0, 0, -.9)));
        hero.finish(FORMS + 7, () -> {
            Lie l = only(hero, Shape.WOLF);
            hero.ok(l.belief < 2.1 && l.belief > 1.2, "One step less: " + l.belief);
            hero.ok(shot[0].isAlive() && shot[0].getZ() < l.at.z, "and the arrow flew on");
        });
    }

    // ---- Coming true

    /** The shadow first, and the blow eight ticks later: as hard as it was believed. The shimmer is home at once, and then it's gone. */
    @GameTest(template = "rewind_empty", batch = "mirage.true", timeoutTicks = 100)
    public static void clappedItIsRealForOneBlow(GameTestHelper h) {
        NewHero hero = hero(h, 5);
        Pillager foe = hero.foe(0, 6, true);
        hero.check(() -> { wolf(hero, hero.at(5, 2, 6), 2); hero.look(hero.at(5, 2.6, 6)); tap(hero, TRUE); });
        hero.after(SHADOW - 2, () -> hero.ok(only(hero, Shape.WOLF).isTrue() && hurt(foe) == 0, "Its shadow has landed, and nothing else: " + hurt(foe)));
        hero.after(SHADOW + 3, () -> {
            double worth = Shape.WOLF.blow * 2 * grown(hero);
            hero.ok(Math.abs(hurt(foe) - worth) < .6, "Two steps' worth, once: " + hurt(foe) + " of " + worth);
            hero.ok(Captives.is(foe, Captives.How.ROOTED) && short_(hero) == 0, "Teeth in, and its shimmer is home already");
        });
        hero.finish(SHADOW + 30, () -> { hero.ok(Lies.of(hero.p).isEmpty(), "One blow, and gone"); hero.ok(hurt(foe) < Shape.WOLF.blow * 2 * grown(hero) + .6, "and no second bite: " + hurt(foe)); });
    }

    /** Kept true it strikes again, softer; nobody believing it, it can't be clapped at all. */
    @GameTest(template = "rewind_empty", batch = "mirage.holds", timeoutTicks = 120)
    public static void heldItStaysTrueAndUnbelievedItNeverIs(GameTestHelper h) {
        NewHero hero = hero(h, 8);
        Pillager foe = hero.foe(0, 6, true);
        hero.check(() -> {
            Lie l = wolf(hero, hero.at(5, 2, 6), 0);
            hero.look(hero.at(5, 2.6, 6));
            double before = com.jayptucker.heroesevolved.energy.PlayerEnergyService.getStamina(hero.p);
            hero.ok(hero.press(TRUE) != AbilityUseResult.SUCCESS && !l.isTrue(), "Nobody believes it"); hero.release(TRUE);
            hero.ok(com.jayptucker.heroesevolved.energy.PlayerEnergyService.getStamina(hero.p) == before, "and nothing is spent");
            l.belief = 1; hold(hero, TRUE);
        });
        hero.after(SHADOW + AGAIN + 4, () -> {
            double one = Shape.WOLF.blow * grown(hero);
            hero.ok(only(hero, Shape.WOLF).blows == 2 && hurt(foe) > one * 1.2 && hurt(foe) < one * 1.5, "Twice, the second a third as hard: " + hurt(foe));
            hero.release(TRUE);
        });
        hero.finish(80, () -> hero.ok(Lies.of(hero.p).isEmpty(), "Let go, it is over"));
    }

    /** Clapped while it runs past, straight up from the air, and taken back unseen: the next one starts where that one was. */
    @GameTest(template = "rewind_empty", batch = "mirage.claps", timeoutTicks = 120)
    public static void theOtherWaysToClap(GameTestHelper h) {
        NewHero hero = hero(h, 5);
        Pillager foe = hero.foe(0, 6, true);
        hero.check(() -> {
            wolf(hero, hero.at(5, 2, 6), 2); hero.look(hero.at(5, 2.6, 6)); sneaks(hero, TRUE);
            hero.ok(Lies.of(hero.p).isEmpty() && short_(hero) == 0, "Taken back: the shimmer is home at once");
            hero.look(hero.at(5, 2, 6)); tap(hero, WOLF);
            hero.ok(only(hero, Shape.WOLF).belief >= 1.9, "and the next one starts out half believed: " + only(hero, Shape.WOLF).belief);
            hero.ready(); hero.lift(1.6); hero.look(hero.at(5, 2.6, 6)); tap(hero, TRUE);
        });
        double[] up = {0};
        for (int t = SHADOW; t < SHADOW + 6; t++) hero.after(t, () -> up[0] = Math.max(up[0], foe.getDeltaMovement().y));
        hero.after(4, () -> { hero.p.setPos(hero.at(5, 2, 2)); hero.p.setOnGround(true); });
        hero.finish(SHADOW + 8, () -> hero.ok(hurt(foe) > 0 && up[0] > .3, "It comes up from under them: " + up[0]));
    }

    /** Right after a dodge: they have just punched an anvil. */
    @GameTest(template = "rewind_empty", batch = "mirage.anvil", timeoutTicks = 60)
    public static void theyHavePunchedAnAnvil(GameTestHelper h) {
        NewHero hero = hero(h, 5);
        Pillager foe = hero.foe(0, 2, true);
        hero.check(() -> { Press.dodge(hero.p, foe); hero.look(Casts.centre(foe)); tap(hero, TRUE); hero.ok(Balance.armless(foe) && Captives.bound(foe), "Its hand, for one"); });
        hero.finish(SHADOW + 5, () -> hero.ok(hurt(foe) > 8, "Two steps of anvil: " + hurt(foe)));
    }

    // ---- Cry Wolf's others

    /** Driven like a sheepdog it goes where they look; a snake round the arm stops the swing; something with wings puts them on their faces. */
    @GameTest(template = "rewind_empty", batch = "mirage.wolves", timeoutTicks = 200)
    public static void whatElseComesWhenTheyCryWolf(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        Pillager foe = hero.foe(3, 7, true);
        openSky(h);
        hero.check(() -> { hero.look(hero.at(2.5, 2, 5)); hold(hero, WOLF); });
        hero.after(12, () -> hero.look(hero.at(5, 2, 9)));
        hero.after(40, () -> {
            Lie l = only(hero, Shape.WOLF);
            hero.ok(flat(l.at, hero.at(5, 2, 9)) < 1.4, "Driven to where they look: " + l.at.subtract(hero.at(0, 0, 0)));
            hero.release(WOLF); l.end(LiePayload.FADED);
            hero.ready(); foe.setPos(hero.at(5, 2, 4)); Press.dodge(hero.p, foe); tap(hero, WOLF);
            hero.ok(only(hero, Shape.SNAKE).on == foe && Balance.armless(foe) && struck(hero, foe, 6) == 0, "A snake: it can't swing");
            only(hero, Shape.SNAKE).end(LiePayload.FADED);
        });
        hero.after(96, () -> { hero.ready(); foe.setPos(hero.at(5, 2, 8)); hero.lift(1.6); hero.look(Casts.centre(foe)); tap(hero, WOLF); hero.p.setPos(hero.at(5, 2, 2)); });
        hero.finish(96 + SWOOP / 2 + 3, () -> hero.ok(Captives.is(foe, Captives.How.HELD) && hurt(foe) == 0, "Down flat, and not a scratch: " + only(hero, Shape.WINGS).belief + ", " + hurt(foe) + ", " + Captives.of(foe) + ", " + foe.position().distanceTo(only(hero, Shape.WINGS).at)));
    }

    /** The herd runs with whoever tells it, and over whoever is in front once it's true. */
    @GameTest(template = "rewind_empty", batch = "mirage.herd", timeoutTicks = 80)
    public static void theHerdRunsWithThem(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        Pillager foe = hero.foe(0, 6, true);
        hero.check(() -> { hero.p.setSprinting(true); tap(hero, WOLF); });
        hero.after(14, () -> {
            Lie l = only(hero, Shape.CATTLE);
            hero.ok(l.steps() >= 1, "Nobody stops to think: " + l.belief);
            hero.p.setSprinting(false); hero.ready(); hero.look(l.heart()); tap(hero, TRUE);
        });
        hero.finish(14 + SHADOW + 6, () -> hero.ok(hurt(foe) > 3, "Over them: " + hurt(foe)));
    }

    // ---- False Front

    /** No block changes. Whoever believes it walks round it and can't see past; its owner's side sees and walks through. */
    @GameTest(template = "rewind_empty", batch = "mirage.front", timeoutTicks = 120)
    public static void theyGoRoundAFrontAndCannotSeePastIt(GameTestHelper h) {
        NewHero hero = hero(h, 6);
        Pillager foe = hero.foe(0, 8, true);
        hero.check(() -> { hero.look(hero.at(5, 2, 7)); tap(hero, FRONT); });
        hero.finish(FORMS + STEP + 8, () -> {
            Lie l = only(hero, Shape.WALL);
            BlockPos in = BlockPos.containing(l.at.add(0, .5, 0));
            hero.ok(h.getLevel().getBlockState(in).isAir(), "Nothing is there: " + h.getLevel().getBlockState(in));
            hero.ok(Lies.hides(foe, hero.p) && !foe.getSensing().hasLineOfSight(hero.p), "It can't see past it");
            hero.ok(Lies.blocks(foe, in.getX(), in.getY(), in.getZ()), "nor walk through it");
            hero.ok(hero.p.hasLineOfSight(foe), "Its owner can");
            Balance.fooled(hero.p, foe, l);
            hero.ok(!Lies.blocks(foe, in.getX(), in.getY(), in.getZ()), "One that has found it out isn't held up by it");
        });
    }

    /** Come true, a wall goes over on whichever side there are more of them. */
    @GameTest(template = "rewind_empty", batch = "mirage.falls", timeoutTicks = 80)
    public static void aWallGoesOverOnThem(GameTestHelper h) {
        NewHero hero = hero(h, 6);
        Pillager foe = hero.foe(0, 5.6, true), behind = hero.foe(0, 1.2, true);
        behind.setPos(hero.at(10.4, 2, 2));
        hero.check(() -> { hero.look(hero.at(5, 2, 6)); tap(hero, FRONT); only(hero, Shape.WALL).belief = 2; hero.look(only(hero, Shape.WALL).heart()); hero.ready(); tap(hero, TRUE); });
        hero.finish(SHADOW + 5, () -> { hero.ok(hurt(foe) > Shape.WALL.blow * 1.8 && Captives.bound(foe), "Under it: " + hurt(foe)); hero.ok(hurt(behind) == 0, "and nobody else"); });
    }

    /** Kept down, the wall folds up and a house closes round them instead: whoever was hunting has lost them. */
    @GameTest(template = "rewind_empty", batch = "mirage.house", timeoutTicks = 120)
    public static void nobodysHome(GameTestHelper h) {
        NewHero hero = hero(h, 6);
        Pillager foe = plain(hero, 0, 8);
        hero.check(() -> { foe.setTarget(hero.p); hero.look(hero.at(5, 2, 7)); hold(hero, FRONT); });
        hero.after(Press.HOLD + STEP + 12, () -> {
            Lie l = only(hero, Shape.HOUSE);
            hero.ok(Lies.house(hero.p) == l && MirageService.flagged(hero.p, MirageService.HOUSED), "They are in it");
            hero.ok(Belief.believes(foe, l) && foe.getTarget() == null, "and the one who was after them isn't: " + l.belief);
            hero.release(FRONT);
        });
        hero.finish(Press.HOLD + STEP + 16, () -> hero.ok(Lies.of(hero.p).isEmpty(), "Let go, there was never a house"));
    }

    /** At a real wall, at a run: a doorway, and the one behind them runs into the wall it is painted on. */
    @GameTest(template = "rewind_empty", batch = "mirage.door", timeoutTicks = 140)
    public static void theyRunIntoAPaintedDoor(GameTestHelper h) {
        NewHero hero = hero(h, 6);
        BlockPos foot = wall(hero, 6);
        Pillager foe = plain(hero, 0, 1);
        hero.check(() -> { foe.setPos(hero.at(5, 2, 1)); foe.setTarget(hero.p); hero.p.setSprinting(true); hero.look(hero.at(5, 3.6, 8)); tap(hero, FRONT); });
        hero.after(3, () -> { hero.ok(!h.getLevel().getBlockState(foot).isAir(), "The wall is as it was"); hero.ok(only(hero, Shape.DOOR).steps() == 1, "and there is a door in it"); });
        hero.finish(90, () -> hero.ok(hurt(foe) > 2, "It ran straight at it: " + hurt(foe) + " at " + foe.position().subtract(hero.at(0, 0, 0))));
    }

    /** A pit they won't cross; clapped, they are in it, and it never takes the last of anyone. */
    @GameTest(template = "rewind_empty", batch = "mirage.pit", timeoutTicks = 120)
    public static void aPitThatIsOnlyLight(GameTestHelper h) {
        NewHero hero = hero(h, 6);
        Pillager foe = hero.foe(0, 5, true), weak = hero.foe(1, 5, true);
        weak.setHealth(3);
        hero.check(() -> { hero.look(hero.at(5, 2, 7)); sneaks(hero, FRONT); Lie l = only(hero, Shape.PIT); l.belief = 3; hero.look(l.heart()); hero.ready(); tap(hero, TRUE); });
        hero.finish(SHADOW + 6, () -> {
            hero.ok(hurt(foe) > 6 && Captives.is(foe, Captives.How.HELD), "Down it: " + hurt(foe));
            hero.ok(weak.isAlive() && weak.getHealth() <= 1.5F, "Never the last of them: " + weak.getHealth());
            hero.ok(!h.getLevel().getBlockState(BlockPos.containing(foe.position().add(0, -.5, 0))).isAir(), "and the ground was there all along");
        });
    }

    // ---- Turncoat

    /** One arm, seen swinging: its friend turns on it, and clapped true the blow is as hard as that one really hits. */
    @GameTest(template = "rewind_empty", batch = "mirage.turncoat", timeoutTicks = 120)
    public static void theyTurnOnEachOther(GameTestHelper h) {
        NewHero hero = hero(h, 8);
        Pillager one = plain(hero, 0, 6), two = plain(hero, 2.4, 6);
        one.setNoAi(true); two.setNoAi(true);
        hero.check(() -> { hero.look(Casts.centre(one)); tap(hero, COAT); Lie l = only(hero, Shape.BLAME); hero.ok(l.on == one && l.to == two, "It was that one"); });
        hero.after(STEP + 8, () -> {
            hero.ok(Quarrel.foe(two) == one && two.getTarget() == one, "Its friend saw: " + Quarrel.foe(two) + ", " + only(hero, Shape.BLAME).belief);
            hero.look(Casts.centre(one)); hero.ready(); tap(hero, TRUE);
        });
        hero.finish(STEP + 8 + SHADOW + 4, () -> hero.ok(hurt(two) > 3 && hurt(one) == 0, "And it was real: " + hurt(two)));
    }

    /** Run between two of them and each is sure it was the other; with nobody beside it there is nobody to blame. */
    @GameTest(template = "rewind_empty", batch = "mirage.both", timeoutTicks = 100)
    public static void eachIsSureItWasTheOther(GameTestHelper h) {
        NewHero hero = hero(h, 8);
        Pillager one = plain(hero, -1.2, 4), two = plain(hero, 1.2, 4);
        one.setNoAi(true); two.setNoAi(true);
        hero.check(() -> { hero.p.setSprinting(true); tap(hero, COAT); hero.p.setSprinting(false); });
        hero.finish(24, () -> {
            hero.ok(Quarrel.foe(one) == two && Quarrel.foe(two) == one, "Each other: " + Quarrel.foe(one) + ", " + Quarrel.foe(two));
            for (Lie l : Lies.of(hero.p)) l.end(LiePayload.FADED);
            two.discard(); hero.ready(); hero.look(Casts.centre(one));
            hero.ok(hero.press(COAT) != AbilityUseResult.SUCCESS, "Alone, there is nobody to blame"); hero.release(COAT);
        });
    }

    // ---- Tall Tale

    /** As tall as they believe it, and it stamps where its boot's shadow lies. */
    @GameTest(template = "rewind_empty", batch = "mirage.giant", timeoutTicks = 100)
    public static void theGiantStampsWhereItsBootIs(GameTestHelper h) {
        NewHero hero = hero(h, 11);
        Pillager foe = hero.foe(0, 7, true), clear = hero.foe(-4, 7, true);
        hero.check(() -> {
            hero.look(hero.at(5, 2, 5)); tap(hero, TALE);
            Lie l = only(hero, Shape.GIANT);
            double small = l.high();
            l.belief = 3;
            hero.ok(l.high() > small * 3, "It grows as it is believed: " + small + " to " + l.high());
            foe.setPos(stamp(l.at, l.yaw, l.state)); foe.setPos(foe.getX(), hero.p.getY(), foe.getZ());
            clear.setPos(foe.position().add(foe.getX() > 6 ? -5.6 : 5.6, 0, 0));
            hero.look(l.heart()); hero.ready(); tap(hero, TRUE);
        });
        hero.finish(SHADOW + 5, () -> { hero.ok(hurt(foe) > Shape.GIANT.blow * 3 * .95, "Three steps of giant: " + hurt(foe)); hero.ok(hurt(clear) == 0, "and beside it, only wind: " + hurt(clear)); });
    }

    /** Short Story: all of it at once, one stamp, the end. */
    @GameTest(template = "rewind_empty", batch = "mirage.short", timeoutTicks = 80)
    public static void aShortStoryEndsByItself(GameTestHelper h) {
        NewHero hero = hero(h, 12, "short_story");
        hero.foe(0, 7, true);
        hero.check(() -> { hero.look(hero.at(5, 2, 6)); tap(hero, TALE); hero.ok(only(hero, Shape.GIANT).steps() == 2, "Two steps, straight away"); });
        hero.after(17, () -> hero.ok(only(hero, Shape.GIANT).isTrue(), "It has got to the end by itself"));
        hero.finish(60, () -> hero.ok(Lies.of(hero.p).isEmpty() && short_(hero) == 0, "and that is that"));
    }

    // ---- The heat, and Only Light

    /** Both keys, with everything out and believed: a lie is true as soon as it's told. Then they are Only Light, until a friend touches them. */
    @GameTest(template = "rewind_empty", batch = "mirage.heat", timeoutTicks = 200)
    public static void theHeatAndWhatItCosts(GameTestHelper h) {
        NewHero hero = hero(h, 20, true), friend = new NewHero(h, NewPowers.AURORA, 5, true);
        Pillager foe = hero.foe(0, 7, true);
        friend.p.setPos(hero.at(1, 2, 9));
        hero.check(() -> {
            hero.ally(friend);
            // Every one of them out, and believed.
            for (int i = 0; i < SHIMMERS.capacity(hero.p); i++) wolf(hero, hero.at(2 + i, 2, 5), 1);
            SHIMMERS.refresh(hero.p);
            hero.look(hero.at(5, 2, 6));
            hero.ok(hero.press(WOLF) != AbilityUseResult.SUCCESS, "None left to tell"); hero.press(TRUE);
            hero.ok(SHIMMERS.surging(hero.p), "The heat: " + hero.told);
            hero.release(WOLF); hero.release(TRUE);
        });
        hero.after(6, () -> {
            for (Lie l : Lies.of(hero.p)) l.end(LiePayload.FADED);
            hero.ready(); hero.look(hero.at(5, 2, 6)); tap(hero, WOLF);
            hero.ok(only(hero, Shape.WOLF).isTrue() && only(hero, Shape.WOLF).steps() == STEPS, "True as soon as it's told");
        });
        hero.after(6 + SHADOW + 4, () -> {
            hero.ok(hurt(foe) > Shape.WOLF.blow * 3 * grown(hero), "And harder than it could be otherwise: " + hurt(foe));
            SHIMMERS.endSurge(hero.p);
            hero.ok(SHIMMERS.spent(hero.p) && SHIMMERS.pool(hero.p).spentUntil - com.jayptucker.heroesevolved.newpower.Reserve.now(hero.p) >= 40, "Then Only Light, two seconds at least");
            hero.ready();
            hero.ok(hero.press(WOLF) != AbilityUseResult.SUCCESS, "with no hands to show anybody anything"); hero.release(WOLF);
            friend.p.setPos(hero.p.position().add(1, 0, 0));
        });
        hero.finish(6 + SHADOW + 12, () -> { hero.ok(!SHIMMERS.spent(hero.p), "A hand on the shoulder brings them back"); friend.clean(); });
    }

    /** A foe's fist brings them back as well, and that one counts double. */
    @GameTest(template = "rewind_empty", batch = "mirage.light", timeoutTicks = 60)
    public static void aFistFindsThemToo(GameTestHelper h) {
        NewHero hero = hero(h, 20, true);
        Pillager foe = hero.foe(0, 2, true);
        hero.check(() -> {
            float plain = struck(hero, foe, 4);
            hero.p.setHealth(hero.p.getMaxHealth());
            MirageAdmin.act(hero.p, 1);
            hero.ok(SHIMMERS.spent(hero.p), "Fixture: Only Light");
            float light = struck(hero, foe, 4);
            hero.ok(Math.abs(light - plain * 2) < .1F && !SHIMMERS.spent(hero.p), "Double, and they are there again: " + light + " against " + plain);
        });
        hero.finish(2, () -> {});
    }

    // ---- Getting about

    /** Standing on nothing: the server lets them, for a stamina a second, and a friend in their footsteps too. */
    @GameTest(template = "rewind_empty", batch = "mirage.air", timeoutTicks = 80)
    public static void theGroundGoesOnUnderThem(GameTestHelper h) {
        NewHero hero = hero(h, 12, true), friend = new NewHero(h, NewPowers.AURORA, 5, true);
        double[] had = new double[1];
        hero.check(() -> { hero.ally(friend); had[0] = com.jayptucker.heroesevolved.energy.PlayerEnergyService.getStamina(hero.p); });
        for (int t = 1; t <= 30; t++) { int i = t; hero.after(t, () -> { hero.p.setPos(hero.at(5, 5, 2 + i * .12)); hero.p.setDeltaMovement(Vec3.ZERO); hero.p.setOnGround(true); }); }
        hero.finish(31, () -> {
            hero.ok(AirWalk.held(hero.p), "Nobody wonders why they are up there");
            double spent = had[0] - com.jayptucker.heroesevolved.energy.PlayerEnergyService.getStamina(hero.p);
            hero.ok(spent > .5 && spent < 3, "A stamina a second: " + spent);
            friend.p.setPos(hero.at(5, 5, 4));
            hero.ok(AirWalk.held(friend.p), "In their footsteps");
            friend.p.setPos(hero.at(9.5, 5, 4));
            hero.ok(!AirWalk.held(friend.p), "and nowhere else");
            friend.clean();
        });
    }

    /** They have been standing there all along, if nobody was looking at either place. */
    @GameTest(template = "rewind_empty", batch = "mirage.along", timeoutTicks = 60)
    public static void hereAllAlong(GameTestHelper h) {
        NewHero hero = hero(h, 20);
        Pillager foe = hero.foe(4, 4, true);
        Vec3 to = hero.at(5, 2, 9);
        hero.check(() -> {
            hero.look(to);
            foe.setYHeadRot(90 + 45); foe.setYRot(135); foe.setYBodyRot(135);
            hero.ok(!HereAllAlong.go(hero.p) && hero.p.position().distanceTo(to) > 5, "Somebody is looking: " + hero.told);
            foe.setYHeadRot(-90); foe.setYRot(-90); foe.setYBodyRot(-90);
            hero.ok(HereAllAlong.go(hero.p) && hero.p.position().distanceTo(to) < 1.2, "Nobody is: " + hero.told + " " + hero.p.position().subtract(hero.at(0, 0, 0)));
        });
        hero.finish(2, () -> {});
    }

    // ---- The tree

    /** Fooled once, they won't strike at a real thing; fooled three times, they give up. Red-Handed brings the shimmer home. */
    @GameTest(template = "rewind_empty", batch = "mirage.doubt", timeoutTicks = 200)
    public static void doubtIsAWeaponToo(GameTestHelper h) {
        NewHero hero = hero(h, 22, true, "once_bitten", "red_handed", "three_times_fooled");
        Pillager foe = hero.foe(0, 2.4, true);
        hero.check(() -> {
            wolf(hero, foe.position(), 1).hand(foe);
            hero.ok(struck(hero, foe, 5) == 0, "It takes them for one too");
            hero.ok(short_(hero) == 1, "Fixture: a shimmer away");
            strikes(hero, foe, 4);
            hero.ok(short_(hero) == 0, "Struck while it stumbles: home again");
            for (int i = 0; i < 2; i++) wolf(hero, foe.position(), 1).hand(foe);
            hero.ok(MirageNodes.gaveUp(foe), "Three times: it gives up");
        });
        hero.after(50, () -> hero.ok(MirageNodes.gaveUp(foe) && Captives.is(foe, Captives.How.HELD), "and stands there"));
        hero.finish(MirageNodes.GIVES_UP + 8, () -> hero.ok(!MirageNodes.gaveUp(foe), "for four seconds"));
    }

    /** Straight Face: the blow goes through and so do they. Further Than You Look: from arm's length it falls short. */
    @GameTest(template = "rewind_empty", batch = "mirage.face", timeoutTicks = 100)
    public static void blowsThatFindNobodyThere(GameTestHelper h) {
        NewHero hero = hero(h, 22, true, "straight_face", "further_than_you_look");
        Pillager foe = plain(hero, 0, 1.7), first = hero.foe(1, 1.7, true);
        hero.check(() -> {
            hold(hero, "mirage_straight_face");
            hero.ok(struck(hero, first, 8) == 0 && Balance.by(first) == hero.p, "Straight through");
            hero.ok(struck(hero, foe, 8) > 0, "The next one doesn't");
            hero.release("mirage_straight_face"); hero.ready(); hero.p.setHealth(hero.p.getMaxHealth());
            tap(hero, "mirage_further_than_you_look");
            foe.setPos(hero.p.position().add(0, 0, .7));
            hero.ok(struck(hero, foe, 8) > 0, "Nose to nose there is no such thing");
            foe.setPos(hero.p.position().add(0, 0, 2));
            hero.ok(struck(hero, foe, 8) == 0, "A step further off, it falls short");
        });
        hero.finish(3, () -> hero.p.setHealth(hero.p.getMaxHealth()));
    }

    /** Big Bad Wolf takes three hands; Wolf Pack is three; Go On, Touch It bites the hand. */
    @GameTest(template = "rewind_empty", batch = "mirage.beasts", timeoutTicks = 80)
    public static void biggerWolvesAndMoreOfThem(GameTestHelper h) {
        NewHero big = hero(h, 22, "big_bad_wolf", "go_on_touch_it"), pack = hero(h, 22, "wolf_pack");
        pack.p.setPos(pack.at(9, 2, 2));
        Pillager foe = big.foe(-2, 7, true), other = big.foe(4, 7, true);
        big.check(() -> {
            Lie l = wolf(big, big.at(3, 2, 7), 2);
            l.hand(foe); l.hand(foe); big.ok(!l.ended(), "Not on the first, or the second");
            l.hand(foe); big.ok(l.ended(), "On the third");
            big.ok(wolf(pack, pack.at(9, 2, 7), 1).body().size() == 3, "Three of them");
            tap(big, "mirage_go_on_touch_it");
            Lie dare = wolf(big, big.at(9, 2, 8), 1);
            dare.hand(other);
            big.ok(dare.isTrue() && !dare.ended() && dare.steps() == 2, "Go on, then");
        });
        big.finish(SHADOW + 5, () -> { pack.clean(); big.ok(hurt(other) > 4, "It was real: " + hurt(other)); });
    }

    /** First Impression, Word Gets Round, and Everybody Knows: five of them sure of it, and it simply is. */
    @GameTest(template = "rewind_empty", batch = "mirage.crowds", timeoutTicks = 120)
    public static void everybodyKnows(GameTestHelper h) {
        NewHero hero = hero(h, 30, "first_impression", "word_gets_round", "everybody_knows");
        List<Pillager> foes = new ArrayList<>();
        for (int x = -2; x <= 1; x++) foes.add(hero.foe(x, 7, true));
        // The fifth is behind a wall.
        Pillager hidden = hero.foe(4, 7, true);
        for (int y = 2; y < 5; y++) for (int z = 6; z <= 11; z++) h.setBlock(8, y, z, Blocks.STONE);
        for (int y = 2; y < 5; y++) for (int x = 8; x < 12; x++) h.setBlock(x, y, 7, Blocks.STONE);
        hero.check(() -> { Lie l = wolf(hero, hero.at(4.5, 2, 5), 0); hero.ok(l.belief >= 1.5, "The first they ever see: " + l.belief); });
        hero.finish(30, () -> { hero.ok(only(hero, Shape.WOLF).isTrue() && hurt(foes.get(1)) + hurt(foes.get(2)) > 5, "Nobody clapped: " + only(hero, Shape.WOLF).watchers.size() + " know; " + hurt(foes.get(1)) + ", " + hurt(foes.get(2)) + "; the hidden one " + only(hero, Shape.WOLF).watchers.contains(hidden)); });
    }

    /** All at Once claps them all; Stays True leaves one standing for ten seconds. */
    @GameTest(template = "rewind_empty", batch = "mirage.clapped", timeoutTicks = 300)
    public static void theClapsTwoEvolutions(GameTestHelper h) {
        NewHero hero = hero(h, 26, "all_at_once");
        Pillager a = hero.foe(-3, 7, true), b = hero.foe(4, 7, true);
        hero.check(() -> { wolf(hero, hero.at(2, 2, 7), 1); wolf(hero, hero.at(9, 2, 7), 1); hero.look(hero.at(2, 2.6, 7)); tap(hero, TRUE); });
        hero.after(SHADOW + 4, () -> hero.ok(hurt(a) > 3 && hurt(b) > 3, "Both: " + hurt(a) + ", " + hurt(b)));
        hero.finish(SHADOW + 5, () -> {});
    }
    @GameTest(template = "rewind_empty", batch = "mirage.stays", timeoutTicks = 300)
    public static void oneStaysTrue(GameTestHelper h) {
        NewHero hero = hero(h, 26, "stays_true");
        Pillager foe = hero.foe(0, 7, true);
        hero.check(() -> { wolf(hero, hero.at(5, 2, 7), 1); hero.look(hero.at(5, 2.6, 7)); tap(hero, TRUE); });
        hero.after(100, () -> hero.ok(only(hero, Shape.WOLF).isTrue() && only(hero, Shape.WOLF).blows >= 6, "It is a wolf now: " + only(hero, Shape.WOLF).blows + " bites"));
        hero.finish(STAYS_TRUE + 12, () -> hero.ok(Lies.of(hero.p).isEmpty() && foe.isAlive(), "For ten seconds"));
    }

    /** Good News: a lie that lands mends friends near it. Good Dog: one of theirs finds them when they are Only Light. */
    @GameTest(template = "rewind_empty", batch = "mirage.good", timeoutTicks = 160)
    public static void goodNewsAndAGoodDog(GameTestHelper h) {
        NewHero hero = hero(h, 30, true, "good_news", "good_dog");
        Pillager foe = hero.foe(0, 5, true);
        hero.check(() -> { hero.p.setHealth(10); wolf(hero, hero.at(5, 2, 5), 2); hero.look(hero.at(5, 2.6, 5)); tap(hero, TRUE); });
        hero.after(SHADOW + 4, () -> {
            hero.ok(hurt(foe) > 0 && hero.p.getHealth() > 11, "Mended by it: " + hero.p.getHealth());
            foe.discard(); for (Lie l : Lies.of(hero.p)) l.end(LiePayload.FADED);
            SHIMMERS.surge(hero.p, true); SHIMMERS.pool(hero.p).surgeAt -= HEAT + 150; SHIMMERS.endSurge(hero.p);
            hero.ok(SHIMMERS.spent(hero.p), "Fixture: Only Light, for a long time");
        });
        hero.finish(SHADOW + 74, () -> hero.ok(!SHIMMERS.spent(hero.p), "A wet nose in the hand: " + Lies.of(hero.p).size()));
    }

    /** Haystack: a fall that would have killed them lands in hay, once. */
    @GameTest(template = "rewind_empty", batch = "mirage.hay", timeoutTicks = 60)
    public static void thereIsAHaystack(GameTestHelper h) {
        NewHero hero = hero(h, 5, true, "haystack");
        hero.check(() -> {
            hero.p.setHealth(8);
            hero.p.causeFallDamage(30, 1, hero.p.damageSources().fall());
            hero.ok(hero.p.getHealth() == 8, "Hay: " + hero.p.getHealth());
            hero.p.setHealth(hero.p.getMaxHealth()); hero.p.invulnerableTime = 0;
            hero.p.causeFallDamage(9, 1, hero.p.damageSources().fall());
            hero.ok(hero.p.getHealth() < hero.p.getMaxHealth(), "A small fall is only a fall: " + hero.p.getHealth());
        });
        hero.finish(2, () -> {});
    }

    /** The Floor Is Lava: whoever still stands in it when it's clapped burns; whoever got up on something doesn't. */
    @GameTest(template = "rewind_empty", batch = "mirage.lava", timeoutTicks = 100)
    public static void theFloorIsLava(GameTestHelper h) {
        NewHero hero = hero(h, 14, "the_floor_is_lava");
        Pillager in = hero.foe(-2, 6, true), out = hero.foe(3, 6, true);
        BlockPos post = BlockPos.containing(out.position().add(0, .1, 0));
        h.getLevel().setBlockAndUpdate(post, Blocks.STONE.defaultBlockState());
        out.setPos(out.position().add(0, 1, 0)); out.setOnGround(true);
        hero.check(() -> tap(hero, "mirage_the_floor_is_lava"));
        hero.after(30, () -> { hero.ready(); in.setOnGround(true); out.setOnGround(true); hero.press("mirage_the_floor_is_lava"); hero.release("mirage_the_floor_is_lava"); });
        hero.finish(30 + SHADOW + 5, () -> {
            hero.ok(hurt(in) > 5 && in.isOnFire(), "In it: " + hurt(in));
            hero.ok(hurt(out) == 0 && !out.isOnFire(), "Out of it: " + hurt(out));
            hero.ok(hero.p.getHealth() == hero.p.getMaxHealth() && !hero.p.isOnFire(), "and never whoever said so");
            h.getLevel().setBlockAndUpdate(post, Blocks.AIR.defaultBlockState());
        });
    }

    /** Fata Morgana: it hangs there until they press it down, and it comes down on whoever is under it. */
    @GameTest(template = "rewind_empty", batch = "mirage.town", timeoutTicks = 200)
    public static void aTownComesDownOnThem(GameTestHelper h) {
        NewHero hero = hero(h, 26, "fata_morgana");
        Pillager foe = hero.foe(0, 8, true);
        BlockPos high = foe.blockPosition();
        // Another test's blocks, or the lid, over the plot: a town needs a sky to hang in.
        for (BlockPos at : BlockPos.betweenClosed(high.offset(-2, 1, -2), high.offset(2, 60, 2))) if (!h.getLevel().getBlockState(at).isAir()) h.getLevel().setBlock(at.immutable(), Blocks.AIR.defaultBlockState(), 18);
        hero.check(() -> { hero.look(Casts.centre(foe)); tap(hero, "mirage_fata_morgana"); });
        hero.after(40, () -> { hero.ok(hurt(foe) == 0, "It only hangs there"); hero.ready(); hero.press("mirage_fata_morgana"); hero.release("mirage_fata_morgana"); });
        hero.finish(40 + TOWN_SHADOW + 5, () -> hero.ok(hurt(foe) > 8 && Captives.bound(foe), "All of it: " + hurt(foe)));
    }

    /** Spitting Image and Vacant Lot: not one block changes, and only strangers are told there's nothing there. */
    @GameTest(template = "rewind_empty", batch = "mirage.lots", timeoutTicks = 100)
    public static void aBuildingThatIsNotThereAndOneThatIs(GameTestHelper h) {
        NewHero hero = hero(h, 22, true, "spitting_image", "vacant_lot"), other = new NewHero(h, NewPowers.SHADE, 5, true);
        BlockPos foot = wall(hero, 3);
        other.p.setPos(hero.at(1, 2, 1));
        hero.check(() -> {
            hero.pvp();
            hero.look(Vec3.atCenterOf(foot.above())); tap(hero, "mirage_vacant_lot");
            hero.ok(Buildings.lots() == 1 && h.getLevel().getBlockState(foot).is(Blocks.OAK_PLANKS), "Hidden, and still there");
            other.p.setPos(Vec3.atBottomCenterOf(foot).add(0, 0, -1));
        });
        hero.after(8, () -> {
            hero.ok(Buildings.lots() == 0, "Near enough to touch it, it's back");
            other.p.setPos(hero.at(1, 2, 1)); hero.ready();
            hero.look(Vec3.atCenterOf(foot.above())); hero.press("mirage_spitting_image"); hero.release("mirage_spitting_image");
            hero.ok(Buildings.carrying(hero.p), "A picture of it: " + hero.told);
        });
        hero.after(12, () -> { hero.ready(); hero.look(hero.at(1.5, 2, 6)); tap(hero, "mirage_spitting_image"); });
        hero.finish(20, () -> {
            Lie l = only(hero, Shape.IMAGE);
            hero.ok(h.getLevel().getBlockState(BlockPos.containing(l.at.add(0, .5, 0))).isAir(), "Standing where there is nothing at all");
            other.clean();
        });
    }

    // ---- Supers

    /** Safe as Houses: nothing of a foe's gets in, and it is a wall to nobody inside. */
    @GameTest(template = "rewind_empty", batch = "mirage.safe", timeoutTicks = 100)
    public static void safeAsHouses(GameTestHelper h) {
        NewHero hero = hero(h, 30, true);
        hero.p.setPos(hero.at(5, 2, 5));
        Pillager foe = hero.foe(0, 5.6, true);
        hero.check(() -> hero.ok(com.jayptucker.heroesevolved.combat.Ultimates.cast(new com.jayptucker.heroesevolved.ability.AbilityUseContext(hero.p, NewPowers.MIRAGE, 5, false), "mirage_safe_as_houses"), "It starts"));
        hero.finish(HOUSE_AT + 10, () -> {
            hero.ok(struck(hero, foe, 9) == 0, "It hits the house");
            strikes(hero, foe, 5);
            hero.ok(hurt(foe) > 3, "and they hit back: " + hurt(foe));
        });
    }

    /** You're Fine: not a scratch, for ten seconds. Then half of it turns out to be true, and that never kills. */
    @GameTest(template = "rewind_empty", batch = "mirage.fine", timeoutTicks = 300)
    public static void youreFine(GameTestHelper h) {
        NewHero hero = hero(h, 30, true);
        Pillager foe = hero.foe(0, 2, true);
        hero.check(() -> { hero.p.setHealth(hero.p.getMaxHealth()); hero.ok(com.jayptucker.heroesevolved.combat.Ultimates.cast(new com.jayptucker.heroesevolved.ability.AbilityUseContext(hero.p, NewPowers.MIRAGE, 5, false), "mirage_youre_fine"), "It starts"); });
        hero.after(20, () -> { hero.ok(struck(hero, foe, 8) == 0, "Fine"); for (int i = 0; i < 6; i++) hero.ok(struck(hero, foe, 30) == 0, "Fine"); });
        hero.finish(FINE_ENDS + 6, () -> hero.ok(hero.p.isAlive() && hero.p.getHealth() >= 1 && hero.p.getHealth() <= 2, "It was worse than it looked, and they live: " + hero.p.getHealth()));
    }

    // ---- What nobody tells you

    /** Under a sign, a dog; in a painting, nobody at all; a cock crow in the middle of the night; and two who tell the same story. */
    @GameTest(template = "rewind_empty", batch = "mirage.finds", timeoutTicks = 160)
    public static void theHiddenTechniques(GameTestHelper h) {
        NewHero hero = hero(h, 12, true), other = hero(h, 12, true);
        other.p.setPos(hero.at(2, 2, 2));
        Zombie dead = EntityType.ZOMBIE.create(h.getLevel());
        dead.moveTo(hero.at(5, 2, 9)); dead.setPersistenceRequired();
        BlockPos sign = BlockPos.containing(hero.at(5, 2, 4));
        hero.check(() -> {
            hero.ally(other);
            h.getLevel().setBlockAndUpdate(sign, Blocks.OAK_SIGN.defaultBlockState());
            hero.look(Vec3.atCenterOf(sign)); tap(hero, WOLF);
            hero.ok(only(hero, Shape.DOG).life >= 1200 && short_(hero) == 0, "Beware of the dog, for nothing");
            only(hero, Shape.DOG).end(LiePayload.FADED);
            h.getLevel().setBlockAndUpdate(sign, Blocks.AIR.defaultBlockState());
            // Two liars.
            Lie l = wolf(hero, hero.at(4, 2, 8), 0);
            hero.look(l.heart()); other.look(l.heart());
            hero.p.tickCount = other.p.tickCount = 5;
        });
        hero.after(14, () -> {
            hero.p.tickCount = 5; MirageFinds.tick(hero.p);
            hero.ok(only(hero, Shape.WOLF).steps() == STEPS, "They've each been told about it: " + only(hero, Shape.WOLF).belief);
            only(hero, Shape.WOLF).end(LiePayload.FADED);
            // In the picture.
            BlockPos foot = wall(hero, 3);
            var small = h.getLevel().registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.PAINTING_VARIANT).holders().filter(v -> v.value().width() == 1 && v.value().height() == 1).findFirst().orElseThrow();
            Painting on = new Painting(h.getLevel(), foot.above().north(), Direction.NORTH, small);
            hero.ok(on.survives(), "Fixture: it hangs: " + h.getLevel().noCollision(on) + " " + on.getBoundingBox() + " " + foot);
            hero.add(on);
            hero.look(on.getBoundingBox().getCenter()); hero.ready(); tap(hero, FRONT);
            hero.ok(MirageService.flagged(hero.p, MirageService.PAINTED), "In the picture");
            Pillager foe = hero.foe(3, 6, true);
            foe.setTarget(hero.p);
            hero.ok(foe.getTarget() == null, "Nobody looks there");
        });
        hero.after(20, () -> {
            Casts.stop(hero.p, MirageFinds.Hanging.class);
            h.getLevel().setDayTime(NIGHT);
            hero.add(dead); dead.setTarget(hero.p);
            hero.p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.EGG));
            hero.look(hero.at(1, 3, 9)); hero.ready(); tap(hero, WOLF);
            hero.ok(Casts.running(hero.p, MirageFinds.Crowing.class) != null, "A cock crow");
        });
        hero.finish(34, () -> { hero.ok(dead.getTarget() == null, "It thinks it's morning"); other.clean(); });
    }

    /** They look straight up just before they land: they never believed in the fall. And at home in their own house, everything is home. */
    @GameTest(template = "rewind_empty", batch = "mirage.finds2", timeoutTicks = 200)
    public static void eyesUpAndAtHome(GameTestHelper h) {
        NewHero hero = hero(h, 12, true);
        hero.check(() -> { hero.p.setXRot(0); MirageFinds.tick(hero.p); hero.p.setXRot(-88); MirageFinds.tick(hero.p);
            hero.p.causeFallDamage(12, 1, hero.p.damageSources().fall());
            hero.ok(hero.p.getHealth() == hero.p.getMaxHealth(), "Eyes up: " + hero.p.getHealth());
            hero.p.setXRot(0);
            SHIMMERS.burn(hero.p, 2);
            hero.ok(short_(hero) == 2, "Fixture: two away");
            hero.look(hero.at(5, 2, 7)); hold(hero, FRONT);
        });
        hero.after(Press.HOLD + 6, () -> { hero.ok(Lies.house(hero.p) != null, "Fixture: indoors"); hero.p.setShiftKeyDown(true); });
        for (int t = Press.HOLD + 8; t < Press.HOLD + 8 + MirageFinds.HOME + 14; t++) hero.after(t, () -> { hero.p.setPose(net.minecraft.world.entity.Pose.CROUCHING); hero.p.tickCount = 5; MirageFinds.tick(hero.p); });
        hero.finish(Press.HOLD + MirageFinds.HOME + 24, () -> { hero.ok(short_(hero) == 1, "All home but the one the house is made of: " + short_(hero)); hero.release(FRONT); });
    }

    // ---- With the others

    /** A friend's Shade lends it a shadow; a stranger's Sun Shield drinks it; what somebody throws leaves with two false ones. */
    @GameTest(template = "rewind_empty", batch = "mirage.together", timeoutTicks = 100)
    public static void withTheOtherNewPowers(GameTestHelper h) {
        NewHero hero = hero(h, 12, true), shade = new NewHero(h, NewPowers.SHADE, 10, true);
        Pillager foe = plain(hero, 3.9, 8);
        shade.p.setPos(hero.at(2, 2, 6));
        hero.check(() -> { hero.ally(shade); wolf(hero, hero.at(4, 2, 6), 0); });
        hero.after(8, () -> hero.ok(only(hero, Shape.WOLF).is(SHADED) && com.jayptucker.heroesevolved.duplication.DupFixtures.knows(shade, NewPowers.SHADE, "borrowed_shadow"), "It has a shadow now, and they know whose"));
        hero.after(10, () -> MirageReactions.thrown(hero.p, hero.at(5, 3, 2), hero.at(5, 2, 8), 12, 1.5));
        hero.finish(18, () -> { hero.ok(Captives.is(foe, Captives.How.HELD) && hurt(foe) == 0, "It has thrown itself out of the way of nothing"); shade.clean(); });
    }

    /** One of a friend's Duplicator beside a lie is all the proof anybody needs; one across the room is none. */
    @GameTest(template = "rewind_empty", batch = "together.ask_anybody", timeoutTicks = 100)
    public static void somebodyIsLeaningOnIt(GameTestHelper h) {
        NewHero hero = hero(h, 12, true), many = new NewHero(h, NewPowers.DUPLICATION, 10, true);
        hero.p.setPos(hero.at(1, 2, 1));
        many.p.setPos(hero.at(10, 2, 1));
        hero.check(() -> {
            hero.ally(many);
            wolf(hero, hero.at(3, 2, 8), 0);
            com.jayptucker.heroesevolved.duplication.DupFixtures.posted(many, hero.at(9, 2, 8));
        });
        hero.after(12, () -> {
            hero.ok(only(hero, Shape.WOLF).steps() == 0, "Nobody has vouched for it yet: " + only(hero, Shape.WOLF).belief);
            com.jayptucker.heroesevolved.duplication.DupFixtures.posted(many, hero.at(3.9, 2, 8));
        });
        hero.finish(24, () -> {
            hero.ok(only(hero, Shape.WOLF).steps() == STEPS, "Scratched behind the ears, it's believed at once: " + only(hero, Shape.WOLF).belief);
            hero.ok(com.jayptucker.heroesevolved.duplication.DupFixtures.knows(hero, NewPowers.MIRAGE, "ask_anybody") && com.jayptucker.heroesevolved.duplication.DupFixtures.knows(many, NewPowers.DUPLICATION, "ask_anybody"), "and both are told so");
            many.clean();
        });
    }

    /** Every two of the new powers that do something together say so, in words. */
    @GameTest(template = "rewind_empty", batch = "together.words")
    public static void everyMeetingHasItsWords(GameTestHelper h) {
        for (var other : NewPowers.all()) h.assertTrue(other.equals(NewPowers.MIRAGE) != com.jayptucker.heroesevolved.newpower.Together.meet("mirage", other.getPath()), "Mirage and " + other);
        var words = net.minecraft.locale.Language.getInstance();
        for (String id : com.jayptucker.heroesevolved.newpower.Together.ALL) h.assertTrue(words.has("together.heroesevolved." + id) && words.has("together.heroesevolved." + id + ".desc"), "Words for " + id);
        h.succeed();
    }

    /** Over with them: everything they told goes when they do. */
    @GameTest(template = "rewind_empty", batch = "mirage.over")
    public static void nothingIsLeftBehind(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        hero.check(() -> { wolf(hero, hero.at(5, 2, 6), 2); wolf(hero, hero.at(2, 2, 6), 1); hero.ok(Lies.of(hero.p).size() == 2, "Fixture"); MirageService.forget(hero.p); hero.ok(Lies.of(hero.p).isEmpty() && Lies.in(h.getLevel()).stream().noneMatch(l -> l.p == hero.p), "Gone with them"); });
        hero.finish(2, () -> {});
    }
}

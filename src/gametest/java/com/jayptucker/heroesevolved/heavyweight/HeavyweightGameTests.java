package com.jayptucker.heroesevolved.heavyweight;

import com.jayptucker.heroesevolved.ability.AbilityUseResult;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Techniques;
import com.jayptucker.heroesevolved.village.PlayerBuilt;
import com.jayptucker.heroesevolved.worldwalking.Seams;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.jayptucker.heroesevolved.heavyweight.HeavyFixture.*;
import static com.jayptucker.heroesevolved.heavyweight.HeavyweightGeometry.*;
import static com.jayptucker.heroesevolved.newpower.NewHero.hurt;

/**
 * What Heavyweight does: what is lifted is weighed, slows whoever holds it and is in every blow; let go of, it takes all of
 * that with it and leaves them light. Everything it takes comes back: the ground, a chest, a player's freedom, a house.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class HeavyweightGameTests {
    private static final String HOLD = "heavyweight_take_hold", HURL = "heavyweight_hurl", DOWN = "heavyweight_come_down", BARGE = "heavyweight_barge", GOT = "heavyweight_got_it";

    private static NewHero hero(GameTestHelper h, int level, String... nodes) { return HeavyFixture.hero(h, level, false, nodes); }
    private static void tap(NewHero hero, String move) { AbilityUseResult did = hero.press(move); hero.ok(did == AbilityUseResult.SUCCESS, move + " casts: " + did + ", told " + hero.told); hero.release(move); }
    private static double walk(NewHero hero) { return hero.p.getAttributeValue(Attributes.MOVEMENT_SPEED) / hero.p.getAttributeBaseValue(Attributes.MOVEMENT_SPEED); }

    // ---- The rule

    /** A foe on the shoulder is weighed, slows its holder and is in their blows; thrown, it lands on another, and leaves them light. */
    @GameTest(template = "rewind_empty", batch = "heavyweight.rule", timeoutTicks = 160)
    public static void whatYouLiftYouWeighAndLettingGoMakesYouLight(GameTestHelper h) {
        NewHero hero = hero(h, 5);
        Pillager foe = hero.foe(0, 2, true), other = hero.foe(0, 7, true);
        double[] empty = new double[1];
        hero.after(2, () -> { empty[0] = walk(hero); hero.look(Casts.centre(foe)); tap(hero, HOLD); });
        hero.after(LIFTS - 1, () -> hero.ok(Load.empty(hero.p), "Not up yet: the hips come first"));
        hero.after(24, () -> {
            hero.ok(Load.holds(hero.p, foe) && Load.weight(hero.p) == 1 && foe.isPassenger(), "One foe is one weight, on the shoulder: " + Load.weight(hero.p));
            hero.ok(foe.getY() > hero.p.getY() + .5, "off its feet: " + (foe.getY() - hero.p.getY()));
            hero.ok(walk(hero) < empty[0] - .02, "Whoever holds it is slower: " + walk(hero) + " from " + empty[0]);
            hero.ok(Math.abs(HeavyweightService.damage(hero.p, 10) / HeavyweightService.damage(hero.p, 10, 0) - 1 - BLOW) < 1e-6, "and hits harder by one weight's worth");
            hero.look(Casts.centre(other)); hero.ready();
            tap(hero, HURL);
        });
        hero.after(24 + THROWS + 3, () -> {
            hero.ok(Load.empty(hero.p) && Load.light(hero.p), "Both hands are empty, and they are light");
            hero.ok(walk(hero) > empty[0] + .3, "half as fast again: " + walk(hero));
        });
        hero.finish(80, () -> {
            hero.ok(hurt(other) >= 5, "What was thrown landed on the other: " + hurt(other));
            hero.ok(hurt(foe) >= 4, "and felt it: " + hurt(foe));
            hero.ok(!foe.isPassenger() && Load.heldBy(foe) == null && !Captives.is(foe, Captives.How.HELD), "It has its feet back");
            hero.ok(!Load.light(hero.p) && Math.abs(walk(hero) - empty[0]) < .02, "Two seconds, and it is over");
        });
    }

    /** Two, four, six and eight weights; what is one, two, three and four. */
    @GameTest(template = "rewind_empty", batch = "heavyweight.weights")
    public static void whatThingsWeighAndHowMuchCanBeHeld(GameTestHelper h) {
        int[][] want = {{1, 2}, {9, 2}, {10, 4}, {20, 6}, {30, 8}};
        for (int[] w : want) {
            NewHero hero = hero(h, w[0]);
            hero.check(() -> hero.ok(Load.capacity(hero.p) == w[1], "Level " + w[0] + " holds " + w[1] + ": " + Load.capacity(hero.p)));
            hero.clean();
        }
        NewHero hero = hero(h, 1);
        hero.check(() -> {
            Pillager foe = hero.foe(0, 3, true);
            IronGolem golem = EntityType.IRON_GOLEM.create(h.getLevel());
            hero.ok(Weighing.of(foe) == 1 && Weighing.of(golem) == 4, "A foe is one, an iron golem four: " + Weighing.of(foe) + ", " + Weighing.of(golem));
            foe.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET)); foe.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
            foe.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS)); foe.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));
            hero.ok(Weighing.of(foe) == 2, "In full iron it is two: " + Weighing.of(foe));
            hero.ok(Weighing.of(EntityType.HORSE.create(h.getLevel())) == 2 && Weighing.of(EntityType.RAVAGER.create(h.getLevel())) == 3 && Weighing.of(EntityType.SHEEP.create(h.getLevel())) == 1, "A horse two, a ravager three, a sheep one");
            hero.ok(Weighing.of(h.getLevel(), Blocks.ANVIL.defaultBlockState()) == 2 && Weighing.of(h.getLevel(), Blocks.IRON_BLOCK.defaultBlockState()) == 2 && Weighing.of(h.getLevel(), Blocks.DIRT.defaultBlockState()) == 1, "An anvil and a block of iron two, dirt one");
            golem.discard();
        });
        hero.clean();
        h.succeed();
    }

    /** A golem takes both hands and a pull; set down gently, it thinks well of you. */
    @GameTest(template = "rewind_empty", batch = "heavyweight.golem", timeoutTicks = 200)
    public static void biggerThingsComeForWhoeverKeepsPulling(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        IronGolem golem = EntityType.IRON_GOLEM.create(h.getLevel());
        golem.setNoAi(true); golem.moveTo(hero.p.getX(), hero.p.getY(), hero.p.getZ() + 2.4, 180, 0);
        hero.add(golem);
        hero.check(() -> { hero.look(Casts.centre(golem)); tap(hero, HOLD); });
        hero.after(STRAINS + 6, () -> { hero.ok(Load.empty(hero.p), "A tap doesn't lift a golem"); hero.ready(); hero.press(HOLD); });
        hero.after(STRAINS * 2 + 12, () -> {
            hero.release(HOLD);
            hero.ok(Load.holds(hero.p, golem) && Load.weight(hero.p) == 4, "Pulled at, it comes: four weights: " + Load.weight(hero.p));
            hero.ok(hero.p.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) >= 1, "and nothing moves whoever holds four");
        });
        hero.after(STRAINS * 2 + 30, () -> { hero.ready(); hero.p.setShiftKeyDown(true); hero.look(hero.at(5, 2, 6)); tap(hero, HURL); });
        hero.finish(STRAINS * 2 + 60, () -> {
            hero.p.setShiftKeyDown(false);
            hero.ok(Load.empty(hero.p) && !golem.isPassenger() && Math.abs(golem.getY() - hero.p.getY()) < .1, "Put down on its feet: " + golem.position().subtract(hero.p.position()));
            hero.ok(hurt(golem) == 0, "gently: " + hurt(golem));
        });
    }

    /** What is over capacity stays where it is; a player's blocks only come up for somebody who sneaks. */
    @GameTest(template = "rewind_empty", batch = "heavyweight.refuses", timeoutTicks = 120)
    public static void fullHandsAndOtherPeoplesBlocksAreRefused(GameTestHelper h) {
        NewHero hero = hero(h, 1);
        BlockPos at = new BlockPos(5, 2, 4);
        h.setBlock(at, Blocks.CHEST);
        PlayerBuilt.mark(h.getLevel(), h.absolutePos(at));
        ((ChestBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(at))).setItem(3, new ItemStack(Items.DIAMOND, 7));
        hero.check(() -> {
            hero.look(Vec3.atCenterOf(h.absolutePos(at)));
            hero.ok(hero.press(HOLD) != AbilityUseResult.SUCCESS, "A chest somebody placed is left alone"); hero.release(HOLD);
            hero.p.setShiftKeyDown(true);
            hero.ready(); tap(hero, HOLD);
        });
        hero.after(12, () -> {
            hero.ok(h.getBlockState(at).isAir() && Load.weight(hero.p) >= 1, "Sneaking, it comes up");
            hero.ok(h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, hero.p.getBoundingBox().inflate(8)).isEmpty(), "with nothing spilled");
            hero.ok(Techniques.found(hero.p, NewPowers.HEAVYWEIGHT, "moving_day"), "Moving Day is found");
            load(hero.p, Blocks.DIRT.defaultBlockState());
            hero.p.setShiftKeyDown(false);
            Pillager foe = hero.foe(0, 2, true);
            hero.look(Casts.centre(foe)); hero.ready();
            hero.ok(hero.press(HOLD) != AbilityUseResult.SUCCESS, "Both places are taken"); hero.release(HOLD);
            foe.discard();
            Load.drop(Load.last(hero.p));
            hero.p.setShiftKeyDown(true); hero.look(hero.at(5, 2, 5));
            hero.ready(); tap(hero, HURL);
        });
        hero.finish(40, () -> {
            hero.p.setShiftKeyDown(false);
            ChestBlockEntity[] found = new ChestBlockEntity[1];
            BlockPos.betweenClosedStream(h.absolutePos(new BlockPos(0, 1, 0)), h.absolutePos(new BlockPos(11, 5, 11))).forEach(b -> { if (h.getLevel().getBlockEntity(b) instanceof ChestBlockEntity c) found[0] = c; });
            hero.ok(found[0] != null && found[0].getItem(3).getCount() == 7, "The chest stands again with what was in it");
        });
    }

    /** A slab torn from the ground is three weights, lands where it is thrown, and the hole fills in again. */
    @GameTest(template = "rewind_empty", batch = "heavyweight.slab", timeoutTicks = 700)
    public static void theGroundComesUpAndGoesBack(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        Pillager foe = hero.foe(0, 8, true);
        int before = stone(h);
        hero.check(() -> { hero.look(hero.at(5, 1, 4)); hero.press(HOLD); });
        hero.after(STRAINS + 6, () -> {
            hero.release(HOLD);
            hero.ok(Load.weight(hero.p) == Weighing.SLAB && Load.last(hero.p).kind == Load.Kind.SLAB, "A slab is three weights: " + Load.weight(hero.p));
            hero.ok(stone(h) < before, "It came out of the ground: " + stone(h) + " of " + before);
        });
        hero.after(STRAINS + 20, () -> { hero.ready(); hero.look(Casts.centre(foe)); tap(hero, HURL); });
        hero.after(STRAINS + 60, () -> hero.ok(hurt(foe) >= 10, "Three weights land: " + hurt(foe)));
        hero.finish(640, () -> hero.ok(stone(h) == before, "The ground is whole again: " + stone(h) + " of " + before));
    }
    private static int stone(GameTestHelper h) { int n = 0; for (int x = 0; x < 12; x++) for (int z = 0; z < 12; z++) if (h.getBlockState(new BlockPos(x, 1, z)).is(Blocks.STONE)) n++; return n; }

    /** Jump as it leaves your hands and you go with it: a block has you hanging on behind, a slab has you standing on top, and flat.
     *  A real player: a fake one is never let on to anything. */
    @GameTest(template = "rewind_empty", batch = "heavyweight.ride", timeoutTicks = 120, skyAccess = true)
    public static void aJumpGoesWithTheThrow(GameTestHelper h) {
        NewHero hero = HeavyFixture.hero(h, 20, true);
        Vec3[] from = new Vec3[1];
        hero.check(() -> { hero.look(hero.p.getEyePosition().add(0, 6, 1)); HeavyFixture.load(hero.p, Blocks.IRON_BLOCK.defaultBlockState()); from[0] = hero.p.position(); tap(hero, HURL); });
        hero.after(THROWS + 2, () -> { hero.ok(Load.empty(hero.p), "It has left their hands"); HeavyweightNodes.jumped(hero.p); });
        hero.after(THROWS + 7, () -> {
            Throws.Flight f = Throws.near(hero.p, hero.p.position(), 6);
            hero.ok(f != null && f.ridden(), "They are holding on behind it");
            hero.ok(hero.p.position().distanceTo(from[0]) > 3, "And go where it goes: " + hero.p.position().distanceTo(from[0]));
        });
        hero.finish(100, () -> hero.ok(!hero.p.isPassenger(), "And they are off it when it has landed"));
    }
    @GameTest(template = "rewind_empty", batch = "heavyweight.aboard", timeoutTicks = 160, skyAccess = true)
    public static void aSlabTakesEveryoneAlongLevel(GameTestHelper h) {
        NewHero hero = HeavyFixture.hero(h, 20, true);
        var dog = net.minecraft.world.entity.EntityType.WOLF.create(h.getLevel());
        var told = net.minecraft.world.entity.EntityType.WOLF.create(h.getLevel());
        hero.check(() -> {
            for (var pet : java.util.List.of(dog, told)) { pet.tame(hero.p); pet.setNoAi(true); pet.setPos(hero.p.position().add(pet == dog ? 1.2 : -1.2, 0, -.6)); h.getLevel().addFreshEntity(pet); }
            told.setOrderedToSit(true);
        });
        hero.check(() -> { hero.look(hero.at(5, 1, 4)); hero.press(HOLD); });
        hero.after(STRAINS + 6, () -> { hero.release(HOLD); hero.ready(); hero.look(hero.p.getEyePosition().add(0, 6, 1)); tap(hero, HURL); });
        hero.after(STRAINS + 6 + THROWS_BIG, () -> HeavyweightNodes.jumped(hero.p));
        hero.after(STRAINS + 6 + THROWS_BIG + 7, () -> {
            Throws.Flight f = Throws.near(hero.p, hero.p.position(), 8);
            hero.ok(f != null && f.ridden() && f.h.heft.mode() == com.jayptucker.heroesevolved.entity.HeftEntity.LEVEL, "It carries them, and doesn't turn over: " + (f == null ? "no flight" : f.ridden() + " " + f.h.heft.mode()));
            hero.ok(f != null && hero.p.getY() > f.h.heft.getY() + .3, "They stand on top of it");
            hero.ok(f != null && dog.getVehicle() == f.h.heft, "Their dog comes too");
            hero.ok(!told.isPassenger(), "The one told to stay stays");
        });
        hero.finish(140, () -> { hero.ok(!hero.p.isPassenger() && !dog.isPassenger(), "And they are off it when it has landed"); hero.ok(hero.p.getY() - Ground.floor(h.getLevel(), hero.p.position(), 6).y < 1, "Standing on the ground: " + hero.p.position()); dog.discard(); told.discard(); });
    }

    /** Held, a tree comes by its roots; run with it, stop, throw it: the caber. */
    @GameTest(template = "rewind_empty", batch = "heavyweight.tree", timeoutTicks = 160)
    public static void aTreeComesUpByItsRootsAndIsTossed(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        HeavyFixture.tree(h, new BlockPos(5, 2, 4));
        Pillager foe = hero.foe(0, 8, true);
        hero.check(() -> { hero.look(Vec3.atCenterOf(h.absolutePos(new BlockPos(5, 3, 4)))); hero.press(HOLD); });
        hero.after(STRAINS + 6, () -> {
            hero.release(HOLD);
            hero.ok(Load.last(hero.p) != null && Load.last(hero.p).kind == Load.Kind.TREE && Load.weight(hero.p) == 3, "A tree is three weights: " + Load.weight(hero.p));
            hero.ok(h.getBlockState(new BlockPos(5, 2, 4)).isAir() && h.getBlockState(new BlockPos(5, 5, 4)).isAir(), "All of it came");
        });
        // A few running steps, a dead stop, and Hurl.
        for (int i = 0; i < 4; i++) hero.after(STRAINS + 16 + i, () -> hero.p.setPos(hero.p.position().add(0, 0, .3)));
        hero.after(STRAINS + 21, () -> { hero.p.setDeltaMovement(Vec3.ZERO); hero.ready(); hero.look(Casts.centre(foe)); tap(hero, HURL); });
        hero.finish(STRAINS + 90, () -> {
            hero.ok(Techniques.found(hero.p, NewPowers.HEAVYWEIGHT, "toss_the_caber"), "Toss the Caber is found");
            hero.ok(Load.empty(hero.p), "and it has left the hands");
        });
    }

    /** With a friend it is gentle: they ride, they are one weight, and they get off when they like. */
    @GameTest(template = "rewind_empty", batch = "heavyweight.friend", timeoutTicks = 120)
    public static void aFriendRidesAndGetsOffWhenTheyLike(GameTestHelper h) {
        NewHero hero = HeavyFixture.hero(h, 5, true), friend = new NewHero(h, NewPowers.AURORA, 5, true);
        hero.check(() -> {
            hero.ally(friend);
            friend.p.setPos(hero.p.position().add(0, 0, 2));
            hero.p.setShiftKeyDown(true); hero.look(Casts.centre(friend.p));
            tap(hero, HOLD);
        });
        hero.after(14, () -> {
            hero.p.setShiftKeyDown(false);
            hero.ok(Load.holds(hero.p, friend.p) && Load.weight(hero.p) == 1, "Up on the shoulders: " + Load.weight(hero.p));
            hero.ok(Load.tool(hero.p) == null, "A friend is never what they hit with");
            hero.ok(friend.press("aurora_ribbons") == AbilityUseResult.SUCCESS, "They fight from up there"); friend.release("aurora_ribbons");
            friend.p.setShiftKeyDown(true);
        });
        hero.finish(30, () -> {
            boolean off = Load.heldBy(friend.p) == null && !friend.p.isPassenger();
            friend.clean();
            hero.ok(off, "Sneak, and they are down");
        });
    }

    /** Another player: two seconds at the most, less for each kick, and then ten nobody can take them. */
    @GameTest(template = "rewind_empty", batch = "heavyweight.player", timeoutTicks = 140)
    public static void aPlayerIsHeldTwoSecondsAtTheMost(GameTestHelper h) {
        NewHero hero = HeavyFixture.hero(h, 5, true), other = new NewHero(h, NewPowers.AURORA, 5, true);
        hero.pvp();
        hero.check(() -> { other.p.setPos(hero.p.position().add(0, 0, 2)); hero.look(Casts.centre(other.p)); tap(hero, HOLD); });
        hero.after(LIFTS + 6, () -> hero.ok(Load.holds(hero.p, other.p), "Taken hold of"));
        hero.after(LIFTS + PLAYER_HELD + 8, () -> {
            hero.ok(Load.heldBy(other.p) == null, "Two seconds and they are off");
            other.p.setPos(hero.p.position().add(0, 0, 2));
            hero.ready(); hero.look(Casts.centre(other.p));
            hero.press(HOLD); hero.release(HOLD);
        });
        hero.finish(LIFTS + PLAYER_HELD + 30, () -> {
            boolean held = Load.heldBy(other.p) != null;
            other.clean();
            hero.ok(!held, "and nobody takes hold of them again so soon");
        });
    }

    /** Two of them, both with their hands open: a catch is answered once, and the answer isn't caught (they caught each other's until the server ran out of stack). */
    @GameTest(template = "rewind_empty", batch = "heavyweight.both.catch", timeoutTicks = 60)
    public static void aCatchIsAnsweredOnce(GameTestHelper h) {
        NewHero hero = HeavyFixture.hero(h, 30, true, "whatever_youve_got"), other = HeavyFixture.hero(h, 30, true, "whatever_youve_got");
        hero.pvp();
        String[] wrong = new String[1];
        hero.after(2, () -> {
            other.p.setPos(hero.p.position().add(0, 0, 2));
            hero.look(Casts.centre(other.p)); other.look(Casts.centre(hero.p));
            for (NewHero n : new NewHero[] {hero, other}) { n.p.setHealth(n.p.getMaxHealth()); Casts.start(new GotIt.Ready(n.p)); }
            try { com.jayptucker.heroesevolved.combat.StyleHits.hurt(other.p, hero.p, 4); }
            catch (StackOverflowError endless) { wrong[0] = "They caught each other's without end"; }
            if (wrong[0] == null && (hero.p.getHealth() < hero.p.getMaxHealth() || other.p.getHealth() >= other.p.getMaxHealth()))
                wrong[0] = "Whoever caught it is unhurt and whoever struck pays for it: " + hero.p.getHealth() + ", " + other.p.getHealth();
        });
        hero.finish(4, () -> { other.clean(); hero.ok(wrong[0] == null, wrong[0]); });
    }

    // ---- The other moves

    /** A leap ends in a dent that throws everyone near; the more they weigh, the harder. */
    @GameTest(template = "rewind_empty", batch = "heavyweight.down", timeoutTicks = 160, skyAccess = true)
    public static void comeDownLandsWithAllTheyHold(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        Pillager foe = hero.foe(0, 7, true);
        float[] light = new float[1];
        hero.check(() -> { hero.look(foe.position()); tap(hero, DOWN); });
        hero.after(45, () -> {
            light[0] = hurt(foe);
            hero.ok(hero.p.onGround() && hero.p.position().distanceTo(foe.position()) < 5, "They came down by it: " + hero.p.position().distanceTo(foe.position()));
            hero.ok(light[0] >= 4, "and it felt the ground give: " + light[0] + ", from " + hero.p.position().subtract(foe.position()));
            foe.setHealth(foe.getMaxHealth()); foe.setPos(hero.at(5, 2, 9)); foe.setDeltaMovement(Vec3.ZERO);
            hero.p.setPos(hero.at(5, 2, 2)); hero.p.setOnGround(true);
            load(hero.p, Blocks.IRON_BLOCK.defaultBlockState()); load(hero.p, Blocks.IRON_BLOCK.defaultBlockState());
            hero.ready(); hero.look(foe.position()); tap(hero, DOWN);
        });
        hero.finish(100, () -> hero.ok(hurt(foe) > light[0] * 1.2, "Four weights land harder than none: " + hurt(foe) + " to " + light[0]));
    }

    /** Good Landing: any fall, for them and whoever they carry. */
    @GameTest(template = "rewind_empty", batch = "heavyweight.landing", timeoutTicks = 80)
    public static void goodLandingTakesAnyFall(GameTestHelper h) {
        NewHero hero = hero(h, 10, "good_landing");
        Pillager foe = hero.foe(2, 0, true);
        hero.check(() -> {
            hero.p.fallDistance = 40;
            hero.p.causeFallDamage(40, 1, hero.p.damageSources().fall());
            hero.ok(hero.p.getHealth() == hero.p.getMaxHealth(), "Forty blocks and not a scratch: " + hero.p.getHealth());
        });
        hero.finish(10, () -> hero.ok(hurt(foe) > 3, "Whoever stood by it is another matter: " + hurt(foe)));
    }

    /** Barge goes through natural wall, a block for each weight and one more, never through what a player put there, and the wall comes back. */
    @GameTest(template = "rewind_empty", batch = "heavyweight.barge", timeoutTicks = 700)
    public static void bargeGoesThroughWallsButNeverAPlayers(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        for (int x = 3; x <= 7; x++) for (int y = 2; y <= 4; y++) { h.setBlock(new BlockPos(x, y, 5), Blocks.COBBLESTONE); h.setBlock(new BlockPos(x, y, 9), Blocks.OAK_PLANKS); PlayerBuilt.mark(h.getLevel(), h.absolutePos(new BlockPos(x, y, 9))); }
        hero.check(() -> { hero.p.setPos(hero.at(5, 2, 1)); tap(hero, BARGE); });
        hero.after(40, () -> {
            hero.ok(hero.p.getZ() > hero.at(0, 0, 5.6).z, "They are through the first: " + (hero.p.getZ() - hero.at(0, 0, 0).z));
            hero.ok(h.getBlockState(new BlockPos(5, 2, 5)).isAir() && h.getBlockState(new BlockPos(5, 3, 5)).isAir(), "There is a hole in it");
            hero.ready(); hero.p.setPos(hero.at(5, 2, 6)); tap(hero, BARGE);
        });
        hero.after(80, () -> {
            hero.ok(h.getBlockState(new BlockPos(5, 2, 9)).is(Blocks.OAK_PLANKS), "What a player built stands");
            hero.ok(hero.p.getZ() < hero.at(0, 0, 9).z, "and they stopped at it");
        });
        hero.finish(660, () -> hero.ok(h.getBlockState(new BlockPos(5, 2, 5)).is(Blocks.COBBLESTONE) && h.getBlockState(new BlockPos(5, 3, 5)).is(Blocks.COBBLESTONE), "The first one has mended"));
    }

    /** The banks Make Way throws up are copies of the ground: no ore to be had out of them, no bedrock or barrier among them, and gone in ten seconds. */
    @GameTest(template = "rewind_empty", batch = "heavyweight.make_way", timeoutTicks = 400)
    public static void theBanksOfMakeWayAreNobodysToKeep(GameTestHelper h) {
        NewHero hero = hero(h, 20, "make_way");
        for (int z = 2; z <= 9; z++) { h.setBlock(new BlockPos(3, 1, z), Blocks.DIAMOND_BLOCK); h.setBlock(new BlockPos(7, 1, z), Blocks.BARRIER); }
        hero.after(2, () -> tap(hero, BARGE));
        hero.after(30, () -> {
            BlockPos bank = null;
            for (int z = 2; z <= 9; z++) {
                hero.ok(h.getBlockState(new BlockPos(7, 2, z)).isAir(), "No copy of a barrier at " + z + ": " + h.getBlockState(new BlockPos(7, 2, z)));
                if (h.getBlockState(new BlockPos(3, 3, z)).is(Blocks.DIAMOND_BLOCK)) bank = h.absolutePos(new BlockPos(3, 3, z));
            }
            hero.ok(bank != null, "A bank of what is underfoot, two high");
            h.getLevel().destroyBlock(bank, true);
            hero.ok(h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(bank).inflate(2)).isEmpty(), "and nothing to be had out of it");
        });
        hero.finish(260, () -> { for (int z = 2; z <= 9; z++) hero.ok(h.getBlockState(new BlockPos(3, 2, z)).isAir() && h.getBlockState(new BlockPos(3, 1, z)).is(Blocks.DIAMOND_BLOCK), "Down again at " + z); });
    }

    /** An arrow caught is an arrow thrown back; what they carry stops the next. */
    @GameTest(template = "rewind_empty", batch = "heavyweight.catch", timeoutTicks = 160)
    public static void gotItCatchesAShotAndSendsItBack(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        Pillager foe = hero.foe(0, 8, true);
        Arrow[] shot = new Arrow[1];
        hero.check(() -> { hero.look(Casts.centre(foe)); tap(hero, GOT); shot[0] = hero.arrow(foe, new Vec3(0, 1.3, 6), new Vec3(0, 0, -1.2)); });
        hero.after(12, () -> {
            hero.ok(shot[0].isRemoved() && hurt(hero.p) == 0, "Out of the air, and nobody hurt");
            hero.look(Casts.centre(foe)); hero.ready(); tap(hero, HURL);
        });
        hero.after(30, () -> {
            hero.ok(hurt(foe) >= 4, "and back where it came from: " + hurt(foe) + ", arrows " + h.getLevel().getEntitiesOfClass(Arrow.class, hero.p.getBoundingBox().inflate(60)).stream().map(a -> a.position().subtract(hero.p.position()) + " going " + a.getDeltaMovement()).toList());
            load(hero.p, Blocks.IRON_BLOCK.defaultBlockState());
            hero.ready(); hero.press(GOT);
        });
        hero.after(45, () -> {
            hero.p.invulnerableTime = 0;
            hero.p.hurt(hero.p.damageSources().mobAttack(foe), 8);
            hero.ok(hurt(hero.p) == 0, "What they carry is between them and the blow: " + hurt(hero.p));
            hero.release(GOT);
        });
        hero.finish(80, () -> {
            foe.setPos(hero.p.position().add(0, 0, -2));
            hero.p.invulnerableTime = 0;
            hero.p.hurt(hero.p.damageSources().mobAttack(foe), 4);
            hero.ok(hurt(hero.p) > 0, "With the key up, and from behind, it lands");
        });
    }

    /** Bosses: never lifted; the slab goes from under them, and they stumble. */
    @GameTest(template = "rewind_empty", batch = "heavyweight.boss", timeoutTicks = 80)
    public static void aBossIsNeverLifted(GameTestHelper h) {
        NewHero hero = hero(h, 30);
        var boss = EntityType.WITHER.create(h.getLevel());
        boss.setNoAi(true); boss.setInvulnerableTicks(0); boss.moveTo(hero.p.getX(), hero.p.getY(), hero.p.getZ() + 3, 180, 0);
        hero.add(boss);
        hero.check(() -> { hero.look(Casts.centre(boss)); hero.press(HOLD); });
        hero.after(STRAINS + 8, () -> {
            hero.release(HOLD);
            hero.ok(!boss.isPassenger() && Load.heldBy(boss) == null, "It stays where it is");
            hero.ok(Load.last(hero.p) != null && Load.last(hero.p).body == null, "and they have what it was standing on");
            hero.ok(hurt(boss) > 0, "It stumbled: " + hurt(boss));
        });
        hero.finish(STRAINS + 12, () -> {});
    }

    // ---- One More

    /** Every place full, both keys: every weight twice and nothing slows them; then all of it comes down, and a friend beside them takes a share. */
    @GameTest(template = "rewind_empty", batch = "heavyweight.onemore", timeoutTicks = 260)
    public static void oneMoreCountsTwiceAndThenBuckles(GameTestHelper h) {
        NewHero hero = HeavyFixture.hero(h, 10, true), friend = new NewHero(h, NewPowers.AURORA, 5, true);
        Pillager near = hero.foe(0, 2.5, true);
        hero.check(() -> {
            hero.ally(friend); friend.p.setPos(hero.at(1, 2, 9));
            hero.press(HOLD); hero.press(HURL); hero.release(HOLD); hero.release(HURL);
            hero.ok(!Weights.WEIGHTS.surging(hero.p), "Not with empty hands");
            Load.dropAll(hero.p); Casts.forget(hero.p, null);
            load(hero.p, Blocks.IRON_BLOCK.defaultBlockState()); load(hero.p, Blocks.IRON_BLOCK.defaultBlockState());
            hero.ready();
            hero.press(HOLD); hero.press(HURL); hero.release(HOLD); hero.release(HURL);
            hero.ok(Weights.WEIGHTS.surging(hero.p) && Load.weight(hero.p) == 8, "Four weights are eight: " + Load.weight(hero.p));
        });
        hero.after(20, () -> {
            hero.ok(walk(hero) >= 1.05, "and nothing slows them: " + walk(hero));
            Load.dropAll(hero.p);
            hero.ok(Load.weight(hero.p) == 8, "Letting go doesn't empty them");
            Weights.WEIGHTS.endSurge(hero.p);
        });
        hero.after(40, () -> {
            hero.ok(Weights.WEIGHTS.spent(hero.p) && walk(hero) <= .01, "Buckled: they can't move");
            hero.ok(hurt(near) > 2, "and neither can whoever was near: " + hurt(near));
            hero.ready(); hero.ok(hero.press(DOWN) != AbilityUseResult.SUCCESS, "nor get up and leap"); hero.release(DOWN);
            friend.p.setPos(hero.p.position().add(1.4, 0, 0)); friend.p.setShiftKeyDown(true); friend.p.setPose(net.minecraft.world.entity.Pose.CROUCHING);
        });
        hero.finish(40 + 34, () -> {
            boolean up = !Weights.WEIGHTS.spent(hero.p);
            friend.clean();
            hero.ok(up, "With a friend's back under it they are up sooner");
            hero.ok(hero.p.getHealth() == hero.p.getMaxHealth(), "It never hurt them: " + hero.p.getHealth());
        });
    }

    // ---- The tree

    /** Carry This: four seconds with their arms full, and then on their own feet. */
    @GameTest(template = "rewind_empty", batch = "heavyweight.carrythis", timeoutTicks = 180)
    public static void carryThisFillsTheirArms(GameTestHelper h) {
        NewHero hero = hero(h, 10, "carry_this");
        Pillager foe = hero.foe(0, 2.4, true);
        hero.check(() -> { load(hero.p, Blocks.IRON_BLOCK.defaultBlockState()); hero.look(Casts.centre(foe)); tap(hero, "heavyweight_carry_this"); });
        hero.after(30, () -> {
            hero.ok(Load.empty(hero.p), "It is theirs now");
            hero.ok(foe.isVehicle() && Captives.is(foe, Captives.How.HELD) && hurt(foe) == 0, "They stand there holding it");
        });
        hero.finish(GIVEN_TICKS + 14, () -> hero.ok(!foe.isVehicle() && !Captives.is(foe, Captives.How.HELD) && hurt(foe) >= 3, "and drop it on their own feet: " + hurt(foe)));
    }

    /** Domino: what a throw hits is thrown too. Empty Your Pockets: what was in its hands is on the ground. */
    @GameTest(template = "rewind_empty", batch = "heavyweight.hands", timeoutTicks = 120)
    public static void dominoAndEmptyPockets(GameTestHelper h) {
        NewHero hero = hero(h, 10, "domino", "empty_your_pockets");
        Pillager foe = hero.foe(0, 2, true), second = hero.foe(0, 6, false), third = hero.foe(0, 8.4, true);
        foe.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.CROSSBOW));
        // (It can be thrown, and doesn't stroll off the line to the third one before it is.)
        second.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        hero.check(() -> { hero.look(Casts.centre(foe)); tap(hero, HOLD); });
        hero.after(14, () -> { hero.ready(); hero.look(Casts.centre(second)); tap(hero, HURL); });
        hero.finish(70, () -> {
            hero.ok(hurt(second) >= 4, "The first of them: " + hurt(second));
            hero.ok(hurt(third) >= 1, "and whoever they ran into: " + hurt(third));
            hero.ok(foe.getMainHandItem().isEmpty(), "Its hands are empty: " + foe.getMainHandItem());
        });
    }

    /** Punt sends a foe a long way; Up You Get gives a friend health and brings them over. */
    @GameTest(template = "rewind_empty", batch = "heavyweight.punt", timeoutTicks = 100)
    public static void puntAndUpYouGet(GameTestHelper h) {
        NewHero hero = HeavyFixture.hero(h, 10, true, "punt", "up_you_get"), friend = new NewHero(h, NewPowers.AURORA, 5, true);
        Pillager foe = hero.foe(0, 1.4, false);
        double[] was = new double[1];
        hero.check(() -> {
            hero.ally(friend); friend.p.setPos(hero.p.position().add(-3.5, 0, 0)); friend.p.setHealth(6);
            was[0] = foe.getZ();
            hero.look(Casts.centre(foe)); tap(hero, "heavyweight_punt");
        });
        hero.after(18, () -> {
            hero.ok(foe.getZ() - was[0] > 4 && hurt(foe) >= 4, "Off the boot: " + (foe.getZ() - was[0]) + " blocks, " + hurt(foe));
            hero.look(Casts.centre(friend.p)); tap(hero, "heavyweight_up_you_get");
        });
        hero.finish(40, () -> { float now = friend.p.getHealth(); friend.clean(); hero.ok(now >= 13, "Four hearts back: " + now); });
    }

    /** Pull the Rug takes the feet from under them and throws them; Is That All? gathers everyone in and throws the heap. */
    @GameTest(template = "rewind_empty", batch = "heavyweight.rug", timeoutTicks = 120)
    public static void pullTheRugThrowsEveryoneOnIt(GameTestHelper h) {
        NewHero hero = hero(h, 30, "pull_the_rug");
        Pillager near = hero.foe(0, 3, true), far = hero.foe(1, 8, true), aside = hero.foe(-5, 1, true);
        hero.check(() -> tap(hero, "heavyweight_pull_the_rug"));
        hero.after(RUG_WHIPS - 3, () -> hero.ok(hurt(far) < 8, "It is pulled before it is whipped"));
        hero.finish(RUG_TICKS + 20, () -> {
            hero.ok(hurt(near) >= 8 && hurt(far) >= 8, "The wave threw them both: " + hurt(near) + ", " + hurt(far));
            hero.ok(hurt(aside) == 0, "and nobody who wasn't on it: " + hurt(aside));
        });
    }
    @GameTest(template = "rewind_empty", batch = "heavyweight.heap", timeoutTicks = 160)
    public static void isThatAllThrowsTheWholeHeap(GameTestHelper h) {
        NewHero hero = hero(h, 30, "is_that_all");
        hero.p.setPos(hero.at(5, 2, 5));
        Pillager one = hero.foe(0, 3, false), two = hero.foe(-3, 0, false);
        hero.check(() -> tap(hero, "heavyweight_is_that_all"));
        hero.after(HEAP_CLOSES + 4, () -> {
            hero.ok(one.distanceTo(hero.p) < 2.6 && two.distanceTo(hero.p) < 2.6, "They slid down on top: " + one.distanceTo(hero.p) + ", " + two.distanceTo(hero.p));
            hero.p.invulnerableTime = 0; hero.p.hurt(hero.p.damageSources().mobAttack(one), 5);
            hero.ok(hurt(hero.p) <= 1.01, "Under the heap little gets through: " + hurt(hero.p));
            hero.p.setHealth(hero.p.getMaxHealth());
        });
        hero.finish(HEAP_THROWS + 40, () -> hero.ok(hurt(one) >= 12 && hurt(two) >= 12, "and all of it went at once: " + hurt(one) + ", " + hurt(two)));
    }

    // ---- What others do to it

    /** Into one seam and out of its other end, twice as hard, on somebody it was never thrown at. */
    @GameTest(template = "rewind_empty", batch = "heavyweight.seam", timeoutTicks = 160)
    public static void aThrowGoesThroughASeamTwiceAsHard(GameTestHelper h) {
        NewHero hero = hero(h, 10), walker = new NewHero(h, NewPowers.WORLDWALKING, 10, true);
        Pillager foe = hero.foe(5, 9, true);
        hero.ally(walker);
        hero.check(() -> {
            walker.p.setPos(hero.at(1, 2, 1));
            Vec3 in = hero.p.position().add(0, 1.4, 4), out = foe.position().add(0, 1.4, -3);
            Seams.open(walker.p, in, new Vec3(0, 1, 0), 2.4, 1.4, false, 0, 200);
            Seams.open(walker.p, out, new Vec3(0, 1, 0), 2.4, 1.4, false, 1, 200);
        });
        hero.after(14, () -> { load(hero.p, Blocks.STONE.defaultBlockState()); hero.ready(); hero.look(hero.p.position().add(0, 1.6, 4)); tap(hero, HURL); });
        hero.finish(60, () -> {
            hero.bothTold(walker, "twice_as_hard");
            walker.clean();
            hero.ok(hurt(foe) > 0, "Out of the other end, on the one standing there: " + hurt(foe));
        });
    }

    /** Down through a friend's Sunspot, it comes out white-hot. */
    @GameTest(template = "rewind_empty", batch = "heavyweight.sunspot", timeoutTicks = 160)
    public static void aThrowThroughASunspotIsWhiteHot(GameTestHelper h) {
        NewHero hero = hero(h, 10), sun = new NewHero(h, NewPowers.SUNBORN, 10, true);
        Pillager foe = hero.foe(0, 11, true);
        hero.ally(sun);
        hero.check(() -> {
            com.jayptucker.heroesevolved.sunborn.Daylight.DAYLIGHT.fill(sun.p);
            sun.p.setPos(hero.at(1, 2, 2));
            sun.look(hero.at(5, 2, 7));
            sun.ok(sun.press("sunborn_sunspot") == AbilityUseResult.SUCCESS, "Fixture: a Sunspot, told " + sun.told);
        });
        hero.after(com.jayptucker.heroesevolved.sunborn.SunbornGeometry.FOCUS + 3, () -> {
            hero.ok(hurt(foe) == 0, "Fixture: the light itself doesn't reach them");
            load(hero.p, Blocks.STONE.defaultBlockState()); hero.ready(); hero.look(Casts.centre(foe)); tap(hero, HURL);
        });
        hero.finish(com.jayptucker.heroesevolved.sunborn.SunbornGeometry.FOCUS + 50, () -> {
            sun.release("sunborn_sunspot");
            hero.bothTold(sun, "too_hot_to_handle");
            sun.clean();
            hero.ok(hurt(foe) > 0, "It gets there: " + hurt(foe));
        });
    }

    /** Thrown iron bends to whoever a friend's Lode has magnetized. */
    @GameTest(template = "rewind_empty", batch = "heavyweight.magnet", timeoutTicks = 160)
    public static void thrownIronFindsWhoeverIsMagnetized(GameTestHelper h) {
        NewHero hero = hero(h, 10), aurora = new NewHero(h, NewPowers.AURORA, 20, true, "aurora_magnetize");
        Pillager foe = hero.foe(3.5, 9, true);
        hero.ally(aurora);
        hero.check(() -> {
            aurora.p.setPos(hero.at(1, 2, 1));
            com.jayptucker.heroesevolved.aurora.AuroraField.magnetize(aurora.p, foe);
            load(hero.p, Blocks.IRON_BLOCK.defaultBlockState());
            // Straight ahead, which is well past them.
            hero.look(hero.p.getEyePosition().add(0, .6, 6)); tap(hero, HURL);
        });
        hero.finish(50, () -> {
            hero.bothTold(aurora, "drawn_to_it");
            aurora.clean();
            hero.ok(hurt(foe) > 0, "It turned to them: " + hurt(foe));
        });
    }

    /** What comes up from under a boss is a piece of the ground, not a second block of it: put down, it is only there a while. */
    @GameTest(template = "rewind_empty", batch = "heavyweight.rug", timeoutTicks = 100)
    public static void theGroundUnderABossIsNotCopied(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        BlockPos down = h.absolutePos(new BlockPos(5, 2, 5));
        hero.check(() -> {
            load(hero.p, Blocks.DIAMOND_BLOCK.defaultBlockState());
            hero.p.setShiftKeyDown(true);
            hero.look(Vec3.atBottomCenterOf(down));
            tap(hero, HURL);
            hero.p.setShiftKeyDown(false);
            hero.ok(h.getLevel().getBlockState(down).is(Blocks.DIAMOND_BLOCK), "Down where they look, told " + hero.told);
            hero.ok(com.jayptucker.heroesevolved.cryo.TemporaryBlocks.isTemporary(h.getLevel(), down), "and nobody's to keep");
        });
        hero.finish(2, () -> com.jayptucker.heroesevolved.cryo.TemporaryBlocks.restore(h.getLevel(), down, null));
    }

    // ---- The Whole House

    /** Ten seconds under it, a walk, and it stands again just as it was: the chest full, the pig on its floor, the bed still theirs. */
    @GameTest(template = "rewind_empty", batch = "heavyweight.house", timeoutTicks = 420)
    public static void aHouseIsCarriedAndSetDownWhole(GameTestHelper h) {
        NewHero hero = hero(h, 30, "the_whole_house");
        BlockPos from = new BlockPos(4, 2, 4);
        Pig pig = EntityType.PIG.create(h.getLevel());
        pig.setNoAi(true); pig.moveTo(hero.at(6, 3, 5).x, hero.at(0, 3, 0).y, hero.at(0, 0, 5).z, 0, 0);
        hero.add(pig);
        // (What another test left lying next door, or still falling from high over it, is nothing of this house's.)
        java.util.Set<net.minecraft.world.entity.Entity> there = new java.util.HashSet<>();
        java.util.function.Supplier<java.util.List<net.minecraft.world.entity.item.ItemEntity>> lying = () -> h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, hero.p.getBoundingBox().inflate(9), e -> !there.contains(e));
        hero.check(() -> {
            there.addAll(h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, hero.p.getBoundingBox().inflate(24, 500, 24)));
            house(hero, from);
            ((ChestBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(from.offset(0, 1, 1)))).setItem(0, new ItemStack(Items.EMERALD, 5));
            tap(hero, "heavyweight_the_whole_house");
        });
        hero.after(HOUSE_LIFTS - 5, () -> hero.ok(h.getBlockState(from).is(Blocks.OAK_PLANKS), "It hasn't left the ground yet"));
        hero.after(HOUSE_LIFTS + 5, () -> {
            hero.ok(WholeHouse.carries(hero.p), "It is up");
            for (int x = 0; x < 3; x++) for (int y = 0; y < 4; y++) for (int z = 0; z < 3; z++) hero.ok(h.getBlockState(from.offset(x, y, z)).isAir(), "and nothing of it is left behind at " + x + " " + y + " " + z + ": " + h.getBlockState(from.offset(x, y, z)));
            hero.ok(lying.get().isEmpty(), "nor spilled: " + lying.get().stream().map(e -> e.getItem() + " at " + e.position().subtract(hero.at(0, 0, 0)) + ", " + e.tickCount + " ticks old").toList());
            hero.ok(pig.isRemoved(), "The pig came along");
            hero.ready(); hero.ok(hero.press(DOWN) != AbilityUseResult.SUCCESS, "Both hands are under it"); hero.release(DOWN);
        });
        hero.after(HOUSE_LIFTS + HOUSE_RISES + 5, () -> {
            hero.p.setPos(hero.at(2, 2, 9)); hero.p.setYRot(-90);
            hero.press("heavyweight_the_whole_house"); hero.release("heavyweight_the_whole_house");
        });
        hero.finish(HOUSE_LIFTS + HOUSE_RISES + 5 + HOUSE_SETS + 8, () -> {
            hero.ok(!WholeHouse.carries(hero.p), "Down");
            BlockPos bed = hero.p.getRespawnPosition();
            hero.ok(bed != null && h.getLevel().getBlockState(bed).is(Blocks.RED_BED), "Their bed is still theirs: " + bed);
            BlockPos corner = bed.offset(-1, -1, -1);
            hero.ok(!corner.equals(h.absolutePos(from)), "somewhere else");
            for (int x = 0; x < 3; x++) for (int z = 0; z < 3; z++) hero.ok(h.getLevel().getBlockState(corner.offset(x, 0, z)).is(Blocks.OAK_PLANKS) && h.getLevel().getBlockState(corner.offset(x, 3, z)).is(Blocks.SPRUCE_PLANKS), "floor and roof");
            hero.ok(h.getLevel().getBlockEntity(corner.offset(0, 1, 1)) instanceof ChestBlockEntity c && c.getItem(0).getCount() == 5, "The chest has what it had");
            hero.ok(PlayerBuilt.is(h.getLevel(), corner) && !PlayerBuilt.is(h.getLevel(), h.absolutePos(from)), "and it is still something a player built");
            var pigs = h.getLevel().getEntitiesOfClass(Pig.class, new net.minecraft.world.phys.AABB(corner).inflate(4));
            hero.ok(pigs.size() == 1, "The pig stands in it: " + pigs.size());
            pigs.forEach(net.minecraft.world.entity.Entity::discard);
            hero.ok(HouseStore.get(h.getLevel()).houses.isEmpty(), "Nothing is left on record");
            for (BlockPos b : BlockPos.betweenClosed(corner, corner.offset(2, 3, 2))) PlayerBuilt.clear(h.getLevel(), b.immutable(), b.immutable());
            hero.p.setRespawnPosition(h.getLevel().dimension(), null, 0, false, false);
        });
    }

    /** Anything that ends the carry puts it back where it stood; and another's bed, or somebody inside, is refused. */
    @GameTest(template = "rewind_empty", batch = "heavyweight.houseback", timeoutTicks = 320)
    public static void aHouseLetGoOfGoesBackWhereItStood(GameTestHelper h) {
        NewHero hero = hero(h, 30, "the_whole_house");
        BlockPos from = new BlockPos(4, 2, 4);
        NewHero guest = new NewHero(h, NewPowers.AURORA, 5, true);
        hero.check(() -> {
            hero.ok(hero.press("heavyweight_the_whole_house") != AbilityUseResult.SUCCESS, "No bed, no house"); hero.release("heavyweight_the_whole_house");
            house(hero, from);
            guest.p.setPos(hero.at(5, 3, 6));
            hero.ok(hero.press("heavyweight_the_whole_house") != AbilityUseResult.SUCCESS, "Not with somebody in it"); hero.release("heavyweight_the_whole_house");
            guest.clean();
            tap(hero, "heavyweight_the_whole_house");
        });
        hero.after(HOUSE_LIFTS + 10, () -> {
            hero.ok(WholeHouse.carries(hero.p) && HouseStore.get(h.getLevel()).houses.size() == 1, "Up, and on record");
            var row = com.jayptucker.heroesevolved.admin.AdminEvents.describe(h.getLevel().getServer(), hero.p).stream().filter(e -> e.id().equals("houses")).findFirst().orElseThrow();
            hero.ok(row.active() && row.canStart() && row.status().contains("carries one of") && row.scope().length() <= 128, "The admin console sees it: " + row.status());
            com.jayptucker.heroesevolved.admin.AdminEvents.start(h.getLevel().getServer(), hero.p, "houses", 0);
        });
        hero.finish(HOUSE_LIFTS + 14, () -> {
            hero.ok(h.getBlockState(from).is(Blocks.OAK_PLANKS) && h.getBlockState(from.offset(1, 1, 1)).is(Blocks.RED_BED) && h.getBlockState(from.offset(0, 1, 1)).is(Blocks.CHEST), "Back where it was");
            hero.ok(HouseStore.get(h.getLevel()).houses.isEmpty(), "and off the record");
            BlockPos corner = h.absolutePos(from);
            for (BlockPos b : BlockPos.betweenClosed(corner, corner.offset(2, 3, 2))) PlayerBuilt.clear(h.getLevel(), b.immutable(), b.immutable());
            hero.p.setRespawnPosition(h.getLevel().dimension(), null, 0, false, false);
        });
    }

    /** What is on record in nobody's hands (a server that stopped) goes back by itself. */
    @GameTest(template = "rewind_empty", batch = "heavyweight.housecrash", timeoutTicks = 120)
    public static void aHouseLeftByACrashGoesBackByItself(GameTestHelper h) {
        BlockPos corner = h.absolutePos(new BlockPos(6, 2, 6));
        h.runAfterDelay(1, () -> {
            HouseStore store = HouseStore.get(h.getLevel());
            var cells = java.util.List.of(new HouseStore.Cell(BlockPos.ZERO, Blocks.OAK_PLANKS.defaultBlockState(), null), new HouseStore.Cell(new BlockPos(0, 1, 0), Blocks.GLASS.defaultBlockState(), null));
            var house = new HouseStore.House(java.util.UUID.randomUUID(), corner, new BlockPos(1, 2, 1), 0, cells, java.util.List.of());
            // As it is after a restart: read back from what was saved.
            store.houses.put(house.id(), house);
            var tag = store.save(new net.minecraft.nbt.CompoundTag(), h.getLevel().registryAccess());
            h.assertTrue(tag.getList("houses", 10).size() == 1 && tag.getList("houses", 10).getCompound(0).getIntArray("cells").length == 4, "Saved whole");
        });
        h.runAfterDelay(90, () -> {
            h.assertTrue(h.getLevel().getBlockState(corner).is(Blocks.OAK_PLANKS) && h.getLevel().getBlockState(corner.above()).is(Blocks.GLASS), "Both blocks are back");
            h.assertTrue(HouseStore.get(h.getLevel()).houses.isEmpty(), "and off the record");
            PlayerBuilt.clear(h.getLevel(), corner, corner.above());
            h.succeed();
        });
    }

    // ---- Lent hands

    /** Many Hands: a friend with another power lifts and throws for as long as it lasts, and not a moment longer. */
    @GameTest(template = "rewind_empty", batch = "heavyweight.lent", timeoutTicks = 330)
    public static void manyHandsLendsAFriendTheirStrength(GameTestHelper h) {
        NewHero hero = HeavyFixture.hero(h, 20, true), friend = new NewHero(h, NewPowers.AURORA, 5, true);
        Pillager foe = hero.foe(3, 4, true), other = hero.foe(-3, 5, true);
        hero.check(() -> {
            hero.ally(friend); friend.p.setPos(hero.at(7, 2, 3));
            hero.ok(!HeavyweightUltimates.ManyHands.touch(friend.p, foe, null), "Not before");
            hero.ok(com.jayptucker.heroesevolved.combat.Ultimates.cast(new com.jayptucker.heroesevolved.ability.AbilityUseContext(hero.p, NewPowers.HEAVYWEIGHT, 5, false), "heavyweight_many_hands"), "It is cast");
        });
        hero.after(HANDS_CLAP + 14, () -> {
            hero.ok(HeavyweightUltimates.ManyHands.lent(friend.p) && !HeavyweightUltimates.ManyHands.lent(hero.p), "The chalk went round");
            hero.ok(HeavyweightUltimates.ManyHands.touch(friend.p, foe, null) && Load.holds(friend.p, foe), "They lift like one");
            friend.look(Casts.centre(other)); friend.p.swinging = true;
        });
        hero.after(HANDS_CLAP + 20, () -> { friend.p.swinging = false; hero.ok(Load.empty(friend.p), "and throw like one"); });
        hero.after(HANDS_CLAP + 60, () -> { hero.ok(hurt(foe) > 0, "It lands: " + hurt(foe)); hero.ok(HeavyweightUltimates.ManyHands.touch(friend.p, other, null), "and again"); });
        hero.finish(HANDS_CLAP + HANDS_TICKS + 12, () -> {
            boolean over = !HeavyweightUltimates.ManyHands.lent(friend.p) && Load.empty(friend.p) && !other.isPassenger();
            friend.clean();
            hero.ok(over, "Twelve seconds, and they put it down");
        });
    }

    /** How they stand is how much is on them. */
    @GameTest(template = "rewind_empty", batch = "heavyweight.stance", timeoutTicks = 60)
    public static void whoeverIsLoadedStandsUnderIt(GameTestHelper h) {
        NewHero hero = hero(h, 30);
        hero.check(() -> {
            hero.ok(Burden.stance(hero.p) == null, "Empty hands, no stance");
            load(hero.p, Blocks.STONE.defaultBlockState());
            hero.ok(Burden.stance(hero.p) == ArmPose.HEAVY_CARRY_ONE, "One shoulder: " + Burden.stance(hero.p));
            load(hero.p, Blocks.STONE.defaultBlockState());
            hero.ok(Burden.stance(hero.p) == ArmPose.HEAVY_CARRY_BOTH, "Both: " + Burden.stance(hero.p));
            load(hero.p, Blocks.STONE.defaultBlockState());
            hero.ok(Burden.stance(hero.p) == ArmPose.HEAVY_CARRY_OVER, "and overhead: " + Burden.stance(hero.p));
        });
        hero.finish(5, () -> {});
    }
}

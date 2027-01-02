package com.jayptucker.heroesevolved.telekinesis;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.telekinesis.KineticMoves.Move;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

import static com.jayptucker.heroesevolved.telekinesis.KineticGeometry.*;


/** Telekinesis's five keys, each pressed every way there is: tapped, held, in the air, running, crouched, and right after a dodge. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class KineticKeysGameTests {
    static final String T = "cryo_rework_arena";

    static NewHero hero(GameTestHelper h, int level, String... nodes) { return new NewHero(h, ModAbilities.TELEKINESIS_ID, level, nodes); }
    /** One who's really in the world: a look and a search can find them, and they can be fought. */
    static NewHero other(GameTestHelper h, int level, String... nodes) { return new NewHero(h, ModAbilities.TELEKINESIS_ID, level, true, nodes); }
    /** Nobody moves a test's player but the test. */
    static void goes(NewHero n, int from, int to) { for (int t = from; t < to; t++) n.after(t, () -> n.p.move(net.minecraft.world.entity.MoverType.SELF, n.p.getDeltaMovement())); }
    static void look(NewHero n, Entity e) { n.look(e.getBoundingBox().getCenter()); }
    static void look(NewHero n, double x, double y, double z) { n.look(n.p.position().add(x, y, z)); }
    static boolean press(NewHero n, Move m, Press how) { n.rest(); return KineticMoves.press(n.p, m, how); }
    static boolean hold(NewHero n, Move m, Press how) { Press.down(n.p, m.key); return press(n, m, how); }
    static void let(NewHero n, Move m) { KineticMoves.release(n.p, m); }
    static void dodged(NewHero n, LivingEntity t) { ((Mob) t).setTarget(n.p); Press.dodge(n.p, t); }
    static ItemEntity drop(NewHero n, ItemStack s, double x, double z) {
        ItemEntity e = new ItemEntity(n.h.getLevel(), n.p.getX() + x, n.p.getY() + .1, n.p.getZ() + z, s, 0, 0, 0);
        e.setNoPickUpDelay();
        return n.add(e);
    }
    /** Something straight into one of their hands. */
    static FarHand give(NewHero n, ItemStack s) {
        FarHand h = FarHands.free(n.p);
        if (h == null) throw new AssertionError("No hand's free");
        return FarHands.give(n.p, h, s, n.p.getEyePosition().add(0, 0, 1));
    }
    static Wolf friend(NewHero n, double x, double z) {
        Wolf w = EntityType.WOLF.create(n.h.getLevel());
        w.tame(n.p);
        w.moveTo(n.p.getX() + x, n.p.getY(), n.p.getZ() + z, 180, 0);
        w.setOrderedToSit(true);
        w.setPersistenceRequired();
        return n.add(w);
    }
    static int things(NewHero n) { return n.h.getLevel().getEntitiesOfClass(ItemEntity.class, n.p.getBoundingBox().inflate(14)).size(); }
    /** Only so many of it in the world, whatever's been done with it. */
    static int all(NewHero n, net.minecraft.world.item.Item what) {
        int c = n.p.getInventory().countItem(what);
        for (FarHand h : FarHands.of(n.p)) if (h.stack.is(what)) c += h.stack.getCount();
        for (ItemEntity e : n.h.getLevel().getEntitiesOfClass(ItemEntity.class, n.p.getBoundingBox().inflate(20))) if (e.getItem().is(what)) c += e.getItem().getCount();
        return c;
    }

    // ---- Grip
    @GameTest(template = T, batch = "far.grip", timeoutTicks = 160)
    public static void aHandEachForTwoThingsAndAFoeIsLooseInFiveSeconds(GameTestHelper h) {
        NewHero n = hero(h, 6);
        Pillager t = n.foe(0, 4, false);
        ItemEntity sword = drop(n, new ItemStack(Items.IRON_SWORD), 3, 3);
        n.check(() -> {
            look(n, sword);
            n.ok(press(n, Move.GRIP, Press.TAP) && FarHands.holding(n.p).size() == 1 && sword.isRemoved() && all(n, Items.IRON_SWORD) == 1, "One has the sword: " + n.told);
            look(n, t);
            n.ok(press(n, Move.GRIP, Press.TAP) && FarHands.on(t) != null && FarHands.freeHands(n.p) == 0, "and the other has them: " + n.told);
        });
        n.after(30, () -> n.ok(t.getY() > n.p.getY() + .3 && NewHero.hurt(t) == 0, "Off the ground, and nobody's hurt them: " + (t.getY() - n.p.getY()) + ", " + NewHero.hurt(t)));
        n.after(HOLDS + 6, () -> {
            n.ok(FarHands.on(t) == null, "Five seconds, and they're out of it");
            look(n, t);
            n.ok(!KineticMoves.takes(n.p) && n.told.contains("only just got away"), "and they can't be had again straight away: " + n.told);
        });
        n.finish(HOLDS + 12, () -> n.ok(FarHands.last(n.p) != null && FarHands.last(n.p).stack.is(Items.IRON_SWORD), "Things don't get out of anything"));
    }
    @GameTest(template = T, batch = "far.use", timeoutTicks = 80)
    public static void heldItUsesWhatItsGot(GameTestHelper h) {
        NewHero n = hero(h, 6);
        Pillager t = n.foe(0, 7, true);
        n.check(() -> {
            give(n, new ItemStack(Items.DIAMOND_SWORD));
            look(n, t);
            n.ok(hold(n, Move.GRIP, Press.TAP), "Grip: " + n.told);
            n.ok(FarHands.on(t) == null, "It waits to see whether they're holding it");
        });
        n.after(Press.HOLD + SWING_HIT + 3, () -> n.ok(NewHero.hurt(t) >= 6 && FarHands.on(t) == null, "A sword swings by itself: " + NewHero.hurt(t)));
        n.after(Press.HOLD + SWING_EVERY + SWING_HIT + 4, () -> { n.ok(NewHero.hurt(t) >= 12, "and again a second later: " + NewHero.hurt(t)); let(n, Move.GRIP); });
        n.finish(70, () -> n.ok(FarHands.on(t) == null && FarHands.last(n.p).stack.getDamageValue() == 2, "It's real, so it's worn: " + FarHands.last(n.p).stack.getDamageValue()));
    }
    @GameTest(template = T, batch = "far.put", timeoutTicks = 60)
    public static void crouchedItPutsThingsDownThereAndTakesWhatsInYourOwnHand(GameTestHelper h) {
        NewHero n = hero(h, 6);
        n.check(() -> {
            n.p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.TORCH, 3));
            look(n, 0, 0, 4);
            n.ok(press(n, Move.GRIP, Press.SNEAK) && n.p.getMainHandItem().isEmpty() && FarHands.last(n.p).stack.getCount() == 3, "It takes them out of their own hand: " + n.told);
            look(n, 0, -.01, 4);
            n.ok(press(n, Move.GRIP, Press.SNEAK), "and puts one down: " + n.told);
            BlockPos at = BlockPos.containing(n.p.position().add(0, .1, 4));
            boolean lit = BlockPos.betweenClosedStream(at.offset(-1, 0, -1), at.offset(1, 0, 1)).anyMatch(b -> n.h.getLevel().getBlockState(b).is(Blocks.TORCH));
            n.ok(lit && FarHands.last(n.p).stack.getCount() == 2, "There's a torch there, and two left: " + lit + ", " + FarHands.last(n.p).stack);
        });
        n.finish(5, () -> n.ok(all(n, Items.TORCH) == 2, "Nothing's come out of nowhere: " + all(n, Items.TORCH)));
    }
    @GameTest(template = T, batch = "far.passing", timeoutTicks = 60)
    public static void runningPastThemItHasTheWeapon(GameTestHelper h) {
        NewHero n = hero(h, 6);
        Pillager t = n.foe(1.5, 1.5, true);
        t.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.CROSSBOW));
        n.check(() -> n.ok(press(n, Move.GRIP, Press.SPRINT), "Grip: " + n.told));
        n.finish(6, () -> n.ok(t.getMainHandItem().isEmpty() && FarHands.last(n.p) != null && FarHands.last(n.p).stack.is(Items.CROSSBOW) && NewHero.hurt(t) == 0, "It's got their crossbow, and they're not hurt: " + t.getMainHandItem()));
    }
    @GameTest(template = T, batch = "far.haul", timeoutTicks = 80)
    public static void inTheAirItTakesHoldOfTheWallAndHaulsThem(GameTestHelper h) {
        NewHero n = hero(h, 6);
        for (int x = 3; x < 8; x++) for (int y = 2; y < 8; y++) h.setBlock(x, y, 11, Blocks.STONE);
        n.check(() -> { n.lift(1.5); look(n, 0, 2.5, 9); n.ok(press(n, Move.GRIP, Press.AIR) && KineticTravel.hauling(n.p), "Haul: " + n.told); });
        goes(n, 1, 28);
        n.finish(30, () -> n.ok(KineticTravel.hanging(n.p), "They're hanging off it: " + n.p.position().subtract(n.at(5, 2, 2))));
    }
    @GameTest(template = T, batch = "far.arm", timeoutTicks = 60)
    public static void afterADodgeItsGotTheArmThatSwung(GameTestHelper h) {
        NewHero n = hero(h, 6);
        Pillager t = n.foe(0, 2.5, false);
        n.check(() -> { dodged(n, t); n.ok(press(n, Move.GRIP, Press.DODGE), "Grip: " + n.told); });
        n.finish(5, () -> n.ok(FarHands.on(t) != null && NewHero.hurt(t) >= 2, "It's got them, and that hurt: " + NewHero.hurt(t)));
    }

    // ---- Shove
    @GameTest(template = T, batch = "far.shove", timeoutTicks = 80)
    public static void whatTheyTookLastGoesWhereTheyreLooking(GameTestHelper h) {
        NewHero n = hero(h, 6);
        Pillager t = n.foe(0, 3, false), o = n.foe(0, 8, false);
        n.check(() -> { look(n, t); n.ok(press(n, Move.GRIP, Press.TAP), "Grip: " + n.told); });
        n.after(12, () -> { look(n, o); n.ok(press(n, Move.SHOVE, Press.TAP) && FarHands.on(t) == null, "Thrown: " + n.told); });
        n.finish(40, () -> n.ok(NewHero.hurt(t) >= 3 && NewHero.hurt(o) >= 6, "The one that was thrown, and the one it met: " + NewHero.hurt(t) + ", " + NewHero.hurt(o)));
    }
    @GameTest(template = T, batch = "far.palm", timeoutTicks = 60)
    public static void withNothingInThemItsAnOpenPalmAndNeverAFriend(GameTestHelper h) {
        NewHero n = hero(h, 1);
        Pillager t = n.foe(-1, 4, false), behind = n.foe(0, -1.6, false);
        Wolf dog = friend(n, 1, 4);
        Vec3 was = t.position(), dogWas = dog.position();
        n.check(() -> { look(n, 0, 1.2, 5); n.ok(press(n, Move.SHOVE, Press.TAP), "Shove: " + n.told); });
        n.finish(20, () -> {
            n.ok(NewHero.hurt(t) >= 2 && t.position().distanceTo(was) > 1.5, "Off they go: " + NewHero.hurt(t) + ", " + t.position().distanceTo(was));
            n.ok(NewHero.hurt(behind) == 0 && NewHero.hurt(dog) == 0 && dog.position().distanceTo(dogWas) < .5, "Nobody behind them, and not the dog: " + NewHero.hurt(behind) + ", " + dog.position().distanceTo(dogWas));
        });
    }
    @GameTest(template = T, batch = "far.lean", timeoutTicks = 80)
    public static void heldItGoesOnPushing(GameTestHelper h) {
        NewHero n = hero(h, 6);
        Pillager t = n.foe(0, 5, false);
        n.check(() -> { look(n, 0, 1.2, 5); n.ok(hold(n, Move.SHOVE, Press.TAP), "Shove: " + n.told); });
        n.after(30, () -> t.setPos(n.p.position().add(0, 0, 3)));
        n.finish(50, () -> { let(n, Move.SHOVE); n.ok(t.getZ() - n.p.getZ() > 5, "They can't get any nearer: " + (t.getZ() - n.p.getZ())); });
    }
    @GameTest(template = T, batch = "far.jump", timeoutTicks = 60)
    public static void inTheAirItsSomethingToJumpOffButNotForEver(GameTestHelper h) {
        NewHero n = hero(h, 6);
        n.check(() -> { n.lift(3); n.ok(press(n, Move.SHOVE, Press.AIR) && n.p.getDeltaMovement().y > .4, "Up: " + n.p.getDeltaMovement().y + ", " + n.told); });
        n.after(14, () -> n.ok(press(n, Move.SHOVE, Press.AIR), "The other hand too: " + n.told));
        n.finish(28, () -> n.ok(!press(n, Move.SHOVE, Press.AIR), "And then there's nothing left to jump off"));
    }
    @GameTest(template = T, batch = "far.plough", timeoutTicks = 60)
    public static void runningEverybodyGetsOutOfTheWay(GameTestHelper h) {
        NewHero n = hero(h, 6);
        Pillager t = n.foe(.4, 2.2, false);
        n.check(() -> { n.p.setSprinting(true); n.ok(press(n, Move.SHOVE, Press.SPRINT), "Shove: " + n.told); });
        n.finish(16, () -> n.ok(NewHero.hurt(t) >= 2.5 && Math.abs(t.getX() - n.p.getX()) > 1.2, "To one side: " + NewHero.hurt(t) + ", " + (t.getX() - n.p.getX())));
    }
    @GameTest(template = T, batch = "far.finger", timeoutTicks = 60)
    public static void crouchedItsOneFingerOnALever(GameTestHelper h) {
        NewHero n = hero(h, 6);
        BlockPos at = new BlockPos(5, 3, 11);
        h.setBlock(at.south(), Blocks.STONE);
        h.setBlock(at, Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.WALL).setValue(LeverBlock.FACING, Direction.NORTH));
        n.check(() -> { n.look(Vec3.atCenterOf(h.absolutePos(at)).add(0, 0, .3)); n.ok(press(n, Move.SHOVE, Press.SNEAK), "Shove: " + n.told); });
        n.finish(20, () -> n.ok(h.getBlockState(at).getValue(LeverBlock.POWERED), "It's on, nine blocks away: " + n.told));
    }
    @GameTest(template = T, batch = "far.aside", timeoutTicks = 60)
    public static void afterADodgeTheyreSlappedAside(GameTestHelper h) {
        NewHero n = hero(h, 6);
        Pillager t = n.foe(.3, 2, false);
        n.check(() -> { dodged(n, t); n.ok(press(n, Move.SHOVE, Press.DODGE), "Shove: " + n.told); });
        n.finish(14, () -> n.ok(NewHero.hurt(t) >= 5 && t.getX() - n.p.getX() > 1.2, "Out of the way: " + NewHero.hurt(t) + ", " + (t.getX() - n.p.getX())));
    }

    // ---- Clap
    @GameTest(template = T, batch = "far.clap", timeoutTicks = 60)
    public static void whatsInOneMeetsWhatsInTheOther(GameTestHelper h) {
        NewHero n = hero(h, 6);
        Pillager a = n.foe(-1.5, 4, false), b = n.foe(1.5, 4, false);
        n.check(() -> {
            look(n, a); n.ok(press(n, Move.GRIP, Press.TAP), "One: " + n.told);
            look(n, b); n.ok(press(n, Move.GRIP, Press.TAP), "Two: " + n.told);
        });
        n.after(14, () -> { look(n, 0, 1.2, 5); n.ok(press(n, Move.CLAP, Press.TAP), "Clap: " + n.told); });
        n.finish(14 + CLAP_HIT + 3, () -> n.ok(NewHero.hurt(a) >= 7 && NewHero.hurt(b) >= 7 && FarHands.holding(n.p).isEmpty(), "Both of them: " + NewHero.hurt(a) + ", " + NewHero.hurt(b)));
    }
    @GameTest(template = T, batch = "far.flat", timeoutTicks = 60)
    public static void withNothingInThemItsFlatBetweenTwoPalms(GameTestHelper h) {
        NewHero n = hero(h, 3);
        Pillager t = n.foe(0, 8, false), o = n.foe(2.5, 8, false);
        n.check(() -> { look(n, t); n.ok(press(n, Move.CLAP, Press.TAP) && FarHands.freeHands(n.p) == 0, "Clap, and it takes both: " + n.told); });
        n.finish(CLAP_HIT + 4, () -> n.ok(NewHero.hurt(t) >= 6 && NewHero.hurt(o) == 0, "Only the one between them: " + NewHero.hurt(t) + ", " + NewHero.hurt(o)));
    }
    @GameTest(template = T, batch = "far.sweep", timeoutTicks = 60)
    public static void runningItGathersUpTheRow(GameTestHelper h) {
        NewHero n = hero(h, 6);
        Pillager a = n.foe(-3, 4, false), b = n.foe(3, 4, false);
        n.check(() -> { n.p.setSprinting(true); n.ok(press(n, Move.CLAP, Press.SPRINT), "Clap: " + n.told); });
        n.finish(SWEEPS + 8, () -> n.ok(NewHero.hurt(a) >= 3 && NewHero.hurt(b) >= 3 && Math.abs(a.getX() - b.getX()) < 4, "Together: " + Math.abs(a.getX() - b.getX()) + ", " + NewHero.hurt(a)));
    }
    @GameTest(template = T, batch = "far.pull", timeoutTicks = 60)
    public static void crouchedItsShieldOrItsArmourIsOff(GameTestHelper h) {
        NewHero n = hero(h, 6);
        Pillager t = n.foe(0, 4, false);
        t.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
        t.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
        n.check(() -> { look(n, t); n.ok(press(n, Move.CLAP, Press.SNEAK), "Clap: " + n.told); });
        n.finish(20, () -> n.ok((t.getOffhandItem().isEmpty() || t.getItemBySlot(EquipmentSlot.CHEST).isEmpty()) && NewHero.hurt(t) > 0, "Something's off: " + t.getOffhandItem() + ", " + t.getItemBySlot(EquipmentSlot.CHEST)));
    }
    @GameTest(template = T, batch = "far.blade", timeoutTicks = 60)
    public static void afterADodgeTheyKeepTheSword(GameTestHelper h) {
        NewHero n = hero(h, 6);
        Pillager t = n.foe(0, 2.5, false);
        t.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        n.check(() -> { dodged(n, t); n.ok(press(n, Move.CLAP, Press.DODGE), "Clap: " + n.told); });
        n.finish(16, () -> n.ok(t.getMainHandItem().isEmpty() && all(n, Items.IRON_SWORD) == 1, "It's theirs now: " + t.getMainHandItem() + ", " + all(n, Items.IRON_SWORD)));
    }
    @GameTest(template = T, batch = "far.over", timeoutTicks = 60)
    public static void inTheAirItGetsWhateversOverhead(GameTestHelper h) {
        NewHero n = hero(h, 6);
        Pillager t = n.foe(0, 1, true);
        t.setPos(n.p.position().add(0, 7, 1));
        t.setNoGravity(true);
        t.setOnGround(false);
        n.check(() -> { n.lift(1); n.ok(press(n, Move.CLAP, Press.AIR), "Clap: " + n.told); });
        n.finish(20, () -> n.ok(NewHero.hurt(t) >= 6, "Over their head: " + NewHero.hurt(t)));
    }

    // ---- Catch
    @GameTest(template = T, batch = "far.catch", timeoutTicks = 120)
    public static void shotsStopAndGoWhereTheyreLooking(GameTestHelper h) {
        NewHero n = hero(h, 6);
        Pillager t = n.foe(0, 9, true), o = n.foe(5, 5, true);
        List<Arrow> all = new ArrayList<>();
        n.check(() -> { look(n, t); n.ok(press(n, Move.CATCH, Press.TAP), "Catch: " + n.told); });
        n.after(3, () -> { for (int i = 0; i < 3; i++) all.add(n.arrow(t, new Vec3(-.4 + .4 * i, 1.4, 6 + i * .5), new Vec3(0, 0, -1))); });
        n.after(14, () -> n.ok(Caught.count(n.p) == 3 && n.p.getHealth() == n.p.getMaxHealth(), "Three, stopped: " + Caught.count(n.p) + ", " + n.p.getHealth()));
        n.after(16, () -> { look(n, o); n.ok(Caught.again(n.p, Press.TAP), "Again"); });
        n.finish(40, () -> n.ok(NewHero.hurt(o) >= 3 && NewHero.hurt(t) == 0 && Caught.count(n.p) == 0, "At whoever they were looking at: " + NewHero.hurt(o) + ", " + NewHero.hurt(t)));
    }
    @GameTest(template = T, batch = "far.catch.six", timeoutTicks = 120)
    public static void sixAHandAndNoMore(GameTestHelper h) {
        NewHero n = hero(h, 6);
        Pillager t = n.foe(0, 9, true);
        n.check(() -> { give(n, new ItemStack(Items.STICK)); look(n, t); n.ok(press(n, Move.CATCH, Press.TAP), "Catch: " + n.told); });
        n.after(3, () -> { for (int i = 0; i < 9; i++) n.arrow(t, new Vec3(-1.2 + .3 * i, 1.4, 6), new Vec3(0, 0, -.8)); });
        n.finish(20, () -> n.ok(Caught.count(n.p) == A_HAND, "One hand's worth: " + Caught.count(n.p)));
    }
    @GameTest(template = T, batch = "far.catch.drop", timeoutTicks = 120)
    public static void crouchedItAllDropsAndItsTheirs(GameTestHelper h) {
        NewHero n = hero(h, 6);
        Pillager t = n.foe(0, 9, true);
        List<Arrow> all = new ArrayList<>();
        n.check(() -> { look(n, t); n.ok(press(n, Move.CATCH, Press.TAP), "Catch: " + n.told); });
        n.after(3, () -> { for (int i = 0; i < 2; i++) { Arrow a = n.arrow(t, new Vec3(-.3 + .6 * i, 1.4, 5), new Vec3(0, 0, -.8)); a.setBaseDamage(2); all.add(a); } });
        n.after(16, () -> n.ok(Caught.again(n.p, Press.SNEAK), "Drop them"));
        n.finish(30, () -> n.ok(Caught.count(n.p) == 0 && NewHero.hurt(t) == 0 && n.p.getHealth() == n.p.getMaxHealth() && all.stream().allMatch(a -> a.isRemoved() || a.getDeltaMovement().horizontalDistance() < .2), "Down they come"));
    }
    @GameTest(template = T, batch = "far.catch.back", timeoutTicks = 60)
    public static void afterADodgeItGoesStraightBack(GameTestHelper h) {
        NewHero n = hero(h, 6);
        Pillager t = n.foe(0, 8, true);
        n.check(() -> { dodged(n, t); n.arrow(t, new Vec3(0, 1.4, 5), new Vec3(0, 0, -.6)); n.ok(press(n, Move.CATCH, Press.DODGE), "Catch: " + n.told); });
        n.finish(24, () -> n.ok(NewHero.hurt(t) >= 3 && n.p.getHealth() == n.p.getMaxHealth(), "Whoever shot it: " + NewHero.hurt(t)));
    }

    // ---- Juggle
    @GameTest(template = T, batch = "far.juggle", timeoutTicks = 160)
    public static void upTheyGoRoundAndRoundAndThenAtSomebody(GameTestHelper h) {
        NewHero n = hero(h, 10);
        Pillager a = n.foe(-1, 3, false), b = n.foe(1, 3, false), o = n.foe(4, 9.5, true);
        n.check(() -> { look(n, 0, 1.4, 6); n.ok(press(n, Move.JUGGLE, Press.TAP) && Juggling.count(n.p) == 2 && FarHands.freeHands(n.p) == 0, "Two of them, and it takes both: " + Juggling.count(n.p) + ", " + n.told); });
        n.after(24, () -> n.ok(a.getY() + b.getY() > 2 * n.p.getY() + 1.5, "Off the ground: " + (a.getY() - n.p.getY()) + ", " + (b.getY() - n.p.getY())));
        n.after(30, () -> { look(n, o); n.ok(Juggling.again(n.p, Press.TAP), "Away: " + n.told); });
        n.finish(70, () -> n.ok(NewHero.hurt(a) >= 4 && NewHero.hurt(b) >= 4 && NewHero.hurt(o) >= 4, "All of them had some of that: " + NewHero.hurt(a) + ", " + NewHero.hurt(b) + ", " + NewHero.hurt(o)));
    }
    @GameTest(template = T, batch = "far.row", timeoutTicks = 100)
    public static void crouchedItsANeatRow(GameTestHelper h) {
        NewHero n = hero(h, 10);
        for (int i = 0; i < 3; i++) drop(n, new ItemStack(i == 0 ? Items.APPLE : i == 1 ? Items.BRICK : Items.COAL), -2 + 2 * i, 2 + i);
        n.check(() -> { look(n, 0, 1.4, 6); n.ok(press(n, Move.JUGGLE, Press.SNEAK), "Juggle: " + n.told); });
        n.finish(60, () -> n.ok(all(n, Items.APPLE) == 1 && all(n, Items.BRICK) == 1 && all(n, Items.COAL) == 1, "Nothing's lost and nothing's extra: " + all(n, Items.APPLE) + all(n, Items.BRICK) + all(n, Items.COAL)));
    }
    @GameTest(template = T, batch = "far.volley", timeoutTicks = 100)
    public static void afterADodgeItsAllOfItAtWhoeverSwung(GameTestHelper h) {
        NewHero n = hero(h, 10);
        Pillager t = n.foe(0, 4, true);
        drop(n, new ItemStack(Items.BRICK), -1.5, 2); drop(n, new ItemStack(Items.IRON_INGOT), 1.5, 2);
        n.check(() -> { dodged(n, t); n.ok(press(n, Move.JUGGLE, Press.DODGE), "Juggle: " + n.told); });
        n.finish(50, () -> n.ok(NewHero.hurt(t) >= 6 && Casts.running(n.p, Juggling.Act.class) == null, "One after another: " + NewHero.hurt(t)));
    }
}

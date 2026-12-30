package com.jayptucker.heroesevolved.shapeshift;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.shapeshift.PartKind.Slot;
import com.jayptucker.heroesevolved.shapeshift.ShapeMoves.Move;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** What Shapeshifting's tree does to the parts, and what nobody's told them. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class ShapeTreeGameTests {
    private static final String T = "rewind_empty";
    private static final Parts P = Parts.PARTS;
    private static NewHero hero(GameTestHelper h, int level, String... nodes) { return new NewHero(h, ModAbilities.SHAPESHIFTING_ID, level, nodes); }
    private static boolean press(NewHero n, Move move, Press how) { return ShapeMoves.press(n.p, move, how); }
    private static Parts.Worn wear(NewHero n, Slot slot, EntityType<?> type) {
        Bestiary.meet(n.p, ShapeshiftForm.of(type));
        Parts.Worn w = P.grow(n.p, slot, ShapeshiftForm.of(type), 400);
        n.ok(w != null, type + " has something for the " + slot.key());
        P.keep(n.p, slot);
        return w;
    }
    private static void on(NewHero n, Slot slot, EntityType<?> type) { Bestiary.meet(n.p, ShapeshiftForm.of(type)); Bestiary.choose(n.p, slot, ShapeshiftForm.of(type).key()); }
    private static <M extends Mob> M mob(NewHero n, EntityType<M> type, double x, double z) {
        M mob = type.create(n.h.getLevel());
        mob.setNoAi(true); mob.setPersistenceRequired();
        mob.moveTo(n.p.getX() + x, n.p.getY(), n.p.getZ() + z, 180, 0);
        return n.add(mob);
    }

    // ---- Beast

    @GameTest(template = T, batch = "shapetree.ambush", timeoutTicks = 100)
    public static void ambushShiftIsFreshForTwoSecondsOrUntilItsUsedInTheAir(GameTestHelper h) {
        NewHero n = hero(h, 10), plain = hero(h, 10), ambush = hero(h, 10, ShapeshiftSkills.AMBUSH);
        n.clean();
        Parts.Worn[] w = new Parts.Worn[2];
        plain.check(() -> { w[0] = wear(plain, Slot.ARM, EntityType.WOLF); w[1] = wear(ambush, Slot.ARM, EntityType.WOLF); });
        plain.after(PartGeometry.FRESH + 5, () -> plain.ok(!P.fresh(plain.p, w[0], null) && P.fresh(ambush.p, w[1], null), "A second and a bit: only theirs still is"));
        plain.finish(PartGeometry.AMBUSH + 5, () -> {
            boolean gone = !P.fresh(ambush.p, w[1], null);
            ambush.p.setOnGround(false);
            boolean air = P.fresh(ambush.p, w[1], null);
            w[1].used = true;
            boolean used = !P.fresh(ambush.p, w[1], null);
            ambush.clean();
            plain.ok(gone && air && used, "Two seconds, but in the air it's fresh until it's used: " + gone + air + used);
        });
    }

    @GameTest(template = T, batch = "shapetree.weapons", timeoutTicks = 60)
    public static void theThirdOfThreeIsFreeAndPutsThemOnTheirBack(GameTestHelper h) {
        NewHero n = hero(h, 20, ShapeshiftSkills.NATURAL_WEAPONS);
        LivingEntity foe = n.foe(0, 2, false);
        n.check(() -> {
            Vec3 way = new Vec3(0, 0, 1);
            Parts.Worn arm = wear(n, Slot.ARM, EntityType.WOLF), legs = wear(n, Slot.LEGS, EntityType.HORSE), head = wear(n, Slot.HEAD, EntityType.WOLF);
            ShapeMoves.blow(n.p, foe, arm, 1, way); ShapeMoves.blow(n.p, foe, legs, 1, way);
            press(n, Move.HEAD, Press.SPRINT); Casts.forget(n.p, null);
            PlayerEnergyService.tryConsume(n.p, 40);
            double was = PlayerEnergyService.getEnergy(n.p);
            ShapeMoves.blow(n.p, foe, head, 1, way);
            n.ok(PlayerEnergyService.getEnergy(n.p) >= was + 10, "It cost nothing, in the end: " + was + " to " + PlayerEnergyService.getEnergy(n.p));
            n.ok(foe.getDeltaMovement().y > .4 && ShapeshiftTricks.cowed(foe), "and off its feet: " + foe.getDeltaMovement());
        });
        n.finish(1, () -> {});
    }

    @GameTest(template = T, batch = "shapetree.arms", timeoutTicks = 60)
    public static void twoLeftArmsAreTwoBlowsAndALongOneBringsThemBack(GameTestHelper h) {
        NewHero two = hero(h, 10, ShapeshiftSkills.TWO_LEFT);
        LivingEntity near = two.foe(0, 2, true);
        float[] one = new float[1];
        two.check(() -> press(two, Move.ARM, Press.TAP));
        two.after(PartGeometry.HITS + 2, () -> one[0] = NewHero.hurt(near));
        two.after(PartGeometry.HITS + PartGeometry.SECOND_ARM + 2, () -> two.ok(one[0] > 0 && NewHero.hurt(near) > one[0] + 3, "The other one, after it: " + one[0] + " and " + NewHero.hurt(near)));
        LivingEntity[] far = new LivingEntity[1];
        NewHero[] n = new NewHero[1];
        two.after(20, () -> {
            two.clean();
            n[0] = hero(h, 10, ShapeshiftSkills.LONG_ARM);
            far[0] = n[0].foe(0, 7.5, false);
            on(n[0], Slot.ARM, EntityType.IRON_GOLEM);
            n[0].look(far[0].getBoundingBox().getCenter());
            press(n[0], Move.ARM, Press.TAP);
        });
        h.runAfterDelay(34, () -> { n[0].check(() -> n[0].ok(NewHero.hurt(far[0]) > 5 && far[0].getZ() - n[0].p.getZ() < 6.5, "Seven blocks off, and it comes back with it: " + NewHero.hurt(far[0]) + " at " + (far[0].getZ() - n[0].p.getZ()))); n[0].clean(); h.succeed(); });
    }

    @GameTest(template = T, batch = "shapetree.legs", timeoutTicks = 60)
    public static void eightOfThemStandAndPin(GameTestHelper h) {
        NewHero n = hero(h, 10, ShapeshiftSkills.EIGHT);
        LivingEntity foe = n.foe(.6, 1.2, false);
        n.check(() -> {
            wear(n, Slot.LEGS, EntityType.SPIDER);
            n.p.setDeltaMovement(Vec3.ZERO);
            n.p.knockback(2, 0, 1);
            n.ok(n.p.getDeltaMovement().lengthSqr() < 1e-6, "Nothing knocks anybody off those: " + n.p.getDeltaMovement());
            press(n, Move.LEGS, Press.TAP);
        });
        n.after(3, () -> { n.p.setPos(n.at(5, 2, 2)); n.p.setOnGround(true); });
        n.finish(8, () -> n.ok(NewHero.hurt(foe) > 4 && foe.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "Whoever they come down on stays there: " + NewHero.hurt(foe)));
    }

    @GameTest(template = T, batch = "shapetree.chimera", timeoutTicks = 60)
    public static void withChimeraEachDoesTheOthersTrick(GameTestHelper h) {
        NewHero n = hero(h, 14, ShapeshiftSkills.CHIMERA);
        n.check(() -> {
            LivingEntity foe = n.foe(0, 2, true);
            Parts.Worn arm = wear(n, Slot.ARM, EntityType.WOLF);
            wear(n, Slot.HEAD, EntityType.SPIDER);
            ShapeMoves.blow(n.p, foe, arm, 4, new Vec3(0, 0, 1));
            n.ok(foe.hasEffect(MobEffects.MOVEMENT_SLOWDOWN) && !Casts.all(ShapeMoves.Cut.class).isEmpty(), "The claw cuts, and holds on like the jaws do");
        });
        n.finish(1, () -> {});
    }

    @GameTest(template = T, batch = "shapetree.pack", timeoutTicks = 60)
    public static void packLeaderBringsWhoeverTheyreWearing(GameTestHelper h) {
        NewHero n = hero(h, 18, ShapeshiftSkills.PACK_LEADER);
        n.check(() -> {
            LivingEntity foe = n.foe(0, 2, true);
            Mob bear = mob(n, EntityType.POLAR_BEAR, 4, 4), cow = mob(n, EntityType.COW, -3, 4);
            Parts.Worn arm = wear(n, Slot.ARM, EntityType.POLAR_BEAR);
            ShapeMoves.blow(n.p, foe, arm, 4, new Vec3(0, 0, 1));
            n.ok(bear.getTarget() == foe && Followers.with(n.p, bear), "The bear's on their side");
            n.ok(cow.getTarget() == null, "The cow isn't");
        });
        n.finish(1, () -> {});
    }

    @GameTest(template = T, batch = "shapetree.hide", timeoutTicks = 80)
    public static void hedgehogRollsAndRoomForTwoShutsRoundAFriend(GameTestHelper h) {
        NewHero roll = hero(h, 14, ShapeshiftSkills.HEDGEHOG);
        LivingEntity inTheWay = roll.foe(0, 1.6, true);
        roll.check(() -> press(roll, Move.HIDE, Press.TAP));
        roll.after(10, () -> { roll.ok(NewHero.hurt(inTheWay) > 5, "Straight through: " + NewHero.hurt(inTheWay)); roll.clean(); });
        NewHero[] n = new NewHero[2];
        LivingEntity[] foe = new LivingEntity[1];
        h.runAfterDelay(14, () -> {
            n[0] = hero(h, 14, ShapeshiftSkills.ROOM_FOR_TWO);
            n[1] = new NewHero(h, ModAbilities.TELEKINESIS_ID, 6, true);
            n[0].ally(n[1]);
            n[1].p.setPos(n[0].p.position().add(1.5, 0, 0));
            foe[0] = n[0].foe(1.5, 2, true);
            press(n[0], Move.HIDE, Press.TAP);
        });
        h.runAfterDelay(18, () -> {
            float was = n[1].p.getHealth();
            n[1].p.invulnerableTime = 0;
            n[1].p.hurt(n[1].p.damageSources().mobAttack(foe[0]), 6);
            boolean safe = n[1].p.getHealth() == was, shut = P.shut(n[0].p);
            n[1].clean(); n[0].clean();
            h.assertTrue(safe, "It shuts round them as well");
            h.assertTrue(!shut, "and it's the one blow, whoever it was for");
            h.succeed();
        });
    }

    // ---- Naturalist

    @GameTest(template = T, batch = "shapetree.lend", timeoutTicks = 60)
    public static void aLentPawWorksForThemAsItDoesForYou(GameTestHelper h) {
        NewHero n = hero(h, 10, ShapeshiftSkills.LEND_A_PAW), f = new NewHero(h, ModAbilities.TELEKINESIS_ID, 6, true);
        n.check(() -> {
            n.ok(!ShapeshiftSkills.canUse(n.p, ShapeshiftSkills.LEND_A_PAW), "Nobody there");
            n.ally(f);
            f.p.setPos(n.p.position().add(1, 0, 1.5));
            wear(n, Slot.HIDE, EntityType.TURTLE);
            n.ok(ShapeshiftSkills.canUse(n.p, ShapeshiftSkills.LEND_A_PAW) && ShapeshiftSkills.activate(n.p, ShapeshiftSkills.LEND_A_PAW, 2), "Here, have this: " + n.told);
            LivingEntity foe = n.foe(1, 4, true);
            f.p.invulnerableTime = 0;
            float was = f.p.getHealth();
            f.p.hurt(f.p.damageSources().mobAttack(foe), 9);
            float took = was - f.p.getHealth();
            boolean theirs = P.keeps(f.p, PartKind.SHELL);
            f.clean();
            n.ok(theirs, "A friend's got a shell");
            n.ok(Math.abs(took - 6) < .01, "and it takes a third: " + took);
        });
        n.finish(1, () -> {});
    }

    @GameTest(template = T, batch = "shapetree.trophy")
    public static void aBossIsATrophyOnceTheyveBeatenIt(GameTestHelper h) {
        NewHero n = hero(h, 20), plain = hero(h, 20);
        n.clean();
        NewHero hunter = hero(h, 20, ShapeshiftSkills.TROPHY_ROOM);
        plain.check(() -> {
            for (NewHero o : new NewHero[] {plain, hunter}) plain.ok(Bestiary.part(o.p, ShapeshiftForm.of(EntityType.WITHER), Slot.ARM) == null, "Nobody's worn a Wither they haven't beaten");
            Bestiary.beat(plain.p, EntityType.WITHER); Bestiary.beat(hunter.p, EntityType.WITHER); Bestiary.beat(hunter.p, EntityType.ENDER_DRAGON);
            boolean mine = Bestiary.part(hunter.p, ShapeshiftForm.of(EntityType.WITHER), Slot.ARM) == PartKind.TENTACLE, not = Bestiary.part(plain.p, ShapeshiftForm.of(EntityType.WITHER), Slot.ARM) == null;
            P.grow(hunter.p, Slot.ARM, ShapeshiftForm.of(EntityType.WITHER), 100); P.grow(hunter.p, Slot.HEAD, ShapeshiftForm.of(EntityType.ENDER_DRAGON), 100);
            int on = P.all(hunter.p).size();
            hunter.clean();
            plain.ok(mine && not, "It's no use without the room for it: " + mine + ", " + not);
            plain.ok(on == 1, "and only ever one at a time: " + on);
        });
        plain.finish(1, () -> {});
    }

    @GameTest(template = T, batch = "shapetree.notes")
    public static void somebodyNewDoesThemGood(GameTestHelper h) {
        NewHero n = hero(h, 6, ShapeshiftSkills.FIELD_NOTES);
        n.check(() -> {
            n.p.setHealth(6);
            ShapeshiftSkills.met(n.p, ShapeshiftForm.of(EntityType.COW));
            n.ok(n.p.getHealth() == 6 + PartGeometry.NOTES_HEAL && Bestiary.knows(n.p, EntityType.COW), "Three hearts for a cow: " + n.p.getHealth());
            ShapeshiftSkills.met(n.p, ShapeshiftForm.of(EntityType.COW));
            n.ok(n.p.getHealth() == 6 + PartGeometry.NOTES_HEAL, "Not for the same one twice");
        });
        n.finish(1, () -> {});
    }

    @GameTest(template = T, batch = "shapetree.taste")
    public static void withItsHeadOnTheyEatWhatItEats(GameTestHelper h) {
        NewHero n = hero(h, 10, ShapeshiftSkills.ACQUIRED_TASTE);
        n.check(() -> {
            ItemStack bone = new ItemStack(Items.BONE), grass = new ItemStack(Items.SHORT_GRASS);
            n.ok(!ShapeshiftSkills.eats(n.p, bone), "Nobody eats bones");
            wear(n, Slot.HEAD, EntityType.WOLF);
            n.ok(ShapeshiftSkills.eats(n.p, bone) && !ShapeshiftSkills.eats(n.p, grass), "A wolf does");
            n.p.setHealth(10);
            n.p.setItemInHand(InteractionHand.MAIN_HAND, bone);
            var e = new PlayerInteractEvent.RightClickItem(n.p, InteractionHand.MAIN_HAND);
            NeoForge.EVENT_BUS.post(e);
            n.ok(e.isCanceled() && n.p.getHealth() == 12 && n.p.getMainHandItem().isEmpty(), "and it does it good: " + n.p.getHealth());
            wear(n, Slot.HEAD, EntityType.GOAT);
            n.ok(ShapeshiftSkills.eats(n.p, grass) && !ShapeshiftSkills.eats(n.p, new ItemStack(Items.BONE)), "A goat eats grass");
        });
        n.finish(1, () -> {});
    }

    @GameTest(template = T, batch = "shapetree.feather", timeoutTicks = 60)
    public static void threeThatFlyAndTheirArmsAreWings(GameTestHelper h) {
        NewHero n = hero(h, 14, ShapeshiftSkills.FEATHER);
        n.check(() -> {
            n.ok(!ShapeshiftSkills.feathered(n.p), "They've not the idea yet");
            for (EntityType<?> t : new EntityType<?>[] {EntityType.BAT, EntityType.PARROT, EntityType.BEE}) Bestiary.meet(n.p, ShapeshiftForm.of(t));
            n.ok(ShapeshiftSkills.feathered(n.p), "Three, and they have");
            n.lift(3);
            n.p.setDeltaMovement(Vec3.ZERO);
            n.ok(press(n, Move.LEGS, Press.AIR) && n.p.getDeltaMovement().y > .5, "Up: " + n.p.getDeltaMovement());
            n.ok(!LegMoves.flap(n.p), "Not two at once");
        });
        n.after(8, () -> { n.p.setOnGround(false); n.p.setDeltaMovement(Vec3.ZERO); n.ok(LegMoves.flap(n.p) && n.p.getDeltaMovement().y > .5, "The second"); });
        n.after(16, () -> { n.p.setOnGround(false); n.ok(LegMoves.flap(n.p), "and the third"); });
        n.finish(24, () -> { n.p.setOnGround(false); n.ok(!LegMoves.flap(n.p), "and that's all there are"); });
    }

    // ---- Mask

    @GameTest(template = T, batch = "shapetree.company", timeoutTicks = 60)
    public static void mixedCompanyChangesWhoeversBesideThem(GameTestHelper h) {
        NewHero n = hero(h, 10, ShapeshiftSkills.MIXED_COMPANY), f = new NewHero(h, ModAbilities.TELEKINESIS_ID, 6, true);
        n.check(() -> {
            n.ally(f);
            f.p.setPos(n.p.position().add(1.5, 0, 0));
            n.ok(ShapeshiftService.morph(n.p, EntityType.COW), n.told);
            boolean both = ShapeshiftService.form(f.p) == EntityType.COW;
            ShapeshiftService.forget(f.p);
            f.clean();
            n.ok(both, "Two cows");
        });
        n.finish(1, () -> {});
    }

    // ---- What isn't written down

    @GameTest(template = T, batch = "shapetree.hidden", timeoutTicks = 60)
    public static void aBoneForADogAndABucketForACow(GameTestHelper h) {
        NewHero n = hero(h, 6);
        NewHero f = new NewHero(h, ModAbilities.TELEKINESIS_ID, 6, true);
        n.check(() -> {
            n.ok(ShapeshiftService.morph(n.p, EntityType.WOLF), n.told);
            n.p.setShiftKeyDown(true);
            f.p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BONE));
            NeoForge.EVENT_BUS.post(new PlayerInteractEvent.EntityInteract(f.p, InteractionHand.MAIN_HAND, n.p));
            boolean dog = ShapeHidden.knows(n.p, "good_dog");
            n.p.setShiftKeyDown(false);
            boolean cow = ShapeshiftService.morph(n.p, EntityType.COW);
            f.p.addEffect(new MobEffectInstance(MobEffects.POISON, 200));
            f.p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BUCKET));
            NeoForge.EVENT_BUS.post(new PlayerInteractEvent.EntityInteract(f.p, InteractionHand.MAIN_HAND, n.p));
            boolean well = !f.p.hasEffect(MobEffects.POISON);
            f.clean();
            n.ok(dog, "Good Dog");
            n.ok(cow && ShapeHidden.knows(n.p, "milk_round") && well, "Milk Round, and it's cured whatever they had");
        });
        n.finish(1, () -> {});
    }

    @GameTest(template = T, batch = "shapetree.hidden")
    public static void tenShapesInAMinuteAndTheyveNoFaceAtAll(GameTestHelper h) {
        NewHero n = hero(h, 6);
        n.check(() -> {
            for (int i = 0; i < 10; i++) n.ok(ShapeshiftService.morph(n.p, i % 2 == 0 ? EntityType.COW : EntityType.PIG), "Number " + i + ": " + n.told);
            n.ok(!ShapeHidden.blank(n.p), "Not yet");
            ShapeshiftService.revert(n.p);
            n.ok(ShapeHidden.blank(n.p) && ShapeHidden.knows(n.p, "blank"), "Blank");
        });
        n.finish(1, () -> {});
    }

    @GameTest(template = T, batch = "shapetree.hidden")
    public static void aCatHasEightLeft(GameTestHelper h) {
        NewHero n = hero(h, 6);
        n.check(() -> {
            n.ok(ShapeshiftService.morph(n.p, EntityType.CAT), n.told);
            n.p.causeFallDamage(70, 1, n.p.damageSources().fall());
            n.ok(n.p.isAlive() && ShapeHidden.knows(n.p, "eight_left"), "Sixty blocks, and it walks off");
            ShapeshiftService.revert(n.p);
            n.p.setHealth(n.p.getMaxHealth());
            n.p.invulnerableTime = 0;
            n.p.hurt(n.p.damageSources().fall(), 12);
            n.ok(n.p.getHealth() == n.p.getMaxHealth(), "and it's still got the knack, in its own shape");
        });
        n.finish(1, () -> {});
    }
}

package com.jayptucker.heroesevolved.regeneration;

import com.jayptucker.heroesevolved.ability.AbilityUseResult;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.regeneration.Growth.Part;
import com.jayptucker.heroesevolved.regeneration.RegenMoves.Move;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Regeneration on the kit: what breaks them grows back ready for it, and what's grown is what they hit with. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class RegenReworkGameTests {
    private static final String T = "rewind_empty";
    private static final Growths G = Growths.GROWTHS;
    private static NewHero hero(GameTestHelper h, int level, String... nodes) { return new NewHero(h, ModAbilities.REGENERATION_ID, level, nodes); }
    private static void near(NewHero n, double is, double want, double slack, String what) { n.ok(Math.abs(is - want) <= slack, what + ": " + is + ", not " + want); }
    private static boolean press(NewHero n, Move move, Press how) { return RegenMoves.press(n.p, move, how); }
    /** Kept hold of from now on. */
    private static boolean hold(NewHero n, Move move, Press how) { Press.down(n.p, move.key); return press(n, move, how); }
    /** Somebody to look after, with forty health, thirty of it gone. */
    private static LivingEntity friend(NewHero n, double x, double z) {
        Mob cow = EntityType.COW.create(n.h.getLevel());
        cow.setNoAi(true);
        cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(40);
        cow.setHealth(10);
        cow.moveTo(n.p.getX() + x, n.p.getY(), n.p.getZ() + z, 180, 0);
        return n.add(cow);
    }
    private static float blow(LivingEntity t, LivingEntity by, float amount) {
        float was = t.getHealth();
        t.invulnerableTime = 0;
        t.hurt(t.damageSources().mobAttack(by), amount);
        return was - t.getHealth();
    }
    private static LivingEntity armed(NewHero n, double x, double z) {
        Mob foe = n.foe(x, z, true);
        foe.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        return foe;
    }
    private static void whole(NewHero n) { n.p.setHealth(n.p.getMaxHealth()); }

    // ---- The rule

    @GameTest(template = T, batch = "regenwork.rule", timeoutTicks = 80)
    public static void whatBreaksThemGrowsBackReadyForIt(GameTestHelper h) {
        NewHero n = hero(h, 10);
        LivingEntity[] foe = new LivingEntity[1];
        float[] first = new float[1];
        n.check(() -> {
            foe[0] = armed(n, 0, 2);
            first[0] = blow(n.p, foe[0], 6);
            near(n, first[0], 6, .01, "The first is all of it");
            n.ok(G.open(n.p, Part.BODY) && G.grown(n.p) == 0, "It's open, where it hit them, and nothing's grown yet");
        });
        n.finish(RegenGeometry.CLOSES + 4, () -> {
            n.ok(G.on(n.p, Part.BODY).equals(java.util.List.of(Growth.PLATE)), "Two seconds, and a blade's grown plate: " + G.on(n.p, Part.BODY));
            whole(n);
            near(n, blow(n.p, foe[0], 6), 4, .01, "The same again is a third less");
            G.grow(n.p, Part.RIGHT_ARM, Growth.PLATE); G.grow(n.p, Part.LEFT_ARM, Growth.PLATE);
            whole(n);
            near(n, blow(n.p, foe[0], 6), 2, .01, "On three parts it's a third of it");
            whole(n);
            n.p.invulnerableTime = 0;
            n.p.hurt(n.p.damageSources().onFire(), 3);
            near(n, n.p.getMaxHealth() - n.p.getHealth(), 3, .01, "and it does nothing about fire");
        });
    }

    @GameTest(template = T, batch = "regenwork.kinds")
    public static void eachHarmGrowsAThingOfItsOwn(GameTestHelper h) {
        NewHero n = hero(h, 1);
        n.check(() -> {
            var d = n.p.damageSources();
            LivingEntity blade = armed(n, 0, 2), fist = n.foe(1, 2, true);
            fist.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            Arrow arrow = n.arrow(blade, new Vec3(0, 1, 4), Vec3.ZERO);
            n.ok(Growth.of(d.lava()) == Growth.CHAR && Growth.of(d.lightningBolt()) == Growth.CHAR, "Fire and lightning are char");
            n.ok(Growth.of(d.mobAttack(blade)) == Growth.PLATE, "A blade is plate");
            n.ok(Growth.of(d.fall()) == Growth.BONE && Growth.of(d.explosion(null, null)) == Growth.BONE, "A fall and a blast are bone");
            n.ok(Growth.of(d.arrow(arrow, blade)) == Growth.BARBS && Growth.of(d.cactus()) == Growth.BARBS, "What sticks in them is barbs");
            n.ok(Growth.of(d.magic()) == Growth.BITTER, "Poison and magic are bitter");
            n.ok(Growth.of(d.drown()) == null && Growth.of(d.starve()) == null && Growth.of(d.freeze()) == null, "Air, food and warmth leave nothing to grow from");
        });
        n.finish(1, () -> {});
    }

    @GameTest(template = T, batch = "regenwork.small")
    public static void aLotOfLittleOnesAreOneRealOne(GameTestHelper h) {
        NewHero n = hero(h, 10);
        n.check(() -> {
            LivingEntity foe = armed(n, 0, 2);
            blow(n.p, foe, 2);
            n.ok(!G.openAnywhere(n.p), "A heart's worth is a scratch");
            blow(n.p, foe, 2);
            n.ok(G.openAnywhere(n.p), "Two of them in the same place aren't");
        });
        n.finish(1, () -> {});
    }

    @GameTest(template = T, batch = "regenwork.room")
    public static void thereIsOnlySoMuchRoomAndTheOldestFallsOff(GameTestHelper h) {
        NewHero n = hero(h, 1);
        n.check(() -> { G.grow(n.p, Part.BODY, Growth.CHAR); n.ok(G.capacity(n.p) == 2, "Room for two at first"); });
        n.after(3, () -> G.grow(n.p, Part.RIGHT_ARM, Growth.BONE));
        n.finish(6, () -> {
            G.grow(n.p, Part.LEFT_ARM, Growth.BARBS);
            n.ok(G.grown(n.p) == 2 && G.on(n.p, Part.BODY).isEmpty(), "A third, and the first falls off");
            n.ok(G.newest(n.p) == Part.LEFT_ARM, "The newest is the one they've just grown");
            n.ok(RegenGeometry.room(10) == 4 && RegenGeometry.room(20) == 5, "Four from Level 10, and all five from 20");
        });
    }

    @GameTest(template = T, batch = "regenwork.sheds")
    public static void leftAloneItSheds(GameTestHelper h) {
        NewHero n = hero(h, 10), callus = hero(h, 10, RegenSkills.CALLUS);
        n.check(() -> {
            for (NewHero o : new NewHero[]{n, callus}) { G.grow(o.p, Part.BODY, Growth.BONE); G.body(o.p).hurt = Reserve.now(o.p) - RegenGeometry.SHEDS; }
        });
        n.finish(8, () -> {
            boolean off = G.grown(n.p) == 0, on = G.grown(callus.p) == 1;
            callus.clean();
            n.ok(off, "Ten seconds without being hurt, and it's off");
            n.ok(on, "Callus: thirty");
        });
    }

    // ---- Rapid Mending

    @GameTest(template = T, batch = "regenwork.mend", timeoutTicks = 80)
    public static void rapidMendingShutsItAllNow(GameTestHelper h) {
        NewHero n = hero(h, 10);
        n.check(() -> {
            n.p.setHealth(4);
            G.open(n.p, Part.RIGHT_ARM, Growth.PLATE);
            n.ok(hold(n, Move.MEND, Press.TAP), "It goes");
            near(n, n.p.getHealth(), 10, .01, "Three hearts");
            n.ok(G.on(n.p, Part.RIGHT_ARM).contains(Growth.PLATE), "and what was open is in");
        });
        n.finish(Press.HOLD + 32, () -> {
            n.ok(n.p.getHealth() >= 12.9, "Held, it goes on: " + n.p.getHealth());
            RegenMoves.release(n.p, Move.MEND);
        });
    }

    @GameTest(template = T, batch = "regenwork.limp")
    public static void limpAndBothLegsComeUpBone(GameTestHelper h) {
        NewHero n = hero(h, 10);
        n.check(() -> {
            n.lift(6);
            n.ok(press(n, Move.MEND, Press.AIR), "They go limp");
            n.p.causeFallDamage(10, 1, n.p.damageSources().fall());
            n.ok(G.has(n.p, Part.RIGHT_LEG, Growth.BONE) && G.has(n.p, Part.LEFT_LEG, Growth.BONE), "Both legs, there and then: " + G.parts(n.p));
            n.ok(n.p.hasEffect(MobEffects.MOVEMENT_SPEED) || NewHero.hurt(n.p) <= 4, "and it's half a fall: " + NewHero.hurt(n.p));
        });
        n.finish(1, () -> {});
    }

    @GameTest(template = T, batch = "regenwork.loose")
    public static void tornLooseOfAWebAndAGrip(GameTestHelper h) {
        NewHero n = hero(h, 10), other = new NewHero(h, ModAbilities.REGENERATION_ID, 1);
        BlockPos at = n.p.blockPosition();
        n.check(() -> {
            h.getLevel().setBlockAndUpdate(at, Blocks.COBWEB.defaultBlockState());
            Captives.hold(other.p, n.p, Captives.How.ROOTED, 100);
            n.ok(Captives.bound(n.p), "Held");
            n.ok(press(n, Move.MEND, Press.SPRINT), "They go");
            boolean web = h.getLevel().getBlockState(at).is(Blocks.COBWEB);
            h.getLevel().setBlockAndUpdate(at, Blocks.AIR.defaultBlockState());
            other.clean();
            n.ok(!web && !Captives.bound(n.p), "Out of both, web torn: " + !web);
        });
        n.finish(1, () -> {});
    }

    @GameTest(template = T, batch = "regenwork.out")
    public static void arrowsAreKeptAndPoisonIsnt(GameTestHelper h) {
        NewHero n = hero(h, 10);
        n.check(() -> {
            n.p.setArrowCount(3);
            n.p.addEffect(new MobEffectInstance(MobEffects.POISON, 200));
            n.ok(press(n, Move.MEND, Press.SNEAK), "Out it comes");
            n.ok(n.p.getArrowCount() == 0 && n.p.getInventory().countItem(Items.ARROW) == 3, "The arrows are theirs: " + n.p.getInventory().countItem(Items.ARROW));
            n.ok(!n.p.hasEffect(MobEffects.POISON), "and the poison's gone");
        });
        n.finish(1, () -> {});
    }

    @GameTest(template = T, batch = "regenwork.snap")
    public static void cleanBreakThrowsWhatHasJustGrown(GameTestHelper h) {
        NewHero n = hero(h, 10, RegenSkills.CLEAN_BREAK);
        LivingEntity[] foe = new LivingEntity[1];
        n.check(() -> {
            foe[0] = n.foe(0, 7, true);
            n.look(RegenMoves.middle(foe[0]));
            n.ok(!Mends.snap(n.p), "Nothing to snap off yet");
            G.open(n.p, Part.RIGHT_ARM, Growth.CHAR);
            press(n, Move.MEND, Press.TAP);
            n.ok(Mends.snap(n.p) && G.grown(n.p) == 0, "Again, and it's off");
        });
        n.finish(8, () -> n.ok(NewHero.hurt(foe[0]) > 5 && foe[0].isOnFire(), "It does what it does over there: " + NewHero.hurt(foe[0])));
    }

    // ---- Blood Gift

    @GameTest(template = T, batch = "regenwork.gift")
    public static void bloodGiftReachesThemAndCostsThemSome(GameTestHelper h) {
        NewHero n = hero(h, 10);
        LivingEntity[] cow = new LivingEntity[1];
        n.check(() -> {
            cow[0] = friend(n, 0, 6);
            n.look(RegenMoves.middle(cow[0]));
            G.grow(n.p, Part.RIGHT_ARM, Growth.BONE);
            n.ok(hold(n, Move.GIFT, Press.TAP), "It goes");
            near(n, NewHero.hurt(n.p), 3, .01, "A heart and a half of theirs");
        });
        n.finish(Press.HOLD + 2, () -> {
            near(n, cow[0].getHealth(), 16, .01, "Three hearts to them");
            n.ok(Gifts.lent(cow[0]) != null && Gifts.lent(cow[0]).of().contains(Growth.BONE), "Held, their newest growth goes with it");
        });
    }

    @GameTest(template = T, batch = "regenwork.passes", timeoutTicks = 80)
    public static void passItOnRunsToWhoeverIsHurtWorstAndHome(GameTestHelper h) {
        NewHero n = hero(h, 10, RegenSkills.PASS_IT_ON);
        LivingEntity[] cow = new LivingEntity[3];
        n.check(() -> {
            cow[0] = friend(n, 0, 4); cow[1] = friend(n, 2.5, 6); cow[2] = friend(n, -2.5, 6);
            cow[1].setHealth(3);
            n.look(RegenMoves.middle(cow[0]));
            press(n, Move.GIFT, Press.TAP);
        });
        n.after(RegenGeometry.GIFT_RUN + RegenGeometry.JUMPS_TICKS + 3, () -> n.ok(cow[1].getHealth() > 3 && cow[2].getHealth() == 10, "The worse one first: " + cow[1].getHealth() + ", " + cow[2].getHealth()));
        n.finish(50, () -> {
            n.ok(cow[2].getHealth() > 10, "Then the other: " + cow[2].getHealth());
            near(n, NewHero.hurt(n.p), 0, .01, "and what's left comes home");
        });
    }

    @GameTest(template = T, batch = "regenwork.rain")
    public static void itRainsOnWhoeverIsUnderThem(GameTestHelper h) {
        NewHero n = hero(h, 10);
        LivingEntity[] t = new LivingEntity[2];
        n.check(() -> {
            t[0] = friend(n, 1, 1);
            Mob dead = EntityType.HUSK.create(h.getLevel());
            dead.setNoAi(true); dead.moveTo(n.p.getX() - 1, n.p.getY(), n.p.getZ() + 1, 0, 0);
            t[1] = n.add(dead);
            n.lift(3);
            n.ok(press(n, Move.GIFT, Press.AIR), "It rains");
        });
        n.finish(14, () -> { n.ok(t[0].getHealth() >= 14, "It mends one: " + t[0].getHealth()); n.ok(NewHero.hurt(t[1]) > 2 && t[1].isOnFire(), "and burns the other: " + NewHero.hurt(t[1])); });
    }

    @GameTest(template = T, batch = "regenwork.slap")
    public static void slappedHandsRunFaster(GameTestHelper h) {
        NewHero n = hero(h, 10);
        LivingEntity[] cow = new LivingEntity[1];
        n.check(() -> { cow[0] = friend(n, 1.4, 1); press(n, Move.GIFT, Press.SPRINT); });
        n.finish(4, () -> n.ok(cow[0].hasEffect(MobEffects.MOVEMENT_SPEED) && n.p.hasEffect(MobEffects.MOVEMENT_SPEED) && cow[0].getHealth() == 14, "Both of them, and two hearts"));
    }

    @GameTest(template = T, batch = "regenwork.bottle")
    public static void aBottleOfItIsADrinkOfHealing(GameTestHelper h) {
        NewHero n = hero(h, 10);
        n.check(() -> {
            n.ok(!Gifts.canUse(n.p, Press.SNEAK), "Not without a bottle");
            n.p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.GLASS_BOTTLE));
            n.ok(Gifts.canUse(n.p, Press.SNEAK) && press(n, Move.GIFT, Press.SNEAK), "It's filled");
            n.ok(n.p.getInventory().countItem(Items.POTION) == 1 && n.p.getOffhandItem().isEmpty(), "One bottle, one drink");
        });
        n.finish(1, () -> {});
    }

    // ---- Hit With It

    @GameTest(template = T, batch = "regenwork.hit")
    public static void whatTheyHitWithIsWhatHasGrown(GameTestHelper h) {
        NewHero n = hero(h, 10);
        LivingEntity[] foe = new LivingEntity[1];
        n.check(() -> { foe[0] = n.foe(0, 2.5, true); n.look(RegenMoves.middle(foe[0])); n.ok(press(n, Move.STRIKE, Press.TAP), "A fist"); });
        float[] fist = new float[1];
        n.after(RegenGeometry.HIT + 1, () -> {
            fist[0] = NewHero.hurt(foe[0]);
            near(n, fist[0], RegenMoves.power(n.p) * .6, .1, "With nothing grown it's only a fist");
            G.grow(n.p, Part.RIGHT_ARM, Growth.CHAR);
        });
        n.after(20, () -> { foe[0].invulnerableTime = 0; press(n, Move.STRIKE, Press.TAP); });
        n.finish(20 + RegenGeometry.HIT + 1, () -> {
            near(n, NewHero.hurt(foe[0]) - fist[0], RegenMoves.power(n.p), .1, "With something on it, all of it");
            n.ok(foe[0].isOnFire(), "and a charred arm sets them alight");
        });
    }

    @GameTest(template = T, batch = "regenwork.allofit", timeoutTicks = 80)
    public static void heldItIsOneAfterAnother(GameTestHelper h) {
        NewHero n = hero(h, 20);
        LivingEntity[] foe = new LivingEntity[1];
        n.check(() -> {
            foe[0] = n.foe(0, 2.5, true); n.look(RegenMoves.middle(foe[0]));
            for (Part part : Part.ALL) G.grow(n.p, part, Growth.BITTER);
            hold(n, Move.STRIKE, Press.TAP);
        });
        n.finish(RegenGeometry.HIT + 4 * RegenGeometry.EACH + 3, () -> {
            n.ok(NewHero.hurt(foe[0]) >= RegenMoves.power(n.p) * 3.6, "All five of them, the four after the first at seven tenths: " + NewHero.hurt(foe[0]));
            n.ok(foe[0].hasEffect(MobEffects.POISON), "and they're poisoned");
        });
    }

    @GameTest(template = T, batch = "regenwork.slam")
    public static void theFurtherDownTheWider(GameTestHelper h) {
        NewHero n = hero(h, 10);
        n.check(() -> {
            LivingEntity by = n.foe(0, 3, true), far = n.foe(4.4, 0, true);
            G.grow(n.p, Part.RIGHT_LEG, Growth.PLATE);
            Strikes.land(n.p, 3);
            float near = NewHero.hurt(by);
            n.ok(near > 5 && NewHero.hurt(far) == 0, "Three blocks down, it's under four wide: " + near + ", " + NewHero.hurt(far));
            by.invulnerableTime = 0;
            Strikes.land(n.p, 12);
            n.ok(NewHero.hurt(far) > 0 && NewHero.hurt(by) - near > near, "Twelve, it's six, and harder");
        });
        n.finish(1, () -> {});
    }

    @GameTest(template = T, batch = "regenwork.plant")
    public static void plantedNothingMovesThemAndShotsEndInThem(GameTestHelper h) {
        NewHero n = hero(h, 10);
        LivingEntity[] foe = new LivingEntity[1];
        n.check(() -> { foe[0] = n.foe(0, 1.6, true); hold(n, Move.STRIKE, Press.SNEAK); });
        n.finish(8, () -> {
            n.ok(RegenMoves.planted(n.p) && RegenBody.stands(n.p), "They're planted");
            n.ok(foe[0].getDeltaMovement().z > 0 || foe[0].getZ() > n.p.getZ() + 1.6, "and nobody gets past them");
        });
    }

    @GameTest(template = T, batch = "regenwork.broken")
    public static void everythingThroughOneHandBreaksIt(GameTestHelper h) {
        NewHero n = hero(h, 10);
        n.check(() -> {
            LivingEntity foe = n.foe(0, 2.5, true);
            n.look(RegenMoves.middle(foe));
            n.ok(press(n, Move.STRIKE, Press.DODGE), "It goes");
            near(n, NewHero.hurt(foe), RegenMoves.power(n.p) * 1.9, .1, "Nearly twice a blow");
            n.ok(BodyService.missing(n.p, BodyService.Limb.RIGHT_ARM), "The hand doesn't survive it");
            n.ok(!BodyService.canUseHand(n.p, InteractionHand.MAIN_HAND), "so there's nothing to hold with");
        });
        n.finish(1, () -> {});
    }

    // ---- Blood Bond

    @GameTest(template = T, batch = "regenwork.bond")
    public static void theNextWoundIsTheirs(GameTestHelper h) {
        NewHero n = hero(h, 10);
        LivingEntity[] t = new LivingEntity[2];
        n.check(() -> { t[0] = friend(n, 0, 5); t[1] = armed(n, 3, 5); n.look(RegenMoves.middle(t[0])); press(n, Move.BOND, Press.TAP); });
        n.finish(Press.HOLD + 2, () -> {
            near(n, blow(t[0], t[1], 6), 0, .01, "Nothing gets to them");
            near(n, NewHero.hurt(n.p), 6, .01, "It got to somebody else");
            n.ok(G.openAnywhere(n.p), "who can use it");
            near(n, blow(t[0], t[1], 6), 6, .01, "One wound, though");
            n.ok(Bonds.canUse(n.p, Press.SNEAK) && press(n, Move.BOND, Press.SNEAK), "And what they took");
            near(n, t[0].getHealth(), 10, .01, "goes back as health");
            n.ok(!Bonds.canUse(n.p, Press.SNEAK), "once");
        });
    }

    @GameTest(template = T, batch = "regenwork.ring", timeoutTicks = 60)
    public static void heldItIsEverybody(GameTestHelper h) {
        NewHero n = hero(h, 15);
        LivingEntity[] t = new LivingEntity[3];
        n.check(() -> { t[0] = friend(n, 0, 4); t[1] = friend(n, -3, 2); t[2] = armed(n, 3, 5); hold(n, Move.BOND, Press.TAP); });
        n.finish(Press.HOLD + 2, () -> {
            n.ok(Bonds.ringing(n.p), "It's round all of them");
            near(n, blow(t[0], t[2], 6), 4, .01, "A third of it isn't theirs any more");
            near(n, NewHero.hurt(n.p), 2, .01, "It's this one's");
        });
    }

    @GameTest(template = T, batch = "regenwork.shares", timeoutTicks = 60)
    public static void allMineTakesItAllAndFairSharesSplitsIt(GameTestHelper h) {
        NewHero n = hero(h, 15, RegenSkills.ALL_MINE), m = hero(h, 15, RegenSkills.FAIR_SHARES);
        LivingEntity[] t = new LivingEntity[3];
        n.check(() -> { t[0] = friend(n, 0, 4); t[1] = friend(n, -3, 2); t[2] = armed(n, 3, 5); hold(n, Move.BOND, Press.TAP); });
        n.after(Press.HOLD + 2, () -> {
            near(n, blow(t[0], t[2], 6), 0, .01, "All of it");
            near(n, NewHero.hurt(n.p), 6, .01, "is theirs");
            n.ok(Part.ALL.length - java.util.Arrays.stream(Part.ALL).filter(part -> !G.open(n.p, part)).count() == 2, "on two parts at once");
            Casts.stop(n.p, Bonds.Ring.class);
            hold(m, Move.BOND, Press.TAP);
        });
        n.finish(2 * Press.HOLD + 6, () -> {
            float a = blow(t[0], t[2], 9), b = NewHero.hurt(m.p), c = 10 - t[1].getHealth();
            m.clean();
            near(n, a, 3, .01, "Three of them in it: a third each");
            near(n, b, 3, .01, "for the one with the power");
            near(n, c, 3, .01, "and for the other friend");
        });
    }

    @GameTest(template = T, batch = "regenwork.same")
    public static void theSameToYou(GameTestHelper h) {
        NewHero n = hero(h, 10);
        LivingEntity[] foe = new LivingEntity[1];
        n.check(() -> { foe[0] = armed(n, 0, 2.5); blow(n.p, foe[0], 9); Press.dodge(n.p, foe[0]); n.ok(press(n, Move.BOND, Press.DODGE), "It goes back"); });
        n.finish(6, () -> n.ok(NewHero.hurt(foe[0]) >= 18, "Twice what they did, and it's plate: " + NewHero.hurt(foe[0])));
    }

    @GameTest(template = T, batch = "regenwork.shared")
    public static void sharedBloodTakesAThird(GameTestHelper h) {
        NewHero n = hero(h, 10, RegenSkills.SHARED_BLOOD, "regeneration_0_1");
        n.check(() -> {
            LivingEntity cow = friend(n, 0, 3), foe = armed(n, 3, 3);
            n.look(RegenMoves.middle(cow));
            n.ok(RegenSkills.bloodletting(n.p), "A palmful");
            near(n, cow.getHealth(), 10 + 4 + RegenMoves.tier(n.p), .01, "mends them");
            near(n, NewHero.hurt(n.p), 2, .01, "and costs a heart");
            near(n, blow(cow, foe, 6), 4, .01, "And for six seconds a third of what hurts them");
            near(n, NewHero.hurt(n.p), 4, .01, "comes to whoever healed them");
        });
        n.finish(1, () -> {});
    }

    // ---- Second Life

    @GameTest(template = T, batch = "regenwork.ward")
    public static void secondLifeCatchesOneKillingBlow(GameTestHelper h) {
        NewHero n = hero(h, 15);
        LivingEntity[] cow = new LivingEntity[1];
        n.check(() -> { cow[0] = friend(n, 0, 4); n.look(RegenMoves.middle(cow[0])); n.ok(Lives.canUse(n.p, Press.TAP) && press(n, Move.LIFE, Press.TAP), "It goes in"); });
        n.finish(Press.HOLD + 2, () -> {
            n.ok(RegenerationService.hasSecondLife(cow[0]), "They have it for a minute");
            cow[0].hurt(h.getLevel().damageSources().generic(), 100);
            n.ok(cow[0].isAlive() && cow[0].getHealth() > 0, "The first killing blow leaves them standing");
            cow[0].invulnerableTime = 0;
            cow[0].hurt(h.getLevel().damageSources().generic(), 100);
            n.ok(!cow[0].isAlive(), "Only once");
        });
    }

    @GameTest(template = T, batch = "regenwork.dead")
    public static void nothingHuntsTheDead(GameTestHelper h) {
        NewHero n = hero(h, 15);
        n.check(() -> {
            Mob foe = n.foe(0, 3, true);
            foe.setTarget(n.p);
            n.ok(press(n, Move.LIFE, Press.AIR) && RegenSkills.feigning(n.p) && foe.getTarget() == null, "It thinks they're dead");
            foe.setTarget(n.p);
            n.ok(foe.getTarget() == null, "and goes on thinking it");
            n.ok(RegenMoves.followUp(new com.jayptucker.heroesevolved.ability.AbilityUseContext(n.p, ModAbilities.REGENERATION_ID, 5, false), Move.LIFE) && !RegenSkills.feigning(n.p), "Again, and they're up");
            n.ok(RegenSkills.ambushing(n.p), "with the first blow theirs");
            n.p.attack(foe);
            n.ok(!RegenSkills.ambushing(n.p), "and only the first");
        });
        n.finish(1, () -> {});
    }

    @GameTest(template = T, batch = "regenwork.skin")
    public static void theSkinTheyLeaveIsWhatIsHunted(GameTestHelper h) {
        NewHero n = hero(h, 15);
        n.check(() -> {
            Mob foe = n.foe(0, 4, true);
            foe.setTarget(n.p);
            n.ok(press(n, Move.LIFE, Press.SPRINT), "Out of it");
            n.ok(foe.getTarget() != null && foe.getTarget() != n.p, "It's after what they left: " + foe.getTarget());
        });
        n.finish(3, () -> {});
    }

    @GameTest(template = T, batch = "regenwork.arm")
    public static void theArmTheyLeaveHoldsOn(GameTestHelper h) {
        NewHero n = hero(h, 15);
        n.check(() -> {
            LivingEntity foe = n.foe(0, 2, true);
            n.ok(Lives.canUse(n.p, Press.SNEAK) && press(n, Move.LIFE, Press.SNEAK), "Off it comes");
            n.ok(Captives.bound(foe) && BodyService.missing(n.p, BodyService.Limb.LEFT_ARM), "and it's got them by the ankle");
            n.ok(!Lives.canUse(n.p, Press.SNEAK), "They've only the one");
        });
        n.finish(1, () -> {});
    }

    // ---- The tree

    @GameTest(template = T, batch = "regenwork.nodes")
    public static void whatTheTreeAddsToTheRule(GameTestHelper h) {
        NewHero n = hero(h, 20, RegenSkills.PERFECT_ADAPTATION), belt = hero(h, 20, RegenSkills.BELT_AND_BRACES), mixed = hero(h, 20, RegenSkills.MIXED_BLESSING), wild = hero(h, 20, RegenSkills.RECKLESS_ABANDON);
        try {
            n.check(() -> {
                LivingEntity foe = armed(n, 0, 2.5);
                for (Part part : Part.ALL) if (part != Part.BODY) G.grow(n.p, part, Growth.PLATE);
                near(n, blow(n.p, foe, 9), 0, .001, "Perfect Adaptation: four of the same, and it can't touch them");
                blow(belt.p, foe, 6);
                n.ok(java.util.Arrays.stream(Part.ALL).filter(part -> G.open(belt.p, part)).count() == 1 && G.open(belt.p, Part.BODY)
                        || java.util.Arrays.stream(Part.ALL).filter(part -> G.open(belt.p, part)).count() == 2, "Belt and Braces: one wound, two parts, if there's a pair to it");
                G.grow(mixed.p, Part.RIGHT_ARM, Growth.CHAR); G.grow(mixed.p, Part.RIGHT_ARM, Growth.BARBS);
                n.ok(G.on(mixed.p, Part.RIGHT_ARM).size() == 2, "Mixed Blessing: both");
                G.grow(wild.p, Part.RIGHT_ARM, Growth.BITTER);
                RegenMoves.blow(wild.p, foe, Part.RIGHT_ARM, 4, new Vec3(0, 0, 1));
                near(n, NewHero.hurt(foe), 6, .1, "Reckless Abandon: half as hard again, just after it's grown");
            });
        } finally { belt.clean(); mixed.clean(); wild.clean(); }
        n.finish(1, () -> {});
    }

    @GameTest(template = T, batch = "regenwork.rush")
    public static void adrenalRushTurnsItAllToHeart(GameTestHelper h) {
        NewHero n = hero(h, 20, "regeneration_1_1");
        n.check(() -> {
            n.ok(!RegenSkills.canUse(n.p, "1_1"), "Nothing to shed");
            for (Part part : Part.ALL) G.grow(n.p, part, Growth.CHAR);
            n.p.setHealth(4);
            n.ok(n.press("regeneration_1_1") == AbilityUseResult.SUCCESS && G.grown(n.p) == 0, "Off it comes: " + n.told);
            near(n, n.p.getHealth(), 14, .01, "A heart for each");
            n.ok(n.p.hasEffect(MobEffects.MOVEMENT_SPEED), "and the legs of it");
        });
        n.finish(1, () -> {});
    }

    @GameTest(template = T, batch = "regenwork.takes")
    public static void otherPeoplesWoundsAndCursesAreTheirs(GameTestHelper h) {
        NewHero n = hero(h, 20, "regeneration_take_the_wound", "regeneration_give_it_here", "regeneration_revive");
        LivingEntity[] cow = new LivingEntity[1];
        n.check(() -> {
            cow[0] = friend(n, 0, 2.5);
            n.look(RegenMoves.middle(cow[0]));
            n.ok(n.press("regeneration_take_the_wound") == AbilityUseResult.SUCCESS, "A palm on it: " + n.told);
            near(n, cow[0].getHealth(), 18, .01, "Four hearts of it");
            n.ok(NewHero.hurt(n.p) > 3 && G.openAnywhere(n.p), "are theirs now, and growing");
            whole(n);
            cow[0].igniteForSeconds(5);
            cow[0].addEffect(new MobEffectInstance(MobEffects.WITHER, 200));
            n.ok(n.press("regeneration_give_it_here") == AbilityUseResult.SUCCESS, "Give it here: " + n.told);
            n.ok(!cow[0].isOnFire() && !cow[0].hasEffect(MobEffects.WITHER), "Clean");
            cow[0].setHealth(5);
            n.ok(n.press("regeneration_revive") == AbilityUseResult.SUCCESS, "And push: " + n.told);
            near(n, cow[0].getHealth(), 26, .01, "Well over half");
        });
        n.finish(RegenGeometry.JUMPS_TICKS + 2, () -> n.ok(NewHero.hurt(n.p) > 3 && G.open(n.p, Part.BODY), "What was on them has jumped"));
    }

    @GameTest(template = T, batch = "regenwork.lends")
    public static void aThrownArmPullsALever(GameTestHelper h) {
        NewHero n = hero(h, 20, "regeneration_lend_a_hand");
        BlockPos at = n.p.blockPosition().offset(0, 0, 6);
        n.check(() -> {
            h.getLevel().setBlockAndUpdate(at, Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.FLOOR));
            n.look(Vec3.atLowerCornerWithOffset(at, .5, .2, .5));
            n.ok(n.press("regeneration_lend_a_hand") == AbilityUseResult.SUCCESS, "There it goes: " + n.told);
            n.ok(BodyService.missing(n.p, BodyService.Limb.LEFT_ARM), "It's theirs, so it's off");
        });
        n.finish(10, () -> {
            var s = h.getLevel().getBlockState(at);
            h.getLevel().setBlockAndUpdate(at, Blocks.AIR.defaultBlockState());
            n.ok(s.is(Blocks.LEVER) && s.getValue(LeverBlock.POWERED), "It's pulled it: " + s);
        });
    }

    @GameTest(template = T, batch = "regenwork.martyr")
    public static void theMartyrGoesDownInstead(GameTestHelper h) {
        NewHero n = new NewHero(h, ModAbilities.REGENERATION_ID, 20, true, RegenSkills.MARTYR);
        n.check(() -> {
            Mob cow = EntityType.VILLAGER.create(h.getLevel());
            cow.setNoAi(true); cow.moveTo(n.p.getX(), n.p.getY(), n.p.getZ() + 4, 180, 0);
            n.add(cow);
            cow.hurt(h.getLevel().damageSources().generic(), 100);
            n.ok(cow.isAlive() && cow.getHealth() > 0 && BodyService.isDowned(n.p), "They're up, and somebody else isn't");
            BodyService.revive(n.p);
            cow.invulnerableTime = 0;
            cow.hurt(h.getLevel().damageSources().generic(), 100);
            n.ok(!cow.isAlive(), "Once every two minutes");
        });
        n.finish(1, () -> {});
    }

    // ---- Every Scar

    @GameTest(template = T, batch = "regenwork.scars")
    public static void everyScarIsAllOfThemAndThenNone(GameTestHelper h) {
        NewHero n = hero(h, 10);
        n.check(() -> {
            LivingEntity foe = armed(n, 0, 2.5);
            for (int i = 0; i < RegenGeometry.GLOWS; i++) { whole(n); blow(n.p, foe, 4); }
            n.ok(G.ready(n.p), "Eight real wounds, and it's ready: " + G.pool(n.p).glow);
            G.shed(n.p);
            whole(n);
            n.ok(G.surge(n.p, false) && G.on(n.p, Part.BODY).size() == Growth.ALL.length, "All of them, on all of them");
            near(n, blow(n.p, foe, 9), 3, .01, "A third of whatever it is");
            G.endSurge(n.p);
            n.ok(G.spent(n.p) && G.grown(n.p) == 0, "Then they're pink");
            whole(n);
            near(n, blow(n.p, foe, 4), 6, .01, "and everything's half as bad again");
            n.ok(!G.openAnywhere(n.p), "Nothing grows on that");
        });
        n.finish(1, () -> {});
    }

    // ---- What nobody's told them

    @GameTest(template = T, batch = "regenwork.hidden")
    public static void tenArrowsComeOutAllAtOnce(GameTestHelper h) {
        NewHero n = hero(h, 10);
        n.check(() -> {
            LivingEntity foe = n.foe(0, 5, true);
            n.p.setArrowCount(10);
            press(n, Move.MEND, Press.SNEAK);
            near(n, NewHero.hurt(foe), 5, .1, "Pincushion: whoever's about gets one");
            n.p.invulnerableTime = 0;
            n.p.hurt(n.p.damageSources().lightningBolt(), 4);
            foe.invulnerableTime = 0;
            float was = NewHero.hurt(foe);
            RegenMoves.blow(n.p, foe, java.util.List.of(), 2, new Vec3(0, 0, 1));
            n.p.attack(foe);
            n.ok(NewHero.hurt(foe) - was >= 9, "Struck Twice: the next one lets it out: " + (NewHero.hurt(foe) - was));
        });
        n.finish(1, () -> {});
    }

    // ---- In Harm's Way, a little off
    @GameTest(template = T, batch = "regenwork.harm")
    public static void runningAtAFriendNeedsNoSteadyAim(GameTestHelper h) {
        NewHero n = hero(h, 10);
        n.check(() -> {
            LivingEntity cow = friend(n, .9, 6);
            n.p.setYRot(0); n.p.setXRot(0);
            n.ok(com.jayptucker.heroesevolved.ability.Targeting.livingEntityInSight(n.p, InHarmsWay.RANGE, t -> t == cow) == null, "They aren't looking right at it");
            n.ok(press(n, Move.BOND, Press.SPRINT) && InHarmsWay.covering(n.p) == cow, "and they go to it anyway");
        });
        n.finish(2, () -> InHarmsWay.forget(n.p));
    }

    // ---- With somebody else's powers
    @GameTest(template = T, batch = "regenwork.bonfire", timeoutTicks = 60)
    public static void aFriendOfFireLightsThem(GameTestHelper h) {
        NewHero n = hero(h, 10), f = new NewHero(h, ModAbilities.PYROKINESIS_ID, 10, true);
        LivingEntity foe = n.foe(0, 1.5, true);
        n.check(() -> {
            n.ally(f);
            f.p.setPos(n.p.position().add(0, 0, -1.4));
            f.look(RegenMoves.middle(n.p));
            Partners.tick(n.p, 100_006);
            n.ok(!Partners.burning(n.p), "Standing by them isn't a hand on their back");
            f.p.setShiftKeyDown(true);
            Partners.tick(n.p, 100_006);
            n.ok(Partners.burning(n.p), "A hand on their back, and they're lit");
            n.ok(G.count(n.p, Growth.CHAR) == Part.ALL.length, "Head to foot, and it's all char: " + G.count(n.p, Growth.CHAR));
        });
        n.finish(25, () -> {
            n.ok(Partners.burning(n.p) && foe.isOnFire() && NewHero.hurt(foe) > 0, "Whoever's near them burns: " + NewHero.hurt(foe));
            n.ok(n.p.getHealth() == n.p.getMaxHealth(), "and they don't: " + n.p.getHealth());
            f.clean();
        });
    }

    @GameTest(template = T, batch = "regenwork.dropped", timeoutTicks = 60)
    public static void aFriendWhoFliesDropsThem(GameTestHelper h) {
        NewHero n = hero(h, 10);
        LivingEntity foe = n.foe(0, 4, true);
        n.check(() -> {
            Vec3 ground = n.p.position();
            n.p.setShiftKeyDown(true);
            n.ok(!Partners.dropped(n.p), "Sneaking, they'd rather be put down");
            n.p.setShiftKeyDown(false);
            n.p.setPos(ground.add(0, 12, 0));
            n.ok(Partners.dropped(n.p), "Let go");
            n.p.setPos(ground);
            n.p.causeFallDamage(12, 1, n.p.damageSources().fall());
            n.ok(NewHero.hurt(foe) >= 6, "They land on whoever's under them: " + NewHero.hurt(foe));
            n.ok(n.p.getHealth() == n.p.getMaxHealth(), "and it's no fall: " + n.p.getHealth());
            n.p.causeFallDamage(12, 1, n.p.damageSources().fall());
            n.ok(n.p.getHealth() < n.p.getMaxHealth(), "Nobody dropped them the second time");
        });
        n.finish(2, () -> {});
    }
}

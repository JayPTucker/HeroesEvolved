package com.jayptucker.heroesevolved.shapeshift;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.FightingStyles;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.shapeshift.PartKind.Slot;
import com.jayptucker.heroesevolved.shapeshift.ShapeMoves.Move;
import com.jayptucker.heroesevolved.shapeshift.ShapeshiftTraits.Trait;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Shapeshifting on the kit: they never have to change all of them. Each key's a part, off anybody they've met. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class ShapeReworkGameTests {
    private static final String T = "rewind_empty";
    private static final Parts P = Parts.PARTS;
    private static NewHero hero(GameTestHelper h, int level, String... nodes) { return new NewHero(h, ModAbilities.SHAPESHIFTING_ID, level, nodes); }
    private static void near(NewHero n, double is, double want, double slack, String what) { n.ok(Math.abs(is - want) <= slack, what + ": " + is + ", not " + want); }
    private static boolean press(NewHero n, Move move, Press how) { return ShapeMoves.press(n.p, move, how); }
    private static boolean hold(NewHero n, Move move) { Press.down(n.p, move.key); return press(n, move, Press.TAP); }
    /** On a key, whoever it is. */
    private static void on(NewHero n, Slot slot, EntityType<?> type) {
        Bestiary.meet(n.p, ShapeshiftForm.of(type));
        n.ok(Bestiary.choose(n.p, slot, ShapeshiftForm.of(type).key()), type + " goes on the " + slot.key() + " key");
    }
    private static Parts.Worn wear(NewHero n, Slot slot, EntityType<?> type) {
        on(n, slot, type);
        Parts.Worn w = P.grow(n.p, slot, ShapeshiftForm.of(type), 400);
        n.ok(w != null, type + " has something for the " + slot.key());
        P.keep(n.p, slot);
        return w;
    }
    private static <M extends Mob> M mob(NewHero n, EntityType<M> type, double x, double z) {
        M mob = type.create(n.h.getLevel());
        mob.setNoAi(true);
        mob.setPersistenceRequired();
        mob.moveTo(n.p.getX() + x, n.p.getY(), n.p.getZ() + z, 180, 0);
        return n.add(mob);
    }
    private static float blow(LivingEntity t, LivingEntity by, float amount) {
        float was = t.getHealth();
        t.invulnerableTime = 0;
        t.hurt(t.damageSources().mobAttack(by), amount);
        return was - t.getHealth();
    }

    // ---- The rule: a part at a time

    @GameTest(template = T, batch = "shapework.first")
    public static void everyKeyWorksFromTheFirstDay(GameTestHelper h) {
        NewHero n = hero(h, 1);
        n.check(() -> {
            PartKind[] want = {PartKind.CLAW, PartKind.SPRINGS, PartKind.SHELL, PartKind.HORNS};
            for (Slot slot : Slot.ALL) {
                Parts.Worn w = ShapeMoves.grow(n.p, slot, (LivingEntity) null);
                n.ok(w != null && w.kind == want[slot.ordinal()], "The first four they know do for the " + slot.key() + ": " + (w == null ? n.told : w.kind));
                n.ok(P.all(n.p).size() == 1, "and there's room for one, so the last one goes: " + P.all(n.p).size());
            }
            n.ok(PartGeometry.room(9) == 1 && PartGeometry.room(10) == 2 && PartGeometry.room(20) == 3, "Two from Level 10, and three at 20");
        });
        n.finish(1, () -> {});
    }

    @GameTest(template = T, batch = "shapework.kinds")
    public static void whatACreatureHasIsWhatItGives(GameTestHelper h) {
        NewHero n = hero(h, 18);
        n.check(() -> {
            record Has(EntityType<?> who, Slot where, PartKind what) {}
            for (Has q : new Has[] {
                    new Has(EntityType.IRON_GOLEM, Slot.ARM, PartKind.CLUB), new Has(EntityType.POLAR_BEAR, Slot.ARM, PartKind.CLAW), new Has(EntityType.SQUID, Slot.ARM, PartKind.TENTACLE), new Has(EntityType.COW, Slot.ARM, null),
                    new Has(EntityType.RABBIT, Slot.LEGS, PartKind.SPRINGS), new Has(EntityType.HORSE, Slot.LEGS, PartKind.HOOVES), new Has(EntityType.SPIDER, Slot.LEGS, PartKind.CLIMBERS), new Has(EntityType.BAT, Slot.LEGS, null),
                    new Has(EntityType.TURTLE, Slot.HIDE, PartKind.SHELL), new Has(EntityType.PUFFERFISH, Slot.HIDE, PartKind.SPINES), new Has(EntityType.SLIME, Slot.HIDE, PartKind.JELLY), new Has(EntityType.PIG, Slot.HIDE, null),
                    new Has(EntityType.WOLF, Slot.HEAD, PartKind.JAWS), new Has(EntityType.GOAT, Slot.HEAD, PartKind.HORNS), new Has(EntityType.BAT, Slot.HEAD, PartKind.EARS), new Has(EntityType.VILLAGER, Slot.HEAD, null)}) {
                PartKind is = PartKind.of(ShapeshiftForms.example(h.getLevel(), q.who), q.where);
                n.ok(is == q.what, "A " + q.who + "'s " + q.where.key() + " is " + is + ", not " + q.what);
            }
            n.ok(PartKind.of(n.p, Slot.ARM) == null, "and nobody takes a person's");
        });
        n.finish(1, () -> {});
    }

    @GameTest(template = T, batch = "shapework.arm", timeoutTicks = 100)
    public static void aFreshPartHitsHalfAsHardAgainAndFillsTheGlow(GameTestHelper h) {
        NewHero n = hero(h, 1);
        LivingEntity foe = n.foe(0, 2.2, true);
        float[] first = new float[1];
        double power = ShapeMoves.power(n.p);
        n.check(() -> n.ok(press(n, Move.ARM, Press.TAP) && P.has(n.p, PartKind.CLAW), "A wolf's paw, on them: " + n.told));
        n.after(PartGeometry.HITS + 2, () -> {
            first[0] = NewHero.hurt(foe);
            near(n, first[0], power * PartGeometry.FRESH_HITS, .6, "Fresh, it's half as hard again");
            near(n, P.pool(n.p).glow, 1.0 / PartGeometry.GLOWS, .01, "and the glow has one of eight");
        });
        n.after(PartGeometry.SHOWN + 8, () -> {
            n.ok(P.worn(n.p, Slot.ARM) == null, "It was only for the one blow");
            n.ok(NewHero.hurt(foe) > first[0], "and the cuts have gone on: " + NewHero.hurt(foe));
            P.grow(n.p, Slot.ARM, ShapeshiftForm.of(EntityType.WOLF), 200).used = true;
            foe.setHealth(foe.getMaxHealth());
            press(n, Move.ARM, Press.TAP);
        });
        n.finish(PartGeometry.SHOWN + 8 + PartGeometry.HITS + 2, () -> near(n, NewHero.hurt(foe), power, 1.3, "One that's been used already is only what it is"));
    }

    @GameTest(template = T, batch = "shapework.keep", timeoutTicks = 100)
    public static void heldDownItStaysAndHeldAgainItGoes(GameTestHelper h) {
        NewHero n = hero(h, 1);
        n.check(() -> n.ok(hold(n, Move.LEGS) && !P.kept(n.p, Slot.LEGS), "They've got a rabbit's legs, for a moment"));
        n.after(Press.HOLD + 3, () -> {
            n.ok(P.keeps(n.p, PartKind.SPRINGS), "Still holding it, and they're keeping them");
            n.ok(n.p.getAttributeValue(Attributes.JUMP_STRENGTH) > .7, "They jump like one: " + n.p.getAttributeValue(Attributes.JUMP_STRENGTH));
            n.p.setHealth(n.p.getMaxHealth());
            n.p.invulnerableTime = 0;
            n.p.hurt(n.p.damageSources().fall(), 8);
            n.ok(n.p.getHealth() == n.p.getMaxHealth(), "and they land like one");
            ShapeMoves.release(n.p, Move.LEGS);
        });
        n.after(PartGeometry.SHOWN + 30, () -> { n.ok(P.keeps(n.p, PartKind.SPRINGS), "They're still on"); n.ok(hold(n, Move.LEGS), "Again"); });
        n.finish(PartGeometry.SHOWN + 30 + Press.HOLD + 3, () -> {
            n.ok(P.worn(n.p, Slot.LEGS) == null, "Held again, and they're their own");
            near(n, n.p.getAttributeValue(Attributes.JUMP_STRENGTH), .42, .01, "They jump like themselves");
        });
    }

    // ---- Who takes them for whom

    @GameTest(template = T, batch = "shapework.cousin")
    public static void twoPartsAndTheyreACousin(GameTestHelper h) {
        NewHero n = hero(h, 10);
        n.check(() -> {
            Mob zombie = mob(n, EntityType.ZOMBIE, 0, 5), pillager = n.foe(2, 5, true);
            zombie.setTarget(n.p); pillager.setTarget(n.p);
            n.ok(zombie.getTarget() == n.p, "It's after them");
            wear(n, Slot.ARM, EntityType.ZOMBIE);
            n.ok(!P.cousin(n.p, zombie), "An arm's not much to go on");
            wear(n, Slot.HEAD, EntityType.ZOMBIE);
            zombie.setTarget(null); zombie.setTarget(n.p); pillager.setTarget(null); pillager.setTarget(n.p);
            n.ok(P.cousin(n.p, zombie) && zombie.getTarget() == null, "An arm and a head, and they're a cousin");
            n.ok(pillager.getTarget() == n.p, "Only to a zombie");
        });
        n.finish(1, () -> {});
    }

    @GameTest(template = T, batch = "shapework.whole")
    public static void threeFromOneAndTheyHaveItsSizeAndItsNature(GameTestHelper h) {
        NewHero n = hero(h, 20);
        n.check(() -> {
            wear(n, Slot.ARM, EntityType.CAT); wear(n, Slot.LEGS, EntityType.CAT);
            n.ok(P.wearing(n.p) == null && n.p.getScale() == 1, "Two's a cousin");
            wear(n, Slot.HEAD, EntityType.CAT);
            n.ok(P.wearing(n.p) == EntityType.CAT, "Three, and they're wearing it");
            near(n, n.p.getScale(), .55, .01, "They're as big as it is, or nearly");
            n.ok(P.traits(n.p).equals(ShapeshiftTraits.of(ShapeshiftForms.example(h.getLevel(), EntityType.CAT))), "and they've got whatever it's got: " + P.traits(n.p));
            P.drop(n.p, Slot.HEAD);
            near(n, n.p.getScale(), 1, .001, "One off, and they're themselves again");
        });
        n.finish(1, () -> {});
    }

    @GameTest(template = T, batch = "shapework.senses")
    public static void aHeadSeesWhatItsOwnerSaw(GameTestHelper h) {
        NewHero n = hero(h, 10);
        n.check(() -> {
            wear(n, Slot.HEAD, EntityType.WOLF);
            n.ok(P.traits(n.p).contains(Trait.SCENT), "A wolf's smells them: " + P.traits(n.p));
            wear(n, Slot.HEAD, EntityType.BAT);
            n.ok(P.traits(n.p).contains(Trait.VIBRATIONS) && !P.traits(n.p).contains(Trait.SCENT), "A bat's hears them: " + P.traits(n.p));
            n.ok(!P.traits(n.p).contains(Trait.FLIGHT), "but nobody flies with a head");
        });
        n.finish(1, () -> {});
    }

    // ---- Menagerie

    @GameTest(template = T, batch = "shapework.menagerie", timeoutTicks = 80)
    public static void everyPressIsADifferentCreatureAndThenTheyreAChicken(GameTestHelper h) {
        NewHero n = hero(h, 10);
        for (EntityType<?> t : new EntityType<?>[] {EntityType.CAT, EntityType.FOX, EntityType.POLAR_BEAR, EntityType.SQUID, EntityType.IRON_GOLEM}) Bestiary.meet(n.p, ShapeshiftForm.of(t));
        n.check(() -> {
            P.glow(n.p, 1);
            n.ok(P.ready(n.p) && P.surge(n.p, false), "Menagerie");
            EntityType<?> last = null;
            for (int i = 0; i < 8; i++) {
                Parts.Worn w = ShapeMoves.grow(n.p, i % 2 == 0 ? Slot.ARM : Slot.HEAD, (LivingEntity) null);
                n.ok(w != null && w.form.type() != last, "Never the same one twice running: " + (w == null ? "nothing" : w.form.type()));
                last = w.form.type();
                n.ok(P.fresh(n.p, w, null), "and every one of them fresh");
            }
            n.ok(P.capacity(n.p) >= 2, "and they've got as many on as they like");
            P.endSurge(n.p);
            n.ok(ShapeshiftService.form(n.p) == EntityType.CHICKEN, "Then they're a chicken");
            n.ok(P.all(n.p).isEmpty() && !ShapeMoves.canUse(n.p, Move.ARM, Press.TAP), "with nothing of anybody else's: " + n.told);
            LivingEntity foe = n.foe(0, 2, true);
            near(n, blow(n.p, foe, 5), 0, .001, "For two seconds, nobody can hurt it");
        });
        n.finish(PartGeometry.CHICKEN / 2, () -> n.ok(!ShapeshiftService.eggshell(n.p), "Then they can"));
    }

    // ---- Arm

    @GameTest(template = T, batch = "shapework.club", timeoutTicks = 60)
    public static void aClubThrowsThem(GameTestHelper h) {
        NewHero n = hero(h, 6);
        LivingEntity foe = n.foe(0, 2.2, false);
        n.check(() -> { on(n, Slot.ARM, EntityType.ZOMBIE); press(n, Move.ARM, Press.TAP); });
        n.finish(PartGeometry.HITS + 6, () -> n.ok(NewHero.hurt(foe) > 8 && foe.getZ() - n.p.getZ() > 3, "Off it goes: " + NewHero.hurt(foe) + " at " + (foe.getZ() - n.p.getZ())));
    }

    @GameTest(template = T, batch = "shapework.tentacle", timeoutTicks = 60)
    public static void aTentacleReachesAndBringsThemBack(GameTestHelper h) {
        NewHero n = hero(h, 6);
        LivingEntity foe = n.foe(0, 6, false);
        n.check(() -> { on(n, Slot.ARM, EntityType.SQUID); n.look(foe.getBoundingBox().getCenter()); press(n, Move.ARM, Press.TAP); });
        n.finish(PartGeometry.HITS + 8, () -> n.ok(NewHero.hurt(foe) > 5 && foe.getZ() - n.p.getZ() < 5, "Six blocks off, and coming: " + NewHero.hurt(foe) + " at " + (foe.getZ() - n.p.getZ())));
    }

    @GameTest(template = T, batch = "shapework.shield", timeoutTicks = 60)
    public static void aClawGetsPastAShield(GameTestHelper h) {
        NewHero n = new NewHero(h, ModAbilities.SHAPESHIFTING_ID, 6, true);
        NewHero other = new NewHero(h, ModAbilities.TELEKINESIS_ID, 6, true);
        n.check(() -> {
            n.pvp();
            other.p.setPos(n.p.position().add(0, 0, 2));
            other.p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
            other.p.startUsingItem(InteractionHand.OFF_HAND);
        });
        n.after(8, () -> { for (int i = 0; i < 8; i++) other.p.doTick(); n.ok(other.p.isBlocking(), "It's up"); n.ok(press(n, Move.ARM, Press.TAP), "At them"); });
        n.finish(8 + PartGeometry.HITS + 2, () -> {
            Parts.Worn w = P.worn(n.p, Slot.ARM);
            boolean down = other.p.getCooldowns().isOnCooldown(Items.SHIELD), up = other.p.isBlocking();
            float hurt = other.p.getMaxHealth() - other.p.getHealth();
            other.clean();
            n.ok(down, "Their shield's down: " + up + ", " + hurt + ", " + n.told + ", " + (w == null ? "nothing worn" : w.kind) + ", foe " + ShapeMoves.foe(n.p, other.p) + ", ahead " + (ShapeMoves.ahead(n.p, 4, .8) == other.p));
        });
    }

    @GameTest(template = T, batch = "shapework.clever", timeoutTicks = 60)
    public static void aCleverHandOpensIronDoorsAndTakesWhatTheyreHolding(GameTestHelper h) {
        NewHero n = hero(h, 3);
        BlockPos at = n.p.blockPosition().offset(0, 0, 3);
        var door = Blocks.IRON_DOOR.defaultBlockState();
        h.getLevel().setBlock(at, door, 3);
        h.getLevel().setBlock(at.above(), door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), 3);
        n.check(() -> { n.look(Vec3.atCenterOf(at).add(0, .5, 0)); n.ok(ShapeMoves.canUse(n.p, Move.ARM, Press.SNEAK) && press(n, Move.ARM, Press.SNEAK), "It fits: " + n.told); });
        n.after(PartGeometry.HITS + 3, () -> {
            boolean open = h.getLevel().getBlockState(at).getValue(DoorBlock.OPEN);
            h.getLevel().removeBlock(at.above(), false); h.getLevel().removeBlock(at, false);
            n.ok(open, "An iron door, open");
            Mob foe = n.foe(0, 3, true);
            foe.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_AXE));
            n.look(foe.getBoundingBox().getCenter());
            n.ok(ShapeMoves.canUse(n.p, Move.ARM, Press.SNEAK) && press(n, Move.ARM, Press.SNEAK), "It's got an axe");
        });
        n.finish(2 * PartGeometry.HITS + 7, () -> n.ok(n.p.getInventory().contains(new ItemStack(Items.IRON_AXE)), "It hasn't now"));
    }

    @GameTest(template = T, batch = "shapework.over", timeoutTicks = 60)
    public static void afterADodgeItGoesOverTheirShoulder(GameTestHelper h) {
        NewHero n = hero(h, 6);
        LivingEntity foe = n.foe(0, 1.8, false);
        n.check(() -> { Press.dodge(n.p, foe); n.ok(press(n, Move.ARM, Press.DODGE), "By the wrist: " + n.told); });
        n.finish(PartGeometry.OVERS + PartGeometry.LANDS + 3, () -> n.ok(NewHero.hurt(foe) > 8 && foe.getZ() < n.p.getZ() - .4, "Down on the other side: " + NewHero.hurt(foe) + " at " + (foe.getZ() - n.p.getZ())));
    }

    // ---- Legs

    @GameTest(template = T, batch = "shapework.legs", timeoutTicks = 80)
    public static void theyLeapTheyLandOnTheirFeetAndTheyKick(GameTestHelper h) {
        NewHero n = hero(h, 6);
        n.p.setPos(n.at(5, 2, 6));
        LivingEntity behind = n.foe(0, -1.8, false);
        n.check(() -> {
            n.ok(press(n, Move.LEGS, Press.TAP) && n.p.getDeltaMovement().y > .5 && n.p.getDeltaMovement().z > .8, "Up, and over: " + n.p.getDeltaMovement());
            Casts.forget(n.p, null);
            n.lift(2);
            n.ok(press(n, Move.LEGS, Press.AIR) && P.has(n.p, PartKind.SPRINGS), "In the air they're a cat");
            n.p.invulnerableTime = 0;
            n.p.hurt(n.p.damageSources().fall(), 12);
            n.ok(n.p.getHealth() == n.p.getMaxHealth(), "and it doesn't hurt");
            n.p.setPos(n.at(5, 2, 6)); n.p.setOnGround(true);
            Press.dodge(n.p, behind);
            Bestiary.meet(n.p, ShapeshiftForm.of(EntityType.HORSE));
            n.ok(press(n, Move.LEGS, Press.DODGE) && P.has(n.p, PartKind.HOOVES), "Hooves");
        });
        n.finish(8, () -> n.ok(NewHero.hurt(behind) > 8 && behind.getZ() < n.p.getZ() - 2.4, "Both of them, backwards: " + NewHero.hurt(behind) + " at " + (behind.getZ() - n.p.getZ())));
    }

    @GameTest(template = T, batch = "shapework.paws", timeoutTicks = 60)
    public static void onPawsNothingFeelsOrHearsThem(GameTestHelper h) {
        NewHero n = hero(h, 3);
        n.check(() -> { n.ok(!PartEvents.weightless(n.p), "They weigh what they weigh"); n.ok(press(n, Move.LEGS, Press.SNEAK), n.told); });
        n.finish(20, () -> {
            n.ok(P.quiet(n.p) && PartEvents.weightless(n.p) && P.has(n.p, PartKind.SPRINGS), "Paws, and no weight on them");
            P.quiet(n.p, 0);
            n.ok(!PartEvents.weightless(n.p), "and then there is");
        });
    }

    @GameTest(template = T, batch = "shapework.gallop", timeoutTicks = 60)
    public static void runningTheyreOnAllFour(GameTestHelper h) {
        NewHero n = hero(h, 6);
        double was = n.p.getAttributeValue(Attributes.MOVEMENT_SPEED);
        n.check(() -> { Bestiary.meet(n.p, ShapeshiftForm.of(EntityType.HORSE)); n.ok(press(n, Move.LEGS, Press.SPRINT) && P.galloping(n.p) && P.has(n.p, PartKind.HOOVES), n.told); });
        n.finish(4, () -> {
            n.ok(n.p.getAttributeValue(Attributes.MOVEMENT_SPEED) > was * 1.6, "Faster than anybody on two: " + n.p.getAttributeValue(Attributes.MOVEMENT_SPEED) / was);
            Casts.stop(n.p, LegMoves.Gallop.class);
            near(n, n.p.getAttributeValue(Attributes.MOVEMENT_SPEED), was, .001, "and then they're on two");
        });
    }

    // ---- Hide

    @GameTest(template = T, batch = "shapework.shut", timeoutTicks = 60)
    public static void shutTheNextBlowBouncesAndTheOneAfterDoesnt(GameTestHelper h) {
        NewHero n = hero(h, 6);
        LivingEntity foe = n.foe(0, 2, true);
        n.check(() -> n.ok(press(n, Move.HIDE, Press.TAP) && P.shut(n.p), "Shut: " + n.told));
        n.finish(5, () -> {
            near(n, blow(n.p, foe, 9), 0, .001, "It bounces");
            n.ok(NewHero.hurt(foe) > 3, "and whoever it was gets it: " + NewHero.hurt(foe));
            n.ok(!P.shut(n.p), "It's open again");
            n.ok(ShapeshiftTricks.cowed(foe), "It's got to think about that");
            near(n, blow(n.p, n.foe(1, 2, true), 9), 9, .01, "The next one, off somebody else, lands");
        });
    }

    @GameTest(template = T, batch = "shapework.hide", timeoutTicks = 60)
    public static void aHideTheyKeepTakesAThirdAndSpinesPrick(GameTestHelper h) {
        NewHero n = hero(h, 6);
        n.check(() -> {
            LivingEntity foe = n.foe(0, 2, true);
            wear(n, Slot.HIDE, EntityType.TURTLE);
            near(n, blow(n.p, foe, 9), 6, .01, "A shell takes a third");
            n.p.setHealth(n.p.getMaxHealth());
            wear(n, Slot.HIDE, EntityType.PUFFERFISH);
            float was = NewHero.hurt(foe);
            near(n, blow(n.p, foe, 9), 6, .01, "So do spines");
            n.ok(NewHero.hurt(foe) - was >= 2, "and they're sorry they did it: " + (NewHero.hurt(foe) - was));
        });
        n.finish(1, () -> {});
    }

    @GameTest(template = T, batch = "shapework.through", timeoutTicks = 60)
    public static void allPointsStraightThroughThem(GameTestHelper h) {
        NewHero n = hero(h, 6);
        LivingEntity a = n.foe(0, 1.6, true), b = n.foe(1, 1.4, true);
        n.check(() -> { Bestiary.meet(n.p, ShapeshiftForm.of(EntityType.PUFFERFISH)); n.ok(press(n, Move.HIDE, Press.SPRINT) && P.has(n.p, PartKind.SPINES), "Spines: " + n.told); });
        n.finish(6, () -> n.ok(NewHero.hurt(a) > 4 && NewHero.hurt(b) > 4, "Both of them: " + NewHero.hurt(a) + ", " + NewHero.hurt(b)));
    }

    @GameTest(template = T, batch = "shapework.blend", timeoutTicks = 60)
    public static void theColourOfTheFloorAndNothingSeesThemFromFarOff(GameTestHelper h) {
        NewHero n = hero(h, 6);
        BlockPos under = n.p.blockPosition().below();
        var was = h.getLevel().getBlockState(under);
        h.getLevel().setBlock(under, Blocks.STONE.defaultBlockState(), 3);
        n.p.setPos(n.p.position().add(-4, 0, -1.5));
        h.getLevel().setBlock(n.p.blockPosition().below(), Blocks.STONE.defaultBlockState(), 3);
        n.check(() -> { n.ok(ShapeMoves.canUse(n.p, Move.HIDE, Press.SNEAK) && press(n, Move.HIDE, Press.SNEAK), n.told); });
        n.finish(3, () -> {
            h.getLevel().setBlock(under, was, 3);
            n.ok(P.blended(n.p), "They're stone");
            Mob far = mob(n, EntityType.ZOMBIE, 6.5, 6.5), close = mob(n, EntityType.ZOMBIE, 3, 3);
            far.setTarget(n.p); close.setTarget(n.p);
            n.ok(far.getTarget() == null, "From nine blocks there's nobody there");
            n.ok(close.getTarget() == n.p, "From four there is");
            Casts.stop(n.p, HideMoves.Blend.class);
            n.ok(!P.blended(n.p), "and then they're themselves");
        });
    }

    @GameTest(template = T, batch = "shapework.stepout", timeoutTicks = 60)
    public static void afterADodgeTheyLeaveItBehind(GameTestHelper h) {
        NewHero n = hero(h, 6);
        LivingEntity foe = n.foe(0, 2.2, true);
        Vec3 was = n.p.position();
        n.check(() -> {
            Press.dodge(n.p, foe);
            n.ok(press(n, Move.HIDE, Press.DODGE), n.told);
            n.ok(n.p.getZ() > foe.getZ() + .5, "Round behind it: " + n.p.position() + " and " + foe.position());
            ShapeDecoy skin = ShapeshiftTricks.decoyOf(n.p);
            n.ok(skin != null && skin.position().distanceTo(was) < .5, "The empty one's still standing there");
        });
        n.finish(1, () -> {});
    }

    // ---- Head

    @GameTest(template = T, batch = "shapework.heads", timeoutTicks = 90)
    public static void theyBiteTheyButtAndTheyShriek(GameTestHelper h) {
        NewHero n = hero(h, 10);
        LivingEntity[] foe = new LivingEntity[3];
        n.check(() -> { foe[0] = n.foe(0, 2, true); on(n, Slot.HEAD, EntityType.WOLF); n.ok(press(n, Move.HEAD, Press.TAP), n.told); });
        n.after(PartGeometry.HITS + 2, () -> {
            n.ok(NewHero.hurt(foe[0]) > 7 && foe[0].hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "Jaws hurt, and hold on: " + NewHero.hurt(foe[0]));
            foe[0].discard();
            foe[1] = n.foe(0, 2, false);
            on(n, Slot.HEAD, EntityType.GOAT); n.ok(press(n, Move.HEAD, Press.TAP), n.told);
        });
        n.after(2 * PartGeometry.HITS + 12, () -> {
            n.ok(NewHero.hurt(foe[1]) > 7 && foe[1].getZ() - n.p.getZ() > 3, "Horns send it off: " + NewHero.hurt(foe[1]) + " at " + (foe[1].getZ() - n.p.getZ()));
            foe[1].discard();
            foe[1] = n.foe(-.8, 3, true); foe[2] = n.foe(.8, 4, true);
            on(n, Slot.HEAD, EntityType.BAT); n.ok(press(n, Move.HEAD, Press.TAP), n.told);
        });
        n.finish(3 * PartGeometry.HITS + 14, () -> n.ok(NewHero.hurt(foe[1]) > 3 && NewHero.hurt(foe[2]) > 3 && ShapeshiftTricks.cowed(foe[1]), "A bat's gets everyone in front, and they don't know where they are: " + NewHero.hurt(foe[1]) + ", " + NewHero.hurt(foe[2])));
    }

    @GameTest(template = T, batch = "shapework.dive", timeoutTicks = 60)
    public static void straightDownHornsFirst(GameTestHelper h) {
        NewHero n = hero(h, 10);
        LivingEntity a = n.foe(1.5, 1, true), b = n.foe(-1.5, 1, true);
        n.check(() -> { n.lift(3); n.ok(press(n, Move.HEAD, Press.AIR) && n.p.getDeltaMovement().y < -.8, "Down: " + n.p.getDeltaMovement()); });
        n.after(3, () -> { n.p.setPos(n.at(5, 2, 2)); n.p.setOnGround(true); });
        n.finish(6, () -> n.ok(NewHero.hurt(a) > 7 && NewHero.hurt(b) > 7, "Everyone round where they land: " + NewHero.hurt(a) + ", " + NewHero.hurt(b)));
    }

    @GameTest(template = T, batch = "shapework.voice", timeoutTicks = 60)
    public static void itsOwnKindComeWhenTheyreCalledAndGoWhenTheyreAfterThem(GameTestHelper h) {
        NewHero n = hero(h, 10);
        n.check(() -> {
            on(n, Slot.HEAD, EntityType.ZOMBIE);
            Mob zombie = mob(n, EntityType.ZOMBIE, 0, 6), cow = mob(n, EntityType.COW, 2, 6);
            n.ok(press(n, Move.HEAD, Press.SNEAK) && Followers.with(n.p, zombie) && !Followers.with(n.p, cow), "Only its own: " + n.told);
            zombie.setTarget(n.p);
            n.ok(zombie.getTarget() == null, "and it won't turn on them");
            Mob mad = mob(n, EntityType.ZOMBIE, -2, 5);
            mad.setTarget(n.p);
            n.ok(mad.getTarget() == n.p, "One that's after them");
            press(n, Move.HEAD, Press.SNEAK);
            n.ok(ShapeshiftTricks.frightened(mad), "is off");
        });
        n.finish(1, () -> {});
    }

    // ---- The fighting

    @GameTest(template = T, batch = "shapework.style", timeoutTicks = 90)
    public static void everyStrikesADifferentAnimal(GameTestHelper h) {
        NewHero n = hero(h, 6);
        LivingEntity foe = n.foe(0, 1.8, true);
        n.check(() -> { n.ok(FightingStyles.of(n.p) == ChangelingStyle.STYLE, "Changeling's their style"); n.ok(ChangelingStyle.STYLE.strike(n.p) >= 0, "A paw"); n.ok(P.has(n.p, PartKind.CLAW), "It's there for the blow"); });
        n.after(4, () -> n.ok(NewHero.hurt(foe) > .5, "and it lands: " + NewHero.hurt(foe)));
        n.finish(30, () -> n.ok(P.all(n.p).isEmpty(), "and then it's their own hand"));
    }

    /** By the game's own clock: a part nobody's keeping goes, one they are costs them, and everyone's told both. */
    @GameTest(template = T, batch = "shapework.clock", timeoutTicks = 100)
    public static void aPartGoesByItselfAndAKeptOneCosts(GameTestHelper h) {
        NewHero n = hero(h, 10);
        double[] had = new double[1];
        n.check(() -> {
            P.grow(n.p, Slot.ARM, ShapeshiftForm.of(EntityType.WOLF), 20);
            Parts.Worn legs = P.grow(n.p, Slot.LEGS, ShapeshiftForm.of(EntityType.RABBIT), 20);
            P.keep(n.p, Slot.LEGS);
            n.ok(legs != null && P.payload(n.p).parts().size() == 2, "Two of them: " + P.payload(n.p).parts().size());
            n.rest();
            com.jayptucker.heroesevolved.energy.PlayerEnergyService.spend(n.p, 20);
            had[0] = com.jayptucker.heroesevolved.energy.PlayerEnergyService.getStamina(n.p);
        });
        n.finish(80, () -> {
            n.ok(P.payload(n.p).parts().size() == 1 && P.kept(n.p, Slot.LEGS), "The arm's their own again, and the legs aren't: " + P.payload(n.p).parts());
            double now = com.jayptucker.heroesevolved.energy.PlayerEnergyService.getStamina(n.p);
            n.ok(now < had[0], "It costs them: " + had[0] + " to " + now);
        });
    }

    @GameTest(template = T, batch = "shapework.again", timeoutTicks = 60)
    public static void nothingIsAsBadTheSecondTime(GameTestHelper h) {
        NewHero n = hero(h, 6);
        n.check(() -> {
            Mob foe = n.foe(0, 4, false);
            Press.dodge(n.p, foe);
            n.ok(ShapeMoves.canUse(n.p, Move.HEAD, Press.DODGE) && press(n, Move.HEAD, Press.DODGE) && ShapeshiftTricks.frightened(foe), "Three seconds of it: " + n.told);
            n.ok(!ShapeMoves.canUse(n.p, Move.HEAD, Press.DODGE), "It's seen that one");
            Mob other = n.foe(2, 4, false);
            n.ok(ShapeMoves.canUse(n.p, Move.HEAD, Press.DODGE), "but somebody hasn't");
            other.discard();
        });
        n.finish(1, () -> {});
    }
}

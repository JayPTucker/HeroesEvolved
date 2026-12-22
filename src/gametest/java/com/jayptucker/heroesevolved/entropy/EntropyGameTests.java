package com.jayptucker.heroesevolved.entropy;

import com.jayptucker.heroesevolved.ability.AbilityUseResult;
import com.jayptucker.heroesevolved.admin.AdminEvents;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.Ultimates;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Techniques;
import com.jayptucker.heroesevolved.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.jayptucker.heroesevolved.entropy.EntropyGeometry.*;
import static com.jayptucker.heroesevolved.newpower.NewHero.hurt;

/**
 * What Entropy does, on the ticks it is drawn doing it: an edge over the four places of a body, what each old place costs
 * it, the knock, the catch, what is handed on and to whom, old ground and the walls that come back, the price of Gone
 * Grey, a player's things kept, and what wax, gold and other powers do to all of it.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class EntropyGameTests {
    private static final String PRINT = "entropy_handprint", HAND = "entropy_bare_hand", GIVE = "entropy_give_way", PASS = "entropy_hand_it_on", GROUND = "entropy_old_ground";

    private static NewHero hero(GameTestHelper h, int level, String... nodes) {
        String[] ids = new String[nodes.length];
        for (int i = 0; i < nodes.length; i++) ids[i] = "entropy_" + nodes[i];
        NewHero hero = new NewHero(h, NewPowers.ENTROPY, level, ids);
        Grey.GREY.fill(hero.p);
        return hero;
    }
    private static void tap(NewHero hero, String move) { AbilityUseResult r = hero.press(move); hero.ok(r == AbilityUseResult.SUCCESS, move + " casts: " + r); hero.release(move); }
    private static void hold(NewHero hero, String move) { AbilityUseResult r = hero.press(move); hero.ok(r == AbilityUseResult.SUCCESS, move + " casts: " + r); }
    private static void at(NewHero hero, LivingEntity foe, double up) { hero.look(foe.position().add(0, foe.getBbHeight() * up, 0)); }
    /** A monster that nobody named or asked to stay: what gives way on it is gone for good. */
    private static Zombie zombie(NewHero hero, double x, double z) {
        Zombie foe = EntityType.ZOMBIE.create(hero.h.getLevel());
        foe.getPersistentData().putBoolean(com.jayptucker.heroesevolved.gifted.GiftedMobs.ROLLED, true);
        foe.setNoAi(true); foe.setBaby(false);
        foe.moveTo(hero.p.getX() + x, hero.p.getY(), hero.p.getZ() + z, 180, 0);
        foe.setOnGround(true);
        return hero.add(foe);
    }
    private static String states(LivingEntity t) { Places.Body b = Places.of(t); return b == null ? "clean" : java.util.Arrays.toString(b.state) + " " + java.util.Arrays.toString(b.done); }
    private static BlockPos wall(NewHero hero, int z, int thick, net.minecraft.world.level.block.state.BlockState of) {
        BlockPos foot = BlockPos.containing(hero.p.position().add(0, .1, z));
        for (int x = -2; x <= 2; x++) for (int y = 0; y < 4; y++) for (int d = 0; d < thick; d++) hero.h.getLevel().setBlockAndUpdate(foot.offset(x, y, d), of);
        return foot;
    }
    private static boolean air(NewHero hero, BlockPos pos) { return hero.h.getLevel().getBlockState(pos).isAir(); }

    // ---- The edge

    /** A print hurts nobody. The place it was laid on is old a second and a half later, then the rest, one after another; one knock and all of it goes, all at once. */
    @GameTest(template = "rewind_empty", batch = "entropy.print", timeoutTicks = 200)
    public static void aPrintRunsAndOneKnockBreaksTheLot(GameTestHelper h) {
        NewHero hero = hero(h, 5);
        Pillager foe = hero.foe(0, 2, true);
        hero.check(() -> { at(hero, foe, .6); tap(hero, PRINT); });
        hero.after(PRINT_LANDS + 2, () -> {
            hero.ok(Places.of(foe) != null && Places.of(foe).state[Place.CHEST.ordinal()] == Places.GOING, "It runs from where the hand was: " + states(foe));
            hero.ok(Grey.GREY.pool(hero.p).amount < Grey.GREY.capacity(hero.p) - .9, "It took a streak");
            hero.ok(hurt(foe) == 0, "and hurts nobody");
        });
        hero.after(PRINT_LANDS + PLACE + 3, () -> hero.ok(Places.ready(foe, Place.CHEST) && !Places.old(foe, Place.HEAD), "The chest first: " + states(foe)));
        hero.after(PRINT_LANDS + PLACE * 4 + 8, () -> {
            for (Place at : Place.ALL) hero.ok(Places.ready(foe, at), at + " went old in its turn: " + states(foe));
            hero.ok(hurt(foe) == 0, "Old, and still not hurt");
            tap(hero, GIVE);
        });
        hero.after(PRINT_LANDS + PLACE * 4 + 8 + KNOCK_LANDS + 2, () -> {
            double want = 26 * NewPowers.grown(5);
            hero.ok(Math.abs(hurt(foe) - want) < 1.5, "All four at once, " + want + ": " + hurt(foe));
            for (Place at : Place.ALL) hero.ok(Places.gone(foe, at), at + " is gone");
        });
        hero.finish(PRINT_LANDS + PLACE * 4 + 8 + KNOCK_LANDS + 22, () -> hero.ok(Grey.GREY.pool(hero.p).amount >= Grey.GREY.capacity(hero.p) - .2, "and the dust came home: " + Grey.GREY.pool(hero.p).amount));
    }

    /** A hand kept there: three times as fast. */
    @GameTest(template = "rewind_empty", batch = "entropy.keep", timeoutTicks = 120)
    public static void aHandKeptThereRunsThreeTimesAsFast(GameTestHelper h) {
        NewHero hero = hero(h, 5);
        Pillager foe = hero.foe(0, 2, true);
        hero.check(() -> { at(hero, foe, .6); hold(hero, PRINT); });
        hero.after(Press.HOLD + 3, () -> hero.ok(EntropyService.flagged(hero.p, EntropyService.KEEPING), "The hand stays"));
        hero.after(PLACE + 14, () -> hero.ok(Places.of(foe).count(Places.OLD) >= 2, "Two and more in the time one takes: " + states(foe)));
        hero.after(PLACE + 15, () -> hero.release(PRINT));
        hero.finish(PLACE + 20, () -> hero.ok(!EntropyService.flagged(hero.p, EntropyService.KEEPING) && hurt(foe) == 0, "Lifted when the key is"));
    }

    /** Old hands strike at half, old armour stops nothing, old legs don't jump or run, and old eyes lose whoever is far off. */
    @GameTest(template = "rewind_empty", batch = "entropy.old", timeoutTicks = 120)
    public static void whatIsOldDoesntDoWhatItIsFor(GameTestHelper h) {
        NewHero hero = hero(h, 5), friend = new NewHero(h, NewPowers.ENTROPY, 1);
        Pillager foe = hero.foe(0, 2, true), plain = hero.foe(4, 2, true);
        foe.setNoAi(false); foe.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE)); plain.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
        hero.check(() -> {
            for (Place at : Place.ALL) Places.ripen(hero.p, foe, at);
            double speed = foe.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED), whole = plain.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
            hero.ok(speed < whole * .7, "Slow on old legs: " + speed + " of " + whole);
            hero.ok(foe.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.JUMP_STRENGTH) < .05, "and no jump in them");
            friend.p.setPos(friend.at(12, 2, 4));
            foe.setTarget(friend.p);
            hero.ok(foe.getTarget() != friend.p, "Old eyes don't find whoever is seven blocks off");
            friend.p.setPos(foe.position().add(2, 0, 0));
            float before = friend.p.getHealth();
            friend.p.hurt(friend.p.damageSources().mobAttack(foe), 6);
            float old = before - friend.p.getHealth();
            hero.ok(old > 0 && old < 3.2, "An old hand strikes at half: " + old);
        });
        // Armour, worn from the tick after it was put on: the same small blow on both, small enough to break nothing.
        hero.after(3, () -> {
            float a = foe.getHealth(), b = plain.getHealth();
            foe.hurt(foe.damageSources().playerAttack(friend.p), 2.5F); plain.hurt(plain.damageSources().playerAttack(friend.p), 2.5F);
            hero.ok(a - foe.getHealth() > b - plain.getHealth() + .3, "Old iron stops nothing: " + (a - foe.getHealth()) + " to " + (b - plain.getHealth()));
        });
        hero.finish(5, friend::clean);
    }

    /** It gets on whoever it touches, but never on a friend of the hand, a villager or their dog. */
    @GameTest(template = "rewind_empty", batch = "entropy.spread", timeoutTicks = 200)
    public static void itGoesFromBodyToBodyAndNeverToAFriend(GameTestHelper h) {
        NewHero hero = hero(h, 5);
        Pillager first = hero.foe(0, 4, true), touching = hero.foe(.8, 4, true), apart = hero.foe(4, 4, true);
        var dog = hero.add(EntityType.WOLF.create(h.getLevel()));
        dog.moveTo(first.getX() - .7, first.getY(), first.getZ()); dog.setNoAi(true); dog.setTame(true, false); dog.setOwnerUUID(hero.p.getUUID());
        hero.check(() -> Places.print(hero.p, first, Place.CHEST, Places.How.TOUCH));
        hero.after(PLACE - 4, () -> hero.ok(!Places.any(touching), "Not before anything on it is old"));
        hero.finish(PLACE + 14, () -> {
            hero.ok(Places.any(touching), "Then whoever is touching it has it too");
            hero.ok(!Places.any(apart), "and nobody at arm's length");
            hero.ok(!Places.any(dog), "and never the dog");
        });
    }

    /** With nothing new to take an edge dies in five seconds; what is old rubs clean ten seconds later. */
    @GameTest(template = "rewind_empty", batch = "entropy.dies", timeoutTicks = 560)
    public static void anEdgeWithNothingNewDiesAndItAllComesClean(GameTestHelper h) {
        NewHero hero = hero(h, 5);
        Pillager foe = hero.foe(0, 3, true);
        hero.check(() -> { for (Place at : Place.ALL) Places.ripen(hero.p, foe, at); });
        hero.after(LIVES - 6, () -> hero.ok(Places.of(foe) != null && !Places.of(foe).dead(), "Alive yet"));
        hero.after(LIVES + 14, () -> hero.ok(Places.of(foe).dead() && Places.old(foe, Place.CHEST), "Dead, and what it took is still old"));
        hero.finish(LIVES + STAYS + 24, () -> hero.ok(!Places.any(foe) && hurt(foe) == 0, "Then the rust drops off: " + states(foe)));
    }

    /** All four gone and a hand on it once more: ash. And what a monster wore there is gone for good. */
    @GameTest(template = "rewind_empty", batch = "entropy.ash", timeoutTicks = 80)
    public static void theFifthTouchIsAsh(GameTestHelper h) {
        NewHero hero = hero(h, 5);
        Zombie foe = zombie(hero, 0, 2);
        foe.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(200); foe.setHealth(200);
        foe.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE)); foe.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        hero.check(() -> {
            for (Place at : Place.ALL) Places.ripen(hero.p, foe, at);
            hero.ok(Places.breaks(hero.p, foe, 15, 1) == 4, "All four give way");
            hero.ok(foe.isAlive() && foe.getMainHandItem().isEmpty() && foe.getItemBySlot(EquipmentSlot.CHEST).isEmpty(), "Its sword and its armour with them");
            at(hero, foe, .6); tap(hero, PRINT);
        });
        hero.finish(PRINT_LANDS + 3, () -> hero.ok(!foe.isAlive(), "One more touch and it falls to ash, 200 health or no: " + foe.getHealth()));
    }

    /** A boss is a wall of it: a third as fast, and never ash. */
    @GameTest(template = "rewind_empty", batch = "entropy.boss", timeoutTicks = 160)
    public static void aBossGoesAThirdAsFastAndNeverToAsh(GameTestHelper h) {
        NewHero hero = hero(h, 20);
        var foe = hero.add(EntityType.WITHER.create(h.getLevel()));
        foe.moveTo(hero.p.getX(), hero.p.getY(), hero.p.getZ() + 6); foe.setNoAi(true); foe.setHealth(foe.getMaxHealth());
        hero.check(() -> { hero.ok(Casts.boss(foe), "Fixture: a boss"); hero.ok(Places.print(hero.p, foe, Place.CHEST, Places.How.TOUCH), "It takes a print like anyone"); });
        // A Wither is undead, which doubles it: two thirds.
        hero.after(PLACE + 6, () -> hero.ok(!Places.old(foe, Place.CHEST), "but not in a second and a half: " + states(foe)));
        hero.finish(PLACE * 3 / 2 + 8, () -> {
            hero.ok(Places.old(foe, Place.CHEST), "It does get there: " + states(foe));
            for (Place at : Place.ALL) Places.ripen(hero.p, foe, at);
            float before = foe.getHealth();
            Places.breaks(hero.p, foe, 15, 1);
            foe.invulnerableTime = 0;
            Places.print(hero.p, foe, Place.CHEST, Places.How.TOUCH);
            hero.ok(foe.isAlive() && before - foe.getHealth() < foe.getMaxHealth() * .4, "Broken and touched again it is hurt, not ended: " + (before - foe.getHealth()));
        });
    }

    // ---- What a player keeps

    /** A player's things only stop: nothing is worn out or lost, and none of it stays old past ten seconds. */
    @GameTest(template = "rewind_empty", batch = "entropy.player", timeoutTicks = 300)
    public static void aPlayersThingsOnlyStopAndForTenSeconds(GameTestHelper h) {
        // A fake player can never harm another one (NeoForge says so), so this hero is a real one.
        NewHero hero = new NewHero(h, NewPowers.ENTROPY, 5, true), other = new NewHero(h, NewPowers.AURORA, 5, true);
        other.p.setPos(hero.p.position().add(0, 0, 2));
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD), chest = new ItemStack(Items.NETHERITE_CHESTPLATE);
        // With PvP off every other player is a friend; it goes back, for the ally tests that run later.
        var server = h.getLevel().getServer();
        boolean pvp = server.isPvpAllowed();
        server.setPvpAllowed(true);
        hero.check(() -> {
            try {
            other.p.setItemSlot(EquipmentSlot.MAINHAND, sword.copy()); other.p.setItemSlot(EquipmentSlot.CHEST, chest.copy());
            for (Place at : Place.ALL) Places.ripen(hero.p, other.p, at);
            hero.ok(Places.old(other.p, Place.CHEST), "PvP allows it here: " + states(other.p));
            other.p.setHealth(other.p.getMaxHealth());
            Places.breaks(hero.p, other.p, 15, 1);
            hero.ok(other.p.isAlive() && hurt(other.p) <= 26 * NewPowers.grown(5) * .5 + 1, "It hurts half as much as a monster: " + hurt(other.p));
            hero.ok(ItemStack.matches(other.p.getMainHandItem(), sword) && ItemStack.matches(other.p.getItemBySlot(EquipmentSlot.CHEST), chest), "and every piece is still there, unworn");
            } finally { server.setPvpAllowed(pvp); }
        });
        hero.finish(PLAYER_MOST + 12, () -> { hero.ok(!Places.any(other.p), "Clean again after ten seconds: " + states(other.p)); other.clean(); });
    }

    /** Wax sheds ten touches, one at a time; gold never takes one at all, until Even Gold. */
    @GameTest(template = "rewind_empty", batch = "entropy.wax", timeoutTicks = 60)
    public static void waxShedsTenAndGoldNeverTurns(GameTestHelper h) {
        NewHero hero = hero(h, 5), late = hero(h, 30, "even_gold");
        Pillager waxed = hero.foe(0, 2, true), gold = hero.foe(3, 2, true);
        ItemStack plate = new ItemStack(Items.IRON_CHESTPLATE); Wax.rub(plate);
        waxed.setItemSlot(EquipmentSlot.CHEST, plate); gold.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.GOLDEN_CHESTPLATE));
        hero.finish(2, () -> {
            for (int i = 0; i < Wax.TOUCHES; i++) hero.ok(!Places.print(hero.p, waxed, Place.CHEST, Places.How.FINGERTIP), "Touch " + i + " slides off");
            hero.ok(waxed.getItemBySlot(EquipmentSlot.CHEST).get(ModItems.WAXED.get()) == null, "and the tenth takes the last of it");
            hero.ok(Places.print(hero.p, waxed, Place.CHEST, Places.How.FINGERTIP) && Places.of(waxed).state[Place.CHEST.ordinal()] != Places.FRESH, "The eleventh takes");
            Places.print(hero.p, gold, Place.CHEST, Places.How.TOUCH);
            hero.ok(Places.of(gold) == null || Places.of(gold).state[Place.CHEST.ordinal()] == Places.FRESH, "It goes round gold: " + states(gold));
            Places.left(gold);
            late.ok(Places.print(late.p, gold, Place.CHEST, Places.How.TOUCH) && Places.of(gold).state[Place.CHEST.ordinal()] == Places.GOING, "Even gold");
            late.clean();
        });
    }

    // ---- Bare Hand

    /** Put up as the blow comes: it does nothing, and the blade that struck is old and breaks. */
    @GameTest(template = "rewind_empty", batch = "entropy.catch", timeoutTicks = 80)
    public static void aBlowIsCaughtInThePalmAndTheBladeBreaks(GameTestHelper h) {
        NewHero hero = hero(h, 5);
        Zombie foe = zombie(hero, 0, 1.8);
        foe.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_AXE));
        hero.check(() -> { Grey.GREY.pool(hero.p).amount = 1; tap(hero, HAND); });
        hero.after(3, () -> { hero.p.hurt(hero.p.damageSources().mobAttack(foe), 9); hero.ok(hero.p.getHealth() == hero.p.getMaxHealth(), "Not a scratch: " + hero.p.getHealth()); });
        hero.after(10, () -> hero.ok(foe.getMainHandItem().isEmpty() && Places.gone(foe, Place.HOLDS), "The axe is in flakes: " + states(foe)));
        hero.after(12, () -> { hero.p.hurt(hero.p.damageSources().mobAttack(foe), 4); hero.ok(hero.p.getHealth() < hero.p.getMaxHealth(), "One catch, one blow: the next one lands"); });
        hero.finish(24, () -> hero.ok(Grey.GREY.pool(hero.p).amount >= 2, "Whatever it caught came up the arm: " + Grey.GREY.pool(hero.p).amount));
    }

    /** Both palms held up: arrows get there old. Never fire, light or sound. */
    @GameTest(template = "rewind_empty", batch = "entropy.palms", timeoutTicks = 100)
    public static void heldPalmsRotShotsAndLetFireThrough(GameTestHelper h) {
        NewHero hero = hero(h, 5);
        Pillager foe = hero.foe(0, 9, true);
        Arrow[] shot = new Arrow[1];
        hero.check(() -> hold(hero, HAND));
        hero.after(Press.HOLD + 4, () -> { hero.ok(EntropyService.flagged(hero.p, EntropyService.PALMS), "Both palms are up"); shot[0] = hero.arrow(foe, new Vec3(0, 1.4, 7), new Vec3(0, 0, -1.4)); });
        hero.after(Press.HOLD + 14, () -> {
            hero.ok(shot[0].isRemoved() && hero.p.getHealth() == hero.p.getMaxHealth(), "It came apart in the air");
            hero.p.hurt(hero.p.damageSources().onFire(), 2);
            hero.ok(hero.p.getHealth() < hero.p.getMaxHealth(), "It stops things, not fire");
            hero.release(HAND);
        });
        hero.finish(Press.HOLD + 18, () -> hero.ok(!EntropyService.flagged(hero.p, EntropyService.PALMS), "Down with the key"));
    }

    /** Hands down as you fall: the ground goes to powder and takes it. */
    @GameTest(template = "rewind_empty", batch = "entropy.soften", timeoutTicks = 80)
    public static void theGroundTakesTheFall(GameTestHelper h) {
        NewHero hero = hero(h, 5);
        hero.check(() -> { hero.lift(3); tap(hero, HAND); });
        hero.after(6, () -> { hero.p.setPos(hero.p.position().subtract(0, 3, 0)); hero.p.setOnGround(true); hero.p.causeFallDamage(30, 1, hero.p.damageSources().fall()); });
        hero.finish(12, () -> { hero.ok(hero.p.getHealth() == hero.p.getMaxHealth(), "Thirty blocks and nothing: " + hero.p.getHealth()); hero.ok(!Surfaces.patches().isEmpty(), "in soft ground"); });
    }

    // ---- Give Way

    /** Nothing old to break is only a palm; leaning on one breaks everything old behind it in turn. */
    @GameTest(template = "rewind_empty", batch = "entropy.lean", timeoutTicks = 100)
    public static void aLeanGoesThroughThemOneAfterAnother(GameTestHelper h) {
        NewHero hero = hero(h, 5), other = hero(h, 5);
        other.p.setPos(other.at(9, 2, 2));
        Pillager fresh = other.foe(0, 2, true), a = hero.foe(0, 2, true), b = hero.foe(0, 2.7, true), c = hero.foe(0, 3.4, true);
        hero.check(() -> {
            for (Pillager t : new Pillager[]{a, b, c}) Places.ripen(hero.p, t, Place.CHEST);
            hold(hero, GIVE); tap(other, GIVE);
        });
        hero.after(KNOCK_LANDS + 1, () -> {
            hero.ok(Math.abs(hurt(fresh) - 3 * NewPowers.grown(5)) < 1, "A palm on nothing old: " + hurt(fresh));
            hero.ok(hurt(a) > 9 && hurt(b) == 0, "The one in front gives way first: " + hurt(a) + ", " + hurt(b));
        });
        hero.after(Press.HOLD + LEAN_STEP * 3, () -> hero.release(GIVE));
        hero.finish(Press.HOLD + LEAN_STEP * 3 + 4, () -> { hero.ok(hurt(b) > 9 && hurt(c) > 9, "then the one behind, then the one behind that: " + hurt(b) + ", " + hurt(c)); other.clean(); });
    }

    /** Fingers in, and a piece off whole; it is thrown at the next one. */
    @GameTest(template = "rewind_empty", batch = "entropy.hook", timeoutTicks = 100)
    public static void aPieceIsPulledOffAndThrown(GameTestHelper h) {
        NewHero hero = hero(h, 6);
        // The far one stands off to the throwing hand's side, clear of the near one.
        Pillager foe = hero.foe(0, 2, true), far = hero.foe(-4, 8, true);
        hero.check(() -> {
            foe.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
            Places.ripen(hero.p, foe, Place.CHEST);
            at(hero, foe, .6);
            hero.p.setShiftKeyDown(true); tap(hero, GIVE); hero.p.setShiftKeyDown(false);
        });
        hero.after(HOOK_LANDS + 2, () -> {
            hero.ok(Spoils.held(hero.p) != null && Spoils.held(hero.p).stuff() == Stuff.IRON, "It is in the hand");
            Grey.GREY.pool(hero.p).amount = 0;
            hero.look(Casts.centre(far)); hero.ready(); tap(hero, PASS);
        });
        hero.finish(HOOK_LANDS + 2 + SCRAPE + 14, () -> {
            hero.ok(Spoils.held(hero.p) == null, "and gone from it");
            hero.ok(hurt(far) >= 6 * NewPowers.grown(6) - .5 && Places.any(far), "It hurts and it is a print: " + hurt(far) + " " + states(far));
        });
    }

    /** Heels down on old ground: it caves in under them, their legs go, and the ground is back twenty seconds later. */
    @GameTest(template = "rewind_empty", batch = "entropy.stomp", timeoutTicks = 520)
    public static void oldGroundCavesInUnderThemAndComesBack(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        Pillager foe = hero.foe(0, 4, true);
        BlockPos under = BlockPos.containing(foe.position().add(0, -.5, 0));
        var was = h.getLevel().getBlockState(under);
        hero.check(() -> tap(hero, GROUND));
        hero.after(Press.HOLD + FAN + 6, () -> {
            hero.ok(Surfaces.old(h.getLevel(), under, hero.p), "The ground they stand on is old: " + h.getLevel().getBlockState(under));
            hero.ok(Places.any(foe) && Places.of(foe).state[Place.LEGS.ordinal()] != Places.FRESH, "and it is up their legs: " + states(foe));
            hero.lift(2); hero.ready(); tap(hero, GIVE);
        });
        hero.after(Press.HOLD + FAN + 9, () -> { hero.p.setPos(hero.p.position().subtract(0, 2, 0)); hero.p.setOnGround(true); });
        hero.after(Press.HOLD + FAN + 22, () -> {
            hero.ok(air(hero, under), "It is a hole: " + h.getLevel().getBlockState(under));
            hero.ok(Places.gone(foe, Place.LEGS) && hurt(foe) > 5, "and their legs went: " + states(foe));
            foe.discard();
        });
        hero.finish(Press.HOLD + FAN + 22 + WALL_BACK + 30, () -> hero.ok(h.getLevel().getBlockState(under).equals(was), "Back as it was: " + h.getLevel().getBlockState(under)));
    }

    // ---- Hand It On

    /** Thrown at one, it runs in the family; and every other edge goes to one body. */
    @GameTest(template = "rewind_empty", batch = "entropy.family", timeoutTicks = 100)
    public static void thrownItRunsInTheFamily(GameTestHelper h) {
        NewHero hero = hero(h, 6, "runs_in_the_family");
        Pillager foe = hero.foe(0, 8, true), kin = hero.foe(4, 8.6, true);
        Zombie odd = zombie(hero, -3, 8);
        hero.check(() -> { hero.look(Casts.centre(foe)); tap(hero, PASS); });
        hero.finish(SCRAPE + 24, () -> {
            hero.ok(Places.any(foe), "It lands eight blocks off: " + states(foe));
            hero.ok(Places.any(kin), "and comes up on its kin");
            hero.ok(!Places.any(odd), "and on nobody else");
            hero.ok(Grey.GREY.pool(hero.p).amount < Grey.GREY.capacity(hero.p) - 1.7, "for two streaks: " + Grey.GREY.pool(hero.p).amount);
        });
    }

    /** One taken hold of and walked into its friends. */
    @GameTest(template = "rewind_empty", batch = "entropy.walk", timeoutTicks = 100)
    public static void heldYouWalkItIntoItsFriends(GameTestHelper h) {
        NewHero hero = hero(h, 6);
        Pillager foe = hero.foe(0, 1.8, true), next = hero.foe(0, 2.6, true);
        hero.check(() -> { at(hero, foe, .6); hold(hero, PASS); });
        hero.after(SCRAPE + 12, () -> { hero.ok(EntropyService.flagged(hero.p, EntropyService.WALKING) && Captives.is(foe, Captives.How.HELD), "It is walked"); hero.ok(Places.any(foe) && Places.any(next), "and whoever it meets has it: " + states(next)); hero.release(PASS); });
        hero.finish(SCRAPE + 18, () -> hero.ok(!EntropyService.flagged(hero.p, EntropyService.WALKING) && !Captives.bound(foe), "Let go, it is thrown"));
    }

    /** Sneaking: poison out of a friend and up your arms. */
    @GameTest(template = "rewind_empty", batch = "entropy.draw", timeoutTicks = 80)
    public static void poisonComesOutOfAFriendAsStreaks(GameTestHelper h) {
        NewHero hero = hero(h, 6), friend = new NewHero(h, NewPowers.AURORA, 5, true);
        friend.p.setPos(hero.p.position().add(0, 0, 3)); hero.ally(friend);
        hero.check(() -> {
            Grey.GREY.pool(hero.p).amount = 0;
            friend.p.addEffect(new MobEffectInstance(MobEffects.POISON, 400)); friend.p.addEffect(new MobEffectInstance(MobEffects.WITHER, 400)); friend.p.setHealth(10);
            hero.look(friend.p.position().add(0, 1, 0)); hero.p.setShiftKeyDown(true); tap(hero, PASS); hero.p.setShiftKeyDown(false);
        });
        hero.finish(TAKE + 4, () -> {
            hero.ok(!friend.p.hasEffect(MobEffects.POISON) && !friend.p.hasEffect(MobEffects.WITHER) && friend.p.getHealth() > 11, "Clean and better: " + friend.p.getHealth());
            hero.ok(Grey.GREY.pool(hero.p).amount >= 2, "Two streaks of it: " + Grey.GREY.pool(hero.p).amount);
            friend.clean();
        });
    }

    // ---- Old Ground and walls

    /** Sneaking at a wall: a way through three blocks of it, back where it was twenty seconds later. */
    @GameTest(template = "rewind_empty", batch = "entropy.wall", timeoutTicks = 520)
    public static void aWallLetsYouThroughAndComesBack(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        BlockPos foot = wall(hero, 2, 3, Blocks.STONE_BRICKS.defaultBlockState());
        hero.check(() -> { hero.look(Vec3.atCenterOf(foot.above())); hero.p.setShiftKeyDown(true); tap(hero, GROUND); hero.p.setShiftKeyDown(false); });
        hero.after(PRINT_LANDS + 20, () -> { for (int y = 0; y < 2; y++) for (int d = 0; d < 3; d++) hero.ok(air(hero, foot.offset(0, y, d)), "A way through at " + y + ", " + d); hero.ok(!air(hero, foot.offset(2, 0, 0)), "and no more than that"); });
        hero.finish(PRINT_LANDS + 24 + WALL_BACK + 30, () -> { for (int y = 0; y < 2; y++) for (int d = 0; d < 3; d++) hero.ok(h.getLevel().getBlockState(foot.offset(0, y, d)).is(Blocks.STONE_BRICKS), "Back at " + y + ", " + d); });
    }

    /** At a run, straight at brick: gone before they get there. Never the living rock. */
    @GameTest(template = "rewind_empty", batch = "entropy.run", timeoutTicks = 80)
    public static void atARunWallsAreGoneBeforeYouGetThere(GameTestHelper h) {
        NewHero hero = hero(h, 6), early = hero(h, 2);
        early.p.setPos(early.at(10, 2, 2));
        BlockPos too = wall(early, 5, 1, Blocks.BRICKS.defaultBlockState()), brick = wall(hero, 5, 1, Blocks.BRICKS.defaultBlockState());
        for (int i = 1; i <= 12; i++) hero.after(i, () -> { for (NewHero who : new NewHero[]{hero, early}) { who.p.setSprinting(true); who.p.setOnGround(true); if (who.p.getZ() < brick.getZ() - .4) who.p.setPos(who.p.position().add(0, 0, .28)); } });
        hero.finish(22, () -> {
            hero.ok(air(hero, brick) && air(hero, brick.above()), "Brick at Level 6");
            hero.ok(!air(hero, too), "but not at Level 2");
            hero.ok(!Surfaces.made(Blocks.STONE.defaultBlockState()) && !Surfaces.made(Blocks.DIRT.defaultBlockState()) && !Surfaces.made(Blocks.OAK_LOG.defaultBlockState()), "The ground and the trees are never a wall");
            early.clean();
        });
    }

    // ---- Gone Grey and its price

    /** Both keys at full: touches for nothing and an edge in a quarter of a second; and then the same on them. */
    @GameTest(template = "rewind_empty", batch = "entropy.grey", timeoutTicks = 420)
    public static void goneGreyIsPaidForWithTheSame(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        Pillager foe = hero.foe(0, 2, true);
        hero.check(() -> { hold(hero, PRINT); hero.press(HAND); hero.release(PRINT); hero.release(HAND); hero.ok(Grey.GREY.surging(hero.p), "Both hands start it"); at(hero, foe, .6); });
        hero.after(6, () -> { hero.ready(); tap(hero, PRINT); });
        hero.after(6 + PRINT_LANDS + 9, () -> hero.ok(Places.old(foe, Place.CHEST), "Old in a quarter of a second: " + states(foe)));
        hero.after(40, () -> { hero.ready(); foe.setPos(foe.position().add(0, 0, 12)); hero.press(PRINT); hero.press(HAND); hero.release(PRINT); hero.release(HAND); });
        hero.after(44, () -> {
            hero.ok(!Grey.GREY.surging(hero.p) && Places.worn(hero.p), "Ended with nobody to give it to, it is theirs");
            for (Place at : Place.ALL) hero.ok(Places.old(hero.p, at), at + " is old");
            hero.ok(hero.p.getHealth() == hero.p.getMaxHealth(), "It takes no health");
        });
        hero.finish(44 + WORN + 6, () -> hero.ok(!Places.worn(hero.p), "Six seconds"));
    }

    /** Both hands on a foe: it takes the lot, and there is nothing left to pay. */
    @GameTest(template = "rewind_empty", batch = "entropy.given", timeoutTicks = 100)
    public static void givenAwayItCostsNothing(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        Zombie foe = zombie(hero, 0, 2);
        hero.check(() -> hero.ok(Grey.GREY.surge(hero.p, false), "Grey"));
        hero.after(20, () -> { at(hero, foe, .6); hero.press(PRINT); hero.press(HAND); hero.release(PRINT); hero.release(HAND); });
        hero.finish(34, () -> { hero.ok(!foe.isAlive(), "It is ash"); hero.ok(!Places.worn(hero.p) && !Grey.GREY.surging(hero.p), "and it cost them nothing"); });
    }

    // ---- The fighting style

    /** Inside: toward the blow, under the arm, and out behind it. */
    @GameTest(template = "rewind_empty", batch = "entropy.inside", timeoutTicks = 60)
    public static void theDodgeGoesInAndOutBehind(GameTestHelper h) {
        NewHero hero = hero(h, 5);
        Pillager foe = hero.foe(0, 2.6, true);
        Vec3 from = hero.p.position();
        hero.check(() -> Casts.start(new OpenHandStyle.Inside(hero.p, foe, 1)));
        // A fixture player isn't moved by what it is pushed with: walk it the way its client would.
        for (int i = 1; i <= 8; i++) hero.after(i, () -> hero.p.setPos(hero.p.position().add(hero.p.getDeltaMovement().multiply(1, 0, 1))));
        hero.finish(12, () -> hero.ok(hero.p.getZ() > foe.getZ() + .5 && hero.p.position().distanceTo(from) < 6, "Out behind it: " + hero.p.position().subtract(foe.position())));
    }

    /** Two palms land one after the other: the first doesn't send them out of reach of the second. */
    @GameTest(template = "rewind_empty", batch = "entropy.style", timeoutTicks = 60)
    public static void theFirstPalmLeavesThemInReachOfTheSecond(GameTestHelper h) {
        NewHero hero = hero(h, 5);
        Pillager foe = hero.foe(0, 1.8, false);
        foe.goalSelector.removeAllGoals(g -> true); foe.targetSelector.removeAllGoals(g -> true);
        hero.check(() -> { hero.look(Casts.centre(foe)); com.jayptucker.heroesevolved.combat.FightingStyles.strikeInput(hero.p, foe.getId()); });
        hero.finish(9, () -> { hero.ok(hurt(foe) > 0, "It lands: " + hurt(foe)); hero.ok(foe.distanceTo(hero.p) < 2.9, "and they're still there: " + foe.distanceTo(hero.p)); });
    }

    // ---- The tree

    /** Rust crosses a gap to iron; Blunt breaks a blade on its next blow; Thin Walls lets a friend's shot through. */
    @GameTest(template = "rewind_empty", batch = "entropy.rust", timeoutTicks = 120)
    public static void rustRunsAcrossAGapAndBladesBreakOnTheNextBlow(GameTestHelper h) {
        NewHero hero = hero(h, 10, "rust_runs", "blunt"), other = new NewHero(h, NewPowers.AURORA, 5);
        Pillager foe = hero.foe(0, 3, true), iron = hero.foe(2.6, 3, true), bare = hero.foe(-2.6, 3, true);
        hero.check(() -> {
            foe.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE)); iron.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
            foe.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
            Places.ripen(hero.p, foe, Place.CHEST); Places.ripen(hero.p, foe, Place.HOLDS);
            other.p.setPos(other.at(12, 2, 8));
            other.p.hurt(other.p.damageSources().mobAttack(foe), 6);
        });
        hero.finish(10, () -> {
            hero.ok(Places.gone(foe, Place.HOLDS), "The blade broke on whoever it hit: " + states(foe));
            hero.ok(Places.any(iron) && Places.of(iron).state[Place.HEAD.ordinal()] != Places.FRESH, "Rust reached the helmet: " + states(iron));
            hero.ok(!Places.any(bare), "and not bare skin across the same gap");
            other.clean();
        });
    }

    /** It gives way only where it tries: still, it loses nothing; each thing it does goes. */
    @GameTest(template = "rewind_empty", batch = "entropy.taken", timeoutTicks = 260)
    public static void takenApartByWhatItTries(GameTestHelper h) {
        NewHero hero = hero(h, 20, "taken_apart"), still = hero(h, 20, "taken_apart");
        still.p.setPos(still.at(9, 2, 2));
        Pillager foe = hero.foe(0, 2, true), calm = still.foe(0, 2, true);
        hero.check(() -> { at(hero, foe, .6); at(still, calm, .6); tap(hero, "entropy_taken_apart"); tap(still, "entropy_taken_apart"); });
        hero.after(HEART + 6, () -> { hero.ok(TakenApart.waiting(hero.p), "The hands are down"); hero.ready(); hero.ok(hero.press(PRINT) != AbilityUseResult.SUCCESS, "and stay down"); hero.release(PRINT); hero.p.hurt(hero.p.damageSources().mobAttack(foe), 8); hero.ok(hero.p.getHealth() == hero.p.getMaxHealth(), "The blow comes apart in the doing"); });
        hero.after(HEART + 18, () -> hero.ok(Places.gone(foe, Place.HOLDS), "The hand it swung with: " + states(foe)));
        hero.after(HEART + 20, () -> foe.setPos(foe.position().add(.3, 0, 0)));
        hero.after(HEART + 24, () -> hero.ok(Places.gone(foe, Place.LEGS), "The leg it stepped on: " + states(foe)));
        hero.finish(TAKEN + TAKEN_PUSH + 6, () -> {
            hero.ok(hurt(foe) > 25, "And then one finger: " + hurt(foe));
            hero.ok(Places.of(calm) == null || Places.of(calm).count(Places.GONE) <= 4 && hurt(calm) < hurt(foe), "Whoever kept still lost least: " + hurt(calm));
            still.clean();
        });
    }

    /** The hand comes down on whoever is under it; between two fingers is safe. */
    @GameTest(template = "rewind_empty", batch = "entropy.handful", timeoutTicks = 200)
    public static void theHandfulClosesOnWhoeverIsUnderIt(GameTestHelper h) {
        NewHero hero = hero(h, 20, "handful");
        hero.p.setPos(hero.at(5, 2, 0));
        // One under the palm; one between the two outer fingers, a block and a half up them.
        double out = .37 * HANDFUL, up = .30 * HANDFUL;
        Pillager under = hero.foe(0, HANDFUL_FAR - 1.6, true), clear = hero.foe(out, HANDFUL_FAR + up, true);
        hero.check(() -> { hero.ok(EntropyGeometry.hand(out / HANDFUL, up / HANDFUL, .03) < 0 && EntropyGeometry.hand(-out / HANDFUL, up / HANDFUL, .03) < 0, "Fixture: one stands between two fingers"); tap(hero, "entropy_handful"); });
        hero.after(HANDFUL_SINK - 4, () -> hero.ok(hurt(under) == 0 && !Places.any(under), "It fills first, and can be walked out of"));
        hero.after(HANDFUL_SINK + 4, () -> { for (Place at : Place.ALL) hero.ok(Places.of(under) != null && Places.of(under).state[at.ordinal()] >= Places.GOING, "All of it going: " + states(under)); });
        hero.finish(HANDFUL_SINK + HANDFUL_HOLD + HANDFUL_FIST + 4, () -> { hero.ok(hurt(under) > 40 && Places.of(under).count(Places.GONE) == 4, "The fist closes: " + hurt(under) + " " + states(under)); hero.ok(hurt(clear) == 0 && !Places.any(clear), "and between the fingers is safe: " + hurt(clear)); });
    }

    /** Felled, it comes down the way it was pushed. */
    @GameTest(template = "rewind_empty", batch = "entropy.undercut", timeoutTicks = 100)
    public static void aPillarComesDownOnThem(GameTestHelper h) {
        NewHero hero = hero(h, 10, "undercut");
        BlockPos foot = BlockPos.containing(hero.p.position().add(0, .1, 2));
        for (int y = 0; y < 6; y++) h.getLevel().setBlockAndUpdate(foot.above(y), Blocks.STONE_BRICKS.defaultBlockState());
        Pillager foe = hero.foe(0, 6, true), aside = hero.foe(4, 5, true);
        hero.check(() -> { hero.look(Vec3.atCenterOf(foot.above())); tap(hero, "entropy_undercut"); });
        hero.finish(8 + EntropyNodes.TOPPLE + 6, () -> {
            for (int y = 1; y < 6; y++) hero.ok(air(hero, foot.above(y)), "Down: " + y);
            hero.ok(!air(hero, foot), "and the stump it was cut from still stands");
            hero.ok(hurt(foe) >= 9 && Places.any(foe), "on whoever was in its way: " + hurt(foe));
            hero.ok(hurt(aside) == 0, "and nobody beside it");
        });
    }

    // ---- The Supers

    /** Everything Goes: old as it runs out, and nothing falls until it comes back. */
    @GameTest(template = "rewind_empty", batch = "entropy.everything", timeoutTicks = 200)
    public static void everythingWaitsForTheEdgeToComeBack(GameTestHelper h) {
        NewHero hero = hero(h, 15);
        Pillager near = hero.foe(0, 4, true), far = hero.foe(4, 8, true);
        int back = 12 + EVERYTHING_OUT + EVERYTHING_STILL;
        BlockPos trunk = BlockPos.containing(hero.p.position().add(-3, .1, 5));
        for (int y = 0; y < 3; y++) h.getLevel().setBlockAndUpdate(trunk.above(y), Blocks.OAK_LOG.defaultBlockState());
        hero.check(() -> hero.ok(Ultimates.start(EntropyUltimates.OFFENSE.factory().make(hero.p, 5, near)), "It starts"));
        hero.after(back - 2, () -> { hero.ok(Places.ready(near) && Places.ready(far), "Everything is old: " + states(near) + states(far)); hero.ok(hurt(near) == 0 && hurt(far) == 0, "and nothing has fallen"); hero.ok(!air(hero, trunk) && !air(hero, trunk.above(2)), "not the tree either"); });
        hero.finish(EntropyUltimates.EverythingGoes.TICKS + 4, () -> { hero.ok(hurt(near) > 30 && hurt(far) > 30, "It comes back and takes it all: " + hurt(near) + ", " + hurt(far)); hero.ok(air(hero, trunk) && air(hero, trunk.above(2)), "and the tree with it"); hero.ok(hero.p.isAlive() && !Ultimates.running(hero.p), "and they stand up again"); });
    }

    /** Nothing Lands: a blade folds on a sleeve, TNT coughs. */
    @GameTest(template = "rewind_empty", batch = "entropy.nothing", timeoutTicks = 260)
    public static void nothingLands(GameTestHelper h) {
        NewHero hero = hero(h, 15);
        Pillager foe = hero.foe(0, 2, true);
        PrimedTnt bomb = new PrimedTnt(h.getLevel(), hero.p.getX() + 3, hero.p.getY(), hero.p.getZ() + 3, null);
        bomb.setFuse(60);
        hero.check(() -> { hero.add(bomb); hero.ok(Ultimates.start(EntropyUltimates.DEFENSE.factory().make(hero.p, 5, null)), "It starts"); });
        hero.after(20, () -> { hero.p.hurt(hero.p.damageSources().mobAttack(foe), 25); hero.ok(hero.p.getHealth() == hero.p.getMaxHealth(), "Twenty-five folds: " + hero.p.getHealth()); hero.ok(bomb.isRemoved(), "The TNT coughed"); hero.arrow(foe, new Vec3(0, 1.4, 6), new Vec3(0, 0, -1)); });
        hero.after(34, () -> hero.ok(hero.p.getHealth() == hero.p.getMaxHealth() && Places.gone(foe, Place.HOLDS), "and so did the blade: " + states(foe)));
        hero.finish(NOTHING_LANDS + 6, () -> { hero.p.invulnerableTime = 0; hero.p.hurt(hero.p.damageSources().mobAttack(foe), 6); hero.ok(hero.p.getHealth() < hero.p.getMaxHealth(), "Ten seconds"); });
    }

    // ---- Hidden

    /** TNT rots, a baby grows up, a golem remembers, a lever seizes, a statue isn't looked at. */
    @GameTest(template = "rewind_empty", batch = "entropy.hidden", timeoutTicks = 120)
    public static void theRightThingTouched(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        Zombie baby = zombie(hero, 3, 2); baby.setBaby(true);
        Creeper creeper = hero.add(EntityType.CREEPER.create(h.getLevel()));
        creeper.moveTo(hero.p.getX() + 5, hero.p.getY(), hero.p.getZ() + 6); creeper.ignite();
        IronGolem golem = hero.add(EntityType.IRON_GOLEM.create(h.getLevel()));
        golem.moveTo(hero.p.getX() - 2.5, hero.p.getY(), hero.p.getZ() + 2.5); golem.setNoAi(true); golem.setHealth(20);
        BlockPos post = BlockPos.containing(hero.p.position().add(0, 1.1, 2)), copper = post.west(0).below();
        h.getLevel().setBlockAndUpdate(post, Blocks.STONE.defaultBlockState()); h.getLevel().setBlockAndUpdate(copper, Blocks.COPPER_BLOCK.defaultBlockState());
        BlockPos lever = post.north();
        h.getLevel().setBlockAndUpdate(lever, Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, net.minecraft.world.level.block.state.properties.AttachFace.WALL).setValue(LeverBlock.FACING, Direction.NORTH));
        hero.check(() -> {
            Places.print(hero.p, baby, Place.CHEST, Places.How.TOUCH);
            hero.ok(!baby.isBaby() && Techniques.found(hero.p, NewPowers.ENTROPY, "act_your_age"), "It acts its age");
            Places.print(hero.p, creeper, Place.CHEST, Places.How.TOUCH);
            hero.look(golem.position().add(0, 1.4, 0)); hero.p.setShiftKeyDown(true); tap(hero, PASS);
            hero.look(Vec3.atCenterOf(lever)); hero.ready(); tap(hero, PRINT);
        });
        hero.after(6, () -> {
            hero.ok(golem.getHealth() == golem.getMaxHealth() && golem.isPlayerCreated(), "The golem is whole, and remembers");
            hero.ok(HiddenHands.seized(h.getLevel(), lever), "The lever is rusted solid");
            h.getLevel().setBlockAndUpdate(lever, h.getLevel().getBlockState(lever).cycle(LeverBlock.POWERED));
            hero.look(Vec3.atCenterOf(copper)); hero.ready(); tap(hero, PRINT);
        });
        hero.after(10, () -> {
            hero.ok(!h.getLevel().getBlockState(lever).getValue(LeverBlock.POWERED), "It won't be moved");
            hero.ok(h.getLevel().getBlockState(copper).is(Blocks.EXPOSED_COPPER), "Copper is a step older for good: " + h.getLevel().getBlockState(copper));
            hero.p.setShiftKeyDown(false); golem.discard(); baby.discard();
            Dust.hurry(hero.p);
        });
        hero.after(20, () -> { hero.ok(Dust.statue(hero.p), "A statue"); Pillager foe = hero.foe(0, 8, true); foe.setTarget(hero.p); hero.ok(foe.getTarget() != hero.p, "nobody looks twice at"); hero.ready(); tap(hero, HAND); hero.ok(!Dust.statue(hero.p), "until it moves"); });
        hero.finish(60, () -> hero.ok(creeper.isRemoved() || HiddenHands.isDud(creeper), "The creeper only coughed; nothing here is broken: " + hero.p.getHealth()));
    }

    // ---- Other powers

    /** Sunlight on something old crumbles it; an old land is years; rust gives Aurora twice as much. */
    @GameTest(template = "rewind_empty", batch = "entropy.others", timeoutTicks = 60)
    public static void lightCrumblesItAndExileIsYears(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        Pillager lit = hero.foe(0, 3, true), exiled = hero.foe(3, 3, true), rusty = hero.foe(-3, 3, true);
        hero.finish(2, () -> {
            Places.ripen(hero.p, lit, Place.CHEST);
            Places.lit(hero.p, lit);
            hero.ok(Places.gone(lit, Place.CHEST) && hurt(lit) > 4, "Dried right out: " + states(lit));
            Places.wither(hero.p, exiled);
            hero.ok(Places.any(exiled), "Years in an old land");
            rusty.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
            hero.ok(!Places.rusted(rusty), "Bright iron");
            Places.ripen(hero.p, rusty, Place.CHEST);
            hero.ok(Places.rusted(rusty), "Rusted iron");
        });
    }

    /** More streaks as the power grows. */
    /** The console's row: fill, age, and all of it off again. */
    @GameTest(template = "rewind_empty", batch = "entropy.admin", timeoutTicks = 60)
    public static void theConsoleAgesThemAndPutsItAllBack(GameTestHelper h) {
        NewHero hero = hero(h, 5);
        Pillager foe = hero.foe(0, 3, true);
        var server = h.getLevel().getServer();
        hero.finish(2, () -> {
            var row = AdminEvents.describe(server, hero.p).stream().filter(e -> e.id().equals("entropy")).findFirst().orElseThrow();
            hero.ok(row.starts().size() == 2 && row.scope().length() <= 128, "Its row, with both controls");
            Grey.GREY.pool(hero.p).amount = 0;
            hero.ok(AdminEvents.start(server, hero.p, "entropy", 0).contains("every streak is back") && Grey.GREY.pool(hero.p).amount >= 4, "Fill gives every streak back");
            hero.ok(AdminEvents.start(server, hero.p, "entropy", 1).contains("old in all four places") && Places.of(foe).count(Places.OLD) == 4, "Old in every place: " + states(foe));
            hero.ok(AdminEvents.describe(server, hero.p).stream().anyMatch(e -> e.id().equals("entropy") && e.active()), "Active now");
            hero.ok(AdminEvents.start(server, null, "entropy", 1).contains("select an online player"), "It needs a player");
            AdminEvents.cancel(server, hero.p, "entropy");
            hero.ok(Places.of(foe) == null, "Cancel takes it all off: " + states(foe));
        });
    }

    @GameTest(template = "rewind_empty", batch = "entropy.grows")
    public static void theArmsHoldMoreAsItGrows(GameTestHelper h) {
        for (int[] w : new int[][]{{1, 4}, {9, 4}, {10, 6}, {20, 8}, {30, 10}}) { NewHero hero = hero(h, w[0]); hero.check(() -> hero.ok(Grey.GREY.capacity(hero.p) == w[1], "Level " + w[0] + ": " + Grey.GREY.capacity(hero.p))); hero.clean(); }
        h.succeed();
    }
}

package com.jayptucker.heroesevolved.telekinesis;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.telekinesis.KineticMoves.Move;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.function.Consumer;

import static com.jayptucker.heroesevolved.telekinesis.KineticGeometry.*;
import static com.jayptucker.heroesevolved.telekinesis.KineticKeysGameTests.*;

/** What a far hand can do with whatever's in it, and that what's in it is real: nobody's lost it, and nobody's got two of it. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class KineticHandsGameTests {
    // ---- What they're holding
    @GameTest(template = T, batch = "hands.shield", timeoutTicks = 80)
    public static void aShieldGetsInTheWayByItself(GameTestHelper h) {
        NewHero n = hero(h, 6);
        Pillager t = n.foe(0, 2.5, true);
        n.check(() -> give(n, new ItemStack(Items.SHIELD)));
        n.after(16, () -> n.ok(!n.p.hurt(n.p.damageSources().mobAttack(t), 6) || n.p.getHealth() == n.p.getMaxHealth(), "It hits the shield: " + n.p.getHealth()));
        n.after(18, () -> {
            n.ok(n.p.getHealth() == n.p.getMaxHealth() && FarHands.last(n.p).stack.getDamageValue() > 0, "Not a mark on them, and there's one on the shield: " + n.p.getHealth() + ", " + FarHands.last(n.p).stack.getDamageValue());
            n.p.invulnerableTime = 0;
            n.p.hurt(n.p.damageSources().mobAttack(t), 6);
        });
        n.finish(20, () -> n.ok(n.p.getHealth() < n.p.getMaxHealth(), "It needs a second and a half before the next one"));
    }
    @GameTest(template = T, batch = "hands.bow", timeoutTicks = 100)
    public static void aBowWantsTheOtherHandForTheStringAndTheirOwnArrows(GameTestHelper h) {
        NewHero n = hero(h, 6);
        Pillager t = n.foe(0, 9, true);
        n.check(() -> {
            give(n, new ItemStack(Items.BOW));
            look(n, t);
            KineticMoves.uses(n.p, true);
            n.ok(n.told.contains("arrows"), "They haven't got any arrows: " + n.told);
            n.p.getInventory().add(new ItemStack(Items.ARROW, 4));
            KineticMoves.uses(n.p, true);
            n.ok(FarHands.freeHands(n.p) == 0, "One to hold it and one to pull");
        });
        n.finish(DRAW + 14, () -> n.ok(NewHero.hurt(t) >= 5 && n.p.getInventory().countItem(Items.ARROW) == 3, "A full draw, and that's one arrow gone: " + NewHero.hurt(t) + ", " + n.p.getInventory().countItem(Items.ARROW)));
    }
    @GameTest(template = T, batch = "hands.bucket", timeoutTicks = 80)
    public static void aBucketPoursAndFillsWhereTheyreLooking(GameTestHelper h) {
        NewHero n = hero(h, 6);
        for (int x = 4; x < 7; x++) for (int z = 7; z < 10; z++) if (x != 5 || z == 9) h.setBlock(x, 2, z, Blocks.STONE);
        BlockPos in = h.absolutePos(new BlockPos(5, 2, 8));
        n.check(() -> { give(n, new ItemStack(Items.WATER_BUCKET)); n.look(Vec3.atBottomCenterOf(in)); });
        n.after(12, () -> { KineticMoves.uses(n.p, true); n.ok(h.getLevel().getBlockState(in).is(Blocks.WATER) && FarHands.last(n.p).stack.is(Items.BUCKET), "Poured: " + h.getLevel().getBlockState(in) + ", " + n.told); });
        n.finish(30, () -> { KineticMoves.uses(n.p, true); n.ok(!h.getLevel().getFluidState(in).isSource() && FarHands.last(n.p).stack.is(Items.WATER_BUCKET), "and back in the bucket: " + h.getLevel().getBlockState(in) + ", " + n.told); });
    }
    @GameTest(template = T, batch = "hands.light", timeoutTicks = 60)
    public static void aTorchGoesOnAheadAndNothingsLeftBehind(GameTestHelper h) {
        NewHero n = hero(h, 6);
        n.check(() -> { give(n, new ItemStack(Items.TORCH)); look(n, 0, 1.4, 9); });
        n.after(12, () -> KineticMoves.uses(n.p, true));
        n.after(24, () -> n.ok(FarHands.last(n.p).lit != null && FarHands.last(n.p).at.z > n.p.getZ() + 4, "It's out there, and it's lit: " + (FarHands.last(n.p).at.z - n.p.getZ()) + ", " + FarHands.last(n.p).lit));
        n.finish(30, () -> {
            FarHand f = FarHands.last(n.p);
            FarHands.home(f);
            n.ok(f.lit == null && all(n, Items.TORCH) == 1 && BlockPos.betweenClosedStream(n.p.blockPosition().offset(-6, 0, -2), n.p.blockPosition().offset(6, 5, 9)).noneMatch(b -> h.getLevel().getBlockState(b).is(Blocks.TORCH)), "It never was a block: " + all(n, Items.TORCH));
        });
    }
    @GameTest(template = T, batch = "hands.potion", timeoutTicks = 80)
    public static void aPotionBreaksWhereItsThrown(GameTestHelper h) {
        NewHero n = hero(h, 6);
        Pillager t = n.foe(0, 7, true);
        n.check(() -> { give(n, PotionContents.createItemStack(Items.SPLASH_POTION, Potions.POISON)); look(n, t); });
        n.after(10, () -> { KineticMoves.uses(n.p, true); n.ok(FarHands.holding(n.p).isEmpty(), "Gone"); });
        n.finish(40, () -> n.ok(t.hasEffect(MobEffects.POISON), "All over them"));
    }
    @GameTest(template = T, batch = "hands.club", timeoutTicks = 80)
    public static void somebodyMakesAGoodClub(GameTestHelper h) {
        NewHero n = hero(h, 6);
        Pillager t = n.foe(-2.5, 3, false), o = n.foe(1, 4, false);
        n.check(() -> { look(n, t); n.ok(press(n, Move.GRIP, Press.TAP), "Grip: " + n.told); });
        n.after(14, () -> { look(n, o); KineticMoves.uses(n.p, true); });
        n.finish(34, () -> n.ok(NewHero.hurt(o) >= 3 && FarHands.on(t) != null, "Round, and through them, and they've still got it: " + NewHero.hurt(o)));
    }
    @GameTest(template = T, batch = "hands.heavy", timeoutTicks = 60)
    public static void aBigOneWantsBothAndABossNeverComes(GameTestHelper h) {
        NewHero n = hero(h, 6);
        var golem = EntityType.IRON_GOLEM.create(h.getLevel());
        golem.moveTo(n.p.getX(), n.p.getY(), n.p.getZ() + 5, 180, 0); golem.setNoAi(true); golem.setPlayerCreated(false); golem.setTarget(n.p);
        n.add(golem);
        n.check(() -> {
            give(n, new ItemStack(Items.STICK));
            look(n, golem);
            n.ok(!KineticMoves.takes(n.p) && FarHands.on(golem) == null && n.told.contains("both"), "Not with one: " + n.told);
        });
        n.finish(3, () -> n.ok(all(n, Items.STICK) == 1, "and they've still got what they had"));
    }

    // ---- It's real
    @GameTest(template = T, batch = "hands.blow", timeoutTicks = 60)
    public static void aBigBlowAndOneLetsGo(GameTestHelper h) {
        NewHero n = hero(h, 6), k = hero(h, 10, "telekinesis_white_knuckles", "telekinesis_retrieve");
        k.p.setPos(n.p.position().add(3, 0, 0));
        n.check(() -> {
            give(n, new ItemStack(Items.IRON_AXE)); give(n, new ItemStack(Items.TORCH)); give(k, new ItemStack(Items.GOLDEN_AXE));
            n.p.hurt(n.p.damageSources().generic(), LETS_GO - 2);
            n.ok(FarHands.holding(n.p).size() == 2, "Not for a little one");
            n.p.invulnerableTime = 0; n.p.hurt(n.p.damageSources().generic(), LETS_GO + 1);
            k.p.hurt(k.p.damageSources().generic(), LETS_GO + 1);
            n.ok(FarHands.holding(n.p).size() == 1 && FarHands.last(n.p).stack.is(Items.IRON_AXE) && all(n, Items.TORCH) == 1, "The last thing they took, on the floor: " + FarHands.holding(n.p).size() + ", " + all(n, Items.TORCH));
            n.ok(FarHands.holding(k.p).size() == 1, "White Knuckles never lets go");
        });
        n.finish(3, k::clean);
    }
    @GameTest(template = T, batch = "hands.end", timeoutTicks = 60)
    public static void whenThePowersGoneItsAllBackInTheirPockets(GameTestHelper h) {
        NewHero n = hero(h, 6);
        Pillager t = n.foe(0, 4, false);
        n.check(() -> {
            give(n, new ItemStack(Items.DIAMOND_SWORD));
            look(n, t); n.ok(press(n, Move.GRIP, Press.TAP), "Grip: " + n.told);
            TelekinesisService.stopAll(n.p);
            n.ok(FarHands.holding(n.p).isEmpty() && n.p.getInventory().countItem(Items.DIAMOND_SWORD) == 1 && FarHands.on(t) == null && all(n, Items.DIAMOND_SWORD) == 1, "One sword, and it's theirs: " + all(n, Items.DIAMOND_SWORD));
        });
        n.finish(3, () -> n.ok(!t.isNoGravity() && !TelekinesisService.isHeld(t), "and nobody's floating"));
    }
    /** If the world stops with something in one of them, they've got it when they come back. */
    @GameTest(template = T, batch = "hands.kept", timeoutTicks = 60)
    public static void itsKeptWithThem(GameTestHelper h) {
        NewHero n = hero(h, 6), b = hero(h, 6);
        b.p.setPos(n.p.position().add(3, 0, 0));
        n.check(() -> {
            give(n, new ItemStack(Items.NETHERITE_AXE));
            b.p.getPersistentData().merge(n.p.getPersistentData().copy());
            FarHands.giveBack(b.p);
            n.ok(b.p.getInventory().countItem(Items.NETHERITE_AXE) == 1, "It's in what's saved with them");
            FarHands.giveBack(b.p);
            n.ok(b.p.getInventory().countItem(Items.NETHERITE_AXE) == 1, "once");
            b.p.getInventory().clearContent();
        });
        n.finish(3, b::clean);
    }
    @GameTest(template = T, batch = "hands.pvp", timeoutTicks = 60)
    public static void nothingEverComesOutOfAPlayersHands(GameTestHelper h) {
        NewHero n = other(h, 6, "telekinesis_retrieve", "telekinesis_0_1", "telekinesis_pickpocket"), b = other(h, 6);
        n.pvp();
        b.p.setPos(n.p.position().add(0, 0, 4)); b.p.setYRot(180);
        b.p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_SWORD)); b.p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
        n.check(() -> {
            look(n, b.p);
            n.ok(KineticMoves.lifts(n.p, b.p) && KineticSkills.activate(n.p, KineticSkills.PICKPOCKET, false), "Both of them try: " + n.told);
            n.ok(b.p.getMainHandItem().is(Items.DIAMOND_SWORD) && b.p.getOffhandItem().is(Items.SHIELD) && FarHands.holding(n.p).isEmpty(), "They've still got both");
            n.ok(b.p.getCooldowns().isOnCooldown(Items.SHIELD), "but they'll need a moment");
        });
        n.finish(3, b::clean);
    }
    @GameTest(template = T, batch = "hands.player", timeoutTicks = 100)
    public static void aPlayerIsLooseInTwoSecondsAndAFriendIsNeverHurt(GameTestHelper h) {
        NewHero n = other(h, 6), b = other(h, 6);
        n.pvp();
        b.p.setPos(n.p.position().add(0, 0, 4));
        Wolf dog = friend(n, 2, 3);
        n.check(() -> { look(n, b.p); n.ok(press(n, Move.GRIP, Press.TAP) && FarHands.on(b.p) != null, "Them: " + n.told); look(n, dog); n.ok(press(n, Move.GRIP, Press.TAP) && FarHands.on(dog) != null, "and the dog: " + n.told); });
        n.after(20, () -> { FarHand f = FarHands.on(dog); KineticMoves.throwIt(n.p, f); n.ok(FarHands.on(dog) == null, "Off it goes"); });
        n.finish(HOLDS_PLAYER + 6, () -> { n.ok(FarHands.on(b.p) == null, "Two seconds"); n.ok(NewHero.hurt(dog) == 0 && dog.hasEffect(MobEffects.SLOW_FALLING), "The dog's all right: " + NewHero.hurt(dog)); b.clean(); });
    }

    // ---- Other people's things
    @GameTest(template = T, batch = "hands.chest", timeoutTicks = 60)
    public static void lightFingersTakesOneThingOutOfAChest(GameTestHelper h) {
        NewHero n = hero(h, 6, "telekinesis_retrieve");
        h.setBlock(5, 3, 9, Blocks.CHEST);
        ChestBlockEntity chest = (ChestBlockEntity) h.getBlockEntity(new BlockPos(5, 3, 9));
        chest.setItem(0, new ItemStack(Items.DIAMOND, 3)); chest.setItem(1, new ItemStack(Items.GOLD_INGOT, 4));
        n.check(() -> {
            n.look(Vec3.atCenterOf(h.absolutePos(new BlockPos(5, 3, 9))));
            n.p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GOLD_INGOT));
            n.ok(press(n, Move.GRIP, Press.TAP) && FarHands.last(n.p).stack.is(Items.GOLD_INGOT) && FarHands.last(n.p).stack.getCount() == 4, "More of what's in their hand: " + n.told);
            n.ok(chest.getItem(0).getCount() == 3 && chest.getItem(1).isEmpty(), "and nothing else");
        });
        n.finish(3, () -> n.ok(all(n, Items.GOLD_INGOT) == 5, "Four and one: " + all(n, Items.GOLD_INGOT)));
    }
    /** One finger asks a claim for the click: refused, nothing moves, and it's never taken for breaking anything. */
    @GameTest(template = T, batch = "hands.claim", timeoutTicks = 60)
    public static void aClaimCanRefuseAFinger(GameTestHelper h) {
        NewHero n = hero(h, 6);
        BlockPos at = new BlockPos(5, 2, 7), pos = h.absolutePos(at);
        h.setBlock(at, Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.FLOOR));
        int[] breaks = {0};
        boolean[] claimed = {true};
        Consumer<BlockEvent.BreakEvent> count = e -> { if (e.getPlayer() == n.p) breaks[0]++; };
        Consumer<PlayerInteractEvent.RightClickBlock> claim = e -> { if (claimed[0] && e.getEntity() == n.p && e.getPos().equals(pos)) e.setCanceled(true); };
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, BlockEvent.BreakEvent.class, count);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, PlayerInteractEvent.RightClickBlock.class, claim);
        Runnable off = () -> { NeoForge.EVENT_BUS.unregister(count); NeoForge.EVENT_BUS.unregister(claim); };
        n.look(Vec3.atBottomCenterOf(pos).add(0, .15, 0));
        press(n, Move.SHOVE, Press.SNEAK);
        h.runAfterDelay(16, () -> {
            try {
                n.ok(!h.getBlockState(at).getValue(LeverBlock.POWERED), "It isn't theirs to press");
                claimed[0] = false;
                n.ready();
                n.ok(press(n, Move.SHOVE, Press.SNEAK), "Shove: " + n.told);
            } catch (RuntimeException | AssertionError e) { off.run(); n.clean(); throw e; }
        });
        h.runAfterDelay(34, () -> {
            off.run();
            n.check(() -> n.ok(h.getBlockState(at).getValue(LeverBlock.POWERED) && breaks[0] == 0, "Allowed, it's on, and nobody's broken anything: " + breaks[0]));
            n.clean();
            h.succeed();
        });
    }

    // ---- Eight Hands
    @GameTest(template = T, batch = "hands.eight", timeoutTicks = 60)
    public static void withEightTheyCanHoldEightAndThenThereAreTwoAgain(GameTestHelper h) {
        NewHero n = hero(h, 20);
        n.check(() -> {
            Fingers.FINGERS.surge(n.p, true);
            FarHands.grow(n.p, EIGHT);
            for (int i = 0; i < EIGHT; i++) give(n, new ItemStack(Items.BRICK));
            n.ok(FarHands.holding(n.p).size() == EIGHT, "Eight: " + FarHands.holding(n.p).size());
        });
        n.after(4, () -> { Fingers.FINGERS.endSurge(n.p); FarHands.grow(n.p, HANDS); });
        n.finish(8, () -> n.ok(FarHands.room(n.p) == HANDS && all(n, Items.BRICK) == EIGHT, "Two, and nothing's lost: " + FarHands.room(n.p) + ", " + all(n, Items.BRICK)));
    }

    // ---- Things nobody tells them
    @GameTest(template = T, batch = "hands.net", timeoutTicks = 100)
    public static void stringInEachHandsANet(GameTestHelper h) {
        NewHero n = hero(h, 6);
        Pillager t = n.foe(0, 4, false);
        n.check(() -> {
            give(n, new ItemStack(Items.STRING)); give(n, new ItemStack(Items.STRING));
            look(n, 0, 1, 4);
            n.ok(KineticHidden.strings(n.p) && press(n, Move.CLAP, Press.TAP), "Clap: " + n.told);
        });
        n.finish(30, () -> n.ok(com.jayptucker.heroesevolved.newpower.Techniques.found(n.p, ModAbilities.TELEKINESIS_ID, KineticHidden.NET) && NewHero.hurt(t) == 0, "It's a net"));
    }
    @GameTest(template = T, batch = "hands.dog", timeoutTicks = 60)
    public static void oneFingerOnTheirDog(GameTestHelper h) {
        NewHero n = hero(h, 6);
        Wolf dog = friend(n, 0, 4);
        n.check(() -> { look(n, dog); n.ok(press(n, Move.SHOVE, Press.SNEAK), "Shove: " + n.told); });
        n.finish(20, () -> n.ok(dog.hasEffect(MobEffects.MOVEMENT_SPEED) && com.jayptucker.heroesevolved.newpower.Techniques.found(n.p, ModAbilities.TELEKINESIS_ID, KineticHidden.DOG), "It's delighted"));
    }
}

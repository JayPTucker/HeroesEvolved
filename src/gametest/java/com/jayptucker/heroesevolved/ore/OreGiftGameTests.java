package com.jayptucker.heroesevolved.ore;

import com.jayptucker.heroesevolved.harness.LoadedGround;
import com.jayptucker.heroesevolved.helix.EclipseArmour;
import com.jayptucker.heroesevolved.helix.HelixItems;
import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.nights.Nights;
import com.jayptucker.heroesevolved.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.List;

/**
 * What the four ores do for whoever wears them, sets them in an Eclipse Chestplate or puts them down (docs/new-ores.md):
 * Polarite bends shots and pulls, Dayglass burns the dead and mends, Nightglass hides in the dark, Ballast isn't moved.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class OreGiftGameTests {
    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    private static void wear(LivingEntity body, List<DeferredItem<OreArmorItem>> set) {
        for (int i = 0; i < 4; i++) body.setItemSlot(SLOTS[i], set.isEmpty() ? ItemStack.EMPTY : new ItemStack(set.get(i).get()));
    }

    /** An Eclipse Chestplate with {@code gift}'s core in it. */
    private static ItemStack cored(Gift gift, boolean charged) {
        ItemStack chest = charged ? EclipseArmour.charged(HelixItems.ECLIPSE_CUIRASS.get()) : new ItemStack(HelixItems.ECLIPSE_CUIRASS.get());
        chest.set(OreItems.CORE.get(), gift);
        return chest;
    }

    private static Zombie zombie(NewHero hero, double x, double z) {
        Zombie dead = EntityType.ZOMBIE.create(hero.h.getLevel());
        dead.moveTo(hero.p.getX() + x, hero.p.getY(), hero.p.getZ() + z, 0, 0);
        dead.setPersistenceRequired();
        dead.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        dead.setBaby(false);
        dead.setNoAi(true);
        return hero.add(dead);
    }

    @GameTest(template = "rewind_empty", batch = "ore.gift.set")
    public static void onlyAWholeSetOrAWakingCoreGivesItsGift(GameTestHelper h) {
        NewHero hero = new NewHero(h, NewPowers.SUNBORN, 5);
        ServerPlayer p = hero.p;
        hero.finish(1, () -> {
            wear(p, OreItems.BALLAST_ARMOR);
            hero.ok(Gifts.set(p) == Gift.WEIGHT && Gifts.has(p, Gift.WEIGHT) && !Gifts.has(p, Gift.NIGHT), "Four pieces of Ballast give Ballast's");
            p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(OreItems.NIGHTGLASS_ARMOR.getFirst().get()));
            hero.ok(Gifts.set(p) == null, "Three and one of another give nothing");
            wear(p, List.of());
            p.setItemSlot(EquipmentSlot.CHEST, cored(Gift.NIGHT, true));
            hero.ok(Gifts.core(p) == Gift.NIGHT && Gifts.has(p, Gift.NIGHT), "A charged Eclipse Chestplate wakes its core");
            p.setItemSlot(EquipmentSlot.CHEST, cored(Gift.NIGHT, false));
            hero.ok(Gifts.core(p) == null, "A dormant one's sleeps");
        });
    }

    @GameTest(template = "rewind_empty", batch = "ore.gift.set")
    public static void aCoreGoesInAndTheOldOneComesOut(GameTestHelper h) {
        NewHero hero = new NewHero(h, NewPowers.SUNBORN, 5);
        hero.finish(1, () -> {
            ItemStack chest = EclipseArmour.charged(HelixItems.ECLIPSE_CUIRASS.get());
            ItemStack[] held = {new ItemStack(OreItems.POLARITE_CORE.get())};
            SlotAccess cursor = SlotAccess.of(() -> held[0], s -> held[0] = s);
            hero.ok(Gifts.swap(chest, held[0], hero.p, cursor) && chest.get(OreItems.CORE.get()) == Gift.POLARITE && held[0].isEmpty(), "It goes in");
            held[0] = new ItemStack(ModItems.INHERITANCE_CORE.get());
            hero.ok(Gifts.swap(chest, held[0], hero.p, cursor) && chest.get(OreItems.CORE.get()) == Gift.INHERITANCE && held[0].is(OreItems.POLARITE_CORE.get()), "Another takes its place, and it comes out: " + held[0]);
            held[0] = ItemStack.EMPTY;
            hero.ok(Gifts.swap(chest, held[0], hero.p, cursor) && !chest.has(OreItems.CORE.get()) && held[0].is(ModItems.INHERITANCE_CORE.get()), "An empty cursor takes it out: " + held[0]);
            hero.ok(!Gifts.swap(new ItemStack(HelixItems.ECLIPSE_HELM.get()), new ItemStack(OreItems.POLARITE_CORE.get()), hero.p, cursor), "Only the chestplate holds one");
            hero.ok(!Gifts.swap(chest, new ItemStack(Items.DIRT), hero.p, cursor), "And only a core goes in");
        });
    }

    @GameTest(template = "rewind_empty", batch = "ore.gift.polarite")
    public static void polariteBendsAboutHalfTheShotsAndPullsWhatLiesRound(GameTestHelper h) {
        NewHero hero = new NewHero(h, NewPowers.SUNBORN, 5);
        ServerPlayer p = hero.p;
        hero.finish(1, () -> {
            var foe = hero.foe(3, 6, true);
            int bent = 0, bentBare = 0;
            for (int i = 0; i < 200; i++) {
                if (i == 100) wear(p, OreItems.POLARITE_ARMOR);
                Arrow shot = hero.arrow(foe, new Vec3(0, 1, 1), new Vec3(0, 0, -2));
                Vec3 was = shot.getDeltaMovement();
                if (EventHooks.onProjectileImpact(shot, new EntityHitResult(p))) {
                    if (i < 100) bentBare++; else bent++;
                    hero.ok(Math.abs(shot.getDeltaMovement().length() - was.length()) < .01 && shot.getDeltaMovement().normalize().dot(was.normalize()) < .8, "It turns aside and keeps its speed: " + shot.getDeltaMovement());
                }
                shot.discard();
            }
            hero.ok(bentBare == 0 && bent > 25 && bent < 75, "About half of a hundred, and none without it: " + bent + ", " + bentBare);
            wear(p, List.of());

            ItemEntity near = hero.add(new ItemEntity(h.getLevel(), p.getX() + 6, p.getY(), p.getZ(), new ItemStack(Items.IRON_INGOT), 0, 0, 0));
            near.setNoPickUpDelay();
            ItemEntity thrown = hero.add(new ItemEntity(h.getLevel(), p.getX() + 3, p.getY(), p.getZ(), new ItemStack(Items.IRON_INGOT), 0, 0, 0));
            thrown.setPickUpDelay(40);
            ItemStack magnet = new ItemStack(OreItems.POLARITE_MAGNET.get());
            p.setItemInHand(InteractionHand.MAIN_HAND, magnet);
            magnet.inventoryTick(h.getLevel(), p, 0, true);
            hero.ok(near.getDeltaMovement().equals(Vec3.ZERO), "Switched off it does nothing");
            magnet.use(h.getLevel(), p, InteractionHand.MAIN_HAND);
            hero.ok(MagnetItem.on(magnet), "Used, it is on");
            p.setShiftKeyDown(true);
            magnet.inventoryTick(h.getLevel(), p, 0, true);
            hero.ok(near.getDeltaMovement().equals(Vec3.ZERO), "Nor while they sneak");
            p.setShiftKeyDown(false);
            magnet.inventoryTick(h.getLevel(), p, 0, true);
            hero.ok(near.getDeltaMovement().x < -.1 && thrown.getDeltaMovement().equals(Vec3.ZERO), "It pulls what lies about and not what was just thrown down: " + near.getDeltaMovement());
        });
    }

    @GameTest(template = "rewind_empty", batch = "ore.gift.daylight", timeoutTicks = 80)
    public static void dayglassBurnsTheDeadAndALampIsTheSun(GameTestHelper h) {
        NewHero hero = new NewHero(h, NewPowers.SUNBORN, 5);
        ServerPlayer p = hero.p;
        BlockPos lamp = p.blockPosition().offset(3, 0, 3);
        hero.check(() -> {
            h.getLevel().setDayTime(18000);
            hero.ok(!Nights.sheltered(h.getLevel(), lamp), "Nothing keeps the night off here yet");
            wear(p, OreItems.DAYGLASS_ARMOR);
            Zombie dead = zombie(hero, 0, 1.5);
            var living = hero.foe(0, 2.5, true);
            p.hurt(p.damageSources().mobAttack(dead), 4);
            p.invulnerableTime = 0;
            p.hurt(p.damageSources().mobAttack(living), 4);
            hero.ok(dead.isOnFire() && dead.getHealth() < dead.getMaxHealth() && !living.isOnFire(), "A dead thing that strikes its wearer burns, and a living one doesn't: " + dead.getHealth());
            dead.discard();
            h.getLevel().setBlockAndUpdate(lamp, OreItems.DAYLIGHT_LAMP.get().defaultBlockState());
        });
        Zombie[] by = new Zombie[1];
        hero.after(2, () -> {
            by[0] = zombie(hero, 0, 5);
            hero.ok(Nights.sheltered(h.getLevel(), lamp.offset(20, 0, 0)) && !Nights.sheltered(h.getLevel(), lamp.offset(40, 0, 0)), "An Endborn stays 24 blocks from a lamp");
            hero.ok(Sunglass.sunlit(p), "Its light is sunlight to who stands in it");
        });
        h.runAfterDelay(40, () -> {
            hero.check(() -> hero.ok(by[0].isOnFire() || by[0].getHealth() < by[0].getMaxHealth(), "The dead in its light burn"));
            h.getLevel().removeBlock(lamp, false);
            hero.clean();
            h.succeed();
        });
    }

    @GameTest(template = "rewind_empty", batch = "ore.gift.night", timeoutTicks = 100)
    public static void nightglassHidesItsWearerInTheDarkUntilTheyStrike(GameTestHelper h) {
        NewHero hero = new NewHero(h, NewPowers.SHADE, 5, true);
        ServerPlayer p = hero.p;
        BlockPos on = p.blockPosition();
        // A closed room, and a torch in it for the second half.
        for (BlockPos b : BlockPos.betweenClosed(on.offset(-3, 0, -3), on.offset(3, 4, 3)))
            if (b.getX() == on.getX() - 3 || b.getX() == on.getX() + 3 || b.getZ() == on.getZ() - 3 || b.getZ() == on.getZ() + 3 || b.getY() == on.getY() + 4) h.getLevel().setBlockAndUpdate(b.immutable(), Blocks.STONE.defaultBlockState());
        Monster[] foe = new Monster[1];
        hero.after(20, () -> {
            wear(p, OreItems.NIGHTGLASS_ARMOR);
            hero.ok(Unlit.light(h.getLevel(), on.above()) <= Unlit.DARK, "Dark in here: " + Unlit.light(h.getLevel(), on.above()));
            foe[0] = hero.foe(2.3, 2.3, true);
            hero.ok(Unlit.hidden(p) && Unlit.from(p, foe[0]), "The dark hides them");
            foe[0].setTarget(p);
            hero.ok(foe[0].getTarget() == null, "So nothing can go for them");
            foe[0].setLastHurtByMob(p);
            foe[0].setTarget(p);
            hero.ok(foe[0].getTarget() == p, "But who they struck knows");
            foe[0].setTarget(null);
            foe[0].setLastHurtByMob(null);
            p.setLastHurtMob(foe[0]);
            hero.ok(!Unlit.hidden(p), "And a blow gives them away for a while");
            p.setLastHurtMob(null);
            hero.ok(Unlit.hidden(p), "Until it is forgotten");
            h.getLevel().setBlockAndUpdate(on.offset(1, 0, 1), Blocks.TORCH.defaultBlockState());
        });
        h.runAfterDelay(50, () -> {
            hero.check(() -> hero.ok(!Unlit.hidden(p), "In the light they are only somebody in armour: " + Unlit.light(h.getLevel(), on.above())));
            for (BlockPos b : BlockPos.betweenClosed(on.offset(-3, 0, -3), on.offset(3, 4, 3))) h.getLevel().removeBlock(b.immutable(), false);
            hero.clean();
            h.succeed();
        });
    }

    @GameTest(template = "rewind_empty", batch = "ore.gift.weight", timeoutTicks = 80, skyAccess = true)
    public static void ballastIsNotMovedAndLandsHard(GameTestHelper h) {
        NewHero hero = new NewHero(h, NewPowers.HEAVYWEIGHT, 5);
        ServerPlayer p = hero.p;
        BlockPos block = p.blockPosition().offset(8, 0, 8);
        // The block stands just past the arena. Where the arena ends on a chunk's edge that is ground nobody holds: the block
        // still pulls there, but the phantom over it never ticks and hangs where it was put (one full run on GitHub).
        LoadedGround.hold(h, block.offset(-8, 0, -8), block.offset(8, 0, -8), block.offset(-8, 0, 8), block.offset(8, 0, 8));
        hero.check(() -> {
            var foe = hero.foe(2, 0, true);
            hero.ok(!Weight.rooted(p) && !CommonHooks.onLivingKnockBack(p, 1, 1, 0).isCanceled(), "Anybody is knocked back");
            wear(p, OreItems.BALLAST_ARMOR);
            hero.ok(CommonHooks.onLivingKnockBack(p, 1, 1, 0).isCanceled(), "Not in a set of Ballast");
            var fall = CommonHooks.onLivingFall(p, 12, 1);
            hero.ok(fall != null && Math.abs(fall[1] - 1 / 3F) < .01, "A long fall costs them a third: " + (fall == null ? null : fall[1]));
            hero.ok(NewHero.hurt(foe) > 4, "And lands on whoever stands there: " + NewHero.hurt(foe));
            float before = foe.getHealth();
            CommonHooks.onLivingFall(p, 2, 1);
            hero.ok(foe.getHealth() == before, "A hop is a hop");
            wear(p, List.of());
            h.getLevel().setBlockAndUpdate(block, OreItems.BALLAST_BLOCK.get().defaultBlockState());
            var beside = hero.foe(8, 6, true);
            hero.ok(Weight.rooted(beside) && !Weight.rooted(p), "Round a Block of Ballast nobody is, and out of its reach they are");
        });
        Phantom[] up = new Phantom[1];
        double[] from = new double[1], last = new double[1], low = new double[1], most = new double[1];
        hero.after(2, () -> {
            up[0] = EntityType.PHANTOM.create(h.getLevel());
            up[0].moveTo(Vec3.atBottomCenterOf(block).add(1, 9, 0));
            hero.add(up[0]);
            from[0] = last[0] = low[0] = up[0].getY();
        });
        h.onEachTick(() -> {
            if (up[0] == null) return;
            double y = up[0].getY();
            most[0] = Math.max(most[0], last[0] - y);
            low[0] = Math.min(low[0], y);
            last[0] = y;
        });
        // Left alone, one phantom in five swoops 4 blocks down in this time, and one that was pulled can climb back out of it. So not
        // where it ends, but the pull itself: .57 to .74 of a block down in one tick, where wings alone made at most .31 (100 of each).
        h.runAfterDelay(44, () -> {
            hero.check(() -> hero.ok(most[0] > .45 && from[0] - low[0] > 2, "What flies over it is dragged down: " + most[0] + " in one tick, " + (from[0] - low[0]) + " in all"));
            h.getLevel().removeBlock(block, false);
            hero.clean();
            h.succeed();
        });
    }

    @GameTest(template = "rewind_empty", batch = "ore.gift.inheritance")
    public static void anInheritanceCoreStopsOneDeathAndThenRests(GameTestHelper h) {
        NewHero hero = new NewHero(h, NewPowers.SUNBORN, 5, true);
        ServerPlayer p = hero.p;
        hero.finish(1, () -> {
            p.setItemSlot(EquipmentSlot.CHEST, cored(Gift.INHERITANCE, true));
            p.hurt(p.damageSources().generic(), 500);
            hero.ok(p.isAlive() && Math.abs(p.getHealth() - p.getMaxHealth() * Inheritance.LEFT) < .01, "The blow that would have ended them doesn't: " + p.getHealth());
            hero.ok(EclipseArmour.charge(p) == 0, "It takes all the armour's Corona");
            // Charged again, it is still resting.
            EclipseArmour.set(p.getItemBySlot(EquipmentSlot.CHEST), EclipseArmour.CUIRASS);
            hero.ok(p.getItemBySlot(EquipmentSlot.CHEST).getOrDefault(OreItems.CORE_RESTS.get(), 0L) > p.server.overworld().getGameTime() + Inheritance.RESTS - 20, "It rests ten minutes");
            p.invulnerableTime = 0;
            p.removeAllEffects();
            p.hurt(p.damageSources().generic(), 500);
            hero.ok(p.getHealth() <= 0, "And the next one ends them: " + p.getHealth());
            p.setHealth(p.getMaxHealth());
        });
    }
}

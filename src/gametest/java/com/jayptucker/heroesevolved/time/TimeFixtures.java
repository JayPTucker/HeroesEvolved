package com.jayptucker.heroesevolved.time;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.registry.ModItems;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** What Space-Time's tests share: a hero with it, blows, seconds on the dial, and everything put back after. */
public final class TimeFixtures {
    static NewHero hero(GameTestHelper h, int level, String... nodes) { return hero(h, level, false, nodes); }

    static NewHero hero(GameTestHelper h, int level, boolean real, String... nodes) {
        String[] ids = new String[nodes.length];
        for (int i = 0; i < nodes.length; i++) ids[i] = TimeNodes.id(nodes[i]);
        NewHero hero = new NewHero(h, ModAbilities.TIME_MANIPULATION_ID, level, real, ids);
        TimeNodes.seen(hero.p);
        return hero;
    }

    /** The same with Hiro's sword drawn. */
    static NewHero swordsman(GameTestHelper h, int level, String... nodes) {
        NewHero hero = hero(h, level, nodes);
        ItemStack sword = new ItemStack(ModItems.HIRO_SWORD.get());
        hero.p.setItemInHand(InteractionHand.MAIN_HAND, sword);
        // Nobody ticks a test's player, so what it holds is put on it here.
        sword.forEachModifier(net.minecraft.world.entity.EquipmentSlot.MAINHAND, (attribute, modifier) -> {
            var on = hero.p.getAttribute(attribute);
            if (on != null) on.addOrUpdateTransientModifier(modifier);
        });
        hero.rest();
        return hero;
    }

    static void seconds(NewHero hero, int n) { for (int i = 0; i < n; i++) Dial.DIAL.add(hero.p); }
    static int seconds(NewHero hero) { return Dial.DIAL.count(hero.p); }

    static void hit(NewHero hero, LivingEntity foe, float amount) {
        foe.invulnerableTime = 0;
        foe.hurt(hero.p.damageSources().playerAttack(hero.p), amount);
    }
    static void struckBy(LivingEntity t, LivingEntity foe, float amount) {
        t.invulnerableTime = 0;
        t.hurt(foe.damageSources().mobAttack(foe), amount);
    }

    static void at(NewHero hero, LivingEntity foe) { hero.look(foe.getBoundingBox().getCenter()); }

    static void hold(NewHero hero, String move) {
        hero.ready();
        var result = hero.press(move);
        hero.ok(result == com.jayptucker.heroesevolved.ability.AbilityUseResult.SUCCESS, move + " casts: " + result + " (" + hero.told + ")");
    }
    static void tap(NewHero hero, String move) { hold(hero, move); hero.release(move); }

    static boolean near(double a, double b, double by) { return Math.abs(a - b) <= by; }

    /** For the sweep of every press: a thing to trade with, and seconds to spend. */
    public static void stage(NewHero hero, String move, Press how) {
        seconds(hero, 3);
        if (move.equals("time_trade_places") && how == Press.SNEAK) {
            ItemEntity thing = new ItemEntity(hero.h.getLevel(), hero.p.getX(), hero.p.getY() + 1.2, hero.p.getZ() + 2.5, new ItemStack(Items.CLOCK));
            thing.setNoGravity(true); thing.setNeverPickUp(); thing.setDeltaMovement(0, 0, 0);
            hero.add(thing);
        }
    }

    public static void forget(ServerPlayer p) {
        if (!SpaceTimeService.wields(p)) return;
        StoppedClock.forget(p); Shortcut.forget(p); TimeStopService.stop(p); TimeSlowService.stop(p);
        SecondSelf.stop(p);
        SpaceTimeService.forget(p); TimeMoves.forget(p);
        SingularityService.forget(p);
    }
}

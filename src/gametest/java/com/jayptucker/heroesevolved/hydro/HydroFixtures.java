package com.jayptucker.heroesevolved.hydro;

import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.newpower.Press;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** What a move of Hydrokinesis's wants to find before it can be pressed, and water of the same size wherever the test world stands. */
public final class HydroFixtures {
    private HydroFixtures() {}

    /** A cow of it: neither the ground a test runs on nor its neighbour's pool decides. */
    public static void cow(ServerPlayer p) {
        if (Waters.size(p) != HydroGeometry.DOG) return;
        p.getInventory().setItem(8, new ItemStack(Items.WATER_BUCKET));
        Waters.pour(p);
        p.getInventory().setItem(8, ItemStack.EMPTY);
    }
    /** Their water, lying here. */
    public static Waters.Body lay(ServerPlayer p, Vec3 at) {
        Waters.Body b = Waters.pick(p);
        Waters.stopWork(b);
        Waters.set(b, Waters.Shape.LYING, at, at, 0, List.of());
        return b;
    }

    /** The whirlpool, held until it has stood up; and let down again. No server tick is needed for either. */
    public static void spout(ServerPlayer p) {
        Press.down(p, HydroMoves.Move.WHIRL.key);
        HydroMoves.press(p, HydroMoves.Move.WHIRL, Press.TAP);
        Whirls.Whirl whirl = com.jayptucker.heroesevolved.newpower.Casts.running(p, Whirls.Whirl.class);
        whirl.age = Press.HOLD;
        whirl.tick();
        Press.up(p, HydroMoves.Move.WHIRL.key);
    }
    public static void bringDown(ServerPlayer p) {
        com.jayptucker.heroesevolved.newpower.Casts.running(p, Whirls.Whirl.class).stop();
    }

    public static void stage(NewHero hero, LivingEntity foe, String move, Press how) {
        cow(hero.p);
        // There is nothing to call while it is round their waist.
        if (move.equals(HydroMoves.Move.CALL.key) && (how == Press.TAP || how == Press.DODGE)) lay(hero.p, hero.p.position().add(0, 0, 7));
        // A tide sent, and arms that fetch, want a friend in the way of the look.
        if (how == Press.SNEAK && (move.equals(HydroMoves.Move.CALL.key) || move.equals(HydroMoves.Move.OCTOPUS.key))) com.jayptucker.heroesevolved.newpower.NewPowerSweepGameTests.friend(hero, .2, 2.5);
    }
}

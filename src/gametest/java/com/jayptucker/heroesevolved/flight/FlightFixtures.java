package com.jayptucker.heroesevolved.flight;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.flight.FlightMoves.Move;
import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.newpower.Press;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;

/** Somebody with Flight. No client moves a test's player, so whatever speed the server gives them is flown here, a tick at a time. */
final class FlightFixtures {
    static final Vec3 AHEAD = new Vec3(0, 0, 1);
    private FlightFixtures() {}

    static NewHero hero(GameTestHelper h, int level, String... nodes) { return flown(new NewHero(h, ModAbilities.FLIGHT_ID, level, nodes)); }
    static NewHero real(GameTestHelper h, int level, String... nodes) { return flown(new NewHero(h, ModAbilities.FLIGHT_ID, level, true, nodes)); }
    private static NewHero flown(NewHero hero) {
        var p = hero.p;
        Height.HEIGHT.pool(p);
        // A test is walled in, with a lid on. Nobody can fly in that.
        for (var at : net.minecraft.core.BlockPos.betweenClosed(net.minecraft.core.BlockPos.containing(hero.h.getBounds().getMinPosition()).offset(-1, -1, -1), net.minecraft.core.BlockPos.containing(hero.h.getBounds().getMaxPosition()).offset(1, 1, 1)))
            if (hero.h.getLevel().getBlockState(at).is(net.minecraft.world.level.block.Blocks.BARRIER)) hero.h.getLevel().removeBlock(at.immutable(), false);
        hero.h.onEachTick(() -> {
            if (!p.isAlive() || !(FlightService.hasActiveSession(p) || FlightMoves.drives(p) || Height.limp(p))) return;
            p.move(MoverType.SELF, p.getDeltaMovement());
        });
        return hero;
    }
    /** Up in the air and flying, as fast as {@code fallen} blocks make them, and going {@code way}. */
    static void up(NewHero hero, double high, double fallen, Vec3 way) {
        hero.lift(high);
        if (!FlightService.hasActiveSession(hero.p)) FlightService.startFlightSession(hero.p, 0);
        going(hero, fallen, way);
    }
    static void going(NewHero hero, double fallen, Vec3 way) {
        Height.Body b = Height.HEIGHT.body(hero.p);
        b.last = hero.p.position(); b.step = way; b.speed = way.length(); b.fall = -way.y;
        b.pool.amount = fallen;
    }
    static boolean press(NewHero hero, Move move, Press how) { return FlightMoves.press(hero.p, move, how); }
    /** Presses it, and goes on holding it down. */
    static boolean hold(NewHero hero, Move move, Press how) { Press.down(hero.p, move.key); return press(hero, move, how); }
    static void release(NewHero hero, Move move) { FlightMoves.release(hero.p, move); }
    static void near(NewHero hero, double is, double want, String what) { hero.ok(Math.abs(is - want) < .6, what + ": " + is + ", not " + want); }
}

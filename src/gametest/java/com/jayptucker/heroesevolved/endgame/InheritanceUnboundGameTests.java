package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.story.sylar.Unbound;
import com.jayptucker.heroesevolved.time.OwnClock;
import com.jayptucker.heroesevolved.time.TemporalMobTime;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import othermod.Traps;

import java.util.ArrayList;
import java.util.List;

/**
 * The End's Sylar and other mods' traps ({@code story/sylar/Unbound}; the rest of it is in {@code story/sylar/UnboundGameTests}):
 * a cage, a jar, a Super, his copies; and the Dragon he is wearing, which no jar or stasis field of theirs has either.
 */
@GameTestHolder("heroesevolved") @PrefixGameTestTemplate(false)
public final class InheritanceUnboundGameTests {
    private InheritanceUnboundGameTests() {}

    private static void clean(GameTestHelper h) { Traps.STASIS.clear(); OwnClock.clear(); EndBattleGameTests.clean(h); }
    private static Runnable step(GameTestHelper h, Runnable step) {
        return () -> { try { step.run(); } catch (RuntimeException | AssertionError error) { clean(h); throw error; } };
    }

    @GameTest(template = "rewind_empty", batch = "endgame_unbound", timeoutTicks = 500)
    public static void noCageOrJarHoldsHimInTheEnd(GameTestHelper h) {
        clean(h);
        try {
            ServerPlayer trapper = EndBattleGameTests.player(h, 16), friend = EndBattleGameTests.player(h, 16);
            var e = EndBattleGameTests.fight(h, trapper);
            e.join(friend);
            EndBattleGameTests.toSylar(e);
            e.still(false);
            e.duel.rest = 100_000;
            EndBattleGameTests.stand(e, trapper, 14.5, 12.5);
            EndBattleGameTests.stand(e, friend, -16.5, 12.5);
            e.sylar.setPos(12.5, e.duel.stand(12.5, e.data.floor + 12, 9.5), 9.5);
            List<BlockPos> cage = new ArrayList<>();
            h.startSequence()
                    .thenIdle(5)
                    .thenExecute(step(h, () -> {
                        BlockPos feet = e.sylar.blockPosition();
                        e.sylar.setPos(feet.getX() + .5, e.sylar.getY(), feet.getZ() + .5);
                        for (BlockPos at : BlockPos.betweenClosed(feet.offset(-1, 0, -1), feet.offset(1, 3, 1)))
                            if ((at.getX() != feet.getX() || at.getZ() != feet.getZ() || at.getY() == feet.getY() + 3) && e.level.getBlockState(at).isAir()) {
                                e.level.setBlock(at, Blocks.OBSIDIAN.defaultBlockState(), Block.UPDATE_CLIENTS);
                                cage.add(at.immutable());
                            }
                    }))
                    .thenIdle(80)
                    .thenExecute(step(h, () -> {
                        for (BlockPos at : cage) e.level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                        h.assertTrue(e.sylar.unbound().outs() >= 1, "Walled in on his island, he steps out (" + e.sylar.position() + ", " + e.sylar.unbound().status() + ")");
                        h.assertTrue(e.duel.within(e.sylar.position(), 0), "onto ground of his own");
                    }))
                    .thenIdle(Unbound.AGAIN)
                    .thenExecute(step(h, () -> {
                        int outs = e.sylar.unbound().outs();
                        trapper.setPos(e.sylar.position().add(2, 0, 0));
                        trapper.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Traps.JAR));
                        Traps.JAR.caught = 0;
                        trapper.interactOn(e.sylar, InteractionHand.MAIN_HAND);
                        h.assertTrue(Traps.JAR.caught == 0 && !e.sylar.isRemoved() && !Traps.roots(e.sylar, trapper), "No jar has him, and no root");
                        e.sylar.unbound().stepOut(trapper);
                        h.assertTrue(e.sylar.unbound().outs() == outs + 1 && e.sylar.distanceTo(friend) < 10, "He goes to the other one (" + e.sylar.distanceTo(friend) + ")");
                        h.assertTrue(e.duel.nearest() == friend, "and for them");
                        e.duel.rest = 100_000;
                        h.assertTrue(OwnClock.pin(e.sylar) && !TemporalMobTime.advances(e.sylar), "A Super stops him");
                        int clock = e.clock;
                        for (int i = 0; i < 10; i++) e.tick();
                        h.assertTrue(e.clock == clock, "and his whole fight with him");
                        clean(h);
                    }))
                    .thenSucceed();
        } catch (RuntimeException | AssertionError error) { clean(h); throw error; }
    }

    @GameTest(template = "rewind_empty", batch = "endgame_unbound_dragon", timeoutTicks = 200)
    public static void norTheDragonHeIsWearing(GameTestHelper h) {
        clean(h);
        try {
            ServerPlayer p = EndBattleGameTests.player(h, 16);
            var e = EndBattleGameTests.fight(h, p);
            EndBattleGameTests.stand(e, p, 12.5, .5);
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Traps.JAR));
            Traps.JAR.caught = 0;
            p.interactOn(e.dragon, InteractionHand.MAIN_HAND);
            p.interactOn(e.dragon.getSubEntities()[2], InteractionHand.MAIN_HAND);
            h.assertTrue(Traps.JAR.caught == 0 && !e.dragon.isRemoved(), "No jar closes on it, by its body or its parts");
            Traps.STASIS.add(e.dragon.getUUID());
            int ticked = e.dragon.tickCount;
            h.runAfterDelay(20, step(h, () -> {
                h.assertTrue(e.dragon.tickCount >= ticked + 18, "and no field of theirs stops it (" + (e.dragon.tickCount - ticked) + " of 20)");
                clean(h);
                h.succeed();
            }));
        } catch (RuntimeException | AssertionError error) { clean(h); throw error; }
    }
}

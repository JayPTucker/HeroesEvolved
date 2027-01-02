package com.jayptucker.heroesevolved.story.sylar;

import com.jayptucker.heroesevolved.time.OwnClock;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import othermod.Traps;

import java.util.ArrayList;
import java.util.List;


/**
 * Nothing but a power holds Sylar ({@link Unbound}, {@link Meddling}, {@code time/OwnClock}; the user, December 24, 2026):
 * every way another mod takes hold of a creature ({@code othermod/Traps}, which stands outside this mod's packages as a real
 * one does), a cage of blocks, whom he goes for after and the throw; stopped and slowed time; and a Super, which does hold
 * him. In the duel, his hall and the frozen city; the End's are in {@code InheritanceUnboundGameTests}.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class UnboundGameTests {
    private UnboundGameTests() {}

    @GameTest(template = "rewind_empty", batch = "frozencity.unbound", timeoutTicks = 1400)
    public static void inTheFrozenCityTheMomentIsHisAndOnlyASuperStopsHim(GameTestHelper h) {
        var server = h.getLevel().getServer();
        FakePlayer[] owner = new FakePlayer[1], friend = new FakePlayer[1];
        List<BlockPos> cage = new ArrayList<>();
        int[] ticks = new int[1];
        FrozenCityGameTests.toTheStab(h, owner, friend, "fc-unbound", 1400)
                .thenExecute(() -> {
                    OwnClock.clear();
                    SylarEntity s = FrozenCityFight.sylar();
                    h.assertTrue(OwnClock.hold(s, 100) == 0, "Nobody stops him in his own stopped moment");
                    Traps.takes(s);
                    h.assertTrue(!s.isRemoved() && !Traps.roots(s, friend[0]), "and nothing of another mod's holds him");
                    ticks[0] = FrozenCityFight.state().ticks;
                    h.assertTrue(OwnClock.pin(s), "A Super does");
                })
                .thenIdle(OwnClock.PIN - 6)
                .thenExecute(() -> h.assertTrue(FrozenCityFight.state().ticks <= ticks[0] + 1, "His whole fight waits with him (" + (FrozenCityFight.state().ticks - ticks[0]) + ")"))
                .thenIdle(12)
                .thenExecute(() -> {
                    FrozenCityFight.Fight f = FrozenCityFight.state();
                    h.assertTrue(f.ticks > ticks[0] + 1, "and goes on after");
                    f.transition = -1;
                    BlockPos feet = f.sylar.blockPosition();
                    f.sylar.setPos(Vec3.atBottomCenterOf(feet).add(0, f.sylar.getY() - feet.getY(), 0));
                    for (BlockPos at : BlockPos.betweenClosed(feet.offset(-1, 0, -1), feet.offset(1, 3, 1)))
                        if ((at.getX() != feet.getX() || at.getZ() != feet.getZ() || at.getY() >= feet.getY() + 2) && f.level.getBlockState(at).isAir()) {
                            f.level.setBlock(at, Blocks.OBSIDIAN.defaultBlockState(), Block.UPDATE_CLIENTS);
                            cage.add(at.immutable());
                        }
                })
                .thenIdle(80)
                .thenExecute(() -> {
                    FrozenCityFight.Fight f = FrozenCityFight.state();
                    for (BlockPos at : cage) f.level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                    h.assertTrue(f.sylar.unbound().outs() >= 1, "Walled in, he steps out (" + f.sylar.position() + ", " + f.sylar.unbound().status() + ")");
                    OwnClock.clear();
                    FrozenCityGameTests.cleanUp(server, owner[0], friend[0]);
                })
                .thenSucceed();
    }
}

package com.jayptucker.heroesevolved.time.wayback;

import com.jayptucker.heroesevolved.config.HeroesEvolvedConfig;
import com.jayptucker.heroesevolved.cutscene.Cutscene;
import com.jayptucker.heroesevolved.story.sylar.FrozenCityFight;
import com.jayptucker.heroesevolved.story.sylar.FrozenCityGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Sylar steps into the stopped second (time/wayback/WayBackWake): his film comes between the stab and his fight, stands
 * everyone where he will find them, ends early only once everyone has skipped it, and hands over to the fight where it
 * leaves him; switched off, he turns on everyone at once, as he used to.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class WayBackWakeGameTests {
    /** A trip for a Space-Time owner and a friend, run to the tick after the stab. */
    private static GameTestSequence stabbed(GameTestHelper h, FakePlayer[] owner, FakePlayer[] friend, String name, int timeout) {
        MinecraftServer server = h.getLevel().getServer();
        h.runAtTickTime(timeout - 2, () -> FrozenCityGameTests.cleanUp(server, owner[0], friend[0]));
        return h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(WayBack.cityFree(server) && !WayBack.running(), "Waiting for the city"))
                .thenExecute(() -> {
                    owner[0] = FrozenCityGameTests.crosser(h, name + "-owner", new BlockPos(3, 2, 3), true);
                    friend[0] = FrozenCityGameTests.crosser(h, name + "-friend", new BlockPos(5, 2, 3), false);
                    h.assertTrue(WayBack.begin(owner[0], true) == null, "The console starts the trip");
                })
                .thenWaitUntil(() -> h.assertTrue(WayBack.stage() == WayBack.Stage.THERE, "Waiting to arrive"))
                .thenExecute(() -> {
                    WayBackGameTests.toTheBreach(owner[0]);
                    while (WayBackPast.ticks() <= WayBackMoment.STABBED) WayBack.next(server);
                });
    }

    @GameTest(template = "rewind_empty", batch = "wayback.wake", timeoutTicks = 1600)
    public static void sylarWakesInTheStoppedSecondAndHisFightBeginsWhereItLeavesHim(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        FakePlayer[] owner = new FakePlayer[1], friend = new FakePlayer[1];
        stabbed(h, owner, friend, "wk", 1600)
                .thenExecute(() -> {
                    h.assertTrue(WayBackWake.running() && !FrozenCityFight.running(), "The stab is held, and he hasn't turned on anyone yet");
                    h.assertTrue(WayBackHold.holding(owner[0]) && WayBackWake.ticks() < 0, "The owner has caught the moment, and nothing moves");
                    WayBackWake.skipped(owner[0]);
                    WayBackWake.skipped(friend[0]);
                })
                .thenWaitUntil(() -> h.assertTrue(WayBackWake.ticks() >= 2, "Waiting for the film"))
                .thenExecute(() -> {
                    h.assertTrue(WayBackWake.running(), "Nobody can skip what hasn't begun");
                    ServerLevel city = owner[0].serverLevel();
                    Vec3 him = WakeGeometry.stands();
                    for (FakePlayer p : new FakePlayer[] {owner[0], friend[0]}) {
                        double away = Math.hypot(p.getX() - him.x, p.getZ() - him.z);
                        h.assertTrue(away > 5 && away < 9 && city.noCollision(p), "Everyone stands where he will find them: " + p.position());
                        h.assertTrue(p.getLookAngle().dot(him.subtract(p.position()).multiply(1, 0, 1).normalize()) > 0.95, "facing where he stops");
                    }
                    h.assertTrue(WayBackHold.kneeling(), "The holder is still on one knee");
                    for (Vec3 slab : com.jayptucker.heroesevolved.story.sylar.FrozenCityGeometry.wrecks(1)) {
                        h.assertTrue(Math.hypot(slab.x - him.x, slab.z - him.z) > com.jayptucker.heroesevolved.story.sylar.FrozenCityGeometry.WRECK_UNDER + 3,
                                "No slab hangs where he stops: " + slab);
                        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(slab.add(-1.5, -1, -1.5)), BlockPos.containing(slab.add(1.5, 1, 1.5))))
                            h.assertTrue(city.getBlockState(pos).isAir(), "and it hangs in the open: " + pos + " " + city.getBlockState(pos));
                    }
                    // His way there, and every shot, clear of the city.
                    for (float t = 0; t < WakeGeometry.END; t += 2) {
                        Vec3 at = WakeGeometry.sylar(t).add(0, 1.2, 0);
                        h.assertTrue(city.getBlockState(BlockPos.containing(at)).isAir(), "He stands in the open at " + t + ": " + at);
                        Vec3[] cam = WakeGeometry.camera(t);
                        var lens = BlockPos.containing(cam[0]);
                        h.assertTrue(city.getBlockState(lens).getShape(city, lens).isEmpty(), "Shot " + WakeGeometry.shot(t) + " stands in the open at " + t + ": " + cam[0]);
                        h.assertTrue(city.clip(new ClipContext(cam[0], cam[1], ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, owner[0])).getType() == HitResult.Type.MISS,
                                "Shot " + WakeGeometry.shot(t) + " sees what it looks at, at " + t);
                        h.assertTrue(Math.abs(WakeGeometry.blade(Math.max(t, WakeGeometry.FREE)).length() - 1) < 1e-4, "The blade has a line at " + t);
                    }
                    h.assertTrue(WayBack.status(server).contains("steps into the stopped second"), "The console says where it is: " + WayBack.status(server));
                    WayBackWake.skipped(owner[0]);
                })
                .thenIdle(3)
                .thenExecute(() -> {
                    h.assertTrue(WayBackWake.running(), "One of them skipping it doesn't take it from the other");
                    WayBackWake.skipped(friend[0]);
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    h.assertTrue(!WayBackWake.running() && FrozenCityFight.running(), "Everyone has skipped it: he comes");
                    FrozenCityGameTests.quiet();
                    h.assertTrue(FrozenCityFight.sylar().position().distanceTo(WakeGeometry.stands()) < 2, "from where it leaves him: " + FrozenCityFight.sylar().position());
                    WayBack.cancel(server);
                    h.assertTrue(!WayBackWake.running() && !FrozenCityFight.running(), "Home, it is over");
                    FrozenCityGameTests.cleanUp(server, owner[0], friend[0]);
                })
                .thenSucceed();
    }

    @GameTest(template = "rewind_empty", batch = "wayback.wake_off", timeoutTicks = 1400)
    public static void withHisFilmOffHeTurnsOnEveryoneAtTheStab(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        FakePlayer[] owner = new FakePlayer[1], friend = new FakePlayer[1];
        var film = HeroesEvolvedConfig.COMMON.cutscenes.get(Cutscene.WAKE);
        h.runAtTickTime(1397, () -> film.set(true));
        h.startSequence().thenExecute(() -> film.set(false));
        stabbed(h, owner, friend, "wf", 1400)
                .thenExecute(() -> {
                    boolean at = FrozenCityFight.running(), film0 = WayBackWake.running();
                    film.set(true);
                    WayBack.cancel(server);
                    FrozenCityGameTests.cleanUp(server, owner[0], friend[0]);
                    h.assertTrue(at && !film0, "No film: his fight is on at the stab");
                })
                .thenSucceed();
    }
}

package com.jayptucker.heroesevolved.newworld;

import com.jayptucker.heroesevolved.endgame.EndBattleGameTests;
import com.jayptucker.heroesevolved.network.GrimePayload;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The dirt and blood on whoever fell into the new world (newworld/Grime): on them from the strike, through getting up,
 * for one day and no longer, saved, a slept night counting; none of it left by a showing or an undone crossing.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class GrimeGameTests {
    private GrimeGameTests() {}

    private static ServerPlayer fallen(GameTestHelper h) {
        ServerPlayer p = EndBattleGameTests.player(h, 12);
        h.assertTrue(Crossing.cross(p, "admin", GameType.SURVIVAL, false) && Grime.age(p) < 0, "Clean as they fall");
        Vec3 aim = NewWorld.ground(NewWorld.world(p.getServer()), NewWorldData.get(p.getServer()).crossed(p.getUUID()).landing());
        p.absMoveTo(aim.x, aim.y, aim.z);
        return p;
    }

    private static void clean(GameTestHelper h) {
        var data = NewWorldData.get(h.getLevel().getServer());
        for (var id : java.util.List.copyOf(data.grimy().keySet())) data.clean(id);
        NewWorldGameTests.clean(h);
        EndBattleGameTests.clean(h);
    }

    @GameTest(template = "rewind_empty", batch = "newworld_grime", timeoutTicks = 420 + NewWorldGameTests.FILMS)
    public static void theFallsDirtStaysADay(GameTestHelper h) {
        clean(h);
        var server = h.getLevel().getServer();
        NewWorldData data = NewWorldData.get(server);
        ServerPlayer p = fallen(h), other = EndBattleGameTests.player(h, 12);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(Landfall.struck(p), "They strike"))
                .thenExecute(() -> h.assertTrue(Grime.age(p) >= 0 && Grime.age(p) < 5 && Grime.age(other) < 0, "Covered in it from the strike, and nobody else is"))
                .thenExecuteAfter(NewWorldGeometry.SAFE_AFTER + NewWorldGameTests.FILMS + 20, () -> {
                    h.assertTrue(!Landfall.down(p) && Grime.age(p) >= NewWorldGeometry.SAFE_AFTER, "Still on them once they are up");
                    long now = server.overworld().getGameTime(), from = data.grimy().get(p.getUUID());
                    NewWorldData again = NewWorldData.load(data.save(new CompoundTag(), server.registryAccess()), server.registryAccess());
                    h.assertTrue(again.grimy().equals(data.grimy()), "And it is saved: " + again.grimy());
                    // A night slept through is that much of the day gone.
                    Grime.passed(server, 9_000);
                    h.assertTrue(Grime.age(p) == now - from + 9_000, "A night's sleep counts: " + Grime.age(p));
                    data.grimy(p.getUUID(), now - Grime.DAY + 45);
                    h.assertTrue(Grime.age(p) >= 0, "The last of it is still on them");
                })
                .thenExecuteAfter(70, () -> {
                    h.assertTrue(Grime.age(p) < 0 && !data.grimy().containsKey(p.getUUID()), "A day after they landed they are clean, and nothing is kept");
                    clean(h);
                })
                .thenSucceed();
    }

    /** With the fall's film off they are down at once, and as dirty; the console washes them, dirties them, and undoes it with the crossing. */
    @GameTest(template = "rewind_empty", batch = "newworld_grime_console", timeoutTicks = 100)
    public static void withNoFilmAndByTheConsole(GameTestHelper h) {
        clean(h);
        ServerPlayer p = fallen(h);
        NewWorldData data = NewWorldData.get(p.getServer());
        var landing = data.crossed(p.getUUID()).landing();
        Landfall.end(p);
        Landfall.land(p, NewWorld.world(p.getServer()), landing, GameType.SURVIVAL, false);
        h.assertTrue(Grime.age(p) == 0, "Down with no film, and covered in it");
        h.assertTrue(NewWorldAdmin.status(p.getServer()).contains("1 still in the dirt"), "The console says so: " + NewWorldAdmin.status(p.getServer()));
        Grime.toggle(p);
        h.assertTrue(Grime.age(p) < 0, "Washed off");
        Grime.toggle(p);
        h.assertTrue(Grime.age(p) == 0, "And on again");
        // A showing of a landing covers them afresh, then leaves them with what they really had.
        data.grimy(p.getUUID(), p.getServer().overworld().getGameTime() - 5_000);
        Grime.struck(p, true);
        h.assertTrue(Grime.age(p) == 0 && data.grimy().get(p.getUUID()) == p.getServer().overworld().getGameTime() - 5_000, "Freshly landed in the showing, with nothing written down");
        Grime.shown(p);
        h.assertTrue(Grime.age(p) == 5_000, "And as they were after it");
        NewWorldAdmin.undo(p);
        h.assertTrue(Grime.age(p) < 0, "Clean again in the world they never left");
        clean(h);
        h.succeed();
    }

    /** All there at first, thinner by the hour, the blood red and then brown, and nothing at all left at the day's end. */
    @GameTest(template = "rewind_empty", batch = "newworld_grime_wears")
    public static void itWearsOffThroughTheDay(GameTestHelper h) {
        h.assertTrue(Grime.DAY == net.minecraft.world.level.Level.TICKS_PER_DAY, "One Minecraft day");
        h.assertTrue(Grime.dirt(0) == 1 && Grime.blood(0) == 1 && Grime.dry(0) == 0, "Fresh");
        for (int t = 200; t <= Grime.DAY; t += 200)
            h.assertTrue(Grime.dirt(t) < Grime.dirt(t - 200) && Grime.blood(t) < Grime.blood(t - 200) && Grime.dry(t) >= Grime.dry(t - 200), "Less of it at " + t);
        float late = Grime.DAY - Grime.GOING;
        h.assertTrue(Grime.dirt(late) >= .45F && Grime.blood(late) >= .7F && Grime.dry(late) == 1, "Plain to see until the day is nearly over");
        h.assertTrue(Grime.dirt(Grime.DAY) == 0 && Grime.blood(Grime.DAY) == 0, "And then gone");
        // What a slept night can make of it: since before the world began.
        var buffer = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), h.getLevel().registryAccess());
        GrimePayload sent = new GrimePayload(java.util.UUID.randomUUID(), true, -7_321);
        GrimePayload.STREAM_CODEC.encode(buffer, sent);
        h.assertTrue(GrimePayload.STREAM_CODEC.decode(buffer).equals(sent), "It reaches the players as it was sent");
        h.succeed();
    }
}

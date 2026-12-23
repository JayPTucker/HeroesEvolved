package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.cutscene.Cutscenes;
import com.jayptucker.heroesevolved.cutscene.FilmTurn;
import com.jayptucker.heroesevolved.endgame.EndBattleGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/** Heads and bodies in cutscenes: how a film turns somebody ({@link FilmTurn}), and that whoever is put on a mark is turned all at once. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class FilmTurnGameTests {
    private static float off(float a, float b) { return Math.abs(Mth.wrapDegrees(a - b)); }

    @GameTest(template = "rewind_empty", batch = "reborn.filmturn", timeoutTicks = 40)
    public static void aBodyFollowsItsHead(GameTestHelper h) {
        // Yaws are the game's own: south is 0, west 90, and down is a pitch above 0.
        h.assertTrue(off(FilmTurn.yaw(new Vec3(0, 0, 1)), 0) < .01 && off(FilmTurn.yaw(new Vec3(-1, 0, 0)), 90) < .01 && off(FilmTurn.yaw(new Vec3(0, 0, -1)), 180) < .01, "South, west and north");
        h.assertTrue(Math.abs(FilmTurn.pitch(new Vec3(0, -1, 1)) - 45) < .01 && FilmTurn.pitch(new Vec3(0, 1, 0)) == -FilmTurn.NOD, "Down is over 0, and straight up is as far as a neck goes");
        for (int head = -180; head < 180; head += 15) for (int body = -180; body < 180; body += 15) {
            float still = FilmTurn.body(body, head, Vec3.ZERO);
            h.assertTrue(off(still, head) <= FilmTurn.NECK + .01, "No neck turns further than it can: " + head + " on " + still);
            if (off(body, head) <= FilmTurn.NECK) h.assertTrue(off(still, body) < .01, "Somebody standing keeps their feet where they are under a small turn: " + body + " to " + still);
            // Walking the way `body` faces.
            float walks = FilmTurn.body(0, head, Vec3.directionFromRotation(0, body).scale(.2));
            h.assertTrue(off(walks, head) <= FilmTurn.NECK + .01, "nor on somebody walking: " + head + " on " + walks);
            if (off(body, head) <= FilmTurn.NECK) h.assertTrue(off(walks, body) < .01, "Who walks faces the way they go: " + body + ", not " + walks);
            if (off(body, head) >= 180 - FilmTurn.NECK) h.assertTrue(off(walks, body + 180) < .01, "and who backs away goes back first: " + walks);
        }
        h.assertTrue(off(FilmTurn.round(170, -170, .5F, 90), 180) < .01 && FilmTurn.round(0, 100, 1, 30) == 30 && FilmTurn.round(0, -8, 1, 30) == -8, "Round the short way, no faster than it may, and no further than there");
        h.succeed();
    }

    /** A teleport turns the eyes and nothing else, and the others' screens draw the head and the body. */
    @GameTest(template = "rewind_empty", batch = "reborn.filmturn", timeoutTicks = 100)
    public static void whoeverIsPutOnAMarkIsTurnedAtOnce(GameTestHelper h) {
        ServerPlayer p = EndBattleGameTests.player(h, 12);
        Vec3 at = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 2, 3)));
        for (Vec3 way : List.of(new Vec3(4, 0, 0), new Vec3(0, 0, -4), new Vec3(-3, 0, 3))) {
            stale(p);
            Gathering.put(p, h.getLevel(), at, at.add(way));
            faces(h, p, FilmTurn.yaw(way), "Brought to a scene");
            stale(p);
            Cutscenes.place(p, h.getLevel(), at, FilmTurn.yaw(way), 0);
            faces(h, p, FilmTurn.yaw(way), "Put on a mark");
        }
        h.succeed();
    }
    private static void stale(ServerPlayer p) { p.setYRot(10); p.setYHeadRot(10); p.setYBodyRot(10); }
    private static void faces(GameTestHelper h, ServerPlayer p, float yaw, String what) {
        h.assertTrue(off(p.getYRot(), yaw) < .1 && off(p.getYHeadRot(), yaw) < .1 && off(p.yBodyRot, yaw) < .1,
                what + ", eyes, head and body are all turned to " + yaw + ": " + p.getYRot() + ", " + p.getYHeadRot() + ", " + p.yBodyRot);
    }
}

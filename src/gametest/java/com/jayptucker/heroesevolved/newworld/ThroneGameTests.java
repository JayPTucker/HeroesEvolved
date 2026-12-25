package com.jayptucker.heroesevolved.newworld;

import com.jayptucker.heroesevolved.config.HeroesEvolvedConfig;
import com.jayptucker.heroesevolved.cutscene.Cutscene;
import com.jayptucker.heroesevolved.endgame.EndBattleGameTests;
import com.jayptucker.heroesevolved.network.LandfallPayload;
import com.jayptucker.heroesevolved.story.dialogue.DialogueTiming;
import com.jayptucker.heroesevolved.structure.Blueprint;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.jayptucker.heroesevolved.newworld.ThroneGeometry.*;

/**
 * The scene in the throne room after the volume's title (newworld/ThroneGeometry): that it fits the ship's own drawing, that
 * nobody in it runs through anything and the lens always sees who it is on, that both lines can be read, and that whoever is
 * watching it is looked after for exactly as long as it takes them, however they leave it.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class ThroneGameTests {
    private ThroneGameTests() {}

    /** Whether there is anything solid at {@code at} in the room as the film has it. */
    private static boolean solid(Blueprint ship, Vec3 at) {
        BlockPos c = BlockPos.containing(at);
        if (DOORS.isInside(c) || BAR.isInside(c)) return false;
        BlockState s = ship.state(c.getX(), c.getY(), c.getZ());
        if (s == null || s.isAir()) return s == null;
        Vec3 in = at.subtract(Vec3.atLowerCornerOf(c));
        return s.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).toAabbs().stream().anyMatch(b -> b.contains(in));
    }
    private static void sees(GameTestHelper h, Blueprint ship, int t, Vec3 who, String name) {
        double[] l = lens(t);
        Vec3 eye = new Vec3(l[0], l[1], l[2]), to = who.subtract(eye), look = new Vec3(l[3], l[4], l[5]).subtract(eye);
        for (double d = 0; d < to.length() - .4; d += .1) h.assertTrue(!solid(ship, eye.add(to.normalize().scale(d))), "Nothing stands between the lens and the " + name + " at " + t);
        // Inside the letterbox, and inside a screen half again as wide as it is high.
        double up = Math.toDegrees(Math.atan2(to.y, to.horizontalDistance()) - Math.atan2(look.y, look.horizontalDistance()));
        double across = Mth.wrapDegrees(Math.toDegrees(Math.atan2(to.z, to.x) - Math.atan2(look.z, look.x)));
        double high = Math.tan(Math.toRadians(l[6] / 2));
        h.assertTrue(Math.tan(Math.toRadians(Math.abs(up))) < high * .78 && Math.tan(Math.toRadians(Math.abs(across))) < high * 1.5, "The " + name + " is in the picture at " + t + ": " + up + " up, " + across + " across");
    }

    @GameTest(template = "rewind_empty", batch = "throne_plan", timeoutTicks = 100)
    public static void itFitsTheShipsOwnDrawingAndTheLensSeesThem(GameTestHelper h) {
        Blueprint ship = Blueprint.load("the_freighter");
        for (int t = BLACK; t < CUT; t++) {
            double[] l = lens(t);
            for (Vec3 off : new Vec3[] {Vec3.ZERO, new Vec3(.12, 0, 0), new Vec3(-.12, 0, 0), new Vec3(0, .12, 0), new Vec3(0, -.12, 0), new Vec3(0, 0, .12), new Vec3(0, 0, -.12)})
                h.assertTrue(!solid(ship, new Vec3(l[0], l[1], l[2]).add(off)), "The lens is in open air at " + t);
        }
        // They run on the floor, through nothing, and stop short of the steps.
        for (int t = BLACK; t < CUT; t++) {
            Vec3 at = runner(t);
            for (double up = .6; up < 2.3; up += .4) for (double side : new double[] {-.35, 0, .35})
                h.assertTrue(!solid(ship, at.add(0, up, side)), "Nothing in the runner's way at " + t + ": " + at.add(0, up, side));
            h.assertTrue(solid(ship, at.add(0, -.7, 0)) || at.x < 49.5, "On the floor at " + t);
            Vec3 next = runner(t + 1);
            h.assertTrue(next.x >= at.x && next.subtract(at).horizontalDistance() <= SPEED + 1e-6, "Never back, never faster");
            h.assertTrue(heads(t + 1) <= heads(t) && heads(t) - heads(t + 1) < 30, "Round into the doorway, and no spinning");
        }
        // They come into sight as the picture comes up, and not before there is one.
        double[] first = lens(BLACK);
        Vec3 waits = runner(BLACK).add(0, 1.5, 0), eye = new Vec3(first[0], first[1], first[2]), way = waits.subtract(eye);
        boolean hidden = false;
        for (double d = 0; d < way.length(); d += .1) hidden |= solid(ship, eye.add(way.normalize().scale(d)));
        h.assertTrue(hidden && Math.abs(heads(BLACK)) < 1 && heads(RUNS + 8) == -90, "Out of sight along the gantry first");
        h.assertTrue(runner(STOPS).equals(runner(CUT)) && runner(STOPS).x < 63, "Stopped before the steps: " + runner(STOPS).x);
        h.assertTrue(solid(ship, KING.add(-.3, .5, 0)) && !solid(ship, KING.add(0, 1.4, 0)), "There is a seat under the First, and nothing over it");
        for (double[] g : GUARDS) h.assertTrue(solid(ship, new Vec3(g[0], FLOOR - .5, g[1])) && !solid(ship, new Vec3(g[0], FLOOR + .1, g[1])) && !solid(ship, new Vec3(g[0], FLOOR + 1.8, g[1])), "Somebody stands on the floor at " + g[0] + ", " + g[1]);
        for (int[] l : LIGHTS) h.assertTrue(DOORS.isInside(l[0], l[1], l[2]) || ship.state(l[0], l[1], l[2]).isAir(), "The film's own light is in open air: " + l[0] + " " + l[1] + " " + l[2]);
        // Who each shot is of.
        for (int t = RUNS + 14; t < SHOT_B; t += 4) sees(h, ship, t, runner(t).add(0, 1.6, 0), "runner");
        sees(h, ship, SHOT_B - 2, KING.add(0, 2.2, 0), "First");
        for (int t = SHOT_B; t < SHOT_C; t += 8) sees(h, ship, t, runner(t).add(0, 1.4, 0), "runner");
        for (int t = SHOT_C; t < CUT; t += 8) sees(h, ship, t, KING.add(0, 2.2, 0), "First");
        h.succeed();
    }

    /** The user's lines, each there to be read whole for more than a second before the picture leaves whoever says it. */
    @GameTest(template = "rewind_empty", batch = "throne_lines", timeoutTicks = 20)
    public static void bothLinesCanBeRead(GameTestHelper h) {
        h.assertTrue(DialogueTiming.shown(RUNNER_LINE, SHOT_C - 20 - SAYS) == RUNNER_LINE.length(), "The runner's: " + DialogueTiming.shown(RUNNER_LINE, SHOT_C - 20 - SAYS) + " of " + RUNNER_LINE.length());
        h.assertTrue(DialogueTiming.shown(KING_LINE, CUT - 20 - ANSWERS) == KING_LINE.length(), "The First's: " + DialogueTiming.shown(KING_LINE, CUT - 20 - ANSWERS) + " of " + KING_LINE.length());
        h.assertTrue(mouth(RUNNER_LINE, 0) < .5F && mouth(RUNNER_LINE, 300) == 0 && mouth(KING_LINE, -1) == 0, "Mouths are shut before and after");
        boolean opens = false;
        for (int t = 0; t < 70; t++) opens |= mouth(KING_LINE, t) > .5F;
        h.assertTrue(opens && SAYS > KNEELS && LENGTH > END && END > CUT, "And open while they speak");
        // What a real server says of it arrives as it was sent (single-player never encodes it).
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), h.getLevel().registryAccess());
        LandfallPayload sent = new LandfallPayload(7, LandfallPayload.TITLED, new Vec3(1.5, 70, -3), LENGTH);
        LandfallPayload.STREAM_CODEC.encode(buf, sent);
        h.assertTrue(LandfallPayload.STREAM_CODEC.decode(buf).equals(sent) && buf.readableBytes() == 0, "Its length goes with the strike");
        h.succeed();
    }

    /**
     * With the title off and the scene on, they lie there for as long as the scene takes; skipping it brings them round at
     * once, and only once it is on; and someone who isn't lying there has nothing to skip.
     */
    @GameTest(template = "rewind_empty", batch = "throne_skip", timeoutTicks = 420 + LENGTH)
    public static void theyLieThereForAsLongAsItLastsAndNoLongerIfTheySkipIt(GameTestHelper h) {
        NewWorldGameTests.clean(h);
        var server = h.getLevel().getServer();
        var title = HeroesEvolvedConfig.COMMON.cutscenes.get(Cutscene.VOLUME);
        ServerPlayer skips = EndBattleGameTests.player(h, 12), stays = EndBattleGameTests.player(h, 12);
        title.set(false);
        h.runAtTickTime(418, () -> title.set(true));
        for (ServerPlayer p : new ServerPlayer[] {skips, stays}) {
            h.assertTrue(Crossing.cross(p, "admin", GameType.SURVIVAL, false), "They cross");
            h.assertTrue(!Landfall.watching(p), "Not while they fall");
            Landfall.skipped(p);
            Vec3 aim = NewWorld.ground(NewWorld.world(server), NewWorldData.get(server).crossed(p.getUUID()).landing());
            p.absMoveTo(aim.x, aim.y, aim.z);
        }
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(Landfall.struck(skips) && Landfall.struck(stays), "They strike"))
                .thenExecute(() -> {
                    title.set(true);
                    // Too soon: it isn't on yet, so there is nothing to skip.
                    Landfall.skipped(skips);
                    h.assertTrue(Landfall.watching(skips) && Landfall.watching(stays), "It is to come");
                })
                .thenExecuteAfter(NewWorldGeometry.AFTER + 60, () -> {
                    Landfall.skipped(skips);
                    // (Said again, it is no sooner and no later.)
                    Landfall.skipped(skips);
                })
                .thenExecuteAfter(NewWorldGeometry.SAFE_AFTER - NewWorldGeometry.AFTER + SKIPPED + 10, () -> {
                    h.assertTrue(!Landfall.down(skips) && skips.getForcedPose() == null, "Whoever skipped it is up as soon as they have come round");
                    h.assertTrue(Landfall.down(stays) && stays.getForcedPose() == Pose.SLEEPING, "Whoever is watching isn't");
                    stays.invulnerableTime = 0;
                    h.assertTrue(!stays.hurt(stays.damageSources().fall(), 6), "And nothing hurts them");
                })
                .thenExecuteAfter(LENGTH - 60 - SKIPPED, () -> {
                    h.assertTrue(!Landfall.down(stays) && stays.getForcedPose() == null && !Landfall.watching(stays), "Up when it is over, too");
                    NewWorldGameTests.clean(h);
                    EndBattleGameTests.clean(h);
                })
                .thenSucceed();
    }
}

package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.cutscene.Cutscene;
import com.jayptucker.heroesevolved.cutscene.CutsceneSettings;
import com.jayptucker.heroesevolved.cutscene.Cutscenes;
import com.jayptucker.heroesevolved.dampener.Dampening;
import com.jayptucker.heroesevolved.dungeon.EndbornEntity;
import com.jayptucker.heroesevolved.dungeon.FreighterGameTests;
import com.jayptucker.heroesevolved.flare.FlareWatch;
import com.jayptucker.heroesevolved.forcefield.StoryField;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.newworld.NewWorldTestHelp;
import com.jayptucker.heroesevolved.newworld.NewWorldTestSupport;
import com.jayptucker.heroesevolved.outpost.Meridian;
import com.jayptucker.heroesevolved.outpost.MeridianGuard;
import com.jayptucker.heroesevolved.outpost.OutpostStructure.Site;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.registry.NoonIronworkBlock;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Role;
import com.jayptucker.heroesevolved.story.companion.PeterTestSupport;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.story.dialogue.DialogueTestSupport;
import com.jayptucker.heroesevolved.structure.Blueprint;
import com.jayptucker.heroesevolved.town.FirstTownTestSupport;
import com.jayptucker.heroesevolved.town.LabWreck;
import com.jayptucker.heroesevolved.town.Observatory;
import com.jayptucker.heroesevolved.turning.Neighbour;
import com.jayptucker.heroesevolved.turning.NoonFight;
import com.jayptucker.heroesevolved.turning.NoonGeometry;
import com.jayptucker.heroesevolved.turning.TurningData;
import com.jayptucker.heroesevolved.village.Days;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BooleanSupplier;

import static com.jayptucker.heroesevolved.reborn.TowerGeometry.*;


/**
 * The end of Volume Two's first chapter (docs/volume-two-chapter-one.md, "The ending"): nobody comes near Noonday without Aurora
 * and Sunborn, the iron the pass opens, what is in the locked hall, the run up its tower in the dark, the door that only shuts
 * from the inside, and the town afterwards. Its Noonday hangs in the air over the new world, turned a quarter round.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class NoonGameTests {
    private NoonGameTests() {}

    // ------------------------------------------------------------------ the drawing

    /** Nobody walks through a wall, the door or the reactor in any of it, however many of them there are, and everyone stands on something. */
    @GameTest(template = "rewind_empty", batch = "reborn.noon.marks", timeoutTicks = 200)
    public static void nobodyWalksThroughAWall(GameTestHelper h) {
        Map<BlockPos, BlockState> drawn = new HashMap<>();
        Blueprint whole = Blueprint.load(NoonTower.WHOLE);
        for (Blueprint.Cell c : whole.cells()) drawn.put(c.offset().offset(whole.anchorX, whole.anchorY, whole.anchorZ), NoonTower.state(c));
        for (int i = 0; i < 10; i++) clear(h, drawn, hallMark(i), "in the hall, place " + i, 0);
        for (int i = 0; i < STAIRS.length; i++) clear(h, drawn, STAIRS[i], "stairs " + i, 0);
        for (int i = 0; i < STEP_OUT.length; i++) clear(h, drawn, STEP_OUT[i], "an Endborn's place " + i, 0);
        int[] parts = {RUNS_IN, SHIELDS, LENDS, REST, REST + 1, REST + 2, REST + 3, REST + 4, REST + 5, REST + 6, REST + 7, BOTH};
        for (int part : parts) for (boolean alone : new boolean[] {true, false}) for (int t = 0; t <= DOOR_END; t += 2) clear(h, drawn, mark(part, alone, t), "part " + part + (alone ? " of three" : "") + " at " + t, t);
        for (int t = 0; t < WHITE; t += 2) if (t < FALLS || t > CAUGHT) clear(h, drawn, lily(t), "Lily at " + t, t);
        // Two of those who aren't being carried or dragged are never one inside the other.
        for (int t = 0; t <= DOOR_END; t += 2) for (int a = 0; a < 11; a++) for (int b = a + 1; b < 11; b++)
            h.assertTrue(mark(a, false, t).distanceTo(mark(b, false, t)) > .35, "Parts " + a + " and " + b + " are in the same place at " + t + ": " + mark(a, false, t) + mark(b, false, t));
        // One of them opens her pod, right in front of it; the others are out of reach of it, and only watch.
        for (int[] who : new int[][] {{RUNS_IN, SHIELDS, LENDS, REST, REST + 1, REST + 2, REST + 3, REST + 4, REST + 5, REST + 6, REST + 7}, {BOTH, SHIELDS}, {RUNS_IN, SHIELDS, LENDS}}) {
            h.assertTrue(java.util.Arrays.stream(who).filter(TowerGeometry::opens).count() == 1, "One of them opens it, and no more");
            for (int part : who) for (int t = HANDS; t <= OPENS - 6; t += 2) {
                double off = mark(part, who.length == 3, t).subtract(POD.getX() + .5, 0, POD.getZ() + .5).horizontalDistance();
                h.assertTrue(TowerGeometry.opens(part) ? off < 1.8 : off > 2.4, "Part " + part + " is " + off + " from her pod at " + t);
            }
        }
        h.assertTrue(!NoonTower.lamps().isEmpty() && NoonTower.lamps().entrySet().stream().allMatch(e -> e.getValue().equals(drawn.get(e.getKey()))), "Every lamp is where its drawing has it");
        // The next chapter's title has a wall to be on, all of it.
        for (double z = TITLE_AT.z - TITLE_WIDE / 2 + .3; z < TITLE_AT.z + TITLE_WIDE / 2 - .3; z += .5) for (double y = TITLE_AT.y - TITLE_WIDE / 8; y <= TITLE_AT.y + TITLE_WIDE / 8; y += .5)
            h.assertTrue(drawn.containsKey(BlockPos.containing(TITLE_AT.x + .1, y, z)), "Nothing behind the title at " + y + ", " + z);
        BlockPos sign = new BlockPos(12, 35, 56);
        h.assertTrue(whole.cells().stream().anyMatch(c -> c.offset().offset(whole.anchorX, whole.anchorY, whole.anchorZ).equals(sign) && c.state().getBlock() instanceof WallSignBlock && String.valueOf(c.marker()).contains("shuts")),
                "The sign beside the door is there, and says there is no button on it: " + drawn.get(sign));
        h.succeed();
    }
    /** Somebody's body there is in nothing solid, and there is something under them. */
    private static void clear(GameTestHelper h, Map<BlockPos, BlockState> drawn, Vec3 at, String who, int t) {
        AABB body = new AABB(at.x - .28, at.y + .05, at.z - .28, at.x + .28, at.y + 1.75, at.z + .28);
        boolean stands = false;
        for (BlockPos c : BlockPos.betweenClosed(BlockPos.containing(body.minX, body.minY - 1, body.minZ), BlockPos.containing(body.maxX, body.maxY, body.maxZ))) {
            BlockState is = drawn.get(c);
            // Its door is wherever it has got to by then.
            if (c.getX() == 14 && c.getY() >= 33 && c.getY() < 37 && c.getZ() >= 50 && c.getZ() < 56) is = null;
            if (is == null || c.equals(POD) || c.equals(POD.above())) continue;
            for (AABB box : is.getCollisionShape(EmptyBlockGetter.INSTANCE, c).toAabbs()) {
                AABB there = box.move(c);
                if (there.intersects(body)) throw new GameTestAssertException(who + " is in " + is + " at " + c.toShortString() + ": " + at);
                stands |= there.intersects(body.move(0, -.3, 0));
            }
        }
        h.assertTrue(stands, "Nothing under " + who + ": " + at);
        double edge = edge(t);
        AABB leaf = new AABB(14.02, 33, edge - 3, 14.48, 37, edge);
        h.assertTrue(t < 1 || !leaf.intersects(body), who + " is in the door, whose edge is at " + edge + ": " + at);
    }

    /** Nothing of the drawing is between two places in it (what stands in the second one is what is being looked at). */
    private static boolean clearTo(Vec3 from, Vec3 to) {
        Map<BlockPos, BlockState> drawn = new HashMap<>();
        Blueprint whole = Blueprint.load(NoonTower.WHOLE);
        for (Blueprint.Cell c : whole.cells()) drawn.put(c.offset().offset(whole.anchorX, whole.anchorY, whole.anchorZ), NoonTower.state(c));
        for (int i = 0; i < 400; i++) {
            Vec3 at = from.lerp(to, i / 400D);
            BlockPos c = BlockPos.containing(at);
            BlockState is = c.equals(BlockPos.containing(to)) ? null : drawn.get(c);
            if (is != null && is.getShape(EmptyBlockGetter.INSTANCE, c).toAabbs().stream().anyMatch(b -> b.move(c).contains(at))) return false;
        }
        return true;
    }
    /** She can reach the button; the door goes across fast, hangs while the runner holds the light, and slams; and once it is hit it only ever gives a little more. */
    @GameTest(template = "rewind_empty", batch = "reborn.noon.marks", timeoutTicks = 100)
    public static void theDoorShootsShutAndHolds(GameTestHelper h) {
        Vec3 she = lily(SLAMS);
        h.assertTrue(she.subtract(PUSH).horizontalDistance() < 1 && Math.abs(she.y + 1.4 - PUSH.y) < .3, "The button is at her hand: " + she);
        h.assertTrue(shuts(MOVES) == 0 && shuts(SHUT) == 1 && shuts(SLOW - 3) > .4 && SLOW - MOVES <= 10, "Half the way in half a second: " + shuts(SLOW));
        h.assertTrue(shuts(DIMS) < .9 && shuts(DIMS) - shuts(SLOW + 4) < .25 && SHUT - DIMS <= 8, "It all but stops, and then it doesn't: " + shuts(DIMS));
        for (int t = MOVES; t < SHUT; t++) h.assertTrue(shuts(t + 1) > shuts(t), "It never goes back at " + t);
        // Out of the glass, and what that has done, before any of them runs; and nothing is wrong in there until then (Jay, December 23, 2026).
        h.assertTrue(OPENS < RIGGED && CAUGHT <= RIGGED && RIGGED + 60 < HURRY && RIGGED < NEEDLES && NEEDLES < HURRY && HURRY + 30 < RUNS, "She tells them it is rigged, and that there isn't much time");
        // The button is at the back of the room, a long way from the door it shuts; and she runs all of it, as fast as anybody runs.
        h.assertTrue(PUSH.x - ROOM_X0 > 10 && ROOM_X1 - PUSH.x < 3, "She has to go in there to reach it: " + PUSH);
        for (int t = BACK_IN; t < SLAMS; t++) h.assertTrue(lily(t + 1).distanceTo(lily(t)) < .36, "Nobody runs that fast, at " + t + ": " + lily(t + 1).distanceTo(lily(t)));
        // From the doorway all of the way there can be seen, and so can she at the end of it, through the last of the gap.
        for (double y : new double[] {33.6, 34.4}) h.assertTrue(clearTo(new Vec3(12.35, 34.62, 55.46), new Vec3(she.x, y, she.z)), "She is seen in the gap");
        h.assertTrue(clearTo(new Vec3(14.6, 35.05, 55.15), PUSH), "The button is seen from the door");
        // In, the button, the door; and only then the rest of what she has to say.
        h.assertTrue(BACK_IN < SLAMS && SLAMS - BACK_IN <= 60 && MOVES - SLAMS <= 14 && SHUT < SAYS_1 && WINDOW_AT < SAYS_1 && TELLS < DRAGGED, "She doesn't stop to say it first");
        // They shout and the sun is thrown at it before she answers; whoever ran is well out of its way; and it goes nowhere near her window.
        h.assertTrue(SHUT < PLEADS && PLEADS < GATHERS && GATHERS < BLASTS && FADES < WINDOW_AT && WINDOW_AT < SORRY && SORRY + 40 < SAYS_1, "She is asked, and then she is sorry");
        for (int t = BLASTS; t <= FADES; t++) for (boolean alone : new boolean[] {true, false}) {
            Vec3 from = mark(LENDS, alone, t).add(.8, 1.35, 0), way = MARK.subtract(from), to = mark(RUNS_IN, alone, t).add(0, 1.2, 0).subtract(from);
            h.assertTrue(from.x < 12 && to.subtract(way.scale(Math.max(0, Math.min(1, to.dot(way) / way.lengthSqr())))).length() > 1.2, "Nobody stands in it at " + t);
        }
        h.assertTrue(Math.hypot(MARK.y - WINDOW.y, MARK.z - WINDOW.z) > 1, "Her window is beside it");
        for (int t = THROWS; t <= CATCHES; t++) {
            Vec3 scarf = scarf(t);
            h.assertTrue(scarf.x < 13.85 || scarf.z - .2 > edge(t), "Her scarf goes out through what is left of the gap, at " + t + ": " + scarf + " past " + edge(t));
        }
        h.assertTrue(scarf(CATCHES).subtract(mark(RUNS_IN, false, CATCHES)).horizontalDistance() < .9, "And into the hand of whoever ran: " + scarf(CATCHES) + " from " + mark(RUNS_IN, false, CATCHES));
        for (int t = SHUT; t < DOOR_END; t++) h.assertTrue(bows(t + 1) >= bows(t) && bows(t) <= BOWED && (t > STRIKES_IT || bows(t) == 0), "Nor does the iron, once it is hit, at " + t);
        h.assertTrue(Math.abs(bows(SET) - BOWED) < 1e-3 && SET < QUAKES, "It is as bowed as its own blocks before they are put there: " + bows(SET));
        for (int t = CURTAINS; t < CLOSES; t++) h.assertTrue(FIELD.x + face(t) > mark(SHIELDS, false, t).x + .6, "What gets out is never past the hands that hold it up, at " + t + ": " + face(t));
        // At the end all of them stand in front of the door, and from straight in front nobody hides anybody.
        for (int a = 0; a < 11; a++) for (int b = 0; b < 11; b++) {
            Vec3 one = mark(a, false, LAST_WORDS), two = mark(b, false, LAST_WORDS);
            h.assertTrue(one.x < 13 && (a == b || Math.abs((one.z - 54.5) / (one.x - 4.2) - (two.z - 54.5) / (two.x - 4.2)) > .07), "Parts " + a + " and " + b + " are seen there: " + one + two);
        }
        h.assertTrue(Math.abs(mark(RUNS_IN, false, LAST_WORDS).z - 54.5) < .1 && mark(RUNS_IN, false, LAST_WORDS).equals(mark(RUNS_IN, false, DOOR_END)), "Whoever ran is in the middle of them, and stays there");
        h.assertTrue(holds(NEARLY) < .3 && leaks(NEARLY) > .9 && leaks(SPENT) == 0 && heat(DOOR_END) > .3, "It nearly has them; it is spent; and the iron is still hot: " + holds(NEARLY));
        h.succeed();
    }

    /**
     * The lens goes past the title without stopping, and slowly enough to read it; nothing of the tower is in its way up; the sky is
     * open before anybody falls out of it, and shut before they are down; they come down at forty-five degrees, faster and faster,
     * the way a house does; and nothing says who it is.
     */
    @GameTest(template = "rewind_empty", batch = "reborn.noon.marks", timeoutTicks = 100)
    public static void somebodyFallsOutOfTheSky(GameTestHelper h) {
        int read = 0;
        for (int t = RISES; t < DOOR_END; t++) {
            double goes = climbs(t + 1) - climbs(t);
            h.assertTrue(goes > (t > RISES + 20 && t < OVER ? .02 : 0) && goes < .4, "It never stops, and never jumps, at " + t + ": " + goes);
            if (Math.abs(climbs(t) - TITLE_AT.y) < 1.8) read++;
        }
        h.assertTrue(read >= 45 && Math.abs(climbs(LETTERS) - TITLE_AT.y) < .01 && Math.abs(climbs(OVER) - SKY) < .01, "There is time to read it on the way: " + read);
        Map<BlockPos, BlockState> drawn = new HashMap<>();
        Blueprint whole = Blueprint.load(NoonTower.WHOLE);
        for (Blueprint.Cell c : whole.cells()) drawn.put(c.offset().offset(whole.anchorX, whole.anchorY, whole.anchorZ), NoonTower.state(c));
        for (double x = 4.2; x <= 7; x += .4) for (double y = TITLE_AT.y; y < SKY + 4; y += .5) {
            BlockState is = drawn.get(BlockPos.containing(x, y, 54.5));
            h.assertTrue(is == null || is.isAir(), "In the lens's way at " + x + ", " + y + ": " + is);
        }
        h.assertTrue(drawn.keySet().stream().filter(b -> !drawn.get(b).isAir()).mapToInt(BlockPos::getY).max().orElse(0) < SKY - 2, "There is nothing but sky over that");
        h.assertTrue(cracked(CRACKS) == 0 && cracked(WORSE) < .5 && cracked(TEARS) == 1 && torn(TEARS) == 0 && torn(SOMEONE) > .95 && torn(LOST - 20) < .01, "Two cracks, and then it is open: " + torn(SOMEONE));
        h.assertTrue(down(SOMEONE) == 0 && down(LOST) == 1 && FALLS_FROM < RIFT_UP + RIFT_HALF && FALLS_FROM > RIFT_UP - RIFT_HALF && FALLS_TO < 0, "Out of the middle of it, and down to the land");
        h.assertTrue(Math.abs((lands(FALLS_TO) - RIFT_ROUND) - (FALLS_FROM - FALLS_TO)) < 1e-3, "As far across as down: forty-five degrees");
        // Nobody can be sure who it is from there, and nothing the game says of it tells them.
        for (String says : List.of("subtitles.heroesevolved.reborn_sky_breaks", "subtitles.heroesevolved.reborn_far_strike"))
            h.assertTrue(!net.minecraft.locale.Language.getInstance().getOrDefault(says).toLowerCase(Locale.ROOT).contains("claire"), "It says who: " + says);
        h.succeed();
    }

    // ------------------------------------------------------------------ who comes near it

    /** Once the Director is beaten its guards have nothing to say to anybody there until the chapter is over; before that, and anywhere else, they do. */
    @GameTest(template = "rewind_empty", batch = "reborn.noon.quiet", timeoutTicks = 400)
    public static void theYardIsEmptyOnceHeIsBeaten(GameTestHelper h) {
        Story s = new Story(h, Beat.HALL, NewPowers.REDSHIFT);
        MeridianGuard guard = com.jayptucker.heroesevolved.registry.ModEntities.MERIDIAN_GUARD.get().create(s.world);
        guard.setNoAi(true);
        guard.setPos(s.at(24.5, 17, 14));
        s.world.addFreshEntity(guard);
        s.after = guard::discard;
        s.play(h, List.of(() -> {
            ServerPlayer p = s.all.getFirst();
            p.setPos(s.at(20.5, 17, 12));
            List<Beat> after = new ArrayList<>();
            for (Beat beat : List.of(Beat.FAR, Beat.HALL, Beat.RUN, Beat.AFTER)) {
                s.data.beat = beat;
                guard.setTarget(null);
                Meridian.rouse(s.world, List.of(guard), List.of(p));
                if (guard.getTarget() == p && Meridian.wanted(p)) after.add(beat);
            }
            h.assertTrue(after.equals(List.of(Beat.FAR, Beat.AFTER)), "They are after somebody in the yard at: " + after);
            s.data.beat = Beat.HALL;
            p.setPos(s.at(20.5, 17, -400));
            h.assertTrue(Meridian.wanted(p), "Far from Noonday they are what they always were");
            return true;
        }));
    }

    /**
     * Its wall stands till the two of them tear it, all four skins of it, with one True Blue; then it is open while both are there;
     * whoever is inside stays; and past the door anybody may.
     */
    @GameTest(template = "rewind_empty", batch = "reborn.noon.team", timeoutTicks = 12000)
    public static void nobodyComesNearItWithoutTheirTeam(GameTestHelper h) {
        Story s = new Story(h, Beat.FAR, NewPowers.REDSHIFT, NewPowers.AURORA, NewPowers.SUNBORN);
        QuestWalls.NOONDAY.torn(s.server, false);
        // (Telling Guynorman first sends them on their way there, and tears nothing: it opened by itself for whoever did as they were asked.)
        s.data.beat = Beat.NOONDAY;
        h.assertTrue(!QuestWalls.NOONDAY.torn(s.server), "On the way to it, it is whole: " + QuestWalls.NOONDAY.describe(s.server));
        s.data.beat = Beat.FAR;
        Vec3 near = s.at(20.5, 17, -8), far = s.at(20.5, 17, -30);
        ServerPlayer aurora = s.all.get(1), sunborn = s.all.get(2);
        for (ServerPlayer p : s.all) p.setPos(far.add(p == sunborn ? s.at(0, 0, -60).subtract(s.at(0, 0, 0)) : Vec3.ZERO));
        s.play(h, List.of(
                // (The one played before this may have left it open: it takes its time to shut.)
                () -> StoryField.of(QuestWalls.NOONDAY) instanceof StoryField wall && wall.shut(),
                () -> { s.walk(0, near); s.walk(1, near); return true; },
                s.wait(3),
                () -> {
                    for (int i = 0; i < 2; i++) h.assertTrue(s.off(i) > KEEP - .1, "Without the second of them nobody comes near: " + s.off(i));
                    s.walk(2, far);
                    s.walk(0, near); s.walk(1, near);
                    return true;
                },
                s.wait(3),
                () -> {
                    for (int i = 0; i < 2; i++) h.assertTrue(s.off(i) > KEEP - .1, "Untorn, not with both of them there either: " + s.off(i));
                    s.walk(1, s.at(21.4, 17, -30)); s.walk(2, s.at(19.6, 17, -30));
                    Vec3 in = s.at(20.5, 17, 0).subtract(far);
                    for (ServerPlayer p : List.of(aurora, sunborn)) { float yaw = (float) Math.toDegrees(Math.atan2(-in.x, in.z)); p.setYRot(yaw); p.setYHeadRot(yaw); p.setXRot(0); p.setOnGround(true); }
                    com.jayptucker.heroesevolved.combo.TrueBlue.start(new com.jayptucker.heroesevolved.combo.TrueBlue.Pair(aurora, sunborn));
                    return true;
                },
                () -> QuestWalls.NOONDAY.torn(s.server),
                s.wait(20),
                () -> { com.jayptucker.heroesevolved.combo.TrueBlue.stop(aurora); s.walk(2, far); s.walk(0, near); s.walk(1, near); return true; },
                s.wait(3),
                () -> { for (int i = 0; i < 2; i++) h.assertTrue(s.off(i) < 9, "Torn, and both of them there, they all may: " + s.off(i)); s.walk(2, s.at(20.5, 17, -90)); return true; },
                s.wait(60),
                () -> { for (int i = 0; i < 2; i++) h.assertTrue(s.off(i) < 9, "Nobody is thrown out for being left alone in there"); s.walk(0, far); return true; },
                s.wait(3),
                () -> { h.assertTrue(Reborn.at(s.server, Beat.NOONDAY), "They have found it: " + Reborn.beat(s.server)); s.walk(0, near); return true; },
                s.wait(3),
                () -> { h.assertTrue(s.off(0) > KEEP - .1, "It has shut behind whoever left: " + s.off(0)); s.data.beat = Beat.AFTER; s.walk(1, far); return true; },
                s.wait(3),
                () -> { s.walk(0, near); return true; },
                s.wait(3),
                () -> { h.assertTrue(s.off(0) < 9, "Afterwards it is the Bureau's again, and anybody may"); return true; }));
    }

    /** The iron doesn't open for somebody standing outside it: the pass does it, and so does a power; and it stays open. */
    @GameTest(template = "rewind_empty", batch = "reborn.noon.iron", timeoutTicks = 12000)
    public static void thePassOrAPowerOpensTheIron(GameTestHelper h) {
        Story s = new Story(h, Beat.FAR, NewPowers.REDSHIFT, NewPowers.AURORA, NewPowers.SUNBORN);
        s.play(h, List.of(
                () -> { s.together(25.5, 8, 29.5); return s.shut() == 12; },
                s.wait(45),
                () -> {
                    h.assertTrue(NoonTower.shut(s.server) && s.shut() == 12, "Standing at it opens nothing: " + s.shut());
                    // While the Director is out in his yard neither does anything else: he has locked it himself.
                    h.assertTrue(Yard.bars(s.server) && Reborn.at(s.server, Beat.NOONDAY), "He bars the way: " + Reborn.beat(s.server));
                    s.all.get(1).getInventory().add(new ItemStack(ModItems.SURVEY_PASS.get()));
                    s.touch(s.all.get(1));
                    DeepHall.power(s.all.get(1));
                    h.assertTrue(NoonTower.shut(s.server), "The pass and a power are no good while he does");
                    s.all.get(1).getInventory().clearContent();
                    TurningData.get(s.server).beaten = 1;
                    h.assertTrue(!Yard.bars(s.server), "Beaten once, for whatever it was, he doesn't");
                    return true;
                },
                s.wait(12),
                () -> {
                    h.assertTrue(Reborn.at(s.server, Beat.HALL), "They are in, and it is the hall next: " + Reborn.beat(s.server));
                    s.touch(s.all.getFirst());
                    h.assertTrue(NoonTower.shut(s.server), "nor do bare hands");
                    s.all.get(1).getInventory().add(new ItemStack(ModItems.SURVEY_PASS.get()));
                    s.touch(s.all.get(1));
                    h.assertTrue(!NoonTower.shut(s.server) && s.shut() > 0, "The pass does, and it takes its time");
                    return true;
                },
                () -> s.shut() == 0,
                s.wait(45),
                () -> {
                    h.assertTrue(s.shut() == 0 && Reborn.at(s.server, Beat.HALL) && !DeepHall.playing(), "It stays open, and nothing begins till they go in: " + Reborn.beat(s.server));
                    RebornAdmin.to(s.server, Beat.FAR);
                    return true;
                },
                () -> s.shut() == 12,
                () -> { DeepHall.power(s.all.getFirst()); h.assertTrue(!NoonTower.shut(s.server), "A lost pass shuts nobody out: a power at the lock opens it"); return true; },
                () -> s.shut() == 0));
    }

    // ------------------------------------------------------------------ the man in the yard

    /** He comes out when they are both there; whoever goes down is put out of the gate and may come back; all of them down is the end of it; and beaten, he gives them the way in. */
    @GameTest(template = "rewind_empty", batch = "reborn.noon.yard", timeoutTicks = 24000)
    public static void theDirectorIsTheWayIn(GameTestHelper h) {
        Story s = new Story(h, Beat.FAR, NewPowers.REDSHIFT, NewPowers.AURORA, NewPowers.SUNBORN);
        TurningData turning = TurningData.get(s.server);
        turning.beaten = 0;
        ServerPlayer one = s.all.getFirst();
        double[] in = {NoonGeometry.CX, NoonGeometry.CZ};
        Runnable down = () -> {
            one.setHealth(0);
            h.assertTrue(net.neoforged.neoforge.common.CommonHooks.onLivingDeath(one, one.damageSources().generic()), "Nobody dies in his yard");
        };
        s.play(h, List.of(
                () -> { s.together(in[0], NoonGeometry.FLOOR, in[1] - 4); return NoonFight.now() != null; },
                () -> {
                    h.assertTrue(NoonFight.story() && Reborn.at(s.server, Beat.NOONDAY) && Yard.bars(s.server) && NoonFight.now().fighters().size() == 3, "He has come out to them: " + NoonFight.status());
                    h.assertTrue(!NoonFight.sheltered(one) && turning.masts.isEmpty(), "There is no dome over it");
                    com.jayptucker.heroesevolved.newworld.NewWorldTestSupport.crossed(s.server, one.getUUID(), "crossed", NewPowers.REDSHIFT);
                    h.assertTrue(Yard.lead(s.server).contains("mirrors") && Reborn.lead(one).contains("mirrors"), "The tracker says how he is beaten: " + Reborn.lead(one));
                    return true;
                },
                () -> NoonFight.now().stage() == NoonFight.Stage.FIGHT,
                () -> {
                    NoonFight.hold(100_000);
                    down.run();
                    h.assertTrue(one.isAlive() && one.getHealth() == one.getMaxHealth() / 2 && s.off(0) >= 7, "They are out through the gate, on their feet: " + s.off(0));
                    h.assertTrue(NoonFight.now().fighters().size() == 2 && NoonFight.breath(one) > NoonGeometry.EMPTY, "and out of it for a while: " + NoonFight.breath(one));
                    s.walk(0, s.at(in[0], NoonGeometry.FLOOR, in[1] - 4));
                    return true;
                },
                s.wait(3),
                () -> { h.assertTrue(s.off(0) >= 2, "Nobody goes back in winded: " + s.off(0)); return true; },
                () -> NoonFight.breath(one) < 0,
                () -> {
                    s.put(0, s.at(in[0], NoonGeometry.FLOOR, in[1] - 4));
                    h.assertTrue(NoonFight.now() != null && NoonFight.now().fighters().size() == 3, "Then they do, and he hasn't gone anywhere: " + NoonFight.status());
                    // All of them out of it at once, and he has had enough of them for now.
                    for (int i = 0; i < 3; i++) s.put(i, s.at(20.5, 17, -20));
                    return true;
                },
                () -> NoonFight.now() == null,
                () -> { h.assertTrue(turning.beaten == 0 && Yard.bars(s.server) && !FlareWatch.turned(s.server), "He goes back in, and nobody has got past him"); s.together(in[0], NoonGeometry.FLOOR, in[1] - 4); return true; },
                () -> NoonFight.now() != null && NoonFight.now().stage() == NoonFight.Stage.FIGHT,
                () -> {
                    // (Through each change of his as it comes, however many ticks one takes.)
                    if (NoonFight.now().stage() == NoonFight.Stage.FIGHT) NoonFight.next();
                    if (NoonFight.now().stage() == NoonFight.Stage.FIGHT) return false;
                    h.assertTrue(NoonFight.now().stage() == NoonFight.Stage.DYING, "He is beaten: " + NoonFight.status());
                    down.run();
                    return true;
                },
                () -> NoonFight.now() == null,
                () -> {
                    h.assertTrue(turning.beaten == 1 && Reborn.at(s.server, Beat.HALL) && !Yard.bars(s.server) && Yard.lead(s.server) == null, "The way in is theirs, and there is no push: " + Reborn.beat(s.server));
                    for (ServerPlayer p : s.all) h.assertTrue(p.getInventory().countItem(ModItems.NOON_GLASS.get()) == 1 && s.data.did(Deed.YARD, p.getUUID()), "It counts for all three, whoever was on their feet at the end of it");
                    s.together(in[0], NoonGeometry.FLOOR, in[1] - 4);
                    return true;
                },
                s.wait(25),
                () -> {
                    h.assertTrue(NoonFight.now() == null, "Beaten, he stays that way");
                    // The console: back before it he is in the way again, and past it he isn't.
                    RebornAdmin.to(s.server, Beat.FAR);
                    h.assertTrue(turning.beaten == 0 && Yard.bars(s.server), "Back before him");
                    RebornAdmin.to(s.server, Beat.RUN);
                    h.assertTrue(turning.beaten == 1, "and past him");
                    RebornAdmin.to(s.server, Beat.FAR);
                    h.assertTrue(DeepHall.skip(s.server).contains("Director") && turning.beaten == 1 && Reborn.at(s.server, Beat.HALL), "One button takes him out of the way: " + Reborn.beat(s.server));
                    // A world where he was beaten before there was a story to it has an empty yard.
                    RebornAdmin.to(s.server, Beat.FAR);
                    turning.beaten = 2;
                    h.assertTrue(!Yard.bars(s.server), "Nobody fights him twice for it");
                    s.together(in[0], NoonGeometry.FLOOR, in[1] - 4);
                    return true;
                },
                () -> Reborn.at(s.server, Beat.HALL),
                () -> { h.assertTrue(NoonFight.now() == null && turning.beaten == 2, "Straight in"); return true; }));
    }

    // ------------------------------------------------------------------ all of it

    /** From the open iron to the shut door: the hall, the dark, up the tower, the door, and the console back to before any of it. */
    @GameTest(template = "rewind_empty", batch = "reborn.noon.played", timeoutTicks = 24000)
    public static void theDoorOnlyShutsFromTheInside(GameTestHelper h) {
        Story s = new Story(h, Beat.HALL, NewPowers.REDSHIFT, NewPowers.AURORA, NewPowers.SUNBORN, null);
        ServerPlayer runner = s.all.getFirst(), aurora = s.all.get(1);
        // Somebody had the readings already: they know it is coming, and not when.
        FlareWatch.clear(s.server);
        FlareWatch.found(aurora);
        h.assertTrue(FlareWatch.waits(s.server) && !FlareWatch.counting(s.server) && FlareWatch.knows(s.server, aurora.getUUID()), "Readings found before the story gets there start no clock");
        // One of them isn't in the room, nor online.
        java.util.UUID away = java.util.UUID.randomUUID();
        s.data.cast.put(away, "Away");
        int[] seen = new int[3];
        s.play(h, List.of(
                () -> { s.together(25.5, 17, 37); return s.lily() == 1 && s.lit() == NoonTower.lamps().size(); },
                () -> { h.assertTrue(s.shut() == 12, "Shut"); for (int i = 0; i < s.all.size(); i++) s.put(i, s.at(hallMark(i))); return true; },
                () -> { for (int i = 0; i < s.all.size(); i++) s.put(i, s.at(hallMark(i))); return DeepHall.playing(); },
                () -> {
                    h.assertTrue(s.shut() == 0, "Whoever is in there however they came has the way open behind them");
                    for (ServerPlayer p : s.all) h.assertTrue(DeepHall.watching(p), "All four are in it");
                    return DeepHall.ticks() > READ;
                },
                () -> {
                    List<EndbornEntity> there = s.endborn();
                    h.assertTrue(there.size() == 1 && there.getFirst().position().distanceTo(s.at(FIRST)) < .5, "The First is across the table: " + there);
                    float was = there.getFirst().getHealth();
                    there.getFirst().hurt(there.getFirst().damageSources().playerAttack(runner), 50);
                    h.assertTrue(there.getFirst().getHealth() == was, "and nothing they do touches it");
                    return true;
                },
                () -> { if (DeepHall.ticks() == (DARK + OUT_BY) / 2) seen[0] = s.lit(); return !DeepHall.playing(); },
                () -> {
                    int all = NoonTower.lamps().size();
                    h.assertTrue(seen[0] > 0 && seen[0] < all, "They go out one after another: " + seen[0] + " of " + all);
                    h.assertTrue(s.lit() == 0, "Every lamp in the building is out: " + s.still());
                    h.assertTrue(Reborn.at(s.server, Beat.RUN) && LastRun.running() && s.all.stream().allMatch(p -> s.data.did(Deed.CASE, p.getUUID())), "They can run, and they have all read it");
                    long left = FlareWatch.remaining(s.server);
                    h.assertTrue(left > FlareWatch.LENGTH - 60_000 && left <= FlareWatch.LENGTH && !FlareWatch.waits(s.server), "They have all read the date, and the clock runs from there: " + left);
                    for (ServerPlayer p : s.all) h.assertTrue(FlareWatch.knows(s.server, p.getUUID()), "All of them see it");
                    h.assertTrue(FlareWatch.knows(s.server, away), "and so does the one who fell with them and isn't here");
                    com.jayptucker.heroesevolved.newworld.NewWorldTestSupport.crossed(s.server, runner.getUUID(), "crossed", NewPowers.REDSHIFT);
                    String lead = com.jayptucker.heroesevolved.story.StoryLead.next(runner);
                    com.jayptucker.heroesevolved.newworld.NewWorldTestSupport.forget(s.server, runner.getUUID());
                    h.assertTrue(lead.startsWith(Beat.RUN.lead) && lead.contains("real time") && !lead.contains("ask people"), "The tracker says where to run first, and the flare after it: " + lead);
                    return true;
                },
                // Up. The dark steps aside for somebody, a lamp bursts, and whoever falls is back at the last stairs they got to.
                () -> { s.put(0, s.at(STAIRS[1].add(0, 0, -.02 * seen[1]++))); return seen[1] > 60; },
                () -> {
                    h.assertTrue(!s.endborn().isEmpty(), "One of them has stepped out: " + LastRun.describe());
                    h.assertTrue(!LastRun.describe().contains("; 0 Endborn") && !LastRun.describe().contains(", 0 lamps burst"), "and a lamp has gone as they ran by: " + LastRun.describe());
                    s.put(0, s.at(STAIRS[3]));
                    return true;
                },
                s.wait(3),
                () -> {
                    s.put(0, s.at(8, 1, 70));
                    s.put(0, s.at(22.5, 18, 59.5));
                    runner.hurt(runner.damageSources().fall(), 30);
                    h.assertTrue(runner.position().distanceTo(s.at(STAIRS[3])) < .5 && runner.getHealth() > 9, "A fall ends back at the last stairs: " + runner.position() + ", " + s.at(STAIRS[3]));
                    // (A fake player can't die by itself: its last blow is told to whoever listens for one.)
                    runner.setHealth(0);
                    s.put(0, s.at(22.5, 18, 57));
                    h.assertTrue(net.neoforged.neoforge.common.CommonHooks.onLivingDeath(runner, runner.damageSources().generic()), "Nobody dies in it");
                    h.assertTrue(runner.isAlive() && runner.getHealth() >= 10 && runner.position().distanceTo(s.at(STAIRS[3])) < .5, "and so does being beaten: " + runner.getHealth() + " at " + runner.position());
                    s.put(0, s.at(10.4, 33, 54.5));
                    return true;
                },
                LastRun::up,
                () -> {
                    h.assertTrue(!Dampening.dampened(runner), "At the door their powers are still theirs");
                    s.put(0, s.at(16.9, 33, 56.4));
                    h.assertTrue(Dampening.dampened(runner), "and in its light nobody's is");
                    h.assertTrue(!IronDoor.playing(), "It waits for them all");
                    for (int i = 0; i < s.all.size(); i++) s.put(i, s.at(mark(i, false, 0)));
                    return true;
                },
                IronDoor::playing,
                () -> { h.assertTrue(s.all.stream().allMatch(IronDoor::watching) && s.leaf(52) == 12 && s.leaf(55) == 0, "All of them, and the door stands open: " + s.leaf(52)); return true; },
                () -> IronDoor.ticks() > SHUT,
                () -> {
                    h.assertTrue(s.leaf(55) == 12 && s.lily() == 1 && s.wreckage() > 20, "It is shut, with her behind it, and nothing has gone up yet: " + s.leaf(55) + ", " + s.lily());
                    return true;
                },
                () -> IronDoor.ticks() > FADES + 2,
                () -> { h.assertTrue(s.leaf(55) == 12 && s.marked() == 12 && s.bowed() == 0 && s.lily() == 1, "All the sun there is has marked it, and no more: " + s.marked()); return true; },
                () -> IronDoor.ticks() > STRIKES_IT + 4,
                () -> { h.assertTrue(s.lily() == 0 && s.leaf(55) == 12 && s.bowed() == 0, "She is gone, and it is still shut"); return true; },
                () -> IronDoor.ticks() > SET + 1,
                () -> { h.assertTrue(s.leaf(55) == 12 && s.bowed() == 12, "It is bowed out of its frame, and it holds: " + s.bowed()); return true; },
                () -> !IronDoor.playing(),
                () -> {
                    h.assertTrue(Reborn.at(s.server, Beat.AFTER) && s.wreckage() == 0 && s.leaf(55) == 12 && s.bowed() == 12, "The room is burnt out behind it: " + s.wreckage());
                    h.assertTrue(s.world.getBlockState(s.site.cell(20, 45, 54)).equals(s.drawn(20, 45, 54)) && s.world.getBlockState(s.site.cell(POD.getX(), POD.getY(), POD.getZ())).isAir(), "The mirror still stands over it, and there is no glass in there");
                    for (ServerPlayer p : s.all) h.assertTrue(p.getInventory().countItem(ModItems.LILY_SCARF.get()) == (p == runner ? 1 : 0) && s.data.did(Deed.REACH, p.getUUID()), "Whoever ran is holding her scarf, and it counts for all of them");
                    h.assertTrue(!LastRun.running() && !Dampening.dampened(aurora) && FlareWatch.counting(s.server), "It is over, and the clock runs on");
                    return true;
                },
                () -> s.lit() > NoonTower.lamps().size() / 2,
                () -> { RebornAdmin.to(s.server, Beat.FAR); s.together(25.5, 17, 37); return true; },
                () -> s.lily() == 1 && s.leaf(52) == 12 && s.leaf(55) == 0 && s.shut() == 12,
                () -> { h.assertTrue(s.wreckage() > 20 && s.lit() == NoonTower.lamps().size() && !FlareWatch.revealed(s.server) && s.world.getBlockState(s.site.cell(BUTTON.getX(), BUTTON.getY(), BUTTON.getZ())).getValue(NoonIronworkBlock.PART) == NoonIronworkBlock.BUTTON, "The console puts all of it back, the clock and the button too: " + s.lit()); return true; },
                // So does starting the whole chapter over, from the end of it.
                () -> { RebornAdmin.to(s.server, Beat.AFTER); return true; },
                () -> s.wreckage() == 0 && s.leaf(55) == 12,
                () -> { RebornAdmin.start(s.server, null, 2); h.assertTrue(Reborn.at(s.server, Beat.TOWN), "It starts over: " + Reborn.beat(s.server)); s.together(25.5, 17, 37); return true; },
                () -> s.wreckage() > 20 && s.leaf(52) == 12 && s.leaf(55) == 0 && s.lit() == NoonTower.lamps().size()));
    }

    /** A world shut in the middle of either film: what was half done is put back, and past the door's shutting all of it has happened. */
    @GameTest(template = "rewind_empty", batch = "reborn.noon.shut", timeoutTicks = 24000)
    public static void aWorldShutInTheMiddleOfIt(GameTestHelper h) {
        Story s = new Story(h, Beat.HALL, NewPowers.REDSHIFT, NewPowers.AURORA, NewPowers.SUNBORN);
        var event = new net.neoforged.neoforge.event.server.ServerStoppingEvent(s.server);
        Runnable up = () -> { for (int i = 0; i < s.all.size(); i++) s.put(i, s.at(mark(i, false, 0))); IronDoor.play(s.world, s.site, s.all, false); };
        s.play(h, List.of(
                () -> { s.together(25.5, 17, 37); return s.lily() == 1; },
                () -> { for (int i = 0; i < s.all.size(); i++) s.put(i, s.at(hallMark(i))); return DeepHall.ticks() > (DARK + OUT_BY) / 2; },
                () -> {
                    int lit = s.lit(), all = NoonTower.lamps().size();
                    h.assertTrue(lit > 0 && lit < all && s.data.flag(NoonTower.DARK), "Half of them are out, and that is remembered: " + lit);
                    DeepHall.stop();
                    s.data.beat = Beat.NOONDAY;
                    s.together(25.5, 17, 37);
                    NoonTower.keep(s.world, s.site);
                    h.assertTrue(s.lit() == all, "They are lit again: " + s.unlit());
                    s.data.beat = Beat.RUN;
                    return true;
                },
                () -> s.lily() == 1,
                () -> { up.run(); return true; },
                () -> IronDoor.ticks() > OPENS + 2,
                () -> {
                    IronDoor.stopping(event);
                    h.assertTrue(!IronDoor.playing() && s.leaf(52) == 12 && s.leaf(55) == 0 && Reborn.at(s.server, Beat.RUN), "Before the door shuts none of it has happened: " + s.leaf(52) + "/" + s.leaf(55) + " " + Reborn.beat(s.server));
                    var pod = s.world.getBlockState(s.site.cell(POD.getX(), POD.getY(), POD.getZ()));
                    h.assertTrue(!pod.getValue(com.jayptucker.heroesevolved.story.bunker.CryoChamberBlock.OPEN) && !s.data.flag(NoonTower.BURNT), "and she is behind her glass: " + pod);
                    return true;
                },
                () -> s.lily() == 1,
                () -> { up.run(); return true; },
                () -> IronDoor.ticks() > STRIKES_IT + 1,
                () -> {
                    h.assertTrue(s.data.flag(NoonTower.BURNT), "The room is known for burnt as soon as it goes up");
                    IronDoor.stopping(event);
                    h.assertTrue(s.wreckage() == 0 && s.bowed() == 12, "and all of it is, at once: " + s.wreckage() + ", " + s.bowed());
                    h.assertTrue(!IronDoor.playing() && Reborn.at(s.server, Beat.AFTER) && s.leaf(55) == 12 && s.lily() == 0, "Past the door's shutting it has all happened: " + Reborn.beat(s.server) + ", " + s.lily());
                    h.assertTrue(s.all.stream().mapToInt(p -> p.getInventory().countItem(ModItems.LILY_SCARF.get())).sum() == 1 && s.all.stream().allMatch(p -> s.data.did(Deed.REACH, p.getUUID())), "Somebody holds her scarf, and it counts for all of them");
                    // Nobody was there to hold it: it is the first of them back.
                    s.all.forEach(p -> p.getInventory().clearContent());
                    s.data.flag(IronDoor.SCARF, true);
                    return true;
                },
                () -> s.all.stream().mapToInt(p -> p.getInventory().countItem(ModItems.LILY_SCARF.get())).sum() == 1,
                () -> { h.assertTrue(!s.data.flag(IronDoor.SCARF), "Once"); return true; }));
    }

    /** The console's way to the end of the last film: all before it has happened at once, and the rest of it plays out as it always does. */
    @GameTest(template = "rewind_empty", batch = "reborn.noon.late", timeoutTicks = 12000)
    public static void theLastFilmFromItsEnd(GameTestHelper h) {
        Story s = new Story(h, Beat.HALL, NewPowers.REDSHIFT, NewPowers.AURORA, NewPowers.SUNBORN);
        s.play(h, List.of(
                () -> { s.together(25.5, 17, 37); return s.lily() == 1; },
                () -> { s.data.beat = Beat.RUN; h.assertTrue(!IronDoor.late(s.server).equals(IronDoor.LATE), "Not before it has begun"); return true; },
                () -> { for (int i = 0; i < s.all.size(); i++) s.put(i, s.at(mark(i, false, 0))); IronDoor.play(s.world, s.site, s.all, false); return true; },
                () -> IronDoor.ticks() > 20,
                () -> {
                    h.assertTrue(IronDoor.late(s.server).equals(IronDoor.LATE) && IronDoor.ticks() == TOGETHER - 1, "On from the shut door: " + IronDoor.ticks());
                    h.assertTrue(s.leaf(55) == 12 && s.bowed() == 12 && s.wreckage() == 0 && s.lily() == 0 && s.data.flag(NoonTower.BURNT), "It is shut and bowed, and the room behind it burnt: " + s.leaf(55) + ", " + s.bowed() + ", " + s.wreckage() + ", " + s.lily());
                    h.assertTrue(Reborn.at(s.server, Beat.RUN) && s.all.stream().allMatch(IronDoor::watching), "and all of them are still watching");
                    return true;
                },
                () -> IronDoor.ticks() > TOGETHER + 20,
                () -> { h.assertTrue(IronDoor.late(s.server).equals(IronDoor.LATE) && IronDoor.ticks() > TOGETHER + 20, "Asked again, it goes on from where it is"); return true; },
                () -> !IronDoor.playing(),
                () -> {
                    h.assertTrue(Reborn.at(s.server, Beat.AFTER) && s.leaf(55) == 12 && s.bowed() == 12 && s.wreckage() == 0, "It has all happened: " + Reborn.beat(s.server));
                    h.assertTrue(s.all.stream().mapToInt(p -> p.getInventory().countItem(ModItems.LILY_SCARF.get())).sum() == 1 && s.all.stream().allMatch(p -> s.data.did(Deed.REACH, p.getUUID())), "One of them has her scarf, and it counts for all of them");
                    // Taken straight back to it, before anything has had a second to put the tower right.
                    s.data.beat = Beat.RUN;
                    IronDoor.play(s.world, s.site, s.all, false);
                    h.assertTrue(IronDoor.playing() && !s.data.flag(NoonTower.BURNT) && s.wreckage() > 20 && s.leaf(52) == 12 && s.leaf(55) == 0 && s.bowed() == 0,
                            "The room stands again as it begins, and its door is open: " + s.wreckage() + ", " + s.leaf(52) + ", " + s.leaf(55) + ", " + s.bowed());
                    // Off to another place of the same beat: nothing of it goes on there.
                    Stages.still(s.world.getServer());
                    h.assertTrue(!IronDoor.playing() && !LastRun.running() && Reborn.at(s.world.getServer(), Beat.RUN), "It is called off, and the story is where it was");
                    return true;
                }));
    }

    /** With both films switched off: in at the hall and it is dark, up at the door and it is shut, and nobody is left out of it. */
    @GameTest(template = "rewind_empty", batch = "reborn.noon.off", timeoutTicks = 12000)
    public static void switchedOffItGoesOnWithoutThem(GameTestHelper h) {
        Story s = new Story(h, Beat.HALL, NewPowers.AURORA, NewPowers.SUNBORN);
        CutsceneSettings.set(Cutscene.HALL, false);
        CutsceneSettings.set(Cutscene.DOOR, false);
        s.after = () -> { CutsceneSettings.set(Cutscene.HALL, true); CutsceneSettings.set(Cutscene.DOOR, true); };
        s.play(h, List.of(
                () -> { s.together(25.5, 17, 37); return s.lily() == 1; },
                () -> { for (int i = 0; i < 2; i++) s.put(i, s.at(hallMark(i))); return Reborn.at(s.server, Beat.RUN); },
                // (All but the lamp each of them has just passed, which flares before it bursts.)
                () -> { h.assertTrue(!DeepHall.playing() && s.lit() <= 2, "Dark at once: " + s.still()); for (int i = 0; i < 2; i++) s.put(i, s.at(mark(i, false, 0))); return true; },
                () -> Reborn.at(s.server, Beat.AFTER),
                () -> {
                    h.assertTrue(!IronDoor.playing() && s.leaf(55) == 12 && s.wreckage() == 0 && s.lily() == 0, "Shut at once: " + s.leaf(55) + ", " + s.wreckage());
                    h.assertTrue(s.all.stream().mapToInt(p -> p.getInventory().countItem(ModItems.LILY_SCARF.get())).sum() == 1, "One of the two has her scarf");
                    return true;
                }));
    }

    /** An admin's showing of either plays on one screen, and nothing in the story or the tower is different afterwards. */
    @GameTest(template = "rewind_empty", batch = "reborn.noon.shown", timeoutTicks = 24000)
    public static void aShowingChangesNothing(GameTestHelper h) {
        Story s = new Story(h, Beat.NOONDAY, NewPowers.REDSHIFT);
        ServerPlayer p = s.all.getFirst();
        // (Alone, and from outside the line their team would have to cross: the showing takes them over it.)
        Vec3 home = s.at(20.5, 17, -TowerGeometry.KEEP - 12);
        List<BooleanSupplier> steps = new ArrayList<>();
        steps.add(() -> { s.put(0, home); return s.shut() == 12 && s.lily() == 1; });
        for (Cutscene c : List.of(Cutscene.HALL, Cutscene.DOOR)) {
            steps.add(() -> {
                if (Cutscenes.showing(p)) return true;
                String said = Cutscenes.play(p, List.of(c));
                // (It waits for the land it is put on at; a test's own is there, or nearly.)
                h.assertTrue(said.startsWith("Showing") || com.jayptucker.heroesevolved.newworld.LandFirst.waiting(p), said);
                return Cutscenes.showing(p);
            });
            steps.add(() -> { if (c == Cutscene.HALL ? DeepHall.playing() : IronDoor.playing()) return true; h.assertTrue(Cutscenes.showing(p), c + " never played"); return false; });
            steps.add(() -> !Cutscenes.showing(p));
            steps.add(s.wait(30));
            steps.add(() -> {
                h.assertTrue(p.position().distanceTo(home) < 2, "Home again after " + c + ": " + p.position());
                h.assertTrue(Reborn.at(s.server, Beat.NOONDAY) && s.lit() == NoonTower.lamps().size() && s.shut() == 12 && s.leaf(52) == 12 && s.leaf(55) == 0 && s.wreckage() > 20, c + " has changed nothing: "
                        + Reborn.beat(s.server) + ", " + s.lit() + " lit but for " + s.unlit() + ", " + s.shut() + ", " + s.leaf(52) + ", " + s.leaf(55) + ", " + s.wreckage());
                h.assertTrue(s.lily() == 1 && s.endborn().isEmpty() && p.getInventory().countItem(ModItems.LILY_SCARF.get()) == 0 && !s.data.did(Deed.CASE, p.getUUID()) && !s.data.did(Deed.REACH, p.getUUID()), "and left nobody and nothing: " + s.lily());
                return true;
            });
        }
        s.play(h, steps);
    }

    /** Who does what: Redshift runs, Aurora holds it up, Sunborn gives it the sun; of two, Sunborn does both. */
    @GameTest(template = "rewind_empty", batch = "reborn.noon.parts", timeoutTicks = 200)
    public static void whoDoesWhat(GameTestHelper h) {
        List<ServerPlayer> all = new ArrayList<>();
        try {
            ResourceLocation[] powers = {null, NewPowers.SUNBORN, null, NewPowers.AURORA, NewPowers.REDSHIFT};
            for (ResourceLocation power : powers) all.add(FreighterGameTests.player(h.getLevel(), Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(1 + all.size(), 2, 2))), power == null ? com.jayptucker.heroesevolved.ability.registry.ModAbilities.PYROKINESIS_ID : power));
            ServerPlayer x = all.get(0), sun = all.get(1), y = all.get(2), aurora = all.get(3), red = all.get(4);
            h.assertTrue(IronDoor.parts(all).equals(Map.of(RUNS_IN, red, SHIELDS, aurora, LENDS, sun, REST, x, REST + 1, y)), "Five of them: " + IronDoor.parts(all));
            h.assertTrue(IronDoor.parts(List.of(x, sun, aurora)).equals(Map.of(RUNS_IN, x, SHIELDS, aurora, LENDS, sun)), "Nobody fast there: whoever else came runs");
            h.assertTrue(IronDoor.parts(List.of(sun, aurora)).equals(Map.of(BOTH, sun, SHIELDS, aurora)), "Two of them");
            h.assertTrue(IronDoor.parts(List.of(aurora)).equals(Map.of(RUNS_IN, aurora)) && IronDoor.parts(List.of(x)).equals(Map.of(RUNS_IN, x)), "Let through alone, there is still somebody to run");
        } finally { all.forEach(net.minecraft.world.entity.Entity::discard); }
        h.succeed();
    }

    // ------------------------------------------------------------------ afterwards

    /** Guynorman has gone out after her: a dark dome, a note on his door that ends the chapter, and Peter, who has to be told. */
    @GameTest(template = "rewind_empty", batch = "reborn.noon.after", timeoutTicks = 12000)
    public static void heHasGoneToLookForHer(GameTestHelper h) {
        Story s = new Story(h, Beat.AFTER, NewPowers.REDSHIFT);
        PeterTestSupport peter = new PeterTestSupport(s.server, true);
        s.after = peter::close;
        ServerPlayer p = s.all.getFirst();
        Observatory.Dome dome = Observatory.in(s.town.plan);
        BlockPos note = dome.cell(Aftermath.NOTE[0], Aftermath.NOTE[1], Aftermath.NOTE[2]), out = dome.cell(11, 1, -2);
        s.hold(dome.cell(10, 1, 10), 3);
        Vec3 door = Vec3.atBottomCenterOf(out);
        s.server.overworld().setDayTime(40 * Days.DAY + 15_000);
        // (To Peter somebody who didn't fall was born here.)
        NewWorldTestHelp.land(p, out);
        // (With their back to it from the start. They come down facing south, and in one town of four that is the door: one run in some dozens looked
        // whether anybody reads the note in that very tick.)
        s.put(0, door);
        p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, door.add(door.subtract(Vec3.atCenterOf(note))));
        s.play(h, List.of(
                // (A story played before this one may have left his lab broken up, with four of its lamps gone.)
                () -> LabWreck.set(s.world, LabWreck.Part.GROUND, false),
                () -> Aftermath.dark(s.server),
                s.wait(45),
                () -> {
                    h.assertTrue(s.world.getBlockState(note).getBlock() instanceof WallSignBlock && Reborn.at(s.server, Beat.AFTER), "There is a note by his door, and nobody with their back to it has read it");
                    h.assertTrue(lit(s, dome) == 0, "The dome is dark: " + lit(s, dome));
                    h.assertTrue(Neighbour.guynorman() == null, "and he isn't in");
                    p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(note));
                    return true;
                },
                () -> Reborn.at(s.server, Beat.DONE),
                () -> {
                    StoryActorEntity him = StoryActorEntity.spawn(s.world, Role.PETER_OLD, door.add(1, 0, 0), 0, "reborn_test");
                    try {
                        List<String> said = DialogueTestSupport.lines(OldPeter.script(p, him));
                        h.assertTrue(said.getFirst().startsWith("He went out after her") && said.contains("I said I'd take care of her."), "Peter is the one who is told: " + said);
                        for (String l : said) h.assertTrue(!l.isBlank() && l.length() <= 330 && !l.toLowerCase(Locale.ROOT).contains("flare"), l);
                        Dialogue.start(p, him, him.speakerName(), him.voice(), OldPeter.script(p, him), null);
                        for (int i = 0; i < 20 && Dialogue.of(p) != null; i++) if (Dialogue.of(p).asking()) Dialogue.choose(p, 0); else Dialogue.advance(p);
                        h.assertTrue(s.data.flag(Aftermath.TOLD), "He knows");
                        h.assertTrue(p.getInventory().items.stream().filter(Notebook::is).count() == 1, "and Guynorman's notebook is theirs");
                        h.assertTrue(com.jayptucker.heroesevolved.progression.StoryDiscoveries.found(p, Notebook.book()) && com.jayptucker.heroesevolved.progression.StoryDiscoveries.recovered(p).contains(Notebook.TITLE), "which counts as one of the notes");
                        h.assertTrue(DialogueTestSupport.lines(OldPeter.script(p, him)).stream().noneMatch(l -> l.contains("copied it out")), "Nobody is handed a second");
                        p.getInventory().clearContent();
                        h.assertTrue(DialogueTestSupport.lines(OldPeter.script(p, him)).stream().anyMatch(l -> l.contains("copied it out")), "unless they have lost it, or somebody else told him");
                        // It says there are rooms under his lab, and what is in them: not how to get in, and not what is to be done about the sun.
                        for (String page : Notebook.PAGES) {
                            String low = page.toLowerCase(Locale.ROOT);
                            h.assertTrue(page.length() <= 230 && List.of("mast", "mirror", "noonday", "flare", "trapdoor", "hatch", "map table").stream().noneMatch(low::contains), "That is Chapter Two's: " + page);
                        }
                        h.assertTrue(!TurningData.get(s.server).plan, "Nobody has a plan yet");
                        h.assertTrue(!DialogueTestSupport.first(OldPeter.script(p, him)).startsWith("He went out"), "and isn't told it twice");
                    } finally { Dialogue.quit(p); him.discard(); }
                    h.assertTrue(Reborn.lead(p) == null || !Reborn.lead(p).contains("has to tell him"), "Nobody is sent to tell him again: " + Reborn.lead(p));
                    RebornAdmin.to(s.server, Beat.BARN);
                    return true;
                },
                () -> !Aftermath.dark(s.server),
                () -> {
                    h.assertTrue(!(s.world.getBlockState(note).getBlock() instanceof WallSignBlock) && lit(s, dome) == Aftermath.lamps().size(), "The console takes the note down and lights his lamps: " + lit(s, dome) + " of " + Aftermath.lamps().size());
                    RebornAdmin.to(s.server, Beat.AFTER);
                    h.assertTrue(!s.data.flag(Aftermath.TOLD), "and Peter hasn't heard");
                    return true;
                },
                () -> Aftermath.dark(s.server) && s.world.getBlockState(note).getBlock() instanceof WallSignBlock,
                () -> { RebornAdmin.start(s.server, null, 2); return true; },
                () -> !Aftermath.dark(s.server) && !(s.world.getBlockState(note).getBlock() instanceof WallSignBlock) && lit(s, dome) == Aftermath.lamps().size()));
    }
    private static int lit(Story s, Observatory.Dome dome) {
        int n = 0;
        for (var e : Aftermath.lamps().entrySet()) if (s.world.getBlockState(dome.cell(e.getKey().getX(), e.getKey().getY(), e.getKey().getZ())).equals(e.getValue().rotate(dome.turn()))) n++;
        return n;
    }

    // ------------------------------------------------------------------ helpers

    /** A Noonday in the air over the new world, and the people of the story by it, at a beat of it. */
    static final class Story implements AutoCloseable {
        final MinecraftServer server;
        final ServerLevel world;
        final RebornData data;
        final CompoundTag before;
        final long clock;
        final FirstTownTestSupport town;
        final Site site;
        final List<ServerPlayer> all = new ArrayList<>();
        final List<ChunkPos> held = new ArrayList<>();
        final List<Blueprint.Cell> gone = new ArrayList<>();
        final Found found;
        Runnable after = () -> {};
        private boolean closed;

        /** {@code powers}: one of them each, null for somebody whose power isn't one of these. */
        Story(GameTestHelper h, Beat beat, ResourceLocation... powers) {
            server = h.getLevel().getServer();
            world = NewWorld.world(server);
            data = RebornData.get(server);
            before = data.save(new CompoundTag(), server.registryAccess());
            found = Found.now(server);
            clock = server.overworld().getDayTime();
            town = new FirstTownTestSupport(h);
            site = new Site(new BlockPos(6_030, 150, 6_010), Rotation.CLOCKWISE_90);
            Noonday.stands(site);
            hold(BlockPos.containing(at(20, 0, 28)), 3);
            // (Nothing is placed over what can't be broken, and the last of these may have left its doors anywhere.)
            for (int y = 0; y < 4; y++) {
                for (int z = 50; z < 56; z++) world.setBlock(site.cell(14, 33 + y, z), Blocks.AIR.defaultBlockState(), 2);
                for (int x = 24; x < 27; x++) world.setBlock(site.cell(x, 8 + y, 26), Blocks.AIR.defaultBlockState(), 2);
            }
            Blueprint whole = Blueprint.load(NoonTower.WHOLE);
            whole.place(world, site.cell(whole.anchorX, whole.anchorY, whole.anchorZ), site.turn());
            Map<BlockPos, BlockState> stands = new HashMap<>();
            for (Blueprint.Cell c : Blueprint.load(NoonTower.TOWER).cells()) stands.put(c.offset(), NoonTower.state(c));
            for (Blueprint.Cell c : Blueprint.load(NoonTower.AFTER).cells()) if (!NoonTower.state(c).equals(stands.get(c.offset())) && !(NoonTower.state(c).getBlock() instanceof NoonIronworkBlock) && !leafs(c.offset().offset(HEAD))) gone.add(c);
            data.restart();
            data.closed = true;
            // (Whoever was sent past him by the console before this has beaten him for everybody.)
            TurningData.get(server).beaten = 0;
            for (ResourceLocation power : powers) {
                ServerPlayer p = FreighterGameTests.player(world, at(20.5, 17, -30 - 2 * all.size()), power == null ? com.jayptucker.heroesevolved.ability.registry.ModAbilities.PYROKINESIS_ID : power);
                p.tickCount = 100;
                all.add(p);
                data.cast.put(p.getUUID(), "One" + all.size());
            }
            // (Its wall has been torn already, but where that is what is tested.)
            QuestWalls.NOONDAY.torn(server, true);
            server.overworld().setDayTime(40 * Days.DAY + 3_000);
            data.beat = beat;
        }
        private static boolean leafs(BlockPos c) { return c.getX() == 14 && c.getY() >= 33 && c.getY() < 37 && c.getZ() >= 50 && c.getZ() < 56; }

        Vec3 at(double x, double y, double z) { return site.point(x, y, z); }
        Vec3 at(Vec3 in) { return at(in.x, in.y, in.z); }
        double off(int i) { return NoonTower.off(site, all.get(i).position()); }
        /** Nobody ticks a test's players: they stay where they are put. */
        void put(int i, Vec3 at) { ServerPlayer p = all.get(i); p.setPos(at); NoonTower.rightly(p, at); }
        /** The same on their own feet, so that whoever minds who comes near sees them come. */
        void walk(int i, Vec3 at) { all.get(i).setPos(at); }
        void together(double x, double y, double z) { for (int i = 0; i < all.size(); i++) put(i, at(x - .8 + .5 * i, y, z)); }
        /** Those that aren't as they were drawn, and what is there. */
        List<String> unlit() {
            return NoonTower.lamps().entrySet().stream().map(e -> Map.entry(e, world.getBlockState(site.cell(e.getKey().getX(), e.getKey().getY(), e.getKey().getZ())))).filter(e -> !e.getValue().equals(e.getKey().getValue().rotate(site.turn())))
                    .map(e -> e.getKey().getKey().toShortString() + " " + e.getKey().getValue() + " is " + e.getValue()).toList();
        }
        /** How much of the iron is across the way down. */
        int shut() { int n = 0; for (int x = 0; x < 3; x++) for (int y = 0; y < 4; y++) if (iron(24 + x, 8 + y, 26)) n++; return n; }
        /** How much of the reactor's door is at {@code z} to two short of it: 52 open, 55 shut. */
        int leaf(int z) { int n = 0; for (int c = 0; c < 3; c++) for (int y = 0; y < 4; y++) if (iron(14, 33 + y, z - c)) n++; return n; }
        /** How much of it is there and bowed. */
        int bowed() { int n = 0; for (int c = 0; c < 3; c++) for (int y = 0; y < 4; y++) { BlockState is = world.getBlockState(site.cell(14, 33 + y, 55 - c)); if (is.getBlock() instanceof NoonIronworkBlock && is.getValue(NoonIronworkBlock.PART) >= NoonIronworkBlock.BENT && is.getValue(NoonIronworkBlock.PART) < NoonIronworkBlock.MARKED) n++; } return n; }
        /** How much of it is there, straight, and marked. */
        int marked() { int n = 0; for (int c = 0; c < 3; c++) for (int y = 0; y < 4; y++) { BlockState is = world.getBlockState(site.cell(14, 33 + y, 55 - c)); if (is.getBlock() instanceof NoonIronworkBlock && is.getValue(NoonIronworkBlock.PART) >= NoonIronworkBlock.MARKED) n++; } return n; }
        /** What Noonday's own drawing has at a place in it, as it is turned here. */
        BlockState drawn(int x, int y, int z) {
            Blueprint whole = Blueprint.load(NoonTower.WHOLE);
            BlockPos at = new BlockPos(x - whole.anchorX, y - whole.anchorY, z - whole.anchorZ);
            return whole.cells().stream().filter(c -> c.offset().equals(at)).findFirst().map(c -> NoonTower.state(c).rotate(site.turn())).orElse(Blocks.AIR.defaultBlockState());
        }
        private boolean iron(int x, int y, int z) { return world.getBlockState(site.cell(x, y, z)).getBlock() instanceof NoonIronworkBlock; }
        int lit() { int n = 0; for (var e : NoonTower.lamps().entrySet()) if (world.getBlockState(site.cell(e.getKey().getX(), e.getKey().getY(), e.getKey().getZ())).equals(e.getValue().rotate(site.turn()))) n++; return n; }
        /** Those of them still lit. */
        List<String> still() { return NoonTower.lamps().entrySet().stream().filter(e -> world.getBlockState(site.cell(e.getKey().getX(), e.getKey().getY(), e.getKey().getZ())).equals(e.getValue().rotate(site.turn()))).map(e -> e.getValue() + " " + e.getKey().toShortString()).toList(); }
        /** How many of its cells are not as they are once the reactor has gone. */
        int wreckage() {
            int n = 0;
            for (Blueprint.Cell c : gone) { BlockPos in = c.offset().offset(HEAD); if (!world.getBlockState(site.cell(in.getX(), in.getY(), in.getZ())).is(NoonTower.state(c).getBlock())) n++; }
            return n;
        }
        int lily() { return world.getEntitiesOfClass(StoryActorEntity.class, NoonTower.box(site).inflate(4), a -> a.isAlive() && !a.isInvisible() && (a.role() == Role.LILY || a.role() == Role.LILY_BARE)).size(); }
        List<EndbornEntity> endborn() { return world.getEntitiesOfClass(EndbornEntity.class, NoonTower.box(site).inflate(4), e -> e.isAlive() && !e.leaving()); }
        void touch(ServerPlayer p) {
            BlockPos iron = site.cell(25, 9, 26);
            NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickBlock(p, InteractionHand.MAIN_HAND, iron, new BlockHitResult(Vec3.atCenterOf(iron), Direction.SOUTH, iron, false)));
        }
        void hold(BlockPos round, int reach) {
            ChunkPos.rangeClosed(new ChunkPos(round), reach).filter(c -> !held.contains(c)).toList().forEach(c -> {
                held.add(c);
                world.getChunkSource().addRegionTicket(TicketType.FORCED, c, 2, c);
                world.getChunk(c.x, c.z);
            });
        }
        BooleanSupplier wait(int ticks) { int[] left = {ticks}; return () -> left[0]-- <= 0; }

        void play(GameTestHelper h, List<BooleanSupplier> steps) {
            int[] at = {0, 0};
            h.onEachTick(() -> {
                if (closed) return;
                try {
                    if (++at[1] > 3_000) throw new GameTestAssertException("Step " + at[0] + " never came: " + Reborn.beat(server) + ", " + NoonTower.describe(world, site) + ", " + LastRun.describe() + ", hall " + DeepHall.ticks() + ", door " + IronDoor.ticks()
                            + ", " + all.stream().map(p -> NoonTower.in(site, p.position()).toString()).toList() + ", Lily " + lily() + ", iron " + shut() + ", lit " + lit() + ", door " + leaf(52) + "/" + leaf(55)
                            + ", Eclipse " + com.jayptucker.heroesevolved.events.EclipseService.phase(server, com.jayptucker.heroesevolved.data.EclipseSky.NEW) + ", health " + all.stream().map(ServerPlayer::getHealth).toList() + ", missing " + Team.missing(server)
                            + ", films " + all.stream().map(Cutscenes::showing).toList() + ", he fights " + (com.jayptucker.heroesevolved.guynorman.GuyFight.now() != null) + ", moving " + com.jayptucker.heroesevolved.admin.AdminJump.leaving() + ", clock " + server.overworld().getDayTime() + ", the last night " + LastNight.part() + " " + LastNight.describe());
                    if (steps.get(at[0]).getAsBoolean()) { at[0]++; at[1] = 0; }
                    if (at[0] == steps.size()) { close(); h.succeed(); }
                } catch (RuntimeException | Error broken) { close(); throw broken; }
            });
        }

        @Override public void close() {
            if (closed) return;
            closed = true;
            after.run();
            // (The date read in the hall starts the whole world's countdown.)
            data.flag(DeepHall.CLOCK, false);
            FlareWatch.clear(server);
            NoonFight.stop();
            TurningData.get(server).beaten = 0;
            found.back(world);
            NoonTower.to(server, Beat.TOWN);
            for (EndbornEntity e : world.getEntitiesOfClass(EndbornEntity.class, NoonTower.box(site).inflate(6))) e.discard();
            for (StoryActorEntity a : world.getEntitiesOfClass(StoryActorEntity.class, NoonTower.box(site).inflate(6))) a.discard();
            Noonday.forget();
            RebornData old = RebornData.load(before, server.registryAccess());
            data.restart();
            data.beat = old.beat; data.off = old.off; data.owed.clear(); data.without.clear();
            server.overworld().setDayTime(clock);
            for (ServerPlayer p : all) { Cutscenes.stop(p); Dialogue.quit(p); TurningData.get(server).met.remove(p.getUUID()); NewWorldTestSupport.forget(server, p.getUUID()); com.jayptucker.heroesevolved.PowerOwnershipTestSupport.release(p); p.discard(); }
            held.forEach(c -> world.getChunkSource().removeRegionTicket(TicketType.FORCED, c, 2, c));
            town.close();
        }
    }
}

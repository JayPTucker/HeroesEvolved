package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.cutscene.Cutscene;
import com.jayptucker.heroesevolved.cutscene.Cutscenes;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.endgame.EndBattleGameTests;
import com.jayptucker.heroesevolved.guynorman.GuyAct;
import com.jayptucker.heroesevolved.network.MendPayload;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.outpost.OutpostStructure.Site;
import com.jayptucker.heroesevolved.reborn.MendGeometry.Line;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Role;
import com.jayptucker.heroesevolved.story.dialogue.DialogueTestSupport;
import com.jayptucker.heroesevolved.structure.Blueprint;
import com.jayptucker.heroesevolved.turning.Theresa;
import com.jayptucker.heroesevolved.village.Days;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;

import static com.jayptucker.heroesevolved.reborn.MendGeometry.*;

/** Volume Two, Chapter Two: supper in Peter's barn, the page, and who lies in the barn from then on. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class MendingGameTests {
    private MendingGameTests() {}

    /** Each beat after the one before it, no line over somebody else's, and the plate goes past everybody there is, however many that are. */
    @GameTest(template = "rewind_empty", batch = "reborn.mend.words", timeoutTicks = 40)
    public static void thePlateGoesPastEverybody(GameTestHelper h) {
        int[] barn = {0, MATCH, ALONG, JAR, BLANKET, HER, HANDS, PLATE, NOBODY, DOWN, EMPTY, CLOSES, BANDAGE, OFF, CLAIRE, BETWEEN, STOPS, BARN_BLACK, BARN_END},
                shop = {0, LAMP, TURNS_DOWN, PAGE, OPENS, OPEN, AGAINST, SHADOW, FINGER, FITS, LOWERS, LOWERED, FACE, AT_HER, AT_STOVE, STOVE, DOOR, IN, CATCHES, BURNT, COVERS, HOLDS, HELD_FAST, WINDOW, SHOP_BLACK, TITLE, SHOP_END};
        for (int[] half : List.of(barn, shop)) for (int i = 1; i < half.length; i++) h.assertTrue(half[i] > half[i - 1], "Beat " + i + ": " + half[i - 1] + ", " + half[i]);
        for (int i = 0; i < LINES.size(); i++) {
            Line is = LINES.get(i);
            GuynormanGameTests.said(h, is.text());
            if (i > 0) h.assertTrue(is.at() > LINES.get(i - 1).said(), "\"" + is.text() + "\" waits for the one before it");
        }
        h.assertTrue(LINES.getLast().said() < BARN_BLACK, "All of it is said before it is dark");
        for (Beat b : List.of(Beat.WORN, Beat.MENDING)) GuynormanGameTests.said(h, b.lead);
        h.assertTrue(Mending.class.getResource("/assets/heroesevolved/textures/effect/the_catalyst.png") != null, "The next chapter's title has its picture");

        for (int others = 0; others <= 8; others++) for (int two = 0; two < 4; two++) {
            List<Float> all = passes(others, (two & 1) != 0, (two & 2) != 0);
            h.assertTrue(all.getFirst() == PETERS && all.getLast() == THERESAS && all.contains(CLAIRES), "From him to her: " + all);
            for (int i = 1; i < all.size(); i++) {
                h.assertTrue(all.get(i) > all.get(i - 1), "One way round: " + all);
                h.assertTrue(seat(all.get(i)).distanceTo(seat(all.get(i - 1))) > .55, "Room to sit: " + all);
                // It is in their hands when they are to have them out for it, and they look at who it goes to.
                int comes = reaches(i, all.size());
                h.assertTrue(plate(comes + 1, all).distanceTo(lap(all.get(i))) < .02, "With the " + i + "th of " + all.size() + " at " + comes);
                for (float round : all) h.assertTrue(gaze(comes, all, round).distanceTo(seat(round)) > .5, "They look at something");
            }
            h.assertTrue(plate(DOWN, all).distanceTo(LAID) < .001 && gaze(NOBODY + 1, all, CLAIRES).distanceTo(LAID) < .3, "And it is put down where nobody is");
            for (int i = 0; i + 2 < all.size() && i < others + 2; i++) h.assertTrue(Mending.pose(i, i + 1, all.size(), reaches(i + 1, all.size())) == ArmPose.RB_PASSES, "Hands out");
        }
        h.assertTrue(Mending.pose(0, 1, 6, BETWEEN + 20) == ArmPose.RB_TO_RIGHT && Mending.pose(1, 2, 6, BETWEEN + 20) == ArmPose.RB_TO_LEFT && Mending.pose(2, 3, 6, BETWEEN + 20) == ArmPose.RB_FLOOR, "One to either side of her");

        // The barn and the shop still have room for all of it, whatever is rebuilt.
        Map<BlockPos, Blueprint.Cell> in = new HashMap<>();
        Blueprint.load("town/outside/barn").cells().forEach(c -> in.put(c.offset().immutable(), c));
        Bedside.things(new Site(BlockPos.ZERO, Rotation.NONE)).keySet().forEach(at -> h.assertTrue(!in.containsKey(at) || in.get(at).state().isAir(), "There is nothing at " + at.toShortString() + " in his barn yet"));
        Map<BlockPos, Blueprint.Cell> up = new HashMap<>();
        Blueprint.load("town/shops/general_store").cells().forEach(c -> up.put(c.offset().immutable(), c));
        h.assertTrue(up.get(STOVES).state().is(Blocks.FURNACE), "His stove: " + up.get(STOVES).state());

        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), h.getLevel().registryAccess());
        MendPayload sent = new MendPayload(MendPayload.SHOP, 123_456_789_012L, MendPayload.Place.of(new Site(new BlockPos(5, -61, 7), Rotation.CLOCKWISE_90)), MendPayload.Place.of(new Site(BlockPos.ZERO, Rotation.NONE)), List.of(4, -1, 9));
        MendPayload.STREAM_CODEC.encode(buf, sent);
        h.assertTrue(MendPayload.STREAM_CODEC.decode(buf).equals(sent), "It gets there");
        buf.release();
        h.succeed();
    }

    /** The evening after: he and Theresa are in the barn; supper waits for the evening; both halves of it; and it is the morning after, with a scar. */
    @GameTest(template = "rewind_empty", batch = "reborn.mend.played", timeoutTicks = 12000)
    public static void theySitDownToSupper(GameTestHelper h) {
        BeamGameTests.Told s = begin(h, Beat.WORN);
        Site barn = Mending.barn(s.world), shop = Mending.shop(s.world);
        Vec3 before = barn.point(7.5, 1, 3.5);
        int[] had = {0};
        s.play(h, List.of(
                () -> { hour(s, 0, 6_000); s.keep(before); return Bedside.him() != null && Theresa.actor() != null; },
                () -> {
                    h.assertTrue(Bedside.him().act() == GuyAct.SLEEPS && Bedside.him().isInvulnerable() && Bedside.him().distanceToSqr(MendGeometry.at(barn, HIS)) < .1, "He sleeps");
                    h.assertTrue(Theresa.actor().position().distanceTo(MendGeometry.at(barn, BESIDE)) < 1.2, "She sits by him: " + Theresa.actor().position());
                    Bedside.things(barn).forEach((at, state) -> h.assertTrue(s.world.getBlockState(at).is(state.getBlock()), "It has been put there: " + state));
                    return true;
                },
                s.wait(45),
                () -> { h.assertTrue(!Mending.playing() && Reborn.at(s.server, Beat.WORN), "Not by day"); hour(s, 0, Mending.EVENING + 200); return true; },
                () -> { if (Mending.playing()) return true; s.keep(before); for (ServerPlayer p : s.both()) p.setOnGround(true); return false; },
                () -> Mending.ticks() > 5,
                () -> {
                    for (ServerPlayer p : s.both()) h.assertTrue(Mending.watching(p), "Both of them are at it");
                    h.assertTrue(s.left.position().distanceTo(MendGeometry.at(barn, seat(AURORAS))) < .5 && s.right.position().distanceTo(MendGeometry.at(barn, seat(SUNBORNS))) < .5, "In their seats: " + s.left.position() + " for " + MendGeometry.at(barn, seat(AURORAS)) + ", and " + s.right.position() + " for " + MendGeometry.at(barn, seat(SUNBORNS)));
                    h.assertTrue(!Mending.inShop(), "In the barn");
                    return true;
                },
                () -> Mending.ticks() > BARN_END + 1,
                () -> {
                    h.assertTrue(!Mending.inShop() && s.left.position().distanceTo(MendGeometry.at(shop, watches(0))) < 1, "They are upstairs, and it is still dark: " + s.left.position());
                    Mending.ready(s.left);
                    return true;
                },
                s.wait(8),
                () -> { h.assertTrue(!Mending.inShop(), "It waits for both screens"); Mending.ready(s.right); return true; },
                Mending::inShop,
                () -> Mending.ticks() > 5,
                () -> {
                    Mending.skipped(s.left);
                    h.assertTrue(!Mending.watching(s.left) && Mending.watching(s.right) && s.left.position().distanceTo(MendGeometry.at(shop, watches(0))) > 3, "Skipped by one, who is outside, and not by the other");
                    had[0] = (int) (s.server.overworld().getDayTime() / Days.DAY);
                    return true;
                },
                () -> !Mending.playing(),
                () -> {
                    h.assertTrue(Reborn.at(s.server, Beat.MENDING), "He can start: " + Reborn.beat(s.server));
                    for (ServerPlayer p : s.both()) h.assertTrue(s.data.did(Deed.SUPPED, p.getUUID()), "Whoever skipped it was at it too");
                    h.assertTrue(s.server.overworld().getDayTime() / Days.DAY == had[0] + 1 && Math.floorMod(s.server.overworld().getDayTime(), Days.DAY) < 2_000, "It is the morning after: " + s.server.overworld().getDayTime());
                    return true;
                },
                // She has a scar now, and Peter doesn't want to talk about a page.
                () -> { hold(s, shop.cell(6, 1, 6)); s.keep(Vec3.atBottomCenterOf(OldPeter.shop(s.world).doorway()).add(Vec3.atLowerCornerOf(OldPeter.shop(s.world).out().getNormal()).scale(2))); return ClaireBack.actor() != null; },
                () -> {
                    h.assertTrue(ClaireBack.actor().role() == Role.CLAIRE_MENDED, "Mended: " + ClaireBack.actor().role());
                    DialogueTestSupport.lines(ClaireBack.script(s.left, ClaireBack.actor())).forEach(l -> GuynormanGameTests.said(h, l));
                    return true;
                }));
    }

    /** With the films off supper is over as soon as they are at it; the console ends it; and gone back to before it, there was never anybody in the barn. */
    @GameTest(template = "rewind_empty", batch = "reborn.mend.console", timeoutTicks = 6000)
    public static void theConsoleEndsSupperAndClearsTheBarn(GameTestHelper h) {
        BeamGameTests.Told s = begin(h, Beat.WORN);
        Site barn = Mending.barn(s.world);
        Vec3 before = barn.point(7.5, 1, 3.5);
        s.play(h, List.of(
                () -> { hour(s, 0, 6_000); s.keep(before); return Bedside.him() != null; },
                () -> {
                    h.assertTrue(RebornAdmin.status(s.server).contains("Supper in Peter's barn: waits for the evening"), "What it waits for: " + RebornAdmin.status(s.server));
                    h.assertTrue(Mending.skip(s.server).equals("Supper is over.") && Reborn.at(s.server, Beat.MENDING), "Over: " + Reborn.beat(s.server));
                    h.assertTrue(!Mending.skip(s.server).equals("Supper is over."), "Once");
                    RebornAdmin.to(s.server, Beat.NOON);
                    return true;
                },
                s.wait(25),
                () -> {
                    h.assertTrue(Bedside.him() == null, "He isn't there yet");
                    Bedside.things(barn).forEach((at, state) -> h.assertTrue(s.world.getBlockState(at).isAir(), "Nor is this: " + state));
                    return true;
                }));
    }

    /** An admin's showing before its time: both halves on one screen, and nothing in the barn or the story is different afterwards. */
    @GameTest(template = "rewind_empty", batch = "reborn.mend.shown", timeoutTicks = 6000)
    public static void aShowingLeavesTheBarnAsItWas(GameTestHelper h) {
        BeamGameTests.Told s = begin(h, Beat.HOME);
        Site barn = Mending.barn(s.world);
        ServerPlayer p = s.left;
        Vec3[] home = {null};
        s.play(h, List.of(
                () -> { home[0] = p.position(); Cutscenes.play(p, List.of(Cutscene.MENDS)); return Cutscenes.showing(p); },
                Mending::playing,
                () -> Mending.ticks() > BARN_END + 1,
                () -> { Mending.ready(p); return Mending.inShop(); },
                () -> Mending.ticks() > 5,
                () -> { Mending.skipped(p); return true; },
                () -> !Cutscenes.showing(p) && !Mending.playing(),
                s.wait(30),
                () -> {
                    h.assertTrue(p.position().distanceTo(home[0]) < 2 && Reborn.at(s.server, Beat.HOME) && !s.data.did(Deed.SUPPED, p.getUUID()), "Nothing has changed: " + p.position() + ", " + Reborn.beat(s.server));
                    Bedside.things(barn).forEach((at, state) -> h.assertTrue(s.world.getBlockState(at).isAir(), "Nothing of his was left there: " + state));
                    return true;
                }));
    }

    // ------------------------------------------------------------------

    private static void hour(BeamGameTests.Told s, int day, int hour) { s.server.overworld().setDayTime((60L + day) * Days.DAY + hour); }
    private static void hold(BeamGameTests.Told s, BlockPos at) { s.hold(at, 2); }
    /** The two of them at his barn's door, and its land and his shop's there. */
    private static BeamGameTests.Told begin(GameTestHelper h, Beat beat) {
        BeamGameTests.Told s = new BeamGameTests.Told(h, true);
        s.after = () -> { Mending.stop(); ClaireBack.stop(); Gathering.stop(); Bedside.undo(s.world); };
        try {
            Site barn = Mending.barn(s.world), shop = Mending.shop(s.world);
            h.assertTrue(barn != null && shop != null, "There is a barn, and a shop");
            hold(s, barn.cell(7, 1, 10));
            s.barn();
            hold(s, shop.cell(6, 1, 6));
            // Another test may have had him in this barn: its story was put back when it ended, and his hay wasn't.
            s.data.flag(Bedside.LAID, true);
            Bedside.undo(s.world);
            for (ServerPlayer p : s.both()) {
                s.into(p, barn.cell(7, 1, 3));
                // (It isn't asleep in them any more, so long after the crater.)
                p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().replaceWithUnlockedPower(p == s.left ? NewPowers.AURORA : NewPowers.SUNBORN));
                p.setInvulnerable(true);
                p.setOnGround(true);
            }
            hour(s, 0, 6_000);
            s.data.flag(Aftermath.TOLD, true);
            s.data.beat = beat;
            s.data.since = 60 * Days.DAY + 6_000;
        } catch (RuntimeException | Error broken) { s.close(); EndBattleGameTests.clean(h); throw broken; }
        return s;
    }
}

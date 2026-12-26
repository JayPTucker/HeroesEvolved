package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.endgame.EndBattleGameTests;
import com.jayptucker.heroesevolved.flare.FlareNews;
import com.jayptucker.heroesevolved.flare.FlareWatch;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newworld.NewWorldTestSupport;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Role;
import com.jayptucker.heroesevolved.story.dialogue.DialogueTestSupport;
import com.jayptucker.heroesevolved.turning.Turning;
import com.jayptucker.heroesevolved.turning.TurningData;
import com.jayptucker.heroesevolved.turning.TurningTalkTestSupport;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Whoever can be talked to at any time knows how far the story has got: at every beat of both chapters, what Peter, Theresa, Guynorman's
 * street and the Journal say of Lily and of him is still so. (Each of these had a line that was right when it was written, and stayed on.)
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class TalkKeepsUpGameTests {
    private TalkKeepsUpGameTests() {}

    @GameTest(template = "rewind_empty", batch = "reborn.talk", timeoutTicks = 200)
    public static void whatTheySayIsStillSo(GameTestHelper h) {
        try (BeamGameTests.Told s = new BeamGameTests.Told(h, true)) {
            StoryActorEntity him = StoryActorEntity.spawn(h.getLevel(), Role.PETER_OLD, Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(5, 2, 3))), 0, "reborn_test");
            TurningData turning = TurningData.get(s.server);
            turning.plan = false;
            // (To Peter somebody who didn't fall was born here.)
            NewWorldTestSupport.crossed(s.server, s.left.getUUID(), "crossed", NewPowers.AURORA);
            for (Beat beat : Beat.values()) {
                if (beat.before(Beat.SHOP)) continue;
                s.data.beat = beat;
                s.data.flag(Reborn.TOLD_PETER, beat.from(Beat.CALL));
                s.data.flag(Aftermath.TOLD, beat.from(Beat.DONE));
                if (beat == Beat.MASTS) turning.plan = true;

                List<String> peter = DialogueTestSupport.lines(OldPeter.script(s.left, him));
                peter.forEach(l -> h.assertTrue(l.length() <= 330, beat + ", it fits the box: " + l));
                is(h, beat, "Peter smiles on the day she is home, and on no other", peter, l -> l.contains("stop smiling"), beat == Beat.HOME);
                // (Not when he has something of his own to say first, and nothing else to talk about: the night they come back without her, and the lamp.)
                boolean asked = peter.contains("Is Sylar dead?");
                is(h, beat, "Guynorman doesn't know yet who Peter is: they tell him over supper", peter, l -> l.startsWith("Does he know who you are"), asked && beat.before(Beat.QUIET));
                is(h, beat, "Claire is still to come", peter, l -> l.startsWith("Where do you think Claire is"), asked && beat.before(Beat.HOME));
                h.assertTrue(asked || beat == Beat.AFTER || beat == Beat.SMOKE, "At " + beat + " he can be asked things: " + peter);

                TurningTalkTestSupport.theresa(s.left);
                List<String> theresa = DialogueTestSupport.lines(TurningTalkTestSupport.theresa(s.left));
                theresa.forEach(l -> h.assertTrue(l.length() <= 330, beat + ", it fits the box: " + l));
                is(h, beat, "Lily still comes on the cart", theresa, l -> l.contains("She brings me drawings"), beat.before(Beat.CALL));
                is(h, beat, "Lily is missing, and nobody has told her mother more", theresa, l -> l.contains("Go and find her"), beat.from(Beat.CALL) && beat.before(Beat.SMOKE));
                is(h, beat, "Her mother knows", theresa, l -> l.contains("she shut a door"), beat.from(Beat.SMOKE));
                is(h, beat, "and what became of him, once the whole town has seen it", theresa, l -> l.contains("done to himself"), beat.from(Beat.TAKEN));
                is(h, beat, "He can be told to eat something", theresa, l -> l.contains("Tell him to eat something"), beat.before(Beat.SMOKE));

                List<String> street = List.of(TurningTalkTestSupport.nextDoor(s.server));
                is(h, beat, "His street sends them to him", street, l -> l.contains("He'll be delighted"), beat.before(Beat.CALL) || beat == Beat.HOME);
                is(h, beat, "His door stands open, and nobody has gone in", street, l -> l.contains("Nobody's liked to go in"), beat.from(Beat.DOWN) && beat.before(Beat.TAKEN));

                List<String> lead = List.of(Turning.lead(s.server, s.left));
                is(h, beat, "He is out looking for her", lead, l -> l.contains("he isn't home"), beat.from(Beat.DONE) && beat.before(Beat.HOME));
            }
            him.discard();
        } finally { TurningData.get(h.getLevel().getServer()).clear(); EndBattleGameTests.clean(h); }
        h.succeed();
    }

    /** In the story the flare is only under a week off while he is out looking for her, or behind a bolted door: nobody may say that he is in, or that he has an answer. */
    @GameTest(template = "rewind_empty", batch = "reborn.talk", timeoutTicks = 40)
    public static void nobodySaysThatGuynormanHasAPlan(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        try {
            FlareWatch.hitsIn(server, 5 * 86_400_000L);
            h.assertTrue(FlareNews.stage(server) == FlareNews.Stage.WEEK, "Under a week: " + FlareNews.stage(server));
            Set<String> said = new HashSet<>(List.of(FlareNews.street(server)));
            for (int i = 0; i < 120; i++) said.add(FlareNews.radio(server, "Milford", h.getLevel().random));
            said.forEach(l -> h.assertTrue(!l.contains("observatory says"), "He has said nothing to anybody: " + l));
        } finally { FlareWatch.clear(server); }
        h.succeed();
    }

    private static void is(GameTestHelper h, Beat beat, String what, List<String> said, Predicate<String> line, boolean so) {
        h.assertTrue(said.stream().anyMatch(line) == so, "At " + beat + (so ? ", missing: " : ", still said: ") + what + ": " + said);
    }
}

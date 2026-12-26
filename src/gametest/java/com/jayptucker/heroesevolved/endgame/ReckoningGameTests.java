package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.endgame.ReckoningGeometry.Cast;
import com.jayptucker.heroesevolved.endgame.ReckoningGeometry.Line;
import com.jayptucker.heroesevolved.endgame.ReckoningGeometry.Who;
import com.jayptucker.heroesevolved.endgame.hole.BlackHole;
import com.jayptucker.heroesevolved.endgame.hole.HoleData;
import com.jayptucker.heroesevolved.endgame.hole.HoleEatGameTests;
import com.jayptucker.heroesevolved.endgame.hole.HoleGeometry;
import com.jayptucker.heroesevolved.endgame.hole.Inrush;
import com.jayptucker.heroesevolved.network.LastCutPayload;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Pose;
import com.jayptucker.heroesevolved.story.claire.ClaireData;
import com.jayptucker.heroesevolved.story.claire.ClaireHome;
import com.jayptucker.heroesevolved.story.claire.ClaireStory;
import com.jayptucker.heroesevolved.story.companion.PeterData;
import com.jayptucker.heroesevolved.story.companion.PeterHome;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.story.dialogue.DialogueTiming;
import com.jayptucker.heroesevolved.story.dialogue.Speech;
import io.netty.buffer.Unpooled;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.locale.Language;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

import static com.jayptucker.heroesevolved.endgame.EndBattleGameTests.*;

/**
 * Peter and Claire in Sylar's death (endgame/Reckoning; docs/the-living-seal.md): whichever of them came to the End faces
 * him before his last words, each line with its whole time in the box; then the hole takes Claire, then Peter after her,
 * then the players; and a scene called off before that sends them home. With neither there nothing changes.
 */
@GameTestHolder("heroesevolved") @PrefixGameTestTemplate(false)
public final class ReckoningGameTests {
    private static void tidy(GameTestHelper h) {
        HoleEatGameTests.spareTheIsland(false);
        clean(h);
        PeterHome.reset(h.getLevel().getServer());
        ClaireStory.reset(h.getLevel().getServer());
    }

    /** His last hit lands with {@code cast} in the End beside {@code p}. */
    private static EndBattle.Encounter dying(GameTestHelper h, ServerPlayer p, Cast cast) {
        MinecraftServer server = h.getLevel().getServer();
        var e = fight(h, p);
        toSylar(e);
        if (cast.peter()) h.assertTrue(PeterHome.summon(p).contains("is here"), "Peter is in the End");
        if (cast.claire()) {
            ClaireData.get(server).freedOffstage();
            h.assertTrue(ClaireHome.summon(p).contains("is here"), "Claire is in the End");
        }
        e.transition = 0;
        e.phase = 3;
        e.sylar.setHealth(1);
        EndBattle.sylarHit(e.sylar, e.sylar.damageSources().playerAttack(p), 20);
        h.assertTrue(e.cut != null && e.stageAge == -e.before() - e.cut.lead(), "The last cut begins");
        return e;
    }

    /** Single player never encodes a packet: who came must reach a real client whole, and nothing be left over after it. */
    @GameTest(template = "rewind_empty", batch = "endgame_reckoning1", timeoutTicks = 100)
    public static void theFilmReachesARealClientWhole(GameTestHelper h) {
        for (Cast cast : Cast.values()) {
            var company = cast == Cast.NONE ? LastCutPayload.Company.NOBODY : new LastCutPayload.Company(cast, cast.peter() ? 71 : -1,
                    cast.claire() ? 72 : -1, new Vec3(0, 0, 1), new Vec3(12.5, 64, -3), new Vec3(3, 63, 7), new Vec3(6.5, 64.5, 4));
            var sent = new LastCutPayload(9_000_000_123L, 7, -1, 9, true, new ItemStack(Items.DIAMOND_SWORD), new Vec3(1, 2, 3), new Vec3(1, 0, 0),
                    new Vec3(5, 2.5, 3), new Vec3(7, 2.5, 3), new Vec3(4, 5, 6), company, cast == Cast.PETER ? java.util.List.of() : java.util.List.of(
                    new LastCutGeometry.Run(81, 0, new Vec3(1, 2, 9), new Vec3(7.5, 2.5, 4), 182), new LastCutGeometry.Run(82, 1, new Vec3(2, 2, 9), new Vec3(8.5, 2.5, 3), 179)),
                    cast == Cast.CLAIRE ? UndoneGeometry.Scene.NONE : new UndoneGeometry.Scene(java.util.List.of(
                    new UndoneGeometry.Part(9, new Vec3(1, 2, 3), new Vec3(4, 2, 1), new Vec3(40, 2.5, 1), new Vec3(52, 1, 1)),
                    new UndoneGeometry.Part(81, new Vec3(2, 2, 3), new Vec3(5, 2, -1), new Vec3(9, 2, -4), new Vec3(11, 2, -5))), cast == Cast.PETER));
            var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), h.getLevel().registryAccess());
            LastCutPayload.STREAM_CODEC.encode(buffer, sent);
            var got = LastCutPayload.STREAM_CODEC.decode(buffer);
            h.assertTrue(buffer.readableBytes() == 0, "Nothing left over: " + cast);
            h.assertTrue(got.company().equals(company), "Who came: " + got.company());
            h.assertTrue(got.start() == sent.start() && got.sylar() == 7 && got.stabber() == -1 && got.holder() == 9 && got.halt() == sent.halt() && got.blink() && got.blade().is(Items.DIAMOND_SWORD)
                    && got.ground().equals(sent.ground()) && got.facing().equals(sent.facing()) && got.down().equals(sent.down()) && got.land().equals(sent.land()) && got.left().equals(sent.left()), "The rest: " + cast);
            h.assertTrue(got.undone().equals(sent.undone()) && got.undone().plays() == (cast != Cast.CLAIRE) && got.undone().down() == (cast == Cast.PETER), "And how it would have ended, with everyone in it: " + cast);
            h.assertTrue(got.runs().equals(sent.runs()) && got.tend() == sent.tend() && got.parting() == (cast == Cast.CLAIRE ? 0 : PartingGeometry.TICKS) && got.parting() == sent.parting() && got.players() == sent.players() && got.words() == sent.words(), "The same beats at both ends: " + cast);
        }
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "endgame_reckoning1", timeoutTicks = 100)
    public static void everyLineHasTimeToBeReadAndNobodyJumps(GameTestHelper h) {
        var lang = Language.getInstance();
        for (Cast cast : Cast.values()) {
            Line[] lines = ReckoningGeometry.lines(cast);
            if (cast == Cast.NONE) {
                h.assertTrue(lines.length == 0 && ReckoningGeometry.talk(cast) == 0 && ReckoningGeometry.pair(cast) == 0, "With neither, nothing is added");
                continue;
            }
            h.assertTrue(LastCutGeometry.CUT_TICKS + lines[0].at() >= ReckoningGeometry.ARRIVED, "They stand over him before the first word");
            for (int i = 0; i < lines.length; i++) {
                String text = lang.getOrDefault(lines[i].text());
                h.assertTrue(!text.equals(lines[i].text()), "English for " + lines[i].text());
                h.assertTrue(lines[i].who() == Who.SYLAR || (lines[i].who() == Who.PETER ? cast.peter() : cast.claire()), "Only who came speaks: " + text);
                h.assertTrue(cast != Cast.PETER || !text.contains("Peter"), "Peter doesn't name himself: " + text);
                h.assertTrue(cast != Cast.CLAIRE || !text.contains("Peter"), "Claire alone says nothing of Peter, who may be home, left behind or never met: " + text);
                int next = i + 1 < lines.length ? lines[i + 1].at() : ReckoningGeometry.talk(cast), needs = Speech.ticks(text);
                h.assertTrue(next - lines[i].at() >= needs, cast + " line " + i + " needs " + needs + " ticks in the box, and has " + (next - lines[i].at()) + ": " + text);
            }
            h.assertTrue(ReckoningGeometry.pair(cast) % HoleGeometry.JOLT_EVERY == 0, "The players' fight against it stays in step");
        }
        for (String shout : new String[]{"got_you", "dont_let_go", "wont", "peter", "no", "hold_on", "holy", "run", "stop_time", "help_her", "help_me"})
            h.assertTrue(lang.has("endgame.heroesevolved.reckoning." + shout), "English for the cry " + shout);
        // The user's own order, December 23, 2026: his powers are taken; she begins to fly away; he shouts to whoever can stop
        // time; they try, and the hole has their power first; it has her; he dives in after her.
        h.assertTrue(ReckoningGeometry.HIS + ReckoningGeometry.HIS_FOR < ReckoningGeometry.SLIP && ReckoningGeometry.SLIP + 20 < ReckoningGeometry.STOP
                && ReckoningGeometry.STOP < ReckoningGeometry.TRY && ReckoningGeometry.TRY + HaltGeometry.BREAK < ReckoningGeometry.GOES && ReckoningGeometry.GOES < ReckoningGeometry.CRY,
                "His powers, her, the shout, the try, their power, and then \"NO!\"");
        h.assertTrue(HaltGeometry.TURNED < HaltGeometry.REACH && HaltGeometry.DRAWN < HaltGeometry.SLOWS && HaltGeometry.SLOWS < HaltGeometry.TEAR && HaltGeometry.TEAR < HaltGeometry.FAILS
                && HaltGeometry.FAILS < HaltGeometry.BREAK && HaltGeometry.DOWN < HaltGeometry.TICKS && HaltGeometry.TICKS % HoleGeometry.JOLT_EVERY == 0, "Their clock opens and slows before it has the power, and never stops anything");
        h.assertTrue(HaltGeometry.minute(HaltGeometry.SLOWS) > HaltGeometry.minute(HaltGeometry.REACH) && HaltGeometry.minute(HaltGeometry.BREAK) < HaltGeometry.minute(HaltGeometry.FAILS), "Its hands run, slow, and are dragged backward");
        double left = ReckoningGeometry.away(ReckoningGeometry.TRY), then = ReckoningGeometry.away(ReckoningGeometry.GOES - 4);
        h.assertTrue(left > .08 && then < .5 && then > left && ReckoningGeometry.away(ReckoningGeometry.CRY) > .999, "She draws away all through it, near enough to be had back: " + left + " to " + then);
        // Claire first, Peter after her, and both gone before it turns on the players.
        h.assertTrue(ReckoningGeometry.SLIP < ReckoningGeometry.CRY && ReckoningGeometry.CRY < ReckoningGeometry.LEAP
                && ReckoningGeometry.gone(Cast.BOTH, Who.CLAIRE) < ReckoningGeometry.LEAP
                && ReckoningGeometry.gone(Cast.BOTH, Who.PETER) <= ReckoningGeometry.pair(Cast.BOTH), "She goes, he cries out, he leaps, then the players");
        // Nobody jumps from one part of it to the next, and she stays at the end of his arms until she slips.
        Vec3 hold = new Vec3(0, 64, 0), core = new Vec3(9, 83, 8);
        for (Cast cast : new Cast[]{Cast.BOTH, Cast.PETER, Cast.CLAIRE}) for (Who who : new Who[]{Who.PETER, Who.CLAIRE}) {
            if (who == Who.PETER ? !cast.peter() : !cast.claire()) continue;
            Vec3 before = null;
            for (int t = ReckoningGeometry.LIFT - 6; t <= ReckoningGeometry.gone(cast, who); t++) {
                Vec3 at = who == Who.PETER ? ReckoningGeometry.peter(cast, hold, core, t) : ReckoningGeometry.claire(cast, hold, core, t);
                double fast = t > ReckoningGeometry.flies(cast, who) ? 2.6 : .5;
                h.assertTrue(before == null || at.distanceTo(before) < fast, cast + " " + who + " moves " + (before == null ? 0 : at.distanceTo(before)) + " blocks at " + t);
                before = at;
            }
            h.assertTrue(before.distanceTo(core.subtract(0, ReckoningGeometry.MIDDLE, 0)) < .5, cast + " " + who + " ends in its heart");
        }
        h.succeed();
    }

    /** The hold, the wave and the way up on paper: in order, his last line all said first, nobody ever jumping. */
    @GameTest(template = "rewind_empty", batch = "endgame_reckoning1", timeoutTicks = 100)
    public static void theGripTheWaveAndTheRiseKeepTime(GameTestHelper h) {
        h.assertTrue(LastCutGeometry.CRACK < GripGeometry.LURCH && GripGeometry.LURCH < GripGeometry.SEIZE && GripGeometry.CLOSED < GripGeometry.HOIST && GripGeometry.UP < LastCutGeometry.CUT_TICKS,
                "He goes for them, the hand is out, it shuts, it lifts him, all before a word is said");
        h.assertTrue(EndGeometry.SPLITS[0] < GripGeometry.GATHER && GripGeometry.STRAINS < EndGeometry.WAVE && GripGeometry.THROWN + GripGeometry.LOOK < EndGeometry.PANICS
                && GripGeometry.THROWN + GripGeometry.KNELT < EndGeometry.HAUNTS && EndGeometry.HAUNTS < GripGeometry.RISE_FROM && GripGeometry.RISE_FROM < EndGeometry.WAVES[1]
                && GripGeometry.CAUGHT < EndGeometry.IMPLODES && GripGeometry.RISEN < EndGeometry.HOLE_OPEN && EndGeometry.HOLE_OPEN < EndGeometry.SWALLOWED,
                "It gets away from him, he sees that he isn't healing, he has one more thing to say, he rises, wave after wave, and goes into the middle of himself");
        Vec3 s = new Vec3(4, 64, -2), f = new Vec3(0, 0, 1), to = new Vec3(1, 0, 0), core = HoleGeometry.spot(s, 60);
        for (Cast cast : Cast.values()) {
            Vec3 before = null;
            int talk = ReckoningGeometry.talk(cast) + EndGeometry.WORDS_TICKS;
            for (float t = LastCutGeometry.CRACK; t < LastCutGeometry.CUT_TICKS + talk + EndGeometry.SWALLOWED; t += .5F) {
                float u = t - LastCutGeometry.CUT_TICKS, a = u - talk;
                Vec3 at = u < 0 ? GripGeometry.caught(cast, s, f, t) : a < 0 ? GripGeometry.hung(cast, s, u) : a < EndGeometry.HOLE_OPEN ? GripGeometry.rising(cast, s, core, a)
                        : GripGeometry.pulled(GripGeometry.opens(cast, s, core), core, a);
                // (It has him up to where the hole will be in under five seconds.)
                h.assertTrue(before == null || at.distanceTo(before) < (a > GripGeometry.RISE_FROM ? .6 : .2), cast + " moves him " + (before == null ? 0 : at.distanceTo(before)) + " at " + t + " (" + a + ")");
                h.assertTrue(at.y > s.y - .01, cast + " has him in the ground at " + t);
                before = at;
            }
            for (Who who : new Who[]{Who.PETER, Who.CLAIRE}) {
                if (who == Who.PETER ? !cast.peter() : !cast.claire()) continue;
                Vec3 from = ReckoningGeometry.mark(cast, who, s, f, to), land = GripGeometry.lands(cast, who, s, f, to, 1), was = from;
                h.assertTrue(land.distanceTo(s) > from.distanceTo(s) + 3 && GripGeometry.reaches(from.distanceTo(s)) <= GripGeometry.THROWN - EndGeometry.WAVE + 1, "Thrown well back, and by the front as it reaches them");
                h.assertTrue(land.subtract(s).normalize().dot(from.subtract(s).normalize()) > .97, cast + " " + who + " goes straight away from him");
                for (float x = 0; x <= GripGeometry.SLID + 2; x += .5F) {
                    Vec3 at = GripGeometry.blown(from, land, x);
                    h.assertTrue(at.distanceTo(was) < .6 && at.y > s.y - .01, who + " jumps " + at.distanceTo(was) + " at " + x);
                    was = at;
                }
                // Every other wave of it shoves them, a skid at a time, to where the hole will catch them.
                Vec3 hold = s.add(12, 0, 0), up = who == Who.PETER ? ReckoningGeometry.peter(cast, hold, core, ReckoningGeometry.LIFT) : ReckoningGeometry.claire(cast, hold, core, ReckoningGeometry.LIFT);
                for (float a = GripGeometry.RISE_FROM; a <= GripGeometry.CAUGHT; a += .5F) {
                    Vec3 at = GripGeometry.buffeted(cast, who, land, hold, core, a);
                    h.assertTrue(at.distanceTo(was) < .9, cast + " " + who + " jumps " + at.distanceTo(was) + " as it shoves them, at " + a);
                    was = at;
                }
                h.assertTrue(was.distanceTo(up) < .01, "And it has them where the hole lifts her from: " + was + ", " + up);
            }
        }
        h.succeed();
    }

    /** It isn't his doing (the user, December 25, 2026): he splits a step at a time, once more with every wave, and has the time to be afraid of it. */
    @GameTest(template = "rewind_empty", batch = "endgame_reckoning1", timeoutTicks = 100)
    public static void itGetsAwayFromHimAStepAtATime(GameTestHelper h) {
        var lang = Language.getInstance();
        String healing = lang.getOrDefault("endgame.heroesevolved.hole.healing"), haunt = lang.getOrDefault("endgame.heroesevolved.hole.haunt");
        h.assertTrue(healing.equals("I- I'm not healing… why am I not healing?") && haunt.equals("Looks like no matter what happens, I will ALWAYS haunt all of you."), "What he says, in the user's words: " + healing + " " + haunt);
        h.assertTrue(EndGeometry.PANICS + Speech.ticks(healing) <= EndGeometry.HAUNTS, "The first has its time in the box: " + Speech.ticks(healing));
        h.assertTrue(EndGeometry.HAUNTS + Speech.ticks(haunt) <= EndGeometry.WAVES[2], "And the second, before the sky is full of it: " + Speech.ticks(haunt));
        h.assertTrue(EndGeometry.HAUNTS + DialogueTiming.ticks(haunt) <= GripGeometry.RISE_FROM, "And he has said it before it lifts him: " + DialogueTiming.ticks(haunt));
        // Claire's hands are at her mouth before the word, and it is out before she is off the ground.
        String holy = lang.getOrDefault("endgame.heroesevolved.reckoning.holy");
        h.assertTrue(ReckoningGeometry.GASPS < ReckoningGeometry.HOLY && ReckoningGeometry.HOLY + DialogueTiming.ticks(holy) <= ReckoningGeometry.LIFT && holy.endsWith("-")
                && EndGeometry.HOLE_OPEN < EndGeometry.HOLE_OPEN + HoleGeometry.INRUSH_FROM + ReckoningGeometry.GASPS, "She sees the hole, and never gets the rest of it out: " + holy);
        int was = 0;
        for (float a = -20; a <= EndGeometry.HOLE_OPEN; a += .5F) {
            int n = EndGeometry.splits(a);
            h.assertTrue(n == was || n == was + 1, "One split at a time, and none of them ever heals: " + was + " to " + n + " at " + a);
            h.assertTrue(n == 0 ? EndGeometry.sinceSplit(a) < 0 : EndGeometry.sinceSplit(a) >= 0 && EndGeometry.sinceSplit(a) <= a, "Since the last of them, at " + a);
            was = n;
        }
        h.assertTrue(was == EndGeometry.SPLITS.length, "All of them, by the time he is gone: " + was);
        for (int wave : EndGeometry.WAVES) h.assertTrue(java.util.Arrays.stream(EndGeometry.SPLITS).anyMatch(split -> split == wave), "Every wave comes out of a split: " + wave);
        // A picture of him for every one of them (tools/generate-rupture.py), and one of the light behind.
        for (int i = 0; i <= 1 + EndGeometry.SPLITS.length; i++) h.assertTrue(texture("sylar_rupture_" + i), "Drawn: " + i);
        h.assertTrue(texture("sylar_rupture_light"), "The light in him is drawn");
        h.assertTrue(GripGeometry.size(EndGeometry.IMPLODES) == 1 && GripGeometry.size(EndGeometry.HOLE_OPEN) < .05F, "All of him until it turns round, and then next to nothing");
        h.succeed();
    }

    /** Whether {@code by} has just said it to {@code p}: read, and put away (no server tick passes in here to do that). */
    private static boolean heard(ServerPlayer p, net.minecraft.world.entity.Entity by, String key) {
        Dialogue.Talk talk = Dialogue.of(p);
        boolean said = talk != null && talk.speaker == by && talk.line().contains(Language.getInstance().getOrDefault("endgame.heroesevolved." + key));
        Speech.cut(List.of(p));
        return said;
    }

    private static boolean texture(String name) { return ReckoningGameTests.class.getResource("/assets/heroesevolved/textures/entity/" + name + ".png") != null; }

    @GameTest(template = "rewind_empty", batch = "endgame_reckoning2", timeoutTicks = 600)
    public static void theyFaceHimThenItTakesClaireThenPeterThenThePlayers(GameTestHelper h) {
        tidy(h);
        try {
            MinecraftServer server = h.getLevel().getServer();
            var p = player(h, 16);
            // (Whom Peter shouts to.)
            p.setData(com.jayptucker.heroesevolved.data.ModDataAttachments.PLAYER_ABILITIES, com.jayptucker.heroesevolved.ability.data.PlayerAbilityData.empty()
                    .replaceWithUnlockedPower(com.jayptucker.heroesevolved.ability.registry.ModAbilities.TIME_MANIPULATION_ID));
            var e = dying(h, p, Cast.BOTH);
            Reckoning r = Reckoning.current();
            h.assertTrue(r != null && r.cast == Cast.BOTH && e.cut.reckoning == r, "Both step into the scene");
            h.assertTrue(e.before() == LastCutGeometry.CUT_TICKS + PartingGeometry.TICKS + ReckoningGeometry.talk(Cast.BOTH) + EndGeometry.WORDS_TICKS, "The victory waits for whoever came back to go, and for them to have their say");
            h.assertTrue(PeterHome.find(server) == null && ClaireHome.find(server) == null && !PeterHome.present(server) && !ClaireHome.present(server),
                    "Their own bodies are out of the world: one Peter, one Claire");
            StoryActorEntity peter = r.actor(Who.PETER), claire = r.actor(Who.CLAIRE);
            h.assertTrue(peter.role() == StoryActorEntity.Role.PETER_BANDAGED && claire.role() == StoryActorEntity.Role.CLAIRE, "As they look at home");
            // Peter catches him as he starts at the one he threw again, and has him up off his feet.
            Vec3 s = e.cut.ground;
            int first = -EndGeometry.WORDS_TICKS - ReckoningGeometry.talk(Cast.BOTH), clock = first - LastCutGeometry.CUT_TICKS;
            while (e.stageAge < clock + GripGeometry.CLOSED - 2) e.tick();
            h.assertTrue(e.sylar.position().subtract(s).dot(e.cut.facing) > .5 && Math.abs(e.sylar.getY() - s.y) < .01 && peter.pose() == Pose.SEIZE, "He goes for them, Peter's hand out at him: " + e.sylar.position().subtract(s));
            while (e.stageAge < clock + GripGeometry.UP + 14) e.tick();
            h.assertTrue(e.sylar.getY() > s.y + GripGeometry.HELD - .1 && e.sylar.castPose() == com.jayptucker.heroesevolved.story.sylar.SylarEntity.Pose.SEIZED, "Caught, and held up off the ground: " + (e.sylar.getY() - s.y));
            while (e.stageAge < first + ReckoningGeometry.lines(Cast.BOTH)[1].at() + 20) e.tick();
            for (StoryActorEntity actor : new StoryActorEntity[]{peter, claire}) {
                double far = actor.position().subtract(e.sylar.position()).horizontalDistance();
                h.assertTrue(far > 1.6 && far < 3.4, "They stand over him: " + far + " blocks off");
                h.assertTrue(Math.abs(Mth.wrapDegrees(actor.getYRot() - LastCutGeometry.yaw(LastCutGeometry.facing(actor.position(), e.sylar.position(), Vec3.ZERO)))) < 5, "Turned to him");
            }
            h.assertTrue(claire.pose() == Pose.ACCUSE && peter.pose() == Pose.GRASP && e.sylar.getY() > s.y + .4, "She throws it at him, and Peter holds him there for it");
            h.assertTrue(e.words == 0 && Math.abs(Mth.wrapDegrees(e.sylar.getYHeadRot() - LastCutGeometry.yaw(LastCutGeometry.facing(e.sylar.position(), claire.position(), Vec3.ZERO)))) < 12,
                    "He looks at her while she talks, and has none of his last words yet");
            while (e.stageAge < 0) e.tick();
            h.assertTrue(e.words == EndGeometry.WORD_AT.length, "Then his last words");
            // His last line said in Peter's grip, and then the wave: the two of them on their backs, and he goes up.
            while (e.stageAge < EndGeometry.WAVE) { e.tick(); h.assertTrue(e.sylar.getY() < s.y + 1 && peter.pose() != Pose.BLOWN, "Held until the wave, at " + e.stageAge); }
            Vec3 stood = peter.position(), stands = claire.position();
            while (e.stageAge < GripGeometry.THROWN + GripGeometry.LOOK) e.tick();
            for (StoryActorEntity actor : new StoryActorEntity[]{peter, claire}) {
                Vec3 was = actor == peter ? stood : stands;
                h.assertTrue(actor.pose() == Pose.BLOWN && actor.position().subtract(s).horizontalDistance() > was.subtract(s).horizontalDistance() + 1, "Thrown back from him: " + was + " to " + actor.position());
                h.assertTrue(Math.abs(Mth.wrapDegrees(actor.getYHeadRot() - LastCutGeometry.yaw(LastCutGeometry.facing(actor.position(), s, Vec3.ZERO)))) < 5, "Their faces to him");
            }
            // He is afraid of it; and then he turns to Peter.
            while (e.stageAge < EndGeometry.PANICS - 1) e.tick();
            Speech.cut(List.of(p));
            while (e.stageAge < EndGeometry.PANICS + 1) e.tick();
            h.assertTrue(heard(p, e.sylar, "hole.healing") && e.sylar.getY() < s.y + .1, "\"Why am I not healing?\", on the ground: " + (e.sylar.getY() - s.y));
            while (e.stageAge < EndGeometry.HAUNTS + 1) e.tick();
            h.assertTrue(heard(p, e.sylar, "hole.haunt") && Math.abs(Mth.wrapDegrees(e.sylar.getYHeadRot() - LastCutGeometry.yaw(LastCutGeometry.facing(e.sylar.position(), peter.position(), Vec3.ZERO)))) < 15, "He says it to Peter");
            h.assertTrue(peter.pose() == Pose.BLOWN && claire.pose() == Pose.BLOWN, "who is on one knee still");
            while (e.stageAge < EndGeometry.WAVES[1] + GripGeometry.REACHED + GripGeometry.SHOVES) e.tick();
            h.assertTrue(peter.pose() == Pose.BUFFETED && claire.pose() == Pose.BUFFETED && e.sylar.getY() > s.y + .5, "Up into it, as it takes him off the ground and shoves them back: " + (e.sylar.getY() - s.y));
            while (!BlackHole.open(server)) e.tick();
            h.assertTrue(e.sylar.getY() > s.y + 2.9 && e.sylar.position().subtract(s).horizontalDistance() < .3, "And he is the hole, up in the sky: " + (e.sylar.getY() - s.y));
            h.assertTrue(r.core.distanceTo(HoleGeometry.spot(s, e.data.floor)) < .01 && BlackHole.at(server).distanceTo(r.core) < .01, "Where the film has it, over where he stood");
            boolean claireFirst = false;
            int whole = HoleGeometry.INRUSH_FROM + ReckoningGeometry.pair(Cast.BOTH);
            for (int since = 1; since <= whole; since++) {
                Reckoning.pull(e.level, since);
                int at = since - HoleGeometry.INRUSH_FROM;
                if (at == ReckoningGeometry.GASPS - 4) h.assertTrue(peter.getXRot() < -25 && claire.getXRot() < -25, "They look up at it, not at where he stood: " + peter.getXRot() + ", " + claire.getXRot());
                if (at == ReckoningGeometry.HOLY + 1) h.assertTrue(claire.pose() == Pose.GASPS && heard(p, claire, "reckoning.holy"), "Claire's hands are at her mouth, and she says as much of it as she gets to");
                if (at == ReckoningGeometry.LIFT + 2) h.assertTrue(claire.pose() == Pose.HELD || claire.pose() == Pose.HOLD_ON, "and it has her off the ground: " + claire.pose());
                if (at == 40) {
                    h.assertTrue(peter.pose() == Pose.HOLD_ON && claire.pose() == Pose.HELD, "He has her by the arm, and she is in the air");
                    Vec3 hands = ReckoningGeometry.clasp(r.hold, r.core, at), middle = claire.position().add(0, ReckoningGeometry.MIDDLE, 0);
                    h.assertTrue(claire.getY() > peter.getY() + .8 && Math.abs(hands.distanceTo(middle) - Math.hypot(ReckoningGeometry.REACHED + ReckoningGeometry.slid(40), ReckoningGeometry.RAISED)) < .01,
                            "At the end of his arms");
                    h.assertTrue(middle.distanceTo(r.core) < hands.distanceTo(r.core), "Out toward the hole");
                }
                if (at == ReckoningGeometry.STOP + 12) {
                    float to = LastCutGeometry.yaw(LastCutGeometry.facing(peter.position(), p.position(), Vec3.ZERO));
                    h.assertTrue(LastCut.holder() == p && peter.pose() == Pose.CALL && Math.abs(Mth.wrapDegrees(peter.getYRot() - to)) < 5, "He turns to the one who can stop time, and shouts to them");
                    h.assertTrue(claire.position().distanceTo(peter.position()) > 2.5 && !ClaireData.get(server).crossed(), "She is out of his reach, and not gone");
                }
                if (at == ReckoningGeometry.TRY + HaltGeometry.BREAK) h.assertTrue(!claire.isRemoved() && peter.pose() == Pose.CALL, "Their power goes, and she is still there to be saved");
                if (at == ReckoningGeometry.CRY + 1) h.assertTrue(peter.pose() == Pose.CRY_OUT, "\"NO!\"");
                if (ClaireData.get(server).crossed() && !PeterData.get(server).crossed()) claireFirst = true;
                h.assertTrue(claireFirst || !PeterData.get(server).crossed(), "Never Peter before Claire");
            }
            h.assertTrue(claireFirst && PeterData.get(server).crossed() && Reckoning.current() == null, "Claire went first, then Peter, and it is done with them");
            h.assertTrue(claire.isRemoved() && peter.isRemoved() && !BlackHole.held(p), "Gone, and the player not yet");
            h.assertTrue(!PeterHome.present(server) && !ClaireHome.present(server) && PeterData.taken(server) && ClaireData.get(server).freed(),
                    "Nowhere in this world, though it remembers saving them");
            h.assertTrue(PeterHome.status(server).contains("black hole") && ClaireHome.status(server).contains("black hole"), "The console says where they are");
            var saved = PeterData.load(PeterData.get(server).save(new CompoundTag(), server.registryAccess()), server.registryAccess());
            var hers = ClaireData.load(ClaireData.get(server).save(new CompoundTag(), server.registryAccess()), server.registryAccess());
            h.assertTrue(saved.crossed() && hers.crossed(), "And it is saved");
            // The console puts it all back: they are on their way home.
            BlackHole.reset(server);
            h.assertTrue(!PeterData.get(server).crossed() && !ClaireData.get(server).crossed() && PeterHome.status(server).contains("coming back home"), "Closing the hole gives them back");
        } finally { tidy(h); }
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "endgame_reckoning3", timeoutTicks = 800)
    public static void thePlayersBraceUntilItIsDoneWithThem(GameTestHelper h) {
        tidy(h);
        HoleEatGameTests.spareTheIsland(true);
        var p = player(h, 16);
        var e = dying(h, p, Cast.CLAIRE);
        MinecraftServer server = h.getLevel().getServer();
        h.assertTrue(Reckoning.current() != null && Reckoning.current().cast == Cast.CLAIRE && Reckoning.current().actor(Who.PETER) == null, "Only Claire came");
        EndBattle.operatorStart(p, 10);
        e.tick();
        h.assertTrue(BlackHole.open(server) && Reckoning.current() != null, "Skipped to the hole, it still has her to take");
        // The hole's own clock from here (the fight's is over long before): the world's ticks.
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(ClaireData.get(server).crossed(), "It takes Claire"))
                .thenExecute(() -> h.assertTrue(!BlackHole.held(p) && !PeterData.get(server).crossed(), "Before the player; Peter wasn't there"))
                .thenWaitUntil(() -> h.assertTrue(BlackHole.held(p), "Then the player"))
                .thenExecute(() -> {
                    long since = e.level.getGameTime() - HoleData.get(server).drawnAt();
                    h.assertTrue(since >= HoleGeometry.SWEEP_FROM + ReckoningGeometry.pair(Cast.CLAIRE), "Swept in once it was done with her (" + since + ")");
                    tidy(h);
                })
                .thenSucceed();
    }

    @GameTest(template = "rewind_empty", batch = "endgame_reckoning4", timeoutTicks = 400)
    public static void calledOffTheyAreOnTheirWayHome(GameTestHelper h) {
        tidy(h);
        try {
            MinecraftServer server = h.getLevel().getServer();
            var p = player(h, 16);
            var e = dying(h, p, Cast.BOTH);
            StoryActorEntity peter = Reckoning.current().actor(Who.PETER);
            while (e.stageAge < -EndGeometry.WORDS_TICKS - 300) e.tick();
            h.assertTrue(EndBattle.operatorStart(p, 9).contains("cut short") && e.stageAge == -1, "The console skips what they say with the rest");
            EndBattle.reset(server, false);
            h.assertTrue(Reckoning.current() == null && peter.isRemoved(), "Called off, the scene is over");
            h.assertTrue(!PeterData.get(server).crossed() && !ClaireData.get(server).crossed()
                    && PeterHome.status(server).contains("coming back home") && ClaireHome.status(server).contains("coming back home"), "And they are on their way home");
        } finally { tidy(h); }
        h.succeed();
    }

    /** Every packet sent to {@code p} from here on. */
    private static List<Packet<?>> sentTo(ServerPlayer p) {
        List<Packet<?>> sent = new ArrayList<>();
        p.connection = new ServerGamePacketListenerImpl(p.getServer(), p.connection.getConnection(), p, CommonListenerCookie.createInitial(p.getGameProfile(), false)) {
            @Override public void send(Packet<?> packet) { sent.add(packet); }
        };
        return sent;
    }

    /** How often his death's film was sent among {@code sent}. */
    private static long films(List<Packet<?>> sent) {
        return sent.stream().filter(s -> s instanceof ClientboundCustomPayloadPacket c && c.payload() instanceof LastCutPayload).count();
    }

    /**
     * The console's switch for this cutscene: off, nobody is sent its film, his last hit opens the hole, and all his death
     * does is done. The hole still takes them as it takes those who saw the film: one after another, unhurt meanwhile.
     */
    @GameTest(template = "rewind_empty", batch = "endgame_reckoning6", timeoutTicks = 400)
    public static void withItsCutsceneOffTheHoleOpensAtOnce(GameTestHelper h) {
        tidy(h);
        var on = com.jayptucker.heroesevolved.config.HeroesEvolvedConfig.COMMON.cutscenes.get(com.jayptucker.heroesevolved.cutscene.Cutscene.DEATH);
        try {
            MinecraftServer server = h.getLevel().getServer();
            var p = player(h, 16);
            var sent = sentTo(p);
            dying(h, p, Cast.NONE);
            h.assertTrue(films(sent) == 1, "On, they are sent his film: " + films(sent));
            tidy(h);
            on.set(false);
            p = player(h, 16);
            sent = sentTo(p);
            var e = fight(h, p);
            toSylar(e);
            ClaireData.get(server).freedOffstage();
            h.assertTrue(ClaireHome.summon(p).contains("is here"), "Claire is in the End");
            e.transition = 0;
            e.phase = 3;
            e.sylar.setHealth(1);
            EndBattle.sylarHit(e.sylar, e.sylar.damageSources().playerAttack(p), 20);
            h.assertTrue(e.stage == EndBattle.VICTORY && e.stageAge == EndGeometry.HOLE_OPEN - 1, "All of it is passed over: " + e.stageAge);
            e.tick();
            h.assertTrue(BlackHole.open(server), "The hole opens the next moment");
            h.assertTrue(films(sent) == 0, "Nothing is played: " + films(sent));
            h.assertTrue(Inrush.in(p.getUUID()), "It drags them in as it does those who saw the film");
            float health = p.getHealth();
            p.hurt(p.damageSources().generic(), 6);
            h.assertTrue(LastCut.watching(p) && p.getHealth() == health, "Nothing hurts them meanwhile");
            for (int since = 1; since <= HoleGeometry.INRUSH_FROM + ReckoningGeometry.pair(Cast.CLAIRE); since++) Reckoning.pull(e.level, since);
            h.assertTrue(ClaireData.get(server).crossed(), "And still takes Claire");
        } finally { on.set(true); tidy(h); }
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "endgame_reckoning5", timeoutTicks = 400)
    public static void peterAloneSpeaksForHerAndNeitherChangesNothing(GameTestHelper h) {
        tidy(h);
        try {
            MinecraftServer server = h.getLevel().getServer();
            var p = player(h, 16);
            var e = dying(h, p, Cast.PETER);
            Reckoning r = Reckoning.current();
            h.assertTrue(r != null && r.cast == Cast.PETER && r.actor(Who.CLAIRE) == null, "Only Peter came");
            while (e.stageAge < 0) e.tick();
            h.assertTrue(e.sylar.getY() > e.cut.ground.y + .4, "Alone, he holds him just the same");
            while (!BlackHole.open(server)) e.tick();
            for (int since = 1; since <= HoleGeometry.INRUSH_FROM + ReckoningGeometry.pair(Cast.PETER); since++) {
                Reckoning.pull(e.level, since);
                if (since == HoleGeometry.INRUSH_FROM + ReckoningGeometry.ONE_STOP + 12) h.assertTrue(r.actor(Who.PETER).pose() == Pose.CALL, "Alone he shouts for it too");
            }
            h.assertTrue(PeterData.get(server).crossed() && !ClaireData.get(server).crossed(), "It takes him, and Claire is wherever she was");
            tidy(h);
            p = player(h, 16);
            e = dying(h, p, Cast.NONE);
            h.assertTrue(Reckoning.current() == null && e.cut.talk() == 0 && Reckoning.pairing() == 0
                    && e.stageAge == -(LastCutGeometry.CUT_TICKS + EndGeometry.WORDS_TICKS), "With neither there nobody has anything to say to him");
            // (From when he cracks: he comes down out of the air onto his feet as the cut begins.)
            while (e.stageAge < LastCutGeometry.CRACK - e.before()) e.tick();
            while (e.stageAge < EndGeometry.WAVE) {
                e.tick();
                h.assertTrue(e.sylar.getY() < e.cut.ground.y + .4, "Nobody lifts him: " + (e.sylar.getY() - e.cut.ground.y) + " up at " + e.stageAge);
            }
            while (e.stageAge < EndGeometry.HOLE_OPEN - 1) e.tick();
            h.assertTrue(e.sylar.getY() > e.cut.ground.y + 2.9, "And he goes up into the sky by himself: " + (e.sylar.getY() - e.cut.ground.y));
        } finally { tidy(h); }
        h.succeed();
    }
}

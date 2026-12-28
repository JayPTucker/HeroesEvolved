package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.endgame.EndBattleGameTests;
import com.jayptucker.heroesevolved.flare.FlareNews.Stage;
import com.jayptucker.heroesevolved.network.DialoguePayload;
import com.jayptucker.heroesevolved.reborn.PeterLand.About;
import com.jayptucker.heroesevolved.reborn.PeterLand.Know;
import com.jayptucker.heroesevolved.reborn.PeterLand.Topic;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Role;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** What Peter tells anyone who asks him about the land ({@link PeterLand}): that he has an answer for all of it, that he never says more than he knows, and that friends can sit in on it. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class PeterLandGameTests {
    /** What he never says, whenever he is asked: what is coming to the sun by its name, and all he has no way of knowing. */
    private static final List<String> NEVER = List.of("flare", "endborn", "noonday", "relay log", "suresh", "sylar", "halcyon", "basement", "electrokinesis", "heroesevolved");
    /** The longest line the box holds at the smallest size it is drawn. */
    private static final int LONGEST = 330;

    /**
     * What he has nothing to say about, and why. <b>Something new goes here only if he couldn't know about it, or if a scene of its own has him speak
     * of it:</b> anything else gets a line in {@code reborn/PeterLand} (Jay, December 25, 2026).
     */
    private static final Map<String, String> NOT_HIS = Map.ofEntries(
            Map.entry("lily_scarf", "the story's: it is her father's to be given"), Map.entry("lilys_tracker", "the story's: Guynorman's own"), Map.entry("survey_pass", "the story's: Wendell's"),
            Map.entry("drift_button", "the story's: OldPeter.told"), Map.entry("noon_glass", "the Director's, and nobody in a town has seen it"),
            Map.entry("fractured_star", "the old End's, after he had gone"), Map.entry("breach_seed", "the old End's, after he had gone"), Map.entry("anchor_of_return", "the old End's, after he had gone"),
            Map.entry("worldline_sigil", "the old End's, after he had gone"), Map.entry("brass_movement", "from the Collection, which he never saw"), Map.entry("repair_ticket", "from the Collection, which he never saw"),
            Map.entry("music_disc_the_collection", "a record"), Map.entry("music_disc_containment", "a record"), Map.entry("music_disc_inheritance", "a record"),
            Map.entry("eclipse_emblem", "a picture for the creative menu"), Map.entry("girder", "it holds a roof up"));

    /** Every way things can stand in the world. */
    private static List<Know> ways() {
        List<Know> out = new ArrayList<>();
        for (int bits = 0; bits < 2048; bits++) for (Stage sun : Stage.values()) out.add(new Know((bits & 1) != 0, (bits & 2) != 0, (bits & 4) != 0, (bits & 8) != 0, (bits & 16) != 0, (bits & 32) != 0, (bits & 64) != 0, (bits & 128) != 0, (bits & 256) != 0, (bits & 512) != 0, (bits & 1024) != 0, sun));
        return out;
    }
    private static StoryActorEntity peter(GameTestHelper h) {
        StoryActorEntity him = StoryActorEntity.spawn(h.getLevel(), Role.PETER_OLD, Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 2, 3))), 0, "reborn_test");
        h.assertTrue(him != null, "He stands there");
        return him;
    }
    private static List<Item> ours() { return BuiltInRegistries.ITEM.stream().filter(i -> BuiltInRegistries.ITEM.getKey(i).getNamespace().equals(HeroesEvolved.MOD_ID)).toList(); }

    @GameTest(template = "rewind_empty", batch = "reborn.peter.land", timeoutTicks = 100)
    public static void heNeverSaysMoreThanHeKnows(GameTestHelper h) {
        Set<String> asks = new HashSet<>();
        for (Topic t : PeterLand.TOPICS) {
            h.assertTrue(t.about() == null ? t.asks().isEmpty() : asks.add(t.asks()), "One question, once: " + t.asks());
            for (Know k : ways()) {
                List<String> says = t.says().apply(k);
                h.assertTrue(!says.isEmpty(), "He has something to say to " + t.asks());
                for (String l : says) {
                    String low = l.toLowerCase(Locale.ROOT);
                    h.assertTrue(!l.isBlank() && l.length() <= LONGEST, t.asks() + " (" + l.length() + "): " + l);
                    for (String no : NEVER) h.assertTrue(!low.contains(no), "He never says " + no + ": " + l);
                    if (!k.out() && t.when().test(k)) h.assertTrue(!low.contains("keeps the sun off") && !low.contains("for the sun") && !low.contains("what comes down on it"), "Nobody has told him yet what a Sky Shield is for: " + l);
                    if (!k.came() && t.when().test(k)) h.assertTrue(!low.contains("only step to somewhere"), "They haven't told him about the tall ones yet: " + l);
                }
            }
        }
        for (Know k : ways()) for (About a : About.values()) h.assertTrue(PeterLand.open(a, k).size() >= 2, "There is always something to ask him: " + a + " " + k);
        // Whether anything is the matter with the sun is one question, and only while there is.
        for (Know k : ways()) h.assertTrue(PeterLand.open(About.NEED, k).stream().filter(t -> t.asks().contains("the sun?")).count() == (k.sun() == Stage.QUIET ? 0 : 1), "Before it is struck nobody has a word to say about it: " + k);
        h.succeed();
    }

    /** <b>Anything new of ours fails this until he has something to say about it</b> ({@code reborn/PeterLand}), an ore by its own name. */
    @GameTest(template = "rewind_empty", batch = "reborn.peter.land", timeoutTicks = 100)
    public static void heKnowsWhatEverythingIsFor(GameTestHelper h) {
        Know k = new Know(true, true, true, true, true, true, true, true, true, true, true, Stage.WEEKS);
        List<String> none = new ArrayList<>();
        for (Item i : ours()) {
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(i);
            Topic t = PeterLand.about(new ItemStack(i), k);
            if (t == null && (id.getPath().endsWith("_ore") || id.getPath().startsWith("raw_") || id.getPath().endsWith("_ingot"))) none.add(id.getPath());
            if (t != null && id.getPath().endsWith("_ore")) h.assertTrue(t.about() == About.GROUND && id.getPath().contains(t.asks().toLowerCase(Locale.ROOT)), id + " is asked about by its own name: " + t.asks());
        }
        h.assertTrue(none.isEmpty(), "Peter has nothing to say about " + none);
        // Everything else of ours: he knows it, or there is a reason he doesn't.
        List<String> strange = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        for (Item i : ours()) {
            String id = BuiltInRegistries.ITEM.getKey(i).getPath();
            ids.add(id);
            if (NOT_HIS.containsKey(id) == (PeterLand.about(new ItemStack(i), k) != null)) strange.add(id);
        }
        h.assertTrue(strange.isEmpty(), "Give Peter a line on it in reborn/PeterLand, or say in NOT_HIS why he couldn't know: " + strange);
        h.assertTrue(ids.containsAll(NOT_HIS.keySet()), "What he can't know is still in the game: " + NOT_HIS.keySet().stream().filter(id -> !ids.contains(id)).toList());
        for (String id : List.of("helixite_shard", "corona_cell", "force_field_generator", "aerolite_boots", "helix_plate", "eclipse_calendar", "fallen_light")) {
            Item i = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, id));
            h.assertTrue(i != Items.AIR && PeterLand.about(new ItemStack(i), k) != null, "He knows what a " + id + " is");
        }
        // What a thing is comes before what it is made of.
        for (String[] of : new String[][] {{"polarite_ingot", "Polarite"}, {"dayglass_arrow", "Something to fight with"}, {"ballast_hammer", "Something to fight with"}, {"nightglass_flask", "Something to fight with"},
                {"nightglass_panel", "Something to guard a house"}, {"alarm_beacon", "Something to guard a house"}, {"launch_pad", "Something to get about on"}, {"counterweight_boots", "Something to get about on"},
                {"healing_syringe", "Something for when I'm hurt"}, {"ballast_core", "Something to wear"}, {"eclipse_cuirass", "Something to wear"}, {"nightglass_helmet", "Something to wear"}, {"aerolite_boots", "Something to wear"},
                {"meteor_radar", "Something that finds things"}, {"centrifuge", "What do the machines run on?"}, {"suit_fabricator", "Something to wear"}, {"cryochamber", "Something for when I'm hurt"},
                {"radiation_hood", "How do I go out in that sun?"}, {"hiro_sword_shards", ""}, {"sylars_watch", ""}}) {
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, of[0]);
            Topic t = PeterLand.about(new ItemStack(BuiltInRegistries.ITEM.get(id)), k);
            h.assertTrue(t != null && t.asks().equals(of[1]), "Shown a " + of[0] + ", he talks about that: " + (t == null ? null : t.asks()));
        }
        h.assertTrue(PeterLand.about(new ItemStack(Items.COMPASS), k) != null && PeterLand.about(new ItemStack(Items.BREAD), k) == null && PeterLand.about(ItemStack.EMPTY, k) == null, "and doesn't need bread explained");
        h.succeed();
    }

    /** Walked as a player would: every menu fits its page, every answer comes back to the menu it was asked from, and there is a way out of it all. */
    @GameTest(template = "rewind_empty", batch = "reborn.peter.land", timeoutTicks = 200)
    public static void hisMenusLeadBackAndOut(GameTestHelper h) {
        StoryActorEntity him = peter(h);
        ServerPlayer p = EndBattleGameTests.player(h, 5);
        try {
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "helixite_shard"))));
            Set<String> said = Dialogue.explore(p, () -> {
                Dialogue.Script s = new Dialogue.Script();
                PeterLand.ask(s, p, him, then -> then.say("Mind the step."));
                Dialogue.start(p, him, him.speakerName(), him.voice(), s, null);
            }, talk -> h.assertTrue(Dialogue.replies(talk).size() <= DialoguePayload.MAX_REPLIES, "It fits: " + Dialogue.replies(talk)));
            Know k = Know.of(p.server);
            for (About a : About.values()) {
                h.assertTrue(said.contains(a.asks), "He can be asked: " + a.asks);
                for (Topic t : PeterLand.open(a, k)) h.assertTrue(said.contains(t.asks()), "and all of it: " + t.asks());
            }
            h.assertTrue(said.contains("[Show him the Helixite Shard]") && said.contains("That's all I wanted to know."), "They can hold something out to him, and stop: " + said);
        } finally { Dialogue.quit(p); him.discard(); EndBattleGameTests.clean(h); }
        h.succeed();
    }

    /** He is asked by one of them; another comes in on it, sees the page he is on, and can be handed the talk to ask their own. */
    @GameTest(template = "rewind_empty", batch = "reborn.peter.land", timeoutTicks = 200)
    public static void aFriendSitsInOnIt(GameTestHelper h) {
        StoryActorEntity him = peter(h);
        ServerPlayer p = EndBattleGameTests.player(h, 5), friend = EndBattleGameTests.player(h, 6);
        try {
            Dialogue.Script s = new Dialogue.Script();
            PeterLand.ask(s, p, him, then -> then.say("Mind the step."));
            Dialogue.Talk talk = Dialogue.start(p, him, him.speakerName(), him.voice(), s, null);
            h.assertTrue(Dialogue.join(talk, friend) && Dialogue.of(friend) == talk && talk.player == p && talk.viewers.size() == 2, "The other comes in on it, and whoever began it still leads");
            h.assertTrue(!Dialogue.join(talk, friend) && !Dialogue.join(talk, p) && talk.viewers.size() == 2, "once");
            h.assertTrue(!Dialogue.choose(friend, 0) && OldPeter.leads(p, him) == p, "Only the leader asks");
            // Handed over, it is what the other holds that he is shown.
            friend.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.COMPASS));
            h.assertTrue(Dialogue.handOff(p, friend) && OldPeter.leads(p, him) == friend, "until they are handed it");
            h.assertTrue(Dialogue.choose(friend, Dialogue.replies(talk).indexOf(About.OUT.asks)) && talk.line().equals(About.OUT.which), "Then they do: " + talk.line());
            h.assertTrue(Dialogue.choose(friend, Dialogue.replies(talk).indexOf("Something else.")) && Dialogue.replies(talk).getFirst().equals("[Show him the Compass]"), "with what is in their own hand: " + Dialogue.replies(talk));
            h.assertTrue(Dialogue.quit(p) && !talk.over() && Dialogue.of(friend) == talk, "And whoever began it can go");
            Dialogue.quit(friend);
            h.assertTrue(talk.over() && !Dialogue.join(talk, p) && !Dialogue.join(null, p), "Nobody sits in on nothing");
        } finally { Dialogue.quit(p); Dialogue.quit(friend); him.discard(); EndBattleGameTests.clean(h); }
        h.succeed();
    }
}

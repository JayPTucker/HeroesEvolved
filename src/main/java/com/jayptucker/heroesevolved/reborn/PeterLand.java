package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.dungeon.Dungeons;
import com.jayptucker.heroesevolved.flare.FlareNews;
import com.jayptucker.heroesevolved.flare.FlareNews.Stage;
import com.jayptucker.heroesevolved.flare.FlareWatch;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;
import java.util.regex.Pattern;

/**
 * What Peter has found out about this world in forty-one years, for anyone who asks him in his shop or on his bench (Jay, December 25,
 * 2026: "he should be able to tell all of the players about all of this if you interact with him. You'd ask him about the land, what we
 * need to know, etc."): the land, how to live in it, what is in its ground and what that makes. {@link OldPeter} offers it; whoever else
 * uses him meanwhile sits in on it ({@link Dialogue#join}).
 * <p>
 * Each thing is one {@link Topic}: what they ask, when he can answer, and what he says. He only says what he could know: {@link Know} is
 * all of it that changes. He never names what is coming to the sun, nor the tall ones by their own name; before the readings are out he
 * has no idea why anybody would want a Sky Shield. Unlike his other questions these are never used up: people forget.
 * <p>
 * <b>A new ore, material, machine or armor of ours gets a topic here,</b> or joins one ({@link Topic#held}): {@code PeterLandGameTests}
 * asks him about every one a new world has.
 */
final class PeterLand {
    /** The four things he can be asked about, and what he says to each before they say which part of it. */
    enum About {
        OUT("What's out there?", "Grass, mostly, and a long way between doors. What about it?"),
        NEED("What do I need to know?", "The things I wish somebody had told me. Which?"),
        GROUND("What's in the ground?", "Iron and coal are where you'd expect. It's the odd ones you'll want me for. Which?"),
        MAKE("What can I make here?", "That depends what you're short of. What are you after?");

        final String asks, which;

        About(String asks, String which) { this.asks = asks; this.which = which; }
    }

    /**
     * Everything that changes what he says. {@code came}: they have told him about the night the tall ones came. {@code woke}: he has seen
     * a new power wake. {@code lit}: old powers are about in monsters. {@code ship}: the story is past the ship; {@code free}: nothing drags
     * at the compasses. {@code sun}: how things stand with the sun, as far as anybody in a town has heard.
     */
    record Know(boolean came, boolean woke, boolean lit, boolean ship, boolean free, Stage sun) {
        static Know of(MinecraftServer server) {
            boolean story = Reborn.on(server);
            return new Know(RebornData.get(server).flag(Reborn.TOLD_PETER) || Reborn.from(server, Beat.CALL), !story || Reborn.from(server, Beat.GIRDERS),
                    !story || Reborn.from(server, Beat.TRACKER), Reborn.from(server, Beat.FAR), Dungeons.pull(server).isEmpty(), FlareNews.stage(server));
        }
        /** The sun has been struck, and nobody has mended it. */
        boolean struck() { return sun != Stage.QUIET && sun != Stage.TURNED; }
        /** The readings are out: everybody knows what is coming. */
        boolean out() { return struck() && sun != Stage.SIGNS; }
    }

    /** One thing he can be asked: under what ({@code about}, null for what only comes up when he is shown it), when, what he says, and what in their hand is a way of asking. */
    record Topic(@Nullable About about, String asks, Predicate<Know> when, Function<Know, List<String>> says, ToIntFunction<String> held) {}

    private static final Predicate<Know> ALWAYS = k -> true;

    static final List<Topic> TOPICS = List.of(
            // ---------------------------------------------------------- what's out there
            new Topic(About.OUT, "Where's the next town?", ALWAYS, k -> List.of(
                    "About a mile off, and the one after that's another mile. They're all much the same, and every one of them will tell you theirs is different. Go by day.",
                    "The shops are on the main street. Ask anybody which is which, they love being asked. There's a board in the town hall with what they're short of. Fetch them that, and they'll remember you."), held()),
            new Topic(About.OUT, "Is there a way home?", ALWAYS, k -> List.of(
                    "I looked. You can build a door out of obsidian and light it, and there's a Nether behind it. It's this world's. There's an End as well, if you can find the way down to it, and that's this world's too.",
                    "Every door I ever opened here went to somewhere else that was also here. ...You get used to it. I've nearly got used to it."), held("obsidian")),
            new Topic(About.OUT, "What are the masts on the hills?", ALWAYS, k -> k.out() || k.sun == Stage.TURNED ? List.of(
                    "Maps. They told us they were drawing maps. They had their ears on the sun the whole time, and they knew, and they told us it was weather. ...I gave those men a discount.")
                    : List.of("The Bureau of Meridian Survey. They say they draw maps. I've sold them lamp oil for years, and nobody's ever shown me a map.",
                    "There's never anybody in the huts, if you wanted to put your head in. I didn't say that."), held()),
            new Topic(About.OUT, "Why do the compasses all lean one way?", ALWAYS, k -> !k.free ? List.of(
                    "I tell everyone who buys one: that isn't north. Every needle in the drawer leans the same way. Something out there's pulling them, and I'd think twice before I went to see what.")
                    : k.ship ? List.of("They've let go. I opened the drawer, and they were all pointing where they should. It was that ship, wasn't it? All those years I'd a drawer full of needles pointing at it.", "...And I sold one to Lily.")
                    : List.of("They don't, now. I opened the drawer the other morning, and they'd all let go. Whatever was pulling them, somebody's stopped it."), held("compass")),
            new Topic(About.OUT, "What comes down out of the sky?", ALWAYS, k -> List.of(
                    "Things from home, one or two a year. A record. A saddle. Once a clock that was still going. I used to run out with a lamp every time. I always thought it'd be her.",
                    "What came down with you was different. Great lumps of pale stone, out past the fields. I know that stone. It's the End. Take a diamond pick with you: there's something shining in the middle of it."), held("end_stone")),

            new Topic(About.OUT, "Will anybody buy what I dig up?", with("polarite_ore"), k -> List.of(
                    "Any town will, if it hasn't got it in its own ground. Ask at the garage. No two of them pay the same, so ask in the next one before you sell.",
                    "Don't look at me. I only sell. It's a flaw."), held()),

            // ---------------------------------------------------------- what they need to know
            new Topic(About.NEED, "Where do I start?", ALWAYS, k -> List.of(
                    "A bed, and a door to put it behind. Then food that keeps, then iron. I know how that sounds. I used to be able to fly, and the first thing I needed here was a bucket.",
                    "What I've got out changes every morning, and there's always something to eat, something to plant and a light. What I haven't got, somebody up the street has."), held()),
            new Topic(About.NEED, "How do I get through a night here?", ALWAYS, k -> k.came ? List.of(
                    "Get indoors and shut the door. Properly shut. The tall ones can only step to somewhere they can see, so don't leave them a gap. They'll stand there and look in. Let them.",
                    "Water stops them. A bucket, a stream, rain, it's all the same. They don't come into a town, and they're gone by morning. And if it all goes quiet out there, don't stand and listen to it.")
                    : List.of("A roof, a light and a door that shuts. It's the same things out there as at home, and they're no better company. If you're caught out, run for the street lamps. The police are up all night.",
                    "And leave a bowl of water on the step. Everybody here does. Ask them why, and they'll change the subject."), held("water_bucket")),
            new Topic(About.NEED, "Will I get a power back?", k -> k.woke, k -> List.of(
                    "Not the one you had. That's gone, same as mine. But something else gets in where it was. I've seen it: it wakes when somebody's about to die. If nothing frightens it out of you, it comes at sunrise, after a night here. Some take longer.",
                    "And if there's nothing in you at all, wait for the day the sun goes dark. Be out in it. It's how it started for us at home, too. ...I've stood out in every one of them. It's never once looked at me."), held()),
            new Topic(About.NEED, "When does the sun go dark?", ALWAYS, k -> List.of(
                    "In its own time, always at noon, same as at home. The moon gets thinner and thinner first. Hang up a calendar, paper round a clock with a drop of ink, and it'll count the days for you.",
                    "And don't stare at it. There are glasses for that."), held("eclipse_calendar", "eclipse_glasses")),
            new Topic(About.NEED, "What was that glowing thing out there?", k -> k.lit, k -> List.of(
                    "Lit up, was it? Red, or blue, or green? That's ours. That's what got torn out of us, and it's found something to live in. Put it down, and it drops a bit of it. Use that, and whatever's awake in you fills right to the top.",
                    "Don't hoard them, though. Too many of those between you, and the tall ones come any dry night."), held("fallen_light")),
            new Topic(About.NEED, "What's wrong with the sun?", Know::struck, k -> switch (k.sun) {
                case HIT -> List.of("Stay in. If you've got to go, go at night, or go wet. ...I've been through one end of the world already. You keep your head down, and you see who's left.");
                case WEEKS, WEEK, DAYS, LAST_DAY -> List.of("I wouldn't look at it. You know what's coming as well as I do.",
                        "When it does, get something over your head. A roof, a tree, water up to your neck. It's the open that'll do for you, and only by day. At night you can breathe.",
                        "And put a Sky Shield on your house before the day, not on it. What comes down on it stays off you.");
                default -> List.of("I don't know. I don't look at it, and nor should you. Lamps dip, the radio hisses at noon, and anything with a motor in it stops for a think. It all comes back.", "They say it's weather. I've seen weather.");
            }, held()),
            new Topic(About.NEED, "How's the sun?", k -> k.sun == Stage.TURNED, k -> List.of(
                    "It's only the sun. I stood out in it for an hour, the day after, and I burnt my nose. I've never been so pleased with a nose."), held()),

            // ---------------------------------------------------------- what's in the ground
            new Topic(About.GROUND, "Helixite", ALWAYS, k -> List.of(
                    "Teal, with a bit of a glow to it, right down in the deep stone. An iron pick's enough. I knew it at home: everything the Company ever built ran on it.",
                    "Nine shards make a block. Put a block out under the open sky the day the sun goes dark, nothing on top of it, and stay close. It drinks. That's what fills a Corona Cell, and a Corona Cell's what our sort of machine burns."),
                    held("helixite", "helix_coil", "corona_cell", "overcharged_coil")),
            new Topic(About.GROUND, "Lead", ALWAYS, k -> List.of(
                    "Grey, soft, heavier than it looks, and about as common as iron. Smelt it. It's for keeping things out: the glass, the suits, the plates in the good armor."), held("lead_", "_lead", "leaded_glass")),
            new Topic(About.GROUND, "Aerolite", ALWAYS, k -> List.of(
                    "Pale, and it falls up. Let go of a bit, and it hangs there and waits for you. It's in the hearts of those lumps of End that came down with you, and under the top of this world's own End. Take a diamond pick.",
                    "Stack the blocks, stand over them, and up you go. Crouch, and you come down again. I stood over one a whole afternoon. It's the nearest I've been to flying in forty-one years."), held("aerolite")),
            new Topic(About.GROUND, "Polarite", with("polarite_ore"), k -> {
                List<String> says = new ArrayList<>(List.of("Inside the mountains, about half way up. An iron pick will do. It's what a compass needle wants to be when it grows up. Make a magnet of it, and whatever's lying about comes to you."));
                if (k.struck()) says.add("And you've seen the lamps dip. Put a block of polarite near your machines, and they go on as if nothing had happened. It's the only thing I know that does that.");
                return says;
            }, held("polarite")),
            new Topic(About.GROUND, "Dayglass", with("dayglass_ore"), k -> {
                List<String> says = new ArrayList<>(List.of("Desert sand, right at the top. You don't mine it, you dig it, with an iron shovel. There's daylight in it. I mean it, actual daylight.",
                        "Put it in a lamp, and you can grow wheat in a cellar. Anything dead that walks up to it catches fire. And the tall ones won't come near it. If I'd a house out there, I'd have one at each corner."));
                if (k.sun == Stage.LAST_DAY || k.sun == Stage.HIT) says.add("There's more of it in the sand than there used to be. I try not to think about why.");
                return says;
            }, held("dayglass", "daylight_lamp")),
            new Topic(About.GROUND, "Nightglass", with("nightglass_ore"), k -> List.of(
                    "The bottom of the deepest caves, and you'll walk straight past it with a torch. It looks like any other stone. Put the torch out, and wait. It only shines in the dark.",
                    "Make a window of it, and you can see out and nobody can see in. I had one by the till for a week. People kept trying to pay the wall."), held("nightglass", "one_way_glass")),
            new Topic(About.GROUND, "Ballast", with("ballast_ore"), k -> List.of(
                    "That's from the other side, the Nether. You'll want a diamond pick, and a friend to help carry it. It's the heaviest thing I ever picked up, and I put it down again.",
                    "Set a block of it down, and it pulls things out of the air. Nobody standing by it gets knocked over, either. ...I'd have hated it, once."), held("ballast")),

            // ---------------------------------------------------------- what it makes
            new Topic(About.MAKE, "Something to wear", ALWAYS, k -> {
                List<String> says = new ArrayList<>();
                if (has("polarite_chestplate")) {
                    says.add("What's trying to kill you? Polarite, and half of what's shot at you goes round. That's straight off a crafting table. Dayglass goes on over diamond, for anything dead. So does nightglass, and then nothing that hunts in the dark can see you.");
                    says.add("The heavy work goes on over netherite. Ballast, and nothing knocks you down. Aerolite, and you hardly come down at all. I know which I'd have.");
                } else says.add("Aerolite. Take good netherite to a smithing table with a bar of it, and it weighs next to nothing. The boots, you can step off a roof in. I know what I'd have.");
                says.add("And there's the Eclipse armor, if you've the patience. Netherite, with helixite plates pressed over it, and then you stand out in it on the day the sun goes dark. After that, it takes the blow before you do.");
                if (has("polarite_core")) says.add("The chestplate takes a core. Any of these new stones will make one, and each does something different. Try them all. I would.");
                return says;
            }, worn(List.of("polarite", "dayglass", "nightglass", "ballast", "aerolite", "eclipse"),
                    "helix_plate", "polarite_core", "dayglass_core", "nightglass_core", "ballast_core", "inheritance_core")),
            new Topic(About.MAKE, "Something to fight with", with("ballast_hammer"), k -> List.of(
                    "Dayglass, in an arrow or in a bullet. It goes off like noon. Dead things hate it. The tall ones hate it more.",
                    "Or a hammer with ballast in the head. It takes out nine stones where you'd take one, and if you bring it down on the floor, everybody near you hears about it.",
                    "And any of these stones will go in a flask, if you've a Synthesis Station. Then you throw it. Noon, night, a great weight or a great pull. Stand well back from all four."),
                    held("dayglass_arrow", "dayglass_rounds", "ballast_hammer", "dayglass_flask", "nightglass_flask", "ballast_flask", "polarite_flask")),
            new Topic(About.MAKE, "Something to guard a house", ALWAYS, k -> {
                List<String> says = new ArrayList<>(List.of("There's a box that stands a wall of air round a house. Strangers stop at it. So do arrows, and worse. It takes aerolite and helixite, and more electricity than this whole street.",
                        "Start small. The coils make it bigger, one at a time. You and yours walk straight through, and whoever's inside can always leave. I asked about that first."));
                if (has("nightglass_panel")) says.add(k.came ? "An Alarm Beacon by the door goes off when the tall ones come close, which is just when you'd want to know. And hang a panel of nightglass over your chest, and it's a wall. Remember which wall. I'm still looking for one."
                        : "An Alarm Beacon by the door goes off when something worse than a zombie comes close. And hang a panel of nightglass over your chest, and it's a wall. Remember which wall. I'm still looking for one.");
                if (k.out()) says.add("And a Sky Shield, for the sun. It's a dome you can't see, and what comes down on it stays off you. Touch it with an empty hand, and it shows you how far it reaches. If your bed's outside the bubble, fit it a Range Upgrade.");
                return says;
            }, held("force_field_generator", "field_coil", "alarm_beacon", "nightglass_panel")),
            new Topic(About.MAKE, "Something that finds things", with("polarite_ore"), k -> List.of(
                    "That's a Fallfinder. It listens for what came down, and there's more of it lying about out there than I ever found with a lamp.",
                    "Range Upgrades make it hear further. Fit them by hand. After a few it's had enough, and it'll tell you so."), held("meteor_radar")),
            new Topic(About.MAKE, "Something to get about on", with("launch_pad"), k -> List.of(
                    "Polarite pushes as well as it pulls. Lay a pad of it, step on, and you're two fields away before you've finished saying so. Put another where you'll land. I didn't, the first time.",
                    "Or put a bar of ballast in a pair of Aerolite Boots. Light as anything, until you crouch in the air, and then you come down like a piano."), held("launch_pad", "counterweight_boots")),
            new Topic(About.MAKE, "Something for when I'm hurt", with("healing_syringe"), k -> List.of(
                    "There's a machine for that, a Synthesis Station. It'll fill you a syringe to mend you, or to get your breath back, or to take the heat off. I looked after people for a living, once. I'd carry one of each."), 
                    held("empty_syringe", "saline_syringe", "healing_syringe", "stamina_syringe", "cooling_syringe", "overcharge_syringe", "practice_syringe", "last_breath_syringe", "buffered_saline")),
            new Topic(About.MAKE, "What do the machines run on?", ALWAYS, k -> {
                List<String> says = new ArrayList<>(List.of("Two things. Ordinary power, from whatever makes it, and I leave that to the young. And a Corona Cell in the slot. That's helixite that's stood out in the dark of the sun. No cell, and it'll sit there and look at you."));
                if (has("healing_syringe")) says.add("Build a Centrifuge first. It gets two bars out of every lump, and you only had to dig the one.");
                return says;
            }, held("centrifuge", "synthesis_station", "suit_fabricator")),

            // ---------------------------------------------------------- only if he is shown it
            new Topic(null, "", with("polarite_ore"), k -> k.out() ? List.of("That's a Sky Shield. Get it on your roof, and get it running. Touch it with an empty hand, and you'll see how far it reaches. Range Upgrades push it out.")
                    : List.of("That's a Sky Shield. Touch it with an empty hand, and it shows you how far it reaches. Range Upgrades push it out. What it's meant to keep off, I couldn't tell you."), held("meteor_deflector")),
            new Topic(null, "", with("polarite_ore"), k -> List.of("A Range Upgrade. It goes on by hand, on a Fallfinder, a Sky Shield or a Dampener, and it makes them reach further. After a few they've had enough."), held("dampener_range_upgrade")),
            new Topic(null, "", with("polarite_ore"), k -> List.of("That's ash. That was somebody's, on the way down. I'm sorry. ...If it was nothing you'll miss, dig it in round the beans. They don't mind where it's from."), held("ash")));

    private PeterLand() {}

    /** What in somebody's hand is a way of asking: something of ours by its whole id (2) or a part of it (1; a piece of armor is {@link #worn}'s), or one of Minecraft's (2). */
    private static ToIntFunction<String> held(String... ids) {
        List<String> all = List.of(ids);
        return id -> all.contains(id.startsWith("minecraft:") ? id.substring(10) : id) ? 2 : !id.contains(":") && !PIECE.matcher(id).find() && all.stream().anyMatch(w -> w.length() > 3 && id.contains(w)) ? 1 : 0;
    }
    /** Any piece of these sets, or any of {@code ids}. */
    private static ToIntFunction<String> worn(List<String> sets, String... ids) {
        ToIntFunction<String> also = held(ids);
        return id -> PIECE.matcher(id).find() && sets.stream().anyMatch(s -> id.startsWith(s + "_")) ? 2 : also.applyAsInt(id);
    }
    /** (The Eclipse's four keep the ids they had before they were called what everybody calls them.) */
    private static final Pattern PIECE = Pattern.compile("_(helmet|chestplate|leggings|boots|helm|cuirass|greaves|sabatons)$");
    private static Predicate<Know> with(String id) { return k -> has(id); }
    /** Whether the game has {@code id} of ours. */
    private static boolean has(String id) { return BuiltInRegistries.ITEM.containsKey(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, id)); }

    // ------------------------------------------------------------------
    // Asking
    // ------------------------------------------------------------------

    /** What he can tell them about {@code what}, or null for something he has nothing to say about. */
    static @Nullable Topic about(ItemStack what, Know k) {
        if (what.isEmpty()) return null;
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(what.getItem());
        boolean ours = id.getNamespace().equals(HeroesEvolved.MOD_ID);
        if (!ours && !id.getNamespace().equals("minecraft")) return null;
        String name = ours ? id.getPath() : id.toString();
        // What names it outright, before what it is only made of: a Dayglass Arrow is something to fight with.
        for (int how = 2; how > 0; how--) for (Topic t : TOPICS) if (t.held.applyAsInt(name) == how && t.when.test(k)) return t;
        return null;
    }
    static List<Topic> open(About about, Know k) { return TOPICS.stream().filter(t -> t.about == about && t.when.test(k)).toList(); }

    /** They ask him about this place; {@code done} is what comes when they have heard enough. */
    static void ask(Dialogue.Script s, ServerPlayer p, StoryActorEntity him, Consumer<Dialogue.Script> done) { start(s, p, him, "I've had forty-one years to look at it. Where do you want me to start?", done); }

    private static void start(Dialogue.Script s, ServerPlayer p, StoryActorEntity him, String prompt, Consumer<Dialogue.Script> done) {
        Know k = Know.of(p.server);
        ServerPlayer asks = OldPeter.leads(p, him);
        List<Dialogue.Option> options = new ArrayList<>();
        for (About a : About.values()) options.add(Dialogue.option(a.asks, then -> which(then, p, him, a, a.which, done)));
        // (Whatever is in their hand as he is asked: whoever leads it may have changed by then.)
        ItemStack what = about(asks.getMainHandItem(), k) != null ? asks.getMainHandItem() : asks.getOffhandItem();
        Topic shown = about(what, k);
        if (shown != null) options.addFirst(Dialogue.option("[Show him the " + what.getHoverName().getString() + "]", then -> {
            shown.says.apply(k).forEach(then::say);
            start(then, p, him, "What else do you want to know?", done);
        }));
        options.add(Dialogue.option("That's all I wanted to know.", done));
        s.ask(prompt, null, options.toArray(Dialogue.Option[]::new));
    }

    private static void which(Dialogue.Script s, ServerPlayer p, StoryActorEntity him, About about, String prompt, Consumer<Dialogue.Script> done) {
        Know k = Know.of(p.server);
        List<Dialogue.Option> options = new ArrayList<>();
        for (Topic t : open(about, k)) options.add(Dialogue.option(t.asks, then -> {
            t.says.apply(k).forEach(then::say);
            which(then, p, him, about, "What else?", done);
        }));
        options.add(Dialogue.option("Something else.", then -> start(then, p, him, "What do you want to know?", done)));
        s.ask(prompt, null, options.toArray(Dialogue.Option[]::new));
    }
}

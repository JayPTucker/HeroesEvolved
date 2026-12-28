package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.builds.Builds;
import com.jayptucker.heroesevolved.dungeon.Dungeons;
import com.jayptucker.heroesevolved.flare.FlareNews;
import com.jayptucker.heroesevolved.flare.FlareNews.Stage;
import com.jayptucker.heroesevolved.flare.FlareWatch;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.worldwalking.WalkerData;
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
 * <b>Whatever is new in this world and he would know about gets a topic here,</b> or joins one ({@link Topic#held}), in the change that adds it (Jay,
 * December 25, 2026: "Be sure peters dialogue is updated with any new stuff we add that he would logically know about."). {@code PeterLandGameTests}
 * shows him every item of ours, and fails for one he has nothing to say about.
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
     * at the compasses. {@code wall}: they have come up against a wall of force and not torn it. {@code houses}: something they built has
     * come down after them. {@code door}: somebody has learned what Hiro's hilt opens ({@link HiltLesson}). {@code home}: Claire is home, and they have told him how. {@code page}: he has read them what the masts are for.
     * {@code back}: the shield has pushed it back out of half of the sky.
     * {@code sun}: how things stand with the sun, as far as anybody in a town has heard.
     */
    record Know(boolean came, boolean woke, boolean lit, boolean ship, boolean free, boolean wall, boolean houses, boolean door, boolean home, boolean page, boolean back, Stage sun) {
        static Know of(MinecraftServer server) {
            boolean story = Reborn.on(server);
            return new Know(RebornData.get(server).flag(Reborn.TOLD_PETER) || Reborn.from(server, Beat.CALL), !story || Reborn.from(server, Beat.GIRDERS),
                    !story || Reborn.from(server, Beat.TRACKER), Reborn.from(server, Beat.FAR), Dungeons.pull(server).isEmpty(),
                    QuestWalls.puzzling(server), Builds.get(server).all().stream().anyMatch(Builds.Build::fell),
                    WalkerData.get(server).all().values().stream().anyMatch(w -> w.door), Reborn.from(server, Beat.HOME), Reborn.from(server, Beat.MASTS), Reborn.from(server, Beat.WORN), FlareNews.stage(server));
        }
        /** The sun has been struck, and nobody has mended it. */
        boolean struck() { return sun != Stage.QUIET && sun != Stage.TURNED; }
        /** The readings are out: everybody knows what is coming. */
        boolean out() { return struck() && sun != Stage.SIGNS; }
    }

    /** One thing he can be asked: under what ({@code about}, null for what only comes up when he is shown it), when, what he says, and what in their hand is a way of asking. */
    record Topic(@Nullable About about, String asks, Predicate<Know> when, Function<Know, List<String>> says, ToIntFunction<String> held) {}

    private static final Predicate<Know> ALWAYS = k -> true;
    /** The two suits lead goes into, and what they are made of. */
    private static final String[] SUITS = {"radiation_hood", "radiation_coat", "radiation_trousers", "radiation_boots", "velocity_cowl", "velocity_suit", "velocity_leggings", "velocity_boots",
            "respirator_filter", "aramid_fiber", "unfired_ceramic_plate", "ceramic_plate"};

    static final List<Topic> TOPICS = List.of(
            // ---------------------------------------------------------- what's out there
            new Topic(About.OUT, "Where's the next town?", ALWAYS, k -> List.of(
                    "About a mile off, and the one after that's another mile. One's got a library, one's got a windmill, and I know one with a railway station and no trains. Go by day.",
                    "The shops are on the main street. Ask anybody which is which, they love being asked. There's a board in the town hall with what they're short of. Fetch them that, and they'll remember you."), held()),
            new Topic(About.OUT, "Is there a way home?", ALWAYS, k -> List.of(
                    "I looked. You can build a door out of obsidian and light it, and there's a Nether behind it. It's this world's. There's an End as well, if you can find the way down to it, and that's this world's too.",
                    "Every door I ever opened here went to somewhere else that was also here. ...You get used to it. I've nearly got used to it."), held("obsidian")),
            new Topic(About.OUT, "What are the masts on the hills?", ALWAYS, k -> k.page && k.sun != Stage.TURNED ? List.of(
                    "Ears. And now it turns out they're lungs as well, if you turn them round. It wants electricity at the bottom, and then the lot of you standing there doing whatever it is you do.",
                    "The Bureau's men will come up the hill about it. They always ask to see your papers first. That gives you a minute.") : k.out() || k.sun == Stage.TURNED ? List.of(
                    "Maps. They told us they were drawing maps. They had their ears on the sun the whole time, and they knew, and they told us it was weather. ...I gave those men a discount.")
                    : List.of("The Bureau of Meridian Survey. They say they draw maps. I've sold them lamp oil for years, and nobody's ever shown me a map.",
                    "There's never anybody in the huts, if you wanted to put your head in. I didn't say that."), held()),
            new Topic(About.OUT, "Why do the compasses all lean one way?", ALWAYS, k -> !k.free ? List.of(
                    "I tell everyone who buys one: that isn't north. Every needle in the drawer leans the same way. Something out there's pulling them, and I'd think twice before I went to see what.")
                    : k.ship ? List.of("They've let go. I opened the drawer, and they were all pointing where they should. It was that ship, wasn't it? All those years I'd a drawer full of needles pointing at it.", "...And I sold one to Lily.")
                    : List.of("They don't, now. I opened the drawer the other morning, and they'd all let go. Whatever was pulling them, somebody's stopped it."), held("compass")),
            new Topic(About.OUT, "What comes down out of the sky?", ALWAYS, k -> {
                List<String> says = new ArrayList<>(List.of("Things from home, one or two a year. A record. A saddle. Once a clock that was still going. I used to run out with a lamp every time. I always thought it'd be her.",
                        "What came down with you was different. Great lumps of pale stone, out past the fields. I know that stone. It's the End. Take a diamond pick with you: there's something shining in the middle of it."));
                if (k.home) says.set(0, "Things from home, one or two a year. A record. A saddle. Once a clock that was still going. I ran out with a lamp every time. And the one time I stayed in and wound string, it was her.");
                if (k.houses) says.add("And now it's houses. Forty-one years of saddles, and then somebody's whole front room goes over. If one of them's yours, go through the cupboards. Not everything burns.");
                return says;
            }, held("end_stone")),
            new Topic(About.OUT, "There's a wall out there we can't get through.", k -> k.wall, k -> List.of(
                    "Thin as breath, and it hums? That's a wall of force. You can build one yourself, for a house. Somebody's put that one there on purpose, and nothing you throw at it will mark it. I don't care how hard you throw.",
                    "It's light, holding on to light. So I'd want light to pull it apart. Green and gold, the two of them stood together, and meaning it. Haven't you got one of each?"), held()),

            new Topic(About.OUT, "What was that tear they came out of?", k -> k.home, k -> List.of(
                    "A slit in the air, and the tall ones walking out of it, one after another? That's their door. I've sold doors for forty years, so take it from me: as long as it's open, you haven't seen the last of them.",
                    "Shut it first, and see to whoever's left in the room after. Hit it with whatever's awake in you. A blade'll do it in the end, but you'll be there all night."), held()),
            new Topic(About.OUT, "Will anybody buy what I dig up?", ALWAYS, k -> List.of(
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
                    "There's a bite out of it, and then there's a sliver. Then it's a ring with one bright bead on it, like something you'd propose with, and then it's night, with a sunset all the way round you. Don't stare at it. There are glasses for that.",
                    "Now and then the moon's too small to cover it, and you get a ring of fire instead. Nothing goes quiet under that one. You'll feel ten feet tall for as long as it's up. If the calendar's drawn the day burning, that's what it means. Keep the glasses on the whole way through, for that one.",
                    "And don't miss it. Whatever you want to fill in the dark, you've that one noon to do it, and it's a long wait for the next."), held("eclipse_calendar", "eclipse_glasses")),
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
            new Topic(About.NEED, "How do I go out in that sun?", Know::out, k -> List.of(
                    "In the yellow suit. Lead and rubber, all four pieces, and nothing gets in. You'll look like a pot of mustard. Look like one.",
                    "Or have a Suit Fabricator stitch lead into what you've got on, all four pieces. It does the same, and nobody laughs.",
                    "And there's a syringe that takes the heat off for a few minutes. Watch the clock, if it's that."), held(SUITS)),
            new Topic(About.NEED, "How's the sun?", k -> k.sun == Stage.TURNED, k -> List.of(
                    "It's only the sun. I stood out in it for an hour, the day after, and I burnt my nose. I've never been so pleased with a nose."), held()),
            new Topic(About.NEED, "Why doesn't it get dark any more?", k -> k.sun == Stage.LAST_DAY, k -> k.back ? List.of(
                    "It does, a bit. Claire's been out counting stars. But it's still wider than we are, and what goes past us stands round the edge of everything till morning.",
                    "It's stopped where it is. Don't ask me for how long. Hat on till sundown, and don't sit in a wooden shed at noon.") : List.of(
                    "It's wider than we are now. What goes past us stands round the edge of everything till morning. I can read my own prices at midnight, and they're terrible.",
                    "It moves, and then it hangs there. Don't ask me what it's waiting for. Hat on till sundown, and don't sit in a wooden shed at noon."), held()),

            // ---------------------------------------------------------- what's in the ground
            // (Before helixite, which it also is.)
            new Topic(null, "", ALWAYS, k -> List.of(
                    "That's what a block of helixite drinks when there's a ring of fire up there instead of the dark. Mind, it's warm. You can break it down into two of the ordinary sort, if that's all you're after.",
                    "Or make a core of it, for the Eclipse armor. By itself, that armor shuts off everybody round you, friends as well. With this in it, it doesn't shut off anybody. It lends them a bit of yours. ...I'd have liked that, back when."), held("ringfire_helixite", "ringfire_core")),
            new Topic(About.GROUND, "Helixite", ALWAYS, k -> List.of(
                    "Teal, with a bit of a glow to it, right down in the deep stone. An iron pick's enough. I knew it at home: everything the Company ever built ran on it.",
                    "Nine shards make a block. Put a block out under the open sky the day the sun goes dark, nothing on top of it, and stay close. It drinks. That's what fills a Corona Cell, and a Corona Cell's what our sort of machine burns."),
                    held("helixite", "helix_coil", "corona_cell", "overcharged_coil")),
            new Topic(About.GROUND, "Lead", ALWAYS, k -> List.of(
                    "Grey, soft, heavier than it looks, and about as common as iron. Smelt it. It's for keeping things out: the glass, the suits, the plates in the good armor."), held("lead_", "_lead", "leaded_glass")),
            new Topic(About.GROUND, "Aerolite", ALWAYS, k -> List.of(
                    "Pale, and it falls up. Let go of a bit, and it hangs there and waits for you. It's in the hearts of those lumps of End that came down with you, and under the top of this world's own End. Take a diamond pick.",
                    "Stack the blocks, stand over them, and up you go. Crouch, and you come down again. I stood over one a whole afternoon. It's the nearest I've been to flying in forty-one years."), held("aerolite")),
            new Topic(About.GROUND, "Polarite", ALWAYS, k -> {
                List<String> says = new ArrayList<>(List.of("Inside the mountains, about half way up. An iron pick will do. It's what a compass needle wants to be when it grows up. Make a magnet of it, and whatever's lying about comes to you."));
                if (k.struck()) says.add("And you've seen the lamps dip. Put a block of polarite near your machines, and they go on as if nothing had happened. It's the only thing I know that does that.");
                return says;
            }, held("polarite")),
            new Topic(About.GROUND, "Dayglass", ALWAYS, k -> {
                List<String> says = new ArrayList<>(List.of("Desert sand, right at the top. You don't mine it, you dig it, with an iron shovel. There's daylight in it. I mean it, actual daylight.",
                        "Put it in a lamp, and you can grow wheat in a cellar. Anything dead that walks up to it catches fire. And the tall ones won't come near it. If I'd a house out there, I'd have one at each corner."));
                if (k.sun == Stage.LAST_DAY || k.sun == Stage.HIT) says.add("There's more of it in the sand than there used to be. I try not to think about why.");
                return says;
            }, held("dayglass", "daylight_lamp")),
            new Topic(About.GROUND, "Nightglass", ALWAYS, k -> List.of(
                    "The bottom of the deepest caves, and you'll walk straight past it with a torch. It looks like any other stone. Put the torch out, and wait. It only shines in the dark.",
                    "Make a window of it, and you can see out and nobody can see in. I had one by the till for a week. People kept trying to pay the wall."), held("nightglass", "one_way_glass")),
            new Topic(About.GROUND, "Ballast", ALWAYS, k -> List.of(
                    "That's from the other side, the Nether. You'll want a diamond pick, and a friend to help carry it. It's the heaviest thing I ever picked up, and I put it down again.",
                    "Set a block of it down, and it pulls things out of the air. Nobody standing by it gets knocked over, either. ...I'd have hated it, once."), held("ballast")),

            // ---------------------------------------------------------- what it makes
            new Topic(About.MAKE, "Something to wear", ALWAYS, k -> List.of(
                    "Get yourself a Suit Fabricator. It makes the lot, out of whatever you've dug up, and it'll mend a piece for one bar of what it's made of. Have it stitch lead into your own things, too. " + (k.out() ? "That keeps the sun out." : "That keeps out the heat you can't see."),
                    "So what's trying to kill you? Polarite, and half of what's shot at you goes round. Dayglass, for anything dead. Nightglass, and nothing that hunts in the dark can see you. Ballast, and nothing knocks you down. Aerolite, and you hardly come down at all. I know which I'd have.",
                    "And there's the Eclipse armor, if you've the patience. Netherite, with helixite plates pressed over it, and there's nothing harder. Then you stand out in it on the day the sun goes dark. After that, it takes the blow before you do.",
                    "Wear all four pieces, filled, and you can bring the dark down round you. Nobody's power works in it but yours. That's your friends' as well, so tell them first, or stand well away from them. I can think of a man I'd have liked to stand next to, in that.",
                    "The chestplate takes a core. Any of these new stones will make one, and each does something different. Try them all. I would."),
                    worn(List.of("polarite", "dayglass", "nightglass", "ballast", "aerolite", "eclipse"),
                    "suit_fabricator", "helix_plate", "polarite_core", "dayglass_core", "nightglass_core", "ballast_core", "inheritance_core")),
            new Topic(About.MAKE, "Something to fight with", ALWAYS, k -> List.of(
                    "Dayglass, in an arrow or in a bullet. It goes off like noon. Dead things hate it. The tall ones hate it more.",
                    "Or a hammer with ballast in the head. It takes out nine stones where you'd take one, and if you bring it down on the floor, everybody near you hears about it.",
                    "And any of these stones will go in a flask, if you've a Synthesis Station. Then you throw it. Noon, night, a great weight or a great pull. Stand well back from all four."),
                    held("dayglass_arrow", "dayglass_rounds", "ballast_hammer", "dayglass_flask", "nightglass_flask", "ballast_flask", "polarite_flask")),
            new Topic(About.MAKE, "Something to guard a house", ALWAYS, k -> {
                List<String> says = new ArrayList<>(List.of("There's a box that stands a wall of air round a house. Strangers stop at it. So do arrows, and worse. It takes aerolite and helixite, and more electricity than this whole street.",
                        "Start small. The coils make it bigger, one at a time. You and yours walk straight through, and whoever's inside can always leave. I asked about that first."));
                says.add(k.came ? "An Alarm Beacon by the door goes off when the tall ones come close, which is just when you'd want to know. And hang a panel of nightglass over your chest, and it's a wall. Remember which wall. I'm still looking for one."
                        : "An Alarm Beacon by the door goes off when something worse than a zombie comes close. And hang a panel of nightglass over your chest, and it's a wall. Remember which wall. I'm still looking for one.");
                if (k.out()) says.add("And a Sky Shield, for the sun. It's a dome you can't see, and what comes down on it stays off you. Touch it with an empty hand, and there's a button that shows you how far it reaches. If your bed's outside the bubble, fit it a Range Upgrade.");
                return says;
            }, held("force_field_generator", "field_coil", "alarm_beacon", "nightglass_panel")),
            new Topic(About.MAKE, "Something that finds things", ALWAYS, k -> List.of(
                    "That's a Fallfinder. It listens for what came down, and there's more of it lying about out there than I ever found with a lamp.",
                    "Range Upgrades make it hear further. Fit them by hand. After a few it's had enough, and it'll tell you so."), held("meteor_radar")),
            new Topic(About.MAKE, "Something to get about on", ALWAYS, k -> List.of(
                    "Polarite pushes as well as it pulls. Lay a pad of it and step on, and off you go, the way it points. Lay four in a row, and you're over the barn. It doesn't hurt when you come down. I checked. Twice.",
                    "Or put a bar of ballast in a pair of Aerolite Boots. Light as anything, until you crouch in the air, and then you come down like a piano."), held("launch_pad", "counterweight_boots")),
            new Topic(About.MAKE, "Something for when I'm hurt", ALWAYS, k -> List.of(
                    "There's a machine for that, a Synthesis Station. It'll fill you a syringe to mend you, or to get your breath back, or to take the heat off. I looked after people for a living, once. I'd carry one of each.",
                    "There's stronger. One gets a power that's awake up to full roar, all at once. One makes it learn quicker. And one gets you up again when you ought to be dead. That's the one I'd have given a lot for.",
                    "Or build a Cryochamber, and get in. You go in hurt, and you come out cold, and cold's all that's wrong with you."),
                    held("cryochamber", "empty_syringe", "saline_syringe", "healing_syringe", "stamina_syringe", "cooling_syringe", "overcharge_syringe", "practice_syringe", "last_breath_syringe", "buffered_saline")),
            new Topic(About.MAKE, "What do the machines run on?", ALWAYS, k -> List.of(
                    "Two things. Ordinary power, from whatever makes it, and I leave that to the young. And a Corona Cell in the slot. That's helixite that's stood out in the dark of the sun. No cell, and it'll sit there and look at you. All but the Suit Fabricator. That does most of its work on the power alone.",
                    "Build a Centrifuge first. It gets two bars out of every lump, and you only had to dig the one. Put in something enchanted and a book, and the enchantment goes in the book, and you keep the thing. It'll even go through ash and sand for you. You'd be surprised what's in ash.",
                    "Then a Synthesis Station. That's for flasks and syringes. But leave a shard in it, with a bottle of saline, and go and have your dinner, and there's two."),
                    held("centrifuge", "synthesis_station")),

            // ---------------------------------------------------------- only if he is shown it
            new Topic(null, "", ALWAYS, k -> k.out() ? List.of("That's a Sky Shield. Get it on your roof, and get it running. Touch it with an empty hand, and there's a button that shows you how far it reaches. Range Upgrades push it out.")
                    : List.of("That's a Sky Shield. It catches lightning, and runs off what it's caught. Touch it with an empty hand, and there's a button that shows you how far it reaches. Range Upgrades push it out. What else it's meant to keep off, I couldn't tell you."), held("meteor_deflector")),
            new Topic(null, "", ALWAYS, k -> List.of("A Range Upgrade. It goes on by hand, on a Fallfinder, a Sky Shield or a Dampener, and it makes them reach further. After a few they've had enough."), held("dampener_range_upgrade")),
            new Topic(null, "", ALWAYS, k -> List.of("That's ash. That was somebody's, on the way down. I'm sorry. ...If it was nothing you'll miss, dig it in round the beans. They don't mind where it's from."), held("ash")),
            new Topic(null, "", ALWAYS, k -> List.of("That's for the kind of heat you can't see. One of us gives it off, on a bad day. All four pieces, or don't bother. The yellow one's lead and rubber. The other's a runner's, with lead in it as well, and you can dye that."), held(SUITS)),
            new Topic(null, "", ALWAYS, k -> {
                List<String> says = new ArrayList<>(List.of("An Ability Dampener. It switches our sort off, as far as it reaches. Everybody's. Yours as well. It wants a Corona Cell, and more electricity than you've got."));
                if (k.lit) says.add("But if one of those lit-up things walks into it, it's only a zombie again. Think about that.");
                return says;
            }, held("ability_dampener")),
            new Topic(null, "", ALWAYS, k -> List.of("That's Company, that. There's no Company here. It's the best thing about the place.", "Put it away before somebody asks me what it is."), held("stun_gun")),
            new Topic(null, "", ALWAYS, k -> List.of("Cuffs. They shut a power off as well as a pair of hands. I'd sooner you didn't wave them about. If somebody gets a pair on you, keep pulling. They give, in the end. If it's a friend in them, crouch down and undo them with your hands empty."), held("dampener_cuffs")),
            new Topic(null, "", ALWAYS, k -> List.of("Those look like Noah's. ...Go on, put them on. No. Take them off.", "He'd have hated it here. He'd have been running it in a week."), held("horn_rimmed_glasses")),
            new Topic(null, "", ALWAYS, k -> List.of("Use a power hard, and it leaves something behind. That hears it. What sort, how far off, how long ago. Never whose. It wants a Corona Cell in your pocket."), held("trace_scanner")),
            new Topic(null, "", ALWAYS, k -> List.of("Throw that, and everything with a wire in it goes dead. Theirs and yours. Keep it away from my till."), held("emp_grenade")),
            new Topic(null, "", ALWAYS, k -> List.of("I know whose that was. He could say more with that round his neck than most people can with their mouths open.", "While you've got it on, nobody near you has a power. That's you as well. And nobody can look inside your head."), held("haitian_necklace")),
            new Topic(null, "", ALWAYS, k -> List.of("That's Hiro's. ...He'd tell you it isn't the sword that makes the hero. And then he'd have cried for a week if you'd scratched it."), held("hiro_sword")),
            new Topic(null, "", ALWAYS, k -> k.door ? List.of("That's my front door you've got there. Hold it out, think of here, and turn it. ...I've had to move the umbrella stand.",
                    "It takes it out of you while it stands, so everybody through, and then turn it back. You're letting the heat out. And if you lose it, ask me. It always comes down in the yard.")
                    : List.of("That's Hiro's. What's left of it. ...He'd tell you it isn't the sword that makes the hero. Keep hold of it anyway.",
                    "Through your belt, at the back. And if it isn't you the pieces went into, and something's about to hit you, turn it. That blade knows how to come apart. For a moment, so will you."), held("hiro_sword_shards")),
            new Topic(null, "", ALWAYS, k -> List.of("So that's what was pulling at my drawer. It's a good glass. Hang it off your belt, and you've both hands free.",
                    "It doesn't care for north, that one. It wants your friends. Ask it properly and it'll take you to them. Hold on tight. It won't wait for you to walk."), held("ships_compass")),
            new Topic(null, "", ALWAYS, k -> List.of("Heavy, isn't it? He saw by that for years, one slice at a time. They're not made for looking. They're made so somebody a long way off can see you, and come home.",
                    "In the right hands it'll keep a second day's sun for when the first one's gone. In mine it's the best lamp in town. ...No, you have it. It was somebody's way of asking for help, that light. He'd just forgotten.",
                    "There's a strap for it. And if something comes at you in the dark, hold it up over your head. Nothing likes being looked at by a lighthouse."), held("lighthouse_lens")),
            new Topic(null, "", ALWAYS, k -> List.of("That's Hugh's lamp. ...It's still lit. You'd think somebody would have had to put some oil in it by now.",
                    "Red means stop. That's all it ever meant. Only that one means it. Give it a rap, and see how fast anybody gets to you.",
                    "If you're the running sort, it holds your place for you. Stop a moment, have a look round, and off you go again as fast as you came. Three seconds. Don't stop for a chat."), held("red_signal_lamp")),
            new Topic(null, "", ALWAYS, k -> List.of("I know whose wrist that came off. ...Wind it back, and you're where you were a moment ago. It'll do that for you once, and not again till it's too late to matter.", "Take it off my counter. Please."), held("sylars_watch")),
            new Topic(null, "", ALWAYS, k -> List.of("I read that till the back came off. He'd got more of it right than he ever got to find out. Keep it dry."), held("activating_evolution")),
            new Topic(null, "", ALWAYS, k -> List.of("I know what that is. People got hurt over it, and I knew some of them. It won't do anything here. It was made to wake what we had at home, and there's none of that left to wake. ...Good."), held("formula_vial", "formula_syringe", "regenerative_blood_sample", "isolated_catalyst", "unstable_compound")),
            new Topic(null, "", ALWAYS, k -> List.of("Put that down. Gently. It's a sickness, and it eats our sort's powers till there's nothing left to eat. The cure looks a lot like it. I'd want that one in my other hand before I opened this one."), held("shanti_strain")),
            new Topic(null, "", ALWAYS, k -> List.of("That's the cure. Drink it, or give it to whoever's coughing. Don't wait till they feel better. They won't."), held("shanti_cure")));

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

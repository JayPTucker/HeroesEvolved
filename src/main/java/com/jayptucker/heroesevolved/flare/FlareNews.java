package com.jayptucker.heroesevolved.flare;

import net.minecraft.server.MinecraftServer;
import net.minecraft.util.RandomSource;

import java.time.Duration;

/**
 * What the new world's people say about the sky, at each stage, on the radio ({@code radio/BandChatter}), in the street
 * ({@code town/TownTalk}) and when the lamps falter ({@link PowerDip}). The one place for it, because of the one rule: until
 * the readings are found nobody may say a flare is coming ({@link FlareWatch#revealed}); they only have the lights, the hiss,
 * the lamps and a mark on the sun, and somebody in a grey coat has told them it is weather. And until the sun is struck
 * ({@link FlareWatch#struck}) there is nothing the matter with it, and nobody has a word to say about it. Nobody here has heard of Sylar,
 * an explosion or the old world, ever.
 */
public final class FlareNews {
    /** How things stand: a whole sun; struck, and before anyone knows what that means; more than a week to go; the last week; the last three days; the last day; it has hit; it was turned. */
    public enum Stage { QUIET, SIGNS, WEEKS, WEEK, DAYS, LAST_DAY, HIT, TURNED }

    private FlareNews() {}

    public static Stage stage(MinecraftServer server) {
        if (FlareWatch.turned(server)) return Stage.TURNED;
        long left = FlareWatch.remaining(server);
        // (Known and not counted yet, in the story: they know it is coming, and nobody can say when.)
        if (left < 0) return FlareWatch.revealed(server) ? Stage.WEEKS : FlareWatch.struck(server) ? Stage.SIGNS : Stage.QUIET;
        return left == 0 ? Stage.HIT : left <= FlareGeometry.LAST_DAY ? Stage.LAST_DAY : left <= Duration.ofDays(3).toMillis() ? Stage.DAYS : left <= Duration.ofDays(7).toMillis() ? Stage.WEEK : Stage.WEEKS;
    }

    /** How likely the radio is to talk of it, against everything else it has to say: more at every stage. */
    public static int weight(MinecraftServer server) { return 3 + 2 * Math.max(0, stage(server).ordinal() - 1); }

    private static final String[][] RADIO = {
            // The sky tore, a while back, and shut again. (Never a word about the sun here.)
            {"They've put a fence round the hole where that purple light came down. Said it was a meteor. Then they asked who'd seen anybody walk away from it.",
                    "Fine and dry over {town}, and it means to stay fine. Get your washing out.", "This is {town}. No purple lights again last night, for anybody still sitting up for them.",
                    "If you've picked up a bit of rock that falls up, the survey people want it. They pay, too. I asked.", "{town} here. Whoever's lost a goat, we've got a goat."},
            // Signs: it is weather. Nobody says otherwise.
            {"Did you see it? That light, right over {town} and into the sun! And now they tell us it was weather. Weather!", "That bang took every pane out of my greenhouse. Thunder, the man said. There wasn't a cloud!",
                    "Lights over {town} again last night, green ones. The weather office says it's harmless.", "If your radio hisses at noon, it isn't your radio. They tell us it's weather.",
                    "Lamps went blue all down our street, then came right again. Keep a candle by the door. Nothing to worry about, they say.",
                    "Does anyone else see a mark on the sun, or do I want my eyes looked at? Don't stare at it, whatever you do.",
                    "They've put a fence round the hole where that purple light came down. Said it was a meteor. Then they asked who'd seen anybody walk away from it.",
                    "The mill stopped dead this morning. Five seconds, then off it went again. Nobody'd touched it. Harmless, I'm sure."},
            // More than a week.
            {"It's true about the sun. Somebody got into a government place and read their own papers. There's a flare coming.",
                    "They knew. The survey people knew from the day it was hit, and they told us it was the weather.", "Anyone who can dig a cellar in {town}, come and see the mayor.",
                    "This is {town}. If you're reading the sky, read it to us too. We'd sooner know.", "My radio's nothing but hiss at noon now. That'll be it, won't it? The sun."},
            // The last week. (In the story Guynorman is out looking for his daughter by now, or has bolted his door: nobody says that he is in, or that he has a plan.)
            {"This is {town}. Under a week, going by those papers. If you've a cellar and room in it, say so on this band.", "You can see it now, round the sun. Like surf. I wish I hadn't looked.",
                    "Fill your baths. Fill your buckets. Fill the boots you don't wear.", "The road out of {town} was carts end to end this morning. Where do they think they're going? It's the same sun.",
                    "If anybody runs into that fellow from the observatory, ask him what's to be done about it. He says it very fast, so take a pencil."},
            // The last three days.
            {"{town} here. The grocer's locked up and gone, and there's people carrying shelves out of the door.", "Please. If anybody has room underground, two children, one's small.",
                    "They say there's days. It fills half the sky, how can there be days?", "Whoever took the pump handle off the green, bring it back. We all still have to drink.",
                    "I don't sleep. Nobody does, it's as light as noon at midnight."},
            // The last day.
            {"Get under something. This is {town}. Get under something and stay there.", "The grass has gone. It just went, while I was looking.", "It's today. That's all. It's today.",
                    "If you can hear this and you're outdoors, go in. Now. Go in.", "This is {town}. We've shut the hall doors. If you're coming, come now, and knock hard."},
            // It has hit.
            {"...is {town}. Some of us are here. We're in the cellar. Don't come by day...", "...the pond's boiling. I'm not being funny. It's boiling...", "...anybody? Anybody at all? Just press the button if...",
                    "...it goes quiet after dark. That's when to move. After dark..."},
            // Turned.
            {"This is {town}. Look up! Go outside and look up! It's just the sun!", "No hiss. Listen to that. Lovely, isn't it? Nothing at all.", "Drinks at the hall. Bring back whatever you borrowed from the shops and we'll say no more about it.",
                    "They say it bent. Hit something up there and bent, like water round a stone. Who does that? Who do we thank?"}};

    private static final String[][] STREET = {
            {"Those purple lights? Not a one since. I'd got quite used to them.", "Lovely sky. You wouldn't think it had ever had a hole in it.",
                    "There's men in grey coats out where the lights came down. Survey, they say. Of what?", "I've a chair out every evening, in case the sky does it again."},
            {"I was looking right at it. A light came over the roofs and went into the sun. Into it! And they tell me it was a cloud.", "That bang? I was under the table before I knew I'd moved. So was the dog.",
                    "The lights at night? Green, and sometimes violet. My mother's in a deckchair every evening. The survey man says it's weather.",
                    "All the lamps on this street went blue last night, every one, and then came back. Nobody will say why.", "There's a mark on the sun. A cut, like. Look through your fingers. No, don't.",
                    "My radio hisses at noon. Every noon, on the dot. I've thumped it."},
            {"The sun's going to flare. It was on the radio: somebody got hold of the government's own readings.", "They knew from the very first day! All those men in grey coats, telling us it was weather.",
                    "I thought the lights in the sky were pretty. Now I draw the curtains.", "We're putting blankets and water in the hall's cellar. If you know more than we do, say so.",
                    "Those purple lights, the hole in the sky, and now the sun. What did we ever do?", "My radio hisses at noon, every noon. I used to thump it. Poor thing was only telling me."},
            {"You can see it. Hold your hand over the sun and look at the edges.", "Half of our road's packed up and gone. I'd go too, if there was a where.", "I've been in the cellar twice this week just to see if I could stand it.",
                    "If anybody can think of something, it's the man from the observatory. I've known him years. He once turned a cartwheel in church."},
            {"Take what you want from the shops, everyone else has.", "I'm out of things to say to the children.", "Days. That's what's left. I painted my fence this morning. I don't know why."},
            {"Get indoors! What are you doing out here?", "It's today. Get under a roof!"},
            {"Don't go out by day. Not for anything.", "It's cooler after dark. That's when we fetch things."},
            {"It's only the sun! Look at it! It's only the sun!", "They bent it. Somebody bent it. I'd like to shake a hand, if I knew whose.", "I've put the shelves back in the shop. Most of them. Don't tell the grocer.",
                    "I looked straight at it this morning for a second, to be sure. No mark. Not a scratch."}};

    /** On its last day, standing still ({@link FlareWatch#stands}): on the radio, and in the street. */
    private static final String[] STILL_RADIO = {"This is {town}. It's stopped. I've had the binoculars on it since breakfast, through a colander, and it hasn't moved an inch.",
            "Whatever's holding that up there, {town} would like to say thank you, and please don't sneeze.", "Do your washing after dark. Do everything after dark. It's cooler, and you can still see to do it.",
            "The council in {town} says to carry on as usual. The council's been in the cellar since Tuesday.", "If your grass has gone, it's gone everywhere, so stop looking at your neighbours like that."},
            STILL_STREET = {"It just hangs there. Like something's got hold of it.", "I've stopped looking up. I look at people's shoes now.", "It moved the other night. I felt it move. Then it stopped again, as if somebody'd caught it.",
                    "Stay on this side of the street, there's shade. We've all moved over to this side."};

    private static final String[][] LAMPS = {{"There they go again.", "Every lamp in the street!", "It's the weather. So they say.", "That's three times this week.", "Not the lamps again..."},
            {"That's the sun doing that.", "It's getting worse.", "They go blue every time now.", "Don't. Not tonight."}};

    public static String lamps(MinecraftServer server, RandomSource random) { return pick(LAMPS[FlareWatch.revealed(server) ? 1 : 0], random); }

    /** A line for the radio, from {@code town}. */
    public static String radio(MinecraftServer server, String town, RandomSource random) { return pick(still(server) ? STILL_RADIO : RADIO[stage(server).ordinal()], random).replace("{town}", town); }

    /** What anyone in the street may say of it now. */
    public static String[] street(MinecraftServer server) { return (still(server) ? STILL_STREET : STREET[stage(server).ordinal()]).clone(); }

    private static boolean still(MinecraftServer server) { return stage(server) == Stage.LAST_DAY && FlareWatch.stands(server); }

    private static String pick(String[] lines, RandomSource random) { return lines[random.nextInt(lines.length)]; }
}

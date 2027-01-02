package com.jayptucker.heroesevolved.admin;

import com.jayptucker.heroesevolved.cutscene.Cutscene;
import com.jayptucker.heroesevolved.events.WorldEventSettings;
import com.jayptucker.heroesevolved.forcefield.FieldsAdmin;
import com.jayptucker.heroesevolved.network.AdminActionPayload.Action;
import com.jayptucker.heroesevolved.nights.NightsAdmin;
import com.jayptucker.heroesevolved.reborn.Reborn;
import com.jayptucker.heroesevolved.reborn.RebornAdmin;
import com.jayptucker.heroesevolved.town.FirstTownAdmin;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;

/**
 * Where everything in the admin menu is: the one list of which world and page each of {@link AdminEvents}' rows is on, and
 * where the story's come in the story. The screen draws from it, the search reads it, and
 * {@code AdminLayoutGameTests} fails for a row, a button of a row or a cutscene that has no place in it, so nothing new can be
 * built and then not be found. (No client class in here: the server reads it too, for {@link AdminStory}.)
 * <ul>
 *     <li>A new row: a {@link Place} in {@link #groups} (or in a story {@link Line}), for each world it belongs to.</li>
 *     <li>A new cutscene: a {@link Scene} on the line of the story it plays at.</li>
 *     <li>A new part of the story: a {@link Line} where it happens, and what it is asked and what "Go to here" does in {@link AdminStory}.</li>
 *     <li>A button that can't be undone: its warning in {@link #warning}, and the menu asks first.</li>
 * </ul>
 */
public final class AdminLayout {
    private AdminLayout() {}

    /** The switch at the top of the menu. */
    public enum Side {
        OLD("Old world (1.0)", "Old world"), NEW("New world (2.0)", "New world");
        public final String title, brief;
        Side(String title, String brief) { this.title = title; this.brief = brief; }
        public static Side of(boolean inNewWorld) { return inNewWorld ? NEW : OLD; }
    }

    public enum Page {
        PLAYER("Player", "One player: power, Level, class and skills, healing, travel, and what is happening to them"),
        STORY("Story", "The story from first to last, and where this world has got to in it"),
        FIGHTS("Fights", "Each boss, its phases and its moves"),
        WORLD("World", "What comes round by itself in this world"),
        POWERS("Powers", "Who gets which, Supers, combos and what single powers have left running"),
        SERVER("Server", "Settings and switches for everyone, checks, and Stop everything"),
        COMMANDS("Commands", "Every command of the mod");
        public final String title, what;
        Page(String title, String what) { this.title = title; this.what = what; }
    }

    /** What the parts of the Player page are, for its chips at the top and the search. */
    public enum Part {
        POWER("Power", "give power, remove power, dormant, assignment, move power to another player, share, two players with the same power"),
        LEVEL("Level", "power level, mastery, awaken, reset progress, fresh day"),
        SKILLS("Skills", "class, skill tree, skill points, training, loadout, ranks, reset tree, mimicry, who they've met, meet somebody, forget"),
        TRAVEL("Health & items", "inventory, open inventory, take items, baubles, curios, armor, heal, refill stamina, god mode, free stamina, cooldowns, teleport, go to player, bring here"),
        BODY("Body", "formula, shanti strain, infect, cure, awakening"),
        JOURNAL("Journal", "objectives, complete all, quests, tips, civilian journal, radio, team"),
        MORE("More", "");
        public final String title, words;
        Part(String title, String words) { this.title = title; this.words = words; }
    }

    /** What an extra button needs before it can be pressed. */
    public enum Needs { NOTHING, PLAYER, LAST_DAY }

    /** A button that isn't one of the row's own. */
    public record Act(String label, Action action, String argument, int value, Needs needs, String tip) {}

    /**
     * One thing in the menu: a row of {@link AdminEvents}, or some of its buttons where the row is spread over several places.
     *
     * @param id     its own name, unique in the whole menu
     * @param title  its heading, "" for the row's own
     * @param row    the row's id, "" for something the screen draws by itself ({@link #CAST}, {@link #CHOICES}...)
     * @param starts which of the row's buttons are here, in order; empty: all of them
     * @param acts   more buttons under them
     * @param about  null: the row's own state, words and way to stop it go with its buttons. Not null: these words instead ("" for
     *               none), for a few buttons the row's words aren't about
     */
    public record Place(String id, String title, String row, List<Integer> starts, List<Act> acts, @Nullable String about) {
        /** The row's buttons here, of the {@code count} it has. */
        public List<Integer> buttons(int count) {
            if (!starts.isEmpty()) return starts;
            List<Integer> all = new ArrayList<>();
            for (int i = 0; i < count; i++) all.add(i);
            return all;
        }
        Place with(Act... more) { return new Place(id, title, row, starts, List.of(more), about); }
    }

    /** Places under one heading of a page's list. */
    public record Group(String heading, List<Place> places) {}

    /**
     * What is watched at a point of the story, marked with an arrow. A {@link Cutscene} is shown to the selected player and
     * switched on or off; a scene played live has one button instead ({@code start} of {@code row}).
     */
    public record Scene(String title, @Nullable Cutscene cutscene, String row, int start, String button, String tip) {
        /** Which button of the "cutscene" and "cutscenes" rows it is, or -1. */
        public int index() { return cutscene == null ? -1 : cutscene.ordinal(); }
    }

    /**
     * One line of the story.
     *
     * @param number its number in the list, 0 for one without
     * @param about  what happens there, in a sentence
     * @param goes   whether "Go to here" can take somebody to it
     * @param stops  the places in it somebody can be taken to; the first is where it begins
     */
    public record Line(String id, int number, String title, String about, boolean goes, List<Scene> scenes, List<Place> places, List<Stop> stops) {
        /** Its stop {@code id}, or null. */
        public @Nullable Stop stop(String id) {
            for (Stop stop : stops) if (stop.id().equals(id)) return stop;
            return null;
        }
        Line at(Stop... stops) { return new Line(id, number, title, about, true, scenes, places, List.of(stops)); }
    }

    /**
     * Somewhere in a line of the story that "Go to here" takes people to ({@link AdminJump} knows how).
     *
     * @param id    "" for where the line begins
     * @param title its button
     * @param tip   what they are taken to, and what starts: said before it is done
     */
    public record Stop(String id, String title, String tip) {}

    public record Chapter(String heading, List<Line> lines) {}

    /** Places the screen draws by itself: who gets which power, the server's own state, who has to be there. */
    public static final String CHOICES = "choices", DIAGNOSTICS = "diagnostics", CAST = "cast", STOP = "stop";
    /** The row that shows cutscenes, and its last button: the whole ending. */
    public static final int WHOLE_ENDING = Cutscene.values().length;

    // ------------------------------------------------------------------
    // The story, in order
    // ------------------------------------------------------------------

    private static final List<Chapter> OLD_STORY = List.of(
            new Chapter("VOLUME ONE: \"EVOLVED\"", List.of(
                    line("lastday", 1, "The Last Day", "The evening before, the blast, and the pods.", List.of(film(Cutscene.LAST_DAY)),
                            row("lastday", "prologue").with(act("Jump all to pods", Action.SKIP_TO_POD, Needs.LAST_DAY, "Skip the shared Last Day to the cryopods."))).at(
                            begins("The evening before", "They are taken to Odessa, the evening before the blast. (The city takes a minute or two to build.)"),
                            stop("wave", "The wave", "The Last Day, as the light has come and the wave is behind it."),
                            stop("fight", "Peter and Sylar fight", "The Last Day, as Peter comes in and the two of them fight in the road."),
                            stop("breach", "Peter gets Guynorman out", "The Last Day, with the fight over: Peter lifts the stone and opens the way out."),
                            stop("finale", "The ending", "The Last Day's last film: Peter holds the blast, and Sylar's sword."),
                            stop("pods", "The pods", "The Last Day, as everyone is sealed in: then 103 years, and the waking in the bunker."),
                            stop("bunker", "Waking in the bunker", "They wake in their pods in the bunker, 103 years later.")),
                    line("eclipse", 2, "The first Eclipse, and the vision of Odessa", "At noon after the first night out of the bunker. It wakes what sleeps in people; Space-Time wakes to a vision.", List.of(),
                            row("eclipse_story", "eclipse"), row("vision", "vision")).at(
                            begins("The Eclipse begins", "It is made day, and an Eclipse begins over the Overworld."),
                            stop("totality", "Totality", "The sun goes dark at once, and powers wake."),
                            stop("vision", "The vision of Odessa", "They see the vision Space-Time wakes to, in Odessa. (If the city was just used, it is built again first.)")),
                    line("watched", 3, "Sylar watches you", "He notices a power and starts to show himself, further each time.", List.of(),
                            some("watched", "", "sylarstalk", 0, 2).with(act("Advance story", Action.SYLAR_NEXT, Needs.PLAYER, "Advance his story one step: wake him, let him out, then this player's next sighting."))).at(
                            begins("He shows himself", "They are put above ground, and his first sighting starts near the selected player.")),
                    line("drain", 4, "Sylar: too fast", "He comes once for whoever climbs fast, when they are alone.", List.of(), row("drain", "sylardrain")).at(
                            begins("He comes for them", "They are put above ground, and he comes for the selected player.")),
                    line("ultimatum", 5, "The Ultimatum", "A village, a clock, and what he left there.", List.of(), row("ultimatum", "sylarultimatum")).at(
                            begins("The Ultimatum", "He gives the selected player an Ultimatum over a village. With none in reach they are moved near one.")),
                    line("duel", 6, "The duel for Hiro's sword", "He walks out to meet them on open ground. Whoever wins takes the sword.", List.of(), some("duel", "", "sylarstalk", 1)).at(
                            begins("He walks out", "He walks out to the selected player, and they talk."),
                            stop("fight", "The fight", "Past the talk: the duel itself."),
                            stop("yields", "He yields", "The duel's end: beaten, he gives up the sword.")),
                    line("wayback", 7, "The way back", "The sword and Space-Time take them into the stopped second, to Peter and Sylar.",
                            List.of(film(Cutscene.CHAPTER_THREE), film(Cutscene.WAKE), film(Cutscene.BUTTERFLY), film(Cutscene.THEFT)),
                            some("wayback", "", "wayback", 0, 3, 1, 4, 5, 11, 2)).at(
                            begins("Into the stopped second", "Everyone going is gathered and taken back to Odessa, to the chapter's title."),
                            stop("wake", "Sylar wakes", "In the stopped second, as Sylar pulls the sword out of Peter."),
                            stop("fight", "The sword fight", "In the stopped second, at the start of Sylar's fight."),
                            stop("two", "His second phase", "Sylar's fight, from its second phase."),
                            stop("three", "His last phase", "Sylar's fight, from its last phase."),
                            stop("beaten", "He is beaten", "Sylar beaten: whoever comes back to stop him, Claire taken, and then Peter in the road.")),
                    line("peter", 8, "Peter, brought home", "He comes back with them, and lives with them.", List.of(), some("peter", "", "peter", 0, 2, 1)).at(
                            begins("He comes home", "Peter lands beside the selected player.")),
                    line("call", 9, "Claire's call", "Sylar took her out of the past. Her voice comes over the radio, from a cage.", List.of(), some("call", "", "claire", 0, 5, 6, 4)).at(
                            begins("Her call", "They are put above ground. Her call comes over the radio, and its breach opens near the selected player.")),
                    line("wither", 10, "The Wither, with Claire in its cage", "Containment Failure, with her in the Ossuary.", List.of(film(Cutscene.CHAPTER_FOUR)),
                            row("wither_story", "wither"), some("caged", "Claire's cage", "claire", 1)).at(
                            begins("Inside, with Claire caged", "They are inside the Ossuary, and the Wither speaks. Claire is in its cage."),
                            stop("two", "Its second phase", "The Wither's fight, from its second phase."),
                            stop("three", "Its last phase", "The Wither's fight, from its last phase."),
                            stop("death", "It dies", "The Wither beaten: its star collapses, Claire is free, and the way out opens.")),
                    line("claire", 11, "Claire comes home", "Out of the cage, and home with whoever freed her.", List.of(), some("claire", "", "claire", 2, 3, 4)).at(
                            begins("She comes home", "They are put above ground, and she comes home beside the selected player.")),
                    line("portal", 12, "The End portal opens", "How many it takes to open it, and what is under it.", List.of(film(Cutscene.PLUNGE), film(Cutscene.GREETING)),
                            row("portal", "endportal"), some("arrive", "Into the End", "dragon", 12, 0, 11)).at(
                            begins("It drags them in", "The portal opens in front of the selected player and takes everyone going into the End.")),
                    line("seal", 13, "The Living Seal", "The Dragon, its locks and its altars.", List.of(film(Cutscene.CAST_OFF)), some("seal", "", "dragon", 1, 2, 3, 5, 4, 14, 15, 16, 17, 18)).at(
                            begins("The Dragon", "They are on the End's main island, and the Living Seal wakes."),
                            stop("two", "Its second phase", "The Dragon's fight, from its second phase."),
                            stop("three", "Its last phase", "The Dragon's fight, from its last phase."),
                            stop("falls", "It falls", "The Dragon beaten: it falls, lies there, and changes.")),
                    line("reveal", 14, "Sylar reveals himself", "What was wearing the Dragon, and the last cut.", List.of(film(Cutscene.REVEAL), film(Cutscene.DEATH), film(Cutscene.UNDONE)), some("reveal", "", "dragon", 6, 13, 7, 17, 18, 8, 9, 10)).at(
                            begins("The Dragon changes", "On the End's island, with the Dragon down: what was wearing it stands up."),
                            stop("charge", "He takes the charge out of their armor", "The end of his reveal, for whoever wears armor that runs on power: he takes all of it, and goes into his fight with it."),
                            stop("fight", "Sylar's fight", "On the End's island, at the start of Sylar's last fight."),
                            stop("two", "His second phase", "Sylar's last fight, from its second phase."),
                            stop("three", "His last phase", "Sylar's last fight, from its last phase."),
                            stop("cut", "The last cut", "Sylar is beaten: the last cut, his last words, and all that follows, with Peter and Claire there."),
                            stop("rises", "He rises", "After his last words: his last line, his wave, and he rises to open the black hole.")),
                    line("hole", 15, "The black hole", "It takes Claire, then Peter, then everyone.", List.of(new Scene("The whole ending", null, AdminEvents.SHOW, WHOLE_ENDING, "Show",
                            "Sylar's death, then space, then the fall and the volume's title, one after another. Nothing in it counts.")), row("hole", "hole")).at(
                            begins("The hole opens", "On the End's island, as the black hole opens over it and starts to pull."),
                            stop("taken", "It has them", "The black hole has them already: space, then the fall into the new world.")))),
            new Chapter("AFTER", List.of(
                    after("collection", "Sylar's Collection, the re-fight", "Gray & Sons, with a Repair Ticket, once he is beaten at the End.", row("collection_story", "sylar")
                            .with(act("Give Repair Ticket", Action.SYLAR_TICKET, Needs.PLAYER, "Give this player a Collection ticket (it opens once he is beaten at the End)."))))));

    private static final List<Chapter> NEW_STORY = List.of(
            new Chapter("GETTING THERE", List.of(
                    after("crossing", "The fall to the new world", "The rift, the clouds, the strike, the volume's title, and the First hearing of it.",
                            List.of(film(Cutscene.SPACE), film(Cutscene.LOADING), film(Cutscene.FALL), film(Cutscene.VOLUME), film(Cutscene.THRONE)), some("crossing", "Crossing", "newworld", 0)).at(
                            begins("The fall", "They fall out of the sky into the new world, as if for the first time: their old power stays behind, and the fall burns half the armor they wear and any radio.")))),
            new Chapter("CHAPTER ONE: \"REBORN\"", List.of(
                    after("chapter", "The whole chapter", "One story for the whole world, moved on beat by beat.", some("chapter", "", RebornAdmin.ROW, 0, 1, 6, 9, 22, 2)),
                    line("town", 1, "The town and the lab", "The white dome, Guynorman, and everyone who fell together round his kitchen table.",
                            List.of(film(Cutscene.STEEL), live("The kitchen table", RebornAdmin.ROW, 7, "Get past it", "What is said there is played live: this goes past all of it, the film too, whoever is there.")),
                            some("town", "", FirstTownAdmin.ROW, 0, 7, 2, 3, 4, 5, 6)).at(
                            begins("The town", "They stand by the town's bell, met by nobody yet."),
                            stop("table", "The kitchen table", "They stand round Guynorman's table in the lab, and he comes to look at them.")),
                    line("tour", 2, "Lily's tour and Peter's shop", "Round the town with her, to PETRELLI & BENNET, and what comes down outside it.", List.of(film(Cutscene.GIRDERS), film(Cutscene.LEAVING)),
                            just("tour", "", "", RebornAdmin.ROW, 8, 10, 11), some("store", "The general store", FirstTownAdmin.ROW, 8, 9), some("sun", "The struck sun", "meridian", 7, 8)).at(
                            begins("Lily's tour", "They stand outside the lab, by day, with Lily waiting to show them round."),
                            stop("shop", "Peter's shop", "Lily has shown them the rest: they are outside PETRELLI & BENNET."),
                            stop("girders", "\"NO!\"", "They are under the picture house as its girders give.")),
                    line("barn", 3, "Laying low at the barn", "In the wheat past the last lamp, until people stop talking.", List.of(), just("barn", "", "", RebornAdmin.ROW, 12), some("go_barn", "The barn", FirstTownAdmin.ROW, 1)).at(
                            begins("The run for the barn", "The girders are down, and they run for the barn."),
                            stop("night", "The night at the barn", "They are at the barn, by night, with Peter on his way.")),
                    line("wake", 4, "Everyone else's new power wakes", "In danger, or at the first dawn after a whole night.", List.of(), row("wake", AdminEvents.NEW_POWERS)).at(
                            begins("Their power wakes", "By the town's bell, the new power asleep in them wakes, with its scene.")),
                    line("nights", 5, "Tomas's warning and the first night they come", "The First feels a power wake. One of them warns, and the rest know their names.", List.of(film(Cutscene.FELT)), some("first_night", "", NightsAdmin.ROW, 2, 1, 7, 6)).at(
                            begins("Tomas", "At the barn, by night, and Tomas is waiting for them outside."),
                            stop("first", "The first night they come", "At the barn, by night, and the Endborn come for them.")),
                    line("call_lily", 6, "The call and the tracker", "It's Lily. Two hands meet over his table, and there is a hole in his wall.", List.of(film(Cutscene.TRACKER)), just("tracker", "", "", RebornAdmin.ROW, 13, 14, 15)).at(
                            begins("Guynorman calls", "They have a radio each, by the town's bell, and he calls for help."),
                            stop("tracker", "The tracker", "They are round his kitchen table as two hands meet over it.")),
                    line("ship", 7, "The ship", "The Halcyon Drift, and the one outside who won't fight.", List.of(), just("ship", "", "", RebornAdmin.ROW, 17), just("ship_wall", "The wall round her", "Only Aurora's and Sunborn's beam opens it the first time; after that it opens by itself while both are near. If one of them has quit, use Move their power on the Player page, or let the group through under \"Who has to be there\".", FieldsAdmin.ROW, 5), some("go_ship", "The freighter", "dungeon", 0, 1, 8, 9)).at(
                            begins("At her door", "They are at the ship's door, with Tomas sitting outside."),
                            stop("open", "She is open", "They are at the ship's door, and Tomas has opened it.")),
                    line("navigator", 8, "The Navigator", "The last room, and who is behind the glass.", List.of(film(Cutscene.GLASS)), just("navigator", "", "", RebornAdmin.ROW, 18), some("ship_rooms", "The ship's rooms", "dungeon", 2, 3)).at(
                            begins("Behind the glass", "Every room but the last is won: they are at the glass, and its film begins."),
                            stop("fight", "The Navigator", "Past the film: the Navigator is loose.")),
                    line("director", 9, "The Director, at Noonday's gate", "He comes out into the yard once those the quest needs stand in it, and nobody gets to the locked room until he is beaten.", List.of(),
                            just("yard", "", "", RebornAdmin.ROW, 20), just("director", "The fight", "While he is being fought: on to his next phase, then to his end.", "turning", 5), just("noonday_wall", "The wall round Noonday", "Only Aurora's and Sunborn's beam opens it the first time; after that it opens by itself while both are near. If one of them has quit, use Move their power on the Player page, or let the group through under \"Who has to be there\".", FieldsAdmin.ROW, 6), some("go_noonday", "Relay stations and Noonday", "meridian", 1, 0, 2, 5)).at(
                            begins("He comes out", "They are in Noonday's yard, and the Director comes out to them."),
                            stop("two", "His second phase", "The Director's fight, from its second phase."),
                            stop("three", "His last phase", "The Director's fight, from its last phase.")),
                    line("noonday", 10, "Noonday's locked room", "Right at the bottom of it, behind the iron the pass opens. The date is in there, and the flare's countdown starts.", List.of(film(Cutscene.HALL)), just("noonday", "", "", RebornAdmin.ROW, 19, 20)).at(
                            begins("The iron door", "They are at the bottom of Noonday, with the pass, in front of the iron."),
                            stop("hall", "The locked room", "The iron is open and they are in the locked room, where its film begins.")),
                    line("run", 11, "The run", "Up the tower, and the door that shuts from the inside.", List.of(film(Cutscene.DOOR)), just("run", "", "", RebornAdmin.ROW, 21)).at(
                            begins("The run", "The lamps are out: they are at the bottom of the tower, with everything between them and the top."),
                            stop("door", "The iron door", "They are at the top, by the door that shuts from the inside: its whole film, from Lily's glass."),
                            stop("sky", "The breach in the sky", "The same film from its end: the door is shut, then the title, and what comes out of the sky after it."),
                            stop("note", "The note on his door", "Back in the town, a few steps from the note on Guynorman's door. Reading it ends the chapter."),
                            stop("peter", "Telling Peter", "The note is read, and they are at Peter's counter, to tell him.")))),
            new Chapter("CHAPTER TWO: \"TRUTH AND CONSEQUENCES\"", List.of(
                    line("crash", 12, "Peter's lamp and the crash site", "It begins on the first morning after they told Peter about Lily: something came down in the night, and the trees are still smoking.", List.of(), just("crash", "", "", RebornAdmin.ROW, 23, 24)).at(
                            begins("The lamp in his window", "They are outside Peter's shop, by day, with his lamp lit."),
                            stop("site", "Where it came down", "They are in the wood at the end of the furrow, by day, and the Endborn there haven't heard them yet."),
                            stop("claire", "Behind the tree", "The Endborn there are beaten, and somebody is behind one of the trees.")),
                    line("bell", 13, "Claire and Peter", "She goes where they go, until she is in his shop: through the hilt's door, or on foot.", List.of(film(Cutscene.REUNION)), just("bell", "", "", RebornAdmin.ROW, 25)).at(
                            begins("With Claire, in the wood", "They are at the crash site, by day, and Claire is with them."),
                            stop("shop", "With Claire, at his door", "They are outside Peter's shop, by day, and Claire is with them.")),
                    line("supper", 14, "Supper at Guynorman's", "His lamp is lit again, and Claire's hand wants stitches. He asks where Lily is.", List.of(film(Cutscene.SUPPER)), just("supper", "", "", RebornAdmin.ROW, 26)).at(
                            begins("With Claire, at his door", "They are outside the lab, by day, and Claire is with them."),
                            stop("table", "Round his table", "They are in his kitchen with Claire, and he begins.")),
                    line("quiet", 15, "Three quiet nights", "His door is bolted, and there is hammering under it from dusk to dawn. The Endborn stay away.", List.of(), just("quiet", "", "", RebornAdmin.ROW, 27)).at(
                            begins("Thrown out", "They are outside his bolted door, at dusk on the first of the three nights."),
                            stop("bench", "Peter's bench", "The third evening: they are by the bench outside Peter's shop, just before he sits down on it.")),
                    line("below", 16, "Under his kitchen", "It has gone quiet, and his front door is open. What there is to find is read by looking at it, and Peter answers on the radio.", List.of(), just("below", "", "", RebornAdmin.ROW, 28)).at(
                            begins("The open door", "They are outside the lab, by day, and his door is standing open."),
                            stop("rooms", "The rooms under it", "They are at the foot of the ladder, with a radio each.")),
                    line("night", 17, "He comes to town", "Three in the morning, the night after they have read what he left. Nothing stops him but the bell on the green, rung six times, evenly.", List.of(film(Cutscene.NIGHT), film(Cutscene.SIX)), just("night", "", "", RebornAdmin.ROW, 29)).at(
                            begins("Three in the morning", "They are outside Peter's shop, and it is about to begin."),
                            stop("round", "From door to door", "They are at Peter's door, and he is in the street already.")),
                    line("lighthouse", 18, "The lighthouse with no sea", "Whoever has Sunborn wakes under it, and the rest climb it from the door. Its keeper only sees what his lamp is on. The Lighthouse Lens is his.", List.of(film(Cutscene.MORNING)),
                            just("lighthouse", "", "", RebornAdmin.ROW, 30), some("lighthouse_rooms", "Its rooms", "dungeon", 12, 13, 15)).at(
                            begins("At its door", "They are at the end of the jetty, by day, and whoever has Sunborn is under the floor."),
                            stop("keeper", "Its keeper", "The three rooms are won, and all of them are in the hall. He is at the top of the stairs.")),
                    line("counted", 19, "The nine come home", "They have walked back to town, and Peter counts them in outside his shop.", List.of(film(Cutscene.COUNTED), film(Cutscene.NINE_FIFTEEN)), just("counted", "", "", RebornAdmin.ROW, 30),
                            just("hugh", "Hugh and his lamp", "One of the nine is out by the bell from now on, with a lamp to be seen to. The tunnel he means takes whoever has Redshift, and the Red Signal Lamp is theirs at the end of it. It holds nothing else up.", RebornAdmin.ROW, 35), some("tunnel_rooms", "The tunnel's rooms", "dungeon", 18, 19)).at(
                            begins("At Peter's door", "They are outside Peter's shop on that morning, where it begins."),
                            stop("page", "The second page", "The nine are home, and Peter has the back of Guynorman's drawing on his counter."),
                            stop("tunnel", "Hugh's tunnel", "The nine are home, Hugh has said where he dropped his lamp, and they are at the mouth of the tunnel with him, by day.")),
                    line("masts", 20, "The three masts", "Guynorman's second page, and the masts it takes: each wants Forge Energy first, and then powers.", List.of(), some("masts", "", "turning", 0, 1, 8, 2, 3)).at(
                            begins("A mast", "They stand at the nearest relay mast, and know what it is for.")),
                    line("kite", 21, "He comes for the light", "The third light goes up, and Guynorman winds it in: he thinks Lily is on the end of it. He is made to let go three times.", List.of(film(Cutscene.KITE), film(Cutscene.GOES)),
                            just("kite", "", "", RebornAdmin.ROW, 31)).at(
                            begins("The third light", "They are at the foot of the third mast, by day, and its light goes up."),
                            stop("grip", "He has hold of it", "The same place, past the film: he is there, and it is a fight.")),
                    line("last", 22, "The last night", "Guynorman has his arm round the lights at Noonday. Aurora and Sunborn put a shield up from the balcony while everybody else fights him, and neither half can win without the other. It takes Aurora, Sunborn, Redshift and Worldwalking.", List.of(film(Cutscene.PULLS), film(Cutscene.CLIMBS), film(Cutscene.HOLDS)),
                            just("last", "", "", RebornAdmin.ROW, 32), just("worn", "Two days worn out", "", RebornAdmin.ROW, 33)).at(
                            begins("In Noonday's yard", "They are in the yard, and he is asleep on the tower with his arm round it."),
                            stop("yard", "Two halves at once", "The same, past the first film: he is in the yard, and the shield is waiting."),
                            stop("light", "Up on the light", "The shield has grown twice, and the arm has taken him up to the balcony.")),
                    line("mending", 23, "Supper in the barn", "The evening after: supper round Guynorman, asleep in Peter's barn; and that night Peter, alone, with the last page. Chapter Two ends with it.", List.of(film(Cutscene.MENDS)),
                            just("mending", "", "", RebornAdmin.ROW, 34)).at(
                            begins("In the barn, that evening", "They are in the barn at supper time. It begins once everybody the story waits for is there.")),
                    line("flare", 24, "Stopping the flare", "At Noonday, by day, with the masts turned: the push, and the clock it runs against. The Director comes first if he hasn't been beaten.", List.of(), some("push", "Under the dome", "turning", 6, 4, 5, 7), some("clock", "The flare's clock", "meridian", 6, 3, 4)).at(
                            begins("The Director first", "At Noonday, by day, with the masts turned: the dome goes up, and the Director fights them."),
                            stop("push", "The push", "At Noonday, by day, past the Director: the flare is turned aside.")))));

    /** The story of {@code side}, from first to last. */
    public static List<Chapter> story(Side side) { return side == Side.OLD ? OLD_STORY : NEW_STORY; }
    public static List<Line> lines(Side side) { return story(side).stream().flatMap(c -> c.lines().stream()).toList(); }
    public static @Nullable Line line(String id) {
        for (Side side : Side.values()) for (Line line : lines(side)) if (line.id().equals(id)) return line;
        return null;
    }

    // ------------------------------------------------------------------
    // The other pages
    // ------------------------------------------------------------------

    private static final Act ATTENTION_CLEAR = attention("Attention: clear", 0), ATTENTION_NOTICED = attention("Noticed", 25),
            ATTENTION_WATCHED = attention("Watched", 50), ATTENTION_HUNTED = attention("Hunted", 100);
    private static Act attention(String label, int to) {
        return new Act(label, Action.SET_ATTENTION, "", to, Needs.PLAYER, "Set the Company's attention on this player to " + (to == 0 ? "zero" : to) + ".");
    }

    private static final List<Group> OLD_PLAYER = List.of(new Group("ALSO ABOUT THIS PLAYER", player("")));
    private static final List<Group> NEW_PLAYER = List.of(
            new Group("CROSSING", List.of(some("player_crossing", "Crossing, and the sword's shards", "newworld", 0, 5, 6, 7, 8), some("player_hilt", "Hiro's hilt, and the shop's door", "newworld", 9, 10, 11))),
            new Group("ALSO ABOUT THIS PLAYER", player("new_")));
    private static List<Place> player(String before) {
        return List.of(some(before + "objectives", "Objectives: rewards and the tracker", "objectives", 2, 3, 4), row(before + "capture", "capture"), row(before + "lives", "lives"), row(before + "eclipse_armour", "eclipse_armour"));
    }

    private static final List<Group> OLD_FIGHTS = List.of(
            new Group("BOSSES", List.of(row("fight_wither", "wither"), row("fight_dragon", "dragon"), row("dragon_moves", "dragon_moves"), row("inheritance", "inheritance"),
                    some("sword_fight", "The way back: Sylar's sword", "wayback", 6, 7, 12, 8, 9, 10), some("fight_duel", "Sylar: the duel", "sylarstalk", 1), row("fight_collection", "sylar"), row("unbound", "sylarunbound"))),
            new Group("RE-FIGHTS", List.of(row("rematch", AdminEvents.REMATCH))));
    private static final List<Group> NEW_FIGHTS = List.of(
            new Group("BOSSES", List.of(some("fight_ship", "The Navigator and the ship", "dungeon", 0, 1, 2, 3, 4), some("fight_lighthouse", "The lighthouse and its keeper", "dungeon", 10, 11, 12, 13, 14, 15), some("fight_tunnel", "The 9:14 and the Signalman", "dungeon", 16, 17, 18, 19, 20), some("fight_director", "The Director", "turning", 4, 5, 6, 7),
                    row("fight_guynorman", "guynorman"),
                    just("fight_yard", "The Director, in the story", "In Chapter One he comes out by himself once those the quest needs stand in Noonday's yard. Go to line 9 of the story, then to Noonday. This puts him out of the way, and nobody is given his Glass.", RebornAdmin.ROW, 20),
                    just("fight_run", "The run up the tower", "The last fight of Chapter One, up Noonday's tower to the iron door. Go to it from line 11 of the story; this moves it on once they are there.", RebornAdmin.ROW, 21))),
            new Group("ENDBORN", List.of(just("endborn", "Endborn, one at a time", "One Endborn, set down near the selected player. A gifted one has a power somebody left behind when they fell.", "dungeon", 5, 6, 7))),
            new Group("RE-FIGHTS", List.of(row("new_rematch", AdminEvents.REMATCH))));

    private static final List<Group> OLD_WORLD = List.of(
            new Group("THE SKY", List.of(row("eclipse_world", "eclipse"), row("blackout", "blackout"), row("starfall", "starfall"), row("meteors", "meteors"), row("clouds", "clouds"), row("flare_old", "flare"))),
            new Group("VILLAGES", List.of(row("meltdown", "meltdown"), row("gifts", "gifts"), row("overload", "overload"), row("raid", "raid"), row("mayor", "mayor"), row("population", "population"))),
            new Group("THE COMPANY", List.of(row("company", "company").with(ATTENTION_CLEAR, ATTENTION_NOTICED, ATTENTION_WATCHED, ATTENTION_HUNTED))),
            new Group("ON THE ROAD", List.of(row("travellers", "travellers"), row("foretold", "foretold"))));
    private static final List<Group> NEW_WORLD = List.of(
            new Group("THE SKY", List.of(row("new_eclipse", WorldEventSettings.NEW_ECLIPSE), named("builds", "Old builds, falling", "builds"), row("builds_import", com.jayptucker.heroesevolved.builds.BuildImport.ROW), just("end_pieces", "Pieces of the End", "What the black hole tore off the End comes down over the new world. This brings some down now, 40 to 80 blocks round the selected player.", "newworld", 1), row("new_clouds", "clouds"))),
            new Group("NIGHTS", List.of(row("new_nights", NightsAdmin.ROW))),
            new Group("FORCE FIELDS", List.of(row("force_fields", FieldsAdmin.ROW))),
            new Group("TOWNS", List.of(named("town_shops", "Town shops and police", "town"), row("new_population", "population"), row("new_mayor", "mayor"), some("first_town", "The first town", FirstTownAdmin.ROW, 0, 1, 8, 9))),
            new Group("ON THE ROAD", List.of(row("new_travellers", "travellers"))),
            new Group("WHERE THIS WORLD BEGINS", List.of(just("begins", "It begins with the fall", "A world made since Volume Two came begins with the fall: everybody who joins it falls out of the sky, and there is no old world to play. This makes an older world begin so as well, for everyone who hasn't crossed.", "newworld", 12))),
            new Group("VISITING", List.of(just("visit", "Look round, no crossing", "Puts the selected player in the new world with nothing taken: they haven't crossed. To fetch them again, use Bring here on the Player page.", "newworld", 2))));

    private static final Act RELICS = act("Relics: found again", Action.RESET_RELICS, Needs.NOTHING, "Let Hiro's sword, the Haitian's necklace and the Ship's Compass be found again in this world (the next duel won against Sylar, the next man in the gray suit killed, the next time the Navigator falls). Use it only if the one that came out was deleted; the checks on the Server page show where each stands.");
    private static List<Place> anywhere(String before) {
        return List.of(row(before + "ultimate", "ultimate"), row(before + "combo", "combo"), row(before + "timefields", "timefields"), row(before + "otherself", "otherself"),
                own(before + "relics", "Relics").with(RELICS));
    }
    private static final List<Group> OLD_POWERS = List.of(new Group("FIGHTING", anywhere("").subList(0, 2)), new Group("SINGLE POWERS",
            java.util.stream.Stream.concat(java.util.stream.Stream.of(row("circuits", "circuits"), row("cores", "cores"), row("panes", "panes"), row("growths", "growths"), row("parts", "parts"), row("notes", "notes"), row("wakes", "wakes"), row("thoughts", "thoughts"), row("machines", "machines"), row("far_hands", "far_hands"), row("mimic", "mimic"), row("embers", "embers"), row("heights", "heights"), row("holes", "holes"), row("stills", "stills"), row("tides", "tides"), row("beats", "beats")), anywhere("").subList(2, 5).stream()).toList()));
    private static final List<Group> NEW_POWERS = List.of(
            new Group("THE NEW POWERS", List.of(own(CHOICES, "Who gets which"), row("asleep", AdminEvents.NEW_POWERS), just("old_powers", "Old powers in the new world", "Nobody who has crossed can be given one of the old powers. Allow lifts that for this world, for testing; Bar brings it back. The story's line about the fall says when it is lifted.", "newworld", 3, 4))),
            new Group("FIGHTING", anywhere("new_").subList(0, 2)),
            new Group("SINGLE POWERS", List.of(named("houses", "Carried homes", "houses"), row("shade", "shade"), row("garden", "garden"), row("entropy", "entropy"), row("selves", "selves"), row("mirage", "mirage"),
                    anywhere("new_").get(2), anywhere("new_").get(3), anywhere("new_").get(4))));

    private static List<Group> server(String before, String events) {
        return List.of(
                new Group("SWITCHES", List.of(row(before + "events", events), row(before + "cutscenes", AdminEvents.CUTSCENES))),
                new Group("SETTINGS", List.of(row(before + "mobscaling", AdminEvents.MOB_SCALING), row(before + "timesettings", AdminEvents.SETTINGS))),
                new Group("UPKEEP", List.of(own(before + DIAGNOSTICS, "Checks"), row(before + "towns", AdminEvents.TOWNS), row(before + "discord", AdminEvents.DISCORD))),
                new Group("STOP", List.of(own(before + STOP, "Stop everything").with(act("Cancel all events", Action.CANCEL_ALL_EVENTS, Needs.NOTHING, "Server-wide cleanup including queued village starts and Company operations.")))));
    }
    private static final List<Group> OLD_SERVER = server("", AdminEvents.EVENTS_OLD), NEW_SERVER = server("new_", AdminEvents.EVENTS_NEW);

    /** What is on {@code page} of {@code side}, by heading; nothing for the Story and the Commands. */
    public static List<Group> groups(Side side, Page page) {
        boolean old = side == Side.OLD;
        return switch (page) {
            case PLAYER -> old ? OLD_PLAYER : NEW_PLAYER;
            case FIGHTS -> old ? OLD_FIGHTS : NEW_FIGHTS;
            case WORLD -> old ? OLD_WORLD : NEW_WORLD;
            case POWERS -> old ? OLD_POWERS : NEW_POWERS;
            case SERVER -> old ? OLD_SERVER : NEW_SERVER;
            case STORY, COMMANDS -> List.of();
        };
    }

    /** Who has to be there, at the head of the new world's story: these buttons of {@link RebornAdmin}'s go under the names. */
    public static final Place WHO = some(CAST, "Who has to be there", RebornAdmin.ROW, 5, 16);
    /**
     * Buttons of a row that the screen has its own, better ones for: Chapter One's two about the selected player (each name
     * on the list has its own), and the objectives' Complete next and Complete all (the Player page's Journal picks which).
     */
    public static final Map<String, List<Integer>> DRAWN = Map.of(RebornAdmin.ROW, List.of(3, 4), "objectives", List.of(0, 1));

    /** Every place in the menu, with where it is. */
    public static List<Spot> spots() {
        List<Spot> out = new ArrayList<>();
        for (Side side : Side.values()) {
            for (Page page : Page.values()) for (Group group : groups(side, page)) for (Place place : group.places()) out.add(new Spot(side, page, null, place));
            for (Line line : lines(side)) for (Place place : line.places()) out.add(new Spot(side, Page.STORY, line, place));
        }
        out.add(new Spot(Side.NEW, Page.STORY, null, WHO));
        return out;
    }

    /** A place, and where it is: which page of which world, and which line of the story. */
    public record Spot(Side side, Page page, @Nullable Line line, Place place) {}

    // ------------------------------------------------------------------
    // Finding things
    // ------------------------------------------------------------------

    /** One answer of the search: what it is called, and where a click goes. */
    public record Found(String title, String where, Side side, Page page, String line, String place, @Nullable Part part) {}

    /** The names a row is known by, which only the server has: its title and its buttons. */
    public interface Rows { @Nullable String title(String row); List<String> buttons(String row); }

    /**
     * Everything whose name, or one of whose buttons, holds each word of {@code text}, in both worlds; {@code first}'s come
     * first, and an answer by name before one by a button. A row that is the same in both worlds is found once in each.
     */
    public static List<Found> find(String text, Side first, Rows rows) {
        List<String> words = Arrays.stream(text.toLowerCase(Locale.ROOT).trim().split("\\s+")).filter(w -> !w.isEmpty()).toList();
        if (words.isEmpty()) return List.of();
        List<Found> names = new ArrayList<>(), buttons = new ArrayList<>();
        for (Side side : first == Side.OLD ? List.of(Side.OLD, Side.NEW) : List.of(Side.NEW, Side.OLD)) {
            for (Part part : Part.values()) if (part != Part.MORE) {
                Found found = new Found(part.title, side.brief + " > Player", side, Page.PLAYER, "", "", part);
                if (holds(part.title, words)) names.add(found);
                else if (side == first && holds(part.title + " " + part.words, words)) buttons.add(found);
            }
            for (Line line : lines(side)) {
                String where = side.brief + " > Story" + (line.number() > 0 ? " " + line.number() : "");
                if (holds(line.title(), words)) names.add(new Found(line.title(), where, side, Page.STORY, line.id(), "", null));
                for (Scene scene : line.scenes()) if (holds(scene.title(), words) || scene.cutscene() != null && holds(scene.cutscene().id, words))
                    names.add(new Found("▶ " + scene.title(), where, side, Page.STORY, line.id(), "", null));
            }
            for (Spot spot : spots()) {
                if (spot.side() != side) continue;
                Place place = spot.place();
                String title = titled(place, rows), row = rows.title(place.row()), where = side.brief + " > " + (spot.line() == null ? spot.page().title : "Story" + (spot.line().number() > 0 ? " " + spot.line().number() : "") + ", " + spot.line().title());
                String line = spot.line() == null ? "" : spot.line().id();
                // (A line of the story has been found by its own name already.)
                if ((holds(title, words) || row != null && place.starts().isEmpty() && holds(row, words)) && names.stream().noneMatch(f -> f.side() == side && !line.isEmpty() && f.line().equals(line) && f.title().equals(title))) {
                    names.add(new Found(title, where, side, spot.page(), line, place.id(), null));
                    continue;
                }
                List<String> labels = place.row().isEmpty() ? List.of() : rows.buttons(place.row());
                for (int i : place.buttons(labels.size())) if (i < labels.size() && holds(labels.get(i), words))
                    buttons.add(new Found(labels.get(i), where + (spot.line() == null ? " > " + title : ""), side, spot.page(), line, place.id(), null));
                for (Act act : place.acts()) if (holds(act.label(), words)) buttons.add(new Found(act.label(), where + (spot.line() == null ? " > " + title : ""), side, spot.page(), line, place.id(), null));
            }
        }
        names.addAll(buttons);
        return List.copyOf(names);
    }
    private static boolean holds(String name, List<String> words) {
        String low = name.toLowerCase(Locale.ROOT);
        return words.stream().allMatch(low::contains);
    }
    /** What a place is called: its own heading, or its row's. */
    public static String titled(Place place, Rows rows) {
        if (!place.title().isEmpty()) return place.title();
        String title = rows.title(place.row());
        return title == null ? place.row() : title;
    }

    // ------------------------------------------------------------------
    // Stopping things
    // ------------------------------------------------------------------

    /** What a row's cancel is called where "Cancel event" wouldn't say what it does; "" where one of its own buttons does the same, or it has none. */
    private static final Map<String, String> CANCELS = Map.ofEntries(
            Map.entry("prologue", "Wake them in the bunker"), Map.entry("vision", "End the vision"), Map.entry("wayback", "Bring everyone home"), Map.entry("peter", "Send him home"), Map.entry("claire", "Send her home"),
            Map.entry("dragon", "Stop it and start the End over"), Map.entry("dragon_moves", "Stop it and start the End over"), Map.entry("inheritance", "Stop it and start the End over"), Map.entry("hole", ""),
            Map.entry("sylarstalk", "Call him off"), Map.entry("sylardrain", "Call him off"), Map.entry("sylarultimatum", "Call off the Ultimatum"), Map.entry("sylar", "Close the Collection"), Map.entry("sylarunbound", "Let him go"),
            Map.entry("newworld", "End every fall"), Map.entry("builds", "Call off what is falling"), Map.entry(FirstTownAdmin.ROW, ""), Map.entry(NightsAdmin.ROW, "Send them all away"), Map.entry("dungeon", "Send everyone out"),
            Map.entry("meridian", "Stop the countdown"), Map.entry("turning", "Forget the masts and the plan"), Map.entry("guynorman", ""), Map.entry("flare", ""),
            Map.entry("objectives", "Forget every objective"), Map.entry("lives", "Let them out of the Asylum"), Map.entry("eclipse_armour", "Drain their armour"), Map.entry("capture", ""),
            Map.entry("ultimate", "Stop their Super"), Map.entry("combo", "Stop their combo"), Map.entry("timefields", "End their fields"), Map.entry("otherself", "Fold them back into one"),
            Map.entry("houses", ""), Map.entry("shade", "Give every light back"), Map.entry("garden", "Clear every garden"), Map.entry("entropy", "Take the age off everything"), Map.entry("selves", "Fold everybody home"), Map.entry("mirage", "Take every lie back"), Map.entry("embers", "Put them all out"), Map.entry("cores", "Cool everybody"), Map.entry("panes", "Take them all down"), Map.entry("growths", "Shed everything grown"), Map.entry("parts", "Give them their own back"), Map.entry("notes", "Stop all of them"), Map.entry("wakes", "Put everybody down"), Map.entry("machines", "Take it all apart"), Map.entry("far_hands", "Empty every far hand"), Map.entry("mimic", "Only themselves again"), Map.entry("thoughts", "Give everybody their own mind back"), Map.entry("holes", "Put them all back"), Map.entry("stills", "Melt all of it"), Map.entry("heights", "Let go of every twister"), Map.entry("tides", "Call it all home"), Map.entry("circuits", "Let go of every line"), Map.entry("beats", "Shut every door, forget every beat"),
            Map.entry("clouds", "Fill every hole"), Map.entry("foretold", "Forget every painting"), Map.entry("travellers", "Send every party on"), Map.entry("population", "Turn back everyone on the road"),
            Map.entry("town", "Forgive everyone"), Map.entry("mayor", "Close open thanks"));
    /** The names above, for the test that reads them. */
    static Set<String> cancels() { return CANCELS.keySet(); }
    /** What the button that stops {@code row} is called: null for the plain "Cancel event", "" for no such button. */
    public static @Nullable String cancel(String row) { return CANCELS.get(row); }
    /** The words the server has for {@code row}, which say "cancel" for whatever stops it, with that button's own name in them. */
    public static String says(String words, String row) {
        String called = CANCELS.get(row);
        if (called == null) return words;
        if (called.isEmpty()) return words.replaceFirst(" / cancel: .*$", "");
        return words.replaceAll("(?<=[/;] )cancel: ", Matcher.quoteReplacement(called + ": ")).replaceAll("(?<=^|[.;] )[Cc]ancel (?=[a-z]+s )", Matcher.quoteReplacement("\"" + called + "\" "));
    }

    /** Rows whose cancel is about the selected player alone: without one here it must not fall on everybody who is. */
    private static final Set<String> ONE_PLAYER = Set.of("objectives", "lives", "eclipse_armour", "capture", "ultimate", "combo", "timefields", "otherself", "raid", "prologue", "mayor", AdminEvents.REMATCH);
    public static boolean onePlayer(String row) { return ONE_PLAYER.contains(row); }

    // ------------------------------------------------------------------
    // What asks first
    // ------------------------------------------------------------------

    /**
     * What pressing this would do that can't be undone, or null for a button that simply does it. {@code who} is the selected
     * player's name. The menu says it in red and waits for a yes; the server does as it is told.
     */
    public static @Nullable String warning(Action action, String argument, int value, String who) {
        return switch (action) {
            case EVENT_START -> started(argument, value, who);
            case EVENT_CANCEL -> switch (argument) {
                case "dragon", "dragon_moves", "inheritance" -> "The End's fight stops, and the End starts over: its checkpoint at Sylar and this world's win over him are forgotten. (Cancel all events stops the fight and keeps both.)";
                case "objectives" -> "Every Journal objective " + who + " has done is forgotten, with its rewards. They can earn them all again.";
                case "foretold" -> "Every painting still waiting is forgotten: those canvases will never come true.";
                case "rematch" -> "Every win " + who + " has had over a boss is forgotten.";
                case "turning" -> "The masts, Guynorman's plan and the Director's defeat are forgotten, and whatever is happening at Noonday stops.";
                case "meridian" -> "The new world's countdown stops, and who has found the readings is forgotten.";
                default -> null;
            };
            case CANCEL_ALL_EVENTS -> "Every world event, village incident, Company operation, fight and story scene on this server stops. Whoever is in one goes home, and Isaac's paintings still waiting never come true. How far the story has got stays.";
            case REMOVE_POWER -> who + " loses their power.";
            case RESET_PROGRESS -> who + " goes back to Power Level 1, and their Mastery to nothing.";
            case RESET_LOADOUT -> who + "'s ability keys go back to their defaults. How they had them set is lost.";
            case RESET_RANKS -> "Every move of " + who + "'s power goes back to Rank I.";
            case MIMIC_FORGET -> who + " forgets this power, and that they ever met anybody with it.";
            case RESET_FORMULA -> who + "'s Formula history is wiped: their tolerance, the wait between doses, and their place in the blood order.";
            case SHANTI_WORSEN -> who + "'s strain moves on. After its last stage their power is lost for good, if this server allows it.";
            case RESET_RELICS -> "Hiro's sword, the Haitian's necklace and the Ship's Compass can be found again. If the ones that came out still exist, there will be two.";
            case COMPLETE_OBJECTIVE -> "all".equals(argument) ? "Every open objective of " + who + "'s is marked done. They can only be opened again by forgetting all of them." : null;
            case NEW_POWER_CLEAR_ALL -> "For every player: no power is set, and nobody is marked. (Powers already asleep or awake in somebody stay.)";
            default -> null;
        };
    }

    /** What giving {@code who} a power {@code others} have already asks first. */
    public static String sharing(String who, String power, List<String> others) {
        return others.size() == 1 ? others.getFirst() + " has " + power + " already. " + who + " can have it too: then it is both of theirs, and either can lose it without the other. If only one of them should, move it instead."
                : Reborn.names(others) + " have " + power + " already. " + who + " can have it too: then it is all of theirs. If only one of them should, move it instead.";
    }
    /** What moving {@code who}'s power to {@code to} asks first. {@code loses}: what {@code to} has now, "" for nothing. */
    public static String moving(String who, boolean here, String power, boolean awake, String to, String loses, boolean shards) {
        return power + " leaves " + who + " and goes to " + to + ", " + (awake ? "awake" : "still asleep") + ". "
                + (loses.isEmpty() ? "" : to + " loses " + loses + ". ") + who + " gets another " + (here ? "at once" : "when they come back") + ". Everyone keeps their own Power Level."
                + (shards ? " If " + who + " carries the shards of the blade, they go with it." : "");
    }

    private static @Nullable String started(String row, int start, String who) {
        return switch (row + " " + start) {
            case "hole 7" -> "The End's island is eaten, block by block, with everything built on it. The island can be brought back; what was built on it can't.";
            case "towns 0" -> "Each village that was made into two towns becomes one again. It can't be split afterwards.";
            case "population 4" -> "The town nearest " + who + " stops being a town: its board and its statues come down, and what it remembers is lost.";
            case "mayor 5" -> "Every statue in the village nearest " + who + " comes down for good.";
            case "sylarstalk 2" -> "What Sylar knows of " + who + " is forgotten: their sightings, and a duel won or lost.";
            case "sylardrain 2" -> "That Sylar drained " + who + " is forgotten, so he may come for them again.";
            case "wayback 2" -> "This world forgets that anyone went back: the trip, and that it was won.";
            case "peter 1" -> "Peter is gone from this world, with his home, as if he had never been brought back.";
            case "claire 4" -> "Claire is gone from this world, as if Sylar had never taken her. A way back already won calls again.";
            case "objectives 1" -> "Every open objective of " + who + "'s is marked done. They can only be opened again by forgetting all of them.";
            case "lives 5" -> who + " goes home as the light sends them: their power, Levels and skills are gone. They keep their items.";
            case "builds 3" -> "A real crater and a real wreck are left near " + who + ".";
            case "newworld 12" -> "Volume One's story is over in this world for good, and everyone online who hasn't crossed falls into the new world at once. Their old power and ender chest stay behind.";
            case "newworld 0" -> who + " crosses for real: their power is taken, and the fall burns half the armor they wear and any radio. Undoing it gives back the power and the ender chest, not what burned.";
            case "meridian 4" -> "In a minute the flare hits the new world for everyone, whatever chapter they are in. What it burns and dries stays so. Stop the countdown before then, and nothing has happened.";
            case "newpowers 2" -> "What was drawn for " + who + " is forgotten, and they begin again.";
            case "reborn 2" -> "Chapter One goes back to its start for everyone: nobody has been met, and nothing has been done.";
            case "dungeon 4" -> "The freighter's blocks can be broken from now on, and its place and its wins are forgotten.";
            case "dungeon 20" -> "The tunnel's blocks can be broken from now on, and its place and its wins are forgotten.";
            case "dungeon 14" -> "The lighthouse's blocks can be broken from now on, and its place and its wins are forgotten.";
            default -> null;
        };
    }

    // ------------------------------------------------------------------
    // Writing the lists above
    // ------------------------------------------------------------------

    private static Line line(String id, int number, String title, String about, List<Scene> scenes, Place... places) { return new Line(id, number, title, about, true, scenes, List.of(places), List.of()); }
    /** A line that isn't a step on the way: it has no number and nothing to go to. */
    private static Line after(String id, String title, String about, Place... places) { return after(id, title, about, List.of(), places); }
    private static Line after(String id, String title, String about, List<Scene> scenes, Place... places) { return new Line(id, 0, title, about, false, scenes, List.of(places), List.of()); }
    private static Stop begins(String title, String tip) { return new Stop("", title, tip); }
    private static Stop stop(String id, String title, String tip) { return new Stop(id, title, tip); }
    private static Scene film(Cutscene c) { return new Scene(c.title, c, AdminEvents.SHOW, c.ordinal(), "Show", c.shows + "."); }
    private static Scene live(String title, String row, int start, String button, String tip) { return new Scene(title, null, row, start, button, tip); }
    private static Place row(String id, String row) { return named(id, "", row); }
    private static Place named(String id, String title, String row) { return new Place(id, title, row, List.of(), List.of(), null); }
    private static Place some(String id, String title, String row, Integer... starts) { return new Place(id, title, row, List.of(starts), List.of(), null); }
    /** Some of a row's buttons, with words of their own. */
    private static Place just(String id, String title, String about, String row, Integer... starts) { return new Place(id, title, row, List.of(starts), List.of(), about); }
    private static Place own(String id, String title) { return new Place(id, title, "", List.of(), List.of(), null); }
    private static Act act(String label, Action action, Needs needs, String tip) { return new Act(label, action, "", 0, needs, tip); }
}

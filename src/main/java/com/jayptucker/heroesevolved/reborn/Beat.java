package com.jayptucker.heroesevolved.reborn;

/**
 * Where Volume Two has got to: Chapter One, "Reborn" (docs/volume-two-chapter-one.md, "What the tracker says"), and from
 * {@link #SMOKE} Chapter Two, "Truth and Consequences" (docs/volume-two-chapter-two.md): one beat for the whole world, saved in {@link RebornData}, moved on by the scenes and asked for through {@link Reborn} by everything
 * else (the tracker, the objectives, the townspeople, the nights, the console).
 * <p>
 * {@link #lead} is what to do next in full, for when the panel is opened out; {@link #track} the few words of it always on screen, with the way to
 * {@link #to} under them. The first beat's lead depends on who reads it, so {@link Reborn#lead} words that one.
 * Nobody may name what is coming to the sun in any of it: that is found at the end (flare/FlareWatch).
 */
public enum Beat {
    /** From the fall to the kitchen table: the town, his door, and everyone who fell together. */
    TOWN("On the way to the town", "", "Find the white dome", Spot.LAB),
    PATCHED("Patched up", "Lily will show you round. She's waiting outside.", "Lily is waiting outside", Spot.LAB),
    TOUR("Lily's tour", "One more shop, she says. PETRELLI & BENNET.", "Follow Lily round the town", Spot.LILY),
    GIRDERS("Out of town", "Peter said to lay low. There's a barn in the wheat, past the last lamp.", "The barn in the wheat", Spot.BARN),
    BARN("The first night in the barn", "Stay out of sight. Peter will come when Lily is safely home.", "Stay out of sight at the barn", Spot.BARN),
    LOW("Laying low", "It came back for one of you, and yours isn't finished either. Lay low until people stop talking.", "Lay low until people stop talking", Spot.BARN),
    SHOP("Peter's shop is open again", "Peter's shop is open again. Walk, don't run.", "See Peter at his shop", Spot.SHOP),
    VISITED("After the first visit", "One of them warned you, and the rest knew your name. One dropped a button from a ship, the Halcyon Drift. Tell Peter.",
            "Tell Peter about the Halcyon Drift", Spot.SHOP),
    CALL("Guynorman's call", "Guynorman is calling. It's Lily. Get to the lab.", "Get to the lab", Spot.LAB),
    TRACKER("Following the tracker", "It's in the lining of her bag. Follow it.", "Follow the tracker", Spot.NONE),
    SHIP("At the ship", "The tall one outside won't fight. Talk to him.", "Talk to the tall one outside", Spot.NONE),
    ABOARD("Aboard", "Lily is on this ship.", "Find Lily", Spot.NONE),
    GLASS("The Navigator beaten", "There are people behind that glass, and they're alive. Get them out.", "Get them out of the glass", Spot.NONE),
    FAR("The tracker again", "It's beeping somewhere else, a long way off. The survey men call it Noonday. Tell Guynorman first: he'll want to know where they've taken her.",
            "Tell Guynorman where they've taken her", Spot.LAB),
    NOONDAY("On the way to Noonday", "She's at Noonday, and you have the pass. Follow the tracker.", "Follow the tracker to Noonday", Spot.NONE),
    HALL("Under Noonday", "One locked room, right at the bottom. You have the pass.", "The locked room at the bottom", Spot.NONE),
    RUN("The run", "She's at the top of the tower. Go.", "The top of the tower. Go", Spot.NONE),
    AFTER("After the door", "Somebody has to tell Guynorman.", "Tell Guynorman", Spot.LAB),
    DONE("The note on his door", "Guynorman is out looking for her. There are rooms under his lab, and his notebook doesn't say how to get down to them. Chapter One ends here.", "", Spot.NONE),
    /** Chapter Two, the first morning after they told Peter ({@link Smoke}). */
    SMOKE("Peter's lamp", "Peter has the lamp lit in his window, and it's broad daylight. Go and see him.", "See Peter at his shop", Spot.SHOP),
    FALL("Where it came down", "Something came down in the night, past the ridge. Just the one light. The trees are still smoking. Go and see what it is.", "Follow the smoke", Spot.CRASH),
    CLAIRE("Claire", "It's Claire. Take her to Peter. The hilt opens his door from anywhere, so it will open it from the middle of a wood. Or you can walk her home.",
            "Take Claire to Peter", Spot.SHOP),
    HOME("Claire is home", "Claire is home, and her hand needs stitches. There's only one man in town who can do it, and his lamp is lit again. Take her to him. He'll want to know where Lily is.",
            "Take Claire to Guynorman", Spot.LAB),
    QUIET("Thrown out", "Guynorman threw all of you out and bolted his door, and there's hammering in there all night. Give him time. Peter is on his bench at dusk, if you'd sooner not be by yourselves.",
            "Give Guynorman time", Spot.SHOP),
    DOWN("It has gone quiet", "The hammering has stopped, and Guynorman's front door is standing open. Somebody ought to look in on him.", "Look in on Guynorman", Spot.LAB),
    PLAN("What he left", "Guynorman isn't down there. Whatever got up out of that chair was too big for the ladder, so it went out through the wall. He left clocks in rows, and a drawing of the two who could stop it. Peter wants everybody near the shop tonight.",
            "Stay near Peter's tonight", Spot.SHOP),
    NIGHT("He comes to town", "Guynorman is going from door to door, asking for Lily. You can't stop him. Get people out of their beds and over to Peter's before he gets to them. In his head it is always a few minutes to six.",
            "Get people to Peter's", Spot.SHOP),
    TAKEN("Somebody is missing", "He has gone home for his supper, and nobody died. But when the lamps came on again there was one of you nobody could find. Peter saw a second light going round in the night, slowly, and the wrong way. There's no sea for two hundred miles.",
            "Follow the second light", Spot.LIGHT),
    MORNING("It's morning", "There were nine others down there. They've been up on the board in the town hall for years. See them home.", "See them home", Spot.SHOP),
    COUNTED("Everybody is counted", "All nine of them are home, and somebody has taken their faces down off the board. Peter has had his reading glasses on ever since. There was a second page.", "See Peter about the second page", Spot.SHOP),
    MASTS("Turning the masts", "The Bureau's relay stations listen to the sun. Turned round, they push, and Guynorman's page wants three of them. Fill the socket at a mast's foot with Forge Energy, and then use your powers there until its light goes up. Peter marks the nearest one.",
            "Turn the Bureau's masts", Spot.MAST),
    KITE("He has come for the light", "Guynorman has hold of the third light, and he is winding it in. He thinks she's on the end of it. Hit him while his hands are full, or pull it back with your powers at the mast's foot, until he lets go for good.",
            "Make him let go of the light", Spot.MAST),
    FOLLOWS("Where the light goes", "All three masts are pushing, and their lights come down in one place. Guynorman has gone after them, on foot. Peter wants everybody at the shop.", "See Peter before you go", Spot.SHOP),
    NOON("The last night", "The three lights come down on the big mirror at Noonday, and Guynorman has got his arm round them. Aurora and Sunborn have to put a shield up over the whole Earth from the balcony outside Lily's door. Everybody else has to keep him off them.",
            "Go to Noonday, all of you", Spot.NOON),
    WORN("Worn out", "It held for about as long as a breath. The flare has slid back, and Aurora and Sunborn have nothing left. Guynorman is asleep in Peter's barn, with the shard out of him. Theresa is making supper there tonight, for everybody.",
            "Supper in Peter's barn, tonight", Spot.BARN),
    MENDING("Mending him", "Guynorman is asleep in the barn, and Theresa sits with him. Peter has set about mending him with what a man called Suresh taught him a long time ago. The flare has stopped where it slid back to. Chapter Two ends here.", "", Spot.NONE);

    /** The last beat that can be played so far: past it the story has nowhere to go, so nothing waits for it. */
    public static final Beat BUILT = MENDING;

    /** Where the tracker points: a place in the first town, to Lily wherever she is ({@link Tour}), to where the light came down ({@link CrashSite}), to the lighthouse, to the mast that is next ({@link SecondPage}), or to Noonday. */
    public enum Spot { NONE, LAB, SHOP, BARN, LILY, CRASH, LIGHT, MAST, NOON }

    /** How the console names it. */
    public final String says;
    public final String lead, track;
    public final Spot to;

    Beat(String says, String lead, String track, Spot to) {
        this.says = says;
        this.lead = lead;
        this.track = track;
        this.to = to;
    }

    public String id() { return name().toLowerCase(java.util.Locale.ROOT); }
    public static Beat byId(String id) {
        for (Beat b : values()) if (b.id().equals(id)) return b;
        return TOWN;
    }
    public boolean from(Beat other) { return ordinal() >= other.ordinal(); }
    public boolean before(Beat other) { return ordinal() < other.ordinal(); }
    /** The chapter of the volume it is in: 1 or 2. */
    public int chapter() { return before(SMOKE) ? 1 : 2; }
    /** The beat {@code by} further on, or back. */
    Beat step(int by) { return values()[Math.clamp(ordinal() + by, 0, values().length - 1)]; }
}

package com.jayptucker.heroesevolved.cutscene;

import org.jetbrains.annotations.Nullable;

/**
 * The story's cutscenes, as the admin console knows them ({@link Cutscenes}): each can be played for one player on its
 * own, and each can be switched off for the server, when what the scene does to the story still happens without it.
 */
public enum Cutscene {
    LAST_DAY("lastday", "The Last Day's ending", "Peter holds the blast, and everyone is knocked out", "straight to the pods and the title"),
    WAKE("wake", "Sylar steps into the stopped second", "he breaks loose, draws the sword out of Peter and turns on them", "he turns on everyone at once"),
    BUTTERFLY("butterfly", "The butterfly effect", "the later self's \"NO!\" that teaches Sylar to travel", "he is gone at once, knowing how"),
    THEFT("theft", "Claire taken", "Sylar folds into the Last Day and takes her", "she is gone at once"),
    DEATH("death", "Sylar's death", "the last cut, Peter and Claire, the black hole", "no film: he opens the hole at once, seen in your own eyes"),
    UNDONE("undone", "The ending that is undone", "he throws everyone and goes off like a bomb, and the Space-Time owner stops time, goes back and stabs him from behind (before his death, so not without it)",
            "his death begins at the last cut, with none of it"),
    SPACE("space", "Adrift in space", "the powers strike the sun, and the rift", "dark until the new world is ready"),
    LOADING("loading", "The loading fall", "the new world's loading screen: a blurred sky, your arms before you and the wind, then a blink and you see clearly (before the fall, so not without it)", "a plain screen while it loads"),
    FALL("fall", "The fall to the new world", "eyes open in the sky, the fall, the strike", "you come round on the ground where you would have landed"),
    VOLUME("volume", "Volume Two: \"Powerless\"", "the volume's title on the ground, you in your crater, and the chapter's before the flaring sun (after the fall, so not without it)",
            "you come round as soon as you have struck"),
    THRONE("throne", "\"They're here\"", "after the title, somewhere else: an Endborn runs to the First in its throne room with the news (after the fall, so not without it)", "you come round after the title"),
    PLUNGE("plunge", "Dragged into the End portal", "something under it hauls everyone in, and they fall through space", "the portal only opens, and they step in"),
    GREETING("greeting", "The Dragon speaks", "spat out over the island, and what it says before the fight", "the fight begins as they come down"),
    CAST_OFF("castoff", "Thrown off the End", "everyone is out of lives: the Dragon lands before them on their knees and beats them off the island", "they are home at once"),
    REVEAL("reveal", "\"You should have seen your faces.\"", "the Dragon falls, it laughs, and Sylar stands up out of it and tells everyone who he is, with the fight on hold for all of them",
            "the same in your own eyes, and still nobody fights until he is done"),
    CHAPTER_THREE("chapterthree", "Chapter Three: \"103 Years Ago...\"", "the volume's title on the street and the chapter's before the held blast, as they land in the stopped second (once for each player)",
            "they land, and the moment runs on at once"),
    CHAPTER_FOUR("chapterfour", "Chapter Four: \"Fight or Flight\"", "the volume's title on the Ossuary's floor, Claire in her cage, and the chapter's before the Wither (only with her in the fight, once for each player)",
            "it drops onto the dais as they come in"),
    STEEL("steel", "\"That's the only one that's coming\"", "on his kitchen table Guynorman takes what he can of Hiro's sword out of whoever it broke in, and somebody's face is in it", "he does it in the talk at his table, as he says so"),
    GIRDERS("girders", "\"NO!\"", "the load of girders comes down in the first town, and one of them gets Lily out from under it", "the iron is down and she is safe, all at once"),
    LEAVING("leaving", "Out of town", "Peter turns the street's eyes on himself, and everyone runs for his barn", "they are at the barn, and it is dusk"),
    TRACKER("tracker", "The tracker", "two hands meet over Guynorman's table, and Aurora and Sunborn go off through his wall", "the hole is in the wall, and both are awake, all at once"),
    GLASS("glass", "Behind the glass", "the last door on the Halcyon Drift opens, and Lily is lifted out of a pod and folded away", "she is gone, and the Navigator is on them at once"),
    HALL("hall", "Under Noonday", "what somebody left on the table in the locked hall, whose shadow is in the sun, and the First", "every lamp in the building is out, and Lily is at the top of the tower"),
    DOOR("door", "The door that shuts from the inside", "Lily shuts the reactor's door behind her, the tower goes up, Chapter Two's title, and then the sky over it", "the door is shut, the reactor room is gone, and one of them has her scarf"),
    FELT("felt", "\"One of them knows\"", "the first new power has woken: the First and its guards feel it, and they come that same night (once for the world, before Tomas)",
            "they come that night all the same, with only Tomas before them"),
    REUNION("reunion", "The bell", "Claire comes in at Peter's door, by the hilt's own door or on foot, forty-one years late", "she is home, and so are they, at once"),
    SUPPER("supper", "\"Get out of my house!\"", "what Guynorman does when he has been told about Lily, and his nine clocks, heard from the street", "they are in the street, and his door is bolted, at once"),
    NIGHT("night", "\"Is she in?\"", "three in the morning: the lamps go out all down main street, and somebody knocks at the door under the last of them", "the street is dark and he is already at Peter's door"),
    SIX("six", "\"She'll be home.\"", "the bell has struck six: Guynorman goes home for his supper, and the lamps come on again with one of them missing", "he is gone and it is dawn, at once"),
    MORNING("morning", "It's morning", "the lamp is out, and the lighthouse's keeper finds the glass by feel and sits down at it", "he is gone, and what he kept is on the floor, at once"),
    COUNTED("counted", "The nine of them", "outside Peter's shop in the morning, the nine from under the lighthouse are counted in, one drawing at a time", "they are all home, at once"),
    NINE_FIFTEEN("ninefifteen", "Nine-fifteen", "outside the tunnel, Hugh hears the 9:14 arrive, and who was on it comes out of the dust", "it has arrived and they are all out, at once"),
    KITE("kite", "\"Come down, love.\"", "the third mast's light goes up, and Guynorman winds it in like the string of a kite, with nobody on the end of it", "he is at the mast already, and fights for its light"),
    GOES("goes", "\"You're over there.\"", "he has let go of the light, and he sees where it comes down", "he is gone after it, at once"),
    PULLS("pulls", "\"Up you get. Home.\"", "midnight at Noonday: Guynorman is asleep on the tower with his arm round Lily's light, and he wakes and pulls", "he is in the yard already, and the shield is waiting for them"),
    CLIMBS("climbs", "\"Not that way\"", "the arm walks him to the tower on its fingers and goes up it, with him hanging from it", "he is on the balcony already, on the light"),
    HOLDS("holds", "\"I had supper on\"", "at Lily's door Worldwalking takes the shard out of him; and the shield goes all the way round the Earth, and doesn't hold", "it is over, and they are on their knees, at once"),
    MENDS("mends", "What he held", "supper on the floor of Peter's barn, round somebody who is asleep; and that night Peter, alone, with the last page and a gap in it", "supper is over and it is the morning after, at once");

    /** Its name in commands and the config file. */
    public final String id;
    public final String title, shows, off;

    Cutscene(String id, String title, String shows, String off) {
        this.id = id;
        this.title = title;
        this.shows = shows;
        this.off = off;
    }

    public static @Nullable Cutscene find(String id) {
        for (Cutscene c : values()) if (c.id.equals(id)) return c;
        return null;
    }
}

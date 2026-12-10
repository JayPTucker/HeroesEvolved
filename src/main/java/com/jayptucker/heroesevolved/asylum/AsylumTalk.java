package com.jayptucker.heroesevolved.asylum;

import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import net.minecraft.network.chat.Component;

import static com.jayptucker.heroesevolved.story.dialogue.Dialogue.option;

/**
 * What is said in the Asylum, in the dialogue box: Hiro (who waits for the fallen and won't pass a trial for them), the
 * one in black (who asks the Riddle), and the two guides at the Two Doors, the one in white and the one in black, one of
 * whom always lies. Every line and every riddle is our own.
 */
final class AsylumTalk {
    private AsylumTalk() {}

    static Dialogue.Script greeting() {
        return new Dialogue.Script()
                .narrate(Component.literal("White stone, cool air, no wounds. A man in glasses is watching you as if he has been waiting a long time."))
                .say("There you are. Breathe. You're not dead. Not exactly.")
                .say("When your last chance ran out, your power went off inside you, all of it at once. Everyone who fought beside you felt it. Then it brought you here.")
                .ask("You'll have questions.", null,
                        option("Where am I?", s -> s.say("Between. People call it the Asylum. Those who burn too bright come here to cool down.")),
                        option("Who are you?", s -> s.say("Hiro. I bend time a little, and I turn up where I'm needed. Today that's here.")),
                        option("Did we win?", s -> s.say("I don't know yet. Nobody here gets to watch. That is one of the rules.")))
                .say("There is a way back, but it isn't given. Eight trials, one behind each veil. Whatever made this place wants to know if you're worth sending home.")
                .say("I can't pass them for you. That rule isn't mine either. I can tell you what I've seen others do.")
                .say("And the hard part. Whatever woke in you won't come home with you. No power, no level, no training. You go back as you were before it found you.")
                .say("What you carry, you keep. Things are simpler than people.")
                .say("The first veil is open. Listen in the next room. I'll be close.");
    }

    /** Hiro's help for trial {@code room} (1 the Bells .. 8 the Two Doors). */
    static Dialogue.Script hint(int room) {
        Dialogue.Script s = new Dialogue.Script();
        return switch (room) {
            case 1 -> s.say("The bells play a tune. Ring it back the same way, and they'll play it again with more to it. Three times.")
                    .say("Each time they play faster. Lose your place and they play the same tune again once you're still.");
            case 2 -> s.say("Turn round. The wall behind you shows how the lamps should be.")
                    .say("But none of these levers keeps to itself. Each flips its own lamp and the ones either side. Think before you pull.");
            case 3 -> s.say("When you reach the edge, a light will run across that floor once. It doesn't wait, and it doesn't leave a trail for long.")
                    .say("Only the stones it touched will hold you. Step wrong and you'll be back at the edge to watch it run again.");
            case 4 -> s.say("There's no floor between here and the far side. Just those stones.")
                    .say("Run at the long ones. If you fall, the dark lets go of you back here. It's never killed anyone. It only feels like it might.");
            case 5 -> s.say("Four plates, all held down at once. The chest is one weight short.")
                    .say("You aren't. Put down something you carry. The room gives back what isn't its own.");
            case 6 -> s.say("Nobody has ever seen their way through that one. Once you're inside, you won't see much at all.")
                    .say("Keep a hand on one wall and follow it. It's slow. It works.");
            case 7 -> s.say("He has a question for you. Go and let him ask it.")
                    .say("If you're wrong he makes you wait, and then he asks something else. Listen to every word. They mean what they say.");
            default -> s.say("Two of them and two doors. One of them always tells the truth and the other never does.")
                    .say("Don't trust the robes. Here an angel lies as easily as a devil. You get one question between them. Ask it well.");
        };
    }

    static Dialogue.Script farewell() {
        return new Dialogue.Script()
                .say("You made it. All eight. Not everyone does.")
                .say("Your friends are still out there. They saw the light you made. People will talk about it.")
                .say("Out there you start again with only what you carry. Maybe something wakes in you again someday. It has a way of doing that.")
                .say("Step into the light when you're ready. I'll stay for the next one.");
    }

    /** One of the guides, before their trial is reached. */
    static Dialogue.Script notYet(boolean white) {
        return new Dialogue.Script().say(white ? "Not yet. Your question is waiting further on." : "Not yet. I'll have something to ask you when you get to me.");
    }

    /** One of the guides, once the player is through. */
    static Dialogue.Script after(boolean white) {
        return new Dialogue.Script().say(white ? "Go on. He's waiting for you by the light." : "You chose well. Or you were lucky. Go on.");
    }

    /**
     * A guide at the Two Doors: one question between the two of them. {@code asked} runs as a question is put (not when
     * the player says "nothing yet"). The pale door is the west one in a quartz frame, the dark door the east one in
     * blackstone.
     */
    static Dialogue.Script guide(boolean white, AsylumData.Stay stay, Runnable asked) {
        Dialogue.Script s = new Dialogue.Script();
        s.say(white ? "Ask, and I will answer. I answer everyone the same way." : "One question. Make it a good one. I've heard all the bad ones.");
        if (stay.asked) return s.say(white ? "You have had your question. The doors are waiting." : "You've had your question. Choose.");
        boolean lies = white == stay.whiteLies;
        String right = stay.westRight ? "the pale door" : "the dark door", wrong = stay.westRight ? "the dark door" : "the pale door";
        return s.ask("What will you ask?", null,
                option("Which door leads back?", q -> q.then(asked).say("It's " + (lies ? wrong : right) + ".")),
                option("Which door would the other one say leads back?", q -> q.then(asked).say("They would tell you " + wrong + ".")),
                option("Do you always tell the truth?", q -> q.then(asked).say(white ? "Always." : "Every time.")),
                option("Nothing yet.", q -> q.say(white ? "Then think. I'll be here." : "Take your time. I have all of it.")));
    }

    // ------------------------------------------------------------------
    // The Riddle
    // ------------------------------------------------------------------

    /** A riddle: what he says, the four answers offered, and which of them is right. */
    private record Riddle(String asks, String[] answers, int right) {}

    private static final Riddle[] ASKED = {
            new Riddle("Every one of me you make, you leave behind you. You laid a line of me all the way here.",
                    new String[] {"Echoes", "Footsteps", "Memories", "Shadows"}, 1),
            new Riddle("I can be broken without a touch, kept without a hand, and given without letting go of anything.",
                    new String[] {"A window", "Silence", "A promise", "A record"}, 2),
            new Riddle("I have a bed I never sleep in and a mouth I never feed. I am always leaving, and never gone.",
                    new String[] {"A river", "A road", "The wind", "A clock"}, 0),
            new Riddle("I am always on my way and I never arrive. The moment I'm here, I go by another name.",
                    new String[] {"The horizon", "Morning", "A letter", "Tomorrow"}, 3),
            new Riddle("I'm yours only until you share me. Once you do, I belong to everyone.",
                    new String[] {"A name", "A coin", "A secret", "A power"}, 2),
            new Riddle("I fill a room and take up none of it. I came through every veil with you, and nobody had to open one for me.",
                    new String[] {"Fear", "Light", "Air", "Sound"}, 1),
            new Riddle("Pour more of me into a room and you see less of it. You walked through me a moment ago.",
                    new String[] {"Smoke", "Water", "Darkness", "Doubt"}, 2),
    };

    /** How many riddles the one in black has; a wrong answer moves him on to the next. */
    static final int RIDDLES = ASKED.length;

    /** Which of riddle {@code which}'s answers is right (0 up), for tests and previews. */
    static int answer(int which) { return ASKED[Math.floorMod(which, RIDDLES)].right(); }

    /** The one in black asks riddle {@code which}: {@code right} or {@code wrong} runs with the player's answer. */
    static Dialogue.Script riddle(int which, Runnable right, Runnable wrong) {
        Riddle r = ASKED[Math.floorMod(which, RIDDLES)];
        Dialogue.Option[] options = new Dialogue.Option[r.answers().length];
        for (int i = 0; i < options.length; i++) {
            boolean yes = i == r.right();
            options[i] = option(r.answers()[i], q -> {
                if (yes) q.then(right).say("Yes.").say("Go on, then. I'll be at the doors before you are.");
                else q.then(wrong).say("No.").say("Sit with being wrong a while. Then come back, and I'll ask you something else.");
            });
        }
        return new Dialogue.Script()
                .say("Before the doors, a question. Answer it and I'll let you by. Answer it wrong and you wait.")
                .ask(r.asks(), null, options);
    }

    /** The one in black, still making them wait after a wrong answer. */
    static Dialogue.Script riddleWait() {
        return new Dialogue.Script().say("Not yet. You haven't finished being wrong.");
    }
}

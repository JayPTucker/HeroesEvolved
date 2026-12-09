package com.jayptucker.heroesevolved.company;

import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import net.minecraft.network.chat.Component;

/**
 * What the Company doctor says through the bars to a captured player ({@link Camp}, capture/Capture). He is polite
 * and certain: their gift is a sickness, and he is about to cure it. The replies change his next line, not what
 * happens: at five minutes the injection goes in, unless they are out by then.
 */
final class CampDoctor {
    private CampDoctor() {}

    static Dialogue.Script talk(Camp camp) {
        int minutes = Math.max(1, Math.round((Camp.INJECT_AT - camp.heldFor()) / 1200F));
        return new Dialogue.Script()
                .say("Awake. Good. Don't pull at the cuffs, you'll only open your wrists.")
                .say("I've read your file. All of it. What you can do, and what you've done with it.")
                .ask("Do you know what you are?", null,
                        Dialogue.option("A person.", s -> s.say("A person carrying something that should never have woken up. We're going to put it back to sleep.")),
                        Dialogue.option("Let me out of here.", s -> s.say("Soon. Once you're well. Not one minute before.")),
                        Dialogue.option("Say nothing.", s -> s.say("The quiet ones are always easier. Thank you.")))
                .say("Those disgusting abilities of yours are a disease. A disease can be treated.")
                .say("You will be fixed soon. " + (minutes == 1 ? "A minute" : minutes + " minutes") + ", give or take. Then you can go home and be ordinary.")
                .narrate(Component.literal("He taps a syringe against the bars. Something dark turns over inside it."))
                .say("Rest. I'll be back with this.");
    }
}

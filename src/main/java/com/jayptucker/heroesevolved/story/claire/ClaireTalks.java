package com.jayptucker.heroesevolved.story.claire;

import com.jayptucker.heroesevolved.gifted.GuardianDown;
import com.jayptucker.heroesevolved.story.companion.CompanionEntity;
import com.jayptucker.heroesevolved.story.companion.PeterData;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;

/**
 * What Claire says at home, in the dialogue box (docs/time-travel-plan.md, "Claire's lines"). Anyone gets a hello; the
 * players who freed her and their allies get the full talk: how she is, how she ended up in the cage, Peter (as his
 * fate went), what Sylar told her (the Dragon he has fed the Eclipse's light, his savings), whether anyone can go back
 * again, how to open the End (the Journal's steps say the same), and the orders. She never types out a number a server
 * can change: the portal wants "strong" gifts, not a level.
 */
public final class ClaireTalks {
    /** Her typing blips: a little higher than Peter's. */
    public static final int VOICE = 112;

    private ClaireTalks() {}

    public static void open(ServerPlayer player, CompanionEntity claire) {
        if (Dialogue.of(player) != null) return;
        Component name = Component.literal(claire.role().display).withStyle(claire.role().color);
        Dialogue.Script s = new Dialogue.Script();
        if (GuardianDown.down(claire) || claire.landing() > 0) {
            s.narrate(Component.translatable("companion.heroesevolved.claire.mending"));
        } else if (!claire.answers(player)) {
            s.say("Hi. Claire.", () -> claire.getLookControl().setLookAt(player))
                    .say("Sorry. I'm still getting used to people. The ones who got me out of there are the ones to ask.");
        } else {
            menu(s, player, claire, true);
        }
        Dialogue.start(player, claire, name, VOICE, s, null);
    }

    private static void menu(Dialogue.Script s, ServerPlayer player, CompanionEntity claire, boolean first) {
        List<Dialogue.Option> options = new ArrayList<>();
        options.add(Dialogue.option("How are you?", t -> menu(t
                .say("I heal. That was the problem. It never had to stop."), player, claire, false)));
        options.add(Dialogue.option("How did you end up there?", t -> menu(t
                .say("Dad had his arms round me. I was screaming at Peter through that hole in the air, and nothing was moving.")
                .say("Then there was a man in a good coat in front of me, smiling, with his hand on my shoulder. And then there were bones.")
                .say("He cut his way out through a second somebody was holding still, so it never closed. I had Dad's radio. I shoved it in the gap and it screamed till your side broke."), player, claire, false)));
        options.add(Dialogue.option("There's a refuge out there with your name all over it.", t -> menu(echoes(t), player, claire, false)));
        options.add(Dialogue.option("Peter...", t -> menu(peter(t, player), player, claire, false)));
        options.add(Dialogue.option("What did Sylar tell you?", t -> menu(sylar(t), player, claire, false)));
        // The road ahead, both ways, under one reply: nine at the top dropped the connection (December 20, 2026).
        options.add(Dialogue.option("Where do we go from here?", t -> ahead(t, player, claire)));
        options.add(Dialogue.option("I need you to do something.", t -> orders(t, player, claire)));
        options.add(Dialogue.option("Goodbye.", t -> t.say("Go on. I'll still be here. That's sort of my thing.")));
        s.ask(first ? greeting(player, claire) : "Anything else?", () -> claire.getLookControl().setLookAt(player), options.toArray(Dialogue.Option[]::new));
    }

    private static String greeting(ServerPlayer player, CompanionEntity claire) {
        // Woken by the talk: she was asleep in her bed. A broken bed: she asks for another.
        if (claire.wokeNow()) return "Mm. I'm up. I don't need much sleep. Old habit. What is it?";
        if (claire.order() == CompanionEntity.Order.HOME && claire.bedLost() && claire.bed() == null)
            return "Somebody broke my bed. If there's another one going, show me?";
        if (claire.order() == CompanionEntity.Order.FOLLOW && claire.keepsHome())
            return "Waiting here till I can catch up with them. I'm good at waiting. What do you need?";
        return switch (claire.order()) {
            case FOLLOW -> player.getUUID().equals(claire.leader()) ? "Right here. What do you need?" : "I'm with someone else right now. But go ahead.";
            case WAIT -> "Still waiting where you left me. What is it?";
            case HOME -> "Hey. It's good to see someone who isn't made of bone.";
        };
    }

    /**
     * Peter, as his fate on the way back went. The last she saw of him was the sword going in, through the breach, a
     * moment before Sylar's hand was on her: for her that was days ago.
     */
    public static Dialogue.Script peter(Dialogue.Script t, ServerPlayer player) {
        // The black hole took him, with whoever was in the End; she wasn't there.
        if (PeterData.get(player.getServer()).crossed())
            return t.say("He went into that thing after the others. Of course he did.")
                    .say("Fire, falls, a cage made of bones. I've come back from everything. I don't know how to come back from him not being here.")
                    .say("But he's Peter, and he's terrible at staying dead. So I'll wait.");
        return switch (PeterData.get(player.getServer()).fate()) {
            case TAKEN -> t.say("Peter's alive? He's here?")
                    .say("The last thing I saw before the cage was that sword going into him.")
                    .say("He drew me. Of course he did. He always found a way to be where I needed him.");
            case LEFT -> t.say("He drew this?")
                    .say("The last thing I saw before the cage was that sword going into him. For me that was days ago. For you it's a hundred years.")
                    .say("He knew where I'd be, and he spent the last minute he had telling you.");
            case NONE -> t.say("The last thing I saw before the cage was Sylar's sword going into Peter. Don't tell me what happened after. Not yet.");
        };
    }

    /**
     * The years she never lived (December 19, 2026: Sylar took her out of the Last Day): the Claire who woke in Pod 14 and
     * kept her days at the refuge is an echo, and her books won't stay (ClaireEchoes).
     */
    public static Dialogue.Script echoes(Dialogue.Script t) {
        return t.say("I've heard. A girl with my name who woke up in Pod 14, and counted her days on the walls up there for years.")
                .say("That was going to be me. Then he put his hand on my shoulder, and she never happened.")
                .say("Her books won't even stay. The words come off the page, like they know they aren't supposed to be here.");
    }

    /** Sylar's visits, and the Dragon he has fed. */
    public static Dialogue.Script sylar(Dialogue.Script t) {
        return t.say("He came to look at me, the way you check on a pot. He liked to talk.")
                .say("There's something out past the edge of the world. A dragon. Every time the sun goes dark, he pours the light into it. Years of it.")
                .say("He calls it his savings.");
    }

    /** The way back is spent; the Dragon is the only way. */
    public static Dialogue.Script back(Dialogue.Script t) {
        return t.say("Not with that sword. Not anymore. You used up whatever it had left holding that night still.")
                .say("The only way anyone gets that back is the dragon. Kill it, and everything he poured in comes loose.");
    }

    /** How the End opens: the steps the Journal keeps. */
    public static Dialogue.Script end(Dialogue.Script t) {
        return t.say("There's an old fortress under the ground. Throw an eye of ender and follow it.")
                .say("Fill the frame. Twelve eyes. It still won't open: it wants gifts. Four of you, strong ones, one on each side, giving everything.")
                .say("And one of the four has to be whoever bends time. It won't take the rest of you without them.");
    }

    /** Where do we go from here: back (the way back is spent) or on (the End). */
    private static void ahead(Dialogue.Script t, ServerPlayer player, CompanionEntity claire) {
        t.ask("Forward or back?", null,
                Dialogue.option("Can we go back again?", u -> menu(back(u), player, claire, false)),
                Dialogue.option("How do we get to the End?", u -> menu(end(u), player, claire, false)),
                Dialogue.option("Never mind.", u -> menu(u, player, claire, false)));
    }

    private static void orders(Dialogue.Script t, ServerPlayer player, CompanionEntity claire) {
        List<Dialogue.Option> options = new ArrayList<>();
        options.add(Dialogue.option("Follow me.", u -> u.say("Lead the way.", () -> claire.follow(player))));
        options.add(Dialogue.option("Wait here.", u -> u.say("I'm good at waiting.", claire::waitHere)));
        options.add(Dialogue.option("Go home.", u -> u.say(claire.bed() != null ? "Back to my bed, then." : "I'll go back to where I landed.", claire::goHome)));
        BlockPos bed = claire.bedNear(player.position());
        if (bed != null) options.add(Dialogue.option("This bed is yours.", u -> u
                .say("A real bed. Not a cot, not a cage.", () -> claire.claimBed(bed))
                .say("Thank you. I'll keep this place safe.")));
        options.add(Dialogue.option("Never mind.", u -> menu(u, player, claire, false)));
        t.ask("What do you need?", null, options.toArray(Dialogue.Option[]::new));
    }
}

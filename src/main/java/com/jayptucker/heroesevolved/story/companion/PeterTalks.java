package com.jayptucker.heroesevolved.story.companion;

import com.jayptucker.heroesevolved.gifted.GuardianDown;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;

/**
 * What Peter says at home, like a townsperson in a big RPG: right-click him at any time and the dialogue box opens
 * (never chat). Anyone gets a hello. The allies who helped him ({@link CompanionEntity#answers}) get the full talk: how
 * he is, that night, whether he still thinks they shouldn't have brought him, Claire (the drawing: the bone room and
 * the second page), and the orders (<b>Follow me</b>, <b>Wait here</b>, <b>Go home</b>, and <b>This bed is yours</b> with a
 * bed near). The lines are our own (docs/volume-one/way-back-plan.md, "Peter's lines").
 */
public final class PeterTalks {
    /** Peter's typing blips, as on the street. */
    static final int VOICE = 95;

    private PeterTalks() {}

    /** {@code player} right-clicked him. */
    public static void open(ServerPlayer player, CompanionEntity peter) {
        if (Dialogue.of(player) != null) return;
        Component name = Component.literal(peter.role().display).withStyle(peter.role().color);
        Dialogue.Script s = new Dialogue.Script();
        if (GuardianDown.down(peter) || peter.landing() > 0) {
            s.narrate(Component.translatable("companion.heroesevolved.peter.mending"));
        } else if (!peter.answers(player)) {
            s.say("Hey. I'm Peter.", () -> peter.getLookControl().setLookAt(player))
                    .say("Sorry, I don't really know anyone here yet. The people who brought me do. Ask them.");
        } else {
            menu(s, player, peter, true);
        }
        Dialogue.start(player, peter, name, VOICE, s, null);
    }

    /** The things to ask him, again after every answer until Goodbye. */
    private static void menu(Dialogue.Script s, ServerPlayer player, CompanionEntity peter, boolean first) {
        List<Dialogue.Option> options = new ArrayList<>();
        options.add(Dialogue.option("How are you holding up?", t -> menu(t
                .say("Sore. Stitched. Alive, which I wasn't supposed to be.")
                .say("Every time I close my eyes I'm back on that street."), player, peter, false)));
        options.add(Dialogue.option("What happened to you that night?", t -> menu(t
                .say("I tried to hold all of it back. The light, the dust. For a few seconds I thought I could.")
                .say("Then I felt the blade. Next thing I knew, you were standing over me."), player, peter, false)));
        options.add(Dialogue.option("Do you still think we shouldn't have brought you?", t -> menu(t
                .say("Ask me in a year. If the world's still here, maybe you were right."), player, peter, false)));
        options.add(Dialogue.option("Tell me about Claire.", t -> claire(t, player, peter)));
        options.add(Dialogue.option("How do you fight?", t -> menu(t
                .say("With whatever the people beside me have. I feel a power the way you'd hear a song, and then it's mine for a while.")
                .say("If yours suits the fight, I'll take yours. You'll see the thread between us when I do.")
                .say("I kept a few of my own from that night: the throw, flying, lightning. And Claire's. I picked hers up a long time ago. It's why the blade didn't finish me.")
                .say("So if you're hurt, I'll close it. Not as well as she does."), player, peter, false)));
        options.add(Dialogue.option("I need you to do something.", t -> orders(t, player, peter)));
        options.add(Dialogue.option("Goodbye.", t -> t.say("I'll keep this place safe.")));
        String ask = first ? greeting(player, peter) : "Anything else?";
        s.ask(ask, () -> peter.getLookControl().setLookAt(player), options.toArray(Dialogue.Option[]::new));
    }

    private static String greeting(ServerPlayer player, CompanionEntity peter) {
        // Woken by the talk: he was asleep in his bed. A broken bed: he asks for another.
        if (peter.wokeNow()) return "Hm? No, I'm awake. I'm awake. What's wrong?";
        if (peter.order() == CompanionEntity.Order.HOME && peter.bedLost() && peter.bed() == null)
            return "Someone broke my bed. If you've got another one, show me and it's home.";
        if (peter.order() == CompanionEntity.Order.FOLLOW && peter.keepsHome())
            return "Holding the fort. The second I can get to them, I'm gone. What is it?";
        return switch (peter.order()) {
            case FOLLOW -> player.getUUID().equals(peter.leader()) ? "I'm right behind you. What is it?" : "Hey. I'm with someone else right now, but go ahead.";
            case WAIT -> "Still here. Where you told me. What is it?";
            case HOME -> "Hey. Good to see a face I know.";
        };
    }

    /** Claire: the drawing, then her call and how to reach her, then her home (story/claire/ClaireData). */
    private static void claire(Dialogue.Script t, ServerPlayer player, CompanionEntity peter) {
        var claire = com.jayptucker.heroesevolved.story.claire.ClaireData.get(player.getServer());
        // The black hole took her, with whoever was in the End; he wasn't there.
        if (claire.crossed()) {
            menu(t.say("She went into that thing, and I wasn't there to hold on to her.")
                    .say("You can't hurt Claire. That's what everybody tells me. They say it like it means you can't lose her.")
                    .say("If there's another side to it, I'll find it."), player, peter, false);
            return;
        }
        if (claire.freed()) {
            menu(t.say("She's home. She's actually here, and that drawing finally ran out of future.")
                    .say("If you see her before I do, tell her I'm not going anywhere this time."), player, peter, false);
            return;
        }
        if (claire.caged()) {
            menu(t.say("You heard it too. On the radio. That was her.")
                    .say("The drawing wasn't a dream. A room made of bones, and her in a cage over something with three heads, drinking from her.")
                    .say(claire.breach() != null ? "Sylar cut out through a second one of you was holding still, and it never closed. She broke it open from her side. Go through it." : "Build the thing with three heads and follow it through the hole it tears.")
                    .say("Her life runs down a gold thread to a brass spool on the floor. Break the spool and it can't drink from her for a while.")
                    .say("It won't let her go while it's alive. So don't let it live."), player, peter, false);
            return;
        }
        t.ask("She matters to me. More than I ever got to tell her.", null,
                        Dialogue.option("Where would she go?", u -> u
                                .say("The week before the light, I drew something in my sleep. I'd picked up a gift from a painter. It shows you things that haven't happened.")
                                .say("It was Claire. A room made of bones, a hole in the sky above it, and her in a cage over something with three heads, drinking from her.")
                                .ask("I thought it was a dream. It was here. It was now.", null,
                                        Dialogue.option("How do we get there?", v -> menu(v
                                                .say("There was a second page. Three skulls on a cross of dark sand, and the air tearing open behind it.")
                                                .say("Whatever that thing is, someone has to build it to open the door. Then go through after it."), player, peter, false)),
                                        Dialogue.option("Never mind.", v -> menu(v, player, peter, false)))),
                        Dialogue.option("Never mind.", u -> menu(u, player, peter, false)));
    }

    /** Follow me, Wait here, Go home, and a bed if one is near. */
    private static void orders(Dialogue.Script t, ServerPlayer player, CompanionEntity peter) {
        List<Dialogue.Option> options = new ArrayList<>();
        options.add(Dialogue.option("Follow me.", u -> u.say("Right behind you.", () -> peter.follow(player))));
        options.add(Dialogue.option("Wait here.", u -> u.say("I'll be here.", peter::waitHere)));
        options.add(Dialogue.option("Go home.", u -> u.say(peter.bed() != null ? "I'll head back to my bed." : "I'll go back to where we landed.", peter::goHome)));
        BlockPos bed = peter.bedNear(player.position());
        if (bed != null) options.add(Dialogue.option("This bed is yours.", u -> u
                .say("Mine? ...Thank you. I haven't had a bed of my own in a hundred years. Or a week. Depends how you count.", () -> peter.claimBed(bed))
                .say("I'll keep it safe. And this place.")));
        options.add(Dialogue.option("Never mind.", u -> menu(u, player, peter, false)));
        t.ask("What do you need?", null, options.toArray(Dialogue.Option[]::new));
    }
}

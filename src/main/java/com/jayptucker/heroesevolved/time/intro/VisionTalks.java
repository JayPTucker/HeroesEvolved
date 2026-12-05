package com.jayptucker.heroesevolved.time.intro;

import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Pose;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Role;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * What is said in the Space-Time vision's second act (December 2026), face to face in the dialogue box: Peter, whom a
 * visitor sends for the man under the slab by the market (the Last Day's Guynorman: the loop the visitor closes); the
 * visitor's own thought; Ted, holding the light in as long as he can; and his last words. The scene decides when each
 * begins ({@link TimeIntroService}); these are only the pages.
 */
final class VisionTalks {
    private VisionTalks() {}

    /** The typing blips: Peter's as in the Last Day, Ted's lower and rougher. */
    static final int PETER_VOICE = 95, TED_VOICE = 70;

    static Component name(Role role) { return Component.literal(role.display).withStyle(role.color); }

    /** Toward the market, where Peter is going. */
    private static final Vec3 SOUTH = new Vec3(0, 0, 40);

    /**
     * Peter, to whoever came up to him beside Ted: get back; who are you; and the visitor's two lines, which send him off
     * for the man down the street ({@code goes} lifts him away). His look as he takes it in is the point: he hasn't done
     * it yet, because this is where he hears of it.
     */
    static Dialogue.Script peter(StoryActorEntity peter, ServerPlayer lead, Runnable goes) {
        return new Dialogue.Script()
                .shout("Get back! Get away from him, he's going to blow!", () -> { peter.face(lead.getEyePosition()); peter.pose(Pose.SHOVE); })
                .ask("Wait... who are you? How did you even get here?", () -> peter.pose(Pose.IDLE),
                        Dialogue.option("Did you save the guy down the street yet?", s -> s
                                .ask("What? What guy? What are you talking about?", () -> peter.pose(Pose.TALK),
                                        Dialogue.option("The man pinned under the rubble by the market. Go save him. I'll take care of Ted.", s2 -> s2
                                                .say("...Okay. Okay! Keep him talking. I'll be right back!", () -> {
                                                    peter.face(peter.position().add(SOUTH).add(0, 1.5, 0));
                                                    peter.pose(Pose.POINT);
                                                })
                                                .then(goes)))));
    }

    /** The thought as Peter goes, and Ted, holding it in, asking what they can do; {@code reach} lets them try. */
    static Dialogue.Script ted(StoryActorEntity ted, ServerPlayer lead) {
        return new Dialogue.Script()
                .narrate(Component.literal("There's got to be a way to fix all of this."))
                .say("Stay... back... I can't... hold it... much longer...", () -> { ted.face(lead.getEyePosition()); ted.pose(Pose.GLOW); })
                .ask("You came out of nowhere... You're like me... aren't you? You have... abilities?", null,
                        Dialogue.option("Time travel. Or... something like that.", s -> s
                                .say("Time... travel...? Then you can move people... You should be able to teleport me...")
                                .say("Take me somewhere... anywhere it can't hurt anyone... Please... try!")));
    }

    /** What reaching for him does, then his last words. The pages go on by themselves: he can't hold it any longer. */
    /**
     * {@code who} reached for him: "" for the one reading it, a name for everyone else, null if nobody did (he just
     * shouts). Each line goes on by itself; {@link #lastTicks} is how long they take.
     */
    static Dialogue.Script last(StoryActorEntity ted, String who) {
        Dialogue.Script script = new Dialogue.Script();
        if (who != null && who.isEmpty())
            script.narrate(Component.literal("The heat tears at your hand before it's halfway to him. You can't get close enough to even try."), REACHED);
        else if (who != null)
            script.narrate(Component.literal("The light throws " + who + "'s hand back before it's halfway to him. Nobody can get close enough."), REACHED);
        return script
                .shout("It's no use... RUN!", () -> ted.pose(Pose.GLOW), 40)
                .timed("Get as far from here as you can... and find Hiro Nakamura...", null, 70)
                .timed("...if he isn't already dead.", null, 56);
    }

    /** How long the reach's narration holds. */
    private static final int REACHED = 70;

    /** How long Ted's last words take, with the reach's narration first if someone reached. */
    static int lastTicks(boolean reached) { return (reached ? REACHED : 0) + 40 + 70 + 56; }

    /** At the beginning, each to themselves. */
    static Dialogue.Script beginning() {
        return new Dialogue.Script()
                .narrate(Component.literal("Sylar. His hand on Ted's shoulder... He brought him here. He started all of this."));
    }
}

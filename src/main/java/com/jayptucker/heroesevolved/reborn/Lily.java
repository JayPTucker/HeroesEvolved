package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Pose;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Role;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.town.FirstTown;
import com.jayptucker.heroesevolved.village.Shouts;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Lily, Guynorman's daughter (docs/volume-two-chapter-one.md, "Lily"): about nineteen, a long yellow scarf, a bag with her
 * notebook in it. She counted everyone who fell, and waits outside the lab until they are all there; shows them the town
 * ({@link Tour}); and after the girders nobody sees her until the ship. A story actor: nobody can hurt her and she is never
 * saved. While a scene moves her ({@link #lend}) nothing here does.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Lily {
    public static final String TAG = HeroesEvolved.MOD_ID + "_lily";
    /** She is there while a player is this near, and gone at that. */
    private static final double NEAR = 72, FAR = 112;
    /** She waits outside from this time of day to that, and in the kitchen for the rest. */
    static final int OUT = 500, IN = 12_500;
    /** After this she won't start on the town: the shops are about to shut. */
    static final int LATE = 10_000;

    private static @Nullable StoryActorEntity lily;
    private static boolean lent;
    private static int held;
    private static final Set<UUID> CALLED = new HashSet<>();

    private Lily() {}

    public static @Nullable StoryActorEntity actor() { return lily != null && lily.isAlive() ? lily : null; }
    /** A scene has her now, or gives her back. */
    static void lend(boolean now) { lent = now; }
    /** A scene brings {@code her} itself (tests, the console with nobody at his door). */
    static void lend(StoryActorEntity her) { if (lily != null && lily != her) lily.discard(); lily = her; lent = true; if (her != null) her.opensDoors(); }

    /** Where she is when no scene has her, or null while nobody can find her. */
    private static @Nullable BlockPos post(ServerLevel world, Beat beat) {
        if (beat.from(Beat.GIRDERS)) return null;
        long time = world.getDayTime() % 24_000;
        return FirstTown.marked(world, time >= OUT && time < IN ? "lily_waits" : "table_lily").stream().findFirst().orElse(null);
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        StoryActorEntity who = actor();
        Dialogue.Talk talk = who == null ? null : Dialogue.with(who);
        if (talk != null && !lent) who.face(talk.player.position());
        if (server.getTickCount() % 20 != 3) return;
        ServerLevel world = NewWorld.world(server);
        BlockPos post = world == null || !Reborn.running(server) ? null : post(world, Reborn.beat(server));
        if (post == null && !lent) { leave(); return; }
        if (who == null) {
            if (post == null || world.players().stream().noneMatch(p -> p.blockPosition().closerThan(post, NEAR)) || !world.isPositionEntityTicking(post)) return;
            who = lily = StoryActorEntity.spawn(world, Role.LILY, Vec3.atBottomCenterOf(post), 0, TAG);
            if (who == null) return;
            who.opensDoors();
        }
        StoryActorEntity her = who;
        if (lent || talk != null) return;
        if (world.players().stream().noneMatch(p -> p.distanceToSqr(her) < FAR * FAR)) { leave(); return; }
        if (Tour.going()) return;   // it walks her
        stand(world, her, post);
        call(world, her);
    }

    /** She goes to {@code post} and stays, looking at whoever is near. Held up too long on the way, she is simply there. */
    private static void stand(ServerLevel world, StoryActorEntity her, BlockPos post) {
        Vec3 at = Vec3.atBottomCenterOf(post);
        if (her.position().distanceToSqr(at) < 1) {
            held = 0;
            if (world.getNearestPlayer(her, 12) instanceof ServerPlayer near) her.face(near.position());
            if (her.pose() == Pose.WAVE && her.tickCount % 60 < 20) her.pose(Pose.IDLE);
            return;
        }
        if (her.arrived()) her.walkTo(at, .6);
        if (++held > 25) { her.place(at, 0); held = 0; }
    }

    /** Whoever she hasn't spoken to is hailed as they come up to the door, once a visit. */
    private static void call(ServerLevel world, StoryActorEntity her) {
        for (ServerPlayer p : world.players()) {
            if (p.isSpectator() || p.distanceToSqr(her) > 16 * 16 || Dialogue.of(p) != null || RebornData.get(world.getServer()).flag("lily:met:" + p.getUUID()) || !CALLED.add(p.getUUID())) continue;
            her.pose(Pose.WAVE);
            her.face(p.position());
            Shouts.talk(world, her, "It's you! It is, isn't it? Over here!", 80);
        }
    }

    private static void leave() { if (lily != null) { lily.discard(); lily = null; } held = 0; }

    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { lily = null; lent = false; held = 0; CALLED.clear(); }

    // ------------------------------------------------------------------
    // Talking to her
    // ------------------------------------------------------------------

    @SubscribeEvent
    public static void interact(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getTarget() instanceof StoryActorEntity who) || !who.getTags().contains(TAG)) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (event.getHand() == InteractionHand.MAIN_HAND && event.getEntity() instanceof ServerPlayer p && !p.isSpectator()) talk(p, who);
    }

    static void talk(ServerPlayer p, StoryActorEntity her) {
        if (Dialogue.of(p) != null) return;
        if (Dialogue.with(her) != null) { p.displayClientMessage(Component.literal("Lily is talking to someone else."), true); return; }
        if (lent && !PeterScene.playing()) return;
        if (Reborn.beat(p.server) == Beat.TOUR) { Tour.talk(p, her); return; }
        her.pose(Pose.TALK);
        Dialogue.Script s = new Dialogue.Script();
        script(s, p);
        Dialogue.start(p, her, her.speakerName(), her.voice(), s, () -> { if (her.isAlive()) her.pose(Pose.IDLE); });
    }

    private static void script(Dialogue.Script s, ServerPlayer p) {
        MinecraftServer server = p.server;
        boolean first = RebornData.get(server).flag("lily:met:" + p.getUUID(), true), fell = Reborn.waitsFor(server, p.getUUID());
        if (Reborn.beat(server) == Beat.PATCHED) { ready(s, p); return; }
        if (first && fell) s.say("You fell! I saw you. Dad says they're rocks. I said, rocks don't put their arms out.");
        if (!fell) {
            s.say(first ? "I don't know you. I didn't count you, either. Did you fall as well, or did you just walk in? Nobody just walks in." : "They're in there with Dad, or they will be. Go on in, nobody minds.");
            return;
        }
        int all = Reborn.cast(server).size();
        List<String> away = Reborn.missing(server);
        if (!away.isEmpty()) {
            s.say("I counted " + word(all) + ". That's " + word(all - away.size()) + " of you. Where's " + (away.size() == 1 ? "the other one?" : "the rest?"));
            s.say(Reborn.names(away) + "? Right. I'll keep looking up. Dad won't start till you're all in, he only likes doing a thing once.");
            s.say("Have a wander. Nobody bites. Not the grocer, anyway, he hasn't the teeth.");
        } else s.say(all == 1 ? "I only counted the one. It's just you, then? ...Go in. He's got the kettle on. He's always got the kettle on."
                : "That's all of you! I counted twice. Go in and tell him. He's got the kettle on. He's always got the kettle on.");
    }

    /** Patched up, and nothing else to do today: the town. */
    private static void ready(Dialogue.Script s, ServerPlayer p) {
        long time = p.serverLevel().getDayTime() % 24_000;
        if (time < OUT || time >= LATE) {
            s.say("Not now, everything's shutting. First thing tomorrow? There's rugs by the stove, and Dad only snores till two.");
            return;
        }
        // (It ends under the girders, and those take somebody: she doesn't begin on it without them.)
        if (actor() instanceof StoryActorEntity her && Tour.waits(p.serverLevel(), her) instanceof String why) { s.say(why, () -> Team.refuse(p, Team.Quest.GIRDERS)); return; }
        s.ask("Ready? It isn't a big town. I can do it in five minutes. I can do it backwards.", null,
                Dialogue.option("Show us round.", then -> then.say("Right. Grocer first. Keep up, and don't let anybody sell you a hat.", () -> Tour.call(p))),
                Dialogue.option("Give us a minute.", then -> then.say("Take two. I'll be here.")));
    }

    private static final String[] WORDS = {"none", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten"};
    static String word(int n) { return n < WORDS.length ? WORDS[Math.max(0, n)] : String.valueOf(n); }
}

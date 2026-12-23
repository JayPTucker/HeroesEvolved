package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Pose;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.village.Shouts;
import com.jayptucker.heroesevolved.worldwalking.Bearer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.List;

/**
 * Petrelli & Bennet (docs/volume-two-chapter-one.md, "Peter, forty-one years later"): the last shop of {@link Tour} is his. Lily
 * takes them in; once everyone the story waits for is inside he comes out of the back, sends her to look for candles that
 * aren't there, and tells them who he is, what became of him, and that he is still waiting for Claire. Nobody says anything
 * of a power in front of Lily. The words are {@link #script}'s, all of them drafts of the plan's.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class PeterScene {
    /** Everyone has to be this near the middle of the shop. */
    static final double REACH = 7.5;

    private enum Doing { NOTHING, WAITING, COMING, TALKING }
    private static Doing doing = Doing.NOTHING;
    private static int since;

    /** The flag of {@link RebornData}: he was told that some of them had something already. */
    static final String SOME = "peter:some";

    private PeterScene() {}

    static boolean playing() { return doing != Doing.NOTHING; }

    /** Lily is at his door. */
    static void begin(ServerLevel world) {
        OldPeter.Shop shop = OldPeter.shop(world);
        StoryActorEntity lily = Lily.actor();
        if (shop == null || lily == null || playing()) return;
        doing = Doing.WAITING;
        since = world.getServer().getTickCount();
        Lily.lend(true);
        OldPeter.lend(true);
        OldPeter.open(world, true);
        Shouts.talk(world, lily, "Pete's got everything. There isn't a Bennet. He says she's running late.", 110);
        lily.walkTo(Vec3.atBottomCenterOf(shop.players().getLast()), Tour.PACE);
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (doing == Doing.NOTHING || doing == Doing.TALKING || server.getTickCount() % 10 != 5) return;
        ServerLevel world = NewWorld.world(server);
        OldPeter.Shop shop = world == null ? null : OldPeter.shop(world);
        StoryActorEntity lily = Lily.actor();
        if (shop == null || lily == null || !Reborn.at(server, Beat.TOUR) || Tour.with(world, lily).isEmpty()) { over(); Tour.rest(server); return; }
        Vec3 middle = shop.middle();
        if (doing == Doing.WAITING) {
            if (!Gathering.here(world, "shop", middle, REACH, shop.players(), lily.speakerName(), lily.voice(), "We're in Pete's shop, and he's funny about saying things twice. Are you coming?")) {
                if (lily.arrived()) Tour.with(world, lily).stream().findFirst().ifPresent(p -> lily.face(p.position()));
                return;
            }
            StoryActorEntity peter = OldPeter.bring(world, shop.back());
            if (peter == null) return;
            peter.walkTo(Vec3.atBottomCenterOf(shop.counter()), .6);
            world.playSound(null, shop.doorway(), ModSounds.REBORN_BELL.get(), SoundSource.BLOCKS, 1, 1);
            doing = Doing.COMING;
            since = server.getTickCount();
            return;
        }
        StoryActorEntity peter = OldPeter.actor();
        if (peter == null) { doing = Doing.WAITING; return; }
        if (!peter.arrived() && server.getTickCount() - since < 160) return;
        if (!peter.arrived()) peter.place(Vec3.atBottomCenterOf(shop.counter()), 0);
        List<ServerPlayer> round = Gathering.round(world, middle, 9);
        if (round.isEmpty()) { doing = Doing.WAITING; return; }
        ServerPlayer lead = round.stream().filter(Bearer::is).findFirst().orElse(round.getFirst());
        doing = Doing.TALKING;
        peter.face(lead.position());
        lily.face(peter.position());
        Dialogue.Talk talk = Dialogue.group(lead, round, peter, peter.speakerName(), peter.voice(), script(world, shop, peter, lily, lead, round.stream().anyMatch(com.jayptucker.heroesevolved.progression.MasteryService::hasAwakenedPower)), null);
        talk.again(() -> Reborn.at(server, Beat.TOUR));
        Tour.ended(server, talk, () -> {
            if (talk.broken()) {
                // Told again from the beginning, once they are all back in: she comes in from the back, he goes behind his counter.
                lily.place(Vec3.atBottomCenterOf(shop.players().getLast()), 0);
                peter.place(Vec3.atBottomCenterOf(shop.back()), 0);
                doing = Doing.WAITING;
                return;
            }
            finish(world);
        });
    }

    /** What they all say. {@code shop} is where they walk to as they say it. */
    static Dialogue.Script script(ServerLevel world, OldPeter.Shop shop, StoryActorEntity peter, StoryActorEntity lily, ServerPlayer lead, boolean some) {
        Dialogue.Script s = new Dialogue.Script();
        Runnable talk = () -> { peter.pose(Pose.TALK); peter.face(lead.position()); };
        Runnable quiet = () -> { peter.pose(Pose.IDLE); peter.face(lead.position()); };
        s.narrate(Component.translatable("reborn.heroesevolved.peter.nails"));
        s.then(() -> { peter.pose(Pose.STARTLE); world.playSound(null, peter.blockPosition(), SoundEvents.CHAIN_FALL, SoundSource.NEUTRAL, 1, .8F); });
        s.by(lily, lily.speakerName(), lily.voice()).say("Pete? This is them. The ones who fell. ...Do you know each other?", () -> { lily.pose(Pose.TALK); lily.face(peter.position()); });
        s.by(peter, peter.speakerName(), peter.voice());
        s.say("Lily, love, there's a box of blue candles somewhere in the back. Take your time.", () -> { quiet.run(); peter.face(lily.position()); });
        s.then(() -> { lily.pose(Pose.IDLE); lily.walkTo(Vec3.atBottomCenterOf(shop.back()), Tour.PACE); });
        s.narrate(Component.translatable("reborn.heroesevolved.peter.door"));
        s.then(() -> {
            // (Out of hearing whether or not she has got there: a shut door is part of the scene.)
            if (!lily.arrived()) lily.place(Vec3.atBottomCenterOf(shop.back()), 0);
            peter.walkTo(beside(lead, peter), .7);
        });
        s.narrate(Component.translatable("reborn.heroesevolved.peter.hug"));
        s.say("Look at you. You haven't changed. You haven't changed at all. ...It's Peter. I know. I got old.", () -> { peter.pose(Pose.REACH); peter.face(lead.position()); });
        s.say("And now you're wondering if it's really me. Good. So you should.", talk);
        s.say("...You found me on my knees in the road, and I told you to leave me there. And you didn't listen.", quiet);
        s.say("I saw the lights come down. I went to every hole in the ground I could walk to, and there was nobody in any of them. ...Is she with you?", talk);
        s.narrate(Component.translatable("reborn.heroesevolved.peter.claire"));
        s.say("No. All right. No.", quiet);
        s.say("I had her by the arm, and then I didn't, and then I was face down in a wheat field. Forty-one years ago, that was. I asked everyone who saw it. One light came down that day. Just the one. Just me.", talk);
        s.say("I thought, she's landed further off, that's all. So I went and looked. Nine years. Every spring I'd set out, and every winter I'd come back here. I can draw her in the dark. Nobody had ever seen her.");
        s.say("Then I thought, if I'm always out looking, who's in when she knocks? So I opened a shop. I put her name on the sign, so she'd know which door.", quiet);
        s.say("I miss everybody. I'd give you this whole shop to have Noah Bennet shout at me for ten minutes.", talk);
        s.say("I'd have fixed it, you know. All of it. I lie up there and pick which second I'd change. I'm very good at it by now.");
        if (some) {
            // They took their time getting here, and danger or a dawn has woken one of them already (awakening/NewWorldWaking).
            s.ask("And then you walk in. So maybe we can. Us. ...Go on, then. Who's got what?", talk, Dialogue.option("Some of us. It isn't what we had.", then -> {}));
            s.say("Show me! ...No, don't. There's glass.", () -> { peter.pose(Pose.STARTLE); RebornData.get(world.getServer()).flag(SOME, true); });
            s.say("So it does come back. Just not to where it left from. ...I jumped off a chair every morning for a year, in case. My landlady thought I was learning to dance.", talk);
        } else {
            s.ask("And then you walk in. So maybe we can. Us. ...Go on, then. Who's got what?", talk,
                    Dialogue.option("None of us have any powers either.", then -> {}), Dialogue.option("It took all of them, Peter.", then -> {}));
            s.say("...What, none of you?", quiet);
            s.say("No. No, me neither. I jumped off a chair every morning for a year, in case it came back. My landlady thought I was learning to dance.", talk);
        }
        s.say("Well. You're here. That's more than I had at breakfast. Have you eaten?");
        s.then(() -> { lily.walkTo(Vec3.atBottomCenterOf(shop.players().getLast()), Tour.PACE); peter.pose(Pose.IDLE); });
        s.by(lily, lily.speakerName(), lily.voice()).say("There aren't any blue candles, Pete.", () -> { lily.pose(Pose.TALK); lily.face(peter.position()); peter.face(lily.position()); });
        s.by(peter, peter.speakerName(), peter.voice());
        s.say("Aren't there? I must be getting old.", talk);
        s.say("A third off, for you. Don't tell the others. They've known me forty years and they pay full price.");
        s.say("And that shelf by the window. Things come down, one or two a year. From where you're from, I'd say, by the look of them. Take one each when you're next in. No, I mean it. They're yours before they're mine.", () -> { peter.pose(Pose.POINT); peter.face(Vec3.atCenterOf(shop.shelf())); });
        s.by(lily, lily.speakerName(), lily.voice()).say("Come on! One more thing, and then I've got sums.", () -> { lily.pose(Pose.WAVE); lily.face(lead.position()); peter.pose(Pose.IDLE); });
        s.then(() -> { lily.pose(Pose.IDLE); lily.walkTo(Vec3.atBottomCenterOf(shop.front()), Tour.PACE); });
        s.by(peter, peter.speakerName(), peter.voice());
        s.say("Her dad, up at the dome. Mind what you tell him. He's always been a bit odd, that one. Come back and I'll explain.", quiet);
        s.say("And don't be strangers. I mean it. I've had forty-one years of strangers.", talk);
        return s;
    }

    /** A step short of {@code p}, on the side {@code who} comes from. */
    private static Vec3 beside(ServerPlayer p, StoryActorEntity who) {
        Vec3 d = who.position().subtract(p.position()).multiply(1, 0, 1);
        return p.position().add((d.lengthSqr() < .01 ? new Vec3(0, 0, 1) : d.normalize()).scale(1.6));
    }

    /** They walk on, and he stands in his doorway to watch them go. */
    private static void finish(ServerLevel world) {
        OldPeter.Shop shop = OldPeter.shop(world);
        StoryActorEntity peter = OldPeter.actor();
        over();
        if (peter != null && shop != null) peter.walkTo(Vec3.atBottomCenterOf(shop.doorway()), .6);
        Tour.done(world.getServer(), Tour.Stop.SHOP);
    }

    private static void over() {
        doing = Doing.NOTHING;
        Lily.lend(false);
        OldPeter.lend(false);
        StoryActorEntity lily = Lily.actor(), peter = OldPeter.actor();
        if (lily != null) lily.pose(Pose.IDLE);
        if (peter != null) peter.pose(Pose.IDLE);
    }

    /** It is called off where it is (the console told the story something else). */
    static void stop() {
        if (!playing()) return;
        StoryActorEntity peter = OldPeter.actor();
        Dialogue.Talk talk = peter == null ? null : Dialogue.with(peter);
        if (talk != null) { Tour.forget(talk); Dialogue.end(talk); }
        over();
    }

    /** What Lily says to somebody who asks while she waits for the rest of them in there. */
    static void waiting(ServerPlayer p, StoryActorEntity her) {
        List<String> away = Reborn.missing(p.server);
        Shouts.talk(p.serverLevel(), her, away.isEmpty() ? "He's in the back. He'll come out when you're all in, he hates saying things twice." : "Where's " + Reborn.names(away) + "? We'll wait. He's got chairs.", 90);
    }

    /** The console: it is as if it had been said. */
    static String skip(MinecraftServer server) {
        ServerLevel world = NewWorld.world(server);
        if (!playing() || world == null) return "Nobody is waiting in Peter's shop.";
        StoryActorEntity peter = OldPeter.actor();
        Dialogue.Talk talk = peter == null ? null : Dialogue.with(peter);
        if (talk != null) { Tour.forget(talk); Dialogue.end(talk); }
        OldPeter.Shop shop = OldPeter.shop(world);
        if (Lily.actor() != null && shop != null) Lily.actor().place(Vec3.atBottomCenterOf(shop.front()), 0);
        finish(world);
        return "Peter has told them who he is.";
    }

    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { doing = Doing.NOTHING; }
}

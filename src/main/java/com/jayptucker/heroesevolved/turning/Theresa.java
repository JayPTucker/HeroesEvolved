package com.jayptucker.heroesevolved.turning;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.flare.FlareNews;
import com.jayptucker.heroesevolved.flare.FlareNews.Stage;
import com.jayptucker.heroesevolved.flare.FlareWatch;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.reborn.Beat;
import com.jayptucker.heroesevolved.reborn.Bedside;
import com.jayptucker.heroesevolved.reborn.Reborn;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Pose;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Role;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.town.TownWay;
import com.jayptucker.heroesevolved.village.VillageMemory;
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

import java.util.ArrayList;
import java.util.List;

/**
 * Theresa, who was married to Guynorman until four years ago (docs/volume-two-chapter-one.md; the user, December 22, 2026:
 * divorced, not dead): she lives in the first town that isn't his that anyone comes near, for good, and is out on its green
 * by day. A story actor, as he is ({@link Neighbour}): never hurt, never saved.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Theresa {
    public static final String TAG = HeroesEvolved.MOD_ID + "_theresa";
    /** She is out from this time of day to that. */
    static final int OUT = 1_500, HOME = 11_500;
    private static final double NEAR = 64, FAR = 96;
    private static final int VOICE = 108;

    private static @Nullable StoryActorEntity her;
    private static @Nullable BlockPos stands;
    /** She sits with him in Peter's barn, for good ({@code reborn/Bedside}). */
    private static boolean beside;

    private Theresa() {}

    public static @Nullable StoryActorEntity actor() { return her != null && her.isAlive() ? her : null; }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        StoryActorEntity who = actor();
        Dialogue.Talk talk = who == null ? null : Dialogue.with(who);
        if (talk != null && !beside) who.face(talk.player.position());
        if (server.getTickCount() % 20 != 11) return;
        ServerLevel world = NewWorld.world(server);
        if (world == null || world.players().isEmpty()) { leave(); return; }
        if (beside != (Bedside.site(world) != null)) { leave(); beside = !beside; }
        if (beside) { her = Bedside.hers(world, actor()); return; }
        TurningData data = TurningData.get(server);
        if (data.hers == null) settle(world, data);
        if (data.hers == null) return;
        long time = world.getDayTime() % 24_000;
        boolean out = time >= OUT && time < HOME && FlareNews.stage(server) != Stage.HIT;
        BlockPos bell = data.hers;
        if (!out && talk == null || !world.isPositionEntityTicking(bell) || world.players().stream().noneMatch(p -> p.blockPosition().closerThan(bell, actor() == null ? NEAR : FAR))) { leave(); return; }
        if (who == null) {
            if (stands == null) stands = green(world, bell);
            if (stands != null) her = StoryActorEntity.spawn(world, Role.THERESA, Vec3.atBottomCenterOf(stands), 0, TAG);
            return;
        }
        if (talk == null && world.getNearestPlayer(who, 8) instanceof ServerPlayer near) who.face(near.position());
    }

    /** The first town anyone comes near that isn't his. (His is known by then in any world with a first town.) */
    private static void settle(ServerLevel world, TurningData data) {
        if (data.town == null) return;
        for (VillageMemory.Village v : VillageMemory.all(world)) {
            if (v.bell().closerThan(data.town, 200) || !world.hasChunkAt(v.bell()) || !TownWay.town(world, v.bell())
                    || world.players().stream().noneMatch(p -> p.blockPosition().closerThan(v.bell(), v.reach() + 48))) continue;
            data.hers = v.bell();
            data.setDirty();
            HeroesEvolved.LOGGER.info("Theresa lives in {}", v.name());
            return;
        }
    }

    /** Somewhere to stand by the bell, with room over it. */
    private static @Nullable BlockPos green(ServerLevel world, BlockPos bell) {
        for (int r = 2; r <= 5; r++) for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
            if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
            for (int dy = 1; dy >= -3; dy--) {
                BlockPos at = bell.offset(dx, dy, dz);
                if (world.getBlockState(at).getCollisionShape(world, at).isEmpty() && world.getFluidState(at).isEmpty() && world.getBlockState(at.above()).getCollisionShape(world, at.above()).isEmpty()
                        && world.getBlockState(at.below()).isFaceSturdy(world, at.below(), net.minecraft.core.Direction.UP) && world.canSeeSky(at)) return at;
            }
        }
        return null;
    }

    private static void leave() { if (her != null) { her.discard(); her = null; } }

    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { her = null; stands = null; beside = false; }

    // ------------------------------------------------------------------
    // Talking to her
    // ------------------------------------------------------------------

    @SubscribeEvent
    public static void interact(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getTarget() instanceof StoryActorEntity who) || !who.getTags().contains(TAG)) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (event.getHand() != InteractionHand.MAIN_HAND || !(event.getEntity() instanceof ServerPlayer p) || p.isSpectator() || Dialogue.of(p) != null) return;
        if (Dialogue.with(who) != null) { p.displayClientMessage(Component.literal("Theresa is talking to someone else."), true); return; }
        if (!beside) who.pose(Pose.TALK);
        Dialogue.start(p, who, who.speakerName(), VOICE, script(p), () -> { if (who.isAlive() && !beside) who.pose(Pose.IDLE); });
    }

    static Dialogue.Script script(ServerPlayer p) {
        TurningData data = TurningData.get(p.server);
        boolean first = data.metTheresa.add(p.getUUID());
        data.setDirty();
        Dialogue.Script s = new Dialogue.Script();
        if (beside) { bedside(s, p, "Shh. ...No, it's all right. He'd sleep through a brass band. He slept through a wedding.", new java.util.HashSet<>()); return s; }
        if (FlareWatch.turned(p.server)) {
            s.say("It was you. He told his whole street, and then he wrote and told mine. You'll never pay for bread in this town.");
            return s;
        }
        boolean met = data.met.contains(p.getUUID());
        if (first && !Reborn.from(p.server, Beat.SMOKE)) s.say(met ? "You've come from the observatory. I can tell. You've got the look of somebody who's been told about clocks." : "I don't know your face. That's nice. I know all the others.");
        if (Reborn.from(p.server, Beat.SMOKE)) { told(s, p, data, first ? "I'm Theresa. I'm her mum. ...What can I do for you?" : "You're one of the ones who were with her. Go on. I'd sooner talk than not.", new java.util.HashSet<>()); return s; }
        menu(s, p, data, first ? "I'm Theresa. What can I do for you?" : "You again. Go on, then.", new java.util.HashSet<>());
        return s;
    }

    /** By his bed. */
    private static void bedside(Dialogue.Script s, ServerPlayer p, String prompt, java.util.Set<String> asked) {
        List<Dialogue.Option> options = new ArrayList<>();
        java.util.function.Consumer<Dialogue.Script> back = s2 -> bedside(s2, p, "What else?", asked);
        if (Reborn.at(p.server, Beat.WORN)) topic(options, back, asked, "Is there supper?", then ->
                then.say("There is. In here, when it gets dark, so he isn't on his own for it. All of you, mind. I'm not doing it twice."));
        topic(options, back, asked, "What do you talk to him about?", then -> {
            then.say("Supper. What we're having, and what we had. He had it on that whole time, you know. He was worried somebody'd be late.");
            then.say("So I tell him it's ready. I tell him nobody's late.");
        });
        topic(options, back, asked, "Has he moved?", then -> {
            then.say("The hand. The small one, with her scarf in it. It shuts, and it's a minute or so, and then it opens again. I've stopped shouting for Peter every time.");
            then.say("The other one hasn't. I put a blanket over the fingers anyway. They're still his fingers.");
        });
        topic(options, back, asked, "You came all this way?", then -> {
            then.say("There was a cart, every other Sunday, with her on it. I went and stood there for it last week. I knew she wouldn't be. I'd got the good cups out.");
            then.say("So I got on it, and I went the other way.");
        });
        topic(options, back, asked, "Are you all right?", then ->
                then.say("I was married to him for eleven years, and I don't think I ever once saw him sit still. ...Ask me tomorrow."));
        options.add(Dialogue.option("Goodbye.", then -> then.say("Mind the step on your way out. It isn't a step. It's his thumb.")));
        s.ask(prompt, null, options.toArray(Dialogue.Option[]::new));
    }

    /** Lily is dead, and Peter has written to tell her: from the morning after they told him, until she gets on the cart herself. */
    private static void told(Dialogue.Script s, ServerPlayer p, TurningData data, String prompt, java.util.Set<String> asked) {
        List<Dialogue.Option> options = new ArrayList<>();
        java.util.function.Consumer<Dialogue.Script> back = s2 -> told(s2, p, data, "What else?", asked);
        topic(options, back, asked, "Who told you about Lily?", then -> {
            then.say("The cart came, and she wasn't on it. There was a letter, from Peter, at the shop. He'd started it four times. You could see where he'd rubbed it out.");
            then.say("He says she shut a door, and there were people on the other side of it. ...That'd be her. She never could leave a door.");
        });
        topic(options, back, asked, "Have you heard from Guynorman?", then -> {
            // (How she knows what he is, and why there is a radio in her hand on the last night: reborn/LastNightGeometry.)
            if (Reborn.from(p.server, Beat.TAKEN)) {
                then.say("Peter's written and told me what he's done to himself. I read it standing up. He'd had supper on, it says. ...Eleven years, and he never once had supper on.");
                then.say("There was a radio in with it. In case he'll listen to somebody, Peter says. I said, he never has yet.");
            } else {
                then.say("Not a word. I've written to him twice. I put, are you eating.");
                then.say("Eleven years I was married to that man, and that's all I could think to put.");
            }
        });
        before(options, back, asked);
        if (FlareWatch.revealed(p.server)) topic(options, back, asked, "Have you heard about the sun?", then ->
                then.say("I've put blankets in the cellar. I put three. ...Is it true you can do something about it? Then go on. Don't stand about talking to me."));
        options.add(Dialogue.option("Goodbye.", then -> then.say("Mind how you go. I mean it. All of you.")));
        s.ask(prompt, null, options.toArray(Dialogue.Option[]::new));
    }

    private static void before(List<Dialogue.Option> options, java.util.function.Consumer<Dialogue.Script> back, java.util.Set<String> asked) {
        topic(options, back, asked, "What did he do before the observatory?", then -> {
            then.say("Something for the survey people. Masts. He never said, and I stopped asking. He came home one day with all his pencils in a box.");
            then.say("He's kept notebooks since. I had some of them here, from the move. He's never asked for them back.");
        });
    }

    private static void menu(Dialogue.Script s, ServerPlayer p, TurningData data, String prompt, java.util.Set<String> asked) {
        List<Dialogue.Option> options = new ArrayList<>();
        topic(options, s2 -> menu(s2, p, data, "What else?", asked), asked, "You were married to Guynorman.", then -> {
            then.say("Eleven years. He's a lovely man. He'd do anything for you, if he remembered you were in the room.");
            then.say("I didn't leave because he was bad. I left because I was lonely, and he was upstairs.");
        });
        topic(options, s2 -> menu(s2, p, data, "What else?", asked), asked, "Do you see Lily?", then -> {
            // (From the night she goes until somebody has told her what happened, all she knows is that nobody can find her.)
            if (Reborn.from(p.server, Beat.CALL)) {
                then.say("Every other Sunday, on the cart. She wasn't on it. Her dad's sent word to ask have I got her, and I haven't. ...I'd got the good cups out.");
                then.say("She'll be up something, looking at something. That's all it'll be. Go and find her, will you?");
                return;
            }
            then.say("Every other Sunday, on the cart. She brings me drawings. She's got his eyes and my temper, God help her.");
            then.say("She stayed with him because somebody had to hold the ladder. I'd not have asked it of her. She never made me ask.");
        });
        if (data.shown.contains(p.getUUID())) topic(options, s2 -> menu(s2, p, data, "What else?", asked), asked, "Did he write to you?", then -> {
            then.say("Four pages! Two of them about a gull. And then right at the bottom, was I happy, that day, by the flower stall.");
            then.say("I was, as it happens. I wrote back and said so. ...What did you show him?");
        });
        before(options, s2 -> menu(s2, p, data, "What else?", asked), asked);
        if (FlareWatch.revealed(p.server)) topic(options, s2 -> menu(s2, p, data, "What else?", asked), asked, "Have you heard about the sun?", then ->
                then.say("I've put blankets in the cellar. Is it true you can do something about it? ...Then go on. Don't stand about talking to me."));
        options.add(Dialogue.option("Goodbye.", then -> then.say("Tell him to eat something. Don't say it was me.")));
        s.ask(prompt, null, options.toArray(Dialogue.Option[]::new));
    }
    private static void topic(List<Dialogue.Option> options, java.util.function.Consumer<Dialogue.Script> back, java.util.Set<String> asked, String question, java.util.function.Consumer<Dialogue.Script> answer) {
        if (!asked.contains(question)) options.add(Dialogue.option(question, then -> { asked.add(question); answer.accept(then); back.accept(then); }));
    }
}

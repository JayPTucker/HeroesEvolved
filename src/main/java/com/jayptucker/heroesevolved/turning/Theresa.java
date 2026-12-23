package com.jayptucker.heroesevolved.turning;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.flare.FlareNews;
import com.jayptucker.heroesevolved.flare.FlareNews.Stage;
import com.jayptucker.heroesevolved.flare.FlareWatch;
import com.jayptucker.heroesevolved.newworld.NewWorld;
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

    private Theresa() {}

    public static @Nullable StoryActorEntity actor() { return her != null && her.isAlive() ? her : null; }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        StoryActorEntity who = actor();
        Dialogue.Talk talk = who == null ? null : Dialogue.with(who);
        if (talk != null) who.face(talk.player.position());
        if (server.getTickCount() % 20 != 11) return;
        ServerLevel world = NewWorld.world(server);
        if (world == null || world.players().isEmpty()) { leave(); return; }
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

    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { her = null; stands = null; }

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
        who.pose(Pose.TALK);
        Dialogue.start(p, who, who.speakerName(), VOICE, script(p), () -> { if (who.isAlive()) who.pose(Pose.IDLE); });
    }

    private static Dialogue.Script script(ServerPlayer p) {
        TurningData data = TurningData.get(p.server);
        boolean first = data.metTheresa.add(p.getUUID());
        data.setDirty();
        Dialogue.Script s = new Dialogue.Script();
        if (FlareWatch.turned(p.server)) {
            s.say("It was you. He told his whole street, and then he wrote and told mine. You'll never pay for bread in this town.");
            return s;
        }
        boolean met = data.met.contains(p.getUUID());
        if (first) s.say(met ? "You've come from the observatory. I can tell. You've got the look of somebody who's been told about clocks." : "I don't know your face. That's nice. I know all the others.");
        menu(s, p, data, first ? "I'm Theresa. What can I do for you?" : "You again. Go on, then.", new java.util.HashSet<>());
        return s;
    }

    private static void menu(Dialogue.Script s, ServerPlayer p, TurningData data, String prompt, java.util.Set<String> asked) {
        List<Dialogue.Option> options = new ArrayList<>();
        topic(options, s2 -> menu(s2, p, data, "What else?", asked), asked, "You were married to Guynorman.", then -> {
            then.say("Eleven years. He's a lovely man. He'd do anything for you, if he remembered you were in the room.");
            then.say("I didn't leave because he was bad. I left because I was lonely, and he was upstairs.");
        });
        topic(options, s2 -> menu(s2, p, data, "What else?", asked), asked, "Do you see Lily?", then -> {
            then.say("Every other Sunday, on the cart. She brings me drawings. She's got his eyes and my temper, God help her.");
            then.say("She stayed with him because somebody had to hold the ladder. I'd not have asked it of her. She never made me ask.");
        });
        if (data.shown.contains(p.getUUID())) topic(options, s2 -> menu(s2, p, data, "What else?", asked), asked, "Did he write to you?", then -> {
            then.say("Four pages! Two of them about a gull. And then right at the bottom, was I happy, that day, by the flower stall.");
            then.say("I was, as it happens. I wrote back and said so. ...What did you show him?");
        });
        topic(options, s2 -> menu(s2, p, data, "What else?", asked), asked, "What did he do before the observatory?", then -> {
            then.say("Something for the survey people. Masts. He never said, and I stopped asking. He came home one day with all his pencils in a box.");
            then.say("He's kept notebooks since. I had some of them here, from the move. He's never asked for them back.");
        });
        if (FlareWatch.revealed(p.server)) topic(options, s2 -> menu(s2, p, data, "What else?", asked), asked, "Have you heard about the sun?", then ->
                then.say("I've put blankets in the cellar. Is it true you can do something about it? ...Then go on. Don't stand about talking to me."));
        options.add(Dialogue.option("Goodbye.", then -> then.say("Tell him to eat something. Don't say it was me.")));
        s.ask(prompt, null, options.toArray(Dialogue.Option[]::new));
    }
    private static void topic(List<Dialogue.Option> options, java.util.function.Consumer<Dialogue.Script> back, java.util.Set<String> asked, String question, java.util.function.Consumer<Dialogue.Script> answer) {
        if (!asked.contains(question)) options.add(Dialogue.option(question, then -> { asked.add(question); answer.accept(then); back.accept(then); }));
    }
}

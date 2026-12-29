package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.cutscene.Cutscene;
import com.jayptucker.heroesevolved.cutscene.Cutscenes;
import com.jayptucker.heroesevolved.endgame.BladeWounds;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Pose;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Role;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.town.FirstTown;
import com.jayptucker.heroesevolved.town.PictureHouse;
import com.jayptucker.heroesevolved.turning.Neighbour;
import com.jayptucker.heroesevolved.worldwalking.Bearer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The kitchen table (docs/volume-two-chapter-one.md): once everyone who fell is in the town and one of them says so to
 * Guynorman, he patches up whoever the blade broke in, asks what happened, and is lied to: nobody saw Sylar die, and he could
 * be wearing any face. Then a radio each ({@link Radios}). Everyone round the table sees the same box; the one with the
 * steel in them answers. It settles who the story waits for ({@link Reborn#settle}).
 * <p>
 * How the steel comes out of them is a film ({@link Splinter}), and the talk goes on from it; where the server has that film switched off he
 * says it all in the box, as he does where nobody was hurt.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class KitchenTable {
    /** Everyone has to be this near the middle of the table. */
    static final double REACH = 6.5;
    /** Called and nobody more came for this long (ticks): he goes back to his maps. */
    private static final int WAITS = 20 * 60 * 5;

    /** Since when (the server's tick) he has been waiting at it, or -1. (Tests set it.) */
    static long called = -1;
    private static Dialogue.@Nullable Talk talk;
    private static Prop.@Nullable Thing dish, sliver;

    private KitchenTable() {}

    /** Whether everyone is in the town and it hasn't happened yet. */
    public static boolean ready(MinecraftServer server) { return Reborn.running(server) && Reborn.at(server, Beat.TOWN) && Reborn.missing(server).isEmpty() && !Reborn.cast(server).isEmpty(); }
    public static boolean playing() { return talk != null || called >= 0; }

    /** Somebody told him they are all here: he goes to the table, and whoever isn't in the kitchen is asked. */
    public static void call(MinecraftServer server) {
        if (!ready(server) || playing()) return;
        called = server.getTickCount();
        Neighbour.lend(true);
        Lily.lend(true);
        StoryActorEntity guy = Neighbour.guynorman(), lily = Lily.actor();
        ServerLevel world = NewWorld.world(server);
        if (guy != null) guy.walkTo(at(world, "table_guynorman", 0), .6);
        if (lily != null) lily.walkTo(at(world, "table_lily", 0), .7);
    }

    static @Nullable Vec3 at(ServerLevel world, String marker, double up) {
        List<BlockPos> all = FirstTown.marked(world, marker);
        return all.isEmpty() ? null : Vec3.atBottomCenterOf(all.getFirst()).add(0, up, 0);
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (called < 0 || server.getTickCount() % 10 != 0) return;
        ServerLevel world = NewWorld.world(server);
        Vec3 table = world == null ? null : at(world, "table_middle", 0);
        if (table == null) { stop(); return; }
        // (He goes back to his maps if nobody comes: not in the middle of a sentence, however long they take over it.)
        if (talk != null || Splinter.playing()) return;
        if (!ready(server) || server.getTickCount() - called > WAITS) { over(); return; }
        if (!Gathering.here(world, "table", table.subtract(0, 1, 0), REACH, FirstTown.marked(world, "table_player"), Component.literal("Lily").withStyle(Role.LILY.color), 118,
                "Dad's at the kitchen table, and he won't start till you're all in. Are you coming?")) return;
        StoryActorEntity guy = Neighbour.guynorman(), lily = Lily.actor();
        if (guy == null) return;
        begin(world, table, guy, lily);
    }

    /** Everyone is in: he sits, she stands by the stairs, and it plays. */
    private static void begin(ServerLevel world, Vec3 table, StoryActorEntity guy, @Nullable StoryActorEntity lily) {
        MinecraftServer server = world.getServer();
        List<ServerPlayer> round = Gathering.round(world, table.subtract(0, 1, 0), 9);
        if (round.isEmpty()) return;
        ServerPlayer hurt = round.stream().filter(Bearer::is).findFirst().orElse(null);
        guy.place(at(world, "table_guynorman", 0), 0);
        guy.face((hurt != null ? hurt : round.getFirst()).position());
        if (lily != null && at(world, "table_lily", 0) != null) { lily.place(at(world, "table_lily", 0), 0); lily.face(table); }
        PictureHouse.Spot lab = TrackerScene.lab(world);
        if (hurt != null && lab != null && !Splinter.out(server) && Cutscenes.on(Cutscene.STEEL)) Splinter.play(world, lab, round, hurt, guy, lily, () -> talk(world, table, guy, lily));
        else talk(world, table, guy, lily);
    }

    /** What is said: all of it, or from his question on where the steel is out of them already. */
    private static void talk(ServerLevel world, Vec3 table, StoryActorEntity guy, @Nullable StoryActorEntity lily) {
        MinecraftServer server = world.getServer();
        List<ServerPlayer> round = Gathering.round(world, table.subtract(0, 1, 0), 9);
        if (round.isEmpty()) { over(); return; }
        ServerPlayer hurt = round.stream().filter(Bearer::is).findFirst().orElse(null), leader = hurt != null ? hurt : round.getFirst();
        Dialogue.Talk now = talk = Dialogue.group(leader, round, guy, guy.speakerName(), guy.voice(),
                Splinter.out(server) ? asks(new Dialogue.Script(), world, table, guy, lily, hurt, leader) : script(world, table, guy, lily, hurt, leader), null);
        // The leader walked out, or nobody was left to hear it: it all waits to be told again.
        now.again(() -> Reborn.at(server, Beat.TOWN));
        Tour.ended(server, now, () -> {
            over();
            if (!now.broken()) done(server, round);
        });
    }

    /** What is said at the table. {@code hurt} is null where nobody has the steel in them (a world whose End was won another way). */
    static Dialogue.Script script(ServerLevel world, Vec3 table, StoryActorEntity guy, @Nullable StoryActorEntity lily, @Nullable ServerPlayer hurt, ServerPlayer leader) {
        Dialogue.Script s = new Dialogue.Script();
        Runnable look = () -> { guy.pose(Pose.TALK); guy.face(leader.position()); };
        if (hurt != null) {
            s.say("Table. Lily, clear the, no, leave the jam. Shirt up.", () -> { guy.pose(Pose.POINT); guy.face(leader.position()); });
            s.say("...Oh. Oh, you have been in the wars.", () -> guy.pose(Pose.REACH));
            s.then(() -> splinter(world, guy));
            s.narrate(Component.translatable("reborn.heroesevolved.splinter"));
            s.say("That's the only one that's coming. The rest have, I don't know what they've done. I can't find where the steel stops and you start. If I took it out I'd be taking you out with it.", look);
        } else {
            s.say("Table. Lily, clear the, no, leave the jam. Let me look at you. Arms. Other arms.", () -> { guy.pose(Pose.POINT); guy.face(leader.position()); });
            s.say("Not a thing broken. I've had people come off my ladder worse than that, and you came off the sky.", look);
        }
        return asks(s, world, table, guy, lily, hurt, leader);
    }
    /** The rest of it: what happened to them, and a radio each. */
    static Dialogue.Script asks(Dialogue.Script s, ServerLevel world, Vec3 table, StoryActorEntity guy, @Nullable StoryActorEntity lily, @Nullable ServerPlayer hurt, ServerPlayer leader) {
        Runnable look = () -> { guy.pose(Pose.TALK); guy.face(leader.position()); };
        s.say("What happened to you?", () -> { guy.pose(Pose.IDLE); guy.face(leader.position()); });
        s.narrate(Component.translatable("reborn.heroesevolved.any_face"));
        s.ask("You can tell me. Who'd I tell? Lily, and she's stood there.", null, Dialogue.option("A sword fight. Between friends.", then -> {}));
        s.say("Friends. ...Right. Well. I'd hate to meet the other fella.", look);
        s.then(() -> { guy.pose(Pose.WATCH); if (hurt != null) BladeWounds.over(hurt); });
        s.narrate(Component.translatable("reborn.heroesevolved.writes"));
        if (lily != null) {
            s.by(lily, lily.speakerName(), lily.voice());
            s.say("Dad. They fell out of the sky. Can they have a radio?", () -> { lily.pose(Pose.TALK); lily.face(guy.position()); });
            s.by(guy, guy.speakerName(), guy.voice());
        }
        s.say("Radios! Yes. One each. There. Yours'll have cooked on the way down, they always do.", () -> {
            if (lily != null) lily.pose(Pose.IDLE);
            look.run();
            for (ServerPlayer p : Gathering.round(world, table.subtract(0, 1, 0), 9)) if (Radios.give(p)) Radios.crackle(p);
        });
        s.say("Nobody else is on it. Nobody else would want to be. If you're lost, say so. If you're not lost, say so anyway, I like to hear it.", look);
        if (lily != null) {
            s.by(lily, lily.speakerName(), lily.voice());
            s.say("Come and find me outside when you can stand up. I'll show you the town. And don't let him get you on to clocks. I mean it. You'll miss winter.",
                    () -> { lily.pose(Pose.WAVE); lily.face(leader.position()); });
        }
        return s;
    }

    /** One piece comes out, no bigger than a fingernail, and rings in the dish. */
    private static void splinter(ServerLevel world, StoryActorEntity guy) {
        Vec3 at = at(world, "table_dish", 0);
        if (at == null) return;
        clear();
        // (The marker is the air over a table's top slab.)
        dish = Prop.lay(world, at.add(0, .03, 0), new ItemStack(Items.BOWL), .55F, 20);
        sliver = Prop.lay(world, at.add(.02, .06, 0), new ItemStack(Items.IRON_NUGGET), .3F, 75);
        world.playSound(null, at.x, at.y, at.z, ModSounds.REBORN_DISH.get(), SoundSource.NEUTRAL, 1, 1);
    }

    /** It has happened. He keeps the piece: the dish is gone from the table. */
    static void done(MinecraftServer server, List<ServerPlayer> round) {
        if (!Reborn.at(server, Beat.TOWN)) return;
        Reborn.settle(server);
        for (ServerPlayer p : round) {
            Radios.give(p);
            BladeWounds.over(p);
            Neighbour.meet(server, p.getUUID());
        }
        Reborn.credit(server, Deed.TABLE);
        if (Reborn.cast(server).size() > 1) Reborn.credit(server, Deed.TOGETHER);
        Reborn.go(server, Beat.PATCHED);
    }

    /** The console: it is as if it had been said. */
    static String skip(MinecraftServer server) {
        ServerLevel world = NewWorld.world(server);
        if (!Reborn.at(server, Beat.TOWN) || world == null) return "The kitchen table is behind them already.";
        stop();
        done(server, server.getPlayerList().getPlayers().stream().filter(NewWorld::crossed).toList());
        return "They have sat at his table: they have their radios, and Lily is waiting outside.";
    }

    /** It is called off where it is, and nobody has heard it. */
    static void stop() {
        if (!playing()) return;
        Splinter.stop();
        if (talk != null) { Tour.forget(talk); Dialogue.end(talk); }
        over();
    }

    private static void clear() {
        if (dish != null) dish.discard();
        if (sliver != null) sliver.discard();
        dish = sliver = null;
    }
    private static void over() {
        called = -1;
        talk = null;
        clear();
        Neighbour.lend(false);
        Lily.lend(false);
        StoryActorEntity guy = Neighbour.guynorman(), lily = Lily.actor();
        if (guy != null) guy.pose(Pose.IDLE);
        if (lily != null) lily.pose(Pose.IDLE);
    }

    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { called = -1; talk = null; dish = sliver = null; }
}

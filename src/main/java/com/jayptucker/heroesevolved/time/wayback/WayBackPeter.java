package com.jayptucker.heroesevolved.time.wayback;

import com.jayptucker.heroesevolved.time.intro.IntroBlast;
import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.network.ScreenTintPayload;
import com.jayptucker.heroesevolved.network.TimeIntroPayload;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Pose;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Role;
import com.jayptucker.heroesevolved.story.companion.PeterHome;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.story.prologue.LastDayFinale;
import com.jayptucker.heroesevolved.story.prologue.LastDayGuide;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.time.intro.VisionGeometry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * The way back's Peter scene (build step 9, cut down to "Next to build: Peter" in docs/time-travel-plan.md): Sylar is
 * beaten and folds away, and Peter is still in the road where he slid off the blade. A thread of light leads everyone
 * to him; the holder (the Space-Time owner, spent and slow now that nothing drains) right-clicks him and the stopped
 * time's touch brings him in. He talks in the dialogue box with the holder leading: who are you, don't save me, and the
 * players' loophole (he doesn't exist anywhere between this night and the present, so taking him changes nothing). Then
 * everyone votes in the box ({@link Dialogue.Script#vote}): <b>Let Peter die</b>, and he gives his last words about
 * Claire, the holder lets go and the dust comes on; or <b>Take Peter with you</b>, and everyone goes home together with
 * him ({@link PeterHome#arrive}).
 * <p>
 * Peter here is a story actor (unsaved, tagged {@link WayBackPast#TAG} so the moment's clean-up clears him); the film's
 * own Peter stands down once he stands in ({@code TimeIntroPayload.PAST_PETER}). The Peter who comes home is a new saved
 * entity ({@code story/companion/CompanionEntity}).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class WayBackPeter {
    /** How long the vote runs. */
    public static final int VOTE_TICKS = 20 * 20;
    /** The typing blips: Peter's, as in the Last Day and the vision. */
    static final int VOICE = 95;
    /** Anyone further than this from the holder at the touch is drawn in beside them, so everyone hears him and votes. */
    static final double GATHER = 6;
    /** Close enough to Peter that the thread of light has nothing more to show. */
    static final double THERE = 3;
    /** How far outside the held blast's dust a gathered player is set down. */
    static final double CLEAR = 1.2;

    public enum Stage {
        /** The thread leads everyone to him; the holder's touch starts the talk. */
        GOING,
        /** He talks, and then everyone votes. */
        TALKING,
        /** Decided: left (the hold let go, the dust on its way) or taken (everyone going home). */
        DECIDED
    }

    private static final class Scene {
        final ServerLevel city;
        final StoryActorEntity peter;
        final LastDayGuide guide = new LastDayGuide();
        final LastDayGuide.Goal goal;
        Stage stage = Stage.GOING;
        int ticks;
        @Nullable Dialogue.Talk talk;
        /** Who was there when he was taken: the allies who helped him, his leaders at home. */
        final List<UUID> savers = new ArrayList<>();
        boolean taken;
        /** The decision has been carried out (he was left or taken), so closing the box can't carry it out twice. */
        boolean done;
        /** When someone who isn't the holder last tried to touch him (one line a second at most). */
        int toldAt = -1000;

        Scene(ServerLevel city, StoryActorEntity peter, LastDayGuide.Goal goal) {
            this.city = city;
            this.peter = peter;
            this.goal = goal;
        }
    }

    private static @Nullable Scene scene;

    private WayBackPeter() {}

    // ------------------------------------------------------------------
    // Questions
    // ------------------------------------------------------------------

    public static boolean running() { return scene != null; }
    public static @Nullable Stage stage() { return scene == null ? null : scene.stage; }
    /** Peter in the road, or null. */
    public static @Nullable StoryActorEntity peter() { return scene == null ? null : scene.peter; }
    /** His talk, while it runs (tests). */
    public static @Nullable Dialogue.Talk talk() { return scene == null ? null : scene.talk; }

    /** Where Peter lies: where the film has him slide off the blade, on the road. */
    public static Vec3 spot(ServerLevel city) {
        Vec3 at = VisionGeometry.finale().peter(LastDayFinale.Finale.THRUST);
        return new Vec3(at.x, WayBackPast.stand(city, at), at.z);
    }

    // ------------------------------------------------------------------
    // The scene
    // ------------------------------------------------------------------

    /**
     * Sylar is beaten (one hit left, on one knee): he folds away, the hold stops draining, Peter is there in the road,
     * and everyone is told to go to him. {@code FrozenCityFight} calls it once he has knelt for a few seconds.
     */
    public static void begin(ServerLevel city, List<ServerPlayer> travellers) {
        end();
        Vec3 at = spot(city);
        Vec3 look = VisionGeometry.finale().peterLook(LastDayFinale.Finale.THRUST);
        float yaw = (float) (Mth.atan2(-(look.x - at.x), look.z - at.z) * Mth.RAD_TO_DEG);
        StoryActorEntity peter = StoryActorEntity.spawn(city, Role.PETER_WORN, at, yaw, WayBackPast.TAG);
        if (peter == null) return;
        peter.pose(Pose.DEAD);
        BlockPos p = BlockPos.containing(at);
        Scene next = new Scene(city, peter, new LastDayGuide.Goal(p,
                new BoundingBox(p.getX() - 72, p.getY() - 6, p.getZ() - 72, p.getX() + 72, p.getY() + 10, p.getZ() + 72)));
        scene = next;
        WayBackHold.calm();
        ServerPlayer holder = WayBackHold.holder();
        for (ServerPlayer t : travellers) {
            // The film's Peter stands down: this one is real now.
            PacketDistributor.sendToPlayer(t, new TimeIntroPayload(TimeIntroPayload.PAST_PETER));
            t.sendSystemMessage(Component.translatable(t == holder ? "wayback.heroesevolved.peter_go_self" : "wayback.heroesevolved.peter_go",
                    holder == null ? Component.literal("?") : holder.getName()).withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.ITALIC));
        }
    }

    /** Every tick of the moment after Sylar is gone. */
    static void tick(ServerLevel city, List<ServerPlayer> travellers) {
        Scene s = scene;
        if (s == null) return;
        s.ticks++;
        s.guide.tick();
        // He doesn't move: time is stopped round him until the touch, and after it he's on his knees.
        s.peter.setDeltaMovement(Vec3.ZERO);
        if (s.stage == Stage.GOING) {
            for (ServerPlayer p : travellers)
                s.guide.guide(city, p, p.distanceToSqr(s.peter) <= THERE * THERE ? null : s.goal);
        }
    }

    /**
     * Right-clicking Peter: the holder's touch brings him in; anyone else is told it has to be the holder. Highest, so
     * the city's own handler (which cancels every touch in the memory) never hides him.
     */
    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.HIGHEST)
    public static void interact(PlayerInteractEvent.EntityInteract event) {
        Scene s = scene;
        if (s == null || event.getTarget() != s.peter || !(event.getEntity() instanceof ServerPlayer player)) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (event.getHand() != InteractionHand.MAIN_HAND || s.stage != Stage.GOING) return;
        ServerPlayer holder = WayBackHold.holder();
        if (holder == null || player != holder) {
            if (s.ticks - s.toldAt < 20) return;
            s.toldAt = s.ticks;
            player.sendSystemMessage(Component.translatable("wayback.heroesevolved.peter_holder_only",
                    holder == null ? Component.literal("?") : holder.getName()).withStyle(ChatFormatting.GRAY));
            return;
        }
        touch(player);
    }

    /** The stopped time's touch: Peter comes in, drags in a breath and gets to his knees, and talks. */
    public static boolean touch(ServerPlayer holder) {
        Scene s = scene;
        if (s == null || s.stage != Stage.GOING) return false;
        MinecraftServer server = holder.server;
        List<ServerPlayer> travellers = WayBack.travellers(server);
        // The touch: the stopped clock round him cracks, the way Still World lets a companion in.
        com.jayptucker.heroesevolved.time.TimeGeometry.show(s.city, Piece.TIME_RELEASE, s.peter.position(), s.peter.getEyePosition(), 1, s.peter);
        s.city.playSound(null, s.peter.blockPosition(), ModSounds.TIME_UNSLOW.get(), SoundSource.PLAYERS, 1, 1.2F);
        s.peter.pose(Pose.KNEEL);
        s.guide.clear(travellers);
        // Everyone hears him: whoever is still up the street (the holder too, touching him from the console) is drawn in
        // round him, in a half ring on the side the holder came from.
        Vec3 centre = s.peter.position();
        Vec3 from = holder.position().subtract(centre).multiply(1, 0, 1);
        double facing = from.lengthSqr() < 0.01 ? 0 : Math.atan2(from.z, from.x);
        List<ServerPlayer> group = new ArrayList<>();
        int ring = 0;
        for (ServerPlayer p : travellers) {
            if (!p.isAlive()) continue;
            group.add(p);
            if (p.distanceToSqr(centre) <= GATHER * GATHER) continue;
            // Peter lies at the held blast's edge: a spot in its dust would set them alight, so the ring skips those.
            Vec3 to = null;
            for (int tries = 0; tries < 12 && to == null; tries++, ring++) {
                double angle = facing + (ring % 2 == 0 ? 1 : -1) * ((ring + 1) / 2) * 0.6;
                Vec3 spot = centre.add(Math.cos(angle) * 2.2, 0, Math.sin(angle) * 2.2);
                if (!WayBackDust.inside(spot, CLEAR)) to = spot;
            }
            if (to == null) to = centre.add(centre.subtract(IntroBlast.CENTER).multiply(1, 0, 1).normalize().scale(2.2));
            p.teleportTo(s.city, to.x, WayBackPast.stand(s.city, to), to.z, p.getYRot(), p.getXRot());
            if (p instanceof net.neoforged.neoforge.common.util.FakePlayer) p.moveTo(to.x, WayBackPast.stand(s.city, to), to.z);
            ScreenTintPayload.send(p, 0x907E58B8, 14, ScreenTintPayload.Style.FLASH);
            p.playNotifySound(ModSounds.TIME_BLINK.get(), SoundSource.PLAYERS, .8F, 1.2F);
        }
        s.peter.face(holder.getEyePosition());
        s.stage = Stage.TALKING;
        Scene at = s;
        s.talk = Dialogue.group(holder, group, s.peter, name(), VOICE, talk(s, holder), () -> {
            if (scene != at) return;
            // Walked out of before it was decided: he waits, conscious, on his knees for the holder to talk to him again.
            if (at.stage == Stage.TALKING) at.stage = Stage.GOING;
            // Decided, but the box shut before his last lines ran out (Escape, walking off, logging out): the vote still
            // stands. Its ending used to run only on the last page, so the scene was stuck with nothing draining and
            // nobody able to touch him (December 2026 review).
            else if (at.stage == Stage.DECIDED && !at.done) {
                if (at.taken) take(at); else leave(at);
            }
        }).again(() -> scene == at && at.stage == Stage.GOING);
        return true;
    }

    static Component name() { return Component.literal(Role.PETER.display).withStyle(Role.PETER.color); }

    /**
     * His talk: Claire gone from the hall (he notices first: the last he saw before the stop was her, through the breach,
     * in Noah's arms), who are you, don't save me, the loophole, and the vote. The lines are our own.
     */
    private static Dialogue.Script talk(Scene s, ServerPlayer lead) {
        StoryActorEntity peter = s.peter;
        return new Dialogue.Script()
                .narrate(Component.translatable("wayback.heroesevolved.peter_breath"))
                .say("Claire.", () -> { peter.face(WayBackMoment.streetMouth()); peter.pose(Pose.KNEEL); })
                .say("She was right there. Through the hole, in Noah's arms. I was looking right at her.")
                .say("Now he's holding nobody. Where is she?")
                .say("...You.", () -> { peter.face(lead.getEyePosition()); peter.pose(Pose.KNEEL); })
                .say("I saw you. A few minutes ago, down the street. You asked me about the man under the rubble.")
                .ask("Who are you? How are you moving? Nothing's moving.", () -> peter.pose(Pose.TALK),
                        Dialogue.option("We came back for you. From a long way after tonight.", t -> t
                                .say("After tonight.")
                                .say("Then you already know how this ends.", () -> peter.pose(Pose.KNEEL))),
                        Dialogue.option("Someone who owes you.", t -> t
                                .say("Owes me? I don't even know you.")
                                .say("...But you know how this ends. I can see it on you.", () -> peter.pose(Pose.KNEEL))))
                .say("So listen to me. Don't do what you came here to do.")
                .say("If I walk off this street, everything after it changes. Every day after tonight, every person in it. You pull one thread and the whole thing comes apart.")
                .ask("You don't understand. If I leave this street, everything after it...", () -> peter.pose(Pose.TALK),
                        Dialogue.option("Nothing after it has you in it. You died here. Nobody saw you again, ever. Take you out of this second and nothing downstream ever notices.", t -> t
                                .say("...A loophole.", () -> peter.pose(Pose.KNEEL))
                                .say("You came all this way for a loophole.")
                                .say("I still think you should leave me. But it's your call. It was always going to be.")))
                .vote("Then decide. All of you.", () -> peter.pose(Pose.KNEEL), VOTE_TICKS,
                        Dialogue.option("Let Peter die", t -> lastWords(s, t)),
                        Dialogue.option("Take Peter with you", t -> taken(s, t)));
    }

    /** Left, as he asked: his last words (Claire, and the drawing), then the holder lets go. */
    private static void lastWords(Scene s, Dialogue.Script t) {
        StoryActorEntity peter = s.peter;
        t.then(() -> { s.stage = Stage.DECIDED; s.taken = false; })
                .say("Okay. Okay. That's the right call.", () -> peter.pose(Pose.KNEEL))
                .say("Listen. Claire. Whoever took her, wherever he put her, she's going to need someone.")
                .say("A week ago I drew something in my sleep. I woke up with charcoal on my hands and a picture I didn't make.", () -> peter.pose(Pose.TALK))
                .say("It was her. In a room made of bones, under ribs bigger than buildings, and above it a hole in the sky that kept falling away.")
                .say("She was in a cage, hung up over something with three heads. Every time it got hurt, it drank from her. And she healed. And it drank again.")
                .say("There was a second page. Three skulls on a cross of dark sand, and the air tearing open behind it.")
                .say("I never knew when it was. But if you're from after this... get her out of there.", () -> peter.pose(Pose.KNEEL))
                .then(() -> leave(s));
    }

    /** Taken: he holds on, and everyone goes home together. */
    private static void taken(Scene s, Dialogue.Script t) {
        StoryActorEntity peter = s.peter;
        t.then(() -> { s.stage = Stage.DECIDED; s.taken = true; })
                .say("...Okay.", () -> peter.pose(Pose.KNEEL))
                .say("Then don't let go of me. And then we find Claire.")
                .then(() -> take(s));
    }

    private static void leave(Scene s) {
        if (s.done) return;
        s.done = true;
        s.stage = Stage.DECIDED;
        s.taken = false;
        MinecraftServer server = s.city.getServer();
        java.util.List<ServerPlayer> there = WayBack.travellers(server);
        PeterHome.left(server, there);
        award(there, LEFT);
        WayBackHold.release(server, WayBack.Ending.PETER_LEFT, "wayback.heroesevolved.peter_let_go");
    }

    private static void take(Scene s) {
        if (s.done) return;
        s.done = true;
        s.stage = Stage.DECIDED;
        s.taken = true;
        MinecraftServer server = s.city.getServer();
        s.savers.clear();
        java.util.List<ServerPlayer> there = WayBack.travellers(server);
        for (ServerPlayer p : there) s.savers.add(p.getUUID());
        award(there, TAKEN);
        com.jayptucker.heroesevolved.time.TimeGeometry.show(s.city, Piece.TIME_RELEASE, s.peter.position(), s.peter.getEyePosition(), 2, s.peter);
        s.city.playSound(null, s.peter.blockPosition(), SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, 1, 1.3F);
        WayBack.home(server, WayBack.Ending.PETER_TAKEN);
    }

    /** The choice's advancements (hidden until earned): everyone there when Peter was taken home, or left as he asked. */
    public static final String TAKEN = "time/peter_taken", LEFT = "time/peter_left";

    static void award(java.util.List<ServerPlayer> players, String id) {
        for (ServerPlayer p : players) {
            var advancement = p.server.getAdvancements().get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, id));
            if (advancement != null) p.getAdvancements().award(advancement, "chosen");
        }
    }

    /**
     * How the trip ends if it is cut short now, once everyone has voted: what they chose is carried out at once, if his last
     * lines were still running. Null before the vote. Without it a holder who left during his last words (or in the dust
     * after them), or a server that stopped there, threw the win away: Peter was left, and Sylar had to be beaten again.
     */
    static @Nullable WayBack.Ending settled() {
        Scene s = scene;
        if (s == null || s.stage != Stage.DECIDED) return null;
        // (Taking him brings everyone home itself, so there is nothing left of the trip for the caller to end.)
        if (!s.done) { if (s.taken) take(s); else leave(s); }
        return s.taken ? WayBack.Ending.PETER_TAKEN : WayBack.Ending.PETER_LEFT;
    }

    /** Everyone is home ({@link WayBack#home}): taken, Peter lands beside the Space-Time owner. The scene is over either way. */
    static void home(MinecraftServer server, @Nullable ServerPlayer owner, WayBack.Ending ending) {
        Scene s = scene;
        if (s == null) return;
        if (ending == WayBack.Ending.PETER_TAKEN && s.taken) PeterHome.arrive(server, owner, s.savers);
        end();
    }

    /** The scene's Peter goes (the moment's clean-up, a new scene, the console). */
    static void end() {
        Scene s = scene;
        scene = null;
        if (s == null) return;
        if (s.talk != null && !s.talk.over()) Dialogue.end(s.talk);
        if (!s.peter.isRemoved()) s.peter.discard();
    }

    // ------------------------------------------------------------------
    // Admin
    // ------------------------------------------------------------------

    static String status() {
        Scene s = scene;
        if (s == null) return "";
        return switch (s.stage) {
            case GOING -> "Sylar is gone; everyone is going to Peter (the holder right-clicks him)";
            case TALKING -> s.talk != null && s.talk.voting() ? "everyone is voting on Peter" : "Peter is talking";
            case DECIDED -> s.taken ? "Peter is taken; everyone is going home" : "Peter is left; the dust is coming";
        };
    }

    /** The console's Touch Peter: the holder's touch, wherever they stand. */
    static String touchNow(MinecraftServer server) {
        if (scene == null) return "Peter isn't in the road yet (Sylar has to be beaten first: wayback sylar beat).";
        ServerPlayer holder = WayBackHold.holder();
        if (holder == null) return "Nobody is holding the moment.";
        return touch(holder) ? "Peter is brought into the stopped time and talks to " + holder.getName().getString() + "." : "Peter is already talking.";
    }
}

package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.PowerCombos;
import com.jayptucker.heroesevolved.cutscene.Cutscene;
import com.jayptucker.heroesevolved.cutscene.Cutscenes;
import com.jayptucker.heroesevolved.cutscene.Rehearsal;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.endgame.LastCut;
import com.jayptucker.heroesevolved.events.AwakeningService;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.GirdersPayload;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.redshift.FirstRun;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Pose;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Role;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.story.dialogue.Speech;
import com.jayptucker.heroesevolved.time.intro.TimeIntroService;
import com.jayptucker.heroesevolved.town.FirstTown;
import com.jayptucker.heroesevolved.town.PictureHouse;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.reborn.GirdersGeometry.*;

/**
 * "NO!" (docs/volume-two-chapter-one.md): the end of Lily's tour. She talks them past the picture house, the rope goes, and
 * the one Redshift sleeps in runs. The film is {@link GirdersGeometry}'s beats: this moves the people in it (they are really
 * there, and really run), wakes the power, brings the iron down for good ({@link PictureHouse#fall}) and then has everyone talk
 * where they stand, until {@link Leaving} takes them out of town.
 *
 * <ul>
 *   <li>It starts when everyone the story waits for is there, by day. Broken off before the iron lands (the runner's game
 *   stopped, the server did), nothing has happened: the load hangs there again, and it starts over once they are all back.</li>
 *   <li>With nobody here who has Redshift it doesn't begin ({@link Team}). Only if an admin lets them through, or starts it,
 *   whoever stands nearest runs, on their own two feet, and nothing wakes.</li>
 *   <li>With the film switched off, or skipped by everyone, all of it has happened at once.</li>
 * </ul>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Girders {
    /** Everyone has to be this near where they stand for it. */
    static final double REACH = 9;
    /** The film's own voice for whoever shouts from the scaffolding. */
    private static final Component BUILDER = Component.literal("Somebody up on the scaffolding");

    private enum Doing { NOTHING, WAITING, FILM, TALKING }
    private static Doing doing = Doing.NOTHING;
    private static @Nullable Scene scene;
    /** What is being said in the street after it. */
    private static Dialogue.@Nullable Talk talk;
    private static int since;

    private Girders() {}

    /** One playing of it: the story's, or the console's showing to one player ({@code show}), which changes nothing. */
    static final class Scene {
        final ServerLevel world;
        final PictureHouse.Spot spot;
        final StoryActorEntity lily;
        final ServerPlayer runner;
        /** Their Redshift wakes here. */
        final boolean wakes;
        /** They have it by the time they run, so their light falls behind. */
        final boolean light;
        final boolean show;
        /** Where the runner stands, in the drawing. */
        final Vec3 from;
        final List<ServerPlayer> everyone;
        final Map<UUID, ServerPlayer> watching = new LinkedHashMap<>();
        int t = -1;
        private boolean woke, ran, fell;

        Scene(ServerLevel world, PictureHouse.Spot spot, StoryActorEntity lily, List<ServerPlayer> everyone, ServerPlayer runner, boolean show) {
            this.world = world;
            this.spot = spot;
            this.lily = lily;
            this.runner = runner;
            this.show = show;
            this.everyone = everyone;
            wakes = !show && asleep(runner);
            light = wakes || !show && NewPowers.wields(runner, NewPowers.REDSHIFT);
            from = mark(0);
        }
        Vec3 at(Vec3 in) { return spot.at(in.x, in.y, in.z); }
        void sound(Vec3 in, SoundEvent sound, float volume, float pitch) {
            Vec3 at = at(in);
            if (show) runner.playNotifySound(sound, SoundSource.BLOCKS, volume, pitch);
            else world.playSound(null, at.x, at.y, at.z, sound, SoundSource.BLOCKS, volume, pitch);
        }
    }

    // ------------------------------------------------------------------
    // Asked
    // ------------------------------------------------------------------

    /** Whether {@code p} is watching it now ({@code cutscene/CutsceneGuard}). */
    public static boolean watching(ServerPlayer p) { return scene != null && scene.watching.containsKey(p.getUUID()); }
    static boolean playing() { return doing != Doing.NOTHING; }
    /** Ticks into the film, or -1 (tests, previews, the console). */
    public static int ticks() { return scene == null ? -1 : scene.t; }

    /** Whether Redshift sleeps in {@code p}. */
    static boolean asleep(ServerPlayer p) { return NewPowers.REDSHIFT.getPath().equals(AwakeningService.dormantPower(p)); }

    /** Who runs: whoever Redshift sleeps in, else whoever has it awake, else whoever is nearest her. */
    static @Nullable ServerPlayer runner(List<ServerPlayer> round) {
        for (ServerPlayer p : round) if (asleep(p)) return p;
        for (ServerPlayer p : round) if (NewPowers.wields(p, NewPowers.REDSHIFT)) return p;
        return round.isEmpty() ? null : round.getFirst();
    }

    // ------------------------------------------------------------------
    // Getting them there
    // ------------------------------------------------------------------

    /** The tour is over, and she has turned round to talk to them: it can begin. */
    static void begin(ServerLevel world) {
        if (playing() || PictureHouse.spot(world) == null) return;
        doing = Doing.WAITING;
        since = world.getServer().getTickCount();
        Lily.lend(true);
        // (A world shut between the rope and the iron was saved with nothing hanging there.)
        PictureHouse.hang(world, true);
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (doing == Doing.FILM && scene != null) {
            if (step(scene)) played(server);
            return;
        }
        if (server.getTickCount() % 10 != 6 || doing == Doing.TALKING) return;
        ServerLevel world = NewWorld.world(server);
        // (The console may have moved the story with nobody near the picture house: its street is put right once it is there.)
        if (scene == null && world != null && Reborn.on(server) && PictureHouse.fallen(world) != Reborn.from(server, Beat.GIRDERS)) PictureHouse.fall(world, Reborn.from(server, Beat.GIRDERS));
        boolean due = world != null && Reborn.at(server, Beat.TOUR) && Tour.next(server) == null && !PictureHouse.fallen(world);
        if (doing == Doing.NOTHING) { if (due && day(world) && !Tour.going() && !PeterScene.playing() && Lily.actor() != null) begin(world); return; }
        if (!due) { over(); return; }
        gather(world);
    }

    private static boolean day(ServerLevel world) { long time = world.getDayTime() % 24_000; return time >= Lily.OUT && time < Lily.IN; }

    private static void gather(ServerLevel world) {
        PictureHouse.Spot spot = PictureHouse.spot(world);
        StoryActorEntity lily = Lily.actor();
        if (spot == null || lily == null || !PictureHouse.up(world)) { over(); return; }
        Vec3 stands = at(spot, STARTS), middle = at(spot, ROUND);
        if (lily.position().distanceToSqr(stands) > 1.5) {
            if (lily.arrived() || lily.getNavigation().isDone()) lily.walkTo(stands, Tour.PACE);
            if (world.getServer().getTickCount() - since > 20 * 15) lily.place(stands, 0);
        }
        List<BlockPos> marks = FirstTown.marked(world, "girders_player");
        if (!Gathering.here(world, "girders", Team.Quest.GIRDERS, middle, REACH, marks, lily.speakerName(), lily.voice(), "I'm by the picture house, and I haven't finished. Are you coming?")) {
            if (lily.arrived()) Tour.with(world, lily).stream().findFirst().ifPresent(p -> lily.face(p.position()));
            // Dark, and still not all here: she goes home, and it waits for the morning.
            if (!day(world)) over();
            return;
        }
        List<ServerPlayer> round = Gathering.round(world, middle, REACH + 2);
        if (round.isEmpty() || round.stream().anyMatch(p -> Dialogue.of(p) != null) || !Team.may(world.getServer(), round, Team.Quest.GIRDERS)) return;
        play(world, spot, lily, round);
    }
    private static Vec3 at(PictureHouse.Spot spot, Vec3 in) { return spot.at(in.x, in.y, in.z); }

    /** Everyone is stood in it, and it begins. */
    static void play(ServerLevel world, PictureHouse.Spot spot, StoryActorEntity lily, List<ServerPlayer> round) {
        ServerPlayer runner = runner(round);
        if (runner == null) return;
        List<ServerPlayer> all = new ArrayList<>(round);
        all.remove(runner);
        all.addFirst(runner);
        scene = new Scene(world, spot, lily, all, runner, false);
        doing = Doing.FILM;
        PictureHouse.hang(world, true);
        for (int i = 0; i < all.size(); i++) stand(scene, all.get(i), i);
        if (!Cutscenes.on(Cutscene.GIRDERS)) { finish(scene); played(world.getServer()); return; }
        for (ServerPlayer p : all) scene.watching.put(p.getUUID(), p);
        send(scene);
    }

    private static void stand(Scene s, ServerPlayer p, int i) {
        TimeIntroService.suspendPowers(p);
        LastCut.down(p);
        p.closeContainer();
        Gathering.put(p, s.world, s.at(mark(i)), s.at(UNDER).add(0, 1.4, 0));
    }

    private static void send(Scene s) {
        // Everyone in it, the runner last (the lens goes along the first few faces, and stops on theirs).
        List<Integer> faces = new ArrayList<>(s.everyone.stream().skip(1).limit(GirdersPayload.MOST - 1).map(ServerPlayer::getId).toList());
        faces.add(s.runner.getId());
        GirdersPayload film = GirdersPayload.girders(s.world.getGameTime() + 1, s.spot, s.lily.getId(), faces, s.light || s.show);
        for (ServerPlayer p : s.watching.values()) PacketDistributor.sendToPlayer(p, film);
        // Whoever else is in the street sees it come down too.
        if (!s.show) for (ServerPlayer p : s.world.players()) if (!s.watching.containsKey(p.getUUID()) && p.position().distanceToSqr(s.at(UNDER)) < 96 * 96) PacketDistributor.sendToPlayer(p, film.passing());
    }

    // ------------------------------------------------------------------
    // The film, tick by tick
    // ------------------------------------------------------------------

    /** One tick of it. True once it has played out, or nobody is left watching. */
    private static boolean step(Scene s) {
        s.watching.values().removeIf(p -> p.hasDisconnected() || !p.isAlive() || p.level() != s.world);
        if (!s.lily.isAlive() || s.runner.hasDisconnected() || !s.runner.isAlive() || s.runner.level() != s.world) {
            if (s.fell) return true;
            broken(s);
            return false;
        }
        if (s.watching.isEmpty()) { finish(s); return true; }
        int t = ++s.t;
        for (ServerPlayer p : s.watching.values()) { p.fallDistance = 0; LastCut.down(p); }
        lily(s, t);
        people(s, t);
        if (t == ROPE) {
            loose(s);
            s.sound(WHEEL, ModSounds.REBORN_ROPE.get(), 2, 1);
        } else if (t == ROPE + 3) for (ServerPlayer p : s.watching.values()) Speech.aside(p, BUILDER, "Look out! Below!");
        else if (t == SLOW + 4 && s.wakes) wake(s);
        else if (t == IRON) land(s);
        return t >= END;
    }

    private static void lily(Scene s, int t) {
        int grab = grab(s.from);
        Vec3 at = t < grab ? GirdersGeometry.lily(t) : carried(t, s.from), look = t < ROPE + 6 ? mark(0) : t < grab ? new Vec3(at.x - .4, 9, at.z) : t < OUT ? s.from : UNDER;
        Vec3 stands = s.at(at), to = s.at(look);
        float yaw = yaw(to.subtract(stands)), pitch = t >= ROPE + 6 && t < grab ? -50 : 0;
        s.lily.hang(stands, yaw, pitch);
        Pose pose = t < ROPE + 2 ? Pose.TALK : t < grab ? Pose.STARTLE : t < OUT - 5 ? Pose.CARRIED : t < IRON - 2 ? Pose.IDLE : t < IRON + 26 ? Pose.STARTLE : Pose.IDLE;
        if (s.lily.pose() != pose) s.lily.pose(pose);
        if (t == 6) say(s, s.lily, "There'll be a new one every week. You sit in the dark with everybody, and nobody minds if you cry.", false);
        if (t == 86) say(s, s.lily, (OldPeter.here(s.world.getServer()) ? "Pete" : "Dad") + " says there used to be ones with", false);
    }

    private static void people(Scene s, int t) {
        if (t == LOOK - 8) for (ServerPlayer p : s.everyone) if (s.watching.containsKey(p.getUUID())) ArmPosePayload.show(p, ArmPose.RS_LOOK_UP, (p == s.runner ? NO : BACK) - t);
        if (t == NO) {
            ArmPosePayload.show(s.runner, ArmPose.RS_NO, RUN - NO);
            for (ServerPlayer p : s.watching.values()) Speech.say(p, s.runner, s.runner.getDisplayName(), 100, "NO!", true);
        }
        // Something was in the way, or their connection was: they aren't left under it.
        if (t == BACK && s.runner.position().distanceTo(s.at(SAFE)) > 1.5) {
            HeroesEvolved.LOGGER.info("Chapter One: {} ran, and was {} blocks short of clear of the girders", s.runner.getGameProfile().getName(), Math.round(s.runner.position().distanceTo(s.at(SAFE)) * 10) / 10.0);
            Gathering.put(s.runner, s.world, s.at(SAFE), s.at(UNDER).add(0, 1, 0));
        }
        if (t < RUN - 1 || t > OUT) return;
        if (s.light) {
            if (t == RUN - 1) FirstRun.ready(s.runner);
            else if (t == RUN) {
                List<Vec3> way = new ArrayList<>();
                for (int k = 0; k <= 24; k++) way.add(s.at(GirdersGeometry.runner(RUN + (OUT - RUN) * k / 24F, s.from)));
                FirstRun.begin(s.runner, way, OUT - RUN);
            }
        } else if (t >= RUN) {
            PowerCombos.glide(s.runner, s.at(GirdersGeometry.runner(t, s.from)), s.at(GirdersGeometry.runner(t + 1, s.from)));
            if (t == OUT) PowerCombos.still(s.runner);
        }
        if (t == grab(s.from) - 3) ArmPosePayload.show(s.runner, ArmPose.RS_CRADLE, OUT - 2 - t);
    }

    private static void say(Scene s, StoryActorEntity who, String line, boolean shout) { who.say(line, shout, s.watching.values(), null); }
    static float yaw(Vec3 way) { return (float) Math.toDegrees(Math.atan2(-way.x, way.z)); }

    /** The rope has gone: from here the load is drawn falling, and isn't there to stand under. */
    private static void loose(Scene s) {
        if (s.show) PictureHouse.show(s.runner, PictureHouse.Seen.FALLING);
        else PictureHouse.hang(s.world, false);
    }

    /** Redshift wakes in the runner: this scene is its awakening, so its own doesn't play. */
    private static void wake(Scene s) {
        if (s.woke) return;
        s.woke = true;
        s.runner.setData(ModDataAttachments.POWER_INTRO_HISTORY, s.runner.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(NewPowers.REDSHIFT));
        AwakeningService.awakenAssigned(s.runner);
    }

    /** The iron is in the street. */
    private static void land(Scene s) {
        s.fell = true;
        s.sound(UNDER, ModSounds.REBORN_IRON.get(), 4, 1);
        if (s.show) { PictureHouse.show(s.runner, PictureHouse.Seen.FALLEN); return; }
        PictureHouse.fall(s.world, true);
        CameraShakePayload.sendAround(s.world, s.at(UNDER), 40, 1.6F, 26);
        MinecraftServer server = s.world.getServer();
        fell(server, 0);
        Reborn.go(server, Beat.GIRDERS);
        Reborn.credit(server, Deed.GIRDERS);
    }

    /** They fell {@code days} days ago, for whatever counts from it. */
    static void fell(MinecraftServer server, int days) {
        RebornData d = RebornData.get(server);
        d.fell = com.jayptucker.heroesevolved.village.Days.clock(server.overworld()) - days * com.jayptucker.heroesevolved.village.Days.DAY;
        d.setDirty();
    }

    /** All that was left of it happens now: skipped by everyone, or switched off. */
    private static void finish(Scene s) {
        if (s.wakes) wake(s);
        FirstRun.stop(s.runner);
        PowerCombos.still(s.runner);
        if (!s.fell) land(s);
        Gathering.put(s.runner, s.world, s.at(SAFE), s.at(UNDER).add(0, 1, 0));
        s.t = END;
    }

    /** It broke off before the iron came down: none of it has happened. */
    private static void broken(Scene s) {
        PictureHouse.hang(s.world, true);
        for (ServerPlayer p : s.watching.values()) PacketDistributor.sendToPlayer(p, GirdersPayload.STOP);
        FirstRun.stop(s.runner);
        if (s.lily.isAlive()) { s.lily.land(); s.lily.pose(Pose.IDLE); }
        scene = null;
        doing = Doing.WAITING;
    }

    /** {@code p} skipped it on their screen. */
    public static void skipped(ServerPlayer p) { if (scene != null) scene.watching.remove(p.getUUID()); }

    // ------------------------------------------------------------------
    // After it, where they stand
    // ------------------------------------------------------------------

    private static void played(MinecraftServer server) {
        Scene s = scene;
        scene = null;
        if (s == null) return;
        doing = Doing.TALKING;
        s.lily.land();
        s.lily.pose(Pose.IDLE);
        s.lily.face(s.runner.position());
        Leaving.ready(s.world, s.spot);
        talk(s.world, s.spot, s.runner, 0);
    }

    private static void talk(ServerLevel world, PictureHouse.Spot spot, ServerPlayer runner, int tries) {
        MinecraftServer server = world.getServer();
        StoryActorEntity lily = Lily.actor();
        List<ServerPlayer> round = Gathering.round(world, at(spot, UNDER), 20);
        ServerPlayer lead = round.contains(runner) ? runner : round.stream().filter(p -> lily != null && p.distanceToSqr(lily) < 64).findFirst().orElse(null);
        // (Nobody left near her to say it to: they know where the barn is, and she is shaken but well.)
        if (lily == null || lead == null || tries > 2) { over(); return; }
        Dialogue.Talk now = talk = Dialogue.group(lead, round, lily, lily.speakerName(), lily.voice(), script(world, spot, lily, lead, runner), null);
        now.again(() -> Reborn.at(server, Beat.GIRDERS));
        Tour.ended(server, now, () -> {
            talk = null;
            if (now.broken()) { talk(world, spot, runner, tries + 1); return; }
            List<ServerPlayer> go = Gathering.round(world, at(spot, UNDER), 24);
            over();
            if (!go.isEmpty()) Leaving.begin(world, spot, go);
        });
    }

    /** What is said there: Lily to the one who had her, and then Peter, or in a world without him nobody but her. */
    static Dialogue.Script script(ServerLevel world, PictureHouse.Spot spot, StoryActorEntity lily, ServerPlayer lead, ServerPlayer runner) {
        Dialogue.Script s = new Dialogue.Script();
        Component name = runner.getDisplayName();
        s.narrate(Component.translatable("reborn.heroesevolved.girders.dust", name));
        s.say("You were over there. You were over there, and then you were... How did you do that?", () -> { lily.pose(Pose.TALK); lily.face(runner.position()); });
        s.ask("How did you do that?", () -> lily.pose(Pose.IDLE),
                Dialogue.option("Please don't tell anyone.", then -> {}), Dialogue.option("Not even your dad.", then -> {}));
        s.say("Not even Dad? He'd love it. He'd want to measure you. ...Okay. Okay! I never saw a thing.", () -> lily.pose(Pose.TALK));
        s.then(() -> lily.pose(Pose.IDLE));
        if (!OldPeter.here(world.getServer())) {
            s.narrate(Component.translatable("reborn.heroesevolved.girders.shops"));
            s.say("They're coming to look. They'll want to know how, and they'll want to hold on to you while they think about it.", () -> lily.face(at(spot, UNDER)));
            s.ask("There's a barn past the last lamp, in the wheat. Nobody goes there. Just lay low for a while. I'll say a rope went. A rope did go!", () -> { lily.pose(Pose.TALK); lily.face(runner.position()); },
                    Dialogue.option("What about you?", then -> {}), Dialogue.option("Come with us.", then -> {}));
            s.say("I live here! I'm fine. I'm all right. Go.");
            return s;
        }
        s.then(() -> {
            OldPeter.lend(true);
            StoryActorEntity peter = OldPeter.bring(world, BlockPos.containing(at(spot, SAFE.add(6, 0, -.6))));
            if (peter == null) return;
            peter.place(at(spot, SAFE.add(6, 0, -.6)), 0);
            peter.walkTo(at(spot, SAFE.add(-.4, 0, -1.4)), 1.35);
        });
        s.narrate(Component.translatable("reborn.heroesevolved.girders.peter", name));
        s.then(() -> {
            StoryActorEntity peter = OldPeter.actor();
            if (peter == null) return;
            if (!peter.arrived()) peter.place(at(spot, SAFE.add(-.4, 0, -1.4)), 0);
            peter.face(runner.position());
            peter.pose(Pose.REACH);
        });
        Component him = Component.literal("Peter").withStyle(Role.PETER_OLD.color);
        s.by(OldPeter::actor, him, 88).say("We have to leave. Now. All of us.");
        s.narrate(Component.translatable("reborn.heroesevolved.girders.shops"));
        s.by(OldPeter::actor, him, 88);
        s.ask("They don't know what they saw yet. Be gone before they do. There's a barn past the last lamp, in the wheat. It's mine. Just lay low for a while.", () -> pose(Pose.TALK, runner),
                Dialogue.option("What about Lily?", then -> {}), Dialogue.option("Come with us.", then -> {}));
        s.say("I'll take care of Lily. Go.", () -> pose(Pose.IDLE, runner));
        return s;
    }
    private static void pose(Pose pose, ServerPlayer to) {
        StoryActorEntity peter = OldPeter.actor();
        if (peter == null) return;
        peter.pose(pose);
        peter.face(to.position());
    }

    /** Everybody is given back. */
    static void over() {
        doing = Doing.NOTHING;
        scene = null;
        // The way to the barn was held for them: whoever hasn't run it by now walks it.
        if (!Leaving.playing()) Leaving.loose();
        Lily.lend(false);
        OldPeter.lend(false);
        StoryActorEntity lily = Lily.actor(), peter = OldPeter.actor();
        if (lily != null) { lily.land(); lily.pose(Pose.IDLE); }
        if (peter != null) peter.pose(Pose.IDLE);
    }

    // ------------------------------------------------------------------
    // The console, and being shown it
    // ------------------------------------------------------------------

    /** The console: it begins now, with whoever is in the new world stood in it; or, begun, all of it has happened. */
    static String skip(MinecraftServer server) {
        ServerLevel world = NewWorld.world(server);
        PictureHouse.Spot spot = world == null ? null : PictureHouse.spot(world);
        if (spot == null) return "There is no picture house: this world has no first town.";
        if (doing == Doing.FILM && scene != null) { finish(scene); for (ServerPlayer p : scene.watching.values()) PacketDistributor.sendToPlayer(p, GirdersPayload.STOP); played(server); return "The girders have come down, and Lily is safe."; }
        if (doing == Doing.TALKING) return "They are talking in the street.";
        if (!PictureHouse.up(world)) return "The picture house isn't up yet: somebody has to come near it first.";
        if (PictureHouse.fallen(world)) return "The girders have come down already.";
        List<ServerPlayer> round = world.players().stream().filter(p -> p.isAlive() && !p.isSpectator()).sorted(Comparator.comparingDouble(p -> p.position().distanceToSqr(at(spot, UNDER)))).toList();
        StoryActorEntity lily = Lily.actor();
        if (round.isEmpty() || lily == null) return "Nobody is near enough for it: go to the picture house first.";
        Lily.lend(true);
        play(world, spot, lily, round);
        return "\"NO!\" begins.";
    }

    /** Whatever plays of it stops, and what hasn't happened doesn't (the console told the story something else). */
    static void stop() {
        Scene s = scene;
        if (s != null) {
            for (ServerPlayer p : s.watching.values()) PacketDistributor.sendToPlayer(p, GirdersPayload.STOP);
            FirstRun.stop(s.runner);
            PowerCombos.still(s.runner);
            if (!s.fell) PictureHouse.hang(s.world, true);
        }
        if (talk != null) { Tour.forget(talk); Dialogue.end(talk); talk = null; }
        over();
    }

    /** One player is shown it on its own ({@code cutscene/Cutscenes}): a Lily of their own, and nothing falls for anyone else. */
    public static final class Showing implements Rehearsal {
        private @Nullable Scene s;
        @Override public @Nullable String refuses(ServerPlayer p) {
            ServerLevel world = NewWorld.world(p.server);
            return world == null || PictureHouse.spot(world) == null ? "this world has no first town" : playing() ? "it is happening now" : null;
        }
        @Override public void set(ServerPlayer p) {
            ServerLevel world = NewWorld.world(p.server);
            PictureHouse.Spot spot = PictureHouse.spot(world);
            Vec3 at = Girders.at(spot, mark(0));
            Cutscenes.place(p, world, at, yaw(Girders.at(spot, UNDER).subtract(at)), 0);
        }
        @Override public boolean ready(ServerPlayer p) { return PictureHouse.up(p.serverLevel()); }
        @Override public void begin(ServerPlayer p) {
            ServerLevel world = p.serverLevel();
            PictureHouse.Spot spot = PictureHouse.spot(world);
            StoryActorEntity her = StoryActorEntity.spawn(world, Role.LILY, Girders.at(spot, STARTS), 0, HeroesEvolved.MOD_ID + "_shown");
            if (her == null) return;
            // (The iron may be lying in the street already: they see it as it was.)
            PictureHouse.show(p, PictureHouse.Seen.STANDING);
            s = new Scene(world, spot, her, List.of(p), p, true);
            s.watching.put(p.getUUID(), p);
            send(s);
        }
        @Override public boolean tick(ServerPlayer p, int t) { return s == null || step(s); }
        @Override public void end(ServerPlayer p) {
            if (s == null) return;
            s.lily.discard();
            PowerCombos.still(p);
            PacketDistributor.sendToPlayer(p, GirdersPayload.STOP);
            if (p.level() == s.world) PictureHouse.show(p, PictureHouse.Seen.REAL);
            s = null;
        }
    }

    /** Nothing at all hurts whoever is watching. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void harm(LivingIncomingDamageEvent event) {
        if (scene != null && event.getEntity() instanceof ServerPlayer p && watching(p) && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) event.setCanceled(true);
    }

    /** The world is about to be saved for the last time: whatever of it hasn't happened is put back. */
    @SubscribeEvent public static void stopping(ServerStoppingEvent event) { if (scene != null && !scene.fell) PictureHouse.hang(scene.world, true); }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { doing = Doing.NOTHING; scene = null; talk = null; since = 0; }
}

package com.jayptucker.heroesevolved.time.intro;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.Ultimates;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.network.VisionReachPayload;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Role;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.effects.AbilityEffects;
import com.jayptucker.heroesevolved.network.AbilityEffectPayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.ScreenTintPayload;
import com.jayptucker.heroesevolved.network.TimeIntroPayload;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.time.TimeSlowService;
import com.jayptucker.heroesevolved.time.TimeStopService;
import com.jayptucker.heroesevolved.time.intro.city.CityGrid;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The Space-Time awakening's vision of Odessa (reworked December 2026, after the Last Day became the story's opening).
 * One shared scene at a time, with durable return tickets, everyone who came walking it together.
 *
 * <ol>
 * <li><b>The held moment</b> ({@link Phase#SWORD}): the Last Day's ending stopped dead the instant Sylar steps out of
 * nowhere behind Peter, Hiro's sword drawn back, the blast held three blocks off. The visitors arrive within sight of it
 * and may walk up; the world swims the nearer they come (from {@link VisionGeometry#BLUR_FROM} blocks). Sylar glints as
 * a finisher's target does and the Finisher key takes hold of the sword.</li>
 * <li><b>The grab</b> ({@link Phase#GRAB}): everyone reaches for it together, filmed from the side; at the touch time
 * spins back and throws them to Ted's side.</li>
 * <li><b>Ted's side</b> ({@link Phase#TED}): arriving north of ground zero with Ted already burning; Peter and Sylar
 * fighting overhead until Peter throws Sylar into a tower and dives in beside Ted. Whoever reaches Peter first asks if
 * he has saved the man down the street (he hasn't: the Last Day's rescue is where he goes now) and takes Ted on; then
 * Ted, holding it in, asks what they can do. Reaching for him to teleport him burns the hand before it gets close. His
 * last words, his wave throws everyone back, and he goes off.</li>
 * <li><b>The stop</b> ({@link Phase#STOPPED}): time stops for everyone at once with the fireball's edge a few blocks
 * off, then runs all of it back, the crowd, Peter, Ted and the visitors' own ghosts along everything they did, to the
 * moment before anyone came.</li>
 * <li><b>The beginning</b> ({@link Phase#BEGINNING}): held still there, Ted dazed on his feet in the plaza and Sylar
 * beside him with a hand on his shoulder: he brought him here. Whoever walks toward him starts time again
 * ({@link Phase#PUSH}): Sylar throws them off, and the power takes everyone home, together.</li>
 * </ol>
 */
public final class TimeIntroService {
    public static final ResourceKey<Level> DIMENSION = ResourceKey.create(Registries.DIMENSION,
            ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "time_fracture"));
    private static final ResourceLocation POWER = ResourceLocation.fromNamespaceAndPath(
            HeroesEvolved.MOD_ID, "time_manipulation");
    /** Ted's side: where the second act begins, up the avenue north of ground zero, facing it. */
    public static final Vec3 ARRIVAL = VisionGeometry.ARRIVAL;
    public static final Vec3 BLAST = IntroBlast.CENTER;
    /**
     * The crowd stands five city blocks north of the plan's own places, round the arrival and down toward the plaza;
     * when the sirens start it runs north, and the curious walk no nearer the light than {@link #CROWD_STARE_Z}.
     */
    public static final int CROWD_SHIFT = -160, CROWD_RUN_Z = -124, CROWD_STARE_Z = -94;
    /** How many people the Last Day's plan puts on the streets (and the Last Day's own crowd starts from it). */
    public static final int CROWD_SIZE = 40;
    /** How many of them live round Ted's side in the vision. */
    public static final int VISION_CROWD = 28;
    /** The grab: everyone's hands reach the sword at TOUCH; time has spun them back to Ted's side by THROWN. */
    public static final int GRAB_TOUCH = 30, GRAB_THROWN = 52;
    /** Nobody took the sword: after this long in the held moment, it takes them anyway. */
    public static final int SWORD_TIMEOUT = 20 * 60 * 4;
    /** Reaching for Ted: how long the hand burns before they're thrown back from him, and when it is hurt. */
    public static final int BURN_TICKS = 40;
    private static final int[] BURNS = {10, 18, 26};
    /** How much each burn takes; never past {@link #BURN_FLOOR} health. */
    private static final float BURN_DAMAGE = 3, BURN_FLOOR = 6;
    /** Nobody reached for Ted: he can't hold it any longer. */
    public static final int REACH_TIMEOUT = 20 * 90;
    /** Held at the beginning: if nobody walks toward Sylar, time comes back anyway; home this long after the push. */
    public static final int BEGINNING_TIMEOUT = 20 * 25, PUSH_TICKS = 28;
    /** However the visitors spend it, the vision never runs past this. */
    public static final int SCENE_CAP = 20 * 60 * 15;
    private static final String CROWD_TAG = "heroesevolved_time_intro_crowd";
    private static final ArrayDeque<Request> QUEUE = new ArrayDeque<>();
    private static Scene scene;
    private static boolean configured;

    /** Where the scene is. */
    public enum Phase { SWORD, GRAB, TED, STOPPED, BEGINNING, PUSH }

    /** Where Ted's side is: the fight overhead, Peter's talk, Peter going, Ted's talk, the reach, the burn, the last words, the wave, the light. */
    public enum Beat { FIGHT, PETER, PETER_GOES, TED, REACH, BURN, LAST, WAVE, BLAST }

    /** {@code origins} holds where a gathered player was taken from, which is where the vision sends them home. */
    /** @param asked by an operator: it is shown whether or not the owner has Space-Time, or has seen it */
    private record Request(UUID owner, List<UUID> group, Map<UUID, TimeIntroVisit> origins, boolean asked) {
        Request(UUID owner, List<UUID> group, Map<UUID, TimeIntroVisit> origins) { this(owner, group, origins, false); }
    }
    private static final class Scene {
        final UUID owner;
        final Set<UUID> visitors = new LinkedHashSet<>();
        /** While time is stopped, when it stopped for each visitor, and where they are held. */
        final Map<UUID, Integer> frozenAt = new HashMap<>();
        final Map<UUID, Vec3> frozenWhere = new HashMap<>();
        /** In the grab, where each is held reaching. */
        final Map<UUID, Vec3> reaching = new HashMap<>();
        VisionCrowd crowd;
        /** Where the one whose power it is goes home: everyone else lands beside them. */
        TimeIntroVisit ownerHome;
        int returned;
        VisionFight fight;
        int ticks;
        Phase phase = Phase.SWORD;
        int phaseAt;
        Beat beat = Beat.FIGHT;
        int beatAt;
        /** The scene tick act two began, Ted went off, and time stopped; and the rewind's length. */
        int act2At = -1, detonateAt = -1, stopAt = -1, rewind;
        /** Who took the sword, and who reached for Ted. */
        UUID grabber, reacher;
        /** Ticks a preview skipped the fight on by (its clock only). */
        int skip;
        /** How long Ted's last words take: the wave goes out when they're said, whoever is still listening. */
        int lastTicks;
        Dialogue.Talk talk;
        /**
         * A group's leader walked out of Peter's or Ted's talk (it ended for everyone): neither starts it again before
         * this tick, so the box doesn't snap back open under them; then whoever comes up to him starts it over.
         */
        int talkAgainAt = -1000;
        Scene(UUID owner) { this.owner = owner; }
    }

    private TimeIntroService() {}

    public static boolean isCity(Level level) { return level.dimension().equals(DIMENSION); }
    public static boolean isVisiting(ServerPlayer player) {
        return player.getData(ModDataAttachments.TIME_INTRO_VISIT).pending();
    }

    public static boolean isCurrentCrowd(Entity entity) {
        // By tag: a person is spawned before it joins the crowd's list.
        return scene != null && entity.getTags().contains(CROWD_TAG);
    }

    /** Waiting for the city after acquiring the power; the awakening shields them meanwhile. */
    public static boolean isQueued(ServerPlayer player) {
        return TimeGather.fetching(player) || QUEUE.stream().anyMatch(request -> request.owner.equals(player.getUUID()));
    }

    /** A vision is playing in the city right now. */
    public static boolean sceneRunning() { return scene != null; }

    /** Ticks into the current vision, or -1. */
    public static int sceneTicks() { return scene == null ? -1 : scene.ticks; }

    /** How many people the second act's crowd placed (those spawned too near Ted are left out), or 0 before it. */
    public static int crowdSize() { return scene == null || scene.crowd == null ? 0 : scene.crowd.people.size(); }

    /** Ticks into the second act (Ted's side), or -1 before it. */
    public static int actTicks() { return scene == null || scene.act2At < 0 ? -1 : scene.ticks - scene.act2At; }

    /** The scene's phase, or null with none playing. */
    public static Phase phase() { return scene == null ? null : scene.phase; }

    /** Where Ted's side is, or null with none playing. */
    public static Beat beat() { return scene == null ? null : scene.beat; }

    /** Peter, Ted or Sylar in the second act (for tests and previews), or null. */
    public static StoryActorEntity actor(Role role) {
        if (scene == null || scene.fight == null) return null;
        return switch (role) {
            case PETER -> scene.fight.peter();
            case TED -> scene.fight.ted();
            case SYLAR -> scene.fight.sylar();
            default -> null;
        };
    }

    /** Whether time has stopped for this visitor (held still while it all runs back). */
    public static boolean isFrozen(ServerPlayer player) {
        return scene != null && scene.frozenAt.containsKey(player.getUUID());
    }

    /** Whether this visitor's hand is in Ted's heat right now: the vision's one hurt (TimeIntroEvents lets it through). */
    public static boolean burning(ServerPlayer player) {
        return scene != null && scene.phase == Phase.TED && scene.beat == Beat.BURN && player.getUUID().equals(scene.reacher);
    }

    /**
     * The vision is watched, not played: nobody uses a power in the city, except travellers fighting Sylar in the way
     * back ({@code WayBack.fighting}; before his fight they rest, and {@code WayBack.pressInPast} still refuses slowing
     * and stopping time there).
     */
    public static boolean blocksPowers(ServerPlayer player) {
        return isVisiting(player) || isCity(player.level())
                && !com.jayptucker.heroesevolved.time.wayback.WayBack.fighting(player);
    }

    /** Called only after an unlocked assignment has actually been saved. */
    public static void acquired(ServerPlayer player, ResourceLocation ability) {
        // The Vibe owner's vision of the way back shows whoever owns Space-Time, known from now (time/wayback).
        if (POWER.equals(ability)) com.jayptucker.heroesevolved.time.wayback.WayBack.seen(player);
        if (!POWER.equals(ability) || player.getData(ModDataAttachments.TIME_INTRO_SEEN)) return;
        if (scene != null && scene.visitors.contains(player.getUUID())) {
            player.setData(ModDataAttachments.TIME_INTRO_SEEN, true);
            return;
        }
        if (isQueued(player)) return;
        // Capture the ten-block audience at acquisition, not after any city preparation/queue delay.
        List<UUID> group = player.serverLevel().players().stream()
                .filter(other -> other == player || other.distanceToSqr(player) <= 100)
                .map(ServerPlayer::getUUID).toList();
        if (!group.contains(player.getUUID())) { // Also supports server-side test players.
            group = new ArrayList<>(group);
            group.addFirst(player.getUUID());
        }
        // Everyone else online is fetched first, one fold at a time, and travels with the group.
        List<ServerPlayer> fetch = TimeGather.targets(player, group);
        if (!fetch.isEmpty()) {
            TimeGather.begin(player, fetch, group);
            return;
        }
        QUEUE.add(new Request(player.getUUID(), List.copyOf(group), Map.of()));
    }

    /** Called when a gather has fetched everyone: the group waits for the vision like any other audience. */
    static void enqueue(ServerPlayer owner, List<UUID> group, Map<UUID, TimeIntroVisit> origins) {
        QUEUE.add(new Request(owner.getUUID(), List.copyOf(group), Map.copyOf(origins)));
    }

    public static void login(ServerPlayer player) {
        if (player.getData(ModDataAttachments.PLAYER_SEEN_FUTURE_CITY))
            com.jayptucker.heroesevolved.time.TemporalStoryService.reach(player, com.jayptucker.heroesevolved.time.TemporalStoryService.VISION);
        // A traveller into the past goes home by the trip's own ticket, before the vision's fallback below. (Anyone a save
        // still leaves on the retired avenue was sent home already, by story/RetiredEpisodes.)
        com.jayptucker.heroesevolved.time.wayback.WayBack.recover(player);
        if (isVisiting(player) || isCity(player.level())) {
            returnHome(player, false);
        }
        PlayerAbilityService.getData(player).ability(POWER)
                .filter(progress -> progress.isUnlocked())
                .ifPresent(progress -> acquired(player, POWER));
    }

    public static void tick(MinecraftServer server) {
        TimeGather.tick(server);
        ServerLevel city = server.getLevel(DIMENSION);
        if (city == null) return;
        if (!configured) {
            // Secondary dimensions share game rules with the overworld; never change them here.
            city.setWeatherParameters(6000, 0, false, false);
            forceCity(city, false); // Also releases tickets left by an interrupted server.
            configured = true;
        }
        FractureCity cityData = FractureCity.get(city);
        // Prepare while the world is running, so natural awakenings usually jump immediately.
        cityData.tickBuild(city);
        if (scene == null) {
            // A vision waits for the way back and the Last Day to be done with the city; they share it.
            if (cityData.ready() && !com.jayptucker.heroesevolved.time.wayback.WayBack.usingCity()
                    && !com.jayptucker.heroesevolved.story.prologue.PrologueService.running()) startNext(server, city);
            return;
        }
        Scene current = scene;
        current.ticks++;
        current.visitors.removeIf(id -> {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player == null) return true; // Its saved ticket remains for reconnect recovery.
            if (!isCity(player.level())) {
                returnHome(player, false);
                return true;
            }
            Vec3 held = current.phase == Phase.STOPPED ? current.frozenWhere.get(id)
                    : current.phase == Phase.GRAB ? current.reaching.get(id) : null;
            if (held != null) {
                // Time has stopped (or they're reaching for the sword): nobody moves.
                if (player.position().distanceToSqr(held) > 0.01) player.teleportTo(city, held.x, held.y, held.z, player.getYRot(), player.getXRot());
                player.setDeltaMovement(Vec3.ZERO);
                player.fallDistance = 0;
                return false;
            }
            keepInside(city, player, current.phase);
            return false;
        });
        if (current.visitors.isEmpty()) {
            finish(server, city, false);
            return;
        }
        switch (current.phase) {
            case SWORD -> { if (current.ticks - current.phaseAt >= SWORD_TIMEOUT) grab(server, city, current, firstVisitor(server, current)); }
            case GRAB -> grabbing(server, city, current);
            case TED -> ted(server, city, current);
            case STOPPED -> { if (current.ticks - current.stopAt >= IntroBlast.FREEZE_TICKS + current.rewind) beginning(server, city, current); }
            case BEGINNING -> {
                StoryActorEntity sylar = current.fight == null ? null : current.fight.sylar();
                boolean near = false;
                for (ServerPlayer p : watchers(server, current))
                    near |= sylar != null && p.distanceToSqr(sylar) <= VisionGeometry.PUSH_FROM * VisionGeometry.PUSH_FROM;
                if (near || current.ticks - current.phaseAt >= BEGINNING_TIMEOUT) push(server, current);
            }
            case PUSH -> { if (current.ticks - current.phaseAt >= PUSH_TICKS) finish(server, city, true); }
        }
        if (scene == current && current.ticks >= SCENE_CAP) finish(server, city, true);
    }

    /**
     * Where the visitors may walk: in the held moment the avenue round the breach (no further north than Sylar's back);
     * at Ted's side the streets round the plaza, never nearer him than the heat lets them come.
     */
    private static void keepInside(ServerLevel city, ServerPlayer player, Phase phase) {
        double x = player.getX(), z = player.getZ();
        if (phase == Phase.SWORD) {
            double[] box = VisionGeometry.swordBox();
            x = Math.clamp(x, box[0], box[1]);
            z = Math.clamp(z, box[2], box[3]);
        } else if (phase == Phase.TED || phase == Phase.BEGINNING) {
            x = Math.clamp(x, VisionGeometry.TED_X0, VisionGeometry.TED_X1);
            z = Math.clamp(z, VisionGeometry.TED_Z0, VisionGeometry.TED_Z1);
            double d = IntroBlast.distance(x, z);
            if (phase == Phase.TED && d < VisionGeometry.HEAT) {
                Vec3 out = new Vec3(x - IntroBlast.CENTER.x, 0, z - IntroBlast.CENTER.z);
                out = out.lengthSqr() < 1e-4 ? new Vec3(0, 0, -1) : out.normalize();
                x = IntroBlast.CENTER.x + out.x * VisionGeometry.HEAT;
                z = IntroBlast.CENTER.z + out.z * VisionGeometry.HEAT;
            }
        } else return;
        double y = Math.clamp(player.getY(), CityGrid.STREET_Y - 1, 200);
        if (x != player.getX() || z != player.getZ() || y != player.getY()) {
            player.teleportTo(city, x, y, z, player.getYRot(), player.getXRot());
            player.setDeltaMovement(Vec3.ZERO);
            player.fallDistance = 0;
        }
    }

    // ------------------------------------------------------------------
    // Act one: the held moment, and the grab
    // ------------------------------------------------------------------

    /**
     * The Finisher key at one of the vision's beats ({@link VisionReachPayload}): the sword in the held moment, Ted at
     * his side once he has asked. The server checks the beat and the reach the prompt showed.
     */
    public static void reach(ServerPlayer player, int beat) {
        Scene current = scene;
        if (current == null || !current.visitors.contains(player.getUUID()) || !isCity(player.level())) return;
        ServerLevel city = player.serverLevel();
        if (beat == VisionReachPayload.SWORD && current.phase == Phase.SWORD && VisionGeometry.reachesSword(player.getEyePosition()))
            grab(player.server, city, current, player);
        else if (beat == VisionReachPayload.TED && current.phase == Phase.TED && current.beat == Beat.REACH
                && VisionGeometry.reachesTed(player.position()))
            burn(player.server, city, current, player);
    }

    /**
     * {@code who} takes hold of the sword: everyone is gathered round Sylar's sword hand, reaching for it with them, and
     * each is filmed from the side as their hands close on it.
     */
    private static void grab(MinecraftServer server, ServerLevel city, Scene current, ServerPlayer who) {
        current.phase = Phase.GRAB;
        current.phaseAt = current.ticks;
        current.grabber = who == null ? null : who.getUUID();
        Vec3 sylar = VisionGeometry.sylar(), hand = VisionGeometry.swordHand();
        List<ServerPlayer> order = new ArrayList<>();
        if (who != null) order.add(who);
        for (ServerPlayer p : watchers(server, current)) if (p != who) order.add(p);
        for (int i = 0; i < order.size(); i++) {
            ServerPlayer p = order.get(i);
            double[] ring = VisionGeometry.GRAB_RING[i % VisionGeometry.GRAB_RING.length];
            Vec3 at = new Vec3(sylar.x + ring[0], CityGrid.STREET_Y, sylar.z + ring[1]);
            Vec3 look = hand.subtract(at.add(0, p.getEyeHeight(), 0));
            float yaw = (float) Math.toDegrees(Math.atan2(-look.x, look.z));
            float pitch = (float) -Math.toDegrees(Math.atan2(look.y, look.horizontalDistance()));
            p.teleportTo(city, at.x, at.y, at.z, yaw, pitch);
            p.setYHeadRot(yaw);
            p.setDeltaMovement(Vec3.ZERO);
            current.reaching.put(p.getUUID(), at);
            // The sword is taken: the prompt, the glint and the swimming stop for the cutscene.
            cue(p, TimeIntroPayload.VISION_REACH_END);
            ArmPosePayload.show(p, ArmPose.MIMIC_TOUCH, GRAB_TOUCH + 14);
            // From the side, south-west of his sword arm: the reaching hands, the sword drawn back and Sylar's shoulder all
            // in frame, pushing in on the grip (from close behind a shoulder the head that is nearest fills the shot).
            Ultimates.Cam.of(sylar, new Vec3(0, 0, 1))
                    .key(0, 3.8, 3.0, 2.1, 0.1, 0.5, 1.35)
                    .key(GRAB_TOUCH - 4, 2.6, 2.2, 1.8, 0.1, 0.5, 1.35)
                    .until(GRAB_TOUCH)
                    .send(p, GRAB_TOUCH);
            p.playNotifySound(ModSounds.TIME_SLOW_STOP.get(), SoundSource.PLAYERS, 0.8F, 1.3F);
        }
    }

    /** The grab plays: the touch, and time spinning back to Ted's side. */
    private static void grabbing(MinecraftServer server, ServerLevel city, Scene current) {
        int u = current.ticks - current.phaseAt;
        if (u == GRAB_TOUCH) {
            Vec3 hand = VisionGeometry.swordHand();
            SetPiecePayload.send(city, Piece.TIME_SNAP, hand, hand.add(0, 1, 0), 2.2F, null);
            forEachVisitor(server, p -> {
                cue(p, TimeIntroPayload.VISION_GRAB);
                Ultimates.Cam.end(p);
                ScreenTintPayload.send(p, 0xB8CBB8FF, 18, ScreenTintPayload.Style.FLASH);
                PacketDistributor.sendToPlayer(p, new CameraShakePayload(0.25F, 22));
                p.playNotifySound(ModSounds.TIME_BLINK.get(), SoundSource.PLAYERS, 1, 0.7F);
                p.playNotifySound(ModSounds.TIME_UNSLOW.get(), SoundSource.PLAYERS, 0.9F, 0.6F);
            });
        }
        if (u >= GRAB_THROWN) startAct2(server, city, current);
    }

    // ------------------------------------------------------------------
    // Act two: Ted's side
    // ------------------------------------------------------------------

    /** Thrown back through time to Ted's side: arriving up the avenue, the crowd round them, the fight overhead. */
    private static void startAct2(MinecraftServer server, ServerLevel city, Scene current) {
        current.phase = Phase.TED;
        current.phaseAt = current.act2At = current.ticks;
        current.beat = Beat.FIGHT;
        current.beatAt = current.ticks;
        current.reaching.clear();
        current.crowd = VisionCrowd.spawn(city, CROWD_TAG, VISION_CROWD);
        current.fight = VisionFight.start(city, CROWD_TAG, () -> watchers(server, current));
        int index = 0;
        for (ServerPlayer p : watchers(server, current)) {
            p.teleportTo(city, ARRIVAL.x - 2.4 + (index % 5) * 1.2, ARRIVAL.y, ARRIVAL.z - (index / 5 % 8) * 1.4, 0, -4);
            p.setYHeadRot(0);
            p.setDeltaMovement(Vec3.ZERO);
            p.fallDistance = 0;
            cue(p, TimeIntroPayload.ARRIVAL);
            cue(p, TimeIntroPayload.GLOW);
            p.playNotifySound(ModSounds.NEW_BEGINNING.get(), SoundSource.MUSIC, 0.35F, 1);
            ScreenTintPayload.send(p, 0x887E58B8, 24, ScreenTintPayload.Style.FLASH);
            index++;
        }
    }

    private static void ted(MinecraftServer server, ServerLevel city, Scene current) {
        int u = current.ticks - current.act2At;
        List<ServerPlayer> watching = watchers(server, current);
        if (current.crowd != null) current.crowd.tick(city, u, watching, CROWD_TAG);
        VisionFight fight = current.fight;
        // The fight's own clock: the act's, moved on by a preview's skip (the crowd and the rewind keep the act's).
        int f = u + current.skip;
        if (current.beat.ordinal() < Beat.WAVE.ordinal()) fight.tick(f);
        int since = current.ticks - current.beatAt;
        switch (current.beat) {
            case FIGHT -> {
                StoryActorEntity peter = fight.peter();
                if (!fight.landed(f) || peter == null || current.ticks < current.talkAgainAt) return;
                ServerPlayer lead = nearest(watching, peter.position(), VisionGeometry.PETER_TALK);
                if (lead != null) talkToPeter(server, current, lead);
            }
            case PETER_GOES -> {
                StoryActorEntity ted = fight.ted();
                // Ted speaks once Peter is out of sight down the avenue.
                if (since < VisionFight.PETER_FLIES + 4 || ted == null || current.ticks < current.talkAgainAt) return;
                ServerPlayer lead = nearest(watching, ted.position(), VisionGeometry.TED_REACH + 3);
                if (lead != null) talkToTed(server, current, lead);
            }
            case REACH -> { if (since >= REACH_TIMEOUT) last(server, current); }
            case BURN -> burning(server, city, current, since);
            case LAST -> { if (since >= current.lastTicks) wave(server, current); }
            case WAVE -> { if (since >= VisionFight.WAVE_LEAD) detonate(server, current); }
            case BLAST -> {
                float front = IntroBlast.front(current.ticks - current.detonateAt);
                double nearest = Double.MAX_VALUE;
                for (ServerPlayer p : watching) nearest = Math.min(nearest, IntroBlast.distance(p.getX(), p.getZ()));
                if (front >= nearest - IntroBlast.VISION_MARGIN || current.ticks - current.detonateAt >= 30) stop(server, current);
            }
            default -> { }
        }
    }

    /** Whoever is nearest {@code at}, within {@code reach} blocks (flat), or null. */
    private static ServerPlayer nearest(List<ServerPlayer> players, Vec3 at, double reach) {
        ServerPlayer best = null;
        double bestD = reach * reach;
        for (ServerPlayer p : players) {
            double dx = p.getX() - at.x, dz = p.getZ() - at.z, d = dx * dx + dz * dz;
            if (d <= bestD) { bestD = d; best = p; }
        }
        return best;
    }

    /** Everyone within the dialogue's reach of {@code speaker}, {@code lead} first. */
    private static List<ServerPlayer> near(MinecraftServer server, Scene current, Entity speaker) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : watchers(server, current)) if (p.distanceToSqr(speaker) <= 9.5 * 9.5) out.add(p);
        return out;
    }

    /** Peter, to whoever came up to him: and the visitor sends him for the man under the slab. */
    private static void talkToPeter(MinecraftServer server, Scene current, ServerPlayer lead) {
        StoryActorEntity peter = current.fight.peter();
        current.beat = Beat.PETER;
        current.beatAt = current.ticks;
        current.talk = Dialogue.group(lead, near(server, current, peter), peter, VisionTalks.name(Role.PETER), VisionTalks.PETER_VOICE,
                VisionTalks.peter(peter, lead, () -> peterGoes(server, current)), () -> {
                    // Walked off before sending him: he waits beside Ted for whoever comes next.
                    if (scene == current && current.phase == Phase.TED && current.beat == Beat.PETER) {
                        current.beat = Beat.FIGHT;
                        current.beatAt = current.ticks;
                        StoryActorEntity p = current.fight.peter();
                        if (p != null) p.pose(StoryActorEntity.Pose.IDLE);
                    }
                });
        // Their leader walked out on him: he waits beside Ted (above), and talks again to whoever comes up.
        current.talk.again(() -> {
            if (scene != current || current.beat != Beat.FIGHT) return false;
            current.talkAgainAt = current.ticks + TALK_AGAIN;
            return true;
        });
    }

    /** After a group's leader walks out of Peter's or Ted's talk, how long before it can start again (ticks). */
    static final int TALK_AGAIN = 60;

    /** Peter goes for the market; the sirens start and the street runs. */
    private static void peterGoes(MinecraftServer server, Scene current) {
        if (scene != current || current.phase != Phase.TED) return;
        int u = current.ticks - current.act2At;
        current.beat = Beat.PETER_GOES;
        current.beatAt = current.ticks;
        current.fight.peterGoes(u + current.skip);
        if (current.crowd != null) current.crowd.run(u);
        forEachVisitor(server, p -> cue(p, TimeIntroPayload.SIREN));
    }

    /** The thought as Peter goes, then Ted, holding it in, asking what they can do. */
    private static void talkToTed(MinecraftServer server, Scene current, ServerPlayer lead) {
        StoryActorEntity ted = current.fight.ted();
        current.beat = Beat.TED;
        current.beatAt = current.ticks;
        current.talk = Dialogue.group(lead, near(server, current, ted), ted, VisionTalks.name(Role.TED), VisionTalks.TED_VOICE,
                VisionTalks.ted(ted, lead), () -> {
                    if (scene != current || current.phase != Phase.TED || current.beat != Beat.TED) return;
                    current.beat = Beat.REACH;
                    current.beatAt = current.ticks;
                    StoryActorEntity t = current.fight.ted();
                    if (t != null) forEachVisitor(server, p -> PacketDistributor.sendToPlayer(p,
                            new TimeIntroPayload(TimeIntroPayload.VISION_REACH, List.of(t.getId()))));
                });
        // Their leader walked out on him: nobody was asked to try, so it's back to before he spoke, and he speaks again
        // to whoever comes up once TALK_AGAIN has passed.
        current.talk.again(() -> {
            if (scene != current || current.phase != Phase.TED || current.beat != Beat.REACH) return false;
            current.beat = Beat.PETER_GOES;
            current.beatAt = current.ticks - (VisionFight.PETER_FLIES + 4);
            current.talkAgainAt = current.ticks + TALK_AGAIN;
            forEachVisitor(server, p -> cue(p, TimeIntroPayload.VISION_REACH_END));
            return true;
        });
    }

    /**
     * {@code who} reaches for Ted to take him away: their hand goes out into the light and burns before it is halfway
     * there (filmed over their shoulder), and they're thrown back a step.
     */
    private static void burn(MinecraftServer server, ServerLevel city, Scene current, ServerPlayer who) {
        current.beat = Beat.BURN;
        current.beatAt = current.ticks;
        current.reacher = who.getUUID();
        forEachVisitor(server, p -> cue(p, TimeIntroPayload.VISION_REACH_END));
        cue(who, TimeIntroPayload.VISION_BURN);
        Vec3 look = IntroBlast.CENTER.add(0, 1.2, 0).subtract(who.getEyePosition());
        float yaw = (float) Math.toDegrees(Math.atan2(-look.x, look.z));
        who.teleportTo(city, who.getX(), who.getY(), who.getZ(), yaw, 4);
        who.setYHeadRot(yaw);
        ArmPosePayload.show(who, ArmPose.MIMIC_TOUCH, BURN_TICKS - 6);
        Vec3 flat = new Vec3(look.x, 0, look.z).normalize();
        Ultimates.Cam.of(who.position(), flat)
                .key(0, -2.4, 1.1, 2.0, 3, 0, 1.4)
                .key(BURN_TICKS - 10, -1.6, 0.8, 1.8, 3, 0, 1.3)
                .until(BURN_TICKS - 4)
                .send(who, BURN_TICKS - 4);
        who.playNotifySound(SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.8F, 0.6F);
    }

    private static void burning(MinecraftServer server, ServerLevel city, Scene current, int since) {
        ServerPlayer who = current.reacher == null ? null : server.getPlayerList().getPlayer(current.reacher);
        if (who != null && isCity(who.level())) {
            Vec3 palm = who.getEyePosition().add(who.getLookAngle().scale(0.9)).add(0, -0.35, 0);
            city.sendParticles(ParticleTypes.FLAME, palm.x, palm.y, palm.z, 3, 0.08, 0.08, 0.08, 0.01);
            if (since % 3 == 0) city.sendParticles(ParticleTypes.SMOKE, palm.x, palm.y + 0.1, palm.z, 2, 0.05, 0.05, 0.05, 0.02);
            for (int at : BURNS) if (since == at) {
                float amount = Math.min(BURN_DAMAGE, who.getHealth() - BURN_FLOOR);
                if (amount > 0) who.hurt(com.jayptucker.heroesevolved.hazard.HazardDamage.source(city, com.jayptucker.heroesevolved.hazard.HazardDamage.MELTDOWN), amount);
                city.playSound(null, who.blockPosition(), SoundEvents.GENERIC_BURN, SoundSource.PLAYERS, 1, 0.8F + since * 0.01F);
                ScreenTintPayload.send(who, 0x70FF4A10, 10, ScreenTintPayload.Style.EDGE);
            }
            if (since == BURN_TICKS - 8) {
                VisionFight.throwFrom(who, IntroBlast.CENTER, 0.7, 0.3);
                PacketDistributor.sendToPlayer(who, new CameraShakePayload(0.2F, 12));
            }
        }
        if (since >= BURN_TICKS) last(server, current);
    }

    /**
     * What reaching for him did, and Ted's last words, going on by themselves to everyone in the vision wherever they
     * stand (the burn throws the one who reached back, and others may never have come near): each sees it in their own
     * box, Ted's face in it, and the wave goes out on the server's clock once they're said, not when a box closes.
     */
    private static void last(MinecraftServer server, Scene current) {
        StoryActorEntity ted = current.fight.ted();
        current.beat = Beat.LAST;
        current.beatAt = current.ticks;
        forEachVisitor(server, p -> cue(p, TimeIntroPayload.VISION_REACH_END));
        if (ted == null) { wave(server, current); return; }
        ServerPlayer reacher = current.reacher == null ? null : server.getPlayerList().getPlayer(current.reacher);
        current.lastTicks = VisionTalks.lastTicks(current.reacher != null);
        current.talk = null;
        for (ServerPlayer p : watchers(server, current)) {
            String who = current.reacher == null ? null : p == reacher ? "" : reacher == null ? "someone" : reacher.getName().getString();
            Dialogue.Talk talk = Dialogue.start(p, p, ted.getId(), VisionTalks.name(Role.TED), VisionTalks.TED_VOICE,
                    VisionTalks.last(ted, who), null);
            if (p == reacher || current.talk == null) current.talk = talk;
        }
    }

    /** His wave throws everyone back, and he goes off {@link VisionFight#WAVE_LEAD} ticks later. */
    private static void wave(MinecraftServer server, Scene current) {
        current.beat = Beat.WAVE;
        current.beatAt = current.ticks;
        List<ServerPlayer> watching = watchers(server, current);
        current.fight.wave(watching);
        for (ServerPlayer p : watching) {
            PacketDistributor.sendToPlayer(p, new TimeIntroPayload(TimeIntroPayload.VISION_WAVE, List.of(VisionFight.WAVE_LEAD)));
            ScreenTintPayload.send(p, 0x80FFD27A, 12, ScreenTintPayload.Style.FLASH);
        }
    }

    /** Ted goes off. */
    private static void detonate(MinecraftServer server, Scene current) {
        current.beat = Beat.BLAST;
        current.beatAt = current.detonateAt = current.ticks;
        current.fight.restore();
        forEachVisitor(server, p -> {
            cue(p, TimeIntroPayload.DETONATION);
            cue(p, TimeIntroPayload.BLAST_SOUND);
            ScreenTintPayload.send(p, 0xB0FFF6E6, 9, ScreenTintPayload.Style.FLASH);
            PacketDistributor.sendToPlayer(p, new CameraShakePayload(0.3F, 12));
        });
    }

    // ------------------------------------------------------------------
    // The stop, the rewind and the beginning
    // ------------------------------------------------------------------

    /**
     * The fireball's edge is a few blocks off: time stops for all of them at once, and then everything runs back. The cue
     * names the visitors whose power it is, so the clockwork of their power is drawn under and around them.
     */
    private static void stop(MinecraftServer server, Scene current) {
        current.phase = Phase.STOPPED;
        current.phaseAt = current.stopAt = current.ticks;
        current.rewind = IntroBlast.visionRewind(current.ticks - current.act2At);
        if (current.talk != null) Dialogue.end(current.talk);
        if (current.crowd != null) current.crowd.freeze();
        List<Integer> rewinders = rewinders(server, current);
        forEachVisitor(server, p -> {
            current.frozenAt.put(p.getUUID(), current.ticks);
            current.frozenWhere.put(p.getUUID(), p.position());
            p.setDeltaMovement(Vec3.ZERO);
            PacketDistributor.sendToPlayer(p, new TimeIntroPayload(TimeIntroPayload.FREEZE, rewinders));
            p.playNotifySound(ModSounds.TIME_SLOW_STOP.get(), SoundSource.PLAYERS, 1.0F, 0.7F);
            ScreenTintPayload.send(p, 0x709E80E8, IntroBlast.FREEZE_TICKS + current.rewind, ScreenTintPayload.Style.EDGE);
        });
    }

    /** The entity ids of the visitors in the city who have the power: the one who woke it, and anyone else who has it. */
    private static List<Integer> rewinders(MinecraftServer server, Scene current) {
        List<Integer> ids = new ArrayList<>();
        for (UUID id : current.visitors) {
            ServerPlayer visitor = server.getPlayerList().getPlayer(id);
            if (visitor == null || !isCity(visitor.level())) continue;
            if (id.equals(current.owner) || PlayerAbilityService.getData(visitor).ability(POWER)
                    .filter(progress -> progress.isUnlocked()).isPresent()) ids.add(visitor.getId());
        }
        return List.copyOf(ids);
    }

    /**
     * It has all run back to before anyone came, and holds there: Ted on his feet in the plaza, Sylar's hand on his
     * shoulder. The visitors can move again, and each thinks the same thing.
     */
    private static void beginning(MinecraftServer server, ServerLevel city, Scene current) {
        current.phase = Phase.BEGINNING;
        current.phaseAt = current.ticks;
        current.frozenAt.clear();
        current.frozenWhere.clear();
        if (current.crowd != null) current.crowd.rewound();
        current.fight.restore();
        current.fight.beginning();
        forEachVisitor(server, p -> {
            cue(p, TimeIntroPayload.VISION_BEGINNING);
            ScreenTintPayload.send(p, 0x90E8E0FF, 14, ScreenTintPayload.Style.FLASH);
            Dialogue.start(p, p, -1, Component.empty(), 0, VisionTalks.beginning(), null);
        });
    }

    /** Someone walked toward him: time comes back, and Sylar throws them all off. */
    private static void push(MinecraftServer server, Scene current) {
        current.phase = Phase.PUSH;
        current.phaseAt = current.ticks;
        forEachVisitor(server, p -> {
            Dialogue.Talk talk = Dialogue.of(p);
            if (talk != null) Dialogue.end(talk);
            cue(p, TimeIntroPayload.VISION_PUSH);
            p.playNotifySound(ModSounds.TIME_UNSLOW.get(), SoundSource.PLAYERS, 1, 0.8F);
        });
        if (current.crowd != null) current.crowd.thaw();
        current.fight.push(watchers(server, current));
    }

    // ------------------------------------------------------------------
    // Coming and going
    // ------------------------------------------------------------------

    private static ServerPlayer firstVisitor(MinecraftServer server, Scene current) {
        ServerPlayer owner = server.getPlayerList().getPlayer(current.owner);
        if (owner != null && current.visitors.contains(current.owner)) return owner;
        List<ServerPlayer> watching = watchers(server, current);
        return watching.isEmpty() ? null : watching.getFirst();
    }

    private static void startNext(MinecraftServer server, ServerLevel city) {
        while (!QUEUE.isEmpty()) {
            Request request = QUEUE.removeFirst();
            ServerPlayer owner = server.getPlayerList().getPlayer(request.owner);
            if (owner == null || !request.asked && (owner.getData(ModDataAttachments.TIME_INTRO_SEEN)
                    || PlayerAbilityService.getData(owner).ability(POWER)
                    .filter(progress -> progress.isUnlocked()).isEmpty())) continue;
            Scene next = new Scene(request.owner);
            scene = next;
            forceCity(city, true);
            // Remove a previous scene's saved crowd and actors, including after a server crash.
            List<Entity> stale = new ArrayList<>();
            for (Entity entity : city.getAllEntities()) {
                if (entity.getTags().contains(CROWD_TAG)) stale.add(entity);
            }
            stale.forEach(Entity::discard);
            Vec3 arrive = VisionGeometry.swordArrival();
            int index = 0;
            for (UUID id : request.group) {
                ServerPlayer visitor = server.getPlayerList().getPlayer(id);
                if (visitor == null || !visitor.isAlive() || isVisiting(visitor) || isCity(visitor.level())) continue;
                next.visitors.add(id);
                // A gathered player goes home to where they were taken from, not to where the gather left them.
                visitor.setData(ModDataAttachments.TIME_INTRO_VISIT, request.origins.getOrDefault(id, TimeIntroVisit.capture(visitor)));
                // Remembered for good: telepaths who were there recognise the city in others' dreams.
                visitor.setData(ModDataAttachments.PLAYER_SEEN_FUTURE_CITY.get(), true);
                if (PlayerAbilityService.getData(visitor).ability(POWER)
                        .filter(progress -> progress.isUnlocked()).isPresent()) {
                    visitor.setData(ModDataAttachments.TIME_INTRO_SEEN, true);
                }
                // Save the return address before crossing dimensions.
                persist(visitor);
                suspendPowers(visitor);
                visitor.closeContainer();
                visitor.stopRiding();
                visitor.ejectPassengers();
                // Up the avenue south of Peter's breach, in sight of all of it, facing it.
                visitor.teleportTo(city, arrive.x - 2.4 + (index % 5) * 1.2, arrive.y, arrive.z + (index / 5 % 8) * 1.4, 180, -2);
                visitor.setDeltaMovement(Vec3.ZERO);
                visitor.fallDistance = 0;
                visitor.setPortalCooldown();
                persist(visitor);
                PacketDistributor.sendToPlayer(visitor, swordCue());
                visitor.playNotifySound(ModSounds.TIME_BLINK.get(), SoundSource.PLAYERS, 0.9F, 1);
                visitor.playNotifySound(ModSounds.TIME_SLOW_STOP.get(), SoundSource.PLAYERS, 0.7F, 0.6F);
                ScreenTintPayload.send(visitor, 0x887E58B8, 24, ScreenTintPayload.Style.FLASH);
                index++;
            }
            ServerPlayer owner2 = server.getPlayerList().getPlayer(request.owner);
            TimeIntroVisit home = owner2 == null ? null : owner2.getData(ModDataAttachments.TIME_INTRO_VISIT);
            next.ownerHome = home != null && home.pending() ? home : null;
            return;
        }
    }

    /** The held moment's cue: the film's places and the tick it is held at, in tenths. */
    private static TimeIntroPayload swordCue() {
        List<Integer> data = new ArrayList<>(VisionGeometry.finale().encode());
        data.add(Math.round(VisionGeometry.STILL * 10));
        return new TimeIntroPayload(TimeIntroPayload.VISION_SWORD, List.copyOf(data));
    }

    /** Ends whatever a player was holding (a field, a flight, a carry) before they cross into the city. */
    public static void suspendPowers(ServerPlayer player) {
        TimeSlowService.stop(player);
        TimeStopService.stop(player);
        com.jayptucker.heroesevolved.flight.FlightService.stopForPowerRemoval(player);
        com.jayptucker.heroesevolved.flight.DiveBombService.forget(player);
        com.jayptucker.heroesevolved.entity.EntityCarryService.release(player);
        com.jayptucker.heroesevolved.quake.QuakeService.stopAll(player);
        com.jayptucker.heroesevolved.telekinesis.TelekinesisService.stopAll(player);
    }

    private static List<ServerPlayer> watchers(MinecraftServer server, Scene current) {
        List<ServerPlayer> out = new ArrayList<>();
        for (UUID id : current.visitors) {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player != null && isCity(player.level())) out.add(player);
        }
        return out;
    }

    /**
     * Time put back, the group lands together: everyone but the one whose power it is goes home beside them, in a ring
     * of open standing places around where they were. If there is nowhere to stand, on their spot.
     */
    private static void together(MinecraftServer server, Scene current, ServerPlayer player) {
        if (current.ownerHome == null || player.getUUID().equals(current.owner)) return;
        TimeIntroVisit home = current.ownerHome;
        ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, home.dimension()));
        if (level == null) return;
        Vec3 centre = new Vec3(home.x(), home.y(), home.z());
        Vec3 spot = centre;
        for (int k = 0; k < 16; k++) {
            int slot = current.returned + k;
            double radius = 1.4 + (slot / 8) * 1.2, angle = slot % 8 * Math.PI / 4 + (slot / 8) * Math.PI / 8;
            Vec3 at = centre.add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius);
            var box = player.getDimensions(player.getPose()).makeBoundingBox(at);
            BlockPos below = BlockPos.containing(at.x, at.y - 0.5, at.z);
            if (level.noCollision(player, box) && !level.getBlockState(below).getCollisionShape(level, below).isEmpty()) {
                spot = at;
                current.returned = slot + 1;
                break;
            }
        }
        float yaw = (float) Math.toDegrees(Math.atan2(-(centre.x - spot.x), centre.z - spot.z));
        player.setData(ModDataAttachments.TIME_INTRO_VISIT, new TimeIntroVisit(true, home.dimension(), spot.x, spot.y, spot.z,
                spot == centre ? home.yaw() : yaw, 0));
    }

    public static void returnHome(ServerPlayer player, boolean completed) {
        TimeIntroVisit visit = player.getData(ModDataAttachments.TIME_INTRO_VISIT);
        MinecraftServer server = player.getServer();
        if (server == null || (!visit.pending() && !isCity(player.level()))) return;
        ServerLevel home = visit.pending() ? server.getLevel(ResourceKey.create(Registries.DIMENSION,
                visit.dimension())) : null;
        boolean fallback = home == null;
        if (fallback) home = server.overworld();
        BlockPos spawn = home.getSharedSpawnPos();
        Ultimates.Cam.end(player);
        player.teleportTo(home, fallback ? spawn.getX() + 0.5 : visit.x(),
                fallback ? home.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING,
                        spawn.getX(), spawn.getZ()) + 1 : visit.y(),
                fallback ? spawn.getZ() + 0.5 : visit.z(), visit.yaw(), visit.pitch());
        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance = 0;
        player.setPortalCooldown();
        player.setData(ModDataAttachments.TIME_INTRO_VISIT, TimeIntroVisit.empty());
        persist(player);
        cue(player, completed ? TimeIntroPayload.RETURN : TimeIntroPayload.CANCEL);
        if (completed) {
            com.jayptucker.heroesevolved.time.TemporalStoryService.reach(player, com.jayptucker.heroesevolved.time.TemporalStoryService.VISION);
            player.playNotifySound(ModSounds.TIME_BLINK.get(), SoundSource.PLAYERS, 0.9F, 0.85F);
            ScreenTintPayload.send(player, 0x908AB6FF, 25, ScreenTintPayload.Style.FLASH);
            AbilityEffects.at(player, AbilityEffectPayload.Kind.TEMPORAL_BURST, 4);
            // Awakenings come in a fight: whatever was fighting you is now a heartbeat behind.
            com.jayptucker.heroesevolved.events.AwakeningService.secondWind(player);
            // An ally the vision woke for is back on their feet as well.
            com.jayptucker.heroesevolved.events.AwakeningService.timeVisionEnded(player);
            for (net.minecraft.world.entity.Mob mob : player.serverLevel().getEntitiesOfClass(
                    net.minecraft.world.entity.Mob.class, player.getBoundingBox().inflate(12),
                    mob -> mob instanceof net.minecraft.world.entity.monster.Enemy && mob.isAlive())) {
                mob.setTarget(null);
                mob.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                        net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, 100, 6));
                mob.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                        net.minecraft.world.effect.MobEffects.WEAKNESS, 100, 1));
            }
        }
    }

    public static void logout(ServerPlayer player) {
        // Return before vanilla writes the departing player's data.
        returnHome(player, false);
        if (scene != null) scene.visitors.remove(player.getUUID());
        QUEUE.removeIf(request -> request.owner.equals(player.getUUID()));
    }

    public static void shutdown(MinecraftServer server) {
        cancelVision(server);
        configured = false;
    }

    /** Queues one operator-selected viewer without changing their power or fetching other players. */
    public static boolean replay(ServerPlayer player) { return replay(player, List.of(player)); }

    /** {@link #replay(ServerPlayer)}, with {@code who} beside them in it ({@code player} among them). */
    public static boolean replay(ServerPlayer player, List<ServerPlayer> who) {
        if (isVisiting(player) || isQueued(player) || isCity(player.level()) || TimeGather.gathering(player)
                || PrologueService.isMember(player) || PrologueService.isWaiting(player)
                || com.jayptucker.heroesevolved.story.RetiredEpisodes.inside(player.level())) return false;
        QUEUE.add(new Request(player.getUUID(), who.stream().map(ServerPlayer::getUUID).toList(), Map.of(), true));
        return true;
    }

    /** Cancels the vision and its pending gathers. */
    public static void cancelVision(MinecraftServer server) {
        TimeGather.cancelAll(server);
        // A completed gather may still be queued for the city; its passengers already need their return points.
        for (Request request : List.copyOf(QUEUE)) for (var origin : request.origins.entrySet()) {
            ServerPlayer player = server.getPlayerList().getPlayer(origin.getKey());
            if (player == null) continue;
            player.setData(ModDataAttachments.TIME_INTRO_VISIT, origin.getValue());
            returnHome(player, false);
        }
        ServerLevel city = server.getLevel(DIMENSION);
        if (scene != null && city != null) finish(server, city, false);
        for (ServerPlayer player : List.copyOf(server.getPlayerList().getPlayers())) {
            if (isVisiting(player) || isCity(player.level())
                    && !PrologueService.isMember(player) && !com.jayptucker.heroesevolved.time.wayback.WayBack.travelling(player))
                returnHome(player, false);
        }
        QUEUE.clear();
        scene = null;
    }

    private static void finish(MinecraftServer server, ServerLevel city, boolean completed) {
        Scene current = scene;
        scene = null;
        if (current.talk != null) Dialogue.end(current.talk);
        for (UUID id : List.copyOf(current.visitors)) {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player == null) continue;
            Dialogue.Talk talk = Dialogue.of(player);
            if (talk != null) Dialogue.end(talk);
            if (completed) together(server, current, player);
            returnHome(player, completed);
        }
        if (current.crowd != null) current.crowd.discard();
        if (current.fight != null) current.fight.end();
        forceCity(city, false);
    }

    public static void forceCity(ServerLevel city, boolean force) {
        int first = FractureCity.MIN >> 4, last = (FractureCity.MIN + FractureCity.WIDTH - 1) >> 4;
        for (int x = first; x <= last; x++) for (int z = first; z <= last; z++) city.setChunkForced(x, z, force);
    }

    private static void forEachVisitor(MinecraftServer server, java.util.function.Consumer<ServerPlayer> action) {
        if (scene == null) return;
        for (UUID id : List.copyOf(scene.visitors)) {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player != null) action.accept(player);
        }
    }

    private static void cue(ServerPlayer player, int stage) {
        PacketDistributor.sendToPlayer(player, new TimeIntroPayload(stage));
    }

    /** Saves the player now, so a crash after crossing still finds their return ticket. */
    public static void persist(ServerPlayer player) {
        if (!player.isFakePlayer()) {
            ((com.jayptucker.heroesevolved.mixin.PlayerListSaveAccess) player.getServer().getPlayerList())
                    .heroesEvolved$savePlayer(player);
        }
    }

    /** Where the vision is, for the admin console: the act and the beat, or "none". */
    public static String status() {
        Scene current = scene;
        if (current == null) return "none";
        return switch (current.phase) {
            case SWORD -> "act one, the held moment (waiting for someone to grab the sword)";
            case GRAB -> "act one, the grab";
            case TED -> "act two, " + current.beat.name().toLowerCase(java.util.Locale.ROOT).replace('_', ' ');
            case STOPPED -> "time stopped, running back";
            case BEGINNING -> "the beginning (waiting for someone to walk up to Sylar)";
            case PUSH -> "Sylar's push, then home";
        };
    }

    /**
     * For operators: moves the vision on one beat, as the first visitor: takes the sword, brings Peter down, clicks a
     * conversation through, has Ted speak, reaches for him, or walks up to Sylar. Says what it did, or why it couldn't.
     */
    public static String advance(MinecraftServer server) {
        Scene current = scene;
        ServerLevel city = server.getLevel(DIMENSION);
        if (current == null || city == null) return "No vision is running.";
        ServerPlayer first = firstVisitor(server, current);
        if (first == null) return "Nobody is in the vision.";
        switch (current.phase) {
            case SWORD -> { grab(server, city, current, first); return "Took hold of the sword: thrown back to Ted's side."; }
            case BEGINNING -> { push(server, current); return "Walked up to Sylar: he throws everyone off, then home."; }
            case TED -> {
                switch (current.beat) {
                    case FIGHT -> {
                        if (!current.fight.landed(current.ticks - current.act2At + current.skip))
                            skipTo(SkyFight.VISION.landAt() + 2 - current.skip);
                        current.fight.tick(current.ticks - current.act2At + current.skip);
                        if (current.fight.peter() == null) return "Peter isn't there to talk to.";
                        talkToPeter(server, current, first);
                        return "Peter is down beside Ted, talking to " + first.getName().getString() + ".";
                    }
                    case PETER, TED -> {
                        if (current.talk != null && current.talk.player != null) Dialogue.finish(current.talk.player);
                        return "Clicked the conversation through.";
                    }
                    case PETER_GOES -> {
                        if (current.fight.ted() == null) return "Ted isn't there.";
                        talkToTed(server, current, first);
                        return "Ted speaks to " + first.getName().getString() + ".";
                    }
                    case REACH -> { burn(server, city, current, first); return first.getName().getString() + " reaches for Ted."; }
                    default -> { return "This beat plays by itself."; }
                }
            }
            default -> { return "This beat plays by itself."; }
        }
    }

    /**
     * For previews and tests: move the scene on. In the held moment, the grab (by the first visitor); at Ted's side
     * before Peter lands, the act's clock to {@code ticks}.
     */
    public static void skipTo(int ticks) {
        Scene current = scene;
        if (current == null) return;
        MinecraftServer server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        if (current.phase == Phase.SWORD && server != null) {
            ServerLevel city = server.getLevel(DIMENSION);
            if (city != null) grab(server, city, current, firstVisitor(server, current));
        } else if (current.phase == Phase.TED && current.beat == Beat.FIGHT && ticks > current.ticks - current.act2At + current.skip) {
            current.skip = ticks - (current.ticks - current.act2At);
        }
    }
}

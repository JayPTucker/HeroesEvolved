package com.jayptucker.heroesevolved.time.wayback;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.cutscene.ChapterTitles;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.effects.AbilityEffects;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.network.AbilityEffectPayload;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.ScreenTintPayload;
import com.jayptucker.heroesevolved.network.TimeIntroPayload;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.story.QuietMoment;
import com.jayptucker.heroesevolved.team.Allies;
import com.jayptucker.heroesevolved.team.HeroTeams;
import com.jayptucker.heroesevolved.time.SpaceTimeService;
import com.jayptucker.heroesevolved.time.TimeStopService;
import com.jayptucker.heroesevolved.time.intro.FractureCity;
import com.jayptucker.heroesevolved.time.intro.TimeGather;
import com.jayptucker.heroesevolved.time.intro.TimeIntroService;
import com.jayptucker.heroesevolved.time.intro.TimeIntroVisit;
import com.jayptucker.heroesevolved.time.intro.VisionGeometry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The way back: time travel as a story event ({@code docs/volume-one/way-back-plan.md}). The owner of Space-Time, holding Hiro's
 * sword, tries to stop time, and the sword pulls them into the past instead: to the Last Day's ending, the instant
 * before Sylar runs Peter through, held still. They fold to their allies online first (no team: up to two other players
 * at random) and bring them along; each is warned three seconds ahead and may crouch to stay.
 * <p>
 * The first time, any Freeze with the sword pulls. After that the pull takes a two-second hold of Freeze with the sword
 * in hand, so a sword drawn in a fight never turns Freeze into a trip; a tap is still Freeze. In the past the same hold
 * takes everyone home, each to where they were taken from, side by side round the Space-Time owner.
 * <p>
 * The past shares Odessa's city ({@code time_fracture}) with the awakening vision, the Last Day and the avenue, so one
 * scene holds it at a time ({@link #usingCity}). Return tickets are saved before crossing ({@code WAY_BACK_VISIT}).
 */
public final class WayBack {
    /** How long everyone being taken is warned, and may crouch to stay. */
    public static final int WARNING_TICKS = 60;
    /** How long Freeze is held with the sword to go back again (or, in the past, to go home). */
    public static final int HOLD_TICKS = 40;
    /** With no team, how many other players are taken at random. */
    public static final int RANDOM_COMPANIONS = 2;
    /** However it is spent, a trip never runs past this. */
    public static final int TRIP_CAP = 20 * 60 * 20;

    public enum Stage { WARNING, GATHERING, THERE }

    /**
     * How a trip ends: taken home with the sword, cut short (the console, the owner gone), the hold lost, everyone down in
     * Sylar's second fight, or, once Sylar is beaten, home with Peter, whatever ended it ({@link #beaten}).
     */
    public enum Ending {
        HOME("wayback.heroesevolved.home"), EARLY("wayback.heroesevolved.home_early"), LOST("wayback.heroesevolved.home_lost"),
        DOWN("wayback.heroesevolved.home_down"), PETER_TAKEN("wayback.heroesevolved.home_peter_taken");

        /** Whether Sylar was beaten on this trip: nobody is told to go back and try again. */
        boolean won() { return this == PETER_TAKEN; }

        final String line;

        Ending(String line) { this.line = line; }
    }

    private static final class Trip {
        final UUID owner;
        /** Everyone being warned (not the owner), and who crouched to stay. */
        final List<UUID> asked = new ArrayList<>();
        final Set<UUID> stayed = new LinkedHashSet<>();
        /** Who is in the past now, the owner first. */
        final Set<UUID> travellers = new LinkedHashSet<>();
        final boolean operator;
        Stage stage = Stage.WARNING;
        int ticks;
        int arrivedAt = -1;
        /** Who the console is showing one of its scenes to (cutscene/Cutscenes): then it is no trip at all, only the city and the scene. */
        @Nullable ServerPlayer show;
        /** Who stood there as Sylar went down, the owner first; null until he does. From then on the trip is won ({@link #beaten}). */
        @Nullable List<UUID> won;

        Trip(UUID owner, boolean operator) {
            this.owner = owner;
            this.operator = operator;
        }
    }

    private static @Nullable Trip trip;
    /** Freeze held with the sword: the server tick it began, by player. */
    private static final Map<UUID, Integer> HOLDS = new HashMap<>();
    private static int clock;

    private WayBack() {}

    // ------------------------------------------------------------------
    // Questions
    // ------------------------------------------------------------------

    /** Whether {@code player} has Hiro's sword in either hand. */
    public static boolean holdsSword(ServerPlayer player) {
        return player.getItemInHand(InteractionHand.MAIN_HAND).is(ModItems.HIRO_SWORD.get())
                || player.getItemInHand(InteractionHand.OFF_HAND).is(ModItems.HIRO_SWORD.get());
    }

    /** Whether {@code player} is in the past right now, or on their way there. */
    public static boolean travelling(ServerPlayer player) {
        Trip current = trip;
        return current != null && current.travellers.contains(player.getUUID())
                || player.getData(ModDataAttachments.WAY_BACK_VISIT).pending();
    }

    /** Whether one of the past's films plays with {@code player} in it (cutscene/CutsceneGuard). */
    public static boolean filming(ServerPlayer player) {
        return (WayBackWake.running() || WayBackButterfly.running() || WayBackTheft.running()) && inPast(player);
    }

    /** Whether {@code player} is standing in the past now (powers rest there: {@link #pressInPast}). */
    public static boolean inPast(ServerPlayer player) {
        Trip current = trip;
        return current != null && current.stage == Stage.THERE && current.travellers.contains(player.getUUID())
                && TimeIntroService.isCity(player.level());
    }

    /** On a client, whether its own player is in Sylar's fight now: the client side sets it (IntroScene.fightOn). */
    private static java.util.function.BooleanSupplier clientFight = () -> false;

    /** Called once by the client, so the city's rules can ask {@link #fighting} there too without naming client classes. */
    public static void clientFight(java.util.function.BooleanSupplier fight) { clientFight = fight; }

    /** On a client, whether its own player is in the way back's frozen moment now (IntroScene.inMoment). */
    private static java.util.function.BooleanSupplier clientPast = () -> false;

    /** Called once by the client, so the city's rules can ask {@link #changing} there too. */
    public static void clientPast(java.util.function.BooleanSupplier past) { clientPast = past; }

    /**
     * Whether {@code player} may break and build in the frozen city now: a traveller standing in the past, for the whole
     * trip (everything changed is put back when they go home, {@code WayBackPast.changed}). On a client it is the client's
     * own view, for the same events' predictions.
     */
    public static boolean changing(net.minecraft.world.entity.player.Player player) {
        if (player.level().isClientSide()) return clientPast.getAsBoolean();
        return player instanceof ServerPlayer p && inPast(p) && trip.show == null;
    }

    /**
     * Whether {@code player} is fighting Sylar in the frozen city now: a traveller in the past while his second fight is
     * on. The one question the city's rules ask (December 2026: the city's own "nothing is touched here" rules turned
     * off every power, blow and block break, so nobody could fight him): powers ({@code TimeIntroService.blocksPowers}),
     * blows, and using items and blocks ({@code TimeIntroEvents}); breaking and placing are allowed the whole trip
     * ({@link #changing}). On a client it is the client's own view, for the same events' predictions.
     */
    public static boolean fighting(net.minecraft.world.entity.player.Player player) {
        if (player.level().isClientSide()) return clientFight.getAsBoolean();
        return player instanceof ServerPlayer p && inPast(p) && com.jayptucker.heroesevolved.story.sylar.FrozenCityFight.running();
    }

    /**
     * A power key pressed in the past. Freeze (its own old key, or Shift with the slow key), pressed by the Space-Time
     * owner with the sword in hand, starts the hold that takes everyone home. While the moment only plays, before the
     * stab, powers rest. Once Sylar's second fight is on, powers work for everyone (December 2026: they rested the whole
     * trip, so nobody could fight him with them), but time can't be slowed or stopped: it already is.
     *
     * @return true if the press was taken here, false if it was refused here, or null to let it go on as anywhere else
     */
    public static @Nullable Boolean pressInPast(ServerPlayer player,
                                                java.util.function.Function<net.minecraft.resources.ResourceLocation,
                                                        com.jayptucker.heroesevolved.ability.AbilityAction> chooser, boolean modifier) {
        var action = chooser.apply(com.jayptucker.heroesevolved.ability.registry.ModAbilities.TIME_MANIPULATION_ID);
        String path = action == null ? "" : action.definition().id().getPath();
        boolean timeKey = path.equals("time_stop") || path.equals("time_slow");
        if (trip != null && trip.show != null) {
            com.jayptucker.heroesevolved.ability.service.PowerFeedback.explain(player, Component.translatable("wayback.heroesevolved.rest"));
            return false;
        }
        if (SpaceTimeService.awakened(player) && (path.equals("time_stop") || path.equals("time_slow") && modifier) && freeze(player)) return true;
        boolean fighting = com.jayptucker.heroesevolved.story.sylar.FrozenCityFight.running();
        if (fighting && !timeKey) return null;
        String key = fighting ? "wayback.heroesevolved.time_held"
                : trip == null || !trip.owner.equals(player.getUUID()) ? "wayback.heroesevolved.rest"
                : peterFirst() ? "wayback.heroesevolved.not_without_peter" : "wayback.heroesevolved.rest_owner";
        com.jayptucker.heroesevolved.ability.service.PowerFeedback.explain(player, Component.translatable(key));
        return false;
    }

    /** Whether a trip (or the Vibe owner's vision of one) holds Odessa's city, so no other scene may start there. */
    public static boolean usingCity() {
        return trip != null && trip.stage != Stage.WARNING || WayBackVision.staging();
    }

    /** Whether a trip is under way, from its warning to its end. */
    public static boolean running() { return trip != null; }

    /** The trip's stage, or null with none under way. */
    public static @Nullable Stage stage() { return trip == null ? null : trip.stage; }

    /** Whether the city is free for a trip now: built, and no other scene in it. */
    public static boolean cityFree(MinecraftServer server) {
        ServerLevel city = server.getLevel(TimeIntroService.DIMENSION);
        return city != null && FractureCity.get(city).ready() && !TimeIntroService.sceneRunning() && !WayBackVision.staging();
    }

    /**
     * Who goes with the Space-Time owner: their allies on a hero team (or a scoreboard team), or, if they are on none,
     * up to {@link #RANDOM_COMPANIONS} others at random. Nobody else has to come. {@code candidates} are the players who
     * could be taken now; the owner among them is skipped.
     */
    public static List<ServerPlayer> party(ServerPlayer owner, List<ServerPlayer> candidates, RandomSource random) {
        List<ServerPlayer> others = new ArrayList<>(candidates.stream().filter(other -> other != owner).toList());
        if (onTeam(owner)) return others.stream().filter(other -> Allies.allied(owner, other)).toList();
        net.minecraft.Util.shuffle(others, random);
        return List.copyOf(others.subList(0, Math.min(RANDOM_COMPANIONS, others.size())));
    }

    /**
     * How many must go (the Space-Time owner included) for a trip to start: on a team of {@link #TEAM_NEEDED} or more,
     * that many (December 2026, the user: "if there are more than 2 allies on a team ... 3 are required to be online for
     * this fight to happen"); otherwise just the owner.
     */
    public static int needed(ServerPlayer owner) {
        return teamSize(owner) >= TEAM_NEEDED ? TEAM_NEEDED : 1;
    }

    /** The trip's floor for a big team: the owner and two allies. */
    public static final int TEAM_NEEDED = 3;

    /** How many are on the owner's team (a hero team, else a scoreboard team), the owner included; 1 on none. */
    static int teamSize(ServerPlayer owner) {
        MinecraftServer server = owner.getServer();
        var team = server == null ? null : HeroTeams.teamOf(server, owner.getUUID());
        if (team != null) return team.members().size();
        return owner.getTeam() != null ? owner.getTeam().getPlayers().size() : 1;
    }

    private static boolean onTeam(ServerPlayer owner) {
        return owner.getServer() != null && HeroTeams.teamOf(owner.getServer(), owner.getUUID()) != null || owner.getTeam() != null;
    }

    /**
     * Sylar is down ({@code FrozenCityFight.beaten}): from here the trip is won, however it ends. The user, December 23,
     * 2026: "I want to make it to where we save peter regardless after the first sylar fight and take him from the past. No
     * choice this time." So everyone who was there took him, and he comes home with them even if the holder logs out, the
     * server stops or the trip's time runs out before they reach him (a win used to count only once Peter's scene had
     * ended: anything before that threw it away, and Sylar had to be beaten again).
     */
    public static void beaten() {
        Trip current = trip;
        if (current != null && current.show == null && current.won == null) current.won = List.copyOf(current.travellers);
    }

    /** Whether Sylar is beaten and Peter is still to be fetched: the sword won't take anyone home without him. */
    static boolean peterFirst() {
        return trip != null && trip.won != null && (com.jayptucker.heroesevolved.story.sylar.FrozenCityFight.running()
                || WayBackButterfly.running() || WayBackTheft.running() || WayBackPeter.running());
    }

    // ------------------------------------------------------------------
    // Freeze with the sword
    // ------------------------------------------------------------------

    /**
     * Freeze was pressed. Returns true when the sword takes it: then time doesn't stop, and the press is not charged.
     * The first time ever, a press with the sword in a quiet moment pulls at once. After that, the pull needs the key held
     * for {@link #HOLD_TICKS} (a tap is still Freeze, and returns false here). In the past, the same hold takes everyone
     * home, and a tap does nothing. Every refusal is said (December 2026: the first press, and a hold while another trip
     * was under way, refused in silence, and the sword seemed to do nothing). Once Sylar is beaten the sword never pulls
     * again: a hold says so ({@link WayBackData#won}).
     */
    public static boolean freeze(ServerPlayer player) {
        if (!SpaceTimeService.awakened(player) || !holdsSword(player)) return false;
        MinecraftServer server = player.getServer();
        // (Volume One isn't told: the sword stops time and nothing more. The console's trips, already under way, are played out.)
        if (server == null || trip == null && !com.jayptucker.heroesevolved.story.VolumeOne.told()) return false;
        Trip current = trip;
        if (current != null && current.stage == Stage.THERE && current.owner.equals(player.getUUID())) {
            HOLDS.putIfAbsent(player.getUUID(), clock);
            player.playNotifySound(SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, .8F, .7F);
            return true;
        }
        // The first time, the press itself pulls; if the pull is refused after all, it was only Freeze, and it says why
        // (begin speaks for a team too few itself).
        WayBackData data = WayBackData.get(server);
        if (current == null && !data.travelled() && !data.won()) {
            String refused = pullRefused(server, player);
            if (refused == null) return begin(player, false) == null;
            player.sendSystemMessage(Component.translatable(refused).withStyle(ChatFormatting.GRAY));
            return false;
        }
        // After that (to go back and try again): a tap is Freeze; held two seconds, the sword takes it (and gives back
        // what it cost), or says why it can't yet ({@link #holds}). December 2026: a refused hold used to be silent.
        HOLDS.putIfAbsent(player.getUUID(), clock);
        return false;
    }

    /** Why the sword can't pull {@code player} back now (a lang key), or null if it can. */
    static @Nullable String pullRefused(MinecraftServer server, ServerPlayer player) {
        if (com.jayptucker.heroesevolved.time.TimeCrack.cracked(server)) return "wayback.heroesevolved.cracked";
        if (WayBackData.get(server).won()) return "wayback.heroesevolved.done";
        if (trip != null || !cityFree(server)) return "wayback.heroesevolved.city_busy";
        if (!QuietMoment.now(player) || !TimeGather.fetchable(player)) return "wayback.heroesevolved.not_now";
        return null;
    }

    /** Freeze was let go: a hold that hadn't finished is only a tap. */
    public static void release(ServerPlayer player) {
        HOLDS.remove(player.getUUID());
    }

    // ------------------------------------------------------------------
    // Going
    // ------------------------------------------------------------------

    /**
     * Starts a trip for {@code owner}: everyone going is warned, then gathered, then taken into the past. {@code operator}
     * (the admin console) skips the sword, the quiet moment and the first-time rule, but never the checks that keep a
     * player safe: the city must be free and nobody is taken from another scene. Returns a refusal, or null.
     */
    public static @Nullable String begin(ServerPlayer owner, boolean operator) {
        MinecraftServer server = owner.getServer();
        if (server == null) return "No server.";
        if (trip != null) return "A trip into the past is already under way.";
        if (com.jayptucker.heroesevolved.time.TimeCrack.cracked(server)) return "Time is cracked (Sylar's dying strike): the way back is closed for good. Mend time from the admin console to test it.";
        if (!cityFree(server)) return "Odessa's city is busy or still being built; try again in a moment.";
        if (!TimeGather.fetchable(owner)) return owner.getName().getString() + " is in another scene or can't travel now.";
        Trip next = new Trip(owner.getUUID(), operator);
        // The player list holds only players at a connection; other mods' fake players are never in it.
        List<ServerPlayer> candidates = server.getPlayerList().getPlayers().stream()
                .filter(other -> other != owner && TimeGather.fetchable(other)).toList();
        List<ServerPlayer> party = party(owner, candidates, owner.getRandom());
        int needed = needed(owner);
        if (!operator && party.size() + 1 < needed) {
            owner.sendSystemMessage(Component.translatable("wayback.heroesevolved.too_few", needed, party.size() + 1)
                    .withStyle(ChatFormatting.GRAY));
            return "A team of " + teamSize(owner) + " needs " + needed + " online and free to go; " + (party.size() + 1) + " are.";
        }
        for (ServerPlayer other : party) next.asked.add(other.getUUID());
        trip = next;
        HOLDS.remove(owner.getUUID());
        TimeStopService.stop(owner);
        owner.sendSystemMessage(Component.translatable("wayback.heroesevolved.pull").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.ITALIC));
        ArmPosePayload.show(owner, ArmPose.TIME_STILL, WARNING_TICKS);
        ScreenTintPayload.send(owner, 0x607E58B8, WARNING_TICKS, ScreenTintPayload.Style.FLASH);
        owner.serverLevel().playSound(null, owner.getX(), owner.getY(), owner.getZ(), ModSounds.TIME_SLOW_STOP.get(), SoundSource.PLAYERS, .9F, .55F);
        for (UUID id : next.asked) {
            ServerPlayer other = server.getPlayerList().getPlayer(id);
            if (other != null) warn(owner, other);
        }
        return null;
    }

    /** Three seconds' warning: a violet seam behind them, a chime, and a line saying how to stay. */
    private static void warn(ServerPlayer owner, ServerPlayer other) {
        ServerLevel level = other.serverLevel();
        Vec3 behind = other.position().add(Vec3.directionFromRotation(0, other.getYRot()).scale(-1.2));
        AbilityEffects.send(level, AbilityEffectPayload.Kind.TIME_FOLD, behind, behind.add(0, 2.2, 0), 1);
        other.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1, .6F);
        ScreenTintPayload.send(other, 0x407E58B8, 30, ScreenTintPayload.Style.FLASH);
        other.sendSystemMessage(Component.translatable("wayback.heroesevolved.warned", owner.getName())
                .withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.ITALIC));
    }

    public static void tick(MinecraftServer server) {
        clock++;
        WayBackVision.tick(server);
        holds(server);
        Trip current = trip;
        if (current == null) return;
        current.ticks++;
        ServerPlayer owner = server.getPlayerList().getPlayer(current.owner);
        switch (current.stage) {
            case WARNING -> {
                if (owner == null || !owner.isAlive()) { trip = null; return; }
                for (UUID id : current.asked) {
                    ServerPlayer other = server.getPlayerList().getPlayer(id);
                    if (other != null && other.isShiftKeyDown() && current.stayed.add(id))
                        other.sendSystemMessage(Component.translatable("wayback.heroesevolved.stayed").withStyle(ChatFormatting.GRAY));
                }
                if (current.ticks >= WARNING_TICKS) gather(server, current, owner);
            }
            case GATHERING -> {
                // TimeGather folds to each in turn and lands the group in arrive(); a gather the owner dropped out of
                // sends everyone back where it found them, so the trip is simply over.
                if (owner == null || !owner.isAlive() || !TimeGather.gathering(owner)) {
                    if (current.stage == Stage.GATHERING) trip = null;
                }
            }
            case THERE -> there(server, current, owner);
        }
    }

    private static void gather(MinecraftServer server, Trip current, ServerPlayer owner) {
        if (!cityFree(server) || !TimeGather.fetchable(owner)) {
            owner.sendSystemMessage(Component.translatable("wayback.heroesevolved.closed").withStyle(ChatFormatting.GRAY));
            trip = null;
            return;
        }
        List<ServerPlayer> going = new ArrayList<>();
        for (UUID id : current.asked) {
            ServerPlayer other = server.getPlayerList().getPlayer(id);
            if (other != null && !current.stayed.contains(id) && TimeGather.fetchable(other)) going.add(other);
        }
        int needed = needed(owner);
        if (!current.operator && going.size() + 1 < needed) {
            // Too many crouched to stay: a big team goes three strong or not at all.
            for (ServerPlayer p : going) p.sendSystemMessage(Component.translatable("wayback.heroesevolved.too_few_stayed", needed).withStyle(ChatFormatting.GRAY));
            owner.sendSystemMessage(Component.translatable("wayback.heroesevolved.too_few_stayed", needed).withStyle(ChatFormatting.GRAY));
            trip = null;
            return;
        }
        current.stage = Stage.GATHERING;
        if (going.isEmpty()) {
            arrive(owner, List.of(owner.getUUID()), Map.of(owner.getUUID(), TimeIntroVisit.capture(owner)));
            return;
        }
        TimeGather.begin(owner, going, List.of(owner.getUUID()), WayBack::arrive);
    }

    /** The gathered group crosses into the past: tickets saved first, then everyone set down in the held moment. */
    static void arrive(ServerPlayer owner, List<UUID> group, Map<UUID, TimeIntroVisit> origins) {
        MinecraftServer server = owner.getServer();
        Trip current = trip;
        ServerLevel city = server == null ? null : server.getLevel(TimeIntroService.DIMENSION);
        if (current == null || city == null || TimeIntroService.sceneRunning()) {
            // The city was taken while gathering: everyone goes back where they were.
            if (server != null) for (UUID id : group) {
                ServerPlayer member = server.getPlayerList().getPlayer(id);
                TimeIntroVisit origin = origins.get(id);
                if (member != null && origin != null) send(server, member, origin);
            }
            owner.sendSystemMessage(Component.translatable("wayback.heroesevolved.closed").withStyle(ChatFormatting.GRAY));
            trip = null;
            return;
        }
        TimeIntroService.forceCity(city, true);
        Vec3 sylar = VisionGeometry.sylar();
        List<ServerPlayer> placed = new ArrayList<>();
        int index = 0;
        for (UUID id : group) {
            ServerPlayer member = server.getPlayerList().getPlayer(id);
            if (member == null || !member.isAlive()) continue;
            member.setData(ModDataAttachments.WAY_BACK_VISIT, origins.getOrDefault(id, TimeIntroVisit.capture(member)));
            TimeIntroService.persist(member);
            TimeIntroService.suspendPowers(member);
            member.closeContainer();
            member.stopRiding();
            member.ejectPassengers();
            // At the corner the breach, the held blast and Sylar are all seen from, out of the earlier visit's way, turned to him.
            Vec3 land = WayBackMoment.landing(index);
            land = new Vec3(land.x, WayBackPast.stand(city, land), land.z);
            float yaw = (float) (Mth.atan2(-(sylar.x - land.x), sylar.z - land.z) * Mth.RAD_TO_DEG);
            place(member, city, land.x, land.y, land.z, yaw, 4);
            placed.add(member);
            member.setPortalCooldown();
            TimeIntroService.persist(member);
            PacketDistributor.sendToPlayer(member, heldCue(true, com.jayptucker.heroesevolved.story.claire.ClaireStory.stolen(server)));
            member.playNotifySound(ModSounds.TIME_BLINK.get(), SoundSource.PLAYERS, .9F, .8F);
            member.playNotifySound(ModSounds.TIME_SLOW_STOP.get(), SoundSource.PLAYERS, .7F, .5F);
            ScreenTintPayload.send(member, 0x887E58B8, 24, ScreenTintPayload.Style.FLASH);
            current.travellers.add(id);
            index++;
        }
        current.stage = Stage.THERE;
        current.arrivedAt = current.ticks;
        WayBackPast.begin(city, owner, placed);
        WayBackData.get(server).went();
        // The chapter's title, for whoever hasn't seen it: the moment waits for it (WayBackPast.tick). What is said to them as they
        // land is said once they can read it.
        List<ServerPlayer> shown = placed.stream().filter(p -> ChapterTitles.due(p, ChapterTitles.Chapter.THREE)).toList();
        for (ServerPlayer p : placed) if (!shown.contains(p)) landed(p, owner);
        ChapterTitles.begin(ChapterTitles.Chapter.THREE, city, shown, placed.size(), false, p -> landed(p, owner));
    }

    private static void landed(ServerPlayer p, ServerPlayer owner) {
        p.sendSystemMessage(Component.translatable("wayback.heroesevolved.arrived").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.ITALIC));
        if (p.getUUID().equals(owner.getUUID())) p.sendSystemMessage(Component.translatable("wayback.heroesevolved.how_home").withStyle(ChatFormatting.GRAY));
    }

    /**
     * The Last Day's ending, held still for watching: no prompts, no grab (the awakening's held moment, without its act).
     * {@code moment}: the trip itself, whose film runs on through the stab and whose past selves make the world swim
     * ({@link WayBackMoment}); the Vibe vision only holds the frame.
     */
    static TimeIntroPayload heldCue(boolean moment, boolean stolen) {
        List<Integer> data = new ArrayList<>(VisionGeometry.finale().encode());
        data.add(Math.round(VisionGeometry.STILL * 10));
        data.add(moment ? 1 : 0);
        // A world where Sylar took Claire (an earlier trip's theft): Noah's arms are already empty.
        data.add(stolen ? 1 : 0);
        return new TimeIntroPayload(TimeIntroPayload.PAST_HELD, List.copyOf(data));
    }

    /** Everyone in the past now (the owner first), online. */
    public static List<ServerPlayer> travellers(MinecraftServer server) {
        Trip current = trip;
        if (current == null || current.stage != Stage.THERE) return List.of();
        List<ServerPlayer> out = new ArrayList<>();
        for (UUID id : current.travellers) {
            ServerPlayer member = server.getPlayerList().getPlayer(id);
            if (member != null) out.add(member);
        }
        return out;
    }

    /** The console showing one of the scenes in the past: nobody has travelled, and nothing in it is remembered. */
    public static com.jayptucker.heroesevolved.cutscene.Rehearsal rehearsal(com.jayptucker.heroesevolved.cutscene.Cutscene scene) {
        return new com.jayptucker.heroesevolved.cutscene.Rehearsal() {
            private Trip mine;

            @Override public @Nullable String refuses(ServerPlayer p) {
                ServerLevel city = p.getServer().getLevel(TimeIntroService.DIMENSION);
                if (city == null) return "this server has no Odessa";
                if (!FractureCity.get(city).ready()) return "Odessa is still being built";
                return trip != null || !cityFree(p.getServer()) ? "Odessa is in use by another scene" : null;
            }

            @Override public void set(ServerPlayer p) {
                ServerLevel city = p.getServer().getLevel(TimeIntroService.DIMENSION);
                mine = new Trip(p.getUUID(), true);
                mine.show = p;
                mine.stage = Stage.THERE;
                mine.arrivedAt = 0;
                mine.travellers.add(p.getUUID());
                trip = mine;
                TimeIntroService.forceCity(city, true);
                Vec3 sylar = VisionGeometry.sylar(), land = WayBackMoment.landing(0);
                land = new Vec3(land.x, WayBackPast.stand(city, land), land.z);
                com.jayptucker.heroesevolved.cutscene.Cutscenes.place(p, city, land,
                        (float) (Mth.atan2(-(sylar.x - land.x), sylar.z - land.z) * Mth.RAD_TO_DEG), 4);
                WayBackPast.begin(city, p, List.of(p));
            }

            @Override public void begin(ServerPlayer p) {
                if (trip != mine) return;
                PacketDistributor.sendToPlayer(p, heldCue(true, false));
                WayBackPast.show(p.serverLevel(), p, scene);
            }

            @Override public boolean tick(ServerPlayer p, int t) { return trip != mine || !WayBackWake.running() && !WayBackButterfly.running() && !WayBackTheft.running()
                    && !ChapterTitles.running(ChapterTitles.Chapter.THREE); }

            @Override public void end(ServerPlayer p) {
                if (trip == null || trip != mine) return;
                trip = null;
                ServerLevel city = p.getServer().getLevel(TimeIntroService.DIMENSION);
                WayBackPast.end(city);
                if (!p.hasDisconnected()) PacketDistributor.sendToPlayer(p, new TimeIntroPayload(TimeIntroPayload.CANCEL));
                if (city != null && !TimeIntroService.sceneRunning() && !WayBackVision.staging())
                    TimeIntroService.forceCity(city, false);
            }
        };
    }

    private static void there(MinecraftServer server, Trip current, @Nullable ServerPlayer owner) {
        ServerLevel city = server.getLevel(TimeIntroService.DIMENSION);
        if (current.show != null) {
            // Whoever shows it ends it (cutscene/Cutscenes).
            if (city != null) WayBackPast.tick(city, current.show, List.of(current.show));
            return;
        }
        if (owner == null || !owner.isAlive() || city == null || !TimeIntroService.isCity(owner.level())) {
            // Without the one holding the sword, nobody stays in the past.
            home(server, false);
            return;
        }
        current.travellers.removeIf(id -> {
            ServerPlayer member = server.getPlayerList().getPlayer(id);
            if (member == null) return true; // Their saved ticket brings them home when they come back.
            if (!TimeIntroService.isCity(member.level())) {
                recover(member);
                return true;
            }
            keepInside(city, member);
            return false;
        });
        WayBackPast.tick(city, owner, travellers(server));
        // (The title isn't time in the past.)
        if (ChapterTitles.running(ChapterTitles.Chapter.THREE)) current.arrivedAt++;
        if (current.ticks - current.arrivedAt >= TRIP_CAP) home(server, false);
    }

    /**
     * In the held moment, anywhere in Odessa and its outskirts (as far as the city is drawn) but into the held blast, whose
     * dust burns and shoves back ({@link WayBackDust}). The past bunker's hall is left be (only the console puts anyone
     * there; the breach turns travellers back).
     */
    private static void keepInside(ServerLevel city, ServerPlayer player) {
        if (WayBackPast.inHall(player.position())) return;
        double lo = com.jayptucker.heroesevolved.time.intro.city.CityGrid.OUTER_MIN + 1.5,
                hi = com.jayptucker.heroesevolved.time.intro.city.CityGrid.OUTER_MAX - 0.5;
        double x = Math.clamp(player.getX(), lo, hi), z = Math.clamp(player.getZ(), lo, hi);
        if (x != player.getX() || z != player.getZ()) place(player, city, x, player.getY(), z, player.getYRot(), player.getXRot());
        WayBackDust.tick(city, player);
    }

    /** Holds of Freeze with the sword: a ring of chimes while it fills; at two seconds, the sword takes it. */
    private static void holds(MinecraftServer server) {
        for (Map.Entry<UUID, Integer> hold : List.copyOf(HOLDS.entrySet())) {
            ServerPlayer player = server.getPlayerList().getPlayer(hold.getKey());
            if (player == null || !player.isAlive() || !holdsSword(player)) {
                HOLDS.remove(hold.getKey());
                continue;
            }
            int held = clock - hold.getValue();
            if (held > 0 && held % 10 == 0 && held < HOLD_TICKS)
                player.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, .7F, .6F + held / (float) HOLD_TICKS);
            if (held < HOLD_TICKS) continue;
            HOLDS.remove(hold.getKey());
            Trip current = trip;
            if (current != null && current.stage == Stage.THERE && current.owner.equals(player.getUUID())) {
                if (peterFirst()) player.sendSystemMessage(Component.translatable("wayback.heroesevolved.not_without_peter")
                        .withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.ITALIC));
                // Once the hold is lost, time is already running: the dust takes them home, not the sword.
                else if (!WayBackHold.lost()) home(server, true);
            } else {
                String refused = pullRefused(server, player);
                if (refused != null) {
                    player.sendSystemMessage(Component.translatable(refused).withStyle(ChatFormatting.GRAY));
                    continue;
                }
                // The Freeze the tap began gives way to the pull, and what it cost comes back (only if it ran).
                boolean froze = TimeStopService.hasActiveField(player);
                TimeStopService.stop(player);
                if (froze) PlayerEnergyService.restore(player,
                        TimeStopService.energyCostForLevel(PlayerProgressionService.getLevel(player)));
                begin(player, false); // A refusal there (a team too few) speaks for itself.
            }
        }
    }

    // ------------------------------------------------------------------
    // Coming home
    // ------------------------------------------------------------------

    /**
     * Everyone in the past comes home: the Space-Time owner to where they were taken from, everyone else beside them in a
     * ring of open standing spots, or on their own spot where that can't be (another dimension, no room).
     */
    public static void home(MinecraftServer server, boolean completed) { home(server, completed ? Ending.HOME : Ending.EARLY); }

    /** As {@link #home(MinecraftServer, boolean)}, with the line for how it ended: once Sylar is beaten, always with Peter. */
    public static void home(MinecraftServer server, Ending how) {
        Trip current = trip;
        if (current != null && current.show != null) {
            // Nobody travelled: the showing is stopped, and that puts them back.
            com.jayptucker.heroesevolved.cutscene.Cutscenes.stop(current.show);
            return;
        }
        trip = null;
        if (current == null) return;
        Ending ending = current.won != null ? Ending.PETER_TAKEN : how;
        ServerPlayer owner = server.getPlayerList().getPlayer(current.owner);
        TimeIntroVisit ownerHome = owner == null ? null : owner.getData(ModDataAttachments.WAY_BACK_VISIT);
        int ring = 0;
        List<ServerPlayer> landed = new java.util.ArrayList<>();
        for (UUID id : current.travellers) {
            ServerPlayer member = server.getPlayerList().getPlayer(id);
            if (member == null) continue;
            landed.add(member);
            TimeIntroVisit ticket = member.getData(ModDataAttachments.WAY_BACK_VISIT);
            if (!ticket.pending()) continue;
            TimeIntroVisit land = ticket;
            if (ownerHome != null && ownerHome.pending() && member != owner && ownerHome.dimension().equals(ticket.dimension())) {
                ServerLevel there = level(server, ownerHome);
                Vec3 spot = there == null ? null : beside(there, member, ownerHome, ring++);
                if (spot != null) land = new TimeIntroVisit(true, ownerHome.dimension(), spot.x, spot.y, spot.z,
                        yawToward(spot, ownerHome), 0);
            }
            send(server, member, land);
            member.setData(ModDataAttachments.WAY_BACK_VISIT, TimeIntroVisit.empty());
            TimeIntroService.persist(member);
            PacketDistributor.sendToPlayer(member, new TimeIntroPayload(TimeIntroPayload.CANCEL));
            ScreenTintPayload.send(member, 0x907E58B8, 20, ScreenTintPayload.Style.FLASH);
            member.playNotifySound(ModSounds.TIME_BLINK.get(), SoundSource.PLAYERS, .9F, 1.1F);
            member.sendSystemMessage(Component.translatable(ending.line).withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.ITALIC));
        }
        // Beaten, the moment is finished for this world; while Sylar still stands the owner may go back, and is told how.
        if (ending.won()) {
            WayBackData.get(server).win();
            // Sylar left on the owner's power and took Claire: her call comes a minute from now (story/claire).
            com.jayptucker.heroesevolved.story.claire.ClaireStory.schedule(server, owner, landed);
            for (ServerPlayer member : landed) com.jayptucker.heroesevolved.journal.Objectives.complete(member, com.jayptucker.heroesevolved.journal.Objectives.WAY_BACK);
            // Peter lands with them, beside the Space-Time owner (or the first of them, if the owner is gone).
            com.jayptucker.heroesevolved.story.companion.PeterHome.arrive(server, owner != null ? owner : landed.isEmpty() ? null : landed.getFirst(),
                    current.won != null ? current.won : List.copyOf(current.travellers));
        }
        if (owner != null && !ending.won())
            owner.sendSystemMessage(Component.translatable("wayback.heroesevolved.try_again").withStyle(ChatFormatting.GRAY));
        ServerLevel city = server.getLevel(TimeIntroService.DIMENSION);
        WayBackPast.end(city);
        if (city != null && !TimeIntroService.sceneRunning()
                && !WayBackVision.staging()) TimeIntroService.forceCity(city, false);
    }

    /** Where the {@code index}th companion lands round the owner's return point: a ring two and a half blocks out. */
    private static @Nullable Vec3 beside(ServerLevel level, ServerPlayer member, TimeIntroVisit home, int index) {
        Vec3 center = new Vec3(home.x(), home.y(), home.z());
        for (int attempt = 0; attempt < 8; attempt++) {
            double angle = Math.PI * 2 * (index + attempt) / 6.0;
            Vec3 spot = center.add(Math.cos(angle) * 2.5, 0, Math.sin(angle) * 2.5);
            if (level.hasChunkAt(net.minecraft.core.BlockPos.containing(spot))
                    && level.noCollision(member, member.getDimensions(member.getPose()).makeBoundingBox(spot))
                    && !level.noCollision(member, member.getDimensions(member.getPose()).makeBoundingBox(spot.add(0, -0.5, 0))))
                return spot;
        }
        return null;
    }

    private static float yawToward(Vec3 from, TimeIntroVisit to) {
        return (float) (Mth.atan2(-(to.x() - from.x), to.z() - from.z) * Mth.RAD_TO_DEG);
    }

    private static @Nullable ServerLevel level(MinecraftServer server, TimeIntroVisit ticket) {
        return server.getLevel(ResourceKey.create(Registries.DIMENSION, ticket.dimension()));
    }

    private static void send(MinecraftServer server, ServerPlayer member, TimeIntroVisit to) {
        ServerLevel there = level(server, to);
        if (there == null) there = server.overworld();
        place(member, there, to.x(), to.y(), to.z(), to.yaw(), to.pitch());
    }

    /** Sets a traveller down. A fake player's connection ignores teleports (previews' stand-ins), so it is moved by hand. */
    private static void place(ServerPlayer member, ServerLevel level, double x, double y, double z, float yaw, float pitch) {
        member.teleportTo(level, x, y, z, yaw, pitch);
        if (member instanceof FakePlayer) member.moveTo(x, y, z, yaw, pitch);
        member.setDeltaMovement(Vec3.ZERO);
        member.fallDistance = 0;
    }

    /**
     * A traveller who logged out in the past, or whose server stopped, comes back to where they were taken from.
     * Called on login (before the city's own fallback) and when one leaves the city by other means.
     */
    public static void recover(ServerPlayer player) {
        TimeIntroVisit ticket = player.getData(ModDataAttachments.WAY_BACK_VISIT);
        if (!ticket.pending()) return;
        Trip current = trip;
        if (current != null && current.stage == Stage.THERE && current.travellers.contains(player.getUUID())
                && TimeIntroService.isCity(player.level())) return; // Still in the trip.
        if (current != null) current.travellers.remove(player.getUUID());
        MinecraftServer server = player.getServer();
        if (server == null) return;
        if (TimeIntroService.isCity(player.level())) send(server, player, ticket);
        // They were there when Sylar went down: it is theirs too, though the others came home without them.
        if (WayBackData.get(server).won() && com.jayptucker.heroesevolved.story.companion.PeterData.get(server).savers().contains(player.getUUID()))
            WayBackPeter.award(List.of(player));
        player.setData(ModDataAttachments.WAY_BACK_VISIT, TimeIntroVisit.empty());
        TimeIntroService.persist(player);
        PacketDistributor.sendToPlayer(player, new TimeIntroPayload(TimeIntroPayload.CANCEL));
    }

    /**
     * A traveller who would die in the past doesn't. In Sylar's second fight they drop to one knee until a friend lifts them
     * ({@code FrozenCityFight.knockDown}); before it (or with no fight) they are left on their feet. A killing blow on the
     * holder loses the hold, though: time runs, and everyone goes home. (Not once Sylar is beaten: it can't be lost then.)
     */
    public static boolean spare(ServerPlayer player) {
        if (!travelling(player) || !TimeIntroService.isCity(player.level())) return false;
        if (WayBackHold.holding(player)) {
            player.setHealth(Math.max(1, player.getMaxHealth() / 2));
            if (player.getServer() != null) WayBackHold.lose(player.getServer());
            return true;
        }
        if (!com.jayptucker.heroesevolved.story.sylar.FrozenCityFight.knockDown(player)) player.setHealth(Math.max(1, player.getMaxHealth() / 2));
        return true;
    }

    /** Server stopping: everyone in the past goes home now, so nobody wakes up in the city. */
    public static void shutdown(MinecraftServer server) {
        home(server, false);
        HOLDS.clear();
        WayBackVision.shutdown(server);
    }

    /** Remembers the owner of Space-Time for the vision; called on login. */
    public static void seen(ServerPlayer player) {
        if (player.getServer() != null && SpaceTimeService.awakened(player) && !(player instanceof FakePlayer))
            WayBackData.get(player.getServer()).owner(player.getUUID(), player.getGameProfile().getName());
    }

    // ------------------------------------------------------------------
    // Admin
    // ------------------------------------------------------------------

    /** For the console: where the trip is. */
    public static String status(MinecraftServer server) {
        WayBackData data = WayBackData.get(server);
        String world = (data.travelled() ? "gone back " + data.trips() + "x" : "never gone back") + (data.won() ? ", Sylar beaten (the sword won't pull again)" : "")
                + (data.owner() == null ? ", no Space-Time owner seen" : ", Space-Time: " + data.ownerName());
        Trip current = trip;
        if (current == null) return "No trip; " + world + ". " + WayBackVision.status();
        String owner = name(server, current.owner);
        if (current.show != null) return "Odessa is showing " + owner + " a cutscene; " + world + ".";
        return switch (current.stage) {
            case WARNING -> "Warning " + current.asked.size() + " to come with " + owner + " (" + current.stayed.size() + " staying); " + world;
            case GATHERING -> owner + " is gathering the party; " + world;
            case THERE -> current.travellers.size() + " in the past with " + owner + ": " + WayBackPast.status() + "; " + world;
        };
    }

    private static String name(MinecraftServer server, UUID id) {
        ServerPlayer player = server.getPlayerList().getPlayer(id);
        return player == null ? "an offline player" : player.getName().getString();
    }

    /** The console's Next beat: moves the frozen moment on to its next beat. */
    public static String next(MinecraftServer server) {
        Trip current = trip;
        ServerLevel city = server.getLevel(TimeIntroService.DIMENSION);
        ServerPlayer owner = current == null ? null : server.getPlayerList().getPlayer(current.owner);
        if (current == null || current.show != null || current.stage != Stage.THERE || owner == null || city == null) return "Nobody is in the past.";
        return WayBackPast.next(city, owner, travellers(server));
    }

    /** The console's Slip the grip: the holder's grip slips once, as when their bar falls past another share. */
    public static String slip(MinecraftServer server) { return WayBackHold.slipNow(server); }

    /** The console's Lose the hold: the holder's body gives out, time runs, and everyone goes home. */
    public static String lose(MinecraftServer server) { return WayBackHold.loseNow(server); }

    /** The console's Touch Peter (after Sylar is beaten): the holder brings him into the stopped time. */
    public static String touchPeter(MinecraftServer server) { return WayBackPeter.touchNow(server); }

    /** Ends any trip (everyone home) and any vision of one. */
    public static String cancel(MinecraftServer server) {
        boolean any = trip != null || WayBackVision.staging(), won = trip != null && trip.won != null;
        home(server, false);
        WayBackVision.cancel(server);
        return !any ? "No trip or vision was running." : won ? "Ended the trip; everyone in the past is home, and Peter with them (Sylar was beaten)."
                : "Ended the trip; everyone in the past is home.";
    }

    /** The console's Finish: the way back won with nobody on it, and what follows: Peter comes home, and Claire's call is due. */
    public static String finish(MinecraftServer server) {
        if (trip != null) return "Someone is on the way back now: beat Sylar from the console, or cancel the trip, instead.";
        WayBackData.get(server).win();
        com.jayptucker.heroesevolved.story.companion.PeterHome.owed(server);
        com.jayptucker.heroesevolved.story.claire.ClaireStory.schedule(server, null, List.of());
        return "The way back is marked won (Sylar beaten): Peter comes home, and Claire's call comes in a minute. The End opens once she is freed.";
    }

    /** The admin's reset: the world has never gone back, and {@code player} (if any) may see the vision again. */
    public static String reset(MinecraftServer server, @Nullable ServerPlayer player) {
        WayBackData.get(server).reset();
        if (player != null) WayBackVision.forget(player);
        return "Reset the way back: the next Freeze with the sword pulls at once"
                + (player == null ? "." : ", and " + player.getName().getString() + " may see the vision again.");
    }
}

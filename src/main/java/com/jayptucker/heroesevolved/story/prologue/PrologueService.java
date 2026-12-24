package com.jayptucker.heroesevolved.story.prologue;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.company.CompanyAgentEntity;
import com.jayptucker.heroesevolved.config.HeroesEvolvedConfig;
import com.jayptucker.heroesevolved.effects.SpeechBubble;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.ScreenTintPayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.network.TimeIntroPayload;
import com.jayptucker.heroesevolved.registry.ModBlocks;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Role;
import com.jayptucker.heroesevolved.story.bunker.BunkerBuilder;
import com.jayptucker.heroesevolved.story.bunker.BunkerData;
import com.jayptucker.heroesevolved.story.bunker.BunkerLayout;
import com.jayptucker.heroesevolved.story.bunker.HelixWard;
import com.jayptucker.heroesevolved.story.bunker.BunkerService;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberBlock;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.story.bunker.PastBunker;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.time.intro.FractureCity;
import com.jayptucker.heroesevolved.time.intro.TimeIntroService;
import com.jayptucker.heroesevolved.time.intro.VisionCrowd;
import com.jayptucker.heroesevolved.time.intro.city.Apartments;
import com.jayptucker.heroesevolved.time.intro.city.CityGrid;
import com.jayptucker.heroesevolved.time.intro.city.Market;
import com.jayptucker.heroesevolved.weapons.PowerWeapons;
import net.minecraft.ChatFormatting;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The Last Day: how every new player's story begins.
 * <ol>
 *   <li><b>Apartment.</b> You wake in your apartment in the Odessa Arms, a block from Primatech Paper, on the Last Day.
 *   Everyone meets in the lobby downstairs; the street doors open when all of you are there (or a minute after the
 *   last of you woke).</li>
 *   <li><b>Evening.</b> The doors open. Odessa is having an ordinary evening; its people talk about their day. You're
 *   sent for groceries at the City Market, up the avenue: the thread of light leads in at its door to the checkout
 *   counter, then back out front. Twenty seconds after the last of you has been to the counter, the light appears (or
 *   when the evening's time is up). Wooden doors open and shut by hand all day ({@link #useDoor}).</li>
 *   <li><b>The light.</b> Far up the avenue, a man begins to glow, and the wave throws everyone down. Guynorman is pinned
 *   under the market's front; Theresa is dead up the avenue; Sylar may take someone on the way back; Peter and Sylar
 *   fight over the city ({@link LastDayFight}, {@link LastDaySnatch}).</li>
 *   <li><b>The breach.</b> Once the fight is over, Peter throws the stone off Guynorman and tears a breach open into the
 *   stasis hall under Primatech ({@link LastDayBreach}). Carry him and whoever else is trapped through it. When time is
 *   up the breach takes whoever is still out.</li>
 *   <li><b>The cinematic.</b> Once the last of you is through, about a minute: Ted goes off, Peter holds the blast in
 *   slowed time, Sylar runs him through, time comes back and the blast bursts through the closing breach; the view goes
 *   to your own eyes as it comes down the hall at you, throws you into the wall behind and knocks you out
 *   ({@link LastDayFinale}, drawn by {@code client/effects/intro/LastDayCinematic}).</li>
 *   <li><b>The pods.</b> Out cold, you're sealed in your own pod without ever seeing it: the dark holds over a few bars
 *   of music, then <i>103 years later...</i></li>
 * </ol>
 * Then the bunker under spawn wakes you, in the pod with the same number ({@link BunkerService#handOff}). One of a group
 * may be drawn for the sealed Helix Ward instead ({@link HelixWard}): carried to its private pod and dosed.
 */
public final class PrologueService {
    public static final String TAG = "heroesevolved_last_day";
    /** Set on a player once they are sealed in their pod, so a crash past that point goes straight to waking. */
    public static final String SLEPT = "heroesevolved_last_day_slept";
    /** Where the survivors are waved in, in front of Primatech's doors. */
    public static final Vec3 ENTRANCE = new Vec3(CityGrid.SHAFT_X + .5, CityGrid.STREET_Y + .5, 105.5);
    /** Members above ground stay in the southern city, as the Time vision's visitors once did, with the south blocks open. */
    public static final int ROAM_X0 = -92, ROAM_X1 = 96, ROAM_Z0 = -4, ROAM_Z1 = 126;
    /** Pod 14: Claire's. */
    public static final int CLAIRE = BunkerLayout.CLAIRE;

    /** CINEMATIC: the last of them is through Peter's breach, and the ending plays (LastDayFinale). */
    enum Phase { APARTMENT, EVENING, LIGHT, CINEMATIC, PODS }

    static final class Member {
        final UUID id;
        final int unit;
        /** Said they're ready, standing in the lobby; told how to (the chat button) once each time they come down. */
        boolean ready, prompted, inside, stowed, shot, shopped;
        /** The instruction line they were last given (a TimeIntroPayload stage), so it's sent only when it changes. */
        int hint = -1;
        int pod = -1;
        Member(UUID id, int unit) { this.id = id; this.unit = unit; }
    }

    static final class Run {
        Phase phase = Phase.APARTMENT;
        /** Ticks in the current phase; ticks since the evening began (the crowd's clock); when the last member arrived. */
        int age, clock, lastJoin;
        final Map<UUID, Member> members = new LinkedHashMap<>();
        final int ready = 20 * HeroesEvolvedConfig.COMMON.prologueReadySeconds.get();
        final int evening = 20 * HeroesEvolvedConfig.COMMON.prologueEveningSeconds.get();
        /** The light's run: never shorter than the fight, the wave and a minute and a half to get down. */
        final int run = PrologueTimeline.run(20 * HeroesEvolvedConfig.COMMON.prologueRunSeconds.get());
        /** Ticks since the light appeared (-1 before it), whatever phase the day is in, and the evening clock it came at. */
        int sinceLight = -1, lightClock;
        /** Ticks someone spent in a conversation after the wave: the deadline waits that much longer for them. */
        int grace;
        /** Sylar breaking off from the fight to take someone running back to Guynorman (LastDaySnatch); null before the light. */
        LastDaySnatch snatch;
        /** Peter freeing Guynorman, his breach into the hall, and the cinematic (LastDayBreach); null before the light. */
        LastDayBreach breach;
        /** The fight's facades, the people the rubble catches, the wave, the thread of light, and what the day broke. */
        LastDayFight.Facades facades = LastDayFight.Facades.GUESS;
        LastDayRescue rescue;
        LastDayWave wave = new LastDayWave();
        /** The buildings coming apart after the wave. */
        final LastDayCrumble crumble = new LastDayCrumble();
        final LastDayGuide guide = new LastDayGuide();
        final LastDayDamage damage = new LastDayDamage();
        /** Odessa's people who come down Primatech's stair after the sirens: into the hall, shut out, then the pods. */
        final LastDayShelter shelter = new LastDayShelter();
        /** Guynorman, the neighbour at the market, and his wife Theresa. */
        LastDayFamily family;
        /** Someone has stepped out of the market to look, and the day has jumped to the wave. */
        boolean looked;
        /** What the fight has done to the street once each: the crash, the crater. */
        boolean crashed, cratered;
        /** The agents have drawn their guns; the sirens have started; the vault stands open. */
        boolean drawn, sirens, vaultOpen;
        VisionCrowd crowd;
        StoryActorEntity noah, claire;
        final List<CompanyAgentEntity> agents = new ArrayList<>();
        final List<Bubble> bubbles = new ArrayList<>();
        /** The stasis hall's lights as they were when the blow came, for the flicker. */
        final Map<BlockPos, BlockState> lamps = new java.util.HashMap<>();
        /** The vault at the foot of the stair has shut behind the last of them, and the safe house's age when it did. */
        boolean sealed;
        int sealedAt = -1;
        /** The evening's clock tick the light appears at, once everyone has reached the beacon (-1 until then). */
        int lightAt = -1;
        /** The one drawn for the Helix Ward's private pod when the light appeared, if anyone was. */
        UUID ward;
        /** When the first of them said they were ready (-1 until then), and whether the vote to go on has been offered. */
        int firstReady = -1;
        boolean voteOffered;
        /**
         * The console showing its film to someone (cutscene/Cutscenes), who isn't living the day: nothing is drawn, given
         * or remembered, nobody joins it, and it stops when the film does. {@code rolling}: past the dark before it.
         */
        ServerPlayer show;
        boolean rolling, shown;
    }

    private record Bubble(Display.TextDisplay display, int until) {}

    private static Run run;
    /** New players waiting for the city, or for a run already under way to end. */
    private static final Set<UUID> WAITING = new LinkedHashSet<>();
    /** The last word each waiting player was given, so they hear only when it changes. */
    private static final Map<UUID, String> NOTICE = new java.util.HashMap<>();
    private static boolean forced;
    /** An admin asked for the next day to start at the pods (toPods while the city was still being built). */
    private static boolean podsNext;

    private PrologueService() {}

    // ------------------------------------------------------------------
    // Who is in it
    // ------------------------------------------------------------------

    /** A Last Day is playing in the city. */
    public static boolean running() { return run != null; }

    public static boolean isMember(ServerPlayer player) { return run != null && run.members.containsKey(player.getUUID()); }

    public static boolean isWaiting(ServerPlayer player) { return WAITING.contains(player.getUUID()); }

    /** The scene's own people, agents and actors, allowed in the city. */
    public static boolean isScene(Entity entity) { return entity.getTags().contains(TAG); }

    /** Whether this new player should live the Last Day before waking (rather than waking at once). */
    public static boolean wanted(ServerPlayer player) {
        return lives(player) && !com.jayptucker.heroesevolved.data.LifelongFlags.has(player, SLEPT);
    }

    /** Whether the Last Day can be lived on this server at all (its config, and Odessa itself). */
    public static boolean lives(ServerPlayer player) {
        return HeroesEvolvedConfig.COMMON.bunkerEnabled.get() && HeroesEvolvedConfig.COMMON.prologueEnabled.get()
                && player.getServer().getLevel(TimeIntroService.DIMENSION) != null;
    }

    /** A new player is ready to begin: into the run waiting in its apartments, or into the queue. */
    public static void join(ServerPlayer player) {
        // While Odessa loads: a black card that says the story is told with music, so turn it up (sent before the move
        // into the city, so it is up before the "Loading terrain" screen).
        cue(player, TimeIntroPayload.PROLOGUE_MUSIC_CARD);
        if (run != null && open(run)) {
            add(player, run);
            return;
        }
        WAITING.add(player.getUUID());
        // Held until the city has room: a black screen, nothing to do but wait.
        ScreenTintPayload.send(player, 0xFF000000, 60, ScreenTintPayload.Style.HOLD);
    }

    /** Ends a player's part in the Last Day at once and wakes them in the bunker, 103 years later. */
    public static void skip(ServerPlayer player) {
        if (run != null && run.show == player) { com.jayptucker.heroesevolved.cutscene.Cutscenes.stop(player); return; }
        WAITING.remove(player.getUUID());
        if (run != null && run.members.containsKey(player.getUUID())) {
            Member member = run.members.remove(player.getUUID());
            handOff(player, member);
            if (run.members.isEmpty()) end(player.getServer());
        } else {
            com.jayptucker.heroesevolved.data.LifelongFlags.set(player, SLEPT);
            BunkerService.handOff(player);
        }
    }

    /** How many more of Odessa's people the Last Day puts on the side streets, beyond the avenue's own crowd. */
    public static final int EXTRA_CROWD = 44;

    /** Who arrives late, after the doors open, still has an evening to live if this much of it is left. */
    static final int LATE_JOIN_TICKS = 20 * 40;

    /**
     * Whether a newcomer can still join this run: while its apartments wait, or early enough in the evening. The evening
     * ends when the light comes, and that is usually Guynorman's story being cut off ({@code lightAt}), long before the
     * evening's own timer: counting from the timer alone let someone wake in their flat seconds before the light. Once he
     * has begun the story, nobody new comes in.
     */
    static boolean open(Run current) {
        if (current.show != null) return false;
        if (current.phase == Phase.APARTMENT) return true;
        if (current.phase != Phase.EVENING) return false;
        if (current.family != null && current.family.telling) return false;
        int ends = current.lightAt >= 0 ? Math.min(current.evening, current.lightAt) : current.evening;
        return ends - current.clock >= LATE_JOIN_TICKS;
    }

    /**
     * Ready to go out: the chat button ({@code /lastday ready}) or typing "ready", standing in the lobby. When it's
     * everyone, the street doors open; until then the ready ones are told to wait for their friends.
     */
    public static void ready(ServerPlayer player) {
        Member member = run == null ? null : run.members.get(player.getUUID());
        if (member == null || run.phase != Phase.APARTMENT || member.ready) return;
        if (!Apartments.inLobby(player.position())) {
            player.displayClientMessage(Component.translatable("prologue.heroesevolved.ready_downstairs"), true);
            return;
        }
        member.ready = true;
        if (run.firstReady < 0) run.firstReady = run.age;
        long waiting = run.members.values().stream().filter(m -> !m.ready).count();
        if (waiting == 0) return;   // Everyone: the doors simply open on the next tick.
        player.sendSystemMessage(guide(Component.translatable("prologue.heroesevolved.wait_for_friends", waiting)));
    }

    /** Whether a member may break this block: only the rubble the fight brought down on someone. */
    public static boolean mayBreak(ServerPlayer player, BlockPos pos) {
        return run != null && run.rescue != null && run.members.containsKey(player.getUUID()) && run.rescue.breakable(pos);
    }

    /** A member's break was refused: on the stone over Guynorman it won't move, and he tells them to stop. */
    public static void refused(ServerPlayer player, BlockPos pos) {
        if (run == null || run.family == null || !run.members.containsKey(player.getUUID()) || !run.family.heavy(pos)) return;
        run.family.tried(player, listeners(player.getServer(), run));
    }

    /** Whether {@code target} is one of the people the rubble caught, or Guynorman once he's free of the stone. */
    public static boolean isVictim(Entity target) {
        if (run == null) return false;
        if (run.family != null && run.family.guy == target && run.family.freed) return true;
        if (run.rescue == null) return false;
        for (LastDayRescue.Victim v : run.rescue.victims) if (v.body == target) return true;
        return false;
    }

    /** {@code /lastday reply <1-3>}: a member answers Guynorman's "Doing all right?" (as the box's buttons do). */
    public static void reply(ServerPlayer player, int pick) {
        if (run == null || run.family == null || !run.members.containsKey(player.getUUID()) || run.phase != Phase.EVENING) return;
        run.family.reply(player, pick);
    }

    /**
     * A member right-clicks Guynorman: a word face to face in the dialogue box, when there's one to have (his hello in the
     * evening, his plea under the slab, asking after Theresa). True if a conversation began.
     */
    public static boolean talk(ServerPlayer player, net.minecraft.world.entity.Entity target) {
        if (run == null || run.family == null || !run.members.containsKey(player.getUUID())) return false;
        Run current = run;
        return run.family.talk(player, target, listeners(player.getServer(), run),
                p -> current.wave != null && current.wave.downNow(p, current.sinceLight), run.phase != Phase.EVENING);
    }

    /**
     * Sneak and right-click someone freed from the rubble, or the ground beside them: they're lifted into the member's
     * arms. Trying while they're still buried says to dig them out first. True if it was handled (lifted or told why not).
     */
    public static boolean lift(ServerPlayer player, Vec3 near) {
        if (run == null || run.rescue == null || !run.members.containsKey(player.getUUID()) || !player.isShiftKeyDown()
                || com.jayptucker.heroesevolved.entity.EntityCarryService.isCarrying(player)) return false;
        // Guynorman, once Peter has taken the stone off him: he can't walk.
        if (run.family != null && run.family.lift(player, near)) return true;
        LastDayRescue.Victim free = run.rescue.near(near, 2.5, LastDayRescue.State.FREE);
        if (free != null && player.position().distanceToSqr(free.body.position()) <= 4.5 * 4.5) {
            if (run.rescue.lift(player, free)) return true;
            player.displayClientMessage(Component.translatable("prologue.heroesevolved.no_room"), true);
            return true;
        }
        LastDayRescue.Victim buried = run.rescue.near(near, 2.5, LastDayRescue.State.PINNED);
        if (buried == null) return false;
        player.displayClientMessage(Component.translatable("prologue.heroesevolved.dig_first", buried.shortName()), true);
        return true;
    }

    /** Whether a member has someone in their arms (so they may set them down on the city's blocks). */
    public static boolean carrying(ServerPlayer player) {
        return run != null && run.members.containsKey(player.getUUID()) && com.jayptucker.heroesevolved.entity.EntityCarryService.isCarrying(player);
    }

    /** "ready", typed in chat in the lobby, counts as the button. True if it was taken that way. */
    public static boolean chat(ServerPlayer player, String message) {
        Member member = run == null ? null : run.members.get(player.getUUID());
        if (member == null || run.phase != Phase.APARTMENT || member.ready) return false;
        String said = message.trim().toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z' ]", "");
        if (!READY_WORDS.contains(said)) return false;
        ready(player);
        return member.ready;
    }

    private static final Set<String> READY_WORDS = Set.of("ready", "im ready", "i'm ready", "rdy", "ready up", "lets go", "let's go");

    /**
     * Ready players who have waited this long for the rest may go without them ({@code /lastday go}): the doors open, and
     * whoever is still upstairs follows when they come down.
     */
    public static void goWithout(ServerPlayer player) {
        Member member = run == null ? null : run.members.get(player.getUUID());
        if (member == null || run.phase != Phase.APARTMENT || !member.ready || !run.voteOffered) return;
        evening(player.getServer(), city(player.getServer()), run, true);
    }

    /** The lobby's line: where you are, and the button to say you're ready (or type it). */
    private static Component readyPrompt(boolean alone) {
        Component button = Component.translatable("prologue.heroesevolved.ready_button").withStyle(style -> style
                .withColor(ChatFormatting.GREEN).withBold(true)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/lastday ready"))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.translatable("prologue.heroesevolved.ready_hover"))));
        return guide(Component.translatable(alone ? "prologue.heroesevolved.lobby_alone" : "prologue.heroesevolved.lobby", button));
    }

    /**
     * A line of the story's guidance in chat: bold, after {@code »}, in the instruction colour the client's own lines use
     * ({@code gui/TimeIntroCaption}). The day writes nothing else to chat: no narration, no one else's words.
     */
    static Component guide(Component text) {
        return Component.literal("» ").append(text).withStyle(style -> style.withColor(0xFFE3A8).withBold(true));
    }

    /** The vote to go on without whoever hasn't readied. */
    private static Component votePrompt(long waiting) {
        Component button = Component.translatable("prologue.heroesevolved.go_button").withStyle(style -> style
                .withColor(ChatFormatting.YELLOW).withBold(true)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/lastday go"))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.translatable("prologue.heroesevolved.go_hover"))));
        return guide(Component.translatable("prologue.heroesevolved.vote", waiting, button));
    }

    /** Whether a hand can open or shut this: a wooden door or a fence gate (iron needs power; the vault is iron). */
    public static boolean openableByHand(BlockState state) {
        return state.getBlock() instanceof DoorBlock door && door.type().canOpenByHand()
                || state.getBlock() instanceof net.minecraft.world.level.block.FenceGateBlock;
    }

    /**
     * Someone living the day opening or shutting a door (or a gate) with their own hand, as anywhere else in the game.
     * Logged with the day's damage, so the next day finds every door as the city left it. True if it moved.
     */
    public static boolean useDoor(ServerPlayer player, BlockPos pos) {
        Run current = run;
        if (current == null || !current.members.containsKey(player.getUUID())) return false;
        ServerLevel city = player.serverLevel();
        BlockState state = city.getBlockState(pos);
        if (!openableByHand(state)) return false;
        float pitch = city.random.nextFloat() * 0.1F + 0.9F;
        boolean open;
        if (state.getBlock() instanceof DoorBlock door) {
            // Both halves, written as one: the log writes without neighbour updates, so neither half would follow the other.
            BlockPos lower = state.getValue(DoorBlock.HALF) == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER ? pos : pos.below();
            BlockState low = city.getBlockState(lower), up = city.getBlockState(lower.above());
            if (low.getBlock() != door || up.getBlock() != door) return false;
            open = !low.getValue(DoorBlock.OPEN);
            current.damage.set(city, lower, low.setValue(DoorBlock.OPEN, open));
            current.damage.set(city, lower.above(), up.setValue(DoorBlock.OPEN, open));
            city.playSound(null, pos, open ? door.type().doorOpen() : door.type().doorClose(), SoundSource.BLOCKS, 1, pitch);
        } else {
            var gate = net.minecraft.world.level.block.FenceGateBlock.OPEN;
            var facing = net.minecraft.world.level.block.FenceGateBlock.FACING;
            open = !state.getValue(gate);
            BlockState next = state.setValue(gate, open);
            // A gate swings away from whoever opens it, as in vanilla.
            if (open && state.getValue(facing) == player.getDirection().getOpposite()) next = next.setValue(facing, player.getDirection());
            current.damage.set(city, pos, next);
            city.playSound(null, pos, open ? SoundEvents.FENCE_GATE_OPEN : SoundEvents.FENCE_GATE_CLOSE, SoundSource.BLOCKS, 1, pitch);
        }
        city.gameEvent(player, open ? net.minecraft.world.level.gameevent.GameEvent.BLOCK_OPEN : net.minecraft.world.level.gameevent.GameEvent.BLOCK_CLOSE, pos);
        return true;
    }

    /** For tests: whether the day has changed this block (and will put it back). */
    public static boolean changedToday(BlockPos pos) { return run != null && run.damage.changed(pos); }

    /**
     * A right-click on a block in the city. Before the evening the Arms' street doors are shut: trying them says who
     * the lobby is still waiting for, and how to say you're ready. True if it was handled.
     */
    public static boolean useBlock(ServerPlayer player, BlockPos pos) {
        Member member = run == null ? null : run.members.get(player.getUUID());
        if (member == null || run.phase != Phase.APARTMENT) return false;
        boolean front = Apartments.frontDoors().stream().anyMatch(door -> pos.equals(door) || pos.equals(door.above()));
        if (!front) return false;
        long waiting = run.members.values().stream().filter(m -> !m.ready).count();
        if (!member.ready) player.sendSystemMessage(readyPrompt(run.members.size() == 1));
        else player.displayClientMessage(Component.translatable("prologue.heroesevolved.front_locked", waiting), true);
        return true;
    }

    private static void add(ServerPlayer player, Run current) {
        NOTICE.remove(player.getUUID());
        // The emptiest apartment, lowest first: one each for the first twelve, then they are shared.
        int unit = 0, fewest = Integer.MAX_VALUE;
        for (int u = 0; u < Apartments.UNITS; u++) {
            final int k = u;
            int living = (int) current.members.values().stream().filter(m -> m.unit == k).count();
            if (living < fewest) { fewest = living; unit = u; }
        }
        Member member = new Member(player.getUUID(), unit);
        current.members.put(player.getUUID(), member);
        current.lastJoin = current.age;
        ServerLevel city = city(player.getServer());
        player.closeContainer();
        player.stopRiding();
        player.ejectPassengers();
        Vec3 wake = Apartments.wake(member.unit, fewest);
        player.teleportTo(city, wake.x, wake.y, wake.z, Apartments.wakeYaw(member.unit), 0);
        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance = 0;
        player.setPortalCooldown();
        plate(city, member.unit, residents(player.getServer(), current, member.unit));
        // Eyes open on an ordinary room at the end of an ordinary day.
        ScreenTintPayload.send(player, 0xFF000000, 50, ScreenTintPayload.Style.FLASH);
        player.playNotifySound(SoundEvents.BELL_RESONATE, SoundSource.AMBIENT, 0.3F, 1.4F);
        cue(player, TimeIntroPayload.PROLOGUE_APARTMENT);
        if (current.phase == Phase.EVENING) {
            // Late: the others are already out, so the door is open and the evening has begun.
            member.ready = true;
            cue(player, TimeIntroPayload.PROLOGUE_EVENING);
        }
    }

    // ------------------------------------------------------------------
    // The day
    // ------------------------------------------------------------------

    public static void tick(MinecraftServer server) {
        ServerLevel city = city(server);
        if (city == null) return;
        FractureCity cityData = FractureCity.get(city);
        // Someone is waiting on a city that isn't built yet: build it faster.
        cityData.rush(!WAITING.isEmpty());
        if (cityData.ready()) LastDayData.get(city).build(city);
        holdWaiting(server, cityData);
        if (run == null) {
            silenced = Set.of();
            if (!WAITING.isEmpty() && cityData.ready() && !TimeIntroService.sceneRunning()
                    && !com.jayptucker.heroesevolved.time.wayback.WayBack.usingCity()) {
                start(server, city);
                if (podsNext && run != null) skipTo(server, "pods", 0);
                podsNext = false;
            }
            return;
        }
        Run current = run;
        if (current.show != null && (!current.rolling || current.shown)) return;
        current.age++;
        if (current.phase.ordinal() >= Phase.EVENING.ordinal()) current.clock++;
        // The light's own clock runs from the light on, whatever phase the day is in (a jump sets it with the phase's age).
        if (current.phase.ordinal() >= Phase.LIGHT.ordinal()) current.sinceLight++;
        // One new route map a tick, in every phase.
        current.guide.tick();
        current.members.values().removeIf(member -> {
            ServerPlayer player = server.getPlayerList().getPlayer(member.id);
            if (player == null) return true;
            if (current.show != null) { care(player); return false; }
            if (!TimeIntroService.isCity(player.level())) {
                // Left the city some other way (a command, a portal): their Last Day is over; they wake.
                handOff(player, member);
                return true;
            }
            care(player);
            return false;
        });
        if (current.members.isEmpty()) { end(server); return; }
        current.bubbles.removeIf(bubble -> {
            if (current.age < bubble.until && !bubble.display.isRemoved()) return false;
            bubble.display.discard();
            return true;
        });
        if (current.crowd != null && current.phase.ordinal() <= Phase.CINEMATIC.ordinal())
            current.crowd.tick(city, current.clock, aboveGround(server, current), TAG);
        if (current.phase.ordinal() >= Phase.LIGHT.ordinal() && current.phase.ordinal() <= Phase.CINEMATIC.ordinal())
            current.shelter.tick(city, current.guide, vaultGoal(), hallGoal(), current.vaultOpen && !current.sealed, listeners(server, current));
        switch (current.phase) {
            case APARTMENT -> apartment(server, city, current);
            case EVENING -> evening(server, city, current);
            case LIGHT -> light(server, city, current);
            case CINEMATIC -> cinematic(server, city, current);
            case PODS -> pods(server, city, current);
        }
        silenced = run == current && (current.phase == Phase.CINEMATIC || current.phase == Phase.PODS)
                ? Set.copyOf(current.members.keySet()) : Set.of();
        FilmChunks.update(city, run == current ? filmWatchers(server, current) : List.of(), city.getGameTime());
    }

    /**
     * Whoever waits in the stasis hall for the film, and everyone once it plays: what they're sent is centred toward
     * ground zero ({@link FilmChunks}), from the moment they're through the breach so the city round Ted is there by his
     * shot.
     */
    private static List<ServerPlayer> filmWatchers(MinecraftServer server, Run current) {
        if (current.phase != Phase.LIGHT && current.phase != Phase.CINEMATIC) return List.of();
        BoundingBox hall = PastBunker.bounds(LastDayData.origin());
        List<ServerPlayer> watching = new java.util.ArrayList<>();
        forEach(server, current, (player, member) -> {
            if (TimeIntroService.isCity(player.level()) && (current.phase == Phase.CINEMATIC || hall.isInside(player.blockPosition())))
                watching.add(player);
        });
        return watching;
    }

    /**
     * Everyone in the cutscene, from the film through the dark and the title until they wake in the bunker: they can't
     * talk, by voice (their microphone is cut before Simple Radio or anyone can hear it, {@code MindVoice}) or in chat
     * ({@code TimeIntroEvents}). Published once a tick, because the voice plugin asks from its own thread.
     */
    private static volatile Set<java.util.UUID> silenced = Set.of();

    /** Whether {@code player} is in the Last Day's cutscene and can't talk. Safe from any thread. */
    public static boolean silenced(java.util.UUID player) { return silenced.contains(player); }

    /** Keeps a member fed, unhurt and where they belong. */
    private static void care(ServerPlayer player) {
        player.getFoodData().setFoodLevel(20);
        player.getFoodData().setExhaustion(0);
        player.fallDistance = 0;
    }

    private static void start(MinecraftServer server, ServerLevel city) {
        open(city);
        for (UUID id : List.copyOf(WAITING)) {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            WAITING.remove(id);
            if (player != null) add(player, run);
        }
        if (run.members.isEmpty()) end(server);
    }

    /** A new run, with the city as the day finds it. */
    private static void open(ServerLevel city) {
        run = new Run();
        force(city, true);
        // A previous run's leftovers, even after a crash: its rubble and broken windows, its people.
        LastDayDamage.recover(city);
        List<Entity> stale = new ArrayList<>();
        for (Entity entity : city.getAllEntities()) if (isScene(entity)) stale.add(entity);
        stale.forEach(Entity::discard);
        LastDayData.get(city).reset(city);
        // Apartment doors open, so people can come down; the street doors shut until everyone is in the lobby.
        doors(city, Apartments.doors(), true);
        doors(city, Apartments.frontDoors(), false);
        for (int i = 0; i < Apartments.UNITS; i++) plate(city, i, "");
    }

    /** The console showing someone the Last Day's film: the city with nobody living its day, from the breach's last moment on. */
    public static com.jayptucker.heroesevolved.cutscene.Rehearsal rehearsal() {
        return new com.jayptucker.heroesevolved.cutscene.Rehearsal() {
            private Run mine;

            @Override public String refuses(ServerPlayer p) {
                ServerLevel city = city(p.getServer());
                if (city == null) return "this server has no Odessa";
                if (!FractureCity.get(city).ready()) return "Odessa is still being built";
                return run != null || !WAITING.isEmpty() || TimeIntroService.sceneRunning() || com.jayptucker.heroesevolved.time.wayback.WayBack.usingCity()
                        ? "Odessa is in use by another scene" : null;
            }

            @Override public void set(ServerPlayer p) {
                ServerLevel city = city(p.getServer());
                LastDayData.get(city).build(city);
                open(city);
                mine = run;
                mine.show = p;
                mine.members.put(p.getUUID(), new Member(p.getUUID(), 0));
                com.jayptucker.heroesevolved.cutscene.Cutscenes.place(p, city, at(LastDayData.origin(), BunkerLayout.Scene.GATHER), 0, 0);
            }

            @Override public void begin(ServerPlayer p) {
                if (run != mine) return;
                mine.rolling = true;
                skipTo(p.getServer(), "finale", 0);
            }

            @Override public boolean tick(ServerPlayer p, int t) { return run != mine || mine.shown; }

            @Override public void end(ServerPlayer p) {
                if (run == null || run != mine) return;
                mine.members.clear();
                PrologueService.end(p.getServer());
                wake(p);
            }
        };
    }

    /**
     * Everyone meets in the lobby and says they're ready (the chat button, or typing it). Coming down gives you the
     * button; going back up takes your word back. Nothing moves on a timer: once the ready ones have waited
     * {@code prologueReadySeconds} for the rest, they're offered the choice to go on without them.
     */
    private static void apartment(MinecraftServer server, ServerLevel city, Run current) {
        forEach(server, current, (player, member) -> {
            boolean lobby = Apartments.inLobby(player.position());
            if (lobby && !member.prompted && !member.ready) {
                member.prompted = true;
                player.sendSystemMessage(readyPrompt(current.members.size() == 1));
                player.playNotifySound(SoundEvents.NOTE_BLOCK_HAT.value(), SoundSource.PLAYERS, 0.4F, 1.4F);
            } else if (!lobby && member.ready && current.age % 10 == 0) {
                member.ready = member.prompted = false;
                player.displayClientMessage(Component.translatable("prologue.heroesevolved.unready"), true);
            } else if (!lobby && !member.ready) member.prompted = false;
            // The thread of light down the stairwell to the lobby, until they're there.
            if (current.age % 10 == 0) {
                current.guide.guide(city, player, lobby ? null : lobbyGoal());
                if (!lobby) hint(player, member, TimeIntroPayload.PROLOGUE_LOBBY);
            }
        });
        boolean everyone = current.members.values().stream().allMatch(m -> m.ready);
        if (everyone) { evening(server, city, current, true); return; }
        // Someone isn't coming down: after a while, the ready ones may go on without them.
        boolean anyReady = current.members.values().stream().anyMatch(m -> m.ready);
        if (!anyReady) { current.firstReady = -1; current.voteOffered = false; return; }
        if (current.firstReady < 0) current.firstReady = current.age;
        if (!current.voteOffered && current.age - Math.max(current.firstReady, current.lastJoin) >= current.ready) {
            current.voteOffered = true;
            long waiting = current.members.values().stream().filter(m -> !m.ready).count();
            forEach(server, current, (player, member) -> { if (member.ready) player.sendSystemMessage(votePrompt(waiting)); });
        }
    }

    // ------------------------------------------------------------------
    // Where the thread of light leads
    // ------------------------------------------------------------------

    /** The lobby of the Odessa Arms, from anywhere in the building. */
    private static LastDayGuide.Goal lobbyGoal() {
        return new LastDayGuide.Goal(BlockPos.containing(Apartments.lobby()), new BoundingBox(Apartments.X0 - 1, Apartments.Y,
                Apartments.Z0 - 1, Apartments.X0 + Apartments.SIZE, Apartments.Y + Apartments.STOREY * (Apartments.FLOORS + 1) + 2,
                Apartments.Z0 + Apartments.DEPTH));
    }

    /** Odessa's streets where the members roam, at street level (the Arms' lobby and Primatech's included). */
    private static final BoundingBox STREETS = new BoundingBox(ROAM_X0, CityGrid.STREET_Y, ROAM_Z0, ROAM_X1, CityGrid.STREET_Y + 3,
            Math.min(ROAM_Z1, CityGrid.MAX));

    private static LastDayGuide.Goal street(Vec3 at) { return new LastDayGuide.Goal(BlockPos.containing(at), STREETS); }

    /** The head of the stair in Primatech's lobby. */
    private static LastDayGuide.Goal stairHead() { return new LastDayGuide.Goal(new BlockPos(CityGrid.STAIR_X0 - 1, CityGrid.STREET_Y + 1, 110), STREETS); }

    /** Down the stair to the vault, from anywhere on it. */
    private static LastDayGuide.Goal vaultGoal() {
        BlockPos o = LastDayData.origin();
        return new LastDayGuide.Goal(BlockPos.containing(landing()), new BoundingBox(o.getX() - 4, o.getY(), o.getZ() - 8,
                o.getX() + 16, CityGrid.STREET_Y + 2, o.getZ() + 4));
    }

    /** Through the bunker to the stasis hall. */
    private static LastDayGuide.Goal hallGoal() {
        BlockPos o = LastDayData.origin();
        return new LastDayGuide.Goal(BlockPos.containing(at(o, BunkerLayout.Scene.GATHER)), PastBunker.bounds(o));
    }

    /** Whether someone is on the stair under Primatech's lobby, below the street. */
    private static boolean onStair(ServerPlayer player) {
        return player.getY() < CityGrid.STREET_Y - 0.5 && stairwell().isInside(player.blockPosition());
    }

    /**
     * Where a member's thread leads once the light is up: nowhere while they watch and while they're down; out of the
     * market's door to look; then to Guynorman under the slab, up the avenue to Theresa, back to him, to whoever else is
     * trapped or waiting to be lifted, and once Peter's breach is open, through it. Below, nowhere: they wait.
     */
    private static LastDayGuide.Goal lightGoal(Run current, ServerPlayer player, Member member) {
        int t = current.sinceLight;
        if (member.stowed || member.inside) return null;
        if (current.wave.downNow(player, t)) return null;
        // Before the wave: out of the market's door, to see what that was.
        if (!current.wave.reached(player)) return current.family != null && Market.inside(player.position()) && current.family.outThere()
                ? street(Market.front().add(-2.5, 0, 0)) : null;
        LastDayRescue rescue = current.rescue;
        LastDayFamily family = current.family;
        LastDayBreach breach = current.breach;
        boolean open = breach != null && breach.open(t);
        Vec3 mouth = breach != null && breach.rescue.on() ? breach.rescue.entry() : null;
        boolean carrying = rescue != null && rescue.carrying(player) || family != null && family.carrying(player);
        if (carrying) return open ? street(mouth) : family != null ? street(family.beside(family.pinned)) : null;
        if (family != null) {
            if (family.calling()) return street(family.beside(family.pinned));
            if (family.seeking()) return street(family.beside(family.mother));
            if (family.returning()) return street(family.beside(family.pinned));
            if (family.waiting() && family.guy != null) return street(family.beside(family.guy.position()));
        }
        if (rescue != null && fight(current) >= LastDayFight.pinnedAt(0)) {
            LastDayRescue.Victim trapped = rescue.nearestPinned(player.position());
            if (trapped == null) trapped = rescue.nearestFree(player.position());
            if (trapped != null) return street(trapped.spot);
        }
        return open ? street(mouth) : null;
    }

    /**
     * What the line tells a member to do once they're up after the wave: get to Guynorman, find Theresa, go back to him,
     * stay with him, lift him, dig out or lift whoever else is trapped, carry them through the breach. -1 for nothing new.
     */
    private static int lightHint(Run current, ServerPlayer player, Member member) {
        int t = current.sinceLight;
        LastDayFamily family = current.family;
        if (!current.wave.reached(player) && !member.inside && family != null && family.outThere() && Market.inside(player.position()))
            return TimeIntroPayload.PROLOGUE_OUTSIDE;
        if (member.inside || member.stowed || !current.wave.reached(player) || current.wave.downNow(player, t)) return -1;
        LastDayRescue rescue = current.rescue;
        boolean open = current.breach != null && current.breach.open(t);
        if (family != null && family.carrying(player)) return TimeIntroPayload.PROLOGUE_BREACH_CARRY;
        if (rescue != null && rescue.carrying(player)) return TimeIntroPayload.PROLOGUE_CARRYING;
        if (family != null) {
            if (family.calling()) return TimeIntroPayload.PROLOGUE_GUYNORMAN;
            if (family.seeking()) return TimeIntroPayload.PROLOGUE_FAMILY;
            if (family.returning())
                return family.told && player.position().distanceToSqr(family.pinned) < 8 * 8 ? TimeIntroPayload.PROLOGUE_STAY : TimeIntroPayload.PROLOGUE_BACK;
            if (family.waiting()) return TimeIntroPayload.PROLOGUE_LIFT_GUY;
        }
        if (rescue != null && rescue.nearestPinned(player.position()) != null) return TimeIntroPayload.PROLOGUE_DIG;
        if (rescue != null && rescue.nearestFree(player.position()) != null) return TimeIntroPayload.PROLOGUE_LIFT;
        return open ? TimeIntroPayload.PROLOGUE_BREACH : -1;
    }

    /** Sends a member a new instruction line, if it changed. */
    private static void hint(ServerPlayer player, Member member, int stage) {
        if (stage < 0 || stage == member.hint) return;
        member.hint = stage;
        cue(player, stage);
    }

    /** The doors open on an ordinary evening. */
    private static void evening(MinecraftServer server, ServerLevel city, Run current, boolean begin) {
        current.phase = Phase.EVENING;
        current.age = 0;
        current.clock = 0;
        doors(city, Apartments.doors(), true);
        doors(city, Apartments.frontDoors(), true);
        // The doors opened: the way out of the Arms is new.
        current.guide.forget();
        // Odessa's evening: the avenue's people, and more on every street round it out to the edge of where the day goes.
        current.crowd = VisionCrowd.spawnCity(city, TAG, TimeIntroService.CROWD_SIZE, EXTRA_CROWD, new VisionCrowd.Timing(current.evening,
                current.evening + PrologueTimeline.SIRENS, Integer.MAX_VALUE, (int) ENTRANCE.z - 4, ROAM_Z0), 1, 6, 4, 7);
        // An ordinary evening goes at an ordinary pace: fewer conversations, with pauses between lines.
        if (current.crowd != null) current.crowd.calm();
        // When the sirens go, Odessa's people run for Primatech too: in through its doors and down the stair.
        // At the head of the stair they're handed on (LastDayShelter), and go on down into the safe house.
        if (current.crowd != null) current.crowd.shelter(ENTRANCE, new Vec3(CityGrid.STAIR_X0 + .5, CityGrid.STREET_Y, CityGrid.STAIR_Z0 + 1.5),
                current.shelter::take);
        // The Company's men on Primatech's door: "Guards on every door at Primatech." "For a paper company?"
        for (double dx : new double[] {-2.5, 2.5}) agent(city, ENTRANCE.add(dx, 0, 0), 180);
        // A neighbour from the Arms, out front of the City Market, looking over the produce.
        if (current.family == null) current.family = LastDayFamily.start(city, current.damage, TAG);
        // (Someone only being shown the film gets no evening: no track, and nothing to do. The light's cue is enough.)
        if (current.show == null) forEach(server, current, (player, member) -> {
            cue(player, TimeIntroPayload.PROLOGUE_EVENING);
            player.playNotifySound(SoundEvents.WOODEN_DOOR_OPEN, SoundSource.BLOCKS, 0.6F, 1);
        });
    }

    private static void evening(MinecraftServer server, ServerLevel city, Run current) {
        // The errand: groceries from the City Market. The thread of light shows everyone the way up the avenue, in at the
        // door and down to the checkout counter. Guynorman says hello on the way in, and is telling them about the
        // fireworks Theresa was promised when the light comes.
        if (current.age % 10 == 0) {
            Vec3 checkout = Market.checkout();
            LastDayFamily family = current.family;
            // Until he's talked with them, the thread ends in front of him; standing there is at the counter, too.
            Vec3 goal = family != null && !family.talked ? family.stage() : checkout;
            forEach(server, current, (player, member) -> {
                boolean there = Market.arrived(player.position()) || family != null && player.position().distanceToSqr(family.stage()) < 2.5 * 2.5;
                if (!member.shopped && there) {
                    member.shopped = true;
                    player.playNotifySound(SoundEvents.BUNDLE_INSERT, SoundSource.PLAYERS, 0.8F, 1);
                }
                // Inside the market: look round for what they came for.
                if (Market.inside(player.position())) hint(player, member, TimeIntroPayload.PROLOGUE_MARKET);
                current.guide.guide(city, player, !member.shopped || family != null && !family.talked ? street(goal) : null);
            });
        }
        if (current.family != null) {
            current.family.evening(city, current.clock, listeners(server, current), p -> {
                Member m = current.members.get(p.getUUID());
                return m != null && m.shopped;
            });
            if (current.lightAt < 0 && current.family.firesAt >= 0) current.lightAt = current.family.firesAt + current.family.cutOff;
        }
        if (current.clock >= current.evening || current.lightAt >= 0 && current.clock >= current.lightAt) light(server, city, current, true);
    }

    /**
     * Far up the avenue, a man begins to glow. The vault below stays shut until the sirens: first the fight, the rubble
     * and the wave ({@link LastDayFight}, {@link PrologueTimeline}).
     */
    private static void light(MinecraftServer server, ServerLevel city, Run current, boolean begin) {
        current.phase = Phase.LIGHT;
        current.age = 0;
        current.sinceLight = 0;
        current.lightClock = current.clock;
        BlockPos origin = LastDayData.origin();
        // The Company's list: one of a group is drawn for the Helix Ward (never someone living the day alone).
        current.ward = current.show != null ? null : HelixWard.draw(BunkerData.get(server), List.copyOf(current.members.keySet()), city.random);
        // The facades the fight will tear at, read before anything breaks; and the people on the sidewalks under them.
        current.facades = LastDayFight.find(city);
        current.snatch = new LastDaySnatch(city.random);
        current.breach = new LastDayBreach();
        current.rescue = LastDayRescue.start(city, current.facades, current.members.size(), current.damage, TAG,
                current.family == null ? null : current.family.pinned);
        // Theresa, up the avenue, staring at it like everyone else.
        if (current.family != null) current.family.light(city, TAG);
        // Odessa's people stare from now, and run when the sirens go.
        if (current.crowd != null) current.crowd.timing(new VisionCrowd.Timing(current.clock, current.clock + PrologueTimeline.SIRENS,
                Integer.MAX_VALUE, (int) ENTRANCE.z - 4, ROAM_Z0));
        // Down below: guards at the head of the stair, by the vault and along the way to the stasis hall, and the Bennets
        // by Pod 14.
        agent(city, new Vec3(CityGrid.STAIR_X0 - .5, CityGrid.STREET_Y + 1, CityGrid.STAIR_Z1 + 2.5), 160);
        for (int i = 0; i < BunkerLayout.Scene.GUARDS.size(); i++)
            agent(city, at(origin, BunkerLayout.Scene.GUARDS.get(i)), BunkerLayout.Scene.GUARD_YAW[i]);
        current.noah = StoryActorEntity.spawn(city, Role.NOAH, at(origin, BunkerLayout.Scene.NOAH), 0, TAG);
        current.claire = StoryActorEntity.spawn(city, Role.CLAIRE, at(origin, BunkerLayout.Scene.CLAIRE), 180, TAG);
        if (current.noah != null && current.claire != null) current.noah.face(current.claire.position());
        forEach(server, current, (player, member) -> lightCue(player, current));
    }

    /** The light's cue: the run's length, how far into it we are, and the fight's facades, so every client draws the same. */
    private static void lightCue(ServerPlayer player, Run current) {
        List<Integer> data = new ArrayList<>(List.of(current.run, Math.max(0, current.sinceLight)));
        data.addAll(current.facades.encode());
        data.addAll((current.snatch == null ? LastDayFight.Snatch.NONE : current.snatch.snatch).encode());
        data.addAll((current.breach == null ? LastDayFinale.Rescue.NONE : current.breach.rescue).encode());
        data.addAll((current.breach == null ? LastDayFinale.Finale.NONE : current.breach.finale).encode());
        // Last, so it can run on: who took Peter, in a world where the way back did (Finale.decodeTaken).
        if (current.breach != null) data.addAll(current.breach.finale.encodeTakers());
        PacketDistributor.sendToPlayer(player, new TimeIntroPayload(TimeIntroPayload.PROLOGUE_LIGHT, data));
    }

    private static void light(MinecraftServer server, ServerLevel city, Run current) {
        // Someone steps out of the market to see what that was: the day jumps on so the wave comes as they look.
        if (!current.looked && current.age >= PrologueTimeline.OUT_FROM && current.age < PrologueTimeline.lookedAt()) {
            boolean out = false;
            for (Member m : current.members.values()) {
                ServerPlayer p = server.getPlayerList().getPlayer(m.id);
                if (p != null && !m.inside && p.getY() > CityGrid.STREET_Y - 3 && !Market.inside(p.position())) out = true;
            }
            if (out) jump(server, current, PrologueTimeline.lookedAt());
        }
        if (current.age >= PrologueTimeline.lookedAt()) current.looked = true;
        int t = current.age;
        // Reading what someone says face to face shouldn't cost them the people they could have saved.
        if (t > PrologueTimeline.WAVE && t < current.run + current.grace && current.grace < 20 * 90 && talking(server, current)) current.grace++;
        // The fight begins: the Company's men draw.
        if (fight(current) >= LastDayFight.ACTION && !current.drawn) {
            current.drawn = true;
            current.agents.forEach(CompanyAgentEntity::draw);
        }
        if (t >= PrologueTimeline.SIRENS && !current.sirens) {
            current.sirens = true;
            forEach(server, current, (player, member) -> cue(player, TimeIntroPayload.PROLOGUE_SIRENS));
        }
        // The vault opens with the sirens, and the stair counts as shelter from then.
        if (t >= PrologueTimeline.SHELTER && !current.vaultOpen) {
            current.vaultOpen = true;
            vault(city, true);
            vaultSound(city, true);
            current.guide.forget();
        }
        rescue(server, city, current);
        family(server, city, current);
        // Sylar breaks off to take someone on their way back to Guynorman, and Peter takes him off them.
        if (current.snatch != null && current.snatch.tick(city, t, snatchable(server, current), current.facades)) snatchCue(server, current);
        // Ted's wave: the windows, and everyone thrown flat.
        List<ServerPlayer> everyone = new ArrayList<>();
        forEach(server, current, (player, member) -> { if (!member.stowed) everyone.add(player); });
        current.wave.tick(city, t, everyone, p -> {
            Member m = current.members.get(p.getUUID());
            return m != null && m.inside || p.getY() < CityGrid.STREET_Y - 4;
        }, current.damage, current.crowd, current.clock);
        // And after it, the city coming apart round everyone still on the street.
        List<ServerPlayer> street = new ArrayList<>();
        forEach(server, current, (player, member) -> {
            if (!member.inside && !member.stowed && player.getY() > CityGrid.STREET_Y - 4) street.add(player);
        });
        current.crumble.tick(city, t, street, current.damage, pos -> spared(current, pos), TAG);
        // The street changed under the thread's maps: drawn again now and then, not every tick.
        if (current.crumble.changed && t % 40 == 0) {
            current.crumble.changed = false;
            current.guide.forget();
        }
        // The surges: a flash and a tremor for everyone still in the open, a shudder through the rock for the rest.
        for (int i = 0; i < PrologueTimeline.surges(); i++) {
            if (t != PrologueTimeline.surgeTick(i, current.run)) continue;
            float power = PrologueTimeline.surgePower(i);
            forEach(server, current, (player, member) -> {
                if (!member.inside) {
                    int alpha = (int) (60 + 150 * power);
                    ScreenTintPayload.send(player, alpha << 24 | 0xFFF2DA, 16 + (int) (20 * power), ScreenTintPayload.Style.FLASH);
                    PacketDistributor.sendToPlayer(player, new CameraShakePayload(0.06F + 0.25F * power, 24));
                } else PacketDistributor.sendToPlayer(player, new CameraShakePayload(0.03F + 0.06F * power, 20));
            });
        }
        if (t >= PrologueTimeline.SHELTER) sheltered(server, city, current);
        breach(server, city, current, t);
        // The thread of light, and the line saying what to do: to whoever is trapped, then to the stair.
        if (t % 10 == 0) forEach(server, current, (player, member) -> {
            current.guide.guide(city, player, lightGoal(current, player, member));
            hint(player, member, lightHint(current, player, member));
        });
    }

    /**
     * At the latest, Peter comes this long before time is up, so the breach stands open for about eleven seconds before the
     * last of them are pulled through (and longer if anyone was reading, which holds time up).
     */
    static final int RESCUE_LEAD = LastDayFinale.Rescue.OPEN + 224;

    /**
     * Peter and his breach, every tick of the light: he comes once the fight is over and Theresa has been found (and
     * someone is back with Guynorman), or once everyone has gone below without him, or when time is nearly up; the stone
     * comes off Guynorman; the breach opens; whoever crosses it is in the hall. Once the last of them is through (or time
     * is up, and the breach pulls in whoever is left), the cinematic.
     */
    private static void breach(MinecraftServer server, ServerLevel city, Run current, int t) {
        LastDayBreach breach = current.breach;
        if (breach == null) return;
        LastDayFamily family = current.family;
        int deadline = current.run + current.grace;
        boolean allInside = current.members.values().stream().allMatch(m -> m.inside || m.stowed);
        if (!breach.rescue.on() && fight(current) >= LastDayFight.LAND + 20 && !snatching(current)) {
            // Someone is back with Guynorman and he has heard about Theresa (the talk is over, so Peter never cuts it off).
            boolean waiting = false;
            if (family != null && family.mourned) for (Member m : current.members.values()) {
                ServerPlayer p = server.getPlayerList().getPlayer(m.id);
                if (p != null && !m.inside && p.position().distanceToSqr(family.pinned) < 9 * 9) waiting = true;
            }
            if (waiting || allInside || t >= deadline - RESCUE_LEAD) {
                breach.begin(t, family != null ? family.pinned : Market.front(), LastDayData.origin(), family != null ? family.slabs() : List.of());
                forEach(server, current, (player, member) -> cue(player, TimeIntroPayload.PROLOGUE_RESCUE, breach.rescue.encode()));
            }
        }
        List<ServerPlayer> outside = new ArrayList<>();
        forEach(server, current, (player, member) -> { if (!member.inside && !member.stowed) outside.add(player); });
        breach.tick(city, t, family, outside, player -> through(current, player));
        if (breach.moved) {
            // Everyone read on early: the rescue's clock was moved on, and every client draws Peter on the new one.
            breach.moved = false;
            forEach(server, current, (player, member) -> cue(player, TimeIntroPayload.PROLOGUE_RESCUE, breach.rescue.encode()));
        }
        breach.views(city, t, listeners(server, current));
        if (!breach.open(t)) return;
        // Time's up: the breach takes whoever is still out there.
        if (t >= deadline) for (ServerPlayer p : outside) if (!current.members.get(p.getUUID()).inside) { breach.arrive(city, p); through(current, p); }
        if (current.members.values().stream().allMatch(m -> m.inside || m.stowed)) finale(server, city, current, t);
    }

    /** {@code player} is through the breach (or down the stair): in the hall, and safe. */
    private static void through(Run current, ServerPlayer player) {
        Member member = current.members.get(player.getUUID());
        if (member == null || member.inside) return;
        member.inside = true;
        cue(player, TimeIntroPayload.PROLOGUE_UNDERGROUND, current.show == null ? List.of() : List.of(1));
        award(player, "safe_house");
    }

    /** Whether Sylar's snatch is playing (Peter's busy). */
    private static boolean snatching(Run current) {
        return current.snatch != null && current.snatch.snatch.playing(current.sinceLight);
    }

    /**
     * The last of them is through: whoever Guynorman's still out there for is sent through by Peter, whoever they
     * carried is laid down in the hall, and the cinematic begins for everyone.
     */
    private static void finale(MinecraftServer server, ServerLevel city, Run current, int t) {
        BlockPos origin = LastDayData.origin();
        if (current.family != null) current.family.pull(rescuedSpot(city, BunkerLayout.Scene.RESCUED.size() - 1));
        if (current.rescue != null) {
            current.rescue.deadline(listeners(server, current), p -> { Member m = current.members.get(p.getUUID()); return m != null && m.inside; });
            current.rescue.layAll(k -> rescuedSpot(city, k));
        }
        current.guide.clear(listeners(server, current));
        if (current.show == null && !com.jayptucker.heroesevolved.cutscene.Cutscenes.on(com.jayptucker.heroesevolved.cutscene.Cutscene.LAST_DAY)) {
            // Its film is off: the dark takes them where they stand, and the pods and the title come next.
            current.breach.close();
            next(current, Phase.PODS);
            return;
        }
        current.breach.finale(city, t, listeners(server, current));
        List<Integer> film = new ArrayList<>(current.breach.finale.encode());
        film.addAll(current.breach.finale.encodeTakers());
        forEach(server, current, (player, member) -> cue(player, TimeIntroPayload.PROLOGUE_FINALE, film));
        next(current, Phase.CINEMATIC);
    }

    /**
     * The cinematic: everyone held still for it, thrown at the end; then the pods. The shockwave through the breach shakes
     * the hall as it comes: the lights die and stutter back, and stone comes down from the ceiling.
     */
    private static void cinematic(MinecraftServer server, ServerLevel city, Run current) {
        if (current.breach == null) { next(current, Phase.PODS); return; }
        int k = current.sinceLight - current.breach.finale.start() - LastDayFinale.Finale.SHOCK;
        if (current.breach.finale.on() && k >= 0 && k <= 100) quake(city, current, LastDayData.origin(), k);
        current.breach.views(city, current.sinceLight, listeners(server, current));
        if (!current.breach.cinematic(city, current.sinceLight, listeners(server, current))) return;
        if (current.show != null) current.shown = true; else next(current, Phase.PODS);
    }

    /** The people under the rubble: what the fight does to them, and what the players do for them. */
    private static void rescue(MinecraftServer server, ServerLevel city, Run current) {
        if (current.rescue == null || current.sinceLight < 0) return;
        BlockPos origin = LastDayData.origin();
        current.rescue.inHall = p -> inHall(p, origin);
        // The fight never digs or drops anything where Guynorman or Theresa lie.
        LastDayFamily family = current.family;
        if (family != null) current.rescue.keep = pos -> near(pos, family.pinned, 2.5) || near(pos, family.mother, 2.5);
        int before = current.rescue.rubble.size();
        current.rescue.tick(city, current.sinceLight, fight(current), p -> {
            Member m = current.members.get(p.getUUID());
            return m != null && m.inside;
        }, k -> rescuedSpot(city, k), listeners(server, current));
        // Every blow close by bursts the glass the wave left round it.
        for (Vec3 at : current.rescue.shocks) current.wave.shock(city, at, 9, current.damage, listeners(server, current));
        boolean struck = !current.rescue.shocks.isEmpty();
        current.rescue.shocks.clear();
        // New stone in the street (or a hole in it): the thread's maps go round it.
        if (current.rescue.rubble.size() != before || struck) current.guide.forget();
    }

    private static boolean near(BlockPos pos, Vec3 at, double r) {
        return Math.abs(pos.getX() + .5 - at.x) < r && Math.abs(pos.getZ() + .5 - at.z) < r + 1.5;
    }

    /**
     * Moves the light's clock on to {@code to}, as a preview's jump does: the crowd stares and runs on the new clock, and
     * every client's drawing is re-sent its start.
     */
    private static void jump(MinecraftServer server, Run current, int to) {
        if (to <= current.age) return;
        current.looked = true;
        current.age = to;
        current.sinceLight = to;
        current.lightClock = current.clock - to;
        if (current.crowd != null) current.crowd.timing(new VisionCrowd.Timing(current.lightClock, current.lightClock + PrologueTimeline.SIRENS,
                Integer.MAX_VALUE, (int) ENTRANCE.z - 4, ROAM_Z0));
        forEach(server, current, (player, member) -> lightCue(player, current));
    }

    /** Guynorman and Theresa, every tick of the light. */
    private static void family(MinecraftServer server, ServerLevel city, Run current) {
        if (current.family == null || current.sinceLight < 0) return;
        current.family.tick(city, current.sinceLight, listeners(server, current), p -> current.wave.downNow(p, current.sinceLight),
                p -> { Member m = current.members.get(p.getUUID()); return m != null && m.inside; },
                () -> rescuedSpot(city, BunkerLayout.Scene.RESCUED.size() - 1));
    }

    /** Cells the crumbling city leaves alone: round the people under the rubble, and their stone. */
    private static boolean spared(Run current, BlockPos pos) {
        LastDayFamily family = current.family;
        if (family != null && pos.getY() < CityGrid.STREET_Y + 4
                && (family.heavy(pos) || near(pos, family.pinned, 3.5) || near(pos, family.mother, 3.5))) return true;
        if (current.rescue == null) return false;
        if (current.rescue.rubble.contains(pos)) return true;
        for (LastDayRescue.Victim v : current.rescue.victims)
            if (Math.abs(pos.getX() + .5 - v.spot.x) < 3.5 && Math.abs(pos.getZ() + .5 - v.spot.z) < 4.5 && pos.getY() < CityGrid.STREET_Y + 4) return true;
        return false;
    }

    /** Where the {@code k}th person carried down is laid in the stasis hall. */
    private static Vec3 rescuedSpot(ServerLevel city, int k) {
        List<Vec3> spots = BunkerLayout.Scene.RESCUED;
        Vec3 spot = at(LastDayData.origin(), spots.get(Math.floorMod(k, spots.size())));
        return LastDayRescue.standable(city, spot);
    }

    private static List<ServerPlayer> listeners(MinecraftServer server, Run current) {
        List<ServerPlayer> out = new ArrayList<>();
        forEach(server, current, (player, member) -> out.add(player));
        return out;
    }

    /** On to the next phase, whose first tick (age 0) plays on the next server tick. */
    private static void next(Run current, Phase phase) {
        current.phase = phase;
        current.age = -1;
    }

    /** Anyone who has come down the stair past the turn is safe, and knows it. */
    private static void sheltered(MinecraftServer server, ServerLevel city, Run current) {
        BoundingBox box = PastBunker.bounds(LastDayData.origin()), stair = stairwell();
        forEach(server, current, (player, member) -> {
            if (member.inside) return;
            BlockPos at = player.blockPosition();
            if (player.getY() > CityGrid.STREET_Y - 5 || !box.isInside(at) && !stair.isInside(at)) return;
            member.inside = true;
            cue(player, TimeIntroPayload.PROLOGUE_UNDERGROUND);
            award(player, "safe_house");
        });
        // Down is the only way: nobody climbs back up into the light.
        forEach(server, current, (player, member) -> {
            if (member.inside && !member.stowed && player.level() == city && player.getY() > CityGrid.STREET_Y - 3) move(player, landing());
        });
    }

    /** Claire in Pod 14, its lid shut and its sign set. */
    private static void sealClaire(ServerLevel city, StoryActorEntity claire, BlockPos origin) {
        BlockPos podBase = origin.offset(BunkerLayout.STASIS.podOffset(CLAIRE));
        // On the pod's floor, her feet in its base plate, and held there: stood on the plate, her head met the lid.
        Vec3 inPod = Vec3.atBottomCenterOf(podBase);
        BlockState state = city.getBlockState(podBase);
        float yaw = state.hasProperty(CryoChamberBlock.FACING) ? CryoChamberBlock.yaw(state.getValue(CryoChamberBlock.FACING)) : 270;
        claire.place(inPod, yaw);
        claire.setNoGravity(true);
        claire.setDeltaMovement(Vec3.ZERO);
        claire.pose(StoryActorEntity.Pose.SEALED);
        if (state.getBlock() instanceof CryoChamberBlock) CryoChamberBlock.setOpen(city, podBase, false);
        city.playSound(null, podBase, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 1, 0.6F);
        city.playSound(null, podBase, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.7F, 1.6F);
        city.playSound(null, podBase, SoundEvents.PLAYER_HURT_FREEZE, SoundSource.BLOCKS, 0.8F, 0.8F);
        city.sendParticles(net.minecraft.core.particles.ParticleTypes.SNOWFLAKE, inPod.x, inPod.y + 1, inPod.z, 30, .3, .6, .3, .02);
        signPod(city, CLAIRE, "SUBJECT 14", "C. BENNET", "STASIS", "SEALED");
    }

    /**
     * Sealed in their own pod: the number they will wake under, 103 years from now. The one drawn for the Helix Ward is
     * carried to its private pod instead and given the dose there; the ward is theirs for good.
     */
    private static void seal(ServerLevel city, ServerPlayer player, Member member, boolean blink) {
        BlockPos origin = LastDayData.origin();
        BunkerData data = BunkerData.get(player.getServer());
        if (run != null && player.getUUID().equals(run.ward) && data.labOpen()) {
            data.claimLab(player.getUUID());
            HelixWard.dose(player);
        }
        member.pod = data.pod(player.getUUID(), BunkerBuilder.PODS, CLAIRE);
        BlockPos base = origin.offset(BunkerLayout.STASIS.podOffset(member.pod));
        if (!city.getBlockState(base).is(ModBlocks.CRYOCHAMBER.get())) BunkerBuilder.placePod(city, origin, BunkerLayout.STASIS, member.pod, true);
        // Not moved into it now: they lie where the blast left them, out cold in the dark, and first see the pod when they
        // wake in it after the title (the user's order: knocked out, black, "103 years later...", the pod).
        LastDayBreach.down(player);
        signPod(city, member.pod, String.format("SUBJECT %02d", member.pod + 1), player.getGameProfile().getName(), "STASIS", "SEALED");
        member.stowed = true;
        com.jayptucker.heroesevolved.data.LifelongFlags.set(player, SLEPT);
        player.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
        // Knocked out (not a blink): dark until they wake in the pod, after the title.
        ScreenTintPayload.send(player, 0xFF000000, blink ? 30 : PODS_WAKE + 20, blink ? ScreenTintPayload.Style.FLASH : ScreenTintPayload.Style.HOLD);
    }

    /**
     * The pods' beats, in ticks from the blink: the dark while the film's song dies away (story_peter, which began with
     * the film's first frame, swells as they hit the wall and is gone by about 65.5 seconds: the film's 56 and these
     * 9.5), the title "103 years later..." and its music, then the waking. The
     * waking waits for the music (story_years, nine and a half seconds) to finish: it takes them to the bunker under spawn,
     * another dimension, and the client stops every sound on the way.
     */
    public static final int PODS_YEARS = 190, PODS_WAKE = PODS_YEARS + 190;

    /** Sealed in, as the city dies above them. */
    private static void pods(MinecraftServer server, ServerLevel city, Run current) {
        int t = current.age;
        BlockPos origin = LastDayData.origin();
        if (t == 0) {
            // Claire, while they were out: sealed in Pod 14 (nobody sees it).
            if (current.claire != null) sealClaire(city, current.claire, origin);
            if (current.noah != null) { current.noah.discard(); current.noah = null; }
            current.agents.forEach(Entity::discard);
            current.agents.clear();
            // Those the players carried down stay below (into the pods, after the players have theirs).
            List<com.jayptucker.heroesevolved.story.actor.CivilianEntity> saved = current.rescue != null ? current.rescue.takeSaved() : List.of();
            if (current.rescue != null) current.rescue.discard();
            current.guide.clear(listeners(server, current));
            // The one drawn for the Helix Ward has left: it goes to one of those still here, if there's still a group.
            if (current.ward != null && !current.members.containsKey(current.ward))
                current.ward = HelixWard.draw(BunkerData.get(server), List.copyOf(current.members.keySet()), city.random);
            // Knocked out, they're sealed in their pods without ever seeing or hearing it: the dark holds through the
            // title, and they first open their eyes in the pod 103 years later.
            forEach(server, current, (player, member) -> {
                if (!member.stowed) seal(city, player, member, false);
                cue(player, member.pod == BunkerLayout.LAB_POD ? TimeIntroPayload.PROLOGUE_WARD : TimeIntroPayload.PROLOGUE_POD);
            });
            // Guynorman, if he was brought below: in a pod beside one of them. A hundred and three years on, that pod
            // stands open: he woke first.
            int guyPod = -1;
            if (current.family != null) {
                // Beside whoever carried him in (carrier is cleared once he's laid down: broughtBy keeps it), else anyone's.
                int near = -1;
                for (Member m : current.members.values()) if (m.pod >= 0 && (near < 0 || m.id.equals(current.family.broughtBy))) near = m.pod;
                guyPod = current.family.seal(city, BunkerData.get(server), near);
                BunkerData.get(server).guynorman(guyPod);
            }
            // And Odessa's people in the pods nobody else was given (LastDayShelter): a hundred and three years later,
            // those pods still hold them (PodSleepers).
            current.shelter.seal(city, BunkerData.get(server), saved, guyPod);
        }
        // Out cold where they fell, until they wake.
        if (t < PODS_WAKE) forEach(server, current, (player, member) -> { if (!CryoChamberService.isInside(player)) LastDayBreach.down(player); });
        if (t == PODS_YEARS) {
            forEach(server, current, (player, member) -> {
                cue(player, TimeIntroPayload.PROLOGUE_YEARS);
                // Over the swell and the chime as the counter turns, gone as the chord dies away.
                player.connection.send(new ClientboundSetTitlesAnimationPacket(20, 130, 30));
                player.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("prologue.heroesevolved.years_later")
                        .withStyle(ChatFormatting.WHITE)));
            });
        }
        if (t >= PODS_WAKE) {
            forEach(server, current, (player, member) -> handOff(player, member));
            current.members.clear();
            end(server);
        }
    }

    /**
     * The blow reaches the stasis hall ({@code k} ticks after it): every light dies at once, then flickers back, some for
     * good and some not; stone breaks from the ceiling and comes down the aisle, and dust hangs in the air. The next run's
     * rebuild puts the hall back as it was.
     */
    private static void quake(ServerLevel city, Run current, BlockPos origin, int k) {
        if (k == 0) {
            current.lamps.clear();
            var hall = BunkerLayout.Scene.HALL;
            for (BlockPos pos : BlockPos.betweenClosed(origin.offset(hall.minX(), hall.minY(), hall.minZ()), origin.offset(hall.maxX(), hall.maxY(), hall.maxZ()))) {
                BlockState state = city.getBlockState(pos);
                // Every light the bunker's power feeds (froglights, bulbs, lanterns, rods), and its beacons.
                if (com.jayptucker.heroesevolved.story.bunker.BunkerPower.off(state) != null
                        || state.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT)
                        && state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT))
                    current.lamps.put(pos.immutable(), state);
            }
        }
        // The lights: all out for a moment, then a stutter, then most come back; the broken ones stay dark.
        if (k <= 90 && k % 2 == 0) {
            for (var lamp : current.lamps.entrySet()) {
                boolean broken = Math.floorMod(lamp.getKey().hashCode(), 3) == 0;
                boolean on = k >= 6 && (k >= 70 ? !broken : city.random.nextFloat() < 0.25F + 0.6F * k / 70F);
                light(city, lamp.getKey(), lamp.getValue(), on);
            }
            if (k == 0) city.playSound(null, origin.offset(0, 4, 50), SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 1.2F, 0.6F);
            if (k % 8 == 4) city.playSound(null, origin.offset(0, 6, 38 + city.random.nextInt(28)), SoundEvents.REDSTONE_TORCH_BURNOUT, SoundSource.BLOCKS, 0.6F, 0.8F + city.random.nextFloat() * 0.5F);
        }
        // Rubble: a burst at the blow, then a trickle, down the aisle between the rows of pods.
        int pieces = k == 0 ? 9 : k <= 60 && k % 6 == 0 ? 1 + city.random.nextInt(2) : 0;
        BlockState[] stone = {net.minecraft.world.level.block.Blocks.COBBLED_DEEPSLATE.defaultBlockState(),
                net.minecraft.world.level.block.Blocks.GRAVEL.defaultBlockState(),
                net.minecraft.world.level.block.Blocks.DEEPSLATE_TILES.defaultBlockState()};
        for (int i = 0; i < pieces; i++) {
            int x = origin.getX() + BunkerLayout.Scene.RUBBLE_X0 + city.random.nextInt(BunkerLayout.Scene.RUBBLE_X1 - BunkerLayout.Scene.RUBBLE_X0 + 1);
            int z = origin.getZ() + BunkerLayout.Scene.RUBBLE_Z0 + city.random.nextInt(BunkerLayout.Scene.RUBBLE_Z1 - BunkerLayout.Scene.RUBBLE_Z0 + 1);
            BlockPos at = null;
            for (int y = origin.getY() + 2; y <= origin.getY() + 11; y++) {
                BlockPos pos = new BlockPos(x, y, z);
                if (!city.getBlockState(pos).isAir()) break;
                at = pos;
            }
            if (at == null || at.getY() < origin.getY() + 3) continue;
            BlockState piece = stone[city.random.nextInt(stone.length)];
            var falling = net.minecraft.world.entity.item.FallingBlockEntity.fall(city, at, piece);
            falling.disableDrop();
            falling.addTag(TAG);
            city.sendParticles(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK, piece),
                    at.getX() + .5, at.getY() + .9, at.getZ() + .5, 14, .4, .1, .4, .05);
            city.playSound(null, at, SoundEvents.DEEPSLATE_BREAK, SoundSource.BLOCKS, 1, 0.7F + city.random.nextFloat() * 0.3F);
        }
        if (k % 4 == 0 && k <= 100)
            for (int i = 0; i < 4; i++) {
                Vec3 at = at(origin, -5 + city.random.nextInt(11), 9, BunkerLayout.Scene.RUBBLE_Z0 + city.random.nextInt(30));
                city.sendParticles(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.FALLING_DUST,
                        net.minecraft.world.level.block.Blocks.DEEPSLATE.defaultBlockState()), at.x, at.y, at.z, 10, 1.2, .2, 1.2, 0);
            }
    }

    /** Puts a hall light on or off: as the bunker's own power-out leaves it (BunkerPower.off), or by its lit state. */
    private static void light(ServerLevel city, BlockPos pos, BlockState original, boolean on) {
        BlockState dark = com.jayptucker.heroesevolved.story.bunker.BunkerPower.off(original);
        if (dark == null && original.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT))
            dark = original.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT, false);
        BlockState state = on ? original : dark == null ? original : dark;
        if (city.getBlockState(pos) != state) city.setBlock(pos, state, net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
    }

    /** Out of the Last Day and into the bunker under spawn, 103 years later. */
    private static void handOff(ServerPlayer player, Member member) {
        wake(player);
        com.jayptucker.heroesevolved.data.LifelongFlags.set(player, SLEPT);
        BunkerService.handOff(player);
    }

    /** Nothing of the day is left on them. */
    private static void wake(ServerPlayer player) {
        player.setTicksFrozen(0);
        if (player.getForcedPose() == net.minecraft.world.entity.Pose.SLEEPING) player.setForcedPose(null);
        player.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
        if (CryoChamberService.isInside(player)) CryoChamberService.release(player);
        if (!player.hasDisconnected()) cue(player, TimeIntroPayload.PROLOGUE_END);
    }

    /** The run is over: the city is put back for the next. */
    private static void end(MinecraftServer server) {
        Run current = run;
        run = null;
        silenced = Set.of();
        if (current == null) return;
        ServerLevel city = city(server);
        if (city != null) FilmChunks.update(city, List.of(), 0);
        if (current.crowd != null) current.crowd.discard();
        if (current.rescue != null) current.rescue.discard();
        if (current.family != null) current.family.discard();
        if (current.breach != null) current.breach.close();
        current.shelter.discard();
        current.crumble.discard();
        current.bubbles.forEach(b -> b.display.discard());
        current.agents.forEach(Entity::discard);
        if (current.noah != null) current.noah.discard();
        if (current.claire != null) current.claire.discard();
        if (city != null) {
            List<Entity> stale = new ArrayList<>();
            for (Entity entity : city.getAllEntities()) if (isScene(entity)) stale.add(entity);
            stale.forEach(Entity::discard);
            doors(city, Apartments.doors(), false);
            vault(city, false);
            // The rubble, the torn facades and every burst window, as they were.
            current.damage.restore(city);
            force(city, false);
        }
    }

    // ------------------------------------------------------------------
    // Waiting
    // ------------------------------------------------------------------

    /** New players with nowhere to go yet: a dark screen and a word on why. */
    private static void holdWaiting(MinecraftServer server, FractureCity cityData) {
        if (WAITING.isEmpty()) return;
        long time = server.overworld().getGameTime();
        // Walk a copy: adding a player to the run teleports them into the city, and the dimension change that causes
        // removes them from WAITING too, which crashed the server mid-loop when it walked the set itself.
        for (UUID id : List.copyOf(WAITING)) {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player == null) { WAITING.remove(id); continue; }
            if (run != null && open(run)) {
                WAITING.remove(id);
                add(player, run);
                continue;
            }
            player.setDeltaMovement(Vec3.ZERO);
            player.fallDistance = 0;
            player.getFoodData().setFoodLevel(20);
            if (time % 40 == 0) {
                ScreenTintPayload.send(player, 0xFF000000, 60, ScreenTintPayload.Style.HOLD);
                // One line for each kind of wait (the city being built, another group's day), not a running count.
                // On the action bar over the dark, not in chat.
                String news = cityData.ready() ? "queued" : "building";
                NOTICE.put(id, news);
                player.displayClientMessage(Component.translatable("prologue.heroesevolved." + news), true);
            }
        }
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    static ServerLevel city(MinecraftServer server) { return server.getLevel(TimeIntroService.DIMENSION); }

    private static Vec3 at(BlockPos origin, double x, double y, double z) { return new Vec3(origin.getX() + x, origin.getY() + y, origin.getZ() + z); }

    private static Vec3 at(BlockPos origin, Vec3 offset) { return at(origin, offset.x, offset.y, offset.z); }

    private static boolean inHall(ServerPlayer player, BlockPos origin) {
        if (player == null) return false;
        var hall = BunkerLayout.Scene.HALL;
        BlockPos at = player.blockPosition().subtract(origin);
        return at.getY() >= 0 && at.getY() <= hall.maxY() && at.getX() >= hall.minX() && at.getX() <= hall.maxX()
                && at.getZ() >= hall.minZ() - 1 && at.getZ() <= hall.maxZ();
    }

    /** Brings someone left outside the stasis hall to just inside its door. */
    private static void gather(ServerPlayer player, BlockPos origin) { move(player, at(origin, BunkerLayout.Scene.GATHER)); }

    /** Moves a member within the city, and whoever is in their arms with them. */
    private static void move(ServerPlayer player, Vec3 to) {
        com.jayptucker.heroesevolved.entity.EntityCarryService.travelWithCargo(player, player.serverLevel(), to, player.getYRot(), () -> {
            player.teleportTo(to.x, to.y, to.z);
            return true;
        });
    }

    private static boolean anyInside(Run current) { return current.members.values().stream().anyMatch(m -> m.inside); }

    private static Vec3 watchersCentre(MinecraftServer server, Run current) {
        Vec3 sum = Vec3.ZERO;
        int n = 0;
        for (Member m : current.members.values()) {
            ServerPlayer p = server.getPlayerList().getPlayer(m.id);
            if (p == null || m.stowed) continue;
            sum = sum.add(p.position());
            n++;
        }
        return n == 0 ? null : sum.scale(1.0 / n);
    }

    private static List<ServerPlayer> aboveGround(MinecraftServer server, Run current) {
        List<ServerPlayer> out = new ArrayList<>();
        for (Member m : current.members.values()) {
            ServerPlayer p = server.getPlayerList().getPlayer(m.id);
            if (p != null && !m.inside && p.getY() > CityGrid.STREET_Y - 3) out.add(p);
        }
        return out;
    }

    private interface Each { void accept(ServerPlayer player, Member member); }

    private static void forEach(MinecraftServer server, Run current, Each action) {
        for (Member member : List.copyOf(current.members.values())) {
            ServerPlayer player = server.getPlayerList().getPlayer(member.id);
            if (player != null) action.accept(player, member);
        }
    }

    private static CompanyAgentEntity agent(ServerLevel city, Vec3 at, float yaw) {
        CompanyAgentEntity agent = CompanyAgentEntity.create(ModEntities.COMPANY_AGENT.get(), city, CompanyAgentEntity.Role.GUARD, at, yaw, true);
        if (agent == null) return null;
        agent.setNoAi(true);
        agent.setInvulnerable(true);
        agent.setPersistenceRequired();
        agent.addTag(TAG);
        // Until the fight starts nobody draws: the Company's men stand easy, guns on their hips.
        if (run != null && !run.drawn) agent.holster();
        if (!city.addFreshEntity(agent)) return null;
        if (run != null) run.agents.add(agent);
        return agent;
    }

    private static void cue(ServerPlayer player, int stage) { PacketDistributor.sendToPlayer(player, new TimeIntroPayload(stage)); }

    private static void cue(ServerPlayer player, int stage, List<Integer> data) {
        PacketDistributor.sendToPlayer(player, new TimeIntroPayload(stage, data));
    }

    private static void award(ServerPlayer player, String id) {
        if (run != null && run.show != null) return;
        AdvancementHolder advancement = player.getServer().getAdvancements().get(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, id));
        if (advancement != null) player.getAdvancements().award(advancement, "granted");
    }

    /** Opens or shuts every door at {@code positions} (either half). */
    private static void doors(ServerLevel city, List<BlockPos> positions, boolean open) {
        for (BlockPos pos : positions) {
            BlockState state = city.getBlockState(pos);
            if (state.getBlock() instanceof DoorBlock door && state.getValue(DoorBlock.OPEN) != open) door.setOpen(null, city, state, pos, open);
        }
    }

    /** The middle of the vault door at the foot of the stair, in the safe house's north wall. */
    public static BlockPos vaultDoor() { return LastDayData.origin().above(2); }

    /** Where people stand in front of the vault, at the foot of the stair. */
    public static Vec3 landing() { return at(LastDayData.origin(), .5, 1, -2.5); }

    /** Whether the vault at the foot of the stair stands open. */
    public static boolean vaultOpen(ServerLevel city) { return city.getBlockState(vaultDoor()).isAir(); }

    /**
     * Swings the vault door: shut, a round steel plug in its frame with the wheel on the stair side; open, the plug stands
     * out from its hinge on the east side of the frame, wheel and all.
     */
    static void vault(ServerLevel city, boolean open) {
        BlockPos o = LastDayData.origin();
        BlockState steel = net.minecraft.world.level.block.Blocks.IRON_BLOCK.defaultBlockState();
        BlockState air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
        BlockState wheel = net.minecraft.world.level.block.Blocks.GRINDSTONE.defaultBlockState()
                .setValue(net.minecraft.world.level.block.GrindstoneBlock.FACE, net.minecraft.world.level.block.state.properties.AttachFace.WALL);
        int flags = net.minecraft.world.level.block.Block.UPDATE_ALL;
        // Wheels first, so neither is left hanging on air while the plug moves.
        city.setBlock(o.offset(0, 2, -1), air, flags);
        city.setBlock(o.offset(1, 2, -2), air, flags);
        for (int d = -1; d <= 1; d++)
            for (int dy = 1; dy <= 3; dy++) {
                city.setBlock(o.offset(d, dy, 0), open ? air : steel, flags);
                city.setBlock(o.offset(2, dy, -2 + d), open ? steel : air, flags);
            }
        if (open) city.setBlock(o.offset(1, 2, -2), wheel.setValue(net.minecraft.world.level.block.GrindstoneBlock.FACING, net.minecraft.core.Direction.WEST), flags);
        else city.setBlock(o.offset(0, 2, -1), wheel.setValue(net.minecraft.world.level.block.GrindstoneBlock.FACING, net.minecraft.core.Direction.NORTH), flags);
    }

    /** The vault swinging, heard on both sides of it. */
    private static void vaultSound(ServerLevel city, boolean open) {
        BlockPos at = vaultDoor();
        if (open) {
            city.playSound(null, at, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 1.4F, 0.5F);
            city.playSound(null, at, SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 1.4F, 0.6F);
        } else {
            city.playSound(null, at, SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, 1.4F, 0.5F);
            city.playSound(null, at, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 1.2F, 0.5F);
            city.playSound(null, at, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 1.4F, 0.6F);
        }
    }

    /** The stair from the lobby to the vault, rock and all. */
    private static BoundingBox stairwell() {
        BlockPos o = LastDayData.origin();
        return new BoundingBox(o.getX() - 4, o.getY() - 1, o.getZ() - 8, o.getX() + 15, CityGrid.STREET_Y - 1, o.getZ());
    }

    /** Who lives in apartment {@code unit} this evening, in the order they arrived. */
    private static List<String> residents(MinecraftServer server, Run current, int unit) {
        List<String> names = new ArrayList<>();
        for (Member m : current.members.values()) {
            if (m.unit != unit) continue;
            ServerPlayer p = server.getPlayerList().getPlayer(m.id);
            if (p != null) names.add(p.getGameProfile().getName());
        }
        return names;
    }

    private static void plate(ServerLevel city, int unit, String name) { plate(city, unit, name.isEmpty() ? List.of() : List.of(name)); }

    /** The name plate by apartment {@code unit}'s door: its number, and who lives there (two names, then "& N more"). */
    private static void plate(ServerLevel city, int unit, List<String> names) {
        BlockPos pos = Apartments.plate(unit);
        if (city.getBlockEntity(pos) instanceof SignBlockEntity sign) {
            SignText text = new SignText().setColor(net.minecraft.world.item.DyeColor.BLACK);
            text = text.setMessage(1, Component.literal(Apartments.number(unit)));
            if (!names.isEmpty()) text = text.setMessage(2, Component.literal(names.get(0)));
            if (names.size() == 2) text = text.setMessage(3, Component.literal(names.get(1)));
            if (names.size() > 2) text = text.setMessage(3, Component.literal("& " + (names.size() - 1) + " more"));
            sign.setText(text, true);
            sign.setWaxed(true);
            sign.setChanged();
            city.sendBlockUpdated(pos, city.getBlockState(pos), city.getBlockState(pos), 3);
        }
    }

    /** A pod's sign in the past bunker. */
    static void signPod(ServerLevel city, int index, String... lines) {
        BunkerBuilder.signPod(city, LastDayData.origin(), BunkerLayout.STASIS, index, net.minecraft.world.item.DyeColor.LIGHT_BLUE, lines);
    }

    /** City chunks, and the bunker's beyond the city's edge, held loaded while a run plays. */
    private static void force(ServerLevel city, boolean on) {
        if (forced == on) return;
        forced = on;
        TimeIntroService.forceCity(city, on);
        BoundingBox box = PastBunker.bounds(LastDayData.origin());
        for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++)
            for (int cz = box.minZ() >> 4; cz <= box.maxZ() >> 4; cz++) city.setChunkForced(cx, cz, on);
    }

    // ------------------------------------------------------------------
    // Lifecycle
    // ------------------------------------------------------------------

    public static void logout(ServerPlayer player) {
        WAITING.remove(player.getUUID());
        NOTICE.remove(player.getUUID());
        if (run == null || run.show != null) return; // (A showing is ended by who shows it: cutscene/Cutscenes.)
        Member member = run.members.remove(player.getUUID());
        if (member == null) return;
        // Their name comes off their door (it went up when they joined, and was never taken down).
        if (run.phase == Phase.APARTMENT || run.phase == Phase.EVENING) {
            ServerLevel city = city(player.getServer());
            if (city != null) plate(city, member.unit, residents(player.getServer(), run, member.unit));
        }
        // Leaving mid-day: back to the start next time, unless they were already asleep.
        if (CryoChamberService.isInside(player)) CryoChamberService.release(player);
        player.setTicksFrozen(0);
        if (player.getForcedPose() == net.minecraft.world.entity.Pose.SLEEPING) player.setForcedPose(null);
        if (run.members.isEmpty()) end(player.getServer());
    }

    public static void shutdown(MinecraftServer server) {
        WAITING.clear();
        NOTICE.clear();
        end(server);
        forced = false;
        podsNext = false;
    }

    // ------------------------------------------------------------------
    // For previews and tests
    // ------------------------------------------------------------------

    /** Jumps the running day to the start of a phase ("evening", "light", "wave", "fight", "crater", "breach", "finale", "pods"), or {@code ticks} into it. */
    public static boolean skipTo(MinecraftServer server, String phase, int ticks) {
        if (run == null) return false;
        ServerLevel city = city(server);
        switch (phase) {
            // Named moments of the light, for previews and testers: stepping out as the wave comes, Peter streaking in
            // as people come to, Sylar driven into the road.
            case "wave" -> { return skipTo(server, "light", PrologueTimeline.lookedAt() + ticks); }
            case "fight" -> { return skipTo(server, "light", atFight(LastDayFight.PETER_IN - 10 + ticks)); }
            case "crater" -> { return skipTo(server, "light", atFight(LastDayFight.SMASH - 30 + ticks)); }
            case "evening" -> { if (run.phase == Phase.APARTMENT) evening(server, city, run, true); }
            case "light" -> {
                if (run.phase == Phase.APARTMENT) evening(server, city, run, true);
                if (run.phase == Phase.EVENING) { run.clock = run.evening; light(server, city, run, true); }
                if (run.phase != Phase.LIGHT) return false;
            }
            case "breach" -> {
                // Peter comes for Guynorman now (the fight is done, Theresa found): the stone off him, the breach.
                if (run.phase.ordinal() < Phase.LIGHT.ordinal()) skipTo(server, "light", 0);
                if (run.phase != Phase.LIGHT || run.breach == null) return false;
                int at = Math.max(run.sinceLight, (int) run.snatch.snatch.light(LastDayFight.LAND + 30));
                skipTo(server, "light", at);
                LastDayFamily family = run.family;
                if (family != null) { family.pleaded = family.begged = family.theresaSeen = family.told = family.mourned = true; }
                run.breach.begin(run.sinceLight, family != null ? family.pinned : Market.front(), LastDayData.origin(),
                        family != null ? family.slabs() : List.of());
                Run current = run;
                forEach(server, current, (player, member) -> cue(player, TimeIntroPayload.PROLOGUE_RESCUE, current.breach.rescue.encode()));
                return true;
            }
            case "finale" -> {
                // Everyone through the breach now: the cinematic.
                if (!skipTo(server, "breach", 0)) return false;
                Run current = run;
                int open = current.breach.rescue.start() + LastDayFinale.Rescue.OPEN;
                skipTo(server, "light", open + 1);
                if (current.family != null) current.family.free(city);
                forEach(server, current, (player, member) -> { current.breach.arrive(city, player); through(current, player); });
                finale(server, city, current, current.sinceLight);
                return true;
            }
            case "pods" -> {
                if (run.phase.ordinal() < Phase.LIGHT.ordinal()) skipTo(server, "light", 0);
                BlockPos origin = LastDayData.origin();
                forEach(server, run, (player, member) -> { gather(player, origin); member.inside = true; });
                if (!run.sealed) { run.sealed = true; vault(city, false); }
                run.phase = Phase.PODS;
                run.age = 0;
            }
            default -> { return false; }
        }
        // The next tick counts one on, so it plays the beat at exactly {@code ticks}.
        run.age = ticks - 1;
        if (run.phase == Phase.LIGHT) {
            run.sinceLight = ticks - 1;
            // Every client's drawing of the fight runs from the light's start: move it to match.
            Run jumped = run;
            forEach(server, jumped, (player, member) -> {
                jumped.sinceLight = ticks;
                lightCue(player, jumped);
                jumped.sinceLight = ticks - 1;
            });
        }
        return true;
    }

    /**
     * The admin menu's jump to a moment of the light ({@link #skipTo}'s "wave", "fight" and "breach"): the day is moved on to it,
     * and every member out of wherever they were (their apartment, at first) to where it is seen from: the road by the market,
     * looking up it, or beside Guynorman.
     */
    public static boolean showMoment(MinecraftServer server, String phase) {
        if (!skipTo(server, phase, 0)) return false;
        Run current = run;
        ServerLevel city = city(server);
        boolean him = phase.equals("breach") && current.family != null;
        Vec3 from = him ? current.family.pleaStage() : new Vec3(4.5, CityGrid.STREET_Y + 1, 52.5);
        Vec3 at = him ? current.family.pinned : phase.equals("fight") ? LastDayFight.CRATER_AT.add(0, 18, 0) : new Vec3(4.5, from.y + 2, -77.5);
        int[] n = {0};
        forEach(server, current, (player, member) -> {
            int i = n[0]++;
            double side = (i % 4) * 1.5 * (him ? -0.6 : i % 2 == 0 ? 1 : -1);
            Vec3 to = new Vec3(from.x + side, from.y, from.z + i / 4 * 1.5);
            player.stopRiding();
            Vec3 look = at.subtract(to.add(0, player.getEyeHeight(), 0));
            player.teleportTo(city, to.x, to.y, to.z, (float) Math.toDegrees(Math.atan2(-look.x, look.z)),
                    (float) -Math.toDegrees(Math.atan2(look.y, look.horizontalDistance())));
        });
        return true;
    }

    /** What {@link #toPods} did. */
    public enum PodJump { JUMPED, QUEUED, ALREADY, NONE }

    /**
     * The admin menu's "To cryopod": the Last Day jumps to everyone being sealed in their pods (the Helix Ward's
     * sleeper drawn as usual), then plays on: the blast, "103 years later", and the waking in the bunker. While new
     * players are still waiting for the city to be built, the jump is made the moment their day begins.
     */
    public static PodJump toPods(MinecraftServer server) {
        if (run == null) {
            if (WAITING.isEmpty()) return PodJump.NONE;
            podsNext = true;
            return PodJump.QUEUED;
        }
        if (run.phase == Phase.PODS) return PodJump.ALREADY;
        return skipTo(server, "pods", 0) ? PodJump.JUMPED : PodJump.NONE;
    }

    /** Whether "To cryopod" has anything to do: a day before its pods, or new players waiting for one. */
    public static boolean podsAhead() { return run == null ? !WAITING.isEmpty() && !podsNext : run.phase != Phase.PODS; }

    /** For tests: whether a member has made it down into the safe house (or been carried there). */
    public static boolean sheltered(ServerPlayer player) {
        Member member = run == null ? null : run.members.get(player.getUUID());
        return member != null && (member.inside || member.stowed);
    }

    /** For previews: ticks into the phase now playing, or -1. */
    public static int age() { return run == null ? -1 : run.age; }

    /** For previews: the safe house's origin, the floor under the shaft. */
    public static BlockPos safeHouse() { return LastDayData.origin(); }

    /** The phase now playing, or "none". */
    public static String phase() { return run == null ? "none" : run.phase.name().toLowerCase(java.util.Locale.ROOT); }

    /** For tests: ticks until the light appears (Guynorman has got to his fireworks), or -1 if it isn't due yet. */
    public static int lightIn() { return run == null || run.lightAt < 0 ? -1 : Math.max(0, run.lightAt - run.clock); }

    /** For tests and previews: Guynorman's family, or null outside a day. */
    static LastDayFamily family() { return run == null ? null : run.family; }

    /** For previews: Guynorman and Theresa as they are now (either may be null). */
    public static List<StoryActorEntity> familyCast() { return run == null || run.family == null ? List.of() : run.family.cast(); }

    /** For previews: Guynorman, or null. */
    public static StoryActorEntity guynorman() { return run == null || run.family == null ? null : run.family.guy; }

    /** For tests and previews: Peter's rescue and the cinematic, as the clients have them. */
    public static LastDayFinale.Rescue rescueNow() { return run == null || run.breach == null ? LastDayFinale.Rescue.NONE : run.breach.rescue; }

    /** Package-visible for tests: how many have been sent the views through Peter's breach (none once it has shut). */
    static int breachViewers() { return run == null || run.breach == null ? 0 : run.breach.viewers(); }
    public static LastDayFinale.Finale finaleNow() { return run == null || run.breach == null ? LastDayFinale.Finale.NONE : run.breach.finale; }

    /** Ticks since the light, or -1 (for tests and previews timing the ending). */
    public static int sinceLight() { return run == null ? -1 : run.sinceLight; }

    /** For previews: where Guynorman lies under the slab, and where Theresa lies. */
    public static Vec3[] familySpots() { return run == null || run.family == null ? null : new Vec3[] {run.family.pinned, run.family.mother}; }

    /** For tests: the people the rubble catches (their bodies), in order. */
    public static List<com.jayptucker.heroesevolved.story.actor.CivilianEntity> victims() {
        return run == null || run.rescue == null ? List.of() : run.rescue.victims.stream().map(v -> v.body).toList();
    }

    /** For tests: how each of them is ("waiting", "pinned", "free", "carried", "saved", "lost"). */
    public static List<String> victimStates() {
        return run == null || run.rescue == null ? List.of()
                : run.rescue.victims.stream().map(v -> v.state.name().toLowerCase(java.util.Locale.ROOT)).toList();
    }

    /** For tests: the stone holding victim {@code i} down. */
    public static List<BlockPos> pins(int i) {
        return run == null || run.rescue == null || i >= run.rescue.victims.size() ? List.of() : List.copyOf(run.rescue.victims.get(i).pins);
    }


    /** For tests: how many of Odessa's people have reached the stasis hall (or the commons), and how many are shut out. */
    public static int gathered() { return run == null ? 0 : run.shelter.gathered(); }

    public static int shutOut() { return run == null ? 0 : run.shelter.shutOut(); }

    /** For tests: someone from the street at {@code at}, handed straight to the shelter to be led down. */
    public static com.jayptucker.heroesevolved.story.actor.CivilianEntity shelterSomeone(ServerLevel city, Vec3 at) {
        if (run == null) return null;
        var villager = LastDayShelter.person(city, run.shelter.people.size());
        if (villager == null) return null;
        villager.moveTo(at.x, at.y, at.z, 90, 0);
        if (!city.addFreshEntity(villager)) return null;
        run.shelter.take(villager);
        return villager;
    }

    /** For tests and previews: how long this day's light lasts before the breach takes whoever is still out. */
    public static int runTicks() { return run == null ? PrologueTimeline.run(20 * HeroesEvolvedConfig.COMMON.prologueRunSeconds.get()) : run.run + run.grace; }

    /** The fight's own clock now: the light's, held while Sylar's snatch plays. */
    private static int fight(Run current) {
        return current.snatch == null ? current.sinceLight : current.snatch.fight(current.sinceLight);
    }

    /** For tests and previews: the fight's clock, and the light tick at which fight tick {@code ft} plays. */
    public static int fightTime() { return run == null ? -1 : fight(run); }
    public static int atFight(int ft) { return run == null || run.snatch == null ? ft : (int) run.snatch.snatch.light(ft); }

    /** Ticks since the light (for the snatch's timing from inside a conversation). */
    static int lightTick() { return run == null ? -1 : run.sinceLight; }

    /**
     * Who Sylar could take: members up on the avenue between Theresa and the market, on their way back to Guynorman (she's
     * been found, he's still under the stone), hands free, not in a conversation, open sky over them.
     */
    private static List<ServerPlayer> snatchable(MinecraftServer server, Run current) {
        List<ServerPlayer> out = new ArrayList<>();
        LastDayFamily family = current.family;
        if (family == null || !family.returning()) return out;
        double theresaZ = family.mother.z, slabZ = family.pinned.z;
        forEach(server, current, (p, m) -> {
            if (m.inside || m.stowed || current.wave.downNow(p, current.sinceLight)) return;
            if (com.jayptucker.heroesevolved.story.dialogue.Dialogue.of(p) != null
                    || com.jayptucker.heroesevolved.entity.EntityCarryService.isCarrying(p) || p.isPassenger()) return;
            if (p.getX() < -4 || p.getX() > 12 || p.getZ() < theresaZ + 5 || p.getZ() > slabZ - 3) return;
            if (p.getY() < CityGrid.STREET_Y - 0.5 || p.getY() > CityGrid.STREET_Y + 2.5) return;
            BlockPos head = p.blockPosition().above(2);
            for (int k = 0; k < 4; k++) if (!p.level().getBlockState(head.above(k)).isAir()) return;
            out.add(p);
        });
        return out;
    }

    /** Every member's drawing is told of the snatch (it began, or Peter's hit is now known). */
    private static void snatchCue(MinecraftServer server, Run current) {
        List<Integer> data = current.snatch.snatch.encode();
        forEach(server, current, (player, member) -> PacketDistributor.sendToPlayer(player,
                new TimeIntroPayload(TimeIntroPayload.PROLOGUE_SNATCH, data)));
    }

    /** From inside the conversation: they answered, so Peter is on his way. */
    static void snatchChanged(MinecraftServer server) { if (run != null && run.snatch != null) snatchCue(server, run); }

    /** Whether {@code p} is hanging in Sylar's grip (nothing else starts a conversation with them). */
    static boolean held(ServerPlayer p) { return run != null && run.snatch != null && run.snatch.holding(p); }

    /**
     * For tests, previews and the admin jump: Sylar comes for {@code p} now, if the fight can be held here and nothing
     * has been taken yet today. True if it began.
     */
    public static boolean snatch(ServerPlayer p) {
        if (run == null || run.snatch == null || run.snatch.snatch.on() || !run.members.containsKey(p.getUUID())
                || !LastDayFight.holdable(fight(run))) return false;
        run.snatch.begin(p, run.sinceLight);
        snatchCue(p.getServer(), run);
        return true;
    }

    /** For tests: the snatch's state ("none", "coming", "held", "rescued", "done"). */
    public static String snatchState() {
        if (run == null || run.snatch == null || !run.snatch.snatch.on()) return "none";
        LastDaySnatch s = run.snatch;
        if (s.done) return "done";
        int t = run.sinceLight;
        if (s.snatch.rescue() >= 0 && t >= s.snatch.rescue()) return "rescued";
        return t - s.snatch.start() >= LastDayFight.Snatch.GRIP ? "held" : "coming";
    }

    /** For tests: the answer the one he took gave (-1 for none yet), and the Peter's hit tick. */
    public static int snatchReply() { return run == null || run.snatch == null ? -1 : run.snatch.reply; }

    /** Whether any member is reading a conversation in the dialogue box. */
    private static boolean talking(MinecraftServer server, Run current) {
        for (Member m : current.members.values()) {
            ServerPlayer p = server.getPlayerList().getPlayer(m.id);
            if (p != null && com.jayptucker.heroesevolved.story.dialogue.Dialogue.of(p) != null) return true;
        }
        return false;
    }

    /** For tests: how many blocks the crumbling city has torn loose, and how many it has landed or strewn as rubble. */
    public static int crumbled() { return run == null ? 0 : run.crumble.loosened; }
    public static int strewn() { return run == null ? 0 : run.crumble.landed; }

    /** For tests: the first block the crumbling city tore loose, or null. */
    public static BlockPos firstCrumbled() { return run == null ? null : run.crumble.first; }

    /** For tests: how many shards of glass lie about, and the first pane the wave burst. */
    public static int shards() { return run == null ? 0 : run.wave.shards(); }
    public static BlockPos firstWindow() { return run == null ? null : run.wave.firstWindow; }

    /** For previews: where to stand to look at the nearest hole the wave tore in a facade (null if there's none). */
    public static Vec3[] nearestHole(Vec3 from) {
        if (run == null) return null;
        LastDayCrumble c = run.crumble;
        int best = -1;
        for (int i = 0; i < c.holes.size(); i++)
            if (best < 0 || c.holes.get(i).distToCenterSqr(from) < c.holes.get(best).distToCenterSqr(from)) best = i;
        if (best < 0) return null;
        Vec3 hole = Vec3.atCenterOf(c.holes.get(best));
        net.minecraft.core.Direction out = c.holeFacing.get(best);
        Vec3 eye = hole.add(out.getStepX() * 8, 2, out.getStepZ() * 8);
        return new Vec3[] {eye, hole};
    }

    /** For previews: what the day has broken round a point. */
    public static String damageNear(Vec3 at, double r) { return run == null ? "no day" : run.damage.near(city(serverOf()), at, r); }

    private static MinecraftServer serverOf() { return net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer(); }

    /** For tests: how many windows the wave has burst. */
    public static int windowsBroken() { return run == null ? 0 : run.wave.windows(); }

    /** For tests: whether the wave has this player on the ground right now. */
    public static boolean dazed(ServerPlayer player) { return run != null && run.wave.downNow(player, run.sinceLight); }

    /** For tests: the Company's men above and below. */
    public static List<CompanyAgentEntity> agents() { return run == null ? List.of() : List.copyOf(run.agents); }

    /** For tests: the facades the fight tore at, as found when the light came. */
    public static LastDayFight.Facades facades() { return run == null ? LastDayFight.Facades.GUESS : run.facades; }

    /** For tests: who was drawn for the Helix Ward this run, or null. */
    public static UUID ward() { return run == null ? null : run.ward; }

    /** For tests: the pod a member was sealed in, or -1. */
    public static int pod(ServerPlayer player) {
        Member member = run == null ? null : run.members.get(player.getUUID());
        return member == null ? -1 : member.pod;
    }

    // ------------------------------------------------------------------
    // The bunker under Primatech
    // ------------------------------------------------------------------

    /** The past bunker's floor under Primatech's lobby (its stasis hall is where the Last Day's breach comes out). */
    public static BlockPos bunkerOrigin() { return LastDayData.origin(); }

    /**
     * Puts the past bunker back as it was that evening (the film's quake leaves rubble down the hall's aisle until the
     * next Last Day): the way back stands everyone's past self in that hall, before the blast came through.
     */
    public static void restoreBunker(ServerLevel city) {
        LastDayData data = LastDayData.get(city);
        if (data.layout == LastDayData.LAYOUT) data.reset(city);
    }

    /** Whether the past bunker under Primatech has been built, saved with the city. */
    static final class LastDayData extends SavedData {
        /** Bumped when the bunker under Primatech must be rebuilt from the rock up. 2: the Sublevel 4 rebuild. */
        static final int LAYOUT = 2;
        int layout;

        static LastDayData get(ServerLevel city) {
            return city.getDataStorage().computeIfAbsent(new Factory<>(LastDayData::new, (tag, registries) -> {
                LastDayData data = new LastDayData();
                data.layout = tag.getInt("layout");
                return data;
            }), "heroesevolved_last_day");
        }

        private static BlockPos origin;

        /**
         * The bunker's floor under the shaft: under Primatech's lobby, eighteen below the street, where the stairwell
         * blueprint ({@code lastday_stairwell}) meets the vault. The rooms keep their roof below the street
         * ({@code PrologueGameTests.apartmentsShaftAndPodsFit}).
         */
        static BlockPos origin() {
            if (origin == null) origin = new BlockPos(CityGrid.SHAFT_X, CityGrid.STREET_Y - 18, CityGrid.SHAFT_Z);
            return origin;
        }

        /** Builds the rock and the rooms the first time, once the city stands. */
        void build(ServerLevel city) {
            if (layout == LAYOUT) return;
            PastBunker.rock(city, origin());
            reset(city);
            layout = LAYOUT;
            setDirty();
            HeroesEvolved.LOGGER.info("Built the Last Day's safe house under Primatech at {}", origin());
        }

        /** Every room as it was that evening, every pod open and waiting, and the stair up to the lobby behind a shut vault. */
        void reset(ServerLevel city) {
            BlockPos o = origin();
            PastBunker.rooms(city, o);
            // The switchback from the lobby, which also fills in the old ladder shaft of earlier versions.
            com.jayptucker.heroesevolved.structure.Blueprint.load("lastday_stairwell").place(city, o, net.minecraft.world.level.block.Rotation.NONE);
            // Records' north door, three wide and three high to meet the vault.
            for (int dx = -1; dx <= 1; dx++)
                for (int dy = 1; dy <= 3; dy++)
                    city.setBlock(o.offset(dx, dy, 1), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
            vault(city, false);
            BunkerLayout layout = BunkerLayout.STASIS;
            for (int i = 0; i < layout.pods(); i++) {
                BlockPos base = o.offset(layout.podOffset(i));
                if (!city.getBlockState(base).is(ModBlocks.CRYOCHAMBER.get())) BunkerBuilder.placePod(city, o, layout, i, true);
                else CryoChamberBlock.setOpen(city, base, true);
                BunkerBuilder.signPod(city, o, layout, i, net.minecraft.world.item.DyeColor.LIGHT_BLUE,
                        String.format("SUBJECT %02d", i + 1), i == CLAIRE ? "C. BENNET" : "", "STANDBY", "");
            }
        }

        @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            tag.putInt("layout", layout);
            return tag;
        }
    }
}

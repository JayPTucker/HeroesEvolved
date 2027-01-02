package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Pose;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.town.FirstTown;
import com.jayptucker.heroesevolved.town.TownPlan;
import com.jayptucker.heroesevolved.town.TownWay;
import com.jayptucker.heroesevolved.village.Shouts;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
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

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Lily's tour (docs/volume-two-chapter-one.md): she walks the town with them, stops at the places they will need, asks each
 * of them one question on the way and remembers the answer ({@link #answer}), and brings them to Peter's door
 * ({@link PeterScene}) and the building site past it. How far it has got is saved ({@link RebornData#stop}); whether they are
 * walking now isn't, so a tour that breaks off (everybody left, the sun went down) goes on from its last stop when somebody
 * asks her again.
 * <p>
 * <b>She doesn't set off without whoever the girders at the end of it take</b> ({@link Team.Quest#GIRDERS}), nor go on without
 * them ({@link #waits}, {@link #holds}): the walk is no use to anybody if what it leads to can't happen.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Tour {
    /** Where she stops, in order: the building there, and how she names it. */
    enum Stop {
        GROCER("shops/grocer", "the grocer's"), POST("shops/post_office", "the post office"), HALL("civic/town_hall", "the town hall"),
        DINER("shops/diner", "the diner"), SHOP("shops/general_store", "one more shop"), SITE(TownPlan.SITE, "the picture house");
        final String building, name;
        Stop(String building, String name) { this.building = building; this.name = name; }
        @Nullable BlockPos at(TownPlan plan) { return this == SITE ? TownWay.held(plan, building) : TownWay.front(plan, building); }
    }

    /** She goes on while whoever is furthest behind is within the first of these blocks, and stops talking to nobody beyond the second. */
    static final double NEAR = 14, WITH = 80;
    /** How long she waits for one who has stopped coming before going on without them, how often she calls them, in ticks. */
    static final int PATIENCE = 20 * 45, CALLS = 20 * 12;
    /** Somebody it takes may be gone this long (they died, their game dropped) before she says a word about it. */
    private static final int TELLS = 20 * 5;
    /** Her pace while she shows them round: a stroll, about half a player's walk, so they can look where she points. */
    static final double PACE = .73;
    /** The shops shut then (town/Shops.SHUT): whatever is left waits for the morning. */
    static final int DUSK = 12_300;

    private enum Doing { NOTHING, WALKING, TALKING }
    private static Doing doing = Doing.NOTHING;
    private static List<BlockPos> way = List.of();
    private static int at, stuck;
    /** How long she has stood waiting for somebody behind, and how long she has been without anybody it takes, in ticks. (The tests move them on.) */
    static int waited, lacking;
    /** Where she was when last looked at, and how long she has walked on one spot, in ticks. */
    private static Vec3 was = Vec3.ZERO;
    private static int still;
    /** Held up for this long she goes on to the next place, or, this near the last of them, is there. */
    private static final int HELD = 20;
    private static final double ENOUGH = 5;
    /** The nearest she has been to where she is walking. */
    private static double nearest = Double.MAX_VALUE;
    private static final Map<UUID, Integer> GIVEN_UP = new HashMap<>();

    private Tour() {}

    public static boolean going() { return doing != Doing.NOTHING; }
    /** Whether {@code p} is walking the town with her now ({@code mission/Missions}). */
    public static boolean in(ServerPlayer p) {
        StoryActorEntity her = Lily.actor();
        return going() && her != null && her.level() == p.level() && her.distanceToSqr(p) < WITH * WITH;
    }
    /** The stop they are on the way to, or null once she has shown them everything. */
    static @Nullable Stop next(MinecraftServer server) {
        int i = RebornData.get(server).stop;
        return i < Stop.values().length ? Stop.values()[i] : null;
    }
    /** Whether {@code stop} is behind them, or the whole tour is. */
    static boolean past(MinecraftServer server, Stop stop) { return Reborn.beat(server).from(Beat.GIRDERS) || Reborn.beat(server) == Beat.TOUR && RebornData.get(server).stop > stop.ordinal(); }

    /** What the tracker says while it is on: all of it, and in a few words. */
    static String lead(MinecraftServer server) {
        Stop next = next(server);
        if (next == null) return "Lily has shown you the whole town.";
        if (!going()) return "Lily will show you the rest of the town. Ask her: " + next.name + " is next.";
        return next == Stop.SHOP ? "One more shop, she says. PETRELLI & BENNET." : "Lily is showing you the town. Next is " + next.name + ".";
    }
    static String track(MinecraftServer server) {
        Stop next = next(server);
        return next == null ? "" : going() ? "Follow Lily round the town" : "Ask Lily for the rest of the tour";
    }
    /** Where the tracker points: to her. */
    static @Nullable BlockPos to() { StoryActorEntity her = Lily.actor(); return her == null ? null : her.blockPosition(); }

    /**
     * What she says to whoever asks for the tour while nobody it takes is with her, or null: they can go. She knows nothing of
     * powers: only that somebody isn't here.
     */
    static @Nullable String waits(ServerLevel world, StoryActorEntity her) {
        MinecraftServer server = world.getServer();
        List<ServerPlayer> with = with(world, her);
        if (Team.enough(server, with, Team.Quest.GIRDERS)) return null;
        Map<UUID, String> away = Reborn.cast(server);
        with.forEach(p -> away.remove(p.getUUID()));
        return away.isEmpty() ? "Not yet. There's somebody missing. I don't know who, it only feels short. We'll go when they're here."
                : "Not yet. Where's " + Reborn.names(List.copyOf(away.values())) + "? Go and find them. I'm not doing it twice.";
    }

    /** {@code p} said they are ready: off they go, or on from where they stopped, if those it takes are with her. */
    static void call(ServerPlayer p) {
        MinecraftServer server = p.server;
        StoryActorEntity her = Lily.actor();
        if (her == null || !(her.level() instanceof ServerLevel world) || waits(world, her) != null) { Team.refuse(p, Team.Quest.GIRDERS); return; }
        Reborn.go(server, Beat.TOUR);
        if (Reborn.beat(server) == Beat.TOUR && next(server) != null) set(server, Doing.WALKING);
    }
    private static void set(MinecraftServer server, Doing now) {
        doing = now;
        way = List.of();
        at = waited = stuck = lacking = still = 0;
        if (now != Doing.WALKING) GIVEN_UP.clear();
        server.getPlayerList().getPlayers().forEach(Reborn::tell);
    }

    /** Talked to while the tour is on: a word on the way, or the rest of it. */
    static void talk(ServerPlayer p, StoryActorEntity her) {
        if (PeterScene.playing()) { PeterScene.waiting(p, her); return; }
        if (going()) { Shouts.talk(p.serverLevel(), her, "Keep up! It's only " + (next(p.server) == null ? "round the corner" : next(p.server).name) + ".", 60); return; }
        Stop next = next(p.server);
        Dialogue.Script s = new Dialogue.Script();
        long time = p.serverLevel().getDayTime() % 24_000;
        boolean shut = next != null && (time < Lily.OUT || time >= Lily.LATE);
        String why = shut ? null : waits(p.serverLevel(), her);
        if (shut) s.say("Not now, everything's shutting. First thing tomorrow?");
        else if (why != null) {
            if (next == null) s.say("That's the whole town, you've had it. There is one more thing, though.");
            s.say(why);
        } else if (next == null) s.say("That's the whole town, you've had it. I could do it again backwards?");
        else s.ask("Where were we? " + Character.toUpperCase(next.name.charAt(0)) + next.name.substring(1) + ".", null, Dialogue.option("Lead on.", then -> then.then(() -> call(p))), Dialogue.option("Not yet.", then -> {}));
        her.pose(Pose.TALK);
        Dialogue.start(p, her, her.speakerName(), her.voice(), s, () -> { if (her.isAlive()) her.pose(Pose.IDLE); });
        if (why != null) Team.refuse(p, Team.Quest.GIRDERS);
    }

    // ------------------------------------------------------------------
    // Walking
    // ------------------------------------------------------------------

    /** Those of the story who are walking with her. */
    static List<ServerPlayer> with(ServerLevel world, StoryActorEntity her) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : world.players()) if (!p.isSpectator() && p.isAlive() && p.distanceToSqr(her) < WITH * WITH && (Reborn.waitsFor(world.getServer(), p.getUUID()) || p.distanceToSqr(her) < NEAR * NEAR)) out.add(p);
        out.sort(Comparator.comparingDouble(p -> p.distanceToSqr(her)));
        return out;
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (doing == Doing.NOTHING || server.getTickCount() % 5 != 0) return;
        ServerLevel world = NewWorld.world(server);
        TownPlan plan = world == null ? null : FirstTown.plan(world);
        StoryActorEntity her = Lily.actor();
        Stop next = next(server);
        if (plan == null || her == null || next == null || Reborn.beat(server) != Beat.TOUR || !Reborn.running(server)) { if (doing != Doing.TALKING || her == null) set(server, Doing.NOTHING); return; }
        if (doing == Doing.TALKING || PeterScene.playing()) return;
        List<ServerPlayer> with = with(world, her);
        if (with.isEmpty()) { set(server, Doing.NOTHING); return; }
        if (world.getDayTime() % 24_000 >= DUSK && next.ordinal() <= Stop.SHOP.ordinal()) {
            Shouts.talk(world, her, "It's getting dark, they'll all be shut. Same again tomorrow?", 100);
            set(server, Doing.NOTHING);
            return;
        }
        if (holds(server, world, her, with)) return;
        // Somebody behind: she stops for them, and turns round.
        ServerPlayer behind = with.reversed().stream().filter(p -> !GIVEN_UP.containsKey(p.getUUID()) && p.distanceToSqr(her) > NEAR * NEAR).findFirst().orElse(null);
        GIVEN_UP.keySet().removeIf(id -> with.stream().anyMatch(p -> p.getUUID().equals(id) && p.distanceToSqr(her) < NEAR * NEAR));
        if (behind != null) {
            her.halt();
            her.face(behind.position());
            if (waited % CALLS == 40) { her.pose(Pose.WAVE); Shouts.talk(world, her, waited < CALLS ? "Come on!" : behind.getGameProfile().getName() + "! This way!", 60); }
            if ((waited += 5) > PATIENCE) {
                // (One it takes she goes on calling, until it is dark.)
                if (Team.enough(server, with.stream().filter(p -> p != behind && !GIVEN_UP.containsKey(p.getUUID())).toList(), Team.Quest.GIRDERS)) GIVEN_UP.put(behind.getUUID(), waited);
                waited = 0;
            }
            return;
        }
        if (waited > 0) { waited = 0; her.pose(Pose.IDLE); }
        walk(world, plan, her, next, with);
    }

    /** Whoever it takes has gone from {@code with}: she stands and waits for them, says so, and in the end goes home until they are back. */
    private static boolean holds(MinecraftServer server, ServerLevel world, StoryActorEntity her, List<ServerPlayer> with) {
        if (Team.enough(server, with, Team.Quest.GIRDERS)) { lacking = 0; return false; }
        if (lacking == 0) { waited = 0; her.pose(Pose.IDLE); }
        her.halt();
        her.face(with.getFirst().position());
        if (lacking == TELLS) Shouts.talk(world, her, "Hang on. We've lost somebody.", 80);
        if (lacking >= TELLS) Team.may(server, with, Team.Quest.GIRDERS);
        if ((lacking += 5) > PATIENCE) {
            Shouts.talk(world, her, "I'm not going on without them. Come and get me when you've found them.", 100);
            set(server, Doing.NOTHING);
        }
        return true;
    }

    private static void walk(ServerLevel world, TownPlan plan, StoryActorEntity her, Stop next, List<ServerPlayer> with) {
        BlockPos to = next.at(plan);
        if (to == null) { RebornData d = RebornData.get(world.getServer()); d.stop++; d.setDirty(); return; }   // (every first town has them all)
        if (way.isEmpty()) { way = way(world, plan, her, to); at = 0; stuck = 0; nearest = Double.MAX_VALUE; }
        BlockPos step = ground(world, way.get(at));
        Vec3 here = Vec3.atBottomCenterOf(step);
        double left = her.position().subtract(here).horizontalDistance();
        boolean last = at + 1 >= way.size();
        // (Something may stand in her way that nobody planned. She doesn't stand about in front of it: any of these places will do but the last, and near that is there.)
        still = her.position().distanceToSqr(was) < .01 ? still + 5 : 0;
        was = her.position();
        if (left < (last ? 1.1 : 2) || still >= HELD && (!last || left < ENOUGH)) {
            stuck = still = 0;
            nearest = Double.MAX_VALUE;
            // (There, and those she stopped waiting for are all of them: she calls them again before she says a word.)
            if (last && with.stream().noneMatch(p -> p.distanceToSqr(her) < NEAR * NEAR)) { GIVEN_UP.clear(); return; }
            at++;
            if (!last) { her.walkTo(Vec3.atBottomCenterOf(ground(world, way.get(at))), PACE); return; }
            her.halt();
            arrive(world, her, next, with);
            return;
        }
        // (A walker's own path runs out, or is stopped while she waits: asked for again.)
        if (her.getNavigation().isDone()) her.walkTo(here, PACE);
        // (Counted from when she last got any nearer: at a stroll a long street alone takes her more than this.)
        if (left < nearest - .5) { nearest = left; stuck = 0; }
        else if ((stuck += 5) > 20 * 12) { her.place(here, her.getYRot()); stuck = 0; }
    }

    /**
     * The way from where she is to {@code to}. While she is still in Peter's shop it begins at its door, whatever street is nearer: where the shop
     * stands on a corner that is the one behind it, on the other side of a wall.
     */
    private static List<BlockPos> way(ServerLevel world, TownPlan plan, StoryActorEntity her, BlockPos to) {
        OldPeter.Front shop = OldPeter.front(world.getServer());
        BlockPos street = Stop.SHOP.at(plan);
        if (shop == null || street == null || !shop.inside(world, her.position())) return TownWay.between(plan, her.blockPosition(), to);
        List<BlockPos> out = new ArrayList<>(List.of(street));
        out.addAll(TownWay.between(plan, street, to));
        return out;
    }

    /**
     * The paving as it is now at {@code at}: a town has moved on since its plan, and somebody may have built there. A street's lamps, trees
     * and postboxes stand in the very line its ways go by: then it is the paving next to them, never the top of anything.
     */
    static BlockPos ground(ServerLevel world, BlockPos at) {
        for (int[] level : LEVELS) for (int[] by : BESIDE) for (int dy : level) {
            BlockPos p = at.offset(by[0], dy, by[1]);
            if (world.getBlockState(p).getCollisionShape(world, p).isEmpty() && world.getBlockState(p.above()).getCollisionShape(world, p.above()).isEmpty()
                    && !world.getBlockState(p.below()).getCollisionShape(world, p.below()).isEmpty()) return p;
        }
        return at.above();
    }
    /** As the plan has it, a block on, two blocks on: a step down or up first, and only then somewhere to climb to. */
    private static final int[][] LEVELS = {{1, 0}, {2, -1}, {3, -2}}, BESIDE = {{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {-1, -1}, {1, -1}, {-1, 1}};

    // ------------------------------------------------------------------
    // Stopping
    // ------------------------------------------------------------------

    private static void arrive(ServerLevel world, StoryActorEntity her, Stop stop, List<ServerPlayer> with) {
        MinecraftServer server = world.getServer();
        her.face(with.getFirst().position());
        if (stop == Stop.SHOP) {
            if (OldPeter.here(server)) {
                set(server, Doing.TALKING);
                PeterScene.begin(world);
                // (It can't where there is no shop of his to stand in: then it is a shop like the others, and they go on.)
                if (PeterScene.playing()) return;
            }
            Shouts.talk(world, her, "That's the general store. String, buckets. There used to be an old man had it.", 100);
            done(server, stop);
            return;
        }
        List<ServerPlayer> round = with.stream().filter(p -> p.distanceToSqr(her) < NEAR * NEAR).toList();
        ServerPlayer lead = round.getFirst();
        set(server, Doing.TALKING);
        her.pose(Pose.TALK);
        Dialogue.Talk talk = Dialogue.group(lead, round, her, her.speakerName(), her.voice(), script(stop, her, round), null);
        ended(server, talk, () -> {
            her.pose(Pose.IDLE);
            if (talk.broken()) { set(server, Doing.WALKING); return; }   // she says it again to whoever is still there
            ask(world, her, stop, () -> done(server, stop));
        });
    }

    private static final Map<Dialogue.Talk, Runnable> AFTER = new HashMap<>();
    /** Runs {@code then} once {@code talk} is over. (A talk's own end can't tell a talk left from one finished before it has begun.) */
    static void ended(MinecraftServer server, Dialogue.Talk talk, Runnable then) { AFTER.put(talk, then); }
    @SubscribeEvent
    public static void after(ServerTickEvent.Post event) {
        if (AFTER.isEmpty()) return;
        for (var e : List.copyOf(AFTER.entrySet())) if (e.getKey().over()) { AFTER.remove(e.getKey()); e.getValue().run(); }
    }

    static void forget(Dialogue.Talk talk) { AFTER.remove(talk); }
    /**
     * The console tells the story something else: whatever one of its scenes is saying is broken off, and nothing comes of it.
     * (Each scene still puts back what it has moved.)
     */
    static void hush() { for (Dialogue.Talk t : List.copyOf(AFTER.keySet())) { AFTER.remove(t); Dialogue.end(t); } }
    /** Nobody is walking any more: she goes home, until somebody asks her for the rest. */
    static void rest(MinecraftServer server) { set(server, Doing.NOTHING); }

    /** {@code stop} is behind them: on to the next, or that was the whole of it. */
    static void done(MinecraftServer server, Stop stop) {
        RebornData d = RebornData.get(server);
        d.stop = Math.max(d.stop, stop.ordinal() + 1);
        d.setDirty();
        if (stop == Stop.SITE) { Reborn.credit(server, Deed.TOUR); set(server, Doing.NOTHING); }
        else set(server, Doing.WALKING);
    }

    private static void give(List<ServerPlayer> to, ItemStack what) {
        for (ServerPlayer p : to) { ItemStack one = what.copy(); if (!p.getInventory().add(one)) p.drop(one, false); }
        if (!to.isEmpty()) to.getFirst().serverLevel().playSound(null, to.getFirst().blockPosition(), net.minecraft.sounds.SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, .5F, 1.2F);
    }

    /** What she says at {@code stop}, and what she gives {@code round} there. */
    static Dialogue.Script script(Stop stop, StoryActorEntity her, List<ServerPlayer> round) {
        Dialogue.Script s = new Dialogue.Script();
        switch (stop) {
            case GROCER -> {
                s.say("Grocer's. You bring wheat and carrots, you take bread. Emeralds, if you've got them. Everyone shuts at dusk, so don't come at dusk.");
                s.say("Every seventh day there's a market on the green, with people from all over. That's when you want to buy something you didn't know you wanted.");
                s.say("Here. I got you a loaf each. You look like people who haven't had a loaf.", () -> { her.pose(Pose.REACH); give(round, new ItemStack(Items.BREAD, 3)); });
            }
            case POST -> {
                s.say("Post office. Maps, paper, string. Now look at the compasses. On the shelf, there. Go on, all of them.", () -> her.pose(Pose.POINT));
                s.say("See? They all lean. Every one in town, the same way, and it isn't north. Dad says it's the magnets in his roof. The magnets in his roof are over there.");
                s.say("I've been writing down which way. It's a bit more every month. I'm going to go and see what at, one day.");
                s.say("Anyway. I'm drawing you a map with the shops on. I'll finish it while we walk, don't bump me.", () -> her.pose(Pose.TALK));
            }
            case HALL -> {
                s.say("Town hall. There's a board inside with jobs on it. They pay, and people nod at you after.", () -> her.pose(Pose.POINT));
                s.say("The other half's faces. People who've gone missing. There's always one or two up. Then the paper goes yellow, and somebody takes it down, and nobody says anything.");
                s.say("I've drawn them all. In case somebody does.", () -> her.pose(Pose.IDLE));
            }
            case DINER -> {
                s.say("Food. Sit. I'm buying, I've got my ladder money.");
                s.say("Here. That's all of you? Good. Eat it while it's hot.", () -> { her.pose(Pose.REACH); give(round, new ItemStack(Items.BAKED_POTATO, 2)); give(round, new ItemStack(Items.COOKED_CHICKEN, 2)); });
                s.say("So. Has anyone told you about the tall ones? No? They will.", () -> her.pose(Pose.TALK));
                s.say("They come at night. Twice as high as a door, and thin, and they don't make a sound. They stand in the wheat and look in at people's windows. And then somebody isn't there in the morning.");
                s.say("They'll all tell you the tall ones are a story. Ask them who they know that went to look, though. Everybody's got one.");
                s.say("Dad doesn't believe in them. Dad believes in clocks.");
            }
            case SITE -> {
                s.say("And that's going to be the picture house. If they ever finish it. They've been about to finish it since I was sixteen.", () -> her.pose(Pose.POINT));
            }
            default -> {}
        }
        return s;
    }

    // ------------------------------------------------------------------
    // Her questions
    // ------------------------------------------------------------------

    /** What she asks, and what she says to each answer. */
    enum Question {
        MISS("What do you miss most? From where you're from.", "The food.", "It's all potatoes here. Sorry.", "Somebody.", "...Yeah. Dad's like that, about lunchtime. He thinks I can't tell.",
                "Knowing what day it is.", "It's Tuesday! No. It isn't. Hang on."),
        FALL("Did it hurt? Falling.", "Yes.", "I thought so. You did a face. I saw it through the big telescope.", "Only at the end.", "Ha! No, sorry. That's awful. Ha.",
                "I was mostly shouting.", "I know! I heard you! I thought it was gulls."),
        SECRET("Can you keep a secret?", "Yes.", "Good. I can't. I'm practising.", "That depends.", "That's what people say who can. I'm going to put you down as a yes.",
                "No.", "At least you said. Most people say yes and then it's all over the bakery."),
        WHERE("If you could go anywhere. Now. Where?", "Home.", "Is it far? ...It's far, isn't it. I'll draw it, if you tell me what it looks like.", "The sea.", "I've never seen it! It's two hundred miles. The furthest I've ever been is Mum's.",
                "Back up.", "Really? After that? ...Yeah. Me too."),
        DARK("Are you scared of the dark?", "A bit.", "Me too. Don't put that about.", "Not any more.", "What happened? No. You don't have to say.",
                "It should be scared of me.", "I'm going to write that down exactly how you said it."),
        BEST("What's the best thing you ever saw?", "The sky, just before we fell.", "I knew it. I knew you'd say something with sky in it.", "A friend, coming back.", "...That's a better one than mine. Mine's an owl.",
                "This town, on the way down.", "This town? It's got a mill and a hole in the road! ...Did it look nice, though? From up there?");
        final String asks;
        final String[] says, then;
        Question(String asks, String... all) {
            this.asks = asks;
            says = new String[all.length / 2];
            then = new String[all.length / 2];
            for (int i = 0; i < says.length; i++) { says[i] = all[i * 2]; then[i] = all[i * 2 + 1]; }
        }
    }

    /** What {@code who} answered her ("Somebody."), or "" if she never asked them. */
    public static String answer(MinecraftServer server, UUID who) { CompoundTag c = RebornData.get(server).answers.get(who); return c == null ? "" : c.getString("answer"); }

    /** At each of the first four stops she turns to one of them she hasn't asked yet (two or more at once in a big party). */
    private static void ask(ServerLevel world, StoryActorEntity her, Stop stop, Runnable then) {
        MinecraftServer server = world.getServer();
        RebornData d = RebornData.get(server);
        List<ServerPlayer> left = with(world, her).stream().filter(p -> Reborn.waitsFor(server, p.getUUID()) && !d.answers.containsKey(p.getUUID()) && p.distanceToSqr(her) < NEAR * NEAR && Dialogue.of(p) == null).toList();
        int stops = Stop.DINER.ordinal() - stop.ordinal() + 1;
        if (left.isEmpty() || stops <= 0) { then.run(); return; }
        ask(server, her, new ArrayList<>(left.subList(0, Math.ceilDiv(left.size(), stops))), then);
    }
    private static void ask(MinecraftServer server, StoryActorEntity her, List<ServerPlayer> of, Runnable then) {
        if (of.isEmpty() || !her.isAlive()) { then.run(); return; }
        ServerPlayer p = of.removeFirst();
        if (p.hasDisconnected() || p.distanceToSqr(her) > NEAR * NEAR) { ask(server, her, of, then); return; }
        RebornData d = RebornData.get(server);
        Question q = Question.values()[d.answers.size() % Question.values().length];
        List<Dialogue.Option> options = new ArrayList<>();
        for (int i = 0; i < q.says.length; i++) {
            int k = i;
            Consumer<Dialogue.Script> say = s -> s.then(() -> {
                CompoundTag c = new CompoundTag();
                c.putString("question", q.name());
                c.putString("answer", q.says[k]);
                d.answers.put(p.getUUID(), c);
                d.setDirty();
            }).say(q.then[k]);
            options.add(Dialogue.option(q.says[i], say));
        }
        her.face(p.position());
        her.pose(Pose.TALK);
        Dialogue.Talk talk = Dialogue.start(p, her, her.speakerName(), her.voice(), new Dialogue.Script().ask("You. One question, I'm asking everybody. " + q.asks, null, options.toArray(Dialogue.Option[]::new)), null);
        ended(server, talk, () -> { her.pose(Pose.IDLE); ask(server, her, of, then); });
    }

    // ------------------------------------------------------------------
    // The console
    // ------------------------------------------------------------------

    /** On to the next stop at once: she is put there, with whoever is walking with her. */
    static String skip(MinecraftServer server) {
        if (Reborn.at(server, Beat.PATCHED)) Reborn.go(server, Beat.TOUR);
        if (!Reborn.at(server, Beat.TOUR)) return "There is no tour now: the story is on \"" + Reborn.beat(server).says + "\".";
        Stop now = next(server);
        if (now == null) return "The tour is over.";
        if (PeterScene.playing()) return PeterScene.skip(server);
        hush();
        done(server, now);
        ServerLevel world = NewWorld.world(server);
        TownPlan plan = FirstTown.plan(world);
        Stop next = next(server);
        BlockPos at = next == null || plan == null ? null : next.at(plan);
        StoryActorEntity her = Lily.actor();
        if (at != null && her != null) {
            Vec3 to = Vec3.atBottomCenterOf(ground(world, at));
            List<ServerPlayer> with = with(world, her);
            her.place(to, 0);
            for (ServerPlayer p : with) Gathering.put(p, world, to.add(1.5, 0, 1.5), to);
            return "Lily is at " + next.name + ".";
        }
        return next == null ? "The tour is over." : "Next is " + next.name + ".";
    }

    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { doing = Doing.NOTHING; way = List.of(); at = waited = stuck = lacking = still = 0; GIVEN_UP.clear(); AFTER.clear(); }
}

package com.jayptucker.heroesevolved.turning;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.cutscene.CutsceneGuard;
import com.jayptucker.heroesevolved.flare.FlareNews;
import com.jayptucker.heroesevolved.flare.FlareNews.Stage;
import com.jayptucker.heroesevolved.flare.FlareWatch;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.outpost.OutpostStructure;
import com.jayptucker.heroesevolved.reborn.Aftermath;
import com.jayptucker.heroesevolved.reborn.Beat;
import com.jayptucker.heroesevolved.reborn.Hammering;
import com.jayptucker.heroesevolved.reborn.KitchenTable;
import com.jayptucker.heroesevolved.reborn.Radios;
import com.jayptucker.heroesevolved.reborn.Reborn;
import com.jayptucker.heroesevolved.reborn.RebornData;
import com.jayptucker.heroesevolved.reborn.TrackerItem;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Pose;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Role;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.story.dialogue.Speech;
import com.jayptucker.heroesevolved.town.Observatory;
import com.jayptucker.heroesevolved.travel.Wanderer;
import com.jayptucker.heroesevolved.village.Shouts;
import com.jayptucker.heroesevolved.village.VillageMemory;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.saveddata.maps.MapDecorationTypes;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Guynorman, alive (the user, December 21, 2026): the neighbour from the Last Day's City Market, as he is in the new world,
 * where nothing fell on him. He keeps the observatory of whichever town with one the players come near first, for good, and
 * is who they go to about the sky and about themselves. He has never met anybody from the old world, so he opens as he
 * always opens, and his own photograph, carried here from the bunker, is what tells him where they are from. His daughter
 * Lily lives with him in the first town ({@code reborn/Lily}); Theresa left him four years ago and lives in another town
 * ({@link Theresa}).
 * <p>
 * What he knows is only what he could: he sees that the sky is wrong and can't say how, until somebody brings him what
 * Noonday kept ({@link FlareWatch}); then he works out how a flare is turned ({@link Masts}, {@link Turning}). Old powers he
 * doesn't know about, and says so. He is a story actor: nobody can hurt him, and he is never saved. While a scene of
 * Volume Two moves him ({@link #lend}) nothing here does.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Neighbour {
    public static final String TAG = HeroesEvolved.MOD_ID + "_neighbour";
    /** His typing blips in the box. */
    public static final int VOICE = 82;
    /** He is there while a player is this near, and leaves at that. */
    private static final double NEAR = 72, FAR = 112;
    /** Where on the observatory's drawing he stands by day (at the map table) and by night (at the telescope). */
    static final int[] DAY = {13, 1, 7}, NIGHT = {10, 5, 15};

    private static @Nullable StoryActorEntity guy;
    private static boolean lent;
    /** The flag of {@link RebornData}: he has marked Noonday on the back of her school report for them. */
    public static final String MARKED = "guy:marked";
    private static int late;
    private static final Set<java.util.UUID> CALLED = new HashSet<>();
    private static final List<Dialogue.Talk> TALKING = new ArrayList<>();

    private Neighbour() {}

    /** Whether {@code id} has spoken to him. */
    public static boolean met(MinecraftServer server, java.util.UUID id) { return TurningData.get(server).met.contains(id); }

    /** {@code id} has been introduced (they sat at his table). */
    public static void meet(MinecraftServer server, java.util.UUID id) { TurningData d = TurningData.get(server); if (d.met.add(id)) d.setDirty(); }

    public static @Nullable StoryActorEntity guynorman() { return guy != null && guy.isAlive() ? guy : null; }
    /** A scene has him now, or gives him back. */
    public static void lend(boolean now) { lent = now; late = 0; }

    // ------------------------------------------------------------------
    // Where he is
    // ------------------------------------------------------------------

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        TALKING.removeIf(t -> t.over() || t.player == null);
        if (!lent) for (Dialogue.Talk t : TALKING) if (t.speaker instanceof StoryActorEntity a) a.face(t.player.position());
        if (server.getTickCount() % 20 != 7) return;
        ServerLevel world = NewWorld.world(server);
        if (world == null || world.players().isEmpty()) { leave(); return; }
        TurningData data = TurningData.get(server);
        if (data.home == null) settle(world, data);
        if (data.home != null && data.town == null) named(world, data);
        // The door at Noonday has shut, and he has gone out to look for her (Volume Two, Chapter One); or he has bolted his own (Chapter Two).
        if (Aftermath.gone(server) && !lent) { leave(); return; }
        if (data.home != null) keep(world, data);
    }

    /** The first town with an observatory that anyone comes near is his. */
    private static void settle(ServerLevel world, TurningData data) {
        for (ServerPlayer p : world.players()) {
            BlockPos bell = p.isSpectator() ? null : Observatory.bell(world, p.blockPosition());
            if (bell != null) VillageMemory.of(world, bell);
        }
        for (VillageMemory.Village v : VillageMemory.all(world)) {
            if (!world.hasChunkAt(v.bell()) || world.players().stream().noneMatch(p -> p.blockPosition().closerThan(v.bell(), v.reach() + 48))) continue;
            Observatory.Dome dome = Observatory.in(world, v.bell());
            if (dome == null) continue;
            data.home = data.hint = dome;
            data.town = v.bell();
            data.setDirty();
            HeroesEvolved.LOGGER.info("Guynorman keeps the observatory of {}", v.name());
            return;
        }
    }

    /** The first town's dome is his before anyone has seen the town ({@code town/FirstTown}): its bell, once somebody comes near it. */
    private static void named(ServerLevel world, TurningData data) {
        BlockPos dome = cell(data, DAY);
        for (ServerPlayer p : world.players()) {
            BlockPos bell = p.isSpectator() || !p.blockPosition().closerThan(dome, 256) ? null : Observatory.bell(world, p.blockPosition());
            if (bell == null || !data.home.equals(Observatory.in(world, bell))) continue;
            VillageMemory.of(world, bell);
            data.town = bell;
            data.setDirty();
            return;
        }
    }

    private static void keep(ServerLevel world, TurningData data) {
        BlockPos day = cell(data, DAY);
        boolean near = world.players().stream().anyMatch(p -> p.blockPosition().closerThan(day, guynorman() == null ? NEAR : FAR));
        if (lent && guynorman() != null) return;
        if (!near || !world.isPositionEntityTicking(day)) { leave(); return; }
        long time = world.getDayTime() % 24_000;
        boolean night = time >= 13_000 && time < 23_000;
        BlockPos post = night ? cell(data, NIGHT) : day;
        if (guynorman() == null) { guy = StoryActorEntity.spawn(world, Role.GUYNORMAN, Vec3.atBottomCenterOf(post), 0, TAG); late = 0; if (guy != null) guy.opensDoors(); }
        if (guy == null) return;
        stand(guy, post, cell(data, night ? new int[] {10, 5, 10} : new int[] {14, 1, 6}));
        call(world, data);
        if (!data.shown.isEmpty()) hang(world);
    }

    /** Once somebody has shown him theirs, his own is on the wall by the map room's door again: the same day, by the same flower stall. */
    static void hang(ServerLevel world) {
        if (TurningData.get(world.getServer()).hung) return;
        BlockPos at = com.jayptucker.heroesevolved.town.FirstTown.marked(world, "photograph").stream().findFirst().orElse(null);
        if (at == null || !world.hasChunkAt(at)) return;
        var kind = world.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.PAINTING_VARIANT)
                .getHolder(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "guynorman_photograph")).orElse(null);
        TurningData.get(world.getServer()).hung = true;
        TurningData.get(world.getServer()).setDirty();
        if (kind == null) return;
        for (net.minecraft.core.Direction out : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            var frame = new net.minecraft.world.entity.decoration.Painting(world, at, out, kind);
            if (frame.survives()) { world.addFreshEntity(frame); return; }
        }
    }

    private static void stand(StoryActorEntity who, BlockPos post, BlockPos look) {
        if (Dialogue.with(who) != null) return;
        Vec3 at = Vec3.atBottomCenterOf(post);
        if (who.position().distanceToSqr(at) < 1) {
            late = 0;
            ServerPlayer near = (ServerPlayer) who.level().getNearestPlayer(who, 6);
            who.face(near != null ? near.position() : Vec3.atCenterOf(look));
            if (who.pose() == Pose.WAVE && who.tickCount % 60 < 20) who.pose(Pose.IDLE);
            return;
        }
        if (who.arrived()) who.walkTo(at, .6);
        // Held up on the stairs too long: he is simply there.
        if (++late > 25) { who.place(at, 0); late = 0; }
    }

    /** Whoever he hasn't met is hailed as they come in at the door, once a visit. */
    private static void call(ServerLevel world, TurningData data) {
        for (ServerPlayer p : world.players()) {
            if (data.met.contains(p.getUUID()) || p.isSpectator() || CALLED.contains(p.getUUID()) || p.distanceToSqr(guy) > 14 * 14 || Dialogue.of(p) != null) continue;
            CALLED.add(p.getUUID());
            guy.pose(Pose.WAVE);
            guy.face(p.position());
            Shouts.talk(world, guy, missing(world.getServer()) ? "Have you seen a girl? Yellow scarf? Yellow boots?" : "Hey! Over here, neighbor!", 80);
            world.playSound(null, guy.blockPosition(), net.minecraft.sounds.SoundEvents.VILLAGER_YES, net.minecraft.sounds.SoundSource.NEUTRAL, .8F, .8F);
        }
    }

    private static BlockPos cell(TurningData data, int[] at) { return data.home.cell(at[0], at[1], at[2]); }

    private static void leave() {
        if (guy != null) { guy.discard(); guy = null; }
    }

    @SubscribeEvent
    public static void stop(ServerStoppingEvent event) { leave(); lent = false; CALLED.clear(); TALKING.clear(); }

    /** What people in a town say when asked who to see about the sky or a power: where he is, or null if there is no observatory to be found. */
    public static @Nullable String directions(ServerLevel level, VillageMemory.Village here) {
        TurningData data = TurningData.get(level.getServer());
        if (data.home == null && data.hint == null) {
            data.hint = Observatory.nearest(level, here.bell());
            if (data.hint == null) return null;
            data.setDirty();
        }
        Observatory.Dome dome = data.home != null ? data.home : data.hint;
        BlockPos at = dome.cell(10, 1, 10);
        if (at.closerThan(here.bell(), here.reach() + 24)) return nextDoor(level.getServer());
        String way = Wanderer.compassFrom(here.bell(), at) + " of here, about " + Math.round(Math.sqrt(at.distSqr(here.bell())) / 50) * 50 + " blocks";
        return data.town != null ? "Guynorman, over in " + VillageMemory.of(level, data.town).name() + ". That's " + way + ". Look for the white dome, "
                + (missing(level.getServer()) || Aftermath.gone(level.getServer()) ? "if he's in. Nobody's had a word out of him lately, and he's never short of one." : "and set aside the afternoon.")
                : "There's a town with an observatory " + way + ". A fellow called Guynorman keeps it. If it's odd, he's drawn a picture of it.";
    }

    /** The same, from somebody in his own town, who sees his door every day. */
    static String nextDoor(MinecraftServer server) {
        if (Aftermath.away(server)) return "Guynorman, at the observatory. Only he isn't in. He went out after his girl with a lamp and no coat, and he hasn't come back.";
        // (They have all had him at their own door since.)
        if (Reborn.from(server, Beat.TAKEN)) return "Guynorman, at the observatory. It would have been. You were here that night. You know who that was, going from door to door.";
        if (Hammering.open(server)) return "Guynorman, at the observatory. The door's been standing open since it went quiet. Nobody's liked to go in.";
        if (Hammering.quiet(server)) return "Guynorman, at the observatory. Only I'd leave him be. He's bolted the door, and he hammers all night. The whole street's lying awake.";
        return missing(server) ? "Guynorman, at the observatory. The white dome. Go gently, will you? His girl's not come home."
                : "Guynorman, at the observatory. The white dome. He'll be delighted. You won't get away inside the hour.";
    }

    // ------------------------------------------------------------------
    // Talking to him
    // ------------------------------------------------------------------

    @SubscribeEvent
    public static void interact(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getTarget() instanceof StoryActorEntity who) || !who.getTags().contains(TAG)) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (event.getHand() == InteractionHand.MAIN_HAND && event.getEntity() instanceof ServerPlayer p && !p.isSpectator()) talk(p, who);
    }

    public static void talk(ServerPlayer p, StoryActorEntity who) {
        if (Dialogue.of(p) != null) return;
        if (lent || Reborn.at(p.server, Beat.HOME)) { waiting(p, who); return; }
        if (Dialogue.with(who) != null) { p.displayClientMessage(Component.literal(who.displayName() + " is talking to someone else."), true); return; }
        who.pose(Pose.IDLE);
        who.face(p.position());
        Dialogue.Script s = new Dialogue.Script();
        new Chat(p).open(s);
        TALKING.add(Dialogue.start(p, who, who.speakerName(), who.voice(), s, () -> { if (who.isAlive()) who.pose(Pose.IDLE); }));
    }

    /** Whether Lily is gone and nobody has told him the rest of it: he can think of nothing else. */
    static boolean missing(MinecraftServer server) { return Reborn.from(server, Beat.CALL) && Reborn.beat(server).before(Beat.AFTER); }

    /** A scene has him, and he is only waiting for the rest of them: what he says to whoever asks. */
    private static void waiting(ServerPlayer p, StoryActorEntity who) {
        if (Dialogue.with(who) != null || CutsceneGuard.watching(p)) return;
        List<String> away = Reborn.missing(p.server);
        String names = Reborn.names(away);
        if (Reborn.at(p.server, Beat.HOME)) { Shouts.talk(p.serverLevel(), who, "In, in, sit anywhere! I've done too much, I always do too much. Is that everybody?", 90); return; }
        Shouts.talk(p.serverLevel(), who, missing(p.server) ? away.isEmpty() ? "Sit down. Please. All of you. I can only say this once." : "Where's " + names + "? I need all of you. Please."
                : away.isEmpty() ? "Sit, sit! I'll start when you're all sat down. I've counted the chairs." : "Where's " + names + "? There's a chair. I've counted the chairs.", 90);
    }

    /** What he says over a radio or a loudspeaker, while the players are busy: words in the chat, like any background line. */
    static void radio(Collection<ServerPlayer> players, String line) {
        Component name = Component.literal("Guynorman (radio)").withStyle(Role.GUYNORMAN.color);
        for (ServerPlayer p : players) Speech.aside(p, name, line);
    }

    /** His photograph of the two of them, from the open pod in the old world's bunker ({@code BunkerLogs.guynormanPhoto}), if {@code p} carries it. */
    static boolean photograph(ServerPlayer p) {
        for (ItemStack s : p.getInventory().items) if (photo(s)) return true;
        return photo(p.getOffhandItem());
    }
    private static boolean photo(ItemStack s) {
        var book = s.get(DataComponents.WRITTEN_BOOK_CONTENT);
        return book != null && book.author().equals("Guynorman") && book.title().raw().equals("A Photograph");
    }

    /** What he makes of each gift, by the power's id: a scientist's guess at how it works and what it wants, not always right. */
    static final Map<String, String> GUESSES = Map.ofEntries(
            Map.entry("regeneration", "You shut a cut on my door hinge before I'd found the plaster. It isn't the healing that interests me, it's the bill. That much new skin is made of something. Eat. Eat like it's a job."),
            Map.entry("flight", "You don't push down on anything. I had a set of scales under you and they never moved. I think you ask the ground to let go, and it does. I'd be very polite to the ground."),
            Map.entry("time_manipulation", "My clocks don't like you. All nine of them, and one's a sundial. I'd guess you don't stop time at all, you step out of it for a bit. So who's minding the shop while you're out?"),
            Map.entry("quake", "Everything's got a note it breaks at. You find it with your feet. Would you mind awfully standing on the mat?"),
            Map.entry("electrokinesis", "You make my hair stand up from over there. You're one half of a battery, and the other half's whatever you point at. Keep away from water. Or don't! Do you know, I've no idea."),
            Map.entry("telekinesis", "You reach for a thing with a hand you haven't got. I think it gets tired like the ones you have. Lift with the knees. Do you have knees, in there?"),
            Map.entry("radiation", "Stand a bit further off. Bit more. Lovely. You're doing what the sun does, only you're doing it in my map room. I'd say you fill up and have to be let out, a little and often. Don't let anyone tell you often."),
            Map.entry("cryokinesis", "You don't make cold. Nobody makes cold, there's no such thing, there's only heat that's gone off somewhere. So where are you putting it? That's the bit I'd lie awake over."),
            Map.entry("telepathy", "Don't. I'm thinking about lunch. ...You already know I'm thinking about lunch. I'd guess it's like a radio: everybody's sending, and nobody but you has a set."),
            Map.entry("sonic_resonance", "Whisper at that glass. Go on. ...Thank you, I'll sweep it up. Sound's only air shoving air. You've got better shoves than most people."),
            Map.entry("superspeed", "I dropped a pencil and you'd handed it back before I heard it land. What I'd like to know is what it's like in there, between ticks. Is it quiet? I bet it's quiet."),
            Map.entry("pyrokinesis", "Fire wants three things: something to burn, something to breathe and something to start it. You're only the third one. So if you ever can't light it, look about for the other two."),
            Map.entry("invisibility", "I can see where you're not. It bends round you, the light, you've got a field on, like the planet has. Smaller. Better manners. Remember that, I may want it later."),
            Map.entry("phasing", "You pick up a hillside and it goes along with it! Stone's slow, that's all. I don't think you're strong. I think you're patient, very quickly."),
            Map.entry("empathic_mimicry", "So you caught it off somebody. Like a cold! And you've still got it. I'd be careful who you stand next to. I'd be careful of standing next to you, if I had anything."),
            Map.entry("matter_assembly", "That was a bucket. It was a bucket a minute ago. So the stuff's still all there and you've only talked it into being something else. It'll want giving back, stuff always does."),
            Map.entry("vibe", "You go still and then you know a thing. I think it's the same shaking everything does, and you've got the ear for it. My father could tell rain by his elbow. It's that, with knobs on."),
            Map.entry("shapeshifting", "Very good. Very good! Now do somebody taller. What I want to know is who you go back to. You'd want a photograph, wouldn't you? In your wallet. In case."),
            Map.entry("hydrokinesis", "You do know you're mostly water? Everybody is. I shouldn't think about that too hard, if I were you. Or me."),
            Map.entry("power_amplification", "You don't do anything at all! You stand there, and everybody else gets better at it. I've known one or two people like that. I married one. I should have said so at the time."),
            Map.entry("power_absorption", "It goes out of them and into you. Does it hurt them? You should find out. I mean it. That's the first thing I'd want to know, before how."),
            Map.entry("aurora", "Oh. Oh, it's you. You're the lights. That's the field, that's the planet's own coat, and you've got hold of it by the collar. Sit down. No, stay up. I'm going to need a much bigger chart."),
            Map.entry("sunborn", "You're warm. You're warm like a wall in August. You eat it, don't you? Sunlight. Goodness. How much can you eat?"));

    /** One conversation with him. */
    private static final class Chat {
        final ServerPlayer p;
        final ServerLevel level;
        final MinecraftServer server;
        final TurningData data;
        final Set<String> asked = new HashSet<>();

        Chat(ServerPlayer p) { this.p = p; level = p.serverLevel(); server = p.server; data = TurningData.get(server); }

        void open(Dialogue.Script s) {
            boolean first = data.met.add(p.getUUID());
            if (first) data.setDirty();
            Stage stage = FlareNews.stage(server);
            if (missing(server) && stage != Stage.HIT) {
                if (first) s.say("I don't know you. Have you come about Lily? Yellow scarf. Yellow boots. She's up to here on me. ...No. No, you're new.");
                menu(s, first ? "I'm Guynorman. I'm sorry. I'd be better company another day. What is it?" : switch (Reborn.beat(server)) {
                    case CALL -> "You came. Come through, come through to the table. Are the others with you?";
                    case FAR -> "Is she with you? ...Where is she? You've seen her. I can see you've seen her.";
                    case NOONDAY, HALL, RUN -> "I thought you were her. On the step. ...Never mind. What do you need?";
                    default -> "Is she with you? ...No. No, it's all right. What do you need?";
                });
                return;
            }
            if (stage == Stage.HIT) s.say(first ? "In! In, in, shut the door! Who are you? Never mind, get away from the window!" : "Get in, shut the door! You walked here in that?");
            else if (first) { stranger(s); return; }
            if (!data.plan && FlareWatch.revealed(server) && FlareWatch.knows(server, p.getUUID())) { menu(s, "You're back! You've gone a bad colour. What did you find?"); return; }
            menu(s, stage == Stage.TURNED ? "There you are! Have you been outside? Have you looked? What can I do for you?"
                    : stage == Stage.HIT ? "Right. We're not dead. I've made a list of things we aren't, and that's top. What do you need?"
                    : data.plan && data.masts.size() >= Masts.NEEDED ? "All three. All three! I can see them from the dome, three green strings going straight up. What is it?"
                    : data.plan ? "Hello, hello. How's it going out there? I've not slept. I've had an idea, though. I've had nine."
                    : "It's you! Come in, mind the wires. What have you brought me?");
        }

        /** As he always opens, and as somebody he has never seen before in his life. */
        private void stranger(Dialogue.Script s) {
            s.say("Hey! Over here, neighbor! Mind the wires, that one's live. Well. It was live.");
            s.ask("I don't know you! I know everybody. Lily says it's a sickness.", null,
                    Dialogue.option("Guynorman?", then -> {
                        then.say("That's me! How did you...? No, go on, how did you do that? I haven't got a badge on.");
                        then.ask("Have we met? We haven't met. I'd have remembered. I'd have drawn you a map of something.", null,
                                Dialogue.option("You look like someone I knew.", a -> {
                                    a.say("Did he talk this much? ...Knew. You said knew. I'm sorry. Sit down a minute.");
                                    menu(a, "I look at the sky for the town. They pay for the lamp oil. If there's something you want to know, I'm the one who'll tell you more of it than you wanted.");
                                }),
                                Dialogue.option("Somebody in the street told me.", a -> menu(a, "Ha! What did they say? No, don't. I look at the sky for the town, they pay for the lamp oil. What did you want to know?")));
                    }),
                    Dialogue.option("Who are you?", then -> menu(then, "Guynorman! Just the one name, it does for both. I look at the sky for the town, and they pay for the lamp oil, and everybody's happy. "
                            + "You've got a look about you, you know. Got-off-at-the-wrong-stop. What can I tell you?")));
        }

        void menu(Dialogue.Script s, String prompt) {
            Stage stage = FlareNews.stage(server);
            boolean missing = missing(server) && stage != Stage.HIT;
            List<Dialogue.Option> options = new ArrayList<>();
            // Volume Two, Chapter One: everyone who fell is in the town, and he hasn't had a look at them yet (reborn/KitchenTable).
            if (KitchenTable.ready(server) && Reborn.waitsFor(server, p.getUUID())) options.add(Dialogue.option(Reborn.cast(server).size() == 1 ? "[Sit down at his table]" : "We're all here.", then ->
                    then.say("Then come through, come through! Kitchen's at the back. Mind the cat, she's busy.", () -> server.execute(() -> KitchenTable.call(server)))));
            // What he gave them, lost: he has another of each.
            if (TrackerItem.lost(p)) options.add(Dialogue.option("We've lost the tracker.", then -> {
                then.say("Have you? No, that's all right. I made two. I always make two of a thing, I know what I'm like.", () -> TrackerItem.give(p));
                menu(then, "Hold it flat, or the needle sticks. Is there anything else? Is there anything at all?");
            }));
            // Out of the ship without her: he is told where they have taken her (reborn/ColdRoom).
            if (Reborn.at(server, Beat.FAR) && Reborn.waitsFor(server, p.getUUID())) options.add(0, Dialogue.option("They've taken her to Noonday.", this::taken));
            // Told over the radio (reborn/RadioCalls): he has it marked for them all the same.
            if (Reborn.from(server, Beat.NOONDAY) && missing && Reborn.waitsFor(server, p.getUUID()) && !RebornData.get(server).flag(MARKED)) options.add(0, Dialogue.option("Where is Noonday?", this::far));
            if (Radios.lost(p)) options.add(Dialogue.option("I've lost the radio.", then -> {
                then.say(missing ? "Here. Have this one. Keep it on. Please keep it on." : "Everybody does. I lose mine and it's screwed to the wall. Here. It's on my channel already.", () -> Radios.give(p));
                menu(then, "What else?");
            }));
            boolean knows = FlareWatch.knows(server, p.getUUID());
            if (!data.plan && knows && stage != Stage.TURNED) options.add(Dialogue.option("Read this. It's from the Bureau.", this::readings));
            if (data.plan && stage != Stage.TURNED) {
                boolean all = data.masts.size() >= Masts.NEEDED;
                if (!all) options.add(Dialogue.option("Which mast is next?", this::next));
                if (!all) topic(options, "How do I turn one round?", then -> {
                    then.say("It wants the electric first. They run on a trickle, listening. Shouting's another matter. There's a socket at the foot of it, a square thing, orange round the edge. Put a cable in that, or a generator, or a battery. Whatever you've got that hums.");
                    then.say("And if you've nothing that hums, there's a crank worked into it. Crouch down and turn. All of you at once, if you've any sense. Your arm will hate you till Thursday.");
                    then.say("Then it's you it wants. Stand by it and use your power. Any power, it isn't fussy, it only wants a shove. The bigger the shove the sooner it's full. I can't do that bit with a crank. I did try.");
                    then.say("And they'll come. A mast that hisses, nobody minds. A mast that stops listening, that they'll notice.");
                });
                if (all) options.add(Dialogue.option("What do we do at Noonday?", this::noonday));
            }
            if (missing) { worried(s, prompt, options); return; }
            if (!data.shown.contains(p.getUUID()) && photograph(p)) options.add(Dialogue.option("[Show him the photograph]", this::picture));
            topic(options, stage == Stage.TURNED || stage == Stage.QUIET ? "How's the sky?" : "What's wrong with the sky?", then -> sky(then, stage));
            var own = PlayerAbilityService.getData(p).assignedPower().filter(e -> e.getValue().isUnlocked());
            topic(options, "What do you make of people with powers?", then -> own.ifPresentOrElse(e -> {
                then.say("People with...? I'd say they were rubbish, if you hadn't just done that in front of me. Do it again. Smaller.");
                then.say(GUESSES.getOrDefault(e.getKey().getPath(), "Well, I've never seen anything like that, and I once saw a goat on a roof. I'd have to have you round for a week."));
                then.say("That's a guess, mind. I'm right about two times in three. The trouble is I don't know which two.");
            }, () -> {
                then.say("I think there's more of them about than there were a month ago. You haven't got one? No? Then you're in good company, there's you and me and nearly everyone.");
                then.say("If you're asking can you get one, I don't know. I'd have thought it was in the blood, somewhere, waiting. Most things in the blood are.");
            }));
            topic(options, "Can someone get an old power back?", then -> {
                then.say("Honestly? I don't know. I'd love to say something clever. I don't know.");
                then.say("But I don't believe things go nowhere. If it went into somebody, then it's in somebody. If it went into the ground, or the sky, then that's where it is, and what's somewhere can be found. That isn't science, that's how I find my keys.");
                then.say("If I ever hear of anything out there that hums when the right person stands next to it, you'll be the first one I tell. And then the baker. He never believes me.");
            });
            if (stage != Stage.HIT) topic(options, "Where am I?", then -> {
                then.say(town() + "! Best town in the valley. There's only the one town in the valley, but still.");
                then.say("An old city? That blew up? No, no. You'd find bits. I've dug this garden for years and the most I ever got was a boot.");
                then.say(data.shown.contains(p.getUUID()) ? "It's not that you're lost, you know. You're exactly where you are. It's only that it's a different where." : "Is that where you're from? You say it like it's a place you've stood in.");
            });
            if (NewWorld.crossed(p)) topic(options, "You're alive.", then -> then.say("I should hope so! I've had the gas bill."));
            topic(options, "Where's Theresa?", then -> {
                then.say(data.metTheresa.contains(p.getUUID()) ? "You've met her! Did she say anything? No, don't tell me. We're divorced. Four years. She said I was married to the sky, and I said that wasn't fair, and then I missed supper to look at a comet."
                        : "Over in the next town. We're divorced. Four years. She said I was married to the sky, and I said that wasn't fair, and then I missed supper to look at a comet.");
                if (data.shown.contains(p.getUUID())) then.say("I wrote to her, after you showed me that. Four pages. I only did gulls on two of them.");
            });
            if (stage != Stage.HIT && Reborn.on(server)) topic(options, "Do you live here alone?", then -> {
                then.say("With Lily! My daughter. She's cleverer than me, don't tell her. She knows. Somebody told her.");
                if (Reborn.from(server, Beat.GIRDERS) && !Reborn.from(server, Beat.CALL)) then.say("You've just missed her. She's out with her notebook. She won't say what for.");
            });
            if (Reborn.on(server) && asked.contains("Do you live here alone?")) topic(options, "There's a draught under that table.", then -> {
                then.say("Is there? It's an old house. There's no downstairs.");
                then.ask("What?", null, Dialogue.option("I didn't say downstairs.", a -> a.say("No. Well. There isn't one. Mind the cat.")));
            });
            options.add(Dialogue.option(asked.isEmpty() ? "Another time." : "That's all. Thank you.", then -> then.say(stage == Stage.HIT ? "After dark! Wait till after dark! And bring something to eat!"
                    : stage == Stage.TURNED ? "Come for supper. I mean it. I can do toast." : "Door's open. The door's always open, the lock's broken. Mind the wires!")));
            s.ask(prompt, null, options.toArray(Dialogue.Option[]::new));
        }

        /** The same, while Lily is gone: what they need for it, and nothing about gulls. */
        private void worried(Dialogue.Script s, String prompt, List<Dialogue.Option> options) {
            topic(options, "Where would she go?", then -> {
                then.say("The mill. The water tower. The quarry, when she thinks I don't know about the quarry. I've been to all of them twice. I've been to the mill three times.");
                then.say("I keep thinking I've only just missed her.");
            });
            topic(options, "What was she looking for?", then -> {
                then.say("I don't know! She had that notebook out for weeks, and I thought, good, she's got a hobby. I said \"that's nice, love\", and I went on about my gulls.");
                then.say("I never asked. I'd have asked anybody else.");
            });
            options.add(Dialogue.option(asked.isEmpty() ? "We're going now." : "We'll bring her home.", then -> then.say("Door's open. I'm leaving it open.")));
            s.ask(prompt, null, options.toArray(Dialogue.Option[]::new));
        }

        /** Somebody has to say it to him. */
        private void taken(Dialogue.Script s) {
            s.say("Taken? But you... you found the ship. You were going to... Did you see her?");
            s.ask("Was she cold? She won't wear the big coat. I've told her about the big coat.", null,
                    Dialogue.option("She was awake. She called out to us.", then -> { then.say("She shouted? Oh, that's good. That's very good. It's when she goes quiet you've got to worry."); far(then); }),
                    Dialogue.option("She put her hand up on the glass.", then -> { then.say("She does that at the dome. When it rains. I'm forever cleaning it. ...I shan't clean it."); far(then); }));
        }
        private void far(Dialogue.Script s) {
            s.say("Noonday. That's the Bureau's. It's all mirrors up there. I put masts up for them, once, till they said I was too interested.");
            OutpostStructure.Site site = com.jayptucker.heroesevolved.reborn.Noonday.site(server);
            if (site != null) {
                BlockPos at = Turning.middle(site);
                s.say("It's " + Wanderer.compassFrom(p.blockPosition(), at) + " of here, about " + Math.round(Math.sqrt(at.distSqr(p.blockPosition())) / 10) * 10 + " blocks. I've put a cross on it. That's the back of her school report. She got a star.");
                s.then(() -> { RebornData.get(server).flag(MARKED, true); ItemStack map = map(level, at, "item.heroesevolved.noonday_map"); if (!p.getInventory().add(map)) p.drop(map, false); });
            }
            s.ask("I ought to come. I ought to be the one. Only if she walks in at that door, and there's nobody here...", null,
                    Dialogue.option("Stay. We'll bring her home.", then -> goes(then, "Yes. Yes, you will. I'll put the big pan on.")),
                    Dialogue.option("Somebody has to be here if she comes.", then -> goes(then, "That's it. That's what I'm for. I'll leave the lamp lit. I'll leave them all lit.")));
        }
        private void goes(Dialogue.Script s, String line) {
            s.say(line, () -> server.execute(() -> Reborn.go(server, Beat.NOONDAY)));
            s.say("Tell her I'm not cross. Tell her that first, before anything. She'll think I'm cross.");
        }

        private void topic(List<Dialogue.Option> options, String question, Consumer<Dialogue.Script> answer) {
            if (!asked.contains(question)) options.add(Dialogue.option(question, then -> { asked.add(question); answer.accept(then); menu(then, missing(server) ? "What else? Anything. Take anything." : "What else? Ask me anything. Ask me about gulls."); }));
        }

        private String town() { return data.town == null ? "Why, home" : VillageMemory.of(level, data.town).name(); }

        private void sky(Dialogue.Script s, Stage stage) {
            switch (stage) {
                case QUIET -> {
                    s.say("Nothing! That's what's so annoying about it. It tore, you know. From there to there, all purple, and things came down out of it. Then it shut, and there isn't a mark on it. I've been over every inch.");
                    s.say("So I draw it. Every night, in case it does it again, and the sun in the mornings, to keep my hand in. That's just a circle.");
                    s.say("I wrote to the survey people about it. Three letters. I had one back, and all it said was weather. They've masts on half the hills round here. That's a great deal of mast, for weather.");
                }
                case SIGNS -> {
                    s.say("Oh, now. The lights, you mean? Aren't they lovely? They shouldn't be here at all. You want to be a thousand miles north for those.");
                    s.say("The planet's got a coat on. A field, like a magnet has, you can't see it. When something hits the coat, it glows. So something's hitting it, and I don't know what.");
                    s.say("Then there's that cut on the sun. I was up at the glass. I heard the bang, and I looked up, and I saw it go in! I've drawn it every day since. My compass swings at noon, my radio hisses, and all my lamps go blue. Those are four readings and I can't make them add up to one thing.");
                    s.say("I wrote to the survey people. Three letters. I had one back, and all it said was weather.");
                    s.say("They've masts on half the hills round here, all sending what they hear to some place they won't put on a map. That's a great deal of mast, for weather. If you ever found yourself in one of their huts with nothing to do but read... well. I'd be interested. That's all I'm saying.");
                }
                case TURNED -> {
                    s.say("It's a sun! It's just a sun! I went to draw it this morning and there was nothing to draw. I drew a circle. I've had it framed.");
                    s.say("I'll tell you what I can't get past, though. They ran it two hundred and eleven times, and every time it came out no. And they were right! They had everything in there but you.");
                }
                case HIT -> {
                    s.say("It's here. That's what's wrong with it. All day, till it goes down, and then again when it comes up.");
                    s.say("But it's still arriving, do you see? It's a river, it isn't a rock. You can still turn a river. It's only harder, with your feet in it.");
                }
                default -> {
                    s.say("It's a flare. That cut's letting go, all of it, all at once, and it's pointed at us. The lights and the hissing, that's only the spray off the front.");
                    s.say(data.plan ? "But a coat can be made thicker. That's what the masts are for. That's what you're for, come to that." : "Somebody's got the government's own papers on it, it was on the radio. If I could only get a proper look at them. Not the radio. The numbers.");
                }
            }
        }

        private void picture(Dialogue.Script s) {
            data.shown.add(p.getUUID());
            data.setDirty();
            s.say("Oh, that's Theresa! That's her mustard cardigan, she's never out of it. That's the flower stall, that was a lovely day, where did you...");
            s.say("No. Hold on. I've got this one. It's there, look, behind you, on the shelf by the door. It's in a frame. It hasn't got a crease in it.");
            s.say("There's writing on the back. \"I'm sorry for what I've done since.\" That's my hand. That's how I do a G. ...I never wrote this.");
            s.ask("Where did you get this?", null,
                    Dialogue.option("From a man with your name. Where I come from.", then -> {
                        then.ask("There's another one. ...What happened to him?", null,
                                Dialogue.option("He lost her. He never stopped trying to undo it.", a -> {
                                    a.say("Lost Theresa. No. ...No, I don't suppose I'd be any good to anyone after that.");
                                    a.say("Did it work? Don't tell me. You'd have led with it.");
                                    after(a);
                                }),
                                Dialogue.option("He was kind to us, the first day we met.", a -> {
                                    a.say("Was he? Good. That's good. I'd hate to think it was only me.");
                                    a.say("You're not saying the rest of it. That's all right. I can see you not saying it.");
                                    after(a);
                                }));
                    }),
                    Dialogue.option("You wouldn't believe me.", then -> {
                        then.say(FlareNews.stage(server) == Stage.QUIET ? "I've a sky that tore and hasn't a mark on it, a box of rocks that fall up and a photograph I haven't taken, with my own writing on it. Try me."
                                : "I've a cut on the sun, a compass that dances and a photograph I haven't taken, with my own writing on it. Try me.");
                        after(then);
                    }));
        }

        private void after(Dialogue.Script s) {
            s.say("So there's another sky, behind that one. And ever since it tore, things have been coming down out of it, and some of them weren't rocks. They were people. ...They were you.");
            s.say("There's men in grey coats round every hole in the ground from here to the coast. I did wonder what a rock had done to deserve it. They're not looking for rocks, are they?");
            s.say("Well, they'll not hear it from me. And I'm going to write to Theresa. Tonight. A proper letter, not about gulls.");
            s.say("Keep it. The picture. He'd want you to have it. I'd want you to have it.");
            menu(s, "Now then. What do you need?");
        }

        private void readings(Dialogue.Script s) {
            data.plan = true;
            data.setDirty();
            if (missing(server)) s.say("Is it about her? ...No. No, give it here. If I stop I'll only look at the door.");
            s.say("Give it here. Sit. Not there, that's the cat's.");
            s.say("...Oh. They knew. They knew the day it started. And here, look, somebody's asked can they tell people. And somebody's written No. Not even a reason. Just No, in pen.");
            s.say("It's a flare. That cut on the sun is letting go, the whole of it, all at once, and we're what's in front of it.");
            s.say("Right. Let me think. I think out loud, you'll have to bear with me, everybody does.");
            s.say("The planet's coat, the field. That's all that's kept the spray off us. If you could make it thicker in one place, and tip it, the thing would slide off. Like a river round a stone. That's what they tried, it's all here. Two hundred and eleven times. Two hundred and eleven times it wasn't strong enough.");
            s.say("But look what they tried it with! Masts! They never ran it with you.");
            s.say("Those masts listen to the sky. Anything that listens can shout, if you turn it round and give it a shove. Three of them, I make it, and then all three at once into the big mirror at Noonday. It's the only thing on the planet that's pointed at the thing.");
            s.say("And I'll tell you who I'd put under that mirror. If one of you can get hold of those lights in the sky, the coat itself, them. And if one of you can drink sunshine, God help us, stand them right beside, for whatever gets through. If you haven't got those, then everybody you have got.");
            for (ServerPlayer mate : server.getPlayerList().getPlayers()) if (FlareWatch.knows(server, mate.getUUID()))
                mate.sendSystemMessage(Component.translatable("story.heroesevolved.turning.plan").withStyle(net.minecraft.ChatFormatting.YELLOW));
            next(s);
        }

        /** Where the nearest relay station with its mast still listening is, and a map to it. */
        private void next(Dialogue.Script s) {
            asked.add("Which mast is next?");
            OutpostStructure.Site site = Masts.nearest(level, p.blockPosition());
            int done = data.masts.size();
            if (site == null) { menu(s, "I can't find another one on any map I've got. Walk a good way out, and ask me again from there."); return; }
            BlockPos foot = Masts.foot(site);
            s.say((done == 0 ? "The nearest one I know of" : done == 1 ? "One done, two to go. The next" : "One more! Just the one! It") + " is " + Wanderer.compassFrom(p.blockPosition(), foot) + " of here, about "
                    + Math.round(Math.sqrt(foot.distSqr(p.blockPosition())) / 10) * 10 + " blocks. I've put a cross on this for you. It's the back of the gas bill, don't lose it.");
            s.then(() -> { ItemStack map = map(level, foot, "item.heroesevolved.mast_map"); if (!p.getInventory().add(map)) p.drop(map, false); });
            menu(s, "What else?");
        }

        private void noonday(Dialogue.Script s) {
            asked.add("What do we do at Noonday?");
            OutpostStructure.Site site = Turning.noonday(level, p.blockPosition());
            s.say("There's a line let into the ground in front of the place, and a ring round it. A noon line. Stand in the ring, all of you, and crouch, and they'll hear you, all three.");
            s.say("Then you hold it. The mirror throws it up, the coat goes thick, the flare comes down on it, and you push. Go in the daylight if you can. Eat first.");
            s.say("The man who wrote No will be there. He's had all this time to think of something else to do, and I don't believe you'll like it.");
            if (site != null) {
                BlockPos at = Turning.middle(site);
                s.say("It's " + Wanderer.compassFrom(p.blockPosition(), at) + " of here, about " + Math.round(Math.sqrt(at.distSqr(p.blockPosition())) / 10) * 10 + " blocks. Here. This one's the back of the water bill.");
                s.then(() -> { ItemStack map = map(level, at, "item.heroesevolved.noonday_map"); if (!p.getInventory().add(map)) p.drop(map, false); });
            }
            menu(s, "I'll be on the radio. I'll be on it the whole time, I should think. You'll be sorry.");
        }
    }

    /** A map with a red cross on {@code at}. */
    public static ItemStack map(ServerLevel level, BlockPos at, String name) {
        ItemStack map = MapItem.create(level, at.getX(), at.getZ(), (byte) 2, true, true);
        MapItem.renderBiomePreviewMap(level, map);
        MapItemSavedData.addTargetDecoration(map, at, "+", MapDecorationTypes.RED_X);
        map.set(DataComponents.ITEM_NAME, Component.translatable(name));
        return map;
    }
}

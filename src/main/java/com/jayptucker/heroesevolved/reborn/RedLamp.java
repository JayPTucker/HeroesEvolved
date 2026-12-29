package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.cutscene.Cutscenes;
import com.jayptucker.heroesevolved.dungeon.Dungeons;
import com.jayptucker.heroesevolved.dungeon.Run;
import com.jayptucker.heroesevolved.dungeon.Tunnel;
import com.jayptucker.heroesevolved.dungeon.TunnelGeometry;
import com.jayptucker.heroesevolved.flare.FlareNews;
import com.jayptucker.heroesevolved.item.Relics;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.story.actor.CivilianEntity;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Pose;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Role;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.story.dialogue.Speech;
import com.jayptucker.heroesevolved.town.FirstTown;
import com.jayptucker.heroesevolved.travel.Wanderer;
import com.jayptucker.heroesevolved.turning.Neighbour;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Hugh and his lamp (docs/the-nine-fourteen.md): all the story asks of the tunnel the 9:14 never came out of.
 * <ul>
 *   <li><b>He is home with the nine</b> ({@link CountedIn}) and out by the town's bell in the daytime. Whoever asks him is told where he dropped the lamp, with a
 *   cross on a map; the tunnel stands from then on, and he has gone to wait at the mouth of it.</li>
 *   <li><b>Nobody gets in there without whoever has Redshift</b> ({@link Team.Quest#TUNNEL}): the end of it is theirs to run.</li>
 *   <li><b>Once the train has come in</b> ({@link NineFifteen}) he stands there with Nell, and gives the lamp to whoever carried her. It is the Red Signal Lamp,
 *   the one there is.</li>
 *   <li>They live in the town after that, and so do the other six off the train, who have all lost the same thirty years.</li>
 * </ul>
 * Where there is no story there is no Hugh: the tunnel always stood, and the lamp is on the ground in it ({@link Tunnel#beaten}).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class RedLamp {
    public static final String TAG = HeroesEvolved.MOD_ID + "_red_lamp";
    static final String FLAGS = "redlamp:";
    /** He has said where it is; the train has come in; the lamp is somebody else's and they have gone home. */
    static final String TOLD = FLAGS + "told", IN = FLAGS + "in", HOME = FLAGS + "home";
    /** They are out in the town from this time of day to that. */
    static final int OUT = 1_500, INDOORS = 11_500;
    private static final double NEAR = 64, FAR = 96;
    /** How far from him whoever has Redshift may be when he turns to them, and how long he waits for them to come out before he asks somebody else to take it. */
    private static final double TURNS = 14;
    private static final int WAITS = 30;

    /** What he says as he hands it over, and when; {@code GIVES} is when it is theirs. */
    record Said(int at, boolean hers, String text) {}
    static final List<Said> HANDS = List.of(
            new Said(10, false, "This was stood on the line, when the dust came down. Somebody'd put it there ever so carefully."),
            new Said(125, false, "It was only ever any good for holding on. You have it."),
            new Said(235, true, "Is there any dinner?"),
            new Said(290, false, "There's a man in town does a very good sandwich."));
    static final int GIVES = 180, DONE = 370;

    enum Where { NOWHERE, TOWN, MOUTH }

    private static @Nullable StoryActorEntity hugh, nell;
    private static final List<CivilianEntity> SIX = new ArrayList<>();
    private static Where where = Where.NOWHERE;
    private static @Nullable List<BlockPos> green;
    /** Ticks since he set off for the tunnel, out of the town: they see him go. */
    private static int goes = -1;
    private static final int GOES = 220;
    /** Handing it over: ticks of it or -1, to whom; and how many seconds he has looked round for them. */
    private static int handing = -1, looked;
    private static @Nullable UUID to;

    private RedLamp() {}

    // ------------------------------------------------------------------
    // How far it has got
    // ------------------------------------------------------------------

    private static RebornData data(MinecraftServer server) { return RebornData.get(server); }
    /** Hugh is home, and not before. */
    static boolean begun(MinecraftServer server) { return Reborn.on(server) && Reborn.beat(server).from(Beat.COUNTED); }
    public static boolean told(MinecraftServer server) { return data(server).flag(TOLD); }
    /** The train has come in, and everybody is off it. */
    public static boolean in(MinecraftServer server) { return data(server).flag(IN); }
    public static boolean home(MinecraftServer server) { return data(server).flag(HOME); }
    /** Whether what is in the tunnel is still the story's: the first time, with Hugh outside it. */
    public static boolean theirs(MinecraftServer server) { return begun(server) && !in(server) && !home(server); }

    /** Nobody finds it before he has said where it is. Where there is no story it always was there. */
    public static boolean stands(MinecraftServer server) { return !Reborn.on(server) || told(server); }
    /** It ought to be there by the time they are. */
    public static boolean wanted(MinecraftServer server) { return Reborn.on(server) && told(server) && !in(server) && !home(server); }

    /** Who may go in: nobody without whoever has Redshift, until the train is in ({@code dungeon/Dungeon.bars}). */
    public static @Nullable Vec3 bars(Run run, ServerPlayer p) {
        MinecraftServer server = run.level.getServer();
        if (!Reborn.on(server) || in(server) || home(server) || Cutscenes.showing(p) || NineFifteen.watching(p)) return null;
        // (What they have begun is theirs to finish, whoever has dropped out of the game since.)
        if (run.room(p.position()) < 0 || p.getX() < run.world(TunnelGeometry.MOUTH, 0, 0).getX() || run.fight() != null || Team.may(server, Team.everyone(server), Team.Quest.TUNNEL)) return null;
        Vec3 at = run.world(TunnelGeometry.DOORSTEP.x, TunnelGeometry.DOORSTEP.y, TunnelGeometry.DOORSTEP.z);
        KeepOut.put(run.level, p, at, -90, Vec3.ZERO);
        run.level.playSound(null, at.x, at.y, at.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.BLOCKS, 1, .5F);
        return at;
    }

    /** The train is in and they are off it: Hugh has the lamp, and {@code winners} are who did it ({@code dungeon/Tunnel}). */
    public static void arrived(Run run, List<ServerPlayer> winners) {
        MinecraftServer server = run.level.getServer();
        if (!theirs(server)) return;
        data(server).flag(TOLD, true);
        data(server).flag(IN, true);
        Reborn.credit(server, winners, Deed.LAMP);
        looked = 0;
        // (There as the film lets go of them, and not a second later.)
        leave();
        where = Where.MOUTH;
        if (run.level == NewWorld.world(server)) mouth(server, run.level, run);
    }

    // ------------------------------------------------------------------
    // Where they are
    // ------------------------------------------------------------------

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        for (StoryActorEntity who : new StoryActorEntity[] {hugh, nell}) {
            Dialogue.Talk talk = who == null || !who.isAlive() ? null : Dialogue.with(who);
            if (talk != null) who.face(talk.player.position());
        }
        if (handing >= 0) hands(server);
        if (goes >= 0) goes++;
        if (server.getTickCount() % 20 != 17) return;
        ServerLevel world = NewWorld.world(server);
        Where now = world == null || world.players().isEmpty() ? Where.NOWHERE : where(server, world);
        if (now != where) { leave(); where = now; }
        if (now == Where.TOWN) town(world);
        if (now == Where.MOUTH) mouth(server, world, Dungeons.run(Tunnel.NAME));
    }

    private static Where where(MinecraftServer server, ServerLevel world) {
        if (!begun(server)) return Where.NOWHERE;
        Run run = Dungeons.run(Tunnel.NAME);
        if (handing >= 0) return Where.MOUTH;
        boolean out = told(server) && !home(server), talks = !gone(hugh) && Dialogue.with(hugh) != null || !gone(nell) && Dialogue.with(nell) != null;
        // Whoever asked him sees him finish, and walk off down the road.
        if (out && where == Where.TOWN && !in(server)) {
            if (!talks && goes < 0 && !gone(hugh)) sets(world);
            if (talks || goes >= 0 && goes < GOES) return Where.TOWN;
        }
        // (They don't go while anybody is still standing there with them.)
        if (out || home(server) && where == Where.MOUTH)
            if (run != null && run.level == world && !NineFifteen.playing() && near(world, run.world(TunnelGeometry.DOORSTEP.x, TunnelGeometry.DOORSTEP.y, TunnelGeometry.DOORSTEP.z), out ? where == Where.MOUTH ? FAR : NEAR : 32)) return Where.MOUTH;
        if (out) return Where.NOWHERE;
        long time = world.getDayTime() % 24_000;
        BlockPos bell = FirstTown.bell(world);
        return bell != null && (talks || time >= OUT && time < INDOORS && FlareNews.stage(server) != FlareNews.Stage.HIT) && world.isPositionEntityTicking(bell)
                && near(world, Vec3.atCenterOf(bell), where == Where.TOWN ? FAR : NEAR) ? Where.TOWN : Where.NOWHERE;
    }
    private static boolean near(ServerLevel world, Vec3 at, double r) { return world.players().stream().anyMatch(p -> p.distanceToSqr(at) < r * r); }

    /** Off to the tunnel, on foot. */
    private static void sets(ServerLevel world) {
        BlockPos door = Dungeons.door(world, Tunnel.NAME);
        if (door == null) return;
        goes = 0;
        Vec3 way = Vec3.atCenterOf(door).subtract(hugh.position()).multiply(1, 0, 1).normalize().scale(26);
        BlockPos at = world.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, BlockPos.containing(hugh.position().add(way)));
        hugh.pose(Pose.IDLE);
        hugh.opensDoors().walkTo(Vec3.atBottomCenterOf(at), .5);
    }

    /** By the bell: him, and once they are home his girl beside him and the other six about the green. */
    private static void town(ServerLevel world) {
        boolean home = home(world.getServer());
        if (green == null) green = round(world, FirstTown.bell(world), 8);
        if (green.size() < 2) return;
        if (gone(hugh)) hugh = StoryActorEntity.spawn(world, Role.HUGH, Vec3.atBottomCenterOf(green.getFirst()), 0, TAG);
        if (home && gone(nell)) nell = StoryActorEntity.spawn(world, Role.NELL, Vec3.atBottomCenterOf(green.get(1)), 0, TAG);
        for (int i = 0; home && i < TunnelGeometry.NELL; i++) {
            if (i == SIX.size() && i + 2 < green.size()) keeps(one(world, i, Vec3.atBottomCenterOf(green.get(i + 2)), world.random.nextInt(360)));
            if (i >= SIX.size()) break;
            CivilianEntity who = SIX.get(i);
            ServerPlayer close = world.getNearestPlayer(who, 7) instanceof ServerPlayer p ? p : null;
            if (close != null) { who.stopWalking(); who.look(close); }
            // They wander off, and look at things, and come back.
            else if (who.arrived() && world.random.nextInt(14) == 0) who.walk(Vec3.atBottomCenterOf(green.get(2 + world.random.nextInt(green.size() - 2))), .4, 1);
        }
        if (goes < 0) looks(world, hugh);
        looks(world, nell);
    }
    /** The {@code i}th of the six, as they were in the carriage. */
    private static @Nullable CivilianEntity one(ServerLevel world, int i, Vec3 at, float yaw) {
        CivilianEntity who = CivilianEntity.create(world, TunnelGeometry.ABOARD.get(i).look());
        if (who == null) return null;
        who.moveTo(at.x, at.y, at.z, yaw, 0);
        who.addTag(TAG);
        who.addTag(TAG + ":" + i);
        return world.addFreshEntity(who) ? who : null;
    }
    private static void keeps(@Nullable CivilianEntity who) { if (who != null) SIX.add(who); }
    private static boolean gone(@Nullable StoryActorEntity who) { return who == null || !who.isAlive(); }
    private static void looks(ServerLevel world, @Nullable StoryActorEntity who) {
        if (!gone(who) && Dialogue.with(who) == null && world.getNearestPlayer(who, 8) instanceof ServerPlayer p) who.face(p.position());
    }

    /** Outside the tunnel: he doesn't look round. With the train in, she is beside him, and he has something to give away. */
    private static void mouth(MinecraftServer server, ServerLevel world, Run run) {
        Vec3 corner = Vec3.atLowerCornerOf(run.corner), dark = NineFifteenGeometry.at(corner, 0, 1.55, 0);
        boolean in = in(server);
        if (gone(hugh)) {
            hugh = StoryActorEntity.spawn(world, Role.HUGH, NineFifteenGeometry.at(corner, NineFifteenGeometry.HUGH, 0, 0), -90, TAG);
            if (hugh == null) return;
            hugh.face(dark);
            if (!in) hugh.pose(Pose.WAITS);
        }
        if (in && gone(nell)) nell = StoryActorEntity.spawn(world, Role.NELL, NineFifteenGeometry.at(corner, NineFifteenGeometry.HUGH - .15, 0, .95), -90, TAG);
        for (int i = SIX.size(); in && i < TunnelGeometry.NELL; i++) {
            NineFifteenGeometry.Comes c = NineFifteenGeometry.SIX.get(i);
            CivilianEntity who = one(world, i, NineFifteenGeometry.at(corner, c.out(), 0, c.aside()), 90);
            if (who == null) break;
            who.look(NineFifteenGeometry.at(corner, NineFifteenGeometry.HUGH, 1.55, 0));
            keeps(who);
        }
        if (!in) { if (Dialogue.with(hugh) == null) { hugh.face(dark); hugh.pose(Pose.WAITS); } return; }
        if (home(server)) { if (handing < 0) { looks(world, hugh); looks(world, nell); } return; }
        if (handing >= 0 || Dialogue.with(hugh) != null) return;
        ServerPlayer p = whose(server, world, hugh.position());
        if (p == null) return;
        to = p.getUUID();
        handing = 0;
        if (Relics.available(server, Relics.Relic.RED_SIGNAL_LAMP)) hugh.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Relics.Relic.RED_SIGNAL_LAMP.item()));
    }
    /** Who it is for: whoever has Redshift, once they are out here with him; and whoever is, if nobody has it or they don't come. */
    private static @Nullable ServerPlayer whose(MinecraftServer server, ServerLevel world, Vec3 at) {
        List<ServerPlayer> here = world.players().stream().filter(p -> p.isAlive() && !p.isSpectator() && p.position().distanceToSqr(at) < TURNS * TURNS && Dialogue.of(p) == null && !Cutscenes.showing(p)).toList();
        if (here.isEmpty()) return null;
        looked++;
        for (ServerPlayer p : here) if (NewPowers.wields(p, NewPowers.REDSHIFT)) return p;
        return looked > WAITS || Team.lacks(Team.everyone(server), Team.Quest.TUNNEL).size() > 0 ? here.getFirst() : null;
    }

    private static void hands(MinecraftServer server) {
        ServerPlayer p = to == null || gone(hugh) ? null : (ServerPlayer) hugh.level().getPlayerByUUID(to);
        // Nobody there to give it to: he keeps hold of it until somebody is.
        if (gone(hugh) || handing < GIVES && (p == null || !p.isAlive() || p.level() != hugh.level() || p.distanceToSqr(hugh) > 32 * 32)) { stops(); return; }
        handing++;
        List<ServerPlayer> round = ((ServerLevel) hugh.level()).players().stream().filter(o -> o.distanceToSqr(hugh) < 32 * 32).toList();
        for (Said s : HANDS) if (s.at == handing) {
            StoryActorEntity who = s.hers ? nell : hugh;
            if (gone(who)) continue;
            Speech.say(who, who.speakerName(), who.voice(), s.text, false, round);
            if (s.hers) who.face(hugh.getEyePosition());
        }
        if (p != null && handing < GIVES + 40) { hugh.face(p.getEyePosition()); if (!gone(nell)) nell.face(p.getEyePosition()); }
        else if (!gone(nell)) hugh.face(nell.getEyePosition());
        if (handing == HANDS.get(1).at - 6) hugh.pose(Pose.GIVES);
        if (handing == GIVES) {
            hugh.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
            gives(server, p);
        }
        if (handing == GIVES + 24) hugh.pose(Pose.IDLE);
        if (handing >= DONE) stops();
    }
    /** It is theirs, and Hugh has nothing left to look after but her. */
    static void gives(MinecraftServer server, ServerPlayer p) {
        ItemStack lamp = Relics.mint(server, Relics.Relic.RED_SIGNAL_LAMP, "Hugh, outside the tunnel");
        if (lamp != null) {
            if (!p.getInventory().add(lamp)) p.drop(lamp, false);
            p.serverLevel().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.LANTERN_PLACE, SoundSource.PLAYERS, 1, .8F);
            p.sendSystemMessage(Component.translatable("reborn.heroesevolved.red_lamp.given").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        }
        data(server).flag(HOME, true);
    }
    private static void stops() {
        handing = -1;
        to = null;
        if (gone(hugh)) return;
        hugh.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        hugh.pose(Pose.IDLE);
    }

    /** {@code n} places round {@code bell} somebody can stand in, none beside another. */
    private static List<BlockPos> round(ServerLevel world, BlockPos bell, int n) {
        List<BlockPos> out = new ArrayList<>();
        for (int r = 3; r <= 12 && out.size() < n; r++) for (int i = 0; i < r * 4 && out.size() < n; i++) {
            double a = Math.PI * 2 * i / (r * 4) + r;
            int x = bell.getX() + (int) Math.round(Math.cos(a) * r), z = bell.getZ() + (int) Math.round(Math.sin(a) * r);
            for (int dy = 1; dy >= -3; dy--) {
                BlockPos at = new BlockPos(x, bell.getY() + dy, z);
                if (!world.getBlockState(at).getCollisionShape(world, at).isEmpty() || !world.getFluidState(at).isEmpty() || !world.getBlockState(at.above()).getCollisionShape(world, at.above()).isEmpty()
                        || !world.getBlockState(at.below()).isFaceSturdy(world, at.below(), Direction.UP) || !world.canSeeSky(at)) continue;
                // (The first two are him and her: side by side.)
                double apart = out.size() == 1 ? 1 : 2.5;
                if (out.stream().allMatch(o -> Math.sqrt(o.distSqr(at)) >= apart) && (out.size() != 1 || out.getFirst().distSqr(at) < 7)) out.add(at);
                break;
            }
        }
        return out;
    }

    /** Whichever of the two {@code who} is, if they are anywhere; and the six. */
    static @Nullable StoryActorEntity actor(Role who) { StoryActorEntity a = who == Role.NELL ? nell : hugh; return gone(a) ? null : a; }
    /** How far into giving it away he is, or -1. */
    static int handing() { return handing; }
    static List<CivilianEntity> others() { return List.copyOf(SIX); }

    /** They are somewhere else from now on. */
    static void leave() {
        for (StoryActorEntity who : new StoryActorEntity[] {hugh, nell}) if (who != null) {
            Dialogue.Talk talk = Dialogue.with(who);
            if (talk != null) Dialogue.end(talk);
            who.discard();
        }
        for (CivilianEntity who : SIX) who.discard();
        hugh = nell = null;
        SIX.clear();
        green = null;
        handing = goes = -1;
        to = null;
    }
    /** For the console: how far he has got; empty before he is home. */
    static String describe(MinecraftServer server) {
        return !begun(server) ? "" : home(server) ? "home, with Nell and the other six" : in(server) ? "outside the tunnel with Nell, and the lamp is Redshift's to be given" : told(server) ? "outside the tunnel, waiting for it to be seen to" : "by the bell, and nobody has asked him about his lamp";
    }
    /** For the console: on by one, whether or not anybody was there for it. */
    static String skip(MinecraftServer server) {
        if (!begun(server)) return "Hugh isn't home yet: go to \"" + Beat.COUNTED.says + "\" first.";
        if (home(server)) return "Hugh and Nell live in the town, by the bell in the daytime, and so do the other six.";
        if (!told(server)) { tells(server); return "Hugh has said where his lamp is, and is on his way there. The tunnel can be found from now on."; }
        Run run = Dungeons.run(Tunnel.NAME);
        if (!in(server)) {
            if (run != null && run.fight() != null) return "Somebody is in there with it: win the tunnel's rooms instead (New world, Bosses).";
            data(server).flag(IN, true);
            leave();
            return "The train is in, and everybody is off it. Hugh is outside the tunnel with the lamp, for whoever has Redshift.";
        }
        ServerPlayer p = Team.everyone(server).stream().filter(o -> NewPowers.wields(o, NewPowers.REDSHIFT)).findFirst().orElse(null);
        if (p == null) return "Nobody here has Redshift. Hugh gives it to whoever comes out to him.";
        gives(server, p);
        return "The lamp is " + p.getGameProfile().getName() + "'s, and Hugh and Nell have gone home.";
    }

    /** For the console, and for a story put back to before it: as if he had said nothing. */
    static void forget(MinecraftServer server) { data(server).unflag(FLAGS); leave(); where = Where.NOWHERE; }

    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { hugh = nell = null; SIX.clear(); green = null; where = Where.NOWHERE; handing = goes = -1; to = null; looked = 0; }
    /** The six are ordinary people to the game, which saves them: a world opened again makes its own. */
    @SubscribeEvent public static void joins(EntityJoinLevelEvent event) {
        if (event.loadedFromDisk() && !event.getLevel().isClientSide() && event.getEntity().getTags().contains(TAG)) event.setCanceled(true);
    }

    // ------------------------------------------------------------------
    // Talking to them
    // ------------------------------------------------------------------

    /** What the six say, in the order they were carried off in. */
    static final List<String> LOST = List.of(
            "Excuse me. What year is it? ...No. No, I've got a dentist's on Thursday.",
            "Is this where you change for the county hospital? ...Then what do you change for?",
            "I've got a return ticket. Do you think they'll still honour it?",
            "Somebody's told me what year it is. So I asked somebody else, and they said the same.",
            "I only shut my eyes for a minute.",
            "My wife's meeting me off it. The nine-fourteen. ...I'll wait here, if it's all the same to you.");
    private static final int[] VOICES = {96, 82, 112, 78, 120, 86};

    @SubscribeEvent
    public static void interact(PlayerInteractEvent.EntityInteract event) {
        if (!event.getTarget().getTags().contains(TAG)) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (event.getHand() != InteractionHand.MAIN_HAND || !(event.getEntity() instanceof ServerPlayer p) || p.isSpectator() || Dialogue.of(p) != null) return;
        if (event.getTarget() instanceof CivilianEntity one) {
            int i = SIX.indexOf(one);
            if (i < 0) return;
            one.stopWalking();
            one.look(p);
            Speech.voice(p, Component.translatable("reborn.heroesevolved.red_lamp.passenger").withStyle(c -> c.withColor(0xC9D6DE)), VOICES[i % VOICES.length], Component.literal(LOST.get(i % LOST.size())), false);
            return;
        }
        if (!(event.getTarget() instanceof StoryActorEntity who) || handing >= 0) return;
        if (goes >= 0) { Speech.say(who, who.speakerName(), who.voice(), "I'm going. I'm going. ...Look both ways.", false, List.of(p)); return; }
        if (Dialogue.with(who) != null) { p.displayClientMessage(Component.translatable("reborn.heroesevolved.red_lamp.busy", who.displayName()), true); return; }
        Dialogue.start(p, who, who.speakerName(), who.voice(), script(p, who.role()), () -> { if (who.isAlive()) who.pose(where == Where.MOUTH && !in(p.server) ? Pose.WAITS : Pose.IDLE); });
    }

    static Dialogue.Script script(ServerPlayer p, Role who) {
        Dialogue.Script s = new Dialogue.Script();
        MinecraftServer server = p.server;
        if (who == Role.NELL) hers(s, p, NewPowers.wields(p, NewPowers.REDSHIFT) ? "You're the fast one." : "Hello. I was on a train.", new HashSet<>());
        else if (home(server) || in(server)) after(s, "Morning. She's had two breakfasts.", new HashSet<>());
        else if (told(server)) outside(s, p, Team.enough(server, Team.everyone(server), Team.Quest.TUNNEL) ? "That's it. That's the one." : "That's it. That's the one. ...Is this all of you? Where's the quick one?", new HashSet<>());
        else before(s, p, "That was a very good sandwich. ...Go on, then. You've been patient.", new HashSet<>());
        return s;
    }

    /** In the town, with the nine of them just home. */
    private static void before(Dialogue.Script s, ServerPlayer p, String prompt, Set<String> asked) {
        List<Dialogue.Option> options = new ArrayList<>();
        Consumer<Dialogue.Script> back = then -> before(then, p, "What else?", asked);
        options.add(Dialogue.option("Where did you drop that lamp?", then -> {
            then.say("There's a tunnel. The railway goes into the hill, and it doesn't come out again. Not any more. It's in there, right down at the end.");
            then.say("I don't want it back. It isn't that. It wants seeing to. It's been lit a long time, and I've been away.");
            then.then(() -> tells(p.server));
            way(then, p, "It's");
            then.say("I'll walk over. You'll find me at the mouth of it. ...If there's one of you that's quick on their feet, bring that one.");
        }));
        topic(options, asked, back, "What does it want doing?", then -> {
            then.say("Oil. Trim the wick. Stand there with it a bit.");
            then.say("There's nothing to it. It's only that somebody has to.");
        });
        topic(options, asked, back, "What was in the sandwich?", then -> {
            then.say("Cheese. He asked me what I wanted on it, and I said cheese, and he said no, besides the cheese.");
            then.say("I'd forgotten there were questions like that.");
        });
        topic(options, asked, back, "How long did he have you?", then ->
                then.say("I never knew, till I saw my own picture up on that board. ...I was a better-looking man."));
        options.add(Dialogue.option("Goodbye.", then -> then.say("Mind how you go. Look both ways.")));
        s.ask(prompt, null, options.toArray(Dialogue.Option[]::new));
    }
    /** He has said where it is: it is there from now on, and so is he. */
    static void tells(MinecraftServer server) { data(server).flag(TOLD, true); }
    /** Which way it is, and a cross on a map for whoever asks. */
    private static void way(Dialogue.Script s, ServerPlayer p, String begins) {
        ServerLevel world = NewWorld.world(p.server);
        BlockPos door = world == null ? null : Dungeons.door(world, Tunnel.NAME);
        if (door == null) { s.say("I can't get my bearings, with that dome there. Give me a minute, and ask me again."); s.then(() -> { if (!in(p.server)) data(p.server).flag(TOLD, false); }); return; }
        long far = Math.round(Math.sqrt(door.distSqr(p.blockPosition())) / 10) * 10;
        s.say(begins + " " + Wanderer.compassFrom(p.blockPosition(), door) + " of here, about " + far + " blocks. I've put a cross on this for you.",
                () -> { ItemStack map = Neighbour.map(world, door, "item.heroesevolved.tunnel_map"); if (!p.getInventory().add(map)) p.drop(map, false); });
    }

    /** At the mouth of it. */
    private static void outside(Dialogue.Script s, ServerPlayer p, String prompt, Set<String> asked) {
        List<Dialogue.Option> options = new ArrayList<>();
        Consumer<Dialogue.Script> back = then -> outside(then, p, "What else?", asked);
        topic(options, asked, back, "What's in there?", then -> {
            then.say("You'd better see it. I never could tell anybody. I told the railway, and they sent a man with a form.");
            then.say("Keep off the lines when they sing. There's holes in the wall. That's what they're for.");
        });
        topic(options, asked, back, "Aren't you coming in?", then -> {
            then.say("No.");
            then.say("I was in there every night, and I could look at it, because I'd done what there was to do that day. I've missed a few days now.");
        });
        topic(options, asked, back, "Who's keeping it lit?", then -> {
            then.say("I've been stood here asking myself that. It holds a night's oil. It ought to have been out years ago.");
            then.say("So you go and have a look at who's got my lamp. And be civil. They've done my job for me.");
        });
        options.add(Dialogue.option("Goodbye.", then -> then.say("Go on. ...I'll be here.")));
        s.ask(prompt, null, options.toArray(Dialogue.Option[]::new));
    }

    /** Both of them home. */
    private static void after(Dialogue.Script s, String prompt, Set<String> asked) {
        List<Dialogue.Option> options = new ArrayList<>();
        Consumer<Dialogue.Script> back = then -> after(then, "What else?", asked);
        topic(options, asked, back, "How is she?", then -> {
            then.say("She's seven. She's still seven. I'd got a list of things I was going to tell her, and she wanted to know where my hair went.");
            then.say("I was thirty-one. I'd only gone out to wave.");
        });
        topic(options, asked, back, "Did you see who had your lamp?", then -> {
            then.say("I went in, after. There was nobody there. The chair was pushed in, and he'd swept up.");
            then.say("I only ever had the seven to look after. I think he'd got everybody he ever knew. ...I left him the oil.");
        });
        topic(options, asked, back, "Don't you want it back?", then -> {
            then.say("I put my hand down for it, of a night. I've had it in that hand more years than I haven't.");
            then.say("And then there's hers.");
        });
        options.add(Dialogue.option("Goodbye.", then -> then.say("Mind how you go. ...No, go on. You're all right. There's nothing due.")));
        s.ask(prompt, null, options.toArray(Dialogue.Option[]::new));
    }
    private static void hers(Dialogue.Script s, ServerPlayer p, String prompt, Set<String> asked) {
        List<Dialogue.Option> options = new ArrayList<>();
        Consumer<Dialogue.Script> back = then -> hers(then, p, "What?", asked);
        topic(options, asked, back, "What was the train like?", then -> {
            then.say("It was going to be late. Dad said he'd wave.");
            then.say(NewPowers.wields(p, NewPowers.REDSHIFT) ? "So I was waving, and then I was upside down on you." : "So I was waving, and then I was upside down on somebody.");
        });
        topic(options, asked, back, "Do you like it here?", then -> {
            then.say("There's no trains. There's a shop, though, and the man in it cried, and then he gave me a bun.");
            then.say("Everybody keeps looking at me and then looking at Dad.");
        });
        topic(options, asked, back, "Your dad kept a light on for you.", then -> then.say("He always does. I don't like the dark."));
        options.add(Dialogue.option("Goodbye.", then -> then.say("Bye. ...You have to wave.", () -> { if (!gone(nell)) nell.pose(Pose.WAVE); })));
        s.ask(prompt, null, options.toArray(Dialogue.Option[]::new));
    }

    /** What Peter has to say about it at his counter ({@link OldPeter}); a map from him too, for whoever has lost theirs or was never there. */
    static void peters(MinecraftServer server, ServerPlayer p, List<Dialogue.Option> options, Set<String> asked, Consumer<Dialogue.Script> back) {
        if (!begun(server)) return;
        if (home(server)) topic(options, asked, back, "Is that Hugh's girl out there?", then -> {
            then.say("Nell. She came in for a bun. Hugh stood behind her with his cap on, and neither of us could say anything, so I did her a bun.");
            then.say("Everybody he used to know has told him she's got his chin. He told them she's had it the whole time.");
        });
        else if (told(server)) topic(options, asked, back, "Where's Hugh gone?", then -> {
            then.say("To stand outside a tunnel. He took a flask. I said, is it going to be long, and he said it had been so far.");
            way(then, p, "He marked it for me. It's");
        });
        else topic(options, asked, back, "Who's that by the bell?", then -> {
            then.say("Hugh. He's had his sandwich. He had it in my doorway, stood up, and he said thank you to the plate.");
            then.say("He's got something on his mind, and he won't tell me what. I'm only the shop. Go and ask him about that lamp of his.");
        });
    }

    private static void topic(List<Dialogue.Option> options, Set<String> asked, Consumer<Dialogue.Script> back, String question, Consumer<Dialogue.Script> answer) {
        if (!asked.contains(question)) options.add(Dialogue.option(question, then -> { asked.add(question); answer.accept(then); back.accept(then); }));
    }
}

package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.cutscene.Cutscene;
import com.jayptucker.heroesevolved.cutscene.Cutscenes;
import com.jayptucker.heroesevolved.cutscene.Rehearsal;
import com.jayptucker.heroesevolved.endgame.LastCut;
import com.jayptucker.heroesevolved.network.GirdersPayload;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Pose;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Role;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.story.dialogue.Speech;
import com.jayptucker.heroesevolved.time.intro.TimeIntroService;
import com.jayptucker.heroesevolved.town.FirstTown;
import com.jayptucker.heroesevolved.town.PictureHouse;
import com.jayptucker.heroesevolved.vibe.Doorway;
import com.jayptucker.heroesevolved.worldwalking.ShopDoor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.reborn.ReunionGeometry.*;

/**
 * Claire comes in at Peter's door (docs/volume-two-chapter-two.md, "The crash site and the reunion"), by either of two ways:
 * <ul>
 *   <li><b>By the hilt.</b> The shop's door stands open near her, wherever they are ({@link ShopDoor}): she goes up to it and looks
 *   through it at an old man's back, and the film begins there. The door is held for as long as that takes.</li>
 *   <li><b>On foot.</b> She comes in with them by the shop's own door, and it begins with the bell over it.</li>
 * </ul>
 * Everybody the story waits for is asked along first ({@link Gathering}); it takes whoever carries the shards, as finding her did.
 * What is said and done, and when, is all in {@link ReunionGeometry}. Skipped by everyone, or switched off, it has happened all the same.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Reunion {
    /** How near her the hilt's door has to stand; how near it everybody is there for it; and how near the middle of the shop. */
    private static final double BY_DOOR = 22, REACH = 26, INDOORS = 9;
    /** She is put before the door if she isn't there after this long, in ticks. */
    private static final int WALKS = 60;

    private enum Doing { NOTHING, AT_DOOR, IN_SHOP, FILM }
    private static Doing doing = Doing.NOTHING;
    private static int since;
    /** Whose door she stands before. */
    private static @Nullable ServerPlayer opener;
    private static @Nullable Scene scene;

    private Reunion() {}

    static final class Scene {
        final ServerLevel world;
        final PictureHouse.Spot shop;
        final @Nullable StoryActorEntity claire, peter;
        final List<ServerPlayer> everyone;
        final Map<UUID, ServerPlayer> watching = new LinkedHashMap<>();
        final boolean show;
        /** Ticks into it: it starts at the bell if they came in on foot. */
        int t;

        Scene(ServerLevel world, PictureHouse.Spot shop, @Nullable StoryActorEntity claire, @Nullable StoryActorEntity peter, List<ServerPlayer> everyone, boolean door, boolean show) {
            this.world = world;
            this.shop = shop;
            this.claire = claire;
            this.peter = peter;
            this.everyone = everyone;
            this.show = show;
            t = (door ? LOOKS : DARK) - 1;
        }
        Vec3 at(Vec3 in) { return shop.at(in.x, in.y, in.z); }
        void sound(Vec3 in, SoundEvent sound, float volume, float pitch) {
            Vec3 at = at(in);
            if (show) everyone.getFirst().playNotifySound(sound, SoundSource.BLOCKS, volume, pitch);
            else world.playSound(null, at.x, at.y, at.z, sound, SoundSource.BLOCKS, volume, pitch);
        }
    }

    // ------------------------------------------------------------------
    // Asked
    // ------------------------------------------------------------------

    /** Whether it is happening, or about to. */
    public static boolean playing() { return doing != Doing.NOTHING; }
    /** Whether {@code p} is watching it now ({@code cutscene/CutsceneGuard}). */
    public static boolean watching(ServerPlayer p) { return scene != null && scene.watching.containsKey(p.getUUID()); }
    /** Ticks into the film, or -1 (tests, previews, the console). */
    public static int ticks() { return scene == null ? -1 : scene.t; }
    /** Whether {@code p}'s door is held open for it: it costs nothing, and its time doesn't run. */
    public static boolean holds(ServerPlayer p) { return opener == p && (doing == Doing.AT_DOOR || doing == Doing.FILM); }

    /** The shop as it is drawn: its first block and how it is turned. Null in a world without one. */
    static @Nullable PictureHouse.Spot spot(ServerLevel world) {
        OldPeter.Shop shop = OldPeter.shop(world);
        var building = shop == null ? null : FirstTown.shop(world);
        if (building == null) return null;
        // Its front looks along -z in the drawing.
        for (Rotation turn : Rotation.values()) {
            if (turn.rotate(Direction.NORTH) != shop.out()) continue;
            BlockPos door = new BlockPos(12, 1, 1).rotate(turn);
            return new PictureHouse.Spot(shop.doorway().subtract(door), turn);
        }
        return null;
    }

    // ------------------------------------------------------------------
    // Getting them there
    // ------------------------------------------------------------------

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (doing == Doing.FILM && scene != null) { if (step(scene)) played(server); return; }
        if (server.getTickCount() % 5 != 4) return;
        ServerLevel world = NewWorld.world(server);
        StoryActorEntity her = ClaireBack.actor();
        if (world == null || her == null || !Reborn.at(server, Beat.CLAIRE) || !OldPeter.here(server) || OldPeter.there(world) == null || spot(world) == null) { if (playing()) over(); return; }
        switch (doing) {
            case NOTHING -> look(world, her);
            case AT_DOOR -> atDoor(world, her);
            case IN_SHOP -> inShop(world, her);
            default -> { }
        }
    }

    private static @Nullable Doorway.End door(ServerLevel world, StoryActorEntity her, ServerPlayer p) {
        List<Doorway.End> ends = ShopDoor.ends(p);
        return ends != null && ends.getFirst().level() == world && ends.getFirst().sill().distanceToSqr(her.position()) < BY_DOOR * BY_DOOR ? ends.getFirst() : null;
    }

    private static void look(ServerLevel world, StoryActorEntity her) {
        MinecraftServer server = world.getServer();
        if (Dialogue.with(her) != null) return;
        for (ServerPlayer p : world.players()) if (door(world, her, p) != null) {
            doing = Doing.AT_DOOR;
            opener = p;
            since = server.getTickCount();
            ClaireBack.lend(true);
            waits(world);
            return;
        }
        OldPeter.Front front = OldPeter.front(server);
        if (front != null && front.inside(world, her.position())) {
            doing = Doing.IN_SHOP;
            since = server.getTickCount();
            ClaireBack.lend(true);
            waits(world);
        }
    }
    /** He is where she will find him: his back to the door, winding string. Whoever is talking to him is done. */
    private static void waits(ServerLevel world) {
        OldPeter.lend(true);
        OldPeter.open(world, true);
        PictureHouse.Spot shop = spot(world);
        Vec3 his = shop.at(HIS.x, HIS.y, HIS.z);
        StoryActorEntity peter = OldPeter.actor();
        if (peter == null) peter = OldPeter.bring(world, BlockPos.containing(his));
        if (peter == null) return;
        Dialogue.Talk talk = Dialogue.with(peter);
        if (talk != null) Dialogue.end(talk);
        if (peter.getVehicle() != null) peter.stopRiding();
        peter.place(his, 0);
        peter.face(shop.at(GOODS.x, GOODS.y, GOODS.z));
        peter.pose(Pose.WINDS);
    }

    private static void atDoor(ServerLevel world, StoryActorEntity her) {
        MinecraftServer server = world.getServer();
        Doorway.End door = opener == null || opener.hasDisconnected() ? null : door(world, her, opener);
        // (It was shut again, or built into: she comes away from it.)
        if (door == null) { over(); return; }
        Vec3 at = ClaireBack.standing(world, door.sill().subtract(door.in().scale(SHORT)));
        if (at == null) at = door.sill().subtract(door.in().scale(SHORT));
        if (her.position().distanceToSqr(at) > .5) {
            if (her.arrived()) her.walkTo(at, .8);
            if (server.getTickCount() - since > WALKS) her.place(at, 0);
        }
        her.meet(door.sill());
        // Whoever has gone on in without her is in the shop: she comes after them, and it begins there.
        List<ServerPlayer> round = Gathering.round(world, her.position(), REACH);
        if (round.isEmpty()) { if (server.getTickCount() - since > WALKS * 2) into(world, her); return; }
        if (!Gathering.here(world, "bell", Team.Quest.CRASH, her.position(), REACH, behind(world, door), her.speakerName(), her.voice(), "There's a door. In the middle of nowhere. I'm not going in there by myself. Are you coming?")) return;
        if (her.position().distanceToSqr(at) > 1) return;
        play(world, her, Gathering.round(world, her.position(), REACH), true);
    }
    /** Room to stand behind her for whoever is brought there. */
    private static List<BlockPos> behind(ServerLevel world, Doorway.End door) {
        List<BlockPos> out = new ArrayList<>();
        for (double back : new double[] {3.4, 4.6, 5.8}) for (int turn : new int[] {0, 24, -24, 44, -44}) {
            Vec3 at = ClaireBack.standing(world, door.sill().subtract(door.in().yRot((float) Math.toRadians(turn)).scale(back)));
            if (at != null) out.add(BlockPos.containing(at));
        }
        return out;
    }
    private static void into(ServerLevel world, StoryActorEntity her) {
        PictureHouse.Spot shop = spot(world);
        doing = Doing.IN_SHOP;
        opener = null;
        since = world.getServer().getTickCount();
        her.place(shop.at(HERS.x, HERS.y, HERS.z), 0);
    }

    private static void inShop(ServerLevel world, StoryActorEntity her) {
        PictureHouse.Spot shop = spot(world);
        Vec3 hers = shop.at(HERS.x, HERS.y, HERS.z), room = shop.at(ROOM.x, 1, ROOM.z);
        if (her.position().distanceToSqr(hers) > .5) {
            if (her.arrived()) her.walkTo(hers, .6);
            if (world.getServer().getTickCount() - since > WALKS) her.place(hers, 0);
        }
        if (OldPeter.actor() != null) her.meet(OldPeter.actor().position());
        if (Gathering.round(world, room, 48).isEmpty()) { over(); return; }
        // (Another place than the wood, so another question: whoever wouldn't come to the one is asked to this at once.)
        if (!Gathering.here(world, "bell_shop", Team.Quest.CRASH, room, INDOORS, List.of(BlockPos.containing(shop.at(9.5, 1, 5.5)), BlockPos.containing(shop.at(8.5, 1, 4.5)), BlockPos.containing(shop.at(8.5, 1, 6.5)),
                BlockPos.containing(shop.at(7.5, 1, 5.5))), her.speakerName(), her.voice(), "We're at the shop. There's an old man in here with his back to us. Are you coming in?")) return;
        play(world, her, Gathering.round(world, room, INDOORS + 2), false);
    }

    // ------------------------------------------------------------------
    // The film
    // ------------------------------------------------------------------

    static void play(ServerLevel world, StoryActorEntity her, List<ServerPlayer> round, boolean door) {
        MinecraftServer server = world.getServer();
        PictureHouse.Spot shop = spot(world);
        if (shop == null || round.isEmpty()) { over(); return; }
        ClaireBack.lend(true);
        waits(world);
        // Whoever carries her scarf comes first: he looks at it.
        List<ServerPlayer> all = new ArrayList<>(round);
        all.sort(java.util.Comparator.comparingInt(p -> scarf(p) ? 0 : 1));
        scene = new Scene(world, shop, her, OldPeter.actor(), all, door, false);
        doing = Doing.FILM;
        her.pose(Pose.IDLE);
        for (ServerPlayer p : all) {
            if (Dialogue.of(p) != null) Dialogue.end(Dialogue.of(p));
            TimeIntroService.suspendPowers(p);
            LastCut.down(p);
            p.closeContainer();
            scene.watching.put(p.getUUID(), p);
        }
        if (!Cutscenes.on(Cutscene.REUNION)) { finish(scene); played(server); return; }
        if (door && opener != null && door(world, her, opener) instanceof Doorway.End end) {
            // Out of the way of what she sees: behind her, whoever stands nearer to it than that.
            List<BlockPos> spots = behind(world, end);
            int i = 0;
            for (ServerPlayer p : all) if (p.position().distanceTo(end.sill()) < SHORT + 2.2 && i < spots.size()) Gathering.put(p, world, Vec3.atBottomCenterOf(spots.get(i++)), end.sill());
        }
        send(scene);
    }
    private static boolean scarf(ServerPlayer p) { return p.getInventory().contains(s -> s.is(ModItems.LILY_SCARF.get())); }

    private static void send(Scene s) {
        List<Integer> people = s.everyone.stream().map(ServerPlayer::getId).toList();
        GirdersPayload film = GirdersPayload.reunion(s.world.getGameTime() + 1 - (s.t + 1), s.shop, s.claire == null ? -1 : s.claire.getId(), s.peter == null ? -1 : s.peter.getId(), people);
        for (ServerPlayer p : s.watching.values()) PacketDistributor.sendToPlayer(p, film);
    }

    /** Everyone where the bell finds them. */
    private static void indoors(Scene s) {
        for (int i = 0; i < s.everyone.size(); i++) {
            ServerPlayer p = s.everyone.get(i);
            if (!s.watching.containsKey(p.getUUID())) continue;
            Gathering.put(p, s.world, s.at(player(i)), s.at(HERS));
        }
        if (s.claire != null) { s.claire.place(s.at(HERS.add(0, 0, -.45)), 0); s.claire.meet(s.at(HIS)); s.claire.pose(Pose.IDLE); }
        if (s.peter != null) { s.peter.place(s.at(HIS), 0); s.peter.face(s.at(GOODS)); }
    }

    private static boolean step(Scene s) {
        s.watching.values().removeIf(p -> p.hasDisconnected() || !p.isAlive() || p.level() != s.world);
        if (s.watching.isEmpty()) { finish(s); return true; }
        int t = ++s.t;
        for (ServerPlayer p : s.watching.values()) { p.fallDistance = 0; LastCut.down(p); }
        if (t == GOES && s.claire != null) s.sound(HERS, SoundEvents.WOOD_STEP, .8F, 1);
        if (t == DARK) indoors(s);
        if (t == BELL) s.sound(HERS, ModSounds.REBORN_BELL.get(), 1, 1);
        if (t == LIGHT && s.claire != null) s.claire.walkTo(s.at(HERS), .4);
        for (Line l : LINES) if (l.at() == t) {
            StoryActorEntity who = l.who() == Who.PETER ? s.peter : s.claire;
            if (who != null) Speech.say(who, who.speakerName(), who.voice(), l.text(), false, s.watching.values());
        }
        if (t == DROPS) s.sound(HIS, SoundEvents.WOOL_FALL, 1, 1.3F);
        if (t == SEES) s.sound(COMES_TO, SoundEvents.ARMOR_EQUIP_LEATHER.value(), .5F, .8F);
        if (s.peter != null) peter(s, s.peter, t);
        if (s.claire != null) claire(s, s.claire, t);
        return t >= END;
    }
    private static void pose(StoryActorEntity who, Pose pose) { if (who.pose() != pose) who.pose(pose); }

    private static void peter(Scene s, StoryActorEntity him, int t) {
        pose(him, t < DROPS ? Pose.WINDS : t < TURNS ? Pose.DROPS : t < ARM.at() ? Pose.IDLE : t < WEEPS ? t < ARM.read() ? Pose.TALK : Pose.IDLE : t < HUG ? Pose.WEEPS : t < PARTS ? Pose.EMBRACE
                : t < TAKES ? Pose.IDLE : t < GONE.at() + 24 ? Pose.TAKES : t < STITCHES.at() ? Pose.REACH : t < STITCHES.read() ? Pose.TAKES : Pose.IDLE);
        if (t == COMES) him.walkTo(s.at(COMES_TO), .34);
        if (t == HUG - 1) him.place(s.at(COMES_TO), 0);
        if (t == PARTS) him.place(s.at(HOLDS), 0);
        if (t < TURNS) him.face(s.at(GOODS));
        else if (t >= PAST && t < SEES || t >= SCARF) him.meet(s.at(player(0)));
        else him.meet(s.at(STEP));
    }
    private static void claire(Scene s, StoryActorEntity her, int t) {
        if (t < DARK) return;
        pose(her, t < NOW.at() ? Pose.IDLE : t < NOW.read() && t < HUG ? Pose.TALK : t < HUG ? Pose.IDLE : t < PARTS ? Pose.IN_ARMS : t < SEES ? Pose.IDLE : t < GONE.at() + 24 ? Pose.GIVES : t < SHOW.at() ? Pose.IDLE
                : t < STITCHES.at() ? Pose.HAND : t < STITCHES.read() ? Pose.GIVES : Pose.IDLE);
        if (t == WEEPS + 6) her.walkTo(s.at(STEP), .5);
        if (t == HUG - 1) her.place(s.at(STEP), 0);
        her.meet(s.at(t >= SCARF ? player(0) : t < COMES ? HIS : COMES_TO));
    }

    /** All that is left of it has happened: she is in his shop, and so are they. */
    private static void finish(Scene s) {
        if (s.t < DARK) indoors(s);
        if (s.claire != null) s.claire.place(s.at(STEP), 0);
        if (s.peter != null) s.peter.place(s.at(COMES_TO), 0);
        s.t = END;
    }
    /** {@code p} skipped it on their screen. */
    public static void skipped(ServerPlayer p) {
        if (scene == null || scene.watching.remove(p.getUUID()) == null) return;
        // (They may have been left in a wood three hundred blocks off, with everybody else in the shop.)
        if (scene.t < DARK) Gathering.put(p, scene.world, scene.at(player(scene.everyone.indexOf(p))), scene.at(HERS));
        Speech.cut(List.of(p));
    }

    private static void played(MinecraftServer server) {
        Scene s = scene;
        ServerPlayer opened = opener;
        over();
        if (opened != null) ShopDoor.shut(opened);
        if (s == null || !Reborn.at(server, Beat.CLAIRE)) return;
        Reborn.credit(server, s.everyone, Deed.BELL);
        Reborn.go(server, Beat.HOME);
    }

    private static void over() {
        doing = Doing.NOTHING;
        scene = null;
        opener = null;
        ClaireBack.lend(false);
        OldPeter.lend(false);
        for (StoryActorEntity who : new StoryActorEntity[] {ClaireBack.actor(), OldPeter.actor()}) if (who != null) who.pose(Pose.IDLE);
    }

    // ------------------------------------------------------------------
    // The console
    // ------------------------------------------------------------------

    /** It is played now for whoever is near her, or in the shop; or, once it plays, it is over at once. */
    static String skip(MinecraftServer server) {
        ServerLevel world = NewWorld.world(server);
        if (world == null || spot(world) == null || !OldPeter.here(server)) return "Peter's shop isn't in this world.";
        if (!Reborn.at(server, Beat.CLAIRE)) return "Claire isn't on her way to him: go to \"" + Beat.CLAIRE.says + "\" first.";
        if (doing == Doing.FILM && scene != null) {
            for (ServerPlayer p : scene.watching.values()) PacketDistributor.sendToPlayer(p, GirdersPayload.STOP);
            Speech.cut(scene.watching.values());
            finish(scene);
            played(server);
            return "It has happened: Claire is home.";
        }
        StoryActorEntity her = ClaireBack.actor();
        List<ServerPlayer> round = her == null ? List.of() : Gathering.round(world, her.position(), 40);
        if (round.isEmpty()) round = Gathering.round(world, spot(world).at(ROOM.x, 1, ROOM.z), INDOORS);
        if (round.isEmpty()) return "Nobody is near Claire, or in the shop.";
        if (her == null) her = ClaireBack.bring(world, spot(world).at(HERS.x, HERS.y, HERS.z), 0);
        if (her == null) return "Claire couldn't be put there.";
        opener = null;
        play(world, her, round, false);
        return "The bell goes over Peter's door.";
    }
    /** Whatever plays of it stops, and it hasn't happened. */
    static void stop() {
        if (scene != null) {
            for (ServerPlayer p : scene.watching.values()) PacketDistributor.sendToPlayer(p, GirdersPayload.STOP);
            Speech.cut(scene.watching.values());
        }
        if (playing()) over();
    }

    /** Shown to one player, for its own sake: from the bell, with a Claire and a Peter of its own. */
    public static final class Showing implements Rehearsal {
        private @Nullable Scene s;
        @Override public @Nullable String refuses(ServerPlayer p) {
            ServerLevel world = NewWorld.world(p.server);
            return world == null || spot(world) == null ? "this world has no first town" : playing() ? "it is happening now" : null;
        }
        @Override public void set(ServerPlayer p) {
            ServerLevel world = NewWorld.world(p.server);
            PictureHouse.Spot shop = spot(world);
            Vec3 at = shop.at(player(0).x, 1, player(0).z);
            Cutscenes.place(p, world, at, Girders.yaw(shop.at(HERS.x, 1, HERS.z).subtract(at)), 0);
        }
        @Override public boolean ready(ServerPlayer p) { ServerLevel world = p.serverLevel(); return spot(world) != null && world.isLoaded(BlockPos.containing(spot(world).at(HIS.x, HIS.y, HIS.z))); }
        @Override public void begin(ServerPlayer p) {
            ServerLevel world = p.serverLevel();
            PictureHouse.Spot shop = spot(world);
            if (shop == null) return;
            // (The two who live there are out for it.)
            OldPeter.away(true);
            ClaireBack.lend(true);
            if (ClaireBack.actor() != null) ClaireBack.actor().setInvisible(true);
            StoryActorEntity her = StoryActorEntity.spawn(world, Role.CLAIRE_FALLEN, shop.at(HERS.x, HERS.y, HERS.z), 0, HeroesEvolved.MOD_ID + "_shown"),
                    him = StoryActorEntity.spawn(world, Role.PETER_OLD, shop.at(HIS.x, HIS.y, HIS.z), 0, HeroesEvolved.MOD_ID + "_shown");
            s = new Scene(world, shop, her, him, List.of(p), false, true);
            s.watching.put(p.getUUID(), p);
            send(s);
        }
        @Override public boolean tick(ServerPlayer p, int t) { return s == null || step(s); }
        @Override public void end(ServerPlayer p) {
            if (s == null) return;
            if (s.claire != null) s.claire.discard();
            if (s.peter != null) s.peter.discard();
            OldPeter.away(false);
            if (ClaireBack.actor() != null) ClaireBack.actor().setInvisible(false);
            ClaireBack.lend(false);
            Speech.cut(List.of(p));
            PacketDistributor.sendToPlayer(p, GirdersPayload.STOP);
            s = null;
        }
    }

    /** Nothing at all hurts whoever is watching. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void harm(LivingIncomingDamageEvent event) {
        if (scene != null && event.getEntity() instanceof ServerPlayer p && watching(p) && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) event.setCanceled(true);
    }

    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { doing = Doing.NOTHING; scene = null; opener = null; since = 0; }
}

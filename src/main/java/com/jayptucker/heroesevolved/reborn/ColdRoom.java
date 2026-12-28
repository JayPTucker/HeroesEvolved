package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.cutscene.Cutscene;
import com.jayptucker.heroesevolved.cutscene.Cutscenes;
import com.jayptucker.heroesevolved.cutscene.Rehearsal;
import com.jayptucker.heroesevolved.dungeon.Dungeons;
import com.jayptucker.heroesevolved.dungeon.EndbornEntity;
import com.jayptucker.heroesevolved.dungeon.EndbornEntity.Act;
import com.jayptucker.heroesevolved.dungeon.EndbornEntity.Kind;
import com.jayptucker.heroesevolved.dungeon.Freighter;
import com.jayptucker.heroesevolved.dungeon.FreighterGeometry;
import com.jayptucker.heroesevolved.dungeon.NavigatorEntity;
import com.jayptucker.heroesevolved.dungeon.Run;
import com.jayptucker.heroesevolved.dungeon.Sealed;
import com.jayptucker.heroesevolved.endgame.LastCut;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.GirdersPayload;
import com.jayptucker.heroesevolved.registry.ModBlocks;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.story.actor.CivilianEntity;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Pose;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Role;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberBlock;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberBlock.Condition;
import com.jayptucker.heroesevolved.story.bunker.PodSleepers;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.story.dialogue.Speech;
import com.jayptucker.heroesevolved.time.intro.TimeIntroService;
import com.jayptucker.heroesevolved.village.Shouts;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.reborn.ShipGeometry.*;

/**
 * The Halcyon Drift's after hold in the story (docs/volume-two-chapter-one.md, "The ending" of the ship): twelve people behind
 * glass along its walls, Lily awake in the furthest, and the Navigator with her back to the door.
 * <ol>
 *   <li>The first time the hold is reached the fight waits ({@link #due}): everyone gathers inside the door, and the film plays
 *   in which Lily is taken, on {@link ShipGeometry}'s beats. Then the Navigator lets go of her wheel.</li>
 *   <li>Beaten ({@link #beaten}), the pods fold away one after another. {@link ShipGeometry#FREED} people can be got out first, by
 *   anybody's hands held on the glass or any power: there are always that many left until they are out, whatever the time.</li>
 *   <li>They are the three survey men, and tell of Noonday ({@link #men}).</li>
 * </ol>
 * The pods are real cryochambers with people in them, put there while the story is here and never part of the ship's own drawing.
 * What has been done to each is flags in {@link RebornData}, so a restart half way through finds it as it was.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class ColdRoom {
    private static final String TAKEN = "ship:taken", GONE_POD = "pod:gone:", FREE_POD = "pod:free:", LILY = HeroesEvolved.MOD_ID + "_lily_cold";
    /** What each of the three men carries, so that one of them saved with the ship is known. */
    static final String MAN = HeroesEvolved.MOD_ID + "_survey_man";
    /** How far from the door's inside somebody counts as at it, and how far from a pod a pair of hands still reaches it. */
    private static final double REACH = 26, HANDS = 2.6;
    /** What a power aimed at the glass is worth, in ticks of hands. */
    private static final int POWER = 40;
    /** Out of the glass, somebody lies this long, and stands this long, before they can talk. */
    private static final int LIES = 70, FINDS_FEET = 60;
    /** The three men, by the order they come out: their names, their looks and the pitch of their voices. */
    static final String[] CALLED = {"Ned", "Arlo", "Wendell"};
    private static final int[] VOICES = {84, 104, 72};

    // ------------------------------------------------------------------ the film

    private static final class Scene {
        final Run run;
        final ServerLevel world;
        final NavigatorEntity keeper;
        final StoryActorEntity lily;
        final EndbornEntity tall;
        final List<ServerPlayer> everyone;
        final Map<UUID, ServerPlayer> watching = new LinkedHashMap<>();
        final boolean show;
        /** Her lamp from the first time still lay there as a showing began: it is put back after it. */
        final boolean lay;
        int t = -1;
        Scene(Run run, NavigatorEntity keeper, StoryActorEntity lily, EndbornEntity tall, List<ServerPlayer> everyone, boolean show, boolean lay) {
            this.run = run; this.world = run.level; this.keeper = keeper; this.lily = lily; this.tall = tall; this.everyone = everyone; this.show = show; this.lay = lay;
        }
        Vec3 at(Vec3 in) { return run.world(in.x, in.y, in.z); }
        void sound(Vec3 in, net.minecraft.sounds.SoundEvent sound, float volume, float pitch) { Vec3 at = at(in); world.playSound(null, at.x, at.y, at.z, sound, SoundSource.HOSTILE, volume, pitch); }
    }
    private static @Nullable NavigatorEntity keeper;
    private static @Nullable Scene scene;
    private static @Nullable StoryActorEntity lily;
    private static Prop.@Nullable Lying lamp;

    private ColdRoom() {}

    private static RebornData data(Run run) { return RebornData.get(run.level.getServer()); }
    private static Vec3 at(Run run, Vec3 in) { return run.world(in.x, in.y, in.z); }
    private static BlockPos cell(Run run, int i) { BlockPos c = podCell(i); return run.world(c.getX(), c.getY(), c.getZ()); }

    /** Whether the Navigator waits for the film before she fights: the first time they come to her. */
    public static boolean due(Run run) { return Reborn.at(run.level.getServer(), Beat.ABOARD) && !data(run).flag(TAKEN); }
    /** The hold has been walked into, and {@code by} is standing at her wheel. */
    public static void begin(Run run, NavigatorEntity by) { keeper = by; keep(run); }

    /** One tick of the hold while she waits. */
    public static void tick(Run run) {
        NavigatorEntity by = keeper;
        if (by == null) return;
        if (scene != null) { if (step(scene)) played(scene); return; }
        // (The console has put the story somewhere else: there is nothing to wait for, nor to ask anybody to, wherever they are.)
        if (!due(run)) { keeper = null; by.waits(false); return; }
        if (run.level.getServer().getTickCount() % 10 != 0) return;
        List<BlockPos> spots = new ArrayList<>();
        for (int i = 0; i < 8; i++) spots.add(BlockPos.containing(at(run, mark(i))));
        Vec3 door = at(run, mark(0));
        if (!Gathering.here(run.level, "glass", Team.Quest.SHIP, door, REACH, spots, Component.translatable("reborn.heroesevolved.ship.name"), 70,
                "The last door on the ship is open, and the others are standing at it. Be there?")) return;
        play(run, by, Gathering.round(run.level, door, REACH), false);
    }

    private static void play(Run run, NavigatorEntity by, List<ServerPlayer> all, boolean show) {
        ServerLevel world = run.level;
        StoryActorEntity her = show ? StoryActorEntity.spawn(world, Role.LILY, at(run, pod(HERS)), podYaw(HERS), HeroesEvolved.MOD_ID + "_shown") : lily(run);
        EndbornEntity tall = ModEntities.ENDBORN.get().create(world);
        if (her == null || tall == null || all.isEmpty()) return;
        her.pose(Pose.SEALED);
        tall.kind(Kind.STRIDER).ofScene().still();
        tall.place(at(run, TALL), 160);
        tall.act(Act.LURK);
        world.addFreshEntity(tall);
        Scene s = scene = new Scene(run, by, her, tall, all, show, away());
        for (int i = 0; i < all.size(); i++) {
            ServerPlayer p = all.get(i);
            TimeIntroService.suspendPowers(p);
            LastCut.down(p);
            p.closeContainer();
            Gathering.put(p, world, s.at(mark(i)), s.at(pod(HERS)).add(0, 1.2, 0));
            s.watching.put(p.getUUID(), p);
        }
        if (!Cutscenes.on(Cutscene.GLASS)) { played(s); return; }
        List<Integer> ids = new ArrayList<>(List.of(by.getId()));
        all.stream().limit(16).forEach(p -> ids.add(p.getId()));
        GirdersPayload film = GirdersPayload.glass(world.getGameTime() + 1, run.corner, her.getId(), tall.getId(), ids);
        for (ServerPlayer p : all) PacketDistributor.sendToPlayer(p, film);
        by.act(Act.WHEEL);
    }

    /** One tick of it. True once it has played out, or nobody is left watching. */
    private static boolean step(Scene s) {
        s.watching.values().removeIf(p -> p.hasDisconnected() || !p.isAlive() || p.level() != s.world);
        if (s.watching.isEmpty() || s.keeper.isRemoved()) return true;
        int t = ++s.t;
        for (ServerPlayer p : s.watching.values()) { p.fallDistance = 0; LastCut.down(p); }
        lily(s, t);
        tall(s, t);
        if (t == NAMES) say(s, s.keeper, navigator(), 62, called(s.everyone), false);
        if (t == WORDS) say(s, s.keeper, navigator(), 62, "That one. Take her to the light.", false);
        if (t == LETS_GO) s.sound(WHEEL, SoundEvents.IRON_DOOR_CLOSE, 1.6F, .45F);
        if (t > LETS_GO + 4 && t <= TURNED) s.keeper.turned(-90 + 180 * smooth(t, LETS_GO + 4, TURNED));
        return t >= END;
    }
    /** She sees them; her hand comes up; and then she is in its arms. (Where those have her is her own game's to draw: {@code entity/client/Carried}.) */
    private static void lily(Scene s, int t) {
        if (t >= GONE) { if (!s.lily.isRemoved()) s.lily.discard(); return; }
        Pose pose = t < HAND ? Pose.SEALED : t < TAKES - 8 ? Pose.HAND_ON_GLASS : t < TAKES ? Pose.STARTLE : Pose.CARRIED;
        if (s.lily.pose() != pose) s.lily.pose(pose);
        if (t == SEES) s.lily.place(s.at(pod(HERS)), podYaw(HERS) + 28);
        if (t == HAND) s.sound(pod(HERS), SoundEvents.GLASS_HIT, 1.2F, .7F);
        if (t == CALLS) say(s, s.lily, s.lily.speakerName(), s.lily.voice(), half(s.everyone.getFirst().getGameProfile().getName()), true);
    }
    private static void tall(Scene s, int t) {
        if (t == LIFTS_HAND + 8) { s.tall.act(Act.NONE); s.tall.walks(s.at(TAKER), .8); }
        if (t == OPENS_GLASS) { s.tall.place(s.at(TAKER), 180); s.tall.act(Act.CRADLE); }
        if (t == OPENS_GLASS + 9) glass(s, true);
        if (t == TAKES && !s.show) data(s.run).flag(TAKEN, true);
        // It turns out into the room with her, and folds.
        if (t > TAKES + 14 && t <= FOLDS - 4) s.tall.turned(180 - 118 * smooth(t, TAKES + 14, FOLDS - 4));
        if (t == FOLDS) s.tall.away();
        if (t == GONE - 6 + 7) s.sound(LAMP_FROM, SoundEvents.LANTERN_FALL, 1.4F, .9F);
    }
    /** Her pod open, or whole again (only on the screens of whoever a showing is for). */
    private static void glass(Scene s, boolean open) {
        BlockPos base = cell(s.run, HERS);
        Sealed.working(() -> CryoChamberBlock.setOpen(s.world, base, open));
        s.sound(pod(HERS), SoundEvents.IRON_DOOR_OPEN, 1, .6F);
        s.world.sendParticles(ParticleTypes.CLOUD, base.getX() + .5, base.getY() + 1, base.getZ() + 1, 22, .35, .7, .3, .02);
    }
    private static void say(Scene s, net.minecraft.world.entity.Entity who, Component name, int voice, String line, boolean shout) { Speech.say(who, name, voice, line, shout, s.watching.values()); }
    private static Component navigator() { return Component.translatable("entity.heroesevolved.navigator").withStyle(c -> c.withColor(0xB56CFF)); }
    /** Everybody's names, one after another. */
    static String called(List<ServerPlayer> all) { return String.join(". ", all.stream().map(p -> p.getGameProfile().getName()).distinct().limit(12).toList()) + "."; }
    /** As much of a name as she gets out. */
    static String half(String name) { return name.substring(0, name.offsetByCodePoints(0, (name.codePointCount(0, name.length()) + 1) / 2)) + "—"; }

    /** Off every screen, also of those who skipped it: theirs goes on drawing her lamp by the film's clock, and once it is over the real one lies there. */
    private static void off(Scene s) { for (ServerPlayer p : s.everyone) if (!p.hasDisconnected() && p.level() == s.world) PacketDistributor.sendToPlayer(p, GirdersPayload.STOP); }

    /** It has played, or been skipped by everyone, or is switched off: she is gone, and the Navigator is on them. */
    private static void played(Scene s) {
        scene = null;
        off(s);
        if (!s.lily.isRemoved()) s.lily.discard();
        if (!s.tall.isRemoved() && !s.tall.leaving()) s.tall.discard();
        if (s.show) { if (s.lay) lamp(s.run); return; }
        // Everybody left in the middle of it, before it took her: none of it has happened.
        if (s.watching.isEmpty() && s.t < TAKES && s.everyone.stream().noneMatch(p -> p.isAlive() && p.level() == s.world)) return;
        data(s.run).flag(TAKEN, true);
        lily = null;
        keep(s.run);
        lamp(s.run);
        s.keeper.turned(90);
        s.keeper.waits(false);
        for (ServerPlayer p : s.run.inside()) p.sendSystemMessage(Component.translatable("reborn.heroesevolved.ship.turns").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
    }
    /** The hold is empty again, or she is beaten. */
    public static void stop(Run run) {
        Scene s = scene;
        if (s != null && !s.show) { off(s); s.watching.clear(); s.everyone.clear(); played(s); }
        keeper = null;
    }
    /** The pods, for the console and the tests. */
    static String glass(Run run) {
        RebornData d = data(run);
        return "out " + freed(d) + " of " + FREED + ", still behind glass " + left(d) + ", hands on " + ON.values().stream().map(h -> h.p.getGameProfile().getName() + ": " + h.pod).toList()
                + ", warmed " + WARMED.entrySet().stream().map(e -> e.getKey() + ": " + Math.round(e.getValue()[0])).toList() + (won(run) ? "" : ", and she isn't beaten");
    }
    public static String describe() { return scene != null ? "the film of Lily being taken, tick " + scene.t : "waiting for everyone, with Lily behind the glass"; }

    /**
     * Whether {@code p} can do True Blue ({@code combo/TrueBlue}) before the Power Level it takes: in this hold while the Navigator
     * is on them, the first time, and wherever they like once they have beaten her in the story.
     */
    public static boolean teaches(ServerPlayer p) {
        MinecraftServer server = p.server;
        if (server == null || !Reborn.on(server)) return false;
        return asks(p) || Reborn.from(server, Beat.GLASS) && Reborn.did(p, Deed.NAVIGATOR);
    }
    /** Whether the story asks it of {@code p} where they stand: a wall only that tears is in the way, or she is on them in her hold. */
    public static boolean asks(ServerPlayer p) {
        MinecraftServer server = p.server;
        if (server == null || !Reborn.on(server)) return false;
        if (QuestWalls.teaches(p)) return true;
        if (!Reborn.at(server, Beat.ABOARD) || scene != null || !taken(server)) return false;
        Run run = Dungeons.run(Freighter.NAME);
        return run != null && run.level == p.level() && run.room(p.position()) == FreighterGeometry.AFTER;
    }

    static boolean playing() { return scene != null; }
    /** Whether she has been taken from behind it: the film is over, or was switched off. */
    static boolean taken() { Run run = Dungeons.run(Freighter.NAME); return run != null && data(run).flag(TAKEN); }
    public static boolean watching(ServerPlayer p) { return scene != null && scene.watching.containsKey(p.getUUID()); }
    public static void skipped(ServerPlayer p) { if (scene != null) scene.watching.remove(p.getUUID()); }

    // ------------------------------------------------------------------ what stands along the walls

    /** The lamp that rolled out of her hand lies where it stopped: only once the film is over, which draws its own all the way there. */
    private static void lamp(Run run) {
        if (scene != null || lamp != null && !lamp.isRemoved()) return;
        Vec3 at = at(run, LAMP_TO);
        // (A lantern is all in the lower half of its block, and this one lies on its side.)
        var turn = lies();
        var low = turn.transform(new org.joml.Vector3f(0, .22F, 0));
        if (run.level.isPositionEntityTicking(BlockPos.containing(at))) lamp = Prop.drop(run.level, ShipGeometry.lamp(LAMP_STOPS).add(Vec3.atLowerCornerOf(run.corner)).add(low.x, low.y, low.z), Blocks.LANTERN.defaultBlockState(), turn);
    }
    /** Takes it away again; whether there was one. */
    private static boolean away() {
        boolean lay = lamp != null && !lamp.isRemoved();
        if (lay) lamp.discard();
        lamp = null;
        return lay;
    }
    /** Lily behind hers, awake, or null while that chunk is asleep. */
    private static @Nullable StoryActorEntity lily(Run run) {
        if (lily != null && !lily.isRemoved()) return lily;
        Vec3 at = at(run, pod(HERS));
        if (!run.level.isPositionEntityTicking(BlockPos.containing(at))) return null;
        lily = StoryActorEntity.spawn(run.level, Role.LILY, at, podYaw(HERS), LILY);
        if (lily != null) lily.pose(Pose.SEALED);
        return lily;
    }

    /** Whether the story has anybody in this hold now, and it can be got to. */
    private static boolean cold(Run run) {
        MinecraftServer server = run.level.getServer();
        return Reborn.on(server) && (Reborn.at(server, Beat.ABOARD) || Reborn.at(server, Beat.GLASS)) && run.open() >= FreighterGeometry.AFTER;
    }

    /** Every second while the story is at the ship: each pod as it should be, with whoever is in it. */
    static void keep(Run run) {
        if (!cold(run)) return;
        RebornData d = data(run);
        ServerLevel world = run.level;
        for (int i = 0; i < PODS; i++) {
            BlockPos base = cell(run, i);
            if (!world.isLoaded(base) || !world.areEntitiesLoaded(ChunkPos.asLong(base))) continue;
            BlockState there = world.getBlockState(base);
            boolean stands = there.getBlock() instanceof CryoChamberBlock;
            if (d.flag(GONE_POD + i)) { if (stands) take(world, base); empty(world, base); continue; }
            boolean open = d.flag(FREE_POD + i) || i == HERS && d.flag(TAKEN);
            if (!stands) {
                BlockState pod = ModBlocks.CRYOCHAMBER.get().defaultBlockState().setValue(CryoChamberBlock.FACING, podFacing(i)).setValue(CryoChamberBlock.OPEN, open)
                        .setValue(CryoChamberBlock.CONDITION, open || i == HERS ? Condition.SOUND : Condition.FROSTED);
                Sealed.working(() -> {
                    world.setBlock(base, pod.setValue(CryoChamberBlock.HALF, DoubleBlockHalf.LOWER), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                    world.setBlock(base.above(), pod.setValue(CryoChamberBlock.HALF, DoubleBlockHalf.UPPER), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                });
            } else if (there.getValue(CryoChamberBlock.OPEN) != open && (scene == null || i != HERS)) Sealed.working(() -> CryoChamberBlock.setOpen(world, base, open));
            if (open) { empty(world, base); continue; }
            if (i == HERS) { if (scene == null) lily(run); continue; }
            if (PodSleepers.occupied(world, base)) continue;
            // (Whoever is still behind it when the first three are out is one of the others.)
            CivilianEntity who = CivilianEntity.create(world, (i * 7 + 5) % CivilianEntity.CROWD);
            if (who == null) continue;
            sleep(who, base, podYaw(i));
            world.addFreshEntity(who);
        }
        if (d.flag(TAKEN)) lamp(run);
    }
    private static void sleep(CivilianEntity who, BlockPos base, float yaw) {
        who.setNoAi(true);
        who.addTag(PodSleepers.TAG);
        Vec3 at = Vec3.atBottomCenterOf(base);
        who.moveTo(at.x, at.y, at.z, yaw, 0);
        who.setYHeadRot(yaw);
        who.setYBodyRot(yaw);
    }
    private static void empty(ServerLevel world, BlockPos base) { PodSleepers.in(world, base).forEach(net.minecraft.world.entity.Entity::discard); }
    private static void take(ServerLevel world, BlockPos base) {
        Sealed.working(() -> {
            world.setBlock(base.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            world.setBlock(base, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        });
    }

    // ------------------------------------------------------------------ getting them out

    /** The Navigator is down. */
    public static void beaten(Run run) {
        if (!Reborn.at(run.level.getServer(), Beat.ABOARD)) return;
        data(run).flag(TAKEN, true);
        Reborn.go(run.level.getServer(), Beat.GLASS);
        since = 0;
        keep(run);
    }

    /** Ticks since the folding began, in this sitting. */
    private static int since;
    /** How long each pod has had hands on it, and when it last did. */
    private static final Map<Integer, float[]> WARMED = new HashMap<>();
    /** Whose hands are on which. */
    private static final Map<UUID, Hands> ON = new HashMap<>();
    private record Hands(ServerPlayer p, int pod) {}
    private static boolean held(int pod) { return ON.values().stream().anyMatch(h -> h.pod == pod); }
    /** The men who are out, in order, and for how long. */
    private static final List<CivilianEntity> MEN = new ArrayList<>();
    private static final List<Integer> OUT_FOR = new ArrayList<>();
    private static Dialogue.@Nullable Talk talk;

    /** Whether they have her already, so that her bag can't be heard from here. */
    static boolean taken(MinecraftServer server) { return RebornData.get(server).flag(TAKEN); }
    /** Whether the Navigator is beaten. (Not {@code Run.cleared}: there is one more room behind hers, and nobody has to go into it.) */
    private static boolean won(Run run) { return run.open() > FreighterGeometry.AFTER; }
    static int freed(RebornData d) { int n = 0; for (int i = 0; i < PODS; i++) if (d.flag(FREE_POD + i)) n++; return n; }
    /** The pods somebody is still behind. */
    static List<Integer> left(RebornData d) {
        List<Integer> out = new ArrayList<>();
        // Down both walls from the door.
        for (int n = 0; n < A_SIDE; n++) for (int i : new int[] {n, n + A_SIDE}) if (i != HERS && !d.flag(GONE_POD + i) && !d.flag(FREE_POD + i)) out.add(i);
        return out;
    }

    /** Every tick after the fight, from the ship's own ({@link Ship}). */
    static void after(Run run) {
        MinecraftServer server = run.level.getServer();
        RebornData d = data(run);
        if (Reborn.from(server, Beat.FAR)) {
            // What was still standing when the men had said what they know goes too, and then the hold is only a hold.
            if (d.flag(TAKEN) && won(run) && !left(d).isEmpty()) fold(run, d);
            return;
        }
        if (!Reborn.at(server, Beat.GLASS) || !won(run)) { if (!MEN.isEmpty()) home(); return; }
        hands(run, d);
        fold(run, d);
        men(run, d);
    }

    private static void hands(Run run, RebornData d) {
        ServerLevel world = run.level;
        for (UUID id : List.copyOf(ON.keySet())) {
            int i = ON.get(id).pod;
            ServerPlayer p = ON.get(id).p;
            if (p.isRemoved() || !p.isAlive() || p.level() != world || !left(d).contains(i) || p.position().distanceTo(at(run, before(i, .9))) > HANDS
                    || p.getLookAngle().dot(at(run, pod(i)).add(0, 1.2, 0).subtract(p.getEyePosition()).normalize()) < .45) {
                ON.remove(id);
                ArmPosePayload.clear(p);
                continue;
            }
            if (world.getGameTime() % 20 == 0) ArmPosePayload.show(p, ArmPose.RB_TOUCH_BOTH, 30);
            warm(run, d, i, 1);
        }
        // Left alone, the frost comes back.
        WARMED.entrySet().removeIf(e -> {
            if (held(e.getKey())) return false;
            float[] w = e.getValue();
            w[0] -= .25F;
            if (w[0] < HANDS_ON / 2F && w[1] != 0) { w[1] = 0; Sealed.working(() -> CryoChamberBlock.setCondition(world, cell(run, e.getKey()), Condition.FROSTED)); }
            return w[0] <= 0;
        });
    }
    /** Pod {@code i} is {@code by} ticks of hands warmer. */
    private static void warm(Run run, RebornData d, int i, float by) {
        if (freed(d) >= FREED || !left(d).contains(i)) return;
        ServerLevel world = run.level;
        BlockPos base = cell(run, i);
        float[] w = WARMED.computeIfAbsent(i, k -> new float[2]);
        float was = w[0];
        w[0] += by;
        Vec3 glass = at(run, before(i, .5)).add(0, 1.1, 0);
        if ((int) was / 9 != (int) w[0] / 9) {
            world.playSound(null, base, SoundEvents.GLASS_HIT, SoundSource.BLOCKS, .8F, .7F + .5F * w[0] / HANDS_ON);
            world.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SNOW_BLOCK.defaultBlockState()), glass.x, glass.y, glass.z, 6, .3, .5, .05, 0);
        }
        if (w[0] >= HANDS_ON / 2F && w[1] == 0) {
            w[1] = 1;
            Sealed.working(() -> CryoChamberBlock.setCondition(world, base, Condition.SOUND));
            // Through the clear glass, a face at last: one of the three.
            for (var who : PodSleepers.in(world, base)) if (who instanceof CivilianEntity c) c.look(CivilianEntity.SURVEY + freed(d));
        }
        if (w[0] < HANDS_ON) return;
        WARMED.remove(i);
        out(run, d, i);
    }

    /** The glass opens, and one of the men falls out of it. */
    private static void out(Run run, RebornData d, int i) {
        ServerLevel world = run.level;
        BlockPos base = cell(run, i);
        int n = freed(d);
        d.flag(FREE_POD + i, true);
        empty(world, base);
        Sealed.working(() -> { CryoChamberBlock.setCondition(world, base, Condition.SOUND); CryoChamberBlock.setOpen(world, base, true); });
        world.playSound(null, base, SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 1, .6F);
        world.playSound(null, base, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, .6F, 1.4F);
        Vec3 at = at(run, before(i, 1.4));
        world.sendParticles(ParticleTypes.CLOUD, at.x, at.y + .9, at.z, 26, .4, .6, .4, .02);
        CivilianEntity man = man(run, n, at, podYaw(i));
        if (man != null) { man.setPose(net.minecraft.world.entity.Pose.SLEEPING); Shouts.talk(world, man, "*coughing*", 50); }
        for (ServerPlayer p : run.inside()) p.displayClientMessage(Component.translatable(n + 1 < FREED ? "reborn.heroesevolved.ship.out" : "reborn.heroesevolved.ship.out.last", n + 1, FREED).withStyle(ChatFormatting.AQUA), true);
    }
    private static @Nullable CivilianEntity man(Run run, int n, Vec3 at, float yaw) {
        CivilianEntity man = CivilianEntity.create(run.level, CivilianEntity.SURVEY + n);
        if (man == null) return null;
        man.addTag(MAN);
        man.moveTo(at.x, at.y, at.z, yaw, 0);
        man.setYHeadRot(yaw);
        man.setYBodyRot(yaw);
        if (!run.level.addFreshEntity(man)) return null;
        MEN.add(man);
        OUT_FOR.add(0);
        return man;
    }

    /** One after another, down both walls: never the last of those they need, and never one with hands on it. */
    private static void fold(Run run, RebornData d) {
        since++;
        if (since < GOES_FIRST || (since - GOES_FIRST) % GOES_EVERY != 0) return;
        List<Integer> left = left(d);
        if (left.size() <= FREED - freed(d)) return;
        for (int i : left) {
            if (held(i) || WARMED.containsKey(i)) continue;
            ServerLevel world = run.level;
            BlockPos base = cell(run, i);
            Vec3 at = Vec3.atBottomCenterOf(base);
            if (world.isLoaded(base) && !(world.getBlockState(base).getBlock() instanceof CryoChamberBlock)) { d.flag(GONE_POD + i, true); continue; }
            if (!world.isLoaded(base)) return;
            d.flag(GONE_POD + i, true);
            com.jayptucker.heroesevolved.network.SetPiecePayload.sendSeeded(world, com.jayptucker.heroesevolved.styles.Piece.POD_FOLDS, at, at.add(Vec3.atLowerCornerOf(podFacing(i).getNormal())), 1, null, 0, i);
            world.playSound(null, base, SoundEvents.ENDERMAN_TELEPORT, SoundSource.BLOCKS, 1.1F, .45F);
            empty(world, base);
            take(world, base);
            return;
        }
    }

    /** The three of them, up on their feet, and what they know. */
    private static void men(Run run, RebornData d) {
        int out = freed(d);
        ServerLevel world = run.level;
        for (int i = MEN.size() - 1; i >= 0; i--) if (MEN.get(i).isRemoved()) { MEN.remove(i); OUT_FOR.remove(i); }
        // (Out before the world was last shut: they are sitting where they fell.)
        if (MEN.size() < out && world.getGameTime() % 20 == 0) {
            int n = MEN.size();
            for (int i = 0, k = 0; i < PODS; i++) if (d.flag(FREE_POD + i) && k++ == n) { man(run, n, at(run, before(i, 1.4)), podYaw(i)); break; }
        }
        for (int i = 0; i < MEN.size(); i++) {
            CivilianEntity m = MEN.get(i);
            int age = OUT_FOR.get(i) + 1;
            OUT_FOR.set(i, age);
            if (age == LIES) { m.setPose(net.minecraft.world.entity.Pose.STANDING); Shouts.talk(world, m, switch (i) { case 0 -> "Is it still spring?"; case 1 -> "I can feel my feet. I don't want to, but I can."; default -> "My mother is going to kill me."; }, 70); }
            if (age > LIES && talk == null && world.getNearestPlayer(m, 14) instanceof ServerPlayer p) m.look(p);
        }
        if (out < FREED || MEN.size() < FREED || talk != null || OUT_FOR.stream().anyMatch(a -> a < LIES + FINDS_FEET)) return;
        // Together, out in the open by the last glass: where he fell out, he stood up in the face of whoever had opened it.
        if (meet == null) {
            meet = meeting(run, d);
            for (int i = 0; i < FREED; i++) MEN.get(i).walk(at(run, meet.add(1.35 * (i - 1), 0, 0)), .5, 0);
            meetsBy = world.getGameTime() + 120;
        }
        if (world.getGameTime() % 10 != 0 || world.getGameTime() < meetsBy && !MEN.stream().allMatch(CivilianEntity::arrived)) return;
        Vec3 middle = at(run, meet);
        List<ServerPlayer> near = Gathering.round(world, middle, 12);
        near.removeIf(p -> Dialogue.of(p) != null);
        if (near.isEmpty()) return;
        ServerPlayer lead = near.getFirst();
        talk = Dialogue.group(lead, near, MEN.getLast(), Component.literal(CALLED[2]), VOICES[2], noonday(world.getServer(), lead), null);
        Dialogue.Talk now = talk;
        Tour.ended(world.getServer(), now, () -> { talk = null; if (!now.broken()) done(run, lead); });
    }

    /** Where the three of them gather, in the ship's own numbers, and the level's tick they begin by, there or not. */
    private static @Nullable Vec3 meet;
    private static long meetsBy;
    private static Vec3 meeting(Run run, RebornData d) {
        Vec3 last = MEN.getLast().position();
        int pod = 0;
        for (int i = 0; i < PODS; i++) if (d.flag(FREE_POD + i) && at(run, pod(i)).distanceTo(last) < at(run, pod(pod)).distanceTo(last)) pod = i;
        for (double out = 3.6; ; out += .9) {
            Vec3 there = before(pod, out), now = at(run, there);
            if (out > 6 || run.level.players().stream().noneMatch(p -> Math.abs(p.getX() - now.x) + Math.abs(p.getZ() - now.z) < 2.6)) return there;
        }
    }

    /** What the three of them have to say. They went behind the glass in the spring: they don't know what is coming either. */
    static Dialogue.Script noonday(MinecraftServer server, ServerPlayer lead) {
        Dialogue.Script s = new Dialogue.Script();
        s.say("Three of us went out with a map and a lamp each, looking for the noise. We found it. That was the spring.");
        s.by(() -> man(0), Component.literal(CALLED[0]), VOICES[0]);
        s.say("It sang to us. That's the last thing I've got. It sounded like my sister.");
        s.then(() -> beep(lead));
        s.narrate(Component.translatable("reborn.heroesevolved.ship.beeps", lead.getDisplayName()));
        s.by(() -> man(1), Component.literal(CALLED[1]), VOICES[1]);
        s.say("Give that here. ...That's miles off. That's north of the bend, up on the... Wen. Look at this.");
        s.by(() -> man(2), Component.literal(CALLED[2]), VOICES[2]);
        s.say("That's Noonday. That's where we work. What do they want with a girl at Noonday?");
        s.ask("It's all mirrors up there. Mirrors, and forms.", null,
                Dialogue.option("Can you get us in?", then -> {
                    then.say("I can do better. That's my pass. It'll open anything I was ever allowed to clean.");
                    pass(then, lead);
                }),
                Dialogue.option("What's in there?", then -> {
                    then.say("Mirrors. A tower. A man with a very good chair. And there's one room there with a lock on it, right at the bottom.");
                    then.say("If I had something to hide, that's where. Here. My pass.");
                    pass(then, lead);
                }));
        return s;
    }
    private static void pass(Dialogue.Script s, ServerPlayer lead) {
        s.then(() -> {
            // (Told it twice, they have it already.)
            if (lead.getInventory().contains(i -> i.is(ModItems.SURVEY_PASS.get()))) return;
            ItemStack pass = new ItemStack(ModItems.SURVEY_PASS.get());
            if (!lead.getInventory().add(pass)) lead.drop(pass, false);
            lead.playNotifySound(SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, .6F, 1.2F);
        });
        s.say("One room with a lock on it, right at the bottom. We never once saw anybody go in. Somebody still changes the bulbs.");
        s.by(() -> man(0), Component.literal(CALLED[0]), VOICES[0]);
        s.say("Go and get her. We can find the door. It's the big hole at the front.");
    }
    private static @Nullable CivilianEntity man(int n) { return n < MEN.size() ? MEN.get(n) : null; }
    private static void beep(ServerPlayer p) { p.serverLevel().playSound(null, p.getX(), p.getY() + 1, p.getZ(), ModSounds.REBORN_BEEP.get(), SoundSource.PLAYERS, .9F, .8F); }

    private static void done(Run run, @Nullable ServerPlayer lead) {
        MinecraftServer server = run.level.getServer();
        // They go out by the way she was torn open, and are home by dark (town/TownTalk).
        for (int i = 0; i < MEN.size(); i++) { MEN.get(i).stopLooking(); MEN.get(i).walk(at(run, new Vec3(60, 3, 10.5 + i)), .62, 2); }
        leaving = 20 * 40;
        Reborn.go(server, Beat.FAR);
        Reborn.credit(server, Deed.GLASS);
    }
    private static int leaving;
    /** The three of them on their way out: gone as soon as nobody can see them go, or after a while. */
    static void leave(ServerLevel world) {
        if (MEN.isEmpty() || !Reborn.from(world.getServer(), Beat.FAR)) return;
        if (--leaving <= 0 || world.players().stream().noneMatch(p -> MEN.stream().anyMatch(m -> p.distanceToSqr(m) < 26 * 26))) home();
    }
    /** The three of them are never read back from a save: {@link #men} has them sitting there again if they are still needed, and otherwise they went home. */
    @SubscribeEvent
    public static void stray(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent event) {
        if (event.loadedFromDisk() && !event.getLevel().isClientSide() && event.getEntity().getTags().contains(MAN)) event.setCanceled(true);
    }
    private static void home() { MEN.forEach(net.minecraft.world.entity.Entity::discard); MEN.clear(); OUT_FOR.clear(); meet = null; }

    /** A hand on a pod of the ship's is a hand on the glass: nobody climbs into one. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void touch(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getLevel().getBlockState(event.getPos()).getBlock() instanceof CryoChamberBlock) || !(event.getEntity() instanceof ServerPlayer p)) return;
        Run run = Dungeons.run(Freighter.NAME);
        if (run == null || run.level != p.level() || run.room(Vec3.atCenterOf(event.getPos())) != FreighterGeometry.AFTER) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        int i = which(run, event.getPos());
        if (event.getHand() != InteractionHand.MAIN_HAND || i < 0 || p.isSpectator()) return;
        RebornData d = data(run);
        if (!Reborn.at(p.server, Beat.GLASS) || !left(d).contains(i)) return;
        if (freed(d) >= FREED) return;
        if (ON.put(p.getUUID(), new Hands(p, i)) == null) p.displayClientMessage(Component.translatable("reborn.heroesevolved.ship.hands"), true);
    }
    private static int which(Run run, BlockPos at) {
        for (int i = 0; i < PODS; i++) { BlockPos c = cell(run, i); if (c.equals(at) || c.above().equals(at)) return i; }
        return -1;
    }
    /** {@code p} has used a power: on the glass in front of them, it is worth a good while of hands. Asked from {@code AbilityRanks.used}. */
    public static void power(ServerPlayer p) {
        Run run = Dungeons.run(Freighter.NAME);
        if (run == null || run.level != p.level() || !Reborn.at(p.server, Beat.GLASS) || run.room(p.position()) != FreighterGeometry.AFTER) return;
        if (!(p.pick(12, 1, false) instanceof BlockHitResult hit)) return;
        int i = which(run, hit.getBlockPos());
        if (i >= 0) warm(run, data(run), i, POWER);
    }

    // ------------------------------------------------------------------ the console

    /** Whatever the hold is at the moment, done with. */
    static String skip(MinecraftServer server) {
        Run run = Dungeons.run(Freighter.NAME);
        if (run == null) return "The freighter isn't standing yet.";
        if (scene != null) { Scene s = scene; s.t = END; played(s); return "The film is over: Lily is gone, and the Navigator is loose."; }
        if (Reborn.at(server, Beat.ABOARD)) { beaten(run); return "The Navigator counts as beaten for the story: the pods begin to fold away."; }
        if (!Reborn.at(server, Beat.GLASS)) return "Nothing is going on in the cold room.";
        if (talk != null) { Tour.forget(talk); Dialogue.end(talk); talk = null; }
        RebornData d = data(run);
        List<ServerPlayer> there = run.inside();
        for (int i : left(d)) if (freed(d) < FREED) d.flag(FREE_POD + i, true); else d.flag(GONE_POD + i, true);
        keep(run);
        if (!there.isEmpty()) { ItemStack pass = new ItemStack(ModItems.SURVEY_PASS.get()); if (!there.getFirst().getInventory().add(pass)) there.getFirst().drop(pass, false); }
        done(run, null);
        return "The three survey men are out, and have said what they know.";
    }
    /** The hold as it should be at {@code beat}. */
    static void to(MinecraftServer server, Beat beat) {
        Run run = Dungeons.run(Freighter.NAME);
        if (talk != null) { Tour.forget(talk); Dialogue.end(talk); talk = null; }
        if (scene != null) { Scene s = scene; s.t = -1; off(s); s.watching.clear(); s.everyone.clear(); played(s); }
        clear();
        RebornData d = RebornData.get(server);
        if (beat.before(Beat.GLASS)) d.flag(TAKEN, false);
        if (beat.before(Beat.FAR)) for (int i = 0; i < PODS; i++) { d.flag(GONE_POD + i, false); d.flag(FREE_POD + i, false); }
        if (run != null) {
            for (int i = 0; i < PODS; i++) { BlockPos base = cell(run, i); if (run.level.isLoaded(base) && run.level.getBlockState(base).getBlock() instanceof CryoChamberBlock) { empty(run.level, base); take(run.level, base); } }
            keep(run);
        }
    }
    private static void clear() {
        home();
        if (lily != null) { lily.discard(); lily = null; }
        away();
        WARMED.clear();
        ON.clear();
        since = 0;
    }

    /** The film for one player, for its own sake: the pods are only up while it plays, and nobody is fought after. */
    public static final class Showing implements Rehearsal {
        private @Nullable Scene s;
        private @Nullable NavigatorEntity by;
        private final List<BlockPos> put = new ArrayList<>();
        @Override public @Nullable String refuses(ServerPlayer p) {
            Run run = Dungeons.run(Freighter.NAME);
            return run == null ? "the freighter isn't standing yet: go near her once" : scene != null || run.fight() != null || cold(run) ? "somebody is fighting in the ship, or the story is in that hold now" : null;
        }
        @Override public BlockPos where(ServerPlayer p) { return cell(Dungeons.run(Freighter.NAME), HERS); }
        @Override public void set(ServerPlayer p) {
            Run run = Dungeons.run(Freighter.NAME);
            if (run == null) return;
            Vec3 at = at(run, mark(0));
            Cutscenes.place(p, run.level, at, -90, 0);
            Dungeons.rightly(p, at);
        }
        @Override public boolean ready(ServerPlayer p) { Run run = Dungeons.run(Freighter.NAME); return run != null && run.level.isPositionEntityTicking(cell(run, HERS)); }
        @Override public void begin(ServerPlayer p) {
            Run run = Dungeons.run(Freighter.NAME);
            if (run == null) return;
            for (int i = 0; i < PODS; i++) {
                BlockPos base = cell(run, i);
                if (!run.level.getBlockState(base).isAir()) continue;
                put.add(base);
                BlockState pod = ModBlocks.CRYOCHAMBER.get().defaultBlockState().setValue(CryoChamberBlock.FACING, podFacing(i)).setValue(CryoChamberBlock.CONDITION, i == HERS ? Condition.SOUND : Condition.FROSTED);
                Sealed.working(() -> {
                    run.level.setBlock(base, pod, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                    run.level.setBlock(base.above(), pod.setValue(CryoChamberBlock.HALF, DoubleBlockHalf.UPPER), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                });
                CivilianEntity who = i == HERS ? null : CivilianEntity.create(run.level, (i * 7 + 5) % CivilianEntity.CROWD);
                if (who != null) { sleep(who, base, podYaw(i)); run.level.addFreshEntity(who); }
            }
            by = NavigatorEntity.actor(run, at(run, WHEEL));
            if (by == null) return;
            play(run, by, new ArrayList<>(List.of(p)), true);
            s = scene;
        }
        @Override public boolean tick(ServerPlayer p, int t) { return s == null || step(s); }
        @Override public void end(ServerPlayer p) {
            if (s != null && scene == s) played(s);
            s = null;
            if (by != null) by.discard();
            Run run = Dungeons.run(Freighter.NAME);
            if (run != null) for (BlockPos base : put) { empty(run.level, base); take(run.level, base); }
            put.clear();
            PacketDistributor.sendToPlayer(p, GirdersPayload.STOP);
        }
    }

    /** Nothing at all hurts whoever is watching. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void harm(LivingIncomingDamageEvent event) {
        if (scene != null && event.getEntity() instanceof ServerPlayer p && watching(p) && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) event.setCanceled(true);
    }

    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { scene = null; keeper = null; talk = null; lily = null; lamp = null; since = leaving = 0; WARMED.clear(); ON.clear(); MEN.clear(); OUT_FOR.clear(); meet = null; }
}

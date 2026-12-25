package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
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
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Pose;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Role;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.time.intro.TimeIntroService;
import com.jayptucker.heroesevolved.town.FirstTown;
import com.jayptucker.heroesevolved.town.LabWall;
import com.jayptucker.heroesevolved.town.PictureHouse;
import com.jayptucker.heroesevolved.turning.Neighbour;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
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

import static com.jayptucker.heroesevolved.reborn.BeamGeometry.*;

/**
 * The tracker (docs/volume-two-chapter-one.md, "The tracker: Aurora and Sunborn wake together"). He has called, and they are
 * all round his kitchen table again. He owns up to what is in the lining of her bag and puts the tracker down between them;
 * two of them reach for it at once, and what has been under their skin since the crater goes off through his wall
 * ({@link BeamGeometry}). Then he holds it out to them.
 * <ul>
 *   <li>The two are whoever Aurora and Sunborn sleep in, or have woken in. Without both it doesn't begin ({@link Team}). Only if
 *   an admin lets them through, or starts it, whoever stands nearest takes the other part, and nothing wakes in them.</li>
 *   <li>Broken off before it goes off, nothing has happened, and it is told again once they are all back. After that it has.</li>
 *   <li>The wall stays blown out until they have gone, and then a tarpaulin hangs over it ({@code town/LabWall}).</li>
 * </ul>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class TrackerScene {
    static final double REACH_IN = 6.5;
    /** The hole gets its tarpaulin once nobody is this near, or this many ticks after. */
    private static final double SEEN = 40;
    private static final int LEFT_OPEN = 20 * 60 * 4;
    static final String HOLE = "tracker:hole";

    private enum Doing { NOTHING, WAITING, TALKING, FILM }
    private static Doing doing = Doing.NOTHING;
    private static @Nullable Scene scene;
    private static Dialogue.@Nullable Talk talk;
    private static Prop.@Nullable Thing tracker, clock;
    private static int since, opened;

    private TrackerScene() {}

    static final class Scene {
        final ServerLevel world;
        final PictureHouse.Spot lab;
        final @Nullable StoryActorEntity guy, peter;
        /** Aurora's hand and Sunborn's: the same player twice, where there is only one. */
        final ServerPlayer left, right;
        final List<ServerPlayer> everyone;
        final Map<UUID, ServerPlayer> watching = new LinkedHashMap<>();
        final boolean show;
        int t = -1;
        boolean off;

        Scene(ServerLevel world, PictureHouse.Spot lab, @Nullable StoryActorEntity guy, @Nullable StoryActorEntity peter, ServerPlayer left, ServerPlayer right, List<ServerPlayer> everyone, boolean show) {
            this.world = world;
            this.lab = lab;
            this.guy = guy;
            this.peter = peter;
            this.left = left;
            this.right = right;
            this.everyone = everyone;
            this.show = show;
        }
        Vec3 at(Vec3 in) { return lab.at(in.x, in.y, in.z); }
        /** Where {@code p} stands for it. */
        Vec3 place(ServerPlayer p) {
            if (left == right && p == left) return new Vec3(HANDS.x, LEFT.y, LEFT.z);
            return p == left ? LEFT : p == right ? RIGHT : watcher(everyone.indexOf(p) - 2);
        }
        void sound(Vec3 in, SoundEvent sound, float volume, float pitch) {
            Vec3 at = at(in);
            if (show) left.playNotifySound(sound, SoundSource.BLOCKS, volume, pitch);
            else world.playSound(null, at.x, at.y, at.z, sound, SoundSource.BLOCKS, volume, pitch);
        }
    }

    // ------------------------------------------------------------------
    // Asked
    // ------------------------------------------------------------------

    public static boolean playing() { return doing != Doing.NOTHING; }
    /** Whether {@code p} is watching it now ({@code cutscene/CutsceneGuard}). */
    public static boolean watching(ServerPlayer p) { return scene != null && scene.watching.containsKey(p.getUUID()); }
    /** Ticks into the film, or -1 (tests, previews, the console). */
    public static int ticks() { return scene == null ? -1 : scene.t; }

    static @Nullable PictureHouse.Spot lab(ServerLevel world) {
        var home = com.jayptucker.heroesevolved.turning.TurningData.get(world.getServer()).home;
        return FirstTown.plan(world) == null || home == null ? null : new PictureHouse.Spot(home.origin(), home.turn());
    }

    /** Whoever {@code power} sleeps in, else whoever has it, among {@code round}. */
    static @Nullable ServerPlayer whose(List<ServerPlayer> round, ResourceLocation power) {
        for (ServerPlayer p : round) if (power.getPath().equals(AwakeningService.dormantPower(p))) return p;
        for (ServerPlayer p : round) if (NewPowers.wields(p, power)) return p;
        return null;
    }
    /** The two who reach: Aurora's first. Never null for a round of anybody. */
    static ServerPlayer[] two(List<ServerPlayer> round) {
        ServerPlayer aurora = whose(round, NewPowers.AURORA), sunborn = whose(round, NewPowers.SUNBORN);
        if (aurora == null) { ServerPlayer s = sunborn; aurora = round.stream().filter(p -> p != s).findFirst().orElse(round.getFirst()); }
        if (sunborn == null) { ServerPlayer a = aurora; sunborn = round.stream().filter(p -> p != a).findFirst().orElse(a); }
        return new ServerPlayer[] {aurora, sunborn};
    }

    // ------------------------------------------------------------------
    // Getting them there
    // ------------------------------------------------------------------

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (doing == Doing.FILM && scene != null) { if (step(scene)) played(server); return; }
        if (server.getTickCount() % 10 != 8) return;
        ServerLevel world = NewWorld.world(server);
        if (world == null) return;
        patch(world);
        if (doing == Doing.TALKING) return;
        boolean due = Reborn.at(server, Beat.CALL) && lab(world) != null;
        if (!due) { if (doing == Doing.WAITING) over(); return; }
        stirs(server);
        if (doing == Doing.NOTHING) {
            // He stops what he was doing once the first of them is in the house.
            Vec3 table = KitchenTable.at(world, "table_middle", 0);
            if (table == null || Neighbour.guynorman() == null || world.players().stream().noneMatch(p -> Gathering.near(p, world, table, 14))) return;
            doing = Doing.WAITING;
            since = server.getTickCount();
            Neighbour.lend(true);
            Neighbour.guynorman().walkTo(at(world, HIS), .7);
            return;
        }
        gather(world);
    }

    private static Vec3 at(ServerLevel world, Vec3 in) { return lab(world).at(in.x, in.y, in.z); }

    /** From his call on it doesn't go out in the two of them. */
    private static void stirs(MinecraftServer server) {
        if (server.getTickCount() % Stirring.AGAIN != 8) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) if (p.level().dimension() == NewWorld.WORLD && Reborn.waitsFor(server, p.getUUID())) Stirring.show(p, Stirring.When.CALL);
    }

    private static void gather(ServerLevel world) {
        MinecraftServer server = world.getServer();
        StoryActorEntity guy = Neighbour.guynorman();
        Vec3 table = KitchenTable.at(world, "table_middle", 0);
        if (guy == null || table == null) { over(); return; }
        Vec3 his = at(world, HIS);
        if (guy.position().distanceToSqr(his) > 1.2) {
            if (guy.arrived() || guy.getNavigation().isDone()) guy.walkTo(his, .7);
            if (server.getTickCount() - since > 20 * 15) guy.place(his, 0);
        } else guy.face(table);
        peter(world);
        if (!Gathering.here(world, "tracker", Team.Quest.TABLE, table.subtract(0, 1, 0), REACH_IN, FirstTown.marked(world, "table_player"), guy.speakerName(), guy.voice(),
                "It's Guynorman. The others are here, at the table. Will you come? Please?")) return;
        List<ServerPlayer> round = Gathering.round(world, table.subtract(0, 1, 0), REACH_IN + 2);
        if (round.isEmpty() || guy.position().distanceToSqr(his) > 1.2 || round.stream().anyMatch(p -> Dialogue.of(p) != null)
                || !Team.may(server, round, Team.Quest.TABLE)) return;
        doing = Doing.TALKING;
        ServerPlayer lead = two(round)[0];
        talk = Dialogue.group(lead, round, guy, guy.speakerName(), guy.voice(), before(world, guy, lead), null);
        talk.again(() -> Reborn.at(server, Beat.CALL));
        Dialogue.Talk now = talk;
        Tour.ended(server, now, () -> {
            talk = null;
            if (now.broken() || !Reborn.at(server, Beat.CALL)) { away(); doing = Doing.WAITING; since = server.getTickCount(); return; }
            List<ServerPlayer> still = Gathering.round(world, table.subtract(0, 1, 0), REACH_IN + 3);
            // (One of the two walked out while he was talking.)
            if (!Team.may(server, still, Team.Quest.TABLE)) { away(); doing = Doing.WAITING; since = server.getTickCount(); return; }
            play(world, still);
        });
    }

    /** He shut his shop and came too. */
    private static void peter(ServerLevel world) {
        if (!OldPeter.here(world.getServer())) return;
        OldPeter.lend(true);
        StoryActorEntity peter = OldPeter.actor();
        Vec3 stands = at(world, PETER);
        if (peter == null) peter = OldPeter.bring(world, BlockPos.containing(stands));
        if (peter == null) return;
        if (peter.getVehicle() != null) peter.stopRiding();
        if (peter.position().distanceToSqr(stands) > 1) peter.place(stands, 0);
        peter.face(at(world, HANDS));
    }

    /** What he says before it. */
    static Dialogue.Script before(ServerLevel world, StoryActorEntity guy, ServerPlayer lead) {
        Dialogue.Script s = new Dialogue.Script();
        s.say("You came. Thank you. She went up at nine. I looked in at midnight, and there was a pillow in the bed. I said goodnight to a pillow.", () -> { guy.pose(Pose.PLEAD); guy.face(lead.position()); });
        s.say("The police wrote it down. They wrote it down. I didn't know who else to call.", () -> guy.pose(Pose.TALK));
        s.say("...I put a thing in her bag. In the lining. It beeps, all right? It beeps, and this tells you where. She doesn't know. I'm not proud of it.", () -> { guy.pose(Pose.REACH); lay(world); });
        s.say("It's been beeping in the same place since midnight. There's nothing out there. There's an old wreck. I've been. I walked round it for three hours, shouting. There's no way in.", () -> guy.pose(Pose.PLEAD));
        s.narrate(Component.translatable("reborn.heroesevolved.tracker.reach"));
        return s;
    }

    /** The tracker is on the table between them. */
    private static void lay(ServerLevel world) {
        away();
        PictureHouse.Spot lab = lab(world);
        if (lab == null) return;
        Vec3 at = lab.at(TRACKER.x, TRACKER.y, TRACKER.z);
        tracker = Prop.lay(world, at, TrackerItem.one(world.getServer()), .55F, 15);
        world.playSound(null, at.x, at.y, at.z, ModSounds.REBORN_BEEP.get(), SoundSource.BLOCKS, .8F, 1);
    }
    private static void away() { if (tracker != null) { tracker.discard(); tracker = null; } }

    // ------------------------------------------------------------------
    // The film
    // ------------------------------------------------------------------

    static void play(ServerLevel world, List<ServerPlayer> round) {
        PictureHouse.Spot lab = lab(world);
        if (lab == null || round.isEmpty()) { over(); return; }
        ServerPlayer[] two = two(round);
        List<ServerPlayer> all = new ArrayList<>(List.of(two));
        for (ServerPlayer p : round) if (p != two[0] && p != two[1]) all.add(p);
        scene = new Scene(world, lab, Neighbour.guynorman(), OldPeter.here(world.getServer()) ? OldPeter.actor() : null, two[0], two[1], all, false);
        doing = Doing.FILM;
        if (tracker == null) lay(world);
        for (ServerPlayer p : new java.util.LinkedHashSet<>(all)) {
            TimeIntroService.suspendPowers(p);
            LastCut.down(p);
            p.closeContainer();
            Gathering.put(p, world, scene.at(scene.place(p)), scene.at(HANDS));
            scene.watching.put(p.getUUID(), p);
        }
        if (scene.guy != null) { scene.guy.place(scene.at(HIS), 0); scene.guy.face(scene.at(HANDS)); scene.guy.pose(Pose.IDLE); }
        if (!Cutscenes.on(Cutscene.TRACKER)) { finish(scene); played(world.getServer()); return; }
        send(scene);
    }

    private static void send(Scene s) {
        List<Integer> people = s.everyone.stream().map(ServerPlayer::getId).toList();
        GirdersPayload film = GirdersPayload.beam(s.world.getGameTime() + 1, s.lab, s.guy == null ? -1 : s.guy.getId(), s.peter == null ? -1 : s.peter.getId(), people);
        for (ServerPlayer p : s.watching.values()) PacketDistributor.sendToPlayer(p, film);
        // Half the town sees that go across the sky.
        if (!s.show) for (ServerPlayer p : s.world.players()) if (!s.watching.containsKey(p.getUUID()) && p.position().distanceToSqr(s.at(HANDS)) < 256 * 256) PacketDistributor.sendToPlayer(p, film.passing());
    }

    private static boolean step(Scene s) {
        s.watching.values().removeIf(p -> p.hasDisconnected() || !p.isAlive() || p.level() != s.world);
        if (!s.off && (gone(s, s.left) || gone(s, s.right))) { broken(s); return false; }
        if (s.watching.isEmpty()) { finish(s); return true; }
        int t = ++s.t;
        for (ServerPlayer p : s.watching.values()) { p.fallDistance = 0; LastCut.down(p); }
        if (t < REACH && t % 11 == 2) s.sound(TRACKER, ModSounds.REBORN_BEEP.get(), .7F, 1);
        if (t == RebornMotion.STARTS) {
            // Each with the arm further from the other, so neither is in the other's way.
            if (s.left == s.right) ArmPosePayload.show(s.left, ArmPose.RB_TOUCH_BOTH, RebornMotion.LASTS);
            else { reach(s.left, HumanoidArm.RIGHT); reach(s.right, HumanoidArm.LEFT); }
        }
        if (t == RUNS) s.sound(HANDS, ModSounds.REBORN_HUM.get(), 1.6F, 1);
        if (t == OFF) off(s);
        if (s.guy != null) {
            Pose pose = t < HELD ? Pose.IDLE : t < BLUE ? Pose.STARTLE : t < SPENT + 14 ? Pose.KNEEL : t < CLOCK + 6 ? Pose.STARTLE : Pose.IDLE;
            if (s.guy.pose() != pose) s.guy.pose(pose);
            s.guy.face(t < CLOCK + 4 || t >= FLOOR + 3 ? s.at(HANDS) : s.at(LIES));
        }
        // He isn't surprised.
        if (s.peter != null) { if (s.peter.pose() != Pose.IDLE) s.peter.pose(Pose.IDLE); s.peter.face(s.at(HANDS)); }
        if (!s.show) clock(s, t);
        else if (t == FLOOR) s.sound(LIES, SoundEvents.GLASS_BREAK, 1, 1.1F);
        return t >= END;
    }
    private static void reach(ServerPlayer p, HumanoidArm arm) { ArmPosePayload.show(p, p.getMainArm() == arm ? ArmPose.RB_TOUCH : ArmPose.RB_TOUCH_OFF, RebornMotion.LASTS); }
    private static boolean gone(Scene s, ServerPlayer p) { return p.hasDisconnected() || !p.isAlive() || p.level() != s.world; }

    /** It goes off: through the wall, and awake in both of them. */
    private static void off(Scene s) {
        if (s.off) return;
        s.off = true;
        s.sound(HANDS, ModSounds.REBORN_BEAM.get(), 6, 1);
        if (s.show) { LabWall.show(s.left, LabWall.State.HOLE); return; }
        CameraShakePayload.sendAround(s.world, s.at(HANDS), 48, 1.5F, 40);
        if (LabWall.set(s.world, LabWall.State.HOLE)) { RebornData.get(s.world.getServer()).flag(HOLE, true); opened = s.world.getServer().getTickCount(); }
        wake(s.left, NewPowers.AURORA);
        wake(s.right, NewPowers.SUNBORN);
        if (s.left == s.right) wake(s.left, NewPowers.SUNBORN);
    }
    /** This is its awakening, so its own scene doesn't play. */
    private static void wake(ServerPlayer p, ResourceLocation power) {
        if (!power.getPath().equals(AwakeningService.dormantPower(p))) return;
        p.setData(ModDataAttachments.POWER_INTRO_HISTORY, p.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(power));
        AwakeningService.awakenAssigned(p);
    }

    /** One of his nine comes off its nail. */
    private static void clock(Scene s, int t) {
        if (t == CLOCK) {
            for (ItemFrame frame : s.world.getEntitiesOfClass(ItemFrame.class, AABB.ofSize(s.at(HANGS), 1.6, 1.6, 1.6))) if (frame.getItem().is(Items.CLOCK)) frame.setItem(ItemStack.EMPTY);
            if (clock != null) clock.discard();
            clock = Prop.hang(s.world, s.at(HANGS), new ItemStack(Items.CLOCK), .5F, Girders.yaw(s.at(HANGS).subtract(s.at(HANGS.add(1, 0, 0)))));
        }
        if (t > CLOCK && t < FLOOR && clock != null) {
            double k = (t - CLOCK) / (double) (FLOOR - CLOCK);
            Vec3 at = s.at(new Vec3(HANGS.x + (LIES.x - HANGS.x) * k, HANGS.y + (LIES.y - HANGS.y) * k * k, HANGS.z + (LIES.z - HANGS.z) * k));
            clock.setPos(at);
        }
        if (t == FLOOR) {
            if (clock != null) clock.discard();
            clock = Prop.lay(s.world, s.at(LIES).add(0, .04, 0), new ItemStack(Items.CLOCK), .5F, 40);
            s.sound(LIES, SoundEvents.GLASS_BREAK, 1, 1.1F);
            s.sound(LIES, SoundEvents.BELL_BLOCK, .5F, 1.7F);
        }
    }

    /** All that was left of it happens now: skipped by everyone, or switched off. */
    private static void finish(Scene s) {
        off(s);
        if (!s.show && s.t < FLOOR) { clock(s, CLOCK); clock(s, FLOOR); }
        s.t = END;
    }
    /** One of the two went before it went off: none of it has happened. */
    private static void broken(Scene s) {
        for (ServerPlayer p : s.watching.values()) PacketDistributor.sendToPlayer(p, GirdersPayload.STOP);
        scene = null;
        doing = Doing.WAITING;
        since = s.world.getServer().getTickCount();
        if (s.guy != null) s.guy.pose(Pose.IDLE);
        away();
    }
    /** {@code p} skipped it on their screen. */
    public static void skipped(ServerPlayer p) { if (scene != null) scene.watching.remove(p.getUUID()); }

    // ------------------------------------------------------------------
    // After it
    // ------------------------------------------------------------------

    private static void played(MinecraftServer server) {
        Scene s = scene;
        scene = null;
        if (s == null) return;
        doing = Doing.TALKING;
        after(s.world, s.left, 0);
    }

    private static void after(ServerLevel world, ServerPlayer held, int tries) {
        MinecraftServer server = world.getServer();
        StoryActorEntity guy = Neighbour.guynorman();
        Vec3 table = at(world, HANDS.add(0, -1.4, 0));
        List<ServerPlayer> round = Gathering.round(world, table, 14);
        ServerPlayer lead = round.contains(held) ? held : round.isEmpty() ? null : round.getFirst();
        if (guy == null || lead == null || tries > 2) { done(server, lead); return; }
        guy.pose(Pose.IDLE);
        talk = Dialogue.group(lead, round, guy, guy.speakerName(), guy.voice(), afterScript(world, guy, lead), null);
        Dialogue.Talk now = talk;
        Tour.ended(server, now, () -> {
            talk = null;
            if (now.broken()) after(world, held, tries + 1); else done(server, lead);
        });
    }

    /** What he says once the dust is down. */
    static Dialogue.Script afterScript(ServerLevel world, StoryActorEntity guy, ServerPlayer lead) {
        Dialogue.Script s = new Dialogue.Script();
        s.narrate(Component.translatable("reborn.heroesevolved.tracker.after"));
        s.then(() -> { away(); guy.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, TrackerItem.one(world.getServer())); });
        s.ask("Could you do that to a ship?", () -> { guy.pose(Pose.REACH); guy.face(lead.position()); },
                Dialogue.option("We don't know what that was.", then -> then.say("No. No, I don't suppose you do. I'm not asking what it was. Not today.", () -> guy.pose(Pose.TALK))),
                Dialogue.option("We could try.", then -> then.say("Then try. That's all. That's more than the police said.", () -> guy.pose(Pose.TALK))));
        s.narrate(Component.translatable("reborn.heroesevolved.tracker.street"));
        s.shout("It was the gas! Everybody's fine! It was only the gas!", () -> { guy.pose(Pose.WAVE); PictureHouse.Spot lab = lab(world); if (lab != null) guy.face(lab.at(WALL.x, WALL.y, WALL.z + 8)); });
        s.narrate(Component.translatable("reborn.heroesevolved.tracker.dust"));
        if (OldPeter.here(world.getServer())) {
            // He doesn't like the man, and he came anyway: he promised them.
            s.by(OldPeter::actor, Component.literal("Peter").withStyle(Role.PETER_OLD.color), 88);
            s.say("I said I'd take care of her. I walked her right up to this door. She promised me.", () -> { StoryActorEntity peter = OldPeter.actor(); if (peter != null) { peter.pose(Pose.TALK); peter.face(lead.position()); } });
            s.say("...Go and get her. Please.");
            s.then(() -> { if (OldPeter.actor() != null) OldPeter.actor().pose(Pose.IDLE); });
            s.by(guy, guy.speakerName(), guy.voice());
        }
        s.say("Follow the needle. It beeps quicker the nearer you are. She'll have her yellow boots on. Just bring her home.", () -> { guy.pose(Pose.REACH); guy.face(lead.position()); });
        return s;
    }

    private static void done(MinecraftServer server, @Nullable ServerPlayer lead) {
        away();
        StoryActorEntity guy = Neighbour.guynorman();
        if (guy != null) guy.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        if (Reborn.at(server, Beat.CALL)) {
            Reborn.credit(server, Deed.CALL);
            Reborn.go(server, Beat.TRACKER);
            // (With nobody there to hold out a hand for it, he keeps it, and gives it to the first of them who asks.)
            if (lead != null && !lead.hasDisconnected() && lead.isAlive()) TrackerItem.give(lead);
        }
        over();
    }

    /** The street has gone home, and they have gone: he has nailed something over it. */
    private static void patch(ServerLevel world) {
        MinecraftServer server = world.getServer();
        if (playing() || !RebornData.get(server).flag(HOLE)) return;
        PictureHouse.Spot lab = lab(world);
        if (lab == null) return;
        Vec3 wall = lab.at(WALL.x, WALL.y, WALL.z);
        if (server.getTickCount() - opened < LEFT_OPEN && world.players().stream().anyMatch(p -> !p.isSpectator() && p.position().distanceToSqr(wall) < SEEN * SEEN)) return;
        // (Before the tracker is theirs there was no hole: the story was moved back past it, or the world was shut in the middle.)
        if (Reborn.beat(server).before(Beat.TRACKER) ? whole(world, lab) : LabWall.set(world, LabWall.State.PATCHED)) RebornData.get(server).flag(HOLE, false);
    }

    static void over() {
        doing = Doing.NOTHING;
        scene = null;
        talk = null;
        away();
        Neighbour.lend(false);
        OldPeter.lend(false);
        StoryActorEntity guy = Neighbour.guynorman();
        if (guy != null) guy.pose(Pose.IDLE);
    }

    // ------------------------------------------------------------------
    // The console
    // ------------------------------------------------------------------

    /** It is played now, where they are standing; or, once it plays, it is over at once. */
    static String skip(MinecraftServer server) {
        ServerLevel world = NewWorld.world(server);
        if (world == null || lab(world) == null) return "This world has no lab.";
        if (!Reborn.at(server, Beat.CALL)) return "He hasn't called: go to \"" + Beat.CALL.says + "\" first.";
        if (doing == Doing.FILM && scene != null) { for (ServerPlayer p : scene.watching.values()) PacketDistributor.sendToPlayer(p, GirdersPayload.STOP); finish(scene); played(server); return "It has gone off."; }
        List<ServerPlayer> round = Gathering.round(world, at(world, HANDS.add(0, -1.4, 0)), 14);
        if (round.isEmpty() || Neighbour.guynorman() == null) return "Nobody is near enough for it: go to the kitchen in the lab first.";
        Dialogue.Talk now = talk;
        if (now != null) { Tour.forget(now); Dialogue.end(now); }
        talk = null;
        Neighbour.lend(true);
        peter(world);
        play(world, round);
        return "The two of them reach for it.";
    }
    /** Whatever plays of it stops, and what hasn't happened doesn't. */
    static void stop() {
        if (scene != null) for (ServerPlayer p : scene.watching.values()) PacketDistributor.sendToPlayer(p, GirdersPayload.STOP);
        if (talk != null) { Tour.forget(talk); Dialogue.end(talk); }
        if (playing()) over();
        if (clock != null) { clock.discard(); clock = null; }
    }
    /** The wall and the clock as they were before it (the story goes back). */
    static void undo(ServerLevel world) {
        stop();
        PictureHouse.Spot lab = lab(world);
        // (With nobody near the lab it is put right as soon as somebody is: patch.)
        if (lab != null) RebornData.get(world.getServer()).flag(HOLE, !whole(world, lab));
    }
    private static boolean whole(ServerLevel world, PictureHouse.Spot lab) {
        if (!LabWall.set(world, LabWall.State.WHOLE)) return false;
        for (ItemFrame frame : world.getEntitiesOfClass(ItemFrame.class, AABB.ofSize(lab.at(HANGS.x, HANGS.y, HANGS.z), 1.6, 1.6, 1.6))) if (frame.getItem().isEmpty()) frame.setItem(new ItemStack(Items.CLOCK));
        return true;
    }

    /** Shown to one player, for its own sake: both hands are theirs, the wall is only gone on their screen, and nothing wakes. */
    public static final class Showing implements Rehearsal {
        private @Nullable Scene s;
        private Prop.@Nullable Thing on;
        @Override public @Nullable String refuses(ServerPlayer p) {
            ServerLevel world = NewWorld.world(p.server);
            return world == null || lab(world) == null ? "this world has no first town" : playing() ? "it is happening now" : null;
        }
        @Override public BlockPos where(ServerPlayer p) { return BlockPos.containing(at(NewWorld.world(p.server), HANDS)); }
        @Override public void set(ServerPlayer p) {
            ServerLevel world = NewWorld.world(p.server);
            Vec3 at = at(world, new Vec3(HANDS.x, LEFT.y, LEFT.z));
            Cutscenes.place(p, world, at, Girders.yaw(at(world, HANDS).subtract(at)), 0);
        }
        @Override public boolean ready(ServerPlayer p) { ServerLevel world = p.serverLevel(); return lab(world) != null && world.isLoaded(BlockPos.containing(at(world, HANDS))); }
        @Override public void begin(ServerPlayer p) {
            ServerLevel world = p.serverLevel();
            PictureHouse.Spot lab = lab(world);
            StoryActorEntity guy = StoryActorEntity.spawn(world, Role.GUYNORMAN, at(world, HIS), 0, HeroesEvolved.MOD_ID + "_shown");
            if (lab == null || guy == null) return;
            s = new Scene(world, lab, guy, null, p, p, List.of(p, p), true);
            s.watching.put(p.getUUID(), p);
            on = Prop.lay(world, s.at(TRACKER), TrackerItem.one(p.server), .55F, 15);
            send(s);
        }
        @Override public boolean tick(ServerPlayer p, int t) { return s == null || step(s); }
        @Override public void end(ServerPlayer p) {
            if (on != null) on.discard();
            if (s == null) return;
            if (s.guy != null) s.guy.discard();
            ArmPosePayload.clear(p);
            PacketDistributor.sendToPlayer(p, GirdersPayload.STOP);
            if (p.level() == s.world) LabWall.show(p, null);
            s = null;
        }
    }

    /** Nothing at all hurts whoever is watching. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void harm(LivingIncomingDamageEvent event) {
        if (scene != null && event.getEntity() instanceof ServerPlayer p && watching(p) && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) event.setCanceled(true);
    }

    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { doing = Doing.NOTHING; scene = null; talk = null; tracker = clock = null; opened = 0; }
}

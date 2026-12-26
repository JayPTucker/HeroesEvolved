package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.cutscene.Cutscene;
import com.jayptucker.heroesevolved.cutscene.Cutscenes;
import com.jayptucker.heroesevolved.cutscene.Rehearsal;
import com.jayptucker.heroesevolved.endgame.LastCut;
import com.jayptucker.heroesevolved.guynorman.GuyErrand;
import com.jayptucker.heroesevolved.guynorman.GuyFight;
import com.jayptucker.heroesevolved.network.NightPayload;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.reborn.NightGeometry.In;
import com.jayptucker.heroesevolved.reborn.NightGeometry.Line;
import com.jayptucker.heroesevolved.reborn.NightGeometry.Six;
import com.jayptucker.heroesevolved.reborn.NightGeometry.Who;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Pose;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Role;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.story.dialogue.Speech;
import com.jayptucker.heroesevolved.time.intro.TimeIntroService;
import com.jayptucker.heroesevolved.village.Days;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.SleepFinishedTimeEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * The night Guynorman comes to town (docs/volume-two-chapter-two.md; docs/guynorman.md). It is three in the morning of the night after they have
 * read what he left. The first film ({@link NightGeometry.In}) is a street going dark and somebody at a door. Then he goes from house to house
 * ({@link GuyErrand}, {@link NightTown}): they wake people and send them to Peter's before he gets there. Nothing they do stops him but the bell
 * on the green: rung six times, evenly, it is six o'clock to him, and he goes home for his supper ({@link NightGeometry.Six}).
 * <p>
 * It is three in the morning until it is six: the clock of every world of the save is held, and the sixth stroke makes it dawn. If everybody
 * leaves, or the world stops, the street is as it was, and he comes again the next night, without the first film.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class NightCall {
    /** When he comes, the latest they can still be asked along to it, and when it is over. */
    static final int THREE = 21_000, LATE = 22_500, DAWN = 24_000;
    /** Read later in a night than this, it isn't that night yet. */
    private static final int THAT_NIGHT = 16_000;
    /** How near Peter's door everybody is for it. */
    static final double REACH = 16;
    /** How far from the street somebody still is in it, and how long he goes on with nobody there. */
    private static final double TOWN = 90;
    private static final int LEFT_ALONE = 20 * 30;
    /** The clock waits for whoever has been asked so long, and no longer (ticks). */
    private static final int HOLDS = 20 * 150;
    /** When Claire asks what he wants, and when Peter says how he might be told. */
    static final int WANTS = 20 * 70, TELLS = 20 * 150;

    enum Part { IN, ROUND, SIX }

    private static @Nullable Scene scene;
    private static int waited;

    private NightCall() {}

    static final class Scene {
        final ServerLevel world;
        final NightTown town;
        final boolean show;
        final @Nullable StoryActorEntity peter, claire;
        final List<ServerPlayer> everyone;
        final Map<UUID, ServerPlayer> watching = new LinkedHashMap<>();
        /** Whoever has been in the street this night. */
        final Set<UUID> there = new HashSet<>();
        Part part;
        int t = -1, alone;
        /** Whoever isn't under any of the lamps. */
        @Nullable ServerPlayer missing;

        Scene(ServerLevel world, NightTown town, @Nullable StoryActorEntity peter, @Nullable StoryActorEntity claire, List<ServerPlayer> everyone, Part part, boolean show) {
            this.world = world;
            this.town = town;
            this.peter = peter;
            this.claire = claire;
            this.everyone = new ArrayList<>(everyone);
            this.part = part;
            this.show = show;
        }
    }

    // ------------------------------------------------------------------
    // Asked
    // ------------------------------------------------------------------

    public static boolean playing() { return scene != null; }
    /** Whether {@code p} is watching one of its films now ({@code cutscene/CutsceneGuard}). */
    public static boolean watching(ServerPlayer p) { return scene != null && scene.part != Part.ROUND && scene.watching.containsKey(p.getUUID()); }
    /** Ticks into the film that plays, or -1. */
    public static int ticks() { return scene == null || scene.part == Part.ROUND ? -1 : scene.t; }
    static @Nullable Part part() { return scene == null ? null : scene.part; }
    static @Nullable NightTown town() { return scene == null ? null : scene.town; }
    /** Whether {@code p} is out in it: whoever dies in it keeps what they carry (mission/Missions). */
    public static boolean in(ServerPlayer p) { return scene != null && !scene.show && p.level() == scene.world && near(scene.town, p.position()); }
    private static boolean near(NightTown town, Vec3 at) { double down = town.street.view.down(at); return down > -TOWN / 2 && down < town.street.view.end() + TOWN / 2 && Math.abs(town.street.view.right(at)) < TOWN; }

    /** Whether he is still to come, or to come again. */
    static boolean waits(MinecraftServer server) { return Reborn.running(server) && (Reborn.at(server, Beat.PLAN) || Reborn.at(server, Beat.NIGHT)); }
    /** Three in the morning of the night he comes, for a beat that began at {@code since}. */
    static long comes(long since) { return Math.floorDiv(since, Days.DAY) * Days.DAY + THREE + (Math.floorMod(since, Days.DAY) < THAT_NIGHT ? 0 : Days.DAY); }
    /** Whether {@code now} is an hour he comes at. */
    static boolean due(long since, long now) { return now >= comes(since) && Math.floorMod(now, Days.DAY) >= THREE && Math.floorMod(now, Days.DAY) < LATE; }

    // ------------------------------------------------------------------
    // Three in the morning
    // ------------------------------------------------------------------

    /** Whoever sleeps that night is woken at three, and not at dawn. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void slept(SleepFinishedTimeEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !NewWorld.is(level) || !waits(level.getServer())) return;
        long now = Days.clock(level), three = comes(RebornData.get(level.getServer()).since);
        while (three + LATE - THREE < now) three += Days.DAY;
        if (three >= now && three < event.getNewTime()) event.setTimeAddition(three);
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        Undercroft.clock(server);
        if (scene != null && !scene.show) {
            if (server.getTickCount() % 20 == 0) hold(server);
            if (step(scene)) played(server);
            return;
        }
        if (scene != null || server.getTickCount() % 20 != 9) return;
        ServerLevel world = NewWorld.world(server);
        if (world == null) return;
        if (!RebornData.get(server).kept().isEmpty()) NightTown.restore(world);
        if (!waits(server)) { waited = 0; return; }
        long now = Days.clock(server.overworld());
        if (!due(RebornData.get(server).since, now) && !(Reborn.at(server, Beat.NIGHT) && Math.floorMod(now, Days.DAY) >= THREE && Math.floorMod(now, Days.DAY) < LATE)) { waited = 0; return; }
        OldPeter.Shop shop = OldPeter.there(world);
        if (shop == null || !OldPeter.here(server)) return;
        Vec3 door = Vec3.atBottomCenterOf(shop.doorway());
        // (It stays three for whoever is on their way in, and not for ever.)
        if (!Gathering.round(world, door, 200).isEmpty() && (waited += 20) < HOLDS) hold(server);
        List<BlockPos> spots = new ArrayList<>();
        for (int i = 0; i < 6; i++) spots.add(BlockPos.containing(porch(world, shop, i)));
        if (!Gathering.here(world, "night", Team.Quest.NIGHT, door, REACH, spots, name(Role.PETER_OLD), voice(Role.PETER_OLD), "There's somebody at the doors. All down the street, one after another. I don't like it. Can you get here?")) return;
        NightTown town = NightTown.of(world);
        if (town == null) return;
        begin(town, Gathering.round(world, door, REACH + 4), Reborn.at(server, Beat.PLAN));
    }
    private static Component name(Role role) { return Component.literal(role.display).withStyle(role.color); }
    private static int voice(Role role) { return role == Role.PETER_OLD ? 88 : 82; }
    private static Vec3 porch(ServerLevel world, OldPeter.Shop shop, int i) {
        Vec3 out = Vec3.atLowerCornerOf(shop.out().getNormal()), along = Vec3.atLowerCornerOf(shop.out().getClockWise().getNormal());
        double[] at = NightGeometry.porch(i);
        Vec3 on = Vec3.atBottomCenterOf(shop.doorway()).add(out.scale(at[0] - .5)).add(along.scale(at[1]));
        return Supper.ground(world, on);
    }
    /** It is three in the morning, and it goes on being. */
    private static void hold(MinecraftServer server) {
        ServerLevel clock = server.overworld();
        long now = clock.getDayTime(), hour = Math.floorMod(now, Days.DAY);
        if (hour != THREE) clock.setDayTime(now - hour + THREE);
    }

    // ------------------------------------------------------------------
    // It begins
    // ------------------------------------------------------------------

    private static @Nullable StoryActorEntity peter(NightTown town) {
        OldPeter.lend(true);
        OldPeter.open(town.world, true);
        StoryActorEntity him = OldPeter.actor() != null ? OldPeter.actor() : OldPeter.bring(town.world, town.shop.doorway());
        if (him != null) { Dialogue.Talk talk = Dialogue.with(him); if (talk != null) Dialogue.end(talk); him.stopRiding(); him.pose(Pose.IDLE); }
        return him;
    }
    private static @Nullable StoryActorEntity claire(NightTown town) {
        ClaireBack.lend(true);
        StoryActorEntity her = ClaireBack.actor() != null ? ClaireBack.actor() : ClaireBack.bring(town.world, Vec3.atBottomCenterOf(town.shop.doorway()), 0);
        if (her != null) { Dialogue.Talk talk = Dialogue.with(her); if (talk != null) Dialogue.end(talk); her.stopRiding(); her.pose(Pose.IDLE); }
        return her;
    }

    /** {@code film}: from the street going dark; else he is out there already. */
    static void begin(NightTown town, List<ServerPlayer> round, boolean film) {
        Gathering.stop();
        waited = 0;
        Scene s = scene = new Scene(town.world, town, peter(town), claire(town), round, Part.IN, false);
        hold(town.world.getServer());
        round.forEach(p -> s.there.add(p.getUUID()));
        town.swings(0, false);
        if (film && Cutscenes.on(Cutscene.NIGHT)) { sits(s, round); atHis(s); send(s, NightPayload.IN); }
        else round(s);
    }
    private static void sits(Scene s, List<ServerPlayer> round) {
        s.t = -1;
        s.watching.clear();
        for (ServerPlayer p : round) {
            if (Dialogue.of(p) != null) Dialogue.end(Dialogue.of(p));
            if (!s.show) TimeIntroService.suspendPowers(p);
            LastCut.down(p);
            p.closeContainer();
            if (p.isSleeping()) p.stopSleeping();
            s.watching.put(p.getUUID(), p);
        }
    }
    /** Everybody in front of Peter's door, looking across the street. */
    private static void atHis(Scene s) {
        NightGeometry.Stage at = s.town.stage;
        Vec3 house = at.house(0, 0, 0);
        for (int i = 0; i < s.everyone.size(); i++) if (s.watching.containsKey(s.everyone.get(i).getUUID())) {
            double[] on = NightGeometry.porch(i);
            Gathering.put(s.everyone.get(i), s.world, Supper.ground(s.world, at.peters(on[0], on[1], .1)), house);
        }
        for (StoryActorEntity who : new StoryActorEntity[] {s.peter, s.claire}) if (who != null) {
            double[] on = who == s.peter ? NightGeometry.PETERS : NightGeometry.CLAIRES;
            who.place(Supper.ground(s.world, at.peters(on[0], on[1], .1)), 0);
            who.meet(house);
            who.pose(Pose.IDLE);
        }
    }
    private static void send(Scene s, int film) {
        NightPayload told = new NightPayload(film, s.world.getGameTime() + 1 - (s.t + 1), Optional.of(s.town.stage), s.peter == null ? -1 : s.peter.getId(), s.claire == null ? -1 : s.claire.getId(),
                s.everyone.stream().map(ServerPlayer::getId).toList(), s.missing == null ? -1 : s.missing.getId());
        for (ServerPlayer p : s.watching.values()) PacketDistributor.sendToPlayer(p, told);
    }
    private static void cut(Scene s) {
        for (ServerPlayer p : s.watching.values()) PacketDistributor.sendToPlayer(p, NightPayload.STOP);
        Speech.cut(s.watching.values());
    }

    // ------------------------------------------------------------------
    // It goes on
    // ------------------------------------------------------------------

    /** True once all of it is over. */
    private static boolean step(Scene s) {
        s.t++;
        if (s.part == Part.ROUND) return knocks(s);
        s.watching.values().removeIf(p -> p.hasDisconnected() || !p.isAlive() || p.level() != s.world);
        for (ServerPlayer p : s.watching.values()) { p.fallDistance = 0; LastCut.down(p); }
        for (Line l : s.part == Part.IN ? In.lines() : Six.lines()) if (l.at() == s.t) says(s, l);
        if (s.part == Part.IN) {
            in(s);
            if (s.t < In.END && !s.watching.isEmpty()) return false;
            if (s.show) return true;
            round(s);
            return false;
        }
        six(s);
        if (s.t < Six.END && !s.watching.isEmpty()) return false;
        if (!s.show) for (int t = s.t + 1; t <= Six.END; t++) { s.t = t; six(s); }
        return true;
    }
    private static void says(Scene s, Line l) {
        StoryActorEntity who = l.who() == Who.PETER ? s.peter : l.who() == Who.CLAIRE ? s.claire : null;
        // (There is no Guynorman on the server for either of them: each screen has its own.)
        if (who != null) Speech.say(who, who.speakerName(), who.voice(), l.text(), false, s.watching.values());
        else if (l.who() == Who.GUYNORMAN) for (ServerPlayer p : s.watching.values()) Speech.voice(p, name(Role.GUYNORMAN), voice(Role.GUYNORMAN), Component.literal(l.text()), false);
    }

    private static void in(Scene s) {
        for (int i = 0; i < s.town.street.view.lamps().size(); i++) if (s.t == s.town.stage.goes(i)) s.town.lamp(i, false);
        if (s.peter != null) pose(s.peter, s.t >= In.EVERYBODY.at() && s.t < In.EVERYBODY.read() || s.t >= In.GUY.at() && s.t < In.GUY.read() ? Pose.TALK : Pose.IDLE);
        if (s.claire != null) pose(s.claire, s.t >= In.POLO.at() && s.t < In.POLO.said() ? Pose.TALK : Pose.IDLE);
    }
    private static void pose(StoryActorEntity who, Pose pose) { if (who.pose() != pose) who.pose(pose); }

    // ---- from door to door

    /** He is out there: the first door is off its hinges, and whoever was behind it is in the road. */
    private static void round(Scene s) {
        NightTown town = s.town;
        s.part = Part.ROUND;
        s.t = -1;
        s.watching.clear();
        town.lamps(false);
        Reborn.go(s.world.getServer(), Beat.NIGHT);
        town.breaks(0);
        town.inside(0).stream().filter(e -> e instanceof Villager).findFirst().ifPresent(e -> {
            Vec3 out = Supper.ground(s.world, town.stage.house(3.4, 2.4, .1));
            e.stopSleeping();
            e.teleportTo(out.x, out.y, out.z);
            town.letGo(e);
        });
        GuyFight.calls(s.world, town.stage.house(4.6, 0, .1), s.everyone, town.calls(), town.peters, town);
        door(s);
        for (ServerPlayer p : s.everyone) p.sendSystemMessage(Component.translatable("reborn.heroesevolved.night.how", Component.keybind("key.use")).withStyle(ChatFormatting.GOLD));
    }
    /** Peter keeps his door, and she is behind him. */
    private static void door(Scene s) {
        NightGeometry.Stage at = s.town.stage;
        if (s.peter != null) { s.peter.pose(Pose.IDLE); s.peter.place(Supper.ground(s.world, at.peters(-1.5, 0, .1)), 0); s.peter.meet(at.peters(4, 0, 0)); }
        if (s.claire != null) { s.claire.pose(Pose.IDLE); s.claire.place(Supper.ground(s.world, at.peters(-2.6, .9, .1)), 0); s.claire.meet(at.peters(4, 0, 0)); }
    }

    /** True once there is nobody left to see it: then it hasn't happened. */
    private static boolean knocks(Scene s) {
        GuyFight f = GuyFight.now();
        NightTown town = s.town;
        if (f == null || f.errand() == null || f.him() == null) { over(true); return false; }
        if (s.t % 5 == 0) {
            town.walk();
            boolean any = false;
            for (ServerPlayer p : s.world.players()) if (p.isAlive() && !p.isSpectator() && near(town, p.position())) { s.there.add(p.getUUID()); any = true; }
            s.alone = any ? 0 : s.alone + 5;
            if (s.alone >= LEFT_ALONE) { over(true); return false; }
        }
        if (s.t % 20 == 3) for (ServerPlayer p : s.world.players()) if (near(town, p.position()) && asleep(s, p)) p.displayClientMessage(Component.translatable("reborn.heroesevolved.night.send", Component.keybind("key.use")).withStyle(ChatFormatting.YELLOW), true);
        if (!town.rung()) hints(s);
        ServerPlayer by = town.strikes(f.errand());
        if (by != null) struck(s, by);
        return false;
    }
    /** Whether somebody who hasn't been sent anywhere stands or lies right before {@code p}. */
    private static boolean asleep(Scene s, ServerPlayer p) {
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        return s.town.people().stream().anyMatch(v -> !s.town.sent(v) && v.distanceToSqr(p) < 16 && v.getBoundingBox().getCenter().subtract(eye).normalize().dot(look) > .85);
    }
    /** What he wants, and how he might be told: said from Peter's door, up the street. */
    private static void hints(Scene s) {
        List<ServerPlayer> all = s.world.players().stream().filter(p -> near(s.town, p.position())).toList();
        if (s.t == WANTS && s.claire != null) Speech.aside(s.claire.speakerName(), "What does he want?", all);
        if (s.t == WANTS + 50 && s.peter != null) Speech.aside(s.peter.speakerName(), "What he always wants. Six o'clock.", all);
        if (s.t == TELLS && s.peter != null) Speech.aside(s.peter.speakerName(), "There isn't a clock going in this town. There's only the bell.", all);
    }
    /** {@code p} went down: they are in Peter's shop, and nobody is dead. */
    static void carried(NightTown town, ServerPlayer p) {
        Gathering.put(p, town.world, Supper.ground(town.world, town.stage.peters(-1.8, -.9, .1)), town.stage.peters(4, 0, 0));
        p.sendSystemMessage(Component.translatable("reborn.heroesevolved.night.carried").withStyle(ChatFormatting.GRAY));
    }

    // ---- six o'clock

    private static void struck(Scene s, ServerPlayer by) {
        GuyFight.stop();
        s.part = Part.SIX;
        List<ServerPlayer> all = new ArrayList<>(List.of(by));
        for (ServerPlayer p : s.world.players()) if (p != by && p.isAlive() && !p.isSpectator() && near(s.town, p.position())) all.add(p);
        s.everyone.clear();
        s.everyone.addAll(all);
        s.missing = all.stream().filter(p -> NewPowers.wields(p, NewPowers.SUNBORN)).findFirst().orElse(null);
        sits(s, all);
        if (!Cutscenes.on(Cutscene.SIX)) { s.watching.clear(); return; }
        green(s, by);
        send(s, NightPayload.SIX);
    }
    private static void green(Scene s, ServerPlayer by) {
        NightGeometry.Stage at = s.town.stage;
        Gathering.put(by, s.world, Supper.ground(s.world, at.green(NightGeometry.RINGS, 0, .1)), at.green(NightGeometry.HIS, 0, 0));
    }

    /** Whoever stands under a lamp when it comes on, from the far end: some of the town, and then them, Claire last. */
    static List<List<Entity>> under(Scene s) {
        int n = s.town.street.view.lamps().size(), last = s.town.stage.last();
        List<List<Entity>> out = new ArrayList<>();
        for (int i = 0; i < n; i++) out.add(new ArrayList<>());
        List<Integer> free = new ArrayList<>();
        for (int i = last + 1; i < n; i++) if (free.isEmpty() || s.town.stage.down(i) < Six.FROM - 2) free.add(i);
        if (free.isEmpty()) return out;
        if (s.claire != null) out.get(free.getFirst()).add(s.claire);
        List<Entity> all = new ArrayList<>();
        for (ServerPlayer p : s.everyone) if (p != s.missing) all.add(p);
        if (s.peter != null) all.add(s.peter);
        if (!s.show) all.addAll(s.town.some(2));
        int at = free.size() > 1 ? 1 : 0;
        for (Entity e : all) { out.get(free.get(at)).add(e); if (++at >= free.size()) at = free.size() > 1 ? 1 : 0; }
        return out;
    }
    private static void six(Scene s) {
        NightTown town = s.town;
        NightGeometry.Stage at = town.stage;
        List<BlockPos> lamps = town.street.view.lamps();
        if (s.t == Six.DOOR) town.lifts(0);
        if (s.t == Six.LEFT) { town.mendsAll(); if (!s.show) within(s); }
        List<List<Entity>> under = null;
        for (int i = 0; i < lamps.size(); i++) {
            int on = at.comes(i);
            if (s.t == on - 8) {
                if (under == null) under = under(s);
                int k = 0;
                for (Entity e : under.get(i)) stands(s, e, Supper.ground(s.world, at.under(i).add(town.street.view.way().scale(k++ * 1.1)).add(0, .1, 0)));
            }
            if (s.t == on) town.lamp(i, true);
        }
        if (s.claire != null) pose(s.claire, s.t >= Six.OKAY.at() && s.t < Six.OKAY.said() ? Pose.TALK : Pose.IDLE);
        if (s.claire != null && s.t == Six.LAST + 4) s.claire.meet(at.under(at.last()));
    }
    /** Out of the picture until there is a lamp to stand under. */
    private static void within(Scene s) {
        Vec3 in = Supper.ground(s.world, s.town.stage.peters(-2.2, 0, .1));
        for (ServerPlayer p : s.everyone) if (s.watching.containsKey(p.getUUID())) Gathering.put(p, s.world, in, s.town.stage.peters(4, 0, 0));
        door(s);
    }
    private static void stands(Scene s, Entity e, Vec3 at) {
        Vec3 look = s.town.street.view.at(Six.STOPS, 0, 0);
        if (e instanceof ServerPlayer p) { if (s.watching.containsKey(p.getUUID()) || s.watching.isEmpty()) Gathering.put(p, s.world, at, look); }
        else if (e instanceof StoryActorEntity a) { a.place(at, 0); a.meet(look); }
        else e.teleportTo(at.x, at.y, at.z);
    }

    // ------------------------------------------------------------------
    // It is over
    // ------------------------------------------------------------------

    private static void played(MinecraftServer server) {
        Scene s = scene;
        if (s == null) return;
        int hurt = s.town.hurt, saved = s.town.saved;
        List<ServerPlayer> all = List.copyOf(s.everyone);
        Set<UUID> there = Set.copyOf(s.there);
        ServerPlayer missing = s.missing;
        over(false);
        ServerLevel clock = server.overworld();
        long now = clock.getDayTime();
        clock.setDayTime(now - Math.floorMod(now, Days.DAY) + DAWN);
        server.forceTimeSynchronization();
        // (Whoever helped and had gone home again by six was there too.)
        for (ServerPlayer p : server.getPlayerList().getPlayers()) if (there.contains(p.getUUID())) Reborn.credit(p, Deed.SIX);
        for (ServerPlayer p : all) if (!p.hasDisconnected()) { Reborn.credit(p, Deed.SIX); tells(p, saved, hurt, missing); }
        Reborn.go(server, Beat.TAKEN);
        if (missing != null && !missing.hasDisconnected()) Undercroft.takes(missing);
    }
    private static void tells(ServerPlayer p, int saved, int hurt, @Nullable ServerPlayer missing) {
        p.sendSystemMessage(Component.translatable("reborn.heroesevolved.night.over", saved, hurt).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        if (missing != null && missing != p) p.sendSystemMessage(Component.translatable("reborn.heroesevolved.night.missing", missing.getDisplayName()).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
    }

    /** Everything of it is gone and the street is as it was. {@code again}: he will be back. */
    private static void over(boolean again) {
        Scene s = scene;
        scene = null;
        waited = 0;
        if (s == null) return;
        if (GuyFight.now() != null && GuyFight.now().errand() != null) GuyFight.stop();
        s.town.close();
        if (s.show) return;
        OldPeter.lend(false);
        ClaireBack.lend(false);
        for (StoryActorEntity who : new StoryActorEntity[] {s.peter, s.claire}) if (who != null) who.pose(Pose.IDLE);
        // (The clock was held for them; with nobody left it is an ordinary night again, and past the hour he comes at.)
        ServerLevel clock = s.world.getServer().overworld();
        long now = clock.getDayTime();
        if (again && Math.floorMod(now, Days.DAY) < LATE) clock.setDayTime(now - Math.floorMod(now, Days.DAY) + LATE);
    }

    /** {@code p} skipped it on their screen. */
    public static void skipped(ServerPlayer p) {
        if (scene == null || scene.watching.remove(p.getUUID()) == null) return;
        Speech.cut(List.of(p));
    }

    // ------------------------------------------------------------------
    // In the street
    // ------------------------------------------------------------------

    /** Whoever is woken is told where to go. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void interact(PlayerInteractEvent.EntityInteract event) {
        if (scene == null || scene.part != Part.ROUND || !(event.getTarget() instanceof Villager v) || !(event.getEntity() instanceof ServerPlayer p) || p.isSpectator() || p.level() != scene.world) return;
        if (scene.town.people().stream().noneMatch(x -> x == v) && !scene.town.woken(v)) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (event.getHand() == InteractionHand.MAIN_HAND) scene.town.send(v, p);
    }
    @SubscribeEvent
    public static void rings(PlayerInteractEvent.RightClickBlock event) {
        if (scene != null && scene.part == Part.ROUND && event.getEntity() instanceof ServerPlayer p && p.level() == scene.world && event.getPos().equals(scene.town.bell)) scene.town.touches(p);
    }

    /** Nothing at all hurts whoever is watching. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void harm(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && watching(p) && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) event.setCanceled(true);
    }

    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { scene = null; waited = 0; }

    // ------------------------------------------------------------------
    // The console
    // ------------------------------------------------------------------

    /** He comes now; or the film that plays is over; or it strikes six. */
    static String skip(MinecraftServer server) {
        ServerLevel world = NewWorld.world(server);
        if (world == null || !waits(server)) return "He isn't coming yet: go to \"" + Beat.PLAN.says + "\" first.";
        if (scene != null) {
            if (scene.show) return "Somebody is being shown it.";
            if (scene.part == Part.ROUND) {
                ServerPlayer by = scene.world.players().stream().filter(p -> p.isAlive() && !p.isSpectator() && near(scene.town, p.position())).findFirst().orElse(null);
                if (by == null) return "Nobody is in the street.";
                struck(scene, by);
                return "It strikes six.";
            }
            boolean in = scene.part == Part.IN;
            cut(scene);
            scene.watching.clear();
            return in ? "He is at Peter's door." : "He has gone home.";
        }
        NightTown town = NightTown.of(world);
        if (town == null) return "The first town's street isn't loaded: somebody has to be there.";
        List<ServerPlayer> round = Gathering.round(world, town.stage.peters(0, 0, 0), 60);
        if (round.isEmpty()) return "Nobody is near Peter's shop.";
        begin(town, round, Reborn.at(server, Beat.PLAN));
        return "It is three in the morning, and he is at the door across the street.";
    }
    /** Whatever plays of it stops, and it hasn't happened. */
    static void stop() {
        if (scene == null || scene.show) return;
        cut(scene);
        over(true);
    }
    static String describe() {
        if (scene == null) return "";
        GuyFight f = GuyFight.now();
        return scene.part == Part.IN ? "he is at the first door" : scene.part == Part.SIX ? "it has struck six" : "he has been to " + (f == null || f.errand() == null ? 0 : f.errand().been()) + " doors, " + scene.town.safe()
                + " people are at Peter's, " + scene.town.hurt + " are hurt, and he has counted " + scene.town.strokes();
    }

    /** Shown to one player, for its own sake: either of the films, with a Peter and a Claire of its own. */
    public static final class Showing implements Rehearsal {
        private final Part part;
        private @Nullable Scene s;
        private long clock = -1;
        public Showing(boolean six) { part = six ? Part.SIX : Part.IN; }

        @Override public @Nullable String refuses(ServerPlayer p) {
            ServerLevel world = NewWorld.world(p.server);
            return world == null || OldPeter.shop(world) == null ? "this world has no first town" : playing() || GuyFight.now() != null ? "it is happening now" : null;
        }
        @Override public @Nullable BlockPos where(ServerPlayer p) { ServerLevel world = NewWorld.world(p.server); OldPeter.Shop shop = world == null ? null : OldPeter.shop(world); return shop == null ? null : shop.doorway(); }
        @Override public void set(ServerPlayer p) {
            ServerLevel world = NewWorld.world(p.server);
            OldPeter.Shop shop = OldPeter.shop(world);
            Cutscenes.place(p, world, porch(world, shop, 0), shop.out().toYRot(), 0);
            clock = p.server.overworld().getDayTime();
            hold(p.server);
        }
        @Override public boolean ready(ServerPlayer p) { return NightTown.of(p.serverLevel()) != null; }
        @Override public void begin(ServerPlayer p) {
            ServerLevel world = p.serverLevel();
            NightTown town = NightTown.of(world);
            if (town == null) return;
            OldPeter.away(true);
            ClaireBack.lend(true);
            if (ClaireBack.actor() != null) ClaireBack.actor().setInvisible(true);
            Vec3 at = town.stage.peters(1, 0, .1);
            scene = s = new Scene(world, town, StoryActorEntity.spawn(world, Role.PETER_OLD, at, 0, HeroesEvolved.MOD_ID + "_shown"), StoryActorEntity.spawn(world, Role.CLAIRE_FALLEN, at, 0, HeroesEvolved.MOD_ID + "_shown"),
                    List.of(p), part, true);
            sits(s, List.of(p));
            if (part == Part.IN) { atHis(s); send(s, NightPayload.IN); return; }
            town.lamps(false);
            town.breaks(0);
            green(s, p);
            send(s, NightPayload.SIX);
        }
        @Override public boolean tick(ServerPlayer p, int t) { if (t % 20 == 0) hold(p.server); return s == null || step(s); }
        @Override public void end(ServerPlayer p) {
            if (clock >= 0) p.server.overworld().setDayTime(clock);
            if (s == null) return;
            cut(s);
            for (StoryActorEntity who : new StoryActorEntity[] {s.peter, s.claire}) if (who != null) who.discard();
            if (scene == s) over(false);
            if (ClaireBack.actor() != null) ClaireBack.actor().setInvisible(false);
            ClaireBack.lend(false);
            OldPeter.away(false);
            s = null;
        }
    }
}

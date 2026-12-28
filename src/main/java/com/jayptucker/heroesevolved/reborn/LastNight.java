package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.MobScaling;
import com.jayptucker.heroesevolved.cutscene.Cutscene;
import com.jayptucker.heroesevolved.cutscene.Cutscenes;
import com.jayptucker.heroesevolved.cutscene.Rehearsal;
import com.jayptucker.heroesevolved.endgame.LastCut;
import com.jayptucker.heroesevolved.flare.FlareWatch;
import com.jayptucker.heroesevolved.guynorman.GuyFight;
import com.jayptucker.heroesevolved.guynorman.GuyNight;
import com.jayptucker.heroesevolved.hazard.HazardDamage;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.LastNightPayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.network.ShieldPayload;
import com.jayptucker.heroesevolved.reborn.LastNightGeometry.Holds;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.dungeon.EndbornEntity;
import com.jayptucker.heroesevolved.outpost.MeridianGuard;
import com.jayptucker.heroesevolved.outpost.OutpostStructure.Site;
import com.jayptucker.heroesevolved.reborn.LastNightGeometry.Film;
import com.jayptucker.heroesevolved.reborn.LastNightGeometry.Line;
import com.jayptucker.heroesevolved.reborn.LastNightGeometry.Who;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Pose;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Role;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.story.dialogue.Speech;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.time.intro.TimeIntroService;
import com.jayptucker.heroesevolved.turning.Masts;
import com.jayptucker.heroesevolved.turning.NoonGeometry;
import com.jayptucker.heroesevolved.village.Days;
import com.jayptucker.heroesevolved.village.VillageTickets;
import com.jayptucker.heroesevolved.worldwalking.WalkerData;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * The last night at Noonday (docs/volume-two-chapter-two.md, "The last night"): Guynorman has his arm round Lily's light and pulls, and from then the flare's clock runs. Aurora
 * and Sunborn stand at the two ends of the balcony outside her door and put a shield up, and everybody else fights him under it ({@link GuyNight}); neither half gets anywhere without
 * the other. Three films hold it together ({@link LastNightGeometry.Film}), and {@link LastNightGeometry} has every number of it.
 * <p>
 * Nobody dies of it. Whoever goes down is in Peter's shop, and the door lets them back. If everybody is down, or whoever it takes has gone, or the clock runs out, it
 * has to be done again: from the yard, or once he has been taken up the tower from there.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class LastNight {
    /** In {@link RebornData}: they have seen him wake; he has been taken up. */
    static final String SEEN = "last:seen", UP = "last:up";
    /** How near the middle of the yard they are for it, how far from it somebody still is in it, and how long after it was lost it can begin again. */
    static final double REACH = 26, ROUND = 64;
    private static final int AGAIN = 20 * 8;
    /** Midnight. */
    static final int MIDNIGHT = 18_000;

    /** What of it is going on: one of the three films, or one of the two halves in between. */
    public enum Part { PULLS, YARD, CLIMBS, LIGHT, HOLDS }

    private static @Nullable Night night;
    private static long again = -1000;

    private static final class Night {
        final ServerLevel world;
        final Site site;
        final boolean show;
        final Part shows;
        /** Everyone who has been there tonight. */
        final Map<UUID, ServerPlayer> everyone = new LinkedHashMap<>();
        final Map<UUID, ServerPlayer> watching = new LinkedHashMap<>();
        /** Whoever is in Peter's shop, and the server's tick the door lets them back at. */
        final Map<UUID, Integer> shop = new LinkedHashMap<>();
        final List<EndbornEntity> they = new ArrayList<>();
        final Set<String> said = new HashSet<>();
        Part part;
        /** Ticks into the film; ticks the clock has run; how long nobody has been there, or not everybody it takes. */
        int t = -1, ran, alone;
        int growths, presses = LastNightGeometry.PRESSES, steps = LastNightGeometry.STEPS_OUT / 2, ups;
        float aurora, sunborn;
        /** What comes down next, and where; or nothing does. */
        @Nullable Vec3 pressed;
        int lands;
        ShieldPayload told = ShieldPayload.NONE;

        Night(ServerLevel world, Site site, Part part, boolean show) { this.world = world; this.site = site; this.part = shows = part; this.show = show; }
        @Nullable Film film() { return switch (part) { case PULLS -> Film.PULLS; case CLIMBS -> Film.CLIMBS; case HOLDS -> Film.HOLDS; default -> null; }; }
    }

    private LastNight() {}

    // ------------------------------------------------------------------
    // Asked
    // ------------------------------------------------------------------

    public static boolean playing() { return night != null; }
    public static @Nullable Part part() { return night == null ? null : night.part; }
    /** Whether {@code p} is watching one of its films now ({@code cutscene/CutsceneGuard}). */
    public static boolean watching(ServerPlayer p) { return night != null && night.film() != null && night.watching.containsKey(p.getUUID()); }
    /** Ticks into the film that plays, or -1. */
    public static int ticks() { return night == null || night.film() == null ? -1 : night.t; }
    public static int growths() { return night == null ? 0 : night.growths; }
    /** How full the half that is made in {@code ring} is, 0 to 1. */
    static float half(int ring) { return night == null ? 0 : ring == 1 ? night.aurora : night.sunborn; }
    static boolean inShop(ServerPlayer p) { return night != null && night.shop.containsKey(p.getUUID()); }
    /** Whether {@code p} is in the middle of it ({@code mission/Missions}): there, or in the shop on their way back. */
    public static boolean in(ServerPlayer p) { return night != null && !night.show && (night.shop.containsKey(p.getUUID()) || there(night, p)); }
    private static boolean there(Night n, ServerPlayer p) {
        return p.isAlive() && !p.isSpectator() && !p.isRemoved() && !p.hasDisconnected() && p.level() == n.world && NoonGeometry.flat(p.position(), NoonGeometry.centre(n.site)) < ROUND;
    }
    /** What the flare's clock says while it runs, in milliseconds, or -1 ({@code flare/FlareWatch}). */
    public static long left() { return night == null || night.show ? -1 : night.part == Part.PULLS && night.t < LastNightGeometry.Pulls.LURCHES ? -1 : Math.max(0, LastNightGeometry.LASTS - night.ran * 50L); }
    /** Whether {@code level}'s kept blocks are this night's, and it isn't over ({@link NightTown#restore}). */
    static boolean keeps() { return night != null && !night.show; }

    // ------------------------------------------------------------------
    // Each tick
    // ------------------------------------------------------------------

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        Night n = night;
        if (n != null) {
            if (!n.show) step(server, n);
            return;
        }
        if (server.getTickCount() % 20 != 11 || !Reborn.running(server) || !Reborn.at(server, Beat.NOON) || server.getTickCount() < again || GuyFight.now() != null) return;
        ServerLevel world = NewWorld.world(server);
        Site site = world == null ? null : Noonday.site(server);
        if (site == null) return;
        Vec3 yard = NoonGeometry.centre(site);
        BlockPos at = BlockPos.containing(yard);
        if (!VillageTickets.there(world, at.getX() >> 4, at.getZ() >> 4)) return;
        // (He says the others are there: with nobody there yet he calls nobody.)
        if (world.players().stream().noneMatch(p -> p.isAlive() && !p.isSpectator() && NoonGeometry.flat(p.position(), yard) < ROUND)) return;
        List<BlockPos> spots = new ArrayList<>();
        for (int i = 0; i < 6; i++) spots.add(BlockPos.containing(LastNightGeometry.at(site, LastNightGeometry.crowd(i))));
        if (!Gathering.here(world, "noon", Team.Quest.LAST, yard, REACH, spots, Radios.peter(), 88, "They're all at Noonday. He's up on that tower with his arm round it. Can you get there? It wants everybody.")) return;
        List<ServerPlayer> round = Gathering.round(world, yard, REACH + 8);
        if (!grown(server, round)) return;
        begin(new Night(world, site, Part.PULLS, false), round);
    }
    /** Whether the two of them have come far enough for it; if not, everybody is told, now and then. */
    private static boolean grown(MinecraftServer server, List<ServerPlayer> round) {
        if (Team.anyone(server)) return true;
        for (ResourceLocation power : List.of(NewPowers.AURORA, NewPowers.SUNBORN)) {
            if (round.stream().anyMatch(p -> NewPowers.wields(p, power) && NewPowers.level(p, power) >= LastNightGeometry.LEVEL)) continue;
            if (server.getTickCount() % 400 < 20) for (ServerPlayer p : round)
                p.sendSystemMessage(Component.translatable("reborn.heroesevolved.last.level", com.jayptucker.heroesevolved.newpower.Choices.label(power), LastNightGeometry.LEVEL).withStyle(ChatFormatting.GOLD));
            return false;
        }
        return true;
    }

    /** At his counter, before they go: what there is to do there, and that he is sure of it. */
    static void sends(Dialogue.Script s, ServerPlayer p, StoryActorEntity him, Consumer<Dialogue.Script> back) {
        boolean her = ClaireBack.actor() != null;
        s.say("You go to Noonday. All of you. He'll be up by the mirror with his arms round it, and he won't know he's doing any harm.", () -> him.pose(Pose.TALK));
        s.say("The two of you go up on that balcony. One at each end. And you put it up between you, like he drew it. The rest of you keep him busy.");
        s.say("You can do this. Both of you. He worked it out, and I've checked it as far as I can count.", () -> him.pose(Pose.IDLE));
        if (her) s.by(ClaireBack::actor, NightCall.name(Role.CLAIRE_FALLEN), NightCall.voice(Role.CLAIRE_FALLEN)).say("How far is that?").by(him, NightCall.name(Role.PETER_OLD), NightCall.voice(Role.PETER_OLD));
        s.say(her ? "...It's right as far as I can count." : "...It's a fair way. I got quite good at it.");
        s.then(() -> {
            if (!Reborn.go(p.server, Beat.NOON)) return;
            for (ServerPlayer q : p.serverLevel().players()) for (ResourceLocation power : List.of(NewPowers.AURORA, NewPowers.SUNBORN)) if (NewPowers.wields(q, power) && NewPowers.level(q, power) < LastNightGeometry.LEVEL)
                q.sendSystemMessage(Component.translatable("reborn.heroesevolved.last.level", com.jayptucker.heroesevolved.newpower.Choices.label(power), LastNightGeometry.LEVEL).withStyle(ChatFormatting.GOLD));
        });
        back.accept(s);
    }

    private static void step(MinecraftServer server, Night n) {
        if (server.getTickCount() % 20 == 0) hold(server);
        Film film = n.film();
        if (film != null) {
            if (n.part != Part.PULLS || n.t >= LastNightGeometry.Pulls.LURCHES) n.ran++;
            if (plays(n, film)) filmed(server, n);
            return;
        }
        n.ran++;
        fights(server, n);
    }
    /** It is midnight, and it goes on being. */
    private static void hold(MinecraftServer server) {
        ServerLevel clock = server.overworld();
        long now = clock.getDayTime(), hour = Math.floorMod(now, Days.DAY);
        // (By day, or before it: the night they are in. After it: that night still.)
        if (hour != MIDNIGHT) clock.setDayTime(now - hour + MIDNIGHT);
    }

    // ------------------------------------------------------------------
    // It begins
    // ------------------------------------------------------------------

    private static void begin(Night n, Collection<ServerPlayer> round) {
        MinecraftServer server = n.world.getServer();
        night = n;
        Gathering.stop();
        for (ServerPlayer p : round) n.everyone.put(p.getUUID(), p);
        if (n.show) { film(n, n.part); return; }
        hold(server);
        Masts.gone();
        for (MeridianGuard g : DeepHall.guards(n.world, n.site)) g.standDown();
        RebornData data = RebornData.get(server);
        if (data.flag(UP)) { n.growths = 2; n.part = Part.LIGHT; light(n, false); }
        else if (data.flag(SEEN) || !Cutscenes.on(Cutscene.PULLS)) yard(n);
        else film(n, Part.PULLS);
    }

    // ------------------------------------------------------------------
    // The films
    // ------------------------------------------------------------------

    /** Who does what in them: the first of those who are there with each power, or -1. */
    private static List<Integer> roles(Night n) {
        List<Integer> out = new ArrayList<>();
        for (ResourceLocation power : List.of(NewPowers.AURORA, NewPowers.SUNBORN, NewPowers.WORLDWALKING, NewPowers.REDSHIFT))
            out.add(n.watching.values().stream().filter(p -> NewPowers.wields(p, power)).findFirst().map(ServerPlayer::getId).orElse(-1));
        // (Where an admin lets anybody past, or it is only being shown: whoever there is stands in for whoever there isn't.)
        List<ServerPlayer> free = new ArrayList<>(n.watching.values().stream().filter(p -> !out.contains(p.getId())).toList());
        for (int i = 0; i < out.size() && !free.isEmpty(); i++) if (out.get(i) < 0) out.set(i, free.removeFirst().getId());
        return out;
    }
    private static void film(Night n, Part part) {
        n.part = part;
        n.t = -1;
        n.watching.clear();
        Film film = n.film();
        if (GuyFight.now() != null) GuyFight.now().aside(true);
        away(n);
        n.pressed = null;
        List<ServerPlayer> all = n.everyone.values().stream().filter(p -> !p.hasDisconnected() && p.isAlive() && (there(n, p) || n.shop.containsKey(p.getUUID()))).toList();
        n.shop.clear();
        for (ServerPlayer p : all) {
            if (Dialogue.of(p) != null) Dialogue.end(Dialogue.of(p));
            if (!n.show) TimeIntroService.suspendPowers(p);
            LastCut.down(p);
            p.closeContainer();
            if (p.isSleeping()) p.stopSleeping();
            n.watching.put(p.getUUID(), p);
        }
        List<Integer> roles = roles(n);
        int i = 0, k = 0;
        for (ServerPlayer p : all) {
            int role = roles.indexOf(p.getId());
            Vec3 at = film == Film.PULLS ? LastNightGeometry.crowd(i) : role == LastNightPayload.AURORA ? LastNightGeometry.AURORA : role == LastNightPayload.SUNBORN ? LastNightGeometry.SUNBORN
                    : film == Film.CLIMBS ? LastNightGeometry.yard(k++) : LastNightGeometry.on(k++);
            Vec3 look = film == Film.PULLS ? LastNightGeometry.CROWN : film == Film.CLIMBS ? LastNightGeometry.CENTRE : LastNightGeometry.DOOR;
            Gathering.put(p, n.world, LastNightGeometry.at(n.site, at), LastNightGeometry.at(n.site, look));
            i++;
        }
        shows(n, true);
        LastNightPayload told = new LastNightPayload(film.ordinal(), n.world.getGameTime() + 1, n.site.origin(), n.site.turn().ordinal(), all.stream().map(ServerPlayer::getId).toList(), roles);
        for (ServerPlayer p : n.watching.values()) PacketDistributor.sendToPlayer(p, told);
    }
    /** One tick of one; true once it is over. */
    private static boolean plays(Night n, Film film) {
        n.t++;
        n.watching.values().removeIf(p -> p.hasDisconnected() || !p.isAlive() || p.level() != n.world);
        for (ServerPlayer p : n.watching.values()) { p.fallDistance = 0; LastCut.down(p); }
        for (Line l : film.lines()) if (l.at() == n.t) says(n, l);
        cues(n, film);
        return n.watching.isEmpty() || n.t >= film.end();
    }
    /** What the people in it do, and where they are for it: it is cut, so nobody is seen to get there. */
    private static void cues(Night n, Film film) {
        if (film == Film.PULLS && n.t == LastNightGeometry.Pulls.LURCHES + 2)
            for (ServerPlayer p : n.watching.values()) ArmPosePayload.show(p, ArmPose.RS_LOOK_UP, LastNightGeometry.Pulls.SEES - LastNightGeometry.Pulls.LURCHES);
        if (film != Film.HOLDS) return;
        List<Integer> roles = n.t == 1 || n.t == Holds.STEPS || n.t == Holds.FALLS || n.t == Holds.CAUGHT || n.t == Holds.TWO ? roles(n) : List.of();
        int aside = 0;
        if (!roles.isEmpty()) for (ServerPlayer p : n.watching.values()) {
            int role = roles.indexOf(p.getId());
            boolean two = role == LastNightPayload.AURORA || role == LastNightPayload.SUNBORN;
            if (n.t == 1 && two) ArmPosePayload.show(p, ArmPose.RB_HOLDS, Holds.TWO);
            if (n.t == Holds.STEPS && role == LastNightPayload.WALKER) { put(n, p, LastNightGeometry.TAKES, LastNightGeometry.AT_DOOR.add(1.6, 0, 1.4)); ArmPosePayload.show(p, ArmPose.RB_TAKE, Holds.FALLS - Holds.STEPS); }
            if (n.t == Holds.FALLS && !two && role != LastNightPayload.RUNNER) put(n, p, LastNightGeometry.aside(aside++), LastNightGeometry.OFF_IT);
            if (n.t == Holds.CAUGHT && role == LastNightPayload.RUNNER) { put(n, p, LastNightGeometry.UNDER, LastNightGeometry.LAID); ArmPosePayload.show(p, ArmPose.RB_BESIDE, Holds.END - Holds.CAUGHT); }
            if (n.t == Holds.TWO && two) {
                Vec3 at = role == LastNightPayload.AURORA ? LastNightGeometry.HERS : LastNightGeometry.THEIRS;
                put(n, p, at, at.add(-20, 9, 0));
                ArmPosePayload.show(p, ArmPose.RB_GIVES, Holds.END - Holds.TWO);
            }
        }
    }
    private static void put(Night n, ServerPlayer p, Vec3 at, Vec3 look) { Gathering.put(p, n.world, LastNightGeometry.at(n.site, at), LastNightGeometry.at(n.site, look)); }
    private static void says(Night n, Line l) {
        Collection<ServerPlayer> all = n.watching.values();
        boolean radio = !l.here() && l.who() != Who.GUYNORMAN && l.who() != Who.WALKER;
        if (l.who() != Who.GUYNORMAN && l.who() != Who.WALKER && l.who() != Who.THERESA && !OldPeter.here(n.world.getServer())) return;
        Speech.cut(all);
        Integer walker = l.who() == Who.WALKER ? roles(n).get(LastNightPayload.WALKER) : null;
        for (ServerPlayer p : all) {
            if (radio) Radios.crackle(p);
            Component name = switch (l.who()) {
                case GUYNORMAN -> NightCall.name(Role.GUYNORMAN);
                case THERESA -> radio ? Component.translatable("reborn.heroesevolved.radio_theresa").withStyle(Role.THERESA.color) : NightCall.name(Role.THERESA);
                case PETER -> radio ? Radios.peter() : NightCall.name(Role.PETER_OLD);
                case CLAIRE -> radio ? Radios.claire() : NightCall.name(Role.CLAIRE_FALLEN);
                case WALKER -> n.world.getEntity(walker) instanceof ServerPlayer w ? w.getDisplayName().copy().withStyle(ChatFormatting.AQUA) : Component.empty();
            };
            Speech.voice(p, name, l.who() == Who.THERESA ? 108 : l.who() == Who.WALKER ? 90 : NightCall.voice(l.who() == Who.GUYNORMAN ? Role.GUYNORMAN : l.who() == Who.PETER ? Role.PETER_OLD : Role.CLAIRE_FALLEN),
                    Component.literal(l.text()), false);
        }
    }
    /** One of them is over, or everybody has skipped it. */
    private static void filmed(MinecraftServer server, Night n) {
        for (ServerPlayer p : n.watching.values()) if (!p.hasDisconnected()) PacketDistributor.sendToPlayer(p, LastNightPayload.STOP);
        Speech.cut(n.watching.values());
        n.watching.clear();
        switch (n.part) {
            case PULLS -> { RebornData.get(server).flag(SEEN, true); yard(n); }
            case CLIMBS -> light(n, true);
            default -> over(server, n);
        }
    }
    /** {@code p} has skipped it: it goes on for the others, and is over once everybody has. */
    public static void skipped(ServerPlayer p) { if (night != null && night.watching.remove(p.getUUID()) != null) Speech.cut(List.of(p)); }

    // ------------------------------------------------------------------
    // Two halves at once
    // ------------------------------------------------------------------

    /** He is down in the yard and the two of them are up at the rings. */
    private static void yard(Night n) {
        n.part = Part.YARD;
        n.t = -1;
        placed(n, false);
        GuyFight.lastNight(n.world, NoonGeometry.centre(n.site), NoonGeometry.tower(n.site), fighters(n), Math.min(2, n.growths + 1), new Shield(n));
        for (ServerPlayer p : there(n)) p.sendSystemMessage(Component.translatable(role(p) != 0 ? "reborn.heroesevolved.last.shield" : "reborn.heroesevolved.last.fight", Component.keybind("key.sneak")).withStyle(ChatFormatting.GOLD));
        shows(n, true);
    }
    /** The arm has taken him up: the rail is gone, there is a floor of light out from it, and all of them are on it. */
    private static void light(Night n, boolean filmed) {
        n.part = Part.LIGHT;
        n.t = -1;
        RebornData.get(n.world.getServer()).flag(UP, true);
        floor(n);
        placed(n, true);
        Vec3 centre = LastNightGeometry.at(n.site, LastNightGeometry.LIGHT), door = LastNightGeometry.at(n.site, LastNightGeometry.DOOR);
        GuyFight f = GuyFight.now();
        if (f == null || f.night() == null) f = GuyFight.lastNight(n.world, centre, NoonGeometry.tower(n.site), there(n), 2, new Shield(n));
        if (f != null) { f.aside(false); f.up(centre, LastNightGeometry.at(n.site, LastNightGeometry.HIS_PLACE), door); }
        for (ServerPlayer p : there(n)) p.sendSystemMessage(Component.translatable(role(p) != 0 ? "reborn.heroesevolved.last.shield_up" : "reborn.heroesevolved.last.fight_up").withStyle(ChatFormatting.GOLD));
        shows(n, true);
    }
    /** Everybody is where they belong. */
    private static void placed(Night n, boolean up) {
        int k = 0;
        for (ServerPlayer p : there(n)) place(n, p, up, role(p) == 0 ? k++ : k);
    }
    private static void place(Night n, ServerPlayer p, boolean up, int k) {
        int role = role(p);
        Vec3 at = role == 1 ? LastNightGeometry.AURORA : role == 2 ? LastNightGeometry.SUNBORN : up ? LastNightGeometry.on(k) : LastNightGeometry.yard(k);
        // (Two may have the same power: the second stands beside the first.)
        boolean taken = role != 0 && there(n).stream().anyMatch(q -> q != p && q.position().distanceToSqr(LastNightGeometry.at(n.site, at)) < .5);
        Vec3 on = taken ? at.add(0, 0, role == 1 ? 1.4 : -1.4) : at;
        Gathering.put(p, n.world, LastNightGeometry.at(n.site, on), LastNightGeometry.at(n.site, role != 0 ? LastNightGeometry.LIGHT : up ? LastNightGeometry.DOOR : LastNightGeometry.CENTRE));
    }
    /** 1 for whoever spreads it, 2 for whoever feeds it, 0 for everybody else. */
    static int role(ServerPlayer p) { return NewPowers.wields(p, NewPowers.AURORA) ? 1 : NewPowers.wields(p, NewPowers.SUNBORN) ? 2 : 0; }
    /** What the tracker tells {@code p} for as long as it is being played, or null when there is nothing of theirs to do in it. */
    static @Nullable String track(ServerPlayer p) {
        Night n = night;
        if (n == null || n.show || n.part != Part.YARD && n.part != Part.LIGHT || !n.everyone.containsKey(p.getUUID())) return null;
        return inShop(p) ? "Go back through his door" : role(p) != 0 ? "Fill your end of the shield" : n.part == Part.YARD ? "Keep him off the lights" : "Keep him off the two of them";
    }
    private static List<ServerPlayer> there(Night n) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : n.world.players()) if (there(n, p) && !Cutscenes.showing(p)) { n.everyone.put(p.getUUID(), p); out.add(p); }
        return out;
    }
    private static List<ServerPlayer> fighters(Night n) { return there(n).stream().filter(p -> role(p) == 0 || n.world.players().size() == 1).toList(); }

    private static void fights(MinecraftServer server, Night n) {
        GuyFight f = GuyFight.now();
        if (f == null || f.night() == null) { lost(server, n, "gone"); return; }
        if (left() == 0) { lost(server, n, "late"); return; }
        int now = server.getTickCount();
        List<ServerPlayer> all = there(n);
        shop(n, now);
        if (n.ran % 5 == 0) falls(n, all);
        // Whoever it takes, in the yard or in the shop; and anybody at all on their feet.
        if (n.ran % 10 == 0) {
            List<ServerPlayer> still = new ArrayList<>(all);
            for (UUID id : n.shop.keySet()) { ServerPlayer p = n.everyone.get(id); if (p != null && !p.hasDisconnected() && !still.contains(p)) still.add(p); }
            boolean up = all.stream().anyMatch(p -> !n.shop.containsKey(p.getUUID())), enough = Team.enough(server, still, Team.Quest.LAST);
            if (!enough && n.alone % 200 == 0) Team.may(server, all, Team.Quest.LAST);
            n.alone = up && enough ? 0 : n.alone + 10;
            if (n.alone >= LastNightGeometry.ALONE) { lost(server, n, up ? "gone" : "down"); return; }
        }
        shield(n, f, all);
        presses(n, f, all);
        they(n, all);
        if (n.ran % 5 == 0) shows(n, false);
        lines(n, f, all);
    }

    // ---- the shield

    /** 1 in Aurora's place, 2 in Sunborn's, 0 in neither. */
    static int ring(Site site, Vec3 at) {
        for (int i = 1; i <= 2; i++) {
            Vec3 c = LastNightGeometry.at(site, i == 1 ? LastNightGeometry.AURORA : LastNightGeometry.SUNBORN);
            if (Math.abs(at.y - c.y) < 3 && NoonGeometry.flat(at, c) <= LastNightGeometry.RING + .3) return i;
        }
        return 0;
    }
    /** What a cast of {@code p}'s is worth in {@code ring}: only their own power goes into it, unless an admin lets anybody in. */
    private static boolean feeds(ServerPlayer p, int ring) { return role(p) == ring || role(p) == 0 && Team.anyone(p.server); }

    /** {@code p} used {@code power} for {@code cost} ({@code turning/Turning}): in one of the two places, it goes into the shield. Whether it did. */
    public static boolean used(ServerPlayer p, ResourceLocation power, int cost) {
        Night n = night;
        if (n == null || n.show || n.film() != null || cost <= 0 || p.level() != n.world) return false;
        int ring = ring(n.site, p.position());
        if (ring == 0 || !(power.equals(ring == 1 ? NewPowers.AURORA : NewPowers.SUNBORN) || Team.anyone(p.server))) return false;
        feed(n, ring, cost);
        SetPiecePayload.sendSeeded(n.world, Piece.NOON_FEED, p.getEyePosition().add(p.getLookAngle().scale(.6)).add(0, -.3, 0), NoonGeometry.tower(n.site), 1, null, 0, ring);
        sound(n, p.position(), SoundEvents.AMETHYST_BLOCK_CHIME, 1.6F, (ring == 1 ? .7F : 1.05F) + .25F * (ring == 1 ? n.aurora : n.sunborn));
        return true;
    }
    private static void feed(Night n, int ring, float worth) {
        if (n.growths >= LastNightGeometry.GROWTHS) return;
        GuyFight f = GuyFight.now();
        if (f != null && f.night() != null && f.night().has()) worth *= LastNightGeometry.HELD;
        float share = worth / LastNightGeometry.FILL[n.growths];
        if (ring == 1) n.aurora = Mth.clamp(n.aurora + share, 0, 1); else n.sunborn = Mth.clamp(n.sunborn + share, 0, 1);
    }
    private static void shield(Night n, GuyFight f, List<ServerPlayer> all) {
        if (n.growths >= LastNightGeometry.GROWTHS) return;
        if (n.ran % 20 == 0) {
            boolean one = false, two = false;
            for (ServerPlayer p : all) {
                int ring = ring(n.site, p.position());
                if (ring == 0 || !feeds(p, ring)) continue;
                one |= ring == 1;
                two |= ring == 2;
                if (p.isCrouching()) feed(n, ring, LastNightGeometry.HAND);
            }
            // A full one holds. One that isn't, with nobody at it, runs back.
            float leak = LastNightGeometry.LEAKS / LastNightGeometry.FILL[n.growths];
            if (!one && n.aurora < 1) n.aurora = Math.max(0, n.aurora - leak);
            if (!two && n.sunborn < 1) n.sunborn = Math.max(0, n.sunborn - leak);
        }
        if (n.aurora < 1 || n.sunborn < 1) return;
        // It is full. It only grows once he is as far as that: until then it waits for them.
        if (f.part() <= n.growths) {
            if (n.said.add("waits" + n.growths)) for (ServerPlayer p : all) if (role(p) != 0) p.displayClientMessage(Component.translatable("reborn.heroesevolved.last.full").withStyle(ChatFormatting.GREEN), true);
            return;
        }
        grows(n, f);
    }
    /** It grows; its light comes down through the tower, and there is none left in his arm. */
    private static void grows(Night n, GuyFight f) {
        n.growths++;
        if (n.growths < LastNightGeometry.GROWTHS) n.aurora = n.sunborn = 0;
        Vec3 mirror = NoonGeometry.tower(n.site);
        sound(n, mirror, SoundEvents.BEACON_ACTIVATE, 6, .5F + .15F * n.growths);
        sound(n, mirror, SoundEvents.CONDUIT_ACTIVATE, 6, .6F);
        f.dark();
        shows(n, true);
        List<ServerPlayer> all = there(n);
        for (ServerPlayer p : all) p.displayClientMessage(Component.translatable("reborn.heroesevolved.last.grew." + n.growths).withStyle(ChatFormatting.GREEN), true);
        radio(n, "grew" + n.growths, n.growths == 1 ? Who.CLAIRE : Who.PETER, switch (n.growths) {
            case 1 -> "Whoa. Okay! It's over the whole yard! It's like being inside a bottle!";
            case 2 -> "That's over the town. That's over me. ...Hello.";
            default -> "That's it, that's all he asked for. It only wants letting go of. Get him off that balcony first!";
        });
    }
    /** What of it every game is told. */
    private static void shows(Night n, boolean now) {
        GuyFight f = GuyFight.now();
        ShieldPayload p = new ShieldPayload(true, n.site.origin(), n.site.turn().ordinal(), n.growths, Math.round(n.aurora * 200) / 200F, Math.round(n.sunborn * 200) / 200F, f != null && f.night() != null && f.night().has(),
                n.part == Part.LIGHT || n.part == Part.HOLDS);
        if (!now && p.equals(n.told)) return;
        n.told = p;
        for (ServerPlayer q : n.show ? n.watching.values() : n.world.players()) PacketDistributor.sendToPlayer(q, p);
    }

    // ---- what comes down on it

    /** The flare presses through where one of them is standing: it is seen first. */
    private static void presses(Night n, GuyFight f, List<ServerPlayer> all) {
        if (n.pressed != null) {
            if (n.ran < n.lands) return;
            SetPiecePayload.sendSeeded(n.world, Piece.NOON_RING, n.pressed, n.pressed, (float) LastNightGeometry.PRESSED, null, 0, 0);
            sound(n, n.pressed, SoundEvents.FIRECHARGE_USE, 1.6F, .6F);
            for (ServerPlayer p : all) if (Math.abs(p.getY() - n.pressed.y) < 3 && NoonGeometry.flat(p.position(), n.pressed) < LastNightGeometry.PRESSED + .2 && !p.isCreative()) {
                p.hurt(HazardDamage.source(n.world, HazardDamage.SOLAR_FLARE), LastNightGeometry.PRESS_HURT);
                p.igniteForSeconds(2);
            }
            n.pressed = null;
            n.presses = LastNightGeometry.PRESSES;
            return;
        }
        if (--n.presses > 0) return;
        List<ServerPlayer> at = all.stream().filter(p -> ring(n.site, p.position()) != 0).toList();
        if (at.isEmpty()) { n.presses = 40; return; }
        n.pressed = at.get(n.world.random.nextInt(at.size())).position();
        n.lands = n.ran + LastNightGeometry.WARNS;
        SetPiecePayload.sendSeeded(n.world, Piece.NOON_RING_MARK, n.pressed, n.pressed, (float) LastNightGeometry.PRESSED, null, 0, LastNightGeometry.WARNS);
        com.jayptucker.heroesevolved.combat.Telegraphs.circle(n.world, n.pressed, LastNightGeometry.PRESSED, LastNightGeometry.WARNS);
        sound(n, n.pressed, SoundEvents.BEACON_POWER_SELECT, 1.2F, .6F);
    }
    /** Now and then two of them step out of the dark to pull the two apart. They keep well away from him, so none come once he is up there. */
    private static void they(Night n, List<ServerPlayer> all) {
        n.they.removeIf(e -> !e.isAlive() || e.isRemoved());
        if (n.part != Part.YARD || --n.steps > 0) return;
        n.steps = LastNightGeometry.STEPS_OUT;
        List<ServerPlayer> at = all.stream().filter(p -> role(p) != 0 && LastNightGeometry.up(in(n, p.position()))).toList();
        for (int i = 0; i < at.size() && n.they.size() < LastNightGeometry.AT_ONCE; i++) {
            Vec3 on = null;
            int from = n.world.random.nextInt(LastNightGeometry.OUT_OF.length);
            for (int j = 0; j < LastNightGeometry.OUT_OF.length && on == null; j++) {
                Vec3 w = LastNightGeometry.at(n.site, LastNightGeometry.OUT_OF[(from + j) % LastNightGeometry.OUT_OF.length]);
                if (n.world.noCollision(new AABB(w.x - .4, w.y + .05, w.z - .4, w.x + .4, w.y + 2.9, w.z + .4))) on = w;
            }
            EndbornEntity e = on == null ? null : ModEntities.ENDBORN.get().create(n.world);
            if (e == null) return;
            e.kind(EndbornEntity.Kind.STRIDER).ofScene();
            e.place(on, Girders.yaw(at.get(i).position().subtract(on)));
            MobScaling.keepPace(e);
            e.post(on, at.get(i));
            n.world.addFreshEntity(e);
            e.setTarget(at.get(i));
            n.they.add(e);
            SetPiecePayload.sendSeeded(n.world, Piece.ENDBORN_GONE, on, on.add(0, 6, 0), e.getBbHeight(), null, 0, 0);
            sound(n, on, SoundEvents.ENDERMAN_TELEPORT, 1, .6F);
        }
        if (!n.they.isEmpty()) radio(n, "they", Who.CLAIRE, "There's something tall behind you! Up there! Behind you!");
    }
    private static void away(Night n) { n.they.forEach(e -> { if (e.isAlive() && !e.isRemoved()) e.away(); }); n.they.clear(); }

    // ---- who goes down, and who goes over

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void dies(LivingDeathEvent event) {
        Night n = night;
        if (n == null || n.show || n.film() != null || !(event.getEntity() instanceof ServerPlayer p) || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY) || !there(n, p)) return;
        event.setCanceled(true);
        down(n, p);
    }
    /** {@code p} would have died of it: they are at Peter's, and the door lets them back in a while. */
    private static void down(Night n, ServerPlayer p) {
        p.setHealth(p.getMaxHealth() * .6F);
        p.removeAllEffects();
        p.clearFire();
        if (n.shop.containsKey(p.getUUID())) return;
        OldPeter.Front shop = OldPeter.front(p.server);
        // (No shop to go to: a breath at the gate.)
        Vec3 out = shop == null ? null : Vec3.atLowerCornerOf(shop.out().getNormal());
        Vec3 to = shop == null ? LastNightGeometry.at(n.site, LastNightGeometry.crowd(n.shop.size())) : Vec3.atBottomCenterOf(shop.door()).subtract(out.scale(1.8 + .8 * (n.shop.size() % 2)));
        n.shop.put(p.getUUID(), p.server.getTickCount() + LastNightGeometry.IN_SHOP);
        // The door is on this night from the other side too: turned in the shop, the hilt opens on it at once.
        if (NewPowers.wields(p, NewPowers.WORLDWALKING)) {
            WalkerData data = WalkerData.get(p.server);
            WalkerData.Walker w = data.of(p.getUUID());
            Vec3 back = LastNightGeometry.at(n.site, n.part == Part.LIGHT ? LastNightGeometry.on(2) : LastNightGeometry.yard(0));
            w.from = GlobalPos.of(n.world.dimension(), BlockPos.containing(back));
            w.fromYaw = GuyFight.now() == null ? 0 : (float) Math.toDegrees(Mth.atan2(-(GuyFight.now().centre().x - back.x), GuyFight.now().centre().z - back.z));
            data.setDirty();
        }
        Gathering.put(p, n.world, to, shop == null ? NoonGeometry.centre(n.site) : to.subtract(out.scale(4)));
        sound(n, p.position(), SoundEvents.WOODEN_DOOR_CLOSE, 1, .9F);
        p.sendSystemMessage(Component.translatable("reborn.heroesevolved.last.shop", LastNightGeometry.IN_SHOP / 20).withStyle(ChatFormatting.GRAY));
        if (OldPeter.here(p.server)) Speech.aside(p, NightCall.name(Role.PETER_OLD), switch (n.shop.size() % 3) {
            case 1 -> "You're all right. You're in my shop. Drink that. No, all of it.";
            case 2 -> "Sit. Don't argue, I've had worse than you on this floor. Get your breath.";
            default -> "Up you come. Are they holding? Is it holding?";
        });
    }
    /** Whoever has had their breath is let back, and whoever has found their own way is back already. */
    private static void shop(Night n, int now) {
        OldPeter.Front shop = n.shop.isEmpty() ? null : OldPeter.front(n.world.getServer());
        for (Map.Entry<UUID, Integer> e : List.copyOf(n.shop.entrySet())) {
            ServerPlayer p = n.everyone.get(e.getKey());
            // (Whoever has gone altogether is let back when they are here again: they wake where they were, in the shop.)
            if (p == null || p.hasDisconnected()) continue;
            boolean back = shop != null && there(n, p);
            if (!back && now < e.getValue()) continue;
            n.shop.remove(e.getKey());
            GuyFight.back(p);
            if (!back) { place(n, p, n.part == Part.LIGHT, 2 + n.shop.size()); sound(n, p.position(), SoundEvents.WOODEN_DOOR_OPEN, 1, .9F); }
        }
    }
    /** Over the edge of the light, or down off the balcony: back where they stood. */
    private static void falls(Night n, List<ServerPlayer> all) {
        for (ServerPlayer p : all) {
            if (n.shop.containsKey(p.getUUID()) || p.isCreative()) continue;
            boolean low = in(n, p.position()).y < LastNightGeometry.UP - 3;
            if (!low || n.part == Part.YARD && role(p) == 0) continue;
            // (The two of them may have gone down the stairs to lend a hand: they are wanted up there.)
            if (n.part == Part.YARD && (!p.onGround() || ++n.ups < 12)) continue;
            n.ups = 0;
            place(n, p, n.part == Part.LIGHT, all.indexOf(p));
            p.displayClientMessage(Component.translatable(n.part == Part.LIGHT ? "reborn.heroesevolved.last.fell" : "reborn.heroesevolved.last.wanted").withStyle(ChatFormatting.GOLD), true);
            sound(n, p.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 1, 1.4F);
        }
    }
    private static Vec3 in(Night n, Vec3 at) { return NoonTower.in(n.site, at); }

    // ---- what is said over it

    private static void lines(Night n, GuyFight f, List<ServerPlayer> all) {
        if (n.part == Part.YARD && n.ran == 20 * 14) radio(n, "first", Who.PETER, "The two of you up top: everything you've got, straight into it. The rest of you, keep him off the lights!");
        if (n.part == Part.YARD && f.part() == 2) radio(n, "two", Who.CLAIRE, "He keeps saying it's nearly six. It's midnight. It's bright as anything, and it's midnight.");
        if (n.part == Part.LIGHT && n.growths < LastNightGeometry.GROWTHS) radio(n, "up", Who.PETER, "Don't let him at that door. ...It doesn't open. He knows it doesn't open.");
        long left = left();
        if (left < 5 * 60_000) radio(n, "five", Who.PETER, "Five minutes. I can hear it. It's making the jars ring.");
        if (left < 60_000) radio(n, "one", Who.PETER, "One minute. ...Come on. Come on, the pair of you.");
    }
    private static void radio(Night n, String id, Who who, String line) {
        if (!n.said.add(id) || !OldPeter.here(n.world.getServer())) return;
        for (ServerPlayer p : there(n)) { Radios.crackle(p); Speech.aside(p, who == Who.PETER ? Radios.peter() : Radios.claire(), line); }
    }

    /** What he has over him, as his fight asks it. */
    private record Shield(Night n) implements GuyNight.Shield {
        @Override public boolean open(int part) { return n.growths >= part; }
        @Override public void carried(ServerPlayer p) { down(n, p); }
        @Override public void climbs() { ups(n); }
        @Override public void beaten() { beaten = true; }
        @Override public void lets(boolean all) {
            if (all) radio(n, "wound" + n.ran, Who.CLAIRE, "That one's gone out! He's wound the whole thing in!"); else radio(n, "lets" + (n.growths + 1), Who.CLAIRE, "He's let go! It's back up!");
        }
    }
    /** Each asked for in the middle of his own tick, and done at the start of the next of this. */
    private static boolean climbs, beaten;
    private static void ups(Night n) { climbs = true; }

    @SubscribeEvent
    public static void after(ServerTickEvent.Pre event) {
        boolean up = climbs, down = beaten;
        climbs = beaten = false;
        Night n = night;
        if (n == null || n.show || n.film() != null || !up && !down) return;
        if (down) { if (Cutscenes.on(Cutscene.HOLDS)) film(n, Part.HOLDS); else over(event.getServer(), n); }
        else if (n.part == Part.YARD) { if (Cutscenes.on(Cutscene.CLIMBS)) film(n, Part.CLIMBS); else light(n, false); }
    }

    // ------------------------------------------------------------------
    // The floor of light
    // ------------------------------------------------------------------

    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    /** The rail is gone, and there is something under the light that they can stand on. */
    private static void floor(Night n) {
        RebornData data = RebornData.get(n.world.getServer());
        for (int z = LastNightGeometry.RAIL_FROM + 1; z < LastNightGeometry.RAIL_TO; z++) change(n, data, LastNightGeometry.at(n.site, LastNightGeometry.RAIL + .5, LastNightGeometry.UP + .5, z + .5), Blocks.AIR.defaultBlockState(), false);
        int r = (int) Math.ceil(LastNightGeometry.WIDE);
        for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) if (x * x + z * z <= LastNightGeometry.WIDE * LastNightGeometry.WIDE)
            change(n, data, LastNightGeometry.at(n.site, LastNightGeometry.LIGHT.x + x, LastNightGeometry.UP - .5, LastNightGeometry.LIGHT.z + z), Blocks.BARRIER.defaultBlockState(), true);
    }
    private static void change(Night n, RebornData data, Vec3 where, BlockState to, boolean onlyAir) {
        BlockPos at = BlockPos.containing(where);
        BlockState was = n.world.getBlockState(at);
        if (onlyAir ? !was.isAir() : was.isAir()) return;
        data.keep(at, was);
        n.world.setBlock(at, to, QUIET);
    }

    // ------------------------------------------------------------------
    // It is over
    // ------------------------------------------------------------------

    /** It has to be done again, from the yard or from the balcony, whichever they had got to. */
    private static void lost(MinecraftServer server, Night n, String why) {
        List<ServerPlayer> all = new ArrayList<>();
        for (ServerPlayer p : n.everyone.values()) if (!p.hasDisconnected()) all.add(p);
        stop();
        again = server.getTickCount() + AGAIN;
        // (Whoever is on the light when it goes is on the ground under it.)
        for (ServerPlayer p : all) if (there(n, p) && in(n, p.position()).y > LastNightGeometry.UP - 2 && in(n, p.position()).x < LastNightGeometry.RAIL + .5)
            Gathering.put(p, n.world, LastNightGeometry.at(n.site, LastNightGeometry.crowd(all.indexOf(p))), NoonGeometry.centre(n.site));
        for (ServerPlayer p : all) p.sendSystemMessage(Component.translatable("reborn.heroesevolved.last.lost." + why).withStyle(ChatFormatting.GRAY));
    }
    /** It is done: it held for as long as it held. */
    private static void over(MinecraftServer server, Night n) {
        List<ServerPlayer> all = there(n);
        stop();
        int k = 0;
        for (ServerPlayer p : all) {
            int role = role(p);
            // The two of them where they went down, and the rest round them.
            Vec3 at = role == 1 ? LastNightGeometry.AURORA : role == 2 ? LastNightGeometry.SUNBORN : LastNightGeometry.by(k++);
            Gathering.put(p, n.world, LastNightGeometry.at(n.site, at), LastNightGeometry.at(n.site, LastNightGeometry.PLATE));
            p.setHealth(p.getMaxHealth());
            Reborn.credit(p, Deed.HELD);
            if (role != 0) Worn.out(p, Worn.LASTS);
        }
        Reborn.credit(server, n.everyone.values(), Deed.HELD);
        Reborn.go(server, Beat.WORN);
        FlareWatch.follow(server);
        com.jayptucker.heroesevolved.turning.Turning.sync(server);
    }

    /** Whatever goes on of it stops, and the place is as it was. */
    static void stop() {
        Night n = night;
        night = null;
        climbs = beaten = false;
        if (n == null) return;
        if (GuyFight.now() != null && GuyFight.now().night() != null) GuyFight.stop();
        away(n);
        for (ServerPlayer p : n.watching.values()) if (!p.hasDisconnected()) PacketDistributor.sendToPlayer(p, LastNightPayload.STOP);
        for (ServerPlayer p : n.show ? n.watching.values() : n.world.players()) if (!p.hasDisconnected()) PacketDistributor.sendToPlayer(p, ShieldPayload.NONE);
        Speech.cut(n.watching.values());
        if (!n.show) NightTown.restore(n.world);
    }
    /** The story goes to {@code beat}, wherever it was. */
    static void to(MinecraftServer server, Beat beat) {
        stop();
        again = -1000;
        if (!beat.from(Beat.WORN)) { RebornData.get(server).flag(SEEN, false); RebornData.get(server).flag(UP, false); Worn.over(server); }
    }
    /** Whoever comes to the new world in the middle of it sees it over them. */
    private static void joins(net.minecraft.world.entity.player.Player who) { if (night != null && !night.show && who instanceof ServerPlayer p && p.level() == night.world) PacketDistributor.sendToPlayer(p, night.told); }
    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        // (Somebody who comes back is somebody else to the game.)
        if (night != null && event.getEntity() instanceof ServerPlayer p) night.everyone.computeIfPresent(p.getUUID(), (id, was) -> p);
        joins(event.getEntity());
    }
    @SubscribeEvent public static void crossed(PlayerEvent.PlayerChangedDimensionEvent event) { joins(event.getEntity()); }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { night = null; climbs = beaten = false; again = -1000; }

    private static void sound(Night n, Vec3 at, SoundEvent s, float volume, float pitch) { n.world.playSound(null, at.x, at.y, at.z, s, SoundSource.BLOCKS, volume, pitch); }

    // ------------------------------------------------------------------
    // The console
    // ------------------------------------------------------------------

    /** What is going on there, or "". */
    static String describe() {
        Night n = night;
        if (n == null) return "";
        if (n.show) return "somebody is being shown it";
        String over = n.shop.isEmpty() ? "" : " " + n.shop.size() + " of them in Peter's shop.";
        if (n.film() != null) return "a film plays (" + n.part.name().toLowerCase(java.util.Locale.ROOT) + ")";
        return (n.part == Part.YARD ? "he is in the yard" : "he is on the balcony") + "; the shield has grown " + n.growths + " of " + LastNightGeometry.GROWTHS + " times, Aurora's end " + Math.round(n.aurora * 100) + "%, Sunborn's "
                + Math.round(n.sunborn * 100) + "%; " + left() / 60_000 + " minutes left." + over + " " + GuyFight.status();
    }
    /** For the console: whatever is next of it, now. */
    static String skip(MinecraftServer server) {
        Night n = night;
        if (n != null && n.show) return "Somebody is being shown it.";
        if (Reborn.at(server, Beat.FOLLOWS)) { Reborn.go(server, Beat.NOON); return "Peter has sent them. It begins at Noonday, as soon as everybody is in the yard."; }
        if (!Reborn.at(server, Beat.NOON)) return "The story isn't at the last night: go to \"" + Beat.NOON.says + "\" first.";
        if (n == null) {
            ServerLevel world = NewWorld.world(server);
            Site site = world == null ? null : Noonday.site(server);
            if (site == null) return "There is no Noonday in this world.";
            List<ServerPlayer> round = Gathering.round(world, NoonGeometry.centre(site), ROUND);
            if (round.isEmpty()) return "Nobody is at Noonday. It begins as soon as somebody is.";
            begin(new Night(world, site, Part.PULLS, false), round);
            return "It has begun, with whoever is there.";
        }
        if (n.film() != null) { n.watching.clear(); return "The film is over."; }
        GuyFight f = GuyFight.now();
        if (f == null) return "He isn't there.";
        if (n.growths < f.part()) { n.aurora = n.sunborn = 1; grows(n, f); return "The shield has grown."; }
        if (n.part == Part.YARD && f.part() == 1) return GuyFight.nextPart();
        if (n.part == Part.YARD) { ups(n); return "The arm takes him up the tower."; }
        beaten = true;
        return "He is beaten.";
    }

    /** One of the three, shown to one player, for its own sake. */
    public static final class Showing implements Rehearsal {
        private final Part part;
        private @Nullable Night n;

        public Showing(Film film) { part = switch (film) { case PULLS -> Part.PULLS; case CLIMBS -> Part.CLIMBS; case HOLDS -> Part.HOLDS; }; }

        private static @Nullable Site site(ServerPlayer p) { return NewWorld.world(p.server) == null ? null : Noonday.site(p.server); }
        @Override public @Nullable String refuses(ServerPlayer p) { return playing() || GuyFight.now() != null ? "it is happening now" : site(p) == null ? "there is no Noonday in this world" : null; }
        @Override public @Nullable BlockPos where(ServerPlayer p) { Site site = site(p); return site == null ? null : BlockPos.containing(NoonGeometry.centre(site)); }
        @Override public void set(ServerPlayer p) {
            Site site = site(p);
            if (site != null) Cutscenes.place(p, NewWorld.world(p.server), LastNightGeometry.at(site, LastNightGeometry.crowd(0)), LastNightGeometry.yaw(site, LastNightGeometry.crowd(0), LastNightGeometry.CENTRE), 0);
        }
        @Override public void begin(ServerPlayer p) {
            Site site = site(p);
            if (site == null) return;
            n = new Night(p.serverLevel(), site, part, true);
            n.growths = part == Part.PULLS ? 0 : 2;
            LastNight.begin(n, List.of(p));
        }
        @Override public boolean tick(ServerPlayer p, int t) { return n == null || night != n || plays(n, n.film()); }
        @Override public void end(ServerPlayer p) { if (n != null && night == n) stop(); n = null; }
    }
}

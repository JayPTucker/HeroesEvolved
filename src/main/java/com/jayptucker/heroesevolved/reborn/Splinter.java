package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.cutscene.Cutscene;
import com.jayptucker.heroesevolved.cutscene.Cutscenes;
import com.jayptucker.heroesevolved.cutscene.Rehearsal;
import com.jayptucker.heroesevolved.endgame.BladeWounds;
import com.jayptucker.heroesevolved.endgame.LastCut;
import com.jayptucker.heroesevolved.network.GirdersPayload;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Pose;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Role;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.story.dialogue.Speech;
import com.jayptucker.heroesevolved.time.intro.TimeIntroService;
import com.jayptucker.heroesevolved.town.PictureHouse;
import com.jayptucker.heroesevolved.turning.Neighbour;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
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

import static com.jayptucker.heroesevolved.reborn.SteelGeometry.*;

/**
 * Guynorman takes the steel out (docs/volume-two-chapter-one.md, "The kitchen table"): the film {@link KitchenTable} begins with whenever
 * somebody at it has the pieces of Hiro's sword in them, on {@link SteelGeometry}'s beats. Everybody round the table sees it, its own words come
 * in the box as it goes, and he asks what happened to them as it ends. One piece comes out ({@link #OUT_OF_THEM}); it does so once: a talk
 * broken off after that begins again at his question.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Splinter {
    /** The flag of {@link RebornData}: the one piece that was coming is out. */
    static final String OUT_OF_THEM = "table:steel";
    /** After the last of it, before he asks: the picture is there again. */
    private static final int ASKS = END + 4;

    private static @Nullable Scene scene;
    private static @Nullable Runnable then;

    private Splinter() {}

    static final class Scene {
        final ServerLevel world;
        final PictureHouse.Spot lab;
        final @Nullable StoryActorEntity guy, lily;
        /** Whoever it is in, and then the rest. */
        final List<ServerPlayer> everyone;
        final Map<UUID, ServerPlayer> watching = new LinkedHashMap<>();
        final boolean show;
        int t = -1;

        Scene(ServerLevel world, PictureHouse.Spot lab, @Nullable StoryActorEntity guy, @Nullable StoryActorEntity lily, List<ServerPlayer> everyone, boolean show) {
            this.world = world;
            this.lab = lab;
            this.guy = guy;
            this.lily = lily;
            this.everyone = everyone;
            this.show = show;
        }
        Vec3 at(Vec3 in) { return lab.at(in.x, in.y, in.z); }
        ServerPlayer hurt() { return everyone.getFirst(); }
    }

    public static boolean playing() { return scene != null; }
    public static boolean watching(ServerPlayer p) { return scene != null && scene.watching.containsKey(p.getUUID()); }
    /** Ticks into it, or -1. */
    public static int ticks() { return scene == null ? -1 : scene.t; }

    /** Whether it is out of them already. */
    static boolean out(MinecraftServer server) { return RebornData.get(server).flag(OUT_OF_THEM); }

    /**
     * It plays for {@code round}, {@code hurt} on the table, and {@code then} is run when it is over: not if it is called off, nor if {@code hurt}
     * goes before the piece is out of them.
     */
    static void play(ServerLevel world, PictureHouse.Spot lab, List<ServerPlayer> round, ServerPlayer hurt, StoryActorEntity guy, @Nullable StoryActorEntity lily, Runnable after) {
        List<ServerPlayer> all = new ArrayList<>(round);
        all.remove(hurt);
        all.addFirst(hurt);
        scene = new Scene(world, lab, guy, lily, all, false);
        then = after;
        for (ServerPlayer p : all) {
            if (Dialogue.of(p) != null) Dialogue.end(Dialogue.of(p));
            TimeIntroService.suspendPowers(p);
            LastCut.down(p);
            p.closeContainer();
            scene.watching.put(p.getUUID(), p);
        }
        for (int i = 0; i < all.size(); i++) Gathering.put(all.get(i), world, scene.at(stands(i)), scene.at(GUYS));
        send(scene);
    }
    private static void send(Scene s) {
        GirdersPayload film = GirdersPayload.steel(s.world.getGameTime() + 1 - (s.t + 1), s.lab, s.guy == null ? -1 : s.guy.getId(), s.lily == null ? -1 : s.lily.getId(), s.everyone.stream().map(ServerPlayer::getId).toList());
        for (ServerPlayer p : s.watching.values()) PacketDistributor.sendToPlayer(p, film);
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        Scene s = scene;
        if (s == null || s.show) return;
        ServerPlayer hurt = s.hurt();
        // (With nobody on the table there is nothing to look at: it hasn't happened. Once the piece is out it goes on without them.)
        if (s.t < OUT && (hurt.hasDisconnected() || !hurt.isAlive() || hurt.level() != s.world)) { stop(); KitchenTable.stop(); return; }
        if (!step(s)) return;
        // (Everybody who saw to the end of it has seen it come out; and if nobody did, it has come out all the same.)
        comes(s);
        Runnable next = then;
        over();
        if (next != null) next.run();
    }

    private static boolean step(Scene s) {
        s.watching.values().removeIf(p -> p.hasDisconnected() || !p.isAlive() || p.level() != s.world);
        if (s.watching.isEmpty()) return true;
        int t = ++s.t;
        for (ServerPlayer p : s.watching.values()) { p.fallDistance = 0; LastCut.down(p); }
        // (For whoever isn't watching: he bends over them, and has a look, and stands up from it.)
        Pose now = t < LAID ? Pose.POINT : t < UP ? Pose.REACH : Pose.TALK;
        if (s.guy != null && s.guy.pose() != now) { s.guy.pose(now); s.guy.face(s.hurt().position()); }
        for (Line l : LINES) if (l.at() == t && s.guy != null) Speech.say(s.guy, s.guy.speakerName(), s.guy.voice(), l.text(), false, s.watching.values());
        if (t == OUT) comes(s);
        return t >= ASKS;
    }
    /** It is out of them, and the others are out of sight. */
    private static void comes(Scene s) {
        if (s.show || out(s.world.getServer())) return;
        RebornData.get(s.world.getServer()).flag(OUT_OF_THEM, true);
        BladeWounds.over(s.hurt());
    }

    /** {@code p} skipped it on their screen: they are told what they would have seen. */
    public static void skipped(ServerPlayer p) {
        if (scene == null || scene.watching.remove(p.getUUID()) == null) return;
        Speech.cut(List.of(p));
        p.sendSystemMessage(Component.translatable("reborn.heroesevolved.splinter.skipped").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
    }

    private static void over() {
        scene = null;
        then = null;
    }

    /** It is called off where it is. */
    static void stop() {
        if (scene == null) return;
        for (ServerPlayer p : scene.watching.values()) PacketDistributor.sendToPlayer(p, GirdersPayload.STOP);
        Speech.cut(scene.watching.values());
        over();
    }

    /** How it stands, for the console's status. */
    static String describe() { return scene == null ? "" : scene.t < OUT ? "he is taking the steel out of " + scene.hurt().getGameProfile().getName() : "the piece is out of " + scene.hurt().getGameProfile().getName(); }

    /** Shown to one player, for its own sake: it is them on the table, with a Guynorman of its own to do the talking. */
    public static final class Showing implements Rehearsal {
        private @Nullable Scene s;
        @Override public @Nullable String refuses(ServerPlayer p) {
            ServerLevel world = NewWorld.world(p.server);
            return world == null || TrackerScene.lab(world) == null ? "this world has no first town" : playing() || TrackerScene.playing() || KitchenTable.playing() || Supper.playing() ? "something is happening at his table now" : null;
        }
        @Override public void set(ServerPlayer p) {
            ServerLevel world = NewWorld.world(p.server);
            PictureHouse.Spot lab = TrackerScene.lab(world);
            Vec3 at = lab.at(stands(0).x, stands(0).y, stands(0).z);
            Cutscenes.place(p, world, at, Girders.yaw(lab.at(GUYS.x, GUYS.y, GUYS.z).subtract(at)), 0);
        }
        @Override public boolean ready(ServerPlayer p) {
            PictureHouse.Spot lab = TrackerScene.lab(p.serverLevel());
            return lab != null && p.serverLevel().isLoaded(BlockPos.containing(lab.at(GUYS.x, GUYS.y, GUYS.z)));
        }
        @Override public void begin(ServerPlayer p) {
            ServerLevel world = p.serverLevel();
            PictureHouse.Spot lab = TrackerScene.lab(world);
            if (lab == null) return;
            // (He is out of his own kitchen for it, if he is in it.)
            Neighbour.lend(true);
            if (Neighbour.guynorman() != null) Neighbour.guynorman().setInvisible(true);
            s = new Scene(world, lab, StoryActorEntity.spawn(world, Role.GUYNORMAN, lab.at(GUYS.x, FLOOR, GUYS.z), 0, HeroesEvolved.MOD_ID + "_shown"), null, List.of(p), true);
            s.watching.put(p.getUUID(), p);
            send(s);
        }
        @Override public boolean tick(ServerPlayer p, int t) { return s == null || step(s); }
        @Override public void end(ServerPlayer p) {
            if (s == null) return;
            if (s.guy != null) s.guy.discard();
            if (Neighbour.guynorman() != null) Neighbour.guynorman().setInvisible(false);
            Neighbour.lend(false);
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

    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { over(); }
}

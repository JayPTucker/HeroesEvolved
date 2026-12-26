package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.cutscene.Cutscene;
import com.jayptucker.heroesevolved.cutscene.Cutscenes;
import com.jayptucker.heroesevolved.cutscene.Rehearsal;
import com.jayptucker.heroesevolved.endgame.LastCut;
import com.jayptucker.heroesevolved.guynorman.GuyFight;
import com.jayptucker.heroesevolved.guynorman.GuyKite;
import com.jayptucker.heroesevolved.network.KitePayload;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.outpost.OutpostStructure;
import com.jayptucker.heroesevolved.reborn.KiteGeometry.Line;
import com.jayptucker.heroesevolved.reborn.KiteGeometry.Who;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Role;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.story.dialogue.Speech;
import com.jayptucker.heroesevolved.time.intro.TimeIntroService;
import com.jayptucker.heroesevolved.turning.Masts;
import com.jayptucker.heroesevolved.turning.NoonGeometry;
import com.jayptucker.heroesevolved.turning.Turning;
import com.jayptucker.heroesevolved.turning.TurningCommands;
import com.jayptucker.heroesevolved.turning.TurningData;
import com.jayptucker.heroesevolved.village.VillageTickets;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The third mast (docs/volume-two-chapter-two.md): the last of the three lights goes up, and Guynorman comes for it, because he thinks Lily is on the
 * end of it. The film of that, the fight in which he is made to let go ({@link GuyKite}), and the film of where he goes then. {@link KiteGeometry}
 * has the beats of both.
 * <p>
 * The story waits for it at {@link Beat#KITE}: whoever comes back to the mast while he has hold of its light finds him at it.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class ThirdMast {
    /** Whoever is this near the mast's foot is in it, and whoever comes this near wakes it. */
    static final double REACH = 40;
    /** In {@link RebornData}: they have seen him come. */
    static final String SEEN = "kite:seen";
    private static final double NOTICES = 26;

    private static @Nullable Scene scene;
    /** He has let go for the last time, and it only has to be said. */
    private static boolean free;

    private static final class Scene {
        final ServerLevel world;
        final OutpostStructure.Site site;
        final boolean goes, show;
        final List<ServerPlayer> everyone;
        final Map<UUID, ServerPlayer> watching = new LinkedHashMap<>();
        int t = -1;

        Scene(ServerLevel world, OutpostStructure.Site site, List<ServerPlayer> everyone, boolean goes, boolean show) {
            this.world = world;
            this.site = site;
            this.everyone = List.copyOf(everyone);
            this.goes = goes;
            this.show = show;
        }
    }

    private ThirdMast() {}

    public static boolean playing() { return scene != null; }
    /** Whether {@code p} is watching one of them now ({@code cutscene/CutsceneGuard}). */
    public static boolean watching(ServerPlayer p) { return scene != null && scene.watching.containsKey(p.getUUID()); }
    public static int ticks() { return scene == null ? -1 : scene.t; }
    /** Whether {@code p} is in the middle of it ({@code mission/Missions}): with him, at that mast. */
    public static boolean in(ServerPlayer p) {
        if (watching(p)) return true;
        GuyFight f = GuyFight.now();
        return f != null && f.kite() != null && p.level().dimension().equals(NewWorld.WORLD) && p.position().closerThan(f.kite().foot(), REACH);
    }

    /** The station whose mast was the last to be turned, or null while there are any left. */
    static OutpostStructure.@Nullable Site site(ServerLevel world) {
        List<BlockPos> masts = TurningData.get(world.getServer()).masts;
        if (masts.size() < Masts.NEEDED) return null;
        BlockPos foot = masts.get(Masts.NEEDED - 1);
        return VillageTickets.there(world, foot.getX() >> 4, foot.getZ() >> 4) ? OutpostStructure.at(world, foot, OutpostStructure.RELAY) : null;
    }

    /** Where the masts' lights come down, for {@code turning/Turning}: once he has let go of the third, at the big mirror over Noonday. {@link BlockPos#ZERO} before. */
    public static BlockPos meet(MinecraftServer server) {
        OutpostStructure.Site noonday = Reborn.running(server) && Reborn.from(server, Beat.FOLLOWS) ? Noonday.site(server) : null;
        return noonday == null ? BlockPos.ZERO : BlockPos.containing(NoonGeometry.tower(noonday));
    }

    // ------------------------------------------------------------------
    // Asked
    // ------------------------------------------------------------------

    /** The last of the masts has just been turned, and the story was waiting for it: he is on his way. True if so. */
    public static boolean turned(MinecraftServer server) {
        if (!Reborn.running(server) || !Reborn.at(server, Beat.MASTS) || TurningData.get(server).masts.size() < Masts.NEEDED) return false;
        RebornData.get(server).flag(SEEN, false);
        return Reborn.go(server, Beat.KITE);
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (scene != null) {
            if (!scene.show && step(scene)) played(server);
            return;
        }
        if (free) { free = false; letGo(server); return; }
        if (server.getTickCount() % 10 != 6 || !Reborn.running(server)) return;
        if (Reborn.at(server, Beat.MASTS)) turned(server);
        if (!Reborn.at(server, Beat.KITE) || GuyFight.now() != null) return;
        ServerLevel world = NewWorld.world(server);
        OutpostStructure.Site site = world == null ? null : site(world);
        if (site == null) return;
        Vec3 foot = KiteGeometry.foot(site);
        if (Gathering.round(world, foot, NOTICES).isEmpty()) return;
        List<ServerPlayer> round = Gathering.round(world, foot, REACH);
        if (!RebornData.get(server).flag(SEEN) && Cutscenes.on(Cutscene.KITE)) begin(new Scene(world, site, round, false, false));
        else fights(world, site, round, null);
    }

    // ------------------------------------------------------------------
    // It plays
    // ------------------------------------------------------------------

    private static void begin(Scene s) {
        scene = s;
        if (!s.show) Masts.gone();
        Vec3 look = KiteGeometry.his(s.site).add(0, 3, 0);
        for (int i = 0; i < s.everyone.size(); i++) {
            ServerPlayer p = s.everyone.get(i);
            if (Dialogue.of(p) != null) Dialogue.end(Dialogue.of(p));
            if (!s.show) TimeIntroService.suspendPowers(p);
            LastCut.down(p);
            p.closeContainer();
            if (p.isSleeping()) p.stopSleeping();
            Gathering.put(p, s.world, KiteGeometry.crowd(s.site, i), look);
            s.watching.put(p.getUUID(), p);
        }
        OutpostStructure.Site noonday = Noonday.site(s.world.getServer());
        // (Where there is no Noonday it has to come down somewhere: straight on, past him.)
        BlockPos goes = noonday != null ? BlockPos.containing(NoonGeometry.tower(noonday)) : BlockPos.containing(KiteGeometry.at(s.site, 600, 60, 0));
        KitePayload told = new KitePayload(s.goes ? KitePayload.GOES : KitePayload.COMES, s.world.getGameTime() + 1, s.site.origin(), s.site.turn().ordinal(), goes, s.everyone.stream().map(ServerPlayer::getId).toList());
        for (ServerPlayer p : s.watching.values()) PacketDistributor.sendToPlayer(p, told);
    }

    /** True once it is over. */
    private static boolean step(Scene s) {
        s.t++;
        s.watching.values().removeIf(p -> p.hasDisconnected() || !p.isAlive() || p.level() != s.world);
        for (ServerPlayer p : s.watching.values()) { p.fallDistance = 0; LastCut.down(p); }
        for (Line l : KiteGeometry.lines(s.goes)) if (l.at() == s.t) says(s, l);
        return s.watching.isEmpty() || s.t >= KiteGeometry.end(s.goes);
    }
    private static void says(Scene s, Line l) {
        Collection<ServerPlayer> all = s.watching.values();
        boolean radio = l.who() != Who.GUYNORMAN;
        if (radio && !OldPeter.here(s.world.getServer())) return;
        Speech.cut(all);
        for (ServerPlayer p : all) {
            if (radio) Radios.crackle(p);
            Speech.voice(p, switch (l.who()) { case GUYNORMAN -> NightCall.name(Role.GUYNORMAN); case PETER -> Radios.peter(); case CLAIRE -> Radios.claire(); },
                    NightCall.voice(l.who() == Who.GUYNORMAN ? Role.GUYNORMAN : l.who() == Who.PETER ? Role.PETER_OLD : Role.CLAIRE_FALLEN), Component.literal(l.text()), false);
        }
    }

    // ------------------------------------------------------------------
    // And then
    // ------------------------------------------------------------------

    /** One of them is over: he is there and it is a fight, or he is gone. */
    private static void played(MinecraftServer server) {
        Scene s = scene;
        if (s == null) return;
        stop();
        if (s.goes) { over(server, s.everyone); return; }
        RebornData.get(server).flag(SEEN, true);
        Vec3 fist = KiteGeometry.fist(s.site);
        for (int i = 0; i < s.everyone.size(); i++) {
            ServerPlayer p = s.everyone.get(i);
            if (!p.hasDisconnected() && p.isAlive() && p.level() == s.world) Gathering.put(p, s.world, KiteGeometry.clear(s.site, i), fist.add(0, 2, 0));
        }
        fights(s.world, s.site, s.everyone, fist);
    }

    private static void fights(ServerLevel world, OutpostStructure.Site site, List<ServerPlayer> round, @Nullable Vec3 fist) {
        GuyFight.winds(world, KiteGeometry.his(site), fist, KiteGeometry.foot(site), round, new GuyKite.Light() {
            @Override public void says(GuyKite.Said what) {
                String line = switch (what) {
                    case COMES -> "She's only up there. I've got her. I've got you, love.";
                    case NEARLY -> "No! I nearly had her! I felt her pull!";
                    case ONLY_UP_THERE -> "Please. She'll be cold. She never takes a coat.";
                    case NOBODY -> "...You've let go of it, love. Hold on tight. We'll have another go.";
                };
                Speech.aside(NightCall.name(Role.GUYNORMAN), line, Gathering.round(world, KiteGeometry.foot(site), REACH));
            }
            @Override public void carried(ServerPlayer p) {
                Gathering.put(p, world, KiteGeometry.clear(site, 7), KiteGeometry.his(site).add(0, 2, 0));
                p.sendSystemMessage(Component.translatable("guynorman.heroesevolved.carried", com.jayptucker.heroesevolved.guynorman.GuyGeometry.CARRIED / 20).withStyle(net.minecraft.ChatFormatting.GRAY));
            }
            @Override public void free() { free = true; }
        });
    }

    /** They have made him let go of it for the last time. */
    private static void letGo(MinecraftServer server) {
        ServerLevel world = NewWorld.world(server);
        OutpostStructure.Site site = world == null ? null : site(world);
        GuyFight.stop();
        if (site == null || !Reborn.at(server, Beat.KITE)) return;
        List<ServerPlayer> round = Gathering.round(world, KiteGeometry.foot(site), REACH);
        if (Cutscenes.on(Cutscene.GOES) && !round.isEmpty()) begin(new Scene(world, site, round, true, false)); else over(server, round);
    }
    private static void over(MinecraftServer server, List<ServerPlayer> all) {
        for (ServerPlayer p : all) if (!p.hasDisconnected()) Reborn.credit(p, Deed.KITE);
        Reborn.go(server, Beat.FOLLOWS);
        Turning.sync(server);
    }

    /** Whatever plays of it stops, and if it was the story's he is gone. */
    static void stop() {
        if (GuyFight.now() != null && GuyFight.now().kite() != null) GuyFight.stop();
        Scene s = scene;
        scene = null;
        free = false;
        if (s == null) return;
        for (ServerPlayer p : s.watching.values()) if (!p.hasDisconnected()) PacketDistributor.sendToPlayer(p, KitePayload.STOP);
        Speech.cut(s.watching.values());
    }
    /** The story goes to {@code beat}, wherever it was. */
    static void to(MinecraftServer server, Beat beat) {
        stop();
        if (!beat.from(Beat.FOLLOWS)) RebornData.get(server).flag(SEEN, false);
        TurningData data = TurningData.get(server);
        if (beat.from(Beat.MASTS)) data.plan = true;
        // (He comes the moment the third is turned: back before that, it is still listening.)
        if (!beat.from(Beat.KITE) && data.masts.size() >= Masts.NEEDED) data.masts.removeLast();
        if (beat.from(Beat.KITE) && data.masts.size() < Masts.NEEDED) TurningCommands.masts(server);
        data.setDirty();
        SecondPage.forget();
        Turning.sync(server);
    }
    /** {@code p} has skipped it: it goes on for the others, and is over once everybody has. */
    public static void skipped(ServerPlayer p) { if (scene != null && scene.watching.remove(p.getUUID()) != null) Speech.cut(List.of(p)); }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { scene = null; free = false; }

    // ------------------------------------------------------------------
    // The console
    // ------------------------------------------------------------------

    /** What is going on there, or "". */
    static String describe() { return scene != null ? "it is being shown" : GuyFight.now() != null && GuyFight.now().kite() != null ? GuyFight.status() : ""; }

    /** For the console: they have read the page, all the masts are turned, he is there, he lets go, or he is gone: whatever is next of it. */
    static String skip(MinecraftServer server) {
        if (scene != null && scene.show) return "Somebody is being shown it.";
        if (Reborn.at(server, Beat.COUNTED)) { SecondPage.begin(server); return "Peter has read them the second page."; }
        if (Reborn.at(server, Beat.MASTS)) { String done = TurningCommands.masts(server); return turned(server) ? done + " He comes for the third one's light as soon as somebody is at it." : done; }
        if (scene != null) { scene.watching.clear(); return scene.goes ? "He is gone." : "He is there."; }
        ServerLevel world = NewWorld.world(server);
        if (world == null || !Reborn.at(server, Beat.KITE)) return "The story isn't at the masts: go to \"" + Beat.COUNTED.says + "\" first.";
        if (GuyFight.now() != null && GuyFight.now().kite() != null) { GuyFight.letsGo(); return "He has let go of it" + (free ? " for good." : "."); }
        OutpostStructure.Site site = site(world);
        over(server, site == null ? List.of() : Gathering.round(world, KiteGeometry.foot(site), REACH));
        return "He has gone after the light.";
    }

    /** Shown to one player, for its own sake: at the last mast that was turned, or the nearest station there is. */
    public static final class Showing implements Rehearsal {
        private final boolean goes;
        private OutpostStructure.@Nullable Site site;
        private @Nullable Scene s;

        public Showing(boolean goes) { this.goes = goes; }

        private OutpostStructure.@Nullable Site site(ServerPlayer p) {
            if (site != null) return site;
            ServerLevel world = NewWorld.world(p.server);
            if (world == null) return null;
            site = ThirdMast.site(world);
            if (site == null) site = Masts.nearest(world, p.serverLevel() == world ? p.blockPosition() : world.getSharedSpawnPos());
            return site;
        }
        @Override public @Nullable String refuses(ServerPlayer p) { return playing() || GuyFight.now() != null ? "it is happening now" : site(p) == null ? "there is no relay station within reach" : null; }
        @Override public @Nullable BlockPos where(ServerPlayer p) { return site(p) == null ? null : Masts.foot(site(p)); }
        @Override public void set(ServerPlayer p) {
            ServerLevel world = NewWorld.world(p.server);
            if (site(p) != null) Cutscenes.place(p, world, KiteGeometry.crowd(site, 0), KiteGeometry.yaw(KiteGeometry.crowd(site, 0), KiteGeometry.his(site)), 0);
        }
        @Override public void begin(ServerPlayer p) {
            if (site(p) == null) return;
            s = new Scene(p.serverLevel(), site, List.of(p), goes, true);
            ThirdMast.begin(s);
        }
        @Override public boolean tick(ServerPlayer p, int t) { return s == null || step(s); }
        @Override public void end(ServerPlayer p) { if (s != null && scene == s) stop(); s = null; }
    }
}

package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.ability.AbilityUseResult;
import com.jayptucker.heroesevolved.ability.service.AbilityUseService;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.cooldown.CooldownService;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.flare.FlareWatch;
import com.jayptucker.heroesevolved.guynorman.GuyAct;
import com.jayptucker.heroesevolved.guynorman.GuyFight;
import com.jayptucker.heroesevolved.guynorman.GuynormanFilmLink;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.outpost.OutpostStructure;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.skills.Loadout;
import com.jayptucker.heroesevolved.turning.Masts;
import com.jayptucker.heroesevolved.turning.TurningData;
import com.jayptucker.heroesevolved.town.FirstTown;
import com.jayptucker.heroesevolved.uitest.FilmRoll;
import com.jayptucker.heroesevolved.uitest.PreviewQuiet;
import com.jayptucker.heroesevolved.worldwalking.WorldwalkingPreviewLink;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;
import java.util.UUID;

/**
 * The third mast as four players find it, filmed in one go at a relay station the new world really made ({@link FilmRoll}): he comes for its light, he is
 * made to let go of it, and he goes. {@code ./gradlew runClient --init-script tools/mast-film.init.gradle}. The story is the real one, sent to
 * {@link Beat#KITE}, and plays both its films by itself ({@link ThirdMast}); in between, who runs where, and when he takes the light, is written down
 * here. Places are the station's own drawing ({@link KiteGeometry#at}: east, up, south), times are ticks from the start of a scene.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class MastFilm {
    /** Which scenes to film, in their own order. */
    private static final String ONLY = System.getProperty("heroes.preview.mastfilm.only", "");
    private static final int REDSHIFT = 0, WALKER = 1, HEAVY = 2, GREEN = 3;
    private static final ResourceLocation[] POWERS = {NewPowers.REDSHIFT, NewPowers.WORLDWALKING, NewPowers.HEAVYWEIGHT, NewPowers.OVERGROWTH};

    /** One of the four: where they are going and how fast, and whether they are in the air. */
    private static final class Fighter {
        final ServerPlayer p;
        Vec3 to;
        double speed = .25;
        Vec3 fly;
        boolean eyes = true;
        Fighter(ServerPlayer p) { this.p = p; to = p.position(); }
    }
    /** Where the camera goes in a scene: from one place and one thing looked at to another. */
    private record Lens(int from, int to, Vec3 eye, Vec3 at, Vec3 eyeTo, Vec3 atTo) {}
    private static final class Scene {
        final String name;
        final int length;
        final TreeMap<Integer, List<Runnable>> acts = new TreeMap<>();
        final List<Lens> lenses = new ArrayList<>();
        int began;
        Scene(String name, int length) { this.name = name; this.length = length; }
        Scene at(int tick, Runnable act) { acts.computeIfAbsent(tick, k -> new ArrayList<>()).add(act); return this; }
        /** From {@code from} to {@code to}, in the station's numbers with the height over the yard: eye, looked at, and the two at the end of it. */
        Scene lens(int from, int to, double... v) {
            lenses.add(new Lens(from, to, new Vec3(v[0], v[1], v[2]), new Vec3(v[3], v[4], v[5]), new Vec3(v[6], v[7], v[8]), new Vec3(v[9], v[10], v[11])));
            return this;
        }
    }

    private static final List<Scene> SCENES = new ArrayList<>();
    private static final List<Fighter> FOUR = new ArrayList<>();
    private static OutpostStructure.Site site;
    private static ServerLevel level;
    private static ServerPlayer you;
    private static BlockPos foot;
    private static volatile boolean choosing;
    private static boolean started, ended;
    private static int ticks, age, wait;
    private static volatile int state;   // 0 not there yet, 1 crossing, 2 there, 3 set up, 4 rolling
    /** Ticks of the server since the film began. */
    private static volatile int clock = -1;

    private static boolean on() { return Boolean.getBoolean("heroes.preview.mastfilm"); }
    private static Vec3 spot(double x, double up, double z) { return KiteGeometry.at(site, x, z, up); }
    private static float yaw(Vec3 from, Vec3 to) { return (float) Math.toDegrees(Math.atan2(-(to.x - from.x), to.z - from.z)); }
    private static LivingEntity him() { return GuyFight.now() == null ? null : GuyFight.now().him(); }
    private static void warn(String what) { PreviewQuiet.report("MASTFILM WARN " + what + " at " + clock); }

    // ------------------------------------------------------------------
    // What they do
    // ------------------------------------------------------------------

    private static Runnable stand(int who, double x, double z) { return () -> { Fighter f = FOUR.get(who); Vec3 at = ground(spot(x, 0, z)); f.p.setPos(at); f.to = at; f.fly = null; f.p.setSprinting(false); f.p.setDeltaMovement(Vec3.ZERO); }; }
    private static Runnable run(int who, double x, double z, double speed) { return () -> { Fighter f = FOUR.get(who); f.to = spot(x, 0, z); f.speed = speed; f.p.setSprinting(speed > .2); }; }
    private static Runnable jump(int who) { return () -> { Fighter f = FOUR.get(who); f.fly = new Vec3(0, .46, 0); }; }
    private static Runnable tap(int who, String move) { return () -> { press(FOUR.get(who).p, move); AbilityUseService.releaseAction(FOUR.get(who).p, key(FOUR.get(who).p, move)); }; }
    private static Runnable hit(int who, float much) { return () -> { ServerPlayer p = FOUR.get(who).p; p.swing(InteractionHand.MAIN_HAND, true); if (him() != null) him().hurt(p.damageSources().playerAttack(p), much); }; }
    private static Runnable cast(GuyAct act, int at) { return () -> { if (!GuynormanFilmLink.begin(act, FOUR.get(at).p)) warn(act + " wouldn't start"); GuyFight.waits(100_000); }; }
    private static Runnable clean(double x, double z) { return () -> { FOUR.forEach(f -> Casts.forget(f.p)); Vec3 at = spot(x, 0, z); GuynormanFilmLink.clean(at, yaw(at, KiteGeometry.foot(site))); }; }

    private static String key(ServerPlayer p, String move) {
        var power = PlayerAbilityService.getData(p).assignedPower().orElseThrow().getKey();
        return Loadout.available(p, power).stream().filter(e -> e.action().definition().id().getPath().equals(move)).map(Loadout.Entry::key).findFirst().orElse(move);
    }
    private static void press(ServerPlayer p, String move) {
        if (him() != null) p.lookAt(EntityAnchorArgument.Anchor.EYES, him().getEyePosition().add(0, -1, 0));
        CooldownService.clearAll(p);
        PlayerEnergyService.restore(p, 9999);
        var did = AbilityUseService.activateAction(p, key(p, move), false);
        if (did != AbilityUseResult.SUCCESS) warn(p.getScoreboardName() + "'s " + move + " refused: " + did);
    }

    // ------------------------------------------------------------------
    // The film
    // ------------------------------------------------------------------

    private static Scene scene(String name, int length) { Scene s = new Scene(name, length); if (ONLY.isEmpty() || List.of(ONLY.split(",")).contains(name)) SCENES.add(s); return s; }

    /** You are in it only while a film of it plays: whoever looks on from nowhere isn't shown one. */
    private static Runnable you(boolean in, int stands) { return () -> { you.setGameMode(in ? GameType.CREATIVE : GameType.SPECTATOR); if (in) { Vec3 at = KiteGeometry.crowd(site, stands); you.connection.teleport(at.x, at.y, at.z, yaw(at, KiteGeometry.his(site)), 0); } }; }
    private static Runnable crowd(int who, int stands) { return () -> { Vec3 at = KiteGeometry.crowd(site, stands); Fighter f = FOUR.get(who); f.p.setPos(at); f.to = at; f.fly = null; }; }
    /** He takes it in his hand, and winds. */
    private static Runnable takes() { return () -> { clean(KiteGeometry.HIS[0], KiteGeometry.HIS[1]).run(); GuynormanFilmLink.winds(); }; }
    /** By now he has let go of it: {@code left} is how often he still has to. */
    private static Runnable gone(int left) { return () -> { if (GuynormanFilmLink.grips() > left) { warn("still has it, " + GuynormanFilmLink.grips()); GuyFight.letsGo(); } }; }

    private static void script() {
        // The story's own film: they are at the mast, and its light goes up.
        scene("comes", KiteGeometry.Comes.END + 16).at(0, you(true, 0)).at(0, crowd(WALKER, 1)).at(0, crowd(HEAVY, 2)).at(0, crowd(REDSHIFT, 3)).at(0, crowd(GREEN, 4))
                .lens(0, 10, 4, 1.7, 1, 15, 5, 8, 4, 1.7, 1, 15, 5, 8);
        // It comes down again.
        scene("again", 104).at(0, you(false, 0)).at(20, run(WALKER, 9.4, 2.4, .2)).at(46, run(HEAVY, 4.6, 5.6, .3)).at(50, run(WALKER, 5.4, 1.4, .3))
                .lens(0, 104, 5.4, 3.4, -2.6, 12, 1.8, 4.4, 6.6, 2.6, -2.2, 13, 2.2, 4.4);
        // He has both hands full, and doesn't look round.
        scene("winds", 150).at(0, takes()).at(0, stand(HEAVY, 9.4, 2.6)).at(0, stand(REDSHIFT, 8, 4.4)).at(0, stand(GREEN, 12, 13.6)).at(0, stand(WALKER, 16.6, 13.4))
                .at(44, run(HEAVY, 12.8, 3.4, .28)).at(50, run(REDSHIFT, 13, 5.4, .5)).at(62, hit(HEAVY, 16)).at(68, hit(REDSHIFT, 12)).at(76, hit(HEAVY, 16)).at(82, hit(REDSHIFT, 12)).at(90, hit(HEAVY, 16)).at(96, hit(REDSHIFT, 12)).at(104, hit(HEAVY, 16))
                .at(105, gone(2)).at(112, run(HEAVY, 8.8, 2.4, .3)).at(114, run(REDSHIFT, 8.4, 5.4, .4))
                .lens(0, 60, 9.6, 1.1, .4, 15, 5, 5.4, 10.2, 1.2, .8, 15, 4.6, 5.2).lens(60, 150, 18.8, 2.2, .4, 14.2, 3, 4.6, 18, 2.4, -.2, 14.4, 3.8, 5);
        // Whatever goes into the mast pulls.
        scene("pulls", 130).at(0, takes()).at(0, stand(WALKER, 13, 12.4)).at(0, stand(GREEN, 16.4, 12.6)).at(0, stand(HEAVY, 8.6, 3)).at(0, stand(REDSHIFT, 7.4, 5))
                .at(34, tap(GREEN, "overgrowth_burr")).at(48, tap(WALKER, "worldwalking_drawing_cut")).at(62, tap(GREEN, "overgrowth_burr")).at(74, tap(WALKER, "worldwalking_drawing_cut")).at(86, tap(GREEN, "overgrowth_burr")).at(94, gone(1))
                .lens(0, 130, 18.6, 2.2, 16.6, 14.4, 3.2, 7, 17.2, 1.7, 15.8, 14.6, 3.6, 6);
        // And whoever is near him while it is up there gets the rest of him.
        scene("sweep", 104).at(0, clean(12.6, 4)).at(0, stand(REDSHIFT, 8.4, 4.4)).at(0, stand(HEAVY, 12, 7.8)).at(0, stand(WALKER, 9.6, 1.4)).at(0, stand(GREEN, 16.6, 7.4))
                .at(4, cast(GuyAct.SWEEP, REDSHIFT)).at(29, jump(HEAVY)).at(31, jump(REDSHIFT)).at(34, jump(WALKER)).at(84, jump(WALKER)).at(86, jump(REDSHIFT)).at(87, jump(HEAVY))
                .lens(0, 104, 3, 5.4, -3, 12, 1.4, 4.4, 5.6, 4.8, -3.6, 12, 1.4, 4.4);
        // The last of it.
        scene("last", 92).at(0, takes()).at(0, stand(HEAVY, 11.4, 2.4)).at(0, stand(REDSHIFT, 11, 5.6)).at(0, stand(WALKER, 13, 12.4)).at(0, stand(GREEN, 16.4, 12.6))
                .at(30, run(HEAVY, 13, 3, .24)).at(34, run(REDSHIFT, 13, 5.4, .3)).at(40, tap(WALKER, "worldwalking_drawing_cut")).at(48, hit(HEAVY, 16)).at(56, hit(REDSHIFT, 12)).at(62, tap(GREEN, "overgrowth_burr")).at(68, hit(HEAVY, 16)).at(76, hit(REDSHIFT, 12))
                .at(84, you(true, 0)).at(85, gone(0))
                .lens(0, 92, 8.6, 1, 1.4, 15, 5, 5.6, 10.2, 1.1, 2, 15, 4.8, 5.4);
        // (By itself, with -Ponly=nights: the flare at noon, in the evening and at midnight with 24, 18, 12 and 6 hours left.)
        if (ONLY.contains("nights")) {
            Scene nights = scene("nights", 12 * 24);
            int at = 0;
            for (int hours : new int[] {24, 18, 12, 6}) for (long time : new long[] {8_000, 12_300, 18_000}) {
                nights.at(at, () -> { FlareWatch.hitsIn(level.getServer(), hours * 3_600_000L); level.getServer().overworld().setDayTime(time); });
                if (time == 18_000) nights.lens(at, at + 24, 2, 2.2, 0, 14, 7, 12, 2, 2.2, 0, 14, 7, 12);
                else nights.lens(at, at + 24, time == 8_000 ? 2 : 18, 2.2, 0, time == 8_000 ? 30 : -10, time == 8_000 ? 26 : 8, 4, time == 8_000 ? 2 : 18, 2.2, 0, time == 8_000 ? 30 : -10, time == 8_000 ? 26 : 8, 4);
                at += 24;
            }
        }
        // The story's own again: he goes after it.
        scene("goes", KiteGeometry.Goes.END + (FilmRoll.LIVE ? 160 : 10)).lens(0, 10, 8.6, 1, 1.4, 15, 5, 5.6, 8.6, 1, 1.4, 15, 5, 5.6);
    }

    // ------------------------------------------------------------------
    // Everybody's tick
    // ------------------------------------------------------------------

    private static Vec3 ground(Vec3 at) {
        var hit = level.clip(new ClipContext(at.add(0, 1.6, 0), at.add(0, -6, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
        return hit.getType() == HitResult.Type.MISS ? at : new Vec3(at.x, hit.getLocation().y, at.z);
    }
    private static void moves(Fighter f) {
        ServerPlayer p = f.p;
        p.setHealth(p.getMaxHealth());
        p.clearFire();
        // What threw them, throws them: nobody ticks them but this.
        Vec3 thrown = p.getDeltaMovement();
        if (thrown.lengthSqr() > .02) { f.fly = new Vec3(thrown.x, Math.max(.2, thrown.y), thrown.z); p.setDeltaMovement(Vec3.ZERO); f.to = p.position().add(thrown.x * 6, 0, thrown.z * 6); p.setSprinting(false); }
        boolean held = GuynormanFilmLink.held(p);
        Vec3 at = p.position(), next = at;
        if (f.fly != null) {
            next = at.add(f.fly);
            f.fly = new Vec3(f.fly.x * .91, (f.fly.y - .08) * .98, f.fly.z * .91);
            Vec3 floor = ground(next);
            if (f.fly.y < 0 && next.y <= floor.y) { next = floor; f.fly = null; }
        } else if (!held) {
            Vec3 way = f.to.subtract(at).multiply(1, 0, 1);
            double far = way.length();
            if (far > .05) next = ground(at.add(way.scale(Math.min(f.speed, far) / far)));
            else if (p.isSprinting()) p.setSprinting(false);
        }
        p.setOnGround(f.fly == null);
        p.setPos(next);
        Vec3 gone = next.subtract(at).multiply(1, 0, 1);
        if (gone.lengthSqr() > .02 && f.fly == null) { float yaw = yaw(at, next); p.setYRot(yaw); p.setYHeadRot(yaw); p.setYBodyRot(yaw); p.setXRot(0); }
        else if (!held && him() != null) { p.lookAt(EntityAnchorArgument.Anchor.EYES, him().position().add(0, 2.6, 0)); p.setYHeadRot(p.getYRot()); p.setYBodyRot(p.getYRot()); }
    }

    @SubscribeEvent public static void tick(ServerTickEvent.Pre e) {
        if (!on() || state != 4 || clock < 0) return;
        int now = clock;
        for (Scene s : SCENES) {
            int in = now - s.began;
            if (in < 0 || in >= s.length) continue;
            for (Runnable act : s.acts.getOrDefault(in, List.of())) try { act.run(); } catch (RuntimeException error) { warn(s.name + ": " + error); error.printStackTrace(); }
            if (in == 0) cut();
        }
        // (While one of the films plays, they are where that puts them.)
        if (ThirdMast.playing()) for (Fighter f : FOUR) { f.to = f.p.position(); f.fly = null; }
        else FOUR.forEach(MastFilm::moves);
        clock = now + 1;
    }
    /** On the screen too everybody is where the new scene has them, and slides there from nowhere. */
    private static void cut() {
        record Put(int id, Vec3 at, float yaw) {}
        List<Put> all = new ArrayList<>();
        for (Fighter f : FOUR) { if (him() != null) f.p.lookAt(EntityAnchorArgument.Anchor.EYES, him().position().add(0, 2.6, 0)); all.add(new Put(f.p.getId(), f.p.position(), f.p.getYRot())); }
        if (him() != null) all.add(new Put(him().getId(), him().position(), him().getYRot()));
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> {
            if (mc.level == null) return;
            for (Put put : all) if (mc.level.getEntity(put.id) instanceof LivingEntity e) {
                e.lerpTo(put.at.x, put.at.y, put.at.z, put.yaw, 0, 1);
                e.moveTo(put.at.x, put.at.y, put.at.z, put.yaw, 0);
                e.setOldPosAndRot();
                e.hurtTime = 0;
                e.yBodyRot = e.yBodyRotO = e.yHeadRot = e.yHeadRotO = put.yaw;
            }
        });
    }
    @SubscribeEvent public static void hurt(net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent e) {
        if (on() && clock < 40 && e.getEntity() == him()) PreviewQuiet.report("MASTFILM early hit " + e.getSource());
        if (on() && e.getEntity() instanceof ServerPlayer) e.setAmount(Math.min(e.getAmount(), 4));
    }

    // ------------------------------------------------------------------
    // Getting there
    // ------------------------------------------------------------------

    private static void setUp(MinecraftServer server, UUID id) {
        site = ThirdMast.site(level);
        if (site == null) { PreviewQuiet.report("MASTFILM FAIL no third mast"); return; }
        PreviewQuiet.report("MASTFILM at " + site.origin() + " turned " + site.turn() + ", they come down at " + ThirdMast.meet(server) + ", Peter " + OldPeter.here(server) + ", " + Reborn.at(server, Beat.KITE));
        you = server.getPlayerList().getPlayer(id);
        String[] names = {"one", "two", "three", "four"};
        long[] looks = {3, 8, 12, 5};
        for (int i = 0; i < 4; i++) {
            // (Out of its hearing until the film begins: he comes as soon as anybody is there.)
            Vec3 at = spot(4 + 2 * i, 30, 3);
            ServerPlayer p = WorldwalkingPreviewLink.other(level, at, 0, names[i], POWERS[i], new UUID(0x5a5aL * (i + 3), looks[i] * 0x9E3779B97F4A7C15L));
            PlayerProgressionService.setPowerLevel(p, 30);
            PlayerEnergyService.restore(p, 9999);
            FOUR.add(new Fighter(p));
        }
        var board = server.getScoreboard();
        var team = board.addPlayerTeam("four");
        team.setNameTagVisibility(net.minecraft.world.scores.Team.Visibility.NEVER);
        for (Fighter f : FOUR) board.addPlayerToTeam(f.p.getScoreboardName(), team);
        board.addPlayerToTeam(you.getScoreboardName(), team);
        you.setGameMode(GameType.SPECTATOR);
        script();
        int from = 0;
        for (Scene s : SCENES) { s.began = from; from += s.length; }
        FilmRoll.level(server);
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post e) {
        if (!on()) return;
        var mc = Minecraft.getInstance();
        ticks++;
        if (!started && ticks > 40 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            mc.options.cloudStatus().set(net.minecraft.client.CloudStatus.FANCY);
            mc.options.gamma().set(.5);
            mc.options.renderDistance().set(Integer.getInteger("heroes.preview.distance", 10));
            mc.options.fov().set(62);
            mc.options.getSoundSourceOptionInstance(net.minecraft.sounds.SoundSource.MASTER).set(FilmRoll.LIVE ? 1D : 0D);
            mc.options.getSoundSourceOptionInstance(net.minecraft.sounds.SoundSource.MUSIC).set(FilmRoll.LIVE ? 1D : 0D); // (both films have music: client/sound/SceneMusic)
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Mastfilm-" + System.currentTimeMillis(),
                    new LevelSettings("The third mast", GameType.CREATIVE, false, Difficulty.NORMAL, true, rules, WorldDataConfiguration.DEFAULT), new WorldOptions(20261221L, true, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.NORMAL).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null || ended) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        mc.getToasts().clear();
        age++;
        var server = mc.getSingleplayerServer();
        UUID id = mc.player.getUUID();
        if (age == 60) server.execute(() -> {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            com.jayptucker.heroesevolved.story.prologue.PrologueService.skip(p);
            com.jayptucker.heroesevolved.story.bunker.CryoChamberService.release(p);
            p.setGameMode(GameType.CREATIVE);
            p.getAbilities().flying = true;
            p.onUpdateAbilities();
            server.overworld().setDayTime(Long.getLong("heroes.preview.mastfilm.time", 13_000L));
            level = NewWorld.world(server);
            com.jayptucker.heroesevolved.story.companion.PeterStage.crossed(server);
            p.setGameMode(GameType.SPECTATOR);
            p.teleportTo(level, .5, 200, .5, 0, 60);
            choosing = true;
        });
        // (The story needs a town, and the town takes a while to find.)
        if (choosing && age % 10 == 0) server.execute(() -> {
            if (!choosing || !FirstTown.ready(level)) return;
            choosing = false;
            if (!RebornAdmin.can(server)) { PreviewQuiet.report("MASTFILM FAIL no first town"); return; }
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            BlockPos bell = FirstTown.plan(level).bell();
            p.teleportTo(level, bell.getX(), bell.getY() + 60, bell.getZ(), 0, 60);
            PreviewQuiet.report("MASTFILM " + RebornAdmin.to(server, Beat.KITE));
            var masts = TurningData.get(server).masts;
            if (masts.size() < Masts.NEEDED) { PreviewQuiet.report("MASTFILM FAIL only " + masts.size() + " masts"); return; }
            foot = masts.get(Masts.NEEDED - 1);
            p.teleportTo(level, foot.getX(), foot.getY() + 14, foot.getZ(), 0, 60);
            state = 1;
        });
        if (state == 1 && age % 10 == 0) server.execute(() -> {
            for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) if (!level.isPositionEntityTicking(foot.offset(x * 16, 0, z * 16))) return;
            if (state == 1) { setUp(server, id); state = 2; }
        });
        if (state == 2 && !FOUR.isEmpty()) {
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            if (++wait == 160) FilmRoll.clock();
            if (wait == 200) { state = 3; server.execute(() -> { FilmRoll.level(server); clock = 0; state = 4; }); }
        }
        if (state == 4 && clock >= 0 && !FilmRoll.rolling()) FilmRoll.roll("MASTFILM");
        if (state == 4 && FilmRoll.rolling()) {
            Scene s = scene();
            if (s == null) { ended = true; FilmRoll.cut(); System.out.println("MASTFILM done"); PreviewQuiet.quit(); return; }
            FilmRoll.mark(s.name);
            // (The films' own boxes are read; the fight's bars and hands aren't part of it.)
            mc.options.hideGui = !com.jayptucker.heroesevolved.client.effects.intro.MomentFilm.playing();
        }
    }
    private static double seconds() { return FilmRoll.rolling() ? FilmRoll.seconds() * 20 : 0; }
    /** The scene on the screen now, or null when it is over. */
    private static Scene scene() { double t = seconds(); for (Scene s : SCENES) if (t < s.began + s.length) return s; return null; }

    @SubscribeEvent public static void looks(RenderFrameEvent.Pre e) {
        if (!on() || state < 2 || SCENES.isEmpty()) return;
        Scene s = scene();
        if (s == null) return;
        // (The story's films bring their own lens.)
        if (com.jayptucker.heroesevolved.client.effects.intro.MomentFilm.playing()) { TempestCamera.fix(null, null); return; }
        double in = Math.max(0, seconds() - s.began);
        Lens l = s.lenses.getLast();
        for (Lens each : s.lenses) if (in < each.to) { l = each; break; }
        double k = Math.clamp((in - l.from) / (l.to - l.from), 0, 1);
        // (Slow out of its first place and into its last, and never quite still.)
        k = k * .4 + .6 * k * k * (3 - 2 * k);
        Vec3 eye = l.eye.lerp(l.eyeTo, k), at = l.at.lerp(l.atTo, k), breath = new Vec3(.03 * Math.sin(in * .09), .025 * Math.sin(in * .13 + 1), .03 * Math.cos(in * .07));
        // (The nights look to where the sun is, or went: up at it by day, and over the land after it.)
        if (s.name.equals("nights")) {
            Vec3 sun = com.jayptucker.heroesevolved.render.FlareSkyRenderer.sunAt(Minecraft.getInstance().level.getDayTime()), from = spot(eye.x, eye.y + 14, eye.z);
            TempestCamera.fix(from, from.add(new Vec3(sun.x, Math.max(.2, sun.y * .75), sun.z).add(Minecraft.getInstance().level.getDayTime() % 24000 == 18_000 ? new Vec3(-1, 0, .3) : Vec3.ZERO)));
            return;
        }
        TempestCamera.fix(spot(eye.x, eye.y, eye.z).add(breath), spot(at.x, at.y, at.z));
    }
    @SubscribeEvent public static void render(RenderFrameEvent.Post e) { if (on() && state >= 2) FilmRoll.frame(); }
}

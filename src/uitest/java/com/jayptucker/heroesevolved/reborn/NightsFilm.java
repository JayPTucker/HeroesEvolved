package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.ability.AbilityUseResult;
import com.jayptucker.heroesevolved.ability.service.AbilityUseService;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.cooldown.CooldownService;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.guynorman.GuyAct;
import com.jayptucker.heroesevolved.guynorman.GuyFight;
import com.jayptucker.heroesevolved.guynorman.GuynormanFilmLink;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.outpost.OutpostStructure;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.skills.Loadout;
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
 * The last night at Noonday as four players live it, filmed in one go at the Noonday the new world really made ({@link FilmRoll}): its three films, and between
 * them the yard and the floor of light. {@code ./gradlew runClient --init-script tools/last-film.init.gradle}. The story is the real one, sent to
 * {@link Beat#NOON}; {@link LastNight#skip} takes it on from scene to scene, and who stands where is written down here. Places are Noonday's own drawing
 * ({@link LastNightGeometry#at}), times are ticks from the start of a scene.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class NightsFilm {
    /** Which scenes to film, in their own order. */
    private static final String ONLY = System.getProperty("heroes.preview.lastfilm.only", "");
    private static final int REDSHIFT = 0, WALKER = 1, HERS = 2, THEIRS = 3;
    private static final ResourceLocation[] POWERS = {NewPowers.REDSHIFT, NewPowers.WORLDWALKING, NewPowers.AURORA, NewPowers.SUNBORN};

    /** One of the four: where they are going and how fast, and whether they are in the air. */
    private static final class Fighter {
        final ServerPlayer p;
        Vec3 to;
        double speed = .25;
        Vec3 fly;
        /** What they look at, or him. */
        Vec3 sees;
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
        /** From {@code from} to {@code to}, in the drawing's numbers: eye, looked at, and the two at the end of it. */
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

    private static boolean on() { return Boolean.getBoolean("heroes.preview.lastfilm"); }

    // ---- The bench: any tick of the films, a picture each, and it stays open for more ({@code -Pshots=}, {@code -Pask=}). The third film's (from the two of them on: where everybody
    // stands is put for that) are plain numbers; the first's and the second's have a p or a c before them.
    private static final String SHOTS = System.getProperty("heroes.preview.lastfilm.shots", ""), ASK = System.getProperty("heroes.preview.lastfilm.ask", "");
    private static final boolean BENCH = !SHOTS.isEmpty() || !ASK.isEmpty();
    /** How long before the tick that is asked for the film begins: what moves in it has moved there. */
    private static final int LEAD = 24;
    private static final java.util.ArrayDeque<Integer> ASKED = new java.util.ArrayDeque<>();
    private static volatile int shot = -1;
    private static int shotOf;
    private static long began;
    private static int taken;
    private static void ask(String what) {
        for (String each : what.trim().split("[,\\s]+")) {
            if (each.isEmpty()) continue;
            int film = each.charAt(0) == 'p' ? 1 : each.charAt(0) == 'c' ? 2 : 0;
            String[] range = (film > 0 ? each.substring(1) : each).split("[-/]");
            int from = Integer.parseInt(range[0]), to = range.length > 1 ? Integer.parseInt(range[1]) : from, step = range.length > 2 ? Integer.parseInt(range[2]) : 20;
            for (int t = from; t <= to; t += step) ASKED.add(film * 10_000 + t);
        }
    }
    /** The story taken to her door, and the four of them kept where the film has them from there. */
    private static void bench(int now) {
        if (now == 0) { LastNight.to(level.getServer(), Beat.NOON); you(true).run(); }
        if (now < 90) { if (now % 3 == 1 && LastNight.part() != LastNight.Part.HOLDS) to(LastNight.Part.HOLDS); return; }
        Vec3[] at = {LastNightGeometry.UNDER, LastNightGeometry.aside(0), LastNightGeometry.HERS, LastNightGeometry.THEIRS};
        for (int i = 0; i < 4; i++) {
            ServerPlayer p = FOUR.get(i).p;
            p.setPos(LastNightGeometry.at(site, at[i]));
            p.setOnGround(true);
            if (i >= HERS) { p.lookAt(EntityAnchorArgument.Anchor.EYES, LastNightGeometry.at(site, at[i].add(-20, 9, 0))); p.setYHeadRot(p.getYRot()); p.setYBodyRot(p.getYRot()); }
        }
        if (now % 1200 == 90) for (int i = HERS; i <= THEIRS; i++) com.jayptucker.heroesevolved.network.ArmPosePayload.show(FOUR.get(i).p, com.jayptucker.heroesevolved.ability.ArmPose.RB_GIVES, 4000);
    }
    private static void next(Minecraft mc) {
        if (ASKED.isEmpty() && !ASK.isEmpty()) try {
            java.nio.file.Path file = java.nio.file.Path.of(ASK);
            if (!java.nio.file.Files.exists(file)) return;
            String what = java.nio.file.Files.readString(file);
            java.nio.file.Files.delete(file);
            if (!what.contains("quit")) { ask(what); return; }
        } catch (java.io.IOException | RuntimeException error) { PreviewQuiet.report("LASTFILM WARN " + error); return; }
        if (ASKED.isEmpty()) { ended = true; FilmRoll.cut(); System.out.println("LASTFILM done"); PreviewQuiet.quit(); return; }
        shotOf = ASKED.poll();
        int at = shotOf % 10_000;
        LastNightGeometry.Film film = shotOf < 10_000 ? LastNightGeometry.Film.HOLDS : shotOf < 20_000 ? LastNightGeometry.Film.PULLS : LastNightGeometry.Film.CLIMBS;
        began = mc.level.getGameTime() + LEAD - at;
        com.jayptucker.heroesevolved.client.reborn.LastNightFilm.told(new com.jayptucker.heroesevolved.network.LastNightPayload(film.ordinal(), began, site.origin(), site.turn().ordinal(),
                FOUR.stream().map(f -> f.p.getId()).toList(), List.of(FOUR.get(HERS).p.getId(), FOUR.get(THEIRS).p.getId(), FOUR.get(WALKER).p.getId(), FOUR.get(REDSHIFT).p.getId())));
        shot = at;
    }
    private static void shoots(Minecraft mc) {
        if (shot < 0 || mc.level == null || mc.level.getGameTime() - began < shot) return;
        FilmRoll.shoot(mc, String.format(java.util.Locale.ROOT, "%s%05d.jpg", shotOf < 10_000 ? "h" : shotOf < 20_000 ? "p" : "c", shot), "last-" + shot + ".png");
        System.out.println("LASTFILM took " + shot + " (" + ++taken + ", " + ASKED.size() + " to go)");
        shot = -1;
    }
    private static Vec3 spot(double x, double y, double z) { return LastNightGeometry.at(site, x, y, z); }
    private static float yaw(Vec3 from, Vec3 to) { return (float) Math.toDegrees(Math.atan2(-(to.x - from.x), to.z - from.z)); }
    private static LivingEntity him() { return GuyFight.now() == null ? null : GuyFight.now().him(); }
    private static void warn(String what) { PreviewQuiet.report("LASTFILM WARN " + what + " at " + clock); }

    // ------------------------------------------------------------------
    // What they do
    // ------------------------------------------------------------------

    private static Runnable stand(int who, double x, double y, double z) { return () -> { Fighter f = FOUR.get(who); Vec3 at = ground(spot(x, y, z)); f.p.setPos(at); f.to = at; f.fly = null; f.sees = null; f.p.setSprinting(false); f.p.setDeltaMovement(Vec3.ZERO); }; }
    private static Runnable run(int who, double x, double z, double speed) { return () -> { Fighter f = FOUR.get(who); f.to = spot(x, LastNightGeometry.YARD, z); f.speed = speed; f.p.setSprinting(speed > .2); }; }
    private static Runnable sees(int who, double x, double y, double z) { return () -> FOUR.get(who).sees = spot(x, y, z); }
    private static Runnable jump(int who) { return () -> { Fighter f = FOUR.get(who); f.fly = new Vec3(0, .46, 0); }; }
    private static Runnable tap(int who, String move) { return () -> { press(FOUR.get(who).p, move); AbilityUseService.releaseAction(FOUR.get(who).p, key(FOUR.get(who).p, move)); }; }
    private static Runnable hit(int who, float much) { return () -> { ServerPlayer p = FOUR.get(who).p; p.swing(InteractionHand.MAIN_HAND, true); if (him() != null) him().hurt(p.damageSources().playerAttack(p), much); }; }
    private static Runnable cast(GuyAct act, int at) { return () -> { if (!GuynormanFilmLink.begin(act, FOUR.get(at).p)) warn(act + " wouldn't start"); GuyFight.waits(100_000); }; }
    private static Runnable clean(double x, double y, double z) { return () -> { FOUR.forEach(f -> Casts.forget(f.p)); Vec3 at = spot(x, y, z); GuynormanFilmLink.clean(at, yaw(at, spot(20.5, y, 2))); }; }
    /** On with it until it is at {@code part}: each step of it is taken at the start of a tick, so this is asked again on the next. */
    private static void to(LastNight.Part part) {
        for (int i = 0; i < 6 && LastNight.part() != part; i++) { String did = LastNight.skip(level.getServer()); if (did.startsWith("The arm") || did.startsWith("He is beaten")) return; }
    }

    private static String key(ServerPlayer p, String move) {
        var power = PlayerAbilityService.getData(p).assignedPower().orElseThrow().getKey();
        return Loadout.available(p, power).stream().filter(e -> e.action().definition().id().getPath().equals(move)).map(Loadout.Entry::key).findFirst().orElse(move);
    }
    private static void press(ServerPlayer p, String move) {
        Vec3 at = seen(p);
        if (at != null) p.lookAt(EntityAnchorArgument.Anchor.EYES, at);
        CooldownService.clearAll(p);
        PlayerEnergyService.restore(p, 9999);
        var did = AbilityUseService.activateAction(p, key(p, move), false);
        if (did != AbilityUseResult.SUCCESS) warn(p.getScoreboardName() + "'s " + move + " refused: " + did);
    }

    // ------------------------------------------------------------------
    // The film
    // ------------------------------------------------------------------

    private static Scene scene(String name, int length) { Scene s = new Scene(name, length); if (ONLY.isEmpty() || List.of(ONLY.split(",")).contains(name)) SCENES.add(s); return s; }

    private static Vec3 seen(ServerPlayer p) { for (Fighter f : FOUR) if (f.p == p && f.sees != null) return f.sees; return him() == null ? null : him().position().add(0, 2.6, 0); }
    /** You are in it only while a film of it plays: whoever looks on from nowhere isn't shown one. */
    private static Runnable you(boolean in) { return () -> { you.setGameMode(in ? GameType.CREATIVE : GameType.SPECTATOR); if (in) { Vec3 at = spot(20.5, LastNightGeometry.YARD, 3); you.connection.teleport(at.x, at.y, at.z, 0, 0); } }; }
    /** The two of them in their places, giving what they have. */
    private static Scene gives(Scene s, int from, int to) {
        s.at(0, stand(HERS, 11, LastNightGeometry.UP, 50.3)).at(0, stand(THEIRS, 11, LastNightGeometry.UP, 58.7)).at(1, sees(HERS, -20, 60, 50.3)).at(1, sees(THEIRS, -20, 60, 58.7));
        for (int t = from; t < to; t += 34) s.at(t, tap(HERS, "aurora_repulse")).at(t + 12, tap(THEIRS, "sunborn_flash"));
        return s;
    }

    private static void script() {
        double y = LastNightGeometry.YARD, up = LastNightGeometry.UP;
        // He has his arm round her light; and he comes down.
        scene("pulls", LastNightGeometry.Pulls.END + 10).at(0, () -> LastNight.to(level.getServer(), Beat.NOON)).at(0, you(true)).at(1, () -> to(LastNight.Part.PULLS)).lens(0, 10, 20, y + 3, 4, 20, y + 14, 40, 20, y + 3, 4, 20, y + 14, 40);
        // The yard, with the two of them up over it.
        gives(scene("yard", 170), 6, 160).at(0, you(false)).at(0, () -> to(LastNight.Part.YARD)).at(2, clean(20.5, y, 13)).at(2, stand(REDSHIFT, 16.4, y, 9)).at(2, stand(WALKER, 24.4, y, 8.4))
                .at(12, cast(GuyAct.SWEEP, REDSHIFT)).at(37, jump(WALKER)).at(39, jump(REDSHIFT)).at(92, jump(WALKER)).at(94, jump(REDSHIFT))
                .lens(0, 90, 21.4, y + 1.7, 1.4, 19.6, y + 6.5, 40, 20.6, y + 2.1, .6, 19.2, y + 8, 40).lens(90, 170, 4, up + 3.4, 60.5, 16, up - 3, 40, 3.4, up + 4, 61.6, 16, up - 2, 40);
        // One of the three ribbons is his.
        gives(scene("ribbon", 150), 6, 90).at(0, clean(20.5, y, 13)).at(0, stand(REDSHIFT, 15.6, y, 8)).at(0, stand(WALKER, 24.6, y, 7)).at(4, GuynormanFilmLink::winds)
                .at(58, run(REDSHIFT, 19, 11.4, .5)).at(66, run(WALKER, 22, 11.6, .26)).at(76, hit(REDSHIFT, 24)).at(84, hit(WALKER, 24)).at(92, hit(REDSHIFT, 24)).at(100, hit(WALKER, 30)).at(106, () -> { if (him() != null) GuynormanFilmLink.slips(); })
                .lens(0, 150, 24.2, y + 1.2, 7.4, 19.6, y + 5, 18, 23.4, y + 1.5, 6.4, 19.6, y + 6.5, 20);
        // And it grows over all the land.
        gives(scene("grows", 120), 4, 60).at(0, clean(20.5, y, 13)).at(0, stand(REDSHIFT, 17, y, 6)).at(0, stand(WALKER, 23.6, y, 6.4)).at(24, () -> LastNight.skip(level.getServer()))
                .lens(0, 120, -34, y + 9, -30, 20, y + 20, 40, -40, y + 13, -36, 20, y + 26, 40);
        // The arm takes him up.
        scene("climbs", LastNightGeometry.Climbs.END + 12).at(0, you(true)).at(1, () -> to(LastNight.Part.CLIMBS)).at(4, () -> to(LastNight.Part.CLIMBS)).at(7, () -> to(LastNight.Part.CLIMBS)).lens(0, 10, 20, y + 3, 4, 20, y + 14, 40, 20, y + 3, 4, 20, y + 14, 40);
        // On the light.
        gives(scene("light", 190), 6, 150).at(0, you(false)).at(0, () -> to(LastNight.Part.LIGHT)).at(2, clean(1.5, up + .1, 54.5)).at(2, stand(REDSHIFT, 4.4, up, 49.4)).at(2, stand(WALKER, 4.6, up, 59.4))
                .at(14, cast(GuyAct.SLAM, WALKER)).at(30, run(WALKER, 7, 61, .3)).at(96, cast(GuyAct.SWEEP, REDSHIFT)).at(121, jump(REDSHIFT)).at(124, jump(WALKER)).at(176, jump(REDSHIFT)).at(178, jump(WALKER))
                .lens(0, 90, -13, up + 5.4, 45, 5, up + 1, 55, -12, up + 5, 44, 5, up + 1.4, 55).lens(90, 190, 12.6, up + 3, 47.4, 1.5, up + 1.2, 55, 12.2, up + 3.2, 47.2, 1.5, up + 1.4, 55);
        // Her door.
        Scene holds = scene("holds", LastNightGeometry.Holds.END + (FilmRoll.LIVE ? 150 : 12) + (ONLY.equals("holds") ? 78 : 0)).at(0, you(true)).at(1, () -> to(LastNight.Part.HOLDS)).at(4, () -> to(LastNight.Part.HOLDS)).at(7, () -> to(LastNight.Part.HOLDS)).lens(0, 10, -13, up + 5.4, 45, 5, up + 1, 55, -13, up + 5.4, 45, 5, up + 1, 55);
        // (Filmed without what comes before it, a scene takes the story there by itself, a step at a time.)
        if (!SCENES.isEmpty() && !SCENES.getFirst().name.equals("pulls")) SCENES.getFirst().at(0, () -> LastNight.to(level.getServer(), Beat.NOON));
        if (ONLY.equals("holds")) for (int t = 10; t < 80; t += 3) holds.at(t, () -> { if (LastNight.part() != LastNight.Part.HOLDS) to(LastNight.Part.HOLDS); });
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
        else if (!held && seen(p) != null) { p.lookAt(EntityAnchorArgument.Anchor.EYES, seen(p)); p.setYHeadRot(p.getYRot()); p.setYBodyRot(p.getYRot()); }
    }

    @SubscribeEvent public static void tick(ServerTickEvent.Pre e) {
        if (!on() || state != 4 || clock < 0) return;
        int now = clock;
        if (BENCH) { bench(now); clock = now + 1; return; }
        for (Scene s : SCENES) {
            int in = now - s.began;
            if (in < 0 || in >= s.length) continue;
            for (Runnable act : s.acts.getOrDefault(in, List.of())) try { act.run(); } catch (RuntimeException error) { warn(s.name + ": " + error); error.printStackTrace(); }
            if (in == 0) cut();
        }
        // (While one of the films plays, they are where that puts them.)
        if (LastNight.ticks() >= 0) for (Fighter f : FOUR) { f.to = f.p.position(); f.fly = null; }
        else FOUR.forEach(NightsFilm::moves);
        clock = now + 1;
    }
    /** On the screen too everybody is where the new scene has them, and slides there from nowhere. */
    private static void cut() {
        record Put(int id, Vec3 at, float yaw) {}
        List<Put> all = new ArrayList<>();
        for (Fighter f : FOUR) { if (seen(f.p) != null) f.p.lookAt(EntityAnchorArgument.Anchor.EYES, seen(f.p)); all.add(new Put(f.p.getId(), f.p.position(), f.p.getYRot())); }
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
        if (on() && clock < 40 && e.getEntity() == him()) PreviewQuiet.report("LASTFILM early hit " + e.getSource());
        if (on() && e.getEntity() instanceof ServerPlayer) e.setAmount(Math.min(e.getAmount(), 4));
    }

    // ------------------------------------------------------------------
    // Getting there
    // ------------------------------------------------------------------

    private static void setUp(MinecraftServer server, UUID id) {
        site = Noonday.site(server);
        if (site == null) { PreviewQuiet.report("LASTFILM FAIL no Noonday"); return; }
        PreviewQuiet.report("LASTFILM at " + site.origin() + " turned " + site.turn() + ", Peter " + OldPeter.here(server) + ", " + Reborn.at(server, Beat.NOON));
        you = server.getPlayerList().getPlayer(id);
        String[] names = {"one", "two", "three", "four"};
        long[] looks = {3, 8, 12, 5};
        for (int i = 0; i < 4; i++) {
            Vec3 at = spot(17 + 2 * i, LastNightGeometry.YARD, 5);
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
        if (BENCH) ask(SHOTS); else script();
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
            mc.options.getSoundSourceOptionInstance(net.minecraft.sounds.SoundSource.MUSIC).set(FilmRoll.LIVE ? 1D : 0D); // (its films have music: client/sound/SceneMusic)
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Lastfilm-" + System.currentTimeMillis(),
                    new LevelSettings("The last night", GameType.CREATIVE, false, Difficulty.NORMAL, true, rules, WorldDataConfiguration.DEFAULT), new WorldOptions(20261221L, true, false),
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
            server.overworld().setDayTime(Long.getLong("heroes.preview.lastfilm.time", 18_000L));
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
            if (!RebornAdmin.can(server)) { PreviewQuiet.report("LASTFILM FAIL no first town"); return; }
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            BlockPos bell = FirstTown.plan(level).bell();
            p.teleportTo(level, bell.getX(), bell.getY() + 60, bell.getZ(), 0, 60);
            PreviewQuiet.report("LASTFILM " + RebornAdmin.to(server, Beat.NOON));
            var at = Noonday.site(server);
            if (at == null) { PreviewQuiet.report("LASTFILM FAIL no Noonday"); return; }
            foot = BlockPos.containing(LastNightGeometry.at(at, LastNightGeometry.CENTRE));
            p.teleportTo(level, foot.getX(), foot.getY() + 14, foot.getZ(), 0, 60);
            state = 1;
        });
        if (state == 1 && age % 10 == 0) server.execute(() -> {
            for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) if (!level.isPositionEntityTicking(foot.offset(x * 16, 0, z * 16))) return;
            if (state == 1) { setUp(server, id); state = 2; }
        });
        if (state == 2 && !FOUR.isEmpty()) {
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            if (++wait == 160) FilmRoll.clock();
            if (wait == 200) { state = 3; server.execute(() -> { FilmRoll.level(server); clock = 0; state = 4; }); }
        }
        if (state == 4 && clock >= 0 && !FilmRoll.rolling()) FilmRoll.roll("LASTFILM");
        if (BENCH && state == 4 && FilmRoll.rolling()) {
            mc.options.hideGui = false;
            FilmRoll.mark("bench");
            if (clock > 130 && shot < 0) next(mc);
            return;
        }
        if (state == 4 && FilmRoll.rolling()) {
            Scene s = scene();
            if (s == null) { ended = true; FilmRoll.cut(); System.out.println("LASTFILM done"); PreviewQuiet.quit(); return; }
            FilmRoll.mark(s.name);
            // (The films' own boxes are read; the fight's bars and hands aren't part of it.)
            mc.options.hideGui = !com.jayptucker.heroesevolved.client.effects.intro.MomentFilm.playing();
        }
    }
    private static double seconds() { return FilmRoll.rolling() ? FilmRoll.seconds() * 20 : 0; }
    /** The scene on the screen now, or null when it is over. */
    private static Scene scene() { double t = seconds(); for (Scene s : SCENES) if (t < s.began + s.length) return s; return null; }

    @SubscribeEvent public static void looks(RenderFrameEvent.Pre e) {
        if (on() && BENCH && com.jayptucker.heroesevolved.client.effects.intro.MomentFilm.playing()) TempestCamera.fix(null, null);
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
        TempestCamera.fix(spot(eye.x, eye.y, eye.z).add(breath), spot(at.x, at.y, at.z));
    }
    @SubscribeEvent public static void render(RenderFrameEvent.Post e) { if (on() && state >= 2) { if (BENCH) shoots(Minecraft.getInstance()); FilmRoll.frame(); } }
}

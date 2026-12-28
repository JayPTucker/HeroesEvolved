package com.jayptucker.heroesevolved.uitest;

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
import com.jayptucker.heroesevolved.heavyweight.HeavyweightPreviewLink;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.outpost.MeridianGuard;
import com.jayptucker.heroesevolved.outpost.OutpostStructure;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.skills.Loadout;
import com.jayptucker.heroesevolved.turning.NoonGeometry;
import com.jayptucker.heroesevolved.turning.Turning;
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
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

/**
 * Guynorman's fight as four players fight it, filmed in one go in the yard of a Noonday the new world really made ({@link FilmRoll}):
 * {@code ./gradlew runClient --init-script tools/guynorman-film.init.gradle}. The rules, his moves and what each power does are the
 * game's own; who runs where, and when he begins what, is written down here. Places are Noonday's own numbers ({@link NoonGeometry}),
 * times are ticks from the start of a scene.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class GuynormanFilm {
    private static final double CX = NoonGeometry.CX, CZ = NoonGeometry.CZ, FLOOR = NoonGeometry.FLOOR;
    /** Which scenes to film, in their own order. */
    private static final String ONLY = System.getProperty("heroes.preview.guyfilm.only", "");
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
        /** From {@code from} to {@code to}, in Noonday's numbers with the height over the yard: eye, looked at, and the two at the end of it. */
        Scene lens(int from, int to, double... v) {
            lenses.add(new Lens(from, to, new Vec3(v[0], v[1], v[2]), new Vec3(v[3], v[4], v[5]), new Vec3(v[6], v[7], v[8]), new Vec3(v[9], v[10], v[11])));
            return this;
        }
    }

    private static final List<Scene> SCENES = new ArrayList<>();
    private static final List<Fighter> FOUR = new ArrayList<>();
    private static OutpostStructure.Site site;
    private static ServerLevel level;
    private static boolean started, ended;
    private static int ticks, age, wait;
    private static volatile int state;   // 0 not there yet, 1 crossing, 2 there, 3 set up, 4 rolling
    /** Ticks of the server since the film began. */
    private static volatile int clock = -1;

    private static boolean on() { return Boolean.getBoolean("heroes.preview.guyfilm"); }
    private static Vec3 spot(double x, double up, double z) { return site.point(x, FLOOR + up, z); }
    private static float yaw(Vec3 from, Vec3 to) { return (float) Math.toDegrees(Math.atan2(-(to.x - from.x), to.z - from.z)); }
    private static LivingEntity him() { return GuyFight.now() == null ? null : GuyFight.now().him(); }
    private static void warn(String what) { PreviewQuiet.report("GUYFILM WARN " + what + " at " + clock); }

    // ------------------------------------------------------------------
    // What they do
    // ------------------------------------------------------------------

    private static Runnable stand(int who, double x, double z) { return () -> { Fighter f = FOUR.get(who); Vec3 at = ground(spot(x, 0, z)); f.p.setPos(at); f.to = at; f.fly = null; f.p.setSprinting(false); f.p.setDeltaMovement(Vec3.ZERO); }; }
    private static Runnable run(int who, double x, double z, double speed) { return () -> { Fighter f = FOUR.get(who); f.to = spot(x, 0, z); f.speed = speed; f.p.setSprinting(speed > .2); }; }
    private static Runnable jump(int who) { return () -> { Fighter f = FOUR.get(who); f.fly = new Vec3(0, .46, 0); }; }
    private static Runnable press(int who, String move) { return () -> press(FOUR.get(who).p, move); }
    private static Runnable release(int who, String move) { return () -> AbilityUseService.releaseAction(FOUR.get(who).p, key(FOUR.get(who).p, move)); }
    private static Runnable tap(int who, String move) { return () -> { press(FOUR.get(who).p, move); AbilityUseService.releaseAction(FOUR.get(who).p, key(FOUR.get(who).p, move)); }; }
    private static Runnable hit(int who, float much) { return () -> { ServerPlayer p = FOUR.get(who).p; p.swing(InteractionHand.MAIN_HAND, true); if (him() != null) him().hurt(p.damageSources().playerAttack(p), much); }; }
    private static Runnable cast(GuyAct act, int at) { return () -> { if (!GuynormanFilmLink.begin(act, FOUR.get(at).p)) warn(act + " wouldn't start"); GuyFight.waits(100_000); }; }
    private static Runnable ask(String what, java.util.function.BooleanSupplier did) { return () -> { if (!did.getAsBoolean()) warn(what + " didn't"); }; }
    private static Runnable clean(double x, double z) { return () -> { FOUR.forEach(f -> Casts.forget(f.p)); goes(net.minecraft.world.entity.item.ItemEntity.class); Vec3 at = spot(x, 0, z); GuynormanFilmLink.clean(at, yaw(at, spot(x, 0, 0))); }; }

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

    private static void script() {
        // Out of the dusk, dragging it.
        scene("comes", 84).at(0, clean(20.5, 20.5)).at(0, stand(REDSHIFT, 15.4, 6)).at(0, stand(WALKER, 17.4, 4.6)).at(0, stand(HEAVY, 23.8, 4.8)).at(0, stand(GREEN, 25.4, 7.4))
                .at(1, () -> GuyFight.waits(100_000))
                .at(34, run(REDSHIFT, 13.6, 9, .16)).at(38, run(GREEN, 27, 9.4, .16)).at(44, run(HEAVY, 24.6, 7, .12)).at(44, run(WALKER, 16.4, 7, .12))
                .lens(0, 84, 20.7, 1, .8, 20.5, 2.2, 18, 20.4, 1.2, 5.4, 20.5, 2.8, 14);
        // It lands, and lands again.
        scene("twice", 104).at(0, clean(20.5, 15.5)).at(0, stand(REDSHIFT, 19.8, 11.2)).at(0, stand(WALKER, 27, 11)).at(0, stand(HEAVY, 22, 5)).at(0, stand(GREEN, 15, 5))
                .at(4, cast(GuyAct.SLAM, REDSHIFT)).at(22, run(REDSHIFT, 25.6, 9.4, .75))
                .at(46, run(WALKER, 20.4, 11.2, .3)).at(52, cast(GuyAct.CLOSE, HEAVY)).at(61, run(WALKER, 14.4, 15.4, .75))
                .lens(0, 40, 13.8, 1.5, 7.2, 20, 2.6, 13, 14.6, 1.4, 7.2, 20, 2.4, 12.6)
                .lens(40, 104, 14.6, 1.4, 7.2, 20, 2.4, 12.6, 16.2, 1.1, 7.4, 20, 1.9, 12.4);
        // His own fist, through a cut, and back at him.
        scene("back", 92).at(0, clean(20.5, 16)).at(0, stand(WALKER, 20.2, 11.6)).at(0, stand(REDSHIFT, 12, 12)).at(0, stand(HEAVY, 28, 10)).at(0, stand(GREEN, 25, 8.4))
                .at(2, cast(GuyAct.SLAM, WALKER)).at(22, run(WALKER, 20.2, 6.6, .7)).at(44, press(WALKER, "worldwalking_drawing_cut")).at(46, release(WALKER, "worldwalking_drawing_cut"))
                .at(49, ask("sending it back", () -> GuynormanFilmLink.sends(FOUR.get(WALKER).p)))
                .lens(0, 40, 15, 1.7, 5.4, 20.4, 2.2, 13, 15.6, 1.6, 5, 20.4, 2.3, 13)
                .lens(40, 92, 15.6, 1.6, 5, 20.4, 2.3, 13, 17, 1.5, 4.4, 20.5, 2.6, 13.6);
        // Round the one way, and back.
        scene("sweep", 104).at(0, clean(20.5, 14)).at(0, stand(REDSHIFT, 20.5, 9.2)).at(0, stand(HEAVY, 24.6, 11.4)).at(0, stand(WALKER, 16.4, 11.6)).at(0, stand(GREEN, 21.6, 12.2))
                .at(4, cast(GuyAct.SWEEP, REDSHIFT)).at(29, jump(HEAVY)).at(31, jump(REDSHIFT)).at(34, jump(WALKER))
                .at(84, jump(WALKER)).at(86, jump(REDSHIFT)).at(87, jump(HEAVY))
                .at(50, hit(GREEN, 6)).at(62, hit(GREEN, 6))
                .lens(0, 104, 13, 7, 4.6, 20.5, .9, 12.4, 18.4, 6.4, 3, 20.5, .9, 12.6);
        // The yard over their heads, and on his.
        scene("yard", 150).at(0, clean(20.5, 18)).at(0, () -> { if (FilmRoll.LIVE) GuynormanFilmLink.sounds(2); }).at(0, stand(REDSHIFT, 17, 10)).at(0, stand(WALKER, 23.6, 9)).at(0, stand(GREEN, 26.6, 12)).at(0, stand(HEAVY, 14, 14))
                .at(2, cast(GuyAct.YARD, WALKER))
                .at(34, run(REDSHIFT, 26, 8, .55)).at(40, run(WALKER, 16.6, 6, .3)).at(44, run(GREEN, 20, 5, .3)).at(66, run(REDSHIFT, 17, 7, .6)).at(72, run(GREEN, 28, 9, .3)).at(84, run(WALKER, 22, 8, .3)).at(88, run(REDSHIFT, 26, 11, .6))
                .at(70, run(HEAVY, 17.6, 15.6, .26)).at(92, () -> HeavyweightPreviewLink.slab(FOUR.get(HEAVY).p)).at(100, tap(HEAVY, "heavyweight_hurl"))
                .at(108, ask("the yard coming down", () -> { if (him() != null && GuyFight.now().act() == GuyAct.YARD) GuynormanFilmLink.drops(FOUR.get(HEAVY).p); return true; }))
                .lens(0, 62, 13.4, 1, 5.8, 21, 4, 14, 14, 1.2, 5.4, 20.6, 4.4, 13)
                .lens(62, 150, 9.6, 1.7, 10.4, 20, 3.4, 15, 11, 1.8, 11.4, 20.4, 2.8, 17);
        // Four blades and a circuit, with a gap in it.
        scene("rods", 126).at(0, clean(20.5, 18.4)).at(0, stand(REDSHIFT, 20.5, 10.4)).at(0, stand(WALKER, 22, 8)).at(0, stand(HEAVY, 27.6, 14)).at(0, stand(GREEN, 27, 9))
                .at(2, cast(GuyAct.RODS, REDSHIFT)).at(50, run(REDSHIFT, 28, 12, .6)).at(58, run(WALKER, 22.4, 3.4, .3)).at(62, tap(GREEN, "overgrowth_tendril"))
                .at(72, ask("knocking one over", () -> GuynormanFilmLink.topples(FOUR.get(GREEN).p)))
                .lens(0, 126, 13.6, 4.4, 5.4, 20.6, 1.6, 12.4, 15, 2.6, 7.6, 20.5, 2.4, 15.6);
        // It comes open. Slowed light, a cut that won't close, and everybody.
        scene("split", 150).at(0, clean(20.5, 16.5)).at(0, stand(REDSHIFT, 14.6, 9)).at(0, stand(WALKER, 18, 6.4)).at(0, stand(HEAVY, 25.6, 9)).at(0, stand(GREEN, 21.6, 5.6))
                .at(4, () -> GuyFight.castNow(GuyAct.SPLIT)).at(16, run(REDSHIFT, 17.6, 14, .8)).at(24, tap(REDSHIFT, "redshift_bow_shock")).at(26, () -> GuynormanFilmLink.slows(FOUR.get(REDSHIFT).p))
                .at(30, run(WALKER, 19, 12.6, .3)).at(34, run(HEAVY, 22.6, 13, .28)).at(38, run(GREEN, 21.4, 9.6, .28))
                .at(56, tap(WALKER, "worldwalking_drawing_cut")).at(61, () -> GuynormanFilmLink.wedge(FOUR.get(WALKER).p))
                .at(68, hit(HEAVY, 14)).at(74, tap(GREEN, "overgrowth_burr")).at(80, hit(HEAVY, 14)).at(84, hit(REDSHIFT, 10)).at(90, tap(WALKER, "worldwalking_drawing_cut")).at(96, hit(HEAVY, 14)).at(104, hit(REDSHIFT, 10)).at(110, hit(HEAVY, 14))
                .lens(0, 52, 15.4, 2.2, 9.6, 21.2, 3, 16.4, 16.2, 2.4, 10, 21.2, 3, 16.4)
                .lens(52, 150, 26, 2.2, 8.4, 20.6, 2.2, 15.6, 24, 2.4, 6.8, 20.4, 2.2, 15.6);
        // It is bigger than he is.
        scene("bigger", 84).at(0, clean(20.5, 17)).at(0, stand(REDSHIFT, 15.6, 10)).at(0, stand(WALKER, 18.8, 8.6)).at(0, stand(HEAVY, 22.8, 9)).at(0, stand(GREEN, 25.8, 10))
                .at(2, () -> { while (GuyFight.now().part() < 3) GuyFight.nextPart(); GuyFight.waits(100_000); })
                .at(20, run(WALKER, 18.4, 6.6, .1)).at(24, run(GREEN, 26.4, 7.6, .1)).at(22, run(HEAVY, 23, 6.8, .1))
                .lens(0, 84, 20.8, .7, 4.6, 20.6, 3.6, 17, 20.2, .8, 6.4, 20.6, 4.6, 17);
        // The floor stops, and a friend who doesn't.
        scene("still", 118).at(0, clean(20.5, 16)).at(0, stand(REDSHIFT, 20.4, 11)).at(0, stand(WALKER, 15, 9)).at(0, stand(HEAVY, 26, 11)).at(0, stand(GREEN, 22, 4.4))
                .at(2, cast(GuyAct.STILL, REDSHIFT)).at(14, run(WALKER, 13, 6.4, .3)).at(16, run(HEAVY, 29, 7.6, .28))
                .at(48, run(GREEN, 21.4, 10.4, .34)).at(66, () -> { ServerPlayer friend = FOUR.get(GREEN).p; friend.swing(InteractionHand.MAIN_HAND, true); })
                .at(68, () -> { if (!GuynormanFilmLink.held(FOUR.get(REDSHIFT).p)) warn("they weren't held"); GuynormanFilmLink.frees(FOUR.get(REDSHIFT).p, FOUR.get(GREEN).p); })
                .at(69, run(REDSHIFT, 26.4, 8.6, .8)).at(70, run(GREEN, 24, 7.4, .5))
                .lens(0, 60, 15, 4.6, 4.6, 20.4, 1.6, 12.6, 16, 3.4, 5.4, 20.4, 1.4, 12)
                .lens(60, 118, 16.4, 1.3, 6.2, 20.6, 2.2, 12.6, 15.8, 1.4, 5.8, 20.6, 2, 12.6);
        // A blade, while it is lit.
        scene("blade", 92).at(0, clean(20.5, 16)).at(0, stand(WALKER, 19, 8.6)).at(0, stand(REDSHIFT, 13.6, 12)).at(0, stand(HEAVY, 15, 11)).at(0, stand(GREEN, 28.6, 13))
                .at(2, cast(GuyAct.COLD, WALKER)).at(9, tap(WALKER, "worldwalking_drawing_cut")).at(15, ask("breaking it", () -> GuynormanFilmLink.snaps(FOUR.get(WALKER).p)))
                .at(40, run(HEAVY, 19, 13, .28)).at(58, hit(HEAVY, 14)).at(66, hit(HEAVY, 14))
                .lens(0, 92, 26.2, 2.2, 8.8, 20.8, 3.2, 15.4, 24.8, 2.4, 9.4, 20.8, 3, 15.6);
        // He stops.
        scene("down", 130).at(0, clean(20.5, 15)).at(0, stand(REDSHIFT, 15, 9.6)).at(0, stand(WALKER, 18.6, 8)).at(0, stand(HEAVY, 23.4, 8.4)).at(0, stand(GREEN, 26.4, 10))
                .at(6, () -> GuyFight.castNow(GuyAct.DOWN)).at(64, run(WALKER, 19.4, 10.4, .1)).at(70, run(REDSHIFT, 16.6, 11, .1))
                .lens(0, 56, 17, 1.5, 9.6, 20.6, 2, 15, 17.4, 1.3, 10, 20.6, 1.4, 15)
                .lens(56, 130, 18.4, 2.4, 5.4, 20.4, 1.6, 14.4, 17.6, 8, 1.4, 20.5, 2.4, 16);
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
        // (The Bureau has gone by then.)
        if (now % 10 == 0) goes(MeridianGuard.class);
        FOUR.forEach(GuynormanFilm::moves);
        clock = now + 1;
    }
    private static void goes(Class<? extends net.minecraft.world.entity.Entity> who) {
        level.getEntitiesOfClass(who, new net.minecraft.world.phys.AABB(BlockPos.containing(spot(CX, 0, CZ))).inflate(70)).forEach(net.minecraft.world.entity.Entity::discard);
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
        if (on() && clock < 40 && e.getEntity() == him()) PreviewQuiet.report("GUYFILM early hit " + e.getSource());
        if (on() && e.getEntity() instanceof ServerPlayer) e.setAmount(Math.min(e.getAmount(), 4));
    }

    // ------------------------------------------------------------------
    // Getting there
    // ------------------------------------------------------------------

    private static void setUp(MinecraftServer server, UUID id) {
        ServerPlayer you = server.getPlayerList().getPlayer(id);
        String[] names = {"one", "two", "three", "four"};
        long[] looks = {3, 8, 12, 5};
        for (int i = 0; i < 4; i++) {
            Vec3 at = spot(16 + 3 * i, 0, 4);
            ServerPlayer p = WorldwalkingPreviewLink.other(level, at, yaw(at, spot(CX, 0, CZ)), names[i], POWERS[i], new UUID(0x5a5aL * (i + 3), looks[i] * 0x9E3779B97F4A7C15L));
            PlayerProgressionService.setPowerLevel(p, 30);
            PlayerEnergyService.restore(p, 9999);
            FOUR.add(new Fighter(p));
        }
        var board = server.getScoreboard();
        var team = board.addPlayerTeam("four");
        team.setNameTagVisibility(net.minecraft.world.scores.Team.Visibility.NEVER);
        for (Fighter f : FOUR) board.addPlayerToTeam(f.p.getScoreboardName(), team);
        List<ServerPlayer> callers = FOUR.stream().map(f -> f.p).toList();
        if (GuyFight.begin(level, spot(CX, 0, CZ), callers) == null) PreviewQuiet.report("GUYFILM FAIL no fight");
        GuyFight.waits(100_000);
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
            mc.options.getSoundSourceOptionInstance(net.minecraft.sounds.SoundSource.MUSIC).set(FilmRoll.LIVE ? 1D : 0D);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Guyfilm-" + System.currentTimeMillis(),
                    new LevelSettings("Guynorman's film", GameType.CREATIVE, false, Difficulty.NORMAL, true, rules, WorldDataConfiguration.DEFAULT), new WorldOptions(20261221L, true, false),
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
            FlareWatch.hitsIn(server, 5 * 3_600_000L);
            server.overworld().setDayTime(Long.getLong("heroes.preview.guyfilm.time", 12_600L));
            level = NewWorld.world(server);
            site = Turning.noonday(level, BlockPos.ZERO);
            if (site == null) { PreviewQuiet.report("GUYFILM FAIL no Noonday"); return; }
            Vec3 at = spot(CX, 9, CZ);
            p.teleportTo(level, at.x, at.y, at.z, 0, 60);
            state = 1;
        });
        if (state == 1 && age % 10 == 0) server.execute(() -> {
            for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) if (!level.isPositionEntityTicking(BlockPos.containing(spot(CX, 0, CZ)).offset(x * 16, 0, z * 16))) return;
            if (state == 1) { setUp(server, id); state = 2; }
        });
        if (state == 2 && !FOUR.isEmpty()) {
            mc.options.hideGui = true;
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            if (++wait % 20 == 1) server.execute(() -> goes(MeridianGuard.class));
            if (wait == 160) FilmRoll.clock();
            if (wait == 200) { state = 3; server.execute(() -> { FilmRoll.level(server); clock = 0; state = 4; }); }
        }
        if (state == 4 && clock >= 0 && !FilmRoll.rolling()) FilmRoll.roll("GUYFILM");
        if (state == 4 && FilmRoll.rolling()) {
            Scene s = scene();
            if (s == null) { ended = true; FilmRoll.cut(); System.out.println("GUYFILM done"); PreviewQuiet.quit(); return; }
            FilmRoll.mark(s.name);
        }
    }
    private static double seconds() { return FilmRoll.rolling() ? FilmRoll.seconds() * 20 : 0; }
    /** The scene on the screen now, or null when it is over. */
    private static Scene scene() { double t = seconds(); for (Scene s : SCENES) if (t < s.began + s.length) return s; return null; }

    @SubscribeEvent public static void looks(RenderFrameEvent.Pre e) {
        if (!on() || state < 2 || SCENES.isEmpty()) return;
        Scene s = scene();
        if (s == null) return;
        double in = Math.max(0, seconds() - s.began);
        Lens l = s.lenses.getLast();
        for (Lens each : s.lenses) if (in < each.to) { l = each; break; }
        double k = Math.clamp((in - l.from) / (l.to - l.from), 0, 1);
        // (Slow out of its first place and into its last, and never quite still.)
        k = k * .4 + .6 * k * k * (3 - 2 * k);
        Vec3 eye = l.eye.lerp(l.eyeTo, k), at = l.at.lerp(l.atTo, k), breath = new Vec3(.03 * Math.sin(in * .09), .025 * Math.sin(in * .13 + 1), .03 * Math.cos(in * .07));
        TempestCamera.fix(spot(eye.x, eye.y, eye.z).add(breath), spot(at.x, at.y, at.z));
    }
    @SubscribeEvent public static void render(RenderFrameEvent.Post e) { if (on() && state >= 2) FilmRoll.frame(); }
}

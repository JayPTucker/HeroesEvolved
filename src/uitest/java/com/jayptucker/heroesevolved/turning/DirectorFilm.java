package com.jayptucker.heroesevolved.turning;

import com.jayptucker.heroesevolved.ability.AbilityUseResult;
import com.jayptucker.heroesevolved.ability.service.AbilityUseService;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.cooldown.CooldownService;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.flare.FlareWatch;
import com.jayptucker.heroesevolved.heavyweight.HeavyweightPreviewLink;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.outpost.MeridianGuard;
import com.jayptucker.heroesevolved.outpost.OutpostStructure;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.skills.Loadout;
import com.jayptucker.heroesevolved.turning.NoonMoves.Move;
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
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import org.jetbrains.annotations.Nullable;

/**
 * The Director's fight in Noonday's yard as four players fight it, filmed in one go ({@link FilmRoll}), all three of his phases long enough for the music of each to be heard:
 * {@code ./gradlew runClient --init-script tools/director-film.init.gradle}. The rules, his moves and what each power does are the game's own; who runs where, and when he begins
 * what, is written down here. Places are Noonday's own numbers ({@link NoonGeometry}), times are ticks from the start of a scene. ({@code uitest/GuynormanFilm} is the same for the
 * one who comes to that yard after him.)
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class DirectorFilm {
    private static final double CX = NoonGeometry.CX, CZ = NoonGeometry.CZ, FLOOR = NoonGeometry.FLOOR;
    /** Which scenes to film, in their own order. */
    private static final String ONLY = System.getProperty("heroes.preview.directorfilm.only", "");
    private static final int REDSHIFT = 0, WALKER = 1, HEAVY = 2, GREEN = 3;
    private static final ResourceLocation[] POWERS = {NewPowers.REDSHIFT, NewPowers.WORLDWALKING, NewPowers.HEAVYWEIGHT, NewPowers.OVERGROWTH};

    /** One of the four: where they are going and how fast, and whether they are in the air. */
    private static final class Fighter {
        final ServerPlayer p;
        Vec3 to;
        double speed = .25;
        Vec3 fly;
        boolean away;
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

    private static boolean on() { return Boolean.getBoolean("heroes.preview.directorfilm"); }
    private static Vec3 spot(double x, double up, double z) { return site.point(x, FLOOR + up, z); }
    private static float yaw(Vec3 from, Vec3 to) { return (float) Math.toDegrees(Math.atan2(-(to.x - from.x), to.z - from.z)); }
    private static @Nullable DirectorEntity him() { return NoonFight.now() == null ? null : NoonFight.now().director(); }
    private static void warn(String what) { PreviewQuiet.report("DIRECTORFILM WARN " + what + " at " + clock); }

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
    /** He begins {@code move}, meant for {@code at}. */
    private static Runnable cast(Move move, int at) { return () -> { NoonFight f = NoonFight.now(); if (f == null || !f.fighting()) warn(move + " wouldn't start"); else NoonMoves.begin(f, move, FOUR.get(at).p); }; }
    /** On to his next phase, or his end. */
    private static Runnable next() { return () -> PreviewQuiet.report("DIRECTORFILM " + NoonFight.next()); }
    /** Whatever he was doing he does no more, and he stands at {@code x}, {@code z}. */
    private static Runnable clean(double x, double z) {
        return () -> {
            FOUR.forEach(f -> { Casts.forget(f.p); f.away = false; });
            goes(net.minecraft.world.entity.item.ItemEntity.class);
            goes(MeridianGuard.class);
            NoonFight f = NoonFight.now();
            if (f == null || him() == null) { warn("he isn't there"); return; }
            NoonMoves.cancel(f);
            f.spent = 0;
            him().state(DirectorEntity.STANDING);
            Vec3 at = ground(spot(x, 0, z));
            him().getNavigation().stop();
            him().teleportTo(at.x, at.y, at.z);
            NoonMoves.face(him(), NoonMoves.level(spot(x, 0, 0).subtract(at)));
            // (Whole again as far as this part of him goes: nobody's blow brings the next one on before its time.)
            him().setHealth(him().getMaxHealth() * (f.phase() == 1 ? 1 : f.phase() == 2 ? .6F : .3F));
        };
    }
    /** {@code who} breaks the mirror nearest them. */
    private static Runnable breaks(int who, float much) {
        return () -> {
            ServerPlayer p = FOUR.get(who).p;
            p.swing(InteractionHand.MAIN_HAND, true);
            NoonFight.now().mirrors().stream().min(java.util.Comparator.comparingDouble(m -> m.distanceToSqr(p))).ifPresent(m -> m.hurt(p.damageSources().playerAttack(p), much));
        };
    }
    /** They look away from him, or back at him. */
    private static Runnable away(boolean away) { return () -> FOUR.forEach(f -> f.away = away); }

    private static String key(ServerPlayer p, String move) {
        var power = PlayerAbilityService.getData(p).assignedPower().orElseThrow().getKey();
        return Loadout.available(p, power).stream().filter(e -> e.action().definition().id().getPath().equals(move)).map(Loadout.Entry::key).findFirst().orElse(move);
    }
    private static void press(ServerPlayer p, String move) {
        if (him() != null) p.lookAt(EntityAnchorArgument.Anchor.EYES, him().getEyePosition().add(0, -.3, 0));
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
        // He comes out to bar the way.
        scene("out", 140).at(0, stand(REDSHIFT, 17, 5.4)).at(0, stand(WALKER, 19.4, 4.4)).at(0, stand(HEAVY, 22.4, 4.8)).at(0, stand(GREEN, 25, 6))
                .at(1, () -> NoonFight.bar(level, site, FOUR.stream().map(f -> f.p).toList()))
                .at(112, run(REDSHIFT, 14.8, 8, .2)).at(114, run(GREEN, 27, 8.6, .2)).at(118, run(HEAVY, 23.6, 7.4, .16))
                .lens(0, 62, 20.9, 1.5, .8, 20, 1.7, 20, 20.8, 1.4, 3, 19.8, 1.5, 21).lens(62, 140, 18.9, 1.2, 14.8, 20.2, 1.5, 19.6, 18.1, 1.1, 12.8, 20.4, 1.4, 17.2);
        // The staff, both ways, and whoever isn't in front of it.
        scene("sweep", 104).at(0, clean(20.5, 14)).at(0, stand(REDSHIFT, 20.3, 9.6)).at(0, stand(WALKER, 17.4, 16.4)).at(0, stand(HEAVY, 25, 12.4)).at(0, stand(GREEN, 22.6, 7.4))
                .at(4, run(REDSHIFT, 20.4, 11.6, .3)).at(8, cast(Move.SWEEP, REDSHIFT)).at(17, run(REDSHIFT, 17.4, 8.6, .8)).at(26, run(HEAVY, 22.6, 14.4, .28)).at(40, hit(HEAVY, 10))
                .at(48, run(WALKER, 18.6, 14.8, .26)).at(58, hit(WALKER, 8)).at(64, hit(HEAVY, 10)).at(74, run(REDSHIFT, 19.6, 11.8, .8)).at(80, hit(REDSHIFT, 8)).at(88, hit(REDSHIFT, 8))
                .lens(0, 104, 13.4, 1.8, 10.6, 20, 1.1, 12.8, 14, 1.5, 11.6, 19.6, 1.1, 12.4);
        // A line, through whoever he is after.
        scene("line", 96).at(0, clean(20.5, 17)).at(0, stand(WALKER, 19.6, 6)).at(0, stand(HEAVY, 26, 9.4)).at(0, stand(REDSHIFT, 14.6, 10.6)).at(0, stand(GREEN, 23.6, 4.6))
                .at(4, cast(Move.LINE, WALKER)).at(16, run(WALKER, 14.6, 5.4, .42)).at(44, cast(Move.LINE, HEAVY)).at(55, run(HEAVY, 29, 6.4, .4)).at(64, run(REDSHIFT, 18.6, 14.6, .8)).at(72, hit(REDSHIFT, 8)).at(80, hit(REDSHIFT, 8))
                .lens(0, 96, 12.4, 4.2, 3.4, 19.6, .8, 11.6, 13.8, 3.2, 5, 20.4, 1, 14);
        // His noon: into a mirror's shadow, or out of luck.
        scene("noon", 156).at(0, clean(20.5, 14)).at(0, stand(REDSHIFT, 19, 9)).at(0, stand(WALKER, 15.6, 11)).at(0, stand(HEAVY, 17.6, 6.6)).at(0, stand(GREEN, 22.4, 8.4))
                .at(4, cast(Move.NOON, REDSHIFT)).at(24, run(WALKER, 8.7, 7.7, .28)).at(28, run(HEAVY, 8, 7.1, .28)).at(34, run(GREEN, 9.2, 7.3, .3)).at(50, run(REDSHIFT, 8.4, 7.8, .9))
                .at(88, run(REDSHIFT, 18.8, 12.6, .9)).at(90, run(WALKER, 17.4, 14.4, .32)).at(90, run(HEAVY, 21, 11.6, .32)).at(92, run(GREEN, 14.4, 10.4, .3))
                .at(100, hit(REDSHIFT, 10)).at(108, hit(REDSHIFT, 10)).at(118, tap(GREEN, "overgrowth_burr")).at(124, hit(WALKER, 10)).at(132, hit(HEAVY, 14)).at(138, hit(WALKER, 10)).at(146, hit(HEAVY, 14))
                .lens(0, 84, 8.4, 2.4, 4, 14.6, 2.1, 11, 7.6, 2, 5, 14.6, 2.3, 11).lens(84, 156, 26, 1.4, 9.8, 20.6, 1.2, 13.4, 24.6, 1.4, 9.8, 20.5, 1.2, 13.8);
        // Look away from it.
        scene("flash", 96).at(0, clean(20.5, 16)).at(0, stand(REDSHIFT, 17.4, 9.6)).at(0, stand(WALKER, 19.6, 7.6)).at(0, stand(HEAVY, 22.6, 8.4)).at(0, stand(GREEN, 25, 10.4))
                .at(8, cast(Move.FLASH, WALKER)).at(24, away(true)).at(48, away(false)).at(52, run(HEAVY, 22, 13.8, .28)).at(56, tap(GREEN, "overgrowth_tendril")).at(74, hit(HEAVY, 12)).at(84, hit(HEAVY, 12))
                .lens(0, 96, 21, 1.3, 3.8, 20.6, 1.6, 14, 20.4, 1.3, 5.4, 20.6, 1.5, 15);
        // A ring under each of them.
        scene("rings", 96).at(0, clean(20.5, 17)).at(0, stand(REDSHIFT, 15, 9)).at(0, stand(WALKER, 19, 6.6)).at(0, stand(HEAVY, 24, 8)).at(0, stand(GREEN, 28, 11))
                .at(4, cast(Move.FOCUS, WALKER)).at(14, run(REDSHIFT, 12, 13.6, .7)).at(16, run(WALKER, 18.4, 11.4, .34)).at(18, run(HEAVY, 23.4, 12.6, .34)).at(20, run(GREEN, 25.6, 15, .34))
                .at(52, press(WALKER, "worldwalking_drawing_cut")).at(56, release(WALKER, "worldwalking_drawing_cut")).at(70, hit(HEAVY, 10))
                .lens(0, 96, 10.4, 6, 3.6, 20.2, .4, 11, 12.4, 4.4, 5, 20.6, .8, 13);
        // The light that shields him, broken, and back through him.
        scene("mirror", 130).at(0, clean(20.5, 14)).at(0, stand(HEAVY, 13.4, 6.4)).at(0, stand(REDSHIFT, 21, 9)).at(0, stand(WALKER, 24.4, 10)).at(0, stand(GREEN, 15, 11.4))
                .at(4, run(HEAVY, 11.8, 7.4, .24)).at(16, breaks(HEAVY, 20)).at(30, breaks(HEAVY, 20)).at(44, breaks(HEAVY, 200)).at(45, breaks(HEAVY, 200))
                .at(54, run(REDSHIFT, 20.6, 12.2, .8)).at(58, run(WALKER, 22.4, 13, .3)).at(62, hit(REDSHIFT, 12)).at(70, hit(REDSHIFT, 12)).at(74, hit(WALKER, 10)).at(82, hit(REDSHIFT, 12)).at(86, tap(GREEN, "overgrowth_burr")).at(92, hit(WALKER, 10)).at(100, hit(REDSHIFT, 12))
                .lens(0, 50, 14.6, 1.6, 3.6, 11.4, 2, 9, 14, 1.4, 4.4, 12, 2, 9.4).lens(50, 130, 16.6, 1.4, 9.6, 20.5, 1.2, 13.4, 17.6, 1.3, 10, 20.6, 1.2, 13.8);
        // Something heavy.
        scene("hurl", 110).at(0, clean(20.5, 16)).at(0, stand(HEAVY, 14.6, 8.4)).at(0, stand(REDSHIFT, 26.6, 9)).at(0, stand(WALKER, 22.6, 7)).at(0, stand(GREEN, 18, 5.6))
                .at(4, cast(Move.LINE, REDSHIFT)).at(12, () -> HeavyweightPreviewLink.slab(FOUR.get(HEAVY).p)).at(18, run(REDSHIFT, 29.4, 13, .7)).at(38, tap(HEAVY, "heavyweight_hurl"))
                .at(56, run(REDSHIFT, 22.4, 15, .8)).at(60, tap(REDSHIFT, "redshift_bow_shock")).at(72, hit(REDSHIFT, 12)).at(80, run(WALKER, 20.6, 13.4, .3)).at(98, hit(WALKER, 10))
                .lens(0, 110, 12.4, 1.8, 5, 18.8, 1.5, 12.6, 13.6, 1.6, 6, 20.2, 1.5, 15);
        // A third of him gone: everybody out here, now.
        scene("two", 130).at(0, clean(20.5, 15)).at(0, stand(REDSHIFT, 23, 12.4)).at(0, stand(WALKER, 24.4, 11)).at(0, stand(HEAVY, 21, 12.4)).at(0, stand(GREEN, 25.6, 9))
                .at(6, hit(HEAVY, 14)).at(28, next()).at(90, run(REDSHIFT, 18, 13, .5)).at(72, run(HEAVY, 21, 12.6, .26)).at(98, hit(REDSHIFT, 10)).at(110, hit(HEAVY, 14))
                .lens(0, 66, 18.2, .9, 12.4, 20.5, 1.8, 15, 16.8, .8, 11, 20.4, 2.1, 15.2).lens(66, 130, 10.6, 5.2, 3.6, 21, 1, 14.4, 12, 4.4, 4.6, 20.6, 1, 14);
        // A line for each of them.
        scene("lines", 100).at(0, clean(20.5, 16)).at(0, stand(REDSHIFT, 14, 8)).at(0, stand(WALKER, 18, 5)).at(0, stand(HEAVY, 23, 5.4)).at(0, stand(GREEN, 27.4, 9))
                .at(4, cast(Move.LINE, WALKER)).at(16, run(REDSHIFT, 10.6, 12.6, .7)).at(17, run(WALKER, 14, 3.4, .4)).at(16, run(HEAVY, 19.8, 7.6, .4)).at(18, run(GREEN, 24.6, 12, .4))
                .at(46, tap(GREEN, "overgrowth_tendril")).at(52, run(HEAVY, 20.8, 13.6, .28)).at(76, hit(HEAVY, 14)).at(86, hit(HEAVY, 14))
                .lens(0, 100, 20.4, 6.6, 1.4, 20.5, .4, 10.6, 20.6, 4.4, 3, 20.6, .8, 13);
        // Rings, and rings again where they have run to.
        scene("again", 110).at(0, clean(20.5, 17)).at(0, stand(REDSHIFT, 16, 11)).at(0, stand(WALKER, 19, 8)).at(0, stand(HEAVY, 23, 9)).at(0, stand(GREEN, 27, 12))
                .at(4, cast(Move.FOCUS, WALKER)).at(14, run(REDSHIFT, 11.4, 14, .7)).at(16, run(WALKER, 15.4, 5.4, .36)).at(18, run(HEAVY, 25.6, 5.4, .36)).at(18, run(GREEN, 30.6, 14.6, .36))
                .at(38, run(REDSHIFT, 17.4, 14, .7)).at(38, run(WALKER, 20, 9, .4)).at(39, run(HEAVY, 22, 10.4, .4)).at(40, run(GREEN, 26.6, 15.4, .4))
                .at(66, hit(REDSHIFT, 12)).at(76, run(WALKER, 19.4, 14, .3)).at(94, hit(WALKER, 10))
                .lens(0, 110, 11, 6, 3.4, 20.4, .4, 11.2, 13, 4.4, 4.6, 20.6, .8, 13.2);
        // Behind one of his own mirrors, and then all of them at once.
        scene("shade", 170).at(0, clean(20.5, 14)).at(0, stand(REDSHIFT, 22, 9)).at(0, stand(WALKER, 25.6, 11)).at(0, stand(HEAVY, 23.6, 7)).at(0, stand(GREEN, 18.4, 8.4))
                .at(4, cast(Move.NOON, REDSHIFT)).at(20, run(WALKER, 31.6, 20.2, .32)).at(20, run(HEAVY, 32.2, 20.5, .38)).at(20, run(GREEN, 31.2, 20.4, .4)).at(48, run(REDSHIFT, 31.9, 19.8, .9))
                .at(88, run(REDSHIFT, 22.2, 12.6, .9)).at(90, run(WALKER, 23.6, 14.4, .34)).at(90, run(HEAVY, 20, 11.4, .36)).at(92, run(GREEN, 26.6, 10.4, .3))
                .at(102, hit(REDSHIFT, 10)).at(110, hit(REDSHIFT, 10)).at(118, tap(GREEN, "overgrowth_burr")).at(124, hit(WALKER, 10)).at(130, hit(HEAVY, 14)).at(138, hit(WALKER, 10)).at(146, hit(HEAVY, 14)).at(156, hit(REDSHIFT, 10))
                .lens(0, 84, 33.4, 2.4, 22.5, 25, 1.9, 16.2, 33, 2, 22.4, 25, 2.1, 16.2).lens(84, 170, 15.2, 1.4, 9.4, 20.4, 1.2, 13.6, 16.6, 1.4, 9.8, 20.6, 1.2, 13.8);
        // It has to go somewhere.
        scene("three", 110).at(0, clean(20.5, 15)).at(0, stand(REDSHIFT, 17.4, 12.4)).at(0, stand(WALKER, 16.6, 10.6)).at(0, stand(HEAVY, 19.8, 12.4)).at(0, stand(GREEN, 15, 9))
                .at(6, hit(HEAVY, 14)).at(28, next()).at(90, run(REDSHIFT, 19, 13, .4)).at(72, run(HEAVY, 20.6, 12.4, .24)).at(84, hit(REDSHIFT, 10)).at(94, hit(HEAVY, 14))
                .lens(0, 110, 22.4, .9, 12.4, 20.5, 1.9, 15, 23.8, .8, 10.8, 20.5, 2.2, 15.2);
        // He leans on it, through one of them, till a friend is at him.
        scene("wick", 176).at(0, clean(20.5, 17)).at(0, stand(REDSHIFT, 20, 8)).at(0, stand(WALKER, 13.6, 11)).at(0, stand(HEAVY, 27, 10)).at(0, stand(GREEN, 17, 5.4))
                .at(6, cast(Move.WICK, REDSHIFT)).at(40, run(REDSHIFT, 16.4, 8.6, .12)).at(76, run(HEAVY, 22.6, 15.4, .26)).at(100, hit(HEAVY, 20)).at(108, hit(HEAVY, 20)).at(116, hit(HEAVY, 20)).at(124, hit(HEAVY, 20))
                .at(128, run(WALKER, 18.6, 15, .32)).at(138, tap(GREEN, "overgrowth_burr")).at(148, hit(WALKER, 10)).at(158, hit(HEAVY, 14))
                .lens(0, 84, 17.6, 1.4, 5, 20.2, 1.7, 13.4, 17, 1.4, 5.8, 20, 1.7, 14).lens(84, 176, 16.6, 1.4, 13, 20.8, 1.4, 16.4, 17.6, 1.3, 13.6, 20.8, 1.4, 16.6);
        // Two of everything, crossing.
        scene("cross", 116).at(0, clean(20.5, 16)).at(0, stand(REDSHIFT, 14, 9)).at(0, stand(WALKER, 18, 6)).at(0, stand(HEAVY, 23.4, 6)).at(0, stand(GREEN, 27.4, 10))
                .at(4, cast(Move.LINE, WALKER)).at(15, run(REDSHIFT, 11, 13, .7)).at(16, run(WALKER, 14.4, 4.4, .4)).at(16, run(HEAVY, 20.2, 8.4, .4)).at(17, run(GREEN, 25, 13, .4))
                .at(34, run(REDSHIFT, 14.6, 16.6, .8)).at(34, run(WALKER, 18, 3.6, .42)).at(34, run(HEAVY, 23.4, 9.8, .42)).at(34, run(GREEN, 28.4, 15.4, .42))
                .at(66, run(REDSHIFT, 19, 14.6, .8)).at(74, hit(REDSHIFT, 12)).at(82, tap(WALKER, "worldwalking_drawing_cut")).at(88, hit(REDSHIFT, 12)).at(100, hit(REDSHIFT, 12))
                .lens(0, 116, 11, 6.4, 3, 20.2, .4, 10.8, 13, 4.6, 4.4, 20.6, .8, 13);
        // The staff again, and no gap in it any more.
        scene("staff", 104).at(0, clean(20.5, 15)).at(0, stand(REDSHIFT, 18, 9)).at(0, stand(WALKER, 24.6, 13.4)).at(0, stand(HEAVY, 20.8, 11.6)).at(0, stand(GREEN, 17.4, 17))
                .at(4, cast(Move.SWEEP, HEAVY)).at(13, run(HEAVY, 21.4, 8.4, .42)).at(40, run(HEAVY, 23.8, 9.6, .3)).at(44, run(WALKER, 22.6, 15.6, .3)).at(56, hit(WALKER, 10)).at(60, run(REDSHIFT, 19.6, 11.6, .8)).at(66, hit(REDSHIFT, 12)).at(74, tap(GREEN, "overgrowth_burr"))
                .at(80, hit(WALKER, 10)).at(84, hit(REDSHIFT, 12)).at(94, hit(REDSHIFT, 12))
                .lens(0, 104, 14, 1.7, 9.6, 20.6, 1.1, 13.2, 14.8, 1.5, 9.6, 21.4, 1.1, 11.8);
        // Rings, three times over.
        scene("thrice", 96).at(0, clean(20.5, 17)).at(0, stand(REDSHIFT, 15, 11)).at(0, stand(WALKER, 18.6, 7.6)).at(0, stand(HEAVY, 22, 9.4)).at(0, stand(GREEN, 26, 12))
                .at(4, cast(Move.FOCUS, WALKER)).at(14, run(REDSHIFT, 11.4, 14.4, .7)).at(14, run(WALKER, 14.6, 5, .4)).at(15, run(HEAVY, 22.4, 4.6, .4)).at(16, run(GREEN, 30, 14.6, .4))
                .at(34, run(REDSHIFT, 16, 16, .7)).at(34, run(WALKER, 18, 8.6, .42)).at(34, run(HEAVY, 21.6, 9.8, .42)).at(35, run(GREEN, 25.6, 16.6, .42))
                .at(54, run(REDSHIFT, 14.6, 11, .7)).at(54, run(WALKER, 15.4, 12, .42)).at(54, run(HEAVY, 24.6, 13.4, .42)).at(55, run(GREEN, 26, 11.6, .42))
                .lens(0, 96, 20.8, 6.8, 2, 20.4, .4, 11, 20.5, 5, 3.4, 20.5, .8, 13);
        // The last one.
        scene("last", 184).at(0, clean(20.5, 14)).at(0, stand(REDSHIFT, 19.6, 9)).at(0, stand(WALKER, 15.4, 10.4)).at(0, stand(HEAVY, 17.4, 6.4)).at(0, stand(GREEN, 22, 7.4))
                .at(4, cast(Move.NOON, REDSHIFT)).at(20, run(WALKER, 8.7, 7.7, .28)).at(24, run(HEAVY, 8, 7.1, .28)).at(28, run(GREEN, 9.2, 7.3, .34)).at(50, run(REDSHIFT, 8.4, 7.8, .9))
                .at(84, run(REDSHIFT, 19, 12.4, .9)).at(86, run(WALKER, 17.6, 14.4, .36)).at(86, run(HEAVY, 21, 11.4, .36)).at(88, run(GREEN, 23.8, 11.6, .36))
                .at(98, hit(REDSHIFT, 12)).at(106, hit(REDSHIFT, 12)).at(114, hit(WALKER, 10)).at(120, hit(HEAVY, 14)).at(128, hit(GREEN, 8)).at(134, hit(WALKER, 10)).at(142, hit(HEAVY, 14)).at(150, hit(REDSHIFT, 12)).at(158, hit(GREEN, 8)).at(168, hit(HEAVY, 14))
                .lens(0, 82, 14.4, 5, 5, 19.4, 1.8, 12.6, 13.2, 4.2, 5.8, 19.4, 2.2, 12.8).lens(82, 184, 25.4, 1.4, 9.6, 20.6, 1.2, 13.4, 23.2, 1.3, 9.4, 20.6, 1.2, 13.8);
        // Two hundred and eleven, and one.
        scene("down", 350).at(0, clean(20.5, 15)).at(0, stand(REDSHIFT, 15.6, 11.4)).at(0, stand(WALKER, 16.2, 14)).at(0, stand(HEAVY, 21.6, 12.6)).at(0, stand(GREEN, 24.4, 12))
                .at(2, next()).at(26, run(REDSHIFT, 17.4, 10, .07)).at(30, run(HEAVY, 21.4, 9.4, .07)).at(34, run(GREEN, 25, 10.6, .07))
                .at(140, run(WALKER, 19, 13.4, .1)).at(220, run(HEAVY, 21.2, 17, .1)).at(230, run(REDSHIFT, 19.6, 16.4, .1)).at(236, run(GREEN, 22.6, 15.4, .1))
                .lens(0, 104, 18.3, 1.2, 11.8, 20.5, 1, 15, 18.9, 1, 12.6, 20.5, .9, 15).lens(104, 350, 20.5, 2.2, 7, 20.4, 1.6, 16, 20.5, 12, 1, 20.4, 7, 22);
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
        Vec3 at = p.position(), next = at;
        if (f.fly != null) {
            next = at.add(f.fly);
            f.fly = new Vec3(f.fly.x * .91, (f.fly.y - .08) * .98, f.fly.z * .91);
            Vec3 floor = ground(next);
            if (f.fly.y < 0 && next.y <= floor.y) { next = floor; f.fly = null; }
        } else {
            Vec3 way = f.to.subtract(at).multiply(1, 0, 1);
            double far = way.length();
            if (far > .05) next = ground(at.add(way.scale(Math.min(f.speed, far) / far)));
            else if (p.isSprinting()) p.setSprinting(false);
        }
        p.setOnGround(f.fly == null);
        p.setPos(next);
        Vec3 gone = next.subtract(at).multiply(1, 0, 1);
        if (gone.lengthSqr() > .02 && f.fly == null) { float yaw = yaw(at, next); p.setYRot(yaw); p.setYHeadRot(yaw); p.setYBodyRot(yaw); p.setXRot(0); }
        else if (him() != null) { Vec3 to = him().position().add(0, 1.6, 0), eye = p.getEyePosition(); p.lookAt(EntityAnchorArgument.Anchor.EYES, f.away ? eye.scale(2).subtract(to) : to); p.setYHeadRot(p.getYRot()); p.setYBodyRot(p.getYRot()); }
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
        // (He does only what he is told.)
        NoonFight.hold(200);
        FOUR.forEach(DirectorFilm::moves);
        clock = now + 1;
    }
    private static void goes(Class<? extends net.minecraft.world.entity.Entity> who) {
        level.getEntitiesOfClass(who, new net.minecraft.world.phys.AABB(BlockPos.containing(spot(CX, 0, CZ))).inflate(70)).forEach(net.minecraft.world.entity.Entity::discard);
    }
    /** On the screen too everybody is where the new scene has them, and slides there from nowhere. */
    private static void cut() {
        record Put(int id, Vec3 at, float yaw) {}
        List<Put> all = new ArrayList<>();
        for (Fighter f : FOUR) { if (him() != null) f.p.lookAt(EntityAnchorArgument.Anchor.EYES, him().position().add(0, 1.6, 0)); all.add(new Put(f.p.getId(), f.p.position(), f.p.getYRot())); }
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
            mc.options.fov().set(50);
            mc.options.getSoundSourceOptionInstance(net.minecraft.sounds.SoundSource.MASTER).set(FilmRoll.LIVE ? 1D : 0D);
            mc.options.getSoundSourceOptionInstance(net.minecraft.sounds.SoundSource.MUSIC).set(FilmRoll.LIVE ? 1D : 0D);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Directorfilm-" + System.currentTimeMillis(),
                    new LevelSettings("The Director's film", GameType.CREATIVE, false, Difficulty.NORMAL, true, rules, WorldDataConfiguration.DEFAULT), new WorldOptions(20261221L, true, false),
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
            server.overworld().setDayTime(Long.getLong("heroes.preview.directorfilm.time", 4_000L));
            level = NewWorld.world(server);
            site = Turning.noonday(level, BlockPos.ZERO);
            if (site == null) { PreviewQuiet.report("DIRECTORFILM FAIL no Noonday"); return; }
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
            // (Played live, a fight that begins while the land is still being made runs slower than its music: once the server keeps its pace.)
            if (wait >= 200 && (!FilmRoll.LIVE || wait > 300 && server.getAverageTickTimeNanos() < 20_000_000L)) { state = 3; server.execute(() -> { FilmRoll.level(server); clock = 0; state = 4; }); }
        }
        if (state == 4 && clock >= 0 && !FilmRoll.rolling()) FilmRoll.roll("DIRECTORFILM");
        if (state == 4 && FilmRoll.rolling()) {
            Scene s = scene();
            if (s == null) { ended = true; FilmRoll.cut(); System.out.println("DIRECTORFILM done"); PreviewQuiet.quit(); return; }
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

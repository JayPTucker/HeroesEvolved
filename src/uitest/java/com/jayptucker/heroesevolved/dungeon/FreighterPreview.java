package com.jayptucker.heroesevolved.dungeon;

import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import com.jayptucker.heroesevolved.uitest.PreviewQuiet;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static com.jayptucker.heroesevolved.dungeon.FreighterGeometry.*;

/**
 * The Halcyon Drift, photographed where she really lies in the new world: her outside by day and night, every room, the
 * hold turning over, each Endborn and what it does, the engine room's steam, every move of the Navigator, her coils, her
 * end, her bar and the Ship's Compass. Run with {@code ./gradlew runClient --init-script tools/freighter-preview.init.gradle}
 * ({@code "-Pscenes=(nav|hold).*"} picks scenes by name: outside, rooms, throne, landfalls, hold, endborn, engine, nav, compass, inland); shots land
 * in {@code build/freighter-preview/screenshots/}.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class FreighterPreview {
    private static final String TAG = "FREIGHTER_PREVIEW";
    /** Only the chart room's photographs want the first town and its story: choosing it takes a while. */
    private static final boolean TOWN = System.getProperty("heroes.preview.scenes", ".*").equals("landfalls");
    private record Step(int after, Runnable run) {}
    private static final ArrayDeque<Step> STEPS = new ArrayDeque<>();
    private static boolean started, planned;
    private static int ticks, age, wait, photos;
    private static String pending;
    /** Where she stands; another once {@link #inland} has moved her. */
    private static volatile Run run;
    private static final List<EndbornEntity> MODELS = new ArrayList<>();

    private static boolean on() { return Boolean.getBoolean("heroes.preview.freighter"); }

    // ------------------------------------------------------------------ the driver

    private static void then(int wait, Runnable step) { STEPS.add(new Step(wait, step)); }
    private static void server(int wait, Consumer<ServerPlayer> action) {
        then(wait, () -> {
            var mc = Minecraft.getInstance();
            var id = mc.player.getUUID();
            var server = mc.getSingleplayerServer();
            server.execute(() -> PreviewQuiet.guard("server step", () -> action.accept(server.getPlayerList().getPlayer(id))));
        });
    }
    /** Looks from one spot of her own numbers to another, and photographs it {@code settle} ticks later. */
    private static void shot(int settle, String name, double x, double y, double z, double lx, double ly, double lz) {
        look(0, x, y, z, lx, ly, lz);
        snap(settle, name);
    }
    private static void look(int wait, double x, double y, double z, double lx, double ly, double lz) {
        then(wait, () -> TempestCamera.fix(run.world(x, y, z), run.world(lx, ly, lz)));
    }
    private static void snap(int wait, String name) { then(wait, () -> pending = name + ".png"); then(2, () -> {}); }
    private static void put(int wait, double x, double y, double z, float yaw) {
        server(wait, p -> { Vec3 at = run.world(x, y, z); p.teleportTo(run.level, at.x, at.y, at.z, yaw, 0); p.setDeltaMovement(Vec3.ZERO); });
    }
    /** Into a room as anyone comes to it: by the bow first, or the ship puts them back outside. */
    private static void walk(double x, double y, double z) { put(0, 9.5, 3, 11.5, -90); then(8, () -> {}); put(0, x, y, z, -90); }
    private static void mode(GameType type) {
        server(0, p -> {
            p.setGameMode(type);
            // Blows grow with hearts, so ten hearts nothing can take, not a thousand.
            p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 200_000, 4, false, false, false));
            p.setHealth(p.getMaxHealth());
            if (type == GameType.CREATIVE) { p.getAbilities().flying = true; p.onUpdateAbilities(); }
        });
    }
    /** Straight to {@code room}, everything before it won. */
    private static void to(int room) {
        server(0, p -> {
            run.startAgain();
            if (run.open() > room || run.cleared()) Dungeons.reset(run);
            while (run.open() < room) run.won();
        });
        then(30, () -> {});
    }
    private static void model(EndbornEntity.Kind kind, double x, double z, float yaw, Consumer<EndbornEntity> also) {
        server(0, p -> {
            EndbornEntity e = ModEntities.ENDBORN.get().create(run.level);
            e.kind(kind);
            e.setNoAi(true);
            Vec3 at = run.world(x, 3, z);
            e.moveTo(at.x, at.y, at.z, yaw, 0);
            e.setYBodyRot(yaw); e.setYHeadRot(yaw);
            e.setPersistenceRequired();
            run.level.addFreshEntity(e);
            MODELS.add(e);
            also.accept(e);
        });
    }
    private static void act(int wait, EndbornEntity.Act act) { server(wait, p -> MODELS.forEach(e -> e.act(act))); }
    private static void clearModels() { server(0, p -> { MODELS.forEach(net.minecraft.world.entity.Entity::discard); MODELS.clear(); }); then(3, () -> {}); }
    /** For the story's own photographs of her ({@code reborn/ShipStage}): everything before {@code room} won, and who keeps the last. */
    public static void won(Run at, int room) { while (at.open() < room) at.won(); }
    public static NavigatorEntity keeper(Run at) { return at.fight() instanceof Freighter.AfterHold a ? a.keeper : null; }
    private static NavigatorEntity keeper() { return run.fight() instanceof Freighter.AfterHold a ? a.keeper : null; }

    // ------------------------------------------------------------------ the scenes

    private static void scene(String name, Runnable scene) {
        if (name.matches(System.getProperty("heroes.preview.scenes", ".*"))) scene.run();
    }

    private static void plan() {
        scene("outside", FreighterPreview::outside);
        scene("rooms", FreighterPreview::rooms);
        scene("throne", FreighterPreview::throne);
        scene("landfalls", FreighterPreview::landfalls);
        scene("endborn", FreighterPreview::endborn);
        scene("hold", FreighterPreview::hold);
        scene("engine", FreighterPreview::engine);
        scene("nav", FreighterPreview::nav);
        scene("compass", FreighterPreview::compass);
        scene("inland", FreighterPreview::inland);
        then(10, () -> {
            PreviewQuiet.report(TAG + " photographed " + photos);
            PreviewQuiet.quit();
        });
    }

    private static void outside() {
        mode(GameType.CREATIVE);
        put(0, -20.5, 14, 11.5, -90);
        shot(120, "a1-bow", -30, 26, -30, 40, 6, 11);
        shot(10, "a2-door", -9, 4.6, 11.5, 12, 6, 11.5);
        put(0, 60, 40, -30, 0);
        shot(100, "a3-side", 66, 34, -62, 68, 8, 11);
        shot(10, "a4-far-side", 24, 26, 76, 72, 8, 11);
        put(0, 150, 24, 11.5, 90);
        shot(80, "a5-stern", 166, 22, -12, 118, 11, 11);
        server(0, p -> p.getServer().overworld().setDayTime(18_000));
        put(0, -20.5, 14, 11.5, -90);
        shot(80, "a6-bow-night", -30, 26, -30, 40, 6, 11);
        server(0, p -> p.getServer().overworld().setDayTime(5_000));
    }

    /** The throne room over the crew deck with nobody in it: its hatch shut, then open, up the stair, and the hall from each end. */
    private static void throne() {
        mode(GameType.CREATIVE);
        to(CREW);
        mode(GameType.SPECTATOR);
        put(0, 60.5, 4, 16.5, 0);
        shot(200, "t1-hatch-shut", 60.2, 4.62, 15.4, 62.6, 4, 18.5);
        server(0, p -> { if (run.open() == CREW) run.won(); });
        shot(60, "t2-hatch-open", 60.2, 4.62, 15.4, 62.6, 4, 18.5);
        shot(6, "t3-the-stair", 62.9, 4.8, 19.8, 58, 7.6, 20);
        shot(6, "t4-coming-up", 58.4, 10.4, 19.9, 62, 11, 9);
        shot(6, "t5-from-the-doors", 48.6, 10.7, 11.5, 69.5, 11.6, 11.5);
        shot(12, "t6-the-seat", 64.6, 11.9, 14.4, 70, 12.6, 11.2);
        shot(6, "t7-from-the-seat", 70, 13.4, 11.5, 48, 10, 11.5);
        shot(6, "t8-barred-doors", 53, 11, 14.4, 46, 11.4, 11);
        shot(6, "t9-across", 50.5, 14, 3.2, 66, 9.6, 16);
        look(0, 40, 11.6, 11.5, 46, 11.4, 11.5);
        snap(6, "t10-from-the-hold");
        to(CREW);
    }

    /** The Navigator's wall of everyone who fell, from the passage, from inside, close up, and the book beside it. */
    private static void landfalls() {
        mode(GameType.CREATIVE);
        to(CREW);
        server(0, p -> com.jayptucker.heroesevolved.landfalls.LandfallStage.fall(p.getServer(), run, 6));
        mode(GameType.SPECTATOR);
        // (Behind the wall: a spectator sees its own head as a pale box, and it cuts a hole in anything drawn as a block entity.)
        put(0, 68.5, 3, -2.5, 180);
        shot(300, "l1-from-the-passage", 68.5, 4.62, 12.6, 68.5, 4.8, 2);
        shot(4, "l2-walking-past", 61.5, 4.62, 11.8, 69.5, 4.6, 3);
        shot(4, "l3-inside", 68.5, 4.62, 7.6, 68.5, 5.1, 2);
        shot(4, "l4-the-stand", 70.6, 5.1, 7.3, 65.6, 3.9, 2.8);
        shot(4, "l5-close", 67.4, 5.3, 4.1, 67.3, 5.4, 2);
        shot(4, "l6-the-table", 65.8, 5.0, 6.4, 71.3, 3.9, 3.2);
        then(4, () -> com.jayptucker.heroesevolved.landfalls.LandfallStage.look(run));
        snap(10, "l7-looking-at-it");
        then(2, () -> Minecraft.getInstance().screen.mouseScrolled(420, 330, 0, 5));
        snap(6, "l8-closer");
        for (int i = 0; i < 14; i++) {
            int page = i;
            then(2, () -> com.jayptucker.heroesevolved.landfalls.LandfallStage.read(Minecraft.getInstance().getSingleplayerServer(), page));
            snap(4, String.format("m%02d-page", i + 1));
        }
        then(2, () -> Minecraft.getInstance().setScreen(null));
    }

    /** Where there is no water near: deeper in the ground, with the land banked up her sides. Last, because she is moved. */
    private static void inland() {
        mode(GameType.CREATIVE);
        server(0, p -> {
            Dungeon plan = run.plan;
            net.minecraft.core.BlockPos best = null;
            double score = Double.NEGATIVE_INFINITY;
            for (int i = 0; i < 200; i++) {
                int x = run.corner.getX() + run.level.random.nextInt(4000) - 2000, z = run.corner.getZ() + run.level.random.nextInt(4000) - 2000;
                var at = new net.minecraft.core.BlockPos(x, com.jayptucker.heroesevolved.newworld.LandingSpots.height(run.level, x, z), z);
                Double s = plan.judge(run.level, at);
                // Beside water a place is worth more than flat ground ever is.
                if (s != null && s <= 0 && s > score) { score = s; best = at; }
            }
            PreviewQuiet.report(TAG + (best == null ? " FAIL no inland place found" : " PASS an inland place: slope " + -score));
            if (best == null) return;
            Dungeons.remove(p.getServer(), plan.name());
            run = Dungeons.build(run.level, plan, plan.anchor(run.level, best));
        });
        // Looking at 200 places and building her takes the server a few seconds.
        then(200, () -> {});
        put(0, -20.5, 14, 11.5, -90);
        shot(140, "h1-inland-bow", -30, 24, -30, 40, 6, 11);
        shot(10, "h2-inland-door", -11, 5, 9, 12, 6, 11.5);
        put(0, 60, 40, -30, 0);
        shot(120, "h3-inland-side", 66, 30, -56, 68, 6, 11);
        shot(10, "h4-inland-far-side", 30, 22, 70, 72, 6, 11);
    }

    private static void rooms() {
        mode(GameType.CREATIVE);
        to(FOREPEAK);
        put(0, 9.5, 5, 11.5, -90);
        shot(60, "b1-forepeak", 3.5, 5, 9, 18, 5, 12);
        put(0, 32.5, 6, 11.5, -90);
        shot(50, "b2-hold", 20.8, 6, 4, 44, 6, 14);
        shot(5, "b3-hold-back", 43.6, 10, 19, 22, 5, 6);
        put(0, 60, 4, 11.5, -90);
        shot(50, "b4-crew", 47.8, 5, 11.5, 70, 4.4, 11.5);
        shot(5, "b5-crew-cabin", 62.6, 5.2, 7.6, 59.4, 3.8, 3.6);
        put(0, 85, 6, 11.5, -90);
        shot(50, "b6-engine", 74.8, 7, 4, 96, 5, 14);
        shot(5, "b7-engine-back", 95.6, 9, 18.6, 78, 4, 6);
        put(0, 112, 8, 11.5, -90);
        shot(50, "b8-after", 99.8, 9, 3, 124, 5, 14);
        shot(5, "b9-after-above", 112.5, 14.4, 3, 112.5, 3, 12);
        put(0, 130.5, 4, 11.5, -90);
        shot(50, "b10-locker", 128.6, 5.6, 8, 133, 4, 14);
    }

    private static void endborn() {
        to(HOLD);
        mode(GameType.CREATIVE);
        put(0, 24.5, 8, 11.5, -90);
        model(EndbornEntity.Kind.STRIDER, 28.5, 7.2, -90, e -> {});
        model(EndbornEntity.Kind.HAULER, 28.5, 10.4, -90, e -> {});
        model(EndbornEntity.Kind.STRIDER, 28.5, 4.4, -90, e -> com.jayptucker.heroesevolved.gifted.GiftedMobs.bestow(e, com.jayptucker.heroesevolved.ability.registry.ModAbilities.CRYOKINESIS_ID,
                com.jayptucker.heroesevolved.gifted.Rarity.RARE, true, com.jayptucker.heroesevolved.gifted.Gift.Origin.WILD, null, null));
        shot(40, "c1-the-kinds", 33.4, 5.3, 7.2, 28.5, 4.5, 7.3);
        shot(4, "c2-side", 30.6, 5, 7.6, 28.5, 4.7, 7.2);
        shot(4, "c2b-back", 24.6, 6, 9.6, 28.5, 4.6, 7.4);
        clearModels();
        model(EndbornEntity.Kind.STRIDER, 32.5, 11.5, 90, e -> e.act(EndbornEntity.Act.RAKE));
        look(0, 29.5, 5, 7.2, 32, 4.4, 11.5);
        snap(6, "c3-rake-back");
        act(0, EndbornEntity.Act.RAKE);
        snap(10, "c4-rake-through");
        act(0, EndbornEntity.Act.LURK);
        snap(14, "c5-lurk");
        server(0, p -> {
            EndbornEntity e = MODELS.getFirst();
            e.setNoAi(false);
            p.setGameMode(GameType.SURVIVAL);
            Vec3 at = run.world(26.5, 3, 11.5);
            p.teleportTo(run.level, at.x, at.y, at.z, -90, 0);
            e.act(EndbornEntity.Act.NONE);
            e.fold(run.world(27.5, 3, 13.5), EndbornEntity.FOLD_AT);
            e.setNoAi(true);
        });
        look(0, 28.5, 6.4, 5.5, 29.5, 4, 12.5);
        snap(9, "c6-seam");
        server(0, p -> { EndbornEntity e = MODELS.getFirst(); e.go(e.foldSpot()); });
        snap(3, "c7-through");
        clearModels();
        model(EndbornEntity.Kind.HAULER, 31.5, 9.5, 90, e -> e.act(EndbornEntity.Act.LIFT));
        look(0, 26.4, 6.4, 3.4, 29.2, 4.4, 10);
        snap(14, "c8-lift");
        act(0, EndbornEntity.Act.HOLD);
        snap(10, "c9-hold");
        server(0, p -> { EndbornEntity e = MODELS.getFirst(); p.setGameMode(GameType.SURVIVAL); Vec3 at = run.world(24.5, 3, 10.5); p.teleportTo(run.level, at.x, at.y, at.z, -90, 0); e.aim(p); });
        snap(8, "c10-throw");
        snap(11, "c11-cargo");
        snap(4, "c12-cargo-lands");
        server(30, p -> { EndbornEntity e = MODELS.getFirst(); e.act(EndbornEntity.Act.SLAM); e.warnSlam(); });
        look(0, 28.6, 6.2, 5.4, 31.6, 3.8, 9.6);
        snap(11, "c13-slam-warned");
        snap(4, "c14-slam");
        clearModels();
    }

    private static void hold() {
        to(HOLD);
        mode(GameType.SURVIVAL);
        walk(30.5, 3, 11.5);
        look(0, 21.2, 7, 4, 40, 7.5, 13);
        server(50, p -> ((Freighter.Hold) run.fight()).turn.warn(TURNED));
        snap(24, "d1-lights-run-up");
        snap(24, "d2-falling-up");
        snap(30, "d3-on-the-ceiling");
        then(0, () -> { TempestCamera.fix(null, null); Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON); });
        snap(6, "d4-first-person");
        then(0, () -> Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK));
        snap(4, "d4b-over-the-shoulder");
        then(0, () -> Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK));
        look(0, 43.4, 6, 19.4, 26, 6, 6);
        snap(66, "d5-lights-run-down");
        look(0, 26, 9, 9, 31, 11, 12);
        snap(5, "d6-on-its-feet-up-there");
        snap(30, "d7-falling-back");
        server(0, p -> run.startAgain());
        mode(GameType.CREATIVE);
    }

    private static void engine() {
        to(ENGINE);
        mode(GameType.SURVIVAL);
        walk(85.5, 3, 11.5);
        // Its first jets are marked three seconds in, and come 26 ticks after.
        look(0, 75.6, 8.4, 4, 90, 3.5, 13);
        snap(74, "e1-steam-marked");
        snap(12, "e2-steam");
        server(0, p -> run.startAgain());
        mode(GameType.CREATIVE);
    }

    /** Starts a move, with the player back where it is photographed: her blows throw them into the doorway, and that is leaving the fight. */
    private static void show(int wait, String move) {
        server(wait, p -> {
            Vec3 at = run.world(105.5, 3, 11.5);
            p.teleportTo(run.level, at.x, at.y, at.z, -90, 0);
            p.setDeltaMovement(Vec3.ZERO);
            keeper().show(move, p);
        });
    }

    private static void nav() {
        to(AFTER);
        mode(GameType.SURVIVAL);
        walk(104.5, 3, 11.5);
        server(6, p -> { NavigatorEntity n = keeper(); n.staged = true; n.teleportTo(run.world(112.5, 3, 11.5).x, n.getY(), run.world(112.5, 3, 11.5).z); });
        shot(20, "f1-the-keeper", 107.6, 4.8, 9.4, 112.5, 5, 11.6);
        shot(3, "f2-her-coils", 100.2, 8.5, 3, 114, 4, 13);
        shot(3, "f3-side", 112.5, 5, 7.2, 112.5, 4.6, 12);
        shot(3, "f3b-back", 117, 6, 13.6, 112, 4.6, 11.4);
        // Bearing.
        look(0, 105.5, 8.6, 4.2, 109.5, 3.2, 11.5);
        show(0, "bearing");
        snap(12, "f4-bearing-aims");
        snap(8, "f5-bearing-set");
        snap(1, "f6-bearing-strikes");
        // Deadfall.
        look(0, 111.5, 8.8, 4, 105, 3.6, 11.5);
        show(30, "deadfall");
        snap(14, "f7-deadfall-marked");
        snap(12, "f8-deadfall-falling");
        snap(3, "f9-deadfall-lands");
        // Drift.
        look(0, 109.6, 6.2, 6.2, 104.6, 4.2, 11.8);
        show(40, "drift");
        snap(10, "f10-drift-seam");
        snap(8, "f11-drift-through");
        snap(6, "f11b-drift-rake");
        server(30, p -> { NavigatorEntity n = keeper(); Vec3 at = run.world(112.5, 3, 11.5); n.teleportTo(at.x, at.y, at.z); });
        // True North.
        look(0, 101, 13.4, 4, 112.5, 3, 12);
        show(10, "north");
        snap(12, "f12-north-spins");
        snap(20, "f13-north-settled");
        snap(40, "f14-north-fills");
        snap(8, "f15-north-strikes");
        look(0, 107.6, 4.8, 9.4, 112.5, 4.6, 11.6);
        put(0, 104.5, 3, 11.5, -90);
        snap(24, "f16-spent");
        // A coil, then the second half.
        look(40, 104.4, 6, 9.6, 103.5, 4, 5.5);
        server(0, p -> { CoilEntity c = keeper().coils().getFirst(); c.hurt(c.damageSources().playerAttack(p), 8); });
        snap(2, "f17-coil-struck");
        server(0, p -> { CoilEntity c = keeper().coils().getFirst(); for (int i = 0; i < 40 && c.lit(); i++) c.hurt(c.damageSources().playerAttack(p), 8); });
        snap(4, "f18-coil-bursts");
        look(0, 107.6, 4.8, 9.4, 112.5, 4.6, 11.6);
        snap(14, "f19-she-reels");
        server(60, p -> keeper().setHealth(keeper().getMaxHealth() * .48F));
        look(0, 102, 9, 4, 112.5, 4, 12);
        snap(6, "f20-second-half");
        show(40, "bearing");
        snap(18, "f21-three-bearings");
        // Her bar, with the HUD on.
        then(20, () -> { Minecraft.getInstance().options.hideGui = false; TempestCamera.fix(null, null); Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON); });
        snap(10, "f22-bar");
        then(0, () -> { Minecraft.getInstance().options.hideGui = true; Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK); });
        // Her end.
        look(0, 106.6, 5.4, 8.4, 112.5, 5, 11.6);
        server(4, p -> { Vec3 at = run.world(112.5, 3, 11.5); keeper().teleportTo(at.x, at.y, at.z); keeper().hurt(p.damageSources().genericKill(), 1); });
        snap(24, "f23-her-end");
        snap(30, "f24-her-end-later");
        snap(14, "f25-her-end-last");
        look(0, 109.5, 5.2, 8.6, 112.5, 3.4, 11.5);
        snap(20, "f26-the-compass");
        server(0, p -> PreviewQuiet.check(TAG, run.open() == LOCKER && !run.level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, run.box(AFTER), i -> i.getItem().is(ModItems.SHIPS_COMPASS.get())).isEmpty(), "she leaves the compass and the locker opens"));
        mode(GameType.CREATIVE);
    }

    private static void compass() {
        mode(GameType.CREATIVE);
        put(0, -20.5, 6, 11.5, -90);
        server(0, p -> {
            p.setData(com.jayptucker.heroesevolved.data.ModDataAttachments.PLAYER_ABILITIES, com.jayptucker.heroesevolved.ability.data.PlayerAbilityData.empty()
                    .replaceWithUnlockedPower(com.jayptucker.heroesevolved.newpower.NewPowers.AURORA));
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.SHIPS_COMPASS.get()));
            p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.COMPASS));
        });
        then(0, () -> { TempestCamera.fix(null, null); Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON); Minecraft.getInstance().options.hideGui = false; });
        server(0, p -> p.setGameMode(GameType.SURVIVAL));
        snap(40, "g1-in-the-hand");
        then(0, () -> Minecraft.getInstance().setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(Minecraft.getInstance().player)));
        snap(10, "g2-inventory");
        then(0, () -> { Minecraft.getInstance().setScreen(null); Minecraft.getInstance().options.hideGui = true; });
    }

    // ------------------------------------------------------------------ the clock

    @SubscribeEvent public static void tick(ClientTickEvent.Post e) {
        if (!on()) return;
        var mc = Minecraft.getInstance();
        ticks++;
        if (!started && ticks > 40 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            mc.options.renderDistance().set(14);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Freighter-" + System.currentTimeMillis(),
                    new LevelSettings("Freighter preview", GameType.CREATIVE, false, Difficulty.NORMAL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(77L, TOWN, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        if (age >= 100) mc.getToasts().clear();
        ++age;
        var server = mc.getSingleplayerServer();
        var id = mc.player.getUUID();
        if (age == 104) { server.execute(() -> PrologueService.skip(server.getPlayerList().getPlayer(id))); return; }
        if (age == 110) {
            server.execute(() -> PreviewQuiet.guard("build", () -> {
                ServerPlayer p = server.getPlayerList().getPlayer(id);
                CryoChamberService.release(p);
                p.setGameMode(GameType.CREATIVE);
                p.removeAllEffects();
                p.getAbilities().flying = true; p.onUpdateAbilities();
                ServerLevel level = server.getLevel(NewWorld.WORLD);
                server.overworld().setDayTime(5_000);
                level.setWeatherParameters(24000, 0, false, false);
                p.teleportTo(level, .5, 160, .5, -90, 0);
                p.getAbilities().flying = true; p.onUpdateAbilities();
                if (TOWN) com.jayptucker.heroesevolved.town.FirstTown.await(level);
                long from = System.nanoTime();
                Dungeons.placeNow(level, Dungeons.ALL.getFirst(), p.position());
                PreviewQuiet.report(TAG + " a place chosen in " + (System.nanoTime() - from) / 1_000_000 + " ms");
                PreviewQuiet.report(TAG + " " + DungeonAdmin.go(p, Dungeons.ALL.getFirst()) + " (" + (System.nanoTime() - from) / 1_000_000 + " ms)");
                run = Dungeons.run(Freighter.NAME);
                long again = System.nanoTime();
                Dungeons.reset(run);
                PreviewQuiet.report(TAG + " built again, its land already made, in " + (System.nanoTime() - again) / 1_000_000 + " ms");
                PreviewQuiet.check(TAG, run != null, "she stands somewhere in the new world: " + DungeonAdmin.status(server));
            }));
            return;
        }
        if (age == 200) { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN); mc.options.setCameraType(CameraType.THIRD_PERSON_BACK); }
        if (age < 240) return;
        if (run == null) { if (age > 2400) { PreviewQuiet.report(TAG + " FAIL she was never built"); PreviewQuiet.quit(); } return; }
        if (!planned) { planned = true; plan(); }
        if (mc.level.dimension() != NewWorld.WORLD) return;
        wait++;
        while (!STEPS.isEmpty() && wait >= STEPS.peek().after()) {
            Step step = STEPS.poll();
            wait = 0;
            PreviewQuiet.guard("step", step.run());
            if (!STEPS.isEmpty() && STEPS.peek().after() > 0) break;
        }
    }

    @SubscribeEvent public static void render(RenderFrameEvent.Post e) {
        if (pending == null) return;
        var mc = Minecraft.getInstance();
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Path out = mc.gameDirectory.toPath().resolve("screenshots").resolve(pending);
            Files.createDirectories(out.getParent());
            image.writeToFile(out);
            photos++;
            System.out.println(TAG + " capture " + pending);
        } catch (Exception ex) { PreviewQuiet.report(TAG + " FAIL capture " + pending + ": " + ex); }
        pending = null;
    }
}

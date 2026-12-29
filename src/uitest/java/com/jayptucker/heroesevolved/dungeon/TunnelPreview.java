package com.jayptucker.heroesevolved.dungeon;

import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.reborn.RedLampStage;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.signal.Aspect;
import com.jayptucker.heroesevolved.signal.PassingPayload;
import com.jayptucker.heroesevolved.signal.SignalAct;
import com.jayptucker.heroesevolved.signal.SignalFight;
import com.jayptucker.heroesevolved.signal.SignalGeometry;
import com.jayptucker.heroesevolved.signal.SignalmanEntity;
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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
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
import java.util.function.BiConsumer;
import java.util.function.Consumer;

import static com.jayptucker.heroesevolved.dungeon.TunnelGeometry.*;

/**
 * The tunnel the 9:14 never came out of, photographed where it really stands in the new world: the cutting and its mouth, the line, the
 * train as it hangs, and the hall. Run with {@code py -3 tools/preview.py tunnel}; shots land in {@code build/tunnel-preview/screenshots/}.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class TunnelPreview {
    private static final String TAG = "TUNNEL_PREVIEW";
    private static final Dungeon PLAN = Dungeons.byName(Tunnel.NAME);
    /** Hugh is asked in the town, so there has to be one: the first scene of his makes the whole of it. */
    private static final boolean TOWN = System.getProperty("heroes.preview.scenes", "").contains("hugh");
    private record Step(int after, boolean sees, Runnable run, java.util.function.BooleanSupplier ready) {
        Step(int after, boolean sees, Runnable run) { this(after, sees, run, () -> true); }
    }
    private static final ArrayDeque<Step> STEPS = new ArrayDeque<>();
    private static boolean started, planned;
    private static int ticks, age, wait, late, photos;
    private static String pending;
    private static volatile Run run;

    /** {@code made} with every gate up as far as the hall: for a film of what is in it. */
    public static void hall(Run made) { while (made.open() < IN_THE_HALL) made.won(); }
    private static boolean on() { return Boolean.getBoolean("heroes.preview.tunnel"); }

    // ------------------------------------------------------------------ the driver

    private static void then(int wait, Runnable step) { STEPS.add(new Step(wait, false, step)); }
    private static void server(int wait, Consumer<ServerPlayer> action) {
        then(wait, () -> {
            var mc = Minecraft.getInstance();
            var id = mc.player.getUUID();
            var server = mc.getSingleplayerServer();
            server.execute(() -> PreviewQuiet.guard("server step", () -> action.accept(server.getPlayerList().getPlayer(id))));
        });
    }
    /** Looks from one spot of its own numbers to another, and photographs it {@code settle} ticks later. */
    private static void shot(int settle, String name, double x, double y, double z, double lx, double ly, double lz) {
        then(0, () -> TempestCamera.fix(run.world(x, y, z), run.world(lx, ly, lz)));
        snap(settle, name);
    }
    private static void snap(int wait, String name) { STEPS.add(new Step(wait, true, () -> pending = name + ".png")); then(1, () -> {}); }
    private static void put(int wait, double x, double y, double z, float yaw) {
        server(wait, p -> { Vec3 at = run.world(x, y, z); p.teleportTo(run.level, at.x, at.y, at.z, yaw, 0); p.setDeltaMovement(Vec3.ZERO); Dungeons.rightly(p, at); });
    }
    private static void mode(GameType type) {
        server(0, p -> {
            p.setGameMode(type);
            p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 200_000, 4, false, false, false));
            p.setHealth(p.getMaxHealth());
            if (type == GameType.CREATIVE) { p.getAbilities().flying = true; p.onUpdateAbilities(); }
        });
    }
    private static void time(int of) { server(0, p -> p.getServer().overworld().setDayTime(of)); then(20, () -> {}); }

    // ------------------------------------------------------------------ the scenes

    private static void scene(String name, Runnable scene) { if (name.matches(System.getProperty("heroes.preview.scenes", ".*"))) scene.run(); }

    private static void plan() {
        scene("outside", TunnelPreview::outside);
        scene("line", TunnelPreview::line);
        scene("train", TunnelPreview::train);
        scene("hall", TunnelPreview::hall);
        scene("light", TunnelPreview::light);
        scene("him", TunnelPreview::him);
        scene("fight", TunnelPreview::fight);
        scene("parts", TunnelPreview::parts);
        scene("bar", TunnelPreview::bar);
        scene("rescue", TunnelPreview::rescue);
        scene("film", TunnelPreview::film);
        scene("after", TunnelPreview::after);
        if (TOWN) scene("hugh", TunnelPreview::hugh);
        then(10, () -> {
            PreviewQuiet.report(TAG + " photographed " + photos);
            PreviewQuiet.quit();
        });
    }
    /** Every gate is up. */
    private static void open() { server(0, p -> { while (!run.cleared()) run.won(); }); then(30, () -> {}); }

    private static void outside() {
        mode(GameType.SPECTATOR);
        put(0, 20, FEET + 3, MZ, -90);
        shot(320, "a1-from-the-field", -26, GROUND + 14, CZ - 22, 26, GROUND - 4, MZ);
        shot(10, "a2-down-the-cutting", 3.5, GROUND + 1.6, CZ - 5.5, 30, FEET + 3, MZ);
        shot(10, "a3-the-mouth", 17, FEET + 2.2, MZ + 1, 34, FEET + 5.4, MZ);
        shot(10, "a4-the-hut", 22.5, FEET + 3.4, CZ - 3, 19.5, FEET + 1.4, CZ + 9);
        put(0, 92, GROUND + 14, CZ + 26, -90);
        shot(100, "a5-the-shaft", 90, GROUND + 9, CZ + 28, 105, GROUND + 2, CZ + 13);
        shot(10, "a6-from-over-it", 40, GROUND + 34, CZ + 44, 70, GROUND, CZ);
    }
    private static void line() {
        mode(GameType.SPECTATOR);
        put(0, 44, FEET + 1, MZ, -90);
        shot(100, "b1-in-from-the-mouth", 34.5, FEET + 1.7, MZ, 70, FEET + 2, MZ);
        shot(6, "b2-a-hole-in-the-wall", 54, FEET + 1.6, CZ + 3.4, 60.6, FEET + 1.4, CZ - 5);
        put(0, 76, FEET + 1, MZ, -90);
        shot(40, "b3-the-long-gap", 63, FEET + 1.7, CZ - 2.5, 92, FEET + 2, CZ + 1);
        shot(6, "b4-the-end-of-it", 80, FEET + 1.8, CZ + 3.6, 96, FEET + 2.2, CZ - 2);
        open();
        shot(6, "b5-the-way", 94.5, FEET + 1.7, CZ - 11.5, 120, FEET + 1.6, CZ - 11.5);
    }
    private static void train() {
        open();
        mode(GameType.SPECTATOR);
        put(0, 160, FEET + 2, CZ - 5, -90);
        shot(100, "c1-out-of-the-way", 152.5, FEET + 1.7, CZ - 6.5, 166, FEET + 3.5, CZ + 1);
        shot(6, "c2-his-chair", 168, FEET + 2, CZ - 3.6, 160, FEET + 1.4, CZ - 7);
        shot(6, "c3-the-window", 160.6, FEET + 2.4, CZ - 5.4, 161.6, FEET + 4, CZ);
        shot(6, "c4-from-the-back", 181, FEET + 5, CZ + 4, 160, FEET + 3, CZ);
        shot(6, "c5-the-far-side", 178, FEET + 1.7, CZ + 6.4, 158, FEET + 3.4, CZ + 1);
        shot(6, "c0-from-his-chair", 161.6, FEET + 1.7, CZ - 4.6, 161.9, FEET + 4.5, CZ - 1);
        window("c7-nell", NELL, 1.6);
        window("c8-the-third-carriage", 0, 2.4);
        window("c9-the-first-carriage", 2, 2.6);
        shot(6, "ca-the-slate", 160.8, FEET + 1.9, CZ - 5.2, 160.4, FEET + 1.8, CZ - 8);
        shot(6, "c6-the-heading", 157, FEET + 1.7, CZ + 7, 143, FEET + 1.4, CZ + 6.2);
    }
    /** From outside the window of the {@code i}th of the seven, that far off. */
    private static void window(String name, int i, double off) {
        Aboard a = ABOARD.get(i);
        Vec3 at = CARS.get(a.car()).point(a.x() + .3, a.y() + 1.15, a.z(), 0), from = CARS.get(a.car()).point(a.x() + 1.1, a.y() + 1.35, a.z() + off, 0);
        shot(6, name, from.x, from.y, from.z, at.x, at.y, at.z);
    }
    private static void hall() {
        open();
        mode(GameType.SPECTATOR);
        put(0, 120, FEET + 1, MZ, -90);
        shot(100, "d1-the-engine", 126, FEET + 1.7, CZ + 2.5, 142, FEET + 2.4, CZ);
        shot(6, "d2-the-hall", 139, FEET + 2.4, CZ + 6, 104, FEET + 2, CZ - 1);
        shot(6, "d3-from-the-far-end", 102, FEET + 1.7, CZ, 140, FEET + 3, CZ);
        shot(6, "d4-the-stair", 105.5, FEET + 1.7, CZ + 7, 105.5, FEET + 3, CZ + 14);
    }

    // ------------------------------------------------------------------ him

    private static SignalmanEntity him;
    /** A Signalman of the film's kind, in the middle of the hall: this far into {@code act}, his arm saying {@code says} for {@code since} ticks. */
    private static void pose(String name, SignalAct act, double age, int part, Aspect says, double since, double x, double y, double z) {
        then(0, () -> {
            var where = Minecraft.getInstance().level;
            Vec3 at = run.world(SignalGeometry.SEAM, FEET, MZ);
            if (him == null || him.isRemoved()) {
                him = new SignalmanEntity(ModEntities.SIGNALMAN.get(), where);
                him.setId(-9140);
                him.setPos(at);
                where.addEntity(him);
            }
            him.played = new SignalmanEntity.Played(act, age, part, says, since);
            him.moveTo(at.x, at.y, at.z, 0, 0);
            him.setOldPosAndRot();
            him.face(0);
            him.yRotO = him.yBodyRotO = him.yHeadRotO = 0;
        });
        shot(3, name, SignalGeometry.SEAM + x, FEET + y, MZ + z, SignalGeometry.SEAM, FEET + 1.9, MZ);
    }
    private static void him() {
        open();
        mode(GameType.SPECTATOR);
        put(0, 120, FEET + 5, MZ + 5, -90);
        then(80, () -> {});
        pose("f0-red", SignalAct.WALK, 40, 1, Aspect.RED, 40, 2.6, 1.9, 5.2);
        pose("f1-clear", SignalAct.WALK, 20, 1, Aspect.CLEAR, 20, 2.6, 1.9, 5.2);
        pose("f2-hangs", SignalAct.WALK, 20, 1, Aspect.NONE, 60, -3.2, 1.9, 5);
        pose("f3-his-back", SignalAct.WALK, 20, 1, Aspect.RED, 60, -2.4, 2.6, -5);
        pose("f4-tap-up", SignalAct.TAP, 9, 1, Aspect.RED, 60, 3.6, 1.6, 4.6);
        pose("f5-tap-lands", SignalAct.TAP, SignalGeometry.TAP_LANDS, 1, Aspect.RED, 60, 3.6, 1.6, 4.6);
        pose("f6-neck", SignalAct.NECK, SignalGeometry.ROUND_TELL - 2, 1, Aspect.NONE, 60, 2.6, 1.9, 5.2);
        pose("f7-knee", SignalAct.KNEE, SignalGeometry.ROUND_TELL - 2, 1, Aspect.NONE, 60, 2.6, 1.9, 5.2);
        pose("f8-over", SignalAct.OVER, 14, 1, Aspect.NONE, 60, 2.6, 1.9, 5.2);
        pose("f9-down", SignalAct.DOWN, 40, 1, Aspect.NONE, 60, 3.6, 2.4, 5.2);
        pose("fa-clips", SignalAct.CLIPS, SignalGeometry.CLIP, 2, Aspect.NONE, 60, 3, 1.9, 4.8);
        pose("fb-takes", SignalAct.TAKES, SignalGeometry.TAKES_IT, 2, Aspect.NONE, 60, 2.6, 1.9, 5.2);
        pose("fc-two-arms", SignalAct.WALK, 40, 2, Aspect.WEST, 40, 1.2, 1.9, 6.4);
        pose("fd-cracks", SignalAct.CRACKS, 40, 3, Aspect.NONE, 60, 2.6, 1.9, 5.2);
        pose("fe-props", SignalAct.PROPS, 40, 3, Aspect.RED, 60, 2.6, 1.9, 5.2);
        pose("ff-kneels", SignalAct.KNEELS, 40, 3, Aspect.RED, 60, 2.6, 1.6, 4.8);
        then(2, () -> { him.discard(); him = null; });
    }

    // ------------------------------------------------------------------ the fight, as the server has it

    private static void with(int wait, BiConsumer<SignalFight, ServerPlayer> does) { server(wait, p -> { SignalFight f = SignalFight.of(run); if (f == null) PreviewQuiet.report(TAG + " FAIL he isn't there: " + run.fight()); else { p.setHealth(p.getMaxHealth()); does.accept(f, p); } }); }
    /** In the hall with him, who does nothing by himself. */
    private static void meets() {
        mode(GameType.SURVIVAL);
        server(0, p -> {
            // (With the town there is a story, and nobody comes in without Redshift.)
            if (TOWN) RedLampStage.redshift(p);
            if (SignalFight.of(run) == null) { hall(run); }
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_SWORD));
        });
        put(30, 112, FEET, MZ, -90);
        with(40, (f, p) -> { f.stage(true); f.wakes(); f.stands(126, MZ, 90); });
        then(60, () -> {});
    }
    /** Along those places on the floor, half a block at a time. */
    private static void walks(double... xz) {
        for (int i = 2; i < xz.length; i += 2) {
            double x0 = xz[i - 2], z0 = xz[i - 1], x1 = xz[i], z1 = xz[i + 1], d = Math.hypot(x1 - x0, z1 - z0);
            int n = (int) Math.ceil(d / .6);
            for (int k = 1; k <= n; k++) put(1, x0 + (x1 - x0) * k / n, FEET, z0 + (z1 - z0) * k / n, (float) Math.toDegrees(Math.atan2(-(x1 - x0), z1 - z0)));
        }
    }
    private static void hits(int n) { with(0, (f, p) -> { for (int i = 0; i < n; i++) { f.him().invulnerableTime = 0; f.him().hurt(p.damageSources().playerAttack(p), 6 + 3 * (i % 4)); } }); }

    private static void fight() {
        meets();
        with(0, (f, p) -> f.says(Aspect.RED));
        shot(4, "g0-goes-red", 113, FEET + 2.4, MZ + 3.6, 126, FEET + 2, MZ);
        shot(24, "g1-red", 113, FEET + 2.4, MZ + 3.6, 126, FEET + 2, MZ);
        walks(112, MZ, 116, MZ - 4.5, 121, MZ - 2, 121.5, MZ + 4, 116.5, MZ + 4.8);
        shot(4, "g2-your-steps", 110.5, FEET + 4.2, MZ + 1.5, 119.5, FEET + 1, MZ);
        shot(2, "g3-your-steps-near", 113.6, FEET + 1.8, MZ + 6.6, 120, FEET + 1, MZ - 1);
        hits(12);
        shot(4, "g4-what-hangs", 122.2, FEET + 2.4, MZ + 2.4, 126, FEET + 2, MZ);
        with(0, (f, p) -> f.says(Aspect.CLEAR));
        shot(5, "g5-they-come-home", 110.5, FEET + 4.2, MZ + 1.5, 119.5, FEET + 1, MZ);
        shot(1, "g6-and-land", 113.6, FEET + 1.8, MZ + 6.6, 119, FEET + 1, MZ);
        shot(1, "g7-on-him", 121.4, FEET + 2.4, MZ + 2.4, 126, FEET + 2, MZ);
        with(60, (f, p) -> { f.stands(122, MZ, 90); f.says(Aspect.RED); });
        put(0, 110, FEET, MZ, -90);
        double[][] at = {{115, MZ + 2}, {117.5, MZ - 2}, {113.5, MZ - 1.5}};
        for (double[] a : at) { put(12, a[0], FEET, a[1], -90); with(1, (f, p) -> f.cast(SignalAct.TAP, p)); then(16, () -> {}); }
        put(2, 110, FEET, MZ + 3, -90);
        shot(8, "h0-three-taps", 111.4, FEET + 2.6, MZ + 4.6, 117, FEET + 1.2, MZ - .6);
        shot(2, "h1-one-of-them", 112.4, FEET + 1.7, MZ + 3.6, 115, FEET + 1.3, MZ + 2);
        with(0, (f, p) -> f.says(Aspect.CLEAR));
        shot(5, "h2-let-go", 111.4, FEET + 2.6, MZ + 4.6, 117, FEET + 1.2, MZ - .6);
        shot(3, "h3-down", 111.4, FEET + 2.6, MZ + 4.6, 117, FEET + 1.2, MZ - .6);
        with(40, (f, p) -> { f.says(Aspect.NONE); f.stands(118, MZ, 90); });
        put(0, 115, FEET, MZ + 1, -90);
        with(10, (f, p) -> f.cast(SignalAct.NECK, p));
        shot(20, "i0-neck", 111.6, FEET + 2.2, MZ + 4.4, 118, FEET + 1.4, MZ);
        shot(12, "i1-round", 111.6, FEET + 2.2, MZ + 4.4, 118, FEET + 1.4, MZ);
        put(60, 115, FEET, MZ + 1, -90);
        with(10, (f, p) -> { f.stands(118, MZ, 90); PreviewQuiet.check(TAG, f.cast(SignalAct.KNEE, p), "he sweeps at the knee"); });
        shot(20, "i2-knee", 111.6, FEET + 2.2, MZ + 4.4, 118, FEET + 1.4, MZ);
        shot(12, "i3-round", 111.6, FEET + 2.2, MZ + 4.4, 118, FEET + 1.4, MZ);
        put(60, 107, FEET, MZ, -90);
        with(0, (f, p) -> { f.stands(118, MZ + 2, 90); f.cast(SignalAct.CLIPS, p); });
        shot(26, "j0-caps", 113.4, FEET + 1.7, MZ + .4, 118, FEET + .4, MZ + 2.4);
        put(0, 116.2, FEET, MZ + 1.2, -90);
        shot(14, "j1-lit", 113.4, FEET + 1.7, MZ + .4, 118, FEET + .4, MZ + 2.4);
        shot(8, "j2-gone-off", 113.4, FEET + 1.7, MZ + .4, 118, FEET + .4, MZ + 2.4);
        put(20, 108, FEET, MZ, -90);
        with(0, (f, p) -> { f.stands(118, MZ, 90); f.cast(SignalAct.DOWN, p); });
        shot(30, "j3-down", 113, FEET + 2.6, MZ + 3.6, 118, FEET + 1.2, MZ);
        with(60, (f, p) -> { f.stands(126, LINE_NORTH, 90); f.trainDue(1); f.says(Aspect.RED); });
        shot(70, "k0-the-train-waits", 118, FEET + 2, MZ - 4.5, 138, FEET + 1.8, MZ + 2);
        with(0, (f, p) -> f.says(Aspect.CLEAR));
        shot(9, "k1-the-train", 117, FEET + 2, MZ - 5.6, 130, FEET + 1.8, MZ + 2);
    }
    private static final double LINE_NORTH = lineZ(0);
    private static void parts() {
        meets();
        with(0, (f, p) -> f.onward());
        shot(35, "l0-takes-the-other", 119.4, FEET + 2.6, MZ + 3.4, 126, FEET + 2.8, MZ);
        shot(24, "l1-sets-it", 119.4, FEET + 2.6, MZ + 3.4, 126, FEET + 2.4, MZ);
        with(60, (f, p) -> { f.stands(SignalGeometry.SEAM, MZ - 3.4, 0); f.says(Aspect.WEST); });
        put(0, 117, FEET, MZ + 1, -90);
        with(14, (f, p) -> f.drops(p));
        put(2, 115, FEET, MZ + 3, -90);
        with(2, (f, p) -> f.drops(p));
        put(2, 126, FEET, MZ + 3, 90);
        with(2, (f, p) -> f.drops(p));
        shot(10, "l2-half-and-half", 120.8, FEET + 5.6, MZ + 7, 120.8, FEET + 1.4, MZ - 2.4);
        shot(1, "l3-from-the-west", 109, FEET + 2.4, MZ + 3, 121, FEET + 1.8, MZ - 1);
        with(20, (f, p) -> f.says(Aspect.EAST));
        shot(20, "l4-the-other-way", 109, FEET + 2.4, MZ + 3, 121, FEET + 1.8, MZ - 1);
        with(20, (f, p) -> f.says(Aspect.CLEAR));
        with(20, (f, p) -> f.onward());
        shot(16, "m0-cracks", 118, FEET + 2, MZ + 1, 120.8, FEET + 2.2, MZ - 3);
        with(80, (f, p) -> { f.stands(128, MZ, 90); f.says(Aspect.RED); });
        shot(30, "m1-props-it", 122.6, FEET + 2, MZ + 3, 128, FEET + 2.1, MZ);
        shot(6, "m2-the-engine-over-him", 116, FEET + 2.4, MZ + 3, 136, FEET + 2.6, MZ);
        with(0, (f, p) -> f.dipsNow());
        shot(7, "m3-dips", 116, FEET + 2.4, MZ + 3, 136, FEET + 2.6, MZ);
    }
    /** His health bar, from a fighter's own eyes: what his arm says, what hangs, two arms, the cracked lamp, and how long he can hold it. */
    private static void bar() {
        meets();
        mode(GameType.SURVIVAL);
        put(0, 116, FEET, MZ + 1.5, -84);
        then(4, () -> { TempestCamera.fix(null, null); Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON); Minecraft.getInstance().options.hideGui = false; });
        snap(30, "k0-bar");
        with(0, (f, p) -> f.says(Aspect.RED));
        then(14, () -> {});
        hits(12);
        snap(6, "k1-bar-red");
        with(0, (f, p) -> f.says(Aspect.CLEAR));
        snap(12, "k2-bar-clear");
        with(60, (f, p) -> f.onward());
        with(100, (f, p) -> f.says(Aspect.WEST));
        snap(30, "k3-bar-two-arms");
        with(20, (f, p) -> f.onward());
        with(100, (f, p) -> f.says(Aspect.RED));
        snap(30, "k4-bar-cracked");
        with(10, (f, p) -> f.onward());
        snap(120, "k5-bar-holds");
        then(0, () -> Minecraft.getInstance().options.hideGui = true);
        then(0, () -> Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK));
    }
    private static void rescue() {
        meets();
        for (int i = 0; i < 3; i++) { with(0, (f, p) -> f.onward()); then(110, () -> {}); }
        put(0, 124, FEET, MZ + 1.4, -90);
        shot(20, "n0-kneels", 119, FEET + 2, MZ + 3.6, 128, FEET + 1.6, MZ - .6);
        shot(4, "n1-under-the-arm", 124.5, FEET + 2.2, MZ - 4.2, 128, FEET + 1.3, MZ + .4);
        with(0, (f, p) -> { if (f.rescue() != null) f.rescue().saves(3); });
        shot(20, "n2-four-of-them-out", 112, FEET + 2, MZ + .5, 102.5, FEET + 1.2, MZ + 6);
        put(0, CARS.get(2).x(), FEET, MZ + 2.8, 90);
        put(20, 146, FEET, MZ + 6, 90);
        put(10, 147, FEET, MZ + 6, 90);
        shot(10, "n3-over-the-shoulder", 143.2, FEET + 1.9, MZ + 6.6, 147, FEET + 1.2, MZ + 6);
        shot(4, "n4-from-behind", 150.4, FEET + 1.9, MZ + 5.6, 147, FEET + 1.2, MZ + 6);
        with(0, (f, p) -> f.says(Aspect.CLEAR));
        shot(10, "n5-with-no-red", 143.2, FEET + 1.9, MZ + 6.6, 147, FEET + 1.2, MZ + 6);
        put(4, 153, FEET, MZ + 6, 90);
        shot(10, "n6-the-way-past", 157, FEET + 1.7, MZ + 6, 143, FEET + 1.4, MZ + 6);
    }

    /** "Nine-fifteen", as it plays: a picture at each of its ticks that matters. */
    private static final int[] BEATS = {30, 66, 72, 80, 92, 100, 114, 126, 144, 158, 172, 186, 200, 214, 230, 246, 256, 270, 282, 296, 304, 314, 326, 336, 348, 362, 390, 415, 430, 444, 460};
    private static void film() {
        mode(GameType.SURVIVAL);
        put(0, 27.5, FEET, MZ, -90);
        then(100, () -> TempestCamera.fix(null, null));
        server(0, p -> { com.jayptucker.heroesevolved.reborn.NineFifteen.begin(run, java.util.List.of(p)); filmed = true; });
        for (int t : BEATS) STEPS.add(new Step(0, false, () -> pending = "q%03d.png".formatted(t), () -> com.jayptucker.heroesevolved.client.reborn.NineFifteenFilm.t(0) >= t || wait > 160));
        STEPS.add(new Step(1, false, () -> {}, () -> !com.jayptucker.heroesevolved.client.reborn.NineFifteenFilm.playing() || wait > 200));
    }
    private static volatile boolean filmed;
    @SubscribeEvent public static void films(net.neoforged.neoforge.event.tick.ServerTickEvent.Post e) { if (on() && filmed && com.jayptucker.heroesevolved.reborn.NineFifteen.tick()) filmed = false; }
    /** What lies in the mouth of it from then on. */
    private static void after() {
        mode(GameType.SPECTATOR);
        put(20, 20, FEET + 3, MZ, -90);
        server(0, p -> Tunnel.train(run, new TrainPayload(TrainPayload.Hang.ARRIVED, 0, 0, ~0)));
        shot(100, "r0-the-mouth", 22, FEET + 2, MZ - 1, 34, FEET + 2.2, MZ - 2);
        shot(6, "r1-his-arm", 29.6, FEET + 2, MZ - 3, 34.2, FEET + 1.3, MZ - 4.4);
        shot(6, "r2-from-inside", 40, FEET + 2, MZ + 1, 33.5, FEET + 1.6, MZ - 2);
    }

    /** Hugh: by the bell, outside the tunnel, with the lamp to give away; and all of them at home. */
    private static void hugh() {
        mode(GameType.CREATIVE);
        server(0, p -> { RedLampStage.counted(p.getServer()); bell(p); });
        waits(() -> RedLampStage.hugh() != null, 900);
        sees(60, "s0-by-the-bell", 2.8, -1.4, 1.7, 1.3);
        server(0, p -> { Vec3 at = RedLampStage.before(RedLampStage.hugh(), 2.2, 0, 0); p.teleportTo(run.level, at.x, at.y, at.z, RedLampStage.hugh().getYRot() + 180, 6); RedLampStage.asks(p, RedLampStage.hugh()); });
        then(0, () -> TempestCamera.fix(null, null));
        then(0, () -> Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON));
        snap(60, "s1-he-says");
        server(0, RedLampStage::quiet);
        then(4, () -> { Minecraft.getInstance().setScreen(null); Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK); });
        server(10, p -> { RedLampStage.told(p.getServer()); Vec3 at = run.world(DOORSTEP.x - 4, FEET, MZ + 3); p.teleportTo(run.level, at.x, at.y, at.z, -90, 0); });
        waits(() -> beside(run.world(DOORSTEP.x, FEET, MZ), 14), 900);
        sees(80, "s2-at-the-mouth", 2.6, 1.6, 1.8, 1.3);
        sees(4, "s3-from-behind", -5, 1.4, 2.2, 1.5);
        server(0, p -> { RedLampStage.redshift(p); RedLampStage.in(p.getServer()); });
        waits(() -> RedLampStage.handing() >= 20, 900);
        for (int at : new int[] {60, 130, 172, 186, 240, 300}) {
            then(0, () -> { Vec3 from = RedLampStage.before(RedLampStage.hugh(), 2.7, 1.9, 1.75), to = RedLampStage.before(RedLampStage.hugh(), .4, 0, .6); TempestCamera.fix(from, to); });
            STEPS.add(new Step(2, false, () -> pending = "s4-gives-%03d.png".formatted(at), () -> RedLampStage.handing() >= at || wait > 400));
        }
        waits(() -> RedLampStage.handing() < 0, 600);
        shot(30, "s5-all-of-them", DOORSTEP.x - 7, FEET + 2.3, MZ + .6, DOORSTEP.x + 1, FEET + 1, MZ);
        server(0, p -> { RedLampStage.home(p.getServer()); bell(p); });
        waits(() -> beside(Vec3.atCenterOf(RedLampStage.bell(run.level)), 14) && RedLampStage.nell() != null && RedLampStage.others() == NELL, 900);
        sees(40, "s6-home", 3, -1.6, 1.8, 1.1);
        then(0, () -> { Vec3 bell = Vec3.atCenterOf(RedLampStage.bell(run.level)); TempestCamera.fix(bell.add(-5, 4.2, 5), bell.add(1, -1, -1)); });
        snap(120, "s7-the-green");
    }
    private static void bell(ServerPlayer p) { Vec3 at = Vec3.atBottomCenterOf(RedLampStage.bell(run.level).above(4)); p.teleportTo(run.level, at.x, at.y, at.z, 0, 20); }
    private static boolean beside(Vec3 at, double r) { var hugh = RedLampStage.hugh(); return hugh != null && hugh.position().distanceTo(at) < r; }
    private static void waits(java.util.function.BooleanSupplier until, int most) { STEPS.add(new Step(0, false, () -> {}, () -> until.getAsBoolean() || wait > most)); }
    /** At Hugh from in front of him, wherever he has got to by then. */
    private static void sees(int settle, String name, double out, double aside, double up, double at) {
        then(settle, () -> TempestCamera.fix(RedLampStage.before(RedLampStage.hugh(), out, aside, up), RedLampStage.before(RedLampStage.hugh(), 0, 0, at)));
        snap(6, name);
    }

    /** The 9:14 as this client would be told of it, {@code age} ticks into what it does. */
    private static void passes(boolean hall, PassingPayload.Phase phase, int lines, int lit, int age, boolean red) {
        then(0, () -> { PassingPayload.show(new PassingPayload(hall, phase, lines, lit, SINGS, age, red), Minecraft.getInstance().level.getGameTime()); });
    }
    private static void light() {
        mode(GameType.SPECTATOR);
        put(0, 66, FEET + 1, MZ, -90);
        passes(false, PassingPayload.Phase.SINGS, 1, 1, 0, false);
        shot(100, "e0-a-lever", 60.2, FEET + 1.7, CZ - .6, 62.7, FEET + .9, CZ - 3.8);
        passes(false, PassingPayload.Phase.SINGS, 1, 1, 24, false);
        shot(10, "e1-the-rails-sing", 62, FEET + 1.7, CZ + 2.6, 92, FEET + 1.4, CZ - 1.5);
        passes(false, PassingPayload.Phase.RUNS, 1, 1, 4, false);
        snap(4, "e2-it-comes");
        passes(false, PassingPayload.Phase.RUNS, 1, 1, 9, false);
        shot(3, "e3-it-goes-by", 65, FEET + 1.7, CZ + 4.6, 56, FEET + 1.9, CZ - 2.5);
        passes(false, PassingPayload.Phase.RUNS, 1, 1, 8, true);
        shot(14, "e4-held-at-red", 57, FEET + 1.7, CZ + 3.2, 80, FEET + 1.8, CZ - 1.5);
        passes(false, PassingPayload.Phase.SINGS, 3, 3, 30, true);
        shot(14, "e5-the-line-at-red", 64, FEET + 1.7, CZ, 92, FEET + 1.8, CZ);
        passes(false, PassingPayload.Phase.QUIET, 0, 0, 0, false);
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
            mc.options.guiScale().set(2);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Tunnel-" + System.currentTimeMillis(),
                    new LevelSettings("Tunnel preview", GameType.CREATIVE, false, Difficulty.NORMAL, true, rules, WorldDataConfiguration.DEFAULT),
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
                Dungeons.placeNow(level, PLAN, p.position());
                PreviewQuiet.report(TAG + " a place chosen in " + (System.nanoTime() - from) / 1_000_000 + " ms");
                // (Forty places at random: now and then none of them is wide and dry enough.)
                for (int i = 0; i < 6 && Dungeons.run(Tunnel.NAME) == null; i++) PreviewQuiet.report(TAG + " " + DungeonAdmin.goNow(p, PLAN) + " (" + (System.nanoTime() - from) / 1_000_000 + " ms)");
                run = Dungeons.run(Tunnel.NAME);
                PreviewQuiet.check(TAG, run != null, "it stands somewhere in the new world: " + DungeonAdmin.status(server));
            }));
            return;
        }
        if (age == 200) { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN); mc.options.setCameraType(CameraType.THIRD_PERSON_BACK); }
        if (age < 240) return;
        if (run == null) { if (age > 2400) { PreviewQuiet.report(TAG + " FAIL it was never built"); PreviewQuiet.quit(); } return; }
        if (!planned) { planned = true; plan(); }
        if (mc.level.dimension() != NewWorld.WORLD) return;
        // (A frame can take longer than a tick here: nothing moves on before the picture is taken, or before the land it shows is drawn.)
        if (pending != null) return;
        wait++;
        if (!STEPS.isEmpty() && wait >= STEPS.peek().after() && STEPS.peek().sees() && late < 120 && !mc.levelRenderer.hasRenderedAllSections()) { late++; return; }
        late = 0;
        while (!STEPS.isEmpty() && wait >= STEPS.peek().after() && STEPS.peek().ready().getAsBoolean()) {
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

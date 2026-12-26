package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.motion.BodyAnchors;
import com.jayptucker.heroesevolved.motion.BodyPose;
import com.jayptucker.heroesevolved.motion.BodyRig;
import com.jayptucker.heroesevolved.motion.Gestures;
import com.jayptucker.heroesevolved.network.ClientArmPoseState;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.*;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.function.Consumer;

/**
 * Body motion as strips (see the animation skill): a gesture is stepped a quarter of a tick a frame on a clock of its
 * own, so every photograph is at an exact age, and the photographs are joined into one picture per move: the top row
 * from the side, the bottom row from three-quarters in front. It also measures, with no drawing, how far the hands and
 * feet jump as every gesture starts and ends, blended and not. Run with {@code tools/motion-preview.init.gradle}, which
 * lists its options.
 *
 * <p>The rig's own set bends bodies through {@link Gestures#trial}: strong, plain shapes that show each part of the rig,
 * not a design for any move. The first-person set has an empty hand on top and a sword below.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class MotionPreview {
    private static final boolean ON = Boolean.getBoolean("heroes.preview.motion");
    private static final double X = 2000.5, Y = -60, Z = 2000.5;
    /** One photograph's crop, in pixels: about 2.1 by 2.2 blocks round the body. */
    private static final int CELL_W = 400, CELL_H = 430;
    /** A quarter of a tick a frame. */
    private static final float STEP = .25F;

    /**
     * One strip. {@code then} takes over from {@code gesture} at {@code thenAt} (for an interrupted move), or is null.
     * {@code ages} are ticks since the gesture began; negative ones are before it.
     */
    record Strip(String name, ArmPose gesture, int ticks, ArmPose then, float thenAt, Look look, boolean rig, float[] ages) {
        boolean first() { return look == Look.FIRST; }

        /** First person is the whole window shrunk to the cell's width, at the window's own shape (1100 by 800). */
        int height() { return first() ? CELL_W * 8 / 11 : CELL_H; }
    }

    /** What the player wears and does in a strip. */
    enum Look { PLAIN, ARMOR, CAPE, ELYTRA, LEFT, SLIM, CROUCH, RUN, FIRST }

    private static final List<Strip> STRIPS = new ArrayList<>();
    private static boolean started, ready;
    private static int ticks, worldTicks, strip, row, cell, settled;
    private static Vec3 camera, focus;
    private static float anchorError, anchorMoved, anchorGap, footLow, footHigh;
    private static float age;
    private static long time = 1_000_000, base;
    private static NativeImage sheet;

    private static float[] ages(float... values) { return values; }

    private static void add(String name, ArmPose gesture, int ticks, float... ages) {
        STRIPS.add(new Strip(name, gesture, ticks, null, 0, Look.PLAIN, false, ages));
    }

    private static void addRig(String name, ArmPose gesture, int ticks, Look look, float... ages) {
        STRIPS.add(new Strip(name, gesture, ticks, null, 0, look, true, ages));
    }

    private static void addFirst(String name, ArmPose gesture, int ticks, ArmPose then, float thenAt, float... ages) {
        STRIPS.add(new Strip(name, gesture, ticks, then, thenAt, Look.FIRST, false, ages));
    }

    /** Each part of the rig on its own, two ticks apiece, on the palm; and a wind-up and a blow, on the punch. */
    private static BodyPose trial(ArmPose pose, float age) {
        if (pose == ArmPose.EARTH_STRIKE) {
            BodyPose[] each = {
                    BodyPose.NONE, BodyPose.torso(40, 0, 0), BodyPose.torso(-25, 0, 0), BodyPose.torso(0, 45, 0),
                    BodyPose.torso(0, -45, 0), BodyPose.torso(0, 0, 25), BodyPose.torso(0, 0, -25),
                    BodyPose.NONE.stand(0, 0, 0, 0).hips(4, 0), BodyPose.NONE.stand(6, 0, 6, 0),
                    BodyPose.NONE.stand(2, 6, 2, -6).hips(0, 1), BodyPose.torso(35, 40, 10).stand(3, 6, 3, -6).hips(1, 2).head(10, .3)};
            return each[Math.clamp((int) (age / 2) - 1, 0, each.length - 1)].aim(1, 0);
        }
        BodyPose wind = BodyPose.torso(-12, -40, -4).hips(-1, -2).stand(2, -4, 2, 3).head(-4, .2);
        BodyPose hit = BodyPose.torso(48, 32, 8).hips(1, 2).stand(3, 5, 3, -5).head(6, .35);
        if (age < 2) return BodyPose.NONE.to(wind, age / 2);
        if (age < 3) return wind;
        return age < 5 ? wind.to(hit, (age - 3) / 2) : hit;
    }

    private static void list() {
        String set = System.getProperty("heroes.motion.set", "moves");
        if (set.contains("rig")) {
            addRig("r1-each-part", ArmPose.EARTH_STRIKE, 40, Look.PLAIN, 3, 5, 7, 9, 11, 13, 15, 17, 19, 21, 23);
            for (Look look : Look.values())
                if (look != Look.FIRST)
                    addRig("r2-" + look.name().toLowerCase(Locale.ROOT), ArmPose.QUAKE_PUNCH_DOWN, 12, look,
                            -1, 1, 2.75F, 3.5F, 4, 5, 8, 11.75F, 13, 15, 19);
        }
        if (set.contains("first")) {
            addFirst("f1-punch-down", ArmPose.QUAKE_PUNCH_DOWN, 12, null, 0, -1, .25F, 1, 2, 4, 8, 11.75F, 13, 14, 16, 19);
            addFirst("f2-one-hand", ArmPose.TWO_HANDS, 12, null, 0, -1, .25F, 1, 2, 4, 8, 11.75F, 13, 14, 16, 19);
            addFirst("f3-pin-to-fling", ArmPose.KINETIC_PIN, 14, ArmPose.KINETIC_FLING, 5, -1, 2, 4.75F, 5, 5.5F, 6, 7, 10, 18.75F, 20.5F, 23);
        }
        if (!set.contains("moves")) return;
        String only = System.getProperty("heroes.motion.gestures", "");
        if (!only.isBlank()) {
            int length = Integer.getInteger("heroes.motion.ticks", 14);
            Look look = Look.valueOf(System.getProperty("heroes.motion.look", "PLAIN").toUpperCase(Locale.ROOT));
            float[] ages = ages(-1, .25F, 1, 2, 3, 5, 8, length - .25F, length + 1, length + 3, length + 6);
            String times = System.getProperty("heroes.motion.ages", "");
            if (!times.isBlank()) {
                ages = new float[times.split(",").length];
                for (int i = 0; i < ages.length; i++) ages[i] = Float.parseFloat(times.split(",")[i].trim());
            }
            for (String name : only.split(","))
                STRIPS.add(new Strip(name.trim().toLowerCase(Locale.ROOT), ArmPose.valueOf(name.trim()), length, null, 0, look, false, ages));
            return;
        }
        add("01-quake-punch-down", ArmPose.QUAKE_PUNCH_DOWN, 12, -1, .25F, 1, 2, 3, 5, 8, 11.75F, 12.25F, 14, 17);
        add("02-earth-strike", ArmPose.EARTH_STRIKE, 8, -1, .25F, 1, 2, 3, 5, 7.75F, 8.25F, 9, 11, 14);
        add("03-sonic-cry", ArmPose.SONIC_CRY, 10, -1, .25F, 1, 2, 3, 5, 8, 9.75F, 10.25F, 12, 16);
        add("04-telekinesis-pin", ArmPose.KINETIC_PIN, 14, -1, .25F, 1, 2, 3, 6, 10, 13.75F, 14.25F, 16, 20);
        add("05-radiation-flare", ArmPose.RAD_FLARE, 12, -1, .25F, 1, 2, 3, 6, 9, 11.75F, 12.25F, 14, 18);
        add("06-fire-jab", ArmPose.FIRE_JAB, 8, -1, .25F, 1, 2, 3, 5, 7.75F, 8.25F, 9, 11, 14);
        add("07-telepathy-read", ArmPose.TELE_READ, 14, -1, .25F, 1, 2, 4, 8, 12, 13.75F, 14.25F, 16, 20);
        STRIPS.add(new Strip("08-interrupted-pin-to-fling", ArmPose.KINETIC_PIN, 14, ArmPose.KINETIC_FLING, 5, Look.PLAIN, false,
                ages(-1, 2, 4, 4.75F, 5, 5.25F, 6, 7, 9, 11, 14)));
        STRIPS.add(new Strip("09-running-earth-strike", ArmPose.EARTH_STRIKE, 8, null, 0, Look.RUN, false,
                ages(-1, .25F, 1, 2, 3, 5, 7.75F, 8.25F, 9, 11, 14)));
    }

    private static void onServer(Minecraft mc, Consumer<ServerPlayer> action) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayer(mc.player.getUUID())));
    }

    private static Path shots(Minecraft mc) {
        Path dir = mc.gameDirectory.toPath().resolve("screenshots");
        String label = System.getProperty("heroes.motion.label", "");
        return label.isBlank() ? dir : dir.resolve(label);
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (!ON) return;
        var mc = Minecraft.getInstance();
        ticks++;
        if (!started && ticks > 40 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            mc.options.fov().set(30);
            mc.options.enableVsync().set(false);
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Motion-" + System.currentTimeMillis(),
                    new LevelSettings("Motion preview", GameType.CREATIVE, false, Difficulty.EASY, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(77L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.level == null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        switch (++worldTicks) {
            case 200 -> onServer(mc, p -> {
                com.jayptucker.heroesevolved.story.bunker.CryoChamberService.release(p);
                var world = p.getServer().overworld();
                world.setDayTime(5000);
                p.setGameMode(GameType.SURVIVAL);
                p.removeAllEffects();
                p.teleportTo(world, X, Y, Z, 0, 0);
            });
            case 260 -> {
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                PreviewQuiet.report("MOTION stands on " + mc.level.getBlockState(mc.player.blockPosition().below()) + " in "
                        + mc.level.dimension().location());
                // -Pset=lint: the numbers only, no photographs (MotionLint, tools/motion-lint.py).
                if (System.getProperty("heroes.motion.set", "").contains("lint")) {
                    String label = System.getProperty("heroes.motion.label", "all");
                    PreviewQuiet.numbersOnly();
                    PreviewQuiet.guard("lint", () -> {
                        try {
                            MotionLint.run(mc, mc.gameDirectory.toPath().resolve("lint").resolve((label.isBlank() ? "all" : label) + ".csv"));
                        } catch (java.io.IOException e) { PreviewQuiet.report("MOTION FAIL lint: " + e); }
                    });
                    ClientArmPoseState.clock(null);
                    PreviewQuiet.quit();
                    return;
                }
                ClientArmPoseState.clock(() -> time);
                list();
                PreviewQuiet.guard("pops", () -> pops(mc));
                PreviewQuiet.guard("hands", () -> hands(mc));
                PreviewQuiet.guard("copies", () -> copies(mc));
                PreviewQuiet.guard("vanilla", () -> vanilla(mc));
            }
            // Photograph only once the view has settled: the clock moves on with the first frame after this.
            case 290 -> { begin(mc); ready = true; }
            case 6000 -> { PreviewQuiet.report("MOTION FAIL stuck on strip " + strip + " at age " + age); PreviewQuiet.quit(); }
            default -> { }
        }
        if (ready) still(mc.player);
    }

    /** Holds the player facing straight ahead, and running on the spot when the strip asks for it. */
    private static void still(AbstractClientPlayer p) {
        p.setYRot(0); p.yRotO = 0; p.setXRot(0); p.xRotO = 0;
        p.yBodyRot = p.yBodyRotO = p.yHeadRot = p.yHeadRotO = 0;
        if (strip >= STRIPS.size()) return;
        Look look = STRIPS.get(strip).look();
        p.walkAnimation.setSpeed(look == Look.RUN ? .95F : 0);
        p.setMainArm(look == Look.LEFT ? HumanoidArm.LEFT : HumanoidArm.RIGHT);
    }

    /** Dresses the player for a strip, on the client alone: the server has no say in how a preview looks. */
    private static void dress(Minecraft mc, Strip s) {
        var p = mc.player;
        boolean armor = s.look() == Look.ARMOR, sword = s.first() && row == 1;
        p.setItemSlot(EquipmentSlot.HEAD, armor ? new ItemStack(Items.DIAMOND_HELMET) : ItemStack.EMPTY);
        p.setItemSlot(EquipmentSlot.CHEST, armor ? new ItemStack(Items.DIAMOND_CHESTPLATE)
                : s.look() == Look.ELYTRA ? new ItemStack(Items.ELYTRA) : ItemStack.EMPTY);
        p.setItemSlot(EquipmentSlot.LEGS, armor ? new ItemStack(Items.DIAMOND_LEGGINGS) : ItemStack.EMPTY);
        p.setItemSlot(EquipmentSlot.FEET, armor ? new ItemStack(Items.DIAMOND_BOOTS) : ItemStack.EMPTY);
        p.setItemSlot(EquipmentSlot.MAINHAND, armor || sword ? new ItemStack(Items.DIAMOND_SWORD) : ItemStack.EMPTY);
        mc.options.keyShift.setDown(s.look() == Look.CROUCH);
        // Nobody signed out has a cape, so the player's skin is swapped for one that has, or for slim arms.
        try {
            var info = mc.getConnection().getPlayerInfo(p.getUUID());
            PlayerSkin now = net.minecraft.client.resources.DefaultPlayerSkin.get(p.getUUID());
            // Each default skin comes slim and wide: take the texture drawn for the arms we ask for. A slim texture on
            // wide arms leaves a blank column down every arm, which showed as holes in first-person fists.
            PlayerSkin.Model model = s.look() == Look.SLIM ? PlayerSkin.Model.SLIM : PlayerSkin.Model.WIDE;
            ResourceLocation texture = now.texture();
            if (now.model() != model) texture = texture.withPath(texture.getPath().replace(
                    model == PlayerSkin.Model.WIDE ? "/slim/" : "/wide/", model == PlayerSkin.Model.WIDE ? "/wide/" : "/slim/"));
            PlayerSkin skin = new PlayerSkin(texture, now.textureUrl(),
                    s.look() == Look.CAPE ? ResourceLocation.withDefaultNamespace("textures/block/red_wool.png") : null, null,
                    model, false);
            var field = net.minecraft.client.multiplayer.PlayerInfo.class.getDeclaredField("skinLookup");
            field.setAccessible(true);
            field.set(info, (java.util.function.Supplier<PlayerSkin>) () -> skin);
        } catch (ReflectiveOperationException e) { PreviewQuiet.report("MOTION FAIL skin: " + e); }
    }

    /** The camera for a row, and the clock back to before the gesture. */
    private static void begin(Minecraft mc) {
        Strip s = STRIPS.get(strip);
        if (row == 0) {
            sheet = new NativeImage(CELL_W * s.ages().length, s.height() * 2, false);
            anchorError = anchorMoved = anchorGap = 0;
            footLow = 100;
            footHigh = -100;
        }
        Gestures.trial(s.rig() ? MotionPreview::trial : null);
        dress(mc, s);
        mc.options.setCameraType(s.first() ? CameraType.FIRST_PERSON : CameraType.THIRD_PERSON_BACK);
        // Crouching, a new item in the hand and the rest need real ticks to settle.
        settled = worldTicks + 30;
        Vec3 middle = new Vec3(X, Y + .95, Z);
        // The player faces +z with the main hand at -x: both cameras are on that side.
        Vec3 at = row == 0 ? middle.add(-8, .15, 0) : middle.add(-5, .7, 6.2);
        camera = at;
        focus = middle;
        TempestCamera.fix(s.first() ? null : at, s.first() ? null : middle);
        ClientArmPoseState.clear();
        // Well after anything left over from the last strip; the gesture begins at exactly this time.
        base = time + 5_000;
        age = -3 - STEP;
        time = base + Math.round(age * 50);
        cell = 0;
    }

    /** Moves the clock on before each frame, and starts (or replaces) the gesture on the frame it is due. */
    @SubscribeEvent public static void before(RenderFrameEvent.Pre event) {
        if (!ready || strip >= STRIPS.size()) return;
        var mc = Minecraft.getInstance();
        Strip s = STRIPS.get(strip);
        if (worldTicks < settled) { still(mc.player); return; }
        age += STEP;
        time = base + Math.round(age * 50);
        // Vanilla's hand rises by ticks, which this clock outruns, so it gets one for each of the clock's.
        if (s.first() && age == Math.floor(age)) mc.gameRenderer.itemInHandRenderer.tick();
        if (age == 0) ClientArmPoseState.set(mc.player.getId(), s.gesture(), s.ticks());
        if (s.then() != null && age == s.thenAt()) ClientArmPoseState.set(mc.player.getId(), s.then(), s.ticks());
        still(mc.player);
    }

    @SubscribeEvent public static void after(RenderFrameEvent.Post event) {
        if (!ready || strip >= STRIPS.size()) return;
        var mc = Minecraft.getInstance();
        Strip s = STRIPS.get(strip);
        if (cell < s.ages().length && age == s.ages()[cell]) {
            try (var shot = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
                if (s.rig()) mark(mc, shot);
                int left = (shot.getWidth() - CELL_W) / 2, top = (shot.getHeight() - CELL_H) / 2;
                for (int x = 0; x < CELL_W; x++) for (int y = 0; y < s.height(); y++) {
                    int pixel = s.first() ? shot.getPixelRGBA(x * shot.getWidth() / CELL_W, y * shot.getHeight() / s.height())
                            : shot.getPixelRGBA(left + x, top + y);
                    // A dark line between photographs.
                    sheet.setPixelRGBA(cell * CELL_W + x, row * s.height() + y, x == 0 ? 0xFF000000 : pixel);
                }
            }
            if (s.rig()) measure(mc);
            cell++;
        }
        if (cell < s.ages().length) return;
        if (++row == 2) {
            row = 0;
            try {
                Files.createDirectories(shots(mc));
                sheet.writeToFile(shots(mc).resolve(s.name() + ".png"));
                sheet.close();
                // The audit looks only in screenshots/ itself.
                if (!System.getProperty("heroes.motion.label", "").isBlank())
                    Files.copy(shots(mc).resolve(s.name() + ".png"), mc.gameDirectory.toPath().resolve("screenshots").resolve(s.name() + ".png"),
                            java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            } catch (java.io.IOException e) { PreviewQuiet.report("MOTION FAIL " + s.name() + ": " + e); }
            PreviewQuiet.report("MOTION strip " + s.name() + " at ages " + Arrays.toString(s.ages()));
            if (s.rig()) PreviewQuiet.report(String.format(Locale.ROOT,
                    "MOTION rig %s: shoulders moved up to %.3f blocks and the anchors followed within %.4f; on an unbent body the"
                            + " anchors are up to %.3f blocks from the drawn joint; %s", s.name(), anchorMoved, anchorError, anchorGap,
                    footLow > footHigh ? "feet never planted"
                            : String.format(Locale.ROOT, "planted, the lower foot is %.2f to %.2f px above the ground", footLow, footHigh)));
            strip++;
        }
        if (strip >= STRIPS.size()) {
            ready = false;
            ClientArmPoseState.clock(null);
            Gestures.trial(null);
            TempestCamera.fix(null, null);
            PreviewQuiet.quit();
        } else begin(mc);
    }

    @SubscribeEvent public static void hud(RenderGuiEvent.Pre event) { if (ON && ready) event.setCanceled(true); }

    // ------------------------------------------------------------------
    // Anchors against the drawn model
    // ------------------------------------------------------------------

    /** Crosses where effects would start: red at the main shoulder, blue at the other, yellow at the main hand. */
    private static void mark(Minecraft mc, NativeImage shot) {
        Vec3 main = BodyAnchors.mainShoulder(mc.player, 1, true);
        cross(shot, main, 0xFF0000FF);
        cross(shot, BodyAnchors.mainShoulder(mc.player, 1, false), 0xFFFF0000);
        cross(shot, main.add(mc.player.getViewVector(1).scale(.66)), 0xFF00FFFF);
    }

    private static void cross(NativeImage shot, Vec3 at, int abgr) {
        Vec3 ahead = focus.subtract(camera).normalize(), right = ahead.cross(new Vec3(0, 1, 0)).normalize(), up = right.cross(ahead);
        Vec3 to = at.subtract(camera);
        double k = shot.getHeight() / 2.0 / Math.tan(Math.toRadians(15)) / to.dot(ahead);
        int x = (int) (shot.getWidth() / 2.0 + to.dot(right) * k), y = (int) (shot.getHeight() / 2.0 - to.dot(up) * k);
        for (int i = -7; i <= 7; i++) for (int w = 0; w < 2; w++) {
            dot(shot, x + i, y + w, abgr);
            dot(shot, x + w, y + i, abgr);
        }
    }

    private static void dot(NativeImage shot, int x, int y, int abgr) {
        if (x >= 0 && y >= 0 && x < shot.getWidth() && y < shot.getHeight()) shot.setPixelRGBA(x, y, abgr);
    }

    /**
     * How far bending moved each shoulder, as drawn and as {@link BodyAnchors} says; how far the anchors are from the
     * drawn joint before anything bends (their heights are older than this check, and don't allow for the player's
     * scale); and how far the lower foot is from the ground. The player faces +z, where the model's x is the world's and
     * its y and z are turned.
     */
    @SuppressWarnings("unchecked")
    private static void measure(Minecraft mc) {
        var p = mc.player;
        var renderer = (PlayerRenderer) mc.getEntityRenderDispatcher().<AbstractClientPlayer>getRenderer(p);
        PlayerModel<AbstractClientPlayer> model = renderer.getModel();
        Vector3f[] bent = {at(model.rightArm), at(model.leftArm)}, feet = ends(model);
        BodyPose drawn = posed(p);
        // An age of 0 is the first-person hand: the same gesture with nothing bent.
        model.setupAnim(p, 0, 0, 0, 0, 0);
        Vector3f[] upright = {at(model.rightArm), at(model.leftArm)};
        for (int i = 0; i < 2; i++) {
            Vector3f moved = new Vector3f(bent[i]).sub(upright[i]).mul(BodyRig.PIXEL);
            Vec3 rest = new Vec3(i == 0 ? -BodyAnchors.OUT : BodyAnchors.OUT, p.isCrouching() ? BodyAnchors.CROUCHED : BodyAnchors.UP, 0);
            Vec3 anchor = BodyAnchors.shoulder(p, Vec3.ZERO, 1, i == 0).subtract(rest);
            anchorError = Math.max(anchorError, (float) anchor.distanceTo(new Vec3(moved.x, -moved.y, -moved.z)));
            anchorMoved = Math.max(anchorMoved, moved.length());
            // As LivingEntityRenderer and PlayerRenderer place it: drawn at 15/16, 1.501 up, and an eighth lower crouching.
            Vec3 joint = new Vec3(upright[i].x * BodyRig.PIXEL, 1.501 * .9375 - upright[i].y * BodyRig.PIXEL - (p.isCrouching() ? .125 : 0),
                    -upright[i].z * BodyRig.PIXEL);
            anchorGap = Math.max(anchorGap, (float) rest.distanceTo(joint));
        }
        if (drawn.feet() < .99F) return;
        float lower = Math.max(feet[2].y, feet[3].y) - 24;
        footLow = Math.min(footLow, -lower);
        footHigh = Math.max(footHigh, -lower);
    }

    private static BodyPose posed(AbstractClientPlayer p) {
        return Gestures.body(ClientArmPoseState.get(p.getId()), ClientArmPoseState.ageTicks(p.getId()))
                .grounded(BodyRig.standing(p) && p.walkAnimation.speed() == 0 ? 1 : 0);
    }

    private static Vector3f at(ModelPart part) { return new Vector3f(part.x, part.y, part.z); }

    // ------------------------------------------------------------------
    // How far the body jumps
    // ------------------------------------------------------------------

    /** The ends of the arms and legs, in pixels, as the model now stands. */
    private static Vector3f[] ends(PlayerModel<?> m) {
        ModelPart[] parts = {m.rightArm, m.leftArm, m.rightLeg, m.leftLeg};
        Vector3f[] out = new Vector3f[4];
        for (int i = 0; i < 4; i++) {
            ModelPart p = parts[i];
            out[i] = new Quaternionf().rotationZYX(p.zRot, p.yRot, p.xRot).transform(new Vector3f(0, i < 2 ? 10 : 12, 0)).add(p.x, p.y, p.z);
        }
        return out;
    }

    private static float jump(Vector3f[] a, Vector3f[] b) {
        float most = 0;
        for (int i = 0; i < 4; i++) most = Math.max(most, a[i].distance(b[i]));
        return most;
    }

    /** A frame a quarter of a tick long is 12.5 ms: 80 a second. */
    private static final int FRAMES = 4, LENGTH = 12;
    /** How long to watch after a gesture starts and after it ends, in ticks: as long as the longest blend takes. */
    private static final int AFTER_START = 3, AFTER_END = 7;

    /** The furthest any hand or foot moved in one frame: on the frame of the change, and on any frame of the blend. */
    private record Jumps(float startEdge, float startMost, float endEdge, float endMost) {}

    /**
     * Steps one gesture from before it starts until well after it ends. An age of exactly 0 is vanilla's first-person
     * hand, which is never blended: what every gesture looked like before blending, for comparison in the same run.
     */
    private static Jumps jumps(PlayerModel<AbstractClientPlayer> model, AbstractClientPlayer player, ArmPose pose, boolean blended) {
        ClientArmPoseState.clear();
        time += 10_000;
        long began = time + 1000;
        int end = LENGTH * FRAMES;
        Vector3f[] last = null;
        float startEdge = 0, startMost = 0, endEdge = 0, endMost = 0;
        for (int f = -2 * FRAMES; f <= end + AFTER_END * FRAMES; f++) {
            time = began + Math.round(f * 50F / FRAMES);
            if (f == 0) ClientArmPoseState.set(player.getId(), pose, LENGTH);
            // A fixed age, so the idle sway of the arms isn't counted.
            model.setupAnim(player, 0, 0, blended ? 400 : 0, 0, 0);
            Vector3f[] now = ends(model);
            if (last != null) {
                float moved = jump(last, now);
                // -Ptrace=QUAKE_UPHEAVAL prints every frame of that gesture: which limb moved, and how far.
                if (blended && moved > 1 && System.getProperty("heroes.motion.trace", "").contains(pose.name())) {
                    int limb = 0;
                    for (int i = 1; i < 4; i++) if (last[i].distance(now[i]) > last[limb].distance(now[limb])) limb = i;
                    PreviewQuiet.report(String.format(Locale.ROOT, "MOTION trace %s tick %.2f: %.2f px, %s, from %s to %s", pose,
                            f / (float) FRAMES, moved, new String[]{"right arm", "left arm", "right leg", "left leg"}[limb], last[limb], now[limb]));
                }
                if (f == 0) startEdge = moved;
                if (f == end) endEdge = moved;
                if (f >= 0 && f <= AFTER_START * FRAMES) startMost = Math.max(startMost, moved);
                if (f >= end) endMost = Math.max(endMost, moved);
            }
            last = now;
        }
        return new Jumps(startEdge, startMost, endEdge, endMost);
    }

    /**
     * Reports how far hands and feet jump as every gesture starts and ends, with blending and without. Judge blending by
     * the biggest move on any frame, never by the frame of the change alone: a blend starts with all of the difference,
     * so that frame is 0 by construction, however fast the next one moves.
     */
    @SuppressWarnings("unchecked")
    private static void pops(Minecraft mc) {
        var renderer = (PlayerRenderer) mc.getEntityRenderDispatcher().<AbstractClientPlayer>getRenderer(mc.player);
        PlayerModel<AbstractClientPlayer> model = renderer.getModel();
        List<Jumps> plain = new ArrayList<>(), blended = new ArrayList<>();
        for (ArmPose pose : ArmPose.values()) {
            plain.add(jumps(model, mc.player, pose, false));
            blended.add(jumps(model, mc.player, pose, true));
        }
        report("unblended, start, frame of the change", plain, Jumps::startEdge);
        report("unblended, end, frame of the change", plain, Jumps::endEdge);
        report("unblended, start, biggest on any frame", plain, Jumps::startMost);
        report("blended, start, biggest on any frame", blended, Jumps::startMost);
        report("unblended, end, biggest on any frame", plain, Jumps::endMost);
        report("blended, end, biggest on any frame", blended, Jumps::endMost);
        int worse = 0;
        StringBuilder names = new StringBuilder();
        for (int i = 0; i < plain.size(); i++)
            if (blended.get(i).startMost() > plain.get(i).startMost() + .25F || blended.get(i).endMost() > plain.get(i).endMost() + .25F) {
                worse++;
                names.append(String.format(Locale.ROOT, " %s(%.1f>%.1f, %.1f>%.1f)", ArmPose.values()[i], plain.get(i).startMost(),
                        blended.get(i).startMost(), plain.get(i).endMost(), blended.get(i).endMost()));
            }
        PreviewQuiet.report("MOTION jumps bigger with blending than without: " + worse + names);
        ClientArmPoseState.clear();
        time += 10_000;
    }

    /**
     * Once blended in, first-person hands must be exactly where {@code FirstPersonArmGeometry} puts them: {@code
     * HandMotion} splits that into a position and a rotation, which would lose a scale or turn a mirrored arm inside out.
     */
    private static void hands(Minecraft mc) {
        var player = mc.player;
        float worst = 0, mirrored = 0;
        String name = "";
        for (ArmPose pose : ArmPose.values()) for (HumanoidArm arm : HumanoidArm.values()) {
            ClientArmPoseState.clear();
            com.jayptucker.heroesevolved.client.HandMotion.clear();
            time += 10_000;
            ClientArmPoseState.set(player.getId(), pose, 40);
            var stack = new com.mojang.blaze3d.vertex.PoseStack();
            for (int f = 0; f <= 40; f++) {
                var frame = com.jayptucker.heroesevolved.client.HandMotion.frame(player, pose, false);
                stack = new com.mojang.blaze3d.vertex.PoseStack();
                com.jayptucker.heroesevolved.client.HandMotion.place(stack, player, arm, frame, 50);
                if (f < 40) time += 12;
            }
            var plain = new com.mojang.blaze3d.vertex.PoseStack();
            com.jayptucker.heroesevolved.client.FirstPersonArmGeometry.pose(plain, arm, pose, 50, ClientArmPoseState.ageTicks(player.getId()));
            float[] a = stack.last().pose().get(new float[16]), b = plain.last().pose().get(new float[16]);
            if (plain.last().pose().determinant3x3() <= 0) mirrored++;
            for (int i = 0; i < 16; i++) if (Math.abs(a[i] - b[i]) > worst) { worst = Math.abs(a[i] - b[i]); name = pose + " " + arm; }
        }
        PreviewQuiet.report(String.format(Locale.ROOT, "MOTION %s first-person hands, blended in, against their geometry: at most %.5f off (%s), %d mirrored",
                worst < .001F && mirrored == 0 ? "ok" : "FAIL", worst, name, (int) mirrored));
        ClientArmPoseState.clear();
        com.jayptucker.heroesevolved.client.HandMotion.clear();
        time += 10_000;
    }

    /** A copy drawn with its own model and its own stride must leave the real body's blending exactly as it was. */
    @SuppressWarnings("unchecked")
    private static void copies(Minecraft mc) {
        var player = mc.player;
        var renderer = (PlayerRenderer) mc.getEntityRenderDispatcher().<AbstractClientPlayer>getRenderer(player);
        PlayerModel<AbstractClientPlayer> model = renderer.getModel();
        var copy = new PlayerModel<AbstractClientPlayer>(
                mc.getEntityModels().bakeLayer(net.minecraft.client.model.geom.ModelLayers.PLAYER), false);
        Gestures.trial(MotionPreview::trial);
        float worst = 0, leaked = 0;
        Vector3f[][] alone = null;
        for (int run = 0; run < 2; run++) {
            ClientArmPoseState.clear();
            time += 10_000;
            long began = time + 1000;
            List<Vector3f[]> seen = new ArrayList<>();
            for (int f = -8; f <= 100; f++) {
                time = began + Math.round(f * 12.5F);
                if (f == 0) ClientArmPoseState.set(player.getId(), ArmPose.QUAKE_PUNCH_DOWN, 12);
                if (f == 24) ClientArmPoseState.set(player.getId(), ArmPose.KINETIC_FLING, 10);
                if (run == 1) for (int k = 0; k < 5; k++) copy.setupAnim(player, k * 1.6F, 1, 400, 0, 12);
                model.setupAnim(player, 0, 0, 400, 0, 0);
                seen.add(ends(model));
            }
            if (run == 0) alone = seen.toArray(Vector3f[][]::new);
            else for (int f = 0; f < alone.length; f++) worst = Math.max(worst, jump(alone[f], seen.get(f)));
        }
        // A bent pose saved from the copy and loaded back must not outlive the next upright body it is posed for.
        ClientArmPoseState.clear();
        time += 10_000;
        ClientArmPoseState.set(player.getId(), ArmPose.QUAKE_PUNCH_DOWN, 12);
        time += 400;
        copy.setupAnim(player, 0, 0, 400, 0, 0);
        ModelPart[] parts = {copy.head, copy.body, copy.rightLeg, copy.leftLeg};
        var saved = Arrays.stream(parts).map(ModelPart::storePose).toList();
        float bent = Math.abs(copy.head.x) + Math.abs(copy.head.z) + Math.abs(copy.body.z);
        ClientArmPoseState.clear();
        time += 10_000;
        model.setupAnim(player, 0, 0, 400, 0, 0);
        copy.setupAnim(player, 0, 0, 400, 0, 0);
        for (int i = 0; i < parts.length; i++) parts[i].loadPose(saved.get(i));
        copy.setupAnim(player, 0, 0, 400, 0, 0);
        for (ModelPart part : parts) {
            var start = part.getInitialPose();
            leaked = Math.max(leaked, Math.abs(part.x - start.x));
            if (part == copy.head || part == copy.body)
                leaked = Math.max(leaked, Math.max(Math.abs(part.z - start.z), Math.abs(part.zRot - start.zRot)));
        }
        PreviewQuiet.report(String.format(Locale.ROOT,
                "MOTION %s copies: five a frame moved the real body by at most %.5f px; a saved bent pose (%.1f px off) left %.5f behind",
                worst < .001F && leaked < .001F && bent > 1 ? "ok" : "FAIL", worst, bent, leaked));
        Gestures.trial(null);
        ClientArmPoseState.clear();
        time += 10_000;
    }

    /**
     * Only abilities move the body: with no gesture, every part must be exactly where vanilla puts it, whatever the
     * player is doing, even just after a strongly bent gesture has blended away. Vanilla is {@code HumanoidModel}, which
     * no mixin of ours touches and which sets every angle of a player's main parts.
     */
    @SuppressWarnings("unchecked")
    private static void vanilla(Minecraft mc) {
        var player = mc.player;
        var renderer = (PlayerRenderer) mc.getEntityRenderDispatcher().<AbstractClientPlayer>getRenderer(player);
        PlayerModel<AbstractClientPlayer> ours = renderer.getModel();
        var plain = new net.minecraft.client.model.HumanoidModel<AbstractClientPlayer>(
                mc.getEntityModels().bakeLayer(net.minecraft.client.model.geom.ModelLayers.PLAYER));
        var empty = net.minecraft.client.model.HumanoidModel.ArmPose.EMPTY;
        var item = net.minecraft.client.model.HumanoidModel.ArmPose.ITEM;
        var block = net.minecraft.client.model.HumanoidModel.ArmPose.BLOCK;
        var bow = net.minecraft.client.model.HumanoidModel.ArmPose.BOW_AND_ARROW;
        float worst = 0, bent = 0;
        int checks = 0;
        String where = "";
        // A strong bend first, then long enough for it to have blended away (REST is 300 ms).
        Gestures.trial(MotionPreview::trial);
        ClientArmPoseState.clear();
        time += 10_000;
        for (int f = 0; f <= 100; f++) {
            if (f == 1) ClientArmPoseState.set(player.getId(), ArmPose.QUAKE_PUNCH_DOWN, 12);
            ours.setupAnim(player, 0, 0, 400, 0, 0);
            bent = Math.max(bent, Math.abs(ours.head.z));
            time += 12;
        }
        for (int walk = 0; walk < 3; walk++) for (int attack = 0; attack < 2; attack++)
            for (int what = 0; what < 4; what++) for (int hands = 0; hands < 4; hands++) {
                float amount = walk * .5F, swing = 3.7F * walk, swung = attack * .35F;
                for (var m : List.of(ours, plain)) {
                    m.attackTime = swung;
                    m.crouching = what == 1;
                    m.riding = what == 2;
                    m.swimAmount = what == 3 ? .8F : 0;
                    m.young = false;
                    m.rightArmPose = hands == 1 ? item : hands == 2 ? block : hands == 3 ? bow : empty;
                    m.leftArmPose = empty;
                    m.setupAnim(player, swing, amount, 400.5F, 25, -10);
                }
                ModelPart[] a = {ours.head, ours.body, ours.rightArm, ours.leftArm, ours.rightLeg, ours.leftLeg},
                        b = {plain.head, plain.body, plain.rightArm, plain.leftArm, plain.rightLeg, plain.leftLeg};
                for (int i = 0; i < a.length; i++) {
                    float off = Math.max(new Vector3f(a[i].x, a[i].y, a[i].z).distance(b[i].x, b[i].y, b[i].z),
                            new Vector3f(a[i].xRot, a[i].yRot, a[i].zRot).distance(b[i].xRot, b[i].yRot, b[i].zRot));
                    checks++;
                    if (off > worst) { worst = off; where = "part " + i + " walk " + walk + " attack " + attack + " doing " + what + " hands " + hands; }
                }
                time += 12;
            }
        ours.attackTime = 0;
        ours.crouching = ours.riding = false;
        ours.swimAmount = 0;
        ours.rightArmPose = empty;
        Gestures.trial(null);
        PreviewQuiet.report(String.format(Locale.ROOT,
                "MOTION %s vanilla: after a gesture that moved the head %.1f px, %d parts with no gesture are at most %.6f from vanilla's %s",
                worst < 1e-5F && bent > 1 ? "ok" : "FAIL", bent, checks, worst, where));
    }

    private static void report(String what, List<Jumps> all, java.util.function.ToDoubleFunction<Jumps> of) {
        double sum = 0, most = 0;
        int over = 0, worst = 0;
        for (int i = 0; i < all.size(); i++) {
            double d = of.applyAsDouble(all.get(i));
            sum += d;
            if (d > 2) over++;
            if (d > most) { most = d; worst = i; }
        }
        PreviewQuiet.report(String.format(Locale.ROOT, "MOTION jump %s: average %.2f px, most %.2f (%s), over 2 px in %d of %d",
                what, sum / all.size(), most, ArmPose.values()[worst], over, all.size()));
    }
}

package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.ability.AbilitySlot;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.AbilityUseService;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.client.TitleMenu;
import com.jayptucker.heroesevolved.cooldown.CooldownService;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.gui.screen.PowersScreen;
import com.jayptucker.heroesevolved.network.PlayerPowerSyncService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Consumer;

/**
 * Photographs the mod next to other client mods ({@code tools/client-mods-check.init.gradle}, flag
 * {@code heroes.preview.clientmods}): our title screen with whatever the other mods add to it, a world with a power in
 * use (seen from the front, so anything drawn on the player shows), the pause menu and the Powers screen. Written for
 * Essential, which rebuilds the title and pause menus and draws cosmetics and emotes on the player; it reports which of
 * {@code heroes.check.mods} (a comma-separated list of mod ids) actually loaded, and fails if one didn't. With FancyMenu
 * it also checks that our title screen keeps a modpack's FancyMenu main menu out (compat/fancymenu/FancyMenuLink).
 * <p>
 * For a whole modpack ({@code tools/modpack-check.py}, which launches the pack in production with this class in our
 * jar), {@code heroes.check.world=normal} makes the world with the pack's own
 * world generation, and {@code heroes.check.everypower} then fires every base action of every power at three still
 * zombies ({@link EveryPowerDrill}), photographing each power's first action, and ends with an Eclipse.
 * <p>
 * With Ragdoll Reactions in the pack (compat/ragdoll/RagdollLink), it also checks that three fighting-style dodges never
 * ragdoll the player, and that a raw shove of the same speed still does, so the mod's trigger was live.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class ClientModsCheck {
    private static final java.util.TreeMap<Integer, java.util.List<Runnable>> DRILL = new java.util.TreeMap<>();
    private static final java.util.List<net.minecraft.world.entity.Mob> FOES = new java.util.ArrayList<>();
    private static int clock, titleAt = -1, age, drillClock, drillFailures, drillFired;
    private static boolean worldMade, drillStarted;
    private static volatile boolean drillDone;
    private static volatile String capture;
    /** The ragdoll check's span after the menus (when Ragdoll Reactions is present), and what it saw. */
    private static final int RAGDOLL_AT = 382, RAGDOLL_TICKS = 150;
    /**
     * The ragdoll hung in stopped and then slowed time (compat/ragdoll/RagdollTime; --ragdoll-time), where it hangs, the
     * slowed field's interval, and what was measured: heights, then falling speeds in blocks a tick.
     */
    private static Object timedRagdoll;
    private static net.minecraft.server.level.ServerLevel ragdollLevel;
    private static net.minecraft.world.phys.Vec3 ragdollAt;
    private static int slowInterval;
    private static final double[] heights = new double[3], speeds = new double[4];
    private static volatile boolean dodgeRagdolled, shoveRagdolled;
    private static java.lang.reflect.Method isRagdolled;

    private ClientModsCheck() {
    }

    private static boolean on() {
        return Boolean.getBoolean("heroes.preview.clientmods");
    }

    private static boolean everyPower() {
        return Boolean.getBoolean("heroes.check.everypower");
    }

    /** tools/modpack-check.py --ragdoll-time: a superflat world, a Space-Time player, and only the ragdoll-in-time steps. */
    private static boolean ragdollTimeOnly() {
        return Boolean.getBoolean("heroes.check.ragdolltime");
    }

    private static boolean normalWorld() {
        return "normal".equals(System.getProperty("heroes.check.world"));
    }

    private static void server(Minecraft mc, Consumer<ServerPlayer> action) {
        var id = mc.player.getUUID();
        var server = mc.getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayer(id)));
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (!on()) return;
        Minecraft mc = Minecraft.getInstance();
        clock++;
        if (mc.getOverlay() != null) return;
        if (!worldMade) {
            if (!(mc.screen instanceof TitleScreen)) {
                // A pack's own first screen can stand in front of the title for good: say which, so a stalled check is
                // understood from the log (a run in a fresh pack once sat seven minutes with nothing logged).
                if (clock % 600 == 0) PreviewQuiet.report("CLIENT_MODS_CHECK waiting for the title screen, showing "
                        + (mc.screen == null ? "no screen" : mc.screen.getClass().getName()));
                // A fresh game folder opens the first-launch accessibility screen; go on to the title screen.
                if (clock > 60 && titleAt < 0 && mc.screen instanceof net.minecraft.client.gui.screens.AccessibilityOnboardingScreen) {
                    mc.options.onboardAccessibility = false;
                    mc.setScreen(new TitleScreen(true));
                }
                return;
            }
            if (titleAt < 0) {
                titleAt = clock;
                mc.options.pauseOnLostFocus = false;
                for (String id : System.getProperty("heroes.check.mods", "").split(",")) {
                    if (id.isBlank()) continue;
                    boolean loaded = ModList.get().isLoaded(id.trim());
                    PreviewQuiet.report("CLIENT_MODS_CHECK " + id.trim() + (loaded ? " loaded" : " FAIL not loaded"));
                }
            }
            int reveal = (int) (TitleMenu.CONTROLS_REVEAL_MS / 50);
            if (clock == titleAt + reveal + 60) {
                capture = "1-title.png";
                TitlePreview.apart("1-title", (TitleScreen) mc.screen);
                // A modpack's FancyMenu main menu must not take over ours, nor bring back the logo and splash we hide.
                if (com.jayptucker.heroesevolved.compat.fancymenu.FancyMenuLink.present()) {
                    PreviewQuiet.check("CLIENT_MODS_CHECK", !com.jayptucker.heroesevolved.compat.fancymenu.FancyMenuLink.customizes(mc.screen),
                            "FancyMenu leaves our title screen alone (no layout on it)");
                    PreviewQuiet.check("CLIENT_MODS_CHECK", mc.screen.children().stream()
                                    .noneMatch(com.jayptucker.heroesevolved.compat.fancymenu.FancyMenuLink::vanillaArt),
                            "FancyMenu's own Minecraft logo and splash are off our title screen");
                }
            }
            // Escape closes a notice another mod opened over the menu (Essential's, for an offline account), so the next
            // shot shows both menus side by side.
            if (clock == titleAt + reveal + 66 || clock == titleAt + reveal + 67) {
                int action = clock == titleAt + reveal + 66 ? org.lwjgl.glfw.GLFW.GLFW_PRESS : org.lwjgl.glfw.GLFW.GLFW_RELEASE;
                mc.keyboardHandler.keyPress(mc.getWindow().getWindow(), org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE, 0, action, 0);
            }
            if (clock == titleAt + reveal + 75) capture = "1b-title-menus.png";
            if (clock == titleAt + reveal + 95) {
                worldMade = true;
                var rules = new GameRules();
                rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
                rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
                // The drill's foes need a difficulty above Peaceful, which removes them; a pack's world generation needs
                // the normal preset (with its structures) to run at all.
                Difficulty difficulty = everyPower() ? Difficulty.NORMAL : Difficulty.PEACEFUL;
                var preset = normalWorld() ? WorldPresets.NORMAL : WorldPresets.FLAT;
                mc.createWorldOpenFlows().createFreshLevel("ClientMods-" + System.currentTimeMillis(),
                        new LevelSettings("Client Mods Check", GameType.CREATIVE, false, difficulty, true, rules,
                                WorldDataConfiguration.DEFAULT),
                        new WorldOptions(73L, normalWorld(), false),
                        access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(preset)
                                .createWorldDimensions(), mc.screen);
            }
            return;
        }
        if (mc.player == null || mc.getSingleplayerServer() == null) return;
        // A big pack takes seconds to load the world the prologue skip sends the player to; wait it out, or the shots
        // photograph "Loading terrain".
        if (mc.screen instanceof net.minecraft.client.gui.screens.ReceivingLevelScreen
                || mc.screen instanceof net.minecraft.client.gui.screens.LevelLoadingScreen) return;
        age++;
        if (age < 300 && mc.screen instanceof PauseScreen) mc.setScreen(null);
        ResourceLocation power = ragdollTimeOnly() ? ModAbilities.TIME_MANIPULATION_ID : ModAbilities.PYROKINESIS_ID;
        if (ragdollTimeOnly() && age > 100) {
            if (age == 110) mc.options.setCameraType(CameraType.FIRST_PERSON);
            if (age >= 120 && age <= 120 + RAGDOLL_TIME_END) {
                int t = age - 120;
                server(mc, p -> ragdollTime(p, t));
            }
            if (age == 142) capture = "9-ragdoll-in-stopped-time.png";
            if (age == 176) capture = "10-ragdoll-in-slowed-time.png";
            if (age == 120 + RAGDOLL_TIME_END + 10) {
                PreviewQuiet.report("CLIENT_MODS_CHECK finished");
                PreviewQuiet.quit();
            }
            return;
        }
        switch (age) {
            case 100 -> server(mc, p -> {
                PrologueService.skip(p);
                CryoChamberService.release(p);
                p.setData(ModDataAttachments.POWER_INTRO_HISTORY, p.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(power));
                PlayerAbilityService.replaceWithAbility(p, power);
                PlayerProgressionService.setPowerLevel(p, 20);
                p.setGameMode(GameType.SURVIVAL);
                p.getAbilities().invulnerable = everyPower();
                p.onUpdateAbilities();
                var world = p.serverLevel();
                world.setDayTime(6000);
                // In a normal world the origin may be sea; the world's spawn is on land.
                var spawn = normalWorld() ? world.getSharedSpawnPos() : net.minecraft.core.BlockPos.ZERO;
                int ground = world.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, spawn.getX(), spawn.getZ());
                p.teleportTo(world, spawn.getX() + .5, ground, spawn.getZ() + .5, 0, 0);
                PlayerEnergyService.restore(p, 999);
                PlayerPowerSyncService.sync(p);
            });
            case 140 -> {
                mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
                mc.getToasts().clear();
            }
            case 160 -> capture = "2-in-world.png";
            case 170 -> server(mc, p -> {
                CooldownService.clearAll(p);
                var result = AbilityUseService.activateAssignedAction(p, AbilitySlot.PRIMARY, false);
                PreviewQuiet.report("CLIENT_MODS_CHECK pyrokinesis primary: " + result);
            });
            case 178 -> capture = "3-power-in-use.png";
            case 230 -> mc.options.setCameraType(CameraType.FIRST_PERSON);
            case 250 -> capture = "4-first-person.png";
            case 300 -> mc.pauseGame(false);
            case 330 -> capture = "5-pause-menu.png";
            case 340 -> mc.setScreen(new PowersScreen());
            case 370 -> capture = "6-powers-screen.png";
            case 380 -> mc.setScreen(null);
            default -> {
            }
        }
        boolean ragdolls = com.jayptucker.heroesevolved.compat.ragdoll.RagdollLink.present();
        if (ragdolls && age >= RAGDOLL_AT && age < RAGDOLL_AT + RAGDOLL_TICKS) ragdollCheck(mc, age - RAGDOLL_AT);
        switch (age - (ragdolls ? RAGDOLL_TICKS : 0)) {
            case 400 -> {
                if (everyPower()) {
                    mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                    server(mc, ClientModsCheck::drill);
                } else {
                    PreviewQuiet.report("CLIENT_MODS_CHECK finished");
                    PreviewQuiet.quit();
                }
            }
            default -> {
            }
        }
        if (age > 400 && drillDone) {
            drillDone = false;
            PreviewQuiet.report("CLIENT_MODS_CHECK finished");
            PreviewQuiet.quit();
        }
    }

    /**
     * Barry, December 2026: a triple-tap dodge threw the player into a Ragdoll Reactions ragdoll. Three dodges (left,
     * right, back) must leave the player standing; then a raw shove of 1.5 blocks a tick, which nothing holds off, must
     * ragdoll them, or the trigger wasn't live and the first half proved nothing.
     */
    private static void ragdollCheck(Minecraft mc, int t) {
        if (t == 0) mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
        if (t == 12) capture = "7-dodge.png";
        if (t == 118) capture = "8-raw-shove-ragdolls.png";
        server(mc, p -> {
            boolean down = ragdolled(p);
            if (t < 100 && down) dodgeRagdolled = true;
            if (t > 100 && down) shoveRagdolled = true;
            if (t == 5 || t == 35 || t == 65) {
                var dodge = com.jayptucker.heroesevolved.combat.FightingStyles.Dodge.values()[(t - 5) / 30];
                PlayerEnergyService.restore(p, 999);
                boolean dodged = com.jayptucker.heroesevolved.combat.FightingStyles.dodge(p, dodge);
                PreviewQuiet.check("CLIENT_MODS_CHECK", dodged, "Pyrokinesis dodges " + dodge);
            }
            if (t == 99) PreviewQuiet.check("CLIENT_MODS_CHECK", !dodgeRagdolled, "Ragdoll Reactions: three dodges never ragdoll the player");
            if (t == 100) com.jayptucker.heroesevolved.combat.StyleMotion.push(p, new net.minecraft.world.phys.Vec3(1.5, 0, 0));
            if (t == 140) PreviewQuiet.check("CLIENT_MODS_CHECK", shoveRagdolled,
                    "Ragdoll Reactions: a raw shove of the same speed still ragdolls (its trigger was live)");
            if (t == 140) PreviewQuiet.check("CLIENT_MODS_CHECK", com.jayptucker.heroesevolved.compat.ragdoll.RagdollTime.linked(),
                    "Sable Ragdolls: the time link found Sable's physics steps (the ragdolls themselves: --ragdoll-time)");
        });
    }

    /** The last tick of {@link #ragdollTime}. */
    private static final int RAGDOLL_TIME_END = 85;

    /**
     * Discord, December 2026: ragdolls ignored slowed time. Run on a superflat world by a Space-Time player
     * (tools/modpack-check.py --ragdoll-time). A ragdoll hung nine blocks up must hang still in Freeze; in Between
     * Seconds (twenty times slower) it must fall with 1/400 of its free acceleration (it moves at 1/20 of its own speed
     * and its own clock runs 1/20 as fast), and once time runs again it falls freely: the control, since a ragdoll stuck
     * for any other reason passes the first two. Speeds are the torso's, from Sable; its height alone misleads while the
     * body slowly turns about its centre (it "rose" 0.17 blocks while falling, December 2026).
     */
    private static void ragdollTime(ServerPlayer p, int t) {
        if (t == 0) {
            PreviewQuiet.check("CLIENT_MODS_CHECK", com.jayptucker.heroesevolved.compat.ragdoll.RagdollTime.linked(),
                    "Sable Ragdolls: the time link found Sable's physics steps");
            PlayerEnergyService.restore(p, 999);
            // Facing south and looking up at where the ragdoll hangs, so the photographs show it.
            p.connection.teleport(p.getX(), p.getY(), p.getZ(), 0, -30);
            com.jayptucker.heroesevolved.time.TimeStopService.start(p, 20);
            try {
                Class<?> api = Class.forName("dev.leo.sableplayerragdoll.api.RagdollAPI");
                Class<?> rule = Class.forName("dev.leo.sableplayerragdoll.api.PlayerlessDespawnRule");
                ragdollLevel = p.serverLevel();
                ragdollAt = p.position().add(0, 9, 12);
                timedRagdoll = api.getMethod("spawnPlayerless", net.minecraft.server.level.ServerLevel.class,
                                net.minecraft.world.phys.Vec3.class, double.class, net.minecraft.world.phys.Vec3.class, rule)
                        .invoke(null, ragdollLevel, ragdollAt, 180.0, net.minecraft.world.phys.Vec3.ZERO, rule.getMethod("never").invoke(null));
            } catch (ReflectiveOperationException e) {
                PreviewQuiet.report("CLIENT_MODS_CHECK FAIL cannot spawn a playerless ragdoll: " + e);
            }
        }
        if (timedRagdoll == null) return;
        // A field that ends at once leaves the rest proving nothing: say why it ended.
        if (t == 2 && !com.jayptucker.heroesevolved.time.TimeStopService.hasActiveField(p))
            PreviewQuiet.report("CLIENT_MODS_CHECK FAIL Freeze ended at once: wields="
                    + com.jayptucker.heroesevolved.time.SpaceTimeService.wields(p)
                    + " totality=" + com.jayptucker.heroesevolved.events.EclipseService.arePowersSuppressed(p)
                    + " frozen=" + com.jayptucker.heroesevolved.cryo.CryoService.isFrozen(p));
        switch (t) {
            case 4 -> heights[0] = height();
            case 24 -> {
                heights[1] = height();
                PreviewQuiet.check("CLIENT_MODS_CHECK", Math.abs(heights[0] - heights[1]) < 0.05,
                        "Sable Ragdolls: a ragdoll hangs still in stopped time (" + heights[0] + " then " + heights[1] + ")");
                com.jayptucker.heroesevolved.time.TimeStopService.stop(p);
                PlayerEnergyService.restore(p, 999);
                com.jayptucker.heroesevolved.time.TimeSlowService.start(p, 20);
            }
            case 28 -> {
                heights[2] = height();
                slowInterval = com.jayptucker.heroesevolved.time.TimeFlow.interval(ragdollLevel, ragdollAt.x, ragdollAt.z);
            }
            case 34 -> speeds[0] = fallSpeed();
            case 54 -> speeds[1] = fallSpeed();
            case 58 -> {
                double fell = heights[2] - height();
                PreviewQuiet.check("CLIENT_MODS_CHECK", slowInterval > 1 && fell < 1.0,
                        "Sable Ragdolls: a ragdoll hangs on in slowed time (1 in " + slowInterval + "; " + fell
                                + " blocks in 1.5 s, where free it lands in 1 s)");
                com.jayptucker.heroesevolved.time.TimeSlowService.stop(p);
            }
            case 64 -> speeds[2] = fallSpeed();
            case 76 -> {
                speeds[3] = fallSpeed();
                double slowed = (speeds[1] - speeds[0]) / 20, free = (speeds[3] - speeds[2]) / 12;
                PreviewQuiet.check("CLIENT_MODS_CHECK", free > 0.015,
                        "Sable Ragdolls: ...and falls freely once time runs again (" + free + " blocks a tick, each tick)");
                double ratio = slowed / free, expected = 1.0 / ((double) slowInterval * slowInterval);
                PreviewQuiet.check("CLIENT_MODS_CHECK", ratio > expected / 2 && ratio < expected * 2,
                        "Sable Ragdolls: in slowed time it falls with " + String.format("1/%.0f", 1 / ratio)
                                + " of its free acceleration (1/" + slowInterval * slowInterval + " expected)");
            }
            case RAGDOLL_TIME_END -> {
                try {
                    timedRagdoll.getClass().getMethod("release").invoke(timedRagdoll);
                } catch (ReflectiveOperationException ignored) {
                }
                timedRagdoll = null;
            }
            default -> {
            }
        }
    }

    /** The playerless ragdoll's torso height, asked of Sable by the session's sub-level id. */
    private static double height() {
        try {
            var id = (java.util.UUID) Class.forName("dev.leo.sableplayerragdoll.api.PlayerlessRagdollSession").getMethod("id").invoke(timedRagdoll);
            Class<?> containers = Class.forName("dev.ryanhcode.sable.api.sublevel.SubLevelContainer");
            Object container = containers.getMethod("getContainer", net.minecraft.server.level.ServerLevel.class).invoke(null, ragdollLevel);
            Object part = container.getClass().getMethod("getSubLevel", java.util.UUID.class).invoke(container, id);
            Object pose = Class.forName("dev.ryanhcode.sable.sublevel.SubLevel").getMethod("logicalPose").invoke(part);
            return ((org.joml.Vector3d) pose.getClass().getMethod("position").invoke(pose)).y;
        } catch (ReflectiveOperationException | NullPointerException e) {
            PreviewQuiet.report("CLIENT_MODS_CHECK FAIL cannot find the ragdoll's height: " + e);
            return Double.NaN;
        }
    }

    /** How fast the ragdoll's torso is falling, in blocks a tick (Sable's velocity; down is positive). */
    private static double fallSpeed() {
        try {
            return -((net.minecraft.world.phys.Vec3) Class.forName("dev.leo.sableplayerragdoll.api.PlayerlessRagdollSession")
                    .getMethod("currentVelocity").invoke(timedRagdoll)).y;
        } catch (ReflectiveOperationException e) {
            PreviewQuiet.report("CLIENT_MODS_CHECK FAIL cannot read the ragdoll's speed: " + e);
            return Double.NaN;
        }
    }

    private static boolean ragdolled(ServerPlayer p) {
        try {
            if (isRagdolled == null) isRagdolled = Class.forName("dev.leo.sableplayerragdoll.api.RagdollAPI").getMethod("isRagdolled", ServerPlayer.class);
            return (boolean) isRagdolled.invoke(null, p);
        } catch (ReflectiveOperationException e) {
            PreviewQuiet.report("CLIENT_MODS_CHECK FAIL cannot ask Sable Player Ragdoll: " + e);
            return false;
        }
    }

    /** Plans the drill on the server thread: every power's base actions, then an Eclipse. */
    private static void drill(ServerPlayer p) {
        net.minecraft.world.phys.Vec3 field = normalWorld() ? field(p) : null;
        EveryPowerDrill.Plan plan = (tick, what, step) -> {
            DRILL.computeIfAbsent(tick, ignored -> new java.util.ArrayList<>()).add(() -> {
                try {
                    // Each power starts from the middle of the field, wherever the last one's dash or flight left us.
                    if (field != null && what.startsWith("grant ")) {
                        p.teleportTo(p.serverLevel(), field.x, field.y, field.z, 0, 0);
                        p.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
                    }
                    step.run();
                } catch (Throwable error) {
                    drillFailures++;
                    PreviewQuiet.report("CLIENT_MODS_CHECK FAIL " + what + " threw " + error);
                    error.printStackTrace();
                }
            });
            // Each power's first action, photographed from behind as it reaches the foes.
            if (what.endsWith(" " + AbilitySlot.PRIMARY))
                DRILL.computeIfAbsent(tick + 8, ignored -> new java.util.ArrayList<>())
                        .add(() -> capture = "7-" + what.split(" ")[0] + ".png");
        };
        plan.at(0, "stage the foes", () -> EveryPowerDrill.foes(p, FOES));
        int t = EveryPowerDrill.schedule(p, 20, FOES, plan, (power, slot, what, result) -> {
            drillFired++;
            System.out.println("CLIENT_MODS_CHECK " + what + " -> " + result);
        }, why -> {
            drillFailures++;
            PreviewQuiet.report("CLIENT_MODS_CHECK FAIL " + why);
        });
        plan.at(t, "eclipse start", () -> EveryPowerDrill.command(p, "heroesevolved eclipse start"));
        plan.at(t + 80, "eclipse photograph", () -> capture = "8-eclipse.png");
        plan.at(t + 100, "eclipse stop", () -> EveryPowerDrill.command(p, "heroesevolved eclipse stop"));
        plan.at(t + 140, "drill over", () -> {
            PreviewQuiet.report("CLIENT_MODS_CHECK every power: " + drillFired + " actions fired, " + drillFailures + " failure(s)");
            drillDone = true;
        });
        drillStarted = true;
    }

    /**
     * Clears an open field where the player stands, for the drill: a pack's spawn is often among buildings and trees
     * (All the Mods 10 + Aeronautics spawns in a village), and a wall between the player and the foes refuses a
     * targeted power ("there is no mind there") for reasons that have nothing to do with the pack.
     */
    private static net.minecraft.world.phys.Vec3 field(ServerPlayer p) {
        var at = p.blockPosition();
        int x = at.getX(), y = at.getY(), z = at.getZ();
        EveryPowerDrill.command(p, String.format("fill %d %d %d %d %d %d minecraft:air", x - 9, y, z - 5, x + 9, y + 10, z + 13));
        EveryPowerDrill.command(p, String.format("fill %d %d %d %d %d %d minecraft:dirt", x - 9, y - 3, z - 5, x + 9, y - 2, z + 13));
        EveryPowerDrill.command(p, String.format("fill %d %d %d %d %d %d minecraft:grass_block", x - 9, y - 1, z - 5, x + 9, y - 1, z + 13));
        return net.minecraft.world.phys.Vec3.atBottomCenterOf(at);
    }

    @SubscribeEvent
    public static void serverTick(net.neoforged.neoforge.event.tick.ServerTickEvent.Post event) {
        if (!on() || !drillStarted || DRILL.isEmpty()) return;
        var steps = DRILL.remove(drillClock++);
        if (steps != null) steps.forEach(Runnable::run);
    }

    @SubscribeEvent
    public static void frame(RenderFrameEvent.Post event) {
        if (capture == null) return;
        Minecraft mc = Minecraft.getInstance();
        try (NativeImage image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Path out = mc.gameDirectory.toPath().resolve("screenshots").resolve(capture);
            Files.createDirectories(out.getParent());
            image.writeToFile(out);
            System.out.println("CLIENT_MODS_CHECK photographed " + capture);
        } catch (Exception e) {
            System.out.println("CLIENT_MODS_CHECK could not photograph " + capture + ": " + e);
        }
        capture = null;
    }
}

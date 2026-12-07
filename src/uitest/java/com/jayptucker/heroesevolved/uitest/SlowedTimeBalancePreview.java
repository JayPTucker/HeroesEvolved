package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.client.effects.GuestClocks;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.config.HeroesEvolvedConfig;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.network.PlayerPowerSyncService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import com.jayptucker.heroesevolved.time.PlayerTimeSlow;
import com.jayptucker.heroesevolved.time.TemporalSharing;
import com.jayptucker.heroesevolved.time.TimeFlow;
import com.jayptucker.heroesevolved.time.TimeSlowService;
import com.jayptucker.heroesevolved.time.TimeStopService;
import com.jayptucker.heroesevolved.weapons.PowerWeapons;
import com.mojang.authlib.GameProfile;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Slowed time holding everything at one rate (flag {@code heroes.preview.slowbalance}): a guest wearing the clock under
 * their feet as it builds, from the side and close, a caught shooter's real TaCZ rounds crawling, the clock violet in
 * Still World, going when time runs again, and then the local player caught in another traveller's field, sprinting at
 * the field's rate on their own client. Shots go to {@code build/slowbalance-preview/screenshots/}.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class SlowedTimeBalancePreview {
    private static final String TAG = "SLOWBALANCE";
    private static final double X = 150.5, Z = 150.5, FLOOR = -60, LANE = 146.5;
    private static boolean started;
    private static int startup, age, photos, shots;
    private static String capture;
    private static ServerPlayer guest, shooter, traveller;
    private static Husk target;
    private static Vec3 runFrom;
    private static double free = -1;
    /** A jump on this client: the age it began (-1 none), where from, its peak, and the free one's peak and air time. */
    private static int jumpStart = -1, freeAir = -1;
    private static double jumpFrom, jumpPeak, freePeak = -1;

    /** Starts a standing jump on this client, the jump key held for one tick as a tap does. */
    private static void jump(Minecraft mc) {
        jumpStart = age; jumpFrom = mc.player.getY(); jumpPeak = 0;
        mc.options.keyJump.setDown(true);
    }

    /** Follows the jump; when it lands, says its peak and air time (the free one is the yardstick). */
    private static void followJump(Minecraft mc) {
        if (jumpStart < 0) return;
        if (age == jumpStart + 1) mc.options.keyJump.setDown(false);
        jumpPeak = Math.max(jumpPeak, mc.player.getY() - jumpFrom);
        if (age < jumpStart + 2 || !mc.player.onGround()) return;
        int air = age - jumpStart;
        jumpStart = -1;
        if (freeAir < 0) {
            freeAir = air; freePeak = jumpPeak;
            System.out.println(TAG + " free jump peak " + jumpPeak + " air " + air);
            return;
        }
        System.out.println(TAG + " caught jump peak " + jumpPeak + " air " + air + " against free " + freePeak + " in " + freeAir);
        PreviewQuiet.check(TAG, Math.abs(jumpPeak - freePeak) < freePeak * 0.1,
                "Caught, this client's jump rises as high as a free one: " + jumpPeak + " against " + freePeak);
        PreviewQuiet.check(TAG, air > freeAir * 5,
                "Caught, this client's jump hangs about 7 times as long: " + air + " ticks against " + freeAir);
    }

    private static void server(Consumer<ServerPlayer> action) {
        var mc = Minecraft.getInstance(); var server = mc.getSingleplayerServer(); var id = mc.player.getUUID();
        server.execute(() -> action.accept(server.getPlayerList().getPlayer(id)));
    }

    private static void camera(double x, double y, double z, double lx, double ly, double lz) {
        TempestCamera.fix(new Vec3(x, y, z), new Vec3(lx, ly, lz));
    }

    private static void stage(ServerPlayer player) {
        PrologueService.skip(player); CryoChamberService.release(player);
        ServerLevel world = player.getServer().overworld();
        for (int x = 7; x <= 11; x++) for (int z = 7; z <= 11; z++) world.setChunkForced(x, z, true);
        // Stone under the scene, so the clock reads against an even floor.
        for (int x = 136; x <= 168; x++) for (int z = 140; z <= 162; z++)
            world.setBlockAndUpdate(new BlockPos(x, (int) FLOOR - 1, z), Blocks.SMOOTH_STONE.defaultBlockState());
        player.teleportTo(world, 148.5, FLOOR, Z, -90, 0);
        player.setData(ModDataAttachments.PLAYER_ABILITIES,
                PlayerAbilityData.empty().assignDormant(ModAbilities.TIME_MANIPULATION_ID).unlock(ModAbilities.TIME_MANIPULATION_ID));
        PlayerProgressionService.setLevel(player, 5);
        PlayerPowerSyncService.sync(player);
        player.getAbilities().invulnerable = true; player.onUpdateAbilities();
        PlayerEnergyService.setUnlimitedEnergy(player, true);
        world.setDayTime(6000);
        world.setWeatherParameters(12000, 0, false, false);
        HeroesEvolvedConfig.COMMON.timeFieldsCatchPlayers.set(TimeFlow.Catches.ALWAYS);
        System.out.println(TAG + " staged at " + player.blockPosition());
    }

    @SuppressWarnings("unchecked") private static <T> T field(PlayerList list, String name) {
        try { Field f = PlayerList.class.getDeclaredField(name); f.setAccessible(true); return (T) f.get(list); }
        catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }

    /** Another player, seen by the client as an ordinary one (in the player list, with a channel to write to). */
    private static ServerPlayer other(ServerPlayer you, String name, Vec3 at, float yaw, ResourceLocation power) {
        ServerPlayer other = new FakePlayer(you.serverLevel(), new GameProfile(UUID.randomUUID(), name));
        try {
            var connection = other.connection.getConnection();
            Field channel = net.minecraft.network.Connection.class.getDeclaredField("channel");
            channel.setAccessible(true);
            if (connection.channel() == null) channel.set(connection, new io.netty.channel.embedded.EmbeddedChannel());
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        other.moveTo(at.x, at.y, at.z, yaw, 0);
        other.setYHeadRot(yaw); other.yBodyRot = yaw;
        if (power != null) {
            other.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(power).unlock(power));
            PlayerProgressionService.setLevel(other, 5);
            PlayerEnergyService.setUnlimitedEnergy(other, true);
        }
        other.getAbilities().invulnerable = true;
        PlayerList list = you.getServer().getPlayerList();
        SlowedTimeBalancePreview.<List<ServerPlayer>>field(list, "players").add(other);
        SlowedTimeBalancePreview.<Map<UUID, ServerPlayer>>field(list, "playersByUUID").put(other.getUUID(), other);
        you.connection.send(ClientboundPlayerInfoUpdatePacket.createPlayerInitializing(List.of(other)));
        you.serverLevel().addNewPlayer(other);
        return other;
    }

    private static void cast(ServerPlayer you) {
        guest = other(you, "Guest", new Vec3(151.0, FLOOR, Z), 180, null);
        shooter = other(you, "Shooter", new Vec3(149.5, FLOOR, 154.5), -90, null);
        shooter.setItemSlot(EquipmentSlot.MAINHAND, PowerWeapons.gun(PowerWeapons.AGENT_PISTOL));
        PowerWeapons.draw(shooter);
        target = EntityType.HUSK.create(you.serverLevel());
        target.getPersistentData().putBoolean(GiftedMobs.ROLLED, true);
        target.setNoAi(true); target.setPersistenceRequired(); target.setInvulnerable(true);
        target.moveTo(163.5, FLOOR, 154.5, 90, 0);
        you.serverLevel().addFreshEntity(target);
    }

    private static void fire() {
        server(p -> {
            if (PowerWeapons.rounds(shooter.getMainHandItem()) <= 1) PowerWeapons.reload(shooter.getMainHandItem());
            String result = PowerWeapons.fire(shooter, target.getBoundingBox().getCenter());
            if (result.equals("SUCCESS")) shots++;
            System.out.println(TAG + " fire " + result + " rate=" + PlayerTimeSlow.rate(shooter));
        });
    }

    /** The guest's clock on this client: whether one is drawn under them, and whether it is the stopped (violet) one. */
    private static GuestClocks.Clock clock() {
        if (guest == null) return null;
        for (var clock : GuestClocks.clocks()) if (clock.entity == guest.getId() && clock.gone < 0) return clock;
        return null;
    }

    private static void press(boolean down) {
        var options = Minecraft.getInstance().options;
        options.keyUp.setDown(down);
        options.keySprint.setDown(down);
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("heroes.preview.slowbalance")) return;
        var mc = Minecraft.getInstance();
        if (!started && ++startup > 40 && mc.screen != null && mc.getOverlay() == null) {
            started = true; mc.options.pauseOnLostFocus = false;
            var rules = new GameRules(); rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("SlowBalance-" + System.currentTimeMillis(),
                    new LevelSettings("Slowed time balance", GameType.SURVIVAL, false, Difficulty.EASY, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(91L, false, false), access -> access.registryOrThrow(Registries.WORLD_PRESET)
                            .getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.level == null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        age++;
        int slowRun = 20 * 7;
        followJump(mc);
        switch (age) {
            case 160 -> server(SlowedTimeBalancePreview::stage);
            // A free sprint on this client first, the yardstick for the caught one at the end.
            case 186 -> server(p -> p.connection.teleport(140.5, FLOOR, LANE, -90, 0));
            case 192 -> { runFrom = mc.player.position(); press(true); }
            case 212 -> { press(false); free = mc.player.position().subtract(runFrom).horizontalDistance();
                System.out.println(TAG + " free sprint 20 ticks " + free); }
            case 228 -> jump(mc);
            case 220 -> server(p -> { p.connection.teleport(148.5, FLOOR, Z, -90, 0); cast(p); });
            case 240 -> {
                mc.options.hideGui = true;
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                server(p -> {
                    TimeSlowService.hold(p, 1);
                    PreviewQuiet.check(TAG, TemporalSharing.include(p, guest), "A touch brings the guest into slowed time");
                });
                camera(150.5, FLOOR + 2.4, 143.2, 151.5, FLOOR + 0.5, 152.5);
            }
            case 244 -> capture = "01-guest-clock-building.png";
            case 262 -> {
                var clock = clock();
                PreviewQuiet.check(TAG, clock != null && !clock.stopped, "This client draws the amber clock under the guest");
                capture = "02-guest-clock-side.png";
            }
            case 266 -> camera(151.0, FLOOR + 1.5, 147.6, 151.0, FLOOR + 0.15, Z);
            case 270 -> capture = "03-guest-clock-close.png";
            case 272 -> server(p -> PreviewQuiet.check(TAG, Math.abs(PlayerTimeSlow.rate(shooter) - 1 / 7D) < 1e-3,
                    "The shooter is caught at the field's rate (" + PlayerTimeSlow.rate(shooter) + ")"));
            case 274 -> camera(156.5, FLOOR + 1.7, 149.2, 156.5, FLOOR + 1.4, 154.5);
            case 276, 300, 324 -> fire();
            case 290 -> capture = "04-bullets-crawl.png";
            case 334 -> capture = "05-bullets-later.png";
            case 340 -> camera(150.5, FLOOR + 2.4, 143.2, 151.5, FLOOR + 0.5, 152.5);
            case 344 -> capture = "06-traveller-guest-shooter.png";
            case 350 -> server(p -> {
                PreviewQuiet.check(TAG, shots >= 1, "The caught shooter fired real TaCZ rounds (" + shots + ")");
                TimeStopService.start(p, 5);
                PreviewQuiet.check(TAG, TemporalSharing.include(p, guest), "A touch brings the guest into stopped time");
            });
            case 366 -> {
                var clock = clock();
                PreviewQuiet.check(TAG, clock != null && clock.stopped, "In Still World the guest's clock turns violet");
                capture = "07-still-world-clock.png";
            }
            case 370 -> camera(151.0, FLOOR + 1.5, 147.6, 151.0, FLOOR + 0.15, Z);
            case 374 -> capture = "08-still-world-clock-close.png";
            case 380 -> server(p -> { TimeStopService.stop(p); TimeSlowService.stop(p); });
            case 383 -> capture = "09-clock-going.png";
            case 400 -> {
                PreviewQuiet.check(TAG, !GuestClocks.live(), "When time runs again the clock is gone");
                camera(150.5, FLOOR + 2.4, 143.2, 151.5, FLOOR + 0.5, 152.5);
            }
            case 404 -> capture = "10-clock-gone.png";
            // Now this client's own player is caught in someone else's field and sprints.
            case 410 -> server(p -> {
                traveller = other(p, "Traveller", new Vec3(150.5, FLOOR, 157.5), 180, ModAbilities.TIME_MANIPULATION_ID);
                TimeSlowService.start(traveller, 1);
                p.connection.teleport(140.5, FLOOR, LANE, -90, 0);
            });
            case 430 -> {
                double rate = PlayerTimeSlow.rate(mc.player);
                PreviewQuiet.check(TAG, Math.abs(rate - 1 / 7D) < 1e-3, "This client reads the server's rate for its own player (" + rate + ")");
                boolean hooked = java.util.Arrays.stream(net.minecraft.client.MouseHandler.class.getDeclaredMethods())
                        .anyMatch(method -> method.getName().contains("slowLook"));
                PreviewQuiet.check(TAG, hooked && Math.abs(PlayerTimeSlow.lookScale(mc.player) - PlayerTimeSlow.LOOK_FLOOR) < 1e-9,
                        "The mouse turns this caught player's head at the floor's pace (hooked " + hooked + ", scale "
                                + PlayerTimeSlow.lookScale(mc.player) + ")");
                runFrom = mc.player.position(); press(true);
                Vec3 at = mc.player.position();
                camera(at.x + 3, FLOOR + 1.6, LANE - 6, at.x + 3, FLOOR + 0.8, LANE);
            }
            default -> { }
        }
        if (age == 430 + slowRun / 2) capture = "11-caught-player-sprinting.png";
        if (age == 430 + slowRun) {
            press(false);
            double slowed = mc.player.position().subtract(runFrom).horizontalDistance();
            System.out.println(TAG + " caught sprint " + slowRun + " ticks " + slowed + " against free 20 ticks " + free);
            PreviewQuiet.check(TAG, free > 0 && Math.abs(slowed - free) < free * 0.15,
                    "Caught, this client sprints in 140 ticks what it sprinted free in 20: " + slowed + " against " + free);
        }
        // A fresh field for the jump (Between Seconds started this way lasts its ten seconds), then a jump on this client.
        if (age == 430 + slowRun + 4) server(p -> { TimeSlowService.stop(traveller); TimeSlowService.start(traveller, 1); });
        if (age == 430 + slowRun + 10) jump(mc);
        if (age == 430 + slowRun + 130) server(p -> TimeSlowService.stop(traveller));
        if (age == 430 + slowRun + 150) {
            PreviewQuiet.check(TAG, freeAir > 0 && jumpStart < 0, "Both jumps landed (free in " + freeAir + " ticks)");
            PreviewQuiet.report(TAG + " " + (photos == 11 ? "PASS" : "FAIL") + ": " + photos + "/11 photographs");
            PreviewQuiet.quit();
        }
    }

    @SubscribeEvent public static void render(RenderFrameEvent.Post event) {
        if (capture == null) return;
        var mc = Minecraft.getInstance();
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            var out = mc.gameDirectory.toPath().resolve("screenshots").resolve(capture);
            Files.createDirectories(out.getParent()); image.writeToFile(out);
            photos++;
            System.out.println(TAG + "_CAPTURE " + capture);
        } catch (Exception error) { throw new RuntimeException(error); }
        capture = null;
    }
}

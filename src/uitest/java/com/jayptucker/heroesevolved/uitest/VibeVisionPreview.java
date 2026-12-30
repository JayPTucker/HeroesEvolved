package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.ability.AbilitySlot;
import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.AbilityUseService;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.cooldown.CooldownService;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.network.PlayerPowerSyncService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.vibe.VibeService;
import com.jayptucker.heroesevolved.vibe.VibeVisions;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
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
import net.neoforged.neoforge.common.util.FakePlayer;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Photographs Vibe's held Breach (the blast from the palm and the tear opening slowly, from the side, in first person
 * and turning with the look), a vision from inside it, a hologram as the endangered ally sees it, the marker a tap
 * leaves and a hold opening to it, and the way back (Where You Fell on the wheel, the breach opening from the side,
 * someone stepping through and coming out beside the lava they died in). {@code -Pwayback} shoots only the last two.
 * {@code -Pcramped} shoots only a vision from a nook (Trello #232): what its last line says there, a hold refused, and
 * the breach turning to the open side and coming out in a cave room beside the friend.
 * {@code -Pclose} checks only that every way a vision closes takes its blur off the screen ({@link #close}).
 * {@code -Pvillage} shoots only a vision of a gift about to wake in a real generated village ({@link #village}).
 * Flag {@code heroes.preview.vibevision}; shots in {@code build/vibe-vision-preview/screenshots/}.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class VibeVisionPreview {
    private static boolean started;
    private static int startup, age;
    private static String capture;
    private static ServerPlayer other;

    private static boolean on() { return Boolean.getBoolean("heroes.preview.vibevision"); }

    private static void server(Minecraft mc, Consumer<ServerPlayer> action) {
        var id = mc.player.getUUID();
        var server = mc.getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayer(id)));
    }

    private static void reset(ServerPlayer player, int x, float yaw, long time) {
        VibeService.forget(player);
        CooldownService.clearAll(player);
        PlayerEnergyService.restore(player, 999);
        var world = player.getServer().overworld();
        world.setDayTime(time);
        player.teleportTo(world, x + .5, -60, .5, yaw, 0);
        player.setDeltaMovement(Vec3.ZERO);
        System.out.println("VIBE_VISION_PREVIEW at " + player.level().dimension().location() + " " + player.blockPosition()
                + " on " + world.getBlockState(player.blockPosition().below()));
    }

    /** Holds Breach down (never let go): five ticks later a breach starts to channel open where the player looks. */
    private static void hold(ServerPlayer player) {
        System.out.println("VIBE_VISION_PREVIEW hold " + AbilityUseService.activateAssignedAction(player, AbilitySlot.SECONDARY, false));
    }

    /** Another player in the world, as ContainmentPreview makes one: in the player list, announced, on an embedded channel. */
    private static ServerPlayer stranger(ServerPlayer host, String name, Vec3 at, float yaw) {
        var fake = new FakePlayer(host.serverLevel(), new GameProfile(UUID.randomUUID(), name));
        try {
            var channel = Connection.class.getDeclaredField("channel");
            channel.setAccessible(true);
            var connection = fake.connection.getConnection();
            if (connection.channel() == null) channel.set(connection, new EmbeddedChannel());
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        fake.moveTo(at.x, at.y, at.z, yaw, 0);
        fake.setYHeadRot(yaw);
        fake.setYBodyRot(yaw);
        listed(host, fake, true);
        host.connection.send(ClientboundPlayerInfoUpdatePacket.createPlayerInitializing(List.of(fake)));
        host.serverLevel().addNewPlayer(fake);
        fake.setGameMode(GameType.SURVIVAL);
        return fake;
    }

    @SuppressWarnings("unchecked")
    private static void listed(ServerPlayer host, ServerPlayer fake, boolean add) {
        try {
            var list = host.getServer().getPlayerList();
            var players = net.minecraft.server.players.PlayerList.class.getDeclaredField("players");
            var byId = net.minecraft.server.players.PlayerList.class.getDeclaredField("playersByUUID");
            players.setAccessible(true);
            byId.setAccessible(true);
            if (add) {
                ((List<ServerPlayer>) players.get(list)).add(fake);
                ((java.util.Map<UUID, ServerPlayer>) byId.get(list)).put(fake.getUUID(), fake);
            } else {
                ((List<ServerPlayer>) players.get(list)).remove(fake);
                ((java.util.Map<UUID, ServerPlayer>) byId.get(list)).remove(fake.getUUID());
            }
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }

    /** A sturdy foe with no will of its own, standing at an offset from the player. */
    private static net.minecraft.world.entity.monster.Husk target(ServerPlayer near, double dx, double dz) {
        var husk = EntityType.HUSK.create(near.serverLevel());
        husk.setNoAi(true);
        husk.setPersistenceRequired();
        husk.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(200);
        husk.setHealth(200);
        Vec3 at = near.position().add(dx, 0, dz);
        husk.moveTo(at.x, at.y, at.z, 180, 0);
        husk.setYHeadRot(180);
        near.serverLevel().addFreshEntity(husk);
        return husk;
    }

    private static void zombies(ServerPlayer near, double... offsets) {
        for (int i = 0; i + 1 < offsets.length; i += 2) {
            var zombie = EntityType.HUSK.create(near.serverLevel());
            zombie.setNoAi(true);
            zombie.setPersistenceRequired();
            Vec3 at = near.position().add(offsets[i], 0, offsets[i + 1]);
            Vec3 look = near.position().subtract(at);
            zombie.moveTo(at.x, at.y, at.z, (float) Math.toDegrees(Math.atan2(-look.x, look.z)), 0);
            zombie.setYHeadRot(zombie.getYRot());
            near.serverLevel().addFreshEntity(zombie);
        }
    }

    private static final boolean VILLAGE = Boolean.getBoolean("heroes.preview.village");
    /** The village found, set by the server; when the vision was asked for and when it took them ({@link #age}s). */
    private static volatile net.minecraft.core.BlockPos found;
    private static volatile boolean there, asked, over;
    private static int inside = -1;

    /**
     * A vision of a gift about to wake, in a normal world's own village, found by the search the incidents use (it gives
     * height 0: the viber used to be put in the caves under it). Says where they were stood, and photographs what they see.
     */
    private static void village(Minecraft mc) {
        com.jayptucker.heroesevolved.network.ClientScreenTintState.clear();
        if (age == 104) server(mc, com.jayptucker.heroesevolved.story.prologue.PrologueService::skip);
        // The bunker's wake-up plays on for a minute after the skip, and would take them out of the vision.
        if (age == 1400) {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.options.hideGui = true;
            server(mc, p -> {
                CryoChamberService.release(p);
                p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(ModAbilities.VIBE_ID).unlock(ModAbilities.VIBE_ID));
                p.setData(ModDataAttachments.POWER_INTRO_HISTORY, p.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(ModAbilities.VIBE_ID));
                PlayerProgressionService.setPowerLevel(p, 15);
                p.setGameMode(GameType.SURVIVAL);
                PlayerPowerSyncService.sync(p);
                var world = p.getServer().overworld();
                world.setDayTime(6000);
                var at = com.jayptucker.heroesevolved.village.VillageIncidents.find(world, net.minecraft.core.BlockPos.ZERO, 3000, p.getRandom());
                if (at == null) { PreviewQuiet.report("FAIL village: no village found"); PreviewQuiet.quit(); return; }
                world.getChunk(at.offset(90, 0, 0));
                var home = world.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.offset(90, 0, 0));
                for (int cx = -3; cx <= 3; cx++) for (int cz = -3; cz <= 3; cz++) world.setChunkForced((at.getX() >> 4) + cx, (at.getZ() >> 4) + cz, true);
                p.teleportTo(world, home.getX() + .5, home.getY(), home.getZ() + .5, 90, 0);
                found = at;
            });
        }
        if (found == null || age < 1700) return;
        if (!asked && age % 20 == 0) server(mc, p -> {
            if (asked || !p.onGround() || !p.serverLevel().isPositionEntityTicking(p.blockPosition())) return;
            // As a rolled incident does it: the village is held loaded, and may be seen before anything happens there.
            com.jayptucker.heroesevolved.village.VillageIncidents.requestAt(p.serverLevel(), found, com.jayptucker.heroesevolved.village.VillageIncidents.Kind.AWAKENING);
            asked = VibeVisions.trigger(p);
            PreviewQuiet.report((asked ? "PASS" : "FAIL") + " village: the search gives " + found.toShortString() + ", and a vision of it comes: " + asked);
        });
        if (asked) server(mc, p -> there |= VibeVisions.watching(p) && p.gameMode.getGameModeForPlayer() == VibeVisions.WATCHING);
        if (!there) return;
        // (The vision's own look is drawn with the HUD.)
        if (inside < 0) { inside = age; mc.options.hideGui = false; mc.gui.getChat().clearMessages(false); }
        switch (age - inside) {
            case 20 -> server(mc, p -> {
                int top = p.serverLevel().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.getBlockX(), p.getBlockZ());
                PreviewQuiet.report((p.getY() >= top - 1 ? "PASS" : "FAIL") + " village: they are stood at " + p.blockPosition().toShortString() + ", the surface there is " + top);
            });
            case 60 -> capture = "102-vision-of-an-awakening.png";
            case 100 -> { if (mc.player != null) mc.player.turn(400, 0); }
            case 110 -> capture = "103-vision-of-an-awakening-to-the-side.png";
            default -> { }
        }
        if (age - inside > 120 && age % 20 == 0) server(mc, p -> {
            if (over || VibeVisions.watching(p)) return;
            over = true;
            var exit = VibeVisions.spot(p);
            double off = exit == null ? -1 : exit.feet().distanceTo(Vec3.atBottomCenterOf(com.jayptucker.heroesevolved.village.Villages.bell(p.serverLevel(),
                    p.serverLevel().getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, found))));
            PreviewQuiet.report((off >= 0 && off < 12 ? "PASS" : "FAIL") + " village: back in their body, a held Breach comes out " + off + " blocks from the bell");
            PreviewQuiet.quit();
        });
    }

    /** How each vision of {@code -Pclose} ends. */
    private enum Closing { BY_ITSELF, LEFT, LEFT_IN_THE_FLICKER, LEFT_WITH_THE_CLOCK_STOPPED, LEFT_WITH_THE_BLUR_LOADED_AGAIN }
    private static final int ROUND = 130, LONG_ROUND = 280;
    private static int round, roundAge = -20;

    /** Whether the vision's blur and blue grade are over the view now, whoever loaded them. */
    private static boolean blurred(Minecraft mc) {
        var effect = mc.gameRenderer.currentEffect();
        return effect != null && effect.getName().contains("vibe_vision");
    }

    /** Every way a vision can close ({@code -Pclose}): each must take its blur and blue grade off the screen with it. */
    private static void close(Minecraft mc) {
        com.jayptucker.heroesevolved.network.ClientScreenTintState.clear();
        int at = ++roundAge;
        if (at == -19) {
            mc.options.hideGui = false;
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            server(mc, p -> {
                reset(p, 272, 0, 6000);
                other = stranger(p, "Claire", new Vec3(272.5, -60, 44.5), 180);
            });
        }
        if (at < 0) return;
        Closing how = Closing.values()[round];
        int length = how == Closing.BY_ITSELF ? LONG_ROUND : ROUND;
        if (at == 0) server(mc, p -> { reset(p, 272, 0, 6000); other.setHealth(4); VibeVisions.trigger(p); });
        if (how == Closing.LEFT_WITH_THE_CLOCK_STOPPED && at == 40) server(mc, p -> p.getServer().tickRateManager().setFrozen(true));
        if (how == Closing.LEFT_WITH_THE_BLUR_LOADED_AGAIN && at == 62)
            mc.gameRenderer.loadEffect(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("heroesevolved", "shaders/post/vibe_vision.json"));
        if (at == (how == Closing.LEFT_IN_THE_FLICKER ? 9 : 45) && !blurred(mc)) PreviewQuiet.report("FAIL close " + how + ": the vision never blurred the view");
        if (how != Closing.BY_ITSELF && at == (how == Closing.LEFT_IN_THE_FLICKER ? 10 : 50)) server(mc, p -> VibeVisions.press(p, true));
        if (at == length - 20) {
            PreviewQuiet.report((blurred(mc) || com.jayptucker.heroesevolved.client.effects.VibeVisionClient.active() ? "FAIL" : "PASS") + " close " + how + ": the blur is gone with the vision");
            capture = "110-closed-" + how.name().toLowerCase(java.util.Locale.ROOT) + ".png";
        }
        if (at < length) return;
        server(mc, p -> p.getServer().tickRateManager().setFrozen(false));
        mc.gameRenderer.shutdownEffect();
        roundAge = -5;
        if (++round == Closing.values().length) PreviewQuiet.quit();
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (!on()) return;
        var mc = Minecraft.getInstance();
        if (!started && ++startup >= 35 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            mc.options.fov().set(78);
            mc.options.renderDistance().set(6);
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("VibeVision-" + System.currentTimeMillis(),
                    new LevelSettings("Vibe Vision Preview", GameType.CREATIVE, false, Difficulty.EASY, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(71L, VILLAGE, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(VILLAGE ? WorldPresets.NORMAL : WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        if (age >= 100) mc.getToasts().clear();
        ++age;
        if (VILLAGE) { village(mc); return; }
        if (Boolean.getBoolean("heroes.preview.close") && age > 112 && round < Closing.values().length) { close(mc); return; }
        if (age == 112 && Boolean.getBoolean("heroes.preview.wayback")) age = 579;
        if (age == 112 && Boolean.getBoolean("heroes.preview.angles")) age = 799;
        if (age == 112 && Boolean.getBoolean("heroes.preview.cramped")) age = 999;
        // The angle scenes stop here.
        if (age == 750 && Boolean.getBoolean("heroes.preview.angles")) age = 999;
        // The viber walks into the near mouth (a fake player's connection ignores teleports, so it could not cross).
        if (age >= 701 && age <= 744) server(mc, p -> { if (p.getZ() < 10) p.connection.teleport(p.getX(), p.getY(), p.getZ() + .17, 0, 0); });
        // The bunker's wake-up tint and chat are not part of these shots.
        if (age >= 580) {
            com.jayptucker.heroesevolved.network.ClientScreenTintState.clear();
            // The cramped scene's shots are of what the vision says in chat.
            if (age < 1000) mc.gui.getChat().clearMessages(false);
        }
        // Keep the bunker's wake-up tint off the shots (the vision draws its own, separately).
        if (age % 10 == 0) com.jayptucker.heroesevolved.network.ClientScreenTintState.clear();
        switch (age) {
            // A new player is enrolled in the Last Day (another dimension): end it before anything is staged.
            case 104 -> server(mc, com.jayptucker.heroesevolved.story.prologue.PrologueService::skip);
            case 110 -> {
                mc.options.hideGui = true;
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                com.jayptucker.heroesevolved.network.ClientScreenTintState.clear();
                server(mc, p -> {
                    CryoChamberService.release(p);
                    var world = p.getServer().overworld();
                    for (int cx = 176 >> 4; cx <= 448 >> 4; cx++)
                        for (int cz = -4; cz <= 3; cz++) world.setChunkForced(cx, cz, true);
                    p.getServer().setPvpAllowed(false);
                    p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(ModAbilities.VIBE_ID).unlock(ModAbilities.VIBE_ID));
                    p.setData(ModDataAttachments.POWER_INTRO_HISTORY, p.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(ModAbilities.VIBE_ID));
                    PlayerProgressionService.setPowerLevel(p, 15);
                    p.setGameMode(GameType.SURVIVAL);
                    reset(p, 210, 0, 6000);
                    PlayerPowerSyncService.sync(p);
                });
            }
            // ---------------------------------------------------------- the held breach, from the side
            case 128 -> {
                TempestCamera.fix(new Vec3(214.6, -58.1, 2.4), new Vec3(210.5, -58.7, 2.1));
                server(mc, p -> {
                    p.removeAllEffects();
                    hold(p);
                });
            }
            case 137 -> capture = "50-channel-start.png";
            case 144 -> capture = "51-channel-half.png";
            case 151 -> capture = "52-channel-nearly-open.png";
            case 158 -> capture = "53-channel-open.png";
            // ---------------------------------------------------------- in first person
            case 166 -> {
                TempestCamera.fix(null, null);
                mc.options.setCameraType(CameraType.FIRST_PERSON);
                server(mc, p -> reset(p, 232, 0, 6000));
            }
            case 170 -> server(mc, VibeVisionPreview::hold);
            case 179 -> capture = "54-channel-first-person.png";
            case 188 -> capture = "55-channel-first-person-late.png";
            // ---------------------------------------------------------- turning while it opens
            case 196 -> {
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                server(mc, p -> reset(p, 252, 0, 6000));
            }
            case 200 -> server(mc, VibeVisionPreview::hold);
            case 207 -> server(mc, p -> p.connection.teleport(p.getX(), p.getY(), p.getZ(), 48, 12));
            case 209 -> TempestCamera.fix(new Vec3(249.5, -56.4, -2.5), new Vec3(253.6, -59.2, 2.2));
            case 213 -> capture = "56-channel-turned-with-the-look.png";
            case 215 -> TempestCamera.fix(null, null);
            // ---------------------------------------------------------- a vision of an ally in danger
            case 224 -> server(mc, p -> {
                reset(p, 272, 0, 6000);
                other = stranger(p, "Claire", new Vec3(272.5, -60, 44.5), 180);
                zombies(other, 1.6, -1.2, -1.4, -1.6, .3, 2.1);
            });
            case 230 -> {
                mc.options.hideGui = false;
                mc.gui.getChat().clearMessages(false);
                mc.options.setCameraType(CameraType.FIRST_PERSON);
                server(mc, p -> {
                    // Hurt only now, so the ordinary check can't start the vision a moment early.
                    other.setHealth(4);
                    System.out.println("VIBE_VISION_PREVIEW vision " + VibeVisions.trigger(p));
                });
            }
            case 236 -> capture = "57-vision-flicker.png";
            case 243 -> capture = "58-vision-flicker-deeper.png";
            case 256 -> capture = "59-vision.png";
            case 272 -> capture = "60-vision-later.png";
            case 282 -> server(mc, p -> {
                VibeVisions.forget(p);
                other.serverLevel().removePlayerImmediately(other, Entity.RemovalReason.DISCARDED);
                listed(p, other, false);
            });
            case 287 -> capture = "61-vision-wake.png";
            // ---------------------------------------------------------- the hologram, as the ally sees it
            case 300 -> server(mc, p -> {
                reset(p, 302, 0, 12600);
                zombies(p, 1.8, -1.4, -1.9, -.8);
                other = stranger(p, "Cisco", new Vec3(302.5, -60, 50.5), 180);
                other.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(ModAbilities.VIBE_ID).unlock(ModAbilities.VIBE_ID));
                PlayerProgressionService.setPowerLevel(other, 15);
            });
            case 304 -> {
                mc.options.hideGui = true;
                server(mc, p -> {
                    p.setHealth(5);
                    System.out.println("VIBE_VISION_PREVIEW Cisco's vision " + VibeVisions.trigger(other));
                });
            }
            case 324 -> server(mc, p -> System.out.println("VIBE_VISION_PREVIEW hologram " + VibeVisions.press(other)
                    + " at " + other.position()));
            case 328 -> capture = "62-hologram-arriving.png";
            case 338 -> capture = "63-hologram-first-person.png";
            case 342 -> TempestCamera.fix(new Vec3(306.5, -58.2, 1.4), new Vec3(302.5, -59, 3.2));
            case 348 -> capture = "64-hologram-from-the-side.png";
            case 352 -> TempestCamera.fix(new Vec3(305.5, -58.3, 47.5), new Vec3(302.5, -59, 50.5));
            case 358 -> capture = "65-the-double-left-behind.png";
            case 364 -> {
                TempestCamera.fix(null, null);
                server(mc, p -> VibeVisions.forget(other));
            }
            // ---------------------------------------------------------- the held Vibe Blast
            case 372 -> server(mc, p -> {
                other.serverLevel().removePlayerImmediately(other, Entity.RemovalReason.DISCARDED);
                listed(p, other, false);
                reset(p, 332, 0, 6000);
                p.setHealth(20);
                target(p, 0, 7);
            });
            case 378 -> {
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                TempestCamera.fix(new Vec3(336.2, -58.2, 2.8), new Vec3(332.5, -58.8, 4.2));
                server(mc, p -> System.out.println("VIBE_VISION_PREVIEW stream " + AbilityUseService.activateAssignedAction(p, AbilitySlot.PRIMARY, false)));
            }
            case 386 -> capture = "66-blast-held-side.png";
            case 388 -> TempestCamera.fix(null, null);
            case 394 -> capture = "67-blast-held-behind.png";
            case 396 -> mc.options.setCameraType(CameraType.FIRST_PERSON);
            case 400 -> capture = "68-blast-held-first-person.png";
            case 402 -> server(mc, p -> {
                AbilityUseService.releaseAssignedAction(p, AbilitySlot.PRIMARY);
                System.out.println("VIBE_VISION_PREVIEW stream still on " + VibeService.streaming(p) + " stamina " + PlayerEnergyService.getStamina(p));
            });
            // ---------------------------------------------------------- Read the Vibe: ghosts of a fight
            case 410 -> {
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                server(mc, p -> {
                    reset(p, 352, 0, 6000);
                    var zombie = target(p, 1.6, 4.4);
                    var villager = EntityType.VILLAGER.create(p.serverLevel());
                    villager.setNoAi(true);
                    villager.moveTo(p.getX(), p.getY(), p.getZ() + 3, 160, 0);
                    p.serverLevel().addFreshEntity(villager);
                    villager.hurt(p.damageSources().mobAttack(zombie), 1);
                    zombie.discard();
                    p.connection.teleport(p.getX(), p.getY(), p.getZ(), 0, 12);
                });
            }
            case 414 -> server(mc, p -> System.out.println("VIBE_VISION_PREVIEW read " + AbilityUseService.activateAssignedAction(p, AbilitySlot.TERTIARY, false)));
            case 424 -> capture = "69-read-the-vibe-attacker-lunges.png";
            case 431 -> capture = "70-read-the-vibe-victim-recoils.png";
            // ---------------------------------------------------------- Breach Hop
            case 444 -> server(mc, p -> reset(p, 372, 0, 6000));
            case 448 -> {
                TempestCamera.fix(new Vec3(375.5, -57.2, -6.5), new Vec3(375.5, -59, .5));
                server(mc, p -> System.out.println("VIBE_VISION_PREVIEW hop "
                        + com.jayptucker.heroesevolved.vibe.VibeStyle.STYLE.dodge(p, com.jayptucker.heroesevolved.combat.FightingStyles.Dodge.LEFT)));
            }
            case 449 -> capture = "71-breach-hop-dive.png";
            case 451 -> capture = "72-breach-hop-out.png";
            case 454 -> capture = "73-breach-hop-after.png";
            // ---------------------------------------------------------- Rift Fall
            case 462 -> {
                TempestCamera.fix(null, null);
                server(mc, p -> {
                    reset(p, 392, 0, 6000);
                    PlayerProgressionService.setPowerLevel(p, 20);
                    PlayerPowerSyncService.sync(p);
                    // The local player's own client owns its look: turn it with a teleport, not setXRot.
                    p.connection.teleport(p.getX(), p.getY(), p.getZ(), 0, 16);
                    target(p, 0, 6);
                    target(p, 2.2, 5);
                    target(p, -2, 6.5);
                    target(p, 1, 8);
                });
            }
            case 468 -> {
                TempestCamera.fix(new Vec3(402, -55.5, -3), new Vec3(392.5, -52, 6));
                server(mc, p -> System.out.println("VIBE_VISION_PREVIEW rift " + AbilityUseService.activateAssignedAction(p, AbilitySlot.QUINARY, false)));
            }
            case 478 -> capture = "74-rift-fall-warning.png";
            case 490 -> capture = "75-rift-fall-swallowed.png";
            case 494 -> capture = "76-rift-fall-falling.png";
            case 499 -> capture = "77-rift-fall-landing.png";
            case 506 -> capture = "78-rift-fall-after.png";
            // ---------------------------------------------------------- beds behind a breach must not show through it
            case 520 -> {
                TempestCamera.fix(null, null);
                mc.options.setCameraType(CameraType.FIRST_PERSON);
                server(mc, p -> {
                    reset(p, 412, 180, 6000);
                    p.teleportTo(p.serverLevel(), 412.5, -60, -40.5, 180, 0);
                    p.setOnGround(true);
                    System.out.println("VIBE_VISION_PREVIEW tuned " + com.jayptucker.heroesevolved.vibe.VibeFrequencies.mark(p, 0));
                    p.teleportTo(p.serverLevel(), 412.5, -60, .5, 0, 0);
                    var level = p.serverLevel();
                    // Rain, as in the report of the rim flickering.
                    level.setWeatherParameters(0, 6000, true, false);
                    for (int x = 409; x <= 416; x++)
                        for (int y = -60; y <= -57; y++)
                            level.setBlockAndUpdate(new net.minecraft.core.BlockPos(x, y, 9), net.minecraft.world.level.block.Blocks.OAK_PLANKS.defaultBlockState());
                    for (int x = 410; x <= 415; x += 2) {
                        var foot = new net.minecraft.core.BlockPos(x, -60, 7);
                        var bed = net.minecraft.world.level.block.Blocks.WHITE_BED.defaultBlockState()
                                .setValue(net.minecraft.world.level.block.BedBlock.FACING, net.minecraft.core.Direction.SOUTH);
                        level.setBlockAndUpdate(foot, bed);
                        level.setBlockAndUpdate(foot.south(), bed.setValue(net.minecraft.world.level.block.BedBlock.PART,
                                net.minecraft.world.level.block.state.properties.BedPart.HEAD));
                    }
                    level.setBlockAndUpdate(new net.minecraft.core.BlockPos(411, -59, 8), net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState());
                    level.setBlockAndUpdate(new net.minecraft.core.BlockPos(414, -59, 8), net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState());
                });
            }
            case 526 -> server(mc, p -> com.jayptucker.heroesevolved.vibe.VibeBreaches.pickAndHold(p, 0));
            case 556 -> capture = "79-beds-behind-a-breach.png";
            case 558 -> server(mc, p -> p.teleportTo(p.serverLevel(), 413.4, -60, -.5, -12, 4));
            case 562 -> capture = "80-beds-behind-a-breach-angle.png";
            case 564 -> server(mc, p -> p.teleportTo(p.serverLevel(), 412.5, -60, .9, 0, -8));
            case 568 -> capture = "81-breach-rim-close-in-rain.png";
            case 569 -> capture = "82-breach-rim-close-in-rain-next-frame.png";
            // ---------------------------------------------------------- a tap marks where you look; a hold opens to it
            case 580 -> {
                TempestCamera.fix(null, null);
                mc.options.hideGui = true;
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                server(mc, p -> {
                    p.serverLevel().setWeatherParameters(6000, 0, false, false);
                    reset(p, 330, 0, 6000);
                    zombies(p, 3.5, 11, -3, 12.5);
                    p.connection.teleport(p.getX(), p.getY(), p.getZ(), 0, 15);
                });
            }
            case 584 -> {
                TempestCamera.fix(new Vec3(338.5, -57.4, 4.5), new Vec3(330.5, -59.2, 4.8));
                server(mc, p -> {
                    System.out.println("VIBE_VISION_PREVIEW tap " + AbilityUseService.activateAssignedAction(p, AbilitySlot.SECONDARY, false));
                    AbilityUseService.releaseAssignedAction(p, AbilitySlot.SECONDARY);
                });
            }
            case 587 -> capture = "83-marker-snap.png";
            case 602 -> capture = "84-marker-waiting.png";
            // Turned away, Breach held: the breach still comes out at the marker.
            case 606 -> server(mc, p -> {
                p.connection.teleport(p.getX(), p.getY(), p.getZ(), 90, 0);
                hold(p);
            });
            case 620 -> capture = "85-breach-to-marker-tearing.png";
            case 636 -> capture = "86-breach-to-marker-arrives.png";
            case 648 -> capture = "86a-breach-to-marker-open.png";
            // ---------------------------------------------------------- the way back
            case 652 -> {
                TempestCamera.fix(null, null);
                server(mc, p -> {
                    reset(p, 360, 0, 6000);
                    var level = p.serverLevel();
                    // Where they died: a pool of lava in the grass, forty blocks off.
                    for (int x = 365; x <= 367; x++)
                        for (int z = 39; z <= 41; z++)
                            level.setBlockAndUpdate(new net.minecraft.core.BlockPos(x, -61, z), net.minecraft.world.level.block.Blocks.LAVA.defaultBlockState());
                    p.setLastDeathLocation(java.util.Optional.of(net.minecraft.core.GlobalPos.of(level.dimension(),
                            new net.minecraft.core.BlockPos(366, -60, 40))));
                    var far = EntityType.HUSK.create(level);
                    far.setNoAi(true);
                    far.setPersistenceRequired();
                    far.moveTo(370.5, -60, 44.5, 135, 0);
                    level.addFreshEntity(far);
                    zombies(p, 3.5, 9, -3.5, 10);
                });
            }
            case 655 -> {
                mc.options.hideGui = false;
                server(mc, p -> {
                    System.out.println("VIBE_VISION_PREVIEW wheel " + AbilityUseService.activateAssignedAction(p, AbilitySlot.SECONDARY, true));
                    AbilityUseService.releaseAssignedAction(p, AbilitySlot.SECONDARY);
                });
            }
            case 660 -> {
                if (mc.screen instanceof com.jayptucker.heroesevolved.gui.screen.FrequencyWheelScreen wheel) wheel.pin(wheel.placeCount() - 1);
                else System.out.println("VIBE_VISION_PREVIEW no wheel open");
            }
            case 663 -> capture = "87-wheel-where-you-fell.png";
            case 665 -> {
                mc.setScreen(null);
                mc.options.hideGui = true;
                server(mc, p -> System.out.println("VIBE_VISION_PREVIEW picked " + com.jayptucker.heroesevolved.vibe.VibeFrequencies.choose(p,
                        com.jayptucker.heroesevolved.network.FrequencyChoicePayload.SELECT, com.jayptucker.heroesevolved.vibe.VibeFrequencies.DEATH, "")));
            }
            case 668 -> {
                TempestCamera.fix(new Vec3(367.6, -57.6, 3.4), new Vec3(360.5, -59.1, 2.6));
                server(mc, VibeVisionPreview::hold);
            }
            case 682 -> capture = "88-way-back-tearing.png";
            // Three-quarters from in front, where the mouth's face and its violet rings show.
            case 684 -> TempestCamera.fix(new Vec3(365.4, -57.6, 8.2), new Vec3(360.5, -59, 2.6));
            case 688 -> capture = "88a-way-back-tearing-front.png";
            case 694 -> TempestCamera.fix(new Vec3(367.6, -57.6, 3.4), new Vec3(360.5, -59.1, 2.6));
            case 698 -> capture = "89-way-back-open.png";
            // The viber steps aside; someone walks straight in.
            case 700 -> server(mc, p -> p.connection.teleport(360.5, p.getY(), -1.6, 0, 0));
            case 702 -> TempestCamera.fix(new Vec3(365.8, -57.5, 7.6), new Vec3(360.2, -59, 1.8));
            case 718 -> capture = "90-stepping-through.png";
            case 722 -> capture = "91-stepping-through-next.png";
            case 726 -> server(mc, p -> System.out.println("VIBE_VISION_PREVIEW viber at " + p.blockPosition()));
            case 728 -> TempestCamera.fix(new Vec3(373.5, -57.2, 36.5), new Vec3(366, -59.4, 39.5));
            case 732 -> capture = "92-way-back-far-side.png";
            case 738 -> capture = "92a-way-back-far-side-later.png";
            case 742 -> {
                TempestCamera.fix(new Vec3(359.5, -54.5, 30), new Vec3(365.5, -60, 40));
                server(mc, p -> System.out.println("VIBE_VISION_PREVIEW viber later at " + p.blockPosition()));
            }
            case 746 -> capture = "93-way-back-from-above.png";
            case 750 -> PreviewQuiet.quit();
            // ---------------------------------------------------------- breaches at any angle (-Pangles)
            // Straight up, from the side.
            case 800 -> server(mc, p -> {
                reset(p, 400, 0, 6000);
                p.connection.teleport(400.5, -60, .5, 0, -90);
            });
            case 803 -> {
                TempestCamera.fix(new Vec3(407, -57.5, 1.5), new Vec3(400.5, -56.2, .5));
                server(mc, VibeVisionPreview::hold);
            }
            case 838 -> capture = "94-breach-straight-up.png";
            // Slanted up, from the side.
            case 842 -> server(mc, p -> {
                com.jayptucker.heroesevolved.vibe.VibeBreaches.close(p);
                reset(p, 400, 0, 6000);
                p.connection.teleport(400.5, -60, .5, 0, -35);
            });
            case 845 -> {
                TempestCamera.fix(new Vec3(409, -56.5, 6), new Vec3(400.5, -56.5, 6));
                server(mc, VibeVisionPreview::hold);
            }
            case 880 -> capture = "95-breach-slanted.png";
            // Under a ceiling: the far mouth opens flush under the stone, facing down.
            case 884 -> server(mc, p -> {
                com.jayptucker.heroesevolved.vibe.VibeBreaches.close(p);
                var level = p.serverLevel();
                for (int x = 414; x <= 426; x++)
                    for (int z = -6; z <= 14; z++)
                        level.setBlockAndUpdate(new net.minecraft.core.BlockPos(x, -56, z), net.minecraft.world.level.block.Blocks.STONE_BRICKS.defaultBlockState());
                reset(p, 420, 0, 6000);
                p.connection.teleport(420.5, -60, -3.5, 0, -20);
            });
            case 887 -> {
                TempestCamera.fix(new Vec3(428.5, -58.4, 5), new Vec3(420.5, -57.6, 2.5));
                server(mc, VibeVisionPreview::hold);
            }
            case 922 -> capture = "96-breach-under-a-ceiling.png";
            // A corridor one block wide and two high, from behind the viber.
            case 926 -> server(mc, p -> {
                com.jayptucker.heroesevolved.vibe.VibeBreaches.close(p);
                var level = p.serverLevel();
                var stone = net.minecraft.world.level.block.Blocks.DEEPSLATE_BRICKS.defaultBlockState();
                for (int z = -6; z <= 14; z++) {
                    for (int y = -60; y <= -59; y++) {
                        level.setBlockAndUpdate(new net.minecraft.core.BlockPos(439, y, z), stone);
                        level.setBlockAndUpdate(new net.minecraft.core.BlockPos(441, y, z), stone);
                    }
                    for (int x = 439; x <= 441; x++) level.setBlockAndUpdate(new net.minecraft.core.BlockPos(x, -58, z), stone);
                }
                level.setBlockAndUpdate(new net.minecraft.core.BlockPos(440, -60, 14), stone);
                level.setBlockAndUpdate(new net.minecraft.core.BlockPos(440, -59, 14), stone);
                reset(p, 440, 0, 6000);
                p.connection.teleport(440.5, -60, -1.5, 0, 0);
            });
            case 929 -> {
                TempestCamera.fix(new Vec3(440.5, -58.5, 3.4), new Vec3(440.5, -59.0, -1.5));
                server(mc, VibeVisionPreview::hold);
            }
            case 964 -> capture = "97-breach-in-a-corridor.png";
            case 970 -> PreviewQuiet.quit();
            // ---------------------------------------------------------- a vision from a cramped nook (-Pcramped)
            // Trello #232: the vision said to hold Breach where no breach could open. The viber is walled into a nook;
            // Claire is cornered in a cave room behind a hill of rock, where three blocks round the spot beside her
            // (all a breach used to try) is solid.
            case 1000 -> server(mc, p -> {
                reset(p, 455, 0, 6000);
                var level = p.serverLevel();
                var brick = net.minecraft.world.level.block.Blocks.DEEPSLATE_BRICKS.defaultBlockState();
                var rock = net.minecraft.world.level.block.Blocks.STONE.defaultBlockState();
                var air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
                for (int x = 454; x <= 456; x++)
                    for (int y = -60; y <= -58; y++)
                        for (int z = -1; z <= 1; z++)
                            if (!(x == 455 && z == 0 && y < -58)) level.setBlockAndUpdate(new net.minecraft.core.BlockPos(x, y, z),
                                    x == 455 && z == 0 ? net.minecraft.world.level.block.Blocks.GLOWSTONE.defaultBlockState() : brick);
                for (int x = 449; x <= 461; x++)
                    for (int y = -60; y <= -55; y++)
                        for (int z = 36; z <= 52; z++)
                            level.setBlockAndUpdate(new net.minecraft.core.BlockPos(x, y, z),
                                    x >= 452 && x <= 458 && y <= -58 && z >= 45 && z <= 48 ? air : rock);
                for (int[] glow : new int[][]{{453, 46}, {457, 47}, {455, 45}})
                    level.setBlockAndUpdate(new net.minecraft.core.BlockPos(glow[0], -57, glow[1]),
                            net.minecraft.world.level.block.Blocks.GLOWSTONE.defaultBlockState());
                other = stranger(p, "Claire", new Vec3(455.5, -60, 46.5), 180);
                zombies(other, -2.2, 1.0, 2.6, -.4, -1.0, 1.8);
                p.setOnGround(true);
            });
            case 1004 -> {
                TempestCamera.fix(null, null);
                mc.options.hideGui = false;
                mc.options.setCameraType(CameraType.FIRST_PERSON);
                mc.gui.getChat().clearMessages(false);
                server(mc, p -> {
                    other.setHealth(4);
                    System.out.println("VIBE_VISION_PREVIEW cramped vision " + VibeVisions.trigger(p));
                });
            }
            case 1034 -> capture = "98-vision-friend-in-a-cave.png";
            // The world's own prologue talks while the vision runs; clear it so the vision's last line stands alone.
            case 1180 -> mc.gui.getChat().clearMessages(false);
            // The vision ends on its own (16 + 200 ticks): back in the nook, its last line says to step out first.
            case 1234 -> {
                capture = "99-vision-ends-in-a-nook.png";
                server(mc, p -> PreviewQuiet.report((VibeVisions.spot(p) != null && !VibeVisions.watching(p) ? "PASS" : "FAIL")
                        + " cramped: back in the nook, a breach to what the vision showed is still kept for a hold"));
            }
            case 1238 -> {
                mc.gui.getChat().clearMessages(false); // so the refusal on the action bar reads on its own
                server(mc, VibeVisionPreview::hold);
            }
            case 1248 -> {
                capture = "99a-hold-in-the-nook-refused.png";
                server(mc, p -> PreviewQuiet.report((!com.jayptucker.heroesevolved.vibe.VibeBreaches.isOpen(p) && !VibeVisions.watching(p)
                        && VibeVisions.spot(p) != null ? "PASS" : "FAIL")
                        + " cramped: holding Breach in the nook is refused for free, keeping what was seen (and says to step into the open)"));
            }
            // A way out at the viber's side; they still face the nook's wall.
            case 1250 -> server(mc, p -> {
                AbilityUseService.releaseAssignedAction(p, AbilitySlot.SECONDARY);
                for (int y = -60; y <= -59; y++)
                    p.serverLevel().setBlockAndUpdate(new net.minecraft.core.BlockPos(456, y, 0),
                            net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
            });
            case 1253 -> {
                mc.options.hideGui = true;
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                TempestCamera.fix(new Vec3(461.5, -57.6, 4.8), new Vec3(456.8, -59.2, .5));
                server(mc, VibeVisionPreview::hold);
            }
            case 1272 -> capture = "100-breach-turns-to-the-open-side.png";
            case 1290 -> {
                capture = "100a-breach-open-at-the-side.png";
                server(mc, p -> PreviewQuiet.report((com.jayptucker.heroesevolved.vibe.VibeBreaches.isOpen(p) ? "PASS" : "FAIL")
                        + " cramped: with room at the side, the held Breach opens, turned to it"));
            }
            case 1292 -> TempestCamera.fix(new Vec3(457.8, -58.4, 48.6), new Vec3(455.6, -59.1, 45.6));
            case 1298 -> capture = "101-breach-comes-out-beside-claire.png";
            case 1302 -> PreviewQuiet.quit();
            default -> { }
        }
    }

    @SubscribeEvent public static void frame(RenderFrameEvent.Post event) {
        if (capture == null) return;
        Minecraft mc = Minecraft.getInstance();
        Path path = mc.gameDirectory.toPath().resolve("screenshots").resolve(capture);
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Files.createDirectories(path.getParent());
            image.writeToFile(path);
            System.out.println("VIBE_VISION_PREVIEW_CAPTURE " + capture);
        } catch (Exception e) {
            throw new IllegalStateException("Could not capture Vibe vision preview", e);
        } finally {
            capture = null;
        }
    }
}

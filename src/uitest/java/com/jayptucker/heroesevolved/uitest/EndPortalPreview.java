package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.AbilityUseService;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.endportal.EndPortalRitual;
import com.jayptucker.heroesevolved.endportal.PortalGeometry;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.input.ModKeyMappings;
import com.jayptucker.heroesevolved.network.ClientScreenTintState;
import com.jayptucker.heroesevolved.network.PlayerPowerSyncService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EndPortalFrameBlock;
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
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/** Photographs actual server-driven offerings, with real local key input; camera keeps the local player as its entity. */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class EndPortalPreview {
    private static final BlockPos CENTER = new BlockPos(150, -60, 150);
    private static final List<ServerPlayer> FRIENDS = new java.util.ArrayList<>();
    private static boolean started;
    private static int startup, age;
    private static String capture;
    private static boolean on() { return Boolean.getBoolean("heroes.preview.endportal"); }

    private static void server(Consumer<ServerPlayer> task) {
        var mc = Minecraft.getInstance(); var id = mc.player.getUUID(); var server = mc.getSingleplayerServer();
        server.execute(() -> {
            try { task.accept(server.getPlayerList().getPlayer(id)); }
            catch (Throwable error) { error.printStackTrace(); PreviewQuiet.report("PORTAL_PREVIEW FAIL " + error); }
        });
    }

    private static void power(ServerPlayer p, ResourceLocation power, int level) {
        p.setData(ModDataAttachments.POWER_INTRO_HISTORY, p.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(power));
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().replaceWithUnlockedPower(power));
        p.setData(ModDataAttachments.PLAYER_UNLIMITED_ENERGY, false);
        PlayerProgressionService.setPowerLevel(p, level);
        PlayerEnergyService.restore(p, 999);
        PlayerPowerSyncService.sync(p);
        PlayerEnergyService.sendNow(p);
    }

    private static void stand(ServerPlayer p, int x, int z) {
        var world = p.getServer().overworld();
        Vec3 at = Vec3.atBottomCenterOf(CENTER.offset(x, 1, z));
        Vec3 look = PortalGeometry.surface(CENTER).subtract(at.add(0, p.getEyeHeight(), 0));
        float yaw = (float) Math.toDegrees(Math.atan2(-look.x, look.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(look.y, look.horizontalDistance()));
        p.teleportTo(world, at.x, at.y, at.z, yaw, pitch);
        p.setPos(at); p.setYRot(yaw); p.setXRot(pitch); p.setYHeadRot(yaw);
        p.yBodyRot = yaw; p.yBodyRotO = yaw; p.setDeltaMovement(Vec3.ZERO); p.setOnGround(true);
    }

    private static void reset(ServerPlayer p, ResourceLocation power) {
        EndPortalRitual.clear();
        for (ServerPlayer q : FRIENDS) {
            q.serverLevel().removePlayerImmediately(q, Entity.RemovalReason.DISCARDED);
            q.connection.getConnection().channel().close();
        }
        FRIENDS.clear();
        var world = p.getServer().overworld();
        for (int x = -7; x <= 7; x++) for (int z = -7; z <= 7; z++) {
            world.setBlock(CENTER.offset(x, -1, z), (Math.abs(x) == 7 || Math.abs(z) == 7 ? Blocks.POLISHED_DEEPSLATE
                    : (x + z) % 4 == 0 ? Blocks.CRACKED_STONE_BRICKS : Blocks.STONE_BRICKS).defaultBlockState(), 3);
            for (int y = 0; y < 4; y++) world.setBlock(CENTER.offset(x, y, z), Blocks.AIR.defaultBlockState(), 3);
        }
        for (BlockPos at : PortalGeometry.frames(CENTER)) world.setBlock(at, Blocks.END_PORTAL_FRAME.defaultBlockState()
                .setValue(EndPortalFrameBlock.HAS_EYE, true).setValue(EndPortalFrameBlock.FACING, PortalGeometry.facing(at.subtract(CENTER))), 3);
        p.setGameMode(GameType.SURVIVAL); p.removeAllEffects(); p.setHealth(p.getMaxHealth());
        power(p, power, 16); stand(p, 0, -2);
        EndPortalRitual.eyeInserted(world, CENTER.offset(0, 0, -2), p);
        Minecraft.getInstance().execute(SetPieceClient::clear);
    }

    private static void friend(ServerPlayer p, String name, ResourceLocation power, int x, int z) {
        var q = new FakePlayer(p.serverLevel(), new GameProfile(UUID.randomUUID(), name));
        var connection = new Connection(PacketFlow.SERVERBOUND); new EmbeddedChannel(connection);
        q.connection = new ServerGamePacketListenerImpl(p.getServer(), connection, q, CommonListenerCookie.createInitial(q.getGameProfile(), false)) {
            @Override public boolean hasChannel(ResourceLocation id) { return true; }
            @Override public void send(Packet<?> packet) {}
        };
        power(q, power, 16); stand(q, x, z);
        p.connection.send(ClientboundPlayerInfoUpdatePacket.createPlayerInitializing(List.of(q)));
        p.serverLevel().addNewPlayer(q);
        FRIENDS.add(q);
    }
    /** They all give. */
    private static void give() { for (ServerPlayer q : FRIENDS) AbilityUseService.activateKey(q, 1, false); }

    private static void camera(double x, double y, double z) {
        var mc = Minecraft.getInstance(); mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        TempestCamera.fix(Vec3.atCenterOf(CENTER).add(x, y, z), Vec3.atCenterOf(CENTER).add(0, 1.1, -.6));
    }

    private static void check(boolean passed, String what) { PreviewQuiet.report("PORTAL_PREVIEW " + what + " " + (passed ? "PASS" : "FAIL")); }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (!on()) return;
        var mc = Minecraft.getInstance();
        if (!started && ++startup >= 35 && mc.screen != null && mc.getOverlay() == null) {
            started = true; mc.options.pauseOnLostFocus = false; mc.options.renderDistance().set(5);
            mc.options.guiScale().set(2); mc.options.fov().set(68); mc.resizeDisplay();
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            var rules = new GameRules(); rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Portal-" + System.currentTimeMillis(),
                    new LevelSettings("End Portal Preview", GameType.CREATIVE, false, Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(73L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        age++;
        if (age == 104) server(PrologueService::skip);
        if (age == 110) {
            mc.options.hideGui = true; mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
            server(p -> {
                CryoChamberService.release(p);
                // This is about the offerings: what an open portal does to whoever stands there has its own (PlungePreview).
                com.jayptucker.heroesevolved.config.HeroesEvolvedConfig.COMMON.cutscenes.get(com.jayptucker.heroesevolved.cutscene.Cutscene.PLUNGE).set(false);
                // The End answers nobody until the story has brought them there (EndBattle.storyReady).
                com.jayptucker.heroesevolved.story.claire.ClaireStory.storyDone(p.getServer());
                var world = p.getServer().overworld();
                for (int x = 8; x <= 10; x++) for (int z = 8; z <= 10; z++) world.setChunkForced(x, z, true);
                reset(p, ModAbilities.PYROKINESIS_ID);
                PlayerProgressionService.setPowerLevel(p, 15); PlayerPowerSyncService.sync(p);
                world.setDayTime(6000);
                System.out.println("PORTAL_PREVIEW staged " + p.level().dimension().location() + " on " + world.getBlockState(p.blockPosition().below()));
            });
        }
        if (age % 20 == 0) { ClientScreenTintState.clear(); mc.getToasts().clear(); }
        switch (age) {
            case 140 -> camera(6, 5, 6);
            case 145 -> capture = "01-dormant.png";
            case 150 -> ModKeyMappings.ABILITY_1.setDown(true);
            case 153 -> ModKeyMappings.ABILITY_1.setDown(false);
            case 160 -> server(p -> {
                check(!EndPortalRitual.channeling(p), "level 15 refused");
                power(p, ModAbilities.PYROKINESIS_ID, 16);
                friend(p, "Morgan", ModAbilities.ELECTROKINESIS_ID, 2, 0);
                friend(p, "Ash", ModAbilities.HYDROKINESIS_ID, 0, 2);
            });
            // Three of them: told a fourth is missing, and nothing spent.
            case 172 -> { mc.options.hideGui = false; mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.FULL); mc.gui.getChat().clearMessages(true); ModKeyMappings.ABILITY_1.setDown(true); }
            case 175 -> ModKeyMappings.ABILITY_1.setDown(false);
            case 182 -> { capture = "02-three-are-refused.png"; server(p -> check(!EndPortalRitual.channeling(p) && PlayerEnergyService.getStamina(p) == PlayerEnergyService.getMaximumEnergy(p), "three refused for nothing")); }
            case 186 -> server(p -> friend(p, "Robin", ModAbilities.CRYOKINESIS_ID, -2, 0));
            case 188 -> { mc.gui.getChat().clearMessages(true); ModKeyMappings.ABILITY_1.setDown(true); }
            case 191 -> ModKeyMappings.ABILITY_1.setDown(false);
            case 198 -> { capture = "03-nobody-bends-time.png"; server(p -> { check(!EndPortalRitual.channeling(p), "four without Space-Time refused"); power(FRIENDS.getLast(), ModAbilities.TIME_MANIPULATION_ID, 16); }); }
            case 202 -> { mc.options.hideGui = true; mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN); }
            case 210 -> { ModKeyMappings.ABILITY_1.setDown(true); server(p -> give()); }
            case 245 -> { camera(4, 4.6, -5); capture = "04-four-offerings-early.png"; }
            case 270 -> { camera(-4, 2.7, -3); capture = "05-hands-and-streams.png"; }
            case 300 -> { camera(5, 6, 4); capture = "06-four-offerings-late.png"; }
            case 315 -> { TempestCamera.fix(null, null); mc.options.setCameraType(CameraType.FIRST_PERSON); mc.options.hideGui = false; }
            case 322 -> capture = "07-first-person.png";
            case 340 -> capture = "08-stamina-draining.png";
            case 350 -> { mc.options.hideGui = true; camera(5, 6, 4); }
            case 374 -> capture = "09-they-meet.png";
            case 380 -> capture = "10-opening-membrane.png";
            case 386 -> capture = "11-opening-iris.png";
            case 392 -> capture = "12-opening-wider.png";
            case 416 -> { ModKeyMappings.ABILITY_1.setDown(false); server(p -> check(PortalGeometry.open(p.serverLevel(), CENTER), "four opened it")); }
            case 425 -> capture = "13-portal-open.png";
            // One after another: three first, and the last while the eyes still remember them.
            case 450 -> server(p -> {
                reset(p, ModAbilities.HYDROKINESIS_ID);
                p.serverLevel().setDayTime(18000);
                friend(p, "Morgan", ModAbilities.TIME_MANIPULATION_ID, 2, 1);
                friend(p, "Ash", ModAbilities.TELEPATHY_ID, -1, 2);
                friend(p, "Robin", ModAbilities.REGENERATION_ID, -2, -1);
            });
            case 470 -> server(p -> give());
            case 530 -> { camera(-3, 4.5, -5); capture = "14-three-give-first.png"; }
            case 645 -> server(p -> check(!PortalGeometry.open(p.serverLevel(), CENTER), "three offerings wait for the fourth"));
            case 655 -> { camera(4, 5, -4); capture = "15-remembered-offerings-night.png"; }
            case 670 -> ModKeyMappings.ABILITY_1.setDown(true);
            case 760 -> { camera(3, 3, -5); capture = "16-the-last-offering.png"; }
            case 800 -> camera(0, 7, 5.5);
            case 838 -> capture = "17-all-four-meet.png";
            case 846 -> capture = "18-the-ring-bends.png";
            case 880 -> { ModKeyMappings.ABILITY_1.setDown(false); server(p -> check(PortalGeometry.open(p.serverLevel(), CENTER), "the last one opened it")); }
            case 885 -> capture = "19-portal-open-night.png";
            case 905 -> PreviewQuiet.quit();
            default -> {}
        }
    }

    @SubscribeEvent public static void frame(RenderFrameEvent.Post event) {
        if (capture == null) return;
        var mc = Minecraft.getInstance();
        try (var shot = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            var file = mc.gameDirectory.toPath().resolve("screenshots").resolve(capture);
            Files.createDirectories(file.getParent()); shot.writeToFile(file);
            System.out.println("PORTAL_CAPTURE " + capture);
        } catch (Exception e) { throw new RuntimeException(e); }
        capture = null;
    }
}

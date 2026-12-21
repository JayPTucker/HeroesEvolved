package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.mixin.EndFightAccess;
import com.jayptucker.heroesevolved.network.ClientScreenTintState;
import com.jayptucker.heroesevolved.network.PlayerPowerSyncService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.story.claire.ClaireHome;
import com.jayptucker.heroesevolved.story.claire.ClaireStory;
import com.jayptucker.heroesevolved.story.companion.CompanionEntity;
import com.jayptucker.heroesevolved.story.companion.EndArrival;
import com.jayptucker.heroesevolved.story.companion.PeterHome;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import com.jayptucker.heroesevolved.uitest.PreviewQuiet;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientChatReceivedEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Peter and Claire stepping into the End's fight in a real client (story/companion/EndArrival): through the player's own
 * eyes with the chat up, from the side, and Claire alone with Peter left on the street. Test driver, never ships.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class EndArrivalPreview {
    private static final String TAG = "END_ARRIVAL";
    /** The fight begins, both are called in again for the side view, and Claire comes alone. */
    private static final int FIGHT = 110, AGAIN = 330, ALONE = 430;
    private static boolean started;
    private static int startup, age, came = -1;
    private static String capture;
    private static final List<String> CHAT = new ArrayList<>();

    private static void server(Consumer<ServerPlayer> task) {
        var mc = Minecraft.getInstance();
        var id = mc.player.getUUID();
        var server = mc.getSingleplayerServer();
        server.execute(() -> PreviewQuiet.guard("age " + age, () -> task.accept(server.getPlayerList().getPlayer(id))));
    }
    private static List<CompanionEntity> seen() {
        var mc = Minecraft.getInstance();
        return mc.level.getEntitiesOfClass(CompanionEntity.class, mc.player.getBoundingBox().inflate(16));
    }
    private static long heard(String part) { return CHAT.stream().filter(c -> c.contains(part)).count(); }

    @SubscribeEvent public static void chat(ClientChatReceivedEvent event) { CHAT.add(event.getMessage().getString()); }

    /** From the side of the line between the player and where they step out. */
    private static void side() {
        var mc = Minecraft.getInstance();
        Vec3 look = mc.player.getLookAngle().multiply(1, 0, 1).normalize(), mid = mc.player.position().add(look.scale(3.4));
        mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        TempestCamera.fix(mid.add(-look.z * 7, 2.6, look.x * 7), mid.add(0, 1, 0));
    }
    private static void own() { Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON); TempestCamera.fix(null, null); }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("heroes.preview.endarrival")) return;
        var mc = Minecraft.getInstance();
        if (!started && ++startup >= 35 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            mc.options.renderDistance().set(8);
            mc.options.fov().set(70);
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("EndArrival-" + System.currentTimeMillis(),
                    new LevelSettings("End Arrival Preview", GameType.CREATIVE, false, Difficulty.NORMAL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(73, false, false), a -> a.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        age++;
        if (age % 20 == 0) { ClientScreenTintState.clear(); mc.getToasts().clear(); }
        if (age == FIGHT - 6) server(PrologueService::skip);
        if (age == FIGHT) server(EndArrivalPreview::stage);
        if (age == FIGHT + 60) { mc.options.hideGui = false; mc.gui.getChat().clearMessages(false); CHAT.clear(); }
        if (came < 0 && age > FIGHT + 60 && seen().size() == 2) came = age;
        // Every few ticks through the seam, the tear and the step out, as the player sees it.
        if (age >= FIGHT + EndArrival.FIRST && age <= FIGHT + EndArrival.FIRST + 30 && age % 4 == 0) capture = "01-own-eyes-" + age + ".png";
        if (age >= AGAIN + 2 && age <= AGAIN + 26 && age % 4 == 0) capture = "03-side-" + age + ".png";
        switch (age) {
            case 300 -> {
                PreviewQuiet.check(TAG, came > 0, "both stepped in beside the player, " + (came - FIGHT) + " ticks into the fight");
                PreviewQuiet.check(TAG, heard("You don't fight this without us") == 1 && heard("I'll get back up") == 1, "and said so in chat: " + CHAT);
                capture = "02-chat.png";
            }
            case AGAIN - 10 -> {
                mc.options.hideGui = true;
                side();
                server(p -> { PeterHome.sendHome(p.getServer()); ClaireHome.sendHome(p.getServer()); });
            }
            case AGAIN -> server(p -> PreviewQuiet.report(TAG + " again: " + EndArrival.now(p.getServer())));
            case ALONE - 10 -> {
                mc.options.hideGui = false;
                own();
                mc.gui.getChat().clearMessages(false);
                CHAT.clear();
                server(p -> { PeterHome.remember(p.getServer(), p, false); ClaireHome.sendHome(p.getServer()); });
            }
            case ALONE -> server(p -> PreviewQuiet.report(TAG + " alone: " + EndArrival.now(p.getServer())));
            case ALONE + 4 -> capture = "04-alone.png";
            case ALONE + 14 -> capture = "05-alone-running.png";
            case ALONE + 50 -> {
                PreviewQuiet.check(TAG, seen().size() == 1 && seen().getFirst().role() == CompanionEntity.Role.CLAIRE, "Claire came alone");
                PreviewQuiet.check(TAG, heard("I'm doing it for him") == 1 && heard("Peter Petrelli>") == 0, "for Peter: " + CHAT);
                capture = "06-alone-chat.png";
                server(p -> PreviewQuiet.report(TAG + " status:" + EndArrival.status(p.getServer())));
            }
            case ALONE + 60 -> PreviewQuiet.quit();
            default -> {}
        }
    }

    private static void stage(ServerPlayer p) {
        CryoChamberService.release(p);
        EndBattle.reset(p.getServer(), false);
        p.removeAllEffects();
        p.setData(ModDataAttachments.POWER_INTRO_HISTORY, p.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(ModAbilities.TIME_MANIPULATION_ID));
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().replaceWithUnlockedPower(ModAbilities.TIME_MANIPULATION_ID));
        PlayerProgressionService.setPowerLevel(p, 20);
        PlayerPowerSyncService.sync(p);
        // At home in the Overworld, one told to wait and the other to stay home.
        PeterHome.reset(p.getServer());
        ClaireStory.reset(p.getServer());
        PeterHome.summon(p);
        ClaireStory.freeNow(p);
        PeterHome.find(p.getServer()).waitHere();
        ClaireHome.find(p.getServer()).goHome();
        var level = p.getServer().getLevel(Level.END);
        EndScenery.hold(level);
        p.teleportTo(level, 17, 72, 21, 0, 0);
        var fight = level.getDragonFight();
        var access = (EndFightAccess) fight;
        access.heroes$needsScan(false);
        access.heroes$dragonKilled(false);
        for (Entity entity : java.util.stream.StreamSupport.stream(level.getAllEntities().spliterator(), false).toList()) if (entity instanceof EnderDragon) entity.discard();
        EnderDragon dragon = EntityType.ENDER_DRAGON.create(level);
        dragon.setPos(.5, 89, .5);
        dragon.setDragonFight(fight);
        access.heroes$dragonUUID(dragon.getUUID());
        level.addFreshEntity(dragon);
        var e = EndBattle.begin(dragon, List.of(p));
        e.still(true);
        e.holdOff(10000);
        p.getAbilities().flying = false;
        p.onUpdateAbilities();
        p.teleportTo(level, 17, e.seal.ground(17, 21), 21, 150, 4);
    }

    @SubscribeEvent public static void frame(RenderFrameEvent.Post event) {
        if (capture == null) return;
        var mc = Minecraft.getInstance();
        try (var shot = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            var file = mc.gameDirectory.toPath().resolve("screenshots").resolve(capture);
            Files.createDirectories(file.getParent());
            shot.writeToFile(file);
        } catch (Exception e) { throw new RuntimeException(e); }
        capture = null;
    }
}

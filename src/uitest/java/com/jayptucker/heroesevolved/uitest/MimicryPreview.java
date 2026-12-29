package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.gui.screen.MemoryWheelScreen;
import com.jayptucker.heroesevolved.mimicry.GiftedVillagers;
import com.jayptucker.heroesevolved.mimicry.MimicryService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.*;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;

import java.nio.file.*;
import java.util.List;
import java.util.function.Consumer;

/**
 * Empathic Mimicry's memory wheel, and the five keys as they change: an early empath with nobody yet, three kept and whoever's near,
 * being one of them, being themselves again, a full memory asking, and I Remember You opening it by itself with everybody they ever met.
 * Its moves are photographed with the other new powers ({@code MimicryScenes}). Run with {@code tools/mimicry-preview.init.gradle}.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class MimicryPreview {
    private static boolean started, cleanHud;
    private static int ticks, worldTicks;
    private static String pending;
    
    private static void onServer(Minecraft mc, Consumer<ServerPlayer> action) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayer(mc.player.getUUID())));
    }

    /** Into the overworld (a new player starts in the Last Day's city, another dimension), over force-loaded ground. */
    private static void place(ServerPlayer p, double x, double z, float yaw, float pitch) {
        var world = p.getServer().overworld();
        world.setChunkForced((int) Math.floor(x) >> 4, (int) Math.floor(z) >> 4, true);
        p.teleportTo(world, x + .5, -60, z + .5, yaw, pitch);
    }

    private static Villager villager(ServerPlayer p, double x, double z, ResourceLocation gift) {
        Villager v = EntityType.VILLAGER.create(p.getServer().overworld());
        v.setNoAi(true);
        v.setInvulnerable(true);
        v.setPersistenceRequired();
        v.moveTo(x + .5, -60, z + .5, 180, 0);
        p.getServer().overworld().addFreshEntity(v);
        GiftedVillagers.give(v, gift);
        return v;
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post e) {
        if (!Boolean.getBoolean("heroes.preview.mimicry")) return;
        var mc = Minecraft.getInstance();
        ticks++;
        if (!started && ticks > 40 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.hideGui = false;
            mc.options.pauseOnLostFocus = false;
            mc.options.fov().set(84);
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Mimicry-" + System.currentTimeMillis(),
                    // EASY, not Peaceful: Peaceful deletes the pillager Borrowed Strike is aimed at (spawning is off).
                    new LevelSettings("Mimicry preview", GameType.SURVIVAL, false, Difficulty.EASY, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(77L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.level == null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        if (cleanHud) mc.getToasts().clear();
        switch (++worldTicks) {
            case 190 -> onServer(mc, com.jayptucker.heroesevolved.story.prologue.PrologueService::skip);
            case 200 -> {
                cleanHud = true;
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                onServer(mc, p -> {
                    com.jayptucker.heroesevolved.story.bunker.CryoChamberService.release(p);
                    p.serverLevel().setDayTime(12600);
                    p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty()
                            .assignDormant(ModAbilities.MIMICRY_ID).unlock(ModAbilities.MIMICRY_ID));
                    p.setData(ModDataAttachments.POWER_INTRO_HISTORY,
                            p.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(ModAbilities.MIMICRY_ID));
                    // An early empath: every take is the quiet gold glow until a touch at Level 10.
                    PlayerProgressionService.setPowerLevel(p, 6);
                    place(p, 1500, 0, 0, 8);
                    p.removeAllEffects();
                    System.out.println("MIMIC_PREVIEW staged in " + p.level().dimension().location() + " at " + p.blockPosition()
                            + " on " + p.level().getBlockState(p.blockPosition().below()));
                });
            }
            case 256 -> {
                cleanHud = false;
                onServer(mc, p -> {
                    PlayerProgressionService.setPowerLevel(p, 15);
                    for (var power : List.of(ModAbilities.PYROKINESIS_ID, ModAbilities.CRYOKINESIS_ID, ModAbilities.FLIGHT_ID)) MimicryService.remember(p, power, 4);
                    villager(p, 1503, 3, ModAbilities.TELEKINESIS_ID);
                });
            }
            case 292 -> mc.setScreen(new MemoryWheelScreen().pin(2));
            case 298 -> pending = "w2-somebody.png";
            case 302 -> { mc.setScreen(null); onServer(mc, p -> System.out.println("MIMIC choose " + MimicryService.choose(p, 1))); }
            case 320 -> pending = "w3-keys-are-theirs.png";
            case 324 -> mc.setScreen(new MemoryWheelScreen().pin(-2));
            case 330 -> pending = "w4-yourself.png";
            case 334 -> { mc.setScreen(null); MemoryWheelScreen.swap(); }
            case 352 -> pending = "w5-keys-are-yours.png";
            // A full memory asks: at Level 8 (one kept) fire is kept, and cold, touched next, waits in the near place.
            case 356 -> onServer(mc, p -> {
                PlayerProgressionService.setPowerLevel(p, 8);
                p.setData(ModDataAttachments.MIMIC_MEMORY, MimicryService.Memory.empty());
                MimicryService.remember(p, ModAbilities.PYROKINESIS_ID, 1);
                MimicryService.remember(p, ModAbilities.CRYOKINESIS_ID, 1);
            });
            case 364 -> mc.setScreen(new MemoryWheelScreen().pin(1));
            case 370 -> pending = "w6-full.png";
            // I Remember You: the wheel opens by itself.
            case 374 -> {
                mc.setScreen(null);
                onServer(mc, p -> { PlayerProgressionService.setPowerLevel(p, 15); com.jayptucker.heroesevolved.mimicry.MimicPreviewLink.remembers(p); });
            }
            case 386 -> { System.out.println("MIMIC wheel opened by itself: " + (mc.screen instanceof MemoryWheelScreen)); if (mc.screen instanceof MemoryWheelScreen w) w.pin(1); }
            case 392 -> pending = "w7-i-remember-you.png";
            // Nobody met yet, a long way from the villager.
            case 396 -> {
                mc.setScreen(null);
                onServer(mc, p -> {
                    com.jayptucker.heroesevolved.mimicry.MimicPreviewLink.reset(p);
                    p.setData(ModDataAttachments.MIMIC_MEMORY, MimicryService.Memory.empty());
                    PlayerProgressionService.setPowerLevel(p, 1);
                    place(p, 1700, 0, 0, 8);
                    MimicryService.sync(p);
                });
            }
            case 420 -> mc.setScreen(new MemoryWheelScreen());
            case 428 -> pending = "w1-nobody-yet.png";
            case 434 -> PreviewQuiet.quit();
            default -> { }
        }
    }

    @SubscribeEvent public static void hud(RenderGuiEvent.Pre event) {
        if (cleanHud && Boolean.getBoolean("heroes.preview.mimicry") && Minecraft.getInstance().screen == null) event.setCanceled(true);
    }

    @SubscribeEvent public static void render(RenderFrameEvent.Post e) {
        if (pending == null) return;
        var mc = Minecraft.getInstance();
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Path out = mc.gameDirectory.toPath().resolve("screenshots").resolve(pending);
            Files.createDirectories(out.getParent()); image.writeToFile(out);
            System.out.println("MIMIC_CAPTURE " + pending);
        } catch (Exception ex) { throw new RuntimeException(ex); }
        pending = null;
    }
}

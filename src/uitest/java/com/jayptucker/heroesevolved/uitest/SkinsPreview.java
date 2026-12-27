package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.network.ClientScreenTintState;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Role;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.story.claire.ClaireHome;
import com.jayptucker.heroesevolved.story.claire.ClaireStory;
import com.jayptucker.heroesevolved.story.companion.CompanionEntity;
import com.jayptucker.heroesevolved.story.companion.PeterHome;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import com.jayptucker.heroesevolved.time.wayback.WayBackData;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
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
import java.util.function.Consumer;

/**
 * Every skin {@code tools/generate-companion-skins.py} draws, on the real models in a flat world by day: the row from the
 * front and the back, the faces close to, the new world's own people after them (Guynorman, Theresa, Lily, old Peter), the
 * companions in the dialogue box in both their outfits, and walking.
 * Run with {@code ./gradlew runClient --init-script tools/skins-preview.init.gradle}; shots land in
 * {@code build/skins-preview/screenshots/}. About a minute.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class SkinsPreview {
    private static final BlockPos O = new BlockPos(160, -60, 120);
    private static final Role[] ROW = {Role.CLAIRE, Role.CLAIRE_REFUGE, Role.PETER, Role.PETER_WORN, Role.PETER_BANDAGED, Role.PETER_MENDING, Role.SYLAR,
            Role.GUYNORMAN, Role.THERESA, Role.LILY, Role.PETER_OLD};
    private static final int PHOTOS = 14;
    private static boolean started;
    private static int ticks, age, photos;
    /** Frames drawn since the lens moved: a slow computer draws fewer than there are ticks, and would photograph the place before. */
    private static int drawn;
    private static String pending;

    private static void server(Minecraft mc, Consumer<ServerPlayer> action) {
        var id = mc.player.getUUID();
        var server = mc.getSingleplayerServer();
        server.execute(() -> {
            try { action.accept(server.getPlayerList().getPlayer(id)); }
            catch (RuntimeException error) { PreviewQuiet.report("SKINS_PREVIEW FAIL step at " + age + ": " + error); error.printStackTrace(); }
        });
    }

    private static void shot(String name) { Minecraft.getInstance().gui.getChat().clearMessages(false); pending = "skins-" + name + ".png"; }

    /** Where the {@code i}th of the row stands. */
    private static Vec3 spot(double i) { return Vec3.atBottomCenterOf(O).add(i * 1.7, 0, 0); }

    private static void look(Vec3 eye, Vec3 at) {
        Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK);
        TempestCamera.fix(eye, at);
        drawn = 0;
    }

    /** Into their own clothes, as if they had slept at home. */
    private static void changed(CompanionEntity c) {
        CompoundTag tag = new CompoundTag();
        c.addAdditionalSaveData(tag);
        tag.putBoolean("Changed", true);
        c.readAdditionalSaveData(tag);
    }

    private static void talk(ServerPlayer p, CompanionEntity c) {
        Dialogue.end(Dialogue.of(p));
        c.interact(p, InteractionHand.MAIN_HAND);
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post e) {
        if (!Boolean.getBoolean("heroes.preview.skins")) return;
        var mc = Minecraft.getInstance();
        ticks++;
        if (!started && ticks > 40 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Skins-" + System.currentTimeMillis(),
                    new LevelSettings("Skins preview", GameType.CREATIVE, false, Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(77L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        if (age >= 60) { mc.getToasts().clear(); ClientScreenTintState.clear(); }   // the bunker's alarm tints the edges red
        if (pending != null || drawn < 3) return;
        switch (++age) {
            case 60 -> server(mc, PrologueService::skip);
            case 66 -> server(mc, p -> {
                CryoChamberService.release(p);
                p.setGameMode(GameType.CREATIVE);
                p.removeAllEffects();
                ServerLevel world = p.getServer().overworld();
                world.setWeatherParameters(24000, 0, false, false);
                world.setDayTime(3000);
                p.teleportTo(world, O.getX() + 5.5, O.getY(), O.getZ() + 16.5, 0, 0);
                for (int i = 0; i < ROW.length; i++)
                    if (StoryActorEntity.spawn(world, ROW[i], spot(i), 0, "skins_preview") == null) PreviewQuiet.report("SKINS_PREVIEW FAIL no " + ROW[i]);
                WayBackData.get(p.getServer()).win();
                PeterHome.reset(p.getServer());
                ClaireStory.reset(p.getServer());
            });
            case 120 -> { mc.options.guiScale().set(3); mc.resizeDisplay(); mc.options.hideGui = true; mc.setScreen(null); look(spot(3).add(0, 1.5, 5.4), spot(3).add(0, .95, 0)); }
            case 128 -> shot("01-row-front");
            case 130 -> look(spot(3).add(0, 1.5, -5.4), spot(3).add(0, .95, 0));
            case 136 -> shot("02-row-back");
            case 138 -> look(spot(.5).add(.5, 1.75, 2.6), spot(.5).add(0, 1.4, 0));
            case 144 -> shot("03-close-claire-uniform-and-jacket");
            case 146 -> look(spot(2.5).add(.5, 1.75, 2.6), spot(2.5).add(0, 1.4, 0));
            case 152 -> shot("04-close-peter-shirt-and-worn");
            case 154 -> look(spot(4.5).add(-.5, 1.75, 2.6), spot(4.5).add(0, 1.4, 0));
            case 160 -> shot("05-close-peter-bandaged-and-scrubs");
            case 162 -> look(spot(6).add(.7, 1.75, 2.1), spot(6).add(0, 1.4, 0));
            case 168 -> shot("06-close-sylar");
            case 170 -> look(spot(8.5).add(0, 1.5, 4), spot(8.5).add(0, .95, 0));
            case 176 -> shot("11-guynormans-family-and-peter");
            case 178 -> look(spot(8.5).add(0, 1.5, -4), spot(8.5).add(0, .95, 0));
            case 184 -> shot("12-guynormans-family-from-behind");
            case 186 -> look(spot(7).add(.55, 1.75, 1.7), spot(7).add(0, 1.4, 0));
            case 192 -> shot("13-close-guynorman");
            case 194 -> look(spot(7).add(-1.5, 1.9, 1.3), spot(7).add(0, 1.2, 0));
            case 200 -> shot("14-guynorman-from-the-side");
            // The real companions, as they are saved, then in their own clothes.
            case 202 -> { TempestCamera.fix(null, null); mc.options.setCameraType(CameraType.FIRST_PERSON); mc.options.hideGui = false; server(mc, p -> { PeterHome.summon(p); ClaireStory.freeNow(p); }); }
            case 272 -> server(mc, p -> { changed(PeterHome.find(p.getServer())); talk(p, PeterHome.find(p.getServer())); });
            case 288 -> shot("07-peter-in-the-dialogue-box");
            case 290 -> server(mc, p -> talk(p, ClaireHome.find(p.getServer())));
            case 306 -> shot("08-claire-just-freed-in-the-dialogue-box");
            case 308 -> server(mc, p -> { changed(ClaireHome.find(p.getServer())); talk(p, ClaireHome.find(p.getServer())); });
            case 324 -> shot("09-claire-in-her-own-clothes-in-the-dialogue-box");
            // Walking after whoever they follow.
            case 326 -> server(mc, p -> {
                Dialogue.end(Dialogue.of(p));
                PeterHome.find(p.getServer()).follow(p);
                ClaireHome.find(p.getServer()).follow(p);
                p.teleportTo(p.serverLevel(), p.getX() - 13, p.getY(), p.getZ(), 90, 0);
            });
            case 336 -> {
                mc.setScreen(null);
                mc.options.hideGui = true;
                Vec3 middle = Vec3.ZERO;
                int n = 0;
                for (var x : mc.level.entitiesForRendering()) if (x instanceof CompanionEntity) { middle = middle.add(x.position()); n++; }
                if (n != 2) PreviewQuiet.report("SKINS_PREVIEW FAIL " + n + " companions walking");
                else look(middle.scale(.5).add(-3.6, 1.8, 3.2), middle.scale(.5).add(-.8, .9, 0));
            }
            case 339 -> shot("10-walking");
            case 346 -> {
                PreviewQuiet.check("SKINS_PREVIEW", photos >= PHOTOS, photos + " photos");
                PreviewQuiet.quit();
            }
            default -> {}
        }
    }

    @SubscribeEvent public static void render(RenderFrameEvent.Post e) {
        drawn++;
        if (pending == null) return;
        var mc = Minecraft.getInstance();
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Path out = mc.gameDirectory.toPath().resolve("screenshots").resolve(pending);
            Files.createDirectories(out.getParent());
            image.writeToFile(out);
            photos++;
        } catch (Exception ex) { PreviewQuiet.report("SKINS_PREVIEW FAIL capture " + pending + ": " + ex); }
        pending = null;
    }
}
